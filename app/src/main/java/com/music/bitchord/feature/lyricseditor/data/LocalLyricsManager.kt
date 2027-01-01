package com.music.bitchord.feature.lyricseditor.data

import android.content.Context
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.util.Log
import com.kyant.taglib.TagLib
import com.music.bitchord.data.Http
import com.music.bitchord.data.lyrics.EnhancedLrc
import com.music.bitchord.data.lyrics.EmbeddedLyrics
import com.music.bitchord.data.lyrics.LyricsRepository
import com.music.bitchord.data.lyrics.LyricsSource
import com.music.bitchord.data.lyrics.WORD_LYRICS_FIELD
import com.music.bitchord.data.lyrics.WavId3Lyrics
import com.music.bitchord.data.lyrics.cleanArtistForSearch
import com.music.bitchord.data.lyrics.toLrc
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.feature.lyricseditor.domain.model.LyricsEditorSource
import com.music.bitchord.feature.lyricseditor.domain.model.LyricsSearchResultItem
import com.music.bitchord.feature.lyricseditor.domain.model.LyricsMatchScorer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import com.music.bitchord.data.model.isSameTrackAs
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import java.io.File
import java.io.ByteArrayOutputStream
import java.util.LinkedHashMap
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.serialization.json.doubleOrNull

object LocalLyricsManager {

    private const val TAG = "LocalLyricsManager"
    private const val MAX_LOCAL_LYRICS_BYTES = 1024 * 1024
    private const val MAX_SEARCH_QUERY_CHARS = 256
    private const val MAX_SEARCH_RESULTS_PER_PROVIDER = 80
    private const val MAX_EXTENSION_SEARCH_RESPONSE_CHARS = 2 * 1024 * 1024
    private const val MAX_SEARCH_LYRICS_CHARS = 500_000
    private const val MAX_SEARCH_METADATA_CHARS = 512
    private val json = Json { ignoreUnknownKeys = true }
    private val downloadedCache = mutableMapOf<String, String>()
    private val LIRIQO_SOURCE_IDS = setOf("liriqo_apple_music", "liriqo_kuwo", "liriqo_migu")
    private const val MAX_SEARCH_CACHE_CHARS = 4 * 1024 * 1024
    private const val MAX_SEARCH_CACHE_ENTRIES = 512
    private val searchCacheLock = Any()
    private val searchableLyricsCache = LinkedHashMap<String, String>(32, 0.75f, true)
    private var searchableLyricsCacheChars = 0
    private val embeddedWriteLockGuard = Any()
    private val embeddedWriteLocks = mutableMapOf<String, EmbeddedWriteLock>()

    private class EmbeddedWriteLock(
        val mutex: Mutex = Mutex(),
        var references: Int = 0,
    )

    /** A successful save. [revision] makes two identical saves distinct. */
    data class LyricsEdit(val song: Song, val text: String, val revision: Long)

    private val _lastEdit = MutableStateFlow<LyricsEdit?>(null)
    val lastEdit: StateFlow<LyricsEdit?> = _lastEdit.asStateFlow()

    /**
     * Whether two rows play the same audio. A library row and a queue item for
     * one downloaded file can differ in both id and URI, so the resolved file
     * path is compared as well.
     */
    suspend fun isSameAudio(context: Context, first: Song, second: Song): Boolean {
        if (first.isSameTrackAs(second)) return true
        // CUE tracks share one file and differ only by where they start.
        if (first.localStartMs != second.localStartMs) return false
        return withContext(Dispatchers.IO) {
            val a = resolveFilePath(context, first)?.let { runCatching { File(it).canonicalPath }.getOrNull() }
            a != null && a == resolveFilePath(context, second)?.let { runCatching { File(it).canonicalPath }.getOrNull() }
        }
    }

    data class DownloadedLyricsResult(
        val plain: String? = null,
        val synced: String? = null,
    ) {
        val hasBoth: Boolean get() = !plain.isNullOrBlank() && !synced.isNullOrBlank()
        val best: String? get() = synced?.ifBlank { null } ?: plain?.ifBlank { null }
    }

    suspend fun readLyrics(
        context: Context,
        song: Song,
        source: LyricsEditorSource,
    ): String = withContext(Dispatchers.IO) {
        when (source) {
            LyricsEditorSource.Embedded -> readEmbeddedLyrics(context, song)
            LyricsEditorSource.File -> readFileLyrics(context, song)
            LyricsEditorSource.Downloaded -> readDownloadedLyrics(context, song)
        }
    }

    /**
     * Reads the lyric sources that belong to this device track for the local
     * search tab. Results are kept in a small process cache so each keystroke
     * does not reopen every tag file; edits invalidate the matching entry.
     */
    suspend fun readSearchableLyrics(context: Context, song: Song): String = withContext(Dispatchers.IO) {
        val cacheKey = searchableLyricsCacheKey(song)
        synchronized(searchCacheLock) {
            searchableLyricsCache[cacheKey]?.let { return@withContext it }
        }
        val content = buildList {
            readSearchableEmbeddedLyrics(context, song)
                .take(MAX_SEARCH_LYRICS_CHARS)
                .trim()
                .takeIf(String::isNotBlank)
                ?.let(::add)
            for (source in listOf(LyricsEditorSource.File, LyricsEditorSource.Downloaded)) {
                val lyrics = readLyrics(context, song, source).take(MAX_SEARCH_LYRICS_CHARS).trim()
                if (lyrics.isNotBlank()) add(lyrics)
            }
        }.distinct().joinToString("\n")
        // Do not pin a missing-lyrics result for the rest of the process.
        // Sidecar files may be added outside the app after an earlier scan.
        if (content.isNotBlank() && content.length <= MAX_SEARCH_CACHE_CHARS) {
            synchronized(searchCacheLock) {
                searchableLyricsCache.put(cacheKey, content)?.let { searchableLyricsCacheChars -= it.length }
                searchableLyricsCacheChars += content.length
                val iterator = searchableLyricsCache.entries.iterator()
                while (
                    (searchableLyricsCacheChars > MAX_SEARCH_CACHE_CHARS ||
                        searchableLyricsCache.size > MAX_SEARCH_CACHE_ENTRIES) &&
                    iterator.hasNext()
                ) {
                    searchableLyricsCacheChars -= iterator.next().value.length
                    iterator.remove()
                }
            }
        }
        content
    }

    suspend fun saveLyrics(
        context: Context,
        song: Song,
        source: LyricsEditorSource,
        lyricsText: String,
    ): Boolean = withContext(Dispatchers.IO) {
        val saved = when (source) {
            LyricsEditorSource.Embedded -> withEmbeddedWriteLock(context, song) {
                saveEmbeddedLyrics(context, song, lyricsText)
            }
            LyricsEditorSource.File -> saveFileLyrics(context, song, lyricsText)
            LyricsEditorSource.Downloaded -> saveDownloadedLyrics(song, lyricsText)
        }
        if (saved) {
            invalidateSearchableLyrics(song)
            _lastEdit.update { LyricsEdit(song, lyricsText, (it?.revision ?: 0L) + 1L) }
        }
        saved
    }

    /**
     * Automatically writes online lyrics into a local music file's metadata tags without user prompts.
     * If embedded tag saving fails, safely falls back to a companion .lrc file beside the track.
     */
    suspend fun autoEmbedLyrics(
        context: Context,
        song: Song,
        lyricsText: String,
    ): Boolean = withContext(Dispatchers.IO) {
        if (lyricsText.isBlank()) return@withContext false
        withEmbeddedWriteLock(context, song) {
            // The player UI and playback service can resolve lyrics at nearly
            // the same time. Recheck under the file lock so only the first
            // writer touches the audio file and existing embedded lyrics are
            // never replaced by a later duplicate fetch.
            if (readEmbeddedLyrics(context, song).isNotBlank()) {
                invalidateSearchableLyrics(song)
                return@withEmbeddedWriteLock true
            }
            val embeddedOk = saveEmbeddedLyrics(context, song, lyricsText)
            if (embeddedOk) {
                invalidateSearchableLyrics(song)
                return@withEmbeddedWriteLock true
            }
            saveFileLyrics(context, song, lyricsText).also { if (it) invalidateSearchableLyrics(song) }
        }
    }

    private suspend fun <T> withEmbeddedWriteLock(
        context: Context,
        song: Song,
        block: suspend () -> T,
    ): T {
        val key = embeddedWriteLockKey(context, song)
        val entry = synchronized(embeddedWriteLockGuard) {
            embeddedWriteLocks.getOrPut(key) { EmbeddedWriteLock() }.also { it.references++ }
        }
        try {
            entry.mutex.lock()
            try {
                return block()
            } finally {
                entry.mutex.unlock()
            }
        } finally {
            synchronized(embeddedWriteLockGuard) {
                entry.references--
                if (entry.references == 0 && embeddedWriteLocks[key] === entry) {
                    embeddedWriteLocks.remove(key)
                }
            }
        }
    }

    private fun embeddedWriteLockKey(context: Context, song: Song): String {
        val path = resolveFilePath(context, song)
        if (!path.isNullOrBlank()) {
            val file = File(path)
            return "file:${runCatching { file.canonicalPath }.getOrDefault(file.absolutePath)}"
        }
        val uri = getUriForSong(song)
        if (uri != null) return "uri:${uri.normalizeScheme()}"
        return "song:${song.videoId}"
    }

    suspend fun autoDownload(
        title: String,
        artist: String,
        album: String? = null,
        durationMs: Long = 0L,
        sources: Set<LyricsSource> = AppSettings.lyricsSources.value,
        order: List<LyricsSource> = AppSettings.lyricsSourceOrder.value,
        prioritizeSyllableSync: Boolean = AppSettings.prioritizeSyllableSync.value,
    ): DownloadedLyricsResult = withContext(Dispatchers.IO) {
        val repoResult = runCatching {
            LyricsRepository.lyrics(
                videoId = "",
                title = title,
                artist = artist,
                durationMs = durationMs,
                album = album,
                sources = sources,
                order = order,
                prioritizeSyllableSync = prioritizeSyllableSync,
            )
        }.getOrNull()

        if (repoResult != null && repoResult.lines.isNotEmpty()) {
            val lines = repoResult.lines
            val synced = lines.toLrc().takeIf { it.isNotBlank() }
            val plain = lines.map { it.text }.filter { it.isNotBlank() }.joinToString("\n").takeIf { it.isNotBlank() }
            if (!synced.isNullOrBlank() || !plain.isNullOrBlank()) {
                return@withContext DownloadedLyricsResult(plain = plain, synced = synced)
            }
        }

        downloadFromLrcLib(title = title, artist = artist, album = album, durationMs = durationMs)
    }

    suspend fun downloadFromLrcLib(
        title: String,
        artist: String,
        album: String? = null,
        durationMs: Long = 0L,
    ): DownloadedLyricsResult = withContext(Dispatchers.IO) {
        val cleanArtist = cleanArtistForSearch(artist)
        val normalizedArtist = if (artist.contains(";")) artist.replace(";", ",").trim() else artist.trim()
        val directResult = queryLrcLibDirect(title, normalizedArtist, album)
            ?: if (cleanArtist.isNotBlank() && !cleanArtist.equals(normalizedArtist, ignoreCase = true)) {
                queryLrcLibDirect(title, cleanArtist, album)
            } else null

        if (directResult != null) {
            return@withContext DownloadedLyricsResult(
                plain = directResult.plain?.let(LyricsRepository::convertListedTraditionalText),
                synced = directResult.synced?.let(LyricsRepository::convertListedTraditionalText),
            )
        }

        val lines = runCatching {
            LyricsRepository.lyrics(
                videoId = "",
                title = title,
                artist = normalizedArtist,
                durationMs = durationMs,
                album = album,
            )?.lines ?: if (cleanArtist.isNotBlank() && !cleanArtist.equals(normalizedArtist, ignoreCase = true)) {
                LyricsRepository.lyrics(
                    videoId = "",
                    title = title,
                    artist = cleanArtist,
                    durationMs = durationMs,
                    album = album,
                )?.lines
            } else null
        }.getOrNull()

        val synced = lines?.takeIf { it.isNotEmpty() }?.toLrc()
        val plain = lines?.map { it.text }?.filter { it.isNotBlank() }?.joinToString("\n")?.takeIf { it.isNotBlank() }

        DownloadedLyricsResult(plain = plain, synced = synced)
    }

    private fun queryLrcLibDirect(
        title: String,
        artist: String,
        album: String?,
    ): DownloadedLyricsResult? = runCatching {
        val builder = "https://lrclib.net/api/search".toHttpUrl().newBuilder()
            .addQueryParameter("track_name", title)
            .addQueryParameter("artist_name", artist)
        if (!album.isNullOrBlank()) {
            builder.addQueryParameter("album_name", album)
        }
        val url = builder.build()
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "BitChord (https://github.com/bitchord)")
            .build()
        Http.lyricsClient.newCall(request).execute().use { response ->
            if (response.isSuccessful) {
                val body = Http.readBoundedUtf8(response.body, 2 * 1024 * 1024)
                if (!body.isNullOrBlank()) {
                    val hits = json.parseToJsonElement(body) as? JsonArray
                    val firstHit = hits?.firstOrNull() as? JsonObject
                    if (firstHit != null) {
                        val synced = firstHit["syncedLyrics"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                        val plain = firstHit["plainLyrics"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                        if (!synced.isNullOrBlank() || !plain.isNullOrBlank()) {
                            DownloadedLyricsResult(plain = plain, synced = synced)
                        } else null
                    } else null
                } else null
            } else null
        }
    }.getOrNull()

    suspend fun searchAllProviders(
        title: String,
        artist: String,
        album: String? = null,
        durationMs: Long = 0L,
        providers: Set<LyricsSource> = AppSettings.lyricsSources.value,
    ): List<LyricsSearchResultItem> = withContext(Dispatchers.IO) {
        val safeTitle = title.trim().take(MAX_SEARCH_QUERY_CHARS)
        val safeArtist = artist.trim().take(MAX_SEARCH_QUERY_CHARS)
        val safeAlbum = album?.trim()?.take(MAX_SEARCH_QUERY_CHARS)?.takeIf(String::isNotBlank)
        val enabledProviders = providers.take(64)
        val results = mutableListOf<LyricsSearchResultItem>()
        val primaryArtist = cleanArtistForSearch(safeArtist)
        val normalizedArtist = if (safeArtist.contains(";")) safeArtist.replace(";", ",").trim() else safeArtist

        coroutineScope {
            val jobs = mutableListOf<Deferred<List<LyricsSearchResultItem>>>()

            for (source in enabledProviders) {
                if (source.id == "lrclib") {
                    jobs += async {
                        searchLrcLib(safeTitle, safeArtist, safeAlbum)
                    }
                } else {
                    jobs += async {
                        fun displayLyrics(raw: String?): String? = raw
                            ?.takeIf { it.length <= MAX_SEARCH_LYRICS_CHARS }
                            ?.let { lyrics ->
                                LyricsRepository.applySourceDisplayOptionsToText(
                                    source = source,
                                    lyrics = lyrics,
                                    title = safeTitle,
                                    artist = safeArtist,
                                )
                            }

                        if (source.id in LIRIQO_SOURCE_IDS) {
                            val candidates = runCatching {
                                com.music.bitchord.data.lyrics.LiriQoLyrics.search(
                                    sourceId = source.id,
                                    title = safeTitle,
                                    artist = safeArtist,
                                    durationMs = durationMs,
                                    album = safeAlbum,
                                )
                            }.getOrDefault(emptyList())
                            val parsedCandidates = candidates.take(MAX_SEARCH_RESULTS_PER_PROVIDER).mapNotNull { candidate ->
                                val synced = displayLyrics(candidate.syncedLyrics)
                                val plain = displayLyrics(candidate.plainLyrics)
                                if (synced.isNullOrBlank() && plain.isNullOrBlank()) return@mapNotNull null
                                val item = LyricsSearchResultItem(
                                    id = candidate.id.take(MAX_SEARCH_METADATA_CHARS),
                                    title = candidate.title.take(MAX_SEARCH_METADATA_CHARS),
                                    artist = candidate.artist.take(MAX_SEARCH_METADATA_CHARS),
                                    album = candidate.album?.take(MAX_SEARCH_METADATA_CHARS),
                                    durationSeconds = candidate.durationSeconds,
                                    provider = candidate.provider.take(MAX_SEARCH_METADATA_CHARS).ifBlank { source.label },
                                    syncedLyrics = synced,
                                    plainLyrics = plain,
                                )
                                item.copy(
                                    title = item.title.ifBlank { safeTitle },
                                    artist = item.artist.ifBlank { safeArtist },
                                    album = item.album ?: safeAlbum,
                                    matchScorePercent = LyricsMatchScorer.percent(
                                        queryTitle = safeTitle,
                                        queryArtist = safeArtist,
                                        queryAlbum = safeAlbum,
                                        queryDurationMs = durationMs,
                                        result = item,
                                    ),
                                )
                            }
                            if (parsedCandidates.isNotEmpty()) return@async parsedCandidates
                        }
                        // Tinque exposes native, multi-candidate searches for these providers.
                        // MusicBeatSP previously fell straight back to LyricsRepository.fetch,
                        // which only returns the first usable lyric and hides alternate matches.
                        val nativeSearchId = com.music.bitchord.data.lyrics.BuiltinLyricsSources.nativeSearchId(source.id)
                        if (nativeSearchId != null) {
                            val candidates = runCatching {
                                com.music.bitchord.data.lyrics.BuiltinLyricsSources.search(
                                    id = source.id,
                                    title = safeTitle,
                                    artist = primaryArtist.ifBlank { normalizedArtist },
                                    album = safeAlbum,
                                    durationMs = durationMs,
                                ).orEmpty()
                            }.getOrDefault(emptyList())
                            val parsedCandidates = candidates.take(MAX_SEARCH_RESULTS_PER_PROVIDER).mapNotNull { candidate ->
                                val bestRaw = candidate.bestRaw
                                if (bestRaw.isNullOrBlank()) return@mapNotNull null
                                if (bestRaw.length > MAX_SEARCH_LYRICS_CHARS) return@mapNotNull null
                                val syncedLyrics = displayLyrics(candidate.syncedLyrics)
                                val plainLyrics = displayLyrics(candidate.plainLyrics)
                                if (syncedLyrics.isNullOrBlank() && plainLyrics.isNullOrBlank()) {
                                    return@mapNotNull null
                                }
                                val rawResult = LyricsSearchResultItem(
                                    id = candidate.id.take(MAX_SEARCH_METADATA_CHARS),
                                    title = candidate.title.take(MAX_SEARCH_METADATA_CHARS),
                                    artist = candidate.artist.take(MAX_SEARCH_METADATA_CHARS),
                                    album = candidate.album?.take(MAX_SEARCH_METADATA_CHARS),
                                    durationSeconds = candidate.durationSeconds,
                                    provider = candidate.provider.ifBlank { source.label }.take(MAX_SEARCH_METADATA_CHARS),
                                    syncedLyrics = syncedLyrics,
                                    plainLyrics = plainLyrics,
                                )
                                rawResult.copy(
                                    title = rawResult.title.ifBlank { safeTitle }.take(MAX_SEARCH_METADATA_CHARS),
                                    artist = rawResult.artist.ifBlank { safeArtist }.take(MAX_SEARCH_METADATA_CHARS),
                                    album = rawResult.album ?: safeAlbum?.take(MAX_SEARCH_METADATA_CHARS),
                                    matchScorePercent = LyricsMatchScorer.percent(
                                        queryTitle = safeTitle,
                                        queryArtist = safeArtist,
                                        queryAlbum = safeAlbum,
                                        queryDurationMs = durationMs,
                                        result = rawResult,
                                    ),
                                )
                            }
                            if (parsedCandidates.isNotEmpty()) parsedCandidates
                            else fetchSingleResult(source, safeTitle, safeArtist, primaryArtist, normalizedArtist, durationMs, safeAlbum)
                        } else {
                            // Try searchLyrics first (multi-result) for extensions that support it.
                            val ext = com.music.bitchord.feature.lyrics.manager.LyricsExtensionManager.getExtension(source.id)
                            if (ext != null && ext.scriptFile.exists()) {
                                val searchJson = runCatching {
                                    com.music.bitchord.feature.lyrics.engine.LyricsExtensionExecutor.searchLyrics(
                                        extensionId = ext.id,
                                        scriptFile = ext.scriptFile,
                                        title = safeTitle,
                                        artist = primaryArtist.ifBlank { normalizedArtist },
                                        album = safeAlbum,
                                    )
                                }.getOrNull()

                                val parsed = if (!searchJson.isNullOrBlank()) {
                                    parseExtensionSearchResults(searchJson, source.label)
                                } else emptyList()

                                if (parsed.isNotEmpty()) {
                                    parsed
                                } else {
                                    // Fallback: use getLyrics for a single result
                                    fetchSingleResult(source, safeTitle, safeArtist, primaryArtist, normalizedArtist, durationMs, safeAlbum)
                                }
                            } else {
                                fetchSingleResult(source, safeTitle, safeArtist, primaryArtist, normalizedArtist, durationMs, safeAlbum)
                            }
                        }
                    }
                }
            }

            jobs.forEach { job ->
                val items = runCatching { job.await() }.getOrDefault(emptyList())
                results.addAll(items.take(MAX_SEARCH_RESULTS_PER_PROVIDER))
            }
        }

        results.map { item ->
            item.copy(
                syncedLyrics = item.syncedLyrics?.let(LyricsRepository::convertListedTraditionalText),
                plainLyrics = item.plainLyrics?.let(LyricsRepository::convertListedTraditionalText),
            )
        }
    }

    /**
     * Fallback path: calls [LyricsRepository.fetch] (getLyrics) and wraps
     * the single result into a one-element list for the search results dialog.
     */
    private suspend fun fetchSingleResult(
        source: LyricsSource,
        title: String,
        artist: String,
        primaryArtist: String,
        normalizedArtist: String,
        durationMs: Long,
        album: String?,
    ): List<LyricsSearchResultItem> {
        val lines = runCatching {
            LyricsRepository.fetch(
                source = source,
                videoId = "",
                title = title,
                artist = primaryArtist.ifBlank { normalizedArtist },
                durationMs = durationMs,
                album = album,
            )
        }.getOrNull()?.let { fetched ->
            // The single-result fallback used by manual search must use the
            // same source options as the normal repository lookup path.
            LyricsRepository.applySourceDisplayOptions(source, fetched, title, artist)
        }
        return if (!lines.isNullOrEmpty()) {
            val syncedLyrics = lines.toLrc().takeIf { it.length <= MAX_SEARCH_LYRICS_CHARS } ?: return emptyList()
            val plainLyrics = lines.joinToString("\n") { it.text }
                .takeIf { it.length <= MAX_SEARCH_LYRICS_CHARS }
            listOf(
                LyricsSearchResultItem(
                    id = "${source.id}_${System.currentTimeMillis()}",
                    title = title.take(MAX_SEARCH_METADATA_CHARS),
                    artist = artist.take(MAX_SEARCH_METADATA_CHARS),
                    album = album?.take(MAX_SEARCH_METADATA_CHARS),
                    durationSeconds = (durationMs / 1000).toInt(),
                    provider = source.label,
                    syncedLyrics = syncedLyrics,
                    plainLyrics = plainLyrics,
                )
            )
        } else emptyList()
    }

    /**
     * Parses the JSON array returned by [LyricsExtensionExecutor.searchLyrics].
     *
     * Each element is expected to have:
     * `{ id, title, artist, album?, durationSeconds?, provider?,
     *    syncedLyrics?, plainLyrics? }`
     */
    private fun parseExtensionSearchResults(
        jsonString: String,
        fallbackProvider: String,
    ): List<LyricsSearchResultItem> = runCatching {
        if (jsonString.length > MAX_EXTENSION_SEARCH_RESPONSE_CHARS) return emptyList()
        val array = json.parseToJsonElement(jsonString) as? JsonArray ?: return emptyList()
        array.take(MAX_SEARCH_RESULTS_PER_PROVIDER).mapNotNull { element ->
            val obj = element as? JsonObject ?: return@mapNotNull null
            val id = obj["id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            val synced = obj["syncedLyrics"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
            val plain = obj["plainLyrics"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
            if (synced == null && plain == null) return@mapNotNull null
            if (synced?.length?.let { it > MAX_SEARCH_LYRICS_CHARS } == true ||
                plain?.length?.let { it > MAX_SEARCH_LYRICS_CHARS } == true
            ) return@mapNotNull null
            if (synced?.contains("Wob gopini", ignoreCase = true) == true || plain?.contains("Wob gopini", ignoreCase = true) == true) {
                return@mapNotNull null
            }

            LyricsSearchResultItem(
                id = id.take(MAX_SEARCH_METADATA_CHARS),
                title = obj["title"]?.jsonPrimitive?.contentOrNull.orEmpty().take(MAX_SEARCH_METADATA_CHARS),
                artist = obj["artist"]?.jsonPrimitive?.contentOrNull.orEmpty().take(MAX_SEARCH_METADATA_CHARS),
                album = obj["album"]?.jsonPrimitive?.contentOrNull?.take(MAX_SEARCH_METADATA_CHARS),
                durationSeconds = obj["durationSeconds"]?.jsonPrimitive?.contentOrNull?.toIntOrNull() ?: 0,
                provider = obj["provider"]?.jsonPrimitive?.contentOrNull?.take(MAX_SEARCH_METADATA_CHARS)
                    ?: fallbackProvider.take(MAX_SEARCH_METADATA_CHARS),
                syncedLyrics = synced,
                plainLyrics = plain,
            )
        }
    }.getOrDefault(emptyList())

    private fun searchLrcLib(title: String, artist: String, album: String?): List<LyricsSearchResultItem> {
        val primaryArtist = cleanArtistForSearch(artist)
        val normalizedArtist = if (artist.contains(";")) artist.replace(";", ",").trim() else artist.trim()
        val direct = executeLrcLibSearch(title, normalizedArtist, album)
        if (direct.isNotEmpty()) return direct

        if (primaryArtist.isNotBlank() && !primaryArtist.equals(normalizedArtist, ignoreCase = true)) {
            return executeLrcLibSearch(title, primaryArtist, album)
        }
        return emptyList()
    }

    private fun executeLrcLibSearch(title: String, artist: String, album: String?): List<LyricsSearchResultItem> {
        return runCatching {
            val builder = "https://lrclib.net/api/search".toHttpUrl().newBuilder()
            if (title.isNotBlank()) builder.addQueryParameter("track_name", title.trim())
            if (artist.isNotBlank()) builder.addQueryParameter("artist_name", artist.trim())
            if (!album.isNullOrBlank()) builder.addQueryParameter("album_name", album.trim())
            val url = builder.build()

            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "BitChord (https://github.com/bitchord)")
                .build()

            Http.lyricsClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return emptyList()
                val body = Http.readBoundedUtf8(response.body, 2 * 1024 * 1024) ?: return emptyList()
                val hits = json.parseToJsonElement(body) as? JsonArray ?: return emptyList()

                hits.take(MAX_SEARCH_RESULTS_PER_PROVIDER).mapNotNull { element ->
                    val obj = element as? JsonObject ?: return@mapNotNull null
                    val id = obj["id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                    val track = obj["trackName"]?.jsonPrimitive?.contentOrNull ?: title
                    val art = obj["artistName"]?.jsonPrimitive?.contentOrNull ?: artist
                    val alb = obj["albumName"]?.jsonPrimitive?.contentOrNull
                    val duration = obj["duration"]?.jsonPrimitive?.doubleOrNull?.toInt() ?: 0
                    val synced = obj["syncedLyrics"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                    val plain = obj["plainLyrics"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }

                    if (synced == null && plain == null) return@mapNotNull null
                    if (synced?.length?.let { it > MAX_SEARCH_LYRICS_CHARS } == true ||
                        plain?.length?.let { it > MAX_SEARCH_LYRICS_CHARS } == true
                    ) return@mapNotNull null

                    LyricsSearchResultItem(
                        id = "lrclib_${id.take(MAX_SEARCH_METADATA_CHARS)}",
                        title = track.take(MAX_SEARCH_METADATA_CHARS),
                        artist = art.take(MAX_SEARCH_METADATA_CHARS),
                        album = alb?.take(MAX_SEARCH_METADATA_CHARS),
                        durationSeconds = duration,
                        provider = "LRCLIB",
                        syncedLyrics = synced,
                        plainLyrics = plain,
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun readEmbeddedLyrics(context: Context, song: Song): String {
        return runCatching {
            val pfd = openFileDescriptor(context, song, "r") ?: return ""
            pfd.use { desc ->
                if (isWaveSong(song)) {
                    WavId3Lyrics.read(desc.fileDescriptor)?.let { return it }
                }
                val metadata = TagLib.getMetadata(desc.dup().detachFd(), false)
                val props = metadata?.propertyMap.orEmpty()
                props[WORD_LYRICS_FIELD]?.firstOrNull()
                    ?: props["LYRICS"]?.firstOrNull()
                    ?: props["UNSYNCEDLYRICS"]?.firstOrNull()
                    ?: ""
            }
        }.getOrDefault("")
    }

    /** Collect both the app's word-timed tag and the standard lyrics tag for full-text search. */
    private fun readSearchableEmbeddedLyrics(context: Context, song: Song): String = runCatching {
        val pfd = openFileDescriptor(context, song, "r") ?: return ""
        pfd.use { desc ->
            if (isWaveSong(song)) {
                WavId3Lyrics.readFields(desc.fileDescriptor)?.let { fields ->
                    val lyrics = listOfNotNull(fields.enhanced, fields.standard)
                        .filter(String::isNotBlank)
                        .distinct()
                        .joinToString("\n")
                    if (lyrics.isNotBlank()) return@use lyrics
                }
            }
            val properties = TagLib.getMetadata(desc.dup().detachFd(), false)?.propertyMap.orEmpty()
            listOf(WORD_LYRICS_FIELD, "LYRICS", "UNSYNCEDLYRICS")
                .flatMap { properties[it].orEmpty().asList() }
                .filter(String::isNotBlank)
                .distinct()
                .joinToString("\n")
        }
    }.getOrDefault("")

    private fun saveEmbeddedLyrics(context: Context, song: Song, lyricsText: String): Boolean {
        val trimmedLyrics = lyricsText.trim()
        val enhancedLines = EnhancedLrc.parse(trimmedLyrics)
            .takeIf { lines -> lines.any { it.isWordSynced || it.background?.isWordSynced == true } }
        val plainLyrics = enhancedLines?.toLrc() ?: trimmedLyrics

        // WAV has no RIFF INFO lyrics property. TagLib's generic property map
        // can report a successful write while dropping LYRICS, so store WAV
        // lyrics in the format's standard ID3 RIFF chunk instead.
        if (isWaveSong(song)) {
            return saveWaveEmbeddedLyrics(
                context = context,
                song = song,
                original = trimmedLyrics,
                standard = plainLyrics.takeIf(String::isNotBlank),
                enhanced = trimmedLyrics.takeIf { enhancedLines != null },
            )
        }

        return try {
            // TagLib can report success while a container silently drops an
            // unknown user field. Verify both fields after closing the writer;
            // when that format cannot retain BITCHORD_LYRICS, put the original
            // A2 text in its supported LYRICS field as a lossless fallback.
            val wrotePreferred = writeEmbeddedLyricsProperties(
                context = context,
                song = song,
                lyrics = trimmedLyrics.takeIf(String::isNotBlank)?.let { plainLyrics },
                enhancedLyrics = trimmedLyrics.takeIf { enhancedLines != null },
            )
            val savedProperties = if (wrotePreferred) readEmbeddedProperties(context, song) else null
            val standardLyrics = savedProperties?.propertyValue("LYRICS")
                ?: savedProperties?.propertyValue("UNSYNCEDLYRICS")
            val preferredVerified = when {
                trimmedLyrics.isBlank() -> wrotePreferred &&
                    savedProperties?.propertyValue("LYRICS").isNullOrBlank() &&
                    savedProperties?.propertyValue("UNSYNCEDLYRICS").isNullOrBlank() &&
                    savedProperties?.propertyValue(WORD_LYRICS_FIELD).isNullOrBlank()
                enhancedLines != null -> wrotePreferred &&
                    standardLyrics == plainLyrics &&
                    savedProperties?.propertyValue(WORD_LYRICS_FIELD) == trimmedLyrics
                else -> wrotePreferred && standardLyrics == trimmedLyrics
            }

            if (preferredVerified) {
                scanLyricsFile(context, song)
                true
            } else if (enhancedLines != null) {
                Log.w(TAG, "Enhanced lyrics did not round-trip in the custom tag; retrying in the standard lyrics field")
                val wroteFallback = writeEmbeddedLyricsProperties(
                    context = context,
                    song = song,
                    lyrics = trimmedLyrics,
                    enhancedLyrics = null,
                )
                val fallbackLyrics = if (wroteFallback) {
                    readEmbeddedProperties(context, song)?.propertyValue("LYRICS")
                } else null
                val fallbackVerified = fallbackLyrics == trimmedLyrics &&
                    EnhancedLrc.parse(fallbackLyrics.orEmpty()).any {
                        it.isWordSynced || it.background?.isWordSynced == true
                    }
                if (fallbackVerified) {
                    scanLyricsFile(context, song)
                    true
                } else {
                    Log.e(TAG, "Enhanced lyrics could not be verified after embedded save")
                    false
                }
            } else {
                Log.e(TAG, "Lyrics could not be verified after embedded save")
                false
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Log.e(TAG, "Failed to save embedded lyrics", error)
            false
        }
    }

    private fun saveWaveEmbeddedLyrics(
        context: Context,
        song: Song,
        original: String,
        standard: String?,
        enhanced: String?,
    ): Boolean = try {
        val wrote = openFileDescriptor(context, song, "rw")?.use { descriptor ->
            WavId3Lyrics.write(descriptor.fileDescriptor, standard, enhanced)
        } ?: false
        if (!wrote) {
            Log.e(TAG, "WAV ID3 lyrics could not be written")
            return false
        }

        val saved = openFileDescriptor(context, song, "r")?.use { descriptor ->
            WavId3Lyrics.readFields(descriptor.fileDescriptor)
        }
        val verified = when {
            original.isBlank() -> saved == null
            enhanced != null -> saved?.let { it.standard == standard && it.enhanced == enhanced } == true
            else -> saved?.let { it.standard == original && it.enhanced.isNullOrBlank() } == true
        }
        if (!verified) {
            Log.e(TAG, "WAV ID3 lyrics did not round-trip")
            false
        } else {
            scanLyricsFile(context, song)
            true
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Log.e(TAG, "Failed to save embedded lyrics to WAV", error)
        false
    }

    private fun isWaveSong(song: Song): Boolean {
        fun hasWavExtension(value: String?): Boolean {
            if (value.isNullOrBlank()) return false
            val withoutQuery = value.substringBefore('?').substringBefore('#')
            return withoutQuery.endsWith(".wav", ignoreCase = true)
        }
        return hasWavExtension(song.localPath) ||
            hasWavExtension(song.localUri) ||
            hasWavExtension(song.videoId)
    }

    private fun writeEmbeddedLyricsProperties(
        context: Context,
        song: Song,
        lyrics: String?,
        enhancedLyrics: String?,
    ): Boolean {
        return try {
            val pfd = openFileDescriptor(context, song, "rw") ?: return false
            pfd.use { desc ->
                // Never turn an unreadable file's tags into an empty map.
                // Saving that map would erase every existing text property.
                val metadata = TagLib.getMetadata(desc.dup().detachFd(), false)
                    ?: run {
                        Log.e(TAG, "Could not read existing tags; refusing to replace the metadata map")
                        return false
                    }
                val properties = metadata.propertyMap
                val map = hashMapOf<String, Array<String>>().apply { putAll(properties) }
                map.removeProperty("LYRICS")
                map.removeProperty("UNSYNCEDLYRICS")
                map.removeProperty(WORD_LYRICS_FIELD)
                if (!lyrics.isNullOrBlank()) map["LYRICS"] = arrayOf(lyrics)
                if (!enhancedLyrics.isNullOrBlank()) map[WORD_LYRICS_FIELD] = arrayOf(enhancedLyrics)

                val cleanedMap = map
                    .filterValues { it.isNotEmpty() }
                    .mapValuesTo(hashMapOf()) { it.value }
                val saved = TagLib.savePropertyMap(desc.dup().detachFd(), cleanedMap)
                if (!saved) Log.w(TAG, "TagLib rejected embedded lyrics metadata")
                saved
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Log.e(TAG, "TagLib failed writing embedded lyrics metadata", error)
            false
        }
    }

    private fun readEmbeddedProperties(context: Context, song: Song): Map<String, Array<String>>? {
        return try {
            val pfd = openFileDescriptor(context, song, "r") ?: return null
            pfd.use { desc ->
                TagLib.getMetadata(desc.dup().detachFd(), false)?.propertyMap
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Log.w(TAG, "Could not verify embedded lyrics metadata", error)
            null
        }
    }

    private fun Map<String, Array<String>>.propertyValue(name: String): String? =
        entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value?.firstOrNull()

    private fun MutableMap<String, Array<String>>.removeProperty(name: String) {
        keys.filter { it.equals(name, ignoreCase = true) }.toList().forEach(::remove)
    }

    private fun scanLyricsFile(context: Context, song: Song) {
        val path = resolveFilePath(context, song)
        if (!path.isNullOrBlank()) {
            android.media.MediaScannerConnection.scanFile(context, arrayOf(path), null, null)
        }
    }

    private fun readFileLyrics(context: Context, song: Song): String {
        val filePath = resolveFilePath(context, song) ?: return ""
        val audioFile = File(filePath)
        val lrcFile = File(audioFile.parentFile ?: return "", "${audioFile.nameWithoutExtension}.lrc")
        if (!lrcFile.isFile || lrcFile.length() !in 1..MAX_LOCAL_LYRICS_BYTES.toLong()) return ""
        return runCatching {
            lrcFile.inputStream().use { input ->
                val output = ByteArrayOutputStream(minOf(lrcFile.length().toInt(), 8 * 1024))
                val buffer = ByteArray(8 * 1024)
                var total = 0
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    total += count
                    if (total > MAX_LOCAL_LYRICS_BYTES) return ""
                    output.write(buffer, 0, count)
                }
                output.toByteArray().toString(Charsets.UTF_8)
            }
        }.getOrDefault("")
    }

    private fun saveFileLyrics(context: Context, song: Song, lyricsText: String): Boolean {
        val filePath = resolveFilePath(context, song) ?: return false
        val audioFile = File(filePath)
        val lrcFile = File(audioFile.parentFile ?: return false, "${audioFile.nameWithoutExtension}.lrc")
        return runCatching {
            if (lyricsText.isBlank()) {
                if (lrcFile.exists()) lrcFile.delete() else true
            } else {
                lrcFile.writeText(lyricsText.trim())
                true
            }
        }.getOrDefault(false)
    }

    private fun readDownloadedLyrics(context: Context, song: Song): String {
        return downloadedCache[song.videoId] ?: run {
            val sidecar = EmbeddedLyrics.sidecar(song.localPath)
            sidecar.orEmpty()
        }
    }

    private fun saveDownloadedLyrics(song: Song, lyricsText: String): Boolean {
        downloadedCache[song.videoId] = lyricsText
        return true
    }

    private fun getUriForSong(song: Song): Uri? {
        val raw = song.localUri ?: song.videoId
        return when {
            raw.startsWith("content://") || raw.startsWith("file://") -> Uri.parse(raw)
            !song.localPath.isNullOrBlank() -> Uri.fromFile(File(song.localPath))
            else -> null
        }
    }

    private fun searchableLyricsCacheIdentity(song: Song): String = buildString {
        append(song.localUri.orEmpty())
        append('\u0000')
        append(song.videoId)
        append('\u0000')
        append(song.localPath.orEmpty())
        append('\u0000')
        append(song.localDateModifiedSeconds ?: 0L)
    }

    private fun searchableLyricsCacheKey(song: Song): String = buildString {
        val audioFile = song.localPath?.let(::File)
        val lyricsFile = audioFile?.let { file ->
            file.parentFile?.let { parent -> File(parent, "${file.nameWithoutExtension}.lrc") }
        }
        append(searchableLyricsCacheIdentity(song))
        append('\u0000')
        append(audioFile?.lastModified() ?: 0L)
        append(':')
        append(audioFile?.length() ?: 0L)
        append('\u0000')
        append(lyricsFile?.lastModified() ?: 0L)
        append(':')
        append(lyricsFile?.length() ?: 0L)
    }

    private fun invalidateSearchableLyrics(song: Song) {
        synchronized(searchCacheLock) {
            val prefix = searchableLyricsCacheIdentity(song) + '\u0000'
            val iterator = searchableLyricsCache.entries.iterator()
            while (iterator.hasNext()) {
                val entry = iterator.next()
                if (entry.key.startsWith(prefix)) {
                    searchableLyricsCacheChars = (searchableLyricsCacheChars - entry.value.length).coerceAtLeast(0)
                    iterator.remove()
                }
            }
        }
    }

    private fun openFileDescriptor(context: Context, song: Song, mode: String): ParcelFileDescriptor? {
        val uri = getUriForSong(song)
        if (uri != null) {
            val pfd = runCatching {
                if (uri.scheme == "file") {
                    val file = File(uri.path ?: return null)
                    val pfdMode = if (mode.contains("w")) {
                        ParcelFileDescriptor.MODE_READ_WRITE
                    } else {
                        ParcelFileDescriptor.MODE_READ_ONLY
                    }
                    ParcelFileDescriptor.open(file, pfdMode)
                } else {
                    context.contentResolver.openFileDescriptor(uri, mode)
                }
            }.getOrNull()
            if (pfd != null) return pfd
        }

        val path = resolveFilePath(context, song)
        if (!path.isNullOrBlank()) {
            val file = File(path)
            if (file.exists()) {
                return runCatching {
                    val pfdMode = if (mode.contains("w")) {
                        ParcelFileDescriptor.MODE_READ_WRITE
                    } else {
                        ParcelFileDescriptor.MODE_READ_ONLY
                    }
                    ParcelFileDescriptor.open(file, pfdMode)
                }.getOrNull()
            }
        }
        return null
    }

    private fun resolveFilePath(context: Context, song: Song): String? {
        if (!song.localPath.isNullOrBlank() && File(song.localPath).exists()) {
            return song.localPath
        }
        val uri = getUriForSong(song) ?: return null
        if (uri.scheme == "file") return uri.path
        if (uri.scheme != "content") return null
        return runCatching {
            val proj = arrayOf(MediaStore.Audio.Media.DATA)
            context.contentResolver.query(uri, proj, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                    if (idx != -1) cursor.getString(idx) else null
                } else null
            }
        }.getOrNull()
    }
}
