package com.music.bitchord.playback.smart

import android.content.Context
import com.music.bitchord.data.Http
import com.music.bitchord.data.ModelFileAccess
import com.music.bitchord.data.settings.AppSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest

internal object AutomixModelStore {
    enum class Model(
        val fileName: String,
        val relativePath: String,
        val bytes: Long,
        val sha256: String,
    ) {
        BEATS(
            "beat_this_int8.onnx",
            "model-assets/automix/beat_this_int8.onnx",
            4_533_252L,
            "9dc29f1fcd713d18f48a2755109fce01429ba6d1639607af8ae5c7449b47070f",
        ),
        VOCALS(
            "vocals_umxhq_int8.onnx",
            "model-assets/automix/vocals_umxhq_int8.onnx",
            9_054_206L,
            "a2be987b55a29bc149d3a6ae99b08175d81f85ee292a8ea21f96c3a473bc94cb",
        ),
    }

    fun file(context: Context, model: Model): File = File(context.filesDir, model.fileName)

    fun directUrl(model: Model): String =
        "https://raw.githubusercontent.com/Kdroidwin/MusicBeatSP/main/${model.relativePath}"

    fun hasModel(context: Context, model: Model): Boolean =
        file(context, model).let { it.isFile && it.length() == model.bytes && sha256(it) == model.sha256 }

    fun open(context: Context, model: Model, selectedUri: String?): ModelFileAccess =
        ModelFileAccess.open(context, selectedUri, file(context, model)).also { access ->
            require(access.sizeBytes == model.bytes) { "選択したAutomixモデルのサイズが対応形式と一致しません。" }
        }

    fun canDownload(context: Context): Boolean =
        !AppSettings.offlineMode.value && !context.packageName.endsWith(".nointernet")

    suspend fun download(context: Context, model: Model, progress: (Int) -> Unit) = withContext(Dispatchers.IO) {
        check(canDownload(context)) { "この配布版またはオフライン設定では、アプリ内ダウンロードを利用できません。ブラウザで取得してモデルファイルを選択してください。" }
        val destination = file(context, model)
        if (hasModel(context, model)) {
            progress(100)
            return@withContext
        }
        destination.parentFile?.mkdirs()
        val partial = File(destination.parentFile, "${destination.name}.part")
        partial.delete()
        val request = Request.Builder().url(directUrl(model)).get().build()
        val client = Http.lyricsClient.newBuilder().callTimeout(0, java.util.concurrent.TimeUnit.MILLISECONDS).build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("モデル取得に失敗しました（HTTP ${response.code}）。")
            val body = response.body ?: throw IOException("モデルの応答が空です。")
            BufferedInputStream(body.byteStream(), 64 * 1024).use { input ->
                val fileOutput = FileOutputStream(partial)
                BufferedOutputStream(fileOutput, 64 * 1024).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var copied = 0L
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val count = input.read(buffer)
                        if (count < 0) break
                        copied += count
                        if (copied > model.bytes) throw IOException("モデルのサイズが上限を超えました。")
                        output.write(buffer, 0, count)
                        progress((copied * 100L / model.bytes).toInt().coerceIn(0, 99))
                    }
                    output.flush()
                    fileOutput.fd.sync()
                }
            }
        }
        if (partial.length() != model.bytes || sha256(partial) != model.sha256) {
            partial.delete()
            throw IOException("モデルのサイズまたはSHA-256検証に失敗しました。")
        }
        if (destination.exists() && !destination.delete()) throw IOException("既存モデルを置き換えられませんでした。")
        if (!partial.renameTo(destination)) throw IOException("モデルを保存できませんでした。")
        progress(100)
    }

    private fun sha256(file: File): String = runCatching {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered(64 * 1024).use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        digest.digest().joinToString("") { "%02x".format(it) }
    }.getOrDefault("")
}
