package com.music.bitchord.feature.tageditor.data

import android.content.Context
import android.content.ContentUris
import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.system.Os
import android.system.OsConstants
import android.util.Log
import androidx.core.content.ContextCompat
import com.kyant.taglib.Picture
import com.kyant.taglib.TagLib
import com.music.bitchord.data.model.Song
import com.music.bitchord.feature.localmusic.data.LocalFolderGrantStore
import com.music.bitchord.feature.localmusic.data.LocalFolderRootResolver
import androidx.documentfile.provider.DocumentFile
import com.music.bitchord.feature.tageditor.domain.model.SongTagData
import com.music.bitchord.feature.tageditor.domain.model.TagField
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import java.io.IOException
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.max
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

object TagLibWriter {

    private const val TAG = "TagLibWriter"
    private const val BULK_ARTWORK_MAX_DIMENSION = 1600
    private const val MAX_EDITOR_ARTWORK_DIMENSION = 2048
    private const val MAX_BATCH_TAG_PROPERTIES = 256
    private const val MAX_BATCH_TAG_VALUE_CHARS = 500_000
    private const val MAX_BATCH_TAG_TOTAL_CHARS = 2_000_000L

    data class PreparedArtwork(val bytes: ByteArray, val mimeType: String)

    /** Decode a picker image at a bounded resolution before it is applied to a selection. */
    suspend fun prepareArtwork(context: Context, uri: Uri): PreparedArtwork? = withContext(Dispatchers.IO) {
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null

            var sampleSize = 1
            while (
                max(bounds.outWidth / sampleSize, bounds.outHeight / sampleSize) > BULK_ARTWORK_MAX_DIMENSION &&
                sampleSize <= Int.MAX_VALUE / 2
            ) {
                sampleSize *= 2
            }
            val options = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val bitmap = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, options)
            } ?: return@withContext null

            try {
                val mimeType = if (bitmap.hasAlpha()) "image/png" else "image/jpeg"
                val output = ByteArrayOutputStream()
                val format = if (bitmap.hasAlpha()) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
                val quality = if (format == Bitmap.CompressFormat.JPEG) 94 else 100
                if (!bitmap.compress(format, quality, output)) return@withContext null
                output.toByteArray().takeIf { it.isNotEmpty() && it.size <= 16 * 1024 * 1024 }
                    ?.let { PreparedArtwork(it, mimeType) }
            } finally {
                bitmap.recycle()
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Log.w(TAG, "Could not prepare artwork image", error)
            null
        }
    }

    /** Replace only the embedded front cover, preserving every audio tag. */
    suspend fun writeArtwork(context: Context, song: Song, artwork: PreparedArtwork): Boolean =
        withContext(Dispatchers.IO) {
            try {
                val descriptor = openFileDescriptor(context, song, "rw") ?: return@withContext false
                descriptor.use { pfd ->
                    val saved = TagLib.savePictures(
                        pfd.dup().detachFd(),
                        arrayOf(
                            Picture(
                                data = artwork.bytes,
                                description = "Front Cover",
                                pictureType = "Front Cover",
                                mimeType = artwork.mimeType,
                            ),
                        ),
                    )
                    if (!saved) return@withContext false
                }
                val uri = getUriForSong(song)
                val filePath = (if (uri != null) resolveFilePath(context, uri) else null) ?: song.localPath
                if (!filePath.isNullOrBlank()) scanFile(context, filePath)
                true
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.w(TAG, "Failed writing artwork for ${song.videoId}", error)
                false
            }
        }

    /** Write a front cover into an app-owned audio file without touching its audio frames. */
    suspend fun writeArtworkFile(file: File, artwork: PreparedArtwork): Boolean = withContext(Dispatchers.IO) {
        try {
            if (!file.isFile || file.length() <= 0L) return@withContext false
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_WRITE).use { descriptor ->
                TagLib.savePictures(
                    descriptor.dup().detachFd(),
                    arrayOf(
                        Picture(
                            data = artwork.bytes,
                            description = "Front Cover",
                            pictureType = "Front Cover",
                            mimeType = artwork.mimeType,
                        ),
                    ),
                )
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Log.w(TAG, "Failed writing artwork into ${file.name}", error)
            false
        }
    }

    /** Reads only the embedded comment tag; this avoids decoding artwork on the details path. */
    suspend fun readEmbeddedComment(context: Context, song: Song): String? = withContext(Dispatchers.IO) {
        runCatching {
            val descriptor = openFileDescriptor(context, song, "r") ?: return@runCatching null
            descriptor.use { pfd ->
                val properties = TagLib.getMetadata(pfd.dup().detachFd(), readPictures = false)
                    ?.propertyMap
                    .orEmpty()
                (properties["COMMENT"] ?: properties["comment"])
                    ?.firstOrNull()
                    ?.trim()
                    ?.takeIf(String::isNotBlank)
            }
        }.getOrNull()
    }

    suspend fun readTags(
        context: Context,
        song: Song,
        readArtwork: Boolean = true,
        strict: Boolean = false,
    ): SongTagData = withContext(Dispatchers.IO) {
        try {
            val pfd = openFileDescriptor(context, song, "r")
                ?: if (strict) throw IOException("Could not open audio file for tag reading")
                else return@withContext fallbackSongTagData(song)

            pfd.use { descriptor ->
                val metadata = TagLib.getMetadata(descriptor.dup().detachFd(), readPictures = false)
                if (strict && metadata == null) throw IOException("Could not read audio tags")
                val propMap = metadata?.propertyMap.orEmpty()
                if (strict && !isBoundedBatchTagMap(propMap)) throw IOException("Audio tags exceed safe batch-edit limits")
                val audioProps = TagLib.getAudioProperties(descriptor.dup().detachFd())

                fun get(key: String): String = propMap[key]?.firstOrNull()?.trim() ?: propMap[key.uppercase()]?.firstOrNull()?.trim() ?: ""

                val coverPicture = if (readArtwork) TagLib.getFrontCover(descriptor.dup().detachFd()) else null
                val coverBitmap = coverPicture?.data?.let(::decodeArtworkBitmap)

                SongTagData(
                    title = get("TITLE").ifEmpty { song.title },
                    album = get("ALBUM").ifEmpty { song.albumName ?: "" },
                    artist = get("ARTIST").ifEmpty { song.artist },
                    albumArtist = get("ALBUMARTIST"),
                    composer = get("COMPOSER"),
                    conductor = get("PRODUCER").ifEmpty { get("CONDUCTOR") },
                    publisher = get("COPYRIGHT").ifEmpty { get("LABEL") },
                    genre = get("GENRE"),
                    year = get("DATE").ifEmpty { get("YEAR") },
                    trackNumber = get("TRACKNUMBER"),
                    trackTotal = get("TRACKTOTAL"),
                    discNumber = get("DISCNUMBER"),
                    discTotal = get("DISCTOTAL"),
                    lyrics = get("LYRICS").ifEmpty { get("UNSYNCEDLYRICS") },
                    lyricist = get("LYRICIST"),
                    arranger = get("ARRANGER"),
                    comment = get("COMMENT"),
                    musicBrainzRecordingId = get("MUSICBRAINZ_TRACKID"),
                    musicBrainzReleaseId = get("MUSICBRAINZ_ALBUMID"),
                    musicBrainzArtistId = get("MUSICBRAINZ_ARTISTID"),
                    artworkBitmap = coverBitmap,
                )
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (t: Throwable) {
            if (strict) throw t
            Log.e(TAG, "Failed reading tags via TagLib for ${song.videoId}", t)
            fallbackSongTagData(song)
        }
    }

    suspend fun writeTags(
        context: Context,
        song: Song,
        data: SongTagData,
        writeMetadata: Boolean = true,
        fields: Set<TagField>? = null,
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            // Snapshot actual on-disk state, including the old cover, before
            // opening the file for writing. A failed read must never block a
            // valid tag edit; it only means that save cannot be undone later.
            val historyBefore = try {
                readTags(context, song, readArtwork = true, strict = true)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (historyError: Exception) {
                Log.w(TAG, "Could not snapshot old tags for ${song.videoId}", historyError)
                null
            }
            val pfd = openFileDescriptor(context, song, "rw") ?: return@withContext false

            val written = pfd.use { descriptor ->
                val writeTextFields = fields == null || fields.any { it.propertyKey != null }
                val shouldWriteMetadata = writeMetadata && writeTextFields
                val currentMetadata = if (shouldWriteMetadata) {
                    TagLib.getMetadata(descriptor.dup().detachFd(), false) ?: return@withContext false
                } else null
                val currentProps = currentMetadata?.propertyMap.orEmpty()
                if (fields != null && shouldWriteMetadata && !isBoundedBatchTagMap(currentProps)) {
                    return@withContext false
                }

                val newMap = hashMapOf<String, Array<String>>()
                newMap.putAll(currentProps)

                fun put(key: String, value: String) {
                    val trimmed = value.trim()
                    if (trimmed.isEmpty()) {
                        newMap.remove(key)
                        newMap.remove(key.uppercase())
                    } else {
                        newMap[key] = arrayOf(trimmed)
                    }
                }

                if (shouldWriteMetadata) {
                    for (field in TagField.entries) {
                        val key = field.propertyKey ?: continue
                        if (fields == null || field in fields) put(key, field.get(data))
                    }
                    if (fields == null && data.musicBrainzMetadataChanged) {
                        put("MUSICBRAINZ_TRACKID", data.musicBrainzRecordingId)
                        put("MUSICBRAINZ_ALBUMID", data.musicBrainzReleaseId)
                        put("MUSICBRAINZ_ARTISTID", data.musicBrainzArtistId)
                    }
                }

                // Editing descriptive tags or lyrics does not change the PCM
                // samples, so ReplayGain values remain valid and must survive
                // a metadata write. Only empty property entries are removed.
                val cleanedMap = newMap.filterValues { it.isNotEmpty() }
                    .mapValuesTo(hashMapOf()) { it.value }

                // Artwork-only changes should not rewrite the complete tag map.
                // Besides avoiding needless container churn, this lets formats
                // that support pictures but have limited text-tag support save
                // their cover independently.
                val propsOk = !shouldWriteMetadata ||
                    TagLib.savePropertyMap(descriptor.dup().detachFd(), cleanedMap)

                val writeArtwork = fields == null || TagField.ARTWORK in fields
                val artworkOk = if (data.artworkChanged && writeArtwork) {
                    if (data.artworkDeleted || data.artworkBitmap == null) {
                        TagLib.savePictures(descriptor.dup().detachFd(), arrayOf())
                    } else {
                        val stream = ByteArrayOutputStream()
                        if (!data.artworkBitmap.compress(Bitmap.CompressFormat.JPEG, 95, stream)) {
                            false
                        } else {
                            val bytes = stream.toByteArray()
                            if (bytes.isEmpty()) {
                                false
                            } else {
                                val pic = Picture(
                                    data = bytes,
                                    description = "Front Cover",
                                    pictureType = "Front Cover",
                                    mimeType = "image/jpeg",
                                )
                                TagLib.savePictures(descriptor.dup().detachFd(), arrayOf(pic))
                            }
                        }
                    }
                } else true

                val uri = getUriForSong(song)
                val filePath = (if (uri != null) resolveFilePath(context, uri) else null) ?: song.localPath
                if (propsOk && artworkOk && !filePath.isNullOrBlank()) {
                    scanFile(context, filePath)
                }

                propsOk && artworkOk
            }
            if (written && historyBefore != null) {
                try {
                    TagChangeHistoryStore.record(context, song, historyBefore)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (historyError: Exception) {
                    Log.w(TAG, "Could not save tag history for ${song.videoId}", historyError)
                }
            }
            written
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (t: Throwable) {
            Log.e(TAG, "Failed writing tags via TagLib for ${song.videoId}", t)
            false
        }
    }

    private suspend fun scanFile(context: Context, path: String): String? =
        suspendCancellableCoroutine { cont ->
            MediaScannerConnection.scanFile(context, arrayOf(path), null) { _, scannedUri ->
                if (cont.isActive) cont.resume(scannedUri?.toString())
            }
        }

    /** URI suitable for a per-item MediaStore approval or an existing persisted SAF grant. */
    fun permissionUriForSong(context: Context, song: Song): Uri? {
        val original = getUriForSong(song)
        if (original?.scheme == "content") return original
        val path = original?.path ?: song.localPath ?: return original
        val mediaUri = runCatching {
            context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                arrayOf(MediaStore.Audio.Media._ID),
                "${MediaStore.Audio.Media.DATA} = ?",
                arrayOf(File(path).canonicalPath),
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        cursor.getLong(0),
                    )
                } else null
            }
        }.getOrNull()
        return mediaUri ?: resolveSafDocument(context, path)
    }

    private fun resolveSafDocument(context: Context, absolutePath: String): Uri? = runCatching {
        val target = File(absolutePath).canonicalPath
        val matchingGrant = LocalFolderGrantStore.getAll(context)
            .mapNotNull { treeUri ->
                val rootPath = LocalFolderRootResolver.resolve(context, treeUri) ?: return@mapNotNull null
                val root = File(rootPath).canonicalPath.trimEnd(File.separatorChar)
                val containsTarget = target == root || target.startsWith(root + File.separator)
                if (containsTarget) treeUri to root else null
            }
            .maxByOrNull { (_, root) -> root.length }
            ?: return null
        val (treeUri, root) = matchingGrant
        val relative = target.removePrefix(root).trimStart(File.separatorChar)
        var document = DocumentFile.fromTreeUri(context, treeUri) ?: return null
        for (segment in relative.split(File.separatorChar).filter(String::isNotBlank)) {
            document = document.findFile(segment) ?: return null
        }
        document.uri
    }.getOrNull()

    private fun getUriForSong(song: Song): Uri? {
        val raw = song.localUri ?: song.videoId
        return when {
            raw.startsWith("content://") || raw.startsWith("file://") -> Uri.parse(raw)
            !song.localPath.isNullOrBlank() -> Uri.fromFile(File(song.localPath))
            else -> null
        }
    }

    private fun openFileDescriptor(context: Context, song: Song, mode: String): ParcelFileDescriptor? {
        val uri = permissionUriForSong(context, song) ?: getUriForSong(song)
        val writing = mode.contains("w")
        val localFile = song.localPath?.let(::File)?.takeIf(File::isFile)

        // Direct paths are restricted to app-owned files. Shared media uses
        // the MediaStore approval or persisted SAF document grant resolved above.
        if (uri?.scheme == "file") {
            val file = File(uri.path ?: return null)
            val allowed = if (writing) {
                canWriteDirectFile(context, file)
            } else {
                canReadDirectFile(context, file)
            }
            if (allowed) openDirectFile(file, writing)?.let { return it }
        }
        val canUseLocalPath = localFile?.let { file ->
            if (writing) canWriteDirectFile(context, file) else canReadDirectFile(context, file)
        } == true
        if (localFile != null && canUseLocalPath) {
            openDirectFile(localFile, writing)?.let { return it }
        }

        if (uri != null && uri.scheme != "file") {
            val pfd = runCatching {
                context.contentResolver.openFileDescriptor(uri, mode)
            }.onFailure {
                Log.w(TAG, "Provider could not open ${uri.scheme} audio URI for $mode", it)
            }.getOrNull()
            if (pfd != null) {
                if (isSeekable(pfd)) return pfd
                runCatching { pfd.close() }
                Log.w(TAG, "Audio provider returned a non-seekable descriptor for $uri")
            }
        }

        if (localFile != null && canUseLocalPath) {
            return openDirectFile(localFile, writing)
        }
        return null
    }

    private fun openDirectFile(file: File, writing: Boolean): ParcelFileDescriptor? = runCatching {
        val pfdMode = if (writing) {
            ParcelFileDescriptor.MODE_READ_WRITE
        } else {
            ParcelFileDescriptor.MODE_READ_ONLY
        }
        ParcelFileDescriptor.open(file, pfdMode)
    }.getOrNull()

    private fun isSeekable(descriptor: ParcelFileDescriptor): Boolean =
        runCatching {
            Os.lseek(descriptor.fileDescriptor, 0L, OsConstants.SEEK_CUR)
        }.isSuccess

    private fun canReadDirectFile(context: Context, file: File): Boolean {
        if (!file.isFile) return false
        if (isAppSpecificFile(context, file)) return true
        val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED ||
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && Environment.isExternalStorageManager()
    }

    private fun canWriteDirectFile(context: Context, file: File): Boolean {
        if (!file.isFile) return false
        if (isAppSpecificFile(context, file)) return true
        return if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.WRITE_EXTERNAL_STORAGE,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && Environment.isExternalStorageManager()
        }
    }

    private fun isAppSpecificFile(context: Context, file: File): Boolean {
        val path = runCatching { file.canonicalPath }.getOrNull() ?: return false
        val roots = buildList {
            add(context.filesDir)
            add(context.cacheDir)
            context.externalCacheDir?.let(::add)
            context.getExternalFilesDirs(null).filterNotNull().forEach(::add)
        }.mapNotNull { runCatching { it.canonicalPath }.getOrNull() }
        return roots.any { root -> path == root || path.startsWith(root + File.separator) }
    }

    private fun resolveFilePath(context: Context, uri: Uri): String? = runCatching {
        if (uri.scheme == "file") return uri.path
        if (uri.scheme != "content") return null
        val proj = arrayOf(MediaStore.Audio.Media.DATA)
        context.contentResolver.query(uri, proj, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                if (idx != -1) cursor.getString(idx) else null
            } else null
        }
    }.getOrNull()

    private fun fallbackSongTagData(song: Song): SongTagData =
        SongTagData(
            title = song.title,
            artist = song.artist,
            album = song.albumName ?: "",
        )

    private fun decodeArtworkBitmap(bytes: ByteArray): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sampleSize = 1
        while (max(bounds.outWidth / sampleSize, bounds.outHeight / sampleSize) > MAX_EDITOR_ARTWORK_DIMENSION) {
            sampleSize *= 2
        }
        return BitmapFactory.decodeByteArray(
            bytes,
            0,
            bytes.size,
            BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            },
        )
    }

    private fun isBoundedBatchTagMap(properties: Map<String, Array<String>>): Boolean {
        if (properties.size > MAX_BATCH_TAG_PROPERTIES) return false
        var totalChars = 0L
        for (values in properties.values) {
            for (value in values) {
                if (value.length > MAX_BATCH_TAG_VALUE_CHARS) return false
                totalChars += value.length
                if (totalChars > MAX_BATCH_TAG_TOTAL_CHARS) return false
            }
        }
        return true
    }
}
