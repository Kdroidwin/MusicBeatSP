package com.music.bitchord.ui.screens

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.MediaStore
import android.util.LruCache
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull
import com.music.bitchord.data.LocalMediaRepository
import com.music.bitchord.data.model.durationMillis
import com.music.bitchord.data.model.artworkAt
import com.music.bitchord.data.model.CARD_ART_PX
import com.music.bitchord.data.model.ROW_ART_PX
import com.music.bitchord.data.model.sortedByAlbumTrackOrder
import com.music.bitchord.feature.artistimage.model.ArtistEntry
import com.music.bitchord.feature.artistimage.model.ArtistImage
import com.music.bitchord.feature.artistimage.data.ArtistArtworkStore
import com.music.bitchord.feature.artistimage.data.ArtistPageModeStore
import com.music.bitchord.feature.artistimage.model.ArtistSort
import com.music.bitchord.feature.artistimage.util.ArtistSplitter
import com.music.bitchord.ui.components.ArtistViewAndSortControls
import com.music.bitchord.feature.localmusic.domain.model.LocalFolder
import com.music.bitchord.feature.localmusic.domain.model.LocalPlaylist
import com.music.bitchord.feature.localmusic.data.LocalPlaylistStore
import com.music.bitchord.feature.localmusic.data.resolvePlaylistSongs
import com.music.bitchord.feature.localmusic.data.LocalFavoritesStore
import com.music.bitchord.feature.localmusic.data.resolveSmartPlaylistSongs
import com.music.bitchord.feature.localmusic.ui.components.LocalFoldersTab
import com.music.bitchord.feature.localmusic.ui.components.LocalPlaylistsTab
import com.music.bitchord.feature.localmusic.ui.components.rememberPlaylistCoverPicker
import com.music.bitchord.feature.localmusic.ui.components.rememberPlaylistLogoPicker
import com.music.bitchord.feature.localmusic.ui.components.BlacklistedFoldersSheet
import com.music.bitchord.feature.localmusic.ui.components.CreatePlaylistDialog
import com.music.bitchord.feature.localmusic.ui.components.SmartPlaylistEditorDialog
import com.music.bitchord.feature.localsongactions.data.LocalPlayStatsStore
import com.music.bitchord.feature.localmusic.ui.components.DrillDownSongList
import com.music.bitchord.feature.localmusic.ui.components.PrefetchArtworkAhead
import com.music.bitchord.feature.localmusic.ui.components.PrefetchVisibleCollectionSongsAhead
import com.music.bitchord.feature.localmusic.ui.components.SongGridCard
import com.music.bitchord.ui.components.FastScroller
import com.music.bitchord.ui.components.SectionIndexer
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import coil3.compose.AsyncImage
import com.music.bitchord.data.model.CARD_ART_PX
import com.music.bitchord.data.model.ROW_ART_PX
import com.music.bitchord.data.model.Song
import com.music.bitchord.R
import com.music.bitchord.ui.components.ExplicitSongTitle
import com.music.bitchord.data.model.artworkAt
import com.music.bitchord.data.model.isSameTrackAs
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.settings.PlayerArtistPageMode
import com.music.bitchord.ui.theme.pageBackgroundColor
import com.music.bitchord.data.settings.LibraryViewType
import com.music.bitchord.ui.theme.ArtworkPalette
import com.music.bitchord.ui.theme.rememberArtworkPalette
import com.music.bitchord.data.settings.LocalMusicSort
import com.music.bitchord.data.settings.CollectionSort
import com.music.bitchord.data.settings.SongSort
import com.music.bitchord.data.settings.LocalLibraryTab
import com.music.bitchord.data.settings.GridKind
import com.music.bitchord.download.DownloadedCollection
import com.music.bitchord.ui.components.MessageState
import com.music.bitchord.ui.components.PAGE_GUTTER
import com.music.bitchord.ui.components.GridTitleOnArt
import com.music.bitchord.ui.components.ScaledGridCells
import com.music.bitchord.ui.components.pinchToResizeGrid
import com.music.bitchord.ui.components.rememberCardCompact
import com.music.bitchord.ui.components.rememberGridColumns
import com.music.bitchord.ui.components.rememberGridTitleOverlay
import com.music.bitchord.ui.components.ROW_DIVIDER_INSET
import com.music.bitchord.ui.components.SongRow
import com.music.bitchord.ui.components.thumbnailBorder
import com.music.bitchord.ui.components.TopBarContentGap
import com.music.bitchord.ui.components.topBarHeight
import com.music.bitchord.feature.localsongactions.ui.LocalSongActionsHelper
import com.music.bitchord.feature.localsongactions.ui.components.LocalAddToPlaylistSheet
import com.music.bitchord.feature.localsongactions.ui.components.LocalDeleteConfirmDialog
import com.music.bitchord.feature.localsongactions.ui.components.LocalSongDetailsSheet
import com.music.bitchord.feature.localsongactions.ui.components.LocalSongDropdownMenu
import com.music.bitchord.feature.localsongactions.data.LocalSongMetadataRetriever
import com.music.bitchord.feature.lyricseditor.ui.LyricsEditorScreen
import com.music.bitchord.feature.tageditor.ui.TagEditorScreen
import com.music.bitchord.feature.tageditor.data.TagLibWriter
import com.music.bitchord.feature.tageditor.domain.model.TagField
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.music.bitchord.ui.haptics.Haptic
import com.music.bitchord.ui.haptics.rememberHaptics
import com.music.bitchord.ui.icons.BitChordIcons
import android.widget.Toast
import androidx.compose.ui.platform.LocalContext
import dev.chrisbanes.haze.HazeState
import java.util.Locale

const val LOCAL_TAB_SONGS = 0
const val LOCAL_TAB_ALBUMS = 1
const val LOCAL_TAB_ARTISTS = 2
const val LOCAL_TAB_FOLDERS = 3
const val LOCAL_TAB_PLAYLISTS = 4
const val LOCAL_TAB_ALBUM_ARTISTS = 5
const val LOCAL_TAB_GENRES = 6
const val LOCAL_TAB_COMPOSERS = 7
const val LOCAL_TAB_YEARS = 8
const val LOCAL_TAB_RECORD_LABELS = 9

private fun localTagMetadataKey(song: Song): String? {
    val rawUri = song.localUri?.trim()?.takeIf(String::isNotEmpty)
    if (rawUri != null) {
        if (rawUri.startsWith("content://", ignoreCase = true) ||
            rawUri.startsWith("file://", ignoreCase = true) || rawUri.startsWith('/')) return rawUri
    }
    return song.localPath?.trim()?.takeIf { it.startsWith('/') }
}

private fun localTagMetadataCacheKey(song: Song): String? =
    localTagMetadataKey(song)?.let { "$it:${song.localDateModifiedSeconds ?: 0L}" }

private data class LocalLibraryTagMetadata(
    val composer: String?,
    val year: Int?,
    val label: String?,
)

/** Shares tag reads between metadata tabs and across top-level navigation changes. */
private object LocalLibraryTagCache {
    private val entries = LruCache<String, LocalLibraryTagMetadata>(12_000)

    fun get(key: String): LocalLibraryTagMetadata? = entries.get(key)

    fun put(key: String, metadata: LocalLibraryTagMetadata) {
        entries.put(key, metadata)
    }
}

/** Keeps the last two local genre indexes so returning to the tab is immediate. */
private object LocalLibraryGenreCache {
    private val entries = LruCache<List<String>, Map<String, List<String>>>(2)

    fun get(sourceKey: List<String>): Map<String, List<String>>? = entries.get(sourceKey)

    fun put(sourceKey: List<String>, groups: Map<String, List<Song>>) {
        entries.put(sourceKey, groups.mapValues { (_, songs) -> songs.map(Song::videoId) })
    }
}

/** Keeps collection rows ready when their top-level tab is recreated. */
private object LocalCollectionEntryCache {
    private val artists = LruCache<String, List<ArtistEntry>>(6)
    private val albums = LruCache<String, List<AlbumEntry>>(6)

    fun artists(key: String): List<ArtistEntry>? = artists.get(key)
    fun putArtists(key: String, value: List<ArtistEntry>) = artists.put(key, value)
    fun albums(key: String): List<AlbumEntry>? = albums.get(key)
    fun putAlbums(key: String, value: List<AlbumEntry>) = albums.put(key, value)
}

private fun localCollectionEntryCacheKey(kind: String, songs: List<Song>, vararg parts: Any?): String =
    buildString {
        append(kind)
        append(':')
        append(songs.size)
        append(':')
        append(songs.hashCode())
        parts.forEach { part ->
            append(':')
            append(part)
        }
    }

private fun shuffleAlbumGroupsKeepTrackOrder(songs: List<Song>): List<Song> {
    val indexed = songs.withIndex()
    val groups = indexed.groupBy { indexedSong ->
        val song = indexedSong.value
        val album = song.albumName?.trim()?.takeIf(String::isNotEmpty)
        if (album == null) "single:${song.localUri ?: song.videoId}"
        else "${song.albumArtist.orEmpty().trim().lowercase(Locale.ROOT)}\u0000${album.lowercase(Locale.ROOT)}"
    }.values.shuffled()

    return groups.flatMap { group -> group.map { it.value }.sortedByAlbumTrackOrder() }
}

/**
 * Local Music folder view with three tabs: Songs (default), Artists, Albums.
 *
 * Also the Downloads folder — the two are the same thing from here, a flat list
 * of tracks on this device, and they read as the same page because they are the
 * same page. What differs is only where the list came from, what to say when it
 * is empty, and whether anything knows how those tracks were *asked* for: see
 * [collections], which is the Downloads folder's alone.
 *
 * Tapping an artist or album name slides in a filtered song list inline, so
 * the tab bar stays visible and Back returns to the grid rather than leaving
 * the screen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocalMusicScreen(
    songs: List<Song>,
    onSongClick: (List<Song>, Int) -> Unit,
    onSongLongPress: (Song) -> Unit,
    onSongSwipe: (Song) -> Unit,
    onShuffle: (List<Song>) -> Unit,
    onShuffleArtist: ((List<Song>) -> Unit)? = null,
    contentPadding: PaddingValues,
    /**
     * Shown in place of the tab content when there are no songs at all — the
     * reason there are none, which "0 songs" on its own doesn't give.
     */
    emptyMessage: String? = null,
    /**
     * One of the Artists / Albums groupings, held rather than tapped — the
     * album/playlist menu, with the rows it covers already in hand. Nothing
     * here has a browse id to fetch, so this is the only way these get one.
     */
    onCollectionLongPress: ((String, List<Song>) -> Unit)? = null,
    /** Artist grouping menu; separate so caller can add artist-specific actions. */
    onArtistLongPress: ((String, List<Song>) -> Unit)? = null,
    /** Opens a local artist through the shared full-page artist experience. */
    onOpenArtistPage: ((String, List<Song>) -> Unit)? = null,
    /**
     * The albums and playlists that were downloaded *as* albums and playlists.
     *
     * They lead the Albums tab, because they are the only entries on it that the
     * user actually asked for by name — the rest are groupings this screen
     * derived from whatever album tag each file happens to carry, which is a
     * good guess and nothing more. A playlist cannot be derived that way at all:
     * its tracks are off forty different releases and no tag on any of them says
     * which playlist they were pulled from, so without this a downloaded
     * playlist simply scattered.
     *
     * Empty for Local Music, where nothing was asked for through this app and
     * the tags are all there is.
     */
    collections: List<DownloadedCollection> = emptyList(),
    isDownloads: Boolean = false,
    currentSong: Song? = null,
    isPlaying: Boolean = false,
    playbackPositionMs: Long = 0L,
    playbackDurationMs: Long = 0L,
    onLyricsEditorPlaybackToggle: ((Song) -> Unit)? = null,
    onLyricsEditorSeek: ((Long) -> Unit)? = null,
    onLyricsEditorPrevious: (() -> Unit)? = null,
    onLyricsEditorNext: (() -> Unit)? = null,
    onArtworkPaletteChanged: ((ArtworkPalette?) -> Unit)? = null,
    /** Deletes the Downloads rows selected through this screen's long-press mode. */
    onDeleteDownloads: ((List<Song>) -> Unit)? = null,
    initialTab: Int = LOCAL_TAB_SONGS,
    showTabRow: Boolean = false,
    modifier: Modifier = Modifier,
    onPlayNext: ((Song) -> Unit)? = null,
    onAddToQueue: ((Song) -> Unit)? = null,
    onDeleteSong: ((Song) -> Unit)? = null,
    onSongTagsOrLyricsSaved: ((Song, String?) -> Unit)? = null,
    onSongMetadataUpdated: ((Song) -> Unit)? = null,
    isRefreshing: Boolean = false,
    onRefresh: (() -> Unit)? = null,
    initialDrillDownLabel: String? = null,
    onDrillDownDismiss: (() -> Unit)? = null,
    onCollectionNavigationChanged: ((Boolean, (() -> Unit)?) -> Unit)? = null,
    /** Shows the floating shuffle action for the main Songs tab only. */
    showSongsShuffleFab: Boolean = false,
    /** One-shot shuffle playback for Songs-tab action; collection shuffles keep their existing mode. */
    onShuffleSongsTab: ((List<Song>) -> Unit)? = null,
    hazeState: HazeState? = null,
) {
    val context = LocalContext.current
    val folderArtworkFallbackMode by AppSettings.folderArtworkFallbackMode.collectAsStateWithLifecycle()
    val choosePlaylistCover = rememberPlaylistCoverPicker { playlistId, uri ->
        LocalPlaylistStore.setPlaylistCover(playlistId, uri)
    }
    val choosePlaylistLogo = rememberPlaylistLogoPicker { playlistId, uri ->
        LocalPlaylistStore.setPlaylistLogo(playlistId, uri)
    }
    var activeMenuSong by remember { mutableStateOf<Song?>(null) }
    var detailsSong by remember { mutableStateOf<Song?>(null) }
    var tagEditorSong by remember { mutableStateOf<Song?>(null) }
    var tagEditorBatchSongs by remember { mutableStateOf<List<Song>?>(null) }
    var lyricsEditorSong by remember { mutableStateOf<Song?>(null) }
    var deleteSong by remember { mutableStateOf<Song?>(null) }
    var showAlbumPlaybackSettings by remember { mutableStateOf(false) }
    var addToPlaylistSongs by remember { mutableStateOf<List<Song>?>(null) }
    var showRemoveFromPlaylistDialog by remember { mutableStateOf(false) }
    var showBulkArtistEdit by remember { mutableStateOf(false) }
    var bulkArtistName by remember { mutableStateOf("") }
    var pendingBulkArtistSongs by remember { mutableStateOf<List<Song>?>(null) }
    val bulkArtistEditScope = rememberCoroutineScope()
    var pendingBulkArtworkWrite by remember { mutableStateOf<PendingLocalArtworkWrite?>(null) }
    var artworkPermissionUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var approvedArtworkUris by remember { mutableStateOf<Set<String>>(emptySet()) }
    var bulkArtworkPickerTargets by remember { mutableStateOf<List<Song>>(emptyList()) }
    var selectedSongIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectedAlbumKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    var launchBulkArtworkPermission by remember {
        mutableStateOf<((IntentSenderRequest) -> Unit)?>(null)
    }

    suspend fun applyBulkArtwork(targets: List<Song>, artwork: TagLibWriter.PreparedArtwork) {
        val uniqueTargets = targets.distinctBy { it.localUri ?: it.localPath ?: it.videoId }
        val updated = withContext(Dispatchers.IO) {
            uniqueTargets.filter { song -> TagLibWriter.writeArtwork(context, song, artwork) }
        }
        Toast.makeText(
            context,
            context.getString(R.string.bulk_artwork_saved, updated.size, uniqueTargets.size),
            Toast.LENGTH_LONG,
        ).show()
        if (updated.isNotEmpty()) onDeleteSong?.invoke(updated.first())
        pendingBulkArtworkWrite = null
        artworkPermissionUris = emptyList()
        approvedArtworkUris = emptySet()
        selectedSongIds = emptySet()
        selectedAlbumKeys = emptySet()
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
                    Process.myPid(),
                    Process.myUid(),
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                ) != android.content.pm.PackageManager.PERMISSION_GRANTED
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
                bulkArtistEditScope.launch { applyBulkArtwork(pending.songs, pending.artwork) }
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
                    Process.myPid(),
                    Process.myUid(),
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                ) != android.content.pm.PackageManager.PERMISSION_GRANTED
            }
        } else emptyList()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && needsApproval.isNotEmpty()) {
            val request = runCatching {
                MediaStore.createWriteRequest(context.contentResolver, needsApproval.take(2_000))
            }.getOrNull()
            if (request != null) {
                pendingBulkArtworkWrite = PendingLocalArtworkWrite(targets, artwork)
                artworkPermissionUris = needsApproval.take(2_000)
                bulkArtworkPermission.launch(IntentSenderRequest.Builder(request.intentSender).build())
            } else {
                Toast.makeText(context, R.string.bulk_artwork_permission_denied, Toast.LENGTH_LONG).show()
            }
        } else {
            bulkArtistEditScope.launch { applyBulkArtwork(targets, artwork) }
        }
    }

    val bulkArtworkPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        val targets = bulkArtworkPickerTargets
        bulkArtworkPickerTargets = emptyList()
        if (uri != null && targets.isNotEmpty()) {
            bulkArtistEditScope.launch {
                val artwork = TagLibWriter.prepareArtwork(context, uri)
                if (artwork == null) {
                    Toast.makeText(context, R.string.bulk_artwork_invalid, Toast.LENGTH_LONG).show()
                } else {
                    requestBulkArtworkPermission(targets, artwork)
                }
            }
        }
    }

    // Which top-level tab is selected.
    var selectedTab by rememberSaveable { mutableIntStateOf(initialTab) }
    var quickSearchActive by rememberSaveable(initialTab) { mutableStateOf(false) }
    var quickSearchQuery by rememberSaveable(initialTab) { mutableStateOf("") }
    val visibleLocalLibraryTabs by AppSettings.visibleLocalLibraryTabs.collectAsStateWithLifecycle()
    val lucideTabIcons by AppSettings.lucideTabIcons.collectAsStateWithLifecycle()
    val localLibraryTabOrder by AppSettings.localLibraryTabOrder.collectAsStateWithLifecycle()
    val artistSlashSeparators by AppSettings.artistSlashSeparators.collectAsStateWithLifecycle()
    val artistSlashSeparatorExceptions by AppSettings.artistSlashSeparatorExceptions.collectAsStateWithLifecycle()
    val displayedLocalTabs = remember(visibleLocalLibraryTabs, localLibraryTabOrder, isDownloads, showTabRow) {
        val allowedTabs = if (showTabRow) visibleLocalLibraryTabs else LocalLibraryTab.entries.toSet()
        localLibraryTabOrder
            .filter { it in allowedTabs }
            .filterNot { isDownloads && it in setOf(LocalLibraryTab.FOLDERS, LocalLibraryTab.PLAYLISTS) }
            .map(LocalLibraryTab::ordinal)
    }
    var genreGroups by remember { mutableStateOf<Map<String, List<Song>>>(emptyMap()) }
    var genresLoaded by remember { mutableStateOf(false) }
    var genresLoading by remember { mutableStateOf(false) }
    val genreCandidates = remember(songs) {
        songs.filter { mediaStoreGenreAudioKey(it) != null || localTagMetadataKey(it) != null }
    }
    val genreSourceKey = remember(genreCandidates) {
        genreCandidates.map {
            val identity = it.localUri?.takeIf(String::isNotBlank)
                ?: it.localPath?.takeIf(String::isNotBlank)
                ?: it.videoId
            "$identity:${it.localDateModifiedSeconds ?: 0L}"
        }
    }
    var loadedGenreSourceKey by remember { mutableStateOf<List<String>?>(null) }
    var activeGenreLoadToken by remember { mutableStateOf<Any?>(null) }
    LaunchedEffect(selectedTab, genreSourceKey) {
        if (selectedTab != LOCAL_TAB_GENRES || loadedGenreSourceKey == genreSourceKey) return@LaunchedEffect
        val requestedKey = genreSourceKey
        val cachedGroups = LocalLibraryGenreCache.get(requestedKey)
        if (cachedGroups != null) {
            val songsById = genreCandidates.associateBy(Song::videoId)
            genreGroups = cachedGroups.mapValues { (_, ids) -> ids.mapNotNull(songsById::get) }
            loadedGenreSourceKey = requestedKey
            genresLoaded = true
            genresLoading = false
            return@LaunchedEffect
        }
        val requestToken = Any()
        genresLoaded = false
        genresLoading = true
        activeGenreLoadToken = requestToken
        val timeoutJob = launch {
            delay(30_000L)
            if (activeGenreLoadToken === requestToken) {
                Log.w("LocalMusicScreen", "Genre lookup exceeded the loading limit")
                genreGroups = emptyMap()
                genresLoaded = true
                genresLoading = false
            }
        }
        try {
            val grouped = withContext(Dispatchers.IO) { readMediaStoreGenreGroups(context, genreCandidates) }
            if (activeGenreLoadToken === requestToken) {
                genreGroups = grouped
                LocalLibraryGenreCache.put(requestedKey, grouped)
                loadedGenreSourceKey = requestedKey
                genresLoaded = true
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Log.w("LocalMusicScreen", "Could not finish reading local genre tags", error)
            if (activeGenreLoadToken === requestToken) {
                genreGroups = emptyMap()
                genresLoaded = true
            }
        } finally {
            timeoutJob.cancel()
            if (activeGenreLoadToken === requestToken) {
                activeGenreLoadToken = null
                genresLoading = false
            }
        }
    }

    // Composer and record-label tabs are optional and hidden for new installs,
    // so do not open every audio file on the normal library scan. Read tag data
    // once, off the UI thread, only when one of these metadata tabs is opened.
    // The list object already changes when the repository publishes a refresh.
    // A sorted URI signature walked and sorted the whole library on the main
    // thread before the metadata screen could even start loading.
    val tagMetadataSourceKey = remember(songs) { Any() }
    var tagMetadataByKey by remember(tagMetadataSourceKey) {
        mutableStateOf<Map<String, LocalLibraryTagMetadata>>(emptyMap())
    }
    var tagMetadataLoadedForYears by remember(tagMetadataSourceKey) { mutableStateOf(false) }
    var tagMetadataLoadedForAll by remember(tagMetadataSourceKey) { mutableStateOf(false) }
    var tagMetadataLoading by remember(tagMetadataSourceKey) { mutableStateOf(false) }
    var tagMetadataProgress by remember(tagMetadataSourceKey) { mutableIntStateOf(0) }
    LaunchedEffect(selectedTab, tagMetadataSourceKey) {
        val needsAllTags = selectedTab == LOCAL_TAB_COMPOSERS || selectedTab == LOCAL_TAB_RECORD_LABELS
        val needsYearBackfill = selectedTab == LOCAL_TAB_YEARS &&
            songs.any { song ->
                song.releaseYear == null && localTagMetadataCacheKey(song)
                    ?.let { LocalLibraryTagCache.get(it) == null } == true
            }
        if ((!needsAllTags && !needsYearBackfill) ||
            (needsAllTags && tagMetadataLoadedForAll) ||
            (!needsAllTags && tagMetadataLoadedForYears)
        ) return@LaunchedEffect
        tagMetadataLoading = true
        val candidates = songs.distinctBy(::localTagMetadataCacheKey)
            .filter { song ->
                localTagMetadataCacheKey(song)?.let { LocalLibraryTagCache.get(it) == null } == true
            }
            .filter { needsAllTags || it.releaseYear == null }
        try {
            val loaded = withContext(Dispatchers.IO) {
                buildMap {
                    val readPermits = Semaphore(4)
                    candidates.chunked(24).forEachIndexed { batchIndex, batch ->
                        currentCoroutineContext().ensureActive()
                        val batchResults = coroutineScope {
                            batch.map { song ->
                                async(Dispatchers.IO) {
                                    val key = localTagMetadataCacheKey(song) ?: return@async null
                                    readPermits.withPermit {
                                        try {
                                            val tags = TagLibWriter.readTags(context, song, readArtwork = false)
                                            val year = Regex("\\d{4}").find(tags.year)?.value?.toIntOrNull()
                                                ?.takeIf { it in 1000..9999 }
                                            val metadata = LocalLibraryTagMetadata(
                                                composer = tags.composer.trim().takeIf(String::isNotBlank),
                                                year = year,
                                                label = tags.publisher.trim().takeIf(String::isNotBlank),
                                            )
                                            LocalLibraryTagCache.put(key, metadata)
                                            key to metadata
                                        } catch (cancelled: CancellationException) {
                                            throw cancelled
                                        } catch (_: Exception) {
                                            null
                                        }
                                    }
                                }
                            }.awaitAll()
                        }
                        batchResults.filterNotNull().forEach { (key, song) -> put(key, song) }
                        val completed = minOf((batchIndex + 1) * 24, candidates.size)
                        if (completed == candidates.size || completed % 24 == 0) {
                            withContext(Dispatchers.Main.immediate) { tagMetadataProgress = completed }
                        }
                    }
                }
            }
            tagMetadataByKey = loaded
            if (needsAllTags) {
                tagMetadataLoadedForAll = true
                tagMetadataLoadedForYears = true
            } else {
                tagMetadataLoadedForYears = true
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Log.w("LocalMusicScreen", "Could not read local composer, year, and label tags", error)
            if (needsAllTags) {
                tagMetadataLoadedForAll = true
                tagMetadataLoadedForYears = true
            } else {
                tagMetadataLoadedForYears = true
            }
        } finally {
            tagMetadataLoading = false
        }
    }
    val tagEnrichedSongs = remember(songs, tagMetadataByKey) {
        songs.map { song ->
            val key = localTagMetadataCacheKey(song)
            val metadata = key?.let { tagMetadataByKey[it] } ?: key?.let { LocalLibraryTagCache.get(it) }
            if (metadata == null) song else song.copy(
                composer = metadata.composer,
                releaseYear = metadata.year ?: song.releaseYear,
                recordLabel = metadata.label,
            )
        }
    }
    val metadataGroups by produceState(
        initialValue = emptyMap(),
        tagEnrichedSongs,
        selectedTab,
    ) {
        if (selectedTab in setOf(LOCAL_TAB_COMPOSERS, LOCAL_TAB_YEARS, LOCAL_TAB_RECORD_LABELS)) {
            value = withContext(Dispatchers.Default) {
                val keyed = tagEnrichedSongs.mapNotNull { song ->
                    val name = when (selectedTab) {
                        LOCAL_TAB_COMPOSERS -> song.composer
                        LOCAL_TAB_YEARS -> song.releaseYear?.toString()
                        LOCAL_TAB_RECORD_LABELS -> song.recordLabel
                        else -> null
                    }?.trim()?.takeIf(String::isNotBlank) ?: return@mapNotNull null
                    name to song
                }
                keyed.groupBy({ it.first }, { it.second })
                    .toSortedMap(String.CASE_INSENSITIVE_ORDER)
            }
        } else {
            value = emptyMap()
        }
    }

    LaunchedEffect(initialTab) {
        selectedTab = initialTab.takeIf { it in displayedLocalTabs }
            ?: displayedLocalTabs.firstOrNull()
            ?: LOCAL_TAB_SONGS
    }
    LaunchedEffect(displayedLocalTabs) {
        if (selectedTab !in displayedLocalTabs) {
            selectedTab = displayedLocalTabs.firstOrNull() ?: LOCAL_TAB_SONGS
        }
    }

    // Narrows whichever tab is showing — songs by title/artist/album, artists
    // and albums by name. Not saved across process death: a filter left on a
    val sortOrder by if (isDownloads) {
        AppSettings.downloadedMusicSort.collectAsStateWithLifecycle()
    } else {
        AppSettings.localMusicSort.collectAsStateWithLifecycle()
    }
    val artistSort by if (isDownloads) {
        AppSettings.downloadedArtistSort.collectAsStateWithLifecycle()
    } else {
        AppSettings.localArtistSort.collectAsStateWithLifecycle()
    }
    val artistManualOrder by if (isDownloads) {
        AppSettings.downloadedArtistManualOrder.collectAsStateWithLifecycle()
    } else {
        AppSettings.localArtistManualOrder.collectAsStateWithLifecycle()
    }
    val albumArtistManualOrder by if (isDownloads) {
        AppSettings.downloadedAlbumArtistManualOrder.collectAsStateWithLifecycle()
    } else {
        AppSettings.localAlbumArtistManualOrder.collectAsStateWithLifecycle()
    }
    val albumSort by if (isDownloads) {
        AppSettings.downloadedAlbumSort.collectAsStateWithLifecycle()
    } else {
        AppSettings.localAlbumSort.collectAsStateWithLifecycle()
    }
    val albumManualOrder by if (isDownloads) {
        AppSettings.downloadedAlbumManualOrder.collectAsStateWithLifecycle()
    } else {
        AppSettings.localAlbumManualOrder.collectAsStateWithLifecycle()
    }
    val songsViewType by if (isDownloads) {
        AppSettings.downloadedSongsViewType.collectAsStateWithLifecycle()
    } else {
        AppSettings.localSongsViewType.collectAsStateWithLifecycle()
    }
    val albumsViewType by if (isDownloads) {
        AppSettings.downloadedAlbumsViewType.collectAsStateWithLifecycle()
    } else {
        AppSettings.localAlbumsViewType.collectAsStateWithLifecycle()
    }
    val artistsViewType by if (isDownloads) {
        AppSettings.downloadedArtistsViewType.collectAsStateWithLifecycle()
    } else {
        AppSettings.localArtistsViewType.collectAsStateWithLifecycle()
    }
    val localFolderHierarchy by AppSettings.localFolderHierarchy.collectAsStateWithLifecycle()
    val hideLocalQuickSearch by AppSettings.hideLocalQuickSearch.collectAsStateWithLifecycle()
    val showCollectionSongArtwork by AppSettings.showCollectionSongArtwork.collectAsStateWithLifecycle()
    val fullScreenCollectionArtwork by AppSettings.fullScreenCollectionArtwork.collectAsStateWithLifecycle()
    val keepCollectionArtworkAspectRatio by AppSettings.keepCollectionArtworkAspectRatio.collectAsStateWithLifecycle()
    val artistsOpenAlbums by AppSettings.artistsOpenAlbums.collectAsStateWithLifecycle()
    val shuffleArtistAlbums by AppSettings.shuffleArtistAlbums.collectAsStateWithLifecycle()
    val onlineAlbumArtistArtwork by AppSettings.onlineAlbumArtistArtwork.collectAsStateWithLifecycle()
    val artistDeezerArtworkEnabled by AppSettings.artistDeezerArtworkEnabled.collectAsStateWithLifecycle()
    val playerArtistPageMode by AppSettings.playerArtistPageMode.collectAsStateWithLifecycle()
    val playlistTrackMenuUsesArtworkColor by AppSettings.playlistTrackMenuUsesArtworkColor.collectAsStateWithLifecycle()
    val playlistTrackMenuSortStyle by AppSettings.playlistTrackMenuSortStyle.collectAsStateWithLifecycle()
    val offlineMode by AppSettings.offlineMode.collectAsStateWithLifecycle()
    val drillDownViewType by if (isDownloads) {
        AppSettings.downloadedDrillDownSongsViewType.collectAsStateWithLifecycle()
    } else {
        AppSettings.localDrillDownSongsViewType.collectAsStateWithLifecycle()
    }
    // Kept separately from the tracks selected for deletion: different albums
    // can share tracks, so inferring an album's selection from those track ids
    // made one held playlist appear to select unrelated albums.
    val scope = rememberCoroutineScope()
    val blacklistedFolders by AppSettings.blacklistedFolders.collectAsStateWithLifecycle()
    val localPlaylists by LocalPlaylistStore.playlists.collectAsStateWithLifecycle()
    val smartPlaylistsEnabled by AppSettings.smartPlaylistsEnabled.collectAsStateWithLifecycle()
    val favoriteIds by LocalFavoritesStore.favoriteIds.collectAsStateWithLifecycle()
    val detailSongSorts by AppSettings.detailSongSorts.collectAsStateWithLifecycle()
    val playStatsRevision by LocalPlayStatsStore.revision.collectAsStateWithLifecycle()
    var playStatsSnapshot by remember(context) {
        mutableStateOf<Map<String, com.music.bitchord.feature.localsongactions.domain.model.LocalPlayStats>>(emptyMap())
    }
    LaunchedEffect(context, playStatsRevision) {
        playStatsSnapshot = withContext(Dispatchers.IO) { LocalPlayStatsStore.snapshot(context) }
    }
    val sortedSongs by produceState(songs, songs, sortOrder, playStatsSnapshot) {
        value = withContext(Dispatchers.Default) { songs.sortedForLibrary(sortOrder, playStatsSnapshot) }
    }
    // Prepare the adjacent collection tabs off the UI thread while the Songs
    // tab is already open. Their produceState initial value can then come from
    // this snapshot instead of briefly mounting an empty list on every visit.
    LaunchedEffect(
        initialTab,
        songs,
        sortedSongs,
        collections,
        sortOrder,
        artistSort,
        artistManualOrder,
        albumSort,
        albumManualOrder,
        playStatsRevision,
        playStatsSnapshot,
        artistSlashSeparators,
        artistSlashSeparatorExceptions,
        isDownloads,
    ) {
        if (initialTab != LOCAL_TAB_SONGS) return@LaunchedEffect
        val artistKey = localCollectionEntryCacheKey(
            "artists:$isDownloads",
            sortedSongs,
            sortOrder,
            artistSort,
            artistManualOrder.hashCode(),
            playStatsRevision,
            playStatsSnapshot.hashCode(),
            context.getString(R.string.unknown_artist),
            artistSlashSeparators.hashCode(),
            artistSlashSeparatorExceptions.hashCode(),
        )
        val albumArtistKey = localCollectionEntryCacheKey(
            "album-artists:$isDownloads",
            sortedSongs,
            sortOrder,
            artistSort,
            albumArtistManualOrder.hashCode(),
            playStatsRevision,
            playStatsSnapshot.hashCode(),
        )
        val albumKey = localCollectionEntryCacheKey(
            "albums:$isDownloads",
            sortedSongs,
            sortOrder,
            System.identityHashCode(collections),
            albumSort,
            albumManualOrder.hashCode(),
            playStatsRevision,
            playStatsSnapshot.hashCode(),
        )
        withContext(Dispatchers.Default) {
            if (LocalCollectionEntryCache.artists(artistKey) == null) {
                val grouped = ArtistSplitter.groupSongsByArtist(
                    sortedSongs,
                    context.getString(R.string.unknown_artist),
                    artistSlashSeparators,
                )
                LocalCollectionEntryCache.putArtists(
                    artistKey,
                    sortArtistEntries(grouped, artistSort, artistManualOrder, playStatsSnapshot),
                )
            }
            if (LocalCollectionEntryCache.artists(albumArtistKey) == null) {
                val grouped = sortedSongs
                    .filter { !it.albumArtist.isNullOrBlank() }
                    .groupBy { it.albumArtist!!.trim().lowercase(Locale.ROOT) }
                    .map { (_, tracks) ->
                        val displayName = tracks.first().albumArtist!!.trim()
                        ArtistEntry(
                            name = displayName,
                            songs = tracks,
                            thumbnailUrl = tracks.firstNotNullOfOrNull { it.thumbnailUrl },
                            key = "album-artist:${displayName.lowercase(Locale.ROOT)}",
                        )
                    }
                LocalCollectionEntryCache.putArtists(
                    albumArtistKey,
                    sortArtistEntries(grouped, artistSort, albumArtistManualOrder, playStatsSnapshot),
                )
            }
            if (LocalCollectionEntryCache.albums(albumKey) == null) {
                LocalCollectionEntryCache.putAlbums(
                    albumKey,
                    sortAlbumEntries(
                        albumEntries(sortedSongs, collections),
                        albumSort,
                        albumManualOrder,
                        playStatsSnapshot,
                    ),
                )
            }
        }
    }
    var smartPlaylistSongs by remember { mutableStateOf<Map<String, List<Song>>>(emptyMap()) }
    val smartPlaylistTrackCounts = remember(smartPlaylistSongs) {
        smartPlaylistSongs.mapValues { (_, matchingSongs) -> matchingSongs.size }
    }
    var discoveredFolders by remember { mutableStateOf<List<LocalFolder>>(emptyList()) }
    var showManageFoldersSheet by remember { mutableStateOf(false) }
    val manageFoldersSheetState = rememberModalBottomSheetState()
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var showCreateSmartPlaylistDialog by remember { mutableStateOf(false) }
    var playlistToRename by remember { mutableStateOf<LocalPlaylist?>(null) }
    var smartPlaylistToEdit by remember { mutableStateOf<LocalPlaylist?>(null) }

    LaunchedEffect(localPlaylists, songs, playStatsSnapshot, favoriteIds) {
        smartPlaylistSongs = emptyMap()
        val definitions = localPlaylists.filter { it.smartDefinition != null }
        smartPlaylistSongs = withContext(Dispatchers.Default) {
            definitions.associate { playlist ->
                playlist.id to resolveSmartPlaylistSongs(
                    definition = requireNotNull(playlist.smartDefinition),
                    librarySongs = songs,
                    playStats = playStatsSnapshot,
                    favoriteIds = favoriteIds,
                )
            }
        }
    }

    LaunchedEffect(context, songs, isRefreshing) {
        // Refresh the folder index after the MediaStore scan has completed.
        // Reading it when the pull starts races the scan and leaves newly
        // added folders out until the screen is reopened.
        if (!isRefreshing) {
            discoveredFolders = LocalMediaRepository.getAllDiscoveredFolders(context)
        }
    }

    val selectingSongs = selectedSongIds.isNotEmpty()

    fun songSelectionKey(song: Song): String = song.localUri ?: song.videoId

    fun toggleDownloadSelection(song: Song) {
        val key = songSelectionKey(song)
        selectedSongIds = selectedSongIds.let { selected ->
            if (key in selected) selected - key else selected + key
        }
    }

    fun toggleAlbumSelection(entry: AlbumEntry) {
        val albumIds = entry.songs.mapTo(linkedSetOf(), ::songSelectionKey)
        if (entry.key in selectedAlbumKeys) {
            selectedAlbumKeys = selectedAlbumKeys - entry.key
            selectedSongIds = selectedSongIds - albumIds
        } else {
            selectedAlbumKeys = selectedAlbumKeys + entry.key
            selectedSongIds = selectedSongIds + albumIds
        }
    }

    fun selectedAlbumSongs(entries: List<AlbumEntry>): List<Song> {
        val selectedKeys = selectedAlbumKeys
        val selectedIds = selectedSongIds
        return entries.asSequence()
            .filter { it.key in selectedKeys }
            .flatMap { it.songs.asSequence() }
            .distinctBy(::songSelectionKey)
            .filter { songSelectionKey(it) in selectedIds }
            .toList()
    }

    fun toggleAllAlbums(visibleAlbums: List<AlbumEntry>, allAlbums: List<AlbumEntry>) {
        val visibleKeys = visibleAlbums.mapTo(linkedSetOf(), AlbumEntry::key)
        if (visibleKeys.isEmpty()) return
        val nextKeys = if (visibleKeys.all { it in selectedAlbumKeys }) {
            selectedAlbumKeys - visibleKeys
        } else {
            selectedAlbumKeys + visibleKeys
        }
        selectedAlbumKeys = nextKeys
        selectedSongIds = allAlbums.asSequence()
            .filter { it.key in nextKeys }
            .flatMap { it.songs.asSequence() }
            .mapTo(linkedSetOf(), ::songSelectionKey)
    }

    var drillDownSongs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var drillDownLabel by remember { mutableStateOf<String?>(null) }
    var drillDownIsArtist by remember { mutableStateOf(false) }
    var parentArtistAlbums by remember { mutableStateOf<List<AlbumEntry>?>(null) }
    var parentArtistLabel by remember { mutableStateOf<String?>(null) }

    suspend fun writeBulkArtistTags(targets: List<Song>) {
        val updatedTracks = withContext(Dispatchers.IO) {
            buildList {
                targets.distinctBy(::songSelectionKey).forEach { song ->
                    runCatching {
                        val current = TagLibWriter.readTags(context, song)
                        val updated = current.copy(artist = bulkArtistName.trim())
                        if (TagLibWriter.writeTags(context, song, updated)) add(song to updated)
                    }
                }
            }
        }
        val refreshedTracks = updatedTracks.map { (song, tags) ->
            song.copy(
                title = tags.title.trim().ifBlank { song.title },
                artist = tags.artist.trim().ifBlank { "Unknown Artist" },
                albumName = tags.album.trim().takeIf(String::isNotBlank),
                albumArtist = tags.albumArtist.trim().takeIf(String::isNotBlank),
            ) to tags
        }
        refreshedTracks.forEach { (updatedSong, tags) ->
            LocalPlaylistStore.updateEditedSongMetadata(
                song = updatedSong,
                title = tags.title,
                artist = tags.artist,
                albumName = tags.album,
                albumArtist = tags.albumArtist,
            )
            onSongMetadataUpdated?.invoke(updatedSong)
            onSongTagsOrLyricsSaved?.invoke(updatedSong, null)
        }
        if (refreshedTracks.isNotEmpty()) {
            val updatedByKey = refreshedTracks.associate { (updatedSong, _) ->
                songSelectionKey(updatedSong) to updatedSong
            }
            val updatedKeys = updatedByKey.keys
            val currentArtistKeys = drillDownSongs.mapTo(mutableSetOf(), ::songSelectionKey)
            if (
                drillDownIsArtist && currentArtistKeys.isNotEmpty() &&
                currentArtistKeys.all { it in updatedKeys }
            ) {
                drillDownLabel = bulkArtistName.trim()
            }
            val parentArtistKeys = parentArtistAlbums.orEmpty()
                .flatMap(AlbumEntry::songs)
                .mapTo(mutableSetOf(), ::songSelectionKey)
            if (parentArtistKeys.isNotEmpty() && parentArtistKeys.all { it in updatedKeys }) {
                parentArtistLabel = bulkArtistName.trim()
            }
            drillDownSongs = drillDownSongs.map { song -> updatedByKey[songSelectionKey(song)] ?: song }
            onDeleteSong?.invoke(refreshedTracks.first().first)
        }
        Toast.makeText(
            context,
            context.getString(R.string.bulk_tag_saved, updatedTracks.size, targets.size),
            Toast.LENGTH_LONG,
        ).show()
        showBulkArtistEdit = false
        bulkArtistName = ""
        selectedSongIds = emptySet()
        selectedAlbumKeys = emptySet()
    }

    val bulkArtistWritePermission = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        val targets = pendingBulkArtistSongs.orEmpty()
        pendingBulkArtistSongs = null
        if (result.resultCode == Activity.RESULT_OK && targets.isNotEmpty()) {
            bulkArtistEditScope.launch { writeBulkArtistTags(targets) }
        } else if (targets.isNotEmpty()) {
            Toast.makeText(context, R.string.bulk_tag_permission_denied, Toast.LENGTH_LONG).show()
        }
    }

    fun saveBulkArtistTags(targets: List<Song>) {
        val mediaUris = targets.mapNotNull { song ->
            TagLibWriter.permissionUriForSong(context, song)
                ?.takeIf { it.authority == MediaStore.AUTHORITY }
        }.distinct()
        val needsApproval = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            mediaUris.filter { uri ->
                context.checkUriPermission(
                    uri,
                    Process.myPid(),
                    Process.myUid(),
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                ) != android.content.pm.PackageManager.PERMISSION_GRANTED
            }
        } else emptyList()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && needsApproval.isNotEmpty()) {
            val request = runCatching { MediaStore.createWriteRequest(context.contentResolver, needsApproval) }.getOrNull()
            if (request != null) {
                pendingBulkArtistSongs = targets
                bulkArtistWritePermission.launch(IntentSenderRequest.Builder(request.intentSender).build())
                return
            }
        }
        bulkArtistEditScope.launch { writeBulkArtistTags(targets) }
    }

    // When non-null, we are showing a drill-down list for that artist or album.
    var drillDownPlaylistId by remember { mutableStateOf<String?>(null) }
    var drillDownFolderPath by remember { mutableStateOf<String?>(null) }
    val drillDownIsSmartPlaylist = remember(localPlaylists, drillDownPlaylistId) {
        localPlaylists.firstOrNull { it.id == drillDownPlaylistId }?.smartDefinition != null
    }
    // The release's own cover, for the drill-down header. Only a downloaded
    // album or playlist has one worth showing — a tag-derived grouping's
    // "artwork" is just whichever of its rows happened to be first.
    var drillDownArt by remember { mutableStateOf<String?>(null) }
    var drillDownShowsAlbums by remember { mutableStateOf(false) }
    var drillDownFullScreenArtwork by remember { mutableStateOf(false) }
    var drillDownAlbumEntries by remember { mutableStateOf<List<AlbumEntry>?>(null) }

    // A drill-down playlist initially resolves its IDs against the current
    // library snapshot. Tag edits refresh `songs`, so resolve the same stored
    // IDs again to keep both the visible rows and playback metadata current.
    // This does not write to the playlist or change its saved track order.
    LaunchedEffect(songs, localPlaylists, drillDownPlaylistId, smartPlaylistSongs) {
        val playlistId = drillDownPlaylistId ?: return@LaunchedEffect
        val playlist = localPlaylists.firstOrNull { it.id == playlistId } ?: return@LaunchedEffect
        val refreshedSongs = if (playlist.smartDefinition != null) {
            smartPlaylistSongs[playlistId] ?: emptyList()
        } else {
            resolvePlaylistSongs(playlist, songs)
        }
        if (refreshedSongs != drillDownSongs) {
            drillDownSongs = refreshedSongs
            drillDownArt = playlist.customCoverUrl
                ?: playlist.coverUrl
                ?: refreshedSongs.firstNotNullOfOrNull { it.thumbnailUrl }
        }
    }

    // Keep an open artist page (and its album grouping) aligned with edited
    // MediaStore rows. Playlist pages are resolved by the effect above, but
    // artist details used to retain the old Song objects until they were
    // closed and reopened.
    LaunchedEffect(
        songs,
        drillDownLabel,
        drillDownIsArtist,
        drillDownShowsAlbums,
        drillDownFullScreenArtwork,
        drillDownPlaylistId,
        parentArtistLabel,
        parentArtistAlbums != null,
    ) {
        val detailLabel = drillDownLabel
        if (drillDownIsArtist && !detailLabel.isNullOrBlank()) {
            val refreshedArtistSongs = songs.filter { ArtistSplitter.matchesArtist(it.artist, detailLabel) }
            if (refreshedArtistSongs != drillDownSongs) drillDownSongs = refreshedArtistSongs
            if (drillDownShowsAlbums) {
                drillDownAlbumEntries = albumEntries(refreshedArtistSongs, emptyList())
            }
        } else if (
            drillDownFullScreenArtwork && !drillDownShowsAlbums &&
            drillDownPlaylistId == null && !detailLabel.isNullOrBlank()
        ) {
            val artistScope = parentArtistLabel.takeIf { parentArtistAlbums != null }
            val refreshedAlbumSongs = songs
                .filter {
                    it.albumName?.equals(detailLabel, ignoreCase = true) == true &&
                        (artistScope.isNullOrBlank() || ArtistSplitter.matchesArtist(it.artist, artistScope))
                }
                .sortedByAlbumTrackOrder()
            if ((refreshedAlbumSongs.isNotEmpty() || !artistScope.isNullOrBlank()) && refreshedAlbumSongs != drillDownSongs) {
                drillDownSongs = refreshedAlbumSongs
            }
        }
        val parentLabel = parentArtistLabel
        if (parentArtistAlbums != null && !parentLabel.isNullOrBlank()) {
            val refreshedParentSongs = songs.filter { ArtistSplitter.matchesArtist(it.artist, parentLabel) }
            parentArtistAlbums = albumEntries(refreshedParentSongs, emptyList())
        }
    }

    val inDrillDown = drillDownLabel != null
    val drillDownSortKey = when {
        drillDownLabel.isNullOrBlank() -> null
        drillDownPlaylistId != null -> "local:playlist:${drillDownPlaylistId}"
        drillDownIsArtist -> "local:artist:${drillDownLabel}"
        drillDownFullScreenArtwork -> "local:album:${drillDownLabel}"
        drillDownFolderPath != null -> "local:folder:${drillDownFolderPath}"
        else -> null
    }
    val selectedDrillDownSort = drillDownSortKey?.let(detailSongSorts::get) ?: SongSort.DEFAULT
    val sortedDrillDownSongs by produceState(
        drillDownSongs,
        drillDownSongs,
        selectedDrillDownSort,
        playStatsSnapshot,
    ) {
        value = withContext(Dispatchers.Default) {
            sortLocalDetailSongs(drillDownSongs, selectedDrillDownSort, playStatsSnapshot)
        }
    }
    // Keep the detail's content type separate from its artwork presentation.
    // Albums opened from the Albums tab are album details even when the
    // full-screen-art presentation flag is off; otherwise their track
    // selection falls through to DownloadSelectionBar above the whole list
    // instead of the inline toolbar immediately before the first track.
    val isAlbumDetail = inDrillDown && drillDownPlaylistId == null &&
        !drillDownIsArtist && !drillDownShowsAlbums &&
        (drillDownFullScreenArtwork || selectedTab == LOCAL_TAB_ALBUMS)
    val albumSelectionMode =
        (selectedAlbumKeys.isNotEmpty() &&
            ((!inDrillDown && selectedTab == LOCAL_TAB_ALBUMS) || (inDrillDown && drillDownShowsAlbums))) ||
            (selectingSongs && isAlbumDetail)
    val localAlbumProfileId = drillDownLabel?.trim()?.takeIf { isAlbumDetail && it.isNotBlank() }
        ?.let { "local:album:$it" }
    val playbackDrillDownSongs = remember(sortedDrillDownSongs, localAlbumProfileId) {
        if (localAlbumProfileId == null) sortedDrillDownSongs
        else sortedDrillDownSongs.map { it.copy(playbackAlbumId = localAlbumProfileId) }
    }
    LaunchedEffect(selectedTab, inDrillDown) {
        quickSearchActive = false
        quickSearchQuery = ""
    }
    LaunchedEffect(hideLocalQuickSearch) {
        if (hideLocalQuickSearch) {
            quickSearchActive = false
            quickSearchQuery = ""
        }
    }
    SideEffect {
        if (!inDrillDown || drillDownShowsAlbums || !fullScreenCollectionArtwork || !drillDownFullScreenArtwork) {
            onArtworkPaletteChanged?.invoke(null)
        }
    }
    val leaveDrillDown: () -> Unit = {
        drillDownLabel = null
        drillDownPlaylistId = null
        drillDownFolderPath = null
        drillDownSongs = emptyList()
        drillDownArt = null
        drillDownIsArtist = false
        drillDownShowsAlbums = false
        drillDownFullScreenArtwork = false
        drillDownAlbumEntries = null
        parentArtistAlbums = null
        parentArtistLabel = null
        onDrillDownDismiss?.invoke()
    }

    val backFromDrillDown: () -> Unit = {
        val parent = parentArtistAlbums
        if (!drillDownShowsAlbums && parent != null) {
            drillDownShowsAlbums = true
            drillDownAlbumEntries = parent
            drillDownSongs = parent.flatMap(AlbumEntry::songs)
            drillDownLabel = parentArtistLabel
            drillDownArt = null
            drillDownFullScreenArtwork = false
            parentArtistAlbums = null
        } else {
            leaveDrillDown()
        }
    }

    val collectionNavigationCallback = rememberUpdatedState(onCollectionNavigationChanged)
    val currentCollectionBackHandler = rememberUpdatedState(backFromDrillDown)
    val collectionBackHandler = remember { { currentCollectionBackHandler.value() } }
    SideEffect {
        collectionNavigationCallback.value?.invoke(
            inDrillDown,
            collectionBackHandler.takeIf { inDrillDown },
        )
    }
    DisposableEffect(Unit) {
        onDispose { collectionNavigationCallback.value?.invoke(false, null) }
    }

    LaunchedEffect(initialDrillDownLabel, songs, selectedTab, artistsOpenAlbums) {
        if (!initialDrillDownLabel.isNullOrBlank()) {
            val target = initialDrillDownLabel.trim()
            drillDownPlaylistId = null
            drillDownFolderPath = null
            if (selectedTab == LOCAL_TAB_ARTISTS) {
                drillDownLabel = target
                drillDownSongs = songs.filter { ArtistSplitter.matchesArtist(it.artist, target) }
                drillDownArt = null
                drillDownIsArtist = true
                drillDownFullScreenArtwork = false
                drillDownAlbumEntries = albumEntries(drillDownSongs, emptyList())
                drillDownShowsAlbums = artistsOpenAlbums
                parentArtistLabel = target
            } else {
                val matching = songs
                    .filter { it.albumName?.trim().equals(target, ignoreCase = true) }
                    .sortedByAlbumTrackOrder()
                drillDownLabel = target
                drillDownSongs = matching
                drillDownArt = matching.firstNotNullOfOrNull { it.thumbnailUrl?.takeIf { url -> url.isNotBlank() } }
                drillDownIsArtist = false
                drillDownFullScreenArtwork = true
            }
        }
    }

    val songDropdownMenu: @Composable (Song) -> Unit = { song ->
        LocalSongDropdownMenu(
            expanded = (activeMenuSong?.let(::songSelectionKey) == songSelectionKey(song)),
            onDismissRequest = { activeMenuSong = null },
            song = song,
            onQueueNext = {
                activeMenuSong = null
                onPlayNext?.invoke(song) ?: onSongSwipe(song)
                Toast.makeText(context, "Queued next", Toast.LENGTH_SHORT).show()
            },
            onAddToQueue = {
                activeMenuSong = null
                onAddToQueue?.invoke(song) ?: onSongSwipe(song)
                Toast.makeText(context, "Added to playing queue", Toast.LENGTH_SHORT).show()
            },
            onAddToPlaylist = {
                activeMenuSong = null
                addToPlaylistSongs = listOf(song)
            },
            artworkUrlForPalette = drillDownArt.takeIf {
                drillDownPlaylistId != null && playlistTrackMenuUsesArtworkColor
            },
            disableArtworkPalette = drillDownPlaylistId != null && !playlistTrackMenuUsesArtworkColor,
            sortStyle = drillDownPlaylistId != null && playlistTrackMenuSortStyle,
            hazeState = hazeState,
            onRemoveFromPlaylist = if (drillDownPlaylistId != null && !drillDownIsSmartPlaylist) {
                {
                    activeMenuSong = null
                    val playlistId = drillDownPlaylistId ?: return@LocalSongDropdownMenu
                    val songId = songSelectionKey(song)
                    LocalPlaylistStore.removeSongFromPlaylist(playlistId, song)
                    drillDownSongs = drillDownSongs.filterNot { songSelectionKey(it) == songId }
                    Toast.makeText(context, R.string.remove_from_playlist, Toast.LENGTH_SHORT).show()
                }
            } else null,
            onGoToAlbum = if (!song.albumName.isNullOrBlank()) {
                { targetAlbum ->
                    activeMenuSong = null
                    drillDownPlaylistId = null
                    drillDownFolderPath = null
                    drillDownLabel = targetAlbum
                    drillDownSongs = songs.filter { it.albumName == targetAlbum }.sortedByAlbumTrackOrder()
                    drillDownArt = songs.find { it.albumName == targetAlbum }?.thumbnailUrl
                    drillDownIsArtist = false
                    drillDownShowsAlbums = false
                    drillDownFullScreenArtwork = true
                    parentArtistAlbums = null
                }
            } else null,
            onGoToArtist = if (song.artist.isNotBlank()) {
                { targetArtist ->
                    activeMenuSong = null
                    drillDownPlaylistId = null
                    drillDownFolderPath = null
                    drillDownLabel = targetArtist
                    drillDownSongs = songs.filter { s -> ArtistSplitter.matchesArtist(s.artist, targetArtist) }
                    drillDownArt = null
                    drillDownIsArtist = true
                    drillDownFullScreenArtwork = false
                    drillDownAlbumEntries = albumEntries(drillDownSongs, emptyList())
                    drillDownShowsAlbums = artistsOpenAlbums
                    parentArtistLabel = targetArtist
                    parentArtistAlbums = null
                }
            } else null,
            onGoToFolder = if (!song.localPath.isNullOrBlank()) {
                { targetFolder ->
                    activeMenuSong = null
                    drillDownPlaylistId = null
                    drillDownFolderPath = targetFolder
                    drillDownLabel = targetFolder.substringAfterLast('/')
                    drillDownSongs = songs.filter { (it.localPath ?: "").substringBeforeLast('/') == targetFolder }
                    drillDownArt = null
                    drillDownFullScreenArtwork = false
                }
            } else null,
            onTagEditor = {
                activeMenuSong = null
                tagEditorSong = song
            },
            onShare = {
                activeMenuSong = null
                LocalSongActionsHelper.shareSong(context, song)
            },
            onDeleteFromDevice = {
                activeMenuSong = null
                deleteSong = song
            },
            onDetails = {
                activeMenuSong = null
                detailsSong = song
            },
        )
    }

    BackHandler(enabled = selectingSongs) {
        selectedSongIds = emptySet()
        selectedAlbumKeys = emptySet()
    }
    BackHandler(enabled = inDrillDown && !selectingSongs) { backFromDrillDown() }

    // When tab row is showing, content scrolls beneath it. When tab row is hidden (bottom bar handles tabs),
    // content takes the full content padding including top bar padding.
    val bodyContentPadding = if (showTabRow) {
        PaddingValues(bottom = contentPadding.calculateBottomPadding())
    } else {
        contentPadding
    }

    val barHeight = topBarHeight()

    Column(modifier = modifier.fillMaxSize()) {
        // ── Tab row ──────────────────────────────────────────────────────────
        val selectedTabIndex = displayedLocalTabs.indexOf(selectedTab).coerceAtLeast(0)
        if (showTabRow) {
            ScrollableTabRow(
                selectedTabIndex = selectedTabIndex,
                containerColor = pageBackgroundColor(),
                contentColor = MaterialTheme.colorScheme.primary,
                edgePadding = PAGE_GUTTER,
                divider = {},
                indicator = { tabPositions ->
                    if (selectedTabIndex in tabPositions.indices) {
                        TabRowDefaults.SecondaryIndicator(
                            modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTabIndex]),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                },
                modifier = Modifier.padding(top = barHeight + 4.dp),
            ) {
                displayedLocalTabs.forEach { tab ->
                    val (icon, label) = when (tab) {
                        LOCAL_TAB_SONGS -> Icons.Rounded.MusicNote to stringResource(R.string.songs)
                        LOCAL_TAB_ALBUMS -> Icons.Rounded.Album to stringResource(R.string.albums)
                        LOCAL_TAB_ARTISTS -> Icons.Rounded.Person to stringResource(R.string.artists)
                        LOCAL_TAB_FOLDERS -> Icons.Rounded.Folder to stringResource(R.string.folders)
                        LOCAL_TAB_PLAYLISTS -> Icons.AutoMirrored.Rounded.QueueMusic to stringResource(R.string.playlists)
                        LOCAL_TAB_ALBUM_ARTISTS -> BitChordIcons.AlbumArtist to stringResource(R.string.album_artists)
                        LOCAL_TAB_GENRES -> Icons.Rounded.LocalOffer to stringResource(R.string.genres)
                        LOCAL_TAB_COMPOSERS -> Icons.Rounded.MusicNote to stringResource(R.string.details_composer)
                        LOCAL_TAB_YEARS -> Icons.Rounded.CalendarToday to stringResource(R.string.details_year)
                        LOCAL_TAB_RECORD_LABELS -> Icons.Rounded.LocalOffer to stringResource(R.string.details_publisher)
                        else -> Icons.Rounded.MusicNote to stringResource(R.string.songs)
                    }
                    val localTabKey = LocalLibraryTab.entries.firstOrNull { it.ordinal == tab }
                        ?.let { "library:${it.name}" }
                    val lucidePair = localTabKey
                        ?.takeIf { it in lucideTabIcons }
                        ?.let(BitChordIcons::lucideTabIconPair)
                    LocalTab(
                        icon = lucidePair?.first ?: icon,
                        selectedIcon = lucidePair?.second ?: icon,
                        label = label,
                        selected = selectedTab == tab,
                        onClick = {
                            selectedTab = tab
                            leaveDrillDown()
                        },
                    )
                }
            }
        }

        // ── Search ───────────────────────────────────────────────────────────
        if (selectingSongs && !albumSelectionMode) {
            val selectableSongs = if (inDrillDown) sortedDrillDownSongs else sortedSongs
            val selectedTracks = selectableSongs.filter { songSelectionKey(it) in selectedSongIds }
            DownloadSelectionBar(
                count = selectedSongIds.size,
                allSelected = selectableSongs.isNotEmpty() && selectedSongIds.containsAll(selectableSongs.map(::songSelectionKey)),
                showDelete = isDownloads ||
                    (inDrillDown && drillDownPlaylistId != null && !drillDownIsSmartPlaylist),
                onEditTags = {
                    if (selectedTracks.isNotEmpty()) tagEditorBatchSongs = selectedTracks
                },
                onChangeArtwork = {
                    if (selectedTracks.isNotEmpty()) {
                        bulkArtworkPickerTargets = selectedTracks
                        bulkArtworkPicker.launch(
                            androidx.activity.result.PickVisualMediaRequest(
                                ActivityResultContracts.PickVisualMedia.ImageOnly,
                            ),
                        )
                    }
                },
                onShare = {
                    if (selectedTracks.isNotEmpty()) {
                        LocalSongActionsHelper.shareSongs(context, selectedTracks)
                    }
                },
                onAddToPlaylist = {
                    addToPlaylistSongs = selectableSongs.filter { songSelectionKey(it) in selectedSongIds }
                    selectedSongIds = emptySet()
                    selectedAlbumKeys = emptySet()
                },
                onSelectAll = {
                    val selectableIds = selectableSongs.map(::songSelectionKey).toSet()
                    selectedSongIds = if (selectableIds.all { it in selectedSongIds }) {
                        selectedSongIds - selectableIds
                    } else {
                        selectedSongIds + selectableIds
                    }
                },
                onDelete = {
                    if (drillDownPlaylistId != null && !drillDownIsSmartPlaylist) {
                        showRemoveFromPlaylistDialog = true
                    } else {
                        val chosen = songs.filter { songSelectionKey(it) in selectedSongIds }
                        selectedSongIds = emptySet()
                        selectedAlbumKeys = emptySet()
                        onDeleteDownloads?.invoke(chosen)
                    }
                },
                onCancel = {
                    selectedSongIds = emptySet()
                    selectedAlbumKeys = emptySet()
                },
                modifier = Modifier.padding(
                    top = if (showTabRow) 0.dp else barHeight + TopBarContentGap,
                    bottom = 4.dp,
                ),
            )
        }


        val quickSearchHint = when (selectedTab) {
            LOCAL_TAB_SONGS -> stringResource(R.string.quick_search_song_titles)
            LOCAL_TAB_ALBUMS -> stringResource(R.string.quick_search_album_names)
            LOCAL_TAB_ARTISTS -> stringResource(R.string.quick_search_artist_names)
            LOCAL_TAB_ALBUM_ARTISTS -> stringResource(R.string.quick_search_album_artist_names)
            LOCAL_TAB_PLAYLISTS -> stringResource(R.string.quick_search_playlist_names)
            LOCAL_TAB_COMPOSERS -> stringResource(R.string.quick_search_composer_names)
            LOCAL_TAB_YEARS -> stringResource(R.string.quick_search_years)
            LOCAL_TAB_RECORD_LABELS -> stringResource(R.string.quick_search_record_labels)
            else -> null
        }
        val quickSearchContent: (@Composable (Modifier) -> Unit)? =
            if (!hideLocalQuickSearch && !inDrillDown && !selectingSongs && quickSearchHint != null) {
                { searchModifier ->
                    LocalCollectionQuickSearch(
                        active = quickSearchActive,
                        query = quickSearchQuery,
                        hint = quickSearchHint,
                        onActivate = { quickSearchActive = true },
                        onQueryChange = { quickSearchQuery = it },
                        onClose = {
                            quickSearchActive = false
                            quickSearchQuery = ""
                        },
                        modifier = searchModifier,
                    )
                }
            } else null

        // ── Content ──────────────────────────────────────────────────────────
        val pullToRefreshState = rememberPullToRefreshState()
        val topIndicatorPadding = if (showTabRow) 8.dp else contentPadding.calculateTopPadding()

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { onRefresh?.invoke() },
            state = pullToRefreshState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            indicator = {
                if (onRefresh != null) {
                    PullToRefreshDefaults.Indicator(
                        state = pullToRefreshState,
                        isRefreshing = isRefreshing,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = topIndicatorPadding),
                    )
                }
            },
        ) {
            val density = LocalDensity.current
            val maxPullDistancePx = with(density) { 80.dp.toPx() }

            AnimatedContent(
                targetState = if (inDrillDown) "drill" else "tab:$selectedTab",
                transitionSpec = {
                    if (initialState.startsWith("tab:") && targetState.startsWith("tab:")) {
                        EnterTransition.None togetherWith ExitTransition.None
                    } else if (targetState == "drill") {
                        (slideInHorizontally { it } + fadeIn()) togetherWith
                            (slideOutHorizontally { -it / 3 } + fadeOut())
                    } else {
                        (slideInHorizontally { -it / 3 } + fadeIn()) togetherWith
                            (slideOutHorizontally { it } + fadeOut())
                    }
                },
                label = "local_music_content",
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val pullFraction = pullToRefreshState.distanceFraction
                        translationY = if (pullFraction > 0f) {
                            if (pullFraction <= 1f) {
                                pullFraction * maxPullDistancePx
                            } else {
                                maxPullDistancePx + (pullFraction - 1f) * maxPullDistancePx * 0.4f
                            }
                        } else {
                            0f
                        }
                    },
            ) { key ->
                when {
                    // Nothing to tab through. The tab row stays put rather than
                    // being swapped out with the list, so the page still reads as
                    // itself while it says why it's empty.
                    sortedSongs.isEmpty() && emptyMessage != null -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(bodyContentPadding),
                        ) {
                            MessageState(
                                message = emptyMessage,
                                actionLabel = if (!isDownloads) stringResource(R.string.manage_folders) else null,
                                onAction = if (!isDownloads) {
                                    { showManageFoldersSheet = true }
                                } else null,
                            )
                        }
                    }

                key == "drill" -> {
                    if (drillDownShowsAlbums) {
                        val artistAlbums = drillDownAlbumEntries.orEmpty()
                        AlbumsTab(
                            albums = artistAlbums,
                            allKeys = artistAlbums.map(AlbumEntry::key),
                            albumSort = albumSort,
                            onAlbumSortChange = {
                                if (isDownloads) AppSettings.setDownloadedAlbumSort(it)
                                else AppSettings.setLocalAlbumSort(it)
                            },
                            manualOrder = albumManualOrder,
                            onManualOrderChange = {
                                if (isDownloads) AppSettings.setDownloadedAlbumManualOrder(it)
                                else AppSettings.setLocalAlbumManualOrder(it)
                            },
                            viewType = albumsViewType,
                            selectedKeys = selectedAlbumKeys,
                            selectionArtworkUrl = artistAlbums.firstOrNull { it.key in selectedAlbumKeys }?.thumbnailUrl,
                            selectionToolbar = if (selectedAlbumKeys.isNotEmpty()) { contentColor ->
                                val selectedTracks = selectedAlbumSongs(artistAlbums)
                                AlbumSelectionToolbar(
                                    count = selectedTracks.size,
                                    allSelected = artistAlbums.isNotEmpty() && artistAlbums.all { it.key in selectedAlbumKeys },
                                    contentColor = contentColor,
                                    showDelete = isDownloads,
                                    onSelectAll = { toggleAllAlbums(artistAlbums, artistAlbums) },
                                    onAddToPlaylist = {
                                        addToPlaylistSongs = selectedTracks
                                        selectedSongIds = emptySet()
                                        selectedAlbumKeys = emptySet()
                                    },
                                    onEditTags = {
                                        if (selectedTracks.isNotEmpty()) tagEditorBatchSongs = selectedTracks
                                    },
                                    onChangeArtwork = {
                                        if (selectedTracks.isNotEmpty()) {
                                            bulkArtworkPickerTargets = selectedTracks
                                            bulkArtworkPicker.launch(
                                                androidx.activity.result.PickVisualMediaRequest(
                                                    ActivityResultContracts.PickVisualMedia.ImageOnly,
                                                ),
                                            )
                                        }
                                    },
                                    onShare = { if (selectedTracks.isNotEmpty()) LocalSongActionsHelper.shareSongs(context, selectedTracks) },
                                    onDelete = {
                                        selectedSongIds = emptySet()
                                        selectedAlbumKeys = emptySet()
                                        onDeleteDownloads?.invoke(selectedTracks)
                                    },
                                    onCancel = {
                                        selectedSongIds = emptySet()
                                        selectedAlbumKeys = emptySet()
                                    },
                                )
                            } else null,
                            keepArtworkAspectRatio = keepCollectionArtworkAspectRatio,
                            onViewTypeToggle = {
                                val next = if (albumsViewType == LibraryViewType.GRID) LibraryViewType.LIST else LibraryViewType.GRID
                                if (isDownloads) AppSettings.setDownloadedAlbumsViewType(next)
                                else AppSettings.setLocalAlbumsViewType(next)
                            },
                            onAlbumClick = { entry ->
                                if (selectingSongs) {
                                    toggleAlbumSelection(entry)
                                } else {
                                    parentArtistAlbums = artistAlbums
                                    parentArtistLabel = drillDownLabel
                                    drillDownFolderPath = null
                                    drillDownLabel = entry.title
                                    drillDownSongs = entry.songs
                                    drillDownArt = entry.thumbnailUrl
                                    drillDownIsArtist = false
                                    drillDownShowsAlbums = false
                                    drillDownFullScreenArtwork = true
                                }
                            },
                            onAlbumLongPress = ::toggleAlbumSelection,
                            contentPadding = bodyContentPadding,
                        )
                    } else {
                        DrillDownSongList(
                            label = drillDownLabel ?: "",
                            artworkUrl = drillDownArt,
                            songs = playbackDrillDownSongs,
                            isArtist = drillDownIsArtist,
                            isAlbum = isAlbumDetail,
                            isPlaylist = drillDownPlaylistId != null,
                            playlistLogoUrl = localPlaylists.firstOrNull { it.id == drillDownPlaylistId }?.customLogoUrl,
                            prefetchLocalPlaylistAudio = drillDownPlaylistId != null,
                            showCollectionArtworkInList = showCollectionSongArtwork &&
                                drillDownPlaylistId == null && (drillDownIsArtist || drillDownFullScreenArtwork),
                            preserveArtworkAspectRatioInCollections =
                                keepCollectionArtworkAspectRatio && !drillDownIsArtist && !drillDownShowsAlbums,
                            fullScreenArtwork = fullScreenCollectionArtwork && drillDownFullScreenArtwork,
                            viewType = drillDownViewType,
                            onViewTypeToggle = {
                                val next = if (drillDownViewType == LibraryViewType.GRID) LibraryViewType.LIST else LibraryViewType.GRID
                                if (isDownloads) AppSettings.setDownloadedDrillDownSongsViewType(next)
                                else AppSettings.setLocalDrillDownSongsViewType(next)
                            },
                            selectedSongSort = selectedDrillDownSort,
                            onSortSongs = if (drillDownSortKey != null && !drillDownShowsAlbums) {
                                { value -> AppSettings.setDetailSongSort(drillDownSortKey, value) }
                            } else null,
                            selectedIds = selectedSongIds,
                            selectionMode = selectingSongs && isAlbumDetail,
                            onSelectionToggle = ::toggleDownloadSelection,
                            selectionToolbar = if (selectingSongs && isAlbumDetail) { contentColor ->
                                val selectedTracks = playbackDrillDownSongs.filter { songSelectionKey(it) in selectedSongIds }
                                AlbumSelectionToolbar(
                                    count = selectedTracks.size,
                                    allSelected = playbackDrillDownSongs.isNotEmpty() &&
                                        playbackDrillDownSongs.all { songSelectionKey(it) in selectedSongIds },
                                    contentColor = contentColor,
                                    showDelete = isDownloads,
                                    onSelectAll = {
                                        val visibleIds = playbackDrillDownSongs.mapTo(linkedSetOf(), ::songSelectionKey)
                                        selectedSongIds = if (visibleIds.isNotEmpty() && visibleIds.all { it in selectedSongIds }) {
                                            selectedSongIds - visibleIds
                                        } else {
                                            selectedSongIds + visibleIds
                                        }
                                    },
                                    onAddToPlaylist = {
                                        addToPlaylistSongs = selectedTracks
                                        selectedSongIds = emptySet()
                                        selectedAlbumKeys = emptySet()
                                    },
                                    onEditTags = {
                                        if (selectedTracks.isNotEmpty()) tagEditorBatchSongs = selectedTracks
                                    },
                                    onChangeArtwork = {
                                        if (selectedTracks.isNotEmpty()) {
                                            bulkArtworkPickerTargets = selectedTracks
                                            bulkArtworkPicker.launch(
                                                androidx.activity.result.PickVisualMediaRequest(
                                                    ActivityResultContracts.PickVisualMedia.ImageOnly,
                                                ),
                                            )
                                        }
                                    },
                                    onShare = { if (selectedTracks.isNotEmpty()) LocalSongActionsHelper.shareSongs(context, selectedTracks) },
                                    onDelete = {
                                        selectedSongIds = emptySet()
                                        selectedAlbumKeys = emptySet()
                                        onDeleteDownloads?.invoke(selectedTracks)
                                    },
                                    onCancel = {
                                        selectedSongIds = emptySet()
                                        selectedAlbumKeys = emptySet()
                                    },
                                )
                            } else null,
                            currentSong = currentSong,
                            isPlaying = isPlaying,
                            onArtistClick = { artist -> onOpenArtistPage?.invoke(artist, drillDownSongs) },
                            onSongClick = { tracks, index ->
                                val song = tracks[index]
                                if (selectingSongs) toggleDownloadSelection(song) else onSongClick(tracks, index)
                            },
                            onSongLongPress = { song -> toggleDownloadSelection(song) },
                            onSongMore = { song -> activeMenuSong = song },
                            onSongSwipe = onSongSwipe,
                            onShuffle = if (drillDownIsArtist && shuffleArtistAlbums) {
                                { tracks ->
                                    val ordered = shuffleAlbumGroupsKeepTrackOrder(tracks)
                                    onShuffleArtist?.invoke(ordered) ?: onShuffle(ordered)
                                }
                            } else onShuffle,
                            onMore = onCollectionLongPress?.let { more ->
                                { more(drillDownLabel ?: "", drillDownSongs) }
                            },
                            onPlaylistPlaybackSettings = if (isAlbumDetail) {
                                { showAlbumPlaybackSettings = true }
                            } else null,
                            onBack = backFromDrillDown,
                            contentPadding = bodyContentPadding,
                            songDropdownMenu = if (isDownloads) null else songDropdownMenu,
                            onArtworkPaletteChanged = onArtworkPaletteChanged,
                        )
                    }
                }

                key == "tab:$LOCAL_TAB_SONGS" -> {
                    val visibleSongs = remember(sortedSongs, quickSearchActive, quickSearchQuery, hideLocalQuickSearch) {
                        val query = quickSearchQuery.trim()
                        if (hideLocalQuickSearch || !quickSearchActive || query.isEmpty()) sortedSongs
                        else sortedSongs.filter { it.title.contains(query, ignoreCase = true) }
                    }
                    SongsTab(
                        songs = visibleSongs,
                        viewType = songsViewType,
                        sortOrder = sortOrder,
                        onSortOrderChange = {
                            if (isDownloads) AppSettings.setDownloadedMusicSort(it)
                            else AppSettings.setLocalMusicSort(it)
                        },
                        onViewTypeToggle = {
                            val next = if (songsViewType == LibraryViewType.GRID) LibraryViewType.LIST else LibraryViewType.GRID
                            if (isDownloads) AppSettings.setDownloadedSongsViewType(next)
                            else AppSettings.setLocalSongsViewType(next)
                        },
                        selectedIds = selectedSongIds,
                        currentSong = currentSong,
                        isPlaying = isPlaying,
                        onSongClick = { tracks, index ->
                            val song = tracks[index]
                            if (selectingSongs) toggleDownloadSelection(song) else onSongClick(tracks, index)
                        },
                        onSongLongPress = { song ->
                            toggleDownloadSelection(song)
                        },
                        onSongMore = { song ->
                            activeMenuSong = song
                        },
                        onSongSwipe = onSongSwipe,
                        contentPadding = bodyContentPadding,
                        songDropdownMenu = if (isDownloads) null else songDropdownMenu,
                        quickSearch = quickSearchContent,
                        showShuffleFab = showSongsShuffleFab && !isDownloads && !selectingSongs,
                        onShuffle = onShuffleSongsTab ?: onShuffle,
                    )
                }

                key == "tab:$LOCAL_TAB_GENRES" -> {
                    GenresTab(
                        groups = genreGroups,
                        loading = genresLoading || !genresLoaded,
                        contentPadding = bodyContentPadding,
                        onGenreClick = { genre, tracks ->
                            drillDownPlaylistId = null
                            drillDownFolderPath = null
                            drillDownLabel = genre
                            drillDownSongs = tracks
                            drillDownArt = tracks.firstNotNullOfOrNull { it.thumbnailUrl?.takeIf(String::isNotBlank) }
                            drillDownIsArtist = false
                            drillDownShowsAlbums = false
                            drillDownFullScreenArtwork = false
                            parentArtistAlbums = null
                        },
                    )
                }

                key == "tab:$LOCAL_TAB_COMPOSERS" ||
                    key == "tab:$LOCAL_TAB_YEARS" ||
                    key == "tab:$LOCAL_TAB_RECORD_LABELS" -> {
                    val visibleGroups = remember(metadataGroups, quickSearchActive, quickSearchQuery, hideLocalQuickSearch) {
                        val query = quickSearchQuery.trim()
                        if (hideLocalQuickSearch || !quickSearchActive || query.isEmpty()) metadataGroups
                        else metadataGroups.filterKeys { it.contains(query, ignoreCase = true) }
                    }
                    MetadataGroupsTab(
                        groups = visibleGroups,
                        loading = tagMetadataLoading || when (selectedTab) {
                            LOCAL_TAB_YEARS -> songs.any { song ->
                                song.releaseYear == null && localTagMetadataCacheKey(song)
                                    ?.let { LocalLibraryTagCache.get(it) == null } == true
                            } && !tagMetadataLoadedForYears
                            else -> !tagMetadataLoadedForAll
                        },
                        progress = tagMetadataProgress,
                        contentPadding = bodyContentPadding,
                        onGroupClick = { name, tracks ->
                            drillDownPlaylistId = null
                            drillDownFolderPath = null
                            drillDownLabel = name
                            drillDownSongs = tracks.sortedByAlbumTrackOrder()
                            drillDownArt = tracks.firstNotNullOfOrNull { it.thumbnailUrl?.takeIf(String::isNotBlank) }
                            drillDownIsArtist = false
                            drillDownShowsAlbums = false
                            drillDownFullScreenArtwork = false
                            parentArtistAlbums = null
                            parentArtistLabel = null
                        },
                    )
                }

                key == "tab:$LOCAL_TAB_ARTISTS" -> {
                    val unknownArtistStr = stringResource(R.string.unknown_artist)
                    val artistCacheKey = remember(
                        sortedSongs,
                        sortOrder,
                        artistSort,
                        artistManualOrder,
                        playStatsRevision,
                        playStatsSnapshot,
                        artistSlashSeparators,
                        artistSlashSeparatorExceptions,
                        isDownloads,
                    ) {
                        localCollectionEntryCacheKey(
                            "artists:$isDownloads",
                            sortedSongs,
                            sortOrder,
                            artistSort,
                            artistManualOrder.hashCode(),
                            playStatsRevision,
                            playStatsSnapshot.hashCode(),
                            unknownArtistStr,
                            artistSlashSeparators.hashCode(),
                            artistSlashSeparatorExceptions.hashCode(),
                        )
                    }
                    val cachedArtists = remember(artistCacheKey) {
                        LocalCollectionEntryCache.artists(artistCacheKey)
                    }
                    val artists by produceState(
                        initialValue = cachedArtists ?: emptyList(),
                        sortedSongs,
                        unknownArtistStr,
                        artistSort,
                        artistManualOrder,
                        playStatsSnapshot,
                        artistSlashSeparators,
                        artistSlashSeparatorExceptions,
                        artistCacheKey,
                    ) {
                        if (cachedArtists != null) {
                            value = cachedArtists
                            return@produceState
                        }
                        val entries = withContext(Dispatchers.Default) {
                            val grouped = ArtistSplitter.groupSongsByArtist(
                                sortedSongs,
                                unknownArtistStr,
                                artistSlashSeparators,
                            )
                            sortArtistEntries(grouped, artistSort, artistManualOrder, playStatsSnapshot)
                        }
                        value = entries
                        LocalCollectionEntryCache.putArtists(artistCacheKey, entries)
                    }
                    val visibleArtists = remember(artists, quickSearchActive, quickSearchQuery, hideLocalQuickSearch) {
                        val query = quickSearchQuery.trim()
                        if (hideLocalQuickSearch || !quickSearchActive || query.isEmpty()) artists
                        else artists.filter { it.name.contains(query, ignoreCase = true) }
                    }
                    ArtistsTab(
                        artists = visibleArtists,
                        // YouTube Music artwork is available only in Hybrid/Online mode;
                        // custom local portraits remain preferred by ArtistImageFetcher.
                        allowRemoteArtwork = !offlineMode &&
                            playerArtistPageMode in setOf(PlayerArtistPageMode.ONLINE, PlayerArtistPageMode.HYBRID),
                        viewType = artistsViewType,
                        onViewTypeToggle = {
                            val next = if (artistsViewType == LibraryViewType.GRID) LibraryViewType.LIST else LibraryViewType.GRID
                            if (isDownloads) AppSettings.setDownloadedArtistsViewType(next)
                            else AppSettings.setLocalArtistsViewType(next)
                        },
                        artistSort = artistSort,
                        manualOrder = artistManualOrder,
                        allKeys = artists.map(ArtistEntry::key),
                        onManualOrderChange = {
                            if (isDownloads) AppSettings.setDownloadedArtistManualOrder(it)
                            else AppSettings.setLocalArtistManualOrder(it)
                        },
                        onArtistSortChange = {
                            if (isDownloads) AppSettings.setDownloadedArtistSort(it)
                            else AppSettings.setLocalArtistSort(it)
                        },
                        onArtistClick = { artist, artistSongs ->
                            if (!isDownloads && onOpenArtistPage != null) {
                                onOpenArtistPage(artist, artistSongs)
                            } else {
                                drillDownFolderPath = null
                                drillDownLabel = artist
                                drillDownSongs = artistSongs
                                drillDownArt = null
                                drillDownIsArtist = true
                                drillDownFullScreenArtwork = false
                                val groupedAlbums = albumEntries(artistSongs, emptyList())
                                drillDownAlbumEntries = groupedAlbums
                                drillDownShowsAlbums = artistsOpenAlbums
                                parentArtistAlbums = null
                                parentArtistLabel = artist
                            }
                        },
                        onArtistLongPress = onArtistLongPress ?: onCollectionLongPress,
                        contentPadding = bodyContentPadding,
                        quickSearch = quickSearchContent,
                    )
                }

                key == "tab:$LOCAL_TAB_ALBUM_ARTISTS" -> {
                    val albumArtistCacheKey = remember(
                        sortedSongs,
                        sortOrder,
                        artistSort,
                        albumArtistManualOrder,
                        playStatsRevision,
                        playStatsSnapshot,
                        isDownloads,
                    ) {
                        localCollectionEntryCacheKey(
                            "album-artists:$isDownloads",
                            sortedSongs,
                            sortOrder,
                            artistSort,
                            albumArtistManualOrder.hashCode(),
                            playStatsRevision,
                            playStatsSnapshot.hashCode(),
                        )
                    }
                    val cachedAlbumArtists = remember(albumArtistCacheKey) {
                        LocalCollectionEntryCache.artists(albumArtistCacheKey)
                    }
                    val albumArtists by produceState(
                        cachedAlbumArtists ?: emptyList(),
                        sortedSongs,
                        artistSort,
                        albumArtistManualOrder,
                        playStatsSnapshot,
                        albumArtistCacheKey,
                    ) {
                        if (cachedAlbumArtists != null) {
                            value = cachedAlbumArtists
                            return@produceState
                        }
                        val entries = withContext(Dispatchers.Default) {
                            val grouped = sortedSongs
                                .filter { !it.albumArtist.isNullOrBlank() }
                                .groupBy { it.albumArtist!!.trim().lowercase(Locale.ROOT) }
                                .map { (_, tracks) ->
                                    val displayName = tracks.first().albumArtist!!.trim()
                                    ArtistEntry(
                                        name = displayName,
                                        songs = tracks,
                                        thumbnailUrl = tracks.firstNotNullOfOrNull { it.thumbnailUrl },
                                        key = "album-artist:${displayName.lowercase(Locale.ROOT)}",
                                    )
                                }
                            sortArtistEntries(grouped, artistSort, albumArtistManualOrder, playStatsSnapshot)
                        }
                        value = entries
                        LocalCollectionEntryCache.putArtists(albumArtistCacheKey, entries)
                    }
                    val visibleAlbumArtists = remember(albumArtists, quickSearchActive, quickSearchQuery, hideLocalQuickSearch) {
                        val query = quickSearchQuery.trim()
                        if (hideLocalQuickSearch || !quickSearchActive || query.isEmpty()) albumArtists
                        else albumArtists.filter { it.name.contains(query, ignoreCase = true) }
                    }
                    ArtistsTab(
                        artists = visibleAlbumArtists,
                        gridKind = GridKind.ALBUM_ARTISTS,
                        allowRemoteArtwork = artistDeezerArtworkEnabled && onlineAlbumArtistArtwork && !offlineMode,
                        viewType = artistsViewType,
                        onViewTypeToggle = {
                            val next = if (artistsViewType == LibraryViewType.GRID) LibraryViewType.LIST else LibraryViewType.GRID
                            if (isDownloads) AppSettings.setDownloadedArtistsViewType(next)
                            else AppSettings.setLocalArtistsViewType(next)
                        },
                        artistSort = artistSort,
                        manualOrder = albumArtistManualOrder,
                        allKeys = albumArtists.map(ArtistEntry::key),
                        onManualOrderChange = {
                            if (isDownloads) AppSettings.setDownloadedAlbumArtistManualOrder(it)
                            else AppSettings.setLocalAlbumArtistManualOrder(it)
                        },
                        onArtistSortChange = {
                            if (isDownloads) AppSettings.setDownloadedArtistSort(it)
                            else AppSettings.setLocalArtistSort(it)
                        },
                        onArtistClick = { artist, artistSongs ->
                            drillDownFolderPath = null
                            drillDownLabel = artist
                            drillDownSongs = artistSongs
                            drillDownArt = null
                            drillDownIsArtist = true
                            drillDownFullScreenArtwork = false
                            val groupedAlbums = albumEntries(artistSongs, emptyList())
                            drillDownAlbumEntries = groupedAlbums
                            drillDownShowsAlbums = artistsOpenAlbums
                            parentArtistAlbums = null
                            parentArtistLabel = artist
                        },
                        onArtistLongPress = onArtistLongPress ?: onCollectionLongPress,
                        contentPadding = bodyContentPadding,
                        quickSearch = quickSearchContent,
                    )
                }

                key == "tab:$LOCAL_TAB_ALBUMS" -> {
                    val albumCacheKey = remember(
                        sortedSongs,
                        sortOrder,
                        collections,
                        albumSort,
                        albumManualOrder,
                        playStatsRevision,
                        playStatsSnapshot,
                        isDownloads,
                    ) {
                        localCollectionEntryCacheKey(
                            "albums:$isDownloads",
                            sortedSongs,
                            sortOrder,
                            System.identityHashCode(collections),
                            albumSort,
                            albumManualOrder.hashCode(),
                            playStatsRevision,
                            playStatsSnapshot.hashCode(),
                        )
                    }
                    val cachedAlbums = remember(albumCacheKey) {
                        LocalCollectionEntryCache.albums(albumCacheKey)
                    }
                    val allAlbums by produceState(
                        cachedAlbums ?: emptyList(),
                        sortedSongs,
                        collections,
                        albumSort,
                        albumManualOrder,
                        playStatsSnapshot,
                        albumCacheKey,
                    ) {
                        if (cachedAlbums != null) {
                            value = cachedAlbums
                            return@produceState
                        }
                        val entries = withContext(Dispatchers.Default) {
                            sortAlbumEntries(albumEntries(sortedSongs, collections), albumSort, albumManualOrder, playStatsSnapshot)
                        }
                        value = entries
                        LocalCollectionEntryCache.putAlbums(albumCacheKey, entries)
                    }
                    val albums = remember(allAlbums, quickSearchActive, quickSearchQuery, hideLocalQuickSearch) {
                        val query = quickSearchQuery.trim()
                        if (hideLocalQuickSearch || !quickSearchActive || query.isEmpty()) allAlbums
                        else allAlbums.filter { it.title.contains(query, ignoreCase = true) }
                    }
                    AlbumsTab(
                        albums = albums,
                        albumSort = albumSort,
                        onAlbumSortChange = {
                            if (isDownloads) AppSettings.setDownloadedAlbumSort(it)
                            else AppSettings.setLocalAlbumSort(it)
                        },
                        manualOrder = albumManualOrder,
                        allKeys = allAlbums.map(AlbumEntry::key),
                        onManualOrderChange = {
                            if (isDownloads) AppSettings.setDownloadedAlbumManualOrder(it)
                            else AppSettings.setLocalAlbumManualOrder(it)
                        },
                        viewType = albumsViewType,
                        keepArtworkAspectRatio = keepCollectionArtworkAspectRatio,
                        onViewTypeToggle = {
                            val next = if (albumsViewType == LibraryViewType.GRID) LibraryViewType.LIST else LibraryViewType.GRID
                            if (isDownloads) AppSettings.setDownloadedAlbumsViewType(next)
                            else AppSettings.setLocalAlbumsViewType(next)
                        },
                        selectedKeys = selectedAlbumKeys,
                        selectionArtworkUrl = allAlbums.firstOrNull { it.key in selectedAlbumKeys }?.thumbnailUrl,
                        selectionToolbar = if (selectedAlbumKeys.isNotEmpty()) { contentColor ->
                            val selectedTracks = selectedAlbumSongs(allAlbums)
                            AlbumSelectionToolbar(
                                count = selectedTracks.size,
                                allSelected = albums.isNotEmpty() && albums.all { it.key in selectedAlbumKeys },
                                contentColor = contentColor,
                                showDelete = isDownloads,
                                onSelectAll = { toggleAllAlbums(albums, allAlbums) },
                                onAddToPlaylist = {
                                    addToPlaylistSongs = selectedTracks
                                    selectedSongIds = emptySet()
                                    selectedAlbumKeys = emptySet()
                                },
                                onEditTags = {
                                    if (selectedTracks.isNotEmpty()) tagEditorBatchSongs = selectedTracks
                                },
                                onChangeArtwork = {
                                    if (selectedTracks.isNotEmpty()) {
                                        bulkArtworkPickerTargets = selectedTracks
                                        bulkArtworkPicker.launch(
                                            androidx.activity.result.PickVisualMediaRequest(
                                                ActivityResultContracts.PickVisualMedia.ImageOnly,
                                            ),
                                        )
                                    }
                                },
                                onShare = { if (selectedTracks.isNotEmpty()) LocalSongActionsHelper.shareSongs(context, selectedTracks) },
                                onDelete = {
                                    selectedSongIds = emptySet()
                                    selectedAlbumKeys = emptySet()
                                    onDeleteDownloads?.invoke(selectedTracks)
                                },
                                onCancel = {
                                    selectedSongIds = emptySet()
                                    selectedAlbumKeys = emptySet()
                                },
                            )
                        } else null,
                        onAlbumClick = { entry ->
                            if (selectingSongs) {
                                toggleAlbumSelection(entry)
                            } else {
                                drillDownFolderPath = null
                                drillDownLabel = entry.title
                                drillDownSongs = entry.songs
                                drillDownArt = entry.thumbnailUrl
                                drillDownIsArtist = false
                                drillDownFullScreenArtwork = true
                            }
                        },
                        onAlbumLongPress = { entry ->
                            if (entry.key !in selectedAlbumKeys) toggleAlbumSelection(entry)
                        },
                        contentPadding = bodyContentPadding,
                        quickSearch = quickSearchContent,
                    )
                }

                key == "tab:$LOCAL_TAB_FOLDERS" -> {
                    val nonBlacklistedFolders = remember(discoveredFolders, blacklistedFolders) {
                        discoveredFolders.filter { !it.isBlacklisted }
                    }
                    LocalFoldersTab(
                        folders = nonBlacklistedFolders,
                        onFolderClick = { folder ->
                            drillDownLabel = folder.displayName
                            drillDownFolderPath = folder.path
                            drillDownSongs = songs.filter { song ->
                                val songFolder = song.localFolderPath
                                    ?: song.localPath?.substringBeforeLast('/')
                                songFolder?.trimEnd('/') == folder.path.trimEnd('/')
                            }
                            drillDownArt = null
                            drillDownFullScreenArtwork = false
                        },
                        onToggleBlacklist = { path, isBlacklisted ->
                            AppSettings.setFolderBlacklisted(path, isBlacklisted)
                            scope.launch {
                                discoveredFolders = LocalMediaRepository.getAllDiscoveredFolders(context)
                            }
                        },
                        onOpenManageFolders = { showManageFoldersSheet = true },
                        contentPadding = bodyContentPadding,
                        hierarchical = localFolderHierarchy,
                    )
                }

                key == "tab:$LOCAL_TAB_PLAYLISTS" -> {
                    LocalPlaylistsTab(
                        playlists = remember(localPlaylists, quickSearchActive, quickSearchQuery, hideLocalQuickSearch) {
                            val query = quickSearchQuery.trim()
                            if (hideLocalQuickSearch || !quickSearchActive || query.isEmpty()) localPlaylists
                            else localPlaylists.filter { it.name.contains(query, ignoreCase = true) }
                        },
                        onPlaylistClick = { playlist ->
                            drillDownPlaylistId = playlist.id
                            drillDownFolderPath = null
                            drillDownLabel = playlist.name
                            selectedSongIds = emptySet()
                            selectedAlbumKeys = emptySet()
                            drillDownSongs = if (playlist.smartDefinition != null) {
                                smartPlaylistSongs[playlist.id].orEmpty()
                            } else {
                                resolvePlaylistSongs(playlist, songs)
                            }
                            drillDownArt = playlist.customCoverUrl
                                ?: playlist.coverUrl
                                ?: smartPlaylistSongs[playlist.id].orEmpty().firstNotNullOfOrNull { it.thumbnailUrl }
                            // The art-led layout is scoped to album details and
                            // the dedicated Library screen, not this playlist
                            // browser or other local music lists.
                            drillDownFullScreenArtwork = false
                        },
                        onPlaylistPlay = { playlist ->
                            if (playlist.smartDefinition == null) {
                                val pSongs = resolvePlaylistSongs(playlist, songs)
                                if (pSongs.isNotEmpty()) onSongClick(pSongs, 0)
                            } else {
                                scope.launch {
                                    val pSongs = withContext(Dispatchers.Default) {
                                        resolvePlaylistSongs(playlist, songs, playStatsSnapshot, favoriteIds)
                                    }
                                    if (pSongs.isNotEmpty()) onSongClick(pSongs, 0)
                                }
                            }
                        },
                        onCreatePlaylist = { showCreatePlaylistDialog = true },
                        smartPlaylistsEnabled = smartPlaylistsEnabled,
                        onCreateSmartPlaylist = { showCreateSmartPlaylistDialog = true },
                        onEditSmartPlaylist = { smartPlaylistToEdit = it },
                        smartPlaylistTrackCounts = smartPlaylistTrackCounts,
                        onRenamePlaylist = { playlistToRename = it },
                        onDeletePlaylist = { LocalPlaylistStore.deletePlaylist(it.id) },
                        onChangePlaylistCover = { choosePlaylistCover(it.id) },
                        onResetPlaylistCover = { LocalPlaylistStore.setPlaylistCover(it.id, null) },
                        onChangePlaylistLogo = { choosePlaylistLogo(it.id) },
                        onResetPlaylistLogo = { LocalPlaylistStore.setPlaylistLogo(it.id, null) },
                        onMovePlaylist = { playlist, offset -> LocalPlaylistStore.movePlaylist(playlist.id, offset) },
                        librarySongs = songs,
                        smartPlaylistSongs = smartPlaylistSongs,
                        contentPadding = bodyContentPadding,
                        quickSearch = quickSearchContent,
                    )
                }
            }
        }
    }
    }

    if (showCreatePlaylistDialog) {
        CreatePlaylistDialog(
            onConfirm = { name ->
                LocalPlaylistStore.createPlaylist(name)
                showCreatePlaylistDialog = false
            },
            onDismiss = { showCreatePlaylistDialog = false },
        )
    }

    if (showCreateSmartPlaylistDialog) {
        SmartPlaylistEditorDialog(
            onDismiss = { showCreateSmartPlaylistDialog = false },
            onSave = { name, definition ->
                LocalPlaylistStore.createSmartPlaylist(name, definition)
                showCreateSmartPlaylistDialog = false
            },
        )
    }

    smartPlaylistToEdit?.let { playlist ->
        SmartPlaylistEditorDialog(
            initialName = playlist.name,
            initialDefinition = playlist.smartDefinition,
            onDismiss = { smartPlaylistToEdit = null },
            onSave = { name, definition ->
                LocalPlaylistStore.updateSmartPlaylist(playlist.id, name, definition)
                smartPlaylistToEdit = null
            },
        )
    }

    if (showBulkArtistEdit) {
        val selectedArtistSongs = (if (inDrillDown) drillDownSongs else sortedSongs)
            .filter { songSelectionKey(it) in selectedSongIds }
        AlertDialog(
            onDismissRequest = { showBulkArtistEdit = false },
            title = { Text(stringResource(R.string.bulk_artist_edit_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.bulk_artist_edit_hint, selectedArtistSongs.size),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = bulkArtistName,
                        onValueChange = { bulkArtistName = it },
                        label = { Text(stringResource(R.string.bulk_tag_artist)) },
                        singleLine = true,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = bulkArtistName.isNotBlank() && selectedArtistSongs.isNotEmpty(),
                    onClick = { saveBulkArtistTags(selectedArtistSongs) },
                ) { Text(stringResource(R.string.save)) }
            },
            dismissButton = {
                TextButton(onClick = { showBulkArtistEdit = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    if (showAlbumPlaybackSettings && isAlbumDetail && localAlbumProfileId != null) {
        CollectionPlaybackSettingsDialog(
            collectionId = localAlbumProfileId,
            collectionName = drillDownLabel.orEmpty(),
            artworkUrl = drillDownArt,
            hazeState = hazeState,
            onDismiss = { showAlbumPlaybackSettings = false },
        )
    }

    if (playlistToRename != null) {
        CreatePlaylistDialog(
            initialName = playlistToRename!!.name,
            title = stringResource(R.string.rename_playlist),
            confirmText = stringResource(R.string.save),
            onConfirm = { name ->
                LocalPlaylistStore.renamePlaylist(playlistToRename!!.id, name)
                playlistToRename = null
            },
            onDismiss = { playlistToRename = null },
        )
    }

    if (showManageFoldersSheet) {
        BlacklistedFoldersSheet(
            folders = discoveredFolders,
            onToggleBlacklist = { path, isBlacklisted ->
                AppSettings.setFolderBlacklisted(path, isBlacklisted)
                scope.launch {
                    discoveredFolders = LocalMediaRepository.getAllDiscoveredFolders(context)
                }
            },
            sheetState = manageFoldersSheetState,
            onDismiss = { showManageFoldersSheet = false },
        )
    }

    if (showRemoveFromPlaylistDialog) {
        AlertDialog(
            onDismissRequest = { showRemoveFromPlaylistDialog = false },
            title = { Text(stringResource(R.string.remove_from_playlist)) },
            text = {
                Text(stringResource(R.string.remove_playlist_tracks_confirmation, selectedSongIds.size))
            },
            confirmButton = {
                TextButton(
                    enabled = selectedSongIds.isNotEmpty() &&
                        drillDownPlaylistId != null && !drillDownIsSmartPlaylist,
                    onClick = {
                        val playlistId = drillDownPlaylistId
                        if (playlistId != null && !drillDownIsSmartPlaylist && selectedSongIds.isNotEmpty()) {
                            val songsToRemove = drillDownSongs.filter { songSelectionKey(it) in selectedSongIds }
                            LocalPlaylistStore.removeSongsFromPlaylist(playlistId, songsToRemove)
                            drillDownSongs = drillDownSongs.filterNot { songSelectionKey(it) in selectedSongIds }
                            Toast.makeText(context, R.string.remove_from_playlist, Toast.LENGTH_SHORT).show()
                        }
                        selectedSongIds = emptySet()
                        selectedAlbumKeys = emptySet()
                        showRemoveFromPlaylistDialog = false
                    },
                ) {
                    Text(stringResource(R.string.delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { showRemoveFromPlaylistDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    detailsSong?.let { song ->
        LocalSongDetailsSheet(
            song = song,
            onDismissRequest = { detailsSong = null },
            onLyricsEditorClick = {
                val target = detailsSong
                detailsSong = null
                lyricsEditorSong = target
            },
            onTagEditorClick = {
                val target = detailsSong
                detailsSong = null
                tagEditorSong = target
            },
        )
    }

    tagEditorSong?.let { song ->
        Dialog(
            onDismissRequest = { tagEditorSong = null },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false,
            ),
        ) {
            TagEditorScreen(
                song = song,
                onNavigateBack = { tagEditorSong = null },
                onTagsSaved = { updatedTags ->
                    val updatedSong = song.copy(
                        title = updatedTags.title.trim().ifBlank { song.title },
                        artist = updatedTags.artist.trim().ifBlank { "Unknown Artist" },
                        albumName = updatedTags.album.trim().takeIf(String::isNotBlank),
                        albumArtist = updatedTags.albumArtist.trim().takeIf(String::isNotBlank),
                    )
                    LocalPlaylistStore.updateEditedSongMetadata(
                        song = updatedSong,
                        title = updatedTags.title,
                        artist = updatedTags.artist,
                        albumName = updatedTags.album,
                        albumArtist = updatedTags.albumArtist,
                    )
                    onSongMetadataUpdated?.invoke(updatedSong)
                    tagEditorSong = null
                    onDeleteSong?.invoke(updatedSong)
                    onSongTagsOrLyricsSaved?.invoke(updatedSong, null)
                },
            )
        }
    }

    tagEditorBatchSongs?.let { targets ->
        val uniqueTargets = remember(targets) {
            targets.distinctBy { it.localUri ?: it.localPath ?: it.videoId }
        }
        val editorSong = uniqueTargets.firstOrNull()
        if (editorSong != null) {
            Dialog(
                onDismissRequest = { tagEditorBatchSongs = null },
                properties = DialogProperties(
                    usePlatformDefaultWidth = false,
                    decorFitsSystemWindows = false,
                ),
            ) {
                TagEditorScreen(
                    song = editorSong,
                    batchSongs = uniqueTargets,
                    batchSongsWithSubfolders = uniqueTargets,
                    viewModel = androidx.lifecycle.viewmodel.compose.viewModel(
                        key = "local_music_bulk_tag_editor",
                    ),
                    onNavigateBack = { tagEditorBatchSongs = null },
                    onBatchTagsSaved = { writtenSongs, tags, fields ->
                        val writtenKeys = writtenSongs.mapTo(hashSetOf()) {
                            it.localUri ?: it.localPath ?: it.videoId
                        }
                        val updated = uniqueTargets.filter {
                            (it.localUri ?: it.localPath ?: it.videoId) in writtenKeys
                        }.map { song ->
                            song.copy(
                                title = if (TagField.TITLE in fields) tags.title.trim().ifBlank { song.title } else song.title,
                                artist = if (TagField.ARTIST in fields) tags.artist.trim().ifBlank { "Unknown Artist" } else song.artist,
                                albumName = if (TagField.ALBUM in fields) tags.album.trim().takeIf(String::isNotBlank) else song.albumName,
                                albumArtist = if (TagField.ALBUM_ARTIST in fields) tags.albumArtist.trim().takeIf(String::isNotBlank) else song.albumArtist,
                                composer = if (TagField.COMPOSER in fields) tags.composer.trim().takeIf(String::isNotBlank) else song.composer,
                                releaseYear = if (TagField.YEAR in fields) Regex("\\d{4}").find(tags.year)?.value?.toIntOrNull() else song.releaseYear,
                                recordLabel = if (TagField.PUBLISHER in fields) tags.publisher.trim().takeIf(String::isNotBlank) else song.recordLabel,
                            )
                        }
                        updated.forEach { song ->
                            LocalPlaylistStore.updateEditedSongMetadata(
                                song = song,
                                title = song.title,
                                artist = song.artist,
                                albumName = song.albumName.orEmpty(),
                                albumArtist = song.albumArtist.orEmpty(),
                            )
                            onSongMetadataUpdated?.invoke(song)
                            if (TagField.LYRICS in fields) {
                                onSongTagsOrLyricsSaved?.invoke(song, tags.lyrics)
                            }
                        }
                        if (updated.isNotEmpty()) onDeleteSong?.invoke(updated.first())
                        tagEditorBatchSongs = null
                        selectedSongIds = emptySet()
                        selectedAlbumKeys = emptySet()
                    },
                )
            }
        }
    }

    lyricsEditorSong?.let { song ->
        val isActiveLyricsTrack = currentSong?.isSameTrackAs(song) == true
        Dialog(
            onDismissRequest = { lyricsEditorSong = null },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false,
            ),
        ) {
            LyricsEditorScreen(
                song = song,
                onBackClick = { lyricsEditorSong = null },
                playbackPositionMs = if (isActiveLyricsTrack) playbackPositionMs else 0L,
                playbackDurationMs = if (isActiveLyricsTrack) playbackDurationMs else 0L,
                playbackIsPlaying = isPlaying && isActiveLyricsTrack,
                onSyncPlaybackToggle = { onLyricsEditorPlaybackToggle?.invoke(song) },
                onSyncSeek = if (isActiveLyricsTrack) onLyricsEditorSeek else null,
                onSyncPrevious = if (isActiveLyricsTrack) onLyricsEditorPrevious else null,
                onSyncNext = if (isActiveLyricsTrack) onLyricsEditorNext else null,
                onLyricsSaved = { savedLyrics ->
                    onSongTagsOrLyricsSaved?.invoke(song, savedLyrics)
                },
            )
        }
    }

    deleteSong?.let { song ->
        LocalDeleteConfirmDialog(
            song = song,
            onDismissRequest = { deleteSong = null },
            onDeleted = {
                deleteSong = null
                onDeleteSong?.invoke(song)
            },
        )
    }

    addToPlaylistSongs?.let { selectedSongs ->
        LocalAddToPlaylistSheet(
            songs = selectedSongs,
            artworkUrl = drillDownArt ?: selectedSongs.firstNotNullOfOrNull { it.thumbnailUrl },
            onDismissRequest = { addToPlaylistSongs = null },
        )
    }
}

// ── Songs tab ─────────────────────────────────────────────────────────────────

private fun splitLocalGenres(raw: String?): List<String> = raw.orEmpty()
    .split(Regex("\\s*[;|\\n\\r]+\\s*|\\s+/\\s+"))
    .map(String::trim)
    .filter(String::isNotBlank)
    .distinctBy { it.lowercase(Locale.ROOT) }

private data class MediaStoreGenreAudioKey(val volume: String, val audioId: Long)

/** Extract the volume and media row ID from a MediaStore audio item URI. */
private fun mediaStoreGenreAudioKey(song: Song): MediaStoreGenreAudioKey? {
    val uri = song.localUri?.takeIf(String::isNotBlank)?.let { runCatching { Uri.parse(it) }.getOrNull() }
        ?: return null
    if (!uri.scheme.equals("content", ignoreCase = true)) return null
    val segments = uri.pathSegments
    val audioIndex = segments.indexOf("audio")
    if (audioIndex <= 0 || segments.getOrNull(audioIndex + 1) != "media") return null
    val volume = segments[audioIndex - 1].takeIf(String::isNotBlank) ?: return null
    val audioId = segments.getOrNull(audioIndex + 2)?.toLongOrNull() ?: return null
    return MediaStoreGenreAudioKey(volume, audioId)
}

/** Read indexed genre membership in batches instead of opening every audio file individually. */
private suspend fun readMediaStoreGenreGroups(context: android.content.Context, songs: List<Song>): Map<String, List<Song>> {
    val songsByKey = songs.mapNotNull { song -> mediaStoreGenreAudioKey(song)?.let { it to song } }
        .groupBy({ it.first }, { it.second })
    val unindexedSongs = songs.filter { mediaStoreGenreAudioKey(it) == null }

    val genreSongs = linkedMapOf<String, MutableList<Song>>()
    val seenKeys = linkedMapOf<String, MutableSet<MediaStoreGenreAudioKey>>()
    for (volume in songsByKey.keys.map { it.volume }.distinct()) {
        val genreRows = mutableListOf<Pair<Long, String>>()
        try {
            context.contentResolver.query(
                MediaStore.Audio.Genres.getContentUri(volume),
                arrayOf(MediaStore.Audio.Genres._ID, MediaStore.Audio.Genres.NAME),
                null,
                null,
                MediaStore.Audio.Genres.DEFAULT_SORT_ORDER,
            )?.use { cursor ->
                val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Genres._ID)
                val nameColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Genres.NAME)
                while (cursor.moveToNext()) {
                    val name = cursor.getString(nameColumn)?.trim().orEmpty()
                    if (name.isNotBlank()) genreRows += cursor.getLong(idColumn) to name
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Log.w("LocalMusicScreen", "Could not list indexed genres for $volume", error)
            continue
        }

        val indexedMembership = coroutineScope {
            val readPermits = Semaphore(4)
            genreRows.chunked(16).flatMap { batch ->
                batch.map { (genreId, rawName) ->
                    async(Dispatchers.IO) {
                        readPermits.withPermit {
                            try {
                                val memberIds = mutableListOf<Long>()
                                context.contentResolver.query(
                                    MediaStore.Audio.Genres.Members.getContentUri(volume, genreId),
                                    arrayOf(MediaStore.Audio.Genres.Members.AUDIO_ID),
                                    null,
                                    null,
                                    null,
                                )?.use { cursor ->
                                    val audioIdColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Genres.Members.AUDIO_ID)
                                    while (cursor.moveToNext()) memberIds += cursor.getLong(audioIdColumn)
                                }
                                rawName to memberIds
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (error: Exception) {
                                Log.w("LocalMusicScreen", "Could not list tracks for genre $rawName", error)
                                null
                            }
                        }
                    }
                }.awaitAll().filterNotNull()
            }
        }

        for ((rawName, memberIds) in indexedMembership) {
            val names = splitLocalGenres(rawName)
            for (audioId in memberIds) {
                val key = MediaStoreGenreAudioKey(volume, audioId)
                val matches = songsByKey[key].orEmpty()
                for (name in names) {
                    val seen = seenKeys.getOrPut(name) { linkedSetOf() }
                    if (key in seen) continue
                    seen += key
                    genreSongs.getOrPut(name) { mutableListOf() }.addAll(matches)
                }
            }
        }
    }

    // Keep support for file-backed rows that do not have a MediaStore audio ID
    // (for example CUE and archive tracks), while avoiding per-file metadata
    // reads for the normal MediaStore library.
    val seenUnindexedSongs = linkedMapOf<String, MutableSet<String>>()
    unindexedSongs.chunked(32).forEach { batch ->
        val rawGenres = coroutineScope {
            val readLimit = Semaphore(4)
            batch.map { song ->
                async(Dispatchers.IO) {
                    readLimit.withPermit {
                        withTimeoutOrNull(8_000L) {
                            try {
                                LocalSongMetadataRetriever.retrieve(context, song).genre
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (_: Exception) {
                                null
                            }
                        }
                    }
                }
            }.awaitAll()
        }
        batch.forEachIndexed { index, song ->
            val identity = song.localUri?.takeIf(String::isNotBlank)
                ?: song.localPath?.takeIf(String::isNotBlank)
                ?: song.videoId
            splitLocalGenres(rawGenres[index]).forEach { name ->
                val seen = seenUnindexedSongs.getOrPut(name) { linkedSetOf() }
                if (seen.add(identity)) {
                    genreSongs.getOrPut(name) { mutableListOf() } += song
                }
            }
        }
    }

    return genreSongs.entries
        .sortedBy { it.key.lowercase(Locale.ROOT) }
        .associate { (name, tracks) -> name to tracks.toList() }
}

@Composable
private fun GenresTab(
    groups: Map<String, List<Song>>,
    loading: Boolean,
    contentPadding: PaddingValues,
    onGenreClick: (String, List<Song>) -> Unit,
) {
    when {
        loading -> Column(
            modifier = Modifier.fillMaxSize().padding(contentPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            CircularProgressIndicator()
            Text(
                text = stringResource(R.string.genre_tags_loading),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 16.dp),
            )
        }
        groups.isEmpty() -> Box(
            modifier = Modifier.fillMaxSize().padding(contentPadding),
            contentAlignment = Alignment.Center,
        ) {
            MessageState(
                message = stringResource(R.string.genre_tags_empty),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        else -> LazyColumn(
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            items(groups.entries.toList(), key = { it.key }) { (genre, tracks) ->
                val preview = tracks.firstOrNull()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { onGenreClick(genre, tracks) }
                        .padding(horizontal = PAGE_GUTTER, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (preview?.thumbnailUrl != null) {
                        AsyncImage(
                            model = preview.artworkAt(ROW_ART_PX),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(54.dp).clip(RoundedCornerShape(12.dp)),
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocalOffer,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Column(
                        modifier = Modifier.weight(1f).padding(start = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            genre,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = pluralStringResource(R.plurals.replay_song_count, tracks.size, tracks.size.toString()),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MetadataGroupsTab(
    groups: Map<String, List<Song>>,
    loading: Boolean,
    progress: Int,
    contentPadding: PaddingValues,
    onGroupClick: (String, List<Song>) -> Unit,
) {
    when {
        loading -> Column(
            modifier = Modifier.fillMaxSize().padding(contentPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            CircularProgressIndicator()
            Text(
                text = stringResource(R.string.local_metadata_loading, progress),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 16.dp),
            )
        }
        groups.isEmpty() -> Box(
            modifier = Modifier.fillMaxSize().padding(contentPadding),
            contentAlignment = Alignment.Center,
        ) {
            MessageState(
                message = stringResource(R.string.local_metadata_empty),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        else -> LazyColumn(
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            items(groups.entries.toList(), key = { it.key }) { (name, tracks) ->
                val preview = tracks.firstOrNull()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { onGroupClick(name, tracks) }
                        .padding(horizontal = PAGE_GUTTER, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (preview?.thumbnailUrl != null) {
                        AsyncImage(
                            model = preview.artworkAt(ROW_ART_PX),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(54.dp).clip(RoundedCornerShape(12.dp)),
                        )
                    } else {
                        Box(
                            Modifier.size(54.dp).clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.MusicNote, contentDescription = null)
                        }
                    }
                    Column(Modifier.weight(1f).padding(start = 14.dp)) {
                        Text(
                            text = name,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = pluralStringResource(R.plurals.song_count_plural, tracks.size, tracks.size),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LocalCollectionQuickSearch(
    active: Boolean,
    query: String,
    hint: String,
    onActivate: () -> Unit,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(active) {
        if (active) focusRequester.requestFocus()
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.64f))
            .then(if (active) Modifier else Modifier.clickable(onClick = onActivate))
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(19.dp),
        )
        if (active) {
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (query.isEmpty()) {
                    Text(
                        text = hint,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                    modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                )
            }
            IconButton(onClick = onClose, modifier = Modifier.size(32.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.close),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        } else {
            Text(
                text = hint,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun SongsTab(
    songs: List<Song>,
    viewType: LibraryViewType,
    sortOrder: LocalMusicSort,
    onSortOrderChange: (LocalMusicSort) -> Unit,
    onViewTypeToggle: () -> Unit,
    selectedIds: Set<String> = emptySet(),
    currentSong: Song? = null,
    isPlaying: Boolean = false,
    onSongClick: (List<Song>, Int) -> Unit,
    onSongLongPress: (Song) -> Unit,
    /** The row's ⋮, where holding it does something else — see [SongRow]. */
    onSongMore: ((Song) -> Unit)? = null,
    onSongSwipe: (Song) -> Unit,
    contentPadding: PaddingValues,
    songDropdownMenu: (@Composable (Song) -> Unit)? = null,
    quickSearch: (@Composable (Modifier) -> Unit)? = null,
    showShuffleFab: Boolean = false,
    onShuffle: (List<Song>) -> Unit,
) {
    if (viewType == LibraryViewType.GRID) {
        val gridState = rememberLazyGridState()
        val gridColumns = rememberGridColumns(GridKind.SONGS)
        Box(modifier = Modifier.fillMaxSize()) {
            LazyVerticalGrid(
                columns = ScaledGridCells(gridColumns),
                state = gridState,
                modifier = Modifier.fillMaxSize().pinchToResizeGrid(GridKind.SONGS, gridColumns),
                contentPadding = PaddingValues(
                    start = PAGE_GUTTER,
                    end = PAGE_GUTTER,
                    top = contentPadding.calculateTopPadding() + 6.dp,
                    bottom = contentPadding.calculateBottomPadding() + 8.dp,
                ),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                quickSearch?.let { search ->
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        search(Modifier.fillMaxWidth().padding(vertical = 4.dp))
                    }
                }
                item(span = { GridItemSpan(maxLineSpan) }) {
                    SectionHeader(
                        icon = Icons.Rounded.LibraryMusic,
                        title = pluralStringResource(R.plurals.song_count_plural, songs.size, songs.size),
                        modifier = Modifier.padding(horizontal = 0.dp, vertical = 6.dp),
                        actions = {
                            LocalViewAndSortControls(
                                sortOrder = sortOrder,
                                onSortOrderChange = onSortOrderChange,
                                viewType = viewType,
                                onViewTypeToggle = onViewTypeToggle,
                            )
                        },
                    )
                }
                itemsIndexed(songs) { index, song ->
                    SongGridCard(
                        song = song,
                        selected = (song.localUri ?: song.videoId) in selectedIds,
                        isCurrent = song.isSameTrackAs(currentSong),
                        onClick = { onSongClick(songs, index) },
                        onLongPress = { onSongLongPress(song) },
                    )
                }
            }
            FastScroller(
                gridState = gridState,
                itemCount = songs.size,
                sectionNameForIndex = { index ->
                    val song = songs[index]
                    if (sortOrder == LocalMusicSort.ARTIST_ASC) SectionIndexer.getSectionName(song.artist)
                    else SectionIndexer.getSectionName(song.title)
                },
                contentPadding = PaddingValues(
                    top = contentPadding.calculateTopPadding() + 6.dp,
                    bottom = contentPadding.calculateBottomPadding() + 8.dp,
                ),
                headerCount = if (quickSearch != null) 2 else 1,
            )
            if (showShuffleFab && songs.isNotEmpty()) {
                FloatingActionButton(
                    onClick = { onShuffle(songs) },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(
                            end = 20.dp,
                            bottom = contentPadding.calculateBottomPadding() + 16.dp,
                        ),
                ) {
                    Icon(Icons.Rounded.Shuffle, contentDescription = stringResource(R.string.shuffle))
                }
            }
        }
    } else {
        val listState = rememberLazyListState()
        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = contentPadding,
            ) {
                quickSearch?.let { search ->
                    item {
                        search(Modifier.fillMaxWidth().padding(horizontal = PAGE_GUTTER, vertical = 4.dp))
                    }
                }
                item {
                    SectionHeader(
                        icon = Icons.Rounded.LibraryMusic,
                        title = pluralStringResource(R.plurals.song_count_plural, songs.size, songs.size),
                        actions = {
                            LocalViewAndSortControls(
                                sortOrder = sortOrder,
                                onSortOrderChange = onSortOrderChange,
                                viewType = viewType,
                                onViewTypeToggle = onViewTypeToggle,
                            )
                        },
                    )
                }
                itemsIndexed(songs) { index, song ->
                    SongRow(
                        song = song,
                        selected = (song.localUri ?: song.videoId) in selectedIds,
                        isCurrent = song.isSameTrackAs(currentSong),
                        isPlaying = song.isSameTrackAs(currentSong) && isPlaying,
                        onClick = { onSongClick(songs, index) },
                        onLongPress = { onSongLongPress(song) },
                        onMore = onSongMore?.let { more -> { more(song) } },
                        onSwipeToQueue = { onSongSwipe(song) },
                        dropdownMenu = songDropdownMenu?.let { menu -> { menu(song) } },
                    )
                    if (index < songs.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(start = ROW_DIVIDER_INSET),
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                        )
                    }
                }
            }
            FastScroller(
                listState = listState,
                itemCount = songs.size,
                sectionNameForIndex = { index ->
                    val song = songs[index]
                    if (sortOrder == LocalMusicSort.ARTIST_ASC) SectionIndexer.getSectionName(song.artist)
                    else SectionIndexer.getSectionName(song.title)
                },
                contentPadding = contentPadding,
                headerCount = if (quickSearch != null) 2 else 1,
            )
            if (showShuffleFab && songs.isNotEmpty()) {
                FloatingActionButton(
                    onClick = { onShuffle(songs) },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(
                            end = 20.dp,
                            bottom = contentPadding.calculateBottomPadding() + 16.dp,
                        ),
                ) {
                    Icon(Icons.Rounded.Shuffle, contentDescription = stringResource(R.string.shuffle))
                }
            }
        }
    }
}

// ── Artists tab ───────────────────────────────────────────────────────────────

private fun isHttpArtworkUrl(value: String): Boolean =
    value.startsWith("http://", ignoreCase = true) ||
        value.startsWith("https://", ignoreCase = true)

/** Keep track-level localUri/localPath artwork handling when a collection uses a song cover. */
private fun ArtistEntry.artworkFallbackAt(px: Int, allowOnlineArtwork: Boolean): String? {
    val songArtwork = songs.asSequence()
        .mapNotNull { it.artworkAt(px) }
        .firstOrNull { allowOnlineArtwork || !isHttpArtworkUrl(it) }
    if (songArtwork != null) return songArtwork
    return thumbnailUrl?.artworkAt(px)
        ?.takeIf { allowOnlineArtwork || !isHttpArtworkUrl(it) }
}

@Composable
private fun ArtistsTab(
    artists: List<ArtistEntry>,
    allKeys: List<String>,
    gridKind: GridKind = GridKind.ARTISTS,
    allowRemoteArtwork: Boolean = true,
    viewType: LibraryViewType,
    onViewTypeToggle: () -> Unit,
    artistSort: ArtistSort,
    onArtistSortChange: (ArtistSort) -> Unit,
    manualOrder: List<String>,
    onManualOrderChange: (List<String>) -> Unit,
    onArtistClick: (String, List<Song>) -> Unit,
    onArtistLongPress: ((String, List<Song>) -> Unit)?,
    contentPadding: PaddingValues,
    quickSearch: (@Composable (Modifier) -> Unit)? = null,
) {
    val artistArtworkUris by ArtistArtworkStore.imageUris.collectAsStateWithLifecycle()
    val localOnlyArtistNames by ArtistPageModeStore.localOnlyArtistNames.collectAsStateWithLifecycle()
    val folderArtworkFallbackMode by AppSettings.folderArtworkFallbackMode.collectAsStateWithLifecycle()
    val artistArtworkSizePx = if (viewType == LibraryViewType.GRID) CARD_ART_PX else ROW_ART_PX
    val artistArtworkModels = remember(artists, allowRemoteArtwork, localOnlyArtistNames, artistArtworkUris, artistArtworkSizePx, folderArtworkFallbackMode) {
        artists.map { entry ->
            val isLocalOnlyArtist = !allowRemoteArtwork ||
                entry.name.trim().replace(Regex("\\s+"), " ").lowercase(Locale.ROOT) in localOnlyArtistNames
            val fallbackArtwork = entry.artworkFallbackAt(
                px = artistArtworkSizePx,
                allowOnlineArtwork = !isLocalOnlyArtist,
            )
            ArtistImage(
                name = entry.name,
                fallbackUrl = fallbackArtwork,
                isLarge = false,
                allowOnlineLookup = allowRemoteArtwork && !isLocalOnlyArtist,
                customArtworkUrl = ArtistArtworkStore.imageUriForLibraryArtist(entry.name, artistArtworkUris),
            )
        }
    }
    val artistSongArtworkModels: List<List<Any?>> = remember(artists) {
        artists.map { entry -> entry.songs }
    }
    val artistArtworkHeaderCount = if (quickSearch != null) 2 else 1
    if (viewType == LibraryViewType.GRID) {
        val gridState = rememberLazyGridState()
        PrefetchArtworkAhead(
            state = gridState,
            models = artistArtworkModels,
            headerCount = artistArtworkHeaderCount,
            sizePx = artistArtworkSizePx,
        )
        PrefetchVisibleCollectionSongsAhead(
            state = gridState,
            models = artistSongArtworkModels,
            headerCount = artistArtworkHeaderCount,
            sizePx = ROW_ART_PX,
        )
        val gridColumns = rememberGridColumns(gridKind)
        val dragState = remember { ManualDragState() }
        val allKeySet = remember(allKeys) { allKeys.toHashSet() }
        val manualReorder = artistSort == ArtistSort.MANUAL
        fun boundsForKey(key: String): Rect? = gridState.layoutInfo.visibleItemsInfo
            .firstOrNull { it.key == key }
            ?.let { item ->
                Rect(
                    item.offset.x.toFloat(), item.offset.y.toFloat(),
                    (item.offset.x + item.size.width).toFloat(),
                    (item.offset.y + item.size.height).toFloat(),
                )
            }
        fun keyAt(point: Offset): String? = gridState.layoutInfo.visibleItemsInfo
            .firstOrNull { item ->
                point.x >= item.offset.x && point.x < item.offset.x + item.size.width &&
                    point.y >= item.offset.y && point.y < item.offset.y + item.size.height
            }
            ?.key as? String
        Box(modifier = Modifier.fillMaxSize()) {
            LazyVerticalGrid(
                columns = ScaledGridCells(gridColumns),
                state = gridState,
                modifier = Modifier.fillMaxSize().pinchToResizeGrid(gridKind, gridColumns),
                contentPadding = PaddingValues(
                    start = PAGE_GUTTER,
                    end = PAGE_GUTTER,
                    top = contentPadding.calculateTopPadding() + 6.dp,
                    bottom = contentPadding.calculateBottomPadding() + 8.dp,
                ),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                quickSearch?.let { search ->
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        search(Modifier.fillMaxWidth().padding(vertical = 4.dp))
                    }
                }
                item(span = { GridItemSpan(maxLineSpan) }) {
                    SectionHeader(
                        icon = Icons.Rounded.Person,
                        title = pluralStringResource(R.plurals.artist_count, artists.size, artists.size),
                        modifier = Modifier.padding(horizontal = 0.dp, vertical = 6.dp),
                        actions = {
                            ArtistViewAndSortControls(
                                sortOrder = artistSort,
                                onSortOrderChange = onArtistSortChange,
                                viewType = viewType,
                                onViewTypeToggle = onViewTypeToggle,
                            )
                        },
                    )
                }
                items(artists, key = { it.key }) { entry ->
                    val isLocalOnlyArtist = !allowRemoteArtwork ||
                        entry.name.trim().replace(Regex("\\s+"), " ").lowercase(Locale.ROOT) in localOnlyArtistNames
                    val fallbackArtwork = entry.artworkFallbackAt(
                        px = artistArtworkSizePx,
                        allowOnlineArtwork = !isLocalOnlyArtist,
                    )
                    ManualOrderItem(
                        itemKey = entry.key,
                        enabled = manualReorder,
                        allKeys = allKeys,
                        allKeySet = allKeySet,
                        savedOrder = manualOrder,
                        dragState = dragState,
                        boundsForKey = ::boundsForKey,
                        keyAt = ::keyAt,
                        onManualOrderChange = onManualOrderChange,
                    ) {
                        ArtistGridCard(
                            name = entry.name,
                            songCount = entry.songs.size,
                            thumbnailUrl = fallbackArtwork,
                            customArtworkUrl = ArtistArtworkStore.imageUriForLibraryArtist(entry.name, artistArtworkUris),
                            allowRemoteArtwork = allowRemoteArtwork && !isLocalOnlyArtist,
                            onClick = { onArtistClick(entry.name, entry.songs) },
                            onLongPress = if (manualReorder) null else onArtistLongPress?.let { { it(entry.name, entry.songs) } },
                        )
                    }
                }
            }
            FastScroller(
                gridState = gridState,
                itemCount = artists.size,
                sectionNameForIndex = { index -> SectionIndexer.getSectionName(artists[index].name) },
                contentPadding = PaddingValues(
                    top = contentPadding.calculateTopPadding() + 6.dp,
                    bottom = contentPadding.calculateBottomPadding() + 8.dp,
                ),
                headerCount = if (quickSearch != null) 2 else 1,
            )
        }
    } else {
        val listState = rememberLazyListState()
        PrefetchArtworkAhead(
            state = listState,
            models = artistArtworkModels,
            headerCount = artistArtworkHeaderCount,
            sizePx = artistArtworkSizePx,
        )
        PrefetchVisibleCollectionSongsAhead(
            state = listState,
            models = artistSongArtworkModels,
            headerCount = artistArtworkHeaderCount,
            sizePx = ROW_ART_PX,
        )
        val dragState = remember { ManualDragState() }
        val allKeySet = remember(allKeys) { allKeys.toHashSet() }
        val manualReorder = artistSort == ArtistSort.MANUAL
        fun boundsForKey(key: String): Rect? = listState.layoutInfo.visibleItemsInfo
            .firstOrNull { it.key == key }
            ?.let { item -> Rect(0f, item.offset.toFloat(), item.size.toFloat(), (item.offset + item.size).toFloat()) }
        fun keyAt(point: Offset): String? = listState.layoutInfo.visibleItemsInfo
            .firstOrNull { item -> point.y >= item.offset && point.y < item.offset + item.size }
            ?.key as? String
        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = contentPadding,
            ) {
                quickSearch?.let { search ->
                    item {
                        search(Modifier.fillMaxWidth().padding(horizontal = PAGE_GUTTER, vertical = 4.dp))
                    }
                }
                item {
                    SectionHeader(
                        icon = Icons.Rounded.Person,
                        title = pluralStringResource(R.plurals.artist_count, artists.size, artists.size),
                        actions = {
                            ArtistViewAndSortControls(
                                sortOrder = artistSort,
                                onSortOrderChange = onArtistSortChange,
                                viewType = viewType,
                                onViewTypeToggle = onViewTypeToggle,
                            )
                        },
                    )
                }
                items(artists, key = { it.key }) { entry ->
                    val isLocalOnlyArtist = !allowRemoteArtwork ||
                        entry.name.trim().replace(Regex("\\s+"), " ").lowercase(Locale.ROOT) in localOnlyArtistNames
                    val fallbackArtwork = entry.artworkFallbackAt(
                        px = artistArtworkSizePx,
                        allowOnlineArtwork = !isLocalOnlyArtist,
                    )
                    ManualOrderItem(
                        itemKey = entry.key,
                        enabled = manualReorder,
                        allKeys = allKeys,
                        allKeySet = allKeySet,
                        savedOrder = manualOrder,
                        dragState = dragState,
                        boundsForKey = ::boundsForKey,
                        keyAt = ::keyAt,
                        onManualOrderChange = onManualOrderChange,
                    ) {
                        Column {
                            ArtistRow(
                                name = entry.name,
                                songCount = entry.songs.size,
                                thumbnailUrl = fallbackArtwork,
                                customArtworkUrl = ArtistArtworkStore.imageUriForLibraryArtist(entry.name, artistArtworkUris),
                                allowRemoteArtwork = allowRemoteArtwork && !isLocalOnlyArtist,
                                onClick = { onArtistClick(entry.name, entry.songs) },
                                onLongPress = if (manualReorder) null else onArtistLongPress?.let { { it(entry.name, entry.songs) } },
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(start = ROW_DIVIDER_INSET),
                                thickness = 0.5.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                            )
                        }
                    }
                }
            }
            FastScroller(
                listState = listState,
                itemCount = artists.size,
                sectionNameForIndex = { index -> SectionIndexer.getSectionName(artists[index].name) },
                contentPadding = contentPadding,
                headerCount = if (quickSearch != null) 2 else 1,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ArtistRow(
    name: String,
    songCount: Int,
    thumbnailUrl: String? = null,
    customArtworkUrl: String? = null,
    allowRemoteArtwork: Boolean = true,
    onClick: () -> Unit,
    onLongPress: (() -> Unit)? = null,
) {
    val folderArtworkFallbackMode by AppSettings.folderArtworkFallbackMode.collectAsStateWithLifecycle()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongPress)
            .padding(horizontal = PAGE_GUTTER, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Avatar circle
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Person,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(26.dp),
            )
            val imageModel = remember(name, thumbnailUrl, allowRemoteArtwork, customArtworkUrl, folderArtworkFallbackMode) {
                ArtistImage(
                    name = name,
                    fallbackUrl = thumbnailUrl?.artworkAt(ROW_ART_PX),
                    isLarge = false,
                    allowOnlineLookup = allowRemoteArtwork,
                    customArtworkUrl = customArtworkUrl,
                )
            }
            AsyncImage(
                model = imageModel,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .thumbnailBorder(CircleShape),
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = pluralStringResource(R.plurals.song_count_plural, songCount, songCount),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(
            imageVector = Icons.Rounded.PlayArrow,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ArtistGridCard(
    name: String,
    songCount: Int,
    thumbnailUrl: String?,
    customArtworkUrl: String? = null,
    allowRemoteArtwork: Boolean = true,
    onClick: () -> Unit,
    onLongPress: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val folderArtworkFallbackMode by AppSettings.folderArtworkFallbackMode.collectAsStateWithLifecycle()
    val cardCompact = rememberCardCompact()
    val titleOverlay = rememberGridTitleOverlay()
    val countLabel = pluralStringResource(R.plurals.song_count_plural, songCount, songCount)
    Column(
        modifier = modifier
            .then(cardCompact.measure)
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongPress)
            .padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.88f)
                .aspectRatio(1f)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Person,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(44.dp),
            )
            val imageModel = remember(name, thumbnailUrl, allowRemoteArtwork, customArtworkUrl, folderArtworkFallbackMode) {
                ArtistImage(
                    name = name,
                    fallbackUrl = thumbnailUrl?.artworkAt(CARD_ART_PX),
                    isLarge = false,
                    allowOnlineLookup = allowRemoteArtwork,
                    customArtworkUrl = customArtworkUrl,
                )
            }
            AsyncImage(
                model = imageModel,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .thumbnailBorder(CircleShape),
            )
            if (titleOverlay) {
                GridTitleOnArt(
                    title = name,
                    subtitle = countLabel,
                    tileWidth = cardCompact.width,
                )
            }
        }
        if (!titleOverlay) {
            Spacer(Modifier.height(if (cardCompact.compact) 4.dp else 8.dp))
            Text(
                text = name,
                style = if (cardCompact.compact) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            if (!cardCompact.compact) Text(
                text = countLabel,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }
}

// ── Albums tab ────────────────────────────────────────────────────────────────

/**
 * One row of the Albums tab, whichever of the two things it came from.
 *
 * The tab used to be a `Map.Entry<String, List<Song>>` straight off a `groupBy`,
 * which was exactly as much as a tag grouping can say. A downloaded release
 * knows three more things — its own cover, whether it is a playlist rather than
 * an album, and the order its tracks go in — and none of those has anywhere to
 * live in a map entry.
 */
private class AlbumEntry(
    val title: String,
    val artist: String,
    val thumbnailUrl: String?,
    /** Billed as a playlist rather than by artist; see [AlbumRow]. */
    val playlist: Boolean,
    /** Kept in the order it was downloaded in, which is the release's own. */
    val songs: List<Song>,
    /** Whether this is a release the user asked for, or a grouping inferred. */
    val asked: Boolean,
    /**
     * What the list keys this row by — the release's own id where it has one.
     *
     * Not the title: an album and a playlist can be called the same thing (a
     * self-titled record and its "This is …" mix, say), and two rows sharing a
     * key is a crash out of `LazyColumn` rather than a cosmetic clash.
     */
    val key: String,
)

private fun sortArtistEntries(
    entries: List<ArtistEntry>,
    sort: ArtistSort,
    manualOrder: List<String>,
    playStats: Map<String, com.music.bitchord.feature.localsongactions.domain.model.LocalPlayStats>,
): List<ArtistEntry> {
    val mostSongs = entries.sortedWith(
        compareByDescending<ArtistEntry> { it.songs.size }.thenBy { it.name.lowercase(Locale.ROOT) },
    )
    return when (sort) {
        ArtistSort.DEFAULT, ArtistSort.MOST_SONGS -> mostSongs
        ArtistSort.MOST_PLAYED -> entries.sortedWith(
            compareByDescending<ArtistEntry> { entryPlayCount(it.songs, playStats) }
                .thenBy { it.name.lowercase(Locale.ROOT) },
        )
        ArtistSort.RECENTLY_PLAYED -> entries.sortedWith(
            compareByDescending<ArtistEntry> { entryLastPlayed(it.songs, playStats) }
                .thenBy { it.name.lowercase(Locale.ROOT) },
        )
        ArtistSort.DATE_ADDED -> entries.sortedWith(
            compareByDescending<ArtistEntry> { it.songs.maxOfOrNull { song -> song.localDateAddedSeconds ?: Long.MIN_VALUE } ?: Long.MIN_VALUE }
                .thenBy { it.name.lowercase(Locale.ROOT) },
        )
        ArtistSort.DATE_MODIFIED -> entries.sortedWith(
            compareByDescending<ArtistEntry> { it.songs.maxOfOrNull { song -> song.localDateModifiedSeconds ?: Long.MIN_VALUE } ?: Long.MIN_VALUE }
                .thenBy { it.name.lowercase(Locale.ROOT) },
        )
        ArtistSort.NAME_ASC -> entries.sortedBy { it.name.lowercase(Locale.ROOT) }
        ArtistSort.NAME_DESC -> entries.sortedByDescending { it.name.lowercase(Locale.ROOT) }
        ArtistSort.MANUAL -> applyManualOrder(mostSongs, manualOrder, ArtistEntry::key)
    }
}

private fun sortAlbumEntries(
    entries: List<AlbumEntry>,
    sort: CollectionSort,
    manualOrder: List<String>,
    playStats: Map<String, com.music.bitchord.feature.localsongactions.domain.model.LocalPlayStats>,
): List<AlbumEntry> {
    val ascending = entries.sortedWith(
        compareByDescending<AlbumEntry> { it.asked }.thenBy { it.title.lowercase(Locale.ROOT) },
    )
    return when (sort) {
        CollectionSort.DEFAULT, CollectionSort.TITLE_ASC -> ascending
        CollectionSort.TITLE_DESC -> entries.sortedWith(
            compareByDescending<AlbumEntry> { it.asked }.thenByDescending { it.title.lowercase(Locale.ROOT) },
        )
        CollectionSort.MOST_PLAYED -> entries.sortedWith(
            compareByDescending<AlbumEntry> { entryPlayCount(it.songs, playStats) }
                .thenBy { it.title.lowercase(Locale.ROOT) },
        )
        CollectionSort.RECENTLY_PLAYED -> entries.sortedWith(
            compareByDescending<AlbumEntry> { entryLastPlayed(it.songs, playStats) }
                .thenBy { it.title.lowercase(Locale.ROOT) },
        )
        CollectionSort.DATE_ADDED -> entries.sortedWith(
            compareByDescending<AlbumEntry> { it.songs.maxOfOrNull { song -> song.localDateAddedSeconds ?: Long.MIN_VALUE } ?: Long.MIN_VALUE }
                .thenBy { it.title.lowercase(Locale.ROOT) },
        )
        CollectionSort.DATE_MODIFIED -> entries.sortedWith(
            compareByDescending<AlbumEntry> { it.songs.maxOfOrNull { song -> song.localDateModifiedSeconds ?: Long.MIN_VALUE } ?: Long.MIN_VALUE }
                .thenBy { it.title.lowercase(Locale.ROOT) },
        )
        CollectionSort.MANUAL -> applyManualOrder(ascending, manualOrder, AlbumEntry::key)
    }
}

private fun entryPlayCount(
    songs: List<Song>,
    snapshot: Map<String, com.music.bitchord.feature.localsongactions.domain.model.LocalPlayStats>,
): Long = songs.sumOf { LocalPlayStatsStore.getStats(it, snapshot).playedCount.toLong() }

private fun entryLastPlayed(
    songs: List<Song>,
    snapshot: Map<String, com.music.bitchord.feature.localsongactions.domain.model.LocalPlayStats>,
): Long = songs.maxOfOrNull { LocalPlayStatsStore.getStats(it, snapshot).lastPlayedTimestamp } ?: 0L

private fun <T> applyManualOrder(items: List<T>, order: List<String>, key: (T) -> String): List<T> {
    if (order.isEmpty()) return items
    val rank = order.withIndex().associate { it.value to it.index }
    return items.withIndex()
        .sortedWith(compareBy<IndexedValue<T>> { rank[key(it.value)] ?: Int.MAX_VALUE }.thenBy { it.index })
        .map(IndexedValue<T>::value)
}

private fun moveManualOrder(
    savedOrder: List<String>,
    allKeys: List<String>,
    sourceKey: String,
    targetKey: String,
): List<String> {
    if (sourceKey == targetKey) return savedOrder
    val allowed = allKeys.toHashSet()
    val order = (savedOrder.asSequence().filter { it in allowed } + allKeys.asSequence())
        .distinct()
        .toMutableList()
    val from = order.indexOf(sourceKey)
    val to = order.indexOf(targetKey)
    if (from < 0 || to < 0) return savedOrder
    order.add(to, order.removeAt(from))
    return order
}

private class ManualDragState {
    var draggedKey by mutableStateOf<String?>(null)
    var targetKey by mutableStateOf<String?>(null)
    var pointer by mutableStateOf(Offset.Zero)
    var delta by mutableStateOf(Offset.Zero)
}

@Composable
private fun ManualOrderItem(
    itemKey: String,
    enabled: Boolean,
    allKeys: List<String>,
    allKeySet: Set<String>,
    savedOrder: List<String>,
    dragState: ManualDragState,
    boundsForKey: (String) -> Rect?,
    keyAt: (Offset) -> String?,
    onManualOrderChange: (List<String>) -> Unit,
    content: @Composable () -> Unit,
) {
    val reorderGesture = if (enabled) {
        Modifier.pointerInput(itemKey, allKeys, savedOrder) {
            detectDragGesturesAfterLongPress(
                onDragStart = { localPosition ->
                    boundsForKey(itemKey)?.let { bounds ->
                        dragState.draggedKey = itemKey
                        dragState.targetKey = itemKey
                        dragState.pointer = bounds.topLeft + localPosition
                        dragState.delta = Offset.Zero
                    }
                },
                onDrag = { change, amount ->
                    if (dragState.draggedKey == itemKey) {
                        change.consume()
                        dragState.pointer += amount
                        dragState.delta += amount
                        keyAt(dragState.pointer)
                            ?.takeIf(allKeySet::contains)
                            ?.let { dragState.targetKey = it }
                    }
                },
                onDragEnd = {
                    val source = dragState.draggedKey
                    val target = dragState.targetKey
                    if (source == itemKey && target != null && target != source) {
                        onManualOrderChange(moveManualOrder(savedOrder, allKeys, source, target))
                    }
                    dragState.draggedKey = null
                    dragState.targetKey = null
                    dragState.delta = Offset.Zero
                },
                onDragCancel = {
                    dragState.draggedKey = null
                    dragState.targetKey = null
                    dragState.delta = Offset.Zero
                },
            )
        }
    } else {
        Modifier
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(reorderGesture)
            .graphicsLayer {
                val dragging = enabled && dragState.draggedKey == itemKey
                translationX = if (dragging) dragState.delta.x else 0f
                translationY = if (dragging) dragState.delta.y else 0f
                shadowElevation = if (dragging) 8f else 0f
                alpha = if (dragging) 0.88f else 1f
            },
    ) {
        content()
        if (enabled) {
            Icon(
                imageVector = Icons.Rounded.DragHandle,
                contentDescription = stringResource(R.string.sort_manual_order),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 4.dp)
                    .size(22.dp),
            )
        }
    }
}

/**
 * The Albums tab's rows: the releases downloaded whole, then whatever else the
 * files' own album tags group up.
 *
 * The two are merged rather than shown as separate sections because they are the
 * same kind of thing to whoever is looking for one — a folder of songs with a
 * name they remember. What matters is only that the *named* ones win a collision:
 * an album downloaded whole also stamps its name onto each of its tracks (see
 * `withAlbum` in MainActivity), so without this every one of them would appear
 * twice, once with its cover and once without.
 *
 * Releases lead within their own alphabetical run rather than being sorted
 * together, because a tag grouping is a guess and a recorded release is not.
 */
private fun albumEntries(
    songs: List<Song>,
    collections: List<DownloadedCollection>,
): List<AlbumEntry> {
    val asked = collections.map { collection ->
        AlbumEntry(
            title = collection.title,
            artist = collection.subtitle.ifBlank {
                collection.songs.firstOrNull()?.artist.orEmpty()
            },
            thumbnailUrl = collection.thumbnailUrl,
            playlist = collection.playlist,
            songs = collection.songs,
            asked = true,
            key = "asked:${collection.id}",
        )
    }
    val claimed = asked.mapTo(HashSet()) { it.title.lowercase(Locale.ROOT) }
    val derived = songs
        .groupBy { it.albumName }
        .mapNotNull { (name, group) ->
            // Null is every track that never said what release it was off, and
            // there is no row to draw for "no album" — those are the Songs tab's
            // and nothing else's.
            if (name == null || name.lowercase(Locale.ROOT) in claimed) return@mapNotNull null
            AlbumEntry(
                title = name,
                artist = group.firstOrNull()?.artist.orEmpty(),
                // Preserve each track's local URI/path so the local artwork
                // fetcher can extract embedded covers and apply the folder-art
                // policy. The bare thumbnailUrl can point at a stale MediaStore
                // proxy and skips that source selection.
                thumbnailUrl = group.firstNotNullOfOrNull { it.artworkAt(ROW_ART_PX) },
                playlist = false,
                songs = group.sortedByAlbumTrackOrder(),
                asked = false,
                key = "tagged:$name",
            )
        }
    return (asked + derived).sortedWith(
        compareByDescending<AlbumEntry> { it.asked }.thenBy { it.title.lowercase(Locale.ROOT) },
    )
}

@Composable
private fun AlbumsTab(
    albums: List<AlbumEntry>,
    allKeys: List<String>,
    albumSort: CollectionSort,
    onAlbumSortChange: (CollectionSort) -> Unit,
    manualOrder: List<String>,
    onManualOrderChange: (List<String>) -> Unit,
    viewType: LibraryViewType,
    onViewTypeToggle: () -> Unit,
    selectedKeys: Set<String> = emptySet(),
    onAlbumClick: (AlbumEntry) -> Unit,
    onAlbumLongPress: ((AlbumEntry) -> Unit)?,
    contentPadding: PaddingValues,
    keepArtworkAspectRatio: Boolean,
    quickSearch: (@Composable (Modifier) -> Unit)? = null,
    selectionToolbar: (@Composable (Color) -> Unit)? = null,
    selectionArtworkUrl: String? = null,
) {
    val folderArtworkFallbackMode by AppSettings.folderArtworkFallbackMode.collectAsStateWithLifecycle()
    val albumArtworkSizePx = if (viewType == LibraryViewType.GRID) CARD_ART_PX else ROW_ART_PX
    val albumArtworkModels = remember(albums, albumArtworkSizePx, folderArtworkFallbackMode) {
        albums.map { it.thumbnailUrl?.artworkAt(albumArtworkSizePx) }
    }
    val albumSongArtworkModels: List<List<Any?>> = remember(albums) {
        albums.map { entry -> entry.songs }
    }
    val albumArtworkHeaderCount = 1 + (if (quickSearch != null) 1 else 0) + (if (selectionToolbar != null) 1 else 0)
    val selectionPalette = rememberArtworkPalette(selectionArtworkUrl)
    val selectionToolbarBackground = selectionPalette.wash
    val selectionToolbarContentColor = if (selectionToolbarBackground.luminance() > 0.5f) Color.Black else Color.White
    if (viewType == LibraryViewType.GRID) {
        val gridState = rememberLazyGridState()
        PrefetchArtworkAhead(
            state = gridState,
            models = albumArtworkModels,
            headerCount = albumArtworkHeaderCount,
            sizePx = albumArtworkSizePx,
        )
        PrefetchVisibleCollectionSongsAhead(
            state = gridState,
            models = albumSongArtworkModels,
            headerCount = albumArtworkHeaderCount,
            sizePx = ROW_ART_PX,
        )
        val gridColumns = rememberGridColumns(GridKind.ALBUMS)
        val dragState = remember { ManualDragState() }
        val allKeySet = remember(allKeys) { allKeys.toHashSet() }
        val manualReorder = albumSort == CollectionSort.MANUAL
        fun boundsForKey(key: String): Rect? = gridState.layoutInfo.visibleItemsInfo
            .firstOrNull { it.key == key }
            ?.let { item ->
                Rect(
                    item.offset.x.toFloat(), item.offset.y.toFloat(),
                    (item.offset.x + item.size.width).toFloat(),
                    (item.offset.y + item.size.height).toFloat(),
                )
            }
        fun keyAt(point: Offset): String? = gridState.layoutInfo.visibleItemsInfo
            .firstOrNull { item ->
                point.x >= item.offset.x && point.x < item.offset.x + item.size.width &&
                    point.y >= item.offset.y && point.y < item.offset.y + item.size.height
            }
            ?.key as? String
        Box(modifier = Modifier.fillMaxSize()) {
            LazyVerticalGrid(
                columns = ScaledGridCells(gridColumns),
                state = gridState,
                modifier = Modifier.fillMaxSize().pinchToResizeGrid(GridKind.ALBUMS, gridColumns),
                contentPadding = PaddingValues(
                    start = PAGE_GUTTER,
                    end = PAGE_GUTTER,
                    top = contentPadding.calculateTopPadding() + 6.dp,
                    bottom = contentPadding.calculateBottomPadding() + 8.dp,
                ),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                quickSearch?.let { search ->
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        search(Modifier.fillMaxWidth().padding(vertical = 4.dp))
                    }
                }
                if (selectionToolbar != null) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .background(selectionToolbarBackground),
                        ) {
                            selectionToolbar(selectionToolbarContentColor)
                        }
                    }
                }
                item(span = { GridItemSpan(maxLineSpan) }) {
                    SectionHeader(
                        icon = Icons.Rounded.Album,
                        title = pluralStringResource(R.plurals.album_count, albums.size, albums.size),
                        modifier = Modifier.padding(horizontal = 0.dp, vertical = 6.dp),
                        actions = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CollectionSortControl(albumSort, onAlbumSortChange)
                                LocalViewAndSortControls(
                                    sortOrder = LocalMusicSort.TITLE_ASC,
                                    onSortOrderChange = {},
                                    viewType = viewType,
                                    onViewTypeToggle = onViewTypeToggle,
                                    showSort = false,
                                )
                            }
                        },
                    )
                }
                if (albums.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        MessageState(
                            message = stringResource(R.string.no_local_albums),
                        )
                    }
                }
                items(albums, key = { it.key }) { entry ->
                    ManualOrderItem(
                        itemKey = entry.key,
                        enabled = manualReorder,
                        allKeys = allKeys,
                        allKeySet = allKeySet,
                        savedOrder = manualOrder,
                        dragState = dragState,
                        boundsForKey = ::boundsForKey,
                        keyAt = ::keyAt,
                        onManualOrderChange = onManualOrderChange,
                    ) {
                        AlbumGridCard(
                            entry = entry,
                            keepArtworkAspectRatio = keepArtworkAspectRatio,
                            selected = entry.key in selectedKeys,
                            onClick = { onAlbumClick(entry) },
                            onLongPress = if (manualReorder) null else onAlbumLongPress?.let { { it(entry) } },
                        )
                    }
                }
            }
            FastScroller(
                gridState = gridState,
                itemCount = albums.size,
                sectionNameForIndex = { index -> SectionIndexer.getSectionName(albums[index].title) },
                contentPadding = PaddingValues(
                    top = contentPadding.calculateTopPadding() + 6.dp,
                    bottom = contentPadding.calculateBottomPadding() + 8.dp,
                ),
                headerCount = 1 + (if (quickSearch != null) 1 else 0) + (if (selectionToolbar != null) 1 else 0),
            )
        }
    } else {
        val listState = rememberLazyListState()
        PrefetchArtworkAhead(
            state = listState,
            models = albumArtworkModels,
            headerCount = albumArtworkHeaderCount,
            sizePx = albumArtworkSizePx,
        )
        PrefetchVisibleCollectionSongsAhead(
            state = listState,
            models = albumSongArtworkModels,
            headerCount = albumArtworkHeaderCount,
            sizePx = ROW_ART_PX,
        )
        val dragState = remember { ManualDragState() }
        val allKeySet = remember(allKeys) { allKeys.toHashSet() }
        val manualReorder = albumSort == CollectionSort.MANUAL
        fun boundsForKey(key: String): Rect? = listState.layoutInfo.visibleItemsInfo
            .firstOrNull { it.key == key }
            ?.let { item -> Rect(0f, item.offset.toFloat(), item.size.toFloat(), (item.offset + item.size).toFloat()) }
        fun keyAt(point: Offset): String? = listState.layoutInfo.visibleItemsInfo
            .firstOrNull { item -> point.y >= item.offset && point.y < item.offset + item.size }
            ?.key as? String
        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = contentPadding,
            ) {
                quickSearch?.let { search ->
                    item {
                        search(Modifier.fillMaxWidth().padding(horizontal = PAGE_GUTTER, vertical = 4.dp))
                    }
                }
                if (selectionToolbar != null) {
                    item {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .background(selectionToolbarBackground),
                        ) {
                            selectionToolbar(selectionToolbarContentColor)
                        }
                    }
                }
                item {
                    SectionHeader(
                        icon = Icons.Rounded.Album,
                        title = pluralStringResource(R.plurals.album_count, albums.size, albums.size),
                        actions = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CollectionSortControl(albumSort, onAlbumSortChange)
                                LocalViewAndSortControls(
                                    sortOrder = LocalMusicSort.TITLE_ASC,
                                    onSortOrderChange = {},
                                    viewType = viewType,
                                    onViewTypeToggle = onViewTypeToggle,
                                    showSort = false,
                                )
                            }
                        },
                    )
                }
                if (albums.isEmpty()) {
                    item {
                        MessageState(
                            message = stringResource(R.string.no_local_albums),
                        )
                    }
                }
                items(albums, key = { it.key }) { entry ->
                    ManualOrderItem(
                        itemKey = entry.key,
                        enabled = manualReorder,
                        allKeys = allKeys,
                        allKeySet = allKeySet,
                        savedOrder = manualOrder,
                        dragState = dragState,
                        boundsForKey = ::boundsForKey,
                        keyAt = ::keyAt,
                        onManualOrderChange = onManualOrderChange,
                    ) {
                        Column {
                            AlbumRow(
                                entry = entry,
                                keepArtworkAspectRatio = keepArtworkAspectRatio,
                                selected = entry.key in selectedKeys,
                                onClick = { onAlbumClick(entry) },
                                onLongPress = if (manualReorder) null else onAlbumLongPress?.let { { it(entry) } },
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(start = ROW_DIVIDER_INSET),
                                thickness = 0.5.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                            )
                        }
                    }
                }
            }
            FastScroller(
                listState = listState,
                itemCount = albums.size,
                sectionNameForIndex = { index -> SectionIndexer.getSectionName(albums[index].title) },
                contentPadding = contentPadding,
                headerCount = 1 + (if (quickSearch != null) 1 else 0) + (if (selectionToolbar != null) 1 else 0),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AlbumGridCard(
    entry: AlbumEntry,
    keepArtworkAspectRatio: Boolean,
    selected: Boolean = false,
    onClick: () -> Unit,
    onLongPress: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val folderArtworkFallbackMode by AppSettings.folderArtworkFallbackMode.collectAsStateWithLifecycle()
    val artworkModel = remember(entry.thumbnailUrl, folderArtworkFallbackMode) {
        entry.thumbnailUrl?.artworkAt(CARD_ART_PX)
    }
    val cardCompact = rememberCardCompact()
    val titleOverlay = rememberGridTitleOverlay()
    Column(
        modifier = modifier
            .then(cardCompact.measure)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else Color.Transparent)
            .combinedClickable(onClick = onClick, onLongClick = onLongPress)
            .padding(4.dp),
    ) {
        val shape = RoundedCornerShape(12.dp)
        val songCount = pluralStringResource(
            R.plurals.song_count_plural,
            entry.songs.size,
            entry.songs.size,
        )
        val playlistLabel = stringResource(R.string.playlist)
        val subtitle = buildString {
            if (entry.playlist) {
                append(playlistLabel)
                append(" · ")
            } else if (entry.artist.isNotBlank() && entry.artist != entry.title) {
                append("${entry.artist} · ")
            }
            append(songCount)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(shape)
                .thumbnailBorder(shape)
                .background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (entry.playlist) Icons.AutoMirrored.Rounded.QueueMusic else Icons.Rounded.Album,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(36.dp),
            )
            if (entry.thumbnailUrl != null) {
                AsyncImage(
                    model = artworkModel,
                    contentDescription = null,
                    contentScale = if (keepArtworkAspectRatio) ContentScale.Fit else ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            if (titleOverlay) {
                GridTitleOnArt(
                    title = entry.title,
                    subtitle = subtitle,
                    tileWidth = cardCompact.width,
                    highlight = selected,
                )
            }
        }
        if (!titleOverlay) {
            Spacer(Modifier.height(if (cardCompact.compact) 4.dp else 8.dp))
            Text(
                text = entry.title,
                style = if (cardCompact.compact) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleMedium,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!cardCompact.compact) Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AlbumRow(
    entry: AlbumEntry,
    keepArtworkAspectRatio: Boolean,
    selected: Boolean = false,
    onClick: () -> Unit,
    onLongPress: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else Color.Transparent, RoundedCornerShape(10.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongPress)
            .padding(horizontal = PAGE_GUTTER, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CollectionArtwork(
            url = entry.thumbnailUrl,
            playlist = entry.playlist,
            size = 48.dp,
            keepArtworkAspectRatio = keepArtworkAspectRatio,
        )
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = entry.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val songCount = pluralStringResource(
                R.plurals.song_count_plural,
                entry.songs.size,
                entry.songs.size,
            )
            val playlistLabel = stringResource(R.string.playlist)
            Text(
                text = buildString {
                    // A playlist's tracks are off forty different releases, so
                    // the first one's artist is not a credit for it — the kind
                    // of thing it is says more, and is true.
                    if (entry.playlist) {
                        append(playlistLabel)
                        append(" · ")
                    } else if (entry.artist.isNotBlank() && entry.artist != entry.title) {
                        append("${entry.artist} · ")
                    }
                    append(songCount)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.PlayArrow,
            contentDescription = if (selected) stringResource(R.string.selected) else null,
            tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}

/**
 * A release's cover, with a glyph standing in when there isn't one.
 *
 * The placeholder is not a fallback so much as the common case for anything
 * grouped off tags: those files' artwork is whatever the media scanner extracted,
 * which for a `.m4a` this app wrote is frequently nothing at all. Drawn behind
 * the image rather than instead of it, so a cover that loads late replaces the
 * glyph without the row changing size under it.
 */
@Composable
private fun CollectionArtwork(
    url: String?,
    playlist: Boolean,
    size: Dp,
    keepArtworkAspectRatio: Boolean,
) {
    val folderArtworkFallbackMode by AppSettings.folderArtworkFallbackMode.collectAsStateWithLifecycle()
    val artworkModel = remember(url, folderArtworkFallbackMode) { url?.artworkAt(ROW_ART_PX) }
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(MaterialTheme.colorScheme.secondaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = if (playlist) Icons.AutoMirrored.Rounded.QueueMusic else Icons.Rounded.Album,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.size(size * 0.54f),
        )
        if (url != null) {
            AsyncImage(
                model = artworkModel,
                contentDescription = null,
                contentScale = if (keepArtworkAspectRatio) ContentScale.Fit else ContentScale.Crop,
                modifier = Modifier
                    .size(size)
                    .clip(shape)
                    .thumbnailBorder(shape),
            )
        }
    }
}

// ── Shared helpers ────────────────────────────────────────────────────────────

/** Whether this track is a hit for a query typed into [LocalSearchField]. */
private fun Song.matchesSearch(query: String): Boolean =
    title.contains(query, ignoreCase = true) ||
        artist.contains(query, ignoreCase = true) ||
        albumName?.contains(query, ignoreCase = true) == true

private fun List<Song>.sortedForLibrary(
    order: LocalMusicSort,
    playStats: Map<String, com.music.bitchord.feature.localsongactions.domain.model.LocalPlayStats>,
): List<Song> = when (order) {
    LocalMusicSort.TITLE_ASC -> sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title })
    LocalMusicSort.TITLE_DESC -> sortedWith(compareByDescending<Song> { it.title.lowercase(Locale.ROOT) })
    LocalMusicSort.ARTIST_ASC -> sortedWith(
        compareBy<Song, String>(String.CASE_INSENSITIVE_ORDER) { it.artist }
            .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title },
    )
    LocalMusicSort.DATE_ADDED -> sortedWith(
        compareByDescending<Song> { it.localDateAddedSeconds ?: Long.MIN_VALUE }
            .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title },
    )
    LocalMusicSort.DATE_MODIFIED -> sortedWith(
        compareByDescending<Song> { it.localDateModifiedSeconds ?: Long.MIN_VALUE }
            .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title },
    )
    LocalMusicSort.DURATION_DESC -> sortedWith(
        compareByDescending<Song> { it.durationMillis() }
            .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title },
    )
    LocalMusicSort.RECENTLY_PLAYED -> sortedWith(
        compareByDescending<Song> { LocalPlayStatsStore.getStats(it, playStats).lastPlayedTimestamp }
            .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title },
    )
    LocalMusicSort.MOST_PLAYED -> sortedWith(
        compareByDescending<Song> { LocalPlayStatsStore.getStats(it, playStats).playedCount }
            .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title },
    )
}

private fun sortLocalDetailSongs(
    songs: List<Song>,
    order: SongSort,
    playStats: Map<String, com.music.bitchord.feature.localsongactions.domain.model.LocalPlayStats>,
): List<Song> = when (order) {
    SongSort.DEFAULT -> songs
    SongSort.TITLE_ASC -> songs.sortedBy { it.title.lowercase(Locale.ROOT) }
    SongSort.TITLE_DESC -> songs.sortedByDescending { it.title.lowercase(Locale.ROOT) }
    SongSort.DATE_ADDED_ASC -> songs.withIndex()
        .sortedWith(compareBy<IndexedValue<Song>> { it.value.localDateAddedSeconds ?: Long.MIN_VALUE }.thenBy { it.index })
        .map(IndexedValue<Song>::value)
    SongSort.DATE_ADDED_DESC -> songs.withIndex()
        .sortedWith(compareByDescending<IndexedValue<Song>> { it.value.localDateAddedSeconds ?: Long.MIN_VALUE }.thenBy { it.index })
        .map(IndexedValue<Song>::value)
    SongSort.DATE_MODIFIED -> songs.sortedWith(
        compareByDescending<Song> { it.localDateModifiedSeconds ?: Long.MIN_VALUE }
            .thenBy { it.title.lowercase(Locale.ROOT) },
    )
    SongSort.RECENTLY_PLAYED -> songs.sortedWith(
        compareByDescending<Song> { LocalPlayStatsStore.getStats(it, playStats).lastPlayedTimestamp }
            .thenBy { it.title.lowercase(Locale.ROOT) },
    )
    SongSort.MOST_PLAYED -> songs.sortedWith(
        compareByDescending<Song> { LocalPlayStatsStore.getStats(it, playStats).playedCount }
            .thenBy { it.title.lowercase(Locale.ROOT) },
    )
}

/**
 * The filter box above the tab row.
 *
 * Live rather than submit-on-enter: there is no network round trip behind it,
 * only a list already in memory, so narrowing it on every keystroke costs
 * nothing and a submit action would just be a tap this screen doesn't need.
 */
@Composable
private fun LocalViewAndSortControls(
    sortOrder: LocalMusicSort,
    onSortOrderChange: (LocalMusicSort) -> Unit,
    viewType: LibraryViewType,
    onViewTypeToggle: () -> Unit,
    showViewToggle: Boolean = true,
    showSort: Boolean = true,
    modifier: Modifier = Modifier,
) {
    var sortMenuOpen by remember { mutableStateOf(false) }
    val haptics = rememberHaptics()
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (showViewToggle) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .clickable {
                        haptics.play(Haptic.Select)
                        onViewTypeToggle()
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (viewType == LibraryViewType.GRID) BitChordIcons.ListView else BitChordIcons.GridView,
                    contentDescription = stringResource(
                        if (viewType == LibraryViewType.GRID) R.string.switch_to_list_view else R.string.switch_to_grid_view,
                    ),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        if (showSort) {
            Box {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .clickable { sortMenuOpen = true },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.Sort,
                        contentDescription = stringResource(R.string.sort_music),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
                DropdownMenu(
                    expanded = sortMenuOpen,
                    onDismissRequest = { sortMenuOpen = false },
                ) {
                    LocalMusicSort.entries.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option.localizedLabel()) },
                            trailingIcon = if (option == sortOrder) {
                                {
                                    Icon(
                                        Icons.Rounded.Check,
                                        contentDescription = stringResource(R.string.selected),
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            } else {
                                null
                            },
                            onClick = {
                                onSortOrderChange(option)
                                sortMenuOpen = false
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LocalMusicSort.localizedLabel(): String = when (this) {
    LocalMusicSort.TITLE_ASC -> stringResource(R.string.sort_title_ascending)
    LocalMusicSort.TITLE_DESC -> stringResource(R.string.sort_title_descending)
    LocalMusicSort.DATE_ADDED -> stringResource(R.string.sort_date_added)
    LocalMusicSort.DATE_MODIFIED -> stringResource(R.string.sort_date_modified)
    LocalMusicSort.ARTIST_ASC -> "Artist"
    LocalMusicSort.DURATION_DESC -> "Duration"
    LocalMusicSort.RECENTLY_PLAYED -> stringResource(R.string.sort_recently_played)
    LocalMusicSort.MOST_PLAYED -> stringResource(R.string.sort_most_played)
}

@Composable
private fun CollectionSortControl(
    sortOrder: CollectionSort,
    onSortOrderChange: (CollectionSort) -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Box {
        Box(
            modifier = Modifier.size(32.dp).clip(CircleShape).clickable { menuOpen = true },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.AutoMirrored.Rounded.Sort,
                contentDescription = stringResource(R.string.sort_music),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            CollectionSort.entries.forEach { option ->
                DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(
                                when (option) {
                                    CollectionSort.DEFAULT -> R.string.sort_default
                                    CollectionSort.TITLE_ASC -> R.string.sort_title_ascending
                                    CollectionSort.TITLE_DESC -> R.string.sort_title_descending
                                    CollectionSort.RECENTLY_PLAYED -> R.string.sort_recently_played
                                    CollectionSort.DATE_ADDED -> R.string.sort_date_added
                                    CollectionSort.DATE_MODIFIED -> R.string.sort_date_modified
                                    CollectionSort.MOST_PLAYED -> R.string.sort_most_played
                                    CollectionSort.MANUAL -> R.string.sort_manual_order
                                },
                            ),
                        )
                    },
                    trailingIcon = if (option == sortOrder) {
                        {
                            Icon(
                                Icons.Rounded.Check,
                                contentDescription = stringResource(R.string.selected),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    } else null,
                    onClick = {
                        onSortOrderChange(option)
                        menuOpen = false
                    },
                )
            }
        }
    }
}

/** Shared action bar for selected tracks and download selections. */
private data class PendingLocalArtworkWrite(
    val songs: List<Song>,
    val artwork: TagLibWriter.PreparedArtwork,
)

@Composable
private fun DownloadSelectionBar(
    count: Int,
    allSelected: Boolean,
    showDelete: Boolean,
    onEditArtist: (() -> Unit)? = null,
    onEditTags: () -> Unit,
    onChangeArtwork: () -> Unit,
    onShare: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onSelectAll: () -> Unit,
    onDelete: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        val contentColor = MaterialTheme.colorScheme.onSurfaceVariant
        Text(
            text = "$count ${stringResource(R.string.selected)}",
            style = MaterialTheme.typography.labelLarge,
            color = contentColor,
            modifier = Modifier.padding(end = 4.dp),
            maxLines = 1,
        )
        IconButton(onClick = onSelectAll) {
            Icon(
                if (allSelected) Icons.Rounded.CheckCircle else Icons.Rounded.Check,
                contentDescription = stringResource(if (allSelected) R.string.deselect_all else R.string.select_all),
                tint = contentColor,
            )
        }
        IconButton(onClick = onAddToPlaylist, enabled = count > 0) {
            Icon(Icons.Rounded.PlaylistAdd, contentDescription = stringResource(R.string.add_to_playlist), tint = contentColor)
        }
        IconButton(onClick = onEditTags, enabled = count > 0) {
            Icon(
                Icons.Rounded.Edit,
                contentDescription = stringResource(R.string.selection_edit_tags),
                tint = contentColor,
            )
        }
        IconButton(onClick = onChangeArtwork, enabled = count > 0) {
            Icon(
                Icons.Rounded.Image,
                contentDescription = stringResource(R.string.selection_change_artwork),
                tint = contentColor,
            )
        }
        IconButton(onClick = onShare, enabled = count > 0) {
            Icon(
                Icons.Rounded.Share,
                contentDescription = stringResource(R.string.selection_share),
                tint = contentColor,
            )
        }
        if (onEditArtist != null) {
            IconButton(onClick = onEditArtist, enabled = count > 0) {
                Icon(
                    Icons.Rounded.Edit,
                    contentDescription = stringResource(R.string.selection_edit_tags),
                    tint = contentColor,
                )
            }
        }
        if (showDelete) {
            IconButton(onClick = onDelete, enabled = count > 0) {
                Icon(
                    Icons.Rounded.Delete,
                    contentDescription = stringResource(R.string.delete),
                    tint = contentColor,
                )
            }
        }
        IconButton(onClick = onCancel) {
            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cancel), tint = contentColor)
        }
    }
}

@Composable
private fun AlbumSelectionToolbar(
    count: Int,
    allSelected: Boolean,
    contentColor: Color,
    showDelete: Boolean,
    onSelectAll: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onEditTags: () -> Unit,
    onChangeArtwork: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
    onCancel: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = "$count ${stringResource(R.string.selected)}",
            style = MaterialTheme.typography.labelLarge,
            color = contentColor,
            modifier = Modifier.padding(end = 4.dp),
            maxLines = 1,
        )
        IconButton(onClick = onSelectAll) {
            Icon(
                Icons.Rounded.SelectAll,
                contentDescription = stringResource(if (allSelected) R.string.deselect_all else R.string.select_all),
                tint = contentColor,
            )
        }
        IconButton(onClick = onAddToPlaylist, enabled = count > 0) {
            Icon(Icons.Rounded.PlaylistAdd, contentDescription = stringResource(R.string.add_to_playlist), tint = contentColor)
        }
        IconButton(onClick = onEditTags, enabled = count > 0) {
            Icon(Icons.Rounded.Edit, contentDescription = stringResource(R.string.selection_edit_tags), tint = contentColor)
        }
        IconButton(onClick = onChangeArtwork, enabled = count > 0) {
            Icon(Icons.Rounded.Image, contentDescription = stringResource(R.string.selection_change_artwork), tint = contentColor)
        }
        IconButton(onClick = onShare, enabled = count > 0) {
            Icon(Icons.Rounded.Share, contentDescription = stringResource(R.string.selection_share), tint = contentColor)
        }
        if (showDelete) {
            IconButton(onClick = onDelete, enabled = count > 0) {
                Icon(Icons.Rounded.Delete, contentDescription = stringResource(R.string.delete), tint = contentColor)
            }
        }
        IconButton(onClick = onCancel) {
            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cancel), tint = contentColor)
        }
    }
}

@Composable
private fun LocalTab(
    icon: ImageVector,
    selectedIcon: ImageVector = icon,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val haptics = rememberHaptics()
    Tab(
        selected = selected,
        onClick = {
            if (!selected) haptics.play(Haptic.Select)
            onClick()
        },
        selectedContentColor = MaterialTheme.colorScheme.primary,
        unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    ) {
        Row(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(if (selected) selectedIcon else icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

@Composable
private fun SectionHeader(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier.padding(horizontal = PAGE_GUTTER, vertical = 6.dp),
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        actions()
    }
}
