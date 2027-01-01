package com.music.bitchord.ui.screens.equalizer.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.R
import com.music.bitchord.data.settings.AppSettings
import kotlin.math.roundToInt

@Composable
fun MasteringControls(bitPerfect: Boolean) {
    val compressor by AppSettings.multibandCompressorEnabled.collectAsStateWithLifecycle()
    val limiter by AppSettings.truePeakLimiterEnabled.collectAsStateWithLifecycle()
    val bands by AppSettings.compressorBandValues.collectAsStateWithLifecycle()
    val lowCross by AppSettings.compressorLowCrossoverHz.collectAsStateWithLifecycle()
    val highCross by AppSettings.compressorHighCrossoverHz.collectAsStateWithLifecycle()
    val ceiling by AppSettings.truePeakLimiterCeilingTenthsDb.collectAsStateWithLifecycle()

    MasteringCard(
        title = stringResource(R.string.multiband_compressor),
        subtitle = stringResource(R.string.multiband_compressor_subtitle),
        checked = compressor,
        onCheckedChange = AppSettings::setMultibandCompressorEnabled,
    ) {
        LabeledSlider(stringResource(R.string.mbc_low_crossover, lowCross), lowCross.toFloat(), 60f..600f, !bitPerfect) {
            AppSettings.setCompressorLowCrossoverHz(it.roundToInt())
        }
        LabeledSlider(stringResource(R.string.mbc_high_crossover, highCross), highCross.toFloat(), 1000f..8000f, !bitPerfect) {
            AppSettings.setCompressorHighCrossoverHz(it.roundToInt())
        }
        listOf(R.string.mbc_band_low, R.string.mbc_band_mid, R.string.mbc_band_high).forEachIndexed { band, name ->
            val base = band * 3
            Text(
                text = stringResource(name),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(top = 12.dp),
            )
            LabeledSlider(stringResource(R.string.mbc_threshold, bands[base]), bands[base].toFloat(), -48f..0f, !bitPerfect) {
                AppSettings.setCompressorBandValue(base, it.roundToInt())
            }
            LabeledSlider(stringResource(R.string.mbc_ratio, bands[base + 1] / 10f), bands[base + 1].toFloat(), 10f..100f, !bitPerfect) {
                AppSettings.setCompressorBandValue(base + 1, it.roundToInt())
            }
            LabeledSlider(stringResource(R.string.mbc_makeup, bands[base + 2] / 10f), bands[base + 2].toFloat(), 0f..120f, !bitPerfect) {
                AppSettings.setCompressorBandValue(base + 2, it.roundToInt())
            }
        }
    }

    MasteringCard(
        title = stringResource(R.string.true_peak_limiter),
        subtitle = stringResource(R.string.true_peak_limiter_subtitle),
        checked = limiter,
        onCheckedChange = AppSettings::setTruePeakLimiterEnabled,
    ) {
        LabeledSlider(stringResource(R.string.limiter_ceiling, ceiling / 10f), ceiling.toFloat(), -60f..0f, !bitPerfect) {
            AppSettings.setTruePeakLimiterCeilingTenthsDb(it.roundToInt())
        }
    }
}

@Composable
private fun MasteringCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = checked, onCheckedChange = onCheckedChange)
            }
            if (checked) content()
        }
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    enabled: Boolean,
    onChange: (Float) -> Unit,
) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 8.dp),
    )
    Slider(value = value, onValueChange = onChange, valueRange = range, enabled = enabled)
}
