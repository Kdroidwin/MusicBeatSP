package com.music.bitchord.ui.player

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImagePainter
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.settings.NowPlayingSkin
import com.music.bitchord.data.settings.PlayerSettings

/** ReChord's original physical Now Playing layouts, mounted in the app's player artwork stage. */
@Composable
internal fun NowPlayingSkinArtwork(
    skin: NowPlayingSkin,
    song: Song,
    artwork: Any?,
    trackKey: String,
    palette: Color,
    shown: () -> Float,
    durationMs: Long,
    isPlaying: Boolean,
    onScrub: ((Float) -> Unit)?,
    onFinish: () -> Unit,
    onCancel: () -> Unit,
    onArtworkState: (AsyncImagePainter.State) -> Unit,
    modifier: Modifier = Modifier,
) {
    CompositionLocalProvider(
        LocalPlayerAccent provides palette,
        LocalArtworkStateReporter provides onArtworkState,
    ) {
        val vinylStyle by PlayerSettings.vinylAppearance.collectAsStateWithLifecycle()
        val reduced by PlayerSettings.reduceAnimation.collectAsStateWithLifecycle()
        val blurReduced by PlayerSettings.reduceDynamicBlur.collectAsStateWithLifecycle()
        var seeking by remember(trackKey) { mutableStateOf(false) }

        when (skin) {
            NowPlayingSkin.VINYL -> VinylArtwork(
                artwork = artwork,
                isPlaying = isPlaying,
                shown = shown,
                modifier = modifier,
                onScrub = onScrub,
                onFinish = onFinish,
                onCancel = onCancel,
                trackKey = trackKey,
                palette = palette,
                appearance = vinylStyle,
            )

            NowPlayingSkin.POSTER -> PosterArtwork(
                artwork = artwork,
                shown = shown,
                modifier = modifier,
                onScrub = onScrub,
                onFinish = onFinish,
                onCancel = onCancel,
                durationMs = durationMs,
                reduced = reduced,
                trackKey = trackKey,
                isPlaying = isPlaying,
            )

            NowPlayingSkin.TAPE_DECK -> Box(modifier) {
                VinylDisc(
                    artwork = artwork,
                    trackKey = trackKey,
                    style = vinylStyle,
                    palette = palette,
                    spin = isPlaying && !reduced,
                    shown = shown,
                    seeking = { seeking },
                    modifier = Modifier.fillMaxSize(),
                    tapeDeck = song,
                    tapeDeckCurrent = true,
                )
                VinylTonearm(
                    shown = shown,
                    onScrub = onScrub,
                    onFinish = onFinish,
                    onCancel = onCancel,
                    onSeeking = { seeking = it },
                    reduced = reduced,
                    blurReduced = blurReduced,
                    moving = { 0f },
                    modifier = Modifier.fillMaxSize(),
                    durationMs = durationMs,
                    trackKey = trackKey,
                    isPlaying = isPlaying,
                    tapeDeck = true,
                )
            }

            NowPlayingSkin.SPEAKER -> Box(modifier) {
                VinylDisc(
                    artwork = artwork,
                    trackKey = trackKey,
                    style = vinylStyle,
                    palette = palette,
                    spin = isPlaying && !reduced,
                    shown = shown,
                    seeking = { seeking },
                    modifier = Modifier.fillMaxSize(),
                    speaker = true,
                    speakerTone = { palette },
                )
                VinylTonearm(
                    shown = shown,
                    onScrub = onScrub,
                    onFinish = onFinish,
                    onCancel = onCancel,
                    onSeeking = { seeking = it },
                    reduced = reduced,
                    blurReduced = blurReduced,
                    moving = { 0f },
                    modifier = Modifier.fillMaxSize(),
                    durationMs = durationMs,
                    trackKey = trackKey,
                    isPlaying = isPlaying,
                    speaker = true,
                )
            }

            NowPlayingSkin.STANDARD,
            NowPlayingSkin.WALKMAN,
            NowPlayingSkin.RETRO,
            -> Unit
        }
    }
}
