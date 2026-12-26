package com.music.bitchord.feature.library.ui

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.MediaStore
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.material3.Text
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Reorder
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Person
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.flow.distinctUntilChanged
import com.music.bitchord.R
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.CARD_ART_PX
import com.music.bitchord.data.model.sortedByAlbumTrackOrder
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.settings.LibraryViewType
import com.music.bitchord.data.settings.LibraryCategory
import com.music.bitchord.data.settings.LibrarySort
import com.music.bitchord.data.settings.FavoriteSongSort
import com.music.bitchord.data.settings.PlaylistRefreshIndicatorStyle
import com.music.bitchord.data.settings.SavedYoutubeCollection
import com.music.bitchord.data.sources.SourceRegistry
import com.music.bitchord.download.Downloads
import com.music.bitchord.ui.theme.ArtworkPalette
import com.music.bitchord.ui.theme.rememberArtworkPalette
import com.music.bitchord.feature.library.ui.components.LibraryFilter
import com.music.bitchord.feature.library.ui.components.LibraryGridContent
import com.music.bitchord.feature.library.ui.components.LibraryHeaderBar
import com.music.bitchord.feature.library.ui.components.LibraryListContent
import com.music.bitchord.feature.localmusic.data.LocalFavoritesStore
import com.music.bitchord.feature.localmusic.data.M3uImportException
import com.music.bitchord.feature.localmusic.data.M3uImportFailure
import com.music.bitchord.feature.localmusic.data.M3uPlaylistImporter
import com.music.bitchord.feature.localmusic.data.PreparedM3uImport
import com.music.bitchord.feature.localmusic.data.LocalPlaylistStore
import com.music.bitchord.feature.localmusic.data.resolvePlaylistSongs
import com.music.bitchord.feature.localmusic.data.resolveSmartPlaylistSongs
import com.music.bitchord.feature.localsongactions.data.LocalPlayStatsStore
import com.music.bitchord.feature.localmusic.domain.model.LocalPlaylist
import com.music.bitchord.feature.library.ui.components.AutoFitPlaylistName
import com.music.bitchord.feature.artistimage.util.ArtistSplitter
import com.music.bitchord.feature.localmusic.ui.components.CreatePlaylistDialog
import com.music.bitchord.feature.localmusic.ui.components.SmartPlaylistEditorDialog
import com.music.bitchord.feature.localsongactions.ui.components.LocalAddToPlaylistSheet
import com.music.bitchord.feature.localsongactions.ui.components.LocalSongDropdownMenu
import com.music.bitchord.feature.localsongactions.ui.LocalSongActionsHelper
import com.music.bitchord.feature.tageditor.data.TagLibWriter
import kotlinx.coroutines.launch
import coil3.compose.AsyncImage
import com.music.bitchord.feature.localmusic.ui.components.DrillDownSongList
import com.music.bitchord.ui.screens.PlaylistPlaybackSettingsDialog
import com.music.bitchord.feature.localmusic.ui.components.rememberPlaylistCoverPicker
import com.music.bitchord.feature.localmusic.ui.components.rememberPlaylistLogoPicker
import com.music.bitchord.feature.localmusic.ui.components.rememberM3uExportAction
import com.music.bitchord.ui.components.FastScroller
import com.music.bitchord.ui.components.SectionIndexer
import com.music.bitchord.ui.MainViewModel
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.abs

private data class PendingBulkArtworkWrite(
    val songs: List<Song>,
    val artwork: TagLibWriter.PreparedArtwork,
)

private const val FAVORITES_VIRTUAL_PLAYLIST_ID = "__musicbeatsp_favorites__"

private fun String.isYoutubeVideoId(): Boolean = length == 11 &&
    all { it.isLetterOrDigit() || it == '_' || it == '-' }

private fun isUsableFavoriteArtist(artist: String): Boolean = artist.isNotBlank() &&
    artist.trim().lowercase(Locale.ROOT) !in setOf(
        "unknown artist", "unknown artists", "<unknown>", "曲", "楽曲", "歌曲", "song", "track",
    )

private fun Song.favoriteStoreKey(): String = when {
    videoId.isYoutubeVideoId() -> videoId
    SourceRegistry.parseTrackKey(videoId) != null -> videoId
    else -> localUri ?: videoId
}

private fun favoriteAliasesForSong(
    song: Song,
    favoriteIds: Set<String>,
    downloadRecords: Map<String, String>,
    savedSongs: Map<String, Song>,
): Set<String> = favoriteIds.filterTo(LinkedHashSet()) { id ->
    id == song.favoriteStoreKey() ||
        id == song.videoId ||
        id == song.localUri ||
        savedSongs[id]?.let { saved ->
            saved.videoId == song.videoId ||
                (!song.localUri.isNullOrBlank() && saved.localUri == song.localUri)
        } == true ||
        (!song.localUri.isNullOrBlank() && downloadRecords[id] == song.localUri)
}

private fun Song.isEditableLocalTrack(): Boolean = !videoId.isYoutubeVideoId() &&
    (!localPath.isNullOrBlank() || localUri?.let { it.startsWith("content://") || it.startsWith("file://") } == true)

@Composable
private fun PlaylistSelectionToolbar(
    count: Int,
    allSelected: Boolean,
    contentColor: Color,
    onSelectAll: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onEditTags: () -> Unit,
    onChangeArtwork: () -> Unit,
    onShare: () -> Unit,
    onDeleteFromPlaylist: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onMoveToTop: () -> Unit,
    onMoveToBottom: () -> Unit,
    allowRemove: Boolean = true,
    removeLabelRes: Int = R.string.remove_from_playlist,
    allowReorder: Boolean = true,
    reorderEnabled: Boolean,
    onToggleReorder: () -> Unit,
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
        IconButton(onClick = onAddToPlaylist) {
            Icon(Icons.Rounded.PlaylistAdd, contentDescription = stringResource(R.string.add_to_playlist), tint = contentColor)
        }
        IconButton(onClick = onEditTags) {
            Icon(Icons.Rounded.Edit, contentDescription = stringResource(R.string.selection_edit_tags), tint = contentColor)
        }
        IconButton(onClick = onChangeArtwork) {
            Icon(Icons.Rounded.Image, contentDescription = stringResource(R.string.selection_change_artwork), tint = contentColor)
        }
        IconButton(onClick = onShare) {
            Icon(Icons.Rounded.Share, contentDescription = stringResource(R.string.selection_share), tint = contentColor)
        }
        if (allowRemove) {
            IconButton(onClick = onDeleteFromPlaylist) {
                Icon(
                    Icons.Rounded.DeleteOutline,
                    contentDescription = stringResource(removeLabelRes),
                    tint = contentColor,
                )
            }
        }
        if (allowReorder) {
            IconButton(onClick = onToggleReorder) {
                Icon(
                    Icons.Rounded.Reorder,
                    contentDescription = stringResource(R.string.toggle_playlist_reorder),
                    tint = contentColor,
                )
            }
            IconButton(onClick = onMoveUp) {
                Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = stringResource(R.string.selection_move_up), tint = contentColor)
            }
            IconButton(onClick = onMoveDown) {
                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = stringResource(R.string.selection_move_down), tint = contentColor)
            }
            TextButton(onClick = onMoveToTop) {
                Icon(Icons.Rounded.ArrowUpward, contentDescription = null, tint = contentColor)
                Text(stringResource(R.string.selection_move_to_top), color = contentColor)
            }
            TextButton(onClick = onMoveToBottom) {
                Icon(Icons.Rounded.ArrowDownward, contentDescription = null, tint = contentColor)
                Text(stringResource(R.string.selection_move_to_bottom), color = contentColor)
            }
        }
        IconButton(onClick = onCancel) {
            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cancel), tint = contentColor)
        }
    }
}

/**
 * Modern Library screen unifying user Favorites and Playlists with list/grid toggle.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    songs: List<Song>,
    currentSong: Song?,
    isPlaying: Boolean,
    onSongClick: (List<Song>, Int) -> Unit,
    onSongLongPress: (Song) -> Unit,
    onSongSwipe: (Song) -> Unit,
    onShuffle: (List<Song>) -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    onPlayNext: ((Song) -> Unit)? = null,
    onAddToQueue: ((Song) -> Unit)? = null,
    /** Opens the selected track directly in the tag editor. */
    onOpenSongTagEditor: ((Song) -> Unit)? = null,
    /** Opens the selected track directly in its details sheet. */
    onOpenSongDetails: ((Song) -> Unit)? = null,
    onDeleteSong: ((Song) -> Unit)? = null,
    onSongTagsOrLyricsSaved: ((Song, String?) -> Unit)? = null,
    onSongMetadataUpdated: ((Song) -> Unit)? = null,
    onLocalMusicChanged: (() -> Unit)? = null,
    songDropdownMenu: (@Composable (Song) -> Unit)? = null,
    initialFilterRequest: LibraryFilter? = null,
    onInitialFilterApplied: () -> Unit = {},
    initialPlaylistOpenRequest: String? = null,
    onInitialPlaylistOpenApplied: () -> Unit = {},
    onArtworkPaletteChanged: ((ArtworkPalette?) -> Unit)? = null,
    onCollectionNavigationChanged: ((Boolean, (() -> Unit)?) -> Unit)? = null,
    onRootListScrollChanged: ((Boolean) -> Unit)? = null,
    onRootListScrollOffsetChanged: ((Float) -> Unit)? = null,
    onPlaylistDetailVisibilityChanged: ((Boolean) -> Unit)? = null,
    onOpenYoutubeCollection: (SavedYoutubeCollection) -> Unit = {},
    onOpenReplay: (() -> Unit)? = null,
    onOpenArtistPage: ((String) -> Unit)? = null,
    hazeState: HazeState? = null,
) {
    val context = LocalContext.current.applicationContext
    val mainViewModel: MainViewModel = viewModel()
    val isRefreshingPlaylistMetadata by mainViewModel.isRefreshingLocalMusic.collectAsStateWithLifecycle()
    val pinRootFilters by AppSettings.pinMusicLibraryTopBar.collectAsStateWithLifecycle()
    val refreshPlaylistTagsOnPull by AppSettings.refreshPlaylistTagsOnPull.collectAsStateWithLifecycle()
    val playlistRefreshIndicatorStyle by AppSettings.playlistRefreshIndicatorStyle.collectAsStateWithLifecycle()
    val playlists by LocalPlaylistStore.playlists.collectAsStateWithLifecycle()
    val favoriteIds by LocalFavoritesStore.favoriteIds.collectAsStateWithLifecycle()
    val favoriteOrder by LocalFavoritesStore.favoriteOrder.collectAsStateWithLifecycle()
    val savedFavoriteSongs by LocalFavoritesStore.favoriteSongs.collectAsStateWithLifecycle()
    val smartPlaylistsEnabled by AppSettings.smartPlaylistsEnabled.collectAsStateWithLifecycle()
    val savedYoutubeCollections by AppSettings.savedYoutubeCollections.collectAsStateWithLifecycle()
    val savedDownloadRecords by Downloads.saved.collectAsStateWithLifecycle()
    val youtubeDownloadsSort by AppSettings.youtubeDownloadsSort.collectAsStateWithLifecycle()
    val downloadedSongsViewType by AppSettings.downloadedSongsViewType.collectAsStateWithLifecycle()
    val libraryViewType by AppSettings.libraryPlaylistsViewType.collectAsStateWithLifecycle()
    val songsViewType by AppSettings.librarySongsViewType.collectAsStateWithLifecycle()
    val favoriteUsesStar by AppSettings.favoriteUsesStar.collectAsStateWithLifecycle()
    val favoriteSongSort by AppSettings.libraryFavoriteSongSort.collectAsStateWithLifecycle()
    val localizeCollectionCount by AppSettings.localizeLibraryCollectionCount.collectAsStateWithLifecycle()
    val localizeAllLabel by AppSettings.localizeLibraryAllLabel.collectAsStateWithLifecycle()
    val showPlaylistSongArtwork by AppSettings.showPlaylistSongArtwork.collectAsStateWithLifecycle()
    val showCollectionSongArtwork by AppSettings.showCollectionSongArtwork.collectAsStateWithLifecycle()
    val showPlayHistorySongArtwork by AppSettings.showPlayHistorySongArtwork.collectAsStateWithLifecycle()
    val visibleLibraryCategories by AppSettings.visibleLibraryCategories.collectAsStateWithLifecycle()
    val libraryCategoryOrder by AppSettings.libraryCategoryOrder.collectAsStateWithLifecycle()
    val fullScreenCollectionArtwork by AppSettings.fullScreenCollectionArtwork.collectAsStateWithLifecycle()
    val keepCollectionArtworkAspectRatio by AppSettings.keepCollectionArtworkAspectRatio.collectAsStateWithLifecycle()
    val playlistTrackMenuUsesArtworkColor by AppSettings.playlistTrackMenuUsesArtworkColor.collectAsStateWithLifecycle()
    val playlistTrackMenuSortStyle by AppSettings.playlistTrackMenuSortStyle.collectAsStateWithLifecycle()
    val hideLibraryGridPlaylistPlayButton by AppSettings.hideLibraryGridPlaylistPlayButton.collectAsStateWithLifecycle()
    val hideLibraryNewPlaylistTapLabel by AppSettings.hideLibraryNewPlaylistTapLabel.collectAsStateWithLifecycle()
    val frostedLibraryNewPlaylistMenu by AppSettings.frostedLibraryNewPlaylistMenu.collectAsStateWithLifecycle()
    val frostedLibraryOverflowMenu by AppSettings.frostedLibraryOverflowMenu.collectAsStateWithLifecycle()
    val favoritePlaylistCoverUri by AppSettings.favoritePlaylistCoverUri.collectAsStateWithLifecycle()
    val favoritePlaylistLogoUri by AppSettings.favoritePlaylistLogoUri.collectAsStateWithLifecycle()
    val libraryGridPlaylistMenuUsesArtworkColor by AppSettings.libraryGridPlaylistMenuUsesArtworkColor.collectAsStateWithLifecycle()
    val favoritesLabel = stringResource(R.string.favorites)
    val playStatsRevision by LocalPlayStatsStore.revision.collectAsStateWithLifecycle()
    var smartPlaylistSongs by remember { mutableStateOf<Map<String, List<Song>>>(emptyMap()) }
    val smartPlaylistTrackCounts = remember(smartPlaylistSongs) {
        smartPlaylistSongs.mapValues { (_, matchingSongs) -> matchingSongs.size }
    }
    var recentlyPlayedSongs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var mostPlayedSongs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var downloadedYoutubeSongs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var historyRefresh by remember { mutableStateOf(0) }
    var playStatsSnapshot by remember(context) {
        mutableStateOf<Map<String, com.music.bitchord.feature.localsongactions.domain.model.LocalPlayStats>>(emptyMap())
    }
    LaunchedEffect(context, playStatsRevision, historyRefresh) {
        playStatsSnapshot = withContext(Dispatchers.IO) { LocalPlayStatsStore.snapshot(context) }
    }
    val choosePlaylistCover = rememberPlaylistCoverPicker { playlistId, uri ->
        if (playlistId == FAVORITES_VIRTUAL_PLAYLIST_ID) {
            AppSettings.setFavoritePlaylistCoverUri(uri)
        } else {
            LocalPlaylistStore.setPlaylistCover(playlistId, uri)
        }
    }
    val choosePlaylistLogo = rememberPlaylistLogoPicker { playlistId, uri ->
        if (playlistId == FAVORITES_VIRTUAL_PLAYLIST_ID) {
            AppSettings.setFavoritePlaylistLogoUri(uri)
        } else {
            LocalPlaylistStore.setPlaylistLogo(playlistId, uri)
        }
    }

    LaunchedEffect(savedDownloadRecords) {
        downloadedYoutubeSongs = Downloads.getDownloadedSongs(context)
            .filter { it.videoId.isYoutubeVideoId() }
    }

    val orderedYoutubeDownloads = remember(downloadedYoutubeSongs, youtubeDownloadsSort) {
        when (youtubeDownloadsSort) {
            LibrarySort.DEFAULT -> downloadedYoutubeSongs
            LibrarySort.TITLE_ASC -> downloadedYoutubeSongs.sortedBy { it.title.lowercase(Locale.ROOT) }
            LibrarySort.TITLE_DESC -> downloadedYoutubeSongs.sortedByDescending { it.title.lowercase(Locale.ROOT) }
        }
    }

    LaunchedEffect(playlists, songs, playStatsSnapshot, favoriteIds) {
        smartPlaylistSongs = emptyMap()
        val definitions = playlists.filter { it.smartDefinition != null }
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

    LaunchedEffect(songs, playStatsRevision, historyRefresh) {
        val ranked = withContext(Dispatchers.IO) {
            try {
                val snapshot = LocalPlayStatsStore.snapshot(context)
                val byVideoId = LinkedHashMap<String, Pair<Song, com.music.bitchord.feature.localsongactions.domain.model.LocalPlayStats>>()

                // The local library list is MediaStore-only. A track played
                // from a YouTube Music playlist (especially a music video) is
                // recorded by playback but is not a MediaStore row, so ranking
                // only `songs` made that valid history invisible. Rebuild those
                // rows from the metadata persisted beside each stats alias.
                snapshot.values
                    .asSequence()
                    .filter { it.playedCount > 0 && !it.songVideoId.isNullOrBlank() && !it.songTitle.isNullOrBlank() }
                    .groupBy { it.songVideoId!! }
                    .forEach { (videoId, aliases) ->
                        val latest = aliases.maxByOrNull { it.lastPlayedTimestamp } ?: return@forEach
                        val stats = latest.copy(
                            playedCount = aliases.maxOf { it.playedCount },
                            skippedCount = aliases.maxOf { it.skippedCount },
                            lastPlayedTimestamp = aliases.maxOf { it.lastPlayedTimestamp },
                        )
                        val savedSong = Song(
                            videoId = videoId,
                            title = latest.songTitle.orEmpty(),
                            artist = latest.songArtist.orEmpty(),
                            thumbnailUrl = latest.songThumbnailUrl,
                            durationText = latest.songDurationText,
                            artistId = latest.songArtistId,
                            albumId = latest.songAlbumId,
                            albumName = latest.songAlbumName,
                            isVideo = latest.songIsVideo == true,
                            isVideoOrigin = latest.songIsVideoOrigin ?: (latest.songIsVideo == true),
                        )
                        byVideoId[videoId] = savedSong to stats
                    }

                // Prefer the current MediaStore row when it exists, preserving
                // its local URI, path, tags, and artwork behavior. This also
                // keeps legacy history (which predates saved track metadata)
                // visible exactly as before.
                songs.forEach { song ->
                    val stats = LocalPlayStatsStore.getStats(song, snapshot)
                    if (stats.playedCount > 0) byVideoId[song.videoId] = song to stats
                }
                byVideoId.values.toList()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                // Keep the last successfully computed lists rather than
                // interpreting a transient read failure as an empty history.
                Log.e("LibraryScreen", "Could not load local play history", error)
                null
            }
        } ?: return@LaunchedEffect
        recentlyPlayedSongs = ranked
            .sortedByDescending { it.second.lastPlayedTimestamp }
            .map { it.first }
        mostPlayedSongs = ranked
            .sortedWith(compareByDescending<Pair<Song, com.music.bitchord.feature.localsongactions.domain.model.LocalPlayStats>> { it.second.playedCount }
                .thenByDescending { it.second.lastPlayedTimestamp })
            .map { it.first }
    }

    var selectedFilter by rememberSaveable { mutableStateOf(LibraryFilter.ALL) }
    LaunchedEffect(selectedFilter, visibleLibraryCategories) {
        val category = when (selectedFilter) {
            LibraryFilter.FAVORITES -> LibraryCategory.FAVORITES
            LibraryFilter.PLAYLISTS -> LibraryCategory.PLAYLISTS
            LibraryFilter.YOUTUBE_MUSIC -> LibraryCategory.YOUTUBE_MUSIC
            LibraryFilter.ARTISTS -> LibraryCategory.ARTISTS
            LibraryFilter.YOUTUBE_DOWNLOADS -> LibraryCategory.YOUTUBE_DOWNLOADS
            LibraryFilter.MOST_PLAYED -> LibraryCategory.MOST_PLAYED
            LibraryFilter.RECENTLY_PLAYED -> LibraryCategory.RECENTLY_PLAYED
            LibraryFilter.REPLAY -> LibraryCategory.REPLAY
            LibraryFilter.ALL -> null
        }
        if (category != null && category !in visibleLibraryCategories) selectedFilter = LibraryFilter.ALL
    }
    val selectLibraryFilter: (LibraryFilter) -> Unit = { filter ->
        if (filter == LibraryFilter.REPLAY) {
            onOpenReplay?.invoke()
        } else {
            if (filter == LibraryFilter.RECENTLY_PLAYED || filter == LibraryFilter.MOST_PLAYED) {
                // The library can stay composed while another tab is visible, so
                // take a fresh snapshot on each history visit instead of relying
                // only on the in-process revision flow.
                historyRefresh++
            }
            selectedFilter = filter
        }
    }
    val orderedSwipeFilters = remember(libraryCategoryOrder, visibleLibraryCategories) {
        listOf(LibraryFilter.ALL) + libraryCategoryOrder
            .filter { it in visibleLibraryCategories }
            .map { category ->
                when (category) {
                    LibraryCategory.FAVORITES -> LibraryFilter.FAVORITES
                    LibraryCategory.PLAYLISTS -> LibraryFilter.PLAYLISTS
                    LibraryCategory.YOUTUBE_MUSIC -> LibraryFilter.YOUTUBE_MUSIC
                    LibraryCategory.ARTISTS -> LibraryFilter.ARTISTS
                    LibraryCategory.YOUTUBE_DOWNLOADS -> LibraryFilter.YOUTUBE_DOWNLOADS
                    LibraryCategory.MOST_PLAYED -> LibraryFilter.MOST_PLAYED
                    LibraryCategory.RECENTLY_PLAYED -> LibraryFilter.RECENTLY_PLAYED
                    LibraryCategory.REPLAY -> LibraryFilter.REPLAY
                }
            }
    }
    val librarySwipeThresholdPx = with(LocalDensity.current) { 72.dp.toPx() }
    val collectionListState = rememberLazyListState()
    val collectionGridState = rememberLazyGridState()
    val youtubeCollectionsListState = rememberLazyListState()
    var showCreateDialog by remember { mutableStateOf(false) }
    var preparedM3uImport by remember { mutableStateOf<PreparedM3uImport?>(null) }
    var m3uPlaylistName by remember { mutableStateOf("") }
    var showCreateSmartPlaylistDialog by remember { mutableStateOf(false) }
    var playlistToRename by remember { mutableStateOf<LocalPlaylist?>(null) }
    var smartPlaylistToEdit by remember { mutableStateOf<LocalPlaylist?>(null) }
    var youtubeCollectionToRename by remember { mutableStateOf<SavedYoutubeCollection?>(null) }

    // Drill down navigation inside Library (e.g. for Favorites or specific Playlist)
    var drillDownLabel by remember { mutableStateOf<String?>(null) }
    var drillDownSongs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var drillDownArt by remember { mutableStateOf<String?>(null) }
    var playlistArtworkRefreshTarget by remember { mutableStateOf<String?>(null) }
    var playlistArtworkRefreshSequence by remember { mutableStateOf(0L) }
    var drillDownPlaylistId by remember { mutableStateOf<String?>(null) }
    val drillDownIsSmartPlaylist = remember(playlists, drillDownPlaylistId) {
        playlists.firstOrNull { it.id == drillDownPlaylistId }?.smartDefinition != null
    }
    val drillDownIsFavorites = drillDownPlaylistId == null && drillDownArt == "favorites"
    var playlistReorderEnabled by rememberSaveable { mutableStateOf(false) }
    var playlistSelectionMode by rememberSaveable { mutableStateOf(false) }
    var selectedPlaylistSongIds by rememberSaveable { mutableStateOf(emptySet<String>()) }
    var activePlaylistMenuSong by remember { mutableStateOf<Song?>(null) }
    var showDeleteFromPlaylistDialog by remember { mutableStateOf(false) }
    var showAddSelectedToPlaylist by remember { mutableStateOf(false) }
    var showBulkTagEditor by remember { mutableStateOf(false) }
    var showFavoriteSortDialog by rememberSaveable { mutableStateOf(false) }
    var showPlaylistPlaybackSettings by rememberSaveable { mutableStateOf(false) }
    var bulkTagTargets by remember { mutableStateOf<List<Song>>(emptyList()) }
    var bulkArtist by remember { mutableStateOf("") }
    var bulkAlbumArtist by remember { mutableStateOf("") }
    var bulkAlbum by remember { mutableStateOf("") }
    var bulkGenre by remember { mutableStateOf("") }
    var bulkYear by remember { mutableStateOf("") }
    var bulkComposer by remember { mutableStateOf("") }
    var pendingBulkTagSongs by remember { mutableStateOf<List<Song>?>(null) }
    var bulkArtworkTargetsForPicker by remember { mutableStateOf<List<Song>>(emptyList()) }
    var pendingBulkArtworkWrite by remember { mutableStateOf<PendingBulkArtworkWrite?>(null) }
    val scope = rememberCoroutineScope()

    val m3uImportPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { source ->
        if (source == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                source,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
        scope.launch {
            runCatching { M3uPlaylistImporter.prepare(context, source, songs) }
                .onSuccess { prepared ->
                    if (prepared.tracks.isEmpty()) {
                        Toast.makeText(
                            context,
                            context.getString(R.string.m3u_no_tracks_found, prepared.skippedCount),
                            Toast.LENGTH_LONG,
                        ).show()
                    } else {
                        preparedM3uImport = prepared
                        m3uPlaylistName = prepared.suggestedName
                    }
                }
                .onFailure { error ->
                    val message = if (error is M3uImportException) {
                        context.getString(
                            when (error.reason) {
                                M3uImportFailure.CANNOT_OPEN -> R.string.m3u_cannot_open
                                M3uImportFailure.EMPTY_FILE -> R.string.m3u_empty_file
                                M3uImportFailure.INVALID_FILE -> R.string.m3u_invalid_file
                                M3uImportFailure.NO_ENTRIES -> R.string.m3u_no_entries
                            },
                        )
                    } else {
                        context.getString(
                            R.string.import_failed,
                            error.message ?: context.getString(R.string.unknown_error),
                        )
                    }
                    Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                }
        }
    }

    fun removeFavoriteEntry(song: Song) {
        val aliases = favoriteAliasesForSong(
            song = song,
            favoriteIds = favoriteIds,
            downloadRecords = savedDownloadRecords,
            savedSongs = savedFavoriteSongs,
        )
        if (aliases.isEmpty()) {
            LocalFavoritesStore.removeFavorite(song.favoriteStoreKey())
        } else {
            aliases.forEach(LocalFavoritesStore::removeFavorite)
        }
    }

    suspend fun writeBulkTags(targets: List<Song>) {
        val updatedTracks = withContext(Dispatchers.IO) {
            buildList {
                targets.forEach { song ->
                    runCatching {
                        val current = TagLibWriter.readTags(context, song)
                        val updatedTags = current.copy(
                            artist = bulkArtist.trim().ifBlank { current.artist },
                            albumArtist = bulkAlbumArtist.trim().ifBlank { current.albumArtist },
                            album = bulkAlbum.trim().ifBlank { current.album },
                            genre = bulkGenre.trim().ifBlank { current.genre },
                            year = bulkYear.trim().ifBlank { current.year },
                            composer = bulkComposer.trim().ifBlank { current.composer },
                        )
                        if (TagLibWriter.writeTags(context, song, updatedTags)) add(song to updatedTags)
                    }
                }
            }
        }
        updatedTracks.forEach { (song, updatedTags) ->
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
            if (song.favoriteStoreKey() in favoriteIds) {
                LocalFavoritesStore.addFavorite(song.favoriteStoreKey(), updatedSong)
            }
            onSongMetadataUpdated?.invoke(updatedSong)
            onSongTagsOrLyricsSaved?.invoke(updatedSong, null)
        }
        if (updatedTracks.isNotEmpty()) onLocalMusicChanged?.invoke()
        Toast.makeText(
            context,
            context.getString(R.string.bulk_tag_saved, updatedTracks.size, targets.size),
            Toast.LENGTH_LONG,
        ).show()
        showBulkTagEditor = false
        bulkTagTargets = emptyList()
        bulkArtist = ""
        bulkAlbumArtist = ""
        bulkAlbum = ""
        bulkGenre = ""
        bulkYear = ""
        bulkComposer = ""
    }

    val bulkTagWritePermission = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        val targets = pendingBulkTagSongs.orEmpty()
        pendingBulkTagSongs = null
        if (result.resultCode == Activity.RESULT_OK && targets.isNotEmpty()) {
            scope.launch { writeBulkTags(targets) }
        } else if (targets.isNotEmpty()) {
            Toast.makeText(context, context.getString(R.string.bulk_tag_permission_denied), Toast.LENGTH_LONG).show()
        }
    }

    fun saveBulkTags(targets: List<Song>) {
        val contentUris = targets.mapNotNull { song ->
            TagLibWriter.permissionUriForSong(context, song)
                ?.takeIf { it.authority == MediaStore.AUTHORITY }
        }.distinct()
        val needsApproval = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            contentUris.filter { uri ->
                context.checkUriPermission(
                    uri,
                    Process.myPid(),
                    Process.myUid(),
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                ) != android.content.pm.PackageManager.PERMISSION_GRANTED
            }
        } else emptyList()
        // Keep the API guard next to the API 30 call as well as around the
        // query above. This avoids invoking createWriteRequest on API 26–29.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && needsApproval.isNotEmpty()) {
            val request = runCatching { MediaStore.createWriteRequest(context.contentResolver, needsApproval) }.getOrNull()
            if (request != null) {
                pendingBulkTagSongs = targets
                bulkTagWritePermission.launch(IntentSenderRequest.Builder(request.intentSender).build())
                return
            }
        }
        scope.launch { writeBulkTags(targets) }
    }

    LaunchedEffect(drillDownPlaylistId) {
        playlistSelectionMode = false
        selectedPlaylistSongIds = emptySet()
        activePlaylistMenuSong = null
        showDeleteFromPlaylistDialog = false
    }

    // Keep an already-open playlist backed by the latest MediaStore rows.
    // Tag editing refreshes `songs`; without re-resolving here, the visible
    // playlist and its playback queue retain the pre-edit Song objects.
    LaunchedEffect(songs, playlists, drillDownPlaylistId, playStatsSnapshot, favoriteIds, smartPlaylistSongs) {
        val playlistId = drillDownPlaylistId ?: return@LaunchedEffect
        val playlist = playlists.firstOrNull { it.id == playlistId } ?: return@LaunchedEffect
        val refreshedSongs = if (playlist.smartDefinition != null) {
            smartPlaylistSongs[playlistId] ?: emptyList()
        } else {
            withContext(Dispatchers.Default) { resolvePlaylistSongs(playlist, songs) }
        }
        if (drillDownPlaylistId != playlistId) return@LaunchedEffect
        if (refreshedSongs != drillDownSongs) {
            drillDownSongs = refreshedSongs
            drillDownArt = playlist.customCoverUrl
                ?: playlist.coverUrl
                ?: refreshedSongs.firstNotNullOfOrNull { it.thumbnailUrl }
        }
    }

    LaunchedEffect(initialFilterRequest) {
        val requestedFilter = initialFilterRequest ?: return@LaunchedEffect
        selectedFilter = requestedFilter
        onInitialFilterApplied()
    }

    var handledPlaylistOpenRequest by remember { mutableStateOf<String?>(null) }
    // Resolve an artist-page request into the playlist route during the first
    // composition. The previous effect-only setup briefly rendered the
    // Library root, then animated into the playlist, which looked like a flash
    // while moving from an artist page to one of its device playlists.
    val requestedPlaylist = remember(initialPlaylistOpenRequest, playlists) {
        initialPlaylistOpenRequest?.let { id -> playlists.firstOrNull { it.id == id } }
    }
    val directPlaylistOpen = requestedPlaylist != null &&
        requestedPlaylist.id != handledPlaylistOpenRequest
    val visibleDrillDownPlaylistId = if (directPlaylistOpen) requestedPlaylist?.id else drillDownPlaylistId
    val visibleDrillDownLabel = if (directPlaylistOpen) requestedPlaylist?.name else drillDownLabel
    val visibleDrillDownSongs = remember(
        directPlaylistOpen,
        requestedPlaylist,
        songs,
        smartPlaylistSongs,
        drillDownSongs,
    ) {
        when {
            !directPlaylistOpen -> drillDownSongs
            requestedPlaylist?.smartDefinition != null -> smartPlaylistSongs[requestedPlaylist.id].orEmpty()
            requestedPlaylist != null -> resolvePlaylistSongs(requestedPlaylist, songs)
            else -> drillDownSongs
        }
    }
    val visibleDrillDownArt = if (directPlaylistOpen) {
        requestedPlaylist?.customCoverUrl
            ?: requestedPlaylist?.coverUrl
            ?: visibleDrillDownSongs.firstNotNullOfOrNull { it.thumbnailUrl }
    } else {
        drillDownArt
    }
    val visibleDrillDownIsSmartPlaylist = remember(playlists, visibleDrillDownPlaylistId) {
        playlists.firstOrNull { it.id == visibleDrillDownPlaylistId }?.smartDefinition != null
    }
    val visibleDrillDownPlaylistLogo = remember(playlists, visibleDrillDownPlaylistId) {
        playlists.firstOrNull { it.id == visibleDrillDownPlaylistId }?.customLogoUrl
    }
    val visibleDrillDownIsFavorites = visibleDrillDownPlaylistId == null &&
        !directPlaylistOpen && visibleDrillDownArt == "favorites"
    LaunchedEffect(initialPlaylistOpenRequest, playlists, songs, smartPlaylistSongs) {
        val playlistId = initialPlaylistOpenRequest
        if (playlistId == null) {
            handledPlaylistOpenRequest = null
            return@LaunchedEffect
        }
        if (handledPlaylistOpenRequest == playlistId) return@LaunchedEffect
        val playlist = playlists.firstOrNull { it.id == playlistId } ?: return@LaunchedEffect

        handledPlaylistOpenRequest = playlistId
        playlistReorderEnabled = false
        playlistSelectionMode = false
        selectedPlaylistSongIds = emptySet()
        activePlaylistMenuSong = null
        drillDownPlaylistId = playlist.id
        drillDownLabel = playlist.name
        drillDownSongs = if (playlist.smartDefinition != null) {
            smartPlaylistSongs[playlist.id].orEmpty()
        } else {
            resolvePlaylistSongs(playlist, songs)
        }
        drillDownArt = playlist.customCoverUrl
            ?: playlist.coverUrl
            ?: drillDownSongs.firstNotNullOfOrNull { it.thumbnailUrl }
        onInitialPlaylistOpenApplied()
    }

    val inDrillDown = visibleDrillDownLabel != null
    SideEffect {
        onPlaylistDetailVisibilityChanged?.invoke(visibleDrillDownPlaylistId != null)
    }
    SideEffect {
        if (!inDrillDown || !fullScreenCollectionArtwork) {
            onArtworkPaletteChanged?.invoke(null)
        }
    }
    val inHistoryView = selectedFilter == LibraryFilter.RECENTLY_PLAYED ||
        selectedFilter == LibraryFilter.MOST_PLAYED
    val rootListScrollCallback = rememberUpdatedState(onRootListScrollChanged)
    val rootListScrollOffsetCallback = rememberUpdatedState(onRootListScrollOffsetChanged)
    var rootLibraryContentScrolled by remember { mutableStateOf(false) }
    val reportRootLibraryScroll: (Boolean) -> Unit = { isScrolled ->
        rootLibraryContentScrolled = isScrolled
        rootListScrollCallback.value?.invoke(isScrolled)
    }
    val reportRootLibraryScrollOffset: (Float) -> Unit = { offset ->
        if (!inDrillDown) rootListScrollOffsetCallback.value?.invoke(offset)
    }
    val rootListScrollThresholdPx = 0f
    LaunchedEffect(selectedFilter, libraryViewType, inDrillDown, rootListScrollThresholdPx) {
        // Drilling into a playlist keeps the root collection list mounted and
        // preserves its scroll position. Do not report that hidden list as
        // being at the top: doing so resets the root header/status-bar state,
        // then the restored list position immediately changes it back on exit.
        if (inDrillDown) return@LaunchedEffect
        if (inHistoryView || selectedFilter == LibraryFilter.YOUTUBE_DOWNLOADS) {
            reportRootLibraryScroll(false)
            rootListScrollOffsetCallback.value?.invoke(0f)
            return@LaunchedEffect
        }
        val rootListScrollFlow = when {
            selectedFilter == LibraryFilter.YOUTUBE_MUSIC ||
                (selectedFilter == LibraryFilter.ARTISTS && libraryViewType == LibraryViewType.LIST) -> snapshotFlow {
                youtubeCollectionsListState.firstVisibleItemIndex > 0 ||
                    youtubeCollectionsListState.firstVisibleItemScrollOffset > rootListScrollThresholdPx
            }
            libraryViewType == LibraryViewType.GRID -> snapshotFlow {
                collectionGridState.firstVisibleItemIndex > 0 ||
                    collectionGridState.firstVisibleItemScrollOffset > rootListScrollThresholdPx
            }
            else -> snapshotFlow {
                collectionListState.firstVisibleItemIndex > 0 ||
                    collectionListState.firstVisibleItemScrollOffset > rootListScrollThresholdPx
            }
        }
        rootListScrollFlow.distinctUntilChanged().collect { reportRootLibraryScroll(it) }
    }
    LaunchedEffect(selectedFilter, libraryViewType, inDrillDown, inHistoryView) {
        if (inDrillDown) return@LaunchedEffect
        if (inHistoryView || selectedFilter == LibraryFilter.YOUTUBE_DOWNLOADS) {
            return@LaunchedEffect
        }
        val rootScrollOffsetFlow = when {
            selectedFilter == LibraryFilter.YOUTUBE_MUSIC ||
                (selectedFilter == LibraryFilter.ARTISTS && libraryViewType == LibraryViewType.LIST) -> snapshotFlow {
                if (youtubeCollectionsListState.firstVisibleItemIndex > 0) Float.POSITIVE_INFINITY
                else youtubeCollectionsListState.firstVisibleItemScrollOffset.toFloat()
            }
            libraryViewType == LibraryViewType.GRID -> snapshotFlow {
                if (collectionGridState.firstVisibleItemIndex > 0) Float.POSITIVE_INFINITY
                else collectionGridState.firstVisibleItemScrollOffset.toFloat()
            }
            else -> snapshotFlow {
                if (collectionListState.firstVisibleItemIndex > 0) Float.POSITIVE_INFINITY
                else collectionListState.firstVisibleItemScrollOffset.toFloat()
            }
        }
        rootScrollOffsetFlow.distinctUntilChanged().collect { offset ->
            rootListScrollOffsetCallback.value?.invoke(offset)
        }
    }
    val selectedPlaylistSongs = remember(visibleDrillDownSongs, selectedPlaylistSongIds) {
        visibleDrillDownSongs.filter { (it.localUri ?: it.videoId) in selectedPlaylistSongIds }
    }

    suspend fun applyBulkArtwork(targets: List<Song>, artwork: TagLibWriter.PreparedArtwork) {
        val uniqueTargets = targets.distinctBy { it.localUri ?: it.videoId }
        val updated = withContext(Dispatchers.IO) {
            uniqueTargets.filter { song -> TagLibWriter.writeArtwork(context, song, artwork) }
        }
        if (updated.isNotEmpty()) onLocalMusicChanged?.invoke()
        Toast.makeText(
            context,
            context.getString(R.string.bulk_artwork_saved, updated.size, uniqueTargets.size),
            Toast.LENGTH_LONG,
        ).show()
        selectedPlaylistSongIds = emptySet()
        playlistSelectionMode = false
    }

    val bulkArtworkPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        val pending = pendingBulkArtworkWrite
        pendingBulkArtworkWrite = null
        if (result.resultCode == Activity.RESULT_OK && pending != null) {
            scope.launch { applyBulkArtwork(pending.songs, pending.artwork) }
        } else if (pending != null) {
            Toast.makeText(context, R.string.bulk_artwork_permission_denied, Toast.LENGTH_LONG).show()
        }
    }

    fun writeSelectedArtwork(targets: List<Song>, artwork: TagLibWriter.PreparedArtwork) {
        val mediaStoreUris = targets.mapNotNull { song ->
            TagLibWriter.permissionUriForSong(context, song)
                ?.takeIf { it.scheme == "content" && it.authority == MediaStore.AUTHORITY }
        }.distinct()
        val needsApproval = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            mediaStoreUris.filter { uri ->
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
                pendingBulkArtworkWrite = PendingBulkArtworkWrite(targets, artwork)
                bulkArtworkPermission.launch(IntentSenderRequest.Builder(request.intentSender).build())
                return
            }
        }
        scope.launch { applyBulkArtwork(targets, artwork) }
    }

    val bulkArtworkPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        val targets = bulkArtworkTargetsForPicker
        bulkArtworkTargetsForPicker = emptyList()
        if (uri != null && targets.isNotEmpty()) {
            scope.launch {
                val artwork = TagLibWriter.prepareArtwork(context, uri)
                if (artwork == null) {
                    Toast.makeText(context, R.string.bulk_artwork_invalid, Toast.LENGTH_LONG).show()
                } else {
                    writeSelectedArtwork(targets, artwork)
                }
            }
        }
    }

    fun togglePlaylistSongSelection(song: Song) {
        val key = song.localUri ?: song.videoId
        selectedPlaylistSongIds = if (key in selectedPlaylistSongIds) {
            selectedPlaylistSongIds - key
        } else {
            selectedPlaylistSongIds + key
        }
        if (selectedPlaylistSongIds.isEmpty()) playlistSelectionMode = false
    }
    fun isPlaylistSongSelected(song: Song): Boolean =
        (song.localUri ?: song.videoId) in selectedPlaylistSongIds

    fun persistPlaylistSongOrder(playlistId: String, orderedSongs: List<Song>) {
        val storedIds = LocalPlaylistStore.getPlaylist(playlistId)?.songIds ?: return
        val usedIndices = mutableSetOf<Int>()
        val reorderedResolvedIds = orderedSongs.mapNotNull { song ->
            val storedIndex = storedIds.indices.firstOrNull { index ->
                index !in usedIndices && storedIds[index] in setOf(song.localUri, song.videoId)
            } ?: return@mapNotNull null
            usedIndices += storedIndex
            storedIds[storedIndex]
        }
        if (reorderedResolvedIds.isNotEmpty()) {
            // Keep entries that could not be resolved in their existing slots;
            // reordering playable tracks must never delete inaccessible playlist entries.
            val resolvedSlots = usedIndices.sorted()
            val persistedOrder = storedIds.toMutableList()
            resolvedSlots.forEachIndexed { order, slot ->
                persistedOrder[slot] = reorderedResolvedIds[order]
            }
            if (persistedOrder != storedIds) LocalPlaylistStore.setSongOrder(playlistId, persistedOrder)
        }
    }
    fun persistSelectedOrder(toTop: Boolean) {
        if (drillDownPlaylistId == null && !drillDownIsFavorites) return
        val selected = drillDownSongs.filter(::isPlaylistSongSelected)
        if (selected.isEmpty()) return
        val remaining = drillDownSongs.filterNot(::isPlaylistSongSelected)
        val reordered = if (toTop) selected + remaining else remaining + selected
        if (reordered == drillDownSongs) return
        drillDownSongs = reordered
        drillDownPlaylistId?.let { persistPlaylistSongOrder(it, reordered) } ?: run {
            AppSettings.setLibraryFavoriteSongSort(FavoriteSongSort.DEFAULT)
            LocalFavoritesStore.setFavoriteOrder(reordered.map(Song::favoriteStoreKey))
        }
    }
    fun moveSelectedSongsByOne(direction: Int) {
        if (direction != -1 && direction != 1) return
        if (drillDownPlaylistId == null && !drillDownIsFavorites) return
        if (selectedPlaylistSongIds.isEmpty()) return
        val reordered = drillDownSongs.toMutableList()
        if (direction < 0) {
            for (index in 1..reordered.lastIndex) {
                if (isPlaylistSongSelected(reordered[index]) && !isPlaylistSongSelected(reordered[index - 1])) {
                    val moving = reordered[index]
                    reordered[index] = reordered[index - 1]
                    reordered[index - 1] = moving
                }
            }
        } else {
            for (index in reordered.lastIndex - 1 downTo 0) {
                if (isPlaylistSongSelected(reordered[index]) && !isPlaylistSongSelected(reordered[index + 1])) {
                    val moving = reordered[index]
                    reordered[index] = reordered[index + 1]
                    reordered[index + 1] = moving
                }
            }
        }
        if (reordered == drillDownSongs) return
        drillDownSongs = reordered
        drillDownPlaylistId?.let { persistPlaylistSongOrder(it, reordered) } ?: run {
            AppSettings.setLibraryFavoriteSongSort(FavoriteSongSort.DEFAULT)
            LocalFavoritesStore.setFavoriteOrder(reordered.map(Song::favoriteStoreKey))
        }
    }
    val playlistSongDropdownMenu: @Composable (Song) -> Unit = { song ->
        val songKey = song.localUri ?: song.videoId
        LocalSongDropdownMenu(
            expanded = activePlaylistMenuSong?.let { it.localUri ?: it.videoId } == songKey,
            onDismissRequest = { activePlaylistMenuSong = null },
            song = song,
            onQueueNext = {
                activePlaylistMenuSong = null
                onPlayNext?.invoke(song) ?: onSongSwipe(song)
            },
            onAddToQueue = {
                activePlaylistMenuSong = null
                onAddToQueue?.invoke(song) ?: onSongSwipe(song)
            },
            onAddToPlaylist = {
                activePlaylistMenuSong = null
                selectedPlaylistSongIds = setOf(songKey)
                showAddSelectedToPlaylist = true
            },
            artworkUrlForPalette = drillDownArt
                ?.takeUnless { it == "favorites" }
                .takeIf { playlistTrackMenuUsesArtworkColor },
            disableArtworkPalette = (drillDownPlaylistId != null || drillDownIsFavorites) && !playlistTrackMenuUsesArtworkColor,
            sortStyle = (drillDownPlaylistId != null || drillDownIsFavorites) && playlistTrackMenuSortStyle,
            hazeState = hazeState,
            removeFromPlaylistLabelRes = if (drillDownIsFavorites) R.string.remove_from_favorites else R.string.remove_from_playlist,
            onRemoveFromPlaylist = if (drillDownIsFavorites || (drillDownPlaylistId != null && !drillDownIsSmartPlaylist)) {
                {
                    activePlaylistMenuSong = null
                    if (drillDownIsFavorites) {
                        removeFavoriteEntry(song)
                    } else {
                        val playlistId = drillDownPlaylistId ?: return@LocalSongDropdownMenu
                        LocalPlaylistStore.removeSongFromPlaylist(playlistId, song)
                    }
                    drillDownSongs = drillDownSongs.filterNot { (it.localUri ?: it.videoId) == songKey }
                    Toast.makeText(
                        context,
                        if (drillDownIsFavorites) R.string.remove_from_favorites else R.string.remove_from_playlist,
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            } else null,
            onGoToAlbum = song.albumName?.takeIf(String::isNotBlank)?.let {
                { album ->
                    activePlaylistMenuSong = null
                    drillDownPlaylistId = null
                    playlistSelectionMode = false
                    selectedPlaylistSongIds = emptySet()
                    drillDownLabel = album
                    drillDownSongs = songs
                        .filter { it.albumName.equals(album, ignoreCase = true) }
                        .sortedByAlbumTrackOrder()
                    drillDownArt = drillDownSongs.firstNotNullOfOrNull { it.thumbnailUrl }
                }
            },
            onGoToArtist = song.artist.takeIf(String::isNotBlank)?.let {
                { artist ->
                    activePlaylistMenuSong = null
                    drillDownPlaylistId = null
                    playlistSelectionMode = false
                    selectedPlaylistSongIds = emptySet()
                    drillDownLabel = artist
                    drillDownSongs = songs.filter { ArtistSplitter.matchesArtist(it.artist, artist) }
                    drillDownArt = null
                }
            },
            onGoToFolder = song.localPath?.takeIf(String::isNotBlank)?.let {
                { folder ->
                    activePlaylistMenuSong = null
                    drillDownPlaylistId = null
                    playlistSelectionMode = false
                    selectedPlaylistSongIds = emptySet()
                    drillDownLabel = folder.substringAfterLast('/')
                    drillDownSongs = songs.filter { (it.localPath ?: "").substringBeforeLast('/') == folder }
                    drillDownArt = null
                }
            },
            onTagEditor = {
                activePlaylistMenuSong = null
                onOpenSongTagEditor?.invoke(song) ?: onSongLongPress(song)
            },
            onShare = {
                activePlaylistMenuSong = null
                LocalSongActionsHelper.shareSong(context, song)
            },
            onDeleteFromDevice = {
                activePlaylistMenuSong = null
                onDeleteSong?.invoke(song)
            },
            onDetails = {
                activePlaylistMenuSong = null
                onOpenSongDetails?.invoke(song) ?: onSongLongPress(song)
            },
        )
    }
    val leaveDrillDown = {
        activePlaylistMenuSong = null
        showDeleteFromPlaylistDialog = false
        drillDownLabel = null
        drillDownSongs = emptyList()
        drillDownArt = null
        drillDownPlaylistId = null
        playlistReorderEnabled = false
        playlistSelectionMode = false
        selectedPlaylistSongIds = emptySet()
    }

    val collectionNavigationCallback = rememberUpdatedState(onCollectionNavigationChanged)
    val currentCollectionBackHandler = rememberUpdatedState(leaveDrillDown)
    val collectionBackHandler = remember { { currentCollectionBackHandler.value() } }
    SideEffect {
        collectionNavigationCallback.value?.invoke(
            inDrillDown,
            collectionBackHandler.takeIf { inDrillDown },
        )
    }
    DisposableEffect(Unit) {
        onDispose {
            collectionNavigationCallback.value?.invoke(false, null)
            onPlaylistDetailVisibilityChanged?.invoke(false)
        }
    }

    BackHandler(enabled = inDrillDown || inHistoryView || selectedFilter in setOf(
        LibraryFilter.YOUTUBE_MUSIC,
        LibraryFilter.ARTISTS,
        LibraryFilter.YOUTUBE_DOWNLOADS,
    )) {
        if (inDrillDown) leaveDrillDown() else selectedFilter = LibraryFilter.ALL
    }

    // Filter favorite songs matching persisted favorite IDs
    val favoriteSongs = remember(
        songs,
        favoriteIds,
        favoriteOrder,
        favoriteSongSort,
        savedFavoriteSongs,
        downloadedYoutubeSongs,
        savedDownloadRecords,
    ) {
        val downloadedFavorites = downloadedYoutubeSongs.mapNotNull { downloaded ->
            val aliases = favoriteAliasesForSong(
                song = downloaded,
                favoriteIds = favoriteIds,
                downloadRecords = savedDownloadRecords,
                savedSongs = savedFavoriteSongs,
            )
            if (aliases.isEmpty()) return@mapNotNull null

            val saved = savedFavoriteSongs[downloaded.videoId]
                ?: aliases.firstNotNullOfOrNull(savedFavoriteSongs::get)
            if (saved == null) downloaded else downloaded.copy(
                title = downloaded.title.takeIf(String::isNotBlank) ?: saved.title,
                artist = downloaded.artist.takeIf(::isUsableFavoriteArtist) ?: saved.artist,
                thumbnailUrl = downloaded.thumbnailUrl?.takeIf(String::isNotBlank)
                    ?: saved.thumbnailUrl,
                albumName = downloaded.albumName?.takeIf(String::isNotBlank) ?: saved.albumName,
                durationText = downloaded.durationText?.takeIf(String::isNotBlank) ?: saved.durationText,
                artistId = downloaded.artistId ?: saved.artistId,
                albumId = downloaded.albumId ?: saved.albumId,
                albumArtist = downloaded.albumArtist ?: saved.albumArtist,
                isVideo = downloaded.isVideo || saved.isVideo,
                isVideoOrigin = downloaded.isVideoOrigin || saved.isVideoOrigin,
            )
        }
        // A valid download URI can survive in the download index even if an
        // older or interrupted metadata write omitted the corresponding row.
        // Favorites intentionally do not persist a YouTube MediaStore URI, so
        // reattach the index URI here to keep the saved track playable and
        // deletable after restart.
        val downloadedFavoriteIds = downloadedFavorites.mapTo(HashSet()) { it.videoId }
        val indexedDownloadFavorites = savedFavoriteSongs
            .filter { (id, _) -> id in favoriteIds && id !in downloadedFavoriteIds }
            .mapNotNull { (id, saved) ->
                savedDownloadRecords[id]?.let { uri ->
                    saved.copy(localUri = uri, localPath = null)
                }
            }
            .filter { it.videoId.isYoutubeVideoId() }
        val recoveredDownloadIds = (downloadedFavorites + indexedDownloadFavorites)
            .mapTo(HashSet()) { it.videoId }
        val downloadedIds = recoveredDownloadIds
        val catalogFavorites = songs.filter { s ->
            val localKey = s.localUri ?: s.videoId
            localKey in favoriteIds || s.videoId in favoriteIds
        }.filterNot { it.videoId in downloadedIds }
        val catalogFavoriteIds = catalogFavorites.flatMap { song ->
            listOfNotNull(song.videoId, song.localUri)
        }.toSet()
        val savedOnlineFavorites = savedFavoriteSongs
            .filterKeys { it in favoriteIds }
            .values
            .filter { song ->
                song.videoId !in catalogFavoriteIds && song.videoId !in downloadedIds &&
                    song.localUri !in catalogFavoriteIds
            }
        val availableFavorites = (downloadedFavorites + indexedDownloadFavorites + catalogFavorites + savedOnlineFavorites)
            .distinctBy { if (it.videoId.isYoutubeVideoId()) it.videoId else it.localUri ?: it.videoId }
        val orderIndex = favoriteOrder.withIndex().associate { (index, id) -> id to index }
        val storedOrder = availableFavorites.sortedBy { song ->
            orderIndex[song.favoriteStoreKey()]
                ?: favoriteAliasesForSong(
                    song = song,
                    favoriteIds = favoriteIds,
                    downloadRecords = savedDownloadRecords,
                    savedSongs = savedFavoriteSongs,
                ).mapNotNull { orderIndex[it] }.minOrNull()
                ?: Int.MAX_VALUE
        }
        when (favoriteSongSort) {
            FavoriteSongSort.DEFAULT -> storedOrder
            FavoriteSongSort.TITLE_ASC -> storedOrder.sortedWith(
                compareBy<Song> { it.title.lowercase(Locale.ROOT) }.thenBy { it.artist.lowercase(Locale.ROOT) },
            )
            FavoriteSongSort.TITLE_DESC -> storedOrder.sortedWith(
                compareByDescending<Song> { it.title.lowercase(Locale.ROOT) }.thenBy { it.artist.lowercase(Locale.ROOT) },
            )
            FavoriteSongSort.ARTIST_ASC -> storedOrder.sortedWith(
                compareBy<Song> { it.artist.lowercase(Locale.ROOT) }.thenBy { it.title.lowercase(Locale.ROOT) },
            )
            FavoriteSongSort.ARTIST_DESC -> storedOrder.sortedWith(
                compareByDescending<Song> { it.artist.lowercase(Locale.ROOT) }.thenBy { it.title.lowercase(Locale.ROOT) },
            )
            FavoriteSongSort.ALBUM_ASC -> storedOrder.sortedWith(
                compareBy<Song> { it.albumName.orEmpty().lowercase(Locale.ROOT) }.thenBy { it.title.lowercase(Locale.ROOT) },
            )
            FavoriteSongSort.ALBUM_DESC -> storedOrder.sortedWith(
                compareByDescending<Song> { it.albumName.orEmpty().lowercase(Locale.ROOT) }.thenBy { it.title.lowercase(Locale.ROOT) },
            )
        }
    }
    val favoritesM3uPlaylist = remember(
        favoritesLabel,
        favoriteSongs,
        favoritePlaylistCoverUri,
        favoritePlaylistLogoUri,
    ) {
        LocalPlaylist(
            id = FAVORITES_VIRTUAL_PLAYLIST_ID,
            name = favoritesLabel,
            songIds = favoriteSongs.map { it.favoriteStoreKey() },
            customCoverUrl = favoritePlaylistCoverUri,
            customLogoUrl = favoritePlaylistLogoUri,
        )
    }
    val exportFavoritesM3u = rememberM3uExportAction(favoritesM3uPlaylist, favoriteSongs)

    // Normalize favorites left under a transient local URI by older versions.
    // The downloaded file index is the durable link between that old key and
    // the YouTube video ID, so migrate only aliases proven to point at this
    // exact downloaded file.
    LaunchedEffect(downloadedYoutubeSongs, favoriteIds, savedDownloadRecords, savedFavoriteSongs) {
        downloadedYoutubeSongs.forEach { downloaded ->
            val aliases = favoriteAliasesForSong(
                song = downloaded,
                favoriteIds = favoriteIds,
                downloadRecords = savedDownloadRecords,
                savedSongs = savedFavoriteSongs,
            ).filterNot { it == downloaded.videoId }
            if (aliases.isNotEmpty()) {
                val saved = aliases.firstNotNullOfOrNull(savedFavoriteSongs::get)
                val normalizedSong = if (saved == null) downloaded else downloaded.copy(
                    artist = downloaded.artist.takeIf(::isUsableFavoriteArtist) ?: saved.artist,
                    thumbnailUrl = downloaded.thumbnailUrl?.takeIf(String::isNotBlank) ?: saved.thumbnailUrl,
                    artistId = downloaded.artistId ?: saved.artistId,
                    albumId = downloaded.albumId ?: saved.albumId,
                    albumName = downloaded.albumName ?: saved.albumName,
                    albumArtist = downloaded.albumArtist ?: saved.albumArtist,
                )
                LocalFavoritesStore.migrateDownloadedFavoriteAliases(aliases, normalizedSong)
            }
        }
    }

    LaunchedEffect(favoriteSongs, drillDownIsFavorites) {
        if (drillDownIsFavorites && drillDownSongs != favoriteSongs) drillDownSongs = favoriteSongs
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(inDrillDown, playlistSelectionMode, selectedFilter, orderedSwipeFilters, librarySwipeThresholdPx) {
                if (!inDrillDown && !playlistSelectionMode) {
                    var horizontalDrag = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { horizontalDrag = 0f },
                        onHorizontalDrag = { change, dragAmount ->
                            horizontalDrag += dragAmount
                            change.consume()
                        },
                        onDragEnd = {
                            if (abs(horizontalDrag) >= librarySwipeThresholdPx) {
                                val currentIndex = orderedSwipeFilters.indexOf(selectedFilter)
                                if (currentIndex >= 0) {
                                    val direction = if (horizontalDrag < 0f) 1 else -1
                                    val nextIndex = (currentIndex + direction).coerceIn(orderedSwipeFilters.indices)
                                    if (nextIndex != currentIndex) selectLibraryFilter(orderedSwipeFilters[nextIndex])
                                }
                            }
                        },
                        onDragCancel = { horizontalDrag = 0f },
                    )
                }
            },
    ) {
        AnimatedContent(
            targetState = if (inDrillDown) "drill:$visibleDrillDownLabel" else when (selectedFilter) {
                LibraryFilter.RECENTLY_PLAYED -> "history:recent"
                LibraryFilter.MOST_PLAYED -> "history:most"
                LibraryFilter.YOUTUBE_MUSIC -> "library:youtube"
                LibraryFilter.ARTISTS -> "library:artists"
                LibraryFilter.YOUTUBE_DOWNLOADS -> "library:youtube_downloads"
                else -> "library_main"
            },
            transitionSpec = {
                val enteringOrLeavingHistory =
                    targetState.startsWith("history:") || initialState.startsWith("history:")
                val enteringArtists = targetState == "library:artists" && initialState != "library:artists"
                val leavingArtists = initialState == "library:artists" && targetState != "library:artists"
                when {
                    directPlaylistOpen -> EnterTransition.None togetherWith ExitTransition.None
                    enteringOrLeavingHistory -> EnterTransition.None togetherWith ExitTransition.None
                    enteringArtists ->
                        (slideInHorizontally { it } + fadeIn()) togetherWith
                            (slideOutHorizontally { -it / 3 } + fadeOut())
                    leavingArtists ->
                        (slideInHorizontally { -it / 3 } + fadeIn()) togetherWith
                            (slideOutHorizontally { it } + fadeOut())
                    targetState.startsWith("drill:") ->
                        (slideInHorizontally { it } + fadeIn()) togetherWith
                            (slideOutHorizontally { -it / 3 } + fadeOut())
                    else -> (slideInHorizontally { -it / 3 } + fadeIn()) togetherWith
                        (slideOutHorizontally { it } + fadeOut())
                }
            },
            label = "library_content_transition",
            modifier = Modifier.fillMaxSize(),
        ) { key ->
            if (key.startsWith("drill:")) {
                val renderDrillDown: @Composable () -> Unit = {
                    DrillDownSongList(
                        label = visibleDrillDownLabel.orEmpty(),
                        artworkUrl = visibleDrillDownArt,
                        songs = visibleDrillDownSongs,
                        isArtist = false,
                        onArtistClick = onOpenArtistPage,
                        // Favorites use the same saved, draggable song ordering as a playlist.
                        isPlaylist = visibleDrillDownPlaylistId != null || visibleDrillDownIsFavorites,
                        playlistLogoUrl = visibleDrillDownPlaylistLogo,
                        prefetchLocalPlaylistAudio = visibleDrillDownPlaylistId != null,
                        showArtworkInList = showPlaylistSongArtwork,
                        showCollectionArtworkInList = visibleDrillDownPlaylistId == null && showCollectionSongArtwork,
                        fullScreenArtwork = fullScreenCollectionArtwork,
                        playlistArtworkRefreshRequested = visibleDrillDownPlaylistId != null &&
                            playlistArtworkRefreshTarget == visibleDrillDownPlaylistId,
                        playlistArtworkRefreshKey = playlistArtworkRefreshSequence,
                        onPlaylistArtworkRefreshComplete = {
                            if (playlistArtworkRefreshTarget == visibleDrillDownPlaylistId) {
                                playlistArtworkRefreshTarget = null
                            }
                        },
                        preserveArtworkAspectRatioInCollections = keepCollectionArtworkAspectRatio,
                        viewType = songsViewType,
                        onViewTypeToggle = {
                            playlistReorderEnabled = false
                            val next = if (songsViewType == LibraryViewType.GRID) LibraryViewType.LIST else LibraryViewType.GRID
                            AppSettings.setLibrarySongsViewType(next)
                        },
                        selectionMode = playlistSelectionMode && (visibleDrillDownPlaylistId != null || visibleDrillDownIsFavorites),
                        onSelectionToggle = ::togglePlaylistSongSelection,
                        selectionToolbar = if (playlistSelectionMode && (visibleDrillDownPlaylistId != null || visibleDrillDownIsFavorites)) {
                            { contentColor ->
                                PlaylistSelectionToolbar(
                                    count = selectedPlaylistSongIds.size,
                                    allSelected = visibleDrillDownSongs.isNotEmpty() && visibleDrillDownSongs.all(::isPlaylistSongSelected),
                                    contentColor = contentColor,
                                    onSelectAll = {
                                        val allSelected = visibleDrillDownSongs.isNotEmpty() && visibleDrillDownSongs.all(::isPlaylistSongSelected)
                                        if (allSelected) {
                                            selectedPlaylistSongIds = emptySet()
                                            playlistSelectionMode = false
                                        } else {
                                            selectedPlaylistSongIds = visibleDrillDownSongs.mapTo(mutableSetOf()) { it.localUri ?: it.videoId }
                                            playlistSelectionMode = true
                                        }
                                    },
                                    onAddToPlaylist = { showAddSelectedToPlaylist = true },
                                    onEditTags = {
                                        val targets = selectedPlaylistSongs.filter(Song::isEditableLocalTrack)
                                        if (targets.isEmpty()) {
                                            Toast.makeText(context, R.string.bulk_tag_requires_local_tracks, Toast.LENGTH_SHORT).show()
                                        } else {
                                            bulkTagTargets = targets
                                            showBulkTagEditor = true
                                        }
                                    },
                                    onChangeArtwork = {
                                        bulkArtworkTargetsForPicker = selectedPlaylistSongs
                                        bulkArtworkPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                        )
                                    },
                                    onShare = { LocalSongActionsHelper.shareSongs(context, selectedPlaylistSongs) },
                                    onDeleteFromPlaylist = { showDeleteFromPlaylistDialog = true },
                                    allowRemove = visibleDrillDownIsFavorites || !visibleDrillDownIsSmartPlaylist,
                                    removeLabelRes = if (visibleDrillDownIsFavorites) R.string.remove_from_favorites else R.string.remove_from_playlist,
                                    allowReorder = visibleDrillDownIsFavorites || !visibleDrillDownIsSmartPlaylist,
                                    onMoveUp = { moveSelectedSongsByOne(-1) },
                                    onMoveDown = { moveSelectedSongsByOne(1) },
                                    onMoveToTop = { persistSelectedOrder(toTop = true) },
                                    onMoveToBottom = { persistSelectedOrder(toTop = false) },
                                    reorderEnabled = playlistReorderEnabled,
                                    onToggleReorder = {
                                        if (playlistReorderEnabled) {
                                            playlistReorderEnabled = false
                                        } else {
                                            if (songsViewType != LibraryViewType.LIST) {
                                                AppSettings.setLibrarySongsViewType(LibraryViewType.LIST)
                                            }
                                            playlistReorderEnabled = true
                                        }
                                    },
                                    onCancel = {
                                        playlistSelectionMode = false
                                        selectedPlaylistSongIds = emptySet()
                                    },
                                )
                            }
                        } else null,
                        selectedIds = selectedPlaylistSongIds,
                        currentSong = currentSong,
                        isPlaying = isPlaying,
                        onSongClick = { list, idx ->
                            val playlistId = visibleDrillDownPlaylistId
                            onSongClick(
                                if (playlistId == null) list else list.map { it.copy(playbackPlaylistId = playlistId) },
                                idx,
                            )
                        },
                        onSongLongPress = { song ->
                            if (visibleDrillDownPlaylistId != null || visibleDrillDownIsFavorites) {
                                val key = song.localUri ?: song.videoId
                                if (!playlistSelectionMode) {
                                    playlistReorderEnabled = false
                                    playlistSelectionMode = true
                                    selectedPlaylistSongIds = setOf(key)
                                } else {
                                    togglePlaylistSongSelection(song)
                                }
                            } else {
                                onSongLongPress(song)
                            }
                        },
                        // Selection changes the row tap and long-press behavior,
                        // but the trailing details/actions button stays available.
                        onSongMore = if (visibleDrillDownPlaylistId != null || visibleDrillDownIsFavorites) {
                            { song -> activePlaylistMenuSong = song }
                        } else onSongLongPress,
                        onSongSwipe = onSongSwipe,
                        onShuffle = { list ->
                            val playlistId = visibleDrillDownPlaylistId
                            onShuffle(if (playlistId == null) list else list.map { it.copy(playbackPlaylistId = playlistId) })
                        },
                        onMore = if (visibleDrillDownIsFavorites) ({ showFavoriteSortDialog = true }) else null,
                        onPlaylistPlaybackSettings = if (visibleDrillDownPlaylistId != null) {
                            { showPlaylistPlaybackSettings = true }
                        } else null,
                        reorderEnabled = playlistReorderEnabled && (visibleDrillDownIsFavorites || (visibleDrillDownPlaylistId != null && !visibleDrillDownIsSmartPlaylist)),
                        onReorderToggle = if (visibleDrillDownIsFavorites || (visibleDrillDownPlaylistId != null && !visibleDrillDownIsSmartPlaylist)) {
                            {
                                if (playlistReorderEnabled) {
                                    playlistReorderEnabled = false
                                } else {
                                    if (songsViewType != LibraryViewType.LIST) {
                                        AppSettings.setLibrarySongsViewType(LibraryViewType.LIST)
                                    }
                                    playlistReorderEnabled = true
                                }
                            }
                        } else null,
                        onReorderComplete = { reorderedSongs ->
                            val playlistId = drillDownPlaylistId
                            if (playlistId != null && !drillDownIsSmartPlaylist) {
                                drillDownSongs = reorderedSongs
                                persistPlaylistSongOrder(playlistId, reorderedSongs)
                            } else if (drillDownIsFavorites) {
                                drillDownSongs = reorderedSongs
                                AppSettings.setLibraryFavoriteSongSort(FavoriteSongSort.DEFAULT)
                                LocalFavoritesStore.setFavoriteOrder(reorderedSongs.map(Song::favoriteStoreKey))
                            }
                        },
                        onBack = leaveDrillDown,
                        contentPadding = contentPadding,
                        songDropdownMenu = if (visibleDrillDownPlaylistId != null || visibleDrillDownIsFavorites) playlistSongDropdownMenu else songDropdownMenu,
                        onArtworkPaletteChanged = onArtworkPaletteChanged,
                        onRootListScrollChanged = reportRootLibraryScroll,
                        onRootListScrollOffsetChanged = reportRootLibraryScrollOffset,
                    )
                }
                if (refreshPlaylistTagsOnPull && visibleDrillDownPlaylistId != null &&
                    !playlistSelectionMode && !playlistReorderEnabled
                ) {
                    val playlistRefreshState = rememberPullToRefreshState()
                    PullToRefreshBox(
                        isRefreshing = isRefreshingPlaylistMetadata,
                        onRefresh = {
                            if (!isRefreshingPlaylistMetadata) {
                                visibleDrillDownPlaylistId?.let { playlistId ->
                                    playlistArtworkRefreshTarget = playlistId
                                    playlistArtworkRefreshSequence += 1L
                                }
                                mainViewModel.loadLocalMusic(
                                    isPullToRefresh = true,
                                    playlistSongsToRefresh = drillDownSongs,
                                )
                            }
                        },
                        state = playlistRefreshState,
                        modifier = Modifier.fillMaxSize(),
                        indicator = {
                            if (playlistRefreshIndicatorStyle != PlaylistRefreshIndicatorStyle.HIDDEN) {
                                val indicatorColor = when (playlistRefreshIndicatorStyle) {
                                    PlaylistRefreshIndicatorStyle.ORIGINAL -> PullToRefreshDefaults.indicatorColor
                                    PlaylistRefreshIndicatorStyle.SEMI_TRANSPARENT ->
                                        PullToRefreshDefaults.indicatorColor.copy(alpha = 0.45f)
                                    PlaylistRefreshIndicatorStyle.HIDDEN -> Color.Transparent
                                }
                                PullToRefreshDefaults.Indicator(
                                    state = playlistRefreshState,
                                    isRefreshing = isRefreshingPlaylistMetadata,
                                    color = indicatorColor,
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        .padding(top = contentPadding.calculateTopPadding()),
                                )
                            }
                        },
                    ) {
                        renderDrillDown()
                    }
                } else {
                    renderDrillDown()
                }
            } else if (key == "library:youtube" || key == "library:artists") {
                val showingSavedArtists = selectedFilter == LibraryFilter.ARTISTS
                val collectionsForFilter = remember(savedYoutubeCollections, showingSavedArtists) {
                    savedYoutubeCollections.filter { (it.type == "ARTIST") == showingSavedArtists }
                }
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = contentPadding.calculateTopPadding()),
                ) {
                    AnimatedVisibility(
                        visible = pinRootFilters || !rootLibraryContentScrolled,
                        enter = expandVertically(
                            animationSpec = androidx.compose.animation.core.tween(180),
                            expandFrom = Alignment.Top,
                        ) + fadeIn(animationSpec = androidx.compose.animation.core.tween(120)),
                        exit = shrinkVertically(
                            animationSpec = androidx.compose.animation.core.tween(180),
                            shrinkTowards = Alignment.Top,
                        ) + fadeOut(animationSpec = androidx.compose.animation.core.tween(120)),
                    ) {
                        LibraryHeaderBar(
                            selectedFilter = selectedFilter,
                            onFilterSelect = selectLibraryFilter,
                            viewType = libraryViewType,
                            onToggleViewType = {
                                val next = if (libraryViewType == LibraryViewType.GRID) LibraryViewType.LIST else LibraryViewType.GRID
                                AppSettings.setLibraryPlaylistsViewType(next)
                            },
                            onCreatePlaylist = { showCreateDialog = true },
                            smartPlaylistsEnabled = smartPlaylistsEnabled,
                            onCreateSmartPlaylist = { showCreateSmartPlaylistDialog = true },
                            localizeAllLabel = localizeAllLabel,
                            visibleCategories = visibleLibraryCategories,
                            categoryOrder = libraryCategoryOrder,
                        )
                    }
                    if (collectionsForFilter.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                text = stringResource(
                                    if (showingSavedArtists) R.string.saved_artists_empty
                                    else R.string.youtube_music_library_empty,
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else if (showingSavedArtists && libraryViewType == LibraryViewType.GRID) {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 144.dp),
                            state = collectionGridState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 8.dp,
                                bottom = contentPadding.calculateBottomPadding() + 80.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            gridItems(collectionsForFilter, key = { it.browseId }) { collection ->
                                SavedArtistGridCard(
                                    collection = collection,
                                    onOpen = { onOpenYoutubeCollection(collection) },
                                    onRename = { youtubeCollectionToRename = collection },
                                    onRemove = { AppSettings.removeSavedYoutubeCollection(collection.browseId) },
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            state = youtubeCollectionsListState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 8.dp,
                                bottom = contentPadding.calculateBottomPadding() + 80.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(collectionsForFilter, key = { it.browseId }) { collection ->
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { onOpenYoutubeCollection(collection) },
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.32f),
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                    shape = RoundedCornerShape(14.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        if (!collection.thumbnailUrl.isNullOrBlank()) {
                                            AsyncImage(
                                                model = collection.thumbnailUrl,
                                                contentDescription = null,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.size(52.dp).clip(RoundedCornerShape(10.dp)),
                                            )
                                        } else {
                                            Icon(
                                                imageVector = if (collection.type == "ARTIST") Icons.Rounded.Person else Icons.Rounded.Album,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(52.dp).padding(12.dp),
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                            if (collection.type == "PLAYLIST") {
                                                AutoFitPlaylistName(
                                                    name = collection.title,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                )
                                            } else {
                                                Text(
                                                    text = collection.title,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                                )
                                            }
                                            Text(
                                                text = collection.subtitle.ifBlank {
                                                    stringResource(
                                                        when (collection.type) {
                                                            "PLAYLIST" -> R.string.playlist
                                                            "ARTIST" -> R.string.artist
                                                            "ALBUM" -> R.string.album
                                                            else -> R.string.album
                                                        },
                                                    )
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                            )
                                        }
                                        IconButton(onClick = { youtubeCollectionToRename = collection }) {
                                            Icon(
                                                imageVector = Icons.Rounded.Edit,
                                                contentDescription = stringResource(R.string.rename_playlist),
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        IconButton(onClick = { AppSettings.removeSavedYoutubeCollection(collection.browseId) }) {
                                            Icon(
                                                imageVector = androidx.compose.material.icons.Icons.Rounded.Close,
                                                contentDescription = stringResource(R.string.remove_saved_youtube_collection),
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (key == "library:youtube_downloads") {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = contentPadding.calculateTopPadding()),
                ) {
                    AnimatedVisibility(
                        visible = pinRootFilters || !rootLibraryContentScrolled,
                        enter = expandVertically(
                            animationSpec = androidx.compose.animation.core.tween(180),
                            expandFrom = Alignment.Top,
                        ) + fadeIn(animationSpec = androidx.compose.animation.core.tween(120)),
                        exit = shrinkVertically(
                            animationSpec = androidx.compose.animation.core.tween(180),
                            shrinkTowards = Alignment.Top,
                        ) + fadeOut(animationSpec = androidx.compose.animation.core.tween(120)),
                    ) {
                        LibraryHeaderBar(
                            selectedFilter = selectedFilter,
                            onFilterSelect = selectLibraryFilter,
                            viewType = downloadedSongsViewType,
                            onToggleViewType = {
                                val next = if (downloadedSongsViewType == LibraryViewType.GRID) LibraryViewType.LIST else LibraryViewType.GRID
                                AppSettings.setDownloadedSongsViewType(next)
                            },
                            onCreatePlaylist = { showCreateDialog = true },
                            smartPlaylistsEnabled = smartPlaylistsEnabled,
                            onCreateSmartPlaylist = { showCreateSmartPlaylistDialog = true },
                            localizeAllLabel = localizeAllLabel,
                            visibleCategories = visibleLibraryCategories,
                            categoryOrder = libraryCategoryOrder,
                            youtubeDownloadsSort = youtubeDownloadsSort,
                            onYoutubeDownloadsSort = AppSettings::setYoutubeDownloadsSort,
                        )
                    }
                    if (orderedYoutubeDownloads.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                text = stringResource(R.string.youtube_downloads_empty),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        DrillDownSongList(
                            label = stringResource(R.string.library_youtube_downloads),
                            artworkUrl = null,
                            songs = orderedYoutubeDownloads,
                            fullScreenArtwork = false,
                            isCollectionDetail = false,
                            viewType = downloadedSongsViewType,
                            onViewTypeToggle = {
                                val next = if (downloadedSongsViewType == LibraryViewType.GRID) LibraryViewType.LIST else LibraryViewType.GRID
                                AppSettings.setDownloadedSongsViewType(next)
                            },
                            currentSong = currentSong,
                            isPlaying = isPlaying,
                            onSongClick = onSongClick,
                            onSongLongPress = onSongLongPress,
                            onSongMore = onSongLongPress,
                            onSongSwipe = onSongSwipe,
                            onShuffle = onShuffle,
                            showArtworkInList = true,
                            showCollectionArtworkInList = true,
                            onBack = { selectedFilter = LibraryFilter.ALL },
                            contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding()),
                            songDropdownMenu = songDropdownMenu,
                            onRootListScrollChanged = reportRootLibraryScroll,
                            onRootListScrollOffsetChanged = reportRootLibraryScrollOffset,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            } else if (key.startsWith("history:")) {
                val isRecent = key == "history:recent"
                val historySongs = if (isRecent) recentlyPlayedSongs else mostPlayedSongs
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = contentPadding.calculateTopPadding()),
                ) {
                    AnimatedVisibility(
                        visible = pinRootFilters || !rootLibraryContentScrolled,
                        enter = expandVertically(
                            animationSpec = androidx.compose.animation.core.tween(180),
                            expandFrom = Alignment.Top,
                        ) + fadeIn(animationSpec = androidx.compose.animation.core.tween(120)),
                        exit = shrinkVertically(
                            animationSpec = androidx.compose.animation.core.tween(180),
                            shrinkTowards = Alignment.Top,
                        ) + fadeOut(animationSpec = androidx.compose.animation.core.tween(120)),
                    ) {
                        LibraryHeaderBar(
                            selectedFilter = selectedFilter,
                            onFilterSelect = selectLibraryFilter,
                            viewType = libraryViewType,
                            onToggleViewType = {
                                val next = if (libraryViewType == LibraryViewType.GRID) LibraryViewType.LIST else LibraryViewType.GRID
                                AppSettings.setLibraryPlaylistsViewType(next)
                            },
                            onCreatePlaylist = { showCreateDialog = true },
                            smartPlaylistsEnabled = smartPlaylistsEnabled,
                            onCreateSmartPlaylist = { showCreateSmartPlaylistDialog = true },
                            localizeAllLabel = localizeAllLabel,
                            visibleCategories = visibleLibraryCategories,
                            categoryOrder = libraryCategoryOrder,
                        )
                    }
                    if (historySongs.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) {
                            Text(
                                text = stringResource(R.string.no_play_history),
                                color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        DrillDownSongList(
                            label = stringResource(if (isRecent) R.string.recently_played else R.string.most_played),
                            artworkUrl = null,
                            songs = historySongs,
                            fullScreenArtwork = false,
                            isCollectionDetail = false,
                            showHistoryArtworkCollage = true,
                            viewType = songsViewType,
                            onViewTypeToggle = {
                                val next = if (songsViewType == LibraryViewType.GRID) LibraryViewType.LIST else LibraryViewType.GRID
                                AppSettings.setLibrarySongsViewType(next)
                            },
                            currentSong = currentSong,
                            isPlaying = isPlaying,
                            onSongClick = onSongClick,
                            onSongLongPress = onSongLongPress,
                            onSongMore = onSongLongPress,
                            onSongSwipe = onSongSwipe,
                            onShuffle = onShuffle,
                            showArtworkInList = showPlayHistorySongArtwork,
                            onBack = { selectedFilter = LibraryFilter.ALL },
                            contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding()),
                            songDropdownMenu = songDropdownMenu,
                            onRootListScrollChanged = reportRootLibraryScroll,
                            onRootListScrollOffsetChanged = reportRootLibraryScrollOffset,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = contentPadding.calculateTopPadding()),
                ) {
                    AnimatedVisibility(
                        visible = pinRootFilters || !rootLibraryContentScrolled,
                        enter = expandVertically(
                            animationSpec = androidx.compose.animation.core.tween(180),
                            expandFrom = Alignment.Top,
                        ) + fadeIn(animationSpec = androidx.compose.animation.core.tween(120)),
                        exit = shrinkVertically(
                            animationSpec = androidx.compose.animation.core.tween(180),
                            shrinkTowards = Alignment.Top,
                        ) + fadeOut(animationSpec = androidx.compose.animation.core.tween(120)),
                    ) {
                        LibraryHeaderBar(
                            selectedFilter = selectedFilter,
                            onFilterSelect = selectLibraryFilter,
                            viewType = libraryViewType,
                            onToggleViewType = {
                                val next = if (libraryViewType == LibraryViewType.GRID) LibraryViewType.LIST else LibraryViewType.GRID
                                AppSettings.setLibraryPlaylistsViewType(next)
                            },
                            onCreatePlaylist = { showCreateDialog = true },
                            smartPlaylistsEnabled = smartPlaylistsEnabled,
                            onCreateSmartPlaylist = { showCreateSmartPlaylistDialog = true },
                            localizeAllLabel = localizeAllLabel,
                            visibleCategories = visibleLibraryCategories,
                            categoryOrder = libraryCategoryOrder,
                        )
                    }

                    val onFavoritesClick = {
                        drillDownPlaylistId = null
                        playlistReorderEnabled = false
                        playlistSelectionMode = false
                        selectedPlaylistSongIds = emptySet()
                        activePlaylistMenuSong = null
                        drillDownLabel = favoritesLabel
                        drillDownSongs = favoriteSongs
                        drillDownArt = "favorites"
                    }

                    val onFavoritesPlay = {
                        if (favoriteSongs.isNotEmpty()) {
                            onSongClick(favoriteSongs, 0)
                        }
                    }

                    val onPlaylistClick: (LocalPlaylist) -> Unit = { playlist ->
                        drillDownPlaylistId = playlist.id
                        playlistReorderEnabled = false
                        drillDownLabel = playlist.name
                        val pSongs = if (playlist.smartDefinition != null) {
                            smartPlaylistSongs[playlist.id].orEmpty()
                        } else {
                            resolvePlaylistSongs(playlist, songs)
                        }
                        drillDownSongs = pSongs
                        drillDownArt = playlist.customCoverUrl ?: playlist.coverUrl ?: pSongs.firstNotNullOfOrNull { it.thumbnailUrl }
                    }

                    val onPlaylistPlay: (LocalPlaylist) -> Unit = { playlist ->
                        if (playlist.smartDefinition != null) {
                            scope.launch {
                                val pSongs = withContext(Dispatchers.Default) {
                                    resolvePlaylistSongs(playlist, songs, playStatsSnapshot, favoriteIds)
                                }
                                if (pSongs.isNotEmpty()) {
                                    onSongClick(pSongs.map { it.copy(playbackPlaylistId = playlist.id) }, 0)
                                }
                            }
                        } else {
                            val pSongs = resolvePlaylistSongs(playlist, songs)
                            if (pSongs.isNotEmpty()) {
                                onSongClick(pSongs.map { it.copy(playbackPlaylistId = playlist.id) }, 0)
                            }
                        }
                    }

                    if (libraryViewType == LibraryViewType.GRID) {
                        LibraryGridContent(
                            filter = selectedFilter,
                            favoriteSongCount = favoriteSongs.size,
                            playlists = playlists,
                            onFavoritesClick = onFavoritesClick,
                            onFavoritesPlay = onFavoritesPlay,
                            favoriteCoverUrl = favoritePlaylistCoverUri,
                            favoriteLogoUrl = favoritePlaylistLogoUri,
                            onFavoriteChangeCover = { choosePlaylistCover(FAVORITES_VIRTUAL_PLAYLIST_ID) },
                            onFavoriteResetCover = { AppSettings.setFavoritePlaylistCoverUri(null) },
                            onFavoriteChangeLogo = { choosePlaylistLogo(FAVORITES_VIRTUAL_PLAYLIST_ID) },
                            onFavoriteResetLogo = { AppSettings.setFavoritePlaylistLogoUri(null) },
                            onFavoriteExportM3u = exportFavoritesM3u,
                            onPlaylistClick = onPlaylistClick,
                            onPlaylistPlay = onPlaylistPlay,
                            onRenamePlaylist = { playlistToRename = it },
                            onEditSmartPlaylist = { smartPlaylistToEdit = it },
                            onDeletePlaylist = { LocalPlaylistStore.deletePlaylist(it.id) },
                            onChangePlaylistCover = { choosePlaylistCover(it.id) },
                            onResetPlaylistCover = { LocalPlaylistStore.setPlaylistCover(it.id, null) },
                            onChangePlaylistLogo = { choosePlaylistLogo(it.id) },
                            onResetPlaylistLogo = { LocalPlaylistStore.setPlaylistLogo(it.id, null) },
                            onMovePlaylist = { playlist, offset -> LocalPlaylistStore.movePlaylist(playlist.id, offset) },
                            onCreatePlaylist = { showCreateDialog = true },
                            librarySongs = songs,
                            favoriteSongs = favoriteSongs,
                            smartPlaylistSongs = smartPlaylistSongs,
                            smartPlaylistTrackCounts = smartPlaylistTrackCounts,
                            favoriteUsesStar = favoriteUsesStar,
                            hidePlaylistPlayButton = hideLibraryGridPlaylistPlayButton,
                            frostedOverflowMenu = frostedLibraryOverflowMenu,
                            hazeState = hazeState,
                            showCreatePlaylistTapLabel = !hideLibraryNewPlaylistTapLabel,
                            playlistMenuUsesArtworkColor = libraryGridPlaylistMenuUsesArtworkColor,
                            visibleCategories = visibleLibraryCategories,
                            contentPadding = PaddingValues(
                                top = 0.dp,
                                bottom = contentPadding.calculateBottomPadding(),
                            ),
                            state = collectionGridState,
                        )
                    } else {
                        LibraryListContent(
                            filter = selectedFilter,
                            favoriteSongCount = favoriteSongs.size,
                            playlists = playlists,
                            onFavoritesClick = onFavoritesClick,
                            onFavoritesPlay = onFavoritesPlay,
                            favoriteCoverUrl = favoritePlaylistCoverUri,
                            favoriteLogoUrl = favoritePlaylistLogoUri,
                            onFavoriteChangeCover = { choosePlaylistCover(FAVORITES_VIRTUAL_PLAYLIST_ID) },
                            onFavoriteResetCover = { AppSettings.setFavoritePlaylistCoverUri(null) },
                            onFavoriteChangeLogo = { choosePlaylistLogo(FAVORITES_VIRTUAL_PLAYLIST_ID) },
                            onFavoriteResetLogo = { AppSettings.setFavoritePlaylistLogoUri(null) },
                            onFavoriteExportM3u = exportFavoritesM3u,
                            onPlaylistClick = onPlaylistClick,
                            onPlaylistPlay = onPlaylistPlay,
                            onRenamePlaylist = { playlistToRename = it },
                            onEditSmartPlaylist = { smartPlaylistToEdit = it },
                            onDeletePlaylist = { LocalPlaylistStore.deletePlaylist(it.id) },
                            onChangePlaylistCover = { choosePlaylistCover(it.id) },
                            onResetPlaylistCover = { LocalPlaylistStore.setPlaylistCover(it.id, null) },
                            onChangePlaylistLogo = { choosePlaylistLogo(it.id) },
                            onResetPlaylistLogo = { LocalPlaylistStore.setPlaylistLogo(it.id, null) },
                            onMovePlaylist = { playlist, offset -> LocalPlaylistStore.movePlaylist(playlist.id, offset) },
                            onCreatePlaylist = { showCreateDialog = true },
                            librarySongs = songs,
                            favoriteSongs = favoriteSongs,
                            smartPlaylistSongs = smartPlaylistSongs,
                            smartPlaylistTrackCounts = smartPlaylistTrackCounts,
                            favoriteUsesStar = favoriteUsesStar,
                            frostedOverflowMenu = frostedLibraryOverflowMenu,
                            hazeState = hazeState,
                            localizeCollectionCount = localizeCollectionCount,
                            visibleCategories = visibleLibraryCategories,
                            contentPadding = PaddingValues(
                                top = 0.dp,
                                bottom = contentPadding.calculateBottomPadding(),
                            ),
                            state = collectionListState,
                        )
                    }
                }
            }
        }
        val showFavoriteCollection = LibraryCategory.FAVORITES in visibleLibraryCategories &&
            (selectedFilter == LibraryFilter.ALL || selectedFilter == LibraryFilter.FAVORITES)
        val showPlaylistCollections = LibraryCategory.PLAYLISTS in visibleLibraryCategories &&
            (selectedFilter == LibraryFilter.ALL || selectedFilter == LibraryFilter.PLAYLISTS)
        val favoriteLabel = stringResource(R.string.favorites)
        val createPlaylistLabel = stringResource(R.string.new_playlist)
        val listCollectionLabels = buildList {
            if (showFavoriteCollection) add(favoriteLabel)
            if (showPlaylistCollections) addAll(playlists.map { it.name })
        }
        val gridCollectionLabels = buildList {
            addAll(listCollectionLabels)
            if (showPlaylistCollections) add(createPlaylistLabel)
        }
        if (!inDrillDown && !inHistoryView && listCollectionLabels.isNotEmpty()) {
            if (libraryViewType == LibraryViewType.GRID) {
                FastScroller(
                    gridState = collectionGridState,
                    itemCount = gridCollectionLabels.size,
                    sectionNameForIndex = { index ->
                        SectionIndexer.getSectionName(gridCollectionLabels.getOrNull(index))
                    },
                    modifier = Modifier
                        .align(Alignment.CenterEnd),
                    contentPadding = PaddingValues(
                        top = contentPadding.calculateTopPadding() + 8.dp,
                        bottom = contentPadding.calculateBottomPadding() + 80.dp,
                    ),
                )
            } else {
                FastScroller(
                    listState = collectionListState,
                    itemCount = listCollectionLabels.size,
                    headerCount = 1,
                    sectionNameForIndex = { index ->
                        SectionIndexer.getSectionName(listCollectionLabels.getOrNull(index))
                    },
                    modifier = Modifier
                        .align(Alignment.CenterEnd),
                    contentPadding = PaddingValues(
                        top = contentPadding.calculateTopPadding() + 8.dp,
                        bottom = contentPadding.calculateBottomPadding() + 80.dp,
                    ),
                )
            }
        }
    }

    if (showCreateDialog) {
        CreatePlaylistDialog(
            frosted = frostedLibraryNewPlaylistMenu,
            hazeState = hazeState,
            onImportM3u = {
                showCreateDialog = false
                m3uImportPicker.launch(
                    arrayOf(
                        "audio/x-mpegurl",
                        "application/vnd.apple.mpegurl",
                        "audio/mpegurl",
                        "application/x-mpegurl",
                        "text/plain",
                        "*/*",
                    ),
                )
            },
            onConfirm = { name ->
                LocalPlaylistStore.createPlaylist(name)
                showCreateDialog = false
            },
            onDismiss = { showCreateDialog = false },
        )
    }

    preparedM3uImport?.let { prepared ->
        AlertDialog(
            onDismissRequest = { preparedM3uImport = null },
            title = { Text(stringResource(R.string.import_m3u_playlist)) },
            text = {
                Column {
                    Text(stringResource(R.string.m3u_import_ready, prepared.tracks.size, prepared.skippedCount))
                    androidx.compose.foundation.layout.Spacer(Modifier.size(12.dp))
                    OutlinedTextField(
                        value = m3uPlaylistName,
                        onValueChange = { m3uPlaylistName = it },
                        label = { Text(stringResource(R.string.m3u_playlist_name)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = m3uPlaylistName.isNotBlank(),
                    onClick = {
                        val playlist = LocalPlaylistStore.createPlaylist(
                            name = m3uPlaylistName,
                            songIds = prepared.tracks.map { it.id },
                            songMetadata = prepared.metadata,
                            coverUrl = prepared.artworkUrl,
                        )
                        preparedM3uImport = null
                        Toast.makeText(
                            context,
                            context.getString(
                                R.string.m3u_import_summary,
                                playlist.songIds.size,
                                prepared.skippedCount,
                            ),
                            Toast.LENGTH_LONG,
                        ).show()
                    },
                ) {
                    Text(stringResource(R.string.import_m3u_playlist))
                }
            },
            dismissButton = {
                TextButton(onClick = { preparedM3uImport = null }) {
                    Text(stringResource(R.string.cancel))
                }
            },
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

    if (showPlaylistPlaybackSettings) {
        playlists.firstOrNull { it.id == drillDownPlaylistId }?.let { playlist ->
            PlaylistPlaybackSettingsDialog(
                playlist = playlist,
                hazeState = hazeState,
                onDismiss = { showPlaylistPlaybackSettings = false },
            )
        }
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

    playlistToRename?.let { target ->
        CreatePlaylistDialog(
            initialName = target.name,
            title = stringResource(R.string.rename_playlist),
            confirmText = stringResource(R.string.save),
            onConfirm = { newName ->
                LocalPlaylistStore.renamePlaylist(target.id, newName)
                playlistToRename = null
            },
            onDismiss = { playlistToRename = null },
        )
    }

    youtubeCollectionToRename?.let { target ->
        CreatePlaylistDialog(
            initialName = target.title,
            title = stringResource(R.string.rename_playlist),
            confirmText = stringResource(R.string.save),
            onConfirm = { newName ->
                AppSettings.renameSavedYoutubeCollection(target.browseId, newName)
                youtubeCollectionToRename = null
            },
            onDismiss = { youtubeCollectionToRename = null },
        )
    }

    if (showAddSelectedToPlaylist && selectedPlaylistSongs.isNotEmpty()) {
        LocalAddToPlaylistSheet(
            songs = selectedPlaylistSongs,
            onDismissRequest = {
                showAddSelectedToPlaylist = false
                playlistSelectionMode = false
                selectedPlaylistSongIds = emptySet()
            },
        )
    }

    if (showFavoriteSortDialog && drillDownIsFavorites) {
        val options = listOf(
            FavoriteSongSort.DEFAULT to R.string.sort_default,
            FavoriteSongSort.TITLE_ASC to R.string.sort_title_ascending,
            FavoriteSongSort.TITLE_DESC to R.string.sort_title_descending,
            FavoriteSongSort.ARTIST_ASC to R.string.sort_artist_ascending,
            FavoriteSongSort.ARTIST_DESC to R.string.sort_artist_descending,
            FavoriteSongSort.ALBUM_ASC to R.string.sort_album_ascending,
            FavoriteSongSort.ALBUM_DESC to R.string.sort_album_descending,
        )
        AlertDialog(
            onDismissRequest = { showFavoriteSortDialog = false },
            title = { Text(stringResource(R.string.favorite_sort_title)) },
            text = {
                Column {
                    options.forEach { (sort, label) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    AppSettings.setLibraryFavoriteSongSort(sort)
                                    showFavoriteSortDialog = false
                                }
                                .padding(horizontal = 12.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                Icons.Rounded.Check,
                                contentDescription = null,
                                tint = if (favoriteSongSort == sort) MaterialTheme.colorScheme.primary else Color.Transparent,
                            )
                            Text(stringResource(label), color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showFavoriteSortDialog = false }) {
                    Text(stringResource(R.string.done))
                }
            },
        )
    }

    if (showDeleteFromPlaylistDialog && (drillDownIsFavorites || (drillDownPlaylistId != null && !drillDownIsSmartPlaylist))) {
        val playlistId = drillDownPlaylistId
        val selectedIds = selectedPlaylistSongIds
        AlertDialog(
            onDismissRequest = { showDeleteFromPlaylistDialog = false },
            title = { Text(stringResource(if (drillDownIsFavorites) R.string.remove_from_favorites else R.string.remove_from_playlist)) },
            text = {
                Text(
                    stringResource(
                        if (drillDownIsFavorites) R.string.remove_favorite_tracks_confirmation
                        else R.string.remove_playlist_tracks_confirmation,
                        selectedIds.size,
                    ),
                )
            },
            confirmButton = {
                TextButton(
                    enabled = selectedIds.isNotEmpty(),
                    onClick = {
                        if (drillDownIsFavorites) {
                            selectedPlaylistSongs.forEach(::removeFavoriteEntry)
                        } else {
                            playlistId?.let { LocalPlaylistStore.removeSongsFromPlaylist(it, selectedPlaylistSongs) }
                        }
                        drillDownSongs = drillDownSongs.filterNot(::isPlaylistSongSelected)
                        selectedPlaylistSongIds = emptySet()
                        playlistSelectionMode = false
                        showDeleteFromPlaylistDialog = false
                        Toast.makeText(
                            context,
                            if (drillDownIsFavorites) R.string.remove_from_favorites else R.string.remove_from_playlist,
                            Toast.LENGTH_SHORT,
                        ).show()
                    },
                ) {
                    Text(stringResource(R.string.delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteFromPlaylistDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    if (showBulkTagEditor) {
        val artworkUrl = selectedPlaylistSongs.firstNotNullOfOrNull {
            it.thumbnailUrl?.takeIf(String::isNotBlank)
        } ?: drillDownArt?.takeIf(String::isNotBlank)
        val dialogPalette = if (artworkUrl != null && drillDownPlaylistId != null && playlistTrackMenuUsesArtworkColor) {
            rememberArtworkPalette(artworkUrl, artPx = CARD_ART_PX)
        } else {
            null
        }
        val dialogContentColor = dialogPalette?.onBackground ?: MaterialTheme.colorScheme.onSurface
        val dialogSecondaryColor = dialogPalette?.onBackgroundVariant ?: MaterialTheme.colorScheme.onSurfaceVariant
        val fieldColors = dialogPalette?.let { palette ->
            OutlinedTextFieldDefaults.colors(
                focusedTextColor = palette.onBackground,
                unfocusedTextColor = palette.onBackground,
                focusedContainerColor = palette.background,
                unfocusedContainerColor = palette.background,
                focusedBorderColor = palette.accent,
                unfocusedBorderColor = palette.divider,
                focusedLabelColor = palette.accent,
                unfocusedLabelColor = palette.onBackgroundVariant,
                cursorColor = palette.accent,
            )
        } ?: OutlinedTextFieldDefaults.colors()
        val actionColors = dialogPalette?.let { palette ->
            ButtonDefaults.textButtonColors(contentColor = palette.accent)
        } ?: ButtonDefaults.textButtonColors()
        AlertDialog(
            onDismissRequest = { showBulkTagEditor = false; bulkTagTargets = emptyList() },
            title = { Text(stringResource(R.string.bulk_tag_edit)) },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 440.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.bulk_tag_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = dialogSecondaryColor,
                    )
                    OutlinedTextField(bulkArtist, { bulkArtist = it }, label = { Text(stringResource(R.string.bulk_tag_artist)) }, singleLine = true, colors = fieldColors)
                    OutlinedTextField(bulkAlbumArtist, { bulkAlbumArtist = it }, label = { Text(stringResource(R.string.bulk_tag_album_artist)) }, singleLine = true, colors = fieldColors)
                    OutlinedTextField(bulkAlbum, { bulkAlbum = it }, label = { Text(stringResource(R.string.bulk_tag_album)) }, singleLine = true, colors = fieldColors)
                    OutlinedTextField(bulkGenre, { bulkGenre = it }, label = { Text(stringResource(R.string.bulk_tag_genre)) }, singleLine = true, colors = fieldColors)
                    OutlinedTextField(bulkYear, { bulkYear = it }, label = { Text(stringResource(R.string.bulk_tag_year)) }, singleLine = true, colors = fieldColors)
                    OutlinedTextField(bulkComposer, { bulkComposer = it }, label = { Text(stringResource(R.string.bulk_tag_composer)) }, singleLine = true, colors = fieldColors)
                }
            },
            containerColor = dialogPalette?.background ?: MaterialTheme.colorScheme.surfaceContainerHigh,
            titleContentColor = dialogContentColor,
            textContentColor = dialogContentColor,
            confirmButton = {
                TextButton(
                    colors = actionColors,
                    enabled = listOf(bulkArtist, bulkAlbumArtist, bulkAlbum, bulkGenre, bulkYear, bulkComposer).any { it.isNotBlank() } && bulkTagTargets.isNotEmpty(),
                    onClick = { saveBulkTags(bulkTagTargets) },
                ) {
                    Text(stringResource(R.string.save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showBulkTagEditor = false; bulkTagTargets = emptyList() }, colors = actionColors) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

@Composable
private fun SavedArtistGridCard(
    collection: SavedYoutubeCollection,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onRemove: () -> Unit,
) {
    val onSurface = MaterialTheme.colorScheme.onSurface
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onOpen),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.32f),
        contentColor = onSurface,
        shape = RoundedCornerShape(14.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center,
            ) {
                if (!collection.thumbnailUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = collection.thumbnailUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(56.dp),
                    )
                }
            }
            Text(
                text = collection.title,
                style = MaterialTheme.typography.titleSmall,
                color = onSurface,
                maxLines = 2,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 8.dp),
            )
            Text(
                text = collection.subtitle.ifBlank { stringResource(R.string.artist) },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onRename) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = stringResource(R.string.rename_playlist),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onRemove) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.remove_saved_youtube_collection),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
