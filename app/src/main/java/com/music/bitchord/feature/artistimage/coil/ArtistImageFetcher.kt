package com.music.bitchord.feature.artistimage.coil

import coil3.ImageLoader
import coil3.decode.DataSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.ImageFetchResult
import coil3.request.ImageRequest
import coil3.request.Options
import coil3.request.SuccessResult
import com.music.bitchord.data.YtMusicRepository
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.feature.artistimage.data.DeezerArtistService
import com.music.bitchord.feature.artistimage.data.ArtistThumbnailUrlCache
import com.music.bitchord.feature.artistimage.model.ArtistImage

/**
 * Coil 3 Fetcher for [ArtistImage] that resolves the artist through YouTube Music,
 * with optional Deezer and track-art fallbacks.
 */
class ArtistImageFetcher(
    private val loader: ImageLoader,
    private val options: Options,
    private val image: ArtistImage,
) : Fetcher {

    override suspend fun fetch(): FetchResult? {
        val customArtworkUrl = image.customArtworkUrl?.takeIf(String::isNotBlank)
        // Hybrid/online artist thumbnails come from YouTube Music. The Deezer
        // switch controls only the optional Deezer fallback and must not gate
        // YouTube Music artwork. User-selected images remain the first choice.
        val context = options.context
        val youtubeMusicUrl = if (
            customArtworkUrl == null &&
            image.allowOnlineLookup &&
            AppSettings.youtubeMusicNetworkAllowed
        ) {
            val saved = ArtistThumbnailUrlCache.get(context, image.name)
            when {
                saved?.isFresh == true -> saved.url
                saved == null && ArtistThumbnailUrlCache.isRecentMiss(context, image.name) -> null
                else -> {
                    val lookup = YtMusicRepository.findArtistPage(image.name)
                    // An artist page without a picture is a miss too; otherwise
                    // it is searched again after every process restart.
                    if (lookup.exceptionOrNull() is NoSuchElementException ||
                        (lookup.isSuccess && lookup.getOrNull()?.thumbnailUrl == null)
                    ) {
                        ArtistThumbnailUrlCache.putMiss(context, image.name)
                    }
                    lookup.getOrNull()?.thumbnailUrl
                        ?.also { ArtistThumbnailUrlCache.put(context, image.name, it) }
                        ?: saved?.url
                }
            }
        } else {
            null
        }
        // Persisted too: the service's own cache is lost with the process.
        val deezerKey = "deezer:${image.isLarge}:${image.name}"
        val deezerUrl = if (customArtworkUrl == null && youtubeMusicUrl == null &&
            image.allowOnlineLookup && AppSettings.artistDeezerArtworkEnabled.value
        ) {
            val saved = ArtistThumbnailUrlCache.get(context, deezerKey)
            when {
                saved?.isFresh == true -> saved.url
                saved == null && ArtistThumbnailUrlCache.isRecentMiss(context, deezerKey) -> null
                else -> {
                    val url = DeezerArtistService.getArtistImageUrl(image.name, image.isLarge)
                    if (url != null) {
                        ArtistThumbnailUrlCache.put(context, deezerKey, url)
                    } else if (DeezerArtistService.isConfirmedMiss(image.name, image.isLarge)) {
                        ArtistThumbnailUrlCache.putMiss(context, deezerKey)
                    }
                    url ?: saved?.url
                }
            }
        } else null
        // Local/old artist mode must stay with local artwork. A fallback may
        // itself be a remote thumbnail, so suppress both HTTP schemes when
        // online lookup is disabled.
        val fallbackUrl = image.fallbackUrl?.takeIf {
            image.allowOnlineLookup || (
                !it.startsWith("https://", ignoreCase = true) &&
                    !it.startsWith("http://", ignoreCase = true)
                )
        }
        val target = customArtworkUrl ?: youtubeMusicUrl ?: deezerUrl ?: fallbackUrl

        if (!target.isNullOrBlank()) {
            // Do not invoke the target fetcher directly. That bypasses Coil's
            // request pipeline, including its persistent disk cache, so an
            // artist image is fetched again after the process or memory cache
            // is cleared. Execute a normal nested request instead; it resolves
            // HTTP cache keys and stores successful downloads in ImageLoader's
            // disk cache while preserving the requested artist-image size.
            val request = ImageRequest.Builder(options.context)
                .data(target)
                .size(options.size)
                .scale(options.scale)
                .precision(options.precision)
                .memoryCachePolicy(options.memoryCachePolicy)
                .diskCachePolicy(options.diskCachePolicy)
                .networkCachePolicy(options.networkCachePolicy)
                .build()
            val result = loader.execute(request)
            if (result is SuccessResult) {
                return ImageFetchResult(
                    image = result.image,
                    isSampled = result.isSampled,
                    // No crossfade for a portrait that was already saved.
                    dataSource = if (result.dataSource == DataSource.NETWORK) {
                        DataSource.NETWORK
                    } else {
                        DataSource.MEMORY_CACHE
                    },
                )
            }
        }
        return null
    }

    class Factory : Fetcher.Factory<ArtistImage> {
        override fun create(
            data: ArtistImage,
            options: Options,
            imageLoader: ImageLoader,
        ): Fetcher {
            return ArtistImageFetcher(imageLoader, options, data)
        }
    }
}
