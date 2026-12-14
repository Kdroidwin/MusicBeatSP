package com.music.bitchord.feature.library.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.music.bitchord.R
import com.music.bitchord.feature.localmusic.domain.model.LocalPlaylist
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.ROW_ART_PX
import com.music.bitchord.feature.localmusic.ui.components.rememberM3uExportAction
import com.music.bitchord.ui.components.IosMenuShape
import com.music.bitchord.ui.components.iosMenuPanel
import com.music.bitchord.ui.theme.LocalPlayerMenuPalette
import com.music.bitchord.ui.theme.rememberArtworkPalette
import dev.chrisbanes.haze.HazeState

/**
 * Grid presentation card for a user-created playlist.
 */
@Composable
fun LibraryPlaylistCard(
    playlist: LocalPlaylist,
    onClick: () -> Unit,
    onPlay: () -> Unit,
    onRename: () -> Unit,
    onEditSmartPlaylist: () -> Unit = {},
    onDelete: () -> Unit,
    onChangeCover: () -> Unit = {},
    onResetCover: () -> Unit = {},
    onChangeLogo: () -> Unit = {},
    onResetLogo: () -> Unit = {},
    canMoveUp: Boolean = false,
    canMoveDown: Boolean = false,
    onMoveUp: () -> Unit = {},
    onMoveDown: () -> Unit = {},
    librarySongs: List<Song> = emptyList(),
    resolvedTrackCount: Int = playlist.songIds.size,
    showPlayButton: Boolean = true,
    menuUsesArtworkColor: Boolean = true,
    frostedOverflowMenu: Boolean = false,
    hazeState: HazeState? = null,
    modifier: Modifier = Modifier,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val exportM3u = rememberM3uExportAction(playlist, librarySongs)
    val cover = playlist.customCoverUrl ?: playlist.coverUrl
    val menuPalette = if (menuOpen && menuUsesArtworkColor) {
        rememberArtworkPalette(cover, artPx = ROW_ART_PX)
    } else {
        null
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
        color = Color.Transparent,
        shape = RoundedCornerShape(20.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)),
                contentAlignment = Alignment.Center,
            ) {
                if (!cover.isNullOrBlank()) {
                    AsyncImage(
                        model = cover,
                        contentDescription = playlist.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize(),
                    )
                } else {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(46.dp),
                    )
                }

                if (showPlayButton && resolvedTrackCount > 0) {
                    IconButton(
                        onClick = onPlay,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                            .size(40.dp),
                        colors = IconButtonDefaults.iconButtonColors(
                            containerColor = Color.Black.copy(alpha = 0.55f),
                            contentColor = Color.White,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = stringResource(R.string.play),
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    AutoFitPlaylistName(
                        name = playlist.name,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (playlist.smartDefinition != null) {
                            stringResource(R.string.smart_playlist_track_count, resolvedTrackCount)
                        } else {
                            "$resolvedTrackCount ${if (resolvedTrackCount == 1) "song" else "songs"}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }

                Box {
                    IconButton(
                        onClick = { menuOpen = true },
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = stringResource(R.string.more),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }

                    CompositionLocalProvider(
                        LocalPlayerMenuPalette provides menuPalette,
                        LocalContentColor provides (menuPalette?.onBackground ?: MaterialTheme.colorScheme.onSurface),
                    ) {
                        DropdownMenu(
                            expanded = menuOpen,
                            onDismissRequest = { menuOpen = false },
                            modifier = if (frostedOverflowMenu) {
                                Modifier.iosMenuPanel(
                                    translucent = true,
                                    hazeState = hazeState,
                                    rimOverride = Color.Transparent,
                                )
                            } else Modifier,
                            shape = if (frostedOverflowMenu) IosMenuShape else RoundedCornerShape(16.dp),
                            containerColor = if (frostedOverflowMenu) Color.Transparent
                            else menuPalette?.background ?: MaterialTheme.colorScheme.surfaceContainerHigh,
                        ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.change_playlist_cover)) },
                            onClick = {
                                menuOpen = false
                                onChangeCover()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.use_playlist_logo)) },
                            onClick = {
                                menuOpen = false
                                onChangeLogo()
                            },
                        )
                        if (!playlist.customLogoUrl.isNullOrBlank()) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.reset_playlist_logo)) },
                                onClick = {
                                    menuOpen = false
                                    onResetLogo()
                                },
                            )
                        }
                        if (!playlist.customCoverUrl.isNullOrBlank()) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.reset_playlist_cover)) },
                                onClick = {
                                    menuOpen = false
                                    onResetCover()
                                },
                            )
                        }
                        if (playlist.smartDefinition == null) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.export_m3u)) },
                                onClick = {
                                    menuOpen = false
                                    exportM3u()
                                },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.move_playlist_up)) },
                            enabled = canMoveUp,
                            onClick = {
                                menuOpen = false
                                onMoveUp()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.move_playlist_down)) },
                            enabled = canMoveDown,
                            onClick = {
                                menuOpen = false
                                onMoveDown()
                            },
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    stringResource(
                                        if (playlist.smartDefinition != null) R.string.edit_smart_playlist_rules
                                        else R.string.rename_playlist,
                                    ),
                                )
                            },
                            leadingIcon = {
                                Icon(Icons.Rounded.Edit, contentDescription = null)
                            },
                            onClick = {
                                menuOpen = false
                                if (playlist.smartDefinition != null) onEditSmartPlaylist() else onRename()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) },
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.Delete,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            },
                            onClick = {
                                menuOpen = false
                                onDelete()
                            },
                        )
                        }
                    }
                }
            }
        }
    }
}
