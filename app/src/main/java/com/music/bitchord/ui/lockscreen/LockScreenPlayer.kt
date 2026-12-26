package com.music.bitchord.ui.lockscreen

import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChangeIgnoreConsumed
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import coil3.compose.AsyncImage
import com.music.bitchord.R
import com.music.bitchord.data.canvas.CanvasArtwork
import com.music.bitchord.data.canvas.CanvasRepository
import com.music.bitchord.data.canvas.CanvasSource
import com.music.bitchord.data.model.PLAYER_ART_PX
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.feature.localmusic.data.LocalFavoritesStore
import com.music.bitchord.playback.PlayerState
import com.music.bitchord.playback.rememberMediaController
import com.music.bitchord.playback.rememberPlayerState
import com.music.bitchord.ui.components.optimizedHazeEffect
import com.music.bitchord.ui.icons.BitChordIcons
import com.music.bitchord.ui.player.CanvasArtworkPlayer
import com.music.bitchord.ui.theme.rememberSongArtworkUrl
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.HazeEffectScope
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeSource
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.ceil

private val LockScreenInk = Color.White
private val LockScreenCardShape = RoundedCornerShape(30.dp)
private val LockScreenUnlockDistance = 110.dp
private const val LOCK_SCREEN_FLING_DP_S = 900f
private const val LOCK_SCREEN_ART_FADE = 0.42f
private const val LOCK_SCREEN_ART_TOP_FADE = 0.2f
private const val CLOCK_FEATURES = "case"

/** The BitChord lock-screen layout: full-bleed cover, clock, frosted transport card and glass quick actions. */
@OptIn(UnstableApi::class, ExperimentalHazeApi::class)
@Composable
internal fun LockScreenPlayer(
    torchAvailable: Boolean,
    torchOn: Boolean,
    onToggleTorch: () -> Unit,
    onOpenApp: () -> Unit,
    onOpenCamera: () -> Unit,
    onUnlock: () -> Unit,
    onBackToSystemLock: () -> Unit,
) {
    val controller = rememberMediaController()
    val playback = rememberPlayerState(controller)
    val song = playback.song
    val largeClock by AppSettings.lockScreenLargeClock.collectAsStateWithLifecycle()
    val animatedArtwork by AppSettings.lockScreenAnimatedArtwork.collectAsStateWithLifecycle()
    val animatedCanvasEnabled by AppSettings.animatedCanvas.collectAsStateWithLifecycle()
    val tallArtwork by AppSettings.lockScreenTallArtwork.collectAsStateWithLifecycle()
    val quickActions by AppSettings.lockScreenQuickActions.collectAsStateWithLifecycle()
    val cameraAction by AppSettings.lockScreenCameraAction.collectAsStateWithLifecycle()
    val artworkUrl = rememberSongArtworkUrl(song, PLAYER_ART_PX)
    val context = LocalContext.current
    val density = LocalDensity.current
    val touchSlop = LocalViewConfiguration.current.touchSlop
    val haze = remember { HazeState() }
    var canvas by remember(song?.videoId) {
        mutableStateOf<CanvasArtwork?>(song?.let { CanvasRepository.cached(it) })
    }
    var canvasRendered by remember(canvas?.url) { mutableStateOf(false) }
    var cardTop by remember { mutableStateOf(0.dp) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    var unlockRequested by remember { mutableStateOf(false) }
    val lift = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val unlockPx = with(density) { LockScreenUnlockDistance.toPx() }

    LaunchedEffect(song?.videoId, animatedArtwork, animatedCanvasEnabled) {
        canvas = null
        canvasRendered = false
        val current = song ?: return@LaunchedEffect
        if (!animatedArtwork || !animatedCanvasEnabled ||
            !current.localUri.isNullOrBlank() || !current.localPath.isNullOrBlank()
        ) return@LaunchedEffect
        canvas = CanvasRepository.cached(current) ?: CanvasRepository.canvasFor(current)
    }
    BackHandler(onBack = onBackToSystemLock)

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(unlockPx) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (unlockRequested) return@awaitEachGesture
                    var dx = 0f
                    var dy = 0f
                    var claimed = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        if (!claimed && change.isConsumed) return@awaitEachGesture
                        val delta = change.positionChangeIgnoreConsumed()
                        dx += delta.x
                        dy += delta.y
                        if (!claimed && -dy > touchSlop && abs(dy) > abs(dx) * 1.2f) claimed = true
                        if (claimed) {
                            change.consume()
                            scope.launch { lift.snapTo(dy.coerceAtMost(0f)) }
                        }
                    }
                    if (!claimed) return@awaitEachGesture
                    if (-lift.value >= unlockPx) {
                        unlockRequested = true
                        scope.launch { lift.animateTo(-size.height * 0.22f, tween(220, easing = FastOutSlowInEasing)) }
                        onUnlock()
                    } else {
                        scope.launch { lift.animateTo(0f, spring(dampingRatio = 0.82f, stiffness = 420f)) }
                    }
                }
            },
    ) {
        val screenWidth = maxWidth
        val screenHeight = maxHeight
        val screenHeightPx = with(density) { screenHeight.toPx() }
        val artworkHeight = minOf(if (tallArtwork) screenWidth * (4f / 3f) else screenWidth, screenHeight)
        val artworkTop = if (cardTop > 0.dp) {
            (cardTop / 2 - artworkHeight / 2).coerceIn(0.dp, (screenHeight - artworkHeight).coerceAtLeast(0.dp))
        } else {
            (screenHeight - artworkHeight).coerceAtLeast(0.dp) / 2
        }
        val liveCanvas = canvas
        val isSpotifyCanvas = liveCanvas?.source == CanvasSource.SPOTIFY
        val coverAlpha by animateFloatAsState(
            targetValue = if (canvasRendered) 0f else 1f,
            animationSpec = tween(450),
            label = "lockScreenStillArtwork",
        )

        Box(
            Modifier
                .fillMaxSize()
                .hazeSource(haze)
                .graphicsLayer {
                    translationY = lift.value
                    alpha = 1f - (-lift.value / (screenHeightPx * 0.35f).coerceAtLeast(1f)).coerceIn(0f, 1f) * 0.75f
                },
        ) {
            if (artworkUrl != null) {
                AsyncImage(
                    model = artworkUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .blur(48.dp, BlurredEdgeTreatment.Unbounded)
                        .graphicsLayer { alpha = 0.62f },
                )
            }
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.18f),
                            0.42f to Color.Black.copy(alpha = 0.30f),
                            1f to Color.Black.copy(alpha = 0.58f),
                        ),
                    ),
            )

            if (artworkUrl != null && coverAlpha > 0.001f) {
                AsyncImage(
                    model = artworkUrl,
                    contentDescription = stringResource(R.string.lock_screen_artwork),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .offset(y = artworkTop)
                        .fillMaxWidth()
                        .height(artworkHeight)
                        .graphicsLayer {
                            alpha = coverAlpha
                            compositingStrategy = CompositingStrategy.Offscreen
                        }
                        .lockScreenEdgeFade(LOCK_SCREEN_ART_TOP_FADE, LOCK_SCREEN_ART_FADE),
                )
            }
            liveCanvas?.let { animated ->
                val canvasModifier = if (isSpotifyCanvas) {
                    Modifier.fillMaxSize()
                } else {
                    Modifier.offset(y = artworkTop).fillMaxWidth().height(artworkHeight)
                }
                CanvasArtworkPlayer(
                    canvas = animated,
                    isPlaying = playback.isPlaying,
                    onRenderedChanged = { canvasRendered = it },
                    bottomFade = if (isSpotifyCanvas) 0f else LOCK_SCREEN_ART_FADE *
                        (screenWidth / artworkHeight).coerceAtMost(1f),
                    modifier = canvasModifier,
                )
            }

            val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(statusTop + if (largeClock) 168.dp else 96.dp)
                    .lockScreenGlass(haze, LockScreenEdgeGlass) {
                        mask = Brush.verticalGradient(
                            0f to Color.Black,
                            0.58f to Color.Black.copy(alpha = 0.62f),
                            1f to Color.Transparent,
                        )
                    }
                    .background(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.24f), 1f to Color.Transparent)),
            )
            if (isSpotifyCanvas && canvasRendered) {
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(screenHeight * 0.42f)
                        .lockScreenGlass(haze, LockScreenEdgeGlass) {
                            mask = Brush.verticalGradient(0f to Color.Transparent, 0.42f to Color.Black, 1f to Color.Black)
                        }
                        .background(Brush.verticalGradient(0f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.36f))),
                )
            }

            Column(
                Modifier
                    .align(Alignment.TopCenter)
                    .widthIn(max = 520.dp)
                    .fillMaxSize()
                    .padding(bottom = 27.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    LockScreenClock(
                        large = largeClock,
                        haze = haze,
                        modifier = Modifier.align(Alignment.TopCenter).padding(top = statusTop + 42.dp),
                    )
                }
                if (song != null) {
                    LockScreenMediaCard(
                        song = song,
                        playback = playback,
                        controller = controller,
                        haze = haze,
                        onTopChanged = { cardTop = it },
                    )
                    Spacer(Modifier.height(19.dp))
                }
                if (quickActions) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 49.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (torchAvailable) {
                            LockScreenQuickAction(
                                icon = rememberVectorPainter(Icons.Rounded.FlashOn),
                                iconSize = DpSize(22.dp, 22.dp),
                                description = stringResource(R.string.lock_screen_flashlight),
                                active = torchOn,
                                haze = haze,
                                onClick = onToggleTorch,
                            )
                        } else {
                            Spacer(Modifier.size(QUICK_ACTION_SIZE))
                        }
                        LockScreenQuickAction(
                            icon = if (cameraAction) rememberVectorPainter(Icons.Rounded.CameraAlt)
                            else painterResource(R.drawable.ic_logo),
                            iconSize = if (cameraAction) DpSize(23.dp, 23.dp) else DpSize(28.dp, 18.dp),
                            description = stringResource(if (cameraAction) R.string.lock_screen_camera else R.string.lock_screen_open_app),
                            active = false,
                            haze = haze,
                            onClick = if (cameraAction) onOpenCamera else onOpenApp,
                        )
                    }
                } else {
                    Spacer(Modifier.height(QUICK_ACTION_SIZE))
                }
            }

            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 8.dp)
                    .width(140.dp)
                    .height(5.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .graphicsLayer { translationY = lift.value * 0.4f },
            )
        }
    }
}

@Composable
private fun LockScreenMediaCard(
    song: Song,
    playback: PlayerState,
    controller: MediaController?,
    haze: HazeState,
    onTopChanged: (Dp) -> Unit,
) {
    val favoriteIds by LocalFavoritesStore.favoriteIds.collectAsStateWithLifecycle()
    val favoriteUsesStar by AppSettings.favoriteUsesStar.collectAsStateWithLifecycle()
    val density = LocalDensity.current
    val favoriteId = song.localUri?.takeIf(String::isNotBlank) ?: song.videoId
    val liked = favoriteId in favoriteIds || song.videoId in favoriteIds
    var scrubbing by remember(song.videoId) { mutableStateOf(false) }
    var scrubFraction by remember(song.videoId) { mutableFloatStateOf(0f) }
    val duration = playback.durationMs.coerceAtLeast(0L)
    val liveFraction = if (duration > 0L) {
        (playback.position.positionMs.toFloat() / duration).coerceIn(0f, 1f)
    } else {
        0f
    }
    val shownFraction = if (scrubbing) scrubFraction else liveFraction

    Column(
        Modifier
            .padding(horizontal = 13.dp)
            .fillMaxWidth()
            .clip(LockScreenCardShape)
            .lockScreenGlass(haze, LockScreenCardGlass)
            .border(
                0.8.dp,
                Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.30f), Color.White.copy(alpha = 0.12f))),
                LockScreenCardShape,
            )
            .onGloballyPositioned { onTopChanged(with(density) { it.positionInParent().y.toDp() }) }
            .padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = song.title.ifBlank { stringResource(R.string.lock_screen_no_track) },
            color = Color.White,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = song.artist.ifBlank { stringResource(R.string.lock_screen_player) },
            color = Color.White.copy(alpha = 0.58f),
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                formatTime((duration * shownFraction).toLong()),
                color = Color.White.copy(alpha = 0.76f),
                fontSize = 12.sp,
                modifier = Modifier.widthIn(min = 36.dp),
            )
            Slider(
                value = shownFraction,
                onValueChange = {
                    scrubbing = true
                    scrubFraction = it
                },
                onValueChangeFinished = {
                    if (duration > 0L) controller?.seekTo((duration * scrubFraction).toLong())
                    scrubbing = false
                },
                enabled = controller != null && duration > 0L,
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = Color.White.copy(alpha = 0.9f),
                    inactiveTrackColor = Color.White.copy(alpha = 0.26f),
                    activeTickColor = Color.Transparent,
                    inactiveTickColor = Color.Transparent,
                ),
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp).height(28.dp),
            )
            Text(
                "-" + formatTime((duration * (1f - shownFraction)).toLong()),
                color = Color.White.copy(alpha = 0.76f),
                fontSize = 12.sp,
                textAlign = TextAlign.End,
                modifier = Modifier.widthIn(min = 40.dp),
            )
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = {
                    if (liked) {
                        LocalFavoritesStore.removeFavorite(favoriteId)
                        if (song.videoId != favoriteId) LocalFavoritesStore.removeFavorite(song.videoId)
                    } else {
                        LocalFavoritesStore.addFavorite(favoriteId, song)
                    }
                },
                modifier = Modifier.size(46.dp),
            ) {
                Icon(
                    when {
                        favoriteUsesStar && liked -> BitChordIcons.StarFilled
                        favoriteUsesStar -> BitChordIcons.Star
                        liked -> BitChordIcons.HeartFilled
                        else -> BitChordIcons.Heart
                    },
                    contentDescription = stringResource(if (liked) R.string.remove_from_liked else R.string.like),
                    tint = Color.White,
                    modifier = Modifier.size(24.dp),
                )
            }
            LockScreenTransportButton(
                icon = Icons.Rounded.SkipPrevious,
                description = stringResource(R.string.widget_previous),
                size = 28.dp,
                enabled = controller != null,
            ) { controller?.seekToPreviousMediaItem() }
            LockScreenTransportButton(
                icon = if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                description = stringResource(if (playback.isPlaying) R.string.pause else R.string.play),
                size = 40.dp,
                enabled = controller != null,
            ) {
                controller?.let {
                    if (it.isPlaying) it.pause() else {
                        if (it.playbackState == Player.STATE_ENDED) it.seekTo(0L)
                        if (it.playbackState == Player.STATE_IDLE) it.prepare()
                        it.play()
                    }
                }
            }
            LockScreenTransportButton(
                icon = Icons.Rounded.SkipNext,
                description = stringResource(R.string.widget_next),
                size = 28.dp,
                enabled = controller != null && playback.hasNext,
            ) { controller?.seekToNextMediaItem() }
            Spacer(Modifier.size(46.dp))
        }
    }
}

@Composable
private fun LockScreenTransportButton(
    icon: ImageVector,
    description: String,
    size: Dp,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(50.dp)) {
        Icon(icon, description, tint = Color.White.copy(alpha = if (enabled) 1f else 0.38f), modifier = Modifier.size(size))
    }
}

private val QUICK_ACTION_SIZE = 52.dp

@Composable
private fun LockScreenQuickAction(
    icon: Painter,
    iconSize: DpSize,
    description: String,
    active: Boolean,
    haze: HazeState,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .size(QUICK_ACTION_SIZE)
            .clip(CircleShape)
            .then(if (active) Modifier.background(Color.White) else Modifier.lockScreenGlass(haze, LockScreenButtonGlass))
            .border(0.8.dp, Color.White.copy(alpha = if (active) 0f else 0.18f), CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = androidx.compose.material3.ripple(color = if (active) Color.Black else Color.White),
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = icon,
            contentDescription = description,
            tint = if (active) Color.Black else Color.White.copy(alpha = 0.9f),
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
private fun LockScreenClock(large: Boolean, haze: HazeState, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
            delay((60 - now.second) * 1_000L - now.nano / 1_000_000L + 50L)
        }
    }
    val locale = Locale.getDefault()
    val timeFormat = remember(locale) {
        DateTimeFormatter.ofPattern(if (DateFormat.is24HourFormat(context)) "H:mm" else "h:mm", locale)
    }
    val dateFormat = remember(locale, large) {
        DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "EEEMMMd"), locale)
    }
    val family = androidx.compose.material3.MaterialTheme.typography.titleLarge.fontFamily
    if (large) {
        Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = now.format(dateFormat),
                style = TextStyle(fontFamily = family, fontSize = 23.sp, fontWeight = FontWeight.Bold),
                color = Color.White.copy(alpha = 0.84f),
            )
            GlassClockText(
                text = now.format(timeFormat),
                style = TextStyle(
                    fontFamily = family,
                    fontSize = 104.sp,
                    lineHeight = 104.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-2).sp,
                    fontFeatureSettings = CLOCK_FEATURES,
                    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both),
                ),
                haze = haze,
                modifier = Modifier.padding(top = 10.dp),
            )
        }
    } else {
        Row(modifier, verticalAlignment = Alignment.Bottom) {
            Text(
                text = now.format(timeFormat),
                style = TextStyle(fontFamily = family, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold, fontFeatureSettings = CLOCK_FEATURES),
                color = Color.White.copy(alpha = 0.88f),
            )
            Spacer(Modifier.width(22.dp))
            Text(
                text = now.format(dateFormat),
                style = TextStyle(fontFamily = family, fontSize = 25.sp, fontWeight = FontWeight.Bold),
                color = Color.White.copy(alpha = 0.82f),
            )
        }
    }
}

private class GlassClockGlyphs(val path: Path, val size: IntSize)

@Composable
private fun GlassClockText(text: String, style: TextStyle, haze: HazeState, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    val fonts = LocalFontFamilyResolver.current
    val typeface = remember(style.fontFamily, style.fontWeight, fonts) {
        fonts.resolve(style.fontFamily, style.fontWeight ?: FontWeight.Normal).value as? Typeface
    }
    val glyphs = remember(text, style, typeface, density) {
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = with(density) { style.fontSize.toPx() }
            fontFeatureSettings = style.fontFeatureSettings
        }
        val outline = android.graphics.Path()
        paint.getTextPath(text, 0, text.length, 0f, 0f, outline)
        val ink = RectF()
        outline.computeBounds(ink, true)
        outline.offset(-ink.left, -ink.top)
        GlassClockGlyphs(
            outline.asComposePath(),
            IntSize(ceil(ink.width()).toInt().coerceAtLeast(1), ceil(ink.height()).toInt().coerceAtLeast(1)),
        )
    }
    val shape = remember(glyphs) { GenericShape { _, _ -> addPath(glyphs.path) } }
    val size = with(density) { DpSize(glyphs.size.width.toDp(), glyphs.size.height.toDp()) }
    Box(modifier.size(size)) {
        Canvas(
            Modifier.matchParentSize().graphicsLayer {
                translationY = 2.dp.toPx()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val radius = 10.dp.toPx()
                    renderEffect = BlurEffect(radius, radius, TileMode.Decal)
                }
            },
        ) { drawPath(glyphs.path, Color.Black.copy(alpha = 0.18f)) }
        Box(Modifier.matchParentSize().clip(shape).lockScreenGlass(haze, LockScreenClockGlass))
        Box(Modifier.matchParentSize().clip(shape)) {
            Canvas(
                Modifier.matchParentSize().graphicsLayer {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        val radius = 3.dp.toPx()
                        renderEffect = BlurEffect(radius, radius, TileMode.Decal)
                    }
                },
            ) {
                drawPath(
                    glyphs.path,
                    brush = Brush.verticalGradient(
                        0f to Color.White.copy(alpha = 0.45f),
                        0.5f to Color.White.copy(alpha = 0.1f),
                        1f to Color.White.copy(alpha = 0.26f),
                    ),
                    style = Stroke(width = 3.dp.toPx()),
                )
            }
        }
    }
}

@OptIn(ExperimentalHazeApi::class)
private fun Modifier.lockScreenGlass(
    haze: HazeState,
    style: HazeStyle,
    block: (HazeEffectScope.() -> Unit)? = null,
): Modifier = optimizedHazeEffect(haze, style) {
    canDrawArea = { true }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) blurEnabled = true
    block?.invoke(this)
}

private val LockScreenEdgeGlass = HazeStyle(
    backgroundColor = Color.Transparent,
    tints = emptyList(),
    blurRadius = 36.dp,
    noiseFactor = 0f,
    fallbackTint = HazeTint(Color.Black.copy(alpha = 0.25f)),
)

private val LockScreenCardGlass = HazeStyle(
    backgroundColor = Color.Transparent,
    tints = listOf(HazeTint(Color.White.copy(alpha = 0.10f))),
    blurRadius = 30.dp,
    noiseFactor = 0f,
    fallbackTint = HazeTint(Color(0xFF3A3A3C).copy(alpha = 0.72f)),
)

private val LockScreenButtonGlass = HazeStyle(
    backgroundColor = Color.Transparent,
    tints = listOf(HazeTint(Color.Black.copy(alpha = 0.16f))),
    blurRadius = 24.dp,
    noiseFactor = 0f,
    fallbackTint = HazeTint(Color.Black.copy(alpha = 0.38f)),
)

private val LockScreenClockGlass = HazeStyle(
    backgroundColor = Color.Transparent,
    tints = listOf(HazeTint(Color.White.copy(alpha = 0.38f))),
    blurRadius = 14.dp,
    noiseFactor = 0f,
    fallbackTint = HazeTint(Color.White.copy(alpha = 0.6f)),
)

private fun Modifier.lockScreenEdgeFade(top: Float, bottom: Float): Modifier =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
        drawContent()
        val topPx = size.height * top.coerceIn(0f, 0.45f)
        val bottomPx = size.height * bottom.coerceIn(0f, 0.8f)
        if (topPx > 0f) {
            drawRect(
                brush = Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.28f to Color.Black.copy(alpha = 0.22f),
                    1f to Color.Black,
                    startY = 0f,
                    endY = topPx,
                ),
                size = androidx.compose.ui.geometry.Size(size.width, topPx),
                blendMode = BlendMode.DstIn,
            )
        }
        if (bottomPx > 0f) {
            drawRect(
                brush = Brush.verticalGradient(
                    0f to Color.Black,
                    0.72f to Color.Black.copy(alpha = 0.22f),
                    1f to Color.Transparent,
                    startY = size.height - bottomPx,
                    endY = size.height,
                ),
                topLeft = androidx.compose.ui.geometry.Offset(0f, size.height - bottomPx),
                size = androidx.compose.ui.geometry.Size(size.width, bottomPx),
                blendMode = BlendMode.DstIn,
            )
        }
    }

private fun formatTime(milliseconds: Long): String {
    val total = (milliseconds.coerceAtLeast(0L) / 1_000L).toInt()
    return "%d:%02d".format(Locale.ROOT, total / 60, total % 60)
}
