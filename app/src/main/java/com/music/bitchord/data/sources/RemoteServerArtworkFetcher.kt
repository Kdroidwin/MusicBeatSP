package com.music.bitchord.data.sources

import android.net.Uri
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
) : Fetcher {
    override suspend fun fetch(): FetchResult? = withContext(Dispatchers.IO) {
        try {
            val bytes = SourceRegistry.loadRemoteServerArtwork(uri) ?: return@withContext null
            if (bytes.isEmpty() || bytes.size > MAX_IMAGE_BYTES) return@withContext null
            // Return the encoded source so Coil can apply its normal disk cache.
            // Returning a decoded ImageFetchResult here bypassed that cache and
            // made every remote-library artwork request hit the server again
            // after the process/memory cache was cleared.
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

    class CoilUriFactory : Fetcher.Factory<coil3.Uri> {
        override fun create(data: coil3.Uri, options: Options, imageLoader: ImageLoader): Fetcher? {
            val uri = data.toAndroidUri()
            return if (isRemoteArt(uri)) RemoteServerArtworkFetcher(uri) else null
        }
    }

    class AndroidUriFactory : Fetcher.Factory<Uri> {
        override fun create(data: Uri, options: Options, imageLoader: ImageLoader): Fetcher? =
            if (isRemoteArt(data)) RemoteServerArtworkFetcher(data) else null
    }

    companion object {
        private const val MAX_IMAGE_BYTES = 16 * 1024 * 1024
        private fun isRemoteArt(uri: Uri) = uri.scheme == "bitchord" && uri.authority == "server-art"
    }
}
