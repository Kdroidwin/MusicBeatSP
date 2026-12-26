package com.music.bitchord.feature.library.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.pluralStringResource
import com.music.bitchord.data.model.ROW_ART_PX
import com.music.bitchord.data.model.artworkAt
import com.music.bitchord.R
import com.music.bitchord.feature.localmusic.domain.model.LocalPlaylist
import com.music.bitchord.feature.localmusic.data.LocalPlaylistSongResolver
import com.music.bitchord.feature.localmusic.ui.components.PrefetchVisibleCollectionSongsAhead
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.settings.LibraryCategory
import com.music.bitchord.feature.localmusic.ui.components.LocalPlaylistItem
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * List layout presentation of the Library featuring Favorites and Playlists.
 */
@Composable
fun LibraryListContent(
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
    frostedOverflowMenu: Boolean = false,
    hazeState: HazeState? = null,
    localizeCollectionCount: Boolean = true,
    visibleCategories: Set<LibraryCategory> = LibraryCategory.entries.toSet(),
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    state: LazyListState = rememberLazyListState(),
) {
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
        headerCount = 1,
        sizePx = ROW_ART_PX,
    )

    LazyColumn(
        state = state,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 80.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "library_list_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val totalCount = (if (showFavorites) 1 else 0) + (if (showPlaylists) playlists.size else 0)
                Text(
                    text = pluralStringResource(
                        if (localizeCollectionCount) R.plurals.library_collection_count
                        else R.plurals.library_collection_count_english,
                        totalCount,
                        totalCount,
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (showPlaylists) {
                    OutlinedButton(
                        onClick = onCreatePlaylist,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = stringResource(R.string.new_playlist), style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        if (showFavorites) {
            item(key = "library_list_favorites") {
                LibraryFavoritesItem(
                    songCount = favoriteSongCount,
                    onClick = onFavoritesClick,
                    onPlay = onFavoritesPlay,
                    useStarIcon = favoriteUsesStar,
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
            itemsIndexed(playlists, key = { _, playlist -> playlist.id }) { index, playlist ->
                LocalPlaylistItem(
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
                    frostedOverflowMenu = frostedOverflowMenu,
                    hazeState = hazeState,
                )
            }
        }
    }
}
