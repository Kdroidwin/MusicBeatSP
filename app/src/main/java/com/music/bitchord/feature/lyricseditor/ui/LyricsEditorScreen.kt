package com.music.bitchord.feature.lyricseditor.ui

import android.app.Activity
import android.app.SearchManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Forward5
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay5
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.music.bitchord.data.model.PLAYER_ART_PX
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.lyrics.LyricsSource
import com.music.bitchord.data.lyrics.LyricsTimestampRemoval
import com.music.bitchord.data.lyrics.LyricsStrictness
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.feature.lyricseditor.data.TimedFuriganaConverter
import com.music.bitchord.feature.lyrics.PlamoLyricsTranslation
import com.music.bitchord.R
import com.music.bitchord.feature.lyricseditor.domain.model.LyricsEditorSource
import com.music.bitchord.feature.lyricseditor.ui.components.LyricsDownloadDialog
import com.music.bitchord.feature.lyricseditor.ui.components.LyricsDownloadSheet
import com.music.bitchord.feature.lyricseditor.ui.components.LyricsEditorBottomBar
import com.music.bitchord.feature.lyricseditor.ui.components.LyricsEditorHeader
import com.music.bitchord.feature.lyricseditor.ui.components.LyricsEditorTopBar
import com.music.bitchord.feature.lyricseditor.ui.components.LyricsSearchResultsDialog
import com.music.bitchord.feature.lyricseditor.ui.components.LyricsSearchResultsSheet
import com.music.bitchord.feature.lyricseditor.ui.components.LyricsSelectorDialog
import com.music.bitchord.feature.lyricseditor.ui.components.LyricsSourcePillSelector
import com.music.bitchord.feature.lyricseditor.ui.viewmodel.AutoSyncStage
import com.music.bitchord.feature.lyricseditor.ui.viewmodel.LyricsEditorViewModel
import com.music.bitchord.feature.lyrics.manager.LyricsExtensionManager
import androidx.compose.ui.graphics.luminance
import com.music.bitchord.ui.theme.SystemBarIcons
import com.music.bitchord.ui.components.IosMenuShape
import com.music.bitchord.ui.components.IosMenuColors
import com.music.bitchord.ui.components.iosMenuPanel
import com.music.bitchord.ui.theme.rememberPlayerBackdropColorScheme
import com.music.bitchord.ui.theme.rememberSongArtworkUrl
import com.music.bitchord.ui.player.PlayerBackgroundThemeBackdrop
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun LyricsEditorScreen(
    song: Song,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LyricsEditorViewModel = viewModel(),
    onLyricsSaved: ((String) -> Unit)? = null,
    playbackPositionMs: Long = 0L,
    playbackDurationMs: Long = 0L,
    playbackIsPlaying: Boolean = false,
    onSyncPlaybackToggle: (() -> Unit)? = null,
    onSyncSeek: ((Long) -> Unit)? = null,
    onSyncPrevious: (() -> Unit)? = null,
    onSyncNext: (() -> Unit)? = null,
    openDownloadSheetOnLaunch: Boolean = false,
    autoSearchOnDownloadSheetLaunch: Boolean = false,
) {
    val baseColorScheme = MaterialTheme.colorScheme
    val usePlayerDesign by AppSettings.lyricsEditorUsesPlayerDesign.collectAsState()
    val playerColorScheme = if (usePlayerDesign) {
        rememberPlayerBackdropColorScheme(rememberSongArtworkUrl(song, PLAYER_ART_PX)) ?: baseColorScheme
    } else null
    Box(modifier.fillMaxSize()) {
        if (usePlayerDesign) {
            PlayerBackgroundThemeBackdrop(song = song, queue = emptyList(), modifier = Modifier.matchParentSize())
        }
        MaterialTheme(colorScheme = playerColorScheme ?: baseColorScheme) {
            LyricsEditorScreenContent(
                song = song,
                onBackClick = onBackClick,
                modifier = Modifier.fillMaxSize(),
                viewModel = viewModel,
                onLyricsSaved = onLyricsSaved,
                playbackPositionMs = playbackPositionMs,
                playbackDurationMs = playbackDurationMs,
                playbackIsPlaying = playbackIsPlaying,
                onSyncPlaybackToggle = onSyncPlaybackToggle,
                onSyncSeek = onSyncSeek,
                onSyncPrevious = onSyncPrevious,
                onSyncNext = onSyncNext,
                openDownloadSheetOnLaunch = openDownloadSheetOnLaunch,
                autoSearchOnDownloadSheetLaunch = autoSearchOnDownloadSheetLaunch,
                usePlayerDesign = usePlayerDesign,
            )
        }
    }
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun LyricsEditorScreenContent(
    song: Song,
    onBackClick: () -> Unit,
    modifier: Modifier,
    viewModel: LyricsEditorViewModel,
    onLyricsSaved: ((String) -> Unit)?,
    playbackPositionMs: Long,
    playbackDurationMs: Long,
    playbackIsPlaying: Boolean,
    onSyncPlaybackToggle: (() -> Unit)?,
    onSyncSeek: ((Long) -> Unit)?,
    onSyncPrevious: (() -> Unit)?,
    onSyncNext: (() -> Unit)?,
    openDownloadSheetOnLaunch: Boolean,
    autoSearchOnDownloadSheetLaunch: Boolean,
    usePlayerDesign: Boolean,
) {
    val isDarkTheme = MaterialTheme.colorScheme.background.luminance() < 0.5f
    SystemBarIcons(dark = !isDarkTheme)

    val context = LocalContext.current
    val useFiveSecondSeek by AppSettings.lyricsSyncFiveSecondSeek.collectAsState()
    val clipboardManager = remember {
        context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    }

    val selectedSource by viewModel.selectedSource.collectAsState()
    val currentText by viewModel.currentText.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val isSaving by viewModel.isSaving.collectAsState()
    val candidateResult by viewModel.candidateResult.collectAsState()
    val searchResults by viewModel.searchResults.collectAsState()
    val isSearchingResults by viewModel.isSearchingResults.collectAsState()
    val autoSyncProgress by viewModel.autoSyncProgress.collectAsState()
    val history by viewModel.history.collectAsState()

    val autoSearchForThisLaunch = remember(song.videoId, openDownloadSheetOnLaunch) {
        openDownloadSheetOnLaunch && autoSearchOnDownloadSheetLaunch
    }
    var showDownloadDialog by remember(song.videoId, openDownloadSheetOnLaunch) {
        mutableStateOf(openDownloadSheetOnLaunch && !autoSearchForThisLaunch)
    }
    var showSearchResultsDialog by remember(song.videoId, openDownloadSheetOnLaunch) {
        mutableStateOf(autoSearchForThisLaunch)
    }
    var searchStrictness by remember(song.videoId) {
        mutableStateOf(LyricsStrictness.fromPreference(AppSettings.lyricsAutoStrictness.value))
    }
    var showShiftTimestampsDialog by remember { mutableStateOf(false) }
    var showSetFirstTimestampDialog by remember { mutableStateOf(false) }
    var selectedSyncLineIndex by remember { mutableStateOf<Int?>(null) }
    var editingSyncLineIndex by remember { mutableStateOf<Int?>(null) }
    var proposedOrthography by remember { mutableStateOf<String?>(null) }
    var isCorrectingOrthography by remember { mutableStateOf(false) }
    val lyricsEditorScope = rememberCoroutineScope()
    var timestampInput by remember { mutableStateOf("[00:00.0]") }
    var shiftTimestampsForward by remember { mutableStateOf(true) }
    var selectedEditorTab by remember(song.videoId) { mutableStateOf(LyricsEditorTab.SIMPLE) }
    val syncMode = selectedEditorTab == LyricsEditorTab.SYNC
    val characterSyncMode = selectedEditorTab == LyricsEditorTab.CHARACTER_SYNC
    val historyMode = selectedEditorTab == LyricsEditorTab.HISTORY
    var textFieldValue by remember { mutableStateOf(TextFieldValue(currentText)) }

    val lineCount = remember(currentText) {
        currentText.lineSequence().filter { it.isNotBlank() }.count()
    }
    val syncLines = remember(textFieldValue.text) {
        textFieldValue.text.split('\n').mapIndexed { index, raw ->
            val trimmed = raw.trim()
            val timestamp = SYNC_STAMP.find(trimmed)?.value.orEmpty()
            val lyric = trimmed.replace(SYNC_PREFIX, "").trim()
            SyncEditorLine(
                index = index,
                raw = raw,
                lyric = lyric,
                timestamp = timestamp.removePrefix("[").removeSuffix("]"),
                isMetadata = lyric.isBlank() || lyric.startsWith("#") || lyric.matches(SYNC_METADATA),
            )
        }
    }
    val isTimeSynced = remember(currentText) {
        currentText.contains(Regex("""\[\d{1,3}:\d{2}"""))
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            viewModel.saveLyrics(song)
        } else {
            Toast.makeText(context, context.getString(R.string.lyrics_edit_permission_denied), Toast.LENGTH_SHORT).show()
        }
    }

    fun handleSave() {
        if (selectedSource == LyricsEditorSource.Embedded && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val uriStr = song.localUri ?: song.videoId
            val uri = if (uriStr.startsWith("content://")) Uri.parse(uriStr) else null
            if (uri != null) {
                val hasPerm = context.checkUriPermission(
                    uri,
                    Process.myPid(),
                    Process.myUid(),
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                ) == PackageManager.PERMISSION_GRANTED
                if (!hasPerm) {
                    val pendingIntent = runCatching {
                        MediaStore.createWriteRequest(context.contentResolver, listOf(uri))
                    }.getOrNull()
                    if (pendingIntent != null) {
                        permissionLauncher.launch(
                            IntentSenderRequest.Builder(pendingIntent.intentSender).build()
                        )
                        return
                    }
                }
            }
        }
        viewModel.saveLyrics(song)
    }

    fun searchLyricsOnWeb() {
        val query = AppSettings.lyricsWebSearchQuery.value
            .replace("{title}", song.title, ignoreCase = true)
            .replace("{artist}", song.artist, ignoreCase = true)
            .trim()
        if (query.isBlank()) return
        val webSearch = Intent(Intent.ACTION_WEB_SEARCH).apply {
            putExtra(SearchManager.QUERY, query)
        }
        runCatching { context.startActivity(webSearch) }.onFailure {
            Toast.makeText(context, R.string.lyrics_search_engine, Toast.LENGTH_SHORT).show()
        }
    }

    // Sync external currentText changes into TextFieldValue
    LaunchedEffect(currentText) {
        if (textFieldValue.text != currentText) {
            textFieldValue = TextFieldValue(
                text = currentText,
                selection = TextRange(currentText.length),
            )
        }
    }

    LaunchedEffect(song.videoId) {
        viewModel.loadSong(song)
        if (autoSearchForThisLaunch) {
            val availableProviders = AppSettings.lyricsSourceOrder.value
                .ifEmpty { LyricsExtensionManager.dynamicSources.value }
            val enabledProviders = AppSettings.lyricsSources.value
            val selectedProviders: Set<LyricsSource> = availableProviders
                .filter { it in enabledProviders }
                .ifEmpty { availableProviders }
                .toSet()
            viewModel.searchAllProviders(
                title = song.title,
                artist = song.artist,
                album = song.albumName,
                providers = selectedProviders,
                strictness = searchStrictness,
            )
        }
    }

    LaunchedEffect(Unit) {
        viewModel.saveResult.collect { success ->
            val message = context.getString(
                if (success) R.string.lyrics_saved_successfully else R.string.lyrics_save_failed,
            )
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            if (success) {
                onLyricsSaved?.invoke(currentText)
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.toastMessage.collect { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
    }

    fun applyTimestampEdit(updatedText: String?) {
        if (updatedText == null) {
            val message = if (LyricsTimestampEditor.hasTimestamps(textFieldValue.text)) {
                R.string.lyrics_timestamp_would_be_negative
            } else {
                R.string.lyrics_no_timestamps_found
            }
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            return
        }
        textFieldValue = TextFieldValue(updatedText, selection = TextRange(updatedText.length))
        viewModel.updateText(updatedText)
    }

    val isFileSource = selectedSource == LyricsEditorSource.File
    val syncSeekBackward: (() -> Unit)? = if (useFiveSecondSeek) {
        onSyncSeek?.let { seek -> { seek((playbackPositionMs - 5_000L).coerceAtLeast(0L)) } }
    } else onSyncPrevious
    val syncSeekForward: (() -> Unit)? = if (useFiveSecondSeek) {
        onSyncSeek?.let { seek ->
            {
                val nextPosition = playbackPositionMs + 5_000L
                seek(if (playbackDurationMs > 0L) nextPosition.coerceAtMost(playbackDurationMs) else nextPosition)
            }
        }
    } else onSyncNext

    Scaffold(
        topBar = {
            LyricsEditorTopBar(
                onBackClick = onBackClick,
                actions = {
                    if (syncMode || characterSyncMode) {
                        IconButton(onClick = { handleSave() }, enabled = !isLoading && !isSaving) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = stringResource(R.string.lyrics_sync_save),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                },
            )
        },
        bottomBar = {
            if (syncMode || characterSyncMode) {
                SyncPlaybackBar(
                    positionMs = playbackPositionMs,
                    durationMs = playbackDurationMs,
                    isPlaying = playbackIsPlaying,
                    enabled = !isLoading && !isSaving,
                    onPlayPause = { onSyncPlaybackToggle?.invoke() },
                    useFiveSecondSeek = useFiveSecondSeek,
                    onPrevious = syncSeekBackward,
                    onNext = syncSeekForward,
                    onSeek = { onSyncSeek?.invoke(it) },
                )
            } else if (!historyMode) LyricsEditorBottomBar(
                enabled = !isLoading && !isSaving && autoSyncProgress == null && !isCorrectingOrthography,
                onSearchClick = ::searchLyricsOnWeb,
                onDownloadClick = {
                    if (searchResults.isNotEmpty()) {
                        showSearchResultsDialog = true
                    } else {
                        showDownloadDialog = true
                    }
                },
                onSaveClick = {
                    handleSave()
                },
                onPasteClick = {
                    val clip = clipboardManager?.primaryClip
                    if (clip != null && clip.itemCount > 0) {
                        val pasteText = clip.getItemAt(0).text?.toString().orEmpty()
                        if (pasteText.isNotBlank()) {
                            textFieldValue = TextFieldValue(pasteText, selection = TextRange(pasteText.length))
                            viewModel.updateText(pasteText)
                            Toast.makeText(context, context.getString(R.string.lyrics_pasted_from_clipboard), Toast.LENGTH_SHORT).show()
                        }
                    }
                },
                onSelectAllClick = {
                    textFieldValue = textFieldValue.copy(
                        selection = TextRange(0, textFieldValue.text.length)
                    )
                },
                onUndoChangesClick = {
                    viewModel.undoChanges()
                    Toast.makeText(context, context.getString(R.string.lyrics_changes_undone), Toast.LENGTH_SHORT).show()
                },
                onInsertTimestampClick = {
                    val current = textFieldValue.text
                    val cursor = textFieldValue.selection.start.coerceIn(0, current.length)
                    val before = current.substring(0, cursor)
                    val after = current.substring(cursor)
                    val insert = if (before.isNotEmpty() && !before.endsWith("\n")) "\n[00:00.00]" else "[00:00.00]"
                    val newText = before + insert + after
                    val newCursor = cursor + insert.length
                    textFieldValue = TextFieldValue(newText, TextRange(newCursor))
                    viewModel.updateText(newText)
                },
                onClearAllClick = {
                    textFieldValue = TextFieldValue("")
                    viewModel.updateText("")
                    Toast.makeText(context, context.getString(R.string.lyrics_cleared), Toast.LENGTH_SHORT).show()
                },
                onRemoveTimestampsClick = {
                    val result = LyricsTimestampRemoval.remove(textFieldValue.text)
                    if (result.removedCount == 0) {
                        Toast.makeText(context, R.string.lyrics_editor_no_timestamps, Toast.LENGTH_SHORT).show()
                    } else {
                        textFieldValue = TextFieldValue(
                            result.text,
                            selection = TextRange(result.text.length),
                        )
                        viewModel.updateText(result.text)
                        Toast.makeText(
                            context,
                            context.getString(R.string.lyrics_editor_timestamps_removed, result.removedCount),
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                },
                onShiftTimestampsClick = {
                    timestampInput = "[00:00.0]"
                    showShiftTimestampsDialog = true
                },
                onSetFirstTimestampClick = {
                    timestampInput = "[00:00.0]"
                    showSetFirstTimestampDialog = true
                },
                onSearchEngineClick = ::searchLyricsOnWeb,
                onGenerateSyncedLyricsClick = {
                    viewModel.generateSyncedLyrics(song, textFieldValue.text)
                },
                onGenerateCharacterSyncedLyricsClick = {
                    viewModel.generateSyncedLyrics(song, textFieldValue.text, characterByCharacter = true)
                },
                onConvertTimedFuriganaClick = {
                    val converted = TimedFuriganaConverter.convert(textFieldValue.text)
                    if (converted.convertedCount == 0) {
                        Toast.makeText(context, R.string.lyrics_editor_no_timed_furigana, Toast.LENGTH_SHORT).show()
                    } else {
                        textFieldValue = TextFieldValue(
                            converted.text,
                            selection = TextRange(converted.text.length),
                        )
                        viewModel.updateText(converted.text)
                        Toast.makeText(
                            context,
                            context.getString(R.string.lyrics_editor_timed_furigana_converted, converted.convertedCount),
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                },
                onCorrectJapaneseOrthographyClick = {
                    val source = textFieldValue.text
                    if (source.isBlank()) {
                        Toast.makeText(context, R.string.lyrics_no_text_to_correct, Toast.LENGTH_SHORT).show()
                    } else {
                        lyricsEditorScope.launch {
                            isCorrectingOrthography = true
                            try {
                                if (!withContext(Dispatchers.IO) { PlamoLyricsTranslation.hasModel(context) }) {
                                    Toast.makeText(context, R.string.lyrics_translation_plamo_model_missing, Toast.LENGTH_LONG).show()
                                    return@launch
                                }
                                val result = PlamoLyricsTranslation.correctJapaneseOrthography(context, source)
                                if (result == null) {
                                    Toast.makeText(context, R.string.lyrics_correct_japanese_orthography_failed, Toast.LENGTH_LONG).show()
                                } else if (result == source) {
                                    Toast.makeText(context, R.string.lyrics_correct_japanese_orthography_unchanged, Toast.LENGTH_SHORT).show()
                                } else {
                                    proposedOrthography = result
                                }
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (_: Exception) {
                                Toast.makeText(context, R.string.lyrics_correct_japanese_orthography_failed, Toast.LENGTH_LONG).show()
                            } finally {
                                isCorrectingOrthography = false
                            }
                        }
                    }
                },
            )
        },
        containerColor = if (usePlayerDesign) Color.Transparent else MaterialTheme.colorScheme.background,
        modifier = modifier.imePadding(),
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Start,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    // Keep the outer and selected tab corners identical so the
                    // last tab does not leave a thin strip on its right edge.
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        LyricsEditorModeButton(
                            text = stringResource(R.string.lyrics_sync_simple),
                            selected = selectedEditorTab == LyricsEditorTab.SIMPLE,
                            enabled = !isLoading && !isSaving,
                            modifier = Modifier.weight(1f),
                            onClick = { selectedEditorTab = LyricsEditorTab.SIMPLE },
                        )
                        LyricsEditorModeButton(
                            text = stringResource(R.string.lyrics_sync_mode),
                            selected = syncMode,
                            enabled = !isLoading && !isSaving,
                            modifier = Modifier.weight(1f),
                            onClick = { selectedEditorTab = LyricsEditorTab.SYNC },
                        )
                        LyricsEditorModeButton(
                            text = stringResource(R.string.lyrics_sync_character_mode),
                            selected = characterSyncMode,
                            enabled = !isLoading && !isSaving,
                            modifier = Modifier.weight(1f),
                            onClick = { selectedEditorTab = LyricsEditorTab.CHARACTER_SYNC },
                        )
                        LyricsEditorModeButton(
                            text = stringResource(R.string.lyrics_history_tab),
                            selected = historyMode,
                            enabled = !isLoading && !isSaving,
                            modifier = Modifier.weight(1f),
                            onClick = { selectedEditorTab = LyricsEditorTab.HISTORY },
                        )
                    }
                }
            }

            if (!syncMode && !characterSyncMode && !historyMode) {
                LyricsEditorHeader(
                    song = song,
                    isLoading = isLoading,
                    lineCount = lineCount,
                    isTimeSynced = isTimeSynced,
                )

                LyricsSourcePillSelector(
                    selectedSource = selectedSource,
                    onSourceSelected = { source -> viewModel.selectSource(source) },
                    enabled = !isLoading && !isSaving,
                )
            }

            AnimatedVisibility(
                visible = isFileSource && !syncMode && !characterSyncMode && !historyMode,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(R.string.lyrics_companion_file_notice),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }

            // Modern Studio Lyrics Text Box
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = if (usePlayerDesign) Color.Transparent else MaterialTheme.colorScheme.surfaceContainerLow,
                border = if (usePlayerDesign) null else BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                ),
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Studio status bar
                    if (!syncMode && !characterSyncMode && !historyMode) Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Code,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = stringResource(R.string.lyrics_editor_workspace),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 11.5.sp,
                                ),
                            )
                        }

                        Text(
                            text = stringResource(R.string.lyrics_editor_content_counts, lineCount, textFieldValue.text.length),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                        )
                    }

                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
                        thickness = 1.dp,
                    )

                    if (historyMode) {
                        if (history.isEmpty()) {
                            androidx.compose.foundation.layout.Box(
                                modifier = Modifier.fillMaxSize().padding(24.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = stringResource(R.string.lyrics_history_empty),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        } else {
                            LazyColumn(Modifier.fillMaxSize()) {
                                itemsIndexed(history.asReversed(), key = { _, revision -> revision.id }) { _, revision ->
                                    Surface(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 5.dp),
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f),
                                    ) {
                                        Column(
                                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Text(
                                                text = remember(revision.savedAtMs) {
                                                    java.text.DateFormat.getDateTimeInstance().format(java.util.Date(revision.savedAtMs))
                                                },
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                            Text(
                                                text = revision.text.ifBlank { stringResource(R.string.lyrics_history_empty_revision) },
                                                maxLines = 3,
                                                overflow = TextOverflow.Ellipsis,
                                                style = MaterialTheme.typography.bodyMedium,
                                            )
                                            TextButton(
                                                onClick = {
                                                    viewModel.restoreHistoryRevision(revision)
                                                    selectedEditorTab = LyricsEditorTab.SIMPLE
                                                },
                                                enabled = !isSaving,
                                            ) {
                                                Text(stringResource(R.string.lyrics_history_restore))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else if (characterSyncMode) {
                        Column(Modifier.fillMaxSize()) {
                            Text(
                                text = stringResource(R.string.lyrics_character_sync_hint),
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            LazyColumn(Modifier.fillMaxSize()) {
                                itemsIndexed(syncLines, key = { _, line -> line.index }) { _, line ->
                                    val characters = remember(line.lyric) { inlineTimedCharacters(line.lyric) }
                                    Column(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = line.timestamp.ifBlank { "--:--.--" },
                                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                            Text(
                                                text = line.lyric.ifBlank { stringResource(R.string.lyrics_sync_not_lyric) },
                                                modifier = Modifier.padding(start = 10.dp),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (line.isMetadata) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f) else MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            itemsIndexed(characters, key = { index, _ -> "${line.index}:$index" }) { charIndex, character ->
                                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                    Text(
                                                        text = character.timestamp?.removePrefix("<")?.removeSuffix(">") ?: "—",
                                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                                        color = if (character.timestamp == null) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f) else MaterialTheme.colorScheme.primary,
                                                    )
                                                    Surface(
                                                        onClick = {
                                                            if (line.isMetadata || isSaving) return@Surface
                                                            val stamped = stampCharacter(line.raw, line.lyric, charIndex, playbackPositionMs)
                                                            val updatedLines = textFieldValue.text.split('\n').toMutableList()
                                                            if (line.index in updatedLines.indices) {
                                                                updatedLines[line.index] = stamped
                                                                val updatedText = updatedLines.joinToString("\n")
                                                                textFieldValue = TextFieldValue(updatedText, TextRange(updatedText.length))
                                                                viewModel.updateText(updatedText)
                                                            }
                                                        },
                                                        enabled = !line.isMetadata && !isSaving,
                                                        shape = RoundedCornerShape(8.dp),
                                                        color = if (character.timestamp == null) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.primaryContainer,
                                                    ) {
                                                        Text(
                                                            text = character.value,
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                                            style = MaterialTheme.typography.bodyMedium,
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.18f))
                                }
                            }
                        }
                    } else if (syncMode) {
                        Column(Modifier.fillMaxSize()) {
                            LazyColumn(Modifier.fillMaxSize()) {
                                itemsIndexed(syncLines, key = { _, line -> line.index }) { _, line ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .combinedClickable(
                                                enabled = !isSaving,
                                                onClick = {
                                                    if (!line.isMetadata) {
                                                        val stamped = stampLrcLine(line.raw, playbackPositionMs)
                                                        val updatedLines = textFieldValue.text.split('\n').toMutableList()
                                                        if (line.index in updatedLines.indices) {
                                                            updatedLines[line.index] = stamped
                                                            val updatedText = updatedLines.joinToString("\n")
                                                            textFieldValue = TextFieldValue(updatedText, TextRange(updatedText.length))
                                                            viewModel.updateText(updatedText)
                                                        }
                                                    }
                                                },
                                                onLongClick = { selectedSyncLineIndex = line.index },
                                            )
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Sync,
                                            contentDescription = null,
                                            tint = if (line.timestamp.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Text(
                                            text = line.timestamp.ifBlank { "--:--.--" },
                                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                                            color = if (line.timestamp.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(start = 8.dp),
                                        )
                                        Text(
                                            text = line.lyric.ifBlank { stringResource(R.string.lyrics_sync_not_lyric) },
                                            modifier = Modifier.weight(1f).padding(start = 12.dp),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = if (line.isMetadata) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f) else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        IconButton(
                                            onClick = {
                                                val timestampMs = parseLrcTime(line.timestamp)
                                                if (timestampMs != null) onSyncSeek?.invoke(timestampMs)
                                            },
                                            enabled = line.timestamp.isNotBlank() && onSyncSeek != null,
                                            modifier = Modifier.size(36.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.PlayArrow,
                                                contentDescription = stringResource(R.string.lyrics_sync_preview_line),
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        if (selectedSyncLineIndex == line.index) {
                                            val menuFill = MaterialTheme.colorScheme.surfaceContainerHigh
                                            val menuColors = IosMenuColors(
                                                dark = menuFill.luminance() < 0.5f,
                                                fill = menuFill,
                                                rim = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                                                label = MaterialTheme.colorScheme.onSurface,
                                                secondaryLabel = MaterialTheme.colorScheme.onSurfaceVariant,
                                                separator = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                                                pressed = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.65f),
                                            )
                                            DropdownMenu(
                                                expanded = true,
                                                onDismissRequest = { selectedSyncLineIndex = null },
                                                modifier = Modifier.iosMenuPanel(
                                                    colors = menuColors,
                                                    translucent = false,
                                                ),
                                                shape = IosMenuShape,
                                                containerColor = Color.Transparent,
                                                tonalElevation = 0.dp,
                                            ) {
                                                if (SYNC_STAMP.containsMatchIn(line.raw)) {
                                                    DropdownMenuItem(
                                                        text = { Text(stringResource(R.string.lyrics_sync_edit_line_timestamp), color = menuColors.label) },
                                                        leadingIcon = {
                                                            Icon(Icons.Rounded.Edit, contentDescription = null, tint = menuColors.secondaryLabel)
                                                        },
                                                        onClick = {
                                                            timestampInput = parseLrcTime(line.timestamp)
                                                                ?.let(::formatLrcTime)
                                                                ?.let { "[$it]" }
                                                                ?: "[00:00.00]"
                                                            editingSyncLineIndex = line.index
                                                            selectedSyncLineIndex = null
                                                        },
                                                    )
                                                }
                                                DropdownMenuItem(
                                                    text = { Text(stringResource(R.string.lyrics_sync_delete_line), color = menuColors.label) },
                                                    leadingIcon = {
                                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = menuColors.secondaryLabel)
                                                    },
                                                    onClick = {
                                                        selectedSyncLineIndex = null
                                                        val updatedLines = textFieldValue.text.split('\n').toMutableList()
                                                        if (line.index in updatedLines.indices) {
                                                            updatedLines.removeAt(line.index)
                                                            val updatedText = updatedLines.joinToString("\n")
                                                            textFieldValue = TextFieldValue(updatedText, TextRange(updatedText.length))
                                                            viewModel.updateText(updatedText)
                                                        }
                                                    },
                                                )
                                            }
                                        }
                                    }
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.18f))
                                }
                            }
                        }
                    } else {
                        TextField(
                            value = textFieldValue,
                            onValueChange = { newValue ->
                                textFieldValue = newValue
                                viewModel.updateText(newValue.text)
                            },
                            placeholder = {
                                Text(
                                    text = stringResource(R.string.lyrics_editor_placeholder),
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontFamily = FontFamily.Monospace,
                                        lineHeight = 22.sp,
                                        fontSize = 13.5.sp,
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                )
                            },
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = FontFamily.Monospace,
                                fontSize = 13.5.sp,
                                lineHeight = 22.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                            ),
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                disabledContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent,
                                cursorColor = MaterialTheme.colorScheme.primary,
                            ),
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 4.dp),
                        )
                    }
                }
            }
        }
    }

    autoSyncProgress?.let { progress ->
        AlertDialog(
            onDismissRequest = viewModel::cancelAutoSync,
            title = { Text(stringResource(R.string.lyrics_auto_sync_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    val statusId = when (progress.stage) {
                        AutoSyncStage.FetchingLyrics -> R.string.lyrics_auto_sync_fetching_lyrics
                        AutoSyncStage.DownloadingModel -> R.string.lyrics_auto_sync_downloading
                        AutoSyncStage.DecodingAudio -> R.string.lyrics_auto_sync_decoding
                        AutoSyncStage.Aligning -> R.string.lyrics_auto_sync_aligning
                    }
                    if (progress.stage == AutoSyncStage.DownloadingModel) {
                        Text(stringResource(statusId, progress.percent ?: 0))
                        Text(stringResource(R.string.lyrics_auto_sync_model_info))
                        LinearProgressIndicator(
                            progress = { (progress.percent ?: 0).coerceIn(0, 100) / 100f },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        Text(stringResource(statusId))
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = viewModel::cancelAutoSync) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    if (showShiftTimestampsDialog) {
        AlertDialog(
            onDismissRequest = { showShiftTimestampsDialog = false },
            title = { Text(stringResource(R.string.lyrics_shift_all_timestamps)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.lyrics_shift_all_timestamps_help))
                    OutlinedTextField(
                        value = timestampInput,
                        onValueChange = { timestampInput = it },
                        singleLine = true,
                        label = { Text(stringResource(R.string.lyrics_timestamp_format)) },
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { shiftTimestampsForward = true }) {
                            Text(stringResource(R.string.lyrics_timestamp_advance) + if (shiftTimestampsForward) " ✓" else "")
                        }
                        TextButton(onClick = { shiftTimestampsForward = false }) {
                            Text(stringResource(R.string.lyrics_timestamp_delay) + if (!shiftTimestampsForward) " ✓" else "")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val offset = LyricsTimestampEditor.parseInput(timestampInput)
                    if (offset == null) {
                        Toast.makeText(context, R.string.lyrics_timestamp_format_error, Toast.LENGTH_SHORT).show()
                    } else {
                        val signedOffset = if (shiftTimestampsForward) offset else -offset
                        val shifted = LyricsTimestampEditor.shiftAll(textFieldValue.text, signedOffset)
                        if (shifted != null) {
                            applyTimestampEdit(shifted)
                            showShiftTimestampsDialog = false
                        } else if (LyricsTimestampEditor.hasTimestamps(textFieldValue.text)) {
                            Toast.makeText(context, R.string.lyrics_timestamp_would_be_negative, Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, R.string.lyrics_no_timestamps_found, Toast.LENGTH_SHORT).show()
                        }
                    }
                }) { Text(stringResource(R.string.lyrics_timestamp_apply)) }
            },
            dismissButton = {
                TextButton(onClick = { showShiftTimestampsDialog = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }

    if (showSetFirstTimestampDialog) {
        AlertDialog(
            onDismissRequest = { showSetFirstTimestampDialog = false },
            title = { Text(stringResource(R.string.lyrics_set_first_timestamp)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.lyrics_set_first_timestamp_help))
                    OutlinedTextField(
                        value = timestampInput,
                        onValueChange = { timestampInput = it },
                        singleLine = true,
                        label = { Text(stringResource(R.string.lyrics_timestamp_format)) },
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val target = LyricsTimestampEditor.parseInput(timestampInput)
                    if (target == null) {
                        Toast.makeText(context, R.string.lyrics_timestamp_format_error, Toast.LENGTH_SHORT).show()
                    } else {
                        val shifted = LyricsTimestampEditor.setFirst(textFieldValue.text, target)
                        if (shifted != null) {
                            applyTimestampEdit(shifted)
                            showSetFirstTimestampDialog = false
                        } else {
                            Toast.makeText(context, R.string.lyrics_no_timestamps_found, Toast.LENGTH_SHORT).show()
                        }
                    }
                }) { Text(stringResource(R.string.lyrics_timestamp_apply)) }
            },
            dismissButton = {
                TextButton(onClick = { showSetFirstTimestampDialog = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }

    editingSyncLineIndex?.let { lineIndex ->
        AlertDialog(
            onDismissRequest = { editingSyncLineIndex = null },
            title = { Text(stringResource(R.string.lyrics_sync_timestamp_dialog_title)) },
            text = {
                OutlinedTextField(
                    value = timestampInput,
                    onValueChange = { timestampInput = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.lyrics_timestamp_format)) },
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val positionMs = LyricsTimestampEditor.parseInput(timestampInput)
                    val currentLines = textFieldValue.text.split('\n').toMutableList()
                    val updatedLine = currentLines.getOrNull(lineIndex)?.let { raw ->
                        positionMs?.let { replaceLrcLineTimestamp(raw, it) }
                    }
                    if (positionMs == null) {
                        Toast.makeText(context, R.string.lyrics_timestamp_format_error, Toast.LENGTH_SHORT).show()
                    } else if (updatedLine == null) {
                        Toast.makeText(context, R.string.lyrics_no_timestamps_found, Toast.LENGTH_SHORT).show()
                        editingSyncLineIndex = null
                    } else {
                        currentLines[lineIndex] = updatedLine
                        val updatedText = currentLines.joinToString("\n")
                        textFieldValue = TextFieldValue(updatedText, TextRange(updatedText.length))
                        viewModel.updateText(updatedText)
                        editingSyncLineIndex = null
                    }
                }) { Text(stringResource(R.string.lyrics_timestamp_apply)) }
            },
            dismissButton = {
                TextButton(onClick = { editingSyncLineIndex = null }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    if (isCorrectingOrthography) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text(stringResource(R.string.lyrics_correct_japanese_orthography)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(R.string.lyrics_correct_japanese_orthography_subtitle))
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {},
        )
    }

    proposedOrthography?.let { proposed ->
        val changes = remember(textFieldValue.text, proposed) {
            val originalRows = textFieldValue.text.split('\n')
            val correctedRows = proposed.split('\n')
            originalRows.zip(correctedRows).mapIndexedNotNull { index, (original, corrected) ->
                if (original == corrected) null else Triple(index + 1, original, corrected)
            }
        }
        AlertDialog(
            onDismissRequest = { proposedOrthography = null },
            title = { Text(stringResource(R.string.lyrics_correct_japanese_orthography_preview)) },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(stringResource(R.string.lyrics_correct_japanese_orthography_subtitle))
                    changes.forEach { (lineNumber, original, corrected) ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text("#$lineNumber", style = MaterialTheme.typography.labelSmall)
                                Text(stringResource(R.string.lyrics_original_text), style = MaterialTheme.typography.labelMedium)
                                Text(original, style = MaterialTheme.typography.bodySmall)
                                Text(stringResource(R.string.lyrics_corrected_text), style = MaterialTheme.typography.labelMedium)
                                Text(corrected, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        textFieldValue = TextFieldValue(proposed, selection = TextRange(proposed.length))
                        viewModel.updateText(proposed)
                        proposedOrthography = null
                    },
                ) { Text(stringResource(R.string.lyrics_timestamp_apply)) }
            },
            dismissButton = {
                TextButton(onClick = { proposedOrthography = null }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }

    if (showDownloadDialog) {
        LyricsDownloadSheet(
            initialTitle = song.title,
            initialArtist = song.artist,
            initialAlbum = song.albumName,
            hasPreviousResults = searchResults.isNotEmpty(),
            previousResultsCount = searchResults.size,
            onViewPreviousResultsClick = {
                showDownloadDialog = false
                showSearchResultsDialog = true
            },
            onDismissRequest = { showDownloadDialog = false },
            onAutoDownloadClick = { title, artist, album, providers ->
                showDownloadDialog = false
                viewModel.autoDownload(title, artist, album, providers)
            },
            onSearchAllClick = { title, artist, album, providers ->
                showDownloadDialog = false
                showSearchResultsDialog = true
                viewModel.searchAllProviders(title, artist, album, providers, searchStrictness)
            },
        )
    }

    if (showSearchResultsDialog) {
        LyricsSearchResultsSheet(
            results = searchResults,
            isSearching = isSearchingResults,
            strictness = searchStrictness,
            onStrictnessChange = { strictness ->
                searchStrictness = strictness
                viewModel.research(strictness)
            },
            onDismissRequest = {
                showSearchResultsDialog = false
            },
            onResultSelected = { item ->
                showSearchResultsDialog = false
                viewModel.applySearchResult(item)
            },
            onRefineSearchClick = {
                showSearchResultsDialog = false
                showDownloadDialog = true
            },
            onResearchClick = {
                viewModel.research(searchStrictness)
            },
        )
    }

    if (candidateResult != null) {
        LyricsSelectorDialog(
            onDismissRequest = { viewModel.dismissCandidateDialog() },
            onModeSelected = { mode ->
                viewModel.applyCandidateSelection(mode)
            },
        )
    }
}

private data class SyncEditorLine(
    val index: Int,
    val raw: String,
    val lyric: String,
    val timestamp: String,
    val isMetadata: Boolean,
)

private enum class LyricsEditorTab { SIMPLE, SYNC, CHARACTER_SYNC, HISTORY }

private data class InlineTimedCharacter(
    val value: String,
    val timestamp: String?,
)

@Composable
private fun LyricsEditorModeButton(
    text: String,
    selected: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        modifier = modifier,
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
    ) {
        Text(
            text = text,
            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 11.dp),
        )
    }
}

@Composable
private fun SyncPlaybackBar(
    positionMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    enabled: Boolean,
    useFiveSecondSeek: Boolean,
    onPlayPause: () -> Unit,
    onPrevious: (() -> Unit)?,
    onNext: (() -> Unit)?,
    onSeek: (Long) -> Unit,
) {
    val canControlTrack = enabled && durationMs > 0L
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubValue by remember(durationMs) {
        mutableStateOf(if (durationMs > 0L) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f)
    }
    val displayedFraction = if (isScrubbing) scrubValue else {
        if (durationMs > 0L) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 4.dp),
    ) {
        Slider(
            value = displayedFraction,
            onValueChange = { fraction ->
                scrubValue = fraction
                isScrubbing = true
            },
            onValueChangeFinished = {
                if (durationMs > 0L) onSeek((scrubValue * durationMs).toLong())
                isScrubbing = false
            },
            enabled = canControlTrack,
            modifier = Modifier.fillMaxWidth().height(34.dp),
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            IconButton(onClick = onPlayPause, enabled = enabled) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(if (isPlaying) R.string.lyrics_sync_pause else R.string.lyrics_sync_play),
                    modifier = Modifier.size(27.dp),
                )
            }
            IconButton(onClick = { onPrevious?.invoke() }, enabled = canControlTrack && onPrevious != null) {
                Icon(
                    imageVector = if (useFiveSecondSeek) Icons.Rounded.Replay5 else Icons.Rounded.SkipPrevious,
                    contentDescription = stringResource(
                        if (useFiveSecondSeek) R.string.lyrics_sync_seek_back_5 else R.string.lyrics_sync_previous,
                    ),
                )
            }
            IconButton(onClick = { onNext?.invoke() }, enabled = canControlTrack && onNext != null) {
                Icon(
                    imageVector = if (useFiveSecondSeek) Icons.Rounded.Forward5 else Icons.Rounded.SkipNext,
                    contentDescription = stringResource(
                        if (useFiveSecondSeek) R.string.lyrics_sync_seek_forward_5 else R.string.lyrics_sync_next,
                    ),
                )
            }
            Spacer(Modifier.weight(1f))
            Text(
                text = "${formatLrcTime(positionMs)} / ${formatLrcTime(durationMs)}",
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private val SYNC_STAMP = Regex("""\[\d{1,3}:\d{2}[.:]\d{1,3}]""")
private val SYNC_PREFIX = Regex("""^(?:\[\d{1,3}:\d{2}(?:[.:]\d{1,3})?])+""")
private val SYNC_METADATA = Regex("""\[[A-Za-z]{2,}:.*]""")
private val INLINE_SYNC_STAMP = Regex("""<\d{1,3}:\d{2}(?:[.:]\d{1,3})?>""")

private fun inlineTimedCharacters(text: String): List<InlineTimedCharacter> {
    if (text.isEmpty()) return emptyList()
    val result = mutableListOf<InlineTimedCharacter>()
    var cursor = 0
    var pendingTimestamp: String? = null

    fun appendCharacters(segment: String) {
        if (segment.isEmpty()) return
        val iterator = java.text.BreakIterator.getCharacterInstance(java.util.Locale.ROOT)
        iterator.setText(segment)
        var start = iterator.first()
        var end = iterator.next()
        var applyTimestamp = pendingTimestamp
        while (end != java.text.BreakIterator.DONE) {
            result += InlineTimedCharacter(
                value = segment.substring(start, end),
                timestamp = applyTimestamp,
            )
            applyTimestamp = null
            start = end
            end = iterator.next()
        }
        pendingTimestamp = applyTimestamp
    }

    INLINE_SYNC_STAMP.findAll(text).forEach { match ->
        appendCharacters(text.substring(cursor, match.range.first))
        pendingTimestamp = match.value
        cursor = match.range.last + 1
    }
    appendCharacters(text.substring(cursor))
    return result
}

private fun stampCharacter(rawLine: String, lyricBody: String, index: Int, positionMs: Long): String {
    val characters = inlineTimedCharacters(lyricBody)
    if (index !in characters.indices) return rawLine
    val prefix = SYNC_PREFIX.find(rawLine)?.value.orEmpty()
    val timestamp = "<${formatLrcTime(positionMs)}>"
    val updated = characters.mapIndexed { characterIndex, character ->
        val stamp = if (characterIndex == index) timestamp else character.timestamp.orEmpty()
        "$stamp${character.value}"
    }.joinToString(separator = "")
    return prefix + updated
}

private fun formatLrcTime(positionMs: Long): String {
    val centiseconds = positionMs.coerceAtLeast(0L) / 10L
    val minutes = centiseconds / 6_000L
    val seconds = (centiseconds / 100L) % 60L
    val fraction = centiseconds % 100L
    return String.format(java.util.Locale.ROOT, "%02d:%02d.%02d", minutes, seconds, fraction)
}

private fun parseLrcTime(timestamp: String): Long? {
    val parts = timestamp.replace('.', ':').split(':')
    if (parts.size != 3) return null
    val minutes = parts[0].toLongOrNull() ?: return null
    val seconds = parts[1].toLongOrNull() ?: return null
    val fraction = parts[2].toLongOrNull() ?: return null
    val fractionMs = when (parts[2].length) {
        1 -> fraction * 100L
        2 -> fraction * 10L
        else -> fraction
    }
    return (minutes * 60_000L + seconds.coerceIn(0L, 59L) * 1_000L + fractionMs.coerceIn(0L, 999L))
        .coerceAtLeast(0L)
}

private fun stampLrcLine(raw: String, positionMs: Long): String {
    val body = raw.replace(SYNC_PREFIX, "").trimStart()
    return "[${formatLrcTime(positionMs)}]$body"
}

private fun replaceLrcLineTimestamp(raw: String, positionMs: Long): String? {
    val timestamp = SYNC_STAMP.find(raw) ?: return null
    return raw.replaceRange(timestamp.range, "[${formatLrcTime(positionMs)}]")
}
