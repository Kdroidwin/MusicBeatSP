package com.music.bitchord.ui.player

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImagePainter
import coil3.compose.AsyncImage

/** ReChord skins use one album-derived ink colour for their physical artwork. */
internal val LocalPlayerAccent = compositionLocalOf { Color.White }

/** Keeps the host player's artwork loading and retry state in sync with the embedded skin artwork. */
internal val LocalArtworkStateReporter = compositionLocalOf<((AsyncImagePainter.State) -> Unit)?> { null }

/** Shared image slot used by the upstream vinyl, tape, and speaker drawings. */
@Composable
internal fun LayoutArtwork(artwork: Any?, modifier: Modifier) {
    val stateReporter = LocalArtworkStateReporter.current
    Box(modifier) {
        if (artwork != null) {
            AsyncImage(
                model = artwork,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                onState = { state -> stateReporter?.invoke(state) },
            )
        }
    }
}

/** The speaker uses ReChord's built-in beat fallback when no shared visualizer host exists. */
internal object PlayerPlatform {
    val host = Host()

    class Host {
        fun setVisualizerActive(active: Boolean) = Unit
        fun readVisualizerBass(): Float = -1f
    }
}

internal fun formatSkinTime(milliseconds: Long): String {
    val seconds = (milliseconds.coerceAtLeast(0L) / 1_000L).toInt()
    val hours = seconds / 3_600
    val minutes = (seconds / 60) % 60
    val rest = seconds % 60
    return if (hours > 0) "%d:%02d:%02d".format(hours, minutes, rest) else "%d:%02d".format(seconds / 60, rest)
}

/** Compatibility name used by the upstream skin drawing files. */
internal fun formatReChordTime(milliseconds: Long): String = formatSkinTime(milliseconds)

/** Stable row identity used by ReChord's transition state. */
internal val com.music.bitchord.data.model.Song.swipeIdentity: String
    get() = setVideoId ?: videoId
