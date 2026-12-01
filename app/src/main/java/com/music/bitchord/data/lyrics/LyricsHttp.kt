package com.music.bitchord.data.lyrics

import com.music.bitchord.data.Http
import kotlinx.serialization.json.Json
import okhttp3.FormBody
import okhttp3.Request
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

/**
 * Shared plumbing for the lyric providers.
 *
 * They are all raced against each other by [LyricsRepository], so a provider
 * that hangs holds up the whole lookup. [LYRICS_TIMEOUT_SECONDS] is deliberately
 * far shorter than [Http]'s stream-oriented timeouts: a lyric that arrives
 * after the second chorus is of no use to anyone, and the fallbacks behind it
 * are the better answer.
 */
private const val LYRICS_TIMEOUT_SECONDS = 6L
private const val MAX_LYRICS_RESPONSE_BYTES = 2 * 1024 * 1024

internal const val LYRICS_AGENT = "BitChord (https://github.com/bitchord)"

internal val lyricsJson = Json { ignoreUnknownKeys = true; isLenient = true }

private val client by lazy {
    // Lyrics providers use a credential-free client: the player client adds
    // WebDAV auth for media playback, and lyric endpoints must never inherit it.
    Http.lyricsClient.newBuilder()
        .callTimeout(LYRICS_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .connectTimeout(3, TimeUnit.SECONDS)
        .build()
}

// PaxSenix's authenticated routes often have to query an upstream catalogue
// before answering. Keep the fast deadline for the ordinary providers, but
// match PaxSenix's own client timeout here so valid requests are not discarded
// while its backend is still resolving a track.
private val authenticatedClient by lazy {
    client.newBuilder()
        .callTimeout(15, TimeUnit.SECONDS)
        .connectTimeout(10, TimeUnit.SECONDS)
        .build()
}

/** Body of a successful GET, or null for any failure at all. */
internal fun lyricsGet(
    url: String,
    headers: Map<String, String> = emptyMap(),
    timeoutSeconds: Long = LYRICS_TIMEOUT_SECONDS,
    maxResponseBytes: Int = MAX_LYRICS_RESPONSE_BYTES,
): String? = runCatching {
    val request = Request.Builder().url(url)
        .header("User-Agent", LYRICS_AGENT)
        .header("Accept", "application/json")
        .apply { headers.forEach { (name, value) -> header(name, value) } }
        .build()
    val requestClient = if (timeoutSeconds == LYRICS_TIMEOUT_SECONDS) client else {
        client.newBuilder()
            .callTimeout(timeoutSeconds.coerceAtLeast(1L), TimeUnit.SECONDS)
            .connectTimeout(minOf(5L, timeoutSeconds.coerceAtLeast(1L)), TimeUnit.SECONDS)
            .build()
    }
    requestClient.newCall(request).execute().use { response ->
        if (response.isSuccessful) Http.readBoundedUtf8(response.body, maxResponseBytes) else null
    }
}.getOrNull()

/** Status plus a bounded body for Apple catalog requests; a 401 triggers one token refresh. */
internal data class AppleCatalogHttpResponse(val statusCode: Int, val body: String?)

private val appleCatalogClient by lazy {
    authenticatedClient.newBuilder()
        .callTimeout(12, TimeUnit.SECONDS)
        .connectTimeout(5, TimeUnit.SECONDS)
        // Do not forward a short-lived bearer token through redirects.
        .followRedirects(false)
        .followSslRedirects(false)
        .build()
}

/** Apple Catalog transport with an allowlist and no player/WebDAV credentials or cookies. */
internal fun appleCatalogGet(url: String, bearer: String): AppleCatalogHttpResponse? = runCatching {
    if (bearer.isBlank()) return null
    val parsedUrl = url.toHttpUrlOrNull() ?: return null
    if (!parsedUrl.isHttps || parsedUrl.host !in APPLE_CATALOG_HOSTS) return null
    val request = Request.Builder().url(parsedUrl)
        .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/124.0 Safari/537.36")
        .header("Accept", "application/json")
        .header("Authorization", "Bearer $bearer")
        .header("Origin", "https://music.apple.com")
        .header("Referer", "https://music.apple.com/")
        .build()
    appleCatalogClient.newCall(request).execute().use { response ->
        if (response.request.url.host !in APPLE_CATALOG_HOSTS || !response.request.url.isHttps) return null
        AppleCatalogHttpResponse(
            statusCode = response.code,
            body = if (response.isSuccessful) Http.readBoundedUtf8(response.body, MAX_LYRICS_RESPONSE_BYTES) else null,
        )
    }
}.getOrNull()

private val APPLE_CATALOG_HOSTS = setOf("amp-api.music.apple.com", "amp-api-edge.music.apple.com")

/** Body of a successful UTF-8 JSON POST, using a slightly longer deadline for catalogue-backed lyrics. */
internal fun lyricsPostJson(url: String, json: String): String? = runCatching {
    val body = json.toRequestBody("application/json; charset=utf-8".toMediaType())
    val request = Request.Builder()
        .url(url)
        .header("User-Agent", LYRICS_AGENT)
        .header("Accept", "application/json, text/plain, */*")
        .post(body)
        .build()
    client.newBuilder()
        .callTimeout(12, TimeUnit.SECONDS)
        .connectTimeout(5, TimeUnit.SECONDS)
        .build()
        .newCall(request).execute().use { response ->
            if (response.isSuccessful) Http.readBoundedUtf8(response.body, MAX_LYRICS_RESPONSE_BYTES) else null
        }
}.getOrNull()

/** Body of a successful UTF-8 form POST, or null for an unavailable provider. */
internal fun lyricsPostForm(url: String, form: Map<String, String>): String? = runCatching {
    val body = FormBody.Builder(Charsets.UTF_8).apply {
        form.forEach { (key, value) -> add(key, value) }
    }.build()
    val request = Request.Builder()
        .url(url)
        .header("User-Agent", LYRICS_AGENT)
        .header("Accept", "application/xml, text/xml, */*")
        .post(body)
        .build()
    client.newCall(request).execute().use { response ->
        if (response.isSuccessful) Http.readBoundedUtf8(response.body, MAX_LYRICS_RESPONSE_BYTES) else null
    }
}.getOrNull()

/** Body of an authenticated provider GET without service-specific browser headers. */
internal fun lyricsGetBearer(url: String, bearer: String): String? = runCatching {
    if (bearer.isBlank()) return null
    val request = Request.Builder().url(url)
        .header("User-Agent", LYRICS_AGENT)
        .header("Accept", "application/json, text/plain, */*")
        .header("Authorization", "Bearer $bearer")
        .build()
    authenticatedClient.newCall(request).execute().use { response ->
        if (response.isSuccessful) Http.readBoundedUtf8(response.body, MAX_LYRICS_RESPONSE_BYTES) else null
    }
}.getOrNull()

/**
 * [lyricsGet], with a bearer token and the headers Apple's own web player
 * sends alongside one — `amp-api.music.apple.com` answers a token with no
 * `Origin` at all the same way it answers a wrong one, with a 403.
 */
internal fun lyricsGetAuthorized(url: String, bearer: String): String? = runCatching {
    val request = Request.Builder().url(url)
        .header("User-Agent", LYRICS_AGENT)
        .header("Accept", "application/json")
        .header("Authorization", "Bearer $bearer")
        .header("Origin", "https://music.apple.com")
        .header("Referer", "https://music.apple.com/")
        .build()
    client.newCall(request).execute().use { response ->
        if (response.isSuccessful) Http.readBoundedUtf8(response.body, MAX_LYRICS_RESPONSE_BYTES) else null
    }
}.getOrNull()
