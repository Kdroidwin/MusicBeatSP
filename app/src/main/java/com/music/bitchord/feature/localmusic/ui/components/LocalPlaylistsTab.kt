package com.music.bitchord.feature.localmusic.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.music.bitchord.data.model.ROW_ART_PX
import com.music.bitchord.data.model.artworkAt
import com.music.bitchord.R
import com.music.bitchord.feature.localmusic.domain.model.LocalPlaylist
import com.music.bitchord.data.model.Song
import com.music.bitchord.feature.localmusic.data.LocalPlaylistSongResolver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Tab content rendering user-created local offline playlists.
 */
@Composable
fun LocalPlaylistsTab(
    playlists: List<LocalPlaylist>,
    onPlaylistClick: (LocalPlaylist) -> Unit,
    onPlaylistPlay: (LocalPlaylist) -> Unit,
    onCreatePlaylist: () -> Unit,
    smartPlaylistsEnabled: Boolean = false,
    onCreateSmartPlaylist: () -> Unit = {},
    onEditSmartPlaylist: (LocalPlaylist) -> Unit = {},
    smartPlaylistTrackCounts: Map<String, Int> = emptyMap(),
    onRenamePlaylist: (LocalPlaylist) -> Unit,
    onDeletePlaylist: (LocalPlaylist) -> Unit,
    onChangePlaylistCover: (LocalPlaylist) -> Unit = {},
    onResetPlaylistCover: (LocalPlaylist) -> Unit = {},
    onChangePlaylistLogo: (LocalPlaylist) -> Unit = {},
    onResetPlaylistLogo: (LocalPlaylist) -> Unit = {},
    onMovePlaylist: (LocalPlaylist, Int) -> Unit,
    librarySongs: List<Song> = emptyList(),
    smartPlaylistSongs: Map<String, List<Song>> = emptyMap(),
    contentPadding: PaddingValues,
    quickSearch: (@Composable (Modifier) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val playlistSongArtworkModels = produceState<List<List<Any?>>>(
        initialValue = emptyList(),
        playlists,
        librarySongs,
        smartPlaylistSongs,
    ) {
        value = withContext(Dispatchers.Default) {
            val resolver = LocalPlaylistSongResolver(librarySongs)
            playlists.map { playlist ->
                val resolvedSongs = if (playlist.smartDefinition != null) {
                    smartPlaylistSongs[playlist.id].orEmpty()
                } else {
                    resolver.resolve(playlist)
                }
                resolvedSongs.take(15).mapNotNull { it.artworkAt(ROW_ART_PX) }
            }
        }
    }
    val listState = rememberLazyListState()
    PrefetchVisibleCollectionSongsAhead(
        state = listState,
        models = playlistSongArtworkModels.value,
        headerCount = (if (quickSearch != null) 1 else 0) + 1,
        sizePx = ROW_ART_PX,
    )

    if (playlists.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(contentPadding),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(24.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.size(64.dp),
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "No Playlists Yet",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Create custom offline playlists with your favorite local songs",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(20.dp))
                Button(
                    onClick = onCreatePlaylist,
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Icon(imageVector = Icons.Rounded.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("New Playlist")
                }
                if (smartPlaylistsEnabled) {
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onCreateSmartPlaylist,
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Icon(imageVector = Icons.Rounded.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.create_smart_playlist))
                    }
                }
            }
            quickSearch?.invoke(
                Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
        return
    }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 16.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        quickSearch?.let { search ->
            item {
                search(Modifier.fillMaxWidth().padding(vertical = 4.dp))
            }
        }
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "${playlists.size} ${if (playlists.size == 1) "Playlist" else "Playlists"}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onCreatePlaylist,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "New Playlist",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (smartPlaylistsEnabled) {
                        OutlinedButton(
                            onClick = onCreateSmartPlaylist,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.create_smart_playlist),
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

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
            )
        }
    }
}
