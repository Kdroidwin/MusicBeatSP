package com.music.bitchord.ui.lockscreen

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.util.UnstableApi
import coil.compose.AsyncImage
import com.music.bitchord.R
import com.music.bitchord.data.canvas.CanvasArtwork
import com.music.bitchord.data.canvas.CanvasRepository
import com.music.bitchord.data.model.PLAYER_ART_PX
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.artworkAt
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.playback.rememberMediaController
import com.music.bitchord.playback.rememberPlayerState
import com.music.bitchord.ui.player.CanvasArtworkPlayer
import com.music.bitchord.ui.theme.rememberSongArtworkUrl
import kotlinx.coroutines.delay
import java.text.DateFormat
import java.util.Date
import kotlin.math.min

private val LockInk = Color.White
private val LockPanel = Color(0xB3222429)

/** Compact lock-screen surface backed by the app's existing media session and artwork pipeline. */
@OptIn(UnstableApi::class)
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
    val largeClock by AppSettings.lockScreenLargeClock.collectAsState()
    val animatedArtwork by AppSettings.lockScreenAnimatedArtwork.collectAsState()
    val animatedCanvasEnabled by AppSettings.animatedCanvas.collectAsState()
    val tallArtwork by AppSettings.lockScreenTallArtwork.collectAsState()
    val quickActions by AppSettings.lockScreenQuickActions.collectAsState()
    val cameraAction by AppSettings.lockScreenCameraAction.collectAsState()
    val artworkUrl = rememberSongArtworkUrl(song, PLAYER_ART_PX)
    var canvas by remember(song?.videoId) { mutableStateOf<CanvasArtwork?>(song?.let { CanvasRepository.cached(it) }) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var dragDistance by remember { mutableFloatStateOf(0f) }
    var scrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000L)
            now = System.currentTimeMillis()
        }
    }
    LaunchedEffect(song?.videoId, song?.albumName, animatedArtwork, animatedCanvasEnabled) {
        canvas = null
        val current = song ?: return@LaunchedEffect
        if (!animatedArtwork || !animatedCanvasEnabled || !current.localUri.isNullOrBlank() || !current.localPath.isNullOrBlank()) {
            return@LaunchedEffect
        }
        canvas = CanvasRepository.cached(current)
        if (canvas == null) {
            canvas = CanvasRepository.canvasFor(current)
        }
    }
    BackHandler(onBack = onBackToSystemLock)

    val time = remember(now) { DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(now)) }
    val date = remember(now) { DateFormat.getDateInstance(DateFormat.FULL).format(Date(now)) }
    val duration = playback.durationMs.coerceAtLeast(0L)
    val liveFraction = if (duration > 0L) (playback.position.positionMs.toFloat() / duration).coerceIn(0f, 1f) else 0f
    val shownFraction = if (scrubbing) scrubFraction else liveFraction
    val backgroundArt = artworkUrl

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF28333A), Color(0xFF101417), Color(0xFF080A0C))))
            .pointerInput(onUnlock) {
                detectVerticalDragGestures(
                    onVerticalDrag = { _, delta ->
                        dragDistance += delta
                        if (dragDistance < -110.dp.toPx()) {
                            dragDistance = 0f
                            onUnlock()
                        }
                    },
                    onDragEnd = { dragDistance = 0f },
                    onDragCancel = { dragDistance = 0f },
                )
            },
    ) {
        if (backgroundArt != null) {
            AsyncImage(
                model = backgroundArt,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().blur(52.dp).graphicsLayer { alpha = 0.30f },
            )
        }
        Box(Modifier.fillMaxSize().background(Color(0x66080A0C)))

        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (largeClock) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(date, color = LockInk.copy(alpha = 0.88f), fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(time, color = LockInk, fontSize = 52.sp, lineHeight = 56.sp)
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(date, color = LockInk.copy(alpha = 0.9f), fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(time, color = LockInk, fontSize = 24.sp)
                }
            }

            BoxWithConstraints(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                val portrait = tallArtwork
                val ratio = if (portrait) 0.75f else 1f
                val artworkWidth = if (portrait) min(maxWidth, maxHeight * ratio) else min(maxWidth, maxHeight)
                Box(
                    modifier = Modifier.width(artworkWidth).aspectRatio(ratio).clip(RoundedCornerShape(24.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (artworkUrl != null) {
                        AsyncImage(
                            model = artworkUrl,
                            contentDescription = stringResource(R.string.lock_screen_artwork),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Box(Modifier.fillMaxSize().background(LockPanel), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.PlayArrow, null, tint = LockInk.copy(alpha = 0.55f), modifier = Modifier.size(64.dp))
                        }
                    }
                    canvas?.let { movingArt ->
                        CanvasArtworkPlayer(
                            canvas = movingArt,
                            isPlaying = playback.isPlaying,
                            contentMode = com.music.bitchord.ui.player.CanvasContentMode.CROP,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(LockPanel).padding(horizontal = 20.dp, vertical = 16.dp),
            ) {
                Text(
                    song?.title?.takeIf(String::isNotBlank) ?: stringResource(R.string.lock_screen_no_track),
                    color = LockInk,
                    fontSize = 21.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    song?.artist?.takeIf(String::isNotBlank) ?: stringResource(R.string.lock_screen_player),
                    color = LockInk.copy(alpha = 0.72f),
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(formatTime((duration * shownFraction).toLong()), color = LockInk.copy(alpha = 0.72f), fontSize = 12.sp)
                    Text(formatTime(duration), color = LockInk.copy(alpha = 0.72f), fontSize = 12.sp)
                }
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
                    modifier = Modifier.fillMaxWidth().height(28.dp),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TransportButton(Icons.Rounded.SkipPrevious, stringResource(R.string.widget_previous), enabled = controller != null) {
                        controller?.seekToPreviousMediaItem()
                    }
                    TransportButton(
                        if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        stringResource(if (playback.isPlaying) R.string.pause else R.string.play),
                        prominent = true,
                        enabled = controller != null,
                    ) {
                        if (playback.isPlaying) controller?.pause() else controller?.play()
                    }
                    TransportButton(Icons.Rounded.SkipNext, stringResource(R.string.widget_next), enabled = controller != null) {
                        controller?.seekToNextMediaItem()
                    }
                }
            }

            if (quickActions) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    QuickActionButton(
                        icon = Icons.Rounded.FlashOn,
                        label = stringResource(R.string.lock_screen_flashlight),
                        enabled = torchAvailable,
                        active = torchOn,
                        onClick = onToggleTorch,
                    )
                    Spacer(Modifier.width(28.dp))
                    QuickActionButton(
                        icon = if (cameraAction) Icons.Rounded.CameraAlt else Icons.Rounded.PlayArrow,
                        label = stringResource(if (cameraAction) R.string.lock_screen_camera else R.string.lock_screen_open_app),
                        enabled = true,
                        active = false,
                        onClick = if (cameraAction) onOpenCamera else onOpenApp,
                    )
                }
            }
            Spacer(Modifier.height(18.dp))
            Box(
                Modifier
                    .width(36.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(LockInk.copy(alpha = 0.68f)),
            )
        }
    }
}

@Composable
private fun TransportButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    prominent: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val size: Dp = if (prominent) 62.dp else 50.dp
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(size).clip(CircleShape).background(if (prominent) LockInk else Color.Transparent),
    ) {
        Icon(icon, description, tint = if (prominent) Color(0xFF16191C) else LockInk, modifier = Modifier.size(if (prominent) 32.dp else 27.dp))
    }
}

@Composable
private fun QuickActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    enabled: Boolean,
    active: Boolean,
    onClick: () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(
            onClick = onClick,
            enabled = enabled,
            modifier = Modifier.size(54.dp).clip(CircleShape).background(if (active) LockInk.copy(alpha = 0.38f) else LockInk.copy(alpha = 0.18f)),
        ) {
            Icon(icon, label, tint = LockInk.copy(alpha = if (enabled) 1f else 0.4f), modifier = Modifier.size(24.dp))
        }
        Text(label, color = LockInk.copy(alpha = if (enabled) 0.82f else 0.4f), fontSize = 11.sp, textAlign = TextAlign.Center)
    }
}

private fun formatTime(milliseconds: Long): String {
    val seconds = (milliseconds.coerceAtLeast(0L) / 1_000L).toInt()
    return "%d:%02d".format(seconds / 60, seconds % 60)
}
