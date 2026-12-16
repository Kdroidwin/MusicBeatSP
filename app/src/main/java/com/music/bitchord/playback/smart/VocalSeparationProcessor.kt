package com.music.bitchord.playback.smart

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.media.MediaDataSource
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.os.StatFs
import com.music.bitchord.data.model.ModelSource
import com.music.bitchord.data.model.ModelSelectionStore
import com.music.bitchord.data.settings.AppSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.OutputStream
import kotlin.math.roundToLong

/** Offline, bounded-memory vocal/accompaniment export using the existing Open-Unmix model. */
internal object VocalSeparationProcessor {
    private const val SAMPLE_RATE = 44_100
    private const val CORE_SECONDS = 14.0
    private const val CONTEXT_SECONDS = 3.0
    private const val MAX_DURATION_SECONDS = 2 * 60 * 60.0
    private const val MAX_MODEL_BYTES = 64L * 1024 * 1024
    private const val RIFF_MAX_BYTES = 0xffff_ffffL

    suspend fun separate(
        context: Context,
        sourceUri: Uri,
        title: String,
        onProgress: (Float) -> Unit,
    ): List<Uri> = withContext(Dispatchers.IO) {
        require(sourceUri.scheme == "content" || sourceUri.scheme == "file") {
            "ボーカル分離は端末内の音源に対応しています。"
        }
        check(VocalSpectrogram.available) { "この端末ではボーカル分離の音声処理を利用できません。" }
        val model = AutomixModelStore.Model.VOCALS
        val hasSelectedModel = !ModelSelectionStore.uri(context, ModelSource.AUTOMIX_VOCALS).isNullOrBlank()
        check(hasSelectedModel || AutomixModelStore.isManagedModelReady(context, model)) {
            "ボーカルモデルがありません。設定のモデル管理からダウンロードするか、モデルファイルを選択してください。"
        }

        val modelAccess = AutomixModelStore.openAccess(context, model)
            ?: throw IOException("ボーカルモデルを開けません。")
        val source: MediaDataSource = try {
            check(modelAccess.sizeBytes in 1..MAX_MODEL_BYTES) { "モデルファイルのサイズが上限を超えています。" }
            LocalAudioSource.open(context.contentResolver, sourceUri)
                ?: throw IOException("音源ファイルを開けません。")
        } catch (failure: Throwable) {
            modelAccess.close()
            throw failure
        }
        val coroutineJob = currentCoroutineContext()[Job]
        val tracker = VocalTracker(
            modelPath = { modelAccess.path },
            inferenceThreads = { AppSettings.automixPerformanceMode.value.inferenceThreads },
            modelIdentity = { modelAccess.identity },
        )
        val writers = mutableListOf<StemWavWriter>()
        var succeeded = false
        try {
            val duration = AudioDecoder.containerDurationSeconds(source)
                ?: throw IOException("音源の長さを取得できません。")
            require(duration.isFinite() && duration > 0.0 && duration <= MAX_DURATION_SECONDS) {
                "2時間を超える音源は一度に分離できません。"
            }
            val totalSamples = (duration * SAMPLE_RATE).roundToLong()
            val dataBytes = totalSamples * 4L // stereo, signed 16-bit PCM
            require(dataBytes in 1..RIFF_MAX_BYTES - 36L) { "分離後のWAVが4GBを超えます。" }
            val requiredSpace = dataBytes * 2L + 64L * 1024 * 1024
            val availableSpace = runCatching { StatFs(Environment.getExternalStorageDirectory().path).availableBytes }
                .getOrDefault(Long.MAX_VALUE)
            check(availableSpace >= requiredSpace) { "保存先の空き容量が不足しています。分離には約${formatMb(requiredSpace)}MB以上必要です。" }

            val vocals = StemWavWriter.create(context, "$title - Vocals.wav", "${title} - Vocals", duration, totalSamples)
            writers += vocals
            val accompaniment = StemWavWriter.create(
                context,
                "$title - Instrumental.wav",
                "$title - Instrumental",
                duration,
                totalSamples,
            )
            writers += accompaniment

            var coreStart = 0.0
            var writtenSamples = 0L
            while (coreStart < duration) {
                currentCoroutineContext().ensureActive()
                val coreEnd = minOf(duration, coreStart + CORE_SECONDS)
                val decodeStart = maxOf(0.0, coreStart - CONTEXT_SECONDS)
                val decodeEnd = minOf(duration, coreEnd + CONTEXT_SECONDS)
                val decoded = AudioDecoder.decodeRegionStereo(
                    source = source,
                    startSeconds = decodeStart,
                    endSeconds = decodeEnd,
                    abort = { coroutineJob?.isActive == false },
                    seekPreviousSync = true,
                ) ?: run {
                    currentCoroutineContext().ensureActive()
                    throw IOException("音源の一部をデコードできませんでした。")
                }
                val separated = tracker.separate(
                    decoded.first.left,
                    decoded.first.right,
                    decoded.first.sampleRate,
                ) ?: throw IOException("ボーカルモデルの実行に失敗しました。モデル設定を確認してください。")

                val coreStartSample = (coreStart * SAMPLE_RATE).roundToLong()
                val coreEndSample = if (coreEnd >= duration) totalSamples else (coreEnd * SAMPLE_RATE).roundToLong()
                val desiredCount = (coreEndSample - coreStartSample).coerceAtLeast(0L).toInt()
                val sourceOffset = ((coreStart - decoded.second) * SAMPLE_RATE).roundToLong().coerceAtLeast(0L)
                    .coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
                val availableCount = (separated.vocalsLeft.size - sourceOffset).coerceAtLeast(0)
                if (availableCount < desiredCount && coreEnd < duration - 0.1) {
                    throw IOException("分離結果の長さが音源と一致しません。")
                }
                val count = minOf(desiredCount, availableCount)
                if (count > 0) {
                    vocals.writeStereo(
                        separated.vocalsLeft, separated.vocalsRight, sourceOffset, count,
                    )
                    accompaniment.writeStereo(
                        separated.accompanimentLeft, separated.accompanimentRight, sourceOffset, count,
                    )
                }
                val missing = desiredCount - count
                if (missing > 0) {
                    vocals.writeSilence(missing)
                    accompaniment.writeSilence(missing)
                }
                writtenSamples += desiredCount
                coreStart = coreEnd
                withContext(Dispatchers.Main.immediate) {
                    onProgress((writtenSamples.toFloat() / totalSamples.coerceAtLeast(1L)).coerceIn(0f, 1f))
                }
            }

            check(writtenSamples == totalSamples) { "分離した音声の長さが一致しません。" }
            writers.forEach(StemWavWriter::finish)
            writers.forEach(StemWavWriter::publish)
            succeeded = true
            writers.map(StemWavWriter::uri)
        } finally {
            tracker.release()
            source.close()
            modelAccess.close()
            if (!succeeded) writers.forEach(StemWavWriter::discard)
        }
    }

    private fun formatMb(bytes: Long): Long = (bytes / (1024.0 * 1024.0)).roundToLong()

    private class StemWavWriter private constructor(
        private val context: Context,
        val uri: Uri,
        private val output: OutputStream,
        private val localFile: File?,
        private val durationMs: Long,
    ) {
        private var closed = false
        private val pcmBuffer = ByteArray(32 * 1024)

        fun writeStereo(left: FloatArray, right: FloatArray, offset: Int, count: Int) {
            require(offset >= 0 && count >= 0 && offset + count <= left.size && offset + count <= right.size)
            var written = 0
            while (written < count) {
                val frames = minOf(count - written, pcmBuffer.size / 4)
                var byteOffset = 0
                for (index in 0 until frames) {
                    val sampleIndex = offset + written + index
                    val l = toPcm16(left[sampleIndex])
                    val r = toPcm16(right[sampleIndex])
                    pcmBuffer[byteOffset++] = l.toByte()
                    pcmBuffer[byteOffset++] = (l ushr 8).toByte()
                    pcmBuffer[byteOffset++] = r.toByte()
                    pcmBuffer[byteOffset++] = (r ushr 8).toByte()
                }
                output.write(pcmBuffer, 0, byteOffset)
                written += frames
            }
        }

        fun writeSilence(frames: Int) {
            val silence = ByteArray(minOf(frames.toLong() * 4, pcmBuffer.size.toLong()).toInt())
            var remaining = frames
            while (remaining > 0) {
                val count = minOf(remaining, silence.size / 4)
                output.write(silence, 0, count * 4)
                remaining -= count
            }
        }

        fun finish() {
            if (closed) return
            output.flush()
            output.close()
            closed = true
        }

        fun publish() {
            finish()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val updated = context.contentResolver.update(
                    uri,
                    ContentValues().apply {
                        put(MediaStore.MediaColumns.IS_PENDING, 0)
                        put(MediaStore.Audio.AudioColumns.DURATION, durationMs)
                    },
                    null,
                    null,
                )
                if (updated <= 0) throw IOException("分離した音源をライブラリへ登録できませんでした。")
            } else {
                localFile?.let { file ->
                    MediaScannerConnection.scanFile(context, arrayOf(file.absolutePath), arrayOf("audio/wav"), null)
                }
            }
        }

        fun discard() {
            if (!closed) runCatching { output.close() }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                runCatching { context.contentResolver.delete(uri, null, null) }
            } else {
                runCatching { localFile?.delete() }
            }
        }

        private fun toPcm16(value: Float): Int =
            (value.coerceIn(-1f, 1f) * if (value < 0f) 32768f else 32767f).toInt().coerceIn(-32768, 32767)

        companion object {
            fun create(
                context: Context,
                displayName: String,
                title: String,
                durationSeconds: Double,
                totalSamples: Long,
            ): StemWavWriter {
                val safeDisplayName = displayName
                    .replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_")
                    .take(180)
                    .ifBlank { "Separated audio.wav" }
                val dataBytes = totalSamples * 4L
                val header = wavHeader(dataBytes)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = ContentValues().apply {
                        put(MediaStore.MediaColumns.DISPLAY_NAME, safeDisplayName)
                        put(MediaStore.MediaColumns.MIME_TYPE, "audio/wav")
                        put(MediaStore.MediaColumns.RELATIVE_PATH, "Music/MusicBeat/Stems")
                        put(MediaStore.MediaColumns.IS_PENDING, 1)
                        put(MediaStore.Audio.AudioColumns.TITLE, title.take(200))
                        put(MediaStore.Audio.AudioColumns.DURATION, (durationSeconds * 1000.0).roundToLong())
                        put(MediaStore.Audio.AudioColumns.IS_MUSIC, 1)
                    }
                    val uri = context.contentResolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
                        ?: throw IOException("保存先にファイルを作れませんでした。")
                    val output = try {
                        context.contentResolver.openOutputStream(uri, "w")
                            ?: throw IOException("保存先を開けませんでした。")
                    } catch (failure: Throwable) {
                        runCatching { context.contentResolver.delete(uri, null, null) }
                        throw failure
                    }
                    return StemWavWriter(context, uri, BufferedOutputStream(output), null, (durationSeconds * 1000.0).roundToLong())
                        .also { writer ->
                            try {
                                writer.output.write(header)
                            } catch (failure: Throwable) {
                                writer.discard()
                                throw failure
                            }
                        }
                }

                val directory = File(
                    context.getExternalFilesDir(Environment.DIRECTORY_MUSIC) ?: context.filesDir,
                    "MusicBeat/Stems",
                )
                if (!directory.exists() && !directory.mkdirs()) throw IOException("分離音源の保存先を作れませんでした。")
                val baseName = safeDisplayName.removeSuffix(".wav")
                var suffix = 1
                var file: File? = null
                while (file == null) {
                    val candidateName = if (suffix == 1) safeDisplayName else "$baseName ($suffix).wav"
                    val candidate = File(directory, candidateName)
                    if (candidate.createNewFile()) {
                        file = candidate
                    } else {
                        if (!candidate.exists()) throw IOException("分離音源のファイルを作れませんでした。")
                        suffix++
                    }
                }
                val outputFile = file ?: throw IOException("分離音源のファイルを作れませんでした。")
                val output = try {
                    BufferedOutputStream(FileOutputStream(outputFile, false))
                } catch (failure: Throwable) {
                    runCatching { outputFile.delete() }
                    throw failure
                }
                return StemWavWriter(context, Uri.fromFile(outputFile), output, outputFile, (durationSeconds * 1000.0).roundToLong())
                    .also { writer ->
                        try {
                            writer.output.write(header)
                        } catch (failure: Throwable) {
                            writer.discard()
                            throw failure
                        }
                    }
            }

            private fun wavHeader(dataBytes: Long): ByteArray {
                val output = ByteArray(44)
                fun putAscii(offset: Int, text: String) {
                    text.toByteArray(Charsets.US_ASCII).copyInto(output, offset)
                }
                fun putU16(offset: Int, value: Int) {
                    output[offset] = value.toByte()
                    output[offset + 1] = (value ushr 8).toByte()
                }
                fun putU32(offset: Int, value: Long) {
                    for (index in 0..3) output[offset + index] = (value ushr (8 * index)).toByte()
                }
                putAscii(0, "RIFF")
                putU32(4, dataBytes + 36)
                putAscii(8, "WAVEfmt ")
                putU32(16, 16)
                putU16(20, 1)
                putU16(22, 2)
                putU32(24, SAMPLE_RATE.toLong())
                putU32(28, SAMPLE_RATE.toLong() * 4)
                putU16(32, 4)
                putU16(34, 16)
                putAscii(36, "data")
                putU32(40, dataBytes)
                return output
            }
        }
    }
}
