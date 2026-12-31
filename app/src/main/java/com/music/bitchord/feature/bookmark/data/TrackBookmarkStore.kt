package com.music.bitchord.feature.bookmark.data

import android.content.Context
import android.util.AtomicFile
import com.music.bitchord.data.model.Song
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.util.UUID

data class TrackBookmark(
    val id: String,
    val positionMs: Long,
    val createdAtMs: Long,
    val hidden: Boolean = false,
    val order: Int = 0,
    val title: String? = null,
)

/** App-private, bounded per-track bookmarks. */
object TrackBookmarkStore {
    private const val FILE_NAME = "track_bookmarks_v1.json"
    private const val MAX_FILE_BYTES = 2 * 1024 * 1024
    private const val MAX_PER_TRACK = 100

    @Synchronized
    fun get(context: Context, song: Song): List<TrackBookmark> {
        val key = keyFor(song)
        val rows = read(context)
        return (0 until rows.length()).asSequence()
            .mapNotNull(rows::optJSONObject)
            .filter { it.optString("key") == key }
            .mapNotNull { row ->
                val id = row.optString("id").takeIf(String::isNotBlank) ?: return@mapNotNull null
                val position = row.optLong("positionMs", -1L)
                val created = row.optLong("createdAtMs", 0L)
                if (position < 0L || created <= 0L) null else TrackBookmark(
                    id = id,
                    positionMs = position,
                    createdAtMs = created,
                    hidden = row.optBoolean("hidden", false),
                    order = row.optInt("order", Int.MAX_VALUE),
                    title = row.optString("title").takeIf(String::isNotBlank)?.take(MAX_TITLE_LENGTH),
                )
            }
            .sortedWith(compareBy<TrackBookmark> { it.order }.thenBy { it.createdAtMs }.thenBy { it.id })
            .toList()
    }

    /** Portable, bounded snapshot used by authenticated app backups. */
    @Synchronized
    fun exportBackup(context: Context): String = read(context).toString()

    /** Replaces saved bookmarks after validating the signed backup's bounded JSON payload. */
    @Synchronized
    fun importBackup(context: Context, backup: String) {
        require(backup.toByteArray(Charsets.UTF_8).size <= MAX_FILE_BYTES) { "Track bookmarks exceed the backup limit" }
        val input = JSONArray(backup)
        require(input.length() <= MAX_BACKUP_ROWS) { "Track bookmark count exceeds the backup limit" }
        val grouped = linkedMapOf<String, MutableList<JSONObject>>()
        for (index in 0 until input.length()) {
            val row = input.optJSONObject(index) ?: continue
            val key = row.optString("key")
            val id = row.optString("id")
            val position = row.optLong("positionMs", -1L)
            val created = row.optLong("createdAtMs", 0L)
            if (!key.matches(KEY_PATTERN) || id.isBlank() || id.length > 128 || position < 0L || created <= 0L) continue
            val clean = JSONObject()
                .put("key", key)
                .put("id", id)
                .put("positionMs", position)
                .put("createdAtMs", created)
                .put("hidden", row.optBoolean("hidden", false))
                .put("order", row.optInt("order", Int.MAX_VALUE).coerceIn(0, MAX_BACKUP_ROWS))
                .also { clean ->
                    row.optString("title").takeIf(String::isNotBlank)?.take(MAX_TITLE_LENGTH)?.let { clean.put("title", it) }
                }
            val rowsForTrack = grouped.getOrPut(key) { mutableListOf() }
            rowsForTrack += clean
            if (rowsForTrack.size > MAX_PER_TRACK) rowsForTrack.removeAt(0)
        }
        val cleanRows = JSONArray()
        grouped.values.forEach { rows -> rows.forEach(cleanRows::put) }
        while (cleanRows.length() > 0 && cleanRows.toString().toByteArray(Charsets.UTF_8).size > MAX_FILE_BYTES) {
            cleanRows.remove(0)
        }
        write(context, cleanRows)
    }

    @Synchronized
    fun add(context: Context, song: Song, positionMs: Long, title: String? = null): List<TrackBookmark> {
        val safePosition = positionMs.coerceAtLeast(0L)
        val key = keyFor(song)
        val rows = read(context)
        val current = get(context, song)
        val cleanTitle = title?.trim()?.take(MAX_TITLE_LENGTH)?.takeIf(String::isNotBlank)
        // Repeated taps at the same playhead should not create an unmanageable stack.
        current.lastOrNull()?.takeIf { kotlin.math.abs(it.positionMs - safePosition) < 1_000L }?.let { existing ->
            if (cleanTitle != null) return rename(context, song, existing.id, cleanTitle)
            return current
        }
        rows.put(
            JSONObject()
                .put("key", key)
                .put("id", UUID.randomUUID().toString())
                .put("positionMs", safePosition)
                .put("createdAtMs", System.currentTimeMillis())
                .put("order", current.size)
                .put("hidden", false)
                .apply { cleanTitle?.let { put("title", it) } },
        )
        trim(rows, key)
        write(context, rows)
        return get(context, song)
    }

    @Synchronized
    fun setHidden(context: Context, song: Song, id: String, hidden: Boolean): List<TrackBookmark> = update(context, song, id) {
        it.put("hidden", hidden)
    }

    @Synchronized
    fun rename(context: Context, song: Song, id: String, title: String?): List<TrackBookmark> = update(context, song, id) {
        title?.trim()?.take(MAX_TITLE_LENGTH)?.takeIf(String::isNotBlank)?.let { clean ->
            it.put("title", clean)
        } ?: it.remove("title")
    }

    @Synchronized
    fun remove(context: Context, song: Song, id: String): List<TrackBookmark> {
        val key = keyFor(song)
        val rows = read(context)
        for (index in rows.length() - 1 downTo 0) {
            val row = rows.optJSONObject(index)
            if (row?.optString("key") == key && row.optString("id") == id) rows.remove(index)
        }
        write(context, rows)
        return get(context, song)
    }

    @Synchronized
    fun move(context: Context, song: Song, id: String, offset: Int): List<TrackBookmark> {
        if (offset == 0) return get(context, song)
        val key = keyFor(song)
        val rows = read(context)
        val indices = (0 until rows.length()).filter { rows.optJSONObject(it)?.optString("key") == key }
        val matching = indices.mapNotNull { index -> rows.optJSONObject(index)?.let { index to it } }
            .sortedWith(compareBy<Pair<Int, JSONObject>> { it.second.optInt("order", Int.MAX_VALUE) }
                .thenBy { it.second.optLong("createdAtMs") })
        val from = matching.indexOfFirst { it.second.optString("id") == id }
        val to = (from + offset).coerceIn(0, matching.lastIndex)
        if (from >= 0 && from != to) {
            val reordered = matching.map { it.second }.toMutableList()
            val moved = reordered.removeAt(from)
            reordered.add(to, moved)
            reordered.forEachIndexed { order, row -> row.put("order", order) }
            // Rewrite this track's rows in their original positions, preserving all other tracks.
            matching.forEachIndexed { index, (rowIndex, _) -> rows.put(rowIndex, reordered[index]) }
            write(context, rows)
        }
        return get(context, song)
    }

    private fun update(
        context: Context,
        song: Song,
        id: String,
        transform: (JSONObject) -> Unit,
    ): List<TrackBookmark> {
        val key = keyFor(song)
        val rows = read(context)
        for (index in 0 until rows.length()) {
            val row = rows.optJSONObject(index) ?: continue
            if (row.optString("key") == key && row.optString("id") == id) transform(row)
        }
        write(context, rows)
        return get(context, song)
    }

    private fun trim(rows: JSONArray, key: String) {
        val matching = (0 until rows.length()).filter { rows.optJSONObject(it)?.optString("key") == key }
        matching.dropLast(MAX_PER_TRACK).asReversed().forEach(rows::remove)
        while (rows.length() > 0 && rows.toString().toByteArray(Charsets.UTF_8).size > MAX_FILE_BYTES) rows.remove(0)
    }

    private fun keyFor(song: Song): String {
        val identity = song.localUri?.takeIf(String::isNotBlank)
            ?: song.localPath?.takeIf(String::isNotBlank)
            ?: song.videoId
        return MessageDigest.getInstance("SHA-256")
            .digest(identity.toByteArray(Charsets.UTF_8))
            .joinToString("") { byte -> "%02x".format(byte) }
    }

    private val KEY_PATTERN = Regex("[0-9a-f]{64}")
    private const val MAX_BACKUP_ROWS = 100_000
    private const val MAX_TITLE_LENGTH = 120

    private fun read(context: Context): JSONArray = runCatching {
        val file = File(context.applicationContext.filesDir, FILE_NAME)
        if (!file.isFile || file.length() > MAX_FILE_BYTES) JSONArray() else JSONArray(file.readText())
    }.getOrDefault(JSONArray())

    private fun write(context: Context, rows: JSONArray) {
        val atomic = AtomicFile(File(context.applicationContext.filesDir, FILE_NAME))
        var output: java.io.FileOutputStream? = null
        try {
            output = atomic.startWrite()
            output.write(rows.toString().toByteArray(Charsets.UTF_8))
            atomic.finishWrite(output)
        } catch (error: Exception) {
            output?.let(atomic::failWrite)
            throw error
        }
    }
}
