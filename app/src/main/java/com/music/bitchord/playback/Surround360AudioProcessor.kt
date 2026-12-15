package com.music.bitchord.playback

import android.os.Build
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.roundToInt

/**
 * Opt-in stereo upmixer for Android's platform spatializer. The front image is
 * kept intact and restrained, decorrelated rear/height channels are generated,
 * then Android can binauralize the multichannel stream and apply headset head
 * tracking when the connected route supports it. Panorama adds short room
 * reflections and high-frequency height cues. This is deliberately inactive
 * unless one of the new 360 settings is enabled.
 */
@UnstableApi
internal class Surround360AudioProcessor : BaseAudioProcessor() {
    @Volatile var surroundEnabled: Boolean = false
    @Volatile var panoramaEnabled: Boolean = false
    @Volatile var bypassAll: Boolean = false

    private var sampleRate = 0
    private var outputChannels = 0
    private var historyLeft = FloatArray(0)
    private var historyRight = FloatArray(0)
    private var historyIndex = 0
    private var lowLeft = 0f
    private var lowRight = 0f

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (bypassAll || (!surroundEnabled && !panoramaEnabled) ||
            inputAudioFormat.channelCount != 2 || !supportsEncoding(inputAudioFormat.encoding)
        ) {
            outputChannels = 0
            return AudioProcessor.AudioFormat.NOT_SET
        }
        sampleRate = inputAudioFormat.sampleRate
        // AudioTrack's 5.1.4 channel mask is available on API 32+. Earlier
        // releases receive the compatible 5.1 mix, without guessed channel maps.
        outputChannels = if (panoramaEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S_V2) 10 else 6
        val historyFrames = (sampleRate * HISTORY_MS / 1_000f).roundToInt().coerceAtLeast(32)
        historyLeft = FloatArray(historyFrames)
        historyRight = FloatArray(historyFrames)
        resetFilters()
        return AudioProcessor.AudioFormat(inputAudioFormat.sampleRate, outputChannels, inputAudioFormat.encoding)
    }

    override fun onFlush() {
        historyLeft.fill(0f)
        historyRight.fill(0f)
        historyIndex = 0
        resetFilters()
    }

    override fun onReset() {
        sampleRate = 0
        outputChannels = 0
        historyLeft = FloatArray(0)
        historyRight = FloatArray(0)
        historyIndex = 0
        resetFilters()
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val channels = outputChannels
        if (channels == 0) return
        val encoding = inputAudioFormat.encoding
        val bytesPerSample = bytesPerSample(encoding)
        val frameCount = inputBuffer.remaining() / (bytesPerSample * 2)
        if (frameCount == 0) return
        val outputBuffer = replaceOutputBuffer(frameCount * bytesPerSample * channels)
        val byteOrder = if (encoding == C.ENCODING_PCM_24BIT_BIG_ENDIAN ||
            encoding == C.ENCODING_PCM_32BIT_BIG_ENDIAN
        ) ByteOrder.BIG_ENDIAN else ByteOrder.LITTLE_ENDIAN
        inputBuffer.order(byteOrder)
        outputBuffer.order(byteOrder)

        val frameSeconds = 1f / sampleRate.coerceAtLeast(1)
        val delay6 = (sampleRate * 0.006f).roundToInt().coerceIn(1, historyLeft.lastIndex)
        val delay17 = (sampleRate * 0.017f).roundToInt().coerceIn(1, historyLeft.lastIndex)
        val delay25 = (sampleRate * 0.025f).roundToInt().coerceIn(1, historyLeft.lastIndex)
        val lowPassAlpha = (frameSeconds / (frameSeconds + 1f / (2f * Math.PI.toFloat() * 1_100f)))
            .coerceIn(0.001f, 1f)

        repeat(frameCount) {
            val left = readSample(inputBuffer, encoding)
            val right = readSample(inputBuffer, encoding)
            lowLeft += lowPassAlpha * (left - lowLeft)
            lowRight += lowPassAlpha * (right - lowRight)
            val highLeft = left - lowLeft
            val highRight = right - lowRight
            val delayedLeft6 = historyAt(historyLeft, delay6)
            val delayedRight6 = historyAt(historyRight, delay6)
            val delayedLeft17 = historyAt(historyLeft, delay17)
            val delayedRight17 = historyAt(historyRight, delay17)
            val delayedLeft25 = historyAt(historyLeft, delay25)
            val delayedRight25 = historyAt(historyRight, delay25)
            val side = left - right

            // Channel order follows Android's 5.1 / 5.1.4 masks: FL, FR,
            // FC, LFE, BL, BR, then top-front and top-back pairs.
            val frontLeft = left * FRONT_GAIN
            val frontRight = right * FRONT_GAIN
            val center = (left + right) * CENTER_GAIN
            val lfe = (lowLeft + lowRight) * LFE_GAIN
            var rearLeft = delayedRight6 * REAR_DELAY_GAIN + side * SIDE_CUE_GAIN
            var rearRight = delayedLeft6 * REAR_DELAY_GAIN - side * SIDE_CUE_GAIN
            var topFrontLeft = 0f
            var topFrontRight = 0f
            var topRearLeft = 0f
            var topRearRight = 0f
            if (panoramaEnabled) {
                // Early reflections are kept quiet and spread across the
                // rear/height channels; the platform HRTF provides the final
                // pinna/elevation cues on compatible headphone routes.
                rearLeft += (delayedLeft6 + delayedRight17) * EARLY_REFLECTION_GAIN
                rearRight += (delayedRight6 + delayedLeft17) * EARLY_REFLECTION_GAIN
                topFrontLeft = highLeft * HEIGHT_GAIN + delayedLeft6 * REFLECTION_TAP_GAIN
                topFrontRight = highRight * HEIGHT_GAIN + delayedRight6 * REFLECTION_TAP_GAIN
                topRearLeft = delayedRight17 * HEIGHT_REAR_GAIN + delayedLeft25 * ROOM_TAIL_GAIN
                topRearRight = delayedLeft17 * HEIGHT_REAR_GAIN + delayedRight25 * ROOM_TAIL_GAIN
            }

            writeSample(outputBuffer, frontLeft, encoding)
            writeSample(outputBuffer, frontRight, encoding)
            writeSample(outputBuffer, center, encoding)
            writeSample(outputBuffer, lfe, encoding)
            writeSample(outputBuffer, rearLeft, encoding)
            writeSample(outputBuffer, rearRight, encoding)
            if (channels >= 10) {
                writeSample(outputBuffer, topFrontLeft, encoding)
                writeSample(outputBuffer, topFrontRight, encoding)
                writeSample(outputBuffer, topRearLeft, encoding)
                writeSample(outputBuffer, topRearRight, encoding)
            }
            historyLeft[historyIndex] = left + lowLeft * if (panoramaEnabled) ROOM_FEEDBACK else 0f
            historyRight[historyIndex] = right + lowRight * if (panoramaEnabled) ROOM_FEEDBACK else 0f
            historyIndex = (historyIndex + 1) % historyLeft.size
        }
        outputBuffer.flip()
    }

    private fun historyAt(history: FloatArray, delayFrames: Int): Float {
        val index = (historyIndex - delayFrames + history.size) % history.size
        return history[index]
    }

    private fun resetFilters() {
        lowLeft = 0f
        lowRight = 0f
    }

    private fun supportsEncoding(encoding: Int): Boolean = when (encoding) {
        C.ENCODING_PCM_16BIT,
        C.ENCODING_PCM_24BIT,
        C.ENCODING_PCM_24BIT_BIG_ENDIAN,
        C.ENCODING_PCM_32BIT,
        C.ENCODING_PCM_32BIT_BIG_ENDIAN,
        C.ENCODING_PCM_FLOAT -> true
        else -> false
    }

    private fun bytesPerSample(encoding: Int): Int = when (encoding) {
        C.ENCODING_PCM_16BIT -> 2
        C.ENCODING_PCM_24BIT, C.ENCODING_PCM_24BIT_BIG_ENDIAN -> 3
        else -> 4
    }

    private fun readSample(buffer: ByteBuffer, encoding: Int): Float = when (encoding) {
        C.ENCODING_PCM_16BIT -> buffer.short / 32768f
        C.ENCODING_PCM_24BIT, C.ENCODING_PCM_24BIT_BIG_ENDIAN -> {
            val value = if (encoding == C.ENCODING_PCM_24BIT_BIG_ENDIAN) {
                (buffer.get().toInt() shl 16) or
                    ((buffer.get().toInt() and 0xff) shl 8) or
                    (buffer.get().toInt() and 0xff)
            } else {
                (buffer.get().toInt() and 0xff) or
                    ((buffer.get().toInt() and 0xff) shl 8) or
                    (buffer.get().toInt() shl 16)
            }
            val signed = if (value and 0x800000 != 0) value or -0x1000000 else value
            signed / 8_388_608f
        }
        C.ENCODING_PCM_32BIT, C.ENCODING_PCM_32BIT_BIG_ENDIAN ->
            (buffer.int / 2_147_483_648.0).toFloat()
        C.ENCODING_PCM_FLOAT -> buffer.float.takeIf(Float::isFinite) ?: 0f
        else -> 0f
    }.coerceIn(-1f, 1f)

    private fun writeSample(buffer: ByteBuffer, value: Float, encoding: Int) {
        val sample = value.coerceIn(-0.98f, 0.98f)
        when (encoding) {
            C.ENCODING_PCM_16BIT -> buffer.putShort((sample * 32_767f).roundToInt().coerceIn(-32_768, 32_767).toShort())
            C.ENCODING_PCM_24BIT, C.ENCODING_PCM_24BIT_BIG_ENDIAN -> {
                val pcm = (sample * 8_388_607f).roundToInt().coerceIn(-8_388_608, 8_388_607)
                if (encoding == C.ENCODING_PCM_24BIT_BIG_ENDIAN) {
                    buffer.put((pcm shr 16).toByte()).put((pcm shr 8).toByte()).put(pcm.toByte())
                } else {
                    buffer.put(pcm.toByte()).put((pcm shr 8).toByte()).put((pcm shr 16).toByte())
                }
            }
            C.ENCODING_PCM_32BIT, C.ENCODING_PCM_32BIT_BIG_ENDIAN ->
                buffer.putInt((sample * 2_147_483_647f).toLong().coerceIn(Int.MIN_VALUE.toLong(), Int.MAX_VALUE.toLong()).toInt())
            C.ENCODING_PCM_FLOAT -> buffer.putFloat(sample)
        }
    }

    private companion object {
        const val HISTORY_MS = 32
        const val FRONT_GAIN = 0.78f
        const val CENTER_GAIN = 0.12f
        const val LFE_GAIN = 0.035f
        const val REAR_DELAY_GAIN = 0.22f
        const val SIDE_CUE_GAIN = 0.10f
        const val HEIGHT_GAIN = 0.16f
        const val HEIGHT_REAR_GAIN = 0.12f
        const val EARLY_REFLECTION_GAIN = 0.055f
        const val REFLECTION_TAP_GAIN = 0.035f
        const val ROOM_TAIL_GAIN = 0.028f
        const val ROOM_FEEDBACK = 0.08f
    }
}
