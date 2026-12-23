package com.music.bitchord.playback.dlna

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.IOException
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import java.nio.charset.StandardCharsets
import java.util.Locale

/**
 * Cleartext HTTP reader for LAN media explicitly handed to the UPnP renderer.
 * The main app keeps cleartext traffic disabled; this narrow route only accepts
 * hosts on the phone's connected LAN and only receives URIs marked by the
 * renderer after the sender's SetAVTransportURI request.
 */
@UnstableApi
internal class DlnaHttpDataSource : DataSource {
    private var socket: Socket? = null
    private var input: BufferedInputStream? = null
    private var output: BufferedOutputStream? = null
    private var requestUri: Uri? = null
    private var contentLength = C.LENGTH_UNSET.toLong()
    private var bytesRemaining = C.LENGTH_UNSET.toLong()
    private var chunked = false
    private var chunkRemaining = 0L
    private var chunkedFinished = false
    private var responseHeaders: Map<String, List<String>> = emptyMap()
    private val listeners = mutableListOf<TransferListener>()
    private var activeDataSpec: DataSpec? = null
    private var transferStarted = false

    override fun addTransferListener(transferListener: TransferListener) {
        listeners += transferListener
    }

    override fun open(dataSpec: DataSpec): Long {
        close()
        activeDataSpec = dataSpec
        listeners.forEach { it.onTransferInitializing(this, dataSpec, true) }
        val uri = dataSpec.uri
        if (!uri.scheme.equals(DLNA_HTTP_SCHEME, ignoreCase = true)) {
            throw IOException("Unsupported DLNA stream URI")
        }
        val host = uri.host?.takeIf(String::isNotBlank)
            ?: throw IOException("DLNA stream has no host")
        val authority = uri.encodedAuthority.orEmpty()
        if (authority.contains('@') || DlnaUriSafety.hasControlCharacters(authority) ||
            host.any { it.code <= 0x20 || it.code >= 0x7f }
        ) {
            throw IOException("DLNA stream authority contains invalid characters")
        }
        val path = DlnaUriSafety.requestTarget(uri)
            ?: throw IOException("DLNA URI contains characters invalid in an HTTP request target")
        val port = if (uri.port > 0) uri.port else 80
        val address = DlnaLanAddress.resolveLocalLanAddress(host)
            ?: throw IOException("DLNA host is not on the connected local network")
        var connection: Socket? = null
        try {
            connection = Socket().apply {
                tcpNoDelay = true
                connect(InetSocketAddress(address, port), CONNECT_TIMEOUT_MS)
                soTimeout = READ_TIMEOUT_MS
            }
            val source = BufferedInputStream(connection.getInputStream(), 32 * 1024)
            val sink = BufferedOutputStream(connection.getOutputStream(), 8 * 1024)
            val hostHeader = if (port == 80) host else "$host:$port"
            val headers = linkedMapOf(
                "Host" to hostHeader,
                "User-Agent" to "MusicBeatSP/3.5.1 UPnP-Renderer",
                "Accept" to "*/*",
                "Accept-Encoding" to "identity",
                "Connection" to "close",
            )
            if (dataSpec.position > 0 || dataSpec.length != C.LENGTH_UNSET.toLong()) {
                val end = if (dataSpec.length == C.LENGTH_UNSET.toLong()) "" else
                    (dataSpec.position + dataSpec.length - 1).coerceAtLeast(dataSpec.position).toString()
                headers["Range"] = "bytes=${dataSpec.position}-$end"
            }
            sink.write("GET $path HTTP/1.1\r\n".toByteArray(StandardCharsets.ISO_8859_1))
            headers.forEach { (name, value) ->
                sink.write("$name: $value\r\n".toByteArray(StandardCharsets.ISO_8859_1))
            }
            sink.write("\r\n".toByteArray(StandardCharsets.ISO_8859_1))
            sink.flush()

            val status = readAsciiLine(source)?.split(' ')?.getOrNull(1)?.toIntOrNull()
                ?: throw IOException("Invalid response from DLNA media host")
            val received = linkedMapOf<String, MutableList<String>>()
            var headerBytes = 0
            var headerCount = 0
            while (true) {
                val line = readAsciiLine(source) ?: throw IOException("Incomplete DLNA response headers")
                headerBytes += line.length + 2
                headerCount++
                if (headerBytes > MAX_HEADER_BYTES || headerCount > MAX_HEADER_COUNT) {
                    throw IOException("DLNA response headers are too large")
                }
                if (line.isEmpty()) break
                val separator = line.indexOf(':')
                if (separator <= 0) continue
                val name = line.substring(0, separator).trim().lowercase(Locale.ROOT)
                received.getOrPut(name) { mutableListOf() }.add(line.substring(separator + 1).trim())
            }
            if (status !in 200..299) throw IOException("DLNA media host returned HTTP $status")
            val contentRange = received["content-range"]?.firstOrNull()
            val rangeBodyLength = contentRange?.substringAfter("bytes ", "")?.substringBefore('/')
                ?.split('-', limit = 2)?.takeIf { it.size == 2 }
                ?.let { (start, end) -> (end.toLongOrNull() ?: -1L) - (start.toLongOrNull() ?: 0L) + 1L }
                ?.takeIf { it >= 0L }
            val responseBodyLength = received["content-length"]?.firstOrNull()?.toLongOrNull()?.takeIf { it >= 0L }
                ?: rangeBodyLength
                ?: C.LENGTH_UNSET.toLong()
            contentLength = contentRange?.substringAfter('/')?.toLongOrNull()
                ?: received["content-length"]?.firstOrNull()?.toLongOrNull()?.takeIf { it >= 0L }
                ?: C.LENGTH_UNSET.toLong()
            chunked = received["transfer-encoding"]?.any { it.contains("chunked", true) } == true
            chunkRemaining = 0L
            chunkedFinished = false
            responseHeaders = received.mapValues { it.value.toList() }
            socket = connection
            input = source
            output = sink
            requestUri = uri
            transferStarted = true
            listeners.forEach { it.onTransferStart(this, dataSpec, true) }

            if (status == 200 && dataSpec.position > 0) {
                bytesRemaining = responseBodyLength
                var skipped = 0L
                val discard = ByteArray(8 * 1024)
                while (skipped < dataSpec.position) {
                    val count = read(discard, 0, minOf(discard.size.toLong(), dataSpec.position - skipped).toInt())
                    if (count == C.RESULT_END_OF_INPUT) throw IOException("DLNA server could not seek to requested position")
                    skipped += count
                }
                bytesRemaining = limitedLength(
                    if (responseBodyLength == C.LENGTH_UNSET.toLong()) responseBodyLength else (responseBodyLength - dataSpec.position).coerceAtLeast(0L),
                    dataSpec.length,
                )
            } else {
                bytesRemaining = limitedLength(responseBodyLength, dataSpec.length)
            }
            return bytesRemaining
        } catch (error: Exception) {
            if (connection != null && socket == null) runCatching { connection.close() }
            close()
            if (error is IOException) throw error
            throw IOException("Could not open DLNA media stream", error)
        }
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (bytesRemaining == 0L) return C.RESULT_END_OF_INPUT
        val source = input ?: throw IOException("DLNA data source is not open")
        if (chunked) {
            if (chunkRemaining == 0L && !readNextChunk(source)) return C.RESULT_END_OF_INPUT
            val requested = minOf(length.toLong(), chunkRemaining, bytesRemaining.takeIf { it >= 0L } ?: Long.MAX_VALUE).toInt()
            val count = source.read(buffer, offset, requested)
            if (count < 0) throw IOException("DLNA chunk ended unexpectedly")
            chunkRemaining -= count
            if (bytesRemaining >= 0L) bytesRemaining -= count
            activeDataSpec?.let { spec -> listeners.forEach { it.onBytesTransferred(this, spec, true, count) } }
            if (chunkRemaining == 0L) consumeCrlf(source)
            return count
        }
        val requested = minOf(length.toLong(), bytesRemaining.takeIf { it >= 0L } ?: Long.MAX_VALUE).toInt()
        val count = source.read(buffer, offset, requested)
        if (count < 0) {
            if (bytesRemaining > 0L) throw IOException("DLNA media stream ended early")
            return C.RESULT_END_OF_INPUT
        }
        if (bytesRemaining >= 0L) bytesRemaining -= count
        activeDataSpec?.let { spec -> listeners.forEach { it.onBytesTransferred(this, spec, true, count) } }
        return count
    }

    private fun readNextChunk(source: BufferedInputStream): Boolean {
        if (chunkedFinished) return false
        val line = readAsciiLine(source) ?: throw IOException("Invalid chunked DLNA response")
        val size = line.substringBefore(';').trim().toLongOrNull(16)
            ?: throw IOException("Invalid chunk size in DLNA response")
        if (size == 0L) {
            var trailerBytes = 0
            var trailerCount = 0
            while (true) {
                val trailer = readAsciiLine(source) ?: throw IOException("Incomplete DLNA chunk trailers")
                trailerBytes += trailer.length + 2
                trailerCount++
                if (trailerBytes > MAX_HEADER_BYTES || trailerCount > MAX_HEADER_COUNT) {
                    throw IOException("DLNA chunk trailers are too large")
                }
                if (trailer.isEmpty()) break
            }
            chunkedFinished = true
            bytesRemaining = 0L
            return false
        }
        chunkRemaining = size
        return true
    }

    private fun consumeCrlf(source: BufferedInputStream) {
        if (source.read() != '\r'.code || source.read() != '\n'.code) {
            throw IOException("Invalid chunk terminator in DLNA response")
        }
    }

    override fun getUri(): Uri? = requestUri

    override fun getResponseHeaders(): Map<String, List<String>> = responseHeaders

    override fun close() {
        runCatching { input?.close() }
        runCatching { output?.close() }
        runCatching { socket?.close() }
        socket = null
        input = null
        output = null
        requestUri = null
        val endedDataSpec = activeDataSpec
        activeDataSpec = null
        if (transferStarted && endedDataSpec != null) listeners.forEach { it.onTransferEnd(this, endedDataSpec, true) }
        transferStarted = false
        contentLength = C.LENGTH_UNSET.toLong()
        bytesRemaining = C.LENGTH_UNSET.toLong()
        chunked = false
        chunkRemaining = 0L
        chunkedFinished = false
        responseHeaders = emptyMap()
    }

    private fun readAsciiLine(source: BufferedInputStream): String? {
        val line = StringBuilder()
        while (line.length < MAX_HEADER_LINE) {
            val next = source.read()
            if (next < 0) return if (line.isEmpty()) null else line.toString()
            if (next == '\n'.code) return line.toString().removeSuffix("\r")
            line.append(next.toChar())
        }
        throw IOException("DLNA response header is too long")
    }

    private fun limitedLength(responseLength: Long, requestedLength: Long): Long = when {
        requestedLength == C.LENGTH_UNSET.toLong() -> responseLength
        responseLength == C.LENGTH_UNSET.toLong() -> requestedLength
        else -> minOf(responseLength, requestedLength)
    }

    class Factory : DataSource.Factory {
        override fun createDataSource(): DataSource = DlnaHttpDataSource()
    }

    private companion object {
        const val CONNECT_TIMEOUT_MS = 12_000
        const val READ_TIMEOUT_MS = 30_000
        const val MAX_HEADER_LINE = 16 * 1024
        const val MAX_HEADER_BYTES = 64 * 1024
        const val MAX_HEADER_COUNT = 128
    }
}

internal const val DLNA_HTTP_SCHEME = "musicbeatdlna"
/** Marker routed through a credential-free, public-DNS-only HTTPS client. */
internal const val DLNA_HTTPS_SCHEME = "musicbeatdlnahttps"

internal object DlnaUriSafety {
    private const val MAX_REQUEST_TARGET_LENGTH = 8_192

    fun hasControlCharacters(value: String): Boolean {
        if (value.any { char -> char.code in 0x00..0x1f || char.code in 0x7f..0x9f }) return true
        var index = 0
        while (index + 2 < value.length) {
            if (value[index] == '%') {
                val firstByte = value.substring(index + 1, index + 3).toIntOrNull(16)
                if (firstByte != null && (firstByte in 0x00..0x1f || firstByte in 0x7f..0x9f)) return true
                if (firstByte == 0xc2 && index + 5 < value.length && value[index + 3] == '%') {
                    val secondByte = value.substring(index + 4, index + 6).toIntOrNull(16)
                    if (secondByte != null && secondByte in 0x80..0x9f) return true
                }
                index++
            } else {
                index++
            }
        }
        return false
    }

    /** Returns an origin-form target safe to place directly in an HTTP/1.1 request line. */
    fun requestTarget(uri: Uri): String? {
        val path = uri.encodedPath?.takeIf(String::isNotEmpty) ?: "/"
        if (!path.startsWith('/')) return null
        val target = uri.encodedQuery?.let { "$path?$it" } ?: path
        if (target.length > MAX_REQUEST_TARGET_LENGTH || hasControlCharacters(target) ||
            target.any { it.code <= 0x20 || it.code in 0x7f..0x9f || it.code > 0x7e }
        ) return null
        return target
    }

    fun isForbiddenAddress(address: InetAddress): Boolean =
        address.isAnyLocalAddress || address.isLoopbackAddress || address.isLinkLocalAddress || address.isMulticastAddress
}

internal object DlnaLanAddress {
    @Volatile
    private var activeInterface: NetworkInterface? = null

    fun bind(networkInterface: NetworkInterface?) {
        activeInterface = networkInterface
    }

    fun resolveLocalLanAddress(host: String): InetAddress? {
        val addresses = runCatching { InetAddress.getAllByName(host).toList() }.getOrDefault(emptyList())
        val iface = activeInterface ?: return null
        return addresses.firstOrNull { candidate ->
            candidate is Inet4Address && !DlnaUriSafety.isForbiddenAddress(candidate) && runCatching {
                iface.isUp && !iface.isLoopback && !iface.isVirtual && iface.interfaceAddresses.any { entry ->
                    val local = entry.address
                    local is Inet4Address && !DlnaUriSafety.isForbiddenAddress(local) &&
                        inPrefix(local.address, candidate.address, entry.networkPrefixLength.toInt())
                }
            }.getOrDefault(false)
        }
    }

    private fun inPrefix(local: ByteArray, other: ByteArray, prefixLength: Int): Boolean {
        if (local.size != other.size || prefixLength !in 0..(local.size * 8)) return false
        val wholeBytes = prefixLength / 8
        val partialBits = prefixLength % 8
        for (index in 0 until wholeBytes) if (local[index] != other[index]) return false
        if (partialBits == 0 || wholeBytes >= local.size) return true
        val mask = (0xFF shl (8 - partialBits)) and 0xFF
        return (local[wholeBytes].toInt() and 0xFF and mask) == (other[wholeBytes].toInt() and 0xFF and mask)
    }
}
