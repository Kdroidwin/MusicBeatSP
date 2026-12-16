package com.music.bitchord.playback

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.roundToLong

/** A low-level, low-passed stereo crossfeed for headphone listening. */
@UnstableApi
class CrossfeedAudioProcessor : BaseAudioProcessor() {
    @Volatile private var enabled = false
    @Volatile private var bypassAll = false
    private var sampleRate = 0
    private var filterCoefficient = 0.0
    private var lowPassedLeft = 0.0
    private var lowPassedRight = 0.0

    fun setConfig(enabled: Boolean, bypassAll: Boolean = false) {
        this.enabled = enabled
        this.bypassAll = bypassAll
    }

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        val supported = inputAudioFormat.encoding in setOf(
            C.ENCODING_PCM_16BIT,
            C.ENCODING_PCM_24BIT,
            C.ENCODING_PCM_32BIT,
            C.ENCODING_PCM_FLOAT,
        )
        if (!supported || inputAudioFormat.channelCount != 2 || inputAudioFormat.sampleRate <= 0) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        sampleRate = inputAudioFormat.sampleRate
        // The opposite channel is folded in softly below 700 Hz, where the
        // head and pinnae naturally provide less separation.
        filterCoefficient = 1.0 - exp(-2.0 * PI * CROSSFEED_CUTOFF_HZ / sampleRate)
        return inputAudioFormat
    }

    override fun onFlush() {
        resetFilter()
    }

    override fun onReset() {
        sampleRate = 0
        filterCoefficient = 0.0
        resetFilter()
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val byteCount = inputBuffer.remaining()
        if (byteCount == 0) return
        val output = replaceOutputBuffer(byteCount)
        if (!enabled || bypassAll) {
            output.put(inputBuffer)
            output.flip()
            return
        }

        val encoding = inputAudioFormat.encoding
        val bytesPerSample = when (encoding) {
            C.ENCODING_PCM_16BIT -> 2
            C.ENCODING_PCM_24BIT -> 3
            C.ENCODING_PCM_32BIT, C.ENCODING_PCM_FLOAT -> 4
            else -> {
                output.put(inputBuffer)
                output.flip()
                return
            }
        }
        val frameBytes = bytesPerSample * 2
        inputBuffer.order(ByteOrder.nativeOrder())
        output.order(ByteOrder.nativeOrder())
        while (inputBuffer.remaining() >= frameBytes) {
            val left = readSample(inputBuffer, encoding)
            val right = readSample(inputBuffer, encoding)
            lowPassedLeft += filterCoefficient * (left - lowPassedLeft)
            lowPassedRight += filterCoefficient * (right - lowPassedRight)
            // Normalize the matrix so correlated material does not get louder
            // and leave headroom for the cross-channel contribution.
            writeSample(output, encoding, (left + lowPassedRight * CROSSFEED_MIX) / CROSSFEED_NORMALIZATION)
            writeSample(output, encoding, (right + lowPassedLeft * CROSSFEED_MIX) / CROSSFEED_NORMALIZATION)
        }
        output.flip()
    }

    private fun readSample(buffer: ByteBuffer, encoding: Int): Double = when (encoding) {
        C.ENCODING_PCM_16BIT -> buffer.short.toDouble() / 32768.0
        C.ENCODING_PCM_24BIT -> {
            val b0 = buffer.get().toInt() and 0xFF
            val b1 = buffer.get().toInt() and 0xFF
            val b2 = buffer.get().toInt()
            ((b2 shl 16) or (b1 shl 8) or b0).toDouble() / 8388608.0
        }
        C.ENCODING_PCM_32BIT -> buffer.int.toDouble() / 2147483648.0
        C.ENCODING_PCM_FLOAT -> buffer.float.toDouble().takeIf(Double::isFinite) ?: 0.0
        else -> 0.0
    }

    private fun writeSample(buffer: ByteBuffer, encoding: Int, input: Double) {
        val sample = input.takeIf(Double::isFinite)?.coerceIn(-1.0, 1.0) ?: 0.0
        when (encoding) {
            C.ENCODING_PCM_16BIT -> buffer.putShort((sample * 32768.0).roundToLong().coerceIn(-32768, 32767).toShort())
            C.ENCODING_PCM_24BIT -> {
                val value = (sample * 8388608.0).roundToLong().coerceIn(-8388608, 8388607).toInt()
                buffer.put(value.toByte())
                buffer.put((value shr 8).toByte())
                buffer.put((value shr 16).toByte())
            }
            C.ENCODING_PCM_32BIT -> buffer.putInt((sample * 2147483648.0).roundToLong().coerceIn(Int.MIN_VALUE.toLong(), Int.MAX_VALUE.toLong()).toInt())
            C.ENCODING_PCM_FLOAT -> buffer.putFloat(sample.toFloat())
        }
    }

    private fun resetFilter() {
        lowPassedLeft = 0.0
        lowPassedRight = 0.0
    }

    private companion object {
        const val CROSSFEED_CUTOFF_HZ = 700.0
        const val CROSSFEED_MIX = 0.22
        const val CROSSFEED_NORMALIZATION = 1.0 + CROSSFEED_MIX
    }
}
