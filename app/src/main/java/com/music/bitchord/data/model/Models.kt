package com.music.bitchord.data.model

import android.net.Uri
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.settings.FolderArtworkFallbackMode
import java.io.File
import java.security.MessageDigest
import kotlin.math.abs

/** A playable YouTube Music track. */
data class Song(
    val videoId: String,
    val title: String,
    val artist: String,
    val thumbnailUrl: String?,
    val durationText: String? = null,
    /** Browse ids lifted from the row, used by the long-press actions. */
    val artistId: String? = null,
    val albumId: String? = null,
    /** Names the album page header, which [albumId] alone can't. */
    val albumName: String? = null,
    /** A music-video upload rather than the catalogue track. */
    val isVideo: Boolean = false,
    /**
     * True for a video upload and for its manually selected catalogue match.
     * The latter remains video-origin so playback policies such as AutoMix do
     * not mistake a converted video for a normal music track.
     */
    val isVideoOrigin: Boolean = isVideo,
    /**
     * This track's identity *within one playlist*, which is not its [videoId]:
     * the same song added twice is two entries with two set-video-ids, and
     * removing one of them is only expressible in those terms. Present only on
     * rows parsed from a playlist page, which is the only place a removal can
     * be asked for from.
     */
    val setVideoId: String? = null,
    /**
     * Queued by AutoPlay or by a station's own mix rather than asked for — the
     * player groups these under the AutoPlay heading and keeps them at the
     * bottom of the queue, below anything the user picked.
     */
    val fromAutoplay: Boolean = false,
    /**
     * The seed title of an explicitly started radio queue. Every item in that
     * queue carries the same value, so the player can keep naming the station
     * across skips and queue edits without holding UI-only session state.
     */
    val radioName: String? = null,
    /**
     * Explicit content or file URI for local device tracks or downloaded audio.
     */
    val localUri: String? = null,
    /** A premium rendition marker recorded by BitChord for its Downloads list. */
    val downloadFormat: String? = null,
    /**
     * Real filesystem path backing [localUri], when MediaStore exposes one.
     * Lets playback swap a content:// row for a raw file:// path on formats
     * that need it — see [com.music.bitchord.playback.toMediaItem].
     */
    val localPath: String? = null,
    /** Filesystem directory used only for local folder browsing when DATA is unavailable. */
    val localFolderPath: String? = null,
    /** MediaStore timestamps used only to sort device and downloaded libraries. */
    val localDateAddedSeconds: Long? = null,
    val localDateModifiedSeconds: Long? = null,
    /** Album artist read from local audio tags; distinct from track artist. */
    val albumArtist: String? = null,
    /** MediaStore track number used to keep album order during artist shuffle. */
    val trackNumber: Int? = null,
    /** Start and end boundaries (milliseconds) for a track listed in a CUE sheet. */
    val localStartMs: Long? = null,
    val localEndMs: Long? = null,
    /**
     * What a non-YouTube source says it can serve this recording at, as one of
     * `LOSSLESS`, `HIGH` or `LOW` — null for every row that didn't come from
     * one.
     *
     * Carried on the row rather than discovered at stream time because it is
     * the only thing that distinguishes two catalogues holding the same track,
     * and the choice between them has to be made *before* either is asked for
     * a URL. Without it the picker was blind: a Deezer row and a 16-bit FLAC
     * row looked identical, the FLAC lost a tie-break on artist spelling, and
     * the track played as a 128kbps MP3.
     */
    val sourceQuality: String? = null,
    /** Explicit-content state from the catalogue; null when that source does not say. */
    val isExplicit: Boolean? = null,
    /** A one-item preview queue opened from another Android app. */
    val isExternalPreview: Boolean = false,
    /** True for a live Radiko stream, which has no seekable duration or source upgrade. */
    val isLiveRadio: Boolean = false,
    /** Ephemeral live HLS URL; the durable station identity remains [videoId]. */
    val radioStreamUrl: String? = null,
    /** Whether [radioStreamUrl] is an HLS playlist; direct streams are sniffed or use [radioStreamMimeType]. */
    val radioStreamIsHls: Boolean = true,
    /** Optional MIME type for a direct Internet Radio stream. */
    val radioStreamMimeType: String? = null,
    /** An on-demand HLS episode from Onsen; its signed URL must not be persisted in the queue. */
    val isOnsenAudio: Boolean = false,
    /** An RSS enclosure is a direct MP3/AAC/etc. URL, not HLS or a YouTube ID. */
    val isRssAudio: Boolean = false,
    /** Enclosure MIME type, retained so RSS downloads keep the correct file extension. */
    val radioAudioMimeType: String? = null,
    /** Local playlist context for optional playlist-specific playback settings. */
    val playbackPlaylistId: String? = null,
    /** Temporary generated/user-selected headphone burn-in track; excluded from library history. */
    val isHeadphoneBurnIn: Boolean = false,
    /** Optional local file tag values, loaded only when their library tab is opened. */
    val composer: String? = null,
    val releaseYear: Int? = null,
    val recordLabel: String? = null,
    /** Album page context for optional per-album playback settings. */
    val playbackAlbumId: String? = null,
)

/**
 * Sort album tracks by their indexed track number, keeping the incoming order
 * for duplicate or missing numbers. MediaStore's track value also encodes the
 * disc number, so comparing the full value keeps multi-disc albums in order.
 * A numbered filename is a fallback for files whose metadata has no track tag.
 * If neither source has an order, preserve the caller's order.
 */
fun List<Song>.sortedByAlbumTrackOrder(): List<Song> {
    if (size < 2) return this

    val ordered = mapIndexed { index, song ->
        Triple(index, song, song.albumTrackOrderKey())
    }
    if (ordered.none { it.third != null }) return this

    return ordered
        .sortedWith(
            compareBy<Triple<Int, Song, Long?>> { it.third ?: Long.MAX_VALUE }
                .thenBy { it.first },
        )
        .map { it.second }
}

private fun Song.albumTrackOrderKey(): Long? {
    trackNumber?.takeIf { it > 0 }?.let { rawTrack ->
        val encoded = rawTrack.toLong()
        val (disc, track) = when {
            // Older MediaStore versions used the high 16 bits for the disc.
            encoded >= 65_536L -> (encoded ushr 16) to (encoded and 0xFFFFL)
            // Current MediaStore values use 1xxx, 2xxx, ... for discs.
            encoded >= 1_000L -> (encoded / 1_000L) to (encoded % 1_000L)
            else -> 1L to encoded
        }
        return disc * 1_000_000_000_000L + track * 1_000_000L
    }

    val filename = localPath?.substringAfterLast('/')?.takeIf(String::isNotBlank)
        ?: localUri?.let(Uri::parse)
            ?.takeIf { it.scheme.equals("file", ignoreCase = true) }
            ?.lastPathSegment
            ?.takeIf(String::isNotBlank)
        ?: title
    val match = TRACK_NUMBER_PREFIX.find(filename) ?: return null
    val track = match.groupValues[1].toLongOrNull() ?: return null
    val secondNumber = match.groupValues.getOrNull(2)?.toLongOrNull()
    val disc = secondNumber?.let { track } ?: 1L
    val trackNumber = secondNumber ?: track
    return disc * 1_000_000_000_000L + trackNumber * 1_000_000L
}

private val TRACK_NUMBER_PREFIX = Regex("^\\s*(\\d+)(?:[-._ ](\\d+))?")

/**
 * Artwork at a given pixel size.
 *
 * YouTube serves every size from one URL via a `w<n>-h<n>` hint, so the size
 * an image is fetched at is the caller's to choose, and worth choosing in both
 * directions. Up: the size YouTube advertises is far short of what a
 * full-screen player draws, and the source images run to about 1400px, so
 * asking for more is free and sharper. Down: a row thumbnail left at the
 * advertised size costs an order of magnitude more bytes than the square it
 * fills — 84kB against 7.8kB, measured on the same cover.
 *
 * Video thumbnails carry no hint and are returned unchanged.
 */
fun Song.artworkAt(px: Int): String? {
    // File managers often hand us a provider URI such as
    // content://com.mixplorer.../document/123 with no audio path or filename
    // extension. It is still the source audio for an external preview, but the
    // artwork fetcher cannot infer that from the URI alone. Mark only the
    // artwork request; the playback URI itself remains untouched.
    val externalPreviewArtwork = if (isExternalPreview) {
        localUri?.let { raw -> runCatching { Uri.parse(raw) }.getOrNull() }
            ?.takeIf { it.scheme == "content" || it.scheme == "file" }
            ?.buildUpon()
            ?.appendQueryParameter(LOCAL_AUDIO_ARTWORK_PARAMETER, "1")
            ?.build()
            ?.toString()
    } else null
    // A local file is the only source that can distinguish its actual embedded
    // cover from MediaStore's folder-derived thumbnail. Use it for every backed
    // local song, even when MediaStore already supplied a thumbnail URI; that
    // URI can contain an unrelated picture from the same directory.
    val artworkSource = externalPreviewArtwork ?: if (
        !localUri.isNullOrBlank() || !localPath.isNullOrBlank()
    ) {
        localUri?.takeIf { it.isLocalAudioArtworkUri() }
            ?: localPath?.takeIf(String::isNotBlank)?.let { Uri.fromFile(File(it)).toString() }
            ?: thumbnailUrl
    } else {
        thumbnailUrl
    }
    val artwork = artworkSource.artworkAt(px) ?: return null
    val artworkUri = Uri.parse(artwork)
    // Include the requested size in the URI so a small library thumbnail
    // cannot satisfy (and blur) the player's full-size request from Coil's
    // memory cache.
    if ((localUri.isNullOrBlank() && localPath.isNullOrBlank()) ||
        artworkUri.scheme !in setOf("content", "file")
    ) {
        return artwork
    }

    val sizeParameter = LOCAL_ARTWORK_SIZE_PARAMETER
    val folderFallbackParameter = LOCAL_ARTWORK_FALLBACK_MODE_PARAMETER
    val folderFallbackMode = AppSettings.folderArtworkFallbackMode.value.persistedValue.toString()
    val sourcePolicyParameter = LOCAL_ARTWORK_SOURCE_POLICY_PARAMETER
    val modifiedParameter = LOCAL_ARTWORK_MODIFIED_PARAMETER
    val modifiedMarker = localDateModifiedSeconds
        ?.takeIf { artworkUri.scheme == "content" && it > 0 }
        ?.toString()
    if (artworkUri.getQueryParameter(sizeParameter) == px.toString() &&
        artworkUri.getQueryParameter(folderFallbackParameter) == folderFallbackMode &&
        artworkUri.getQueryParameter(sourcePolicyParameter) == LOCAL_ARTWORK_SOURCE_POLICY_VALUE &&
        artworkUri.getQueryParameter(modifiedParameter) == modifiedMarker
    ) return artwork
    val builder = artworkUri.buildUpon().clearQuery()
    artworkUri.queryParameterNames.forEach { key ->
        if (key != sizeParameter && key != folderFallbackParameter &&
            key != sourcePolicyParameter && key != modifiedParameter
        ) {
            artworkUri.getQueryParameters(key).forEach { value ->
                builder.appendQueryParameter(key, value)
            }
        }
    }
    // Carry MediaStore's modification marker in the artwork request identity.
    // Use an app-specific key so provider-owned query parameters remain intact.
    modifiedMarker?.let { builder.appendQueryParameter(modifiedParameter, it) }
    return builder
        .appendQueryParameter(sizeParameter, px.toString())
        .appendQueryParameter(folderFallbackParameter, folderFallbackMode)
        .appendQueryParameter(sourcePolicyParameter, LOCAL_ARTWORK_SOURCE_POLICY_VALUE)
        .build()
        .toString()
}

/**
 * A stable Coil disk-cache key for a song thumbnail. Online thumbnail URLs can
 * change or expire between launches even when the track is unchanged, so the
 * currently valid URL is not a reliable cache identity. Local artwork also
 * includes its file revision and folder-art policy so edited covers and
 * fallback-setting changes do not keep showing stale bytes.
 */
fun Song.artworkDiskCacheKey(px: Int, artworkModel: String?): String {
    val modelUri = artworkModel?.let { raw -> runCatching { Uri.parse(raw) }.getOrNull() }
    val localModel = modelUri?.scheme in setOf("content", "file") &&
        (!localUri.isNullOrBlank() || !localPath.isNullOrBlank())
    val identity = if (localModel) {
        listOf(
            "local",
            localUri.orEmpty(),
            localPath.orEmpty(),
            localDateModifiedSeconds?.toString().orEmpty(),
            AppSettings.folderArtworkFallbackMode.value.persistedValue.toString(),
        ).joinToString("|")
    } else {
        "track|${videoId.ifBlank { thumbnailUrl.orEmpty() }}|${isVideoOrigin}"
    }
    val digest = MessageDigest.getInstance("SHA-256")
        .digest(identity.toByteArray(Charsets.UTF_8))
        .joinToString("") { byte -> "%02x".format(byte) }
    return "song-artwork-v2:$digest:$px"
}

/**
 * Artwork source for player chrome and theme tinting. Prefer an available
 * network thumbnail here: a local download may no longer expose its embedded
 * cover through a provider URI, while the player and widgets can already show
 * the saved thumbnail as their fallback. The palette must follow that same
 * visible image instead of resolving to the generic near-black mesh swatches.
 */
fun Song.playerArtworkAt(px: Int): String? {
    val remoteThumbnail = thumbnailUrl?.takeIf { source ->
        runCatching { Uri.parse(source).scheme in setOf("http", "https") }.getOrDefault(false)
    }
    return remoteThumbnail?.artworkAt(px) ?: artworkAt(px)
}

/**
 * Artwork URI for Android media-session consumers. System surfaces may ask
 * MediaStore to create an audio thumbnail themselves and ignore the app's
 * folder-fallback policy. Unless folder images are explicitly allowed for all
 * folders, only a remote image URL is safe to hand to the system; the in-app
 * Coil path still extracts an embedded cover from the local audio file directly.
 */
fun Song.sessionArtworkAt(px: Int): String? {
    val videoUri = runCatching { Uri.parse(videoId) }.getOrNull()
    val localAudio = !localUri.isNullOrBlank() ||
        !localPath.isNullOrBlank() ||
        videoUri?.scheme == "content" ||
        videoUri?.scheme == "file" ||
        videoId.startsWith('/')
    if (localAudio && AppSettings.folderArtworkFallbackMode.value != FolderArtworkFallbackMode.ALWAYS) {
        val remoteThumbnail = thumbnailUrl?.let { source ->
            runCatching { Uri.parse(source) }.getOrNull()
                ?.takeIf { it.scheme == "http" || it.scheme == "https" }
                ?.toString()
        }
        return remoteThumbnail.artworkAt(px)
    }
    return artworkAt(px)
}

private fun String.isLocalAudioArtworkUri(): Boolean {
    val uri = runCatching { Uri.parse(this) }.getOrNull() ?: return false
    if (uri.scheme == "content" && uri.path.orEmpty().contains("/audio/")) return true
    if (uri.scheme != "file" && uri.scheme != "content") return false
    val extension = uri.lastPathSegment.orEmpty().substringAfterLast('.', "").lowercase()
    return extension in setOf("mp3", "m4a", "flac", "ogg", "opus", "aac", "webm", "wav", "3gp")
}

/** Appended to local audio artwork URIs to distinguish Coil cache sizes. */
internal const val LOCAL_ARTWORK_SIZE_PARAMETER = "bitchordArtworkPx"
/** Marks an image request whose content URI is known to be an audio file. */
internal const val LOCAL_AUDIO_ARTWORK_PARAMETER = "bitchordAudioArtwork"
/** Varies local artwork cache entries when the folder image fallback mode changes. */
internal const val LOCAL_ARTWORK_FALLBACK_MODE_PARAMETER = "bitchordFolderArtworkMode"
/** Invalidates Coil and system artwork caches when the local source order changes. */
internal const val LOCAL_ARTWORK_SOURCE_POLICY_PARAMETER = "bitchordArtworkSourcePolicy"
/** Modification marker used only in artwork request/cache identity, never sent to providers. */
internal const val LOCAL_ARTWORK_MODIFIED_PARAMETER = "bitchordArtworkModified"
private const val LOCAL_ARTWORK_SOURCE_POLICY_VALUE = "embedded-first-v2"

/**
 * Whether a row is the track the player is on, for the now-playing highlight.
 *
 * Compares exact unique identifiers (video ID, local file URI, and local file path)
 * first. When comparing local tracks or tracks with explicit identifiers, prevents
 * different files or different versions from incorrectly lighting up simultaneously.
 * Metadata (title, artist, album, duration) is used to corroborate track identity
 * across sources while ensuring distinct recordings or duplicate titles never collide.
 */
fun Song.isSameTrackAs(other: Song?): Boolean {
    other ?: return false
    if (this === other) return true

    // Check primary unique identifiers when available
    val hasVideoId = videoId.isNotBlank()
    val otherHasVideoId = other.videoId.isNotBlank()
    if (hasVideoId && otherHasVideoId && videoId == other.videoId) {
        // Same videoId: check local file paths/URIs if both specify them to prevent collisions
        if (!localUri.isNullOrBlank() && !other.localUri.isNullOrBlank() && localUri != other.localUri) {
            return false
        }
        if (!localPath.isNullOrBlank() && !other.localPath.isNullOrBlank() && localPath != other.localPath) {
            return false
        }
        return true
    }

    if (!localUri.isNullOrBlank() && !other.localUri.isNullOrBlank() && localUri == other.localUri) {
        return true
    }

    if (!localPath.isNullOrBlank() && !other.localPath.isNullOrBlank() && localPath == other.localPath) {
        return true
    }

    // If both specify unique identifiers and they conflict, they are distinct tracks
    if (hasVideoId && otherHasVideoId && videoId != other.videoId) {
        return false
    }
    if (!localUri.isNullOrBlank() && !other.localUri.isNullOrBlank() && localUri != other.localUri) {
        return false
    }
    if (!localPath.isNullOrBlank() && !other.localPath.isNullOrBlank() && localPath != other.localPath) {
        return false
    }

    val thisIsLocal = !localUri.isNullOrBlank() || !localPath.isNullOrBlank() ||
        videoId.startsWith("content://") || videoId.startsWith("file://")
    val otherIsLocal = !other.localUri.isNullOrBlank() || !other.localPath.isNullOrBlank() ||
        other.videoId.startsWith("content://") || other.videoId.startsWith("file://")
    if (thisIsLocal != otherIsLocal) {
        return false
    }

    // Core metadata must match
    if (!title.equals(other.title, ignoreCase = true) || !artist.equals(other.artist, ignoreCase = true)) {
        return false
    }

    // Album conflict: if both specify an album, distinct albums indicate distinct tracks
    if (!albumName.isNullOrBlank() && !other.albumName.isNullOrBlank() &&
        !albumName.equals(other.albumName, ignoreCase = true)
    ) {
        return false
    }

    // Duration conflict: if both specify valid durations, difference > 2 seconds indicates distinct versions
    val d1 = durationMillis()
    val d2 = other.durationMillis()
    if (d1 > 0 && d2 > 0 && abs(d1 - d2) > 2_000) {
        return false
    }

    // If both are local files on device but had differing/missing identifiers, don't mark as same
    if (thisIsLocal || otherIsLocal) {
        return false
    }

    return true
}

/**
 * [Song.durationText] in milliseconds, or 0 when the row didn't state one.
 *
 * A row's duration is a display string — YouTube sends `"3:45"`, not a
 * number — and anything that has to *reason* about the length rather than draw
 * it needs it back as a quantity. Lyrics matching is the case that forced this
 * out into the open: LRCLIB keys its exact lookup on the track's length, and
 * falls back to whichever fuzzy hit is closest to it, so a duration of zero
 * doesn't miss — it silently matches the shortest edit of the song in the
 * database and hands back timings for a different recording.
 *
 * Zero is the answer for anything that isn't a duration, including null, so a
 * caller has one thing to check rather than a nullable *and* a range.
 */
fun Song.durationMillis(): Long = durationText.durationMillis()

/** As [Song.durationMillis], for a `M:SS` or `H:MM:SS` string on its own. */
fun String?.durationMillis(): Long {
    val parts = this?.trim()?.takeIf { it.isNotEmpty() }?.split(":") ?: return 0L
    val numbers = parts.map { it.trim().toLongOrNull() ?: return 0L }
    val seconds = when (numbers.size) {
        2 -> numbers[0] * 60 + numbers[1]
        3 -> numbers[0] * 3_600 + numbers[1] * 60 + numbers[2]
        else -> return 0L
    }
    return (seconds * 1_000).coerceAtLeast(0L)
}

/** As [Song.artworkAt], for artwork that isn't a track's. */
fun String?.artworkAt(px: Int): String? {
    val source = this ?: return null
    val remoteSized = source.replace(SIZE_HINT, "w$px-h$px")
    if (remoteSized != source) return remoteSized

    // A local song can also be passed around as its bare MediaStore URI (for
    // example, the cover stored on a local album collection). Without carrying
    // the requested size in that URI, the artwork fetcher falls back to its
    // small default thumbnail even when the caller is drawing a full-screen
    // image. Keep the same size-specific cache identity as Song.artworkAt.
    if (!source.isLocalAudioArtworkUri()) return source
    val uri = runCatching { Uri.parse(source) }.getOrNull() ?: return source
    val sizeParameter = LOCAL_ARTWORK_SIZE_PARAMETER
    val folderFallbackParameter = LOCAL_ARTWORK_FALLBACK_MODE_PARAMETER
    val folderFallbackMode = AppSettings.folderArtworkFallbackMode.value.persistedValue.toString()
    val sourcePolicyParameter = LOCAL_ARTWORK_SOURCE_POLICY_PARAMETER
    if (uri.getQueryParameter(sizeParameter) == px.toString() &&
        uri.getQueryParameter(folderFallbackParameter) == folderFallbackMode &&
        uri.getQueryParameter(sourcePolicyParameter) == LOCAL_ARTWORK_SOURCE_POLICY_VALUE
    ) return source
    val builder = uri.buildUpon().clearQuery()
    uri.queryParameterNames.forEach { key ->
        if (key != sizeParameter && key != folderFallbackParameter && key != sourcePolicyParameter) {
            uri.getQueryParameters(key).forEach { value ->
                builder.appendQueryParameter(key, value)
            }
        }
    }
    return builder
        .appendQueryParameter(sizeParameter, px.toString())
        .appendQueryParameter(folderFallbackParameter, folderFallbackMode)
        .appendQueryParameter(sourcePolicyParameter, LOCAL_ARTWORK_SOURCE_POLICY_VALUE)
        .build()
        .toString()
}

private val SIZE_HINT = Regex("""w\d+-h\d+""")

/**
 * Artwork for a list row — 52dp at most, so about 140px on a 3x screen.
 * Rounded up, and one value for every row in the app rather than one per
 * row height, so they share a cache entry instead of each fetching its own.
 */
const val ROW_ART_PX = 160

/** Artwork for a shelf card: 166dp wide, so a little under 450px at 3x. */
const val CARD_ART_PX = 480

/** Artwork for a page header, drawn near enough full width. */
const val HEADER_ART_PX = 720

/**
 * Artwork handed to the media session — the lock screen, the notification,
 * Android Auto. Generous because those surfaces draw it large and take one
 * copy: unlike a list row, nothing goes back for a better one later.
 */
const val NOTIFICATION_ART_PX = 544

/**
 * Artwork for the full player — the sleeve and the full-bleed banner both, and
 * the largest rung on the ladder.
 *
 * Named here rather than left as a private constant in the player because the
 * home-screen widget picks its own size off this ladder, and a size only one
 * surface asks for is a cache entry only that surface fills. A large widget and
 * an open player were fetching the same cover twice at two sizes, and either
 * fetch could fail on its own — so the two could disagree about whether the
 * track had artwork at all.
 */
const val PLAYER_ART_PX = 1200

enum class BrowseType { ALBUM, ARTIST, PLAYLIST, PODCAST, PROFILE, OTHER }

/** A non-track search result: album, artist or playlist. */
data class BrowseItem(
    val browseId: String,
    val title: String,
    val subtitle: String,
    val thumbnailUrl: String?,
    val type: BrowseType,
)

/** Search rows are heterogeneous once filters other than "Songs" are used. */
sealed interface SearchResult {
    /** The promoted card returned only at the head of an unfiltered search. */
    data class TopTrack(val song: Song) : SearchResult
    data class Track(val song: Song) : SearchResult
    data class Browse(val item: BrowseItem) : SearchResult
}

enum class SearchFilter(val label: String, val params: String?) {
    /** YouTube Music's mixed search page: songs, artists, albums and playlists. */
    ALL("All", null),
    SONGS("Songs", "EgWKAQIIAWoKEAkQChAFEAMQBA=="),
    VIDEOS("Videos", "EgWKAQIQAWoKEAkQChAFEAMQBA=="),
    ALBUMS("Albums", "EgWKAQIYAWoKEAkQChAFEAMQBA=="),
    ARTISTS("Artists", "EgWKAQIgAWoKEAkQChAFEAMQBA=="),
    PLAYLISTS("Playlists", "EgWKAQIoAWoKEAkQChAFEAMQBA=="),
}

/** A card in a home-feed carousel: either a track (videoId) or an album/playlist (browseId). */
data class ShelfItem(
    val title: String,
    val subtitle: String,
    val thumbnailUrl: String?,
    val videoId: String?,
    val browseId: String?,
)

/** The signed-in Google account, as YouTube Music reports it. */
data class Account(
    val name: String,
    val email: String,
    val thumbnailUrl: String?,
)

/**
 * One identity the signed-in session can act as: the Google account's own
 * channel, plus any brand channel it owns.
 *
 * A brand channel is a separate YouTube identity attached to the same login,
 * and YouTube Music treats it as a separate listener — its own library, likes,
 * history and recommendations. Nothing in the cookie says which one is meant,
 * so a client that never asks gets whichever one the web player happens to
 * default to, which is why a listener whose music lives on a brand channel
 * signs in and is shown a stranger's account.
 *
 * @param pageId `X-Goog-PageId`. Null for the account's own channel, which is
 *   not a delegated page and must not be given one.
 * @param dataSyncId `context.user.onBehalfOfUser`, taken from the switcher's
 *   `datasyncIdToken` — never guessed, since Google answers one it cannot tie
 *   to the session with 401.
 */
data class AccountChannel(
    val name: String,
    val subtitle: String,
    val thumbnailUrl: String?,
    val pageId: String?,
    val dataSyncId: String?,
    /** Whether YouTube's own switcher marks this as the session's active one. */
    val activeOnWeb: Boolean,
) {
    /** Identity of the selection, stable across refetches of the list. */
    val key: String get() = pageId ?: dataSyncId ?: name
}

data class HomeShelf(
    val title: String,
    val items: List<ShelfItem>,
    /** YouTube's "strapline" — the grey line Apple Music runs under a heading. */
    val subtitle: String = "",
    /** True for artist-page shelves that contain recommended artist channels. */
    val isArtistRecommendations: Boolean = false,
    /** The shelf's "see all" page, when it has one. */
    val moreBrowseId: String? = null,
    val moreParams: String? = null,
)

/** A page of the Home feed, plus the token for the next one — null once exhausted. */
data class HomeFeed(
    val shelves: List<HomeShelf>,
    val continuation: String?,
)

/** One server-defined group of the buttons shown on Explore. */
data class MoodGenreSection(
    val title: String,
    val items: List<MoodGenre>,
)

/** A mood or genre button and the exact browse request that it represents. */
data class MoodGenre(
    val title: String,
    val browseId: String,
    val params: String?,
    /** First real cover from the category's playlist shelves, loaded in the background. */
    val thumbnailUrl: String? = null,
)

/**
 * The signed-in library, as YouTube Music splits it: the auto-generated Liked
 * Music playlist, the tracks explicitly added to the library, and a shelf per
 * saved collection (playlists, albums, artists, subscriptions, podcasts).
 */
data class LibraryPage(
    val likedSongs: List<Song>,
    val librarySongs: List<Song>,
    val shelves: List<HomeShelf>,
) {
    val isEmpty: Boolean
        get() = likedSongs.isEmpty() && librarySongs.isEmpty() && shelves.isEmpty()
}

/** A browsed album / artist / playlist page. */
data class DetailPage(
    val browseId: String,
    val title: String,
    val subtitle: String,
    val thumbnailUrl: String?,
    val songs: UiState<List<Song>>,
    val type: BrowseType = BrowseType.OTHER,
    /** Albums / singles carousels, populated for artist pages. */
    val sections: List<HomeShelf> = emptyList(),
    /**
     * Tracks YouTube offers to round out a playlist but that were never
     * added — see [com.music.bitchord.data.innertube.InnertubeParser.parsePlaylistShelf].
     * Shown as their own section with a button to actually add them, rather
     * than folded into [songs] where they'd read as the user's own picks.
     */
    val suggestedSongs: List<Song> = emptyList(),
    /**
     * Whether this release can be saved to the library and whether it already
     * is — null when the page doesn't offer it at all. Only ever set for an
     * album or playlist fetched with a session; see [LibraryState].
     */
    val library: LibraryState? = null,
    /**
     * The editorial blurb YouTube Music writes for a release or an artist —
     * absent for most playlists, which is also why the "About" section only
     * ever shows for an album or an artist page.
     */
    val description: String? = null,
    /** "1.2M subscribers" off an artist page's header — see [ArtistPage.subscriberCountText]. */
    val subscriberCountText: String? = null,
    /** "3.4M monthly listeners" off an artist page's header. */
    val monthlyListenerCount: String? = null,
    /**
     * Whether this artist's channel can be subscribed to and whether it already
     * is — null when the page doesn't offer it. Only ever set for an artist page
     * fetched with a session; see [SubscriptionState].
     */
    val subscription: SubscriptionState? = null,
    /** Hybrid artist pages keep their popular tracks and first shelves device-local. */
    val hybridArtist: Boolean = false,
    /** A user-selected portrait takes precedence over catalogue artist art in Hybrid mode. */
    val artistArtworkOverride: String? = null,
    /** Number of leading sections which belong to this device's own library. */
    val localSectionsCount: Int = 0,
    /** Stable remote identity retained when this artist is shown from the local library. */
    val artistIdentityId: String? = null,
    /** Marks artist pages opened from Search so their online artwork can be controlled separately. */
    val openedFromSearch: Boolean = false,
)

/**
 * Whether an album or playlist is in the library, and the id that changes that.
 *
 * YouTube has no "save" verb for a release: a saved album is a *liked* one, and
 * what gets liked is the playlist behind the page rather than the browse id the
 * page was fetched with — an `MPREb…` album is backed by an `OLAK5uy_…`
 * playlist, and liking the browse id does nothing at all. So the id has to be
 * read off the page rather than derived from what was asked for.
 */
data class LibraryState(
    val playlistId: String,
    val saved: Boolean,
)

/**
 * Whether an artist's channel is subscribed to, and the channel that changes.
 *
 * An artist page is a channel page underneath, and subscribing is the YouTube
 * verb rather than a Music one: it takes the `UC…` channel id, which is also the
 * page's own browse id. Read off the header's subscribe button rather than
 * assumed from the browse id, because the button is also what says whether
 * YouTube offers the action here at all.
 */
data class SubscriptionState(
    val channelId: String,
    val subscribed: Boolean,
)

/** Parsed artist landing page. */
data class ArtistPage(
    val songs: List<Song>,
    /** Playlist holding the artist's full song list, when the page links one. */
    val moreSongsBrowseId: String?,
    val sections: List<HomeShelf>,
    /** The artist's own picture, off the page header. */
    val thumbnailUrl: String? = null,
    /** The single artist this page is for, as the header bills them. */
    val name: String? = null,
    /** The artist bio YouTube Music writes for the page, when it has one. */
    val description: String? = null,
    /** "1.2M subscribers" — the artist's YouTube channel, when subscribed counts are shown. */
    val subscriberCountText: String? = null,
    /** "3.4M monthly listeners", off the same header. */
    val monthlyListenerCount: String? = null,
    /** The header's subscribe button, when the page carries one. */
    val subscription: SubscriptionState? = null,
)

/**
 * A track's thumbs rating on the signed-in account.
 *
 * [INDIFFERENT] is YouTube's own word for "neither", and is a real state
 * rather than the absence of one — clearing a like is a request in its own
 * right (`like/removelike`), not the omission of one.
 */
enum class LikeStatus { LIKE, DISLIKE, INDIFFERENT }

/** Who can see a playlist. YouTube's own three values, sent verbatim. */
enum class PlaylistPrivacy(val label: String, val apiValue: String) {
    PRIVATE("Private", "PRIVATE"),
    UNLISTED("Unlisted", "UNLISTED"),
    PUBLIC("Public", "PUBLIC"),
}

/**
 * One of the account's own playlists, as the picker lists them.
 *
 * [playlistId] is the raw id (no `VL`), because that is what the edit endpoint
 * takes; [browseId] is the same playlist addressed as a page. Keeping both
 * spares every caller from remembering which prefix each side wants.
 */
data class UserPlaylist(
    val playlistId: String,
    val title: String,
    val subtitle: String,
    val thumbnailUrl: String?,
) {
    val browseId: String get() = "VL$playlistId"
}

/**
 * The per-track state that only YouTube can answer: its rating, and whether it
 * is in the library.
 *
 * Library membership is not addressable by video id — it is toggled with an
 * opaque feedback token that YouTube mints per row and per direction, so the
 * tokens have to be fetched before the action can be offered at all. Both
 * arrive together on the watch queue's own menu, which is why this is one
 * lookup rather than two.
 */
data class SongMenu(
    /**
     * The rating YouTube states on this row, or null when the row states
     * none — which is common, and is *not* the same as INDIFFERENT. A watch
     * queue frequently renders without a like button at all, and reading that
     * silence as "not liked" is how a liked song ends up claiming it isn't.
     */
    val likeStatus: LikeStatus?,
    val inLibrary: Boolean,
    val addToLibraryToken: String?,
    val removeFromLibraryToken: String?,
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
