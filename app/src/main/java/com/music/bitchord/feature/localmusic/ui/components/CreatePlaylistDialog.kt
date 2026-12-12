package com.music.bitchord.feature.localmusic.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.music.bitchord.R
import com.music.bitchord.ui.components.iosMenuPanel
import dev.chrisbanes.haze.HazeState

/**
 * Dialog to create a new local playlist or rename an existing one.
 */
@Composable
fun CreatePlaylistDialog(
    initialName: String = "",
    title: String? = null,
    confirmText: String? = null,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    frosted: Boolean = false,
    onImportM3u: (() -> Unit)? = null,
    hazeState: HazeState? = null,
    modifier: Modifier = Modifier,
) {
    var name by remember { mutableStateOf(initialName) }
    val dialogTitle = title ?: stringResource(R.string.new_playlist)
    val confirmLabel = confirmText ?: stringResource(R.string.create_playlist)

    if (onImportM3u != null) {
        val useGlass = frosted
        AlertDialog(
            onDismissRequest = onDismiss,
            modifier = modifier.then(
                if (useGlass) Modifier.iosMenuPanel(
                    translucent = true,
                    hazeState = hazeState,
                    rimOverride = Color.Transparent,
                ) else Modifier,
            ),
            containerColor = if (useGlass) Color.Transparent else MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = if (useGlass) RoundedCornerShape(30.dp) else RoundedCornerShape(24.dp),
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            title = { Text(text = dialogTitle, style = MaterialTheme.typography.titleLarge) },
            text = { PlaylistNameFields(name = name, onNameChange = { name = it }) },
            confirmButton = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = onImportM3u,
                        contentPadding = PaddingValues(horizontal = 6.dp),
                    ) { Text(stringResource(R.string.import_m3u_m3u8_short)) }
                    TextButton(
                        onClick = onDismiss,
                        contentPadding = PaddingValues(horizontal = 6.dp),
                    ) { Text(stringResource(R.string.cancel)) }
                    TextButton(
                        onClick = { if (name.isNotBlank()) onConfirm(name.trim()) },
                        enabled = name.isNotBlank(),
                        contentPadding = PaddingValues(horizontal = 6.dp),
                    ) { Text(confirmLabel) }
                }
            },
            dismissButton = {},
        )
    } else {
        AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            title = { Text(text = dialogTitle, style = MaterialTheme.typography.titleLarge) },
            text = { PlaylistNameFields(name = name, onNameChange = { name = it }) },
            confirmButton = {
                TextButton(
                    onClick = { if (name.isNotBlank()) onConfirm(name.trim()) },
                    enabled = name.isNotBlank(),
                ) { Text(confirmLabel) }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
            },
            shape = RoundedCornerShape(24.dp),
            modifier = modifier,
        )
    }
}

@Composable
private fun PlaylistNameFields(name: String, onNameChange: (String) -> Unit) {
    Column {
        Text(
            text = stringResource(R.string.playlist_name_prompt),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.playlist_name_line_break_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedTextField(
            value = name,
            onValueChange = onNameChange,
            singleLine = false,
            maxLines = 3,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(stringResource(R.string.playlist_name)) },
        )
    }
}
