package com.music.bitchord.feature.recognition

import com.music.bitchord.data.TrackLog
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import java.util.Locale
import java.util.UUID

/** The song Shazam matched, reduced to what the app's search needs. */
data class ShazamTrack(
    val title: String,
    val artist: String,
    val artworkUrl: String?,
    val shareUrl: String?,
) {
    /**
     * The term the Search tab should run; the user still picks the right row.
     *
     * Written with a separator rather than a space: "title - artist" reads as
     * one search phrase to YouTube Music, so a common word in the title cannot
     * outrank the artist being looked for, and the field shows where the two
     * halves came from.
     */
    val searchQuery: String
        get() = when {
            title.isBlank() -> artist
            artist.isBlank() -> title
            else -> "$title - $artist"
        }
}

/**
 * The three outcomes the recognition UI distinguishes. "No match" is a normal
 * answer from Shazam; [Failed] means the request itself did not complete.
 */
sealed interface ShazamLookupResult {
    data class Found(val track: ShazamTrack) : ShazamLookupResult
    data object NoMatch : ShazamLookupResult
    data object Failed : ShazamLookupResult
}

/**
 * A swappable recognizer. Keeping the endpoint behind this small interface
 * means a future provider (or a different Shazam endpoint) does not reach into
 * the recorder or the sheet.
 */
fun interface ShazamProvider {
    suspend fun recognize(signature: ShazamSignature, localeTag: String): ShazamLookupResult
}

/**
 * Sends a fingerprint to the Shazam discovery endpoint used by the desktop
 * clients and reads the top-level `track` object out of the answer.
 *
 * This is the unofficial `amp.shazam.com` endpoint, not an API with a contract:
 * it can change without notice. It is isolated here so that if it does, only
 * this class needs a replacement. See `.claude/Shazam.md` for the request that
 * was verified against a real song.
 */
object ShazamClient : ShazamProvider {

    private const val TAG = "Shazam"
    private const val BASE_URL = "https://amp.shazam.com/discovery/v5"
    private const val USER_AGENT = "Shazam/14.1.0 (iPhone; iOS 14.4; Scale/3.00)"

    private val json = Json {
        isLenient = true
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    private val client by lazy {
        HttpClient(OkHttp) {
            install(ContentNegotiation) { json(json) }
            install(HttpTimeout) {
                requestTimeoutMillis = 10_000
                connectTimeoutMillis = 5_000
                socketTimeoutMillis = 10_000
            }
            expectSuccess = false
        }
    }

    override suspend fun recognize(signature: ShazamSignature, localeTag: String): ShazamLookupResult {
        val timestamp = System.currentTimeMillis()
        val body = buildJsonObject {
            putJsonObject("signature") {
                put("uri", ShazamSignatureEncoder.encodeToUri(signature))
                put(
                    "samplems",
                    signature.sampleCount * 1_000L / signature.sampleRateHz,
                )
            }
            put("timestamp", timestamp)
            putJsonObject("context") {}
            putJsonObject("geolocation") {}
        }
        // These are request-scoped path tokens required by Shazam's endpoint,
        // not a stable install/device identifier. Reuse them only for this
        // locale fallback attempt.
        val uuid1 = UUID.randomUUID().toString().uppercase(Locale.US)
        val uuid2 = UUID.randomUUID().toString().lowercase(Locale.US)
        val locale = localePath(localeTag)
        val localized = request(body.toString(), locale, localeTag, uuid1, uuid2)
        if (localized is ShazamLookupResult.Found || isEnglishUs(locale)) return localized

        // The unofficial API often responds successfully with no track for
        // non-English routes. Retry English for both HTTP errors and no-match
        // responses so locale selection never makes recognition unusable.
        return request(
            body = body.toString(),
            locale = RequestLocale("en", "US"),
            acceptLanguage = "en-US",
            uuid1 = uuid1,
            uuid2 = uuid2,
        )
    }

    private data class RequestLocale(val language: String, val country: String)

    private suspend fun request(
        body: String,
        locale: RequestLocale,
        acceptLanguage: String,
        uuid1: String,
        uuid2: String,
    ): ShazamLookupResult = try {
        val requestUrl = "$BASE_URL/${locale.language}/${locale.country}/android/-/tag/$uuid1/$uuid2"
        val response = client.post(requestUrl) {
            parameter("sync", "true")
            parameter("webv3", "true")
            parameter("sampling", "true")
            parameter("connected", "")
            parameter("shazamapiversion", "v3")
            parameter("sharehub", "true")
            parameter("video", "v3")
            header(HttpHeaders.Accept, "application/json")
            header(HttpHeaders.AcceptLanguage, acceptLanguage)
            header(HttpHeaders.UserAgent, USER_AGENT)
            header("X-Shazam-Platform", "IPHONE")
            header("X-Shazam-AppVersion", "14.1.0")
            contentType(ContentType.Application.Json)
            setBody(body)
        }
        if (!response.status.isSuccess()) {
            TrackLog.w(TAG, "Shazam lookup failed: HTTP ${response.status.value}")
            ShazamLookupResult.Failed
        } else {
            parseShazamResponse(response.bodyAsText())
        }
    } catch (error: CancellationException) {
        // A newer progressive fingerprint cancels the earlier request.
        throw error
    } catch (error: Exception) {
        TrackLog.w(TAG, "Shazam lookup error: ${error.message}")
        ShazamLookupResult.Failed
    }

    private fun isEnglishUs(locale: RequestLocale): Boolean =
        locale.language == "en" && locale.country == "US"

    private fun localePath(localeTag: String): RequestLocale {
        val locale = Locale.forLanguageTag(localeTag.replace('_', '-'))
        val language = locale.language.lowercase(Locale.ROOT).takeIf { it.matches(Regex("[a-z]{2,3}")) } ?: "en"
        val country = locale.country.uppercase(Locale.ROOT).takeIf { it.matches(Regex("[A-Z]{2}")) }
            ?: if (language == "ja") "JP" else "US"
        return RequestLocale(language, country)
    }
}

/**
 * Parses the endpoint's answer. Exposed to tests because the important part -
 * "track present means a match, absent means no match" - should not require a
 * live request to verify.
 */
internal fun parseShazamResponse(body: String): ShazamLookupResult {
    val response = try {
        responseJson.decodeFromString<ShazamResponse>(body)
    } catch (_: Exception) {
        return ShazamLookupResult.Failed
    }
    val track = response.track ?: return ShazamLookupResult.NoMatch
    val title = track.title?.trim().orEmpty()
    val artist = track.subtitle?.trim().orEmpty()
    if (title.isBlank()) return ShazamLookupResult.NoMatch
    return ShazamLookupResult.Found(
        ShazamTrack(
            title = title,
            artist = artist,
            artworkUrl = track.images?.coverarthq
                ?: track.images?.coverart
                ?: track.images?.background,
            shareUrl = track.share?.href,
        ),
    )
}

private val responseJson = Json {
    isLenient = true
    ignoreUnknownKeys = true
    explicitNulls = false
}

@Serializable
private data class ShazamResponse(val track: ShazamTrackResponse? = null)

@Serializable
private data class ShazamTrackResponse(
    val title: String? = null,
    val subtitle: String? = null,
    val images: ShazamImages? = null,
    val share: ShazamShare? = null,
)

@Serializable
private data class ShazamImages(
    val coverarthq: String? = null,
    val coverart: String? = null,
    val background: String? = null,
)

@Serializable
private data class ShazamShare(val href: String? = null)
