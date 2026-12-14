package com.music.bitchord.data

import android.content.Context
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.system.Os
import android.system.OsConstants
import java.io.Closeable
import java.io.File

/** A seekable model path which keeps any SAF file descriptor alive while a native session uses it. */
internal class ModelFileAccess private constructor(
    val path: String,
    val identity: String,
    val sizeBytes: Long,
    private val descriptor: ParcelFileDescriptor?,
) : Closeable {
    override fun close() {
        descriptor?.close()
    }

    companion object {
        fun open(context: Context, selectedUri: String?, fallbackFile: File): ModelFileAccess {
            if (!selectedUri.isNullOrBlank()) {
                val uri = Uri.parse(selectedUri)
                val descriptor = context.contentResolver.openFileDescriptor(uri, "r")
                    ?: error("選択したモデルファイルを開けません。")
                try {
                    require(descriptor.statSize > 0L) { "モデルのサイズを読み取れません。端末内に保存したファイルを選んでください。" }
                    // ONNX Runtime and llama.cpp require random access. SAF cloud pipes cannot
                    // satisfy that contract; reject them instead of silently copying a >1 GB file.
                    Os.lseek(descriptor.fileDescriptor, 0L, OsConstants.SEEK_SET)
                    return ModelFileAccess(
                        path = "/proc/self/fd/${descriptor.fd}",
                        identity = uri.toString(),
                        sizeBytes = descriptor.statSize,
                        descriptor = descriptor,
                    )
                } catch (failure: Exception) {
                    descriptor.close()
                    throw failure
                }
            }

            require(fallbackFile.isFile && fallbackFile.length() > 0L) { "モデルファイルがありません。" }
            return ModelFileAccess(
                path = fallbackFile.absolutePath,
                identity = fallbackFile.absolutePath,
                sizeBytes = fallbackFile.length(),
                descriptor = null,
            )
        }
    }
}
