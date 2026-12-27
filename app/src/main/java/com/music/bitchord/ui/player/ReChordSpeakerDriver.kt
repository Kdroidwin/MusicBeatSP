package com.music.bitchord.ui.player

import com.music.bitchord.data.settings.PlayerSettings

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PaintingStyle
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.data.settings.NowPlayingLayout
import com.music.bitchord.data.settings.SpeakerAppearance
import com.music.bitchord.data.settings.SpeakerColorMode
import com.music.bitchord.data.settings.SpeakerConeFinish
import com.music.bitchord.ui.haptics.Haptic
import com.music.bitchord.ui.haptics.rememberHaptics
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

// Shares of the speaker's frame radius, measured on the mockup.
internal const val SPEAKER_SCREW_FRACTION = 0.962f
internal const val SPEAKER_ARC_FRACTION = 0.915f
private const val SPEAKER_GASKET_FRACTION = 0.885f
internal const val SPEAKER_SURROUND_OUTER = 0.86f
internal const val SPEAKER_CONE_FRACTION = 0.72f
internal const val SPEAKER_CAP_FRACTION = 0.33f
private const val SPEAKER_RIDGES = 14

// The screen's bezel, as a share of the screen's radius.
private const val BEZEL = 1.08f

// The box the screen is laid out in, wide enough for its shadow and the glow it throws on the cone.
private const val SCREEN_BOX = 1.6f

// Light falls from the top left. Angles in a sweep gradient's terms: 0 at 3 o'clock, turning clockwise.
private const val LIGHT = 225f
private const val AWAY = 45f

/** The seek arc's ends, in degrees clockwise from 12 o'clock. */
internal class SpeakerArc(val start: Float, val end: Float) {
    val sweep get() = end - start

    fun angle(progress: Float): Float = start + progress.coerceIn(0f, 1f) * sweep

    /** The progress at [angle], held to the arc's ends: a touch in the gap belongs to the nearer end. */
    fun progress(angle: Float): Float {
        val gapMiddle = (end + start + 360f) / 2f
        var a = angle
        while (a >= gapMiddle) a -= 360f
        while (a < gapMiddle - 360f) a += 360f
        return ((a - start) / sweep).coerceIn(0f, 1f)
    }
}

/** The close-up's arc: through the right-hand side that is always on screen. It starts later to clear the pull handle. */
internal val SPEAKER_CROPPED_ARC = SpeakerArc(20f, 165f)

// The room the player's pull handle takes at the top centre in portrait, with the seek knob beside it: how far it
// reaches either side of the middle and below the status bar, as shares of the width (sized for the narrowest screens).
private const val HANDLE_REACH = 0.105f
private const val HANDLE_DEPTH = 0.09f

// How far below the status bar a touch is still the handle's, as a share of the width.
private const val HANDLE_TOUCH = 0.05f

/** The whole speaker's arc: round it like a volume knob, with its gap at the bottom for the time. */
internal val SPEAKER_FULL_ARC = SpeakerArc(-140f, 140f)

// Screws round the frame, in degrees clockwise from 12 o'clock.
internal val SPEAKER_SCREWS = floatArrayOf(-10f, 35f, 80f, 125f, 170f, 215f, 260f, 305f)

// How far the cone travels at full excursion, and how much further the screen in its centre goes.
internal const val CONE_TRAVEL = 0.07f
private const val SCREEN_TRAVEL = 0.045f

// The steady beat used when the music's bass cannot be heard.
internal const val SPEAKER_FALLBACK_BPM = 118f

// Length of the song change: the screen goes dark, the cone draws in, then the new song lands with a kick.
private const val SWAP_MS = 820f
private const val MAX_SWAP_STEP_MS = 34f

/** The longest a song change waits for smooth frames before it starts anyway. */
private const val MAX_SWAP_WAIT_NS = 250_000_000L

// After this long without hearing the music, the cone falls back to the steady beat. Shorter gaps are only the audio
// that was already queued when the player opened, or a seek; a made-up beat there would fight the real one.
private const val UNHEARD_NS = 3_000_000_000L

private const val RIPPLE_NS = 600_000_000L
private const val JOLT_NS = 90_000_000f

/** Whether [layout] is one of the deck layouts built on the Vinyl frame: a record, a tape or a speaker. */
internal fun isDeck(layout: NowPlayingLayout): Boolean =
    layout == NowPlayingLayout.VINYL || layout == NowPlayingLayout.TAPE_DECK || layout == NowPlayingLayout.SPEAKER

/** Deck layouts that stay put on a swipe and play their own song change instead of sliding. */
internal fun deckHoldsStill(layout: NowPlayingLayout): Boolean =
    layout == NowPlayingLayout.TAPE_DECK || layout == NowPlayingLayout.SPEAKER

/** Whether the steady beat (for music whose bass can't be heard) falls between [from] and [to] seconds in. */
internal fun speakerFallbackBeat(from: Float, to: Float): Boolean {
    val period = 60f / SPEAKER_FALLBACK_BPM
    return floor(to / period) > floor(from / period)
}

/** How hard the steady beat at [seconds] kicks: a strong beat, then a lighter one. */
internal fun speakerFallbackKick(seconds: Float): Float =
    if (floor(seconds * SPEAKER_FALLBACK_BPM / 60f).toInt() % 2 == 0) 1f else 0.6f

/** The slow drift that keeps the cone alive between beats while music plays, [seconds] in. */
internal fun speakerBreath(seconds: Float): Float {
    val turn = 2f * PI.toFloat() * seconds
    return 0.13f * sin(turn * 0.7f) + 0.06f * sin(turn * 1.9f)
}

/**
 * The cone on its suspension. A kick throws it out at once; the push then lets go gradually, so the cone sinks back,
 * dips a little past rest and settles. [pos] is the excursion: 1 is a full push toward the listener, below 0 the cone
 * is drawn in.
 */
internal class SpeakerSpring {
    var pos = 0f
        private set
    private var vel = 0f

    // The push of the last kicks, and the air drawn in behind it, which pulls the cone past rest on the way back.
    private var push = 0f
    private var draw = 0f

    fun kick(strength: Float) {
        push = (push + strength * KICK_PUSH).coerceAtMost(2f)
        vel += strength * KICK_VELOCITY
    }

    fun step(dt: Float, rest: Float) {
        val w = 2f * PI.toFloat() * HZ
        var left = dt.coerceIn(0f, 0.05f)
        while (left > 0f) {
            val h = min(left, 0.004f)
            push *= exp(-h / 0.15f)
            draw += (push - draw) * h / 0.2f
            val target = rest + push - 0.8f * draw
            vel += (-w * w * (pos - target) - 2f * DAMPING * w * vel) * h
            pos = (pos + vel * h).coerceIn(MIN, MAX)
            left -= h
        }
    }

    val settled: Boolean get() = abs(pos) < 0.002f && abs(vel) < 0.02f && push < 0.002f && draw < 0.002f

    fun reset() {
        pos = 0f
        vel = 0f
        push = 0f
        draw = 0f
    }

    companion object {
        private const val HZ = 9f
        private const val DAMPING = 0.5f
        private const val KICK_PUSH = 1.2f
        private const val KICK_VELOCITY = 14f
        const val MIN = -0.7f
        const val MAX = 1.4f
    }
}

/** The screen in the cone's centre: it hangs on the cone a little loosely, so it follows a moment late. */
internal class SpeakerFollower {
    var pos = 0f
        private set
    private var vel = 0f

    fun step(dt: Float, target: Float) {
        val w = 2f * PI.toFloat() * 5f
        var left = dt.coerceIn(0f, 0.05f)
        while (left > 0f) {
            val h = min(left, 0.004f)
            vel += (w * w * (target - pos) - w * vel) * h
            pos = (pos + vel * h).coerceIn(-1f, 1.6f)
            left -= h
        }
    }

    val settled: Boolean get() = abs(pos) < 0.002f && abs(vel) < 0.02f

    fun reset() {
        pos = 0f
        vel = 0f
    }
}

/**
 * Reads the bass two ways: [feed] finds the beats (a sharp rise above the recent level, at most one every 110 ms) and
 * [sway] is the cone's movement between them, riding the bass line up and down. Bass is taken against the loudest of
 * the last few seconds, so a quiet song moves the cone too, and glided over, as new readings can be far apart.
 */
internal class SpeakerBeat {
    // The bass over the last quarter second, the last second or so, and as the cone follows it.
    private var slow = 0f
    private var peak = 0f
    private var average = 0f
    private var level = 0f
    private var last = 0f
    private var sinceKick = 1f

    /** Where the bass itself holds the cone: out on a swell, in when it drops below its usual level. */
    val sway: Float get() = 1.2f * (level - 0.75f * average)

    /** Feeds [heard] bass after [dt] seconds; returns how hard to kick the cone, or 0 when this is no beat. */
    fun feed(heard: Float, dt: Float): Float {
        sinceKick += dt
        peak = max(heard, peak * exp(-dt / 8f))
        val bass = heard / max(peak, QUIETEST)
        val rise = bass - slow
        val onset = rise > 0.10f && bass > last && sinceKick >= 0.11f
        slow += rise * (1f - exp(-dt / 0.25f))
        average += (bass - average) * (1f - exp(-dt / 1.2f))
        level += (bass - level) * (1f - exp(-dt / if (bass > level) 0.07f else 0.25f))
        last = bass
        if (!onset) return 0f
        sinceKick = 0f
        // Both how sudden and how loud it is count, so a light beat stays light and a drop lands.
        return ((0.35f + 1.4f * rise) * (0.5f + 0.5f * bass * bass)).coerceAtMost(1.05f)
    }

    private companion object {
        /** Bass below this counts as quiet however quiet the song is, so near silence does not pump the cone. */
        const val QUIETEST = 0.15f
    }
}

private fun easeInOut(x: Float): Float {
    val t = x.coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/**
 * The beats of the Speaker layout's song change at [t] (0 to 1): the music lets go of the cone and the rings dim,
 * the screen in the centre switches off, the cone draws in, and as the screen comes back on with the new song the
 * cone lands its hardest kick.
 */
internal class SpeakerSwap(t: Float) {
    private val time = t.coerceIn(0f, 1f)

    /** How much of the music's movement still reaches the cone. */
    val powerDown: Float = if (time >= LANDS) 1f else 1f - easeInOut(time / DIMMED)

    /** How bright the rings and the seek arc are. */
    val glow: Float = when {
        time < DIMMED -> 1f - 0.6f * easeInOut(time / DIMMED)
        time < LANDS -> 0.4f
        else -> 0.4f + 0.6f * easeInOut((time - LANDS) / (1f - LANDS))
    }

    /** The old song's screen brightness, switching off. */
    val screenOld: Float = 1f - easeInOut((time - OFF_FROM) / (OFF - OFF_FROM))

    /** The new song's screen brightness: dark, then on with one flicker, fully lit as the cone lands. */
    val screenNew: Float = run {
        val u = (time - ON_FROM) / (LANDS - ON_FROM)
        when {
            u <= 0f -> 0f
            u >= 1f -> 1f
            u < 0.35f -> 0.6f * (u / 0.35f)
            u < 0.55f -> 0.6f - 0.25f * ((u - 0.35f) / 0.2f)
            else -> 0.35f + 0.65f * easeInOut((u - 0.55f) / 0.45f)
        }
    }

    /** Where the cone is pulled to just before the kick: drawn in, like a fist pulled back. */
    val anticipation: Float = run {
        val u = (time - PULL_FROM) / (LANDS - PULL_FROM)
        if (u <= 0f || time >= LANDS) 0f else -0.45f * u * u
    }

    companion object {
        const val DIMMED = 240f / SWAP_MS
        const val OFF_FROM = 120f / SWAP_MS
        const val OFF = 260f / SWAP_MS
        const val ON_FROM = 440f / SWAP_MS
        const val PULL_FROM = 520f / SWAP_MS
        const val LANDS = 600f / SWAP_MS
        const val KICK = 1.4f

        /** How long the new song's colours take to come in: as long as its screen does. */
        const val COLOR_MS = 160
    }
}

/**
 * Pure layout of the Speaker layout's driver. The close-up sits where the Vinyl record sits ([RecordGeometry]), so
 * it crops and sizes the same way. [full] fits all of it on screen instead; [centered] puts it in the middle of its
 * box (the appearance page's preview).
 */
internal class SpeakerGeometry(
    size: Size,
    mountTopInset: Int = 0,
    maxDiscBottom: Float? = null,
    landscape: Boolean = false,
    whole: Boolean = false,
    centered: Boolean = false,
    full: Boolean = false,
) {
    val radius: Float
    val center: Offset
    val arc: SpeakerArc

    /** The player's pull handle, whose touches are never the arc's; null where it is not above the speaker. */
    private val handle: Rect? = if (centered || landscape) null else Rect(
        size.width * (0.5f - HANDLE_REACH), 0f, size.width * (0.5f + HANDLE_REACH), mountTopInset + size.width * HANDLE_TOUCH,
    )

    /** Turns the frame so no screw sits under the time (the whole speaker) or the pull handle (the close-up). */
    val screwTurn: Float

    init {
        when {
            centered -> {
                radius = size.minDimension * 0.46f
                center = Offset(size.width / 2f, size.height / 2f)
            }
            full && !landscape -> {
                val top = mountTopInset + size.width * 0.05f
                val bottom = maxDiscBottom?.takeIf { it > 0f } ?: (size.height * 0.62f)
                radius = min(size.width * 0.44f, (bottom - top) / 2f).coerceAtLeast(0f)
                center = Offset(size.width / 2f, top + radius)
            }
            else -> {
                val record = RecordGeometry(size, mountTopInset, maxDiscBottom, landscape, whole || full)
                radius = record.radius
                center = record.center
            }
        }
        val start = if (centered || full || landscape) SPEAKER_CROPPED_ARC.start else startClearOfHandle(size, mountTopInset)
        arc = when {
            full && !centered -> SPEAKER_FULL_ARC
            start > SPEAKER_CROPPED_ARC.start -> SpeakerArc(start, SPEAKER_CROPPED_ARC.end)
            else -> SPEAKER_CROPPED_ARC
        }
        screwTurn = when {
            centered -> 0f
            full -> -12.5f
            landscape -> 0f
            // Puts the handle midway between two screws, wherever the screen's shape has it on the frame.
            else -> {
                val under = angleOf(Offset(size.width / 2f, mountTopInset + size.width * HANDLE_TOUCH / 2f)) - 12.5f
                under - 45f * floor(under / 45f + 0.5f)
            }
        }
    }

    /** Where the close-up's arc can start without running under the player's pull handle. */
    private fun startClearOfHandle(size: Size, topInset: Int): Float {
        var start = SPEAKER_CROPPED_ARC.start
        for (angle in SPEAKER_CROPPED_ARC.start.toInt()..70) {
            val at = pointAt(angle.toFloat(), arcRadius)
            val under = abs(at.x - size.width / 2f) < size.width * HANDLE_REACH && at.y < topInset + size.width * HANDLE_DEPTH
            if (under) start = angle + 1f
        }
        return start
    }

    val arcRadius get() = radius * SPEAKER_ARC_FRACTION
    val coneRadius get() = radius * SPEAKER_CONE_FRACTION
    val capRadius get() = radius * SPEAKER_CAP_FRACTION

    /** The point [distance] from the centre at [angle] degrees clockwise from 12 o'clock. */
    fun pointAt(angle: Float, distance: Float): Offset {
        val rad = angle / 180f * PI.toFloat()
        return Offset(center.x + sin(rad) * distance, center.y - cos(rad) * distance)
    }

    fun knob(progress: Float): Offset = pointAt(arc.angle(progress), arcRadius)

    /** The angle of [point] in degrees clockwise from 12 o'clock, from -180 to 180. */
    fun angleOf(point: Offset): Float =
        atan2(point.x - center.x, -(point.y - center.y)) * 180f / PI.toFloat()

    fun progressAt(point: Offset): Float = arc.progress(angleOf(point))

    /** Whether [point] is on the seek arc, within [tolerance] of it. */
    fun onArc(point: Offset, tolerance: Float): Boolean {
        if (handle?.contains(point) == true) return false
        val d = point - center
        val distance = sqrt(d.x * d.x + d.y * d.y)
        if (abs(distance - arcRadius) > tolerance) return false
        val angle = angleOf(point)
        return angle >= arc.start - 12f && angle <= arc.end + 12f
    }

    /** How hard a tap at [point] hits the cone: hardest on the screen, softer toward the rim; 0 off the cone. */
    fun punchAt(point: Offset): Float {
        val d = (point - center).getDistance()
        if (radius <= 0f || d > coneRadius) return 0f
        return 1f - 0.45f * easeInOut((d - capRadius) / (coneRadius - capRadius))
    }
}

/** The colours of the speaker's parts. */
internal class SpeakerColors(
    val frameLight: Color,
    val frameDark: Color,
    val surround: Color,
    val cone: Color,
    val coneDeep: Color,
    val screw: Color,
)

internal fun speakerColors(appearance: SpeakerAppearance, palette: Color): SpeakerColors {
    val usablePalette = palette.takeUnless { it == Color.Unspecified || it == Color.White } ?: Color(0xFF5E5F70)
    val tone = when (appearance.colorMode) {
        SpeakerColorMode.GRAPHITE -> Color(0xFF5E5F70)
        SpeakerColorMode.ALBUM -> lerp(Color(0xFF3A3B48), usablePalette, 0.6f)
        SpeakerColorMode.CUSTOM -> Color(appearance.customColor)
    }
    val cone = when (appearance.finish) {
        SpeakerConeFinish.ALUMINUM -> lerp(Color(0xFFA9ABB6), tone, 0.35f)
        SpeakerConeFinish.WOVEN -> lerp(Color(0xFF3C3D48), tone, 0.55f)
        SpeakerConeFinish.PAPER -> tone
    }
    return SpeakerColors(
        frameLight = lerp(Color(0xFF3B3C4A), tone, 0.22f),
        frameDark = lerp(Color(0xFF1C1D25), tone, 0.10f),
        surround = lerp(Color(0xFF17181F), tone, 0.10f),
        cone = cone,
        coneDeep = lerp(cone, Color(0xFF15161C), 0.45f),
        screw = Color(0xFF8E909C),
    )
}

/** Remembers the last seated speaker's cover, so the next song's speaker can show it switching off. */
private object SpeakerDeckMemory {
    var trackKey: String? = null
    var artwork: Any? = null
}

/** A tap on the cone, as a share of the cone's radius from its centre. */
internal class SpeakerPunch(val x: Float, val y: Float, val strength: Float)

/**
 * Holds every colour of the Speaker layout (the speaker, the background, the arc and the text) on the old song's
 * until the screen in the centre comes back on, then lets them all go in the same frame. With no speaker on
 * screen nothing is held.
 */
internal class SpeakerColorHold {
    private var shownKey by mutableStateOf<String?>(null)
    private var inView by mutableIntStateOf(0)
    private var heldTone: Color? = null
    private var heldInk: Color? = null

    fun enter() { inView++ }

    fun leave() { inView = (inView - 1).coerceAtLeast(0) }

    /** The speaker now shows the song keyed [key]. */
    fun show(key: String) {
        if (shownKey != key) shownKey = key
    }

    private fun holds(key: String) = inView > 0 && shownKey != null && shownKey != key

    /** The speaker's and background's colour for the current song [key], which would be [target]. */
    fun tone(target: Color, key: String): Color {
        val held = heldTone
        if (held != null && holds(key)) return held
        heldTone = target
        return target
    }

    /** The arc's and text's colour for the current song [key], which would be [target]. */
    fun ink(target: Color, key: String): Color {
        val held = heldInk
        if (held != null && holds(key)) return held
        heldInk = target
        return target
    }
}

/** The hold for the one player on screen. */
internal val speakerColorHold = SpeakerColorHold()

/** Shared by the speaker and its seek arc, which is drawn (and touched) above it. */
internal object SpeakerStage {
    /** How bright the rings are, dimmed through a song change. */
    val glow = mutableFloatStateOf(1f)

    /** The cabinet's jolt as a new song lands, from 1 fading to 0. */
    val jolt = mutableFloatStateOf(0f)

    /** The latest tap on the cone. */
    val punch = mutableStateOf<SpeakerPunch?>(null)
}

/** Fine grain shared by every speaker: brushed metal, paper and rubber all take a little of it. */
private object SpeakerGrain {
    val bitmap: ImageBitmap by lazy {
        val size = 128
        val image = ImageBitmap(size, size)
        val canvas = Canvas(image)
        val random = Random(7)
        val paint = Paint().apply { strokeWidth = 1f; strokeCap = StrokeCap.Square }
        for (level in 0 until 4) {
            val light = level % 2 == 0
            val points = List(size * size / 9) { Offset(random.nextInt(size) + 0.5f, random.nextInt(size) + 0.5f) }
            paint.color = (if (light) Color.White else Color.Black).copy(alpha = 0.25f + level * 0.18f)
            canvas.drawPoints(PointMode.Points, points, paint)
        }
        image
    }

    fun brush(): Brush = ShaderBrush(ImageShader(bitmap, TileMode.Repeated, TileMode.Repeated))
}

private const val TILE_CELLS = 8

/** The side, in whole pixels, of a tile holding [cells] repeats of a pattern [step] pixels apart, so its edges meet. */
internal fun tileSide(step: Float, cells: Int = TILE_CELLS): Int = (step * cells).roundToInt().coerceAtLeast(cells)

/** Fine patterns as small repeating tiles: as paths they would be hundreds of lines, worked out again at every size. */
private object SpeakerTiles {
    /** The woven cone's threads, light over dark. */
    fun weave(density: Float): Brush = tile(4f * density) { canvas, paint, side, step ->
        fun threads(shift: Float) = Path().apply {
            for (k in -TILE_CELLS - 1..2 * TILE_CELLS + 1) {
                val d = k * step + shift
                moveTo(d - step, -step); lineTo(d + side + step, side + step)
                moveTo(d + step, -step); lineTo(d - side - step, side + step)
            }
        }
        paint.color = Color.Black.copy(alpha = 0.16f)
        paint.strokeWidth = 1.4f * density
        canvas.drawPath(threads(step / 2f), paint)
        paint.color = Color.White.copy(alpha = 0.08f)
        paint.strokeWidth = 0.9f * density
        canvas.drawPath(threads(0f), paint)
    }

    /** The screen's pixel grid. */
    fun pixels(density: Float): Brush = tile(2f * density) { canvas, paint, side, step ->
        val grid = Path().apply {
            for (k in 0..TILE_CELLS) {
                moveTo(k * step, -1f); lineTo(k * step, side + 1f)
                moveTo(-1f, k * step); lineTo(side + 1f, k * step)
            }
        }
        paint.color = Color.Black.copy(alpha = 0.07f)
        paint.strokeWidth = 0.6f
        canvas.drawPath(grid, paint)
    }

    private fun tile(step: Float, draw: (Canvas, Paint, side: Float, step: Float) -> Unit): Brush {
        val side = tileSide(step)
        val image = ImageBitmap(side, side)
        draw(Canvas(image), Paint().apply { style = PaintingStyle.Stroke }, side.toFloat(), side / TILE_CELLS.toFloat())
        return ShaderBrush(ImageShader(image, TileMode.Repeated, TileMode.Repeated))
    }
}

/** Whether going from [shown] to [next] moves an edge that travels [travelPx] at full excursion far enough to see. */
internal fun coneMoved(shown: Float, next: Float, travelPx: Float): Boolean =
    travelPx <= 0f || abs(next - shown) * travelPx >= 0.25f

/** The cone's motion: its suspension, the beats it follows, the rings of air it pushes out. */
private class SpeakerMotion {
    val spring = SpeakerSpring()
    val follower = SpeakerFollower()
    val beat = SpeakerBeat()
    val ripples = SpeakerRipples()
    val excursion = mutableFloatStateOf(0f)

    /** The screen's own excursion, a moment behind the cone's. */
    val screen = mutableFloatStateOf(0f)
    val rippleTick = mutableLongStateOf(0L)

    /** The cone's and the screen's size on screen; 0 until they are laid out. */
    var coneRadius = 0f
    var capRadius = 0f

    /** Puts the cone and the screen where they are now, unless too little has changed to be worth drawing. */
    fun show() {
        if (coneMoved(excursion.floatValue, spring.pos, coneRadius * CONE_TRAVEL)) excursion.floatValue = spring.pos
        if (coneMoved(screen.floatValue, follower.pos, capRadius * (CONE_TRAVEL + SCREEN_TRAVEL))) screen.floatValue = follower.pos
    }

    /** Bumped to wake the motion clock: a song change or a tap while it rests. */
    val poke = mutableIntStateOf(0)
    var joltStart = 0L

    /** With reduced motion, a tap lights the screen's glass instead of moving the cone. */
    val flash = Animatable(0f)
}

/** Up to four rings of air: from the screen's edge on strong beats, or from where a finger hit the cone. */
private class SpeakerRipples {
    val start = LongArray(4)
    val strength = FloatArray(4)

    /** Where a ring starts, as a share of the cone's radius from its centre; both 0 for one from the screen. */
    val x = FloatArray(4)
    val y = FloatArray(4)
    private var next = 0

    fun emit(now: Long, power: Float, atX: Float = 0f, atY: Float = 0f) {
        start[next] = now
        strength[next] = power.coerceIn(0f, 1f)
        x[next] = atX
        y[next] = atY
        next = (next + 1) % start.size
    }

    fun alive(now: Long): Boolean = start.indices.any { start[it] != 0L && now - start[it] < RIPPLE_NS }
}

/** One ring of air [radius] from [at], fading out as its [age] goes from 0 to 1. */
private fun DrawScope.drawRipple(at: Offset, radius: Float, age: Float, strength: Float) {
    val fade = 1f - age
    drawCircle(Color.White.copy(alpha = 0.26f * strength * fade), radius, at, style = Stroke(2.5.dp.toPx() * (1f - age * 0.5f)))
    drawCircle(
        Color.Black.copy(alpha = 0.18f * strength * fade),
        radius + 2.dp.toPx(), at, style = Stroke(2.dp.toPx() * (1f - age * 0.5f)),
    )
}

/** A sweep gradient around [center] that is lit toward [toward] (and dark opposite), [light] and [dark] strong. */
private fun bevel(center: Offset, light: Float, dark: Float, toward: Float = LIGHT): Brush {
    val stops = Array(37) { i ->
        val angle = i * 10f
        val v = cos((angle - toward) / 180f * PI.toFloat())
        i / 36f to if (v >= 0f) Color.White.copy(alpha = light * v) else Color.Black.copy(alpha = dark * -v)
    }
    return Brush.sweepGradient(*stops, center = center)
}

/** Soft highlights (or shadows, with a dark [tint]) at [peaks] (sweep angles) round [center], as light catches a cone or brushed metal. */
private fun lobes(center: Offset, peaks: FloatArray, alpha: Float, width: Float = 38f, tint: Color = Color.White): Brush {
    val stops = Array(73) { i ->
        val angle = i * 5f
        var v = 0f
        for (p in peaks) {
            var d = abs(angle - p) % 360f
            if (d > 180f) d = 360f - d
            v = max(v, 1f - d / width)
        }
        i / 72f to tint.copy(alpha = alpha * easeInOut(v))
    }
    return Brush.sweepGradient(*stops, center = center)
}

/** The shadow the speaker throws on the background. */
private fun speakerShadow(g: SpeakerGeometry): Brush = Brush.radialGradient(
    0.70f to Color.Black.copy(alpha = 0.6f), 0.88f to Color.Black.copy(alpha = 0.25f), 1f to Color.Transparent,
    center = g.center + Offset(g.radius * 0.06f, g.radius * 0.24f), radius = g.radius * 1.22f,
)

/** The frame, gasket and screws round [c]: everything of the speaker that does not move. */
private fun DrawScope.drawSpeakerFrame(g: SpeakerGeometry, c: Offset, colors: SpeakerColors, grain: Brush) {
    val r = g.radius
    // A cast metal frame, brushed in rings, catching the light on two sides.
    drawCircle(Brush.linearGradient(listOf(colors.frameLight, colors.frameDark), c - Offset(r, r), c + Offset(r, r)), r, c)
    drawCircle(lobes(c, floatArrayOf(LIGHT, AWAY), 0.08f, 50f), r, c)
    drawCircle(grain, r, c, alpha = 0.07f)
    // The raised outer lip and the step down into the gasket.
    drawCircle(bevel(c, 0.26f, 0.5f), r * 0.985f, c, style = Stroke(r * 0.028f))
    drawCircle(bevel(c, 0.16f, 0.4f, toward = AWAY), r * 0.905f, c, style = Stroke(r * 0.02f))
    drawCircle(
        Brush.radialGradient(
            0.94f to Color.Transparent, 0.975f to Color.Black.copy(alpha = 0.65f), 1f to Color.Transparent,
            center = c, radius = r * 0.905f,
        ),
        r * 0.905f, c,
    )
    for (screw in SPEAKER_SCREWS) {
        val angle = screw + g.screwTurn
        drawScrew(c + (g.pointAt(angle, r * SPEAKER_SCREW_FRACTION) - g.center), r * 0.024f, angle, colors)
    }
}

/** What [drawSpeakerSurround] reuses from draw to draw: the light and the shade along the roll. */
private class SurroundLight(center: Offset) {
    val crest = lobes(center, floatArrayOf(LIGHT), 0.22f, 95f)
    val shade = lobes(center, floatArrayOf(AWAY), 0.17f, 95f, Color.Black)
}

/**
 * The rubber surround: a roll glued to the frame outside and to the cone inside. With the cone at [push] its inner
 * edge goes along, so the roll narrows and its crest leans toward the cone on a push, and widens and leans back on a
 * pull. [glow] is how much light the rings have.
 */
private fun DrawScope.drawSpeakerSurround(
    g: SpeakerGeometry,
    colors: SpeakerColors,
    light: SurroundLight,
    grain: Brush,
    push: Float,
    glow: Float = 1f,
) {
    val c = g.center
    val outer = SPEAKER_SURROUND_OUTER * g.radius
    val rim = g.coneRadius * (1f + CONE_TRAVEL * push)
    // Tucked a little under the cone, so no gap shows along its edge.
    val inner = rim - g.radius * 0.01f
    val width = outer - inner
    val mid = (inner + outer) / 2f
    val f0 = inner / outer
    val crestAt = surroundCrest(push)
    val rubber = lerp(colors.surround, Color.White, (0.10f + 0.07f * push * glow).coerceIn(0.03f, 0.2f))
    drawCircle(
        Brush.radialGradient(
            0f to colors.surround, f0 to lerp(colors.surround, Color.Black, 0.4f), f0 + (1f - f0) * crestAt to rubber,
            1f to lerp(colors.surround, Color.Black, 0.5f),
            center = c, radius = outer,
        ),
        mid, c, style = Stroke(width),
    )
    drawCircle(grain, mid, c, alpha = 0.05f, style = Stroke(width))
    // Each is a few soft strokes, widest and faintest first, that fade out along the roll rather than stop.
    val crest = inner + width * crestAt
    val room = 2f * min(crest - inner, outer - crest)
    val lit = (0.5f + 0.5f * push * glow).coerceIn(0.2f, 1f)
    for (share in floatArrayOf(0.5f, 0.3f, 0.14f)) {
        drawCircle(light.crest, crest, c, alpha = lit, style = Stroke(room * share))
        drawCircle(light.shade, crest, c, style = Stroke(room * share * 1.4f))
    }
    // The cone's shadow on the rubber, longer the further it stands out; drawn in, the whole roll falls into shade.
    if (push > 0f) {
        val fall = Offset(0.02f, 0.03f) * (g.radius * push)
        drawCircle(
            Brush.radialGradient(
                0.9f to Color.Black.copy(alpha = (0.55f * push).coerceAtMost(0.6f)), 1f to Color.Transparent,
                center = c + fall, radius = rim * 1.09f,
            ),
            mid, c, style = Stroke(width),
        )
    } else if (push < 0f) {
        drawCircle(Color.Black.copy(alpha = (-0.4f * push).coerceAtMost(0.4f)), mid, c, style = Stroke(width))
    }
}

/** Where the surround's crest sits across its width with the cone at [push]: 0 at the cone, 1 at the frame. */
internal fun surroundCrest(push: Float): Float = (0.5f - 0.17f * push).coerceIn(0.25f, 0.65f)

/** A cross-head screw at [at], [sr] across, set into the frame. */
private fun DrawScope.drawScrew(at: Offset, sr: Float, angle: Float, colors: SpeakerColors) {
    drawCircle(Color.Black.copy(alpha = 0.45f), sr * 1.18f, at + Offset(sr * 0.25f, sr * 0.35f))
    drawCircle(
        Brush.radialGradient(
            listOf(Color.White.copy(alpha = 0.95f), colors.screw, Color(0xFF34353D)),
            at - Offset(sr * 0.45f, sr * 0.45f), sr * 1.6f,
        ),
        sr, at,
    )
    // The cross slot, turned a little differently on every screw, with its lower edges catching the light.
    val turn = (angle * 1.7f + 20f) / 180f * PI.toFloat()
    for (k in 0 until 2) {
        val a = turn + k * PI.toFloat() / 2f
        val d = Offset(cos(a), sin(a)) * (sr * 0.62f)
        drawLine(Color(0xFF1B1C22), at - d, at + d, sr * 0.24f, StrokeCap.Round)
        drawLine(Color.White.copy(alpha = 0.25f), at - d + Offset(0f, sr * 0.14f), at + d + Offset(0f, sr * 0.14f), sr * 0.06f)
    }
}

/** What [drawSpeakerCone] reuses from draw to draw: its texture paths and brushes. */
private class ConeTexture(size: Size, finish: SpeakerConeFinish, density: Float) {
    val center = Offset(size.width / 2f, size.height / 2f)
    val radius = size.minDimension / 2f
    val clip = Path().apply { addOval(Rect(center, radius)) }
    val weave: Brush? = if (finish == SpeakerConeFinish.WOVEN) SpeakerTiles.weave(density) else null
    val fibresLight: Path?
    val fibresDark: Path?
    val sheen = lobes(
        center,
        if (finish == SpeakerConeFinish.ALUMINUM) floatArrayOf(LIGHT, AWAY, LIGHT - 90f, AWAY - 90f) else floatArrayOf(LIGHT - 5f, AWAY - 5f),
        if (finish == SpeakerConeFinish.ALUMINUM) 0.3f else 0.16f,
    )

    init {
        if (finish == SpeakerConeFinish.PAPER) {
            val random = Random(11)
            val cap = radius * SPEAKER_CAP_FRACTION / SPEAKER_CONE_FRACTION * BEZEL
            val light = Path()
            val dark = Path()
            repeat(220) { i ->
                val a = random.nextFloat() * 2f * PI.toFloat()
                val from = cap + random.nextFloat() * (radius - cap) * 0.92f
                val length = (6f + random.nextFloat() * 12f) * density
                val dir = Offset(cos(a), sin(a))
                val start = center + dir * from
                val end = center + dir * min(from + length, radius * 0.98f)
                val path = if (i % 2 == 0) light else dark
                path.moveTo(start.x, start.y)
                path.lineTo(end.x, end.y)
            }
            fibresLight = light
            fibresDark = dark
        } else {
            fibresLight = null
            fibresDark = null
        }
    }
}

/** The cone, with its ridges, its finish and the shadows the surround and the screen throw on it. */
private fun DrawScope.drawSpeakerCone(
    t: ConeTexture,
    colors: SpeakerColors,
    finish: SpeakerConeFinish,
    grain: Brush,
    density: Float,
) {
    val c = t.center
    val rc = t.radius
    val capR = rc * SPEAKER_CAP_FRACTION / SPEAKER_CONE_FRACTION
    val capShare = SPEAKER_CAP_FRACTION / SPEAKER_CONE_FRACTION
    drawCircle(
        Brush.radialGradient(0f to colors.coneDeep, capShare to colors.coneDeep, 1f to colors.cone, center = c, radius = rc),
        rc, c,
    )
    // The cone dips toward its centre, so it darkens there.
    drawCircle(
        Brush.radialGradient(
            capShare to Color.Black.copy(alpha = 0.38f), (capShare + 0.3f).coerceAtMost(1f) to Color.Transparent,
            center = c, radius = rc,
        ),
        rc, c,
    )
    clipPath(t.clip) {
        when (finish) {
            SpeakerConeFinish.PAPER -> {
                drawCircle(grain, rc, c, alpha = 0.10f)
                t.fibresLight?.let { drawPath(it, Color.White.copy(alpha = 0.06f), style = Stroke(0.6f * density)) }
                t.fibresDark?.let { drawPath(it, Color.Black.copy(alpha = 0.10f), style = Stroke(0.6f * density)) }
            }
            SpeakerConeFinish.WOVEN -> {
                t.weave?.let { drawCircle(it, rc, c) }
                drawCircle(grain, rc, c, alpha = 0.05f)
            }
            SpeakerConeFinish.ALUMINUM -> {
                var ring = capR
                var light = true
                while (ring < rc) {
                    drawCircle((if (light) Color.White else Color.Black).copy(alpha = 0.05f), ring, c, style = Stroke(1f))
                    ring += 2f * density
                    light = !light
                }
            }
        }
    }
    // Raised ridges: lit on their upper left, shaded on their lower right.
    val step = (rc - capR) / (SPEAKER_RIDGES + 1)
    val o = Offset(0.8f, 0.8f) * density
    for (i in 1..SPEAKER_RIDGES) {
        val ring = capR + step * i
        drawCircle(Color.Black.copy(alpha = 0.22f), ring, c + o, style = Stroke(step * 0.2f))
        drawCircle(Color.White.copy(alpha = 0.10f), ring, c - o, style = Stroke(step * 0.2f))
    }
    drawCircle(t.sheen, rc, c)
    // The surround throws a shadow on the cone's lower right edge.
    drawCircle(
        Brush.radialGradient(
            0.86f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.5f),
            center = c + Offset(rc * 0.04f, rc * 0.06f), radius = rc,
        ),
        rc, c,
    )
    drawCircle(Brush.radialGradient(0.92f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.35f), center = c, radius = rc), rc, c)
}

/** What [drawScreenBezel] reuses from draw to draw, for a screen [cap] across at [center]. */
private class BezelLight(val center: Offset, val cap: Float) {
    val bezel = cap * BEZEL
    val body = Brush.linearGradient(
        listOf(Color(0xFF3A3B44), Color(0xFF0C0C10)), center - Offset(bezel, bezel), center + Offset(bezel, bezel),
    )
    val lip = bevel(center, 0.55f, 0.55f)
    val seat = bevel(center, 0.22f, 0.6f, toward = AWAY)

    /** Drawn round the origin and moved into place, as it slides with the screen. */
    val shadow = Brush.radialGradient(
        0.78f to Color.Black.copy(alpha = 0.5f), 1f to Color.Transparent, center = Offset.Zero, radius = bezel * 1.18f,
    )
    private var glowColor = Color.Unspecified
    private var glowBrush: Brush? = null

    fun glow(color: Color): Brush = glowBrush?.takeIf { glowColor == color } ?: Brush.radialGradient(
        (1f / 1.6f) to color.copy(alpha = 0.2f), 1f to Color.Transparent, center = center, radius = bezel * 1.6f,
    ).also {
        glowColor = color
        glowBrush = it
    }
}

/** The screen's bezel and the shadow and glow it throws on the cone. */
private fun DrawScope.drawScreenBezel(light: BezelLight, push: Float, lit: Float, glowColor: Color) {
    val c = light.center
    val cap = light.cap
    val bezel = light.bezel
    // The screen's own light on the cone round it.
    if (lit > 0f) drawCircle(light.glow(glowColor), bezel * 1.6f, c, alpha = lit.coerceAtMost(1f))
    // Its shadow, longer as the screen pushes out toward the light.
    val lift = cap * (0.07f + 0.08f * push.coerceIn(-0.8f, 1.5f))
    translate(c.x + lift, c.y + lift * 1.2f) { drawCircle(light.shadow, bezel * 1.18f, Offset.Zero) }
    drawCircle(light.body, bezel, c)
    // A thin chrome lip, and the glass set down into the bezel.
    drawCircle(light.lip, bezel, c, style = Stroke(bezel * 0.03f))
    drawCircle(light.seat, cap * 1.005f, c, style = Stroke(cap * 0.03f))
}

/** The glass over the screen: a fine pixel grid, a dark edge, a curved reflection and a glint. */
private class ScreenGlass(size: Size, density: Float) {
    val center = Offset(size.width / 2f, size.height / 2f)
    val radius = size.minDimension / 2f
    val grid = SpeakerTiles.pixels(density)
    val vignette = Brush.radialGradient(0.62f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.42f), center = center, radius = radius)
    val reflection = Brush.linearGradient(
        0f to Color.White.copy(alpha = 0.2f), 0.42f to Color.White.copy(alpha = 0.05f), 0.43f to Color.Transparent,
        start = center - Offset(radius, radius), end = center + Offset(radius, radius),
    )
    /** Light bouncing up the glass's lower right edge. */
    val rimLight = Brush.radialGradient(
        0.86f to Color.Transparent, 1f to Color.White.copy(alpha = 0.14f),
        center = center + Offset(radius * 0.06f, radius * 0.06f), radius = radius,
    )

    /** Drawn round the origin and moved into place, as it slides with the screen. */
    val glint = Brush.radialGradient(listOf(Color.White, Color.Transparent), Offset.Zero, radius * 0.12f)
}

/**
 * The Speaker layout's driver, drawn in place of [VinylDisc] with the same contract. While [spin] is on, the cone
 * kicks with the bass of what is playing (or a steady beat when that can't be heard). The cover shows on a small
 * screen in its centre. When it becomes the [current] speaker on a song change ([dropElevation] raised), that
 * screen switches off, the cone draws in, and the new song lands with a kick as the screen comes back on.
 */
@Composable
internal fun SpeakerDriver(
    artwork: Any?,
    trackKey: String,
    palette: Color,
    spin: Boolean,
    modifier: Modifier,
    labelPlacement: ((LayoutCoordinates, () -> Float) -> Unit)?,
    coverAlpha: () -> Float,
    mountTopInset: Int,
    maxDiscBottom: Float?,
    landscape: Boolean,
    dropElevation: () -> Float,
    whole: Boolean,
    current: Boolean,
    /** A look to show instead of the saved one (the appearance page's preview, and Android TV). */
    appearance: SpeakerAppearance? = null,
    /** Centre the speaker in its box (the appearance page's preview). */
    centered: Boolean = false,
    /** The colour the background is showing, so the speaker changes with it. Null: [palette] as it is. */
    tone: (() -> Color)? = null,
) {
    val savedLook by PlayerSettings.speakerAppearance.collectAsStateWithLifecycle()
    val reduced by PlayerSettings.reduceAnimation.collectAsStateWithLifecycle()
    val look = appearance ?: savedLook
    val foreground = com.music.bitchord.ui.rememberIsForeground()
    // Read while drawing, so a colour change redraws the speaker without recomposing it.
    val latestPalette by rememberUpdatedState(palette)
    val latestTone by rememberUpdatedState(tone)
    val shownTone: () -> Color = { latestTone?.invoke() ?: latestPalette }
    val shownColors = remember(look) { derivedStateOf { speakerColors(look, shownTone()) } }
    val motion = remember(trackKey) { SpeakerMotion() }
    // The old song's cover, shown switching off; decided when this one becomes the current speaker.
    val swapFrom = remember(trackKey, current) {
        val memory = SpeakerDeckMemory
        if (current && !reduced && memory.trackKey != null && memory.trackKey != trackKey && dropElevation() > 0.3f) {
            SwapStart(memory.artwork)
        } else {
            null
        }
    }
    val swapT = remember(trackKey, current) { mutableFloatStateOf(if (swapFrom != null) 0f else 1f) }
    val swapping by remember(trackKey, current) { derivedStateOf { swapT.floatValue < 1f } }
    val oldScreenOn by remember(trackKey, current) { derivedStateOf { swapT.floatValue < SpeakerSwap.OFF } }
    val latestSpin by rememberUpdatedState(spin)

    if (current && !centered) {
        DisposableEffect(Unit) {
            speakerColorHold.enter()
            onDispose { speakerColorHold.leave() }
        }
    }
    LaunchedEffect(trackKey, current, swapFrom) {
        if (swapFrom == null) {
            if (current && !centered) speakerColorHold.show(trackKey)
            return@LaunchedEffect
        }
        motion.poke.intValue++
        // A song change can stall the first frames while the new track loads. Give them a moment to flow again, but no
        // longer than that: the title has already changed, and the cover must not trail behind it.
        var last = withFrameNanos { it }
        val waitUntil = last + MAX_SWAP_WAIT_NS
        var smooth = 0
        while (smooth < 3 && last < waitUntil) {
            val now = withFrameNanos { it }
            smooth = if (now - last < 50_000_000L) smooth + 1 else 0
            last = now
        }
        var t = 0f
        var landed = false
        try {
            while (t < 1f) {
                val now = withFrameNanos { it }
                val stepMs = ((now - last) / 1_000_000f).coerceIn(0f, MAX_SWAP_STEP_MS)
                last = now
                t = (t + stepMs / SWAP_MS).coerceAtMost(1f)
                swapT.floatValue = t
                SpeakerStage.glow.floatValue = SpeakerSwap(t).glow
                // The screen is coming back on: the new song's colours come in with it.
                if (t >= SpeakerSwap.ON_FROM) speakerColorHold.show(trackKey)
                if (!landed && t >= SpeakerSwap.LANDS) {
                    landed = true
                    motion.spring.kick(SpeakerSwap.KICK)
                    motion.joltStart = now
                    motion.ripples.emit(now, 1f)
                    motion.ripples.emit(now + 90_000_000L, 0.8f)
                }
            }
        } finally {
            swapT.floatValue = 1f
            SpeakerStage.glow.floatValue = 1f
        }
    }

    val motionAllowed = look.moveWithMusic && !reduced
    val listening = spin && motionAllowed && current && foreground
    if (listening) {
        DisposableEffect(Unit) {
            PlayerPlatform.host.setVisualizerActive(true)
            onDispose { PlayerPlatform.host.setVisualizerActive(false) }
        }
    }
    // The cone's clock. It runs while the music moves the cone, and wakes for a song change or a tap; once the cone
    // has rung out and nothing else is going on, it stops.
    LaunchedEffect(spin, motionAllowed, reduced, foreground, current, trackKey, motion.poke.intValue) {
        if (!foreground || reduced) {
            motion.spring.reset()
            motion.follower.reset()
            motion.excursion.floatValue = 0f
            motion.screen.floatValue = 0f
            if (current) SpeakerStage.jolt.floatValue = 0f
            return@LaunchedEffect
        }
        var previous = withInfiniteAnimationFrameNanos { it }
        var lastHeard = previous
        var seconds = 0f
        try {
            while (true) {
                val now = withInfiniteAnimationFrameNanos { it }
                val dt = ((now - previous) / 1e9f).coerceIn(0f, 0.05f)
                previous = now
                seconds += dt
                val swap = SpeakerSwap(swapT.floatValue)
                val playing = latestSpin && motionAllowed
                var rest = swap.anticipation
                if (playing) rest += speakerBreath(seconds) * swap.powerDown
                if (playing && swap.powerDown > 0.5f) {
                    val bass = if (current) PlayerPlatform.host.readVisualizerBass() else -1f
                    val kick = if (bass >= 0f) {
                        lastHeard = now
                        val k = motion.beat.feed(bass, dt)
                        rest += motion.beat.sway * swap.powerDown
                        k
                    } else if (now - lastHeard > UNHEARD_NS && speakerFallbackBeat(seconds - dt, seconds)) {
                        speakerFallbackKick(seconds)
                    } else 0f
                    if (kick > 0f) {
                        motion.spring.kick(kick * swap.powerDown)
                        if (kick >= 0.6f) motion.ripples.emit(now, kick)
                    }
                }
                motion.spring.step(dt, rest)
                motion.follower.step(dt, motion.spring.pos)
                motion.show()
                val jolt = if (motion.joltStart == 0L) 0f else exp(-(now - motion.joltStart) / JOLT_NS).let { if (it < 0.01f) 0f else it }
                if (current) SpeakerStage.jolt.floatValue = jolt
                val ringing = motion.ripples.alive(now)
                if (ringing) motion.rippleTick.longValue = now
                if (!playing && motion.spring.settled && motion.follower.settled && !ringing && jolt == 0f && swapT.floatValue >= 1f) {
                    motion.excursion.floatValue = 0f
                    motion.screen.floatValue = 0f
                    break
                }
            }
        } finally {
            // Leaving mid-kick must not leave the cabinet (and the arc drawn over it) out of place.
            if (current) SpeakerStage.jolt.floatValue = 0f
        }
    }

    // Taps on the cone come from the seek arc's layer above it; only the speaker on show answers them.
    LaunchedEffect(current, reduced, motion) {
        if (!current) return@LaunchedEffect
        var first = true
        snapshotFlow { SpeakerStage.punch.value }.collect { punch ->
            if (first) {
                first = false
                return@collect
            }
            if (punch == null) return@collect
            if (reduced) {
                motion.flash.snapTo(1f)
                motion.flash.animateTo(0f, tween(150))
                return@collect
            }
            val now = withFrameNanos { it }
            motion.spring.kick(1.2f * punch.strength)
            motion.ripples.emit(now, punch.strength, punch.x, punch.y)
            motion.rippleTick.longValue = now
            motion.poke.intValue++
        }
    }

    if (current && !swapping) SideEffect {
        SpeakerDeckMemory.trackKey = trackKey
        SpeakerDeckMemory.artwork = artwork
    }

    val excursion: () -> Float = { motion.excursion.floatValue }
    val screenPush: () -> Float = { motion.screen.floatValue }
    val jolted: () -> Float = { if (current) SpeakerStage.jolt.floatValue else 0f }
    val density = LocalDensity.current
    val glowColor: () -> Color = { lerp(shownTone().takeUnless { it == Color.Unspecified } ?: Color.White, Color.White, 0.25f) }
    BoxWithConstraints(modifier) {
        val area = with(density) { Size(maxWidth.toPx(), maxHeight.toPx()) }
        // The same object until the layout changes, so the pictures below are not drawn again for nothing.
        val g = remember(area, mountTopInset, maxDiscBottom, landscape, whole, centered, look.fullSpeaker) {
            SpeakerGeometry(area, mountTopInset, maxDiscBottom, landscape, whole, centered, look.fullSpeaker)
        }
        SideEffect {
            motion.coneRadius = g.coneRadius
            motion.capRadius = g.capRadius
        }
        fun joltLayer(pivot: Offset) = Modifier.graphicsLayer {
            val j = jolted()
            if (j > 0f && size.width > 0f && size.height > 0f) {
                transformOrigin = TransformOrigin(pivot.x / size.width, pivot.y / size.height)
                scaleX = 1f + 0.012f * j
                scaleY = 1f + 0.012f * j
                translationY = 2.dp.toPx() * j
            } else {
                scaleX = 1f
                scaleY = 1f
                translationY = 0f
            }
        }
        if (g.radius > 0f) {
            if (!centered) {
                Box(
                    Modifier.fillMaxSize().then(joltLayer(g.center)).drawWithCache {
                        val shadow = speakerShadow(g)
                        onDrawBehind { drawCircle(shadow, g.radius * 1.22f, g.center + Offset(g.radius * 0.06f, g.radius * 0.24f)) }
                    },
                )
            }
            // Kept as a picture, with a pixel to spare for its soft edge: it is a lot to draw and it never moves.
            val left = floor(g.center.x - g.radius).toInt() - 1
            val top = floor(g.center.y - g.radius).toInt() - 1
            val middle = g.center - Offset(left.toFloat(), top.toFloat())
            Box(
                Modifier
                    .squareAt(left, top, ceil(g.radius * 2f).toInt() + 3)
                    .then(joltLayer(middle))
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithCache {
                        val grain = SpeakerGrain.brush()
                        onDrawBehind { drawSpeakerFrame(g, middle, shownColors.value, grain) }
                    },
            )
        }
        Box(
            Modifier.fillMaxSize().then(joltLayer(g.center)).drawWithCache {
                val frame = SpeakerGeometry(size, mountTopInset, maxDiscBottom, landscape, whole, centered, look.fullSpeaker)
                val light = SurroundLight(frame.center)
                val grain = SpeakerGrain.brush()
                onDrawBehind {
                    if (frame.radius <= 0f) return@onDrawBehind
                    val glow = SpeakerStage.glow.floatValue.takeIf { current } ?: 1f
                    drawSpeakerSurround(frame, shownColors.value, light, grain, excursion(), glow)
                }
            },
        )
        if (g.radius > 0f && g.capRadius >= 1f) {
            val coneR = with(density) { g.coneRadius.toDp() }
            val capR = with(density) { g.capRadius.toDp() }
            val coneLeft = with(density) { (g.center.x - g.coneRadius).toDp() }
            val coneTop = with(density) { (g.center.y - g.coneRadius).toDp() }
            Box(
                Modifier
                    .offset(x = coneLeft, y = coneTop)
                    .wrapContentSize(Alignment.TopStart, unbounded = true)
                    .requiredSize(coneR * 2)
                    .graphicsLayer {
                        val s = (1f + CONE_TRAVEL * excursion()) * (1f + 0.012f * jolted())
                        scaleX = s
                        scaleY = s
                        translationY = 2.dp.toPx() * jolted()
                    },
            ) {
                // Kept as a picture that the layer above stretches, so its ridges and finish are not drawn again as it moves.
                Box(
                    Modifier.fillMaxSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithCache {
                        if (size.minDimension <= 0f) return@drawWithCache onDrawBehind {}
                        val texture = ConeTexture(size, look.finish, density.density)
                        val grain = SpeakerGrain.brush()
                        onDrawBehind { drawSpeakerCone(texture, shownColors.value, look.finish, grain, density.density) }
                    },
                )
                // Rings of air across the cone, and a little more light on it as it pushes out.
                Box(
                    Modifier.fillMaxSize().drawWithCache {
                        if (size.minDimension <= 0f) return@drawWithCache onDrawBehind {}
                        val c = Offset(size.width / 2f, size.height / 2f)
                        val rc = size.minDimension / 2f
                        val cap = rc * SPEAKER_CAP_FRACTION / SPEAKER_CONE_FRACTION * BEZEL
                        val clip = Path().apply { addOval(Rect(c, rc)) }
                        val sheen = lobes(c, floatArrayOf(LIGHT - 5f, AWAY - 5f), 0.16f)
                        // Drawn in, the cone is deeper, so it darkens toward its centre and along its edge.
                        val depth = Brush.radialGradient(
                            cap / rc to Color.Black, 0.8f to Color.Black.copy(alpha = 0.25f), 1f to Color.Black.copy(alpha = 0.6f),
                            center = c, radius = rc,
                        )
                        onDrawBehind {
                            val push = excursion()
                            if (push > 0.02f) drawCircle(sheen, rc, c, alpha = push.coerceAtMost(1f))
                            if (push < -0.02f) drawCircle(depth, rc, c, alpha = (-0.7f * push).coerceAtMost(0.5f))
                            val now = motion.rippleTick.longValue
                            val ripples = motion.ripples
                            if (now == 0L || !ripples.alive(now)) return@onDrawBehind
                            for (i in ripples.start.indices) {
                                val start = ripples.start[i]
                                if (start == 0L) continue
                                val age = (now - start).toFloat() / RIPPLE_NS
                                if (age < 0f || age >= 1f) continue
                                if (ripples.x[i] == 0f && ripples.y[i] == 0f) {
                                    // Ends just inside the rim, so it needs no clip.
                                    drawRipple(c, cap + (rc - cap - 3.dp.toPx()) * age, age, ripples.strength[i])
                                } else {
                                    val at = c + Offset(ripples.x[i], ripples.y[i]) * rc
                                    clipPath(clip) { drawRipple(at, 4.dp.toPx() + rc * 0.8f * age, age, ripples.strength[i]) }
                                }
                            }
                        }
                    },
                )
                // The screen in the centre: bezel and glow, the cover, then the glass.
                val screenLift: Modifier = Modifier.graphicsLayer {
                    // Inside the cone's own layer: take the cone's scale out and put the screen's, a moment behind, in.
                    val s = (1f + (CONE_TRAVEL + SCREEN_TRAVEL) * screenPush()) / (1f + CONE_TRAVEL * excursion())
                    scaleX = s
                    scaleY = s
                }
                val lit: () -> Float = {
                    val t = swapT.floatValue
                    if (t >= 1f) 1f else SpeakerSwap(t).let { if (t < SpeakerSwap.OFF) it.screenOld else it.screenNew }
                }
                Box(
                    Modifier.align(Alignment.Center).requiredSize(capR * 2 * SCREEN_BOX).then(screenLift).drawWithCache {
                        if (size.minDimension <= 0f) return@drawWithCache onDrawBehind {}
                        val light = BezelLight(Offset(size.width / 2f, size.height / 2f), size.minDimension / 2f / SCREEN_BOX)
                        onDrawBehind { drawScreenBezel(light, screenPush(), lit() * coverAlpha(), glowColor()) }
                    },
                )
                Box(
                    Modifier.align(Alignment.Center).requiredSize(capR * 2)
                        .then(
                            if (labelPlacement == null) Modifier else Modifier.onGloballyPositioned { labelPlacement(it, FlatCap) },
                        )
                        .then(screenLift)
                        .graphicsLayer { alpha = coverAlpha() }
                        .clip(CircleShape)
                        .drawWithCache {
                            onDrawWithContent {
                                drawContent()
                                val t = swapT.floatValue
                                val on = if (t >= 1f) 1f else SpeakerSwap(t).screenNew
                                if (on < 1f) drawRect(Color.Black.copy(alpha = 1f - on))
                            }
                        },
                ) { LayoutArtwork(artwork, Modifier.fillMaxSize()) }
                // The old song's cover, on top until its screen has gone dark.
                if (swapping && oldScreenOn && swapFrom != null) {
                    Box(
                        Modifier.align(Alignment.Center).requiredSize(capR * 2).then(screenLift).clip(CircleShape).drawWithCache {
                            onDrawWithContent {
                                drawContent()
                                drawRect(Color.Black.copy(alpha = 1f - SpeakerSwap(swapT.floatValue).screenOld))
                            }
                        },
                    ) { LayoutArtwork(swapFrom.artwork, Modifier.fillMaxSize()) }
                }
                Box(
                    Modifier.align(Alignment.Center).requiredSize(capR * 2).then(screenLift).clip(CircleShape).drawWithCache {
                        if (size.minDimension <= 0f) return@drawWithCache onDrawBehind {}
                        val glass = ScreenGlass(size, density.density)
                        onDrawBehind {
                            val c = glass.center
                            val r = glass.radius
                            drawCircle(glass.grid, r, c)
                            drawCircle(glass.vignette, r, c)
                            // The reflection slides a little as the screen moves toward the light.
                            val shift = 4.dp.toPx() * screenPush()
                            translate(-shift, -shift) { drawCircle(glass.reflection, r * 1.2f, c) }
                            drawCircle(glass.rimLight, r, c)
                            val glint = c - Offset(r * 0.48f, r * 0.52f) - Offset(shift, shift)
                            val bright = (0.55f + 0.25f * screenPush().coerceIn(0f, 1f) + 0.45f * motion.flash.value).coerceAtMost(1f)
                            translate(glint.x, glint.y) { drawCircle(glass.glint, r * 0.12f, Offset.Zero, alpha = bright) }
                            val flash = motion.flash.value
                            if (flash > 0f) drawCircle(Color.White.copy(alpha = 0.18f * flash), r, c)
                        }
                    },
                )
            }
        }
    }
}

/** A square [side] pixels across, [left] and [top] pixels into its parent whichever way the language reads. */
private fun Modifier.squareAt(left: Int, top: Int, side: Int): Modifier = layout { measurable, constraints ->
    val placed = measurable.measure(Constraints.fixed(side, side))
    layout(constraints.maxWidth, constraints.maxHeight) { placed.place(left, top) }
}

private class SwapStart(val artwork: Any?)

// The screen does not turn, so the cover flying to the mini player leaves it upright.
private val FlatCap: () -> Float = { 0f }

/** A small speaker in [appearance]'s colours and finish, for the appearance page's finish tiles. */
@Composable
internal fun SpeakerFinishSwatch(appearance: SpeakerAppearance, palette: Color, modifier: Modifier) {
    val colors = remember(appearance, palette) { speakerColors(appearance, palette) }
    val density = LocalDensity.current.density
    Box(
        modifier.drawWithCache {
            val g = SpeakerGeometry(size, centered = true)
            if (g.radius <= 0f || g.capRadius <= 0f) return@drawWithCache onDrawBehind {}
            val grain = SpeakerGrain.brush()
            val light = SurroundLight(g.center)
            val coneSize = Size(g.coneRadius * 2f, g.coneRadius * 2f)
            val texture = ConeTexture(coneSize, appearance.finish, density * 0.5f)
            val bezel = BezelLight(g.center, g.capRadius)
            onDrawBehind {
                drawSpeakerFrame(g, g.center, colors, grain)
                drawSpeakerSurround(g, colors, light, grain, 0f)
                translate(g.center.x - g.coneRadius, g.center.y - g.coneRadius) {
                    drawSpeakerCone(texture, colors, appearance.finish, grain, density * 0.5f)
                }
                drawScreenBezel(bezel, 0f, 0f, Color.White)
                drawCircle(Brush.linearGradient(listOf(Color(0xFF23242C), Color(0xFF0A0A0D)), g.center - Offset(g.capRadius, g.capRadius), g.center + Offset(g.capRadius, g.capRadius)), g.capRadius, g.center)
            }
        },
    )
}

/**
 * The Speaker layout's seek arc, drawn in place of the tonearm: a track round the frame with the song's progress
 * and a knob. Dragging along it seeks, and while it does the time shows beside its end (or under the whole speaker). It also lies
 * over the speaker, so it hears taps on the cone and passes them on as punches.
 */
@Composable
internal fun SpeakerScrubber(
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
    whole: Boolean,
    /** A look to follow instead of the saved one (Android TV keeps its own). */
    appearance: SpeakerAppearance? = null,
) {
    val reportSeated by rememberUpdatedState(onNeedleSeated)
    LaunchedEffect(recordLanded, reduced) { reportSeated(recordLanded || reduced) }
    val savedLook by PlayerSettings.speakerAppearance.collectAsStateWithLifecycle()
    val full = (appearance ?: savedLook).fullSpeaker
    var seeking by remember { mutableStateOf(false) }
    val knobGrow by animateFloatAsState(
        if (seeking) 1f else 0f,
        animationSpec = if (reduced) snap() else tween(180),
        label = "speakerKnob",
    )
    // The time shows only while seeking, as on the other deck layouts.
    val timeAlpha by animateFloatAsState(
        if (seeking) 1f else 0f,
        animationSpec = if (reduced) snap() else tween(180),
        label = "speakerSeekTime",
    )
    val accent = LocalPlayerAccent.current
    val arcColor = remember(accent) { lerp(lerp(Color(0xFFC9C6F2), accent, 0.35f), Color.White, 0.2f) }
    val measurer = rememberTextMeasurer()
    val haptics = rememberHaptics()
    val timeStyle = MaterialTheme.typography.labelLarge.copy(
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        shadow = Shadow(Color.Black.copy(alpha = 0.6f), blurRadius = 6f),
    )
    val gesture = Modifier.seekArtwork(
        shown, onScrub, onFinish, onCancel, claimDown = true,
        accepts = { bounds, down, tolerance, _ ->
            SpeakerGeometry(bounds, mountTopInset, maxDiscBottom, landscape, whole, full = full).onArc(down, tolerance * 1.25f)
        },
        along = { _, _, _ -> true },
        fraction = { bounds, _, current, _ ->
            SpeakerGeometry(bounds, mountTopInset, maxDiscBottom, landscape, whole, full = full).progressAt(current)
        },
        onDragging = { seeking = it; onSeeking(it) },
    )
    // A tap on the cone punches it. Nothing is claimed until the finger lifts, so swipes and seeks pass through.
    val punch = Modifier.pointerInput(mountTopInset, maxDiscBottom, landscape, whole, full) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val g = SpeakerGeometry(
                Size(size.width.toFloat(), size.height.toFloat()), mountTopInset, maxDiscBottom, landscape, whole, full = full,
            )
            val strength = g.punchAt(down.position)
            if (strength <= 0f) return@awaitEachGesture
            while (true) {
                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: return@awaitEachGesture
                if (change.isConsumed) return@awaitEachGesture
                if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) return@awaitEachGesture
                if (!change.pressed) {
                    if (change.uptimeMillis - down.uptimeMillis > 500L) return@awaitEachGesture
                    change.consume()
                    haptics.play(if (strength > 0.85f) Haptic.Select else Haptic.Tap)
                    val d = down.position - g.center
                    SpeakerStage.punch.value = SpeakerPunch(d.x / g.coneRadius, d.y / g.coneRadius, strength)
                    return@awaitEachGesture
                }
            }
        }
    }
    Box(
        modifier.then(gesture).then(punch).graphicsLayer {
            // Moves with the cabinet as a new song lands.
            val j = SpeakerStage.jolt.floatValue
            translationY = 2.dp.toPx() * j
        }.drawBehind {
            val g = SpeakerGeometry(size, mountTopInset, maxDiscBottom, landscape, whole, full = full)
            if (g.radius <= 0f) return@drawBehind
            val glow = SpeakerStage.glow.floatValue
            val r = g.arcRadius
            val topLeft = g.center - Offset(r, r)
            val box = Size(r * 2f, r * 2f)
            val start = g.arc.start - 90f
            val sweep = g.arc.sweep
            drawArc(
                Color.Black.copy(alpha = 0.5f), start, sweep, useCenter = false, topLeft = topLeft, size = box,
                style = Stroke(3.5.dp.toPx(), cap = StrokeCap.Round),
            )
            val progress = shown().coerceIn(0f, 1f)
            if (progress > 0f) {
                drawArc(
                    arcColor.copy(alpha = 0.25f * glow), start, sweep * progress, useCenter = false, topLeft = topLeft,
                    size = box, style = Stroke(8.dp.toPx(), cap = StrokeCap.Round),
                )
                drawArc(
                    arcColor.copy(alpha = glow.coerceAtLeast(0.5f)), start, sweep * progress, useCenter = false,
                    topLeft = topLeft, size = box, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round),
                )
            }
            val knob = g.knob(progress)
            drawCircle(Color.Black.copy(alpha = 0.35f), (7.dp + 3.dp * knobGrow).toPx(), knob + Offset(0f, 1.dp.toPx()))
            drawCircle(lerp(arcColor, Color.White, 0.5f), (6.dp + 3.dp * knobGrow).toPx(), knob)
            if (durationMs > 0L && timeAlpha > 0.01f) {
                val elapsed = formatReChordTime((durationMs * progress).toLong())
                val pad = Offset(8.dp.toPx(), 3.dp.toPx())
                val both = measurer.measure("$elapsed / ${formatReChordTime(durationMs)}", timeStyle)
                val at: Offset
                val label = if (full) {
                    // In the gap at the bottom of the ring, like the readout under a knob.
                    // The gap's width: the chord between the arc's two ends, less the pill's sides and a held knob at each end.
                    val room = 2f * r * sin((180f + g.arc.start) / 180f * PI.toFloat()) - 2f * (pad.x + 9.dp.toPx())
                    val chosen = both.takeIf { it.size.width <= room } ?: measurer.measure(elapsed, timeStyle)
                    val bottom = g.pointAt(180f, r)
                    at = Offset(bottom.x - chosen.size.width / 2f, bottom.y - chosen.size.height / 2f)
                    chosen
                } else {
                    val end = g.pointAt(g.arc.end, r)
                    val left = end.x + 14.dp.toPx()
                    val room = size.width - left - 8.dp.toPx()
                    // Where both times don't fit beside the arc (a narrow pane, large text, long songs), show only the elapsed one.
                    val chosen = both.takeIf { it.size.width <= room } ?: measurer.measure(elapsed, timeStyle)
                    at = Offset(
                        left.coerceAtMost(size.width - chosen.size.width - pad.x - 4.dp.toPx()),
                        (end.y - chosen.size.height / 2f).coerceIn(pad.y, (size.height - chosen.size.height - pad.y).coerceAtLeast(pad.y)),
                    )
                    chosen
                }
                // Over a light cone or colour, the time sits on a dark pill so it stays readable.
                val pill = Size(label.size.width + pad.x * 2f, label.size.height + pad.y * 2f)
                drawRoundRect(
                    Color.Black.copy(alpha = 0.6f * timeAlpha), at - pad, pill,
                    androidx.compose.ui.geometry.CornerRadius(pill.height / 2f),
                )
                drawText(label, Color.White.copy(alpha = 0.95f * timeAlpha), topLeft = at)
            }
        },
    )
}
