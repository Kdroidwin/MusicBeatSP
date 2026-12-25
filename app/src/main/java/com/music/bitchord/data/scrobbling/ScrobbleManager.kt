package com.music.bitchord.data.scrobbling

import com.music.bitchord.data.DebugLog as Log
import com.music.bitchord.data.model.Song
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.min
import kotlin.math.roundToLong

class ScrobbleManager(
    private val scope: CoroutineScope,
    var minSongDuration: Int = 30,
    var scrobbleDelayPercent: Float = 0.5f,
    var scrobbleDelaySeconds: Int = 180,
) {
    private var scrobbleJob: Job? = null
    private var scrobbleRemainingMillis: Long = 0L
    private var scrobbleTimerStartedAt: Long = 0L
    private var songStartedAt: Long = 0L
    private var songStarted = false
    var useLastFm = true
    var useNowPlaying = true
    var usePrimaryArtistOnly = false
    var useResonance = false
    var resonanceServer = ""
    var resonanceUsername = ""
    var resonanceApiKey = ""
    var resonancePrimaryArtistOnly = false

    fun destroy() {
        scrobbleJob?.cancel()
        scrobbleRemainingMillis = 0L
        scrobbleTimerStartedAt = 0L
        songStartedAt = 0L
        songStarted = false
    }

    fun onSongStart(
        song: Song?,
        durationMs: Long? = null,
    ) {
        if (song == null) return
        songStartedAt = System.currentTimeMillis() / 1000
        songStarted = true
        startScrobbleTimer(song, durationMs)
        if ((useLastFm && useNowPlaying) || useResonance) {
            updateNowPlaying(song)
        }
    }

    fun onSongResume(song: Song) {
        resumeScrobbleTimer(song)
        if ((useLastFm && useNowPlaying) || useResonance) updateNowPlaying(song)
    }

    fun onSongPause() {
        pauseScrobbleTimer()
    }

    fun onSongStop() {
        stopScrobbleTimer()
        songStarted = false
    }

    private fun startScrobbleTimer(
        song: Song,
        durationMs: Long? = null,
    ) {
        scrobbleJob?.cancel()
        val resolvedDurationSeconds = durationMs?.toInt()?.div(1000)
            ?: song.durationText?.let { parseDurationSeconds(it) }
            ?: return

        if (resolvedDurationSeconds <= minSongDuration) return

        val thresholdMs = (resolvedDurationSeconds * 1000L * scrobbleDelayPercent).roundToLong()
        scrobbleRemainingMillis = min(thresholdMs, scrobbleDelaySeconds * 1000L)

        if (scrobbleRemainingMillis <= 0) {
            scrobbleSong(song, resolvedDurationSeconds)
            return
        }
        scrobbleTimerStartedAt = System.currentTimeMillis()
        scrobbleJob =
            scope.launch {
                delay(scrobbleRemainingMillis)
                scrobbleSong(song, resolvedDurationSeconds)
                scrobbleJob = null
            }
    }

    private fun pauseScrobbleTimer() {
        scrobbleJob?.cancel()
        if (scrobbleTimerStartedAt != 0L) {
            val elapsed = System.currentTimeMillis() - scrobbleTimerStartedAt
            scrobbleRemainingMillis -= elapsed
            if (scrobbleRemainingMillis < 0) scrobbleRemainingMillis = 0
            scrobbleTimerStartedAt = 0L
        }
    }

    private fun resumeScrobbleTimer(song: Song) {
        if (scrobbleRemainingMillis <= 0) return
        scrobbleJob?.cancel()
        scrobbleTimerStartedAt = System.currentTimeMillis()
        scrobbleJob =
            scope.launch {
                delay(scrobbleRemainingMillis)
                val durationSeconds = song.durationText?.let { parseDurationSeconds(it) } ?: 0
                scrobbleSong(song, durationSeconds)
                scrobbleJob = null
            }
    }

    private fun stopScrobbleTimer() {
        scrobbleJob?.cancel()
        scrobbleJob = null
        scrobbleRemainingMillis = 0
    }

    private fun scrobbleSong(song: Song, durationSeconds: Int) {
        val scrobbleArtist = song.artist.forScrobble()
        val listenedAt = songStartedAt
        val sendLastFm = useLastFm
        val sendResonance = useResonance && ResonanceManager.isConfigured(
            resonanceServer,
            resonanceUsername,
            resonanceApiKey,
        )
        val resonanceArtist = if (resonancePrimaryArtistOnly) song.artist.primaryArtist() else song.artist
        val server = resonanceServer
        val username = resonanceUsername
        val apiKey = resonanceApiKey
        scope.launch {
            if (sendLastFm) {
                LastFM
                    .scrobble(
                        artist = scrobbleArtist,
                        track = song.title,
                        duration = durationSeconds,
                        timestamp = listenedAt,
                        album = song.albumName,
                    ).onSuccess {
                        Log.d(TAG, "Scrobbled: ${song.title} by ${song.artist}")
                    }.onFailure { throwable ->
                        if (throwable is CancellationException) throw throwable
                        Log.e(TAG, "Failed to scrobble: ${song.title}", throwable)
                    }
            }
            if (sendResonance) {
                val code = ResonanceManager.submitListen(
                    server = server,
                    username = username,
                    apiKey = apiKey,
                    artist = resonanceArtist,
                    track = song.title,
                    album = song.albumName,
                    durationMs = durationSeconds.takeIf { it > 0 }?.times(1000L),
                    listenedAtSeconds = listenedAt,
                )
                if (code in 200..299) {
                    Log.d(TAG, "Scrobbled to Resonance: ${song.title}")
                } else {
                    Log.w(TAG, "Resonance scrobble failed: HTTP $code")
                }
            }
        }
    }

    private fun updateNowPlaying(song: Song) {
        val sendLastFm = useLastFm && useNowPlaying
        val sendResonance = useResonance && ResonanceManager.isConfigured(
            resonanceServer,
            resonanceUsername,
            resonanceApiKey,
        )
        val scrobbleArtist = song.artist.forScrobble()
        val resonanceArtist = if (resonancePrimaryArtistOnly) song.artist.primaryArtist() else song.artist
        val server = resonanceServer
        val username = resonanceUsername
        val apiKey = resonanceApiKey
        scope.launch {
            if (sendLastFm) {
                LastFM
                    .updateNowPlaying(
                        artist = scrobbleArtist,
                        track = song.title,
                        album = song.albumName,
                        duration = song.durationText?.let { parseDurationSeconds(it) },
                    ).onSuccess {
                        Log.d(TAG, "Updated now playing: ${song.title}")
                    }.onFailure { throwable ->
                        if (throwable is CancellationException) throw throwable
                        Log.e(TAG, "Failed to update now playing: ${song.title}", throwable)
                    }
            }
            if (sendResonance) {
                val code = ResonanceManager.submitPlayingNow(
                    server = server,
                    username = username,
                    apiKey = apiKey,
                    song = song.copy(artist = resonanceArtist),
                    positionMs = 0L,
                )
                if (!code) Log.w(TAG, "Resonance now-playing update failed")
            }
        }
    }

    fun onPlayerStateChanged(
        isPlaying: Boolean,
        song: Song?,
        durationMs: Long? = null,
    ) {
        if (song == null) return
        if (isPlaying) {
            if (!songStarted) {
                onSongStart(song, durationMs)
            } else {
                onSongResume(song)
            }
        } else {
            onSongPause()
        }
    }

    /**
     * Parse "M:SS" or "MM:SS" duration text to total seconds.
     */
    private fun parseDurationSeconds(text: String): Int {
        val parts = text.split(":")
        if (parts.size != 2) return 0
        val minutes = parts[0].toIntOrNull() ?: return 0
        val seconds = parts[1].toIntOrNull() ?: return 0
        return minutes * 60 + seconds
    }

    private fun String.forScrobble(): String = if (usePrimaryArtistOnly) primaryArtist() else this

    companion object {
        private const val TAG = "ScrobbleManager"
    }
}
