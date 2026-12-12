package com.music.bitchord.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.R
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.playback.DownmixChannel
import com.music.bitchord.playback.DownmixConfig
import com.music.bitchord.playback.MultichannelDownmixMonitor
import java.util.Locale
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.roundToInt

private const val METER_MIN_DB = -60f
private const val METER_MAX_DB = 6f
private const val METER_FLOOR_DB = -90f
private const val METER_RMS_IDLE_FLOOR_DELAY_MS = 220f
private const val METER_PEAK_FALL_DB_PER_SEC = 28f
private const val METER_HOLD_DURATION_MS = 1500f
private const val METER_HOLD_FALL_DB_PER_SEC = 18f
private const val TEXT_REFRESH_INTERVAL_NS = 66_000_000L

private class DownmixGroupScope {
    val rows = mutableListOf<@Composable () -> Unit>()
    fun row(content: @Composable () -> Unit) {
        rows += content
    }
}

@Composable
private fun EqGroup(
    title: String? = null,
    content: DownmixGroupScope.() -> Unit,
) {
    val rows = DownmixGroupScope().apply(content).rows
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (title != null) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }
        rows.forEach { row ->
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                row()
            }
        }
    }
}

@Composable
private fun EqRowContent(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

@Composable
private fun EqSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    enabled: Boolean,
) {
    EqRowContent {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = enabled) { onCheckedChange(!checked) },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                enabled = enabled,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                    checkedBorderColor = MaterialTheme.colorScheme.primary,
                ),
            )
        }
    }
}

@Composable
private fun eqSliderColors() = SliderDefaults.colors(
    thumbColor = MaterialTheme.colorScheme.primary,
    activeTrackColor = MaterialTheme.colorScheme.primary,
    inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
    activeTickColor = Color.Transparent,
    inactiveTickColor = Color.Transparent,
)

@Composable
fun DownmixSettingsSheet(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val visibleState = remember { MutableTransitionState(false).apply { targetState = true } }
    val close: () -> Unit = { visibleState.targetState = false }
    LaunchedEffect(visibleState.currentState, visibleState.isIdle) {
        if (visibleState.isIdle && !visibleState.currentState && !visibleState.targetState) onDismiss()
    }

    Dialog(
        onDismissRequest = close,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnClickOutside = false,
        ),
    ) {
        AnimatedVisibility(
            visibleState = visibleState,
            enter = slideInVertically(tween(320)) { it / 6 } + fadeIn(tween(220)),
            exit = slideOutVertically(tween(240)) { it / 6 } + fadeOut(tween(200)),
        ) {
            Surface(
                modifier = modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.surface,
            ) {
                BackHandler(onBack = close)
                DownmixSettingsPage(onClose = close)
            }
        }
    }
}

@Stable
private class SmoothedMeterLevel {
    var peakDb: Float = METER_FLOOR_DB
    var rmsDb: Float = METER_FLOOR_DB
    var holdDb: Float = METER_FLOOR_DB
    var holdAgeMs: Float = 0f
    var contribPeakDb: Float = METER_FLOOR_DB
    var lastTargetRmsDb: Float = METER_FLOOR_DB
    var freshMark: Long = 0L

    fun stepFresh(
        targetPeakRaw: Float,
        targetRmsRaw: Float,
        targetContribRaw: Float,
        dtSec: Float,
        dtMs: Float,
    ): Boolean {
        val targetPeak = normalizeDb(targetPeakRaw)
        val targetRms = normalizeDb(targetRmsRaw)
        val targetContrib = normalizeDb(targetContribRaw)
        lastTargetRmsDb = targetRms
        return applyTargets(targetPeak, targetRms, targetContrib, dtSec, dtMs)
    }

    fun stepDecay(dtSec: Float, dtMs: Float, decayRmsToFloor: Boolean): Boolean {
        val targetRms = if (decayRmsToFloor) METER_FLOOR_DB else lastTargetRmsDb
        if (decayRmsToFloor) lastTargetRmsDb = METER_FLOOR_DB
        return applyTargets(METER_FLOOR_DB, targetRms, METER_FLOOR_DB, dtSec, dtMs)
    }

    private fun applyTargets(
        targetPeak: Float,
        targetRms: Float,
        targetContrib: Float,
        dtSec: Float,
        dtMs: Float,
    ): Boolean {
        val nextPeak = max(targetPeak, peakDb - METER_PEAK_FALL_DB_PER_SEC * dtSec)
            .coerceAtLeast(METER_FLOOR_DB)
        val nextContrib = max(targetContrib, contribPeakDb - METER_PEAK_FALL_DB_PER_SEC * dtSec)
            .coerceAtLeast(METER_FLOOR_DB)

        val rmsTau = if (targetRms >= rmsDb) 0.035f else 0.140f
        val rmsAlpha = 1f - exp(-dtSec / rmsTau)
        val rawRms = rmsDb + (targetRms - rmsDb) * rmsAlpha
        val nextRms = if (rawRms < METER_FLOOR_DB + 0.05f && targetRms <= METER_FLOOR_DB) {
            METER_FLOOR_DB
        } else {
            rawRms.coerceAtLeast(METER_FLOOR_DB)
        }

        if (targetPeak >= holdDb || holdAgeMs >= METER_HOLD_DURATION_MS) {
            if (targetPeak >= holdDb) {
                holdDb = targetPeak
                holdAgeMs = 0f
            } else {
                holdDb = max(nextPeak, holdDb - METER_HOLD_FALL_DB_PER_SEC * dtSec)
                    .coerceAtLeast(METER_FLOOR_DB)
            }
        } else {
            holdAgeMs += dtMs
            holdDb = max(holdDb, nextPeak)
        }

        val moved = nextPeak != peakDb || nextRms != rmsDb || holdDb != nextPeak || nextContrib != contribPeakDb
        peakDb = nextPeak
        rmsDb = nextRms
        contribPeakDb = nextContrib
        return moved || nextPeak > METER_FLOOR_DB || nextRms > METER_FLOOR_DB || holdDb > METER_FLOOR_DB || nextContrib > METER_FLOOR_DB
    }

    private fun normalizeDb(db: Float): Float =
        if (!db.isFinite() || db <= METER_FLOOR_DB) METER_FLOOR_DB else db
}

@Stable
private class DownmixMeterEngine {
    var meterFrameTick by mutableLongStateOf(0L)
    var textTick by mutableLongStateOf(0L)

    var isActive by mutableStateOf(false)
    var isDownmixing by mutableStateOf(false)
    var sampleRateHz by mutableIntStateOf(0)
    var dryDelaySamples by mutableIntStateOf(172)
    var layoutName by mutableStateOf("—")
    var clippedSamples by mutableLongStateOf(0L)
    var channelSlots by mutableStateOf(
        MultichannelDownmixMonitor.defaultMeters().map { it.channel to it.activeInStream },
    )

    val preSumL = SmoothedMeterLevel()
    val preSumR = SmoothedMeterLevel()
    val outL = SmoothedMeterLevel()
    val outR = SmoothedMeterLevel()
    private val channels = HashMap<String, SmoothedMeterLevel>(16)

    fun levelFor(channelId: String): SmoothedMeterLevel =
        channels.getOrPut(channelId) { SmoothedMeterLevel() }

    suspend fun runLoop() {
        var prevNanos = 0L
        var readSeq = MultichannelDownmixMonitor.latestWriteSeq()
        var lastResetGen = MultichannelDownmixMonitor.sliceResetGeneration()
        var accumMs = 0f
        var idleMs = METER_RMS_IDLE_FLOOR_DELAY_MS
        var lastTextUpdateNs = 0L
        var frameMark = 0L

        while (true) {
            withFrameNanos { nowNanos ->
                val dtSec = if (prevNanos == 0L) {
                    1f / 60f
                } else {
                    ((nowNanos - prevNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                }
                val dtMs = dtSec * 1000f
                prevNanos = nowNanos

                val snap = MultichannelDownmixMonitor.snapshot.value
                if (isActive != snap.isActive) isActive = snap.isActive
                if (isDownmixing != snap.isDownmixing) isDownmixing = snap.isDownmixing
                if (sampleRateHz != snap.sampleRateHz) sampleRateHz = snap.sampleRateHz
                if (dryDelaySamples != snap.dryDelaySamples) dryDelaySamples = snap.dryDelaySamples
                if (layoutName != snap.layoutName) layoutName = snap.layoutName
                if (snap.channels.isNotEmpty() && slotsDiffer(snap.channels)) {
                    channelSlots = snap.channels.map { it.channel to it.activeInStream }
                }

                val curResetGen = MultichannelDownmixMonitor.sliceResetGeneration()
                val latest = MultichannelDownmixMonitor.latestWriteSeq()
                if (curResetGen != lastResetGen) {
                    lastResetGen = curResetGen
                    readSeq = latest
                    accumMs = 0f
                }

                val backlog = (latest - readSeq).coerceAtLeast(0L)
                if (backlog > 28L) {
                    readSeq = latest - 6L
                    accumMs = 0f
                }

                var consumedAny = false
                var mergedPreL = METER_FLOOR_DB
                var mergedPreR = METER_FLOOR_DB
                var mergedPreRmsL = METER_FLOOR_DB
                var mergedPreRmsR = METER_FLOOR_DB
                var mergedOutL = METER_FLOOR_DB
                var mergedOutR = METER_FLOOR_DB
                var mergedOutRmsL = METER_FLOOR_DB
                var mergedOutRmsR = METER_FLOOR_DB
                var latestClip = snap.clippedSamples

                val currentBacklog = (latest - readSeq).coerceAtLeast(0L)
                if (currentBacklog > 0L) {
                    val firstSlice = MultichannelDownmixMonitor.readSlice(readSeq + 1L)
                    if (firstSlice == null) {
                        readSeq = latest
                        accumMs = 0f
                    } else {
                        if (idleMs > 30f && accumMs < firstSlice.sliceDurationMs) {
                            accumMs = firstSlice.sliceDurationMs
                        } else {
                            val speed = if (currentBacklog > 14L) 1.15f else 1.0f
                            accumMs += dtMs * speed
                        }

                        frameMark++
                        while (readSeq < latest) {
                            val nextSlice = MultichannelDownmixMonitor.readSlice(readSeq + 1L)
                            if (nextSlice == null) {
                                readSeq = latest
                                accumMs = 0f
                                break
                            }
                            if (accumMs < nextSlice.sliceDurationMs) break

                            readSeq++
                            accumMs -= nextSlice.sliceDurationMs
                            consumedAny = true
                            idleMs = 0f

                            mergedPreL = max(mergedPreL, nextSlice.preSumLeftPeakDb)
                            mergedPreR = max(mergedPreR, nextSlice.preSumRightPeakDb)
                            mergedPreRmsL = nextSlice.preSumLeftRmsDb
                            mergedPreRmsR = nextSlice.preSumRightRmsDb
                            mergedOutL = max(mergedOutL, nextSlice.outLeftPeakDb)
                            mergedOutR = max(mergedOutR, nextSlice.outRightPeakDb)
                            mergedOutRmsL = nextSlice.outLeftRmsDb
                            mergedOutRmsR = nextSlice.outRightRmsDb
                            latestClip = nextSlice.clippedSamples

                            val ids = nextSlice.channelIds
                            for (i in ids.indices) {
                                val slot = levelFor(ids[i])
                                val inPeak = nextSlice.channelInPeakDb.getOrElse(i) { METER_FLOOR_DB }
                                val inRms = nextSlice.channelInRmsDb.getOrElse(i) { METER_FLOOR_DB }
                                val contrib = nextSlice.channelContribPeakDb.getOrElse(i) { METER_FLOOR_DB }
                                if (slot.freshMark != frameMark) {
                                    slot.freshMark = frameMark
                                    slot.stepFresh(inPeak, inRms, contrib, dtSec, dtMs)
                                } else {
                                    slot.stepFresh(
                                        max(slot.peakDb, inPeak),
                                        inRms,
                                        max(slot.contribPeakDb, contrib),
                                        0f,
                                        0f,
                                    )
                                }
                            }
                        }
                    }
                }

                if (!consumedAny) {
                    if (currentBacklog == 0L) {
                        accumMs = 0f
                        idleMs = (idleMs + dtMs).coerceAtMost(10_000f)
                    }
                }

                val targetClip = if (consumedAny) latestClip else snap.clippedSamples
                if (clippedSamples != targetClip) clippedSamples = targetClip

                var anyAnimating = consumedAny
                if (consumedAny) {
                    if (preSumL.stepFresh(mergedPreL, mergedPreRmsL, METER_FLOOR_DB, dtSec, dtMs)) anyAnimating = true
                    if (preSumR.stepFresh(mergedPreR, mergedPreRmsR, METER_FLOOR_DB, dtSec, dtMs)) anyAnimating = true
                    if (outL.stepFresh(mergedOutL, mergedOutRmsL, METER_FLOOR_DB, dtSec, dtMs)) anyAnimating = true
                    if (outR.stepFresh(mergedOutR, mergedOutRmsR, METER_FLOOR_DB, dtSec, dtMs)) anyAnimating = true
                    for (slot in channels.values) {
                        if (slot.freshMark != frameMark) {
                            if (slot.stepDecay(dtSec, dtMs, decayRmsToFloor = idleMs > METER_RMS_IDLE_FLOOR_DELAY_MS)) {
                                anyAnimating = true
                            }
                        } else if (
                            slot.peakDb > METER_FLOOR_DB ||
                            slot.rmsDb > METER_FLOOR_DB ||
                            slot.holdDb > METER_FLOOR_DB ||
                            slot.contribPeakDb > METER_FLOOR_DB
                        ) {
                            anyAnimating = true
                        }
                    }
                } else {
                    val decayRms = !snap.isDownmixing || idleMs > METER_RMS_IDLE_FLOOR_DELAY_MS
                    if (preSumL.stepDecay(dtSec, dtMs, decayRmsToFloor = decayRms)) anyAnimating = true
                    if (preSumR.stepDecay(dtSec, dtMs, decayRmsToFloor = decayRms)) anyAnimating = true
                    if (outL.stepDecay(dtSec, dtMs, decayRmsToFloor = decayRms)) anyAnimating = true
                    if (outR.stepDecay(dtSec, dtMs, decayRmsToFloor = decayRms)) anyAnimating = true
                    for (slot in channels.values) {
                        if (slot.stepDecay(dtSec, dtMs, decayRmsToFloor = decayRms)) anyAnimating = true
                    }
                }

                if (anyAnimating) {
                    meterFrameTick++
                    if (nowNanos - lastTextUpdateNs >= TEXT_REFRESH_INTERVAL_NS) {
                        lastTextUpdateNs = nowNanos
                        textTick++
                    }
                }
            }
        }
    }

    private fun slotsDiffer(incoming: List<MultichannelDownmixMonitor.ChannelMeter>): Boolean {
        val current = channelSlots
        if (current.size != incoming.size) return true
        for (i in incoming.indices) {
            if (current[i].first != incoming[i].channel || current[i].second != incoming[i].activeInStream) {
                return true
            }
        }
        return false
    }
}

@Composable
private fun DownmixSettingsPage(
    onClose: () -> Unit,
) {
    val engine = remember { DownmixMeterEngine() }
    DisposableEffect(Unit) {
        MultichannelDownmixMonitor.onUiAttached()
        onDispose { MultichannelDownmixMonitor.onUiDetached() }
    }
    LaunchedEffect(engine) {
        engine.runLoop()
    }

    val enabled by AppSettings.multichannelDownmixEnabled.collectAsStateWithLifecycle()
    val preampDb by AppSettings.multichannelDownmixPreampDb.collectAsStateWithLifecycle()
    val mutedChannels by AppSettings.multichannelDownmixMutedChannels.collectAsStateWithLifecycle()
    val soloChannels by AppSettings.multichannelDownmixSoloChannels.collectAsStateWithLifecycle()
    val autoHeadroom by AppSettings.multichannelDownmixAutoHeadroom.collectAsStateWithLifecycle()
    val bitPerfect by AppSettings.bitPerfectPlayback.collectAsStateWithLifecycle()

    val pageColor = MaterialTheme.colorScheme.surface
    val scrollState = rememberScrollState()
    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val pageTitle = stringResource(R.string.downmix_settings_title)

    val statusText = when {
        bitPerfect -> stringResource(R.string.downmix_bit_perfect_bypass)
        engine.isDownmixing -> stringResource(
            R.string.downmix_status_active,
            engine.layoutName,
            engine.sampleRateHz / 1000.0,
        )
        engine.isActive && !engine.isDownmixing && engine.sampleRateHz > 0 -> stringResource(
            R.string.downmix_status_stereo,
            engine.layoutName,
        )
        else -> stringResource(R.string.downmix_status_inactive)
    }

    Box(modifier = Modifier.fillMaxSize().background(pageColor)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(top = topInset + 56.dp),
        ) {
                Column(
                    modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = pageTitle,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (engine.isDownmixing && !bitPerfect) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }

                // 1. Master switch & DSP summary
                EqGroup {
                    row {
                        EqSwitchRow(
                            title = stringResource(R.string.downmix_enable_title),
                            subtitle = stringResource(R.string.downmix_enable_subtitle),
                            checked = enabled,
                            onCheckedChange = AppSettings::setMultichannelDownmixEnabled,
                            icon = Icons.Rounded.SurroundSound,
                            enabled = !bitPerfect,
                        )
                    }
                    row {
                        EqRowContent {
                            Text(
                                text = stringResource(
                                    R.string.downmix_dsp_spec,
                                    engine.dryDelaySamples,
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                // 2. Final summed gain, clip counter, preamp & auto-headroom
                EqGroup(title = stringResource(R.string.downmix_output_section)) {
                    row {
                        FinalOutputMeterBlock(
                            engine = engine,
                            onResetClips = MultichannelDownmixMonitor::requestClipReset,
                        )
                    }
                    row {
                        PreampSliderRow(
                            preampDb = preampDb,
                            onPreampChange = AppSettings::setMultichannelDownmixPreampDb,
                        )
                    }
                    row {
                        EqSwitchRow(
                            title = stringResource(R.string.downmix_auto_headroom_title),
                            subtitle = stringResource(R.string.downmix_auto_headroom_subtitle),
                            checked = autoHeadroom,
                            onCheckedChange = AppSettings::setMultichannelDownmixAutoHeadroom,
                            icon = Icons.Rounded.AutoFixHigh,
                            enabled = !bitPerfect && enabled,
                        )
                    }
                }

                // 4. Per-channel real-time input/contributed gain + Mute / Solo controls
                EqGroup(title = stringResource(R.string.downmix_channels_section)) {
                    if (mutedChannels.isNotEmpty() || soloChannels.isNotEmpty()) {
                        row {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = buildString {
                                        if (soloChannels.isNotEmpty()) {
                                            append("SOLO: ${soloChannels.joinToString(", ")}")
                                        }
                                        if (mutedChannels.isNotEmpty()) {
                                            if (isNotEmpty()) append("  ·  ")
                                            append("MUTE: ${mutedChannels.joinToString(", ")}")
                                        }
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = AppSettings::clearMultichannelDownmixMuteSolo) {
                                    Text(stringResource(R.string.downmix_reset_ms))
                                }
                            }
                        }
                    }
                    val activeConfig = DownmixConfig(
                        enabled = enabled,
                        preampDb = preampDb,
                        mutedChannels = mutedChannels,
                        soloChannels = soloChannels,
                        autoHeadroom = autoHeadroom,
                    )
                    engine.channelSlots.forEach { (ch, activeInStream) ->
                        val isMuted = ch.id in mutedChannels
                        val isSolo = ch.id in soloChannels
                        val audible = activeConfig.isChannelAudible(ch.id)
                        row {
                            ChannelMeterRow(
                                channel = ch,
                                activeInStream = activeInStream,
                                level = engine.levelFor(ch.id),
                                frameTick = { engine.meterFrameTick },
                                textTick = { engine.textTick },
                                isMuted = isMuted,
                                isSolo = isSolo,
                                effectiveAudible = audible,
                                onToggleMute = { AppSettings.toggleMultichannelDownmixMute(ch.id) },
                                onToggleSolo = { AppSettings.toggleMultichannelDownmixSolo(ch.id) },
                            )
                        }
                    }
                }

                Spacer(Modifier.height(24.dp))
                Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
            }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = topInset)
                .height(56.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.back))
            }
            Text(
                text = pageTitle,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            IconButton(
                onClick = {
                    AppSettings.setMultichannelDownmixPreampDb(DownmixConfig.DEFAULT_PREAMP_DB)
                    AppSettings.clearMultichannelDownmixMuteSolo()
                    MultichannelDownmixMonitor.requestClipReset()
                },
            ) {
                Icon(Icons.Rounded.RestartAlt, contentDescription = stringResource(R.string.downmix_reset_ms))
            }
        }
    }
}

@Composable
private fun FinalOutputMeterBlock(
    engine: DownmixMeterEngine,
    onResetClips: () -> Unit,
) {
    val clipped = engine.clippedSamples > 0L
    EqRowContent {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.downmix_pre_sum_label),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(
                        if (clipped) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHighest
                        },
                    )
                    .clickable(onClick = onResetClips)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (clipped) {
                        Icon(
                            imageVector = Icons.Rounded.Warning,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                    Text(
                        text = if (clipped) {
                            stringResource(R.string.downmix_clips_count, engine.clippedSamples)
                        } else {
                            stringResource(R.string.downmix_no_clips)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (clipped) FontWeight.Bold else FontWeight.Medium,
                        color = if (clipped) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }

        StereoLevelRow(
            label = "L",
            level = engine.preSumL,
            frameTick = { engine.meterFrameTick },
            textTick = { engine.textTick },
            warnOnOverZero = false,
            accentColor = MaterialTheme.colorScheme.primary,
        )
        StereoLevelRow(
            label = "R",
            level = engine.preSumR,
            frameTick = { engine.meterFrameTick },
            textTick = { engine.textTick },
            warnOnOverZero = false,
            accentColor = MaterialTheme.colorScheme.primary,
        )

        HorizontalDivider(
            modifier = Modifier.padding(vertical = 4.dp),
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
        )

        Text(
            text = stringResource(R.string.downmix_post_out_label),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        StereoLevelRow(
            label = "L",
            level = engine.outL,
            frameTick = { engine.meterFrameTick },
            textTick = { engine.textTick },
            warnOnOverZero = true,
            accentColor = MaterialTheme.colorScheme.primary,
        )
        StereoLevelRow(
            label = "R",
            level = engine.outR,
            frameTick = { engine.meterFrameTick },
            textTick = { engine.textTick },
            warnOnOverZero = true,
            accentColor = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun StereoLevelRow(
    label: String,
    level: SmoothedMeterLevel,
    frameTick: () -> Long,
    textTick: () -> Long,
    warnOnOverZero: Boolean,
    accentColor: Color,
) {
    // Subscribe to ~15 Hz textTick for readable numeric readout without 60 Hz text flicker.
    val tick = textTick()
    val shownPeakDb = remember(tick, level) { level.peakDb }
    val isOverZero = warnOnOverZero && shownPeakDb > 0f

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(16.dp),
        )
        DownmixLevelMeter(
            level = level,
            frameTick = frameTick,
            modifier = Modifier.weight(1f),
            height = 12.dp,
            warnOnOverZero = warnOnOverZero,
            accentColor = accentColor,
        )
        Text(
            text = formatDbValue(shownPeakDb),
            style = MaterialTheme.typography.labelSmall,
            fontFamily = FontFamily.Monospace,
            textAlign = TextAlign.End,
            color = if (isOverZero) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            modifier = Modifier.width(62.dp),
            maxLines = 1,
            softWrap = false,
        )
    }
}

/**
 * High-precision 60/120fps Canvas level meter inspired by Galaxy Downmixer:
 * translucent bar = smoothed peak, solid bar = RMS, tick = peak hold, thin line = 0 dBFS.
 */
@Composable
private fun DownmixLevelMeter(
    level: SmoothedMeterLevel,
    frameTick: () -> Long,
    modifier: Modifier = Modifier,
    height: Dp = 12.dp,
    dimmed: Boolean = false,
    warnOnOverZero: Boolean = true,
    accentColor: Color = MaterialTheme.colorScheme.primary,
) {
    val scheme = MaterialTheme.colorScheme
    val trackColor = scheme.surfaceContainerHighest
    val zeroMarkerColor = scheme.onSurfaceVariant.copy(alpha = 0.55f)
    val warnColor = Color(0xFFF59E0B)
    val errorColor = scheme.error
    val outlineColor = scheme.outline

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height),
    ) {
        // Read VSync frameTick inside draw scope so only Canvas redraws at display refresh rate.
        frameTick()

        val radius = CornerRadius(size.height / 2f, size.height / 2f)
        fun dbToX(db: Float): Float =
            ((db - METER_MIN_DB) / (METER_MAX_DB - METER_MIN_DB)).coerceIn(0f, 1f) * size.width

        val barColor = when {
            dimmed -> outlineColor
            warnOnOverZero && level.holdDb > 0f -> errorColor
            level.peakDb > -6f -> warnColor
            else -> accentColor
        }

        drawRoundRect(color = trackColor, cornerRadius = radius)

        val peakX = dbToX(level.peakDb)
        if (peakX > 0f) {
            drawRoundRect(
                color = barColor.copy(alpha = 0.36f),
                size = Size(peakX, size.height),
                cornerRadius = radius,
            )
        }

        val rmsX = dbToX(level.rmsDb)
        if (rmsX > 0f) {
            drawRoundRect(
                color = barColor,
                size = Size(rmsX, size.height),
                cornerRadius = radius,
            )
        }

        if (level.holdDb > METER_MIN_DB) {
            val tickWidth = 2.5.dp.toPx()
            val holdX = dbToX(level.holdDb).coerceIn(0f, size.width - tickWidth)
            drawRect(
                color = barColor,
                topLeft = Offset(holdX, 0f),
                size = Size(tickWidth, size.height),
            )
        }

        val zeroX = dbToX(0f)
        drawLine(
            color = zeroMarkerColor,
            start = Offset(zeroX, 0f),
            end = Offset(zeroX, size.height),
            strokeWidth = 1.dp.toPx(),
        )
    }
}

@Composable
private fun PreampSliderRow(
    preampDb: Float,
    onPreampChange: (Float) -> Unit,
) {
    EqRowContent {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Tune,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.downmix_preamp_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = stringResource(R.string.downmix_preamp_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = formatSignedDb(preampDb),
                style = MaterialTheme.typography.labelLarge,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                softWrap = false,
            )
        }
        Slider(
            value = preampDb,
            onValueChange = { raw ->
                val snapped = (raw * 2f).roundToInt() / 2f
                onPreampChange(snapped)
            },
            valueRange = DownmixConfig.MIN_PREAMP_DB..DownmixConfig.MAX_PREAMP_DB,
            steps = ((DownmixConfig.MAX_PREAMP_DB - DownmixConfig.MIN_PREAMP_DB) * 2f).roundToInt() - 1,
            colors = eqSliderColors(),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(-12f, -6f, -3f, 0f).forEach { preset ->
                val selected = kotlin.math.abs(preampDb - preset) < 0.1f
                val label = if (preset == 0f) "0 dB" else String.format(Locale.US, "%+.0f dB", preset)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (selected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            },
                        )
                        .border(
                            width = 1.dp,
                            color = if (selected) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                            } else {
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                            },
                            shape = RoundedCornerShape(10.dp),
                        )
                        .clickable { onPreampChange(preset) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

@Composable
private fun ChannelMeterRow(
    channel: DownmixChannel,
    activeInStream: Boolean,
    level: SmoothedMeterLevel,
    frameTick: () -> Long,
    textTick: () -> Long,
    isMuted: Boolean,
    isSolo: Boolean,
    effectiveAudible: Boolean,
    onToggleMute: () -> Unit,
    onToggleSolo: () -> Unit,
) {
    val matrixDesc = remember(channel) {
        when {
            channel.isLfe -> String.format(Locale.US, "L/R ×%.2f · 125 Hz LPF", channel.leftGain)
            channel.leftGain > 0.0 && channel.rightGain > 0.0 ->
                String.format(Locale.US, "L/R ×%.3f", channel.leftGain)
            channel.leftGain > 0.0 -> String.format(Locale.US, "L ×%.2f", channel.leftGain)
            else -> String.format(Locale.US, "R ×%.2f", channel.rightGain)
        }
    }
    val tick = textTick()
    val shownInputPeakDb = remember(tick, level) { level.peakDb }
    val shownContribPeakDb = remember(tick, level) { level.contribPeakDb }
    val rowAlpha = if (!activeInStream) 0.45f else if (!effectiveAudible) 0.55f else 1f
    val accent = if (channel.isLfe) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .alpha(rowAlpha),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = channel.label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                color = if (channel.isLfe) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.width(38.dp),
                maxLines = 1,
                softWrap = false,
            )
            Text(
                text = if (activeInStream) matrixDesc else stringResource(R.string.downmix_inactive_channel),
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ChannelToggleChip(
                    text = "M",
                    active = isMuted,
                    activeContainer = MaterialTheme.colorScheme.errorContainer,
                    activeContent = MaterialTheme.colorScheme.onErrorContainer,
                    onClick = onToggleMute,
                )
                ChannelToggleChip(
                    text = "S",
                    active = isSolo,
                    activeContainer = MaterialTheme.colorScheme.primary,
                    activeContent = MaterialTheme.colorScheme.onPrimary,
                    onClick = onToggleSolo,
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            DownmixLevelMeter(
                level = level,
                frameTick = frameTick,
                modifier = Modifier.weight(1f),
                height = 10.dp,
                dimmed = !effectiveAudible || !activeInStream,
                warnOnOverZero = false,
                accentColor = accent,
            )
            Text(
                text = formatDbValue(shownInputPeakDb),
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
                textAlign = TextAlign.End,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(62.dp),
                maxLines = 1,
                softWrap = false,
            )
        }

        if (activeInStream) {
            Text(
                text = stringResource(
                    R.string.downmix_channel_in_contrib,
                    formatDbValue(shownInputPeakDb),
                    formatDbValue(shownContribPeakDb),
                ),
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ChannelToggleChip(
    text: String,
    active: Boolean,
    activeContainer: Color,
    activeContent: Color,
    onClick: () -> Unit,
) {
    val bg = if (active) activeContainer else MaterialTheme.colorScheme.surfaceContainerHighest
    val fg = if (active) activeContent else MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .border(
                width = 1.dp,
                color = if (active) Color.Transparent else MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(8.dp),
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = fg,
        )
    }
}

private fun formatDbValue(db: Float): String {
    if (!db.isFinite() || db <= METER_FLOOR_DB) return "-∞ dB"
    return String.format(Locale.US, "%+.1f dB", db)
}

private fun formatSignedDb(db: Float): String =
    String.format(Locale.US, "%+.1f dB", db)
