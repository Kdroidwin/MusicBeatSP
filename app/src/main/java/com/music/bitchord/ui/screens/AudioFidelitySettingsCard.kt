package com.music.bitchord.ui.screens

import android.media.AudioFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.R
import com.music.bitchord.data.NerdStats
import com.music.bitchord.playback.AudioOutputStatus
import com.music.bitchord.playback.audio.bitperfect.BitPerfectOutput

/** Compact, live summary using measured decoder and AudioTrack data only. */
@Composable
internal fun AudioFidelitySettingsCard(onClick: () -> Unit) {
    val source by NerdStats.current.collectAsStateWithLifecycle()
    val output by AudioOutputStatus.current.collectAsStateWithLifecycle()
    val bitPerfect by BitPerfectOutput.status.collectAsStateWithLifecycle()

    val hasTrack = source != null || bitPerfect.active || output.actualSampleRateHz != null
    val bitPerfectVerified = bitPerfect.active && bitPerfect.exact && !bitPerfect.dacLimited
    val status = when {
        bitPerfectVerified -> stringResource(R.string.audio_fidelity_bit_perfect)
        bitPerfect.active && bitPerfect.dacLimited -> stringResource(R.string.audio_fidelity_dac_conversion)
        bitPerfect.active && !bitPerfect.exact -> stringResource(R.string.audio_fidelity_modified)
        else -> stringResource(R.string.audio_fidelity_unverified)
    }
    val statusColor = when {
        bitPerfectVerified -> Color(0xFF23A56C)
        bitPerfect.active && bitPerfect.dacLimited -> Color(0xFFCC8A28)
        bitPerfect.active && !bitPerfect.exact -> Color(0xFFCC8A28)
        else -> MaterialTheme.colorScheme.primary
    }

    val sourceRate = if (bitPerfect.active) {
        bitPerfect.sourceRateHz.takeIf { it > 0 }
    } else {
        source?.sampleRateHz?.takeIf { it > 0 }
    }
    val outputRate = if (bitPerfect.active) {
        bitPerfect.sampleRateHz.takeIf { it > 0 }
    } else {
        output.actualSampleRateHz?.takeIf { it > 0 }
    }
    val sourceBits = if (bitPerfect.active) {
        bitPerfect.sourceBits.takeIf { it > 0 }
    } else {
        source?.bitDepth?.takeIf { it > 0 }
    }
    val outputBits = if (bitPerfect.active) {
        bitPerfect.outputBits.takeIf { it > 0 }
    } else {
        when (output.actualEncoding) {
            AudioFormat.ENCODING_PCM_16BIT -> 16
            AudioFormat.ENCODING_PCM_24BIT_PACKED -> 24
            AudioFormat.ENCODING_PCM_32BIT, AudioFormat.ENCODING_PCM_FLOAT -> 32
            else -> null
        }
    }
    val formatLine = buildList {
        sourceRate?.let { add("${formatRate(it)} ${stringResource(R.string.audio_fidelity_source)}") }
        sourceBits?.let { add("${it}-bit ${stringResource(R.string.audio_fidelity_source)}") }
        outputRate?.let { add("${formatRate(it)} ${stringResource(R.string.audio_fidelity_output)}") }
        outputBits?.let { add("${it}-bit ${stringResource(R.string.audio_fidelity_output)}") }
        if (isEmpty() && hasTrack) add(output.deviceName)
    }.joinToString(" · ")

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = if (hasTrack) 12.dp else 10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.GraphicEq,
                contentDescription = null,
                tint = statusColor,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.audio_fidelity),
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (hasTrack) {
                        Text(
                            text = status,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                            color = statusColor,
                            modifier = Modifier
                                .background(statusColor.copy(alpha = 0.12f), RoundedCornerShape(999.dp))
                                .border(0.5.dp, statusColor.copy(alpha = 0.32f), RoundedCornerShape(999.dp))
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                    }
                }
                Text(
                    text = when {
                        !hasTrack -> stringResource(R.string.audio_fidelity_idle)
                        formatLine.isNotBlank() -> formatLine
                        else -> output.deviceName
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = stringResource(R.string.audio_fidelity_subtitle),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

private fun formatRate(rateHz: Int): String = if (rateHz % 1000 == 0) {
    "${rateHz / 1000} kHz"
} else {
    "%.1f kHz".format(java.util.Locale.ROOT, rateHz / 1000.0)
}
