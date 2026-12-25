package com.music.bitchord.data.sources

import android.graphics.BitmapFactory
import android.net.Uri
import coil3.disk.DiskCache
import coil3.ImageLoader
import coil3.decode.DataSource
import coil3.decode.ImageSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.SourceFetchResult
import coil3.request.Options
import coil3.toAndroidUri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okio.FileSystem
import okio.buffer
import okio.source

/** Fetches private server artwork without putting auth tokens in image URLs or media metadata. */
class RemoteServerArtworkFetcher(
    private val uri: Uri,
    private val options: Options,
    private val diskCache: DiskCache?,
) : Fetcher {
    override suspend fun fetch(): FetchResult? = withContext(Dispatchers.IO) {
        try {
            // Coil writes its disk cache only for its own network fetcher, so
            // a custom fetcher has to read and write it itself.
            val key = options.diskCacheKey ?: uri.toString()
            if (options.diskCachePolicy.readEnabled) {
                diskCache?.openSnapshot(key)?.let { snapshot ->
                    return@withContext SourceFetchResult(
                        source = ImageSource(
                            file = snapshot.data,
                            fileSystem = diskCache.fileSystem,
                            diskCacheKey = key,
                            closeable = snapshot,
                        ),
                        mimeType = null,
                        dataSource = DataSource.DISK,
                    )
                }
            }
            val bytes = SourceRegistry.loadRemoteServerArtwork(uri) ?: return@withContext null
            if (bytes.isEmpty() || bytes.size > MAX_IMAGE_BYTES) return@withContext null
            if (options.diskCachePolicy.writeEnabled) save(key, bytes)
            SourceFetchResult(
                source = ImageSource(bytes.inputStream().source().buffer(), FileSystem.SYSTEM),
                mimeType = null,
                dataSource = DataSource.NETWORK,
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
    }

    /** Best effort: a failed write only means fetching again next time. */
    private fun save(key: String, bytes: ByteArray) {
        val cache = diskCache ?: return
        // Never persist an error page or other non-image response.
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0) return
        val editor = cache.openEditor(key) ?: return
        try {
            cache.fileSystem.write(editor.data) { write(bytes) }
            editor.commit()
        } catch (_: Exception) {
            runCatching { editor.abort() }
        }
    }

    class CoilUriFactory : Fetcher.Factory<coil3.Uri> {
        override fun create(data: coil3.Uri, options: Options, imageLoader: ImageLoader): Fetcher? {
            val uri = data.toAndroidUri()
            return if (isRemoteArt(uri)) RemoteServerArtworkFetcher(uri, options, imageLoader.diskCache) else null
        }
    }

    class AndroidUriFactory : Fetcher.Factory<Uri> {
        override fun create(data: Uri, options: Options, imageLoader: ImageLoader): Fetcher? =
            if (isRemoteArt(data)) RemoteServerArtworkFetcher(data, options, imageLoader.diskCache) else null
    }

    companion object {
        private const val MAX_IMAGE_BYTES = 16 * 1024 * 1024
        private fun isRemoteArt(uri: Uri) = uri.scheme == "bitchord" && uri.authority == "server-art"
    }
}
