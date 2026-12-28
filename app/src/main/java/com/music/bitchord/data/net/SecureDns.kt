/*
 * Secure DNS-over-HTTPS implementation adapted from ReChord.
 * ReChord is GPL-3.0; this file remains under the same license.
 */
package com.music.bitchord.data.net

import android.util.Log
import com.music.bitchord.data.Http
import okhttp3.Call
import okhttp3.Callback
import okhttp3.ConnectionPool
import okhttp3.Dns
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okio.Buffer
import java.io.IOException
import java.net.InetAddress
import java.net.UnknownHostException
import java.util.Collections
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Built-in DNS-over-HTTPS (DoH) provider options.
 *
 * Built-in providers carry bootstrap IP literals so DoH still resolves even on
 * networks that block or hijack port-53 DNS. [CUSTOM] resolves its own host
 * via the system resolver through a dedicated bootstrap client.
 */
enum class SecureDnsMode(
    val endpointUrl: String?,
    val bootstrapIps: List<String>,
) {
    OFF(
        endpointUrl = null,
        bootstrapIps = emptyList(),
    ),
    CLOUDFLARE(
        endpointUrl = "https://cloudflare-dns.com/dns-query",
        bootstrapIps = listOf(
            "1.1.1.1",
            "1.0.0.1",
            "2606:4700:4700::1111",
            "2606:4700:4700::1001",
        ),
    ),
    GOOGLE(
        endpointUrl = "https://dns.google/dns-query",
        bootstrapIps = listOf(
            "8.8.8.8",
            "8.8.4.4",
            "2001:4860:4860::8888",
            "2001:4860:4860::8844",
        ),
    ),
    QUAD9(
        endpointUrl = "https://dns.quad9.net/dns-query",
        bootstrapIps = listOf(
            "9.9.9.9",
            "149.112.112.112",
            "2620:fe::fe",
            "2620:fe::9",
        ),
    ),
    ADGUARD(
        endpointUrl = "https://dns.adguard-dns.com/dns-query",
        bootstrapIps = listOf(
            "94.140.14.14",
            "94.140.15.15",
            "2a10:50c0::ad1:ff",
            "2a10:50c0::ad2:ff",
        ),
    ),
    CUSTOM(
        endpointUrl = null,
        bootstrapIps = emptyList(),
    ),
    ;

    companion object {
        fun fromStored(raw: String?): SecureDnsMode =
            raw?.let { name -> entries.firstOrNull { it.name == name } } ?: OFF
    }
}

/**
 * Dynamic DNS-over-HTTPS resolver wired into ReChord's OkHttp and Ktor clients.
 *
 * Held outside `SharedPreferences` so the shared network layer never touches
 * Android storage: `AppSettings` publishes here on init, reload, and user edit.
 */
object SecureDns : Dns {
    private val resolver = SecureDnsResolver(
        onConfigChanged = { Http.evictConnections() },
    )

    val mode: SecureDnsMode
        get() = resolver.mode

    val customUrl: String
        get() = resolver.customUrl

    fun configure(mode: SecureDnsMode, customUrl: String = "") {
        resolver.configure(mode, customUrl)
    }

    override fun lookup(hostname: String): List<InetAddress> = resolver.lookup(hostname)

    /**
     * Validates and normalizes a user-provided DoH endpoint URL.
     *
     * Requires `https://`, a non-blank host, and no embedded credentials.
     * Returns `null` when invalid.
     */
    fun normalizeCustomUrl(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed.any { it.isWhitespace() }) return null
        val parsed = trimmed.toHttpUrlOrNull() ?: return null
        if (!parsed.isHttps) return null
        if (parsed.host.isBlank()) return null
        if (parsed.username.isNotEmpty() || parsed.password.isNotEmpty()) return null
        return parsed.toString()
    }

    /**
     * Returns true when [hostname] should bypass DoH and resolve via system DNS:
     * IP literals, loopback/local/LAN suffixes, single-label LAN names, or the
     * custom DoH server's own hostname (preventing recursive lookups).
     */
    fun shouldBypassDoH(hostname: String, customDoHHost: String? = null): Boolean {
        val normalized = hostname.trim().trimEnd('.').lowercase(Locale.ROOT)
        if (normalized.isEmpty()) return true
        if (isIpLiteral(normalized)) return true
        if (normalized == "localhost") return true
        if (LOCAL_SUFFIXES.any { normalized.endsWith(it) }) return true
        if (!normalized.contains('.')) return true
        val normalizedCustomHost = customDoHHost?.trim()?.trimEnd('.')?.lowercase(Locale.ROOT)
        if (!normalizedCustomHost.isNullOrEmpty() && normalized == normalizedCustomHost) return true
        return false
    }

    private fun isIpLiteral(host: String): Boolean {
        if (host.contains(':')) return true
        val parts = host.split('.')
        if (parts.size != 4) return false
        return parts.all { part ->
            part.isNotEmpty() && part.length <= 3 && part.all(Char::isDigit) && (part.toIntOrNull() ?: 256) in 0..255
        }
    }

    private val LOCAL_SUFFIXES = listOf(
        ".localhost", ".local", ".lan", ".home", ".home.arpa", ".internal", ".localdomain", ".ts.net",
    )
}

internal class SecureDnsResolver(
    private val systemDns: Dns = Dns.SYSTEM,
    private val bootstrapClientFactory: () -> OkHttpClient = ::defaultBootstrapClient,
    private val resolvePrivateAddresses: Boolean = false,
    private val onConfigChanged: () -> Unit = {},
) : Dns {

    private data class ConfigState(
        val mode: SecureDnsMode,
        val customUrl: String,
        val customHost: String?,
        val redactedProvider: String,
        val delegate: Dns?,
    )

    @Volatile
    private var state = ConfigState(
        mode = SecureDnsMode.OFF,
        customUrl = "",
        customHost = null,
        redactedProvider = SecureDnsMode.OFF.name,
        delegate = null,
    )

    private val bootstrapClient: OkHttpClient by lazy(bootstrapClientFactory)

    val mode: SecureDnsMode
        get() = state.mode

    val customUrl: String
        get() = state.customUrl

    fun configure(mode: SecureDnsMode, customUrl: String = "") {
        val normalizedCustom = if (mode == SecureDnsMode.CUSTOM) {
            SecureDns.normalizeCustomUrl(customUrl).orEmpty()
        } else {
            customUrl.trim()
        }
        val current = state
        if (current.mode == mode && current.customUrl == normalizedCustom) return

        val next = buildState(mode, normalizedCustom)
        state = next
        onConfigChanged()
    }

    override fun lookup(hostname: String): List<InetAddress> {
        val current = state
        val delegate = current.delegate ?: return systemDns.lookup(hostname)
        if (SecureDns.shouldBypassDoH(hostname, current.customHost)) {
            return systemDns.lookup(hostname)
        }
        return try {
            delegate.lookup(hostname)
        } catch (e: UnknownHostException) {
            if (Thread.currentThread().isInterrupted) throw e
            Log.w(TAG, "DoH lookup failed for provider=${current.redactedProvider}; falling back to system DNS")
            systemDns.lookup(hostname)
        }
    }

    private fun buildState(mode: SecureDnsMode, customUrl: String): ConfigState {
        if (mode == SecureDnsMode.OFF) {
            return ConfigState(
                mode = mode,
                customUrl = customUrl,
                customHost = null,
                redactedProvider = mode.name,
                delegate = null,
            )
        }

        val resolvedUrl: HttpUrl? = when (mode) {
            SecureDnsMode.CUSTOM -> customUrl.toHttpUrlOrNull()
            else -> mode.endpointUrl?.toHttpUrlOrNull()
        }
        if (resolvedUrl == null) {
            return ConfigState(
                mode = mode,
                customUrl = customUrl,
                customHost = null,
                redactedProvider = mode.name,
                delegate = null,
            )
        }

        val bootstrapHosts = mode.bootstrapIps.mapNotNull { ip ->
            runCatching { InetAddress.getByName(ip) }.getOrNull()
        }
        val clientForEndpoint = if (bootstrapHosts.isNotEmpty()) {
            bootstrapClient.newBuilder()
                .dns(BootstrapDns(resolvedUrl.host, bootstrapHosts, systemDns))
                .build()
        } else {
            bootstrapClient
        }

        val redactedProvider = if (mode == SecureDnsMode.CUSTOM) {
            "CUSTOM(${resolvedUrl.host})"
        } else {
            mode.name
        }

        return ConfigState(
            mode = mode,
            customUrl = customUrl,
            customHost = if (mode == SecureDnsMode.CUSTOM) resolvedUrl.host else null,
            redactedProvider = redactedProvider,
            delegate = Rfc8484DohDns(
                client = clientForEndpoint,
                endpointUrl = resolvedUrl,
                includeIPv6 = true,
                resolvePrivateAddresses = resolvePrivateAddresses,
            ),
        )
    }

    private class BootstrapDns(
        private val targetHost: String,
        private val bootstrapHosts: List<InetAddress>,
        private val fallback: Dns,
    ) : Dns {
        override fun lookup(hostname: String): List<InetAddress> =
            if (hostname.equals(targetHost, ignoreCase = true)) bootstrapHosts else fallback.lookup(hostname)
    }

    companion object {
        private const val TAG = "SecureDns"

        private fun defaultBootstrapClient(): OkHttpClient = OkHttpClient.Builder()
            .dns(Dns.SYSTEM)
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .callTimeout(8, TimeUnit.SECONDS)
            .connectionPool(ConnectionPool(4, 2, TimeUnit.MINUTES))
            .build()
    }
}

/**
 * Self-contained RFC 8484 DNS-over-HTTPS resolver using OkHttp + Okio.
 *
 * Sends parallel `A` and `AAAA` wire-format POST queries (`application/dns-message`)
 * so both address families resolve in a single round trip with zero extra artifacts.
 */
internal class Rfc8484DohDns(
    private val client: OkHttpClient,
    private val endpointUrl: HttpUrl,
    private val includeIPv6: Boolean = true,
    private val resolvePrivateAddresses: Boolean = false,
) : Dns {

    override fun lookup(hostname: String): List<InetAddress> {
        val types = if (includeIPv6) listOf(TYPE_A, TYPE_AAAA) else listOf(TYPE_A)
        val results = Collections.synchronizedList(mutableListOf<InetAddress>())
        val calls = mutableListOf<Call>()
        val latch = CountDownLatch(types.size)

        types.forEach { qtype ->
            val wireQuery = try {
                DnsWireCodec.encodeQuery(hostname, qtype)
            } catch (e: IllegalArgumentException) {
                calls.forEach(Call::cancel)
                throw UnknownHostException("Invalid hostname: $hostname").apply { initCause(e) }
            }
            val request = Request.Builder()
                .url(endpointUrl)
                .header("Accept", DNS_MESSAGE_MIME)
                .post(wireQuery.toRequestBody(DNS_MESSAGE_MEDIA_TYPE))
                .build()
            val call = client.newCall(request)
            calls.add(call)
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    latch.countDown()
                }

                override fun onResponse(call: Call, response: Response) {
                    try {
                        response.use { resp ->
                            if (resp.isSuccessful) {
                                val payload = readBoundedDohPayload(resp)
                                if (payload != null) {
                                    results.addAll(DnsWireCodec.decodeResponse(hostname, payload))
                                }
                            }
                        }
                    } catch (_: Throwable) {
                        // Treat malformed or oversized DoH responses as empty for this RR type.
                    } finally {
                        latch.countDown()
                    }
                }
            })
        }

        val completed = try {
            latch.await(LOOKUP_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
            calls.forEach(Call::cancel)
            throw UnknownHostException("Interrupted resolving $hostname via DoH").apply { initCause(e) }
        }
        if (!completed) {
            calls.forEach(Call::cancel)
            throw UnknownHostException("Timed out resolving $hostname via DoH")
        }

        val filtered = synchronized(results) {
            results.filter { addr ->
                resolvePrivateAddresses || isPublicAddress(addr)
            }
        }
        if (filtered.isEmpty()) {
            throw UnknownHostException("No public DoH addresses for $hostname")
        }
        return filtered
    }

    private fun readBoundedDohPayload(resp: Response): ByteArray? {
        val body = resp.body
        val contentLength = body.contentLength()
        if (contentLength > MAX_DOH_RESPONSE_BYTES) return null
        val source = body.source()
        if (source.request(MAX_DOH_RESPONSE_BYTES + 1L)) return null
        return source.readByteArray()
    }

    private fun isPublicAddress(addr: InetAddress): Boolean =
        !addr.isAnyLocalAddress &&
            !addr.isLoopbackAddress &&
            !addr.isLinkLocalAddress &&
            !addr.isSiteLocalAddress &&
            !addr.isMulticastAddress

    companion object {
        const val TYPE_A = 1
        const val TYPE_AAAA = 28
        internal const val MAX_DOH_RESPONSE_BYTES = 64L * 1024L
        private const val LOOKUP_TIMEOUT_SECONDS = 10L
        private const val DNS_MESSAGE_MIME = "application/dns-message"
        private val DNS_MESSAGE_MEDIA_TYPE = DNS_MESSAGE_MIME.toMediaType()
    }
}

internal object DnsWireCodec {
    private const val CLASS_IN = 1
    private const val HEADER_SIZE = 12
    private const val MAX_LABEL_BYTES = 63

    fun encodeQuery(hostname: String, qtype: Int): ByteArray {
        val cleaned = hostname.trim().trimEnd('.')
        require(cleaned.isNotEmpty()) { "Empty hostname" }

        val buf = Buffer()
        buf.writeShort(0) // ID = 0 (RFC 8484 §4.1)
        buf.writeShort(0x0100) // Standard query, RD = 1
        buf.writeShort(1) // QDCOUNT = 1
        buf.writeShort(0) // ANCOUNT
        buf.writeShort(0) // NSCOUNT
        buf.writeShort(0) // ARCOUNT

        cleaned.split('.').forEach { label ->
            val bytes = label.toByteArray(Charsets.UTF_8)
            require(bytes.isNotEmpty() && bytes.size <= MAX_LABEL_BYTES) { "Invalid DNS label: $label" }
            buf.writeByte(bytes.size)
            buf.write(bytes)
        }
        buf.writeByte(0)
        buf.writeShort(qtype)
        buf.writeShort(CLASS_IN)
        return buf.readByteArray()
    }

    fun decodeResponse(hostname: String, packet: ByteArray): List<InetAddress> {
        if (packet.size < HEADER_SIZE) return emptyList()
        val flags = readU16(packet, 2)
        val rcode = flags and 0x0F
        if (rcode != 0) return emptyList()

        val qdCount = readU16(packet, 4)
        val anCount = readU16(packet, 6)
        if (anCount == 0) return emptyList()

        var offset = HEADER_SIZE
        repeat(qdCount) {
            offset = skipName(packet, offset)
            if (offset < 0 || offset + 4 > packet.size) return emptyList()
            offset += 4 // QTYPE + QCLASS
        }

        val addresses = mutableListOf<InetAddress>()
        repeat(anCount) {
            offset = skipName(packet, offset)
            if (offset < 0 || offset + 10 > packet.size) return addresses
            val type = readU16(packet, offset)
            val rrClass = readU16(packet, offset + 2)
            val rdLength = readU16(packet, offset + 8)
            offset += 10
            if (offset + rdLength > packet.size) return addresses

            if (rrClass == CLASS_IN) {
                when {
                    type == Rfc8484DohDns.TYPE_A && rdLength == 4 -> {
                        val addr = runCatching {
                            InetAddress.getByAddress(hostname, packet.copyOfRange(offset, offset + 4))
                        }.getOrNull()
                        if (addr != null) addresses += addr
                    }
                    type == Rfc8484DohDns.TYPE_AAAA && rdLength == 16 -> {
                        val addr = runCatching {
                            InetAddress.getByAddress(hostname, packet.copyOfRange(offset, offset + 16))
                        }.getOrNull()
                        if (addr != null) addresses += addr
                    }
                }
            }
            offset += rdLength
        }
        return addresses
    }

    private fun skipName(packet: ByteArray, start: Int): Int {
        var offset = start
        var steps = 0
        while (offset < packet.size && steps < 128) {
            val len = packet[offset].toInt() and 0xFF
            if (len == 0) return offset + 1
            if ((len and 0xC0) == 0xC0) {
                return if (offset + 2 <= packet.size) offset + 2 else -1
            }
            offset += 1 + len
            steps++
        }
        return -1
    }

    private fun readU16(bytes: ByteArray, offset: Int): Int =
        ((bytes[offset].toInt() and 0xFF) shl 8) or (bytes[offset + 1].toInt() and 0xFF)
}
