package com.music.bitchord.ui.player

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.R
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.playback.mastering.MasteringMeters
import kotlinx.coroutines.delay
import java.util.Locale

/** Meter switches and, while any is on, their live readings. */
@Composable
internal fun MasteringMeterSettings() {
    val loudness by AppSettings.loudnessMeterEnabled.collectAsStateWithLifecycle()
    val r128 by AppSettings.ebuR128MeterEnabled.collectAsStateWithLifecycle()
    val range by AppSettings.dynamicRangeMeterEnabled.collectAsStateWithLifecycle()
    val peak by AppSettings.truePeakMeterEnabled.collectAsStateWithLifecycle()
    val readings by produceState(MasteringMeters.readings, loudness, r128, range, peak) {
        while (loudness || r128 || range || peak) {
            value = MasteringMeters.readings
            delay(100)
        }
    }

    Column(Modifier.fillMaxWidth()) {
        MeterSwitch(R.string.loudness_meter, R.string.loudness_meter_subtitle, loudness, AppSettings::setLoudnessMeterEnabled)
        if (loudness) {
            Reading("${format(readings.momentaryLufs)} LUFS")
            val level = readings.momentaryLufs.takeUnless { it.isNaN() } ?: -60.0
            LinearProgressIndicator(
                progress = { ((level + 60.0) / 60.0).toFloat().coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 4.dp),
            )
        }
        MeterSwitch(R.string.ebu_r128_meter, R.string.ebu_r128_meter_subtitle, r128, AppSettings::setEbuR128MeterEnabled)
        if (r128) {
            Reading("Integrated ${format(readings.integratedLufs)} LUFS")
            Reading("Short-term ${format(readings.shortTermLufs)} LUFS")
            Reading("Momentary ${format(readings.momentaryLufs)} LUFS")
        }
        MeterSwitch(R.string.dynamic_range_meter, R.string.dynamic_range_meter_subtitle, range, AppSettings::setDynamicRangeMeterEnabled)
        if (range) Reading("DR ${format(readings.dynamicRangeDb)}")
        MeterSwitch(R.string.true_peak_meter, R.string.true_peak_meter_subtitle, peak, AppSettings::setTruePeakMeterEnabled)
        if (peak) {
            Reading("Peak ${format(readings.peakDbfs)} dBFS (max ${format(readings.maxPeakDbfs)})")
            Reading("True Peak ${format(readings.truePeakDbtp)} dBTP (max ${format(readings.maxTruePeakDbtp)})")
        }
        if (loudness || r128 || range || peak) {
            TextButton(onClick = MasteringMeters::reset, modifier = Modifier.padding(horizontal = 8.dp)) {
                Text(stringResource(R.string.meter_reset))
            }
        }
    }
}

private fun format(value: Double): String =
    if (value.isNaN() || value <= -119.0) "—" else String.format(Locale.US, "%.1f", value)

@Composable
private fun Reading(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.padding(horizontal = 18.dp, vertical = 2.dp),
    )
}

@Composable
private fun MeterSwitch(title: Int, subtitle: Int, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(title), style = MaterialTheme.typography.titleSmall)
            Text(
                stringResource(subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
