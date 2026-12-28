/*
 * Secure DNS-over-HTTPS implementation adapted from ReChord.
 * ReChord is GPL-3.0; this file remains under the same license.
 */
package com.music.bitchord.data.net

import com.music.bitchord.data.Http
import com.music.bitchord.data.proxy.ProxyRouter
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

    fun evictConnections() {
        resolver.evictConnections()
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
        val delegate: Dns?,
    )

    @Volatile
    private var state = ConfigState(
        mode = SecureDnsMode.OFF,
        customUrl = "",
        customHost = null,
        delegate = null,
    )

    private val bootstrapClientLazy = lazy(LazyThreadSafetyMode.SYNCHRONIZED, bootstrapClientFactory)
    private val bootstrapClient: OkHttpClient
        get() = bootstrapClientLazy.value

    val mode: SecureDnsMode
        get() = state.mode

    val customUrl: String
        get() = state.customUrl

    fun evictConnections() {
        if (bootstrapClientLazy.isInitialized()) {
            bootstrapClient.connectionPool.evictAll()
        }
    }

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
        if (current.mode == SecureDnsMode.OFF) return systemDns.lookup(hostname)
        if (SecureDns.shouldBypassDoH(hostname, current.customHost)) {
            return systemDns.lookup(hostname)
        }
        val delegate = current.delegate
            ?: throw UnknownHostException("Secure DNS provider is not configured")
        return delegate.lookup(hostname)
    }

    private fun buildState(mode: SecureDnsMode, customUrl: String): ConfigState {
        if (mode == SecureDnsMode.OFF) {
            return ConfigState(
                mode = mode,
                customUrl = customUrl,
                customHost = null,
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
                delegate = null,
            )
        }

        val bootstrapHosts = mode.bootstrapIps.mapNotNull { ip ->
            runCatching { InetAddress.getByName(ip) }.getOrNull()
        }
        if (mode != SecureDnsMode.CUSTOM && bootstrapHosts.isEmpty()) {
            return ConfigState(
                mode = mode,
                customUrl = customUrl,
                customHost = null,
                delegate = null,
            )
        }
        val clientForEndpoint = if (bootstrapHosts.isNotEmpty()) {
            bootstrapClient.newBuilder()
                .dns(BootstrapDns(resolvedUrl.host, bootstrapHosts, systemDns))
                .build()
        } else {
            bootstrapClient
        }

        return ConfigState(
            mode = mode,
            customUrl = customUrl,
            customHost = if (mode == SecureDnsMode.CUSTOM) resolvedUrl.host else null,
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
        private fun defaultBootstrapClient(): OkHttpClient = OkHttpClient.Builder()
            .dns(Dns.SYSTEM)
            .proxySelector(ProxyRouter.selector)
            .proxyAuthenticator(ProxyRouter.proxyAuthenticator)
            .addInterceptor(ProxyRouter.failClosedInterceptor)
            .followRedirects(false)
            .followSslRedirects(false)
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
                            val contentType = resp.body.contentType()
                            if (resp.isSuccessful && contentType?.type == "application" &&
                                contentType.subtype == "dns-message"
                            ) {
                                val payload = readBoundedDohPayload(resp)
                                if (payload != null) {
                                    results.addAll(DnsWireCodec.decodeResponse(hostname, qtype, payload))
                                }
                            }
                        }
                    } catch (_: Exception) {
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

    private fun isPublicAddress(addr: InetAddress): Boolean = PublicInternetDns.isPublicAddress(addr)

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
        require(cleaned.isNotEmpty() && cleaned.length <= 253) { "Invalid hostname length" }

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
            require(bytes.all { (it.toInt() and 0x80) == 0 }) { "Hostname must be IDNA ASCII" }
            buf.writeByte(bytes.size)
            buf.write(bytes)
        }
        buf.writeByte(0)
        buf.writeShort(qtype)
        buf.writeShort(CLASS_IN)
        return buf.readByteArray()
    }

    private data class ParsedName(val name: String, val nextOffset: Int)

    private data class AnswerRecord(
        val owner: String,
        val type: Int,
        val address: InetAddress? = null,
        val cname: String? = null,
    )

    fun decodeResponse(hostname: String, qtype: Int, packet: ByteArray): List<InetAddress> {
        if (packet.size < HEADER_SIZE) return emptyList()
        if (readU16(packet, 0) != 0) return emptyList()
        val flags = readU16(packet, 2)
        val rcode = flags and 0x0F
        val isResponse = (flags and 0x8000) != 0
        val opcode = (flags shr 11) and 0x0F
        val isTruncated = (flags and 0x0200) != 0
        if (!isResponse || opcode != 0 || isTruncated || rcode != 0) return emptyList()

        val qdCount = readU16(packet, 4)
        val anCount = readU16(packet, 6)
        if (qdCount != 1 || anCount == 0) return emptyList()
        if (anCount > (packet.size - HEADER_SIZE) / MIN_ANSWER_BYTES) return emptyList()

        val expectedName = normalizeName(hostname) ?: return emptyList()
        val question = readName(packet, HEADER_SIZE) ?: return emptyList()
        var offset = question.nextOffset
        if (question.name != expectedName || offset < 0 || offset + 4 > packet.size) return emptyList()
        if (readU16(packet, offset) != qtype || readU16(packet, offset + 2) != CLASS_IN) return emptyList()
        offset += 4

        val answers = ArrayList<AnswerRecord>(anCount)
        repeat(anCount) {
            val owner = readName(packet, offset) ?: return emptyList()
            offset = owner.nextOffset
            if (offset < 0 || offset + 10 > packet.size) return emptyList()
            val type = readU16(packet, offset)
            val rrClass = readU16(packet, offset + 2)
            val rdLength = readU16(packet, offset + 8)
            offset += 10
            if (rdLength > packet.size - offset) return emptyList()
            val rdataEnd = offset + rdLength

            if (rrClass == CLASS_IN) {
                when (type) {
                    Rfc8484DohDns.TYPE_A -> if (rdLength == 4) {
                        val addr = InetAddress.getByAddress(hostname, packet.copyOfRange(offset, rdataEnd))
                        answers += AnswerRecord(owner.name, type, address = addr)
                    }
                    Rfc8484DohDns.TYPE_AAAA -> if (rdLength == 16) {
                        val addr = InetAddress.getByAddress(hostname, packet.copyOfRange(offset, rdataEnd))
                        answers += AnswerRecord(owner.name, type, address = addr)
                    }
                    TYPE_CNAME -> {
                        val cname = readName(packet, offset) ?: return emptyList()
                        if (cname.nextOffset != rdataEnd) return emptyList()
                        answers += AnswerRecord(owner.name, type, cname = cname.name)
                    }
                }
            }
            offset = rdataEnd
        }

        val reachableNames = mutableSetOf(expectedName)
        repeat(MAX_CNAME_HOPS) {
            val aliases = answers.asSequence()
                .filter { it.type == TYPE_CNAME && it.owner in reachableNames }
                .mapNotNull(AnswerRecord::cname)
                .toList()
            if (aliases.isEmpty()) return@repeat
            reachableNames.addAll(aliases)
        }
        return answers.asSequence()
            .filter { it.owner in reachableNames && it.type == qtype }
            .mapNotNull(AnswerRecord::address)
            .toList()
    }

    private fun normalizeName(hostname: String): String? {
        val normalized = hostname.trim().trimEnd('.').lowercase(Locale.ROOT)
        return normalized.takeIf { it.isNotEmpty() && it.length <= 253 }
    }

    private fun readName(packet: ByteArray, start: Int): ParsedName? {
        var offset = start
        var nextOffset = -1
        var pointerHops = 0
        var expandedLength = 0
        val visitedPointers = HashSet<Int>()
        val labels = ArrayList<String>()
        while (offset in packet.indices) {
            val len = packet[offset].toInt() and 0xFF
            when {
                len == 0 -> {
                    val name = labels.joinToString(".")
                    return ParsedName(name, if (nextOffset >= 0) nextOffset else offset + 1)
                }
                (len and 0xC0) == 0xC0 -> {
                    if (offset + 1 >= packet.size) return null
                    val pointer = ((len and 0x3F) shl 8) or (packet[offset + 1].toInt() and 0xFF)
                    if (pointer < HEADER_SIZE || pointer >= offset || pointer >= packet.size ||
                        pointerHops >= MAX_NAME_POINTER_HOPS || !visitedPointers.add(pointer)
                    ) {
                        return null
                    }
                    if (nextOffset < 0) nextOffset = offset + 2
                    offset = pointer
                    pointerHops++
                }
                (len and 0xC0) != 0 || len > MAX_LABEL_BYTES || offset + 1 + len > packet.size -> return null
                else -> {
                    val labelBytes = packet.copyOfRange(offset + 1, offset + 1 + len)
                    if (labelBytes.any { (it.toInt() and 0x80) != 0 }) return null
                    val label = String(labelBytes, Charsets.US_ASCII).lowercase(Locale.ROOT)
                    labels += label
                    expandedLength += len + if (labels.size > 1) 1 else 0
                    if (expandedLength > 253) return null
                    offset += 1 + len
                }
            }
        }
        return null
    }

    private const val TYPE_CNAME = 5
    private const val MIN_ANSWER_BYTES = 11
    private const val MAX_CNAME_HOPS = 16
    private const val MAX_NAME_POINTER_HOPS = 16

    private fun readU16(bytes: ByteArray, offset: Int): Int =
        ((bytes[offset].toInt() and 0xFF) shl 8) or (bytes[offset + 1].toInt() and 0xFF)
}
