package com.music.bitchord.feature.lyricseditor.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.music.bitchord.R
import com.music.bitchord.data.lyrics.LyricsSource
import com.music.bitchord.data.lyrics.CtcForcedLyricsAligner
import com.music.bitchord.data.lyrics.LyricsTimestampRemoval
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.durationMillis
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.lyrics.LyricsStrictness
import com.music.bitchord.data.lyrics.providers.NativeLyricsProviders
import com.music.bitchord.feature.lyricseditor.data.LocalLyricsManager
import com.music.bitchord.feature.lyricseditor.data.LyricsHistoryRevision
import com.music.bitchord.feature.lyricseditor.data.LyricsHistoryStore
import com.music.bitchord.feature.lyricseditor.domain.model.LyricsEditorSource
import com.music.bitchord.feature.lyricseditor.domain.model.LyricsMatchScorer
import com.music.bitchord.feature.lyricseditor.domain.model.LyricsSearchResultItem
import com.music.bitchord.feature.lyricseditor.ui.components.LyricsSelectionMode
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.Job
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class AutoSyncStage { FetchingLyrics, DownloadingModel, DecodingAudio, Aligning }
data class AutoSyncProgress(val stage: AutoSyncStage, val percent: Int? = null)

class LyricsEditorViewModel(app: Application) : AndroidViewModel(app) {

    private val _selectedSource = MutableStateFlow(LyricsEditorSource.Embedded)
    val selectedSource: StateFlow<LyricsEditorSource> = _selectedSource.asStateFlow()

    private val _currentText = MutableStateFlow("")
    val currentText: StateFlow<String> = _currentText.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _candidateResult = MutableStateFlow<LocalLyricsManager.DownloadedLyricsResult?>(null)
    val candidateResult: StateFlow<LocalLyricsManager.DownloadedLyricsResult?> = _candidateResult.asStateFlow()

    private val _searchResults = MutableStateFlow<List<LyricsSearchResultItem>>(emptyList())
    val searchResults: StateFlow<List<LyricsSearchResultItem>> = _searchResults.asStateFlow()

    private val _isSearchingResults = MutableStateFlow(false)
    val isSearchingResults: StateFlow<Boolean> = _isSearchingResults.asStateFlow()

    private val _autoSyncProgress = MutableStateFlow<AutoSyncProgress?>(null)
    val autoSyncProgress: StateFlow<AutoSyncProgress?> = _autoSyncProgress.asStateFlow()

    private val _history = MutableStateFlow<List<LyricsHistoryRevision>>(emptyList())
    val history: StateFlow<List<LyricsHistoryRevision>> = _history.asStateFlow()

    private val _saveResult = MutableSharedFlow<Boolean>()
    val saveResult: SharedFlow<Boolean> = _saveResult.asSharedFlow()

    private val _toastMessage = MutableSharedFlow<String>()
    val toastMessage: SharedFlow<String> = _toastMessage.asSharedFlow()

    private val originalLyricsMap = mutableMapOf<LyricsEditorSource, String>()
    private val editedLyricsMap = mutableMapOf<LyricsEditorSource, String>()
    private var activeSong: Song? = null
    private var autoSyncJob: Job? = null
    private var autoSyncToken: Any? = null

    var lastSearchTitle: String? = null
        private set
    var lastSearchArtist: String? = null
        private set
    var lastSearchAlbum: String? = null
        private set
    var lastSearchProviders: Set<LyricsSource>? = null
        private set
    var lastSearchStrictness: LyricsStrictness? = null
        private set

    private var lyricsSearchJob: Job? = null
    private var lyricsSearchGeneration = 0

    fun loadSong(song: Song) {
        if (activeSong?.videoId != song.videoId) {
            clearSearchResults()
            lastSearchTitle = null
            lastSearchArtist = null
            lastSearchAlbum = null
            lastSearchProviders = null
            lastSearchStrictness = null
        }
        activeSong = song
        viewModelScope.launch {
            _isLoading.value = true
            originalLyricsMap.clear()
            editedLyricsMap.clear()

            for (source in LyricsEditorSource.entries) {
                val text = LocalLyricsManager.readLyrics(getApplication(), song, source)
                originalLyricsMap[source] = text
                editedLyricsMap[source] = text
                if (text.isNotBlank()) {
                    withContext(Dispatchers.IO) { LyricsHistoryStore.record(getApplication(), song, source, text) }
                }
            }

            if (activeSong?.videoId != song.videoId) return@launch
            _currentText.value = editedLyricsMap[_selectedSource.value].orEmpty()
            _history.value = withContext(Dispatchers.IO) {
                LyricsHistoryStore.read(getApplication(), song, _selectedSource.value)
            }
            _isLoading.value = false
        }
    }

    fun selectSource(source: LyricsEditorSource) {
        // Save currently active text into map before switching
        editedLyricsMap[_selectedSource.value] = _currentText.value
        _selectedSource.value = source
        _currentText.value = editedLyricsMap[source].orEmpty()
        val song = activeSong ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val revisions = LyricsHistoryStore.read(getApplication(), song, source)
            _history.value = revisions
        }
    }

    /** Copies a previous saved revision into the editor; it still needs an explicit save. */
    fun restoreHistoryRevision(revision: LyricsHistoryRevision) {
        _currentText.value = revision.text
        editedLyricsMap[_selectedSource.value] = revision.text
    }

    fun updateText(text: String) {
        _currentText.value = text
        editedLyricsMap[_selectedSource.value] = text
    }

    fun undoChanges() {
        val original = originalLyricsMap[_selectedSource.value].orEmpty()
        _currentText.value = original
        editedLyricsMap[_selectedSource.value] = original
    }

    fun autoDownload(
        title: String,
        artist: String,
        album: String? = null,
        providers: Set<LyricsSource>? = null,
    ) {
        lastSearchTitle = title
        lastSearchArtist = artist
        lastSearchAlbum = album
        lastSearchProviders = providers

        viewModelScope.launch {
            _isLoading.value = true
            val sources = providers ?: AppSettings.lyricsSources.value
            val durationMs = activeSong?.durationMillis() ?: 0L
            val result = LocalLyricsManager.autoDownload(
                title = title,
                artist = artist,
                album = album,
                durationMs = durationMs,
                sources = sources,
            )
            _isLoading.value = false

            if (result.hasBoth) {
                _candidateResult.value = result
            } else if (!result.synced.isNullOrBlank()) {
                updateText(result.synced)
                _toastMessage.emit(getApplication<Application>().getString(R.string.lyrics_synced_loaded))
            } else if (!result.plain.isNullOrBlank()) {
                updateText(result.plain)
                _toastMessage.emit(getApplication<Application>().getString(R.string.lyrics_plain_loaded))
            } else {
                _toastMessage.emit(getApplication<Application>().getString(R.string.lyrics_not_found))
            }
        }
    }

    fun searchAllProviders(
        title: String,
        artist: String,
        album: String? = null,
        providers: Set<LyricsSource>,
        strictness: LyricsStrictness = LyricsStrictness.fromPreference(AppSettings.lyricsAutoStrictness.value),
    ) {
        lastSearchTitle = title
        lastSearchArtist = artist
        lastSearchAlbum = album
        lastSearchProviders = providers
        lastSearchStrictness = strictness

        lyricsSearchJob?.cancel()
        val generation = ++lyricsSearchGeneration
        _searchResults.value = emptyList()
        _isSearchingResults.value = true
        lyricsSearchJob = viewModelScope.launch {
            try {
                val durationMs = activeSong?.durationMillis() ?: 0L
                val characterSyncProvider = providers.firstOrNull { it.id == CHARACTER_SYNC_PROVIDER_ID }
                val regularProviders = providers.filterNot { it.id == CHARACTER_SYNC_PROVIDER_ID }.toSet()
                val queryArtist = artist.takeIf { strictness.useArtist }.orEmpty()
                val queryAlbum = album.takeIf { strictness.useAlbum }
                val queryDurationMs = durationMs.takeIf { strictness.useDuration } ?: 0L
                val ctcSong = activeSong?.takeIf { !it.localUri.isNullOrBlank() || !it.localPath.isNullOrBlank() }
                val includeModelCtc = AppSettings.ctcCharacterSearchEnabled.value && ctcSong != null

                fun score(items: List<LyricsSearchResultItem>): List<LyricsSearchResultItem> = items.map { item ->
                    item.copy(
                        matchScorePercent = item.matchScorePercent ?: LyricsMatchScorer.percent(
                            queryTitle = title,
                            queryArtist = queryArtist,
                            queryAlbum = queryAlbum,
                            queryDurationMs = queryDurationMs,
                            result = item,
                        ),
                    )
                }

                val items = LocalLyricsManager.searchAllProviders(
                    title = title,
                    artist = queryArtist,
                    album = queryAlbum,
                    durationMs = queryDurationMs,
                    providers = regularProviders,
                )
                if (generation == lyricsSearchGeneration) {
                    val lateResultSlots = (if (characterSyncProvider != null) 1 else 0) +
                        (if (includeModelCtc) 1 else 0)
                    _searchResults.value = score(items).asSequence()
                        .sortedByDescending { it.matchScorePercent ?: 0 }
                        .take((MAX_LYRICS_SEARCH_RESULTS - lateResultSlots).coerceAtLeast(0))
                        .toList()
                }

                // Character-sync generation can spend extra time finding its
                // plain lyric source. Return normal search matches first and
                // append this provider's result when that later search ends.
                if (characterSyncProvider != null && generation == lyricsSearchGeneration) {
                    val characterItems = try {
                        LocalLyricsManager.searchAllProviders(
                            title = title,
                            artist = queryArtist,
                            album = queryAlbum,
                            durationMs = queryDurationMs,
                            providers = setOf(characterSyncProvider),
                        )
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        emptyList()
                    }
                    if (generation == lyricsSearchGeneration && characterItems.isNotEmpty()) {
                        _searchResults.value = (_searchResults.value + score(characterItems))
                            .distinctBy { "${it.provider}:${it.id}" }
                            .take(MAX_LYRICS_SEARCH_RESULTS)
                    }
                }

                // Unlike Heuristic Sync, this uses the installed CTC model and
                // the track's own audio. Keep it as a separate, opt-in stage:
                // normal search results above are already visible while this
                // potentially long model download/decode/alignment runs.
                if (includeModelCtc && generation == lyricsSearchGeneration) {
                    val song = ctcSong ?: return@launch
                    val candidate = _searchResults.value
                        .sortedByDescending { it.matchScorePercent ?: 0 }
                        .firstNotNullOfOrNull { item ->
                            val raw = item.plainLyrics?.takeIf(String::isNotBlank)
                                ?: item.syncedLyrics?.takeIf(String::isNotBlank)
                                ?: return@firstNotNullOfOrNull null
                            val plain = LyricsTimestampRemoval.remove(raw).text.trim()
                            if (plain.isBlank()) null else item to plain
                        }
                    val candidateLyrics = candidate ?: try {
                        NativeLyricsProviders.fetchHeuristicSyncPlainLyrics(song.title, song.artist)
                            ?.let { LyricsTimestampRemoval.remove(it).text.trim() }
                            ?.takeIf(String::isNotBlank)
                            ?.let { null to it }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        null
                    }
                    if (candidateLyrics != null) {
                        val (sourceItem, plainLyrics) = candidateLyrics
                        val aligned = try {
                            CtcForcedLyricsAligner.generate(
                                context = getApplication(),
                                song = song,
                                plainLyrics = plainLyrics,
                                characterByCharacter = true,
                                onProgress = { _, _ -> },
                            )
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (error: Exception) {
                            if (generation == lyricsSearchGeneration) {
                                _toastMessage.emit(
                                    error.message?.takeIf(String::isNotBlank)
                                        ?: getApplication<Application>().getString(R.string.lyrics_ctc_character_search_failed),
                                )
                            }
                            null
                        }
                        if (!aligned.isNullOrBlank() && generation == lyricsSearchGeneration) {
                            val sourceId = sourceItem?.id ?: "fetched"
                            val ctcResult = LyricsSearchResultItem(
                                id = "ctc_model_${song.videoId}_$sourceId".take(200),
                                title = sourceItem?.title?.ifBlank { song.title } ?: song.title,
                                artist = sourceItem?.artist?.ifBlank { song.artist } ?: song.artist,
                                album = sourceItem?.album ?: song.albumName,
                                durationSeconds = (song.durationMillis() / 1_000L).toInt().coerceAtLeast(0),
                                provider = getApplication<Application>().getString(R.string.lyrics_ctc_character_search),
                                plainLyrics = plainLyrics,
                                syncedLyrics = aligned,
                                matchScorePercent = sourceItem?.matchScorePercent,
                            )
                            _searchResults.value = (_searchResults.value + ctcResult)
                                .distinctBy { "${it.provider}:${it.id}" }
                                .take(MAX_LYRICS_SEARCH_RESULTS)
                        }
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                if (generation == lyricsSearchGeneration) _searchResults.value = emptyList()
            } finally {
                if (generation == lyricsSearchGeneration) {
                    _isSearchingResults.value = false
                    lyricsSearchJob = null
                }
            }
        }
    }

    fun research(strictness: LyricsStrictness? = null) {
        val song = activeSong
        val title = lastSearchTitle ?: song?.title.orEmpty()
        val artist = lastSearchArtist ?: song?.artist.orEmpty()
        val album = lastSearchAlbum ?: song?.albumName
        val providers = lastSearchProviders ?: AppSettings.lyricsSources.value
        if (title.isNotBlank() || artist.isNotBlank()) {
            searchAllProviders(title, artist, album, providers, strictness ?: lastSearchStrictness
                ?: LyricsStrictness.fromPreference(AppSettings.lyricsAutoStrictness.value))
        }
    }

    fun clearSearchResults() {
        lyricsSearchGeneration++
        lyricsSearchJob?.cancel()
        lyricsSearchJob = null
        _searchResults.value = emptyList()
        _isSearchingResults.value = false
    }

    /** Generate timestamps for the untimed lyrics currently entered in the editor. */
    fun generateSyncedLyrics(song: Song, plainLyrics: String, characterByCharacter: Boolean = false) {
        if (autoSyncJob?.isActive == true) return
        val generationToken = Any()
        autoSyncToken = generationToken
        autoSyncJob = viewModelScope.launch {
            try {
                val embeddedLyrics = editedLyricsMap[LyricsEditorSource.Embedded].orEmpty()
                val sourceLyrics = plainLyrics.takeIf(String::isNotBlank)
                    ?: embeddedLyrics.takeIf(String::isNotBlank)
                    ?: run {
                        _autoSyncProgress.value = AutoSyncProgress(AutoSyncStage.FetchingLyrics)
                        NativeLyricsProviders.fetchHeuristicSyncPlainLyrics(
                            title = song.title,
                            artist = song.artist,
                        )?.takeIf(String::isNotBlank)
                    }
                    ?: throw IllegalStateException(
                        getApplication<Application>().getString(R.string.lyrics_auto_sync_source_lyrics_not_found),
                    )
                // Character-level CTC alignment expects only lyric glyphs.
                // Existing LRC and inline syllable stamps otherwise become
                // literal input characters and shift the generated alignment.
                val inputLyrics = if (characterByCharacter) {
                    LyricsTimestampRemoval.remove(sourceLyrics).text
                } else sourceLyrics
                if (inputLyrics.isBlank()) {
                    throw IllegalStateException(
                        getApplication<Application>().getString(R.string.lyrics_auto_sync_source_lyrics_not_found),
                    )
                }

                val synchronized = CtcForcedLyricsAligner.generate(
                    context = getApplication(),
                    song = song,
                    plainLyrics = inputLyrics,
                    characterByCharacter = characterByCharacter,
                ) { stage, percent ->
                    val uiStage = when (stage) {
                        CtcForcedLyricsAligner.Stage.DownloadingModel -> AutoSyncStage.DownloadingModel
                        CtcForcedLyricsAligner.Stage.DecodingAudio -> AutoSyncStage.DecodingAudio
                        CtcForcedLyricsAligner.Stage.Aligning -> AutoSyncStage.Aligning
                    }
                    _autoSyncProgress.value = AutoSyncProgress(uiStage, percent)
                }
                // CTC output is intended to be saved in the audio file's embedded lyrics.
                // Select that destination, but keep the existing explicit Save action so a
                // generated result never overwrites tags without the user's confirmation.
                selectSource(LyricsEditorSource.Embedded)
                updateText(synchronized)
                _toastMessage.emit(getApplication<Application>().getString(R.string.lyrics_auto_sync_complete))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _toastMessage.emit(
                    error.message?.takeIf(String::isNotBlank)
                        ?: getApplication<Application>().getString(R.string.lyrics_auto_sync_failed),
                )
            } finally {
                if (autoSyncToken === generationToken) {
                    _autoSyncProgress.value = null
                    autoSyncJob = null
                    autoSyncToken = null
                }
            }
        }
    }

    fun cancelAutoSync() {
        autoSyncJob?.cancel()
        _autoSyncProgress.value = null
    }

    fun applySearchResult(item: LyricsSearchResultItem) {
        lyricsSearchJob?.cancel()
        lyricsSearchJob = null
        _isSearchingResults.value = false
        if (item.hasSynced && item.hasPlain) {
            val candidate = LocalLyricsManager.DownloadedLyricsResult(
                plain = item.plainLyrics,
                synced = item.syncedLyrics,
            )
            if (AppSettings.autoSelectSyncedLyricsSearchResult.value) {
                _candidateResult.value = candidate
                applyCandidateSelection(LyricsSelectionMode.Synced)
                viewModelScope.launch {
                    _toastMessage.emit(getApplication<Application>().getString(R.string.lyrics_synced_loaded_from, item.provider))
                }
            } else {
                _candidateResult.value = candidate
            }
        } else if (item.hasSynced) {
            updateText(item.syncedLyrics!!)
            viewModelScope.launch {
                _toastMessage.emit(getApplication<Application>().getString(R.string.lyrics_synced_loaded_from, item.provider))
            }
        } else if (item.hasPlain) {
            updateText(item.plainLyrics!!)
            viewModelScope.launch {
                _toastMessage.emit(getApplication<Application>().getString(R.string.lyrics_plain_loaded_from, item.provider))
            }
        }
        // Do NOT call clearSearchResults() here: retain search results so user can switch or re-check.
    }

    fun downloadLyrics(title: String, artist: String) {
        autoDownload(title, artist)
    }

    fun applyCandidateSelection(mode: LyricsSelectionMode) {
        val candidate = _candidateResult.value ?: return
        val text = when (mode) {
            LyricsSelectionMode.Synced -> candidate.synced ?: candidate.plain
            LyricsSelectionMode.Plain -> candidate.plain ?: candidate.synced
        }
        if (!text.isNullOrBlank()) {
            updateText(text)
        }
        _candidateResult.value = null
    }

    fun dismissCandidateDialog() {
        _candidateResult.value = null
    }

    fun saveLyrics(song: Song) {
        viewModelScope.launch {
            _isSaving.value = true
            editedLyricsMap[_selectedSource.value] = _currentText.value
            val currentSource = _selectedSource.value
            val lyricsToSave = _currentText.value

            val success = LocalLyricsManager.saveLyrics(
                context = getApplication(),
                song = song,
                source = currentSource,
                lyricsText = lyricsToSave,
            )

            if (success) {
                originalLyricsMap[currentSource] = lyricsToSave
                withContext(Dispatchers.IO) {
                    LyricsHistoryStore.record(getApplication(), song, currentSource, lyricsToSave)
                    _history.value = LyricsHistoryStore.read(getApplication(), song, currentSource)
                }
            }

            _isSaving.value = false
            _saveResult.emit(success)
        }
    }

    private companion object {
        const val MAX_LYRICS_SEARCH_RESULTS = 300
        const val CHARACTER_SYNC_PROVIDER_ID = "ctc_align_character"
    }
}
