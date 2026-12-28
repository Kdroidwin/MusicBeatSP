package com.music.bitchord.feature.tageditor.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.music.bitchord.R
import com.music.bitchord.data.model.Song
import com.music.bitchord.ui.components.IosMenuShape
import com.music.bitchord.ui.components.iosMenuColors
import com.music.bitchord.ui.components.iosMenuPanel
import com.music.bitchord.ui.player.LocalPlayerMenuBackdropState
import com.music.bitchord.ui.player.PlayerMenuBackdropState
import com.music.bitchord.ui.theme.ArtworkPalette
import com.music.bitchord.ui.theme.LocalPlayerMenuPalette

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TagEditorTopBar(
    onBackClick: () -> Unit,
    onSearchOnlineImage: () -> Unit,
    onSearchMusicBrainz: (() -> Unit)? = null,
    onShowHistory: (() -> Unit)? = null,
    onSwapTitleAndComment: (() -> Unit)? = null,
    onResetTags: () -> Unit,
    usePlayerDesign: Boolean = false,
    playerMenuPalette: ArtworkPalette? = null,
    backdropSong: Song? = null,
    modifier: Modifier = Modifier,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val menuPalette = playerMenuPalette.takeIf { usePlayerDesign }

    CompositionLocalProvider(
        LocalPlayerMenuPalette provides menuPalette,
        // Use this editor's song backdrop instead of inheriting the player
        // backdrop: the editor may be opened for a different track.
        LocalPlayerMenuBackdropState provides (
            if (usePlayerDesign) {
                backdropSong?.let { PlayerMenuBackdropState(it, emptyList()) }
            } else {
                null
            }
        ),
    ) {
    TopAppBar(
        title = {
            Text(
                text = stringResource(R.string.tag_editor),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
            )
        },
        navigationIcon = {
            IconButton(onClick = onBackClick) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.back),
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
        },
        actions = {
            Box {
                val playerMenuColors = if (usePlayerDesign) iosMenuColors() else null
                IconButton(onClick = { menuOpen = true }) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = stringResource(R.string.tag_editor_more_options),
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }

                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                    containerColor = playerMenuColors?.let { Color.Transparent } ?: MenuDefaults.containerColor,
                    shape = if (playerMenuColors != null) IosMenuShape else RoundedCornerShape(48.dp),
                    modifier = if (playerMenuColors != null) {
                        Modifier.iosMenuPanel(
                            colors = playerMenuColors,
                            translucent = false,
                        )
                    } else {
                        Modifier.clip(RoundedCornerShape(48.dp))
                    },
                ) {
                    if (onSearchMusicBrainz != null) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    stringResource(R.string.musicbrainz_search_action),
                                    color = playerMenuColors?.label ?: MaterialTheme.colorScheme.onSurface,
                                )
                            },
                            onClick = {
                                menuOpen = false
                                onSearchMusicBrainz()
                            },
                        )
                    }
                    if (onShowHistory != null) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    stringResource(R.string.tag_editor_history),
                                    color = playerMenuColors?.label ?: MaterialTheme.colorScheme.onSurface,
                                )
                            },
                            onClick = {
                                menuOpen = false
                                onShowHistory()
                            },
                        )
                    }
                    if (onSwapTitleAndComment != null) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    stringResource(R.string.tag_editor_swap_title_comment),
                                    color = playerMenuColors?.label ?: MaterialTheme.colorScheme.onSurface,
                                )
                            },
                            onClick = {
                                menuOpen = false
                                onSwapTitleAndComment()
                            },
                        )
                    }
                    DropdownMenuItem(
                        text = {
                            Text(
                                stringResource(R.string.tag_editor_search_online_image),
                                color = playerMenuColors?.label ?: MaterialTheme.colorScheme.onSurface,
                            )
                        },
                        onClick = {
                            menuOpen = false
                            onSearchOnlineImage()
                        },
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                stringResource(R.string.tag_editor_restore_original_tags),
                                color = playerMenuColors?.label ?: MaterialTheme.colorScheme.onSurface,
                            )
                        },
                        onClick = {
                            menuOpen = false
                            onResetTags()
                        },
                    )
                }
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = androidx.compose.ui.graphics.Color.Transparent,
            scrolledContainerColor = androidx.compose.ui.graphics.Color.Transparent,
            navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            actionIconContentColor = MaterialTheme.colorScheme.onSurface,
        ),
        modifier = modifier,
    )
    }
}
