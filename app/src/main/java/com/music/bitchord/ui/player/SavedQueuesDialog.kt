package com.music.bitchord.ui.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.ui.window.Dialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.music.bitchord.R
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.artworkAt
import com.music.bitchord.data.model.ROW_ART_PX
import com.music.bitchord.playback.SavedQueue
import com.music.bitchord.ui.theme.ArtworkPalette
import com.music.bitchord.ui.components.ArtworkBackdrop
import com.music.bitchord.ui.components.isGlassSupported
import com.music.bitchord.ui.components.PlayerPopupSystemBars
import com.music.bitchord.data.settings.AppSettings
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.ui.components.backdrop.drawBackdrop
import com.music.bitchord.ui.components.backdrop.effects.blur
import com.music.bitchord.ui.components.backdrop.effects.colorControls
import com.music.bitchord.ui.components.backdrop.backdrops.layerBackdrop
import com.music.bitchord.ui.components.backdrop.backdrops.rememberLayerBackdrop

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SavedQueuesDialog(
    redesigned: Boolean,
    hideSaveCurrentQueueHeading: Boolean,
    hideSavedQueuesHeading: Boolean,
    hideManageQueueTitle: Boolean,
    queues: List<SavedQueue>,
    artworkPalette: ArtworkPalette?,
    artworkUrl: String?,
    glassArtworkPalette: ArtworkPalette,
    glassArtworkUrl: String?,
    useFrostedGlass: Boolean,
    currentSongs: List<Song>,
    currentIndex: Int,
    positionMs: Long,
    onSave: (String, List<Song>, Int, Long) -> Boolean,
    onReplace: (String, List<Song>, Int, Long) -> Boolean,
    onLoad: (SavedQueue) -> Unit,
    onDelete: (SavedQueue) -> Unit,
    onDismiss: () -> Unit,
) {
    val hidePlayerPopupHandles by AppSettings.hidePlayerPopupHandles.collectAsStateWithLifecycle()
    val reduceDynamicBlur by AppSettings.reduceDynamicBlur.collectAsStateWithLifecycle()
    if (redesigned) {
        ModernSavedQueuesDialog(
            hideSaveCurrentQueueHeading = hideSaveCurrentQueueHeading,
            hideSavedQueuesHeading = hideSavedQueuesHeading,
            hideManageQueueTitle = hideManageQueueTitle,
            queues = queues,
            artworkPalette = artworkPalette,
            artworkUrl = artworkUrl,
            glassArtworkPalette = glassArtworkPalette,
            glassArtworkUrl = glassArtworkUrl,
            useFrostedGlass = useFrostedGlass,
            reduceDynamicBlur = reduceDynamicBlur,
            hidePlayerPopupHandles = hidePlayerPopupHandles,
            currentSongs = currentSongs,
            currentIndex = currentIndex,
            positionMs = positionMs,
            onSave = onSave,
            onReplace = onReplace,
            onLoad = onLoad,
            onDelete = onDelete,
            onDismiss = onDismiss,
        )
    } else {
        LegacySavedQueuesDialog(
            hideManageQueueTitle = hideManageQueueTitle,
            queues = queues,
            artworkPalette = artworkPalette,
            artworkUrl = artworkUrl,
            glassArtworkPalette = glassArtworkPalette,
            glassArtworkUrl = glassArtworkUrl,
            useFrostedGlass = useFrostedGlass,
            reduceDynamicBlur = reduceDynamicBlur,
            hidePlayerPopupHandles = hidePlayerPopupHandles,
            currentSongs = currentSongs,
            currentIndex = currentIndex,
            positionMs = positionMs,
            onSave = onSave,
            onReplace = onReplace,
            onLoad = onLoad,
            onDelete = onDelete,
            onDismiss = onDismiss,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LegacySavedQueuesDialog(
    hideManageQueueTitle: Boolean,
    queues: List<SavedQueue>,
    artworkPalette: ArtworkPalette?,
    artworkUrl: String?,
    glassArtworkPalette: ArtworkPalette,
    glassArtworkUrl: String?,
    useFrostedGlass: Boolean,
    reduceDynamicBlur: Boolean,
    hidePlayerPopupHandles: Boolean,
    currentSongs: List<Song>,
    currentIndex: Int,
    positionMs: Long,
    onSave: (String, List<Song>, Int, Long) -> Boolean,
    onReplace: (String, List<Song>, Int, Long) -> Boolean,
    onLoad: (SavedQueue) -> Unit,
    onDelete: (SavedQueue) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var saveError by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<SavedQueue?>(null) }
    val saveCurrentQueue = {
        if (onSave(name, currentSongs, currentIndex, positionMs)) {
            name = ""
            saveError = false
        } else saveError = true
    }
    // The palette selects only the base colors; glass independently controls
    // whether the player backdrop is blurred behind this surface.
    val foreground = artworkPalette?.onBackground ?: MaterialTheme.colorScheme.onSurface
    val secondary = artworkPalette?.onBackgroundVariant ?: MaterialTheme.colorScheme.onSurfaceVariant
    val accent = artworkPalette?.accent ?: MaterialTheme.colorScheme.primary
    val container = artworkPalette?.background ?: MaterialTheme.colorScheme.surfaceContainerHigh

    val sheetShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = sheetShape,
        containerColor = if (useFrostedGlass) Color.Transparent else container,
        dragHandle = null,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        modifier = Modifier.offset(y = 48.dp),
    ) {
        PlayerPopupSystemBars(true)
        Box(Modifier.fillMaxWidth().clip(sheetShape)) {
            QueueManagerBackdrop(
                backgroundColor = container,
                artworkPalette = artworkPalette,
                artworkUrl = artworkUrl,
                glassArtworkPalette = glassArtworkPalette,
                glassArtworkUrl = glassArtworkUrl,
                shape = sheetShape,
                useFrostedGlass = useFrostedGlass,
                reduceDynamicBlur = reduceDynamicBlur,
            )
            if (!hidePlayerPopupHandles) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(32.dp)
                        .align(Alignment.TopCenter),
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
            Column(
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .heightIn(max = 640.dp)
                    .padding(top = if (hidePlayerPopupHandles) 16.dp else 32.dp)
                    .padding(start = 24.dp, end = 24.dp, bottom = 20.dp),
            ) {
                if (!hideManageQueueTitle) {
                    Text(
                        stringResource(R.string.manage_queues),
                        color = foreground,
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
                    )
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(80); saveError = false },
                    label = { Text(stringResource(R.string.queue_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    trailingIcon = {
                        IconButton(
                            enabled = name.isNotBlank() && currentSongs.isNotEmpty(),
                            onClick = saveCurrentQueue,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Save,
                                contentDescription = stringResource(R.string.save),
                                tint = if (name.isNotBlank() && currentSongs.isNotEmpty()) accent else secondary.copy(alpha = 0.5f),
                            )
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = foreground,
                        unfocusedTextColor = foreground,
                        focusedLabelColor = accent,
                        unfocusedLabelColor = secondary,
                        cursorColor = accent,
                        focusedBorderColor = accent,
                        unfocusedBorderColor = artworkPalette?.divider ?: MaterialTheme.colorScheme.outlineVariant,
                    ),
                )
                Spacer(Modifier.height(6.dp))
                if (saveError) {
                    Text(
                        text = stringResource(
                            if (currentSongs.any { it.isOnsenAudio }) R.string.radio_onsen_saved_queue_unavailable
                            else R.string.queue_save_failed,
                        ),
                        color = accent,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 340.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (queues.isEmpty()) {
                        Text(
                            stringResource(R.string.no_saved_queues),
                            color = secondary,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    queues.forEach { queue ->
                        Column(Modifier.fillMaxWidth()) {
                            Text(queue.name, style = MaterialTheme.typography.titleSmall, color = foreground)
                            Text(
                                stringResource(R.string.queue_track_count, queue.songs.size),
                                color = secondary,
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                TextButton(onClick = { onLoad(queue); onDismiss() }) {
                                    Text(stringResource(R.string.load_queue), color = accent)
                                }
                                TextButton(
                                    onClick = {
                                        if (!onReplace(queue.id, currentSongs, currentIndex, positionMs)) saveError = true
                                    },
                                    enabled = currentSongs.isNotEmpty(),
                                ) { Text(stringResource(R.string.replace_queue), color = accent) }
                                TextButton(onClick = { deleting = queue }) {
                                    Text(stringResource(R.string.delete), color = accent)
                                }
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    // Keep the footer's original touch-target height so the
                    // bottom of the saved-queue list stays above the system
                    // navigation area, while honoring the request to hide its label.
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.done), color = Color.Transparent)
                    }
                }
            }
        }
    }

    deleting?.let { queue ->
        SavedQueueDeleteDialog(
            queue = queue,
            useFrostedGlass = useFrostedGlass,
            glassArtworkPalette = glassArtworkPalette,
            glassArtworkUrl = glassArtworkUrl,
            artworkPalette = artworkPalette,
            artworkUrl = artworkUrl,
            reduceDynamicBlur = reduceDynamicBlur,
            container = container,
            foreground = foreground,
            secondary = secondary,
            accent = accent,
            onDismiss = { deleting = null },
            onConfirm = { onDelete(queue); deleting = null },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ModernSavedQueuesDialog(
    hideSaveCurrentQueueHeading: Boolean,
    hideSavedQueuesHeading: Boolean,
    hideManageQueueTitle: Boolean,
    queues: List<SavedQueue>,
    artworkPalette: ArtworkPalette?,
    artworkUrl: String?,
    glassArtworkPalette: ArtworkPalette,
    glassArtworkUrl: String?,
    useFrostedGlass: Boolean,
    reduceDynamicBlur: Boolean,
    hidePlayerPopupHandles: Boolean,
    currentSongs: List<Song>,
    currentIndex: Int,
    positionMs: Long,
    onSave: (String, List<Song>, Int, Long) -> Boolean,
    onReplace: (String, List<Song>, Int, Long) -> Boolean,
    onLoad: (SavedQueue) -> Unit,
    onDelete: (SavedQueue) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var saveError by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<SavedQueue?>(null) }
    val saveCurrentQueue = {
        if (onSave(name, currentSongs, currentIndex, positionMs)) {
            name = ""
            saveError = false
        } else saveError = true
    }
    val foreground = artworkPalette?.onBackground ?: MaterialTheme.colorScheme.onSurface
    val secondary = artworkPalette?.onBackgroundVariant ?: MaterialTheme.colorScheme.onSurfaceVariant
    val accent = artworkPalette?.accent ?: MaterialTheme.colorScheme.primary
    val container = artworkPalette?.background ?: MaterialTheme.colorScheme.surfaceContainerHigh
    val sheetShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = sheetShape,
        containerColor = if (useFrostedGlass) Color.Transparent else container,
        dragHandle = null,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        modifier = Modifier.offset(y = 48.dp),
    ) {
        PlayerPopupSystemBars(true)
        Box(Modifier.fillMaxWidth().clip(sheetShape)) {
            QueueManagerBackdrop(
                backgroundColor = container,
                artworkPalette = artworkPalette,
                artworkUrl = artworkUrl,
                glassArtworkPalette = glassArtworkPalette,
                glassArtworkUrl = glassArtworkUrl,
                shape = sheetShape,
                useFrostedGlass = useFrostedGlass,
                reduceDynamicBlur = reduceDynamicBlur,
            )
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(top = if (hidePlayerPopupHandles) 16.dp else 8.dp)
                    .heightIn(max = 680.dp)
                    .navigationBarsPadding()
                    .padding(horizontal = 22.dp)
                    .padding(bottom = 10.dp),
            ) {
                if (!hideManageQueueTitle || !hidePlayerPopupHandles) {
                    Box(Modifier.fillMaxWidth().height(48.dp), contentAlignment = Alignment.Center) {
                        if (!hidePlayerPopupHandles) {
                            Box(
                                Modifier.fillMaxWidth().height(48.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(
                                    Modifier
                                        .size(width = 48.dp, height = 6.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(foreground.copy(alpha = 0.34f)),
                                )
                            }
                        }
                        if (!hideManageQueueTitle) {
                            Text(
                                text = stringResource(R.string.manage_queues),
                                style = MaterialTheme.typography.titleLarge,
                                color = foreground,
                                modifier = Modifier.align(Alignment.CenterStart),
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }

                if (!hideSaveCurrentQueueHeading) {
                    Text(
                        text = stringResource(R.string.save_current_queue),
                        style = MaterialTheme.typography.titleSmall,
                        color = foreground,
                    )
                    Spacer(Modifier.height(8.dp))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it.take(80); saveError = false },
                        placeholder = { Text(stringResource(R.string.queue_name_placeholder)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        trailingIcon = {
                            IconButton(
                                enabled = name.isNotBlank() && currentSongs.isNotEmpty(),
                                onClick = saveCurrentQueue,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Save,
                                    contentDescription = stringResource(R.string.save),
                                    tint = if (name.isNotBlank() && currentSongs.isNotEmpty()) accent else secondary.copy(alpha = 0.5f),
                                )
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = foreground,
                            unfocusedTextColor = foreground,
                            focusedLabelColor = accent,
                            unfocusedLabelColor = secondary,
                            cursorColor = accent,
                            focusedBorderColor = accent.copy(alpha = 0.72f),
                            unfocusedBorderColor = foreground.copy(alpha = 0.16f),
                        ),
                    )
                }
                if (saveError) {
                    Text(
                        text = stringResource(
                            if (currentSongs.any { it.isOnsenAudio }) R.string.radio_onsen_saved_queue_unavailable
                            else R.string.queue_save_failed,
                        ),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }

                Spacer(Modifier.height(14.dp))
                if (!hideSavedQueuesHeading) {
                    Text(
                        text = stringResource(R.string.saved_queues_section),
                        style = MaterialTheme.typography.titleSmall,
                        color = foreground,
                    )
                    Spacer(Modifier.height(6.dp))
                    HorizontalDivider(color = foreground.copy(alpha = 0.14f))
                }

                if (queues.isEmpty()) {
                    Text(
                        text = stringResource(R.string.no_saved_queues),
                        style = MaterialTheme.typography.bodyMedium,
                        color = secondary,
                        modifier = Modifier.padding(vertical = 20.dp),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f, fill = false).heightIn(max = 360.dp),
                    ) {
                        items(queues, key = SavedQueue::id) { queue ->
                            Column {
                                Row(
                                    Modifier.fillMaxWidth().padding(vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    val leadSong = queue.songs.firstOrNull()
                                    Box(
                                        Modifier
                                            .size(48.dp)
                                            .clip(RoundedCornerShape(7.dp))
                                            .background(foreground.copy(alpha = 0.08f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (leadSong?.artworkAt(ROW_ART_PX) != null) {
                                            AsyncImage(
                                                model = leadSong.artworkAt(ROW_ART_PX),
                                                contentDescription = null,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.matchParentSize(),
                                            )
                                        } else {
                                            Icon(Icons.Rounded.MusicNote, null, tint = secondary, modifier = Modifier.size(22.dp))
                                        }
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            text = queue.name,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = foreground,
                                            maxLines = 1,
                                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = stringResource(R.string.queue_track_count, queue.songs.size),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = secondary,
                                        )
                                    }
                                    IconButton(onClick = { onLoad(queue); onDismiss() }) {
                                        Icon(Icons.Rounded.FolderOpen, stringResource(R.string.load_queue), tint = secondary)
                                    }
                                    IconButton(
                                        enabled = currentSongs.isNotEmpty(),
                                        onClick = {
                                            if (!onReplace(queue.id, currentSongs, currentIndex, positionMs)) saveError = true
                                        },
                                    ) {
                                        Icon(Icons.Rounded.SwapHoriz, stringResource(R.string.replace_queue), tint = secondary)
                                    }
                                    IconButton(onClick = { deleting = queue }) {
                                        Icon(Icons.Rounded.DeleteOutline, stringResource(R.string.delete), tint = secondary)
                                    }
                                }
                                HorizontalDivider(color = foreground.copy(alpha = 0.10f))
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    // Retain the Done footer's measured slot without showing
                    // its text; this keeps saved queues clear of system bars.
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.done), color = Color.Transparent)
                    }
                }
            }
        }
    }

    deleting?.let { queue ->
        SavedQueueDeleteDialog(
            queue = queue,
            useFrostedGlass = useFrostedGlass,
            glassArtworkPalette = glassArtworkPalette,
            glassArtworkUrl = glassArtworkUrl,
            artworkPalette = artworkPalette,
            artworkUrl = artworkUrl,
            reduceDynamicBlur = reduceDynamicBlur,
            container = container,
            foreground = foreground,
            secondary = secondary,
            accent = accent,
            onDismiss = { deleting = null },
            onConfirm = { onDelete(queue); deleting = null },
        )
    }
}

@Composable
private fun BoxScope.QueueManagerBackdrop(
    backgroundColor: Color,
    artworkPalette: ArtworkPalette?,
    artworkUrl: String?,
    glassArtworkPalette: ArtworkPalette,
    glassArtworkUrl: String?,
    shape: RoundedCornerShape,
    useFrostedGlass: Boolean,
    reduceDynamicBlur: Boolean,
) {
    val glassBackdrop = rememberLayerBackdrop()
    val canFrost = useFrostedGlass && !reduceDynamicBlur && isGlassSupported()

    Box(Modifier.matchParentSize()) {
        // Record the same-window backdrop first. ModalBottomSheet runs in a
        // separate Android window, so LocalAppBackdrop points at the library
        // window and produced a dark/empty sample here.
        Box(
            Modifier
                .matchParentSize()
                .layerBackdrop(glassBackdrop),
        ) {
            when {
                artworkPalette != null -> ArtworkBackdrop(
                    palette = artworkPalette,
                    imageUrl = artworkUrl,
                    modifier = Modifier.matchParentSize(),
                    washFraction = 0.75f,
                    artPx = ROW_ART_PX,
                )
                canFrost -> ArtworkBackdrop(
                    palette = glassArtworkPalette,
                    imageUrl = glassArtworkUrl,
                    modifier = Modifier.matchParentSize(),
                    washFraction = 0.75f,
                    artPx = ROW_ART_PX,
                )
                else -> Box(Modifier.matchParentSize().background(backgroundColor))
            }
        }

        if (canFrost) {
            val tintAlpha = if (backgroundColor.luminance() < 0.5f) 0.56f else 0.50f
            Box(
                Modifier
                    .matchParentSize()
                    .drawBackdrop(
                        backdrop = glassBackdrop,
                        shape = { shape },
                        effects = {
                            colorControls(saturation = 1.35f)
                            blur(24.dp.toPx() * 0.33f)
                        },
                        // No highlight/rim: the requested material has no
                        // outlined white frame around the queue manager.
                        highlight = null,
                        shadow = null,
                        onDrawSurface = {
                            drawRect(color = backgroundColor.copy(alpha = tintAlpha), size = size)
                        },
                        backdropScale = 0.33f,
                    ),
            )
        }
    }
}

@Composable
private fun SavedQueueDeleteDialog(
    queue: SavedQueue,
    useFrostedGlass: Boolean,
    artworkPalette: ArtworkPalette?,
    artworkUrl: String?,
    glassArtworkPalette: ArtworkPalette,
    glassArtworkUrl: String?,
    reduceDynamicBlur: Boolean,
    container: Color,
    foreground: Color,
    secondary: Color,
    accent: Color,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val shape = RoundedCornerShape(24.dp)
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = shape,
            color = Color.Transparent,
            tonalElevation = 8.dp,
        ) {
            Box(Modifier.fillMaxWidth().clip(shape)) {
                QueueManagerBackdrop(
                    backgroundColor = container,
                    artworkPalette = artworkPalette,
                    artworkUrl = artworkUrl,
                    glassArtworkPalette = glassArtworkPalette,
                    glassArtworkUrl = glassArtworkUrl,
                    shape = shape,
                    useFrostedGlass = useFrostedGlass,
                    reduceDynamicBlur = reduceDynamicBlur,
                )
                Column(Modifier.fillMaxWidth().padding(24.dp)) {
                    Text(
                        text = stringResource(R.string.delete_saved_queue),
                        color = foreground,
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = queue.name,
                        color = secondary,
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 2,
                    )
                    Row(
                        Modifier.fillMaxWidth().padding(top = 18.dp),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(onClick = onDismiss) {
                            Text(stringResource(R.string.cancel), color = accent)
                        }
                        TextButton(onClick = onConfirm) {
                            Text(stringResource(R.string.delete), color = accent)
                        }
                    }
                }
            }
        }
    }
}
