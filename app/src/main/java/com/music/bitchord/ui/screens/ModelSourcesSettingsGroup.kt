package com.music.bitchord.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.music.bitchord.R
import com.music.bitchord.data.lyrics.CtcModelStore
import com.music.bitchord.data.model.ModelFileAccess
import com.music.bitchord.data.model.ModelSelectionStore
import com.music.bitchord.data.model.ModelSource
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.feature.lyrics.PlamoLyricsTranslation
import com.music.bitchord.playback.smart.AutomixModelStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Model source controls for app-managed downloads or seekable files selected from any folder. */
@Composable
internal fun ModelSourcesSettingsGroup() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val selected = remember { mutableStateMapOf<ModelSource, String?>() }
    val managedReady = remember { mutableStateMapOf<ModelSource, Boolean>() }
    val progress = remember { mutableStateMapOf<ModelSource, Int>() }
    var pickerTarget by remember { mutableStateOf<ModelSource?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val target = pickerTarget
        pickerTarget = null
        if (uri == null || target == null) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                validateExternalModel(context, target, uri)
                ModelSelectionStore.select(context, target, uri.toString())
                selected[target] = uri.toString()
                Toast.makeText(context, R.string.model_source_external_selected, Toast.LENGTH_SHORT).show()
            } catch (failure: Exception) {
                runCatching {
                    context.contentResolver.releasePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                Toast.makeText(context, failure.message ?: context.getString(R.string.model_source_invalid), Toast.LENGTH_LONG).show()
            }
        }
    }

    LaunchedEffect(context) {
        val state = withContext(Dispatchers.IO) {
            ModelSource.entries.associateWith { source ->
                val hasExternal = !ModelSelectionStore.uri(context, source).isNullOrBlank()
                val ready = when (source) {
                    ModelSource.AUTOMIX_BEAT -> AutomixModelStore.isManagedModelReady(context, AutomixModelStore.Model.BEAT)
                    ModelSource.AUTOMIX_VOCALS -> AutomixModelStore.isManagedModelReady(context, AutomixModelStore.Model.VOCALS)
                    ModelSource.CTC_ALIGNER -> CtcModelStore.hasDownloadedModel(context)
                    ModelSource.PLAMO_TRANSLATION -> PlamoLyricsTranslation.hasDownloadedModel(context)
                }
                Triple(ModelSelectionStore.uri(context, source), ready, hasExternal)
            }
        }
        state.forEach { (key, value) ->
            selected[key] = value.first
            managedReady[key] = value.second
        }
    }

    SettingsGroup(
        header = stringResource(R.string.model_sources),
        footer = stringResource(R.string.model_sources_footer),
    ) {
        ModelSource.entries.forEachIndexed { index, source ->
            val title = stringResource(
                when (source) {
                    ModelSource.AUTOMIX_BEAT -> R.string.model_source_automix_beats
                    ModelSource.AUTOMIX_VOCALS -> R.string.model_source_automix_vocals
                    ModelSource.CTC_ALIGNER -> R.string.model_source_ctc
                    ModelSource.PLAMO_TRANSLATION -> R.string.model_source_plamo
                },
            )
            val active = progress[source]
            val external = selected[source] != null
            val status = when {
                active != null -> stringResource(R.string.model_source_downloading, active)
                external -> stringResource(R.string.model_source_external_active)
                managedReady[source] == true -> stringResource(R.string.model_source_managed_ready)
                else -> stringResource(R.string.model_source_managed_missing)
            }
            SettingsRow(
                icon = if (source == ModelSource.CTC_ALIGNER) Icons.Rounded.FolderOpen else Icons.Rounded.Memory,
                title = title,
                subtitle = status,
                enabled = true,
            )
            if (active != null) {
                LinearProgressIndicator(
                    progress = { active / 100f },
                    modifier = Modifier.fillMaxWidth().padding(start = TEXT_INSET, end = ROW_INSET, bottom = 10.dp),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = TEXT_INSET, end = ROW_INSET, bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    enabled = active == null,
                    onClick = {
                if (managedReady[source] != true && !canAppDownload(context)) {
                    Toast.makeText(context, R.string.model_source_no_app_download, Toast.LENGTH_LONG).show()
                    return@Button
                }
                        ModelSelectionStore.useManaged(context, source)
                        selected[source] = null
                        if (managedReady[source] == true) return@Button
                        scope.launch {
                            progress[source] = 0
                            try {
                                when (source) {
                                    ModelSource.AUTOMIX_BEAT -> AutomixModelStore.download(context, AutomixModelStore.Model.BEAT) { received, total ->
                                        progress[source] = percent(received, total)
                                    }
                                    ModelSource.AUTOMIX_VOCALS -> AutomixModelStore.download(context, AutomixModelStore.Model.VOCALS) { received, total ->
                                        progress[source] = percent(received, total)
                                    }
                                    ModelSource.CTC_ALIGNER -> CtcModelStore.download(context) { progress[source] = it }
                                    ModelSource.PLAMO_TRANSLATION -> PlamoLyricsTranslation.download(context) { received, total ->
                                        progress[source] = percent(received, total)
                                    }
                                }
                                managedReady[source] = true
                            } catch (failure: Exception) {
                                Toast.makeText(context, failure.message ?: context.getString(R.string.model_source_download_failed), Toast.LENGTH_LONG).show()
                            } finally {
                                progress.remove(source)
                            }
                        }
                    },
                ) {
                    Text(stringResource(if (managedReady[source] == true) R.string.model_source_use_managed else R.string.model_source_download_managed))
                }
                OutlinedButton(
                    enabled = active == null,
                    onClick = {
                        pickerTarget = source
                        picker.launch(arrayOf("*/*"))
                    },
                ) { Text(stringResource(if (external) R.string.model_source_change_file else R.string.model_source_choose_file)) }
            }
            OutlinedButton(
                enabled = active == null,
                onClick = {
                    val directUrl = when (source) {
                        ModelSource.AUTOMIX_BEAT -> AutomixModelStore.directUrl(AutomixModelStore.Model.BEAT)
                        ModelSource.AUTOMIX_VOCALS -> AutomixModelStore.directUrl(AutomixModelStore.Model.VOCALS)
                        ModelSource.CTC_ALIGNER -> CtcModelStore.directUrl()
                        ModelSource.PLAMO_TRANSLATION -> PlamoLyricsTranslation.modelDirectUrl()
                    }
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(directUrl))) }
                        .onFailure { Toast.makeText(context, R.string.model_source_browser_failed, Toast.LENGTH_SHORT).show() }
                },
                modifier = Modifier.fillMaxWidth().padding(start = TEXT_INSET, end = ROW_INSET, bottom = 12.dp),
            ) { Text(stringResource(R.string.model_source_download_browser)) }
            if (index < ModelSource.entries.lastIndex) RowDivider()
        }
    }
}

private suspend fun validateExternalModel(context: Context, source: ModelSource, uri: Uri) = withContext(Dispatchers.IO) {
    val access = ModelFileAccess.openUri(context, uri)
    try {
        when (source) {
            ModelSource.AUTOMIX_BEAT, ModelSource.AUTOMIX_VOCALS -> {
                val model = if (source == ModelSource.AUTOMIX_BEAT) AutomixModelStore.Model.BEAT else AutomixModelStore.Model.VOCALS
                require(access.sizeBytes == model.expectedBytes && access.sha256() == model.sha256) {
                    context.getString(R.string.model_source_invalid_automix)
                }
            }
            ModelSource.CTC_ALIGNER -> require(access.sizeBytes == CtcModelStore.MODEL_BYTES) {
                context.getString(R.string.model_source_invalid_ctc)
            }
            ModelSource.PLAMO_TRANSLATION -> require(
                access.sizeBytes >= PlamoLyricsTranslation.MODEL_BYTES &&
                    access.readPrefix(4).contentEquals(byteArrayOf(0x47, 0x47, 0x55, 0x46)),
            ) { context.getString(R.string.model_source_invalid_plamo) }
        }
    } finally {
        access.close()
    }
}

private fun canAppDownload(context: Context): Boolean =
    !context.packageName.endsWith(".nointernet") && !AppSettings.offlineMode.value

private fun percent(received: Long, total: Long): Int =
    if (total > 0L) (received * 100L / total).toInt().coerceIn(0, 100) else 0
