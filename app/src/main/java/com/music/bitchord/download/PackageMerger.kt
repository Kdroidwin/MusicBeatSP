package com.music.bitchord.download

import android.content.Context
import com.arthenica.ffmpegkit.FFmpegKit
import com.arthenica.ffmpegkit.FFmpegSession
import com.arthenica.ffmpegkit.ReturnCode
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.util.UUID
import kotlin.coroutines.resume

/** Downloads a temporary HLS/DASH package and remuxes its audio into one file. */
internal object PackageMerger {
    suspend fun write(
        context: Context,
        id: String,
        url: String,
        headers: Map<String, String>,
        dash: Boolean,
        extension: String,
        sink: OutputStream,
        onProgress: (written: Long, total: Long) -> Unit,
    ) = withContext(Dispatchers.IO) {
        val packageDir = File(context.cacheDir, "folder-export-${id.hashCode().toUInt().toString(16)}-${UUID.randomUUID()}")
        val output = File.createTempFile("merged-audio-", ".$extension", context.cacheDir)
        try {
            val playlist = if (dash) {
                OfflineDash.save(context, id, url, headers, onProgress, null, null, packageDir)
            } else {
                OfflineHls.save(context, id, url, headers, onProgress, null, null, packageDir)
            }
            val muxer = when (extension) {
                "m4a" -> "mp4"
                "aac" -> "adts"
                else -> extension
            }
            val arguments = arrayOf(
                "-y", "-nostdin",
                "-protocol_whitelist", "file,crypto,data",
                "-allowed_extensions", "ALL",
                "-i", File(requireNotNull(playlist.path)).absolutePath,
                "-map", "0:a:0", "-vn", "-c:a", "copy", "-f", muxer,
                output.absolutePath,
            )
            val session = execute(arguments)
            if (!ReturnCode.isSuccess(session.returnCode) || output.length() <= 0L) {
                throw IOException("Could not join the streaming audio into one file")
            }
            output.inputStream().buffered().use { input -> input.copyTo(sink, 128 * 1024) }
            sink.flush()
        } catch (error: LinkageError) {
            throw IOException("This device cannot join streaming audio into one file", error)
        } finally {
            output.delete()
            packageDir.deleteRecursively()
        }
    }

    private suspend fun execute(arguments: Array<String>): FFmpegSession =
        suspendCancellableCoroutine { continuation ->
            val session = FFmpegKit.executeWithArgumentsAsync(arguments) { finished ->
                if (continuation.isActive) continuation.resume(finished)
            }
            continuation.invokeOnCancellation { FFmpegKit.cancel(session.sessionId) }
        }
}
