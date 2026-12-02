package com.music.bitchord.feature.localmusic.data

import android.content.Context
import com.music.bitchord.data.model.Song
import com.music.bitchord.feature.localmusic.domain.model.LocalPlaylist
import com.music.bitchord.feature.localmusic.domain.model.LocalPlaylistSongMetadata
import com.music.bitchord.feature.localmusic.domain.model.SmartPlaylistDefinition
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

/**
 * Manages persistence and state for user-created offline local music playlists.
 */
object LocalPlaylistStore {

    private const val FILE_NAME = "local_playlists.json"
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }
    private val serializer = ListSerializer(LocalPlaylist.serializer())
    private val scope = CoroutineScope(Dispatchers.IO)
    private val persistMutex = Mutex()

    private lateinit var storageFile: File
    private val _playlists = MutableStateFlow<List<LocalPlaylist>>(emptyList())
    val playlists: StateFlow<List<LocalPlaylist>> = _playlists.asStateFlow()

    fun init(context: Context) {
        storageFile = File(context.filesDir, FILE_NAME)
        load()
    }

    private fun load() {
        if (!storageFile.exists()) {
            _playlists.value = emptyList()
            return
        }
        _playlists.value = runCatching {
            val content = storageFile.readText()
            json.decodeFromString(serializer, content)
        }.getOrDefault(emptyList())
    }

    private fun persist() {
        scope.launch {
            persistMutex.withLock {
                runCatching {
                    val encoded = json.encodeToString(serializer, _playlists.value)
                    storageFile.writeText(encoded)
                }
            }
        }
    }

    fun createPlaylist(
        name: String,
        songIds: List<String> = emptyList(),
        songMetadata: Map<String, LocalPlaylistSongMetadata> = emptyMap(),
        coverUrl: String? = null,
        smartDefinition: SmartPlaylistDefinition? = null,
    ): LocalPlaylist {
        val trimmed = name.trim().ifBlank { "New Playlist" }
        val newPlaylist = LocalPlaylist(
            id = UUID.randomUUID().toString(),
            name = trimmed,
            createdAt = System.currentTimeMillis(),
            songIds = songIds.filter(String::isNotBlank).distinct(),
            coverUrl = coverUrl,
            songMetadata = songMetadata.filterKeys { it in songIds },
            smartDefinition = smartDefinition,
        )
        _playlists.value = _playlists.value + newPlaylist
        persist()
        return newPlaylist
    }

    fun createSmartPlaylist(name: String, definition: SmartPlaylistDefinition): LocalPlaylist =
        createPlaylist(name = name, smartDefinition = definition)

    fun updateSmartPlaylist(id: String, name: String, definition: SmartPlaylistDefinition) {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return
        _playlists.value = _playlists.value.map { playlist ->
            if (playlist.id == id && playlist.smartDefinition != null) {
                playlist.copy(name = trimmed, smartDefinition = definition)
            } else playlist
        }
        persist()
    }

    fun renamePlaylist(id: String, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isBlank()) return
        _playlists.value = _playlists.value.map { pl ->
            if (pl.id == id) pl.copy(name = trimmed) else pl
        }
        persist()
    }

    /** Stores a user-selected cover separately so clearing it restores automatic track art. */
    fun setPlaylistCover(id: String, coverUrl: String?) {
        val normalized = coverUrl?.trim()?.takeIf(String::isNotEmpty)
        var changed = false
        _playlists.value = _playlists.value.map { playlist ->
            if (playlist.id != id || playlist.customCoverUrl == normalized) return@map playlist
            changed = true
            playlist.copy(customCoverUrl = normalized)
        }
        if (changed) persist()
    }

    /** Stores a user-selected title logo separately from the playlist's cover artwork. */
    fun setPlaylistLogo(id: String, logoUrl: String?) {
        val normalized = logoUrl?.trim()?.takeIf(String::isNotEmpty)
        var changed = false
        _playlists.value = _playlists.value.map { playlist ->
            if (playlist.id != id || playlist.customLogoUrl == normalized) return@map playlist
            changed = true
            playlist.copy(customLogoUrl = normalized)
        }
        if (changed) persist()
    }

    fun deletePlaylist(id: String) {
        _playlists.value = _playlists.value.filterNot { it.id == id }
        persist()
    }

    /** Moves a playlist in the collection order without touching its track order. */
    fun movePlaylist(id: String, offset: Int) {
        val current = _playlists.value
        val reordered = PlaylistOrdering.move(current, id, offset)
        if (reordered === current || reordered == current) return
        _playlists.value = reordered
        persist()
    }

    /** Persists a playlist's track order without changing any track metadata. */
    fun setSongOrder(playlistId: String, orderedSongIds: List<String>) {
        var changed = false
        _playlists.value = _playlists.value.map { playlist ->
            if (playlist.id != playlistId || playlist.smartDefinition != null) return@map playlist
            val reordered = PlaylistOrdering.setSongOrder(playlist, orderedSongIds)
            if (reordered != playlist) changed = true
            reordered
        }
        if (changed) persist()
    }

    fun addSongToPlaylist(playlistId: String, songId: String, artworkUrl: String? = null) {
        var changed = false
        _playlists.value = _playlists.value.map { pl ->
            if (pl.id == playlistId && pl.smartDefinition == null) {
                val updatedIds = if (songId in pl.songIds) pl.songIds else pl.songIds + songId
                val updatedCover = pl.coverUrl ?: artworkUrl
                changed = updatedIds != pl.songIds || updatedCover != pl.coverUrl
                pl.copy(songIds = updatedIds, coverUrl = updatedCover)
            } else {
                pl
            }
        }
        if (changed) persist()
    }

    /** Adds a selected batch in one state update and persistence write. */
    fun addSongsToPlaylist(
        playlistId: String,
        songIds: List<String>,
        songMetadata: Map<String, LocalPlaylistSongMetadata> = emptyMap(),
        artworkUrl: String? = null,
    ): Int {
        val additions = songIds.filter(String::isNotBlank).distinct()
        var addedCount = 0
        _playlists.value = _playlists.value.map { playlist ->
            if (playlist.id != playlistId || playlist.smartDefinition != null) return@map playlist
            val existing = playlist.songIds.toHashSet()
            val newIds = additions.filterNot(existing::contains)
            addedCount = newIds.size
            playlist.copy(
                songIds = playlist.songIds + newIds,
                coverUrl = playlist.coverUrl ?: artworkUrl,
                songMetadata = playlist.songMetadata + songMetadata.filterKeys { it in newIds },
            )
        }
        if (addedCount > 0) persist()
        return addedCount
    }

    /**
     * Keeps playlist rows in sync with explicit tag edits, even while MediaStore
     * is still indexing the rewritten file. Match by persisted entry identity;
     * use a stored local path only as a secondary stable key, never by title.
     */
    fun updateEditedSongMetadata(
        entryIds: Set<String>,
        localPath: String?,
        metadata: LocalPlaylistSongMetadata,
    ): Int {
        val ids = entryIds.filter(String::isNotBlank).toSet()
        val path = normalizeLocalPath(localPath)
        if (ids.isEmpty() && path == null) return 0

        var updatedCount = 0
        _playlists.value = _playlists.value.map { playlist ->
            val matchingIds = playlist.songIds.filter { id ->
                id in ids || (path != null && normalizeLocalPath(
                    playlist.editedSongMetadata[id]?.localPath ?: playlist.songMetadata[id]?.localPath,
                ) == path)
            }
            if (matchingIds.isEmpty()) return@map playlist

            updatedCount += matchingIds.size
            val overrides = playlist.editedSongMetadata.toMutableMap()
            matchingIds.forEach { id ->
                val previous = overrides[id] ?: playlist.songMetadata[id]
                overrides[id] = metadata.copy(
                    thumbnailUrl = previous?.thumbnailUrl ?: metadata.thumbnailUrl,
                    artistId = previous?.artistId ?: metadata.artistId,
                    albumId = previous?.albumId ?: metadata.albumId,
                    durationText = previous?.durationText ?: metadata.durationText,
                    isVideo = previous?.isVideo ?: metadata.isVideo,
                    isVideoOrigin = previous?.isVideoOrigin ?: metadata.isVideoOrigin,
                    localPath = path ?: metadata.localPath,
                    localFolderPath = previous?.localFolderPath ?: metadata.localFolderPath,
                )
            }
            playlist.copy(editedSongMetadata = overrides)
        }
        if (updatedCount > 0) persist()
        return updatedCount
    }

    fun updateEditedSongMetadata(
        song: Song,
        title: String,
        artist: String,
        albumName: String,
        albumArtist: String,
    ): Int {
        val metadata = LocalPlaylistSongMetadata(
            title = title.trim().ifBlank { song.title },
            artist = artist.trim().ifBlank { "Unknown Artist" },
            thumbnailUrl = song.thumbnailUrl,
            albumName = albumName.trim().takeIf(String::isNotEmpty),
            artistId = song.artistId,
            albumId = song.albumId,
            durationText = song.durationText,
            isVideo = song.isVideo,
            isVideoOrigin = song.isVideoOrigin,
            localPath = song.localPath,
            localFolderPath = song.localFolderPath,
            albumArtist = albumArtist.trim().takeIf(String::isNotEmpty),
        )
        return updateEditedSongMetadata(
            entryIds = setOfNotNull(song.localUri, song.videoId),
            localPath = song.localPath,
            metadata = metadata,
        )
    }

    private fun normalizeLocalPath(path: String?): String? = path
        ?.replace('\\', '/')
        ?.trim()
        ?.trimEnd('/')
        ?.takeIf(String::isNotEmpty)

    fun removeSongFromPlaylist(playlistId: String, songId: String) {
        var changed = false
        _playlists.value = _playlists.value.map { pl ->
            if (pl.id == playlistId && pl.smartDefinition == null) {
                if (songId in pl.songIds) changed = true
                pl.copy(
                    songIds = pl.songIds - songId,
                    songMetadata = pl.songMetadata - songId,
                    editedSongMetadata = pl.editedSongMetadata - songId,
                )
            } else {
                pl
            }
        }
        if (changed) persist()
    }

    fun removeSongsFromPlaylist(playlistId: String, songIds: Set<String>) {
        if (songIds.isEmpty()) return
        var changed = false
        _playlists.value = _playlists.value.map { pl ->
            if (pl.id != playlistId || pl.smartDefinition != null) return@map pl
            val updatedIds = pl.songIds.filterNot(songIds::contains)
            if (updatedIds.size != pl.songIds.size) changed = true
            pl.copy(
                songIds = updatedIds,
                songMetadata = pl.songMetadata.filterKeys { it !in songIds },
                editedSongMetadata = pl.editedSongMetadata.filterKeys { it !in songIds },
            )
        }
        if (changed) persist()
    }

    fun getPlaylist(id: String): LocalPlaylist? {
        return _playlists.value.firstOrNull { it.id == id }
    }

    fun exportPlaylists(): List<LocalPlaylist> = _playlists.value

    fun importPlaylists(incoming: List<LocalPlaylist>) {
        _playlists.value = incoming
        persist()
    }
}
