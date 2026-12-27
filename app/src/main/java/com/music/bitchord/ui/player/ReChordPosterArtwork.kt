package com.music.bitchord.ui.player

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.layout.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.data.settings.PlayerSettings
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2

internal const val POSTER_RIM_REST_DP = 4.2f
internal const val POSTER_RIM_EXPAND_DP = 2.8f
internal const val POSTER_RIM_TOUCH_TOLERANCE_DP = 30f
internal const val POSTER_RIM_VISUALIZER_OFFSET_DP = 6.5f

private val POSTER_SEEK_FOOTER = 38.dp
private const val POSTER_START_PEEK_MS = 3_000L
private const val POSTER_RELEASE_HOLD_MS = 1_400L

@Composable
private fun rememberPosterRimExpand(
    seeking: Boolean,
    isPlaying: Boolean,
    trackKey: String?,
    enabled: Boolean,
    reduced: Boolean,
): Float {
    val expand = remember { Animatable(0f) }
    var wasSeeking by remember { mutableStateOf(false) }
    var lastPeekTrack by remember { mutableStateOf<String?>(null) }
    var wasPlaying by remember { mutableStateOf(false) }

    LaunchedEffect(seeking, reduced) {
        if (seeking) {
            wasSeeking = true
            if (reduced) expand.snapTo(1f) else expand.animateTo(1f, spring(dampingRatio = 0.7f, stiffness = 340f))
        } else if (wasSeeking) {
            wasSeeking = false
            if (reduced) {
                expand.snapTo(0f)
            } else {
                delay(POSTER_RELEASE_HOLD_MS)
                expand.animateTo(0f, spring(dampingRatio = 0.88f, stiffness = 420f))
            }
        }
    }

    LaunchedEffect(trackKey, isPlaying, enabled, reduced) {
        if (!enabled || reduced || trackKey == null) {
            wasPlaying = isPlaying
            return@LaunchedEffect
        }
        val started = isPlaying && (!wasPlaying || trackKey != lastPeekTrack)
        wasPlaying = isPlaying
        if (started && !seeking) {
            lastPeekTrack = trackKey
            expand.animateTo(1f, spring(dampingRatio = 0.7f, stiffness = 340f))
            delay(POSTER_START_PEEK_MS)
            if (!seeking) {
                expand.animateTo(0f, spring(dampingRatio = 0.88f, stiffness = 420f))
            }
        }
    }

    return expand.value
}

/**
 * Pre-computed `(x, y, nx, ny)` anchors for every curved rim visualizer bar,
 * built once per size inside `drawWithCache` so per-frame drawing makes zero
 * native `PathMeasure` JNI calls and zero allocations.
 */
private class RimBarAnchors(val count: Int, val data: FloatArray)

private fun buildRimBarAnchors(measure: PathMeasure, count: Int, outwardSign: Float): RimBarAnchors? {
    val totalLen = measure.length
    if (totalLen <= 1f || count <= 0) return null
    val pad = totalLen * 0.03f
    val span = (totalLen - pad * 2f).coerceAtLeast(1f)
    val data = FloatArray(count * 4)
    for (i in 0 until count) {
        val dist = pad + span * (i + 0.5f) / count
        val pt = measure.getPosition(dist)
        val tan = measure.getTangent(dist)
        val base = i * 4
        data[base] = pt.x
        data[base + 1] = pt.y
        data[base + 2] = -tan.y * outwardSign
        data[base + 3] = tan.x * outwardSign
    }
    return RimBarAnchors(count, data)
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawCurvedRimVisualizer(
    anchors: RimBarAnchors?,
    levels: FloatArray,
    color: Color,
    expandAmount: Float,
    maxBarPx: Float,
    baseOffsetPx: Float,
    barStrokePx: Float,
) {
    if (anchors == null || levels.isEmpty()) return
    val count = minOf(anchors.count, levels.size)
    val data = anchors.data
    val push = baseOffsetPx + expandAmount * 6.dp.toPx()
    val minLen = 2.dp.toPx()
    for (i in 0 until count) {
        val level = levels[i].coerceIn(0f, 1f)
        if (level <= 0.005f) continue
        val base = i * 4
        val px = data[base]
        val py = data[base + 1]
        val nx = data[base + 2]
        val ny = data[base + 3]
        val sx = px + nx * push
        val sy = py + ny * push
        val len = minLen + level * maxBarPx
        drawLine(
            color = color.copy(alpha = (0.28f + level * 0.44f).coerceIn(0f, 0.78f)),
            start = Offset(sx, sy),
            end = Offset(sx + nx * len, sy + ny * len),
            strokeWidth = barStrokePx,
            cap = StrokeCap.Round,
        )
    }
}

private fun posterRimPoint(size: Size, fraction: Float, curveHeight: Float) =
    Offset(size.width * fraction, size.height * 0.95f - curveHeight * 0.33f * fraction * fraction)

private fun Path.addPosterMask(bounds: Size, footer: Float, fraction: Float, referenceHeight: Float? = null) {
    val size = Size(bounds.width, (bounds.height - footer).coerceAtLeast(1f))
    val curveHeight = (referenceHeight ?: size.height).coerceAtMost(size.height)
    fun y(target: Float) = bounds.height + (target - bounds.height) * fraction
    val left = y(posterRimPoint(size, 0f, curveHeight).y)
    moveTo(0f, left)
    cubicTo(size.width / 3f, left, size.width * 2f / 3f, y(size.height * 0.95f - curveHeight * 0.11f),
        size.width, y(posterRimPoint(size, 1f, curveHeight).y))
    lineTo(size.width, 0f)
    lineTo(0f, 0f)
    close()
}

private class PosterArc(size: Size, inward: Float, horizontalInset: Float, curveHeight: Float) {
    private val points = Array(49) { index ->
        val x = horizontalInset + (size.width - horizontalInset * 2f) * index / 48f
        posterRimPoint(size, x / size.width.coerceAtLeast(1f), curveHeight) - Offset(0f, inward)
    }
    private val distance = FloatArray(points.size).apply {
        for (i in 1 until this.size) this[i] = this[i - 1] + (points[i] - points[i - 1]).getDistance()
    }
    val length get() = distance.last()
    val path = Path().apply {
        moveTo(points.first().x, points.first().y)
        for (point in points.drop(1)) lineTo(point.x, point.y)
    }

    fun project(position: Offset): Pair<Float, Float> {
        var best = Float.POSITIVE_INFINITY
        var at = 0f
        for (i in 1 until points.size) {
            val delta = position - points[i - 1]
            val edge = points[i] - points[i - 1]
            val t = ((delta.x * edge.x + delta.y * edge.y) /
                (edge.x * edge.x + edge.y * edge.y).coerceAtLeast(1f)).coerceIn(0f, 1f)
            val miss = (delta - edge * t).getDistanceSquared()
            if (miss < best) {
                best = miss
                at = distance[i - 1] + (distance[i] - distance[i - 1]) * t
            }
        }
        return at / length.coerceAtLeast(1f) to best
    }
}

@Composable
internal fun PosterArtwork(
    artwork: Any?,
    shown: () -> Float,
    modifier: Modifier,
    onScrub: ((Float) -> Unit)? = null,
    onFinish: () -> Unit = {},
    onCancel: () -> Unit = {},
    durationMs: Long = 0L,
    reduced: Boolean = true,
    curveHeight: Dp? = null,
    seekFooter: Dp = POSTER_SEEK_FOOTER,
    onSeekExpand: (Float) -> Unit = {},
    trackKey: String? = null,
    isPlaying: Boolean = false,
    visualizer: Boolean = false,
    visualizerLevels: (() -> FloatArray)? = null,
    visualizerTick: (() -> Long)? = null,
    coverLayers: (@Composable () -> Unit)? = null,
) {
    val accent = LocalPlayerAccent.current
    val ink = if (accent.luminance() < 0.33f) lerp(accent, Color.White, 0.48f) else lerp(accent, Color.White, 0.25f)
    val timeColor = accent.copy(alpha = 0.65f)
    val showTotalDuration by PlayerSettings.showTotalDuration.collectAsStateWithLifecycle()
    val measurer = rememberTextMeasurer()
    val timeStyle = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 11.sp)
    val endpointLabel = if (durationMs > 0L) {
        val sample = if (showTotalDuration) formatSkinTime(durationMs) else "-${formatSkinTime(durationMs)}"
        measurer.measure(sample, timeStyle)
    } else null
    var seeking by remember { mutableStateOf(false) }
    val density = androidx.compose.ui.platform.LocalDensity.current
    val gap = with(density) { 9.dp.toPx() }
    val footer = with(density) { seekFooter.toPx() }
    val referenceHeight = with(density) { curveHeight?.toPx() }
    fun coverSize(size: Size) = Size(size.width, (size.height - footer).coerceAtLeast(1f))
    fun seekArc(size: Size): PosterArc {
        val inset = if (endpointLabel == null) size.width * 0.047f else {
            (endpointLabel.size.width + gap * 1.7f).coerceAtMost(size.width * 0.25f)
        }
        val cover = coverSize(size)
        return PosterArc(cover, -gap, inset, minOf(referenceHeight ?: cover.height, cover.height))
    }
    val expanded = rememberPosterRimExpand(
        seeking = seeking,
        isPlaying = isPlaying,
        trackKey = trackKey,
        enabled = onScrub != null && durationMs > 0L,
        reduced = reduced,
    )
    SideEffect { onSeekExpand(expanded) }
    val mask = remember(footer, referenceHeight) {
        androidx.compose.foundation.shape.GenericShape { bounds, _ -> addPosterMask(bounds, footer, 1f, referenceHeight) }
    }
    Box(modifier.clipToBounds()) {
        Box(Modifier.fillMaxSize().clip(mask)) {
            if (coverLayers == null) LayoutArtwork(artwork, Modifier.fillMaxSize()) else coverLayers()
        }
        val rimGesture = Modifier.seekArtwork(
            shown, onScrub, onFinish, onCancel,
            accepts = { size, down, tolerance, _ ->
                seekArc(size).project(down).second <= tolerance * tolerance
            },
            along = { size, down, motion ->
                val height = coverSize(size).height
                val slope = -0.66f * minOf(referenceHeight ?: height, height) * down.x / (size.width * size.width)
                abs(motion.y - slope * motion.x) < abs(motion.x) * 1.3f
            },
            fraction = { size, _, current, _ ->
                seekArc(size).project(current).first
            },
            onDragging = { seeking = it },
            touchToleranceDp = POSTER_RIM_TOUCH_TOLERANCE_DP,
        )
        if (visualizer && visualizerLevels != null) {
            Box(
                Modifier.fillMaxSize().graphicsLayer {}.drawWithCache {
                    val arc = seekArc(size)
                    val measure = PathMeasure().apply { setPath(arc.path, false) }
                    val anchors = buildRimBarAnchors(measure, visualizerLevels().size, outwardSign = 1f)
                    val maxBarPx = 18.dp.toPx()
                    val baseOffsetPx = POSTER_RIM_VISUALIZER_OFFSET_DP.dp.toPx()
                    val barStrokePx = 3.dp.toPx()
                    onDrawBehind {
                        visualizerTick?.invoke()
                        drawCurvedRimVisualizer(
                            anchors = anchors,
                            levels = visualizerLevels(),
                            color = ink,
                            expandAmount = expanded.coerceIn(0f, 1f),
                            maxBarPx = maxBarPx,
                            baseOffsetPx = baseOffsetPx,
                            barStrokePx = barStrokePx,
                        )
                    }
                },
            )
        }
        Box(Modifier.fillMaxSize().then(rimGesture)
            .artworkSeekControls(shown, durationMs, onScrub, onFinish).drawWithCache {
            val arc = seekArc(size)
            val measure = PathMeasure().apply { setPath(arc.path, false) }
            val played = Path()
            onDrawBehind {
                val amount = expanded.coerceIn(0f, 1f)
                val progress = shown().coerceIn(0f, 1f)
                val width = (POSTER_RIM_REST_DP + POSTER_RIM_EXPAND_DP * amount).dp.toPx()
                drawPath(arc.path, ink.copy(alpha = 0.59f), style = Stroke(width, cap = StrokeCap.Round))
                played.reset()
                if (measure.getSegment(0f, measure.length * progress, played, true)) {
                    drawPath(played, ink, style = Stroke(width, cap = StrokeCap.Round))
                }
                if (endpointLabel != null && measure.length > 0f) {
                    val elapsedMs = (durationMs * progress).toLong()
                    val elapsed = measurer.measure(formatSkinTime(elapsedMs), timeStyle)
                    val endLabel = if (showTotalDuration) {
                        endpointLabel
                    } else {
                        measurer.measure("-${formatSkinTime((durationMs - elapsedMs).coerceAtLeast(0L))}", timeStyle)
                    }
                    for ((at, label) in listOf(0f to elapsed, measure.length to endLabel)) {
                        val point = measure.getPosition(at)
                        val tangent = measure.getTangent(at)
                        val angle = (atan2(tangent.y, tangent.x) * 180f / PI).toFloat()
                        val x = if (at == 0f) point.x - label.size.width - gap else point.x + gap
                        val topLeft = Offset(x, point.y - label.size.height / 2f)
                        rotate(angle, pivot = point) {
                            drawText(label, color = timeColor, topLeft = topLeft)
                        }
                    }
                }
            }
        })
    }
}

internal fun Modifier.artworkSeekControls(
    shown: () -> Float,
    durationMs: Long,
    onScrub: ((Float) -> Unit)?,
    onFinish: () -> Unit,
): Modifier {
    if (onScrub == null || durationMs <= 0L) return this
    fun seek(value: Float): Boolean {
        onScrub(value.coerceIn(0f, 1f))
        onFinish()
        return true
    }
    return semantics {
        val fraction = shown().coerceIn(0f, 1f)
        progressBarRangeInfo = ProgressBarRangeInfo(fraction, 0f..1f)
        stateDescription = "\${formatSkinTime((fraction * durationMs).toLong())} / \${formatSkinTime(durationMs)}"
        setProgress(action = ::seek)
    }.onKeyEvent { event ->
        if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
        val step = 5_000f / durationMs
        when (event.key) {
            Key.DirectionLeft -> seek(shown() - step)
            Key.DirectionRight -> seek(shown() + step)
            else -> false
        }
    }.focusable()
}

@Composable
internal fun Modifier.seekArtwork(
    shown: () -> Float,
    onScrub: ((Float) -> Unit)?,
    onFinish: () -> Unit,
    onCancel: () -> Unit,
    accepts: (Size, Offset, Float, Float) -> Boolean,
    along: (Size, Offset, Offset) -> Boolean,
    fraction: (Size, Offset, Offset, Float) -> Float,
    claimDown: Boolean = false,
    onDragging: (Boolean) -> Unit = {},
    touchToleranceDp: Float = 23f,
): Modifier {
    if (onScrub == null) return this
    val currentShown by rememberUpdatedState(shown)
    val currentScrub by rememberUpdatedState(onScrub)
    val finish by rememberUpdatedState(onFinish)
    val cancel by rememberUpdatedState(onCancel)
    val currentAccepts by rememberUpdatedState(accepts)
    val currentAlong by rememberUpdatedState(along)
    val currentFraction by rememberUpdatedState(fraction)
    val reportDragging by rememberUpdatedState(onDragging)
    val currentToleranceDp by rememberUpdatedState(touchToleranceDp)
    return pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown()
            val bounds = Size(size.width.toFloat(), size.height.toFloat())
            if (bounds.isEmpty()) return@awaitEachGesture
            val initial = currentShown()
            if (!currentAccepts(bounds, down.position, currentToleranceDp.dp.toPx(), initial)) return@awaitEachGesture
            if (claimDown) down.consume()

            var dragging = false
            var committed = false
            try {
                while (true) {
                    val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                    if (change.isConsumed) break
                    if (!change.pressed) {
                        if (dragging) {
                            finish()
                            committed = true
                        }
                        break
                    }
                    if (!dragging) {
                        val delta = change.position - down.position
                        if (delta.getDistance() < viewConfiguration.touchSlop) {
                            if (claimDown) change.consume()
                            continue
                        }
                        if (!currentAlong(bounds, down.position, delta)) break
                        dragging = true
                        reportDragging(true)
                    }
                    change.consume()
                    currentScrub(currentFraction(bounds, down.position, change.position, initial).coerceIn(0f, 1f))
                }
            } finally {
                if (dragging) {
                    reportDragging(false)
                    if (!committed) cancel()
                }
            }
        }
    }
}
