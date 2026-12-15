package com.music.bitchord.feature.bookmark.ui

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.music.bitchord.R
import com.music.bitchord.data.model.Song
import com.music.bitchord.feature.bookmark.data.TrackBookmark
import com.music.bitchord.feature.bookmark.data.TrackBookmarkStore
import com.music.bitchord.playback.PlaybackPosition
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun TrackBookmarksSheet(
    song: Song,
    currentPosition: PlaybackPosition,
    durationMs: Long,
    isCurrentTrack: Boolean,
    onJumpToPosition: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val positionMs = currentPosition.positionMs
    var bookmarks by remember(song.videoId, song.localUri, song.localPath) { mutableStateOf(emptyList<TrackBookmark>()) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    LaunchedEffect(song) {
        bookmarks = withContext(Dispatchers.IO) { TrackBookmarkStore.get(context, song) }
    }

    fun mutate(block: () -> List<TrackBookmark>) {
        scope.launch { bookmarks = withContext(Dispatchers.IO) { block() } }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = null,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.track_bookmarks),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = song.title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = song.artist,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Button(
                onClick = {
                    mutate { TrackBookmarkStore.add(context, song, positionMs) }
                    Toast.makeText(context, R.string.track_bookmark_saved, Toast.LENGTH_SHORT).show()
                },
                enabled = isCurrentTrack && durationMs > 0L && positionMs in 0 until durationMs,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(8.dp))
                Text(stringResource(R.string.track_bookmark_save_at, formatPosition(positionMs)))
            }

            if (bookmarks.isNotEmpty()) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Text(
                    text = stringResource(R.string.track_bookmark_list),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                bookmarks.forEachIndexed { index, bookmark ->
                    BookmarkRow(
                        bookmark = bookmark,
                        first = index == 0,
                        last = index == bookmarks.lastIndex,
                        onJump = { onJumpToPosition(bookmark.positionMs) },
                        onMoveUp = { mutate { TrackBookmarkStore.move(context, song, bookmark.id, -1) } },
                        onMoveDown = { mutate { TrackBookmarkStore.move(context, song, bookmark.id, 1) } },
                        onToggleHidden = {
                            mutate { TrackBookmarkStore.setHidden(context, song, bookmark.id, !bookmark.hidden) }
                        },
                        onDelete = { mutate { TrackBookmarkStore.remove(context, song, bookmark.id) } },
                    )
                    if (index != bookmarks.lastIndex) HorizontalDivider()
                }
            } else {
                Text(
                    text = stringResource(R.string.track_bookmark_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            }
            TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) {
                Text(stringResource(R.string.close))
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun BookmarkRow(
    bookmark: TrackBookmark,
    first: Boolean,
    last: Boolean,
    onJump: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onToggleHidden: () -> Unit,
    onDelete: () -> Unit,
) {
    val tint = if (bookmark.hidden) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
        else MaterialTheme.colorScheme.onSurface
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onJump).padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(formatPosition(bookmark.positionMs), style = MaterialTheme.typography.titleMedium, color = tint)
            if (bookmark.hidden) Text(
                stringResource(R.string.track_bookmark_hidden),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(onClick = onMoveUp, enabled = !first) {
            Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = stringResource(R.string.selection_move_up), tint = tint)
        }
        IconButton(onClick = onMoveDown, enabled = !last) {
            Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = stringResource(R.string.selection_move_down), tint = tint)
        }
        IconButton(onClick = onToggleHidden) {
            Icon(
                if (bookmark.hidden) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                contentDescription = stringResource(if (bookmark.hidden) R.string.track_bookmark_show else R.string.track_bookmark_hide),
                tint = tint,
            )
        }
        IconButton(onClick = onDelete) {
            Icon(Icons.Rounded.DeleteOutline, contentDescription = stringResource(R.string.delete), tint = tint)
        }
    }
}

private fun formatPosition(positionMs: Long): String {
    val seconds = positionMs.coerceAtLeast(0L) / 1000L
    return "%d:%02d".format(seconds / 60L, seconds % 60L)
}
