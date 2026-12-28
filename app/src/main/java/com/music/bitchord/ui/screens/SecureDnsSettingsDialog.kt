package com.music.bitchord.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.R
import com.music.bitchord.data.net.SecureDns
import com.music.bitchord.data.net.SecureDnsMode
import com.music.bitchord.data.settings.AppSettings

@Composable
internal fun SecureDnsSettingsDialog(onDismiss: () -> Unit) {
    val savedMode by AppSettings.secureDnsMode.collectAsStateWithLifecycle()
    val savedUrl by AppSettings.secureDnsCustomUrl.collectAsStateWithLifecycle()
    var selectedMode by rememberSaveable(savedMode) { mutableStateOf(savedMode) }
    var draftUrl by rememberSaveable(savedUrl) { mutableStateOf(savedUrl) }
    var showError by rememberSaveable { mutableStateOf(false) }

    val modeLabels = mapOf(
        SecureDnsMode.OFF to R.string.secure_dns_off_label,
        SecureDnsMode.CLOUDFLARE to R.string.secure_dns_cloudflare,
        SecureDnsMode.GOOGLE to R.string.secure_dns_google,
        SecureDnsMode.QUAD9 to R.string.secure_dns_quad9,
        SecureDnsMode.ADGUARD to R.string.secure_dns_adguard,
        SecureDnsMode.CUSTOM to R.string.secure_dns_custom,
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.secure_dns)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                SecureDnsMode.entries.forEach { mode ->
                    val detail = when (mode) {
                        SecureDnsMode.OFF -> stringResource(R.string.secure_dns_off_detail)
                        SecureDnsMode.CUSTOM -> savedUrl.ifBlank { stringResource(R.string.secure_dns_custom_detail) }
                        else -> mode.endpointUrl.orEmpty().removePrefix("https://")
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                selectedMode = mode
                                showError = false
                                if (mode != SecureDnsMode.CUSTOM) {
                                    AppSettings.setSecureDnsMode(mode)
                                    onDismiss()
                                }
                            }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = selectedMode == mode,
                            onClick = {
                                selectedMode = mode
                                showError = false
                                if (mode != SecureDnsMode.CUSTOM) {
                                    AppSettings.setSecureDnsMode(mode)
                                    onDismiss()
                                }
                            },
                        )
                        Column(modifier = Modifier.padding(start = 8.dp)) {
                            Text(
                                text = stringResource(modeLabels.getValue(mode)),
                                style = MaterialTheme.typography.bodyLarge,
                            )
                            Text(
                                text = detail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                if (selectedMode == SecureDnsMode.CUSTOM) {
                    OutlinedTextField(
                        value = draftUrl,
                        onValueChange = {
                            draftUrl = it
                            showError = false
                        },
                        label = { Text(stringResource(R.string.secure_dns_custom_url_label)) },
                        placeholder = { Text(stringResource(R.string.secure_dns_custom_url_placeholder)) },
                        singleLine = true,
                        isError = showError,
                        supportingText = if (showError) {
                            { Text(stringResource(R.string.secure_dns_custom_url_invalid)) }
                        } else {
                            null
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(onDone = {
                            val normalized = SecureDns.normalizeCustomUrl(draftUrl)
                            if (normalized != null && AppSettings.setSecureDns(SecureDnsMode.CUSTOM, normalized)) {
                                onDismiss()
                            } else {
                                showError = true
                            }
                        }),
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    )
                }
                Text(
                    text = stringResource(R.string.secure_dns_footer),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
        },
        confirmButton = {
            if (selectedMode == SecureDnsMode.CUSTOM) {
                TextButton(onClick = {
                    val normalized = SecureDns.normalizeCustomUrl(draftUrl)
                    if (normalized != null && AppSettings.setSecureDns(SecureDnsMode.CUSTOM, normalized)) {
                        onDismiss()
                    } else {
                        showError = true
                    }
                }) {
                    Text(stringResource(R.string.save))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}
