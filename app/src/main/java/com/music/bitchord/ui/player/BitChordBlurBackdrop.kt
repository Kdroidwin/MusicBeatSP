package com.music.bitchord.ui.player

import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.music.bitchord.data.model.CARD_ART_PX
import com.music.bitchord.data.model.artworkAt
import com.music.bitchord.data.settings.AppSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/*
 * The full-cover blur backdrop, ported from BitChord's FullArtworkBlurBackdrop
 * (GPL-3.0). The cover is decoded at 128px and blurred once on a worker thread,
 * so it works on every API level and costs one image draw per frame.
 */
@Composable
internal fun BitChordBlurBackdrop(imageUrl: String?, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val folderMode by AppSettings.folderArtworkFallbackMode.collectAsStateWithLifecycle()
    val key = imageUrl?.let { "$it|${folderMode.persistedValue}" }
    // Not keyed on the URL: the previous cover stays until the next one is ready.
    var image by remember { mutableStateOf(key?.let(blurCache::get)) }

    LaunchedEffect(key) {
        if (imageUrl == null || key == null) {
            image = null
            return@LaunchedEffect
        }
        blurCache.get(key)?.let {
            image = it
            return@LaunchedEffect
        }
        val request = ImageRequest.Builder(context)
            .data(imageUrl.artworkAt(CARD_ART_PX))
            .size(SOURCE_PX)
            .allowHardware(false)
            .build()
        repeat(ATTEMPTS) { attempt ->
            if (attempt > 0) delay(RETRY_DELAY_MS)
            val result = SingletonImageLoader.get(context).execute(request)
            val bitmap = (result as? SuccessResult)?.image?.toBitmap()
            if (bitmap != null) {
                val blurred = withContext(Dispatchers.Default) { bitmap.boxBlurred().asImageBitmap() }
                blurCache.put(key, blurred)
                image = blurred
                return@LaunchedEffect
            }
        }
        image = null
    }

    Box(
        modifier
            .fillMaxSize()
            .background(Color(0xFF121212))
            .drawWithContent {
                drawContent()
                drawRect(Scrim)
            },
    ) {
        Crossfade(
            targetState = image,
            animationSpec = tween(320, easing = FastOutSlowInEasing),
            label = "bitChordBlurBackdrop",
        ) { shown ->
            if (shown != null) {
                Image(
                    bitmap = shown,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

/** Three box passes approximate a broad Gaussian blur. */
private fun Bitmap.boxBlurred(): Bitmap {
    val w = width
    val h = height
    var source = IntArray(w * h)
    getPixels(source, 0, w, 0, 0, w, h)
    var target = IntArray(w * h)
    val radius = (minOf(w, h) / 12).coerceAtLeast(2)
    val window = radius * 2 + 1
    // Each pass is horizontal then vertical.
    repeat(PASSES * 2) { pass ->
        val horizontal = pass % 2 == 0
        val major = if (horizontal) w else h
        val minor = if (horizontal) h else w
        for (line in 0 until minor) {
            fun index(at: Int): Int {
                val p = at.coerceIn(0, major - 1)
                return if (horizontal) line * w + p else p * w + line
            }
            var r = 0
            var g = 0
            var b = 0
            for (offset in -radius..radius) {
                val c = source[index(offset)]
                r += c shr 16 and 0xFF
                g += c shr 8 and 0xFF
                b += c and 0xFF
            }
            for (i in 0 until major) {
                target[index(i)] = (0xFF shl 24) or
                    ((r / window) shl 16) or ((g / window) shl 8) or (b / window)
                val out = source[index(i - radius)]
                val into = source[index(i + radius + 1)]
                r += (into shr 16 and 0xFF) - (out shr 16 and 0xFF)
                g += (into shr 8 and 0xFF) - (out shr 8 and 0xFF)
                b += (into and 0xFF) - (out and 0xFF)
            }
        }
        source = target.also { target = source }
    }
    return Bitmap.createBitmap(source, w, h, Bitmap.Config.ARGB_8888)
}

private val Scrim = Brush.verticalGradient(
    0f to Color.Black.copy(alpha = 0.34f),
    0.55f to Color.Black.copy(alpha = 0.48f),
    1f to Color.Black.copy(alpha = 0.64f),
)

private val blurCache = LruCache<String, ImageBitmap>(8)

private const val SOURCE_PX = 128
private const val PASSES = 3
private const val ATTEMPTS = 4
private const val RETRY_DELAY_MS = 1_500L
