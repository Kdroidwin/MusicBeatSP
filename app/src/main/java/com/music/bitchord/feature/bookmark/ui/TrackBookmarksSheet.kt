package com.music.bitchord.feature.bookmark.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.R
import com.music.bitchord.data.model.ROW_ART_PX
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.feature.bookmark.data.TrackBookmark
import com.music.bitchord.feature.bookmark.data.TrackBookmarkStore
import com.music.bitchord.playback.PlaybackPosition
import com.music.bitchord.ui.components.ArtworkBackdrop
import com.music.bitchord.ui.components.PlayerPopupSystemBars
import com.music.bitchord.ui.components.iosMenuColors
import com.music.bitchord.ui.theme.LocalPlayerMenuPalette
import com.music.bitchord.ui.theme.rememberArtworkPalette
import com.music.bitchord.ui.theme.rememberSongArtworkUrl
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun TrackBookmarksSheet(
    song: Song,
    currentPosition: PlaybackPosition,
    isCurrentTrack: Boolean,
    onJumpToPosition: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val playerMenuPalette = LocalPlayerMenuPalette.current
    val artworkUrl = if (playerMenuPalette == null) rememberSongArtworkUrl(song, ROW_ART_PX) else null
    val palette = playerMenuPalette ?: rememberArtworkPalette(
        artworkUrl,
        dark = true,
        artPx = ROW_ART_PX,
    )
    val frostedPlayerDetails by AppSettings.frostedPlayerDetails.collectAsStateWithLifecycle()
    val playerPopupsUseArtworkColor by AppSettings.playerPopupsUseArtworkColor.collectAsStateWithLifecycle()
    val useArtworkBackdrop = playerMenuPalette != null || (frostedPlayerDetails && playerPopupsUseArtworkColor)
    val menuColors = iosMenuColors()
    val foreground = if (useArtworkBackdrop) palette.onBackground else menuColors.label
    val secondary = if (useArtworkBackdrop) palette.onBackgroundVariant else menuColors.secondaryLabel
    val accent = if (useArtworkBackdrop) palette.accent else MaterialTheme.colorScheme.primary
    val divider = if (useArtworkBackdrop) palette.divider else menuColors.separator
    val hidePlayerPopupHandles by AppSettings.hidePlayerPopupHandles.collectAsStateWithLifecycle()
    val positionMs = currentPosition.positionMs
    var bookmarks by remember(song.videoId, song.localUri, song.localPath) { mutableStateOf(emptyList<TrackBookmark>()) }
    var showTitleEditor by remember { mutableStateOf(false) }
    var titleDraft by remember { mutableStateOf("") }
    var titleEditorBookmarkId by remember { mutableStateOf<String?>(null) }
    var titleEditorPositionMs by remember { mutableStateOf(0L) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    LaunchedEffect(song) {
        bookmarks = withContext(Dispatchers.IO) { TrackBookmarkStore.get(context, song) }
    }

    fun mutate(block: () -> List<TrackBookmark>) {
        scope.launch { bookmarks = withContext(Dispatchers.IO) { block() } }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = sheetShape,
        containerColor = if (useArtworkBackdrop) Color.Transparent else menuColors.fill,
        tonalElevation = 0.dp,
        dragHandle = null,
        // Let the sheet's artwork/menu surface draw behind the system nav bar;
        // the content itself keeps its existing navigationBarsPadding below.
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
    ) {
        PlayerPopupSystemBars(active = true)
        Box(Modifier.fillMaxWidth().clip(sheetShape)) {
            if (useArtworkBackdrop) {
                ArtworkBackdrop(
                    palette = palette,
                    imageUrl = artworkUrl,
                    modifier = Modifier.matchParentSize(),
                    washFraction = 0.75f,
                    artPx = ROW_ART_PX,
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (!hidePlayerPopupHandles) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            Modifier
                                .size(width = 48.dp, height = 6.dp)
                                .clip(RoundedCornerShape(50))
                                .background(foreground.copy(alpha = 0.38f)),
                        )
                    }
                }
            Text(
                text = stringResource(R.string.track_bookmarks),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = foreground,
            )
            Text(
                text = song.title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = foreground,
            )
            Text(
                text = song.artist,
                style = MaterialTheme.typography.bodyMedium,
                color = secondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            HorizontalDivider(
                modifier = Modifier.padding(vertical = 4.dp),
                thickness = 0.5.dp,
                color = divider.copy(alpha = 0.5f),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        enabled = isCurrentTrack,
                        onClick = {
                            titleEditorBookmarkId = null
                            titleEditorPositionMs = positionMs
                            titleDraft = ""
                            showTitleEditor = true
                        },
                    )
                    .padding(horizontal = 22.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val actionColor = if (isCurrentTrack) accent else secondary.copy(alpha = 0.55f)
                Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(20.dp), tint = actionColor)
                Spacer(Modifier.size(18.dp))
                Text(
                    stringResource(R.string.track_bookmark_save_at, formatPosition(positionMs)),
                    style = MaterialTheme.typography.bodyLarge,
                    color = actionColor,
                )
            }

            if (bookmarks.isNotEmpty()) {
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 4.dp),
                    thickness = 0.5.dp,
                    color = divider.copy(alpha = 0.5f),
                )
                Text(
                    text = stringResource(R.string.track_bookmark_list),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = foreground,
                )
                bookmarks.forEachIndexed { index, bookmark ->
                    BookmarkRow(
                        bookmark = bookmark,
                        foreground = foreground,
                        secondary = secondary,
                        accent = accent,
                        first = index == 0,
                        last = index == bookmarks.lastIndex,
                        onJump = { onJumpToPosition(bookmark.positionMs) },
                        onMoveUp = { mutate { TrackBookmarkStore.move(context, song, bookmark.id, -1) } },
                        onMoveDown = { mutate { TrackBookmarkStore.move(context, song, bookmark.id, 1) } },
                        onToggleHidden = {
                            mutate { TrackBookmarkStore.setHidden(context, song, bookmark.id, !bookmark.hidden) }
                        },
                        onRename = {
                            titleEditorBookmarkId = bookmark.id
                            titleEditorPositionMs = bookmark.positionMs
                            titleDraft = bookmark.title.orEmpty()
                            showTitleEditor = true
                        },
                        onDelete = { mutate { TrackBookmarkStore.remove(context, song, bookmark.id) } },
                    )
                    if (index != bookmarks.lastIndex) {
                        HorizontalDivider(color = divider.copy(alpha = 0.5f))
                    }
                }
            } else {
                Text(
                    text = stringResource(R.string.track_bookmark_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = secondary,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            }
            TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) {
                Text(stringResource(R.string.close), color = accent)
            }
            Spacer(Modifier.height(4.dp))
            }
            if (showTitleEditor) {
                val editingExisting = titleEditorBookmarkId != null
                AlertDialog(
                    onDismissRequest = { showTitleEditor = false },
                    shape = RoundedCornerShape(24.dp),
                    containerColor = palette.background,
                    tonalElevation = 0.dp,
                    title = { Text(stringResource(R.string.track_bookmark_title), color = foreground) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!editingExisting) {
                                Text(
                                    formatPosition(titleEditorPositionMs),
                                    color = secondary,
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                            OutlinedTextField(
                                value = titleDraft,
                                onValueChange = { titleDraft = it.take(120) },
                                singleLine = true,
                                label = { Text(stringResource(R.string.track_bookmark_title_hint)) },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = foreground,
                                    unfocusedTextColor = foreground,
                                    focusedContainerColor = palette.background,
                                    unfocusedContainerColor = palette.background,
                                    focusedBorderColor = accent,
                                    unfocusedBorderColor = divider,
                                    focusedLabelColor = accent,
                                    unfocusedLabelColor = secondary,
                                    cursorColor = accent,
                                ),
                            )
                        }
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                val bookmarkId = titleEditorBookmarkId
                                if (bookmarkId == null) {
                                    mutate { TrackBookmarkStore.add(context, song, titleEditorPositionMs, titleDraft) }
                                    Toast.makeText(context, R.string.track_bookmark_saved, Toast.LENGTH_SHORT).show()
                                } else {
                                    mutate { TrackBookmarkStore.rename(context, song, bookmarkId, titleDraft) }
                                }
                                showTitleEditor = false
                            },
                        ) { Text(stringResource(R.string.save), color = accent) }
                    },
                    dismissButton = {
                        TextButton(onClick = { showTitleEditor = false }) {
                            Text(stringResource(R.string.cancel), color = secondary)
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun BookmarkRow(
    bookmark: TrackBookmark,
    foreground: Color,
    secondary: Color,
    accent: Color,
    first: Boolean,
    last: Boolean,
    onJump: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onToggleHidden: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    val tint = if (bookmark.hidden) secondary.copy(alpha = 0.55f) else foreground
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onJump).padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                bookmark.title ?: formatPosition(bookmark.positionMs),
                style = MaterialTheme.typography.titleMedium,
                color = tint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (bookmark.title != null) {
                Text(formatPosition(bookmark.positionMs), style = MaterialTheme.typography.bodySmall, color = secondary)
            }
            if (bookmark.hidden) Text(
                stringResource(R.string.track_bookmark_hidden),
                style = MaterialTheme.typography.labelSmall,
                color = secondary,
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
        IconButton(onClick = onRename) {
            Icon(Icons.Rounded.Edit, contentDescription = stringResource(R.string.track_bookmark_title), tint = tint)
        }
        IconButton(onClick = onDelete) {
            Icon(Icons.Rounded.DeleteOutline, contentDescription = stringResource(R.string.delete), tint = accent)
        }
    }
}

private fun formatPosition(positionMs: Long): String {
    val seconds = positionMs.coerceAtLeast(0L) / 1000L
    return "%d:%02d".format(seconds / 60L, seconds % 60L)
}
