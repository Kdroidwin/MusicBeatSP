package com.music.bitchord

import android.app.Application
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.memory.MemoryCache
import coil3.decode.DataSource
import coil3.request.SuccessResult
import coil3.request.transitionFactory
import coil3.transition.CrossfadeTransition
import coil3.transition.Transition
import com.music.bitchord.auth.AuthStore
import com.music.bitchord.data.canvas.CanvasCache
import com.music.bitchord.data.canvas.SpotifyToken
import com.music.bitchord.playback.AudioCache
import com.music.bitchord.playback.LastPlayed
import com.music.bitchord.playback.PioneerMsrNative
import com.music.bitchord.playback.OriginalVersion
import com.music.bitchord.playback.SavedQueueStore
import com.music.bitchord.data.innertube.Innertube
import com.music.bitchord.data.innertube.YoutubeStreamBootstrap
import com.music.bitchord.data.lyrics.KugeciWebViewFetcher
import com.music.bitchord.data.scrobbling.LastFM
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.feature.artistimage.data.ArtistArtworkStore
import com.music.bitchord.feature.artistimage.data.ArtistPageModeStore
import com.music.bitchord.data.settings.SearchHistory
import com.music.bitchord.data.sources.SourceRegistry
import com.music.bitchord.data.sources.RemoteServerArtworkFetcher
import com.music.bitchord.data.stats.ArtistFacts
import com.music.bitchord.data.stats.ListeningStats
import com.music.bitchord.data.stats.PeriodicBackupScheduler
import com.music.bitchord.download.Downloads
import com.music.bitchord.feature.artistimage.coil.ArtistImageFetcher
import com.music.bitchord.feature.artistimage.coil.ArtistImageKeyer
import com.music.bitchord.feature.localmusic.coil.LocalAudioArtworkFetcher
import com.music.bitchord.feature.localmusic.data.LocalPlaylistStore
import com.music.bitchord.feature.localmusic.data.LocalFavoritesStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@kotlin.OptIn(coil3.annotation.ExperimentalCoilApi::class)
class BitChordApplication : Application(), SingletonImageLoader.Factory {

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        // Load network and playback preferences before asynchronous session
        // restoration can make a request.
        AppSettings.init(this)
        PioneerMsrNative.initialize(this)
        KugeciWebViewFetcher.initialize(this)
        ArtistArtworkStore.init(this)
        ArtistPageModeStore.init(this)
        // PlaybackService shares this process, so seeding the cookie here means
        // stream resolution is authenticated from the first play onwards.
        authStore = AuthStore(this)
        // Migration-safe: an old single cookie becomes the first encrypted
        // session, while newer installs restore the profile the listener chose.
        val restoredSession = authStore.activeSession
        if (restoredSession != null && authStore.activeAccountId == null) {
            authStore.select(restoredSession.accountId, restoredSession.activeProfileId)
        }
        authStore.cookie = restoredSession?.cookie
        Innertube.cookie = restoredSession?.cookie
        // Which account that cookie actually acts as. Read here rather than on
        // demand so the answer is usually in hand before the first request needs
        // it: a play registered under the wrong account is indistinguishable, to
        // the listener, from one that was never registered at all. Fire and
        // forget — every caller works without it, just less precisely.
        if (restoredSession != null && AppSettings.youtubeMusicNetworkAllowed) {
            // After the cookie, never before: setting the cookie clears any
            // channel the last session was acting as, so restoring the choice
            // first would restore it into the value about to be wiped.
            restoredSession.profiles.firstOrNull { it.profileId == restoredSession.activeProfileId }
                ?.let { Innertube.selectChannel(it.pageId, it.dataSyncId, it.authUser) }
            CoroutineScope(Dispatchers.IO).launch { Innertube.ensureSessionScope() }
        }
        // YT Music is opt-in. Install and prewarm the upstream BitChord
        // resolver only when the saved setting permits network access.
        YoutubeStreamBootstrap.initializeIfAllowed(this)
        com.music.bitchord.feature.lyrics.manager.LyricsExtensionManager.init(this)
        com.music.bitchord.data.settings.EqualizerSettings.init(this)
        com.music.bitchord.data.settings.TrackPlaybackSettings.init(this)
        com.music.bitchord.data.settings.PlaylistPlaybackSettings.init(this)
        SourceRegistry.init(this)
        // The desktop connection listener remains stopped until the user enables it.
        com.music.bitchord.connect.LanConnect.init(this)
        SearchHistory.init(this)
        LastPlayed.init(this)
        SavedQueueStore.init(this)
        // Which tracks the listener has reverted to YouTube's own upload. Read
        // by [Song.toMediaItem], so it has to be open before the restart
        // snapshot below is turned back into queue items.
        OriginalVersion.init(this)
        // What's already saved to Downloads, so the song menu can say so
        // without a media-store query per row.
        Downloads.init(this)
        LocalPlaylistStore.init(this)
        com.music.bitchord.playback.ScheduledPlaylistScheduler.init(this)
        com.music.bitchord.playback.ScheduledPlaylistScheduler.reconcile(this)
        LocalFavoritesStore.init(this)
        // The device's own listening record. Opened here rather than in
        // PlaybackService because the Replay page reads it from the UI side and
        // both live in this process — one owner, one directory.
        ListeningStats.init(this)
        // Rebuild the best-effort WorkManager schedules after process start.
        PeriodicBackupScheduler.reconcile(this)
        // After AppSettings, whose switch decides whether half of it runs.
        ArtistFacts.init(this)
        // One cache directory can only be opened once per process, and
        // PlaybackService shares this one — so it's opened here, not there.
        AudioCache.init(this)
        // Same reasoning, its own directory: canvas clips are looping video,
        // not audio, and belong in a cache AudioCache's own limit and eviction
        // policy were never sized for. See CanvasCache's doc for why this one
        // exists at all — it is the fix for canvas clips re-fetching the same
        // few seconds of video from the network on every loop.
        CanvasCache.init(this)
        // The offscreen WebView that mints a Spotify access token from the
        // listener's own session cookie needs a Context, and nothing in the
        // suspend call chain that reaches it (a track's canvas lookup) has
        // one to hand — see SpotifyToken's doc for why.
        SpotifyToken.init(this)
        // A sideloaded update is just a new APK over the old one, so app data
        // survives it. Wipe the audio cache on the first launch of a higher
        // versionCode so a format change can't serve mismatched bytes. Artwork
        // is kept: it is keyed by URL and must survive updates.
        if (AppSettings.consumeVersionUpdate(BuildConfig.VERSION_CODE)) {
            AudioCache.clear()
        }
        // Initialize LastFM with saved settings if available
        initLastfm()
    }

    /**
     * Artwork loading, which was previously left entirely on Coil's defaults.
     *
     * The defaults aren't unreasonable, but the disk cache is sized at 2% of
     * free space — which on a full phone is the 10MB floor, a few screens of
     * covers, and covers are exactly the thing worth still having tomorrow.
     * Naming a directory alongside it keeps that cache somewhere identifiable
     * rather than in the process's temp dir.
     */
    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .components {
                add(RemoteServerArtworkFetcher.CoilUriFactory())
                add(RemoteServerArtworkFetcher.AndroidUriFactory())
                add(
                    coil3.network.okhttp.OkHttpNetworkFetcherFactory(
                        callFactory = { com.music.bitchord.data.Http.client },
                        cacheStrategy = { coil3.network.CacheStrategy.DEFAULT },
                        connectivityChecker = { coil3.network.ConnectivityChecker(it) },
                    ),
                )
                add(ArtistImageKeyer())
                add(ArtistImageFetcher.Factory())
                add(LocalAudioArtworkFetcher.CoilUriFactory(context))
                add(LocalAudioArtworkFetcher.AndroidUriFactory(context))
            }
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(context, 0.20)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(persistentImageCacheDirectory(context))
                    .maxSizeBytes(512L * 1024 * 1024)
                    .build()
            }
            // Fade in only covers that really had to be downloaded. After the
            // process is killed the memory cache is empty, and fading in every
            // cover read back from disk looks like it is being loaded again.
            .transitionFactory(
                Transition.Factory { target, result ->
                    val downloaded = result is SuccessResult && result.dataSource == DataSource.NETWORK
                    val factory = if (downloaded) CrossfadeTransition.Factory(200) else Transition.Factory.NONE
                    factory.create(target, result)
                },
            )
            .build()

    /**
     * Artwork is reused across app launches. Android may clear cacheDir while
     * the app is idle, which made artist/album artwork appear to be fetched
     * again after a while. Keep Coil's bounded cache in noBackupFilesDir instead
     * and migrate the existing cache once before Coil opens the new directory.
     */
    private fun persistentImageCacheDirectory(context: PlatformContext): java.io.File {
        val destination = context.noBackupFilesDir.resolve("image_cache")
        val legacy = context.cacheDir.resolve("image_cache")
        if (!destination.exists() && legacy.isDirectory) {
            destination.parentFile?.mkdirs()
            val moved = runCatching { legacy.renameTo(destination) }.getOrDefault(false)
            if (!moved) {
                runCatching {
                    legacy.copyRecursively(destination, overwrite = true)
                    legacy.deleteRecursively()
                }
            }
        }
        return destination
    }

    private fun initLastfm() {
        val sessionKey = AppSettings.lastfmSessionKey.value
        if (sessionKey.isBlank()) return
        val endpoint = AppSettings.lastfmEndpoint.value.ifBlank { LastFM.DEFAULT_API_ENDPOINT }
        val apiKey = AppSettings.lastfmApiKey.value.trim()
        val secret = AppSettings.lastfmSecret.value.trim()
        if (apiKey.isBlank() || secret.isBlank()) return
        LastFM.configure(
            endpoint = endpoint,
            apiKey = apiKey,
            secret = secret,
            sessionKey = sessionKey,
        )
    }

    companion object {
        lateinit var authStore: AuthStore
            private set
    }
}
