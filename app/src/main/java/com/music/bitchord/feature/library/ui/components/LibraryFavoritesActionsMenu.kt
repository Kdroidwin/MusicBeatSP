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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.music.bitchord.R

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
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }, modifier = Modifier.size(32.dp)) {
            Icon(
                imageVector = Icons.Rounded.MoreVert,
                contentDescription = stringResource(R.string.more),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = RoundedCornerShape(16.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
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
