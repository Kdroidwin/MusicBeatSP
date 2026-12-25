package com.music.bitchord.feature.tageditor.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.music.bitchord.R

@Composable
fun TagEditorSaveFab(
    isSaving: Boolean,
    onSaveClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    usePlayerDesign: Boolean = false,
) {
    FloatingActionButton(
        onClick = { if (!isSaving && enabled) onSaveClick() },
        shape = RoundedCornerShape(18.dp),
        containerColor = when {
            !enabled -> MaterialTheme.colorScheme.surfaceVariant
            usePlayerDesign -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.primaryContainer
        },
        contentColor = when {
            !enabled -> MaterialTheme.colorScheme.onSurfaceVariant
            usePlayerDesign -> MaterialTheme.colorScheme.onPrimary
            else -> MaterialTheme.colorScheme.onPrimaryContainer
        },
        modifier = modifier,
    ) {
        if (isSaving) {
            CircularProgressIndicator(
                strokeWidth = 2.5.dp,
                modifier = Modifier.size(24.dp),
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.Save,
                contentDescription = stringResource(R.string.tag_editor_save_tags),
                modifier = Modifier.size(24.dp),
            )
        }
    }
}
