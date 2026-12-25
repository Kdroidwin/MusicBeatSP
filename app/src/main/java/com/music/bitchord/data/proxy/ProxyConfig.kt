package com.music.bitchord.data.proxy

import java.net.Inet6Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Proxy

/** Protocol spoken by the configured proxy. HTTPS destinations use CONNECT. */
enum class ProxyProtocol { HTTP, HTTPS, SOCKS5 }

enum class ProxyValidationError { HOST_REQUIRED, HOST_INVALID, PORT_REQUIRED, PORT_INVALID }

/** App-wide proxy endpoint. The password is persisted separately in AuthStore. */
data class ProxyConfig(
    val enabled: Boolean = false,
    val protocol: ProxyProtocol = ProxyProtocol.HTTP,
    val host: String = "",
    val port: Int = 0,
    val username: String = "",
    val password: String = "",
) {
    fun normalized(): ProxyConfig = copy(host = normalizeProxyHost(host), username = username.trim())

    fun validationError(requireConfigured: Boolean = enabled): ProxyValidationError? {
        if (!requireConfigured) return null
        if (host.isBlank()) return ProxyValidationError.HOST_REQUIRED
        if (!isValidProxyHost(host)) return ProxyValidationError.HOST_INVALID
        if (port == 0) return ProxyValidationError.PORT_REQUIRED
        if (port !in 1..65535) return ProxyValidationError.PORT_INVALID
        return null
    }

    val isConfigured: Boolean get() = validationError(requireConfigured = true) == null

    fun toJavaProxy(): Proxy = Proxy(
        if (protocol == ProxyProtocol.SOCKS5) Proxy.Type.SOCKS else Proxy.Type.HTTP,
        InetSocketAddress.createUnresolved(normalizeProxyHost(host), port),
    )

    override fun toString(): String =
        "ProxyConfig(enabled=$enabled, protocol=$protocol, host=$host, port=$port, " +
            "username=${if (username.isEmpty()) "" else "***"}, " +
            "password=${if (password.isEmpty()) "" else "***"})"
}

fun normalizeProxyHost(raw: String): String {
    val value = raw.trim()
    val unwrapped = if (value.startsWith("[") && value.endsWith("]")) {
        value.substring(1, value.length - 1)
    } else {
        value
    }
    return unwrapped.trimEnd('.')
}

/** Validate names without doing DNS work while the user edits settings. */
fun isValidProxyHost(raw: String): Boolean {
    val host = normalizeProxyHost(raw).trimEnd('.')
    if (host.isEmpty() || host.length > 253) return false
    if (host.contains(':')) return runCatching { InetAddress.getByName(host) is Inet6Address }.getOrDefault(false)

    val labels = host.split('.')
    if (labels.any { label ->
            label.isEmpty() || label.length > 63 ||
                !label.first().isAsciiLetterOrDigit() || !label.last().isAsciiLetterOrDigit() ||
                label.any { !it.isAsciiLetterOrDigit() && it != '-' }
        }
    ) return false

    if (labels.all { label -> label.all(Char::isDigit) }) {
        return labels.size == 4 && labels.all { label -> label.toIntOrNull()?.let { it in 0..255 } == true }
    }
    return true
}

private fun Char.isAsciiLetterOrDigit(): Boolean =
    this in 'a'..'z' || this in 'A'..'Z' || this in '0'..'9'
