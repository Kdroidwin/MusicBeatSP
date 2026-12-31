package com.music.bitchord.ui.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.R
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.ui.replay.year.BestParts
import kotlinx.coroutines.CancellationException

/** Jumps to the most replayed section, falling back to a synced chorus or a safe point. */
@Composable
internal fun BestPartPill(
    song: Song,
    positionMs: Long,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val start by produceState<Long?>(initialValue = null, key1 = context, key2 = song.videoId) {
        value = try {
            BestParts.startFor(context, song).startMs
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            null
        }
    }
    var heard by remember(song.videoId) { mutableStateOf(false) }
    val targetMs = start
    val ahead by remember(targetMs, positionMs) {
        derivedStateOf { targetMs != null && positionMs < targetMs - AHEAD_SLACK_MS }
    }
    val reaching by remember(targetMs, positionMs) {
        derivedStateOf {
            targetMs != null && positionMs in (targetMs - AHEAD_SLACK_MS)..(targetMs + HEARD_WINDOW_MS)
        }
    }
    LaunchedEffect(reaching) { if (reaching) heard = true }
    val mixing by AppSettings.smartMixInProgress.collectAsStateWithLifecycle()

    AnimatedVisibility(
        visible = targetMs != null && ahead && !heard && !mixing,
        enter = expandVertically(tween(BEST_PART_FADE_MS)) +
            fadeIn(tween(BEST_PART_FADE_MS, delayMillis = BEST_PART_FADE_MS / 2)),
        exit = fadeOut(tween(BEST_PART_FADE_MS)) +
            shrinkVertically(tween(BEST_PART_FADE_MS, delayMillis = BEST_PART_FADE_MS / 2)),
        modifier = modifier,
    ) {
        val accessibilityLabel = stringResource(R.string.best_part_description)
        Surface(
            modifier = Modifier
                .clip(CircleShape)
                .clickable {
                    val target = start ?: return@clickable
                    heard = true
                    onSeek(target)
                }
                .semantics { contentDescription = accessibilityLabel },
            shape = CircleShape,
            color = Color.Black.copy(alpha = 0.26f),
            border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.24f)),
            tonalElevation = 0.dp,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = 12.dp, end = 15.dp, top = 7.dp, bottom = 7.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(15.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.show_best_part),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 1,
                )
            }
        }
    }
}

private const val AHEAD_SLACK_MS = 400L
private const val HEARD_WINDOW_MS = 20_000L
private const val BEST_PART_FADE_MS = 280
