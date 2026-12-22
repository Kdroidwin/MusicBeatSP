package com.music.bitchord.feature.localmusic.domain.model

import kotlinx.serialization.Serializable

/**
 * User-created offline local music playlist.
 *
 * @property id Unique playlist identifier
 * @property name User-assigned playlist title
 * @property createdAt Timestamp of creation in epoch millis
 * @property songIds Ordered list of track identifiers (localUri or videoId)
 * @property coverUrl Optional artwork URL derived from constituent tracks
 */
@Serializable
data class LocalPlaylist(
    val id: String,
    val name: String,
    val createdAt: Long = System.currentTimeMillis(),
    val songIds: List<String> = emptyList(),
    val coverUrl: String? = null,
    /** Optional user-selected image; [coverUrl] remains the automatic track artwork fallback. */
    val customCoverUrl: String? = null,
    /** Optional user-selected wordmark shown in place of the playlist title. */
    val customLogoUrl: String? = null,
    /** Imported display tags for playable URIs that are not present in MediaStore. */
    val songMetadata: Map<String, LocalPlaylistSongMetadata> = emptyMap(),
    /** Explicit tag edits; separate from import snapshots so old cached tags never override fresh MediaStore data. */
    val editedSongMetadata: Map<String, LocalPlaylistSongMetadata> = emptyMap(),
    /** When present, membership is computed from rules instead of [songIds]. */
    val smartDefinition: SmartPlaylistDefinition? = null,
    /** Stable identity shared by M3U sync peers; null until automatic M3U sync is enabled. */
    val m3uSyncId: String? = null,
)

@Serializable
data class LocalPlaylistSongMetadata(
    val title: String,
    val artist: String = "",
    /** Artwork for remote songs that are not part of the device library. */
    val thumbnailUrl: String? = null,
    val albumName: String? = null,
    val artistId: String? = null,
    val albumId: String? = null,
    val durationText: String? = null,
    val isVideo: Boolean = false,
    val isVideoOrigin: Boolean = isVideo,
    /** Stable path hint used to refresh a local playlist row after MediaStore reindexes its URI. */
    val localPath: String? = null,
    /** MediaStore directory for local rows when scoped storage hides the filesystem path. */
    val localFolderPath: String? = null,
    val albumArtist: String? = null,
)
