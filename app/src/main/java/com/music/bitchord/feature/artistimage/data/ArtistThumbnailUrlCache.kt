package com.music.bitchord.feature.artistimage.data

import android.content.Context
import android.net.Uri
import java.security.MessageDigest
import java.text.Normalizer
import java.util.Locale

/** Keeps resolved YouTube Music thumbnail URLs across process restarts. */
internal object ArtistThumbnailUrlCache {
    private const val PREFS = "artist_thumbnail_url_cache"
    private const val TTL_MS = 30L * 24 * 60 * 60 * 1000
    private val lock = Any()

    private const val MISS_TTL_MS = 7L * 24 * 60 * 60 * 1000

    /** An expired entry is still returned, so it can be shown when a refresh fails. */
    data class Entry(val url: String, val isFresh: Boolean)

    fun get(context: Context, artistName: String): Entry? = synchronized(lock) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val key = key(artistName)
        val raw = prefs.getString(key, null) ?: return null
        val savedAt = raw.substringBefore('\n').toLongOrNull()
        val url = raw.substringAfter('\n', "")
        if (savedAt == null || !isSafeThumbnailUrl(url)) {
            prefs.edit().remove(key).apply()
            return null
        }
        Entry(url, System.currentTimeMillis() - savedAt in 0..TTL_MS)
    }

    /** Remembers "no such artist" across restarts so it is not searched every time. */
    fun putMiss(context: Context, artistName: String) = synchronized(lock) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putLong("miss:${key(artistName)}", System.currentTimeMillis())
            .apply()
    }

    fun isRecentMiss(context: Context, artistName: String): Boolean = synchronized(lock) {
        val savedAt = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getLong("miss:${key(artistName)}", 0L)
        System.currentTimeMillis() - savedAt in 0..MISS_TTL_MS
    }

    fun clear(context: Context) = synchronized(lock) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().clear().apply()
    }

    fun put(context: Context, artistName: String, url: String) {
        if (!isSafeThumbnailUrl(url)) return
        synchronized(lock) {
            context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putString(key(artistName), "${System.currentTimeMillis()}\n$url")
                .apply()
        }
    }

    fun remove(context: Context, artistName: String) {
        synchronized(lock) {
            context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .remove(key(artistName))
                .apply()
        }
    }

    private fun key(artistName: String): String {
        val normalized = Normalizer.normalize(artistName, Normalizer.Form.NFKC)
            .trim()
            .replace(Regex("\\s+"), " ")
            .lowercase(Locale.ROOT)
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(normalized.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it.toInt() and 0xff) }
    }

    private fun isSafeThumbnailUrl(url: String): Boolean {
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return false
        return uri.scheme.equals("https", ignoreCase = true) &&
            !uri.host.isNullOrBlank() && uri.userInfo == null &&
            url.length <= 4096 && url.none { it.isWhitespace() || it.code < 0x20 }
    }
}
