package com.music.bitchord.ui.player

import com.music.bitchord.data.settings.PlayerSettings

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.settings.TapeDeckAppearance
import com.music.bitchord.data.settings.NowPlayingLayout
import com.music.bitchord.data.settings.ReelColorMode
import com.music.bitchord.data.settings.ReelCover
import com.music.bitchord.data.settings.ReelFinish
import com.music.bitchord.data.settings.TapeColor
import java.lang.ref.WeakReference
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// Shares of a reel's radius: the album-art hub, the bare tape core, and a full pack of tape.
internal const val REEL_HUB_FRACTION = 0.34f
internal const val REEL_CORE_FRACTION = 0.455f
internal const val REEL_FULL_FRACTION = 0.93f

// The flange's windows run between these; the metal outside them is the rim, which a big cover leaves bare.
private const val WINDOW_INNER_FRACTION = 0.43f
internal const val WINDOW_OUTER_FRACTION = 0.95f

// How many layers of tape a full pack shows, and so how thick the tape is, as a share of a reel's radius.
// The loose tape is drawn exactly this thick, so it and the wound layers are one and the same strip.
private const val WOUND_LAYERS = 28
private const val TAPE_THICKNESS = (REEL_FULL_FRACTION - REEL_CORE_FRACTION) / WOUND_LAYERS

// A pack this much smaller than the bare core is hidden under the hub: a reel with no tape on it.
private const val BARE_REEL = 0.12f

/** Fine machined rings across a reel whose face is filled by a cover. */
private const val TURNED_RINGS = 44

// A full reel turns at this rate; an emptier one turns faster, as the tape keeps a constant speed.
private const val REEL_BASE_DEG_PER_SEC = 34f

// One full turn of a reel by hand seeks through this share of the song.
internal const val REEL_SEEK_PER_TURN = 0.5f

// A drag this many times wider than it is tall is a swipe to another track, wherever on a reel it starts.
private const val SWIPE_SLOPE = 1.3f

// Length of the reload played when a new song's reels go on the deck.
private const val RELOAD_MS = 2400f

// The most one frame may move the reload on, so a slow frame cannot skip part of it.
private const val MAX_RELOAD_STEP_MS = 34f

// Degrees in one radian.
private const val DEGREES = 180f / PI.toFloat()

// Where portrait's new supply reel slides in from, as shares of the stage width (the take-up mirrors it).
private const val NEW_FROM_X = 0.85f

/** Reload time at which the old title has faded out (the old reels have left) and the new one starts in. */
private const val CAPTION_SWAP = 0.40f

/** Share of the reload the new title takes to fade in, matching the new reels' arrival. */
private const val CAPTION_FADE_IN = 0.3f
private const val NEW_FROM_Y = 0.08f

/** How the Tape Deck layout's two reels are placed. */
internal enum class ReelLayout {
    /** Portrait: big reels on a diagonal, cropped by the screen edges. */
    PORTRAIT,
    /** Landscape: big reels on a diagonal, cropped by the stage's edges. */
    CROPPED,
    /** Landscape, "Whole reels": both whole, the supply reel up left and the take-up reel down right. */
    STAGGERED,
    /** Landscape, "Whole reels" lined up: both whole, level with each other. */
    LEVEL,
}

/** A stop on the tape's path between the reels: a roller of [radius] it wraps round, or a point it passes (0). */
internal class TapeNode(val center: Offset, val radius: Float)

/**
 * The straight run of tape, [from] to [to], that passes the head and the sensor. [padSide] is 1 when the
 * foam pad presses on the clockwise side of the tape's direction, -1 on the other; the head faces it.
 */
internal class DeckRun(val from: Offset, val to: Offset, val padSide: Float) {
    /** The point a share [along] the run and [across] pixels from the tape, toward the pad. */
    fun at(along: Float, across: Float = 0f): Offset {
        val d = to - from
        val len = d.getDistance().coerceAtLeast(1f)
        return from + d * along + Offset(-d.y / len, d.x / len) * (padSide * across)
    }
}

/**
 * Pure layout of the Tape Deck layout's two tape reels and the deck parts the tape runs through. In
 * portrait the supply reel (album art hub) sits top right and the take-up reel lower left, cropped by
 * the screen edges and clear of the player's side buttons, and the tape runs over two rollers in the
 * open corner with a guide roller tensioning it between them; the whole-reels choices apply only in
 * landscape. In landscape the tape runs through a small transport below the reels, ending at the capstan
 * with its pinch roller. In both, one straight [run] passes the tape sensor and then the head, which a
 * foam pad in a magnetic shield presses the tape against.
 */
internal class ReelsGeometry(
    val size: Size,
    landscape: Boolean = false,
    maxBottom: Float? = null,
    wholeReels: Boolean = false,
    levelReels: Boolean = false,
) {
    val layout: ReelLayout = when {
        !landscape -> ReelLayout.PORTRAIT
        !wholeReels -> ReelLayout.CROPPED
        levelReels -> ReelLayout.LEVEL
        else -> ReelLayout.STAGGERED
    }
    val radius: Float
    val supply: Offset
    val takeUp: Offset
    val hubRadius: Float
    /** Which way the supply reel sits from the take-up reel: 1 to the right (portrait), -1 to the left. */
    val supplySide: Float
    /** True when the tape runs through the landscape transport (rollers, head and capstan). */
    val hasTransport: Boolean = layout != ReelLayout.PORTRAIT
    /** Portrait's guide roller, which presses the tape in between the two outer [rollers]. */
    val guide: Offset
    val guideRadius: Float
    /** The transport's guide rollers' radius. */
    val rollerRadius: Float
    val capstanRadius: Float
    val pinchRadius: Float
    /** What the head, pad, shield and sensor are measured in; smaller in portrait or compact stages. */
    val partUnit: Float
    /** The rollers where the tape turns: portrait's outer pair, or where it enters and leaves the level run. */
    val rollers: List<Offset>
    /** Where the tape passes between the capstan (on the reels' side) and the pinch roller. */
    val capstanGap: Offset?
    val capstan: Offset?
    val pinch: Offset?
    /** The straight run of tape the sensor and the head sit on. */
    val run: DeckRun
    /** Where the sensor and the head sit, as shares of [run]. */
    val sensorAlong: Float = if (hasTransport) 0.26f else 0.2f
    val headAlong: Float = 0.62f
    /** The stops on the tape's path, from the supply reel to the take-up reel. */
    val tapeNodes: List<TapeNode>

    init {
        val w = size.width.coerceAtLeast(0f)
        val h = size.height.coerceAtLeast(0f)
        val bottom = if (landscape) h
        else (maxBottom?.takeIf { it > 0f } ?: (h * 0.62f)).coerceAtMost(h)
        when (layout) {
            ReelLayout.LEVEL -> {
                // Side by side with a clear gap; the transport runs underneath them.
                val r = minOf(bottom * 0.33f, w * 0.195f).coerceAtLeast(0f)
                radius = r
                val y = bottom / 2f - r * 0.24f
                supply = Offset(w / 2f - r * 1.24f, y)
                takeUp = Offset(w / 2f + r * 1.24f, y)
            }
            ReelLayout.STAGGERED -> {
                // Whole, on a gentle diagonal like the cropped look, with room for the transport below
                // the supply reel.
                val r = minOf(bottom * 0.29f, w * 0.225f).coerceAtLeast(0f)
                radius = r
                supply = Offset(w / 2f - r, bottom / 2f - r * 0.65f)
                takeUp = Offset(w / 2f + r, bottom / 2f + r * 0.65f)
            }
            ReelLayout.CROPPED -> {
                // On a diagonal inside the stage: the supply reel off the top left corner, the take-up
                // reel off the bottom, and neither past the stage's right edge into the controls.
                val s = Offset(w * 0.18f, bottom * 0.30f)
                val t = Offset(w * 0.62f, bottom * 0.72f)
                radius = minOf((t - s).getDistance() / 2.04f, w - t.x - w * 0.02f).coerceAtLeast(0f)
                supply = s
                takeUp = t
            }
            ReelLayout.PORTRAIT -> {
                var r = minOf(w * 0.40f, bottom * 0.5f)
                var s: Offset
                var t: Offset
                while (true) {
                    s = Offset(w * 0.80f, r)
                    t = Offset(w * 0.18f, bottom - r)
                    if ((t - s).getDistance() >= r * 2.04f || r <= w * 0.18f) break
                    r *= 0.97f
                }
                radius = r.coerceAtLeast(0f)
                supply = s
                takeUp = t
            }
        }
        hubRadius = radius * REEL_HUB_FRACTION
        supplySide = if (supply.x > takeUp.x) 1f else -1f

        when (layout) {
            ReelLayout.PORTRAIT -> {
                partUnit = radius * 0.72f
                rollerRadius = radius * 0.06f
                guideRadius = radius * 0.055f
                capstanRadius = 0f
                pinchRadius = 0f
                guide = beside(0f, 0.78f)
                rollers = listOf(beside(-0.75f, 1.07f), beside(0.5f, 0.95f))
                capstanGap = null
                capstan = null
                pinch = null
                // Portrait: the tape crosses from the first roller's corner side to the guide's reel side.
                val d = guide - rollers[0]
                val len = d.getDistance().coerceAtLeast(1f)
                val u = d / len
                val corner = Offset(-u.y, u.x) * supplySide
                val lean = ((rollerRadius + guideRadius) / len).coerceIn(0f, 1f)
                val v = u * lean + corner * sqrt((1f - lean * lean).coerceAtLeast(0f))
                run = DeckRun(rollers[0] + v * rollerRadius, guide - v * guideRadius, -supplySide)
                tapeNodes = listOf(
                    TapeNode(rollers[0], rollerRadius),
                    TapeNode(guide, guideRadius),
                    TapeNode(rollers[1], rollerRadius),
                )
            }
            ReelLayout.LEVEL -> {
                partUnit = radius
                rollerRadius = radius * 0.06f
                guideRadius = radius * 0.055f
                capstanRadius = radius * 0.032f
                pinchRadius = radius * 0.075f
                guide = Offset.Zero
                val runY = supply.y + radius * 1.3f + rollerRadius
                rollers = listOf(Offset(supply.x, runY - rollerRadius), Offset(takeUp.x, runY - rollerRadius))
                val gap = Offset((supply.x + takeUp.x) / 2f + radius * 0.4f, runY)
                capstanGap = gap
                capstan = gap - Offset(0f, capstanRadius)
                pinch = gap + Offset(0f, pinchRadius)
                run = DeckRun(Offset(supply.x, runY), gap, 1f)
                tapeNodes = listOf(
                    TapeNode(rollers[0], rollerRadius),
                    TapeNode(gap, 0f),
                    TapeNode(rollers[1], rollerRadius),
                )
            }
            ReelLayout.STAGGERED -> {
                partUnit = radius
                rollerRadius = radius * 0.06f
                guideRadius = radius * 0.055f
                capstanRadius = radius * 0.032f
                pinchRadius = radius * 0.075f
                guide = Offset.Zero
                val cornerY = maxOf(takeUp.y, supply.y + radius * 1.2f + rollerRadius)
                val runY = cornerY + rollerRadius
                val firstRoller = Offset(supply.x - radius * 0.5f, cornerY)
                rollers = listOf(firstRoller)
                val gap = Offset(takeUp.x - radius * 1.12f, runY)
                capstanGap = gap
                capstan = gap - Offset(0f, capstanRadius)
                pinch = gap + Offset(0f, pinchRadius)
                run = DeckRun(firstRoller + Offset(0f, rollerRadius), gap, 1f)
                tapeNodes = listOf(TapeNode(firstRoller, rollerRadius), TapeNode(gap, 0f))
            }
            ReelLayout.CROPPED -> {
                // Keep the left roller inside x >= 0 on narrow 45%-width landscape stages (560-640dp DAPs/phones)
                // and scale the transport unit when the run between the left margin and take-up reel is compact.
                val leftRollerX = maxOf(supply.x - radius * 0.5f, radius * 0.08f)
                val capstanGapX = takeUp.x - radius * 1.12f
                val runLen = (capstanGapX - leftRollerX).coerceAtLeast(0f)
                val verticalSupplyRoom = (bottom - supply.y - radius).coerceAtLeast(0f) / 0.44f
                val verticalTakeUpRoom = (bottom - takeUp.y).coerceAtLeast(0f) / 0.22f
                val u = minOf(radius, runLen * 0.95f, verticalSupplyRoom, verticalTakeUpRoom).coerceAtLeast(0f)
                partUnit = u
                rollerRadius = u * 0.06f
                guideRadius = radius * 0.055f
                capstanRadius = u * 0.032f
                pinchRadius = u * 0.075f
                guide = Offset.Zero
                val cornerY = maxOf(takeUp.y, supply.y + radius + u * 0.22f)
                val runY = cornerY + rollerRadius
                val firstRoller = Offset(leftRollerX, cornerY)
                rollers = listOf(firstRoller)
                val gap = Offset(capstanGapX, runY)
                capstanGap = gap
                capstan = gap - Offset(0f, capstanRadius)
                pinch = gap + Offset(0f, pinchRadius)
                run = DeckRun(Offset(leftRollerX, runY), gap, 1f)
                tapeNodes = listOf(TapeNode(firstRoller, rollerRadius), TapeNode(gap, 0f))
            }
        }
    }

    /** A point [along] the line joining the reels and [out] from it toward the open corner, in radii from its middle. */
    private fun beside(along: Float, out: Float): Offset {
        val d = takeUp - supply
        val len = d.getDistance().coerceAtLeast(1f)
        return (supply + takeUp) / 2f + d * (along * radius / len) +
            Offset(-d.y / len, d.x / len) * (supplySide * out * radius)
    }

    /** About how much tape lies between the reels, in radii; used to turn the reels as it winds on or off. */
    val tapeLength: Float = (listOf(supply) + tapeNodes.map { it.center } + takeUp)
        .zipWithNext { a, b -> (b - a).getDistance() }.sum() / radius.coerceAtLeast(1f)

    /** About how far along the whole tape path the sensor sits (0 to 1), so it can tell when tape is there. */
    val sensorShare: Float = ((rollers[0] - supply).getDistance() + (run.to - run.from).getDistance() * sensorAlong) /
        (tapeLength * radius).coerceAtLeast(1f)

    fun supplyPack(progress: Float): Float = radius * reelPackFraction(progress)
    fun takeUpPack(progress: Float): Float = radius * reelPackFraction(1f - progress)

    // Landscape's reload travel: far enough that both reels clear the screen, not just the stage, which
    // the system bars can inset by up to about a fifth of its height.
    val exitTravel: Float get() = maxOf(supply.y, takeUp.y) + radius * 1.15f + size.height * 0.2f
    val entryTravel: Float get() = size.height * 1.2f - minOf(supply.y, takeUp.y) + radius * 1.15f

    /** The radius of the album cover on a reel in the [cover] style. */
    fun coverRadius(cover: ReelCover): Float =
        if (cover == ReelCover.CENTER) hubRadius else radius * WINDOW_OUTER_FRACTION

    /** Where the seek time is shown: on the supply reel's flange, just below the hub. */
    val timeAnchor: Offset get() = supply + Offset(0f, hubRadius * 1.42f)

    /** The reel whose turning ring [point] lands on, if any: the nearer one when [tolerance] takes in both. */
    fun reelAt(point: Offset, tolerance: Float): Offset? = if (radius <= 0f) null else listOf(supply, takeUp).filter {
        val d = (point - it).getDistance()
        d >= hubRadius * 0.9f && d <= radius + tolerance
    }.minByOrNull { (point - it).getDistance() }
}

/** Clockwise angle, in degrees, of [point] around [center]. */
internal fun angleAround(center: Offset, point: Offset): Float =
    atan2(point.y - center.y, point.x - center.x) * 180f / PI.toFloat()

/**
 * Where a line from [toward] touches the circle of [radius] around [center]. Of the two such points,
 * the one farther from [awayFrom] is used.
 */
internal fun tangentPoint(center: Offset, radius: Float, toward: Offset, awayFrom: Offset): Offset {
    val (p1, p2) = tangentPoints(center, radius, toward) ?: return toward
    return if ((p1 - awayFrom).getDistance() >= (p2 - awayFrom).getDistance()) p1 else p2
}

/** Both points where lines from [toward] touch the circle, or null when [toward] is inside it. */
private fun tangentPoints(center: Offset, radius: Float, toward: Offset): Pair<Offset, Offset>? {
    val d = toward - center
    val dist = d.getDistance()
    if (dist <= radius) return null
    val a = atan2(d.y, d.x)
    val b = acos((radius / dist).coerceIn(-1f, 1f))
    return Pair(
        center + Offset(cos(a + b) * radius, sin(a + b) * radius),
        center + Offset(cos(a - b) * radius, sin(a - b) * radius),
    )
}

/**
 * Where tape on a pack turning counter-clockwise (as both reels do while playing) meets it: where it
 * leaves for [other] when [leaving], or where it arrives from [other]. The tape therefore always moves
 * the same way as the reel's edge it is wound on.
 */
internal fun packTangent(center: Offset, radius: Float, other: Offset, leaving: Boolean): Offset {
    val (p1, p2) = tangentPoints(center, radius, other) ?: return other
    fun agrees(p: Offset): Boolean {
        val out = p - center
        val travel = if (leaving) other - p else p - other
        // The edge's counter-clockwise direction at p is (out.y, -out.x).
        return out.y * travel.x - out.x * travel.y > 0f
    }
    return if (agrees(p1)) p1 else p2
}

/**
 * Radius of the wound tape, as a share of the reel's radius, at [progress]. The tape's area changes
 * steadily, so a supply pack thins slowly at first and quickly near the end, like a real reel.
 */
internal fun reelPackFraction(progress: Float): Float {
    val p = progress.coerceIn(0f, 1f)
    val core2 = REEL_CORE_FRACTION * REEL_CORE_FRACTION
    val full2 = REEL_FULL_FRACTION * REEL_FULL_FRACTION
    return sqrt(core2 + (full2 - core2) * (1f - p))
}

/** How fast a reel with a pack of [packFraction] turns, relative to a full reel. */
internal fun reelSpinRatio(packFraction: Float): Float =
    REEL_FULL_FRACTION / packFraction.coerceIn(REEL_CORE_FRACTION, REEL_FULL_FRACTION)

/** Change in angle from [from] to [to] degrees, taking the short way round. */
internal fun shortestTurn(from: Float, to: Float): Float {
    var d = (to - from) % 360f
    if (d > 180f) d -= 360f
    if (d < -180f) d += 360f
    return d
}

/**
 * The rest of a song's tape being wound onto the take-up reel before its reels leave, [wound] (0 to 1) of
 * the way from [from], how far through the song it was. Layers of even thickness come off one per turn, so
 * how far each reel has turned follows from how much its pack has shrunk or grown.
 */
internal class WindOn(private val from: Float, wound: Float) {
    /** How far through the tape the reels are now. */
    val progress: Float = wound.coerceIn(0f, 1f).let { from + (1f - from) * it * it * (3f - 2f * it) }

    /** Degrees each reel has turned, both the way they play. */
    val supplyTurn: Float get() = turnBetween(reelPackFraction(progress), reelPackFraction(from))
    val takeUpTurn: Float get() = turnBetween(reelPackFraction(1f - from), reelPackFraction(1f - progress))

    /** The tape that has run through the deck, in reel radii. */
    val length: Float
        get() {
            val a = reelPackFraction(from)
            val b = reelPackFraction(progress)
            return (a * a - b * b) / (2f * PACK_PER_TURN) * 2f * PI.toFloat()
        }

    private fun turnBetween(small: Float, large: Float) = (large - small) / PACK_PER_TURN * 360f

    companion object {
        // A whole reel winds on in this many turns: few enough for the eye to follow them.
        private const val FULL_TURNS = 3f
        private const val PACK_PER_TURN = (REEL_FULL_FRACTION - REEL_CORE_FRACTION) / FULL_TURNS

        /** How long winding on takes from [from]: longer the more tape is left, and nothing at the song's end. */
        fun millis(from: Float): Float = (1f - from.coerceIn(0f, 1f)).let { if (it < 0.01f) 0f else 300f + 900f * it }
    }
}

/** Where each beat of the reload stands at [t] (0 to 1 across [RELOAD_MS]). */
internal class ReloadBeats(t: Float) {
    /** The old tape's tail running off the supply reel and onto the take-up reel: 0 still joined, 1 wound on. */
    val unthread: Float = easeInOut((t / 0.17f).coerceIn(0f, 1f))

    /** Old reels leaving the deck: 0 seated, 1 gone. */
    val out: Float = easeInOut(((t - 0.15f) / 0.25f).coerceIn(0f, 1f))

    /** New reels arriving and settling on the spindles: 0 away, 1 seated (overshoots a little). */
    val into: Float = easeOutBack(((t - 0.33f) / 0.31f).coerceIn(0f, 1f))

    /** The new tape's end being drawn from the supply reel along the rollers to the take-up reel: 0 to 1. */
    val thread: Float = easeInOut(((t - 0.59f) / 0.36f).coerceIn(0f, 1f))

    val oldVisible: Boolean get() = out < 1f
}

/**
 * Where a song change's reload begins, so that one interrupting another carries on from the frame on screen:
 * the clock [t], how much of the old tape (last seen at [windFrom]) is already [wound] on, and how far the
 * outgoing reels had got when they were themselves still arriving ([arrival], a reload time; 1 = fully seated).
 */
internal class ReloadStart(val t: Float, val windFrom: Float, val wound: Float, val arrival: Float) {
    private val arrived = ReloadBeats(arrival)

    /** Whether the outgoing reels were threaded; if not, their loose tape is drawn back onto the supply reel. */
    val threaded: Boolean get() = arrived.thread >= 1f

    /** How far from the deck the outgoing reels were when interrupted. */
    val away: Float = 1f - arrived.into

    /** How much of the tape path the outgoing tape still covers at [beats]. */
    fun threadLeft(beats: ReloadBeats): Float = arrived.thread * (1f - beats.unthread)

    /** The outgoing reel's place at [beats], going from where it was on its way in [from] to [to]. */
    fun place(from: Offset, to: Offset, beats: ReloadBeats): Offset = from * (away * (1f - beats.out)) + to * beats.out

    fun scale(beats: ReloadBeats): Float = (1f + 0.06f * away * (1f - beats.out)) * (1f - 0.08f * beats.out)

    /** How long the rest of the tape takes to wind on before the reels leave. */
    val windMillis: Float get() = if (threaded) WindOn.millis(windFrom) else 0f

    companion object {
        /** The start after a reload stopped at [interrupted] (null when the reels were seated at [progress]). */
        fun after(interrupted: ReloadStart?, progress: Float): ReloadStart = when {
            interrupted == null -> ReloadStart(0f, progress, 0f, 1f)
            // Its new reels had taken over, so they are the ones to leave, from wherever they are.
            interrupted.t >= CAPTION_SWAP -> ReloadStart(0f, progress, 0f, interrupted.t)
            // The old reels are still going: the newer song's reels simply follow them instead.
            else -> interrupted
        }
    }
}

// In portrait the reels leave and arrive past the screen's sides. In landscape the controls fill the
// right half, so the pair travels together: the old one up past the top, the new one up from below.

/** Where the outgoing supply reel leaves to. */
internal fun oldSupplyAway(g: ReelsGeometry) = if (g.hasTransport) Offset(0f, -g.exitTravel)
else Offset(g.supplySide * g.size.width * 0.30f, -g.size.width * 0.95f)

/** Where the outgoing take-up reel leaves to. */
internal fun oldTakeUpAway(g: ReelsGeometry) = if (g.hasTransport) Offset(0f, -g.exitTravel)
else Offset(-g.supplySide * g.size.width * 0.80f, -g.size.width * 0.20f)

/** Where a new supply reel arrives from. */
internal fun newSupplyAway(g: ReelsGeometry) = if (g.hasTransport) Offset(0f, g.entryTravel)
else Offset(g.supplySide * g.size.width * NEW_FROM_X, g.size.width * NEW_FROM_Y)

/** Where a new take-up reel arrives from. */
internal fun newTakeUpAway(g: ReelsGeometry) = if (g.hasTransport) Offset(0f, g.entryTravel)
else Offset(-g.supplySide * g.size.width * NEW_FROM_X, g.size.width * 0.12f)

private fun easeInOut(x: Float): Float = if (x < 0.5f) 4f * x * x * x else 1f - (-2f * x + 2f).let { it * it * it } / 2f

private fun easeOutBack(x: Float): Float {
    if (x <= 0f) return 0f
    val c1 = 0.6f
    val c3 = c1 + 1f
    val y = x - 1f
    return 1f + c3 * y * y * y + c1 * y * y
}

/**
 * Keeps the player's background, its ink and the song title in step with the Tape Deck reload: the old song's colour
 * and title stay while the old reels are on the deck (including while the new song loads), the title
 * fades as those reels leave, and the new colour and title come in as the new reels slide in.
 */
internal object TapeDeckReloadBackdrop {
    private var lastTone: Color = Color.Unspecified
    private var fromTone: Color = Color.Unspecified
    private var lastTargetTone: Color = Color.Unspecified
    private var heldAccent: Color = Color.Unspecified
    private var active = false
    private var activeToken: Long = 0L
    private var activeKey by mutableStateOf<String?>(null)
    private var blend by mutableFloatStateOf(1f)
    private var cachedHeldTone: Color = Color.Unspecified
    private var cachedHeldBrush: Brush? = null

    /** How far the running reload has got (0 to 1); -1 when none is playing. */
    private var reloadT by mutableFloatStateOf(-1f)

    /** True once the running reload has passed the point where the new song's title takes over. */
    private var captionSwapped by mutableStateOf(false)

    /** Opacity the held title starts the reload from: below 1 when it was still fading in. */
    private var captionFrom by mutableFloatStateOf(1f)

    /** Opacity of the held title between an interrupted reload and the one replacing it. */
    private var captionRest by mutableFloatStateOf(1f)

    /** How far the new reels had arrived when the running reload took over, so its blend starts from 0. */
    private var blendFrom = 0f

    /** The song whose reels are seated on the deck; only its colour and title are held for the next reload. */
    var seatedKey by mutableStateOf<String?>(null)
        private set
    private var seatedSong by mutableStateOf<Song?>(null)

    /** Current reel pairs on screen. With none (the portrait queue covers them) nothing is held back. */
    private var reelsInView by mutableIntStateOf(0)

    fun reelsShown() { reelsInView++ }
    fun reelsHidden() { reelsInView = (reelsInView - 1).coerceAtLeast(0) }
    fun hasVisibleReels(): Boolean = reelsInView > 0

    /** True when the title and colour for [key] have no reload to wait for. */
    private fun settled(key: String): Boolean {
        if (reelsInView <= 0 || seatedSong == null) return true
        if (active && key == activeKey) return false
        return key == seatedKey
    }

    /** Records [song] (keyed [key]) as the one whose reels now sit on the deck. */
    fun seat(key: String, song: Song) {
        if (seatedKey != key) seatedKey = key
        if (seatedSong != song) seatedSong = song
        if (!active) captionRest = 1f
    }

    /** True once the running reload shows [key]'s own title; a song that interrupts it has yet to get there. */
    private fun swappedTo(key: String): Boolean = captionSwapped && (activeKey == null || activeKey == key)

    /** True while the title on screen is still the previous song's, not that of the current song [key]. */
    fun captionHeld(key: String, tapeDeck: Boolean): Boolean = tapeDeck && !settled(key) && !swappedTo(key)

    /** The background colour on screen now. */
    internal fun displayedTone(): Color = when {
        active && fromTone != Color.Unspecified && lastTargetTone != Color.Unspecified ->
            lerp(fromTone, lastTargetTone, blend.coerceIn(0f, 1f))
        active && fromTone != Color.Unspecified -> fromTone
        else -> lastTone
    }

    private fun displayedCaption(): Float {
        val t = reloadT
        return when {
            t < 0f -> captionRest
            t < CAPTION_SWAP -> captionFrom * (1f - ReloadBeats(t).out)
            else -> ((t - CAPTION_SWAP) / CAPTION_FADE_IN).coerceIn(0f, 1f)
        }
    }

    /** Starts the reload for [forKey] at [from], above 0 when it carries on one that was interrupted. */
    fun begin(forKey: String? = null, from: Float = 0f): Long {
        val token = ++activeToken
        val currentDisplayed = displayedTone()
        // Carrying on, the title keeps fading as it was; otherwise it leaves from the opacity it has now.
        if (from <= 0f) captionFrom = displayedCaption()
        activeKey = forKey
        reloadT = from
        captionSwapped = false
        blendFrom = if (from <= 0f) 0f else ReloadBeats(from).into.coerceIn(0f, 0.99f)
        if (currentDisplayed != Color.Unspecified) {
            fromTone = currentDisplayed
            lastTone = currentDisplayed
            active = true
            blend = 0f
        }
        return token
    }

    fun update(t: Float, into: Float, token: Long = activeToken) {
        if (token != activeToken) return
        reloadT = t
        if (t >= CAPTION_SWAP && !captionSwapped) captionSwapped = true
        if (active) blend = ((into - blendFrom) / (1f - blendFrom)).coerceIn(0f, 1f)
    }

    /** Stops a reload part way, keeping the colour and title opacity on screen for whatever follows. */
    fun cancel(token: Long) {
        if (token != activeToken) return
        lastTone = displayedTone()
        captionRest = displayedCaption()
        active = false
        activeKey = null
        blend = 1f
        reloadT = -1f
        captionSwapped = false
    }

    fun end(token: Long = activeToken) {
        if (token != activeToken) return
        if (active && lastTargetTone != Color.Unspecified) lastTone = lastTargetTone
        active = false
        activeKey = null
        blend = 1f
        reloadT = -1f
        captionSwapped = false
        captionFrom = 1f
        captionRest = 1f
    }

    /** The song whose title and artist to show for [current]: the seated one until the reload swaps them. */
    fun captionSong(current: Song, tapeDeck: Boolean): Song {
        if (!tapeDeck) return current
        val held = seatedSong ?: return current
        if (settled(current.swipeIdentity) || swappedTo(current.swipeIdentity)) return current
        return held
    }

    /**
     * Opacity of the line under the title (the lyrics preview), which always belongs to the current
     * song [key]: hidden while the seated song's title is still held, so the two never mismatch.
     */
    fun lineAlpha(key: String, tapeDeck: Boolean): Float =
        if (captionHeld(key, tapeDeck)) 0f else 1f

    /**
     * Opacity of the title for [key] (the current song): the held title fades as the old reels leave,
     * and the new one fades in as the new reels arrive.
     */
    fun captionAlpha(key: String, tapeDeck: Boolean): Float =
        if (!tapeDeck || settled(key)) 1f else displayedCaption()

    /**
     * The colour of the buttons and text for [target], the ink of song [key]: the seated song's is held
     * until the title swaps, when nothing is left on the deck to mismatch.
     */
    fun accent(target: Color, key: String, tapeDeck: Boolean): Color {
        if (captionHeld(key, tapeDeck) && heldAccent != Color.Unspecified) return heldAccent
        heldAccent = target
        return target
    }

    private fun heldBrush(tone: Color, build: (Color) -> Brush): Brush {
        val existing = cachedHeldBrush
        if (existing != null && cachedHeldTone == tone) return existing
        return build(tone).also {
            cachedHeldTone = tone
            cachedHeldBrush = it
        }
    }

    /** Notes [tone], the colour of the current song [key], as what the background is heading for or resting at. */
    internal fun aim(tone: Color, key: String) {
        if (!active || activeKey == null || key == activeKey) lastTargetTone = tone
        if (!active && (settled(key) || lastTone == Color.Unspecified)) lastTone = tone
    }

    /**
     * Draws the background for [tone] (the colour of song [key]), held at the outgoing song's colour
     * until the new song's reels arrive.
     */
    fun DrawScope.draw(tone: Color, key: String, currentBrush: Brush? = null, brush: (Color) -> Brush) {
        val b = blend
        aim(tone, key)
        if (!active) {
            if (settled(key) || lastTone == tone) {
                drawRect(currentBrush ?: heldBrush(tone, brush))
            } else {
                // The song changed but its reels are not on the deck yet: keep the old colour.
                drawRect(heldBrush(lastTone, brush))
            }
            return
        }
        drawRect(heldBrush(fromTone, brush))
        if (b <= 0f) return
        if (activeKey == null || key == activeKey) drawRect(currentBrush ?: brush(tone), alpha = b)
        // The song has just changed again: stay with the running reload's colour until it is replaced.
        else if (lastTargetTone != Color.Unspecified) drawRect(brush(lastTargetTone), alpha = b)
    }

    internal fun trimMemory() {
        cachedHeldBrush = null
        cachedHeldTone = Color.Unspecified
    }
}

/**
 * The like state to show beside the title: the titled song's own until the title swaps, so the heart
 * never describes a song other than the one named next to it.
 */
@Composable
internal fun rememberTitledLike(liked: Boolean, key: String, tapeDeck: Boolean): Boolean {
    val titled = remember { mutableStateOf(liked) }
    if (TapeDeckReloadBackdrop.captionHeld(key, tapeDeck)) return titled.value
    SideEffect { titled.value = liked }
    return liked
}

/**
 * What of a landscape stage of [size] its reels may draw on: up to the controls on one side, but past the
 * other three edges, since the stage stops at the system bars and camera cutout and the screen does not.
 */
internal fun landscapeReelBounds(size: Size, controlsOnLeft: Boolean): Rect = Rect(
    left = if (controlsOnLeft) 0f else -size.width,
    top = -size.height,
    right = if (controlsOnLeft) size.width * 2f else size.width,
    bottom = size.height * 2f,
)

/** Clips the landscape reels to [landscapeReelBounds], so the screen's own edges are what crop them. */
@Composable
internal fun Modifier.clipLandscapeReels(): Modifier {
    val controlsOnLeft = LocalLayoutDirection.current == LayoutDirection.Rtl
    return drawWithContent {
        val bounds = landscapeReelBounds(size, controlsOnLeft)
        clipRect(bounds.left, bounds.top, bounds.right, bounds.bottom) { this@drawWithContent.drawContent() }
    }
}

/** The reel set last seen playing, so the next reload can lift it off the deck looking just as it did. */
private object TapeDeckMemory {
    var artwork: Any? = null
    var palette: Color = Color.Unspecified
    var reels: ReelState? = null

    /** The reload playing now, or the one a song change cut short; null once reels are seated. */
    var running: ReloadStart? = null

    fun hold(artwork: Any?, palette: Color, reels: ReelState) {
        this.artwork = artwork
        this.palette = palette
        this.reels = reels
    }

    fun seat(artwork: Any?, palette: Color, reels: ReelState) {
        hold(artwork, palette, reels)
        running = null
    }
}

private class ReelState {
    var supplyAngle by mutableFloatStateOf(0f)
    var takeUpAngle by mutableFloatStateOf(0f)

    /** How far through the song the reels were last drawn seated. */
    var progress = 1f

    /** How much tape has run through the deck, in reel radii; moves the tape's glints and turns the rollers. */
    var travel by mutableFloatStateOf(0f)
}

private val tapeDark = Color(0xFF17100B)
private val metalLight = Color(0xFFE9EBEF)
private val metalMid = Color(0xFFA9AEB6)
private val metalDark = Color(0xFF5E636B)

/** The colours one look of reel is drawn in. */
internal class ReelColors(
    val light: Color,
    val mid: Color,
    val dark: Color,
    val tapeMid: Color,
    val tapeEdge: Color,
    /** The tape where light catches it: the loose strand and the edges of its wound layers. */
    val tapeLight: Color,
    /** How strongly the brushed grain shows: chrome high, smoked plastic low. */
    val grain: Float,
    /** How much of a cover filling the reel hides the finish under it: the rest shows through, as on printed metal. */
    val coverInk: Float,
)

/** [tint] as bright as [finish]: a metal or plastic dyed that colour keeps its own highlights and shadows. */
internal fun dyed(finish: Color, tint: Color): Color {
    fun Color.brightness() = 0.299f * red + 0.587f * green + 0.114f * blue
    val k = finish.brightness() / tint.brightness().coerceAtLeast(0.05f)
    return Color(
        (tint.red * k).coerceIn(0f, 1f), (tint.green * k).coerceIn(0f, 1f), (tint.blue * k).coerceIn(0f, 1f), finish.alpha,
    )
}

/** The colours for [appearance], tinted by the album's [palette] when it asks for that. */
internal fun reelColors(appearance: TapeDeckAppearance, palette: Color): ReelColors {
    val (light, mid, dark) = when (appearance.finish) {
        ReelFinish.ALUMINUM -> Triple(metalLight, metalMid, metalDark)
        ReelFinish.BLACK -> Triple(Color(0xFF6A6E75), Color(0xFF2C2E33), Color(0xFF0F1012))
        ReelFinish.GOLD -> Triple(Color(0xFFF6E7B8), Color(0xFFC9A45C), Color(0xFF6B5126))
        ReelFinish.CHROME -> Triple(Color(0xFFFFFFFF), Color(0xFFC4C9D1), Color(0xFF34383F))
        ReelFinish.SMOKED -> Triple(Color(0x99C9CED6), Color(0x80687079), Color(0xB3181A1E))
    }
    val tint = when (appearance.colorMode) {
        ReelColorMode.NATURAL -> null
        ReelColorMode.ALBUM -> palette.takeUnless { it == Color.Unspecified }
        ReelColorMode.CUSTOM -> Color(appearance.customColor)
    }
    fun tinted(c: Color, amount: Float) = when {
        tint == null -> c
        appearance.colorMode == ReelColorMode.ALBUM -> lerp(c, dyed(c, tint), amount + 0.2f)
        else -> lerp(c, tint.copy(alpha = c.alpha), amount)
    }
    val (tapeMid, tapeEdge) = when (appearance.tape) {
        TapeColor.BROWN -> Color(0xFF3A2619) to tapeDark
        TapeColor.BLACK -> Color(0xFF26262A) to Color(0xFF09090B)
    }
    return ReelColors(
        light = tinted(light, 0.30f),
        mid = tinted(mid, 0.50f),
        dark = tinted(dark, 0.45f),
        tapeMid = tapeMid,
        tapeEdge = tapeEdge,
        tapeLight = if (appearance.tape == TapeColor.BLACK) Color(0xFF6C6D76) else Color(0xFF8F6646),
        grain = when (appearance.finish) {
            ReelFinish.CHROME -> 1.25f
            ReelFinish.SMOKED -> 0.6f
            else -> 1f
        },
        coverInk = when (appearance.finish) {
            ReelFinish.ALUMINUM -> 0.80f
            ReelFinish.BLACK -> 0.56f
            ReelFinish.GOLD -> 0.74f
            ReelFinish.CHROME -> 0.76f
            ReelFinish.SMOKED -> 0.58f
        },
    )
}

/** A reel's flange: a disc with three cut-out windows between [inner] and [outer]. */
private fun flangePath(center: Offset, radius: Float, inner: Float, outer: Float): Path {
    val disc = Path().apply { addOval(Rect(center, radius)) }
    return Path.combine(PathOperation.Difference, disc, flangeWindows(center, inner, outer, 84f))
}

private fun flangeWindows(center: Offset, inner: Float, outer: Float, sweep: Float): Path {
    val windows = Path()
    for (i in 0 until 3) {
        val start = i * 120f - 90f - sweep / 2f
        windows.arcTo(Rect(center, outer), start, sweep, forceMoveTo = true)
        windows.arcTo(Rect(center, inner), start + sweep, -sweep, forceMoveTo = false)
        windows.close()
    }
    return windows
}

// The wound tape's picture: its size in pixels.
private const val WOUND_PX = 1024

/**
 * A full pack of wound tape, painted once and then only turned and cropped, so its many layers cost
 * nothing per frame. The layers sit at fixed distances from the core: as a reel empties its outer ones
 * come off, rather than the pack shrinking. Uneven light along each layer, a few pale joins and faint
 * streaks across them make its turning visible.
 */
private fun woundTape(colors: ReelColors): ImageBitmap {
    val image = ImageBitmap(WOUND_PX, WOUND_PX)
    val half = WOUND_PX / 2f
    val c = Offset(half, half)
    val core = half * REEL_CORE_FRACTION
    val layer = half * TAPE_THICKNESS
    val random = Random(11)
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(image), Size(WOUND_PX.toFloat(), WOUND_PX.toFloat())) {
        drawCircle(colors.tapeMid, half, c)
        fun arc(radius: Float, start: Float, sweep: Float, color: Color, width: Float) = drawArc(
            color, start, sweep, false, c - Offset(radius, radius), Size(radius * 2f, radius * 2f), style = Stroke(width),
        )
        // A few layers past full, so the pack's edge is never cut short.
        for (i in 0 until WOUND_LAYERS + 4) {
            val at = core + (i + 0.5f) * layer
            val tone = random.nextFloat()
            drawCircle(lerp(colors.tapeEdge, colors.tapeLight, 0.28f + 0.45f * tone), at, c, style = Stroke(layer))
            repeat(3) {
                val light = random.nextFloat() < 0.55f
                arc(
                    at, random.nextFloat() * 360f, 35f + random.nextFloat() * 75f,
                    if (light) colors.tapeLight.copy(alpha = 0.30f) else colors.tapeEdge.copy(alpha = 0.38f), layer,
                )
            }
            if (i % 9 == 4) arc(at, random.nextFloat() * 360f, 16f, lerp(colors.tapeLight, Color.White, 0.35f).copy(alpha = 0.7f), layer * 0.7f)
        }
        for (i in 0 until 5) {
            drawArc(
                colors.tapeLight.copy(alpha = 0.10f), i * 72f + random.nextFloat() * 40f, 9f + random.nextFloat() * 8f, true,
                Offset.Zero, size,
            )
        }
        // The gap between one turn of the tape and the next is a single spiral, as on a real reel.
        val spiral = Path()
        val steps = (WOUND_LAYERS + 4) * 72
        for (i in 0..steps) {
            val a = -i * 5f / DEGREES
            val radius = core + i / 72f * layer
            val x = half + cos(a) * radius
            val y = half + sin(a) * radius
            if (i == 0) spiral.moveTo(x, y) else spiral.lineTo(x, y)
        }
        drawPath(spiral, Color.Black.copy(alpha = 0.55f), style = Stroke(layer * 0.28f))
    }
    return image
}

/** Everything one reel needs to draw, built once per size and colour; [wound] is the picture from [woundTape]. */
private class ReelArt(center: Offset, val radius: Float, val colors: ReelColors, density: Float, wound: ImageBitmap?) {
    val c = center
    private val safeR = radius.coerceAtLeast(1f)
    private val safeHub = (safeR * REEL_HUB_FRACTION).coerceAtLeast(1f)
    val flange = if (radius <= 0f) Path() else flangePath(center, radius, radius * WINDOW_INNER_FRACTION, radius * WINDOW_OUTER_FRACTION)
    val windows = if (radius <= 0f) Path() else Path.combine(PathOperation.Difference, Path().apply { addOval(Rect(center, radius)) }, flange)
    val brushed = colors.let { k ->
        val hi = lerp(k.mid, k.light, k.grain.coerceAtMost(1f))
        val lo = lerp(k.mid, k.dark, (k.grain * 0.9f).coerceAtMost(1f))
        Brush.sweepGradient(
            0f to k.mid, 0.08f to hi, 0.18f to lo,
            0.32f to k.mid, 0.46f to hi, 0.58f to lo,
            0.70f to k.mid, 0.83f to hi, 0.93f to lo,
            1f to k.mid,
            center = center,
        )
    }
    val dome = Brush.radialGradient(
        0f to Color.White.copy(alpha = 0.18f), 0.6f to Color.Transparent,
        center = center + Offset(-safeR * 0.35f, -safeR * 0.45f), radius = (safeR * 1.3f).coerceAtLeast(1f),
    )
    val tapeSheen = Brush.sweepGradient(
        0f to Color.Transparent, 0.10f to Color(0x40FFE2C4), 0.17f to Color.Transparent,
        0.55f to Color.Transparent, 0.62f to Color(0x2EFFE2C4), 0.69f to Color.Transparent,
        1f to Color.Transparent,
        center = center,
    )
    val tape = if (wound == null) SolidColor(colors.tapeMid) else ShaderBrush(ImageShader(wound))
    val shadow = Brush.radialGradient(
        0.80f to Color.Black.copy(alpha = 0.55f), 1f to Color.Transparent,
        center = center + Offset(0f, safeR * 0.04f), radius = (safeR * 1.10f).coerceAtLeast(1f),
    )
    val hubRing = Brush.sweepGradient(
        0f to colors.mid.copy(alpha = 1f), 0.15f to colors.light.copy(alpha = 1f), 0.35f to colors.dark.copy(alpha = 1f),
        0.6f to colors.light.copy(alpha = 1f), 0.85f to colors.dark.copy(alpha = 1f), 1f to colors.mid.copy(alpha = 1f),
        center = center,
    )
    val hubGloss = Brush.linearGradient(
        0f to Color.White.copy(alpha = 0.22f), 0.45f to Color.Transparent,
        start = center + Offset(-safeHub, -safeHub), end = center + Offset(safeHub, safeHub),
    )
    val spindleBrush = Brush.radialGradient(
        0f to metalLight, 0.7f to metalMid, 1f to metalDark,
        center = center + Offset(-safeHub * 0.04f, -safeHub * 0.04f), radius = (safeHub * 0.2f).coerceAtLeast(1f),
    )
    // The finish's own highlights and shadows, where [brushed] has them, to fall across a cover as well.
    val coverLight = colors.let { k ->
        val hi = k.light.copy(alpha = 0.34f * k.grain)
        val lo = k.dark.copy(alpha = 0.46f * k.grain)
        val none = k.mid.copy(alpha = 0f)
        Brush.sweepGradient(
            0f to none, 0.08f to hi, 0.18f to lo,
            0.32f to none, 0.46f to hi, 0.58f to lo,
            0.70f to none, 0.83f to hi, 0.93f to lo,
            1f to none,
            center = center,
        )
    }
    // The fine rings a lathe leaves, running on from the cover into the rim.
    val turned = Brush.radialGradient(
        *Array(TURNED_RINGS * 2) { i ->
            val strength = (0.05f + 0.05f * ((i * 7) % 5) / 4f) * colors.grain
            i / (TURNED_RINGS * 2f - 1f) to (if (i % 2 == 0) Color.White else Color.Black).copy(alpha = strength)
        },
        center = center, radius = safeR,
    )
    val coverGloss = Brush.linearGradient(
        0f to Color.White.copy(alpha = 0.20f), 0.42f to Color.Transparent, 0.72f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.22f),
        start = center - Offset(safeR, safeR) * 0.7f, end = center + Offset(safeR, safeR) * 0.7f,
    )
    val ring = 0.6f * density
    val rim = 1.2f * density
}

/**
 * Draws a reel up to its wound tape of radius [pack]: what lies behind the loose tape joining it. Tape
 * winds [onto] the take-up reel in the opposite sense to the way it comes off the supply reel, so there
 * the picture is mirrored and its layers are seen growing outward instead of coming off.
 */
private fun DrawScope.drawReelBase(art: ReelArt, pack: Float, angle: Float, onto: Boolean) {
    val c = art.c
    val r = art.radius
    if (r <= 0f || pack <= 0f) return
    drawCircle(art.shadow, r * 1.10f, c + Offset(0f, r * 0.04f))
    drawCircle(Color(0xFF0B0B0D), r, c)
    // The pack throws a soft shadow on the reel's back, so it reads as a thick roll.
    drawCircle(Color.Black.copy(alpha = 0.6f), pack + art.rim * 2f, c + Offset(0f, art.rim))
    val half = WOUND_PX / 2f
    withTransform({
        translate(c.x, c.y)
        rotate(angle, Offset.Zero)
        scale(r / half, if (onto) -r / half else r / half, Offset.Zero)
        translate(-half, -half)
    }) { drawCircle(art.tape, pack * half / r, Offset(half, half)) }
    // The light stays put while the tape turns under it.
    drawCircle(art.tapeSheen, pack, c)
    // The outermost turn, in the loose tape's own colour and thickness: the loose tape is its other end.
    val tape = r * TAPE_THICKNESS
    drawCircle(Color.Black.copy(alpha = 0.45f), pack - tape / 2f, c, style = Stroke(tape * 1.5f))
    drawCircle(art.colors.tapeLight, pack - tape / 2f, c, style = Stroke(tape))
}

/**
 * Draws the front of a reel, over its tape: the turning flange, its edge and a bare hub when [blankHub]. A
 * full [cover] lies on a solid flange without windows, so no tape shows through it.
 */
private fun DrawScope.drawReelFront(art: ReelArt, angle: Float, blankHub: Boolean, cover: ReelCover = ReelCover.CENTER) {
    val c = art.c
    val r = art.radius
    if (r <= 0f) return
    val hub = r * REEL_HUB_FRACTION
    if (cover == ReelCover.FULL) {
        drawCircle(Color(0xFF0B0B0D), r, c)
        drawCircle(art.brushed, r, c)
        drawCircle(art.dome, r, c)
    } else rotate(angle, c) {
        clipPath(art.flange) {
            rotate(-angle, c) {
                drawCircle(art.brushed, r, c)
                drawCircle(art.dome, r, c)
            }
        }
        drawPath(art.windows, Color.White.copy(alpha = 0.22f), style = Stroke(art.rim))
    }
    drawCircle(Color.White.copy(alpha = 0.35f), r - art.rim / 2f, c, style = Stroke(art.rim))
    drawCircle(Color.Black.copy(alpha = 0.35f), r * 0.985f, c, style = Stroke(art.rim))
    if (blankHub) {
        // A reel without a cover: a plain brushed hub with a darker centre.
        drawCircle(art.brushed, hub, c)
        drawCircle(Color.Black.copy(alpha = 0.35f), hub * 0.62f, c)
    }
}

/** The last wound-tape picture made, shared by every reel on screen and freed once none uses it. */
private object WoundTapeCache {
    private var key: Color? = null
    private var image = WeakReference<ImageBitmap>(null)

    @Synchronized
    fun ready(colors: ReelColors): ImageBitmap? = image.get()?.takeIf { key == colors.tapeMid }

    @Synchronized
    fun get(colors: ReelColors): ImageBitmap =
        ready(colors) ?: woundTape(colors).also { key = colors.tapeMid; image = WeakReference(it) }

    @Synchronized
    fun clear() {
        key = null
        image = WeakReference(null)
    }
}

internal fun trimTapeDeckCaches() {
    WoundTapeCache.clear()
    TapeDeckReloadBackdrop.trimMemory()
    if (!TapeDeckReloadBackdrop.hasVisibleReels()) TapeDeckMemory.artwork = null
}

/** The wound-tape picture for [colors], painted off the main thread; null for the moment before it is ready. */
@Composable
private fun rememberWoundTape(colors: ReelColors): ImageBitmap? {
    val image = remember(colors.tapeMid) { mutableStateOf(WoundTapeCache.ready(colors)) }
    LaunchedEffect(image) {
        if (image.value == null) image.value = withContext(Dispatchers.Default) { WoundTapeCache.get(colors) }
    }
    return image.value
}

/** A small still reel in [appearance], for the appearance page's finish tiles. */
@Composable
internal fun ReelFinishSwatch(appearance: TapeDeckAppearance, palette: Color, modifier: Modifier) {
    val density = LocalDensity.current
    val colors = remember(appearance, palette) { reelColors(appearance, palette) }
    val wound = rememberWoundTape(colors)
    Box(modifier.drawWithCache {
        val r = size.minDimension / 2f
        val art = ReelArt(Offset(size.width / 2f, size.height / 2f), r, colors, density.density, wound)
        onDrawBehind {
            if (r <= 0f) return@onDrawBehind
            drawReelBase(art, r * 0.62f, 0f, onto = false)
            drawReelFront(art, 0f, blankHub = true)
        }
    })
}

/** The metal ring and turning spindle over a hub (drawn above the album art on the supply reel). */
private fun DrawScope.drawHubFittings(art: ReelArt, angle: Float, cover: ReelCover) {
    if (art.radius <= 0f) return
    if (cover != ReelCover.CENTER) {
        drawCoverFinish(art, angle, cover)
        drawSpindle(art, angle)
        return
    }
    val c = art.c
    val hub = art.radius * REEL_HUB_FRACTION
    drawCircle(art.hubGloss, hub, c)
    drawCircle(art.hubRing, hub * 1.03f, c, style = Stroke(hub * 0.09f))
    drawSpindle(art, angle)
}

/**
 * The finish over a cover that fills a reel, so the two read as one piece: its light, which stays put as the
 * cover turns, its grain, and the machined edges of the windows. All of it runs on over the rim.
 */
private fun DrawScope.drawCoverFinish(art: ReelArt, angle: Float, cover: ReelCover) {
    val c = art.c
    val r = art.radius
    fun finish() {
        drawCircle(art.coverLight, r, c)
        drawCircle(art.turned, r, c)
        drawCircle(art.coverGloss, r, c)
    }
    if (cover == ReelCover.FULL) finish() else rotate(angle, c) {
        clipPath(art.flange) { rotate(-angle, c) { finish() } }
        drawPath(art.windows, art.colors.dark.copy(alpha = 0.5f), style = Stroke(art.rim * 1.6f))
        drawPath(art.windows, art.colors.light.copy(alpha = 0.45f), style = Stroke(art.rim * 0.7f))
    }
}

/** The turning spindle at the middle of a reel. */
private fun DrawScope.drawSpindle(art: ReelArt, angle: Float) {
    val c = art.c
    val hub = art.radius * REEL_HUB_FRACTION
    if (hub <= 0f) return
    drawCircle(Color.Black.copy(alpha = 0.5f), hub * 0.2f, c)
    drawCircle(art.spindleBrush, hub * 0.17f, c)
    rotate(angle, c) {
        for (i in 0 until 3) {
            rotate(i * 120f, c) {
                drawLine(metalDark, c, c + Offset(0f, -hub * 0.17f), strokeWidth = hub * 0.05f, cap = StrokeCap.Round)
            }
        }
    }
    drawCircle(Color(0xFF111215), hub * 0.05f, c)
}

// Just short of a full turn, which an arc would treat as none at all.
private const val WRAP_DEGREES = 359f

/** Cached brushes, paths, and scratch buffers for the fixed deck parts and tape strip at one size. */
private class RollerArt(val center: Offset, val radius: Float) {
    val brush: Brush = Brush.radialGradient(
        0f to metalLight, 0.6f to metalMid, 1f to metalDark,
        center = center + Offset(-radius * 0.3f, -radius * 0.3f),
        radius = (radius * 1.2f).coerceAtLeast(1f),
    )
}

private class DeckArt(val g: ReelsGeometry) {
    private val u = g.partUnit.coerceAtLeast(1f)
    val headSteel: Brush = Brush.horizontalGradient(
        0f to metalMid, 0.35f to metalLight, 0.7f to metalMid, 1f to metalDark,
        startX = -0.17f * u, endX = 0.17f * u,
    )
    val shade: Brush = SolidColor(Color.Black.copy(alpha = 0.4f))
    val shieldPlate: Brush = Brush.verticalGradient(
        0f to Color(0xFF17181B), 1f to Color(0xFF2A2C31),
        startY = 0f, endY = (0.12f * u).coerceAtLeast(1f),
    )
    val foamPad: Brush = Brush.verticalGradient(
        0f to Color(0xFFE9DDBF), 1f to Color(0xFFB9A67F),
        startY = 0f, endY = (0.07f * u).coerceAtLeast(1f),
    )
    val headCan: Brush = Brush.verticalGradient(
        0f to metalMid, 0.6f to metalDark, 1f to Color(0xFF26272B),
        startY = -0.17f * u, endY = -0.02f * u,
    )
    val headFace: Brush = Brush.horizontalGradient(
        0f to metalMid, 0.5f to Color.White, 1f to metalMid,
        startX = -0.1f * u, endX = 0.1f * u,
    )
    val spring: Path = Path().apply {
        moveTo(-0.145f * u, 0.095f * u)
        quadraticTo(0f, 0.055f * u, 0.145f * u, 0.095f * u)
    }
    val springStroke: Stroke = Stroke(0.016f * u, cap = StrokeCap.Round)

    val sensorBody: Brush = Brush.verticalGradient(
        0f to Color(0xFF45474E), 1f to Color(0xFF17181B),
        startY = -0.14f * u, endY = 0.09f * u,
    )
    val sensorLamp: Offset = Offset(0f, -0.095f * u)
    val sensorGlow: Brush = Brush.radialGradient(
        0f to Color(0x9959F08A), 1f to Color.Transparent,
        center = sensorLamp, radius = (0.07f * u).coerceAtLeast(1f),
    )

    val rollers: List<RollerArt> = g.rollers.map { RollerArt(it, g.rollerRadius) }
    val guide: RollerArt? = if (!g.hasTransport) RollerArt(g.guide, g.guideRadius) else null
    val pinchRubber: Brush? = g.pinch?.let { p ->
        val r = g.pinchRadius
        Brush.radialGradient(
            0f to Color(0xFF3A3B40), 0.7f to Color(0xFF18181B), 1f to Color(0xFF0B0B0D),
            center = p + Offset(-r * 0.3f, -r * 0.3f), radius = (r * 1.2f).coerceAtLeast(1f),
        )
    }
    val pinchHub: RollerArt? = g.pinch?.let { RollerArt(it, g.pinchRadius * 0.38f) }
    val capstan: RollerArt? = g.capstan?.let { RollerArt(it, g.capstanRadius) }

    val wholeTapePath: Path = Path()
    val segmentTapePath: Path = Path()
    val tapeMeasure: PathMeasure = PathMeasure()
    val tapeWidth: Float = g.radius * TAPE_THICKNESS
    val tapeShadowStroke: Stroke = Stroke(tapeWidth * 1.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val tapeMainStroke: Stroke = Stroke(tapeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val glint: Float = g.radius * 0.22f
    val gap: Float = g.radius * 0.33f
    private val dashIntervals: FloatArray = floatArrayOf(glint.coerceAtLeast(1f), gap.coerceAtLeast(1f))
    private val glintStrokes = arrayOfNulls<Stroke>(64)

    fun glintStroke(phase: Float): Stroke {
        val slot = ((phase / (glint + gap) * glintStrokes.size).toInt()).coerceIn(0, glintStrokes.lastIndex)
        glintStrokes[slot]?.let { return it }
        return Stroke(
            tapeWidth * 0.4f,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
            pathEffect = PathEffect.dashPathEffect(dashIntervals, (slot + 0.5f) * (glint + gap) / glintStrokes.size),
        ).also {
            glintStrokes[slot] = it
        }
    }
}

/**
 * Populates [out] with the seated tape as one unbroken line: the outermost turn of the supply pack,
 * over the deck's rollers (and through the landscape transport), and on round the outermost turn of
 * the take-up pack.
 */
private fun fillTapePath(out: Path, g: ReelsGeometry, supplyPack: Float, takeUpPack: Float) {
    out.reset()
    val nodes = g.tapeNodes
    val start = packTangent(g.supply, supplyPack, nodes.first().center, leaving = true)
    val end = packTangent(g.takeUp, takeUpPack, nodes.last().center, leaving = false)
    out.arcTo(Rect(g.supply, supplyPack), angleAround(g.supply, start) + WRAP_DEGREES, -WRAP_DEGREES, forceMoveTo = true)
    out.lineTo(start.x, start.y)
    var previous = start
    for (i in nodes.indices) {
        val node = nodes[i]
        val next = nodes.getOrNull(i + 1)?.center ?: end
        val c = node.center
        if (node.radius < 0.5f) {
            out.lineTo(c.x, c.y)
            previous = c
            continue
        }
        // Wrap the outside of the roller: the side away from the corner the tape turns through.
        val toPrevious = (previous - c).let { it / it.getDistance().coerceAtLeast(0.001f) }
        val toNext = (next - c).let { it / it.getDistance().coerceAtLeast(0.001f) }
        val inside = c + (toPrevious + toNext) * (g.radius * 4f)
        val entry = tangentPoint(c, node.radius, previous, inside)
        val exit = tangentPoint(c, node.radius, next, inside)
        out.lineTo(entry.x, entry.y)
        val from = angleAround(c, entry)
        out.arcTo(Rect(c, node.radius), from, shortestTurn(from, angleAround(c, exit)), false)
        previous = exit
    }
    out.lineTo(end.x, end.y)
    out.arcTo(Rect(g.takeUp, takeUpPack), angleAround(g.takeUp, end), -WRAP_DEGREES, forceMoveTo = false)
}

/**
 * Draws the tape between [from] and [to] (shares of the way from the supply reel to the take-up reel), so
 * it can be drawn off one reel and onto the other; its turns round the packs go with whichever end is
 * still joined. [travel] is how far it has run, in reel radii: soft glints on the tape move with it.
 */
private fun DrawScope.drawTape(
    deck: DeckArt,
    supplyPack: Float,
    takeUpPack: Float,
    from: Float,
    to: Float,
    travel: Float,
    colors: ReelColors,
) {
    val g = deck.g
    if (g.radius <= 1f || to - from <= 0.001f) return
    val width = deck.tapeWidth
    val supplyTurn = (supplyPack - width / 2f).coerceAtLeast(0.5f)
    val takeUpTurn = (takeUpPack - width / 2f).coerceAtLeast(0.5f)
    fillTapePath(deck.wholeTapePath, g, supplyTurn, takeUpTurn)
    val path: Path
    val startAt: Float
    if (from <= 0f && to >= 1f) {
        path = deck.wholeTapePath
        startAt = 0f
    } else {
        val measure = deck.tapeMeasure
        measure.setPath(deck.wholeTapePath, false)
        val supplyWrap = supplyTurn * WRAP_DEGREES / DEGREES
        val between = (measure.length - supplyWrap - takeUpTurn * WRAP_DEGREES / DEGREES).coerceAtLeast(0f)
        startAt = if (from <= 0f) 0f else supplyWrap + between * from
        val endAt = if (to >= 1f) measure.length else supplyWrap + between * to
        deck.segmentTapePath.reset()
        measure.getSegment(startAt, endAt.coerceAtLeast(startAt), deck.segmentTapePath, true)
        path = deck.segmentTapePath
    }
    drawPath(path, Color.Black.copy(alpha = 0.45f), style = deck.tapeShadowStroke)
    drawPath(path, colors.tapeLight, style = deck.tapeMainStroke)
    val period = deck.glint + deck.gap
    if (period > 0.5f && deck.glint >= 1f && deck.gap >= 1f) {
        val phase = (startAt - travel * g.radius).mod(period)
        drawPath(path, Color(0x66FFE2C4), style = deck.glintStroke(phase))
    }
}

/** A polished steel roller turned by [angle] degrees, with a dark axle and three marks. */
private fun DrawScope.drawSteelRoller(roller: RollerArt, angle: Float = 0f) {
    val c = roller.center
    val r = roller.radius
    if (r <= 0f) return
    drawCircle(Color.Black.copy(alpha = 0.4f), r * 1.25f, c + Offset(0f, r * 0.3f))
    drawCircle(roller.brush, r, c)
    for (i in 0 until 3) {
        val a = (angle + i * 120f) / DEGREES
        drawCircle(metalDark, r * 0.13f, c + Offset(cos(a), sin(a)) * (r * 0.64f))
    }
    drawCircle(Color(0xFF1A1B1F), r * 0.3f, c)
}

/** Draws [block] with the tape running left to right through the origin at [along] the run, the pad side down. */
private inline fun DrawScope.onRun(g: ReelsGeometry, along: Float, crossinline block: DrawScope.() -> Unit) {
    val run = g.run
    val at = run.at(along)
    withTransform({
        translate(at.x, at.y)
        rotate(angleAround(run.from, run.to), Offset.Zero)
        scale(1f, run.padSide, Offset.Zero)
    }) { block() }
}

/**
 * The tape head with, across the tape from it, the foam pad that presses the tape on: a pale felt block on
 * a bronze leaf spring, inside the magnetic shield's bent metal plate.
 */
private fun DrawScope.drawHeadAndPad(deck: DeckArt) {
    val u = deck.g.partUnit
    if (u <= 0f) return
    fun box(l: Float, t: Float, w: Float, h: Float, brush: Brush, corner: Float) =
        drawRoundRect(brush, Offset(l * u, t * u), Size(w * u, h * u), CornerRadius(corner * u))

    // The shield: a plate along the back with an arm up each side of the pad.
    box(-0.175f, 0.03f, 0.35f, 0.115f, deck.shade, 0.02f)
    box(-0.17f, 0.035f, 0.34f, 0.09f, deck.shieldPlate, 0.015f)
    box(-0.17f, 0.105f, 0.34f, 0.025f, deck.headSteel, 0.01f)
    box(-0.17f, 0.03f, 0.022f, 0.1f, deck.headSteel, 0.008f)
    box(0.148f, 0.03f, 0.022f, 0.1f, deck.headSteel, 0.008f)

    // The leaf spring, bowed toward the tape under the pad.
    drawPath(deck.spring, Color(0xFFC98B4A), style = deck.springStroke)

    // The foam pad, with its open pores.
    box(-0.075f, 0f, 0.15f, 0.07f, deck.foamPad, 0.014f)
    for (i in 0 until 12) {
        val x = -0.062f + (i % 6) * 0.025f + (i / 6) * 0.008f
        val y = 0.03f + (i / 6) * 0.02f + (i % 2) * 0.006f
        drawCircle(Color(0xFF8C7A56).copy(alpha = 0.75f), 0.0055f * u, Offset(x * u, y * u))
    }

    // The head: its can, polished face, and the gap that reads the tape.
    box(-0.135f, -0.165f, 0.27f, 0.17f, deck.shade, 0.03f)
    box(-0.13f, -0.17f, 0.26f, 0.15f, deck.headCan, 0.025f)
    box(-0.1f, -0.055f, 0.2f, 0.055f, deck.headFace, 0.02f)
    drawLine(Color(0xFF1A1B1F), Offset(0f, -0.055f * u), Offset.Zero, strokeWidth = (0.01f * u).coerceAtLeast(1f))
    drawCircle(metalLight, 0.016f * u, Offset(-0.085f * u, -0.125f * u))
    drawCircle(Color(0xFF3A3C42), 0.007f * u, Offset(-0.085f * u, -0.125f * u))
    drawCircle(metalLight, 0.016f * u, Offset(0.085f * u, -0.125f * u))
    drawCircle(Color(0xFF3A3C42), 0.007f * u, Offset(0.085f * u, -0.125f * u))
}

/** The optical tape sensor: a dark fork round the tape, its lamp on one side and its eye on the other. */
private fun DrawScope.drawTapeSensor(deck: DeckArt, tape: Boolean) {
    val u = deck.g.partUnit
    if (u <= 0f) return
    val w = 0.13f * u
    val corner = CornerRadius(0.018f * u)
    drawRoundRect(Color.Black.copy(alpha = 0.4f), Offset(-w * 0.54f, -0.135f * u), Size(w * 1.08f, 0.235f * u), corner)
    drawRoundRect(deck.sensorBody, Offset(-w / 2f, -0.14f * u), Size(w, 0.11f * u), corner)
    drawRoundRect(deck.sensorBody, Offset(-w / 2f, 0.03f * u), Size(w, 0.06f * u), corner)
    // The beam's lens on each side of the tape.
    drawCircle(Color(0xFF7A2B2B), 0.014f * u, Offset(0f, -0.036f * u))
    drawCircle(Color(0xFF7A2B2B), 0.014f * u, Offset(0f, 0.036f * u))
    if (tape) drawCircle(deck.sensorGlow, 0.07f * u, deck.sensorLamp)
    drawCircle(if (tape) Color(0xFF7CF7A3) else Color(0xFF2B4A35), 0.02f * u, deck.sensorLamp)
}

/**
 * The deck's fixed parts, which stay put while reels come and go: portrait's three rollers, or the
 * landscape transport's guide rollers, capstan and rubber pinch roller, and on both the sensor, head, foam
 * pad and magnetic shield. The rollers turn with the tape that has run over them ([travel], in reel
 * radii), and the sensor's light is on while there is tape in it ([tapeInSensor]).
 */
private fun DrawScope.drawDeck(deck: DeckArt, travel: Float, tapeInSensor: Boolean) {
    val g = deck.g
    if (g.radius <= 1f) return
    fun turned(r: Float) = (travel * g.radius / r.coerceAtLeast(0.5f) * DEGREES) % 360f
    onRun(g, g.headAlong) { drawHeadAndPad(deck) }
    onRun(g, g.sensorAlong) { drawTapeSensor(deck, tapeInSensor) }
    val rollerAngle = -turned(g.rollerRadius)
    for (i in deck.rollers.indices) drawSteelRoller(deck.rollers[i], rollerAngle)
    if (!g.hasTransport) {
        // The tape runs over its other side, so it turns the other way.
        deck.guide?.let { drawSteelRoller(it, turned(g.guideRadius)) }
        return
    }
    val pinchCenter = g.pinch
    val pinchRubber = deck.pinchRubber
    val pinchHub = deck.pinchHub
    if (pinchCenter != null && pinchRubber != null && pinchHub != null && g.pinchRadius > 0f) {
        val r = g.pinchRadius
        drawCircle(Color.Black.copy(alpha = 0.4f), r * 1.15f, pinchCenter + Offset(0f, r * 0.25f))
        drawCircle(pinchRubber, r, pinchCenter)
        drawSteelRoller(pinchHub, turned(r))
    }
    deck.capstan?.let { drawSteelRoller(it) }
}

/** How far a reel of [radius] turns, in degrees, rolling along [travel]. */
private fun rollDegrees(travel: Offset, radius: Float): Float =
    (travel.x - travel.y * 0.35f) / radius.coerceAtLeast(1f) * DEGREES

/** How far the seated reels still have to turn, in degrees, while [length] radii of tape wind on or off a [pack]. */
private fun windDegrees(g: ReelsGeometry, length: Float, pack: Float): Float =
    length * g.radius / pack.coerceAtLeast(1f) * DEGREES

/** The outgoing supply reel's angle at [beats]: spun by the tape's tail running off, then rolling away. */
private fun oldSupplyAngle(g: ReelsGeometry, beats: ReloadBeats, old: ReelState, wind: WindOn, start: ReloadStart): Float {
    val rolled = rollDegrees(oldSupplyAway(g), g.radius) * beats.out
    if (start.threaded) {
        return old.supplyAngle - wind.supplyTurn - windDegrees(g, g.tapeLength * beats.unthread, g.supplyPack(1f)) + rolled
    }
    // Interrupted on its way in: from the angle it had there, taking its loose tape back.
    return old.supplyAngle + windDegrees(g, g.tapeLength * (1f - start.threadLeft(beats)), g.supplyPack(wind.progress)) +
        rollDegrees(newSupplyAway(g), g.radius) * start.away + rolled
}

/** The outgoing take-up reel's angle at [beats]: winding the tail on, then rolling away. */
private fun oldTakeUpAngle(g: ReelsGeometry, beats: ReloadBeats, old: ReelState, wind: WindOn, start: ReloadStart): Float {
    val rolled = rollDegrees(oldTakeUpAway(g), g.radius) * beats.out
    if (start.threaded) {
        return old.takeUpAngle - wind.takeUpTurn - windDegrees(g, g.tapeLength * beats.unthread, g.takeUpPack(1f)) + rolled
    }
    return old.takeUpAngle + rollDegrees(newTakeUpAway(g), g.radius) * start.away + rolled
}

/** Extra turn of the incoming supply reel at [beats]: rolling in, then paying out the tape as it is threaded. */
private fun newSupplyTurn(g: ReelsGeometry, beats: ReloadBeats, progress: Float): Float =
    windDegrees(g, g.tapeLength * (1f - beats.thread), g.supplyPack(progress)) + rollDegrees(newSupplyAway(g), g.radius) * (1f - beats.into)

/** A cover cut to a reel's flange: the disc inside the rim, less the windows. It turns with its reel. */
private object FlangeCoverShape : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val r = size.minDimension / 2f
        if (r <= 0f) return Outline.Rectangle(Rect.Zero)
        val full = r / WINDOW_OUTER_FRACTION
        // The windows reach a little past the disc, so no sliver of cover is left along the rim.
        return Outline.Generic(flangePath(Offset(r, r), r, full * WINDOW_INNER_FRACTION, r * 1.01f))
    }
}

/**
 * Whether the deck in [layout] is turning. A record keeps going round under a lifted arm for as long as play is
 * pressed ([wantsPlayback]); tape only moves while it is being heard ([isPlaying]), so the reels stop for
 * buffering and once the last song has ended.
 */
internal fun deckTurns(layout: NowPlayingLayout, wantsPlayback: Boolean, isPlaying: Boolean): Boolean =
    if (layout == NowPlayingLayout.TAPE_DECK) isPlaying else wantsPlayback

/** Whether [layout] is showing a cover that fills its reels, rather than just the middle of one. */
internal fun fillsReels(layout: NowPlayingLayout): Boolean =
    layout == NowPlayingLayout.TAPE_DECK && PlayerSettings.tapeDeckAppearance.value.cover != ReelCover.CENTER

/**
 * How far open the player is when a reel-filling cover flying between it and the mini player lands on its
 * reel. Further open than this the cover does not leave the reel, so pulling the player down a little
 * moves the whole deck as one.
 */
internal const val REEL_COVER_LANDS = 0.6f

/** The flying cover fades in over the reel it is about to leave: the player is see-through by then, and it is not. */
internal fun flyingReelCoverAlpha(openFraction: Float): Float =
    ((0.8f - openFraction) / (0.8f - REEL_COVER_LANDS)).coerceIn(0f, 1f)

/** How open the flying cover's holes are: fully as it leaves the reel, closed soon after. */
internal fun flyingReelCoverHoles(landed: Float): Float = ((landed - 0.65f) / 0.35f).coerceIn(0f, 1f)

/**
 * The shape of a reel-filling cover on its way to the mini player, [landed] of the way back to its reel. It
 * leaves cut like the cover on the reel, with holes for the windows and the spindle, and closes to a plain cover.
 */
internal fun flyingReelCover(landed: Float, miniCorner: Dp): Shape =
    FlyingReelCoverShape(landed, miniCorner, PlayerSettings.tapeDeckAppearance.value.cover)

/** Lets what lies under this show through it, [ink] (0 to 1) covering it, and fades it out toward its round edge. */
private fun Modifier.printed(ink: Float): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithCache {
        val r = (size.minDimension / 2f).coerceAtLeast(1f)
        val mask = Brush.radialGradient(
            0f to Color.Black.copy(alpha = ink), 0.84f to Color.Black.copy(alpha = ink),
            0.93f to Color.Black.copy(alpha = ink * 0.6f), 1f to Color.Transparent,
            center = Offset(size.width / 2f, size.height / 2f), radius = r,
        )
        onDrawWithContent {
            if (size.minDimension <= 0f) return@onDrawWithContent
            drawContent()
            drawRect(mask, blendMode = BlendMode.DstIn)
        }
    }

private data class FlyingReelCoverShape(val landed: Float, val miniCorner: Dp, val cover: ReelCover) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val r = size.minDimension / 2f
        if (r <= 0f) return Outline.Rectangle(Rect.Zero)
        val corner = with(density) { miniCorner.toPx() }.let { it + (r - it) * landed }
        val whole = RoundRect(Rect(Offset.Zero, size), CornerRadius(corner))
        val holes = flyingReelCoverHoles(landed)
        if (holes <= 0f) return Outline.Rounded(whole)
        val c = Offset(size.width / 2f, size.height / 2f)
        val full = r / WINDOW_OUTER_FRACTION
        val cut = Path().apply { addOval(Rect(c, full * REEL_HUB_FRACTION * 0.2f * holes)) }
        if (cover == ReelCover.WHOLE_REEL) cut.addPath(flangeWindows(c, full * WINDOW_INNER_FRACTION, r * 1.01f, 84f * holes))
        return Outline.Generic(Path.combine(PathOperation.Difference, Path().apply { addRoundRect(whole) }, cut))
    }
}

/**
 * An album cover of [radius] on the reel at [center], cut to suit [cover] and moved with its reel by [place].
 * One that fills the reel is printed into it: [ink] deep, and fading into the rim.
 */
@Composable
private fun ReelCoverArt(
    artwork: Any?,
    center: Offset,
    radius: Float,
    cover: ReelCover,
    ink: Float,
    modifier: Modifier = Modifier,
    place: GraphicsLayerScope.() -> Unit,
) {
    with(LocalDensity.current) {
        Box(
            Modifier
                .absoluteOffset(x = (center.x - radius).toDp(), y = (center.y - radius).toDp())
                .wrapContentSize(AbsoluteAlignment.TopLeft, unbounded = true)
                .requiredSize((radius * 2f).toDp())
                .then(modifier)
                .graphicsLayer(place)
                .clip(if (cover == ReelCover.WHOLE_REEL) FlangeCoverShape else CircleShape)
                .then(if (cover == ReelCover.CENTER) Modifier else Modifier.printed(ink)),
        ) {
            LayoutArtwork(artwork, Modifier.fillMaxSize())
        }
    }
}

/**
 * The Tape Deck layout's pair of tape reels, drawn in place of [VinylDisc] with the same contract:
 * [spin] turns them, [coastOnPause] lets them run down on pause, and [labelPlacement] reports the
 * album-art hub for the player's cover moves. When [current] turns true during a track change
 * ([dropElevation] raised), the rest of the old tape winds on and runs off, its reels leave, the new ones go on, and their tape is threaded over the rollers.
 */
@Composable
internal fun TapeDeck(
    song: Song,
    artwork: Any?,
    trackKey: String,
    palette: Color,
    spin: Boolean,
    shown: () -> Float,
    seeking: () -> Boolean,
    modifier: Modifier,
    labelPlacement: ((LayoutCoordinates, () -> Float) -> Unit)?,
    coastOnPause: Boolean,
    coverAlpha: () -> Float,
    mountTopInset: Int,
    maxDiscBottom: Float?,
    landscape: Boolean,
    dropElevation: () -> Float,
    wholeTape: Boolean,
    current: Boolean,
    /** A look to show instead of the saved one (the appearance editor's preview or TV). */
    appearance: TapeDeckAppearance? = null,
    /** Whole reels instead of the saved "Show whole reels" choice (the appearance editor's preview or TV). */
    wholeOverride: Boolean? = null,
    /** Level reels instead of the saved "Reels level" choice (TV). */
    levelOverride: Boolean? = null,
    /** Explicitly enable/disable live reload memory (defaults to `current && appearance == null`). */
    activeDeckOverride: Boolean? = null,
) {
    val savedLook by PlayerSettings.tapeDeckAppearance.collectAsStateWithLifecycle()
    val savedWhole by PlayerSettings.tapeDeckWholeReels.collectAsStateWithLifecycle()
    val savedLevel by PlayerSettings.tapeDeckReelsLevel.collectAsStateWithLifecycle()
    val reduceAnimation by PlayerSettings.reduceAnimation.collectAsStateWithLifecycle()
    val look = appearance ?: savedLook
    val whole = wholeOverride ?: savedWhole
    val level = levelOverride ?: savedLevel
    val foreground = com.music.bitchord.ui.rememberIsForeground()
    val activeDeck = activeDeckOverride ?: (current && appearance == null)
    val reels = remember(trackKey) { ReelState() }
    val previousArtwork = remember(trackKey, activeDeck) { TapeDeckMemory.artwork }
    val cover = look.cover
    val previousPalette = remember(trackKey, activeDeck) { TapeDeckMemory.palette }
    val previousReels = remember(trackKey, activeDeck) { TapeDeckMemory.reels ?: ReelState() }
    val start = remember(trackKey, activeDeck) { ReloadStart.after(TapeDeckMemory.running, previousReels.progress) }
    // 1 while a reload is still to play, running down to 0 as it plays; 0 when the reels are seated.
    // Decided again when this pair becomes the current one, so it never shows seated before its reload.
    val reload = remember(trackKey, activeDeck) {
        val starting = activeDeck && !reduceAnimation && foreground && dropElevation() > 0.3f
        Animatable(if (starting) 1f - start.t else 0f)
    }
    val spinRate = remember(trackKey) { Animatable(if (spin && reload.value <= 0f) 1f else 0f) }
    // How much of the old song's remaining tape has been wound on, which happens before the reload's beats.
    val windOn = remember(trackKey, activeDeck) { mutableFloatStateOf(start.wound) }
    var reloadedKey by remember { mutableStateOf<String?>(null) }
    val latestSeeking by rememberUpdatedState(seeking)
    val latestShown by rememberUpdatedState(shown)
    val latestElevation by rememberUpdatedState(dropElevation)
    val latestArtwork by rememberUpdatedState(artwork)
    val latestPalette by rememberUpdatedState(palette)
    val latestSong by rememberUpdatedState(song)
    val scrubbing by remember { derivedStateOf { latestSeeking() } }
    LaunchedEffect(activeDeck, trackKey, foreground, reduceAnimation) {
        if (!activeDeck) {
            // Skipped away from but still mounted: coming straight back is a change of song like any other.
            reloadedKey = null
            reload.snapTo(0f)
            return@LaunchedEffect
        }
        if (reduceAnimation || !foreground) {
            if (reload.value > 0f) reload.snapTo(0f)
            reloadedKey = trackKey
            TapeDeckMemory.seat(latestArtwork, latestPalette, reels)
            TapeDeckReloadBackdrop.seat(trackKey, latestSong)
            return@LaunchedEffect
        }
        if (reloadedKey != trackKey && (reload.value > 0f || latestElevation() > 0.3f)) {
            reloadedKey = trackKey
            val token = TapeDeckReloadBackdrop.begin(trackKey, start.t)
            var finished = false
            fun record(t: Float) {
                TapeDeckMemory.running = ReloadStart(t, start.windFrom, windOn.floatValue, start.arrival)
            }
            try {
                windOn.floatValue = start.wound
                reload.snapTo(1f - start.t)
                var promoted = false
                // A song change can stall the first frames while the new track loads; start the clock
                // once frames flow again, bounded to at most 6 frames / 180 ms so <20fps devices never hang.
                var last = withFrameNanos { it }
                val settleDeadlineNs = last + 180_000_000L
                var smooth = 0
                var waited = 0
                while (smooth < 2 && waited < 6 && last < settleDeadlineNs) {
                    val now = withFrameNanos { it }
                    smooth = if (now - last < 50_000_000L) smooth + 1 else 0
                    last = now
                    waited++
                }
                // Step the reload frame by frame with a cap on each step, so a stalled frame slows it
                // down rather than skipping a beat (such as the old reels lifting off) entirely.
                var t = start.t
                var previous = withFrameNanos { it }
                val windMs = start.windMillis
                while (windMs > 0f && windOn.floatValue < 1f) {
                    val now = withFrameNanos { it }
                    val stepMs = ((now - previous) / 1_000_000f).coerceIn(0f, MAX_RELOAD_STEP_MS)
                    previous = now
                    windOn.floatValue = (windOn.floatValue + stepMs / windMs).coerceAtMost(1f)
                    record(t)
                }
                if (start.threaded) windOn.floatValue = 1f
                while (t < 1f) {
                    val now = withFrameNanos { it }
                    val stepMs = ((now - previous) / 1_000_000f).coerceIn(0f, MAX_RELOAD_STEP_MS)
                    previous = now
                    t = (t + stepMs / RELOAD_MS).coerceAtMost(1f)
                    reload.snapTo(1f - t)
                    val beats = ReloadBeats(t)
                    TapeDeckReloadBackdrop.update(t, beats.into, token)
                    if (!promoted && t >= CAPTION_SWAP) {
                        // Old reels have left and the new title is now on screen: promote this song
                        // so a rapid skip during the second half of the reload never flashes back.
                        promoted = true
                        reels.progress = latestShown()
                        TapeDeckMemory.hold(latestArtwork, latestPalette, reels)
                        TapeDeckReloadBackdrop.seat(trackKey, latestSong)
                    }
                    record(t)
                }
                TapeDeckMemory.running = null
                // Seat the new song before the reload ends, so its title shows without a frame of the old one.
                TapeDeckReloadBackdrop.seat(trackKey, latestSong)
                finished = true
            } finally {
                if (finished) TapeDeckReloadBackdrop.end(token) else TapeDeckReloadBackdrop.cancel(token)
            }
        } else {
            reloadedKey = trackKey
            // Nothing to play, so never leave the reels waiting part way through a reload.
            if (reload.value > 0f) reload.snapTo(0f)
        }
    }
    DisposableEffect(activeDeck) {
        if (activeDeck) TapeDeckReloadBackdrop.reelsShown()
        onDispose { if (activeDeck) TapeDeckReloadBackdrop.reelsHidden() }
    }
    val seated by remember(reload) { derivedStateOf { reload.value <= 0f } }
    if (activeDeck && seated) SideEffect {
        TapeDeckMemory.seat(artwork, palette, reels)
        TapeDeckReloadBackdrop.seat(trackKey, song)
    }
    LaunchedEffect(spin, coastOnPause, foreground, trackKey, seated) {
        when {
            !seated -> spinRate.snapTo(0f)
            spin && foreground -> spinRate.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
            spin -> spinRate.snapTo(1f)
            foreground && coastOnPause -> spinRate.animateTo(0f, tween(900, easing = FastOutSlowInEasing))
            else -> spinRate.snapTo(0f)
        }
    }
    LaunchedEffect(spin, coastOnPause, scrubbing, foreground, trackKey) {
        if (!foreground || (!spin && !coastOnPause && !scrubbing)) return@LaunchedEffect
        var previousFrame = withInfiniteAnimationFrameNanos { it }
        var previousShown = latestShown()
        while (spin || scrubbing || spinRate.value > 0f) {
            val frame = withInfiniteAnimationFrameNanos { it }
            val seconds = ((frame - previousFrame) / 1_000_000_000f).coerceIn(0f, 0.05f)
            previousFrame = frame
            val progress = latestShown()
            val base = REEL_BASE_DEG_PER_SEC * spinRate.value * seconds
            // While seeking by hand the reels follow the finger exactly.
            val scrub = (progress - previousShown) * 360f / REEL_SEEK_PER_TURN
            previousShown = progress
            val supplyTurn = if (scrubbing) scrub else base * reelSpinRatio(reelPackFraction(progress))
            val takeUpTurn = if (scrubbing) scrub else base * reelSpinRatio(reelPackFraction(1f - progress))
            // Both reels turn counter-clockwise going forward, the way the tape is wound.
            reels.supplyAngle = (reels.supplyAngle - supplyTurn) % 360f
            reels.takeUpAngle = (reels.takeUpAngle - takeUpTurn) % 360f
            reels.travel += (if (scrubbing) scrub * 0.7f else base * REEL_FULL_FRACTION) / DEGREES
        }
    }

    val colors = remember(look, palette) { reelColors(look, palette) }
    val oldColors = remember(look, previousPalette) { reelColors(look, previousPalette) }
    val wound = rememberWoundTape(colors)
    val density = LocalDensity.current
    val artAngle = remember(reels) { { reels.supplyAngle } }

    val showOutgoingArt by remember(reload, previousArtwork) {
        derivedStateOf { previousArtwork != null && reload.value > 0f && ReloadBeats(1f - reload.value).oldVisible }
    }

    BoxWithConstraints(modifier, contentAlignment = AbsoluteAlignment.TopLeft) {
        val geometry = with(density) {
            ReelsGeometry(Size(maxWidth.toPx(), maxHeight.toPx()), landscape, maxDiscBottom, whole, level)
        }
        Box(Modifier.fillMaxSize().drawWithCache {
            val g = ReelsGeometry(size, landscape, maxDiscBottom, whole, level)
            val deck = DeckArt(g)
            val supplyArt = ReelArt(g.supply, g.radius, colors, density.density, wound)
            val takeUpArt = ReelArt(g.takeUp, g.radius, colors, density.density, wound)
            val oldSupplyArt = ReelArt(g.supply, g.radius, oldColors, density.density, wound)
            val oldTakeUpArt = ReelArt(g.takeUp, g.radius, oldColors, density.density, wound)
            val oldSupplyAway = oldSupplyAway(g)
            val oldTakeUpAway = oldTakeUpAway(g)
            val supplyAway = newSupplyAway(g)
            val takeUpAway = newTakeUpAway(g)
            onDrawBehind {
                if (g.radius <= 1f) return@onDrawBehind
                val beats = ReloadBeats(1f - reload.value)
                val progress = shown()
                val reloading = reload.value > 0f
                if (activeDeck && !reloading) reels.progress = progress
                // While threading, the tape moves by however much has been drawn off or onto a reel.
                val threadLeft = if (start.threaded) 1f else start.threadLeft(beats)
                val threaded = g.tapeLength * when {
                    !reloading -> 0f
                    beats.into > 0f -> beats.thread - 1f
                    start.threaded -> beats.unthread
                    else -> threadLeft - 1f
                }
                val wind = WindOn(start.windFrom, windOn.floatValue)
                val travel = reels.travel + threaded + if (reloading && beats.into <= 0f) wind.length else 0f
                val tapeInSensor = when {
                    !reloading -> true
                    beats.into > 0f -> beats.thread > g.sensorShare
                    start.threaded -> beats.unthread < g.sensorShare
                    else -> threadLeft > g.sensorShare
                }
                drawDeck(deck, travel, tapeInSensor)
                if (reloading && beats.oldVisible) {
                    // The old song's reels, from how they were last seen: the rest of the tape winds on, then they leave.
                    val shrink = start.scale(beats)
                    val supplyAt = start.place(supplyAway, oldSupplyAway, beats)
                    val takeUpAt = start.place(takeUpAway, oldTakeUpAway, beats)
                    // Each reel is drawn in two halves with the loose tape between them, so the tape is seen
                    // joining the pack inside the reel instead of stopping at its rim.
                    fun supplyMoved(block: DrawScope.() -> Unit) = withTransform({
                        translate(supplyAt.x, supplyAt.y)
                        scale(shrink, shrink, g.supply)
                    }) { block() }
                    fun takeUpMoved(block: DrawScope.() -> Unit) = withTransform({
                        translate(takeUpAt.x, takeUpAt.y)
                        scale(shrink, shrink, g.takeUp)
                    }) { block() }
                    val supplyPack = g.supplyPack(wind.progress) * if (start.threaded) 1f - BARE_REEL * beats.unthread else 1f
                    val takeUpPack = g.takeUpPack(wind.progress) * (1f - BARE_REEL * (1f - threadLeft))
                    val supplyAngle = oldSupplyAngle(g, beats, previousReels, wind, start)
                    val takeUpAngle = oldTakeUpAngle(g, beats, previousReels, wind, start)
                    supplyMoved { drawReelBase(oldSupplyArt, supplyPack, supplyAngle, onto = false) }
                    takeUpMoved { drawReelBase(oldTakeUpArt, takeUpPack, takeUpAngle, onto = true) }
                    drawTape(deck, supplyPack, takeUpPack, if (start.threaded) beats.unthread else 0f, threadLeft, travel, oldColors)
                    supplyMoved { drawReelFront(oldSupplyArt, supplyAngle, blankHub = previousArtwork == null, cover) }
                    takeUpMoved { drawReelFront(oldTakeUpArt, takeUpAngle, blankHub = cover == ReelCover.CENTER || previousArtwork == null, cover) }
                }
                if (!reloading || beats.into > 0f) {
                    // The new pair lands first; its tape is then drawn along the rollers to the take-up reel.
                    val away = if (reloading) 1f - beats.into else 0f
                    val s = 1f + 0.06f * away
                    fun supplyMoved(block: DrawScope.() -> Unit) = withTransform({
                        translate(supplyAway.x * away, supplyAway.y * away)
                        scale(s, s, g.supply)
                    }) { block() }
                    fun takeUpMoved(block: DrawScope.() -> Unit) = withTransform({
                        translate(takeUpAway.x * away, takeUpAway.y * away)
                        scale(s, s, g.takeUp)
                    }) { block() }
                    val supplyAngle = reels.supplyAngle + if (reloading) newSupplyTurn(g, beats, progress) else 0f
                    // Bare until the tape reaches it.
                    val takeUpPack = g.takeUpPack(progress) * if (reloading) 1f - BARE_REEL * (1f - beats.thread) else 1f
                    val takeUpAngle = reels.takeUpAngle + rollDegrees(takeUpAway, g.radius) * away
                    takeUpMoved { drawReelBase(takeUpArt, takeUpPack, takeUpAngle, onto = true) }
                    supplyMoved { drawReelBase(supplyArt, g.supplyPack(progress), supplyAngle, onto = false) }
                    drawTape(deck, g.supplyPack(progress), takeUpPack, 0f, if (reloading) beats.thread else 1f, travel, colors)
                    takeUpMoved { drawReelFront(takeUpArt, takeUpAngle, blankHub = cover == ReelCover.CENTER, cover) }
                    supplyMoved { drawReelFront(supplyArt, supplyAngle, blankHub = false, cover) }
                }
            }
        })
        val coverRadius = geometry.coverRadius(cover)
        if (showOutgoingArt) {
            // The outgoing reels' album art, lifting off with its reels.
            fun GraphicsLayerScope.leave(from: Offset, away: Offset, angle: (ReloadBeats) -> Float) {
                val beats = ReloadBeats(1f - reload.value)
                val at = start.place(from, away, beats)
                translationX = at.x
                translationY = at.y
                scaleX = start.scale(beats)
                scaleY = start.scale(beats)
                rotationZ = angle(beats)
            }
            ReelCoverArt(previousArtwork, geometry.supply, coverRadius, cover, oldColors.coverInk) {
                leave(newSupplyAway(geometry), oldSupplyAway(geometry)) { oldSupplyAngle(geometry, it, previousReels, WindOn(start.windFrom, windOn.floatValue), start) }
            }
            if (cover != ReelCover.CENTER) ReelCoverArt(previousArtwork, geometry.takeUp, coverRadius, cover, oldColors.coverInk) {
                leave(newTakeUpAway(geometry), oldTakeUpAway(geometry)) { oldTakeUpAngle(geometry, it, previousReels, WindOn(start.windFrom, windOn.floatValue), start) }
            }
        }
        fun GraphicsLayerScope.arrive(from: Offset, angle: (ReloadBeats, Float) -> Float) {
            val beats = ReloadBeats(1f - reload.value)
            val seatedNow = reload.value <= 0f
            val away = if (seatedNow) 0f else 1f - beats.into
            translationX = from.x * away
            translationY = from.y * away
            scaleX = 1f + 0.06f * away
            scaleY = 1f + 0.06f * away
            rotationZ = angle(beats, away)
            alpha = if (seatedNow || beats.into > 0f) 1f else 0f
        }
        if (cover != ReelCover.CENTER) ReelCoverArt(artwork, geometry.takeUp, coverRadius, cover, colors.coverInk) {
            arrive(newTakeUpAway(geometry)) { _, away ->
                reels.takeUpAngle + rollDegrees(newTakeUpAway(geometry), geometry.radius) * away
            }
        }
        ReelCoverArt(
            artwork, geometry.supply, coverRadius, cover, colors.coverInk,
            if (labelPlacement == null) Modifier else Modifier.onGloballyPositioned { labelPlacement(it, artAngle) },
        ) {
            arrive(newSupplyAway(geometry)) { beats, _ ->
                reels.supplyAngle + if (reload.value <= 0f) 0f else newSupplyTurn(geometry, beats, shown())
            }
            alpha *= coverAlpha()
        }
        Box(Modifier.fillMaxSize().drawWithCache {
            val g = ReelsGeometry(size, landscape, maxDiscBottom, whole, level)
            val supplyArt = ReelArt(g.supply, g.radius, colors, density.density, wound)
            val takeUpArt = ReelArt(g.takeUp, g.radius, colors, density.density, wound)
            val supplyAway = newSupplyAway(g)
            val takeUpAway = newTakeUpAway(g)
            val oldSupplyArt = ReelArt(g.supply, g.radius, oldColors, density.density, wound)
            val oldTakeUpArt = ReelArt(g.takeUp, g.radius, oldColors, density.density, wound)
            val oldAway = oldSupplyAway(g)
            val oldTakeUpAway = oldTakeUpAway(g)
            onDrawBehind {
                if (g.radius <= 1f) return@onDrawBehind
                val beats = ReloadBeats(1f - reload.value)
                if (reload.value > 0f && beats.oldVisible && previousArtwork != null) {
                    val wind = WindOn(start.windFrom, windOn.floatValue)
                    val shrink = start.scale(beats)
                    val supplyAt = start.place(supplyAway, oldAway, beats)
                    val takeUpAt = start.place(takeUpAway, oldTakeUpAway, beats)
                    withTransform({
                        translate(supplyAt.x, supplyAt.y)
                        scale(shrink, shrink, g.supply)
                    }) { drawHubFittings(oldSupplyArt, oldSupplyAngle(g, beats, previousReels, wind, start), cover) }
                    if (cover != ReelCover.CENTER) withTransform({
                        translate(takeUpAt.x, takeUpAt.y)
                        scale(shrink, shrink, g.takeUp)
                    }) { drawHubFittings(oldTakeUpArt, oldTakeUpAngle(g, beats, previousReels, wind, start), cover) }
                }
                val k = if (reload.value <= 0f) 1f else beats.into
                if (k <= 0f) return@onDrawBehind
                val away = 1f - k
                val s = 1f + 0.06f * away
                withTransform({
                    translate(supplyAway.x * away, supplyAway.y * away)
                    scale(s, s, g.supply)
                }) {
                    val turn = if (reload.value <= 0f) 0f else newSupplyTurn(g, beats, shown())
                    drawHubFittings(supplyArt, reels.supplyAngle + turn, cover)
                }
                if (cover != ReelCover.CENTER) withTransform({
                    translate(takeUpAway.x * away, takeUpAway.y * away)
                    scale(s, s, g.takeUp)
                }) { drawHubFittings(takeUpArt, reels.takeUpAngle + rollDegrees(takeUpAway, g.radius) * away, cover) }
            }
        })
    }
}

/**
 * Whether a drag of [delta] from a touch [radial] away from a reel's centre turns the reel. Above and below
 * the hub a sideways drag runs along the reel too, so one that is mostly sideways is left to skip the track.
 */
internal fun turnsReel(radial: Offset, delta: Offset): Boolean {
    if (abs(delta.x) > abs(delta.y) * SWIPE_SLOPE) return false
    val length = radial.getDistance().coerceAtLeast(1f)
    val out = (delta.x * radial.x + delta.y * radial.y) / length
    val around = (delta.y * radial.x - delta.x * radial.y) / length
    return abs(around) > abs(out) * 1.15f
}

/**
 * Tracks continuous multi-revolution reel scrubbing by accumulating incremental frame-to-frame
 * angular deltas instead of comparing against the initial touch angle (which wraps at 180 degrees).
 */
internal class ReelScrubState {
    private var active = false
    private var centerX = 0f
    private var centerY = 0f
    private var previousAngle = 0f
    var progress: Float = 0f
        private set

    fun start(reelCenter: Offset, down: Offset, initialProgress: Float) {
        active = true
        centerX = reelCenter.x
        centerY = reelCenter.y
        previousAngle = angleAround(reelCenter, down)
        progress = initialProgress.coerceIn(0f, 1f)
    }

    fun update(current: Offset): Float {
        if (!active) return progress
        val angle = angleAround(Offset(centerX, centerY), current)
        val delta = shortestTurn(previousAngle, angle)
        previousAngle = angle
        progress = (progress - delta / 360f * REEL_SEEK_PER_TURN).coerceIn(0f, 1f)
        return progress
    }
}

/**
 * The Tape Deck layout's stand-in for [VinylTonearm]: grab either reel and turn it to wind the tape
 * forward (counter-clockwise, the way the reels play) or back, with the time shown under the album art. The reels count as "seated" (so they may
 * turn) once the track-change animation has landed them.
 */
@Composable
internal fun TapeDeckScrubber(
    shown: () -> Float,
    onScrub: ((Float) -> Unit)?,
    onFinish: () -> Unit,
    onCancel: () -> Unit,
    onSeeking: (Boolean) -> Unit,
    reduced: Boolean,
    modifier: Modifier,
    durationMs: Long,
    mountTopInset: Int,
    maxDiscBottom: Float?,
    landscape: Boolean,
    recordLanded: Boolean,
    onNeedleSeated: (Boolean) -> Unit,
    wholeTape: Boolean,
) {
    val whole by PlayerSettings.tapeDeckWholeReels.collectAsStateWithLifecycle()
    val level by PlayerSettings.tapeDeckReelsLevel.collectAsStateWithLifecycle()
    val reportSeated by rememberUpdatedState(onNeedleSeated)
    LaunchedEffect(recordLanded, reduced) { reportSeated(recordLanded || reduced) }
    var seeking by remember { mutableStateOf(false) }
    val scrubState = remember { ReelScrubState() }
    val timeAlpha by animateFloatAsState(
        if (seeking) 1f else 0f,
        animationSpec = if (reduced) snap() else tween(200),
        label = "reelSeekTime",
    )
    val measurer = rememberTextMeasurer()
    val timeStyle = MaterialTheme.typography.labelLarge.copy(
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        shadow = Shadow(Color.Black.copy(alpha = 0.7f), blurRadius = 8f),
    )
    val gesture = Modifier.seekArtwork(
        shown, onScrub, onFinish, onCancel, claimDown = false,
        accepts = { bounds, down, _, initial ->
            val reel = ReelsGeometry(bounds, landscape, maxDiscBottom, whole, level).reelAt(down, 0f)
            if (reel != null) {
                scrubState.start(reel, down, initial)
                true
            } else {
                false
            }
        },
        // Turning a reel: the finger moves tangentially around its centre, letting radial/horizontal
        // track swipes and stationary long-presses pass through unconsumed.
        along = { bounds, down, delta ->
            val c = ReelsGeometry(bounds, landscape, maxDiscBottom, whole, level).reelAt(down, 0f)
            c != null && turnsReel(down - c, delta)
        },
        fraction = { _, _, current, _ -> scrubState.update(current) },
        onDragging = { seeking = it; onSeeking(it) },
    )
    Box(
        modifier
            .then(gesture)
            .artworkSeekControls(shown, durationMs, onScrub, onFinish)
            .drawWithCache {
                val g = ReelsGeometry(size, landscape, maxDiscBottom, whole, level)
                onDrawBehind {
                    if (g.radius <= 1f || timeAlpha <= 0.01f || durationMs <= 0L) return@onDrawBehind
                    val label = measurer.measure(formatReChordTime((durationMs * shown().coerceIn(0f, 1f)).toLong()), timeStyle)
                    val pad = Offset(10.dp.toPx(), 4.dp.toPx())
                    val margin = 6.dp.toPx()
                    val minX = pad.x + margin
                    val maxX = (size.width - label.size.width - pad.x - margin).coerceAtLeast(minX)
                    val minY = mountTopInset + pad.y + margin
                    val bottomLimit = (maxDiscBottom?.takeIf { it > 0f } ?: size.height).coerceAtMost(size.height)
                    val maxY = (bottomLimit - label.size.height - pad.y - margin).coerceAtLeast(minY)
                    val raw = g.timeAnchor - Offset(label.size.width / 2f, label.size.height / 2f)
                    val at = Offset(raw.x.coerceIn(minX, maxX), raw.y.coerceIn(minY, maxY))
                    val pill = Size(label.size.width + pad.x * 2f, label.size.height + pad.y * 2f)
                    drawRoundRect(Color.Black.copy(alpha = 0.68f * timeAlpha), at - pad, pill, CornerRadius(pill.height / 2f))
                    drawText(label, Color.White.copy(alpha = timeAlpha), topLeft = at)
                }
            },
    )
}
