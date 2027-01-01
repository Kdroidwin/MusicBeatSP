package com.music.bitchord.data.settings

import com.music.bitchord.playback.DownmixConfig

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Environment
import androidx.media3.common.Player
import com.music.bitchord.BuildConfig
import com.music.bitchord.auth.AuthStore
import com.music.bitchord.data.lyrics.LyricsSource
import com.music.bitchord.data.Http
import com.music.bitchord.data.proxy.ProxyConfig
import com.music.bitchord.data.proxy.ProxyProtocol
import com.music.bitchord.data.proxy.ProxyRouter
import com.music.bitchord.data.net.SecureDns
import com.music.bitchord.data.net.SecureDnsMode
import com.music.bitchord.data.innertube.YoutubeStreamBootstrap
import com.music.bitchord.data.sources.SourceKind
import com.music.bitchord.feature.artistimage.model.ArtistSort
import com.music.bitchord.playback.equalizer.EelEqParser
import com.music.bitchord.radio.model.RadioService
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

/** Maximum blur radius for the player-only artwork backdrop, in dp. */
const val MAX_PLAYER_ARTWORK_BLUR_DP = 128f

/** Maximum manually requested gap between player controls, in dp. */
const val MAX_PLAYER_BUTTON_SPACING_DP = 160f

/** Maximum upward movement for the player controls, in dp. */
const val MAX_PLAYER_CONTROLS_RAISE_DP = 160

/** Vertical player-control adjustment range; negative values move a control upward. */
const val MIN_PLAYER_CONTROLS_VERTICAL_OFFSET_DP = -160
const val MAX_PLAYER_CONTROLS_VERTICAL_OFFSET_DP = 160

/** Smaller safe range for moving the one-line lyric independently of the seek bar. */
const val MIN_PLAYER_LYRICS_STRIP_VERTICAL_OFFSET_DP = -80
const val MAX_PLAYER_LYRICS_STRIP_VERTICAL_OFFSET_DP = 80

/** Range for the visible side-control icon scale. Touch targets remain unchanged. */
const val MIN_PLAYER_SIDE_CONTROL_SCALE = 0.5f
const val MAX_PLAYER_SIDE_CONTROL_SCALE = 1.6f

/** The catalogue AutoPlay uses, or no automatic suggestions. */
enum class AutoplaySource { OFF, YOUTUBE_MUSIC, DEVICE }

/** Lossless containers supported directly by the CD-DA PCM writer. */
enum class CdRippingOutputFormat { WAV, AIFF }

/** Local signal used by the optional headphone burn-in player. */
enum class HeadphoneBurnInSource { WHITE_NOISE, PINK_NOISE, FREQUENCY_SWEEP, MUSIC }

/** Source used by the Player Details "Open artist" action. */
enum class PlayerArtistPageMode { LOCAL, ONLINE, HYBRID, OLD }

/** Label shown for the Home tab and its in-page heading. */
enum class HomeTabTitleMode(val persistedValue: Int) {
    HOME(0),
    LISTEN_NOW(1),
    APP_LANGUAGE(2),
    ;

    companion object {
        fun fromPersistedValue(value: Int): HomeTabTitleMode? =
            entries.firstOrNull { it.persistedValue == value }
    }
}

/**
 * Stream bitrate ceiling on the YouTube fallback path — MEDIUM, HIGH and
 * LOSSLESS all mean "whatever the best available Opus format is" there; what
 * actually tells them apart is which other sources are allowed to answer
 * *before* YouTube gets asked. That part is [permits], and the rungs read:
 *
 * - [LOSSLESS] — the user's own addons and JioSaavn both asked.
 * - [HIGH] — the addons skipped, JioSaavn asked.
 * - [MEDIUM] and [LOW] — both skipped; YouTube's own Opus ladder is all there
 *   is, capped at [maxKbps].
 *
 * [hourly] is what the ceiling costs in data over an hour of listening, which
 * is the only part of this a user actually cares about on a metered plan.
 */
enum class AudioQuality(
    val maxKbps: Int,
    val label: String,
    val detail: String,
    val hourly: String,
) {
    LOW(64, "Low", "~64 kbps · smallest download", "29 MB/hr"),
    MEDIUM(Int.MAX_VALUE, "Medium", "Best available · ~171 kbps Opus", "77 MB/hr"),
    HIGH(Int.MAX_VALUE, "High", "JioSaavn up to 320kbps, YouTube fallback", "144 MB/hr"),
    LOSSLESS(Int.MAX_VALUE, "Lossless", "Your addons + JioSaavn, bit-exact where available", "300+ MB/hr"),
    ;

    /**
     * Whether a stream started under this ceiling may be served by [kind].
     *
     * Asked per stream rather than written into
     * [SourceConfig.enabled][com.music.bitchord.data.sources.SourceConfig.enabled],
     * which is what this used to do — an `applyQualityPreset` call flipped the
     * module and JioSaavn switches the moment a rung was picked. Two things
     * were wrong with that and both were reported together: picking a rung for
     * *mobile data* turned the sources off while sitting on Wi-Fi, and nothing
     * turned them back on when the connection changed, so a Wi-Fi ceiling of
     * Lossless still had no lossless source to reach. A ceiling is a property
     * of the connection in force; the switches on the Sources screen are the
     * user's standing choice. Storing the first in the second lost the second.
     *
     * [SourceKind.YOUTUBE] is permitted on every rung: it is what [maxKbps]
     * caps, and it is the only source that can answer at all when the ones
     * above it are skipped.
     */
    fun permits(kind: SourceKind): Boolean = when (this) {
        LOSSLESS -> true
        // No lossless answer is wanted here, and a source that can serve one is
        // the slow half of the list: an addon fronting several catalogues walks
        // all of them before it answers, which is seconds spent to land on a
        // transcode JioSaavn already has at 320.
        HIGH -> !kind.canServeLossless
        MEDIUM, LOW -> kind == SourceKind.YOUTUBE
    }
}

/** Presentation modes for the player's album artwork. Persisted as a small stable integer. */
enum class PlayerArtworkMode(val persistedValue: Int) {
    FULL_SCREEN(0),
    FULL_SCREEN_LARGER(1),
    AURIS_FULL_SCREEN(2),
    STANDARD_SQUARE(3),
    STANDARD_ORIGINAL_ASPECT(4),
    BITCHORD_FULL_SCREEN(5),
    ;

    val usesFullScreenArtwork: Boolean
        get() = this == FULL_SCREEN || this == FULL_SCREEN_LARGER ||
            this == AURIS_FULL_SCREEN || this == BITCHORD_FULL_SCREEN

    companion object {
        fun fromPersistedValue(value: Int): PlayerArtworkMode? =
            entries.firstOrNull { it.persistedValue == value }
    }
}

/** Solid fill used behind the optional retro player layout. */
enum class RetroPlayerBackground { BLACK, ARTWORK_COLOR }

/** A single, mutually exclusive choice for the expanded player's existing layouts. */
enum class NowPlayingSkin { STANDARD, WALKMAN, RETRO, VINYL, POSTER, TAPE_DECK, SPEAKER }

enum class QueueArtworkMode { SQUARE, FRAME, NO_FRAME }

/** When an untagged audio file may inherit a cover image from its parent folder. */
enum class FolderArtworkFallbackMode(val persistedValue: Int) {
    DISABLED(0),
    ALWAYS(1),
    SINGLE_ALBUM(2),
    ;

    companion object {
        fun fromPersistedValue(value: Int): FolderArtworkFallbackMode? =
            entries.firstOrNull { it.persistedValue == value }
    }
}

/** Visibility and opacity of the local playlist pull-to-refresh indicator. */
enum class PlaylistRefreshIndicatorStyle {
    ORIGINAL,
    SEMI_TRANSPARENT,
    HIDDEN,
}

/** Independently customisable ink groups painted over the expanded player. */
enum class PlayerInkGroup(val preferenceSuffix: String) {
    BUTTONS("buttons"),
    SEEK_VOLUME("seek_volume"),
    SONG_ARTIST("song_artist"),
    LYRICS("lyrics"),
}

const val PLAYER_INK_AUTOMATIC = "AUTO"
const val PLAYER_INK_DEFAULT_COLOR = "#FFFFFF"

/**
 * PCM format requested from Media3's AudioTrack sink.
 *
 * FLOAT_32 is not a cosmetic "hi-res" switch: it makes Media3 convert
 * high-resolution integer PCM to IEEE-754 float and configure AudioTrack for
 * PCM_FLOAT. Android may still route/resample it according to the selected
 * output device, which is why the player exposes the negotiated format.
 */
enum class OutputPcmMode(val label: String) {
    PCM_16("16-bit PCM"),
    FLOAT_32("32-bit float"),
}

/** Upstream BitChord's exclusive output paths, persisted by stable enum name. */
enum class BitPerfectMode {
    OFF,
    USB_DIRECT,
    DAP_EXCLUSIVE,
    USB_ANDROID,
}

/** Text alignment for the full-screen lyrics panel. */
enum class LyricsTextAlignment {
    LEFT,
    CENTER,
    RIGHT,
}

/** Presentation mode for dedicated seek buttons beside the transport controls. */
enum class SeekButtonMode {
    OFF,
    ALWAYS,
    LONG_TRACKS_ONLY,
}

/** Action for a single tap on the main player artwork. */
enum class ArtworkTapAction { LYRICS, PLAY_PAUSE, NONE }

/** Optional actions placed in the two short-seek positions beside previous/next. */
enum class TransportSideAction {
    NONE,
    SHUFFLE,
    REPEAT,
    FAVORITE,
    LYRICS,
    QUEUE,
    PLAYLISTS,
    SEARCH,
}

/** Action assigned to the single multifunction button on wired/Bluetooth headsets. */
enum class BluetoothButtonAction {
    PLAY_PAUSE,
    NEXT_TRACK,
    PREVIOUS_TRACK,
    TOGGLE_SHUFFLE,
    TOGGLE_FAVORITE,
}

/** Destinations within the device-local music library. */
enum class LocalLibraryTab { SONGS, ALBUMS, ARTISTS, FOLDERS, PLAYLISTS, ALBUM_ARTISTS, GENRES, COMPOSERS, YEARS, RECORD_LABELS }

/** Filter destinations shown in the Library header, independent of the always-visible All destination. */
enum class LibraryCategory { FAVORITES, PLAYLISTS, YOUTUBE_MUSIC, ARTISTS, YOUTUBE_DOWNLOADS, MOST_PLAYED, RECENTLY_PLAYED, REPLAY }

/** Actions shown above a playlist's tracks. Their order is user configurable. */
enum class PlaylistDetailActionButton {
    SHUFFLE, PLAY, VIEW_TYPE, REORDER, SAVE_TO_LIBRARY, PLAYBACK_SETTINGS, MORE,
}

/** Actions shown on album detail pages; the persisted order is independent of playlists. */
enum class AlbumDetailActionButton {
    SHUFFLE, PLAY, VIEW_TYPE, REORDER, SAVE_TO_LIBRARY, PLAYBACK_SETTINGS, MORE,
}

/** Actions shown in the artist hero row. */
enum class ArtistDetailActionButton {
    SHUFFLE, SORT, PLAY, FAVORITE, ALBUM_PLAYBACK_SETTINGS, SUBSCRIBE,
}

/** Saturation level for artwork-derived playlist and album detail colors. */
enum class PlaylistArtworkVibrancy { SUBTLE, MEDIUM, VIVID, MORE_VIVID, WIDGET_4X1 }

val DEFAULT_PLAYLIST_DETAIL_ACTION_ORDER = PlaylistDetailActionButton.entries.toList()
val DEFAULT_ALBUM_DETAIL_ACTION_ORDER = listOf(
    AlbumDetailActionButton.SHUFFLE,
    AlbumDetailActionButton.VIEW_TYPE,
    AlbumDetailActionButton.SAVE_TO_LIBRARY,
    AlbumDetailActionButton.PLAY,
    AlbumDetailActionButton.PLAYBACK_SETTINGS,
    AlbumDetailActionButton.REORDER,
    AlbumDetailActionButton.MORE,
)
val DEFAULT_ARTIST_DETAIL_ACTION_ORDER = ArtistDetailActionButton.entries.toList()

/**
 * What to keep when a track is saved to the device.
 *
 * Deliberately not [AudioQuality]. That enum budgets a *stream*, and is priced
 * per hour because the same bytes are spent again on every replay. A download is
 * the opposite trade — paid for once, kept, played from disk forever after — so
 * the figure that decides it is what one track costs, and the rung worth
 * defaulting to is the top one rather than the cheap one.
 *
 * The rungs themselves differ too. On the YouTube fallback path a download is
 * Opus-in-WebM (see
 * [StreamResolver.resolveForDownload][com.music.bitchord.data.innertube.StreamResolver.resolveForDownload]),
 * while configured sources can supply their own AAC or lossless copy. And
 * [LOSSLESS] has no streaming counterpart at all: it is the only rung that lets
 * a configured source's bit-exact file end up as a file on disk.
 */
enum class DownloadQuality(
    /** Ceiling for the YouTube Opus ladder. [Int.MAX_VALUE] means "whichever rung is best". */
    val maxKbps: Int,
    val label: String,
    val detail: String,
    /** Roughly what one four-minute track costs at this rung, sans unit context. */
    val perTrack: String,
    /** Whether a source's bit-exact file is worth keeping, or a transcode will do. */
    val keepsLossless: Boolean,
) {
    STANDARD(128, "Standard", "~128 kbps Opus · fits more on the device", "~4 MB", false),
    HIGH(Int.MAX_VALUE, "High", "Best audio on offer; source quality first", "~8 MB", false),
    LOSSLESS(
        Int.MAX_VALUE,
        "Lossless",
        "Bit-exact if a source has it, best Opus if not",
        "~35 MB",
        true,
    ),
}

/** Destination and source-quality policy for regular online audio downloads. */
enum class DownloadStorageMode {
    APP_MANAGED,
    SOURCE_BEST_TO_FOLDER,
}

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
    AMOLED("AMOLED black"),
    ARTWORK("Album art"),
    PLAYER_COLORS("Player screen colors"),
    PLAYER_BACKGROUND("Player background"),
    CUSTOM_IMAGE("Custom image"),
}

/** Secondary action shown beside the favorite action in Android media controls. */
enum class MediaControlSecondaryAction { SHUFFLE, PLAYLISTS, LYRICS, QUEUE }

/** Direction allowed when applying ReplayGain metadata to decoded local PCM. */
enum class ReplayGainLevelingMode { STANDARD, ATTENUATE_ONLY, BOOST_ONLY }

/** A device-library reference to an album or playlist from YouTube Music. */
data class SavedYoutubeCollection(
    val browseId: String,
    val title: String,
    val subtitle: String,
    val thumbnailUrl: String?,
    val type: String,
)

/** Motion used by the floating navigation selection indicator. */
enum class PillMotionStyle {
    FAST,
    FLUID,
    RELAXED;

    companion object {
        val DEFAULT = FLUID
    }
}


/** Stable persisted ordering for each on-device music library. */
enum class LocalMusicSort {
    TITLE_ASC,
    TITLE_DESC,
    ARTIST_ASC,
    DATE_ADDED,
    DATE_MODIFIED,
    DURATION_DESC,
    RECENTLY_PLAYED,
    MOST_PLAYED,
}

/** Manual drag order or title sorting for album collections. */
enum class CollectionSort {
    DEFAULT,
    TITLE_ASC,
    TITLE_DESC,
    RECENTLY_PLAYED,
    DATE_ADDED,
    DATE_MODIFIED,
    MOST_PLAYED,
    MANUAL,
}

/** Secondary controls shown beneath the main play/pause controls. */
enum class PlayerControl {
    SHUFFLE,
    REPEAT,
    LYRICS,
    LIKE,
    QUEUE,
    OUTPUT,
    CHROMECAST,
    PLAYLIST,
    SEARCH,
}

object PlayerControlOrdering {
    fun normalize(order: List<PlayerControl>): List<PlayerControl> =
        (order + PlayerControl.entries).distinct()

    fun move(order: List<PlayerControl>, control: PlayerControl, offset: Int): List<PlayerControl> {
        val normalized = normalize(order).toMutableList()
        val from = normalized.indexOf(control)
        val to = (from + offset).coerceIn(0, normalized.lastIndex)
        if (from != to) normalized.add(to, normalized.removeAt(from))
        return normalized
    }
}

private val DEFAULT_PLAYER_CONTROLS = setOf(
    PlayerControl.SHUFFLE,
    PlayerControl.REPEAT,
    PlayerControl.LIKE,
    PlayerControl.QUEUE,
)

/**
 * Stable persisted ordering for a Library "Show all" grid — playlists or
 * albums. A card there only ever carries a title, so unlike [LocalMusicSort]
 * there is nothing date-based to offer.
 */
enum class LibrarySort {
    /** Whatever order the shelf itself arrived in — YouTube Music's own. */
    DEFAULT,
    TITLE_ASC,
    TITLE_DESC,
}

/** Ordering offered by the Favorites collection's track menu. */
enum class FavoriteSongSort {
    DEFAULT,
    TITLE_ASC,
    TITLE_DESC,
    ARTIST_ASC,
    ARTIST_DESC,
    ALBUM_ASC,
    ALBUM_DESC,
}

/**
 * Ordering for the track list on an album or playlist page — the same idea as
 * the Downloads folder's sort, with a date option for the one thing a
 * catalogue row can still be dated by: the position it sits at. A playlist's
 * running order is the order songs were added in — YouTube Music appends each
 * addition at the foot — so read backwards it *is* a date order, newest first.
 * Drill-down and playlist views hold the sort itself. Persisted app-wide rather than per
 * page: one choice, kept until the user makes another.
 */
enum class SongSort {
    DEFAULT,
    TITLE_ASC,
    TITLE_DESC,
    DATE_ADDED_ASC,
    DATE_ADDED_DESC,
    DATE_MODIFIED,
    RECENTLY_PLAYED,
    MOST_PLAYED,
}

/** Display mode for music lists: compact rows or grid cards. */
enum class LibraryViewType {
    LIST,
    GRID,
}

/** Stable identities for the destinations in the app's bottom navigation. */
enum class MainNavigationTab(val index: Int) {
    SONGS(0),
    ALBUMS(1),
    ARTISTS(2),
    LIBRARY(3),
    SEARCH(4),
    ALBUM_ARTISTS(5),
    FOLDERS(6),
    RADIO(7),
    HOME(8),
    GENRES(9),
    SERVICES(10),
    COMPOSERS(11),
    YEARS(12),
    RECORD_LABELS(13),
}

private fun MainNavigationTab.localLibraryTabOrNull(): LocalLibraryTab? = when (this) {
    MainNavigationTab.ALBUM_ARTISTS -> LocalLibraryTab.ALBUM_ARTISTS
    MainNavigationTab.GENRES -> LocalLibraryTab.GENRES
    MainNavigationTab.COMPOSERS -> LocalLibraryTab.COMPOSERS
    MainNavigationTab.YEARS -> LocalLibraryTab.YEARS
    MainNavigationTab.RECORD_LABELS -> LocalLibraryTab.RECORD_LABELS
    else -> null
}

enum class ScreenOrientationMode { SYSTEM, PORTRAIT, LANDSCAPE }

/** Player shortcuts shown immediately to the left of the favorite action. */
enum class PlayerQuickAction {
    LYRICS,
    ADD_TO_PLAYLIST,
    PLAYBACK_TUNING,
    QUEUE,
    PLAYLISTS,
    SEARCH,
    ALBUM,
    ARTIST,
    EQUALIZER,
    CHROMECAST,
    SLEEP_TIMER,
    TAG_EDITOR,
    EDIT_LYRICS,
    DETAILS,
    SHARE_FILE,
    FAVORITE,
    SHUFFLE,
    REPEAT,
}

/** Items shown in the player’s song actions sheet opened from the More button. */
enum class PlayerDetailsAction {
    DOWNLOAD,
    DELETE_DOWNLOAD,
    ALBUM,
    ARTIST,
    OPEN_FOLDER,
    ADD_TO_PLAYLIST,
    REGISTERED_PLAYLISTS,
    CHANGE_ARTIST_IMAGE,
    EQUALIZER,
    CHROMECAST,
    PLAYBACK_TUNING,
    SLEEP_TIMER,
    BOOKMARKS,
    TAG_EDITOR,
    EDIT_LYRICS,
    DETAILS,
    SHARE_FILE,
    SHARE_NOW_PLAYING,
}

/** Existing order in the player's More menu, retained until the listener changes it. */
val DEFAULT_PLAYER_DETAILS_ACTION_ORDER = listOf(
    PlayerDetailsAction.DOWNLOAD,
    PlayerDetailsAction.DELETE_DOWNLOAD,
    PlayerDetailsAction.ALBUM,
    PlayerDetailsAction.ARTIST,
    PlayerDetailsAction.OPEN_FOLDER,
    PlayerDetailsAction.ADD_TO_PLAYLIST,
    PlayerDetailsAction.REGISTERED_PLAYLISTS,
    PlayerDetailsAction.BOOKMARKS,
    PlayerDetailsAction.CHANGE_ARTIST_IMAGE,
    PlayerDetailsAction.EQUALIZER,
    PlayerDetailsAction.CHROMECAST,
    PlayerDetailsAction.PLAYBACK_TUNING,
    PlayerDetailsAction.SLEEP_TIMER,
    PlayerDetailsAction.TAG_EDITOR,
    PlayerDetailsAction.EDIT_LYRICS,
    PlayerDetailsAction.DETAILS,
    PlayerDetailsAction.SHARE_FILE,
    PlayerDetailsAction.SHARE_NOW_PLAYING,
)

/** Previous shipped default, used to migrate the bookmark row without moving custom orders. */
private val LEGACY_DEFAULT_PLAYER_DETAILS_ACTION_ORDER = listOf(
    PlayerDetailsAction.DOWNLOAD,
    PlayerDetailsAction.DELETE_DOWNLOAD,
    PlayerDetailsAction.ALBUM,
    PlayerDetailsAction.ARTIST,
    PlayerDetailsAction.OPEN_FOLDER,
    PlayerDetailsAction.ADD_TO_PLAYLIST,
    PlayerDetailsAction.REGISTERED_PLAYLISTS,
    PlayerDetailsAction.CHANGE_ARTIST_IMAGE,
    PlayerDetailsAction.EQUALIZER,
    PlayerDetailsAction.CHROMECAST,
    PlayerDetailsAction.PLAYBACK_TUNING,
    PlayerDetailsAction.SLEEP_TIMER,
    PlayerDetailsAction.BOOKMARKS,
    PlayerDetailsAction.TAG_EDITOR,
    PlayerDetailsAction.EDIT_LYRICS,
    PlayerDetailsAction.DETAILS,
    PlayerDetailsAction.SHARE_FILE,
    PlayerDetailsAction.SHARE_NOW_PLAYING,
)

object MainNavigationTabs {
    /** Keep Home opt-in, matching its existing navigation setting. */
    fun defaultVisibleTabs(): Set<MainNavigationTab> =
        MainNavigationTab.entries.toSet() - setOf(
            MainNavigationTab.HOME,
            MainNavigationTab.GENRES,
            MainNavigationTab.SERVICES,
            MainNavigationTab.COMPOSERS,
            MainNavigationTab.YEARS,
            MainNavigationTab.RECORD_LABELS,
        )

    fun normalizeOrder(order: List<MainNavigationTab>): List<MainNavigationTab> {
        val saved = order.filterNot { it == MainNavigationTab.SERVICES }.distinct()
        val completed = saved + MainNavigationTab.entries.filter {
            it != MainNavigationTab.SERVICES && it !in saved
        }
        // An older saved order has no Home entry. Add the new destination at
        // the leading edge once, while retaining any explicit user position.
        return if (MainNavigationTab.HOME in saved) completed else listOf(MainNavigationTab.HOME) + completed
    }

    fun move(
        order: List<MainNavigationTab>,
        tab: MainNavigationTab,
        offset: Int,
    ): List<MainNavigationTab> {
        val normalized = normalizeOrder(order).toMutableList()
        if (tab == MainNavigationTab.SERVICES) return normalized
        val from = normalized.indexOf(tab)
        val to = (from + offset).coerceIn(0, normalized.lastIndex)
        if (from != to) normalized.add(to, normalized.removeAt(from))
        return normalized
    }

    fun setVisible(
        current: Set<MainNavigationTab>,
        tab: MainNavigationTab,
        visible: Boolean,
    ): Set<MainNavigationTab> {
        val baseline = current.ifEmpty { defaultVisibleTabs() }
        if (visible) return baseline + tab
        if (baseline.size <= 1) return baseline
        return baseline - tab
    }

    fun fallback(
        selectedIndex: Int,
        visible: Set<MainNavigationTab>,
        order: List<MainNavigationTab> = MainNavigationTab.entries,
    ): MainNavigationTab {
        val available = visible.ifEmpty { defaultVisibleTabs() }
        val ordered = normalizeOrder(order)
        val current = MainNavigationTab.entries.firstOrNull { it.index == selectedIndex }
        current?.takeIf { it in available }?.let { return it }
        val cursor = current?.let(ordered::indexOf)?.takeIf { it >= 0 } ?: -1
        return (1..ordered.size)
            .asSequence()
            .map { ordered[(cursor + it) % ordered.size] }
            .firstOrNull { it in available }
            ?: MainNavigationTab.SONGS
    }
}

/**
 * App settings, backed by SharedPreferences and exposed as flows.
 *
 * PlaybackService runs in the same process as the UI, so it observes these
 * same flows and applies changes to the live ExoPlayer instance immediately —
 * no restart, no rebinding.
 */
object AppSettings {

    private val DEFAULT_ARTIST_SLASH_SEPARATOR_EXCEPTIONS = listOf(
        "22/7", "22／7", "AC/CD", "AC/DC", "VISUAL ARTS / Key",
    )
    private val WIDGET_FONT_FAMILIES = listOf("sans-serif", "serif", "monospace", "noto-sans-jp")
    private val WIDGET_TEXT_COLOR_REGEX = Regex("#[0-9A-F]{6}")

    private lateinit var prefs: SharedPreferences
    private lateinit var appContext: Context

    /** Only for the Discord token — everything else on here is plain prefs. */
    private lateinit var authStore: AuthStore

    /**
     * Quality ceilings, one per kind of connection — the point of the split is
     * that Wi-Fi can stay on Lossless while mobile data is capped. Both
     * default to Lossless; the mobile plan is the user's to budget, not ours
     * to assume.
     */
    val audioQualityWifi = MutableStateFlow(AudioQuality.LOSSLESS)
    val audioQualityCellular = MutableStateFlow(AudioQuality.LOSSLESS)

    /** Temporary quality ceiling while audio is streamed to a Wear OS watch. */
    val streamCeilingOverride = MutableStateFlow<AudioQuality?>(null)

    /**
     * What a saved file should be, answered on its own terms.
     *
     * Kept apart from the two ceilings above on purpose. Those are about what
     * this minute's connection costs, and a download outlives the minute it was
     * started in — capping a permanent file at whichever network happened to be
     * in hand bakes a temporary decision into a lasting artefact, and the
     * reverse (a High ceiling on Wi-Fi implying 35MB FLACs of everything) is
     * just as wrong in the other direction.
     *
     * Data spend on a download is [wifiOnlyDownloads]' problem, not this
     * setting's, which is what lets this one be purely about the file.
     *
     * Defaults to [DownloadQuality.LOSSLESS] because that is what the download
     * path already did on an uncapped connection, and [migrateDownloadQuality]
     * keeps it that way for the people it didn't.
     */
    val downloadQuality = MutableStateFlow(DownloadQuality.LOSSLESS)

    /** Existing app-managed download workflow, or best source audio in a SAF folder. */
    val downloadStorageMode = MutableStateFlow(DownloadStorageMode.APP_MANAGED)
    /** SAF grant for the folder used only by [DownloadStorageMode.SOURCE_BEST_TO_FOLDER]. */
    val downloadDestinationTreeUri = MutableStateFlow<String?>(null)

    /**
     * Refuse to start a download while the connection charges for data.
     *
     * Metered rather than literally-Wi-Fi, the same test [effectiveAudioQuality]
     * makes, because the thing worth protecting is the bill and not the radio: a
     * tethered hotspot is Wi-Fi that costs money, and an unmetered home
     * connection is worth using whether or not it arrives over Wi-Fi.
     *
     * On by default, and that is a deliberate change of behaviour for anyone
     * updating. [downloadQuality] defaulting to Lossless means a tap that used
     * to spend four megabytes of mobile data can now spend thirty-five, and of
     * the two ways to get that wrong — silently overspending a data plan, or
     * refusing with a sentence naming the switch that would allow it — only the
     * second is recoverable by the person it happens to.
     */
    val wifiOnlyDownloads = MutableStateFlow(true)

    /**
     * Keep ordinary downloads in Music/BitChord where other music apps can see
     * them. Off (the default) keeps downloads in this app's private storage.
     * HLS downloads always stay private because they are a playlist package,
     * not one portable audio file.
     */
    val exportDownloads = MutableStateFlow(false)

    /** Whether the active network charges for data. `null` while offline. */
    val meteredConnection = MutableStateFlow<Boolean?>(null)

    // `losslessAudio` used to live here, behind a "Prefer lossless" switch on
    // the Sources screen. It is gone: sources are asked for their best and each
    // degrades on its own terms, so the switch's only real effect was to ask a
    // module for a worse file than it was holding. See
    // [SourceResolver.requestForNow][com.music.bitchord.data.sources.SourceResolver.requestForNow],
    // which now reads [effectiveAudioQuality] and nothing else.

    /** Equal-power overlap between consecutive tracks in milliseconds; zero keeps transitions unchanged. */
    val crossfadeDurationMs = MutableStateFlow(0)
    /** Makes the optional player A-B loop control available; disabled on first install. */
    val abRepeatEnabled = MutableStateFlow(false)
    val crossfadeDurationOptionsMs: List<Int> = buildList {
        add(0)
        addAll((10..90 step 10).toList())
        addAll((100..MAX_CROSSFADE_DURATION_MS step 100).toList())
    }

    /** Settings for optional USB CD-DA ripping. The SAF folder URI is device-local. */
    val cdRippingOutputTreeUri = MutableStateFlow<String?>(null)
    val cdRippingRetries = MutableStateFlow(2)
    val cdRippingSpeedX = MutableStateFlow(4)
    val cdRippingOutputFormat = MutableStateFlow(CdRippingOutputFormat.WAV)
    val cdRippingVerifyReads = MutableStateFlow(false)
    val cdRippingFilenameTemplate = MutableStateFlow("{track} - {title}")

    /** Explicit opt-in for the isolated headphone burn-in playback mode. */
    val headphoneBurnInEnabled = MutableStateFlow(false)
    val headphoneBurnInDurationMinutes = MutableStateFlow(60)
    val headphoneBurnInSource = MutableStateFlow(HeadphoneBurnInSource.PINK_NOISE)
    val headphoneBurnInMusicUri = MutableStateFlow<String?>(null)

    /** Lets the analyzer plan transition timing from each track; falls back to fixed crossfade while analysis is unavailable. */
    val smartFadeEnabled = MutableStateFlow(false)
    val automixPerformanceMode = MutableStateFlow(AutomixPerformanceMode.BALANCED)
    val smartMixInProgress = MutableStateFlow(false)
    val smartMixBlend = MutableStateFlow<MixBlend?>(null)
    val smartAnalysis = MutableStateFlow(SmartAnalysis())
    val smartTransitionWindow = MutableStateFlow<TransitionWindow?>(null)

    /** Optional high-frequency cutoff for PCM playback. Zero leaves audio untouched. */
    val resamplerCutoffHz = MutableStateFlow(0)
    val skipSilence = MutableStateFlow(false)
    /** Requests Media3 audio offload when no crossfade is configured. */
    val audioOffloadEnabled = MutableStateFlow(false)

    /** Requested PCM representation at the Android AudioTrack boundary. */
    val outputPcmMode = MutableStateFlow(OutputPcmMode.PCM_16)

    /** Bypasses app DSP and requests Android's bit-perfect USB mixer when supported. */
    val bitPerfectPlayback = MutableStateFlow(false)
    val bitPerfectMode = MutableStateFlow(BitPerfectMode.OFF)
    /** Permit a direct USB DAC without app-controlled volume; the DAC's own control remains necessary. */
    val usbAllowFixedVolume = MutableStateFlow(false)
    /** Permit format conversion for a selected DAC that cannot accept the source format. */
    val convertForLimitedDac = MutableStateFlow(false)
    /** Optional user-hosted handwritten artist signature lookup for local artist pages. */
    val signatureApiEnabled = MutableStateFlow(false)
    val signatureApiUrl = MutableStateFlow("")
    /** Allows local artist pages to load online Apple Music artwork and logos. */
    val loadOnlineArtworkForLocalArtists = MutableStateFlow(true)
    /** Allows artist pages opened from search to load online artwork and logos. */
    val loadOnlineArtworkForSearchArtists = MutableStateFlow(true)

    /** Prefer an attached USB audio output over the system's normal route. */
    val preferUsbDac = MutableStateFlow(false)
    /** When disabled, pause local playback unless Android routes it to headphones, Bluetooth, or USB. */
    val speakerPlaybackAllowed = MutableStateFlow(true)
    /** Pause on external output disconnects; optionally pause for other route changes too. */
    val pauseOnOutputDeviceChange = MutableStateFlow(false)
    /** Resume a paused queue when a wired or Bluetooth headset is newly connected. */
    val autoPlayOnHeadphoneConnect = MutableStateFlow(false)
    val bluetoothButtonAction = MutableStateFlow(BluetoothButtonAction.PLAY_PAUSE)

    /**
     * Whether a source offering a Dolby Atmos rendition is allowed to serve it.
     *
     * Off by default. When enabled, a source that offers an Atmos rendition
     * may choose it if this device can decode it. Atmos is E-AC-3,
     * which is *lossy* — a track with an Atmos master is frequently also held
     * as a FLAC, and someone listening on wired headphones may well prefer the
     * bit-exact stereo copy to a spatial mix their output can't render. Turning
     * this off keeps the source on its usual version; see
     * [ModuleSource.unplayable][com.music.bitchord.data.sources.ModuleSource],
     * which is where the refusal is applied.
     *
     * Independent of whether the device *can* decode it — that question is
     * [DeviceCodecs.playsDolbyAtmos][com.music.bitchord.data.sources.DeviceCodecs],
     * and the two are deliberately not folded together: this one is the
     * listener's answer, is persisted, and must survive being read on a phone
     * that cannot honour it (a restored backup, a swapped device) without
     * quietly rewriting itself.
     */
    val dolbyAtmos = MutableStateFlow(false)

    /** Dirac-style system EQ curve; this is not the vendor's proprietary DSP. */
    val diracAudioEnabled = MutableStateFlow(false)
    val diracAudioPreset = MutableStateFlow(0)

    /**
     * Widens stereo output via [com.music.bitchord.playback.SpatialAudioProcessor],
     * a stereo widening + cross-feed effect running inside ExoPlayer's own
     * pipeline. Not true object-based spatial audio — YouTube only ever hands
     * us a stereo stream, so there's no Atmos-style source to render.
     */
    val spatialAudio = MutableStateFlow(false)
    /** Opt-in stereo-to-surround rendering; Android Spatializer handles binaural/head tracking when supported. */
    val surround360Enabled = MutableStateFlow(false)
    /** Adds height channels and a restrained room response to the 360° surround mix. */
    val panorama360Enabled = MutableStateFlow(false)
    /** Independent mid/side stereo width control. Disabled by default; 100% is unity. */
    val stereoWidthEnabled = MutableStateFlow(false)
    val stereoWidthPercent = MutableStateFlow(100)
    /** Low-frequency headphone crossfeed; disabled unless explicitly enabled. */
    val crossfeedEnabled = MutableStateFlow(false)
    val multibandCompressorEnabled = MutableStateFlow(false)
    val truePeakLimiterEnabled = MutableStateFlow(false)
    val loudnessMeterEnabled = MutableStateFlow(false)
    val ebuR128MeterEnabled = MutableStateFlow(false)
    val dynamicRangeMeterEnabled = MutableStateFlow(false)
    val truePeakMeterEnabled = MutableStateFlow(false)
    val truePeakLimiterCeilingTenthsDb = MutableStateFlow(-10)
    val compressorLowCrossoverHz = MutableStateFlow(200)
    val compressorHighCrossoverHz = MutableStateFlow(3000)
    private val DEFAULT_COMPRESSOR_BANDS = listOf(-18, 20, 0, -18, 20, 0, -18, 20, 0)
    /** Per band (low, mid, high): threshold dB, ratio x10, make-up dB x10. */
    val compressorBandValues = MutableStateFlow(DEFAULT_COMPRESSOR_BANDS)
    /** Classic stereo centre-channel vocal reduction for karaoke playback. */
    val karaokeCenterCancellationEnabled = MutableStateFlow(false)
    val karaokeVocalReductionPercent = MutableStateFlow(80)
    /** Side-channel level for the karaoke panel's instrumental balance control. */
    val karaokeInstrumentLevelPercent = MutableStateFlow(100)
    /** In-app multichannel PCM to stereo downmix. Opt-in to preserve existing output. */
    val multichannelDownmixEnabled = MutableStateFlow(false)
    val multichannelDownmixPreampDb = MutableStateFlow(DownmixConfig.DEFAULT_PREAMP_DB)
    val multichannelDownmixMutedChannels = MutableStateFlow<Set<String>>(emptySet())
    val multichannelDownmixSoloChannels = MutableStateFlow<Set<String>>(emptySet())
    val multichannelDownmixAutoHeadroom = MutableStateFlow(false)
    /** Optional software PEQ; legacy flows remain for existing settings and callers. */
    val parametricEqEnabled = MutableStateFlow(false)
    /** Applies optional TPDF dither only when the software PEQ quantizes processed integer PCM. */
    val tpdfDitherEnabled = MutableStateFlow(false)
    val parametricEqBands = MutableStateFlow(ParametricEqBand.DEFAULTS)
    val parametricEqConfig = MutableStateFlow(ParametricEqConfig())
    val parametricEqPresets = MutableStateFlow<List<ParametricEqPreset>>(emptyList())
    /** Stereo balance trim, centred by default and bypassed during bit-perfect playback. */
    val equalizerBalance = MutableStateFlow(0f)
    val channelSwapEnabled = MutableStateFlow(false)
    /** Optional room reverb, attached to the active audio session when supported. */
    val reverbEnabled = MutableStateFlow(false)
    val reverbAmount = MutableStateFlow(35)
    val playbackSpeed = MutableStateFlow(1.0f)
    val playbackPitch = MutableStateFlow(1.0f)
    /** Vertical gestures on the main player surface; lyric, queue, and output panels remain separate. */
    val playerGesturesEnabled = MutableStateFlow(true)
    /** Main-player upward swipe destination: LYRICS, QUEUE, or NONE. */
    val playerSwipeUpAction = MutableStateFlow("LYRICS")
    val themeMode = MutableStateFlow(ThemeMode.DARK)
    /** User-imported .ttf/.otf font copied to app-private storage. */
    val customFontPath = MutableStateFlow("")
    val customFontName = MutableStateFlow("")
    /** Optional player-lyrics font, independent from the app-wide font. */
    val playerLyricsCustomFontEnabled = MutableStateFlow(false)
    val playerLyricsCustomFontPath = MutableStateFlow("")
    val playerLyricsCustomFontName = MutableStateFlow("")
    /** Optional home-screen widget typeface override, independent from app typography. */
    val widgetCustomFontEnabled = MutableStateFlow(false)
    /** Adds a translucent, light-catching surface treatment to supported widgets. */
    val widgetLiquidGlass = MutableStateFlow(false)
    val widgetFontFamily = MutableStateFlow("sans-serif")
    /** Empty means each widget keeps its existing automatic text colour. */
    val widgetTextColorHex = MutableStateFlow<String?>(null)
    /** Persisted SAF URI used by the optional user-selected image theme. */
    val customThemeImageUri = MutableStateFlow<String?>(null)
    /** Uses the current track artwork for Material accents without recolouring app surfaces. */
    val matchButtonAccentToArtwork = MutableStateFlow(false)
    /** Tints the mini-player surface from the current song sleeve. */
    val miniPlayerArtworkColor = MutableStateFlow(false)
    /** Uses the player screen's mesh-derived background color for the mini-player, independent of the app theme. */
    val miniPlayerPlayerBackgroundColor = MutableStateFlow(false)
    /** Lets the main navigation surface use the mini-player's artwork tint. */
    val navigationBarMatchesMiniPlayerColor = MutableStateFlow(false)
    /** Uses the player screen's mesh-derived background color for the bottom navigation, independent of the app theme. */
    val navigationBarPlayerBackgroundColor = MutableStateFlow(false)
    /** Forces Android's navigation controls / gesture handle to use light ink. */
    val forceWhiteNavigationBar = MutableStateFlow(false)
    /** Artwork colour or a validated #RRGGBB override; each group defaults to white. */
    val playerInkColors = MutableStateFlow(PlayerInkGroup.entries.associateWith { PLAYER_INK_DEFAULT_COLOR })
    /** Shows the mini-player outline while its surface is tinted from artwork. */
    val miniPlayerArtworkOutline = MutableStateFlow(false)
    /** Shows a previous-track control in expanded mini-player surfaces. */
    val miniPlayerPreviousButton = MutableStateFlow(true)
    /** Uses the two-triangle transport glyphs in the mini-player instead of the barred skip glyphs. */
    val miniPlayerUseDoubleArrowSkipButtons = MutableStateFlow(true)
    /** Makes expanded-player previous/next controls use the mini-player's selected glyph style. */
    val playerSkipButtonsMatchMiniPlayer = MutableStateFlow(false)
    /** Uses the Tabler-style repeat glyph used by Tinque for Apple Music-like repeat states. */
    val repeatButtonUsesReferenceIcon = MutableStateFlow(true)
    /** Lets horizontal swipes on the mini-player move between tracks. */
    val miniPlayerSwipeChangesTrack = MutableStateFlow(false)
    /** Lets an upward swipe on the mini-player open the expanded player. */
    val miniPlayerSwipeUpExpands = MutableStateFlow(true)
    /** Lets a downward swipe dismiss the mini-player. */
    val miniPlayerSwipeDownDismisses = MutableStateFlow(true)
    /** Keeps the bottom navigation and mini player expanded while scrolling. */
    val lockBottomBarExpanded = MutableStateFlow(false)
    /** Grid column counts per page, keyed by [GridKind.key]. */
    val gridColumns = MutableStateFlow<Map<String, Int>>(emptyMap())
    /** Draws grid item titles over the artwork instead of below it. */
    val gridTitleOverlay = MutableStateFlow(false)
    /** Hides the play affordance drawn over playlist covers in the Library grid. */
    val hideLibraryGridPlaylistPlayButton = MutableStateFlow(false)
    /** Hides the explanatory tap-to-create caption on the new-playlist tile. */
    val hideLibraryNewPlaylistTapLabel = MutableStateFlow(true)
    /** Uses a frosted surface for the Library's create/import playlist chooser. */
    val frostedLibraryNewPlaylistMenu = MutableStateFlow(true)
    /** Uses a frosted surface for overflow menus on Library collections. */
    val frostedLibraryOverflowMenu = MutableStateFlow(true)
    /** Shows the SongRec action beside the Library search field. */
    val showSongRecognitionIcon = MutableStateFlow(true)
    /** User-selected artwork and wordmark for the virtual Favorites collection. */
    val favoritePlaylistCoverUri = MutableStateFlow<String?>(null)
    val favoritePlaylistLogoUri = MutableStateFlow<String?>(null)
    /** Tints playlist action menus in the Library grid from their cover art. */
    val libraryGridPlaylistMenuUsesArtworkColor = MutableStateFlow(true)
    /** Uses the selected song or collection artwork palette in add-to-playlist sheets. */
    val addToPlaylistMenuUsesArtworkColor = MutableStateFlow(true)
    /** Uses the playlist page artwork palette for track menus opened inside it. */
    val playlistTrackMenuUsesArtworkColor = MutableStateFlow(true)
    /** Uses the playlist artwork palette for its per-playlist playback settings dialog. */
    val playlistPlaybackSettingsUseArtworkColor = MutableStateFlow(true)
    /** Optional typography overrides on the expanded player header, in scaled-independent units. */
    val playerTitleFontSizeSp = MutableStateFlow(20f)
    val playerArtistFontSizeSp = MutableStateFlow(20f)
    /** Size of the central play/pause glyph, in dp; the legacy size is 62dp. */
    val playerPlayPauseIconSizeDp = MutableStateFlow(62f)
    /** Corner rounding of the central play/pause button; 100 keeps the original circle. */
    val playerPlayPauseCornerRadiusPercent = MutableStateFlow(100)
    /** BitChord-style scale/fade handoff for the expanded player's play/pause glyph. */
    val playerPlayPauseAnimation = MutableStateFlow(true)
    /** BitChord-style conveyor motion for expanded-player previous/next controls. */
    val playerSkipAnimations = MutableStateFlow(false)
    /** Extra spacing between player transport buttons, up to the available row width. */
    val playerTransportButtonSpacingDp = MutableStateFlow(0f)
    /** Extra spacing between the player action buttons below the volume row. */
    val playerActionButtonSpacingDp = MutableStateFlow(0f)
    /** Adds a queue-ordered gradient of the distinct album artwork colours behind the player. */
    val playerQueueRainbowBackdrop = MutableStateFlow(false)
    /** Adds a track-order gradient of distinct album artwork colours behind collection song lists. */
    val collectionQueueRainbowBackdrop = MutableStateFlow(true)
    /** Scales previous/next and seek glyphs next to the central play button. */
    val playerSideControlScale = MutableStateFlow(1f)
    /** Scales shuffle, repeat, and other action glyphs at the outer ends of the transport row. */
    val playerOuterActionControlScale = MutableStateFlow(1f)
    /** Independent vertical offsets for the seek bar, lyric strip, transport, and lower actions. */
    val playerSeekBarVerticalOffsetDp = MutableStateFlow(0)
    val playerLyricsStripVerticalOffsetDp = MutableStateFlow(0)
    val playerTransportVerticalOffsetDp = MutableStateFlow(0)
    val playerBottomActionsVerticalOffsetDp = MutableStateFlow(0)
    /** Strength of the artwork-matched lower blur in the full-screen player. */
    val fullBleedArtworkBottomBlurStrengthDp = MutableStateFlow(0)
    /** Extends the album art softly into the player background, like BitChord. */
    val bitChordStylePlayerBlur = MutableStateFlow(false)
    /** Uses the square-art mesh backdrop while lyrics or queue panels cover full-bleed artwork. */
    val fullBleedPanelsUseSquareBackdrop = MutableStateFlow(true)
    /** Hides only the word label on the play button in collection detail pages. */
    val hidePlaylistPlayButtonLabel = MutableStateFlow(false)
    /** Uses a white background and black play glyph for collection detail pages. */
    val whiteCollectionPlayButton = MutableStateFlow(true)
    /** Shows the small drag handle at the top of the expanded player by default. */
    val showPlayerTopGrabber = MutableStateFlow(true)
    /** Uses white controls with black glyphs below album and playlist artwork. */
    val whiteCollectionActionButtons = MutableStateFlow(false)
    /** Replaces the settings gear on the main top bar with an overflow glyph. */
    val settingsTopBarUsesMoreIcon = MutableStateFlow(false)
    /** Hides the root-tab app bar while leaving its floating Settings action. */
    val rootTabFloatingSettingsOnly = MutableStateFlow(false)
    /** Uses a BitChord-style large page heading in place of the centered root-tab bar. */
    val rootTabLargeHeader = MutableStateFlow(true)
    /** Uses English names for root-tab labels even when the app language is localized. */
    val rootTabLabelsEnglish = MutableStateFlow(true)
    /** Chooses the Home tab's label independently of other root-tab labels. */
    val homeTabTitleMode = MutableStateFlow(HomeTabTitleMode.HOME)
    /** Hides the floating root-tab Settings action after the page scrolls. */
    val hideSettingsIconOnScroll = MutableStateFlow(true)
    /** Keeps the Songs, Albums and Artists title bar visible while scrolling. */
    val pinMusicLibraryTopBar = MutableStateFlow(false)
    /** Keep root-tab headers hidden while reversing direction; reveal only at the list top. */
    val keepMusicLibraryTopBarHiddenUntilTop = MutableStateFlow(true)
    /** Limits Library edge overscroll to a short, spring-settled pull. */
    val stopLibraryAtScrollBounds = MutableStateFlow(true)
    /** Hides the inline quick-search field in local Songs, Albums, Artists and Playlists. */
    val hideLocalQuickSearch = MutableStateFlow(false)
    val launcherIcon = MutableStateFlow(LauncherIcon.PINK)
    val frostedQueueManager = MutableStateFlow(false)
    /** Blurs the player behind its action menu without changing the menu layout or colors. */
    val playerDetailsMenuGlass = MutableStateFlow(true)
    val queueArtworkMode = MutableStateFlow(QueueArtworkMode.SQUARE)
    /** Follows the active player-menu colour mode; off forces the current artwork palette. */
    val queueManagerUsesOriginalMenuColors = MutableStateFlow(true)
    val frostedPlayerDetails = MutableStateFlow(true)
    /** Master switch for artwork colours on sheets opened from the player. */
    val playerPopupsUseArtworkColor = MutableStateFlow(true)
    /** Draws the current player's actual mesh backdrop behind action menus and pop-up sheets. */
    val playerMenusUsePlayerBackgroundColor = MutableStateFlow(false)
    /** Removes player popup drag handles and their dedicated top spacing. */
    val hidePlayerPopupHandles = MutableStateFlow(true)
    /** Artwork-colored background for local track metadata and file details. */
    val detailsSheetArtworkBackdrop = MutableStateFlow(true)
    /** Uses the current track's player backdrop and player palette in the tag editor. */
    val tagEditorUsesPlayerDesign = MutableStateFlow(true)
    /** Shows a non-empty COMMENT tag in the local track details sheet. */
    val showEmbeddedComment = MutableStateFlow(true)
    /** Replaces the queue manager's text action with a compact equals glyph. */
    val queueManagerEqualsIcon = MutableStateFlow(false)
    /** Uses the compact native-style saved queue manager in place of its legacy sheet. */
    val redesignedSavedQueueManager = MutableStateFlow(true)
    /** Hides the saved-queue manager title; visible by default. */
    val hideQueueManagerTitle = MutableStateFlow(false)
    /** Hides only the save-current-queue section heading in the redesigned queue manager. */
    val hideSavedQueueHeading = MutableStateFlow(true)
    /** Hides the saved-queues section heading in the redesigned queue manager. */
    val hideSavedQueuesHeading = MutableStateFlow(true)
    /** Hides the queue heading while keeping its actions available. */
    val hideQueueLabel = MutableStateFlow(true)
    /** Replaces the queue heading text with a music-note glyph. */
    val queueHeadingMusicNoteIcon = MutableStateFlow(false)
    /** Uses an italic English heading in place of the queue label. */
    val queueHeadingItalicPlayQueue = MutableStateFlow(false)
    /** Replaces the clear-queue label with a trash icon. */
    val queueClearTrashIcon = MutableStateFlow(false)
    /** Optional transport controls shown in the live queue header. */
    val queueShowShuffleControl = MutableStateFlow(false)
    val queueShowRepeatControl = MutableStateFlow(false)
    val queueShowAutoMixControl = MutableStateFlow(false)
    val queueShowAutoPlayControl = MutableStateFlow(false)
    /** Hides explicit-content E badges without changing catalogue metadata. */
    val hideExplicitBadge = MutableStateFlow(true)
    /** Hides the heading and its vertical gap in the playback tuning sheet. */
    val hidePlaybackTuningTitle = MutableStateFlow(true)
    /** Draws speed and pitch controls with the player's hairline seek/volume bars. */
    val playbackTuningThinSliders = MutableStateFlow(true)

    /** How closely automatic lyric lookups must match the current track. */
    val lyricsAutoStrictness = MutableStateFlow("STANDARD")

    /** Keep a media volume for this app apart from other apps (off by default). */
    val volumeHandoff = MutableStateFlow(false)

    /** Keep playing similar music once the queue runs out. */
    val autoplay = MutableStateFlow(true)
    val autoplaySource = MutableStateFlow(AutoplaySource.YOUTUBE_MUSIC)

    /** Whether the queue is held in shuffled order (Mix button). */
    val shuffleEnabled = MutableStateFlow(false)
    /** Gives tracks with play history a higher chance when a queue is shuffled. */
    val weightedShuffleEnabled = MutableStateFlow(false)

    /** Android audio-focus gain request: 0 disables focus and 1–4 select focus gain types. */
    val audioFocusLevel = MutableStateFlow(1)

    /** Repeat mode for the player — Off, All, or One. */
    val repeatMode = MutableStateFlow(Player.REPEAT_MODE_OFF)
    /** Restart the first queue item after the last item ends. */
    val restartQueueWhenEnded = MutableStateFlow(false)
    /** Advance through queued tracks with Repeat off, then stop at the queue end. */
    val advanceQueueWhenRepeatOff = MutableStateFlow(true)
    val mediaControlFavoriteUsesStar = MutableStateFlow(false)
    val mediaControlSecondaryAction = MutableStateFlow(MediaControlSecondaryAction.SHUFFLE)
    val hideMediaControlCustomActions = MutableStateFlow(false)

    /** Put the playing track's codec, bitrate and sample rate on the player. */
    val showNerdStats = MutableStateFlow(false)
    /** Shows a jump to the most replayed section when YouTube or synced lyrics identifies one. */
    val showBestPart = MutableStateFlow(false)
    /** Keep technical stats over the artwork instead of toggling the quality badge. */
    val nerdStatsAlwaysOnArtwork = MutableStateFlow(false)

    /** Freezes the main player's mesh gradient instead of letting it drift/crossfade. */
    val reduceAnimation = MutableStateFlow(false)

    /** Moves the player artwork between the mini and full player, and animates lyric changes. */
    val playerArtworkTransition = MutableStateFlow(true)
    /** Opt-in Walkman-inspired layout for the expanded player surface. */
    val walkmanPlayerStyle = MutableStateFlow(false)
    /** Screenshot-inspired classic transport layout; off by default. */
    val retroPlayerMode = MutableStateFlow(false)
    /** Expanded-player layout selector. STANDARD keeps the established appearance. */
    val nowPlayingSkin = MutableStateFlow(NowPlayingSkin.STANDARD)
    val retroPlayerBackground = MutableStateFlow(RetroPlayerBackground.BLACK)

    /** Speed and fluidity of the floating tab selection animation. */
    val pillMotionStyle = MutableStateFlow(PillMotionStyle.DEFAULT)

    /** Requests a sustained high-refresh UI. Off keeps Android's automatic policy. */
    val highPerformanceMode = MutableStateFlow(false)

    /** Preferred UI refresh rate while [highPerformanceMode] is enabled. */
    val performanceRefreshRate = MutableStateFlow(DEFAULT_PERFORMANCE_REFRESH_RATE)

    /** Stop playback when the app is swiped away from the recent apps screen. */
    val stopOnTaskRemoved = MutableStateFlow(false)

    /** Hides the volume slider on the main player, leaving the rest of the layout to reflow. */
    val hideVolumeBar = MutableStateFlow(false)
    /** Lets full-screen artwork use the extra height when the player volume bar is hidden. */
    val expandFullScreenArtworkWhenVolumeBarHidden = MutableStateFlow(false)

    /** Hides the seek bar and timestamps while a live radio station is playing. */
    val hideRadioPlaybackBar = MutableStateFlow(true)
    val hideRadioTopLabels = MutableStateFlow(false)
    /** Visible player seek-bar thickness in dp. */
    val playerSeekBarThicknessDp = MutableStateFlow(7)
    /** Visible player volume-bar thickness in dp. */
    val playerVolumeBarThicknessDp = MutableStateFlow(6)
    /** Vertical offset for the volume slider and its speaker icons in the player. */
    val playerVolumeBarVerticalOffsetDp = MutableStateFlow(0)

    /** Swiping a song row plays it next instead of adding it to the end of the queue. */
    val swipeToPlayNext = MutableStateFlow(false)

    /** Once a song has been suggested or played this session, AutoPlay won't offer it again. */
    val dontRepeatSuggestions = MutableStateFlow(false)

    /** Drops haze blur (status bar, mini player, bottom fade, lyrics focus) for a solid-fill look. */
    val reduceDynamicBlur = MutableStateFlow(false)

    /** Real backdrop-sampled glass (blur, lens refraction) on the floating nav bar, Android 12+ only. */
    val liquidGlass = MutableStateFlow(false)

    /** Previous liquid-glass rendering retained as an explicit compatibility option. */
    val liquidGlassLegacy = MutableStateFlow(false)
    /** BitChord's upstream Apple-inspired glass renderer, independently selectable from the older looks. */
    val liquidGlassApple = MutableStateFlow(false)

    /** Advertises the phone as a local UPnP/DLNA MediaRenderer while enabled. */
    val dlnaRendererEnabled = MutableStateFlow(false)
    /** Persisted acknowledgement for the one-time warning before enabling DLNA. */
    val dlnaRendererWarningAcknowledged = MutableStateFlow(false)

    /** Optional playback visualization controls; both are off until enabled by the listener. */
    val showAnalogDigitalPeakMeter = MutableStateFlow(false)
    val showSpectrumAnalyzer = MutableStateFlow(false)
    val milkDropVisualizerEnabled = MutableStateFlow(false)

    /** When true, uses the classic stacked mini player + bottom bar instead of the collapsible floating bar. */
    val classicNavBar = MutableStateFlow(false)

    /** When true, hides labels in the bottom navigation bar and displays only icons. */
    val hideNavigationBarLabels = MutableStateFlow(false)

    /** Replaces the bottom navigation tabs with a single popup-menu button. */
    val mainNavigationTabsPopup = MutableStateFlow(false)
    /** Independent Lucide icon choices for each main and local-library tab. */
    val lucideTabIcons = MutableStateFlow<Set<String>>(emptySet())

    /** Replaces the long settings list with category → setting navigation. */
    val settingsHierarchicalNavigation = MutableStateFlow(false)

    /** Uses BitChord-style category cards while browsing hierarchical settings. */
    val settingsBitChordCategoryStyle = MutableStateFlow(true)

    /** Main navigation destinations the user wants to keep in the bottom bar. */
    val visibleMainNavigationTabs = MutableStateFlow(MainNavigationTabs.defaultVisibleTabs())
    val mainNavigationTabOrder = MutableStateFlow<List<MainNavigationTab>>(MainNavigationTabs.normalizeOrder(emptyList()))
    val startupTab = MutableStateFlow(MainNavigationTab.SONGS)

    /** System UI preferences; bars remain transiently revealable by swipe when hidden. */
    val showStatusBar = MutableStateFlow(true)
    /** Hide Android's status bar while a playlist is open from the Library tab. */
    val hideStatusBarInLibraryPlaylists = MutableStateFlow(true)
    /** Status bar visibility while the player is expanded over the library. */
    val showPlayerStatusBar = MutableStateFlow(true)
    /** Shares the actual visible player as an app-content screenshot by default. */
    val shareNowPlayingScreenshot = MutableStateFlow(true)
    val instantStatusBarOnPlayerClose = MutableStateFlow(true)
    val showNavigationBar = MutableStateFlow(true)
    /** Uses Android's user-confirmed screen pinning and exposes the player over the lock screen. */
    val musicOnlyDeviceMode = MutableStateFlow(false)
    val keepScreenOn = MutableStateFlow(false)
    /** Show a custom player over the system keyguard when the display wakes. */
    val lockScreenPlayer = MutableStateFlow(false)
    /** Also show the lock-screen player when the current track is paused. */
    val lockScreenWhenPaused = MutableStateFlow(false)
    /** Use the large stacked clock rather than the compact date-and-time line. */
    val lockScreenLargeClock = MutableStateFlow(true)
    /** Allow Canvas and other animated artwork on the lock-screen player. */
    val lockScreenAnimatedArtwork = MutableStateFlow(true)
    /** Use a portrait frame for still artwork on the lock-screen player. */
    val lockScreenTallArtwork = MutableStateFlow(true)
    /** Show the flashlight and secondary action buttons under the lock-screen controls. */
    val lockScreenQuickActions = MutableStateFlow(true)
    /** When true, the secondary lock-screen action opens the secure camera instead of BitChord. */
    val lockScreenCameraAction = MutableStateFlow(false)
    /** Draws the lock-screen flashlight button as the Apple-style torch instead of the bolt. */
    val lockScreenAppleFlashlight = MutableStateFlow(true)
    /** Keeps the display awake while the full lyrics panel is open. */
    val keepScreenOnDuringLyrics = MutableStateFlow(true)
    val screenOrientationMode = MutableStateFlow(ScreenOrientationMode.SYSTEM)
    val favoriteUsesStar = MutableStateFlow(true)
    val playerQuickActions = MutableStateFlow<List<PlayerQuickAction>>(emptyList())
    /** Removes translucent circular discs behind quick action glyphs. */
    val hidePlayerQuickActionCircles = MutableStateFlow(false)
    val playerQuickActionScale = MutableStateFlow(1f)
    val playerQuickActionLiquidGlass = MutableStateFlow(false)
    /** Removes active-state discs behind the transport and player-action buttons at the bottom. */
    val hidePlayerControlHighlightCircles = MutableStateFlow(false)
    /** Integrates other apps' media sessions only after the user enables it. */
    val externalMediaControlEnabled = MutableStateFlow(false)
    /** Spotify Web API and official-app playback integration is opt-in. */
    val spotifyIntegrationEnabled = MutableStateFlow(false)
    /** UCRT-inspired DAR PCM upsampling; excluded from bit-perfect output. */
    val darPcmUpsamplingEnabled = MutableStateFlow(false)
    /** Optional Pioneer MSR PCM restoration; requires 96 kHz output and a supported ARM ABI. */
    val pioneerMsrEnabled = MutableStateFlow(false)
    /** Music Center-aligned Sony DSEE HX HEQ/DSX processing; opt-in and excluded from bit-perfect output. */
    val dseeHxEnabled = MutableStateFlow(false)
    /** DSD-to-PCM playback path; disabled until explicitly selected. */
    val dsdPlaybackEnabled = MutableStateFlow(false)
    /** Converts selected local formats that Media3 cannot decode into disposable PCM WAV files. */
    val ffmpegUnsupportedAudioTranscodeEnabled = MutableStateFlow(true)
    /** Enables the opt-in, offline vocal/accompaniment stem export action. */
    val vocalSeparationEnabled = MutableStateFlow(false)
    /** Renders local and YouTube video frames in the app alongside the audio player. */
    val inAppVideoPlaybackEnabled = MutableStateFlow(false)
    /** Shows the explicit YouTube video/audio version switch; hidden unless requested. */
    val showVideoAudioVersionButton = MutableStateFlow(false)
    val hiddenPlayerDetailsActions = MutableStateFlow<Set<PlayerDetailsAction>>(emptySet())
    val playerDetailsActionOrder = MutableStateFlow(DEFAULT_PLAYER_DETAILS_ACTION_ORDER)
    /** The cutter is opt-in because it exports a re-encoded, edited copy of a track. */
    val audioCutterEnabled = MutableStateFlow(false)
    /** Player backdrop blur in dp; zero draws sampled colours sharply. */
    val artworkBackdropBlurDp = MutableStateFlow(32f)
    val persistentLocalArtwork = MutableStateFlow(true)
    /** Refreshes MediaStore tags when a local playlist detail is pulled down. */
    val refreshPlaylistTagsOnPull = MutableStateFlow(true)
    /** Controls only the indicator shown while refreshing a local playlist. */
    val playlistRefreshIndicatorStyle = MutableStateFlow(PlaylistRefreshIndicatorStyle.ORIGINAL)
    /** Uses cover/folder/albumart sidecars when an audio file has no embedded cover. */
    val folderArtworkFallbackMode = MutableStateFlow(FolderArtworkFallbackMode.DISABLED)

    /** Blurs unfocused lyric lines, keeping the active line sharp. */
    val lyricsBlur = MutableStateFlow(true)
    /** Strength of the unfocused-lyrics blur. 1f preserves the existing appearance. */
    val lyricsBlurStrength = MutableStateFlow(1f)

    /** When enabled, lyrics embedded in the audio tags take precedence over sidecar/downloaded LRC. */
    val preferEmbeddedLocalLyrics = MutableStateFlow(false)

    /** Removes timestamped songwriter/composer/arranger metadata from NetEase lyrics. */
    val removeNeteaseLyricCredits = MutableStateFlow(true)

    /** Keeps Japanese-script lines when NetEase returns Japanese and Chinese translations together. */
    val keepJapaneseNeteaseLyricLines = MutableStateFlow(true)

    /** Removes the leading brace-wrapped credit block found in some NetEase lyric responses. */
    val removeNeteaseLeadingBraceCredits = MutableStateFlow(true)

    /** Converts simplified Chinese glyphs in NetEase lyrics to Japanese kanji forms. */
    val convertNeteaseToJapaneseKanji = MutableStateFlow(true)

    /** Removes QQ Music's opening title row and Chinese composer/arranger credits. */
    val removeQqMusicLyricMetadata = MutableStateFlow(true)

    /** Removes numeric timing artifacts occasionally returned inside QQ Music lyric text. */
    val removeQqMusicTimestampArtifacts = MutableStateFlow(true)

    /** Converts common Traditional Chinese forms in FollowLyrics to Japanese shinjitai. */
    val convertFollowLyricsToJapaneseKanji = MutableStateFlow(true)

    /** Converts simplified Chinese in FollowLyrics lyrics into Japanese kanji forms. */
    val convertFollowLyricsSimplifiedToJapaneseKanji = MutableStateFlow(true)

    /** Removes FollowLyrics songwriter and composer credit rows. */
    val removeFollowLyricsCreditRows = MutableStateFlow(true)

    /** Converts KuGou's simplified Chinese lyric glyphs to Japanese kanji forms. */
    val convertKugouToJapaneseKanji = MutableStateFlow(true)

    /** Removes KuGou's opening title and songwriter/composer credit rows. */
    val removeKugouLyricMetadata = MutableStateFlow(true)

    /** Removes a timestamped simplified-Chinese credit row at the end of Kuwo lyrics. */
    val removeKuwoTrailingTimestamp = MutableStateFlow(true)

    /** Converts selected traditional glyphs only when lyrics contain Japanese kana. */
    val convertLyricsTraditionalToJapaneseKanji = MutableStateFlow(true)

    /** Adds an optional on-device translation below each original lyric line. */
    val translateLyricsWithPlamo = MutableStateFlow(false)

    /** Hides the transient on-device translation progress status in the lyrics panel. */
    val hideLyricsTranslationProgress = MutableStateFlow(false)

    /** Optional close control for the lyrics panel; hidden by default. */
    val showLyricsCloseButton = MutableStateFlow(false)

    /** Hides generated playback/mood copy in the one-line lyrics strip. */
    val hideLyricsStatusText = MutableStateFlow(false)

    /** Hides the lyrics-panel note when lyrics were stored in a downloaded file. */
    val hideLyricsSavedMessage = MutableStateFlow(false)

    /** Hides the empty-result label in the lyrics panel and the one-line player strip. */
    val hideLyricsUnavailableLabel = MutableStateFlow(false)

    /** Hides the music-note glyph used to mark instrumental gaps in synced lyrics. */
    val hideLyricsGapNote = MutableStateFlow(true)

    /** Optional transport shortcuts shown in the lyrics header when its status pill is hidden. */
    val showLyricsPreviousControl = MutableStateFlow(false)
    val showLyricsPlayPauseControl = MutableStateFlow(false)
    val showLyricsNextControl = MutableStateFlow(false)
    /** Icon size for optional transport controls in the lyrics header, in dp. */
    val lyricsTransportControlSize = MutableStateFlow(22f)
    /** Centers optional transport controls in the lyrics header instead of aligning them to the close button. */
    val lyricsTransportControlsCentered = MutableStateFlow(false)

    /** Multiplier applied to the lyrics panel's existing synced/unsynced type sizes. */
    val lyricsFontScale = MutableStateFlow(1f)
    /** Shows Japanese readings written as `漢字((かんじ))` above their base text. */
    val showLyricsFurigana = MutableStateFlow(false)
    /** Uses sub-millisecond frame-clock interpolation for word/character lyric sweeps. */
    val smoothCharacterLyrics = MutableStateFlow(true)
    /** Shrinks one-line lyric text to fit the available width without truncation. */
    val autoFitOneLineLyrics = MutableStateFlow(false)
    /** Shows compact source chips and caps the lyric-search provider list at roughly half a screen. */
    val compactLyricsSearchSources = MutableStateFlow(true)

    val lyricsTextAlignment = MutableStateFlow(LyricsTextAlignment.CENTER)

    /** Single-tap action; double-tap seeking remains independently configurable. */
    val artworkTapAction = MutableStateFlow(ArtworkTapAction.LYRICS)

    /** Replaces track navigation with ±5-second seeking in the lyrics sync editor. */
    val lyricsSyncFiveSecondSeek = MutableStateFlow(true)

    /** Uses the artwork area as an expanded lyrics view while leaving playback controls visible. */
    val lyricsReplaceArtworkOnly = MutableStateFlow(false)

    /** Hides the compact song/artwork/actions header while the player lyrics view is open. */
    val hidePlayerHeaderDuringLyrics = MutableStateFlow(false)

    /** Presentation-only switch for the one-line lyric above the seek bar. */
    val showPlayerLyricsStrip = MutableStateFlow(true)
    /** Hides only the seek-bar lyric strip's disclosure glyph; the row remains clickable. */
    val hidePlayerLyricsStripChevron = MutableStateFlow(true)

    /** Blocks app-managed network requests while keeping local and cached media available. */
    val offlineMode = MutableStateFlow(false)
    /** App-wide HTTP/SOCKS proxy. The password is kept in AuthStore, not preferences. */
    val proxyEnabled = MutableStateFlow(false)
    val proxyProtocol = MutableStateFlow(ProxyProtocol.HTTP)
    val proxyHost = MutableStateFlow("")
    val proxyPort = MutableStateFlow(0)
    val proxyUsername = MutableStateFlow("")
    val proxyPassword = MutableStateFlow("")
    /** In-app DNS-over-HTTPS selection; OFF preserves Android's system resolver. */
    val secureDnsMode = MutableStateFlow(SecureDnsMode.OFF)
    val secureDnsCustomUrl = MutableStateFlow("")
    val proxyConfig: ProxyConfig
        get() = ProxyConfig(
            enabled = proxyEnabled.value,
            protocol = proxyProtocol.value,
            host = proxyHost.value,
            port = proxyPort.value,
            username = proxyUsername.value,
            password = proxyPassword.value,
        )
    /** Last selected Radiko prefecture; kept in the shared settings backup. */
    val radioAreaId = MutableStateFlow("JP13")
    /** The selected radio catalog. Radiko remains the default for existing installs. */
    val radioService = MutableStateFlow(RadioService.RADIKO)

    /** YouTube Music catalog/search/playback is opt-in; fresh installs make no YouTube requests. */
    val youtubeMusicEnabled = MutableStateFlow(false)

    /** Whether the search screen should start on YouTube Music instead of this device. */
    val youtubeMusicSearchDefault = MutableStateFlow(false)
    /** Include ordinary YouTube video uploads among YouTube Music search results. */
    val includeYoutubeMusicVideosInSearch = MutableStateFlow(true)
    /** Requests SponsorBlock segments only for YouTube-origin tracks. */
    val sponsorBlockEnabled = MutableStateFlow(false)
    /** Paint returned SponsorBlock ranges on the player seekbar; independent of skipping. */
    val sponsorBlockSeekbarColors = MutableStateFlow(true)
    /** SponsorBlock segment categories selected for automatic skipping. */
    val sponsorBlockCategories = MutableStateFlow(SponsorBlockCategory.defaultSelection)

    /** Whether an app-managed YouTube Music request may leave this device. */
    val youtubeMusicNetworkAllowed: Boolean
        get() = youtubeMusicEnabled.value && !offlineMode.value

    /** Hides the confirmed lossless quality badge on the player, without affecting audio. */
    val hideLosslessLabel = MutableStateFlow(false)

    /** Shows the track's full duration instead of the remaining time on the player scrubber. */
    val showTrackDurationInsteadOfRemaining = MutableStateFlow(false)

    /** Shows externally opened audio in a small overlay above other apps. */
    val popupExternalAudioPlayer = MutableStateFlow(false)

    /** Applies ReplayGain metadata to decoded local PCM when enabled. */
    val replayGainEnabled = MutableStateFlow(false)
    val replayGainAlbumMode = MutableStateFlow(false)
    val replayGainLevelingMode = MutableStateFlow(ReplayGainLevelingMode.STANDARD)
    val replayGainPreampDb = MutableStateFlow(0f)
    val replayGainPreventClipping = MutableStateFlow(true)

    /** Independently normalizes local tracks toward a BS.1770 integrated LUFS target. */
    val ebuR128Enabled = MutableStateFlow(false)
    val ebuR128TargetLufs = MutableStateFlow(-14f)

    /** User selected, app-private FIR impulse response for the optional convolution stage. */
    val convolutionEqEnabled = MutableStateFlow(false)
    val convolutionEqImpulseName = MutableStateFlow("")

    /** Adds a bounded, clipping-limited gain stage to decoded PCM. Disabled by default. */
    val volumeBoostEnabled = MutableStateFlow(false)
    val volumeBoostDb = MutableStateFlow(6f)

    /** Whole-widget opacity shared by every home-screen widget. */
    val widgetOpacity = MutableStateFlow(65f)
    /** Opacity for widget background surfaces, without changing artwork or controls. */
    val widgetBackgroundOpacity = MutableStateFlow(100f)
    @Deprecated("Use widgetOpacity")
    val pillWidgetOpacity: MutableStateFlow<Float> = widgetOpacity

    /** Normalizes YouTube-origin tracks from the loudness metadata already returned by StreamResolver. */
    val loudnessNormalization = MutableStateFlow(true)
    /** Skips loudness normalization while the phone's built-in speaker is the active output. */
    val loudnessOffOnSpeaker = MutableStateFlow(true)

    /** Places the favorite action beside the track menu instead of under playback controls. */
    val favoriteBesideTrackMenu = MutableStateFlow(true)

    /** Refuses a play command while Android's music stream volume is zero. */
    val preventPlayAtZeroVolume = MutableStateFlow(false)

    /** Pauses an already-playing local track when Android's music volume reaches zero. */
    val pausePlaybackAtZeroVolume = MutableStateFlow(false)

    /** Presentation-only visibility for the four secondary player controls. */
    val visiblePlayerControls = MutableStateFlow(DEFAULT_PLAYER_CONTROLS)
    val playerControlOrder = MutableStateFlow<List<PlayerControl>>(PlayerControl.entries)
    /** Independent Apple Music-inspired glyph styles for the three player actions. */
    val appleMusicLyricsButtonStyle = MutableStateFlow(false)
    val appleMusicChromecastButtonStyle = MutableStateFlow(false)
    /** Uses the same Auris/Apple Music-inspired output glyph as the Cast button. */
    val appleMusicOutputDeviceButtonStyle = MutableStateFlow(true)
    val appleMusicQueueButtonStyle = MutableStateFlow(false)
    /** Uses BitChord's Apple Music-style popover menus instead of the legacy sheets. */
    val appleMusicStyleMenus = MutableStateFlow(false)

    /** Uses the library glyph for the player shortcut that opens playlists. */
    val useLibraryIconForPlaylistControl = MutableStateFlow(false)
    val hidePlayerArtist = MutableStateFlow(false)
    val hideUnknownPlayerArtist = MutableStateFlow(false)
    /** Hides the unknown artist subtitle only in the mini player. */
    val hideUnknownMiniPlayerArtist = MutableStateFlow(true)
    /** Hides only the literal unknown-artist tag in playlist track lists. */
    val hideUnknownPlaylistArtist = MutableStateFlow(false)
    val centerPlayerTrackInfo = MutableStateFlow(false)
    val playerDetailsVerticalMenu = MutableStateFlow(false)
    val preloadAlbumArtOnStartup = MutableStateFlow(false)

    /**
     * Plays a looping video behind the cover art on the player when one is
     * published for the track — Spotify's Canvas, Apple's motion artwork.
     *
     * Costs a video stream on top of the audio one and reaches three
     * services that have nothing to do with playback, so it stays a switch —
     * but it is the better default, and most tracks resolve to no canvas at
     * all. See [CanvasRepository][com.music.bitchord.data.canvas.CanvasRepository].
     */
    // Motion artwork is a network-backed visual; keep it opt-in on a fresh
    // install so playback does not start additional artwork streams.
    val animatedCanvas = MutableStateFlow(false)

    /**
     * Whether [animatedCanvas] is allowed to actually stream on a metered
     * connection, as distinct from the switch that turns the feature off
     * altogether.
     *
     * Off by default. A canvas clip loops for as long as its track plays,
     * and every loop past the first re-fetches the same few seconds of video
     * — see [CanvasCache][com.music.bitchord.data.canvas.CanvasCache] for why
     * that costs network at all rather than being answered from a buffer —
     * so a few-second clip behind a four-minute track on cellular is not a
     * flat video cost, it is that cost repeated dozens of times per song.
     * That is the shape of the reported 8GB day: still art costs nothing
     * here and stays up regardless of this setting.
     */
    val canvasOverCellular = MutableStateFlow(false)
    /** Search Spotify first when the listener has supplied their Spotify session cookie. */
    val prioritizeSpotifyCanvas = MutableStateFlow(false)

    /**
     * Blows the player's cover art out to a full-bleed banner running off the
     * top of the screen, rather than sitting it in a square card.
     *
     * The treatment motion artwork has always had, applied to still sleeves too.
     * Off restores the card: the sleeve keeps its corners, its shadow and its
     * shrink-while-paused, and only a clip goes full-bleed. Phones only either
     * way — see the hero notes in
     * [NowPlayingScreen][com.music.bitchord.ui.player.NowPlayingScreen].
     */
    val fullBleedArtwork = MutableStateFlow(true)

    /** The selected artwork presentation; the older booleans remain for migration compatibility. */
    val playerArtworkMode = MutableStateFlow(PlayerArtworkMode.FULL_SCREEN)

    /** Animate the full-screen artwork shrinking while a different track's cover loads. */
    val animateFullScreenArtworkOnTrackChange = MutableStateFlow(false)

    /** Adds a modest extra crop to the existing full-bleed artwork presentation. */
    val largerFullBleedArtwork = MutableStateFlow(false)

    /** Frames still covers as a 3:4 portrait stage in the full-screen player. */
    val portraitCoverArt = MutableStateFlow(false)

    /** Preserves non-square still-cover proportions when the full-bleed treatment is off. */
    val keepOriginalArtworkAspectRatio = MutableStateFlow(false)

    /** Shows album and playlist artwork without cropping it into a square tile. */
    val keepCollectionArtworkAspectRatio = MutableStateFlow(false)

    /** Uses the active language for the Library's collection count label. */
    val localizeLibraryCollectionCount = MutableStateFlow(true)

    /** Shows the Library's All filter using the active language. */
    val localizeLibraryAllLabel = MutableStateFlow(true)

    /** Fits preserved non-square covers into square mini-player and lyrics transition frames. */
    val preserveArtworkShapeInCompactTransitions = MutableStateFlow(false)

    /** Keeps the sleeve at its playing size while playback is paused. */
    val keepArtworkFullSizeWhenPaused = MutableStateFlow(false)

    /** Double-tapping the left or right side of the album art seeks 5 seconds backward or forward. */
    val doubleTapToSeek = MutableStateFlow(true)
    /** User-selected seek interval shared by double-tap and optional transport buttons. */
    val seekIntervalSeconds = MutableStateFlow(5)
    /** Minimum audible playback before a track enters recent/play-count history. */
    val recentlyPlayedThresholdSeconds = MutableStateFlow(DEFAULT_RECENT_PLAY_THRESHOLD_SECONDS)
    /** Optional seek-back/forward buttons beside previous/next. */
    val seekButtonMode = MutableStateFlow(SeekButtonMode.LONG_TRACKS_ONLY)
    /** Places optional seek buttons between previous/next and Play instead of outside the track controls. */
    val seekButtonsInsideTrackControls = MutableStateFlow(true)
    /** Replaces the short seek button on either side of the transport when selected. */
    val transportLeftAction = MutableStateFlow(TransportSideAction.NONE)
    val transportRightAction = MutableStateFlow(TransportSideAction.NONE)
    /** Hides the numeric seconds caption beneath optional seek buttons. */
    val hideSeekButtonLabels = MutableStateFlow(false)

    /**
     * Puts v1.5's backdrop back on the player: four quantised blobs drifting
     * behind the whole screen, rather than the artwork's own colours hung off
     * the sleeve's bottom edge.
     *
     * Off by default, because the current backdrop replaced it for two reasons
     * that have not gone away — see [ArtworkMesh][com.music.bitchord.ui.player.ArtworkMesh]
     * for the colour one (a cover that is nine-tenths black with a red stripe
     * comes back from the quantiser as a red screen) and
     * [ArtworkMeshBackdrop][com.music.bitchord.ui.player.ArtworkMeshBackdrop]
     * for the cost one (blobs that drift are a full-screen blur redrawn while
     * they move, where a mesh is drawn once per track and then composited).
     * Kept as a switch because people asked for the old look back, and neither
     * reason is one a listener has to agree with.
     */
    val legacyMeshGradient = MutableStateFlow(false)

    /**
     * Time-synced lyrics on the player, lit up as they are sung.
     *
     * On by default — it is most of the point of the player screen — but it
     * reaches third-party lyric databases for every track played, so it stays
     * a switch, and [lyricsSources] narrows which of them get asked.
     */
    val syncedLyrics = MutableStateFlow(true)
    /** Skips the plain/synced picker for search results and uses synced text when both are present. */
    val autoSelectSyncedLyricsSearchResult = MutableStateFlow(false)

    /** Show the provider picker in the full-screen lyrics panel. */
    val showLyricsSourceSwitcher = MutableStateFlow(true)
    val lyricsGlobeOpensSearch = MutableStateFlow(false)
    /** Automatically search lyric sources when the globe opens the search panel. */
    val lyricsGlobeAutoSearch = MutableStateFlow(true)
    /** Uses the current song's player backdrop and player palette throughout the lyrics editor. */
    val lyricsEditorUsesPlayerDesign = MutableStateFlow(true)
    /** Adds a model-based, one-character CTC result after regular lyric search results. */
    val ctcCharacterSearchEnabled = MutableStateFlow(false)

    /** The databases [syncedLyrics] may ask. Empty is the same as off. Populated dynamically from extensions. */
    val lyricsSources = MutableStateFlow<Set<LyricsSource>>(emptySet())

    /** Optional PaxSenix credential, mirrored only from the encrypted AuthStore. */
    val paxSenixApiKey = MutableStateFlow("")

    /**
     * The order [lyricsSources] are asked in.
     * Reordered from Settings, populated dynamically from extensions.
     */
    val lyricsSourceOrder = MutableStateFlow<List<LyricsSource>>(emptyList())

    /**
     * Off, the highest-priority source to answer at all is taken as the
     * lyrics, word-synced or not. On, a merely line-synced answer is held as
     * a fallback while the rest of [lyricsSourceOrder] is still checked for a
     * word-synced one — worth the extra network calls to some, not to others,
     * which is why it defaults off rather than being how [LyricsRepository]
     * always behaved.
     */
    val prioritizeSyllableSync = MutableStateFlow(false)

    /** When enabled, shows lyrics fetching and Genius scraping logs in the lyrics menu/panel. */
    val showLyricsLogs = MutableStateFlow(false)

    /** When enabled, automatically writes online lyrics into local music files when played. */
    val autoEmbedLyrics = MutableStateFlow(true)

    /** Automatically opens the lyrics panel after lyrics for the current track have been found. */
    val autoShowLyricsOnPlayback = MutableStateFlow(false)
    /** YouTube tracks may auto-fetch only while the master lyrics auto-fetch option is enabled. */
    val autoFetchLyricsOnYoutubePlayback = MutableStateFlow(true)
    /** Placeholders: {title}, {artist}. */
    val lyricsWebSearchQuery = MutableStateFlow(DEFAULT_LYRICS_WEB_SEARCH_QUERY)

    /** Configurable repository URL for remote lyrics extensions (like SpotiFLAC). */
    val lyricsExtensionRepoUrl = MutableStateFlow(DEFAULT_LYRICS_EXTENSION_REPO_URL)

    /** Dynamic lyrics scripts are opt-in because they can make network requests and are third-party code. */
    val lyricsExtensionsEnabled = MutableStateFlow(false)

    /** When enabled, automatically syncs lyrics extensions from the remote repository. */
    val lyricsAutoUpdate = MutableStateFlow(false)

    /** Timestamp of the last successful lyrics extensions sync. */
    val lastLyricsExtensionSyncMs = MutableStateFlow(0L)

    /** Disk budget for cached audio. [AudioCache][com.music.bitchord.playback.AudioCache] evicts past it. */
    val audioCacheLimitBytes = MutableStateFlow(DEFAULT_CACHE_LIMIT_BYTES)

    // ── Replay ──────────────────────────────────────────────────────────────

    /**
     * Whether Replay may work out a genre chart.
     *
     * Its own switch because it is the one part of Replay that isn't purely
     * local: everything else on that page is counted on this device and never
     * leaves it, while a genre has to be looked up by artist name — see
     * [ArtistFacts][com.music.bitchord.data.stats.ArtistFacts]. On by default,
     * since it sends a name and nothing else and the answer is what makes a
     * quarter of the page exist; off, the genre chart simply isn't drawn.
     */
    // Genre enrichment performs a remote lookup per artist. It is opt-in so
    // the default does not disclose listening data.
    val replayGenres = MutableStateFlow(false)

    // ── Library ─────────────────────────────────────────────────────────────

    /** Hides short clips, recorder output and non-music formats from Local Music. */
    val filterNonMusicAudio = MutableStateFlow(true)
    /** Minimum length used by the non-music filter; 30 seconds preserves the former fixed threshold. */
    val localMusicMinimumDurationSeconds = MutableStateFlow(30)
    /** Lets WAV files bypass the non-music filter's duration and recorder-folder checks. */
    val keepWavWhenFilteringNonMusicAudio = MutableStateFlow(false)
    /** Shrinks long playlist names and wraps only when they still cannot fit at the minimum size. */
    val autoFitLibraryPlaylistNames = MutableStateFlow(true)
    /** Replaces playlist titles with their custom logo only on the playlist detail screen. */
    val playlistDetailUseCustomLogo = MutableStateFlow(true)
    /** Sizes a playlist detail logo to the available title area, like an artist signature. */
    val autoEnlargePlaylistDetailLogo = MutableStateFlow(true)
    /** Prevents automatic wrapping in playlist detail titles; explicit newlines remain visible. */
    val playlistDetailTitleNoWrap = MutableStateFlow(true)
    /** Includes configured WebDAV/Jellyfin/OpenSubsonic libraries in local collection views. */
    val includeRemoteSourceMediaInLibrary = MutableStateFlow(false)

    val localMusicSort = MutableStateFlow(LocalMusicSort.TITLE_ASC)
    val downloadedMusicSort = MutableStateFlow(LocalMusicSort.TITLE_ASC)
    val localArtistSort = MutableStateFlow(ArtistSort.MOST_SONGS)
    val downloadedArtistSort = MutableStateFlow(ArtistSort.MOST_SONGS)
    val localAlbumSort = MutableStateFlow(CollectionSort.TITLE_ASC)
    val downloadedAlbumSort = MutableStateFlow(CollectionSort.TITLE_ASC)
    val localArtistManualOrder = MutableStateFlow<List<String>>(emptyList())
    val downloadedArtistManualOrder = MutableStateFlow<List<String>>(emptyList())
    val localAlbumArtistManualOrder = MutableStateFlow<List<String>>(emptyList())
    val downloadedAlbumArtistManualOrder = MutableStateFlow<List<String>>(emptyList())
    val localAlbumManualOrder = MutableStateFlow<List<String>>(emptyList())
    val downloadedAlbumManualOrder = MutableStateFlow<List<String>>(emptyList())
    val localSongsViewType = MutableStateFlow(LibraryViewType.LIST)
    val localAlbumsViewType = MutableStateFlow(LibraryViewType.GRID)
    val localArtistsViewType = MutableStateFlow(LibraryViewType.GRID)
    val visibleLocalLibraryTabs = MutableStateFlow(LocalLibraryTab.entries.filterNot { it == LocalLibraryTab.GENRES }.toSet())
    val localLibraryTabOrder = MutableStateFlow<List<LocalLibraryTab>>(LocalLibraryTab.entries.toList())
    val localFolderHierarchy = MutableStateFlow(false)
    /** Reopens the folder browser at its last visited folder; enabled for new installs. */
    val rememberLastOpenedFolder = MutableStateFlow(true)
    /** Last folder is device-local because paths and storage permissions are device-specific. */
    val lastOpenedFolderPath = MutableStateFlow("")
    val fullScreenCollectionArtwork = MutableStateFlow(true)
    /** Keeps the full-resolution cover for playlist art pages in app-private persistent storage. */
    val persistentPlaylistArtwork = MutableStateFlow(true)
    val playlistDetailActionOrder = MutableStateFlow(DEFAULT_PLAYLIST_DETAIL_ACTION_ORDER)
    val albumDetailActionOrder = MutableStateFlow(DEFAULT_ALBUM_DETAIL_ACTION_ORDER)
    val artistDetailActionOrder = MutableStateFlow(DEFAULT_ARTIST_DETAIL_ACTION_ORDER)
    /** Shows playlist detail controls as translucent Liquid Glass surfaces. */
    val playlistDetailLiquidGlassButtons = MutableStateFlow(false)
    /** Relative size of the playlist detail play control; kept at 1.3× for new installs. */
    val playlistDetailPlayButtonScale = MutableStateFlow(1.3f)
    /** Relative size of the album detail play control; new installs use 1.2×. */
    val albumDetailPlayButtonScale = MutableStateFlow(1.2f)
    val playlistPlaybackSettingsSortStyle = MutableStateFlow(true)
    val playlistTrackMenuSortStyle = MutableStateFlow(true)
    val playerDetailsMenuSortStyle = MutableStateFlow(false)
    /** Saturation of playlist artwork colors, changed without increasing their brightness. */
    val playlistArtworkVibrancy = MutableStateFlow(PlaylistArtworkVibrancy.MEDIUM)
    /** Enables creation of rule-based local smart playlists; kept opt-in. */
    val smartPlaylistsEnabled = MutableStateFlow(false)
    /** On wide layouts, replaces the left page with synced lyrics beside the docked player. */
    val tabletFullscreenPlayer = MutableStateFlow(false)
    /** App-local YouTube Music albums and playlists saved for quick access. */
    val savedYoutubeCollections = MutableStateFlow<List<SavedYoutubeCollection>>(emptyList())
    /** Hides collection page titles while keeping floating back/settings actions available. */
    val hideCollectionTopBar = MutableStateFlow(true)
    /** Hides floating back/settings controls only on album or playlist artwork pages. */
    val hideFloatingCollectionControls = MutableStateFlow(true)
    val artistsOpenAlbums = MutableStateFlow(false)
    val shuffleArtistAlbums = MutableStateFlow(false)
    /** Deezer lookup for album-artist portraits; off keeps album artists local by default. */
    val onlineAlbumArtistArtwork = MutableStateFlow(false)
    /** Allows Deezer lookups for artist portraits. Resetting artist art turns this off. */
    val artistDeezerArtworkEnabled = MutableStateFlow(true)
    /** Shows a floating shuffle action on the main Songs tab. */
    val songsShuffleFloatingButton = MutableStateFlow(true)
    /** Player artist navigation defaults to a local/online hybrid. */
    val playerArtistPageMode = MutableStateFlow(PlayerArtistPageMode.HYBRID)
    /** Artist landing pages include this device's albums and playlists by default. */
    val showLocalArtistSections = MutableStateFlow(true)
    /** Artist pages show YouTube's recommended artist-channel shelves by default. */
    val showArtistRecommendations = MutableStateFlow(true)
    /** The artist overview remains visible unless explicitly hidden. */
    val showArtistOverview = MutableStateFlow(true)
    /** Centers the artist name in the artist detail hero. */
    val centerArtistDetailName = MutableStateFlow(true)
    /** Labels the artist-page top-song shelf as the general track list by default. */
    val artistDetailMostPlayedLabelAsTracks = MutableStateFlow(true)
    /** Uses the transparent Liquid Glass material on artist shuffle/favorite actions. */
    val artistDetailActionsLiquidGlass = MutableStateFlow(true)
    /** Hides the explanatory AutoPlay line under the queue section title. */
    val hideAutoPlayQueueDescription = MutableStateFlow(false)
    /** Hides the AutoPlay control and its suggested-track section in the queue without changing playback. */
    val hideAutoPlayQueueSection = MutableStateFlow(false)
    /** Hides subscriber and monthly-listener counts without hiding the artist description. */
    val hideArtistAudienceStats = MutableStateFlow(false)
    val localMusicViewType = MutableStateFlow(LibraryViewType.LIST)
    val downloadedSongsViewType = MutableStateFlow(LibraryViewType.LIST)
    val downloadedAlbumsViewType = MutableStateFlow(LibraryViewType.GRID)
    val downloadedArtistsViewType = MutableStateFlow(LibraryViewType.GRID)
    val downloadedMusicViewType = MutableStateFlow(LibraryViewType.LIST)
    val libraryPlaylistsViewType = MutableStateFlow(LibraryViewType.GRID)
    val librarySongsViewType = MutableStateFlow(LibraryViewType.LIST)
    val visibleLibraryCategories = MutableStateFlow(LibraryCategory.entries.filterNot { it == LibraryCategory.REPLAY }.toSet())
    val libraryCategoryOrder = MutableStateFlow(LibraryCategory.entries.toList())
    /** Show each track's cover in a playlist detail list instead of its number. */
    val showPlaylistSongArtwork = MutableStateFlow(true)
    /** Show track covers in album, artist, and album-artist detail lists instead of ordinal numbers. */
    val showCollectionSongArtwork = MutableStateFlow(true)
    /** Search-tab local artist/album/folder result lists show track covers instead of numbers. */
    val localSearchCollectionSongArtwork = MutableStateFlow(true)
    /** Search-tab local artist/album/folder drill-down pages use full-screen cover artwork. */
    val localSearchFullScreenArtwork = MutableStateFlow(true)
    /** Show cover thumbnails instead of ordinal numbers in recent/most-played lists. */
    val showPlayHistorySongArtwork = MutableStateFlow(true)
    val localDrillDownSongsViewType = MutableStateFlow(LibraryViewType.LIST)
    val downloadedDrillDownSongsViewType = MutableStateFlow(LibraryViewType.LIST)
    val librarySort = MutableStateFlow(LibrarySort.DEFAULT)
    /** Split slash-separated artist credits when grouping songs and opening artist pages. */
    val artistSlashSeparators = MutableStateFlow(true)
    /** Exact artist names that retain slash characters when slash splitting is enabled. */
    val artistSlashSeparatorExceptions = MutableStateFlow(DEFAULT_ARTIST_SLASH_SEPARATOR_EXCEPTIONS)
    val youtubeDownloadsSort = MutableStateFlow(LibrarySort.DEFAULT)

    /**
     * Each album/playlist page's track-list order, keyed by browse id —
     * Spotify-style, every page keeps its own. A page never touched reads as
     * [SongSort.DEFAULT].
     */
    val detailSongSorts = MutableStateFlow<Map<String, SongSort>>(emptyMap())
    val libraryFavoriteSongSort = MutableStateFlow(FavoriteSongSort.DEFAULT)

    /** Optional root path selected for the folders tab. */
    val localMusicFolderUri = MutableStateFlow("")
    /** One or more selected roots for the Folders tab; the singular flow remains for old callers. */
    val localMusicFolderRoots = MutableStateFlow<List<String>>(emptyList())
    /** Remote file-library connection details. Credentials are Keystore-backed. */
    val webdavUrl = MutableStateFlow("")
    val webdavUsername = MutableStateFlow("")
    val webdavPassword = MutableStateFlow("")
    val smbHost = MutableStateFlow("")
    val smbShare = MutableStateFlow("")
    val smbBasePath = MutableStateFlow("")
    val smbUsername = MutableStateFlow("")
    val smbPassword = MutableStateFlow("")

    val secureRemoteCredentialsAvailable: Boolean
        get() = this::authStore.isInitialized && authStore.secureStorageAvailable

    /** Normalized paths of folders blacklisted/excluded from local music scanning. */
    val blacklistedFolders = MutableStateFlow<Set<String>>(emptySet())
    /** Explicitly included folders override a blacklisted ancestor. */
    val includedFolderOverrides = MutableStateFlow<Set<String>>(emptySet())
    /** Single invalidation signal for local folder visibility and scan caches. */
    val localFolderFilterRevision = MutableStateFlow(0L)

    /** Home-only folder exclusions. These do not remove tracks from the library or scanner. */
    val homeExcludedFolders = MutableStateFlow<Set<String>>(emptySet())

    /**
     * Browse ids of the playlists pinned to the top of the Library tab, in the
     * order they were pinned.
     *
     * A [List] rather than a [Set]: pin order is part of what a pin means here —
     * the whole point is a small, hand-picked front row, and a set would leave
     * that order to hash iteration. Capped at [MAX_PINNED_PLAYLISTS] by
     * [togglePinnedPlaylist], the only way this is ever written.
     */
    val pinnedPlaylists = MutableStateFlow<List<String>>(emptyList())

    /** How many playlists [pinnedPlaylists] can hold at once. */
    const val MAX_PINNED_PLAYLISTS = 5

    // ── Scrobbling ──────────────────────────────────────────────────────

    /** One release gate shared by the settings UI and the playback service. */
    val scrobblingAvailable = true

    val lastfmEnabled = MutableStateFlow(false)
    val lastfmUsername = MutableStateFlow("")
    val lastfmSessionKey = MutableStateFlow("")
    val lastfmApiKey = MutableStateFlow("")
    val lastfmSecret = MutableStateFlow("")
    val lastfmEndpoint = MutableStateFlow("")
    val lastfmScrobbleEnabled = MutableStateFlow(false)
    val lastfmNowPlaying = MutableStateFlow(false)
    val lastfmPrimaryArtistOnly = MutableStateFlow(false)
    val scrobbleMinDuration = MutableStateFlow(30)
    val scrobbleDelayPercent = MutableStateFlow(0.5f)
    val scrobbleDelaySeconds = MutableStateFlow(180)
    val listenBrainzEnabled = MutableStateFlow(false)
    val listenBrainzToken = MutableStateFlow("")
    val listenBrainzPrimaryArtistOnly = MutableStateFlow(false)
    /** Self-hosted Resonance account; its destination is local to this device. */
    val resonanceEnabled = MutableStateFlow(false)
    val resonanceServer = MutableStateFlow("")
    val resonanceUsername = MutableStateFlow("")
    val resonanceApiKey = MutableStateFlow("")
    val resonancePrimaryArtistOnly = MutableStateFlow(false)
    val spotifySpdcToken = MutableStateFlow("")

    // ── Discord Rich Presence ───────────────────────────────────────────

    /**
     * The connected Discord account's token, mirrored out of [AuthStore] so
     * [PlaybackService][com.music.bitchord.playback.PlaybackService] can pick
     * up a login without polling for one. Empty means not connected.
     *
     * Only the mirror is here — the persisted copy is encrypted, because unlike
     * a scrobbler key this one is the account itself.
     */
    val discordToken = MutableStateFlow("")

    /**
     * Who the token belongs to, cached at login. Kept so the settings screen
     * can show the account without a round trip every time it opens, and can
     * still show it offline.
     */
    val discordUsername = MutableStateFlow("")
    val discordName = MutableStateFlow("")
    val discordAvatar = MutableStateFlow("")

    val discordRpcEnabled = MutableStateFlow(true)

    /** Put the track title on the bold profile line, in place of the artist. */
    val discordUseDetails = MutableStateFlow(false)

    /** Reveals the presence-shape controls: status, activity type/name, buttons. */
    val discordAdvancedMode = MutableStateFlow(false)

    val discordStatus = MutableStateFlow("online")
    val discordActivityType = MutableStateFlow("listening")

    /** Overrides the "Listening to ___" line; empty means the app's own name. */
    val discordActivityName = MutableStateFlow("")

    val discordButton1Text = MutableStateFlow("")
    val discordButton1Visible = MutableStateFlow(true)
    val discordButton2Text = MutableStateFlow("")
    val discordButton2Visible = MutableStateFlow(true)

    /** The notice about what connecting an account actually does has been read. */
    val discordInfoDismissed = MutableStateFlow(false)

    /** Whether All Files Access permission has already been prompted to the user on first launch. */
    val allFilesPermissionAsked = MutableStateFlow(false)

    /** Published by PlaybackService so the UI can open the system equalizer. */
    val audioSessionId = MutableStateFlow(0)


    /** The ceiling that applies to a stream started right now. */
    val effectiveAudioQuality: AudioQuality
        get() {
            val chosen = if (meteredConnection.value == true) {
                audioQualityCellular.value
            } else {
                audioQualityWifi.value
            }
            val cap = streamCeilingOverride.value ?: return chosen
            return if (chosen.ordinal > cap.ordinal) cap else chosen
        }

    /**
     * Whether a download may start on the connection in hand.
     *
     * A null [meteredConnection] means there is no active network, and that is
     * deliberately allowed through: a download with nothing to download over
     * fails on the network and says so, which is true, where refusing it here
     * would blame a Wi-Fi setting for an outage.
     */
    val downloadsAllowedNow: Boolean
        get() = !wifiOnlyDownloads.value || meteredConnection.value != true

    fun init(context: Context) {
        appContext = context.applicationContext
        prefs = appContext.getSharedPreferences("bitchord_settings", Context.MODE_PRIVATE)
        // Clear legacy opt-ins. All app-originated HTTP is now rejected at
        // the platform and client layers; a restored backup cannot re-enable it.
        prefs.edit()
            .remove("cleartext_http_allowed")
            .remove("webdav_allow_http")
            .apply()
        authStore = AuthStore(appContext)
        migratePlaintextCredentials()
        migrateScopedMusicAccessBackToAudioPermission()
        migrateLegacyAllFilesPermissionToScopedAudioPermission()
        readAll()
        applyAllFilesAccessFolderDefaultsIfNeeded()
        watchConnection(context)
    }

    /**
     * Before All Files Access was available in Settings, excluded roots could
     * hide newly discoverable descendants. Include everything on the first
     * grant, then preserve any folder choices the user makes afterwards.
     */
    fun applyAllFilesAccessFolderDefaultsIfNeeded(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R || !Environment.isExternalStorageManager()) {
            return false
        }
        if (prefs.getBoolean(KEY_ALL_FILES_ACCESS_FOLDER_DEFAULTS_APPLIED, false)) return false

        blacklistedFolders.value = emptySet()
        includedFolderOverrides.value = emptySet()
        prefs.edit()
            .putStringSet(KEY_BLACKLISTED_FOLDERS, emptySet())
            .putStringSet(KEY_INCLUDED_FOLDER_OVERRIDES, emptySet())
            .putBoolean(KEY_ALL_FILES_ACCESS_FOLDER_DEFAULTS_APPLIED, true)
            .apply()
        localFolderFilterRevision.value += 1L
        return true
    }

    /**
     * 3.3.0 removed MANAGE_EXTERNAL_STORAGE in favor of the narrower audio
     * library permission. Existing installs that had only granted All Files
     * Access still had KEY_ALL_FILES_PERMISSION_ASKED=true, which suppressed
     * the audio permission dialog even though MediaStore now correctly
     * requires READ_MEDIA_AUDIO. Re-open the existing permission explanation
     * once for those installs; the marker keeps a denial or dismissal from
     * prompting on every subsequent launch.
     */
    private fun migrateLegacyAllFilesPermissionToScopedAudioPermission() {
        if (prefs.getBoolean(KEY_SCOPED_AUDIO_PERMISSION_MIGRATION_DONE, false)) return

        val audioPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        val hasScopedAudioPermission = appContext.checkSelfPermission(audioPermission) ==
            PackageManager.PERMISSION_GRANTED
        val hadLegacyPermissionPrompt = prefs.getBoolean(KEY_ALL_FILES_PERMISSION_ASKED, false)

        val migrated = prefs.edit()
            .putBoolean(KEY_SCOPED_AUDIO_PERMISSION_MIGRATION_DONE, true)
            .apply {
                if (hadLegacyPermissionPrompt && !hasScopedAudioPermission) {
                    putBoolean(KEY_ALL_FILES_PERMISSION_ASKED, false)
                }
            }
            .commit()
        if (!migrated) {
            android.util.Log.w("BitChord", "Could not migrate legacy all-files audio access state")
        }
    }

    /** Removes the short-lived SAF-only library gate and releases its persisted grant. */
    private fun migrateScopedMusicAccessBackToAudioPermission() {
        val hadLegacyScope = prefs.contains(KEY_LOCAL_MUSIC_ACCESS_TREE_URI) ||
            prefs.contains(KEY_LOCAL_MUSIC_SCOPE_REQUIRED)
        if (!hadLegacyScope) return

        val legacyUri = prefs.getString(KEY_LOCAL_MUSIC_ACCESS_TREE_URI, "").orEmpty()
        if (legacyUri.isNotBlank()) {
            runCatching { Uri.parse(legacyUri) }.getOrNull()?.let { uri ->
                val hasPersistedReadGrant = runCatching {
                    appContext.contentResolver.persistedUriPermissions.any {
                        it.uri == uri && it.isReadPermission
                    }
                }.getOrDefault(false)
                if (hasPersistedReadGrant) {
                    runCatching {
                        appContext.contentResolver.releasePersistableUriPermission(
                            uri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION,
                        )
                    }
                }
            }
        }

        // A folder choice previously dismissed the first-run prompt. Re-open it so
        // users without audio permission are guided to Android's localized prompt.
        val migrated = prefs.edit()
            .remove(KEY_LOCAL_MUSIC_ACCESS_TREE_URI)
            .remove(KEY_LOCAL_MUSIC_SCOPE_REQUIRED)
            .putBoolean(KEY_ALL_FILES_PERMISSION_ASKED, false)
            .commit()
        if (!migrated) android.util.Log.w("BitChord", "Could not migrate legacy folder permission state")
    }

    /** Moves legacy account tokens into Keystore-backed storage, then removes the plaintext copies. */
    private fun migratePlaintextCredentials() {
        val credentialKeys = listOf(
            KEY_LASTFM_SESSION_KEY,
            KEY_LASTFM_API_KEY,
            KEY_LASTFM_SECRET,
            KEY_LISTENBRAINZ_TOKEN,
            KEY_RESONANCE_API_KEY,
            KEY_SPOTIFY_SPDC_TOKEN,
            KEY_WEBDAV_USERNAME,
            KEY_SMB_USERNAME,
        )
        val editor = prefs.edit()
        credentialKeys.forEach { key ->
            val legacyValue = prefs.all[key] as? String
            if (!legacyValue.isNullOrEmpty() && authStore.getProtectedValue(key) == null) {
                // A failed encrypted write deliberately loses the old value;
                // retaining a plaintext credential would defeat the migration.
                authStore.migrateProtectedValue(key, legacyValue)
            }
            editor.remove(key)
        }
        if (!runCatching { editor.commit() }.getOrDefault(false)) {
            android.util.Log.w("BitChord", "Could not clear legacy plaintext credential preferences")
        }
    }

    /**
     * Re-reads every setting off disk.
     *
     * The one caller is an import ([Backup][com.music.bitchord.data.stats.Backup]),
     * which writes the whole preference file underneath these flows. Nothing
     * else in the app changes a preference without going through the setter
     * beside it, so nothing else has a reason to ask.
     *
     * Deliberately not re-registering the network callback: that watches the
     * device, not the preferences, and a second one would have both firing.
     */
    fun reload() {
        if (!this::prefs.isInitialized) return
        readAll()
        YoutubeStreamBootstrap.initializeIfAllowed(appContext)
        com.music.bitchord.feature.lyrics.manager.LyricsExtensionManager
            .setEnabled(lyricsExtensionsEnabled.value)
        // The selected lyrics providers are persisted as IDs, while the
        // available provider objects are loaded asynchronously by the
        // extension manager. Re-apply imported IDs to the already-loaded list
        // now; if that list is still empty, the manager will refresh them once
        // loading completes.
        val availableLyricsSources = lyricsSourceOrder.value.ifEmpty { lyricsSources.value.toList() }
        if (availableLyricsSources.isNotEmpty()) refreshLyricsSources(availableLyricsSources)
    }

    private fun readAll() {
        clearRemovedPlayerColorPreferences()
        migrateSingleQuality()
        audioQualityWifi.value = readQuality(KEY_QUALITY_WIFI)
        audioQualityCellular.value = readQuality(KEY_QUALITY_CELLULAR)
        migrateDownloadQuality()
        downloadQuality.value = readDownloadQuality()
        downloadStorageMode.value = runCatching {
            DownloadStorageMode.valueOf(
                prefs.getString(KEY_DOWNLOAD_STORAGE_MODE, DownloadStorageMode.APP_MANAGED.name).orEmpty(),
            )
        }.getOrDefault(DownloadStorageMode.APP_MANAGED)
        downloadDestinationTreeUri.value = prefs.getString(KEY_DOWNLOAD_DESTINATION_TREE_URI, null)
        wifiOnlyDownloads.value = prefs.getBoolean(KEY_WIFI_ONLY_DOWNLOADS, true)
        exportDownloads.value = prefs.getBoolean(KEY_EXPORT_DOWNLOADS, false)
        cdRippingOutputTreeUri.value = prefs.getString(KEY_CD_RIPPING_OUTPUT_TREE_URI, null)
        cdRippingRetries.value = prefs.getInt(KEY_CD_RIPPING_RETRIES, 2).coerceIn(0, 5)
        cdRippingSpeedX.value = prefs.getInt(KEY_CD_RIPPING_SPEED_X, 4).coerceIn(1, 12)
        cdRippingOutputFormat.value = runCatching {
            CdRippingOutputFormat.valueOf(prefs.getString(KEY_CD_RIPPING_FORMAT, CdRippingOutputFormat.WAV.name).orEmpty())
        }.getOrDefault(CdRippingOutputFormat.WAV)
        cdRippingVerifyReads.value = prefs.getBoolean(KEY_CD_RIPPING_VERIFY, false)
        cdRippingFilenameTemplate.value = sanitizeCdRippingFilenameTemplate(
            prefs.getString(KEY_CD_RIPPING_FILENAME_TEMPLATE, "{track} - {title}"),
        )
        headphoneBurnInEnabled.value = prefs.getBoolean(KEY_HEADPHONE_BURN_IN_ENABLED, false)
        headphoneBurnInDurationMinutes.value = prefs.getInt(KEY_HEADPHONE_BURN_IN_DURATION_MINUTES, 60)
            .coerceIn(5, MAX_HEADPHONE_BURN_IN_DURATION_MINUTES)
        headphoneBurnInSource.value = runCatching {
            HeadphoneBurnInSource.valueOf(
                prefs.getString(KEY_HEADPHONE_BURN_IN_SOURCE, HeadphoneBurnInSource.PINK_NOISE.name).orEmpty(),
            )
        }.getOrDefault(HeadphoneBurnInSource.PINK_NOISE)
        headphoneBurnInMusicUri.value = prefs.getString(KEY_HEADPHONE_BURN_IN_MUSIC_URI, null)
        skipSilence.value = prefs.getBoolean(KEY_SKIP_SILENCE, false)
        val savedCrossfadeMs = if (prefs.contains(KEY_CROSSFADE_DURATION_MS)) {
            prefs.getInt(KEY_CROSSFADE_DURATION_MS, 0)
        } else {
            prefs.getInt(KEY_CROSSFADE_SECONDS, 0).coerceIn(0, MAX_CROSSFADE_SECONDS) * 1000
        }
        crossfadeDurationMs.value = nearestCrossfadeDuration(savedCrossfadeMs)
        abRepeatEnabled.value = prefs.getBoolean(KEY_AB_REPEAT_ENABLED, false)
        if (!prefs.contains(KEY_CROSSFADE_DURATION_MS)) {
            prefs.edit().putInt(KEY_CROSSFADE_DURATION_MS, crossfadeDurationMs.value).apply()
        }
        smartFadeEnabled.value = prefs.getBoolean(KEY_SMART_FADE, false)
        // Older backups can contain both. Keep the requested fade mode and
        // clear the incompatible offload switch before the player is rebuilt.
        val savedAudioOffload = prefs.getBoolean(KEY_AUDIO_OFFLOAD_ENABLED, false)
        audioOffloadEnabled.value = savedAudioOffload && crossfadeDurationMs.value == 0 && !smartFadeEnabled.value
        if (savedAudioOffload && !audioOffloadEnabled.value) {
            prefs.edit().putBoolean(KEY_AUDIO_OFFLOAD_ENABLED, false).apply()
        }
        automixPerformanceMode.value = runCatching {
            AutomixPerformanceMode.valueOf(
                prefs.getString(KEY_AUTOMIX_PERFORMANCE_MODE, null) ?: AutomixPerformanceMode.BALANCED.name,
            )
        }.getOrDefault(AutomixPerformanceMode.BALANCED)
        resamplerCutoffHz.value = normalizeResamplerCutoffHz(prefs.getInt(KEY_RESAMPLER_CUTOFF_HZ, 0))
        outputPcmMode.value = runCatching {
            OutputPcmMode.valueOf(
                prefs.getString(KEY_OUTPUT_PCM_MODE, OutputPcmMode.PCM_16.name)
                    ?: OutputPcmMode.PCM_16.name,
            )
        }.getOrDefault(OutputPcmMode.PCM_16)
        val legacyBitPerfect = prefs.getBoolean(KEY_BIT_PERFECT_PLAYBACK, false)
        bitPerfectMode.value = runCatching {
            val storedMode = prefs.getString(KEY_BIT_PERFECT_MODE, null)
            if (storedMode == null) {
                if (legacyBitPerfect) BitPerfectMode.USB_ANDROID else BitPerfectMode.OFF
            } else BitPerfectMode.valueOf(storedMode)
        }.getOrDefault(BitPerfectMode.OFF)
        bitPerfectPlayback.value = bitPerfectMode.value != BitPerfectMode.OFF
        usbAllowFixedVolume.value = prefs.getBoolean(KEY_USB_ALLOW_FIXED_VOLUME, false)
        convertForLimitedDac.value = prefs.getBoolean(KEY_CONVERT_FOR_LIMITED_DAC, false)
        signatureApiEnabled.value = prefs.getBoolean(KEY_SIGNATURE_API_ENABLED, false)
        signatureApiUrl.value = normalizeSignatureApiUrl(prefs.getString(KEY_SIGNATURE_API_URL, "").orEmpty())
        loadOnlineArtworkForLocalArtists.value = prefs.getBoolean(KEY_LOAD_ONLINE_ARTWORK_FOR_LOCAL_ARTISTS, true)
        loadOnlineArtworkForSearchArtists.value = prefs.getBoolean(KEY_LOAD_ONLINE_ARTWORK_FOR_SEARCH_ARTISTS, true)
        preferUsbDac.value = prefs.getBoolean(KEY_PREFER_USB_DAC, false)
        speakerPlaybackAllowed.value = prefs.getBoolean(KEY_SPEAKER_PLAYBACK_ALLOWED, true)
        autoPlayOnHeadphoneConnect.value = prefs.getBoolean(KEY_AUTO_PLAY_ON_HEADPHONE_CONNECT, false)
        bluetoothButtonAction.value = runCatching {
            BluetoothButtonAction.valueOf(
                prefs.getString(KEY_BLUETOOTH_BUTTON_ACTION, BluetoothButtonAction.PLAY_PAUSE.name).orEmpty(),
            )
        }.getOrDefault(BluetoothButtonAction.PLAY_PAUSE)
        dolbyAtmos.value = prefs.getBoolean(KEY_DOLBY_ATMOS, false)
        diracAudioEnabled.value = prefs.getBoolean(KEY_DIRAC_AUDIO_ENABLED, false)
        diracAudioPreset.value = prefs.getInt(KEY_DIRAC_AUDIO_PRESET, 0).coerceIn(0, 2)
        spatialAudio.value = prefs.getBoolean(KEY_SPATIAL_AUDIO, false)
        surround360Enabled.value = prefs.getBoolean(KEY_SURROUND_360, false)
        panorama360Enabled.value = prefs.getBoolean(KEY_PANORAMA_360, false)
        stereoWidthEnabled.value = prefs.getBoolean(KEY_STEREO_WIDTH_ENABLED, false)
        stereoWidthPercent.value = prefs.getInt(KEY_STEREO_WIDTH_PERCENT, 100).coerceIn(0, 200)
        crossfeedEnabled.value = prefs.getBoolean(KEY_CROSSFEED_ENABLED, false)
        multibandCompressorEnabled.value = prefs.getBoolean("multiband_compressor_enabled", false)
        truePeakLimiterEnabled.value = prefs.getBoolean("true_peak_limiter_enabled", false)
        loudnessMeterEnabled.value = prefs.getBoolean("loudness_meter_enabled", false)
        ebuR128MeterEnabled.value = prefs.getBoolean("ebu_r128_meter_enabled", false)
        dynamicRangeMeterEnabled.value = prefs.getBoolean("dynamic_range_meter_enabled", false)
        truePeakMeterEnabled.value = prefs.getBoolean("true_peak_meter_enabled", false)
        truePeakLimiterCeilingTenthsDb.value = prefs.getInt("true_peak_ceiling_tenths", -10).coerceIn(-60, 0)
        compressorLowCrossoverHz.value = prefs.getInt("mbc_low_xover", 200).coerceIn(60, 600)
        compressorHighCrossoverHz.value = prefs.getInt("mbc_high_xover", 3000).coerceIn(1000, 8000)
        compressorBandValues.value = prefs.getString("mbc_bands", null)
            ?.split(',')?.mapNotNull(String::toIntOrNull)
            ?.takeIf { it.size == DEFAULT_COMPRESSOR_BANDS.size }
            ?: DEFAULT_COMPRESSOR_BANDS
        karaokeCenterCancellationEnabled.value = prefs.getBoolean(KEY_KARAOKE_CENTER_CANCELLATION_ENABLED, false)
        karaokeVocalReductionPercent.value = prefs.getInt(
            KEY_KARAOKE_VOCAL_REDUCTION_PERCENT,
            80,
        ).coerceIn(0, 100)
        karaokeInstrumentLevelPercent.value = prefs.getInt(KEY_KARAOKE_INSTRUMENT_LEVEL_PERCENT, 100).coerceIn(0, 100)
        multichannelDownmixEnabled.value = prefs.getBoolean(KEY_MULTICHANNEL_DOWNMIX_ENABLED, false)
        multichannelDownmixPreampDb.value = prefs.getFloat(
            KEY_MULTICHANNEL_DOWNMIX_PREAMP_DB,
            DownmixConfig.DEFAULT_PREAMP_DB,
        ).coerceIn(DownmixConfig.MIN_PREAMP_DB, DownmixConfig.MAX_PREAMP_DB)
        multichannelDownmixMutedChannels.value =
            prefs.getStringSet(KEY_MULTICHANNEL_DOWNMIX_MUTED, emptySet())?.toSet() ?: emptySet()
        multichannelDownmixSoloChannels.value =
            prefs.getStringSet(KEY_MULTICHANNEL_DOWNMIX_SOLO, emptySet())?.toSet() ?: emptySet()
        multichannelDownmixAutoHeadroom.value = prefs.getBoolean(KEY_MULTICHANNEL_DOWNMIX_AUTO_HEADROOM, false)
        val legacyPeqEnabled = prefs.getBoolean(KEY_PARAMETRIC_EQ_ENABLED, false)
        tpdfDitherEnabled.value = prefs.getBoolean(KEY_TPDF_DITHER_ENABLED, false)
        val legacyPeqBands = ParametricEqBand.decode(prefs.getString(KEY_PARAMETRIC_EQ_BANDS, null))
        val savedPeqConfig = ParametricEqConfig.fromJsonString(prefs.getString(KEY_PARAMETRIC_EQ_CONFIG_JSON, null))
            ?: ParametricEqConfig(
                enabled = legacyPeqEnabled,
                swapChannels = prefs.getBoolean(KEY_CHANNEL_SWAP_ENABLED, false),
                globalBands = legacyPeqBands,
            )
        parametricEqConfig.value = savedPeqConfig
        parametricEqEnabled.value = savedPeqConfig.enabled
        parametricEqBands.value = savedPeqConfig.globalBands
        channelSwapEnabled.value = savedPeqConfig.swapChannels
        parametricEqPresets.value = ParametricEqPreset.decodeList(
            prefs.getString(KEY_PARAMETRIC_EQ_PRESETS_JSON, null),
        )
        // One-time preset seed is bundled as data only; EEL code is never executed.
        if (!prefs.getBoolean(KEY_PARAMETRIC_EQ_SEEDED_SAMPLE, false) && this::appContext.isInitialized) {
            runCatching {
                val sampleText = appContext.assets.open(BUNDLED_EEL_ASSET_PATH)
                    .bufferedReader()
                    .use { it.readText() }
                val sample = EelEqParser.parse(sampleText, BUNDLED_EEL_ASSET_PATH.substringAfterLast('/')).preset
                val existing = parametricEqPresets.value
                val seeded = if (existing.any { it.name == sample.name }) existing else listOf(sample) + existing
                parametricEqPresets.value = seeded
                prefs.edit()
                    .putString(KEY_PARAMETRIC_EQ_PRESETS_JSON, ParametricEqPreset.encodeList(seeded))
                    .putBoolean(KEY_PARAMETRIC_EQ_SEEDED_SAMPLE, true)
                    .apply()
            }.onFailure {
                // A missing or malformed optional sample must never block startup.
                prefs.edit().putBoolean(KEY_PARAMETRIC_EQ_SEEDED_SAMPLE, true).apply()
            }
        }
        equalizerBalance.value = prefs.getFloat(KEY_EQUALIZER_BALANCE, 0f).coerceIn(-1f, 1f)
        reverbEnabled.value = prefs.getBoolean(KEY_REVERB_ENABLED, false)
        reverbAmount.value = prefs.getInt(KEY_REVERB_AMOUNT, 35).coerceIn(0, 100)
        playbackSpeed.value = prefs.getFloat(KEY_SPEED, 1.0f).coerceIn(0.1f, 10.0f)
        playbackPitch.value = prefs.getFloat(KEY_PITCH, 1.0f).coerceIn(0.5f, 2.0f)
        val savedThemeMode = runCatching {
            ThemeMode.valueOf(prefs.getString(KEY_THEME, null) ?: "DARK")
        }.getOrDefault(ThemeMode.DARK)
        // Older builds stored artwork tint as a separate toggle. Upgrade that
        // choice into the matching theme mode without changing other themes.
        themeMode.value = if (
            savedThemeMode == ThemeMode.ARTWORK || prefs.getBoolean(KEY_THEME_MATCHES_ARTWORK, false)
        ) ThemeMode.ARTWORK else savedThemeMode
        customThemeImageUri.value = prefs.getString(KEY_CUSTOM_THEME_IMAGE_URI, null)
        matchButtonAccentToArtwork.value = prefs.getBoolean(KEY_MATCH_BUTTON_ACCENT_TO_ARTWORK, false)
        miniPlayerArtworkColor.value = prefs.getBoolean(KEY_MINI_PLAYER_ARTWORK_COLOR, false)
        miniPlayerPlayerBackgroundColor.value = prefs.getBoolean(KEY_MINI_PLAYER_PLAYER_BACKGROUND_COLOR, false)
        navigationBarMatchesMiniPlayerColor.value = prefs.getBoolean(KEY_NAVIGATION_BAR_MATCHES_MINI_PLAYER_COLOR, false)
        navigationBarPlayerBackgroundColor.value = prefs.getBoolean(KEY_NAVIGATION_BAR_PLAYER_BACKGROUND_COLOR, false)
        forceWhiteNavigationBar.value = runCatching {
            prefs.getBoolean(KEY_FORCE_WHITE_NAVIGATION_BAR, false)
        }.getOrDefault(false)
        val loadedInkColors = PlayerInkGroup.entries.associateWith { group ->
            val key = playerInkPreferenceKey(group)
            val stored = runCatching { prefs.getString(key, PLAYER_INK_DEFAULT_COLOR) }.getOrNull()
            if (stored == null) {
                if (prefs.contains(key)) prefs.edit().remove(key).apply()
                PLAYER_INK_DEFAULT_COLOR
            } else if (stored == PLAYER_INK_AUTOMATIC || stored.matches(PLAYER_INK_COLOR_REGEX)) {
                stored.uppercase(Locale.ROOT)
            } else {
                prefs.edit().remove(key).apply()
                PLAYER_INK_DEFAULT_COLOR
            }
        }
        playerInkColors.value = loadedInkColors
        miniPlayerArtworkOutline.value = prefs.getBoolean(KEY_MINI_PLAYER_ARTWORK_OUTLINE, false)
        miniPlayerPreviousButton.value = prefs.getBoolean(KEY_MINI_PLAYER_PREVIOUS_BUTTON, true)
        miniPlayerUseDoubleArrowSkipButtons.value = prefs.getBoolean(KEY_MINI_PLAYER_DOUBLE_ARROW_SKIP_BUTTONS, true)
        playerSkipButtonsMatchMiniPlayer.value = prefs.getBoolean(KEY_PLAYER_SKIP_BUTTONS_MATCH_MINI_PLAYER, false)
        repeatButtonUsesReferenceIcon.value = prefs.getBoolean(KEY_REPEAT_BUTTON_REFERENCE_ICON, true)
        miniPlayerSwipeChangesTrack.value = prefs.getBoolean(KEY_MINI_PLAYER_SWIPE_CHANGES_TRACK, false)
        miniPlayerSwipeUpExpands.value = prefs.getBoolean(KEY_MINI_PLAYER_SWIPE_UP_EXPANDS, true)
        miniPlayerSwipeDownDismisses.value = prefs.getBoolean(KEY_MINI_PLAYER_SWIPE_DOWN_DISMISSES, true)
        lockBottomBarExpanded.value = prefs.getBoolean(KEY_LOCK_BOTTOM_BAR_EXPANDED, false)
        gridColumns.value = GridKind.entries.mapNotNull { kind ->
            prefs.getInt(KEY_GRID_COLUMNS_PREFIX + kind.key, -1)
                .takeIf { it > 0 }?.let { kind.key to it.coerceIn(GridKind.MIN_COLUMNS, GridKind.MAX_COLUMNS) }
        }.toMap()
        gridTitleOverlay.value = prefs.getBoolean(KEY_GRID_TITLE_OVERLAY, false)
        hideLibraryGridPlaylistPlayButton.value = prefs.getBoolean(KEY_HIDE_LIBRARY_GRID_PLAY_BUTTON, false)
        hideLibraryNewPlaylistTapLabel.value = prefs.getBoolean(KEY_HIDE_LIBRARY_NEW_PLAYLIST_TAP_LABEL, true)
        frostedLibraryNewPlaylistMenu.value = prefs.getBoolean(KEY_FROSTED_LIBRARY_NEW_PLAYLIST_MENU, true)
        frostedLibraryOverflowMenu.value = prefs.getBoolean(KEY_FROSTED_LIBRARY_OVERFLOW_MENU, true)
        showSongRecognitionIcon.value = prefs.getBoolean(KEY_SHOW_SONG_RECOGNITION_ICON, true)
        favoritePlaylistCoverUri.value = prefs.getString(KEY_FAVORITE_PLAYLIST_COVER_URI, null)
        favoritePlaylistLogoUri.value = prefs.getString(KEY_FAVORITE_PLAYLIST_LOGO_URI, null)
        libraryGridPlaylistMenuUsesArtworkColor.value = prefs.getBoolean(KEY_LIBRARY_GRID_PLAYLIST_MENU_ARTWORK_COLOR, true)
        addToPlaylistMenuUsesArtworkColor.value = prefs.getBoolean(KEY_ADD_TO_PLAYLIST_MENU_ARTWORK_COLOR, true)
        customFontPath.value = prefs.getString(KEY_CUSTOM_FONT_PATH, "").orEmpty()
        customFontName.value = prefs.getString(KEY_CUSTOM_FONT_NAME, "").orEmpty()
        playerLyricsCustomFontEnabled.value = prefs.getBoolean(KEY_PLAYER_LYRICS_CUSTOM_FONT_ENABLED, false)
        playerLyricsCustomFontPath.value = prefs.getString(KEY_PLAYER_LYRICS_CUSTOM_FONT_PATH, "").orEmpty()
        playerLyricsCustomFontName.value = prefs.getString(KEY_PLAYER_LYRICS_CUSTOM_FONT_NAME, "").orEmpty()
        widgetCustomFontEnabled.value = prefs.getBoolean(KEY_WIDGET_CUSTOM_FONT_ENABLED, false)
        widgetLiquidGlass.value = prefs.getBoolean(KEY_WIDGET_LIQUID_GLASS, false)
        widgetFontFamily.value = prefs.getString(KEY_WIDGET_FONT_FAMILY, "sans-serif")
            .orEmpty().takeIf { it in WIDGET_FONT_FAMILIES } ?: "sans-serif"
        widgetTextColorHex.value = prefs.getString(KEY_WIDGET_TEXT_COLOR_HEX, null)
            ?.trim()?.uppercase(Locale.ROOT)?.takeIf { it.matches(WIDGET_TEXT_COLOR_REGEX) }
        playlistTrackMenuUsesArtworkColor.value = prefs.getBoolean(KEY_PLAYLIST_TRACK_MENU_ARTWORK_COLOR, true)
        playlistPlaybackSettingsUseArtworkColor.value = prefs.getBoolean(KEY_PLAYLIST_PLAYBACK_SETTINGS_ARTWORK_COLOR, true)
        playerTitleFontSizeSp.value = prefs.getFloat(KEY_PLAYER_TITLE_FONT_SIZE_SP, 20f).coerceIn(12f, 36f)
        playerArtistFontSizeSp.value = prefs.getFloat(KEY_PLAYER_ARTIST_FONT_SIZE_SP, 20f).coerceIn(12f, 36f)
        playerPlayPauseIconSizeDp.value = prefs.getFloat(KEY_PLAYER_PLAY_PAUSE_ICON_SIZE_DP, 62f).coerceIn(40f, 78f)
        playerPlayPauseCornerRadiusPercent.value = prefs.getInt(KEY_PLAYER_PLAY_PAUSE_CORNER_RADIUS_PERCENT, 100).coerceIn(0, 100)
        playerPlayPauseAnimation.value = prefs.getBoolean(KEY_PLAYER_PLAY_PAUSE_ANIMATION, true)
        playerSkipAnimations.value = prefs.getBoolean(KEY_PLAYER_SKIP_ANIMATIONS, false)
        playerTransportButtonSpacingDp.value = prefs.getFloat(KEY_PLAYER_TRANSPORT_BUTTON_SPACING_DP, 0f).coerceIn(0f, MAX_PLAYER_BUTTON_SPACING_DP)
        playerActionButtonSpacingDp.value = prefs.getFloat(KEY_PLAYER_ACTION_BUTTON_SPACING_DP, 0f).coerceIn(0f, MAX_PLAYER_BUTTON_SPACING_DP)
        playerQueueRainbowBackdrop.value = prefs.getBoolean(KEY_PLAYER_QUEUE_RAINBOW_BACKDROP, false)
        collectionQueueRainbowBackdrop.value = prefs.getBoolean(KEY_COLLECTION_QUEUE_RAINBOW_BACKDROP, true)
        playerSideControlScale.value = prefs.getFloat(KEY_PLAYER_SIDE_CONTROL_SCALE, 1f).coerceIn(MIN_PLAYER_SIDE_CONTROL_SCALE, MAX_PLAYER_SIDE_CONTROL_SCALE)
        playerOuterActionControlScale.value = prefs.getFloat(KEY_PLAYER_OUTER_ACTION_CONTROL_SCALE, 1f)
            .coerceIn(MIN_PLAYER_SIDE_CONTROL_SCALE, MAX_PLAYER_SIDE_CONTROL_SCALE)
        val legacyControlsRaise = prefs.getInt(KEY_PLAYER_CONTROLS_RAISE_DP, 0)
            .coerceIn(0, MAX_PLAYER_CONTROLS_RAISE_DP)
        val legacyVerticalOffset = -legacyControlsRaise
        playerSeekBarVerticalOffsetDp.value = prefs.getInt(
            KEY_PLAYER_SEEK_BAR_VERTICAL_OFFSET_DP,
            legacyVerticalOffset,
        ).coerceIn(MIN_PLAYER_CONTROLS_VERTICAL_OFFSET_DP, MAX_PLAYER_CONTROLS_VERTICAL_OFFSET_DP)
        playerLyricsStripVerticalOffsetDp.value = prefs.getInt(
            KEY_PLAYER_LYRICS_STRIP_VERTICAL_OFFSET_DP,
            0,
        ).coerceIn(MIN_PLAYER_LYRICS_STRIP_VERTICAL_OFFSET_DP, MAX_PLAYER_LYRICS_STRIP_VERTICAL_OFFSET_DP)
        playerTransportVerticalOffsetDp.value = prefs.getInt(
            KEY_PLAYER_TRANSPORT_VERTICAL_OFFSET_DP,
            legacyVerticalOffset,
        ).coerceIn(MIN_PLAYER_CONTROLS_VERTICAL_OFFSET_DP, MAX_PLAYER_CONTROLS_VERTICAL_OFFSET_DP)
        playerBottomActionsVerticalOffsetDp.value = prefs.getInt(
            KEY_PLAYER_BOTTOM_ACTIONS_VERTICAL_OFFSET_DP,
            legacyVerticalOffset,
        ).coerceIn(MIN_PLAYER_CONTROLS_VERTICAL_OFFSET_DP, MAX_PLAYER_CONTROLS_VERTICAL_OFFSET_DP)
        val savedPlayerArtworkBlur = prefs
            .getInt(KEY_FULL_BLEED_ARTWORK_BOTTOM_BLUR_STRENGTH_DP, 0)
            .coerceIn(0, 200)
        bitChordStylePlayerBlur.value = prefs.getBoolean(KEY_BITCHORD_STYLE_PLAYER_BLUR, false)
        fullBleedArtworkBottomBlurStrengthDp.value = savedPlayerArtworkBlur
        fullBleedPanelsUseSquareBackdrop.value = prefs.getBoolean(KEY_FULL_BLEED_PANELS_SQUARE_BACKDROP, true)
        hidePlaylistPlayButtonLabel.value = prefs.getBoolean(KEY_HIDE_PLAYLIST_PLAY_BUTTON_LABEL, false)
        whiteCollectionPlayButton.value = prefs.getBoolean(KEY_WHITE_COLLECTION_PLAY_BUTTON, true)
        playlistDetailLiquidGlassButtons.value = prefs.getBoolean(KEY_PLAYLIST_DETAIL_LIQUID_GLASS_BUTTONS, false)
        playlistDetailPlayButtonScale.value = (
            if (prefs.contains(KEY_PLAYLIST_DETAIL_PLAY_BUTTON_SCALE)) {
                prefs.getFloat(KEY_PLAYLIST_DETAIL_PLAY_BUTTON_SCALE, 1.3f)
            } else if (prefs.contains(KEY_PLAYLIST_DETAIL_LARGE_PLAY_BUTTON)) {
                // Preserve an explicit choice from older versions. An untouched install receives
                // the new 1.3× default instead of the old implicit 1.5× size.
                if (prefs.getBoolean(KEY_PLAYLIST_DETAIL_LARGE_PLAY_BUTTON, true)) 1.5f else 1f
            } else {
                1.3f
            }
        ).coerceIn(0.9f, 1.7f)
        val savedPlaylistVibrancy = prefs.getString(KEY_PLAYLIST_ARTWORK_VIBRANCY, null)
        playlistArtworkVibrancy.value = if (savedPlaylistVibrancy != null) {
            runCatching { PlaylistArtworkVibrancy.valueOf(savedPlaylistVibrancy) }
                .getOrDefault(PlaylistArtworkVibrancy.MEDIUM)
        } else {
            // Keep an explicit older choice as a nearby saturation level; an untouched install
            // keeps the middle level and may opt into the stronger warm/foliage saturation.
            when (prefs.getString(KEY_PLAYLIST_ARTWORK_BRIGHTNESS, null)) {
                "LIGHT" -> PlaylistArtworkVibrancy.SUBTLE
                "MEDIUM" -> PlaylistArtworkVibrancy.MEDIUM
                "DARK" -> PlaylistArtworkVibrancy.VIVID
                else -> PlaylistArtworkVibrancy.MEDIUM
            }
        }
        hideAutoPlayQueueDescription.value = prefs.getBoolean(KEY_HIDE_AUTOPLAY_QUEUE_DESCRIPTION, false)
        hideAutoPlayQueueSection.value = prefs.getBoolean(KEY_HIDE_AUTOPLAY_QUEUE_SECTION, false)
        showPlayerTopGrabber.value = prefs.getBoolean(KEY_SHOW_PLAYER_TOP_GRABBER, true)
        whiteCollectionActionButtons.value = prefs.getBoolean(KEY_WHITE_COLLECTION_ACTION_BUTTONS, false)
        settingsTopBarUsesMoreIcon.value = prefs.getBoolean(KEY_SETTINGS_TOP_BAR_MORE_ICON, false)
        rootTabFloatingSettingsOnly.value = prefs.getBoolean(KEY_ROOT_TAB_FLOATING_SETTINGS_ONLY, false)
        rootTabLargeHeader.value = prefs.getBoolean(KEY_ROOT_TAB_LARGE_HEADER, true)
        rootTabLabelsEnglish.value = prefs.getBoolean(KEY_ROOT_TAB_LABELS_ENGLISH, true)
        homeTabTitleMode.value = HomeTabTitleMode.fromPersistedValue(
            prefs.getInt(KEY_HOME_TAB_TITLE_MODE, HomeTabTitleMode.HOME.persistedValue),
        ) ?: HomeTabTitleMode.HOME
        hideSettingsIconOnScroll.value = prefs.getBoolean(KEY_HIDE_SETTINGS_ICON_ON_SCROLL, true)
        pinMusicLibraryTopBar.value = prefs.getBoolean(KEY_PIN_MUSIC_LIBRARY_TOP_BAR, false)
        keepMusicLibraryTopBarHiddenUntilTop.value =
            prefs.getBoolean(KEY_MUSIC_LIBRARY_TOP_BAR_HIDDEN_UNTIL_TOP, true)
        stopLibraryAtScrollBounds.value = prefs.getBoolean(KEY_STOP_LIBRARY_AT_SCROLL_BOUNDS, true)
        hideLocalQuickSearch.value = prefs.getBoolean(KEY_HIDE_LOCAL_QUICK_SEARCH, false)
        launcherIcon.value = runCatching {
            LauncherIcon.valueOf(prefs.getString(KEY_LAUNCHER_ICON, LauncherIcon.PINK.name) ?: LauncherIcon.PINK.name)
        }.getOrDefault(LauncherIcon.PINK)
        frostedQueueManager.value = prefs.getBoolean(KEY_FROSTED_QUEUE_MANAGER, false)
        playerDetailsMenuGlass.value = prefs.getBoolean(KEY_PLAYER_DETAILS_MENU_GLASS, true)
        queueArtworkMode.value = runCatching {
            QueueArtworkMode.valueOf(prefs.getString(KEY_QUEUE_ARTWORK_MODE, null) ?: QueueArtworkMode.SQUARE.name)
        }.getOrDefault(QueueArtworkMode.SQUARE)
        queueManagerUsesOriginalMenuColors.value = prefs.getBoolean(KEY_QUEUE_MANAGER_ORIGINAL_MENU_COLORS, true)
        frostedPlayerDetails.value = prefs.getBoolean(KEY_FROSTED_PLAYER_DETAILS, true)
        playerPopupsUseArtworkColor.value = prefs.getBoolean(KEY_PLAYER_POPUPS_ARTWORK_COLOR, true)
        playerMenusUsePlayerBackgroundColor.value = prefs.getBoolean(KEY_PLAYER_MENUS_PLAYER_BACKGROUND_COLOR, false)
        hidePlayerPopupHandles.value = prefs.getBoolean(KEY_PLAYER_POPUP_HANDLES_HIDDEN, true)
        detailsSheetArtworkBackdrop.value = prefs.getBoolean(KEY_DETAILS_SHEET_ARTWORK_BACKDROP, true)
        tagEditorUsesPlayerDesign.value = prefs.getBoolean(KEY_TAG_EDITOR_ARTWORK_COLOR, true)
        showEmbeddedComment.value = prefs.getBoolean(KEY_SHOW_EMBEDDED_COMMENT, true)
        queueManagerEqualsIcon.value = prefs.getBoolean(KEY_QUEUE_MANAGER_EQUALS_ICON, false)
        redesignedSavedQueueManager.value = prefs.getBoolean(KEY_REDESIGNED_SAVED_QUEUE_MANAGER, true)
        hideQueueManagerTitle.value = prefs.getBoolean(KEY_HIDE_QUEUE_MANAGER_TITLE, false)
        hideSavedQueueHeading.value = prefs.getBoolean(KEY_HIDE_SAVED_QUEUE_HEADING, true)
        hideSavedQueuesHeading.value = prefs.getBoolean(KEY_HIDE_SAVED_QUEUES_HEADING, true)
        hideQueueLabel.value = prefs.getBoolean(KEY_HIDE_QUEUE_LABEL, true)
        queueHeadingMusicNoteIcon.value = prefs.getBoolean(KEY_QUEUE_HEADING_MUSIC_NOTE_ICON, false)
        queueHeadingItalicPlayQueue.value = prefs.getBoolean(KEY_QUEUE_HEADING_ITALIC_PLAY_QUEUE, false)
        queueClearTrashIcon.value = prefs.getBoolean(KEY_QUEUE_CLEAR_TRASH_ICON, false)
        queueShowShuffleControl.value = prefs.getBoolean(KEY_QUEUE_SHOW_SHUFFLE_CONTROL, false)
        queueShowRepeatControl.value = prefs.getBoolean(KEY_QUEUE_SHOW_REPEAT_CONTROL, false)
        queueShowAutoMixControl.value = prefs.getBoolean(KEY_QUEUE_SHOW_AUTOMIX_CONTROL, false)
        queueShowAutoPlayControl.value = prefs.getBoolean(KEY_QUEUE_SHOW_AUTOPLAY_CONTROL, false)
        hideExplicitBadge.value = prefs.getBoolean(KEY_HIDE_EXPLICIT_BADGE, true)
        hidePlaybackTuningTitle.value = prefs.getBoolean(KEY_HIDE_PLAYBACK_TUNING_TITLE, true)
        playbackTuningThinSliders.value = prefs.getBoolean(KEY_PLAYBACK_TUNING_THIN_SLIDERS, true)
        val legacyAutoplay = prefs.getBoolean(KEY_AUTOPLAY, true)
        autoplaySource.value = runCatching {
            prefs.getString(KEY_AUTOPLAY_SOURCE, null)?.let(AutoplaySource::valueOf)
                ?: if (legacyAutoplay) AutoplaySource.YOUTUBE_MUSIC else AutoplaySource.OFF
        }.getOrDefault(if (legacyAutoplay) AutoplaySource.YOUTUBE_MUSIC else AutoplaySource.OFF)
        autoplay.value = autoplaySource.value != AutoplaySource.OFF
        volumeHandoff.value = prefs.getBoolean(KEY_VOLUME_HANDOFF, false)
        lyricsAutoStrictness.value = prefs.getString(KEY_LYRICS_AUTO_STRICTNESS, "STANDARD") ?: "STANDARD"
        shuffleEnabled.value = prefs.getBoolean(KEY_SHUFFLE_ENABLED, false)
        weightedShuffleEnabled.value = prefs.getBoolean(KEY_WEIGHTED_SHUFFLE_ENABLED, false)
        audioFocusLevel.value = prefs.getInt(KEY_AUDIO_FOCUS_LEVEL, 1).coerceIn(0, 4)
        repeatMode.value = prefs.getInt(KEY_REPEAT_MODE, Player.REPEAT_MODE_OFF)
        restartQueueWhenEnded.value = prefs.getBoolean(KEY_RESTART_QUEUE_WHEN_ENDED, false)
        advanceQueueWhenRepeatOff.value = prefs.getBoolean(KEY_ADVANCE_QUEUE_WHEN_REPEAT_OFF, true)
        mediaControlFavoriteUsesStar.value = prefs.getBoolean(KEY_MEDIA_CONTROL_FAVORITE_USES_STAR, false)
        mediaControlSecondaryAction.value = runCatching {
            MediaControlSecondaryAction.valueOf(
                prefs.getString(KEY_MEDIA_CONTROL_SECONDARY_ACTION, null)
                    ?: MediaControlSecondaryAction.SHUFFLE.name,
            )
        }.getOrDefault(MediaControlSecondaryAction.SHUFFLE)
        hideMediaControlCustomActions.value = prefs.getBoolean(KEY_HIDE_MEDIA_CONTROL_CUSTOM_ACTIONS, false)
        showNerdStats.value = prefs.getBoolean(KEY_NERD_STATS, false)
        showBestPart.value = prefs.getBoolean(KEY_SHOW_BEST_PART, false)
        nerdStatsAlwaysOnArtwork.value = prefs.getBoolean(KEY_NERD_STATS_ALWAYS_ON_ARTWORK, false)
        reduceAnimation.value = prefs.getBoolean(KEY_REDUCE_ANIMATION, false)
        playerArtworkTransition.value = prefs.getBoolean(KEY_PLAYER_ARTWORK_TRANSITION, true)
        animateFullScreenArtworkOnTrackChange.value =
            prefs.getBoolean(KEY_ANIMATE_FULL_SCREEN_ARTWORK_ON_TRACK_CHANGE, false)
        val legacyWalkmanPlayerStyle = prefs.getBoolean(KEY_WALKMAN_PLAYER_STYLE, false)
        val legacyRetroPlayerMode = prefs.getBoolean(KEY_RETRO_PLAYER_MODE, false)
        val savedNowPlayingSkin = prefs.getString(KEY_NOW_PLAYING_SKIN, null)
            ?.let { name -> runCatching { NowPlayingSkin.valueOf(name) }.getOrNull() }
        val loadedNowPlayingSkin = savedNowPlayingSkin ?: when {
            legacyRetroPlayerMode -> NowPlayingSkin.RETRO
            legacyWalkmanPlayerStyle -> NowPlayingSkin.WALKMAN
            else -> NowPlayingSkin.STANDARD
        }
        nowPlayingSkin.value = loadedNowPlayingSkin
        walkmanPlayerStyle.value = loadedNowPlayingSkin == NowPlayingSkin.WALKMAN
        retroPlayerMode.value = loadedNowPlayingSkin == NowPlayingSkin.RETRO
        retroPlayerBackground.value = runCatching {
            RetroPlayerBackground.valueOf(
                prefs.getString(KEY_RETRO_PLAYER_BACKGROUND, RetroPlayerBackground.BLACK.name)
                    ?: RetroPlayerBackground.BLACK.name,
            )
        }.getOrDefault(RetroPlayerBackground.BLACK)
        pillMotionStyle.value = runCatching {
            PillMotionStyle.valueOf(prefs.getString(KEY_PILL_MOTION_STYLE, null) ?: PillMotionStyle.DEFAULT.name)
        }.getOrDefault(PillMotionStyle.DEFAULT)
        highPerformanceMode.value = prefs.getBoolean(KEY_HIGH_PERFORMANCE_MODE, false)
        performanceRefreshRate.value = normalizePerformanceRefreshRate(
            prefs.getInt(KEY_PERFORMANCE_REFRESH_RATE, DEFAULT_PERFORMANCE_REFRESH_RATE),
        )
        stopOnTaskRemoved.value = prefs.getBoolean(KEY_STOP_ON_TASK_REMOVED, false)
        hideVolumeBar.value = prefs.getBoolean(KEY_HIDE_VOLUME_BAR, false)
        hideRadioPlaybackBar.value = prefs.getBoolean(KEY_HIDE_RADIO_PLAYBACK_BAR, true)
        hideRadioTopLabels.value = prefs.getBoolean(KEY_HIDE_RADIO_TOP_LABELS, false)
        playerSeekBarThicknessDp.value = prefs.getInt(KEY_PLAYER_SEEK_BAR_THICKNESS_DP, 7).coerceIn(2, 14)
        playerVolumeBarThicknessDp.value = prefs.getInt(KEY_PLAYER_VOLUME_BAR_THICKNESS_DP, 6).coerceIn(2, 14)
        playerVolumeBarVerticalOffsetDp.value = prefs.getInt(KEY_PLAYER_VOLUME_BAR_VERTICAL_OFFSET_DP, 0).coerceIn(-96, 16)
        expandFullScreenArtworkWhenVolumeBarHidden.value =
            prefs.getBoolean(KEY_EXPAND_FULLSCREEN_ARTWORK_WHEN_VOLUME_HIDDEN, false)
        swipeToPlayNext.value = prefs.getBoolean(KEY_SWIPE_TO_PLAY_NEXT, false)
        dontRepeatSuggestions.value = prefs.getBoolean(KEY_DONT_REPEAT_SUGGESTIONS, false)
        reduceDynamicBlur.value = prefs.getBoolean(KEY_REDUCE_BLUR, false)
        liquidGlass.value = prefs.getBoolean(KEY_LIQUID_GLASS, false)
        liquidGlassLegacy.value = prefs.getBoolean(KEY_LIQUID_GLASS_LEGACY, false) && !liquidGlass.value
        liquidGlassApple.value = prefs.getBoolean(KEY_LIQUID_GLASS_APPLE, false) &&
            !liquidGlass.value && !liquidGlassLegacy.value
        dlnaRendererWarningAcknowledged.value =
            prefs.getBoolean(KEY_DLNA_RENDERER_WARNING_ACKNOWLEDGED, false)
        val storedDlnaRendererEnabled = prefs.getBoolean(KEY_DLNA_RENDERER_ENABLED, false)
        dlnaRendererEnabled.value = storedDlnaRendererEnabled && dlnaRendererWarningAcknowledged.value
        if (storedDlnaRendererEnabled && !dlnaRendererWarningAcknowledged.value) {
            // Older installs may have enabled this before the warning existed.
            // Require a fresh, informed opt-in instead of silently keeping it on.
            prefs.edit().putBoolean(KEY_DLNA_RENDERER_ENABLED, false).apply()
        }
        showAnalogDigitalPeakMeter.value = prefs.getBoolean(KEY_ANALOG_DIGITAL_PEAK_METER, false)
        showSpectrumAnalyzer.value = prefs.getBoolean(KEY_SPECTRUM_ANALYZER, false)
        milkDropVisualizerEnabled.value = prefs.getBoolean(KEY_MILKDROP_VISUALIZER, false)
        val storedClassicNavBar = prefs.getBoolean(KEY_CLASSIC_NAV_BAR, false)
        classicNavBar.value = storedClassicNavBar && !liquidGlassApple.value
        if (storedClassicNavBar && liquidGlassApple.value) {
            prefs.edit().putBoolean(KEY_CLASSIC_NAV_BAR, false).apply()
        }
        settingsHierarchicalNavigation.value = prefs.getBoolean(KEY_SETTINGS_HIERARCHICAL_NAVIGATION, false)
        settingsBitChordCategoryStyle.value = prefs.getBoolean(KEY_SETTINGS_BITCHORD_CATEGORY_STYLE, true)
        hideNavigationBarLabels.value = prefs.getBoolean(KEY_HIDE_NAVIGATION_BAR_LABELS, false)
        mainNavigationTabsPopup.value = prefs.getBoolean(KEY_MAIN_NAVIGATION_TABS_POPUP, false)
        lucideTabIcons.value = readLucideTabIcons()
        visibleLocalLibraryTabs.value = readVisibleLocalLibraryTabs()
        localLibraryTabOrder.value = readLocalLibraryTabOrder()
        playlistDetailActionOrder.value = readPlaylistDetailActionOrder()
        albumDetailActionOrder.value = readAlbumDetailActionOrder()
        artistDetailActionOrder.value = readArtistDetailActionOrder()
        albumDetailPlayButtonScale.value = prefs.getFloat(KEY_ALBUM_DETAIL_PLAY_BUTTON_SCALE, 1.2f)
            .coerceIn(0.9f, 1.7f)
        playlistPlaybackSettingsSortStyle.value = prefs.getBoolean(KEY_PLAYLIST_PLAYBACK_SETTINGS_SORT_STYLE, true)
        playlistTrackMenuSortStyle.value = prefs.getBoolean(KEY_PLAYLIST_TRACK_MENU_SORT_STYLE, true)
        playerDetailsMenuSortStyle.value = prefs.getBoolean(KEY_PLAYER_DETAILS_MENU_SORT_STYLE, false)
        visibleLibraryCategories.value = readVisibleLibraryCategories()
        libraryCategoryOrder.value = readLibraryCategoryOrder()
        visibleMainNavigationTabs.value = readVisibleMainNavigationTabs()
        mainNavigationTabOrder.value = readMainNavigationTabOrder()
        startupTab.value = readStartupTab()
        showStatusBar.value = prefs.getBoolean(KEY_SHOW_STATUS_BAR, true)
        hideStatusBarInLibraryPlaylists.value = prefs.getBoolean(KEY_HIDE_STATUS_BAR_IN_LIBRARY_PLAYLISTS, true)
        showPlayerStatusBar.value = if (prefs.contains(KEY_SHOW_PLAYER_STATUS_BAR)) {
            prefs.getBoolean(KEY_SHOW_PLAYER_STATUS_BAR, true)
        } else {
            // Preserve the old single-toggle choice on upgrade, then let the
            // newly split player and library choices diverge independently.
            showStatusBar.value.also { migratedValue ->
                prefs.edit().putBoolean(KEY_SHOW_PLAYER_STATUS_BAR, migratedValue).apply()
            }
        }
        shareNowPlayingScreenshot.value = prefs.getBoolean(KEY_SHARE_NOW_PLAYING_SCREENSHOT, true)
        instantStatusBarOnPlayerClose.value = prefs.getBoolean(KEY_INSTANT_STATUS_BAR_ON_PLAYER_CLOSE, true)
        showNavigationBar.value = prefs.getBoolean(KEY_SHOW_NAVIGATION_BAR, true)
        musicOnlyDeviceMode.value = prefs.getBoolean(KEY_MUSIC_ONLY_DEVICE_MODE, false)
        keepScreenOn.value = prefs.getBoolean(KEY_KEEP_SCREEN_ON, false)
        lockScreenPlayer.value = prefs.getBoolean(KEY_LOCK_SCREEN_PLAYER, false)
        lockScreenWhenPaused.value = prefs.getBoolean(KEY_LOCK_SCREEN_WHEN_PAUSED, false)
        lockScreenLargeClock.value = prefs.getBoolean(KEY_LOCK_SCREEN_LARGE_CLOCK, true)
        lockScreenAnimatedArtwork.value = prefs.getBoolean(KEY_LOCK_SCREEN_ANIMATED_ARTWORK, true)
        lockScreenTallArtwork.value = prefs.getBoolean(KEY_LOCK_SCREEN_TALL_ARTWORK, true)
        lockScreenQuickActions.value = prefs.getBoolean(KEY_LOCK_SCREEN_QUICK_ACTIONS, true)
        lockScreenCameraAction.value = prefs.getBoolean(KEY_LOCK_SCREEN_CAMERA_ACTION, false)
        lockScreenAppleFlashlight.value = prefs.getBoolean(KEY_LOCK_SCREEN_APPLE_FLASHLIGHT, true)
        keepScreenOnDuringLyrics.value = prefs.getBoolean(KEY_KEEP_SCREEN_ON_DURING_LYRICS, true)
        screenOrientationMode.value = runCatching {
            ScreenOrientationMode.valueOf(prefs.getString(KEY_SCREEN_ORIENTATION, ScreenOrientationMode.SYSTEM.name) ?: ScreenOrientationMode.SYSTEM.name)
        }.getOrDefault(ScreenOrientationMode.SYSTEM)
        favoriteUsesStar.value = prefs.getBoolean(KEY_FAVORITE_USES_STAR, true)
        val loadedPlayerQuickActions = readPlayerQuickActions()
        playerQuickActions.value = loadedPlayerQuickActions
        favoriteBesideTrackMenu.value = PlayerQuickAction.FAVORITE in loadedPlayerQuickActions
        hidePlayerQuickActionCircles.value = prefs.getBoolean(KEY_HIDE_PLAYER_QUICK_ACTION_CIRCLES, false)
        playerQuickActionScale.value = prefs.getFloat(KEY_PLAYER_QUICK_ACTION_SCALE, 1f).coerceIn(0.7f, 1.6f)
        playerQuickActionLiquidGlass.value = prefs.getBoolean(KEY_PLAYER_QUICK_ACTION_LIQUID_GLASS, false)
        hidePlayerControlHighlightCircles.value = prefs.getBoolean(KEY_HIDE_PLAYER_CONTROL_HIGHLIGHT_CIRCLES, false)
        externalMediaControlEnabled.value = prefs.getBoolean(KEY_EXTERNAL_MEDIA_CONTROL_ENABLED, false)
        spotifyIntegrationEnabled.value = prefs.getBoolean(KEY_SPOTIFY_INTEGRATION_ENABLED, false)
        val requestedDarUpsampling = prefs.getBoolean(KEY_DAR_PCM_UPSAMPLING_ENABLED, false)
        val requestedPioneerMsr = prefs.getBoolean(KEY_PIONEER_MSR_ENABLED, false)
        val requestedDseeHx = prefs.getBoolean(KEY_DSEE_HX_ENABLED, false)
        darPcmUpsamplingEnabled.value = requestedDarUpsampling
        pioneerMsrEnabled.value = requestedPioneerMsr && !requestedDarUpsampling
        dseeHxEnabled.value = requestedDseeHx && !requestedDarUpsampling && !pioneerMsrEnabled.value
        if (pioneerMsrEnabled.value != requestedPioneerMsr || dseeHxEnabled.value != requestedDseeHx) {
            prefs.edit()
                .putBoolean(KEY_PIONEER_MSR_ENABLED, pioneerMsrEnabled.value)
                .putBoolean(KEY_DSEE_HX_ENABLED, dseeHxEnabled.value)
                .apply()
        }
        dsdPlaybackEnabled.value = prefs.getBoolean(KEY_DSD_PLAYBACK_ENABLED, false)
        ffmpegUnsupportedAudioTranscodeEnabled.value = prefs.getBoolean(KEY_FFMPEG_UNSUPPORTED_AUDIO_TRANSCODE_ENABLED, true)
        inAppVideoPlaybackEnabled.value = prefs.getBoolean(KEY_IN_APP_VIDEO_PLAYBACK_ENABLED, false)
        showVideoAudioVersionButton.value = prefs.getBoolean(KEY_SHOW_VIDEO_AUDIO_VERSION_BUTTON, false)
        hiddenPlayerDetailsActions.value = readHiddenPlayerDetailsActions()
        playerDetailsActionOrder.value = readPlayerDetailsActionOrder()
        audioCutterEnabled.value = prefs.getBoolean(KEY_AUDIO_CUTTER_ENABLED, false)
        vocalSeparationEnabled.value = prefs.getBoolean(KEY_VOCAL_SEPARATION_ENABLED, false)
        artworkBackdropBlurDp.value = prefs.getFloat(KEY_ARTWORK_BACKDROP_BLUR_DP, 32f)
            .coerceIn(0f, MAX_PLAYER_ARTWORK_BLUR_DP)
        persistentLocalArtwork.value = prefs.getBoolean(KEY_PERSISTENT_LOCAL_ARTWORK, true)
        refreshPlaylistTagsOnPull.value = prefs.getBoolean(KEY_REFRESH_PLAYLIST_TAGS_ON_PULL, true)
        playlistRefreshIndicatorStyle.value = runCatching {
            PlaylistRefreshIndicatorStyle.valueOf(
                prefs.getString(KEY_PLAYLIST_REFRESH_INDICATOR_STYLE, PlaylistRefreshIndicatorStyle.ORIGINAL.name)
                    ?: PlaylistRefreshIndicatorStyle.ORIGINAL.name,
            )
        }.getOrDefault(PlaylistRefreshIndicatorStyle.ORIGINAL)
        folderArtworkFallbackMode.value = FolderArtworkFallbackMode.fromPersistedValue(
            prefs.getInt(KEY_FOLDER_ARTWORK_FALLBACK_MODE, FolderArtworkFallbackMode.DISABLED.persistedValue),
        ) ?: FolderArtworkFallbackMode.DISABLED
        lyricsBlur.value = prefs.getBoolean(KEY_LYRICS_BLUR, true)
        lyricsBlurStrength.value = prefs.getFloat(KEY_LYRICS_BLUR_STRENGTH, 1f).coerceIn(0.25f, 2f)
        preferEmbeddedLocalLyrics.value = prefs.getBoolean(KEY_PREFER_EMBEDDED_LOCAL_LYRICS, false)
        removeNeteaseLyricCredits.value = prefs.getBoolean(KEY_REMOVE_NETEASE_LYRIC_CREDITS, true)
        keepJapaneseNeteaseLyricLines.value = prefs.getBoolean(KEY_KEEP_JAPANESE_NETEASE_LYRIC_LINES, true)
        removeNeteaseLeadingBraceCredits.value = prefs.getBoolean(KEY_REMOVE_NETEASE_LEADING_BRACE_CREDITS, true)
        convertNeteaseToJapaneseKanji.value = prefs.getBoolean(KEY_CONVERT_NETEASE_TO_JAPANESE_KANJI, true)
        removeQqMusicLyricMetadata.value = prefs.getBoolean(KEY_REMOVE_QQ_MUSIC_LYRIC_METADATA, true)
        removeQqMusicTimestampArtifacts.value = prefs.getBoolean(KEY_REMOVE_QQ_MUSIC_TIMESTAMP_ARTIFACTS, true)
        convertFollowLyricsToJapaneseKanji.value = prefs.getBoolean(KEY_CONVERT_FOLLOWLYRICS_TO_JAPANESE_KANJI, true)
        convertFollowLyricsSimplifiedToJapaneseKanji.value =
            prefs.getBoolean(KEY_CONVERT_FOLLOWLYRICS_SIMPLIFIED_TO_JAPANESE_KANJI, true)
        removeFollowLyricsCreditRows.value = prefs.getBoolean(KEY_REMOVE_FOLLOWLYRICS_CREDIT_ROWS, true)
        convertKugouToJapaneseKanji.value = prefs.getBoolean(KEY_CONVERT_KUGOU_TO_JAPANESE_KANJI, true)
        removeKugouLyricMetadata.value = prefs.getBoolean(KEY_REMOVE_KUGOU_LYRIC_METADATA, true)
        removeKuwoTrailingTimestamp.value = prefs.getBoolean(KEY_REMOVE_KUWO_TRAILING_TIMESTAMP, true)
        convertLyricsTraditionalToJapaneseKanji.value =
            prefs.getBoolean(KEY_CONVERT_LYRICS_TRADITIONAL_TO_JAPANESE_KANJI, true)
        translateLyricsWithPlamo.value = prefs.getBoolean(KEY_TRANSLATE_LYRICS_WITH_PLAMO, false)
        hideLyricsTranslationProgress.value = prefs.getBoolean(KEY_HIDE_LYRICS_TRANSLATION_PROGRESS, false)
        showLyricsCloseButton.value = prefs.getBoolean(KEY_SHOW_LYRICS_CLOSE_BUTTON, false)
        hideLyricsStatusText.value = prefs.getBoolean(KEY_HIDE_LYRICS_STATUS_TEXT, false)
        hideLyricsSavedMessage.value = prefs.getBoolean(KEY_HIDE_LYRICS_SAVED_MESSAGE, false)
        hideLyricsUnavailableLabel.value = prefs.getBoolean(KEY_HIDE_LYRICS_UNAVAILABLE_LABEL, false)
        hideLyricsGapNote.value = prefs.getBoolean(KEY_HIDE_LYRICS_GAP_NOTE, true)
        showLyricsPreviousControl.value = prefs.getBoolean(KEY_SHOW_LYRICS_PREVIOUS_CONTROL, false)
        showLyricsPlayPauseControl.value = prefs.getBoolean(KEY_SHOW_LYRICS_PLAY_PAUSE_CONTROL, false)
        showLyricsNextControl.value = prefs.getBoolean(KEY_SHOW_LYRICS_NEXT_CONTROL, false)
        lyricsTransportControlSize.value = prefs.getFloat(KEY_LYRICS_TRANSPORT_CONTROL_SIZE, 22f)
            .coerceIn(14f, MAX_LYRICS_TRANSPORT_CONTROL_SIZE)
        lyricsTransportControlsCentered.value = prefs.getBoolean(KEY_LYRICS_TRANSPORT_CONTROLS_CENTERED, false)
        lyricsFontScale.value = prefs.getFloat(KEY_LYRICS_FONT_SCALE, 1f).coerceIn(0.6f, 1.6f)
        lyricsTextAlignment.value = runCatching {
            LyricsTextAlignment.valueOf(
                prefs.getString(KEY_LYRICS_TEXT_ALIGNMENT, LyricsTextAlignment.CENTER.name)
                    ?: LyricsTextAlignment.CENTER.name,
            )
        }.getOrDefault(LyricsTextAlignment.CENTER)
        artworkTapAction.value = prefs.getString(KEY_ARTWORK_TAP_ACTION, null)
            ?.let { runCatching { ArtworkTapAction.valueOf(it) }.getOrNull() }
            ?: if (prefs.contains(KEY_ARTWORK_TAP_OPENS_LYRICS) &&
                !prefs.getBoolean(KEY_ARTWORK_TAP_OPENS_LYRICS, true)
            ) ArtworkTapAction.NONE else ArtworkTapAction.LYRICS
        lyricsSyncFiveSecondSeek.value = prefs.getBoolean(KEY_LYRICS_SYNC_FIVE_SECOND_SEEK, true)
        lyricsReplaceArtworkOnly.value = prefs.getBoolean(KEY_LYRICS_REPLACE_ARTWORK_ONLY, false)
        hidePlayerHeaderDuringLyrics.value = prefs.getBoolean(KEY_HIDE_PLAYER_HEADER_DURING_LYRICS, false)
        showPlayerLyricsStrip.value = prefs.getBoolean(KEY_SHOW_PLAYER_LYRICS_STRIP, true)
        hidePlayerLyricsStripChevron.value = prefs.getBoolean(KEY_HIDE_PLAYER_LYRICS_STRIP_CHEVRON, true)
        val wasOffline = offlineMode.value
        offlineMode.value = prefs.getBoolean(KEY_OFFLINE_MODE, false)
        proxyEnabled.value = prefs.getBoolean(KEY_PROXY_ENABLED, false)
        proxyProtocol.value = runCatching {
            ProxyProtocol.valueOf(prefs.getString(KEY_PROXY_PROTOCOL, ProxyProtocol.HTTP.name).orEmpty())
        }.getOrDefault(ProxyProtocol.HTTP)
        proxyHost.value = prefs.getString(KEY_PROXY_HOST, "").orEmpty()
        proxyPort.value = prefs.getInt(KEY_PROXY_PORT, 0).coerceIn(0, 65535)
        proxyUsername.value = prefs.getString(KEY_PROXY_USERNAME, "").orEmpty()
        proxyPassword.value = authStore.getProtectedValue(KEY_PROXY_PASSWORD).orEmpty()
        ProxyRouter.setGlobal(proxyConfig)
        secureDnsMode.value = runCatching {
            SecureDnsMode.fromStored(prefs.getString(KEY_SECURE_DNS_MODE, SecureDnsMode.OFF.name))
        }.getOrDefault(SecureDnsMode.OFF)
        secureDnsCustomUrl.value = SecureDns.normalizeCustomUrl(
            prefs.getString(KEY_SECURE_DNS_CUSTOM_URL, "").orEmpty(),
        ).orEmpty()
        SecureDns.configure(secureDnsMode.value, secureDnsCustomUrl.value)
        radioAreaId.value = prefs.getString(KEY_RADIO_AREA_ID, "JP13")
            ?.takeIf { it.matches(Regex("JP\\d{1,2}")) }
            ?: "JP13"
        radioService.value = RadioService.fromKey(prefs.getString(KEY_RADIO_SERVICE, RadioService.RADIKO.key))
        val wasYoutubeMusicEnabled = youtubeMusicEnabled.value
        youtubeMusicEnabled.value = prefs.getBoolean(KEY_YOUTUBE_MUSIC_ENABLED, false)
        youtubeMusicSearchDefault.value = prefs.getBoolean(KEY_YOUTUBE_MUSIC_SEARCH_DEFAULT, false)
        includeYoutubeMusicVideosInSearch.value = prefs.getBoolean(KEY_INCLUDE_YOUTUBE_MUSIC_VIDEOS_IN_SEARCH, true)
        sponsorBlockEnabled.value = prefs.getBoolean(KEY_SPONSOR_BLOCK_ENABLED, false)
        sponsorBlockSeekbarColors.value = prefs.getBoolean(KEY_SPONSOR_BLOCK_SEEKBAR_COLORS, true)
        sponsorBlockCategories.value = prefs.getStringSet(KEY_SPONSOR_BLOCK_CATEGORIES, null)
            ?.filterTo(linkedSetOf()) { it in SponsorBlockCategory.apiValues }
            ?: SponsorBlockCategory.defaultSelection.also { defaults ->
                prefs.edit().putStringSet(KEY_SPONSOR_BLOCK_CATEGORIES, defaults.toMutableSet()).apply()
            }
        if (wasYoutubeMusicEnabled && !youtubeMusicEnabled.value) Http.cancelYoutubeMusicRequests()
        if (!wasOffline && offlineMode.value) Http.cancelAllNetworkRequests()
        hideLosslessLabel.value = prefs.getBoolean(KEY_HIDE_LOSSLESS_LABEL, false)
        showTrackDurationInsteadOfRemaining.value =
            prefs.getBoolean(KEY_SHOW_TRACK_DURATION_INSTEAD_OF_REMAINING, false)
        popupExternalAudioPlayer.value = prefs.getBoolean(KEY_POPUP_EXTERNAL_AUDIO_PLAYER, false)
        pauseOnOutputDeviceChange.value = prefs.getBoolean(KEY_PAUSE_ON_OUTPUT_DEVICE_CHANGE, false)
        replayGainEnabled.value = prefs.getBoolean(KEY_REPLAYGAIN_ENABLED, false)
        replayGainAlbumMode.value = prefs.getBoolean(KEY_REPLAYGAIN_ALBUM_MODE, false)
        replayGainLevelingMode.value = runCatching {
            ReplayGainLevelingMode.valueOf(
                prefs.getString(KEY_REPLAYGAIN_LEVELING_MODE, ReplayGainLevelingMode.STANDARD.name)
                    ?: ReplayGainLevelingMode.STANDARD.name,
            )
        }.getOrDefault(ReplayGainLevelingMode.STANDARD)
        replayGainPreampDb.value = prefs.getFloat(KEY_REPLAYGAIN_PREAMP_DB, 0f).coerceIn(-12f, 12f)
        replayGainPreventClipping.value = prefs.getBoolean(KEY_REPLAYGAIN_PREVENT_CLIPPING, true)
        ebuR128Enabled.value = prefs.getBoolean(KEY_EBU_R128_ENABLED, false)
        ebuR128TargetLufs.value = prefs.getFloat(KEY_EBU_R128_TARGET_LUFS, -14f).coerceIn(-23f, -9f)
        convolutionEqEnabled.value = prefs.getBoolean(KEY_CONVOLUTION_EQ_ENABLED, false)
        convolutionEqImpulseName.value = prefs.getString(KEY_CONVOLUTION_EQ_IMPULSE_NAME, "").orEmpty()
        volumeBoostEnabled.value = prefs.getBoolean(KEY_VOLUME_BOOST_ENABLED, false)
        volumeBoostDb.value = prefs.getFloat(KEY_VOLUME_BOOST_DB, 6f).coerceIn(0f, 12f)
        widgetOpacity.value = prefs.getFloat(
            KEY_WIDGET_OPACITY,
            prefs.getFloat(KEY_PILL_WIDGET_OPACITY, 65f),
        ).coerceIn(0f, 100f)
        widgetBackgroundOpacity.value = prefs.getFloat(KEY_WIDGET_BACKGROUND_OPACITY, 100f).coerceIn(0f, 100f)
        loudnessNormalization.value = prefs.getBoolean(KEY_LOUDNESS_NORMALIZATION, true)
        loudnessOffOnSpeaker.value = prefs.getBoolean(KEY_LOUDNESS_OFF_ON_SPEAKER, true)
        preventPlayAtZeroVolume.value = prefs.getBoolean(KEY_PREVENT_PLAY_AT_ZERO_VOLUME, false)
        pausePlaybackAtZeroVolume.value = prefs.getBoolean(KEY_PAUSE_PLAYBACK_AT_ZERO_VOLUME, false)
        visiblePlayerControls.value = readVisiblePlayerControls()
        playerControlOrder.value = readPlayerControlOrder()
        val legacyActionStyle = prefs.getBoolean(KEY_AURIS_PLAYER_ACTION_STYLE, false)
        val hasIndependentActionStyles = prefs.contains(KEY_APPLE_MUSIC_LYRICS_BUTTON_STYLE) ||
            prefs.contains(KEY_APPLE_MUSIC_CHROMECAST_BUTTON_STYLE) ||
            prefs.contains(KEY_APPLE_MUSIC_QUEUE_BUTTON_STYLE)
        val legacyStyleDefault = legacyActionStyle && !hasIndependentActionStyles
        if (!hasIndependentActionStyles) {
            prefs.edit()
                .putBoolean(KEY_APPLE_MUSIC_LYRICS_BUTTON_STYLE, legacyStyleDefault)
                .putBoolean(KEY_APPLE_MUSIC_CHROMECAST_BUTTON_STYLE, legacyStyleDefault)
                .putBoolean(KEY_APPLE_MUSIC_QUEUE_BUTTON_STYLE, legacyStyleDefault)
                .apply()
        }
        appleMusicLyricsButtonStyle.value = prefs.getBoolean(KEY_APPLE_MUSIC_LYRICS_BUTTON_STYLE, legacyStyleDefault)
        appleMusicChromecastButtonStyle.value = prefs.getBoolean(KEY_APPLE_MUSIC_CHROMECAST_BUTTON_STYLE, legacyStyleDefault)
        appleMusicOutputDeviceButtonStyle.value = prefs.getBoolean(KEY_APPLE_MUSIC_OUTPUT_DEVICE_BUTTON_STYLE, true)
        appleMusicQueueButtonStyle.value = prefs.getBoolean(KEY_APPLE_MUSIC_QUEUE_BUTTON_STYLE, legacyStyleDefault)
        appleMusicStyleMenus.value = prefs.getBoolean(KEY_APPLE_MUSIC_STYLE_MENUS, false)
        useLibraryIconForPlaylistControl.value = prefs.getBoolean(KEY_LIBRARY_ICON_FOR_PLAYLIST_CONTROL, false)
        hidePlayerArtist.value = prefs.getBoolean(KEY_HIDE_PLAYER_ARTIST, false)
        hideUnknownPlayerArtist.value = prefs.getBoolean(KEY_HIDE_UNKNOWN_PLAYER_ARTIST, false)
        hideUnknownMiniPlayerArtist.value = prefs.getBoolean(KEY_HIDE_UNKNOWN_MINI_PLAYER_ARTIST, true)
        hideUnknownPlaylistArtist.value = prefs.getBoolean(KEY_HIDE_UNKNOWN_PLAYLIST_ARTIST, false)
        centerPlayerTrackInfo.value = prefs.getBoolean(KEY_CENTER_PLAYER_TRACK_INFO, false)
        playerDetailsVerticalMenu.value = prefs.getBoolean(KEY_PLAYER_DETAILS_VERTICAL_MENU, false)
        preloadAlbumArtOnStartup.value = prefs.getBoolean(KEY_PRELOAD_ALBUM_ART_ON_STARTUP, false)
        if (preloadAlbumArtOnStartup.value && !persistentLocalArtwork.value) {
            persistentLocalArtwork.value = true
            prefs.edit().putBoolean(KEY_PERSISTENT_LOCAL_ARTWORK, true).apply()
        }
        if (highPerformanceMode.value) reduceAnimation.value = false
        animatedCanvas.value = prefs.getBoolean(KEY_ANIMATED_CANVAS, false)
        canvasOverCellular.value = prefs.getBoolean(KEY_CANVAS_OVER_CELLULAR, false)
        prioritizeSpotifyCanvas.value = prefs.getBoolean(KEY_PRIORITIZE_SPOTIFY_CANVAS, false)
        val legacyFullBleedArtwork = prefs.getBoolean(KEY_FULL_BLEED_ARTWORK, true)
        val legacyLargerArtwork = prefs.getBoolean(KEY_LARGER_FULL_BLEED_ARTWORK, false)
        val legacyOriginalAspect = prefs.getBoolean(KEY_KEEP_ORIGINAL_ARTWORK_ASPECT_RATIO, false)
        val storedArtworkMode = runCatching { prefs.getInt(KEY_PLAYER_ARTWORK_MODE, -1) }.getOrDefault(-1)
        val artworkMode = PlayerArtworkMode.fromPersistedValue(storedArtworkMode) ?: when {
            legacyFullBleedArtwork && legacyLargerArtwork -> PlayerArtworkMode.FULL_SCREEN_LARGER
            legacyFullBleedArtwork -> PlayerArtworkMode.FULL_SCREEN
            legacyOriginalAspect -> PlayerArtworkMode.STANDARD_ORIGINAL_ASPECT
            else -> PlayerArtworkMode.STANDARD_SQUARE
        }
        playerArtworkMode.value = artworkMode
        fullBleedArtwork.value = artworkMode.usesFullScreenArtwork
        largerFullBleedArtwork.value = artworkMode == PlayerArtworkMode.FULL_SCREEN_LARGER
        portraitCoverArt.value = prefs.getBoolean(KEY_PORTRAIT_COVER_ART, false)
        keepOriginalArtworkAspectRatio.value = artworkMode == PlayerArtworkMode.STANDARD_ORIGINAL_ASPECT
        keepCollectionArtworkAspectRatio.value = prefs.getBoolean(KEY_KEEP_COLLECTION_ARTWORK_ASPECT_RATIO, false)
        localizeLibraryCollectionCount.value = prefs.getBoolean(KEY_LOCALIZE_LIBRARY_COLLECTION_COUNT, true)
        localizeLibraryAllLabel.value = prefs.getBoolean(KEY_LOCALIZE_LIBRARY_ALL_LABEL, true)
        preserveArtworkShapeInCompactTransitions.value =
            prefs.getBoolean(KEY_PRESERVE_ARTWORK_SHAPE_IN_COMPACT_TRANSITIONS, false)
        keepArtworkFullSizeWhenPaused.value = prefs.getBoolean(KEY_KEEP_ARTWORK_FULL_SIZE_PAUSED, false)
        doubleTapToSeek.value = prefs.getBoolean(KEY_DOUBLE_TAP_TO_SEEK, true)
        playerGesturesEnabled.value = prefs.getBoolean(KEY_PLAYER_GESTURES_ENABLED, true)
        playerSwipeUpAction.value = prefs.getString(KEY_PLAYER_SWIPE_UP_ACTION, "LYRICS")
            .orEmpty().takeIf { it in PLAYER_SWIPE_UP_ACTIONS } ?: "LYRICS"
        seekIntervalSeconds.value = prefs.getInt(KEY_SEEK_INTERVAL_SECONDS, 5).coerceIn(1, 60)
        recentlyPlayedThresholdSeconds.value = prefs.getInt(
            KEY_RECENT_PLAY_THRESHOLD_SECONDS,
            DEFAULT_RECENT_PLAY_THRESHOLD_SECONDS,
        ).coerceIn(0, MAX_RECENT_PLAY_THRESHOLD_SECONDS)
        seekButtonMode.value = runCatching {
            SeekButtonMode.valueOf(
                prefs.getString(KEY_SEEK_BUTTON_MODE, SeekButtonMode.LONG_TRACKS_ONLY.name).orEmpty(),
            )
        }.getOrDefault(SeekButtonMode.LONG_TRACKS_ONLY)
        seekButtonsInsideTrackControls.value = prefs.getBoolean(KEY_SEEK_BUTTONS_INSIDE_TRACK_CONTROLS, true)
        transportLeftAction.value = runCatching {
            TransportSideAction.valueOf(
                prefs.getString(KEY_TRANSPORT_LEFT_ACTION, TransportSideAction.NONE.name).orEmpty(),
            )
        }.getOrDefault(TransportSideAction.NONE)
        transportRightAction.value = runCatching {
            TransportSideAction.valueOf(
                prefs.getString(KEY_TRANSPORT_RIGHT_ACTION, TransportSideAction.NONE.name).orEmpty(),
            )
        }.getOrDefault(TransportSideAction.NONE)
        hideSeekButtonLabels.value = prefs.getBoolean(KEY_HIDE_SEEK_BUTTON_LABELS, false)
        legacyMeshGradient.value = prefs.getBoolean(KEY_LEGACY_MESH_GRADIENT, false)
        syncedLyrics.value = prefs.getBoolean(KEY_SYNCED_LYRICS, true)
        autoSelectSyncedLyricsSearchResult.value = prefs.getBoolean(KEY_AUTO_SELECT_SYNCED_LYRICS_SEARCH_RESULT, false)
        showLyricsSourceSwitcher.value = prefs.getBoolean(KEY_SHOW_LYRICS_SOURCE_SWITCHER, true)
        lyricsGlobeOpensSearch.value = prefs.getBoolean(KEY_LYRICS_GLOBE_OPENS_SEARCH, false)
        lyricsGlobeAutoSearch.value = prefs.getBoolean(KEY_LYRICS_GLOBE_AUTO_SEARCH, true)
        lyricsEditorUsesPlayerDesign.value = prefs.getBoolean(KEY_LYRICS_EDITOR_ARTWORK_COLOR, true)
        ctcCharacterSearchEnabled.value = prefs.getBoolean(KEY_CTC_CHARACTER_SEARCH_ENABLED, false)
        showLyricsFurigana.value = prefs.getBoolean(KEY_SHOW_LYRICS_FURIGANA, false)
        smoothCharacterLyrics.value = prefs.getBoolean(KEY_SMOOTH_CHARACTER_LYRICS, true)
        autoFitOneLineLyrics.value = prefs.getBoolean(KEY_AUTO_FIT_ONE_LINE_LYRICS, false)
        compactLyricsSearchSources.value = prefs.getBoolean(KEY_COMPACT_LYRICS_SEARCH_SOURCES, true)
        prioritizeSyllableSync.value = prefs.getBoolean(KEY_PRIORITIZE_SYLLABLE_SYNC, false)
        showLyricsLogs.value = prefs.getBoolean(KEY_SHOW_LYRICS_LOGS, false)
        autoEmbedLyrics.value = prefs.getBoolean(KEY_AUTO_EMBED_LYRICS, true)
        autoShowLyricsOnPlayback.value = prefs.getBoolean(KEY_AUTO_SHOW_LYRICS_ON_PLAYBACK, false)
        autoFetchLyricsOnYoutubePlayback.value = prefs.getBoolean(KEY_AUTO_FETCH_LYRICS_ON_YOUTUBE_PLAYBACK, true)
        lyricsWebSearchQuery.value = prefs.getString(KEY_LYRICS_WEB_SEARCH_QUERY, null)
            ?.takeIf(String::isNotBlank) ?: DEFAULT_LYRICS_WEB_SEARCH_QUERY
        lyricsExtensionRepoUrl.value = prefs.getString(KEY_LYRICS_EXTENSION_REPO_URL, DEFAULT_LYRICS_EXTENSION_REPO_URL)
            .orEmpty().ifBlank { DEFAULT_LYRICS_EXTENSION_REPO_URL }
        lyricsExtensionsEnabled.value = prefs.getBoolean(KEY_LYRICS_EXTENSIONS_ENABLED, false)
        lyricsAutoUpdate.value = prefs.getBoolean(KEY_LYRICS_AUTO_UPDATE, false)
        lastLyricsExtensionSyncMs.value = prefs.getLong(KEY_LAST_LYRICS_EXTENSION_SYNC, 0L)
        paxSenixApiKey.value = authStore.getProtectedValue(KEY_PAXSENIX_API_KEY).orEmpty()
        com.music.bitchord.data.lyrics.PaxSenix.setApiKey(paxSenixApiKey.value)
        audioCacheLimitBytes.value = prefs.getLong(KEY_CACHE_LIMIT, DEFAULT_CACHE_LIMIT_BYTES)
            .coerceIn(DEFAULT_CACHE_LIMIT_BYTES, MAX_CACHE_LIMIT_BYTES)
        lastfmEnabled.value = prefs.getBoolean(KEY_LASTFM_ENABLED, false)
        lastfmUsername.value = prefs.getString(KEY_LASTFM_USERNAME, "").orEmpty()
        lastfmSessionKey.value = authStore.getProtectedValue(KEY_LASTFM_SESSION_KEY).orEmpty()
        lastfmApiKey.value = authStore.getProtectedValue(KEY_LASTFM_API_KEY).orEmpty().ifBlank { BuildConfig.LASTFM_API_KEY }
        lastfmSecret.value = authStore.getProtectedValue(KEY_LASTFM_SECRET).orEmpty().ifBlank { BuildConfig.LASTFM_SECRET }
        lastfmEndpoint.value = prefs.getString(KEY_LASTFM_ENDPOINT, "").orEmpty()
        lastfmScrobbleEnabled.value = prefs.getBoolean(KEY_LASTFM_SCROBBLE_ENABLED, false)
        lastfmNowPlaying.value = prefs.getBoolean(KEY_LASTFM_NOW_PLAYING, false) && lastfmScrobbleEnabled.value
        lastfmPrimaryArtistOnly.value = prefs.getBoolean(KEY_LASTFM_PRIMARY_ARTIST_ONLY, false)
        scrobbleMinDuration.value = prefs.getInt(KEY_SCROBBLE_MIN_DURATION, 30)
        scrobbleDelayPercent.value = prefs.getFloat(KEY_SCROBBLE_DELAY_PERCENT, 0.5f)
        scrobbleDelaySeconds.value = prefs.getInt(KEY_SCROBBLE_DELAY_SECONDS, 180)
        listenBrainzEnabled.value = prefs.getBoolean(KEY_LISTENBRAINZ_ENABLED, false)
        listenBrainzToken.value = authStore.getProtectedValue(KEY_LISTENBRAINZ_TOKEN).orEmpty()
        listenBrainzPrimaryArtistOnly.value = prefs.getBoolean(KEY_LISTENBRAINZ_PRIMARY_ARTIST_ONLY, false)
        resonanceEnabled.value = prefs.getBoolean(KEY_RESONANCE_ENABLED, false)
        resonanceServer.value = prefs.getString(KEY_RESONANCE_SERVER, "").orEmpty()
        resonanceUsername.value = prefs.getString(KEY_RESONANCE_USERNAME, "").orEmpty()
        resonanceApiKey.value = authStore.getProtectedValue(KEY_RESONANCE_API_KEY).orEmpty()
        resonancePrimaryArtistOnly.value = prefs.getBoolean(KEY_RESONANCE_PRIMARY_ARTIST_ONLY, false)
        spotifySpdcToken.value = authStore.getProtectedValue(KEY_SPOTIFY_SPDC_TOKEN).orEmpty()
        replayGenres.value = prefs.getBoolean(KEY_REPLAY_GENRES, false)
        filterNonMusicAudio.value = prefs.getBoolean(KEY_FILTER_NON_MUSIC_AUDIO, true)
        localMusicMinimumDurationSeconds.value = prefs.getInt(KEY_LOCAL_MUSIC_MINIMUM_DURATION_SECONDS, 30)
            .coerceIn(MIN_LOCAL_MUSIC_DURATION_SECONDS, MAX_LOCAL_MUSIC_DURATION_SECONDS)
        keepWavWhenFilteringNonMusicAudio.value = prefs.getBoolean(KEY_KEEP_WAV_WHEN_FILTERING_NON_MUSIC, false)
        autoFitLibraryPlaylistNames.value = prefs.getBoolean(KEY_AUTO_FIT_LIBRARY_PLAYLIST_NAMES, true)
        playlistDetailUseCustomLogo.value = prefs.getBoolean(KEY_PLAYLIST_DETAIL_USE_CUSTOM_LOGO, true)
        autoEnlargePlaylistDetailLogo.value = prefs.getBoolean(KEY_AUTO_ENLARGE_PLAYLIST_DETAIL_LOGO, true)
        playlistDetailTitleNoWrap.value = prefs.getBoolean(KEY_PLAYLIST_DETAIL_TITLE_NO_WRAP, true)
        includeRemoteSourceMediaInLibrary.value = prefs.getBoolean(KEY_INCLUDE_REMOTE_SOURCE_MEDIA_IN_LIBRARY, false)
        localMusicSort.value = readLocalMusicSort(KEY_LOCAL_MUSIC_SORT)
        downloadedMusicSort.value = readLocalMusicSort(KEY_DOWNLOADED_MUSIC_SORT)
        localArtistSort.value = readArtistSort(KEY_LOCAL_ARTIST_SORT)
        downloadedArtistSort.value = readArtistSort(KEY_DOWNLOADED_ARTIST_SORT)
        localAlbumSort.value = readCollectionSort(KEY_LOCAL_ALBUM_SORT)
        downloadedAlbumSort.value = readCollectionSort(KEY_DOWNLOADED_ALBUM_SORT)
        localArtistManualOrder.value = readManualOrder(KEY_LOCAL_ARTIST_MANUAL_ORDER)
        downloadedArtistManualOrder.value = readManualOrder(KEY_DOWNLOADED_ARTIST_MANUAL_ORDER)
        localAlbumArtistManualOrder.value = readManualOrder(KEY_LOCAL_ALBUM_ARTIST_MANUAL_ORDER)
        downloadedAlbumArtistManualOrder.value = readManualOrder(KEY_DOWNLOADED_ALBUM_ARTIST_MANUAL_ORDER)
        localAlbumManualOrder.value = readManualOrder(KEY_LOCAL_ALBUM_MANUAL_ORDER)
        downloadedAlbumManualOrder.value = readManualOrder(KEY_DOWNLOADED_ALBUM_MANUAL_ORDER)
        localMusicViewType.value = readLibraryViewType(KEY_LOCAL_MUSIC_VIEW_TYPE, LibraryViewType.LIST)
        localSongsViewType.value = readLibraryViewType(KEY_LOCAL_SONGS_VIEW_TYPE, localMusicViewType.value)
        localAlbumsViewType.value = readLibraryViewType(KEY_LOCAL_ALBUMS_VIEW_TYPE, LibraryViewType.GRID)
        localArtistsViewType.value = readLibraryViewType(KEY_LOCAL_ARTISTS_VIEW_TYPE, LibraryViewType.GRID)
        localFolderHierarchy.value = prefs.getBoolean(KEY_LOCAL_FOLDER_HIERARCHY, false)
        rememberLastOpenedFolder.value = prefs.getBoolean(KEY_REMEMBER_LAST_OPENED_FOLDER, true)
        lastOpenedFolderPath.value = prefs.getString(KEY_LAST_OPENED_FOLDER_PATH, "").orEmpty()
        val savedMusicFolderRoots = prefs.getStringSet(KEY_LOCAL_MUSIC_FOLDER_ROOTS, null)
            ?.mapNotNull(::normalizeLocalMusicFolderRoot)
            ?.distinct()
            .orEmpty()
        val legacyMusicFolderRoot = prefs.getString(KEY_LOCAL_MUSIC_FOLDER_PATH, "")
            ?.let(::normalizeLocalMusicFolderRoot)
        val loadedMusicFolderRoots = if (savedMusicFolderRoots.isNotEmpty()) {
            savedMusicFolderRoots
        } else {
            listOfNotNull(legacyMusicFolderRoot)
        }
        localMusicFolderRoots.value = loadedMusicFolderRoots
        localMusicFolderUri.value = loadedMusicFolderRoots.firstOrNull().orEmpty()
        if (savedMusicFolderRoots.isEmpty() && loadedMusicFolderRoots.isNotEmpty()) {
            prefs.edit()
                .putStringSet(KEY_LOCAL_MUSIC_FOLDER_ROOTS, loadedMusicFolderRoots.toSet())
                .apply()
        }
        webdavUrl.value = prefs.getString(KEY_WEBDAV_URL, "").orEmpty()
        webdavUsername.value = authStore.getProtectedValue(KEY_WEBDAV_USERNAME).orEmpty()
        webdavPassword.value = authStore.getProtectedValue(KEY_WEBDAV_PASSWORD).orEmpty()
        smbHost.value = prefs.getString(KEY_SMB_HOST, "").orEmpty()
        smbShare.value = prefs.getString(KEY_SMB_SHARE, "").orEmpty()
        smbBasePath.value = prefs.getString(KEY_SMB_BASE_PATH, "").orEmpty()
        smbUsername.value = authStore.getProtectedValue(KEY_SMB_USERNAME).orEmpty()
        smbPassword.value = authStore.getProtectedValue(KEY_SMB_PASSWORD).orEmpty()
        com.music.bitchord.data.smb.SmbAuth.update(
            smbHost.value, smbShare.value, smbBasePath.value, smbUsername.value, smbPassword.value,
        )
        com.music.bitchord.data.webdav.WebDavAuth.update(
            webdavUrl.value, webdavUsername.value, webdavPassword.value,
        )
        fullScreenCollectionArtwork.value = prefs.getBoolean(KEY_FULL_SCREEN_COLLECTION_ARTWORK, true)
        persistentPlaylistArtwork.value = prefs.getBoolean(KEY_PERSISTENT_PLAYLIST_ARTWORK, true)
        smartPlaylistsEnabled.value = prefs.getBoolean(KEY_SMART_PLAYLISTS_ENABLED, false)
        tabletFullscreenPlayer.value = prefs.getBoolean(KEY_TABLET_LYRICS_BESIDE_PLAYER, false)
        savedYoutubeCollections.value = readSavedYoutubeCollections()
        hideCollectionTopBar.value = prefs.getBoolean(KEY_HIDE_COLLECTION_TOP_BAR, true)
        hideFloatingCollectionControls.value = prefs.getBoolean(KEY_HIDE_FLOATING_COLLECTION_CONTROLS, true)
        artistsOpenAlbums.value = prefs.getBoolean(KEY_ARTISTS_OPEN_ALBUMS, false)
        shuffleArtistAlbums.value = prefs.getBoolean(KEY_SHUFFLE_ARTIST_ALBUMS, false)
        onlineAlbumArtistArtwork.value = prefs.getBoolean(KEY_ONLINE_ALBUM_ARTIST_ARTWORK, false)
        artistDeezerArtworkEnabled.value = prefs.getBoolean(KEY_ARTIST_DEEZER_ARTWORK_ENABLED, true)
        songsShuffleFloatingButton.value = prefs.getBoolean(KEY_SONGS_SHUFFLE_FLOATING_BUTTON, true)
        playerArtistPageMode.value = prefs.getString(KEY_PLAYER_ARTIST_PAGE_MODE, null)
            ?.let { saved -> PlayerArtistPageMode.entries.firstOrNull { it.name == saved } }
            ?: PlayerArtistPageMode.HYBRID
        showLocalArtistSections.value = prefs.getBoolean(KEY_SHOW_LOCAL_ARTIST_SECTIONS, true)
        showArtistRecommendations.value = prefs.getBoolean(KEY_SHOW_ARTIST_RECOMMENDATIONS, true)
        showArtistOverview.value = prefs.getBoolean(KEY_SHOW_ARTIST_OVERVIEW, true)
        centerArtistDetailName.value = prefs.getBoolean(KEY_CENTER_ARTIST_DETAIL_NAME, true)
        artistDetailMostPlayedLabelAsTracks.value = prefs.getBoolean(KEY_ARTIST_DETAIL_MOST_PLAYED_LABEL_AS_TRACKS, true)
        artistDetailActionsLiquidGlass.value = prefs.getBoolean(KEY_ARTIST_DETAIL_ACTIONS_LIQUID_GLASS, true)
        hideArtistAudienceStats.value = prefs.getBoolean(KEY_HIDE_ARTIST_AUDIENCE_STATS, false)
        downloadedMusicViewType.value = readLibraryViewType(KEY_DOWNLOADED_MUSIC_VIEW_TYPE, LibraryViewType.LIST)
        downloadedSongsViewType.value = readLibraryViewType(KEY_DOWNLOADED_SONGS_VIEW_TYPE, downloadedMusicViewType.value)
        downloadedAlbumsViewType.value = readLibraryViewType(KEY_DOWNLOADED_ALBUMS_VIEW_TYPE, LibraryViewType.GRID)
        downloadedArtistsViewType.value = readLibraryViewType(KEY_DOWNLOADED_ARTISTS_VIEW_TYPE, LibraryViewType.GRID)
        libraryPlaylistsViewType.value = readLibraryViewType(KEY_LIBRARY_PLAYLISTS_VIEW_TYPE, LibraryViewType.GRID)
        librarySongsViewType.value = readLibraryViewType(KEY_LIBRARY_SONGS_VIEW_TYPE, LibraryViewType.LIST)
        showPlaylistSongArtwork.value = prefs.getBoolean(KEY_SHOW_PLAYLIST_SONG_ARTWORK, true)
        showCollectionSongArtwork.value = prefs.getBoolean(KEY_SHOW_COLLECTION_SONG_ARTWORK, true)
        localSearchCollectionSongArtwork.value = prefs.getBoolean(KEY_LOCAL_SEARCH_COLLECTION_SONG_ARTWORK, true)
        localSearchFullScreenArtwork.value = prefs.getBoolean(KEY_LOCAL_SEARCH_FULL_SCREEN_ARTWORK, true)
        showPlayHistorySongArtwork.value = prefs.getBoolean(KEY_SHOW_PLAY_HISTORY_SONG_ARTWORK, true)
        localDrillDownSongsViewType.value = readLibraryViewType(KEY_LOCAL_DRILLDOWN_SONGS_VIEW_TYPE, LibraryViewType.LIST)
        downloadedDrillDownSongsViewType.value = readLibraryViewType(KEY_DOWNLOADED_DRILLDOWN_SONGS_VIEW_TYPE, LibraryViewType.LIST)
        librarySort.value = prefs.getString(KEY_LIBRARY_SORT, null)
            ?.let { saved -> LibrarySort.entries.firstOrNull { it.name == saved } }
            ?: LibrarySort.DEFAULT
        artistSlashSeparators.value = prefs.getBoolean(KEY_ARTIST_SLASH_SEPARATORS, true)
        val savedArtistSlashExceptions = prefs.getString(KEY_ARTIST_SLASH_SEPARATOR_EXCEPTIONS, null)
            ?.let { raw ->
                runCatching {
                    val json = JSONArray(raw)
                    (0 until json.length()).mapNotNull { index ->
                        json.optString(index).trim().takeIf(String::isNotBlank)
                    }.distinctBy { it.lowercase(Locale.ROOT) }.take(100)
                }.getOrNull()
            }
        val artistSlashExceptionMigration = prefs.getInt(KEY_ARTIST_SLASH_EXCEPTION_MIGRATION, 0)
        val loadedArtistSlashExceptions = when {
            artistSlashExceptionMigration < 1 -> (DEFAULT_ARTIST_SLASH_SEPARATOR_EXCEPTIONS +
                savedArtistSlashExceptions.orEmpty())
                .distinctBy { it.lowercase(Locale.ROOT) }
                .take(100)
            artistSlashExceptionMigration < 2 -> (savedArtistSlashExceptions.orEmpty() + "VISUAL ARTS / Key")
                .distinctBy { it.lowercase(Locale.ROOT) }
                .take(100)
            savedArtistSlashExceptions != null -> savedArtistSlashExceptions
            else -> DEFAULT_ARTIST_SLASH_SEPARATOR_EXCEPTIONS
        }
        artistSlashSeparatorExceptions.value = loadedArtistSlashExceptions
        if (artistSlashExceptionMigration < 2) {
            prefs.edit()
                .putString(KEY_ARTIST_SLASH_SEPARATOR_EXCEPTIONS, JSONArray(loadedArtistSlashExceptions).toString())
                .putInt(KEY_ARTIST_SLASH_EXCEPTION_MIGRATION, 2)
                .apply()
        }
        youtubeDownloadsSort.value = prefs.getString(KEY_YOUTUBE_DOWNLOADS_SORT, null)
            ?.let { saved -> LibrarySort.entries.firstOrNull { it.name == saved } }
            ?: LibrarySort.DEFAULT
        detailSongSorts.value = readDetailSongSorts()
        libraryFavoriteSongSort.value = prefs.getString(KEY_LIBRARY_FAVORITE_SONG_SORT, null)
            ?.let { saved -> FavoriteSongSort.entries.firstOrNull { it.name == saved } }
            ?: FavoriteSongSort.DEFAULT
        LauncherIconManager.apply(appContext, launcherIcon.value)
        blacklistedFolders.value = prefs.getStringSet(KEY_BLACKLISTED_FOLDERS, emptySet()).orEmpty()
            .mapNotNullTo(mutableSetOf(), ::normalizeOptionalFolderPath)
        includedFolderOverrides.value = prefs.getStringSet(KEY_INCLUDED_FOLDER_OVERRIDES, emptySet()).orEmpty()
            .mapNotNullTo(mutableSetOf(), ::normalizeOptionalFolderPath)
        homeExcludedFolders.value = prefs.getStringSet(KEY_HOME_EXCLUDED_FOLDERS, emptySet()).orEmpty()
            .mapTo(mutableSetOf(), ::normalizeFolderPath)
        pinnedPlaylists.value = readPinnedPlaylists()
        discordToken.value = authStore.discordToken.orEmpty()
        discordUsername.value = prefs.getString(KEY_DISCORD_USERNAME, "").orEmpty()
        discordName.value = prefs.getString(KEY_DISCORD_NAME, "").orEmpty()
        discordAvatar.value = prefs.getString(KEY_DISCORD_AVATAR, "").orEmpty()
        discordRpcEnabled.value = prefs.getBoolean(KEY_DISCORD_RPC_ENABLED, true)
        discordUseDetails.value = prefs.getBoolean(KEY_DISCORD_USE_DETAILS, false)
        discordAdvancedMode.value = prefs.getBoolean(KEY_DISCORD_ADVANCED_MODE, false)
        discordStatus.value = prefs.getString(KEY_DISCORD_STATUS, "online").orEmpty()
        discordActivityType.value = prefs.getString(KEY_DISCORD_ACTIVITY_TYPE, "listening").orEmpty()
        discordActivityName.value = prefs.getString(KEY_DISCORD_ACTIVITY_NAME, "").orEmpty()
        discordButton1Text.value = prefs.getString(KEY_DISCORD_BUTTON_1_TEXT, "").orEmpty()
        discordButton1Visible.value = prefs.getBoolean(KEY_DISCORD_BUTTON_1_VISIBLE, true)
        discordButton2Text.value = prefs.getString(KEY_DISCORD_BUTTON_2_TEXT, "").orEmpty()
        discordButton2Visible.value = prefs.getBoolean(KEY_DISCORD_BUTTON_2_VISIBLE, true)
        discordInfoDismissed.value = prefs.getBoolean(KEY_DISCORD_INFO_DISMISSED, false)
        allFilesPermissionAsked.value = prefs.getBoolean(KEY_ALL_FILES_PERMISSION_ASKED, false)
    }

    /**
     * True the first time this is called after [currentVersionCode] rises above
     * whatever was last recorded — i.e. once per update, on the first launch
     * after it installs. A fresh install has nothing to compare against, so
     * the very first call seeds the stored value from [currentVersionCode]
     * rather than reporting an update.
     *
     * BitChord ships sideloaded,
     * so installing a new APK over the old one is the only "update" there is —
     * app data, this pref included, survives it exactly like a Play Store
     * update. Call once per process start, before anything reads a cache that
     * an update should invalidate.
     */
    fun consumeVersionUpdate(currentVersionCode: Int): Boolean {
        val last = prefs.getInt(KEY_LAST_VERSION_CODE, currentVersionCode)
        if (last != currentVersionCode) {
            prefs.edit().putInt(KEY_LAST_VERSION_CODE, currentVersionCode).apply()
        }
        return currentVersionCode > last
    }

    /**
     * A ceiling saved when there was only one applies to both connections.
     * Someone who picked Low to protect a data plan would not thank us for
     * quietly putting Wi-Fi *and* mobile back on High.
     */
    private fun migrateSingleQuality() {
        val legacy = prefs.getString(KEY_QUALITY_LEGACY, null) ?: return
        prefs.edit()
            .putString(KEY_QUALITY_WIFI, legacy)
            .putString(KEY_QUALITY_CELLULAR, legacy)
            .remove(KEY_QUALITY_LEGACY)
            .apply()
    }

    private fun readQuality(key: String): AudioQuality {
        val stored = prefs.getString(key, null) ?: return AudioQuality.LOSSLESS
        return runCatching { AudioQuality.valueOf(stored) }.getOrDefault(AudioQuality.LOSSLESS)
    }

    /**
     * Write down what the download path was already doing, before it starts
     * being asked instead.
     *
     * Download quality used to be derived rather than chosen: a lossless copy
     * was kept when `SourceResolver.requestForNow()` said Lossless, which meant
     * a download quietly turned on the lossless preference and off again with
     * it. Someone who switched that off on the Sources screen was getting AAC
     * downloads on purpose, and defaulting them to Lossless now would answer a
     * question they had already answered — with thirty-five megabytes a track.
     *
     * The ceilings are deliberately *not* consulted. They were only in that
     * derivation because there was nowhere else to say "not on mobile data",
     * and [wifiOnlyDownloads] is now where that is said.
     */
    private fun migrateDownloadQuality() {
        if (prefs.contains(KEY_QUALITY_DOWNLOAD)) return
        // Was derived from the old `losslessAudio` switch, which defaulted to
        // on; LOSSLESS is what that produced for all but the few installs that
        // had turned it off, and is the default a fresh install gets anyway.
        prefs.edit().putString(KEY_QUALITY_DOWNLOAD, DownloadQuality.LOSSLESS.name).apply()
    }

    private fun readDownloadQuality(): DownloadQuality {
        val stored = prefs.getString(KEY_QUALITY_DOWNLOAD, null) ?: return DownloadQuality.LOSSLESS
        return runCatching { DownloadQuality.valueOf(stored) }.getOrDefault(DownloadQuality.LOSSLESS)
    }

    /**
     * Track the active network so [effectiveAudioQuality] can answer without
     * touching ConnectivityManager. Stream resolution happens off the main
     * thread mid-playback; a callback keeps that lookup off the hot path and
     * lets the settings page show which ceiling is currently in force.
     */
    private fun watchConnection(context: Context) {
        val manager = context.getSystemService(ConnectivityManager::class.java) ?: return
        val refresh = {
            meteredConnection.value = runCatching {
                if (manager.activeNetwork == null) null else manager.isActiveNetworkMetered
            }.getOrNull()
        }
        refresh()
        runCatching {
            manager.registerDefaultNetworkCallback(
                object : ConnectivityManager.NetworkCallback() {
                    override fun onAvailable(network: Network) = refresh()
                    override fun onLost(network: Network) = refresh()
                    override fun onCapabilitiesChanged(
                        network: Network,
                        capabilities: NetworkCapabilities,
                    ) = refresh()
                },
            )
        }
    }

    fun setAutoplay(value: Boolean) {
        val remembered = runCatching {
            AutoplaySource.valueOf(prefs.getString(KEY_AUTOPLAY_LAST_SOURCE, AutoplaySource.YOUTUBE_MUSIC.name)!!)
        }.getOrDefault(AutoplaySource.YOUTUBE_MUSIC)
        setAutoplaySource(if (value) remembered else AutoplaySource.OFF)
    }

    fun setAutoplaySource(value: AutoplaySource) {
        autoplaySource.value = value
        autoplay.value = value != AutoplaySource.OFF
        prefs.edit().apply {
            putString(KEY_AUTOPLAY_SOURCE, value.name)
            putBoolean(KEY_AUTOPLAY, value != AutoplaySource.OFF)
            if (value != AutoplaySource.OFF) putString(KEY_AUTOPLAY_LAST_SOURCE, value.name)
        }.apply()
    }

    fun setLyricsAutoStrictness(value: String) {
        val safeValue = value.takeIf { it in setOf("STRICT", "STANDARD", "LOOSE", "TITLE_ONLY") } ?: "STANDARD"
        lyricsAutoStrictness.value = safeValue
        prefs.edit().putString(KEY_LYRICS_AUTO_STRICTNESS, safeValue).apply()
    }

    fun setVolumeHandoff(value: Boolean) {
        volumeHandoff.value = value
        prefs.edit().putBoolean(KEY_VOLUME_HANDOFF, value).apply()
    }

    fun setGridColumns(kind: GridKind, columns: Int) {
        val safeColumns = columns.coerceIn(GridKind.MIN_COLUMNS, GridKind.MAX_COLUMNS)
        gridColumns.value = gridColumns.value + (kind.key to safeColumns)
        prefs.edit().putInt(KEY_GRID_COLUMNS_PREFIX + kind.key, safeColumns).apply()
    }

    fun setGridTitleOverlay(value: Boolean) {
        gridTitleOverlay.value = value
        prefs.edit().putBoolean(KEY_GRID_TITLE_OVERLAY, value).apply()
    }

    fun setHideLibraryGridPlaylistPlayButton(value: Boolean) {
        hideLibraryGridPlaylistPlayButton.value = value
        prefs.edit().putBoolean(KEY_HIDE_LIBRARY_GRID_PLAY_BUTTON, value).apply()
    }

    fun setHideLibraryNewPlaylistTapLabel(value: Boolean) {
        hideLibraryNewPlaylistTapLabel.value = value
        prefs.edit().putBoolean(KEY_HIDE_LIBRARY_NEW_PLAYLIST_TAP_LABEL, value).apply()
    }

    fun setFrostedLibraryNewPlaylistMenu(value: Boolean) {
        frostedLibraryNewPlaylistMenu.value = value
        prefs.edit().putBoolean(KEY_FROSTED_LIBRARY_NEW_PLAYLIST_MENU, value).apply()
    }

    fun setFrostedLibraryOverflowMenu(value: Boolean) {
        frostedLibraryOverflowMenu.value = value
        prefs.edit().putBoolean(KEY_FROSTED_LIBRARY_OVERFLOW_MENU, value).apply()
    }

    fun setShowSongRecognitionIcon(value: Boolean) {
        showSongRecognitionIcon.value = value
        prefs.edit().putBoolean(KEY_SHOW_SONG_RECOGNITION_ICON, value).apply()
    }

    fun setFavoritePlaylistCoverUri(uri: String?) {
        val normalized = uri?.trim()?.takeIf(String::isNotEmpty)
        favoritePlaylistCoverUri.value = normalized
        prefs.edit().apply {
            if (normalized == null) remove(KEY_FAVORITE_PLAYLIST_COVER_URI)
            else putString(KEY_FAVORITE_PLAYLIST_COVER_URI, normalized)
        }.apply()
    }

    fun setFavoritePlaylistLogoUri(uri: String?) {
        val normalized = uri?.trim()?.takeIf(String::isNotEmpty)
        favoritePlaylistLogoUri.value = normalized
        prefs.edit().apply {
            if (normalized == null) remove(KEY_FAVORITE_PLAYLIST_LOGO_URI)
            else putString(KEY_FAVORITE_PLAYLIST_LOGO_URI, normalized)
        }.apply()
    }

    fun setLibraryGridPlaylistMenuUsesArtworkColor(value: Boolean) {
        libraryGridPlaylistMenuUsesArtworkColor.value = value
        prefs.edit().putBoolean(KEY_LIBRARY_GRID_PLAYLIST_MENU_ARTWORK_COLOR, value).apply()
    }

    fun setAddToPlaylistMenuUsesArtworkColor(value: Boolean) {
        addToPlaylistMenuUsesArtworkColor.value = value
        prefs.edit().putBoolean(KEY_ADD_TO_PLAYLIST_MENU_ARTWORK_COLOR, value).apply()
    }

    fun setLockBottomBarExpanded(value: Boolean) {
        lockBottomBarExpanded.value = value
        prefs.edit().putBoolean(KEY_LOCK_BOTTOM_BAR_EXPANDED, value).apply()
    }

    fun setCustomFont(path: String, displayName: String) {
        customFontPath.value = path
        customFontName.value = displayName
        prefs.edit().putString(KEY_CUSTOM_FONT_PATH, path).putString(KEY_CUSTOM_FONT_NAME, displayName).apply()
    }

    fun setShuffleEnabled(value: Boolean) {
        shuffleEnabled.value = value
        prefs.edit().putBoolean(KEY_SHUFFLE_ENABLED, value).apply()
    }

    fun setWeightedShuffleEnabled(value: Boolean) {
        weightedShuffleEnabled.value = value
        prefs.edit().putBoolean(KEY_WEIGHTED_SHUFFLE_ENABLED, value).apply()
    }

    fun setRepeatMode(value: Int) {
        repeatMode.value = value
        prefs.edit().putInt(KEY_REPEAT_MODE, value).apply()
    }

    fun setRestartQueueWhenEnded(value: Boolean) {
        restartQueueWhenEnded.value = value
        prefs.edit().putBoolean(KEY_RESTART_QUEUE_WHEN_ENDED, value).apply()
    }

    fun setAdvanceQueueWhenRepeatOff(value: Boolean) {
        advanceQueueWhenRepeatOff.value = value
        prefs.edit().putBoolean(KEY_ADVANCE_QUEUE_WHEN_REPEAT_OFF, value).apply()
    }

    fun setMediaControlFavoriteUsesStar(value: Boolean) {
        mediaControlFavoriteUsesStar.value = value
        prefs.edit().putBoolean(KEY_MEDIA_CONTROL_FAVORITE_USES_STAR, value).apply()
    }

    fun setMediaControlSecondaryAction(value: MediaControlSecondaryAction) {
        mediaControlSecondaryAction.value = value
        prefs.edit().putString(KEY_MEDIA_CONTROL_SECONDARY_ACTION, value.name).apply()
    }

    fun setHideMediaControlCustomActions(value: Boolean) {
        hideMediaControlCustomActions.value = value
        prefs.edit().putBoolean(KEY_HIDE_MEDIA_CONTROL_CUSTOM_ACTIONS, value).apply()
    }

    fun setAudioQualityWifi(value: AudioQuality) {
        audioQualityWifi.value = value
        prefs.edit().putString(KEY_QUALITY_WIFI, value.name).apply()
    }

    fun setAudioQualityCellular(value: AudioQuality) {
        audioQualityCellular.value = value
        prefs.edit().putString(KEY_QUALITY_CELLULAR, value.name).apply()
    }

    fun setDownloadQuality(value: DownloadQuality) {
        downloadQuality.value = value
        prefs.edit().putString(KEY_QUALITY_DOWNLOAD, value.name).apply()
    }

    fun setDownloadStorageMode(value: DownloadStorageMode) {
        downloadStorageMode.value = value
        prefs.edit().putString(KEY_DOWNLOAD_STORAGE_MODE, value.name).apply()
    }

    fun setDownloadDestinationTreeUri(value: String?) {
        val normalized = value?.takeIf(String::isNotBlank)
        downloadDestinationTreeUri.value = normalized
        prefs.edit().apply {
            if (normalized == null) remove(KEY_DOWNLOAD_DESTINATION_TREE_URI)
            else putString(KEY_DOWNLOAD_DESTINATION_TREE_URI, normalized)
        }.apply()
    }

    fun setWifiOnlyDownloads(value: Boolean) {
        wifiOnlyDownloads.value = value
        prefs.edit().putBoolean(KEY_WIFI_ONLY_DOWNLOADS, value).apply()
    }


    fun setSkipSilence(value: Boolean) {
        skipSilence.value = value
        prefs.edit().putBoolean(KEY_SKIP_SILENCE, value).apply()
    }

    fun setAudioOffloadEnabled(value: Boolean) {
        val allowed = value && crossfadeDurationMs.value == 0 && !smartFadeEnabled.value
        audioOffloadEnabled.value = allowed
        prefs.edit().putBoolean(KEY_AUDIO_OFFLOAD_ENABLED, allowed).apply()
    }

    fun setCrossfadeDurationMs(value: Int) {
        val normalized = nearestCrossfadeDuration(value)
        if (normalized > 0) setAudioOffloadEnabled(false)
        crossfadeDurationMs.value = normalized
        prefs.edit()
            .putInt(KEY_CROSSFADE_DURATION_MS, normalized)
            .putInt(KEY_CROSSFADE_SECONDS, ((normalized + 500) / 1000).coerceIn(0, MAX_CROSSFADE_SECONDS))
            .apply()
    }

    fun setAbRepeatEnabled(value: Boolean) {
        abRepeatEnabled.value = value
        if (!value) com.music.bitchord.playback.ABRepeatController.clear()
        prefs.edit().putBoolean(KEY_AB_REPEAT_ENABLED, value).apply()
    }

    @Deprecated("Use setCrossfadeDurationMs")
    fun setCrossfadeSeconds(value: Int) = setCrossfadeDurationMs(value.coerceIn(0, MAX_CROSSFADE_SECONDS) * 1000)

    fun crossfadeSliderIndex(durationMs: Int = crossfadeDurationMs.value): Int =
        crossfadeDurationOptionsMs.indexOf(nearestCrossfadeDuration(durationMs)).coerceAtLeast(0)

    fun setCrossfadeFromSlider(index: Int) {
        setCrossfadeDurationMs(crossfadeDurationOptionsMs[index.coerceIn(crossfadeDurationOptionsMs.indices)])
    }

    private fun nearestCrossfadeDuration(value: Int): Int {
        val normalized = value.coerceIn(0, MAX_CROSSFADE_DURATION_MS)
        return crossfadeDurationOptionsMs.minByOrNull { kotlin.math.abs(it - normalized) } ?: 0
    }

    fun setCdRippingOutputTreeUri(value: String?) {
        cdRippingOutputTreeUri.value = value
        prefs.edit().apply {
            if (value.isNullOrBlank()) remove(KEY_CD_RIPPING_OUTPUT_TREE_URI)
            else putString(KEY_CD_RIPPING_OUTPUT_TREE_URI, value)
        }.apply()
    }

    fun setCdRippingRetries(value: Int) {
        val normalized = value.coerceIn(0, 5)
        cdRippingRetries.value = normalized
        prefs.edit().putInt(KEY_CD_RIPPING_RETRIES, normalized).apply()
    }

    fun setCdRippingSpeedX(value: Int) {
        val normalized = value.coerceIn(1, 12)
        cdRippingSpeedX.value = normalized
        prefs.edit().putInt(KEY_CD_RIPPING_SPEED_X, normalized).apply()
    }

    fun setCdRippingOutputFormat(value: CdRippingOutputFormat) {
        cdRippingOutputFormat.value = value
        prefs.edit().putString(KEY_CD_RIPPING_FORMAT, value.name).apply()
    }

    fun setCdRippingVerifyReads(value: Boolean) {
        cdRippingVerifyReads.value = value
        prefs.edit().putBoolean(KEY_CD_RIPPING_VERIFY, value).apply()
    }

    fun setCdRippingFilenameTemplate(value: String) {
        val normalized = sanitizeCdRippingFilenameTemplate(value)
        cdRippingFilenameTemplate.value = normalized
        prefs.edit().putString(KEY_CD_RIPPING_FILENAME_TEMPLATE, normalized).apply()
    }

    fun setHeadphoneBurnInEnabled(value: Boolean) {
        headphoneBurnInEnabled.value = value
        prefs.edit().putBoolean(KEY_HEADPHONE_BURN_IN_ENABLED, value).apply()
    }

    fun setHeadphoneBurnInDurationMinutes(value: Int) {
        val normalized = value.coerceIn(5, MAX_HEADPHONE_BURN_IN_DURATION_MINUTES)
        headphoneBurnInDurationMinutes.value = normalized
        prefs.edit().putInt(KEY_HEADPHONE_BURN_IN_DURATION_MINUTES, normalized).apply()
    }

    fun setHeadphoneBurnInSource(value: HeadphoneBurnInSource) {
        headphoneBurnInSource.value = value
        prefs.edit().putString(KEY_HEADPHONE_BURN_IN_SOURCE, value.name).apply()
    }

    fun setHeadphoneBurnInMusicUri(value: String?) {
        val normalized = value?.takeIf { it.startsWith("content://") && it.length <= 8_192 }
        headphoneBurnInMusicUri.value = normalized
        prefs.edit().apply {
            if (normalized == null) remove(KEY_HEADPHONE_BURN_IN_MUSIC_URI)
            else putString(KEY_HEADPHONE_BURN_IN_MUSIC_URI, normalized)
        }.apply()
    }

    private fun sanitizeCdRippingFilenameTemplate(value: String?): String = value
        ?.filterNot { it.isISOControl() }
        ?.take(160)
        ?.trim()
        ?.ifBlank { "{track} - {title}" }
        ?: "{track} - {title}"

    fun setSmartFadeEnabled(value: Boolean) {
        if (value) setAudioOffloadEnabled(false)
        smartFadeEnabled.value = value
        prefs.edit().putBoolean(KEY_SMART_FADE, value).apply()
    }

    fun setAutomixPerformanceMode(value: AutomixPerformanceMode) {
        automixPerformanceMode.value = value
        prefs.edit().putString(KEY_AUTOMIX_PERFORMANCE_MODE, value.name).apply()
    }

    fun setResamplerCutoffHz(value: Int) {
        val normalized = normalizeResamplerCutoffHz(value)
        resamplerCutoffHz.value = normalized
        prefs.edit().putInt(KEY_RESAMPLER_CUTOFF_HZ, normalized).apply()
    }

    fun setDolbyAtmos(value: Boolean) {
        dolbyAtmos.value = value
        prefs.edit().putBoolean(KEY_DOLBY_ATMOS, value).apply()
    }

    fun setDiracAudioEnabled(value: Boolean) {
        diracAudioEnabled.value = value
        prefs.edit().putBoolean(KEY_DIRAC_AUDIO_ENABLED, value).apply()
    }

    fun setDiracAudioPreset(value: Int) {
        val normalized = value.coerceIn(0, 2)
        diracAudioPreset.value = normalized
        prefs.edit().putInt(KEY_DIRAC_AUDIO_PRESET, normalized).apply()
    }

    fun setSpatialAudio(value: Boolean) {
        spatialAudio.value = value
        prefs.edit().putBoolean(KEY_SPATIAL_AUDIO, value).apply()
    }

    fun setSurround360Enabled(value: Boolean) {
        surround360Enabled.value = value
        prefs.edit().putBoolean(KEY_SURROUND_360, value).apply()
    }

    fun setPanorama360Enabled(value: Boolean) {
        panorama360Enabled.value = value
        prefs.edit().putBoolean(KEY_PANORAMA_360, value).apply()
    }

    fun setMultibandCompressorEnabled(value: Boolean) {
        multibandCompressorEnabled.value = value
        prefs.edit().putBoolean("multiband_compressor_enabled", value).apply()
    }

    fun setTruePeakLimiterEnabled(value: Boolean) {
        truePeakLimiterEnabled.value = value
        prefs.edit().putBoolean("true_peak_limiter_enabled", value).apply()
    }

    fun setLoudnessMeterEnabled(value: Boolean) {
        loudnessMeterEnabled.value = value
        prefs.edit().putBoolean("loudness_meter_enabled", value).apply()
    }

    fun setEbuR128MeterEnabled(value: Boolean) {
        ebuR128MeterEnabled.value = value
        prefs.edit().putBoolean("ebu_r128_meter_enabled", value).apply()
    }

    fun setDynamicRangeMeterEnabled(value: Boolean) {
        dynamicRangeMeterEnabled.value = value
        prefs.edit().putBoolean("dynamic_range_meter_enabled", value).apply()
    }

    fun setTruePeakMeterEnabled(value: Boolean) {
        truePeakMeterEnabled.value = value
        prefs.edit().putBoolean("true_peak_meter_enabled", value).apply()
    }

    fun setTruePeakLimiterCeilingTenthsDb(value: Int) {
        val safe = value.coerceIn(-60, 0)
        truePeakLimiterCeilingTenthsDb.value = safe
        prefs.edit().putInt("true_peak_ceiling_tenths", safe).apply()
    }

    fun setCompressorLowCrossoverHz(value: Int) {
        val safe = value.coerceIn(60, 600)
        compressorLowCrossoverHz.value = safe
        prefs.edit().putInt("mbc_low_xover", safe).apply()
    }

    fun setCompressorHighCrossoverHz(value: Int) {
        val safe = value.coerceIn(1000, 8000)
        compressorHighCrossoverHz.value = safe
        prefs.edit().putInt("mbc_high_xover", safe).apply()
    }

    fun setCompressorBandValue(index: Int, value: Int) {
        val next = compressorBandValues.value.toMutableList().also { it[index] = value }
        compressorBandValues.value = next
        prefs.edit().putString("mbc_bands", next.joinToString(",")).apply()
    }

    internal fun currentCompressorBands(): Array<com.music.bitchord.playback.mastering.BandSettings> {
        val v = compressorBandValues.value
        return Array(3) {
            com.music.bitchord.playback.mastering.BandSettings(
                v[it * 3].toDouble(), v[it * 3 + 1] / 10.0, v[it * 3 + 2] / 10.0,
            )
        }
    }

    fun isLoudnessMeterActive(): Boolean = loudnessMeterEnabled.value || ebuR128MeterEnabled.value

    fun setStereoWidthEnabled(value: Boolean) {
        stereoWidthEnabled.value = value
        prefs.edit().putBoolean(KEY_STEREO_WIDTH_ENABLED, value).apply()
    }

    fun setStereoWidthPercent(value: Int) {
        val safeValue = value.coerceIn(0, 200)
        stereoWidthPercent.value = safeValue
        prefs.edit().putInt(KEY_STEREO_WIDTH_PERCENT, safeValue).apply()
    }

    fun setCrossfeedEnabled(value: Boolean) {
        crossfeedEnabled.value = value
        prefs.edit().putBoolean(KEY_CROSSFEED_ENABLED, value).apply()
    }

    fun setKaraokeCenterCancellationEnabled(value: Boolean) {
        karaokeCenterCancellationEnabled.value = value
        prefs.edit().putBoolean(KEY_KARAOKE_CENTER_CANCELLATION_ENABLED, value).apply()
    }

    fun setKaraokeVocalReductionPercent(value: Int) {
        val safeValue = value.coerceIn(0, 100)
        karaokeVocalReductionPercent.value = safeValue
        prefs.edit().putInt(KEY_KARAOKE_VOCAL_REDUCTION_PERCENT, safeValue).apply()
    }

    fun setKaraokeInstrumentLevelPercent(value: Int) {
        val safeValue = value.coerceIn(0, 100)
        karaokeInstrumentLevelPercent.value = safeValue
        prefs.edit().putInt(KEY_KARAOKE_INSTRUMENT_LEVEL_PERCENT, safeValue).apply()
    }

    fun setMultichannelDownmixEnabled(value: Boolean) {
        multichannelDownmixEnabled.value = value
        prefs.edit().putBoolean(KEY_MULTICHANNEL_DOWNMIX_ENABLED, value).apply()
    }

    fun setMultichannelDownmixPreampDb(value: Float) {
        val normalized = value.coerceIn(DownmixConfig.MIN_PREAMP_DB, DownmixConfig.MAX_PREAMP_DB)
        multichannelDownmixPreampDb.value = normalized
        prefs.edit().putFloat(KEY_MULTICHANNEL_DOWNMIX_PREAMP_DB, normalized).apply()
    }

    fun toggleMultichannelDownmixMute(channelId: String) {
        val next = multichannelDownmixMutedChannels.value.toMutableSet().apply {
            if (!add(channelId)) remove(channelId)
        }.toSet()
        multichannelDownmixMutedChannels.value = next
        prefs.edit().putStringSet(KEY_MULTICHANNEL_DOWNMIX_MUTED, next).apply()
    }

    fun toggleMultichannelDownmixSolo(channelId: String) {
        val next = multichannelDownmixSoloChannels.value.toMutableSet().apply {
            if (!add(channelId)) remove(channelId)
        }.toSet()
        multichannelDownmixSoloChannels.value = next
        prefs.edit().putStringSet(KEY_MULTICHANNEL_DOWNMIX_SOLO, next).apply()
    }

    fun clearMultichannelDownmixMuteSolo() {
        multichannelDownmixMutedChannels.value = emptySet()
        multichannelDownmixSoloChannels.value = emptySet()
        prefs.edit().remove(KEY_MULTICHANNEL_DOWNMIX_MUTED).remove(KEY_MULTICHANNEL_DOWNMIX_SOLO).apply()
    }

    fun setMultichannelDownmixAutoHeadroom(enabled: Boolean) {
        multichannelDownmixAutoHeadroom.value = enabled
        prefs.edit().putBoolean(KEY_MULTICHANNEL_DOWNMIX_AUTO_HEADROOM, enabled).apply()
    }

    fun currentDownmixConfig(): DownmixConfig = DownmixConfig(
        enabled = multichannelDownmixEnabled.value,
        preampDb = multichannelDownmixPreampDb.value,
        mutedChannels = multichannelDownmixMutedChannels.value,
        soloChannels = multichannelDownmixSoloChannels.value,
        autoHeadroom = multichannelDownmixAutoHeadroom.value,
    )

    fun setPlaybackSpeed(value: Float) {
        val normalized = value.coerceIn(0.1f, 10.0f)
        playbackSpeed.value = normalized
        prefs.edit().putFloat(KEY_SPEED, normalized).apply()
    }

    fun setPlaybackPitch(value: Float) {
        val normalized = value.coerceIn(0.5f, 2.0f)
        playbackPitch.value = normalized
        prefs.edit().putFloat(KEY_PITCH, normalized).apply()
    }

    fun setShowNerdStats(value: Boolean) {
        showNerdStats.value = value
        prefs.edit().putBoolean(KEY_NERD_STATS, value).apply()
    }

    fun setShowBestPart(value: Boolean) {
        showBestPart.value = value
        prefs.edit().putBoolean(KEY_SHOW_BEST_PART, value).apply()
    }

    fun setNerdStatsAlwaysOnArtwork(value: Boolean) {
        nerdStatsAlwaysOnArtwork.value = value
        prefs.edit().putBoolean(KEY_NERD_STATS_ALWAYS_ON_ARTWORK, value).apply()
    }

    fun setThemeMode(value: ThemeMode) {
        themeMode.value = value
        prefs.edit()
            .putString(KEY_THEME, value.name)
            .putBoolean(KEY_THEME_MATCHES_ARTWORK, value == ThemeMode.ARTWORK)
            .apply()
    }

    fun setCustomThemeImageUri(value: String?) {
        customThemeImageUri.value = value
        prefs.edit().apply {
            if (value.isNullOrBlank()) remove(KEY_CUSTOM_THEME_IMAGE_URI)
            else putString(KEY_CUSTOM_THEME_IMAGE_URI, value)
        }.apply()
    }

    fun setMatchButtonAccentToArtwork(value: Boolean) {
        matchButtonAccentToArtwork.value = value
        prefs.edit().putBoolean(KEY_MATCH_BUTTON_ACCENT_TO_ARTWORK, value).apply()
    }

    fun setMiniPlayerArtworkColor(value: Boolean) {
        miniPlayerArtworkColor.value = value
        prefs.edit().putBoolean(KEY_MINI_PLAYER_ARTWORK_COLOR, value).apply()
    }

    fun setMiniPlayerPlayerBackgroundColor(value: Boolean) {
        miniPlayerPlayerBackgroundColor.value = value
        prefs.edit().putBoolean(KEY_MINI_PLAYER_PLAYER_BACKGROUND_COLOR, value).apply()
    }

    fun setNavigationBarMatchesMiniPlayerColor(value: Boolean) {
        navigationBarMatchesMiniPlayerColor.value = value
        prefs.edit().putBoolean(KEY_NAVIGATION_BAR_MATCHES_MINI_PLAYER_COLOR, value).apply()
    }

    fun setNavigationBarPlayerBackgroundColor(value: Boolean) {
        navigationBarPlayerBackgroundColor.value = value
        prefs.edit().putBoolean(KEY_NAVIGATION_BAR_PLAYER_BACKGROUND_COLOR, value).apply()
    }

    fun setForceWhiteNavigationBar(value: Boolean) {
        forceWhiteNavigationBar.value = value
        prefs.edit().putBoolean(KEY_FORCE_WHITE_NAVIGATION_BAR, value).apply()
    }

    /** Persists one safe color override, or AUTO to follow the artwork. */
    fun setPlayerInkColor(group: PlayerInkGroup, value: String): Boolean {
        val normalized = value.trim().uppercase(Locale.ROOT)
        if (normalized != PLAYER_INK_AUTOMATIC && !normalized.matches(PLAYER_INK_COLOR_REGEX)) {
            return false
        }
        playerInkColors.value = playerInkColors.value + (group to normalized)
        val key = playerInkPreferenceKey(group)
        prefs.edit().putString(key, normalized).apply()
        return true
    }

    private fun playerInkPreferenceKey(group: PlayerInkGroup) = "player_ink_${group.preferenceSuffix}"

    fun setMiniPlayerArtworkOutline(value: Boolean) {
        miniPlayerArtworkOutline.value = value
        prefs.edit().putBoolean(KEY_MINI_PLAYER_ARTWORK_OUTLINE, value).apply()
    }

    fun setMiniPlayerPreviousButton(value: Boolean) {
        miniPlayerPreviousButton.value = value
        prefs.edit().putBoolean(KEY_MINI_PLAYER_PREVIOUS_BUTTON, value).apply()
    }

    fun setMiniPlayerUseDoubleArrowSkipButtons(value: Boolean) {
        miniPlayerUseDoubleArrowSkipButtons.value = value
        prefs.edit().putBoolean(KEY_MINI_PLAYER_DOUBLE_ARROW_SKIP_BUTTONS, value).apply()
    }

    fun setPlayerSkipButtonsMatchMiniPlayer(value: Boolean) {
        playerSkipButtonsMatchMiniPlayer.value = value
        prefs.edit().putBoolean(KEY_PLAYER_SKIP_BUTTONS_MATCH_MINI_PLAYER, value).apply()
    }

    fun setRepeatButtonUsesReferenceIcon(value: Boolean) {
        repeatButtonUsesReferenceIcon.value = value
        prefs.edit().putBoolean(KEY_REPEAT_BUTTON_REFERENCE_ICON, value).apply()
    }

    fun setMiniPlayerSwipeChangesTrack(value: Boolean) {
        miniPlayerSwipeChangesTrack.value = value
        prefs.edit().putBoolean(KEY_MINI_PLAYER_SWIPE_CHANGES_TRACK, value).apply()
    }

    fun setMiniPlayerSwipeUpExpands(value: Boolean) {
        miniPlayerSwipeUpExpands.value = value
        prefs.edit().putBoolean(KEY_MINI_PLAYER_SWIPE_UP_EXPANDS, value).apply()
    }

    fun setMiniPlayerSwipeDownDismisses(value: Boolean) {
        miniPlayerSwipeDownDismisses.value = value
        prefs.edit().putBoolean(KEY_MINI_PLAYER_SWIPE_DOWN_DISMISSES, value).apply()
    }

    fun setPlaylistTrackMenuUsesArtworkColor(value: Boolean) {
        playlistTrackMenuUsesArtworkColor.value = value
        prefs.edit().putBoolean(KEY_PLAYLIST_TRACK_MENU_ARTWORK_COLOR, value).apply()
    }

    fun setPlaylistPlaybackSettingsUseArtworkColor(value: Boolean) {
        playlistPlaybackSettingsUseArtworkColor.value = value
        prefs.edit().putBoolean(KEY_PLAYLIST_PLAYBACK_SETTINGS_ARTWORK_COLOR, value).apply()
    }

    fun setPlayerTitleFontSizeSp(value: Float) {
        val safe = value.coerceIn(12f, 36f)
        playerTitleFontSizeSp.value = safe
        prefs.edit().putFloat(KEY_PLAYER_TITLE_FONT_SIZE_SP, safe).apply()
    }

    fun setPlayerArtistFontSizeSp(value: Float) {
        val safe = value.coerceIn(12f, 36f)
        playerArtistFontSizeSp.value = safe
        prefs.edit().putFloat(KEY_PLAYER_ARTIST_FONT_SIZE_SP, safe).apply()
    }

    fun setPlayerPlayPauseIconSizeDp(value: Float) {
        val safe = value.coerceIn(40f, 78f)
        playerPlayPauseIconSizeDp.value = safe
        prefs.edit().putFloat(KEY_PLAYER_PLAY_PAUSE_ICON_SIZE_DP, safe).apply()
    }

    fun setPlayerPlayPauseCornerRadiusPercent(value: Int) {
        val safe = value.coerceIn(0, 100)
        playerPlayPauseCornerRadiusPercent.value = safe
        prefs.edit().putInt(KEY_PLAYER_PLAY_PAUSE_CORNER_RADIUS_PERCENT, safe).apply()
    }

    fun setPlayerPlayPauseAnimation(value: Boolean) {
        playerPlayPauseAnimation.value = value
        prefs.edit().putBoolean(KEY_PLAYER_PLAY_PAUSE_ANIMATION, value).apply()
    }

    fun setPlayerSkipAnimations(value: Boolean) {
        playerSkipAnimations.value = value
        prefs.edit().putBoolean(KEY_PLAYER_SKIP_ANIMATIONS, value).apply()
    }

    fun setPlayerTransportButtonSpacingDp(value: Float) {
        val safe = value.coerceIn(0f, MAX_PLAYER_BUTTON_SPACING_DP)
        playerTransportButtonSpacingDp.value = safe
        prefs.edit().putFloat(KEY_PLAYER_TRANSPORT_BUTTON_SPACING_DP, safe).apply()
    }

    fun setPlayerActionButtonSpacingDp(value: Float) {
        val safe = value.coerceIn(0f, MAX_PLAYER_BUTTON_SPACING_DP)
        playerActionButtonSpacingDp.value = safe
        prefs.edit().putFloat(KEY_PLAYER_ACTION_BUTTON_SPACING_DP, safe).apply()
    }

    fun setPlayerQueueRainbowBackdrop(value: Boolean) {
        playerQueueRainbowBackdrop.value = value
        prefs.edit().putBoolean(KEY_PLAYER_QUEUE_RAINBOW_BACKDROP, value).apply()
    }

    fun setCollectionQueueRainbowBackdrop(value: Boolean) {
        collectionQueueRainbowBackdrop.value = value
        prefs.edit().putBoolean(KEY_COLLECTION_QUEUE_RAINBOW_BACKDROP, value).apply()
    }

    fun setPlayerSideControlScale(value: Float) {
        val safe = value.coerceIn(MIN_PLAYER_SIDE_CONTROL_SCALE, MAX_PLAYER_SIDE_CONTROL_SCALE)
        playerSideControlScale.value = safe
        prefs.edit().putFloat(KEY_PLAYER_SIDE_CONTROL_SCALE, safe).apply()
    }

    fun setPlayerOuterActionControlScale(value: Float) {
        val safe = value.coerceIn(MIN_PLAYER_SIDE_CONTROL_SCALE, MAX_PLAYER_SIDE_CONTROL_SCALE)
        playerOuterActionControlScale.value = safe
        prefs.edit().putFloat(KEY_PLAYER_OUTER_ACTION_CONTROL_SCALE, safe).apply()
    }

    fun setPlayerSeekBarVerticalOffsetDp(value: Int) {
        val safe = value.coerceIn(MIN_PLAYER_CONTROLS_VERTICAL_OFFSET_DP, MAX_PLAYER_CONTROLS_VERTICAL_OFFSET_DP)
        playerSeekBarVerticalOffsetDp.value = safe
        prefs.edit().putInt(KEY_PLAYER_SEEK_BAR_VERTICAL_OFFSET_DP, safe).apply()
    }

    fun setPlayerLyricsStripVerticalOffsetDp(value: Int) {
        val safe = value.coerceIn(MIN_PLAYER_LYRICS_STRIP_VERTICAL_OFFSET_DP, MAX_PLAYER_LYRICS_STRIP_VERTICAL_OFFSET_DP)
        playerLyricsStripVerticalOffsetDp.value = safe
        prefs.edit().putInt(KEY_PLAYER_LYRICS_STRIP_VERTICAL_OFFSET_DP, safe).apply()
    }

    fun setPlayerTransportVerticalOffsetDp(value: Int) {
        val safe = value.coerceIn(MIN_PLAYER_CONTROLS_VERTICAL_OFFSET_DP, MAX_PLAYER_CONTROLS_VERTICAL_OFFSET_DP)
        playerTransportVerticalOffsetDp.value = safe
        prefs.edit().putInt(KEY_PLAYER_TRANSPORT_VERTICAL_OFFSET_DP, safe).apply()
    }

    fun setPlayerBottomActionsVerticalOffsetDp(value: Int) {
        val safe = value.coerceIn(MIN_PLAYER_CONTROLS_VERTICAL_OFFSET_DP, MAX_PLAYER_CONTROLS_VERTICAL_OFFSET_DP)
        playerBottomActionsVerticalOffsetDp.value = safe
        prefs.edit().putInt(KEY_PLAYER_BOTTOM_ACTIONS_VERTICAL_OFFSET_DP, safe).apply()
    }

    fun setHidePlaylistPlayButtonLabel(value: Boolean) {
        hidePlaylistPlayButtonLabel.value = value
        prefs.edit().putBoolean(KEY_HIDE_PLAYLIST_PLAY_BUTTON_LABEL, value).apply()
    }

    fun setWhiteCollectionPlayButton(value: Boolean) {
        whiteCollectionPlayButton.value = value
        prefs.edit().putBoolean(KEY_WHITE_COLLECTION_PLAY_BUTTON, value).apply()
    }

    fun setPlaylistDetailLiquidGlassButtons(value: Boolean) {
        playlistDetailLiquidGlassButtons.value = value
        prefs.edit().putBoolean(KEY_PLAYLIST_DETAIL_LIQUID_GLASS_BUTTONS, value).apply()
    }

    fun setPlaylistDetailPlayButtonScale(value: Float) {
        val safe = ((value.coerceIn(0.9f, 1.7f) * 10f).roundToInt() / 10f)
        playlistDetailPlayButtonScale.value = safe
        prefs.edit()
            .putFloat(KEY_PLAYLIST_DETAIL_PLAY_BUTTON_SCALE, safe)
            .remove(KEY_PLAYLIST_DETAIL_LARGE_PLAY_BUTTON)
            .apply()
    }

    fun setAlbumDetailPlayButtonScale(value: Float) {
        val safe = ((value.coerceIn(0.9f, 1.7f) * 10f).roundToInt() / 10f)
        albumDetailPlayButtonScale.value = safe
        prefs.edit().putFloat(KEY_ALBUM_DETAIL_PLAY_BUTTON_SCALE, safe).apply()
    }

    fun setPlaylistPlaybackSettingsSortStyle(value: Boolean) {
        playlistPlaybackSettingsSortStyle.value = value
        prefs.edit().putBoolean(KEY_PLAYLIST_PLAYBACK_SETTINGS_SORT_STYLE, value).apply()
    }

    fun setPlaylistTrackMenuSortStyle(value: Boolean) {
        playlistTrackMenuSortStyle.value = value
        prefs.edit().putBoolean(KEY_PLAYLIST_TRACK_MENU_SORT_STYLE, value).apply()
    }

    fun setPlayerDetailsMenuSortStyle(value: Boolean) {
        playerDetailsMenuSortStyle.value = value
        prefs.edit().putBoolean(KEY_PLAYER_DETAILS_MENU_SORT_STYLE, value).apply()
    }

    fun setPlaylistArtworkVibrancy(value: PlaylistArtworkVibrancy) {
        playlistArtworkVibrancy.value = value
        prefs.edit()
            .putString(KEY_PLAYLIST_ARTWORK_VIBRANCY, value.name)
            .remove(KEY_PLAYLIST_ARTWORK_BRIGHTNESS)
            .apply()
    }

    fun setHideAutoPlayQueueDescription(value: Boolean) {
        hideAutoPlayQueueDescription.value = value
        prefs.edit().putBoolean(KEY_HIDE_AUTOPLAY_QUEUE_DESCRIPTION, value).apply()
    }

    fun setHideAutoPlayQueueSection(value: Boolean) {
        hideAutoPlayQueueSection.value = value
        prefs.edit().putBoolean(KEY_HIDE_AUTOPLAY_QUEUE_SECTION, value).apply()
    }

    fun setShowPlayerTopGrabber(value: Boolean) {
        showPlayerTopGrabber.value = value
        prefs.edit().putBoolean(KEY_SHOW_PLAYER_TOP_GRABBER, value).apply()
    }

    fun setWhiteCollectionActionButtons(value: Boolean) {
        whiteCollectionActionButtons.value = value
        prefs.edit().putBoolean(KEY_WHITE_COLLECTION_ACTION_BUTTONS, value).apply()
    }

    fun setSettingsTopBarUsesMoreIcon(value: Boolean) {
        settingsTopBarUsesMoreIcon.value = value
        prefs.edit().putBoolean(KEY_SETTINGS_TOP_BAR_MORE_ICON, value).apply()
    }

    fun setRootTabFloatingSettingsOnly(value: Boolean) {
        rootTabFloatingSettingsOnly.value = value
        prefs.edit().putBoolean(KEY_ROOT_TAB_FLOATING_SETTINGS_ONLY, value).apply()
    }

    fun setRootTabLargeHeader(value: Boolean) {
        rootTabLargeHeader.value = value
        prefs.edit().putBoolean(KEY_ROOT_TAB_LARGE_HEADER, value).apply()
    }

    fun setRootTabLabelsEnglish(value: Boolean) {
        rootTabLabelsEnglish.value = value
        prefs.edit().putBoolean(KEY_ROOT_TAB_LABELS_ENGLISH, value).apply()
    }

    fun setHomeTabTitleMode(value: HomeTabTitleMode) {
        homeTabTitleMode.value = value
        prefs.edit().putInt(KEY_HOME_TAB_TITLE_MODE, value.persistedValue).apply()
    }

    fun setHideSettingsIconOnScroll(value: Boolean) {
        hideSettingsIconOnScroll.value = value
        prefs.edit().putBoolean(KEY_HIDE_SETTINGS_ICON_ON_SCROLL, value).apply()
    }

    fun setPinMusicLibraryTopBar(value: Boolean) {
        pinMusicLibraryTopBar.value = value
        prefs.edit().putBoolean(KEY_PIN_MUSIC_LIBRARY_TOP_BAR, value).apply()
    }

    fun setKeepMusicLibraryTopBarHiddenUntilTop(value: Boolean) {
        keepMusicLibraryTopBarHiddenUntilTop.value = value
        prefs.edit().putBoolean(KEY_MUSIC_LIBRARY_TOP_BAR_HIDDEN_UNTIL_TOP, value).apply()
    }

    fun setStopLibraryAtScrollBounds(value: Boolean) {
        stopLibraryAtScrollBounds.value = value
        prefs.edit().putBoolean(KEY_STOP_LIBRARY_AT_SCROLL_BOUNDS, value).apply()
    }

    fun setHideLocalQuickSearch(value: Boolean) {
        hideLocalQuickSearch.value = value
        prefs.edit().putBoolean(KEY_HIDE_LOCAL_QUICK_SEARCH, value).apply()
    }

    fun setTabletFullscreenPlayer(value: Boolean) {
        tabletFullscreenPlayer.value = value
        prefs.edit().putBoolean(KEY_TABLET_LYRICS_BESIDE_PLAYER, value).apply()
    }

    /** Adds or removes a local library shortcut and returns its resulting saved state. */
    fun toggleSavedYoutubeCollection(collection: SavedYoutubeCollection): Boolean {
        val current = savedYoutubeCollections.value
        val exists = current.any { it.browseId == collection.browseId }
        val updated = if (exists) current.filterNot { it.browseId == collection.browseId }
        else (listOf(collection) + current).take(MAX_SAVED_YOUTUBE_COLLECTIONS)
        savedYoutubeCollections.value = updated
        persistSavedYoutubeCollections(updated)
        return !exists
    }

    fun removeSavedYoutubeCollection(browseId: String) {
        val updated = savedYoutubeCollections.value.filterNot { it.browseId == browseId }
        if (updated.size == savedYoutubeCollections.value.size) return
        savedYoutubeCollections.value = updated
        persistSavedYoutubeCollections(updated)
    }

    fun renameSavedYoutubeCollection(browseId: String, newTitle: String) {
        val title = newTitle.trim().take(512)
        if (title.isBlank()) return
        val current = savedYoutubeCollections.value
        val updated = current.map { collection ->
            if (collection.browseId == browseId) collection.copy(title = title) else collection
        }
        if (updated == current) return
        savedYoutubeCollections.value = updated
        persistSavedYoutubeCollections(updated)
    }

    private fun readSavedYoutubeCollections(): List<SavedYoutubeCollection> = runCatching {
        val raw = prefs.getString(KEY_SAVED_YOUTUBE_COLLECTIONS, null).orEmpty()
        val array = JSONArray(raw)
        buildList {
            for (index in 0 until array.length().coerceAtMost(MAX_SAVED_YOUTUBE_COLLECTIONS)) {
                val item = array.optJSONObject(index) ?: continue
                val browseId = item.optString("browseId").trim()
                val title = item.optString("title").trim()
                if (browseId.isBlank() || title.isBlank()) continue
                add(
                    SavedYoutubeCollection(
                        browseId = browseId,
                        title = title,
                        subtitle = item.optString("subtitle"),
                        thumbnailUrl = item.optString("thumbnailUrl").takeIf(String::isNotBlank),
                        type = item.optString("type", "OTHER"),
                    ),
                )
            }
        }.distinctBy { it.browseId }
    }.getOrDefault(emptyList())

    private fun persistSavedYoutubeCollections(collections: List<SavedYoutubeCollection>) {
        if (!this::prefs.isInitialized) return
        val encoded = JSONArray().apply {
            collections.take(MAX_SAVED_YOUTUBE_COLLECTIONS).forEach { collection ->
                put(
                    JSONObject()
                        .put("browseId", collection.browseId.take(256))
                        .put("title", collection.title.take(512))
                        .put("subtitle", collection.subtitle.take(512))
                        .put("thumbnailUrl", collection.thumbnailUrl?.take(2048) ?: JSONObject.NULL)
                        .put("type", collection.type.take(32)),
                )
            }
        }
        prefs.edit().putString(KEY_SAVED_YOUTUBE_COLLECTIONS, encoded.toString()).apply()
    }

    fun setParametricEqEnabled(value: Boolean) {
        setParametricEqConfig(parametricEqConfig.value.copy(enabled = value))
    }

    fun setTpdfDitherEnabled(value: Boolean) {
        tpdfDitherEnabled.value = value
        prefs.edit().putBoolean(KEY_TPDF_DITHER_ENABLED, value).apply()
    }

    fun setEqualizerBalance(value: Float) {
        val safeValue = value.takeIf(Float::isFinite)?.coerceIn(-1f, 1f) ?: 0f
        equalizerBalance.value = safeValue
        prefs.edit().putFloat(KEY_EQUALIZER_BALANCE, safeValue).apply()
    }

    fun setChannelSwapEnabled(value: Boolean) {
        setParametricEqSwapChannels(value)
    }

    fun setParametricEqBand(index: Int, band: ParametricEqBand) {
        val updated = parametricEqConfig.value.globalBands.toMutableList()
        if (index !in updated.indices) return
        updated[index] = band.sanitized(updated[index])
        setParametricEqChannelBands(ParametricEqChannelTarget.GLOBAL, updated)
    }

    fun setParametricEqConfig(newConfig: ParametricEqConfig) {
        val safe = newConfig.sanitized()
        parametricEqConfig.value = safe
        parametricEqEnabled.value = safe.enabled
        parametricEqBands.value = safe.globalBands
        channelSwapEnabled.value = safe.swapChannels
        prefs.edit()
            .putBoolean(KEY_PARAMETRIC_EQ_ENABLED, safe.enabled)
            .putBoolean(KEY_CHANNEL_SWAP_ENABLED, safe.swapChannels)
            .putString(KEY_PARAMETRIC_EQ_BANDS, ParametricEqBand.encode(safe.globalBands))
            .putString(KEY_PARAMETRIC_EQ_CONFIG_JSON, safe.toJsonString())
            .apply()
    }

    fun setParametricEqSwapChannels(
        swap: Boolean,
        swapBeforeEq: Boolean = parametricEqConfig.value.swapBeforeEq,
    ) {
        setParametricEqConfig(
            parametricEqConfig.value.copy(
                swapChannels = swap,
                swapBeforeEq = swapBeforeEq,
            ),
        )
    }

    fun setParametricEqPreamps(
        globalDb: Float = parametricEqConfig.value.globalPreampDb,
        lrDb: Float = parametricEqConfig.value.lrPreampDb,
        leftDb: Float = parametricEqConfig.value.leftGainDb,
        rightDb: Float = parametricEqConfig.value.rightGainDb,
    ) {
        setParametricEqConfig(
            parametricEqConfig.value.copy(
                globalPreampDb = globalDb,
                lrPreampDb = lrDb,
                leftGainDb = leftDb,
                rightGainDb = rightDb,
                activePresetId = null,
            ),
        )
    }

    fun setParametricEqChannelBands(target: ParametricEqChannelTarget, bands: List<ParametricEqBand>) {
        val current = parametricEqConfig.value
        val updated = when (target) {
            ParametricEqChannelTarget.GLOBAL -> current.copy(globalBands = bands, activePresetId = null)
            ParametricEqChannelTarget.LEFT -> current.copy(leftBands = bands, activePresetId = null)
            ParametricEqChannelTarget.RIGHT -> current.copy(rightBands = bands, activePresetId = null)
        }
        setParametricEqConfig(updated)
    }

    fun importEelPreset(content: String, fileName: String? = null): EelEqParser.ParseResult {
        val result = EelEqParser.parse(content, fileName)
        val incoming = result.preset
        val existing = parametricEqPresets.value.toMutableList()
        val matchIndex = existing.indexOfFirst {
            it.id == incoming.id || it.name.equals(incoming.name, ignoreCase = true)
        }
        val saved = if (matchIndex >= 0) {
            incoming.copy(id = existing[matchIndex].id, createdAt = System.currentTimeMillis())
                .sanitized()
                .also { existing[matchIndex] = it }
        } else {
            incoming.sanitized().also { existing.add(0, it) }
        }
        saveParametricEqPresets(existing)
        setParametricEqConfig(
            saved.toConfig(enabled = true).copy(
                graphicEqEnabled = parametricEqConfig.value.graphicEqEnabled,
                graphicEqBands = parametricEqConfig.value.graphicEqBands,
            ),
        )
        return result.copy(preset = saved)
    }

    fun loadBundledSampleEel(): EelEqParser.ParseResult? {
        if (!this::appContext.isInitialized) return null
        return runCatching {
            val text = appContext.assets.open(BUNDLED_EEL_ASSET_PATH).bufferedReader().use { it.readText() }
            importEelPreset(text, BUNDLED_EEL_ASSET_PATH.substringAfterLast('/'))
        }.getOrNull()
    }

    fun saveCurrentAsParametricEqPreset(name: String): ParametricEqPreset {
        val cleanName = name.trim().take(MAX_PARAMETRIC_EQ_PRESET_NAME_LENGTH).ifEmpty { "Custom PEQ" }
        val current = parametricEqConfig.value
        val existing = parametricEqPresets.value.toMutableList()
        val matchIndex = existing.indexOfFirst { it.name.equals(cleanName, ignoreCase = true) }
        val preset = ParametricEqPreset(
            id = if (matchIndex >= 0) existing[matchIndex].id else UUID.randomUUID().toString(),
            name = cleanName,
            fileName = current.sourceFileName,
            sourceFileName = current.sourceFileName,
            notes = current.notes,
            createdAt = System.currentTimeMillis(),
            swapChannels = current.swapChannels,
            swapBeforeEq = current.swapBeforeEq,
            globalPreampDb = current.globalPreampDb,
            lrPreampDb = current.lrPreampDb,
            leftGainDb = current.leftGainDb,
            rightGainDb = current.rightGainDb,
            globalBands = current.globalBands,
            leftBands = current.leftBands,
            rightBands = current.rightBands,
        ).sanitized()
        if (matchIndex >= 0) existing[matchIndex] = preset else existing.add(0, preset)
        saveParametricEqPresets(existing)
        setParametricEqConfig(current.copy(activePresetId = preset.id, activePresetName = preset.name))
        return preset
    }

    fun selectParametricEqPreset(presetId: String) {
        val preset = parametricEqPresets.value.firstOrNull { it.id == presetId } ?: return
        val current = parametricEqConfig.value
        setParametricEqConfig(
            preset.toConfig(enabled = true).copy(
                graphicEqEnabled = current.graphicEqEnabled,
                graphicEqBands = current.graphicEqBands,
            ),
        )
    }

    fun deleteParametricEqPreset(presetId: String) {
        saveParametricEqPresets(parametricEqPresets.value.filterNot { it.id == presetId })
        if (parametricEqConfig.value.activePresetId == presetId) {
            setParametricEqConfig(parametricEqConfig.value.copy(activePresetId = null, activePresetName = null))
        }
    }

    fun resetParametricEqConfig() {
        setParametricEqConfig(
            ParametricEqConfig(
                enabled = parametricEqConfig.value.enabled,
                globalBands = ParametricEqBand.DEFAULTS,
                graphicEqEnabled = parametricEqConfig.value.graphicEqEnabled,
                graphicEqBands = parametricEqConfig.value.graphicEqBands,
            ),
        )
    }

    private fun saveParametricEqPresets(presets: List<ParametricEqPreset>) {
        val safe = presets.take(MAX_SAVED_PARAMETRIC_EQ_PRESETS).map(ParametricEqPreset::sanitized)
        parametricEqPresets.value = safe
        prefs.edit().putString(KEY_PARAMETRIC_EQ_PRESETS_JSON, ParametricEqPreset.encodeList(safe)).apply()
    }

    fun setReverbEnabled(value: Boolean) {
        reverbEnabled.value = value
        prefs.edit().putBoolean(KEY_REVERB_ENABLED, value).apply()
    }

    fun setReverbAmount(value: Int) {
        val safeValue = value.coerceIn(0, 100)
        reverbAmount.value = safeValue
        prefs.edit().putInt(KEY_REVERB_AMOUNT, safeValue).apply()
    }

    fun setLauncherIcon(value: LauncherIcon) {
        launcherIcon.value = value
        prefs.edit().putString(KEY_LAUNCHER_ICON, value.name).apply()
        if (this::appContext.isInitialized) LauncherIconManager.apply(appContext, value)
    }

    fun setFrostedQueueManager(value: Boolean) {
        frostedQueueManager.value = value
        prefs.edit().putBoolean(KEY_FROSTED_QUEUE_MANAGER, value).apply()
    }

    fun setPlayerDetailsMenuGlass(value: Boolean) {
        playerDetailsMenuGlass.value = value
        prefs.edit().putBoolean(KEY_PLAYER_DETAILS_MENU_GLASS, value).apply()
    }

    fun setQueueArtworkMode(value: QueueArtworkMode) {
        queueArtworkMode.value = value
        prefs.edit().putString(KEY_QUEUE_ARTWORK_MODE, value.name).apply()
    }

    fun setQueueManagerUsesOriginalMenuColors(value: Boolean) {
        queueManagerUsesOriginalMenuColors.value = value
        prefs.edit().putBoolean(KEY_QUEUE_MANAGER_ORIGINAL_MENU_COLORS, value).apply()
    }

    fun setFrostedPlayerDetails(value: Boolean) {
        frostedPlayerDetails.value = value
        prefs.edit().putBoolean(KEY_FROSTED_PLAYER_DETAILS, value).apply()
    }

    fun setPlayerPopupsUseArtworkColor(value: Boolean) {
        playerPopupsUseArtworkColor.value = value
        prefs.edit().putBoolean(KEY_PLAYER_POPUPS_ARTWORK_COLOR, value).apply()
    }

    fun setPlayerMenusUsePlayerBackgroundColor(value: Boolean) {
        playerMenusUsePlayerBackgroundColor.value = value
        prefs.edit().putBoolean(KEY_PLAYER_MENUS_PLAYER_BACKGROUND_COLOR, value).apply()
    }

    fun setHidePlayerPopupHandles(value: Boolean) {
        hidePlayerPopupHandles.value = value
        prefs.edit().putBoolean(KEY_PLAYER_POPUP_HANDLES_HIDDEN, value).apply()
    }

    fun setDetailsSheetArtworkBackdrop(value: Boolean) {
        detailsSheetArtworkBackdrop.value = value
        prefs.edit().putBoolean(KEY_DETAILS_SHEET_ARTWORK_BACKDROP, value).apply()
    }

    fun setTagEditorUsesPlayerDesign(value: Boolean) {
        tagEditorUsesPlayerDesign.value = value
        prefs.edit().putBoolean(KEY_TAG_EDITOR_ARTWORK_COLOR, value).apply()
    }

    fun setShowEmbeddedComment(value: Boolean) {
        showEmbeddedComment.value = value
        prefs.edit().putBoolean(KEY_SHOW_EMBEDDED_COMMENT, value).apply()
    }

    fun setQueueManagerEqualsIcon(value: Boolean) {
        queueManagerEqualsIcon.value = value
        prefs.edit().putBoolean(KEY_QUEUE_MANAGER_EQUALS_ICON, value).apply()
    }

    fun setRedesignedSavedQueueManager(value: Boolean) {
        redesignedSavedQueueManager.value = value
        prefs.edit().putBoolean(KEY_REDESIGNED_SAVED_QUEUE_MANAGER, value).apply()
    }

    fun setHideQueueManagerTitle(value: Boolean) {
        hideQueueManagerTitle.value = value
        prefs.edit().putBoolean(KEY_HIDE_QUEUE_MANAGER_TITLE, value).apply()
    }

    fun setHideSavedQueueHeading(value: Boolean) {
        hideSavedQueueHeading.value = value
        prefs.edit().putBoolean(KEY_HIDE_SAVED_QUEUE_HEADING, value).apply()
    }

    fun setHideSavedQueuesHeading(value: Boolean) {
        hideSavedQueuesHeading.value = value
        prefs.edit().putBoolean(KEY_HIDE_SAVED_QUEUES_HEADING, value).apply()
    }

    fun setHideQueueLabel(value: Boolean) {
        hideQueueLabel.value = value
        prefs.edit().putBoolean(KEY_HIDE_QUEUE_LABEL, value).apply()
    }

    fun setQueueHeadingMusicNoteIcon(value: Boolean) {
        queueHeadingMusicNoteIcon.value = value
        if (value) {
            queueHeadingItalicPlayQueue.value = false
            prefs.edit()
                .putBoolean(KEY_QUEUE_HEADING_MUSIC_NOTE_ICON, true)
                .putBoolean(KEY_QUEUE_HEADING_ITALIC_PLAY_QUEUE, false)
                .apply()
        } else {
            prefs.edit().putBoolean(KEY_QUEUE_HEADING_MUSIC_NOTE_ICON, false).apply()
        }
    }

    fun setQueueHeadingItalicPlayQueue(value: Boolean) {
        queueHeadingItalicPlayQueue.value = value
        if (value) {
            queueHeadingMusicNoteIcon.value = false
            prefs.edit()
                .putBoolean(KEY_QUEUE_HEADING_ITALIC_PLAY_QUEUE, true)
                .putBoolean(KEY_QUEUE_HEADING_MUSIC_NOTE_ICON, false)
                .apply()
        } else {
            prefs.edit().putBoolean(KEY_QUEUE_HEADING_ITALIC_PLAY_QUEUE, false).apply()
        }
    }

    fun setQueueClearTrashIcon(value: Boolean) {
        queueClearTrashIcon.value = value
        prefs.edit().putBoolean(KEY_QUEUE_CLEAR_TRASH_ICON, value).apply()
    }

    fun setQueueShowShuffleControl(value: Boolean) {
        queueShowShuffleControl.value = value
        prefs.edit().putBoolean(KEY_QUEUE_SHOW_SHUFFLE_CONTROL, value).apply()
    }

    fun setQueueShowRepeatControl(value: Boolean) {
        queueShowRepeatControl.value = value
        prefs.edit().putBoolean(KEY_QUEUE_SHOW_REPEAT_CONTROL, value).apply()
    }

    fun setQueueShowAutoMixControl(value: Boolean) {
        queueShowAutoMixControl.value = value
        prefs.edit().putBoolean(KEY_QUEUE_SHOW_AUTOMIX_CONTROL, value).apply()
    }

    fun setQueueShowAutoPlayControl(value: Boolean) {
        queueShowAutoPlayControl.value = value
        prefs.edit().putBoolean(KEY_QUEUE_SHOW_AUTOPLAY_CONTROL, value).apply()
    }

    fun setHideExplicitBadge(value: Boolean) {
        hideExplicitBadge.value = value
        prefs.edit().putBoolean(KEY_HIDE_EXPLICIT_BADGE, value).apply()
    }

    fun setHidePlaybackTuningTitle(value: Boolean) {
        hidePlaybackTuningTitle.value = value
        prefs.edit().putBoolean(KEY_HIDE_PLAYBACK_TUNING_TITLE, value).apply()
    }

    fun setPlaybackTuningThinSliders(value: Boolean) {
        playbackTuningThinSliders.value = value
        prefs.edit().putBoolean(KEY_PLAYBACK_TUNING_THIN_SLIDERS, value).apply()
    }

    fun setReduceAnimation(value: Boolean) {
        reduceAnimation.value = value
        if (value) highPerformanceMode.value = false
        val editor = prefs.edit().putBoolean(KEY_REDUCE_ANIMATION, value)
        if (value) editor.putBoolean(KEY_HIGH_PERFORMANCE_MODE, false)
        editor.apply()
    }

    fun setPlayerArtworkTransition(value: Boolean) {
        playerArtworkTransition.value = value
        prefs.edit().putBoolean(KEY_PLAYER_ARTWORK_TRANSITION, value).apply()
    }

    fun setAnimateFullScreenArtworkOnTrackChange(value: Boolean) {
        animateFullScreenArtworkOnTrackChange.value = value
        prefs.edit().putBoolean(KEY_ANIMATE_FULL_SCREEN_ARTWORK_ON_TRACK_CHANGE, value).apply()
    }

    fun setWalkmanPlayerStyle(value: Boolean) {
        if (value) {
            setNowPlayingSkin(NowPlayingSkin.WALKMAN)
        } else if (nowPlayingSkin.value == NowPlayingSkin.WALKMAN) {
            setNowPlayingSkin(NowPlayingSkin.STANDARD)
        }
    }

    fun setRetroPlayerMode(value: Boolean) {
        if (value) {
            setNowPlayingSkin(NowPlayingSkin.RETRO)
        } else if (nowPlayingSkin.value == NowPlayingSkin.RETRO) {
            setNowPlayingSkin(NowPlayingSkin.STANDARD)
        }
    }

    fun setNowPlayingSkin(value: NowPlayingSkin) {
        nowPlayingSkin.value = value
        val walkman = value == NowPlayingSkin.WALKMAN
        val retro = value == NowPlayingSkin.RETRO
        walkmanPlayerStyle.value = walkman
        retroPlayerMode.value = retro
        prefs.edit()
            .putString(KEY_NOW_PLAYING_SKIN, value.name)
            .putBoolean(KEY_WALKMAN_PLAYER_STYLE, walkman)
            .putBoolean(KEY_RETRO_PLAYER_MODE, retro)
            .apply()
    }

    fun setRetroPlayerBackground(value: RetroPlayerBackground) {
        retroPlayerBackground.value = value
        prefs.edit().putString(KEY_RETRO_PLAYER_BACKGROUND, value.name).apply()
    }

    fun setPillMotionStyle(value: PillMotionStyle) {
        pillMotionStyle.value = value
        prefs.edit().putString(KEY_PILL_MOTION_STYLE, value.name).apply()
    }

    fun setStopOnTaskRemoved(value: Boolean) {
        stopOnTaskRemoved.value = value
        prefs.edit().putBoolean(KEY_STOP_ON_TASK_REMOVED, value).apply()
    }

    fun setHideVolumeBar(value: Boolean) {
        hideVolumeBar.value = value
        prefs.edit().putBoolean(KEY_HIDE_VOLUME_BAR, value).apply()
    }

    fun setExpandFullScreenArtworkWhenVolumeBarHidden(value: Boolean) {
        expandFullScreenArtworkWhenVolumeBarHidden.value = value
        prefs.edit().putBoolean(KEY_EXPAND_FULLSCREEN_ARTWORK_WHEN_VOLUME_HIDDEN, value).apply()
    }

    fun setHideRadioPlaybackBar(value: Boolean) {
        hideRadioPlaybackBar.value = value
        prefs.edit().putBoolean(KEY_HIDE_RADIO_PLAYBACK_BAR, value).apply()
    }

    fun setHideRadioTopLabels(value: Boolean) {
        hideRadioTopLabels.value = value
        prefs.edit().putBoolean(KEY_HIDE_RADIO_TOP_LABELS, value).apply()
    }

    fun setPlayerSeekBarThicknessDp(value: Int) {
        val normalized = value.coerceIn(2, 14)
        playerSeekBarThicknessDp.value = normalized
        prefs.edit().putInt(KEY_PLAYER_SEEK_BAR_THICKNESS_DP, normalized).apply()
    }

    fun setPlayerVolumeBarThicknessDp(value: Int) {
        val normalized = value.coerceIn(2, 14)
        playerVolumeBarThicknessDp.value = normalized
        prefs.edit().putInt(KEY_PLAYER_VOLUME_BAR_THICKNESS_DP, normalized).apply()
    }

    fun setPlayerVolumeBarVerticalOffsetDp(value: Int) {
        val normalized = value.coerceIn(-96, 16)
        playerVolumeBarVerticalOffsetDp.value = normalized
        prefs.edit().putInt(KEY_PLAYER_VOLUME_BAR_VERTICAL_OFFSET_DP, normalized).apply()
    }

    fun setSwipeToPlayNext(value: Boolean) {
        swipeToPlayNext.value = value
        prefs.edit().putBoolean(KEY_SWIPE_TO_PLAY_NEXT, value).apply()
    }

    fun setDontRepeatSuggestions(value: Boolean) {
        dontRepeatSuggestions.value = value
        prefs.edit().putBoolean(KEY_DONT_REPEAT_SUGGESTIONS, value).apply()
    }

    fun setReduceDynamicBlur(value: Boolean) {
        reduceDynamicBlur.value = value
        prefs.edit().putBoolean(KEY_REDUCE_BLUR, value).apply()
    }

    fun setLiquidGlass(value: Boolean) {
        liquidGlass.value = value
        if (value) {
            liquidGlassLegacy.value = false
            liquidGlassApple.value = false
        }
        prefs.edit()
            .putBoolean(KEY_LIQUID_GLASS, value)
            .putBoolean(KEY_LIQUID_GLASS_LEGACY, if (value) false else liquidGlassLegacy.value)
            .putBoolean(KEY_LIQUID_GLASS_APPLE, if (value) false else liquidGlassApple.value)
            .apply()
    }

    fun setLegacyLiquidGlass(value: Boolean) {
        liquidGlassLegacy.value = value
        if (value) {
            liquidGlass.value = false
            liquidGlassApple.value = false
        }
        prefs.edit()
            .putBoolean(KEY_LIQUID_GLASS_LEGACY, value)
            .putBoolean(KEY_LIQUID_GLASS, if (value) false else liquidGlass.value)
            .putBoolean(KEY_LIQUID_GLASS_APPLE, if (value) false else liquidGlassApple.value)
            .apply()
    }

    fun setAppleLiquidGlass(value: Boolean) {
        liquidGlassApple.value = value
        if (value) {
            liquidGlass.value = false
            liquidGlassLegacy.value = false
            classicNavBar.value = false
        }
        prefs.edit()
            .putBoolean(KEY_LIQUID_GLASS_APPLE, value)
            .putBoolean(KEY_LIQUID_GLASS, if (value) false else liquidGlass.value)
            .putBoolean(KEY_LIQUID_GLASS_LEGACY, if (value) false else liquidGlassLegacy.value)
            .putBoolean(KEY_CLASSIC_NAV_BAR, if (value) false else classicNavBar.value)
            .apply()
    }

    fun setDlnaRendererEnabled(value: Boolean) {
        if (value && !dlnaRendererWarningAcknowledged.value) return
        dlnaRendererEnabled.value = value
        prefs.edit().putBoolean(KEY_DLNA_RENDERER_ENABLED, value).apply()
    }

    fun acknowledgeDlnaRendererWarning() {
        dlnaRendererWarningAcknowledged.value = true
        prefs.edit().putBoolean(KEY_DLNA_RENDERER_WARNING_ACKNOWLEDGED, true).apply()
    }

    fun setShowAnalogDigitalPeakMeter(value: Boolean) {
        showAnalogDigitalPeakMeter.value = value
        prefs.edit().putBoolean(KEY_ANALOG_DIGITAL_PEAK_METER, value).apply()
    }

    fun setShowSpectrumAnalyzer(value: Boolean) {
        showSpectrumAnalyzer.value = value
        prefs.edit().putBoolean(KEY_SPECTRUM_ANALYZER, value).apply()
    }

    fun setMilkDropVisualizerEnabled(value: Boolean) {
        milkDropVisualizerEnabled.value = value
        prefs.edit().putBoolean(KEY_MILKDROP_VISUALIZER, value).apply()
    }

    fun setClassicNavBar(value: Boolean) {
        classicNavBar.value = value
        if (value && liquidGlassApple.value) liquidGlassApple.value = false
        prefs.edit()
            .putBoolean(KEY_CLASSIC_NAV_BAR, value)
            .putBoolean(KEY_LIQUID_GLASS_APPLE, if (value) false else liquidGlassApple.value)
            .apply()
    }

    fun setSettingsHierarchicalNavigation(value: Boolean) {
        settingsHierarchicalNavigation.value = value
        prefs.edit().putBoolean(KEY_SETTINGS_HIERARCHICAL_NAVIGATION, value).apply()
    }

    fun setSettingsBitChordCategoryStyle(value: Boolean) {
        settingsBitChordCategoryStyle.value = value
        prefs.edit().putBoolean(KEY_SETTINGS_BITCHORD_CATEGORY_STYLE, value).apply()
    }

    fun setHideNavigationBarLabels(value: Boolean) {
        hideNavigationBarLabels.value = value
        prefs.edit().putBoolean(KEY_HIDE_NAVIGATION_BAR_LABELS, value).apply()
    }

    fun setMainNavigationTabsPopup(value: Boolean) {
        mainNavigationTabsPopup.value = value
        prefs.edit().putBoolean(KEY_MAIN_NAVIGATION_TABS_POPUP, value).apply()
    }

    fun setLucideTabIconEnabled(tabKey: String, enabled: Boolean) {
        val validKeys = allLucideTabIconKeys()
        if (tabKey !in validKeys) return
        val updated = lucideTabIcons.value.toMutableSet().apply {
            if (enabled) add(tabKey) else remove(tabKey)
        }
        lucideTabIcons.value = updated
        prefs.edit().putStringSet(KEY_LUCIDE_TAB_ICONS, updated).apply()
    }

    private fun allLucideTabIconKeys(): Set<String> = buildSet {
        MainNavigationTab.entries.forEach { add("main:${it.name}") }
        LocalLibraryTab.entries.forEach { add("library:${it.name}") }
    }

    private fun readLucideTabIcons(): Set<String> {
        val validKeys = allLucideTabIconKeys()
        val saved = prefs.getStringSet(KEY_LUCIDE_TAB_ICONS, null)
        if (saved != null) return saved.intersect(validKeys)
        // Migrate Tinque's former all-tabs switch into an explicit per-tab set.
        return if (prefs.getBoolean("use_lucide_tab_icons", false)) validKeys else emptySet()
    }

    /** Keeps at least one destination available for navigation. */
    fun setMainNavigationTabVisible(tab: MainNavigationTab, visible: Boolean) {
        // External-service setup is a contextual dialog, not a permanent
        // destination in the main navigation.
        if (tab == MainNavigationTab.SERVICES) return
        tab.localLibraryTabOrNull()?.let { localTab ->
            setLocalLibraryTabVisible(localTab, visible)
            return
        }
        val current = visibleMainNavigationTabs.value
        val updated = MainNavigationTabs.setVisible(current, tab, visible)
        if (updated == current) return
        visibleMainNavigationTabs.value = updated
        prefs.edit()
            .putStringSet(KEY_VISIBLE_MAIN_NAVIGATION_TABS, updated.map { it.name }.toSet())
            .putBoolean(KEY_MAIN_FOLDER_TAB_MIGRATED, true)
            .apply()
        if (startupTab.value !in effectiveMainNavigationTabs()) setStartupTab(MainNavigationTabs.fallback(
            startupTab.value.index, effectiveMainNavigationTabs(), mainNavigationTabOrder.value,
        ))
    }

    fun effectiveMainNavigationTabs(): Set<MainNavigationTab> {
        val localLinkedTabs = MainNavigationTab.entries.mapNotNull { tab ->
            tab.localLibraryTabOrNull()?.takeIf { it in visibleLocalLibraryTabs.value }?.let { tab }
        }.toSet()
        val localLinkedMainTabs = MainNavigationTab.entries.filter { it.localLibraryTabOrNull() != null }.toSet()
        return (visibleMainNavigationTabs.value - MainNavigationTab.SERVICES - localLinkedMainTabs) + localLinkedTabs
    }

    fun moveMainNavigationTab(tab: MainNavigationTab, offset: Int) {
        val updated = MainNavigationTabs.move(mainNavigationTabOrder.value, tab, offset)
        if (updated == mainNavigationTabOrder.value) return
        mainNavigationTabOrder.value = updated
        prefs.edit().putString(KEY_MAIN_NAVIGATION_TAB_ORDER, updated.joinToString(",") { it.name }).apply()
    }

    fun setStartupTab(tab: MainNavigationTab) {
        val visible = effectiveMainNavigationTabs()
        val normalized = tab.takeIf { it in visible } ?: MainNavigationTabs.fallback(
            tab.index, visible, mainNavigationTabOrder.value,
        )
        startupTab.value = normalized
        prefs.edit().putString(KEY_STARTUP_TAB, normalized.name).apply()
    }

    private fun readStartupTab(): MainNavigationTab {
        val saved = prefs.getString(KEY_STARTUP_TAB, MainNavigationTab.SONGS.name)
            ?.let { name -> MainNavigationTab.entries.firstOrNull { it.name == name } }
            ?: MainNavigationTab.SONGS
        val visible = effectiveMainNavigationTabs()
        return saved.takeIf { it in visible }
            ?: MainNavigationTabs.fallback(saved.index, visible, mainNavigationTabOrder.value)
    }

    private fun readVisibleLocalLibraryTabs(): Set<LocalLibraryTab> {
        var storedNames: Set<String>? = prefs.getStringSet(KEY_VISIBLE_LOCAL_LIBRARY_TABS, null)?.toSet()
        if (!prefs.getBoolean(KEY_ALBUM_ARTISTS_TAB_MIGRATED, false)) {
            // Album Artists was added after local-tab visibility had already
            // been persisted on existing installs. It should appear on upgrade
            // once, while a later explicit hide remains respected.
            val currentNames = storedNames.orEmpty()
            if (currentNames.isNotEmpty() && LocalLibraryTab.ALBUM_ARTISTS.name !in currentNames) {
                storedNames = currentNames + LocalLibraryTab.ALBUM_ARTISTS.name
                prefs.edit()
                    .putStringSet(KEY_VISIBLE_LOCAL_LIBRARY_TABS, storedNames)
                    .apply()
            }
            prefs.edit().putBoolean(KEY_ALBUM_ARTISTS_TAB_MIGRATED, true).apply()
        }
        if (!prefs.getBoolean(KEY_GENRES_TAB_MIGRATED, false)) {
            // Older releases kept Genres as a main-navigation preference while
            // the other metadata destinations were controlled by local-tab
            // visibility. Carry an existing opt-in across the new shared
            // setting so enabling Genres does not make the destination vanish.
            val genresWereEnabled = MainNavigationTab.GENRES.name in
                prefs.getStringSet(KEY_VISIBLE_MAIN_NAVIGATION_TABS, emptySet()).orEmpty()
            if (genresWereEnabled) {
                val currentNames = storedNames ?: LocalLibraryTab.entries
                    .filterNot { it in setOf(LocalLibraryTab.GENRES, LocalLibraryTab.COMPOSERS, LocalLibraryTab.YEARS, LocalLibraryTab.RECORD_LABELS) }
                    .map { it.name }
                    .toSet()
                storedNames = currentNames + LocalLibraryTab.GENRES.name
                prefs.edit().putStringSet(KEY_VISIBLE_LOCAL_LIBRARY_TABS, storedNames).apply()
            }
            prefs.edit().putBoolean(KEY_GENRES_TAB_MIGRATED, true).apply()
        }
        val stored = storedNames
            ?.mapNotNull { name -> LocalLibraryTab.entries.firstOrNull { it.name == name } }
            ?.toSet()
        return stored?.takeIf { it.isNotEmpty() }
            ?: LocalLibraryTab.entries.filterNot {
                it == LocalLibraryTab.GENRES || it == LocalLibraryTab.COMPOSERS ||
                    it == LocalLibraryTab.YEARS || it == LocalLibraryTab.RECORD_LABELS
            }.toSet()
    }

    private fun readLocalLibraryTabOrder(): List<LocalLibraryTab> {
        val stored = prefs.getString(KEY_LOCAL_LIBRARY_TAB_ORDER, null)
            ?.split(',')
            ?.mapNotNull { name -> LocalLibraryTab.entries.firstOrNull { it.name == name } }
            .orEmpty()
        return (stored + LocalLibraryTab.entries.filterNot { it in stored }).distinct()
    }

    private fun readVisibleLibraryCategories(): Set<LibraryCategory> {
        val storedNames = prefs.getStringSet(KEY_VISIBLE_LIBRARY_CATEGORIES, null)
        if (storedNames == null) {
            prefs.edit().putBoolean(KEY_LIBRARY_ARTISTS_CATEGORY_MIGRATED, true).apply()
            return LibraryCategory.entries.filterNot { it == LibraryCategory.REPLAY }.toSet()
        }
        var stored = storedNames
            .mapNotNull { name -> LibraryCategory.entries.firstOrNull { it.name == name } }
            .toSet()
        var changed = false
        if (!prefs.getBoolean(KEY_LIBRARY_ARTISTS_CATEGORY_MIGRATED, false)) {
            // Saved artist pages used to be mixed into YouTube Music's saved
            // collections. Give them their own Library destination on upgrade
            // so a star action has an obvious, dedicated place to land.
            stored = stored + LibraryCategory.ARTISTS
            prefs.edit().putBoolean(KEY_LIBRARY_ARTISTS_CATEGORY_MIGRATED, true).apply()
            changed = true
        }
        if (LibraryCategory.YOUTUBE_DOWNLOADS.name !in storedNames) {
            stored = stored + LibraryCategory.YOUTUBE_DOWNLOADS
            changed = true
        }
        if (changed) prefs.edit().putStringSet(KEY_VISIBLE_LIBRARY_CATEGORIES, stored.map { it.name }.toSet()).apply()
        return stored
    }

    private fun readLibraryCategoryOrder(): List<LibraryCategory> {
        val stored = prefs.getString(KEY_LIBRARY_CATEGORY_ORDER, null)
            ?.split(',')
            ?.mapNotNull { name -> LibraryCategory.entries.firstOrNull { it.name == name } }
            .orEmpty()
        return (stored + LibraryCategory.entries.filterNot { it in stored }).distinct()
    }

    private fun readPlaylistDetailActionOrder(): List<PlaylistDetailActionButton> {
        val stored = prefs.getString(KEY_PLAYLIST_DETAIL_ACTION_ORDER, null)
            ?.split(',')
            ?.mapNotNull { name -> PlaylistDetailActionButton.entries.firstOrNull { it.name == name } }
            .orEmpty()
        return (stored + DEFAULT_PLAYLIST_DETAIL_ACTION_ORDER.filterNot { it in stored }).distinct()
    }

    private fun readAlbumDetailActionOrder(): List<AlbumDetailActionButton> {
        val stored = prefs.getString(KEY_ALBUM_DETAIL_ACTION_ORDER, null)
            ?.split(',')
            ?.mapNotNull { name -> AlbumDetailActionButton.entries.firstOrNull { it.name == name } }
            .orEmpty()
        return (stored + DEFAULT_ALBUM_DETAIL_ACTION_ORDER.filterNot { it in stored }).distinct()
    }

    private fun readArtistDetailActionOrder(): List<ArtistDetailActionButton> {
        val stored = prefs.getString(KEY_ARTIST_DETAIL_ACTION_ORDER, null)
            ?.split(',')
            ?.mapNotNull { name -> ArtistDetailActionButton.entries.firstOrNull { it.name == name } }
            .orEmpty()
        return (stored + DEFAULT_ARTIST_DETAIL_ACTION_ORDER.filterNot { it in stored }).distinct()
    }

    fun setLibraryCategoryVisible(category: LibraryCategory, visible: Boolean) {
        val current = visibleLibraryCategories.value
        val updated = if (visible) current + category else current - category
        if (updated == current) return
        visibleLibraryCategories.value = updated
        prefs.edit().putStringSet(KEY_VISIBLE_LIBRARY_CATEGORIES, updated.map { it.name }.toSet()).apply()
    }

    fun moveLibraryCategory(category: LibraryCategory, offset: Int) {
        val current = libraryCategoryOrder.value
        val from = current.indexOf(category)
        if (from < 0 || offset !in -1..1) return
        val to = (from + offset).coerceIn(0, current.lastIndex)
        if (from == to) return
        val updated = current.toMutableList().apply { add(to, removeAt(from)) }
        libraryCategoryOrder.value = updated
        prefs.edit().putString(KEY_LIBRARY_CATEGORY_ORDER, updated.joinToString(",") { it.name }).apply()
    }

    fun movePlaylistDetailAction(action: PlaylistDetailActionButton, offset: Int) {
        val current = playlistDetailActionOrder.value
        val from = current.indexOf(action)
        if (from < 0 || offset !in -1..1) return
        val to = (from + offset).coerceIn(0, current.lastIndex)
        if (from == to) return
        val updated = current.toMutableList().apply { add(to, removeAt(from)) }
        playlistDetailActionOrder.value = updated
        prefs.edit().putString(KEY_PLAYLIST_DETAIL_ACTION_ORDER, updated.joinToString(",") { it.name }).apply()
    }

    fun moveAlbumDetailAction(action: AlbumDetailActionButton, offset: Int) {
        val current = albumDetailActionOrder.value
        val from = current.indexOf(action)
        if (from < 0 || offset !in -1..1) return
        val to = (from + offset).coerceIn(0, current.lastIndex)
        if (from == to) return
        val updated = current.toMutableList().apply { add(to, removeAt(from)) }
        albumDetailActionOrder.value = updated
        prefs.edit().putString(KEY_ALBUM_DETAIL_ACTION_ORDER, updated.joinToString(",") { it.name }).apply()
    }

    fun moveArtistDetailAction(action: ArtistDetailActionButton, offset: Int) {
        val current = artistDetailActionOrder.value
        val from = current.indexOf(action)
        if (from < 0 || offset !in -1..1) return
        val to = (from + offset).coerceIn(0, current.lastIndex)
        if (from == to) return
        val updated = current.toMutableList().apply { add(to, removeAt(from)) }
        artistDetailActionOrder.value = updated
        prefs.edit().putString(KEY_ARTIST_DETAIL_ACTION_ORDER, updated.joinToString(",") { it.name }).apply()
    }

    fun setShowStatusBar(value: Boolean) {
        showStatusBar.value = value
        prefs.edit().putBoolean(KEY_SHOW_STATUS_BAR, value).apply()
    }

    fun setHideStatusBarInLibraryPlaylists(value: Boolean) {
        hideStatusBarInLibraryPlaylists.value = value
        prefs.edit().putBoolean(KEY_HIDE_STATUS_BAR_IN_LIBRARY_PLAYLISTS, value).apply()
    }

    fun setShowPlayerStatusBar(value: Boolean) {
        showPlayerStatusBar.value = value
        prefs.edit().putBoolean(KEY_SHOW_PLAYER_STATUS_BAR, value).apply()
    }

    fun setShareNowPlayingScreenshot(value: Boolean) {
        shareNowPlayingScreenshot.value = value
        prefs.edit().putBoolean(KEY_SHARE_NOW_PLAYING_SCREENSHOT, value).apply()
    }

    fun setInstantStatusBarOnPlayerClose(value: Boolean) {
        instantStatusBarOnPlayerClose.value = value
        prefs.edit().putBoolean(KEY_INSTANT_STATUS_BAR_ON_PLAYER_CLOSE, value).apply()
    }

    fun setShowNavigationBar(value: Boolean) {
        showNavigationBar.value = value
        prefs.edit().putBoolean(KEY_SHOW_NAVIGATION_BAR, value).apply()
    }

    fun setMusicOnlyDeviceMode(value: Boolean) {
        musicOnlyDeviceMode.value = value
        prefs.edit().putBoolean(KEY_MUSIC_ONLY_DEVICE_MODE, value).apply()
    }

    fun setKeepScreenOn(value: Boolean) {
        keepScreenOn.value = value
        prefs.edit().putBoolean(KEY_KEEP_SCREEN_ON, value).apply()
    }

    fun setLockScreenPlayer(value: Boolean) {
        lockScreenPlayer.value = value
        prefs.edit().putBoolean(KEY_LOCK_SCREEN_PLAYER, value).apply()
    }

    fun setLockScreenWhenPaused(value: Boolean) {
        lockScreenWhenPaused.value = value
        prefs.edit().putBoolean(KEY_LOCK_SCREEN_WHEN_PAUSED, value).apply()
    }

    fun setLockScreenLargeClock(value: Boolean) {
        lockScreenLargeClock.value = value
        prefs.edit().putBoolean(KEY_LOCK_SCREEN_LARGE_CLOCK, value).apply()
    }

    fun setLockScreenAnimatedArtwork(value: Boolean) {
        lockScreenAnimatedArtwork.value = value
        prefs.edit().putBoolean(KEY_LOCK_SCREEN_ANIMATED_ARTWORK, value).apply()
    }

    fun setLockScreenTallArtwork(value: Boolean) {
        lockScreenTallArtwork.value = value
        prefs.edit().putBoolean(KEY_LOCK_SCREEN_TALL_ARTWORK, value).apply()
    }

    fun setLockScreenQuickActions(value: Boolean) {
        lockScreenQuickActions.value = value
        prefs.edit().putBoolean(KEY_LOCK_SCREEN_QUICK_ACTIONS, value).apply()
    }

    fun setLockScreenCameraAction(value: Boolean) {
        lockScreenCameraAction.value = value
        prefs.edit().putBoolean(KEY_LOCK_SCREEN_CAMERA_ACTION, value).apply()
    }

    fun setLockScreenAppleFlashlight(value: Boolean) {
        lockScreenAppleFlashlight.value = value
        prefs.edit().putBoolean(KEY_LOCK_SCREEN_APPLE_FLASHLIGHT, value).apply()
    }

    fun setKeepScreenOnDuringLyrics(value: Boolean) {
        keepScreenOnDuringLyrics.value = value
        prefs.edit().putBoolean(KEY_KEEP_SCREEN_ON_DURING_LYRICS, value).apply()
    }

    fun setScreenOrientationMode(value: ScreenOrientationMode) {
        screenOrientationMode.value = value
        prefs.edit().putString(KEY_SCREEN_ORIENTATION, value.name).apply()
    }

    fun setFavoriteUsesStar(value: Boolean) {
        favoriteUsesStar.value = value
        prefs.edit().putBoolean(KEY_FAVORITE_USES_STAR, value).apply()
    }

    fun setPlayerQuickActions(actions: List<PlayerQuickAction>) {
        // The list is bounded by the enum itself; keep every distinct entry in
        // the order selected by the user rather than imposing a UI count limit.
        val normalized = actions.distinct()
        playerQuickActions.value = normalized
        prefs.edit().putString(KEY_PLAYER_QUICK_ACTIONS, normalized.joinToString(",") { it.name }).apply()
        val showFavoriteBesideMenu = PlayerQuickAction.FAVORITE in normalized
        favoriteBesideTrackMenu.value = showFavoriteBesideMenu
        prefs.edit().putBoolean(KEY_FAVORITE_BESIDE_TRACK_MENU, showFavoriteBesideMenu).apply()
    }

    fun setHidePlayerQuickActionCircles(value: Boolean) {
        hidePlayerQuickActionCircles.value = value
        prefs.edit().putBoolean(KEY_HIDE_PLAYER_QUICK_ACTION_CIRCLES, value).apply()
    }

    fun setPlayerQuickActionScale(value: Float) {
        val safe = value.coerceIn(0.7f, 1.6f)
        playerQuickActionScale.value = safe
        prefs.edit().putFloat(KEY_PLAYER_QUICK_ACTION_SCALE, safe).apply()
    }

    fun setPlayerQuickActionLiquidGlass(value: Boolean) {
        playerQuickActionLiquidGlass.value = value
        prefs.edit().putBoolean(KEY_PLAYER_QUICK_ACTION_LIQUID_GLASS, value).apply()
    }

    fun setHidePlayerControlHighlightCircles(value: Boolean) {
        hidePlayerControlHighlightCircles.value = value
        prefs.edit().putBoolean(KEY_HIDE_PLAYER_CONTROL_HIGHLIGHT_CIRCLES, value).apply()
    }

    fun setExternalMediaControlEnabled(value: Boolean) {
        externalMediaControlEnabled.value = value
        prefs.edit().putBoolean(KEY_EXTERNAL_MEDIA_CONTROL_ENABLED, value).apply()
    }

    fun setSpotifyIntegrationEnabled(value: Boolean) {
        spotifyIntegrationEnabled.value = value
        prefs.edit().putBoolean(KEY_SPOTIFY_INTEGRATION_ENABLED, value).apply()
    }

    fun setDarPcmUpsamplingEnabled(value: Boolean) {
        darPcmUpsamplingEnabled.value = value
        if (value) {
            pioneerMsrEnabled.value = false
            dseeHxEnabled.value = false
        }
        prefs.edit()
            .putBoolean(KEY_DAR_PCM_UPSAMPLING_ENABLED, value)
            .putBoolean(KEY_PIONEER_MSR_ENABLED, if (value) false else pioneerMsrEnabled.value)
            .putBoolean(KEY_DSEE_HX_ENABLED, if (value) false else dseeHxEnabled.value)
            .apply()
    }

    fun setPioneerMsrEnabled(value: Boolean) {
        pioneerMsrEnabled.value = value
        if (value) {
            darPcmUpsamplingEnabled.value = false
            dseeHxEnabled.value = false
        }
        prefs.edit()
            .putBoolean(KEY_PIONEER_MSR_ENABLED, value)
            .putBoolean(KEY_DAR_PCM_UPSAMPLING_ENABLED, if (value) false else darPcmUpsamplingEnabled.value)
            .putBoolean(KEY_DSEE_HX_ENABLED, if (value) false else dseeHxEnabled.value)
            .apply()
    }

    fun setDseeHxEnabled(value: Boolean) {
        dseeHxEnabled.value = value
        if (value) {
            darPcmUpsamplingEnabled.value = false
            pioneerMsrEnabled.value = false
        }
        prefs.edit()
            .putBoolean(KEY_DSEE_HX_ENABLED, value)
            .putBoolean(KEY_DAR_PCM_UPSAMPLING_ENABLED, if (value) false else darPcmUpsamplingEnabled.value)
            .putBoolean(KEY_PIONEER_MSR_ENABLED, if (value) false else pioneerMsrEnabled.value)
            .apply()
    }

    fun setDsdPlaybackEnabled(value: Boolean) {
        dsdPlaybackEnabled.value = value
        prefs.edit().putBoolean(KEY_DSD_PLAYBACK_ENABLED, value).apply()
    }

    fun setFfmpegUnsupportedAudioTranscodeEnabled(value: Boolean) {
        ffmpegUnsupportedAudioTranscodeEnabled.value = value
        prefs.edit().putBoolean(KEY_FFMPEG_UNSUPPORTED_AUDIO_TRANSCODE_ENABLED, value).apply()
    }

    fun setInAppVideoPlaybackEnabled(value: Boolean) {
        inAppVideoPlaybackEnabled.value = value
        prefs.edit().putBoolean(KEY_IN_APP_VIDEO_PLAYBACK_ENABLED, value).apply()
    }

    fun setShowVideoAudioVersionButton(value: Boolean) {
        showVideoAudioVersionButton.value = value
        prefs.edit().putBoolean(KEY_SHOW_VIDEO_AUDIO_VERSION_BUTTON, value).apply()
    }

    fun setPlayerDetailsActionVisible(action: PlayerDetailsAction, visible: Boolean) {
        val hidden = hiddenPlayerDetailsActions.value.toMutableSet().apply {
            if (visible) remove(action) else add(action)
        }
        hiddenPlayerDetailsActions.value = hidden
        prefs.edit().apply {
            putStringSet(KEY_HIDDEN_PLAYER_DETAILS_ACTIONS, hidden.map { it.name }.toSet())
        }.apply()
    }

    fun setPlayerDetailsActionOrder(actions: List<PlayerDetailsAction>) {
        val normalized = (actions.distinct() + DEFAULT_PLAYER_DETAILS_ACTION_ORDER).distinct()
        playerDetailsActionOrder.value = normalized
        prefs.edit().putString(KEY_PLAYER_DETAILS_ACTION_ORDER, normalized.joinToString(",") { it.name }).apply()
    }

    fun movePlayerDetailsAction(action: PlayerDetailsAction, offset: Int) {
        val ordered = playerDetailsActionOrder.value.toMutableList()
        val from = ordered.indexOf(action)
        if (from < 0) return
        val to = (from + offset).coerceIn(0, ordered.lastIndex)
        if (from == to) return
        ordered.add(to, ordered.removeAt(from))
        setPlayerDetailsActionOrder(ordered)
    }

    private fun readHiddenPlayerDetailsActions(): Set<PlayerDetailsAction> {
        val saved = prefs.getStringSet(KEY_HIDDEN_PLAYER_DETAILS_ACTIONS, emptySet())
            .orEmpty()
            .mapNotNull { name -> PlayerDetailsAction.entries.firstOrNull { it.name == name } }
            .toSet()
        // Open Folder is available by default. Preserve only an explicit saved
        // visibility choice; an older migration must not hide it globally.
        return saved
    }

    private fun readPlayerDetailsActionOrder(): List<PlayerDetailsAction> {
        val savedOrder = prefs.getString(KEY_PLAYER_DETAILS_ACTION_ORDER, null)
            ?.split(",")
            ?.mapNotNull { name -> PlayerDetailsAction.entries.firstOrNull { it.name == name } }
            ?.distinct()
            .orEmpty()
        // Existing installs that only persisted the old untouched default get
        // the new bookmark position. Preserve every order the listener changed.
        val saved = if (savedOrder == LEGACY_DEFAULT_PLAYER_DETAILS_ACTION_ORDER) {
            emptyList()
        } else {
            savedOrder
        }
        val completed = (saved + DEFAULT_PLAYER_DETAILS_ACTION_ORDER).distinct().toMutableList()
        // Older saved orders predate Open Folder. Insert this new action at its
        // intended default position instead of appending it after every action.
        if (PlayerDetailsAction.OPEN_FOLDER !in saved) {
            completed.remove(PlayerDetailsAction.OPEN_FOLDER)
            val addToPlaylistIndex = completed.indexOf(PlayerDetailsAction.ADD_TO_PLAYLIST)
            completed.add(
                if (addToPlaylistIndex >= 0) addToPlaylistIndex else completed.size,
                PlayerDetailsAction.OPEN_FOLDER,
            )
        }
        // Older saved orders did not contain this action. Keep it directly
        // below Add to playlist, matching the default menu layout.
        if (PlayerDetailsAction.REGISTERED_PLAYLISTS !in saved) {
            completed.remove(PlayerDetailsAction.REGISTERED_PLAYLISTS)
            val addToPlaylistIndex = completed.indexOf(PlayerDetailsAction.ADD_TO_PLAYLIST)
            completed.add(
                if (addToPlaylistIndex >= 0) addToPlaylistIndex + 1 else completed.size,
                PlayerDetailsAction.REGISTERED_PLAYLISTS,
            )
        }
        if (PlayerDetailsAction.BOOKMARKS !in saved) {
            completed.remove(PlayerDetailsAction.BOOKMARKS)
            val registeredPlaylistIndex = completed.indexOf(PlayerDetailsAction.REGISTERED_PLAYLISTS)
            completed.add(
                if (registeredPlaylistIndex >= 0) registeredPlaylistIndex + 1 else completed.size,
                PlayerDetailsAction.BOOKMARKS,
            )
        }
        return completed
    }

    fun setAudioCutterEnabled(value: Boolean) {
        audioCutterEnabled.value = value
        prefs.edit().putBoolean(KEY_AUDIO_CUTTER_ENABLED, value).apply()
    }

    fun setVocalSeparationEnabled(value: Boolean) {
        vocalSeparationEnabled.value = value
        prefs.edit().putBoolean(KEY_VOCAL_SEPARATION_ENABLED, value).apply()
    }

    fun setArtworkBackdropBlurDp(value: Float) {
        val normalized = value.coerceIn(0f, MAX_PLAYER_ARTWORK_BLUR_DP)
        artworkBackdropBlurDp.value = normalized
        prefs.edit().putFloat(KEY_ARTWORK_BACKDROP_BLUR_DP, normalized).apply()
    }

    fun movePlayerQuickAction(action: PlayerQuickAction, offset: Int) {
        val ordered = playerQuickActions.value.toMutableList()
        val from = ordered.indexOf(action)
        if (from < 0) return
        val to = (from + offset).coerceIn(0, ordered.lastIndex)
        if (from == to) return
        ordered.add(to, ordered.removeAt(from))
        setPlayerQuickActions(ordered)
    }

    private fun readPlayerQuickActions(): List<PlayerQuickAction> {
        val savedActions = prefs.getString(KEY_PLAYER_QUICK_ACTIONS, null)
        val favoriteBesideMenu = prefs.getBoolean(
            KEY_FAVORITE_BESIDE_TRACK_MENU,
            savedActions == null,
        )
        return (savedActions
            ?.split(",")
            ?.mapNotNull { name -> PlayerQuickAction.entries.firstOrNull { it.name == name } }
            ?.distinct()
            .orEmpty() + if (favoriteBesideMenu) {
                listOf(PlayerQuickAction.FAVORITE)
            } else emptyList()).distinct()
    }

    fun setPersistentLocalArtwork(value: Boolean) {
        persistentLocalArtwork.value = value
        prefs.edit().putBoolean(KEY_PERSISTENT_LOCAL_ARTWORK, value).apply()
    }

    fun setRefreshPlaylistTagsOnPull(value: Boolean) {
        refreshPlaylistTagsOnPull.value = value
        prefs.edit().putBoolean(KEY_REFRESH_PLAYLIST_TAGS_ON_PULL, value).apply()
    }

    fun setPlaylistRefreshIndicatorStyle(value: PlaylistRefreshIndicatorStyle) {
        playlistRefreshIndicatorStyle.value = value
        prefs.edit().putString(KEY_PLAYLIST_REFRESH_INDICATOR_STYLE, value.name).apply()
    }

    fun setFolderArtworkFallbackMode(value: FolderArtworkFallbackMode) {
        folderArtworkFallbackMode.value = value
        prefs.edit().putInt(KEY_FOLDER_ARTWORK_FALLBACK_MODE, value.persistedValue).apply()
    }

    private fun readMainNavigationTabOrder(): List<MainNavigationTab> {
        val saved = prefs.getString(KEY_MAIN_NAVIGATION_TAB_ORDER, null)
            ?.split(",")
            ?.mapNotNull { name -> MainNavigationTab.entries.firstOrNull { it.name == name } }
            .orEmpty()
        val normalized = MainNavigationTabs.normalizeOrder(saved)
        if (!prefs.getBoolean(KEY_HOME_TAB_ORDER_MIGRATED, false)) {
            val homeFirst = if (MainNavigationTab.HOME in saved) {
                normalized
            } else {
                listOf(MainNavigationTab.HOME) + normalized.filterNot { it == MainNavigationTab.HOME }
            }
            prefs.edit()
                .putBoolean(KEY_HOME_TAB_ORDER_MIGRATED, true)
                .putString(KEY_MAIN_NAVIGATION_TAB_ORDER, homeFirst.joinToString(",") { it.name })
                .apply()
            return homeFirst
        }
        return normalized
    }

    private fun readVisibleMainNavigationTabs(): Set<MainNavigationTab> {
        val raw = prefs.getStringSet(KEY_VISIBLE_MAIN_NAVIGATION_TABS, null)
        val saved = raw.orEmpty()
            .mapNotNull { name -> MainNavigationTab.entries.firstOrNull { it.name == name } }
            .toSet()
        val migrateFolders = !prefs.getBoolean(KEY_MAIN_FOLDER_TAB_MIGRATED, false)
        val migrateRadio = !prefs.getBoolean(KEY_RADIO_TAB_MIGRATED, false)
        if (raw == null) {
            if (migrateFolders || migrateRadio) {
                prefs.edit()
                    .putBoolean(KEY_MAIN_FOLDER_TAB_MIGRATED, true)
                    .putBoolean(KEY_RADIO_TAB_MIGRATED, true)
                    .putStringSet(KEY_VISIBLE_MAIN_NAVIGATION_TABS, MainNavigationTabs.defaultVisibleTabs().map { it.name }.toSet())
                    .apply()
            }
            return MainNavigationTabs.defaultVisibleTabs()
        }
        val migrated = saved.toMutableSet().apply {
            if (migrateFolders) add(MainNavigationTab.FOLDERS)
            if (migrateRadio) add(MainNavigationTab.RADIO)
        }
        if (migrateFolders || migrateRadio) {
            prefs.edit()
                .putBoolean(KEY_MAIN_FOLDER_TAB_MIGRATED, true)
                .putBoolean(KEY_RADIO_TAB_MIGRATED, true)
                .putStringSet(KEY_VISIBLE_MAIN_NAVIGATION_TABS, migrated.map { it.name }.toSet())
                .apply()
        }
        return migrated.ifEmpty { MainNavigationTabs.defaultVisibleTabs() }
    }

    fun setHighPerformanceMode(value: Boolean) {
        highPerformanceMode.value = value
        if (value) {
            reduceAnimation.value = false
        }
        val editor = prefs.edit().putBoolean(KEY_HIGH_PERFORMANCE_MODE, value)
        if (value) {
            editor.putBoolean(KEY_REDUCE_ANIMATION, false)
        }
        editor.apply()
    }

    fun setPerformanceRefreshRate(value: Int) {
        val normalized = normalizePerformanceRefreshRate(value)
        performanceRefreshRate.value = normalized
        prefs.edit().putInt(KEY_PERFORMANCE_REFRESH_RATE, normalized).apply()
    }

    fun setLyricsBlur(value: Boolean) {
        lyricsBlur.value = value
        prefs.edit().putBoolean(KEY_LYRICS_BLUR, value).apply()
    }

    fun setLyricsBlurStrength(value: Float) {
        val normalized = value.coerceIn(0.25f, 2f)
        lyricsBlurStrength.value = normalized
        prefs.edit().putFloat(KEY_LYRICS_BLUR_STRENGTH, normalized).apply()
    }

    fun setPreferEmbeddedLocalLyrics(value: Boolean) {
        preferEmbeddedLocalLyrics.value = value
        prefs.edit().putBoolean(KEY_PREFER_EMBEDDED_LOCAL_LYRICS, value).apply()
    }

    fun setRemoveNeteaseLyricCredits(value: Boolean) {
        removeNeteaseLyricCredits.value = value
        prefs.edit().putBoolean(KEY_REMOVE_NETEASE_LYRIC_CREDITS, value).apply()
    }

    fun setKeepJapaneseNeteaseLyricLines(value: Boolean) {
        keepJapaneseNeteaseLyricLines.value = value
        prefs.edit().putBoolean(KEY_KEEP_JAPANESE_NETEASE_LYRIC_LINES, value).apply()
    }

    fun setRemoveNeteaseLeadingBraceCredits(value: Boolean) {
        removeNeteaseLeadingBraceCredits.value = value
        prefs.edit().putBoolean(KEY_REMOVE_NETEASE_LEADING_BRACE_CREDITS, value).apply()
    }

    fun setConvertNeteaseToJapaneseKanji(value: Boolean) {
        convertNeteaseToJapaneseKanji.value = value
        prefs.edit().putBoolean(KEY_CONVERT_NETEASE_TO_JAPANESE_KANJI, value).apply()
    }

    fun setRemoveQqMusicLyricMetadata(value: Boolean) {
        removeQqMusicLyricMetadata.value = value
        prefs.edit().putBoolean(KEY_REMOVE_QQ_MUSIC_LYRIC_METADATA, value).apply()
    }

    fun setRemoveQqMusicTimestampArtifacts(value: Boolean) {
        removeQqMusicTimestampArtifacts.value = value
        prefs.edit().putBoolean(KEY_REMOVE_QQ_MUSIC_TIMESTAMP_ARTIFACTS, value).apply()
    }

    fun setConvertFollowLyricsToJapaneseKanji(value: Boolean) {
        convertFollowLyricsToJapaneseKanji.value = value
        prefs.edit().putBoolean(KEY_CONVERT_FOLLOWLYRICS_TO_JAPANESE_KANJI, value).apply()
    }

    fun setConvertFollowLyricsSimplifiedToJapaneseKanji(value: Boolean) {
        convertFollowLyricsSimplifiedToJapaneseKanji.value = value
        prefs.edit().putBoolean(KEY_CONVERT_FOLLOWLYRICS_SIMPLIFIED_TO_JAPANESE_KANJI, value).apply()
    }

    fun setRemoveFollowLyricsCreditRows(value: Boolean) {
        removeFollowLyricsCreditRows.value = value
        prefs.edit().putBoolean(KEY_REMOVE_FOLLOWLYRICS_CREDIT_ROWS, value).apply()
    }

    fun setConvertKugouToJapaneseKanji(value: Boolean) {
        convertKugouToJapaneseKanji.value = value
        prefs.edit().putBoolean(KEY_CONVERT_KUGOU_TO_JAPANESE_KANJI, value).apply()
    }

    fun setRemoveKugouLyricMetadata(value: Boolean) {
        removeKugouLyricMetadata.value = value
        prefs.edit().putBoolean(KEY_REMOVE_KUGOU_LYRIC_METADATA, value).apply()
    }

    fun setRemoveKuwoTrailingTimestamp(value: Boolean) {
        removeKuwoTrailingTimestamp.value = value
        prefs.edit().putBoolean(KEY_REMOVE_KUWO_TRAILING_TIMESTAMP, value).apply()
    }

    fun setConvertLyricsTraditionalToJapaneseKanji(value: Boolean) {
        convertLyricsTraditionalToJapaneseKanji.value = value
        prefs.edit().putBoolean(KEY_CONVERT_LYRICS_TRADITIONAL_TO_JAPANESE_KANJI, value).apply()
    }

    fun setTranslateLyricsWithPlamo(value: Boolean) {
        translateLyricsWithPlamo.value = value
        prefs.edit().putBoolean(KEY_TRANSLATE_LYRICS_WITH_PLAMO, value).apply()
    }

    fun setHideLyricsTranslationProgress(value: Boolean) {
        hideLyricsTranslationProgress.value = value
        prefs.edit().putBoolean(KEY_HIDE_LYRICS_TRANSLATION_PROGRESS, value).apply()
    }

    fun setShowLyricsCloseButton(value: Boolean) {
        showLyricsCloseButton.value = value
        prefs.edit().putBoolean(KEY_SHOW_LYRICS_CLOSE_BUTTON, value).apply()
    }

    fun setHideLyricsStatusText(value: Boolean) {
        hideLyricsStatusText.value = value
        prefs.edit().putBoolean(KEY_HIDE_LYRICS_STATUS_TEXT, value).apply()
    }

    fun setHideLyricsSavedMessage(value: Boolean) {
        hideLyricsSavedMessage.value = value
        prefs.edit().putBoolean(KEY_HIDE_LYRICS_SAVED_MESSAGE, value).apply()
    }

    fun setHideLyricsUnavailableLabel(value: Boolean) {
        hideLyricsUnavailableLabel.value = value
        prefs.edit().putBoolean(KEY_HIDE_LYRICS_UNAVAILABLE_LABEL, value).apply()
    }

    fun setHideLyricsGapNote(value: Boolean) {
        hideLyricsGapNote.value = value
        prefs.edit().putBoolean(KEY_HIDE_LYRICS_GAP_NOTE, value).apply()
    }

    fun setShowLyricsPreviousControl(value: Boolean) {
        showLyricsPreviousControl.value = value
        prefs.edit().putBoolean(KEY_SHOW_LYRICS_PREVIOUS_CONTROL, value).apply()
    }

    fun setShowLyricsPlayPauseControl(value: Boolean) {
        showLyricsPlayPauseControl.value = value
        prefs.edit().putBoolean(KEY_SHOW_LYRICS_PLAY_PAUSE_CONTROL, value).apply()
    }

    fun setShowLyricsNextControl(value: Boolean) {
        showLyricsNextControl.value = value
        prefs.edit().putBoolean(KEY_SHOW_LYRICS_NEXT_CONTROL, value).apply()
    }

    fun setLyricsTransportControlSize(value: Float) {
        val normalized = value.coerceIn(14f, MAX_LYRICS_TRANSPORT_CONTROL_SIZE)
        lyricsTransportControlSize.value = normalized
        prefs.edit().putFloat(KEY_LYRICS_TRANSPORT_CONTROL_SIZE, normalized).apply()
    }

    fun setLyricsTransportControlsCentered(value: Boolean) {
        lyricsTransportControlsCentered.value = value
        prefs.edit().putBoolean(KEY_LYRICS_TRANSPORT_CONTROLS_CENTERED, value).apply()
    }

    fun setLyricsFontScale(value: Float) {
        val normalized = value.coerceIn(0.6f, 1.6f)
        lyricsFontScale.value = normalized
        prefs.edit().putFloat(KEY_LYRICS_FONT_SCALE, normalized).apply()
    }

    fun setLyricsTextAlignment(value: LyricsTextAlignment) {
        lyricsTextAlignment.value = value
        prefs.edit().putString(KEY_LYRICS_TEXT_ALIGNMENT, value.name).apply()
    }

    fun setArtworkTapAction(value: ArtworkTapAction) {
        artworkTapAction.value = value
        prefs.edit().putString(KEY_ARTWORK_TAP_ACTION, value.name).apply()
    }

    fun setLyricsSyncFiveSecondSeek(value: Boolean) {
        lyricsSyncFiveSecondSeek.value = value
        prefs.edit().putBoolean(KEY_LYRICS_SYNC_FIVE_SECOND_SEEK, value).apply()
    }

    fun setLyricsReplaceArtworkOnly(value: Boolean) {
        lyricsReplaceArtworkOnly.value = value
        prefs.edit().putBoolean(KEY_LYRICS_REPLACE_ARTWORK_ONLY, value).apply()
    }

    fun setHidePlayerHeaderDuringLyrics(value: Boolean) {
        hidePlayerHeaderDuringLyrics.value = value
        prefs.edit().putBoolean(KEY_HIDE_PLAYER_HEADER_DURING_LYRICS, value).apply()
    }

    fun setShowPlayerLyricsStrip(value: Boolean) {
        showPlayerLyricsStrip.value = value
        prefs.edit().putBoolean(KEY_SHOW_PLAYER_LYRICS_STRIP, value).apply()
    }

    fun setHidePlayerLyricsStripChevron(value: Boolean) {
        hidePlayerLyricsStripChevron.value = value
        prefs.edit().putBoolean(KEY_HIDE_PLAYER_LYRICS_STRIP_CHEVRON, value).apply()
    }

    fun setOfflineMode(value: Boolean) {
        val wasOffline = offlineMode.value
        offlineMode.value = value
        prefs.edit().putBoolean(KEY_OFFLINE_MODE, value).apply()
        if (!wasOffline && value) Http.cancelAllNetworkRequests()
        if (value) com.music.bitchord.radio.RadioPlaybackSession.clear()
        if (!value && youtubeMusicEnabled.value) YoutubeStreamBootstrap.initializeIfAllowed(appContext)
    }

    /** Saves proxy settings atomically and applies them to subsequent requests. */
    fun setProxyConfig(config: ProxyConfig): Boolean {
        if (!this::prefs.isInitialized || !this::authStore.isInitialized) return false
        val normalized = config.normalized()
        if (normalized.enabled && normalized.validationError(requireConfigured = true) != null) return false
        val previous = proxyConfig
        if (normalized.password != proxyPassword.value &&
            !authStore.setProtectedValueStrict(KEY_PROXY_PASSWORD, normalized.password) &&
            normalized.password.isNotEmpty()
        ) return false
        proxyEnabled.value = normalized.enabled
        proxyProtocol.value = normalized.protocol
        proxyHost.value = normalized.host
        proxyPort.value = normalized.port
        proxyUsername.value = normalized.username
        proxyPassword.value = normalized.password
        prefs.edit()
            .putBoolean(KEY_PROXY_ENABLED, normalized.enabled)
            .putString(KEY_PROXY_PROTOCOL, normalized.protocol.name)
            .putString(KEY_PROXY_HOST, normalized.host)
            .putInt(KEY_PROXY_PORT, normalized.port)
            .putString(KEY_PROXY_USERNAME, normalized.username)
            .apply()
        ProxyRouter.setGlobal(normalized)
        if (previous != normalized) Http.evictConnections()
        return true
    }

    /** Applies DoH routing for subsequent requests and keeps the endpoint local to this device. */
    fun setSecureDns(mode: SecureDnsMode, customUrl: String = secureDnsCustomUrl.value): Boolean {
        if (!this::prefs.isInitialized) return false
        val normalizedUrl = if (mode == SecureDnsMode.CUSTOM) {
            SecureDns.normalizeCustomUrl(customUrl) ?: return false
        } else {
            customUrl.trim()
        }
        secureDnsMode.value = mode
        secureDnsCustomUrl.value = normalizedUrl
        prefs.edit()
            .putString(KEY_SECURE_DNS_MODE, mode.name)
            .putString(KEY_SECURE_DNS_CUSTOM_URL, normalizedUrl)
            .apply()
        SecureDns.configure(mode, normalizedUrl)
        return true
    }

    fun setSecureDnsMode(mode: SecureDnsMode): Boolean = setSecureDns(mode)

    fun setRadioAreaId(value: String) {
        if (!value.matches(Regex("JP\\d{1,2}"))) return
        radioAreaId.value = value
        prefs.edit().putString(KEY_RADIO_AREA_ID, value).apply()
    }

    fun setRadioService(value: RadioService) {
        radioService.value = value
        prefs.edit().putString(KEY_RADIO_SERVICE, value.key).apply()
    }

    fun setYoutubeMusicEnabled(value: Boolean) {
        val wasEnabled = youtubeMusicEnabled.value
        youtubeMusicEnabled.value = value
        prefs.edit().putBoolean(KEY_YOUTUBE_MUSIC_ENABLED, value).apply()
        if (wasEnabled && !value) Http.cancelYoutubeMusicRequests()
        if (value && !offlineMode.value) YoutubeStreamBootstrap.initializeIfAllowed(appContext)
    }

    fun setYoutubeMusicSearchDefault(value: Boolean) {
        youtubeMusicSearchDefault.value = value
        prefs.edit().putBoolean(KEY_YOUTUBE_MUSIC_SEARCH_DEFAULT, value).apply()
    }

    fun setIncludeYoutubeMusicVideosInSearch(value: Boolean) {
        includeYoutubeMusicVideosInSearch.value = value
        prefs.edit().putBoolean(KEY_INCLUDE_YOUTUBE_MUSIC_VIDEOS_IN_SEARCH, value).apply()
    }

    fun setSponsorBlockEnabled(value: Boolean) {
        sponsorBlockEnabled.value = value
        prefs.edit().putBoolean(KEY_SPONSOR_BLOCK_ENABLED, value).apply()
    }

    fun setSponsorBlockSeekbarColors(value: Boolean) {
        sponsorBlockSeekbarColors.value = value
        prefs.edit().putBoolean(KEY_SPONSOR_BLOCK_SEEKBAR_COLORS, value).apply()
    }

    fun setSponsorBlockCategories(value: Set<String>) {
        val normalized = value.filterTo(linkedSetOf()) { it in SponsorBlockCategory.apiValues }
        sponsorBlockCategories.value = normalized
        prefs.edit().putStringSet(KEY_SPONSOR_BLOCK_CATEGORIES, normalized.toMutableSet()).apply()
    }

    fun setHideLosslessLabel(value: Boolean) {
        hideLosslessLabel.value = value
        prefs.edit().putBoolean(KEY_HIDE_LOSSLESS_LABEL, value).apply()
    }

    fun setShowTrackDurationInsteadOfRemaining(value: Boolean) {
        showTrackDurationInsteadOfRemaining.value = value
        prefs.edit().putBoolean(KEY_SHOW_TRACK_DURATION_INSTEAD_OF_REMAINING, value).apply()
    }

    fun setPopupExternalAudioPlayer(value: Boolean) {
        popupExternalAudioPlayer.value = value
        prefs.edit().putBoolean(KEY_POPUP_EXTERNAL_AUDIO_PLAYER, value).apply()
    }

    fun setReplayGainEnabled(value: Boolean) {
        replayGainEnabled.value = value
        prefs.edit().putBoolean(KEY_REPLAYGAIN_ENABLED, value).apply()
    }

    fun setEbuR128Enabled(value: Boolean) {
        ebuR128Enabled.value = value
        prefs.edit().putBoolean(KEY_EBU_R128_ENABLED, value).apply()
    }

    fun setEbuR128TargetLufs(value: Float) {
        val normalized = value.takeIf(Float::isFinite)?.coerceIn(-23f, -9f) ?: -14f
        ebuR128TargetLufs.value = normalized
        prefs.edit().putFloat(KEY_EBU_R128_TARGET_LUFS, normalized).apply()
    }

    fun setConvolutionEqEnabled(value: Boolean) {
        val enabled = value && convolutionEqImpulseName.value.isNotBlank()
        convolutionEqEnabled.value = enabled
        prefs.edit().putBoolean(KEY_CONVOLUTION_EQ_ENABLED, enabled).apply()
    }

    fun setConvolutionEqImpulseName(value: String) {
        val safeName = value.trim().take(120)
        convolutionEqImpulseName.value = safeName
        if (safeName.isBlank()) convolutionEqEnabled.value = false
        prefs.edit()
            .putString(KEY_CONVOLUTION_EQ_IMPULSE_NAME, safeName)
            .putBoolean(KEY_CONVOLUTION_EQ_ENABLED, convolutionEqEnabled.value)
            .apply()
    }

    fun setReplayGainAlbumMode(value: Boolean) {
        replayGainAlbumMode.value = value
        prefs.edit().putBoolean(KEY_REPLAYGAIN_ALBUM_MODE, value).apply()
    }

    fun setReplayGainLevelingMode(value: ReplayGainLevelingMode) {
        replayGainLevelingMode.value = value
        prefs.edit().putString(KEY_REPLAYGAIN_LEVELING_MODE, value.name).apply()
    }

    fun setReplayGainPreampDb(value: Float) {
        val normalized = value.coerceIn(-12f, 12f)
        replayGainPreampDb.value = normalized
        prefs.edit().putFloat(KEY_REPLAYGAIN_PREAMP_DB, normalized).apply()
    }

    fun setReplayGainPreventClipping(value: Boolean) {
        replayGainPreventClipping.value = value
        prefs.edit().putBoolean(KEY_REPLAYGAIN_PREVENT_CLIPPING, value).apply()
    }

    fun setVolumeBoostEnabled(value: Boolean) {
        volumeBoostEnabled.value = value
        prefs.edit().putBoolean(KEY_VOLUME_BOOST_ENABLED, value).apply()
    }

    fun setVolumeBoostDb(value: Float) {
        val normalized = value.coerceIn(0f, 12f)
        volumeBoostDb.value = normalized
        prefs.edit().putFloat(KEY_VOLUME_BOOST_DB, normalized).apply()
    }

    fun setWidgetOpacity(value: Float) {
        val normalized = value.coerceIn(0f, 100f)
        widgetOpacity.value = normalized
        prefs.edit()
            .putFloat(KEY_WIDGET_OPACITY, normalized)
            .putFloat(KEY_PILL_WIDGET_OPACITY, normalized)
            .apply()
        if (this::appContext.isInitialized) {
            com.music.bitchord.widget.WidgetOpacity.refreshAll(appContext)
        }
    }

    fun setWidgetBackgroundOpacity(value: Float) {
        val normalized = value.coerceIn(0f, 100f)
        widgetBackgroundOpacity.value = normalized
        prefs.edit().putFloat(KEY_WIDGET_BACKGROUND_OPACITY, normalized).apply()
        if (this::appContext.isInitialized) {
            com.music.bitchord.widget.WidgetOpacity.refreshAll(appContext)
        }
    }

    @Deprecated("Use setWidgetOpacity")
    fun setPillWidgetOpacity(value: Float) = setWidgetOpacity(value)

    fun setLoudnessNormalization(value: Boolean) {
        loudnessNormalization.value = value
        prefs.edit().putBoolean(KEY_LOUDNESS_NORMALIZATION, value).apply()
    }

    fun setLoudnessOffOnSpeaker(value: Boolean) {
        loudnessOffOnSpeaker.value = value
        prefs.edit().putBoolean(KEY_LOUDNESS_OFF_ON_SPEAKER, value).apply()
    }

    fun setFavoriteBesideTrackMenu(value: Boolean) {
        favoriteBesideTrackMenu.value = value
        prefs.edit().putBoolean(KEY_FAVORITE_BESIDE_TRACK_MENU, value).apply()
        val actions = playerQuickActions.value.toMutableList()
        if (value && PlayerQuickAction.FAVORITE !in actions) actions += PlayerQuickAction.FAVORITE
        if (!value) actions.remove(PlayerQuickAction.FAVORITE)
        playerQuickActions.value = actions
        prefs.edit().putString(KEY_PLAYER_QUICK_ACTIONS, actions.joinToString(",") { it.name }).apply()
    }

    fun setPreventPlayAtZeroVolume(value: Boolean) {
        preventPlayAtZeroVolume.value = value
        prefs.edit().putBoolean(KEY_PREVENT_PLAY_AT_ZERO_VOLUME, value).apply()
    }

    fun setPausePlaybackAtZeroVolume(value: Boolean) {
        pausePlaybackAtZeroVolume.value = value
        prefs.edit().putBoolean(KEY_PAUSE_PLAYBACK_AT_ZERO_VOLUME, value).apply()
    }

    fun setPauseOnOutputDeviceChange(value: Boolean) {
        pauseOnOutputDeviceChange.value = value
        prefs.edit().putBoolean(KEY_PAUSE_ON_OUTPUT_DEVICE_CHANGE, value).apply()
    }

    fun setAudioFocusLevel(value: Int) {
        val normalized = value.coerceIn(0, 4)
        audioFocusLevel.value = normalized
        prefs.edit().putInt(KEY_AUDIO_FOCUS_LEVEL, normalized).apply()
    }

    fun setUseLibraryIconForPlaylistControl(value: Boolean) {
        useLibraryIconForPlaylistControl.value = value
        prefs.edit().putBoolean(KEY_LIBRARY_ICON_FOR_PLAYLIST_CONTROL, value).apply()
    }

    fun movePlayerControl(control: PlayerControl, offset: Int) {
        val updated = PlayerControlOrdering.move(playerControlOrder.value, control, offset)
        if (updated == playerControlOrder.value) return
        playerControlOrder.value = updated
        prefs.edit().putString(KEY_PLAYER_CONTROL_ORDER, updated.joinToString(",") { it.name }).apply()
    }

    private fun readPlayerControlOrder(): List<PlayerControl> {
        val saved = prefs.getString(KEY_PLAYER_CONTROL_ORDER, null)
            ?.split(",")
            ?.mapNotNull { name -> PlayerControl.entries.firstOrNull { it.name == name } }
            .orEmpty()
        return PlayerControlOrdering.normalize(saved)
    }

    fun setHidePlayerArtist(value: Boolean) {
        hidePlayerArtist.value = value
        prefs.edit().putBoolean(KEY_HIDE_PLAYER_ARTIST, value).apply()
    }

    fun setHideUnknownPlayerArtist(value: Boolean) {
        hideUnknownPlayerArtist.value = value
        prefs.edit().putBoolean(KEY_HIDE_UNKNOWN_PLAYER_ARTIST, value).apply()
    }

    fun setHideUnknownMiniPlayerArtist(value: Boolean) {
        hideUnknownMiniPlayerArtist.value = value
        prefs.edit().putBoolean(KEY_HIDE_UNKNOWN_MINI_PLAYER_ARTIST, value).apply()
    }

    fun setHideUnknownPlaylistArtist(value: Boolean) {
        hideUnknownPlaylistArtist.value = value
        prefs.edit().putBoolean(KEY_HIDE_UNKNOWN_PLAYLIST_ARTIST, value).apply()
    }

    fun setCenterPlayerTrackInfo(value: Boolean) {
        centerPlayerTrackInfo.value = value
        prefs.edit().putBoolean(KEY_CENTER_PLAYER_TRACK_INFO, value).apply()
    }

    fun setPlayerDetailsVerticalMenu(value: Boolean) {
        playerDetailsVerticalMenu.value = value
        prefs.edit().putBoolean(KEY_PLAYER_DETAILS_VERTICAL_MENU, value).apply()
    }

    fun setPreloadAlbumArtOnStartup(value: Boolean) {
        if (value) setPersistentLocalArtwork(true)
        preloadAlbumArtOnStartup.value = value
        prefs.edit().putBoolean(KEY_PRELOAD_ALBUM_ART_ON_STARTUP, value).apply()
    }

    fun setPlayerControlVisible(control: PlayerControl, visible: Boolean) {
        val updated = visiblePlayerControls.value.toMutableSet().apply {
            if (visible) add(control) else remove(control)
        }
        if (updated.isEmpty()) return
        visiblePlayerControls.value = updated
        prefs.edit()
            .putStringSet(KEY_VISIBLE_PLAYER_CONTROLS, updated.mapTo(mutableSetOf()) { it.name })
            .apply {
                if (control == PlayerControl.OUTPUT) putBoolean(KEY_PLAYER_OUTPUT_CONTROL_CONFIGURED, true)
            }
            .apply()
    }

    fun setAppleMusicLyricsButtonStyle(value: Boolean) {
        appleMusicLyricsButtonStyle.value = value
        prefs.edit().putBoolean(KEY_APPLE_MUSIC_LYRICS_BUTTON_STYLE, value).apply()
    }

    fun setAppleMusicChromecastButtonStyle(value: Boolean) {
        appleMusicChromecastButtonStyle.value = value
        prefs.edit().putBoolean(KEY_APPLE_MUSIC_CHROMECAST_BUTTON_STYLE, value).apply()
    }

    fun setAppleMusicOutputDeviceButtonStyle(value: Boolean) {
        appleMusicOutputDeviceButtonStyle.value = value
        prefs.edit().putBoolean(KEY_APPLE_MUSIC_OUTPUT_DEVICE_BUTTON_STYLE, value).apply()
    }

    fun setAppleMusicQueueButtonStyle(value: Boolean) {
        appleMusicQueueButtonStyle.value = value
        prefs.edit().putBoolean(KEY_APPLE_MUSIC_QUEUE_BUTTON_STYLE, value).apply()
    }

    fun setAppleMusicStyleMenus(value: Boolean) {
        appleMusicStyleMenus.value = value
        prefs.edit().putBoolean(KEY_APPLE_MUSIC_STYLE_MENUS, value).apply()
    }

    private fun readVisiblePlayerControls(): Set<PlayerControl> {
        val saved = prefs.getStringSet(KEY_VISIBLE_PLAYER_CONTROLS, null)
            ?.mapNotNullTo(mutableSetOf()) { name -> PlayerControl.entries.firstOrNull { it.name == name } }
        if (saved == null || saved.isEmpty()) return DEFAULT_PLAYER_CONTROLS
        // Keep the output-device button hidden on upgraded installs unless the
        // listener explicitly changed its visibility after the control shipped.
        if (!prefs.getBoolean(KEY_PLAYER_OUTPUT_CONTROL_CONFIGURED, false)) {
            saved -= PlayerControl.OUTPUT
        }
        return saved.ifEmpty { DEFAULT_PLAYER_CONTROLS }
    }

    fun setSyncedLyrics(value: Boolean) {
        syncedLyrics.value = value
        prefs.edit().putBoolean(KEY_SYNCED_LYRICS, value).apply()
    }

    fun setAutoSelectSyncedLyricsSearchResult(value: Boolean) {
        autoSelectSyncedLyricsSearchResult.value = value
        prefs.edit().putBoolean(KEY_AUTO_SELECT_SYNCED_LYRICS_SEARCH_RESULT, value).apply()
    }

    fun setShowLyricsSourceSwitcher(value: Boolean) {
        showLyricsSourceSwitcher.value = value
        prefs.edit().putBoolean(KEY_SHOW_LYRICS_SOURCE_SWITCHER, value).apply()
    }

    fun setLyricsGlobeOpensSearch(value: Boolean) {
        lyricsGlobeOpensSearch.value = value
        prefs.edit().putBoolean(KEY_LYRICS_GLOBE_OPENS_SEARCH, value).apply()
    }

    fun setLyricsGlobeAutoSearch(value: Boolean) {
        lyricsGlobeAutoSearch.value = value
        prefs.edit().putBoolean(KEY_LYRICS_GLOBE_AUTO_SEARCH, value).apply()
    }

    fun setLyricsEditorUsesPlayerDesign(value: Boolean) {
        lyricsEditorUsesPlayerDesign.value = value
        prefs.edit().putBoolean(KEY_LYRICS_EDITOR_ARTWORK_COLOR, value).apply()
    }

    fun setShowLyricsFurigana(value: Boolean) {
        showLyricsFurigana.value = value
        prefs.edit().putBoolean(KEY_SHOW_LYRICS_FURIGANA, value).apply()
    }

    fun setSmoothCharacterLyrics(value: Boolean) {
        smoothCharacterLyrics.value = value
        prefs.edit().putBoolean(KEY_SMOOTH_CHARACTER_LYRICS, value).apply()
    }

    fun setAutoFitOneLineLyrics(value: Boolean) {
        autoFitOneLineLyrics.value = value
        prefs.edit().putBoolean(KEY_AUTO_FIT_ONE_LINE_LYRICS, value).apply()
    }

    fun setCompactLyricsSearchSources(value: Boolean) {
        compactLyricsSearchSources.value = value
        prefs.edit().putBoolean(KEY_COMPACT_LYRICS_SEARCH_SOURCES, value).apply()
    }

    fun setLyricsSources(value: Set<LyricsSource>) {
        lyricsSources.value = value
        prefs.edit().putString(KEY_LYRICS_SOURCES, value.joinToString(",") { it.id }).apply()
    }

    fun setCtcCharacterSearchEnabled(value: Boolean) {
        ctcCharacterSearchEnabled.value = value
        prefs.edit().putBoolean(KEY_CTC_CHARACTER_SEARCH_ENABLED, value).apply()
    }

    /** Stores an optional provider key encrypted; failure never falls back to plain preferences. */
    fun setPaxSenixApiKey(value: String): Boolean {
        val normalized = com.music.bitchord.data.lyrics.normalizePaxSenixApiKey(value)
        if (!authStore.setProtectedValueStrict(KEY_PAXSENIX_API_KEY, normalized)) return false
        paxSenixApiKey.value = normalized
        com.music.bitchord.data.lyrics.PaxSenix.setApiKey(normalized)
        return true
    }

    /**
     * Stored as a joined list of IDs rather than a string set: an ID that
     * no longer exists — a source dropped or deleted from the repo — falls out
     * quietly, and the default when nothing has been saved is "all of them".
     */
    private fun readLyricsSources(allSources: List<LyricsSource>): Set<LyricsSource> {
        val stored = prefs.getString(KEY_LYRICS_SOURCES, null)
        if (stored == null) {
            prefs.edit()
                .putBoolean(KEY_NETEASE_LYRICS_SOURCE_MIGRATED, true)
                .putBoolean(KEY_PETIT_LYRICS_SOURCE_MIGRATED, true)
                .putBoolean(KEY_QQ_MUSIC_LYRICS_SOURCE_MIGRATED, true)
                .putBoolean(KEY_KUGECI_FOLLOWLYRICS_SOURCE_MIGRATED, true)
                .putBoolean(KEY_JOYSOUND_LYRICS_SOURCE_MIGRATED, true)
                .putBoolean(KEY_HEURISTIC_CHARACTER_SYNC_SOURCE_MIGRATED, true)
                .putBoolean(KEY_LIRIQO_LYRICS_SOURCES_MIGRATED, true)
                .putBoolean(KEY_LIRIQO_APPLE_MIGU_DEFAULTS_MIGRATED, true)
                .apply()
            return allSources.toSet()
        }
        val ids = stored.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toMutableSet()
        val edit = prefs.edit()
        var changed = false
        if (allSources.any { it.id == "netease" } &&
            !prefs.getBoolean(KEY_NETEASE_LYRICS_SOURCE_MIGRATED, false)
        ) {
            changed = ids.add("netease") || changed
            edit.putBoolean(KEY_NETEASE_LYRICS_SOURCE_MIGRATED, true)
        }
        if (allSources.any { it.id == "petit_lyrics" } &&
            !prefs.getBoolean(KEY_PETIT_LYRICS_SOURCE_MIGRATED, false)
        ) {
            changed = ids.add("petit_lyrics") || changed
            edit.putBoolean(KEY_PETIT_LYRICS_SOURCE_MIGRATED, true)
        }
        if (allSources.any { it.id == "qq_music" } &&
            !prefs.getBoolean(KEY_QQ_MUSIC_LYRICS_SOURCE_MIGRATED, false)
        ) {
            changed = ids.add("qq_music") || changed
            edit.putBoolean(KEY_QQ_MUSIC_LYRICS_SOURCE_MIGRATED, true)
        }
        if (allSources.any { it.id == "kugeci" } && allSources.any { it.id == "followlyrics" } &&
            !prefs.getBoolean(KEY_KUGECI_FOLLOWLYRICS_SOURCE_MIGRATED, false)
        ) {
            changed = ids.add("kugeci") || changed
            changed = ids.add("followlyrics") || changed
            edit.putBoolean(KEY_KUGECI_FOLLOWLYRICS_SOURCE_MIGRATED, true)
        }
        if (allSources.any { it.id == "joysound" } &&
            !prefs.getBoolean(KEY_JOYSOUND_LYRICS_SOURCE_MIGRATED, false)
        ) {
            changed = ids.add("joysound") || changed
            edit.putBoolean(KEY_JOYSOUND_LYRICS_SOURCE_MIGRATED, true)
        }
        if (allSources.any { it.id == "ctc_align_character" } &&
            !prefs.getBoolean(KEY_HEURISTIC_CHARACTER_SYNC_SOURCE_MIGRATED, false)
        ) {
            if ("ctc_align" in ids) changed = ids.add("ctc_align_character") || changed
            edit.putBoolean(KEY_HEURISTIC_CHARACTER_SYNC_SOURCE_MIGRATED, true)
        }
        if (!prefs.getBoolean(KEY_LIRIQO_LYRICS_SOURCES_MIGRATED, false) &&
            allSources.any { it.id == "liriqo_apple_music" } &&
            allSources.any { it.id == "liriqo_kuwo" } &&
            allSources.any { it.id == "liriqo_migu" }
        ) {
            changed = ids.add("liriqo_apple_music") || changed
            changed = ids.add("liriqo_kuwo") || changed
            changed = ids.add("liriqo_migu") || changed
            edit.putBoolean(KEY_LIRIQO_LYRICS_SOURCES_MIGRATED, true)
        }
        // These sources were added after some installs had already saved a
        // custom provider list. Include them once in those existing lists so
        // they are actually searched after upgrade; later user toggles remain
        // authoritative. Do not make this depend on Kuwo being enabled.
        if (!prefs.getBoolean(KEY_LIRIQO_APPLE_MIGU_DEFAULTS_MIGRATED, false) &&
            allSources.any { it.id == "liriqo_apple_music" } &&
            allSources.any { it.id == "liriqo_migu" }
        ) {
            changed = ids.add("liriqo_apple_music") || changed
            changed = ids.add("liriqo_migu") || changed
            edit.putBoolean(KEY_LIRIQO_APPLE_MIGU_DEFAULTS_MIGRATED, true)
        }
        if (changed || !prefs.getBoolean(KEY_NETEASE_LYRICS_SOURCE_MIGRATED, false) ||
            !prefs.getBoolean(KEY_PETIT_LYRICS_SOURCE_MIGRATED, false) ||
            !prefs.getBoolean(KEY_QQ_MUSIC_LYRICS_SOURCE_MIGRATED, false) ||
            !prefs.getBoolean(KEY_KUGECI_FOLLOWLYRICS_SOURCE_MIGRATED, false) ||
            !prefs.getBoolean(KEY_JOYSOUND_LYRICS_SOURCE_MIGRATED, false) ||
            !prefs.getBoolean(KEY_HEURISTIC_CHARACTER_SYNC_SOURCE_MIGRATED, false) ||
            !prefs.getBoolean(KEY_LIRIQO_LYRICS_SOURCES_MIGRATED, false) ||
            !prefs.getBoolean(KEY_LIRIQO_APPLE_MIGU_DEFAULTS_MIGRATED, false)
        ) {
            if (changed) edit.putString(KEY_LYRICS_SOURCES, ids.joinToString(","))
            edit.apply()
        }
        val filtered = allSources.filter { it.id in ids }.toSet()
        return filtered.ifEmpty { allSources.toSet() }
    }

    fun setLyricsSourceOrder(value: List<LyricsSource>) {
        lyricsSourceOrder.value = value
        prefs.edit().putString(KEY_LYRICS_SOURCE_ORDER, value.joinToString(",") { it.id }).apply()
    }

    private fun readLyricsSourceOrder(allSources: List<LyricsSource>): List<LyricsSource> {
        val stored = prefs.getString(KEY_LYRICS_SOURCE_ORDER, null)
            ?: return allSources
        val ids = stored.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        val saved = ids.mapNotNull { id -> allSources.firstOrNull { it.id == id } }
        return saved + allSources.filter { it !in saved }
    }

    fun refreshLyricsSources(allSources: List<LyricsSource>) {
        if (allSources.isEmpty()) return
        val currentEnabled = readLyricsSources(allSources)
        val currentOrder = readLyricsSourceOrder(allSources)
        lyricsSources.value = currentEnabled
        lyricsSourceOrder.value = currentOrder
    }

    fun setPrioritizeSyllableSync(value: Boolean) {
        prioritizeSyllableSync.value = value
        prefs.edit().putBoolean(KEY_PRIORITIZE_SYLLABLE_SYNC, value).apply()
    }

    fun setShowLyricsLogs(value: Boolean) {
        showLyricsLogs.value = value
        prefs.edit().putBoolean(KEY_SHOW_LYRICS_LOGS, value).apply()
    }

    fun setAutoEmbedLyrics(value: Boolean) {
        autoEmbedLyrics.value = value
        prefs.edit().putBoolean(KEY_AUTO_EMBED_LYRICS, value).apply()
    }

    fun setAutoShowLyricsOnPlayback(value: Boolean) {
        autoShowLyricsOnPlayback.value = value
        prefs.edit().putBoolean(KEY_AUTO_SHOW_LYRICS_ON_PLAYBACK, value).apply()
    }

    fun setAutoFetchLyricsOnYoutubePlayback(value: Boolean) {
        autoFetchLyricsOnYoutubePlayback.value = value
        prefs.edit().putBoolean(KEY_AUTO_FETCH_LYRICS_ON_YOUTUBE_PLAYBACK, value).apply()
    }

    fun setLyricsWebSearchQuery(value: String) {
        val normalized = value.trim().ifBlank { DEFAULT_LYRICS_WEB_SEARCH_QUERY }
        lyricsWebSearchQuery.value = normalized
        prefs.edit().putString(KEY_LYRICS_WEB_SEARCH_QUERY, normalized).apply()
    }

    fun setLyricsExtensionRepoUrl(value: String) {
        val normalized = value.trim()
        lyricsExtensionRepoUrl.value = normalized
        prefs.edit().putString(KEY_LYRICS_EXTENSION_REPO_URL, normalized).apply()
    }

    fun setLyricsExtensionsEnabled(value: Boolean) {
        lyricsExtensionsEnabled.value = value
        prefs.edit().putBoolean(KEY_LYRICS_EXTENSIONS_ENABLED, value).apply()
        com.music.bitchord.feature.lyrics.manager.LyricsExtensionManager.setEnabled(value)
    }

    fun setLyricsAutoUpdate(value: Boolean) {
        lyricsAutoUpdate.value = value
        prefs.edit().putBoolean(KEY_LYRICS_AUTO_UPDATE, value).apply()
    }

    fun setLastLyricsExtensionSync(value: Long) {
        lastLyricsExtensionSyncMs.value = value
        prefs.edit().putLong(KEY_LAST_LYRICS_EXTENSION_SYNC, value).apply()
    }

    /**
     * Puts the source list, its order and [prioritizeSyllableSync] back the
     * way a fresh install finds them. [syncedLyrics] itself is left alone —
     * this is "start over on *which* lyrics", not "turn lyrics off".
     */
    fun resetLyricsSourceSettings() {
        val all = com.music.bitchord.feature.lyrics.manager.LyricsExtensionManager.dynamicSources.value
        setLyricsSources(all.toSet())
        setLyricsSourceOrder(all)
        setPrioritizeSyllableSync(false)
        setCtcCharacterSearchEnabled(false)
        setShowLyricsLogs(false)
    }

    fun setAnimatedCanvas(value: Boolean) {
        animatedCanvas.value = value
        prefs.edit().putBoolean(KEY_ANIMATED_CANVAS, value).apply()
    }

    fun setCanvasOverCellular(value: Boolean) {
        canvasOverCellular.value = value
        prefs.edit().putBoolean(KEY_CANVAS_OVER_CELLULAR, value).apply()
    }

    fun setPrioritizeSpotifyCanvas(value: Boolean) {
        prioritizeSpotifyCanvas.value = value
        prefs.edit().putBoolean(KEY_PRIORITIZE_SPOTIFY_CANVAS, value).apply()
    }

    fun setFullBleedArtwork(value: Boolean) {
        val next = if (value) {
            PlayerArtworkMode.FULL_SCREEN
        } else if (keepOriginalArtworkAspectRatio.value) {
            PlayerArtworkMode.STANDARD_ORIGINAL_ASPECT
        } else {
            PlayerArtworkMode.STANDARD_SQUARE
        }
        setPlayerArtworkMode(next)
    }

    fun setLargerFullBleedArtwork(value: Boolean) {
        val next = if (value) {
            PlayerArtworkMode.FULL_SCREEN_LARGER
        } else if (playerArtworkMode.value == PlayerArtworkMode.FULL_SCREEN_LARGER) {
            PlayerArtworkMode.FULL_SCREEN
        } else {
            playerArtworkMode.value
        }
        setPlayerArtworkMode(next)
    }

    fun setPortraitCoverArt(value: Boolean) {
        portraitCoverArt.value = value
        prefs.edit().putBoolean(KEY_PORTRAIT_COVER_ART, value).apply()
    }

    fun setFullBleedArtworkBottomBlurStrengthDp(value: Int) {
        val safe = value.coerceIn(0, 200)
        fullBleedArtworkBottomBlurStrengthDp.value = safe
        prefs.edit().putInt(KEY_FULL_BLEED_ARTWORK_BOTTOM_BLUR_STRENGTH_DP, safe).apply()
    }

    fun setBitChordStylePlayerBlur(value: Boolean) {
        bitChordStylePlayerBlur.value = value
        prefs.edit().putBoolean(KEY_BITCHORD_STYLE_PLAYER_BLUR, value).apply()
    }

    fun setFullBleedPanelsUseSquareBackdrop(value: Boolean) {
        fullBleedPanelsUseSquareBackdrop.value = value
        prefs.edit().putBoolean(KEY_FULL_BLEED_PANELS_SQUARE_BACKDROP, value).apply()
    }

    private fun clearRemovedPlayerColorPreferences() {
        val staleKeys = prefs.all.keys.filter { it.startsWith(LEGACY_PLAYER_COLOR_PREFERENCE_PREFIX) }
        if (staleKeys.isEmpty()) return
        val editor = prefs.edit()
        staleKeys.forEach { editor.remove(it) }
        editor.apply()
    }

    fun setKeepOriginalArtworkAspectRatio(value: Boolean) {
        val next = if (value) {
            PlayerArtworkMode.STANDARD_ORIGINAL_ASPECT
        } else if (playerArtworkMode.value == PlayerArtworkMode.STANDARD_ORIGINAL_ASPECT) {
            PlayerArtworkMode.STANDARD_SQUARE
        } else {
            playerArtworkMode.value
        }
        setPlayerArtworkMode(next)
    }

    fun setPlayerArtworkMode(value: PlayerArtworkMode) {
        playerArtworkMode.value = value
        val fullScreen = value.usesFullScreenArtwork
        val larger = value == PlayerArtworkMode.FULL_SCREEN_LARGER
        val preserveAspect = value == PlayerArtworkMode.STANDARD_ORIGINAL_ASPECT
        fullBleedArtwork.value = fullScreen
        largerFullBleedArtwork.value = larger
        keepOriginalArtworkAspectRatio.value = preserveAspect
        prefs.edit()
            .putInt(KEY_PLAYER_ARTWORK_MODE, value.persistedValue)
            .putBoolean(KEY_FULL_BLEED_ARTWORK, fullScreen)
            .putBoolean(KEY_LARGER_FULL_BLEED_ARTWORK, larger)
            .putBoolean(KEY_KEEP_ORIGINAL_ARTWORK_ASPECT_RATIO, preserveAspect)
            .apply()
    }

    fun setKeepCollectionArtworkAspectRatio(value: Boolean) {
        keepCollectionArtworkAspectRatio.value = value
        prefs.edit().putBoolean(KEY_KEEP_COLLECTION_ARTWORK_ASPECT_RATIO, value).apply()
    }

    fun setLocalizeLibraryCollectionCount(value: Boolean) {
        localizeLibraryCollectionCount.value = value
        prefs.edit().putBoolean(KEY_LOCALIZE_LIBRARY_COLLECTION_COUNT, value).apply()
    }

    fun setLocalizeLibraryAllLabel(value: Boolean) {
        localizeLibraryAllLabel.value = value
        prefs.edit().putBoolean(KEY_LOCALIZE_LIBRARY_ALL_LABEL, value).apply()
    }

    fun setPreserveArtworkShapeInCompactTransitions(value: Boolean) {
        preserveArtworkShapeInCompactTransitions.value = value
        prefs.edit().putBoolean(KEY_PRESERVE_ARTWORK_SHAPE_IN_COMPACT_TRANSITIONS, value).apply()
    }

    fun setKeepArtworkFullSizeWhenPaused(value: Boolean) {
        keepArtworkFullSizeWhenPaused.value = value
        prefs.edit().putBoolean(KEY_KEEP_ARTWORK_FULL_SIZE_PAUSED, value).apply()
    }

    fun setDoubleTapToSeek(value: Boolean) {
        doubleTapToSeek.value = value
        prefs.edit().putBoolean(KEY_DOUBLE_TAP_TO_SEEK, value).apply()
    }

    fun setPlayerGesturesEnabled(value: Boolean) {
        playerGesturesEnabled.value = value
        prefs.edit().putBoolean(KEY_PLAYER_GESTURES_ENABLED, value).apply()
    }

    fun setPlayerSwipeUpAction(value: String) {
        val normalized = value.takeIf { it in PLAYER_SWIPE_UP_ACTIONS } ?: "LYRICS"
        playerSwipeUpAction.value = normalized
        prefs.edit().putString(KEY_PLAYER_SWIPE_UP_ACTION, normalized).apply()
    }

    fun setSeekIntervalSeconds(value: Int) {
        val safe = value.coerceIn(1, 60)
        seekIntervalSeconds.value = safe
        prefs.edit().putInt(KEY_SEEK_INTERVAL_SECONDS, safe).apply()
    }

    fun setRecentlyPlayedThresholdSeconds(value: Int) {
        val safe = value.coerceIn(0, MAX_RECENT_PLAY_THRESHOLD_SECONDS)
        recentlyPlayedThresholdSeconds.value = safe
        prefs.edit().putInt(KEY_RECENT_PLAY_THRESHOLD_SECONDS, safe).apply()
    }

    fun setSeekButtonMode(value: SeekButtonMode) {
        seekButtonMode.value = value
        prefs.edit().putString(KEY_SEEK_BUTTON_MODE, value.name).apply()
    }

    fun setSeekButtonsInsideTrackControls(value: Boolean) {
        seekButtonsInsideTrackControls.value = value
        prefs.edit().putBoolean(KEY_SEEK_BUTTONS_INSIDE_TRACK_CONTROLS, value).apply()
    }

    fun setTransportLeftAction(value: TransportSideAction) {
        transportLeftAction.value = value
        prefs.edit().putString(KEY_TRANSPORT_LEFT_ACTION, value.name).apply()
    }

    fun setTransportRightAction(value: TransportSideAction) {
        transportRightAction.value = value
        prefs.edit().putString(KEY_TRANSPORT_RIGHT_ACTION, value.name).apply()
    }

    fun setHideSeekButtonLabels(value: Boolean) {
        hideSeekButtonLabels.value = value
        prefs.edit().putBoolean(KEY_HIDE_SEEK_BUTTON_LABELS, value).apply()
    }

    fun setLegacyMeshGradient(value: Boolean) {
        legacyMeshGradient.value = value
        prefs.edit().putBoolean(KEY_LEGACY_MESH_GRADIENT, value).apply()
    }

    /** Clamped to [DEFAULT_CACHE_LIMIT_BYTES]..[MAX_CACHE_LIMIT_BYTES] — the floor is the default, not zero. */
    fun setAudioCacheLimitBytes(value: Long) {
        val clamped = value.coerceIn(DEFAULT_CACHE_LIMIT_BYTES, MAX_CACHE_LIMIT_BYTES)
        audioCacheLimitBytes.value = clamped
        prefs.edit().putLong(KEY_CACHE_LIMIT, clamped).apply()
    }

    fun setLastfmEnabled(value: Boolean) {
        lastfmEnabled.value = value
        prefs.edit().putBoolean(KEY_LASTFM_ENABLED, value).apply()
    }

    fun setLastfmUsername(value: String) {
        lastfmUsername.value = value
        prefs.edit().putString(KEY_LASTFM_USERNAME, value).apply()
    }

    fun setLastfmSessionKey(value: String) {
        lastfmSessionKey.value = value
        authStore.setProtectedValue(KEY_LASTFM_SESSION_KEY, value)
    }

    fun setLastfmApiKey(value: String) {
        lastfmApiKey.value = value
        authStore.setProtectedValue(KEY_LASTFM_API_KEY, value)
    }

    fun setLastfmSecret(value: String) {
        lastfmSecret.value = value
        authStore.setProtectedValue(KEY_LASTFM_SECRET, value)
    }

    fun setLastfmEndpoint(value: String) {
        lastfmEndpoint.value = value
        prefs.edit().putString(KEY_LASTFM_ENDPOINT, value).apply()
    }

    fun setSpotifySpdcToken(value: String) {
        spotifySpdcToken.value = value
        authStore.setProtectedValue(KEY_SPOTIFY_SPDC_TOKEN, value)
    }

    fun setLastfmScrobbleEnabled(value: Boolean) {
        lastfmScrobbleEnabled.value = value
        if (!value) lastfmNowPlaying.value = false
        prefs.edit()
            .putBoolean(KEY_LASTFM_SCROBBLE_ENABLED, value)
            .putBoolean(KEY_LASTFM_NOW_PLAYING, if (value) lastfmNowPlaying.value else false)
            .apply()
    }

    fun setLastfmNowPlaying(value: Boolean) {
        if (!lastfmScrobbleEnabled.value && value) return
        lastfmNowPlaying.value = value
        prefs.edit().putBoolean(KEY_LASTFM_NOW_PLAYING, value).apply()
    }

    fun setOutputPcmMode(value: OutputPcmMode) {
        outputPcmMode.value = value
        prefs.edit().putString(KEY_OUTPUT_PCM_MODE, value.name).apply()
    }

    fun setBitPerfectPlayback(value: Boolean) {
        setBitPerfectMode(
            if (!value) BitPerfectMode.OFF
            else bitPerfectMode.value.takeIf { it != BitPerfectMode.OFF } ?: BitPerfectMode.USB_ANDROID,
        )
    }

    fun setBitPerfectMode(value: BitPerfectMode) {
        bitPerfectMode.value = value
        bitPerfectPlayback.value = value != BitPerfectMode.OFF
        prefs.edit()
            .putString(KEY_BIT_PERFECT_MODE, value.name)
            .putBoolean(KEY_BIT_PERFECT_PLAYBACK, value != BitPerfectMode.OFF)
            .apply()
    }

    fun setUsbAllowFixedVolume(value: Boolean) {
        usbAllowFixedVolume.value = value
        prefs.edit().putBoolean(KEY_USB_ALLOW_FIXED_VOLUME, value).apply()
    }

    fun setConvertForLimitedDac(value: Boolean) {
        convertForLimitedDac.value = value
        prefs.edit().putBoolean(KEY_CONVERT_FOR_LIMITED_DAC, value).apply()
    }

    fun setSignatureApiEnabled(value: Boolean) {
        signatureApiEnabled.value = value
        prefs.edit().putBoolean(KEY_SIGNATURE_API_ENABLED, value).apply()
    }

    fun setLoadOnlineArtworkForLocalArtists(value: Boolean) {
        loadOnlineArtworkForLocalArtists.value = value
        prefs.edit().putBoolean(KEY_LOAD_ONLINE_ARTWORK_FOR_LOCAL_ARTISTS, value).apply()
    }

    fun setLoadOnlineArtworkForSearchArtists(value: Boolean) {
        loadOnlineArtworkForSearchArtists.value = value
        prefs.edit().putBoolean(KEY_LOAD_ONLINE_ARTWORK_FOR_SEARCH_ARTISTS, value).apply()
    }

    fun setPlayerLyricsCustomFontEnabled(value: Boolean) {
        playerLyricsCustomFontEnabled.value = value
        prefs.edit().putBoolean(KEY_PLAYER_LYRICS_CUSTOM_FONT_ENABLED, value).apply()
    }

    fun setPlayerLyricsCustomFont(path: String, displayName: String) {
        playerLyricsCustomFontPath.value = path
        playerLyricsCustomFontName.value = displayName
        prefs.edit()
            .putString(KEY_PLAYER_LYRICS_CUSTOM_FONT_PATH, path)
            .putString(KEY_PLAYER_LYRICS_CUSTOM_FONT_NAME, displayName)
            .apply()
    }

    fun setWidgetCustomFontEnabled(value: Boolean) {
        widgetCustomFontEnabled.value = value
        prefs.edit().putBoolean(KEY_WIDGET_CUSTOM_FONT_ENABLED, value).apply()
    }

    fun setWidgetLiquidGlass(value: Boolean) {
        widgetLiquidGlass.value = value
        prefs.edit().putBoolean(KEY_WIDGET_LIQUID_GLASS, value).apply()
        if (this::appContext.isInitialized) {
            com.music.bitchord.widget.WidgetOpacity.refreshAll(appContext)
        }
    }

    fun setWidgetFontFamily(value: String) {
        val normalized = value.takeIf { it in WIDGET_FONT_FAMILIES } ?: "sans-serif"
        widgetFontFamily.value = normalized
        prefs.edit().putString(KEY_WIDGET_FONT_FAMILY, normalized).apply()
    }

    fun nextWidgetFontFamily(): String {
        val current = widgetFontFamily.value
        val next = WIDGET_FONT_FAMILIES[(WIDGET_FONT_FAMILIES.indexOf(current).coerceAtLeast(0) + 1) % WIDGET_FONT_FAMILIES.size]
        setWidgetFontFamily(next)
        return next
    }

    fun setWidgetTextColorHex(value: String?) {
        val normalized = value?.trim()?.uppercase(Locale.ROOT)
            ?.takeIf { it.matches(WIDGET_TEXT_COLOR_REGEX) }
        widgetTextColorHex.value = normalized
        if (normalized == null) {
            prefs.edit().remove(KEY_WIDGET_TEXT_COLOR_HEX).apply()
        } else {
            prefs.edit().putString(KEY_WIDGET_TEXT_COLOR_HEX, normalized).apply()
        }
    }

    fun setSignatureApiUrl(value: String) {
        val normalized = normalizeSignatureApiUrl(value)
        signatureApiUrl.value = normalized
        prefs.edit().putString(KEY_SIGNATURE_API_URL, normalized).apply()
    }

    fun normalizeSignatureApiUrl(value: String): String =
        value.trim().trimEnd('/').take(com.music.bitchord.data.canvas.ArtistSignatureRepository.MAX_BASE_URL_LENGTH)

    fun setPreferUsbDac(value: Boolean) {
        preferUsbDac.value = value
        prefs.edit().putBoolean(KEY_PREFER_USB_DAC, value).apply()
    }

    fun setSpeakerPlaybackAllowed(value: Boolean) {
        speakerPlaybackAllowed.value = value
        prefs.edit().putBoolean(KEY_SPEAKER_PLAYBACK_ALLOWED, value).apply()
    }

    fun setAutoPlayOnHeadphoneConnect(value: Boolean) {
        autoPlayOnHeadphoneConnect.value = value
        prefs.edit().putBoolean(KEY_AUTO_PLAY_ON_HEADPHONE_CONNECT, value).apply()
    }

    fun setBluetoothButtonAction(value: BluetoothButtonAction) {
        bluetoothButtonAction.value = value
        prefs.edit().putString(KEY_BLUETOOTH_BUTTON_ACTION, value.name).apply()
    }

    fun setExportDownloads(value: Boolean) {
        exportDownloads.value = value
        prefs.edit().putBoolean(KEY_EXPORT_DOWNLOADS, value).apply()
    }

    fun setLastfmPrimaryArtistOnly(value: Boolean) {
        lastfmPrimaryArtistOnly.value = value
        prefs.edit().putBoolean(KEY_LASTFM_PRIMARY_ARTIST_ONLY, value).apply()
    }

    fun setScrobbleMinDuration(value: Int) {
        scrobbleMinDuration.value = value
        prefs.edit().putInt(KEY_SCROBBLE_MIN_DURATION, value).apply()
    }

    fun setScrobbleDelayPercent(value: Float) {
        scrobbleDelayPercent.value = value
        prefs.edit().putFloat(KEY_SCROBBLE_DELAY_PERCENT, value).apply()
    }

    fun setScrobbleDelaySeconds(value: Int) {
        scrobbleDelaySeconds.value = value
        prefs.edit().putInt(KEY_SCROBBLE_DELAY_SECONDS, value).apply()
    }

    fun setListenBrainzEnabled(value: Boolean) {
        listenBrainzEnabled.value = value
        prefs.edit().putBoolean(KEY_LISTENBRAINZ_ENABLED, value).apply()
    }

    fun setListenBrainzToken(value: String) {
        listenBrainzToken.value = value
        authStore.setProtectedValue(KEY_LISTENBRAINZ_TOKEN, value)
    }

    fun setListenBrainzPrimaryArtistOnly(value: Boolean) {
        listenBrainzPrimaryArtistOnly.value = value
        prefs.edit().putBoolean(KEY_LISTENBRAINZ_PRIMARY_ARTIST_ONLY, value).apply()
    }

    fun setResonanceEnabled(value: Boolean) {
        resonanceEnabled.value = value && resonanceServer.value.isNotBlank() &&
            resonanceUsername.value.isNotBlank() && resonanceApiKey.value.isNotBlank()
        prefs.edit().putBoolean(KEY_RESONANCE_ENABLED, resonanceEnabled.value).apply()
    }

    fun setResonanceServer(value: String) {
        val normalized = com.music.bitchord.data.scrobbling.ResonanceManager.normalizeServer(value)
        if (normalized != resonanceServer.value) clearResonanceCredential()
        resonanceServer.value = normalized
        prefs.edit().putString(KEY_RESONANCE_SERVER, normalized).apply()
    }

    fun setResonanceUsername(value: String) {
        val normalized = value.trim()
        if (normalized != resonanceUsername.value) clearResonanceCredential()
        resonanceUsername.value = normalized
        prefs.edit().putString(KEY_RESONANCE_USERNAME, normalized).apply()
    }

    fun setResonanceApiKey(value: String) {
        val normalized = value.trim()
        resonanceApiKey.value = normalized
        authStore.setProtectedValue(KEY_RESONANCE_API_KEY, normalized)
    }

    fun setResonancePrimaryArtistOnly(value: Boolean) {
        resonancePrimaryArtistOnly.value = value
        prefs.edit().putBoolean(KEY_RESONANCE_PRIMARY_ARTIST_ONLY, value).apply()
    }

    fun clearResonance() {
        setResonanceEnabled(false)
        setResonanceServer("")
        setResonanceUsername("")
        setResonanceApiKey("")
    }

    private fun clearResonanceCredential() {
        resonanceApiKey.value = ""
        resonanceEnabled.value = false
        authStore.setProtectedValue(KEY_RESONANCE_API_KEY, "")
        prefs.edit().putBoolean(KEY_RESONANCE_ENABLED, false).apply()
    }

    /** Writes through to the encrypted store; pass "" to disconnect. */
    fun setDiscordToken(value: String) {
        discordToken.value = value
        authStore.discordToken = value.ifEmpty { null }
    }

    fun setDiscordAccount(username: String, name: String, avatar: String?) {
        discordUsername.value = username
        discordName.value = name
        discordAvatar.value = avatar.orEmpty()
        prefs.edit()
            .putString(KEY_DISCORD_USERNAME, username)
            .putString(KEY_DISCORD_NAME, name)
            .putString(KEY_DISCORD_AVATAR, avatar.orEmpty())
            .apply()
    }

    fun setDiscordRpcEnabled(value: Boolean) {
        discordRpcEnabled.value = value
        prefs.edit().putBoolean(KEY_DISCORD_RPC_ENABLED, value).apply()
    }

    fun setDiscordUseDetails(value: Boolean) {
        discordUseDetails.value = value
        prefs.edit().putBoolean(KEY_DISCORD_USE_DETAILS, value).apply()
    }

    fun setDiscordAdvancedMode(value: Boolean) {
        discordAdvancedMode.value = value
        prefs.edit().putBoolean(KEY_DISCORD_ADVANCED_MODE, value).apply()
    }

    fun setDiscordStatus(value: String) {
        discordStatus.value = value
        prefs.edit().putString(KEY_DISCORD_STATUS, value).apply()
    }

    fun setDiscordActivityType(value: String) {
        discordActivityType.value = value
        prefs.edit().putString(KEY_DISCORD_ACTIVITY_TYPE, value).apply()
    }

    fun setDiscordActivityName(value: String) {
        discordActivityName.value = value
        prefs.edit().putString(KEY_DISCORD_ACTIVITY_NAME, value).apply()
    }

    fun setDiscordButton1Text(value: String) {
        discordButton1Text.value = value
        prefs.edit().putString(KEY_DISCORD_BUTTON_1_TEXT, value).apply()
    }

    fun setDiscordButton1Visible(value: Boolean) {
        discordButton1Visible.value = value
        prefs.edit().putBoolean(KEY_DISCORD_BUTTON_1_VISIBLE, value).apply()
    }

    fun setDiscordButton2Text(value: String) {
        discordButton2Text.value = value
        prefs.edit().putString(KEY_DISCORD_BUTTON_2_TEXT, value).apply()
    }

    fun setDiscordButton2Visible(value: Boolean) {
        discordButton2Visible.value = value
        prefs.edit().putBoolean(KEY_DISCORD_BUTTON_2_VISIBLE, value).apply()
    }

    fun setDiscordInfoDismissed(value: Boolean) {
        discordInfoDismissed.value = value
        prefs.edit().putBoolean(KEY_DISCORD_INFO_DISMISSED, value).apply()
    }

    fun setReplayGenres(value: Boolean) {
        replayGenres.value = value
        prefs.edit().putBoolean(KEY_REPLAY_GENRES, value).apply()
    }

    fun setFilterNonMusicAudio(value: Boolean) {
        filterNonMusicAudio.value = value
        prefs.edit().putBoolean(KEY_FILTER_NON_MUSIC_AUDIO, value).apply()
    }

    fun setLocalMusicMinimumDurationSeconds(value: Int) {
        val normalized = value.coerceIn(MIN_LOCAL_MUSIC_DURATION_SECONDS, MAX_LOCAL_MUSIC_DURATION_SECONDS)
        localMusicMinimumDurationSeconds.value = normalized
        prefs.edit().putInt(KEY_LOCAL_MUSIC_MINIMUM_DURATION_SECONDS, normalized).apply()
    }

    fun setKeepWavWhenFilteringNonMusicAudio(value: Boolean) {
        keepWavWhenFilteringNonMusicAudio.value = value
        prefs.edit().putBoolean(KEY_KEEP_WAV_WHEN_FILTERING_NON_MUSIC, value).apply()
    }

    fun setAutoFitLibraryPlaylistNames(value: Boolean) {
        autoFitLibraryPlaylistNames.value = value
        prefs.edit().putBoolean(KEY_AUTO_FIT_LIBRARY_PLAYLIST_NAMES, value).apply()
    }

    fun setPlaylistDetailUseCustomLogo(value: Boolean) {
        playlistDetailUseCustomLogo.value = value
        prefs.edit().putBoolean(KEY_PLAYLIST_DETAIL_USE_CUSTOM_LOGO, value).apply()
    }

    fun setAutoEnlargePlaylistDetailLogo(value: Boolean) {
        autoEnlargePlaylistDetailLogo.value = value
        prefs.edit().putBoolean(KEY_AUTO_ENLARGE_PLAYLIST_DETAIL_LOGO, value).apply()
    }

    fun setPlaylistDetailTitleNoWrap(value: Boolean) {
        playlistDetailTitleNoWrap.value = value
        prefs.edit().putBoolean(KEY_PLAYLIST_DETAIL_TITLE_NO_WRAP, value).apply()
    }

    fun setAllFilesPermissionAsked(value: Boolean) {
        allFilesPermissionAsked.value = value
        prefs.edit().putBoolean(KEY_ALL_FILES_PERMISSION_ASKED, value).apply()
    }

    fun setLocalMusicSort(value: LocalMusicSort) {
        localMusicSort.value = value
        prefs.edit().putString(KEY_LOCAL_MUSIC_SORT, value.name).apply()
    }

    fun setDownloadedMusicSort(value: LocalMusicSort) {
        downloadedMusicSort.value = value
        prefs.edit().putString(KEY_DOWNLOADED_MUSIC_SORT, value.name).apply()
    }

    fun setLocalArtistSort(value: ArtistSort) {
        localArtistSort.value = value
        prefs.edit().putString(KEY_LOCAL_ARTIST_SORT, value.name).apply()
    }

    fun setDownloadedArtistSort(value: ArtistSort) {
        downloadedArtistSort.value = value
        prefs.edit().putString(KEY_DOWNLOADED_ARTIST_SORT, value.name).apply()
    }

    fun setLocalAlbumSort(value: CollectionSort) {
        localAlbumSort.value = value
        prefs.edit().putString(KEY_LOCAL_ALBUM_SORT, value.name).apply()
    }

    fun setDownloadedAlbumSort(value: CollectionSort) {
        downloadedAlbumSort.value = value
        prefs.edit().putString(KEY_DOWNLOADED_ALBUM_SORT, value.name).apply()
    }

    fun setLocalArtistManualOrder(value: List<String>) = saveManualOrder(
        KEY_LOCAL_ARTIST_MANUAL_ORDER, localArtistManualOrder, value,
    )

    fun setDownloadedArtistManualOrder(value: List<String>) = saveManualOrder(
        KEY_DOWNLOADED_ARTIST_MANUAL_ORDER, downloadedArtistManualOrder, value,
    )

    fun setLocalAlbumArtistManualOrder(value: List<String>) = saveManualOrder(
        KEY_LOCAL_ALBUM_ARTIST_MANUAL_ORDER, localAlbumArtistManualOrder, value,
    )

    fun setDownloadedAlbumArtistManualOrder(value: List<String>) = saveManualOrder(
        KEY_DOWNLOADED_ALBUM_ARTIST_MANUAL_ORDER, downloadedAlbumArtistManualOrder, value,
    )

    fun setLocalAlbumManualOrder(value: List<String>) = saveManualOrder(
        KEY_LOCAL_ALBUM_MANUAL_ORDER, localAlbumManualOrder, value,
    )

    fun setDownloadedAlbumManualOrder(value: List<String>) = saveManualOrder(
        KEY_DOWNLOADED_ALBUM_MANUAL_ORDER, downloadedAlbumManualOrder, value,
    )

    private fun saveManualOrder(key: String, flow: MutableStateFlow<List<String>>, value: List<String>) {
        val safe = value.asSequence().filter(String::isNotBlank).distinct().take(MAX_MANUAL_ORDER_KEYS).toList()
        flow.value = safe
        prefs.edit().putString(key, JSONArray(safe).toString()).apply()
    }

    /** App context for playback helpers; callers run only after settings initialization. */
    fun applicationContextOrNull(): Context? = if (::appContext.isInitialized) appContext else null

    fun setLibrarySort(value: LibrarySort) {
        librarySort.value = value
        prefs.edit().putString(KEY_LIBRARY_SORT, value.name).apply()
    }

    fun setArtistSlashSeparators(value: Boolean) {
        artistSlashSeparators.value = value
        prefs.edit().putBoolean(KEY_ARTIST_SLASH_SEPARATORS, value).apply()
    }

    fun addArtistSlashSeparatorException(value: String) {
        val candidate = value.trim().take(200)
        if (candidate.isBlank()) return
        val updated = (artistSlashSeparatorExceptions.value + candidate)
            .distinctBy { it.lowercase(Locale.ROOT) }
            .take(100)
        setArtistSlashSeparatorExceptions(updated)
    }

    fun removeArtistSlashSeparatorException(value: String) {
        setArtistSlashSeparatorExceptions(
            artistSlashSeparatorExceptions.value.filterNot { it.equals(value, ignoreCase = true) },
        )
    }

    private fun setArtistSlashSeparatorExceptions(values: List<String>) {
        val safe = values.map { it.trim().take(200) }
            .filter(String::isNotBlank)
            .distinctBy { it.lowercase(Locale.ROOT) }
            .take(100)
        artistSlashSeparatorExceptions.value = safe
        prefs.edit().putString(KEY_ARTIST_SLASH_SEPARATOR_EXCEPTIONS, JSONArray(safe).toString()).apply()
    }

    fun setYoutubeDownloadsSort(value: LibrarySort) {
        youtubeDownloadsSort.value = value
        prefs.edit().putString(KEY_YOUTUBE_DOWNLOADS_SORT, value.name).apply()
    }

    fun setDetailSongSort(browseId: String, value: SongSort) {
        detailSongSorts.value = detailSongSorts.value + (browseId to value)
        prefs.edit().putString(
            KEY_DETAIL_SONG_SORTS,
            detailSongSorts.value.entries.joinToString(",") { (id, sort) -> "$id=${sort.name}" },
        ).apply()
    }

    fun setLibraryFavoriteSongSort(value: FavoriteSongSort) {
        libraryFavoriteSongSort.value = value
        prefs.edit().putString(KEY_LIBRARY_FAVORITE_SONG_SORT, value.name).apply()
    }

    fun setLocalSongsViewType(value: LibraryViewType) {
        localSongsViewType.value = value
        localMusicViewType.value = value
        prefs.edit().putString(KEY_LOCAL_SONGS_VIEW_TYPE, value.name).apply()
    }

    fun setLocalAlbumsViewType(value: LibraryViewType) {
        localAlbumsViewType.value = value
        prefs.edit().putString(KEY_LOCAL_ALBUMS_VIEW_TYPE, value.name).apply()
    }

    fun setLocalArtistsViewType(value: LibraryViewType) {
        localArtistsViewType.value = value
        prefs.edit().putString(KEY_LOCAL_ARTISTS_VIEW_TYPE, value.name).apply()
    }

    fun setLocalLibraryTabVisible(tab: LocalLibraryTab, visible: Boolean) {
        val current = visibleLocalLibraryTabs.value
        if (!visible && current.size <= 1) return
        val updated = if (visible) current + tab else current - tab
        if (updated == current) return
        visibleLocalLibraryTabs.value = updated
        prefs.edit().putStringSet(KEY_VISIBLE_LOCAL_LIBRARY_TABS, updated.map { it.name }.toSet()).apply()
        val mainTab = MainNavigationTab.entries.firstOrNull { it.localLibraryTabOrNull() == tab }
        if (!visible && mainTab != null && startupTab.value == mainTab) {
            setStartupTab(MainNavigationTabs.fallback(
                startupTab.value.index,
                effectiveMainNavigationTabs(),
                mainNavigationTabOrder.value,
            ))
        }
    }

    fun moveLocalLibraryTab(tab: LocalLibraryTab, offset: Int) {
        val current = localLibraryTabOrder.value
        val from = current.indexOf(tab)
        if (from < 0) return
        val to = (from + offset).coerceIn(0, current.lastIndex)
        if (from == to) return
        val updated = current.toMutableList().apply { add(to, removeAt(from)) }
        localLibraryTabOrder.value = updated
        prefs.edit().putString(KEY_LOCAL_LIBRARY_TAB_ORDER, updated.joinToString(",") { it.name }).apply()
    }

    fun setLocalFolderHierarchy(value: Boolean) {
        localFolderHierarchy.value = value
        prefs.edit().putBoolean(KEY_LOCAL_FOLDER_HIERARCHY, value).apply()
    }

    fun setRememberLastOpenedFolder(value: Boolean) {
        rememberLastOpenedFolder.value = value
        if (!value) lastOpenedFolderPath.value = ""
        prefs.edit()
            .putBoolean(KEY_REMEMBER_LAST_OPENED_FOLDER, value)
            .apply {
                if (!value) remove(KEY_LAST_OPENED_FOLDER_PATH)
            }
            .apply()
    }

    fun setLastOpenedFolderPath(path: String) {
        if (!rememberLastOpenedFolder.value) return
        val safePath = path.trim().take(4096)
        if (lastOpenedFolderPath.value == safePath) return
        lastOpenedFolderPath.value = safePath
        prefs.edit().putString(KEY_LAST_OPENED_FOLDER_PATH, safePath).apply()
    }

    fun setIncludeRemoteSourceMediaInLibrary(value: Boolean) {
        includeRemoteSourceMediaInLibrary.value = value
        prefs.edit().putBoolean(KEY_INCLUDE_REMOTE_SOURCE_MEDIA_IN_LIBRARY, value).apply()
    }

    fun setLocalMusicFolderPath(path: String) {
        val roots = normalizeLocalMusicFolderRoot(path)?.let(::listOf).orEmpty()
        setLocalMusicFolderRoots(roots)
    }

    fun addLocalMusicFolderPath(path: String) {
        val root = normalizeLocalMusicFolderRoot(path) ?: return
        if (root in localMusicFolderRoots.value) return
        setLocalMusicFolderRoots(localMusicFolderRoots.value + root)
    }

    fun removeLocalMusicFolderPath(path: String) {
        val root = normalizeLocalMusicFolderRoot(path) ?: return
        setLocalMusicFolderRoots(localMusicFolderRoots.value.filterNot { it == root })
    }

    fun clearLocalMusicFolderPaths() {
        setLocalMusicFolderRoots(emptyList())
    }

    private fun setLocalMusicFolderRoots(paths: List<String>) {
        val roots = paths.mapNotNull(::normalizeLocalMusicFolderRoot).distinct()
        localMusicFolderRoots.value = roots
        localMusicFolderUri.value = roots.firstOrNull().orEmpty()
        prefs.edit()
            .putStringSet(KEY_LOCAL_MUSIC_FOLDER_ROOTS, roots.toSet())
            .putString(KEY_LOCAL_MUSIC_FOLDER_PATH, roots.firstOrNull().orEmpty())
            .apply()
    }

    private fun normalizeLocalMusicFolderRoot(path: String?): String? = path
        ?.trim()
        ?.take(4096)
        ?.replace('\\', '/')
        ?.trimEnd('/')
        ?.takeIf(String::isNotBlank)

    fun setWebDavUrl(value: String) {
        val normalized = value.trim().trimEnd('/')
        webdavUrl.value = normalized
        prefs.edit().putString(KEY_WEBDAV_URL, normalized).apply()
        publishWebDavAuth()
    }

    fun setWebDavUsername(value: String) {
        val normalized = value.trim()
        webdavUsername.value = normalized
        authStore.setProtectedValue(KEY_WEBDAV_USERNAME, normalized)
        publishWebDavAuth()
    }

    fun setWebDavPassword(value: String) {
        webdavPassword.value = value
        authStore.setProtectedValue(KEY_WEBDAV_PASSWORD, value)
        publishWebDavAuth()
    }

    fun setSmbHost(value: String) {
        val normalized = value.trim()
        smbHost.value = normalized
        prefs.edit().putString(KEY_SMB_HOST, normalized).apply()
        publishSmbAuth()
    }

    fun setSmbShare(value: String) {
        val normalized = value.trim().trim('/')
        smbShare.value = normalized
        prefs.edit().putString(KEY_SMB_SHARE, normalized).apply()
        publishSmbAuth()
    }

    fun setSmbBasePath(value: String) {
        val normalized = value.trim().trim('/').replace('\\', '/')
        smbBasePath.value = normalized
        prefs.edit().putString(KEY_SMB_BASE_PATH, normalized).apply()
        publishSmbAuth()
    }

    fun setSmbUsername(value: String) {
        val normalized = value.trim()
        smbUsername.value = normalized
        authStore.setProtectedValue(KEY_SMB_USERNAME, normalized)
        publishSmbAuth()
    }

    fun setSmbPassword(value: String) {
        smbPassword.value = value
        authStore.setProtectedValue(KEY_SMB_PASSWORD, value)
        publishSmbAuth()
    }

    fun clearWebDav() {
        setWebDavUrl("")
        setWebDavUsername("")
        setWebDavPassword("")
    }

    fun clearSmb() {
        setSmbHost("")
        setSmbShare("")
        setSmbBasePath("")
        setSmbUsername("")
        setSmbPassword("")
    }

    private fun publishSmbAuth() {
        if (!this::prefs.isInitialized || !this::authStore.isInitialized) return
        com.music.bitchord.data.smb.SmbAuth.update(
            smbHost.value, smbShare.value, smbBasePath.value, smbUsername.value, smbPassword.value,
        )
    }

    private fun publishWebDavAuth() {
        if (!this::prefs.isInitialized || !this::authStore.isInitialized) return
        com.music.bitchord.data.webdav.WebDavAuth.update(
            webdavUrl.value, webdavUsername.value, webdavPassword.value,
        )
    }

    fun setFullScreenCollectionArtwork(value: Boolean) {
        fullScreenCollectionArtwork.value = value
        prefs.edit().putBoolean(KEY_FULL_SCREEN_COLLECTION_ARTWORK, value).apply()
    }

    fun setPersistentPlaylistArtwork(value: Boolean) {
        persistentPlaylistArtwork.value = value
        prefs.edit().putBoolean(KEY_PERSISTENT_PLAYLIST_ARTWORK, value).apply()
    }

    fun setArtistDetailMostPlayedLabelAsTracks(value: Boolean) {
        artistDetailMostPlayedLabelAsTracks.value = value
        prefs.edit().putBoolean(KEY_ARTIST_DETAIL_MOST_PLAYED_LABEL_AS_TRACKS, value).apply()
    }

    fun setArtistDetailActionsLiquidGlass(value: Boolean) {
        artistDetailActionsLiquidGlass.value = value
        prefs.edit().putBoolean(KEY_ARTIST_DETAIL_ACTIONS_LIQUID_GLASS, value).apply()
    }

    fun setSmartPlaylistsEnabled(value: Boolean) {
        smartPlaylistsEnabled.value = value
        prefs.edit().putBoolean(KEY_SMART_PLAYLISTS_ENABLED, value).apply()
    }

    fun setHideCollectionTopBar(value: Boolean) {
        hideCollectionTopBar.value = value
        prefs.edit().putBoolean(KEY_HIDE_COLLECTION_TOP_BAR, value).apply()
    }

    fun setHideFloatingCollectionControls(value: Boolean) {
        hideFloatingCollectionControls.value = value
        prefs.edit().putBoolean(KEY_HIDE_FLOATING_COLLECTION_CONTROLS, value).apply()
    }

    fun setArtistsOpenAlbums(value: Boolean) {
        artistsOpenAlbums.value = value
        prefs.edit().putBoolean(KEY_ARTISTS_OPEN_ALBUMS, value).apply()
    }

    fun setShuffleArtistAlbums(value: Boolean) {
        shuffleArtistAlbums.value = value
        prefs.edit().putBoolean(KEY_SHUFFLE_ARTIST_ALBUMS, value).apply()
    }

    fun setOnlineAlbumArtistArtwork(value: Boolean) {
        onlineAlbumArtistArtwork.value = value
        prefs.edit().putBoolean(KEY_ONLINE_ALBUM_ARTIST_ARTWORK, value).apply()
    }

    fun setArtistDeezerArtworkEnabled(value: Boolean) {
        artistDeezerArtworkEnabled.value = value
        prefs.edit().putBoolean(KEY_ARTIST_DEEZER_ARTWORK_ENABLED, value).apply()
    }

    fun setSongsShuffleFloatingButton(value: Boolean) {
        songsShuffleFloatingButton.value = value
        prefs.edit().putBoolean(KEY_SONGS_SHUFFLE_FLOATING_BUTTON, value).apply()
    }

    fun setPlayerArtistPageMode(value: PlayerArtistPageMode) {
        playerArtistPageMode.value = value
        prefs.edit().putString(KEY_PLAYER_ARTIST_PAGE_MODE, value.name).apply()
    }

    fun setShowLocalArtistSections(value: Boolean) {
        showLocalArtistSections.value = value
        prefs.edit().putBoolean(KEY_SHOW_LOCAL_ARTIST_SECTIONS, value).apply()
    }

    fun setShowArtistRecommendations(value: Boolean) {
        showArtistRecommendations.value = value
        prefs.edit().putBoolean(KEY_SHOW_ARTIST_RECOMMENDATIONS, value).apply()
    }

    fun setShowArtistOverview(value: Boolean) {
        showArtistOverview.value = value
        prefs.edit().putBoolean(KEY_SHOW_ARTIST_OVERVIEW, value).apply()
    }

    fun setCenterArtistDetailName(value: Boolean) {
        centerArtistDetailName.value = value
        prefs.edit().putBoolean(KEY_CENTER_ARTIST_DETAIL_NAME, value).apply()
    }

    fun setHideArtistAudienceStats(value: Boolean) {
        hideArtistAudienceStats.value = value
        prefs.edit().putBoolean(KEY_HIDE_ARTIST_AUDIENCE_STATS, value).apply()
    }

    fun setLocalMusicViewType(value: LibraryViewType) {
        setLocalSongsViewType(value)
    }

    fun setDownloadedSongsViewType(value: LibraryViewType) {
        downloadedSongsViewType.value = value
        downloadedMusicViewType.value = value
        prefs.edit().putString(KEY_DOWNLOADED_SONGS_VIEW_TYPE, value.name).apply()
    }

    fun setDownloadedAlbumsViewType(value: LibraryViewType) {
        downloadedAlbumsViewType.value = value
        prefs.edit().putString(KEY_DOWNLOADED_ALBUMS_VIEW_TYPE, value.name).apply()
    }

    fun setDownloadedArtistsViewType(value: LibraryViewType) {
        downloadedArtistsViewType.value = value
        prefs.edit().putString(KEY_DOWNLOADED_ARTISTS_VIEW_TYPE, value.name).apply()
    }

    fun setDownloadedMusicViewType(value: LibraryViewType) {
        setDownloadedSongsViewType(value)
    }

    fun setLibraryPlaylistsViewType(value: LibraryViewType) {
        libraryPlaylistsViewType.value = value
        prefs.edit().putString(KEY_LIBRARY_PLAYLISTS_VIEW_TYPE, value.name).apply()
    }

    fun setLibrarySongsViewType(value: LibraryViewType) {
        librarySongsViewType.value = value
        prefs.edit().putString(KEY_LIBRARY_SONGS_VIEW_TYPE, value.name).apply()
    }

    fun setShowPlaylistSongArtwork(value: Boolean) {
        showPlaylistSongArtwork.value = value
        prefs.edit().putBoolean(KEY_SHOW_PLAYLIST_SONG_ARTWORK, value).apply()
    }

    fun setShowCollectionSongArtwork(value: Boolean) {
        showCollectionSongArtwork.value = value
        prefs.edit().putBoolean(KEY_SHOW_COLLECTION_SONG_ARTWORK, value).apply()
    }

    fun setLocalSearchCollectionSongArtwork(value: Boolean) {
        localSearchCollectionSongArtwork.value = value
        prefs.edit().putBoolean(KEY_LOCAL_SEARCH_COLLECTION_SONG_ARTWORK, value).apply()
    }

    fun setLocalSearchFullScreenArtwork(value: Boolean) {
        localSearchFullScreenArtwork.value = value
        prefs.edit().putBoolean(KEY_LOCAL_SEARCH_FULL_SCREEN_ARTWORK, value).apply()
    }

    fun setShowPlayHistorySongArtwork(value: Boolean) {
        showPlayHistorySongArtwork.value = value
        prefs.edit().putBoolean(KEY_SHOW_PLAY_HISTORY_SONG_ARTWORK, value).apply()
    }

    fun setLocalDrillDownSongsViewType(value: LibraryViewType) {
        localDrillDownSongsViewType.value = value
        prefs.edit().putString(KEY_LOCAL_DRILLDOWN_SONGS_VIEW_TYPE, value.name).apply()
    }

    fun setDownloadedDrillDownSongsViewType(value: LibraryViewType) {
        downloadedDrillDownSongsViewType.value = value
        prefs.edit().putString(KEY_DOWNLOADED_DRILLDOWN_SONGS_VIEW_TYPE, value.name).apply()
    }


    fun setFolderBlacklisted(folderPath: String, blacklisted: Boolean) {
        val normalized = normalizeOptionalFolderPath(folderPath) ?: return
        val currentBlacklisted = blacklistedFolders.value
        val currentIncluded = includedFolderOverrides.value
        val updatedBlacklisted: Set<String>
        val updatedIncluded: Set<String>
        if (blacklisted) {
            updatedBlacklisted = currentBlacklisted + normalized
            // Excluding a parent should continue to exclude its whole subtree.
            updatedIncluded = currentIncluded.filterNot { it == normalized || it.startsWith("$normalized/") }.toSet()
        } else {
            updatedBlacklisted = currentBlacklisted - normalized
            // A child can now opt back in even if one of its ancestors remains excluded.
            updatedIncluded = currentIncluded + normalized
        }
        if (updatedBlacklisted == currentBlacklisted && updatedIncluded == currentIncluded) return

        blacklistedFolders.value = updatedBlacklisted
        includedFolderOverrides.value = updatedIncluded
        prefs.edit()
            .putStringSet(KEY_BLACKLISTED_FOLDERS, updatedBlacklisted)
            .putStringSet(KEY_INCLUDED_FOLDER_OVERRIDES, updatedIncluded)
            .apply()
        localFolderFilterRevision.value += 1L
    }

    fun isFolderBlacklisted(folderPath: String?): Boolean {
        if (folderPath.isNullOrBlank()) return false
        val normalized = normalizeOptionalFolderPath(folderPath) ?: return false
        var closestInclusion = -1
        for (included in includedFolderOverrides.value) {
            if ((normalized == included || normalized.startsWith("$included/")) && included.length > closestInclusion) {
                closestInclusion = included.length
            }
        }
        var closestExclusion = -1
        for (excluded in blacklistedFolders.value) {
            if ((normalized == excluded || normalized.startsWith("$excluded/")) && excluded.length > closestExclusion) {
                closestExclusion = excluded.length
            }
        }
        return when {
            closestExclusion < 0 -> false
            closestInclusion < 0 -> true
            closestExclusion >= closestInclusion -> true
            else -> false
        }
    }

    fun setHomeFolderExcluded(folderPath: String, excluded: Boolean) {
        val normalized = normalizeFolderPath(folderPath)
        if (normalized.isBlank()) return
        val current = homeExcludedFolders.value
        val updated = if (excluded) {
            // Keep child choices so disabling a parent restores their previous state.
            current + normalized
        } else {
            current - normalized
        }
        homeExcludedFolders.value = updated
        prefs.edit().putStringSet(KEY_HOME_EXCLUDED_FOLDERS, updated).apply()
    }

    /** True when this directory or one of its parent directories is excluded from Home. */
    fun isHomeFolderExcluded(folderPath: String?): Boolean {
        if (folderPath.isNullOrBlank()) return false
        val normalized = normalizeFolderPath(folderPath)
        return homeExcludedFolders.value.any { excluded ->
            normalized == excluded || normalized.startsWith("$excluded/")
        }
    }

    /** True when an ancestor is excluded, so its inherited state can be shown without a redundant toggle. */
    fun isHomeFolderExcludedByParent(folderPath: String?): Boolean {
        if (folderPath.isNullOrBlank()) return false
        val normalized = normalizeFolderPath(folderPath)
        return homeExcludedFolders.value.any { excluded ->
            normalized.startsWith("$excluded/")
        }
    }

    private fun normalizeFolderPath(folderPath: String): String =
        folderPath.replace('\\', '/').trimEnd('/').lowercase(Locale.ROOT)

    private fun normalizeOptionalFolderPath(folderPath: String?): String? = folderPath
        ?.replace('\\', '/')
        ?.trimEnd('/')
        ?.lowercase(Locale.ROOT)
        ?.takeIf(String::isNotBlank)

    private fun readLocalMusicSort(key: String): LocalMusicSort =
        prefs.getString(key, null)
            ?.let { saved -> LocalMusicSort.entries.firstOrNull { it.name == saved } }
            ?: LocalMusicSort.TITLE_ASC

    private fun readArtistSort(key: String): ArtistSort =
        prefs.getString(key, null)
            ?.let { saved -> ArtistSort.entries.firstOrNull { it.name == saved } }
            ?: ArtistSort.MOST_SONGS

    private fun readCollectionSort(key: String): CollectionSort =
        prefs.getString(key, null)
            ?.let { saved -> CollectionSort.entries.firstOrNull { it.name == saved } }
            ?: CollectionSort.TITLE_ASC

    private fun readManualOrder(key: String): List<String> = prefs.getString(key, null)
        ?.let { raw ->
            runCatching {
                val json = JSONArray(raw)
                (0 until json.length()).asSequence()
                    .mapNotNull { json.optString(it).takeIf(String::isNotBlank) }
                    .distinct()
                    .take(MAX_MANUAL_ORDER_KEYS)
                    .toList()
            }.getOrNull()
        }.orEmpty()

    private fun readLibraryViewType(key: String, default: LibraryViewType = LibraryViewType.LIST): LibraryViewType =
        prefs.getString(key, null)
            ?.let { saved -> LibraryViewType.entries.firstOrNull { it.name == saved } }
            ?: default

    /**
     * Pins or unpins [browseId], returning whether it is pinned afterwards.
     *
     * Pinning past [MAX_PINNED_PLAYLISTS] is refused rather than evicting the
     * oldest pin: a silent swap would mean a playlist someone pinned on purpose
     * disappears from the row without them ever having touched it, the moment
     * they pin a sixth. Unpinning always succeeds.
     */
    fun togglePinnedPlaylist(browseId: String): Boolean {
        val current = pinnedPlaylists.value
        val updated = when {
            browseId in current -> current - browseId
            current.size >= MAX_PINNED_PLAYLISTS -> return false
            else -> current + browseId
        }
        pinnedPlaylists.value = updated
        prefs.edit().putString(KEY_PINNED_PLAYLISTS, updated.joinToString(",")).apply()
        return browseId in updated
    }

    private fun readDetailSongSorts(): Map<String, SongSort> =
        prefs.getString(KEY_DETAIL_SONG_SORTS, null)
            ?.split(",")
            ?.mapNotNull { entry ->
                val id = entry.substringBefore('=', "")
                val sort = SongSort.entries.firstOrNull { it.name == entry.substringAfter('=', "") }
                if (id.isBlank() || sort == null) null else id to sort
            }
            ?.toMap()
            ?: emptyMap()

    private fun readPinnedPlaylists(): List<String> {
        val stored = prefs.getString(KEY_PINNED_PLAYLISTS, null) ?: return emptyList()
        return stored.split(",").filter { it.isNotBlank() }
    }

    /** Forgets the account: token and cached profile. */
    fun clearDiscordAccount() {
        setDiscordToken("")
        setDiscordAccount("", "", null)
    }

    // ── Backup ──────────────────────────────────────────────────────────────

    /**
     * Every stored preference, for an export.
     *
     * Read off the preference file wholesale rather than assembled from the
     * flows above, so a setting added in a later build is in the backup the day
     * it is added instead of the day somebody remembers to list it here. What is
     * *left out* is therefore the part worth stating explicitly, and it is
     * [SECRETS], [PROFILE_DATA], and [DEVICE_LOCAL]. Credentials stay on the
     * device because an exported file may be shared. Non-secret integration
     * preferences, including scrobbling and Discord presence options, are
     * included with the rest of the settings. Resonance's user-configured
     * destination and account are profile-scoped and stay on this device, so
     * a backup cannot redirect its protected API key to another server.
     *
     * The Discord token is not here for the same reason and one more: it never
     * reaches this file. It lives in the encrypted store — see [AuthStore] — and
     * so does the YouTube cookie, which means neither can be exported by
     * accident.
     */
    fun exportPrefs(): Map<String, Any?> {
        if (!this::prefs.isInitialized) return emptyMap()
        return prefs.all.filterKeys {
            it !in SECRETS &&
                it !in PROFILE_DATA &&
                it !in DEVICE_LOCAL &&
                it !in OBSOLETE_ONLINE_KEYS
        }
    }

    /**
     * Replaces the portable preferences with [values] and re-reads them.
     *
     * A replace, not a merge: a partial restore leaves a device holding half of
     * one configuration and half of another, which is the one outcome nobody
     * asked for. Credentials, account identity, and device-local data survive
     * untouched; a backup never contains those values and cannot sign the user
     * out or replace the identity already on this device.
     */
    fun importPrefs(values: Map<String, Any?>) {
        if (!this::prefs.isInitialized) return
        val kept = prefs.all.filterKeys { it in PROFILE_DATA || it in DEVICE_LOCAL }
        prefs.edit().apply {
            clear()
            val incoming = values.filterKeys {
                it !in SECRETS &&
                    it !in PROFILE_DATA &&
                    it !in DEVICE_LOCAL &&
                    it !in OBSOLETE_ONLINE_KEYS
            }
            (kept + incoming).forEach { (key, value) ->
                when (value) {
                    is Boolean -> putBoolean(key, value)
                    is Int -> putInt(key, value)
                    is Long -> putLong(key, value)
                    is Float -> putFloat(key, value)
                    is String -> putString(key, value)
                    is Set<*> -> putStringSet(key, value.filterIsInstance<String>().toSet())
                    else -> Unit
                }
            }
        }.apply()
        reload()
    }

    /**
     * Preferences an export must not carry — credentials, not configuration.
     * See [exportPrefs].
     */
    private val SECRETS = setOf(
        KEY_LASTFM_SESSION_KEY,
        KEY_LASTFM_API_KEY,
        KEY_LASTFM_SECRET,
        KEY_LISTENBRAINZ_TOKEN,
        KEY_RESONANCE_API_KEY,
        KEY_SPOTIFY_SPDC_TOKEN,
        KEY_WEBDAV_USERNAME,
        KEY_WEBDAV_PASSWORD,
        KEY_SMB_USERNAME,
        KEY_SMB_PASSWORD,
        KEY_PROXY_PASSWORD,
    )

    /** Account identity and authenticated server destinations stay on this device. */
    private val PROFILE_DATA = setOf(
        KEY_LASTFM_USERNAME,
        KEY_RESONANCE_SERVER,
        KEY_RESONANCE_USERNAME,
        KEY_RESONANCE_ENABLED,
        KEY_RESONANCE_PRIMARY_ARTIST_ONLY,
        KEY_DISCORD_USERNAME,
        KEY_DISCORD_NAME,
        KEY_DISCORD_AVATAR,
    )

    /**
     * Preferences that describe *this device* rather than this configuration,
     * and so are neither exported nor overwritten by an import.
     */
    private val DEVICE_LOCAL = setOf(
        "downloaded_tracks",
        "downloaded_tracks_metadata",
        "downloaded_collections",
        KEY_LAST_VERSION_CODE,
        KEY_LOCAL_MUSIC_FOLDER_PATH,
        KEY_LAST_OPENED_FOLDER_PATH,
        KEY_LOCAL_MUSIC_ACCESS_TREE_URI,
        KEY_LOCAL_MUSIC_SCOPE_REQUIRED,
        KEY_ALL_FILES_PERMISSION_ASKED,
        KEY_SCOPED_AUDIO_PERMISSION_MIGRATION_DONE,
        KEY_CD_RIPPING_OUTPUT_TREE_URI,
        KEY_HEADPHONE_BURN_IN_MUSIC_URI,
        KEY_DOWNLOAD_DESTINATION_TREE_URI,
        KEY_FAVORITE_PLAYLIST_COVER_URI,
        KEY_FAVORITE_PLAYLIST_LOGO_URI,
        // Remote endpoints and executable/integration switches stay bound to
        // this device. Restoring them from an untrusted backup could combine
        // the local encrypted credentials with an attacker-controlled server.
        KEY_WEBDAV_URL,
        KEY_SMB_HOST,
        KEY_SMB_SHARE,
        KEY_SMB_BASE_PATH,
        KEY_LYRICS_EXTENSION_REPO_URL,
        KEY_LYRICS_EXTENSIONS_ENABLED,
        KEY_LYRICS_AUTO_UPDATE,
        KEY_LAST_LYRICS_EXTENSION_SYNC,
        KEY_DLNA_RENDERER_ENABLED,
        KEY_DLNA_RENDERER_WARNING_ACKNOWLEDGED,
        KEY_SIGNATURE_API_ENABLED,
        KEY_SIGNATURE_API_URL,
        KEY_PROXY_ENABLED,
        KEY_PROXY_PROTOCOL,
        KEY_PROXY_HOST,
        KEY_PROXY_PORT,
        KEY_PROXY_USERNAME,
        KEY_SECURE_DNS_MODE,
        KEY_SECURE_DNS_CUSTOM_URL,
    )

    private val OBSOLETE_ONLINE_KEYS = setOf(
        // Removed cleartext transport opt-ins must not be resurrected by an
        // imported backup, even though current code no longer reads them.
        // Keeping them on this deny-list also protects future migrations from
        // accidentally re-introducing the old insecure behavior.
        "cleartext_http_allowed",
        "webdav_allow_http",
        "audio_quality",
        "audio_quality_wifi",
        "audio_quality_cellular",
        "audio_quality_download",
        "wifi_only_downloads",
        "export_downloads",
        "lossless_audio",
        "audio_cache_limit_bytes",
        "animated_canvas",
        "canvas_over_cellular",
        "lyrics_sourceOrder",
        "downloaded_tracks",
        "downloaded_tracks_metadata",
        "downloaded_collections",
    )

    const val DEFAULT_CACHE_LIMIT_BYTES = 512L * 1024 * 1024
    const val MAX_CACHE_LIMIT_BYTES = 10L * 1024 * 1024 * 1024

    private const val DEFAULT_PERFORMANCE_REFRESH_RATE = 120
    private const val MAX_LYRICS_TRANSPORT_CONTROL_SIZE = 64f
    const val MAX_CROSSFADE_DURATION_MS = 12_000
    const val MAX_CROSSFADE_SECONDS = MAX_CROSSFADE_DURATION_MS / 1000
    const val MAX_HEADPHONE_BURN_IN_DURATION_MINUTES = 6_000
    const val MAX_RECENT_PLAY_THRESHOLD_SECONDS = 300
    private const val DEFAULT_RECENT_PLAY_THRESHOLD_SECONDS = 30
    const val MIN_LOCAL_MUSIC_DURATION_SECONDS = 0
    const val MAX_LOCAL_MUSIC_DURATION_SECONDS = 300

    private fun normalizeResamplerCutoffHz(value: Int): Int =
        if (value <= 0) 0 else value.coerceIn(8_000, 22_000)

    private fun normalizePerformanceRefreshRate(value: Int): Int =
        value.takeIf { it in 50..240 } ?: DEFAULT_PERFORMANCE_REFRESH_RATE

    private const val KEY_QUALITY_LEGACY = "audio_quality"
    private const val KEY_QUALITY_WIFI = "audio_quality_wifi"
    private const val KEY_QUALITY_CELLULAR = "audio_quality_cellular"
    private const val KEY_QUALITY_DOWNLOAD = "audio_quality_download"
    private const val KEY_WIFI_ONLY_DOWNLOADS = "wifi_only_downloads"
    private const val KEY_EXPORT_DOWNLOADS = "export_downloads"
    private const val KEY_DOWNLOAD_STORAGE_MODE = "download_storage_mode"
    private const val KEY_DOWNLOAD_DESTINATION_TREE_URI = "download_destination_tree_uri"
    private const val KEY_LOSSLESS = "lossless_audio"
    private const val KEY_SKIP_SILENCE = "skip_silence"
    private const val KEY_AUDIO_OFFLOAD_ENABLED = "audio_offload_enabled"
    private const val KEY_CROSSFADE_SECONDS = "crossfade_seconds"
    private const val KEY_CROSSFADE_DURATION_MS = "crossfade_duration_ms"
    private const val KEY_AB_REPEAT_ENABLED = "ab_repeat_enabled"
    private const val KEY_CD_RIPPING_OUTPUT_TREE_URI = "cd_ripping_output_tree_uri"
    private const val KEY_CD_RIPPING_RETRIES = "cd_ripping_retries"
    private const val KEY_CD_RIPPING_SPEED_X = "cd_ripping_speed_x"
    private const val KEY_CD_RIPPING_FORMAT = "cd_ripping_format"
    private const val KEY_CD_RIPPING_VERIFY = "cd_ripping_verify_reads"
    private const val KEY_CD_RIPPING_FILENAME_TEMPLATE = "cd_ripping_filename_template"
    private const val KEY_HEADPHONE_BURN_IN_ENABLED = "headphone_burn_in_enabled"
    private const val KEY_HEADPHONE_BURN_IN_DURATION_MINUTES = "headphone_burn_in_duration_minutes"
    private const val KEY_HEADPHONE_BURN_IN_SOURCE = "headphone_burn_in_source"
    private const val KEY_HEADPHONE_BURN_IN_MUSIC_URI = "headphone_burn_in_music_uri"
    private const val KEY_SMART_FADE = "smart_fade_enabled"
    private const val KEY_AUTOMIX_PERFORMANCE_MODE = "automix_performance_mode"
    private const val KEY_RESAMPLER_CUTOFF_HZ = "resampler_cutoff_hz"
    private const val KEY_OUTPUT_PCM_MODE = "output_pcm_mode"
    private const val KEY_BIT_PERFECT_PLAYBACK = "bit_perfect_playback"
    private const val KEY_BIT_PERFECT_MODE = "bit_perfect_mode"
    private const val KEY_USB_ALLOW_FIXED_VOLUME = "usb_allow_fixed_volume"
    private const val KEY_CONVERT_FOR_LIMITED_DAC = "convert_for_limited_dac"
    private const val KEY_SIGNATURE_API_ENABLED = "artist_signature_api_enabled"
    private const val KEY_SIGNATURE_API_URL = "artist_signature_api_url"
    private const val KEY_LOAD_ONLINE_ARTWORK_FOR_LOCAL_ARTISTS = "load_online_artwork_for_local_artists"
    private const val KEY_LOAD_ONLINE_ARTWORK_FOR_SEARCH_ARTISTS = "load_online_artwork_for_search_artists"
    private const val KEY_PREFER_USB_DAC = "prefer_usb_dac"
    private const val KEY_SPEAKER_PLAYBACK_ALLOWED = "speaker_playback_allowed"
    private const val KEY_AUTO_PLAY_ON_HEADPHONE_CONNECT = "auto_play_on_headphone_connect"
    private const val KEY_BLUETOOTH_BUTTON_ACTION = "bluetooth_button_action"
    private const val KEY_DOLBY_ATMOS = "dolby_atmos"
    private const val KEY_DIRAC_AUDIO_ENABLED = "dirac_audio_enabled"
    private const val KEY_DIRAC_AUDIO_PRESET = "dirac_audio_preset"
    private const val KEY_SPATIAL_AUDIO = "spatial_audio"
    private const val KEY_SURROUND_360 = "surround_360_enabled"
    private const val KEY_PANORAMA_360 = "panorama_360_enabled"
    private const val KEY_STEREO_WIDTH_ENABLED = "stereo_width_enabled"
    private const val KEY_STEREO_WIDTH_PERCENT = "stereo_width_percent"
    private const val KEY_CROSSFEED_ENABLED = "crossfeed_enabled"
    private const val KEY_KARAOKE_CENTER_CANCELLATION_ENABLED = "karaoke_center_cancellation_enabled"
    private const val KEY_KARAOKE_VOCAL_REDUCTION_PERCENT = "karaoke_vocal_reduction_percent"
    private const val KEY_KARAOKE_INSTRUMENT_LEVEL_PERCENT = "karaoke_instrument_level_percent"
    private const val KEY_SPEED = "playback_speed"
    private const val KEY_PITCH = "playback_pitch"
    private const val KEY_THEME = "theme_mode"
    private const val KEY_THEME_MATCHES_ARTWORK = "theme_matches_artwork"
    private const val KEY_CUSTOM_THEME_IMAGE_URI = "custom_theme_image_uri"
    private const val KEY_MATCH_BUTTON_ACCENT_TO_ARTWORK = "match_button_accent_to_artwork"
    private const val KEY_MINI_PLAYER_ARTWORK_COLOR = "mini_player_artwork_color"
    private const val KEY_MINI_PLAYER_PLAYER_BACKGROUND_COLOR = "mini_player_player_background_color"
    private const val KEY_NAVIGATION_BAR_MATCHES_MINI_PLAYER_COLOR = "navigation_bar_matches_mini_player_color"
    private const val KEY_NAVIGATION_BAR_PLAYER_BACKGROUND_COLOR = "navigation_bar_player_background_color"
    private const val KEY_FORCE_WHITE_NAVIGATION_BAR = "force_white_navigation_bar"
    private const val KEY_MINI_PLAYER_ARTWORK_OUTLINE = "mini_player_artwork_outline"
    private const val KEY_MINI_PLAYER_PREVIOUS_BUTTON = "mini_player_previous_button"
    private const val KEY_MINI_PLAYER_DOUBLE_ARROW_SKIP_BUTTONS = "mini_player_double_arrow_skip_buttons"
    private const val KEY_PLAYER_SKIP_BUTTONS_MATCH_MINI_PLAYER = "player_skip_buttons_match_mini_player"
    private const val KEY_REPEAT_BUTTON_REFERENCE_ICON = "repeat_button_reference_icon"
    private const val KEY_MINI_PLAYER_SWIPE_CHANGES_TRACK = "mini_player_swipe_changes_track"
    private const val KEY_MINI_PLAYER_SWIPE_UP_EXPANDS = "mini_player_swipe_up_expands"
    private const val KEY_MINI_PLAYER_SWIPE_DOWN_DISMISSES = "mini_player_swipe_down_dismisses"
    private const val KEY_LOCK_BOTTOM_BAR_EXPANDED = "lock_bottom_bar_expanded"
    private const val KEY_GRID_COLUMNS_PREFIX = "grid_columns_"
    private const val KEY_GRID_TITLE_OVERLAY = "grid_title_overlay"
    private const val KEY_HIDE_LIBRARY_GRID_PLAY_BUTTON = "hide_library_grid_playlist_play_button"
    private const val KEY_HIDE_LIBRARY_NEW_PLAYLIST_TAP_LABEL = "hide_library_new_playlist_tap_label"
    private const val KEY_FROSTED_LIBRARY_NEW_PLAYLIST_MENU = "frosted_library_new_playlist_menu"
    private const val KEY_FROSTED_LIBRARY_OVERFLOW_MENU = "frosted_library_overflow_menu"
    private const val KEY_SHOW_SONG_RECOGNITION_ICON = "show_song_recognition_icon"
    private const val KEY_FAVORITE_PLAYLIST_COVER_URI = "favorite_playlist_cover_uri"
    private const val KEY_FAVORITE_PLAYLIST_LOGO_URI = "favorite_playlist_logo_uri"
    private const val KEY_LIBRARY_GRID_PLAYLIST_MENU_ARTWORK_COLOR = "library_grid_playlist_menu_artwork_color"
    private const val KEY_ADD_TO_PLAYLIST_MENU_ARTWORK_COLOR = "add_to_playlist_menu_artwork_color"
    private const val KEY_CUSTOM_FONT_PATH = "custom_font_path"
    private const val KEY_CUSTOM_FONT_NAME = "custom_font_name"
    private const val KEY_PLAYER_LYRICS_CUSTOM_FONT_ENABLED = "player_lyrics_custom_font_enabled"
    private const val KEY_PLAYER_LYRICS_CUSTOM_FONT_PATH = "player_lyrics_custom_font_path"
    private const val KEY_PLAYER_LYRICS_CUSTOM_FONT_NAME = "player_lyrics_custom_font_name"
    private const val KEY_WIDGET_CUSTOM_FONT_ENABLED = "widget_custom_font_enabled"
    private const val KEY_WIDGET_LIQUID_GLASS = "widget_liquid_glass"
    private const val KEY_WIDGET_FONT_FAMILY = "widget_font_family"
    private const val KEY_WIDGET_TEXT_COLOR_HEX = "widget_text_color_hex"
    private const val KEY_PLAYLIST_TRACK_MENU_ARTWORK_COLOR = "playlist_track_menu_artwork_color"
    private const val KEY_PLAYLIST_PLAYBACK_SETTINGS_ARTWORK_COLOR = "playlist_playback_settings_artwork_color"
    private const val KEY_PLAYER_TITLE_FONT_SIZE_SP = "player_title_font_size_sp"
    private const val KEY_PLAYER_ARTIST_FONT_SIZE_SP = "player_artist_font_size_sp"
    private const val KEY_PLAYER_PLAY_PAUSE_ICON_SIZE_DP = "player_play_pause_icon_size_dp"
    private const val KEY_PLAYER_PLAY_PAUSE_CORNER_RADIUS_PERCENT = "player_play_pause_corner_radius_percent"
    private const val KEY_PLAYER_PLAY_PAUSE_ANIMATION = "player_play_pause_animation"
    private const val KEY_PLAYER_SKIP_ANIMATIONS = "player_skip_animations"
    private const val KEY_PLAYER_TRANSPORT_BUTTON_SPACING_DP = "player_transport_button_spacing_dp"
    private const val KEY_PLAYER_ACTION_BUTTON_SPACING_DP = "player_action_button_spacing_dp"
    private const val KEY_PLAYER_QUEUE_RAINBOW_BACKDROP = "player_queue_rainbow_backdrop"
    private const val KEY_COLLECTION_QUEUE_RAINBOW_BACKDROP = "collection_queue_rainbow_backdrop"
    private const val KEY_PLAYER_SIDE_CONTROL_SCALE = "player_side_control_scale"
    private const val KEY_PLAYER_OUTER_ACTION_CONTROL_SCALE = "player_outer_action_control_scale"
    private const val KEY_PLAYER_CONTROLS_RAISE_DP = "player_controls_raise_dp"
    private const val KEY_PLAYER_SEEK_BAR_VERTICAL_OFFSET_DP = "player_seek_bar_vertical_offset_dp"
    private const val KEY_PLAYER_LYRICS_STRIP_VERTICAL_OFFSET_DP = "player_lyrics_strip_vertical_offset_dp"
    private const val KEY_PLAYER_TRANSPORT_VERTICAL_OFFSET_DP = "player_transport_vertical_offset_dp"
    private const val KEY_PLAYER_BOTTOM_ACTIONS_VERTICAL_OFFSET_DP = "player_bottom_actions_vertical_offset_dp"
    private const val KEY_HIDE_PLAYLIST_PLAY_BUTTON_LABEL = "hide_playlist_play_button_label"
    private const val KEY_WHITE_COLLECTION_PLAY_BUTTON = "white_collection_play_button"
    private const val KEY_PLAYLIST_DETAIL_LIQUID_GLASS_BUTTONS = "playlist_detail_liquid_glass_buttons"
    private const val KEY_PLAYLIST_DETAIL_PLAY_BUTTON_SCALE = "playlist_detail_play_button_scale"
    private const val KEY_ALBUM_DETAIL_PLAY_BUTTON_SCALE = "album_detail_play_button_scale"
    private const val KEY_PLAYLIST_PLAYBACK_SETTINGS_SORT_STYLE = "playlist_playback_settings_sort_style"
    private const val KEY_PLAYLIST_TRACK_MENU_SORT_STYLE = "playlist_track_menu_sort_style"
    private const val KEY_PLAYER_DETAILS_MENU_SORT_STYLE = "player_details_menu_sort_style"
    /** Legacy boolean retained only to migrate users' previous size selection. */
    private const val KEY_PLAYLIST_DETAIL_LARGE_PLAY_BUTTON = "playlist_detail_large_play_button"
    private const val KEY_PLAYLIST_ARTWORK_BRIGHTNESS = "playlist_artwork_brightness"
    private const val KEY_PLAYLIST_ARTWORK_VIBRANCY = "playlist_artwork_vibrancy"
    private const val KEY_HIDE_AUTOPLAY_QUEUE_DESCRIPTION = "hide_autoplay_queue_description"
    private const val KEY_HIDE_AUTOPLAY_QUEUE_SECTION = "hide_autoplay_queue_section"
    private const val KEY_SHOW_PLAYER_TOP_GRABBER = "show_player_top_grabber"
    private const val KEY_WHITE_COLLECTION_ACTION_BUTTONS = "white_collection_action_buttons"
    private const val KEY_SETTINGS_TOP_BAR_MORE_ICON = "settings_top_bar_more_icon"
    private const val KEY_ROOT_TAB_FLOATING_SETTINGS_ONLY = "root_tab_floating_settings_only"
    private const val KEY_ROOT_TAB_LARGE_HEADER = "root_tab_large_header"
    private const val KEY_ROOT_TAB_LABELS_ENGLISH = "root_tab_labels_english"
    private const val KEY_HOME_TAB_TITLE_MODE = "home_tab_title_mode"
    private const val KEY_HIDE_SETTINGS_ICON_ON_SCROLL = "hide_settings_icon_on_scroll"
    private const val KEY_PIN_MUSIC_LIBRARY_TOP_BAR = "pin_music_library_top_bar"
    private const val KEY_MUSIC_LIBRARY_TOP_BAR_HIDDEN_UNTIL_TOP = "music_library_top_bar_hidden_until_top"
    private const val KEY_STOP_LIBRARY_AT_SCROLL_BOUNDS = "stop_library_at_scroll_bounds"
    private const val KEY_HIDE_LOCAL_QUICK_SEARCH = "hide_local_quick_search"
    private const val KEY_TABLET_LYRICS_BESIDE_PLAYER = "tablet_lyrics_beside_player"
    private const val KEY_SAVED_YOUTUBE_COLLECTIONS = "saved_youtube_music_collections"
    private const val MAX_SAVED_YOUTUBE_COLLECTIONS = 500
    private const val KEY_PARAMETRIC_EQ_ENABLED = "parametric_eq_enabled"
    private const val KEY_TPDF_DITHER_ENABLED = "tpdf_dither_enabled"
    private const val KEY_PARAMETRIC_EQ_BANDS = "parametric_eq_bands"
    private const val KEY_PARAMETRIC_EQ_CONFIG_JSON = "parametric_eq_config_json"
    private const val KEY_PARAMETRIC_EQ_PRESETS_JSON = "parametric_eq_presets_json"
    private const val KEY_PARAMETRIC_EQ_SEEDED_SAMPLE = "parametric_eq_seeded_sample"
    private const val BUNDLED_EEL_ASSET_PATH = "eq/upper 6kHz no touch ig955 eq_swap.eel"
    private const val MAX_SAVED_PARAMETRIC_EQ_PRESETS = 32
    private const val MAX_PARAMETRIC_EQ_PRESET_NAME_LENGTH = 80
    private const val KEY_EQUALIZER_BALANCE = "equalizer_balance"
    private const val KEY_CHANNEL_SWAP_ENABLED = "channel_swap_enabled"
    private const val KEY_REVERB_ENABLED = "reverb_enabled"
    private const val KEY_REVERB_AMOUNT = "reverb_amount"
    private const val KEY_LAUNCHER_ICON = "launcher_icon"
    private const val KEY_FROSTED_QUEUE_MANAGER = "frosted_queue_manager"
    private const val KEY_PLAYER_DETAILS_MENU_GLASS = "player_details_menu_glass"
    private const val KEY_QUEUE_ARTWORK_MODE = "queue_artwork_mode"
    private const val KEY_QUEUE_MANAGER_ORIGINAL_MENU_COLORS = "queue_manager_original_menu_colors"
    private const val KEY_FROSTED_PLAYER_DETAILS = "frosted_player_details"
    private const val KEY_PLAYER_POPUPS_ARTWORK_COLOR = "player_popups_artwork_color"
    private const val KEY_PLAYER_MENUS_PLAYER_BACKGROUND_COLOR = "player_menus_player_background_color"
    // Keep the existing key so the option retains its value across the 2.9.8 correction.
    private const val KEY_PLAYER_POPUP_HANDLES_HIDDEN = "clip_player_popup_handles"
    private const val KEY_DETAILS_SHEET_ARTWORK_BACKDROP = "details_sheet_artwork_backdrop"
    private const val KEY_TAG_EDITOR_ARTWORK_COLOR = "tag_editor_artwork_color"
    private const val KEY_SHOW_EMBEDDED_COMMENT = "show_embedded_comment"
    private const val KEY_QUEUE_MANAGER_EQUALS_ICON = "queue_manager_equals_icon"
    private const val KEY_HIDE_QUEUE_LABEL = "hide_queue_label"
    private const val KEY_QUEUE_HEADING_MUSIC_NOTE_ICON = "queue_heading_music_note_icon"
    private const val KEY_QUEUE_HEADING_ITALIC_PLAY_QUEUE = "queue_heading_italic_play_queue"
    private const val KEY_QUEUE_CLEAR_TRASH_ICON = "queue_clear_trash_icon"
    private const val KEY_QUEUE_SHOW_SHUFFLE_CONTROL = "queue_show_shuffle_control"
    private const val KEY_QUEUE_SHOW_REPEAT_CONTROL = "queue_show_repeat_control"
    private const val KEY_QUEUE_SHOW_AUTOMIX_CONTROL = "queue_show_automix_control"
    private const val KEY_QUEUE_SHOW_AUTOPLAY_CONTROL = "queue_show_autoplay_control"
    private const val KEY_HIDE_EXPLICIT_BADGE = "hide_explicit_badge"
    private const val KEY_HIDE_PLAYBACK_TUNING_TITLE = "hide_playback_tuning_title"
    private const val KEY_REDESIGNED_SAVED_QUEUE_MANAGER = "redesigned_saved_queue_manager"
    private const val KEY_HIDE_SAVED_QUEUE_HEADING = "hide_saved_queue_heading"
    private const val KEY_HIDE_SAVED_QUEUES_HEADING = "hide_saved_queues_heading"
    private const val KEY_HIDE_QUEUE_MANAGER_TITLE = "hide_queue_manager_title"
    private const val KEY_PAXSENIX_API_KEY = "paxsenix_api_key"
    private const val KEY_PLAYBACK_TUNING_THIN_SLIDERS = "playback_tuning_thin_sliders"
    private const val KEY_AUTOPLAY = "autoplay"
    private const val KEY_AUTOPLAY_SOURCE = "autoplay_source"
    private const val KEY_AUTOPLAY_LAST_SOURCE = "autoplay_last_source"
    private const val KEY_LYRICS_AUTO_STRICTNESS = "lyrics_auto_strictness"
    private const val KEY_VOLUME_HANDOFF = "volume_handoff"
    private const val KEY_SHUFFLE_ENABLED = "shuffle_enabled"
    private const val KEY_WEIGHTED_SHUFFLE_ENABLED = "weighted_shuffle_enabled"
    private const val KEY_AUDIO_FOCUS_LEVEL = "audio_focus_level"
    private const val KEY_REPEAT_MODE = "repeat_mode"
    private const val KEY_RESTART_QUEUE_WHEN_ENDED = "restart_queue_when_ended"
    private const val KEY_ADVANCE_QUEUE_WHEN_REPEAT_OFF = "advance_queue_when_repeat_off"
    private const val KEY_MEDIA_CONTROL_FAVORITE_USES_STAR = "media_control_favorite_uses_star"
    private const val KEY_MEDIA_CONTROL_SECONDARY_ACTION = "media_control_secondary_action"
    private const val KEY_HIDE_MEDIA_CONTROL_CUSTOM_ACTIONS = "hide_media_control_custom_actions"
    private const val KEY_NERD_STATS = "show_nerd_stats"
    private const val KEY_SHOW_BEST_PART = "show_best_part"
    private const val KEY_NERD_STATS_ALWAYS_ON_ARTWORK = "nerd_stats_always_on_artwork"
    private const val KEY_CACHE_LIMIT = "audio_cache_limit_bytes"
    private const val KEY_REDUCE_ANIMATION = "reduce_animation"
    private const val KEY_PLAYER_ARTWORK_TRANSITION = "player_artwork_transition"
    private const val KEY_ANIMATE_FULL_SCREEN_ARTWORK_ON_TRACK_CHANGE = "animate_full_screen_artwork_on_track_change"
    private const val KEY_WALKMAN_PLAYER_STYLE = "walkman_player_style"
    private const val KEY_RETRO_PLAYER_MODE = "retro_player_mode"
    private const val KEY_NOW_PLAYING_SKIN = "now_playing_skin"
    private const val KEY_RETRO_PLAYER_BACKGROUND = "retro_player_background"
    private const val KEY_PILL_MOTION_STYLE = "pill_motion_style"
    private const val KEY_HIGH_PERFORMANCE_MODE = "high_performance_mode"
    private const val KEY_PERFORMANCE_REFRESH_RATE = "performance_refresh_rate"
    private const val KEY_STOP_ON_TASK_REMOVED = "stop_on_task_removed"
    private const val KEY_HIDE_VOLUME_BAR = "hide_volume_bar"
    private const val KEY_EXPAND_FULLSCREEN_ARTWORK_WHEN_VOLUME_HIDDEN = "expand_fullscreen_artwork_when_volume_hidden"
    private const val KEY_HIDE_RADIO_PLAYBACK_BAR = "hide_radio_playback_bar"
    private const val KEY_HIDE_RADIO_TOP_LABELS = "hide_radio_top_labels"
    private const val KEY_PLAYER_SEEK_BAR_THICKNESS_DP = "player_seek_bar_thickness_dp"
    private const val KEY_PLAYER_VOLUME_BAR_THICKNESS_DP = "player_volume_bar_thickness_dp"
    private const val KEY_PLAYER_VOLUME_BAR_VERTICAL_OFFSET_DP = "player_volume_bar_vertical_offset_dp"
    private const val KEY_SWIPE_TO_PLAY_NEXT = "swipe_to_play_next"
    private const val KEY_DONT_REPEAT_SUGGESTIONS = "dont_repeat_suggestions"
    private const val KEY_REDUCE_BLUR = "reduce_dynamic_blur"
    private const val KEY_LIQUID_GLASS = "liquid_glass"
    private const val KEY_LIQUID_GLASS_LEGACY = "liquid_glass_legacy"
    private const val KEY_LIQUID_GLASS_APPLE = "liquid_glass_apple"
    private const val KEY_DLNA_RENDERER_ENABLED = "dlna_renderer_enabled"
    private const val KEY_DLNA_RENDERER_WARNING_ACKNOWLEDGED = "dlna_renderer_warning_acknowledged"
    private const val KEY_ANALOG_DIGITAL_PEAK_METER = "show_analog_digital_peak_meter"
    private const val KEY_SPECTRUM_ANALYZER = "show_spectrum_analyzer"
    private const val KEY_MILKDROP_VISUALIZER = "milkdrop_visualizer_enabled"
    private const val KEY_CLASSIC_NAV_BAR = "classic_nav_bar"
    private const val KEY_SETTINGS_HIERARCHICAL_NAVIGATION = "settings_hierarchical_navigation"
    private const val KEY_SETTINGS_BITCHORD_CATEGORY_STYLE = "settings_bitchord_category_style"
    private const val KEY_HIDE_NAVIGATION_BAR_LABELS = "hide_navigation_bar_labels"
    private const val KEY_MAIN_NAVIGATION_TABS_POPUP = "main_navigation_tabs_popup"
    private const val KEY_LUCIDE_TAB_ICONS = "lucide_tab_icons"
    private const val KEY_VISIBLE_MAIN_NAVIGATION_TABS = "visible_main_navigation_tabs"
    private const val KEY_MAIN_NAVIGATION_TAB_ORDER = "main_navigation_tab_order"
    private const val KEY_HOME_TAB_ORDER_MIGRATED = "home_tab_order_migrated"
    private const val KEY_MAIN_FOLDER_TAB_MIGRATED = "main_folder_tab_migrated"
    private const val KEY_STARTUP_TAB = "startup_tab"
    private const val KEY_SHOW_STATUS_BAR = "show_status_bar"
    private const val KEY_HIDE_STATUS_BAR_IN_LIBRARY_PLAYLISTS = "hide_status_bar_in_library_playlists"
    private const val KEY_SHOW_PLAYER_STATUS_BAR = "show_player_status_bar"
    private const val KEY_SHARE_NOW_PLAYING_SCREENSHOT = "share_now_playing_screenshot"
    private const val KEY_INSTANT_STATUS_BAR_ON_PLAYER_CLOSE = "instant_status_bar_on_player_close"
    private const val KEY_SHOW_NAVIGATION_BAR = "show_navigation_bar"
    private const val KEY_MUSIC_ONLY_DEVICE_MODE = "music_only_device_mode"
    private const val KEY_KEEP_SCREEN_ON = "keep_screen_on"
    private const val KEY_LOCK_SCREEN_PLAYER = "lock_screen_player"
    private const val KEY_LOCK_SCREEN_WHEN_PAUSED = "lock_screen_when_paused"
    private const val KEY_LOCK_SCREEN_LARGE_CLOCK = "lock_screen_large_clock"
    private const val KEY_LOCK_SCREEN_ANIMATED_ARTWORK = "lock_screen_animated_artwork"
    private const val KEY_LOCK_SCREEN_TALL_ARTWORK = "lock_screen_tall_artwork"
    private const val KEY_LOCK_SCREEN_QUICK_ACTIONS = "lock_screen_quick_actions"
    private const val KEY_LOCK_SCREEN_CAMERA_ACTION = "lock_screen_camera_action"
    private const val KEY_LOCK_SCREEN_APPLE_FLASHLIGHT = "lock_screen_apple_flashlight"
    private const val KEY_KEEP_SCREEN_ON_DURING_LYRICS = "keep_screen_on_during_lyrics"
    private const val KEY_SCREEN_ORIENTATION = "screen_orientation_mode"
    private const val KEY_FAVORITE_USES_STAR = "favorite_uses_star"
    private const val KEY_PLAYER_QUICK_ACTIONS = "player_quick_actions"
    private const val KEY_HIDE_PLAYER_QUICK_ACTION_CIRCLES = "hide_player_quick_action_circles"
    private const val KEY_PLAYER_QUICK_ACTION_SCALE = "player_quick_action_scale"
    private const val KEY_PLAYER_QUICK_ACTION_LIQUID_GLASS = "player_quick_action_liquid_glass"
    private const val KEY_HIDE_PLAYER_CONTROL_HIGHLIGHT_CIRCLES = "hide_player_control_highlight_circles"
    private const val KEY_EXTERNAL_MEDIA_CONTROL_ENABLED = "external_media_control_enabled"
    private const val KEY_SPOTIFY_INTEGRATION_ENABLED = "spotify_integration_enabled"
    private const val KEY_DAR_PCM_UPSAMPLING_ENABLED = "dar_pcm_upsampling_enabled"
    private const val KEY_PIONEER_MSR_ENABLED = "pioneer_msr_enabled"
    private const val KEY_DSEE_HX_ENABLED = "dsee_hx_enabled"
    private const val KEY_DSD_PLAYBACK_ENABLED = "dsd_playback_enabled"
    private const val KEY_FFMPEG_UNSUPPORTED_AUDIO_TRANSCODE_ENABLED = "ffmpeg_unsupported_audio_transcode_enabled"
    private const val KEY_IN_APP_VIDEO_PLAYBACK_ENABLED = "in_app_video_playback_enabled"
    private const val KEY_SHOW_VIDEO_AUDIO_VERSION_BUTTON = "show_video_audio_version_button"
    private const val KEY_HIDDEN_PLAYER_DETAILS_ACTIONS = "hidden_player_details_actions"
    private const val KEY_PLAYER_DETAILS_ACTION_ORDER = "player_details_action_order"
    private const val KEY_AUDIO_CUTTER_ENABLED = "audio_cutter_enabled"
    private const val KEY_VOCAL_SEPARATION_ENABLED = "vocal_separation_enabled"
    private const val KEY_ARTWORK_BACKDROP_BLUR_DP = "artwork_backdrop_blur_dp"
    private const val KEY_PERSISTENT_LOCAL_ARTWORK = "persistent_local_artwork"
    private const val KEY_REFRESH_PLAYLIST_TAGS_ON_PULL = "refresh_playlist_tags_on_pull"
    private const val KEY_PLAYLIST_REFRESH_INDICATOR_STYLE = "playlist_refresh_indicator_style"
    private const val KEY_FOLDER_ARTWORK_FALLBACK_MODE = "folder_artwork_fallback_mode"
    private const val KEY_LYRICS_BLUR = "lyrics_blur"
    private const val KEY_LYRICS_BLUR_STRENGTH = "lyrics_blur_strength"
    private const val KEY_PREFER_EMBEDDED_LOCAL_LYRICS = "prefer_embedded_local_lyrics"
    private const val KEY_REMOVE_NETEASE_LYRIC_CREDITS = "remove_netease_lyric_credits"
    private const val KEY_KEEP_JAPANESE_NETEASE_LYRIC_LINES = "keep_japanese_netease_lyric_lines"
    private const val KEY_REMOVE_NETEASE_LEADING_BRACE_CREDITS = "remove_netease_leading_brace_credits"
    private const val KEY_CONVERT_NETEASE_TO_JAPANESE_KANJI = "convert_netease_to_japanese_kanji"
    private const val KEY_REMOVE_QQ_MUSIC_LYRIC_METADATA = "remove_qq_music_lyric_metadata"
    private const val KEY_REMOVE_QQ_MUSIC_TIMESTAMP_ARTIFACTS = "remove_qq_music_timestamp_artifacts"
    private const val KEY_CONVERT_FOLLOWLYRICS_TO_JAPANESE_KANJI = "convert_followlyrics_to_japanese_kanji"
    private const val KEY_CONVERT_FOLLOWLYRICS_SIMPLIFIED_TO_JAPANESE_KANJI = "convert_followlyrics_simplified_to_japanese_kanji"
    private const val KEY_REMOVE_FOLLOWLYRICS_CREDIT_ROWS = "remove_followlyrics_credit_rows"
    private const val KEY_CONVERT_KUGOU_TO_JAPANESE_KANJI = "convert_kugou_to_japanese_kanji"
    private const val KEY_REMOVE_KUGOU_LYRIC_METADATA = "remove_kugou_lyric_metadata"
    private const val KEY_REMOVE_KUWO_TRAILING_TIMESTAMP = "remove_kuwo_trailing_timestamp"
    private const val KEY_CONVERT_LYRICS_TRADITIONAL_TO_JAPANESE_KANJI = "convert_lyrics_traditional_to_japanese_kanji"
    private const val KEY_TRANSLATE_LYRICS_WITH_PLAMO = "translate_lyrics_with_plamo"
    private const val KEY_HIDE_LYRICS_TRANSLATION_PROGRESS = "hide_lyrics_translation_progress"
    private const val KEY_SHOW_LYRICS_CLOSE_BUTTON = "show_lyrics_close_button"
    private const val KEY_HIDE_LYRICS_STATUS_TEXT = "hide_lyrics_status_text"
    private const val KEY_HIDE_LYRICS_SAVED_MESSAGE = "hide_lyrics_saved_message"
    private const val KEY_HIDE_LYRICS_UNAVAILABLE_LABEL = "hide_lyrics_unavailable_label"
    private const val KEY_HIDE_LYRICS_GAP_NOTE = "hide_lyrics_gap_note"
    private const val KEY_SHOW_LYRICS_PREVIOUS_CONTROL = "show_lyrics_previous_control"
    private const val KEY_SHOW_LYRICS_PLAY_PAUSE_CONTROL = "show_lyrics_play_pause_control"
    private const val KEY_SHOW_LYRICS_NEXT_CONTROL = "show_lyrics_next_control"
    private const val KEY_LYRICS_TRANSPORT_CONTROL_SIZE = "lyrics_transport_control_size"
    private const val KEY_LYRICS_TRANSPORT_CONTROLS_CENTERED = "lyrics_transport_controls_centered"
    private const val KEY_LYRICS_FONT_SCALE = "lyrics_font_scale"
    private const val KEY_LYRICS_TEXT_ALIGNMENT = "lyrics_text_alignment"
    private const val KEY_ARTWORK_TAP_OPENS_LYRICS = "artwork_tap_opens_lyrics"
    private const val KEY_ARTWORK_TAP_ACTION = "artwork_tap_action"
    private const val KEY_LYRICS_SYNC_FIVE_SECOND_SEEK = "lyrics_sync_five_second_seek"
    private const val KEY_LYRICS_REPLACE_ARTWORK_ONLY = "lyrics_replace_artwork_only"
    private const val KEY_HIDE_PLAYER_HEADER_DURING_LYRICS = "hide_player_header_during_lyrics"
    private const val KEY_SHOW_PLAYER_LYRICS_STRIP = "show_player_lyrics_strip"
    private const val KEY_HIDE_PLAYER_LYRICS_STRIP_CHEVRON = "hide_player_lyrics_strip_chevron"
    private const val KEY_OFFLINE_MODE = "offline_mode"
    private const val KEY_PROXY_ENABLED = "proxy_enabled"
    private const val KEY_PROXY_PROTOCOL = "proxy_protocol"
    private const val KEY_PROXY_HOST = "proxy_host"
    private const val KEY_PROXY_PORT = "proxy_port"
    private const val KEY_PROXY_USERNAME = "proxy_username"
    private const val KEY_PROXY_PASSWORD = "proxy_password"
    private const val KEY_SECURE_DNS_MODE = "secure_dns_mode"
    private const val KEY_SECURE_DNS_CUSTOM_URL = "secure_dns_custom_url"
    private const val KEY_RADIO_AREA_ID = "radio_area_id"
    private const val KEY_RADIO_SERVICE = "radio_service"
    private const val KEY_RADIO_TAB_MIGRATED = "radio_tab_migrated"
    private const val KEY_YOUTUBE_MUSIC_ENABLED = "youtube_music_enabled"
    private const val KEY_YOUTUBE_MUSIC_SEARCH_DEFAULT = "youtube_music_search_default"
    private const val KEY_INCLUDE_YOUTUBE_MUSIC_VIDEOS_IN_SEARCH = "include_youtube_music_videos_in_search"
    private const val KEY_SPONSOR_BLOCK_ENABLED = "sponsor_block_enabled"
    private const val KEY_SPONSOR_BLOCK_SEEKBAR_COLORS = "sponsor_block_seekbar_colors"
    private const val KEY_SPONSOR_BLOCK_CATEGORIES = "sponsor_block_categories"
    private const val KEY_HIDE_LOSSLESS_LABEL = "hide_lossless_label"
    private const val KEY_SHOW_TRACK_DURATION_INSTEAD_OF_REMAINING = "show_track_duration_instead_of_remaining"
    private const val KEY_POPUP_EXTERNAL_AUDIO_PLAYER = "popup_external_audio_player"
    private const val KEY_REPLAYGAIN_ENABLED = "replaygain_enabled"
    private const val KEY_REPLAYGAIN_ALBUM_MODE = "replaygain_album_mode"
    private const val KEY_REPLAYGAIN_LEVELING_MODE = "replaygain_leveling_mode"
    private const val KEY_REPLAYGAIN_PREAMP_DB = "replaygain_preamp_db"
    private const val KEY_REPLAYGAIN_PREVENT_CLIPPING = "replaygain_prevent_clipping"
    private const val KEY_EBU_R128_ENABLED = "ebu_r128_enabled"
    private const val KEY_EBU_R128_TARGET_LUFS = "ebu_r128_target_lufs"
    private const val KEY_CONVOLUTION_EQ_ENABLED = "convolution_eq_enabled"
    private const val KEY_CONVOLUTION_EQ_IMPULSE_NAME = "convolution_eq_impulse_name"
    private const val KEY_VOLUME_BOOST_ENABLED = "volume_boost_enabled"
    private const val KEY_VOLUME_BOOST_DB = "volume_boost_db"
    private const val KEY_PILL_WIDGET_OPACITY = "pill_widget_opacity"
    private const val KEY_WIDGET_OPACITY = "widget_opacity"
    private const val KEY_WIDGET_BACKGROUND_OPACITY = "widget_background_opacity"
    private const val KEY_LOUDNESS_NORMALIZATION = "loudness_normalization"
    private const val KEY_LOUDNESS_OFF_ON_SPEAKER = "loudness_off_on_speaker"
    private const val KEY_FAVORITE_BESIDE_TRACK_MENU = "favorite_beside_track_menu"
    private const val KEY_PREVENT_PLAY_AT_ZERO_VOLUME = "prevent_play_at_zero_volume"
    private const val KEY_PAUSE_PLAYBACK_AT_ZERO_VOLUME = "pause_playback_at_zero_volume"
    private const val KEY_PAUSE_ON_OUTPUT_DEVICE_CHANGE = "pause_on_output_device_change"
    private const val KEY_MULTICHANNEL_DOWNMIX_ENABLED = "multichannel_downmix_enabled"
    private const val KEY_MULTICHANNEL_DOWNMIX_PREAMP_DB = "multichannel_downmix_preamp_db"
    private const val KEY_MULTICHANNEL_DOWNMIX_MUTED = "multichannel_downmix_muted"
    private const val KEY_MULTICHANNEL_DOWNMIX_SOLO = "multichannel_downmix_solo"
    private const val KEY_MULTICHANNEL_DOWNMIX_AUTO_HEADROOM = "multichannel_downmix_auto_headroom"
    private const val KEY_VISIBLE_PLAYER_CONTROLS = "visible_player_controls"
    private const val KEY_PLAYER_OUTPUT_CONTROL_CONFIGURED = "player_output_control_configured"
    private const val KEY_PLAYER_CONTROL_ORDER = "player_control_order"
    private const val KEY_AURIS_PLAYER_ACTION_STYLE = "auris_player_action_style"
    private const val KEY_APPLE_MUSIC_LYRICS_BUTTON_STYLE = "apple_music_lyrics_button_style"
    private const val KEY_APPLE_MUSIC_CHROMECAST_BUTTON_STYLE = "apple_music_chromecast_button_style"
    private const val KEY_APPLE_MUSIC_OUTPUT_DEVICE_BUTTON_STYLE = "apple_music_output_device_button_style"
    private const val KEY_APPLE_MUSIC_QUEUE_BUTTON_STYLE = "apple_music_queue_button_style"
    private const val KEY_APPLE_MUSIC_STYLE_MENUS = "apple_music_style_menus"
    private const val KEY_LIBRARY_ICON_FOR_PLAYLIST_CONTROL = "library_icon_for_playlist_control"
    private const val KEY_HIDE_PLAYER_ARTIST = "hide_player_artist"
    private const val KEY_HIDE_UNKNOWN_PLAYER_ARTIST = "hide_unknown_player_artist"
    private const val KEY_HIDE_UNKNOWN_MINI_PLAYER_ARTIST = "hide_unknown_mini_player_artist"
    private const val KEY_HIDE_UNKNOWN_PLAYLIST_ARTIST = "hide_unknown_playlist_artist"
    private const val KEY_CENTER_PLAYER_TRACK_INFO = "center_player_track_info"
    private const val KEY_PLAYER_DETAILS_VERTICAL_MENU = "player_details_vertical_menu"
    private const val KEY_PRELOAD_ALBUM_ART_ON_STARTUP = "preload_album_art_on_startup"
    private const val KEY_ANIMATED_CANVAS = "animated_canvas"
    private const val KEY_CANVAS_OVER_CELLULAR = "canvas_over_cellular"
    private const val KEY_PRIORITIZE_SPOTIFY_CANVAS = "prioritize_spotify_canvas"
    private const val KEY_FULL_BLEED_ARTWORK = "full_bleed_artwork"
    private const val KEY_PLAYER_ARTWORK_MODE = "player_artwork_mode"
    private const val KEY_LARGER_FULL_BLEED_ARTWORK = "larger_full_bleed_artwork"
    private const val KEY_PORTRAIT_COVER_ART = "portrait_cover_art"
    private const val KEY_FULL_BLEED_ARTWORK_BOTTOM_BLUR_STRENGTH_DP = "full_bleed_artwork_bottom_blur_strength_dp"
    private const val KEY_BITCHORD_STYLE_PLAYER_BLUR = "bitchord_style_player_blur"
    private const val KEY_FULL_BLEED_PANELS_SQUARE_BACKDROP = "full_bleed_panels_square_backdrop"
    private const val LEGACY_PLAYER_COLOR_PREFERENCE_PREFIX = "player_color_"
    private val PLAYER_INK_COLOR_REGEX = Regex("#[0-9A-F]{6}")
    private const val KEY_KEEP_ORIGINAL_ARTWORK_ASPECT_RATIO = "keep_original_artwork_aspect_ratio"
    private const val KEY_KEEP_COLLECTION_ARTWORK_ASPECT_RATIO = "keep_collection_artwork_aspect_ratio"
    private const val KEY_LOCALIZE_LIBRARY_COLLECTION_COUNT = "localize_library_collection_count"
    private const val KEY_LOCALIZE_LIBRARY_ALL_LABEL = "localize_library_all_label"
    private const val KEY_PRESERVE_ARTWORK_SHAPE_IN_COMPACT_TRANSITIONS = "preserve_artwork_shape_in_compact_transitions"
    private const val KEY_KEEP_ARTWORK_FULL_SIZE_PAUSED = "keep_artwork_full_size_when_paused"
    private const val KEY_DOUBLE_TAP_TO_SEEK = "double_tap_to_seek"
    private const val KEY_PLAYER_GESTURES_ENABLED = "player_gestures_enabled"
    private const val KEY_PLAYER_SWIPE_UP_ACTION = "player_swipe_up_action"
    private val PLAYER_SWIPE_UP_ACTIONS = setOf("LYRICS", "QUEUE", "NONE")
    private const val KEY_SEEK_INTERVAL_SECONDS = "seek_interval_seconds"
    private const val KEY_RECENT_PLAY_THRESHOLD_SECONDS = "recent_play_threshold_seconds"
    private const val KEY_SEEK_BUTTON_MODE = "seek_button_mode"
    private const val KEY_SEEK_BUTTONS_INSIDE_TRACK_CONTROLS = "seek_buttons_inside_track_controls"
    private const val KEY_TRANSPORT_LEFT_ACTION = "transport_left_action"
    private const val KEY_TRANSPORT_RIGHT_ACTION = "transport_right_action"
    private const val KEY_HIDE_SEEK_BUTTON_LABELS = "hide_seek_button_labels"
    private const val KEY_LEGACY_MESH_GRADIENT = "legacy_mesh_gradient"
    private const val KEY_SYNCED_LYRICS = "synced_lyrics"
    private const val KEY_AUTO_SELECT_SYNCED_LYRICS_SEARCH_RESULT = "auto_select_synced_lyrics_search_result"
    private const val KEY_SHOW_LYRICS_SOURCE_SWITCHER = "show_lyrics_source_switcher"
    private const val KEY_LYRICS_GLOBE_OPENS_SEARCH = "lyrics_globe_opens_search"
    private const val KEY_LYRICS_GLOBE_AUTO_SEARCH = "lyrics_globe_auto_search"
    private const val KEY_LYRICS_EDITOR_ARTWORK_COLOR = "lyrics_editor_artwork_color"
    private const val KEY_SHOW_LYRICS_FURIGANA = "show_lyrics_furigana"
    private const val KEY_SMOOTH_CHARACTER_LYRICS = "smooth_character_lyrics"
    private const val KEY_AUTO_FIT_ONE_LINE_LYRICS = "auto_fit_one_line_lyrics"
    private const val KEY_COMPACT_LYRICS_SEARCH_SOURCES = "compact_lyrics_search_sources"
    private const val KEY_LYRICS_SOURCES = "lyrics_sources"
    private const val KEY_CTC_CHARACTER_SEARCH_ENABLED = "ctc_character_search_enabled"
    private const val KEY_LYRICS_SOURCE_ORDER = "lyrics_source_order"
    private const val KEY_NETEASE_LYRICS_SOURCE_MIGRATED = "netease_lyrics_source_migrated"
    private const val KEY_PETIT_LYRICS_SOURCE_MIGRATED = "petit_lyrics_source_migrated"
    private const val KEY_QQ_MUSIC_LYRICS_SOURCE_MIGRATED = "qq_music_lyrics_source_migrated"
    private const val KEY_KUGECI_FOLLOWLYRICS_SOURCE_MIGRATED = "kugeci_followlyrics_source_migrated"
    private const val KEY_JOYSOUND_LYRICS_SOURCE_MIGRATED = "joysound_lyrics_source_migrated"
    private const val KEY_HEURISTIC_CHARACTER_SYNC_SOURCE_MIGRATED = "heuristic_character_sync_source_migrated"
    private const val KEY_LIRIQO_LYRICS_SOURCES_MIGRATED = "liriqo_lyrics_sources_migrated"
    private const val KEY_LIRIQO_APPLE_MIGU_DEFAULTS_MIGRATED = "liriqo_apple_migu_defaults_migrated"
    private const val KEY_PRIORITIZE_SYLLABLE_SYNC = "prioritize_syllable_sync"
    private const val KEY_SHOW_LYRICS_LOGS = "show_lyrics_logs"
    private const val KEY_AUTO_EMBED_LYRICS = "auto_embed_lyrics"
    private const val KEY_AUTO_SHOW_LYRICS_ON_PLAYBACK = "auto_show_lyrics_on_playback"
    private const val KEY_AUTO_FETCH_LYRICS_ON_YOUTUBE_PLAYBACK = "auto_fetch_lyrics_on_youtube_playback"
    private const val KEY_LYRICS_WEB_SEARCH_QUERY = "lyrics_web_search_query"
    const val DEFAULT_LYRICS_WEB_SEARCH_QUERY = "{title} {artist} 歌詞"
    const val DEFAULT_LYRICS_EXTENSION_REPO_URL =
        "https://raw.githubusercontent.com/SamuelAdmand/MusicBeat-Lyrics-Extensions/main/registry.json"
    private const val KEY_LYRICS_EXTENSION_REPO_URL = "lyrics_extension_repo_url"
    private const val KEY_LYRICS_EXTENSIONS_ENABLED = "lyrics_extensions_enabled"
    private const val KEY_LYRICS_AUTO_UPDATE = "lyrics_auto_update"
    private const val KEY_LAST_LYRICS_EXTENSION_SYNC = "last_lyrics_extension_sync"
    private const val KEY_REPLAY_GENRES = "replay_genres"
    private const val KEY_FILTER_NON_MUSIC_AUDIO = "filter_non_music_audio"
    private const val KEY_LOCAL_MUSIC_MINIMUM_DURATION_SECONDS = "local_music_minimum_duration_seconds"
    private const val KEY_KEEP_WAV_WHEN_FILTERING_NON_MUSIC = "keep_wav_when_filtering_non_music"
    private const val KEY_AUTO_FIT_LIBRARY_PLAYLIST_NAMES = "auto_fit_library_playlist_names"
    private const val KEY_PLAYLIST_DETAIL_USE_CUSTOM_LOGO = "playlist_detail_use_custom_logo"
    private const val KEY_AUTO_ENLARGE_PLAYLIST_DETAIL_LOGO = "auto_enlarge_playlist_detail_logo"
    private const val KEY_PLAYLIST_DETAIL_TITLE_NO_WRAP = "playlist_detail_title_no_wrap"
    private const val KEY_LOCAL_MUSIC_SORT = "local_music_sort"
    private const val KEY_DOWNLOADED_MUSIC_SORT = "downloaded_music_sort"
    private const val KEY_LOCAL_ARTIST_SORT = "local_artist_sort"
    private const val KEY_DOWNLOADED_ARTIST_SORT = "downloaded_artist_sort"
    private const val KEY_LOCAL_ALBUM_SORT = "local_album_sort"
    private const val KEY_DOWNLOADED_ALBUM_SORT = "downloaded_album_sort"
    private const val KEY_LOCAL_ARTIST_MANUAL_ORDER = "local_artist_manual_order"
    private const val KEY_DOWNLOADED_ARTIST_MANUAL_ORDER = "downloaded_artist_manual_order"
    private const val KEY_LOCAL_ALBUM_ARTIST_MANUAL_ORDER = "local_album_artist_manual_order"
    private const val KEY_DOWNLOADED_ALBUM_ARTIST_MANUAL_ORDER = "downloaded_album_artist_manual_order"
    private const val KEY_LOCAL_ALBUM_MANUAL_ORDER = "local_album_manual_order"
    private const val KEY_DOWNLOADED_ALBUM_MANUAL_ORDER = "downloaded_album_manual_order"
    private const val KEY_VISIBLE_LOCAL_LIBRARY_TABS = "visible_local_library_tabs"
    private const val KEY_ALBUM_ARTISTS_TAB_MIGRATED = "album_artists_tab_migrated"
    private const val KEY_GENRES_TAB_MIGRATED = "genres_tab_migrated"
    private const val KEY_LOCAL_LIBRARY_TAB_ORDER = "local_library_tab_order"
    private const val KEY_LOCAL_FOLDER_HIERARCHY = "local_folder_hierarchy"
    private const val KEY_REMEMBER_LAST_OPENED_FOLDER = "remember_last_opened_folder"
    private const val KEY_LAST_OPENED_FOLDER_PATH = "last_opened_folder_path"
    private const val KEY_INCLUDE_REMOTE_SOURCE_MEDIA_IN_LIBRARY = "include_remote_source_media_in_library"
    private const val KEY_LOCAL_MUSIC_FOLDER_PATH = "local_music_folder_path"
    private const val KEY_LOCAL_MUSIC_FOLDER_ROOTS = "local_music_folder_roots"
    private const val KEY_LOCAL_MUSIC_ACCESS_TREE_URI = "local_music_access_tree_uri"
    private const val KEY_LOCAL_MUSIC_SCOPE_REQUIRED = "local_music_scope_required"
    private const val KEY_WEBDAV_URL = "webdav_url"
    private const val KEY_WEBDAV_USERNAME = "webdav_username"
    private const val KEY_WEBDAV_PASSWORD = "webdav_password"
    private const val KEY_SMB_HOST = "smb_host"
    private const val KEY_SMB_SHARE = "smb_share"
    private const val KEY_SMB_BASE_PATH = "smb_base_path"
    private const val KEY_SMB_USERNAME = "smb_username"
    private const val KEY_SMB_PASSWORD = "smb_password"
    private const val KEY_FULL_SCREEN_COLLECTION_ARTWORK = "full_screen_collection_artwork"
    private const val KEY_PERSISTENT_PLAYLIST_ARTWORK = "persistent_playlist_artwork"
    private const val KEY_PLAYLIST_DETAIL_ACTION_ORDER = "playlist_detail_action_order"
    private const val KEY_ALBUM_DETAIL_ACTION_ORDER = "album_detail_action_order"
    private const val KEY_ARTIST_DETAIL_ACTION_ORDER = "artist_detail_action_order"
    private const val KEY_SMART_PLAYLISTS_ENABLED = "smart_playlists_enabled"
    private const val KEY_HIDE_COLLECTION_TOP_BAR = "hide_collection_top_bar"
    private const val KEY_HIDE_FLOATING_COLLECTION_CONTROLS = "hide_floating_collection_controls"
    private const val KEY_ARTISTS_OPEN_ALBUMS = "artists_open_albums"
    private const val KEY_SHUFFLE_ARTIST_ALBUMS = "shuffle_artist_albums"
    private const val KEY_ONLINE_ALBUM_ARTIST_ARTWORK = "online_album_artist_artwork"
    private const val KEY_ARTIST_DEEZER_ARTWORK_ENABLED = "artist_deezer_artwork_enabled"
    private const val KEY_SONGS_SHUFFLE_FLOATING_BUTTON = "songs_shuffle_floating_button"
    private const val MAX_MANUAL_ORDER_KEYS = 50_000
    private const val KEY_PLAYER_ARTIST_PAGE_MODE = "player_artist_page_mode"
    private const val KEY_SHOW_LOCAL_ARTIST_SECTIONS = "show_local_artist_sections"
    private const val KEY_SHOW_ARTIST_RECOMMENDATIONS = "show_artist_recommendations"
    private const val KEY_SHOW_ARTIST_OVERVIEW = "show_artist_overview"
    private const val KEY_CENTER_ARTIST_DETAIL_NAME = "center_artist_detail_name"
    private const val KEY_ARTIST_DETAIL_MOST_PLAYED_LABEL_AS_TRACKS = "artist_detail_most_played_label_as_tracks"
    private const val KEY_ARTIST_DETAIL_ACTIONS_LIQUID_GLASS = "artist_detail_actions_liquid_glass"
    private const val KEY_HIDE_ARTIST_AUDIENCE_STATS = "hide_artist_audience_stats"
    private const val KEY_LIBRARY_SORT = "library_sort"
    private const val KEY_ARTIST_SLASH_SEPARATORS = "artist_slash_separators"
    private const val KEY_ARTIST_SLASH_SEPARATOR_EXCEPTIONS = "artist_slash_separator_exceptions"
    private const val KEY_ARTIST_SLASH_EXCEPTION_MIGRATION = "artist_slash_exception_migration"
    private const val KEY_YOUTUBE_DOWNLOADS_SORT = "youtube_downloads_sort"
    private const val KEY_DETAIL_SONG_SORTS = "detail_song_sorts"
    private const val KEY_LIBRARY_FAVORITE_SONG_SORT = "library_favorite_song_sort"
    private const val KEY_LOCAL_MUSIC_VIEW_TYPE = "local_music_view_type"
    private const val KEY_LOCAL_SONGS_VIEW_TYPE = "local_songs_view_type"
    private const val KEY_LOCAL_ALBUMS_VIEW_TYPE = "local_albums_view_type"
    private const val KEY_LOCAL_ARTISTS_VIEW_TYPE = "local_artists_view_type"
    private const val KEY_DOWNLOADED_MUSIC_VIEW_TYPE = "downloaded_music_view_type"
    private const val KEY_DOWNLOADED_SONGS_VIEW_TYPE = "downloaded_songs_view_type"
    private const val KEY_DOWNLOADED_ALBUMS_VIEW_TYPE = "downloaded_albums_view_type"
    private const val KEY_DOWNLOADED_ARTISTS_VIEW_TYPE = "downloaded_artists_view_type"
    private const val KEY_LIBRARY_PLAYLISTS_VIEW_TYPE = "library_playlists_view_type"
    private const val KEY_LIBRARY_SONGS_VIEW_TYPE = "library_songs_view_type"
    private const val KEY_SHOW_PLAYLIST_SONG_ARTWORK = "show_playlist_song_artwork"
    private const val KEY_SHOW_COLLECTION_SONG_ARTWORK = "show_collection_song_artwork"
    private const val KEY_LOCAL_SEARCH_COLLECTION_SONG_ARTWORK = "local_search_collection_song_artwork"
    private const val KEY_LOCAL_SEARCH_FULL_SCREEN_ARTWORK = "local_search_full_screen_artwork"
    private const val KEY_SHOW_PLAY_HISTORY_SONG_ARTWORK = "show_play_history_song_artwork"
    private const val KEY_VISIBLE_LIBRARY_CATEGORIES = "visible_library_categories"
    private const val KEY_LIBRARY_ARTISTS_CATEGORY_MIGRATED = "library_artists_category_migrated"
    private const val KEY_LIBRARY_CATEGORY_ORDER = "library_category_order"
    private const val KEY_LOCAL_DRILLDOWN_SONGS_VIEW_TYPE = "local_drilldown_songs_view_type"
    private const val KEY_DOWNLOADED_DRILLDOWN_SONGS_VIEW_TYPE = "downloaded_drilldown_songs_view_type"
    private const val KEY_BLACKLISTED_FOLDERS = "blacklisted_folders"
    private const val KEY_INCLUDED_FOLDER_OVERRIDES = "included_folder_overrides"
    private const val KEY_ALL_FILES_ACCESS_FOLDER_DEFAULTS_APPLIED = "all_files_access_folder_defaults_applied"
    private const val KEY_HOME_EXCLUDED_FOLDERS = "home_excluded_folders"
    private const val KEY_PINNED_PLAYLISTS = "pinned_playlists"
    private const val KEY_ALL_FILES_PERMISSION_ASKED = "all_files_permission_asked"
    private const val KEY_SCOPED_AUDIO_PERMISSION_MIGRATION_DONE = "scoped_audio_permission_migration_done"

    private const val KEY_LASTFM_ENABLED = "lastfm_enabled"
    private const val KEY_LASTFM_USERNAME = "lastfm_username"
    private const val KEY_LASTFM_SESSION_KEY = "lastfm_session_key"
    private const val KEY_LASTFM_API_KEY = "lastfm_api_key"
    private const val KEY_LASTFM_SECRET = "lastfm_secret"
    private const val KEY_LASTFM_ENDPOINT = "lastfm_endpoint"
    private const val KEY_LASTFM_SCROBBLE_ENABLED = "lastfm_scrobble_enabled"
    private const val KEY_LASTFM_NOW_PLAYING = "lastfm_now_playing"
    private const val KEY_LASTFM_PRIMARY_ARTIST_ONLY = "lastfm_primary_artist_only"
    private const val KEY_SCROBBLE_MIN_DURATION = "scrobble_min_duration"
    private const val KEY_SCROBBLE_DELAY_PERCENT = "scrobble_delay_percent"
    private const val KEY_SCROBBLE_DELAY_SECONDS = "scrobble_delay_seconds"
    private const val KEY_LISTENBRAINZ_ENABLED = "listenbrainz_enabled"
    private const val KEY_LISTENBRAINZ_TOKEN = "listenbrainz_token"
    private const val KEY_LISTENBRAINZ_PRIMARY_ARTIST_ONLY = "listenbrainz_primary_artist_only"
    private const val KEY_RESONANCE_ENABLED = "resonance_enabled"
    private const val KEY_RESONANCE_SERVER = "resonance_server"
    private const val KEY_RESONANCE_USERNAME = "resonance_username"
    private const val KEY_RESONANCE_API_KEY = "resonance_api_key"
    private const val KEY_RESONANCE_PRIMARY_ARTIST_ONLY = "resonance_primary_artist_only"
    private const val KEY_SPOTIFY_SPDC_TOKEN = "spotify_spdc_token"

    private const val KEY_DISCORD_USERNAME = "discord_username"
    private const val KEY_DISCORD_NAME = "discord_name"
    private const val KEY_DISCORD_AVATAR = "discord_avatar"
    private const val KEY_DISCORD_RPC_ENABLED = "discord_rpc_enabled"
    private const val KEY_DISCORD_USE_DETAILS = "discord_use_details"
    private const val KEY_DISCORD_ADVANCED_MODE = "discord_advanced_mode"
    private const val KEY_DISCORD_STATUS = "discord_status"
    private const val KEY_DISCORD_ACTIVITY_TYPE = "discord_activity_type"
    private const val KEY_DISCORD_ACTIVITY_NAME = "discord_activity_name"
    private const val KEY_DISCORD_BUTTON_1_TEXT = "discord_button_1_text"
    private const val KEY_DISCORD_BUTTON_1_VISIBLE = "discord_button_1_visible"
    private const val KEY_DISCORD_BUTTON_2_TEXT = "discord_button_2_text"
    private const val KEY_DISCORD_BUTTON_2_VISIBLE = "discord_button_2_visible"
    private const val KEY_DISCORD_INFO_DISMISSED = "discord_info_dismissed"
    private const val KEY_LAST_VERSION_CODE = "last_version_code"
}
