package com.music.bitchord.playback

import android.content.Context
import com.music.bitchord.data.model.Song
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

/** Per-track resume bookmarks for long-form audio, independent of the saved queue snapshot. */
object LongTrackResumeStore {
    const val MIN_DURATION_MS = 15 * 60 * 1000L
    private const val PREFS_NAME = "bitchord_long_track_resume"
    private const val KEY_PREFIX = "position_"
    private const val END_CLEAR_MARGIN_MS = 5_000L
    private const val MAX_BACKUP_BYTES = 2 * 1024 * 1024
    private const val MAX_BACKUP_ROWS = 100_000
    private val KEY_PATTERN = Regex("position_[0-9a-f]{64}")

    fun positionMs(context: Context, song: Song): Long = prefs(context).getLong(key(song), 0L).coerceAtLeast(0L)

    fun save(context: Context, song: Song, durationMs: Long, positionMs: Long) {
        if (durationMs < MIN_DURATION_MS) return
        val normalizedPosition = positionMs.coerceIn(0L, durationMs)
        val editor = prefs(context).edit()
        if (normalizedPosition >= durationMs - END_CLEAR_MARGIN_MS) {
            editor.remove(key(song))
        } else if (normalizedPosition > 0L) {
            editor.putLong(key(song), normalizedPosition)
        }
        editor.apply()
    }

    fun clear(context: Context, song: Song) {
        prefs(context).edit().remove(key(song)).apply()
    }

    /** Portable snapshot; entries contain only the existing hashed identity and position. */
    fun exportBackup(context: Context): String {
        val rows = JSONArray()
        prefs(context).all.entries
            .asSequence()
            .filter { (name, value) -> name.matches(KEY_PATTERN) && value is Long && value > 0L }
            .sortedBy { it.key }
            .take(MAX_BACKUP_ROWS)
            .forEach { (name, value) ->
                rows.put(JSONObject().put("key", name).put("positionMs", value as Long))
            }
        return rows.toString()
    }

    /** Replaces resume positions only after validating the signed backup's bounded payload. */
    fun importBackup(context: Context, backup: String) {
        require(backup.toByteArray(Charsets.UTF_8).size <= MAX_BACKUP_BYTES) { "Resume positions exceed the backup limit" }
        val input = JSONArray(backup)
        require(input.length() <= MAX_BACKUP_ROWS) { "Resume position count exceeds the backup limit" }
        val validated = LinkedHashMap<String, Long>()
        for (index in 0 until input.length()) {
            val row = input.optJSONObject(index) ?: continue
            val name = row.optString("key")
            val position = row.optLong("positionMs", 0L)
            if (name.matches(KEY_PATTERN) && position > 0L) validated[name] = position
        }
        val preferences = prefs(context)
        val editor = preferences.edit()
        preferences.all.keys.filter { it.startsWith(KEY_PREFIX) }.forEach(editor::remove)
        validated.forEach { (name, position) -> editor.putLong(name, position) }
        check(editor.commit()) { "Could not restore long-track resume positions" }
    }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun key(song: Song): String {
        val stableId = song.localUri?.takeIf(String::isNotBlank)
            ?: song.localPath?.takeIf(String::isNotBlank)
            ?: song.videoId
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(stableId.toByteArray(Charsets.UTF_8))
            .joinToString("") { byte -> "%02x".format(byte) }
        return KEY_PREFIX + digest
    }
}
