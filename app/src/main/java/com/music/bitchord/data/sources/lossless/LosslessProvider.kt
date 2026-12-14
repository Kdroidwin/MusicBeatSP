package com.music.bitchord.data.sources.lossless

import com.music.bitchord.data.Http
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.sources.SourceConfig
import com.music.bitchord.data.sources.SourceHealth
import com.music.bitchord.data.sources.SourceKind
import com.music.bitchord.data.sources.SourceRegistry
import com.music.bitchord.data.sources.SourceStream
import com.music.bitchord.data.sources.StreamFormat
import com.music.bitchord.data.sources.StreamRequest
import com.music.bitchord.data.sources.MusicSource
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.playback.StreamContainer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Tidal and Qobuz catalogue/stream adapters, based on Laya's GPL-3.0 provider integration.
 * Public catalogues are queried directly; lossless stream URLs are negotiated through Zarz.
 */
internal sealed class LosslessProvider(
    val kind: SourceKind,
    val brokerProviderId: String,
    val appVersion: String,
) {
    val session = ZarzSession(brokerProviderId, appVersion)

    abstract suspend fun search(query: String, limit: Int): List<Song>
    abstract suspend fun stream(trackId: String): SourceStream?

    protected suspend fun ticket(provider: String, resource: String): String {
        val response = session.post(
            "/tickets",
            JSONObject()
                .put("capability", "download_ticket")
                .put("provider", provider)
                .put("resource_hash", ZarzSession.sha256Hex("$provider:track:${resource.lowercase(Locale.ROOT)}")),
        )
        return response.optString("ticket_id").ifBlank { response.optString("ticket") }
            .takeIf(String::isNotBlank)
            ?: throw ZarzRequestException("Zarz returned no stream ticket")
    }

    protected fun song(
        id: String,
        title: String,
        artist: String,
        album: String?,
        durationSec: Int?,
        coverUrl: String?,
        explicit: Boolean,
    ) = Song(
        videoId = id, // LosslessMusicSource wraps it in the configured-source id.
        title = title,
        artist = artist.ifBlank { "Unknown Artist" },
        albumName = album,
        thumbnailUrl = coverUrl,
        durationText = durationSec?.let { "${it / 60}:${(it % 60).toString().padStart(2, '0')}" },
        sourceQuality = "LOSSLESS",
        isExplicit = explicit,
    )

    protected fun validatedStreamUrl(value: String): String? = value.toHttpUrlOrNull()
        ?.takeIf { it.isHttps }
        ?.toString()

    companion object {
        private val JSON_TYPE = "application/json; charset=utf-8".toMediaType()
        private val FORM_TYPE = "application/x-www-form-urlencoded".toMediaType()
        private val jsonClient = Http.lyricsClient.newBuilder()
            .callTimeout(30, TimeUnit.SECONDS)
            .build()
        private const val MAX_JSON_BYTES = 4 * 1024 * 1024

        val Tidal: LosslessProvider = TidalProvider()
        val Qobuz: LosslessProvider = QobuzProvider()

        fun forKind(kind: SourceKind): LosslessProvider? = when (kind) {
            SourceKind.TIDAL -> Tidal
            SourceKind.QOBUZ -> Qobuz
            else -> null
        }

        fun reloadAll() {
            Tidal.session.reload()
            Qobuz.session.reload()
        }

        private suspend fun requestJson(
            url: String,
            headers: Map<String, String> = emptyMap(),
            method: String = "GET",
            body: String? = null,
            bodyType: okhttp3.MediaType = JSON_TYPE,
        ): JSONObject = withContext(Dispatchers.IO) {
            if (AppSettings.offlineMode.value) throw IOException("Offline mode is enabled")
            val parsed = url.toHttpUrlOrNull()?.takeIf { it.isHttps }
                ?: throw IOException("Provider returned an invalid HTTPS URL")
            val request = Request.Builder().url(parsed)
                .header("Accept", "application/json")
                .header("User-Agent", "Mornye/5.4.0")
                .apply { headers.forEach { (key, value) -> header(key, value) } }
                .apply {
                    if (method == "POST") post(body.orEmpty().toRequestBody(bodyType)) else get()
                }
                .build()
            jsonClient.newCall(request).execute().use { response ->
                val responseText = Http.readBoundedUtf8(response.body, MAX_JSON_BYTES).orEmpty()
                if (!response.isSuccessful) {
                    // Do not include the URL or provider body in errors: URLs can contain signed tokens.
                    throw ZarzRequestException("Provider request failed (HTTP ${response.code})")
                }
                runCatching { JSONObject(responseText) }
                    .getOrElse { throw ZarzRequestException("Provider returned invalid JSON") }
            }
        }

        private suspend fun requestRaw(
            url: String,
            headers: Map<String, String> = emptyMap(),
            body: String,
        ): JSONObject = requestJson(url, headers, "POST", body, FORM_TYPE)

        private fun objectAt(parent: JSONObject?, key: String): JSONObject? = parent?.optJSONObject(key)
        private fun arrayAt(parent: JSONObject?, key: String): JSONArray? = parent?.optJSONArray(key)
        private fun JSONArray.objects(): Sequence<JSONObject> = (0 until length()).asSequence().mapNotNull(::optJSONObject)

        private class TidalProvider : LosslessProvider(SourceKind.TIDAL, "tidal", "tidal-web@1.2.5") {
            private val tokenMutex = Mutex()
            private var token = ""
            private var tokenExpiryMs = 0L

            suspend fun accessToken(): String = tokenMutex.withLock {
                if (token.isNotBlank() && System.currentTimeMillis() < tokenExpiryMs) return@withLock token
                val clientId = "txNoH4kkV41MfH25"
                val clientSecret = "dQjy0MinCEvxi1O4UmxvxWnDjt4cgHBPw8ll6nYBk98="
                val encodedSecret = java.net.URLEncoder.encode(clientSecret, Charsets.UTF_8.name())
                val response = requestRaw(
                    "https://auth.tidal.com/v1/oauth2/token",
                    body = "client_id=$clientId&client_secret=$encodedSecret&grant_type=client_credentials",
                )
                token = response.optString("access_token").ifBlank {
                    throw ZarzRequestException("Tidal returned no catalogue token")
                }
                val ttl = response.optLong("expires_in", 3600L).coerceAtLeast(120L)
                tokenExpiryMs = System.currentTimeMillis() + (ttl - 60L).coerceAtLeast(60L) * 1000L
                token
            }

            override suspend fun search(query: String, limit: Int): List<Song> {
                val url = "https://tidal.com/v1/search/tracks".toHttpUrlOrNull()!!.newBuilder()
                    .addQueryParameter("query", query.take(256))
                    .addQueryParameter("limit", limit.coerceIn(1, 50).toString())
                    .addQueryParameter("offset", "0")
                    .addQueryParameter("countryCode", "US")
                    .addQueryParameter("locale", "en_US")
                    .addQueryParameter("deviceType", "BROWSER")
                    .build().toString()
                val response = requestJson(url, mapOf("Authorization" to "Bearer ${accessToken()}"))
                val items = response.optJSONArray("items") ?: return emptyList()
                return items.objects().mapNotNull { track ->
                    if (track.has("streamReady") && !track.optBoolean("streamReady", true)) return@mapNotNull null
                    val id = track.optString("id").takeIf { it.matches(ID_PATTERN) } ?: return@mapNotNull null
                    val title = track.optString("title").trim().ifBlank { return@mapNotNull null }
                    val version = track.optString("version").trim()
                    val artists = track.optJSONArray("artists")?.objects()?.map { it.optString("name") }
                        ?.filter(String::isNotBlank)?.joinToString(", ")
                        .orEmpty().ifBlank { track.optJSONObject("artist")?.optString("name").orEmpty() }
                    val album = track.optJSONObject("album")
                    val cover = album?.optString("cover")?.takeIf(String::isNotBlank)
                        ?.let { "https://resources.tidal.com/images/${it.replace('-', '/')}/640x640.jpg" }
                    song(id, title + if (version.isNotBlank()) " ($version)" else "", artists,
                        album?.optString("title"), track.optInt("duration").takeIf { it > 0 }, cover,
                        track.optBoolean("explicit"))
                }.take(limit).toList()
            }

            override suspend fun stream(trackId: String): SourceStream? {
                if (!trackId.matches(ID_PATTERN)) return null
                val ticket = ticket("tid", trackId)
                val response = session.post(
                    "/dl/tid",
                    JSONObject().put("id", trackId).put("quality", "LOSSLESS"),
                    mapOf("X-Zarz-Ticket" to ticket),
                )
                val data = response.optJSONObject("data") ?: return null
                if (data.optString("assetPresentation").equals("PREVIEW", ignoreCase = true)) return null
                val manifest = runCatching { java.util.Base64.getDecoder().decode(data.optString("manifest")).toString(Charsets.UTF_8) }
                    .getOrNull() ?: return null
                val format = StreamFormat("flac", sampleRateHz = data.optInt("sampleRate").takeIf { it > 0 }, bitDepth = data.optInt("bitDepth").takeIf { it > 0 })
                if (!manifest.trimStart().startsWith('{')) {
                    val local = LosslessMusicSource.saveDashManifest("tidal-$trackId", manifest) ?: return null
                    StreamContainer.declare(local, "dash")
                    return SourceStream(local, format, localDashManifest = true)
                }
                val manifestJson = runCatching { JSONObject(manifest) }.getOrNull() ?: return null
                val url = manifestJson.optJSONArray("urls")?.optString(0).orEmpty()
                val safeUrl = validatedStreamUrl(url) ?: return null
                val mime = manifestJson.optString("mimeType").lowercase(Locale.ROOT)
                val streamFormat = if (mime.contains("flac") || mime.isBlank()) format else format.copy(codec = mime.substringAfter('/'))
                return SourceStream(safeUrl, streamFormat, publicInternetOnly = true)
            }
        }

        private class QobuzProvider : LosslessProvider(SourceKind.QOBUZ, "qobuz", "qobuz-web@1.2.21") {
            override suspend fun search(query: String, limit: Int): List<Song> {
                val encoded = java.net.URLEncoder.encode(query.take(256), Charsets.UTF_8.name())
                val response = runCatching {
                    session.get("/qbz/track/search?query=$encoded&limit=${limit.coerceIn(1, 50)}&offset=0&app_id=798273057")
                }.getOrElse { error ->
                    if (error is ZarzVerificationRequired) throw error
                    requestJson(
                        "https://www.qobuz.com/api.json/0.2/track/search?query=$encoded&limit=${limit.coerceIn(1, 50)}&offset=0",
                        mapOf("X-App-Id" to "735532640"),
                    )
                }
                val items = response.optJSONObject("tracks")?.optJSONArray("items") ?: return emptyList()
                return items.objects().mapNotNull { track ->
                    if (track.has("streamable") && !track.optBoolean("streamable", true)) return@mapNotNull null
                    val id = track.optString("id").takeIf { it.matches(ID_PATTERN) } ?: return@mapNotNull null
                    val title = track.optString("title").trim().ifBlank { return@mapNotNull null }
                    val version = track.optString("version").trim()
                    val album = track.optJSONObject("album")
                    val artist = track.optJSONObject("performer")?.optString("name")
                        ?.takeIf(String::isNotBlank)
                        ?: album?.optJSONObject("artist")?.optString("name").orEmpty()
                    val image = album?.optJSONObject("image")?.optString("large")?.takeIf(String::isNotBlank)
                    song(id, title + if (version.isNotBlank()) " ($version)" else "", artist,
                        album?.optString("title"), track.optInt("duration").takeIf { it > 0 }, image,
                        track.optBoolean("parental_warning"))
                }.take(limit).toList()
            }

            override suspend fun stream(trackId: String): SourceStream? {
                if (!trackId.matches(ID_PATTERN)) return null
                val trackUrl = "https://open.qobuz.com/track/$trackId"
                val ticket = ticket("qbz", trackUrl)
                val response = session.post(
                    "/dl/qbz",
                    JSONObject()
                        .put("quality", "hi-res-max")
                        .put("upload_to_r2", false)
                        .put("id", trackId)
                        .put("type", "track")
                        .put("url", trackUrl),
                    mapOf("X-Zarz-Ticket" to ticket),
                )
                val nested = response.optJSONObject("data")
                val url = listOf(response, nested).asSequence().filterNotNull()
                    .flatMap { listOf("download_url", "url", "link").asSequence().map(it::optString) }
                    .firstOrNull(String::isNotBlank) ?: return null
                val safeUrl = validatedStreamUrl(url) ?: return null
                when (safeUrl.substringBefore('?').substringAfterLast('.').lowercase(Locale.ROOT)) {
                    "mpd" -> StreamContainer.declare(safeUrl, "dash")
                    "m3u8" -> StreamContainer.declare(safeUrl, "hls")
                }
                val rawRate = response.optDouble("sampling_rate", nested?.optDouble("sampling_rate") ?: Double.NaN)
                val sampleRate = rawRate.takeIf { it.isFinite() && it > 0 }
                    ?.let { if (it < 1000) (it * 1000).toInt() else it.toInt() }
                val depth = response.optInt("bit_depth", nested?.optInt("bit_depth") ?: 0).takeIf { it > 0 }
                return SourceStream(safeUrl, StreamFormat("flac", sampleRateHz = sampleRate, bitDepth = depth), publicInternetOnly = true)
            }
        }

        private val ID_PATTERN = Regex("\\d{1,20}")
    }
}

/** MusicSource wrapper so Tidal/Qobuz tracks participate in MusicBeatSP's normal search/playback ladder. */
internal class LosslessMusicSource(
    override val config: SourceConfig,
) : MusicSource, SourceRegistry.ConfigBacked {
    private val provider = LosslessProvider.forKind(config.kind)
        ?: error("Unsupported lossless provider")

    override val configId: String get() = config.id
    override val kind: SourceKind get() = config.kind
    override val displayName: String get() = config.label.ifBlank { kind.label }

    override suspend fun health(): SourceHealth = if (provider.session.verified.value) {
        SourceHealth.Ok("Verified")
    } else {
        SourceHealth.Rejected("Verification required")
    }

    override suspend fun search(query: String, limit: Int, waitForAll: Boolean): List<Song> {
        if (AppSettings.offlineMode.value || !provider.session.verified.value || query.isBlank()) return emptyList()
        return provider.search(query.trim(), limit.coerceIn(1, 50)).map { song ->
            song.copy(videoId = SourceRegistry.trackKey(config.id, song.videoId))
        }
    }

    override suspend fun stream(trackId: String, request: StreamRequest): SourceStream? {
        if (!provider.session.verified.value || AppSettings.offlineMode.value) return null
        // These providers only return lossless tracks. Do not silently spend a lossless stream when
        // the active network quality ceiling asks for a capped rendition.
        if (request is StreamRequest.Capped) return null
        return provider.stream(trackId)
    }

    companion object {
        @Volatile private var manifestDirectory: java.io.File? = null

        fun init(context: android.content.Context) {
            val directory = java.io.File(context.cacheDir, "lossless-manifests")
            runCatching { directory.deleteRecursively() }
            runCatching { directory.mkdirs() }
            manifestDirectory = directory
        }

        fun saveDashManifest(name: String, manifest: String): String? {
            if (manifest.length !in 1..2_000_000) return null
            val directory = manifestDirectory ?: return null
            val safeName = name.replace(Regex("[^A-Za-z0-9_-]"), "_").take(80)
            val file = java.io.File(directory, "$safeName-${java.util.UUID.randomUUID()}.mpd")
            return runCatching {
                if (!directory.exists() && !directory.mkdirs()) return null
                file.writeText(manifest, Charsets.UTF_8)
                android.net.Uri.fromFile(file).toString()
            }.getOrNull()
        }
    }
}
