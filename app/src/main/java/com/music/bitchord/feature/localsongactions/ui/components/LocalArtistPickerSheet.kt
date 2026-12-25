package com.music.bitchord.feature.localsongactions.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.data.model.ROW_ART_PX
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.ui.components.ArtworkBackdrop
import com.music.bitchord.ui.components.PlayerPopupSystemBars
import com.music.bitchord.ui.theme.rememberArtworkPalette
import com.music.bitchord.ui.theme.LocalPlayerMenuPalette
import com.music.bitchord.ui.theme.rememberSongArtworkUrl

/**
 * Separate modal bottom sheet presenting individual contributing artists for selection.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocalArtistPickerSheet(
    song: Song,
    artists: List<String>,
    onSelectArtist: (String) -> Unit,
    onDismissRequest: () -> Unit,
    allowArtworkColor: Boolean = true,
    showPlayerActions: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val playerMenuPalette = LocalPlayerMenuPalette.current
    val artworkUrl = if (playerMenuPalette == null) rememberSongArtworkUrl(song, ROW_ART_PX) else null
    val palette = playerMenuPalette ?: rememberArtworkPalette(artworkUrl, dark = true, artPx = ROW_ART_PX)
    val frostedPlayerDetails by AppSettings.frostedPlayerDetails.collectAsStateWithLifecycle()
    val hidePlayerPopupHandles by AppSettings.hidePlayerPopupHandles.collectAsStateWithLifecycle()
    val useArtworkBackdrop = playerMenuPalette != null || (frostedPlayerDetails && allowArtworkColor)
    val sheetShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    val foreground = if (useArtworkBackdrop) palette.onBackground else MaterialTheme.colorScheme.onSurface
    val secondary = if (useArtworkBackdrop) palette.onBackgroundVariant else MaterialTheme.colorScheme.onSurfaceVariant
    val container = if (useArtworkBackdrop) Color.Transparent else MaterialTheme.colorScheme.surfaceContainerHigh

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        shape = sheetShape,
        containerColor = container,
        dragHandle = if (showPlayerActions && hidePlayerPopupHandles) null else {
            { BottomSheetDefaults.DragHandle() }
        },
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        modifier = modifier,
    ) {
        PlayerPopupSystemBars(showPlayerActions)
        Box(Modifier.fillMaxWidth().clip(sheetShape)) {
            if (useArtworkBackdrop) {
                ArtworkBackdrop(
                    palette = palette,
                    imageUrl = artworkUrl,
                    modifier = Modifier.matchParentSize(),
                    washFraction = 0.75f,
                    artPx = ROW_ART_PX,
                )
            } else {
                Box(Modifier.matchParentSize().background(container))
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 16.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = "Artists",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = foreground,
                    )
                    Text(
                        text = song.title,
                        style = MaterialTheme.typography.bodyMedium,
                        color = secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                    thickness = 0.5.dp,
                    color = (if (useArtworkBackdrop) palette.onBackgroundVariant else MaterialTheme.colorScheme.outlineVariant)
                        .copy(alpha = 0.35f),
                )

                artists.forEach { artistName ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectArtist(artistName) }
                            .padding(horizontal = 22.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = null,
                            tint = foreground,
                            modifier = Modifier.size(24.dp),
                        )
                        Spacer(Modifier.width(18.dp))
                        Text(
                            text = artistName,
                            style = MaterialTheme.typography.bodyLarge,
                            color = foreground,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = secondary.copy(alpha = 0.7f),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
            }
        }
    }
}
