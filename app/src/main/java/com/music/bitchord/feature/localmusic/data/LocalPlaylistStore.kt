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
    private const val SYNC_PREFS = "local_playlist_m3u_sync"
    private const val PENDING_DELETIONS = "pending_deletions"
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }
    private val serializer = ListSerializer(LocalPlaylist.serializer())
    private val scope = CoroutineScope(Dispatchers.IO)
    private val persistMutex = Mutex()

    private lateinit var storageFile: File
    private lateinit var syncPreferences: android.content.SharedPreferences
    private val _playlists = MutableStateFlow<List<LocalPlaylist>>(emptyList())
    val playlists: StateFlow<List<LocalPlaylist>> = _playlists.asStateFlow()

    fun init(context: Context) {
        storageFile = File(context.filesDir, FILE_NAME)
        syncPreferences = context.getSharedPreferences(SYNC_PREFS, Context.MODE_PRIVATE)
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
        val removed = _playlists.value.firstOrNull { it.id == id }
        removed?.m3uSyncId?.let(::recordM3uSyncDeletion)
        _playlists.value = _playlists.value.filterNot { it.id == id }
        persist()
    }

    private fun recordM3uSyncDeletion(syncId: String) {
        if (!::syncPreferences.isInitialized || !syncId.matches(Regex("[A-Za-z0-9_-]{1,64}"))) return
        val pending = syncPreferences.getStringSet(PENDING_DELETIONS, emptySet()).orEmpty().toMutableSet()
        pending += syncId
        syncPreferences.edit().putStringSet(PENDING_DELETIONS, pending).apply()
    }

    fun pendingM3uSyncDeletions(): Set<String> = if (::syncPreferences.isInitialized) {
        syncPreferences.getStringSet(PENDING_DELETIONS, emptySet()).orEmpty().toSet()
    } else emptySet()

    fun clearM3uSyncDeletion(syncId: String) {
        if (!::syncPreferences.isInitialized) return
        val pending = syncPreferences.getStringSet(PENDING_DELETIONS, emptySet()).orEmpty().toMutableSet()
        if (pending.remove(syncId)) syncPreferences.edit().putStringSet(PENDING_DELETIONS, pending).apply()
    }

    /** Removes a remotely deleted synced playlist without creating another deletion event. */
    fun removeSyncedPlaylist(syncId: String) {
        val next = _playlists.value.filterNot { it.m3uSyncId == syncId || it.id == syncId }
        if (next != _playlists.value) {
            _playlists.value = next
            persist()
        }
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

    /** Removes every persisted identity used by the same remote WebDAV row. */
    fun removeSongFromPlaylist(playlistId: String, song: Song) {
        removeSongsFromPlaylist(playlistId, playlistEntryIds(song))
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

    /** Batch form that also clears legacy WebDAV IDs alongside their stream URLs. */
    fun removeSongsFromPlaylist(playlistId: String, songs: Collection<Song>) {
        val entryIds = songs.flatMapTo(linkedSetOf(), ::playlistEntryIds)
        removeSongsFromPlaylist(playlistId, entryIds)
    }

    private fun playlistEntryIds(song: Song): Set<String> {
        val localUri = song.localUri?.takeIf(String::isNotBlank)
        val videoId = song.videoId.takeIf(String::isNotBlank)
        // RemoteSong stores a WebDAV URL in localUri, while older playlist
        // entries may have stored the corresponding "webdav:<URL>" video ID.
        // Remove both aliases so an old entry cannot reappear after reopening.
        if (videoId?.startsWith("webdav:") == true && localUri == videoId.removePrefix("webdav:")) {
            return setOf(localUri, videoId)
        }
        return setOfNotNull(localUri ?: videoId)
    }

    fun getPlaylist(id: String): LocalPlaylist? {
        return _playlists.value.firstOrNull { it.id == id }
    }

    fun exportPlaylists(): List<LocalPlaylist> = _playlists.value

    fun importPlaylists(incoming: List<LocalPlaylist>) {
        _playlists.value = incoming
        persist()
    }

    /** Assigns the portable M3U identity without changing a playlist's local identity. */
    fun setM3uSyncId(id: String, syncId: String) {
        val safeSyncId = syncId.takeIf { it.matches(Regex("[A-Za-z0-9_-]{1,64}")) } ?: return
        var changed = false
        _playlists.value = _playlists.value.map { playlist ->
            if (playlist.id != id || playlist.smartDefinition != null || playlist.m3uSyncId == safeSyncId) {
                playlist
            } else {
                changed = true
                playlist.copy(m3uSyncId = safeSyncId)
            }
        }
        if (changed) persist()
    }

    /** Merges an M3U snapshot by its portable ID while keeping local artwork preferences. */
    fun upsertSyncedPlaylist(
        syncId: String,
        name: String,
        songIds: List<String>,
        songMetadata: Map<String, LocalPlaylistSongMetadata>,
        coverUrl: String?,
    ): LocalPlaylist? {
        if (!syncId.matches(Regex("[A-Za-z0-9_-]{1,64}"))) return null
        val normalizedIds = songIds.filter(String::isNotBlank).distinct()
        val current = _playlists.value
        val existing = current.firstOrNull { it.m3uSyncId == syncId || it.id == syncId }
        if (existing?.smartDefinition != null) return null
        val normalizedName = name.trim().take(200).ifBlank { existing?.name ?: "Synced Playlist" }
        val incomingMetadata = songMetadata.filterKeys { it in normalizedIds }
        val normalizedMetadata = incomingMetadata.mapValues { (id, incoming) ->
            existing?.songMetadata?.get(id)?.let { previous ->
                previous.copy(
                    title = incoming.title,
                    artist = incoming.artist,
                    thumbnailUrl = incoming.thumbnailUrl ?: previous.thumbnailUrl,
                )
            } ?: incoming
        }
        val normalizedCover = coverUrl ?: existing?.coverUrl
        if (existing != null && existing.name == normalizedName && existing.songIds == normalizedIds &&
            existing.songMetadata == normalizedMetadata && existing.coverUrl == normalizedCover && existing.m3uSyncId == syncId
        ) return existing
        val updated = if (existing != null) {
            existing.copy(
                name = normalizedName,
                songIds = normalizedIds,
                songMetadata = normalizedMetadata,
                editedSongMetadata = existing.editedSongMetadata.filterKeys { it in normalizedIds },
                coverUrl = normalizedCover,
                m3uSyncId = syncId,
            )
        } else {
            LocalPlaylist(
                id = UUID.randomUUID().toString(),
                name = normalizedName,
                songIds = normalizedIds,
                songMetadata = normalizedMetadata,
                coverUrl = normalizedCover,
                m3uSyncId = syncId,
            )
        }
        _playlists.value = if (existing == null) current + updated else current.map { if (it.id == existing.id) updated else it }
        persist()
        return updated
    }
}
