package com.music.bitchord.data.model

import android.content.Context
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.system.Os
import android.system.OsConstants
import java.io.Closeable
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest

/** A model whose descriptor remains open for as long as its native/ONNX session uses it. */
class ModelFileAccess private constructor(
    val path: String,
    val identity: String,
    val sizeBytes: Long,
    private val descriptor: ParcelFileDescriptor?,
) : Closeable {
    override fun close() {
        runCatching { descriptor?.close() }
    }

    internal fun readPrefix(byteCount: Int): ByteArray {
        val result = ByteArray(byteCount)
        val read = if (descriptor != null) {
            Os.pread(descriptor.fileDescriptor, result, 0, byteCount, 0L)
        } else {
            FileInputStream(path).use { it.read(result) }
        }
        return result.copyOf(read.coerceAtLeast(0))
    }

    internal fun sha256(): String {
        val digest = MessageDigest.getInstance("SHA-256")
        if (descriptor == null) {
            FileInputStream(path).use { input ->
                val buffer = ByteArray(256 * 1024)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    digest.update(buffer, 0, count)
                }
            }
        } else {
            val buffer = ByteArray(256 * 1024)
            var offset = 0L
            while (offset < sizeBytes) {
                val count = Os.pread(
                    descriptor.fileDescriptor,
                    buffer,
                    0,
                    minOf(buffer.size.toLong(), sizeBytes - offset).toInt(),
                    offset,
                )
                if (count <= 0) error("モデルファイルを最後まで読み取れません。")
                digest.update(buffer, 0, count)
                offset += count
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    companion object {
        internal fun open(context: Context, model: ModelSource, managedFile: File): ModelFileAccess {
            val selected = ModelSelectionStore.uri(context, model)
            if (selected.isNullOrBlank()) {
                require(managedFile.isFile && managedFile.length() > 0L) { "モデルファイルがありません。" }
                return ModelFileAccess(managedFile.absolutePath, managedFile.absolutePath, managedFile.length(), null)
            }
            return openUri(context, Uri.parse(selected))
        }

        internal fun openUri(context: Context, uri: Uri): ModelFileAccess {
            val fd = context.contentResolver.openFileDescriptor(uri, "r")
                ?: error("選択したモデルファイルを開けません。もう一度選択してください。")
            try {
                require(fd.statSize > 0L) { "ファイルサイズを取得できません。端末内に保存したモデルを選んでください。" }
                // ONNX Runtime and llama.cpp need random access. Reject cloud pipes instead of
                // copying a multi-gigabyte model into app storage behind the user's back.
                Os.lseek(fd.fileDescriptor, 0L, OsConstants.SEEK_SET)
                return ModelFileAccess("/proc/self/fd/${fd.fd}", uri.toString(), fd.statSize, fd)
            } catch (failure: Exception) {
                fd.close()
                throw failure
            }
        }
    }
}

/** Persisted Storage Access Framework selections, isolated from general app settings. */
internal object ModelSelectionStore {
    private const val PREFS = "selected_external_models"

    fun uri(context: Context, model: ModelSource): String? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(model.preferenceKey, null)

    fun select(context: Context, model: ModelSource, uri: String) {
        val old = uri(context, model)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(model.preferenceKey, uri).apply()
        if (!old.isNullOrBlank() && old != uri) {
            runCatching {
                context.contentResolver.releasePersistableUriPermission(Uri.parse(old), android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
    }

    fun useManaged(context: Context, model: ModelSource) {
        val old = uri(context, model)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(model.preferenceKey).apply()
        if (!old.isNullOrBlank()) {
            runCatching {
                context.contentResolver.releasePersistableUriPermission(Uri.parse(old), android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
    }
}

internal enum class ModelSource(val preferenceKey: String) {
    AUTOMIX_BEAT("automix_beat_uri"),
    AUTOMIX_VOCALS("automix_vocals_uri"),
    CTC_ALIGNER("ctc_aligner_uri"),
    PLAMO_TRANSLATION("plamo_translation_uri"),
}
