package com.music.bitchord.playback.mastering

import kotlin.math.abs
import kotlin.math.max

internal data class MasteringReadings(
    val momentaryLufs: Double = Double.NaN,
    val shortTermLufs: Double = Double.NaN,
    val integratedLufs: Double = Double.NaN,
    val dynamicRangeDb: Double = Double.NaN,
    val peakDbfs: Double = Double.NaN,
    val truePeakDbtp: Double = Double.NaN,
    val maxPeakDbfs: Double = Double.NaN,
    val maxTruePeakDbtp: Double = Double.NaN,
)

/**
 * Process-wide meter state. Only the audible player feeds it. The output meters
 * see the signal after mastering; dynamic range sees the decoded source.
 */
internal object MasteringMeters {
    private var format = 0 to 0
    private var sourceFormat = 0 to 0
    private var loudness: LoudnessAnalyzer? = null
    private var range: DynamicRangeAnalyzer? = null
    private var detectors = emptyArray<TruePeakDetector>()
    private var windowFrames = 0
    private var windowPeak = 0.0
    private var windowTruePeak = 0.0
    private var peak = Double.NaN
    private var truePeak = Double.NaN
    private var maxPeak = 0.0
    private var maxTruePeak = 0.0

    @Volatile var readings = MasteringReadings()
        private set

    @Synchronized
    fun reset() {
        format = 0 to 0
        sourceFormat = 0 to 0
        loudness = null
        range = null
        peak = Double.NaN
        truePeak = Double.NaN
        maxPeak = 0.0
        maxTruePeak = 0.0
        windowFrames = 0
        windowPeak = 0.0
        windowTruePeak = 0.0
        readings = MasteringReadings()
    }

    /** [samples] holds [frames] interleaved frames of the post-mastering signal. */
    @Synchronized
    fun pushOutput(
        samples: DoubleArray,
        frames: Int,
        channels: Int,
        sampleRate: Int,
        measureLoudness: Boolean,
        measurePeak: Boolean,
    ) {
        if (format != sampleRate to channels) {
            format = sampleRate to channels
            loudness = LoudnessAnalyzer(sampleRate, channels)
            detectors = Array(channels) { TruePeakDetector() }
        }
        val frame = DoubleArray(channels)
        for (f in 0 until frames) {
            for (ch in 0 until channels) frame[ch] = samples[f * channels + ch]
            if (measureLoudness) loudness?.push(frame)
            if (measurePeak) {
                for (ch in 0 until channels) {
                    windowPeak = max(windowPeak, abs(frame[ch]))
                    windowTruePeak = max(windowTruePeak, detectors[ch].push(frame[ch]))
                }
                if (++windowFrames >= sampleRate / 10) {
                    peak = linearToDb(windowPeak)
                    truePeak = linearToDb(windowTruePeak)
                    maxPeak = max(maxPeak, windowPeak)
                    maxTruePeak = max(maxTruePeak, windowTruePeak)
                    windowFrames = 0
                    windowPeak = 0.0
                    windowTruePeak = 0.0
                }
            }
        }
        publish()
    }

    @Synchronized
    fun pushSource(samples: DoubleArray, frames: Int, channels: Int, sampleRate: Int) {
        if (sourceFormat != sampleRate to channels) {
            sourceFormat = sampleRate to channels
            range = DynamicRangeAnalyzer(sampleRate, channels)
        }
        val frame = DoubleArray(channels)
        for (f in 0 until frames) {
            for (ch in 0 until channels) frame[ch] = samples[f * channels + ch]
            range?.push(frame)
        }
        publish()
    }

    private fun publish() {
        readings = MasteringReadings(
            momentaryLufs = loudness?.momentary ?: Double.NaN,
            shortTermLufs = loudness?.shortTerm ?: Double.NaN,
            integratedLufs = loudness?.integrated ?: Double.NaN,
            dynamicRangeDb = range?.dynamicRange ?: Double.NaN,
            peakDbfs = peak,
            truePeakDbtp = truePeak,
            maxPeakDbfs = if (maxPeak > 0) linearToDb(maxPeak) else Double.NaN,
            maxTruePeakDbtp = if (maxTruePeak > 0) linearToDb(maxTruePeak) else Double.NaN,
        )
    }
}
