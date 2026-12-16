package com.music.bitchord.ui.screens.equalizer.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.R
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.playback.ConvolutionImpulseFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun EbuR128Controls(
    enabled: Boolean,
    targetLufs: Float,
    onEnabledChange: (Boolean) -> Unit,
    onTargetChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.ebu_r128), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(stringResource(R.string.ebu_r128_description), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = enabled, onCheckedChange = onEnabledChange)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.ebu_r128_target), modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            Text("${"%.0f".format(targetLufs)} LUFS", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Slider(
            value = targetLufs,
            onValueChange = onTargetChange,
            valueRange = -23f..-9f,
            steps = 13,
            enabled = enabled,
        )
        Text(stringResource(R.string.ebu_r128_scan_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun ConvolutionEqControls(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val enabled by AppSettings.convolutionEqEnabled.collectAsStateWithLifecycle()
    val impulseName by AppSettings.convolutionEqImpulseName.collectAsStateWithLifecycle()
    var importing by remember { mutableStateOf(false) }
    var importFailed by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            importing = true
            importFailed = false
            scope.launch {
                val imported = withContext(Dispatchers.IO) {
                    runCatching { ConvolutionImpulseFile.import(context, uri) }
                }
                importing = false
                imported.onSuccess {
                    AppSettings.setConvolutionEqImpulseName(it.displayName)
                }.onFailure {
                    importFailed = true
                }
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.convolution_eq), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(stringResource(R.string.convolution_eq_description), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(
                checked = enabled,
                onCheckedChange = AppSettings::setConvolutionEqEnabled,
                enabled = impulseName.isNotBlank(),
            )
        }
        Text(
            if (impulseName.isBlank()) stringResource(R.string.convolution_eq_no_impulse)
            else stringResource(R.string.convolution_eq_selected, impulseName),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(enabled = !importing, onClick = { picker.launch(arrayOf("*/*")) }) {
                Text(stringResource(if (importing) R.string.convolution_eq_importing else R.string.convolution_eq_import))
            }
            if (impulseName.isNotBlank()) {
                TextButton(enabled = !importing, onClick = {
                    importing = true
                    scope.launch {
                        withContext(Dispatchers.IO) { ConvolutionImpulseFile.delete(context) }
                        AppSettings.setConvolutionEqImpulseName("")
                        importing = false
                    }
                }) {
                    Text(stringResource(R.string.convolution_eq_remove))
                }
            }
        }
        if (importFailed) {
            Text(stringResource(R.string.convolution_eq_import_failed), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
    }
}
