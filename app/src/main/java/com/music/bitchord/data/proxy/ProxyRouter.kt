package com.music.bitchord.data.proxy

import okhttp3.Authenticator
import okhttp3.Credentials
import okhttp3.Dns
import okhttp3.Interceptor
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.PasswordAuthentication
import java.net.Proxy
import java.net.ProxySelector
import java.net.SocketAddress
import java.net.URI
import java.net.URL
import java.net.URLConnection
import java.net.Authenticator as JavaAuthenticator

/** An enabled but unusable proxy must fail instead of falling back to direct traffic. */
class ProxyConfigurationException(message: String) : java.net.ProtocolException(message)

/** Central route for app HTTP clients. The default is the existing direct route. */
object ProxyRouter {
    @Volatile
    private var global: ProxyConfig = ProxyConfig()

    private val failClosedProxy = Proxy(
        Proxy.Type.HTTP,
        InetSocketAddress.createUnresolved("proxy-misconfigured.invalid", 9),
    )

    val selector: ProxySelector = object : ProxySelector() {
        override fun select(uri: URI?): List<Proxy> {
            if (uri == null) return listOf(Proxy.NO_PROXY)
            return try {
                listOf(proxyFor(uri))
            } catch (_: ProxyConfigurationException) {
                // The application interceptor below reports the useful error.
                // This fallback also prevents any route from going direct if
                // an OkHttp caller skips application interceptors.
                listOf(failClosedProxy)
            }
        }

        override fun connectFailed(uri: URI?, sa: SocketAddress?, ioe: IOException?) = Unit
    }

    /** Guard every request before OkHttp plans a route, including redirects. */
    val failClosedInterceptor: Interceptor = Interceptor { chain ->
        proxyFor(chain.request().url.toUri())
        chain.proceed(chain.request())
    }

    /** Only answer an HTTP 407 from the endpoint currently configured by the user. */
    val proxyAuthenticator: Authenticator = Authenticator { route, response ->
        val config = global.normalized()
        val proxy = route?.proxy ?: return@Authenticator null
        if (!config.enabled || config.protocol == ProxyProtocol.SOCKS5 ||
            config.username.isEmpty() || response.request.header("Proxy-Authorization") != null ||
            !isConfiguredProxy(proxy, config)
        ) return@Authenticator null

        response.request.newBuilder()
            .header("Proxy-Authorization", Credentials.basic(config.username, config.password))
            .build()
    }

    private val javaProxyAuthenticator = object : JavaAuthenticator() {
        override fun getPasswordAuthentication(): PasswordAuthentication? {
            val config = global.normalized()
            if (!config.enabled || config.username.isEmpty()) return null
            if (requestingPort != config.port || !normalizeProxyHost(requestingHost.orEmpty())
                    .equals(normalizeProxyHost(config.host), ignoreCase = true)
            ) return null
            // SOCKS authentication is requested by the socket implementation;
            // HTTP URL connections identify it as a proxy challenge.
            if (config.protocol != ProxyProtocol.SOCKS5 &&
                requestingRequestorType != JavaAuthenticator.RequestorType.PROXY
            ) return null
            return PasswordAuthentication(config.username, config.password.toCharArray())
        }
    }

    @Volatile
    private var javaAuthenticatorInstalled = false

    /** Applies a new global route. The caller evicts idle pooled connections after this returns. */
    fun setGlobal(config: ProxyConfig): Boolean {
        val normalized = config.normalized()
        if (global == normalized) return false
        global = normalized
        installJavaAuthenticatorIfNeeded()
        return true
    }

    /** Whether the URL should use the configured proxy, or direct transport when disabled. */
    fun proxyFor(uri: URI): Proxy {
        val scheme = uri.scheme?.lowercase()
        if (scheme != "http" && scheme != "https") return Proxy.NO_PROXY
        val config = global.normalized()
        if (!config.enabled) return Proxy.NO_PROXY
        val invalid = config.validationError(requireConfigured = true)
        if (invalid != null) throw ProxyConfigurationException("Proxy is enabled but invalid: $invalid")
        return config.toJavaProxy()
    }

    /** True only for the proxy endpoint the user has explicitly configured. */
    fun isConfiguredProxy(proxy: Proxy?): Boolean {
        if (proxy == null || proxy == Proxy.NO_PROXY) return false
        return isConfiguredProxy(proxy, global.normalized())
    }

    fun isConfiguredProxyHost(hostname: String): Boolean {
        val config = global.normalized()
        return config.enabled && config.isConfigured &&
            normalizeProxyHost(hostname).equals(normalizeProxyHost(config.host), ignoreCase = true)
    }

    /** Preserve public-address DNS checks while resolving a user-selected proxy endpoint. */
    fun dns(fallback: Dns): Dns = Dns { hostname ->
        if (isConfiguredProxyHost(hostname)) Dns.SYSTEM.lookup(hostname) else fallback.lookup(hostname)
    }

    /** Open URLConnection-based legacy integrations through the same global route. */
    fun openConnection(url: URL): URLConnection {
        val proxy = proxyFor(url.toURI())
        return if (proxy == Proxy.NO_PROXY) url.openConnection() else url.openConnection(proxy)
    }

    private fun isConfiguredProxy(proxy: Proxy, config: ProxyConfig): Boolean {
        if (!config.enabled || !config.isConfigured) return false
        val address = proxy.address() as? InetSocketAddress ?: return false
        if (address.port != config.port) return false
        val configuredHost = normalizeProxyHost(config.host)
        val routeHost = normalizeProxyHost(address.hostString)
        if (routeHost.equals(configuredHost, ignoreCase = true)) return true
        val routeAddress = address.address ?: return false
        return runCatching { InetAddress.getAllByName(configuredHost).any { it == routeAddress } }
            .getOrDefault(false)
    }

    private fun installJavaAuthenticatorIfNeeded() {
        if (javaAuthenticatorInstalled) return
        val config = global
        if (config.enabled && config.username.isNotEmpty()) {
            JavaAuthenticator.setDefault(javaProxyAuthenticator)
            javaAuthenticatorInstalled = true
        }
    }
}
