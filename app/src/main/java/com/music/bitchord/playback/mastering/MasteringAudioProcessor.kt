package com.music.bitchord.playback.mastering

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import com.music.bitchord.data.settings.AppSettings
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Multiband compressor, true-peak limiter and the output meter tap. Last in the
 * chain. With the compressor and limiter off, PCM is copied byte for byte.
 */
@UnstableApi
internal class MasteringAudioProcessor : BaseAudioProcessor() {
    /** Only the audible player's chain feeds the meters. */
    @Volatile var isPrimaryChain = false
    @Volatile var bypassAll = false

    private var compressor: MultibandCompressor? = null
    private var crossovers = 0 to 0
    private var limiter: TruePeakLimiter? = null
    /** Real frames still inside the limiter's delay line. */
    private var pendingFrames = 0
    /** Leading delay-line silence that has not been discarded yet. */
    private var primingFrames = 0
    private var meterSamples = DoubleArray(0)

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat =
        if (PcmCodec.bytesPerSample(inputAudioFormat.encoding) > 0 &&
            inputAudioFormat.channelCount > 0 && inputAudioFormat.sampleRate > 0
        ) inputAudioFormat else AudioProcessor.AudioFormat.NOT_SET

    override fun queueInput(inputBuffer: ByteBuffer) {
        val byteCount = inputBuffer.remaining()
        if (byteCount == 0) return
        val compress = !bypassAll && AppSettings.multibandCompressorEnabled.value
        val limit = !bypassAll && AppSettings.truePeakLimiterEnabled.value
        val meterLoudness = isPrimaryChain && AppSettings.isLoudnessMeterActive()
        val meterPeak = isPrimaryChain && AppSettings.truePeakMeterEnabled.value

        if (!compress) compressor = null
        // Turning the limiter off releases what it was still holding.
        val tail = if (!limit && limiter != null) drainLimiter() else DoubleArray(0)

        if (!compress && !limit && !meterLoudness && !meterPeak && tail.isEmpty()) {
            replaceOutputBuffer(byteCount).put(inputBuffer).flip()
            return
        }

        val encoding = inputAudioFormat.encoding
        val channels = inputAudioFormat.channelCount
        val rate = inputAudioFormat.sampleRate
        val frameBytes = PcmCodec.bytesPerSample(encoding) * channels
        val frames = byteCount / frameBytes

        if (compress) {
            val wanted = AppSettings.compressorLowCrossoverHz.value to AppSettings.compressorHighCrossoverHz.value
            if (compressor == null || crossovers != wanted) {
                crossovers = wanted
                compressor = MultibandCompressor(rate, channels, wanted.first.toDouble(), wanted.second.toDouble())
            }
        }
        if (limit && limiter == null) {
            limiter = TruePeakLimiter(rate, channels).also { primingFrames = it.latencyFrames }
            pendingFrames = 0
        }
        val bandSettings = if (compress) AppSettings.currentCompressorBands() else null
        val ceiling = dbToLinear(AppSettings.truePeakLimiterCeilingTenthsDb.value / 10.0)

        val output = replaceOutputBuffer(byteCount + tail.size / channels * frameBytes)
        output.order(ByteOrder.nativeOrder())
        inputBuffer.order(ByteOrder.nativeOrder())
        for (value in tail) PcmCodec.write(output, encoding, value)

        val metering = meterLoudness || meterPeak
        if (metering && meterSamples.size < frames * channels) meterSamples = DoubleArray(frames * channels)
        var metered = 0
        val frame = DoubleArray(channels)
        val untouched = !compress && !limit
        val start = inputBuffer.position()
        repeat(frames) {
            for (ch in 0 until channels) frame[ch] = PcmCodec.read(inputBuffer, encoding)
            bandSettings?.let { compressor?.process(frame, it) }
            var emit = true
            if (limit) {
                limiter?.process(frame, ceiling)
                if (primingFrames > 0) {
                    primingFrames--
                    emit = false
                }
                pendingFrames = minOf(pendingFrames + 1, limiter?.latencyFrames ?: 0)
            }
            if (emit) {
                if (metering) {
                    for (ch in 0 until channels) meterSamples[metered * channels + ch] = frame[ch]
                    metered++
                }
                if (!untouched) for (ch in 0 until channels) PcmCodec.write(output, encoding, frame[ch])
            }
        }
        if (untouched) {
            inputBuffer.position(start)
            output.put(inputBuffer)
        }
        inputBuffer.position(inputBuffer.limit())
        output.flip()
        if (metering) {
            MasteringMeters.pushOutput(meterSamples, metered, channels, rate, meterLoudness, meterPeak)
        }
    }

    /** Pushes silence through the limiter and returns the frames it was holding. */
    private fun drainLimiter(): DoubleArray {
        val active = limiter ?: return DoubleArray(0)
        val channels = inputAudioFormat.channelCount
        val ceiling = dbToLinear(AppSettings.truePeakLimiterCeilingTenthsDb.value / 10.0)
        val frame = DoubleArray(channels)
        val result = DoubleArray(pendingFrames * channels)
        // Skip any priming silence still ahead of the held frames.
        var skip = active.latencyFrames - pendingFrames
        var written = 0
        while (written < pendingFrames) {
            frame.fill(0.0)
            active.process(frame, ceiling)
            if (skip > 0) {
                skip--
                continue
            }
            frame.copyInto(result, written * channels)
            written++
        }
        limiter = null
        pendingFrames = 0
        primingFrames = 0
        return result
    }

    override fun onQueueEndOfStream() {
        val tail = drainLimiter()
        if (tail.isEmpty()) return
        val encoding = inputAudioFormat.encoding
        val output = replaceOutputBuffer(tail.size * PcmCodec.bytesPerSample(encoding))
        output.order(ByteOrder.nativeOrder())
        for (value in tail) PcmCodec.write(output, encoding, value)
        output.flip()
    }

    override fun onFlush() = clearState()

    override fun onReset() = clearState()

    private fun clearState() {
        compressor = null
        limiter = null
        pendingFrames = 0
        primingFrames = 0
    }
}

@UnstableApi
internal object PcmCodec {
    fun bytesPerSample(encoding: Int): Int = when (encoding) {
        C.ENCODING_PCM_16BIT -> 2
        C.ENCODING_PCM_24BIT -> 3
        C.ENCODING_PCM_32BIT, C.ENCODING_PCM_FLOAT -> 4
        else -> 0
    }

    fun read(buffer: ByteBuffer, encoding: Int): Double = when (encoding) {
        C.ENCODING_PCM_16BIT -> buffer.short / 32768.0
        C.ENCODING_PCM_24BIT -> {
            val b0 = buffer.get().toInt() and 0xFF
            val b1 = buffer.get().toInt() and 0xFF
            val b2 = buffer.get().toInt()
            ((b2 shl 16) or (b1 shl 8) or b0) / 8388608.0
        }
        C.ENCODING_PCM_32BIT -> buffer.int / 2147483648.0
        C.ENCODING_PCM_FLOAT -> buffer.float.toDouble().takeIf { it.isFinite() } ?: 0.0
        else -> 0.0
    }

    fun write(buffer: ByteBuffer, encoding: Int, value: Double) {
        val sample = if (value.isFinite()) value.coerceIn(-1.0, 1.0) else 0.0
        when (encoding) {
            C.ENCODING_PCM_16BIT ->
                buffer.putShort(Math.round(sample * 32768.0).coerceIn(-32768L, 32767L).toInt().toShort())
            C.ENCODING_PCM_24BIT -> {
                val v = Math.round(sample * 8388608.0).coerceIn(-8388608L, 8388607L).toInt()
                buffer.put((v and 0xFF).toByte())
                buffer.put(((v shr 8) and 0xFF).toByte())
                buffer.put(((v shr 16) and 0xFF).toByte())
            }
            C.ENCODING_PCM_32BIT ->
                buffer.putInt(Math.round(sample * 2147483648.0).coerceIn(-2147483648L, 2147483647L).toInt())
            C.ENCODING_PCM_FLOAT -> buffer.putFloat(sample.toFloat())
        }
    }
}
