package com.music.bitchord.playback

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

/** Copies a validated user WAV impulse into private app storage. No broad URI permission is kept. */
internal object ConvolutionImpulseFile {
    private const val MAX_WAV_BYTES = 1_048_576
    private const val MAX_SOURCE_FRAMES = 16_384
    private const val MAGIC = 0x4D424952 // MBIR
    private const val VERSION = 1

    data class Response(
        val sampleRate: Int,
        val left: FloatArray,
        val right: FloatArray,
    )

    data class Imported(val displayName: String)

    fun import(context: Context, uri: Uri): Imported {
        val bytes = context.contentResolver.openInputStream(uri)?.use(::readBounded)
            ?: throw IOException("Could not read the selected impulse response")
        val response = parseWav(bytes)
        val directory = File(context.filesDir, "convolution-eq").apply { mkdirs() }
        val temporary = File(directory, "impulse.tmp")
        val destination = File(directory, "impulse.mbir")
        FileOutputStream(temporary).use { fileOutput ->
            val output = DataOutputStream(fileOutput)
            output.writeInt(MAGIC)
            output.writeInt(VERSION)
            output.writeInt(response.sampleRate)
            output.writeInt(response.left.size)
            output.writeBoolean(response.left !== response.right)
            response.left.forEach(output::writeFloat)
            if (response.left !== response.right) response.right.forEach(output::writeFloat)
            output.flush()
            fileOutput.fd.sync()
        }
        if (!temporary.renameTo(destination)) {
            temporary.delete()
            throw IOException("Could not save the impulse response")
        }
        val displayName = runCatching { context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null) }
            .getOrNull()
            ?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
            ?.substringAfterLast('/')
            ?.substringAfterLast('\\')
            ?.filterNot(Char::isISOControl)
            ?.take(80)
            ?.takeIf(String::isNotBlank)
            ?: "Impulse response.wav"
        return Imported(displayName)
    }

    fun read(context: Context): Response? = runCatching {
        val file = File(context.filesDir, "convolution-eq/impulse.mbir")
        if (!file.isFile || file.length() !in 18L..(MAX_SOURCE_FRAMES * 8L + 32L)) return null
        DataInputStream(FileInputStream(file)).use { input ->
            if (input.readInt() != MAGIC || input.readInt() != VERSION) return null
            val sampleRate = input.readInt()
            val taps = input.readInt()
            val stereo = input.readBoolean()
            if (sampleRate !in 8_000..192_000 || taps !in 1..MAX_SOURCE_FRAMES) return null
            val left = FloatArray(taps) { input.readFloat().takeIf(Float::isFinite) ?: 0f }
            val right = if (stereo) FloatArray(taps) { input.readFloat().takeIf(Float::isFinite) ?: 0f } else left
            if (input.read() != -1) return null
            Response(sampleRate, left, right)
        }
    }.getOrNull()

    fun delete(context: Context) {
        File(context.filesDir, "convolution-eq").deleteRecursively()
    }

    private fun readBounded(input: java.io.InputStream): ByteArray {
        val output = ByteArrayOutputStream(32 * 1024)
        val buffer = ByteArray(8 * 1024)
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            if (output.size() + read > MAX_WAV_BYTES) throw IOException("WAV file is too large")
            output.write(buffer, 0, read)
        }
        return output.toByteArray()
    }

    private fun parseWav(bytes: ByteArray): Response {
        if (bytes.size < 44 || ascii(bytes, 0, 4) != "RIFF" || ascii(bytes, 8, 4) != "WAVE") {
            throw IOException("Select a standard PCM or float WAV impulse response")
        }
        var cursor = 12
        var format = 0
        var channels = 0
        var sampleRate = 0
        var bitsPerSample = 0
        var dataOffset = -1
        var dataSize = 0
        while (cursor + 8 <= bytes.size) {
            val id = ascii(bytes, cursor, 4)
            val size = u32(bytes, cursor + 4).toLong()
            val start = cursor + 8
            if (size > Int.MAX_VALUE || start.toLong() + size > bytes.size) throw IOException("WAV chunk is truncated")
            when (id) {
                "fmt " -> {
                    if (size < 16) throw IOException("WAV format chunk is invalid")
                    format = u16(bytes, start)
                    channels = u16(bytes, start + 2)
                    sampleRate = u32(bytes, start + 4)
                    bitsPerSample = u16(bytes, start + 14)
                }
                "data" -> {
                    dataOffset = start
                    dataSize = size.toInt()
                }
            }
            cursor = start + size.toInt() + (size.toInt() and 1)
        }
        if (format !in setOf(1, 3) || channels !in 1..2 || sampleRate !in 8_000..192_000 || dataOffset < 0) {
            throw IOException("Use mono or stereo PCM/float WAV at 8–192 kHz")
        }
        if (bitsPerSample !in setOf(16, 24, 32) || (format == 3 && bitsPerSample != 32)) {
            throw IOException("Supported WAV formats are PCM16/24/32 and float32")
        }
        val bytesPerSample = bitsPerSample / 8
        val frameSize = bytesPerSample * channels
        val frames = dataSize / frameSize
        if (frames !in 1..MAX_SOURCE_FRAMES || dataSize % frameSize != 0) {
            throw IOException("Impulse response must contain 1–16,384 complete audio frames")
        }
        val littleEndian = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val left = FloatArray(frames)
        val right = if (channels == 2) FloatArray(frames) else left
        var offset = dataOffset
        for (frame in 0 until frames) {
            left[frame] = decodeSample(littleEndian, offset, format, bitsPerSample)
            offset += bytesPerSample
            if (channels == 2) {
                right[frame] = decodeSample(littleEndian, offset, format, bitsPerSample)
                offset += bytesPerSample
            }
        }
        if (left.none { abs(it) > 1e-8f } || (right !== left && right.none { abs(it) > 1e-8f })) {
            throw IOException("Impulse response contains no usable samples")
        }
        return Response(sampleRate, left, right)
    }

    private fun decodeSample(buffer: ByteBuffer, offset: Int, format: Int, bits: Int): Float {
        val value = when {
            format == 3 -> buffer.getFloat(offset).takeIf(Float::isFinite) ?: 0f
            bits == 16 -> buffer.getShort(offset).toFloat() / 32768f
            bits == 24 -> {
                var raw = (buffer.get(offset).toInt() and 0xff) or
                    ((buffer.get(offset + 1).toInt() and 0xff) shl 8) or
                    ((buffer.get(offset + 2).toInt() and 0xff) shl 16)
                if (raw and 0x800000 != 0) raw = raw or -0x1000000
                raw.toFloat() / 8_388_608f
            }
            else -> buffer.getInt(offset).toFloat() / 2_147_483_648f
        }
        return value.coerceIn(-8f, 8f)
    }

    private fun ascii(bytes: ByteArray, offset: Int, count: Int): String =
        String(bytes, offset, count, Charsets.US_ASCII)

    private fun u16(bytes: ByteArray, offset: Int): Int =
        (bytes[offset].toInt() and 0xff) or ((bytes[offset + 1].toInt() and 0xff) shl 8)

    private fun u32(bytes: ByteArray, offset: Int): Int =
        (bytes[offset].toInt() and 0xff) or
            ((bytes[offset + 1].toInt() and 0xff) shl 8) or
            ((bytes[offset + 2].toInt() and 0xff) shl 16) or
            ((bytes[offset + 3].toInt() and 0xff) shl 24)
}
