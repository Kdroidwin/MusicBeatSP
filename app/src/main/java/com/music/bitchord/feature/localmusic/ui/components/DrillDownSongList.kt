package com.music.bitchord.feature.localmusic.ui.components

import android.os.Build
import android.net.Uri
import android.graphics.Color as AndroidColor
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import com.music.bitchord.ui.utils.debouncedCombinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Reorder
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.ui.graphics.Brush
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.zIndex
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.transformations
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.delay
import java.util.Locale
import com.music.bitchord.R
import com.music.bitchord.data.model.CARD_ART_PX
import com.music.bitchord.data.model.HEADER_ART_PX
import com.music.bitchord.data.model.ROW_ART_PX
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.artworkAt
import com.music.bitchord.data.model.durationMillis
import com.music.bitchord.data.model.isSameTrackAs
import com.music.bitchord.data.settings.LibraryViewType
import com.music.bitchord.data.settings.SongSort
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.settings.AlbumDetailActionButton
import com.music.bitchord.data.settings.DEFAULT_PLAYLIST_DETAIL_ACTION_ORDER
import com.music.bitchord.data.settings.PlaylistDetailActionButton
import com.music.bitchord.data.settings.PlaylistArtworkVibrancy
import com.music.bitchord.data.settings.GridKind
import com.music.bitchord.data.canvas.ArtistSignature
import com.music.bitchord.data.canvas.ArtistSignatureRepository
import com.music.bitchord.data.canvas.AppleArtistLogoRepository
import com.music.bitchord.data.canvas.SignatureInkTransformation
import com.music.bitchord.feature.artistimage.data.ArtistPageModeStore
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.ui.components.FastScroller
import com.music.bitchord.ui.components.SectionIndexer
import com.music.bitchord.feature.artistimage.model.ArtistImage
import com.music.bitchord.feature.artistimage.data.ArtistArtworkStore
import com.music.bitchord.feature.library.ui.components.PlaylistLogoImage
import com.music.bitchord.feature.artistimage.util.ArtistSplitter
import com.music.bitchord.ui.components.ExplicitSongTitle
import com.music.bitchord.ui.components.SongArtworkImage
import com.music.bitchord.ui.components.PAGE_GUTTER
import com.music.bitchord.ui.components.GridTitleOnArt
import com.music.bitchord.ui.components.ScaledGridCells
import com.music.bitchord.ui.components.pinchToResizeGrid
import com.music.bitchord.ui.components.rememberCardCompact
import com.music.bitchord.ui.components.rememberGridColumns
import com.music.bitchord.ui.components.rememberGridTitleOverlay
import com.music.bitchord.ui.components.ROW_DIVIDER_INSET
import com.music.bitchord.ui.components.SongRow
import com.music.bitchord.ui.components.isGlassSupported
import com.music.bitchord.ui.components.liquidGlass
import com.music.bitchord.ui.components.thumbnailBorder
import com.music.bitchord.ui.icons.BitChordIcons
import com.music.bitchord.ui.theme.ArtworkPalette
import com.music.bitchord.ui.theme.pageBackgroundColor
import com.music.bitchord.ui.theme.rememberArtworkPalette
import com.music.bitchord.playback.LocalAudioHeaderPrefetcher
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.math.abs
import kotlin.math.roundToInt

/** Chooses the more legible monochrome foreground for the row surface. */
private fun Color.highContrastBlackOrWhite(): Color {
    val luminance = luminance()
    val blackContrast = (luminance + 0.05f) / 0.05f
    val whiteContrast = 1.05f / (luminance + 0.05f)
    return if (blackContrast >= whiteContrast) Color.Black else Color.White
}

@Composable
fun DrillDownHeader(
    label: String,
    artworkUrl: String?,
    songs: List<Song>,
    isArtist: Boolean = false,
    onBack: (() -> Unit)? = null,
    isPlaylist: Boolean = false,
    playlistLogoUrl: String? = null,
    fullScreenArtwork: Boolean = false,
    preserveArtworkAspectRatio: Boolean = false,
    showArtworkCollage: Boolean = false,
    artHeight: Dp? = null,
    palette: ArtworkPalette? = null,
    onArtistClick: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val artistSignature = rememberArtistSignature(label, isArtist, songs)
    val artistSlashSeparators by AppSettings.artistSlashSeparators.collectAsStateWithLifecycle()
    val artists = remember(songs, artistSlashSeparators) {
        songs.asSequence()
            .flatMap { ArtistSplitter.split(it.artist, artistSlashSeparators).asSequence() }
            .filterNot { name ->
                name.equals("unknown artist", ignoreCase = true) ||
                    name.equals("<unknown>", ignoreCase = true) ||
                    name.equals("various artists", ignoreCase = true)
            }
            .distinctBy { it.lowercase(Locale.ROOT) }
            .toList()
    }
    if (fullScreenArtwork && artHeight != null && palette != null) {
        FullScreenCollectionHeader(
            label = label,
            songs = songs,
            isPlaylist = isPlaylist || label.equals("Favorites", ignoreCase = true) || artworkUrl == "favorites",
            playlistLogoUrl = playlistLogoUrl,
            isArtist = isArtist,
            artistSignature = artistSignature,
            artHeight = artHeight,
            palette = palette,
            artists = artists,
            onArtistClick = onArtistClick,
            modifier = modifier,
        )
    } else {
        CompactDrillDownHeader(
            label = label,
            artworkUrl = artworkUrl,
            songs = songs,
            isArtist = isArtist,
            artistSignature = artistSignature,
            onBack = onBack,
            isPlaylist = isPlaylist,
            playlistLogoUrl = playlistLogoUrl,
            artists = artists,
            onArtistClick = onArtistClick,
            preserveArtworkAspectRatio = preserveArtworkAspectRatio,
            showArtworkCollage = showArtworkCollage,
            modifier = modifier,
        )
    }
}

@Composable
private fun rememberArtistSignature(label: String, isArtist: Boolean, songs: List<Song>): ArtistSignature? {
    val enabled by AppSettings.signatureApiEnabled.collectAsStateWithLifecycle()
    val baseUrl by AppSettings.signatureApiUrl.collectAsStateWithLifecycle()
    val signatureUpdates by ArtistSignatureRepository.updates.collectAsStateWithLifecycle()
    val appleUpdates by AppleArtistLogoRepository.updates.collectAsStateWithLifecycle()
    val artworkUris by ArtistArtworkStore.imageUris.collectAsStateWithLifecycle()
    val hiddenSignatures by ArtistArtworkStore.hiddenSignatures.collectAsStateWithLifecycle()
    val localOnlyArtistNames by ArtistPageModeStore.localOnlyArtistNames.collectAsStateWithLifecycle()
    val effectiveBase = remember(enabled, baseUrl) {
        ArtistSignatureRepository.effectiveBaseUrl(enabled, baseUrl)
    }
    val identity = remember(label) { label.trim().replace(Regex("\\s+"), " ").lowercase(Locale.ROOT) }
    val localOnly = identity in localOnlyArtistNames
    val signatureHidden = remember(label, isArtist, hiddenSignatures) {
        isArtist && ArtistArtworkStore.isSignatureHiddenForLibraryArtist(label)
    }
    val localImage = remember(label, isArtist, artworkUris, signatureHidden) {
        if (isArtist && !signatureHidden) {
            ArtistArtworkStore.signatureImageUriForLibraryArtist(label, artworkUris)
        } else null
    }
    var signature by remember(label, isArtist, effectiveBase, localImage, enabled, localOnly, signatureHidden) {
        mutableStateOf(
            if (signatureHidden) null
                else localImage?.let { ArtistSignature(it, aspect = 3f, preserveOriginalColors = true) }
                ?: if (enabled && !localOnly) {
                    AppleArtistLogoRepository.cached(label)?.let { logo ->
                        ArtistSignature(
                            logo.imageUrl,
                            logo.aspect.coerceIn(1f, 12f),
                            "png",
                            true,
                            logo.backgroundArgb,
                        )
                    } ?: ArtistSignatureRepository.cached(label, effectiveBase)
                } else null,
        )
    }
    LaunchedEffect(label, isArtist, songs, effectiveBase, enabled, localImage, localOnly, signatureHidden, signatureUpdates, appleUpdates) {
        signature = if (!signatureHidden) localImage?.let { ArtistSignature(it, aspect = 3f, preserveOriginalColors = true) } else null
        if (!isArtist || localImage != null || localOnly || !enabled || signatureHidden) return@LaunchedEffect

        // Use an exact Apple artist name directly when it is the sole result;
        // same-name candidates still need a local title match to disambiguate.
        val titles = songs.map { it.title }.filter(String::isNotBlank).distinct()
        val appleLogo = AppleArtistLogoRepository.logoFor(label, titles)
        signature = appleLogo?.let {
            ArtistSignature(
                it.imageUrl,
                it.aspect.coerceIn(1f, 12f),
                "png",
                true,
                it.backgroundArgb,
            )
        }
        if (signature != null) return@LaunchedEffect
        if (effectiveBase != null) {
            signature = ArtistSignatureRepository.cached(label, effectiveBase)
                ?: ArtistSignatureRepository.signatureFor(label, effectiveBase)
        }
    }
    return signature.takeIf { isArtist }
}

@Composable
private fun ArtistSignatureImage(signature: ArtistSignature?, modifier: Modifier = Modifier) {
    if (signature == null) return
    val context = LocalContext.current
    val isVector = signature.format == "svg"
    val model = remember(signature.imageUrl, signature.format, context) {
        ImageRequest.Builder(context)
            .data(signature.imageUrl)
            .apply { if (!isVector && !signature.preserveOriginalColors) transformations(SignatureInkTransformation) }
            .build()
    }
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val imageHeight = (maxWidth / signature.aspect.coerceIn(1f, 12f)).coerceIn(42.dp, 116.dp)
        AsyncImage(
            model = model,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            colorFilter = if (isVector && !signature.preserveOriginalColors) ColorFilter.tint(Color.White) else null,
            modifier = Modifier
                .fillMaxWidth()
                .height(imageHeight)
                .background(
                    signature.backgroundArgb?.let(::Color)
                        ?: if (signature.preserveOriginalColors) Color.Transparent
                        else if (isVector) Color.White else Color.Black,
                    RoundedCornerShape(8.dp),
                )
                .padding(4.dp),
        )
    }
}

@Composable
private fun CompactDrillDownHeader(
    label: String,
    artworkUrl: String?,
    songs: List<Song>,
    isArtist: Boolean,
    artistSignature: ArtistSignature?,
    onBack: (() -> Unit)?,
    isPlaylist: Boolean,
    playlistLogoUrl: String?,
    artists: List<String>,
    onArtistClick: ((String) -> Unit)?,
    preserveArtworkAspectRatio: Boolean,
    showArtworkCollage: Boolean,
    modifier: Modifier,
) {
    val artistDeezerArtworkEnabled by AppSettings.artistDeezerArtworkEnabled.collectAsStateWithLifecycle()
    val playlistTitleNoWrap by AppSettings.playlistDetailTitleNoWrap.collectAsStateWithLifecycle()
    val artistArtworkUris by ArtistArtworkStore.imageUris.collectAsStateWithLifecycle()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = PAGE_GUTTER, end = PAGE_GUTTER, top = 8.dp, bottom = 12.dp),
    ) {
        val shape = if (isArtist) CircleShape else RoundedCornerShape(16.dp)
        val isFavorites = label.equals("Favorites", ignoreCase = true) || artworkUrl == "favorites"

        Box(
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .size(188.dp)
                .clip(shape)
                .background(
                    if (isFavorites) {
                        Brush.linearGradient(
                            colors = listOf(
                                Color(0xFFE91E63),
                                Color(0xFF8E24AA),
                                Color(0xFF3F51B5),
                            ),
                        )
                    } else {
                        Brush.linearGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.secondaryContainer,
                                MaterialTheme.colorScheme.secondaryContainer,
                            ),
                        )
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (isFavorites) {
                Icon(
                    imageVector = BitChordIcons.HeartFilled,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.95f),
                    modifier = Modifier.size(76.dp),
                )
            } else if (showArtworkCollage) {
                val artworkTiles = remember(songs) {
                    songs.take(4).mapNotNull { it.artworkAt(CARD_ART_PX) }
                }
                artworkTiles.forEachIndexed { index, imageUrl ->
                    val tileAlignment = when (index) {
                        0 -> Alignment.TopStart
                        1 -> Alignment.TopEnd
                        2 -> Alignment.BottomStart
                        else -> Alignment.BottomEnd
                    }
                    AsyncImage(
                        model = imageUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .align(tileAlignment)
                            .fillMaxWidth(0.5f)
                            .aspectRatio(1f),
                    )
                }
            } else {
                Icon(
                    imageVector = if (isArtist) Icons.Rounded.Person else Icons.Rounded.Album,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(64.dp),
                )
                val imageModel: Any? = if (isArtist) {
                    val customArtworkUrl = ArtistArtworkStore.imageUriFor(label, artistArtworkUris)
                    remember(label, artworkUrl, artistDeezerArtworkEnabled, customArtworkUrl) {
                        ArtistImage(
                            name = label,
                            fallbackUrl = artworkUrl ?: songs.firstNotNullOfOrNull { it.thumbnailUrl },
                            isLarge = true,
                            allowOnlineLookup = artistDeezerArtworkEnabled,
                            customArtworkUrl = customArtworkUrl,
                        )
                    }
                } else {
                    (artworkUrl ?: songs.firstNotNullOfOrNull { it.thumbnailUrl })?.artworkAt(CARD_ART_PX)
                }

                if (imageModel != null) {
                    AsyncImage(
                        model = imageModel,
                        contentDescription = null,
                        contentScale = if (preserveArtworkAspectRatio) ContentScale.Fit else ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(shape)
                            .then(if (isArtist) Modifier.thumbnailBorder(shape) else Modifier),
                    )
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        if (isArtist && artistSignature != null) {
            ArtistSignatureImage(
                signature = artistSignature,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
        } else if (isPlaylist && !playlistLogoUrl.isNullOrBlank()) {
            PlaylistLogoImage(
                name = label,
                logoUrl = playlistLogoUrl,
                modifier = Modifier.fillMaxWidth().padding(horizontal = PAGE_GUTTER),
            )
        } else {
            PlaylistDetailTitle(
                title = label,
                noAutomaticWrap = isPlaylist && playlistTitleNoWrap,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.fillMaxWidth().padding(horizontal = PAGE_GUTTER),
            )
        }
        if (!isArtist && onArtistClick != null && artists.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            ArtistCreditLinks(
                artists = artists,
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.titleMedium,
                onArtistClick = onArtistClick,
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = buildString {
                if (isArtist) append("Artist · ")
                append(pluralStringResource(R.plurals.track_count_plural, songs.size, songs.size))
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

private const val COLLECTION_ART_RATIO = 0.92f
private val COLLECTION_HEADER_DROP = 44.dp

@Composable
private fun FullScreenCollectionHeader(
    label: String,
    songs: List<Song>,
    isPlaylist: Boolean,
    isArtist: Boolean,
    playlistLogoUrl: String?,
    artistSignature: ArtistSignature?,
    artHeight: Dp,
    palette: ArtworkPalette,
    artists: List<String>,
    onArtistClick: ((String) -> Unit)?,
    modifier: Modifier,
) {
    val playlistTitleNoWrap by AppSettings.playlistDetailTitleNoWrap.collectAsStateWithLifecycle()
    val totalMinutes = remember(songs) {
        songs.sumOf { it.durationMillis().coerceAtLeast(0L) } / 60_000L
    }
    val duration = when {
        totalMinutes >= 60L -> stringResource(
            R.string.collection_duration_hours_minutes,
            (totalMinutes / 60L).toInt(),
            (totalMinutes % 60L).toInt(),
        )
        totalMinutes > 0L -> stringResource(R.string.collection_duration_minutes, totalMinutes.toInt())
        else -> null
    }
    val kind = stringResource(if (isPlaylist) R.string.playlist else R.string.album)
    val count = pluralStringResource(R.plurals.track_count_plural, songs.size, songs.size)
    val metadata = listOfNotNull(kind, count, duration).joinToString(" · ")

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(artHeight + COLLECTION_HEADER_DROP),
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(start = PAGE_GUTTER + 8.dp, end = PAGE_GUTTER + 8.dp, bottom = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (isArtist && artistSignature != null) {
                ArtistSignatureImage(artistSignature, Modifier.padding(bottom = 4.dp))
            } else if (isPlaylist && !playlistLogoUrl.isNullOrBlank()) {
                PlaylistLogoImage(
                    name = label,
                    logoUrl = playlistLogoUrl,
                    maxLogoHeight = 88.dp,
                )
            } else {
                PlaylistDetailTitle(
                    title = label,
                    noAutomaticWrap = isPlaylist && playlistTitleNoWrap,
                    style = MaterialTheme.typography.headlineMedium,
                    color = palette.onBackground,
                )
            }
            if (artists.isNotEmpty()) {
                Spacer(Modifier.height(3.dp))
                ArtistCreditLinks(
                    artists = artists,
                    color = palette.accent,
                    style = MaterialTheme.typography.titleMedium,
                    onArtistClick = onArtistClick,
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = metadata,
                style = MaterialTheme.typography.labelLarge,
                color = palette.onBackgroundVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Keeps playlist names on one line when the no-wrap preference is enabled. */
@Composable
private fun PlaylistDetailTitle(
    title: String,
    noAutomaticWrap: Boolean,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
) {
    if (!noAutomaticWrap) {
        Text(
            text = title,
            modifier = modifier.fillMaxWidth(),
            style = style,
            color = color,
            textAlign = TextAlign.Center,
            maxLines = Int.MAX_VALUE,
            softWrap = true,
            overflow = TextOverflow.Clip,
        )
        return
    }

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val textMeasurer = rememberTextMeasurer()
        val availableWidthPx = constraints.maxWidth.takeUnless { it == Constraints.Infinity } ?: 0
        // Imported playlist names may carry real paragraph breaks. In this
        // mode the user asked for one uninterrupted line, so remove the break
        // characters without inserting whitespace between the surrounding text.
        val singleLineTitle = remember(title) {
            title.split(Regex("\\r\\n|[\\r\\n\\u0085\\u2028\\u2029]"))
                .joinToString("") { it.trim() }
                .trim()
        }
        val singleLine = remember(singleLineTitle) { listOf(singleLineTitle) }
        val fitted = remember(singleLine, style, availableWidthPx, textMeasurer) {
            fitPlaylistDetailTitle(singleLine, style, availableWidthPx, textMeasurer)
        }
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            singleLine.forEachIndexed { index, line ->
                key(index) {
                    val scrollState = rememberScrollState()
                    Text(
                        text = line,
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (fitted.contentWidthsPx[index] > availableWidthPx) {
                                    Modifier.horizontalScroll(scrollState)
                                } else Modifier,
                            ),
                        style = fitted.style,
                        color = color,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip,
                    )
                }
            }
        }
    }
}

private data class FittedPlaylistTitle(val style: TextStyle, val contentWidthsPx: List<Int>)

private fun fitPlaylistDetailTitle(
    lines: List<String>,
    style: TextStyle,
    availableWidthPx: Int,
    textMeasurer: androidx.compose.ui.text.TextMeasurer,
): FittedPlaylistTitle {
    val originalSp = style.fontSize.value
    if (availableWidthPx <= 0 || !originalSp.isFinite() || originalSp <= MIN_PLAYLIST_DETAIL_TITLE_SP) {
        return FittedPlaylistTitle(style, lines.map { Int.MAX_VALUE })
    }

    fun widthsAt(sizeSp: Float): List<Int> = lines.map { line ->
        runCatching {
            textMeasurer.measure(
                text = line,
                style = style.copy(fontSize = sizeSp.sp),
                constraints = Constraints(maxWidth = Constraints.Infinity),
                maxLines = 1,
                softWrap = false,
            ).size.width
        }.getOrDefault(Int.MAX_VALUE)
    }

    val originalWidths = widthsAt(originalSp)
    if (originalWidths.all { it <= availableWidthPx }) return FittedPlaylistTitle(style, originalWidths)

    var low = MIN_PLAYLIST_DETAIL_TITLE_SP
    var high = originalSp
    repeat(14) {
        val candidate = (low + high) / 2f
        if (widthsAt(candidate).all { it <= availableWidthPx }) low = candidate else high = candidate
    }
    val fittedStyle = style.copy(fontSize = low.sp)
    return FittedPlaylistTitle(fittedStyle, widthsAt(low))
}

private const val MIN_PLAYLIST_DETAIL_TITLE_SP = 8f

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ArtistCreditLinks(
    artists: List<String>,
    color: Color,
    style: androidx.compose.ui.text.TextStyle,
    onArtistClick: ((String) -> Unit)?,
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        artists.forEachIndexed { index, artist ->
            Text(
                text = (if (index == 0) "" else ", ") + artist,
                style = style,
                color = color,
                textAlign = TextAlign.Center,
                maxLines = Int.MAX_VALUE,
                softWrap = true,
                overflow = TextOverflow.Clip,
                modifier = if (onArtistClick != null) {
                    Modifier.clickable { onArtistClick(artist) }
                } else {
                    Modifier
                },
            )
        }
    }
}

@Composable
private fun SongSort.localizedSortLabel(): String = when (this) {
    SongSort.DEFAULT -> stringResource(R.string.sort_default)
    SongSort.TITLE_ASC -> stringResource(R.string.sort_title_ascending)
    SongSort.TITLE_DESC -> stringResource(R.string.sort_title_descending)
    SongSort.DATE_ADDED_ASC -> stringResource(R.string.sort_date_added_oldest)
    SongSort.DATE_ADDED_DESC -> stringResource(R.string.sort_date_added)
    SongSort.DATE_MODIFIED -> stringResource(R.string.sort_date_modified)
    SongSort.RECENTLY_PLAYED -> stringResource(R.string.sort_recently_played)
    SongSort.MOST_PLAYED -> stringResource(R.string.sort_most_played)
}

@Composable
fun DrillDownActionRow(
    songs: List<Song>,
    isPlaylist: Boolean = false,
    isAlbum: Boolean = false,
    isCollectionDetail: Boolean = true,
    viewType: LibraryViewType? = null,
    onViewTypeToggle: (() -> Unit)? = null,
    onSongClick: (List<Song>, Int) -> Unit,
    onShuffle: (List<Song>) -> Unit,
    onMore: (() -> Unit)? = null,
    selectedSongSort: SongSort = SongSort.DEFAULT,
    onSortSongs: ((SongSort) -> Unit)? = null,
    onPlaylistPlaybackSettings: (() -> Unit)? = null,
    isSavedToLibrary: Boolean = false,
    onToggleLibrary: (() -> Unit)? = null,
    reorderEnabled: Boolean = false,
    onReorderToggle: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val whiteActionButtons by AppSettings.whiteCollectionActionButtons.collectAsStateWithLifecycle()
    val whitePlayButton by AppSettings.whiteCollectionPlayButton.collectAsStateWithLifecycle()
    val hidePlaylistPlayButtonLabel by AppSettings.hidePlaylistPlayButtonLabel.collectAsStateWithLifecycle()
    val playlistLiquidGlass by AppSettings.playlistDetailLiquidGlassButtons.collectAsStateWithLifecycle()
    val playlistPlayButtonScale by AppSettings.playlistDetailPlayButtonScale.collectAsStateWithLifecycle()
    val albumDetailPlayButtonScale by AppSettings.albumDetailPlayButtonScale.collectAsStateWithLifecycle()
    val albumDetailActionOrder by AppSettings.albumDetailActionOrder.collectAsStateWithLifecycle()
    val glassPlaylistActions = isPlaylist && playlistLiquidGlass && isGlassSupported()
    val playButtonScale = when {
        isPlaylist -> playlistPlayButtonScale.coerceIn(0.9f, 1.7f)
        isAlbum -> albumDetailPlayButtonScale.coerceIn(0.9f, 1.7f)
        else -> 1f
    }
    val enlargeCollectionPlay = (isPlaylist || isAlbum) && playButtonScale > 1f
    val showPlayLabel = (!isCollectionDetail || !hidePlaylistPlayButtonLabel) && !enlargeCollectionPlay
    val buttonBackground = when {
        whiteActionButtons -> Color.White
        isPlaylist -> Color.Black
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
    }
    val buttonBorder = when {
        whiteActionButtons -> Color.Transparent
        isPlaylist -> Color.White.copy(alpha = 0.08f)
        else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
    }
    val buttonContentColor = when {
        whiteActionButtons -> Color.Black
        isPlaylist -> Color.White
        else -> MaterialTheme.colorScheme.onSurface
    }
    val actionContentColor = if (glassPlaylistActions) Color.White else buttonContentColor
    val playButtonBackground = if (isCollectionDetail && whitePlayButton) Color.White else buttonBackground
    val playButtonBorder = if (isCollectionDetail && whitePlayButton) Color.Transparent else buttonBorder
    val playButtonContentColor = if (isCollectionDetail && whitePlayButton) Color.Black else buttonContentColor
    val configuredActionOrder by AppSettings.playlistDetailActionOrder.collectAsStateWithLifecycle()
    val actionOrder: List<PlaylistDetailActionButton> = when {
        isPlaylist -> configuredActionOrder
        isAlbum -> albumDetailActionOrder.map { PlaylistDetailActionButton.valueOf(it.name) }
        else -> DEFAULT_PLAYLIST_DETAIL_ACTION_ORDER
    }

    @Composable
    fun actionSurface(shape: androidx.compose.ui.graphics.Shape, borderColor: Color): Modifier =
        if (glassPlaylistActions && shape == CircleShape) {
            Modifier.liquidGlass(CircleShape).border(0.5.dp, borderColor, CircleShape)
        } else {
            Modifier.background(buttonBackground, shape).border(0.5.dp, borderColor, shape)
        }

    @Composable
    fun RoundAction(icon: androidx.compose.ui.graphics.vector.ImageVector, description: String, onClick: () -> Unit) {
        Box(
            modifier = Modifier.size(50.dp).clip(CircleShape)
                .then(actionSurface(CircleShape, buttonBorder)).clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = description, tint = actionContentColor, modifier = Modifier.size(if (glassPlaylistActions) 22.dp else 20.dp))
        }
    }

    @Composable
    fun ShuffleAction() {
        Box(
            modifier = Modifier.size(50.dp).clip(CircleShape)
                .then(actionSurface(CircleShape, buttonBorder))
                .clickable { if (songs.isNotEmpty()) onShuffle(songs) },
            contentAlignment = Alignment.Center,
        ) {
            Icon(BitChordIcons.Shuffle, stringResource(R.string.shuffle), tint = actionContentColor, modifier = Modifier.size(if (glassPlaylistActions) 22.dp else 18.dp))
        }
    }

    @Composable
    fun PlayAction() {
        val playDiameter = (50f * playButtonScale).dp
        val glassPlayBorder = Color.White.copy(alpha = 0.48f)
        Row(
            modifier = Modifier.height(playDiameter)
                .then(if (enlargeCollectionPlay && !showPlayLabel) Modifier.width(playDiameter) else Modifier.widthIn(min = playDiameter))
                .clip(CircleShape)
                .then(
                    if (glassPlaylistActions) {
                        Modifier.liquidGlass(CircleShape)
                            .background(Color.White.copy(alpha = 0.08f), CircleShape)
                            .border(0.8.dp, glassPlayBorder, CircleShape)
                    } else {
                        Modifier.background(playButtonBackground, CircleShape)
                            .border(0.5.dp, playButtonBorder, CircleShape)
                    },
                )
                .clickable { if (songs.isNotEmpty()) onSongClick(songs, 0) }
                .padding(horizontal = (if (showPlayLabel) 28f else 8f).times(playButtonScale).dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(BitChordIcons.Play, if (showPlayLabel) null else stringResource(R.string.play), tint = if (glassPlaylistActions) Color.White else playButtonContentColor, modifier = Modifier.size((18f * playButtonScale).dp))
            if (showPlayLabel) Spacer(Modifier.width(6.dp))
            if (showPlayLabel) Text(stringResource(R.string.play), style = MaterialTheme.typography.titleMedium, color = if (glassPlaylistActions) Color.White else playButtonContentColor)
        }
    }

    @Composable
    fun ReorderAction() {
        Box(
            modifier = Modifier.size(50.dp).clip(CircleShape)
                .then(
                    actionSurface(
                        CircleShape,
                        if (reorderEnabled) MaterialTheme.colorScheme.primary.copy(alpha = 0.38f) else buttonBorder,
                    ).then(
                        if (reorderEnabled) Modifier.background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f), CircleShape)
                        else Modifier,
                    ),
                )
                .clickable { onReorderToggle?.invoke() },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Reorder, stringResource(R.string.toggle_playlist_reorder), tint = if (reorderEnabled) MaterialTheme.colorScheme.primary else actionContentColor, modifier = Modifier.size(20.dp))
        }
    }

    @Composable
    fun SaveAction() {
        Box(
            modifier = Modifier.size(50.dp).clip(CircleShape)
                .then(actionSurface(CircleShape, buttonBorder)).clickable { onToggleLibrary?.invoke() },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (isSavedToLibrary) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkAdd,
                stringResource(if (isSavedToLibrary) R.string.remove_from_library else R.string.add_to_library),
                tint = actionContentColor,
                modifier = Modifier.size(20.dp),
            )
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = PAGE_GUTTER, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        actionOrder.forEach { action ->
            when (action) {
                PlaylistDetailActionButton.SHUFFLE -> ShuffleAction()
                PlaylistDetailActionButton.PLAY -> PlayAction()
                PlaylistDetailActionButton.VIEW_TYPE -> if (onViewTypeToggle != null && viewType != null) {
                    RoundAction(
                        icon = if (viewType == LibraryViewType.GRID) BitChordIcons.ListView else BitChordIcons.GridView,
                        description = stringResource(if (viewType == LibraryViewType.GRID) R.string.switch_to_list_view else R.string.switch_to_grid_view),
                        onClick = onViewTypeToggle,
                    )
                }
                PlaylistDetailActionButton.REORDER -> if (onReorderToggle != null) ReorderAction()
                PlaylistDetailActionButton.SAVE_TO_LIBRARY -> if (onToggleLibrary != null) SaveAction()
                PlaylistDetailActionButton.PLAYBACK_SETTINGS -> if (onPlaylistPlaybackSettings != null) {
                    RoundAction(Icons.Rounded.Tune, stringResource(R.string.playlist_playback_settings), onPlaylistPlaybackSettings)
                }
                PlaylistDetailActionButton.MORE -> if (onMore != null) {
                    RoundAction(Icons.Rounded.MoreHoriz, stringResource(R.string.more), onMore)
                }
            }
        }
        if (onSortSongs != null) {
            var sortMenuOpen by remember { mutableStateOf(false) }
            Box {
                RoundAction(Icons.AutoMirrored.Rounded.Sort, stringResource(R.string.sort_songs)) {
                    sortMenuOpen = true
                }
                DropdownMenu(expanded = sortMenuOpen, onDismissRequest = { sortMenuOpen = false }) {
                    SongSort.entries.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option.localizedSortLabel()) },
                            trailingIcon = if (selectedSongSort == option) {
                                { Icon(Icons.Rounded.Check, stringResource(R.string.selected)) }
                            } else null,
                            onClick = {
                                sortMenuOpen = false
                                onSortSongs(option)
                            },
                        )
                    }
                }
            }
        }
    }
    Spacer(Modifier.height(4.dp))
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SongGridCard(
    song: Song,
    preserveArtworkAspectRatio: Boolean = false,
    hideUnknownArtistLine: Boolean = false,
    selected: Boolean = false,
    isCurrent: Boolean = false,
    onClick: () -> Unit,
    onLongPress: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val cardCompact = rememberCardCompact()
    val titleOverlay = rememberGridTitleOverlay()
    val artistLabel = song.artist.ifBlank { stringResource(R.string.unknown_artist) }
    val showArtist = !(hideUnknownArtistLine && song.artist.trim().equals("<unknown>", ignoreCase = true))
    Column(
        modifier = modifier
            .then(cardCompact.measure)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else Color.Transparent)
            .debouncedCombinedClickable(onClick = onClick, onLongClick = onLongPress)
            .padding(4.dp),
    ) {
        val shape = RoundedCornerShape(12.dp)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(shape)
                .thumbnailBorder(shape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(36.dp),
            )
            SongArtworkImage(
                song = song,
                artworkPx = CARD_ART_PX,
                contentScale = if (preserveArtworkAspectRatio) ContentScale.Fit else ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            if (isCurrent) {
                Icon(
                    Icons.Rounded.GraphicEq,
                    contentDescription = stringResource(R.string.now_playing),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp),
                )
            }
            if (titleOverlay) {
                GridTitleOnArt(
                    title = song.title,
                    subtitle = artistLabel.takeIf { showArtist },
                    tileWidth = cardCompact.width,
                    explicit = song.isExplicit == true,
                )
            }
        }
        if (!titleOverlay) {
            Spacer(Modifier.height(if (cardCompact.compact) 4.dp else 8.dp))
            ExplicitSongTitle(
                song = song,
                style = if (cardCompact.compact) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            if (showArtist && !cardCompact.compact) {
                Text(
                    text = artistLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun DrillDownSongList(
    label: String,
    artworkUrl: String?,
    songs: List<Song>,
    isArtist: Boolean = false,
    viewType: LibraryViewType = LibraryViewType.LIST,
    onViewTypeToggle: (() -> Unit)? = null,
    selectedSongSort: SongSort = SongSort.DEFAULT,
    onSortSongs: ((SongSort) -> Unit)? = null,
    selectedIds: Set<String> = emptySet(),
    selectionMode: Boolean = false,
    onSelectionToggle: ((Song) -> Unit)? = null,
    selectionToolbar: (@Composable (Color) -> Unit)? = null,
    currentSong: Song? = null,
    isPlaying: Boolean = false,
    onSongClick: (List<Song>, Int) -> Unit,
    onSongLongPress: (Song) -> Unit,
    onSongMore: ((Song) -> Unit)? = null,
    onSongSwipe: (Song) -> Unit,
    onShuffle: (List<Song>) -> Unit,
    onMore: (() -> Unit)? = null,
    onArtistClick: ((String) -> Unit)? = null,
    onPlaylistPlaybackSettings: (() -> Unit)? = null,
    isSavedToLibrary: Boolean = false,
    onToggleLibrary: (() -> Unit)? = null,
    isPlaylist: Boolean = false,
    isAlbum: Boolean = false,
    playlistLogoUrl: String? = null,
    isCollectionDetail: Boolean = true,
    prefetchLocalPlaylistAudio: Boolean = false,
    showHistoryArtworkCollage: Boolean = false,
    showArtworkInList: Boolean = false,
    showCollectionArtworkInList: Boolean = false,
    fullScreenArtwork: Boolean = false,
    playlistArtworkRefreshRequested: Boolean = false,
    playlistArtworkRefreshKey: Long = 0L,
    onPlaylistArtworkRefreshComplete: (() -> Unit)? = null,
    preserveArtworkAspectRatioInCollections: Boolean = false,
    reorderEnabled: Boolean = false,
    onReorderToggle: (() -> Unit)? = null,
    onReorderComplete: ((List<Song>) -> Unit)? = null,
    onBack: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    songDropdownMenu: (@Composable (Song) -> Unit)? = null,
    onArtworkPaletteChanged: ((ArtworkPalette?) -> Unit)? = null,
    onRootListScrollChanged: ((Boolean) -> Unit)? = null,
    onRootListScrollOffsetChanged: ((Float) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val prefetchContext = LocalContext.current.applicationContext
    val shouldPrefetchSongArtwork = viewType == LibraryViewType.GRID || showArtworkInList || showCollectionArtworkInList
    val songArtworkSizePx = if (viewType == LibraryViewType.GRID) CARD_ART_PX else ROW_ART_PX
    val folderArtworkFallbackMode by AppSettings.folderArtworkFallbackMode.collectAsStateWithLifecycle()
    val hideUnknownPlaylistArtist by AppSettings.hideUnknownPlaylistArtist.collectAsStateWithLifecycle()
    val playlistDetailUseCustomLogo by AppSettings.playlistDetailUseCustomLogo.collectAsStateWithLifecycle()
    val detailPlaylistLogoUrl = playlistLogoUrl.takeIf { isPlaylist && playlistDetailUseCustomLogo }
    val artworkRequestPx = if (fullScreenArtwork) FULL_SCREEN_COLLECTION_ART_PX else HEADER_ART_PX
    val selectionArtworkUrl = remember(artworkUrl, songs, artworkRequestPx, folderArtworkFallbackMode) {
        artworkUrl
            ?.takeIf { it.isNotBlank() && it != "favorites" }
            ?.artworkAt(artworkRequestPx)
            ?: songs.firstNotNullOfOrNull { it.collectionArtworkAt(artworkRequestPx) }
    }
    // The playlist/album card has usually already loaded its original thumbnail.
    // Keep it visible while the larger full-screen rendition is fetched.
    val previewArtworkUrl = if (fullScreenArtwork) {
        artworkUrl?.takeIf { it.isNotBlank() && it != "favorites" }?.artworkAt(CARD_ART_PX)
            ?: songs.firstNotNullOfOrNull { it.collectionArtworkAt(CARD_ART_PX) }
    } else null
    val pageArtworkUrl = selectionArtworkUrl.takeIf { fullScreenArtwork }
    val artworkPalette = rememberArtworkPalette(
        imageUrl = selectionArtworkUrl,
        // Read the same rendition used by the list rows. A higher-resolution
        // page cover can otherwise produce a different edge sample and make
        // the background jump even though the visible artwork is identical.
        artPx = CARD_ART_PX,
    )
    val playlistArtworkVibrancy by AppSettings.playlistArtworkVibrancy.collectAsStateWithLifecycle()
    val displayArtworkPalette = remember(artworkPalette, playlistArtworkVibrancy, isPlaylist) {
        if (!isPlaylist) artworkPalette else {
            if (playlistArtworkVibrancy == PlaylistArtworkVibrancy.WIDGET_4X1) {
                val widgetForeground = artworkPalette.widget4x1Foreground
                artworkPalette.copy(
                    background = artworkPalette.widget4x1Surface,
                    wash = artworkPalette.widget4x1Surface,
                    elevated = artworkPalette.widget4x1Surface,
                    accent = artworkPalette.widget4x1Accent,
                    onBackground = widgetForeground,
                    onBackgroundVariant = widgetForeground.copy(alpha = 0.80f),
                    divider = widgetForeground.copy(alpha = 0.12f),
                )
            } else {
            val saturationBoost = when (playlistArtworkVibrancy) {
                PlaylistArtworkVibrancy.SUBTLE -> 0.02f
                PlaylistArtworkVibrancy.MEDIUM -> 0.12f
                PlaylistArtworkVibrancy.VIVID -> 0.25f
                PlaylistArtworkVibrancy.MORE_VIVID -> 0.25f
                PlaylistArtworkVibrancy.WIDGET_4X1 -> 0f
            }
            fun vividColor(color: Color): Color = if (playlistArtworkVibrancy == PlaylistArtworkVibrancy.MORE_VIVID) {
                color.withMoreVividWarmAndGreenTones()
            } else {
                color.withSaturationBoost(saturationBoost)
            }
            artworkPalette.copy(
                background = vividColor(artworkPalette.background),
                wash = vividColor(artworkPalette.wash),
                elevated = vividColor(artworkPalette.elevated),
                accent = vividColor(artworkPalette.accent),
            )
            }
        }
    }
    val collectionRainbowBackdropEnabled by AppSettings.collectionQueueRainbowBackdrop.collectAsStateWithLifecycle()
    val collectionArtworkRuns = if (
        collectionRainbowBackdropEnabled && isCollectionDetail
    ) {
        rememberCollectionArtworkRuns(songs)
    } else {
        emptyList()
    }
    val collectionBackdropBaseColor = if (fullScreenArtwork) {
        displayArtworkPalette.wash
    } else {
        MaterialTheme.colorScheme.background
    }
    SideEffect {
        onArtworkPaletteChanged?.invoke(displayArtworkPalette.takeIf { fullScreenArtwork })
    }
    // Detail pages draw their artwork behind the translucent app bar. Keep the
    // normal top inset for every other list, but let eligible collection art
    // begin at the top edge so it fills the space underneath that bar.
    val pageContentPadding = if (fullScreenArtwork) {
        PaddingValues(bottom = contentPadding.calculateBottomPadding())
    } else {
        contentPadding
    }
    // Release pages in BitChord leave rows transparent so the artwork-derived
    // wash continues behind the track list instead of snapping back to black.
    val rowBackground = if (fullScreenArtwork || collectionArtworkRuns.size > 1) {
        Color.Transparent
    } else {
        MaterialTheme.colorScheme.background
    }
    val rowSubtitleColor = if (fullScreenArtwork) {
        displayArtworkPalette.onBackgroundVariant
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val rowAccent = if (fullScreenArtwork) displayArtworkPalette.accent else MaterialTheme.colorScheme.primary
    val rowDividerColor = if (fullScreenArtwork) {
        displayArtworkPalette.divider
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    }
    val selectionToolbarBackground = displayArtworkPalette.wash
    val selectionToolbarContentColor = selectionToolbarBackground.highContrastBlackOrWhite()
    val rootListScrollCallback = rememberUpdatedState(onRootListScrollChanged)
    val rootListScrollOffsetCallback = rememberUpdatedState(onRootListScrollOffsetChanged)
    val rootListScrollThresholdPx = with(LocalDensity.current) { 32.dp.toPx() }
    val collectionHeaderItemCount = 1 + (if (!selectionMode) 1 else 0) + (if (selectionToolbar != null) 1 else 0)
    val collectionColorTransitionHalfHeightPx = with(LocalDensity.current) {
        COLLECTION_COLOR_TRANSITION_HALF_HEIGHT.dp.toPx()
    }

    if (viewType == LibraryViewType.GRID) {
        val gridState = rememberLazyGridState()
        if (shouldPrefetchSongArtwork) {
            val artworkModels = remember(songs, songArtworkSizePx, folderArtworkFallbackMode) {
                songs.map { it.artworkAt(songArtworkSizePx) }
            }
            PrefetchArtworkAhead(
                state = gridState,
                models = artworkModels,
                headerCount = collectionHeaderItemCount,
                sizePx = songArtworkSizePx,
            )
        }
        if (prefetchLocalPlaylistAudio) {
            LaunchedEffect(prefetchContext, gridState, songs, collectionHeaderItemCount) {
                snapshotFlow {
                    val visibleIndexes = gridState.layoutInfo.visibleItemsInfo
                        .asSequence()
                        .map { it.index - collectionHeaderItemCount }
                        .filter { it in songs.indices }
                        .toList()
                    (listOfNotNull(0.takeIf { songs.isNotEmpty() }) + visibleIndexes)
                        .distinct()
                        .filter { index -> songs.getOrNull(index)?.let(LocalAudioHeaderPrefetcher::canPrefetch) == true }
                        .take(LocalAudioHeaderPrefetcher.MAX_TRACKS_PER_PASS)
                }
                    .distinctUntilChanged()
                    .collectLatest { indexes ->
                        delay(300L)
                        LocalAudioHeaderPrefetcher.prefetch(
                            prefetchContext,
                            indexes.mapNotNull(songs::getOrNull),
                        )
                    }
            }
        }
        LaunchedEffect(gridState, rootListScrollThresholdPx) {
            snapshotFlow {
                gridState.firstVisibleItemIndex > 0 ||
                    gridState.firstVisibleItemScrollOffset > rootListScrollThresholdPx
            }
                .distinctUntilChanged()
                .collect { rootListScrollCallback.value?.invoke(it) }
        }
        LaunchedEffect(gridState) {
            snapshotFlow {
                if (gridState.firstVisibleItemIndex > 0) Float.POSITIVE_INFINITY
                else gridState.firstVisibleItemScrollOffset.toFloat()
            }
                .distinctUntilChanged()
                .collect { rootListScrollOffsetCallback.value?.invoke(it) }
        }
        BoxWithConstraints(
            modifier = modifier
                .fillMaxSize()
                .background(if (fullScreenArtwork) displayArtworkPalette.wash else pageBackgroundColor()),
        ) {
            val artHeight = (maxWidth / COLLECTION_ART_RATIO).coerceAtMost(maxHeight * 0.6f)
            val artHeightPx = with(LocalDensity.current) { artHeight.toPx() }
            if (collectionArtworkRuns.size > 1) {
                CollectionArtworkGradientBackdrop(
                    artworkRuns = collectionArtworkRuns,
                    initialColor = collectionBackdropBaseColor,
                    fallbackColor = collectionBackdropBaseColor,
                    transitionHalfHeightPx = collectionColorTransitionHalfHeightPx,
                    visibleRowsProvider = {
                        gridState.layoutInfo.visibleItemsInfo.mapNotNull { item ->
                            val trackIndex = item.index - collectionHeaderItemCount
                            if (trackIndex !in songs.indices) return@mapNotNull null
                            CollectionVisibleTrackRow(
                                trackIndex = trackIndex,
                                top = item.offset.y,
                                bottom = item.offset.y + item.size.height,
                            )
                        }
                    },
                )
            }
            if (fullScreenArtwork) {
                CollectionPageBackground(
                    imageUrl = pageArtworkUrl,
                    previewImageUrl = previewArtworkUrl,
                    palette = displayArtworkPalette,
                    artHeight = artHeight,
                    isPlaylist = isPlaylist,
                    refreshRequested = playlistArtworkRefreshRequested,
                    refreshKey = playlistArtworkRefreshKey,
                    onRefreshComplete = onPlaylistArtworkRefreshComplete,
                    artTopPx = {
                        if (gridState.firstVisibleItemIndex == 0) {
                            -gridState.firstVisibleItemScrollOffset.toFloat()
                        } else {
                            -artHeightPx * 2f
                        }
                    },
                )
            }
            val gridColumns = rememberGridColumns(GridKind.COLLECTION_SONGS)
            LazyVerticalGrid(
                columns = ScaledGridCells(gridColumns),
                state = gridState,
                modifier = Modifier.fillMaxSize().pinchToResizeGrid(GridKind.COLLECTION_SONGS, gridColumns),
                contentPadding = PaddingValues(
                    start = PAGE_GUTTER,
                    end = PAGE_GUTTER,
                    top = pageContentPadding.calculateTopPadding(),
                    bottom = pageContentPadding.calculateBottomPadding() + 8.dp,
                ),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    DrillDownHeader(
                        label = label,
                        artworkUrl = artworkUrl,
                        songs = songs,
                        isArtist = isArtist,
                        onBack = onBack,
                        isPlaylist = isPlaylist,
                        playlistLogoUrl = detailPlaylistLogoUrl,
                        showArtworkCollage = showHistoryArtworkCollage,
                        fullScreenArtwork = fullScreenArtwork,
                        preserveArtworkAspectRatio = preserveArtworkAspectRatioInCollections && !isArtist,
                        artHeight = artHeight,
                        palette = displayArtworkPalette,
                        onArtistClick = onArtistClick,
                    )
                }
                if (!selectionMode) item(span = { GridItemSpan(maxLineSpan) }) {
                    DrillDownActionRow(
                        songs = songs,
                        isPlaylist = isPlaylist,
                        isAlbum = isAlbum,
                        isCollectionDetail = isCollectionDetail,
                        viewType = viewType,
                        onViewTypeToggle = onViewTypeToggle,
                        selectedSongSort = selectedSongSort,
                        onSortSongs = onSortSongs,
                        onSongClick = onSongClick,
                        onShuffle = onShuffle,
                        onMore = onMore,
                        onPlaylistPlaybackSettings = onPlaylistPlaybackSettings,
                        isSavedToLibrary = isSavedToLibrary,
                        onToggleLibrary = onToggleLibrary,
                        reorderEnabled = reorderEnabled,
                        onReorderToggle = onReorderToggle,
                    )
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
                itemsIndexed(songs) { index, song ->
                    SongGridCard(
                        song = song,
                        hideUnknownArtistLine = isPlaylist && hideUnknownPlaylistArtist &&
                            song.artist.trim().equals("<unknown>", ignoreCase = true),
                        selected = (song.localUri ?: song.videoId) in selectedIds,
                        isCurrent = song.isSameTrackAs(currentSong),
                        onClick = {
                            if (selectionMode) onSelectionToggle?.invoke(song) else onSongClick(songs, index)
                        },
                        onLongPress = { onSongLongPress(song) },
                        preserveArtworkAspectRatio = preserveArtworkAspectRatioInCollections && !isArtist,
                    )
                }
            }
            FastScroller(
                gridState = gridState,
                itemCount = songs.size,
                headerCount = 2,
                sectionNameForIndex = { index -> SectionIndexer.getSectionName(songs[index].title) },
                contentPadding = PaddingValues(
                    top = pageContentPadding.calculateTopPadding(),
                    bottom = pageContentPadding.calculateBottomPadding() + 8.dp,
                ),
            )
        }
    } else {
        val listState = rememberLazyListState()
        LaunchedEffect(listState, rootListScrollThresholdPx) {
            snapshotFlow {
                listState.firstVisibleItemIndex > 0 ||
                    listState.firstVisibleItemScrollOffset > rootListScrollThresholdPx
            }
                .distinctUntilChanged()
                .collect { rootListScrollCallback.value?.invoke(it) }
        }
        LaunchedEffect(listState) {
            snapshotFlow {
                if (listState.firstVisibleItemIndex > 0) Float.POSITIVE_INFINITY
                else listState.firstVisibleItemScrollOffset.toFloat()
            }
                .distinctUntilChanged()
                .collect { rootListScrollOffsetCallback.value?.invoke(it) }
        }
        var displayedSongs by remember(songs) { mutableStateOf(songs) }
        if (shouldPrefetchSongArtwork) {
            val artworkModels = remember(displayedSongs, songArtworkSizePx, folderArtworkFallbackMode) {
                displayedSongs.map { it.artworkAt(songArtworkSizePx) }
            }
            PrefetchArtworkAhead(
                state = listState,
                models = artworkModels,
                headerCount = collectionHeaderItemCount,
                sizePx = songArtworkSizePx,
            )
        }
        if (prefetchLocalPlaylistAudio) {
            LaunchedEffect(prefetchContext, listState, displayedSongs, collectionHeaderItemCount) {
                snapshotFlow {
                    val visibleIndexes = listState.layoutInfo.visibleItemsInfo
                        .asSequence()
                        .map { it.index - collectionHeaderItemCount }
                        .filter { it in displayedSongs.indices }
                        .toList()
                    (listOfNotNull(0.takeIf { displayedSongs.isNotEmpty() }) + visibleIndexes)
                        .distinct()
                        .filter { index ->
                            displayedSongs.getOrNull(index)?.let(LocalAudioHeaderPrefetcher::canPrefetch) == true
                        }
                        .take(LocalAudioHeaderPrefetcher.MAX_TRACKS_PER_PASS)
                }
                    .distinctUntilChanged()
                    .collectLatest { indexes ->
                        delay(300L)
                        LocalAudioHeaderPrefetcher.prefetch(
                            prefetchContext,
                            indexes.mapNotNull(displayedSongs::getOrNull),
                        )
                    }
            }
        }
        val dragState = rememberPlaylistSongDragState(listState, displayedSongs.size) { from, to, draggedKey, insertAfter, groupedKeys ->
            val current = displayedSongs
            if (from !in current.indices || to !in current.indices || from == to) return@rememberPlaylistSongDragState null

            val movingSongs = if (groupedKeys.size > 1 && draggedKey in groupedKeys) {
                current.filter { (it.localUri ?: it.videoId) in groupedKeys }
            } else {
                listOf(current[from])
            }
            if (movingSongs.isEmpty()) return@rememberPlaylistSongDragState null

            val movingKeys = movingSongs.mapTo(mutableSetOf()) { it.localUri ?: it.videoId }
            val targetKey = current[to].localUri ?: current[to].videoId
            if (targetKey in movingKeys) return@rememberPlaylistSongDragState null

            val remaining = current.filterNot { (it.localUri ?: it.videoId) in movingKeys }
            val targetIndex = remaining.indexOfFirst { (it.localUri ?: it.videoId) == targetKey }
            if (targetIndex < 0) return@rememberPlaylistSongDragState null

            val anchorOrder = movingSongs.indexOfFirst { (it.localUri ?: it.videoId) == draggedKey }
                .coerceAtLeast(0)
            val insertionIndex = (targetIndex + if (insertAfter) 1 else 0).coerceIn(0, remaining.size)
            val reordered = remaining.toMutableList().apply { addAll(insertionIndex, movingSongs) }
            if (reordered == current) return@rememberPlaylistSongDragState null

            displayedSongs = reordered
            insertionIndex + anchorOrder
        }
        BoxWithConstraints(
            modifier = modifier
                .fillMaxSize()
                .background(if (fullScreenArtwork) displayArtworkPalette.wash else pageBackgroundColor()),
        ) {
            val artHeight = (maxWidth / COLLECTION_ART_RATIO).coerceAtMost(maxHeight * 0.6f)
            val artHeightPx = with(LocalDensity.current) { artHeight.toPx() }
            if (collectionArtworkRuns.size > 1) {
                CollectionArtworkGradientBackdrop(
                    artworkRuns = collectionArtworkRuns,
                    initialColor = collectionBackdropBaseColor,
                    fallbackColor = collectionBackdropBaseColor,
                    transitionHalfHeightPx = collectionColorTransitionHalfHeightPx,
                    visibleRowsProvider = {
                        listState.layoutInfo.visibleItemsInfo.mapNotNull { item ->
                            val trackIndex = item.index - collectionHeaderItemCount
                            if (trackIndex !in songs.indices) return@mapNotNull null
                            CollectionVisibleTrackRow(
                                trackIndex = trackIndex,
                                top = item.offset,
                                bottom = item.offset + item.size,
                            )
                        }
                    },
                )
            }
            if (fullScreenArtwork) {
                CollectionPageBackground(
                    imageUrl = pageArtworkUrl,
                    previewImageUrl = previewArtworkUrl,
                    palette = displayArtworkPalette,
                    artHeight = artHeight,
                    isPlaylist = isPlaylist,
                    refreshRequested = playlistArtworkRefreshRequested,
                    refreshKey = playlistArtworkRefreshKey,
                    onRefreshComplete = onPlaylistArtworkRefreshComplete,
                    artTopPx = {
                        if (listState.firstVisibleItemIndex == 0) {
                            -listState.firstVisibleItemScrollOffset.toFloat()
                        } else {
                            -artHeightPx * 2f
                        }
                    },
                )
            }
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = pageContentPadding,
            ) {
                item {
                    DrillDownHeader(
                        label = label,
                        artworkUrl = artworkUrl,
                        songs = songs,
                        isArtist = isArtist,
                        onBack = onBack,
                        isPlaylist = isPlaylist,
                        playlistLogoUrl = detailPlaylistLogoUrl,
                        showArtworkCollage = showHistoryArtworkCollage,
                        fullScreenArtwork = fullScreenArtwork,
                        preserveArtworkAspectRatio = preserveArtworkAspectRatioInCollections && !isArtist,
                        artHeight = artHeight,
                        palette = displayArtworkPalette,
                        onArtistClick = onArtistClick,
                    )
                }
                if (!selectionMode) item {
                    DrillDownActionRow(
                        songs = songs,
                        isPlaylist = isPlaylist,
                        isAlbum = isAlbum,
                        isCollectionDetail = isCollectionDetail,
                        viewType = viewType,
                        onViewTypeToggle = onViewTypeToggle,
                        selectedSongSort = selectedSongSort,
                        onSortSongs = onSortSongs,
                        onSongClick = onSongClick,
                        onShuffle = onShuffle,
                        onMore = onMore,
                        onPlaylistPlaybackSettings = onPlaylistPlaybackSettings,
                        isSavedToLibrary = isSavedToLibrary,
                        onToggleLibrary = onToggleLibrary,
                        reorderEnabled = reorderEnabled,
                        onReorderToggle = onReorderToggle,
                    )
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
                itemsIndexed(displayedSongs, key = { _, song -> song.localUri ?: song.videoId }) { index, song ->
                    val trackNumber = if (showArtworkInList || showCollectionArtworkInList) {
                        null
                    } else index + 1
                    if (reorderEnabled && isPlaylist) {
                        val songKey = song.localUri ?: song.videoId
                        val isDragging = dragState.draggedKey == songKey
                        val isDragGroupMember = dragState.isDragMember(songKey)
                        val finishDrag by rememberUpdatedState(newValue = { commit: Boolean ->
                            if (dragState.draggedKey == songKey) {
                                if (commit && dragState.isGroupDrag) {
                                    dragState.finishGroupedDrag()
                                }
                                dragState.onDragEnd()
                                onReorderComplete?.invoke(displayedSongs)
                            }
                        })
                        Row(
                            modifier = Modifier
                                .zIndex(if (isDragGroupMember) 1f else 0f)
                                .graphicsLayer {
                                    translationY = if (isDragGroupMember) dragState.renderOffset else 0f
                                }
                                .background(
                                    if (isDragGroupMember) MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                                    else Color.Transparent,
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.weight(1f)) {
                                SongRow(
                                    song = song,
                                    rowBackground = rowBackground,
                                    subtitleColor = rowSubtitleColor,
                                    downloadedTint = rowAccent,
                                    selected = songKey in selectedIds,
                                    isCurrent = song.isSameTrackAs(currentSong),
                                    isPlaying = song.isSameTrackAs(currentSong) && isPlaying,
                                    activeTint = rowAccent,
                                    trackNumber = trackNumber,
                                    artworkContentScale = if (preserveArtworkAspectRatioInCollections && showArtworkInList) {
                                        ContentScale.Fit
                                    } else {
                                        ContentScale.Crop
                                    },
                                    onClick = {
                                        if (selectionMode) onSelectionToggle?.invoke(song)
                                        else onSongClick(displayedSongs, index)
                                    },
                                    onLongPress = { onSongLongPress(song) },
                                    onMore = onSongMore?.let { more -> { more(song) } },
                                    onSwipeToQueue = null,
                                    dropdownMenu = songDropdownMenu?.let { menu -> { menu(song) } },
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.DragHandle,
                                contentDescription = stringResource(
                                    if (selectionMode && songKey in selectedIds) {
                                        R.string.drag_selected_songs_to_reorder
                                    } else {
                                        R.string.drag_to_reorder_song
                                    },
                                ),
                                tint = if (isDragging) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .size(48.dp)
                                    .padding(end = PAGE_GUTTER)
                                    .pointerInput(songKey, selectionMode, selectedIds) {
                                        detectDragGestures(
                                            onDragStart = {
                                                val draggedIsSelected = songKey in selectedIds
                                                val groupKeys = if (selectionMode && draggedIsSelected) {
                                                    displayedSongs
                                                        .filter { (it.localUri ?: it.videoId) in selectedIds }
                                                        .map { it.localUri ?: it.videoId }
                                                        .toSet()
                                                } else {
                                                    emptySet()
                                                }
                                                dragState.onDragStart(songKey, groupKeys, index)
                                            },
                                            onDragEnd = { finishDrag(true) },
                                            onDragCancel = { finishDrag(false) },
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                dragState.onDrag(dragAmount.y)
                                            },
                                        )
                                    },
                            )
                        }
                    } else {
                        SongRow(
                            song = song,
                            rowBackground = rowBackground,
                            subtitleColor = rowSubtitleColor,
                            downloadedTint = rowAccent,
                            selected = (song.localUri ?: song.videoId) in selectedIds,
                            hideUnknownArtistLine = isPlaylist && hideUnknownPlaylistArtist &&
                                song.artist.trim().equals("<unknown>", ignoreCase = true),
                            isCurrent = song.isSameTrackAs(currentSong),
                            isPlaying = song.isSameTrackAs(currentSong) && isPlaying,
                            activeTint = rowAccent,
                            trackNumber = trackNumber,
                            artworkContentScale = if (preserveArtworkAspectRatioInCollections && showArtworkInList) {
                                ContentScale.Fit
                            } else {
                                ContentScale.Crop
                            },
                            onClick = {
                                if (selectionMode) onSelectionToggle?.invoke(song) else onSongClick(displayedSongs, index)
                            },
                            onLongPress = { onSongLongPress(song) },
                            onMore = onSongMore?.let { more -> { more(song) } },
                            onSwipeToQueue = if (selectionMode) null else { { onSongSwipe(song) } },
                            dropdownMenu = songDropdownMenu?.let { menu -> { menu(song) } },
                        )
                    }
                    if (index < songs.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(start = ROW_DIVIDER_INSET),
                            thickness = 0.5.dp,
                            color = rowDividerColor,
                        )
                    }
                }
            }
            FastScroller(
                listState = listState,
                itemCount = songs.size,
                headerCount = 2,
                sectionNameForIndex = { index -> SectionIndexer.getSectionName(songs[index].title) },
                contentPadding = pageContentPadding,
            )
        }
    }
}

private data class CollectionArtworkRun(val firstTrackIndex: Int, val artworkUrl: String)
private data class CollectionArtworkColorPoint(val firstTrackIndex: Int, val color: Color)
private data class CollectionVisibleTrackRow(val trackIndex: Int, val top: Int, val bottom: Int)

/**
 * A downloaded YouTube row has two artwork sources: the embedded cover in its
 * local audio file and the original catalogue thumbnail saved with the track.
 * The embedded source is preferred by [Song.artworkAt] for playback, but it
 * may be absent in an otherwise valid download. Collection backgrounds need a
 * stable image immediately, so use the known catalogue thumbnail first and
 * fall back to the local extraction path if that thumbnail is unavailable.
 */
private fun Song.collectionArtworkAt(px: Int): String? {
    val isYoutubeId = videoId.length == 11 && videoId.all { it.isLetterOrDigit() || it == '_' || it == '-' }
    val hasLocalFile = !localUri.isNullOrBlank() || !localPath.isNullOrBlank()
    val remoteThumbnail = thumbnailUrl?.takeIf { raw ->
        runCatching { Uri.parse(raw).scheme in setOf("http", "https") }.getOrDefault(false)
    }
    if (isYoutubeId && hasLocalFile && remoteThumbnail != null) {
        return remoteThumbnail.artworkAt(px) ?: artworkAt(px)
    }
    return artworkAt(px)
}

@Composable
private fun rememberCollectionArtworkRuns(songs: List<Song>): List<CollectionArtworkRun> = remember(songs) {
    buildList {
        var previousArtworkIdentity: String? = null
        songs.forEachIndexed { index, song ->
            val url = song.collectionArtworkAt(CARD_ART_PX) ?: return@forEachIndexed
            val identity = song.collectionArtworkIdentity(url)
            if (identity != previousArtworkIdentity) add(CollectionArtworkRun(index, url))
            previousArtworkIdentity = identity
        }
    }
}

/** Uses stable album/art identity instead of MediaStore's track-specific audio URI. */
private fun Song.collectionArtworkIdentity(artworkUrl: String): String {
    val mediaStoreAlbumId = thumbnailUrl?.let { raw ->
        runCatching { Uri.parse(raw) }.getOrNull()
            ?.takeIf { uri ->
                uri.scheme.equals("content", ignoreCase = true) &&
                    (uri.authority?.equals("media", ignoreCase = true) == true ||
                        uri.authority?.endsWith(".media", ignoreCase = true) == true)
            }
            ?.getQueryParameter("albumId")
            ?.toLongOrNull()
            ?.takeIf { it > 0L }
    }
    if (mediaStoreAlbumId != null) return "media-album:$mediaStoreAlbumId"

    albumId?.trim()?.takeIf(String::isNotEmpty)?.let { return "album:$it" }

    if (!localUri.isNullOrBlank() || !localPath.isNullOrBlank()) {
        val localAlbum = albumName?.trim()?.takeIf(String::isNotEmpty)
            ?.let { name ->
                "local-album:${name.lowercase(Locale.ROOT)}|${(albumArtist ?: artist).trim().lowercase(Locale.ROOT)}"
            }
        if (localAlbum != null) return localAlbum
        val folder = localFolderPath?.trim()?.takeIf(String::isNotEmpty)
        if (folder != null) return "local-folder:$folder"
    }

    return thumbnailUrl?.trim()?.takeIf(String::isNotEmpty)?.let { "artwork:$it" }
        ?: "artwork:$artworkUrl"
}

/** Paints track-ordered colour bands with a short fade only where artwork changes. */
@Composable
private fun CollectionArtworkGradientBackdrop(
    artworkRuns: List<CollectionArtworkRun>,
    initialColor: Color,
    fallbackColor: Color,
    transitionHalfHeightPx: Float,
    visibleRowsProvider: () -> List<CollectionVisibleTrackRow>,
) {
    if (artworkRuns.size < 2) return
    val rowsProvider = rememberUpdatedState(visibleRowsProvider)
    val visibleTrackIndices by remember {
        derivedStateOf {
            rowsProvider.value()
                .map { it.trackIndex }
                .distinct()
                .sorted()
        }
    }
    val neededArtworkRuns = remember(artworkRuns, visibleTrackIndices) {
        val firstIndex = visibleTrackIndices.firstOrNull()
        val lastIndex = visibleTrackIndices.lastOrNull()
        if (firstIndex == null || lastIndex == null) {
            emptyList()
        } else {
            val previousRun = artworkRuns.lastOrNull { it.firstTrackIndex < firstIndex }
            val activeRun = artworkRuns.lastOrNull { it.firstTrackIndex <= firstIndex }
            (listOfNotNull(previousRun, activeRun) + artworkRuns.filter {
                it.firstTrackIndex > firstIndex && it.firstTrackIndex <= lastIndex
            }).distinctBy { it.firstTrackIndex }
        }
    }
    val firstRunIndex = artworkRuns.first().firstTrackIndex
    // Only decode palettes for art around the current viewport. Large playlists
    // can contain hundreds of different covers, but scrolling should fetch each
    // palette only when that colour band is approaching the screen.
    val visibleArtworkPalettes = neededArtworkRuns
        .filterNot { it.firstTrackIndex == firstRunIndex }
        .distinctBy { it.artworkUrl }
        .map { run ->
            key(run.artworkUrl) {
                run.artworkUrl to rememberArtworkPalette(
                    run.artworkUrl,
                    artPx = CARD_ART_PX,
                    animateOnLoad = false,
                )
            }
        }
        .toMap()
    var lastResolvedColor = initialColor
    val colorPoints = neededArtworkRuns.map { run ->
        val resolvedColor = if (run.firstTrackIndex == firstRunIndex) {
            initialColor
        } else {
            visibleArtworkPalettes[run.artworkUrl]
                ?.takeIf { it.isResolved }
                ?.wash
                ?: lastResolvedColor
        }
        lastResolvedColor = resolvedColor
        CollectionArtworkColorPoint(
            firstTrackIndex = run.firstTrackIndex,
            color = resolvedColor,
        )
    }
    Box(
        Modifier
            .fillMaxSize()
            .drawBehind {
                val rows = rowsProvider.value()
                    .asSequence()
                    .filter { it.bottom > 0 && it.top < size.height }
                    .sortedWith(compareBy<CollectionVisibleTrackRow> { it.top }.thenBy { it.trackIndex })
                    .distinctBy { it.top }
                    .toList()
                if (rows.isEmpty()) return@drawBehind

                fun colorForTrack(trackIndex: Int): Color {
                    var low = 0
                    var high = colorPoints.lastIndex
                    var found = -1
                    while (low <= high) {
                        val middle = (low + high) ushr 1
                        if (colorPoints[middle].firstTrackIndex <= trackIndex) {
                            found = middle
                            low = middle + 1
                        } else {
                            high = middle - 1
                        }
                    }
                    return if (found >= 0) colorPoints[found].color else initialColor
                }

                fun drawBand(color: Color, top: Float, bottom: Float) {
                    if (bottom <= top) return
                    drawRect(
                        color = color,
                        topLeft = Offset(0f, top),
                        size = Size(size.width, bottom - top),
                    )
                }

                val firstRow = rows.first()
                val firstRowColor = colorForTrack(firstRow.trackIndex)
                // When scrolled, the first visible row may begin above the
                // viewport. Start with its actual section colour so the top
                // edge does not snap back to the collection cover's colour.
                var currentColor = if (firstRow.top <= 0) {
                    firstRowColor
                } else if (firstRow.trackIndex > 0) {
                    colorForTrack(firstRow.trackIndex - 1)
                } else {
                    fallbackColor
                }
                var cursorY = 0f
                if (firstRow.top > 0 && firstRowColor != currentColor) {
                    val boundary = firstRow.top - transitionHalfHeightPx * 0.5f
                    val start = (boundary - transitionHalfHeightPx).coerceAtLeast(cursorY)
                        .coerceIn(0f, size.height)
                    val end = (boundary + transitionHalfHeightPx).coerceAtLeast(start)
                        .coerceIn(0f, size.height)
                    drawBand(currentColor, cursorY, start)
                    if (end > start) {
                        drawRect(
                            brush = Brush.verticalGradient(
                                colorStops = arrayOf(0f to currentColor, 1f to firstRowColor),
                                startY = start,
                                endY = end,
                            ),
                            topLeft = Offset(0f, start),
                            size = Size(size.width, end - start),
                        )
                    }
                    cursorY = end
                    currentColor = firstRowColor
                }

                rows.forEachIndexed { rowIndex, row ->
                    val nextColor = colorForTrack(row.trackIndex)
                    if (nextColor != currentColor) {
                        val boundary = if (rowIndex == 0) {
                            row.top.toFloat()
                        } else {
                            // Bias the fade slightly toward the incoming row,
                            // so the new artwork's colour is already visible
                            // as its cover appears.
                            row.top - transitionHalfHeightPx * 0.5f
                        }.coerceIn(0f, size.height)
                        val start = (boundary - transitionHalfHeightPx).coerceAtLeast(cursorY)
                            .coerceIn(0f, size.height)
                        val end = (boundary + transitionHalfHeightPx).coerceAtLeast(start)
                            .coerceIn(0f, size.height)
                        drawBand(currentColor, cursorY, start)
                        if (end > start) {
                            drawRect(
                                brush = Brush.verticalGradient(
                                    colorStops = arrayOf(0f to currentColor, 1f to nextColor),
                                    startY = start,
                                    endY = end,
                                ),
                                topLeft = Offset(0f, start),
                                size = Size(size.width, end - start),
                            )
                        }
                        cursorY = end
                        currentColor = nextColor
                    }
                }
                drawBand(currentColor, cursorY, size.height)
            },
    )
}

@Composable
private fun CollectionPageBackground(
    imageUrl: String?,
    previewImageUrl: String?,
    palette: ArtworkPalette,
    artHeight: Dp,
    isPlaylist: Boolean,
    refreshRequested: Boolean,
    refreshKey: Long,
    onRefreshComplete: (() -> Unit)?,
    artTopPx: () -> Float,
) {
    val context = LocalContext.current.applicationContext
    val persistentPlaylistArtwork by AppSettings.persistentPlaylistArtwork.collectAsStateWithLifecycle()
    val usePersistentCache = isPlaylist && persistentPlaylistArtwork && !imageUrl.isNullOrBlank()
    var cachedArtworkModel by remember(imageUrl, usePersistentCache) {
        mutableStateOf<Any?>(
            if (usePersistentCache) {
                PersistentPlaylistArtworkCache.cachedFile(context, imageUrl)?.let {
                    PersistentPlaylistArtworkCache.imageRequest(context, it)
                }
            } else null,
        )
    }
    LaunchedEffect(imageUrl, usePersistentCache, refreshRequested, refreshKey) {
        if (imageUrl.isNullOrBlank()) {
            cachedArtworkModel = null
            if (refreshRequested) onRefreshComplete?.invoke()
            return@LaunchedEffect
        }
        if (!usePersistentCache) {
            if (refreshRequested) {
                cachedArtworkModel = PersistentPlaylistArtworkCache.fetchFresh(context, imageUrl, refreshKey)
                onRefreshComplete?.invoke()
            }
            return@LaunchedEffect
        }
        if (refreshRequested) {
            PersistentPlaylistArtworkCache.cachedFile(context, imageUrl)?.let { cached ->
                if (cachedArtworkModel == null) {
                    cachedArtworkModel = PersistentPlaylistArtworkCache.imageRequest(context, cached)
                }
            }
        } else {
            PersistentPlaylistArtworkCache.cachedFile(context, imageUrl)?.let { cached ->
                cachedArtworkModel = PersistentPlaylistArtworkCache.imageRequest(context, cached)
                return@LaunchedEffect
            }
        }
        val refreshedFile = PersistentPlaylistArtworkCache.load(
            context = context,
            url = imageUrl,
            refresh = refreshRequested,
            refreshKey = refreshKey,
        )
        if (refreshedFile != null) {
            cachedArtworkModel = PersistentPlaylistArtworkCache.imageRequest(context, refreshedFile)
        }
        if (refreshRequested) onRefreshComplete?.invoke()
    }
    val artworkModel: Any? = cachedArtworkModel ?: if (usePersistentCache) previewImageUrl ?: imageUrl else imageUrl
    val reduceDynamicBlur by AppSettings.reduceDynamicBlur.collectAsStateWithLifecycle()
    val softenFoot = !reduceDynamicBlur && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    Box(Modifier.fillMaxSize().clipToBounds()) {
        if (!imageUrl.isNullOrBlank()) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(artHeight)
                    .offset { IntOffset(0, artTopPx().roundToInt()) },
            ) {
                if (!previewImageUrl.isNullOrBlank() && previewImageUrl != imageUrl) {
                    AsyncImage(
                        model = previewImageUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .background(palette.elevated),
                    )
                }
                AsyncImage(
                    model = artworkModel,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .background(palette.elevated),
                )
                // Follow BitChord's release-page treatment: keep the sleeve
                // sharp above, and blend in a blurred copy toward its lower
                // fifth so it merges naturally into the artwork-derived wash.
                if (softenFoot) {
                    AsyncImage(
                        model = artworkModel,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                            .drawWithContent {
                                drawContent()
                                drawRect(SOFT_FOOT_MASK, blendMode = BlendMode.DstIn)
                            }
                            .blur(SOFT_FOOT_BLUR, BlurredEdgeTreatment.Rectangle),
                    )
                }
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.45f to Color.Transparent,
                                0.65f to palette.wash.copy(alpha = 0.30f),
                                0.82f to palette.wash.copy(alpha = 0.72f),
                                0.94f to palette.wash.copy(alpha = 0.95f),
                                1.00f to palette.wash,
                            ),
                        ),
                )
            }
        }
    }
}

private val SOFT_FOOT_MASK = Brush.verticalGradient(
    0.35f to Color.Transparent,
    0.75f to Color.Black,
)

private val SOFT_FOOT_BLUR = 48.dp
private const val FULL_SCREEN_COLLECTION_ART_PX = PersistentPlaylistArtworkCache.ARTWORK_SIZE_PX
private const val COLLECTION_COLOR_TRANSITION_HALF_HEIGHT = 40

/** Drag-to-reorder state for the song section below the two static header rows. */
@Composable
private fun rememberPlaylistSongDragState(
    listState: androidx.compose.foundation.lazy.LazyListState,
    songCount: Int,
    onMove: (from: Int, to: Int, draggedKey: String, insertAfter: Boolean, groupedKeys: Set<String>) -> Int?,
): PlaylistSongDragState {
    val state = remember(listState) { PlaylistSongDragState(listState) }
    state.lazyOffset = 2
    state.lazyRange = if (songCount > 0) 2 until songCount + 2 else IntRange.EMPTY
    state.onMove = onMove
    with(LocalDensity.current) {
        state.edgeZone = 40.dp.toPx()
        state.edgeSpeed = 340.dp.toPx()
    }

    val direction = state.autoScrollDir
    LaunchedEffect(state, direction) {
        if (direction == 0) return@LaunchedEffect
        listState.scroll {
            var previous = withFrameNanos { it }
            while (true) {
                val now = withFrameNanos { it }
                val seconds = ((now - previous) / 1_000_000_000f).coerceAtMost(1f / 30f)
                previous = now
                val scrolled = scrollBy(state.autoScrollSpeed * seconds)
                if (scrolled == 0f) break
                state.onScrolled()
            }
        }
    }
    return state
}

/** Holds the grabbed song under the finger, swaps crossed rows, and scrolls at list edges. */
private class PlaylistSongDragState(
    private val listState: androidx.compose.foundation.lazy.LazyListState,
) {
    var lazyRange: IntRange = IntRange.EMPTY
    var lazyOffset: Int = 2
    var onMove: (from: Int, to: Int, draggedKey: String, insertAfter: Boolean, groupedKeys: Set<String>) -> Int? =
        { _, _, _, _, _ -> null }
    var edgeZone: Float = 0f
    var edgeSpeed: Float = 0f

    var draggedKey by mutableStateOf<Any?>(null)
        private set
    private var groupedKeys: Set<String> = emptySet()
    var renderOffset by mutableFloatStateOf(0f)
        private set
    var autoScrollDir by mutableIntStateOf(0)
        private set
    var autoScrollSpeed: Float = 0f
        private set
    private var heldCenter: Float = Float.NaN
    private var awaiting: Int? = null
    private var draggedDataIndex: Int = -1
    private var groupDropTargetIndex: Int? = null
    private var groupDropAfter: Boolean = false

    val isGroupDrag: Boolean get() = groupedKeys.size > 1

    fun isDragMember(key: String): Boolean =
        draggedKey == key || (isGroupDrag && key in groupedKeys)

    fun onDragStart(key: Any, groupedKeys: Set<String> = emptySet(), dataIndex: Int = -1) {
        draggedKey = key
        this.groupedKeys = groupedKeys
        draggedDataIndex = dataIndex
        heldCenter = Float.NaN
        renderOffset = 0f
        awaiting = null
        groupDropTargetIndex = null
        groupDropAfter = false
        setAutoScroll(0f)
    }

    fun onDrag(deltaY: Float) = settle(deltaY)
    fun onScrolled() = settle(0f)

    fun onDragEnd() {
        draggedKey = null
        groupedKeys = emptySet()
        heldCenter = Float.NaN
        renderOffset = 0f
        awaiting = null
        draggedDataIndex = -1
        groupDropTargetIndex = null
        groupDropAfter = false
        setAutoScroll(0f)
    }

    fun finishGroupedDrag() {
        val key = draggedKey as? String ?: return
        val targetIndex = groupDropTargetIndex ?: return
        if (draggedDataIndex < 0 || targetIndex < 0) return
        onMove(draggedDataIndex, targetIndex, key, groupDropAfter, groupedKeys)
    }

    private fun settle(deltaY: Float) {
        val key = draggedKey ?: return
        val items = listState.layoutInfo.visibleItemsInfo
        val dragged = items.firstOrNull { it.key == key } ?: run {
            setAutoScroll(0f)
            return
        }
        val half = dragged.size / 2f
        if (heldCenter.isNaN()) heldCenter = dragged.offset + half
        heldCenter += deltaY
        holdToSongRange(items, dragged)
        val top = heldCenter - half
        aimAutoScroll(top, dragged)
        renderOffset = insideViewport(top, dragged.size) - dragged.offset

        if (!isGroupDrag) {
            awaiting?.let { targetIndex ->
                if (dragged.index != targetIndex) return
                awaiting = null
            }
        }
        val target = items
            .filter { item ->
                val itemKey = item.key as? String
                item.index in lazyRange && item.index != dragged.index &&
                    (!isGroupDrag || itemKey == null || itemKey !in groupedKeys)
            }
            .minByOrNull { abs((it.offset + it.size / 2f) - heldCenter ) }
            ?: return
        if (abs(heldCenter - (target.offset + target.size / 2f)) > target.size / 2f) return
        if (target.index == listState.firstVisibleItemIndex && listState.canScrollBackward) return
        if (isGroupDrag) {
            groupDropTargetIndex = target.index - lazyOffset
            groupDropAfter = heldCenter > target.offset + target.size / 2f
            return
        }
        val expectedDraggedIndex = onMove(
            dragged.index - lazyOffset,
            target.index - lazyOffset,
            key as? String ?: return,
            heldCenter > target.offset + target.size / 2f,
            groupedKeys,
        ) ?: return
        awaiting = expectedDraggedIndex + lazyOffset
    }

    private fun aimAutoScroll(top: Float, dragged: androidx.compose.foundation.lazy.LazyListItemInfo) {
        val info = listState.layoutInfo
        val bottom = top + dragged.size
        val speed = when {
            top < info.viewportStartOffset + edgeZone -> {
                -edgeSpeed * ((info.viewportStartOffset + edgeZone - top) / edgeZone).coerceIn(0f, 1f)
            }
            bottom > info.viewportEndOffset - edgeZone -> {
                edgeSpeed * ((bottom - (info.viewportEndOffset - edgeZone)) / edgeZone).coerceIn(0f, 1f)
            }
            else -> 0f
        }
        val blocked = when {
            speed < 0f -> dragged.index <= lazyRange.first || !listState.canScrollBackward
            speed > 0f -> dragged.index >= lazyRange.last || !listState.canScrollForward
            else -> true
        }
        setAutoScroll(if (blocked) 0f else speed)
    }

    private fun holdToSongRange(items: List<androidx.compose.foundation.lazy.LazyListItemInfo>, dragged: androidx.compose.foundation.lazy.LazyListItemInfo) {
        val half = dragged.size / 2f
        items.firstOrNull { it.index == lazyRange.first }?.let {
            heldCenter = heldCenter.coerceAtLeast(it.offset + half)
        }
        items.firstOrNull { it.index == lazyRange.last }?.let {
            heldCenter = heldCenter.coerceAtMost(it.offset + it.size - half)
        }
    }

    private fun insideViewport(top: Float, size: Int): Float {
        val info = listState.layoutInfo
        val minTop = info.viewportStartOffset.toFloat()
        val maxTop = (info.viewportEndOffset - size).toFloat().coerceAtLeast(minTop)
        return top.coerceIn(minTop, maxTop)
    }

    private fun setAutoScroll(speed: Float) {
        autoScrollSpeed = speed
        val direction = when {
            speed > 0f -> 1
            speed < 0f -> -1
            else -> 0
        }
        if (autoScrollDir != direction) autoScrollDir = direction
    }
}

private fun Color.withSaturationBoost(boost: Float): Color {
    if (boost == 0f) return this
    val argb = toArgb()
    val hsv = FloatArray(3)
    AndroidColor.colorToHSV(argb, hsv)
    hsv[1] = (hsv[1] + boost).coerceIn(0f, 0.96f)
    return Color(AndroidColor.HSVToColor(AndroidColor.alpha(argb), hsv))
}

/** Adds extra saturation to orange, yellow, and foliage hues while preserving blue/purple palettes. */
private fun Color.withMoreVividWarmAndGreenTones(): Color {
    val argb = toArgb()
    val hsv = FloatArray(3)
    AndroidColor.colorToHSV(argb, hsv)
    val hue = hsv[0]
    hsv[1] = (hsv[1] + if (hue in 18f..175f) 0.48f else 0.25f).coerceIn(0f, 0.98f)
    // Lift muddy yellow-green toward a leafy green without changing orange or cool-color hues.
    if (hue in 58f..92f) hsv[0] = (hue + 10f).coerceAtMost(110f)
    return Color(AndroidColor.HSVToColor(AndroidColor.alpha(argb), hsv))
}
