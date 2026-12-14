package com.music.bitchord.playback.smart

import android.content.Context
import com.music.bitchord.data.Http
import com.music.bitchord.data.model.ModelSource
import com.music.bitchord.data.model.ModelSelectionStore
import com.music.bitchord.data.model.ModelFileAccess
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.job
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

/** Optional Beat This!/Open-Unmix weights. Kept outside app assets so neither APK bundles them. */
internal object AutomixModelStore {
    enum class Model(
        val source: ModelSource,
        val fileName: String,
        val expectedBytes: Long,
        val sha256: String,
    ) {
        BEAT(ModelSource.AUTOMIX_BEAT, "beat_this_int8.onnx", 4_533_252L, "9dc29f1fcd713d18f48a2755109fce01429ba6d1639607af8ae5c7449b47070f"),
        VOCALS(ModelSource.AUTOMIX_VOCALS, "vocals_umxhq_int8.onnx", 9_054_206L, "a2be987b55a29bc149d3a6ae99b08175d81f85ee292a8ea21f96c3a473bc94cb"),
    }

    private const val BASE_URL = "https://raw.githubusercontent.com/Kdroidwin/MusicBeatSP/main/model-assets/automix/"
    private val locks = Model.entries.associateWith { Mutex() }
    private val activeCalls = ConcurrentHashMap<Model, okhttp3.Call>()

    fun managedFile(context: Context, model: Model): File =
        File(File(context.filesDir, "models/automix"), model.fileName)

    fun directUrl(model: Model): String = "$BASE_URL${model.fileName}"

    fun isManagedModelReady(context: Context, model: Model): Boolean {
        val file = managedFile(context, model)
        return file.isFile && file.length() == model.expectedBytes && runCatching { digest(file) == model.sha256 }.getOrDefault(false)
    }

    fun hasExternalModel(context: Context, model: Model): Boolean =
        !ModelSelectionStore.uri(context, model.source).isNullOrBlank()

    /** Recreate the ONNX session when the user changes which model file is selected. */
    fun identity(context: Context, model: Model): String {
        val selected = ModelSelectionStore.uri(context, model.source)
        if (!selected.isNullOrBlank()) return "external:$selected"
        val file = managedFile(context, model)
        return "managed:${file.absolutePath}:${file.length()}:${file.lastModified()}"
    }

    /** Keeps an external SAF descriptor alive for the lifetime of the ONNX session. */
    fun openAccess(context: Context, model: Model): ModelFileAccess? {
        val selected = ModelSelectionStore.uri(context, model.source)
        return if (selected.isNullOrBlank()) null else ModelFileAccess.openUri(context, Uri.parse(selected))
    }

    fun canDownload(context: Context): Boolean =
        !context.packageName.endsWith(".nointernet") && !com.music.bitchord.data.settings.AppSettings.offlineMode.value

    suspend fun download(context: Context, model: Model, onProgress: (Long, Long) -> Unit) {
        locks.getValue(model).withLock {
            check(canDownload(context)) { "この版ではアプリ内ダウンロードできません。ブラウザからモデルを保存してください。" }
            withContext(Dispatchers.IO) {
                val destination = managedFile(context, model)
                destination.parentFile?.mkdirs()
                if (isManagedModelReady(context, model)) {
                    onProgress(model.expectedBytes, model.expectedBytes)
                    return@withContext
                }
                val part = File(destination.parentFile, destination.name + ".part")
                if (part.length() > model.expectedBytes) part.delete()
                var offset = part.length()
                val request = Request.Builder().url(directUrl(model)).apply {
                    header("Accept-Encoding", "identity")
                    if (offset > 0) header("Range", "bytes=$offset-")
                }.build()
                val client = Http.lyricsClient.newBuilder().readTimeout(0, java.util.concurrent.TimeUnit.MILLISECONDS)
                    .callTimeout(0, java.util.concurrent.TimeUnit.MILLISECONDS).build()
                val call = client.newCall(request)
                activeCalls[model] = call
                currentCoroutineContext().job.invokeOnCompletion { cause -> if (cause != null) call.cancel() }
                try {
                    call.execute().use { response ->
                        if (!response.isSuccessful || response.body == null) throw IOException("HTTP ${response.code}")
                        val append = offset > 0 && response.code == 206
                        if (append) {
                            val rangeStart = Regex("bytes (\\d+)-").find(response.header("Content-Range").orEmpty())
                                ?.groupValues?.getOrNull(1)?.toLongOrNull()
                            if (rangeStart != offset) throw IOException("ダウンロード再開位置が一致しません。")
                        } else {
                            offset = 0
                        }
                        var total = offset
                        response.body.byteStream().use { input ->
                                FileOutputStream(part, append).buffered().use { output ->
                                    val buffer = ByteArray(64 * 1024)
                                    while (true) {
                                        currentCoroutineContext().ensureActive()
                                        val count = input.read(buffer)
                                        if (count < 0) break
                                        output.write(buffer, 0, count)
                                        total += count
                                        if (total > model.expectedBytes) throw IOException("モデルサイズが想定より大きいです。")
                                        onProgress(total, model.expectedBytes)
                                    }
                            }
                        }
                    }
                } finally {
                    activeCalls.remove(model, call)
                }
                if (part.length() != model.expectedBytes || digest(part) != model.sha256) {
                    throw IOException("モデルのサイズまたはSHA-256が一致しません。途中ファイルは次回再開できます。")
                }
                if (destination.exists() && !destination.delete()) throw IOException("既存モデルを置き換えられません。")
                if (!part.renameTo(destination)) throw IOException("ダウンロード済みモデルを保存できません。")
                onProgress(model.expectedBytes, model.expectedBytes)
            }
        }
    }

    fun cancel(model: Model) { activeCalls[model]?.cancel() }

    private fun digest(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { input ->
            val buffer = ByteArray(256 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                md.update(buffer, 0, count)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }
}
