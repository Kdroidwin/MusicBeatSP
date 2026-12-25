package com.music.bitchord.feature.localmusic.coil

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.os.SystemClock
import coil3.ImageLoader
import coil3.asImage
import coil3.decode.DataSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.ImageFetchResult
import coil3.request.Options
import coil3.size.pxOrElse
import coil3.toAndroidUri
import com.kyant.taglib.TagLib
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.settings.FolderArtworkFallbackMode
import com.music.bitchord.data.model.LOCAL_AUDIO_ARTWORK_PARAMETER
import com.music.bitchord.data.model.LOCAL_ARTWORK_FALLBACK_MODE_PARAMETER
import com.music.bitchord.data.model.LOCAL_ARTWORK_MODIFIED_PARAMETER
import com.music.bitchord.data.model.LOCAL_ARTWORK_SIZE_PARAMETER
import com.music.bitchord.data.model.LOCAL_ARTWORK_SOURCE_POLICY_PARAMETER
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

private const val DEFAULT_THUMBNAIL_PX = 256
private const val FAST_THUMBNAIL_PX = 640
private const val MAX_ARTWORK_PX = 1600
private const val MAX_CACHED_ARTWORK_BYTES = 8 * 1024 * 1024

/**
 * Coil 3 Fetcher that extracts genuine track-level embedded artwork directly
 * from local audio files via native TagLib / MediaMetadataRetriever, then uses
 * directory cover sidecars only when the user's fallback setting permits them.
 *
 * This prevents tracks sharing generic album names (e.g. "Music" or "Unknown")
 * from colliding under a single MediaStore album_id and showing the wrong album art.
 */
class LocalAudioArtworkFetcher(
    private val context: Context,
    private val uri: Uri,
    private val options: Options,
) : Fetcher {

    override suspend fun fetch(): FetchResult? = withContext(Dispatchers.IO) {
        try {
            fetchArtwork()
        } catch (cancelled: CancellationException) {
            // Coil cancels requests as list rows leave the viewport. Do not turn
            // that into a failed image and continue parsing the audio file.
            throw cancelled
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun fetchArtwork(): FetchResult? {
        val cleanUri = uri.withoutArtworkRequestParameters()
        val requestedPx = maxOf(
            options.size.width.pxOrElse { 0 },
            options.size.height.pxOrElse { 0 },
            uri.getQueryParameter(LOCAL_ARTWORK_SIZE_PARAMETER)?.toIntOrNull() ?: 0,
        ).takeIf { it > 0 }?.coerceIn(256, MAX_ARTWORK_PX) ?: DEFAULT_THUMBNAIL_PX

        // Fast path for list thumbnails: the URI and its modification marker
        // identify the cover, so no MediaStore query or audio-file stat is
        // needed. Those are slow once Android has dropped its own caches.
        // Song artwork requests carry our explicit marker. Collection rows may
        // carry only the timestamp already attached by MediaStore, so accept
        // that too; both forms are included in the stable cache key.
        val modifiedMarker = uri.getQueryParameter(LOCAL_ARTWORK_MODIFIED_PARAMETER)
            ?.takeIf(String::isNotBlank)
            ?: uri.getQueryParameter("t")?.takeIf(String::isNotBlank)
        val fastKey = if (requestedPx <= FAST_THUMBNAIL_PX && uri.scheme == "content" &&
            !modifiedMarker.isNullOrBlank()
        ) "uri:$cleanUri|modified=$modifiedMarker" else null
        fastKey?.let { LocalArtworkCache.cachedArtworkBitmap(context, it, requestedPx) }?.let { cached ->
            return ImageFetchResult(
                image = cached.asImage(),
                isSampled = false,
                dataSource = DataSource.MEMORY_CACHE,
            )
        }

        // Read the track itself first. MediaStore's audio thumbnails and album
        // art provider can silently use arbitrary sibling folder images, before
        // the app's fallback setting has a chance to reject them.
        val embeddedCacheKey = embeddedCacheKey(context, uri, cleanUri)
        LocalArtworkCache.cachedArtworkBitmap(context, embeddedCacheKey, requestedPx)?.let { cached ->
            fastKey?.let { LocalArtworkCache.saveArtworkBitmap(context, it, requestedPx, cached) }
            // Coil skips the crossfade only for MEMORY_CACHE. Fading in a cover
            // that was already saved looks like it is being loaded again.
            return ImageFetchResult(
                image = cached.asImage(),
                isSampled = false,
                dataSource = DataSource.MEMORY_CACHE,
            )
        }
        val embeddedBitmap = LocalArtworkCache.embeddedArtworkBitmap(
            context = context,
            sourceKey = embeddedCacheKey,
            maxDim = requestedPx,
            loadEncoded = { extractEmbeddedCoverBytes(context, uri) },
            decode = ::decodeCoverBitmap,
        )
        if (embeddedBitmap != null) {
            // Embedded covers only: a folder image can change without the
            // audio file's modification marker changing.
            fastKey?.let { LocalArtworkCache.saveArtworkBitmap(context, it, requestedPx, embeddedBitmap) }
            return ImageFetchResult(
                image = embeddedBitmap.asImage(),
                isSampled = false,
                dataSource = DataSource.DISK,
            )
        }

        val folderFallbackAllowed = when (AppSettings.folderArtworkFallbackMode.value) {
            FolderArtworkFallbackMode.DISABLED -> false
            FolderArtworkFallbackMode.ALWAYS -> true
            FolderArtworkFallbackMode.SINGLE_ALBUM -> folderContainsSingleAlbum(context, cleanUri)
        }
        if (folderFallbackAllowed) {
            findFolderCover(context, cleanUri, requestedPx)?.let { folderBitmap ->
                return ImageFetchResult(
                    image = folderBitmap.asImage(),
                    isSampled = false,
                    dataSource = DataSource.DISK,
                )
            }
        }

        return null
    }

    private fun embeddedCacheKey(context: Context, uri: Uri, cleanUri: Uri): String {
        // Preload requests often arrive as MediaStore content:// URIs, while a
        // downloaded queue entry may later use the same file:// path. Key both
        // forms by their physical file identity when MediaStore exposes it, so
        // playback can reuse what startup preload already extracted.
        val filePath = if (cleanUri.scheme == "file") cleanUri.path else resolveFilePath(context, cleanUri)
        val file = filePath?.let(::File)?.takeIf { it.isFile }
        return if (file != null) {
            buildString {
                append("local-file:").append(runCatching { file.canonicalPath }.getOrDefault(file.absolutePath))
                append("|modified=").append(file.lastModified())
                append("|length=").append(file.length())
            }
        } else {
            buildString {
                append(cleanUri.normalizeScheme())
                // If a provider does not expose a filesystem path, MediaStore's
                // modification marker still separates an edited file's cover.
                uri.getQueryParameter(LOCAL_ARTWORK_MODIFIED_PARAMETER)?.let {
                    append("|modified=").append(it)
                }
            }
        }
    }

    private fun extractEmbeddedCoverBytes(context: Context, uri: Uri): ByteArray? {
        // First try native TagLib (fast C++ tag parser)
        val pfd = openFileDescriptor(context, uri)
        if (pfd != null) {
            val tagLibBytes = pfd.use { descriptor ->
                runCatching {
                    val coverPicture = TagLib.getFrontCover(descriptor.dup().detachFd())
                    val bytes = coverPicture?.data ?: return@use null
                    bytes.takeIf(ByteArray::isNotEmpty)
                }.getOrNull()
            }
            if (tagLibBytes != null) return tagLibBytes
        }

        // Second fallback: MediaMetadataRetriever
        return runCatching {
            val mmr = MediaMetadataRetriever()
            try {
                val cleanUri = uri.withoutArtworkRequestParameters()
                if (cleanUri.scheme == "file") {
                    mmr.setDataSource(cleanUri.path)
                } else {
                    mmr.setDataSource(context, cleanUri)
                }
                val picBytes = mmr.embeddedPicture
                picBytes?.takeIf(ByteArray::isNotEmpty)
            } finally {
                mmr.release()
            }
        }.getOrNull()
    }

    private fun decodeCoverBitmap(bytes: ByteArray, maxDim: Int = 1200): Bitmap? {
        val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, boundsOptions)
        val width = boundsOptions.outWidth
        val height = boundsOptions.outHeight
        if (width <= 0 || height <= 0) return null

        var sampleSize = 1
        while (width / sampleSize > maxDim * 1.5 || height / sampleSize > maxDim * 1.5) {
            sampleSize *= 2
        }

        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOptions)
    }

    private fun openFileDescriptor(context: Context, uri: Uri): ParcelFileDescriptor? {
        val cleanUri = uri.withoutArtworkRequestParameters()
        val pfd = runCatching {
            if (cleanUri.scheme == "file") {
                val file = File(cleanUri.path ?: return null)
                if (file.exists() && file.canRead()) {
                    ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                } else null
            } else {
                context.contentResolver.openFileDescriptor(cleanUri, "r")
            }
        }.getOrNull()
        if (pfd != null) return pfd

        val filePath = resolveFilePath(context, uri)
        if (!filePath.isNullOrBlank()) {
            val file = File(filePath)
            if (file.exists() && file.canRead()) {
                return runCatching {
                    ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                }.getOrNull()
            }
        }
        return null
    }

    private suspend fun findFolderCover(context: Context, uri: Uri, maxDim: Int): Bitmap? {
        val filePath = resolveFilePath(context, uri) ?: return null
        val parent = File(filePath).parentFile ?: return null
        if (!parent.exists() || !parent.isDirectory) return null

        val candidates = listOf(
            "cover.jpg", "cover.png", "cover.jpeg", "cover.webp",
            "folder.jpg", "folder.png", "folder.jpeg", "folder.webp",
            "front.jpg", "front.png", "front.jpeg", "front.webp",
            "albumart.jpg", "albumart.png", "albumart.jpeg", "albumart.webp",
        )
        for (name in candidates) {
            val file = File(parent, name)
            if (file.exists() && file.isFile && file.canRead()) {
                val cacheKey = "folder:${file.absolutePath}|modified=${file.lastModified()}|length=${file.length()}"
                // Looks up the saved thumbnail first, so a repeat visit does
                // not read and hash the full-size cover file again.
                val bitmap = LocalArtworkCache.embeddedArtworkBitmap(
                    context = context,
                    sourceKey = cacheKey,
                    maxDim = maxDim,
                    loadEncoded = {
                        runCatching { file.inputStream().use(::readBoundedArtworkBytes) }.getOrNull()
                    },
                    decode = ::decodeCoverBitmap,
                ) ?: decodeCoverFile(file, maxDim)
                if (bitmap != null) return bitmap
            }
        }
        return null
    }

    /**
     * Returns true only when MediaStore can identify exactly one album among
     * the audio files directly inside this folder. Unknown album tags fail
     * closed: without them we cannot know whether one folder image belongs to
     * multiple releases.
     */
    private fun folderContainsSingleAlbum(context: Context, uri: Uri): Boolean {
        val audioPath = resolveFilePath(context, uri) ?: return false
        val folder = File(audioPath).parentFile ?: return false
        val folderPath = runCatching { folder.canonicalPath }.getOrDefault(folder.absolutePath)
        val now = SystemClock.elapsedRealtime()
        val directoryModified = folder.lastModified()
        folderAlbumCache[folderPath]?.let { cached ->
            if (cached.directoryModified == directoryModified && now - cached.checkedAtMs < FOLDER_ALBUM_CACHE_TTL_MS) {
                return cached.containsSingleAlbum
            }
        }

        val containsSingleAlbum = runCatching {
            val projection = buildList {
                add(MediaStore.Audio.Media.DATA)
                add(MediaStore.Audio.Media.ALBUM_ID)
                add(MediaStore.Audio.Media.ALBUM)
                add(MediaStore.Audio.Media.ARTIST)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) add("album_artist")
            }.toTypedArray()
            val identities = mutableSetOf<String>()
            var sawAudioFile = false
            var hasUnknownAlbum = false
            val volumeUris = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                runCatching {
                    MediaStore.getExternalVolumeNames(context)
                        .filter { it.isNotBlank() && it != MediaStore.VOLUME_EXTERNAL }
                        .map { volumeName -> MediaStore.Audio.Media.getContentUri(volumeName) }
                }.getOrDefault(emptyList())
            } else emptyList()
            val queryUris = volumeUris.ifEmpty { listOf(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI) }
            var queriedAnyVolume = false
            for (collectionUri in queryUris) {
                val cursor = context.contentResolver.query(
                    collectionUri,
                    projection,
                    "${MediaStore.Audio.Media.DATA} LIKE ?",
                    arrayOf("${folderPath.trimEnd('/')}/%"),
                    null,
                ) ?: continue
                queriedAnyVolume = true
                cursor.use {
                    val dataColumn = it.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
                    val albumIdColumn = it.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                    val albumColumn = it.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                    val artistColumn = it.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                    val albumArtistColumn = it.getColumnIndex("album_artist")
                    while (it.moveToNext()) {
                        val candidatePath = it.getString(dataColumn) ?: continue
                        val candidateFolder = File(candidatePath).parentFile?.let { parent ->
                            runCatching { parent.canonicalPath }.getOrDefault(parent.absolutePath)
                        }
                        if (candidateFolder != folderPath) continue
                        sawAudioFile = true
                        val albumId = it.getLong(albumIdColumn)
                        val identity = if (albumId > 0L) {
                            "id:$albumId"
                        } else {
                            val album = it.getString(albumColumn)?.trim().orEmpty()
                            if (album.isBlank() || album == "<unknown>") {
                                hasUnknownAlbum = true
                                continue
                            }
                            val albumArtist = albumArtistColumn.takeIf { it >= 0 }
                                ?.let(it::getString)
                                ?.trim()
                                .orEmpty()
                                .ifBlank { it.getString(artistColumn)?.trim().orEmpty() }
                            "tags:${albumArtist.lowercase(Locale.ROOT)}\u0000${album.lowercase(Locale.ROOT)}"
                        }
                        identities += identity
                        if (identities.size > 1) return@runCatching false
                    }
                }
            }
            queriedAnyVolume && sawAudioFile && identities.size == 1 && !hasUnknownAlbum
        }.getOrDefault(false)

        folderAlbumCache[folderPath] = CachedFolderAlbumResult(
            directoryModified = directoryModified,
            checkedAtMs = now,
            containsSingleAlbum = containsSingleAlbum,
        )
        if (folderAlbumCache.size > MAX_FOLDER_ALBUM_CACHE_ENTRIES) {
            folderAlbumCache.keys.firstOrNull { it != folderPath }?.let(folderAlbumCache::remove)
        }
        return containsSingleAlbum
    }

    private fun resolveFilePath(context: Context, uri: Uri): String? {
        if (uri.scheme == "file") return uri.path
        if (uri.scheme != "content") return null
        val cleanUri = uri.withoutArtworkRequestParameters()
        val cacheKey = cleanUri.normalizeScheme().toString()
        val now = SystemClock.elapsedRealtime()
        val cached = resolvedPathCache.compute(cacheKey) { _, previous ->
            when {
                previous?.path != null && File(previous.path).isFile -> previous
                previous?.path == null && previous != null && now - previous.cachedAtMs < NEGATIVE_PATH_CACHE_MS -> previous
                else -> {
                    val path = runCatching {
                        context.contentResolver.query(
                            cleanUri,
                            arrayOf(MediaStore.Audio.Media.DATA),
                            null,
                            null,
                            null,
                        )?.use { cursor ->
                            if (cursor.moveToFirst()) {
                                val index = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                                if (index >= 0) cursor.getString(index) else null
                            } else null
                        }
                    }.getOrNull()
                    CachedResolvedPath(path, now)
                }
            }
        }
        if (resolvedPathCache.size > MAX_RESOLVED_PATHS) {
            resolvedPathCache.keys.firstOrNull { it != cacheKey }?.let(resolvedPathCache::remove)
        }
        return cached?.path
    }

    /** Avoid retaining unexpectedly large provider/sidecar files in app storage. */
    private fun readBoundedArtworkBytes(input: InputStream): ByteArray? {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        var total = 0
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            total += read
            if (total > MAX_CACHED_ARTWORK_BYTES) return null
            output.write(buffer, 0, read)
        }
        return output.toByteArray().takeIf(ByteArray::isNotEmpty)
    }

    private fun decodeCoverFile(file: File, maxDim: Int): Bitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
        BitmapFactory.decodeFile(
            file.absolutePath,
            scaledOptions(bounds.outWidth, bounds.outHeight, maxDim),
        )
    }.getOrNull()

    private fun scaledOptions(width: Int, height: Int, maxDim: Int) = BitmapFactory.Options().apply {
        var sampleSize = 1
        while (width / sampleSize > maxDim * 1.5 || height / sampleSize > maxDim * 1.5) {
            sampleSize *= 2
        }
        inSampleSize = sampleSize
        inPreferredConfig = Bitmap.Config.ARGB_8888
    }

    companion object {
        private const val MAX_RESOLVED_PATHS = 512
        private const val NEGATIVE_PATH_CACHE_MS = 30_000L
        private const val MAX_FOLDER_ALBUM_CACHE_ENTRIES = 256
        private const val FOLDER_ALBUM_CACHE_TTL_MS = 60_000L
        private data class CachedResolvedPath(val path: String?, val cachedAtMs: Long)
        private val resolvedPathCache = ConcurrentHashMap<String, CachedResolvedPath>()
        private data class CachedFolderAlbumResult(
            val directoryModified: Long,
            val checkedAtMs: Long,
            val containsSingleAlbum: Boolean,
        )
        private val folderAlbumCache = ConcurrentHashMap<String, CachedFolderAlbumResult>()

        fun isLocalAudioUri(uri: Uri): Boolean {
            val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: return false
            if (scheme !in setOf("content", "file")) return false
            if (uri.getQueryParameter(LOCAL_AUDIO_ARTWORK_PARAMETER) == "1") return true
            if (scheme == "content") {
                val authority = uri.authority?.lowercase(Locale.ROOT) ?: ""
                val path = uri.path?.lowercase(Locale.ROOT) ?: ""
                return (authority == "media" || authority.endsWith(".media") || authority == "com.android.providers.media.documents") &&
                    (path.contains("/audio/media") || path.contains("/audio/"))
            }
            if (scheme == "file") {
                val path = uri.path?.lowercase(Locale.ROOT) ?: ""
                return path.endsWith(".mp3") || path.endsWith(".flac") ||
                    path.endsWith(".m4a") || path.endsWith(".ogg") ||
                    path.endsWith(".opus") || path.endsWith(".wav") ||
                    path.endsWith(".aac") || path.endsWith(".webm") ||
                    path.endsWith(".3gp")
            }
            return false
        }
    }

    class CoilUriFactory(private val context: Context) : Fetcher.Factory<coil3.Uri> {
        override fun create(
            data: coil3.Uri,
            options: Options,
            imageLoader: ImageLoader,
        ): Fetcher? {
            val androidUri = data.toAndroidUri()
            if (isLocalAudioUri(androidUri)) {
                return LocalAudioArtworkFetcher(context, androidUri, options)
            }
            return null
        }
    }

    class AndroidUriFactory(private val context: Context) : Fetcher.Factory<Uri> {
        override fun create(
            data: Uri,
            options: Options,
            imageLoader: ImageLoader,
        ): Fetcher? {
            if (isLocalAudioUri(data)) {
                return LocalAudioArtworkFetcher(context, data, options)
            }
            return null
        }
    }
}

/** Removes only Coil hints, preserving query parameters a document provider needs. */
private fun Uri.withoutArtworkRequestParameters(): Uri {
    val ownParameters = setOf(
        LOCAL_ARTWORK_SIZE_PARAMETER,
        LOCAL_AUDIO_ARTWORK_PARAMETER,
        LOCAL_ARTWORK_FALLBACK_MODE_PARAMETER,
        LOCAL_ARTWORK_SOURCE_POLICY_PARAMETER,
        LOCAL_ARTWORK_MODIFIED_PARAMETER,
    )
    val existing = queryParameterNames
    if (existing.none(ownParameters::contains)) return this

    return buildUpon().clearQuery().apply {
        existing.filterNot(ownParameters::contains).forEach { name ->
            getQueryParameters(name).forEach { value -> appendQueryParameter(name, value) }
        }
    }.build()
}
