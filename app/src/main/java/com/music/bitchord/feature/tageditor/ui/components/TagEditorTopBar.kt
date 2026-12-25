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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.music.bitchord.R
import com.music.bitchord.ui.theme.ArtworkPalette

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
    modifier: Modifier = Modifier,
) {
    var menuOpen by remember { mutableStateOf(false) }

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
                    containerColor = if (usePlayerDesign) {
                        playerMenuPalette?.background ?: MaterialTheme.colorScheme.surfaceContainerHigh
                    } else {
                        MenuDefaults.containerColor
                    },
                    modifier = Modifier.clip(RoundedCornerShape(48.dp)),
                ) {
                    if (onSearchMusicBrainz != null) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.musicbrainz_search_action)) },
                            onClick = {
                                menuOpen = false
                                onSearchMusicBrainz()
                            },
                        )
                    }
                    if (onShowHistory != null) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.tag_editor_history)) },
                            onClick = {
                                menuOpen = false
                                onShowHistory()
                            },
                        )
                    }
                    if (onSwapTitleAndComment != null) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.tag_editor_swap_title_comment)) },
                            onClick = {
                                menuOpen = false
                                onSwapTitleAndComment()
                            },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.tag_editor_search_online_image)) },
                        onClick = {
                            menuOpen = false
                            onSearchOnlineImage()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.tag_editor_restore_original_tags)) },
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
