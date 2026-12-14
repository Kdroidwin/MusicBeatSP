package com.music.bitchord.playback

import android.net.Uri
import android.os.SystemClock
import android.util.Log
import androidx.media3.common.MediaItem
import com.music.bitchord.data.settings.SponsorBlockCategory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.util.LinkedHashMap
import java.util.concurrent.TimeUnit

/** Narrow YouTube-only SponsorBlock lookup. Other sources never reach this client. */
internal object SponsorBlockSegments {
    private const val CACHE_TTL_MS = 12 * 60 * 60 * 1000L
    private const val ERROR_TTL_MS = 20_000L
    private const val MAX_RESPONSE_BYTES = 128 * 1024L

    data class Segment(val startMs: Long, val endMs: Long)
    private data class Cached(val savedAtMs: Long, val ttlMs: Long, val segments: List<Segment>?)

    private val cache = object : LinkedHashMap<String, Cached>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Cached>?): Boolean = size > 256
    }

    // This client has no app cookies, source credentials, interceptors, or device-derived headers.
    private val client = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .callTimeout(10, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .build()

    /** Accept only the app's canonical unresolved YouTube item, never local or other-source URIs. */
    fun youtubeVideoId(item: MediaItem): String? {
        val uri = item.localConfiguration?.uri ?: return null
        if (uri.scheme != "bitchord" || uri.host != "watch") return null
        val id = uri.getQueryParameter("v") ?: return null
        if (!id.matches(Regex("[A-Za-z0-9_-]{11}"))) return null
        return id.takeIf { item.mediaId == it }
    }

    suspend fun segments(videoId: String, selectedCategories: Set<String>): List<Segment>? = withContext(Dispatchers.IO) {
        val id = videoId.takeIf { it.matches(Regex("[A-Za-z0-9_-]{11}")) } ?: return@withContext emptyList()
        val categories = selectedCategories
            .filter { it in SponsorBlockCategory.apiValues }
            .distinct()
            .sorted()
        if (categories.isEmpty()) return@withContext emptyList()
        val cacheKey = "$id:${categories.joinToString(",")}"
        val now = SystemClock.elapsedRealtime()
        val cached = synchronized(cache) {
            cache[cacheKey]?.takeIf { now - it.savedAtMs < it.ttlMs }
        }
        if (cached != null) return@withContext cached.segments

        val categoryParameter = JSONArray().apply { categories.forEach { put(it) } }.toString()
        val url = Uri.parse("https://sponsor.ajay.app/api/skipSegments")
            .buildUpon()
            .appendQueryParameter("videoID", id)
            .appendQueryParameter("categories", categoryParameter)
            .build()
            .toString()
        val segments = try {
            client.newCall(Request.Builder().url(url).get().build()).execute().use { response ->
                when {
                    response.code == 404 -> emptyList()
                    !response.isSuccessful -> error("SponsorBlock HTTP ${response.code}")
                    else -> {
                        val json = response.peekBody(MAX_RESPONSE_BYTES).string()
                        val array = JSONArray(json)
                        buildList {
                            for (index in 0 until array.length()) {
                                val row = array.optJSONObject(index) ?: continue
                                if (row.optString("actionType", "skip") != "skip") continue
                                if (row.optString("category") !in categories) continue
                                val times = row.optJSONArray("segment") ?: continue
                                if (times.length() < 2) continue
                                val start = times.optDouble(0, Double.NaN)
                                val end = times.optDouble(1, Double.NaN)
                                if (!start.isFinite() || !end.isFinite() || start < 0.0 || end <= start) continue
                                add(Segment((start * 1000.0).toLong(), (end * 1000.0).toLong()))
                            }
                        }.sortedBy(Segment::startMs)
                    }
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            Log.w("BitChord", "SponsorBlock segment lookup failed", failure)
            null
        }
        synchronized(cache) {
            cache[cacheKey] = Cached(
                savedAtMs = SystemClock.elapsedRealtime(),
                ttlMs = if (segments != null) CACHE_TTL_MS else ERROR_TTL_MS,
                segments = segments,
            )
        }
        segments
    }
}
