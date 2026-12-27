package com.music.bitchord.feature.tageditor.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.AtomicFile
import android.util.Base64
import com.music.bitchord.data.model.Song
import com.music.bitchord.feature.tageditor.domain.model.SongTagData
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest

data class TagHistoryRevision(
    val id: String,
    val savedAtMs: Long,
    val tags: SongTagData,
)

/** Bounded app-private snapshots of the full tag state before each successful edit. */
object TagChangeHistoryStore {
    private const val FILE_NAME = "tag_change_history_v1.json"
    private const val MAX_REVISIONS_PER_TRACK = 20
    private const val MAX_FILE_BYTES = 8 * 1024 * 1024
    private const val MAX_ARTWORK_BYTES = 768 * 1024

    @Synchronized
    fun revisions(context: Context, song: Song): List<TagHistoryRevision> {
        val key = keyFor(song)
        val rows = read(context)
        return (0 until rows.length()).asSequence()
            .mapNotNull(rows::optJSONObject)
            .filter { it.optString("key") == key }
            .mapNotNull(::decodeRevision)
            .sortedByDescending(TagHistoryRevision::savedAtMs)
            .toList()
    }

    /** Portable, bounded snapshot used by authenticated app backups. */
    @Synchronized
    fun exportBackup(context: Context): String = read(context).toString()

    /** Replaces tag revisions after validating their bounded metadata and artwork payloads. */
    @Synchronized
    fun importBackup(context: Context, backup: String) {
        require(backup.toByteArray(Charsets.UTF_8).size <= MAX_FILE_BYTES) { "Tag history exceeds the backup limit" }
        val input = JSONArray(backup)
        require(input.length() <= MAX_BACKUP_ROWS) { "Tag history count exceeds the backup limit" }
        val grouped = linkedMapOf<String, MutableList<JSONObject>>()
        for (index in 0 until input.length()) {
            val row = input.optJSONObject(index) ?: continue
            val key = row.optString("key")
            val id = row.optString("id")
            val savedAt = row.optLong("savedAt", 0L)
            val sourceTags = row.optJSONObject("tags") ?: continue
            if (!key.matches(KEY_PATTERN) || id.isBlank() || id.length > 256 || savedAt <= 0L) continue

            val cleanTags = JSONObject()
            var valid = true
            TAG_STRING_FIELDS.forEach { field ->
                val value = sourceTags.optString(field)
                if (value.length > MAX_FILE_BYTES) valid = false
                cleanTags.put(field, value)
            }
            cleanTags.put("musicBrainzMetadataChanged", sourceTags.optBoolean("musicBrainzMetadataChanged", false))
            val artwork = if (sourceTags.isNull("artwork")) {
                null
            } else {
                sourceTags.optString("artwork").takeIf(String::isNotBlank)
            }
            if (artwork != null) {
                val artworkBytes = runCatching { Base64.decode(artwork, Base64.DEFAULT) }.getOrNull()
                if (artworkBytes == null || artworkBytes.isEmpty() || artworkBytes.size > MAX_ARTWORK_BYTES) {
                    valid = false
                }
                artworkBytes?.fill(0)
            }
            if (!valid) continue
            cleanTags.put("artwork", artwork ?: JSONObject.NULL)

            val rowsForTrack = grouped.getOrPut(key) { mutableListOf() }
            rowsForTrack += JSONObject()
                .put("key", key)
                .put("id", id)
                .put("savedAt", savedAt)
                .put("tags", cleanTags)
            if (rowsForTrack.size > MAX_REVISIONS_PER_TRACK) rowsForTrack.removeAt(0)
        }
        val cleanRows = JSONArray()
        grouped.values.forEach { rows -> rows.forEach(cleanRows::put) }
        while (cleanRows.length() > 0 && cleanRows.toString().toByteArray(Charsets.UTF_8).size > MAX_FILE_BYTES) {
            cleanRows.remove(0)
        }
        write(context, cleanRows)
    }

    /** Store old state; duplicate consecutive snapshots are ignored. */
    @Synchronized
    fun record(context: Context, song: Song, tags: SongTagData): List<TagHistoryRevision> {
        val encodedTags = encodeTags(tags) ?: return revisions(context, song)
        val key = keyFor(song)
        val rows = read(context)
        val latest = (0 until rows.length())
            .mapNotNull(rows::optJSONObject)
            .lastOrNull { it.optString("key") == key }
            ?.let(::decodeRevision)
            ?.tags
        if (latest != null && equivalent(latest, tags)) return revisions(context, song)

        val savedAt = System.currentTimeMillis()
        rows.put(
            JSONObject()
                .put("key", key)
                .put("id", "${savedAt}_${tags.title.hashCode()}_${tags.album.hashCode()}")
                .put("savedAt", savedAt)
                .put("tags", encodedTags),
        )
        val matchingIndices = (0 until rows.length()).filter { rows.optJSONObject(it)?.optString("key") == key }
        matchingIndices.dropLast(MAX_REVISIONS_PER_TRACK).asReversed().forEach { rows.remove(it) }
        while (rows.length() > 0 && rows.toString().toByteArray(Charsets.UTF_8).size > MAX_FILE_BYTES) rows.remove(0)
        write(context, rows)
        return revisions(context, song)
    }

    private fun equivalent(a: SongTagData, b: SongTagData): Boolean =
        a.copy(artworkBitmap = null, artworkChanged = false, artworkDeleted = false) ==
            b.copy(artworkBitmap = null, artworkChanged = false, artworkDeleted = false) &&
            when {
                a.artworkBitmap == null -> b.artworkBitmap == null
                b.artworkBitmap == null -> false
                else -> runCatching { a.artworkBitmap.sameAs(b.artworkBitmap) }.getOrDefault(false)
            }

    private fun encodeTags(tags: SongTagData): JSONObject? {
        val artwork = tags.artworkBitmap?.let(::encodeArtwork) ?: if (tags.artworkBitmap == null) null else return null
        return JSONObject().apply {
            put("title", tags.title)
            put("album", tags.album)
            put("artist", tags.artist)
            put("albumArtist", tags.albumArtist)
            put("composer", tags.composer)
            put("conductor", tags.conductor)
            put("publisher", tags.publisher)
            put("genre", tags.genre)
            put("year", tags.year)
            put("trackNumber", tags.trackNumber)
            put("trackTotal", tags.trackTotal)
            put("discNumber", tags.discNumber)
            put("discTotal", tags.discTotal)
            put("lyrics", tags.lyrics)
            put("lyricist", tags.lyricist)
            put("arranger", tags.arranger)
            put("comment", tags.comment)
            put("musicBrainzRecordingId", tags.musicBrainzRecordingId)
            put("musicBrainzReleaseId", tags.musicBrainzReleaseId)
            put("musicBrainzArtistId", tags.musicBrainzArtistId)
            put("musicBrainzMetadataChanged", tags.musicBrainzMetadataChanged)
            put("artwork", artwork ?: JSONObject.NULL)
        }
    }

    private fun encodeArtwork(bitmap: Bitmap): String? = runCatching {
        val maxDimension = 720
        val scale = minOf(1f, maxDimension.toFloat() / maxOf(bitmap.width, bitmap.height))
        val scaled = if (scale < 1f) Bitmap.createScaledBitmap(
            bitmap,
            (bitmap.width * scale).toInt().coerceAtLeast(1),
            (bitmap.height * scale).toInt().coerceAtLeast(1),
            true,
        ) else bitmap
        try {
            val output = ByteArrayOutputStream()
            if (!scaled.compress(Bitmap.CompressFormat.JPEG, 88, output)) return null
            val bytes = output.toByteArray()
            if (bytes.isEmpty() || bytes.size > MAX_ARTWORK_BYTES) null else Base64.encodeToString(bytes, Base64.NO_WRAP)
        } finally {
            if (scaled !== bitmap) scaled.recycle()
        }
    }.getOrNull()

    private fun decodeRevision(row: JSONObject): TagHistoryRevision? = runCatching {
        val savedAt = row.optLong("savedAt", 0L)
        val id = row.optString("id")
        val tags = row.optJSONObject("tags") ?: return null
        if (savedAt <= 0 || id.isBlank()) return null
        val artworkValue = if (tags.isNull("artwork")) null else tags.optString("artwork").takeIf(String::isNotBlank)
        val artwork = artworkValue?.let { encoded ->
            val bytes = Base64.decode(encoded, Base64.DEFAULT)
            if (bytes.size > MAX_ARTWORK_BYTES) return null
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
        }
        TagHistoryRevision(
            id = id,
            savedAtMs = savedAt,
            tags = SongTagData(
                title = tags.optString("title"),
                album = tags.optString("album"),
                artist = tags.optString("artist"),
                albumArtist = tags.optString("albumArtist"),
                composer = tags.optString("composer"),
                conductor = tags.optString("conductor"),
                publisher = tags.optString("publisher"),
                genre = tags.optString("genre"),
                year = tags.optString("year"),
                trackNumber = tags.optString("trackNumber"),
                trackTotal = tags.optString("trackTotal"),
                discNumber = tags.optString("discNumber"),
                discTotal = tags.optString("discTotal"),
                lyrics = tags.optString("lyrics"),
                lyricist = tags.optString("lyricist"),
                arranger = tags.optString("arranger"),
                comment = tags.optString("comment"),
                musicBrainzRecordingId = tags.optString("musicBrainzRecordingId"),
                musicBrainzReleaseId = tags.optString("musicBrainzReleaseId"),
                musicBrainzArtistId = tags.optString("musicBrainzArtistId"),
                musicBrainzMetadataChanged = tags.optBoolean("musicBrainzMetadataChanged", false),
                artworkBitmap = artwork,
            ),
        )
    }.getOrNull()

    private fun keyFor(song: Song): String {
        val identity = song.localUri?.takeIf(String::isNotBlank)
            ?: song.localPath?.takeIf(String::isNotBlank)
            ?: song.videoId
        return MessageDigest.getInstance("SHA-256")
            .digest(identity.toByteArray(Charsets.UTF_8))
            .joinToString("") { byte -> "%02x".format(byte) }
    }

    private fun read(context: Context): JSONArray = runCatching {
        val file = File(context.applicationContext.filesDir, FILE_NAME)
        if (!file.isFile || file.length() > MAX_FILE_BYTES) JSONArray() else JSONArray(file.readText())
    }.getOrDefault(JSONArray())

    private fun write(context: Context, rows: JSONArray) {
        val atomic = AtomicFile(File(context.applicationContext.filesDir, FILE_NAME))
        var stream: java.io.FileOutputStream? = null
        try {
            stream = atomic.startWrite()
            stream.write(rows.toString().toByteArray(Charsets.UTF_8))
            atomic.finishWrite(stream)
        } catch (error: Exception) {
            stream?.let(atomic::failWrite)
            throw error
        }
    }

    private val KEY_PATTERN = Regex("[0-9a-f]{64}")
    private val TAG_STRING_FIELDS = listOf(
        "title", "album", "artist", "albumArtist", "composer", "conductor", "publisher", "genre", "year",
        "trackNumber", "trackTotal", "discNumber", "discTotal", "lyrics", "lyricist", "arranger", "comment",
        "musicBrainzRecordingId", "musicBrainzReleaseId", "musicBrainzArtistId",
    )
    private const val MAX_BACKUP_ROWS = 100_000
}
