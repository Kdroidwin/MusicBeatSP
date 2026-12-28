package com.music.bitchord.feature.tageditor.ui

import android.app.SearchManager
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FabPosition
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.music.bitchord.R
import com.music.bitchord.data.model.Song
import com.music.bitchord.feature.tageditor.ui.components.TagEditorArtworkSection
import com.music.bitchord.feature.tageditor.ui.components.TagEditorFormFields
import com.music.bitchord.feature.tageditor.ui.components.TagEditorFolderSection
import com.music.bitchord.feature.tageditor.ui.components.TagEditorGenreDialog
import com.music.bitchord.feature.tageditor.ui.components.TagEditorImageOptionsDialog
import com.music.bitchord.feature.tageditor.ui.components.TagEditorSaveFab
import com.music.bitchord.feature.tageditor.ui.components.TagEditorTopBar
import com.music.bitchord.feature.tageditor.ui.components.MusicBrainzResultsDialog
import com.music.bitchord.feature.tageditor.ui.viewmodel.TagEditorViewModel
import com.music.bitchord.feature.tageditor.domain.model.TagField
import com.music.bitchord.feature.tageditor.data.TagLibWriter
import androidx.compose.ui.graphics.luminance
import com.music.bitchord.ui.theme.SystemBarIcons
import com.music.bitchord.data.model.PLAYER_ART_PX
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.ui.player.PlayerBackgroundThemeBackdrop
import com.music.bitchord.ui.theme.rememberPlayerBackdropColorScheme
import com.music.bitchord.ui.theme.rememberPlayerMenuPalette
import com.music.bitchord.ui.theme.rememberSongArtworkUrl

@Composable
fun TagEditorScreen(
    song: Song,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TagEditorViewModel = viewModel(),
    onTagsSaved: ((com.music.bitchord.feature.tageditor.domain.model.SongTagData) -> Unit)? = null,
    batchSongs: List<Song>? = null,
    batchSongsWithSubfolders: List<Song>? = null,
    onBatchTagsSaved: ((List<Song>, com.music.bitchord.feature.tageditor.domain.model.SongTagData, Set<TagField>) -> Unit)? = null,
) {
    val usePlayerDesign by AppSettings.tagEditorUsesPlayerDesign.collectAsStateWithLifecycle()
    val baseScheme = MaterialTheme.colorScheme
    val playerArtworkUrl = if (usePlayerDesign) rememberSongArtworkUrl(song, PLAYER_ART_PX) else null
    val playerScheme = if (usePlayerDesign) {
        rememberPlayerBackdropColorScheme(playerArtworkUrl)
    } else {
        null
    }
    val playerMenuPalette = if (usePlayerDesign) rememberPlayerMenuPalette(playerArtworkUrl) else null
    Box(modifier.fillMaxSize()) {
        if (usePlayerDesign) {
            PlayerBackgroundThemeBackdrop(song = song, queue = emptyList(), modifier = Modifier.matchParentSize())
        }
        MaterialTheme(colorScheme = playerScheme ?: baseScheme) {
            TagEditorScreenContent(
                song = song,
                onNavigateBack = onNavigateBack,
                modifier = Modifier.fillMaxSize(),
                viewModel = viewModel,
                onTagsSaved = onTagsSaved,
                batchSongs = batchSongs,
                batchSongsWithSubfolders = batchSongsWithSubfolders,
                onBatchTagsSaved = onBatchTagsSaved,
                usePlayerDesign = usePlayerDesign,
                playerMenuPalette = playerMenuPalette,
            )
        }
    }
}

/** Keep the full-screen tag-editor dialog from exposing its default black system-bar surface. */
@Composable
private fun TagEditorDialogWindowBars() {
    val view = LocalView.current
    val window = (view.parent as? DialogWindowProvider)?.window ?: return
    SideEffect {
        window.setBackgroundDrawableResource(android.R.color.transparent)
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            window.navigationBarColor = android.graphics.Color.TRANSPARENT
            window.isStatusBarContrastEnforced = false
            window.isNavigationBarContrastEnforced = false
        }
    }
}

@Composable
private fun TagEditorScreenContent(
    song: Song,
    onNavigateBack: () -> Unit,
    modifier: Modifier,
    viewModel: TagEditorViewModel,
    onTagsSaved: ((com.music.bitchord.feature.tageditor.domain.model.SongTagData) -> Unit)?,
    batchSongs: List<Song>?,
    batchSongsWithSubfolders: List<Song>?,
    onBatchTagsSaved: ((List<Song>, com.music.bitchord.feature.tageditor.domain.model.SongTagData, Set<TagField>) -> Unit)?,
    usePlayerDesign: Boolean,
    playerMenuPalette: com.music.bitchord.ui.theme.ArtworkPalette?,
) {
    val isDarkTheme = MaterialTheme.colorScheme.background.luminance() < 0.5f
    TagEditorDialogWindowBars()
    SystemBarIcons(dark = !isDarkTheme)

    val context = LocalContext.current
    val tags by viewModel.tags.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val tagHistory by viewModel.tagHistory.collectAsStateWithLifecycle()
    val batch by viewModel.batch.collectAsStateWithLifecycle()
    val mixed by viewModel.mixed.collectAsStateWithLifecycle()
    val batchLoadFailed by viewModel.batchLoadFailed.collectAsStateWithLifecycle()
    val musicBrainzSearch by viewModel.musicBrainzSearch.collectAsStateWithLifecycle()
    val includeSubfolders by viewModel.includeSubfolders.collectAsStateWithLifecycle()
    val toggledFields by viewModel.toggledFields.collectAsStateWithLifecycle()
    var confirmTargets by remember { mutableStateOf<List<Song>?>(null) }
    var pendingPermissionTargets by remember { mutableStateOf<List<Song>?>(null) }
    var pendingPermissionUris by remember { mutableStateOf<List<android.net.Uri>>(emptyList()) }
    var approvedPermissionUris by remember { mutableStateOf<Set<String>>(emptySet()) }
    var requestWritePermission: (List<Song>) -> Unit = {}

    var showImageOptions by remember { mutableStateOf(false) }
    var showGenreDialog by remember { mutableStateOf(false) }
    var showMusicBrainzDialog by remember { mutableStateOf(false) }
    var showTagHistory by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            viewModel.updateArtworkFromUri(uri)
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        val targets = pendingPermissionTargets
        if (result.resultCode == android.app.Activity.RESULT_OK && targets != null) {
            approvedPermissionUris = approvedPermissionUris + pendingPermissionUris.map { it.toString() }
            pendingPermissionTargets = null
            pendingPermissionUris = emptyList()
            requestWritePermission(targets)
        } else {
            pendingPermissionTargets = null
            pendingPermissionUris = emptyList()
            Toast.makeText(context, R.string.tag_editor_permission_denied, Toast.LENGTH_SHORT).show()
        }
    }

    requestWritePermission = fun(targets: List<Song>) {
        val uniqueTargets = targets.distinctBy {
            it.localUri?.takeIf(String::isNotBlank) ?: it.localPath?.takeIf(String::isNotBlank) ?: it.videoId
        }
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            val mediaUris = uniqueTargets.mapNotNull { target ->
                TagLibWriter.permissionUriForSong(context, target)
                    ?.takeIf { it.authority == android.provider.MediaStore.AUTHORITY }
            }.distinct()
            val needsPermission = mediaUris.filter { uri ->
                uri.toString() !in approvedPermissionUris && context.checkUriPermission(
                    uri,
                    android.os.Process.myPid(),
                    android.os.Process.myUid(),
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                ) != android.content.pm.PackageManager.PERMISSION_GRANTED
            }
            if (needsPermission.isNotEmpty()) {
                // Android limits one MediaStore write request to 2,000 items.
                val chunk = needsPermission.take(MAX_MEDIASTORE_WRITE_REQUEST_URIS)
                val pendingIntent = runCatching {
                    android.provider.MediaStore.createWriteRequest(context.contentResolver, chunk)
                }.getOrNull()
                if (pendingIntent != null) {
                    pendingPermissionTargets = uniqueTargets
                    pendingPermissionUris = chunk
                    permissionLauncher.launch(
                        androidx.activity.result.IntentSenderRequest.Builder(pendingIntent.intentSender).build(),
                    )
                } else {
                    Toast.makeText(context, R.string.tag_editor_permission_denied, Toast.LENGTH_LONG).show()
                }
                return
            }
        }
        viewModel.save(song)
    }

    fun handleSave() {
        val targets = viewModel.allTargets(song)
        if (targets.size > 1) confirmTargets = targets else requestWritePermission(targets)
    }

    LaunchedEffect(song, batchSongs, batchSongsWithSubfolders) {
        if (batchSongs != null) viewModel.loadBatch(batchSongs, batchSongsWithSubfolders ?: batchSongs)
        else viewModel.loadTags(song)
    }

    LaunchedEffect(Unit) {
        viewModel.saveEvent.collect { result ->
            val message = when {
                result.total == 1 && result.success -> context.getString(R.string.tag_editor_saved)
                result.total > 1 && result.success -> context.getString(R.string.tag_result_all, result.written)
                result.total > 1 -> context.getString(
                    R.string.tag_result_some,
                    result.written,
                    result.total,
                    result.failedTitles.joinToString("、").ifBlank { "—" },
                )
                else -> context.getString(R.string.tag_editor_save_failed)
            }
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            if (result.written > 0) {
                if (batch != null && onBatchTagsSaved != null) {
                    onBatchTagsSaved.invoke(result.writtenSongs, viewModel.tags.value, viewModel.fieldsForBatch())
                } else {
                    onTagsSaved?.invoke(viewModel.tags.value)
                }
            }
            if (result.success && result.total > 0) onNavigateBack()
        }
    }

    LaunchedEffect(batchLoadFailed) {
        if (batchLoadFailed) {
            Toast.makeText(context, R.string.tag_batch_read_failed, Toast.LENGTH_LONG).show()
            onNavigateBack()
        }
    }

    confirmTargets?.let { targets ->
        val fields = viewModel.fieldsForBatch().map { context.getString(it.label) }.joinToString("、")
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { confirmTargets = null },
            title = { Text(stringResource(R.string.tag_confirm_title, targets.size)) },
            text = { Text(stringResource(R.string.tag_confirm_body, fields.ifBlank { "—" })) },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    confirmTargets = null
                    requestWritePermission(targets)
                }) { Text(stringResource(R.string.tag_write)) }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { confirmTargets = null }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    fun openWebSearch(query: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_WEB_SEARCH).apply {
                putExtra(SearchManager.QUERY, query)
            }
            context.startActivity(intent)
        }
    }

    Scaffold(
        topBar = {
            TagEditorTopBar(
                onBackClick = onNavigateBack,
                usePlayerDesign = usePlayerDesign,
                playerMenuPalette = playerMenuPalette,
                backdropSong = song,
                onSearchOnlineImage = {
                    openWebSearch("${tags.artist} ${tags.album.ifEmpty { tags.title }} album cover")
                },
                onSearchMusicBrainz = if (batch == null) {
                    {
                        showMusicBrainzDialog = true
                        viewModel.searchMusicBrainz(song)
                    }
                } else null,
                onShowHistory = if (batch == null) ({ showTagHistory = true }) else null,
                onSwapTitleAndComment = if (batch == null) {
                    { viewModel.updateTags(tags.copy(title = tags.comment, comment = tags.title)) }
                } else null,
                onResetTags = { viewModel.resetTags() },
            )
        },
        floatingActionButton = {
            TagEditorSaveFab(
                isSaving = isSaving,
                onSaveClick = { handleSave() },
                enabled = !isLoading && (batch == null || viewModel.fieldsForBatch().isNotEmpty()),
                usePlayerDesign = usePlayerDesign,
            )
        },
        floatingActionButtonPosition = FabPosition.End,
        containerColor = if (usePlayerDesign) Color.Transparent else MaterialTheme.colorScheme.background,
        modifier = modifier.fillMaxSize(),
    ) { paddingValues ->
        if (isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
        } else {
            LazyColumn(
                state = rememberLazyListState(),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .padding(horizontal = 20.dp),
            ) {
                item {
                    TagEditorArtworkSection(
                        artworkBitmap = tags.artworkBitmap,
                        thumbnailUrl = song.thumbnailUrl,
                        onClick = { showImageOptions = true },
                    )
                }

                item {
                    TagEditorFormFields(
                        tags = tags,
                        onTagsChange = { viewModel.updateTags(it) },
                        onOpenGenrePicker = { showGenreDialog = true },
                        mixed = mixed,
                    )
                }

                if (batch != null) {
                    item {
                        val changed = viewModel.changedFields()
                        TagEditorFolderSection(
                            songCount = batch!!.direct.size,
                            subfolderSongCount = batch!!.withSubfolders.size,
                            includeSubfolders = includeSubfolders,
                            onIncludeSubfoldersChange = { viewModel.includeSubfolders.value = it },
                            changed = changed,
                            excluded = viewModel.excludedFields(changed, toggledFields),
                            onToggleField = viewModel::toggleField,
                        )
                    }
                }

                item {
                    Spacer(Modifier.height(88.dp))
                }
            }
        }
    }

    if (showTagHistory) {
        AlertDialog(
            onDismissRequest = { showTagHistory = false },
            title = { Text(stringResource(R.string.tag_editor_history)) },
            text = {
                if (tagHistory.isEmpty()) {
                    Text(stringResource(R.string.tag_editor_history_empty))
                } else {
                    Column(
                        modifier = Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
                    ) {
                        tagHistory.forEach { revision ->
                            Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                                Text(
                                    android.text.format.DateFormat.format("yyyy/MM/dd HH:mm", java.util.Date(revision.savedAtMs)).toString(),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    listOf(revision.tags.title, revision.tags.artist, revision.tags.album)
                                        .filter(String::isNotBlank)
                                        .joinToString(" · "),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                TextButton(
                                    onClick = {
                                        viewModel.restoreTagHistory(revision)
                                        showTagHistory = false
                                        Toast.makeText(context, R.string.tag_editor_history_restored, Toast.LENGTH_LONG).show()
                                    },
                                ) { Text(stringResource(R.string.tag_editor_history_restore)) }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showTagHistory = false }) { Text(stringResource(R.string.close)) }
            },
        )
    }

    if (showImageOptions) {
        TagEditorImageOptionsDialog(
            onDismissRequest = { showImageOptions = false },
            onPickFromStorage = {
                photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                )
            },
            onSearchOnline = {
                openWebSearch("${tags.artist} ${tags.album.ifEmpty { tags.title }} album cover")
            },
            onRestoreDefault = { viewModel.restoreArtwork() },
            onRemoveCover = { viewModel.deleteArtwork() },
        )
    }

    if (showMusicBrainzDialog) {
        MusicBrainzResultsDialog(
            state = musicBrainzSearch,
            onSelect = { candidate ->
                viewModel.applyMusicBrainzCandidate(candidate)
                showMusicBrainzDialog = false
                Toast.makeText(context, R.string.musicbrainz_candidate_applied, Toast.LENGTH_SHORT).show()
            },
            onRetry = { viewModel.searchMusicBrainz(song) },
            onDismiss = {
                showMusicBrainzDialog = false
                viewModel.clearMusicBrainzSearch()
            },
        )
    }

    if (showGenreDialog) {
        TagEditorGenreDialog(
            onDismissRequest = { showGenreDialog = false },
            onGenreSelected = { selected ->
                val current = tags.genre.trim()
                val updated = if (current.isEmpty()) selected else "$current; $selected"
                viewModel.updateTags(tags.copy(genre = updated))
            },
        )
    }
}

private const val MAX_MEDIASTORE_WRITE_REQUEST_URIS = 2_000
