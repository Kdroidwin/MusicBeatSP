package com.music.bitchord.playback

import android.net.Uri
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.FileDataSource
import androidx.media3.datasource.TransferListener
import androidx.media3.datasource.okhttp.OkHttpDataSource
import com.music.bitchord.data.net.PublicInternetDns
import java.io.IOException
import java.util.concurrent.TimeUnit
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import com.music.bitchord.playback.dlna.DLNA_HTTP_SCHEME
import com.music.bitchord.playback.dlna.DLNA_HTTPS_SCHEME
import com.music.bitchord.playback.dlna.DlnaHttpDataSource

/** Internal request marker carried through Media3's resolving and cache layers. */
internal const val MODULE_STREAM_POLICY_HEADER = "X-MusicBeatSP-Module-Stream"
internal const val LOCAL_DASH_MANIFEST_POLICY_HEADER = "X-MusicBeatSP-Local-Dash-Manifest"
private const val MODULE_STREAM_POLICY_VALUE = "public-internet-only"
private const val LOCAL_DASH_MANIFEST_POLICY_VALUE = "app-cache-file"

/**
 * Selects a credential-free public-Internet client for module-returned stream
 * URLs while preserving the normal client for every existing playback source.
 * The selected upstream is retained across the bounded range reopenings made
 * by [ChunkedDataSource].
 */
@UnstableApi
internal class PolicyRoutingDataSource(
    private val normalFactory: DataSource.Factory,
    private val moduleFactory: DataSource.Factory,
    private val dlnaFactory: DataSource.Factory,
    private val dlnaHttpsFactory: DataSource.Factory,
) : DataSource {

    private var upstream: DataSource? = null
    private var selectedRoute: Route? = null
    private val transferListeners = mutableListOf<TransferListener>()

    override fun addTransferListener(transferListener: TransferListener) {
        transferListeners += transferListener
        upstream?.addTransferListener(transferListener)
    }

    override fun open(dataSpec: DataSpec): Long {
        val isModuleStream = dataSpec.httpRequestHeaders[MODULE_STREAM_POLICY_HEADER] == MODULE_STREAM_POLICY_VALUE
        val isLocalDashManifest = dataSpec.httpRequestHeaders[LOCAL_DASH_MANIFEST_POLICY_HEADER] == LOCAL_DASH_MANIFEST_POLICY_VALUE
        val isDlnaLanStream = dataSpec.uri.scheme.equals(DLNA_HTTP_SCHEME, ignoreCase = true)
        val isDlnaPublicHttpsStream = dataSpec.uri.scheme.equals(DLNA_HTTPS_SCHEME, ignoreCase = true)
        if (listOf(isModuleStream, isLocalDashManifest, isDlnaLanStream, isDlnaPublicHttpsStream).count { it } > 1) {
            throw IOException("A stream cannot use two data-source routes")
        }
        if (isLocalDashManifest && dataSpec.uri.scheme != "file") {
            throw IOException("A local DASH manifest must use an app file URI")
        }
        val requestedRoute = when {
            isLocalDashManifest -> Route.LOCAL_DASH_MANIFEST
            isModuleStream -> Route.PUBLIC_INTERNET
            isDlnaLanStream -> Route.DLNA_LAN_HTTP
            isDlnaPublicHttpsStream -> Route.DLNA_PUBLIC_HTTPS
            else -> Route.DEFAULT
        }
        val existingRoute = selectedRoute
        if (existingRoute != null && existingRoute != requestedRoute) {
            throw IOException("A media data source cannot change its network policy")
        }
        selectedRoute = requestedRoute

        val source = upstream ?: when (requestedRoute) {
            Route.DEFAULT -> normalFactory.createDataSource()
            Route.PUBLIC_INTERNET -> moduleFactory.createDataSource()
            // Tidal returns a DASH document which is saved to the app cache so
            // Media3 can select DashMediaSource before fetching any segments.
            // It must be opened as a file; routing it through OkHttp was the
            // reason Tidal tracks stayed in BUFFERING without ever starting.
            Route.LOCAL_DASH_MANIFEST -> FileDataSource.Factory().createDataSource()
            Route.DLNA_LAN_HTTP -> dlnaFactory.createDataSource()
            Route.DLNA_PUBLIC_HTTPS -> dlnaHttpsFactory.createDataSource()
        }
            .also { created ->
                transferListeners.forEach(created::addTransferListener)
                upstream = created
            }
        val request = if (isModuleStream || isLocalDashManifest) {
            val headers = dataSpec.httpRequestHeaders.toMutableMap().apply {
                remove(MODULE_STREAM_POLICY_HEADER)
                remove(LOCAL_DASH_MANIFEST_POLICY_HEADER)
            }
            dataSpec.buildUpon().setHttpRequestHeaders(headers).build()
        } else {
            dataSpec
        }
        val routedRequest = if (isDlnaPublicHttpsStream) {
            request.buildUpon().setUri(request.uri.buildUpon().scheme("https").build()).build()
        } else request
        return source.open(routedRequest)
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
        (upstream ?: throw IOException("Data source has not been opened")).read(buffer, offset, length)

    override fun getUri(): Uri? = upstream?.uri

    override fun getResponseHeaders(): Map<String, List<String>> = upstream?.responseHeaders.orEmpty()

    override fun close() {
        try {
            upstream?.close()
        } finally {
            upstream = null
            selectedRoute = null
        }
    }

    private enum class Route {
        DEFAULT,
        PUBLIC_INTERNET,
        LOCAL_DASH_MANIFEST,
        DLNA_LAN_HTTP,
        DLNA_PUBLIC_HTTPS,
    }

    class Factory(
        private val normalFactory: DataSource.Factory,
        private val moduleFactory: DataSource.Factory,
        private val dlnaFactory: DataSource.Factory = DlnaHttpDataSource.Factory(),
        private val dlnaHttpsFactory: DataSource.Factory = OkHttpDataSource.Factory(
            OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .callTimeout(45, TimeUnit.SECONDS)
                .retryOnConnectionFailure(false)
                .followRedirects(false)
                .followSslRedirects(false)
                .dns(PublicInternetDns)
                .addNetworkInterceptor(PublicInternetDns.publicConnectionInterceptor())
                .dispatcher(Dispatcher().apply { maxRequests = 8; maxRequestsPerHost = 4 })
                .connectionPool(ConnectionPool(2, 1, TimeUnit.MINUTES))
                .cookieJar(okhttp3.CookieJar.NO_COOKIES)
                .authenticator(okhttp3.Authenticator.NONE)
                .proxyAuthenticator(okhttp3.Authenticator.NONE)
                .build(),
        ),
    ) : DataSource.Factory {
        override fun createDataSource(): DataSource =
            PolicyRoutingDataSource(normalFactory, moduleFactory, dlnaFactory, dlnaHttpsFactory)
    }
}
