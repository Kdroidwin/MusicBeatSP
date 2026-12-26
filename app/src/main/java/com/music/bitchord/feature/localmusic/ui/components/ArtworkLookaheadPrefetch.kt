package com.music.bitchord.feature.localmusic.ui.components

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.ui.platform.LocalContext
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.artworkAt
import com.music.bitchord.feature.artistimage.model.ArtistImage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

private const val ARTWORK_PREFETCH_AHEAD = 16
private const val ARTWORK_PREFETCH_BATCH_SIZE = 2

/** Prefetches artwork for visible rows and the next few rows without blocking Compose. */
@Composable
internal fun PrefetchArtworkAhead(
    state: LazyListState,
    models: List<Any?>,
    headerCount: Int,
    sizePx: Int,
) {
    val context = LocalContext.current.applicationContext
    LaunchedEffect(state, models, headerCount, sizePx) {
        snapshotFlow { state.layoutInfo.visibleItemsInfo.map { it.index } }
            .mapToArtworkWindow(headerCount, models.size)
            .distinctUntilChanged()
            .collectLatest { indices ->
                if (indices.isEmpty()) return@collectLatest
                delay(180L)
                prefetchArtwork(context, indices.mapNotNull(models::getOrNull), sizePx)
            }
    }
}

/** Grid counterpart to [PrefetchArtworkAhead] with the same bounded lookahead. */
@Composable
internal fun PrefetchArtworkAhead(
    state: LazyGridState,
    models: List<Any?>,
    headerCount: Int,
    sizePx: Int,
) {
    val context = LocalContext.current.applicationContext
    LaunchedEffect(state, models, headerCount, sizePx) {
        snapshotFlow { state.layoutInfo.visibleItemsInfo.map { it.index } }
            .mapToArtworkWindow(headerCount, models.size)
            .distinctUntilChanged()
            .collectLatest { indices ->
                if (indices.isEmpty()) return@collectLatest
                delay(180L)
                prefetchArtwork(context, indices.mapNotNull(models::getOrNull), sizePx)
            }
    }
}

/** Prefetches all song covers in the collection rows that are currently visible. */
@Composable
internal fun PrefetchVisibleCollectionSongsAhead(
    state: LazyListState,
    models: List<List<Any?>>,
    headerCount: Int,
    sizePx: Int,
) {
    val context = LocalContext.current.applicationContext
    LaunchedEffect(state, models, headerCount, sizePx) {
        val prefetchedCollectionIndices = mutableSetOf<Int>()
        snapshotFlow { state.layoutInfo.visibleItemsInfo.map { it.index } }
            .map { visibleIndices ->
                visibleIndices.asSequence()
                    .map { it - headerCount }
                    .filter { it in models.indices }
                    .distinct()
                    .toList()
            }
            .distinctUntilChanged()
            .collect { collectionIndices ->
                val pendingIndices = collectionIndices.filterNot(prefetchedCollectionIndices::contains)
                if (pendingIndices.isEmpty()) return@collect
                delay(180L)
                val visibleSongArtwork = pendingIndices.flatMap { index ->
                    models.getOrNull(index).orEmpty()
                }
                prefetchArtwork(context, visibleSongArtwork, sizePx)
                prefetchedCollectionIndices.addAll(pendingIndices)
            }
    }
}

/** Grid counterpart to [PrefetchVisibleCollectionSongsAhead]. */
@Composable
internal fun PrefetchVisibleCollectionSongsAhead(
    state: LazyGridState,
    models: List<List<Any?>>,
    headerCount: Int,
    sizePx: Int,
) {
    val context = LocalContext.current.applicationContext
    LaunchedEffect(state, models, headerCount, sizePx) {
        val prefetchedCollectionIndices = mutableSetOf<Int>()
        snapshotFlow { state.layoutInfo.visibleItemsInfo.map { it.index } }
            .map { visibleIndices ->
                visibleIndices.asSequence()
                    .map { it - headerCount }
                    .filter { it in models.indices }
                    .distinct()
                    .toList()
            }
            .distinctUntilChanged()
            .collect { collectionIndices ->
                val pendingIndices = collectionIndices.filterNot(prefetchedCollectionIndices::contains)
                if (pendingIndices.isEmpty()) return@collect
                delay(180L)
                val visibleSongArtwork = pendingIndices.flatMap { index ->
                    models.getOrNull(index).orEmpty()
                }
                prefetchArtwork(context, visibleSongArtwork, sizePx)
                prefetchedCollectionIndices.addAll(pendingIndices)
            }
    }
}

private fun kotlinx.coroutines.flow.Flow<List<Int>>.mapToArtworkWindow(
    headerCount: Int,
    itemCount: Int,
): kotlinx.coroutines.flow.Flow<List<Int>> = map { visibleItemIndices ->
    val visibleDataIndices = visibleItemIndices
        .asSequence()
        .map { it - headerCount }
        .filter { it in 0 until itemCount }
        .toList()
    val first = visibleDataIndices.minOrNull() ?: return@map emptyList()
    val last = visibleDataIndices.maxOrNull() ?: return@map emptyList()
    (first..(last + ARTWORK_PREFETCH_AHEAD).coerceAtMost(itemCount - 1)).toList()
}

private suspend fun prefetchArtwork(context: Context, models: List<Any?>, sizePx: Int) {
    val appContext = context.applicationContext
    val loader = SingletonImageLoader.get(appContext)
    val offline = AppSettings.offlineMode.value
    val distinctModels = models
        .filterNotNull()
        .mapNotNull { model -> if (model is Song) model.artworkAt(sizePx) else model }
        .filterNot { offline && it.requiresNetwork() }
        .distinctBy { it.toString() }

    distinctModels.chunked(ARTWORK_PREFETCH_BATCH_SIZE).forEach { batch ->
        coroutineScope {
            batch.map { model ->
                async(Dispatchers.IO) {
                    try {
                        loader.execute(
                            ImageRequest.Builder(appContext)
                                .data(model)
                                .size(sizePx)
                                .apply {
                                    // SongArtworkImage uses the resized artwork
                                    // source as its explicit memory-cache key.
                                    if (model is String) memoryCacheKey(model)
                                }
                                .build(),
                        )
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        // The visible image request remains responsible for retries.
                    }
                }
            }.awaitAll()
        }
    }
}

private fun Any.requiresNetwork(): Boolean = when (this) {
    is String -> isHttpUrl()
    is ArtistImage -> {
        customArtworkUrl?.let { it.isHttpUrl() }
            ?: (allowOnlineLookup || fallbackUrl?.isHttpUrl() == true)
    }
    else -> false
}

private fun String.isHttpUrl(): Boolean = runCatching {
    Uri.parse(this).scheme?.lowercase() in setOf("http", "https")
}.getOrDefault(false)
