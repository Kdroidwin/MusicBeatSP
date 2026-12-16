package com.music.bitchord.feature.localmusic.data

import android.content.Context
import android.net.Uri
import com.music.bitchord.data.LocalMediaRepository
import com.music.bitchord.data.model.Song
import com.music.bitchord.feature.localmusic.domain.model.LocalPlaylist
import com.music.bitchord.feature.localmusic.domain.model.LocalPlaylistSongMetadata
import com.music.bitchord.feature.localsongactions.data.LocalPlayStatsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class M3uArchiveExportSummary(
    val playlists: Int,
    val exportedTracks: Int,
    val skippedTracks: Int,
)

/** Writes every saved playlist and Favorites as local-reference M3U files in one ZIP. */
object M3uPlaylistArchiveExporter {
    suspend fun write(context: Context, target: Uri): M3uArchiveExportSummary = withContext(Dispatchers.IO) {
        val mediaStoreSongs = LocalMediaRepository.getLocalMusic(context)
        val downloadSongs = LocalMediaRepository.getDownloadedSongs(context)
        val favoriteSongs = LocalFavoritesStore.exportFavoriteSongs()
        val librarySongs = (mediaStoreSongs + downloadSongs)
            .distinctBy { it.localUri ?: it.localPath ?: it.videoId }
        val knownSongAliases = librarySongs.flatMap { song ->
            listOfNotNull(song.localUri, song.localPath, song.videoId)
        }.toSet()
        val savedFavoriteSongsNotInLibrary = favoriteSongs.values.filter { song ->
            listOfNotNull(song.localUri, song.localPath, song.videoId).none { it in knownSongAliases }
        }
        val songs = librarySongs + savedFavoriteSongsNotInLibrary
        val songByAlias = buildMap {
            songs.forEach { song ->
                song.localUri?.let { if (it !in this) put(it, song) }
                song.localPath?.let { if (it !in this) put(it, song) }
                if (song.videoId !in this) put(song.videoId, song)
            }
        }
        val playlists = LocalPlaylistStore.playlists.value.toList()
        val favoritesOrder = LocalFavoritesStore.favoriteOrder.value
        val favoriteIds = LocalFavoritesStore.favoriteIds.value
        val stats = LocalPlayStatsStore.snapshot(context)
        val output = context.contentResolver.openOutputStream(target, "wt")
            ?: error("Could not open the selected ZIP destination")

        var exportedTracks = 0
        var skippedTracks = 0
        ZipOutputStream(BufferedOutputStream(output)).use { zip ->
            playlists.forEach { playlist ->
                val resolved = resolvePlaylistSongs(playlist, songs, stats, favoriteIds)
                val materialized = materializeForM3u(playlist, resolved)
                val (text, summary) = M3uPlaylistExporter.render(materialized, songs)
                val entryName = "Playlists/${safeEntryName(playlist.name)}-${safeEntryName(playlist.id).take(12)}.m3u"
                zip.putNextEntry(ZipEntry(entryName))
                zip.write(text.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
                exportedTracks += summary.exported
                skippedTracks += summary.skipped + (playlist.songIds.size - resolved.size).coerceAtLeast(0)
            }

            val orderedFavorites = favoritesOrder.mapNotNull { id ->
                songByAlias[id] ?: favoriteSongs[id]
            }.distinctBy { it.localUri ?: it.localPath ?: it.videoId }
            val favoritesPlaylist = materializeForM3u(
                LocalPlaylist(id = "favorites", name = context.getString(com.music.bitchord.R.string.favorites)),
                orderedFavorites,
            )
            val (favoritesText, favoritesSummary) = M3uPlaylistExporter.render(favoritesPlaylist, songs)
            zip.putNextEntry(ZipEntry("Favorites.m3u"))
            zip.write(favoritesText.toByteArray(Charsets.UTF_8))
            zip.closeEntry()
            exportedTracks += favoritesSummary.exported
            skippedTracks += favoritesSummary.skipped + (favoritesOrder.size - orderedFavorites.size).coerceAtLeast(0)
        }
        M3uArchiveExportSummary(
            playlists = playlists.size,
            exportedTracks = exportedTracks,
            skippedTracks = skippedTracks,
        )
    }

    private fun materializeForM3u(playlist: LocalPlaylist, tracks: List<Song>): LocalPlaylist {
        val ids = tracks.map { it.localUri ?: it.videoId }
        val metadata = tracks.zip(ids).associate { (song, id) ->
            id to LocalPlaylistSongMetadata(
                title = song.title,
                artist = song.artist,
                albumName = song.albumName,
                localPath = song.localPath,
                localFolderPath = song.localFolderPath,
                albumArtist = song.albumArtist,
            )
        }
        return playlist.copy(
            songIds = ids,
            songMetadata = metadata,
            editedSongMetadata = emptyMap(),
            smartDefinition = null,
        )
    }

    private fun safeEntryName(name: String): String = name
        .replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_")
        .trim()
        .trim('.')
        .take(96)
        .ifBlank { "Playlist" }
}
