package com.music.bitchord.playback

import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Process
import android.system.Os
import android.system.OsConstants
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import jp.pioneer.itp.android.stellanovaplayer.common.MSRUtility
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.Locale
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.floor
import kotlin.math.roundToInt

/** Loads a user-selected, ABI-matched ARM DSP library from app-private storage. */
internal object PioneerMsrNative {
    private val usesSupportedPageSize = runCatching {
        Os.sysconf(OsConstants._SC_PAGESIZE) == 4_096L
    }.getOrDefault(false)
    private val runtimeAbi: String? = when {
        Process.is64Bit() && "arm64-v8a" in Build.SUPPORTED_ABIS -> "arm64-v8a"
        !Process.is64Bit() && "armeabi-v7a" in Build.SUPPORTED_ABIS -> "armeabi-v7a"
        else -> null
    }
    val isDeviceSupported: Boolean = usesSupportedPageSize && runtimeAbi != null

    @Volatile
    private var appContext: Context? = null

    private val _libraryAvailable = MutableStateFlow(false)
    val libraryAvailable = _libraryAvailable.asStateFlow()

    val isAvailable: Boolean
        get() = isDeviceSupported && _libraryAvailable.value

    @Volatile
    private var loadAttempted = false
    @Volatile
    private var loadSucceeded = false

    @Volatile
    private var installedLibrary: File? = null

    fun initialize(context: Context) {
        val app = context.applicationContext
        appContext = app
        installedLibrary = libraryFile(app).takeIf { it.isFile && it.canRead() && isValidElf(it, runtimeAbi) }
        _libraryAvailable.value = installedLibrary != null && isDeviceSupported
    }

    /** Copies a user-selected native library into private storage and makes it immutable before use. */
    fun importLibrary(context: Context, uri: Uri): Result<Unit> = runCatching {
        check(isDeviceSupported) { "MSR is not supported by this device ABI or page size" }
        synchronized(this) {
            check(!loadAttempted) { "Restart the app before replacing a library that may already be loaded" }
            val app = context.applicationContext
            val directory = libraryFile(app).parentFile ?: error("Could not create private MSR library directory")
            check(directory.exists() || directory.mkdirs()) { "Could not create private MSR library directory" }
            val staged = File(directory, "libmastersoundreviveSDK.so.pending")
            val destination = libraryFile(app)
            val previous = File(directory, "libmastersoundreviveSDK.so.previous")
            try {
                if (staged.exists()) {
                    Os.chmod(staged.absolutePath, ELF_READ_WRITE_MODE)
                    check(staged.delete()) { "Could not remove an incomplete previous import" }
                }
                if (previous.exists()) {
                    Os.chmod(previous.absolutePath, ELF_READ_WRITE_MODE)
                    check(previous.delete()) { "Could not remove an obsolete previous library" }
                }
                val input = app.contentResolver.openInputStream(uri) ?: error("Could not open the selected file")
                FileOutputStream(staged).use { output ->
                    // Android 14+ requires dynamically loaded code to be read-only.
                    // Open first, mark it read-only, then write through the already-open descriptor.
                    Os.chmod(staged.absolutePath, ELF_READ_ONLY_MODE)
                    input.use { source ->
                        val buffer = ByteArray(32 * 1024)
                        var total = 0L
                        while (true) {
                            val read = source.read(buffer)
                            if (read < 0) break
                            total += read
                            check(total <= MAX_LIBRARY_BYTES) { "Selected library is larger than the allowed limit" }
                            output.write(buffer, 0, read)
                        }
                        output.fd.sync()
                    }
                }
                check(isValidElf(staged, runtimeAbi)) {
                    "The selected file does not match an approved Pioneer MSR ${runtimeAbi ?: "ARM"} library"
                }
                Os.chmod(staged.absolutePath, ELF_READ_ONLY_MODE)
                val hadPreviousLibrary = destination.exists()
                if (hadPreviousLibrary) {
                    check(destination.renameTo(previous)) { "Could not preserve the previous library" }
                }
                if (!staged.renameTo(destination)) {
                    if (hadPreviousLibrary) previous.renameTo(destination)
                    error("Could not install the selected library")
                }
                installedLibrary = destination
                _libraryAvailable.value = true
                if (previous.exists()) {
                    runCatching {
                        Os.chmod(previous.absolutePath, ELF_READ_WRITE_MODE)
                        previous.delete()
                    }
                }
            } finally {
                if (staged.exists()) {
                    Os.chmod(staged.absolutePath, ELF_READ_WRITE_MODE)
                    staged.delete()
                }
            }
        }
    }

    fun removeLibrary(): Result<Unit> = runCatching {
        synchronized(this) {
            check(!loadAttempted) { "Restart the app before removing a library that may already be loaded" }
            val file = installedLibrary ?: appContext?.let(::libraryFile)
            if (file != null && file.exists()) {
                check(file.delete()) { "Could not remove the selected library" }
            }
            installedLibrary = null
            _libraryAvailable.value = false
        }
    }

    @Synchronized
    fun create(): MSRUtility? {
        val library = installedLibrary ?: return null
        if (!isAvailable || (loadAttempted && !loadSucceeded)) return null
        if (!loadAttempted) {
            loadAttempted = true
            loadSucceeded = runCatching { System.load(library.absolutePath) }.isSuccess
        }
        return if (loadSucceeded) runCatching { MSRUtility() }.getOrNull() else null
    }

    private fun libraryFile(context: Context): File =
        File(context.noBackupFilesDir, "native-libraries/pioneer-msr/libmastersoundreviveSDK.so")

    private fun isValidElf(file: File, abi: String?): Boolean {
        if (abi == null || !file.isFile || file.length() !in 20L..MAX_LIBRARY_BYTES) return false
        val header = ByteArray(20)
        return runCatching {
            FileInputStream(file).use { input ->
                var offset = 0
                while (offset < header.size) {
                    val read = input.read(header, offset, header.size - offset)
                    if (read < 0) return false
                    offset += read
                }
            }
            if (header[0] != 0x7f.toByte() || header[1] != 'E'.code.toByte() ||
                header[2] != 'L'.code.toByte() || header[3] != 'F'.code.toByte()
            ) return false
            val expectedClass = if (abi == "arm64-v8a") ELF_CLASS_64 else ELF_CLASS_32
            if ((header[4].toInt() and 0xff) != expectedClass || (header[5].toInt() and 0xff) != ELF_LITTLE_ENDIAN) return false
            val elfType = (header[16].toInt() and 0xff) or ((header[17].toInt() and 0xff) shl 8)
            if (elfType != ELF_TYPE_SHARED_OBJECT) return false
            val machine = (header[18].toInt() and 0xff) or ((header[19].toInt() and 0xff) shl 8)
            if (machine != if (abi == "arm64-v8a") ELF_MACHINE_AARCH64 else ELF_MACHINE_ARM) return false
            sha256(file) == APPROVED_LIBRARY_SHA256[abi]
        }.getOrDefault(false)
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buffer = ByteArray(32 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { byte -> "%02x".format(Locale.ROOT, byte.toInt() and 0xff) }
    }

    private val APPROVED_LIBRARY_SHA256 = mapOf(
        "arm64-v8a" to "5c3da849f7e71df6d884c63abc80c78e610c03ee5fb4d8cf965d9a65b02d4b73",
        "armeabi-v7a" to "b9a1be3387cd16d066f1fd0c766545de0d8e51bb3c9ab76a0773ac64764a154a",
    )

    private const val MAX_LIBRARY_BYTES = 128L * 1024 * 1024
    private const val ELF_CLASS_32 = 1
    private const val ELF_CLASS_64 = 2
    private const val ELF_LITTLE_ENDIAN = 1
    private const val ELF_TYPE_SHARED_OBJECT = 3
    private const val ELF_MACHINE_ARM = 40
    private const val ELF_MACHINE_AARCH64 = 183
    private const val ELF_READ_ONLY_MODE = 0x124 // 0444
    private const val ELF_READ_WRITE_MODE = 0x1a4 // 0644
}

/**
 * Optional Pioneer MSR PCM stage. The native API consumes interleaved float
 * samples in half-second batches and has a 2,000-frame look-ahead. Smaller
 * Media3 buffers are accumulated to that contract. Every consumed frame is
 * emitted: if the DSP is not ready, fails, or produces an invalid batch, the
 * same audio is resampled to the negotiated 24-bit/96 kHz output instead.
 */
@UnstableApi
class PioneerMsrAudioProcessor : BaseAudioProcessor() {
    @Volatile
    var enabled: Boolean = false

    @Volatile
    var outputSupports96kPcm24: Boolean = false

    private var inputRateHz = 0
    private var inputChannels = 0
    private var inputEncoding = C.ENCODING_INVALID
    private var native: MSRUtility? = null
    private var nativeFailed = false
    private var batchFrames = 0
    private var batchSamples = FloatArray(0)
    private var batchSamplesFilled = 0
    private var nativeOutput = DoubleArray(0)
    private var frameRemainder = 0L

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        clearNativeState()
        if (!enabled || !outputSupports96kPcm24 || inputAudioFormat.sampleRate !in 32_000..48_000 ||
            inputAudioFormat.channelCount != 2 || !isPcmEncoding(inputAudioFormat.encoding)
        ) return AudioProcessor.AudioFormat.NOT_SET

        val engine = PioneerMsrNative.create() ?: return AudioProcessor.AudioFormat.NOT_SET
        val configured = runCatching {
            engine.reset0()
            engine.setMode0(MODE_PCM)
            engine.setSamplingRate0(inputAudioFormat.sampleRate)
        }.getOrDefault(false)
        if (!configured) return AudioProcessor.AudioFormat.NOT_SET

        inputRateHz = inputAudioFormat.sampleRate
        inputChannels = inputAudioFormat.channelCount
        inputEncoding = inputAudioFormat.encoding
        batchFrames = inputRateHz / 2
        batchSamples = FloatArray(batchFrames * inputChannels)
        native = engine
        return AudioProcessor.AudioFormat(OUTPUT_RATE_HZ, inputChannels, C.ENCODING_PCM_24BIT)
    }

    override fun onFlush() {
        batchSamplesFilled = 0
        frameRemainder = 0L
        nativeFailed = false
        runCatching {
            native?.reset0()
            native?.setMode0(MODE_PCM)
            native?.setSamplingRate0(inputRateHz)
        }.onFailure { nativeFailed = true }
    }

    override fun onQueueEndOfStream() {
        if (batchSamplesFilled <= 0 || inputRateHz <= 0 || inputChannels <= 0) return
        val frames = batchSamplesFilled / inputChannels
        val outputFrames = outputFramesFor(frames)
        emitFallback(batchSamples, frames, outputFrames)
        batchSamplesFilled = 0
    }

    override fun onReset() {
        clearNativeState()
    }

    private fun clearNativeState() {
        native = null
        nativeFailed = false
        batchFrames = 0
        batchSamples = FloatArray(0)
        batchSamplesFilled = 0
        nativeOutput = DoubleArray(0)
        frameRemainder = 0L
        inputRateHz = 0
        inputChannels = 0
        inputEncoding = C.ENCODING_INVALID
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        if (inputRateHz <= 0 || inputChannels <= 0) return
        val bytesPerSample = bytesPerSample(inputEncoding)
        val frameBytes = bytesPerSample * inputChannels
        if (frameBytes <= 0) return

        inputBuffer.order(ByteOrder.LITTLE_ENDIAN)
        if (nativeFailed) {
            val frames = inputBuffer.remaining() / frameBytes
            if (frames <= 0) return
            val samples = FloatArray(frames * inputChannels)
            decodeInput(inputBuffer, samples, frames)
            emitFallback(samples, frames, outputFramesFor(frames))
            return
        }

        while (inputBuffer.remaining() >= frameBytes) {
            val framesToCopy = minOf(
                inputBuffer.remaining() / frameBytes,
                (batchSamples.size - batchSamplesFilled) / inputChannels,
            )
            if (framesToCopy <= 0) break
            decodeInputInto(inputBuffer, batchSamples, batchSamplesFilled, framesToCopy)
            batchSamplesFilled += framesToCopy * inputChannels
            if (batchSamplesFilled == batchSamples.size) {
                processBatch(batchFrames)
                batchSamplesFilled = 0
                // BaseAudioProcessor has a single output buffer. Let Media3
                // drain this batch before accepting another full batch.
                return
            }
        }
    }

    private fun processBatch(frames: Int) {
        if (frames <= 0) return
        val outputFrames = outputFramesFor(frames)
        val engine = native
        if (engine == null || nativeFailed || frames <= LOOKAHEAD_FRAMES) {
            emitFallback(batchSamples, frames, outputFrames)
            return
        }

        val nativeInputFrames = frames - LOOKAHEAD_FRAMES
        val nativeOutputFrames = ((nativeInputFrames.toLong() * OUTPUT_RATE_HZ) / inputRateHz)
            .coerceIn(0L, outputFrames.toLong()).toInt()
        if (nativeOutputFrames <= 0) {
            emitFallback(batchSamples, frames, outputFrames)
            return
        }

        try {
            // The upstream decoder passes the interleaved float sample count
            // here (for stereo, twice the number of frames).
            if (!engine.isWriteBuffer(inputRateHz)) {
                emitFallback(batchSamples, frames, outputFrames)
                return
            }
            engine.setBuffer(batchSamples, batchSamples.size)
            val requiredNativeSamples = nativeOutputFrames * inputChannels
            if (nativeOutput.size < requiredNativeSamples) {
                nativeOutput = DoubleArray(requiredNativeSamples)
            }
            if (!engine.execute0(nativeOutput, nativeOutputFrames)) {
                nativeFailed = true
                emitFallback(batchSamples, frames, outputFrames)
                return
            }

            val output = replaceOutputBuffer(outputFrames * inputChannels * BYTES_PER_OUTPUT_SAMPLE)
                .order(ByteOrder.LITTLE_ENDIAN)
            for (index in 0 until requiredNativeSamples) {
                writeSample24(output, (nativeOutput[index] * MSR_OUTPUT_GAIN).toFloat())
            }
            emitFallbackTail(
                output = output,
                samples = batchSamples,
                frames = frames,
                inputStartFrame = nativeInputFrames,
                outputFrames = outputFrames - nativeOutputFrames,
            )
            output.flip()
        } catch (_: Exception) {
            nativeFailed = true
            emitFallback(batchSamples, frames, outputFrames)
        } catch (_: LinkageError) {
            nativeFailed = true
            emitFallback(batchSamples, frames, outputFrames)
        }
    }

    private fun decodeInput(buffer: ByteBuffer, destination: FloatArray, frames: Int) {
        decodeInputInto(buffer, destination, 0, frames)
    }

    private fun decodeInputInto(buffer: ByteBuffer, destination: FloatArray, destinationSampleOffset: Int, frames: Int) {
        val end = destinationSampleOffset + frames * inputChannels
        var index = destinationSampleOffset
        while (index < end) {
            destination[index++] = when (inputEncoding) {
                C.ENCODING_PCM_16BIT -> buffer.short / 32768f
                C.ENCODING_PCM_24BIT -> {
                    val b0 = buffer.get().toInt() and 0xff
                    val b1 = buffer.get().toInt() and 0xff
                    val b2 = buffer.get().toInt() and 0xff
                    var sample = b0 or (b1 shl 8) or (b2 shl 16)
                    if (sample and 0x800000 != 0) sample = sample or -0x1000000
                    sample / 8_388_608f
                }
                C.ENCODING_PCM_32BIT -> (buffer.int / 2_147_483_648.0).toFloat()
                C.ENCODING_PCM_FLOAT -> buffer.float.takeIf(Float::isFinite) ?: 0f
                else -> 0f
            }
        }
    }

    private fun outputFramesFor(inputFrames: Int): Int {
        if (inputRateHz <= 0 || inputFrames <= 0) return 0
        val scaledFrames = inputFrames.toLong() * OUTPUT_RATE_HZ + frameRemainder
        frameRemainder = scaledFrames % inputRateHz
        return (scaledFrames / inputRateHz).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    }

    private fun emitFallback(samples: FloatArray, inputFrames: Int, outputFrames: Int) {
        if (inputFrames <= 0 || outputFrames <= 0) return
        val output = replaceOutputBuffer(outputFrames * inputChannels * BYTES_PER_OUTPUT_SAMPLE)
            .order(ByteOrder.LITTLE_ENDIAN)
        emitFallbackRange(output, samples, inputFrames, 0, inputFrames, outputFrames)
        output.flip()
    }

    private fun emitFallbackTail(
        output: ByteBuffer,
        samples: FloatArray,
        frames: Int,
        inputStartFrame: Int,
        outputFrames: Int,
    ) {
        val tailFrames = (frames - inputStartFrame).coerceAtLeast(0)
        if (tailFrames <= 0 || outputFrames <= 0) return
        emitFallbackRange(output, samples, frames, inputStartFrame, tailFrames, outputFrames)
    }

    private fun emitFallbackRange(
        output: ByteBuffer,
        samples: FloatArray,
        totalInputFrames: Int,
        inputStartFrame: Int,
        inputFrames: Int,
        outputFrames: Int,
    ) {
        if (inputFrames <= 0 || outputFrames <= 0) return
        for (frame in 0 until outputFrames) {
            val position = frame.toDouble() * inputFrames / outputFrames
            val leftInRange = floor(position).toInt().coerceIn(0, inputFrames - 1)
            val rightInRange = (leftInRange + 1).coerceAtMost(inputFrames - 1)
            val fraction = (position - leftInRange).toFloat().coerceIn(0f, 1f)
            val left = inputStartFrame + leftInRange
            val right = inputStartFrame + rightInRange
            if (left !in 0 until totalInputFrames || right !in 0 until totalInputFrames) continue
            for (channel in 0 until inputChannels) {
                val a = samples[left * inputChannels + channel]
                val b = samples[right * inputChannels + channel]
                writeSample24(output, a + (b - a) * fraction)
            }
        }
    }

    private fun writeSample24(output: ByteBuffer, sample: Float) {
        val normalized = sample.takeIf(Float::isFinite)?.toDouble()?.coerceIn(-1.0, MAX_24BIT_NORMALIZED) ?: 0.0
        val value = (normalized * MAX_24BIT_INT).roundToInt()
        output.put((value and 0xff).toByte())
        output.put(((value ushr 8) and 0xff).toByte())
        output.put(((value ushr 16) and 0xff).toByte())
    }

    private fun bytesPerSample(encoding: Int): Int = when (encoding) {
        C.ENCODING_PCM_16BIT -> 2
        C.ENCODING_PCM_24BIT -> 3
        C.ENCODING_PCM_32BIT, C.ENCODING_PCM_FLOAT -> 4
        else -> 0
    }

    private fun isPcmEncoding(encoding: Int): Boolean = bytesPerSample(encoding) > 0

    private companion object {
        const val MODE_PCM = 2
        const val OUTPUT_RATE_HZ = 96_000
        const val LOOKAHEAD_FRAMES = 2_000
        const val BYTES_PER_OUTPUT_SAMPLE = 3
        const val MSR_OUTPUT_GAIN = 1.26
        const val MAX_24BIT_INT = 8_388_607.0
        const val MAX_24BIT_NORMALIZED = 0.9999998807907104
    }
}
