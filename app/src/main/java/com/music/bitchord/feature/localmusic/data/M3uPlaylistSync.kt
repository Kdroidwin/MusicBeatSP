package com.music.bitchord.feature.localmusic.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.documentfile.provider.DocumentFile
import com.music.bitchord.data.LocalMediaRepository
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.durationMillis
import com.music.bitchord.data.stats.PeriodicBackupStore
import com.music.bitchord.feature.localmusic.domain.model.LocalPlaylist
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.OutputStreamWriter
import java.nio.charset.StandardCharsets

data class M3uSyncSummary(
    val importedPlaylists: Int,
    val exportedPlaylists: Int,
    val blockedPlaylists: Int,
)

/** M3U snapshots shared through a folder synchronized by Syncthing or another folder-sync tool. */
object M3uPlaylistSync {
    private const val APP_DIRECTORY = "MusicBeatSP-Playlists"
    private const val MAX_SYNC_ID_LENGTH = 64
    private const val FAVORITES_SYNC_ID = "musicbeatsp-favorites"

    suspend fun sync(context: Context, selectedTree: Uri): M3uSyncSummary = withContext(Dispatchers.IO) {
        val selected = DocumentFile.fromTreeUri(context, selectedTree)
            ?: error("The selected Syncthing folder is unavailable")
        require(selected.isDirectory && selected.canRead() && selected.canWrite()) {
            "The selected Syncthing folder must be readable and writable"
        }
        val existingRoot = selected.findFile(APP_DIRECTORY)
        val root = when {
            existingRoot?.isDirectory == true -> existingRoot
            existingRoot != null -> error("The MusicBeatSP playlist path is not a folder")
            else -> selected.createDirectory(APP_DIRECTORY)
                ?: error("Could not create the MusicBeatSP playlist folder")
        }

        val mediaStoreSongs = LocalMediaRepository.getLocalMusic(context)
        val downloadSongs = LocalMediaRepository.getDownloadedSongs(context)
        val songs = (mediaStoreSongs + downloadSongs).distinctBy { it.localUri ?: it.localPath ?: it.videoId }
        val songAliases = songs.flatMap { song -> listOfNotNull(song.localUri, song.localPath, song.videoId) }.toSet()
        var imported = 0
        val blockedSyncIds = mutableSetOf<String>()
        val knownSyncIds = PeriodicBackupStore.load(context).m3uSyncKnownIds
        val tombstonedSyncIds = root.listFiles().mapNotNull { parseDeletionName(it.name.orEmpty()) }.toMutableSet()
        tombstonedSyncIds.forEach { syncId ->
            LocalPlaylistStore.removeSyncedPlaylist(syncId)
            deleteM3uFiles(root, syncId)
        }

        LocalPlaylistStore.pendingM3uSyncDeletions().forEach { syncId ->
            writeDeletionMarker(context, root, syncId)
            deleteM3uFiles(root, syncId)
            tombstonedSyncIds += syncId
            LocalPlaylistStore.clearM3uSyncDeletion(syncId)
        }

        val currentSyncIds = LocalPlaylistStore.playlists.value
            .filter { it.smartDefinition == null }
            .mapTo(mutableSetOf()) { it.m3uSyncId ?: it.id }
        val sharedSyncIds = root.listFiles().mapNotNull { parseSyncName(it.name.orEmpty())?.syncId }.toSet()
        knownSyncIds
            .filter { it != FAVORITES_SYNC_ID && it in sharedSyncIds && it !in currentSyncIds && it !in tombstonedSyncIds }
            .forEach { syncId ->
                writeDeletionMarker(context, root, syncId)
                deleteM3uFiles(root, syncId)
                tombstonedSyncIds += syncId
            }

        val sharedFiles = root.listFiles()
            .filter { it.isFile && it.name.orEmpty().endsWith(".m3u", ignoreCase = true) }
            .sortedWith(compareBy<DocumentFile> { it.lastModified() }.thenBy { it.name.orEmpty() })
        for (file in sharedFiles) {
            val parsedName = parseSyncName(file.name.orEmpty()) ?: continue
            if (parsedName.syncId in tombstonedSyncIds) continue
            val prepared = try {
                M3uPlaylistImporter.prepare(context, file.uri, songs)
            } catch (error: M3uImportException) {
                if (error.reason != M3uImportFailure.NO_ENTRIES) continue
                null
            } catch (_: Exception) {
                continue
            }
            val incomingIds = prepared?.tracks.orEmpty().map(M3uImportTrack::id).distinct()
            if ((prepared?.skippedCount ?: 0) > 0) blockedSyncIds += parsedName.syncId
            if (parsedName.syncId == FAVORITES_SYNC_ID) {
                val currentFavoriteOrder = LocalFavoritesStore.favoriteOrder.value
                val preserveIds = currentFavoriteOrder.filter { it !in songAliases } +
                    if ((prepared?.skippedCount ?: 0) > 0) currentFavoriteOrder.filterNot { it in incomingIds } else emptyList()
                val mergedFavorites = (incomingIds + preserveIds).distinct()
                if (currentFavoriteOrder != mergedFavorites) {
                    LocalFavoritesStore.importFavorites(LinkedHashSet(mergedFavorites))
                    imported++
                }
                continue
            }
            val old = LocalPlaylistStore.playlists.value.firstOrNull {
                it.m3uSyncId == parsedName.syncId || it.id == parsedName.syncId
            }
            // M3U carries local files. Keep this device's online-only playlist rows intact.
            val preservedNonLocalIds = old?.songIds.orEmpty().filter { id ->
                id !in songAliases && old?.songMetadata?.get(id)?.localPath.isNullOrBlank()
            }
            val unresolvedExistingIds = if ((prepared?.skippedCount ?: 0) > 0) {
                old?.songIds.orEmpty().filterNot { it in incomingIds }
            } else emptyList()
            val preservedIds = (preservedNonLocalIds + unresolvedExistingIds).distinct()
            val mergedIds = (incomingIds + preservedIds).distinct()
            val metadata = old?.songMetadata.orEmpty().filterKeys { it in preservedIds } + prepared?.metadata.orEmpty()
            val name = parsedName.playlistName.ifBlank { prepared?.suggestedName.orEmpty() }
            val updated = LocalPlaylistStore.upsertSyncedPlaylist(
                syncId = parsedName.syncId,
                name = name,
                songIds = mergedIds,
                songMetadata = metadata,
                coverUrl = prepared?.artworkUrl,
            )
            if (updated != null && (old == null || old.name != updated.name || old.songIds != updated.songIds || old.songMetadata != updated.songMetadata)) {
                imported++
            }
        }

        val currentPlaylists = LocalPlaylistStore.playlists.value.toList()
            .filter { it.smartDefinition == null }
        var exported = 0
        for (playlist in currentPlaylists) {
            val syncId = playlist.m3uSyncId ?: playlist.id
            if (!syncId.matches(Regex("[A-Za-z0-9_-]{1,$MAX_SYNC_ID_LENGTH}"))) continue
            if (syncId in blockedSyncIds || syncId in tombstonedSyncIds) continue
            LocalPlaylistStore.setM3uSyncId(playlist.id, syncId)
            val portablePlaylist = playlist.copy(m3uSyncId = syncId)
            val targetName = "${safeName(playlist.name).take(80)}--$syncId.m3u"
            writeM3u(context, root, targetName, renderM3u(context, portablePlaylist, songs))
            root.listFiles()
                .filter { old -> old.isFile && old.name.orEmpty().endsWith("--$syncId.m3u", ignoreCase = true) && old.name != targetName }
                .forEach { it.delete() }
            exported++
        }
        val favorites = LocalFavoritesStore.favoriteOrder.value
        val favoritesPlaylist = LocalPlaylist(id = "favorites", name = "Favorites", songIds = favorites.toList())
        if (FAVORITES_SYNC_ID !in blockedSyncIds) {
            writeM3u(
                context,
                root,
                "Favorites--$FAVORITES_SYNC_ID.m3u",
                renderM3u(context, favoritesPlaylist, songs),
            )
            exported++
        }
        val finalLocalIds = LocalPlaylistStore.playlists.value
            .filter { it.smartDefinition == null }
            .map { it.m3uSyncId ?: it.id }
            .toSet()
        val finalSharedIds = root.listFiles().mapNotNull { parseSyncName(it.name.orEmpty())?.syncId }.toSet()
        PeriodicBackupStore.update(context) { config ->
            config.copy(m3uSyncKnownIds = config.m3uSyncKnownIds + finalLocalIds + finalSharedIds + tombstonedSyncIds)
        }
        M3uSyncSummary(imported, exported, blockedSyncIds.size)
    }

    private fun renderM3u(context: Context, playlist: LocalPlaylist, songs: List<Song>): String {
        val byId = songs.flatMap { song ->
            listOfNotNull(song.localUri, song.localPath, song.videoId).map { it to song }
        }.toMap()
        return buildString {
            appendLine("#EXTM3U")
            playlist.songIds.forEach { id ->
                val song = byId[id] ?: playlist.songMetadata[id]?.localPath?.let { path ->
                    songs.firstOrNull { it.localPath == path }
                } ?: return@forEach
                val reference = portableReference(context, song) ?: return@forEach
                val stored = playlist.editedSongMetadata[id] ?: playlist.songMetadata[id]
                val title = (stored?.title?.takeIf(String::isNotBlank) ?: song.title).replace('\n', ' ').replace('\r', ' ')
                val artist = (stored?.artist?.takeIf(String::isNotBlank) ?: song.artist).replace('\n', ' ').replace('\r', ' ')
                val display = if (artist.isBlank()) title else "$artist - $title"
                val duration = song.durationMillis().div(1_000L).takeIf { it > 0 } ?: -1L
                appendLine("#EXTINF:$duration,$display")
                appendLine(reference.replace('\n', ' ').replace('\r', ' '))
            }
        }
    }

    private fun portableReference(context: Context, song: Song): String? {
        song.localPath?.takeIf(String::isNotBlank)?.let { path -> return path.substringAfterLast('/').substringAfterLast('\\') }
        val uri = song.localUri?.let { runCatching { Uri.parse(it) }.getOrNull() } ?: return null
        if (uri.scheme == "file") return uri.lastPathSegment?.takeIf(String::isNotBlank)
        if (uri.scheme != "content") return null
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(cursor.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME)) else null
            }
        }.getOrNull()?.takeIf(String::isNotBlank)
    }

    private fun writeM3u(context: Context, root: DocumentFile, targetName: String, text: String) {
        val existing = root.findFile(targetName)
        val targetBytes = text.toByteArray(StandardCharsets.UTF_8)
        if (existing != null && existing.length() == targetBytes.size.toLong() && targetBytes.size <= 16 * 1024 * 1024) {
            val same = runCatching {
                context.contentResolver.openInputStream(existing.uri)?.use { input -> input.readBytes().contentEquals(targetBytes) }
            }.getOrDefault(false)
            if (same == true) return
        }
        val pendingName = ".$targetName.pending"
        root.findFile(pendingName)?.delete()
        val stage = root.createFile("audio/x-mpegurl", pendingName)
            ?: error("Could not stage playlist $targetName")
        try {
            val output = context.contentResolver.openOutputStream(stage.uri, "wt")
                ?: error("Could not open playlist $targetName")
            output.use { stream -> OutputStreamWriter(stream, StandardCharsets.UTF_8).use { it.write(text) } }

            val previousName = ".$targetName.previous"
            root.findFile(previousName)?.delete()
            val current = root.findFile(targetName)
            if (current != null && !current.renameTo(previousName)) {
                error("The selected folder cannot safely replace playlist files")
            }
            if (!stage.renameTo(targetName)) {
                current?.let { root.findFile(previousName)?.renameTo(targetName) }
                error("Could not finish writing playlist $targetName")
            }
            root.findFile(previousName)?.delete()
        } catch (error: Exception) {
            stage.takeIf { it.exists() && it.name.orEmpty().endsWith(".pending") }?.delete()
            throw error
        }
    }

    private data class ParsedSyncName(val playlistName: String, val syncId: String)

    private fun parseSyncName(rawName: String): ParsedSyncName? {
        val base = rawName.removeSuffixIgnoreCase(".m3u")
        val split = base.lastIndexOf("--")
        if (split <= 0 || split == base.lastIndex) return null
        val id = base.substring(split + 2)
        if (id.length > MAX_SYNC_ID_LENGTH || !id.matches(Regex("[A-Za-z0-9_-]+"))) return null
        return ParsedSyncName(base.substring(0, split).trim(), id)
    }

    private fun parseDeletionName(rawName: String): String? {
        val prefix = "Deleted--"
        val suffix = ".m3u.deleted"
        if (!rawName.startsWith(prefix, ignoreCase = true) || !rawName.endsWith(suffix, ignoreCase = true)) return null
        val syncId = rawName.substring(prefix.length, rawName.length - suffix.length)
        return syncId.takeIf { it.matches(Regex("[A-Za-z0-9_-]{1,$MAX_SYNC_ID_LENGTH}")) }
    }

    private fun deleteM3uFiles(root: DocumentFile, syncId: String) {
        root.listFiles()
            .filter { it.isFile && parseSyncName(it.name.orEmpty())?.syncId == syncId }
            .forEach { it.delete() }
    }

    private fun writeDeletionMarker(context: Context, root: DocumentFile, syncId: String) {
        if (!syncId.matches(Regex("[A-Za-z0-9_-]{1,$MAX_SYNC_ID_LENGTH}"))) return
        val name = "Deleted--$syncId.m3u.deleted"
        if (root.findFile(name) != null) return
        val stage = root.createFile("text/plain", ".$name.pending")
            ?: error("Could not stage a playlist deletion marker")
        try {
            val output = context.contentResolver.openOutputStream(stage.uri, "wt")
                ?: error("Could not write a playlist deletion marker")
            output.use { it.write("MusicBeatSP playlist deletion\n".toByteArray(StandardCharsets.UTF_8)) }
            if (!stage.renameTo(name)) error("Could not publish a playlist deletion marker")
        } catch (error: Exception) {
            stage.takeIf { it.exists() }?.delete()
            throw error
        }
    }

    private fun safeName(name: String): String = name
        .replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_")
        .trim().trim('.').ifBlank { "Playlist" }

    private fun String.removeSuffixIgnoreCase(suffix: String): String =
        if (endsWith(suffix, ignoreCase = true)) dropLast(suffix.length) else this
}
