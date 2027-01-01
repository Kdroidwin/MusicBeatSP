package com.music.bitchord.playback.mastering

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/** Platform-free DSP shared by the mastering processor and the meters. */

internal fun dbToLinear(db: Double): Double = 10.0.pow(db / 20.0)

internal fun linearToDb(value: Double): Double = if (value > 1e-10) 20.0 * log10(value) else -200.0

internal class Biquad(
    private val b0: Double, private val b1: Double, private val b2: Double,
    private val a1: Double, private val a2: Double,
) {
    private var z1 = 0.0
    private var z2 = 0.0

    fun process(x: Double): Double {
        val y = b0 * x + z1
        z1 = b1 * x - a1 * y + z2
        z2 = b2 * x - a2 * y
        return y
    }

    fun reset() {
        z1 = 0.0
        z2 = 0.0
    }

    companion object {
        private val Q = 1.0 / sqrt(2.0)

        private fun butterworth(frequency: Double, sampleRate: Int, type: Int): Biquad {
            val w = 2.0 * PI * frequency.coerceAtMost(sampleRate * 0.45) / sampleRate
            val alpha = sin(w) / (2.0 * Q)
            val c = cos(w)
            val a0 = 1.0 + alpha
            val (b0, b1, b2) = when (type) {
                0 -> Triple((1 - c) / 2, 1 - c, (1 - c) / 2)
                1 -> Triple((1 + c) / 2, -(1 + c), (1 + c) / 2)
                else -> Triple(1 - alpha, -2 * c, 1 + alpha)
            }
            return Biquad(b0 / a0, b1 / a0, b2 / a0, -2 * c / a0, (1 - alpha) / a0)
        }

        fun lowPass(frequency: Double, sampleRate: Int) = butterworth(frequency, sampleRate, 0)
        fun highPass(frequency: Double, sampleRate: Int) = butterworth(frequency, sampleRate, 1)
        fun allPass(frequency: Double, sampleRate: Int) = butterworth(frequency, sampleRate, 2)
    }
}

internal data class BandSettings(val thresholdDb: Double, val ratio: Double, val makeupDb: Double)

/**
 * Three bands split by 4th-order Linkwitz-Riley crossovers. The low band is
 * all-pass compensated so the uncompressed sum keeps a flat magnitude.
 * Detection is linked across channels to keep the stereo image still.
 */
internal class MultibandCompressor(
    private val sampleRate: Int,
    private val channels: Int,
    lowCrossoverHz: Double,
    highCrossoverHz: Double,
) {
    private class Split(low: Double, high: Double, rate: Int) {
        val lowLp = Array(2) { Biquad.lowPass(low, rate) }
        val lowHp = Array(2) { Biquad.highPass(low, rate) }
        val highLp = Array(2) { Biquad.lowPass(high, rate) }
        val highHp = Array(2) { Biquad.highPass(high, rate) }
        val lowAllPass = Biquad.allPass(high, rate)
    }

    private val splits = Array(channels) { Split(lowCrossoverHz, highCrossoverHz, sampleRate) }
    private val bands = Array(channels) { DoubleArray(BANDS) }
    private val reductionDb = DoubleArray(BANDS)
    private val attack = doubleArrayOf(0.030, 0.015, 0.005).map { exp(-1.0 / (it * sampleRate)) }
    private val release = doubleArrayOf(0.250, 0.150, 0.100).map { exp(-1.0 / (it * sampleRate)) }

    fun process(frame: DoubleArray, settings: Array<BandSettings>) {
        for (ch in 0 until channels) {
            val s = splits[ch]
            var low = frame[ch]
            var rest = frame[ch]
            for (stage in s.lowLp) low = stage.process(low)
            for (stage in s.lowHp) rest = stage.process(rest)
            var mid = rest
            var high = rest
            for (stage in s.highLp) mid = stage.process(mid)
            for (stage in s.highHp) high = stage.process(high)
            bands[ch][0] = s.lowAllPass.process(low)
            bands[ch][1] = mid
            bands[ch][2] = high
            frame[ch] = 0.0
        }
        for (band in 0 until BANDS) {
            var level = 0.0
            for (ch in 0 until channels) level = max(level, abs(bands[ch][band]))
            val setting = settings[band]
            val over = linearToDb(level) - setting.thresholdDb
            val target = if (over > 0) over * (1.0 - 1.0 / setting.ratio) else 0.0
            val coefficient = if (target > reductionDb[band]) attack[band] else release[band]
            reductionDb[band] = target + (reductionDb[band] - target) * coefficient
            val gain = dbToLinear(setting.makeupDb - reductionDb[band])
            for (ch in 0 until channels) frame[ch] += bands[ch][band] * gain
        }
    }

    private companion object {
        const val BANDS = 3
    }
}

/**
 * 4x oversampled inter-sample peak estimate. [push] returns the largest
 * magnitude found from the sample [DELAY] frames ago up to the one after it.
 */
internal class TruePeakDetector {
    private val history = DoubleArray(TAPS)
    private var position = 0

    fun push(x: Double): Double {
        history[position] = x
        position = (position + 1) % TAPS
        // history[position] is now the oldest sample.
        var peak = abs(history[(position + DELAY_INDEX) % TAPS])
        for (phase in COEFFICIENTS) {
            var sum = 0.0
            for (i in 0 until TAPS) sum += phase[i] * history[(position + i) % TAPS]
            peak = max(peak, abs(sum))
        }
        return peak
    }

    fun reset() {
        history.fill(0.0)
        position = 0
    }

    companion object {
        private const val TAPS = 12
        private const val DELAY_INDEX = 5
        const val DELAY = TAPS - 1 - DELAY_INDEX

        /** Hann-windowed sinc at offsets 1/4, 1/2 and 3/4, unity DC gain. */
        private val COEFFICIENTS = Array(3) { index ->
            val offset = DELAY_INDEX + (index + 1) / 4.0
            val raw = DoubleArray(TAPS) { i ->
                val t = i - offset
                val window = 0.5 + 0.5 * cos(PI * t / (TAPS / 2.0 + 0.5))
                sin(PI * t) / (PI * t) * window
            }
            val sum = raw.sum()
            DoubleArray(TAPS) { raw[it] / sum }
        }
    }
}

/**
 * Look-ahead limiter on the estimated true peak. The gain is a moving average
 * of a window minimum, so it has fully come down when the peak leaves the
 * delay line.
 */
internal class TruePeakLimiter(sampleRate: Int, private val channels: Int) {
    private val window = max(2, (sampleRate * 0.0015).toInt())

    /** Output lags input by this many frames. */
    val latencyFrames = TruePeakDetector.DELAY + window - 1

    private val detectors = Array(channels) { TruePeakDetector() }
    private val delay = DoubleArray(latencyFrames * channels)
    private var delayPosition = 0
    private val queueValue = DoubleArray(window)
    private val queueIndex = LongArray(window)
    private var head = 0
    private var size = 0
    private var index = 0L
    private var released = 1.0
    private val smooth = DoubleArray(window) { 1.0 }
    private var smoothPosition = 0
    private var smoothSum = window.toDouble()
    private var previousPeak = 0.0
    private val releaseCoefficient = exp(-1.0 / (0.080 * sampleRate))

    /** Replaces [frame] with the delayed, limited frame. */
    fun process(frame: DoubleArray, ceiling: Double) {
        var segmentPeak = 0.0
        for (ch in 0 until channels) segmentPeak = max(segmentPeak, detectors[ch].push(frame[ch]))
        val peak = max(segmentPeak, previousPeak)
        previousPeak = segmentPeak
        val required = if (peak > ceiling) ceiling / peak else 1.0

        while (size > 0 && queueValue[(head + size - 1) % window] >= required) size--
        if (size > 0 && queueIndex[head] <= index - window) {
            head = (head + 1) % window
            size--
        }
        val tail = (head + size) % window
        queueValue[tail] = required
        queueIndex[tail] = index
        size++
        index++

        val held = queueValue[head]
        released = if (held < released) held else held + (released - held) * releaseCoefficient
        smoothSum += released - smooth[smoothPosition]
        smooth[smoothPosition] = released
        smoothPosition = (smoothPosition + 1) % window
        val gain = min(1.0, smoothSum / window)

        for (ch in 0 until channels) {
            val slot = delayPosition * channels + ch
            val delayed = delay[slot]
            delay[slot] = frame[ch]
            frame[ch] = (delayed * gain).coerceIn(-ceiling, ceiling)
        }
        delayPosition = (delayPosition + 1) % latencyFrames
    }
}

/** EBU R128 / ITU-R BS.1770 momentary, short-term and gated integrated loudness. */
internal class LoudnessAnalyzer(sampleRate: Int, private val channels: Int) {
    private val shelf = Array(channels) { shelfFilter(sampleRate) }
    private val highPass = Array(channels) { rlbFilter(sampleRate) }
    private val weights = DoubleArray(channels) { ch ->
        when {
            channels == 6 && ch == 3 -> 0.0
            channels == 6 && ch >= 4 -> 1.41
            else -> 1.0
        }
    }
    private val stepFrames = sampleRate / 10
    private var frames = 0
    private var energy = 0.0
    private val steps = DoubleArray(30)
    private var stepCount = 0
    private val histogramCount = LongArray(BINS)
    private val histogramEnergy = DoubleArray(BINS)

    var momentary = Double.NaN
        private set
    var shortTerm = Double.NaN
        private set
    var integrated = Double.NaN
        private set

    fun push(frame: DoubleArray) {
        for (ch in 0 until channels) {
            val y = highPass[ch].process(shelf[ch].process(frame[ch]))
            energy += weights[ch] * y * y
        }
        if (++frames < stepFrames) return
        steps[stepCount % steps.size] = energy / frames
        stepCount++
        frames = 0
        energy = 0.0
        if (stepCount >= 4) {
            val mean = mean(4)
            momentary = loudness(mean)
            if (momentary > -70.0) {
                val bin = ((momentary + 70.0) * 10).toInt().coerceIn(0, BINS - 1)
                histogramCount[bin]++
                histogramEnergy[bin] += mean
                updateIntegrated()
            }
        }
        if (stepCount >= 30) shortTerm = loudness(mean(30))
    }

    private fun mean(count: Int): Double {
        var sum = 0.0
        for (i in 1..count) sum += steps[(stepCount - i) % steps.size]
        return sum / count
    }

    private fun updateIntegrated() {
        var count = 0L
        var sum = 0.0
        for (i in 0 until BINS) {
            count += histogramCount[i]
            sum += histogramEnergy[i]
        }
        val gate = loudness(sum / count) - 10.0
        val first = (((gate + 70.0) * 10).toInt()).coerceIn(0, BINS - 1)
        count = 0L
        sum = 0.0
        for (i in first until BINS) {
            count += histogramCount[i]
            sum += histogramEnergy[i]
        }
        if (count > 0) integrated = loudness(sum / count)
    }

    private fun loudness(meanSquare: Double) =
        if (meanSquare > 1e-12) -0.691 + 10.0 * log10(meanSquare) else -120.0

    private companion object {
        const val BINS = 1000

        fun shelfFilter(rate: Int): Biquad {
            val k = tan(PI * 1681.974450955533 / rate)
            val q = 0.7071752369554196
            val vh = 10.0.pow(3.999843853973347 / 20.0)
            val vb = vh.pow(0.4996667741545416)
            val a0 = 1.0 + k / q + k * k
            return Biquad(
                (vh + vb * k / q + k * k) / a0, 2.0 * (k * k - vh) / a0,
                (vh - vb * k / q + k * k) / a0, 2.0 * (k * k - 1.0) / a0,
                (1.0 - k / q + k * k) / a0,
            )
        }

        fun rlbFilter(rate: Int): Biquad {
            val k = tan(PI * 38.13547087602444 / rate)
            val q = 0.5003270373238773
            val a0 = 1.0 + k / q + k * k
            return Biquad(1.0, -2.0, 1.0, 2.0 * (k * k - 1.0) / a0, (1.0 - k / q + k * k) / a0)
        }
    }
}

/**
 * Running estimate after the TT DR method: 3-second blocks, RMS of the loudest
 * 20 % against the second-highest block peak, averaged over channels.
 */
internal class DynamicRangeAnalyzer(sampleRate: Int, private val channels: Int) {
    private val blockFrames = sampleRate * 3
    private var frames = 0
    private val sum = DoubleArray(channels)
    private val peak = DoubleArray(channels)
    private val rms = Array(channels) { ArrayList<Double>() }
    private val peaks = Array(channels) { ArrayList<Double>() }

    var dynamicRange = Double.NaN
        private set

    fun push(frame: DoubleArray) {
        for (ch in 0 until channels) {
            sum[ch] += frame[ch] * frame[ch]
            peak[ch] = max(peak[ch], abs(frame[ch]))
        }
        if (++frames < blockFrames) return
        var total = 0.0
        var counted = 0
        for (ch in 0 until channels) {
            if (rms[ch].size < MAX_BLOCKS) {
                rms[ch].add(sqrt(2.0 * sum[ch] / frames))
                peaks[ch].add(peak[ch])
            }
            sum[ch] = 0.0
            peak[ch] = 0.0
            val loudest = rms[ch].sortedDescending()
            val top = loudest.take(max(1, loudest.size / 5))
            val level = sqrt(top.sumOf { it * it } / top.size)
            val sorted = peaks[ch].sortedDescending()
            val second = sorted.getOrElse(1) { sorted[0] }
            if (level > 1e-5) {
                total += linearToDb(second) - linearToDb(level)
                counted++
            }
        }
        frames = 0
        if (counted > 0) dynamicRange = total / counted
    }

    private companion object {
        const val MAX_BLOCKS = 2400
    }
}
