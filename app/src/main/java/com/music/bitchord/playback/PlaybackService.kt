package com.music.bitchord.playback

import android.app.PendingIntent
import android.content.Context
import android.database.ContentObserver
import android.content.Intent
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.AudioTrack
import android.net.Uri
import android.os.Bundle
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.widget.Toast
import com.music.bitchord.widget.QuickPlayTileState
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import android.util.Log
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.DeviceInfo
import androidx.media3.common.FlagSet
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.Timeline
import androidx.core.net.toUri
import androidx.media3.common.MediaMetadata
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DecoderReuseEvaluation
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.audio.MediaCodecAudioRenderer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.AudioTrackAudioOutputProvider
import androidx.media3.exoplayer.audio.DefaultAudioTrackBufferSizeProvider
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.SilenceSkippingAudioProcessor
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.mediacodec.MediaCodecUtil
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaLibraryService.MediaLibrarySession
import androidx.media3.session.MediaLibraryService.LibraryParams
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommands
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionError
import androidx.media3.session.SessionResult
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.guava.future
import com.music.bitchord.BuildConfig
import com.music.bitchord.MainActivity
import com.music.bitchord.R
import com.music.bitchord.data.LocalMediaRepository
import com.music.bitchord.data.YtMusicRepository
import com.music.bitchord.feature.localmusic.data.LocalPlaylistStore
import com.music.bitchord.feature.localmusic.data.resolvePlaylistSongs
import com.music.bitchord.data.lyrics.EmbeddedLyrics
import com.music.bitchord.data.lyrics.LyricLine
import com.music.bitchord.data.lyrics.LyricsRepository
import com.music.bitchord.data.lyrics.toLrc
import com.music.bitchord.feature.lyricseditor.data.LocalLyricsManager
import com.music.bitchord.data.model.NOTIFICATION_ART_PX
import com.music.bitchord.data.model.SearchFilter
import com.music.bitchord.data.model.SearchResult
import com.music.bitchord.data.model.ShelfItem
import com.music.bitchord.data.model.artworkAt
import com.music.bitchord.data.model.playerArtworkAt
import com.music.bitchord.data.model.sessionArtworkAt
import com.music.bitchord.download.Downloads
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArraySet
import com.music.bitchord.data.Http
import com.music.bitchord.data.LikeState
import com.music.bitchord.data.NerdStats
import com.music.bitchord.data.TrackLog
import com.music.bitchord.data.discord.DiscordRPC
import com.music.bitchord.data.innertube.PlaybackTracker
import com.music.bitchord.data.innertube.StreamResolver
import com.music.bitchord.data.stats.ListeningRecorder
import com.music.bitchord.feature.localsongactions.data.LocalPlayStatsStore
import com.music.bitchord.feature.localmusic.data.LocalFavoritesStore
import com.music.bitchord.data.model.LikeStatus
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.durationMillis
import com.music.bitchord.data.scrobbling.LastFM
import com.music.bitchord.data.scrobbling.ListenBrainzManager
import com.music.bitchord.data.scrobbling.ResonanceManager
import com.music.bitchord.data.scrobbling.ScrobbleManager
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.settings.ReplayGainLevelingMode
import com.music.bitchord.data.settings.BluetoothButtonAction
import com.music.bitchord.data.settings.TrackPlaybackSettings
import com.music.bitchord.data.settings.PlaylistPlaybackSettings
import com.music.bitchord.data.settings.HeadphoneBurnInSource
import com.music.bitchord.data.settings.ParametricEqBand
import com.music.bitchord.data.settings.ParametricEqFilterType
import com.music.bitchord.radio.RadioPlaybackSession
import com.music.bitchord.data.settings.MediaControlSecondaryAction
import com.music.bitchord.data.settings.OutputPcmMode
import com.music.bitchord.data.settings.BitPerfectMode
import com.music.bitchord.data.sources.SourceResolver
import com.music.bitchord.data.sources.SourceStream
import com.music.bitchord.data.sources.StreamFormat
import com.music.bitchord.data.sources.TrackMatcher
import com.music.bitchord.data.webdav.WebDavConfig
import com.music.bitchord.data.smb.SmbConfig
import com.music.bitchord.widget.MediaWidget
import com.music.bitchord.widget.MediaWidgetLockMini
import com.music.bitchord.widget.MediaWidgetSnapshot
import com.music.bitchord.playback.cast.CastController
import com.music.bitchord.playback.cast.CastPlayback
import com.music.bitchord.playback.cast.CastSink
import com.music.bitchord.playback.cast.CastStream
import com.music.bitchord.playback.cast.LocalCastHttpServer
import com.music.bitchord.playback.cast.RemoteSpeaker
import com.music.bitchord.playback.cast.Speakers
import com.music.bitchord.playback.audio.bitperfect.BitPerfectAudioSink
import com.music.bitchord.playback.audio.bitperfect.BitPerfectOutput
import com.music.bitchord.playback.audio.bitperfect.BitPerfectRoutingSink
import com.music.bitchord.playback.mastering.MasteringAudioProcessor
import com.music.bitchord.playback.mastering.MasteringMeters
import com.music.bitchord.playback.audio.bitperfect.usb.UsbDirectDevices
import com.music.bitchord.playback.dsp.dsd.DsdPcmDataSource
import com.music.bitchord.wear.WearBridge
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlinx.coroutines.TimeoutCancellationException
import java.util.Locale
import java.net.Inet4Address

class PermanentlyUnplayableException(message: String, cause: Throwable? = null) : java.io.IOException(message, cause)

/** Past this point in a track, back restarts it instead of skipping to the previous one. */
const val BACK_RESTARTS_AFTER_MS = 10_000L

private const val LONG_TRACK_RESUME_START_CLEAR_MS = 1_000L
private const val LONG_TRACK_POSITION_ALREADY_SET_MS = 1_500L
private const val LONG_TRACK_RESUME_END_CLEAR_MS = 5_000L
private const val MAX_CAST_LOCAL_SERVERS = 8
private const val WATCH_SESSION_FOREGROUND_MS = 6 * 60 * 60 * 1000L

/** Session command used by both the player UI and the media notification. */
const val ACTION_TOGGLE_AUTOPLAY = "com.music.bitchord.action.TOGGLE_AUTOPLAY"

/** Session command used by the media notification's Shuffle button. */
const val ACTION_TOGGLE_SHUFFLE = "com.music.bitchord.action.TOGGLE_SHUFFLE"
/** Session command used by Wear OS to toggle the current track's favorite state. */
const val ACTION_TOGGLE_FAVORITE = "com.music.bitchord.action.TOGGLE_FAVORITE"
const val ACTION_PLAY_SCHEDULED_PLAYLIST = "com.music.bitchord.action.PLAY_SCHEDULED_PLAYLIST"
const val EXTRA_SCHEDULED_PLAYLIST_ID = "scheduled_playlist_id"
const val EXTRA_SCHEDULED_PLAYLIST_TIME = "scheduled_playlist_issued_at"
const val EXTRA_SCHEDULED_PLAYLIST_TOKEN = "scheduled_playlist_token"
private const val ACTION_OPEN_MEDIA_PLAYLISTS = "com.music.bitchord.action.OPEN_MEDIA_PLAYLISTS"
private const val ACTION_OPEN_MEDIA_LYRICS = "com.music.bitchord.action.OPEN_MEDIA_LYRICS"
private const val ACTION_OPEN_MEDIA_QUEUE = "com.music.bitchord.action.OPEN_MEDIA_QUEUE"

/** Session commands bracketing an explicit radio queue replacement. */
const val ACTION_BEGIN_RADIO_QUEUE = "com.music.bitchord.action.BEGIN_RADIO_QUEUE"
const val ACTION_COMMIT_RADIO_QUEUE = "com.music.bitchord.action.COMMIT_RADIO_QUEUE"

/** Session command behind the player menu's "Upgrade quality". */
const val ACTION_UPGRADE_QUALITY = "com.music.bitchord.action.UPGRADE_QUALITY"

/** Opens one local file temporarily without replacing the listener's queue. */
const val ACTION_PLAY_EXTERNAL_PREVIEW = "com.music.bitchord.action.PLAY_EXTERNAL_PREVIEW"
const val EXTRA_EXTERNAL_PREVIEW_URI = "bitchord.externalPreviewUri"
const val EXTRA_EXTERNAL_PREVIEW_IS_VIDEO = "bitchord.externalPreviewIsVideo"
const val ACTION_START_HEADPHONE_BURN_IN = "com.music.bitchord.action.START_HEADPHONE_BURN_IN"
const val ACTION_STOP_HEADPHONE_BURN_IN = "com.music.bitchord.action.STOP_HEADPHONE_BURN_IN"
const val EXTRA_HEADPHONE_BURN_IN_SOURCE = "bitchord.headphoneBurnInSource"
const val EXTRA_HEADPHONE_BURN_IN_DURATION_MINUTES = "bitchord.headphoneBurnInDurationMinutes"
const val EXTRA_HEADPHONE_BURN_IN_MUSIC_URI = "bitchord.headphoneBurnInMusicUri"

/**
 * Session command for single-trip queue rearrangement.
 *
 * Used by [QueueShuffle]: a shuffle or restore is one permutation applied at
 * once, not a thousand [Player.moveMediaItem] calls that each land as an
 * independent playlist change.
 */
const val ACTION_REORDER_QUEUE = "com.music.bitchord.action.REORDER_QUEUE"

/** Where the rearrangement starts, and where each slot's new occupant stands now. */
const val EXTRA_REORDER_FROM = "bitchord.reorder.from"
const val EXTRA_REORDER_ORDER = "bitchord.reorder.order"

/** Each decoder owns its own mutable PCM processor state while two tracks overlap. */
private data class PlaybackAudioChain(
    val downmix: MultichannelDownmixAudioProcessor = MultichannelDownmixAudioProcessor(),
    val karaoke: KaraokeAudioProcessor = KaraokeAudioProcessor(),
    val spatial: SpatialAudioProcessor = SpatialAudioProcessor(),
    val surround360: Surround360AudioProcessor = Surround360AudioProcessor(),
    val parametricEq: ParametricEqAudioProcessor = ParametricEqAudioProcessor(),
    val convolutionEq: ConvolutionEqAudioProcessor = ConvolutionEqAudioProcessor(),
    val stereoWidth: StereoWidthAudioProcessor = StereoWidthAudioProcessor(),
    val crossfeed: CrossfeedAudioProcessor = CrossfeedAudioProcessor(),
    val transition: TransitionFilterProcessor = TransitionFilterProcessor(),
    val replayGain: ReplayGainAudioProcessor = ReplayGainAudioProcessor(),
    val resampler: ResamplerCutoffAudioProcessor = ResamplerCutoffAudioProcessor(),
    val pioneerMsr: PioneerMsrAudioProcessor = PioneerMsrAudioProcessor(),
    val dseeHx: DseeHxAudioProcessor = DseeHxAudioProcessor(),
    val darUpsampler: DarPcmUpsamplingAudioProcessor = DarPcmUpsamplingAudioProcessor(),
    val mastering: MasteringAudioProcessor = MasteringAudioProcessor(),
)

/**
 * Background playback via Media3. A [MediaLibraryService] gives us the media
 * notification, lockscreen/Bluetooth controls, and Android Auto surface for
 * free; UI processes attach with a MediaController.
 *
 * Queue items carry a `bitchord://watch?v=<videoId>` URI. The actual stream
 * URL is resolved lazily by [ResolvingDataSource] the moment ExoPlayer opens
 * the item — stream URLs expire after a few hours, so resolving at play time
 * (on Media3's loader thread, hence runBlocking is safe) keeps queues valid.
 *
 * Two ExoPlayers share the same media source cache; one backs the session while
 * the other can be prepared for an optional overlap at track boundaries.
 */
@UnstableApi
class PlaybackService : MediaLibraryService() {

    private var mediaSession: MediaLibrarySession? = null
    private val searchResults = ConcurrentHashMap<String, List<Song>>()
    private val songCache = ConcurrentHashMap<String, Song>()

    /**
     * [YtMusicRepository.home] cached briefly for Android Auto's browse tree.
     *
     * Recents and Quick Picks each read the same home feed, and Auto re-runs
     * `onGetChildren` every time either folder is opened — including just
     * backing out and back in. Without this, one glance at Quick Picks after
     * Recents paid for the full three-way home fetch twice in a row, which is
     * most of what read as lag browsing the car UI. The window is short
     * enough that a pull-to-refresh-style wait for genuinely new content
     * never has to wait this long for it.
     */
    /**
     * [YtMusicRepository.recents] cached for Android Auto's browse tree.
     */
    private var cachedRecents: Pair<Long, List<Song>>? = null
    private val recentsMutex = Mutex()
    private val RECENTS_CACHE_TTL_MS = 30_000L

    private suspend fun cachedRecentsSongs(): List<Song> = recentsMutex.withLock {
        cachedRecents?.let { (at, songs) ->
            if (SystemClock.elapsedRealtime() - at < RECENTS_CACHE_TTL_MS && songs.isNotEmpty()) return songs
        }
        val songs = try {
            withTimeoutOrNull(4000L) {
                YtMusicRepository.recents().getOrNull()
            } ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
        if (songs.isNotEmpty()) {
            cachedRecents = SystemClock.elapsedRealtime() to songs
            songs.forEach { songCache[it.videoId] = it }
        }
        songs
    }

    /**
     * [YtMusicRepository.quickPicks] cached for Android Auto's browse tree.
     * Excludes listening history songs to guarantee strictly unique data.
     */
    private var cachedQuickPicks: Pair<Long, List<Song>>? = null
    private val quickPicksMutex = Mutex()
    private val QUICK_PICKS_CACHE_TTL_MS = 60_000L

    private suspend fun cachedQuickPicksSongs(): List<Song> = quickPicksMutex.withLock {
        cachedQuickPicks?.let { (at, songs) ->
            if (SystemClock.elapsedRealtime() - at < QUICK_PICKS_CACHE_TTL_MS && songs.isNotEmpty()) return songs
        }
        val recentsIds = cachedRecents?.second?.mapTo(HashSet()) { it.videoId } ?: emptySet()
        val songs = try {
            withTimeoutOrNull(4000L) {
                YtMusicRepository.quickPicks(excludeSongIds = recentsIds).getOrNull()
            } ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
        if (songs.isNotEmpty()) {
            cachedQuickPicks = SystemClock.elapsedRealtime() to songs
            songs.forEach { songCache[it.videoId] = it }
        }
        songs
    }

    /**
     * [YtMusicRepository.browseSongs] for Liked Music cached for Android Auto's browse tree.
     */
    private var cachedLiked: Pair<Long, List<Song>>? = null
    private val likedMutex = Mutex()
    private val LIKED_CACHE_TTL_MS = 60_000L

    private suspend fun cachedLikedSongs(): List<Song> = likedMutex.withLock {
        if (com.music.bitchord.data.innertube.Innertube.cookie == null) return emptyList()
        cachedLiked?.let { (at, songs) ->
            if (SystemClock.elapsedRealtime() - at < LIKED_CACHE_TTL_MS && songs.isNotEmpty()) return songs
        }
        val songs = try {
            withTimeoutOrNull(4000L) {
                YtMusicRepository.browseSongs(YtMusicRepository.LIKED_MUSIC).getOrNull()?.songs?.ifEmpty { null }
                    ?: YtMusicRepository.browseSongs("LM").getOrNull()?.songs?.ifEmpty { null }
                    ?: run {
                        val libPlaylists = YtMusicRepository.libraryPlaylists().getOrNull()
                        val likedCard = libPlaylists?.firstOrNull {
                            it.browseId == "VLLM" || it.title.contains("liked", ignoreCase = true)
                        }
                        if (likedCard?.browseId != null) {
                            YtMusicRepository.browseSongs(likedCard.browseId).getOrNull()?.songs
                        } else null
                    }
                    ?: YtMusicRepository.browseSongs("FEmusic_liked_videos").getOrNull()?.songs
            } ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
        if (songs.isNotEmpty()) {
            cachedLiked = SystemClock.elapsedRealtime() to songs
            songs.forEach { songCache[it.videoId] = it }
            LikeState.seedLiked(songs.mapTo(HashSet()) { it.videoId })
        }
        songs
    }

    private var cachedHome: Pair<Long, com.music.bitchord.data.model.HomeFeed>? = null
    private val homeMutex = Mutex()
    private val HOME_CACHE_TTL_MS = 60_000L

    private suspend fun cachedHomeFeed(): com.music.bitchord.data.model.HomeFeed? = homeMutex.withLock {
        cachedHome?.let { (at, feed) ->
            if (SystemClock.elapsedRealtime() - at < HOME_CACHE_TTL_MS) return feed
        }
        val feed = YtMusicRepository.home().getOrNull() ?: return null
        cachedHome = SystemClock.elapsedRealtime() to feed
        feed
    }

    private val audioManager by lazy { getSystemService(AudioManager::class.java) }
    /** Conservative until routing is known; only the built-in phone speaker is excluded. */
    @Volatile
    private var phoneSpeakerOutputActive = true

    private fun canStartPlaybackAtCurrentVolume(): Boolean {
        if (!AppSettings.preventPlayAtZeroVolume.value) return true
        val manager = audioManager ?: return true
        return manager.getStreamVolume(AudioManager.STREAM_MUSIC) > 0
    }

    private fun pauseLocalPlaybackIfVolumeIsZero() {
        if (!AppSettings.pausePlaybackAtZeroVolume.value || castPlayback.active) return
        val manager = audioManager ?: return
        val active = player ?: return
        if (!active.playWhenReady) return
        if (manager.getStreamVolume(AudioManager.STREAM_MUSIC) > 0 &&
            !manager.isStreamMute(AudioManager.STREAM_MUSIC)
        ) return

        // A transition can have both players running. Stop its spare leg first
        // so a muted-volume event cannot leave the incoming track audible.
        crossfade?.cancelTransition()
        active.pause()
    }

    /**
     * Requests the focus mode selected in Settings before allowing a new play
     * command to continue. Media3's built-in focus manager only requests normal
     * gain, so focus is handled here for both of the service's alternating
     * players instead.
     */
    private fun handleAudioFocusPlaybackChange(playWhenReady: Boolean) {
        val active = player ?: return
        if (!playWhenReady) {
            if (!resumeAfterAudioFocus) abandonAudioFocus()
            return
        }
        resumeAfterAudioFocus = false
        if (active.mediaItemCount == 0) return
        if (!requestAudioFocus(AppSettings.audioFocusLevel.value)) {
            active.pause()
            abandonAudioFocus()
        }
    }

    private fun requestAudioFocus(level: Int): Boolean {
        val normalized = level.coerceIn(0, 4)
        if (normalized == 0) {
            abandonAudioFocus()
            return true
        }
        val gain = when (normalized) {
            1 -> AudioManager.AUDIOFOCUS_GAIN
            2 -> AudioManager.AUDIOFOCUS_GAIN_TRANSIENT
            3 -> AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
            else -> AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE
        }
        if (audioFocusRequest != null && audioFocusGainType == gain) return true

        abandonAudioFocus()
        val request = AudioFocusRequest.Builder(gain)
            .setAudioAttributes(
                android.media.AudioAttributes.Builder()
                    .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                    .setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build(),
            )
            .setOnAudioFocusChangeListener(audioFocusChangeListener, Handler(Looper.getMainLooper()))
            .setAcceptsDelayedFocusGain(false)
            .setWillPauseWhenDucked(true)
            .build()
        val manager = audioManager ?: return true
        val result = runCatching { manager.requestAudioFocus(request) }.getOrElse {
            // An unavailable focus service must not make local playback unusable.
            return true
        }
        if (result != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) return false
        audioFocusRequest = request
        audioFocusGainType = gain
        return true
    }

    private fun abandonAudioFocus() {
        val request = audioFocusRequest ?: return
        runCatching { audioManager?.abandonAudioFocusRequest(request) }
        audioFocusRequest = null
        audioFocusGainType = null
    }

    private fun MediaItem.isLocalPlaybackSource(): Boolean {
        val extras = mediaMetadata.extras
        val scheme = localConfiguration?.uri?.scheme
        return !extras?.getString(EXTRA_LOCAL_URI).isNullOrBlank() ||
            !extras?.getString(EXTRA_LOCAL_PATH).isNullOrBlank() ||
            scheme == "content" || scheme == "file"
    }
    private val volumeNoisyReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                VolumeHandoff.onBecomingNoisy(this@PlaybackService)
            }
        }
    }
    private val lockScreenReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val activePlayer = player
            val hasTrack = activePlayer?.currentMediaItem != null
            val isPlaying = activePlayer?.isPlaying == true
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> com.music.bitchord.ui.lockscreen.LockScreenController
                    .onScreenOff(this@PlaybackService, hasTrack, isPlaying)
                Intent.ACTION_SCREEN_ON -> com.music.bitchord.ui.lockscreen.LockScreenController
                    .onScreenOn(this@PlaybackService, hasTrack, isPlaying)
                Intent.ACTION_USER_PRESENT -> com.music.bitchord.ui.lockscreen.LockScreenController.onUserPresent()
            }
        }
    }
    @Volatile private var headphoneRouteConnected = false
    private val outputDeviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<AudioDeviceInfo>) {
            val previousRouteAtEvent = lastRoutedOutputSnapshot
            val pauseGenerationAtEvent = outputRoutePauseGeneration
            requestOutputReconfiguration()
            val headsetAdded = addedDevices.any { it.isHeadphoneOrHeadset() }
            val isNewConnection = headsetAdded && !headphoneRouteConnected
            if (headsetAdded) headphoneRouteConnected = true
            Handler(Looper.getMainLooper()).postDelayed(
                {
                    handleOutputDeviceChange(previousRouteOverride = previousRouteAtEvent)
                    if (isNewConnection && outputRoutePauseGeneration == pauseGenerationAtEvent) {
                        resumeForHeadphoneConnection()
                    }
                    VolumeHandoff.onOutputConnected(this@PlaybackService)
                },
                1_200L,
            )
        }
        override fun onAudioDevicesRemoved(removedDevices: Array<AudioDeviceInfo>) {
            val previousRouteAtEvent = lastRoutedOutputSnapshot
            if (removedDevices.any { it.id == AudioRouting.selectedId.value }) {
                AudioRouting.forget()
            }
            requestOutputReconfiguration()
            Handler(Looper.getMainLooper()).postDelayed(
                { handleOutputDeviceChange(removedDevices, previousRouteAtEvent) },
                200L,
            )
            if (removedDevices.any { it.isHeadphoneOrHeadset() }) {
                Handler(Looper.getMainLooper()).postDelayed({
                    headphoneRouteConnected = audioManager
                        ?.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
                        ?.any { it.isHeadphoneOrHeadset() } == true
                }, 150L)
            }
        }
    }

    private fun resumeForHeadphoneConnection() {
        if (!AppSettings.autoPlayOnHeadphoneConnect.value) return
        val active = player ?: return
        if (active.mediaItemCount == 0 || active.playWhenReady || active.isPlaying) return
        if (active.playbackState == Player.STATE_IDLE || active.playbackState == Player.STATE_ENDED) return
        active.play()
    }

    private fun AudioDeviceInfo.isHeadphoneOrHeadset(): Boolean = type in setOf(
        AudioDeviceInfo.TYPE_WIRED_HEADSET,
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
        AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
        AudioDeviceInfo.TYPE_USB_HEADSET,
        AudioDeviceInfo.TYPE_BLE_HEADSET,
    )
    private val systemVolumeObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            pauseLocalPlaybackIfVolumeIsZero()
        }
    }

    /**
     * The active ExoPlayer.
     */
    private var player: ExoPlayer? = null

    /** Idle peer, used only while the active track is nearing its end. */
    private var spare: ExoPlayer? = null

    /**
     * Re-opens a stalled audio output after repeated READY/BUFFERING flips.
     * The watchdog is called only for the active local session player.
     */
    private val audioStallWatchdog = AudioStallWatchdog { message ->
        TrackLog.w(
            "PLAYBACK_BUFFER",
            message,
            about = player?.currentMediaItem?.mediaId,
        )
    }

    /** Local queue openings already read once so MediaStore/SD-card pages stay warm. */
    private val warmedLocalAudioHeaders = ConcurrentHashMap.newKeySet<String>()
    private var localAudioPrefetchJob: Job? = null

    private data class PrefetchedReplayGain(val configToken: String, val gainDb: Float)
    private val prefetchedReplayGain = ConcurrentHashMap<String, PrefetchedReplayGain>()
    private val replayGainPrefetchTokens = ConcurrentHashMap<String, String>()

    private var crossfade: CrossfadeController? = null
    private val trackAnalyzer = com.music.bitchord.playback.smart.TrackAnalyzer(this, AudioCache)

    /**
     * The queue and playhead parked while a file-manager song is previewed.
     * The preview temporarily occupies the live player so normal player UI and
     * media controls work, then this exact queue is restored when it ends.
     */
    private data class ExternalPreviewReturnState(
        val items: List<MediaItem>,
        val index: Int,
        val positionMs: Long,
        val playWhenReady: Boolean,
        val repeatMode: Int,
        val shuffleModeEnabled: Boolean,
        val playlistMetadata: MediaMetadata,
        val persistedQueueStart: Int,
    )

    private var externalPreviewReturnState: ExternalPreviewReturnState? = null
    private var externalPreviewLoadJob: Job? = null
    private var externalPreviewRequestGeneration = 0L
    private var headphoneBurnInStopJob: Job? = null
    private var suppressRestoredTrackTransition: String? = null
    private var externalAudioPopupWindow: ExternalAudioPopupWindow? = null
    private var suppressedExternalPopupUri: String? = null

    /** The application owns one platform focus request for whichever player is active. */
    private var audioFocusRequest: AudioFocusRequest? = null
    private var audioFocusGainType: Int? = null
    private var resumeAfterAudioFocus = false

    private val audioFocusChangeListener = AudioManager.OnAudioFocusChangeListener { change ->
        val active = player ?: return@OnAudioFocusChangeListener
        when (change) {
            AudioManager.AUDIOFOCUS_GAIN -> {
                if (resumeAfterAudioFocus && active.mediaItemCount > 0) {
                    resumeAfterAudioFocus = false
                    if (prepareReplayGainBeforePlayback(active)) active.play()
                }
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                if (active.playWhenReady) {
                    // Pausing on duck requests is intentionally conservative:
                    // it leaves both the user's volume and crossfade gains alone.
                    resumeAfterAudioFocus = true
                    active.pause()
                }
            }
            AudioManager.AUDIOFOCUS_LOSS -> {
                resumeAfterAudioFocus = false
                active.pause()
                abandonAudioFocus()
            }
        }
    }

    private var configuredFloatOutput = false
    private var outputReconfigureJob: Job? = null
    @Volatile private var lastRoutedOutputSnapshot: OutputRouteSnapshot? = null
    @Volatile private var outputRoutePauseGeneration = 0L
    private var lastAudioTrackConfig: AudioSink.AudioTrackConfig? = null
    private var preferredBitPerfectDevice: AudioDeviceInfo? = null
    private var preferredBitPerfectFormat: Triple<Int, Int, Int>? = null
    private val platformMediaAudioAttributes by lazy {
        android.media.AudioAttributes.Builder()
            .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
            .setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
    }

    private var activeAudioChain = PlaybackAudioChain()
    private var spareAudioChain = PlaybackAudioChain()
    private var replayGainLookupJob: Job? = null
    private var spareReplayGainJob: Job? = null
    private var replayGainConfigToken: String? = null
    private var replayGainTrackKey: String? = null
    private var replayGainPendingMediaId: String? = null
    private var replayGainGatePlayer: ExoPlayer? = null
    private var replayGainResumeRequested = false
    private var spareReplayGainGeneration = 0L
    private var spareReplayGainPendingMediaId: String? = null

    /**
     * Whether the format currently arriving at the active player's decoder
     * is Dolby Atmos (E-AC-3 JOC). Widening a JOC stream would fight the
     * object-based mix Dolby already spatializes, so the effect is forced
     * off for as long as this is true — see [applySpatialAudioEnabled].
     */
    private var activeTrackIsDolbyAtmos = false

    private var mediaSourceFactory: DefaultMediaSourceFactory? = null
    /** Same URI resolver as ExoPlayer, reused to hand Cast receivers a playable URL. */
    private var castStreamResolver: ResolvingDataSource.Resolver? = null

    /** Last sampled position of the playing track, in seconds. */
    private var lastPositionSeconds = 0L

    /** When the current track was chosen, for the time-to-first-audio log. */
    private var trackSelectedAt: Long? = null

    /**
     * The last track that actually made a sound, which is how [recoverFrom]
     * tells "this never started" from "this died in the middle".
     *
     * Deliberately a mediaId rather than a flag that gets cleared on every
     * transition. A retry *is* a seek, so a transition fires for it — the same
     * trap [recoveries] fell into — and a flag cleared there would make a track
     * that failed twenty seconds in look like a track that never began, which is
     * precisely the case that must not be skipped past. Holding the id instead
     * means the queue moving to a different track invalidates it for free, and
     * nothing has to be cleared anywhere.
     *
     * The one thing it is deliberately wrong about: a track played earlier in
     * the session and returned to — by repeat-one, by the previous button —
     * still counts as audible, so a later failure to start it is only retried
     * and not skipped. That errs towards leaving the listener where they are,
     * which is the safe direction for a queue.
     */
    private var audibleMediaId: String? = null

    /** Prevents pause/resume callbacks from counting the same play twice. */
    private var currentPlayStatsRecorded = false
    private var currentPlayStatsSongId: String? = null
    private var currentPlayStatsSong: Song? = null
    private var currentPlayStatsElapsedMs = 0L
    private var currentPlayStatsSegmentStartedAtMs = 0L

    /**
     * How many tracks in a row have been skipped for a plain playback error,
     * reset the moment anything actually plays — see [MAX_CONSECUTIVE_SKIPS].
     */
    private var consecutiveErrorSkips = 0

    private var scrobbleManager: ScrobbleManager? = null
    private var listenBrainzSong: Song? = null

    private var listenBrainzStartMs: Long = 0L

    private var listenBrainzDurationMs: Long? = null

    /**
     * The gateway connection publishing what's playing to Discord, or null when
     * the feature is off or no account is connected. See [DiscordRPC].
     */
    private var discordRpc: DiscordRPC? = null
    private var audioEffectManager: com.music.bitchord.playback.equalizer.AudioEffectManager? = null
    private var spareAudioEffectManager: com.music.bitchord.playback.equalizer.AudioEffectManager? = null

    /**
     * The in-flight presence push. Held so the next one can cancel it: the
     * pushes hit the network — the artwork has to be mirrored onto Discord's CDN
     * before the activity can name it — and a skipped-through queue would
     * otherwise land its presences in whatever order the requests happened to
     * finish in, leaving the profile on a track the listener passed seconds ago.
     */
    private var discordUpdateJob: Job? = null

    /**
     * Whether a presence has been published and not yet taken down.
     *
     * Tracked because [KizzyRPC.close] — which is what clears the card — opens a
     * gateway connection first if one isn't already up. Clearing unconditionally
     * would therefore dial Discord for the sole purpose of sending it nothing,
     * every time playback paused without a presence ever having been set.
     */
    private var discordPresenceUp = false

    private val playbackTaskExceptionHandler = CoroutineExceptionHandler { _, error ->
        if (error is Exception) {
            TrackLog.w("BitChord", "background playback task failed; service kept alive", error)
        } else {
            throw error
        }
    }
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob() + playbackTaskExceptionHandler)

    /** Local audio is served only for the lifetime of a Cast session. */
    private val castLocalServerLock = Any()
    private val castLocalServers = java.util.LinkedHashMap<String, LocalCastHttpServer>(16, 0.75f, true)

    private val castPlayback = CastPlayback(
        scope = scope,
        localPlayer = { player },
        resolve = ::resolveForCast,
        say = { message -> Toast.makeText(applicationContext, message, Toast.LENGTH_SHORT).show() },
    )

    /** The companion watch follows the same queue and can also act as its speaker. */
    private val watchSpeaker by lazy {
        WearBridge.createSpeaker(this, scope, localPlayer = { player }, onChanged = { publishWidgetState() })
    }

    /** BitChord desktop is optional and stays inactive until a paired PC is selected. */
    private val pcSpeaker by lazy {
        com.music.bitchord.connect.LanConnect.createSpeaker(
            localPlayer = { player },
            onChanged = { publishWidgetState() },
        )
    }

    /** A single remote output presented to the media session; the phone remains queue owner. */
    private val speakers by lazy { Speakers(listOf(castPlayback, watchSpeaker, pcSpeaker)) }

    /** Commands exposed as the secondary buttons on the media notification. */
    private val favoriteCommand = SessionCommand(ACTION_TOGGLE_FAVORITE, Bundle.EMPTY)
    private val autoplayCommand = SessionCommand(ACTION_TOGGLE_AUTOPLAY, Bundle.EMPTY)
    private val shuffleCommand = SessionCommand(ACTION_TOGGLE_SHUFFLE, Bundle.EMPTY)
    private val mediaPlaylistsCommand = SessionCommand(ACTION_OPEN_MEDIA_PLAYLISTS, Bundle.EMPTY)
    private val mediaLyricsCommand = SessionCommand(ACTION_OPEN_MEDIA_LYRICS, Bundle.EMPTY)
    private val mediaQueueCommand = SessionCommand(ACTION_OPEN_MEDIA_QUEUE, Bundle.EMPTY)
    private val beginRadioQueueCommand = SessionCommand(ACTION_BEGIN_RADIO_QUEUE, Bundle.EMPTY)
    private val commitRadioQueueCommand = SessionCommand(ACTION_COMMIT_RADIO_QUEUE, Bundle.EMPTY)
    private val upgradeQualityCommand = SessionCommand(ACTION_UPGRADE_QUALITY, Bundle.EMPTY)
    private val reorderQueueCommand = SessionCommand(ACTION_REORDER_QUEUE, Bundle.EMPTY)
    private val externalPreviewCommand = SessionCommand(ACTION_PLAY_EXTERNAL_PREVIEW, Bundle.EMPTY)
    private val startHeadphoneBurnInCommand = SessionCommand(ACTION_START_HEADPHONE_BURN_IN, Bundle.EMPTY)
    private val stopHeadphoneBurnInCommand = SessionCommand(ACTION_STOP_HEADPHONE_BURN_IN, Bundle.EMPTY)

    private var favoriteActionJob: Job? = null
    private var autoplayLoadJob: Job? = null
    private var autoplaySeed: String? = null

    /** Index in the live queue represented by entry zero of the persisted window. */
    private var persistedQueueStart = 0

    /**
     * What AutoPlay had queued when repeat-all was switched on, held so
     * switching it off again puts back the same tracks rather than a fresh
     * mix.
     *
     * Repeat-all loops the queue as it stands, so AutoPlay's endless supply of
     * new tracks comes out of it first — see [onRepeatModeChanged]. Fetching a
     * replacement mix afterwards is the obvious thing to do and the wrong one:
     * the track that was queued next has usually been analysed for the
     * transition into it by then (see
     * [com.music.bitchord.playback.smart.TrackAnalyzer]), and a different track
     * in its place means that several-second decode is spent again, on a song
     * that is now much closer than it was. Turning repeat on and back off
     * should leave the queue where it found it.
     */
    private var repeatAllStash: List<MediaItem> = emptyList()

    /**
     * The track that was playing when [repeatAllStash] was taken. The stash
     * describes what came after *that* track, so it is only put back if the
     * queue has not moved on in the meantime.
     */
    private var repeatAllStashSeed: String? = null

    /**
     * The last repeat mode seen, so [onRepeatModeChanged] can tell which
     * direction the change went in: the callback reports where the player has
     * arrived, and leaving repeat-all is the half that has to restore.
     */
    private var lastRepeatMode = Player.REPEAT_MODE_OFF

    /**
     * Every song AutoPlay has offered or played this service instance, kept
     * only so "don't repeat suggestions" has something to check against once
     * a song scrolls out of the live queue or the queue itself is replaced.
     * Never persisted — a fresh process means a fresh session.
     */
    private val sessionSongHistory = mutableListOf<Song>()

    private var serviceLyricsJob: Job? = null
    private var serviceLyrics: List<LyricLine>? = null
    private var lastPublishedSubtitle: String? = null
    private var lyricsTickerJob: Job? = null

    /**
     * Everything the service books against the player it is currently on.
     *
     * A field rather than an anonymous object registered once, because the
     * session moves between two players at every crossfade — see [adoptPlayer]
     * — and this has to move with it. It is attached to exactly one player at a
     * time: the one [player] names.
     */
    private val playbackListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            // The player this fired on, which is by definition the one the
            // session is currently pointed at.
            val exoPlayer = player ?: return
            if (isHeadphoneBurnInPlaying(exoPlayer)) {
                // Burn-in audio is intentionally excluded from play history,
                // scrobbling, progress persistence, and notification overlays.
                updateReplayGainForCurrentTrack()
                publishWidgetState()
                return
            }
            if (isExternalPreviewPlaying(exoPlayer)) {
                // The preview replaces the active queue temporarily, but the
                // audible-time history tracker still follows it. Starting the
                // segment here avoids losing the first five-second sample and
                // lets file-manager plays meet the same threshold as other
                // local tracks.
                updateCurrentLocalPlayStats(isPlaying = isPlaying, song = exoPlayer.currentMediaItem?.toSong())
                savePlaybackState(exoPlayer)
                updateExternalAudioPopup(exoPlayer)
                ListeningRecorder.onStopped()
                clearDiscordPresence()
                updateReplayGainForCurrentTrack()
                publishWidgetState()
                if (isPlaying) {
                    loadLyricsForCurrentTrack()
                    startLyricsTicker()
                } else {
                    stopLyricsTicker()
                }
                return
            }
            // The only number that describes what a listener actually
            // waits through. Every other timing in this app measures one
            // leg of getting a track started — a resolve, a client walk, an
            // extraction — and a leg being fast has repeatedly turned out
            // to say nothing about whether sound arrived quickly, because
            // the legs that were measured were the ones running in the
            // background for tracks nobody was waiting on.
            if (isPlaying) {
                updateReplayGainForCurrentTrack()
                trackSelectedAt?.let {
                    TrackLog.d(
                        "BitChord",
                        "TIMING first audio: ${SystemClock.elapsedRealtime() - it}ms since track selected",
                        about = exoPlayer.currentMediaItem?.mediaId,
                    )
                    trackSelectedAt = null
                }
                // Sound is out of the speaker, so whatever happens to this track
                // from here is a failure mid-song. Also the one thing that can
                // say the queue is not simply unplayable end to end.
                audibleMediaId = exoPlayer.currentMediaItem?.mediaId
                consecutiveErrorSkips = 0
            }
            if (isPlaying) {
                registerCurrentPlay()
            } else {
                updateCurrentLocalPlayStats(isPlaying = false, song = exoPlayer.currentMediaItem?.toSong())
            }
            // Keep the next item warm while paused too. `prefetchAround`
            // starts audio read-ahead only after this item is ready (or already
            // audible), so preparing the next item cannot delay this one's
            // first buffer.
            prefetchAround(exoPlayer)
            if (isPlaying) lookForBetterCopy(exoPlayer)
            savePlaybackState(exoPlayer)
            // Not strictly needed for the glyph — onPlayWhenReadyChanged has
            // already flipped that — but this is where hasNext/hasPrevious and
            // the artwork are known to be settled.
            publishWidgetState()

            val song = exoPlayer.currentMediaItem?.toSong()
            val durationMs = exoPlayer.duration.takeIf { it > 0 }
            scrobbleManager?.onPlayerStateChanged(isPlaying, song, durationMs)

            // The listening record has to be told a pause happened, not merely
            // stop being told about play: its sampler measures the gap between
            // ticks, and an unclosed one across a pause is an afternoon on the
            // lock screen arriving as an afternoon of listening.
            if (!isPlaying) ListeningRecorder.onStopped()

            // ListenBrainz: "now playing" on play/resume too, not just on
            // transition — a track started from idle or resumed from pause
            // otherwise stays silent on the site.
            if (isPlaying && song != null) {
                if (listenBrainzSong?.videoId != song.videoId || listenBrainzStartMs == 0L) {
                    listenBrainzSong = song
                    listenBrainzStartMs = System.currentTimeMillis()
                    listenBrainzDurationMs = durationMs
                } else if (listenBrainzDurationMs == null) {
                    listenBrainzDurationMs = durationMs
                }
                submitListenBrainzPlayingNow(song, exoPlayer.currentPosition, durationMs)
            }

            // Discord: a pause has to clear the presence, not just stop
            // refreshing it. Discord's countdown runs on its own clock from the
            // timestamps it was given, so a presence left up while paused goes
            // on advancing through a song that has stopped — and finishes it.
            if (isPlaying) {
                pushDiscordPresence(exoPlayer)
                startLyricsTicker()
            } else {
                clearDiscordPresence()
                stopLyricsTicker()
            }
        }

        /**
         * The one callback the home-screen widget can be driven from.
         *
         * `onIsPlayingChanged` is too late by seconds: this app resolves a
         * stream before it can buffer one, and for a YouTube track that means a
         * NewPipe extraction, all of which happens with `isPlaying` still false.
         * A widget keyed on that answers a tap on play by leaving the play glyph
         * exactly where it was — the control reads as broken, and the obvious
         * response is to tap it again. `playWhenReady` flips on the command, not
         * on the audio, which is what the media notification shows too.
         */
        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            if (playWhenReady && shouldBlockPlaybackOnCurrentRoute()) {
                // Pause immediately before Media3 starts the AudioTrack. A route
                // change never resumes playback automatically; the user must
                // press play after connecting an allowed output.
                eachPlayer { candidate -> if (candidate.playWhenReady) candidate.pause() }
                return
            }
            if (playWhenReady && !speakers.active) {
                val active = player
                if (active != null) {
                    // MediaSession, notification, widget and app play requests
                    // all converge here before the renderer is allowed to run.
                    // If this is the first local buffer for a track, make sure
                    // its tag lookup has completed before sound can leave the
                    // sink at unity gain.
                    updateReplayGainForCurrentTrack()
                    if (replayGainPendingMediaId == active.currentMediaItem?.mediaId) {
                        replayGainResumeRequested = true
                        pauseForReplayGainLookup(active)
                        return
                    }
                }
            }
            handleAudioFocusPlaybackChange(playWhenReady)
            var anyAudible = false
            eachPlayer {
                if (it.playWhenReady && it.playbackSuppressionReason == Player.PLAYBACK_SUPPRESSION_REASON_NONE) {
                    anyAudible = true
                }
            }
            VolumeHandoff.update(this@PlaybackService, anyAudible)
            publishWidgetState(playing = playWhenReady)
            QuickPlayTileState.setActive(this@PlaybackService, playWhenReady)
            if (playWhenReady) player?.let(speakers::onLocalStartedPlaying)
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            publishWidgetState()
        }

        /**
         * A seek is the one change to a playing track that no other callback
         * reports, and the only one Discord cannot work out for itself: its bar
         * is drawn from two absolute instants, so moving the playhead without
         * sending new ones leaves the profile counting down from where the
         * listener no longer is.
         */
        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int,
        ) {
            val exoPlayer = player ?: return
            if (isExternalPreviewPlaying(exoPlayer)) {
                if (reason == Player.DISCONTINUITY_REASON_SEEK) {
                    exoPlayer.currentMediaItem?.toSong()?.let { song ->
                        if (exoPlayer.currentPosition <= LONG_TRACK_RESUME_START_CLEAR_MS) {
                            LongTrackResumeStore.clear(applicationContext, song)
                        } else {
                            saveLongTrackPosition(exoPlayer, song)
                        }
                    }
                }
                return
            }
            if (reason == Player.DISCONTINUITY_REASON_SEEK) {
                exoPlayer.currentMediaItem?.toSong()?.let { song ->
                    if (exoPlayer.currentPosition <= LONG_TRACK_RESUME_START_CLEAR_MS) {
                        LongTrackResumeStore.clear(applicationContext, song)
                    } else {
                        saveLongTrackPosition(exoPlayer, song)
                    }
                }
                savePlaybackState(exoPlayer)
                if (exoPlayer.isPlaying) pushDiscordPresence(exoPlayer)
                updateLyricSubtitle()
                WearBridge.republish(this@PlaybackService, exoPlayer)
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            try {
            // The player this fired on, which is by definition the one the
            // session is currently pointed at.
            val exoPlayer = player ?: return
            MasteringMeters.reset()
            activeAudioChain.dseeHx.sourceMediaId = mediaItem?.mediaId
            activeAudioChain.dseeHx.sourceCodec = dseeHxCodecFor(mediaItem)
            applySkipSilenceFor(exoPlayer, mediaItem)
            if (suppressRestoredTrackTransition != null) {
                if (mediaItem?.mediaId == suppressRestoredTrackTransition) {
                    suppressRestoredTrackTransition = null
                    updateAdvancedAudioEffects()
                    updateReplayGainForCurrentTrack(force = true)
                    loadLyricsForCurrentTrack()
                    if (exoPlayer.isPlaying) startLyricsTicker() else stopLyricsTicker()
                    publishWidgetState()
                    return
                }
                suppressRestoredTrackTransition = null
            }
            if (externalPreviewReturnState != null) {
                if (isHeadphoneBurnInPlaying(exoPlayer)) {
                    updateReplayGainForCurrentTrack(force = true)
                    mediaSession?.setCustomLayout(notificationButtons())
                    publishWidgetState()
                    return
                }
                if (isExternalPreviewPlaying(exoPlayer)) {
                    updateExternalAudioPopup(exoPlayer)
                    autoplayLoadJob?.cancel()
                    autoplayLoadJob = null
                    autoplaySeed = null
                    externalPreviewReturnState?.let { parked ->
                        if (parked.playWhenReady) {
                            val previous = parked.items.getOrNull(parked.index)?.toSong()
                            scrobbleManager?.onPlayerStateChanged(
                                false,
                                previous,
                                previous?.durationMillis(),
                            )
                            listenBrainzStartMs = 0L
                            listenBrainzDurationMs = null
                        }
                    }
                    ListeningRecorder.onStopped()
                    clearDiscordPresence()
                    updateReplayGainForCurrentTrack(force = true)
                    loadLyricsForCurrentTrack()
                    if (exoPlayer.isPlaying) startLyricsTicker() else stopLyricsTicker()
                    mediaSession?.setCustomLayout(notificationButtons())
                    publishWidgetState()
                    return
                }
                // A normal play request replaced the preview before it ended.
                // In that case the new request owns the player from here on.
                externalAudioPopupWindow?.dismiss()
                headphoneBurnInStopJob?.cancel()
                headphoneBurnInStopJob = null
                HeadphoneBurnInRuntime.stop()
                externalPreviewReturnState = null
            }
            speakers.onLocalTransition(mediaItem, reason)
            // A quality swap replaces the playing item, which Media3
            // reports here as a playlist change — indistinguishable, from
            // this callback's point of view, from the queue moving on. It
            // is not the queue moving on: it is the same song, at the same
            // position, from a better source. Letting the bookkeeping below
            // run for it scrobbled the track twice, wrote a second history
            // entry, resubmitted it to ListenBrainz and closed out its
            // play count mid-play — all of which happened, and all of which
            // are invisible until someone reads their listening history.
            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED &&
                mediaItem?.mediaId != null &&
                mediaItem.mediaId == swappingMediaId
            ) {
                swappingMediaId = null
                // A same-song source replacement may move between a local file
                // and a resolved stream. Do not carry local ReplayGain across it.
                updateReplayGainForCurrentTrack(force = true)
                return
            }

            // No crossfade case to allow for here any more. A blended advance
            // never reaches this callback — the incoming track starts as the
            // *first* item of the other player — so it is booked by
            // [adoptPlayer] instead, and what is left arriving here is only ever
            // ExoPlayer moving the queue on by itself, a repeat, or a skip.
            onTrackBecameCurrent(
                mediaItem,
                previousEnded = reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO ||
                    reason == Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT,
                reason = reason,
            )
            autoplayLoadJob?.cancel()
            autoplayLoadJob = null
            autoplaySeed = null
            loadAutoplayForCurrentTrack()
            loadLyricsForCurrentTrack()
            if (exoPlayer.isPlaying) startLyricsTicker()
            mediaSession?.setCustomLayout(notificationButtons())
            } catch (error: Exception) {
                // A bookkeeping or UI update failure must not tear down the
                // audio service at the exact moment ExoPlayer advances. Keep
                // the stack trace in the diagnostic log for follow-up.
                TrackLog.w(
                    "BitChord",
                    "track transition callback failed; playback service kept alive",
                    error,
                    about = mediaItem?.mediaId,
                )
            }
        }

        /**
         * A failed stream is not a failed track: nothing else in this
         * service ever calls [Player.prepare] again, so before this
         * existed a single read error left the player in `STATE_IDLE` for
         * good. The notification kept the song on it, the play button kept
         * being pressed, and nothing happened — which is exactly what a
         * broken app looks like from the outside.
         */
        override fun onPlayerError(error: PlaybackException) {
            // The player this fired on, which is by definition the one the
            // session is currently pointed at.
            val exoPlayer = player ?: return
            try {
                if (isExternalPreviewPlaying(exoPlayer)) {
                    restoreExternalPreview(exoPlayer)
                    Toast.makeText(applicationContext, R.string.couldnt_open_link, Toast.LENGTH_SHORT).show()
                    return
                }
                recoverFrom(error, exoPlayer)
            } catch (recoveryError: Exception) {
                TrackLog.w(
                    "BitChord",
                    "playback recovery failed; service kept alive",
                    recoveryError,
                    about = exoPlayer.currentMediaItem?.mediaId,
                )
            }
        }

        // Nothing follows the last track, so there is no transition to
        // pause on — the queue simply runs out and the timer is spent.
        override fun onPlaybackStateChanged(state: Int) {
            // A restored queue can become ready without another item
            // transition. Recheck ReplayGain before the renderer starts its
            // first audible buffer; the token guard makes this a no-op for an
            // already prepared track.
            if (state == Player.STATE_READY) updateReplayGainForCurrentTrack()
            // The player this fired on, which is by definition the one the
            // session is currently pointed at.
            val exoPlayer = player ?: return
            if (isHeadphoneBurnInPlaying(exoPlayer)) {
                if (state == Player.STATE_ENDED) {
                    exoPlayer.seekTo(0L)
                    exoPlayer.prepare()
                    if (canStartPlaybackAtCurrentVolume()) exoPlayer.play()
                }
                return
            }
            if (isExternalPreviewPlaying(exoPlayer)) {
                if (state == Player.STATE_ENDED) {
                    exoPlayer.currentMediaItem?.toSong()?.let {
                        LongTrackResumeStore.clear(applicationContext, it)
                    }
                    restoreExternalPreview(exoPlayer)
                }
                return
            }
            if (state == Player.STATE_READY && !exoPlayer.playWhenReady) {
                // A queue can be prepared while paused, with no subsequent
                // `isPlaying` transition to start the next-item warm-up.
                prefetchAround(exoPlayer)
            }
            // A wedged AudioTrack can alternate READY and BUFFERING despite
            // data already being decoded. Recover only after repeated,
            // position-stationary flips; never seek while crossfade audio is
            // being handed over to the standby player.
            audioStallWatchdog.onPlaybackStateChanged(
                exoPlayer,
                state,
                busy = spare?.isPlaying == true,
            )
            if (state == Player.STATE_ENDED) {
                exoPlayer.currentMediaItem?.toSong()?.let {
                    LongTrackResumeStore.clear(applicationContext, it)
                }
                // ExoPlayer can reach ENDED without a final progress sample;
                // close the audible segment here so qualified plays are not
                // lost at the queue boundary.
                updateCurrentLocalPlayStats(
                    isPlaying = false,
                    song = exoPlayer.currentMediaItem?.toSong(),
                )
                val restartQueue = AppSettings.restartQueueWhenEnded.value &&
                    exoPlayer.repeatMode == Player.REPEAT_MODE_OFF &&
                    !SingleSongPlaybackManager.enabled.value &&
                    exoPlayer.mediaItemCount > 0 &&
                    exoPlayer.currentMediaItemIndex == exoPlayer.mediaItemCount - 1
                SleepTimer.cancel()
                if ((exoPlayer.repeatMode == Player.REPEAT_MODE_OFF && !restartQueue) || SingleSongPlaybackManager.enabled.value) {
                    SingleSongPlaybackManager.triggerClosePlayer()
                }
                // The queue ran dry, so no transition will ever close the last
                // track out. Without this its history entry keeps whatever
                // watchtime the 30-second sampler happened to have reported and
                // is never marked finished — so the one play most likely to be
                // a full, deliberate listen is the one recorded as abandoned.
                PlaybackTracker.onPlaybackFinished(lastPositionSeconds)
                lastPositionSeconds = 0
                // The last track finished with nothing after it, so no
                // transition will ever close it out. Scrobble it now.
                val lastSong = listenBrainzSong
                if (lastSong != null && listenBrainzStartMs > 0L) {
                    val lastStart = listenBrainzStartMs
                    val lastDuration = listenBrainzDurationMs
                        ?: exoPlayer.duration.takeIf { it > 0 }
                    submitListenBrainzFinished(lastSong, lastStart, lastDuration)
                }
                listenBrainzSong = null
                listenBrainzStartMs = 0L
                listenBrainzDurationMs = null
                if (restartQueue) {
                    // Preserve the queue and selected repeat mode; restart via
                    // the ordinary Media3 transition path after finalizing the
                    // last track's history and scrobble state.
                    exoPlayer.seekToDefaultPosition(0)
                    if (prepareReplayGainBeforePlayback(exoPlayer)) exoPlayer.play()
                }
            }
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            if (externalPreviewReturnState != null || suppressRestoredTrackTransition != null) {
                lastRepeatMode = repeatMode
                return
            }
            speakers.onLocalRepeatChanged(repeatMode)
            val previous = lastRepeatMode
            lastRepeatMode = repeatMode
            // Repeat-all loops the queue as it stands; AutoPlay's tracks are the
            // opposite of that — an endless supply of new ones — so they come
            // back out first, and native REPEAT_MODE_ALL then wraps a plain
            // queue exactly as it should. [loadAutoplayForCurrentTrack] leaves
            // it alone for as long as repeat-all stays on.
            //
            // Done here rather than in the UI that used to do it because this is
            // the only place that sees the *previous* mode, and taking the
            // tracks back is only half the job: they have to go in again when
            // the loop ends, or a listener who cycles repeat on and straight
            // back off is left with a queue that simply stops after the playing
            // track.
            when {
                repeatMode == Player.REPEAT_MODE_ALL -> stashAutoplayTracks()
                previous == Player.REPEAT_MODE_ALL -> restoreAutoplayTracks()
            }
            // Turning repeat-all back off can leave the current item at the end
            // of the queue, which is the same trigger as a normal transition.
            loadAutoplayForCurrentTrack()
        }

        /**
         * AutoPlay appends to the queue after the transition that ran it
         * dry, so the track to read ahead for often only exists once the
         * timeline has changed.
         */
        override fun onTimelineChanged(timeline: Timeline, reason: Int) {
            // The player this fired on, which is by definition the one the
            // session is currently pointed at.
            val exoPlayer = player ?: return
            if (externalPreviewReturnState != null) {
                if (isHeadphoneBurnInPlaying(exoPlayer)) {
                    retainQueueAddsDuringExternalPreview(exoPlayer)
                    return
                }
                if (isExternalPreviewPlaying(exoPlayer)) {
                    retainQueueAddsDuringExternalPreview(exoPlayer)
                    return
                }
                // A new queue replaced the preview; do not later resurrect the
                // queue that was parked when the preview first opened.
                externalAudioPopupWindow?.dismiss()
                headphoneBurnInStopJob?.cancel()
                headphoneBurnInStopJob = null
                HeadphoneBurnInRuntime.stop()
                externalPreviewReturnState = null
            }
            speakers.onLocalQueueChanged()
            prefetchAround(exoPlayer)
            if (reason == Player.TIMELINE_CHANGE_REASON_PLAYLIST_CHANGED) {
                saveQueueSnapshot(exoPlayer)
                mediaSession?.setCustomLayout(notificationButtons())
            }
        }
    }

    /** Registered alongside [playbackListener], and moved with it. */
    private val formatListener = object : AnalyticsListener {
        override fun onAudioInputFormatChanged(
            eventTime: AnalyticsListener.EventTime,
            format: Format,
            decoderReuseEvaluation: DecoderReuseEvaluation?,
        ) {
            // Taken off the event's own window rather than off the player,
            // so it names the track this format arrived for even if the
            // queue has moved on again since. See [audioFormatFor].
            audioFormatFor = eventTime.mediaId()
            // Ground truth for a real-device listening test: this is the
            // renderer's own Format, straight off the decoder with none of
            // the app's caching/upgrade logic in between, so it's the one
            // line that can prove a "hi-res" session never quietly slid
            // onto a lower-rate stream mid-track. `adb logcat -s DECODE:I`.
            val measured = format.measure()
            val khz = measured.sampleRateHz
                ?.let { "%.1fkHz".format(Locale.ROOT, it / 1000.0) } ?: "?kHz"
            val kbps = format.bitrate.takeIf { it > 0 }
                ?.let { "${it / 1000}kbps" } ?: "bitrate n/a"
            val depth = measured.bitDepth?.let { "${it}-bit" } ?: "?-bit"
            val channels = measured.channels?.let { "${it}ch" } ?: "?ch"
            TrackLog.i(
                "DECODE",
                "$audioFormatFor <- ${format.sampleMimeType} $khz $kbps $depth $channels",
                about = audioFormatFor,
            )
            activeTrackIsDolbyAtmos = NerdStats.isDolbyAtmosMime(format.sampleMimeType)
            applySpatialAudioEnabled()
            updateAudioEffectsEnabled()
            publishNerdStats()
        }

        /**
         * The seam, measured rather than described. This fires when the
         * audio track starts putting samples out again after the sink was
         * flushed, which for a quality swap is the exact instant the music
         * comes back — and the gap between it and the swap is the only
         * number that says whether any of the work above paid off. Every
         * other timing here brackets a fetch, and a fetch being fast has
         * repeatedly said nothing about whether the listener heard a hole.
         */
        override fun onAudioPositionAdvancing(
            eventTime: AnalyticsListener.EventTime,
            playoutStartSystemTimeMs: Long,
        ) {
            val cutAt = swapCutAt ?: return
            swapCutAt = null
            TrackLog.d(
                "BitChord",
                "swap seam: ${SystemClock.elapsedRealtime() - cutAt}ms of silence",
                about = eventTime.mediaId(),
            )
        }

        /**
         * The three legs the seam breaks into, logged separately because
         * they have entirely different fixes: getting the new source
         * loaded and past the load control's gate, standing a decoder up,
         * and opening an audio track. Only the first is ours to shorten.
         */
        override fun onPlaybackStateChanged(eventTime: AnalyticsListener.EventTime, state: Int) {
            if (state == Player.STATE_BUFFERING) {
                val active = player
                TrackLog.w(
                    "PLAYBACK_BUFFER",
                    "entered BUFFERING: buffered=${active?.totalBufferedDuration ?: -1L}ms, " +
                        "loading=${active?.isLoading}, position=${active?.currentPosition ?: -1L}ms",
                    about = eventTime.mediaId(),
                )
            }
            val cutAt = swapCutAt ?: return
            if (state == Player.STATE_READY) {
                TrackLog.d(
                    "BitChord",
                    "swap leg: ready ${SystemClock.elapsedRealtime() - cutAt}ms after the cut",
                    about = eventTime.mediaId(),
                )
            }
        }

        override fun onAudioDecoderInitialized(
            eventTime: AnalyticsListener.EventTime,
            decoderName: String,
            initializedTimestampMs: Long,
            initializationDurationMs: Long,
        ) {
            TrackLog.i(
                "AUDIO_OUT",
                "decoder=$decoderName initialized in ${initializationDurationMs}ms",
                about = eventTime.mediaId(),
            )
            val cutAt = swapCutAt ?: return
            TrackLog.d(
                "BitChord",
                "swap leg: $decoderName stood up in ${initializationDurationMs}ms, " +
                    "${SystemClock.elapsedRealtime() - cutAt}ms after the cut",
                about = eventTime.mediaId(),
            )
        }

        override fun onAudioTrackInitialized(
            eventTime: AnalyticsListener.EventTime,
            audioTrackConfig: AudioSink.AudioTrackConfig,
        ) {
            lastAudioTrackConfig = audioTrackConfig
            AudioOutputStatus.publishAudioTrack(
                encoding = audioTrackConfig.encoding,
                sampleRateHz = audioTrackConfig.sampleRate,
                channelConfig = audioTrackConfig.channelConfig,
                bufferSizeBytes = audioTrackConfig.bufferSize,
            )
            TrackLog.i(
                "AUDIO_OUT",
                "AudioTrack ${audioTrackConfig.sampleRate}Hz encoding=${audioTrackConfig.encoding}",
                about = eventTime.mediaId(),
            )
        }

        private var lastUnderrunLogAtMs = 0L

        override fun onAudioUnderrun(
            eventTime: AnalyticsListener.EventTime,
            bufferSize: Int,
            bufferSizeMs: Long,
            elapsedSinceLastFeedMs: Long,
        ) {
            val now = SystemClock.elapsedRealtime()
            if (now - lastUnderrunLogAtMs < AUDIO_UNDERRUN_LOG_INTERVAL_MS) return
            lastUnderrunLogAtMs = now
            val active = player
            TrackLog.w(
                "AUDIO_OUT",
                "AudioTrack underrun: trackBuffer=${bufferSizeMs}ms/${bufferSize}B, " +
                    "writeGap=${elapsedSinceLastFeedMs}ms, " +
                    "sourceBuffered=${active?.totalBufferedDuration ?: -1L}ms, " +
                    "state=${active?.playbackState}",
                about = eventTime.mediaId(),
            )
        }

    }

    /**
     * Which track an analytics event is about, taken off the event's own window.
     *
     * The player has moved on by the time some of these arrive — a format
     * change for the outgoing track lands after the transition — so its
     * `currentMediaItem` names the wrong one. The event carries the timeline it
     * was raised against, which does not.
     */
    private fun AnalyticsListener.EventTime.mediaId(): String? = timeline
        .takeIf { windowIndex < it.windowCount }
        ?.getWindow(windowIndex, Timeline.Window())
        ?.mediaItem
        ?.mediaId

    override fun onCreate() {
        super.onCreate()
        contentResolver.registerContentObserver(Settings.System.CONTENT_URI, true, systemVolumeObserver)
        // The mixer preference is associated with this app UID. Clear any
        // stale request left by an interrupted process; the active format will
        // be requested again when Media3 initializes its AudioTrack.
        clearBitPerfectMixerPreferences()

        if (com.music.bitchord.data.innertube.Innertube.cookie == null) {
            com.music.bitchord.data.innertube.Innertube.cookie = com.music.bitchord.auth.AuthStore(this).cookie
        }

        // First, because everything below assumes it is standing up fresh and
        // one of the two ways this service starts does not give it that.
        //
        // A cold start runs in a new process, where the session-scoped state
        // these two hold is empty anyway. A *warm* one doesn't: closing the app
        // destroys the service while Android keeps the process to reuse, so
        // without this a second service inherits the first one's idea of what
        // was playing and what has already been asked about. That cost the
        // reported bug all three of its symptoms — a badge reading "Lossless"
        // over a player holding no bytes, and a track that had been upgraded to
        // FLAC playing its cached Opus with no second look, permanently, because
        // its id was still recorded as answered. Both are documented where the
        // state lives.
        NerdStats.forgetLastSession()
        QualityUpgrade.forgetLastSession()

        val defaultMediaNotificationProvider = DefaultMediaNotificationProvider.Builder(this)
                .setChannelId(CHANNEL_ID)
                .setChannelName(R.string.playback_channel_name)
                .build()
                .apply { setSmallIcon(R.drawable.ic_notification_logo) }
        setMediaNotificationProvider(defaultMediaNotificationProvider)

        // The player screen toggles QueueShuffle directly on its MediaController.
        // Observe the shared state here so the notification's Shuffle icon and
        // label follow that toggle immediately as well.
        scope.launch {
            AppSettings.autoplaySource.drop(1).distinctUntilChanged().collect {
                applyAutoplaySource()
            }
        }
        scope.launch {
            AppSettings.volumeHandoff.drop(1).distinctUntilChanged().collect {
                var anyAudible = false
                eachPlayer {
                    if (it.playWhenReady && it.playbackSuppressionReason == Player.PLAYBACK_SUPPRESSION_REASON_NONE) {
                        anyAudible = true
                    }
                }
                VolumeHandoff.update(this@PlaybackService, anyAudible)
            }
        }
        scope.launch {
            QueueShuffle.enabled
                .collectLatest {
                    mediaSession?.setCustomLayout(notificationButtons())
                    publishWidgetState()
                }
        }
        scope.launch {
            LikeState.overrides.collectLatest {
                mediaSession?.setCustomLayout(notificationButtons())
            }
        }
        scope.launch {
            combine(
                AppSettings.mediaControlFavoriteUsesStar,
                AppSettings.mediaControlSecondaryAction,
                AppSettings.hideMediaControlCustomActions,
            ) { _, _, _ -> Unit }.collectLatest {
                mediaSession?.setCustomLayout(notificationButtons())
            }
        }
        scope.launch {
            AppSettings.popupExternalAudioPlayer.collectLatest { enabled ->
                if (!enabled) {
                    externalAudioPopupWindow?.dismiss()
                } else {
                    player?.let(::updateExternalAudioPopup)
                }
            }
        }

        val streamResolver = ResolvingDataSource.Resolver { dataSpec ->
            // Which track everything below is for, said once, because none of
            // it would otherwise know: this runs on ExoPlayer's loader thread
            // with a DataSpec and nothing else, and the work it starts — the
            // source ladder, the module sandbox, a client walk — logs from
            // places several layers deep that have no idea whose bytes they
            // are fetching. Read-ahead means the track being resolved here is
            // usually *not* the one playing, which is exactly why the lines
            // have to say. See [TrackLog.about].
            val about = TrackLog.about(mediaIdIn(dataSpec.uri))
            // A source-backed track is resolved by whichever source can serve
            // it, which is not necessarily the one it was queued from — see
            // [SourceResolver.resolve]. Handled ahead of the YouTube path
            // because these carry no `v` parameter and would otherwise fall
            // straight through unresolved.
            if (dataSpec.uri.authority == "source") {
                val stream = runBlocking(about) {
                    withTimeout(RESOLVE_TIMEOUT_MS) { SourceResolver.resolve(dataSpec.uri) }
                } ?: throw java.io.IOException("No enabled source could serve ${dataSpec.uri.getQueryParameter("n")}")
                NerdStats.onSourceStream(dataSpec.uri.getQueryParameter("t"), stream.format)
                val streamHeaders = stream.headers.toMutableMap().apply {
                    // Internal routing markers are owned by this resolver, not
                    // by the provider's HTTP headers.
                    keys.filter {
                        it.equals(MODULE_STREAM_POLICY_HEADER, ignoreCase = true) ||
                            it.equals(LOCAL_DASH_MANIFEST_POLICY_HEADER, ignoreCase = true)
                    }.toList().forEach(::remove)
                    if (stream.localDashManifest) {
                        put(LOCAL_DASH_MANIFEST_POLICY_HEADER, "app-cache-file")
                    } else if (stream.publicInternetOnly) {
                        put(MODULE_STREAM_POLICY_HEADER, "public-internet-only")
                    }
                }
                return@Resolver dataSpec.buildUpon()
                    .setUri(Uri.parse(stream.url))
                    .setHttpRequestHeaders(streamHeaders)
                    .build()
            }
            val videoId = dataSpec.uri.getQueryParameter("v")
                ?: return@Resolver dataSpec
            // An explicit rollback is not a preference for a different
            // candidate: it means this exact YouTube rendition, immediately.
            // Answer it before StreamChoice, the module race and a pending
            // upgrade can put another source back under the listener.
            if (dataSpec.uri.getQueryParameter(DIRECT_YOUTUBE_PARAMETER) == "1") {
                QualityUpgrade.forget(videoId)
                StreamChoice.forget(videoId)
                NerdStats.clearDeclared(videoId)
                val youtube = runBlocking(about) {
                    withTimeout(RESOLVE_TIMEOUT_MS) { StreamResolver.resolveSourceStream(videoId) }
                }
                NerdStats.onSourceStream(videoId, youtube.format)
                StreamChoice.remember(videoId, youtube, substituted = false)
                return@Resolver dataSpec.buildUpon()
                    .setUri(Uri.parse(youtube.url))
                    .setHttpRequestHeaders(youtube.headers)
                    .build()
            }
            // An upgraded item carries a marker and its stream has already
            // been found — see [QualityUpgrade]. Answered before anything
            // else, and without re-resolving: this exact URL is what the
            // player was told it was getting when it agreed to the swap.
            QualityUpgrade.forcedStream(dataSpec.uri)?.let { upgraded ->
                // An audition opens this same stream before a note of the one
                // playing has been touched — see [auditionUpgrade] — so what it
                // is about to be handed describes a swap that has not happened
                // and may never. Recording it here would light "Lossless" over
                // the lossy stream still coming out of the speaker. The real
                // open, moments later, records it.
                val proving = QualityUpgrade.isAuditioning(videoId)
                if (!proving) NerdStats.onSourceStream(videoId, upgraded.format)
                // Logged because the alternative — a swap that silently never
                // reached its stream — is indistinguishable in the logs from
                // one that reached it and got nothing back, and the two have
                // opposite fixes.
                TrackLog.d(
                    "BitChord",
                    "${if (proving) "auditioning" else "serving"} upgraded $videoId " +
                        "from ${Uri.parse(upgraded.url).host} " +
                        "at ${dataSpec.position} (${upgraded.format.summary})",
                    about = videoId,
                )
                return@Resolver dataSpec.buildUpon()
                    .setUri(Uri.parse(upgraded.url))
                    .setHttpRequestHeaders(upgraded.headers)
                    .build()
            }
            // A downloaded copy is *not* substituted here, deliberately. This
            // point is inside the HTTP-only half of the chain — below
            // DefaultDataSource, which has already given up on dispatching by
            // scheme, and below the cache bypass that keeps local files from
            // being written to disk a second time. A content:// URI returned
            // from here reaches OkHttp, which refuses it as a malformed URL.
            // Which copy of a track to play is settled where the item is built
            // instead: see [Song.toMediaItem].
            // Whoever is already filling this track's cache entry keeps it.
            // Everything below decides between servers holding *different
            // files*, and this method is called again for every re-open of a
            // track — including the continuation fetch when playback runs off
            // the end of the cached bytes. Deciding afresh each time is how
            // the middle of an MP4 ended up appended to a WebM. See
            // [StreamChoice].
            StreamChoice.of(videoId)?.let { serving ->
                // What the stream claims to be, restated on every open rather
                // than only on the one that chose it.
                //
                // The race below is what used to report this, and it was enough
                // while the race was the only way a substitution could be made.
                // Read-ahead now pins one before the track is reached, so a
                // warmed track arrives *here* on its very first open and never
                // reaches the race at all — leaving the player with a 320kbps
                // stream and nothing on record saying so, and the quality badge
                // reading blank until the decoder got far enough to measure it
                // for itself.
                //
                // Only when the format states something. A plain YouTube choice
                // is remembered with an empty one, and writing that over a
                // claim some other path made would be worse than saying nothing.
                if (serving.format != StreamFormat()) {
                    NerdStats.onSourceStream(videoId, serving.format)
                }
                // Read-ahead can pin JioSaavn's quick 320kbps answer before
                // this track becomes current.  It is the right answer for an
                // immediate start, but it is not the final quality verdict:
                // returning here used to bypass [resolveWithModulePriority],
                // the only path which calls [QualityUpgrade.settledForLess].
                // Consequently a warmed track displayed its high-quality
                // source but never kept the upgrading state or asked the
                // module for its lossless copy.
                //
                // Only substituted, non-lossless choices need this. A pinned
                // YouTube URL has no source result to promote, and a lossless
                // module result already satisfies the request.
                if (StreamChoice.isSubstitute(videoId) &&
                    serving.format.isLossless != true &&
                    QualityUpgrade.couldStillUpgrade(videoId, dataSpec.uri)
                ) {
                    val pending = QualityUpgrade.settledForLess(
                        mediaId = videoId,
                        target = SourceResolver.targetIn(dataSpec.uri),
                        playing = serving.format,
                    )
                    if (!pending) NerdStats.onLosslessRaceEnd(videoId)
                }
                return@Resolver dataSpec.buildUpon()
                    .setUri(Uri.parse(serving.url))
                    .setHttpRequestHeaders(serving.headers)
                    .build()
            }
            // A track queued from YouTube may be held by a preferred source.
            // If none is enabled or the lookup fails, resolve YouTube's own
            // audio URL. Previously this branch either threw immediately
            // when no substitute was configured, or failed after a miss;
            // both left the player buffering forever despite search artwork
            // and metadata having loaded successfully.
            val substitute = if (SourceResolver.canSubstituteForYouTube()) {
                try {
                    runBlocking(about) {
                        resolveWithModulePriority(
                            videoId = videoId,
                            target = SourceResolver.targetIn(dataSpec.uri),
                        )
                    }
                } catch (cancelled: kotlinx.coroutines.CancellationException) {
                    throw cancelled
                } catch (failure: Exception) {
                    Log.w("BitChord", "Preferred source failed for $videoId; trying YouTube audio", failure)
                    null
                }
            } else {
                null
            }
            val won = substitute ?: runBlocking(about) {
                withTimeout(RESOLVE_TIMEOUT_MS) { StreamResolver.resolveSourceStream(videoId) }
            }
            NerdStats.onSourceStream(videoId, won.format)
            StreamChoice.remember(videoId, won, substituted = substitute != null)
            return@Resolver dataSpec.buildUpon()
                .setUri(Uri.parse(won.url))
                .setHttpRequestHeaders(won.headers)
                .build()
        }

        castStreamResolver = streamResolver

        // No user agent on the factory: the right one depends on which client
        // minted the URL, so it is set per request below. Setting it here as
        // well would not override that — OkHttpDataSource *appends* the
        // factory's agent after the request's, and the fetch would go out
        // carrying two contradictory User-Agent headers.
        val resolvingFactory = ResolvingDataSource.Factory(
            // Innermost, so it chunks the real googlevideo URL the resolver
            // above has already substituted in — see [ChunkedDataSource] for
            // why an open-ended read of one is worth avoiding.
            ChunkedDataSource.Factory(
                PolicyRoutingDataSource.Factory(
                    normalFactory = OkHttpDataSource.Factory(Http.client),
                    moduleFactory = OkHttpDataSource.Factory(Http.moduleStreamClient),
                ),
                STREAM_CHUNK_BYTES,
            ),
        ) { dataSpec ->
            // Wrapped rather than folded into the resolver above so the record
            // is made in one place for every branch of it, and made from what
            // the resolver *returned* rather than from what each branch meant
            // to return. Nothing above this line knows what is really on the
            // end of a `bitchord://` URI and nothing below it knows which
            // track's bytes it is fetching; this is the seam where both are in
            // hand. See [StreamContainer].
            val resolved = streamResolver.resolveDataSpec(dataSpec)
            RadioPlaybackSession.addHeadersFor(resolved.uri, resolved).also { resolved ->
                mediaIdIn(dataSpec.uri)?.let { StreamContainer.served(it, resolved.uri.toString()) }
            }
        }
        // Read-ahead resolves streams through the same chain the player does.
        val defaultDataSourceFactory = DefaultDataSource.Factory(this, resolvingFactory)
        // SMB is a BitChord data source rather than an HTTP URL. Keep it in
        // the shared cache path so prepared/playing tracks use the same bytes,
        // while routing the smb:// scheme to the upstream SMB reader.
        val routedDataSourceFactory = SmbDataSource.RoutingFactory(defaultDataSourceFactory)
        val dsdPcmFactory = DsdPcmDataSource.Factory(this, routedDataSourceFactory)
        val wmaPcmFactory = WmaPcmDataSource.Factory(this, dsdPcmFactory)
        // FFmpeg sits outside the existing WMA and DSD routes. It only handles
        // MediaItems carrying its own opt-in cache key; all existing paths pass through.
        val unsupportedAudioPcmFactory = UnsupportedAudioPcmDataSource.Factory(this, wmaPcmFactory)
        AudioCache.setUpstream(unsupportedAudioPcmFactory)
        // The watch speaker reads through the same resolver/cache route as this player.
        WearBridge.attachStreams(AudioCache.playbackFactory(unsupportedAudioPcmFactory))
        mediaSourceFactory = DefaultMediaSourceFactory(AudioCache.playbackFactory(unsupportedAudioPcmFactory))
            .setLoadErrorHandlingPolicy(PermanentAwareLoadErrorPolicy())

        configuredFloatOutput = shouldEnableFloatOutput()
        val exoPlayer = buildPlayer(activeAudioChain, ownsSession = true)
        val sparePlayer = buildPlayer(spareAudioChain, ownsSession = false)
        player = exoPlayer
        spare = sparePlayer
        headphoneRouteConnected = audioManager
            ?.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            ?.any { it.isHeadphoneOrHeadset() } == true
        audioManager?.registerAudioDeviceCallback(outputDeviceCallback, null)
        androidx.core.content.ContextCompat.registerReceiver(
            this,
            volumeNoisyReceiver,
            android.content.IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
            androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        androidx.core.content.ContextCompat.registerReceiver(
            this,
            lockScreenReceiver,
            android.content.IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_USER_PRESENT)
            },
            androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        applyOutputRoute()

        AppSettings.audioSessionId.value = exoPlayer.audioSessionId
        val effectManager = com.music.bitchord.playback.equalizer.AudioEffectManager(this).also {
            audioEffectManager = it
        }
        effectManager.setAudioSessionId(
            sessionId = exoPlayer.audioSessionId,
            enabled = com.music.bitchord.data.settings.EqualizerSettings.enabled.value && !BitPerfectOutput.ready.value,
            bandLevels = com.music.bitchord.data.settings.EqualizerSettings.bandLevels.value,
            bassBoostStrength = com.music.bitchord.data.settings.EqualizerSettings.bassBoostStrength.value,
            virtualizerStrength = com.music.bitchord.data.settings.EqualizerSettings.virtualizerStrength.value,
        )
        spareAudioEffectManager = com.music.bitchord.playback.equalizer.AudioEffectManager(this).also { manager ->
            manager.setAudioSessionId(
                sessionId = sparePlayer.audioSessionId,
                enabled = com.music.bitchord.data.settings.EqualizerSettings.enabled.value && !BitPerfectOutput.ready.value,
                bandLevels = com.music.bitchord.data.settings.EqualizerSettings.bandLevels.value,
                bassBoostStrength = com.music.bitchord.data.settings.EqualizerSettings.bassBoostStrength.value,
                virtualizerStrength = com.music.bitchord.data.settings.EqualizerSettings.virtualizerStrength.value,
            )
        }
        updateAudioEffectsEnabled()
        applySettings(exoPlayer, activeAudioChain)
        applySettings(sparePlayer, spareAudioChain)
        observeSettings()
        observeScrobbling()
        observeDiscord()
        watchSleepTimer()
        ABRepeatController.observe(scope) { player }
        // Register before restoring the queue so its first media-item
        // transition can begin the ReplayGain lookup before playback starts.
        exoPlayer.addListener(playbackListener)
        if (restoreLastQueue(exoPlayer)) {
            publishWidgetState()
        } else {
            MediaWidgetSnapshot.save(this, MediaWidgetSnapshot.EMPTY)
            MediaWidget.refresh(this)
        }
        pauseLocalPlaybackIfVolumeIsZero()
        QuickPlayTileState.setActive(this, exoPlayer.playWhenReady)
        // History pings fire once a track is actually audible — both when
        // playback starts and when the queue moves on while already playing.
        lastRepeatMode = exoPlayer.repeatMode
        loadAutoplayForCurrentTrack()

        // Only the analytics listener reports the format the audio renderer was
        // configured with. Treated as a trigger rather than a source: the
        // publisher reads the format off the player, so it can't go stale
        // against the track the bitrate is looked up for.
        exoPlayer.addAnalyticsListener(formatListener)

        reportProgress()

        val mediaSessionBuilder = MediaLibrarySession.Builder(
            this,
            newSessionPlayer(exoPlayer),
            MediaLibraryCallback(),
        )
            .setId(SESSION_ID)
        // Android Automotive OS draws the media experience itself and the car
        // variant intentionally has no phone launcher activity. Media3's
        // setter requires a non-null PendingIntent, so leave its default unset.
        if (!BuildConfig.IS_AUTOMOTIVE) {
            mediaSessionBuilder.setSessionActivity(sessionActivity())
        }
        mediaSession = mediaSessionBuilder
            .setBitmapLoader(CoilBitmapLoader(this, scope))
            .build()
        mediaSession?.setCustomLayout(notificationButtons())
        observeSponsorBlock()
        crossfade = createCrossfadeController().also { it.start() }
        CastController.ensureStarted(this)
        CastController.attach(castPlayback)
        scope.launch {
            WearBridge.watchSession.collect { onWatch ->
                setForegroundServiceTimeoutMs(
                    if (onWatch) WATCH_SESSION_FOREGROUND_MS else DEFAULT_FOREGROUND_SERVICE_TIMEOUT_MS,
                )
            }
        }
    }

    private fun observeSponsorBlock() {
        scope.launch {
            combine(
                AppSettings.sponsorBlockEnabled,
                AppSettings.sponsorBlockCategories,
                AppSettings.offlineMode,
            ) { enabled, categories, offline -> Triple(enabled, categories, offline) }
                .collectLatest { (enabled, categories, offline) ->
                SponsorBlockSegments.clear()
                try {
                    if (!enabled || categories.isEmpty() || offline ||
                        BuildConfig.APPLICATION_ID.endsWith(".nointernet")
                    ) return@collectLatest

                    coroutineScope {
                    var observedItemId: String? = null
                    var lookup: kotlinx.coroutines.Deferred<List<SponsorBlockSegments.Segment>?>? = null
                    var segments: List<SponsorBlockSegments.Segment> = emptyList()
                    var skippedSegmentKey: String? = null
                    var retryLookupAtMs = 0L
                    while (isActive) {
                        if (AppSettings.offlineMode.value ||
                            BuildConfig.APPLICATION_ID.endsWith(".nointernet")
                        ) {
                            lookup?.cancel()
                            lookup = null
                            observedItemId = null
                            segments = emptyList()
                            skippedSegmentKey = null
                            retryLookupAtMs = 0L
                            SponsorBlockSegments.clear()
                            delay(750L)
                            continue
                        }

                        val active = player
                        val item = active?.currentMediaItem
                        val videoId = item?.let(SponsorBlockSegments::youtubeVideoId)
                        val mediaId = item?.mediaId
                        if (active == null || item == null || videoId == null || mediaId == null) {
                            lookup?.cancel()
                            lookup = null
                            observedItemId = null
                            segments = emptyList()
                            skippedSegmentKey = null
                            retryLookupAtMs = 0L
                            SponsorBlockSegments.clear()
                            delay(750L)
                            continue
                        }

                        if (observedItemId != mediaId) {
                            lookup?.cancel()
                            lookup = null
                            observedItemId = mediaId
                            skippedSegmentKey = null
                            segments = emptyList()
                            retryLookupAtMs = 0L
                            SponsorBlockSegments.clear()
                        }

                        // Start while the item buffers, and retry only failed
                        // requests. A successful empty result means this video
                        // has no selected segments and must not be polled again.
                        if (lookup == null && SystemClock.elapsedRealtime() >= retryLookupAtMs) {
                            lookup = async(Dispatchers.IO) { SponsorBlockSegments.segments(videoId, categories) }
                        }
                        lookup?.takeIf { it.isCompleted }?.let { completed ->
                            val result = try {
                                completed.await()
                            } catch (cancelled: CancellationException) {
                                if (!isActive) throw cancelled
                                null
                            } catch (failure: Exception) {
                                Log.w("BitChord", "SponsorBlock segment lookup failed", failure)
                                null
                            }
                            if (result == null) {
                                retryLookupAtMs = SystemClock.elapsedRealtime() + 20_000L
                            } else {
                                segments = result
                                SponsorBlockSegments.publish(mediaId, result)
                                retryLookupAtMs = Long.MAX_VALUE
                            }
                            lookup = null
                        }

                        // The queue item's canonical YouTube ID remains valid
                        // when its bytes are served from the disk cache, a
                        // preferred source, or a quality-upgraded stream.
                        if (segments.isNotEmpty() &&
                            active.isPlaying && player === active &&
                            active.currentMediaItem?.mediaId == mediaId
                        ) {
                            val positionMs = active.currentPosition.coerceAtLeast(0L)
                            val targetSegment = segments.firstOrNull { segment ->
                                val key = "$mediaId:${segment.startMs}"
                                positionMs >= segment.startMs && positionMs < segment.endMs - 100L &&
                                    key != skippedSegmentKey
                            }
                            if (targetSegment != null && active.currentMediaItem?.mediaId == mediaId) {
                                skippedSegmentKey = "$mediaId:${targetSegment.startMs}"
                                active.seekTo(active.currentMediaItemIndex, targetSegment.endMs + 80L)
                            }
                            if (segments.none { positionMs in it.startMs until it.endMs }) {
                                skippedSegmentKey = null
                            }
                        }
                        delay(if (active.isPlaying) 100L else 350L)
                    }
                }
                } finally {
                    SponsorBlockSegments.clear()
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val result = super.onStartCommand(intent, flags, startId)
        if (intent?.action == ACTION_PLAY_SCHEDULED_PLAYLIST) {
            val playlistId = intent.getStringExtra(EXTRA_SCHEDULED_PLAYLIST_ID)
            val issuedAt = intent.getLongExtra(EXTRA_SCHEDULED_PLAYLIST_TIME, 0L)
            val token = intent.getStringExtra(EXTRA_SCHEDULED_PLAYLIST_TOKEN)
            if (ScheduledPlaylistScheduler.validateServiceRequest(playlistId, issuedAt, token)) {
                playlistId?.let(::playScheduledPlaylist)
            } else {
                Log.w("BitChord", "Rejected unauthenticated scheduled-playlist request")
            }
        }
        return result
    }

    private fun playScheduledPlaylist(playlistId: String) {
        scope.launch {
            if (!ScheduledPlaylistScheduler.isCurrentSchedule(playlistId)) return@launch
            val playlist = LocalPlaylistStore.playlists.value.firstOrNull { it.id == playlistId }
                ?: return@launch
            val localSongs = LocalMediaRepository.getLocalMusic(applicationContext)
            val songs = resolvePlaylistSongs(playlist, localSongs)
            if (!ScheduledPlaylistScheduler.isCurrentSchedule(playlistId)) return@launch
            val items = songs.mapNotNull { song -> runCatching { song.toMediaItem() }.getOrNull() }
            if (items.isEmpty()) {
                Log.w("BitChord", "Scheduled playlist has no playable entries")
                return@launch
            }
            val active = player ?: return@launch
            ABRepeatController.clear()
            active.setMediaItems(items, 0, 0L)
            active.prepare()
            active.play()
            TrackLog.i("SCHEDULED_PLAYLIST", "started ${playlist.name}", about = playlistId)
        }
    }

    /** Resolve the same stream the local player uses, or expose a local file over a session token. */
    private suspend fun resolveForCast(item: MediaItem, receiverAddress: Inet4Address?): CastStream? = withContext(Dispatchers.IO) {
        val uri = item.localConfiguration?.uri ?: return@withContext null
        // Cast receivers cannot receive the authenticated request headers the
        // local resolver needs. OpenSubsonic also places its spec-mandated
        // token in the stream URL. Never resolve either server-backed track
        // into a URL that would be sent to the receiver without its protected
        // request context.
        if (uri.scheme == "bitchord" && uri.authority == "source") return@withContext null
        if (uri.scheme == "content" || uri.scheme == "file") {
            val mimeType = castMimeType(item, uri)
            val url = startLocalCastServer(item.mediaId, uri, mimeType, receiverAddress)
            return@withContext CastStream(url, mimeType)
        }

        val resolver = castStreamResolver ?: return@withContext null
        val resolved = resolver.resolveDataSpec(DataSpec(uri)).uri
        if (resolved.scheme != "http" && resolved.scheme != "https") {
            null
        } else {
            CastStream(resolved.toString(), CastPlayback.mimeTypeOf(resolved))
        }
    }

    private fun castMimeType(item: MediaItem, uri: Uri): String {
        val configured = item.localConfiguration?.mimeType
            ?.takeIf { it.startsWith("audio/", ignoreCase = true) }
        val provider = runCatching { contentResolver.getType(uri) }.getOrNull()
            ?.takeIf { it.startsWith("audio/", ignoreCase = true) }
        val localPath = item.mediaMetadata.extras?.getString(EXTRA_LOCAL_PATH)
        val pathMime = (localPath ?: uri.lastPathSegment.orEmpty()).substringAfterLast('.', "")
            .lowercase(Locale.ROOT)
            .let {
                when (it) {
                    "mp3" -> "audio/mpeg"
                    "flac" -> "audio/flac"
                    "ogg", "oga", "opus" -> "audio/ogg"
                    "wav" -> "audio/wav"
                    "m4a", "mp4" -> "audio/mp4"
                    "aac" -> "audio/aac"
                    "aif", "aiff" -> "audio/aiff"
                    else -> null
                }
            }
        return configured ?: provider ?: pathMime ?: CastPlayback.mimeTypeOf(uri)
    }

    private fun startLocalCastServer(
        mediaId: String,
        uri: Uri,
        mimeType: String,
        receiverAddress: Inet4Address?,
    ): String {
        val evicted = mutableListOf<LocalCastHttpServer>()
        val server = synchronized(castLocalServerLock) {
            val current = castLocalServers[mediaId]
                ?: LocalCastHttpServer(applicationContext, uri, mimeType, receiverAddress)
                .also { castLocalServers[mediaId] = it }
            while (castLocalServers.size > MAX_CAST_LOCAL_SERVERS) {
                val oldest = castLocalServers.entries.iterator().next()
                castLocalServers.remove(oldest.key)
                if (oldest.value !== current) evicted += oldest.value
            }
            current
        }
        evicted.forEach { it.close() }
        return try {
            server.start()
        } catch (error: Exception) {
            synchronized(castLocalServerLock) {
                if (castLocalServers[mediaId] === server) castLocalServers.remove(mediaId)
            }
            server.close()
            throw error
        }
    }

    private fun closeLocalCastServers() {
        val servers = synchronized(castLocalServerLock) {
            castLocalServers.values.toList().also { castLocalServers.clear() }
        }
        servers.forEach { it.close() }
    }

    /**
     * The one custom layout advertised to all Media3 control surfaces.
     *
     * AutoPlay is deliberately not here. It stays a player-screen control: the
     * session command remains available so [toggleAutoplay] still routes through
     * this service, it just isn't offered as a notification button.
     */
    private fun notificationButtons(): List<CommandButton> {
        if (AppSettings.hideMediaControlCustomActions.value) return emptyList()
        val currentSong = player?.currentMediaItem?.toSong()
        val isFavorite = isFavoriteForMediaControls(currentSong)
        val favorite = CommandButton.Builder(
            if (AppSettings.mediaControlFavoriteUsesStar.value) {
                if (isFavorite) {
                    CommandButton.ICON_STAR_FILLED
                } else {
                    CommandButton.ICON_STAR_UNFILLED
                }
            } else {
                if (isFavorite) {
                    CommandButton.ICON_HEART_FILLED
                } else {
                    CommandButton.ICON_HEART_UNFILLED
                }
            },
        )
            .setSessionCommand(favoriteCommand)
            .setDisplayName(getString(R.string.media_control_favorite))
            .build()
        val action = when (AppSettings.mediaControlSecondaryAction.value) {
            MediaControlSecondaryAction.SHUFFLE -> {
                val enabled = QueueShuffle.enabled.value
                CommandButton.Builder(if (enabled) CommandButton.ICON_SHUFFLE_ON else CommandButton.ICON_SHUFFLE_OFF)
                    .setSessionCommand(shuffleCommand)
                    .setDisplayName(getString(if (enabled) R.string.media_control_shuffle_on else R.string.media_control_shuffle_off))
                    .build()
            }
            MediaControlSecondaryAction.PLAYLISTS -> CommandButton.Builder(CommandButton.ICON_PLAYLIST_ADD)
                .setSessionCommand(mediaPlaylistsCommand)
                .setDisplayName(getString(R.string.media_control_open_playlists))
                .build()
            MediaControlSecondaryAction.LYRICS -> CommandButton.Builder(CommandButton.ICON_SUBTITLES)
                .setSessionCommand(mediaLyricsCommand)
                .setDisplayName(getString(R.string.media_control_open_lyrics))
                .build()
            MediaControlSecondaryAction.QUEUE -> CommandButton.Builder(CommandButton.ICON_QUEUE_ADD)
                .setSessionCommand(mediaQueueCommand)
                .setDisplayName(getString(R.string.media_control_open_queue))
                .build()
        }
        return listOf(favorite, action)
    }

    /**
     * Local and remote-file favorites are persisted locally; catalogue tracks
     * keep using their YouTube Music like state. Remote controllers only get
     * this one safe custom action, so the media-control favorite works without
     * granting them queue or library access.
     */
    private fun localFavoriteKey(song: Song): String? {
        val localUri = song.localUri?.takeIf { value ->
            runCatching { Uri.parse(value).scheme in setOf("content", "file") }.getOrDefault(false)
        }
        if (localUri != null) return localUri
        if (song.videoId.startsWith("content://") || song.videoId.startsWith("file://")) return song.videoId
        return song.videoId.takeIf {
            WebDavConfig.isWebDavId(it) || SmbConfig.isSmbId(it)
        }
    }

    private fun isFavoriteForMediaControls(song: Song?): Boolean {
        song ?: return false
        val localKey = localFavoriteKey(song)
        return if (localKey != null) {
            LocalFavoritesStore.isFavorite(localKey) || LocalFavoritesStore.isFavorite(song.videoId)
        } else {
            LikeState.overrides.value[song.videoId] == LikeStatus.LIKE
        }
    }

    private fun openMediaControlDestination(destination: MediaControlDestination) {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MediaControlDeepLink.EXTRA_DESTINATION, destination.name)
        }
        runCatching { startActivity(intent) }
            .onFailure { TrackLog.w("BitChord", "could not open media-control destination", it) }
    }

    private fun toggleShuffleFromNotification() {
        player?.let(QueueShuffle::toggle)
        mediaSession?.setCustomLayout(notificationButtons())
    }

    private fun toggleAutoplayFromNotification() {
        AppSettings.setAutoplay(!AppSettings.autoplay.value)
    }

    /** Replaces suggestions queued by the prior source, then loads the chosen one. */
    private fun applyAutoplaySource() {
        autoplayLoadJob?.cancel()
        autoplayLoadJob = null
        autoplaySeed = null
        dropAutoplayTracksFromQueue()
        repeatAllStash = emptyList()
        repeatAllStashSeed = null
        if (AppSettings.autoplay.value) loadAutoplayForCurrentTrack()
        mediaSession?.setCustomLayout(notificationButtons())
    }

    /**
     * Tops the queue back up to [MAX_QUEUED_AUTOPLAY] AutoPlay-suggested tracks
     * ahead of whatever is currently playing. Run on every track change rather
     * than only once the queue runs dry, so a freshly played suggestion is
     * replaced by a new one appended after the ones still waiting instead of
     * everything arriving in one burst at the end of the queue.
     */
    private fun loadAutoplayForCurrentTrack() {
        val exoPlayer = player ?: return
        if (!AppSettings.autoplay.value || exoPlayer.repeatMode == Player.REPEAT_MODE_ALL) {
            return
        }
        val current = exoPlayer.currentMediaItem?.toSong() ?: return
        if (current.isLiveRadio || current.isOnsenAudio || current.isRssAudio) return
        // A file opened from a file manager is a one-track preview session.
        // Do not append unrelated online suggestions when its player activates.
        if (current.isExternalPreview) return
        if (AppSettings.dontRepeatSuggestions.value) sessionSongHistory += current
        val queuedAutoplay = (exoPlayer.currentMediaItemIndex + 1 until exoPlayer.mediaItemCount)
            .count { exoPlayer.getMediaItemAt(it).fromAutoplay }
        val needed = MAX_QUEUED_AUTOPLAY - queuedAutoplay
        if (needed <= 0) return
        if (autoplaySeed == current.videoId) return
        autoplaySeed = current.videoId
        val source = AppSettings.autoplaySource.value
        autoplayLoadJob = scope.launch {
            val queueSongs = (0 until exoPlayer.mediaItemCount)
                .map { exoPlayer.getMediaItemAt(it).toSong() }
            val existing = if (AppSettings.dontRepeatSuggestions.value) {
                queueSongs + sessionSongHistory
            } else {
                queueSongs
            }
            loadAutoplayTracks(existing, current, needed, source, this@PlaybackService)
                .onSuccess { resolved ->
                    val activePlayer = player ?: return@onSuccess
                    if (AppSettings.autoplaySource.value != source ||
                        activePlayer.currentMediaItem?.mediaId != current.videoId
                    ) {
                        return@onSuccess
                    }
                    activePlayer.addMediaItems(resolved.map { it.toMediaItem() })
                    if (AppSettings.dontRepeatSuggestions.value) sessionSongHistory += resolved
                }
                .onFailure {
                    TrackLog.w("BitChord", "notification autoplay failed")
                }
        }
    }

    /**
     * Takes back what AutoPlay queued and hasn't played yet — what switching
     * AutoPlay off means for a queue it has already been extending. Removed
     * from the bottom up so the indexes ahead of each removal still hold, and
     * handed back in queue order for the one caller that intends to put them
     * in again.
     */
    private fun dropAutoplayTracksFromQueue(): List<MediaItem> {
        val exoPlayer = player ?: return emptyList()
        val dropped = mutableListOf<MediaItem>()
        for (index in exoPlayer.mediaItemCount - 1 downTo exoPlayer.currentMediaItemIndex + 1) {
            val item = exoPlayer.getMediaItemAt(index)
            if (!item.fromAutoplay) continue
            dropped += item
            exoPlayer.removeMediaItem(index)
        }
        return dropped.reversed()
    }

    /** Clears the queue's AutoPlay tail for the duration of repeat-all, keeping it to put back. */
    private fun stashAutoplayTracks() {
        val exoPlayer = player ?: return
        // Only ever taken once per stretch of repeat-all: cycling
        // OFF -> ALL -> ONE -> OFF sets the mode three times, and the second
        // and third of those must not overwrite a full stash with the empty
        // queue tail the first one left behind.
        if (repeatAllStash.isNotEmpty()) return
        val dropped = dropAutoplayTracksFromQueue()
        if (dropped.isEmpty()) return
        repeatAllStash = dropped
        repeatAllStashSeed = exoPlayer.currentMediaItem?.mediaId
    }

    /**
     * Puts the stashed AutoPlay tracks back when repeat-all ends.
     *
     * Refused, rather than forced, in the cases where the stash no longer
     * describes the queue: AutoPlay switched off while the loop ran, or the
     * loop played on past the track the stash was taken behind. Both leave
     * [loadAutoplayForCurrentTrack] to fill the queue the ordinary way.
     */
    private fun restoreAutoplayTracks() {
        val exoPlayer = player ?: return
        val stashed = repeatAllStash
        val seed = repeatAllStashSeed
        repeatAllStash = emptyList()
        repeatAllStashSeed = null
        // The seed is stale now either way, so the queue can be topped up again
        // for this track — without this the guard in [loadAutoplayForCurrentTrack]
        // reads a track it has already loaded for and returns, which is how a
        // queue whose stash was refused ended up with nothing after it at all.
        autoplayLoadJob?.cancel()
        autoplayLoadJob = null
        autoplaySeed = null
        if (stashed.isEmpty() || !AppSettings.autoplay.value) return
        if (exoPlayer.currentMediaItem?.mediaId != seed) return
        // A track the listener queued by hand during the loop is not queued
        // twice for having been in the mix before it.
        val present = (0 until exoPlayer.mediaItemCount)
            .mapTo(mutableSetOf()) { exoPlayer.getMediaItemAt(it).mediaId }
        val restored = stashed.filter { it.mediaId !in present }
        if (restored.isEmpty()) return
        exoPlayer.addMediaItems(restored)
    }

    private fun toggleFavoriteFromNotification(videoId: String) {
        val currentSong = player?.currentMediaItem?.toSong()?.takeIf { it.videoId == videoId }
        val localKey = currentSong?.let(::localFavoriteKey)
        if (localKey != null) {
            val nowFavorite = LocalFavoritesStore.toggleFavorite(localKey)
            LikeState.set(videoId, if (nowFavorite) LikeStatus.LIKE else LikeStatus.INDIFFERENT)
            mediaSession?.setCustomLayout(notificationButtons())
            return
        }

        favoriteActionJob?.cancel()
        val previous = LikeState.overrides.value[videoId] ?: LikeStatus.INDIFFERENT
        val target = if (previous == LikeStatus.LIKE) {
            LikeStatus.INDIFFERENT
        } else {
            LikeStatus.LIKE
        }

        // Match the player UI: update both surfaces immediately, then reconcile
        // the optimistic state with YouTube in the background.
        LikeState.set(videoId, target)
        mediaSession?.setCustomLayout(notificationButtons())
        favoriteActionJob = scope.launch {
            YtMusicRepository.rate(videoId, target)
                .onFailure {
                    LikeState.set(videoId, previous)
                    mediaSession?.setCustomLayout(notificationButtons())
                    TrackLog.w("BitChord", "notification favorite failed")
                }
        }
    }

    /**
     * Both players, built identically. Only [ownsSession] differs, and only at
     * construction — it moves at every handoff, see [setSessionOwner].
     *
     * They share the media source factory, so whichever one is arming reads from
     * the same on-disk cache the other is playing out of rather than
     * re-resolving a stream URL for audio that is already local.
     */
    private fun buildPlayer(
        chain: PlaybackAudioChain,
        ownsSession: Boolean = true,
    ): ExoPlayer {
        wireDownmixCallbacks(chain)
        return ExoPlayer.Builder(this)
        .setRenderersFactory(
            silenceSkippingRenderers(
                chain.downmix,
                chain.karaoke,
                chain.spatial,
                chain.surround360,
                chain.parametricEq,
                chain.convolutionEq,
                chain.stereoWidth,
                chain.crossfeed,
                chain.transition,
                chain.replayGain,
                chain.resampler,
                chain.pioneerMsr,
                chain.dseeHx,
                chain.darUpsampler,
                chain.mastering,
            ),
        )
        .setMediaSourceFactory(requireNotNull(mediaSourceFactory))
        .setLoadControl(farBufferingLoadControl())
        // Audio focus is managed by this service so Settings can select one of
        // Android's five focus modes. Applying it in Media3 as well would issue
        // a second normal-gain request and override that selection.
        .setAudioAttributes(AUDIO_ATTRIBUTES, /* handleAudioFocus = */ false)
        .setHandleAudioBecomingNoisy(ownsSession)
        // Back restarts the track once you're this far into it; only a
        // press before that steps to the previous one.
        .setMaxSeekToPreviousPositionMs(BACK_RESTARTS_AFTER_MS)
        .build()
    }

    private fun newSessionPlayer(target: ExoPlayer) = SessionPlayer(
        target,
        { lastPublishedSubtitle },
        ::canStartPlaybackAtCurrentVolume,
        ::prepareReplayGainBeforePlayback,
        { savePlaybackState(target) },
        { cancelReplayGainResumeRequest(target) },
        speakers,
        ::closeLocalCastServers,
        onBeforeManualNavigation = { crossfade?.cancelTransition() },
    )

    /** Configure the silent peer before it starts rendering the incoming file. */
    private fun prepareCrossfadeIncoming(item: MediaItem) {
        val target = spare ?: return
        if (target.currentMediaItem?.mediaId != item.mediaId) return
        spareReplayGainJob?.cancel()
        val generation = ++spareReplayGainGeneration
        spareReplayGainPendingMediaId = item.mediaId
        val chain = spareAudioChain
        val bitPerfect = BitPerfectOutput.ready.value
        chain.downmix.bypassForBitPerfect = bitPerfect
        chain.downmix.config = AppSettings.currentDownmixConfig()
        chain.dseeHx.sourceMediaId = item.mediaId
        chain.dseeHx.sourceCodec = dseeHxCodecFor(item)
        chain.dseeHx.enabled = AppSettings.dseeHxEnabled.value && !bitPerfect &&
            !chain.pioneerMsr.enabled && !AppSettings.darPcmUpsamplingEnabled.value
        configureDseeOutputCapabilities(chain.dseeHx)
        applyParametricEqToChain(chain, item, bitPerfect)
        chain.replayGain.normalizationMediaId = item.mediaId
        chain.replayGain.normalizationBypassed = bitPerfect
        chain.mastering.bypassAll = bitPerfect
        applyVolumeBoost(chain)
        chain.resampler.cutoffHz = if (bitPerfect) 0 else AppSettings.resamplerCutoffHz.value
        chain.spatial.enabled = !bitPerfect && AppSettings.spatialAudio.value &&
            !chain.downmix.isActivelyDownmixing &&
            !AppSettings.surround360Enabled.value && !AppSettings.panorama360Enabled.value &&
            NerdStats.declaredFormat(item.mediaId)?.isDolbyAtmos != true
        chain.surround360.surroundEnabled = AppSettings.surround360Enabled.value
        chain.surround360.panoramaEnabled = AppSettings.panorama360Enabled.value
        chain.surround360.bypassAll = bitPerfect ||
            NerdStats.declaredFormat(item.mediaId)?.isDolbyAtmos == true
        val preventClipping = AppSettings.replayGainPreventClipping.value
        val levelingMode = AppSettings.replayGainLevelingMode.value
        val ebuR128Enabled = AppSettings.ebuR128Enabled.value
        val targetLufs = AppSettings.ebuR128TargetLufs.value
        chain.replayGain.gainDb = 0f
        chain.replayGain.preventClipping = preventClipping
        spareAudioEffectManager?.setAudioSessionId(
            sessionId = target.audioSessionId,
            enabled = com.music.bitchord.data.settings.EqualizerSettings.enabled.value && !bitPerfect,
            bandLevels = com.music.bitchord.data.settings.EqualizerSettings.bandLevels.value,
            bassBoostStrength = com.music.bitchord.data.settings.EqualizerSettings.bassBoostStrength.value,
            virtualizerStrength = com.music.bitchord.data.settings.EqualizerSettings.virtualizerStrength.value,
        )
        updateAudioEffectsEnabled()

        val song = item.toSong()
        if (bitPerfect || (!AppSettings.replayGainEnabled.value && !ebuR128Enabled) ||
            (song.localUri.isNullOrBlank() && song.localPath.isNullOrBlank())
        ) {
            spareReplayGainPendingMediaId = null
            return
        }

        spareReplayGainJob = scope.launch {
            val gain = if (ebuR128Enabled) {
                ReplayGainReader.readLufsGainDb(
                    context = applicationContext,
                    song = song,
                    targetLufs = targetLufs,
                    useAlbumGain = AppSettings.replayGainAlbumMode.value,
                    preventClipping = preventClipping,
                ) ?: 0f
            } else {
                ReplayGainReader.readGainDb(
                    context = applicationContext,
                    song = song,
                    useAlbumGain = AppSettings.replayGainAlbumMode.value,
                    preampDb = AppSettings.replayGainPreampDb.value,
                    preventClipping = preventClipping,
                    levelingMode = levelingMode,
                )
            }
            if (isActive && generation == spareReplayGainGeneration && spare === target &&
                target.currentMediaItem?.mediaId == item.mediaId
            ) {
                chain.replayGain.gainDb = gain
                spareReplayGainPendingMediaId = null
            }
        }
    }

    /** The crossfade decoder is kept idle until its tag-based gain is ready. */
    private suspend fun awaitCrossfadeIncomingReady(item: MediaItem) {
        val target = spare ?: return
        if (target.currentMediaItem?.mediaId != item.mediaId) return
        if (spareReplayGainPendingMediaId == item.mediaId) spareReplayGainJob?.join()
        if (target.currentMediaItem?.mediaId == item.mediaId && spareReplayGainPendingMediaId == item.mediaId) {
            throw IllegalStateException("ReplayGain lookup did not finish for the incoming track")
        }
    }

    private fun createCrossfadeController() = CrossfadeController(
        scope = scope,
        active = { requireNotNull(player) },
        standby = { requireNotNull(spare) },
        onHandoff = ::adoptPlayer,
        analysisFor = { item -> trackAnalyzer.analysisFor(item.mediaId) },
        requestAnalysis = { item, durationMs ->
            item.localConfiguration?.uri?.let { uri ->
                trackAnalyzer.request(item.mediaId, uri, durationMs / 1000.0)
            }
        },
        filters = object : TransitionFilters {
            override fun incoming(lowPassHz: Float, highPassHz: Float) =
                activeAudioChain.transition.setCutoffs(lowPassHz, highPassHz)

            override fun outgoing(lowPassHz: Float, highPassHz: Float) =
                spareAudioChain.transition.setCutoffs(lowPassHz, highPassHz)

            override fun incomingLeadMs(): Long = activeAudioChain.transition.leadUs / 1000

            override fun outgoingLeadMs(): Long = spareAudioChain.transition.leadUs / 1000

            override fun incomingEcho(delaySeconds: Float, send: Float, dry: Float) =
                activeAudioChain.transition.setEcho(delaySeconds, send, dry)

            override fun outgoingEcho(delaySeconds: Float, send: Float, dry: Float) =
                spareAudioChain.transition.setEcho(delaySeconds, send, dry)

            override fun parkEchoes() {
                activeAudioChain.transition.parkEcho()
                spareAudioChain.transition.parkEcho()
            }
        },
        analysisRunningFor = { item -> trackAnalyzer.isAnalysing(item.mediaId) },
        onArmIncoming = { item, _ -> prepareCrossfadeIncoming(item) },
        awaitIncomingReady = ::awaitCrossfadeIncomingReady,
        onBlendHeadroom = { trim ->
            activeAudioChain.replayGain.blendTrim = trim
            spareAudioChain.replayGain.blendTrim = trim
        },
        versionSwapActive = { false },
        onSettled = { eachPlayer { applyPlaybackParameters(it) } },
        trackCrossfadeDurationMs = { item ->
            TrackPlaybackSettings.profileFor(item.mediaId)
                ?.takeIf { it.crossfadeOverride }
                ?.crossfadeDurationMs
                ?: PlaylistPlaybackSettings.profileFor(
                    item.mediaMetadata.extras?.getString(EXTRA_PLAYLIST_PROFILE_ID),
                )?.takeIf { it.crossfadeOverride }?.crossfadeDurationMs
                ?: PlaylistPlaybackSettings.profileFor(
                    item.mediaMetadata.extras?.getString(EXTRA_ALBUM_PROFILE_ID),
                )?.takeIf { it.crossfadeOverride }?.crossfadeDurationMs
        },
        playbackSpeedFor = ::effectivePlaybackSpeed,
        skipSilenceFor = ::effectiveSkipSilence,
    )

    /** Moves the session onto the already-playing incoming decoder at mid-fade. */
    private fun adoptPlayer(outgoing: ExoPlayer, incoming: ExoPlayer) {
        if (player !== outgoing || spare !== incoming) return
        outgoing.setHandleAudioBecomingNoisy(false)
        incoming.setHandleAudioBecomingNoisy(true)
        outgoing.removeListener(playbackListener)
        outgoing.removeAnalyticsListener(formatListener)

        player = incoming
        spare = outgoing
        val previousChain = activeAudioChain
        activeAudioChain = spareAudioChain
        spareAudioChain = previousChain
        activeAudioChain.mastering.isPrimaryChain = true
        spareAudioChain.mastering.isPrimaryChain = false
        val previousEffects = audioEffectManager
        audioEffectManager = spareAudioEffectManager
        spareAudioEffectManager = previousEffects
        incoming.addListener(playbackListener)
        incoming.addAnalyticsListener(formatListener)
        AppSettings.audioSessionId.value = incoming.audioSessionId
        mediaSession?.player = newSessionPlayer(incoming)

        onTrackBecameCurrent(
            incoming.currentMediaItem,
            previousEnded = true,
            reason = Player.MEDIA_ITEM_TRANSITION_REASON_AUTO,
            alreadyAudible = true,
        )
        autoplayLoadJob?.cancel()
        autoplayLoadJob = null
        autoplaySeed = null
        loadAutoplayForCurrentTrack()
        loadLyricsForCurrentTrack()
        if (incoming.isPlaying) startLyricsTicker() else stopLyricsTicker()
        mediaSession?.setCustomLayout(notificationButtons())
        publishWidgetState()
    }

    /**
     * Where a tap on the session lands. Media3 uses this both as the media
     * notification's contentIntent and as the session activity handed to the
     * platform MediaSession.
     *
     * This is not cosmetic on One UI: Samsung's Now Bar / Live Notification
     * chip is a launcher for the session, so a session that advertises nowhere
     * to go is skipped and only the plain shade notification survives. Same
     * reason the notification itself was previously un-tappable.
     */
    private fun sessionActivity(): PendingIntent = PendingIntent.getActivity(
        this,
        0,
        Intent(this, MainActivity::class.java)
            .setAction(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            // MainActivity is singleTask, so this resumes the existing task
            // rather than stacking a second copy of the UI.
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun registerCurrentPlay() {
        val song = player?.currentMediaItem?.toSong() ?: return
        if (song.isHeadphoneBurnIn) return
        PlaybackTracker.onPlaying(song.videoId)
        updateCurrentLocalPlayStats(isPlaying = true, song = song)
    }

    /** Tracks only audible time; pausing or changing tracks closes the current segment. */
    private fun updateCurrentLocalPlayStats(isPlaying: Boolean, song: Song?) {
        // Audio opened from a file manager is a real listen too. The preview
        // flag only controls the temporary one-file queue and popup; it must
        // not exclude that track from recent/most-played statistics.
        val statsSong = song?.takeUnless { it.isLiveRadio || it.isOnsenAudio || it.isRssAudio }
        val songId = statsSong?.let(::localPlayStatsIdentity)
        if (songId != null && songId != currentPlayStatsSongId) {
            finishCurrentLocalPlayStatsSegment()
            currentPlayStatsRecorded = false
            currentPlayStatsElapsedMs = 0L
            currentPlayStatsSegmentStartedAtMs = 0L
            currentPlayStatsSongId = songId
        }
        if (songId != null) currentPlayStatsSong = statsSong

        val now = SystemClock.elapsedRealtime()
        if (isPlaying && songId != null && !currentPlayStatsRecorded) {
            if (currentPlayStatsSegmentStartedAtMs == 0L) {
                currentPlayStatsSegmentStartedAtMs = now
            }
        } else if (!isPlaying) {
            finishCurrentLocalPlayStatsSegment(now)
        }
        recordCurrentLocalPlayStatsIfQualified(now)
    }

    private fun finishCurrentLocalPlayStatsSegment(now: Long = SystemClock.elapsedRealtime()) {
        val segmentStartedAt = currentPlayStatsSegmentStartedAtMs
        if (segmentStartedAt > 0L) {
            currentPlayStatsElapsedMs += (now - segmentStartedAt).coerceAtLeast(0L)
            currentPlayStatsSegmentStartedAtMs = 0L
        }
        recordCurrentLocalPlayStatsIfQualified(now)
    }

    private fun recordCurrentLocalPlayStatsIfQualified(now: Long = SystemClock.elapsedRealtime()) {
        if (currentPlayStatsRecorded) return
        if (currentPlayStatsSongId == null) return
        val song = currentPlayStatsSong ?: return
        val activeSegmentMs = if (currentPlayStatsSegmentStartedAtMs > 0L) {
            (now - currentPlayStatsSegmentStartedAtMs).coerceAtLeast(0L)
        } else {
            0L
        }
        val requiredMs = AppSettings.recentlyPlayedThresholdSeconds.value * 1_000L
        if (currentPlayStatsElapsedMs + activeSegmentMs >= requiredMs) {
            currentPlayStatsRecorded =
                LocalPlayStatsStore.recordPlay(applicationContext, song).playedCount > 0
        }
    }

    private fun localPlayStatsIdentity(song: Song): String? =
        listOfNotNull(song.localUri, song.videoId, song.localPath)
            .firstOrNull(String::isNotBlank)

    private fun resetCurrentLocalPlayStatsForTrackChange() {
        finishCurrentLocalPlayStatsSegment()
        currentPlayStatsRecorded = false
        currentPlayStatsSongId = null
        currentPlayStatsSong = null
        currentPlayStatsElapsedMs = 0L
        currentPlayStatsSegmentStartedAtMs = 0L
    }

    /** Reads local tags off the playback thread and applies the result only if this track is still current. */
    private fun replayGainTrackKey(mediaId: String?, song: Song?): String =
        listOf(mediaId, song?.localUri, song?.localPath).joinToString("|")

    private fun replayGainConfigToken(
        mediaId: String?,
        song: Song?,
        enabled: Boolean,
        ebuR128Enabled: Boolean,
        targetLufs: Float,
        bitPerfect: Boolean,
        albumMode: Boolean,
        preampDb: Float,
        preventClipping: Boolean,
        levelingMode: ReplayGainLevelingMode,
    ): String = listOf(
        mediaId,
        song?.localUri,
        song?.localPath,
        enabled,
        ebuR128Enabled,
        targetLufs,
        bitPerfect,
        albumMode,
        preampDb,
        preventClipping,
        levelingMode,
    ).joinToString("|")

    private fun pauseForReplayGainLookup(target: ExoPlayer) {
        if (target.playWhenReady) {
            TrackLog.d("ReplayGain", "holding playback until local gain lookup completes", about = target.currentMediaItem?.mediaId)
            target.playWhenReady = false
        }
    }

    private fun releaseReplayGainGate(target: ExoPlayer, mediaId: String?) {
        if (replayGainGatePlayer !== target || replayGainPendingMediaId != null) return
        val shouldResume = replayGainResumeRequested
        replayGainGatePlayer = null
        replayGainResumeRequested = false
        if (shouldResume && !speakers.active && target.currentMediaItem?.mediaId == mediaId &&
            canStartPlaybackAtCurrentVolume()
        ) {
            TrackLog.d("ReplayGain", "local gain lookup complete; resuming playback", about = mediaId)
            target.playWhenReady = true
        }
    }

    private fun cancelReplayGainResumeRequest(target: ExoPlayer) {
        if (replayGainGatePlayer === target) replayGainResumeRequested = false
    }

    /** Carries the already-applied gain from a crossfade's preloaded PCM chain. */
    private fun adoptPreparedReplayGainForCurrentTrack(mediaItem: MediaItem?) {
        val song = mediaItem?.toSong()
        val mediaId = mediaItem?.mediaId
        val ebuR128Enabled = AppSettings.ebuR128Enabled.value
        val enabled = AppSettings.replayGainEnabled.value || ebuR128Enabled
        val targetLufs = AppSettings.ebuR128TargetLufs.value
        val bitPerfect = BitPerfectOutput.ready.value
        val albumMode = AppSettings.replayGainAlbumMode.value
        val preampDb = AppSettings.replayGainPreampDb.value
        val preventClipping = AppSettings.replayGainPreventClipping.value
        val levelingMode = AppSettings.replayGainLevelingMode.value
        replayGainLookupJob?.cancel()
        replayGainConfigToken = replayGainConfigToken(
            mediaId, song, enabled, ebuR128Enabled, targetLufs, bitPerfect, albumMode, preampDb, preventClipping, levelingMode,
        )
        replayGainTrackKey = replayGainTrackKey(mediaId, song)
        replayGainPendingMediaId = null
        replayGainGatePlayer = null
        replayGainResumeRequested = false
    }

    /** Reads local tags before the active renderer is allowed to emit a track's first PCM buffer. */
    private fun updateReplayGainForCurrentTrack(
        force: Boolean = false,
        gatePlayback: Boolean = true,
        playbackRequested: Boolean = false,
    ) {
        val target = player
        val mediaItem = target?.currentMediaItem
        val song = mediaItem?.toSong()
        val mediaId = mediaItem?.mediaId
        activeAudioChain.replayGain.normalizationMediaId = mediaId
        val ebuR128Enabled = AppSettings.ebuR128Enabled.value
        val enabled = AppSettings.replayGainEnabled.value || ebuR128Enabled
        val targetLufs = AppSettings.ebuR128TargetLufs.value
        val bitPerfect = BitPerfectOutput.ready.value
        val albumMode = AppSettings.replayGainAlbumMode.value
        val preampDb = AppSettings.replayGainPreampDb.value
        val preventClipping = AppSettings.replayGainPreventClipping.value
        val levelingMode = AppSettings.replayGainLevelingMode.value
        val token = replayGainConfigToken(
            mediaId, song, enabled, ebuR128Enabled, targetLufs, bitPerfect, albumMode, preampDb, preventClipping, levelingMode,
        )
        val trackKey = replayGainTrackKey(mediaId, song)
        val trackChanged = trackKey != replayGainTrackKey
        val previousGateWantedPlayback = replayGainGatePlayer === target && replayGainResumeRequested
        val playbackIntent = previousGateWantedPlayback || target?.playWhenReady == true || playbackRequested
        if (!force && token == replayGainConfigToken) {
            if (gatePlayback && !speakers.active && mediaId != null &&
                replayGainPendingMediaId == mediaId && target?.playWhenReady == true
            ) {
                replayGainResumeRequested = true
                if (target != null) pauseForReplayGainLookup(target)
            }
            return
        }

        replayGainConfigToken = token
        if (trackChanged) {
            replayGainTrackKey = trackKey
            replayGainLookupJob?.cancel()
            replayGainPendingMediaId = null
            replayGainGatePlayer = null
            replayGainResumeRequested = false
            if (previousGateWantedPlayback && target != null) {
                // A manual next/seek while the old track was held for its tags
                // should keep playing the newly selected track after its own
                // tags are ready.
                replayGainGatePlayer = target
                replayGainResumeRequested = true
            }
            activeAudioChain.replayGain.gainDb = 0f
        } else {
            // A settings change for the same track should not momentarily
            // remove the gain already being heard. Keep it until the refreshed
            // tag calculation replaces it.
            replayGainLookupJob?.cancel()
        }
        replayGainLookupJob?.cancel()
        activeAudioChain.replayGain.preventClipping = preventClipping
        val preparedGain = mediaId?.let { prefetchedReplayGain.remove(it) }
        if (preparedGain?.configToken == token) {
            activeAudioChain.replayGain.gainDb = preparedGain.gainDb
            replayGainPendingMediaId = null
            if (target != null && replayGainGatePlayer === target) releaseReplayGainGate(target, mediaId)
            TrackLog.d("ReplayGain", "applied prefetched gain without pausing at track boundary", about = mediaId)
            return
        }
        if (!enabled || bitPerfect || song == null ||
            (song.localUri.isNullOrBlank() && song.localPath.isNullOrBlank())
        ) {
            activeAudioChain.replayGain.gainDb = 0f
            replayGainPendingMediaId = null
            if (target != null && replayGainGatePlayer === target) releaseReplayGainGate(target, mediaId)
            return
        }

        val wasAlreadyPending = replayGainPendingMediaId == mediaId && replayGainGatePlayer === target
        val shouldGate = gatePlayback && !speakers.active && target != null && mediaId != null &&
            (trackChanged || wasAlreadyPending || playbackIntent)
        if (shouldGate) {
            replayGainGatePlayer = target
            replayGainResumeRequested = playbackIntent
            replayGainPendingMediaId = mediaId
            if (target.playWhenReady) pauseForReplayGainLookup(target)
        } else if (wasAlreadyPending) {
            // A forced settings refresh can replace a pending read while its
            // playback gate is already holding the first buffer.
            replayGainGatePlayer = target
            replayGainResumeRequested = previousGateWantedPlayback
        }
        replayGainPendingMediaId = mediaId

        replayGainLookupJob = scope.launch {
            val gain = try {
                if (ebuR128Enabled) {
                    ReplayGainReader.readLufsGainDb(
                        context = applicationContext,
                        song = song,
                        targetLufs = targetLufs,
                        useAlbumGain = albumMode,
                        preventClipping = preventClipping,
                    ) ?: 0f
                } else {
                    ReplayGainReader.readGainDb(
                        context = applicationContext,
                        song = song,
                        useAlbumGain = albumMode,
                        preampDb = preampDb,
                        preventClipping = preventClipping,
                        levelingMode = levelingMode,
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                TrackLog.w("BitChord", "ReplayGain metadata lookup failed; using unity gain", error, about = mediaId)
                0f
            }
            if (isActive && player === target && target?.currentMediaItem?.mediaId == mediaId &&
                replayGainConfigToken == token
            ) {
                activeAudioChain.replayGain.gainDb = gain
                replayGainPendingMediaId = null
                if (target != null) releaseReplayGainGate(target, mediaId)
            }
        }
    }

    /**
     * Called before a play command reaches ExoPlayer. If local ReplayGain tags
     * are still being read, the asynchronous lookup resumes this player only
     * after its processor has received the final gain.
     */
    private fun prepareReplayGainBeforePlayback(target: ExoPlayer): Boolean {
        if (target !== player || speakers.active) return true
        updateReplayGainForCurrentTrack(playbackRequested = true)
        val mediaId = target.currentMediaItem?.mediaId ?: return true
        if (replayGainPendingMediaId != mediaId) return true
        replayGainGatePlayer = target
        replayGainResumeRequested = true
        if (target.playWhenReady) pauseForReplayGainLookup(target)
        return false
    }

    /**
     * Everything that has to happen when a different song becomes the one
     * playing: history, scrobbles, ListenBrainz, the sleep timer, read-ahead
     * and the second look for a better copy.
     *
     * Called from two places, and it has to be, because there are now two ways
     * for the current song to change. ExoPlayer's own item transition covers
     * the ordinary ones — the queue advancing, a skip, a repeat. A crossfade
     * covers none of them: the incoming track starts life as the *first* item
     * of the other player, which fires a transition on a player nothing is
     * listening to yet, so [adoptPlayer] calls this by hand at the handoff.
     * Before that split existed this logic lived inside the callback, and
     * moving to two players would have silently stopped every crossfaded track
     * from being scrobbled, recorded, or read ahead for.
     *
     * @param previousEnded whether the song being replaced ran to its end, as
     *   opposed to being skipped past. Only an ended song is a listen.
     * @param alreadyAudible whether the track was already sounding when it
     *   became current, which is only true of a crossfade handoff.
     */
    private fun onTrackBecameCurrent(
        mediaItem: MediaItem?,
        previousEnded: Boolean,
        reason: Int,
        alreadyAudible: Boolean = false,
    ) {
        val exoPlayer = player ?: return
        if (exoPlayer.currentMediaItem?.toSong()?.isHeadphoneBurnIn == true) return
        if (crossfade?.isTransitioning() != true) applyPlaybackParameters(exoPlayer)
        ABRepeatController.clearForDifferentTrack(mediaItem?.mediaId)
        resetCurrentLocalPlayStatsForTrackChange()
        if (alreadyAudible) {
            adoptPreparedReplayGainForCurrentTrack(mediaItem)
        } else {
            updateReplayGainForCurrentTrack()
        }

        // A crossfade handoff never fires [formatListener] for the entering
        // track — [CrossfadeController] starts its decoder during ARMING,
        // while the listener is still on the outgoing player, and it isn't
        // reattached until this handoff, by which point the format has
        // already been reported once and won't be again. The claim from
        // source resolution stands in until the decoder itself confirms or
        // corrects it — see [formatListener]'s onAudioInputFormatChanged.
        activeTrackIsDolbyAtmos = NerdStats.declaredFormat(mediaItem?.mediaId)?.isDolbyAtmos == true
        applySpatialAudioEnabled()
        updateAdvancedAudioEffects()
        updateAudioEffectsEnabled()

        // Keep a real, bounded history in the player rather than merely hiding
        // old rows in Compose. MediaController mirrors the playlist across the
        // session boundary, persistence snapshots it, and crossfade duplicates
        // it onto the standby player, so letting completed entries accumulate
        // made every one of those paths progressively more expensive.
        val expiredHistory = queueHistoryTrimCount(exoPlayer.currentMediaItemIndex)
        if (expiredHistory > 0) {
            if (exoPlayer.repeatMode == Player.REPEAT_MODE_ALL) {
                // Repeat-all still means the whole queue. Rotate history that
                // has fallen out of the visible 25-song window to the end
                // instead of deleting it; it becomes upcoming again in the
                // same order and the loop can continue indefinitely.
                repeat(expiredHistory) {
                    exoPlayer.moveMediaItem(0, exoPlayer.mediaItemCount - 1)
                }
            } else {
                exoPlayer.removeMediaItems(0, expiredHistory)
            }
        }
        // A *different* track is a clean slate for [recoverFrom], and so is the
        // same track becoming current for any reason other than that method's
        // own retry. The distinction is the whole of the reported loading loop.
        //
        // This was an unconditional clear, on the reasoning that the count exists
        // to stop one broken stream looping rather than to hold a grudge for the
        // session — and that reasoning is right about the listener pressing play
        // again, which is why it is kept below. What it missed is that "a track
        // became current" is not the same event as "something other than the
        // retry happened": ExoPlayer fires a transition for PLAYLIST_CHANGED and
        // for SEEK, and [recoverFrom]'s recovery *is* a seek — so the counter was
        // reset by the very retries it was counting. The report shows four resets
        // in 2m41s, each followed by a fresh "attempt 1", eight failures against
        // a budget of two, and roughly twenty-seven full resolve walks for one
        // unplayable track. [retryingMediaId] is the one case that must not
        // reset; everything else still does.
        val becameCurrent = mediaItem?.mediaId
        if (becameCurrent == null || becameCurrent != retryingMediaId) {
            recoveries.clear()
        }
        retryingMediaId = null

        // Where the wait starts, for the log in onIsPlayingChanged — unless
        // there was no wait. A crossfaded track has been audible for as long as
        // it has been current, so `onIsPlayingChanged` will never fire for it
        // and an armed timer would sit there until some unrelated buffering
        // blip tripped it, reporting a wait of seconds for a track that started
        // instantly. Measured one at 16871ms.
        trackSelectedAt = if (alreadyAudible) null else SystemClock.elapsedRealtime()
        if (alreadyAudible) {
            TrackLog.d(
                "BitChord",
                "TIMING first audio: 0ms, the crossfade covered it",
                about = mediaItem?.mediaId,
            )
            // The other way a track becomes audible. `onIsPlayingChanged` never
            // fires across a crossfade handoff — the incoming track has been
            // sounding since before it was current — so without this a blended
            // advance would leave every track looking like it never started.
            audibleMediaId = mediaItem?.mediaId
            consecutiveErrorSkips = 0
        }
        // And the same instant on the wall clock, which is the one
        // logcat stamps its lines with — see [TrackLog].
        mediaItem?.mediaId?.let(TrackLog::onTrackStarted)
        TrackLog.d(
            "BitChord",
            "TIMING track selected: ${mediaItem?.mediaId} (reason=$reason)",
            about = mediaItem?.mediaId,
        )

        // currentPosition already belongs to the new item by now, so
        // the outgoing track is closed out on the last sampled value.
        PlaybackTracker.onTrackChanged(lastPositionSeconds)
        lastPositionSeconds = 0

        // Scrobbling: stop old song, start new song
        scrobbleManager?.onSongStop()
        // And the local record, which needs the transition even when the track
        // id doesn't change: repeat-one plays the same song again, and without
        // this the second play through is a continuation of the first and is
        // never counted.
        ListeningRecorder.onStopped()
        val newSong = mediaItem?.toSong()
        restoreLongTrackPosition(exoPlayer, newSong)
        val durationMs = exoPlayer.duration.takeIf { it > 0 }
        if (exoPlayer.isPlaying) {
            scrobbleManager?.onSongStart(newSong, durationMs)
        }

        // ListenBrainz: submit finished for old song, playing_now for new song.
        // The finished listen only counts when the track actually ended —
        // an auto-advance, a repeat, or a crossfade at the very end. A
        // manual skip (SEEK) means the song wasn't listened to, so it must
        // not be scrobbled.
        val ended = previousEnded
        val prevSong = listenBrainzSong
        val prevStart = listenBrainzStartMs
        if (prevSong != null && ended && prevStart > 0L) {
            submitListenBrainzFinished(prevSong, prevStart, listenBrainzDurationMs)
        }
        listenBrainzSong = newSong
        listenBrainzStartMs = if (exoPlayer.isPlaying) System.currentTimeMillis() else 0L
        listenBrainzDurationMs = durationMs
        if (newSong != null && exoPlayer.isPlaying) {
            submitListenBrainzPlayingNow(newSong, 0L, durationMs)
        }

        // Discord: the whole of "live updating" for a card whose bar Discord
        // draws itself. Only a track change needs a new presence; the countdown
        // in between is Discord's own arithmetic.
        if (exoPlayer.isPlaying) pushDiscordPresence(exoPlayer)

        // With Repeat off, keep the old one-track stop available as a setting.
        // Otherwise ExoPlayer advances through the queued tracks and its normal
        // STATE_ENDED handling stops at the end of the queue.
        val shouldStopAndClose =
            (exoPlayer.repeatMode == Player.REPEAT_MODE_OFF &&
                !AppSettings.advanceQueueWhenRepeatOff.value) ||
                SingleSongPlaybackManager.enabled.value
        if (ended && (SleepTimer.afterTrack.value || shouldStopAndClose)) {
            exoPlayer.pause()
            if (shouldStopAndClose) {
                if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO && exoPlayer.hasPreviousMediaItem()) {
                    exoPlayer.seekToPreviousMediaItem()
                    exoPlayer.pause()
                }
                SingleSongPlaybackManager.triggerClosePlayer()
            }
            SleepTimer.cancel()
        }
        if (exoPlayer.isPlaying) registerCurrentPlay()
        savePlaybackState(exoPlayer)
        prefetchAround(exoPlayer)
        // The second look belongs to the track it was started for; the
        // queue moving on ends it, whatever it had found — and starts
        // the new track's own, which nothing else here would. The
        // track arriving has usually been resolved already, by
        // ExoPlayer preparing the next item while this one played, so
        // it is pending by now; the ones that aren't are picked up by
        // the sampler in [reportProgress].
        upgradeJob?.cancel()
        lookForBetterCopy(exoPlayer)
        // Covers crossfades too: a blended advance never reaches
        // onMediaItemTransition, and [adoptPlayer] calls this handler by hand.
        publishWidgetState()
        loadLyricsForCurrentTrack()
        if (exoPlayer.isPlaying) startLyricsTicker()
        // Cleared rather than re-published. The renderer is still
        // configured for the track that just ended at this point, so
        // reading the format here reports the *previous* song — which
        // is how a lossy track spent its whole resolve showing the
        // "Hi-Res Lossless" badge the track before it had earned.
        // Nothing measured is better than something wrong, and the
        // gap is exactly when "Loading lossless" should be showing
        // instead. The periodic sampler below and
        // onAudioInputFormatChanged both re-publish once the decoder
        // has actually settled on this track, so the same-format case
        // the old call was here to cover is still covered.
        NerdStats.current.value = null
    }

    /** The background hunt for a better copy of whatever is playing. */
    private var upgradeJob: Job? = null

    /** Which track [upgradeJob] is hunting for — see [lookForBetterCopy]. */
    private var upgradeFor: String? = null

    /**
     * How many times each track has been picked up off the floor, so a stream
     * that fails the same way every time stops rather than loops. Reset when
     * the queue genuinely moves on, not when a track merely re-prepares.
     */
    private val recoveries = mutableMapOf<String, Int>()

    /**
     * The track [recoverFrom] is about to seek-and-prepare, so that the
     * transition its own retry may fire can be told from the queue moving on or
     * the listener asking again — see [onTrackBecameCurrent]. Cleared by the
     * transition it describes, the same way [swappingMediaId] is.
     */
    private var retryingMediaId: String? = null

    /**
     * Media3's retry budget, with one thing added: a load error that cannot
     * succeed on a second attempt does not get one.
     *
     * There was no policy here at all, which meant
     * [DefaultLoadErrorHandlingPolicy] — three tries at a 1s/2s/3s backoff,
     * against *any* IOException. Stacked on top of this service's own
     * [MAX_RECOVERIES] counter and read-ahead's independent resolves, that is
     * where the "infinite loading" came from: the app logged
     * "leaving it alone" after its third attempt, and then Media3 quietly
     * started a fourth on its own schedule — visible in the report as a full
     * resolve walk beginning with no track selection before it, forty seconds
     * after the app had given up. Nothing in the log named it, because nothing
     * in the app had asked for it.
     *
     * Only [PermanentlyUnplayableException] is refused, and it is
     * refused rather than delayed because the resolver has already established
     * the answer cannot change — it is the type it uses to say exactly that.
     * Everything else keeps the default behaviour, which is right: a shaped
     * response or a dropped connection is worth another go.
     */
    private class PermanentAwareLoadErrorPolicy : DefaultLoadErrorHandlingPolicy() {
        override fun getRetryDelayMsFor(loadErrorInfo: LoadErrorHandlingPolicy.LoadErrorInfo): Long {
            if (isPermanent(loadErrorInfo.exception)) return C.TIME_UNSET
            return super.getRetryDelayMsFor(loadErrorInfo)
        }

        private fun isPermanent(error: Throwable?): Boolean {
            var cause = error
            var depth = 0
            while (cause != null && depth++ < CAUSE_DEPTH) {
                if (cause is PermanentlyUnplayableException ||
                    cause is StreamResolver.PermanentlyUnplayableException
                ) return true
                cause = cause.cause?.takeIf { it !== cause }
            }
            return false
        }

        private companion object {
            /** Media3 and the coroutine machinery both wrap; nothing nests deeper than this. */
            const val CAUSE_DEPTH = 8
        }
    }

    /**
     * Puts a track that died mid-read back on its feet.
     *
     * Two things get thrown away before trying again, because both have been
     * seen to be the actual fault and neither is visible from the exception:
     *
     *  - The cached bytes. An entry filled from two different files reads
     *    fine until playback reaches the seam and then throws forever, and no
     *    number of retries against the same entry will do anything else.
     *  - The choice of who serves the track. If the source that was picked is
     *    the one handing over something unreadable, resolving again from
     *    scratch is the only way to land anywhere else.
     *
     * The position is kept: this should look like a hiccup, not like the song
     * starting over.
     */
    private fun recoverFrom(error: PlaybackException, player: ExoPlayer) {
        val item = player.currentMediaItem ?: return
        val mediaId = item.mediaId
        if (item.mediaId.startsWith("onsen:") || item.toSong().isOnsenAudio || item.toSong().isRssAudio) {
            // The Onsen CDN is a direct HLS source, so clearing the cache or
            // resolving another catalogue cannot fix a DNS/connection failure.
            // Re-preparing here created an endless BUFFERING spinner on devices
            // whose resolver rejects the CDN. Stop cleanly and let an explicit
            // play request start a fresh attempt.
            recoveries.remove(mediaId)
            TrackLog.w("BitChord", "Onsen stream failed; waiting for a manual retry", error, about = mediaId)
            player.stop()
            Toast.makeText(applicationContext, if (item.toSong().isRssAudio) R.string.radio_play_failed else R.string.radio_onsen_play_failed, Toast.LENGTH_LONG).show()
            return
        }
        val uri = item.localConfiguration?.uri
        val position = player.currentPosition.coerceAtLeast(0L)
        val attempts = recoveries.getOrDefault(mediaId, 0) + 1
        recoveries[mediaId] = attempts
        TrackLog.w(
            "BitChord",
            "playback failed for $mediaId at ${position}ms (${error.errorCodeName}), attempt $attempts",
            error,
            about = mediaId,
        )
        // A local file that is not there is the one failure retrying cannot
        // touch, and the only one where the fix is to stop asking for the file.
        //
        // Everything below this point recovers a *stream*: it discards cached
        // bytes, releases the choice of who serves the track, and prepares the
        // same item again. Against `file:///…/Drake - Janice STFU.m4a` that is
        // all wasted — the uri is baked into the item already in the timeline,
        // so `prepare()` reopens the identical dead path and fails identically.
        // Observed as eight `ERROR_CODE_IO_FILE_NOT_FOUND`s in three seconds
        // against a download whose file had been deleted from a file manager,
        // ending in a track that simply refused to play.
        //
        // Rebuilding the item without its local uri is what turns that into a
        // stream, and dropping the record is what stops the next play walking
        // into the same hole. Deliberately ahead of the verdict and the attempt
        // budget below: this is not an attempt spent, it is a different source.
        if (error.errorCode == PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND &&
            restreamMissingLocalFile(player, item, uri, position)
        ) {
            return
        }
        // A manifest read as audio is not a broken stream, and everything below
        // this line would treat it as one. Ahead of the verdict and the attempt
        // budget for the same reason as the local-file case above: this is not
        // an attempt spent on the same stream, it is the same stream opened
        // correctly for the first time.
        if (error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED &&
            replayAsManifest(player, item, uri, position)
        ) {
            return
        }
        // Giving up on the *retry*, not on everything below it.
        //
        // A track that has exhausted its attempts is not finished with.
        // [recoveries] is cleared the moment any track becomes current, so the
        // listener who presses play again gets a fresh count — and used to get,
        // along with it, the exact URL that had just failed three times.
        // [StreamChoice] outlives this method by [StreamChoice.TTL_MS], and the
        // resolving factory reads it *before* it resolves anything, so the
        // replay failed instantly and in silence: no resolve logged, no lookup
        // attempted, and none of the refusals recorded below ever consulted,
        // because reaching them means getting as far as resolving. Fifteen
        // minutes of a track that cannot be played and does not even try, which
        // to the listener is a track that is permanently broken. Reported as
        // "sometimes songs don't play even if I've played it before", and the
        // 1.4 log of one shows it exactly — a selection, five seconds, a 404,
        // and not one resolver line in between.
        //
        // So everything from here to the discard runs either way, and only the
        // seek-and-prepare at the end is skipped.
        //
        // A verdict counts as exhausting the attempts immediately. The resolver
        // only throws [StreamResolver.PermanentlyUnplayableException] once it has
        // established that no client, no session and no extraction can serve the
        // track, so the two further attempts this would otherwise spend are two
        // more full walks for an answer already in hand — and in the report they
        // were exactly that, at roughly seventeen youtubei requests each.
        val verdict = permanentReason(error)
        val givingUp = verdict != null || attempts > MAX_RECOVERIES
        // A track that has never made a sound has *failed to start*, whatever
        // the error was, and the queue should move past it once the attempts are
        // spent — see [skipReason]. Read here rather than after the delay below,
        // because the seek-and-prepare of an unrelated recovery could move the
        // player on in between.
        val neverStarted = audibleMediaId != mediaId
        if (verdict != null) {
            TrackLog.w("BitChord", "$mediaId cannot be played: $verdict", about = mediaId)
        } else if (givingUp) {
            TrackLog.w("BitChord", "$mediaId has failed $attempts times; leaving it alone", about = mediaId)
        }
        // The upgraded rendition goes with the cache entry it lived in, so the
        // marker on the URI would otherwise point at nothing.
        QualityUpgrade.forget(mediaId)
        // A track that died on an upgraded URI died on the *upgrade*, and it
        // must not be offered that same swap again the moment it recovers.
        // Left unrecorded, the second look starts over on the retry, finds the
        // same FLAC at the same dead URL, cuts the audio for it again, and
        // fails again — twice more before [MAX_RECOVERIES] stops it. Observed
        // on a Tidal URL answering ERROR_CODE_IO_BAD_HTTP_STATUS.
        if (uri?.let(QualityUpgrade::cacheTag) != null) {
            QualityUpgrade.refuseUpgrades(mediaId)
        }
        // Whatever failed took its claimed format with it. The stream that
        // recovers is a different one and has not promised anything yet, so
        // leaving the old claim behind is how a badge earned by a FLAC ends up
        // sitting over the Opus that replaced it.
        NerdStats.clearDeclared(mediaId)
        // A track that died on a substituted stream died on the *substitution*,
        // and the retry must not be free to make the same one again. The lookup
        // behind it is deterministic and, by the second attempt, cached — so it
        // wins the race against YouTube by the same margin it won it the first
        // time and hands back the identical dead URL, until [MAX_RECOVERIES]
        // stops trying. That is a track that never plays at all while a working
        // YouTube URL sits in [StreamResolver]'s cache, resolved and unused.
        // The same reasoning as [QualityUpgrade.refuseUpgrades] above, for the
        // substitution that happens *before* the first note rather than after.
        // Read before the forget below, which is what clears the evidence.
        uri?.getQueryParameter("v")?.takeIf(StreamChoice::isSubstitute)?.let { videoId ->
            StreamChoice.refuseSubstitutes(videoId)
            TrackLog.w(
                "BitChord",
                "$videoId broke on a substituted stream; YouTube serves it for now",
                about = mediaId,
            )
            // And no swapping back to it mid-song either: the second look asks
            // the same catalogues the same question and would cut the audio that
            // just recovered to land on the same refusal.
            QualityUpgrade.refuseUpgrades(videoId)
        }
        uri?.getQueryParameter("v")?.let(StreamChoice::forget)
        scope.launch(TrackLog.about(mediaId)) {
            // Long enough for the released source to let go of the cache keys
            // about to be removed, short enough to read as a stutter.
            delay(RECOVERY_DELAY_MS)
            uri?.let { withContext(Dispatchers.IO) { AudioCache.discard(it) } }
            // The bytes go even when nothing is going to be prepared after
            // them. A half-filled entry whose owner has just been forgotten is
            // the seam this file's [StreamChoice] note is about: the next play
            // resolves freely, lands on a different source, and streams it into
            // the middle of the last one. Releasing the choice without dropping
            // the bytes would trade one stuck track for a corrupt one.
            if (givingUp) {
                // A track nobody can play must not leave the player parked in
                // IDLE on it. Nothing else in this service calls prepare() again,
                // so before this the queue simply stopped: the notification kept
                // showing the song, the play button kept doing nothing, and from
                // the outside that is indistinguishable from a hung app — which
                // is what the report describes and what "it was stuck on my
                // phone too" means. Moving on is the only honest answer.
                skipReason(verdict, error, neverStarted, attempts)?.let { reason ->
                    withContext(Dispatchers.Main) { skipPastUnplayable(mediaId, reason) }
                }
                return@launch
            }
            withContext(Dispatchers.Main) {
                val player = this@PlaybackService.player ?: return@withContext
                if (player.currentMediaItem?.mediaId != mediaId) return@withContext
                TrackLog.d("BitChord", "retrying $mediaId from ${position}ms")
                // Claimed before the seek, so the transition it may fire is
                // recognised as this retry rather than read as a fresh start and
                // handed a fresh attempt budget.
                retryingMediaId = mediaId
                player.seekTo(player.currentMediaItemIndex, position)
                player.prepare()
            }
        }
    }

    /**
     * Swaps a track whose downloaded file has gone missing back onto a stream,
     * in place and at the same position.
     *
     * The file was downloaded and then deleted from under the app — a file
     * manager, a cleaner, a wiped SD card — leaving [Downloads]' record pointing
     * at nothing. [Song.toMediaItem] checks that record before it builds an
     * item, but only at build time: an item already sitting in the timeline was
     * built when the file was still there can retain that stale URI while it
     * waits in the live queue. This is the other end of that, and the only one
     * that can see the file is gone rather than guess.
     *
     * The record goes first, then the item is rebuilt from its own metadata with
     * the local uri stripped, which sends [Song.toMediaItem] down its streaming
     * branch. Position is kept, so this reads as the hiccup [recoverFrom] is
     * written around rather than the song starting over.
     *
     * @return false when this is not that situation and the caller should carry
     *   on with its ordinary stream recovery — including the case where stripping
     *   the local uri changes nothing, which is a device-library track whose
     *   mediaId *is* the missing file and for which there is no stream to fall
     *   back to. Returning true there would be a swap that fixes nothing, on a
     *   loop.
     */
    private fun restreamMissingLocalFile(
        player: ExoPlayer,
        item: MediaItem,
        uri: Uri?,
        position: Long,
    ): Boolean {
        val scheme = uri?.scheme
        if (scheme != "file" && scheme != "content") return false
        val mediaId = item.mediaId

        Downloads.forgetMissing(mediaId)
        val restreamed = item.toSong().copy(localUri = null, localPath = null).toMediaItem()
        if (restreamed.localConfiguration?.uri == uri) {
            TrackLog.w(
                "BitChord",
                "$mediaId is a local file that is gone and has no stream behind it",
                about = mediaId,
            )
            return false
        }

        TrackLog.w(
            "BitChord",
            "$mediaId was downloaded but $uri is gone; streaming it instead",
            about = mediaId,
        )
        // Not claimed as [retryingMediaId], unlike the seek-and-prepare retry
        // below: that flag exists to stop a retry against the *same* stream
        // refilling its own attempt budget, and this is a different source
        // entirely. Letting the transition clear the count is the right answer
        // here — a stream that has never been tried deserves the full budget.
        recoveries.remove(mediaId)
        player.replaceMediaItem(player.currentMediaItemIndex, restreamed)
        player.seekTo(player.currentMediaItemIndex, position)
        player.prepare()
        return true
    }

    /**
     * Reopens a track whose stream turned out to be a manifest, with the type
     * declared this time.
     *
     * The net under everything else in this file that tries not to reach a
     * manifest through a progressive source — [StreamContainer] has the full
     * account of why one cannot be played that way and how it happens anyway.
     * The live path now declines to substitute one at all, but that is only the
     * `bitchord://watch?v=…` half: a track queued from a module's own search
     * results plays through `bitchord://source?…`, is resolved by that module
     * and by nothing else, and has no YouTube copy to start on. For those there
     * is no choice to make in advance, and this is the only place that can see
     * what actually came back.
     *
     * What makes it safe to act on is that the URL is not in doubt. The
     * resolving data source records what it served ([StreamContainer.served]),
     * so this is not an inference from an error code — the error only says
     * "nothing could read these bytes", and the record says the bytes were an
     * `.mpd`. Declaring the type is the fix, but Media3 also needs a distinct
     * app-owned URI to rebuild the source: same media id, same resolved stream,
     * same position, a `DashMediaSource` instead of a progressive one.
     *
     * The cached bytes go first. They are the manifest, written under the
     * track's ordinary key by the read that failed, and leaving them there
     * invites the segments that follow to be appended to an index — the seam
     * this file's [StreamChoice] note is about, reached from a new direction.
     * [StreamChoice] itself is deliberately left alone: the whole point is to
     * come back to the *same* stream, and forgetting the pin would send the
     * reopen off to race for a different one.
     *
     * @return false when this is not that situation — no record, nothing
     *   manifest-shaped, or an item that already declares its type and so has
     *   failed for some other reason — and the caller should carry on with its
     *   ordinary stream recovery.
     */
    private fun replayAsManifest(
        player: ExoPlayer,
        item: MediaItem,
        uri: Uri?,
        position: Long,
    ): Boolean {
        val mediaId = item.mediaId
        // Already declared, and still unreadable: this is a real failure and
        // re-preparing the identical item would only spend the budget on it.
        if (item.localConfiguration?.mimeType != null) return false
        val mime = StreamContainer.manifestServing(mediaId) ?: return false
        val playbackUri = uri ?: return false
        val reopenedUri = StreamContainer.markedForManifestReopen(playbackUri.toString(), mime)
        if (reopenedUri == playbackUri.toString()) return false

        TrackLog.w(
            "BitChord",
            "$mediaId was served a manifest through a progressive source; reopening it as $mime",
            about = mediaId,
        )
        // Not claimed as [retryingMediaId], on the same reasoning as
        // [restreamMissingLocalFile]: that flag stops a retry against the same
        // stream refilling its own budget, and this is the first attempt this
        // stream has had that could possibly work.
        recoveries.remove(mediaId)
        val declared = item.buildUpon()
            // Changing only MIME can update ProgressiveMediaSource in place.
            // The private marker makes Media3 build a DASH/HLS source instead.
            .setUri(Uri.parse(reopenedUri))
            .setMimeType(mime)
            .build()
        scope.launch(TrackLog.about(mediaId)) {
            withContext(Dispatchers.IO) { AudioCache.discard(playbackUri) }
            withContext(Dispatchers.Main) {
                val live = this@PlaybackService.player ?: return@withContext
                // The queue can move while the discard runs, and replacing the
                // current item then would rewrite whatever the listener skipped
                // to instead.
                if (live.currentMediaItem?.mediaId != mediaId) return@withContext
                live.replaceMediaItem(live.currentMediaItemIndex, declared)
                live.seekTo(live.currentMediaItemIndex, position)
                live.prepare()
            }
        }
        return true
    }

    /**
     * Why a track that has run out of attempts should be left behind, or null
     * to park on it as the queue used to.
     *
     * Two things get past here.
     *
     * A [verdict] always does, unconditionally and exactly as it did before this
     * function existed: the resolver has established the track cannot be served
     * by anyone, and a playlist with a run of age-gated or region-locked tracks
     * in it should walk straight through them.
     *
     * Everything else gets past only when the track never made a sound. The
     * error itself is not consulted — a 403, a dead socket, a codec that will
     * not initialise and a cache entry that will not open are all, from the
     * listener's side, the same event: they pressed play and nothing happened.
     * Waiting for a *classification* of that is what left the queue parked on
     * tracks whose only sin was an error nobody had taught the service to name.
     * What is consulted is [neverStarted], because the one failure that must not
     * move the queue is the one in the middle of a song someone is listening to:
     * the attempts are spent, the recovery has already put them back where they
     * were twice, and jumping to the next track at that point would take the
     * song away rather than rescue it.
     *
     * [MAX_CONSECUTIVE_SKIPS] is the floor under the rest. Nothing here can tell
     * a broken track from a broken network, and offline every track in the queue
     * fails identically — so without a limit a dropped connection would quietly
     * walk to the end of the queue, spending a full attempt budget per track,
     * and hand back a queue the listener no longer recognises. Stopping instead
     * leaves the error on the player, which is what puts a message on screen,
     * and leaves the queue where it was. The count only resets when something
     * actually plays, so a working track anywhere in a bad patch restores the
     * full allowance. Verdicts are exempt: they are a statement about one track
     * rather than a guess, and their skipping is behaviour that already works.
     */
    private fun skipReason(
        verdict: String?,
        error: PlaybackException,
        neverStarted: Boolean,
        attempts: Int,
    ): String? {
        if (verdict != null) return verdict
        if (!neverStarted) return null
        if (consecutiveErrorSkips >= MAX_CONSECUTIVE_SKIPS) {
            TrackLog.w(
                "BitChord",
                "$MAX_CONSECUTIVE_SKIPS tracks in a row failed to start; " +
                    "this is the queue or the connection, not the track — stopping here",
            )
            return null
        }
        consecutiveErrorSkips++
        return "failed to start after $attempts attempts (${error.errorCodeName})"
    }

    /**
     * Leave a track the resolver has ruled out and carry on down the queue.
     *
     * The item is left in place rather than removed: the listener queued it, and
     * the reason it cannot be played is usually temporary in a way this service
     * cannot see the end of — signing in clears an age gate, travelling clears a
     * region block, and a stream that 403s now resolves again in an hour.
     * Removing it would quietly rewrite a queue on the strength of a ten-minute
     * verdict.
     *
     * Whether a failure has earned this at all is [skipReason]'s decision, not
     * this method's; by here the answer is yes.
     *
     * With nothing after it there is nowhere to go, and stopping is then the
     * correct end state rather than a failure to recover: the error stays on the
     * player, which is what puts a message in front of the listener — see
     * `rememberPlayerState` in
     * [PlayerConnection][com.music.bitchord.playback.PlayerConnection].
     */
    private fun skipPastUnplayable(mediaId: String, reason: String) {
        val exoPlayer = player ?: return
        if (exoPlayer.currentMediaItem?.mediaId != mediaId) return
        if (!exoPlayer.hasNextMediaItem()) {
            TrackLog.w("BitChord", "$reason — and nothing after it in the queue", about = mediaId)
            return
        }
        TrackLog.w("BitChord", "$reason — skipping to the next track", about = mediaId)
        exoPlayer.seekToNextMediaItem()
        // No play() here: an error does not clear playWhenReady, so prepare()
        // resumes exactly as far as the listener had asked for. Calling play()
        // would un-pause a queue they had paused.
        exoPlayer.prepare()
    }

    /**
     * Why [error] means "never", or null if it only means "not just now".
     *
     * Unwrapped by hand because the classification is the resolver's and the
     * exception has been through Media3's loader by the time it arrives:
     * `ExoPlaybackException` wrapping `Loader.UnexpectedLoaderException` wrapping
     * what the resolver actually threw. A shallow `is` check sees only the
     * outermost of those three.
     */
    private fun permanentReason(error: Throwable?): String? {
        var cause = error
        var depth = 0
        while (cause != null && depth++ < PERMANENT_CAUSE_DEPTH) {
            if (cause is PermanentlyUnplayableException ||
                cause is StreamResolver.PermanentlyUnplayableException
            ) {
                return cause.message ?: "This track cannot be played"
            }
            cause = cause.cause?.takeIf { it !== cause }
        }
        return null
    }

    /**
     * The track whose item this service is about to replace under it, so that
     * [Player.Listener.onMediaItemTransition] can tell a quality swap from the
     * queue actually moving on. Cleared by the transition it describes.
     */
    private var swappingMediaId: String? = null

    /**
     * When the audio was last cut for a quality swap, so the analytics listener
     * can say how long it stayed cut. Null except across a swap.
     */
    private var swapCutAt: Long? = null

    /**
     * The track [ExoPlayer.getAudioFormat] is currently describing.
     *
     * `audioFormat` is a property of the *renderer*, not of the queue item, and
     * it keeps naming the outgoing track's codec until the renderer has read a
     * sample of the incoming one. Anything that asks "what is playing right
     * now" in the moments after a transition is therefore told about the track
     * before it, and [adoptCachedTrack] is asked exactly there — a queue
     * advance is one of the places [lookForBetterCopy] runs from.
     *
     * Observed: 'Harleys In Hawaii' came up fifteen milliseconds after the
     * queue moved onto it, twenty seconds after the previous track had been
     * upgraded to FLAC. The renderer still said `audio/flac`, so a WebM Opus
     * stream — verified by the `1A 45 DF A3` on its cache entry — was written
     * off as "already lossless from cache" and, because that verdict is
     * recorded once and for good, never offered an upgrade again for the rest
     * of the session.
     */
    private var audioFormatFor: String? = null

    /**
     * Starts the second look for the playing track, if it settled for less
     * than was asked for — see [QualityUpgrade].
     *
     * Runs at most once per track: [QualityUpgrade.lookAgain] drops the track
     * from its pending set whatever the answer, so the repeated calls this
     * gets cost nothing after the first. It needs to be called from several
     * places for that reason — a track becomes eligible at a different moment
     * depending on how it was reached. Called only from
     * `onIsPlayingChanged`, it fired for the first track of a session and for
     * nothing after it: the queue advancing while already playing is not a
     * change in `isPlaying`, so every track but the first kept a lookup that
     * had already found its FLAC and was never asked for it.
     *
     * Eligibility has two sources, because being resolved and being played are
     * not the same event. A track the resolver saw is already marked; a track
     * served from the disk cache was never resolved at all and is judged here
     * instead — see [adoptCachedTrack] and [QualityUpgrade.adoptUnresolved].
     */
    private fun lookForBetterCopy(player: ExoPlayer) {
        val item = player.currentMediaItem ?: return
        if (item.toSong().isLiveRadio || item.toSong().isOnsenAudio || item.toSong().isRssAudio) return
        val mediaId = item.mediaId
        // Local files have no remote quality candidates. A duplicate queue
        // entry can share this media id with a remote copy that has a pending
        // lookup, so check the item's actual source before consulting that
        // shared lookup state.
        if (item.isLocalPlaybackSource()) return
        val uri = item.localConfiguration?.uri
        val alreadyPending = QualityUpgrade.isPending(mediaId)
        val shelved = QualityUpgrade.shelvedFor(mediaId)
        if (shelved == null && !alreadyPending && !QualityUpgrade.couldStillUpgrade(mediaId, uri)) return
        if (upgradeJob?.isActive == true) {
            // Already hunting for this track. One left over from a track the
            // queue has moved past is a different matter: it can only come
            // back with an answer about a song nobody is listening to, and
            // until it does it holds the slot the current track needs.
            if (upgradeFor == mediaId) return
            upgradeJob?.cancel()
        }
        upgradeFor = mediaId
        if (alreadyPending) {
            TrackLog.d("BitChord", "looking again for a better copy of $mediaId", about = mediaId)
        }
        upgradeJob = scope.launch(TrackLog.about(mediaId)) {
            // A previous visit to this track already did all the expensive
            // parts and lost the swap to a skip. Nothing about the answer has
            // gone stale — the stream is still parked and its bytes are still
            // on disk — so this goes straight to the swap and skips the ten
            // seconds of catalogue searching it would otherwise repeat.
            if (shelved != null) {
                TrackLog.d("BitChord", "re-offering the upgrade already proved for $mediaId")
                NerdStats.onLosslessRaceStart(mediaId)
                try {
                    swapIn(mediaId, shelved)
                } finally {
                    NerdStats.onLosslessRaceEnd(mediaId)
                }
                return@launch
            }
            // The runtime the decoder reports is the only measured evidence
            // about what is playing, and everything downstream weighs
            // candidates against it — so it is worth a short wait rather than
            // a null. It is genuinely not known yet at some of the moments
            // this is called from: a queue advance runs its transition before
            // the item it moved onto has finished preparing.
            val playingSeconds = withTimeoutOrNull(DURATION_SETTLE_MS) {
                while (true) {
                    val ms = withContext(Dispatchers.Main) {
                        this@PlaybackService.player
                            ?.takeIf { it.currentMediaItem?.mediaId == mediaId }
                            ?.duration
                            ?: 0L
                    }
                    if (ms > 0) return@withTimeoutOrNull (ms / 1000).toInt()
                    delay(UPGRADE_PROVE_STEP_MS)
                }
                @Suppress("UNREACHABLE_CODE") null
            }
            // Re-asked rather than carried down from above, because the wait
            // is long enough for the answer to have changed: the resolver runs
            // on the loader thread and marks a track pending as it opens the
            // source, which for a track being fetched is precisely what has to
            // happen before the decoder can report the runtime waited for just
            // above. Reading the flag from before the wait meant a freshly
            // resolved track arrived here looking un-resolved, was handed to
            // the cached-track path, was refused by it for being pending, and
            // lost its upgrade until the next progress sample came round.
            if (!QualityUpgrade.isPending(mediaId) &&
                (uri == null || !adoptCachedTrack(mediaId, uri, playingSeconds))
            ) {
                return@launch
            }
            val better = withContext(Dispatchers.IO) {
                QualityUpgrade.lookAgain(mediaId, playingSeconds)
            } ?: return@launch
            try {
                swapIn(mediaId, better)
            } finally {
                // The badge comes down when the upgrade is done, not when the
                // search that found it was — including the deliberate wait in
                // [swapIn] before the audio is allowed to be cut. See
                // [QualityUpgrade.lookAgain]. In `finally` because a queue
                // that moves on cancels this job, and a cancelled swap has to
                // put the badge out as surely as a completed one.
                NerdStats.onLosslessRaceEnd(mediaId)
            }
        }
    }

    /**
     * Goes looking for a better copy of the playing track because the listener
     * asked for one — the player menu's "Upgrade quality".
     *
     * The way back from a revert, and the only thing that clears one: a track
     * pinned to YouTube's own upload is pinned against the automatic path
     * precisely so a search cannot quietly undo what the listener chose, so the
     * request to search again has to come from the same place the revert did.
     * See [OriginalVersion].
     *
     * Nothing is replaced here, and that is the whole of the design. The
     * obvious version of this rebuilt the reverted item as the ordinary,
     * substitutable entry it would have been queued as, and let the automatic
     * path take it from there. It worked, and it cost two breaks in the audio
     * where the feature only justifies one: the rebuild stopped the track and
     * started it again on the very same YouTube stream, seconds before the
     * upgrade landed and stopped it a second time. The first of those bought
     * nothing — nothing better had even been found yet.
     *
     * So the item is left exactly as it is and the search runs under it. The
     * two things standing in the way of that are handled where they live:
     * [QualityUpgrade.askByHand] exempts a reverted item's rendition marker
     * from the rule that would otherwise read it as "already upgraded", and
     * [QualityUpgrade.upgradedUri] drops `direct_youtube` from the URI it
     * builds, so the swap — when there is something worth swapping to — is
     * served the copy that was found rather than the one being replaced. The
     * listener hears one cut, for the change they asked for.
     */
    private fun upgradeQualityNow() {
        val player = player ?: return
        val item = player.currentMediaItem ?: return
        if (item.isLocalPlaybackSource()) return
        val mediaId = item.mediaId
        OriginalVersion.unpin(mediaId)
        QualityUpgrade.askByHand(mediaId)
        TrackLog.d("BitChord", "upgrade asked for by hand for $mediaId", about = mediaId)
        lookForBetterCopy(player)
    }

    /**
     * Decides whether a track nothing resolved is worth a second look, now that
     * the decoder has settled enough to say what it is playing.
     *
     * Two questions that need the player rather than the queue entry:
     *
     *  - **What codec is actually coming out.** A cache entry can already hold
     *    the FLAC a previous session upgraded to, and hunting a lossless copy
     *    of a track that is already lossless buys a break in the audio for
     *    nothing. An unknown codec is not read as "lossy": it means the
     *    renderer has not been configured yet, so the track is left un-adopted
     *    and the progress sampler asks again a few seconds later. A codec the
     *    renderer is reporting for *some other track* gets the same treatment,
     *    and has to, because it is indistinguishable from an answer — see
     *    [audioFormatFor] for what it cost to read one on trust.
     *  - **Whether the listener owns the file.** A downloaded track resolves to
     *    its own copy on disk — see the resolving data source above, which
     *    answers it before the module race is ever reached, so a download has
     *    never been a candidate for substitution. Reproduced here because this
     *    path skips that resolver entirely; without it the second look would
     *    spend data replacing a file the user deliberately saved.
     *
     * @param durationSec the runtime the decoder reports, waited for by the
     *   caller — needed here to turn the size of the cache entry into a
     *   bitrate. See [cachedFloor].
     */
    private suspend fun adoptCachedTrack(mediaId: String, uri: Uri, durationSec: Int?): Boolean {
        val format = withContext(Dispatchers.Main) {
            player
                ?.takeIf { it.currentMediaItem?.mediaId == mediaId && audioFormatFor == mediaId }
                ?.audioFormat
        } ?: return false
        val mime = format.sampleMimeType ?: return false
        val videoId = uri.getQueryParameter("v") ?: return false
        val downloaded = com.music.bitchord.download.Downloads.savedUri(this, videoId) != null
        if (downloaded) return false
        return QualityUpgrade.adoptUnresolved(
            mediaId = mediaId,
            uri = uri,
            target = SourceResolver.targetIn(uri),
            playingMime = mime,
            playing = withContext(Dispatchers.IO) { cachedFloor(uri, format, durationSec) },
        )
    }

    /**
     * How good the bytes already on disk are, in the only terms a track nothing
     * resolved can be measured in.
     *
     * Two measurements, in order of directness:
     *
     *  - **What the decoder says.** `Format.bitrate` is populated for the
     *    containers that carry the field, which for what BitChord plays means
     *    MP4/AAC — the 320kbps copy a module served last session reports itself
     *    exactly.
     *  - **What the cache entry weighs.** Opus in WebM, which is what YouTube
     *    serves and so what most base entries hold, states no bitrate at all;
     *    but the rendition's full length is recorded in the cache index, and
     *    bytes over seconds *is* a bitrate. Slightly high, because container
     *    overhead counts toward the byte total and not toward the audio — which
     *    errs toward leaving the track alone, the right direction for a figure
     *    that decides whether to cut into playing audio.
     *
     * Null only when neither is available: an entry whose content length was
     * never recorded, or a runtime the decoder never reported. That is the old
     * behaviour of this path, and it is now the exception rather than the rule.
     *
     * The codec is deliberately not filled in. [StreamFormat.isLossless] reads
     * it, and a name carried over from the decoder's mime type would have to be
     * translated to be recognised — where being wrong means claiming a cached
     * stream is already lossless and abandoning the upgrade. Only the bitrate
     * is wanted here; [QualityUpgrade.adoptUnresolved] settles the lossless
     * question separately, from the mime type itself.
     */
    private fun cachedFloor(uri: Uri, format: Format, durationSec: Int?): StreamFormat? {
        format.bitrate.takeIf { it != Format.NO_VALUE && it > 0 }?.let {
            return StreamFormat(kbps = it / 1000)
        }
        val seconds = durationSec?.takeIf { it > 0 } ?: return null
        val bytes = AudioCache.contentLengthOf(uri).takeIf { it > 0 } ?: return null
        return StreamFormat(kbps = (bytes * 8 / seconds / 1000).toInt())
    }

    /** Where the playing track stands, read off the player in one hop. */
    private class SwapPoint(
        val item: MediaItem,
        val uri: String,
        val position: Long,
        val duration: Long,
    )

    /**
     * Replaces the playing track's audio with [stream], keeping the position.
     *
     * The break this causes is the whole cost of the feature, so the guards
     * are worth more than the swap is:
     *
     *  - The track must still be the one the search was started for. A skip
     *    during the lookup makes the answer worthless, not merely late.
     *  - There has to be enough of it left to be worth interrupting. Cutting
     *    the last few seconds of a song to improve the last few seconds of a
     *    song is a straight loss.
     *  - **The replacement has to be ready before anything is taken away.**
     *    See [auditionUpgrade]; this is what the break costs, so it is what
     *    the cut is bought against.
     *
     * The mechanism is [MediaItem.buildUpon] with a marked URI rather than a
     * new item: Media3 only rebuilds a media source when the replacement's
     * playback URI differs, so an item rebuilt identically would be accepted
     * and quietly keep playing the old stream.
     */
    private suspend fun swapIn(mediaId: String, stream: SourceStream) {
        val at = withContext(Dispatchers.Main) { swapPointFor(mediaId) } ?: return
        if (at.duration > 0 && at.duration - at.position < UPGRADE_MIN_REMAINING_MS) {
            TrackLog.d("BitChord", "upgrade abandoned: only ${at.duration - at.position}ms of the track left")
            return
        }

        val upgradedUri = QualityUpgrade.upgradedUri(at.uri)
        // Whether the rendition entry already holds *this* stream's bytes,
        // asked before [force] overwrites the record of what filled it. True
        // only for a shelved upgrade being re-offered, where throwing the entry
        // away would mean paying for the same megabytes twice — and where
        // keeping it is safe for the one reason the discard exists: the file
        // under that key came from this very URL.
        val alreadyFilled = QualityUpgrade.forcedStream(Uri.parse(upgradedUri))?.url == stream.url
        // Parked before the audition rather than at the swap: the silent player
        // reaches its bytes through the same resolving data source the real one
        // does, and that is where a marked URI is turned back into a stream.
        QualityUpgrade.force(mediaId, stream)
        val warmedThrough = auditionUpgrade(mediaId, at, upgradedUri, stream, alreadyFilled)
        if (warmedThrough == null) {
            // Nothing was cut, so there is nothing to put back: the listener
            // keeps the stream they already had and never learns this
            // happened. Which is the point — this is the failure that used to
            // arrive as a break in the audio followed by the same lossy stream
            // returning a few seconds later. Dropping the parked stream stops
            // [QualityUpgrade.forcedStream] serving a URL that has just failed
            // to prove itself.
            QualityUpgrade.forget(mediaId)
            withContext(Dispatchers.IO) { AudioCache.discardRendition(Uri.parse(upgradedUri)) }
            return
        }

        // There used to be an unconditional five-second hold here, keyed off the
        // track's own position, so that an upgrade arriving with the first note
        // could not cut the song a millisecond in. Its own reasoning said it was
        // "almost always already past by now", and that turned out to be the
        // whole story: by the time this line is reached the search, the stream
        // lookup and the audition have all run, and the audition alone spends
        // seconds on the network. So the guard was not usually deciding to wait
        // — it was adding its five seconds to whatever the swap had already
        // cost, on exactly the tracks that had been quickest to find a better
        // copy. Removed rather than shortened: it is the crossfade grace below
        // that protects the case an upgrade can genuinely spoil, and it does so
        // by asking whether a transition actually happened rather than assuming
        // one might have.
        //
        // Never cut into a crossfade in flight. `replaceMediaItem` tears the
        // session player's source down and rebuilds it — CrossfadeController
        // is either syncing its tail player's position against that same
        // source (arming), riding a ~90ms handoff between the two (lapping),
        // or ramping volume off the incoming track's own position (fading),
        // and all three read a session-player discontinuity as either an
        // unrecognised seek (bail, with an audible ramp-out) or a progress
        // calculation reset to whatever position the new source opens at.
        // Either way the blend breaks rather than merely waits.
        //
        // Bounded so a stuck flag can never leave the upgrade waiting forever;
        // past the timeout this falls through to the same check made again,
        // authoritatively, below — so an unusually long-running crossfade
        // still gets one more look rather than being forced through.
        //
        // This loop is only the coarse wait. [crossfade] is read again inside
        // the `withContext` below with no suspension between that read and
        // `replaceMediaItem` — both run on the same single-threaded Main
        // dispatcher [scope] does — so that second check is the one this
        // logic actually depends on for correctness, not this one.
        withContext(Dispatchers.Main) {
            val now = swapPointFor(mediaId)
            if (now == null) {
                // The queue moved on between the upgrade being proved and the
                // swap being made — a skip, or a track that ran out. Everything
                // this cost is still in hand, so it goes on the shelf rather
                // than in the bin; see [QualityUpgrade.shelve]. Logged because
                // this used to be the one exit here that left no trace at all,
                // and from the logs "found a FLAC, cached it, swapped nothing"
                // was indistinguishable from never having looked.
                QualityUpgrade.shelve(mediaId, stream)
                TrackLog.d("BitChord", "upgrade for $mediaId proved but the queue moved on; shelved")
                return@withContext
            }
            val player = player ?: return@withContext
            if (now.duration > 0 && now.duration - now.position < UPGRADE_MIN_REMAINING_MS) {
                TrackLog.d("BitChord", "upgrade abandoned: only ${now.duration - now.position}ms of the track left")
                QualityUpgrade.forget(mediaId)
                return@withContext
            }
            // The parked stream can be taken away underneath a swap in flight:
            // a playback failure on the *old* stream runs [recoverFrom], which
            // forgets the pending upgrade along with everything else it clears.
            // Swapping onto a marked URI with nothing parked behind it would
            // send the resolver off to find a stream of its own and write it
            // into the rendition entry the audition just filled — two files,
            // one key, which is the corruption the audition exists to avoid.
            if (QualityUpgrade.forcedStream(Uri.parse(upgradedUri)) == null) {
                TrackLog.d("BitChord", "upgrade abandoned: its stream was dropped while it was being proved")
                return@withContext
            }
            // Not fatal, just slower than intended, and worth being able to see
            // in a log: the audition buffers ahead of a moving target and can
            // only lose that race on a connection that is barely keeping up.
            if (now.position > warmedThrough) {
                TrackLog.d(
                    "BitChord",
                    "upgrade landing at ${now.position}ms, past the ${warmedThrough}ms warmed for it",
                )
            }

            // Read before the swap overwrites it — see [watchUpgrade]'s
            // NerdStats cleanup for why the pre-upgrade claim has to be
            // captured here rather than looked up again on revert.
            val previousFormat = NerdStats.declaredFormat(mediaId)
            swappingMediaId = mediaId
            swapCutAt = SystemClock.elapsedRealtime()
            val upgradedMetadata = now.item.mediaMetadata.buildUpon()
                .setExtras(Bundle(now.item.mediaMetadata.extras ?: Bundle()).apply {
                    putBoolean(EXTRA_QUALITY_UPGRADED, true)
                })
                .build()
            player.replaceMediaItem(
                player.currentMediaItemIndex,
                now.item.buildUpon()
                    .setUri(upgradedUri)
                    .setMediaMetadata(upgradedMetadata)
                    .withResolvedStreamType(stream.url)
                    .build(),
            )
            player.seekTo(player.currentMediaItemIndex, now.position)
            player.prepare()
            QualityUpgrade.unshelve(mediaId)
            TrackLog.d("BitChord", "upgraded to ${stream.format.summary} at ${now.position}ms")
            watchUpgrade(mediaId, now.uri, now.position, now.duration, previousFormat)
            if (QualityUpgrade.continueAfterLossySwap(mediaId)) {
                // The immediate JioSaavn improvement stays audible while a
                // slower lossless source is checked against its higher-quality
                // floor. Wait for this pass to release `upgradeJob`; otherwise
                // the second pass would see the first one as still active and
                // return without starting its lookup.
                val firstPass = upgradeJob
                scope.launch {
                    firstPass?.join()
                    lookForBetterCopy(player)
                }
            }

        }
    }

    /** Main thread. Null unless [mediaId] is still current and has another upgrade slot. */
    private fun swapPointFor(mediaId: String): SwapPoint? {
        val player = player ?: return null
        val item = player.currentMediaItem ?: return null
        if (item.mediaId != mediaId) return null
        if (item.isLocalPlaybackSource()) return null
        val uri = item.localConfiguration?.uri?.toString() ?: return null
        // One mid-track lossy improvement (typically Opus → JioSaavn) must not
        // prevent the requested lossless copy from replacing it. Two marked
        // URIs get distinct cache entries through [QualityUpgrade.upgradedUri].
        if (uri.contains("${QualityUpgrade.MARKER}=hifi-")) return null
        // A track the listener is holding on YouTube's own upload is not a
        // candidate for anything, whatever was already in flight for it. The
        // revert can land in the middle of a hunt — that is when the "Upgrading
        // quality" badge makes it most tempting to press — and the search
        // behind it neither knows nor can be told.
        //
        // The pin is the test rather than the item's `direct_youtube`, because
        // those two come apart in exactly the case this must not block: an
        // upgrade asked for by hand leaves the reverted item in place and
        // unpins the track, and swapping against that item is the whole point.
        // See [OriginalVersion] and [QualityUpgrade.askByHand].
        if (OriginalVersion.isPinned(mediaId)) {
            TrackLog.d("BitChord", "no swap for $mediaId: it is held on the original", about = mediaId)
            return null
        }
        return SwapPoint(item, uri, player.currentPosition, player.duration)
    }

    /**
     * Proves the upgraded stream on a second, silent player before a note of
     * the one playing is touched.
     *
     * This is the difference between a swap that is heard and one that is not.
     * `replaceMediaItem` + `prepare` tears the old source down first and builds
     * the new one from nothing: a connection to the CDN, a container header, a
     * range request for wherever the seek lands, a decoder configured, and only
     * then audio. Measured on this device that ran to about a second of silence
     * every time, and the whole of it was spent doing work that had no reason to
     * wait for the music to stop.
     *
     * So it doesn't. A throwaway player opens the same upgraded URI, seeked to
     * where the listener is, and fills the *same on-disk cache entry* the real
     * player will read from — [QualityUpgrade.MARKER] keys that entry apart from
     * the rendition being replaced, which is what makes this safe. When the swap
     * finally happens the bytes are already local, the container is already
     * known to parse, and what is left is a decoder init. The old stream plays
     * through all of it.
     *
     * The second thing it buys is that a failed upgrade stops costing anything.
     * Every way this can go wrong — a dead URL, a 403, a truncated body, a
     * catalogue that matched the wrong cut of the song, a source that promised
     * FLAC and serves Opus — now happens to a player nobody is listening to, and
     * the answer is simply that no swap occurs. Before, all of them were
     * discovered *after* the audio had been cut, and cost a break, several
     * seconds of silence in `STATE_BUFFERING`, and a second break putting the
     * old stream back. See [watchUpgrade], which is now the backstop for this
     * rather than the first line of defence.
     *
     * Silent by construction rather than by volume: with `playWhenReady` false
     * the renderers are enabled and decode — which is all the proof needed —
     * but nothing is started and no second `AudioTrack` is ever opened. It takes
     * no audio focus and backs no session, so nothing else in the app can see it.
     *
     * @return how far into the track the upgrade is buffered and ready, or null
     *   if it never got there.
     */
    private suspend fun auditionUpgrade(
        mediaId: String,
        at: SwapPoint,
        upgradedUri: String,
        stream: SourceStream,
        renditionAlreadyFilled: Boolean,
    ): Long? {
        QualityUpgrade.beginAudition(mediaId)
        val startedAt = SystemClock.elapsedRealtime()
        withContext(Dispatchers.IO) {
            // A clean entry first, because `#hifi` names a *slot* and not a
            // file. Every audition is a fresh candidate — a different catalogue,
            // a different master, a different length — and anything left under
            // that key by an earlier attempt at the same track belongs to a
            // different one of those. Media3 will happily read the two as one
            // stream, which is how a whole contiguous 32MB entry ended up
            // decoding to this:
            //
            // ```
            //   Target buffer size reached with less than 500ms of buffered media
            //   IllegalStateException: Playback stuck buffering and not loading
            // ```
            //
            // — a spliced file that cost the swap, the recovery, and seven
            // seconds of silence. The cost of being wrong the other way is one
            // re-download of a track being upgraded twice in a session, which
            // is why a re-offered upgrade is exempt: there the bytes under the
            // key are known to have come from the URL about to be used again.
            if (!renditionAlreadyFilled) AudioCache.discardRendition(Uri.parse(upgradedUri))
            // Then the opening, on its own, because the audition will not cache
            // it: a progressive source parses the container from byte zero and
            // then *seeks away*, leaving behind only the handful of bytes it
            // read before jumping. The real player has to parse the same header
            // from scratch after the swap, and it was reaching the network to do
            // it — the one read nothing can start without. Ahead of the audition
            // rather than beside it, since Media3 locks a cache entry to a
            // single writer.
            AudioCache.warmRange(Uri.parse(upgradedUri), 0, UPGRADE_HEADER_BYTES)
        }
        val audition = withContext(Dispatchers.Main) {
            buildAuditionPlayer().apply {
                setMediaItem(
                    at.item.buildUpon()
                        .setUri(upgradedUri)
                        .withResolvedStreamType(stream.url)
                        .build(),
                )
                seekTo(at.position)
                prepare()
            }
        }
        val warmedThrough: Long?
        try {
            warmedThrough = withTimeoutOrNull(UPGRADE_AUDITION_MS) {
                while (true) {
                    val verdict = withContext(Dispatchers.Main) {
                        auditionVerdict(audition, at.duration, stream)
                    }
                    when (verdict) {
                        is Audition.Ready -> return@withTimeoutOrNull verdict.bufferedTo
                        is Audition.Rejected -> {
                            TrackLog.w("BitChord", "upgrade dropped before it was heard: ${verdict.why}")
                            return@withTimeoutOrNull null
                        }
                        Audition.Waiting -> delay(UPGRADE_PROVE_STEP_MS)
                    }
                }
                @Suppress("UNREACHABLE_CODE") null
            }
        } finally {
            // Not optional and not cancellable: a queue that moves on cancels
            // this job, and a player left behind holds an audio decoder and a
            // write lock on a cache entry for the rest of the session.
            withContext(NonCancellable + Dispatchers.Main) { audition.release() }
            QualityUpgrade.endAudition(mediaId)
        }
        val took = SystemClock.elapsedRealtime() - startedAt
        if (warmedThrough == null) {
            TrackLog.d("BitChord", "upgrade for $mediaId never proved itself in ${took}ms")
            return null
        }
        TrackLog.d(
            "BitChord",
            "upgrade to ${stream.format.summary} proved in ${took}ms, buffered through ${warmedThrough}ms",
        )
        // Media3 locks a cache entry to one writer, and the audition lets go of
        // its hold as the sources are released rather than as `release()`
        // returns. Swapping onto a key still held would have the real player
        // stream bytes it has already paid to cache, or block behind the lock —
        // the stall [AudioCache]'s key factory documents. Free to wait for: the
        // old stream is still playing.
        delay(AUDITION_RELEASE_MS)
        TrackLog.d("BitChord", AudioCache.cachedSummary(Uri.parse(upgradedUri)))
        return warmedThrough
    }

    /**
     * Tells Media3 the type of a stream found behind one of our virtual
     * `bitchord://` playback URIs.
     *
     * The resolver replaces that URI with the real URL only after
     * [DefaultMediaSourceFactory] has selected a source implementation. A
     * Tidal upgrade is a manifest, but its virtual URI has no manifest suffix,
     * so the factory otherwise locks it into a progressive source and fails to
     * parse the manifest as audio bytes.
     *
     * Which manifest kind arrives is the backend's choice and it has already
     * changed once — see [StreamContainer], which holds that reasoning and the
     * test itself now that three paths need it rather than this one.
     */
    private fun MediaItem.Builder.withResolvedStreamType(streamUrl: String): MediaItem.Builder =
        StreamContainer.manifestMimeOf(streamUrl)?.let(::setMimeType) ?: this

    /** How an audition in progress is coming along — see [auditionUpgrade]. */
    private sealed interface Audition {
        data object Waiting : Audition

        /** Good, and buffered through this position in the track. */
        class Ready(val bufferedTo: Long) : Audition

        class Rejected(val why: String) : Audition
    }

    /**
     * Main thread. Everything that has to be true before the audio is cut,
     * asked of the audition player rather than of the catalogue that made the
     * claims.
     */
    private fun auditionVerdict(
        audition: ExoPlayer,
        previousDuration: Long,
        stream: SourceStream,
    ): Audition {
        audition.playerError?.let {
            return Audition.Rejected("${it.errorCodeName} opening ${stream.format.summary}")
        }
        // The failure a mid-track swap cannot survive, and the one that never
        // raises an error: a replacement that came up short does not fail, it
        // reaches the end of what it has and reports the track as over. Caught
        // here it costs nothing at all; caught after the swap it costs the
        // listener their song. See [watchUpgrade].
        if (audition.playbackState == Player.STATE_ENDED) {
            return Audition.Rejected("replacement ended immediately")
        }
        if (audition.playbackState != Player.STATE_READY) return Audition.Waiting
        val length = audition.duration
        if (length <= 0) return Audition.Waiting
        if (previousDuration > 0 && abs(length - previousDuration) > UPGRADE_LENGTH_SLACK_MS) {
            return Audition.Rejected("replacement is ${length}ms against ${previousDuration}ms")
        }
        // What the decoder was actually configured with, against what the
        // source said it was sending. The one failure mode a claim cannot
        // catch, because the claim is the thing that is wrong: a catalogue
        // advertising FLAC and serving a transcode buys a break in the audio
        // for no gain whatsoever.
        val mime = audition.audioFormat?.sampleMimeType
        if (mime != null && stream.format.isLossless == true && !NerdStats.isLosslessMime(mime)) {
            return Audition.Rejected("promised ${stream.format.summary}, decoder was handed $mime")
        }
        val buffered = audition.bufferedPosition
        // Aimed at where the listener will be, not where they were when this
        // started: the audition buffers ahead of a track that is still playing,
        // so the window it has to cover keeps moving. On any connection worth
        // upgrading over, buffering outruns playback and this converges in a
        // couple of seconds; on one where it doesn't, the swap would have
        // stalled anyway and the timeout is the right answer.
        val wantedThrough = (player?.currentPosition ?: 0L) + UPGRADE_PREBUFFER_MS
        // The only reason to settle for less: there is no more track to buffer.
        //
        // `isLoading` was tried here as a second escape — "the loader has
        // stopped of its own accord, so this is as good as it gets" — and it
        // was wrong every single time. [ChunkedDataSource] closes and reopens
        // the upstream every two megabytes, and `isLoading` goes false in the
        // gap between one range finishing and the next being asked for. A poll
        // landing in that gap read it as a full buffer, so every upgrade was
        // declared ready with roughly one chunk in hand and the swap then
        // landed seconds past the end of it, back on the network:
        //
        // ```
        //   upgrade to FLAC proved in 8701ms, buffered through 32496ms
        //   upgrade landing at 39889ms, past the 32496ms warmed for it
        // ```
        if (buffered >= wantedThrough || audition.bufferedPercentage >= 100) {
            return Audition.Ready(buffered)
        }
        return Audition.Waiting
    }

    /**
     * The throwaway player an upgrade is proved on.
     *
     * Shares the media source factory, and therefore the disk cache, with the
     * real one — which is the entire point: what this fetches is what the real
     * player reads a moment later. Deliberately plainer than the two players
     * [buildPlayer] builds, because nothing here is ever heard: stock
     * renderers, no spatial processor, no audio session, no focus, no session.
     *
     * The one thing it does not share is the load control. [farBufferingLoadControl]
     * stops at [FAR_BUFFER_BYTES], which is sized for a player that only has to
     * stay ahead of itself; this one has to buffer past a *moving* target —
     * [UPGRADE_PREBUFFER_MS] beyond wherever the listener has got to by the time
     * it finishes — and eight megabytes is under fifteen seconds of hi-res FLAC,
     * which the drift alone can eat. Held for seconds and then released with the
     * player.
     */
    private fun buildAuditionPlayer(): ExoPlayer = ExoPlayer.Builder(this)
        .setMediaSourceFactory(requireNotNull(mediaSourceFactory))
        .setLoadControl(
            DefaultLoadControl.Builder()
                .setBufferDurationsMs(
                    /* minBufferMs = */ AUDITION_BUFFER_MS,
                    /* maxBufferMs = */ AUDITION_BUFFER_MS,
                    /* bufferForPlaybackMs = */ START_PLAYBACK_MS,
                    /* bufferForPlaybackAfterRebufferMs = */ START_PLAYBACK_MS,
                )
                .setTargetBufferBytes(AUDITION_BUFFER_BYTES)
                .build(),
        )
        .build()
        .apply {
            playWhenReady = false
            volume = 0f
        }

    /**
     * Puts the old stream back if the upgraded one turns out to be broken.
     *
     * Learned the hard way: a swapped-in source that comes up short — a
     * truncated body, a CDN that answers a range request with something other
     * than the file — does not raise an error. It reports no duration, plays
     * for a few seconds and hits end-of-stream, and ExoPlayer does the correct
     * thing with a track that has ended, which is to advance to the next one.
     * The listener's song simply vanishes eight seconds in. That is a far worse
     * outcome than the lossy stream this was trying to improve on, so the new
     * source has to prove itself against the length the old one already knew
     * before it is allowed to keep the track.
     */
    private fun watchUpgrade(
        mediaId: String,
        previousUri: String,
        position: Long,
        previousDuration: Long,
        previousFormat: StreamFormat?,
    ) {
        if (previousDuration <= 0) return
        scope.launch(TrackLog.about(mediaId)) {
            val agreed = withTimeoutOrNull(UPGRADE_PROVE_MS) {
                while (true) {
                    val current = player?.takeIf { it.currentMediaItem?.mediaId == mediaId }
                        ?: return@withTimeoutOrNull false
                    val now = current.duration
                    if (now > 0) return@withTimeoutOrNull abs(now - previousDuration) <= UPGRADE_LENGTH_SLACK_MS
                    // The failure this whole check exists for, caught when it
                    // happens rather than at the ceiling: a replacement that
                    // came up short does not raise an error, it reaches the
                    // end of what it has and reports the track as over. That
                    // is a decisive no, and waiting out the rest of the window
                    // for it only delays the old stream coming back.
                    if (current.playbackState == Player.STATE_ENDED) return@withTimeoutOrNull false
                    delay(UPGRADE_PROVE_STEP_MS)
                }
                @Suppress("UNREACHABLE_CODE") false
            }
            if (agreed == true) return@launch
            val player = player ?: return@launch
            val item = player.currentMediaItem ?: return@launch
            if (item.mediaId != mediaId) return@launch
            // State and buffered position alongside the length: a replacement
            // that loaded and disagreed about the track looks identical here
            // to one that never loaded at all, and only the second is a fault
            // in the stream rather than a wrong match.
            TrackLog.w(
                "BitChord",
                "upgrade reverted: replacement reports ${player.duration}ms against " +
                    "${previousDuration}ms (state=${player.playbackState}, " +
                    "buffered=${player.bufferedPosition}ms)",
            )
            QualityUpgrade.forget(mediaId)
            // The FLAC/whatever claim recorded when the swap went out is no
            // longer what's playing — restore what was declared before it
            // (or clear it, if nothing was), so "stats for nerds" doesn't
            // keep calling the fallback lossless after the upgrade it
            // borrowed that claim from got reverted.
            if (previousFormat != null) {
                NerdStats.onSourceStream(mediaId, previousFormat)
            } else {
                NerdStats.clearDeclared(mediaId)
            }
            swappingMediaId = mediaId
            val abandoned = item.localConfiguration?.uri
            player.replaceMediaItem(
                player.currentMediaItemIndex,
                item.buildUpon().setUri(previousUri).build(),
            )
            player.seekTo(player.currentMediaItemIndex, position)
            player.prepare()
            // Whatever the replacement wrote is a prefix of a file nothing will
            // ever finish, under a key the *next* upgrade of this track would
            // key to as well — see [AudioCache.discardRendition]. Off the main
            // thread and behind the same pause a recovery takes, because the
            // source just released still holds the entry for a moment.
            abandoned?.let {
                launch(Dispatchers.IO) {
                    delay(RECOVERY_DELAY_MS)
                    AudioCache.discardRendition(it)
                }
            }
        }
    }

    /**
     * Resolves a track using configured sources (modules).
     */
    private suspend fun resolveWithModulePriority(
        videoId: String,
        target: TrackMatcher.Target,
    ): SourceStream {
        if (StreamChoice.substitutesRefused(videoId)) {
            throw java.io.IOException("Track cannot be resolved")
        }
        NerdStats.onLosslessRaceStart(videoId)
        val lookup = scope.async(Dispatchers.IO + TrackLog.about(videoId)) {
            withTimeoutOrNull(SUBSTITUTE_TIMEOUT_MS) { SourceResolver.substituteForYouTube(target) }
        }
        val quick: SourceStream? = lookup.await()

        if (quick != null && StreamContainer.isManifest(quick.url)) {
            NerdStats.onLosslessRaceEnd(videoId)
            return quick
        }

        if (quick != null) {
            if (!quick.belowRequest) {
                NerdStats.onLosslessRaceEnd(videoId)
                return quick
            }
            val settled = QualityUpgrade.settledForLess(
                mediaId = videoId,
                target = target,
                playing = quick.format,
            )
            if (!settled) NerdStats.onLosslessRaceEnd(videoId)
            return quick
        }

        NerdStats.onLosslessRaceEnd(videoId)
        throw java.io.IOException("No stream source found for $videoId")
    }

    /**
     * Depth, rate and channel count for one stream, taken from the stream.
     *
     * Kept as a value rather than read field-by-field off [Format] because
     * for some containers the fields are not all in the same place — see
     * [measure].
     */
    private class Measured(
        val sampleRateHz: Int?,
        val channels: Int?,
        val bitDepth: Int?,
    ) {
        /**
         * What the samples cost per second once decoded, in kbps.
         *
         * `16-bit · 44.1 kHz · stereo` is 1411, `24-bit · 96 kHz · stereo` is
         * 4608 — the figures Tidal, Qobuz and Apple Music all put next to a
         * lossless track, and the only bitrate that means anything for one.
         * A FLAC's *compressed* rate is a property of how compressible that
         * particular recording was, so two copies of the same master at the
         * same quality report different numbers and the comparison the reader
         * is trying to make doesn't survive it.
         *
         * Null unless all three are known: two thirds of this product is not
         * a bitrate.
         */
        val pcmBitrateKbps: Int?
            get() {
                val depth = bitDepth ?: return null
                val rate = sampleRateHz ?: return null
                val ch = channels ?: return null
                return (depth.toLong() * rate * ch / 1000).toInt().takeIf { it > 0 }
            }
    }

    /**
     * What the renderer was handed, with the gaps its container left filled in
     * from the stream's own header.
     *
     * A container is free not to state any of this, and one in use here
     * doesn't: Tidal's FLAC arrives inside MP4, whose audio sample entry
     * carries the sample rate as a 16.16 fixed-point field and is written
     * zero, the escape the FLAC-in-ISOBMFF spec allows precisely because the
     * real figure lives in the `dfLa` box below it. Media3 passes that box
     * through as initialization data without folding it back into the
     * `Format`, so `sampleRate` reached the stats line as 0 and `pcmEncoding`
     * as unset — `audio/flac 0.0kHz ?-bit`, on a track that is plain
     * 16-bit/44.1kHz and displayed as such everywhere else.
     *
     * Every figure here still comes from the bytes being decoded. This is not
     * a fallback to what a source claimed; it is the same stream read at the
     * one layer that always states it, because a FLAC frame cannot be decoded
     * without it.
     */
    private fun Format.measure(): Measured {
        val streamInfo = flacStreamInfo()
        return Measured(
            sampleRateHz = sampleRate.takeIf { it > 0 } ?: streamInfo?.sampleRateHz,
            channels = channelCount.takeIf { it > 0 } ?: streamInfo?.channels,
            // The renderer's PCM encoding first: it is the one that would show
            // a 24-bit master being truncated on the way to the sink, which is
            // the whole reason the figure is on screen. STREAMINFO describes
            // the file, so it can only answer what the file holds.
            bitDepth = bitDepthOf(pcmEncoding) ?: streamInfo?.bitDepth,
        )
    }

    /** Sample rate, channel count and bit depth as a FLAC STREAMINFO block states them. */
    private class FlacStreamInfo(val sampleRateHz: Int, val channels: Int, val bitDepth: Int)

    /**
     * The STREAMINFO block carried in this format's initialization data, for a
     * FLAC stream that has one.
     *
     * The offset is found rather than assumed. Media3 hands the block over
     * with a `fLaC` marker in front of it from both the MP4 and the raw path,
     * but that is its business and not something worth depending on, so all
     * three shapes — marker, bare block header, bare body — are recognised by
     * looking for the header itself: a metadata block type of 0 (STREAMINFO)
     * followed by a 24-bit length of 34.
     */
    private fun Format.flacStreamInfo(): FlacStreamInfo? {
        if (sampleMimeType != MimeTypes.AUDIO_FLAC) return null
        val data = initializationData.firstOrNull() ?: return null
        fun byteAt(i: Int) = data[i].toInt() and 0xFF
        fun headerAt(i: Int) = data.size > i + 3 &&
            (byteAt(i) and 0x7F) == 0 &&
            byteAt(i + 1) == 0 && byteAt(i + 2) == 0 && byteAt(i + 3) == STREAM_INFO_BYTES
        val body = when {
            data.size >= 4 && String(data, 0, 4, Charsets.US_ASCII) == "fLaC" ->
                if (headerAt(4)) 8 else 4
            headerAt(0) -> 4
            else -> 0
        }
        if (data.size < body + STREAM_INFO_BYTES) return null
        fun at(i: Int) = byteAt(body + i)
        // STREAMINFO opens with two 16-bit block sizes and two 24-bit frame
        // sizes — ten bytes — and then packs, without alignment, a 20-bit
        // sample rate, a 3-bit channel count and a 5-bit sample depth, the
        // last two both stored one less than they mean.
        val sampleRate = (at(10) shl 12) or (at(11) shl 4) or (at(12) shr 4)
        val channels = ((at(12) shr 1) and 0x07) + 1
        val bitDepth = (((at(12) and 0x01) shl 4) or (at(13) shr 4)) + 1
        return FlacStreamInfo(sampleRate, channels, bitDepth).takeIf { sampleRate > 0 }
    }

    /**
     * Publishes what the decoder is really being fed, for "stats for nerds"
     * and for the quality badge above it.
     *
     * Everything the badge is decided on is measured off the stream in hand —
     * see [Measured] and [NerdStats.Snapshot.isLossless]. What a source said
     * it was about to send is carried alongside as [NerdStats.Snapshot.claimed]
     * and used for nothing but the mismatch note, because a claim is the one
     * thing that stays true after the stream it described has stopped playing.
     *
     * Bitrate is the awkward one. A lossless stream gets the rate its samples
     * decode to, which is a product of three figures already measured and is
     * the number a listener can compare between tracks. A lossy one gets the
     * container's, when the container states it — YouTube's WebM and MP4 do
     * not, so [Format.bitrate] arrives as `NO_VALUE` and the honest figure is
     * whatever named this stream instead. The source's own figure comes ahead
     * of YouTube's because a track can have both: one resolved through YouTube
     * and then upgraded to a module stream mid-song has a stale 160 sitting in
     * [NerdStats.pickedBitrateKbps] describing audio that stopped playing
     * several seconds ago. Anything still unknown is left null for the UI to
     * omit — better a shorter line than a made-up number.
     */
    private fun publishNerdStats() {
        val player = player ?: return
        val format = player.audioFormat
        val mediaId = player.currentMediaItem?.mediaId
        val measured = format?.measure()
        NerdStats.current.value = NerdStats.Snapshot(
            mimeType = format?.sampleMimeType,
            bitrateKbps = measured?.pcmBitrateKbps
                ?.takeIf { NerdStats.isLosslessMime(format?.sampleMimeType) }
                ?: format?.bitrate?.takeIf { it > 0 }?.div(1000)
                ?: NerdStats.declaredFormat(mediaId)?.kbps
                ?: NerdStats.pickedBitrateKbps(mediaId),
            sampleRateHz = measured?.sampleRateHz,
            channels = measured?.channels,
            bitDepth = measured?.bitDepth,
            claimed = NerdStats.declaredFormat(mediaId),
        )
    }

    /** Serialize only the bounded window needed for a future cold-start resume. */
    private fun saveQueueSnapshot(player: ExoPlayer) {
        if (isHeadphoneBurnInPlaying(player)) return
        if (isExternalPreviewPlaying(player)) return
        if (player.currentMediaItem?.toSong()?.let { it.isLiveRadio || it.isOnsenAudio || it.isRssAudio } == true) return
        if (player.mediaItemCount == 0) {
            persistedQueueStart = 0
            LastPlayed.clear()
            return
        }
        val range = LastPlayed.window(player.mediaItemCount, player.currentMediaItemIndex)
        if (range.isEmpty()) return
        persistedQueueStart = range.first
        LastPlayed.saveQueue(
            songs = range.map { player.getMediaItemAt(it).toSong() },
            index = player.currentMediaItemIndex - range.first,
        )
        savePlaybackState(player)
    }

    /** Make the newly installed radio queue the durable cold-start boundary. */
    private fun saveQueueSnapshotImmediately(player: ExoPlayer) {
        if (isHeadphoneBurnInPlaying(player)) return
        if (isExternalPreviewPlaying(player)) return
        if (player.currentMediaItem?.toSong()?.let { it.isLiveRadio || it.isOnsenAudio || it.isRssAudio } == true) return
        if (player.mediaItemCount == 0) {
            persistedQueueStart = 0
            LastPlayed.clearImmediately()
            return
        }
        val range = LastPlayed.window(player.mediaItemCount, player.currentMediaItemIndex)
        persistedQueueStart = range.first
        LastPlayed.saveQueueImmediately(
            songs = (0 until player.mediaItemCount).map { player.getMediaItemAt(it).toSong() },
            index = player.currentMediaItemIndex,
            positionMs = player.currentPosition,
        )
    }

    /** Drop every service-side reference that could resurrect the former queue. */
    private fun beginRadioQueue() {
        autoplayLoadJob?.cancel()
        autoplayLoadJob = null
        autoplaySeed = null
        repeatAllStash = emptyList()
        repeatAllStashSeed = null
        sessionSongHistory.clear()
        persistedQueueStart = 0
        LastPlayed.clearImmediately()
    }

    /** Persist index and position without touching or serializing queue contents. */
    private fun savePlaybackState(player: ExoPlayer) {
        if (isHeadphoneBurnInPlaying(player)) return
        if (isExternalPreviewPlaying(player)) {
            player.currentMediaItem?.toSong()?.let { saveLongTrackPosition(player, it) }
            return
        }
        if (player.currentMediaItem?.toSong()?.let { it.isLiveRadio || it.isOnsenAudio || it.isRssAudio } == true) return
        if (player.mediaItemCount == 0) return
        player.currentMediaItem?.toSong()?.let { saveLongTrackPosition(player, it) }
        LastPlayed.savePlaybackState(
            index = player.currentMediaItemIndex - persistedQueueStart,
            positionMs = player.currentPosition,
        )
    }

    private fun saveLongTrackPosition(player: ExoPlayer, song: Song) {
        val durationMs = player.duration.takeIf { it > 0L } ?: song.durationMillis()
        LongTrackResumeStore.save(
            context = applicationContext,
            song = song,
            durationMs = durationMs,
            positionMs = player.currentPosition.coerceAtLeast(0L),
        )
    }

    /** A long song keeps its own bookmark when it leaves the active queue slot. */
    private fun restoreLongTrackPosition(player: ExoPlayer, song: Song?) {
        song ?: return
        val durationMs = player.duration.takeIf { it > 0L } ?: song.durationMillis()
        if (durationMs < LongTrackResumeStore.MIN_DURATION_MS) return
        // Queue snapshots can already supply an explicit start position. Only
        // use the per-track bookmark when this item is starting at the top.
        if (player.currentPosition > LONG_TRACK_POSITION_ALREADY_SET_MS) return
        val savedPosition = LongTrackResumeStore.positionMs(applicationContext, song)
        if (savedPosition <= 0L) return
        if (savedPosition >= durationMs - LONG_TRACK_RESUME_END_CLEAR_MS) {
            LongTrackResumeStore.clear(applicationContext, song)
            return
        }
        player.seekTo(player.currentMediaItemIndex, savedPosition)
    }

    /** Restore the bounded queue without preparing or resolving a stream. */
    private fun restoreLastQueue(player: ExoPlayer): Boolean {
        val last = LastPlayed.load() ?: return false
        persistedQueueStart = 0
        player.setMediaItems(last.songs.map { it.toMediaItem() }, last.index, last.positionMs)
        return true
    }

    /** Starts a temporary, one-file session and keeps the existing queue parked. */
    private fun startExternalAudioPreview(uriString: String, isVideo: Boolean = false) {
        if (player?.let(::isHeadphoneBurnInPlaying) == true) stopHeadphoneBurnIn()
        suppressedExternalPopupUri = null
        externalPreviewLoadJob?.cancel()
        val requestGeneration = ++externalPreviewRequestGeneration
        externalPreviewLoadJob = scope.launch {
            val song = try {
                ExternalAudioPreview.readSong(applicationContext, uriString, isVideo)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                TrackLog.w("BitChord", "could not read external audio preview", error)
                Toast.makeText(applicationContext, R.string.couldnt_open_link, Toast.LENGTH_SHORT).show()
                return@launch
            }
            if (requestGeneration != externalPreviewRequestGeneration) return@launch
            val active = player ?: return@launch

            if (externalPreviewReturnState == null) {
                val items = List(active.mediaItemCount) { active.getMediaItemAt(it) }
                val index = active.currentMediaItemIndex.takeIf { it in items.indices } ?: 0
                if (items.isNotEmpty()) saveQueueSnapshot(active)
                externalPreviewReturnState = ExternalPreviewReturnState(
                    items = items,
                    index = index,
                    positionMs = active.currentPosition.coerceAtLeast(0L),
                    playWhenReady = active.playWhenReady,
                    repeatMode = active.repeatMode,
                    shuffleModeEnabled = active.shuffleModeEnabled,
                    playlistMetadata = active.playlistMetadata,
                    persistedQueueStart = persistedQueueStart,
                )
            }

            autoplayLoadJob?.cancel()
            autoplayLoadJob = null
            autoplaySeed = null
            active.repeatMode = Player.REPEAT_MODE_OFF
            active.shuffleModeEnabled = false
            val canPlayAtCurrentVolume = canStartPlaybackAtCurrentVolume()
            if (!canPlayAtCurrentVolume) {
                // A previously playing queue may still have playWhenReady set.
                // Clear it before preparing the externally selected file so a
                // zero-volume guard never lets the new item start transiently.
                active.pause()
            }
            active.setMediaItems(listOf(song.toMediaItem()), 0, 0L)
            restoreLongTrackPosition(active, song)
            active.prepare()
            if (canPlayAtCurrentVolume && prepareReplayGainBeforePlayback(active)) {
                active.play()
            }
            updateExternalAudioPopup(active)
        }
    }

    /** Plays a private looping signal while parking and later restoring the user's exact queue. */
    private fun startHeadphoneBurnIn(
        source: HeadphoneBurnInSource,
        durationMinutes: Int,
        musicUri: String?,
    ) {
        val active = player ?: return
        externalPreviewLoadJob?.cancel()
        externalPreviewRequestGeneration++
        headphoneBurnInStopJob?.cancel()
        headphoneBurnInStopJob = null
        suppressedExternalPopupUri = null
        externalAudioPopupWindow?.dismiss()

        // Replacing an existing temporary preview first restores its parked
        // queue, so this mode never mistakes the previous preview for the
        // listener's permanent queue.
        if (externalPreviewReturnState != null) restoreExternalPreview(active)

        externalPreviewLoadJob = scope.launch {
            val song = try {
                if (source == HeadphoneBurnInSource.MUSIC) {
                    ExternalAudioPreview.readSong(
                        applicationContext,
                        musicUri ?: throw IllegalArgumentException("Music source URI is missing"),
                    ).copy(isHeadphoneBurnIn = true)
                } else {
                    withContext(Dispatchers.IO) {
                        HeadphoneBurnInAudio.generatedSong(applicationContext, source)
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                TrackLog.w("BitChord", "could not prepare headphone burn-in audio", error)
                Toast.makeText(applicationContext, R.string.couldnt_open_link, Toast.LENGTH_SHORT).show()
                return@launch
            }

            if (!AppSettings.headphoneBurnInEnabled.value || player !== active) return@launch
            val items = List(active.mediaItemCount) { active.getMediaItemAt(it) }
            val index = active.currentMediaItemIndex.takeIf { it in items.indices } ?: 0
            if (items.isNotEmpty()) saveQueueSnapshot(active)
            externalPreviewReturnState = ExternalPreviewReturnState(
                items = items,
                index = index,
                positionMs = active.currentPosition.coerceAtLeast(0L),
                playWhenReady = active.playWhenReady,
                repeatMode = active.repeatMode,
                shuffleModeEnabled = active.shuffleModeEnabled,
                playlistMetadata = active.playlistMetadata,
                persistedQueueStart = persistedQueueStart,
            )

            val parkedSong = items.getOrNull(index)?.toSong()
            updateCurrentLocalPlayStats(isPlaying = false, song = parkedSong)
            resetCurrentLocalPlayStatsForTrackChange()
            if (active.isPlaying) {
                scrobbleManager?.onPlayerStateChanged(false, parkedSong, parkedSong?.durationMillis())
                listenBrainzStartMs = 0L
                listenBrainzDurationMs = null
                clearDiscordPresence()
            }
            ListeningRecorder.onStopped()
            stopLyricsTicker()

            autoplayLoadJob?.cancel()
            autoplayLoadJob = null
            autoplaySeed = null
            active.repeatMode = Player.REPEAT_MODE_ONE
            active.shuffleModeEnabled = false
            active.setMediaItems(listOf(song.toMediaItem()), 0, 0L)
            active.prepare()
            HeadphoneBurnInRuntime.start(durationMinutes)
            val mediaId = song.videoId
            headphoneBurnInStopJob = scope.launch {
                delay(durationMinutes.coerceIn(5, AppSettings.MAX_HEADPHONE_BURN_IN_DURATION_MINUTES) * 60_000L)
                val current = player
                headphoneBurnInStopJob = null
                if (current != null && isHeadphoneBurnInPlaying(current) &&
                    current.currentMediaItem?.mediaId == mediaId
                ) {
                    restoreExternalPreview(current, cancelBurnInTimer = false)
                } else {
                    HeadphoneBurnInRuntime.stop()
                }
            }
            if (!canStartPlaybackAtCurrentVolume()) {
                restoreExternalPreview(active)
                return@launch
            }
            if (prepareReplayGainBeforePlayback(active)) active.play()
            publishWidgetState()
        }
    }

    private fun stopHeadphoneBurnIn() {
        val active = player ?: return
        if (isHeadphoneBurnInPlaying(active)) restoreExternalPreview(active)
    }

    /** Shows the optional overlay only while a file-manager preview owns the player. */
    private fun updateExternalAudioPopup(active: ExoPlayer) {
        val song = active.currentMediaItem?.toSong()?.takeIf {
            it.isExternalPreview && !it.isHeadphoneBurnIn
        }
        if (
            song == null || !isExternalPreviewPlaying(active) ||
            !AppSettings.popupExternalAudioPlayer.value ||
            !android.provider.Settings.canDrawOverlays(applicationContext)
        ) {
            externalAudioPopupWindow?.dismiss()
            return
        }
        val popupKey = song.localUri ?: song.videoId
        if (suppressedExternalPopupUri == popupKey) {
            externalAudioPopupWindow?.dismiss()
            return
        }
        val popup = externalAudioPopupWindow ?: ExternalAudioPopupWindow(
            context = this,
            scope = scope,
            onPlayPause = ::toggleExternalPreviewPlayback,
            onClose = ::closeExternalAudioPopup,
        ).also { externalAudioPopupWindow = it }
        popup.show(song, active.isPlaying)
    }

    private fun toggleExternalPreviewPlayback() {
        val active = player ?: return
        if (!isExternalPreviewPlaying(active)) return
        if (active.isPlaying) {
            active.pause()
        } else if (canStartPlaybackAtCurrentVolume()) {
            if (prepareReplayGainBeforePlayback(active)) active.play()
        }
    }

    /** Closing the window hides it without pausing or changing the preview. */
    private fun closeExternalAudioPopup() {
        val song = player?.currentMediaItem?.toSong()
        suppressedExternalPopupUri = song?.let { it.localUri ?: it.videoId }
        externalAudioPopupWindow?.dismiss()
    }

    /** Restores the listener's parked queue after the preview finishes or fails. */
    private fun restoreExternalPreview(active: ExoPlayer, cancelBurnInTimer: Boolean = true) {
        if (cancelBurnInTimer) {
            headphoneBurnInStopJob?.cancel()
            headphoneBurnInStopJob = null
        }
        HeadphoneBurnInRuntime.stop()
        val parked = externalPreviewReturnState ?: return
        externalAudioPopupWindow?.dismiss()
        persistedQueueStart = parked.persistedQueueStart
        val restoredMediaId = parked.items.getOrNull(parked.index)?.mediaId
        suppressRestoredTrackTransition = restoredMediaId

        active.playWhenReady = false
        active.stop()
        active.repeatMode = parked.repeatMode
        active.shuffleModeEnabled = parked.shuffleModeEnabled
        active.playlistMetadata = parked.playlistMetadata
        if (parked.items.isEmpty()) {
            active.clearMediaItems()
        } else {
            active.setMediaItems(
                parked.items,
                parked.index.coerceIn(parked.items.indices),
                parked.positionMs,
            )
            active.prepare()
            active.playWhenReady = parked.playWhenReady
        }
        lastRepeatMode = parked.repeatMode
        if (externalPreviewReturnState == parked) externalPreviewReturnState = null
        if (parked.items.isEmpty()) suppressRestoredTrackTransition = null
        updateReplayGainForCurrentTrack(force = true)
        loadLyricsForCurrentTrack()
        if (active.isPlaying) startLyricsTicker() else stopLyricsTicker()
        publishWidgetState()
    }

    private fun isExternalPreviewPlaying(active: ExoPlayer): Boolean =
        externalPreviewReturnState != null &&
            active.currentMediaItem?.toSong()?.isExternalPreview == true

    private fun isHeadphoneBurnInPlaying(active: ExoPlayer): Boolean =
        externalPreviewReturnState != null &&
            active.currentMediaItem?.toSong()?.isHeadphoneBurnIn == true

    /** Keeps "add to queue" actions made during the preview in the parked queue. */
    private fun retainQueueAddsDuringExternalPreview(active: ExoPlayer) {
        val parked = externalPreviewReturnState ?: return
        val previewIndex = active.currentMediaItemIndex
        if (previewIndex != 0 || active.mediaItemCount <= 1) return

        val addedItems = (previewIndex + 1 until active.mediaItemCount)
            .map(active::getMediaItemAt)
        if (addedItems.isEmpty()) return

        val insertAt = (parked.index + 1).coerceIn(0, parked.items.size)
        val mergedItems = buildList(parked.items.size + addedItems.size) {
            addAll(parked.items.take(insertAt))
            addAll(addedItems)
            addAll(parked.items.drop(insertAt))
        }
        externalPreviewReturnState = parked.copy(items = mergedItems)
        // The live timeline is only the preview surface. Queue additions have
        // been captured above and will appear when the original queue returns.
        active.removeMediaItems(previewIndex + 1, active.mediaItemCount)
    }

    /**
     * PCM sample depth the renderer settled on, in bits.
     *
     * This is the figure that decides whether a hi-res file is being played as
     * one. A 24-bit FLAC whose renderer reports 16-bit PCM has been truncated
     * somewhere between the decoder and the sink, and no other number on the
     * stats line would show it — the sample rate and the codec both survive
     * that unharmed.
     *
     * `ENCODING_INVALID` and `NO_VALUE` mean the renderer hasn't said, which is
     * common for pass-through and for formats decoded straight to float, and
     * is reported as unknown rather than as a failure.
     */
    private fun bitDepthOf(pcmEncoding: Int): Int? = when (pcmEncoding) {
        C.ENCODING_PCM_8BIT -> 8
        C.ENCODING_PCM_16BIT, C.ENCODING_PCM_16BIT_BIG_ENDIAN -> 16
        C.ENCODING_PCM_24BIT, C.ENCODING_PCM_24BIT_BIG_ENDIAN -> 24
        C.ENCODING_PCM_32BIT, C.ENCODING_PCM_32BIT_BIG_ENDIAN -> 32
        C.ENCODING_PCM_FLOAT -> 32
        else -> null
    }

    /**
     * Tell the home-screen widgets what is playing.
     *
     * Kept out of [saveQueue] even though every caller does both: that one also
     * runs from the per-second sampler in [reportProgress], and pushing a bitmap
     * to the launcher once a second would be a lot of work to redraw the same
     * picture.
     *
     * [playing] overrides what the player reports, for the one caller that knows
     * better than it does — teardown, where the player is still nominally set to
     * play right up to the moment it is released.
     */
    private fun publishWidgetState(playing: Boolean? = null) {
        val exoPlayer = player ?: return
        val song = exoPlayer.currentMediaItem?.toSong() ?: return
        val reported: Player = mediaSession?.player ?: exoPlayer
        val snapshot = MediaWidgetSnapshot(
                mediaId = song.videoId,
                title = song.title,
                artist = song.artist,
                artworkUrl = song.playerArtworkAt(NOTIFICATION_ART_PX),
                // playWhenReady, not isPlaying — see MediaWidgetSnapshot.isPlaying.
                isPlaying = playing ?: reported.playWhenReady,
                hasPrevious = exoPlayer.hasPreviousMediaItem(),
                hasNext = exoPlayer.hasNextMediaItem(),
                shuffleEnabled = QueueShuffle.enabled.value,
                isLiked = LikeState.overrides.value[song.videoId] == LikeStatus.LIKE,
                canLike = song.localUri == null && com.music.bitchord.data.innertube.Innertube.cookie != null,
                positionMs = exoPlayer.currentPosition.coerceAtLeast(0L),
                durationMs = exoPlayer.duration.coerceAtLeast(0L),
            )
        MediaWidgetSnapshot.save(this, snapshot)
        MediaWidget.refresh(this)
        WearBridge.publish(this, snapshot, reported, playing)
    }

    /**
     * Hands the cache the queue ahead of the one playing: [AudioCache.QUEUE_DEPTH]
     * tracks is more than it does anything with, but it decides that, not this.
     */
    private fun prefetchAround(player: ExoPlayer) {
        val nextIndex = player.nextMediaItemIndex
        var nextArtwork: Song? = null
        var nextItem: MediaItem? = null
        val upcoming = if (nextIndex != C.INDEX_UNSET) {
            val end = (nextIndex + AudioCache.QUEUE_DEPTH - 1).coerceAtMost(player.mediaItemCount - 1)
            (nextIndex..end).map { index ->
                val item = player.getMediaItemAt(index)
                if (index == nextIndex) {
                    nextItem = item
                    nextArtwork = item.toSong()
                }
                // The title, artist and runtime the item was built with — see
                // [Song.toMediaItem]. Read here, on the player's own thread,
                // because read-ahead runs off the queue rather than off the
                // session and has no other way to reach the track's metadata.
                AudioCache.Upcoming(
                    mediaId = item.mediaId,
                    target = item.localConfiguration?.uri
                        ?.let(SourceResolver::targetIn)
                        ?: TrackMatcher.Target("", ""),
                )
            }
        } else {
            emptyList()
        }
        if (player.isPlaying) {
            nextArtwork?.let(::prefetchLocalAudioHeader)
            nextItem?.let { item -> nextArtwork?.let { song -> prefetchReplayGain(item, song) } }
        }
        PlaybackArtworkPrefetcher.prefetch(
            context = this,
            nextSong = nextArtwork,
        )
        val currentTrackReadyForReadAhead = player.isPlaying ||
            (!player.playWhenReady && player.playbackState == Player.STATE_READY)
        if (currentTrackReadyForReadAhead) {
            AudioCache.prefetchQueue(upcoming)
        } else {
            AudioCache.cancel()
        }
    }

    /**
     * Reads ReplayGain for the next local item while the current one is still
     * audible. The normal boundary callback can then apply the cached gain
     * synchronously instead of briefly clearing playWhenReady while TagLib
     * opens the next file.
     */
    private fun prefetchReplayGain(item: MediaItem, song: Song) {
        val ebuR128Enabled = AppSettings.ebuR128Enabled.value
        val replayGainEnabled = AppSettings.replayGainEnabled.value
        if ((!replayGainEnabled && !ebuR128Enabled) || BitPerfectOutput.ready.value ||
            (song.localUri.isNullOrBlank() && song.localPath.isNullOrBlank())
        ) return

        val mediaId = item.mediaId
        val albumMode = AppSettings.replayGainAlbumMode.value
        val preampDb = AppSettings.replayGainPreampDb.value
        val preventClipping = AppSettings.replayGainPreventClipping.value
        val levelingMode = AppSettings.replayGainLevelingMode.value
        val targetLufs = AppSettings.ebuR128TargetLufs.value
        val bitPerfect = BitPerfectOutput.ready.value
        val token = replayGainConfigToken(
            mediaId, song, replayGainEnabled || ebuR128Enabled, ebuR128Enabled, targetLufs,
            bitPerfect, albumMode, preampDb, preventClipping, levelingMode,
        )
        if (prefetchedReplayGain[mediaId]?.configToken == token) return
        if (replayGainPrefetchTokens.put(mediaId, token) == token) return

        scope.launch {
            try {
                val gain = if (ebuR128Enabled) {
                    ReplayGainReader.readLufsGainDb(
                        context = applicationContext,
                        song = song,
                        targetLufs = targetLufs,
                        useAlbumGain = albumMode,
                        preventClipping = preventClipping,
                    ) ?: 0f
                } else {
                    ReplayGainReader.readGainDb(
                        context = applicationContext,
                        song = song,
                        useAlbumGain = albumMode,
                        preampDb = preampDb,
                        preventClipping = preventClipping,
                        levelingMode = levelingMode,
                    )
                }
                if (isActive && replayGainPrefetchTokens[mediaId] == token) {
                    prefetchedReplayGain[mediaId] = PrefetchedReplayGain(token, gain)
                    if (prefetchedReplayGain.size > 128) {
                        prefetchedReplayGain.keys.take(prefetchedReplayGain.size - 96)
                            .forEach { key -> prefetchedReplayGain.remove(key) }
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                TrackLog.w("ReplayGain", "next-track metadata prefetch failed", error, about = mediaId)
            } finally {
                replayGainPrefetchTokens.remove(mediaId, token)
            }
        }
    }

    /**
     * Reads only the opening of the next MediaStore-backed track while the
     * current track is audible. The read is discarded immediately; it merely
     * warms the device's file cache so Media3's first header/frame read does
     * not have to wait on a cold removable-storage access after the queue skip.
     */
    private fun prefetchLocalAudioHeader(song: Song) {
        val uri = song.localUri?.let { runCatching { Uri.parse(it) }.getOrNull() } ?: return
        if (uri.scheme == "content" && uri.authority != "media") return
        if (uri.scheme != "content" && uri.scheme != "file") return

        val key = uri.toString()
        if (warmedLocalAudioHeaders.size >= LOCAL_AUDIO_PREFETCH_TRACK_LIMIT) {
            warmedLocalAudioHeaders.clear()
        }
        if (!warmedLocalAudioHeaders.add(key)) return

        localAudioPrefetchJob?.cancel()
        localAudioPrefetchJob = scope.launch(Dispatchers.IO) {
            try {
                val input = contentResolver.openInputStream(uri)
                    ?: throw java.io.IOException("local audio stream unavailable")
                input.use { stream ->
                    val buffer = ByteArray(LOCAL_AUDIO_PREFETCH_CHUNK_BYTES)
                    var remaining = LOCAL_AUDIO_PREFETCH_BYTES
                    while (remaining > 0) {
                        val read = stream.read(buffer, 0, minOf(buffer.size, remaining))
                        if (read < 0) break
                        if (read > 0) remaining -= read
                    }
                }
            } catch (cancelled: CancellationException) {
                warmedLocalAudioHeaders.remove(key)
                throw cancelled
            } catch (_: Exception) {
                // Prefetch is optional: normal Media3 playback remains the
                // fallback, and failed URIs can be tried again later.
                warmedLocalAudioHeaders.remove(key)
            }
        }
    }

    /**
     * Feeds played-seconds to [PlaybackTracker]. The tracker can't read the
     * player itself — ExoPlayer is confined to this thread — and a history
     * entry with no watchtime behind it barely registers as a listen, so the
     * sampling has to come from here.
     */
    private fun reportProgress() {
        scope.launch {
            while (isActive) {
                // Re-read every tick rather than captured once: the session
                // moves between two players, and a sampler pinned to the one
                // that happened to be first would go on reporting a player that
                // has been silent since the last crossfade.
                val player = this@PlaybackService.player
                if (player != null && isHeadphoneBurnInPlaying(player)) {
                    delay(PROGRESS_SAMPLE_MS)
                    continue
                }
                if (player != null && player.isPlaying) {
                    MediaWidgetLockMini.refreshProgress(
                        this@PlaybackService,
                        player.currentPosition.coerceAtLeast(0L),
                        player.duration.coerceAtLeast(0L),
                    )
                    if (isExternalPreviewPlaying(player)) {
                        // File-manager previews intentionally skip scrobbling
                        // and queue bookkeeping below, but still count audible
                        // time toward this device's playback history.
                        updateCurrentLocalPlayStats(isPlaying = true, song = player.currentMediaItem?.toSong())
                        savePlaybackState(player)
                        publishNerdStats()
                        delay(PROGRESS_SAMPLE_MS)
                        continue
                    }
                    lastPositionSeconds = player.currentPosition / 1000
                    player.currentMediaItem?.mediaId?.let {
                        PlaybackTracker.onProgress(it, lastPositionSeconds)
                    }
                    player.currentMediaItem?.toSong()?.let {
                        updateCurrentLocalPlayStats(isPlaying = true, song = it)
                    }
                    // The device's own listening record — see [ListeningRecorder],
                    // which counts wall-clock time between ticks rather than
                    // reading the position. This loop is the only place in the app
                    // that ticks exactly while audio is coming out, which is what
                    // makes it the right place to count from.
                    player.currentMediaItem?.toSong()?.let {
                        ListeningRecorder.onSample(it, player.duration)
                    }
                    // Only two primitive preference values. Queue JSON is
                    // written from onTimelineChanged, never from this loop.
                    savePlaybackState(player)
                    // The renderer can settle on its format a moment after the
                    // track change, which no callback of ours follows up on.
                    publishNerdStats()
                    // The backstop for the second look. The callbacks that
                    // start it fire at moments a track may not be resolved
                    // yet — the resolve happens on the loader thread when the
                    // source is opened, which for a track skipped to directly
                    // is after its own transition has been and gone. Cheap to
                    // repeat: it returns immediately unless the track is
                    // pending and nothing is already looking.
                    lookForBetterCopy(player)
                } else {
                    updateCurrentLocalPlayStats(
                        isPlaying = false,
                        song = player?.currentMediaItem?.toSong(),
                    )
                }
                delay(PROGRESS_SAMPLE_MS)
            }
        }
    }

    /**
     * Pause when the sleep timer runs out.
     *
     * `collectLatest` is what makes re-setting the timer work: the pending wait
     * is cancelled and restarted on the new deadline instead of both firing.
     */
    private fun watchSleepTimer() {
        scope.launch {
            SleepTimer.deadline.collectLatest { deadline ->
                if (deadline == null) return@collectLatest
                val remaining = deadline - SystemClock.elapsedRealtime()
                if (remaining > 0) delay(remaining)
                player?.pause()
                SleepTimer.cancel()
            }
        }
    }

    /**
     * Buffers as far ahead as a whole track rather than a rolling window.
     *
     * Media3's audio default stops loading at 13 buffer segments — around 830kB,
     * or 40 seconds of a 160kbps stream — and everything past that is fetched
     * only as playback consumes it. Since the data source writes through to
     * [AudioCache], how far ahead the player loads is also how much of the
     * track ends up on disk, and a seek past the buffered part is the one that
     * has to wait on the network.
     *
     * This matters for the track playback *starts* on. Everything after it is
     * on disk in full before it is reached, read ahead while it was still the
     * queued track — a first track has had no such chance.
     *
     * The byte ceiling is what governs; the duration is set past any song so
     * that it never becomes the binding constraint.
     *
     * Two further departures from the defaults, both about how long the
     * listener waits for sound:
     *
     *  - **Back buffer.** Media3 keeps nothing behind the playhead, so a seek
     *    *backwards* drops the buffer and reloads, while a seek forwards lands
     *    in samples already held. Half a minute of history closes that gap for
     *    the seek people actually make — nudging back a few seconds to catch a
     *    lyric — and it is deliberately no longer than that. The byte ceiling
     *    above counts *everything* the player holds, history included, so a
     *    back buffer wide enough to keep a whole track would spend the entire
     *    read-ahead budget on audio already heard: past the ceiling, loading
     *    stops, and since every second played moves a second from the front of
     *    the buffer to the back, the total never falls again and it never
     *    restarts. Read-ahead collapses and the track stalls every couple of
     *    seconds for the rest of its length. Seeking further back than this
     *    window is a disk read anyway, not a network one — [AudioCache] has
     *    written every byte already played.
     *  - **Thresholds to (re)start playback.** The defaults — 2.5s of audio
     *    before starting, 5s before resuming after a rebuffer — are sized for
     *    streaming video over a network that might stall again. Here the bytes
     *    are usually already on disk, so those seconds are spent waiting on a
     *    buffer that fills instantly and are simply dead air after a seek.
     *    Resuming is given more room than starting: a stall means the network
     *    is genuinely struggling, and coming back with a second of audio in
     *    hand only buys the next stall.
     */
    private fun farBufferingLoadControl() = DefaultLoadControl.Builder()
        .setBufferDurationsMs(
            DefaultLoadControl.DEFAULT_MIN_BUFFER_MS,
            /* maxBufferMs = */ FAR_BUFFER_MS,
            /* bufferForPlaybackMs = */ START_PLAYBACK_MS,
            /* bufferForPlaybackAfterRebufferMs = */ RESUME_PLAYBACK_MS,
        )
        // A queue skip to a local file is a user-requested track start, not a
        // network rebuffer. Reusing the 500 ms streaming gate could add up to
        // half a second to a local next-button press even when the file was local;
        // keep that protection for streams, and let local decoders start as
        // soon as a small, safe chunk is ready. The separate local setting is
        // available in Media3 1.11 and does not alter the stream thresholds.
        .setBufferDurationsMsForLocalPlayback(
            DefaultLoadControl.DEFAULT_MIN_BUFFER_FOR_LOCAL_PLAYBACK_MS,
            FAR_BUFFER_MS,
            /* bufferForPlaybackMs = */ LOCAL_START_PLAYBACK_MS,
            /* bufferForPlaybackAfterRebufferMs = */ LOCAL_RESUME_PLAYBACK_MS,
        )
        .setTargetBufferBytes(FAR_BUFFER_BYTES)
        // The explicit 8 MiB ceiling is a memory target, not a reason to stop
        // high-bitrate streams or raw local PCM before they have enough time
        // buffered to start or recover. Media3 prioritizes time while heap
        // headroom is available and falls back to the byte cap under pressure.
        .setPrioritizeTimeOverSizeThresholdsForStreaming(true)
        .setPrioritizeTimeOverSizeThresholdsForLocalPlayback(true)
        .setBackBuffer(/* backBufferDurationMs = */ BACK_BUFFER_MS, /* retainBackBufferFromKeyframe = */ true)
        .build()

    /**
     * Renderers whose audio sink only skips silence worth skipping.
     *
     * Media3's stock threshold is 100ms, which eats the breaths, rests and
     * pre-chorus beats *inside* a song — the setting reads as "make the music
     * sound rushed" rather than "trim dead air". A second-long floor leaves
     * musical pauses alone and still collapses the run-in and run-out of a
     * track. Everything else about the chain stays default, so
     * `skipSilenceEnabled` keeps driving it as before.
     */
    private fun silenceSkippingRenderers(
        downmix: MultichannelDownmixAudioProcessor,
        karaoke: KaraokeAudioProcessor,
        spatial: SpatialAudioProcessor,
        surround360: Surround360AudioProcessor,
        parametricEq: ParametricEqAudioProcessor,
        convolutionEq: ConvolutionEqAudioProcessor,
        stereoWidth: StereoWidthAudioProcessor,
        crossfeed: CrossfeedAudioProcessor,
        transition: TransitionFilterProcessor,
        replayGain: ReplayGainAudioProcessor,
        resamplerCutoff: ResamplerCutoffAudioProcessor,
        pioneerMsr: PioneerMsrAudioProcessor,
        dseeHx: DseeHxAudioProcessor,
        darUpsampler: DarPcmUpsamplingAudioProcessor,
        mastering: MasteringAudioProcessor,
    ) = object : DefaultRenderersFactory(this) {
        init {
            // The MIDI renderer is an optional Media3 extension. Keeping its
            // registration here lets MIDI use the normal AudioSink/EQ chain;
            // the platform renderer remains primary for every other format.
            setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
            // Do not force PCM_FLOAT onto an OEM speaker mixer merely because
            // the preference asks for it. The selected USB route must advertise
            // the format; otherwise Media3 uses its stable PCM16 path.
            setEnableAudioFloatOutput(configuredFloatOutput)
            if (configuredFloatOutput) {
                // c2.sec.flac.decoder produces one extra 232.2ms timestamp
                // advance per decoded buffer when Media3 requests float PCM.
                // Keep the real PCM_FLOAT sink, but decode FLAC through the
                // platform software codec on affected Samsung devices.
                setMediaCodecSelector { mimeType, requiresSecureDecoder, requiresTunnelingDecoder ->
                    val selector = if (mimeType == MimeTypes.AUDIO_FLAC) {
                        MediaCodecSelector.PREFER_SOFTWARE
                    } else {
                        MediaCodecSelector.DEFAULT
                    }
                    val candidates = selector.getDecoderInfos(
                        mimeType,
                        requiresSecureDecoder,
                        requiresTunnelingDecoder,
                    )
                    if (mimeType == MimeTypes.AUDIO_FLAC) {
                        candidates.filterNot { AudioOutputPolicy.isUnsafeFloatFlacDecoder(it.name) }
                    } else {
                        candidates
                    }
                }
            }
        }

        override fun buildAudioRenderers(
            context: Context,
            extensionRendererMode: Int,
            mediaCodecSelector: MediaCodecSelector,
            enableDecoderFallback: Boolean,
            audioSink: AudioSink,
            eventHandler: Handler,
            eventListener: androidx.media3.exoplayer.audio.AudioRendererEventListener,
            out: ArrayList<Renderer>,
        ) {
            // Preserve Media3's extension renderers and every non-codec audio
            // renderer; only replace its platform codec renderer to capture
            // the decoder's exact output channel mask.
            super.buildAudioRenderers(
                context,
                extensionRendererMode,
                mediaCodecSelector,
                enableDecoderFallback,
                audioSink,
                eventHandler,
                eventListener,
                out,
            )
            val codecRendererIndex = out.indexOfFirst { it is MediaCodecAudioRenderer }
            if (codecRendererIndex < 0) return
            val renderer = object : MediaCodecAudioRenderer(
                context,
                codecAdapterFactory,
                mediaCodecSelector,
                enableDecoderFallback,
                eventHandler,
                eventListener,
                audioSink,
            ) {
                override fun onOutputFormatChanged(
                    format: Format,
                    outputMediaFormat: android.media.MediaFormat?,
                ) {
                    val channelMask = if (
                        outputMediaFormat != null &&
                        outputMediaFormat.containsKey(android.media.MediaFormat.KEY_CHANNEL_MASK)
                    ) {
                        outputMediaFormat.getInteger(android.media.MediaFormat.KEY_CHANNEL_MASK)
                    } else {
                        Format.NO_VALUE
                    }
                    downmix.setPendingChannelMask(channelMask)
                    super.onOutputFormatChanged(format, outputMediaFormat)
                }
            }
            out[codecRendererIndex] = renderer
        }

        override fun buildAudioSink(
            context: Context,
            enableFloatOutput: Boolean,
            enableAudioTrackPlaybackParams: Boolean,
        ): AudioSink {
            val normalSink = DefaultAudioSink.Builder(context)
            .setEnableFloatOutput(enableFloatOutput)
            .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
            .setAudioOutputProvider(
                AudioTrackAudioOutputProvider.Builder(context)
                    .setAudioTrackBufferSizeProvider(
                        DefaultAudioTrackBufferSizeProvider.Builder()
                            .setTargetPcmBufferDurationUs(TARGET_PCM_BUFFER_DURATION_US)
                            .build(),
                    )
                    .build(),
            )
            .setAudioProcessorChain(
                FormatAwareAudioProcessorChain(
                    arrayOf(downmix, karaoke, pioneerMsr, dseeHx, resamplerCutoff, parametricEq, convolutionEq, stereoWidth, crossfeed, spatial, transition, replayGain, darUpsampler),
                    FormatAwareSilenceSkippingAudioProcessor(
                        MIN_SILENCE_US,
                        SilenceSkippingAudioProcessor.DEFAULT_SILENCE_RETENTION_RATIO,
                        SilenceSkippingAudioProcessor.DEFAULT_MAX_SILENCE_TO_KEEP_DURATION_US,
                        SilenceSkippingAudioProcessor.DEFAULT_MIN_VOLUME_TO_KEEP_PERCENTAGE,
                        SilenceSkippingAudioProcessor.DEFAULT_SILENCE_THRESHOLD_LEVEL,
                    ),
                    SonicAudioProcessor(),
                    afterAudioProcessors = arrayOf(surround360, mastering),
                ),
            )
            .build()
            return BitPerfectRoutingSink(
                normal = normalSink,
                bitPerfect = BitPerfectAudioSink(BitPerfectOutput.forContext(context)),
                mastering = mastering,
                floatOutput = enableFloatOutput,
            )
        }
    }

    /**
     * Push current settings onto a player. Called for both: whichever one is
     * idle right now is the one the next transition will start a song on, so it
     * cannot be left on stale settings.
     */
    private fun applySettings(player: ExoPlayer, chain: PlaybackAudioChain) {
        val bitPerfect = BitPerfectOutput.ready.value
        chain.downmix.bypassForBitPerfect = bitPerfect
        chain.downmix.config = AppSettings.currentDownmixConfig()
        chain.replayGain.normalizationGainDbFor = ::loudnessNormalizationGainDbFor
        chain.replayGain.normalizationBypassed = bitPerfect
        chain.mastering.bypassAll = bitPerfect
        chain.pioneerMsr.outputSupports96kPcm24 = currentOutputSupportsPioneerMsr()
        chain.pioneerMsr.enabled = AppSettings.pioneerMsrEnabled.value && PioneerMsrNative.isAvailable &&
            chain.pioneerMsr.outputSupports96kPcm24 && !bitPerfect
        chain.dseeHx.sourceMediaId = player.currentMediaItem?.mediaId
        chain.dseeHx.sourceCodec = dseeHxCodecFor(player.currentMediaItem)
        chain.dseeHx.enabled = AppSettings.dseeHxEnabled.value && !chain.pioneerMsr.enabled &&
            !AppSettings.darPcmUpsamplingEnabled.value && !bitPerfect
        configureDseeOutputCapabilities(chain.dseeHx)
        chain.darUpsampler.enabled = AppSettings.darPcmUpsamplingEnabled.value && !chain.pioneerMsr.enabled &&
            !chain.dseeHx.enabled && !bitPerfect
        configureDarOutputCapabilities(chain.darUpsampler)
        applyVolumeBoost(chain)
        applyAudioOffloadPreference(player)
        player.skipSilenceEnabled = effectiveSkipSilence(player.currentMediaItem)
        chain.resampler.cutoffHz = if (bitPerfect) 0 else AppSettings.resamplerCutoffHz.value
        chain.spatial.enabled = !bitPerfect && AppSettings.spatialAudio.value &&
            !chain.downmix.isActivelyDownmixing &&
            !AppSettings.surround360Enabled.value && !AppSettings.panorama360Enabled.value
        chain.surround360.surroundEnabled = AppSettings.surround360Enabled.value
        chain.surround360.panoramaEnabled = AppSettings.panorama360Enabled.value
        chain.surround360.bypassAll = bitPerfect ||
            NerdStats.declaredFormat(player.currentMediaItem?.mediaId)?.isDolbyAtmos == true
        chain.parametricEq.setConfig(
            parametricEqConfigFor(player.currentMediaItem),
            balance = AppSettings.equalizerBalance.value,
            bypassAll = bitPerfect,
        )
        chain.parametricEq.setTpdfDitherEnabled(AppSettings.tpdfDitherEnabled.value)
        chain.convolutionEq.enabled = AppSettings.convolutionEqEnabled.value
        chain.convolutionEq.bypassForBitPerfect = bitPerfect
        chain.stereoWidth.setConfig(
            enabled = AppSettings.stereoWidthEnabled.value,
            widthPercent = AppSettings.stereoWidthPercent.value,
            bypassAll = bitPerfect,
        )
        chain.karaoke.setConfig(
            enabled = AppSettings.karaokeCenterCancellationEnabled.value,
            reductionPercent = AppSettings.karaokeVocalReductionPercent.value,
            instrumentLevelPercent = AppSettings.karaokeInstrumentLevelPercent.value,
            bypassAll = bitPerfect,
        )
        chain.crossfeed.setConfig(AppSettings.crossfeedEnabled.value, bypassAll = bitPerfect)
        applyPlaybackParameters(player, bitPerfect)
        // Restore persisted shuffle and repeat states on startup.
        if (AppSettings.shuffleEnabled.value) {
            QueueShuffle.setEnabled(true)
        }
        player.repeatMode = AppSettings.repeatMode.value
    }

    private fun isMasteringPcmNeeded(): Boolean =
        AppSettings.dynamicRangeMeterEnabled.value || AppSettings.truePeakMeterEnabled.value ||
            AppSettings.isLoudnessMeterActive() ||
            (!BitPerfectOutput.ready.value && (AppSettings.multibandCompressorEnabled.value ||
                AppSettings.truePeakLimiterEnabled.value))

    private fun applyVolumeBoost(chain: PlaybackAudioChain) {
        chain.replayGain.volumeBoostDb = if (
            !BitPerfectOutput.ready.value && AppSettings.volumeBoostEnabled.value
        ) AppSettings.volumeBoostDb.value else 0f
    }

    private fun wireDownmixCallbacks(chain: PlaybackAudioChain) {
        chain.downmix.isPrimaryChain = chain === activeAudioChain
        chain.mastering.isPrimaryChain = chain === activeAudioChain
        chain.downmix.onAutoHeadroomAdjusted = { preampDb ->
            if (chain === activeAudioChain) {
                scope.launch { AppSettings.setMultichannelDownmixPreampDb(preampDb) }
            }
        }
    }

    private fun applyDownmixConfig() {
        val config = AppSettings.currentDownmixConfig()
        val bitPerfect = BitPerfectOutput.ready.value
        listOf(activeAudioChain, spareAudioChain).forEach { chain ->
            chain.downmix.bypassForBitPerfect = bitPerfect
            chain.downmix.config = config
        }
    }

    private fun effectivePlaybackSpeed(item: MediaItem?): Float {
        val playlistId = item?.mediaMetadata?.extras?.getString(EXTRA_PLAYLIST_PROFILE_ID)
        return PlaylistPlaybackSettings.profileFor(playlistId)
            ?.takeIf { it.speedOverride }
            ?.playbackSpeed
            ?.coerceIn(0.1f, 10f)
            ?: PlaylistPlaybackSettings.profileFor(item?.mediaMetadata?.extras?.getString(EXTRA_ALBUM_PROFILE_ID))
                ?.takeIf { it.speedOverride }
                ?.playbackSpeed
                ?.coerceIn(0.1f, 10f)
            ?: AppSettings.playbackSpeed.value
    }

    private fun effectiveSkipSilence(item: MediaItem?): Boolean {
        if (BitPerfectOutput.ready.value) return false
        val trackProfile = TrackPlaybackSettings.profileFor(item?.mediaId)
            ?.takeIf { it.skipSilenceOverride }
        if (trackProfile != null) return trackProfile.skipSilenceEnabled
        val playlistId = item?.mediaMetadata?.extras?.getString(EXTRA_PLAYLIST_PROFILE_ID)
        val profile = PlaylistPlaybackSettings.profileFor(playlistId)
            ?.takeIf { it.skipSilenceOverride }
            ?: PlaylistPlaybackSettings.profileFor(item?.mediaMetadata?.extras?.getString(EXTRA_ALBUM_PROFILE_ID))
                ?.takeIf { it.skipSilenceOverride }
        return profile?.skipSilenceEnabled ?: AppSettings.skipSilence.value
    }

    private fun applySkipSilenceFor(target: ExoPlayer, item: MediaItem? = target.currentMediaItem) {
        target.skipSilenceEnabled = effectiveSkipSilence(item)
    }

    private fun applyPlaybackParameters(
        target: ExoPlayer,
        bitPerfect: Boolean = BitPerfectOutput.ready.value,
    ) {
        target.playbackParameters = if (bitPerfect) {
            PlaybackParameters(1f, 1f)
        } else {
            PlaybackParameters(effectivePlaybackSpeed(target.currentMediaItem), AppSettings.playbackPitch.value)
        }
    }

    /**
     * Applies the user's USB-DAC preference through the public Android routing
     * API. This does not bypass the system USB driver: it intentionally lets
     * Android negotiate only formats the connected DAC actually advertises.
     */
    private fun applyOutputRoute() {
        val manager = audioManager ?: return
        val usb = preferredUsbDevice()
        val chosen = AudioRouting.infoFor(manager, AudioRouting.selectedId.value)
        val preferred = chosen ?: usb.takeIf { AppSettings.preferUsbDac.value }
        eachPlayer { it.setPreferredAudioDevice(preferred) }
        val routedDevice = currentOutputDevice(manager, preferred)
        observeOutputRoute(routedDevice)
        phoneSpeakerOutputActive = !castPlayback.active &&
            (routedDevice == null || routedDevice.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER)
        if (!AppSettings.speakerPlaybackAllowed.value && !castPlayback.active &&
            !isAllowedHeadphoneOrUsbRoute(routedDevice)
        ) {
            eachPlayer { candidate -> if (candidate.playWhenReady) candidate.pause() }
        }
        val outputProfileKey = routedDevice?.let { device ->
            "out-${(device.type.toString() + ":" + device.productName.toString().lowercase()).hashCode().toUInt().toString(16)}"
        } ?: "default"
        com.music.bitchord.data.settings.EqualizerSettings.activateOutputProfile(
            outputProfileKey,
            routedDevice?.productName?.toString()?.takeIf(String::isNotBlank)
                ?: routedDevice?.let { getString(outputTypeLabel(it.type)) }
                ?: getString(R.string.equalizer_this_device),
        )
        AudioOutputStatus.publish(
            manager = manager,
            requestedPcmMode = AppSettings.outputPcmMode.value,
            preferred = routedDevice,
            floatEnabled = shouldEnableFloatOutput(),
        )
        // BitPerfectOutput owns Android 14's mixer attributes for the lifetime
        // of its transport. The legacy app-wide request would race the
        // per-track sink and could clear its route while it is playing.
    }

    private fun handleOutputDeviceChange(
        removedDevices: Array<AudioDeviceInfo> = emptyArray(),
        previousRouteOverride: OutputRouteSnapshot? = lastRoutedOutputSnapshot,
    ) {
        val manager = audioManager ?: return
        val routedDevice = currentOutputDevice(manager, preferredUsbDevice())
        val previousRoute = previousRouteOverride
        val currentRoute = routedDevice?.let { OutputRouteSnapshot(it.id, it.type) }
        lastRoutedOutputSnapshot = currentRoute
        val wasRemoved = removedDevices.any { isExternalMediaOutputDeviceType(it.type) }
        val active = player
        if (shouldAutoPauseOnOutputRouteChange(
                castActive = castPlayback.active,
                isPlayingOrPlayWhenReady = active != null && (active.isPlaying || active.playWhenReady),
                previousRoute = previousRoute,
                currentRoute = currentRoute,
                removedExternalMediaDevice = wasRemoved,
                pauseOnAnyOutputChange = AppSettings.pauseOnOutputDeviceChange.value,
            )
        ) {
            outputRoutePauseGeneration++
            if (wasRemoved) VolumeHandoff.onBecomingNoisy(this)
            crossfade?.cancelTransition()
            active?.pause()
            spare?.pause()
        }
    }

    private fun observeOutputRoute(device: AudioDeviceInfo?) {
        val currentRoute = device?.let { OutputRouteSnapshot(it.id, it.type) }
        val previousRoute = lastRoutedOutputSnapshot
        lastRoutedOutputSnapshot = currentRoute
        if (shouldAutoPauseOnOutputRouteChange(
                castActive = castPlayback.active,
                isPlayingOrPlayWhenReady = player?.let { it.isPlaying || it.playWhenReady } == true,
                previousRoute = previousRoute,
                currentRoute = currentRoute,
                removedExternalMediaDevice = false,
                pauseOnAnyOutputChange = AppSettings.pauseOnOutputDeviceChange.value,
            )
        ) {
            outputRoutePauseGeneration++
            crossfade?.cancelTransition()
            player?.pause()
            spare?.pause()
        }
    }

    private fun requestBitPerfectMixerAttributes(config: AudioSink.AudioTrackConfig): Boolean {
        if (!BitPerfectOutput.ready.value || castPlayback.active) {
            AudioOutputStatus.publishBitPerfectMixer(false)
            return false
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            AudioOutputStatus.publishBitPerfectMixer(false)
            return false
        }
        val manager = audioManager ?: return false
        return requestBitPerfectMixerAttributesApi34(manager, config)
    }

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private fun requestBitPerfectMixerAttributesApi34(
        manager: AudioManager,
        config: AudioSink.AudioTrackConfig,
    ): Boolean {
        val device = runCatching {
            currentOutputDevice(manager, preferredUsbDevice())
        }.getOrNull()?.takeIf(::isUsbOutputDevice)
        if (device == null) {
            clearBitPerfectMixerPreferences()
            return false
        }

        val signature = Triple(config.sampleRate, config.encoding, config.channelConfig)
        if (preferredBitPerfectDevice?.id == device.id && preferredBitPerfectFormat == signature) {
            AudioOutputStatus.publishBitPerfectMixer(true)
            return true
        }

        val mixerAttributes = runCatching {
            manager.getSupportedMixerAttributes(device).firstOrNull { candidate ->
                val format = candidate.format
                candidate.mixerBehavior == android.media.AudioMixerAttributes.MIXER_BEHAVIOR_BIT_PERFECT &&
                    format.sampleRate == config.sampleRate &&
                    format.encoding == config.encoding &&
                    format.channelMask == config.channelConfig
            }
        }.getOrNull()
        if (mixerAttributes == null) {
            clearBitPerfectMixerPreferences()
            return false
        }

        if (preferredBitPerfectDevice?.id != null && preferredBitPerfectDevice?.id != device.id) {
            clearBitPerfectMixerPreferences()
        }

        val accepted = runCatching {
            manager.setPreferredMixerAttributes(platformMediaAudioAttributes, device, mixerAttributes)
        }.getOrDefault(false)
        if (!accepted) {
            clearBitPerfectMixerPreferences()
            return false
        }

        preferredBitPerfectDevice = device
        preferredBitPerfectFormat = signature
        AudioOutputStatus.publishBitPerfectMixer(true)
        return true
    }

    private fun clearBitPerfectMixerPreferences() {
        val manager = audioManager
        if (manager != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            clearBitPerfectMixerPreferencesApi34(manager)
        }
        preferredBitPerfectDevice = null
        preferredBitPerfectFormat = null
        AudioOutputStatus.publishBitPerfectMixer(false)
    }

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private fun clearBitPerfectMixerPreferencesApi34(manager: AudioManager) {
        val devices = (manager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).toList() +
            listOfNotNull(preferredBitPerfectDevice))
            .filter(::isUsbOutputDevice)
            .distinctBy(AudioDeviceInfo::getId)
        devices.forEach { device ->
            runCatching {
                manager.clearPreferredMixerAttributes(platformMediaAudioAttributes, device)
            }
        }
    }

    private fun isUsbOutputDevice(device: AudioDeviceInfo): Boolean = device.isSink &&
        device.type in setOf(
            AudioDeviceInfo.TYPE_USB_DEVICE,
            AudioDeviceInfo.TYPE_USB_HEADSET,
            AudioDeviceInfo.TYPE_USB_ACCESSORY,
        )

    private fun currentOutputDevice(manager: AudioManager, preferredUsb: AudioDeviceInfo?): AudioDeviceInfo? {
        AudioRouting.infoFor(manager, AudioRouting.selectedId.value)?.let { return it }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val attributes = android.media.AudioAttributes.Builder()
                .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                .setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
            runCatching { manager.getAudioDevicesForAttributes(attributes).firstOrNull() }
                .getOrNull()?.let { return it }
        }
        if (AppSettings.preferUsbDac.value) preferredUsb?.let { return it }
        val outputs = manager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        val preferredTypes = buildSet {
            add(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP)
            add(AudioDeviceInfo.TYPE_WIRED_HEADPHONES)
            add(AudioDeviceInfo.TYPE_WIRED_HEADSET)
            add(AudioDeviceInfo.TYPE_USB_DEVICE)
            add(AudioDeviceInfo.TYPE_USB_HEADSET)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(AudioDeviceInfo.TYPE_BLE_HEADSET)
                add(AudioDeviceInfo.TYPE_BLE_SPEAKER)
            }
        }
        return outputs.firstOrNull { it.type in preferredTypes } ?: outputs.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
            ?: outputs.firstOrNull()
    }

    private fun shouldBlockPlaybackOnCurrentRoute(): Boolean {
        if (AppSettings.speakerPlaybackAllowed.value || castPlayback.active) return false
        val manager = audioManager ?: return true
        return !isAllowedHeadphoneOrUsbRoute(currentOutputDevice(manager, preferredUsbDevice()))
    }

    private fun isAllowedHeadphoneOrUsbRoute(device: AudioDeviceInfo?): Boolean = when (
        device?.let { AudioRouting.kindOf(it.type) }
    ) {
        AudioRouting.Kind.WIRED, AudioRouting.Kind.USB, AudioRouting.Kind.BLUETOOTH -> true
        else -> false
    }

    /** Reads only the resolver's in-memory figure; no request is made from the audio thread. */
    private fun loudnessNormalizationGainDbFor(mediaId: String): Float? {
        if (!AppSettings.loudnessNormalization.value || BitPerfectOutput.ready.value) return null
        if (AppSettings.loudnessOffOnSpeaker.value && phoneSpeakerOutputActive) return null
        val loudnessDb = StreamResolver.loudnessDbFor(mediaId) ?: return null
        return (-loudnessDb).toFloat().takeIf { it.isFinite() }?.coerceIn(-15f, 3f)
    }

    private fun outputTypeLabel(type: Int): Int {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            (type == AudioDeviceInfo.TYPE_BLE_HEADSET || type == AudioDeviceInfo.TYPE_BLE_SPEAKER)
        ) return R.string.equalizer_bluetooth_output

        return when (type) {
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> R.string.equalizer_bluetooth_output
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_WIRED_HEADSET -> R.string.equalizer_wired_output
            AudioDeviceInfo.TYPE_USB_DEVICE,
            AudioDeviceInfo.TYPE_USB_HEADSET,
            AudioDeviceInfo.TYPE_USB_ACCESSORY -> R.string.equalizer_usb_output
            AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> R.string.equalizer_speaker_output
            else -> R.string.equalizer_other_output
        }
    }

    private fun requestOutputReconfiguration(forceRebuild: Boolean = false) {
        outputReconfigureJob?.cancel()
        outputReconfigureJob = scope.launch {
            val requestedFloat = shouldEnableFloatOutput()
            val targetMsrEnabled = AppSettings.pioneerMsrEnabled.value && PioneerMsrNative.isAvailable &&
                currentOutputSupportsPioneerMsr() && !BitPerfectOutput.ready.value
            val msrPipelineNeedsRebuild = targetMsrEnabled || activeAudioChain.pioneerMsr.enabled ||
                spareAudioChain.pioneerMsr.enabled
            val dseePipelineNeedsRebuild = AppSettings.dseeHxEnabled.value || activeAudioChain.dseeHx.enabled ||
                spareAudioChain.dseeHx.enabled
            val pcmProcessingNeedsRebuild = AppSettings.darPcmUpsamplingEnabled.value ||
                msrPipelineNeedsRebuild || dseePipelineNeedsRebuild
            if (!forceRebuild && !pcmProcessingNeedsRebuild && requestedFloat == configuredFloatOutput) {
                applyOutputRoute()
            } else {
                rebuildPlayersForOutput(requestedFloat)
            }
        }
    }

    /**
     * Rebuilds Media3's immutable AudioSink configuration without restarting
     * the app or service. Queue, item, position and play state are transferred
     * to the replacement player; the old AudioTrack is released only after the
     * MediaSession points at the new one.
     */
    private fun rebuildPlayersForOutput(enableFloat: Boolean) {
        val oldActive = player ?: return
        val items = List(oldActive.mediaItemCount) { oldActive.getMediaItemAt(it) }
        val index = oldActive.currentMediaItemIndex.takeIf { it != C.INDEX_UNSET } ?: 0
        val position = oldActive.currentPosition.coerceAtLeast(0L)
        val playWhenReady = oldActive.playWhenReady || oldActive.isPlaying
        val repeatMode = oldActive.repeatMode
        val shuffleMode = oldActive.shuffleModeEnabled

        val oldSpare = spare
        crossfade?.cancelTransition()
        configuredFloatOutput = enableFloat
        activeAudioChain = PlaybackAudioChain()
        spareAudioChain = PlaybackAudioChain()
        val newActive = buildPlayer(activeAudioChain, ownsSession = true)
        val newSpare = buildPlayer(spareAudioChain, ownsSession = false)
        AppSettings.audioSessionId.value = newActive.audioSessionId
        audioEffectManager?.setAudioSessionId(
            sessionId = newActive.audioSessionId,
            enabled = com.music.bitchord.data.settings.EqualizerSettings.enabled.value && !BitPerfectOutput.ready.value,
            bandLevels = com.music.bitchord.data.settings.EqualizerSettings.bandLevels.value,
            bassBoostStrength = com.music.bitchord.data.settings.EqualizerSettings.bassBoostStrength.value,
            virtualizerStrength = com.music.bitchord.data.settings.EqualizerSettings.virtualizerStrength.value,
        )
        spareAudioEffectManager?.setAudioSessionId(
            sessionId = newSpare.audioSessionId,
            enabled = com.music.bitchord.data.settings.EqualizerSettings.enabled.value && !BitPerfectOutput.ready.value,
            bandLevels = com.music.bitchord.data.settings.EqualizerSettings.bandLevels.value,
            bassBoostStrength = com.music.bitchord.data.settings.EqualizerSettings.bassBoostStrength.value,
            virtualizerStrength = com.music.bitchord.data.settings.EqualizerSettings.virtualizerStrength.value,
        )
        applySettings(newActive, activeAudioChain)
        applySettings(newSpare, spareAudioChain)
        newActive.repeatMode = repeatMode
        newActive.shuffleModeEnabled = shuffleMode
        activeAudioChain.dseeHx.sourceMediaId = items.getOrNull(index)?.mediaId
        activeAudioChain.dseeHx.sourceCodec = dseeHxCodecFor(items.getOrNull(index))
        if (items.isNotEmpty()) {
            newActive.setMediaItems(items, index.coerceIn(items.indices), oldActive.currentPosition.coerceAtLeast(position))
        }

        // Prepare the replacement while the current player continues running.
        // It has playWhenReady=false, so this does not start a second audio
        // stream. Swapping the session before parking the old player prevents
        // the intentional handoff from being published as a user pause.
        if (items.isNotEmpty()) newActive.prepare()
        oldActive.removeListener(playbackListener)
        oldActive.removeAnalyticsListener(formatListener)
        player = newActive
        spare = newSpare
        updateAudioEffectsEnabled()
        newActive.addListener(playbackListener)
        newActive.addAnalyticsListener(formatListener)

        mediaSession?.player = newSessionPlayer(newActive)
        applyOutputRoute()
        oldActive.playWhenReady = false
        newActive.playWhenReady = playWhenReady

        oldActive.release()
        oldSpare?.release()
        TrackLog.i(
            "AUDIO_OUT",
            "live output switch: ${if (enableFloat) "PCM_FLOAT" else "PCM_16BIT"}",
            about = newActive.currentMediaItem?.mediaId,
        )
    }

    private fun preferredUsbDevice(): AudioDeviceInfo? = audioManager
        ?.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        ?.firstOrNull { device ->
            device.type == AudioDeviceInfo.TYPE_USB_DEVICE ||
                device.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
                device.type == AudioDeviceInfo.TYPE_USB_ACCESSORY
        }

    /** Use the current route's advertised PCM rates to avoid negotiating a rate the output did not report. */
    private fun configureDarOutputCapabilities(processor: DarPcmUpsamplingAudioProcessor) {
        val rates = darOutputSampleRates()
        processor.supportedOutputSampleRates = rates
        processor.maxOutputSampleRateHz = rates.maxOrNull()
            ?: AudioTrack.getNativeOutputSampleRate(AudioManager.STREAM_MUSIC).takeIf { it > 0 }
            ?: 48_000
    }

    private fun configureDseeOutputCapabilities(processor: DseeHxAudioProcessor) {
        val rates = darOutputSampleRates()
        processor.supportedOutputSampleRates = rates
        processor.maxOutputSampleRateHz = rates.maxOrNull()
            ?: AudioTrack.getNativeOutputSampleRate(AudioManager.STREAM_MUSIC).takeIf { it > 0 }
            ?: 48_000
    }

    /** Return only source formats mapped by the Music Center-aligned kernel. */
    private fun dseeHxCodecFor(item: MediaItem?): String? {
        item ?: return null
        if (!item.isLocalPlaybackSource()) return null
        val song = item.toSong()
        val paths = listOfNotNull(
            song.localPath,
            song.localUri,
            item.localConfiguration?.uri?.lastPathSegment,
        )
        val extension = paths.asSequence()
            .map { it.substringBefore('?').substringAfterLast('/').substringAfterLast('.', "").lowercase() }
            .firstOrNull(String::isNotBlank)
            ?: return null
        return when (extension) {
            "flac" -> "flac"
            "mp3" -> "mp3"
            "aac" -> "aac"
            "wav" -> "pcm_s16le"
            else -> null
        }
    }

    private fun darOutputSampleRates(): Set<Int> {
        val manager = audioManager ?: return emptySet()
        val device = currentOutputDevice(manager, preferredUsbDevice()) ?: return emptySet()
        val rates = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                device.audioProfiles
                    .filter { it.format in setOf(
                        AudioFormat.ENCODING_PCM_16BIT,
                        AudioFormat.ENCODING_PCM_24BIT_PACKED,
                        AudioFormat.ENCODING_PCM_32BIT,
                        AudioFormat.ENCODING_PCM_FLOAT,
                    ) }
                    .flatMap { it.sampleRates.asIterable() }
            }.getOrDefault(emptyList())
        } else {
            device.sampleRates.toList()
        }
        return rates.filter { it > 0 }.toSet()
    }

    /** MSR emits packed PCM24 at 96 kHz; a route advertising only float/96 kHz cannot accept that format. */
    private fun currentOutputSupportsPioneerMsr(): Boolean {
        val manager = audioManager ?: return false
        val device = currentOutputDevice(manager, preferredUsbDevice()) ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                device.audioProfiles.any { profile ->
                    profile.format == AudioFormat.ENCODING_PCM_24BIT_PACKED &&
                        96_000 in profile.sampleRates
                }
            }.getOrDefault(false)
        } else {
            device.encodings?.contains(AudioFormat.ENCODING_PCM_24BIT_PACKED) == true &&
                96_000 in device.sampleRates
        }
    }

    private fun shouldEnableFloatOutput(): Boolean {
        val usb = preferredUsbDevice()
        // Float output would skip the mastering processors for hi-res PCM.
        if (AppSettings.multibandCompressorEnabled.value || AppSettings.truePeakLimiterEnabled.value) return false
        return AudioOutputPolicy.shouldUseFloatOutput(
            requestedMode = AppSettings.outputPcmMode.value,
            isPreferredUsbRoute = AppSettings.preferUsbDac.value && usb != null,
            advertisesPcmFloat = usb?.encodings?.contains(AudioFormat.ENCODING_PCM_FLOAT) == true,
            multichannelDownmixEnabled = AppSettings.multichannelDownmixEnabled.value,
        )
    }

    private inline fun eachPlayer(body: (ExoPlayer) -> Unit) {
        player?.let(body)
        spare?.takeIf { it !== player }?.let(body)
    }

    private fun observeSettings() {
        scope.launch {
            AppSettings.multichannelDownmixEnabled.drop(1).collect {
                requestOutputReconfiguration(forceRebuild = true)
            }
        }
        scope.launch {
            combine(
                AppSettings.multichannelDownmixPreampDb,
                AppSettings.multichannelDownmixMutedChannels,
                AppSettings.multichannelDownmixSoloChannels,
                AppSettings.multichannelDownmixAutoHeadroom,
            ) { preampDb, muted, solo, autoHeadroom ->
                DownmixConfig(
                    enabled = AppSettings.multichannelDownmixEnabled.value,
                    preampDb = preampDb,
                    mutedChannels = muted,
                    soloChannels = solo,
                    autoHeadroom = autoHeadroom,
                )
            }.distinctUntilChanged().collect { applyDownmixConfig() }
        }
        scope.launch {
            combine(AppSettings.volumeBoostEnabled, AppSettings.volumeBoostDb) { enabled, gainDb ->
                enabled to gainDb
            }.distinctUntilChanged().collect {
                applyVolumeBoost(activeAudioChain)
                applyVolumeBoost(spareAudioChain)
            }
        }
        scope.launch {
            combine(
                combine(
                    AppSettings.replayGainEnabled,
                    AppSettings.replayGainAlbumMode,
                    AppSettings.replayGainPreampDb,
                    AppSettings.replayGainPreventClipping,
                    AppSettings.replayGainLevelingMode,
                ) { enabled, album, preamp, clipping, levelingMode ->
                    listOf(enabled, album, preamp, clipping, levelingMode)
                },
                combine(AppSettings.ebuR128Enabled, AppSettings.ebuR128TargetLufs) { enabled, target ->
                    listOf(enabled, target)
                },
            ) { _, _ -> Unit }
                .distinctUntilChanged()
                .collect {
                    updateReplayGainForCurrentTrack(force = true)
                    spare?.currentMediaItem?.let(::prepareCrossfadeIncoming)
                    eachPlayer(::applyAudioOffloadPreference)
                }
        }
        scope.launch {
            combine(AppSettings.convolutionEqEnabled, AppSettings.convolutionEqImpulseName) { enabled, name ->
                enabled to name
            }.distinctUntilChanged().collectLatest { (_, name) ->
                val response = if (name.isBlank()) null else withContext(Dispatchers.IO) {
                    ConvolutionImpulseFile.read(applicationContext)
                }
                activeAudioChain.convolutionEq.setImpulseResponse(response)
                spareAudioChain.convolutionEq.setImpulseResponse(response)
                updateAdvancedAudioEffects()
                eachPlayer(::applyAudioOffloadPreference)
            }
        }
        scope.launch {
            combine(
                AppSettings.skipSilence,
                PlaylistPlaybackSettings.revision,
                TrackPlaybackSettings.revision,
                BitPerfectOutput.ready,
            ) { _, _, _, _ -> Unit }
                .collect { eachPlayer(::applySkipSilenceFor) }
        }
        scope.launch {
            combine(
                combine(
                    AppSettings.audioOffloadEnabled,
                    AppSettings.crossfadeDurationMs,
                    AppSettings.showAnalogDigitalPeakMeter,
                    AppSettings.showSpectrumAnalyzer,
                ) { enabled, crossfadeDurationMs, peakMeter, spectrumAnalyzer ->
                    enabled to (crossfadeDurationMs == 0 && !peakMeter && !spectrumAnalyzer)
                },
                combine(
                    AppSettings.milkDropVisualizerEnabled,
                    AppSettings.surround360Enabled,
                    AppSettings.panorama360Enabled,
                    AppSettings.stereoWidthEnabled,
                    combine(
                        AppSettings.crossfeedEnabled,
                        BitPerfectOutput.ready,
                        AppSettings.karaokeCenterCancellationEnabled,
                    ) { crossfeed, bitPerfect, karaoke ->
                        Triple(crossfeed, bitPerfect, karaoke)
                    },
                ) { milkDrop, surround, panorama, stereoWidth, audioProcessing ->
                    !milkDrop && !surround && !panorama &&
                        (!stereoWidth || audioProcessing.second) &&
                        (!audioProcessing.first || audioProcessing.second) &&
                        (!audioProcessing.third || audioProcessing.second)
                },
                combine(
                    AppSettings.multibandCompressorEnabled,
                    AppSettings.truePeakLimiterEnabled,
                    AppSettings.loudnessMeterEnabled,
                    AppSettings.ebuR128MeterEnabled,
                    combine(AppSettings.dynamicRangeMeterEnabled, AppSettings.truePeakMeterEnabled) { a, b -> a || b },
                ) { a, b, c, d, e -> a || b || c || d || e },
            ) { base, optionalPcmProcessing, mastering ->
                base.first && base.second && optionalPcmProcessing && !mastering
            }.distinctUntilChanged().collect { effectiveOffload ->
                eachPlayer(::applyAudioOffloadPreference)
                // Do not let an already armed overlap run after offload becomes
                // effective (for example when crossfade is turned off mid-fade).
                if (effectiveOffload) crossfade?.cancelTransition()
            }
        }
        scope.launch {
            AppSettings.resamplerCutoffHz.collect { cutoff ->
                val effectiveCutoff = if (BitPerfectOutput.ready.value) 0 else cutoff
                activeAudioChain.resampler.cutoffHz = effectiveCutoff
                spareAudioChain.resampler.cutoffHz = effectiveCutoff
            }
        }
        scope.launch {
            AppSettings.darPcmUpsamplingEnabled.drop(1).collect {
                // The processor changes the negotiated PCM rate, so rebuild
                // both sinks while preserving queue and current playback position.
                requestOutputReconfiguration(forceRebuild = true)
            }
        }
        scope.launch {
            AppSettings.dseeHxEnabled.drop(1).collect {
                requestOutputReconfiguration(forceRebuild = true)
            }
        }
        scope.launch {
            AppSettings.pioneerMsrEnabled.drop(1).collect { enabled ->
                // Bluetooth routes such as WH-1000XM6 expose float/96 kHz but
                // not packed PCM24/96 kHz. Rebuilding for MSR on those routes
                // would negotiate an unsupported AudioTrack format and stop
                // playback. The current player can stay untouched because
                // applySettings will keep its MSR processor bypassed there.
                val targetMsrEnabled = enabled && PioneerMsrNative.isAvailable &&
                    currentOutputSupportsPioneerMsr() && !BitPerfectOutput.ready.value
                if (activeAudioChain.pioneerMsr.enabled != targetMsrEnabled ||
                    spareAudioChain.pioneerMsr.enabled != targetMsrEnabled
                ) {
                    requestOutputReconfiguration(forceRebuild = true)
                }
            }
        }
        scope.launch {
            AppSettings.dsdPlaybackEnabled.drop(1).collect {
                requestOutputReconfiguration(forceRebuild = true)
            }
        }
        scope.launch {
            AppSettings.pausePlaybackAtZeroVolume.collect { enabled ->
                if (enabled) pauseLocalPlaybackIfVolumeIsZero()
            }
        }
        scope.launch {
            BitPerfectOutput.ready.drop(1).collect { enabled ->
                crossfade?.cancelTransition()
                activeAudioChain.replayGain.normalizationBypassed = enabled
                spareAudioChain.replayGain.normalizationBypassed = enabled
                activeAudioChain.pioneerMsr.enabled = AppSettings.pioneerMsrEnabled.value &&
                    PioneerMsrNative.isAvailable && activeAudioChain.pioneerMsr.outputSupports96kPcm24 && !enabled
                spareAudioChain.pioneerMsr.enabled = AppSettings.pioneerMsrEnabled.value &&
                    PioneerMsrNative.isAvailable && spareAudioChain.pioneerMsr.outputSupports96kPcm24 && !enabled
                activeAudioChain.darUpsampler.enabled = AppSettings.darPcmUpsamplingEnabled.value && !activeAudioChain.pioneerMsr.enabled && !enabled
                spareAudioChain.darUpsampler.enabled = AppSettings.darPcmUpsamplingEnabled.value && !spareAudioChain.pioneerMsr.enabled && !enabled
                activeAudioChain.dseeHx.enabled = AppSettings.dseeHxEnabled.value && !enabled &&
                    !activeAudioChain.pioneerMsr.enabled && !AppSettings.darPcmUpsamplingEnabled.value
                spareAudioChain.dseeHx.enabled = AppSettings.dseeHxEnabled.value && !enabled &&
                    !spareAudioChain.pioneerMsr.enabled && !AppSettings.darPcmUpsamplingEnabled.value
                applyVolumeBoost(activeAudioChain)
                applyVolumeBoost(spareAudioChain)
                eachPlayer { current ->
                    applySkipSilenceFor(current)
                    applyPlaybackParameters(current, enabled)
                }
                val effectiveCutoff = if (enabled) 0 else AppSettings.resamplerCutoffHz.value
                activeAudioChain.resampler.cutoffHz = effectiveCutoff
                spareAudioChain.resampler.cutoffHz = effectiveCutoff
                activeAudioChain.replayGain.gainDb = 0f
                spareAudioChain.replayGain.gainDb = 0f
                applyDownmixConfig()
                applySpatialAudioEnabled()
                updateAdvancedAudioEffects()
                updateAudioEffectsEnabled()
                updateReplayGainForCurrentTrack(force = true)
                spare?.currentMediaItem?.let(::prepareCrossfadeIncoming)
                if (AppSettings.dseeHxEnabled.value) requestOutputReconfiguration(forceRebuild = true)

            }
        }
        UsbDirectDevices.init(this)
        BitPerfectOutput.watch(this)
        UsbDirectDevices.onChanged = {
            BitPerfectOutput.refreshReady(this)
            scope.launch {
                if (AppSettings.bitPerfectMode.value == BitPerfectMode.USB_DIRECT) {
                    UsbDirectDevices.requestPermission(this@PlaybackService)
                    requestOutputReconfiguration(forceRebuild = true)
                }
            }
        }
        scope.launch {
            AppSettings.bitPerfectMode.collect { mode ->
                BitPerfectOutput.refreshReady(this@PlaybackService)
                if (mode == BitPerfectMode.USB_DIRECT) UsbDirectDevices.requestPermission(this@PlaybackService)
            }
        }
        scope.launch {
            AppSettings.bitPerfectMode.drop(1).collect {
                requestOutputReconfiguration(forceRebuild = true)
            }
        }
        scope.launch {
            AppSettings.usbAllowFixedVolume.drop(1).collect {
                if (AppSettings.bitPerfectMode.value == BitPerfectMode.USB_DIRECT) {
                    requestOutputReconfiguration(forceRebuild = true)
                }
            }
        }
        scope.launch {
            AppSettings.convertForLimitedDac.drop(1).collect {
                requestOutputReconfiguration(forceRebuild = true)
            }
        }
        scope.launch {
            AppSettings.audioFocusLevel.drop(1).collect { level ->
                val active = player
                if (active?.playWhenReady == true) {
                    resumeAfterAudioFocus = false
                    if (!requestAudioFocus(level)) {
                        active.pause()
                        abandonAudioFocus()
                    }
                } else if (!resumeAfterAudioFocus) {
                    abandonAudioFocus()
                }
            }
        }
        scope.launch {
            AppSettings.preferUsbDac.drop(1).collect { requestOutputReconfiguration() }
        }
        scope.launch {
            AudioRouting.selectedId.drop(1).distinctUntilChanged().collect {
                requestOutputReconfiguration()
            }
        }
        scope.launch {
            AppSettings.speakerPlaybackAllowed.drop(1).collect { requestOutputReconfiguration() }
        }
        scope.launch {
            AppSettings.outputPcmMode.drop(1).collect { requestOutputReconfiguration() }
        }
        scope.launch {
            // Keep speed and pitch together. During an overlap, the transition
            // controller owns tempo ratios and restores each deck's playlist
            // speed once the handoff settles.
            combine(
                AppSettings.playbackSpeed,
                AppSettings.playbackPitch,
                BitPerfectOutput.ready,
                PlaylistPlaybackSettings.revision,
            ) { _, _, _, _ -> Unit }.collect {
                if (crossfade?.isTransitioning() != true) eachPlayer { applyPlaybackParameters(it) }
            }
        }
        scope.launch {
            combine(
                AppSettings.syncedLyrics,
                AppSettings.lyricsSources,
                AppSettings.lyricsSourceOrder,
                AppSettings.prioritizeSyllableSync,
                AppSettings.preferEmbeddedLocalLyrics,
            ) { _, _, _, _, _ -> Unit }.collect {
                loadLyricsForCurrentTrack()
            }
        }
        scope.launch {
            AppSettings.spatialAudio.collect { applySpatialAudioEnabled() }
        }
        scope.launch {
            combine(AppSettings.surround360Enabled, AppSettings.panorama360Enabled) { surround, panorama ->
                surround to panorama
            }.drop(1).distinctUntilChanged().collect {
                applySpatialAudioEnabled()
                requestOutputReconfiguration(forceRebuild = true)
            }
        }
        scope.launch {
            AppSettings.parametricEqConfig.collect { updateAdvancedAudioEffects() }
        }
        scope.launch {
            AppSettings.stereoWidthEnabled.collect { updateAdvancedAudioEffects() }
        }
        scope.launch {
            AppSettings.stereoWidthPercent.collect { updateAdvancedAudioEffects() }
        }
        // Float output skips every processor for hi-res PCM, so it is turned
        // off while the compressor or limiter is on.
        scope.launch {
            combine(AppSettings.multibandCompressorEnabled, AppSettings.truePeakLimiterEnabled) { a, b -> a || b }
                .distinctUntilChanged().drop(1).collect { requestOutputReconfiguration() }
        }
        scope.launch {
            AppSettings.crossfeedEnabled.collect { updateAdvancedAudioEffects() }
        }
        scope.launch {
            AppSettings.karaokeCenterCancellationEnabled.collect {
                updateAdvancedAudioEffects()
                eachPlayer(::applyAudioOffloadPreference)
            }
        }
        scope.launch {
            AppSettings.karaokeVocalReductionPercent.collect { updateAdvancedAudioEffects() }
        }
        scope.launch {
            AppSettings.karaokeInstrumentLevelPercent.collect { updateAdvancedAudioEffects() }
        }
        scope.launch {
            AppSettings.parametricEqEnabled.collect { updateAdvancedAudioEffects() }
        }
        scope.launch {
            AppSettings.parametricEqBands.collect { updateAdvancedAudioEffects() }
        }
        scope.launch {
            AppSettings.channelSwapEnabled.collect { updateAdvancedAudioEffects() }
        }
        scope.launch {
            AppSettings.equalizerBalance.collect { updateAdvancedAudioEffects() }
        }
        scope.launch {
            AppSettings.tpdfDitherEnabled.collect { updateAdvancedAudioEffects() }
        }
        scope.launch {
            AppSettings.reverbEnabled.collect { updateAdvancedAudioEffects() }
        }
        scope.launch {
            AppSettings.reverbAmount.collect { updateAdvancedAudioEffects() }
        }
        scope.launch {
            com.music.bitchord.data.settings.EqualizerSettings.enabled.collect {
                updateAudioEffectsEnabled()
            }
        }
        scope.launch {
            com.music.bitchord.data.settings.EqualizerSettings.bandLevels.collect {
                updateAudioEffectsEnabled()
            }
        }
        scope.launch {
            com.music.bitchord.data.settings.EqualizerSettings.bassBoostStrength.collect {
                updateAudioEffectsEnabled()
            }
        }
        scope.launch {
            com.music.bitchord.data.settings.EqualizerSettings.virtualizerStrength.collect {
                updateAudioEffectsEnabled()
            }
        }
        scope.launch {
            TrackPlaybackSettings.revision.collect {
                updateAudioEffectsEnabled()
                eachPlayer(::applyAudioOffloadPreference)
            }
        }
        scope.launch {
            PlaylistPlaybackSettings.revision.collect {
                updateAdvancedAudioEffects()
                eachPlayer(::applyAudioOffloadPreference)
            }
        }
        scope.launch {
            combine(AppSettings.diracAudioEnabled, AppSettings.diracAudioPreset) { enabled, preset -> enabled to preset }
                .distinctUntilChanged()
                .collect { updateAudioEffectsEnabled() }
        }
    }

    /**
     * The effective spatial-audio state: the user's toggle, unless the
     * active player's decoder is currently on a Dolby Atmos (E-AC-3 JOC)
     * stream, in which case it's forced off. [activeTrackIsDolbyAtmos] only
     * ever describes the active player — see [formatListener] — so both
     * processors are kept in lockstep rather than tracking a role swap.
     */
    private fun applySpatialAudioEnabled() {
        val surround360 = AppSettings.surround360Enabled.value
        val panorama360 = AppSettings.panorama360Enabled.value
        val active360 = surround360 || panorama360
        val enabled = AppSettings.spatialAudio.value && !active360 &&
            !BitPerfectOutput.ready.value &&
            !activeAudioChain.downmix.isActivelyDownmixing &&
            !activeTrackIsDolbyAtmos
        activeAudioChain.spatial.enabled = enabled
        activeAudioChain.surround360.surroundEnabled = surround360
        activeAudioChain.surround360.panoramaEnabled = panorama360
        activeAudioChain.surround360.bypassAll = BitPerfectOutput.ready.value || activeTrackIsDolbyAtmos
        val standbyItem = spare?.currentMediaItem
        val standbyAtmos = NerdStats.declaredFormat(standbyItem?.mediaId)?.isDolbyAtmos == true
        spareAudioChain.spatial.enabled = AppSettings.spatialAudio.value && !active360 &&
            !BitPerfectOutput.ready.value &&
            !spareAudioChain.downmix.isActivelyDownmixing &&
            !standbyAtmos
        spareAudioChain.surround360.surroundEnabled = surround360
        spareAudioChain.surround360.panoramaEnabled = panorama360
        spareAudioChain.surround360.bypassAll = BitPerfectOutput.ready.value || standbyAtmos
    }

    private fun updateAudioEffectsEnabled() {
        val settings = com.music.bitchord.data.settings.EqualizerSettings
        val bitPerfect = BitPerfectOutput.ready.value
        val regularEqEnabled = settings.enabled.value && !bitPerfect
        val applyProfile = { manager: com.music.bitchord.playback.equalizer.AudioEffectManager?, isDolbyAtmos: Boolean, mediaId: String? ->
            val diracEnabled = AppSettings.diracAudioEnabled.value && !bitPerfect && !isDolbyAtmos
            val trackProfile = TrackPlaybackSettings.profileFor(mediaId)
                ?.takeIf { it.eqOverride }
            val bandLevels = if (trackProfile != null) {
                trackProfile.eqBandLevels.mapIndexed { band, level ->
                    band to level.coerceIn(-1500, 1500).toShort()
                }.toMap()
            } else if (diracEnabled) {
                com.music.bitchord.playback.equalizer.EqualizerPreset
                    .diracPresetByIndex(AppSettings.diracAudioPreset.value)
                    .bandLevels
                    .mapIndexed { band, level -> band to level }
                    .toMap()
            } else {
                settings.bandLevels.value
            }
            val effectsEnabled = if (trackProfile != null) trackProfile.eqEnabled && !bitPerfect
                else regularEqEnabled || diracEnabled
            val bassBoost = if (trackProfile != null) 0 else settings.bassBoostStrength.value.takeIf { regularEqEnabled } ?: 0
            val virtualizer = if (trackProfile != null) 0 else settings.virtualizerStrength.value.takeIf { regularEqEnabled } ?: 0
            manager?.applyAll(effectsEnabled, bandLevels, bassBoost, virtualizer)
        }
        val activeItem = player?.currentMediaItem
        val standbyItem = spare?.currentMediaItem
        val standbyIsDolbyAtmos = standbyItem?.mediaId
            ?.let { NerdStats.declaredFormat(it)?.isDolbyAtmos } == true
        applyProfile(audioEffectManager, activeTrackIsDolbyAtmos, activeItem?.mediaId)
        applyProfile(spareAudioEffectManager, standbyIsDolbyAtmos, standbyItem?.mediaId)
        updateAdvancedAudioEffects()
    }

    /** Requests Android audio offload only when the two-player crossfade is idle. */
    private fun applyAudioOffloadPreference(target: ExoPlayer) {
        val enabled = AppSettings.audioOffloadEnabled.value &&
            AppSettings.crossfadeDurationMs.value == 0 &&
            !TrackPlaybackSettings.hasEnabledTrackCrossfades() &&
            !PlaylistPlaybackSettings.hasEnabledCrossfades() &&
            !AppSettings.darPcmUpsamplingEnabled.value &&
            (!AppSettings.dseeHxEnabled.value || BitPerfectOutput.ready.value) &&
            !(AppSettings.pioneerMsrEnabled.value && PioneerMsrNative.isAvailable &&
                currentOutputSupportsPioneerMsr() && !BitPerfectOutput.ready.value) &&
            !AppSettings.showAnalogDigitalPeakMeter.value &&
            !AppSettings.showSpectrumAnalyzer.value &&
            !isMasteringPcmNeeded() &&
            !AppSettings.milkDropVisualizerEnabled.value &&
            !AppSettings.surround360Enabled.value &&
            !AppSettings.panorama360Enabled.value &&
            ((!AppSettings.replayGainEnabled.value && !AppSettings.ebuR128Enabled.value) || BitPerfectOutput.ready.value) &&
            (!AppSettings.convolutionEqEnabled.value || BitPerfectOutput.ready.value) &&
            (!AppSettings.stereoWidthEnabled.value || BitPerfectOutput.ready.value) &&
            (!AppSettings.crossfeedEnabled.value || BitPerfectOutput.ready.value) &&
            (!AppSettings.karaokeCenterCancellationEnabled.value || BitPerfectOutput.ready.value)
        val preferences = TrackSelectionParameters.AudioOffloadPreferences.Builder()
            .setAudioOffloadMode(
                if (enabled) TrackSelectionParameters.AudioOffloadPreferences.AUDIO_OFFLOAD_MODE_ENABLED
                else TrackSelectionParameters.AudioOffloadPreferences.AUDIO_OFFLOAD_MODE_DISABLED,
            )
            .build()
        runCatching {
            target.trackSelectionParameters = target.trackSelectionParameters
                .buildUpon()
                .setAudioOffloadPreferences(preferences)
                .build()
        }.onFailure { error ->
            // This optional platform path must never interrupt ordinary playback.
            Log.w("BitChord", "Could not apply audio offload preference", error)
        }
    }

    /** Keeps optional PCM and platform effects aligned on both crossfade players. */
    private fun updateAdvancedAudioEffects() {
        val bitPerfect = BitPerfectOutput.ready.value
        val balance = AppSettings.equalizerBalance.value
        applyParametricEqToChain(activeAudioChain, player?.currentMediaItem, bitPerfect, balance)
        applyParametricEqToChain(spareAudioChain, spare?.currentMediaItem, bitPerfect, balance)
        activeAudioChain.stereoWidth.setConfig(
            AppSettings.stereoWidthEnabled.value,
            AppSettings.stereoWidthPercent.value,
            bitPerfect,
        )
        spareAudioChain.stereoWidth.setConfig(
            AppSettings.stereoWidthEnabled.value,
            AppSettings.stereoWidthPercent.value,
            bitPerfect,
        )
        activeAudioChain.mastering.bypassAll = bitPerfect
        spareAudioChain.mastering.bypassAll = bitPerfect
        activeAudioChain.crossfeed.setConfig(AppSettings.crossfeedEnabled.value, bypassAll = bitPerfect)
        spareAudioChain.crossfeed.setConfig(AppSettings.crossfeedEnabled.value, bypassAll = bitPerfect)
        activeAudioChain.karaoke.setConfig(
            AppSettings.karaokeCenterCancellationEnabled.value,
            AppSettings.karaokeVocalReductionPercent.value,
            AppSettings.karaokeInstrumentLevelPercent.value,
            bypassAll = bitPerfect,
        )
        spareAudioChain.karaoke.setConfig(
            AppSettings.karaokeCenterCancellationEnabled.value,
            AppSettings.karaokeVocalReductionPercent.value,
            AppSettings.karaokeInstrumentLevelPercent.value,
            bypassAll = bitPerfect,
        )
        activeAudioChain.convolutionEq.enabled = AppSettings.convolutionEqEnabled.value
        activeAudioChain.convolutionEq.bypassForBitPerfect = bitPerfect
        spareAudioChain.convolutionEq.enabled = AppSettings.convolutionEqEnabled.value
        spareAudioChain.convolutionEq.bypassForBitPerfect = bitPerfect

        val reverbEnabled = AppSettings.reverbEnabled.value && !bitPerfect
        val reverbAmount = AppSettings.reverbAmount.value
        audioEffectManager?.applyReverb(reverbEnabled, reverbAmount)
        spareAudioEffectManager?.applyReverb(reverbEnabled, reverbAmount)
    }

    private fun applyParametricEqToChain(
        chain: PlaybackAudioChain,
        item: MediaItem?,
        bitPerfect: Boolean = BitPerfectOutput.ready.value,
        balance: Float = AppSettings.equalizerBalance.value,
    ) {
        chain.parametricEq.setConfig(
            parametricEqConfigFor(item),
            balance = balance,
            bypassAll = bitPerfect,
        )
        chain.parametricEq.setTpdfDitherEnabled(AppSettings.tpdfDitherEnabled.value)
    }

    private fun parametricEqConfigFor(item: MediaItem?): com.music.bitchord.data.settings.ParametricEqConfig {
        val base = AppSettings.parametricEqConfig.value.copy(
            enabled = AppSettings.parametricEqEnabled.value,
            swapChannels = AppSettings.channelSwapEnabled.value,
        )
        val playlistId = item?.mediaMetadata?.extras?.getString(EXTRA_PLAYLIST_PROFILE_ID)
        val profile = PlaylistPlaybackSettings.profileFor(playlistId)
            ?.takeIf { it.eqOverride }
            ?: PlaylistPlaybackSettings.profileFor(item?.mediaMetadata?.extras?.getString(EXTRA_ALBUM_PROFILE_ID))
                ?.takeIf { it.eqOverride }
            ?: return base
        val bands = (0 until profile.eqBandCount.coerceIn(1, PlaylistPlaybackSettings.MAX_EQ_BANDS)).map { index ->
            ParametricEqBand(
                frequencyHz = PlaylistPlaybackSettings.eqBandCenterFrequenciesHz[index],
                q = 1f,
                gainDb = profile.eqBandGainsCentiDb.getOrElse(index) { 0 } / 100f,
                filterType = ParametricEqFilterType.PEAKING,
            )
        }
        return base.copy(
            enabled = profile.eqEnabled,
            globalBands = bands,
            leftBands = emptyList(),
            rightBands = emptyList(),
            activePresetId = null,
            activePresetName = null,
        )
    }

    private fun observeScrobbling() {
        // Keep the manager alive while its timing settings change, so updating
        // a preference does not cancel the current track's scrobble timer.
        scope.launch {
            // Explicit <Any, _>: these flows have mixed element types, and letting
            // the reified vararg combine() infer T lands on an intersection type.
            combine<Any, ScrobblingSnapshot>(
                AppSettings.lastfmEnabled,
                AppSettings.lastfmScrobbleEnabled,
                AppSettings.lastfmNowPlaying,
                AppSettings.lastfmPrimaryArtistOnly,
                AppSettings.lastfmSessionKey,
                AppSettings.lastfmApiKey,
                AppSettings.lastfmSecret,
                AppSettings.lastfmEndpoint,
                AppSettings.scrobbleMinDuration,
                AppSettings.scrobbleDelayPercent,
                AppSettings.scrobbleDelaySeconds,
                AppSettings.resonanceEnabled,
                AppSettings.resonanceServer,
                AppSettings.resonanceUsername,
                AppSettings.resonanceApiKey,
                AppSettings.resonancePrimaryArtistOnly,
            ) { values ->
                ScrobblingSnapshot(
                    lastfmEnabled = values[0] as Boolean,
                    scrobbleEnabled = values[1] as Boolean,
                    nowPlaying = values[2] as Boolean,
                    primaryArtistOnly = values[3] as Boolean,
                    sessionKey = values[4] as String,
                    apiKey = values[5] as String,
                    secret = values[6] as String,
                    endpoint = values[7] as String,
                    minDuration = values[8] as Int,
                    delayPercent = values[9] as Float,
                    delaySeconds = values[10] as Int,
                    resonanceEnabled = values[11] as Boolean,
                    resonanceServer = values[12] as String,
                    resonanceUsername = values[13] as String,
                    resonanceApiKey = values[14] as String,
                    resonancePrimaryArtistOnly = values[15] as Boolean,
                )
            }.collectLatest { snapshot ->
                val lastFmConfigured = AppSettings.scrobblingAvailable &&
                    snapshot.lastfmEnabled &&
                    snapshot.scrobbleEnabled &&
                    snapshot.sessionKey.isNotBlank() &&
                    snapshot.apiKey.isNotBlank() &&
                    snapshot.secret.isNotBlank()
                val resonanceConfigured = AppSettings.scrobblingAvailable && snapshot.resonanceEnabled &&
                    ResonanceManager.isConfigured(
                        snapshot.resonanceServer,
                        snapshot.resonanceUsername,
                        snapshot.resonanceApiKey,
                    )

                if (!lastFmConfigured && !resonanceConfigured) {
                    scrobbleManager?.destroy()
                    scrobbleManager = null
                    return@collectLatest
                }

                if (lastFmConfigured) {
                    LastFM.configure(
                        endpoint = snapshot.endpoint.ifBlank { LastFM.DEFAULT_API_ENDPOINT },
                        apiKey = snapshot.apiKey,
                        secret = snapshot.secret,
                        sessionKey = snapshot.sessionKey,
                    )
                }
                val manager = scrobbleManager ?: ScrobbleManager(scope).also {
                    scrobbleManager = it
                }
                manager.minSongDuration = snapshot.minDuration
                manager.scrobbleDelayPercent = snapshot.delayPercent
                manager.scrobbleDelaySeconds = snapshot.delaySeconds
                manager.useLastFm = lastFmConfigured
                manager.useNowPlaying = lastFmConfigured && snapshot.nowPlaying
                manager.usePrimaryArtistOnly = snapshot.primaryArtistOnly
                manager.useResonance = resonanceConfigured
                manager.resonanceServer = snapshot.resonanceServer
                manager.resonanceUsername = snapshot.resonanceUsername
                manager.resonanceApiKey = snapshot.resonanceApiKey
                manager.resonancePrimaryArtistOnly = snapshot.resonancePrimaryArtistOnly

                player?.let { exoPlayer ->
                    if (exoPlayer.isPlaying) {
                        manager.onPlayerStateChanged(
                            isPlaying = true,
                            song = exoPlayer.currentMediaItem?.toSong(),
                            durationMs = exoPlayer.duration.takeIf { it > 0 },
                        )
                    }
                }
            }
        }
    }

    private data class ScrobblingSnapshot(
        val lastfmEnabled: Boolean,
        val scrobbleEnabled: Boolean,
        val nowPlaying: Boolean,
        val primaryArtistOnly: Boolean,
        val sessionKey: String,
        val apiKey: String,
        val secret: String,
        val endpoint: String,
        val minDuration: Int,
        val delayPercent: Float,
        val delaySeconds: Int,
        val resonanceEnabled: Boolean,
        val resonanceServer: String,
        val resonanceUsername: String,
        val resonanceApiKey: String,
        val resonancePrimaryArtistOnly: Boolean,
    )

    // ---- Discord Rich Presence -------------------------------------------------

    /**
     * Keeps the gateway connection in step with the settings that decide whether
     * there should be one, and re-pushes the presence when the settings that
     * decide what it *says* change.
     *
     * Two collectors rather than one because the two do different work. The
     * account and the master switch can only be honoured by building or tearing
     * down a connection; everything else is a field in a payload that can be
     * re-sent over the connection already open. Combining them would reconnect
     * the socket every time the user typed a character into a button label.
     */
    private fun observeDiscord() {
        scope.launch {
            combine(
                AppSettings.discordToken,
                AppSettings.discordRpcEnabled,
                AppSettings.offlineMode,
            ) { token, enabled, offline -> token.takeIf { enabled && !offline && it.isNotBlank() } }
                .distinctUntilChanged()
                .collectLatest { token ->
                    // Torn down before anything is built, so switching accounts
                    // can't leave the old one's socket up publishing under a
                    // profile the user has just disconnected.
                    discordUpdateJob?.cancel()
                    discordRpc?.let { rpc ->
                        val wasUp = discordPresenceUp
                        discordPresenceUp = false
                        // On IO, not on this collector's main thread: the
                        // teardown closes a socket, and closing one gracefully
                        // — which is what flushes the presence-clear queued on
                        // the line above — blocks until the frame is away.
                        //
                        // Bounded, and that is the point rather than a
                        // precaution. This runs on the way to *replacing*
                        // [discordRpc], so for as long as it takes the field is
                        // null and the feature is off: a teardown that hung —
                        // which one waiting on an unreachable socket did — read
                        // to the user as a switch that had stopped working
                        // altogether until the app was restarted.
                        withContext(Dispatchers.IO + NonCancellable) {
                            withTimeoutOrNull(DISCORD_TEARDOWN_TIMEOUT_MS) {
                                if (wasUp && !AppSettings.offlineMode.value) runCatching { rpc.close() }
                            }
                            runCatching { rpc.closeRPC() }
                        }
                    }
                    discordRpc = null

                    if (token == null) return@collectLatest
                    discordRpc = DiscordRPC(this@PlaybackService, token)
                    // A presence that only appeared at the next track change
                    // would make turning the switch on look like it had done
                    // nothing for the length of a song.
                    player?.takeIf { it.isPlaying }?.let(::pushDiscordPresence)
                }
        }

        // The card's own contents, plus the playback rate — which is not
        // cosmetic here: the timestamps are wall-clock instants with the rate
        // divided out, so a change to it invalidates a presence already up.
        scope.launch {
            // Explicit <Any, _> for the same reason as [observeScrobbling]:
            // mixed element types, and the reified vararg combine() otherwise
            // infers an intersection type. Compared as a list rather than a
            // joined string so two different settings can't stringify alike.
            combine<Any, List<Any>>(
                AppSettings.discordUseDetails,
                AppSettings.discordStatus,
                AppSettings.discordActivityType,
                AppSettings.discordActivityName,
                AppSettings.discordButton1Text,
                AppSettings.discordButton1Visible,
                AppSettings.discordButton2Text,
                AppSettings.discordButton2Visible,
                AppSettings.playbackSpeed,
            ) { it.toList() }
                .distinctUntilChanged()
                // Dropped so the collector's first emission — which arrives at
                // startup, before anything is playing — isn't treated as a
                // change the user made.
                .drop(1)
                .collect {
                    player?.takeIf { p -> p.isPlaying }?.let(::pushDiscordPresence)
                }
        }

        // A network coming back, which is the other half of surviving a spell in
        // the background: the gateway heals itself, but its retry backoff climbs
        // to a minute, and a listener who walked back into Wi-Fi shouldn't watch
        // a blank profile for that long. Nudging it here collapses the wait.
        //
        // [AppSettings.meteredConnection] is null only while there is no active
        // network, so null -> non-null is exactly "we are online again". A
        // metered/unmetered flip is worth acting on too: the socket does not
        // survive a transport handover, and the old one may not have noticed yet.
        scope.launch {
            AppSettings.meteredConnection
                .drop(1)
                .collect { metered ->
                    if (metered == null) return@collect
                    val rpc = discordRpc ?: return@collect
                    withContext(Dispatchers.IO) { runCatching { rpc.wakeUp() } }
                    // Re-pushed rather than left to the gateway's own replay,
                    // because a handover can strand the socket in a state where
                    // it believes it is still connected: the push is what makes
                    // it prove otherwise.
                    if (discordPresenceUp) {
                        player?.takeIf { p -> p.isPlaying }?.let(::pushDiscordPresence)
                    }
                }
        }
    }

    /**
     * Publishes the track [exoPlayer] is on as the user's Discord presence.
     *
     * A no-op with no connection, which is the ordinary case — most people will
     * never connect an account, and this is called from the middle of every
     * track change.
     */
    private fun pushDiscordPresence(exoPlayer: ExoPlayer) {
        if (AppSettings.offlineMode.value) return
        val rpc = discordRpc ?: return
        val song = exoPlayer.currentMediaItem?.toSong() ?: return
        // Read on the main thread, before the push is handed to IO: by the time
        // a coroutine gets to run, the queue may have moved on, and ExoPlayer's
        // state is only legal to read from the thread it was built on.
        val positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
        val durationMs = exoPlayer.duration.takeIf { it > 0 } ?: 0L
        val speed = exoPlayer.playbackParameters.speed

        discordUpdateJob?.cancel()
        discordPresenceUp = true
        discordUpdateJob = scope.launch(Dispatchers.IO) {
            rpc.updateSong(
                song = song,
                currentPlaybackTimeMillis = positionMs,
                durationMillis = durationMs,
                playbackSpeed = speed,
                useDetails = AppSettings.discordUseDetails.value,
                status = AppSettings.discordStatus.value,
                button1Text = AppSettings.discordButton1Text.value,
                button1Visible = AppSettings.discordButton1Visible.value,
                button2Text = AppSettings.discordButton2Text.value,
                button2Visible = AppSettings.discordButton2Visible.value,
                activityType = AppSettings.discordActivityType.value,
                activityName = AppSettings.discordActivityName.value,
            ).onFailure {
                TrackLog.d("BitChord", "Discord presence update failed")
            }
        }
    }

    /**
     * Takes the presence down but leaves the socket up, so resuming doesn't pay
     * for a reconnect. Discord clears the card on an activity-less presence.
     */
    private fun clearDiscordPresence() {
        val rpc = discordRpc ?: return
        if (!discordPresenceUp) return
        discordPresenceUp = false
        discordUpdateJob?.cancel()
        discordUpdateJob = scope.launch(Dispatchers.IO) {
            runCatching { rpc.close() }
        }
    }

    /**
     * Submits a finished ListenBrainz listen, but only if the service is
     * actually scrobbling — the settings are read at call time so the helper
     * stays a no-op whenever ListenBrainz is switched off.
     */
    private fun submitListenBrainzFinished(song: Song, startMs: Long, durationMs: Long?) {
        val lbEnabled = AppSettings.scrobblingAvailable && AppSettings.listenBrainzEnabled.value
        val lbToken = AppSettings.listenBrainzToken.value
        if (!lbEnabled || lbToken.isBlank()) return
        val endMs = System.currentTimeMillis()
        scope.launch {
            ListenBrainzManager.submitFinished(lbToken, song, startMs, endMs, durationMs, AppSettings.listenBrainzPrimaryArtistOnly.value)
        }
    }

    /** Sends a ListenBrainz "now playing" update for the current track. */
    private fun submitListenBrainzPlayingNow(song: Song, positionMs: Long, durationMs: Long?) {
        val lbEnabled = AppSettings.scrobblingAvailable && AppSettings.listenBrainzEnabled.value
        val lbToken = AppSettings.listenBrainzToken.value
        if (!lbEnabled || lbToken.isBlank()) return
        scope.launch {
            ListenBrainzManager.submitPlayingNow(lbToken, song, positionMs, durationMs, AppSettings.listenBrainzPrimaryArtistOnly.value)
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? =
        mediaSession

    /**
     * Called by Android when the user swipes this app's task away from the
     * recent apps screen.
     *
     * When [AppSettings.stopOnTaskRemoved] is on we stop the player and let the
     * service die naturally; otherwise we leave it running in the background so
     * music continues past the swipe, which is the default Android behaviour for
     * a foreground-service-backed media session.
     */
    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        if (AppSettings.stopOnTaskRemoved.value) {
            if (castPlayback.active) CastController.disconnect(resumeHere = false)
            // Both, or a swipe-away mid-crossfade leaves the outgoing track
            // playing on its own out of a service that is on its way out.
            player?.let(::savePlaybackState)
            eachPlayer { it.stop() }
            stopSelf()
        }
    }


    override fun onDestroy() {
        VolumeHandoff.update(this, false)
        runCatching { unregisterReceiver(volumeNoisyReceiver) }
        runCatching { unregisterReceiver(lockScreenReceiver) }
        // Close the current audible segment before the service scope/player is
        // torn down. This captures a track that crossed the configured history
        // threshold since the last five-second sampler tick.
        if (player?.currentMediaItem?.toSong()?.isHeadphoneBurnIn != true) {
            updateCurrentLocalPlayStats(
                isPlaying = false,
                song = player?.currentMediaItem?.toSong(),
            )
        }
        headphoneBurnInStopJob?.cancel()
        headphoneBurnInStopJob = null
        HeadphoneBurnInRuntime.stop()
        WearBridge.attachStreams(null)
        WearBridge.releaseSpeaker()
        com.music.bitchord.connect.LanConnect.releaseSpeaker()
        externalAudioPopupWindow?.dismiss()
        externalAudioPopupWindow = null
        runCatching { contentResolver.unregisterContentObserver(systemVolumeObserver) }
        audioManager?.unregisterAudioDeviceCallback(outputDeviceCallback)
        abandonAudioFocus()
        player?.let(::savePlaybackState)
        // And to leave the widgets showing a play button. Nothing else reports a
        // swipe-away, so a widget left on the home screen would sit there with a
        // pause glyph on a service that no longer exists.
        publishWidgetState(playing = false)
        QuickPlayTileState.setActive(this, false)
        lyricsTickerJob?.cancel()
        lyricsTickerJob = null
        serviceLyricsJob?.cancel()
        serviceLyricsJob = null
        serviceLyrics = null
        AudioCache.cancel()
        // The YouTube Music history entry for whatever was playing, closed out
        // on the same terms as the ListenBrainz submit below: a swipe-away never
        // fires STATE_ENDED, and the tracker's own scope outlives this service,
        // so the ping still goes out after the service scope is cancelled.
        PlaybackTracker.onPlaybackFinished(
            player?.currentPosition?.div(1000) ?: lastPositionSeconds,
        )
        // Also the last chance to close out the track that was playing — a
        // swipe-away or stop never fires STATE_ENDED, so the session would
        // otherwise end with an un-scrobbled song. This must not ride on the
        // service scope: it is cancelled a few lines down, and the request
        // should still reach ListenBrainz.
        val lastSong = listenBrainzSong
        if (lastSong != null && listenBrainzStartMs > 0L) {
            val lbEnabled =
                AppSettings.scrobblingAvailable && AppSettings.listenBrainzEnabled.value
            val lbToken = AppSettings.listenBrainzToken.value
            if (lbEnabled && lbToken.isNotBlank()) {
                val lastStart = listenBrainzStartMs
                val lastDuration = player?.duration?.takeIf { it > 0 }
                CoroutineScope(Dispatchers.IO).launch {
                    ListenBrainzManager.submitFinished(
                        lbToken, lastSong, lastStart, System.currentTimeMillis(), lastDuration,
                        AppSettings.listenBrainzPrimaryArtistOnly.value,
                    )
                }
            }
        }
        scrobbleManager?.destroy()
        scrobbleManager = null
        // Last chance to get the current track's minutes onto disk: the scope is
        // cancelled a few lines down and the sampler goes with it.
        ListeningRecorder.onStopped()
        // Discord, on the same terms as the ListenBrainz submit above: the
        // service scope is cancelled a few lines down, and a presence left up
        // would advertise a track that stopped when the process did — until
        // Discord noticed the socket had gone, which can take minutes.
        discordRpc?.let { rpc ->
            discordRpc = null
            val wasUp = discordPresenceUp
            discordPresenceUp = false
            CoroutineScope(Dispatchers.IO).launch {
                withTimeoutOrNull(DISCORD_TEARDOWN_TIMEOUT_MS) {
                    if (wasUp) runCatching { rpc.close() }
                }
                runCatching { rpc.closeRPC() }
            }
        }
        CastController.detach(castPlayback)
        castPlayback.release()
        closeLocalCastServers()
        crossfade?.release()
        crossfade = null
        trackAnalyzer.release()
        scope.cancel()
        mediaSession?.release()
        mediaSession = null
        player?.removeListener(playbackListener)
        player?.removeAnalyticsListener(formatListener)
        player?.release()
        player = null
        spare?.release()
        spare = null
        clearBitPerfectMixerPreferences()
        audioEffectManager?.release()
        audioEffectManager = null
        spareAudioEffectManager?.release()
        spareAudioEffectManager = null
        super.onDestroy()
    }

    private fun loadLyricsForCurrentTrack() {
        val currentSong = player?.currentMediaItem?.toSong() ?: run {
            serviceLyrics = null
            stopLyricsTicker()
            return
        }

        val showSyncedLyrics = AppSettings.syncedLyrics.value
        val autoEmbedLyrics = AppSettings.autoEmbedLyrics.value
        if (!showSyncedLyrics && !autoEmbedLyrics) {
            serviceLyrics = null
            stopLyricsTicker()
            return
        }
        if (!showSyncedLyrics) {
            serviceLyrics = null
            stopLyricsTicker()
        }

        val trackDurationMs = (player?.duration ?: 0L).takeIf { it > 0 } ?: 0L

        serviceLyricsJob?.cancel()
        serviceLyricsJob = scope.launch(Dispatchers.IO) {
            val targetUri = currentSong.localUri ?: currentSong.localPath ?: currentSong.videoId.takeIf {
                it.startsWith("content://") || it.startsWith("file://") || it.startsWith("/")
            }
            var lines: List<LyricLine>? = null
            try {
                if (targetUri != null) {
                    lines = EmbeddedLyrics.forUri(
                        this@PlaybackService,
                        targetUri,
                        preferEmbeddedLyrics = AppSettings.preferEmbeddedLocalLyrics.value,
                    )
                }
                if (lines == null) {
                    val found = LyricsRepository.lyrics(
                        videoId = currentSong.videoId,
                        title = currentSong.title,
                        artist = currentSong.artist,
                        durationMs = trackDurationMs,
                        album = currentSong.albumName,
                        sources = AppSettings.lyricsSources.value,
                        order = AppSettings.lyricsSourceOrder.value,
                        prioritizeSyllableSync = AppSettings.prioritizeSyllableSync.value,
                    )
                    lines = found?.lines
                    if (!lines.isNullOrEmpty() && autoEmbedLyrics && (targetUri != null || !currentSong.localPath.isNullOrBlank())) {
                        val lrcText = lines.toLrc()
                        try {
                            LocalLyricsManager.autoEmbedLyrics(this@PlaybackService, currentSong, lrcText)
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (error: Exception) {
                            TrackLog.w("Lyrics", "could not embed fetched lyrics into the local file", error)
                        }
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                TrackLog.w("Lyrics", "playback lyric lookup failed; playback service kept alive")
                lines = null
            }
            withContext(Dispatchers.Main) {
                serviceLyrics = lines.takeIf { showSyncedLyrics }
                if (showSyncedLyrics && player?.isPlaying == true) {
                    updateLyricSubtitle()
                } else if (!showSyncedLyrics) {
                    stopLyricsTicker()
                }
            }
        }
    }

    private fun startLyricsTicker() {
        if (lyricsTickerJob?.isActive == true) return
        lyricsTickerJob = scope.launch(Dispatchers.Main) {
            while (isActive) {
                updateLyricSubtitle()
                delay(500L)
            }
        }
    }

    private fun stopLyricsTicker() {
        lyricsTickerJob?.cancel()
        lyricsTickerJob = null
        updateLyricSubtitle()
    }

    private fun updateLyricSubtitle() {
        val exoPlayer = player ?: return
        val currentSong = exoPlayer.currentMediaItem?.toSong() ?: return
        val lines = serviceLyrics
        val pos = exoPlayer.currentPosition
        val subtitleText = if (lines != null && lines.isNotEmpty() && AppSettings.syncedLyrics.value) {
            val idx = lines.indexOfLast { it.timeMs <= pos }
            val currentLine = lines.getOrNull(idx)
            if (currentLine != null && !currentLine.isGap && currentLine.text.isNotBlank()) {
                "♪ ${currentLine.text}"
            } else {
                currentSong.artist
            }
        } else {
            currentSong.artist
        }

        if (subtitleText != lastPublishedSubtitle) {
            lastPublishedSubtitle = subtitleText
            val metadata = MediaMetadata.Builder()
                .setTitle(currentSong.title)
                .setArtist(currentSong.artist)
                .setSubtitle(subtitleText)
                .setAlbumTitle(currentSong.albumName)
                .setArtworkUri(currentSong.sessionArtworkAt(NOTIFICATION_ART_PX)?.toUri())
                .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
                .setIsPlayable(true)
                .setIsBrowsable(false)
                .build()
            exoPlayer.playlistMetadata = metadata
        }
    }

    /**
     * What the MediaSession, and so every control surface, actually talks to.
     *
     * Two behaviours are grafted onto the player here rather than left to
     * ExoPlayer's defaults:
     *
     * **Back restarts the track.** ExoPlayer already implements
     * restart-then-skip in [Player.seekToPrevious], gated on
     * `maxSeekToPreviousPosition`. External surfaces don't use it:
     * [DefaultMediaNotificationProvider] binds its previous button to
     * `COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM`, which skips unconditionally. So
     * that command is redirected rather than left to behave differently
     * depending on which back button was pressed.
     *
     * **A skip cancels the crossfade.** Blending is for a track running out,
     * not for one being changed: told to move on, the listener wants the song
     * they were on to stop, not to keep playing over the one they asked for.
     * So every skip tells [CrossfadeController] to drop whatever is in flight
     * and then moves the queue plainly.
     *
     * Command availability is deliberately untouched — mutating it through a
     * [ForwardingPlayer] means intercepting listener callbacks too. The one
     * consequence is the first track of a queue, where ExoPlayer withholds
     * `COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM` for want of a previous item: back
     * stays inert on those surfaces, exactly as it already was. In the app it
     * restarts, since that path asks for `COMMAND_SEEK_TO_PREVIOUS`.
     */
    private class SessionPlayer(
        private val localPlayer: ExoPlayer,
        private val getSubtitle: () -> String?,
        private val canStartPlayback: () -> Boolean,
        private val preparePlaybackWithReplayGain: (ExoPlayer) -> Boolean,
        private val beforeStop: () -> Unit,
        private val onExplicitPause: () -> Unit,
        private val cast: RemoteSpeaker,
        private val onCastEnded: () -> Unit,
        private val onBeforeManualNavigation: () -> Unit,
    ) : ForwardingPlayer(localPlayer), CastSink {

        private val listeners = CopyOnWriteArraySet<Player.Listener>()
        private var reportedPlayWhenReady = false
        private var reportedPlaybackState = Player.STATE_IDLE
        private var reportedIsPlaying = false

        init {
            cast.sink = this
        }

        private companion object {
            val CAST_DEVICE: DeviceInfo = DeviceInfo.Builder(DeviceInfo.PLAYBACK_TYPE_REMOTE)
                .setMinVolume(0)
                .setMaxVolume(100)
                .build()
            const val VOLUME_STEP = 0.05f
        }

        override fun addListener(listener: Player.Listener) {
            listeners += listener
            super.addListener(listener)
        }

        override fun removeListener(listener: Player.Listener) {
            listeners -= listener
            super.removeListener(listener)
        }

        override fun getPlayWhenReady() = if (cast.active) cast.playWhenReady else super.getPlayWhenReady()
        override fun isPlaying() = if (cast.active) cast.isPlaying else super.isPlaying()
        override fun getPlaybackState() = if (cast.active) cast.playbackState else super.getPlaybackState()
        override fun getCurrentPosition() = if (cast.active) cast.positionMs else super.getCurrentPosition()
        override fun getContentPosition() = if (cast.active) cast.positionMs else super.getContentPosition()
        override fun getBufferedPosition() = if (cast.active) cast.positionMs else super.getBufferedPosition()
        override fun getContentBufferedPosition() = if (cast.active) cast.positionMs else super.getContentBufferedPosition()

        override fun getDuration(): Long =
            if (cast.active && cast.durationMs != C.TIME_UNSET) cast.durationMs else super.getDuration()

        override fun getContentDuration(): Long =
            if (cast.active && cast.durationMs != C.TIME_UNSET) cast.durationMs else super.getContentDuration()

        override fun getDeviceInfo(): DeviceInfo = if (cast.active) CAST_DEVICE else super.getDeviceInfo()
        override fun getDeviceVolume(): Int = if (cast.active) cast.deviceVolume else super.getDeviceVolume()
        override fun isDeviceMuted(): Boolean = if (cast.active) false else super.isDeviceMuted()

        override fun setDeviceVolume(volume: Int, flags: Int) {
            if (cast.active) cast.setVolume(volume / 100f) else super.setDeviceVolume(volume, flags)
        }

        @Suppress("DEPRECATION")
        override fun setDeviceVolume(volume: Int) {
            if (cast.active) cast.setVolume(volume / 100f) else super.setDeviceVolume(volume)
        }

        override fun increaseDeviceVolume(flags: Int) {
            if (cast.active) nudgeReceiverVolume(VOLUME_STEP) else super.increaseDeviceVolume(flags)
        }

        @Suppress("DEPRECATION")
        override fun increaseDeviceVolume() {
            if (cast.active) nudgeReceiverVolume(VOLUME_STEP) else super.increaseDeviceVolume()
        }

        override fun decreaseDeviceVolume(flags: Int) {
            if (cast.active) nudgeReceiverVolume(-VOLUME_STEP) else super.decreaseDeviceVolume(flags)
        }

        @Suppress("DEPRECATION")
        override fun decreaseDeviceVolume() {
            if (cast.active) nudgeReceiverVolume(-VOLUME_STEP) else super.decreaseDeviceVolume()
        }

        override fun setDeviceMuted(muted: Boolean, flags: Int) {
            if (!cast.active) super.setDeviceMuted(muted, flags)
        }

        @Suppress("DEPRECATION")
        override fun setDeviceMuted(muted: Boolean) {
            if (!cast.active) super.setDeviceMuted(muted)
        }

        private fun nudgeReceiverVolume(delta: Float) =
            cast.setVolume(cast.deviceVolume / 100f + delta)

        override fun play() {
            if (!canStartPlayback()) return
            if (cast.active) {
                cast.play()
            } else {
                prepareOnsenAfterFailure()
                if (preparePlaybackWithReplayGain(localPlayer)) localPlayer.play()
            }
        }

        override fun pause() {
            onExplicitPause()
            if (cast.active) cast.pause() else wrappedPlayer.pause()
        }

        override fun setPlayWhenReady(playWhenReady: Boolean) {
            if (playWhenReady && !canStartPlayback()) return
            if (!playWhenReady) onExplicitPause()
            if (cast.active) {
                if (playWhenReady) cast.play() else cast.pause()
            } else {
                if (playWhenReady) prepareOnsenAfterFailure()
                if (!playWhenReady || preparePlaybackWithReplayGain(localPlayer)) {
                    localPlayer.playWhenReady = playWhenReady
                }
            }
        }

        /** Re-prepare a direct radio or RSS item only after an explicit retry. */
        private fun prepareOnsenAfterFailure() {
            if (wrappedPlayer.playbackState == Player.STATE_IDLE &&
                wrappedPlayer.currentMediaItem?.let { current ->
                    current.mediaId.startsWith("onsen:") || current.toSong().isOnsenAudio || current.toSong().isRssAudio
                } == true
            ) {
                wrappedPlayer.prepare()
            }
        }

        override fun stop() {
            onBeforeManualNavigation()
            onExplicitPause()
            beforeStop()
            if (cast.active) cast.pause()
            wrappedPlayer.stop()
        }

        override fun getMediaMetadata(): MediaMetadata {
            val base = wrappedPlayer.mediaMetadata
            val subtitle = getSubtitle()
            return if (!subtitle.isNullOrBlank()) {
                base.buildUpon().setSubtitle(subtitle).build()
            } else {
                base
            }
        }

        override fun seekTo(mediaItemIndex: Int, positionMs: Long) {
            onBeforeManualNavigation()
            if (cast.active && mediaItemIndex == currentMediaItemIndex) {
                cast.seekTo(positionMs)
                return
            }
            val skipped = skippedByQueueJump(currentMediaItemIndex, mediaItemIndex)
            if (skipped == null) {
                wrappedPlayer.seekTo(mediaItemIndex, positionMs)
                return
            }

            // A direct choice of a later queue row bypasses every item between
            // here and there. Remove those unplayed rows before seeking so they
            // do not masquerade as listening history. The selected item's new
            // index is the first removed slot.
            wrappedPlayer.removeMediaItems(skipped.first, skipped.last + 1)
            wrappedPlayer.seekTo(skipped.first, positionMs)
        }

        override fun seekTo(positionMs: Long) {
            onBeforeManualNavigation()
            if (cast.active) cast.seekTo(positionMs) else super.seekTo(positionMs)
        }

        override fun seekBack() {
            onBeforeManualNavigation()
            if (cast.active) cast.seekTo(cast.positionMs - seekBackIncrement) else super.seekBack()
        }

        override fun seekForward() {
            onBeforeManualNavigation()
            if (cast.active) cast.seekTo(cast.positionMs + seekForwardIncrement) else super.seekForward()
        }

        override fun seekToPrevious() {
            onBeforeManualNavigation()
            if (cast.active) castPrevious() else super.seekToPrevious()
        }

        override fun seekToPreviousMediaItem() {
            onBeforeManualNavigation()
            if (cast.active) castPrevious() else wrappedPlayer.seekToPrevious()
        }

        override fun seekToNextMediaItem() {
            onBeforeManualNavigation()
            wrappedPlayer.seekToNextMediaItem()
        }

        override fun seekToNext() {
            onBeforeManualNavigation()
            wrappedPlayer.seekToNext()
        }

        override fun seekToDefaultPosition() {
            onBeforeManualNavigation()
            if (cast.active) cast.seekTo(0L) else super.seekToDefaultPosition()
        }

        private fun castPrevious() {
            if (cast.positionMs > wrappedPlayer.maxSeekToPreviousPosition || !wrappedPlayer.hasPreviousMediaItem()) {
                cast.seekTo(0L)
            } else {
                wrappedPlayer.seekToPreviousMediaItem()
            }
        }

        override fun onRemotePlaybackChanged() {
            val flags = FlagSet.Builder()
            val playWhenReady = getPlayWhenReady()
            val state = getPlaybackState()
            val playing = isPlaying()
            if (playWhenReady != reportedPlayWhenReady) {
                reportedPlayWhenReady = playWhenReady
                flags.add(Player.EVENT_PLAY_WHEN_READY_CHANGED)
                listeners.forEach {
                    it.onPlayWhenReadyChanged(playWhenReady, Player.PLAY_WHEN_READY_CHANGE_REASON_REMOTE)
                }
            }
            if (state != reportedPlaybackState) {
                reportedPlaybackState = state
                flags.add(Player.EVENT_PLAYBACK_STATE_CHANGED)
                listeners.forEach { it.onPlaybackStateChanged(state) }
            }
            if (playing != reportedIsPlaying) {
                reportedIsPlaying = playing
                flags.add(Player.EVENT_IS_PLAYING_CHANGED)
                listeners.forEach { it.onIsPlayingChanged(playing) }
            }
            flags.add(Player.EVENT_POSITION_DISCONTINUITY)
            val position = Player.PositionInfo(
                null,
                currentMediaItemIndex,
                currentMediaItem,
                null,
                currentPeriodIndex,
                currentPosition,
                contentPosition,
                C.INDEX_UNSET,
                C.INDEX_UNSET,
            )
            listeners.forEach {
                it.onPositionDiscontinuity(position, position, Player.DISCONTINUITY_REASON_INTERNAL)
            }
            val events = Player.Events(flags.build())
            listeners.forEach { it.onEvents(this, events) }
        }

        override fun onRemoteRouteChanged() {
            if (!CastController.state.value.casting) onCastEnded()
            val info = deviceInfo
            listeners.forEach { it.onDeviceInfoChanged(info) }
            listeners.forEach {
                it.onEvents(this, Player.Events(FlagSet.Builder().add(Player.EVENT_DEVICE_INFO_CHANGED).build()))
            }
            onRemoteVolumeChanged()
        }

        override fun onRemoteVolumeChanged() {
            val volume = deviceVolume
            val muted = isDeviceMuted
            listeners.forEach { it.onDeviceVolumeChanged(volume, muted) }
            listeners.forEach {
                it.onEvents(this, Player.Events(FlagSet.Builder().add(Player.EVENT_DEVICE_VOLUME_CHANGED).build()))
            }
        }
    }

    /**
     * Handles browsing and content resolution for Android Auto and other MediaBrowser clients.
     */
    private inner class MediaLibraryCallback : MediaLibrarySession.Callback {

        override fun onMediaButtonEvent(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            intent: Intent,
        ): Boolean {
            val keyEvent = intent.getParcelableExtra<android.view.KeyEvent>(Intent.EXTRA_KEY_EVENT)
                ?: return super.onMediaButtonEvent(session, controller, intent)
            val isSingleButton = keyEvent.keyCode in setOf(
                android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
                android.view.KeyEvent.KEYCODE_MEDIA_PLAY,
                android.view.KeyEvent.KEYCODE_MEDIA_PAUSE,
                android.view.KeyEvent.KEYCODE_HEADSETHOOK,
            )
            val mapping = AppSettings.bluetoothButtonAction.value
            if (!isSingleButton || mapping == BluetoothButtonAction.PLAY_PAUSE) {
                return super.onMediaButtonEvent(session, controller, intent)
            }
            if (keyEvent.action != android.view.KeyEvent.ACTION_DOWN) return true
            if (keyEvent.repeatCount > 0) return true

            // A media-button mapping can be configured to turn the current
            // track into a favorite. Treat that as an app-specific mutation,
            // just like ACTION_TOGGLE_FAVORITE: arbitrary Bluetooth/Wear
            // controllers must not gain a library-write capability merely by
            // sending a standard media key event.
            if (mapping == BluetoothButtonAction.TOGGLE_FAVORITE && !controller.isTrusted) {
                return true
            }

            when (mapping) {
                BluetoothButtonAction.PLAY_PAUSE -> Unit
                BluetoothButtonAction.NEXT_TRACK -> session.player.seekToNextMediaItem()
                BluetoothButtonAction.PREVIOUS_TRACK -> session.player.seekToPrevious()
                BluetoothButtonAction.TOGGLE_SHUFFLE -> toggleShuffleFromNotification()
                BluetoothButtonAction.TOGGLE_FAVORITE -> session.player.currentMediaItem?.mediaId
                    ?.let(::toggleFavoriteFromNotification)
            }
            return true
        }

        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): MediaSession.ConnectionResult {
            // Bluetooth accessories and Wear/media surfaces are often reported
            // as untrusted controllers. They may use transport, but favorites
            // and every other app-specific command stay behind the trusted
            // controller boundary so an arbitrary media client cannot mutate
            // the user's library.
            val sessionCommandsBuilder = if (controller.isTrusted) {
                MediaSession.ConnectionResult.DEFAULT_SESSION_AND_LIBRARY_COMMANDS.buildUpon()
            } else {
                SessionCommands.Builder()
            }
            // Standard transport/browser commands remain available to Android
            // media clients. App-specific commands can alter queue, favorites,
            // radio and external-preview state, so expose them only to trusted
            // controllers (the app/system media UI and allowlisted clients).
            if (controller.isTrusted) {
                sessionCommandsBuilder
                    .add(favoriteCommand)
                    .add(autoplayCommand)
                    .add(shuffleCommand)
                    .add(mediaPlaylistsCommand)
                    .add(mediaLyricsCommand)
                    .add(mediaQueueCommand)
                    .add(beginRadioQueueCommand)
                    .add(commitRadioQueueCommand)
                    .add(upgradeQualityCommand)
                    .add(reorderQueueCommand)
                    .add(externalPreviewCommand)
                    .add(startHeadphoneBurnInCommand)
                    .add(stopHeadphoneBurnInCommand)
            }
            val sessionCommands = sessionCommandsBuilder.build()
            val playerCommands = if (controller.isTrusted) {
                MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS
            } else {
                Player.Commands.Builder()
                    .add(Player.COMMAND_PLAY_PAUSE)
                    // Some controllers (including several Bluetooth and Wear
                    // clients) invoke seekToNext(), while others invoke the
                    // media-item variant. Expose both transport entry points.
                    .add(Player.COMMAND_SEEK_TO_NEXT)
                    .add(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
                    .add(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
                    .add(Player.COMMAND_SEEK_TO_PREVIOUS)
                    .add(Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM)
                    .add(Player.COMMAND_GET_CURRENT_MEDIA_ITEM)
                    .build()
            }
            return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                .setAvailablePlayerCommands(playerCommands)
                .setAvailableSessionCommands(sessionCommands)
                .build()
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle,
        ): ListenableFuture<SessionResult> {
            // Custom commands mutate playback or library state. Transport
            // commands are separately exposed through Player.Commands, but no
            // untrusted controller may invoke an app-specific command directly
            // (including favorite) by bypassing the advertised command list.
            if (!controller.isTrusted) {
                return Futures.immediateFuture(SessionResult(SessionError.ERROR_PERMISSION_DENIED))
            }
            when (customCommand.customAction) {
                ACTION_TOGGLE_AUTOPLAY -> toggleAutoplayFromNotification()
                ACTION_TOGGLE_SHUFFLE -> toggleShuffleFromNotification()
                ACTION_OPEN_MEDIA_PLAYLISTS -> openMediaControlDestination(MediaControlDestination.PLAYLISTS)
                ACTION_OPEN_MEDIA_LYRICS -> openMediaControlDestination(MediaControlDestination.LYRICS)
                ACTION_OPEN_MEDIA_QUEUE -> openMediaControlDestination(MediaControlDestination.QUEUE)
                ACTION_BEGIN_RADIO_QUEUE -> beginRadioQueue()
                ACTION_COMMIT_RADIO_QUEUE -> player?.let(::saveQueueSnapshotImmediately)
                ACTION_UPGRADE_QUALITY -> upgradeQualityNow()
                ACTION_REORDER_QUEUE -> player?.let { QueueShuffle.reorderFromCommand(it, args) }
                ACTION_PLAY_EXTERNAL_PREVIEW -> {
                    val uri = args.getString(EXTRA_EXTERNAL_PREVIEW_URI)
                        ?.takeIf(String::isNotBlank)
                        ?: return Futures.immediateFuture(SessionResult(SessionError.ERROR_NOT_SUPPORTED))
                    startExternalAudioPreview(uri, args.getBoolean(EXTRA_EXTERNAL_PREVIEW_IS_VIDEO, false))
                }
                ACTION_START_HEADPHONE_BURN_IN -> {
                    if (!AppSettings.headphoneBurnInEnabled.value) {
                        return Futures.immediateFuture(SessionResult(SessionError.ERROR_PERMISSION_DENIED))
                    }
                    val durationMinutes = args.getInt(EXTRA_HEADPHONE_BURN_IN_DURATION_MINUTES, 60)
                        .coerceIn(5, AppSettings.MAX_HEADPHONE_BURN_IN_DURATION_MINUTES)
                    val source = runCatching {
                        HeadphoneBurnInSource.valueOf(
                            args.getString(EXTRA_HEADPHONE_BURN_IN_SOURCE).orEmpty(),
                        )
                    }.getOrNull() ?: return Futures.immediateFuture(
                        SessionResult(SessionError.ERROR_NOT_SUPPORTED),
                    )
                    val musicUri = args.getString(EXTRA_HEADPHONE_BURN_IN_MUSIC_URI)
                    if (source == HeadphoneBurnInSource.MUSIC &&
                        (musicUri.isNullOrBlank() || musicUri.length > 8_192 ||
                            runCatching { Uri.parse(musicUri).scheme != "content" }.getOrDefault(true))
                    ) {
                        return Futures.immediateFuture(SessionResult(SessionError.ERROR_NOT_SUPPORTED))
                    }
                    startHeadphoneBurnIn(source, durationMinutes, musicUri)
                }
                ACTION_STOP_HEADPHONE_BURN_IN -> stopHeadphoneBurnIn()
                ACTION_TOGGLE_FAVORITE -> session.player.currentMediaItem?.mediaId?.let {
                    toggleFavoriteFromNotification(it)
                }
                else -> return Futures.immediateFuture(
                    SessionResult(SessionError.ERROR_NOT_SUPPORTED),
                )
            }
            // The actual YouTube rating is asynchronous. The command itself has been accepted;
            // the notification is refreshed when the network write completes.
            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
        }

        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<MediaItem>> {
            // Keep the boundary check here as well as in onConnect: library
            // callbacks must never disclose data if a future Media3 path or
            // OEM browser reaches them without the expected connection flow.
            if (!browser.isTrusted) {
                return Futures.immediateFuture(
                    LibraryResult.ofError(LibraryResult.RESULT_ERROR_PERMISSION_DENIED, params),
                )
            }
            val isRecent = params?.isRecent == true ||
                params?.extras?.getBoolean("android.service.media.extra.RECENT") == true ||
                params?.extras?.getBoolean("androidx.media.MediaBrowserCompat.EXTRA_RECENT") == true

            val rootId = if (isRecent) MEDIA_RECENTS_ID else MEDIA_ROOT_ID
            val rootExtras = Bundle().apply {
                putBoolean(EXTRA_CONTENT_STYLE_SUPPORTED, true)
                putBoolean(EXTRA_CONTENT_STYLE_SUPPORTED_AX, true)
                putInt(EXTRA_CONTENT_STYLE_BROWSABLE_HINT, CONTENT_STYLE_GRID_ITEM_HINT_VALUE)
                putInt(EXTRA_CONTENT_STYLE_PLAYABLE_HINT, CONTENT_STYLE_GRID_ITEM_HINT_VALUE)
                putInt(EXTRA_CONTENT_STYLE_BROWSABLE_HINT_AX, CONTENT_STYLE_GRID_ITEM_HINT_VALUE)
                putInt(EXTRA_CONTENT_STYLE_PLAYABLE_HINT_AX, CONTENT_STYLE_GRID_ITEM_HINT_VALUE)
                putInt(EXTRA_CONTENT_STYLE_BROWSABLE_HINT_LEGACY, CONTENT_STYLE_GRID_ITEM_HINT_VALUE)
                putInt(EXTRA_CONTENT_STYLE_PLAYABLE_HINT_LEGACY, CONTENT_STYLE_GRID_ITEM_HINT_VALUE)
                putInt("android.media.extras.CONTENT_STYLE_BROWSABLE_HINT", CONTENT_STYLE_GRID_ITEM_HINT_VALUE)
                putInt("android.media.extras.CONTENT_STYLE_PLAYABLE_HINT", CONTENT_STYLE_GRID_ITEM_HINT_VALUE)
                putInt("android.media.browse.CONTENT_STYLE_BROWSABLE_HINT", CONTENT_STYLE_GRID_ITEM_HINT_VALUE)
                putInt("android.media.browse.CONTENT_STYLE_PLAYABLE_HINT", CONTENT_STYLE_GRID_ITEM_HINT_VALUE)
            }
            val rootItem = MediaItem.Builder()
                .setMediaId(rootId)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(getString(R.string.app_name))
                        .setIsBrowsable(true)
                        .setIsPlayable(false)
                        .setFolderType(MediaMetadata.FOLDER_TYPE_MIXED)
                        .setExtras(rootExtras)
                        .build(),
                )
                .build()
            val rootParams = LibraryParams.Builder()
                .setExtras(rootExtras)
                .build()
            scope.launch(Dispatchers.IO) {
                try {
                    cachedHomeFeed()
                } catch (_: Exception) {}
            }

            return Futures.immediateFuture(LibraryResult.ofItem(rootItem, rootParams))
        }

        override fun onGetChildren(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> = scope.future(Dispatchers.IO) {
            if (!browser.isTrusted) {
                return@future LibraryResult.ofError(LibraryResult.RESULT_ERROR_PERMISSION_DENIED, params)
            }
            if (parentId.length > MAX_EXTERNAL_MEDIA_ID_LENGTH + 16 || page < 0 || pageSize <= 0 ||
                (parentId.startsWith("playlist:") && !isSafeExternalMediaId(parentId.removePrefix("playlist:"))) ||
                (parentId.startsWith("browse:") && !isSafeExternalMediaId(parentId.removePrefix("browse:")))
            ) {
                return@future LibraryResult.ofError(LibraryResult.RESULT_ERROR_BAD_VALUE, params)
            }
            val isGridFolder = parentId == MEDIA_RECENTS_ID || parentId == MEDIA_QUICK_PICKS_ID
            val items: List<MediaItem> = when (parentId) {
                MEDIA_ROOT_ID -> listOf(
                    createFolderItem(MEDIA_RECENTS_ID, "Recents", folderType = MediaMetadata.FOLDER_TYPE_ALBUMS, isGrid = true),
                    createFolderItem(MEDIA_QUICK_PICKS_ID, "Quick Picks", folderType = MediaMetadata.FOLDER_TYPE_ALBUMS, isGrid = true),
                    createFolderItem(MEDIA_PLAYLISTS_ID, "Playlists", folderType = MediaMetadata.FOLDER_TYPE_PLAYLISTS),
                    createFolderItem(MEDIA_MORE_ID, "More", folderType = MediaMetadata.FOLDER_TYPE_MIXED),
                )
                MEDIA_MORE_ID -> listOf(
                    createFolderItem(MEDIA_LIKED_ID, "Liked Music", folderType = MediaMetadata.FOLDER_TYPE_PLAYLISTS),
                    createFolderItem(MEDIA_DOWNLOADS_ID, "Downloads", folderType = MediaMetadata.FOLDER_TYPE_MIXED),
                    createFolderItem(MEDIA_LOCAL_MUSIC_ID, "Local Music", folderType = MediaMetadata.FOLDER_TYPE_MIXED),
                )
                MEDIA_RECENTS_ID -> {
                    val songs = cachedRecentsSongs()
                    val resultItems = if (songs.isNotEmpty()) {
                        songs.map { it.toMediaItem().withGridStyle() }
                    } else if (com.music.bitchord.data.innertube.Innertube.cookie == null) {
                        listOf(createLoginPromptItem().withGridStyle())
                    } else {
                        emptyList()
                    }
                    resultItems
                }
                MEDIA_QUICK_PICKS_ID -> {
                    val songs = cachedQuickPicksSongs()
                    val resultItems = if (songs.isNotEmpty()) {
                        songs.map { it.toMediaItem().withGridStyle() }
                    } else {
                        val home = cachedHomeFeed()
                        val qpItems = home?.shelves?.flatMap { it.items }?.mapNotNull { it.toMediaItemOrNull() }
                        if (!qpItems.isNullOrEmpty()) {
                            qpItems.map { it.withGridStyle() }
                        } else if (com.music.bitchord.data.innertube.Innertube.cookie == null) {
                            listOf(createLoginPromptItem().withGridStyle())
                        } else {
                            emptyList()
                        }
                    }
                    resultItems
                }
                MEDIA_LIKED_ID -> {
                    if (com.music.bitchord.data.innertube.Innertube.cookie == null) {
                        listOf(createLoginPromptItem())
                    } else {
                        val songs = cachedLikedSongs()
                        if (songs.isNotEmpty()) {
                            songs.map { it.toMediaItem() }
                        } else {
                            listOf(createLoginPromptItem())
                        }
                    }
                }
                MEDIA_DOWNLOADS_ID -> {
                    val downloaded = Downloads.getDownloadedSongs(this@PlaybackService)
                    downloaded.forEach { songCache[it.videoId] = it }
                    downloaded.map { it.toMediaItem() }
                }
                MEDIA_PLAYLISTS_ID -> {
                    val playlists = try {
                        withTimeoutOrNull(3000L) {
                            YtMusicRepository.libraryPlaylists().getOrNull()
                                ?: YtMusicRepository.userPlaylists().getOrNull()?.map {
                                    ShelfItem(
                                        title = it.title,
                                        subtitle = it.subtitle,
                                        thumbnailUrl = it.thumbnailUrl,
                                        videoId = null,
                                        browseId = "VL${it.playlistId}",
                                    )
                                }
                        } ?: emptyList()
                    } catch (_: Exception) {
                        emptyList()
                    }
                    playlists.map { playlist ->
                        val browseId = playlist.browseId ?: "VL${playlist.videoId}"
                        val mediaId = if (browseId.startsWith("VL")) "playlist:${browseId.removePrefix("VL")}" else "browse:$browseId"
                        MediaItem.Builder()
                            .setMediaId(mediaId)
                            .setMediaMetadata(
                                MediaMetadata.Builder()
                                    .setTitle(playlist.title)
                                    .setSubtitle(playlist.subtitle)
                                    .setArtworkUri(playlist.thumbnailUrl?.artworkAt(NOTIFICATION_ART_PX)?.let { Uri.parse(it) })
                                    .setIsBrowsable(true)
                                    .setIsPlayable(true)
                                    .setFolderType(MediaMetadata.FOLDER_TYPE_PLAYLISTS)
                                    .build(),
                            )
                            .build()
                    }
                }
                MEDIA_LOCAL_MUSIC_ID -> {
                    val local = LocalMediaRepository.getLocalMusic(this@PlaybackService)
                    local.forEach { songCache[it.videoId] = it }
                    local.map { it.toMediaItem() }
                }
                else -> {
                    when {
                        parentId.startsWith("playlist:") -> {
                            val playlistId = parentId.removePrefix("playlist:")
                            val songs = try {
                                withTimeoutOrNull(2500L) {
                                    YtMusicRepository.browseSongs("VL$playlistId").getOrNull()?.songs
                                        ?: YtMusicRepository.browseSongs(playlistId).getOrNull()?.songs
                                } ?: emptyList()
                            } catch (_: Exception) {
                                emptyList()
                            }
                            songs.forEach { songCache[it.videoId] = it }
                            songs.map { it.toMediaItem() }
                        }
                        parentId.startsWith("browse:") -> {
                            val browseId = parentId.removePrefix("browse:")
                            val songs = try {
                                withTimeoutOrNull(2500L) {
                                    YtMusicRepository.browseSongs(browseId).getOrNull()?.songs
                                } ?: emptyList()
                            } catch (_: Exception) {
                                emptyList()
                            }
                            songs.forEach { songCache[it.videoId] = it }
                            songs.map { it.toMediaItem() }
                        }
                        else -> {
                            val cachedSong = songCache[parentId]
                            if (cachedSong != null) {
                                listOf(cachedSong.toMediaItem())
                            } else {
                                emptyList()
                            }
                        }
                    }
                }
            }
            val returnParams = if (isGridFolder) {
                LibraryParams.Builder().setExtras(Bundle().apply {
                    putInt(EXTRA_CONTENT_STYLE_BROWSABLE_HINT, CONTENT_STYLE_GRID_ITEM_HINT_VALUE)
                    putInt(EXTRA_CONTENT_STYLE_PLAYABLE_HINT, CONTENT_STYLE_GRID_ITEM_HINT_VALUE)
                    putInt(EXTRA_CONTENT_STYLE_BROWSABLE_HINT_AX, CONTENT_STYLE_GRID_ITEM_HINT_VALUE)
                    putInt(EXTRA_CONTENT_STYLE_PLAYABLE_HINT_AX, CONTENT_STYLE_GRID_ITEM_HINT_VALUE)
                    putInt(EXTRA_CONTENT_STYLE_BROWSABLE_HINT_LEGACY, CONTENT_STYLE_GRID_ITEM_HINT_VALUE)
                    putInt(EXTRA_CONTENT_STYLE_PLAYABLE_HINT_LEGACY, CONTENT_STYLE_GRID_ITEM_HINT_VALUE)
                    putInt("android.media.extras.CONTENT_STYLE_BROWSABLE_HINT", CONTENT_STYLE_GRID_ITEM_HINT_VALUE)
                    putInt("android.media.extras.CONTENT_STYLE_PLAYABLE_HINT", CONTENT_STYLE_GRID_ITEM_HINT_VALUE)
                    putInt("android.media.browse.CONTENT_STYLE_BROWSABLE_HINT", CONTENT_STYLE_GRID_ITEM_HINT_VALUE)
                    putInt("android.media.browse.CONTENT_STYLE_PLAYABLE_HINT", CONTENT_STYLE_GRID_ITEM_HINT_VALUE)
                    putBoolean(EXTRA_CONTENT_STYLE_SUPPORTED, true)
                    putBoolean(EXTRA_CONTENT_STYLE_SUPPORTED_AX, true)
                }).build()
            } else {
                params
            }
            LibraryResult.ofItemList(ImmutableList.copyOf(items), returnParams)
        }

        override fun onGetItem(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            mediaId: String,
        ): ListenableFuture<LibraryResult<MediaItem>> = scope.future(Dispatchers.IO) {
            if (!browser.isTrusted) {
                return@future LibraryResult.ofError(LibraryResult.RESULT_ERROR_PERMISSION_DENIED)
            }
            if (mediaId.length > MAX_EXTERNAL_MEDIA_ID_LENGTH + 16 ||
                (mediaId.startsWith("playlist:") && !isSafeExternalMediaId(mediaId.removePrefix("playlist:"))) ||
                (mediaId.startsWith("browse:") && !isSafeExternalMediaId(mediaId.removePrefix("browse:")))
            ) {
                return@future LibraryResult.ofError(LibraryResult.RESULT_ERROR_BAD_VALUE)
            }
            val item = when (mediaId) {
                MEDIA_ROOT_ID -> MediaItem.Builder()
                    .setMediaId(MEDIA_ROOT_ID)
                    .setMediaMetadata(
                        MediaMetadata.Builder()
                            .setTitle(getString(R.string.app_name))
                            .setIsBrowsable(true)
                            .setIsPlayable(false)
                            .setFolderType(MediaMetadata.FOLDER_TYPE_MIXED)
                            .build(),
                    ).build()
                MEDIA_RECENTS_ID -> createFolderItem(MEDIA_RECENTS_ID, "Recents", folderType = MediaMetadata.FOLDER_TYPE_ALBUMS, isGrid = true)
                MEDIA_QUICK_PICKS_ID -> createFolderItem(MEDIA_QUICK_PICKS_ID, "Quick Picks", folderType = MediaMetadata.FOLDER_TYPE_ALBUMS, isGrid = true)
                MEDIA_PLAYLISTS_ID -> createFolderItem(MEDIA_PLAYLISTS_ID, "Playlists", folderType = MediaMetadata.FOLDER_TYPE_PLAYLISTS)
                MEDIA_MORE_ID -> createFolderItem(MEDIA_MORE_ID, "More", folderType = MediaMetadata.FOLDER_TYPE_MIXED)
                MEDIA_LIKED_ID -> createFolderItem(MEDIA_LIKED_ID, "Liked Music", folderType = MediaMetadata.FOLDER_TYPE_PLAYLISTS)
                MEDIA_DOWNLOADS_ID -> createFolderItem(MEDIA_DOWNLOADS_ID, "Downloads")
                MEDIA_LOCAL_MUSIC_ID -> createFolderItem(MEDIA_LOCAL_MUSIC_ID, "Local Music")
                "msg:login_required" -> createLoginPromptItem()
                else -> {
                    if (mediaId.startsWith("msg:")) {
                        createLoginPromptItem()
                    } else {
                        val cached = songCache[mediaId]
                        if (cached != null) {
                            cached.toMediaItem()
                        } else if (mediaId.startsWith("playlist:") || mediaId.startsWith("browse:")) {
                            MediaItem.Builder()
                                .setMediaId(mediaId)
                                .setMediaMetadata(
                                    MediaMetadata.Builder()
                                        .setTitle("Playlist")
                                        .setIsBrowsable(true)
                                        .setIsPlayable(true)
                                        .setFolderType(MediaMetadata.FOLDER_TYPE_PLAYLISTS)
                                        .build(),
                                ).build()
                        } else {
                            Song(videoId = mediaId, title = "Track", artist = "Artist", thumbnailUrl = null).toMediaItem()
                        }
                    }
                }
            }
            LibraryResult.ofItem(item, null)
        }

        override fun onPlaybackResumption(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> = scope.future(Dispatchers.IO) {
            if (!controller.isTrusted) {
                return@future MediaSession.MediaItemsWithStartPosition(ImmutableList.of(), 0, 0L)
            }
            // 1. If player currently holds items in its queue, resume from it
            val activePlayer = player
            if (activePlayer != null && activePlayer.mediaItemCount > 0) {
                val currentItems = (0 until activePlayer.mediaItemCount).map { activePlayer.getMediaItemAt(it) }
                val startIndex = activePlayer.currentMediaItemIndex.coerceIn(0, currentItems.size - 1)
                val startPositionMs = activePlayer.currentPosition.coerceAtLeast(0L)
                return@future MediaSession.MediaItemsWithStartPosition(
                    ImmutableList.copyOf(currentItems),
                    startIndex,
                    startPositionMs,
                )
            }

            // 2. Fallback to local downloaded songs (offline-ready)
            val downloaded = Downloads.getDownloadedSongs(this@PlaybackService)
            if (downloaded.isNotEmpty()) {
                val items = downloaded.map { it.toMediaItem() }
                return@future MediaSession.MediaItemsWithStartPosition(
                    ImmutableList.copyOf(items),
                    0,
                    0L,
                )
            }

            // 3. Fallback to device local music
            val localSongs = LocalMediaRepository.getLocalMusic(this@PlaybackService)
            if (localSongs.isNotEmpty()) {
                val items = localSongs.map { it.toMediaItem() }
                return@future MediaSession.MediaItemsWithStartPosition(
                    ImmutableList.copyOf(items),
                    0,
                    0L,
                )
            }

            // 5. Fallback to Quick Picks / Home shelves
            val fallbackSongs = try {
                withTimeoutOrNull(2500L) {
                    val home = YtMusicRepository.home().getOrNull()
                    home?.shelves?.flatMap { shelf ->
                        shelf.items.mapNotNull { it.toMediaItemOrNull() }
                    }?.distinctBy { it.mediaId }
                } ?: emptyList()
            } catch (_: Exception) {
                emptyList()
            }

            if (fallbackSongs.isNotEmpty()) {
                return@future MediaSession.MediaItemsWithStartPosition(
                    ImmutableList.copyOf(fallbackSongs),
                    0,
                    0L,
                )
            }

            // Return empty instead of throwing an unhandled exception to prevent crash
            MediaSession.MediaItemsWithStartPosition(
                ImmutableList.of(),
                0,
                0L,
            )
        }

        override fun onSearch(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<Void>> {
            if (!browser.isTrusted) {
                return Futures.immediateFuture(
                    LibraryResult.ofError(LibraryResult.RESULT_ERROR_PERMISSION_DENIED, params),
                )
            }
            if (query.length > MAX_EXTERNAL_SEARCH_QUERY_LENGTH) {
                return Futures.immediateFuture(
                    LibraryResult.ofError(LibraryResult.RESULT_ERROR_BAD_VALUE, params),
                )
            }
            return scope.future(Dispatchers.IO) {
                val results = try {
                    withTimeoutOrNull(3000L) {
                        YtMusicRepository.search(query, SearchFilter.SONGS).getOrNull()
                    } ?: emptyList()
                } catch (_: Exception) {
                    emptyList()
                }
                val songs = results.mapNotNull { if (it is SearchResult.Track) it.song else null }
                searchResults[query] = songs
                songs.forEach { songCache[it.videoId] = it }
                session.notifySearchResultChanged(browser, query, songs.size, params)
                LibraryResult.ofVoid(params)
            }
        }

        override fun onGetSearchResult(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> = scope.future(Dispatchers.IO) {
            if (!browser.isTrusted) {
                return@future LibraryResult.ofError(LibraryResult.RESULT_ERROR_PERMISSION_DENIED, params)
            }
            if (query.length > MAX_EXTERNAL_SEARCH_QUERY_LENGTH || page < 0 || pageSize <= 0) {
                return@future LibraryResult.ofError(LibraryResult.RESULT_ERROR_BAD_VALUE, params)
            }
            val songs = searchResults[query] ?: try {
                withTimeoutOrNull(3000L) {
                    YtMusicRepository.search(query, SearchFilter.SONGS).getOrNull()
                        ?.mapNotNull { if (it is SearchResult.Track) it.song else null }
                } ?: emptyList()
            } catch (_: Exception) {
                emptyList()
            }
            songs.forEach { songCache[it.videoId] = it }
            val boundedPageSize = pageSize.coerceAtMost(MAX_EXTERNAL_SEARCH_PAGE_SIZE)
            val fromLong = page.toLong() * boundedPageSize.toLong()
            if (fromLong >= songs.size) return@future LibraryResult.ofItemList(ImmutableList.of(), params)
            val fromIndex = fromLong.toInt()
            val toIndex = (fromLong + boundedPageSize).coerceAtMost(songs.size.toLong()).toInt()
            val paged = songs.subList(fromIndex, toIndex)
            val items = paged.map { it.toMediaItem() }
            LibraryResult.ofItemList(ImmutableList.copyOf(items), params)
        }

        override fun onSetMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: List<MediaItem>,
            startIndex: Int,
            startPositionMs: Long,
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> = scope.future(Dispatchers.IO) {
            if (!controller.isTrusted) throw SecurityException("Untrusted media controller")
            val resolved = resolveMediaItems(mediaItems, controller.isTrusted)
            val validIndex = startIndex.coerceIn(0, (resolved.size - 1).coerceAtLeast(0))
            MediaSession.MediaItemsWithStartPosition(
                ImmutableList.copyOf(resolved),
                validIndex,
                startPositionMs.coerceAtLeast(0L),
            )
        }

        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: List<MediaItem>,
        ): ListenableFuture<List<MediaItem>> = scope.future(Dispatchers.IO) {
            if (!controller.isTrusted) throw SecurityException("Untrusted media controller")
            resolveMediaItems(mediaItems, controller.isTrusted)
        }

        private suspend fun resolveMediaItems(
            mediaItems: List<MediaItem>,
            trustedController: Boolean,
        ): List<MediaItem> {
            if (!trustedController && mediaItems.size > MAX_EXTERNAL_MEDIA_ITEMS) {
                throw SecurityException("Too many media items")
            }
            val resolved = mutableListOf<MediaItem>()
            for (item in mediaItems) {
                val id = item.mediaId
                val searchQuery = item.requestMetadata.searchQuery
                when {
                    !searchQuery.isNullOrBlank() -> {
                        val query = searchQuery.trim()
                        if (query.length > MAX_EXTERNAL_SEARCH_QUERY_LENGTH) {
                            throw SecurityException("Search query is too long")
                        }
                        val cached = searchResults[query]
                        val songs = if (!cached.isNullOrEmpty()) {
                            cached
                        } else {
                            try {
                                withTimeoutOrNull(3000L) {
                                    YtMusicRepository.search(query, SearchFilter.SONGS).getOrNull()
                                        ?.mapNotNull { if (it is SearchResult.Track) it.song else null }
                                } ?: emptyList()
                            } catch (_: Exception) {
                                emptyList()
                            }
                        }
                        songs.forEach { songCache[it.videoId] = it }
                        if (songs.isNotEmpty()) {
                            resolved.addAll(songs.map { it.toMediaItem() })
                        }
                    }
                    id.startsWith("playlist:") -> {
                        val playlistId = id.removePrefix("playlist:")
                        if (!trustedController && !isSafeExternalMediaId(playlistId)) {
                            throw SecurityException("Invalid playlist identifier")
                        }
                        val songs = try {
                            withTimeoutOrNull(3000L) {
                                YtMusicRepository.browseSongs("VL$playlistId").getOrNull()?.songs
                                    ?: YtMusicRepository.browseSongs(playlistId).getOrNull()?.songs
                            } ?: emptyList()
                        } catch (_: Exception) {
                            emptyList()
                        }
                        songs.forEach { songCache[it.videoId] = it }
                        resolved.addAll(songs.map { it.toMediaItem() })
                    }
                    id.startsWith("browse:") -> {
                        val browseId = id.removePrefix("browse:")
                        if (!trustedController && !isSafeExternalMediaId(browseId)) {
                            throw SecurityException("Invalid browse identifier")
                        }
                        val songs = try {
                            withTimeoutOrNull(3000L) {
                                YtMusicRepository.browseSongs(browseId).getOrNull()?.songs
                            } ?: emptyList()
                        } catch (_: Exception) {
                            emptyList()
                        }
                        songs.forEach { songCache[it.videoId] = it }
                        resolved.addAll(songs.map { it.toMediaItem() })
                    }
                    id == MEDIA_ROOT_ID || id == MEDIA_RECENTS_ID -> {
                        val songs = cachedRecentsSongs()
                        resolved.addAll(songs.map { it.toMediaItem() })
                    }
                    id == MEDIA_QUICK_PICKS_ID -> {
                        val songs = cachedQuickPicksSongs()
                        resolved.addAll(songs.map { it.toMediaItem() })
                    }
                    id == MEDIA_LIKED_ID -> {
                        val songs = cachedLikedSongs()
                        if (songs.isNotEmpty()) {
                            resolved.addAll(songs.map { it.toMediaItem() })
                        }
                    }
                    id == MEDIA_DOWNLOADS_ID -> {
                        val downloaded = Downloads.getDownloadedSongs(this@PlaybackService)
                        downloaded.forEach { songCache[it.videoId] = it }
                        resolved.addAll(downloaded.map { it.toMediaItem() })
                    }
                    id == MEDIA_PLAYLISTS_ID -> {
                        val songs = try {
                            withTimeoutOrNull(2500L) {
                                val playlists = YtMusicRepository.userPlaylists().getOrNull() ?: emptyList()
                                val first = playlists.firstOrNull()
                                if (first != null) {
                                    YtMusicRepository.browseSongs("VL${first.playlistId}").getOrNull()?.songs
                                        ?: YtMusicRepository.browseSongs(first.playlistId).getOrNull()?.songs
                                } else null
                            } ?: emptyList()
                        } catch (_: Exception) {
                            emptyList()
                        }
                        songs.forEach { songCache[it.videoId] = it }
                        resolved.addAll(songs.map { it.toMediaItem() })
                    }
                    id == MEDIA_LOCAL_MUSIC_ID -> {
                        val local = LocalMediaRepository.getLocalMusic(this@PlaybackService)
                        local.forEach { songCache[it.videoId] = it }
                        resolved.addAll(local.map { it.toMediaItem() })
                    }
                    songCache.containsKey(id) -> {
                        resolved.add(songCache[id]!!.toMediaItem())
                    }
                    item.localConfiguration != null -> {
                        if (!trustedController) {
                            // Our own catalogue items can round-trip through a
                            // controller after its cache entry was evicted.
                            // Rebuild only the internal YouTube URI shape; do
                            // not open arbitrary file/content/network URIs with
                            // the service's privileges.
                            val uri = item.localConfiguration!!.uri
                            val videoId = uri.getQueryParameter("v")
                            if (!uri.scheme.equals("bitchord", ignoreCase = true) ||
                                !uri.host.equals("watch", ignoreCase = true) ||
                                videoId != id || !isSafeExternalMediaId(videoId.orEmpty())
                            ) {
                                throw SecurityException("External media URI is not allowed")
                            }
                            val song = songCache[videoId] ?: Song(
                                videoId = videoId,
                                title = item.mediaMetadata.title?.toString() ?: "Track",
                                artist = item.mediaMetadata.artist?.toString() ?: "Artist",
                                thumbnailUrl = null,
                            )
                            resolved.add(song.toMediaItem())
                        } else {
                            resolved.add(item)
                        }
                    }
                    item.requestMetadata.mediaUri != null -> {
                        val uri = item.requestMetadata.mediaUri!!
                        val videoId = if (trustedController) {
                            uri.getQueryParameter("v") ?: uri.lastPathSegment.orEmpty()
                        } else {
                            (MusicLink.parse(uri) as? LinkRequest.Track)?.videoId
                                ?: throw SecurityException("External media URI is not allowed")
                        }
                        if (videoId.isNotEmpty() && !videoId.startsWith("http")) {
                            val cached = songCache[videoId]
                            if (cached != null) {
                                resolved.add(cached.toMediaItem())
                            } else {
                                resolved.add(Song(videoId = videoId, title = item.mediaMetadata.title?.toString() ?: "Track", artist = item.mediaMetadata.artist?.toString() ?: "Artist", thumbnailUrl = null).toMediaItem())
                            }
                        } else {
                            resolved.add(item.buildUpon().setUri(uri).build())
                        }
                    }
                    else -> {
                        if (!trustedController && !isSafeExternalMediaId(id)) {
                            throw SecurityException("Invalid external media identifier")
                        }
                        val cached = songCache[id]
                        if (cached != null) {
                            resolved.add(cached.toMediaItem())
                        } else {
                            val song = item.toSong()
                            resolved.add(song.toMediaItem())
                        }
                    }
                }
            }
            return if (trustedController && resolved.isEmpty()) mediaItems else resolved
        }

        private fun isSafeExternalMediaId(value: String): Boolean =
            value.length in 1..MAX_EXTERNAL_MEDIA_ID_LENGTH &&
                value.all { it in 'A'..'Z' || it in 'a'..'z' || it in '0'..'9' || it == '_' || it == '-' }
    }

    private fun createFolderItem(
        mediaId: String,
        title: String,
        subtitle: String? = null,
        folderType: Int = MediaMetadata.FOLDER_TYPE_MIXED,
        isGrid: Boolean = false,
    ): MediaItem {
        val style = if (isGrid) CONTENT_STYLE_GRID_ITEM_HINT_VALUE else CONTENT_STYLE_LIST_ITEM_HINT_VALUE
        val extras = Bundle().apply {
            putInt(EXTRA_CONTENT_STYLE_BROWSABLE_HINT, style)
            putInt(EXTRA_CONTENT_STYLE_PLAYABLE_HINT, style)
            putInt(EXTRA_CONTENT_STYLE_BROWSABLE_HINT_AX, style)
            putInt(EXTRA_CONTENT_STYLE_PLAYABLE_HINT_AX, style)
            putInt(EXTRA_CONTENT_STYLE_BROWSABLE_HINT_LEGACY, style)
            putInt(EXTRA_CONTENT_STYLE_PLAYABLE_HINT_LEGACY, style)
            putInt("android.media.extras.CONTENT_STYLE_BROWSABLE_HINT", style)
            putInt("android.media.extras.CONTENT_STYLE_PLAYABLE_HINT", style)
            putInt("android.media.browse.CONTENT_STYLE_BROWSABLE_HINT", style)
            putInt("android.media.browse.CONTENT_STYLE_PLAYABLE_HINT", style)
            putBoolean(EXTRA_CONTENT_STYLE_SUPPORTED, true)
            putBoolean(EXTRA_CONTENT_STYLE_SUPPORTED_AX, true)
        }
        return MediaItem.Builder()
            .setMediaId(mediaId)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setSubtitle(subtitle)
                    .setIsBrowsable(true)
                    .setIsPlayable(false)
                    .setFolderType(if (isGrid && folderType == MediaMetadata.FOLDER_TYPE_MIXED) MediaMetadata.FOLDER_TYPE_ALBUMS else folderType)
                    .setExtras(extras)
                    .build(),
            )
            .build()
    }

    private fun MediaItem.withGridStyle(): MediaItem {
        val currentExtras = mediaMetadata.extras ?: Bundle()
        val newExtras = Bundle(currentExtras).apply {
            putInt(EXTRA_CONTENT_STYLE_BROWSABLE_HINT, CONTENT_STYLE_GRID_ITEM_HINT_VALUE)
            putInt(EXTRA_CONTENT_STYLE_PLAYABLE_HINT, CONTENT_STYLE_GRID_ITEM_HINT_VALUE)
            putInt(EXTRA_CONTENT_STYLE_BROWSABLE_HINT_AX, CONTENT_STYLE_GRID_ITEM_HINT_VALUE)
            putInt(EXTRA_CONTENT_STYLE_PLAYABLE_HINT_AX, CONTENT_STYLE_GRID_ITEM_HINT_VALUE)
            putInt(EXTRA_CONTENT_STYLE_BROWSABLE_HINT_LEGACY, CONTENT_STYLE_GRID_ITEM_HINT_VALUE)
            putInt(EXTRA_CONTENT_STYLE_PLAYABLE_HINT_LEGACY, CONTENT_STYLE_GRID_ITEM_HINT_VALUE)
            putInt("android.media.extras.CONTENT_STYLE_BROWSABLE_HINT", CONTENT_STYLE_GRID_ITEM_HINT_VALUE)
            putInt("android.media.extras.CONTENT_STYLE_PLAYABLE_HINT", CONTENT_STYLE_GRID_ITEM_HINT_VALUE)
            putInt("android.media.browse.CONTENT_STYLE_BROWSABLE_HINT", CONTENT_STYLE_GRID_ITEM_HINT_VALUE)
            putInt("android.media.browse.CONTENT_STYLE_PLAYABLE_HINT", CONTENT_STYLE_GRID_ITEM_HINT_VALUE)
            putBoolean(EXTRA_CONTENT_STYLE_SUPPORTED, true)
            putBoolean(EXTRA_CONTENT_STYLE_SUPPORTED_AX, true)
        }
        return buildUpon()
            .setMediaMetadata(
                mediaMetadata.buildUpon()
                    .setIsBrowsable(true)
                    .setIsPlayable(true)
                    .setFolderType(MediaMetadata.FOLDER_TYPE_ALBUMS)
                    .setExtras(newExtras)
                    .build(),
            )
            .build()
    }

    private fun ShelfItem.toMediaItemOrNull(): MediaItem? {
        val vid = videoId
        if (vid != null) {
            val song = Song(
                videoId = vid,
                title = title,
                artist = subtitle,
                thumbnailUrl = thumbnailUrl,
            )
            songCache[vid] = song
            return song.toMediaItem()
        }
        val bid = browseId
        if (bid != null) {
            return MediaItem.Builder()
                .setMediaId("browse:$bid")
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(title)
                        .setSubtitle(subtitle)
                        .setArtworkUri(thumbnailUrl.artworkAt(NOTIFICATION_ART_PX)?.let { Uri.parse(it) })
                        .setIsBrowsable(true)
                        .setIsPlayable(false)
                        .setFolderType(MediaMetadata.FOLDER_TYPE_ALBUMS)
                        .build(),
                )
                .build()
        }
        return null
    }

    private fun createLoginPromptItem(): MediaItem =
        MediaItem.Builder()
            .setMediaId("msg:login_required")
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle("Login with Youtube on your phone")
                    .setSubtitle("Open BitChord on phone to sign in")
                    .setIsBrowsable(false)
                    .setIsPlayable(false)
                    .build(),
            )
            .build()

    private companion object {
        private const val MAX_EXTERNAL_MEDIA_ITEMS = 1_000
        private const val MAX_EXTERNAL_MEDIA_ID_LENGTH = 256
        private const val MAX_EXTERNAL_SEARCH_QUERY_LENGTH = 500
        private const val MAX_EXTERNAL_SEARCH_PAGE_SIZE = 250
        const val MEDIA_ROOT_ID = "root"
        const val MEDIA_RECENTS_ID = "recents"
        const val MEDIA_QUICK_PICKS_ID = "quick_picks"
        const val MEDIA_PLAYLISTS_ID = "playlists"
        const val MEDIA_MORE_ID = "more"
        const val MEDIA_LIKED_ID = "liked"
        const val MEDIA_DOWNLOADS_ID = "downloads"
        const val MEDIA_LOCAL_MUSIC_ID = "local_music"

        // Android Auto Content Style Hints
        const val EXTRA_CONTENT_STYLE_SUPPORTED = "android.media.browse.extra.CONTENT_STYLE_SUPPORTED"
        const val EXTRA_CONTENT_STYLE_SUPPORTED_AX = "androidx.media.contentstyle.CONTENT_STYLE_SUPPORTED"
        const val EXTRA_CONTENT_STYLE_BROWSABLE_HINT = "android.media.browse.extra.CONTENT_STYLE_BROWSABLE_HINT"
        const val EXTRA_CONTENT_STYLE_PLAYABLE_HINT = "android.media.browse.extra.CONTENT_STYLE_PLAYABLE_HINT"
        const val EXTRA_CONTENT_STYLE_BROWSABLE_HINT_AX = "androidx.media.contentstyle.CONTENT_STYLE_BROWSABLE_HINT"
        const val EXTRA_CONTENT_STYLE_PLAYABLE_HINT_AX = "androidx.media.contentstyle.CONTENT_STYLE_PLAYABLE_HINT"
        const val EXTRA_CONTENT_STYLE_BROWSABLE_HINT_LEGACY = "androidx.media.utils.CONTENT_STYLE_BROWSABLE_HINT"
        const val EXTRA_CONTENT_STYLE_PLAYABLE_HINT_LEGACY = "androidx.media.utils.CONTENT_STYLE_PLAYABLE_HINT"
        const val CONTENT_STYLE_LIST_ITEM_HINT_VALUE = 1
        const val CONTENT_STYLE_GRID_ITEM_HINT_VALUE = 4
        /**
         * Shared by both players. Identical on purpose: they take turns being
         * the session, and a difference here would be an audible change of
         * routing at the handoff.
         */
        val AUDIO_ATTRIBUTES: AudioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .setSpatializationBehavior(C.SPATIALIZATION_BEHAVIOR_AUTO)
            .build()

        /** Length of a FLAC STREAMINFO block, which the format fixes at 34 bytes. */
        const val STREAM_INFO_BYTES = 34

        const val CHANNEL_ID = "bitchord_playback"
        const val SESSION_ID = "BitChordPlayback"

        /** How often played-seconds are sampled off the player. */
        const val PROGRESS_SAMPLE_MS = 5_000L

        /**
         * How long a Discord teardown may spend clearing the presence before the
         * socket is closed out from under it.
         *
         * Closing the gateway ends the session, which clears the card on
         * Discord's side anyway — the explicit clear only makes it immediate. So
         * this is a bound on politeness, not on correctness, and it is short
         * because whatever is tearing down is waiting on it.
         */
        const val DISCORD_TEARDOWN_TIMEOUT_MS = 3_000L

        /**
         * Size of each range the player fetches. The same figure read-ahead
         * uses, and for the same reason — see [ChunkedDataSource].
         */
        const val STREAM_CHUNK_BYTES = 2L * 1024 * 1024

        /** Shortest gap "skip silence" is allowed to touch. */
        const val MIN_SILENCE_US = 1_000_000L

        /** Past any song, so the byte ceiling is what stops loading. */
        const val FAR_BUFFER_MS = 15 * 60 * 1000

        /** ~6 minutes at 160kbps: a whole track, for all but the longest. */
        const val FAR_BUFFER_BYTES = 8 * 1024 * 1024

        /**
         * A short nudge backwards, and no more: this shares the byte ceiling
         * above with the read-ahead it would otherwise starve.
         */
        const val BACK_BUFFER_MS = 30 * 1000

        /** Enough to cover the decoder's own latency, not seconds of dead air. */
        const val START_PLAYBACK_MS = 500

        /** More room after a stall than at the start — see the load control. */
        const val RESUME_PLAYBACK_MS = 2_000

        /** Local skips need only a short decoded lead; network thresholds stay unchanged. */
        const val LOCAL_START_PLAYBACK_MS = 100
        const val LOCAL_RESUME_PLAYBACK_MS = 500

        /** One next-track prefix at a time; only OS page-cache state is retained. */
        const val LOCAL_AUDIO_PREFETCH_BYTES = 512 * 1024
        const val LOCAL_AUDIO_PREFETCH_CHUNK_BYTES = 32 * 1024
        const val LOCAL_AUDIO_PREFETCH_TRACK_LIMIT = 128

        /** One second of PCM output keeps short scheduler stalls off AudioTrack. */
        const val TARGET_PCM_BUFFER_DURATION_US = 1_000_000

        /** Prevent underrun diagnostics from flooding the playback log. */
        const val AUDIO_UNDERRUN_LOG_INTERVAL_MS = 1_000L

        /**
         * Outer cap on stream resolution. Individual client calls and probes
         * have their own timeouts, but iterating all seven plus the NewPipe
         * fallback can accumulate far beyond what a listener should wait.
         *
         * The NewPipe fallback alone — a scrape of the watch page, shaped
         * harder than anything else this app asks Google for — routinely
         * takes 45-90s on its own when every player client is bot-checked, a
         * state that has become the common case rather than the rare one. A
         * cap shorter than that doesn't bound the wait; it cancels the
         * resolve just as it was about to succeed, and the retry that
         * follows restarts the same slow walk from zero, so the listener
         * waits *longer* under a tighter cap than a looser one.
         */
        const val RESOLVE_TIMEOUT_MS = 120_000L

        /**
         * Cap on offering a YouTube track to a higher-ranked source.
         *
         * Nothing like [RESOLVE_TIMEOUT_MS], because the two are not the same
         * kind of wait: that one bounds the only way to hear the track, this
         * one bounds an optional upgrade over a stream YouTube will serve
         * anyway. Generous enough for a cold module — index fetch, JS
         * download, engine init, search, then the stream URL — and short
         * enough that a dead server costs a pause rather than a stall.
         */
        const val SUBSTITUTE_TIMEOUT_MS = 20_000L

        /**
         * How much of a track has to be left for a mid-track quality swap to
         * be worth the break in the audio it costs.
         */
        const val UPGRADE_MIN_REMAINING_MS = 20_000L



        /**
         * How long a replacement gets to report a length before it is
         * disbelieved.
         *
         * This is silence, not patience: the swap has already cut the audio,
         * and the track sits in `STATE_BUFFERING` for the whole of it before
         * the old stream comes back. It was cut from eight seconds to two and
         * a half on the strength of "a replacement that works reports its
         * length in well under a tenth of this" — which was true of what the
         * swap landed on at the time, and is not true of a FLAC. Measured
         * here, an upgrade to a 16-bit Qobuz stream was still buffering its
         * first chunk when the window closed:
         *
         * ```
         *   upgrade reverted: replacement reports -9223372036854775807ms
         *     against 259141ms (state=2, buffered=5002ms)
         * ```
         *
         * — a working FLAC thrown away for being slower to open than a lossy
         * MP4, which is the one thing this feature exists to fetch. The
         * failure the short window was protecting against is caught by state
         * now rather than by the clock (see [watchUpgrade]), so the ceiling
         * only bounds the genuinely stuck case, and can afford to be long
         * enough for a large file over a phone connection.
         */
        const val UPGRADE_PROVE_MS = 10_000L
        const val UPGRADE_PROVE_STEP_MS = 200L

        /**
         * How long an upgrade gets to prove itself before the swap is dropped.
         *
         * Nothing like [UPGRADE_PROVE_MS], and for one reason: that window is
         * silence and this one is music. The audition runs on a player nobody
         * is listening to while the old stream plays through the whole of it,
         * so the only thing a longer ceiling costs is a decoder held open a
         * few seconds more. Generous enough for a cold hi-res FLAC over a
         * phone connection, since a stream slow to open is exactly the one
         * this feature exists to fetch and exactly the one the old
         * cut-then-wait order threw away.
         */
        const val UPGRADE_AUDITION_MS = 25_000L

        /**
         * How far past the listener an upgrade has to be buffered before it is
         * allowed to take over.
         *
         * This is the number that makes the swap inaudible. Everything inside
         * this window is on disk by the time the real player asks for it, so
         * the seam is a decoder init rather than a round trip to a CDN. It has
         * to cover the drift as well: the track keeps playing while the
         * audition buffers, so the swap lands some seconds past where the
         * audition started, and a window shorter than the audition takes would
         * put the swap point back on the network. Twelve seconds is comfortably
         * more than either.
         */
        const val UPGRADE_PREBUFFER_MS = 12_000L

        /**
         * How much of the upgraded file's opening is fetched before the
         * audition starts — see [AudioCache.warmRange] for why the audition
         * cannot be relied on to leave it behind.
         *
         * A megabyte because a FLAC header is not a header: STREAMINFO is 34
         * bytes, but the seek table, the tags and an embedded cover in front of
         * the first audio frame routinely run to hundreds of kilobytes, and a
         * range that stops short of the first frame buys nothing at all.
         */
        const val UPGRADE_HEADER_BYTES = 1L * 1024 * 1024



        /**
         * The audition's own buffer, in time and in bytes.
         *
         * Both well past [FAR_BUFFER_MS]'s byte ceiling, and deliberately: this
         * player has to end up [UPGRADE_PREBUFFER_MS] ahead of a position that
         * keeps moving while it works, so what it needs is the window plus
         * however long it took to fill — and at 4.6Mbit/s a hi-res FLAC eats
         * eight megabytes in under fifteen seconds. Transient, and freed with
         * the player a moment later.
         */
        const val AUDITION_BUFFER_MS = 40_000

        const val AUDITION_BUFFER_BYTES = 24 * 1024 * 1024

        /**
         * The pause between releasing the audition player and swapping onto
         * what it cached. Same reason as [RECOVERY_DELAY_MS] — Media3 lets go
         * of a cache entry as the source is released, not as the call returns —
         * and free here, because the old stream is still playing.
         */
        const val AUDITION_RELEASE_MS = 250L

        /**
         * How long the second look waits for the playing track to report its
         * own length before giving up and going on the claimed one.
         *
         * Costs nothing when it isn't needed — a prepared track answers on the
         * first poll — and it runs with the music still playing, so what it
         * spends is patience rather than silence.
         */
        const val DURATION_SETTLE_MS = 8_000L

        /**
         * How far the replacement's length may sit from the length already
         * known for this track. Anything past this is a different file, or a
         * broken one, and either way not what is being listened to.
         */
        const val UPGRADE_LENGTH_SLACK_MS = 3_000L

        /** How many times one track is picked up off the floor — see [recoverFrom]. */
        const val MAX_RECOVERIES = 2

        /**
         * How many tracks in a row may be skipped for a plain playback error
         * before the queue is left alone — see [skipReason]. Sized to walk a
         * short run of broken tracks without walking an entire queue that is
         * only failing because there is no connection behind it.
         */
        const val MAX_CONSECUTIVE_SKIPS = 4

        /**
         * How far into an exception's causes a resolver verdict is looked for.
         * Media3 wraps twice on this path and the coroutine machinery may add
         * one; nothing nests deeper. See [permanentReason].
         */
        const val PERMANENT_CAUSE_DEPTH = 8

        /**
         * The pause before a retry. Media3 refuses to remove a cache entry a
         * reader still holds, and the reader is let go asynchronously as the
         * failed source is released, so the discard needs a moment to land
         * before the same track is asked for again.
         */
        const val RECOVERY_DELAY_MS = 350L
    }
}
