package com.music.bitchord.feature.library.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.music.bitchord.R
import com.music.bitchord.data.model.ROW_ART_PX
import com.music.bitchord.ui.components.IosMenuShape
import com.music.bitchord.ui.components.iosMenuPanel
import com.music.bitchord.ui.theme.LocalPlayerMenuPalette
import com.music.bitchord.ui.theme.rememberArtworkPalette
import dev.chrisbanes.haze.HazeState

/** Actions for the virtual Favorites playlist, backed by the same image and M3U flows as playlists. */
@Composable
fun LibraryFavoritesActionsMenu(
    hasCover: Boolean,
    hasLogo: Boolean,
    onChangeCover: () -> Unit,
    onResetCover: () -> Unit,
    onChangeLogo: () -> Unit,
    onResetLogo: () -> Unit,
    onExportM3u: () -> Unit,
    frosted: Boolean = false,
    hazeState: HazeState? = null,
    artworkUrl: String? = null,
) {
    var expanded by remember { mutableStateOf(false) }
    val artworkPalette = if (expanded && !artworkUrl.isNullOrBlank()) {
        rememberArtworkPalette(artworkUrl, artPx = ROW_ART_PX)
    } else {
        null
    }
    val menuPalette = artworkPalette ?: LocalPlayerMenuPalette.current
    Box {
        IconButton(onClick = { expanded = true }, modifier = Modifier.size(32.dp)) {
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
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = if (frosted) Modifier.iosMenuPanel(
                    translucent = true,
                    hazeState = hazeState,
                    rimOverride = Color.Transparent,
                ) else Modifier,
                shape = if (frosted) IosMenuShape else RoundedCornerShape(16.dp),
                containerColor = if (frosted) Color.Transparent
                else menuPalette?.background ?: MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.change_playlist_cover)) },
                onClick = { expanded = false; onChangeCover() },
            )
            if (hasCover) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.reset_playlist_cover)) },
                    onClick = { expanded = false; onResetCover() },
                )
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.use_playlist_logo)) },
                onClick = { expanded = false; onChangeLogo() },
            )
            if (hasLogo) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.reset_playlist_logo)) },
                    onClick = { expanded = false; onResetLogo() },
                )
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.export_m3u)) },
                onClick = { expanded = false; onExportM3u() },
            )
            }
        }
    }
}
