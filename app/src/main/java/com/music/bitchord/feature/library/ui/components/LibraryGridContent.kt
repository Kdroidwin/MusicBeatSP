package com.music.bitchord.feature.library.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.music.bitchord.data.model.ROW_ART_PX
import com.music.bitchord.data.model.artworkAt
import com.music.bitchord.feature.localmusic.domain.model.LocalPlaylist
import com.music.bitchord.feature.localmusic.data.LocalPlaylistSongResolver
import com.music.bitchord.feature.localmusic.ui.components.PrefetchVisibleCollectionSongsAhead
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.settings.LibraryCategory
import com.music.bitchord.data.settings.GridKind
import com.music.bitchord.ui.components.ScaledGridCells
import com.music.bitchord.ui.components.pinchToResizeGrid
import com.music.bitchord.ui.components.rememberGridColumns
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Grid layout presentation of the Library featuring Favorites and Playlists.
 */
@Composable
fun LibraryGridContent(
    filter: LibraryFilter,
    favoriteSongCount: Int,
    playlists: List<LocalPlaylist>,
    onFavoritesClick: () -> Unit,
    onFavoritesPlay: () -> Unit,
    favoriteCoverUrl: String? = null,
    favoriteLogoUrl: String? = null,
    onFavoriteChangeCover: () -> Unit = {},
    onFavoriteResetCover: () -> Unit = {},
    onFavoriteChangeLogo: () -> Unit = {},
    onFavoriteResetLogo: () -> Unit = {},
    onFavoriteExportM3u: () -> Unit = {},
    onPlaylistClick: (LocalPlaylist) -> Unit,
    onPlaylistPlay: (LocalPlaylist) -> Unit,
    onRenamePlaylist: (LocalPlaylist) -> Unit,
    onEditSmartPlaylist: (LocalPlaylist) -> Unit = {},
    onDeletePlaylist: (LocalPlaylist) -> Unit,
    onChangePlaylistCover: (LocalPlaylist) -> Unit = {},
    onResetPlaylistCover: (LocalPlaylist) -> Unit = {},
    onChangePlaylistLogo: (LocalPlaylist) -> Unit = {},
    onResetPlaylistLogo: (LocalPlaylist) -> Unit = {},
    onMovePlaylist: (LocalPlaylist, Int) -> Unit,
    onCreatePlaylist: () -> Unit,
    librarySongs: List<Song> = emptyList(),
    favoriteSongs: List<Song> = emptyList(),
    smartPlaylistSongs: Map<String, List<Song>> = emptyMap(),
    smartPlaylistTrackCounts: Map<String, Int> = emptyMap(),
    favoriteUsesStar: Boolean = false,
    hidePlaylistPlayButton: Boolean = false,
    frostedOverflowMenu: Boolean = false,
    hazeState: HazeState? = null,
    showCreatePlaylistTapLabel: Boolean = false,
    playlistMenuUsesArtworkColor: Boolean = true,
    visibleCategories: Set<LibraryCategory> = LibraryCategory.entries.toSet(),
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    state: LazyGridState = rememberLazyGridState(),
) {
    val gridColumns = rememberGridColumns(GridKind.LIBRARY)
    val showFavorites = LibraryCategory.FAVORITES in visibleCategories &&
        (filter == LibraryFilter.ALL || filter == LibraryFilter.FAVORITES)
    val showPlaylists = LibraryCategory.PLAYLISTS in visibleCategories &&
        (filter == LibraryFilter.ALL || filter == LibraryFilter.PLAYLISTS)
    val collectionSongArtworkModels = produceState<List<List<Any?>>>(
        initialValue = emptyList(),
        playlists,
        librarySongs,
        favoriteSongs,
        smartPlaylistSongs,
        showFavorites,
        showPlaylists,
    ) {
        value = withContext(Dispatchers.Default) {
            buildList {
                if (showFavorites) {
                    add(favoriteSongs.take(15).mapNotNull { it.artworkAt(ROW_ART_PX) })
                }
                if (showPlaylists) {
                    val resolver = LocalPlaylistSongResolver(librarySongs)
                    playlists.forEach { playlist ->
                        val resolvedSongs = if (playlist.smartDefinition != null) {
                            smartPlaylistSongs[playlist.id].orEmpty()
                        } else {
                            resolver.resolve(playlist)
                        }
                        add(resolvedSongs.take(15).mapNotNull { it.artworkAt(ROW_ART_PX) })
                    }
                }
            }
        }
    }
    PrefetchVisibleCollectionSongsAhead(
        state = state,
        models = collectionSongArtworkModels.value,
        headerCount = 0,
        sizePx = ROW_ART_PX,
    )
    LazyVerticalGrid(
        columns = ScaledGridCells(gridColumns),
        state = state,
        modifier = modifier.fillMaxSize().pinchToResizeGrid(GridKind.LIBRARY, gridColumns),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 80.dp,
        ),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (showFavorites) {
            item(key = "library_favorites") {
                LibraryFavoritesCard(
                    songCount = favoriteSongCount,
                    onClick = onFavoritesClick,
                    onPlay = onFavoritesPlay,
                    useStarIcon = favoriteUsesStar,
                    showPlayButton = !hidePlaylistPlayButton,
                    customCoverUrl = favoriteCoverUrl,
                    customLogoUrl = favoriteLogoUrl,
                    onChangeCover = onFavoriteChangeCover,
                    onResetCover = onFavoriteResetCover,
                    onChangeLogo = onFavoriteChangeLogo,
                    onResetLogo = onFavoriteResetLogo,
                    onExportM3u = onFavoriteExportM3u,
                    frostedOverflowMenu = frostedOverflowMenu,
                    hazeState = hazeState,
                )
            }
        }

        if (showPlaylists) {
            items(playlists, key = { it.id }) { playlist ->
                val index = playlists.indexOfFirst { it.id == playlist.id }
                LibraryPlaylistCard(
                    playlist = playlist,
                    onClick = { onPlaylistClick(playlist) },
                    onPlay = { onPlaylistPlay(playlist) },
                    onRename = { onRenamePlaylist(playlist) },
                    onEditSmartPlaylist = { onEditSmartPlaylist(playlist) },
                    onDelete = { onDeletePlaylist(playlist) },
                    onChangeCover = { onChangePlaylistCover(playlist) },
                    onResetCover = { onResetPlaylistCover(playlist) },
                    onChangeLogo = { onChangePlaylistLogo(playlist) },
                    onResetLogo = { onResetPlaylistLogo(playlist) },
                    canMoveUp = index > 0,
                    canMoveDown = index < playlists.lastIndex,
                    onMoveUp = { onMovePlaylist(playlist, -1) },
                    onMoveDown = { onMovePlaylist(playlist, 1) },
                    librarySongs = librarySongs,
                    resolvedTrackCount = smartPlaylistTrackCounts[playlist.id] ?: playlist.songIds.size,
                    showPlayButton = !hidePlaylistPlayButton,
                    menuUsesArtworkColor = playlistMenuUsesArtworkColor,
                    frostedOverflowMenu = frostedOverflowMenu,
                    hazeState = hazeState,
                )
            }

            item(key = "library_create_playlist") {
                LibraryCreatePlaylistCard(
                    onClick = onCreatePlaylist,
                    showTapToCreateLabel = showCreatePlaylistTapLabel,
                )
            }
        }
    }
}
