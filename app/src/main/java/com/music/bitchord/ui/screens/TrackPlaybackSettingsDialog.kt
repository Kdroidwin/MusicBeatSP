package com.music.bitchord.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.R
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.artworkAt
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.settings.TrackPlaybackProfile
import com.music.bitchord.data.settings.TrackPlaybackSettings
import com.music.bitchord.ui.components.iosMenuPanel
import com.music.bitchord.ui.theme.rememberArtworkPalette
import dev.chrisbanes.haze.HazeState

@Composable
fun TrackPlaybackSettingsDialog(
    song: Song,
    hazeState: HazeState? = null,
    trackId: String = song.videoId,
    onDismiss: () -> Unit,
) {
    var profile by remember(trackId, song.videoId) {
        mutableStateOf(
            TrackPlaybackSettings.profileFor(trackId)?.let { current ->
                // Before the player action menu kept the queue's media ID, a
                // stale local-library row could be used as the settings key.
                // Recover that artwork override once and let the next save
                // write it under the ID the player actually reads.
                val legacyArtworkCrop = song.videoId
                    .takeIf { it != trackId }
                    ?.let(TrackPlaybackSettings::profileFor)
                    ?.artworkCrop
                if (current.artworkCrop == null && legacyArtworkCrop != null) {
                    current.copy(artworkCrop = legacyArtworkCrop)
                } else current
            } ?: song.videoId
                .takeIf { it != trackId }
                ?.let(TrackPlaybackSettings::profileFor)
                ?: TrackPlaybackProfile(),
        )
    }
    val options = AppSettings.crossfadeDurationOptionsMs
    val selectedCrossfade = options.indices.minByOrNull { index ->
        kotlin.math.abs(options[index] - profile.crossfadeDurationMs)
    } ?: 0
    val secureStorageAvailable = TrackPlaybackSettings.secureStorageAvailable
    val useArtworkColor by AppSettings.playlistPlaybackSettingsUseArtworkColor.collectAsStateWithLifecycle()
    val roundedMenuStyle by AppSettings.playlistPlaybackSettingsSortStyle.collectAsStateWithLifecycle()
    val reduceDynamicBlur by AppSettings.reduceDynamicBlur.collectAsStateWithLifecycle()
    val palette = rememberArtworkPalette(imageUrl = song.artworkAt(512), dark = true)
    val baseColors = MaterialTheme.colorScheme
    val dialogColors = if (useArtworkColor) baseColors.copy(
        primary = palette.accent,
        onPrimary = if (palette.accent.luminance() > 0.52f) Color.Black else Color.White,
        primaryContainer = palette.elevated,
        onPrimaryContainer = palette.onBackground,
        background = palette.background,
        onBackground = palette.onBackground,
        surface = palette.background,
        onSurface = palette.onBackground,
        surfaceVariant = palette.elevated,
        onSurfaceVariant = palette.onBackgroundVariant,
        outline = palette.divider,
        outlineVariant = palette.divider,
        surfaceContainerLow = palette.elevated,
        surfaceContainerHigh = palette.background,
        surfaceContainerHighest = palette.elevated,
    ) else baseColors

    MaterialTheme(colorScheme = dialogColors) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = if (roundedMenuStyle) RoundedCornerShape(30.dp) else AlertDialogDefaults.shape,
        containerColor = if (roundedMenuStyle) Color.Transparent
        else if (useArtworkColor) palette.background else baseColors.surfaceContainerHigh,
        modifier = if (roundedMenuStyle) Modifier.iosMenuPanel(
            translucent = true,
            hazeState = hazeState,
            fillOverride = if (useArtworkColor) {
                palette.background.copy(alpha = if (reduceDynamicBlur) 1f else 0.80f)
            } else null,
            rimOverride = Color.Transparent,
        ) else Modifier,
        titleContentColor = if (useArtworkColor) palette.onBackground else baseColors.onSurface,
        textContentColor = if (useArtworkColor) palette.onBackground else baseColors.onSurface,
        iconContentColor = if (useArtworkColor) palette.accent else baseColors.primary,
        title = { Text(stringResource(R.string.track_playback_settings)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(song.title, style = MaterialTheme.typography.titleSmall)
                Text(song.artist, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                ArtworkCropEditor(song.artworkAt(512), profile.artworkCrop) {
                    profile = profile.copy(artworkCrop = it)
                }
                SettingToggle(
                    title = stringResource(R.string.track_crossfade_override),
                    subtitle = stringResource(R.string.track_crossfade_override_subtitle),
                    checked = profile.crossfadeOverride,
                    onCheckedChange = { profile = profile.copy(crossfadeOverride = it) },
                )
                if (profile.crossfadeOverride) {
                    Text(
                        text = if (profile.crossfadeDurationMs == 0) stringResource(R.string.off)
                        else stringResource(R.string.crossfade_value_precise, "%.2f".format(profile.crossfadeDurationMs / 1000f).trimEnd('0').trimEnd('.')),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 12.dp),
                    )
                    Slider(
                        value = selectedCrossfade.toFloat(),
                        onValueChange = { value ->
                            val index = value.toInt().coerceIn(options.indices)
                            profile = profile.copy(crossfadeDurationMs = options[index])
                        },
                        valueRange = 0f..options.lastIndex.toFloat(),
                        steps = (options.size - 2).coerceAtLeast(0),
                    )
                }
                SettingToggle(
                    title = stringResource(R.string.track_skip_silence_override),
                    subtitle = stringResource(R.string.track_skip_silence_override_subtitle),
                    checked = profile.skipSilenceOverride,
                    onCheckedChange = { profile = profile.copy(skipSilenceOverride = it) },
                )
                if (profile.skipSilenceOverride) {
                    SettingToggle(
                        title = stringResource(R.string.skip_silence),
                        subtitle = stringResource(R.string.skip_silence_subtitle),
                        checked = profile.skipSilenceEnabled,
                        onCheckedChange = { profile = profile.copy(skipSilenceEnabled = it) },
                    )
                }
                SettingToggle(
                    title = stringResource(R.string.track_eq_override),
                    subtitle = stringResource(R.string.track_eq_override_subtitle),
                    checked = profile.eqOverride,
                    onCheckedChange = { profile = profile.copy(eqOverride = it) },
                )
                if (profile.eqOverride) {
                    SettingToggle(
                        title = stringResource(R.string.track_eq_enabled),
                        subtitle = stringResource(R.string.track_eq_enabled_subtitle),
                        checked = profile.eqEnabled,
                        onCheckedChange = { profile = profile.copy(eqEnabled = it) },
                    )
                    if (profile.eqEnabled) {
                        profile.eqBandLevels.forEachIndexed { band, level ->
                            Text(
                                text = stringResource(R.string.track_eq_band, band + 1, level),
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Slider(
                                value = level.toFloat(),
                                onValueChange = { value ->
                                    val levels = profile.eqBandLevels.toMutableList()
                                    levels[band] = value.toInt().coerceIn(-1500, 1500)
                                    profile = profile.copy(eqBandLevels = levels)
                                },
                                valueRange = -1500f..1500f,
                                steps = 29,
                            )
                        }
                    }
                }
                if (!secureStorageAvailable) {
                    Text(
                        stringResource(R.string.track_playback_secure_storage_unavailable),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = secureStorageAvailable,
                onClick = {
                    if (TrackPlaybackSettings.save(trackId, profile)) onDismiss()
                },
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
    }
}

@Composable
private fun SettingToggle(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
