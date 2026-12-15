package com.music.bitchord.feature.localmusic.ui

import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.IntentSenderRequest
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.toMutableStateList
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.music.bitchord.R
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.ROW_ART_PX
import com.music.bitchord.data.model.artworkAt
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.settings.LocalMusicSort
import com.music.bitchord.data.LocalMediaRepository
import com.music.bitchord.data.model.durationMillis
import com.music.bitchord.feature.localsongactions.data.LocalPlayStatsStore
import com.music.bitchord.feature.localsongactions.ui.LocalSongActionsHelper
import com.music.bitchord.feature.tageditor.data.TagLibWriter
import com.music.bitchord.feature.localmusic.domain.model.LocalFolder
import com.music.bitchord.feature.localmusic.domain.FolderNode
import com.music.bitchord.feature.localmusic.domain.FolderTreeBuilder
import com.music.bitchord.feature.localmusic.data.ZipAudioArchive
import com.music.bitchord.feature.localmusic.data.ZipAudioEntry
import com.music.bitchord.feature.localmusic.data.FolderNavigationRequests
import com.music.bitchord.feature.localmusic.data.AppleMusicAutoRename
import com.music.bitchord.feature.localmusic.data.AutoRenameRow
import com.music.bitchord.feature.localsongactions.ui.components.LocalAddToPlaylistSheet
import com.music.bitchord.feature.localmusic.ui.components.BlacklistedFoldersSheet
import com.music.bitchord.ui.components.SongRow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private data class PendingFolderArtworkWrite(
    val songs: List<Song>,
    val artwork: TagLibWriter.PreparedArtwork,
)

private val FolderPathStackSaver = listSaver<SnapshotStateList<String>, String>(
    save = { it.toList() },
    restore = { it.toMutableStateList() },
)

private fun folderPathStack(root: FolderNode, targetPath: String): List<String>? {
    fun normalized(path: String) = path.replace('\\', '/').trimEnd('/').ifEmpty { "/" }
    val target = normalized(targetPath)
    if (normalized(root.path) == target) return emptyList()

    fun find(node: FolderNode, ancestors: List<String>): List<String>? {
        node.subfolders.forEach { child ->
            val path = ancestors + child.path
            if (normalized(child.path) == target) return path
            find(child, path)?.let { return it }
        }
        return null
    }
    return find(root, emptyList())
}

/** Hierarchical browser for the device's indexed local music folders. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolderBrowserScreen(
    songs: List<Song>,
    currentSong: Song?,
    isPlaying: Boolean,
    onSongClick: (List<Song>, Int) -> Unit,
    onSongLongPress: (Song) -> Unit,
    onSongSwipe: (Song) -> Unit,
    onShuffle: (List<Song>) -> Unit,
    contentPadding: PaddingValues,
    customRootPath: String? = null,
    customRootPaths: List<String> = emptyList(),
    rememberLastOpenedFolder: Boolean = true,
    lastOpenedFolderPath: String = "",
    onLastOpenedFolderPathChange: ((String) -> Unit)? = null,
    onArtworkPaletteChanged: ((com.music.bitchord.ui.theme.ArtworkPalette?) -> Unit)? = null,
    onNavigationChanged: ((Boolean, (() -> Unit)?) -> Unit)? = null,
    onLocalFilesChanged: (() -> Unit)? = null,
    isRefreshing: Boolean = false,
    onRefresh: (() -> Unit)? = null,
    onSongMetadataUpdated: ((Song) -> Unit)? = null,
    onBatchTagEditor: ((List<Song>, List<Song>) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val localMusicSort by AppSettings.localMusicSort.collectAsStateWithLifecycle()
    val playStatsRevision by LocalPlayStatsStore.revision.collectAsStateWithLifecycle()
    var playStatsSnapshot by remember(context) {
        mutableStateOf<Map<String, com.music.bitchord.feature.localsongactions.domain.model.LocalPlayStats>>(emptyMap())
    }
    LaunchedEffect(context, playStatsRevision) {
        playStatsSnapshot = withContext(Dispatchers.IO) { LocalPlayStatsStore.snapshot(context) }
    }
    val manageFoldersSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showManageFoldersSheet by remember { mutableStateOf(false) }
    var discoveredFolders by remember { mutableStateOf<List<LocalFolder>>(emptyList()) }
    var zipEntries by remember { mutableStateOf<List<ZipAudioEntry>?>(null) }
    var zipArchiveUri by remember { mutableStateOf<Uri?>(null) }
    var zipArchiveName by remember { mutableStateOf("") }
    var isOpeningZipTrack by remember { mutableStateOf(false) }
    var showAppleUrlDialog by remember { mutableStateOf(false) }
    var albumUrl by remember { mutableStateOf("") }
    var pastedTracklist by remember { mutableStateOf("") }
    var appleAlbumTitle by remember { mutableStateOf("") }
    var renameRows by remember { mutableStateOf<List<AutoRenameRow>?>(null) }
    var isPreparingRename by remember { mutableStateOf(false) }
    var isApplyingRename by remember { mutableStateOf(false) }
    var pendingRenamePermissionRows by remember { mutableStateOf<List<AutoRenameRow>?>(null) }
    var undoAvailable by remember { mutableStateOf(AppleMusicAutoRename.hasUndo(context)) }
    fun applyRenameRows(rows: List<AutoRenameRow>) {
        scope.launch {
            isApplyingRename = true
            val result = runCatching { AppleMusicAutoRename.apply(context, rows) }
                .getOrElse { com.music.bitchord.feature.localmusic.data.AutoRenameResult(0, rows.size, it.localizedMessage) }
            isApplyingRename = false
            undoAvailable = AppleMusicAutoRename.hasUndo(context)
            renameRows = null
            val resultText = result.message ?: context.getString(R.string.folder_auto_rename_result, result.changed, result.failed)
            Toast.makeText(context, resultText, Toast.LENGTH_LONG).show()
            if (result.changed > 0) {
                result.updatedRows.forEach { row ->
                    val updatedTrack = row.track ?: return@forEach
                    val normalizedRowPath = row.path.replace('\\', '/').trimEnd('/')
                    val currentSong = songs.firstOrNull { song ->
                        song.localUri == row.uri.toString() ||
                            song.localPath?.replace('\\', '/')?.trimEnd('/') == normalizedRowPath
                    } ?: return@forEach
                    onSongMetadataUpdated?.invoke(
                        currentSong.copy(title = updatedTrack.title, artist = updatedTrack.artist),
                    )
                }
                onLocalFilesChanged?.invoke()
            }
        }
    }
    val renameWritePermission = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        val rows = pendingRenamePermissionRows
        pendingRenamePermissionRows = null
        if (rows != null) {
            if (result.resultCode == Activity.RESULT_OK) applyRenameRows(rows)
            else Toast.makeText(context, R.string.bulk_tag_permission_denied, Toast.LENGTH_LONG).show()
        }
    }
    val zipPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) scope.launch {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            val archiveName = withContext(Dispatchers.IO) {
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                } ?: uri.lastPathSegment.orEmpty()
            }
            runCatching {
                withContext(Dispatchers.IO) { ZipAudioArchive.listAudioEntries(context, uri, archiveName) }
            }.onSuccess { entries ->
                if (entries.isEmpty()) {
                    Toast.makeText(context, R.string.folder_zip_no_tracks, Toast.LENGTH_SHORT).show()
                } else {
                    zipArchiveUri = uri
                    zipArchiveName = archiveName
                    zipEntries = entries
                }
            }.onFailure {
                Toast.makeText(context, R.string.folder_zip_open_failed, Toast.LENGTH_LONG).show()
            }
        }
    }
    val selectedRoots = remember(customRootPath, customRootPaths) {
        (customRootPaths + listOfNotNull(customRootPath))
            .map { it.replace('\\', '/').trimEnd('/') }
            .filter(String::isNotBlank)
            .distinct()
    }
    val tree = remember(songs, selectedRoots) {
        FolderTreeBuilder.build(songs, customRoots = selectedRoots)
    }
    val folderNavigationRequest by FolderNavigationRequests.pending.collectAsStateWithLifecycle()
    val rootKey = selectedRoots.sorted().joinToString("|").ifBlank { tree.path }
    val pathStack = rememberSaveable(rootKey, saver = FolderPathStackSaver) {
        mutableStateListOf<String>().apply {
            // Restore the last folder as part of the initial state. If this is
            // deferred to LaunchedEffect, the activity-level back handler can
            // briefly win before this screen registers its folder back handler
            // and switch to Songs instead of returning to the storage root.
            if (rememberLastOpenedFolder && lastOpenedFolderPath.isNotBlank()) {
                addAll(folderPathStack(tree, lastOpenedFolderPath).orEmpty())
            }
        }
    }
    val stackSnapshot = pathStack.toList()
    val currentNode by remember(tree, stackSnapshot) {
        mutableStateOf(stackSnapshot.lastOrNull()?.let(tree::findByPath) ?: tree)
    }
    val sortedDirectSongs = remember(currentNode, localMusicSort, playStatsSnapshot) {
        sortFolderSongs(currentNode.directSongs, localMusicSort, playStatsSnapshot)
    }
    LaunchedEffect(tree, rememberLastOpenedFolder, lastOpenedFolderPath, folderNavigationRequest) {
        if (folderNavigationRequest != null) return@LaunchedEffect
        if (!rememberLastOpenedFolder || pathStack.isNotEmpty() || lastOpenedFolderPath.isBlank()) {
            return@LaunchedEffect
        }
        val restoredPath = folderPathStack(tree, lastOpenedFolderPath)
        if (!restoredPath.isNullOrEmpty()) pathStack.addAll(restoredPath)
    }
    LaunchedEffect(tree, songs, folderNavigationRequest) {
        val request = folderNavigationRequest ?: return@LaunchedEffect
        // A player can be opened from a restored session before MediaStore has
        // finished its first library load. Keep the request armed until the
        // folder tree has data, instead of consuming it against the empty tree.
        if (songs.isEmpty()) return@LaunchedEffect
        val targetStack = folderPathStack(tree, request.path)
        if (targetStack == null) {
            Toast.makeText(context, R.string.folder_open_unavailable, Toast.LENGTH_SHORT).show()
        } else {
            pathStack.clear()
            pathStack.addAll(targetStack)
            if (rememberLastOpenedFolder) {
                onLastOpenedFolderPathChange?.invoke(targetStack.lastOrNull() ?: tree.path)
            }
        }
        FolderNavigationRequests.handled(request)
    }
    var selectedSongIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectedFolderPaths by remember { mutableStateOf<Set<String>>(emptySet()) }
    var addToPlaylistSongs by remember { mutableStateOf<List<Song>?>(null) }
    var bulkArtworkPickerTargets by remember { mutableStateOf<List<Song>>(emptyList()) }
    var pendingBulkArtworkWrite by remember { mutableStateOf<PendingFolderArtworkWrite?>(null) }
    var artworkPermissionUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var approvedArtworkUris by remember { mutableStateOf<Set<String>>(emptySet()) }
    var launchBulkArtworkPermission by remember {
        mutableStateOf<((IntentSenderRequest) -> Unit)?>(null)
    }
    val selectingSongs = selectedSongIds.isNotEmpty() || selectedFolderPaths.isNotEmpty()
    val selectedSongs = remember(tree, currentNode.directSongs, selectedSongIds, selectedFolderPaths) {
        val folderTracks = selectedFolderPaths
            .asSequence()
            .mapNotNull(tree::findByPath)
            .flatMap { it.allSongs.asSequence() }
        (currentNode.directSongs.filter { folderSelectionKey(it) in selectedSongIds } + folderTracks)
            .distinctBy { it.localUri ?: it.localPath ?: it.videoId }
    }
    suspend fun applyBulkArtwork(targets: List<Song>, artwork: TagLibWriter.PreparedArtwork) {
        val uniqueTargets = targets.distinctBy { it.localUri ?: it.localPath ?: it.videoId }
        val updated = withContext(Dispatchers.IO) {
            uniqueTargets.filter { TagLibWriter.writeArtwork(context, it, artwork) }
        }
        Toast.makeText(
            context,
            context.getString(R.string.bulk_artwork_saved, updated.size, uniqueTargets.size),
            Toast.LENGTH_LONG,
        ).show()
        if (updated.isNotEmpty()) onLocalFilesChanged?.invoke()
        pendingBulkArtworkWrite = null
        artworkPermissionUris = emptyList()
        approvedArtworkUris = emptySet()
        selectedSongIds = emptySet()
        selectedFolderPaths = emptySet()
    }
    val bulkArtworkPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        val pending = pendingBulkArtworkWrite
        val approved = artworkPermissionUris
        artworkPermissionUris = emptyList()
        if (result.resultCode == Activity.RESULT_OK && pending != null) {
            approvedArtworkUris = approvedArtworkUris + approved.map(Uri::toString)
            val remainingUris = pending.songs.mapNotNull { song ->
                TagLibWriter.permissionUriForSong(context, song)
                    ?.takeIf { it.scheme == "content" && it.authority == MediaStore.AUTHORITY }
            }.distinct().filter { uri ->
                uri.toString() !in approvedArtworkUris && context.checkUriPermission(
                    uri,
                    android.os.Process.myPid(),
                    android.os.Process.myUid(),
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                ) != PackageManager.PERMISSION_GRANTED
            }
            if (remainingUris.isNotEmpty()) {
                val request = runCatching {
                    MediaStore.createWriteRequest(context.contentResolver, remainingUris.take(2_000))
                }.getOrNull()
                if (request != null) {
                    artworkPermissionUris = remainingUris.take(2_000)
                    launchBulkArtworkPermission?.invoke(IntentSenderRequest.Builder(request.intentSender).build())
                } else {
                    pendingBulkArtworkWrite = null
                    approvedArtworkUris = emptySet()
                    Toast.makeText(context, R.string.bulk_artwork_permission_denied, Toast.LENGTH_LONG).show()
                }
            } else {
                scope.launch { applyBulkArtwork(pending.songs, pending.artwork) }
            }
        } else if (pending != null) {
            pendingBulkArtworkWrite = null
            approvedArtworkUris = emptySet()
            Toast.makeText(context, R.string.bulk_artwork_permission_denied, Toast.LENGTH_LONG).show()
        }
    }
    if (launchBulkArtworkPermission == null) {
        launchBulkArtworkPermission = { request -> bulkArtworkPermission.launch(request) }
    }
    fun requestBulkArtworkPermission(targets: List<Song>, artwork: TagLibWriter.PreparedArtwork) {
        val mediaUris = targets.mapNotNull { song ->
            TagLibWriter.permissionUriForSong(context, song)
                ?.takeIf { it.scheme == "content" && it.authority == MediaStore.AUTHORITY }
        }.distinct()
        val needsApproval = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            mediaUris.filter { uri ->
                uri.toString() !in approvedArtworkUris && context.checkUriPermission(
                    uri,
                    android.os.Process.myPid(),
                    android.os.Process.myUid(),
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                ) != PackageManager.PERMISSION_GRANTED
            }
        } else emptyList()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && needsApproval.isNotEmpty()) {
            val request = runCatching {
                MediaStore.createWriteRequest(context.contentResolver, needsApproval.take(2_000))
            }.getOrNull()
            if (request != null) {
                pendingBulkArtworkWrite = PendingFolderArtworkWrite(targets, artwork)
                artworkPermissionUris = needsApproval.take(2_000)
                bulkArtworkPermission.launch(IntentSenderRequest.Builder(request.intentSender).build())
            } else {
                Toast.makeText(context, R.string.bulk_artwork_permission_denied, Toast.LENGTH_LONG).show()
            }
        } else {
            scope.launch { applyBulkArtwork(targets, artwork) }
        }
    }
    val bulkArtworkPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        val targets = bulkArtworkPickerTargets
        bulkArtworkPickerTargets = emptyList()
        if (uri != null && targets.isNotEmpty()) {
            scope.launch {
                val artwork = TagLibWriter.prepareArtwork(context, uri)
                if (artwork == null) {
                    Toast.makeText(context, R.string.bulk_artwork_invalid, Toast.LENGTH_LONG).show()
                } else {
                    requestBulkArtworkPermission(targets, artwork)
                }
            }
        }
    }
    val allCurrentSongIds = remember(currentNode) {
        currentNode.allSongs.mapTo(linkedSetOf(), ::folderSelectionKey)
    }
    val allSelected = allCurrentSongIds.isNotEmpty() && selectedSongs.size >= allCurrentSongIds.size
    fun toggleSongSelection(song: Song) {
        val key = folderSelectionKey(song)
        selectedSongIds = if (key in selectedSongIds) selectedSongIds - key else selectedSongIds + key
    }
    fun toggleFolderSelection(folder: FolderNode) {
        selectedFolderPaths = if (folder.path in selectedFolderPaths) {
            selectedFolderPaths - folder.path
        } else {
            selectedFolderPaths + folder.path
        }
    }
    LaunchedEffect(tree, stackSnapshot) {
        if (stackSnapshot.isNotEmpty() && tree.findByPath(stackSnapshot.last()) == null) {
            pathStack.clear()
        }
    }
    LaunchedEffect(currentNode.path) {
        selectedSongIds = emptySet()
        selectedFolderPaths = emptySet()
    }

    val canGoBack = pathStack.isNotEmpty()
    val latestPathStack = rememberUpdatedState(pathStack)
    val latestTree = rememberUpdatedState(tree)
    val latestRememberLastOpenedFolder = rememberUpdatedState(rememberLastOpenedFolder)
    val latestLastFolderPathChange = rememberUpdatedState(onLastOpenedFolderPathChange)
    val popBack = remember {
        {
            val stack = latestPathStack.value
            if (stack.isNotEmpty()) {
                stack.removeAt(stack.lastIndex)
                if (latestRememberLastOpenedFolder.value) {
                    latestLastFolderPathChange.value?.invoke(stack.lastOrNull() ?: latestTree.value.path)
                }
            }
        }
    }
    val latestNavigationCallback = rememberUpdatedState(onNavigationChanged)
    SideEffect {
        // Keep the toolbar's back button in sync with the folder stack in the
        // same composition that changes the visible directory.
        latestNavigationCallback.value?.invoke(canGoBack, popBack.takeIf { canGoBack })
    }
    DisposableEffect(Unit) {
        onDispose { latestNavigationCallback.value?.invoke(false, null) }
    }
    BackHandler(enabled = canGoBack, onBack = popBack)
    BackHandler(enabled = selectingSongs) {
        selectedSongIds = emptySet()
        selectedFolderPaths = emptySet()
    }
    SideEffect { onArtworkPaletteChanged?.invoke(null) }

    val scrollState = rememberLazyListState()
    val pullToRefreshState = rememberPullToRefreshState()
    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = { onRefresh?.invoke() },
        state = pullToRefreshState,
        modifier = modifier.fillMaxSize(),
        indicator = {
            if (onRefresh != null) {
                PullToRefreshDefaults.Indicator(
                    state = pullToRefreshState,
                    isRefreshing = isRefreshing,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = contentPadding.calculateTopPadding() + 8.dp),
                )
            }
        },
    ) {
      LazyColumn(
          state = scrollState,
          modifier = Modifier.fillMaxSize(),
          contentPadding = PaddingValues(
              start = 16.dp,
              end = 16.dp,
              top = contentPadding.calculateTopPadding() + 8.dp,
              bottom = contentPadding.calculateBottomPadding() + 16.dp,
          ),
          verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        if (selectingSongs) {
            item(key = "folder-selection-toolbar:${currentNode.path}") {
                var sortMenuOpen by remember(currentNode.path) { mutableStateOf(false) }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(11.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .horizontalScroll(rememberScrollState())
                        .padding(start = 14.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = {
                        if (allSelected) {
                            selectedSongIds = emptySet()
                            selectedFolderPaths = emptySet()
                        } else {
                            selectedSongIds = selectedSongIds + allCurrentSongIds
                            selectedFolderPaths = selectedFolderPaths + currentNode.subfolders.map { it.path }
                        }
                    }) {
                        Icon(
                            Icons.Rounded.SelectAll,
                            contentDescription = stringResource(if (allSelected) R.string.deselect_all else R.string.select_all),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Text(
                        text = if (selectedFolderPaths.isNotEmpty()) {
                            stringResource(
                                R.string.folder_selection_summary,
                                selectedFolderPaths.size,
                                selectedSongs.size,
                            )
                        } else {
                            "${selectedSongs.size} ${stringResource(R.string.selected)}"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.widthIn(max = 180.dp),
                        maxLines = 1,
                    )
                    if (onBatchTagEditor != null) {
                        IconButton(
                            enabled = selectedSongs.isNotEmpty(),
                            onClick = { onBatchTagEditor(selectedSongs, selectedSongs) },
                        ) {
                            Icon(
                                Icons.Rounded.Edit,
                                contentDescription = stringResource(R.string.selection_edit_tags),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    IconButton(
                        enabled = selectedSongs.isNotEmpty(),
                        onClick = {
                            bulkArtworkPickerTargets = selectedSongs
                            bulkArtworkPicker.launch(
                                androidx.activity.result.PickVisualMediaRequest(
                                    ActivityResultContracts.PickVisualMedia.ImageOnly,
                                ),
                            )
                        },
                    ) {
                        Icon(
                            Icons.Rounded.Image,
                            contentDescription = stringResource(R.string.selection_change_artwork),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                    IconButton(
                        enabled = selectedSongs.isNotEmpty(),
                        onClick = { LocalSongActionsHelper.shareSongs(context, selectedSongs) },
                    ) {
                        Icon(
                            Icons.Rounded.Share,
                            contentDescription = stringResource(R.string.selection_share),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                    TextButton(
                        enabled = selectedSongs.isNotEmpty(),
                        onClick = {
                            addToPlaylistSongs = selectedSongs
                            selectedSongIds = emptySet()
                            selectedFolderPaths = emptySet()
                        },
                    ) {
                        Icon(Icons.Rounded.PlaylistAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.add_to_playlist))
                    }
                    Box {
                        IconButton(onClick = { sortMenuOpen = true }) {
                            Icon(
                                Icons.AutoMirrored.Rounded.Sort,
                                contentDescription = stringResource(R.string.sort_music),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                        DropdownMenu(
                            expanded = sortMenuOpen,
                            onDismissRequest = { sortMenuOpen = false },
                        ) {
                            LocalMusicSort.entries.forEach { option ->
                                DropdownMenuItem(
                                    text = { Text(option.folderSortLabel()) },
                                    trailingIcon = if (option == localMusicSort) {
                                        { Icon(Icons.Rounded.Check, contentDescription = stringResource(R.string.selected)) }
                                    } else null,
                                    onClick = {
                                        AppSettings.setLocalMusicSort(option)
                                        sortMenuOpen = false
                                    },
                                )
                            }
                        }
                    }
                    IconButton(onClick = {
                        selectedSongIds = emptySet()
                        selectedFolderPaths = emptySet()
                    }) {
                        Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cancel))
                    }
                }
            }
        }
        item(key = "folder-header:${currentNode.path}") {
            FolderHeader(
                node = currentNode,
                rootName = tree.name,
                onPlay = { if (currentNode.allSongs.isNotEmpty()) onSongClick(currentNode.allSongs, 0) },
                onShuffle = { if (currentNode.allSongs.isNotEmpty()) onShuffle(currentNode.allSongs) },
                onAutoRename = { showAppleUrlDialog = true },
                onManageFolders = {
                    showManageFoldersSheet = true
                    scope.launch {
                        discoveredFolders = LocalMediaRepository.getAllDiscoveredFolders(context)
                    }
                },
                onOpenZip = {
                    zipPicker.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream"))
                },
                modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
            )
        }

        if (currentNode.subfolders.isEmpty() && currentNode.directSongs.isEmpty()) {
            item(key = "folder-empty:${currentNode.path}") {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FolderOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.size(48.dp),
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.folder_no_tracks),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        items(currentNode.subfolders, key = { "folder:${it.path}" }) { folder ->
            FolderEntry(
                folder = folder,
                selected = folder.path in selectedFolderPaths,
                onClick = {
                    if (selectingSongs) {
                        toggleFolderSelection(folder)
                    } else {
                        pathStack.add(folder.path)
                        if (rememberLastOpenedFolder) onLastOpenedFolderPathChange?.invoke(folder.path)
                    }
                },
                onLongPress = { toggleFolderSelection(folder) },
                onBatchTagEditor = if (!selectingSongs && onBatchTagEditor != null && folder.allSongs.isNotEmpty()) {
                    {
                        val ownSongs = folder.directSongs.ifEmpty { folder.allSongs }
                        onBatchTagEditor(ownSongs, folder.allSongs)
                    }
                } else null,
            )
        }

        itemsIndexed(sortedDirectSongs, key = { _, song -> song.localPath ?: song.localUri ?: song.videoId }) { index, song ->
            SongRow(
                song = song,
                isCurrent = currentSong?.isSameFolderTrack(song) == true,
                isPlaying = isPlaying && currentSong?.isSameFolderTrack(song) == true,
                onClick = {
                    if (selectingSongs) toggleSongSelection(song)
                    else onSongClick(sortedDirectSongs, index)
                },
                onLongPress = { toggleSongSelection(song) },
                // Long press selects tracks on this screen; the explicit
                // overflow menu keeps its existing single-track actions.
                onMore = { onSongLongPress(song) },
                selected = folderSelectionKey(song) in selectedSongIds,
                onSwipeToQueue = if (selectingSongs) null else { { onSongSwipe(song) } },
            )
        }
      }
    }

    if (showAppleUrlDialog) {
        AlertDialog(
            onDismissRequest = { showAppleUrlDialog = false },
            title = { Text(stringResource(R.string.folder_auto_rename)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(R.string.folder_auto_rename_instructions))
                    OutlinedTextField(
                        value = albumUrl,
                        onValueChange = { albumUrl = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text(stringResource(R.string.folder_auto_rename_apple_url)) },
                    )
                    OutlinedTextField(
                        value = pastedTracklist,
                        onValueChange = { pastedTracklist = it },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 3,
                        maxLines = 5,
                        label = { Text(stringResource(R.string.folder_auto_rename_tracklist)) },
                        supportingText = {
                            val count = AppleMusicAutoRename.parseTracklistNames(pastedTracklist).size
                            Text(stringResource(R.string.folder_auto_rename_tracklist_count, count))
                        },
                    )
                    if (undoAvailable) {
                        TextButton(
                            enabled = !isApplyingRename,
                            onClick = {
                                scope.launch {
                                    isApplyingRename = true
                                    val result = AppleMusicAutoRename.undo(context)
                                    isApplyingRename = false
                                    undoAvailable = AppleMusicAutoRename.hasUndo(context)
                                    Toast.makeText(context, result.message ?: context.getString(R.string.folder_auto_rename_undone, result.changed), Toast.LENGTH_LONG).show()
                                    if (result.changed > 0) onLocalFilesChanged?.invoke()
                                }
                            },
                        ) { Text(stringResource(R.string.folder_auto_rename_undo)) }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = albumUrl.isNotBlank(),
                    onClick = {
                        val folderSongs = currentNode.allSongs
                        if (folderSongs.isEmpty()) {
                            Toast.makeText(context, R.string.folder_auto_rename_failed, Toast.LENGTH_LONG).show()
                        } else {
                            val albumUrlToLoad = albumUrl.trim()
                            showAppleUrlDialog = false
                            isPreparingRename = true
                            scope.launch {
                                runCatching {
                                    withContext(Dispatchers.IO) {
                                        val album = AppleMusicAutoRename.fetchAlbum(albumUrlToLoad)
                                        val pastedTitles = AppleMusicAutoRename.parseTracklistNames(pastedTracklist)
                                        val tracks = if (pastedTitles.isEmpty()) album.tracks else {
                                            album.tracks.mapIndexed { index, track ->
                                                pastedTitles.getOrNull(index)?.let { title -> track.copy(title = title) } ?: track
                                            }
                                        }
                                        album.title to AppleMusicAutoRename.preview(
                                            context.contentResolver,
                                            folderSongs,
                                            tracks,
                                            albumTitle = album.title,
                                        )
                                    }
                                }.onSuccess { (title, rows) ->
                                    appleAlbumTitle = title
                                    renameRows = rows
                                }.onFailure {
                                    Toast.makeText(context, it.localizedMessage ?: context.getString(R.string.folder_auto_rename_failed), Toast.LENGTH_LONG).show()
                                }
                                isPreparingRename = false
                            }
                        }
                    },
                ) { Text(stringResource(R.string.folder_auto_rename_choose_folder)) }
            },
            dismissButton = { TextButton(onClick = { showAppleUrlDialog = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }

    if (isPreparingRename) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text(stringResource(R.string.folder_auto_rename)) },
            text = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                    Spacer(Modifier.width(14.dp))
                    Text(stringResource(R.string.folder_auto_rename_loading))
                }
            },
            confirmButton = {},
        )
    }

    renameRows?.let { rows ->
        val unmatched = rows.count { it.track == null || it.issue != null }
        val selectableCount = rows.count { it.track != null && it.issue == null && it.conflict == null }
        AlertDialog(
            onDismissRequest = { if (!isApplyingRename) renameRows = null },
            title = { Text(if (appleAlbumTitle.isBlank()) stringResource(R.string.folder_auto_rename_preview) else appleAlbumTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.folder_auto_rename_preview_summary, rows.size, unmatched))
                    if (unmatched > 0) {
                        Text(stringResource(R.string.folder_auto_rename_unmatched), color = MaterialTheme.colorScheme.error)
                    }
                    LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
                        itemsIndexed(rows, key = { _, row -> row.documentId }) { index, row ->
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                Checkbox(
                                    checked = row.selected,
                                    enabled = !isApplyingRename && row.track != null && row.issue == null && row.conflict == null,
                                    onCheckedChange = { checked ->
                                        renameRows = rows.toMutableList().also { it[index] = row.copy(selected = checked) }
                                    },
                                )
                                Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                                    Text(
                                        text = row.newName?.let { "${row.oldName}  →  $it" } ?: row.oldName,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(row.path, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    row.track?.let { matched ->
                                        val sourceNumber = row.sourceTrackNumber?.let {
                                            row.sourceDiscNumber?.let { disc -> "$disc-" }.orEmpty() + it
                                        } ?: stringResource(R.string.folder_auto_rename_source_audio_tags)
                                        Text(
                                            stringResource(
                                                R.string.folder_auto_rename_match,
                                                sourceNumber,
                                                matched.disc,
                                                matched.track,
                                                matched.title,
                                                matched.artist,
                                            ),
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    (row.issue ?: row.conflict)?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
                                    row.warning?.let {
                                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary)
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !isApplyingRename && selectableCount > 0 && rows.any { it.selected },
                    onClick = {
                        val mediaStoreUris = rows.asSequence()
                            .filter { it.selected }
                            .map { it.uri }
                            .filter { it.authority == MediaStore.AUTHORITY }
                            .distinct()
                            .toList()
                        val needsApproval = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            mediaStoreUris.filter { uri ->
                                context.checkUriPermission(
                                    uri,
                                    android.os.Process.myPid(),
                                    android.os.Process.myUid(),
                                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                                ) != PackageManager.PERMISSION_GRANTED
                            }
                        } else emptyList()
                        if (needsApproval.isEmpty()) {
                            applyRenameRows(rows)
                        } else {
                            runCatching { MediaStore.createWriteRequest(context.contentResolver, needsApproval) }
                                .onSuccess { request ->
                                    pendingRenamePermissionRows = rows
                                    renameWritePermission.launch(IntentSenderRequest.Builder(request.intentSender).build())
                                }
                                .onFailure {
                                    Toast.makeText(context, it.localizedMessage ?: context.getString(R.string.bulk_tag_permission_denied), Toast.LENGTH_LONG).show()
                                }
                        }
                    },
                ) {
                    if (isApplyingRename) CircularProgressIndicator(modifier = Modifier.size(18.dp))
                    else Text(stringResource(R.string.folder_auto_rename_apply))
                }
            },
            dismissButton = {
                Row {
                    if (undoAvailable) {
                        TextButton(
                            enabled = !isApplyingRename,
                            onClick = {
                                scope.launch {
                                    isApplyingRename = true
                                    val result = AppleMusicAutoRename.undo(context)
                                    isApplyingRename = false
                                    undoAvailable = AppleMusicAutoRename.hasUndo(context)
                                    renameRows = null
                                    Toast.makeText(context, result.message ?: context.getString(R.string.folder_auto_rename_undone, result.changed), Toast.LENGTH_LONG).show()
                                    if (result.changed > 0) onLocalFilesChanged?.invoke()
                                }
                            },
                        ) { Text(stringResource(R.string.folder_auto_rename_undo)) }
                    }
                    TextButton(enabled = !isApplyingRename, onClick = { renameRows = null }) { Text(stringResource(R.string.cancel)) }
                }
            },
        )
    }

    addToPlaylistSongs?.let { selected ->
        LocalAddToPlaylistSheet(
            songs = selected,
            onDismissRequest = { addToPlaylistSongs = null },
        )
    }

    if (showManageFoldersSheet) {
        BlacklistedFoldersSheet(
            folders = discoveredFolders,
            onToggleBlacklist = { path, isBlacklisted ->
                AppSettings.setFolderBlacklisted(path, isBlacklisted)
                discoveredFolders = discoveredFolders.map { folder ->
                    if (folder.path == path) folder.copy(isBlacklisted = isBlacklisted) else folder
                }
            },
            sheetState = manageFoldersSheetState,
            onDismiss = { showManageFoldersSheet = false },
        )
    }

    zipEntries?.let { entries ->
        AlertDialog(
            onDismissRequest = { if (!isOpeningZipTrack) zipEntries = null },
            title = { Text(stringResource(R.string.folder_zip_tracks, zipArchiveName)) },
            text = {
                LazyColumn(modifier = Modifier.heightIn(max = 440.dp)) {
                    itemsIndexed(entries, key = { index, entry -> "$index:${entry.path}" }) { _, entry ->
                        TextButton(
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !isOpeningZipTrack,
                            onClick = {
                                val archiveUri = zipArchiveUri ?: return@TextButton
                                scope.launch {
                                    isOpeningZipTrack = true
                                    val audio = runCatching {
                                        withContext(Dispatchers.IO) {
                                            ZipAudioArchive.extract(context, archiveUri, entry)
                                        }
                                    }.getOrNull()
                                    isOpeningZipTrack = false
                                    if (audio == null) {
                                        Toast.makeText(context, R.string.folder_zip_extract_failed, Toast.LENGTH_LONG).show()
                                    } else {
                                        zipEntries = null
                                        onSongClick(listOf(audio), 0)
                                    }
                                }
                            },
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text(entry.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    entry.path,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { zipEntries = null }, enabled = !isOpeningZipTrack) {
                    Text(stringResource(R.string.close))
                }
            },
        )
    }
}

@Composable
private fun FolderHeader(
    node: FolderNode,
    rootName: String,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    onAutoRename: () -> Unit,
    onManageFolders: () -> Unit,
    onOpenZip: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val trackCount = pluralStringResource(R.plurals.track_count_plural, node.totalSongCount, node.totalSongCount)
    val folderCount = if (node.subfolders.isNotEmpty()) stringResource(R.string.folder_count, node.subfolders.size) else null
    Column(modifier = modifier.padding(vertical = 8.dp)) {
        Text(
            text = if (node.relativePath.isBlank()) rootName else node.relativePath.replace('/', '›'),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = listOfNotNull(trackCount, folderCount).joinToString(" · "),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (node.totalSongCount > 0) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp).horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FilledTonalButton(onClick = onShuffle, enabled = node.totalSongCount > 1) {
                    Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.shuffle))
                }
                FilledTonalButton(onClick = onPlay) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.play))
                }
                FilledTonalButton(onClick = onAutoRename) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.folder_auto_rename))
                }
            }
        }
        if (node.relativePath.isBlank()) {
            OutlinedButton(onClick = onManageFolders, modifier = Modifier.padding(top = 8.dp)) {
                Icon(Icons.Rounded.FolderOff, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.manage_folders))
            }
        }
        OutlinedButton(onClick = onOpenZip, modifier = Modifier.padding(top = 8.dp)) {
            Icon(Icons.Rounded.Folder, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.folder_open_zip))
        }
    }
}

@Composable
private fun FolderEntry(
    folder: FolderNode,
    selected: Boolean,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
    onBatchTagEditor: (() -> Unit)? = null,
) {
    val folderArtworkFallbackMode by AppSettings.folderArtworkFallbackMode.collectAsStateWithLifecycle()
    val coverArtworkModel = remember(folder.coverSongs, folderArtworkFallbackMode) {
        folder.coverSongs.firstOrNull()?.thumbnailUrl?.artworkAt(ROW_ART_PX)
    }
    val trackCount = pluralStringResource(R.plurals.track_count_plural, folder.totalSongCount, folder.totalSongCount)
    val subfolderCount = if (folder.subfolders.isNotEmpty()) {
        stringResource(R.string.folder_subfolder_count, folder.subfolders.size)
    } else null
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongPress),
        color = if (selected) MaterialTheme.colorScheme.secondaryContainer
        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        shape = RoundedCornerShape(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                coverArtworkModel?.let { artwork ->
                    AsyncImage(
                        model = artwork,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp)),
                    )
                }
                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = stringResource(R.string.selected),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(3.dp)
                            .size(20.dp)
                            .background(MaterialTheme.colorScheme.surface, CircleShape),
                    )
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = folder.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = listOfNotNull(trackCount, subfolderCount).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (onBatchTagEditor != null) {
                var menuExpanded by remember(folder.path) { mutableStateOf(false) }
                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = stringResource(R.string.folder_options),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.folder_batch_tags)) },
                            leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onBatchTagEditor()
                            },
                        )
                    }
                }
            }
            Icon(
                Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

private fun sortFolderSongs(
    songs: List<Song>,
    sort: LocalMusicSort,
    stats: Map<String, com.music.bitchord.feature.localsongactions.domain.model.LocalPlayStats>,
): List<Song> = when (sort) {
    LocalMusicSort.TITLE_ASC -> songs.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title })
    LocalMusicSort.TITLE_DESC -> songs.sortedByDescending { it.title.lowercase(Locale.ROOT) }
    LocalMusicSort.ARTIST_ASC -> songs.sortedWith(
        compareBy<Song, String>(String.CASE_INSENSITIVE_ORDER) { it.artist }
            .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title },
    )
    LocalMusicSort.DATE_ADDED -> songs.sortedByDescending { it.localDateAddedSeconds ?: Long.MIN_VALUE }
    LocalMusicSort.DATE_MODIFIED -> songs.sortedByDescending { it.localDateModifiedSeconds ?: Long.MIN_VALUE }
    LocalMusicSort.DURATION_DESC -> songs.sortedByDescending { it.durationMillis() }
    LocalMusicSort.RECENTLY_PLAYED -> songs.sortedWith(
        compareByDescending<Song> { LocalPlayStatsStore.getStats(it, stats).lastPlayedTimestamp }
            .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title },
    )
    LocalMusicSort.MOST_PLAYED -> songs.sortedWith(
        compareByDescending<Song> { LocalPlayStatsStore.getStats(it, stats).playedCount }
            .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title },
    )
}

@Composable
private fun LocalMusicSort.folderSortLabel(): String = when (this) {
    LocalMusicSort.TITLE_ASC -> stringResource(R.string.sort_title_ascending)
    LocalMusicSort.TITLE_DESC -> stringResource(R.string.sort_title_descending)
    LocalMusicSort.DATE_ADDED -> stringResource(R.string.sort_date_added)
    LocalMusicSort.DATE_MODIFIED -> stringResource(R.string.sort_date_modified)
    LocalMusicSort.ARTIST_ASC -> stringResource(R.string.sort_artist_ascending)
    LocalMusicSort.DURATION_DESC -> "Duration"
    LocalMusicSort.RECENTLY_PLAYED -> stringResource(R.string.sort_recently_played)
    LocalMusicSort.MOST_PLAYED -> stringResource(R.string.sort_most_played)
}

private fun Song.isSameFolderTrack(other: Song): Boolean =
    if (!localPath.isNullOrBlank() && !other.localPath.isNullOrBlank()) {
        localPath.equals(other.localPath, ignoreCase = true)
    } else if (!localUri.isNullOrBlank() && !other.localUri.isNullOrBlank()) {
        localUri == other.localUri
    } else {
        videoId == other.videoId
    }

private fun folderSelectionKey(song: Song): String =
    song.localUri?.takeIf(String::isNotBlank)
        ?: song.localPath?.takeIf(String::isNotBlank)
        ?: song.videoId
