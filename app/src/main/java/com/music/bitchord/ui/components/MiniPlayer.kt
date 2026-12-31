package com.music.bitchord.ui.components

import com.music.bitchord.R

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.music.bitchord.download.Downloads
import com.music.bitchord.data.model.ROW_ART_PX
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.artworkDiskCacheKey
import com.music.bitchord.data.model.artworkAt
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.ui.icons.BitChordIcons
import com.music.bitchord.ui.components.thumbnailBorder
import com.music.bitchord.ui.player.LocalPlayerDock
import com.music.bitchord.ui.player.AndroidMusicVideo
import com.music.bitchord.ui.player.playerDockArt
import com.music.bitchord.ui.player.rememberPlayerBackdropSurfaceModifier
import com.music.bitchord.ui.theme.rememberArtworkPalette
import com.music.bitchord.ui.theme.rememberPlayerBackdropColorScheme
import com.music.bitchord.ui.haptics.Haptic
import com.music.bitchord.ui.haptics.rememberHaptics
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.materials.ExperimentalHazeMaterialsApi
import dev.chrisbanes.haze.materials.HazeMaterials
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * The transport buttons' touch target. Material's default 48dp is what a bar
 * this slim is really made of, so it sets the height on its own.
 */
private val GLYPH_SLOT = 40.dp

/** Play/pause glyph, grown inside the touch target without changing row height. */
private val GLYPH_SIZE = 32.dp

/** Skip arrows are slightly smaller than play/pause while keeping the same touch target. */
private val SKIP_GLYPH_SIZE = 28.dp

/** The spinner that stands in for the play glyph, kept in proportion to it. */
private val SPINNER_SIZE = 22.dp

/**
 * The gap between the two transport controls.
 *
 * Material asks for at least 8dp between adjacent touch targets, and these had
 * none: two [GLYPH_SLOT] boxes sharing an edge, so the boundary between "pause"
 * and "skip" was a line with nothing either side of it. What space there looked
 * to be was only the margin each glyph keeps inside its own slot, and a thumb
 * lands on a target's edge far more often than it lands on a glyph's.
 *
 * Taken from the title's width rather than the bar's height, so nothing above
 * or below it moves.
 */
private val TRANSPORT_GAP = 8.dp

/**
 * Vertical padding, which with the 40dp artwork sets the bar's height at 56dp
 * and so its pill radius at 28.
 */
private val ROW_PADDING_VERTICAL = 8.dp

/**
 * Horizontal padding, deliberately larger than the vertical.
 *
 * A pill's ends are semicircles, so the edge nearest the artwork is not the
 * one beside it but the one curving away above and below it. At the artwork's
 * top corner that edge has already come 8.4dp in from the left — level with
 * where square corners would have put the whole side. Padding the ends by the
 * vertical figure would leave the artwork touching the curve; 12 clears it
 * with room, and reads as centred rather than jammed into the round.
 */
private val ROW_PADDING_HORIZONTAL = 12.dp

/**
 * The artwork's corner, on the 8dp every other thumbnail in the app carries.
 *
 * It used to be 7, picked so the bar's corner could sit concentric with it.
 * A pill has no corner to be concentric with — its radius is whatever half the
 * height happens to be — so that constraint is gone and the artwork can go
 * back to matching [SongRow].
 */
private val ART_CORNER = 8.dp

/** Frosted mini player that rides just above the floating tab bar. */
@OptIn(ExperimentalHazeMaterialsApi::class)
@Composable
fun MiniPlayer(
    song: Song,
    isPlaying: Boolean,
    isLoading: Boolean,
    hazeState: HazeState,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onExpand: () -> Unit,
    onDismiss: () -> Unit = {},
    modifier: Modifier = Modifier,
    queue: List<Song> = emptyList(),
) {
    val folderArtworkFallbackMode by AppSettings.folderArtworkFallbackMode.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val savedDownloadRecords by Downloads.saved.collectAsStateWithLifecycle()
    val localAwareArtworkModel = remember(song, folderArtworkFallbackMode) { song.artworkAt(ROW_ART_PX) }
    val savedDownloadArtwork = remember(song.videoId, song.thumbnailUrl, savedDownloadRecords) {
        song.thumbnailUrl?.takeIf(String::isNotBlank) ?: Downloads.artworkFor(song.videoId)
    }
    val remoteArtworkFallback = remember(savedDownloadArtwork) {
        savedDownloadArtwork
            ?.takeIf { it.startsWith("https://", ignoreCase = true) }
            .artworkAt(ROW_ART_PX)
    }
    var useRemoteArtworkFallback by remember(song, folderArtworkFallbackMode) {
        mutableStateOf(localAwareArtworkModel == null && remoteArtworkFallback != null)
    }
    var triedArtworkFallback by remember(song, folderArtworkFallbackMode) { mutableStateOf(false) }
    val artworkModel = if (useRemoteArtworkFallback) remoteArtworkFallback else localAwareArtworkModel
    val artworkRequest = remember(song, artworkModel, context) {
        artworkModel?.let { model ->
            ImageRequest.Builder(context)
                .data(model)
                .memoryCacheKey(model)
                .diskCacheKey(song.artworkDiskCacheKey(ROW_ART_PX, model))
                .build()
        }
    }
    val reduceDynamicBlur by AppSettings.reduceDynamicBlur.collectAsStateWithLifecycle()
    val useArtworkColor by AppSettings.miniPlayerArtworkColor.collectAsStateWithLifecycle()
    val usePlayerBackgroundColor by AppSettings.miniPlayerPlayerBackgroundColor.collectAsStateWithLifecycle()
    val showArtworkOutline by AppSettings.miniPlayerArtworkOutline.collectAsStateWithLifecycle()
    val hideUnknownArtist by AppSettings.hideUnknownMiniPlayerArtist.collectAsStateWithLifecycle()
    val showPreviousButton by AppSettings.miniPlayerPreviousButton.collectAsStateWithLifecycle()
    val useDoubleArrowSkipButtons by AppSettings.miniPlayerUseDoubleArrowSkipButtons.collectAsStateWithLifecycle()
    val previousButtonIcon = if (useDoubleArrowSkipButtons) BitChordIcons.DoubleSkipPrevious else Icons.Rounded.SkipPrevious
    val nextButtonIcon = if (useDoubleArrowSkipButtons) BitChordIcons.DoubleSkipNext else Icons.Rounded.SkipNext
    val swipeChangesTrack by AppSettings.miniPlayerSwipeChangesTrack.collectAsStateWithLifecycle()
    val swipeUpExpands by AppSettings.miniPlayerSwipeUpExpands.collectAsStateWithLifecycle()
    val swipeDownDismisses by AppSettings.miniPlayerSwipeDownDismisses.collectAsStateWithLifecycle()
    val artworkPalette = rememberArtworkPalette(
        // The mini-player may show a local embedded cover when its online
        // thumbnail is absent or stale. Sample the exact source currently
        // rendered by AsyncImage so the surface tint cannot fall back to the
        // app's near-black theme while the visible cover is available.
        imageUrl = artworkModel.takeIf { useArtworkColor },
        artPx = ROW_ART_PX,
    )
    val playerBackgroundColors = if (usePlayerBackgroundColor) {
        rememberPlayerBackdropColorScheme(artworkModel)
    } else {
        null
    }
    val playerBackdropSurfaceModifier = if (playerBackgroundColors != null) {
        rememberPlayerBackdropSurfaceModifier(song, queue, artworkUrlOverride = artworkModel)
    } else {
        null
    }
    val useArtworkSurface = useArtworkColor || playerBackgroundColors != null
    val useGlass = LocalLiquidGlassEnabled.current && isGlassSupported()
    val surfaceColor = when {
        playerBackgroundColors != null -> playerBackgroundColors.background
        useArtworkColor -> artworkPalette.background
        else -> MaterialTheme.colorScheme.surface
    }
    val primaryContentColor = when {
        playerBackgroundColors != null -> playerBackgroundColors.onBackground
        useArtworkColor -> artworkPalette.onBackground
        else -> MaterialTheme.colorScheme.onBackground
    }
    val secondaryContentColor = when {
        playerBackgroundColors != null -> playerBackgroundColors.onSurfaceVariant
        useArtworkColor -> artworkPalette.onBackgroundVariant
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val normalizedArtist = remember(song.artist) { song.artist.trim().lowercase(Locale.ROOT) }
    val showArtist = !(hideUnknownArtist && normalizedArtist in HIDDEN_UNKNOWN_ARTISTS)
    val haptics = rememberHaptics()
    val density = LocalDensity.current
    val dismissThresholdPx = with(density) { 48.dp.toPx() }
    val trackSwipeThresholdPx = with(density) { 64.dp.toPx() }
    val offsetY = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val currentOnExpand by rememberUpdatedState(onExpand)
    val currentOnDismiss by rememberUpdatedState(onDismiss)

    // percent rather than a dp figure, so the corner stays exactly half the
    // height if the row's contents ever change it — which is what keeps a pill
    // a pill instead of a rounded rectangle. Same idiom as [FloatingBottomBar]
    // directly below it, so the two shapes are the same family.
    val shape = RoundedCornerShape(percent = 50)
    Box(
        modifier = modifier
            .padding(horizontal = PAGE_GUTTER)
            .graphicsLayer {
                translationY = offsetY.value
                alpha = (1f - (offsetY.value / (dismissThresholdPx * 1.5f))).coerceIn(0f, 1f)
            }
            .pointerInput(swipeUpExpands, swipeDownDismisses, dismissThresholdPx) {
                var upwardDistance = 0f
                detectVerticalDragGestures(
                    onDragStart = { upwardDistance = 0f },
                    onDragEnd = {
                        when {
                            swipeDownDismisses && offsetY.value >= dismissThresholdPx -> {
                                scope.launch {
                                    offsetY.animateTo(dismissThresholdPx * 2f, tween(120))
                                    currentOnDismiss()
                                }
                            }
                            swipeUpExpands && upwardDistance >= dismissThresholdPx -> currentOnExpand()
                            else -> {
                                scope.launch {
                                    offsetY.animateTo(0f, spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMediumLow))
                                }
                            }
                        }
                    },
                    onDragCancel = {
                        upwardDistance = 0f
                        scope.launch {
                            offsetY.animateTo(0f, spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMediumLow))
                        }
                    },
                    onVerticalDrag = { change, dragAmount ->
                        if ((dragAmount > 0 && swipeDownDismisses) || offsetY.value > 0) {
                            upwardDistance = 0f
                            change.consume()
                            val next = (offsetY.value + dragAmount).coerceAtLeast(0f)
                            scope.launch { offsetY.snapTo(next) }
                        } else if (dragAmount < 0 && swipeUpExpands) {
                            change.consume()
                            upwardDistance += -dragAmount
                        }
                    },
                )
            }
            .pointerInput(swipeChangesTrack, trackSwipeThresholdPx, onPrevious, onNext) {
                if (swipeChangesTrack) {
                    var horizontalDistance = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { horizontalDistance = 0f },
                        onDragEnd = {
                            when {
                                horizontalDistance <= -trackSwipeThresholdPx -> {
                                    haptics.play(Haptic.SkipNext)
                                    onNext()
                                }
                                horizontalDistance >= trackSwipeThresholdPx -> {
                                    haptics.play(Haptic.SkipPrevious)
                                    onPrevious()
                                }
                            }
                            horizontalDistance = 0f
                        },
                        onDragCancel = { horizontalDistance = 0f },
                        onHorizontalDrag = { _, dragAmount -> horizontalDistance += dragAmount },
                    )
                }
            }
            .clip(shape)
            .then(
                if (playerBackdropSurfaceModifier != null) {
                    playerBackdropSurfaceModifier
                } else if (useGlass) {
                    Modifier
                        .liquidGlass(
                            shape = shape,
                            drawEdge = !useArtworkSurface || showArtworkOutline,
                        )
                        .then(
                            if (useArtworkSurface) {
                                Modifier.background(surfaceColor.copy(alpha = 0.24f), shape)
                            } else {
                                Modifier
                            },
                        )
                } else if (reduceDynamicBlur) {
                    Modifier.background(surfaceColor)
                } else {
                    Modifier.optimizedHazeEffect(
                        state = hazeState,
                        style = HazeMaterials.thin(surfaceColor),
                    )
                },
            )
            .then(
                if (!useArtworkSurface || showArtworkOutline) {
                    Modifier.border(
                        0.5.dp,
                        if (playerBackgroundColors != null) playerBackgroundColors.outline.copy(alpha = 0.55f)
                        else if (useArtworkColor) artworkPalette.divider.copy(alpha = 0.55f)
                        else Color.White.copy(alpha = 0.10f),
                        shape,
                    )
                } else {
                    Modifier
                },
            )
            // Deliberately silent: the whole bar is the target, so it catches
            // stray taps meant for the page behind it, and the sheet rising is
            // its own confirmation. The glyphs on it still buzz.
            .clickable(onClick = onExpand),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = ROW_PADDING_HORIZONTAL,
                    vertical = ROW_PADDING_VERTICAL,
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(40.dp)) {
                AsyncImage(
                    model = artworkRequest,
                    contentDescription = null,
                    onError = {
                        val alternateArtwork = if (useRemoteArtworkFallback) {
                            localAwareArtworkModel
                        } else {
                            remoteArtworkFallback
                        }
                        if (!triedArtworkFallback && alternateArtwork != null && alternateArtwork != artworkModel) {
                            // Downloaded files do not always contain readable
                            // embedded art, and the saved online thumbnail may
                            // also be unavailable (for example offline). Try
                            // the other persisted source once in either
                            // direction; this avoids an empty mini-player and
                            // avoids an error-driven loop if both are missing.
                            triedArtworkFallback = true
                            useRemoteArtworkFallback = !useRemoteArtworkFallback
                        }
                    },
                    // The mini-player has a fixed square thumbnail. Keep it square
                    // even when the full player preserves the sleeve's aspect ratio.
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .playerDockArt(LocalPlayerDock.current, ART_CORNER)
                        .clip(RoundedCornerShape(ART_CORNER))
                        .thumbnailBorder(RoundedCornerShape(ART_CORNER))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                )
                AndroidMusicVideo(
                    song,
                    Modifier.size(40.dp).clip(RoundedCornerShape(ART_CORNER)),
                    priority = 1,
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                ExplicitSongTitle(
                    song = song,
                    style = MaterialTheme.typography.titleMedium,
                    color = primaryContentColor,
                )
                if (showArtist) {
                    Text(
                        text = song.artist,
                        style = MaterialTheme.typography.bodyMedium,
                        color = secondaryContentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (showPreviousButton) {
                IconButton(
                    onClick = {
                        haptics.play(Haptic.SkipPrevious)
                        onPrevious()
                    },
                    modifier = Modifier.size(GLYPH_SLOT),
                ) {
                    Icon(
                        previousButtonIcon,
                        contentDescription = stringResource(R.string.widget_previous),
                        tint = primaryContentColor,
                        modifier = Modifier.size(SKIP_GLYPH_SIZE),
                    )
                }
                Spacer(Modifier.width(TRANSPORT_GAP))
            }
            if (isLoading) {
                Box(Modifier.size(GLYPH_SLOT), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        color = primaryContentColor,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(SPINNER_SIZE),
                    )
                }
            } else {
                IconButton(
                    onClick = {
                        haptics.play(if (isPlaying) Haptic.Pause else Haptic.Resume)
                        onPlayPause()
                    },
                    modifier = Modifier.size(GLYPH_SLOT),
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(if (isPlaying) R.string.pause else R.string.play),
                        tint = primaryContentColor,
                        modifier = Modifier.size(GLYPH_SIZE),
                    )
                }
            }
            Spacer(Modifier.width(TRANSPORT_GAP))
            IconButton(
                onClick = {
                    haptics.play(Haptic.SkipNext)
                    onNext()
                },
                modifier = Modifier.size(GLYPH_SLOT),
            ) {
                Icon(
                    nextButtonIcon,
                    contentDescription = stringResource(R.string.widget_next),
                    tint = primaryContentColor,
                    modifier = Modifier.size(SKIP_GLYPH_SIZE),
                )
            }
        }
    }
}

private val HIDDEN_UNKNOWN_ARTISTS = setOf(
    "unknown artist",
    "unknown artists",
    "unknown",
    "<unknown>",
    "不明なアーティスト",
)
