/*
 * Vinyl (black) skin concept inspired by Mochy Music by @realidkroo
 * (https://github.com/realidkroo/Mochy-Music, GPL-3.0).
 * Licensed under the GNU General Public License v3.0 (see LICENSE and NOTICE).
 */
package com.music.bitchord.ui.player

import com.music.bitchord.data.settings.PlayerSettings

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.ui.Alignment
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas as ComposeCanvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.data.settings.VinylAppearance
import com.music.bitchord.data.settings.VinylColorMode
import com.music.bitchord.data.settings.VinylFinish
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

// Keep the latest phases on the UI thread when the player leaves composition for Appearance.
private val lastRecordPhases = object : LinkedHashMap<String, Float>(8, 0.75f, true) {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Float>?): Boolean = size > 8
}

private const val RECORD_WIDTH_FRACTION = 0.703f
private const val RECORD_HEIGHT_FRACTION = 0.446f

internal class RecordGeometry(
    size: Size,
    mountTopInset: Int = 0,
    maxDiscBottom: Float? = null,
    landscape: Boolean = false,
    /** Keeps all of a portrait disc and its arm on screen, for previews. */
    wholeDisc: Boolean = false,
) {
    private val beside = (landscape && wholeDisc) || (!landscape && wholeDisc)
    val radius = if (landscape) {
        if (wholeDisc) minOf(size.height * 0.48f, size.width * 0.405f)
        else minOf(size.height * 0.56f, size.width * 0.62f)
    } else {
        val widthFraction = if (wholeDisc) 0.405f else RECORD_WIDTH_FRACTION
        val base = minOf(size.width * widthFraction, size.height * RECORD_HEIGHT_FRACTION)
        if (maxDiscBottom != null && maxDiscBottom > 0f) minOf(base, maxDiscBottom / 2f) else base
    }
    val unit = radius / RECORD_WIDTH_FRACTION
    val reach = (radius * if (landscape || wholeDisc) 1.24f else 1.39f).coerceAtLeast(1f)
    val outer = radius * 0.952f
    val inner = radius * 0.565f
    val center: Offset
    val pivot: Offset

    init {
        if (beside) {
            center = Offset(radius + size.width * 0.025f, if (landscape) size.height * 0.50f else radius)
            pivot = Offset(
                (center.x + radius * 1.11f).coerceAtMost(size.width - unit * 0.09f),
                (center.y - radius * 0.62f).coerceAtLeast(unit * 0.13f),
            )
        } else if (landscape) {
            // Portrait-style cropped close-up disc in landscape with the natural
            // 1.24x tonearm reach anchored in the top-right corner of the vinyl pane.
            pivot = Offset(
                size.width * 0.89f,
                maxOf(size.height * 0.14f, mountTopInset + unit * 0.088f).coerceAtMost(size.height * 0.35f),
            )
            val centerY = size.height * 0.50f
            val vertical = centerY - pivot.y
            val maxDistance = (reach + inner - radius * 0.02f).coerceAtLeast(0f)
            val maxHorizontal = sqrt((maxDistance * maxDistance - vertical * vertical).coerceAtLeast(0f))
            center = Offset(maxOf(size.width * 0.16f, pivot.x - maxHorizontal), centerY)
        } else {
            pivot = Offset(
                size.width * 0.895f,
                maxOf(size.width * 0.125f, mountTopInset + unit * 0.088f).coerceAtMost(radius * 1.6f),
            )
            val vertical = radius - pivot.y
            val maxDistance = (reach + inner - radius * 0.02f).coerceAtLeast(0f)
            val maxHorizontal = sqrt((maxDistance * maxDistance - vertical * vertical).coerceAtLeast(0f))
            center = Offset(maxOf(size.width * 0.163f, pivot.x - maxHorizontal), radius)
        }
    }

    private val distance = (center - pivot).getDistance()
    private val towardCenter = atan2(center.y - pivot.y, center.x - pivot.x)

    fun angle(progress: Float): Float {
        val groove = outer + (inner - outer) * progress.coerceIn(-0.10f, 1f)
        val cosine = (reach * reach + distance * distance - groove * groove) /
            (2f * reach * distance).coerceAtLeast(1f)
        return towardCenter - acos(cosine.coerceIn(-1f, 1f))
    }

    fun tip(progress: Float): Offset = polar(pivot, reach, angle(progress))

    fun fraction(angle: Float): Float {
        val point = polar(pivot, reach, angle.coerceIn(angle(0f), angle(1f)))
        return ((outer - (point - center).getDistance()) / (outer - inner).coerceAtLeast(1f)).coerceIn(0f, 1f)
    }
}

private fun polar(center: Offset, radius: Float, radians: Float): Offset =
    center + Offset(cos(radians) * radius, sin(radians) * radius)

private fun degrees(radians: Float) = radians * (180f / PI.toFloat())

@Composable
internal fun VinylArtwork(
    artwork: Any?,
    isPlaying: Boolean,
    shown: () -> Float,
    modifier: Modifier,
    onScrub: ((Float) -> Unit)? = null,
    onFinish: () -> Unit = {},
    onCancel: () -> Unit = {},
    trackKey: String = "",
    palette: Color = LocalPlayerAccent.current,
    appearance: VinylAppearance? = null,
    moving: () -> Float = { 0f },
    showArm: Boolean = true,
    landscape: Boolean = false,
    wholeDisc: Boolean = landscape,
) {
    val saved by PlayerSettings.vinylAppearance.collectAsStateWithLifecycle()
    val style = appearance ?: saved
    val reduced by PlayerSettings.reduceAnimation.collectAsStateWithLifecycle()
    val blurReduced by PlayerSettings.reduceDynamicBlur.collectAsStateWithLifecycle()
    var seeking by remember { mutableStateOf(false) }
    Box(modifier) {
        VinylDisc(
            artwork, trackKey, style, palette, isPlaying && !reduced, shown, { seeking }, Modifier.fillMaxSize(),
            landscape = landscape,
            wholeDisc = wholeDisc,
        )
        if (showArm) {
            VinylTonearm(
                shown, onScrub, onFinish, onCancel, { seeking = it }, reduced, blurReduced, moving,
                Modifier.fillMaxSize(),
                landscape = landscape,
                wholeDisc = wholeDisc,
            )
        }
    }
}

private const val VINYL_SPIN_DEG_PER_SEC = 28f
private const val WAX_BITMAP_SIZE = 640

private data class WaxBitmapKey(
    val finish: VinylFinish,
    val albumKey: String,
    val baseValue: ULong,
    val tintValue: ULong,
    val darkTintValue: ULong,
    val accentValue: ULong,
    val hasArtwork: Boolean,
)

private val waxBitmapCache = object : LinkedHashMap<WaxBitmapKey, ImageBitmap>(10, 0.75f, true) {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<WaxBitmapKey, ImageBitmap>?): Boolean = size > 10
}

private fun getCachedWaxBitmap(key: WaxBitmapKey): ImageBitmap? = synchronized(waxBitmapCache) {
    waxBitmapCache[key]
}

private fun bakeVinylWaxBitmap(
    key: WaxBitmapKey,
    base: Color,
    tint: Color,
    darkTint: Color,
    accent: Color,
): ImageBitmap {
    getCachedWaxBitmap(key)?.let { return it }
    val size = WAX_BITMAP_SIZE
    val bitmap = ImageBitmap(size, size)
    val canvas = ComposeCanvas(bitmap)
    val r = size / 2f
    val center = Offset(r, r)
    val cache = buildVinylWaxCache(key.finish, key.albumKey, r, center, base, tint, darkTint, accent)
    val discClip = Path().apply { addOval(Rect(Offset.Zero, Size(size.toFloat(), size.toFloat()))) }
    CanvasDrawScope().draw(
        density = Density(1f),
        layoutDirection = LayoutDirection.Ltr,
        canvas = canvas,
        size = Size(size.toFloat(), size.toFloat()),
    ) {
        clipPath(discClip) {
            drawVinylWax(key.finish, r, center, base, tint, darkTint, accent, key.hasArtwork, cache)
        }
    }
    synchronized(waxBitmapCache) {
        waxBitmapCache[key] = bitmap
    }
    return bitmap
}

internal fun prebakeVinylWax(
    style: VinylAppearance,
    albumKey: String,
    palette: Color,
    hasArtwork: Boolean,
) {
    if (style.finish.isRadiallySymmetric()) return
    if (style.finish == VinylFinish.PICTURE_DISC && hasArtwork) return
    val colors = resolveVinylColors(style, palette)
    val key = WaxBitmapKey(
        finish = style.finish,
        albumKey = albumKey,
        baseValue = colors.base.value,
        tintValue = colors.tint.value,
        darkTintValue = colors.darkTint.value,
        accentValue = colors.accent.value,
        hasArtwork = style.finish == VinylFinish.PICTURE_DISC && hasArtwork,
    )
    if (getCachedWaxBitmap(key) != null) return
    bakeVinylWaxBitmap(key, colors.base, colors.tint, colors.darkTint, colors.accent)
}

private fun VinylFinish.isRadiallySymmetric(): Boolean = when (this) {
    VinylFinish.PLAIN,
    VinylFinish.TRANSLUCENT,
    VinylFinish.COLOR_IN_COLOR,
    VinylFinish.METALLIC,
    VinylFinish.GOLD_RECORD -> true
    else -> false
}

@Composable
internal fun VinylDisc(
    artwork: Any?,
    trackKey: String,
    style: VinylAppearance,
    palette: Color,
    spin: Boolean,
    shown: () -> Float,
    seeking: () -> Boolean,
    modifier: Modifier,
    albumKey: String = trackKey,
    labelPlacement: ((LayoutCoordinates, () -> Float) -> Unit)? = null,
    coastOnPause: Boolean = false,
    coverAlpha: () -> Float = { 1f },
    mountTopInset: Int = 0,
    maxDiscBottom: Float? = null,
    landscape: Boolean = false,
    dropElevation: () -> Float = { 0f },
    wholeDisc: Boolean = false,
    /** Set in the Tape Deck layout: draw this song's tape instead of a record. */
    tapeDeck: com.music.bitchord.data.model.Song? = null,
    /** In the Tape Deck and Speaker layouts: whether this is the playing song's reel set (it plays the reload). */
    tapeDeckCurrent: Boolean = false,
    /** Set in the Speaker layout: draw a speaker driver instead of a record. */
    speaker: Boolean = false,
    /** In the Speaker layout: the colour the background is showing, for the playing song's speaker. */
    speakerTone: (() -> Color)? = null,
) {
    if (speaker) {
        SpeakerDriver(
            artwork, trackKey, palette, spin, modifier, labelPlacement, coverAlpha, mountTopInset, maxDiscBottom,
            landscape, dropElevation, wholeDisc, tapeDeckCurrent, tone = speakerTone,
        )
        return
    }
    if (tapeDeck != null) {
        TapeDeck(
            tapeDeck, artwork, trackKey, palette, spin, shown, seeking, modifier, labelPlacement,
            coastOnPause, coverAlpha, mountTopInset, maxDiscBottom, landscape, dropElevation, wholeDisc,
            tapeDeckCurrent,
        )
        return
    }
    var rotation by remember(trackKey) { mutableFloatStateOf(lastRecordPhases[trackKey] ?: 0f) }
    val foreground = com.music.bitchord.ui.rememberIsForeground()
    val coverAngle: () -> Float = remember(trackKey) { { rotation } }
    val spinRate = remember(trackKey) { Animatable(if (spin) VINYL_SPIN_DEG_PER_SEC else 0f) }
    DisposableEffect(trackKey) {
        onDispose { lastRecordPhases[trackKey] = rotation }
    }
    LaunchedEffect(spin, coastOnPause, foreground, trackKey) {
        when {
            spin && foreground -> spinRate.animateTo(VINYL_SPIN_DEG_PER_SEC, tween(260, easing = FastOutSlowInEasing))
            spin -> spinRate.snapTo(VINYL_SPIN_DEG_PER_SEC)
            foreground && coastOnPause -> spinRate.animateTo(0f, tween(230))
            else -> spinRate.snapTo(0f)
        }
    }
    LaunchedEffect(spin, coastOnPause, foreground, trackKey) {
        if (!foreground || (!spin && !coastOnPause)) return@LaunchedEffect
        var previousFrame = withInfiniteAnimationFrameNanos { it }
        while (spin || spinRate.value > 0f) {
            val frame = withInfiniteAnimationFrameNanos { it }
            val seconds = ((frame - previousFrame) / 1_000_000_000f).coerceIn(0f, 0.05f)
            previousFrame = frame
            rotation = (rotation + spinRate.value * seconds) % 360f
        }
    }
    val picture = style.finish == VinylFinish.PICTURE_DISC
    val staticPlatter = style.finish.isRadiallySymmetric()
    val colors = resolveVinylColors(style, palette)
    val base = colors.base
    val tint = colors.tint
    val darkTint = colors.darkTint
    val accentColor = colors.accent
    val density = androidx.compose.ui.platform.LocalDensity.current
    // Lock the pattern seed per track so async metadata backfills never regenerate the wax pattern.
    val stableSeed = remember(trackKey) { albumKey }

    // Flatten textured/patterned wax into a single 640x640 ImageBitmap off the UI thread so
    // rotating a textured vinyl draws 1 single GPU quad (zero vector DisplayList replay!).
    val waxKey = remember(style.finish, stableSeed, base, tint, darkTint, accentColor, picture && artwork != null) {
        if (staticPlatter || (picture && artwork != null)) null else WaxBitmapKey(
            finish = style.finish,
            albumKey = stableSeed,
            baseValue = base.value,
            tintValue = tint.value,
            darkTintValue = darkTint.value,
            accentValue = accentColor.value,
            hasArtwork = picture && artwork != null,
        )
    }
    val cachedNow = waxKey?.let { getCachedWaxBitmap(it) }
    var bakedWax by remember(trackKey) { mutableStateOf(cachedNow) }
    if (cachedNow != null && bakedWax !== cachedNow) {
        bakedWax = cachedNow
    }
    LaunchedEffect(waxKey) {
        val key = waxKey ?: return@LaunchedEffect
        val existing = getCachedWaxBitmap(key)
        if (existing != null) {
            bakedWax = existing
            return@LaunchedEffect
        }
        bakedWax = withContext(Dispatchers.Default) {
            bakeVinylWaxBitmap(key, base, tint, darkTint, accentColor)
        }
    }

    BoxWithConstraints(modifier) {
        val geometry = with(density) {
            RecordGeometry(Size(maxWidth.toPx(), maxHeight.toPx()), mountTopInset, maxDiscBottom, landscape, wholeDisc)
        }
        val radius = with(density) { geometry.radius.toDp() }
        val left = with(density) { (geometry.center.x - geometry.radius).toDp() }
        val top = with(density) { (geometry.center.y - geometry.radius).toDp() }
        val at = Modifier.offset(x = left, y = top)
            .wrapContentSize(Alignment.TopStart, unbounded = true).requiredSize(radius * 2)
        val label = radius * 0.516f
        // Soft drop shadow behind the disc: dynamically softens, widens, and offsets while the
        // vinyl is dropping down onto the platter, then tightens right underneath as it lands.
        Box(Modifier.fillMaxSize().drawWithCache {
            val g = RecordGeometry(size, mountTopInset, maxDiscBottom, landscape, wholeDisc)
            val baseShadowAt = g.center + Offset(g.radius * 0.024f, g.radius * 0.057f)
            val baseOuter = (g.radius * 1.16f).coerceAtLeast(1f)
            val restShadow = Brush.radialGradient(
                0.84f to Color.Black.copy(alpha = 0.70f),
                0.93f to Color.Black.copy(alpha = 0.19f), 1f to Color.Transparent,
                center = baseShadowAt, radius = baseOuter,
            )
            onDrawBehind {
                if (g.radius <= 0f) return@onDrawBehind
                val elev = dropElevation().coerceIn(0f, 1f)
                if (elev <= 0.001f) {
                    drawCircle(restShadow, baseOuter, baseShadowAt)
                } else {
                    val shiftX = g.radius * 0.042f * elev
                    val shiftY = g.radius * 0.075f * elev
                    val scaleFactor = 1f + 0.09f * elev
                    val shadowAlpha = (1f - 0.32f * elev).coerceIn(0.45f, 1f)
                    translate(shiftX, shiftY) {
                        scale(scaleFactor, scaleFactor, pivot = baseShadowAt) {
                            drawCircle(restShadow, baseOuter, baseShadowAt, alpha = shadowAlpha)
                        }
                    }
                }
            }
        })
        // Single unbounded disc-sized container (2*radius x 2*radius) holds the drop-in transform
        // directly (always 100% solid alpha so the drop shadow behind it never bleeds through).
        Box(
            at.graphicsLayer {
                val elev = dropElevation().coerceIn(0f, 1f)
                if (elev > 0.0005f) {
                    translationY = -elev * 36.dp.toPx()
                    val s = 1f + elev * 0.05f
                    scaleX = s
                    scaleY = s
                }
            },
        ) {
            val pictureCover = picture && artwork != null
            if (pictureCover) {
                Box(
                    Modifier.fillMaxSize().then(
                        if (labelPlacement == null) Modifier else Modifier.onGloballyPositioned {
                            labelPlacement(it, coverAngle)
                        },
                    ),
                ) {
                    Box(Modifier.fillMaxSize().graphicsLayer {
                        rotationZ = rotation
                        alpha = coverAlpha()
                    }) {
                        LayoutArtwork(artwork, Modifier.fillMaxSize().clip(CircleShape))
                    }
                }
            }
            if (staticPlatter) {
                // Radially symmetric finishes: wax + grooves flattened into ONE static Offscreen layer.
                Box(Modifier.fillMaxSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
                    Box(Modifier.fillMaxSize().drawWithCache {
                        val r = size.minDimension / 2f
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val cache = buildVinylWaxCache(style.finish, stableSeed, r, center, base, tint, darkTint, accentColor)
                        val grooveCache = buildGrooveOverlayCache(center, r.coerceAtLeast(1f), 1.2.dp.toPx(), 2.2.dp.toPx())
                        val gapStrokePx = 1.dp.toPx()
                        val sheenStrokePx = 1.3.dp.toPx()
                        val finish = style.finish
                        val hasArt = artwork != null
                        val discClip = Path().apply {
                            if (r > 0f) addOval(Rect(center - Offset(r, r), Size(r * 2f, r * 2f)))
                        }
                        onDrawBehind {
                            if (r <= 0f) return@onDrawBehind
                            clipPath(discClip) {
                                drawVinylWax(finish, r, center, base, tint, darkTint, accentColor, hasArt, cache)
                            }
                            drawGrooveOverlay(center, r, false, grooveCache, gapStrokePx, sheenStrokePx)
                        }
                    })
                }
            } else {
                // Patterned/textured finishes: rotate ONE flat 640x640 ImageBitmap quad!
                if (!pictureCover) {
                    Box(Modifier.fillMaxSize().graphicsLayer { rotationZ = rotation }) {
                        Canvas(Modifier.fillMaxSize()) {
                            val bmp = bakedWax
                            if (bmp != null) {
                                drawImage(
                                    image = bmp,
                                    dstSize = IntSize(size.width.roundToInt().coerceAtLeast(1), size.height.roundToInt().coerceAtLeast(1)),
                                )
                            } else {
                                val r = size.minDimension / 2f
                                if (r > 0f) drawCircle(base, r, Offset(size.width / 2f, size.height / 2f))
                            }
                        }
                    }
                }
                // Static grooves in ONE disc-sized Offscreen layer above the rotating flat wax image.
                Box(Modifier.fillMaxSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
                    Box(Modifier.fillMaxSize().drawWithCache {
                        val r = size.minDimension / 2f
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val grooveCache = buildGrooveOverlayCache(center, r.coerceAtLeast(1f), 1.2.dp.toPx(), 2.2.dp.toPx())
                        val gapStrokePx = 1.dp.toPx()
                        val sheenStrokePx = 1.3.dp.toPx()
                        val isPicture = pictureCover
                        onDrawBehind {
                            if (r <= 0f) return@onDrawBehind
                            drawGrooveOverlay(center, r, isPicture, grooveCache, gapStrokePx, sheenStrokePx)
                        }
                    })
                }
            }
            if (!pictureCover) {
                Box(
                    Modifier
                        .align(Alignment.Center)
                        .size(label * 2)
                        .then(
                            if (labelPlacement == null) Modifier else Modifier.onGloballyPositioned {
                                labelPlacement(it, coverAngle)
                            },
                        ),
                ) {
                    Box(Modifier.fillMaxSize().graphicsLayer {
                        rotationZ = rotation
                        alpha = coverAlpha()
                    }) {
                        LayoutArtwork(artwork, Modifier.fillMaxSize().clip(CircleShape))
                    }
                    Canvas(Modifier.fillMaxSize()) {
                        val lr = size.minDimension / 2f
                        val lc = Offset(size.width / 2f, size.height / 2f)
                        drawCircle(Color.Black.copy(alpha = 0.28f), lr - 0.8f, lc, style = Stroke(1.6f))
                        drawCircle(Color.White.copy(alpha = 0.14f), lr * 0.94f, lc, style = Stroke(1f))
                    }
                }
            }
        }
        // Lightweight dynamic needle-tip highlight arc (decoupled from the static groove layer so
        // 500ms progress ticks never invalidate or redraw the vinyl grooves).
        Box(Modifier.fillMaxSize().drawWithCache {
            val g = RecordGeometry(size, mountTopInset, maxDiscBottom, landscape, wholeDisc)
            val c = g.center
            val idleLight = Brush.sweepGradient(
                0f to Color.Transparent, 0.034f to Color.White.copy(alpha = 0.16f),
                0.073f to Color.Transparent, 1f to Color.Transparent, center = c,
            )
            val seekingLight = Brush.sweepGradient(
                0f to Color.Transparent, 0.034f to Color.White.copy(alpha = 0.43f),
                0.073f to Color.Transparent, 1f to Color.Transparent, center = c,
            )
            val idleStroke = Stroke(1.dp.toPx())
            val seekingStroke = Stroke(2.dp.toPx())
            onDrawBehind {
                if (g.radius <= 0f) return@onDrawBehind
                if (dropElevation() > 0.05f) return@onDrawBehind
                val p = shown().coerceIn(0f, 1f)
                val tip = g.tip(p)
                val activeRadius = (tip - c).getDistance()
                val tipAngle = degrees(atan2(tip.y - c.y, tip.x - c.x))
                val isSeeking = seeking()
                val light = if (isSeeking) seekingLight else idleLight
                rotate(tipAngle - 12f, c) {
                    drawArc(light, 0f, 26f, false, c - Offset(activeRadius, activeRadius),
                        Size(activeRadius * 2, activeRadius * 2), style = if (isSeeking) seekingStroke else idleStroke)
                }
            }
        })
    }
}

private data class VinylColors(val base: Color, val tint: Color, val darkTint: Color, val accent: Color)

private fun resolveVinylColors(style: VinylAppearance, palette: Color): VinylColors {
    if (style.finish == VinylFinish.GOLD_RECORD) {
        val goldBase = Color(0xFFC8A042)
        val goldTint = Color(0xFFF7E29C)
        val goldDark = Color(0xFF6B4E12)
        val goldAccent = Color(0xFFE6C367)
        return VinylColors(goldBase, goldTint, goldDark, goldAccent)
    }
    val picture = style.finish == VinylFinish.PICTURE_DISC
    val colorMode = if (picture) VinylColorMode.BLACK else style.colorMode
    val raw = when (colorMode) {
        VinylColorMode.BLACK -> Color(0xFF17181A)
        VinylColorMode.ALBUM -> palette
        VinylColorMode.CUSTOM -> Color(style.customColor)
    }
    val neutral = colorMode == VinylColorMode.BLACK || raw == Color.Unspecified || raw == Color.White
    val base = if (neutral) Color(0xFF17181A) else {
        lerp(raw.copy(alpha = 1f), Color(0xFF141416), if (raw.luminance() > 0.55f) 0.34f else 0.16f)
    }
    val customTint = style.secondaryColor.takeIf { colorMode == VinylColorMode.CUSTOM }
    val tint = customTint?.let { Color(it) } ?: lerp(base, Color.White, if (neutral) 0.44f else 0.60f)
    val darkTint = lerp(base, Color.Black, 0.72f)
    val accent = customTint?.let { Color(it) } ?: lerp(tint, Color(0xFFE7D3A3), if (neutral) 0.25f else 0.15f)
    return VinylColors(base, tint, darkTint, accent)
}

private class VinylWaxCache(
    val swirlPaths: List<Path>,
    val spots: List<Pair<Offset, Float>>,
    val haze: List<Brush>,
)

private fun buildVinylWaxCache(
    finish: VinylFinish,
    seedKey: String,
    r: Float,
    center: Offset,
    base: Color,
    tint: Color,
    darkTint: Color,
    accent: Color,
): VinylWaxCache {
    val random = Random(seedKey.hashCode() xor finish.ordinal * 73)
    val swirlPaths = if (finish == VinylFinish.MARBLED || finish == VinylFinish.SWIRL) {
        List(if (finish == VinylFinish.SWIRL) 14 else 22) { i ->
            val marble = finish == VinylFinish.MARBLED
            val phase = random.nextFloat() * 6.283f
            val offset = (i - 10) * r * (0.082f + random.nextFloat() * 0.036f)
            val amplitude = r * (0.06f + random.nextFloat() * 0.16f)
            val start = phase * 0.36f + offset / r.coerceAtLeast(1f)
            val points = List(65) { step ->
                val t = step / 64f
                if (marble) {
                    val x = (t * 2.55f - 1.275f) * r
                    val y = offset + sin(t * 7.5f + phase) * amplitude +
                        sin(t * 18f + phase * 1.6f) * amplitude * 0.28f
                    val angle = 0.52f + (i % 3) * 0.08f
                    center + Offset(x * cos(angle) - y * sin(angle), x * sin(angle) + y * cos(angle))
                } else {
                    val distance = r * (0.24f + t * 0.90f) +
                        sin(t * 8.5f + phase) * amplitude * 0.24f
                    polar(center, distance, start + t * (3.5f + sin(phase) * 1.0f))
                }
            }
            Path().apply {
                moveTo(points.first().x, points.first().y)
                for (step in 1 until points.lastIndex) {
                    val point = points[step]
                    val middle = (point + points[step + 1]) * 0.5f
                    quadraticTo(point.x, point.y, middle.x, middle.y)
                }
                lineTo(points.last().x, points.last().y)
            }
        }
    } else emptyList()
    val spotCount = when (finish) {
        VinylFinish.GLITTER, VinylFinish.GALAXY -> 150
        VinylFinish.SPLATTER -> 110
        VinylFinish.SHIMMER -> 85
        else -> 0
    }
    val spots = List(spotCount) {
        val radial = r * (0.48f + 0.54f * random.nextFloat())
        polar(center, radial, random.nextFloat() * 6.283f) to (0.14f + random.nextFloat())
    }
    val hazeCount = if (finish == VinylFinish.SMOKED || finish == VinylFinish.GALAXY) 11 else 0
    val haze = List(hazeCount) { i ->
        val pt = polar(center, r * (0.58f + random.nextFloat() * 0.34f), random.nextFloat() * 6.283f)
        val ink = when {
            finish == VinylFinish.SMOKED -> if (i % 3 == 0) lerp(darkTint, Color.Black, 0.35f) else darkTint
            i % 3 == 0 -> tint
            i % 3 == 1 -> lerp(tint, Color(0xFF8D57BD), 0.58f)
            else -> lerp(accent, Color(0xFF4792B8), 0.48f)
        }
        Brush.radialGradient(
            listOf(ink.copy(alpha = if (finish == VinylFinish.SMOKED) 0.72f else 0.78f), ink.copy(alpha = 0f)),
            pt,
            (r * (0.36f + (i % 3) * 0.08f)).coerceAtLeast(1f),
        )
    }
    return VinylWaxCache(swirlPaths, spots, haze)
}

private fun DrawScope.drawVinylWax(
    finish: VinylFinish,
    r: Float,
    center: Offset,
    base: Color,
    tint: Color,
    darkTint: Color,
    accent: Color,
    hasArtwork: Boolean,
    cache: VinylWaxCache,
) {
    val baseFill = when (finish) {
        VinylFinish.TRANSLUCENT -> base.copy(alpha = 0.42f)
        VinylFinish.SMOKED -> base.copy(alpha = 0.62f)
        VinylFinish.GLITTER -> base.copy(alpha = 0.78f)
        VinylFinish.PICTURE_DISC -> if (hasArtwork) Color.Transparent else base
        else -> base
    }
    drawCircle(baseFill, r, center)
    when (finish) {
        VinylFinish.TRANSLUCENT, VinylFinish.SMOKED -> {
            drawCircle(
                Brush.radialGradient(
                    0.44f to base.copy(alpha = 0.82f),
                    0.56f to tint.copy(alpha = 0.44f),
                    0.82f to Color.Transparent,
                    0.96f to tint.copy(alpha = 0.46f),
                    1f to base.copy(alpha = 0.78f),
                    center = center,
                    radius = r,
                ),
                r,
                center,
            )
            if (finish == VinylFinish.SMOKED) {
                for (cloud in cache.haze) drawRect(cloud)
            }
        }
        VinylFinish.MARBLED, VinylFinish.SWIRL -> {
            for ((i, path) in cache.swirlPaths.withIndex()) {
                val ink = when (i % 3) {
                    0 -> darkTint
                    1 -> tint
                    else -> lerp(tint, accent, 0.5f)
                }
                val width = if (finish == VinylFinish.MARBLED) 0.008f else 0.034f
                val band = r * width * (1 + i % 4)
                drawPath(path, ink.copy(alpha = 0.14f), style = Stroke(band * 2.5f, cap = StrokeCap.Round))
                drawPath(path, ink.copy(alpha = 0.34f + (i % 3) * 0.11f), style = Stroke(band, cap = StrokeCap.Round))
            }
        }
        VinylFinish.GALAXY -> {
            drawCircle(darkTint, r, center)
            for (cloud in cache.haze) drawRect(cloud)
            for ((point, amount) in cache.spots) {
                val starColor = if (amount > 0.85f) lerp(tint, Color.White, 0.75f) else Color.White
                drawCircle(starColor.copy(alpha = (0.58f * amount).coerceAtMost(0.9f)), r * 0.0036f * amount, point)
            }
        }
        VinylFinish.SPLATTER, VinylFinish.GLITTER -> {
            val glitter = finish == VinylFinish.GLITTER
            for ((point, amount) in cache.spots) {
                if (glitter) {
                    val sparkle = lerp(tint, Color.White, 0.72f).copy(alpha = (amount * 0.85f).coerceAtMost(0.95f))
                    val fleck = r * 0.0065f * amount
                    drawCircle(sparkle, fleck, point)
                    if (amount > 0.82f) {
                        drawCircle(Color.White.copy(alpha = 0.75f), fleck * 0.45f, point)
                    }
                } else {
                    val ink = when {
                        amount > 0.75f -> tint
                        amount > 0.45f -> accent
                        else -> darkTint
                    }
                    val angle = atan2(point.y - center.y, point.x - center.x)
                    val end = polar(point, r * 0.105f * amount * amount, angle + (amount - 0.6f) * 0.55f)
                    drawLine(ink.copy(alpha = 0.18f), point, end, r * 0.034f * amount, StrokeCap.Round)
                    drawLine(ink.copy(alpha = 0.82f), point, end, r * 0.014f * amount, StrokeCap.Round)
                    drawCircle(ink.copy(alpha = 0.72f), r * 0.015f * amount, point)
                }
            }
        }
        VinylFinish.SPLIT -> {
            drawArc(lerp(base, tint, 0.90f), 21f, 180f, true, topLeft = center - Offset(r, r), size = Size(r * 2f, r * 2f))
            val seamRad = 21f * (PI / 180f).toFloat()
            val seamA = polar(center, r, seamRad)
            val seamB = polar(center, r, seamRad + PI.toFloat())
            drawLine(lerp(base, tint, 0.5f).copy(alpha = 0.45f), seamA, seamB, r * 0.025f)
        }
        VinylFinish.COLOR_IN_COLOR -> {
            drawCircle(
                Brush.radialGradient(
                    0.56f to tint.copy(alpha = 0.92f),
                    0.67f to tint.copy(alpha = 0.78f),
                    0.74f to lerp(tint, base, 0.5f).copy(alpha = 0.35f),
                    0.80f to Color.Transparent,
                    center = center,
                    radius = r,
                ),
                r,
                center,
            )
        }
        VinylFinish.SHIMMER, VinylFinish.METALLIC -> {
            val strong = finish == VinylFinish.METALLIC
            drawCircle(
                if (strong) Brush.sweepGradient(
                    0f to darkTint, 0.12f to tint, 0.22f to lerp(tint, Color.White, 0.35f), 0.30f to base,
                    0.42f to darkTint, 0.60f to tint, 0.72f to lerp(tint, Color.White, 0.3f), 0.82f to base,
                    1f to darkTint, center = center,
                ) else Brush.linearGradient(
                    listOf(
                        darkTint,
                        tint.copy(alpha = 0.22f),
                        lerp(tint, Color.White, 0.28f).copy(alpha = 0.76f),
                        base.copy(alpha = 0.52f),
                        accent.copy(alpha = 0.46f),
                    ),
                    start = center + Offset(-r, r),
                    end = center + Offset(r, -r),
                ),
                r,
                center,
            )
            if (!strong) for ((point, amount) in cache.spots) {
                drawCircle(Color.White.copy(alpha = 0.24f * amount), r * 0.005f * amount, point)
            }
        }
        VinylFinish.PINWHEEL -> {
            val wedges = 12
            val sweep = 360f / wedges
            val topLeft = center - Offset(r, r)
            val box = Size(r * 2f, r * 2f)
            for (i in 0 until wedges) {
                val wedgeColor = if (i % 2 == 0) base else lerp(base, tint, 0.88f)
                drawArc(wedgeColor, i * sweep, sweep + 0.6f, true, topLeft = topLeft, size = box)
            }
        }
        VinylFinish.TRI_COLOR -> {
            val topLeft = center - Offset(r, r)
            val box = Size(r * 2f, r * 2f)
            val c1 = base
            val c2 = lerp(base, tint, 0.86f)
            val c3 = lerp(darkTint, accent, 0.58f)
            drawArc(c1, -30f, 120.8f, true, topLeft = topLeft, size = box)
            drawArc(c2, 90f, 120.8f, true, topLeft = topLeft, size = box)
            drawArc(c3, 210f, 120.8f, true, topLeft = topLeft, size = box)
        }
        VinylFinish.GOLD_RECORD -> {
            drawCircle(
                Brush.sweepGradient(
                    0.00f to darkTint,
                    0.11f to base,
                    0.22f to tint,
                    0.31f to Color(0xFFFFF4C8),
                    0.41f to base,
                    0.52f to darkTint,
                    0.64f to base,
                    0.75f to tint,
                    0.83f to Color(0xFFFFF0B8),
                    0.92f to base,
                    1.00f to darkTint,
                    center = center,
                ),
                r,
                center,
            )
        }
        VinylFinish.PICTURE_DISC -> {
            drawCircle(Color.White.copy(alpha = 0.12f), r * 0.985f, center, style = Stroke(r * 0.03f))
        }
        VinylFinish.PLAIN -> Unit
    }
}

private class GrooveOverlayCache(
    val sheen: Brush,
    val bands: Brush,
    val fine: Brush,
    val rimSheen: Brush,
)

private fun buildGrooveOverlayCache(center: Offset, radius: Float, finePeriodPx: Float, bandWidthPx: Float): GrooveOverlayCache {
    val sheen = Brush.sweepGradient(
        0.00f to Color.Transparent,
        0.10f to Color.Black.copy(alpha = 0.24f),
        0.22f to Color.Transparent,
        0.34f to Color.White.copy(alpha = 0.20f),
        0.44f to Color.Transparent,
        0.64f to Color.Black.copy(alpha = 0.18f),
        0.82f to Color.White.copy(alpha = 0.16f),
        0.92f to Color.Transparent,
        1.00f to Color.Transparent,
        center = center,
    )
    val rimSheen = Brush.sweepGradient(
        0.00f to Color.White.copy(alpha = 0.04f),
        0.32f to Color.White.copy(alpha = 0.28f),
        0.50f to Color.White.copy(alpha = 0.04f),
        0.82f to Color.White.copy(alpha = 0.22f),
        1.00f to Color.White.copy(alpha = 0.04f),
        center = center,
    )
    val from = 0.56f
    val to = 0.968f
    val count = ((to - from) * radius / bandWidthPx.coerceAtLeast(1f)).toInt().coerceIn(10, 96)
    val stops = ArrayList<Pair<Float, Color>>(count + 3)
    stops += 0f to Color.Transparent
    for (i in 0..count) {
        val slow = 0.5f + 0.5f * sin(i * 0.29f + 1.5f * sin(i * 0.07f))
        val dark = (0.04f + 0.16f * slow).coerceAtMost(0.28f)
        stops += (from + (to - from) * i / count) to Color.Black.copy(alpha = dark)
    }
    stops += 1f to Color.Transparent
    val bands = Brush.radialGradient(*stops.toTypedArray(), center = center, radius = radius)
    val fine = Brush.radialGradient(
        0f to Color.Transparent,
        0.52f to Color.Black.copy(alpha = 0.16f),
        1f to Color.Transparent,
        center = center,
        radius = finePeriodPx.coerceAtLeast(1.8f),
        tileMode = TileMode.Repeated,
    )
    return GrooveOverlayCache(sheen, bands, fine, rimSheen)
}

private fun DrawScope.drawGrooveOverlay(
    c: Offset,
    r: Float,
    pictureCover: Boolean,
    cache: GrooveOverlayCache,
    gapStrokePx: Float = 1.dp.toPx(),
    sheenStrokePx: Float = 1.3.dp.toPx(),
) {
    val grooveAlpha = if (pictureCover) 0.58f else 1f
    val band = Stroke(r * 0.415f)
    drawCircle(cache.sheen, r * 0.755f, c, alpha = grooveAlpha, style = band)
    drawCircle(cache.bands, r * 0.755f, c, alpha = grooveAlpha, style = band)
    drawCircle(cache.fine, r * 0.755f, c, alpha = grooveAlpha, style = band)
    val gapStroke = Stroke(gapStrokePx)
    val sheenStroke = Stroke(sheenStrokePx)
    for (i in 0..5) {
        val gap = 0.585f + i * 0.064f
        drawCircle(Color.Black.copy(alpha = 0.30f * grooveAlpha), r * gap, c, style = gapStroke)
        drawCircle(cache.sheen, r * (gap + 0.004f), c, alpha = grooveAlpha, style = sheenStroke)
    }
    drawCircle(Color.Black.copy(alpha = 0.42f * grooveAlpha), r * 0.534f, c, style = Stroke(r * 0.042f))
    drawCircle(Color.Black.copy(alpha = 0.72f), r * 0.992f, c, style = Stroke(r * 0.015f))
    drawCircle(cache.rimSheen, r * 0.985f, c, style = Stroke(r * 0.014f))
}

/** Mini circular vinyl preview used in the revamped Vinyl Appearance Studio. */
@Composable
internal fun VinylFinishSwatch(
    appearance: VinylAppearance,
    palette: Color,
    artwork: Any?,
    modifier: Modifier = Modifier,
) {
    val colors = resolveVinylColors(appearance, palette)
    val picture = appearance.finish == VinylFinish.PICTURE_DISC && artwork != null
    Box(modifier.graphicsLayer { shape = CircleShape; clip = true }, contentAlignment = Alignment.Center) {
        if (picture) {
            LayoutArtwork(artwork, Modifier.fillMaxSize())
        }
        Canvas(Modifier.fillMaxSize()) {
            val r = size.minDimension / 2f
            val c = Offset(size.width / 2f, size.height / 2f)
            if (r <= 0f) return@Canvas
            val wax = buildVinylWaxCache(
                appearance.finish,
                "swatch",
                r,
                c,
                colors.base,
                colors.tint,
                colors.darkTint,
                colors.accent,
            )
            drawVinylWax(appearance.finish, r, c, colors.base, colors.tint, colors.darkTint, colors.accent, picture, wax)
            val grooves = buildGrooveOverlayCache(c, r, 1.8f, 3.5f)
            drawGrooveOverlay(c, r, picture, grooves)
            if (!picture) {
                val labelR = r * 0.42f
                drawCircle(lerp(palette, Color(0xFF2B2D33), 0.35f), labelR, c)
                drawCircle(Color.Black.copy(alpha = 0.3f), labelR, c, style = Stroke(1f))
            }
        }
    }
}

private class TonearmPose(var progress: Float, var lift: Float = 0f)

@Composable
internal fun VinylTonearm(
    shown: () -> Float,
    onScrub: ((Float) -> Unit)?,
    onFinish: () -> Unit,
    onCancel: () -> Unit,
    onSeeking: (Boolean) -> Unit,
    reduced: Boolean,
    blurReduced: Boolean,
    moving: () -> Float,
    modifier: Modifier,
    durationMs: Long = 0L,
    trackKey: String? = null,
    mountTopInset: Int = 0,
    maxDiscBottom: Float? = null,
    isPlaying: Boolean = true,
    landscape: Boolean = false,
    recordLanded: Boolean = true,
    onNeedleSeated: (Boolean) -> Unit = {},
    wholeDisc: Boolean = false,
    /** Set in the Tape Deck layout: scrub across the tape window instead of drawing an arm. */
    tapeDeck: Boolean = false,
    /** Set in the Speaker layout: draw the seek arc round the speaker instead of an arm. */
    speaker: Boolean = false,
) {
    if (speaker) {
        SpeakerScrubber(
            shown, onScrub, onFinish, onCancel, onSeeking, reduced, modifier, durationMs, mountTopInset, maxDiscBottom,
            landscape, recordLanded, onNeedleSeated, wholeDisc,
        )
        return
    }
    if (tapeDeck) {
        TapeDeckScrubber(
            shown, onScrub, onFinish, onCancel, onSeeking, reduced, modifier, durationMs, mountTopInset, maxDiscBottom,
            landscape, recordLanded, onNeedleSeated, wholeDisc,
        )
        return
    }
    val measurer = rememberTextMeasurer()
    val timeStyle = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
    var seeking by remember { mutableStateOf(false) }
    val lift by animateFloatAsState(
        if (seeking) 1f else 0f, animationSpec = if (reduced) snap() else spring(), label = "tonearmLift",
    )
    val pauseLift by animateFloatAsState(
        if (!isPlaying && !seeking) 0.42f else 0f,
        animationSpec = if (reduced) snap() else spring(dampingRatio = 0.84f, stiffness = 420f),
        label = "tonearmPauseLift",
    )
    val seekArcAlpha by animateFloatAsState(
        if (seeking) 1f else 0f, animationSpec = if (reduced) snap() else tween(220), label = "tonearmSeekArc",
    )
    val peekAlpha = remember { Animatable(0f) }
    LaunchedEffect(trackKey, durationMs > 0L, reduced, onScrub != null) {
        if (reduced || durationMs <= 0L || onScrub == null || trackKey == null) {
            peekAlpha.snapTo(0f)
            return@LaunchedEffect
        }
        peekAlpha.animateTo(1f, tween(260))
        delay(3_000L)
        peekAlpha.animateTo(0f, tween(520))
    }
    val lastDrawn = remember { TonearmPose(shown()) }
    val start = remember { TonearmPose(shown()) }
    val trip = remember { Animatable(if (recordLanded || reduced) 1f else 0.2f) }
    val duration by rememberUpdatedState(durationMs)
    val reportSeated by rememberUpdatedState(onNeedleSeated)
    var traveling by remember { mutableStateOf(!recordLanded && !reduced) }
    val restEdge = -0.08f
    LaunchedEffect(recordLanded, seeking, reduced) {
        if (reduced || seeking) {
            traveling = false
            trip.snapTo(1f)
            reportSeated(true)
        } else if (!recordLanded) {
            reportSeated(false)
            if (trip.value > 0.2f) {
                start.progress = lastDrawn.progress
                start.lift = lastDrawn.lift
                trip.snapTo(0f)
                traveling = true
                // Lift needle and clear to outer resting edge immediately.
                trip.animateTo(0.2f, tween(80, easing = LinearEasing))
            } else {
                traveling = true
            }
        } else if (traveling || trip.value < 1f) {
            // Record just landed on the platter: finish clearing if mid-lift, then glide to groove & lower needle.
            if (trip.value < 0.2f) {
                val remMs = (((0.2f - trip.value) / 0.2f) * 70f).roundToInt().coerceAtLeast(16)
                trip.animateTo(0.2f, tween(remMs, easing = LinearEasing))
            }
            withTimeoutOrNull(250) { snapshotFlow { duration }.first { it > 0L } }
            trip.animateTo(0.8f, tween(180, easing = FastOutSlowInEasing))
            trip.animateTo(1f, tween(85, easing = LinearEasing))
            traveling = false
            reportSeated(true)
        } else {
            reportSeated(true)
        }
    }
    val armPosition: () -> Float = {
        when {
            seeking || reduced -> shown()
            traveling -> {
                val p = trip.value
                when {
                    p < 0.2f -> {
                        val clearT = (p / 0.2f).coerceIn(0f, 1f)
                        start.progress + (restEdge - start.progress) * clearT
                    }
                    p < 0.8f -> {
                        val glideT = ((p - 0.2f) / 0.6f).coerceIn(0f, 1f)
                        restEdge + (shown() - restEdge) * glideT
                    }
                    else -> shown()
                }
            }
            !recordLanded -> lastDrawn.progress
            else -> shown()
        }
    }
    val gesture = Modifier.seekArtwork(
        armPosition, onScrub, onFinish, onCancel, claimDown = true,
        accepts = { bounds, down, tolerance, fraction ->
            val g = RecordGeometry(bounds, mountTopInset, maxDiscBottom, landscape, wholeDisc)
            val tip = g.tip(fraction)
            val armDir = tip - g.pivot
            // Restrict seek touch hitbox strictly to the headshell + stylus tip
            // (0.84f..1.0f) with a ~40dp halo across all Vinyl layouts so
            // disc track-swipes and upper shaft touches never misfire.
            val headStart = g.pivot + armDir * 0.84f
            val head = tip - headStart
            val delta = down - headStart
            val headLenSq = (head.x * head.x + head.y * head.y).coerceAtLeast(1f)
            val projection = ((head.x * delta.x + head.y * delta.y) / headLenSq).coerceIn(0f, 1f)
            val hitRadius = minOf(tolerance * 1.75f, g.radius * 0.28f).coerceAtLeast(tolerance * 1.5f)
            (delta - head * projection).getDistance() <= hitRadius
        },
        along = { _, _, _ -> true },
        fraction = { bounds, down, current, initial ->
            val g = RecordGeometry(bounds, mountTopInset, maxDiscBottom, landscape, wholeDisc)
            val before = down - g.pivot
            val after = current - g.pivot
            val change = atan2(after.y, after.x) - atan2(before.y, before.x)
            g.fraction(g.angle(initial) + atan2(sin(change), cos(change)))
        },
        onDragging = { seeking = it; onSeeking(it) },
    )
    Box(modifier) {
        // Static plinth mount, cue lever, and gimbal base: cached brushes with zero offscreen GPU texture,
        // smooth machined shading with zero harsh stroke outlines.
        Box(Modifier.fillMaxSize().drawWithCache {
            val g = RecordGeometry(size, mountTopInset, maxDiscBottom, landscape, wholeDisc)
            val u = g.unit
            val mountSize = Size(u * 0.148f, u * 0.248f)
            val mount = g.pivot - Offset(mountSize.width * 0.5f, mountSize.height * 0.34f)
            val round = CornerRadius(mountSize.width * 0.46f)
            val cueBase = g.pivot + Offset(u * 0.044f, u * 0.095f)
            val mountFill = Brush.verticalGradient(
                listOf(Color(0xFF353A43), Color(0xFF1A1D24), Color(0xFF0E1015)),
                mount.y,
                mount.y + mountSize.height,
            )
            val outerRingFill = Brush.radialGradient(
                listOf(Color(0xFFDCE3EC), Color(0xFF9EA6B2), Color(0xFF535A66)),
                center = g.pivot - Offset(u * 0.014f, u * 0.016f),
                radius = (u * 0.066f).coerceAtLeast(1f),
            )
            val bearingWellFill = Brush.radialGradient(
                listOf(Color(0xFF1F232B), Color(0xFF0D0F14)),
                center = g.pivot + Offset(u * 0.008f, u * 0.008f),
                radius = (u * 0.048f).coerceAtLeast(1f),
            )
            val innerCapFill = Brush.radialGradient(
                listOf(Color(0xFFC8D0DA), Color(0xFF7B8390), Color(0xFF3B404A)),
                center = g.pivot - Offset(u * 0.010f, u * 0.010f),
                radius = (u * 0.042f).coerceAtLeast(1f),
            )
            onDrawBehind {
                if (g.radius <= 1f) return@onDrawBehind
                for (i in 1..4) {
                    val spread = i * u * 0.003f
                    drawRoundRect(
                        Color.Black.copy(alpha = 0.07f),
                        mount + Offset(u * 0.011f - spread, u * 0.017f - spread),
                        Size(mountSize.width + spread * 2f, mountSize.height + spread * 2f),
                        round,
                    )
                }
                drawRoundRect(mountFill, mount, mountSize, round)
                drawLine(Color(0xFFB6BFC9), cueBase, cueBase + Offset(u * 0.022f, u * 0.014f), u * 0.0055f, StrokeCap.Round)
                drawCircle(Color(0xFFE3E8F0), u * 0.0065f, cueBase + Offset(u * 0.024f, u * 0.015f))
                drawCircle(outerRingFill, u * 0.058f, g.pivot)
                drawCircle(bearingWellFill, u * 0.047f, g.pivot)
                drawCircle(innerCapFill, u * 0.039f, g.pivot)
            }
        })
        Canvas(Modifier.fillMaxSize().then(gesture).artworkSeekControls(shown, durationMs, onScrub, onFinish)) {
            val g = RecordGeometry(size, mountTopInset, maxDiscBottom, landscape, wholeDisc)
            if (g.radius <= 1f) return@Canvas
            val u = g.unit
            val phase = trip.value
            val travelLift = when {
                seeking || reduced -> 0f
                traveling && phase < 0.2f -> start.lift + (1f - start.lift) * (phase / 0.2f)
                traveling -> ((1f - phase) / 0.2f).coerceIn(0f, 1f)
                !recordLanded -> lastDrawn.lift
                else -> 0f
            }
            val raised = if (reduced) 0f else maxOf(lift, travelLift, pauseLift)
            val arm = armPosition()
            lastDrawn.progress = arm
            lastDrawn.lift = raised
            val swing = degrees(g.angle(arm))
            val dim = if (blurReduced) 0.20f else 0.28f
            val shift = u * (0.014f + 0.018f * raised)
            // Soft, zero-blur layered shadow (no half-screen GPU BlurEffect buffer).
            val shadowPasses = if (blurReduced) 1 else 3
            val passAlpha = ((dim - raised * 0.06f).coerceIn(0.10f, 0.30f)) / shadowPasses
            for (i in 0 until shadowPasses) {
                val spread = u * i * (0.0035f + 0.002f * raised)
                val p = g.pivot + Offset(shift + spread, shift * 1.45f + spread * 0.85f)
                rotate(swing, p) {
                    drawArm(p, g.reach, u, Color.Black.copy(alpha = passAlpha))
                }
            }
            rotate(swing, g.pivot) {
                val liftScale = 1f + raised * 0.022f
                scale(liftScale, liftScale, g.pivot) { drawArm(g.pivot, g.reach, u, null) }
            }
            val arcAlpha = maxOf(seekArcAlpha, peekAlpha.value).coerceIn(0f, 1f)
            if (arcAlpha > 0.01f) {
                val center = g.pivot
                val reach = g.reach * 1.045f
                val from = degrees(g.angle(0f))
                val sweep = degrees(g.angle(1f)) - from
                val top = center - Offset(reach, reach)
                val ink = Color.White.copy(alpha = 0.65f * arcAlpha)
                drawArc(ink.copy(alpha = 0.33f * arcAlpha), from, sweep, false, top, Size(reach * 2, reach * 2), style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
                drawArc(ink, from, swing - from, false, top, Size(reach * 2, reach * 2), style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
                if (seeking && durationMs > 0L) {
                    val tip = g.tip(shown())
                    val label = measurer.measure(formatReChordTime((durationMs * shown()).toLong()), timeStyle)
                    val at = Offset(
                        (tip.x + 10.dp.toPx()).coerceIn(7.dp.toPx(), (size.width - label.size.width - 7.dp.toPx()).coerceAtLeast(7.dp.toPx())),
                        (tip.y + 14.dp.toPx()).coerceIn(4.dp.toPx(), (size.height - label.size.height - 4.dp.toPx()).coerceAtLeast(4.dp.toPx())),
                    )
                    drawRoundRect(Color.Black.copy(alpha = 0.77f), at - Offset(4.dp.toPx(), 2.dp.toPx()),
                        Size(label.size.width + 8.dp.toPx(), label.size.height + 4.dp.toPx()), CornerRadius(5.dp.toPx()))
                    drawText(label, Color.White, topLeft = at)
                }
            }
        }
    }
}

private fun DrawScope.drawArm(pivot: Offset, length: Float, unit: Float, shadow: Color?) {
    val tip = pivot + Offset(length, 0f)
    val bend = 13f
    val radians = bend * (PI / 180).toFloat()
    val headLength = unit * 0.096f
    val socket = polar(tip, -unit * 0.128f, radians)
    val tangent = polar(socket, -unit * 0.047f, radians)
    val shaftWidth = unit * 0.020f
    val shaftAt = pivot.y - unit * 0.045f

    // Rear counterweight stub in brushed silver (smooth cylindrical gradient, zero outline borders).
    val stubEnd = pivot.x - unit * 0.125f
    val stubBrush = if (shadow != null) {
        Brush.linearGradient(listOf(shadow, shadow))
    } else {
        Brush.verticalGradient(
            0f to Color(0xFF9EA6B2),
            0.28f to Color(0xFFF2F6FA),
            0.55f to Color(0xFFC2CAD4),
            1f to Color(0xFF6B737E),
            startY = shaftAt - shaftWidth * 0.45f,
            endY = shaftAt + shaftWidth * 0.45f,
        )
    }
    drawLine(
        stubBrush,
        Offset(stubEnd, shaftAt),
        Offset(pivot.x, shaftAt),
        shaftWidth * 0.85f,
        StrokeCap.Round,
    )

    // Machined brushed-silver cylindrical counterweight (no outer white box outline).
    val cwWidth = unit * 0.068f
    val cwHeight = unit * 0.052f
    val cwPos = Offset(pivot.x - unit * 0.118f, shaftAt - cwHeight * 0.5f)
    val cwCorner = CornerRadius(unit * 0.012f)
    drawRoundRect(
        shadow?.let { Brush.linearGradient(listOf(it, it)) } ?: Brush.verticalGradient(
            0f to Color(0xFFB8C0CA),
            0.22f to Color(0xFFF3F6FA),
            0.52f to Color(0xFFB4BCC7),
            0.84f to Color(0xFF6E7682),
            1f to Color(0xFF8C94A0),
            startY = cwPos.y,
            endY = cwPos.y + cwHeight,
        ),
        cwPos,
        Size(cwWidth, cwHeight),
        cwCorner,
    )
    if (shadow == null) {
        // Subtle matte-black tracking-force calibration ring on front of counterweight.
        val dialX = cwPos.x + cwWidth * 0.72f
        drawRect(
            Brush.verticalGradient(
                listOf(Color(0xFF2D3139), Color(0xFF14171D), Color(0xFF22262E)),
                startY = cwPos.y,
                endY = cwPos.y + cwHeight,
            ),
            Offset(dialX, cwPos.y + cwHeight * 0.02f),
            Size(cwWidth * 0.18f, cwHeight * 0.96f),
        )
        drawLine(
            Color.White.copy(alpha = 0.72f),
            Offset(dialX + cwWidth * 0.09f, cwPos.y + cwHeight * 0.24f),
            Offset(dialX + cwWidth * 0.09f, cwPos.y + cwHeight * 0.46f),
            unit * 0.0020f,
            StrokeCap.Round,
        )
    }

    // Seamless brushed-silver cylindrical arm tube (continuous metallic gradient, zero stacked stripe borders).
    val tube = Path().apply {
        moveTo(pivot.x, shaftAt)
        lineTo(tangent.x - unit * 0.02f, shaftAt)
        quadraticTo(tangent.x, shaftAt, socket.x, socket.y)
    }
    val tubeStroke = Stroke(shaftWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
    if (shadow != null) {
        drawPath(tube, shadow, style = tubeStroke)
    } else {
        val tubeTop = minOf(shaftAt, socket.y) - shaftWidth * 0.55f
        val tubeBottom = maxOf(shaftAt, socket.y) + shaftWidth * 0.55f
        val silverTubeBrush = Brush.verticalGradient(
            0f to Color(0xFF9AA2AE),
            0.26f to Color(0xFFF6F9FC),
            0.52f to Color(0xFFC9D1DC),
            0.84f to Color(0xFF7B8390),
            1f to Color(0xFF9AA2AE),
            startY = shaftAt - shaftWidth * 0.5f,
            endY = shaftAt + shaftWidth * 0.5f,
            tileMode = TileMode.Clamp,
        )
        drawPath(tube, silverTubeBrush, style = tubeStroke)
        // Soft specular sheen along the upper curvature of the bend.
        if (tubeBottom > tubeTop) {
            drawPath(
                tube,
                Color.White.copy(alpha = 0.34f),
                style = Stroke(shaftWidth * 0.22f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
    }

    // Machined brushed-silver gimbal yoke & recessed dark pivot screw (zero rectangular white outline).
    val bearing = Size(unit * 0.104f, unit * 0.084f)
    val bearingAt = pivot - Offset(bearing.width * 0.5f, bearing.height * 0.64f)
    drawRoundRect(
        shadow?.let { Brush.linearGradient(listOf(it, it)) } ?: Brush.verticalGradient(
            0f to Color(0xFFCCD4DE),
            0.26f to Color(0xFFF0F4F9),
            0.60f to Color(0xFFA2AAB6),
            1f to Color(0xFF636B77),
            startY = bearingAt.y,
            endY = bearingAt.y + bearing.height,
        ),
        bearingAt,
        bearing,
        CornerRadius(unit * 0.020f),
    )
    if (shadow == null) {
        drawCircle(Color(0xFF565E6A), unit * 0.012f, pivot - Offset(unit * 0.017f, unit * 0.009f))
        drawCircle(Color(0xFF1F232B), unit * 0.0065f, pivot - Offset(unit * 0.017f, unit * 0.009f))
        drawCircle(Color(0xFF6E7682), unit * 0.0085f, pivot + Offset(unit * 0.022f, -unit * 0.009f))
        drawCircle(Color(0xFFE4EBF3), unit * 0.0038f, pivot + Offset(unit * 0.021f, -unit * 0.010f))
    }

    rotate(bend, tip) {
        // Brushed-silver locking collar joining the silver arm tube to the matte-black headshell.
        val collarAt = tip - Offset(unit * 0.138f, unit * 0.015f)
        val collarSize = Size(unit * 0.040f, unit * 0.030f)
        drawRoundRect(
            shadow?.let { Brush.linearGradient(listOf(it, it)) } ?: Brush.verticalGradient(
                0f to Color(0xFFAEB6C2),
                0.28f to Color(0xFFF0F4F9),
                0.62f to Color(0xFF9EA6B2),
                1f to Color(0xFF666E7A),
                startY = collarAt.y,
                endY = collarAt.y + collarSize.height,
            ),
            collarAt, collarSize, CornerRadius(unit * 0.005f),
        )
        if (shadow == null) {
            for (k in 0..2) {
                val rx = collarAt.x + unit * (0.009f + k * 0.009f)
                drawRect(
                    Color.Black.copy(alpha = 0.14f),
                    Offset(rx, collarAt.y + unit * 0.002f),
                    Size(unit * 0.0025f, collarSize.height - unit * 0.004f),
                )
            }
        }

        val left = tip - Offset(unit * 0.109f, unit * 0.024f)
        val height = unit * 0.048f
        val nose = left + Offset(headLength, height * 0.14f)

        // Sleek curved metallic finger lift (clean gradient, zero dark outline border).
        val liftPath = Path().apply {
            moveTo(left.x + headLength * 0.56f, left.y + height * 0.85f)
            quadraticTo(
                left.x + headLength * 0.78f,
                left.y + height * 1.48f,
                left.x + headLength * 1.12f,
                left.y + height * 1.38f,
            )
        }
        val liftStroke = Stroke(unit * 0.0068f, cap = StrokeCap.Round)
        if (shadow != null) {
            drawPath(liftPath, shadow, style = liftStroke)
        } else {
            drawPath(
                liftPath,
                Brush.linearGradient(
                    listOf(Color(0xFF9EA6B2), Color(0xFFECF1F7), Color(0xFFB5BDC8)),
                    start = Offset(left.x + headLength * 0.56f, left.y + height * 0.85f),
                    end = Offset(left.x + headLength * 1.12f, left.y + height * 1.38f),
                ),
                style = liftStroke,
            )
        }

        val shell = Path().apply {
            moveTo(left.x + unit * 0.01f, left.y)
            lineTo(nose.x - unit * 0.012f, left.y)
            quadraticTo(nose.x, left.y, nose.x, nose.y)
            lineTo(nose.x, left.y + height * 0.78f)
            quadraticTo(nose.x, left.y + height, nose.x - unit * 0.014f, left.y + height)
            lineTo(left.x + unit * 0.01f, left.y + height * 0.83f)
            quadraticTo(left.x, left.y + height * 0.8f, left.x, left.y + height * 0.65f)
            lineTo(left.x, left.y + height * 0.24f)
            quadraticTo(left.x, left.y, left.x + unit * 0.01f, left.y)
            close()
        }
        // Fine silver cantilever + diamond stylus tip glint at the groove contact point.
        drawLine(
            shadow ?: Color(0xFFD5DCE5), tip - Offset(unit * 0.024f, -unit * 0.005f), tip,
            unit * 0.0046f, StrokeCap.Round,
        )
        if (shadow == null) {
            drawCircle(Color(0xFFF8FAFC), unit * 0.0036f, tip)
        }
        // Matte-black cartridge body beneath the headshell.
        drawRoundRect(
            shadow ?: Color(0xFF0E1014), tip - Offset(unit * 0.075f, unit * 0.014f),
            Size(unit * 0.064f, unit * 0.033f), CornerRadius(unit * 0.005f),
        )
        // Satin matte-black headshell with soft overhead light sheen and ZERO perimeter stroke border.
        if (shadow != null) {
            drawPath(shell, shadow)
        } else {
            drawPath(
                shell,
                Brush.verticalGradient(
                    0f to Color(0xFF2D3139),
                    0.26f to Color(0xFF1C1F25),
                    0.72f to Color(0xFF111317),
                    1f to Color(0xFF0A0B0E),
                    startY = left.y,
                    endY = left.y + height,
                ),
            )
            // Subtle machined silver cartridge mounting screws recessed on top of the black headshell.
            for (row in listOf(0.32f, 0.64f)) {
                val fastener = left + Offset(headLength * 0.44f, height * row)
                drawCircle(Color(0xFF9EA6B2), unit * 0.0038f, fastener)
                drawCircle(Color(0xFF23272F), unit * 0.0018f, fastener)
            }
        }
    }
}
