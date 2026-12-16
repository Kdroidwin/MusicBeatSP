package com.music.bitchord.playback

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/** Applies a selected mono/stereo WAV impulse to decoded PCM using partitioned FIR convolution. */
@UnstableApi
internal class ConvolutionEqAudioProcessor : BaseAudioProcessor() {
    @Volatile
    var enabled: Boolean = false

    @Volatile
    var bypassForBitPerfect: Boolean = false

    @Volatile
    private var impulse: ConvolutionImpulseFile.Response? = null

    private val impulseGeneration = AtomicInteger(0)
    private var configuredGeneration = -1
    private var sampleRate = 0
    private var channels = 0
    private var nativeHandle = 0L
    private var floatScratch = FloatArray(0)

    internal fun setImpulseResponse(response: ConvolutionImpulseFile.Response?) {
        impulse = response?.let {
            ConvolutionImpulseFile.Response(it.sampleRate, it.left.copyOf(), it.right.copyOf())
        }
        impulseGeneration.incrementAndGet()
    }

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        val supportedEncoding = inputAudioFormat.encoding in setOf(
            C.ENCODING_PCM_16BIT,
            C.ENCODING_PCM_24BIT,
            C.ENCODING_PCM_32BIT,
            C.ENCODING_PCM_FLOAT,
        )
        if (!supportedEncoding || inputAudioFormat.sampleRate !in 8_000..192_000 ||
            inputAudioFormat.channelCount !in 1..8
        ) return AudioProcessor.AudioFormat.NOT_SET

        sampleRate = inputAudioFormat.sampleRate
        channels = inputAudioFormat.channelCount
        destroyNativeState()
        configuredGeneration = -1
        return inputAudioFormat
    }

    override fun onFlush() {
        if (nativeHandle != 0L && NativeLibrary.ensureLoaded()) {
            runCatching { nativeReset(nativeHandle) }
        }
    }

    override fun onReset() {
        destroyNativeState()
        sampleRate = 0
        channels = 0
        floatScratch = FloatArray(0)
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val bytes = inputBuffer.remaining()
        if (bytes == 0) return
        if (bypassForBitPerfect || !enabled || sampleRate == 0 || channels == 0 ||
            !NativeLibrary.ensureLoaded()
        ) {
            copyInput(inputBuffer, bytes)
            return
        }
        if (!ensureNativeState()) {
            copyInput(inputBuffer, bytes)
            return
        }

        val output = replaceOutputBuffer(bytes).order(ByteOrder.nativeOrder())
        inputBuffer.order(ByteOrder.nativeOrder())
        val bytesPerSample = when (inputAudioFormat.encoding) {
            C.ENCODING_PCM_16BIT -> Short.SIZE_BYTES
            C.ENCODING_PCM_24BIT -> 3
            C.ENCODING_PCM_32BIT, C.ENCODING_PCM_FLOAT -> Int.SIZE_BYTES
            else -> {
                output.put(inputBuffer)
                output.flip()
                return
            }
        }
        val frameBytes = bytesPerSample * channels
        val processBytes = bytes - bytes % frameBytes
        val sampleCount = processBytes / bytesPerSample
        if (sampleCount == 0) {
            output.put(inputBuffer)
            output.flip()
            return
        }
        if (floatScratch.size < sampleCount) floatScratch = FloatArray(sampleCount)
        repeat(sampleCount) { index ->
            floatScratch[index] = when (inputAudioFormat.encoding) {
                C.ENCODING_PCM_16BIT -> inputBuffer.short / 32768f
                C.ENCODING_PCM_24BIT -> readPcm24(inputBuffer)
                C.ENCODING_PCM_32BIT -> inputBuffer.int / 2_147_483_648f
                else -> inputBuffer.float.takeIf(Float::isFinite) ?: 0f
            }
        }
        val processed = runCatching { nativeProcess(nativeHandle, floatScratch, sampleCount, channels) }
            .getOrDefault(false)
        if (!processed) {
            // A failed optional DSP call falls back to the original PCM for this buffer.
            val original = inputBuffer.duplicate().apply {
                position(position() - processBytes)
            }
            output.put(original)
            inputBuffer.position(inputBuffer.limit())
        } else {
            repeat(sampleCount) { index ->
                val sample = floatScratch[index].takeIf(Float::isFinite)?.coerceIn(-1f, 1f) ?: 0f
                when (inputAudioFormat.encoding) {
                    C.ENCODING_PCM_16BIT -> output.putShort((sample * 32767f).roundToInt().toShort())
                    C.ENCODING_PCM_24BIT -> writePcm24(output, sample)
                    C.ENCODING_PCM_32BIT -> output.putInt((sample.toDouble() * 2_147_483_647.0).roundToLong().toInt())
                    else -> output.putFloat(sample)
                }
            }
        }
        if (inputBuffer.hasRemaining()) output.put(inputBuffer)
        output.flip()
    }

    private fun ensureNativeState(): Boolean {
        val generation = impulseGeneration.get()
        if (configuredGeneration == generation) return nativeHandle != 0L
        val response = impulse
        if (response == null) {
            destroyNativeState()
            configuredGeneration = generation
            return false
        }
        if (generation != impulseGeneration.get()) return false
        val created = runCatching {
            nativeCreate(response.left, response.right, response.sampleRate, sampleRate, channels)
        }.getOrDefault(0L)
        val previous = nativeHandle
        nativeHandle = created
        configuredGeneration = generation
        if (previous != 0L) runCatching { nativeDestroy(previous) }
        return created != 0L
    }

    private fun destroyNativeState() {
        val previous = nativeHandle
        nativeHandle = 0L
        if (previous != 0L && NativeLibrary.ensureLoaded()) runCatching { nativeDestroy(previous) }
    }

    private fun copyInput(input: ByteBuffer, bytes: Int) {
        val output = replaceOutputBuffer(bytes)
        output.put(input)
        output.flip()
    }

    private fun readPcm24(input: ByteBuffer): Float {
        val first = input.get().toInt() and 0xff
        val second = input.get().toInt() and 0xff
        val third = input.get().toInt() and 0xff
        var raw = if (ByteOrder.nativeOrder() == ByteOrder.LITTLE_ENDIAN) {
            first or (second shl 8) or (third shl 16)
        } else {
            (first shl 16) or (second shl 8) or third
        }
        if (raw and 0x800000 != 0) raw = raw or -0x1000000
        return raw / 8_388_608f
    }

    private fun writePcm24(output: ByteBuffer, sample: Float) {
        val raw = (sample * 8_388_607f).roundToInt().coerceIn(-8_388_608, 8_388_607)
        if (ByteOrder.nativeOrder() == ByteOrder.LITTLE_ENDIAN) {
            output.put(raw.toByte())
            output.put((raw shr 8).toByte())
            output.put((raw shr 16).toByte())
        } else {
            output.put((raw shr 16).toByte())
            output.put((raw shr 8).toByte())
            output.put(raw.toByte())
        }
    }

    private object NativeLibrary {
        @Volatile private var loaded = false
        @Volatile private var attempted = false

        fun ensureLoaded(): Boolean {
            if (loaded) return true
            if (attempted) return false
            synchronized(this) {
                if (loaded) return true
                if (attempted) return false
                attempted = true
                loaded = runCatching { System.loadLibrary("bitchord_convolution"); true }.getOrDefault(false)
                return loaded
            }
        }
    }

    private external fun nativeCreate(
        left: FloatArray,
        right: FloatArray,
        impulseRate: Int,
        outputRate: Int,
        channels: Int,
    ): Long

    private external fun nativeProcess(handle: Long, samples: FloatArray, sampleCount: Int, channels: Int): Boolean
    private external fun nativeReset(handle: Long)
    private external fun nativeDestroy(handle: Long)
}
