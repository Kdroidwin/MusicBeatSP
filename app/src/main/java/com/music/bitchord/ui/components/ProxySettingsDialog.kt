package com.music.bitchord.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.music.bitchord.R
import com.music.bitchord.data.proxy.ProxyConfig
import com.music.bitchord.data.proxy.ProxyProtocol
import com.music.bitchord.data.proxy.ProxyValidationError
import com.music.bitchord.data.settings.AppSettings

@Composable
fun ProxySettingsDialog(show: Boolean, onDismiss: () -> Unit) {
    if (!show) return

    var draft by remember(show) { mutableStateOf(AppSettings.proxyConfig) }
    var protocolMenuExpanded by remember { mutableStateOf(false) }
    var saveFailed by remember { mutableStateOf(false) }
    val validation = draft.validationError(requireConfigured = draft.enabled)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.proxy)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 560.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.proxy_enable))
                        Text(
                            stringResource(R.string.proxy_enable_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = draft.enabled,
                        onCheckedChange = {
                            draft = draft.copy(enabled = it)
                            saveFailed = false
                        },
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(stringResource(R.string.proxy_protocol), style = MaterialTheme.typography.labelLarge)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { protocolMenuExpanded = true }) {
                        Text(protocolLabel(draft.protocol))
                    }
                    DropdownMenu(
                        expanded = protocolMenuExpanded,
                        onDismissRequest = { protocolMenuExpanded = false },
                    ) {
                        ProxyProtocol.entries.forEach { protocol ->
                            DropdownMenuItem(
                                text = { Text(protocolLabel(protocol)) },
                                onClick = {
                                    draft = draft.copy(protocol = protocol)
                                    protocolMenuExpanded = false
                                },
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = draft.host,
                    onValueChange = { draft = draft.copy(host = it); saveFailed = false },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.proxy_host)) },
                    placeholder = { Text(stringResource(R.string.proxy_host_hint)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = if (draft.port == 0) "" else draft.port.toString(),
                    onValueChange = { value ->
                        draft = draft.copy(port = value.filter(Char::isDigit).toIntOrNull() ?: 0)
                        saveFailed = false
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.proxy_port)) },
                    placeholder = { Text(stringResource(R.string.proxy_port_hint)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = draft.username,
                    onValueChange = { draft = draft.copy(username = it); saveFailed = false },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.proxy_username)) },
                    singleLine = true,
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = draft.password,
                    onValueChange = { draft = draft.copy(password = it); saveFailed = false },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.proxy_password)) },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    stringResource(R.string.proxy_credentials_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (draft.protocol == ProxyProtocol.HTTPS) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        stringResource(R.string.proxy_https_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                validation?.let { error ->
                    Spacer(Modifier.height(8.dp))
                    Text(
                        stringResource(validationMessage(error)),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (saveFailed) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        stringResource(R.string.proxy_save_failed),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = validation == null,
                onClick = {
                    if (AppSettings.setProxyConfig(draft)) onDismiss() else saveFailed = true
                },
            ) { Text(stringResource(R.string.proxy_save)) }
        },
        dismissButton = {
            Row {
                TextButton(onClick = { draft = ProxyConfig(); saveFailed = false }) {
                    Text(stringResource(R.string.proxy_reset))
                }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
            }
        },
    )
}

@Composable
private fun protocolLabel(protocol: ProxyProtocol): String = stringResource(
    when (protocol) {
        ProxyProtocol.HTTP -> R.string.proxy_protocol_http
        ProxyProtocol.HTTPS -> R.string.proxy_protocol_https
        ProxyProtocol.SOCKS5 -> R.string.proxy_protocol_socks5
    },
)

private fun validationMessage(error: ProxyValidationError): Int = when (error) {
    ProxyValidationError.HOST_REQUIRED -> R.string.proxy_host_required
    ProxyValidationError.HOST_INVALID -> R.string.proxy_invalid_host
    ProxyValidationError.PORT_REQUIRED -> R.string.proxy_port_required
    ProxyValidationError.PORT_INVALID -> R.string.proxy_invalid_port
}
