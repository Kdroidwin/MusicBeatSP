package com.music.bitchord.feature.artistimage.data

import com.music.bitchord.data.Http
import com.music.bitchord.feature.artistimage.util.JaroWinklerSimilarity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Service to search and resolve high-quality artist portrait photos from Deezer's public API,
 * as implemented in BoomingMusic.
 */
object DeezerArtistService {

    private const val SIMILARITY_THRESHOLD = 0.82f
    private val urlCache = ConcurrentHashMap<String, String>()
    private val negativeCache = ConcurrentHashMap.newKeySet<String>()

    /** Forget resolved and negative responses when the user resets artist artwork. */
    fun clearCache() {
        urlCache.clear()
        negativeCache.clear()
    }

    /** True only when Deezer answered and had no match, never after a network error. */
    fun isConfirmedMiss(artistName: String, isLarge: Boolean): Boolean =
        negativeCache.contains("${artistName.trim().lowercase()}#$isLarge")

    /**
     * Resolves the official artist image URL from Deezer for the given [artistName].
     *
     * @param artistName The name of the artist.
     * @param isLarge Whether to return a high-res (500x500/1000x1000) or medium (250x250) image.
     * @return The remote image URL, or null if no matching artist photo was found.
     */
    suspend fun getArtistImageUrl(artistName: String, isLarge: Boolean = true): String? {
        val trimmed = artistName.trim()
        if (trimmed.isBlank() || isUnknownArtist(trimmed)) return null

        val cacheKey = "${trimmed.lowercase()}#$isLarge"
        if (negativeCache.contains(cacheKey)) return null
        urlCache[cacheKey]?.let { return it }

        val failed = AtomicBoolean(false)
        val resolved = withContext(Dispatchers.IO) {
            fetchFromDeezer(trimmed, isLarge, failed)
                ?: tryLeadArtist(trimmed, isLarge, failed)
        }

        if (resolved != null) {
            urlCache[cacheKey] = resolved
        } else if (!failed.get()) {
            negativeCache.add(cacheKey)
        }
        return resolved
    }

    private fun isUnknownArtist(name: String): Boolean {
        val lower = name.lowercase()
        return lower == "<unknown>" || lower == "unknown" || lower == "unknown artist" || lower == "various artists"
    }

    private fun tryLeadArtist(compositeName: String, isLarge: Boolean, failed: AtomicBoolean): String? {
        val lead = com.music.bitchord.feature.artistimage.util.ArtistSplitter.split(compositeName).firstOrNull()
        if (!lead.isNullOrBlank() && !lead.equals(compositeName, ignoreCase = true)) {
            return fetchFromDeezer(lead, isLarge, failed)
        }
        return null
    }

    private fun fetchFromDeezer(query: String, isLarge: Boolean, failed: AtomicBoolean): String? {
        return try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val url = "https://api.deezer.com/search/artist?q=$encoded&limit=5"

            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "BitChord/1.0 (Android)")
                .build()

            Http.client.newCall(request).execute().use { response ->
                val body = if (response.isSuccessful) {
                    Http.readBoundedUtf8(response.body, 2 * 1024 * 1024)
                } else null
                // Quota errors arrive as HTTP 200 without a "data" array.
                if (body == null || !JSONObject(body).has("data")) {
                    failed.set(true)
                    return null
                }
                parseBestImageUrl(body, query, isLarge)
            }
        } catch (_: Exception) {
            failed.set(true)
            null
        }
    }

    private fun parseBestImageUrl(jsonString: String, requestedName: String, isLarge: Boolean): String? {
        val json = JSONObject(jsonString)
        val dataArray = json.optJSONArray("data") ?: return null
        if (dataArray.length() == 0) return null

        val normRequested = JaroWinklerSimilarity.normalize(requestedName)
        var bestScore = 0f
        var bestImageUrl: String? = null

        for (i in 0 until dataArray.length()) {
            val item = dataArray.getJSONObject(i)
            val candidateName = item.optString("name", "")
            val normCandidate = JaroWinklerSimilarity.normalize(candidateName)

            val score = if (normCandidate == normRequested) {
                1.0f
            } else {
                JaroWinklerSimilarity.similarity(normCandidate, normRequested)
            }

            if (score > bestScore) {
                val tentative = if (isLarge) {
                    item.optString("picture_xl").takeIf { it.isNotBlank() }
                        ?: item.optString("picture_big").takeIf { it.isNotBlank() }
                        ?: item.optString("picture_medium")
                } else {
                    item.optString("picture_medium").takeIf { it.isNotBlank() }
                        ?: item.optString("picture_big")
                }

                if (!tentative.isNullOrBlank() && !tentative.contains("/images/artist//")) {
                    bestScore = score
                    bestImageUrl = tentative
                }
            }
        }

        return if (bestScore >= SIMILARITY_THRESHOLD) bestImageUrl else null
    }
}
