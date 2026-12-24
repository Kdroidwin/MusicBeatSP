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

    fun get(context: Context, artistName: String): String? = synchronized(lock) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val key = key(artistName)
        val raw = prefs.getString(key, null) ?: return null
        val separator = raw.indexOf('\n')
        if (separator <= 0) {
            prefs.edit().remove(key).apply()
            return null
        }

        val savedAt = raw.substring(0, separator).toLongOrNull()
        val url = raw.substring(separator + 1)
        if (savedAt == null || System.currentTimeMillis() - savedAt !in 0..TTL_MS || !isSafeThumbnailUrl(url)) {
            prefs.edit().remove(key).apply()
            return null
        }
        url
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
