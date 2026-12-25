package com.music.bitchord.feature.localsongactions.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.R
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.CARD_ART_PX
import com.music.bitchord.feature.localmusic.data.FolderNavigationRequests
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.settings.PlayerDetailsAction
import com.music.bitchord.download.Downloads
import com.music.bitchord.playback.cast.CastActionItem
import com.music.bitchord.playback.SleepTimer
import kotlinx.coroutines.delay
import com.music.bitchord.feature.artistimage.util.ArtistSplitter
import com.music.bitchord.ui.components.ArtworkBackdrop
import com.music.bitchord.ui.components.PlayerPopupSystemBars
import com.music.bitchord.ui.theme.rememberArtworkPalette
import com.music.bitchord.ui.theme.LocalPlayerMenuPalette
import com.music.bitchord.ui.theme.rememberSongArtworkUrl
import com.music.bitchord.ui.screens.TrackPlaybackSettingsDialog
import java.util.Locale

/**
 * Modal bottom sheet presenting primary actions for a local song:
 * 1. Go to Album
 * 2. Go to Artist
 * 3. Add to playlist
 * 4. Equalizer
 * 5. Sleep timer
 * 6. Tag editor
 * 7. Edit lyrics
 * 8. Details
 * 9. Share file
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocalSongActionsSheet(
    song: Song,
    playbackTrackId: String = song.videoId,
    onGoToAlbum: () -> Unit,
    onGoToArtist: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onEqualizer: () -> Unit,
    onPlaybackTuning: () -> Unit,
    showPlayerActions: Boolean,
    onCastUnavailable: () -> Unit,
    onTagEditor: () -> Unit,
    onEditLyrics: () -> Unit,
    onDetails: () -> Unit,
    onShareFile: () -> Unit,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    onDownloadYoutubeOpus: (() -> Unit)? = null,
    onDeleteYoutubeDownload: (() -> Unit)? = null,
    onChangeArtistImage: (() -> Unit)? = null,
    onShareNowPlaying: (() -> Unit)? = null,
    onGoToPlaylists: (() -> Unit)? = null,
    onOpenBookmarks: (() -> Unit)? = null,
    onSeparateStems: (() -> Unit)? = null,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val playerDetailsMenuSortStyle by AppSettings.playerDetailsMenuSortStyle.collectAsStateWithLifecycle()
    val sheetShape = RoundedCornerShape(
        topStart = if (showPlayerActions && playerDetailsMenuSortStyle) 32.dp else 24.dp,
        topEnd = if (showPlayerActions && playerDetailsMenuSortStyle) 32.dp else 24.dp,
    )
    // Use the same source resolution, palette, and backdrop as the player's
    // details sheet so playlist-row details keep the color of that selected
    // track instead of falling back to the app's AMOLED surface.
    val playerMenuPalette = LocalPlayerMenuPalette.current
    val artworkUrl = if (playerMenuPalette == null) rememberSongArtworkUrl(song, CARD_ART_PX) else null
    val artworkPalette = playerMenuPalette ?: rememberArtworkPalette(artworkUrl, dark = true, artPx = CARD_ART_PX)
    val frostedPlayerDetails by AppSettings.frostedPlayerDetails.collectAsStateWithLifecycle()
    val playerPopupsUseArtworkColor by AppSettings.playerPopupsUseArtworkColor.collectAsStateWithLifecycle()
    val hidePlayerPopupHandles by AppSettings.hidePlayerPopupHandles.collectAsStateWithLifecycle()
    val vocalSeparationEnabled by AppSettings.vocalSeparationEnabled.collectAsStateWithLifecycle()
    val useArtworkBackdrop = playerMenuPalette != null || (
        frostedPlayerDetails && (showPlayerActions || song.localUri != null) &&
            (!showPlayerActions || playerPopupsUseArtworkColor)
        )
    val embedDragHandle = showPlayerActions || useArtworkBackdrop
    val hideEmbeddedDragHandle = showPlayerActions && hidePlayerPopupHandles
    var pickingSleepTimer by remember { mutableStateOf(false) }
    var showTrackPlaybackSettings by remember(playbackTrackId) { mutableStateOf(false) }
    val hiddenActions by AppSettings.hiddenPlayerDetailsActions.collectAsStateWithLifecycle()
    val actionOrder by AppSettings.playerDetailsActionOrder.collectAsStateWithLifecycle()
    val savedDownloads by Downloads.saved.collectAsStateWithLifecycle()

    val afterTrack by SleepTimer.afterTrack.collectAsStateWithLifecycle()
    val deadline by SleepTimer.deadline.collectAsStateWithLifecycle()
    val remaining by produceState<Long?>(initialValue = SleepTimer.remainingMs(), deadline) {
        while (true) {
            value = SleepTimer.remainingMs()
            delay(1000)
        }
    }
    val sleepTimerStatus = remaining?.let { ms ->
        val totalSeconds = (ms + 999) / 1000
        val minutes = totalSeconds / 60
        val seconds = totalSeconds % 60
        "%d:%02d".format(Locale.ROOT, minutes, seconds)
    } ?: stringResource(R.string.after_this_song).takeIf { afterTrack }

    val artists = remember(song.artist) {
        val split = ArtistSplitter.split(song.artist)
        if (split.isEmpty() && song.artist.isNotBlank()) listOf(song.artist) else split
    }

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        shape = sheetShape,
        // Player sheets draw their artwork/surface behind both the handle and
        // the scrollable menu from one clipped layer. A separate Material
        // drag-handle slot left a flat strip between two different backdrops.
        containerColor = if (embedDragHandle) Color.Transparent
            else MaterialTheme.colorScheme.surfaceContainerHigh,
        dragHandle = if (embedDragHandle) {
            null
        } else {
            {
                Box(
                    Modifier.fillMaxWidth().height(56.dp).padding(top = 12.dp),
                    contentAlignment = androidx.compose.ui.Alignment.Center,
                ) {
                    Box(
                        Modifier
                            .size(width = 48.dp, height = 6.dp)
                            .clip(RoundedCornerShape(50))
                            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)),
                    )
                }
            }
        },
        modifier = modifier,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
    ) {
        PlayerPopupSystemBars(showPlayerActions)
        Box(
            Modifier
                .fillMaxWidth()
                .clip(sheetShape),
        ) {
            if (useArtworkBackdrop) {
                // Reuse BitChord's artwork-derived backdrop. The previous
                // ultra-thin Haze-only layer was nearly transparent in AMOLED
                // mode and did not carry the artwork colour into the sheet.
                ArtworkBackdrop(
                    palette = artworkPalette,
                    imageUrl = artworkUrl,
                    modifier = Modifier.matchParentSize(),
                    washFraction = 0.75f,
                    artPx = CARD_ART_PX,
                )
            } else if (showPlayerActions) {
                Box(
                    Modifier
                        .matchParentSize()
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                )
            }
            CompositionLocalProvider(
                LocalContentColor provides if (useArtworkBackdrop) artworkPalette.onBackground
                else MaterialTheme.colorScheme.onSurface,
            ) {
                if (embedDragHandle && !hideEmbeddedDragHandle) {
                    Box(
                        Modifier
                            .align(androidx.compose.ui.Alignment.TopCenter)
                            .fillMaxWidth()
                            .height(56.dp)
                            .padding(top = 12.dp),
                        contentAlignment = androidx.compose.ui.Alignment.Center,
                    ) {
                        Box(
                            Modifier
                                .size(width = 48.dp, height = 6.dp)
                                .clip(RoundedCornerShape(50))
                                .background(
                                    (if (useArtworkBackdrop) artworkPalette.onBackground else MaterialTheme.colorScheme.onSurface)
                                        .copy(alpha = 0.38f),
                                ),
                        )
                    }
                }
                AnimatedContent(
                    targetState = pickingSleepTimer,
                    modifier = Modifier.padding(
                        top = if (embedDragHandle && !hideEmbeddedDragHandle) 56.dp else 0.dp,
                    ),
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "SheetContentTransition",
                ) { inSleepTimerPicker ->
                    if (inSleepTimerPicker) {
                        LocalSleepTimerPicker(
                            onBack = { pickingSleepTimer = false },
                            artworkPalette = artworkPalette,
                            useArtworkColor = useArtworkBackdrop,
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .verticalScroll(rememberScrollState())
                                .padding(bottom = 16.dp),
                        ) {
                            LocalSongActionsHeader(song = song, artworkUrl = artworkUrl)

                            HorizontalDivider(
                                modifier = Modifier.padding(
                                    start = 20.dp,
                                    top = if (showPlayerActions) 16.dp else 8.dp,
                                    end = 20.dp,
                                    bottom = 8.dp,
                                ),
                                thickness = 0.5.dp,
                                color = if (useArtworkBackdrop) {
                                    artworkPalette.divider.copy(alpha = 0.7f)
                                } else if (showPlayerActions) {
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                                } else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                            )

                    val deleteDownload = onDeleteYoutubeDownload?.takeIf {
                        song.videoId in savedDownloads
                    }
                    val downloadIndex = actionOrder.indexOf(PlayerDetailsAction.DOWNLOAD)
                    val deleteIndex = actionOrder.indexOf(PlayerDetailsAction.DELETE_DOWNLOAD)
                    val showDeleteBesideDownload = onDownloadYoutubeOpus != null &&
                        deleteDownload != null &&
                        PlayerDetailsAction.DOWNLOAD !in hiddenActions &&
                        PlayerDetailsAction.DELETE_DOWNLOAD !in hiddenActions &&
                        deleteIndex == downloadIndex + 1

                    // Render the real action handlers in the persisted order. The delete
                    // affordance stays beside Download by default, but becomes its own
                    // row when the user moves it elsewhere or hides Download.
                    actionOrder.forEach { action ->
                        if (action in hiddenActions) return@forEach
                        when (action) {
                            PlayerDetailsAction.DOWNLOAD -> onDownloadYoutubeOpus?.let { download ->
                                LocalSongActionItem(
                                    icon = Icons.Rounded.FileDownload,
                                    label = stringResource(R.string.download),
                                    onClick = download,
                                    trailingActionIcon = if (showDeleteBesideDownload) Icons.Rounded.Delete else null,
                                    trailingActionContentDescription = if (showDeleteBesideDownload) {
                                        stringResource(R.string.delete_download)
                                    } else null,
                                    onTrailingAction = if (showDeleteBesideDownload) deleteDownload else null,
                                )
                            }
                            PlayerDetailsAction.DELETE_DOWNLOAD -> if (
                                deleteDownload != null && !showDeleteBesideDownload
                            ) {
                                LocalSongActionItem(
                                    icon = Icons.Rounded.Delete,
                                    label = stringResource(R.string.delete_download),
                                    onClick = deleteDownload,
                                )
                            }
                            PlayerDetailsAction.ALBUM -> LocalSongActionItem(
                                icon = Icons.Rounded.Album,
                                label = stringResource(R.string.go_to_album),
                                onClick = onGoToAlbum,
                            )
                            PlayerDetailsAction.ARTIST -> {
                                LocalSongActionItem(
                                    icon = Icons.Rounded.Person,
                                    label = stringResource(R.string.go_to_artist),
                                    trailingIcon = if (artists.size > 1) Icons.AutoMirrored.Rounded.KeyboardArrowRight else null,
                                    onClick = onGoToArtist,
                                )
                            }
                            PlayerDetailsAction.OPEN_FOLDER -> if (showPlayerActions) {
                                val folderPath = FolderNavigationRequests.folderPathFor(song)
                                LocalSongActionItem(
                                    icon = Icons.Rounded.FolderOpen,
                                    label = stringResource(R.string.open_folder),
                                    onClick = { folderPath?.let(FolderNavigationRequests::request) },
                                    enabled = folderPath != null,
                                )
                            }
                            PlayerDetailsAction.ADD_TO_PLAYLIST -> LocalSongActionItem(
                                icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
                                label = stringResource(R.string.add_to_playlist),
                                onClick = onAddToPlaylist,
                            )
                            PlayerDetailsAction.REGISTERED_PLAYLISTS -> if (showPlayerActions) {
                                onGoToPlaylists?.let { openPlaylists ->
                                    LocalSongActionItem(
                                        icon = Icons.AutoMirrored.Rounded.PlaylistPlay,
                                        label = stringResource(R.string.song_registered_playlists),
                                        onClick = openPlaylists,
                                    )
                                }
                            }
                            PlayerDetailsAction.CHANGE_ARTIST_IMAGE -> onChangeArtistImage?.let { changeImage ->
                                LocalSongActionItem(
                                    icon = Icons.Rounded.Image,
                                    label = stringResource(R.string.change_artist_image),
                                    onClick = changeImage,
                                )
                            }
                            PlayerDetailsAction.EQUALIZER -> {
                                LocalSongActionItem(
                                    icon = Icons.Rounded.GraphicEq,
                                    label = stringResource(R.string.equalizer),
                                    onClick = onEqualizer,
                                )
                                LocalSongActionItem(
                                    icon = Icons.Rounded.GraphicEq,
                                    label = stringResource(R.string.track_playback_settings),
                                    onClick = { showTrackPlaybackSettings = true },
                                )
                            }
                            PlayerDetailsAction.CHROMECAST -> if (showPlayerActions) {
                                CastActionItem(onUnavailable = onCastUnavailable)
                            }
                            PlayerDetailsAction.PLAYBACK_TUNING -> if (showPlayerActions) {
                                LocalSongActionItem(
                                    icon = Icons.Rounded.Speed,
                                    label = stringResource(R.string.playback_tuning),
                                    onClick = onPlaybackTuning,
                                )
                            }
                            PlayerDetailsAction.SLEEP_TIMER -> LocalSongActionItem(
                                icon = Icons.Rounded.Bedtime,
                                label = stringResource(R.string.sleep_timer),
                                value = sleepTimerStatus,
                                onClick = { pickingSleepTimer = true },
                            )
                            PlayerDetailsAction.BOOKMARKS -> if (showPlayerActions) {
                                onOpenBookmarks?.let { openBookmarks ->
                                    LocalSongActionItem(
                                        icon = Icons.Rounded.BookmarkAdd,
                                        label = stringResource(R.string.track_bookmarks),
                                        onClick = openBookmarks,
                                    )
                                }
                            }
                            PlayerDetailsAction.TAG_EDITOR -> LocalSongActionItem(
                                icon = Icons.Rounded.Edit,
                                label = stringResource(R.string.tag_editor),
                                onClick = onTagEditor,
                            )
                            PlayerDetailsAction.EDIT_LYRICS -> LocalSongActionItem(
                                icon = Icons.AutoMirrored.Rounded.Notes,
                                label = stringResource(R.string.edit_lyrics),
                                onClick = onEditLyrics,
                            )
                            PlayerDetailsAction.DETAILS -> LocalSongActionItem(
                                icon = Icons.Rounded.Info,
                                label = stringResource(R.string.details),
                                onClick = onDetails,
                            )
                            PlayerDetailsAction.SHARE_FILE -> LocalSongActionItem(
                                icon = Icons.Rounded.Share,
                                label = stringResource(R.string.share_file),
                                onClick = onShareFile,
                            )
                            PlayerDetailsAction.SHARE_NOW_PLAYING -> onShareNowPlaying?.let { share ->
                                LocalSongActionItem(
                                    icon = Icons.Rounded.IosShare,
                                    label = stringResource(R.string.share_now_playing),
                                    onClick = share,
                                )
                            }
                        }
                    }
                    if (
                        vocalSeparationEnabled &&
                        !song.localUri.isNullOrBlank() &&
                        onSeparateStems != null
                    ) {
                        LocalSongActionItem(
                            icon = Icons.Rounded.GraphicEq,
                            label = stringResource(R.string.vocal_separation),
                            onClick = onSeparateStems,
                        )
                    }
                            Spacer(Modifier.height(8.dp))
                        }
                    }
                }
            }
        }
    }
    if (showTrackPlaybackSettings) {
        TrackPlaybackSettingsDialog(song, trackId = playbackTrackId) {
            showTrackPlaybackSettings = false
            onDismissRequest()
        }
    }
}
