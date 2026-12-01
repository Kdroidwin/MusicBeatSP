package com.music.bitchord.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.music.bitchord.R
import com.music.bitchord.data.canvas.AppleArtistArtRepository
import com.music.bitchord.data.canvas.appleCatalogue
import com.music.bitchord.data.model.CARD_ART_PX
import com.music.bitchord.data.model.DetailPage
import com.music.bitchord.data.model.HomeShelf
import com.music.bitchord.data.model.ShelfItem
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.UiState
import com.music.bitchord.data.model.artworkAt
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.ui.components.PAGE_GUTTER
import com.music.bitchord.ui.components.SHELF_CARD_WIDTH
import com.music.bitchord.ui.components.SongRow
import com.music.bitchord.ui.components.isGlassSupported
import com.music.bitchord.ui.components.liquidGlass
import com.music.bitchord.ui.theme.ArtworkPalette
import com.music.bitchord.ui.theme.rememberArtworkPalette

/**
 * Artist landing page adapted from BitChord's artist page. The artist page data,
 * catalogue-backed hero art and section ordering use the same upstream sources;
 * MusicBeatSP's existing SongRow and playback callbacks keep local actions intact.
 */
@Composable
fun DetailScreen(
    page: DetailPage,
    currentSong: Song?,
    isPlaying: Boolean,
    listState: LazyListState = rememberLazyListState(),
    onSongClick: (List<Song>, Int) -> Unit,
    onSongLongPress: (Song) -> Unit,
    onSongMore: ((Song) -> Unit)? = null,
    onSongSwipe: (Song) -> Unit,
    onShuffle: (List<Song>) -> Unit,
    onSectionItemClick: (ShelfItem) -> Unit,
    onToggleSubscription: (() -> Unit)?,
    contentPadding: PaddingValues,
    onChangeArtistArtwork: (() -> Unit)? = null,
    onResetArtistArtwork: (() -> Unit)? = null,
    isLocalOnlyArtist: Boolean = false,
    onToggleLocalOnlyArtist: ((Boolean) -> Unit)? = null,
    onLocalSectionItemLongPress: ((ShelfItem) -> Unit)? = null,
    selectionMode: Boolean = false,
    selectionToolbar: (@Composable (Color) -> Unit)? = null,
    isSavedToLibrary: Boolean = false,
    onToggleLibrary: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val songsState = page.songs
    val songs = (songsState as? UiState.Success)?.data.orEmpty()
    var artistOverviewExpanded by remember(page.browseId, page.description) { mutableStateOf(false) }
    var artistOverviewOverflows by remember(page.browseId, page.description) { mutableStateOf(false) }
    val showArtistOverview by AppSettings.showArtistOverview.collectAsStateWithLifecycle()
    val centerArtistDetailName by AppSettings.centerArtistDetailName.collectAsStateWithLifecycle()
    val artistDetailMostPlayedLabelAsTracks by AppSettings.artistDetailMostPlayedLabelAsTracks.collectAsStateWithLifecycle()
    val artistDetailActionsLiquidGlass by AppSettings.artistDetailActionsLiquidGlass.collectAsStateWithLifecycle()
    val hideArtistAudienceStats by AppSettings.hideArtistAudienceStats.collectAsStateWithLifecycle()
    val showLocalArtistSections by AppSettings.showLocalArtistSections.collectAsStateWithLifecycle()
    val showArtistRecommendations by AppSettings.showArtistRecommendations.collectAsStateWithLifecycle()
    val subscribed = page.subscription?.subscribed == true
    val subscriptionLabel = page.subscription?.let {
        stringResource(if (it.subscribed) R.string.unsubscribe else R.string.subscribe)
    }
    var appleArt by remember(page.browseId) { mutableStateOf(AppleArtistArtRepository.cached(page.browseId)) }
    LaunchedEffect(page.browseId, page.title, page.sections, songsState is UiState.Loading) {
        if (!page.browseId.startsWith("local:") && AppSettings.youtubeMusicNetworkAllowed && songsState !is UiState.Loading) {
            appleArt = AppleArtistArtRepository.artFor(page.browseId, page.title) {
                page.appleCatalogue()
            } ?: appleArt
        }
    }

    val heroUrl = page.artistArtworkOverride ?: appleArt?.heroUrl ?: page.thumbnailUrl
    val palette = rememberArtworkPalette(imageUrl = heroUrl)
    val wash = palette.wash

    BoxWithConstraints(modifier.fillMaxSize().background(wash)) {
        val artHeight = (maxWidth * 1.1f).coerceIn(340.dp, 590.dp)
        ArtistPageBackground(
            title = page.title,
            heroUrl = heroUrl,
            wash = wash,
            elevated = palette.elevated,
            artHeight = artHeight,
            listState = listState,
            modifier = Modifier.matchParentSize(),
        )
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = contentPadding,
        ) {
            item(key = "artist-hero") {
                ArtistHero(
                    title = page.title,
                    artHeight = artHeight,
                    palette = palette,
                    centerTitle = centerArtistDetailName,
                    onPlay = { if (songs.isNotEmpty()) onSongClick(songs, 0) },
                    onShuffle = { if (songs.isNotEmpty()) onShuffle(songs) },
                    glassActions = artistDetailActionsLiquidGlass,
                    isSavedToLibrary = isSavedToLibrary,
                    onToggleLibrary = onToggleLibrary,
                    subscriptionLabel = subscriptionLabel,
                    subscribed = subscribed,
                    onToggleSubscription = onToggleSubscription,
                    hasCustomArtwork = page.artistArtworkOverride != null,
                    onChangeArtwork = onChangeArtistArtwork,
                    onResetArtwork = onResetArtistArtwork,
                    isLocalOnlyArtist = isLocalOnlyArtist,
                    onToggleLocalOnlyArtist = onToggleLocalOnlyArtist,
                )
            }

        val audienceStats = if (hideArtistAudienceStats) {
            emptyList()
        } else {
            listOfNotNull(page.subscriberCountText, page.monthlyListenerCount)
        }
        if (showArtistOverview && (page.description?.isNotBlank() == true || audienceStats.isNotEmpty())) {
            item(key = "artist-about") {
                Column(Modifier.fillMaxWidth().padding(horizontal = PAGE_GUTTER, vertical = 14.dp)) {
                    SectionTitle(stringResource(R.string.about_artist), palette)
                    if (page.description?.isNotBlank() == true) {
                        Text(
                            text = page.description,
                            color = palette.onBackgroundVariant,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = if (artistOverviewExpanded) Int.MAX_VALUE else 4,
                            overflow = TextOverflow.Ellipsis,
                            onTextLayout = { artistOverviewOverflows = it.hasVisualOverflow },
                        )
                        if (artistOverviewOverflows || artistOverviewExpanded) {
                            TextButton(
                                onClick = { artistOverviewExpanded = !artistOverviewExpanded },
                                contentPadding = PaddingValues(horizontal = 0.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = stringResource(
                                        if (artistOverviewExpanded) R.string.artist_overview_less
                                        else R.string.artist_overview_more,
                                    ),
                                    color = palette.accent,
                                )
                            }
                        }
                    }
                    if (audienceStats.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = audienceStats.joinToString("  ·  "),
                            color = palette.onBackgroundVariant,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }

        val localSections = page.sections.take(page.localSectionsCount.coerceIn(0, page.sections.size))
        val remoteSections = page.sections.drop(localSections.size)
        if (showLocalArtistSections) {
            items(localSections, key = { "local-artist-shelf-${it.title}" }) { shelf ->
                ArtistShelf(
                    shelf = shelf,
                    palette = palette,
                    onItemClick = onSectionItemClick,
                    onItemLongPress = onLocalSectionItemLongPress,
                )
            }
        }
        if (selectionMode && selectionToolbar != null) {
            item(key = "artist-selection-toolbar") { selectionToolbar(palette.onBackground) }
        }

        when (songsState) {
            UiState.Loading -> item(key = "artist-loading") {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = palette.accent)
                }
            }
            is UiState.Error -> item(key = "artist-error") {
                Text(
                    text = songsState.message,
                    modifier = Modifier.padding(PAGE_GUTTER),
                    color = palette.onBackgroundVariant,
                )
            }
            is UiState.Success -> {
                if (songs.isNotEmpty()) {
                    item(key = "top-songs-heading") {
                        SectionTitle(
                            stringResource(if (artistDetailMostPlayedLabelAsTracks) R.string.songs else R.string.top_songs),
                            palette,
                        )
                    }
                    if (page.hybridArtist || page.browseId.startsWith("local:artist:")) {
                        itemsIndexed(songs, key = { _, song -> "artist-local-${song.localUri ?: song.videoId}" }) { index, song ->
                            SongRow(
                                song = song,
                                onClick = { onSongClick(songs, index) },
                                onLongPress = { onSongLongPress(song) },
                                onMore = onSongMore?.let { more -> { more(song) } },
                                onSwipeToQueue = { onSongSwipe(song) },
                                rowBackground = wash,
                                subtitleColor = palette.onBackgroundVariant,
                                downloadedTint = null,
                                isCurrent = currentSong?.videoId == song.videoId,
                                isPlaying = currentSong?.videoId == song.videoId && isPlaying,
                                activeTint = palette.accent,
                            )
                        }
                    } else item(key = "top-songs") {
                        val topSongs = songs.take(20)
                        BoxWithConstraints {
                            val columnWidth = (maxWidth - PAGE_GUTTER * 2).coerceAtLeast(260.dp)
                            val topSongsState = rememberLazyListState()
                            LazyRow(
                                state = topSongsState,
                                contentPadding = PaddingValues(horizontal = PAGE_GUTTER),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                items(topSongs.chunked(4), key = { chunk -> chunk.firstOrNull()?.videoId.orEmpty() }) { column ->
                                    Column(Modifier.width(columnWidth)) {
                                        column.forEach { song ->
                                            val index = songs.indexOf(song)
                                            SongRow(
                                                song = song,
                                                onClick = { onSongClick(songs, index) },
                                                onLongPress = { onSongLongPress(song) },
                                                onSwipeToQueue = { onSongSwipe(song) },
                                                rowBackground = wash,
                                                subtitleColor = palette.onBackgroundVariant,
                                                downloadedTint = null,
                                                isCurrent = currentSong?.videoId == song.videoId,
                                                isPlaying = currentSong?.videoId == song.videoId && isPlaying,
                                                activeTint = palette.accent,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        items(
            remoteSections.filter { showArtistRecommendations || !it.isArtistRecommendations },
            key = { "artist-shelf-${it.title}" },
        ) { shelf ->
            ArtistShelf(
                shelf = shelf,
                palette = palette,
                onItemClick = onSectionItemClick,
            )
        }

        val suggested = page.suggestedSongs
        if (suggested.isNotEmpty()) {
            item(key = "suggested-heading") { SectionTitle(stringResource(R.string.suggested), palette) }
            itemsIndexed(suggested, key = { _, song -> "artist-suggested-${song.videoId}" }) { index, song ->
                SongRow(
                    song = song,
                    onClick = { onSongClick(suggested, index) },
                    onLongPress = { onSongLongPress(song) },
                    onSwipeToQueue = { onSongSwipe(song) },
                    rowBackground = wash,
                    subtitleColor = palette.onBackgroundVariant,
                    downloadedTint = null,
                    isCurrent = currentSong?.videoId == song.videoId,
                    isPlaying = currentSong?.videoId == song.videoId && isPlaying,
                    activeTint = palette.accent,
                )
            }
        }
        }
    }
}

@Composable
private fun ArtistPageBackground(
    title: String,
    heroUrl: String?,
    wash: Color,
    elevated: Color,
    artHeight: Dp,
    listState: LazyListState,
    modifier: Modifier = Modifier,
) {
    Box(modifier.clipToBounds()) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(artHeight)
                .offset {
                    val top = if (listState.firstVisibleItemIndex == 0) {
                        -listState.firstVisibleItemScrollOffset
                    } else {
                        -(artHeight.roundToPx() * 2)
                    }
                    IntOffset(0, top)
                },
        ) {
            AsyncImage(
                model = heroUrl?.artworkAt(1200),
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().background(elevated),
            )
            Box(
                Modifier.fillMaxSize().drawWithContent {
                    drawContent()
                    drawRect(
                        Brush.verticalGradient(
                            0.26f to Color.Transparent,
                            0.62f to wash.copy(alpha = 0.38f),
                            1f to wash,
                        ),
                    )
                },
            )
        }
    }
}

@Composable
private fun ArtistHero(
    title: String,
    artHeight: Dp,
    palette: ArtworkPalette,
    centerTitle: Boolean,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    glassActions: Boolean,
    isSavedToLibrary: Boolean,
    onToggleLibrary: (() -> Unit)?,
    subscriptionLabel: String?,
    subscribed: Boolean,
    onToggleSubscription: (() -> Unit)?,
    hasCustomArtwork: Boolean,
    onChangeArtwork: (() -> Unit)?,
    onResetArtwork: (() -> Unit)?,
    isLocalOnlyArtist: Boolean,
    onToggleLocalOnlyArtist: ((Boolean) -> Unit)?,
) {
    Box(Modifier.fillMaxWidth()) {
        var showArtistOptions by remember(title, hasCustomArtwork) { mutableStateOf(false) }
        Box(Modifier.fillMaxWidth().height(artHeight)) {
            val heroActionSurface = if (glassActions && isGlassSupported()) {
                Modifier.liquidGlass(CircleShape)
            } else {
                Modifier.background(Color.Black.copy(alpha = 0.46f), CircleShape)
            }
            if (onChangeArtwork != null) {
                Row(
                    modifier = Modifier.align(Alignment.TopEnd).padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (onToggleLocalOnlyArtist != null) {
                        Box {
                            IconButton(
                                onClick = { showArtistOptions = true },
                                modifier = Modifier.size(44.dp).clip(CircleShape).then(heroActionSurface),
                            ) {
                                Icon(
                                    Icons.Rounded.MoreVert,
                                    contentDescription = stringResource(R.string.artist_page_options),
                                    tint = Color.White,
                                    modifier = Modifier.size(21.dp),
                                )
                            }
                            DropdownMenu(
                                expanded = showArtistOptions,
                                onDismissRequest = { showArtistOptions = false },
                            ) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            stringResource(
                                                if (isLocalOnlyArtist) R.string.artist_page_use_default_source
                                                else R.string.artist_page_use_local_only,
                                            ),
                                        )
                                    },
                                    onClick = {
                                        showArtistOptions = false
                                        onToggleLocalOnlyArtist(!isLocalOnlyArtist)
                                    },
                                )
                            }
                        }
                    }
                    IconButton(
                        onClick = onChangeArtwork,
                        modifier = Modifier.size(44.dp).clip(CircleShape).then(heroActionSurface),
                    ) {
                        Icon(
                            Icons.Rounded.Edit,
                            contentDescription = stringResource(R.string.change_artist_image),
                            tint = Color.White,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                    if (hasCustomArtwork && onResetArtwork != null) {
                        IconButton(
                            onClick = onResetArtwork,
                            modifier = Modifier.size(44.dp).clip(CircleShape).then(heroActionSurface),
                        ) {
                            Icon(
                                Icons.Rounded.Delete,
                                contentDescription = stringResource(R.string.reset_artist_image),
                                tint = Color.White,
                                modifier = Modifier.size(21.dp),
                            )
                        }
                    }
                }
            }
            Column(
                modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(PAGE_GUTTER),
                horizontalAlignment = if (centerTitle) Alignment.CenterHorizontally else Alignment.Start,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                    color = palette.onBackground,
                    textAlign = if (centerTitle) androidx.compose.ui.text.style.TextAlign.Center else androidx.compose.ui.text.style.TextAlign.Start,
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = Int.MAX_VALUE,
                    softWrap = true,
                    overflow = TextOverflow.Clip,
                )
            }
        }
    }
    ArtistActions(
        palette = palette,
        onPlay = onPlay,
        onShuffle = onShuffle,
        glassActions = glassActions,
        isSavedToLibrary = isSavedToLibrary,
        onToggleLibrary = onToggleLibrary,
        subscriptionLabel = subscriptionLabel,
        subscribed = subscribed,
        onToggleSubscription = onToggleSubscription,
    )
}

@Composable
private fun ArtistActions(
    palette: ArtworkPalette,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    glassActions: Boolean,
    isSavedToLibrary: Boolean,
    onToggleLibrary: (() -> Unit)?,
    subscriptionLabel: String?,
    subscribed: Boolean,
    onToggleSubscription: (() -> Unit)?,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = PAGE_GUTTER, vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ArtistRoundAction(Icons.Rounded.Shuffle, stringResource(R.string.shuffle), palette, onShuffle, glassEnabled = glassActions)
        Spacer(Modifier.width(22.dp))
        IconButton(
            onClick = onPlay,
            modifier = Modifier.size(68.dp).clip(CircleShape).background(palette.accent),
        ) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = stringResource(R.string.play), tint = palette.onBackground, modifier = Modifier.size(40.dp))
        }
        if (onToggleLibrary != null) {
            Spacer(Modifier.width(16.dp))
            ArtistRoundAction(
                icon = if (isSavedToLibrary) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                label = stringResource(
                    if (isSavedToLibrary) R.string.remove_artist_from_library
                    else R.string.add_artist_to_library,
                ),
                palette = palette,
                onClick = onToggleLibrary,
                glassEnabled = glassActions,
            )
        }
        if (subscriptionLabel != null && onToggleSubscription != null) {
            Spacer(Modifier.width(22.dp))
            ArtistRoundAction(
                icon = if (subscribed) Icons.Rounded.Check else Icons.Rounded.Notifications,
                label = subscriptionLabel,
                palette = palette,
                onClick = onToggleSubscription,
            )
        }
    }
}

@Composable
private fun ArtistRoundAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    palette: ArtworkPalette,
    onClick: () -> Unit,
    glassEnabled: Boolean = false,
) {
    val surfaceModifier = if (glassEnabled && isGlassSupported()) {
        Modifier.liquidGlass(CircleShape)
    } else {
        Modifier.background(palette.elevated.copy(alpha = if (glassEnabled) 0.44f else 0.72f), CircleShape)
    }
    IconButton(onClick = onClick, modifier = Modifier.size(54.dp).clip(CircleShape).then(surfaceModifier)) {
        Icon(icon, contentDescription = label, tint = palette.onBackground, modifier = Modifier.size(23.dp))
    }
}

@Composable
private fun SectionTitle(title: String, palette: ArtworkPalette) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
        color = palette.onBackground,
        modifier = Modifier.fillMaxWidth().padding(start = PAGE_GUTTER, end = PAGE_GUTTER, top = 24.dp, bottom = 8.dp),
    )
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun ArtistShelf(
    shelf: HomeShelf,
    palette: ArtworkPalette,
    onItemClick: (ShelfItem) -> Unit,
    onItemLongPress: ((ShelfItem) -> Unit)? = null,
) {
    Column(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 8.dp)) {
        SectionTitle(shelf.title, palette)
        LazyRow(
            contentPadding = PaddingValues(horizontal = PAGE_GUTTER),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            items(shelf.items, key = { "${it.browseId}:${it.videoId}:${it.title}" }) { item ->
                Column(
                    modifier = Modifier.width(SHELF_CARD_WIDTH).clip(RoundedCornerShape(10.dp)).combinedClickable(
                        onClick = { onItemClick(item) },
                        onLongClick = onItemLongPress?.let { callback -> { callback(item) } },
                    ),
                ) {
                    AsyncImage(
                        model = item.thumbnailUrl?.artworkAt(CARD_ART_PX),
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(10.dp)).background(palette.elevated),
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(item.title, color = palette.onBackground, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(item.subtitle, color = palette.onBackgroundVariant, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
