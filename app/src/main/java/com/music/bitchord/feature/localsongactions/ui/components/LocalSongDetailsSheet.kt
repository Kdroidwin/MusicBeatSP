package com.music.bitchord.feature.localsongactions.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.music.bitchord.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.artworkAt
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.model.ROW_ART_PX
import com.music.bitchord.ui.components.ArtworkBackdrop
import com.music.bitchord.ui.components.PlayerPopupSystemBars
import com.music.bitchord.ui.theme.rememberArtworkPalette
import com.music.bitchord.ui.theme.LocalPlayerMenuPalette
import com.music.bitchord.ui.theme.rememberSongArtworkUrl
import com.music.bitchord.feature.localsongactions.data.LocalSongMetadataRetriever
import com.music.bitchord.feature.localsongactions.domain.model.LocalSongFullMetadata

/**
 * Modal bottom sheet displaying rich metadata, play statistics, and file details
 * for a local song, matching Screenshot 1.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocalSongDetailsSheet(
    song: Song,
    onDismissRequest: () -> Unit,
    onLyricsEditorClick: () -> Unit,
    onTagEditorClick: () -> Unit,
    onAudioCutterClick: (() -> Unit)? = null,
    allowArtworkColor: Boolean = true,
    showPlayerActions: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val configuration = LocalConfiguration.current
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val audioCutterEnabled by AppSettings.audioCutterEnabled.collectAsStateWithLifecycle()
    val artworkBackdropEnabled by AppSettings.detailsSheetArtworkBackdrop.collectAsStateWithLifecycle()
    val playerMenuPalette = LocalPlayerMenuPalette.current
    val useArtworkBackdrop = playerMenuPalette != null || (artworkBackdropEnabled && allowArtworkColor)
    val artworkUrl = if (playerMenuPalette == null) rememberSongArtworkUrl(song, ROW_ART_PX) else null
    val showEmbeddedComment by AppSettings.showEmbeddedComment.collectAsStateWithLifecycle()
    val hidePlayerPopupHandles by AppSettings.hidePlayerPopupHandles.collectAsStateWithLifecycle()
    val hideDetailsHandle = showPlayerActions && hidePlayerPopupHandles
    val palette = playerMenuPalette ?: rememberArtworkPalette(artworkUrl, dark = true, artPx = ROW_ART_PX)
    val baseColors = MaterialTheme.colorScheme
    val sheetColors = if (useArtworkBackdrop) {
        baseColors.copy(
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
            surfaceContainerHigh = palette.elevated,
            surfaceContainerHighest = palette.elevated,
        )
    } else baseColors

    var metadata by remember { mutableStateOf<LocalSongFullMetadata?>(null) }
    var isLoading by remember { mutableStateOf(true) }

    LaunchedEffect(song) {
        isLoading = true
        metadata = LocalSongMetadataRetriever.retrieve(context, song, includeEmbeddedComment = showEmbeddedComment)
        isLoading = false
    }

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = if (useArtworkBackdrop) Color.Transparent else MaterialTheme.colorScheme.surface,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        dragHandle = if (hideDetailsHandle) null else {
            {
                Box(
                    Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier
                            .size(width = 34.dp, height = 4.dp)
                            .clip(CircleShape)
                            .background((if (useArtworkBackdrop) palette.onBackground else MaterialTheme.colorScheme.onSurface).copy(alpha = 0.38f)),
                    )
                }
            }
        },
        modifier = modifier,
    ) {
        PlayerPopupSystemBars(showPlayerActions)
        MaterialTheme(colorScheme = sheetColors) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .then(
                        if (showPlayerActions && configuration.screenHeightDp > configuration.screenWidthDp) {
                            Modifier.heightIn(max = configuration.screenHeightDp.dp * 0.84f)
                        } else {
                            Modifier
                        },
                    )
                    .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)),
            ) {
                if (useArtworkBackdrop) {
                    ArtworkBackdrop(
                        palette = palette,
                        imageUrl = artworkUrl,
                        modifier = Modifier.matchParentSize(),
                        washFraction = 0.75f,
                        artPx = ROW_ART_PX,
                    )
                }
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding(),
                    contentPadding = PaddingValues(
                        start = 20.dp,
                        // Playlist-row detail sheets use the normal Material
                        // drag handle too; start the artwork below it so the
                        // cover never touches the sheet's upper edge.
                        top = if (showPlayerActions) 20.dp else 24.dp,
                        end = 20.dp,
                        bottom = 24.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    item {
                        DetailsHeader(song = song, metadata = metadata, isLoading = isLoading)
                    }

                    item {
                        DetailsActionButtons(
                            onLyricsEditorClick = onLyricsEditorClick,
                            onTagEditorClick = onTagEditorClick,
                        )
                    }

                    if (audioCutterEnabled && onAudioCutterClick != null &&
                        (!song.localUri.isNullOrBlank() || !song.localPath.isNullOrBlank())
                    ) {
                        item {
                            AudioCutterAction(onClick = onAudioCutterClick)
                        }
                    }

                    item {
                        MetadataCard(metadata = metadata)
                    }

                    if (metadata != null) {
                        item {
                            FileInfoCard(metadata = metadata!!)
                        }
                    }

                    metadata?.comment?.takeIf(String::isNotBlank)?.let { comment ->
                        item {
                            EmbeddedCommentCard(comment = comment)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmbeddedCommentCard(comment: String) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SectionHeader(icon = Icons.AutoMirrored.Rounded.Notes, title = stringResource(R.string.embedded_comment))
            Text(text = comment, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun AudioCutterAction(onClick: () -> Unit) {
    FilledTonalButton(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.AudioFile,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = stringResource(R.string.audio_cutter),
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

@Composable
private fun DetailsHeader(
    song: Song,
    metadata: LocalSongFullMetadata?,
    isLoading: Boolean,
    modifier: Modifier = Modifier,
) {
    val folderArtworkFallbackMode by AppSettings.folderArtworkFallbackMode.collectAsStateWithLifecycle()
    val artworkModel = remember(song, folderArtworkFallbackMode) { song.artworkAt(256) }
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            model = artworkModel,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
        )

        Spacer(Modifier.width(16.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = metadata?.title ?: song.title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = metadata?.artist ?: song.artist,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (isLoading) {
            CircularProgressIndicator(
                strokeWidth = 2.5.dp,
                modifier = Modifier
                    .size(24.dp)
                    .padding(start = 8.dp),
            )
        }
    }
}

@Composable
private fun DetailsActionButtons(
    onLyricsEditorClick: () -> Unit,
    onTagEditorClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        FilledTonalButton(
            onClick = onLyricsEditorClick,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .weight(1f)
                .height(44.dp),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.Notes,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.details_lyrics_editor),
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
            )
        }

        Button(
            onClick = onTagEditorClick,
            shape = RoundedCornerShape(24.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
            ),
            modifier = Modifier
                .weight(1f)
                .height(44.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Edit,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.tag_editor),
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun MetadataCard(
    metadata: LocalSongFullMetadata?,
    modifier: Modifier = Modifier,
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SectionHeader(
                icon = Icons.Rounded.Info,
                title = stringResource(R.string.metadata),
            )

            metadata?.album?.takeIf { it.isNotBlank() }?.let {
                KeyValueRow(key = stringResource(R.string.details_album), value = it)
            }
            metadata?.albumArtist?.takeIf { it.isNotBlank() }?.let {
                KeyValueRow(key = stringResource(R.string.details_album_artist), value = it)
            } ?: metadata?.artist?.takeIf { it.isNotBlank() }?.let {
                KeyValueRow(key = stringResource(R.string.details_artist), value = it)
            }
            metadata?.trackNumber?.takeIf { it.isNotBlank() }?.let {
                KeyValueRow(key = stringResource(R.string.details_track), value = it)
            }
            metadata?.discNumber?.takeIf { it.isNotBlank() }?.let {
                KeyValueRow(key = stringResource(R.string.details_disc), value = it)
            }
            metadata?.publisher?.takeIf { it.isNotBlank() }?.let {
                KeyValueRow(key = stringResource(R.string.details_publisher), value = it)
            }
            metadata?.genre?.takeIf { it.isNotBlank() }?.let {
                KeyValueRow(key = stringResource(R.string.details_genre), value = it)
            }
            metadata?.year?.takeIf { it.isNotBlank() }?.let {
                KeyValueRow(key = stringResource(R.string.details_year), value = it)
            }
            metadata?.composer?.takeIf { it.isNotBlank() }?.let {
                KeyValueRow(key = stringResource(R.string.details_composer), value = it)
            }
        }
    }
}


@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FileInfoCard(
    metadata: LocalSongFullMetadata,
    modifier: Modifier = Modifier,
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SectionHeader(
                icon = Icons.Rounded.AudioFile,
                title = stringResource(R.string.file),
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                metadata.format?.takeIf { it.isNotBlank() }?.let {
                    BadgeChip(text = it, containerColor = MaterialTheme.colorScheme.primaryContainer)
                }
                if (metadata.isLossless) {
                    BadgeChip(text = stringResource(R.string.details_lossless), containerColor = MaterialTheme.colorScheme.secondaryContainer)
                }
                metadata.bitrate?.takeIf { it.isNotBlank() }?.let {
                    BadgeChip(text = it, containerColor = MaterialTheme.colorScheme.tertiaryContainer)
                }
                metadata.sampleRate?.takeIf { it.isNotBlank() }?.let {
                    BadgeChip(text = it, containerColor = MaterialTheme.colorScheme.surfaceContainerHighest)
                }
                metadata.bitDepth?.let {
                    BadgeChip(text = stringResource(R.string.bit_depth, it), containerColor = MaterialTheme.colorScheme.surfaceContainerHighest)
                }
            }

            metadata.durationText?.let {
                KeyValueRow(key = stringResource(R.string.details_length), value = it)
            }
            metadata.fileSize?.let {
                KeyValueRow(key = stringResource(R.string.details_size), value = it)
            }
            metadata.channels?.let {
                KeyValueRow(key = stringResource(R.string.details_channels), value = it)
            }
            metadata.filePath?.let {
                KeyValueRow(key = stringResource(R.string.details_file_path), value = it)
            }
        }
    }
}

@Composable
private fun SectionHeader(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun KeyValueRow(
    key: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = key,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.35f),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(0.65f),
        )
    }
}

@Composable
private fun BadgeChip(
    text: String,
    containerColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = CircleShape,
        color = containerColor,
        modifier = modifier,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}
