package com.music.bitchord.feature.recognition

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresPermission
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.R

/** Small Search-tab entry point to the on-device SongRec fingerprinting flow. */
@Composable
fun SongRecognitionDialog(
    onDismiss: () -> Unit,
    onRecognized: (ShazamTrack) -> Unit,
) {
    val context = LocalContext.current
    val localeTag = remember(context) {
        val locales = context.resources.configuration.locales
        if (locales.isEmpty) java.util.Locale.getDefault().toLanguageTag()
        else locales[0].toLanguageTag()
    }
    val scope = rememberCoroutineScope()
    val session = remember(scope, localeTag) { RecognitionSession(scope, localeTag) }
    val state by session.state.collectAsStateWithLifecycle()
    val level by session.level.collectAsStateWithLifecycle()
    var hasMicrophonePermission by remember(context) {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO,
            ) == PackageManager.PERMISSION_GRANTED,
        )
    }

    val permissionRequest = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasMicrophonePermission = granted
        if (granted) session.startIfAuthorized()
    }

    DisposableEffect(session) {
        onDispose { session.stop() }
    }

    val status = when (val current = state) {
        RecognitionSessionState.Ready -> stringResource(R.string.recognition_ready)
        RecognitionSessionState.Listening -> stringResource(R.string.recognition_listening)
        RecognitionSessionState.Searching -> stringResource(R.string.recognition_searching)
        RecognitionSessionState.NoMatch -> stringResource(R.string.recognition_no_match)
        RecognitionSessionState.Failed -> stringResource(R.string.recognition_failed)
        is RecognitionSessionState.Found -> "${current.track.title}\n${current.track.artist}"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.recognition_title)) },
        text = {
            Column {
                Text(
                    text = if (hasMicrophonePermission) status else stringResource(R.string.recognition_microphone_permission),
                    style = MaterialTheme.typography.bodyMedium,
                )
                when (state) {
                    RecognitionSessionState.Listening -> {
                        Spacer(Modifier.height(16.dp))
                        LinearProgressIndicator(
                            progress = { level.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    RecognitionSessionState.Searching -> {
                        Spacer(Modifier.height(16.dp))
                        CircularProgressIndicator()
                    }
                    else -> Unit
                }
            }
        },
        confirmButton = {
            when (val current = state) {
                is RecognitionSessionState.Found -> TextButton(
                    onClick = {
                        onRecognized(current.track)
                        onDismiss()
                    },
                ) { Text(stringResource(R.string.recognition_search)) }
                RecognitionSessionState.Ready,
                RecognitionSessionState.NoMatch,
                RecognitionSessionState.Failed -> TextButton(
                    onClick = {
                        if (hasMicrophonePermission) session.startIfAuthorized()
                        else permissionRequest.launch(Manifest.permission.RECORD_AUDIO)
                    },
                ) { Text(stringResource(R.string.recognition_listen)) }
                RecognitionSessionState.Listening,
                RecognitionSessionState.Searching -> Unit
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}

@RequiresPermission(Manifest.permission.RECORD_AUDIO)
private fun RecognitionSession.startIfAuthorized() = start()
