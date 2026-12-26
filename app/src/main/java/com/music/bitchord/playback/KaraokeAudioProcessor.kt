package com.music.bitchord.playback

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.roundToLong

/** Classic stereo karaoke: attenuates the mid/centre component without changing the source file. */
@UnstableApi
internal class KaraokeAudioProcessor : BaseAudioProcessor() {
    @Volatile private var enabled = false
    @Volatile private var reductionPercent = DEFAULT_REDUCTION_PERCENT
    @Volatile private var instrumentLevelPercent = DEFAULT_INSTRUMENT_LEVEL_PERCENT
    @Volatile private var bypassAll = false

    fun setConfig(
        enabled: Boolean,
        reductionPercent: Int,
        instrumentLevelPercent: Int = DEFAULT_INSTRUMENT_LEVEL_PERCENT,
        bypassAll: Boolean = false,
    ) {
        this.enabled = enabled
        this.reductionPercent = reductionPercent.coerceIn(0, 100)
        this.instrumentLevelPercent = instrumentLevelPercent.coerceIn(0, 100)
        this.bypassAll = bypassAll
    }

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        val supported = inputAudioFormat.encoding in setOf(
            C.ENCODING_PCM_16BIT,
            C.ENCODING_PCM_24BIT,
            C.ENCODING_PCM_32BIT,
            C.ENCODING_PCM_FLOAT,
        )
        return if (supported && inputAudioFormat.channelCount == 2 && inputAudioFormat.sampleRate > 0) {
            inputAudioFormat
        } else {
            AudioProcessor.AudioFormat.NOT_SET
        }
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val byteCount = inputBuffer.remaining()
        if (byteCount == 0) return
        val output = replaceOutputBuffer(byteCount)
        val reduction = reductionPercent
        if (!enabled || bypassAll || (reduction == 0 && instrumentLevelPercent == DEFAULT_INSTRUMENT_LEVEL_PERCENT)) {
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
        val keepCenter = 1.0 - reduction / 100.0
        val keepSide = instrumentLevelPercent / 100.0
        while (inputBuffer.remaining() >= frameBytes) {
            val left = readSample(inputBuffer, encoding)
            val right = readSample(inputBuffer, encoding)
            val center = (left + right) * 0.5
            val side = (left - right) * 0.5
            writeSample(output, encoding, side * keepSide + center * keepCenter)
            writeSample(output, encoding, -side * keepSide + center * keepCenter)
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
            C.ENCODING_PCM_32BIT -> buffer.putInt(
                (sample * 2147483648.0).roundToLong().coerceIn(Int.MIN_VALUE.toLong(), Int.MAX_VALUE.toLong()).toInt(),
            )
            C.ENCODING_PCM_FLOAT -> buffer.putFloat(sample.toFloat())
        }
    }

    companion object {
        const val DEFAULT_REDUCTION_PERCENT = 80
        const val DEFAULT_INSTRUMENT_LEVEL_PERCENT = 100
    }
}
