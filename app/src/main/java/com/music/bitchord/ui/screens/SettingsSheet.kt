package com.music.bitchord.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.content.Intent
import android.media.audiofx.AudioEffect
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BlurOff
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Brightness4
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Circle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.FolderSpecial
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.FilterAlt
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.Gradient
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MotionPhotosOff
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Piano
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Reorder
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewStream
import androidx.compose.material.icons.rounded.VerticalAlignTop
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.Waves
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.RadioButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.OutlinedTextField
import com.music.bitchord.feature.localmusic.domain.model.LocalFolder
import com.music.bitchord.feature.localmusic.data.LocalFolderGrantStore
import com.music.bitchord.feature.localmusic.ui.components.BlacklistedFoldersSheet
import com.music.bitchord.feature.homeai.HomeExcludedFoldersSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import com.music.bitchord.ui.components.isGlassSupported
import com.music.bitchord.ui.components.languageDisplayNameRes
import com.music.bitchord.ui.components.thumbnailBorder
import com.music.bitchord.ui.components.FastScroller
import com.music.bitchord.ui.components.ProxySettingsDialog
import com.music.bitchord.ui.icons.BitChordIcons
import com.music.bitchord.ui.performance.resolvePerformanceRefreshRate
import com.music.bitchord.ui.performance.supportedPerformanceRefreshRates
import com.music.bitchord.data.model.Account
import com.music.bitchord.data.LocalMediaRepository
import com.music.bitchord.data.NerdStats
import com.music.bitchord.data.scrobbling.LastFM
import com.music.bitchord.data.scrobbling.ResonanceManager
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.settings.ArtworkTapAction
import com.music.bitchord.data.settings.QueueArtworkMode
import com.music.bitchord.data.settings.SponsorBlockCategory
import com.music.bitchord.data.settings.DownloadStorageMode
import com.music.bitchord.data.settings.HeadphoneBurnInSource
import com.music.bitchord.data.settings.BluetoothButtonAction
import com.music.bitchord.ui.player.AudioVisualizationPanel
import com.music.bitchord.ui.player.AudioPipelineDialog
import com.music.bitchord.ui.theme.ArtworkPalette
import com.music.bitchord.data.net.SecureDnsMode
import com.music.bitchord.data.settings.FolderArtworkFallbackMode
import com.music.bitchord.data.settings.PlaylistRefreshIndicatorStyle
import com.music.bitchord.data.settings.HomeTabTitleMode
import com.music.bitchord.data.settings.PlayerArtistPageMode
import com.music.bitchord.data.settings.PlayerArtworkMode
import com.music.bitchord.data.settings.PlayerInkGroup
import com.music.bitchord.data.settings.RetroPlayerBackground
import com.music.bitchord.data.settings.NowPlayingSkin
import com.music.bitchord.data.settings.PLAYER_INK_AUTOMATIC
import com.music.bitchord.data.settings.PLAYER_INK_DEFAULT_COLOR
import com.music.bitchord.feature.artistimage.data.DeezerArtistService
import com.music.bitchord.data.settings.AutomixPerformanceMode
import com.music.bitchord.data.settings.LocalLibraryTab
import com.music.bitchord.data.settings.LibraryCategory
import com.music.bitchord.data.settings.PlaylistDetailActionButton
import com.music.bitchord.data.settings.AlbumDetailActionButton
import com.music.bitchord.data.settings.ArtistDetailActionButton
import com.music.bitchord.data.settings.PlaylistArtworkVibrancy
import com.music.bitchord.data.settings.LauncherIcon
import com.music.bitchord.data.settings.SeekButtonMode
import com.music.bitchord.data.settings.TransportSideAction
import com.music.bitchord.data.settings.MAX_PLAYER_ARTWORK_BLUR_DP
import com.music.bitchord.data.settings.MAX_PLAYER_BUTTON_SPACING_DP
import com.music.bitchord.data.settings.MIN_PLAYER_CONTROLS_VERTICAL_OFFSET_DP
import com.music.bitchord.data.settings.MAX_PLAYER_CONTROLS_VERTICAL_OFFSET_DP
import com.music.bitchord.data.settings.MIN_PLAYER_LYRICS_STRIP_VERTICAL_OFFSET_DP
import com.music.bitchord.data.settings.MAX_PLAYER_LYRICS_STRIP_VERTICAL_OFFSET_DP
import com.music.bitchord.data.settings.MIN_PLAYER_SIDE_CONTROL_SCALE
import com.music.bitchord.data.settings.MAX_PLAYER_SIDE_CONTROL_SCALE
import com.music.bitchord.data.settings.MainNavigationTab
import com.music.bitchord.data.settings.PlayerControl
import com.music.bitchord.data.settings.PlayerQuickAction
import com.music.bitchord.data.settings.PlayerDetailsAction
import com.music.bitchord.data.settings.MediaControlSecondaryAction
import com.music.bitchord.data.settings.ScreenOrientationMode
import com.music.bitchord.data.settings.OutputPcmMode
import com.music.bitchord.data.settings.BitPerfectMode
import com.music.bitchord.data.canvas.ArtistSignatureRepository
import com.music.bitchord.data.settings.LyricsTextAlignment
import com.music.bitchord.data.lyrics.CtcModelStore
import com.music.bitchord.feature.lyrics.PlamoLyricsTranslation
import com.music.bitchord.playback.AudioOutputStatus
import com.music.bitchord.playback.PioneerMsrNative
import com.music.bitchord.R
import com.music.bitchord.data.settings.ThemeMode
import com.music.bitchord.playback.audio.bitperfect.BitPerfectOutput
import com.music.bitchord.data.settings.PillMotionStyle
import com.music.bitchord.data.stats.Backup
import com.music.bitchord.external.ExternalMedia
import com.music.bitchord.feature.localmusic.data.LocalPlaylistStore
import com.music.bitchord.playback.ScheduledPlaylistScheduler
import com.music.bitchord.ui.components.PlaylistOrderDialog
import com.music.bitchord.feature.localmusic.data.M3uImportException
import com.music.bitchord.feature.localmusic.data.M3uImportFailure
import com.music.bitchord.feature.localmusic.data.M3uPlaylistImporter
import com.music.bitchord.feature.localmusic.data.M3uPlaylistArchiveExporter
import com.music.bitchord.feature.localmusic.data.CueSheetImporter
import com.music.bitchord.feature.localmusic.data.PreparedM3uImport
import com.music.bitchord.feature.localmusic.data.MusicoletBackupImporter
import com.music.bitchord.feature.localmusic.data.MusicoletImportException
import com.music.bitchord.feature.localmusic.data.MusicoletImportFailure
import com.music.bitchord.feature.localmusic.data.PreparedMusicoletBackup
import com.music.bitchord.feature.localsearch.ui.components.LocalSearchField
import com.music.bitchord.ui.screens.WearOsSettingsRow
import com.music.bitchord.ui.lockscreen.LockScreenAccess
import com.music.bitchord.wear.WatchInstaller
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.Normalizer
import java.util.Locale
import kotlin.math.roundToInt

private fun formatCrossfadeSeconds(durationMs: Int): String {
    val wholeSeconds = durationMs / 1_000
    val hundredths = (durationMs % 1_000) / 10
    if (hundredths == 0) return wholeSeconds.toString()
    return "$wholeSeconds.${hundredths.toString().padStart(2, '0')}".trimEnd('0').trimEnd('.')
}

private val ArtworkTapAction.labelRes: Int
    get() = when (this) {
        ArtworkTapAction.LYRICS -> R.string.artwork_tap_action_lyrics
        ArtworkTapAction.PLAY_PAUSE -> R.string.artwork_tap_action_play_pause
        ArtworkTapAction.NONE -> R.string.artwork_tap_action_none
    }

private data class SettingsSearchEntry(
    val title: String,
    val subtitle: String,
    val keywords: List<String> = emptyList(),
    val checked: Boolean? = null,
    val valueLabel: String? = null,
    val sliderValue: Float? = null,
    val sliderValueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    val sliderSteps: Int = 0,
    val onSliderValueChange: ((Float) -> Unit)? = null,
    val enabled: Boolean = true,
    val activate: () -> Unit,
) {
    var reorder: SettingsSearchReorder? = null

    val category: SettingsSearchCategory
        get() = settingsSearchCategory("$title $subtitle ${keywords.joinToString(" ")}")
}

@Composable
private fun QueueManagerAppearanceSettingsRows() {
    val useOriginalColors by AppSettings.queueManagerUsesOriginalMenuColors.collectAsStateWithLifecycle()
    val useFrostedGlass by AppSettings.frostedQueueManager.collectAsStateWithLifecycle()
    val artworkMode by AppSettings.queueArtworkMode.collectAsStateWithLifecycle()
    SettingsRow(
        icon = Icons.Rounded.Album,
        title = stringResource(R.string.queue_artwork_mode),
        subtitle = stringResource(R.string.queue_artwork_mode_subtitle),
    )
    SegmentedControl(
        options = queueArtworkModeLabels(),
        selectedIndex = QueueArtworkMode.entries.indexOf(artworkMode),
        onSelect = { AppSettings.setQueueArtworkMode(QueueArtworkMode.entries[it]) },
        modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 14.dp),
    )
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.BlurOn,
        title = stringResource(R.string.queue_manager_original_colors),
        subtitle = stringResource(R.string.queue_manager_original_colors_subtitle),
        trailing = {
            Switch(
                checked = useOriginalColors,
                onCheckedChange = AppSettings::setQueueManagerUsesOriginalMenuColors,
            )
        },
        onClick = { AppSettings.setQueueManagerUsesOriginalMenuColors(!useOriginalColors) },
    )
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.BlurOn,
        title = stringResource(R.string.frosted_queue_manager),
        subtitle = stringResource(R.string.frosted_queue_manager_subtitle),
        trailing = {
            Switch(
                checked = useFrostedGlass,
                onCheckedChange = AppSettings::setFrostedQueueManager,
            )
        },
        onClick = { AppSettings.setFrostedQueueManager(!useFrostedGlass) },
    )
    RowDivider()
}

@Composable
private fun queueManagerAppearanceSearchEntries(): List<SettingsSearchEntry> {
    val useOriginalColors by AppSettings.queueManagerUsesOriginalMenuColors.collectAsStateWithLifecycle()
    val useFrostedGlass by AppSettings.frostedQueueManager.collectAsStateWithLifecycle()
    val artworkMode by AppSettings.queueArtworkMode.collectAsStateWithLifecycle()
    val artworkLabels = queueArtworkModeLabels()
    return listOf(
        SettingsSearchEntry(
            stringResource(R.string.queue_artwork_mode),
            stringResource(R.string.queue_artwork_mode_subtitle),
            listOf("queue", "cover", "artwork", "aspect ratio", "再生キュー", "アルバムアート", "枠", "正方形"),
            valueLabel = artworkLabels[artworkMode.ordinal],
        ) {
            AppSettings.setQueueArtworkMode(QueueArtworkMode.entries[(artworkMode.ordinal + 1) % QueueArtworkMode.entries.size])
        },
        SettingsSearchEntry(
            stringResource(R.string.queue_manager_original_colors),
            stringResource(R.string.queue_manager_original_colors_subtitle),
            listOf("queue", "player menu", "color", "colour", "palette", "再生キュー", "元の色", "メニュー色", "アルバムアート"),
            useOriginalColors,
        ) { AppSettings.setQueueManagerUsesOriginalMenuColors(!useOriginalColors) },
        SettingsSearchEntry(
            stringResource(R.string.frosted_queue_manager),
            stringResource(R.string.frosted_queue_manager_subtitle),
            listOf("queue", "glass", "frosted", "blur", "再生キュー", "すりガラス", "ぼかし"),
            useFrostedGlass,
        ) { AppSettings.setFrostedQueueManager(!useFrostedGlass) },
    )
}

@Composable
private fun queueArtworkModeLabels() = listOf(
    stringResource(R.string.queue_artwork_square),
    stringResource(R.string.queue_artwork_frame),
    stringResource(R.string.queue_artwork_no_frame),
)

@Composable
private fun searchArtistArtworkSearchEntries(): List<SettingsSearchEntry> {
    val enabled by AppSettings.loadOnlineArtworkForSearchArtists.collectAsStateWithLifecycle()
    return listOf(
        SettingsSearchEntry(
            title = stringResource(R.string.load_online_artwork_for_search_artists),
            subtitle = stringResource(R.string.load_online_artwork_for_search_artists_subtitle),
            keywords = listOf("search", "artist", "online artwork", "logo", "background", "検索", "アーティスト", "オンライン画像", "ロゴ", "背景"),
            checked = enabled,
            activate = { AppSettings.setLoadOnlineArtworkForSearchArtists(!enabled) },
        ),
    )
}

@Composable
private fun dedicatedFontSettingsSearchEntries(): List<SettingsSearchEntry> {
    val context = androidx.compose.ui.platform.LocalContext.current
    val widgetFontEnabled by AppSettings.widgetCustomFontEnabled.collectAsStateWithLifecycle()
    val widgetFontFamily by AppSettings.widgetFontFamily.collectAsStateWithLifecycle()
    val lyricsFontEnabled by AppSettings.playerLyricsCustomFontEnabled.collectAsStateWithLifecycle()
    val lyricsFontPath by AppSettings.playerLyricsCustomFontPath.collectAsStateWithLifecycle()
    val lyricsFontName by AppSettings.playerLyricsCustomFontName.collectAsStateWithLifecycle()
    val fontPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { selected ->
        if (selected == null) return@rememberLauncherForActivityResult
        com.music.bitchord.ui.theme.CustomFont.importForPlayerLyrics(context, selected)
            .onSuccess { name -> Toast.makeText(context, context.getString(R.string.font_applied, name), Toast.LENGTH_SHORT).show() }
            .onFailure { error -> Toast.makeText(context, context.getString(R.string.font_load_error, error.message.orEmpty()), Toast.LENGTH_LONG).show() }
    }
    return listOf(
        SettingsSearchEntry(
            title = stringResource(R.string.widget_custom_font),
            subtitle = stringResource(R.string.widget_custom_font_subtitle),
            keywords = listOf("widget", "font", "typeface", "ウィジェット", "フォント", "書体"),
            checked = widgetFontEnabled,
            activate = {
                AppSettings.setWidgetCustomFontEnabled(!widgetFontEnabled)
                com.music.bitchord.widget.MediaWidget.refresh(context)
            },
        ),
        SettingsSearchEntry(
            title = stringResource(R.string.widget_font_family),
            subtitle = stringResource(R.string.widget_font_family_subtitle),
            keywords = listOf("widget", "font", "sans", "serif", "monospace", "ウィジェット", "フォント"),
            valueLabel = stringResource(
                when (widgetFontFamily) {
                    "serif" -> R.string.widget_font_serif
                    "monospace" -> R.string.widget_font_monospace
                    "noto-sans-jp" -> R.string.widget_font_noto_sans_jp
                    else -> R.string.widget_font_sans
                },
            ),
            activate = {
                AppSettings.nextWidgetFontFamily()
                com.music.bitchord.widget.MediaWidget.refresh(context)
            },
        ),
        SettingsSearchEntry(
            title = stringResource(R.string.player_lyrics_custom_font_enabled),
            subtitle = stringResource(R.string.player_lyrics_custom_font_subtitle),
            keywords = listOf("player", "lyrics", "font", "typeface", "プレイヤー", "歌詞", "フォント", "書体"),
            checked = lyricsFontEnabled,
            activate = { AppSettings.setPlayerLyricsCustomFontEnabled(!lyricsFontEnabled) },
        ),
        SettingsSearchEntry(
            title = stringResource(R.string.player_lyrics_custom_font),
            subtitle = stringResource(R.string.player_lyrics_custom_font_picker_subtitle),
            keywords = listOf("player", "lyrics", "font", "ttf", "otf", "プレイヤー", "歌詞", "フォント"),
            valueLabel = if (lyricsFontPath.isNotBlank()) lyricsFontName.ifBlank { stringResource(R.string.font_custom) }
                else stringResource(R.string.font_default),
            activate = {
                fontPicker.launch(arrayOf("font/ttf", "font/otf", "font/sfnt", "application/x-font-ttf", "application/octet-stream", "*/*"))
            },
        ),
    )
}

@Composable
private fun playerVolumeBarVerticalOffsetSearchEntries(): List<SettingsSearchEntry> {
    val offset by AppSettings.playerVolumeBarVerticalOffsetDp.collectAsStateWithLifecycle()
    return listOf(
        SettingsSearchEntry(
            title = stringResource(R.string.player_volume_bar_vertical_offset),
            subtitle = stringResource(R.string.player_volume_bar_vertical_offset_subtitle),
            keywords = listOf("player", "volume", "bar", "position", "vertical", "offset", "プレイヤー", "音量", "バー", "位置", "上下"),
            valueLabel = stringResource(R.string.player_volume_bar_vertical_offset_value, offset),
            sliderValue = offset.toFloat(),
            sliderValueRange = -96f..16f,
            sliderSteps = 111,
            onSliderValueChange = { AppSettings.setPlayerVolumeBarVerticalOffsetDp(it.roundToInt()) },
            activate = {},
        ),
    )
}

@Composable
private fun expandArtworkWhenVolumeBarHiddenSearchEntry(): SettingsSearchEntry {
    val enabled by AppSettings.expandFullScreenArtworkWhenVolumeBarHidden.collectAsStateWithLifecycle()
    return SettingsSearchEntry(
        title = stringResource(R.string.expand_artwork_when_volume_hidden),
        subtitle = stringResource(R.string.expand_artwork_when_volume_hidden_subtitle),
        keywords = listOf("player", "artwork", "volume", "hide", "expand", "プレイヤー", "アート", "音量バー", "非表示", "拡大"),
        checked = enabled,
        activate = { AppSettings.setExpandFullScreenArtworkWhenVolumeBarHidden(!enabled) },
    )
}

@Composable
private fun darPcmUpsamplingSearchEntry(enabled: Boolean): SettingsSearchEntry = SettingsSearchEntry(
    title = stringResource(R.string.dar_pcm_upsampling),
    subtitle = stringResource(R.string.dar_pcm_upsampling_subtitle),
    keywords = listOf("DAR", "DSRE", "PCM", "upsampling", "アップサンプリング", "高音質", "DAC"),
    checked = enabled,
    activate = { AppSettings.setDarPcmUpsamplingEnabled(!enabled) },
)

@Composable
private fun pioneerMsrSearchEntry(
    enabled: Boolean,
    deviceSupported: Boolean,
    libraryAvailable: Boolean,
): SettingsSearchEntry = SettingsSearchEntry(
    title = stringResource(R.string.pioneer_msr),
    subtitle = stringResource(
        when {
            !deviceSupported -> R.string.pioneer_msr_unavailable
            !libraryAvailable -> R.string.pioneer_msr_library_missing
            else -> R.string.pioneer_msr_subtitle
        },
    ),
    keywords = listOf("Pioneer", "MSR", "Master Sound Revive", "PCM", "96 kHz", "音質復元", "ハイレゾ"),
    checked = enabled && deviceSupported && libraryAvailable,
    enabled = deviceSupported && libraryAvailable,
    activate = { if (deviceSupported && libraryAvailable) AppSettings.setPioneerMsrEnabled(!enabled) },
)

@Composable
private fun dseeHxSearchEntry(enabled: Boolean): SettingsSearchEntry = SettingsSearchEntry(
    title = stringResource(R.string.sony_dsee_hx),
    subtitle = stringResource(R.string.sony_dsee_hx_subtitle),
    keywords = listOf("Sony", "DSEE HX", "HEQ", "DSX", "bandwidth extension", "高音質", "帯域拡張", "アップサンプリング"),
    checked = enabled,
    activate = { AppSettings.setDseeHxEnabled(!enabled) },
)

@Composable
private fun dsdPlaybackSearchEntry(enabled: Boolean): SettingsSearchEntry = SettingsSearchEntry(
    title = stringResource(R.string.dsd_playback_pcm),
    subtitle = stringResource(R.string.dsd_playback_pcm_subtitle),
    keywords = listOf("DSD", "DSF", "DFF", "PCM", "DoP", "USB DAC", "DSD再生", "ファイル再生"),
    checked = enabled,
    activate = { AppSettings.setDsdPlaybackEnabled(!enabled) },
)

@Composable
private fun nerdStatsArtworkPlacementSearchEntry(enabled: Boolean): SettingsSearchEntry = SettingsSearchEntry(
    title = stringResource(R.string.nerd_stats_always_on_artwork),
    subtitle = stringResource(R.string.nerd_stats_always_on_artwork_subtitle),
    keywords = listOf("stats", "codec", "bitrate", "sample rate", "artwork", "cover", "technical info", "技術情報", "カバー", "常時表示"),
    checked = enabled,
    activate = { AppSettings.setNerdStatsAlwaysOnArtwork(!enabled) },
)

@Composable
private fun liquidGlassLegacySearchEntry(enabled: Boolean): SettingsSearchEntry = SettingsSearchEntry(
    title = stringResource(R.string.liquid_glass_legacy),
    subtitle = stringResource(R.string.liquid_glass_legacy_subtitle),
    keywords = listOf("liquid glass", "legacy", "old", "旧", "液体ガラス", "従来"),
    checked = enabled,
    activate = { AppSettings.setLegacyLiquidGlass(!enabled) },
)

@Composable
private fun liquidGlassAppleSearchEntry(enabled: Boolean, supported: Boolean): SettingsSearchEntry = SettingsSearchEntry(
    title = stringResource(R.string.liquid_glass_apple),
    subtitle = stringResource(if (supported) R.string.liquid_glass_apple_subtitle else R.string.liquid_glass_unavailable),
    keywords = listOf("Liquid Glass", "Apple", "BitChord", "iOS", "glass", "液体ガラス", "Apple風", "すりガラス"),
    checked = enabled,
    enabled = supported,
    activate = { if (supported) AppSettings.setAppleLiquidGlass(!enabled) },
)

@Composable
private fun audioVisualizationSearchEntries(
    analogPeakEnabled: Boolean,
    spectrumEnabled: Boolean,
    milkDropEnabled: Boolean,
    onAnalogPeakClick: () -> Unit,
    onSpectrumClick: () -> Unit,
    onMilkDropClick: () -> Unit,
): List<SettingsSearchEntry> = listOf(
    SettingsSearchEntry(
        title = stringResource(R.string.analog_digital_peak_meter),
        subtitle = stringResource(R.string.audio_visualization_permission_subtitle),
        keywords = listOf("audio", "player", "meter", "peak", "analog", "digital", "音声", "プレイヤー", "メーター", "ピーク", "アナログ", "デジタル"),
        checked = analogPeakEnabled,
        activate = onAnalogPeakClick,
    ),
    SettingsSearchEntry(
        title = stringResource(R.string.spectrum_analyzer),
        subtitle = stringResource(R.string.audio_visualization_permission_subtitle),
        keywords = listOf("audio", "player", "spectrum", "analyzer", "visualizer", "音声", "プレイヤー", "スペクトラム", "アナライザー", "音域"),
        checked = spectrumEnabled,
        activate = onSpectrumClick,
    ),
    SettingsSearchEntry(
        title = stringResource(R.string.milkdrop_visualizer),
        subtitle = stringResource(R.string.milkdrop_visualizer_subtitle),
        keywords = listOf("MilkDrop", "visualizer", "visualiser", "spectrum", "audio visualizer", "ビジュアライザー", "音楽視覚化", "音に合わせる"),
        checked = milkDropEnabled,
        activate = onMilkDropClick,
    ),
)

@Composable
private fun seekButtonsInsideTrackControlsSearchEntry(enabled: Boolean): SettingsSearchEntry = SettingsSearchEntry(
    title = stringResource(R.string.seek_buttons_inside_track_controls),
    subtitle = stringResource(R.string.seek_buttons_inside_track_controls_subtitle),
    keywords = listOf("seek", "skip", "inside", "outside", "previous", "next", "シーク", "スキップ", "内側", "外側", "前", "次"),
    checked = enabled,
    activate = { AppSettings.setSeekButtonsInsideTrackControls(!enabled) },
)

private data class SettingsSearchReorder(
    val moveUpEnabled: Boolean,
    val moveDownEnabled: Boolean,
    val moveUp: () -> Unit,
    val moveDown: () -> Unit,
)

@Composable
private fun playerDetailsMenuSearchEntries(
    actionOrder: List<PlayerDetailsAction>,
    hiddenActions: Set<PlayerDetailsAction>,
): List<SettingsSearchEntry> = PlayerDetailsAction.entries.map { action ->
    val index = actionOrder.indexOf(action)
    SettingsSearchEntry(
        title = stringResource(R.string.player_menu_action_visibility, action.localizedLabel()),
        subtitle = stringResource(R.string.player_details_actions_subtitle),
        keywords = listOf("player", "menu", "details", action.localizedLabel(), "表示", "非表示", "並び替え"),
        checked = action !in hiddenActions,
    ) {
        AppSettings.setPlayerDetailsActionVisible(action, action in hiddenActions)
    }.apply {
        reorder = SettingsSearchReorder(
            moveUpEnabled = index > 0,
            moveDownEnabled = index >= 0 && index < actionOrder.lastIndex,
            moveUp = { AppSettings.movePlayerDetailsAction(action, -1) },
            moveDown = { AppSettings.movePlayerDetailsAction(action, 1) },
        )
    }
}

private fun masteringDspSearchEntries(
    context: Context,
    openEqualizer: () -> Unit,
): List<SettingsSearchEntry> = listOf(
    SettingsSearchEntry(
        title = context.getString(R.string.multiband_compressor),
        subtitle = context.getString(R.string.multiband_compressor_subtitle),
        keywords = listOf("compressor", "multiband", "コンプレッサー", "マルチバンド", "マスタリング"),
        checked = AppSettings.multibandCompressorEnabled.value,
        activate = openEqualizer,
    ),
    SettingsSearchEntry(
        title = context.getString(R.string.true_peak_limiter),
        subtitle = context.getString(R.string.true_peak_limiter_subtitle),
        keywords = listOf("limiter", "true peak", "リミッター", "マスタリング"),
        checked = AppSettings.truePeakLimiterEnabled.value,
        activate = openEqualizer,
    ),
)

private fun masteringMeterSearchEntries(context: Context): List<SettingsSearchEntry> = listOf(
    SettingsSearchEntry(
        title = context.getString(R.string.loudness_meter),
        subtitle = context.getString(R.string.loudness_meter_subtitle),
        keywords = listOf("LUFS", "loudness", "ラウドネス"),
        checked = AppSettings.loudnessMeterEnabled.value,
        activate = { AppSettings.setLoudnessMeterEnabled(!AppSettings.loudnessMeterEnabled.value) },
    ),
    SettingsSearchEntry(
        title = context.getString(R.string.ebu_r128_meter),
        subtitle = context.getString(R.string.ebu_r128_meter_subtitle),
        keywords = listOf("EBU R128", "integrated", "momentary", "ラウドネス"),
        checked = AppSettings.ebuR128MeterEnabled.value,
        activate = { AppSettings.setEbuR128MeterEnabled(!AppSettings.ebuR128MeterEnabled.value) },
    ),
    SettingsSearchEntry(
        title = context.getString(R.string.dynamic_range_meter),
        subtitle = context.getString(R.string.dynamic_range_meter_subtitle),
        keywords = listOf("dynamic range", "DR", "ダイナミックレンジ"),
        checked = AppSettings.dynamicRangeMeterEnabled.value,
        activate = { AppSettings.setDynamicRangeMeterEnabled(!AppSettings.dynamicRangeMeterEnabled.value) },
    ),
    SettingsSearchEntry(
        title = context.getString(R.string.true_peak_meter),
        subtitle = context.getString(R.string.true_peak_meter_subtitle),
        keywords = listOf("peak", "dBTP", "dBFS", "ピーク"),
        checked = AppSettings.truePeakMeterEnabled.value,
        activate = { AppSettings.setTruePeakMeterEnabled(!AppSettings.truePeakMeterEnabled.value) },
    ),
)

@Composable
private fun downmixAndPauseSearchEntries(): List<SettingsSearchEntry> {
    var showDownmix by remember { mutableStateOf(false) }
    var showDlnaWarning by remember { mutableStateOf(false) }
    val downmixEnabled by AppSettings.multichannelDownmixEnabled.collectAsStateWithLifecycle()
    val preampDb by AppSettings.multichannelDownmixPreampDb.collectAsStateWithLifecycle()
    val pauseEnabled by AppSettings.pauseOnOutputDeviceChange.collectAsStateWithLifecycle()
    val dlnaEnabled by AppSettings.dlnaRendererEnabled.collectAsStateWithLifecycle()
    val dlnaWarningAcknowledged by AppSettings.dlnaRendererWarningAcknowledged.collectAsStateWithLifecycle()
    DownmixSettingsSheetHost(visible = showDownmix, onDismiss = { showDownmix = false })
    DlnaRendererWarningDialog(
        visible = showDlnaWarning,
        onDismiss = { showDlnaWarning = false },
        onConfirm = {
            showDlnaWarning = false
            AppSettings.acknowledgeDlnaRendererWarning()
            AppSettings.setDlnaRendererEnabled(true)
        },
    )
    val toggleDlnaRenderer = {
        if (dlnaEnabled) {
            AppSettings.setDlnaRendererEnabled(false)
        } else if (dlnaWarningAcknowledged) {
            AppSettings.setDlnaRendererEnabled(true)
        } else {
            showDlnaWarning = true
        }
    }
    return listOf(
        SettingsSearchEntry(
            title = stringResource(R.string.downmix_settings_title),
            subtitle = stringResource(R.string.downmix_settings_subtitle),
            keywords = listOf("downmix", "5.1", "7.1", "7.1.4", "LFE", "ダウンミックス", "マルチチャンネル", "サラウンド"),
            valueLabel = if (downmixEnabled) "$preampDb dB" else stringResource(R.string.off),
            activate = { showDownmix = true },
        ),
        SettingsSearchEntry(
            title = stringResource(R.string.pause_on_output_device_change),
            subtitle = stringResource(R.string.pause_on_output_device_change_subtitle),
            keywords = listOf("output", "device", "route", "USB", "DAC", "Bluetooth", "出力先", "接続", "切替", "一時停止"),
            checked = pauseEnabled,
            activate = { AppSettings.setPauseOnOutputDeviceChange(!pauseEnabled) },
        ),
        SettingsSearchEntry(
            title = stringResource(R.string.dlna_renderer),
            subtitle = stringResource(R.string.dlna_renderer_subtitle),
            keywords = listOf("DLNA", "UPnP", "renderer", "media renderer", "network player", "DLNA再生先", "ネットワーク再生"),
            checked = dlnaEnabled,
            activate = toggleDlnaRenderer,
        ),
    )
}

@Composable
private fun DownmixSettingsRow() {
    var showDownmix by remember { mutableStateOf(false) }
    val enabled by AppSettings.multichannelDownmixEnabled.collectAsStateWithLifecycle()
    val preampDb by AppSettings.multichannelDownmixPreampDb.collectAsStateWithLifecycle()
    SettingsRow(
        icon = Icons.Rounded.SurroundSound,
        title = stringResource(R.string.downmix_settings_title),
        subtitle = stringResource(R.string.downmix_settings_subtitle),
        value = if (enabled) "$preampDb dB" else stringResource(R.string.off),
        onClick = { showDownmix = true },
    )
    DownmixSettingsSheetHost(visible = showDownmix, onDismiss = { showDownmix = false })
}

@Composable
private fun PauseOnOutputDeviceChangeRow() {
    val enabled by AppSettings.pauseOnOutputDeviceChange.collectAsStateWithLifecycle()
    SettingsRow(
        icon = Icons.Rounded.Headphones,
        title = stringResource(R.string.pause_on_output_device_change),
        subtitle = stringResource(R.string.pause_on_output_device_change_subtitle),
        trailing = {
            Switch(
                checked = enabled,
                onCheckedChange = AppSettings::setPauseOnOutputDeviceChange,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                    checkedBorderColor = MaterialTheme.colorScheme.primary,
                ),
            )
        },
        onClick = { AppSettings.setPauseOnOutputDeviceChange(!enabled) },
    )
}

@Composable
private fun DlnaRendererRow() {
    val enabled by AppSettings.dlnaRendererEnabled.collectAsStateWithLifecycle()
    val warningAcknowledged by AppSettings.dlnaRendererWarningAcknowledged.collectAsStateWithLifecycle()
    var showWarning by remember { mutableStateOf(false) }
    val setEnabled: (Boolean) -> Unit = { value ->
        if (value && !warningAcknowledged) {
            showWarning = true
        } else {
            AppSettings.setDlnaRendererEnabled(value)
        }
    }
    DlnaRendererWarningDialog(
        visible = showWarning,
        onDismiss = { showWarning = false },
        onConfirm = {
            showWarning = false
            AppSettings.acknowledgeDlnaRendererWarning()
            AppSettings.setDlnaRendererEnabled(true)
        },
    )
    SettingsRow(
        icon = Icons.Rounded.Cast,
        title = stringResource(R.string.dlna_renderer),
        subtitle = stringResource(R.string.dlna_renderer_subtitle),
        trailing = {
            Switch(
                checked = enabled,
                onCheckedChange = setEnabled,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                    checkedBorderColor = MaterialTheme.colorScheme.primary,
                ),
            )
        },
        onClick = { setEnabled(!enabled) },
    )
}

@Composable
private fun DlnaRendererWarningDialog(
    visible: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    if (!visible) return
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dlna_renderer_warning_title)) },
        text = { Text(stringResource(R.string.dlna_renderer_warning_message)) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(R.string.enable))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}

@Composable
private fun PioneerMsrLibraryRow(deviceSupported: Boolean) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val libraryAvailable by PioneerMsrNative.libraryAvailable.collectAsStateWithLifecycle()
    var showImportWarning by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = withContext(Dispatchers.IO) { PioneerMsrNative.importLibrary(context, uri) }
            result.onSuccess {
                Toast.makeText(context, R.string.pioneer_msr_library_imported, Toast.LENGTH_SHORT).show()
            }.onFailure { error ->
                val message = if (error.message.orEmpty().startsWith("The selected file does not match an approved Pioneer MSR")) {
                    context.getString(R.string.pioneer_msr_library_not_approved)
                } else {
                    error.message?.takeIf(String::isNotBlank)
                        ?: context.getString(R.string.pioneer_msr_library_import_failed)
                }
                Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            }
        }
    }

    if (showImportWarning) {
        AlertDialog(
            onDismissRequest = { showImportWarning = false },
            title = { Text(stringResource(R.string.pioneer_msr_library_warning_title)) },
            text = { Text(stringResource(R.string.pioneer_msr_library_warning_message)) },
            confirmButton = {
                TextButton(onClick = {
                    showImportWarning = false
                    picker.launch(arrayOf("*/*"))
                }) {
                    Text(stringResource(R.string.pioneer_msr_choose_library))
                }
            },
            dismissButton = {
                TextButton(onClick = { showImportWarning = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    SettingsRow(
        icon = Icons.Rounded.AudioFile,
        title = stringResource(R.string.pioneer_msr_library_title),
        subtitle = stringResource(
            when {
                !deviceSupported -> R.string.pioneer_msr_unavailable
                libraryAvailable -> R.string.pioneer_msr_library_selected
                else -> R.string.pioneer_msr_library_missing
            },
        ),
        enabled = deviceSupported,
        trailing = {
            TextButton(
                enabled = deviceSupported,
                onClick = { showImportWarning = true },
            ) {
                Text(stringResource(R.string.pioneer_msr_choose_library))
            }
        },
        onClick = { if (deviceSupported) showImportWarning = true },
    )
}

@Composable
private fun DownmixSettingsSheetHost(visible: Boolean, onDismiss: () -> Unit) {
    if (visible) DownmixSettingsSheet(onDismiss = onDismiss)
}

@Composable
private fun PlaybackAudioProcessingSettingsRows(
    onOpenEqualizer: () -> Unit,
) {
    val spatialAudio by AppSettings.spatialAudio.collectAsStateWithLifecycle()
    val surround360Enabled by AppSettings.surround360Enabled.collectAsStateWithLifecycle()
    val panorama360Enabled by AppSettings.panorama360Enabled.collectAsStateWithLifecycle()
    val tpdfDitherEnabled by AppSettings.tpdfDitherEnabled.collectAsStateWithLifecycle()
    val channelSwapEnabled by AppSettings.channelSwapEnabled.collectAsStateWithLifecycle()
    val reverbEnabled by AppSettings.reverbEnabled.collectAsStateWithLifecycle()
    val diracAudioEnabled by AppSettings.diracAudioEnabled.collectAsStateWithLifecycle()
    val hideLosslessLabel by AppSettings.hideLosslessLabel.collectAsStateWithLifecycle()
    val hideExplicitBadge by AppSettings.hideExplicitBadge.collectAsStateWithLifecycle()

    SettingsRow(
        icon = Icons.Rounded.SurroundSound,
        title = stringResource(R.string.spatial_audio),
        subtitle = stringResource(R.string.spatial_audio_subtitle),
        trailing = {
            Switch(
                checked = spatialAudio,
                onCheckedChange = AppSettings::setSpatialAudio,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                    checkedBorderColor = MaterialTheme.colorScheme.primary,
                ),
            )
        },
        onClick = { AppSettings.setSpatialAudio(!spatialAudio) },
    )
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.SurroundSound,
        title = stringResource(R.string.surround_360),
        subtitle = stringResource(R.string.surround_360_subtitle),
        trailing = {
            Switch(
                checked = surround360Enabled,
                onCheckedChange = AppSettings::setSurround360Enabled,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                    checkedBorderColor = MaterialTheme.colorScheme.primary,
                ),
            )
        },
        onClick = { AppSettings.setSurround360Enabled(!surround360Enabled) },
    )
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.SurroundSound,
        title = stringResource(R.string.panorama_360),
        subtitle = stringResource(R.string.panorama_360_subtitle),
        trailing = {
            Switch(
                checked = panorama360Enabled,
                onCheckedChange = AppSettings::setPanorama360Enabled,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                    checkedBorderColor = MaterialTheme.colorScheme.primary,
                ),
            )
        },
        onClick = { AppSettings.setPanorama360Enabled(!panorama360Enabled) },
    )
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.Waves,
        title = stringResource(R.string.tpdf_dither),
        subtitle = stringResource(R.string.tpdf_dither_subtitle),
        trailing = {
            Switch(
                checked = tpdfDitherEnabled,
                onCheckedChange = AppSettings::setTpdfDitherEnabled,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                    checkedBorderColor = MaterialTheme.colorScheme.primary,
                ),
            )
        },
        onClick = { AppSettings.setTpdfDitherEnabled(!tpdfDitherEnabled) },
    )
    RowDivider()
    ChannelSwapSettingsRow(
        checked = channelSwapEnabled,
        onCheckedChange = AppSettings::setChannelSwapEnabled,
    )
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.SurroundSound,
        title = stringResource(R.string.reverb),
        subtitle = stringResource(R.string.reverb_subtitle),
        trailing = {
            Switch(
                checked = reverbEnabled,
                onCheckedChange = AppSettings::setReverbEnabled,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                    checkedBorderColor = MaterialTheme.colorScheme.primary,
                ),
            )
        },
        onClick = { AppSettings.setReverbEnabled(!reverbEnabled) },
    )
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.Tune,
        title = stringResource(R.string.equalizer),
        subtitle = stringResource(R.string.equalizer_subtitle),
        onClick = onOpenEqualizer,
    )
    RowDivider()
    DownmixSettingsRow()
    RowDivider()
    PauseOnOutputDeviceChangeRow()
    RowDivider()
    DlnaRendererRow()
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.SurroundSound,
        title = stringResource(R.string.dirac_audio_eq),
        subtitle = stringResource(R.string.dirac_audio_eq_subtitle),
        trailing = {
            Switch(
                checked = diracAudioEnabled,
                onCheckedChange = AppSettings::setDiracAudioEnabled,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                    checkedBorderColor = MaterialTheme.colorScheme.primary,
                ),
            )
        },
        onClick = { AppSettings.setDiracAudioEnabled(!diracAudioEnabled) },
    )
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.Headphones,
        title = stringResource(R.string.hide_lossless_label),
        subtitle = stringResource(R.string.hide_lossless_label_subtitle),
        trailing = {
            Switch(
                checked = hideLosslessLabel,
                onCheckedChange = AppSettings::setHideLosslessLabel,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                    checkedBorderColor = MaterialTheme.colorScheme.primary,
                ),
            )
        },
        onClick = { AppSettings.setHideLosslessLabel(!hideLosslessLabel) },
    )
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.Headphones,
        title = stringResource(R.string.hide_explicit_badge),
        subtitle = stringResource(R.string.hide_explicit_badge_subtitle),
        trailing = {
            Switch(
                checked = hideExplicitBadge,
                onCheckedChange = AppSettings::setHideExplicitBadge,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                    checkedBorderColor = MaterialTheme.colorScheme.primary,
                ),
            )
        },
        onClick = { AppSettings.setHideExplicitBadge(!hideExplicitBadge) },
    )
    RowDivider()
}

@Composable
private fun QueueHeaderControlSettingsRows() {
    val showShuffle by AppSettings.queueShowShuffleControl.collectAsStateWithLifecycle()
    val showRepeat by AppSettings.queueShowRepeatControl.collectAsStateWithLifecycle()
    val showAutoMix by AppSettings.queueShowAutoMixControl.collectAsStateWithLifecycle()
    val showAutoPlay by AppSettings.queueShowAutoPlayControl.collectAsStateWithLifecycle()
    SettingsRow(
        icon = BitChordIcons.Shuffle,
        title = stringResource(R.string.queue_show_shuffle_control),
        subtitle = stringResource(R.string.queue_show_shuffle_control_subtitle),
        trailing = {
            Switch(
                checked = showShuffle,
                onCheckedChange = AppSettings::setQueueShowShuffleControl,
            )
        },
        onClick = { AppSettings.setQueueShowShuffleControl(!showShuffle) },
    )
    RowDivider()
    SettingsRow(
        icon = BitChordIcons.Repeat,
        title = stringResource(R.string.queue_show_repeat_control),
        subtitle = stringResource(R.string.queue_show_repeat_control_subtitle),
        trailing = {
            Switch(
                checked = showRepeat,
                onCheckedChange = AppSettings::setQueueShowRepeatControl,
            )
        },
        onClick = { AppSettings.setQueueShowRepeatControl(!showRepeat) },
    )
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.AutoAwesome,
        title = stringResource(R.string.queue_show_automix_control),
        subtitle = stringResource(R.string.queue_show_automix_control_subtitle),
        trailing = {
            Switch(
                checked = showAutoMix,
                onCheckedChange = AppSettings::setQueueShowAutoMixControl,
            )
        },
        onClick = { AppSettings.setQueueShowAutoMixControl(!showAutoMix) },
    )
    RowDivider()
    SettingsRow(
        icon = BitChordIcons.Infinity,
        title = stringResource(R.string.queue_show_autoplay_control),
        subtitle = stringResource(R.string.queue_show_autoplay_control_subtitle),
        trailing = {
            Switch(
                checked = showAutoPlay,
                onCheckedChange = AppSettings::setQueueShowAutoPlayControl,
            )
        },
        onClick = { AppSettings.setQueueShowAutoPlayControl(!showAutoPlay) },
    )
}

@Composable
private fun queueHeaderControlSearchEntries(): List<SettingsSearchEntry> {
    val showShuffle by AppSettings.queueShowShuffleControl.collectAsStateWithLifecycle()
    val showRepeat by AppSettings.queueShowRepeatControl.collectAsStateWithLifecycle()
    val showAutoMix by AppSettings.queueShowAutoMixControl.collectAsStateWithLifecycle()
    val showAutoPlay by AppSettings.queueShowAutoPlayControl.collectAsStateWithLifecycle()
    return listOf(
        SettingsSearchEntry(
            title = stringResource(R.string.queue_show_shuffle_control),
            subtitle = stringResource(R.string.queue_show_shuffle_control_subtitle),
            keywords = listOf("queue", "shuffle", "再生キュー", "キュー", "シャッフル", "表示", "非表示"),
            checked = showShuffle,
        ) { AppSettings.setQueueShowShuffleControl(!showShuffle) },
        SettingsSearchEntry(
            title = stringResource(R.string.queue_show_repeat_control),
            subtitle = stringResource(R.string.queue_show_repeat_control_subtitle),
            keywords = listOf("queue", "repeat", "再生キュー", "キュー", "リピート", "繰り返し", "表示", "非表示"),
            checked = showRepeat,
        ) { AppSettings.setQueueShowRepeatControl(!showRepeat) },
        SettingsSearchEntry(
            title = stringResource(R.string.queue_show_automix_control),
            subtitle = stringResource(R.string.queue_show_automix_control_subtitle),
            keywords = listOf("queue", "automix", "再生キュー", "キュー", "自動ミックス", "表示", "非表示"),
            checked = showAutoMix,
        ) { AppSettings.setQueueShowAutoMixControl(!showAutoMix) },
        SettingsSearchEntry(
            title = stringResource(R.string.queue_show_autoplay_control),
            subtitle = stringResource(R.string.queue_show_autoplay_control_subtitle),
            keywords = listOf("queue", "autoplay", "再生キュー", "キュー", "自動再生", "表示", "非表示"),
            checked = showAutoPlay,
        ) { AppSettings.setQueueShowAutoPlayControl(!showAutoPlay) },
    )
}

@Composable
private fun hideExplicitBadgeSearchEntry(): SettingsSearchEntry {
    val hidden by AppSettings.hideExplicitBadge.collectAsStateWithLifecycle()
    return SettingsSearchEntry(
        title = stringResource(R.string.hide_explicit_badge),
        subtitle = stringResource(R.string.hide_explicit_badge_subtitle),
        keywords = listOf(
            "explicit", "youtube", "age restriction", "mature", "E badge", "E mark",
            "露骨な表現", "年齢制限", "Eマーク", "YouTube", "表示", "非表示",
        ),
        checked = hidden,
    ) { AppSettings.setHideExplicitBadge(!hidden) }
}

@Composable
private fun LyricsEditorArtworkColorSettingsRow() {
    val enabled by AppSettings.lyricsEditorUsesPlayerDesign.collectAsStateWithLifecycle()
    SettingsRow(
        icon = Icons.Rounded.Palette,
        title = stringResource(R.string.lyrics_editor_artwork_color),
        subtitle = stringResource(R.string.lyrics_editor_artwork_color_subtitle),
        trailing = {
            Switch(
                checked = enabled,
                onCheckedChange = AppSettings::setLyricsEditorUsesPlayerDesign,
            )
        },
        onClick = { AppSettings.setLyricsEditorUsesPlayerDesign(!enabled) },
    )
}

@Composable
private fun PlayerDetailsMenuGlassSettingsRow() {
    val enabled by AppSettings.playerDetailsMenuGlass.collectAsStateWithLifecycle()
    SettingsRow(
        icon = Icons.Rounded.BlurOn,
        title = stringResource(R.string.player_details_menu_glass),
        subtitle = stringResource(R.string.player_details_menu_glass_subtitle),
        trailing = {
            Switch(
                checked = enabled,
                onCheckedChange = AppSettings::setPlayerDetailsMenuGlass,
            )
        },
        onClick = { AppSettings.setPlayerDetailsMenuGlass(!enabled) },
    )
}

@Composable
private fun playerDetailsMenuGlassSearchEntry(): SettingsSearchEntry {
    val enabled by AppSettings.playerDetailsMenuGlass.collectAsStateWithLifecycle()
    return SettingsSearchEntry(
        title = stringResource(R.string.player_details_menu_glass),
        subtitle = stringResource(R.string.player_details_menu_glass_subtitle),
        keywords = listOf(
            "player details", "player menu", "glass", "frosted", "blur", "bookmark", "sleep timer",
            "プレイヤー詳細", "詳細メニュー", "すりガラス", "ガラス", "ぼかし", "曲の栞", "スリープタイマー",
        ),
        checked = enabled,
    ) { AppSettings.setPlayerDetailsMenuGlass(!enabled) }
}

@Composable
private fun lyricsEditorArtworkColorSearchEntry(): SettingsSearchEntry {
    val enabled by AppSettings.lyricsEditorUsesPlayerDesign.collectAsStateWithLifecycle()
    return SettingsSearchEntry(
        title = stringResource(R.string.lyrics_editor_artwork_color),
        subtitle = stringResource(R.string.lyrics_editor_artwork_color_subtitle),
        keywords = listOf("lyrics", "editor", "player design", "player background", "artwork color", "歌詞", "エディター", "プレイヤー", "プレイヤー背景", "色"),
        checked = enabled,
    ) { AppSettings.setLyricsEditorUsesPlayerDesign(!enabled) }
}

@Composable
private fun supplementalSettingsSearchEntries(
    hierarchicalNavigation: Boolean,
    bitChordCategoryStyle: Boolean,
    autoFetchYoutubeLyrics: Boolean,
    lyricsWebSearchQuery: String,
    removeNeteaseCredits: Boolean,
    keepJapaneseNeteaseLines: Boolean,
    removeNeteaseBraceCredits: Boolean,
    convertNeteaseToJapaneseKanji: Boolean,
    removeQqMusicMetadata: Boolean,
    removeQqMusicTimestampArtifacts: Boolean,
    convertFollowLyricsToJapaneseKanji: Boolean,
    convertFollowLyricsSimplifiedToJapaneseKanji: Boolean,
    removeFollowLyricsCreditRows: Boolean,
    convertKugouToJapaneseKanji: Boolean,
    removeKugouLyricMetadata: Boolean,
    lyricsDebugLogs: Boolean,
    bitPerfectMode: BitPerfectMode,
    convertForLimitedDac: Boolean,
    usbAllowFixedVolume: Boolean,
    retroPlayerBackgroundLabel: String,
    onEditLyricsSearchQuery: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenRetroPlayerBackground: () -> Unit,
    onConfirmUsbFixedVolume: () -> Unit,
): List<SettingsSearchEntry> {
    val removeKuwoTrailingTimestamp by AppSettings.removeKuwoTrailingTimestamp.collectAsStateWithLifecycle()
    val convertLyricsTraditionalKanji by AppSettings.convertLyricsTraditionalToJapaneseKanji.collectAsStateWithLifecycle()
    return listOf(
    SettingsSearchEntry(
        title = stringResource(R.string.settings_hierarchical_navigation),
        subtitle = stringResource(R.string.settings_hierarchical_navigation_subtitle),
        keywords = listOf("settings", "categories", "hierarchy", "設定", "カテゴリ", "階層"),
        checked = hierarchicalNavigation,
    ) { AppSettings.setSettingsHierarchicalNavigation(!hierarchicalNavigation) },
    SettingsSearchEntry(
        title = stringResource(R.string.settings_bitchord_category_style),
        subtitle = stringResource(R.string.settings_bitchord_category_style_subtitle),
        keywords = listOf("settings", "categories", "BitChord", "cards", "設定", "カテゴリ", "カード", "BitChord風"),
        checked = bitChordCategoryStyle,
    ) { AppSettings.setSettingsBitChordCategoryStyle(!bitChordCategoryStyle) },
    SettingsSearchEntry(
        title = stringResource(R.string.auto_fetch_lyrics_on_youtube_playback),
        subtitle = stringResource(R.string.auto_fetch_lyrics_on_youtube_playback_subtitle),
        keywords = listOf("lyrics", "youtube", "automatic", "歌詞", "YouTube", "自動取得", "自動検索"),
        checked = autoFetchYoutubeLyrics,
    ) { AppSettings.setAutoFetchLyricsOnYoutubePlayback(!autoFetchYoutubeLyrics) },
    SettingsSearchEntry(
        title = stringResource(R.string.lyrics_web_search_query),
        subtitle = stringResource(R.string.lyrics_web_search_query_subtitle),
        keywords = listOf("lyrics", "web", "search", "query", "browser", "歌詞", "検索", "クエリ", "ブラウザ"),
        valueLabel = lyricsWebSearchQuery,
        activate = onEditLyricsSearchQuery,
    ),
    SettingsSearchEntry(
        title = stringResource(R.string.remove_netease_lyric_credits),
        subtitle = stringResource(R.string.remove_netease_lyric_credits_subtitle),
        keywords = listOf("lyrics", "netease", "credits", "composer", "歌詞", "NetEase", "作詞", "作曲", "編曲"),
        checked = removeNeteaseCredits,
    ) { AppSettings.setRemoveNeteaseLyricCredits(!removeNeteaseCredits) },
    SettingsSearchEntry(
        title = stringResource(R.string.keep_japanese_netease_lyrics),
        subtitle = stringResource(R.string.keep_japanese_netease_lyrics_subtitle),
        keywords = listOf("lyrics", "netease", "japanese", "chinese", "歌詞", "日本語", "中国語", "NetEase"),
        checked = keepJapaneseNeteaseLines,
    ) { AppSettings.setKeepJapaneseNeteaseLyricLines(!keepJapaneseNeteaseLines) },
    SettingsSearchEntry(
        title = stringResource(R.string.remove_netease_brace_credits),
        subtitle = stringResource(R.string.remove_netease_brace_credits_subtitle),
        keywords = listOf("lyrics", "netease", "credits", "braces", "composer", "歌詞", "NetEase", "作曲", "括弧"),
        checked = removeNeteaseBraceCredits,
    ) { AppSettings.setRemoveNeteaseLeadingBraceCredits(!removeNeteaseBraceCredits) },
    SettingsSearchEntry(
        title = stringResource(R.string.netease_japanese_kanji),
        subtitle = stringResource(R.string.netease_japanese_kanji_subtitle),
        keywords = listOf("lyrics", "netease", "simplified chinese", "japanese kanji", "歌詞", "NetEase", "簡体字", "日本語漢字"),
        checked = convertNeteaseToJapaneseKanji,
    ) { AppSettings.setConvertNeteaseToJapaneseKanji(!convertNeteaseToJapaneseKanji) },
    SettingsSearchEntry(
        title = stringResource(R.string.remove_qq_music_lyric_metadata),
        subtitle = stringResource(R.string.remove_qq_music_lyric_metadata_subtitle),
        keywords = listOf("lyrics", "QQ Music", "credits", "composer", "arranger", "歌詞", "QQ", "作曲", "編曲", "曲名"),
        checked = removeQqMusicMetadata,
    ) { AppSettings.setRemoveQqMusicLyricMetadata(!removeQqMusicMetadata) },
    SettingsSearchEntry(
        title = stringResource(R.string.remove_qq_music_timestamp_artifacts),
        subtitle = stringResource(R.string.remove_qq_music_timestamp_artifacts_subtitle),
        keywords = listOf("lyrics", "QQ Music", "numbers", "timestamps", "artifact", "歌詞", "数字", "時刻", "QQ"),
        checked = removeQqMusicTimestampArtifacts,
    ) { AppSettings.setRemoveQqMusicTimestampArtifacts(!removeQqMusicTimestampArtifacts) },
    SettingsSearchEntry(
        title = stringResource(R.string.followlyrics_japanese_kanji),
        subtitle = stringResource(R.string.followlyrics_japanese_kanji_subtitle),
        keywords = listOf("lyrics", "followlyrics", "traditional chinese", "japanese", "繁体字", "日本語漢字", "歌詞"),
        checked = convertFollowLyricsToJapaneseKanji,
    ) { AppSettings.setConvertFollowLyricsToJapaneseKanji(!convertFollowLyricsToJapaneseKanji) },
    SettingsSearchEntry(
        title = stringResource(R.string.followlyrics_simplified_japanese_kanji),
        subtitle = stringResource(R.string.followlyrics_simplified_japanese_kanji_subtitle),
        keywords = listOf("lyrics", "followlyrics", "simplified chinese", "japanese kanji", "簡体字", "日本語漢字", "歌詞"),
        checked = convertFollowLyricsSimplifiedToJapaneseKanji,
    ) { AppSettings.setConvertFollowLyricsSimplifiedToJapaneseKanji(!convertFollowLyricsSimplifiedToJapaneseKanji) },
    SettingsSearchEntry(
        title = stringResource(R.string.remove_followlyrics_credit_rows),
        subtitle = stringResource(R.string.remove_followlyrics_credit_rows_subtitle),
        keywords = listOf("lyrics", "followlyrics", "credits", "lyricist", "composer", "歌詞", "作詞", "作曲", "作者"),
        checked = removeFollowLyricsCreditRows,
    ) { AppSettings.setRemoveFollowLyricsCreditRows(!removeFollowLyricsCreditRows) },
    SettingsSearchEntry(
        title = stringResource(R.string.kugou_japanese_kanji),
        subtitle = stringResource(R.string.kugou_japanese_kanji_subtitle),
        keywords = listOf("lyrics", "kugou", "simplified chinese", "japanese kanji", "簡体字", "日本語漢字", "歌詞"),
        checked = convertKugouToJapaneseKanji,
    ) { AppSettings.setConvertKugouToJapaneseKanji(!convertKugouToJapaneseKanji) },
    SettingsSearchEntry(
        title = stringResource(R.string.remove_kugou_lyric_metadata),
        subtitle = stringResource(R.string.remove_kugou_lyric_metadata_subtitle),
        keywords = listOf("lyrics", "kugou", "title", "credits", "songwriter", "歌詞", "曲名", "作詞", "作曲", "クレジット"),
        checked = removeKugouLyricMetadata,
    ) { AppSettings.setRemoveKugouLyricMetadata(!removeKugouLyricMetadata) },
    SettingsSearchEntry(
        title = stringResource(R.string.remove_kuwo_trailing_timestamp),
        subtitle = stringResource(R.string.remove_kuwo_trailing_timestamp_subtitle),
        keywords = listOf("lyrics", "kuwo", "timestamp", "credits", "simplified chinese", "歌詞", "Kuwo", "末尾", "簡体字", "タイムスタンプ", "クレジット"),
        checked = removeKuwoTrailingTimestamp,
    ) { AppSettings.setRemoveKuwoTrailingTimestamp(!removeKuwoTrailingTimestamp) },
    SettingsSearchEntry(
        title = stringResource(R.string.lyrics_traditional_japanese_kanji),
        subtitle = stringResource(R.string.lyrics_traditional_japanese_kanji_subtitle),
        keywords = listOf("lyrics", "traditional chinese", "japanese kanji", "繁体字", "日本語漢字", "歌詞"),
        checked = convertLyricsTraditionalKanji,
    ) { AppSettings.setConvertLyricsTraditionalToJapaneseKanji(!convertLyricsTraditionalKanji) },
    SettingsSearchEntry(
        title = stringResource(R.string.lyrics_debug_logs),
        subtitle = stringResource(R.string.lyrics_debug_logs_subtitle),
        keywords = listOf("lyrics", "debug", "logs", "歌詞", "デバッグ", "ログ"),
        checked = lyricsDebugLogs,
    ) { AppSettings.setShowLyricsLogs(!lyricsDebugLogs) },
    SettingsSearchEntry(
        title = stringResource(R.string.equalizer),
        subtitle = stringResource(R.string.equalizer_subtitle),
        keywords = listOf("audio", "sound", "EQ", "equalizer", "イコライザー", "音質"),
        activate = onOpenEqualizer,
    ),
    SettingsSearchEntry(
        title = stringResource(R.string.convert_for_limited_dac),
        subtitle = stringResource(R.string.convert_for_limited_dac_subtitle),
        keywords = listOf("DAC", "USB", "bit perfect", "format conversion", "ビットパーフェクト", "変換"),
        checked = convertForLimitedDac,
        enabled = bitPerfectMode != BitPerfectMode.OFF,
        activate = {
            if (bitPerfectMode != BitPerfectMode.OFF) {
                AppSettings.setConvertForLimitedDac(!convertForLimitedDac)
            }
        },
    ),
    SettingsSearchEntry(
        title = stringResource(R.string.usb_allow_fixed_volume),
        subtitle = stringResource(R.string.usb_allow_fixed_volume_subtitle),
        keywords = listOf("USB DAC", "fixed volume", "volume", "USB DAC", "固定音量", "音量"),
        checked = usbAllowFixedVolume,
        enabled = bitPerfectMode == BitPerfectMode.USB_DIRECT,
        activate = {
            if (bitPerfectMode == BitPerfectMode.USB_DIRECT) {
                if (usbAllowFixedVolume) AppSettings.setUsbAllowFixedVolume(false)
                else onConfirmUsbFixedVolume()
            }
        },
    ),
    SettingsSearchEntry(
        title = stringResource(R.string.retro_player_background),
        subtitle = retroPlayerBackgroundLabel,
        keywords = listOf("retro", "player", "background", "black", "artwork", "レトロ", "背景", "黒", "アルバムアート"),
        valueLabel = retroPlayerBackgroundLabel,
        activate = onOpenRetroPlayerBackground,
    ),
    )
}

@Composable
private fun KuwoTrailingTimestampSettingRow() {
    val enabled by AppSettings.removeKuwoTrailingTimestamp.collectAsStateWithLifecycle()
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.DeleteSweep,
        title = stringResource(R.string.remove_kuwo_trailing_timestamp),
        subtitle = stringResource(R.string.remove_kuwo_trailing_timestamp_subtitle),
        trailing = {
            Switch(
                checked = enabled,
                onCheckedChange = AppSettings::setRemoveKuwoTrailingTimestamp,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                    checkedBorderColor = MaterialTheme.colorScheme.primary,
                ),
            )
        },
        onClick = { AppSettings.setRemoveKuwoTrailingTimestamp(!enabled) },
    )
}

@Composable
private fun LyricsTraditionalKanjiSettingRow() {
    val enabled by AppSettings.convertLyricsTraditionalToJapaneseKanji.collectAsStateWithLifecycle()
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.Language,
        title = stringResource(R.string.lyrics_traditional_japanese_kanji),
        subtitle = stringResource(R.string.lyrics_traditional_japanese_kanji_subtitle),
        trailing = {
            Switch(
                checked = enabled,
                onCheckedChange = AppSettings::setConvertLyricsTraditionalToJapaneseKanji,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                    checkedBorderColor = MaterialTheme.colorScheme.primary,
                ),
            )
        },
        onClick = { AppSettings.setConvertLyricsTraditionalToJapaneseKanji(!enabled) },
    )
}

private enum class SettingsSearchCategory(val titleRes: Int, val icon: ImageVector) {
    PLAYBACK(R.string.settings_category_playback, Icons.Rounded.Headphones),
    PLAYER(R.string.settings_category_player, Icons.Rounded.PlayArrow),
    LOCK_SCREEN(R.string.settings_category_lock_screen, Icons.Rounded.Lock),
    MODELS(R.string.model_sources, Icons.Rounded.Memory),
    LYRICS(R.string.settings_category_lyrics, Icons.AutoMirrored.Rounded.Notes),
    LIBRARY(R.string.settings_category_library, Icons.Rounded.LibraryMusic),
    RADIO(R.string.settings_category_radio, Icons.Rounded.Radio),
    APPEARANCE(R.string.settings_category_appearance, Icons.Rounded.Brightness4),
    CONNECTIONS(R.string.settings_category_connections, Icons.Rounded.Cloud),
    SYSTEM(R.string.settings_category_system, Icons.Rounded.Settings),
    OTHER(R.string.settings_category_other, Icons.Rounded.MoreHoriz),
}

private fun settingsSearchCategory(text: String): SettingsSearchCategory {
    val value = text.lowercase(Locale.ROOT)
    return when {
        listOf("lock screen", "lockscreen", "keyguard", "ロック画面", "ロック画面プレイヤー").any(value::contains) -> SettingsSearchCategory.LOCK_SCREEN
        listOf("lyrics", "歌詞", "lrc", "歌詞ソース").any(value::contains) -> SettingsSearchCategory.LYRICS
        listOf("radio", "radiko", "onsen", "音泉", "ラジオ", "録音").any(value::contains) -> SettingsSearchCategory.RADIO
        listOf("appearance", "theme", "color", "colour", "font", "artwork", "blur", "icon", "animation", "widget", "ウィジェット", "外観", "テーマ", "色", "フォント", "アートワーク", "ぼかし", "アイコン").any(value::contains) -> SettingsSearchCategory.APPEARANCE
        listOf("library", "folder", "playlist", "album", "artist", "collection", "download", "history", "replay", "tab", "local", "grid", "columns", "ライブラリ", "フォルダ", "プレイリスト", "アルバム", "アーティスト", "コレクション", "ダウンロード", "履歴", "再生まとめ", "タブ", "ローカル", "グリッド", "列").any(value::contains) -> SettingsSearchCategory.LIBRARY
        listOf("server", "youtube", "spotify", "canvas", "deezer", "source", "online", "network", "webdav", "smb", "last.fm", "listenbrainz", "discord", "signature", "サーバー", "音源", "ソース", "オンライン", "通信", "署名").any(value::contains) -> SettingsSearchCategory.CONNECTIONS
        listOf("playback", "audio", "sound", "volume", "quality", "equalizer", "dac", "crossfade", "reverb", "spatial", "seek", "speed", "pitch", "再生", "音質", "音量", "イコライザー", "音声", "速度", "ピッチ", "シーク").any(value::contains) -> SettingsSearchCategory.PLAYBACK
        listOf("player", "queue", "timer", "control", "chromecast", "favorite", "media", "プレイヤー", "キュー", "タイマー", "操作", "お気に入り", "キャスト").any(value::contains) -> SettingsSearchCategory.PLAYER
        listOf("status bar", "navigation bar", "system", "backup", "import", "export", "storage", "language", "performance", "screen", "settings", "app", "ステータスバー", "ナビゲーションバー", "バックアップ", "インポート", "エクスポート", "ストレージ", "言語", "パフォーマンス", "画面", "設定", "アプリ").any(value::contains) -> SettingsSearchCategory.SYSTEM
        else -> SettingsSearchCategory.OTHER
    }
}

@Composable
private fun rememberOverlayPermissionGranted(context: Context): Boolean {
    var granted by remember(context) { mutableStateOf(LockScreenAccess.granted(context)) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(context, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) granted = LockScreenAccess.granted(context)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    return granted
}

@Composable
private fun lockScreenPlayerSearchEntries(): List<SettingsSearchEntry> {
    val context = LocalContext.current
    var enableOnReturn by rememberSaveable { mutableStateOf(false) }
    val enabled by AppSettings.lockScreenPlayer.collectAsStateWithLifecycle()
    val paused by AppSettings.lockScreenWhenPaused.collectAsStateWithLifecycle()
    val largeClock by AppSettings.lockScreenLargeClock.collectAsStateWithLifecycle()
    val animatedArtwork by AppSettings.lockScreenAnimatedArtwork.collectAsStateWithLifecycle()
    val tallArtwork by AppSettings.lockScreenTallArtwork.collectAsStateWithLifecycle()
    val quickActions by AppSettings.lockScreenQuickActions.collectAsStateWithLifecycle()
    val cameraAction by AppSettings.lockScreenCameraAction.collectAsStateWithLifecycle()
    val appleFlashlight by AppSettings.lockScreenAppleFlashlight.collectAsStateWithLifecycle()
    val overlayGranted = rememberOverlayPermissionGranted(context)
    LaunchedEffect(overlayGranted, enableOnReturn) {
        if (overlayGranted && enableOnReturn) {
            enableOnReturn = false
            AppSettings.setLockScreenPlayer(true)
        }
    }

    return listOf(
        SettingsSearchEntry(
            title = stringResource(R.string.lock_screen_player),
            subtitle = stringResource(
                if (overlayGranted) R.string.lock_screen_player_subtitle
                else R.string.lock_screen_player_permission_subtitle,
            ),
            keywords = listOf("lock screen", "lockscreen", "keyguard", "overlay", "ロック画面", "重ねて表示"),
            checked = enabled,
            activate = {
                if (enabled) AppSettings.setLockScreenPlayer(false)
                else if (overlayGranted) AppSettings.setLockScreenPlayer(true)
                else {
                    enableOnReturn = true
                    LockScreenAccess.openSettings(context)
                }
            },
        ),
        SettingsSearchEntry(
            title = stringResource(R.string.lock_screen_when_paused),
            subtitle = stringResource(R.string.lock_screen_when_paused_subtitle),
            keywords = listOf("paused", "pause", "lock screen", "一時停止", "ロック画面"),
            checked = paused,
            enabled = enabled,
            activate = { AppSettings.setLockScreenWhenPaused(!paused) },
        ),
        SettingsSearchEntry(
            title = stringResource(R.string.lock_screen_clock),
            subtitle = stringResource(R.string.lock_screen_clock_subtitle),
            keywords = listOf("clock", "time", "large", "compact", "時計", "時刻", "ロック画面"),
            valueLabel = stringResource(if (largeClock) R.string.lock_screen_clock_large else R.string.lock_screen_clock_compact),
            enabled = enabled,
            activate = { AppSettings.setLockScreenLargeClock(!largeClock) },
        ),
        SettingsSearchEntry(
            title = stringResource(R.string.lock_screen_animated_artwork),
            subtitle = stringResource(R.string.lock_screen_animated_artwork_subtitle),
            keywords = listOf("canvas", "motion", "video", "アニメーション", "動く", "ロック画面"),
            checked = animatedArtwork,
            enabled = enabled,
            activate = { AppSettings.setLockScreenAnimatedArtwork(!animatedArtwork) },
        ),
        SettingsSearchEntry(
            title = stringResource(R.string.lock_screen_tall_artwork),
            subtitle = stringResource(R.string.lock_screen_tall_artwork_subtitle),
            keywords = listOf("portrait", "tall", "artwork", "縦長", "アートワーク", "ロック画面"),
            checked = tallArtwork,
            enabled = enabled,
            activate = { AppSettings.setLockScreenTallArtwork(!tallArtwork) },
        ),
        SettingsSearchEntry(
            title = stringResource(R.string.lock_screen_quick_actions),
            subtitle = stringResource(R.string.lock_screen_quick_actions_subtitle),
            keywords = listOf("flashlight", "camera", "bit chord", "ライト", "カメラ", "ロック画面"),
            checked = quickActions,
            enabled = enabled,
            activate = { AppSettings.setLockScreenQuickActions(!quickActions) },
        ),
        SettingsSearchEntry(
            title = stringResource(R.string.lock_screen_apple_flashlight),
            subtitle = stringResource(R.string.lock_screen_apple_flashlight_subtitle),
            keywords = listOf("flashlight", "torch", "apple", "icon", "ライト", "アイコン", "ロック画面"),
            checked = appleFlashlight,
            enabled = enabled && quickActions,
            activate = { AppSettings.setLockScreenAppleFlashlight(!appleFlashlight) },
        ),
        SettingsSearchEntry(
            title = stringResource(R.string.lock_screen_secondary_action),
            subtitle = stringResource(R.string.lock_screen_quick_actions_subtitle),
            keywords = listOf("camera", "bit chord", "open app", "ライトとカメラ", "ライトとBitChord", "ロック画面"),
            valueLabel = stringResource(if (cameraAction) R.string.lock_screen_action_camera else R.string.lock_screen_action_bit_chord),
            enabled = enabled && quickActions,
            activate = { AppSettings.setLockScreenCameraAction(!cameraAction) },
        ),
    )
}

@Composable
private fun LockScreenPlayerSettingsGroup() {
    val context = LocalContext.current
    var enableOnReturn by rememberSaveable { mutableStateOf(false) }
    val enabled by AppSettings.lockScreenPlayer.collectAsStateWithLifecycle()
    val paused by AppSettings.lockScreenWhenPaused.collectAsStateWithLifecycle()
    val largeClock by AppSettings.lockScreenLargeClock.collectAsStateWithLifecycle()
    val animatedArtwork by AppSettings.lockScreenAnimatedArtwork.collectAsStateWithLifecycle()
    val tallArtwork by AppSettings.lockScreenTallArtwork.collectAsStateWithLifecycle()
    val quickActions by AppSettings.lockScreenQuickActions.collectAsStateWithLifecycle()
    val cameraAction by AppSettings.lockScreenCameraAction.collectAsStateWithLifecycle()
    val appleFlashlight by AppSettings.lockScreenAppleFlashlight.collectAsStateWithLifecycle()
    val overlayGranted = rememberOverlayPermissionGranted(context)
    LaunchedEffect(overlayGranted, enableOnReturn) {
        if (overlayGranted && enableOnReturn) {
            enableOnReturn = false
            AppSettings.setLockScreenPlayer(true)
        }
    }

    SettingsGroup(
        header = stringResource(R.string.lock_screen_player),
        footer = stringResource(R.string.lock_screen_footer),
    ) {
        SettingsRow(
            icon = Icons.Rounded.Lock,
            title = stringResource(R.string.lock_screen_player),
            subtitle = stringResource(
                if (overlayGranted) R.string.lock_screen_player_subtitle
                else R.string.lock_screen_player_permission_subtitle,
            ),
            trailing = {
                Switch(
                    checked = enabled,
                    onCheckedChange = { turnOn ->
                        if (!turnOn) AppSettings.setLockScreenPlayer(false)
                        else if (overlayGranted) AppSettings.setLockScreenPlayer(true)
                        else {
                            enableOnReturn = true
                            LockScreenAccess.openSettings(context)
                        }
                    },
                )
            },
            onClick = {
                if (enabled) AppSettings.setLockScreenPlayer(false)
                else if (overlayGranted) AppSettings.setLockScreenPlayer(true)
                else {
                    enableOnReturn = true
                    LockScreenAccess.openSettings(context)
                }
            },
        )
        RowDivider()
        SettingsRow(
            icon = Icons.Rounded.Pause,
            title = stringResource(R.string.lock_screen_when_paused),
            subtitle = stringResource(R.string.lock_screen_when_paused_subtitle),
            trailing = {
                Switch(
                    checked = paused,
                    enabled = enabled,
                    onCheckedChange = AppSettings::setLockScreenWhenPaused,
                )
            },
            enabled = enabled,
            onClick = { if (enabled) AppSettings.setLockScreenWhenPaused(!paused) },
        )
        RowDivider()
        SettingsRow(
            icon = Icons.Rounded.Schedule,
            title = stringResource(R.string.lock_screen_clock),
            subtitle = stringResource(R.string.lock_screen_clock_subtitle),
        )
        SegmentedControl(
            options = listOf(
                stringResource(R.string.lock_screen_clock_large),
                stringResource(R.string.lock_screen_clock_compact),
            ),
            selectedIndex = if (largeClock) 0 else 1,
            enabled = enabled,
            onSelect = { AppSettings.setLockScreenLargeClock(it == 0) },
            modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 14.dp),
        )
        RowDivider()
        SettingsRow(
            icon = Icons.Rounded.AutoAwesome,
            title = stringResource(R.string.lock_screen_animated_artwork),
            subtitle = stringResource(R.string.lock_screen_animated_artwork_subtitle),
            trailing = {
                Switch(
                    checked = animatedArtwork,
                    enabled = enabled,
                    onCheckedChange = AppSettings::setLockScreenAnimatedArtwork,
                )
            },
            enabled = enabled,
            onClick = { if (enabled) AppSettings.setLockScreenAnimatedArtwork(!animatedArtwork) },
        )
        RowDivider()
        SettingsRow(
            icon = Icons.Rounded.Fullscreen,
            title = stringResource(R.string.lock_screen_tall_artwork),
            subtitle = stringResource(R.string.lock_screen_tall_artwork_subtitle),
            trailing = {
                Switch(
                    checked = tallArtwork,
                    enabled = enabled,
                    onCheckedChange = AppSettings::setLockScreenTallArtwork,
                )
            },
            enabled = enabled,
            onClick = { if (enabled) AppSettings.setLockScreenTallArtwork(!tallArtwork) },
        )
        RowDivider()
        SettingsRow(
            icon = Icons.Rounded.FlashOn,
            title = stringResource(R.string.lock_screen_quick_actions),
            subtitle = stringResource(R.string.lock_screen_quick_actions_subtitle),
            trailing = {
                Switch(
                    checked = quickActions,
                    enabled = enabled,
                    onCheckedChange = AppSettings::setLockScreenQuickActions,
                )
            },
            enabled = enabled,
            onClick = { if (enabled) AppSettings.setLockScreenQuickActions(!quickActions) },
        )
        RowDivider()
        SettingsRow(
            icon = Icons.Rounded.FlashOn,
            title = stringResource(R.string.lock_screen_apple_flashlight),
            subtitle = stringResource(R.string.lock_screen_apple_flashlight_subtitle),
            trailing = {
                Switch(
                    checked = appleFlashlight,
                    enabled = enabled && quickActions,
                    onCheckedChange = AppSettings::setLockScreenAppleFlashlight,
                )
            },
            enabled = enabled && quickActions,
            onClick = { if (enabled && quickActions) AppSettings.setLockScreenAppleFlashlight(!appleFlashlight) },
        )
        RowDivider()
        SettingsRow(
            icon = if (cameraAction) Icons.Rounded.CameraAlt else Icons.Rounded.PlayArrow,
            title = stringResource(R.string.lock_screen_secondary_action),
            subtitle = stringResource(R.string.lock_screen_quick_actions_subtitle),
            enabled = enabled && quickActions,
        )
        SegmentedControl(
            options = listOf(
                stringResource(R.string.lock_screen_action_bit_chord),
                stringResource(R.string.lock_screen_action_camera),
            ),
            selectedIndex = if (cameraAction) 1 else 0,
            enabled = enabled && quickActions,
            onSelect = { AppSettings.setLockScreenCameraAction(it == 1) },
            modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 14.dp),
        )
    }
}

@Composable
private fun SettingsCategoryNavigationPage(
    selectedCategory: SettingsSearchCategory?,
    entries: List<SettingsSearchEntry>,
    bitChordStyle: Boolean,
    onSelectCategory: (String?) -> Unit,
) {
    if (selectedCategory == null) {
        val availableCategories = SettingsSearchCategory.entries.filter { category ->
            category == SettingsSearchCategory.MODELS || entries.any { it.category == category }
        }
        if (bitChordStyle) {
            SettingsGroup {
                availableCategories.forEachIndexed { index, category ->
                    if (index > 0) RowDivider()
                    SettingsRow(
                        icon = category.icon,
                        title = stringResource(category.titleRes),
                        trailing = { Chevron() },
                        onClick = { onSelectCategory(category.name) },
                    )
                }
            }
        } else {
            SettingsGroup(header = stringResource(R.string.settings_categories)) {
                availableCategories.forEachIndexed { index, category ->
                    if (index > 0) RowDivider()
                    SettingsRow(
                        icon = Icons.Rounded.Tune,
                        title = stringResource(category.titleRes),
                        subtitle = stringResource(R.string.settings_category_entry_count, entries.count { it.category == category }),
                        trailing = { Chevron() },
                        onClick = { onSelectCategory(category.name) },
                    )
                }
            }
        }
        return
    }

    val categoryEntries = entries.filter { it.category == selectedCategory }
    if (bitChordStyle) {
        SettingsGroup {
            SettingsRow(
                icon = Icons.Rounded.Settings,
                title = stringResource(R.string.settings_all_categories),
                trailing = { Chevron() },
                onClick = { onSelectCategory(null) },
            )
            if (categoryEntries.isNotEmpty()) RowDivider()
            SettingsSearchEntryRows(categoryEntries)
        }
    } else {
        SettingsGroup(header = stringResource(R.string.settings_categories)) {
            SettingsRow(
                icon = Icons.Rounded.Settings,
                title = stringResource(R.string.settings_all_categories),
                trailing = { Chevron() },
                onClick = { onSelectCategory(null) },
            )
        }
        SettingsGroup(header = stringResource(selectedCategory.titleRes)) {
            SettingsSearchEntryRows(categoryEntries)
        }
    }
    if (selectedCategory == SettingsSearchCategory.MODELS) ModelSourcesSettingsGroup()
}

/** Normalize labels and aliases so spacing, punctuation, and full-width text do not hide settings. */
private fun settingsSearchMatches(entry: SettingsSearchEntry, rawQuery: String): Boolean {
    fun normalize(value: String): String = Normalizer.normalize(value, Normalizer.Form.NFKC)
        .lowercase(Locale.ROOT)
        .filter { it.isLetterOrDigit() }

    val terms = rawQuery.trim()
        .split(Regex("\\s+"))
        .map(::normalize)
        .filter { it.isNotEmpty() }
    if (terms.isEmpty()) return false

    val haystack = normalize("${entry.title} ${entry.subtitle} ${entry.keywords.joinToString(" ")}")
    return terms.all { term -> haystack.contains(term) }
}

@Composable
private fun miniPlayerSwipeDownDismissSearchEntry(): SettingsSearchEntry {
    val checked by AppSettings.miniPlayerSwipeDownDismisses.collectAsStateWithLifecycle()
    return SettingsSearchEntry(
        stringResource(R.string.mini_player_swipe_down_dismisses),
        stringResource(R.string.mini_player_swipe_down_dismisses_subtitle),
        listOf("mini player", "swipe down", "dismiss", "close", "ミニプレイヤー", "下スワイプ", "閉じる"),
        checked,
    ) { AppSettings.setMiniPlayerSwipeDownDismisses(!checked) }
}

@Composable
private fun playerBackdropColorSearchEntries(
    miniPlayerEnabled: Boolean,
    navigationBarEnabled: Boolean,
): List<SettingsSearchEntry> = listOf(
    SettingsSearchEntry(
        stringResource(R.string.mini_player_player_background_color),
        stringResource(R.string.mini_player_player_background_color_subtitle),
        listOf("mini player", "player background", "color", "ミニプレイヤー", "再生画面", "プレイヤー背景", "色"),
        miniPlayerEnabled,
    ) { AppSettings.setMiniPlayerPlayerBackgroundColor(!miniPlayerEnabled) },
    SettingsSearchEntry(
        stringResource(R.string.navigation_bar_player_background_color),
        stringResource(R.string.navigation_bar_player_background_color_subtitle),
        listOf("navigation", "tab bar", "player background", "color", "下部タブ", "タブバー", "再生画面", "プレイヤー背景", "色"),
        navigationBarEnabled,
    ) { AppSettings.setNavigationBarPlayerBackgroundColor(!navigationBarEnabled) },
)

@Composable
private fun SettingsSearchEntryRows(entries: List<SettingsSearchEntry>) {
    entries.forEachIndexed { index, entry ->
        if (index > 0) RowDivider()
        SettingsSearchEntryRow(entry)
    }
}

@Composable
private fun SettingsSearchEntryRow(entry: SettingsSearchEntry) {
    val hasTrailingContent = entry.reorder != null ||
        entry.checked != null || entry.valueLabel != null
    SettingsRow(
        icon = Icons.Rounded.Tune,
        title = entry.title,
        subtitle = entry.subtitle,
        trailing = if (hasTrailingContent) {
            {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    entry.reorder?.let { reorder ->
                        IconButton(
                            enabled = reorder.moveUpEnabled,
                            onClick = reorder.moveUp,
                        ) {
                            Icon(
                                Icons.Rounded.ArrowUpward,
                                stringResource(R.string.move_up),
                                tint = if (reorder.moveUpEnabled) MaterialTheme.colorScheme.onSurfaceVariant
                                else MaterialTheme.colorScheme.outlineVariant,
                            )
                        }
                    }
                    entry.checked?.let { checked ->
                        Switch(
                            checked = checked,
                            enabled = entry.enabled,
                            onCheckedChange = { entry.activate() },
                            colors = SwitchDefaults.colors(
                                checkedTrackColor = MaterialTheme.colorScheme.primary,
                                checkedBorderColor = MaterialTheme.colorScheme.primary,
                            ),
                        )
                    } ?: entry.valueLabel?.let { value ->
                        Text(value, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                    }
                    entry.reorder?.let { reorder ->
                        IconButton(
                            enabled = reorder.moveDownEnabled,
                            onClick = reorder.moveDown,
                        ) {
                            Icon(
                                Icons.Rounded.ArrowDownward,
                                stringResource(R.string.move_down),
                                tint = if (reorder.moveDownEnabled) MaterialTheme.colorScheme.onSurfaceVariant
                                else MaterialTheme.colorScheme.outlineVariant,
                            )
                        }
                    }
                }
            }
        } else null,
        onClick = if (entry.sliderValue == null) entry.activate else null,
        enabled = entry.enabled,
    )
    val sliderValue = entry.sliderValue
    val onSliderValueChange = entry.onSliderValueChange
    if (sliderValue != null && onSliderValueChange != null) {
        Slider(
            value = sliderValue,
            onValueChange = onSliderValueChange,
            steps = entry.sliderSteps,
            valueRange = entry.sliderValueRange,
            enabled = entry.enabled,
            modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 14.dp),
        )
    }
}

@Composable
private fun ThemeModePickerDialog(
    expanded: androidx.compose.runtime.State<Boolean>,
    theme: ThemeMode,
    onDismiss: () -> Unit,
    onSelect: (ThemeMode) -> Unit,
) {
    if (!expanded.value) return
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.theme)) },
        text = {
            Column {
                ThemeMode.entries.forEach { mode ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(mode) }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = theme == mode,
                            onClick = { onSelect(mode) },
                        )
                        Text(mode.localizedLabel(), modifier = Modifier.padding(start = 8.dp))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.done))
            }
        },
    )
}

@Composable
private fun SettingsPopupLayer(content: @Composable () -> Unit) {
    content()
}

private fun resetDeezerArtistArtwork(context: Context) {
    AppSettings.setArtistDeezerArtworkEnabled(false)
    AppSettings.setOnlineAlbumArtistArtwork(false)
    DeezerArtistService.clearCache()
    com.music.bitchord.feature.artistimage.data.ArtistThumbnailUrlCache.clear(context)
    SingletonImageLoader.get(context).let { loader ->
        loader.memoryCache?.clear()
        loader.diskCache?.clear()
    }
    Toast.makeText(context, context.getString(R.string.deezer_artist_artwork_reset_done), Toast.LENGTH_SHORT).show()
}

@Composable
private fun collectionActionSettingsSearchEntries(): List<SettingsSearchEntry> {
    val playlistPlaybackSettingsSortStyle by AppSettings.playlistPlaybackSettingsSortStyle.collectAsStateWithLifecycle()
    val playlistTrackMenuSortStyle by AppSettings.playlistTrackMenuSortStyle.collectAsStateWithLifecycle()
    val playerDetailsMenuSortStyle by AppSettings.playerDetailsMenuSortStyle.collectAsStateWithLifecycle()
    val albumDetailPlayButtonScale by AppSettings.albumDetailPlayButtonScale.collectAsStateWithLifecycle()
    return listOf(
    SettingsSearchEntry(
        stringResource(R.string.playlist_playback_settings_sort_style),
        stringResource(R.string.playlist_playback_settings_sort_style_subtitle),
        listOf("playlist", "playback settings", "popup", "artist sort", "プレイリスト", "再生設定", "ポップアップ", "並び替えボタン"),
        playlistPlaybackSettingsSortStyle,
    ) { AppSettings.setPlaylistPlaybackSettingsSortStyle(!playlistPlaybackSettingsSortStyle) },
    SettingsSearchEntry(
        stringResource(R.string.playlist_track_menu_sort_style),
        stringResource(R.string.playlist_track_menu_sort_style_subtitle),
        listOf("playlist", "track menu", "popup", "artist sort", "プレイリスト", "曲メニュー", "ポップアップ", "並び替えボタン"),
        playlistTrackMenuSortStyle,
    ) { AppSettings.setPlaylistTrackMenuSortStyle(!playlistTrackMenuSortStyle) },
    SettingsSearchEntry(
        stringResource(R.string.player_details_menu_sort_style),
        stringResource(R.string.player_details_menu_sort_style_subtitle),
        listOf("player", "details menu", "popup", "artist sort", "プレイヤー", "詳細メニュー", "ポップアップ", "並び替えボタン"),
        playerDetailsMenuSortStyle,
    ) { AppSettings.setPlayerDetailsMenuSortStyle(!playerDetailsMenuSortStyle) },
    SettingsSearchEntry(
        title = stringResource(R.string.album_play_button_scale),
        subtitle = stringResource(R.string.album_play_button_scale_subtitle),
        keywords = listOf("album", "play button", "size", "scale", "アルバム", "再生ボタン", "サイズ", "大きさ"),
        valueLabel = stringResource(R.string.playlist_play_button_scale_value, albumDetailPlayButtonScale),
        sliderValue = albumDetailPlayButtonScale,
        sliderValueRange = 0.9f..1.7f,
        sliderSteps = 7,
        onSliderValueChange = AppSettings::setAlbumDetailPlayButtonScale,
        activate = {},
    ),
    )
}

@Composable
private fun additionalArtworkSettingsSearchEntries(
    playerPopupsUseArtworkColor: Boolean,
    playerMenusUsePlayerBackgroundColor: Boolean,
    playlistPlaybackSettingsUseArtworkColor: Boolean,
    hidePlayerPopupHandles: Boolean,
    hideUnknownMiniPlayerArtist: Boolean,
    queueHeadingMusicNoteIcon: Boolean,
    queueHeadingItalicPlayQueue: Boolean,
    smartPlaylistsEnabled: Boolean,
    artistDeezerArtworkEnabled: Boolean,
    playerArtistPageModeLabel: String,
    showLocalArtistSections: Boolean,
    showArtistRecommendations: Boolean,
    showArtistOverview: Boolean,
    centerArtistDetailName: Boolean,
    artistDetailMostPlayedLabelAsTracks: Boolean,
    artistDetailActionsLiquidGlass: Boolean,
    hideArtistAudienceStats: Boolean,
    onChoosePlayerArtistPageMode: () -> Unit,
    folderArtworkFallbackLabel: String,
    onChooseFolderArtworkFallback: () -> Unit,
    context: Context,
): List<SettingsSearchEntry> = listOf(
    SettingsSearchEntry(
        stringResource(R.string.player_popups_artwork_color),
        stringResource(R.string.player_popups_artwork_color_subtitle),
        listOf("player", "popup", "artwork", "color", "プレーヤー", "ポップアップ", "アルバムアート", "色"),
        playerPopupsUseArtworkColor,
    ) { AppSettings.setPlayerPopupsUseArtworkColor(!playerPopupsUseArtworkColor) },
    SettingsSearchEntry(
        stringResource(R.string.playlist_playback_settings_artwork_color),
        stringResource(R.string.playlist_playback_settings_artwork_color_subtitle),
        listOf("playlist", "playback", "settings", "popup", "album art", "color", "プレイリスト", "再生設定", "ポップアップ", "アルバムアート", "色"),
        playlistPlaybackSettingsUseArtworkColor,
    ) { AppSettings.setPlaylistPlaybackSettingsUseArtworkColor(!playlistPlaybackSettingsUseArtworkColor) },
    SettingsSearchEntry(
        stringResource(R.string.player_menus_player_background_color),
        stringResource(R.string.player_menus_player_background_color_subtitle),
        listOf("player", "menu", "popup", "player background", "color", "再生画面", "プレイヤー", "メニュー", "ポップアップ", "背景色", "色"),
        playerMenusUsePlayerBackgroundColor,
    ) { AppSettings.setPlayerMenusUsePlayerBackgroundColor(!playerMenusUsePlayerBackgroundColor) },
    SettingsSearchEntry(
        stringResource(R.string.hide_player_popup_handles),
        stringResource(R.string.hide_player_popup_handles_subtitle),
        listOf("player", "popup", "drag handle", "hide", "remove", "delete", "プレーヤー", "ポップアップ", "ドラッグハンドル", "ハンドル", "枠", "削除", "非表示"),
        hidePlayerPopupHandles,
    ) { AppSettings.setHidePlayerPopupHandles(!hidePlayerPopupHandles) },
    SettingsSearchEntry(
        stringResource(R.string.hide_unknown_mini_player_artist),
        stringResource(R.string.hide_unknown_mini_player_artist_subtitle),
        listOf("mini player", "artist", "unknown", "ミニプレイヤー", "アーティスト", "不明"),
        hideUnknownMiniPlayerArtist,
    ) { AppSettings.setHideUnknownMiniPlayerArtist(!hideUnknownMiniPlayerArtist) },
    SettingsSearchEntry(
        stringResource(R.string.queue_heading_music_note_icon),
        stringResource(R.string.queue_heading_music_note_icon_subtitle),
        listOf("queue", "heading", "music note", "icon", "再生キュー", "見出し", "音符", "アイコン"),
        queueHeadingMusicNoteIcon,
    ) { AppSettings.setQueueHeadingMusicNoteIcon(!queueHeadingMusicNoteIcon) },
    SettingsSearchEntry(
        stringResource(R.string.queue_heading_italic_play_queue),
        stringResource(R.string.queue_heading_italic_play_queue_subtitle),
        listOf("queue", "heading", "italic", "play queue", "再生キュー", "見出し", "斜体", "イタリック"),
        queueHeadingItalicPlayQueue,
    ) { AppSettings.setQueueHeadingItalicPlayQueue(!queueHeadingItalicPlayQueue) },
    SettingsSearchEntry(
        stringResource(R.string.smart_playlists_enabled),
        stringResource(R.string.smart_playlists_enabled_subtitle),
        listOf("smart playlist", "rules", "dynamic", "プレイリスト", "スマート", "条件", "自動"),
        smartPlaylistsEnabled,
    ) { AppSettings.setSmartPlaylistsEnabled(!smartPlaylistsEnabled) },
    SettingsSearchEntry(
        title = stringResource(R.string.player_artist_page_mode),
        subtitle = stringResource(R.string.player_artist_page_mode_subtitle),
        keywords = listOf("player", "artist", "local", "online", "hybrid", "YouTube Music", "プレイヤー", "アーティスト", "ローカル", "オンライン", "ハイブリッド"),
        valueLabel = playerArtistPageModeLabel,
        activate = onChoosePlayerArtistPageMode,
    ),
    SettingsSearchEntry(
        stringResource(R.string.show_local_artist_sections),
        stringResource(R.string.show_local_artist_sections_subtitle),
        listOf("artist", "local", "album", "single", "EP", "playlist", "アーティスト", "端末内", "アルバム", "シングル", "プレイリスト"),
        showLocalArtistSections,
    ) { AppSettings.setShowLocalArtistSections(!showLocalArtistSections) },
    SettingsSearchEntry(
        stringResource(R.string.show_artist_recommendations),
        stringResource(R.string.show_artist_recommendations_subtitle),
        listOf("artist", "recommendations", "suggested artists", "YouTube Music", "アーティスト", "おすすめ", "推奨"),
        showArtistRecommendations,
    ) { AppSettings.setShowArtistRecommendations(!showArtistRecommendations) },
    SettingsSearchEntry(
        stringResource(R.string.show_artist_overview),
        stringResource(R.string.show_artist_overview_subtitle),
        listOf("artist", "overview", "about", "description", "アーティスト", "概要", "説明"),
        showArtistOverview,
    ) { AppSettings.setShowArtistOverview(!showArtistOverview) },
    SettingsSearchEntry(
        stringResource(R.string.center_artist_detail_name),
        stringResource(R.string.center_artist_detail_name_subtitle),
        listOf("artist", "detail", "name", "center", "alignment", "アーティスト", "詳細", "名前", "中央揃え"),
        centerArtistDetailName,
    ) { AppSettings.setCenterArtistDetailName(!centerArtistDetailName) },
    SettingsSearchEntry(
        stringResource(R.string.artist_detail_most_played_label_as_tracks),
        stringResource(R.string.artist_detail_most_played_label_as_tracks_subtitle),
        listOf("artist", "tracks", "top songs", "label", "アーティスト", "よく聴いた曲", "曲", "見出し"),
        artistDetailMostPlayedLabelAsTracks,
    ) { AppSettings.setArtistDetailMostPlayedLabelAsTracks(!artistDetailMostPlayedLabelAsTracks) },
    SettingsSearchEntry(
        stringResource(R.string.artist_detail_actions_liquid_glass),
        stringResource(R.string.artist_detail_actions_liquid_glass_subtitle),
        listOf("artist", "shuffle", "favorite", "glass", "liquid glass", "アーティスト", "シャッフル", "お気に入り", "ガラス"),
        artistDetailActionsLiquidGlass,
    ) { AppSettings.setArtistDetailActionsLiquidGlass(!artistDetailActionsLiquidGlass) },
    SettingsSearchEntry(
        stringResource(R.string.hide_artist_audience_stats),
        stringResource(R.string.hide_artist_audience_stats_subtitle),
        listOf("artist", "subscriber", "monthly listeners", "audience", "アーティスト", "登録者数", "月間視聴者数", "リスナー数"),
        hideArtistAudienceStats,
    ) { AppSettings.setHideArtistAudienceStats(!hideArtistAudienceStats) },
    SettingsSearchEntry(
        title = stringResource(R.string.artist_deezer_artwork_enabled),
        subtitle = stringResource(R.string.artist_deezer_artwork_enabled_subtitle),
        keywords = listOf("artist", "deezer", "cover", "画像", "アーティスト", "Deezer", "カバー"),
        checked = artistDeezerArtworkEnabled,
        activate = { AppSettings.setArtistDeezerArtworkEnabled(!artistDeezerArtworkEnabled) },
    ),
    SettingsSearchEntry(
        title = stringResource(R.string.reset_deezer_artist_artwork),
        subtitle = stringResource(R.string.reset_deezer_artist_artwork_subtitle),
        keywords = listOf("artist", "deezer", "reset", "clear", "default", "アーティスト", "リセット", "初期化", "標準画像"),
        activate = { resetDeezerArtistArtwork(context) },
    ),
    SettingsSearchEntry(
        title = stringResource(R.string.folder_artwork_fallback),
        subtitle = stringResource(R.string.folder_artwork_fallback_subtitle),
        keywords = listOf("album art", "folder art", "folder.jpg", "albumart.jpg", "cover.jpg", "アルバムアート", "フォルダー画像", "埋め込み", "ジャケット"),
        valueLabel = folderArtworkFallbackLabel,
        activate = onChooseFolderArtworkFallback,
    ),
)

@Composable
private fun libraryCategorySettingsSearchEntries(
    visibleCategories: Set<LibraryCategory>,
    showPlayHistorySongArtwork: Boolean,
    categoryOrder: List<LibraryCategory>,
): List<SettingsSearchEntry> {
    val historyArtwork = SettingsSearchEntry(
        title = stringResource(R.string.play_history_song_artwork),
        subtitle = stringResource(R.string.play_history_song_artwork_subtitle),
        keywords = listOf(
            "library", "recently played", "most played", "history", "artwork",
            "アルバムアート", "最近再生", "よく再生", "再生履歴",
        ),
        checked = showPlayHistorySongArtwork,
    ) { AppSettings.setShowPlayHistorySongArtwork(!showPlayHistorySongArtwork) }
    val categoryVisibility = categoryOrder.mapIndexed { index, category ->
        val title = stringResource(when (category) {
            LibraryCategory.FAVORITES -> R.string.favorites
            LibraryCategory.PLAYLISTS -> R.string.playlists
            LibraryCategory.YOUTUBE_MUSIC -> R.string.youtube_music_saved
            LibraryCategory.ARTISTS -> R.string.artists
            LibraryCategory.YOUTUBE_DOWNLOADS -> R.string.library_youtube_downloads
            LibraryCategory.MOST_PLAYED -> R.string.most_played
            LibraryCategory.RECENTLY_PLAYED -> R.string.recently_played
            LibraryCategory.REPLAY -> R.string.replay
        })
        SettingsSearchEntry(
            title = stringResource(R.string.show_library_category, title),
            subtitle = stringResource(R.string.show_library_category_subtitle, title),
            keywords = listOf(
                "library", "collection", "filter", "tab", "show", "hide", "order", "sort", "move",
                "ライブラリ", "コレクション", "表示", "非表示", "順番", "並び替え", title,
            ),
            checked = category in visibleCategories,
        ) { AppSettings.setLibraryCategoryVisible(category, category !in visibleCategories) }.apply {
            reorder = SettingsSearchReorder(
                moveUpEnabled = index > 0,
                moveDownEnabled = index < categoryOrder.lastIndex,
                moveUp = { AppSettings.moveLibraryCategory(category, -1) },
                moveDown = { AppSettings.moveLibraryCategory(category, 1) },
            )
        }
    }
    return listOf(historyArtwork) + categoryVisibility
}

private fun MainNavigationTab.localLibraryTabForSettings(): LocalLibraryTab? = when (this) {
    MainNavigationTab.ALBUM_ARTISTS -> LocalLibraryTab.ALBUM_ARTISTS
    MainNavigationTab.GENRES -> LocalLibraryTab.GENRES
    MainNavigationTab.COMPOSERS -> LocalLibraryTab.COMPOSERS
    MainNavigationTab.YEARS -> LocalLibraryTab.YEARS
    MainNavigationTab.RECORD_LABELS -> LocalLibraryTab.RECORD_LABELS
    else -> null
}

@Composable
private fun navigationTabSettingsSearchEntries(
    mainTabOrder: List<MainNavigationTab>,
    visibleMainTabs: Set<MainNavigationTab>,
    localTabs: Set<LocalLibraryTab>,
    localTabOrder: List<LocalLibraryTab>,
): List<SettingsSearchEntry> {
    val mainTabEntries = mainTabOrder.filterNot { it == MainNavigationTab.SERVICES }.mapIndexed { index, tab ->
        val tabTitle = stringResource(when (tab) {
            MainNavigationTab.SONGS -> R.string.songs
            MainNavigationTab.ALBUMS -> R.string.albums
            MainNavigationTab.ARTISTS -> R.string.artists
            MainNavigationTab.LIBRARY -> R.string.library
            MainNavigationTab.SEARCH -> R.string.search
            MainNavigationTab.ALBUM_ARTISTS -> R.string.album_artists
            MainNavigationTab.FOLDERS -> R.string.folders
            MainNavigationTab.RADIO -> R.string.radio
            MainNavigationTab.HOME -> R.string.listen_now
            MainNavigationTab.GENRES -> R.string.genres
            MainNavigationTab.SERVICES -> R.string.services
            MainNavigationTab.COMPOSERS -> R.string.details_composer
            MainNavigationTab.YEARS -> R.string.details_year
            MainNavigationTab.RECORD_LABELS -> R.string.details_publisher
        })
        SettingsSearchEntry(
            title = stringResource(R.string.show_tab_setting, tabTitle),
            subtitle = stringResource(R.string.show_tab_setting_subtitle, tabTitle),
            keywords = listOf("tab", "order", "sort", "move", "タブ", "順番", "並び替え", tabTitle),
            checked = tab.localLibraryTabForSettings()?.let { it in localTabs } ?: (tab in visibleMainTabs),
        ) {
            val visible = tab.localLibraryTabForSettings()?.let { it in localTabs } ?: (tab in visibleMainTabs)
            AppSettings.setMainNavigationTabVisible(tab, !visible)
        }.apply {
            reorder = SettingsSearchReorder(
                moveUpEnabled = index > 0,
                moveDownEnabled = index < mainTabOrder.count { it != MainNavigationTab.SERVICES } - 1,
                moveUp = { AppSettings.moveMainNavigationTab(tab, -1) },
                moveDown = { AppSettings.moveMainNavigationTab(tab, 1) },
            )
        }
    }
    val localTabEntries = localTabOrder.mapIndexed { index, tab ->
        val tabTitle = stringResource(when (tab) {
            LocalLibraryTab.SONGS -> R.string.songs
            LocalLibraryTab.ALBUMS -> R.string.albums
            LocalLibraryTab.ARTISTS -> R.string.artists
            LocalLibraryTab.FOLDERS -> R.string.folders
            LocalLibraryTab.PLAYLISTS -> R.string.playlists
            LocalLibraryTab.ALBUM_ARTISTS -> R.string.album_artists
            LocalLibraryTab.GENRES -> R.string.genres
            LocalLibraryTab.COMPOSERS -> R.string.details_composer
            LocalLibraryTab.YEARS -> R.string.details_year
            LocalLibraryTab.RECORD_LABELS -> R.string.details_publisher
        })
        SettingsSearchEntry(
            title = stringResource(R.string.show_tab_setting, tabTitle),
            subtitle = stringResource(R.string.local_library_tabs_subtitle),
            keywords = listOf(
                "local", "library", "tab", "order", "sort", "move",
                "ローカル", "ライブラリ", "タブ", "順番", "並び替え", tabTitle,
            ),
            checked = tab in localTabs,
        ) {
            AppSettings.setLocalLibraryTabVisible(tab, tab !in localTabs)
        }.apply {
            reorder = SettingsSearchReorder(
                moveUpEnabled = index > 0,
                moveDownEnabled = index < localTabOrder.lastIndex,
                moveUp = { AppSettings.moveLocalLibraryTab(tab, -1) },
                moveDown = { AppSettings.moveLocalLibraryTab(tab, 1) },
            )
        }
    }
    return mainTabEntries + localTabEntries
}

@Composable
private fun localizeLibraryAllLabelSearchEntry(enabled: Boolean) = SettingsSearchEntry(
    title = stringResource(R.string.localize_library_all_label),
    subtitle = stringResource(R.string.localize_library_all_label_subtitle),
    keywords = listOf("library", "all", "collection", "language", "ライブラリ", "すべて", "日本語"),
    checked = enabled,
) { AppSettings.setLocalizeLibraryAllLabel(!enabled) }

@Composable
private fun hideQueueManagerTitleSearchEntry(hidden: Boolean) = SettingsSearchEntry(
    title = stringResource(R.string.hide_queue_manager_title),
    subtitle = stringResource(R.string.hide_queue_manager_title_subtitle),
    keywords = listOf("queue", "manager", "title", "heading", "再生キュー", "管理", "タイトル", "見出し"),
    checked = hidden,
) { AppSettings.setHideQueueManagerTitle(!hidden) }

@Composable
private fun songsShuffleFloatingButtonSearchEntry(enabled: Boolean) = SettingsSearchEntry(
    title = stringResource(R.string.songs_shuffle_floating_button),
    subtitle = stringResource(R.string.songs_shuffle_floating_button_subtitle),
    keywords = listOf("songs", "shuffle", "floating", "button", "曲", "シャッフル", "ボタン", "フローティング"),
    checked = enabled,
) { AppSettings.setSongsShuffleFloatingButton(!enabled) }

@Composable
private fun hideCollectionPlayLabelSearchEntry(hidden: Boolean) = SettingsSearchEntry(
    title = stringResource(R.string.hide_playlist_play_button_label),
    subtitle = stringResource(R.string.hide_playlist_play_button_label_subtitle),
    keywords = listOf(
        "playlist", "album", "artist", "album artist", "play", "button", "label", "text",
        "プレイリスト", "アルバム", "アーティスト", "アルバムアーティスト", "再生", "ボタン", "文字", "ラベル",
    ),
    checked = hidden,
) { AppSettings.setHidePlaylistPlayButtonLabel(!hidden) }

@Composable
private fun hideLibraryNewPlaylistTapLabelSearchEntry(hidden: Boolean) = SettingsSearchEntry(
    title = stringResource(R.string.hide_library_new_playlist_tap_label),
    subtitle = stringResource(R.string.hide_library_new_playlist_tap_label_subtitle),
    keywords = listOf("library", "playlist", "create", "hint", "tap to create", "ライブラリ", "プレイリスト", "作成", "案内", "タップして作成"),
    checked = hidden,
) { AppSettings.setHideLibraryNewPlaylistTapLabel(!hidden) }

@Composable
private fun frostedLibraryNewPlaylistMenuSearchEntry(): SettingsSearchEntry {
    val enabled by AppSettings.frostedLibraryNewPlaylistMenu.collectAsStateWithLifecycle()
    return SettingsSearchEntry(
        title = stringResource(R.string.frosted_library_new_playlist_menu),
        subtitle = stringResource(R.string.frosted_library_new_playlist_menu_subtitle),
        keywords = listOf("library", "playlist", "new", "import", "M3U", "M3U8", "frosted", "glass", "ライブラリ", "プレイリスト", "新規", "取り込み", "すりガラス"),
        checked = enabled,
    ) { AppSettings.setFrostedLibraryNewPlaylistMenu(!enabled) }
}

@Composable
private fun FrostedLibraryNewPlaylistMenuSettingsRow() {
    val enabled by AppSettings.frostedLibraryNewPlaylistMenu.collectAsStateWithLifecycle()
    SettingsRow(
        icon = Icons.Rounded.VisibilityOff,
        title = stringResource(R.string.frosted_library_new_playlist_menu),
        subtitle = stringResource(R.string.frosted_library_new_playlist_menu_subtitle),
        trailing = {
            Switch(
                checked = enabled,
                onCheckedChange = AppSettings::setFrostedLibraryNewPlaylistMenu,
            )
        },
        onClick = { AppSettings.setFrostedLibraryNewPlaylistMenu(!enabled) },
    )
}

@Composable
private fun frostedLibraryOverflowMenuSearchEntry(): SettingsSearchEntry {
    val enabled by AppSettings.frostedLibraryOverflowMenu.collectAsStateWithLifecycle()
    return SettingsSearchEntry(
        title = stringResource(R.string.frosted_library_overflow_menu),
        subtitle = stringResource(R.string.frosted_library_overflow_menu_subtitle),
        keywords = listOf("library", "favorites", "playlist", "overflow", "menu", "frosted", "glass", "ライブラリ", "お気に入り", "プレイリスト", "メニュー", "すりガラス", "︙"),
        checked = enabled,
    ) { AppSettings.setFrostedLibraryOverflowMenu(!enabled) }
}

@Composable
private fun FrostedLibraryOverflowMenuSettingsRow() {
    val enabled by AppSettings.frostedLibraryOverflowMenu.collectAsStateWithLifecycle()
    SettingsRow(
        icon = Icons.Rounded.VisibilityOff,
        title = stringResource(R.string.frosted_library_overflow_menu),
        subtitle = stringResource(R.string.frosted_library_overflow_menu_subtitle),
        trailing = {
            Switch(
                checked = enabled,
                onCheckedChange = AppSettings::setFrostedLibraryOverflowMenu,
            )
        },
        onClick = { AppSettings.setFrostedLibraryOverflowMenu(!enabled) },
    )
}

@Composable
private fun addToPlaylistMenuArtworkColorSearchEntry(): SettingsSearchEntry {
    val enabled by AppSettings.addToPlaylistMenuUsesArtworkColor.collectAsStateWithLifecycle()
    return SettingsSearchEntry(
        title = stringResource(R.string.add_to_playlist_menu_artwork_color),
        subtitle = stringResource(R.string.add_to_playlist_menu_artwork_color_subtitle),
        keywords = listOf("playlist", "add", "artwork", "color", "album", "artist", "プレイリスト", "追加", "アートカラー", "アルバム", "アーティスト"),
        checked = enabled,
    ) { AppSettings.setAddToPlaylistMenuUsesArtworkColor(!enabled) }
}

@Composable
private fun AddToPlaylistMenuArtworkColorSettingsRow() {
    val enabled by AppSettings.addToPlaylistMenuUsesArtworkColor.collectAsStateWithLifecycle()
    SettingsRow(
        icon = Icons.Rounded.AutoAwesome,
        title = stringResource(R.string.add_to_playlist_menu_artwork_color),
        subtitle = stringResource(R.string.add_to_playlist_menu_artwork_color_subtitle),
        trailing = {
            Switch(
                checked = enabled,
                onCheckedChange = AppSettings::setAddToPlaylistMenuUsesArtworkColor,
            )
        },
        onClick = { AppSettings.setAddToPlaylistMenuUsesArtworkColor(!enabled) },
    )
}

@Composable
private fun showSongRecognitionIconSearchEntry(): SettingsSearchEntry {
    val enabled by AppSettings.showSongRecognitionIcon.collectAsStateWithLifecycle()
    return SettingsSearchEntry(
        title = stringResource(R.string.show_song_recognition_icon),
        subtitle = stringResource(R.string.show_song_recognition_icon_subtitle),
        keywords = listOf("search", "song recognition", "microphone", "voice", "audio", "検索", "音声検索", "音声認識", "マイク"),
        checked = enabled,
    ) { AppSettings.setShowSongRecognitionIcon(!enabled) }
}

@Composable
private fun SongRecognitionIconSettingsRow() {
    val enabled by AppSettings.showSongRecognitionIcon.collectAsStateWithLifecycle()
    SettingsRow(
        icon = Icons.Rounded.GraphicEq,
        title = stringResource(R.string.show_song_recognition_icon),
        subtitle = stringResource(R.string.show_song_recognition_icon_subtitle),
        trailing = {
            Switch(
                checked = enabled,
                onCheckedChange = AppSettings::setShowSongRecognitionIcon,
            )
        },
        onClick = { AppSettings.setShowSongRecognitionIcon(!enabled) },
    )
}

@Composable
private fun whiteCollectionPlayButtonSearchEntry(enabled: Boolean) = SettingsSearchEntry(
    title = stringResource(R.string.white_collection_play_button),
    subtitle = stringResource(R.string.white_collection_play_button_subtitle),
    keywords = listOf(
        "album", "playlist", "artist", "play", "white", "button",
        "アルバム", "プレイリスト", "アーティスト", "再生", "白", "ボタン",
    ),
    checked = enabled,
) { AppSettings.setWhiteCollectionPlayButton(!enabled) }

private fun PlayerInkGroup.titleResource(): Int = when (this) {
    PlayerInkGroup.BUTTONS -> R.string.player_ink_button_controls
    PlayerInkGroup.SEEK_VOLUME -> R.string.player_ink_seek_volume
    PlayerInkGroup.SONG_ARTIST -> R.string.player_ink_song_artist
    PlayerInkGroup.LYRICS -> R.string.player_ink_lyrics
}

@Composable
private fun playerInkValueLabel(value: String): String =
    if (value == PLAYER_INK_AUTOMATIC) stringResource(R.string.player_ink_automatic) else value

@Composable
private fun playerInkSearchEntry(
    group: PlayerInkGroup,
    value: String,
    onSelect: () -> Unit,
) = SettingsSearchEntry(
    title = stringResource(group.titleResource()),
    subtitle = stringResource(R.string.player_ink_customization_subtitle),
    keywords = listOf(
        "player", "color", "colour", "customization", "buttons", "controls", "seek bar", "volume bar", "song", "artist", "lyrics",
        "プレイヤー", "色", "カラー", "カスタマイズ", "ボタン", "操作", "シークバー", "音量バー", "曲名", "アーティスト", "歌詞",
    ),
    valueLabel = playerInkValueLabel(value),
    activate = onSelect,
)

@Composable
private fun playlistDisplaySearchEntries(
    liquidGlassButtons: Boolean,
    playButtonScale: Float,
    hideAutoPlayDescription: Boolean,
    artworkVibrancy: PlaylistArtworkVibrancy,
    hideAutoPlayQueueSection: Boolean,
): List<SettingsSearchEntry> = listOf(
    SettingsSearchEntry(
        title = stringResource(R.string.playlist_detail_liquid_glass_buttons),
        subtitle = stringResource(R.string.playlist_detail_liquid_glass_buttons_subtitle),
        keywords = listOf("playlist", "liquid glass", "black", "original", "classic", "プレイリスト", "シャッフル", "表示切替", "並び替え", "再生設定", "黒", "従来", "元のデザイン"),
        checked = liquidGlassButtons,
        activate = { AppSettings.setPlaylistDetailLiquidGlassButtons(!liquidGlassButtons) },
    ),
    SettingsSearchEntry(
        title = stringResource(R.string.playlist_play_button_scale),
        subtitle = stringResource(R.string.playlist_play_button_scale_subtitle),
        keywords = listOf("playlist", "play button", "size", "scale", "プレイリスト", "再生ボタン", "大きさ", "サイズ", "倍率"),
        valueLabel = stringResource(R.string.playlist_play_button_scale_value, playButtonScale),
        sliderValue = playButtonScale,
        sliderValueRange = 0.9f..1.7f,
        sliderSteps = 7,
        onSliderValueChange = AppSettings::setPlaylistDetailPlayButtonScale,
        activate = {},
    ),
    SettingsSearchEntry(
        title = stringResource(R.string.hide_autoplay_queue_description),
        subtitle = stringResource(R.string.hide_autoplay_queue_description_subtitle),
        keywords = listOf("AutoPlay", "autoplay", "auto play", "queue", "description", "similar music", "キュー", "説明", "似た曲", "引続き再生", "引き続き再生", "似た曲が引き続き再生されます", "似た曲が引続き再生されます", "非表示"),
        checked = hideAutoPlayDescription,
        activate = { AppSettings.setHideAutoPlayQueueDescription(!hideAutoPlayDescription) },
    ),
    SettingsSearchEntry(
        title = stringResource(R.string.hide_autoplay_queue_section),
        subtitle = stringResource(R.string.hide_autoplay_queue_section_subtitle),
        keywords = listOf("AutoPlay", "autoplay", "auto play", "queue", "section", "hide", "キュー", "自動再生", "非表示", "項目"),
        checked = hideAutoPlayQueueSection,
        activate = { AppSettings.setHideAutoPlayQueueSection(!hideAutoPlayQueueSection) },
    ),
    SettingsSearchEntry(
        title = stringResource(R.string.playlist_artwork_brightness),
        subtitle = stringResource(R.string.playlist_artwork_brightness_subtitle),
        keywords = listOf("playlist", "background", "color", "colour", "saturation", "vivid", "widget", "4x1", "now playing", "プレイリスト", "背景", "色", "鮮やか", "彩度", "ウィジェット", "再生中4×1"),
        valueLabel = stringResource(
            when (artworkVibrancy) {
                PlaylistArtworkVibrancy.SUBTLE -> R.string.playlist_artwork_brightness_light
                PlaylistArtworkVibrancy.MEDIUM -> R.string.playlist_artwork_brightness_medium
                PlaylistArtworkVibrancy.VIVID -> R.string.playlist_artwork_brightness_dark
                PlaylistArtworkVibrancy.MORE_VIVID -> R.string.playlist_artwork_brightness_more_vivid
                PlaylistArtworkVibrancy.WIDGET_4X1 -> R.string.playlist_artwork_brightness_widget_4x1
            },
        ),
        activate = {
            val levels = PlaylistArtworkVibrancy.entries
            AppSettings.setPlaylistArtworkVibrancy(levels[(levels.indexOf(artworkVibrancy) + 1) % levels.size])
        },
    ),
)

@Composable
private fun musicFolderRootSearchEntry(
    paths: List<String>,
    allFilesAccessEnabled: Boolean,
    onPick: () -> Unit,
) = SettingsSearchEntry(
    title = stringResource(R.string.music_folder_root),
    subtitle = stringResource(
        if (allFilesAccessEnabled) R.string.music_folder_root_all_files_access
        else R.string.music_folder_root_subtitle,
    ),
    keywords = listOf("folder", "root", "sd card", "storage", "フォルダー", "ルート", "SDカード", "ストレージ"),
    valueLabel = if (allFilesAccessEnabled) {
        stringResource(R.string.music_folder_root_auto)
    } else paths.takeIf { it.isNotEmpty() }?.joinToString(" • ")
        ?: stringResource(R.string.music_folder_root_auto),
    enabled = !allFilesAccessEnabled,
    activate = onPick,
)

@Composable
private fun musicServerSearchEntry(onOpen: () -> Unit) = SettingsSearchEntry(
    title = stringResource(R.string.music_servers),
    subtitle = stringResource(R.string.music_servers_subtitle),
    keywords = listOf("Jellyfin", "Navidrome", "OpenSubsonic", "server", "音楽サーバー", "ストリーミング"),
    activate = onOpen,
)

@Composable
private fun autoShowLyricsSearchEntry(enabled: Boolean) = SettingsSearchEntry(
    title = stringResource(R.string.auto_show_lyrics_on_playback),
    subtitle = stringResource(R.string.auto_show_lyrics_on_playback_subtitle),
    keywords = listOf("lyrics", "歌詞", "automatic", "自動取得", "自動表示", "歌詞パネル"),
    checked = enabled,
    activate = { AppSettings.setAutoShowLyricsOnPlayback(!enabled) },
)

@Composable
private fun compactLyricsSearchSourcesSearchEntry(enabled: Boolean) = SettingsSearchEntry(
    title = stringResource(R.string.compact_lyrics_search_sources),
    subtitle = stringResource(R.string.compact_lyrics_search_sources_subtitle),
    keywords = listOf("lyrics", "source", "search", "compact", "half height", "歌詞", "ソース", "検索", "コンパクト", "半分", "高さ"),
    checked = enabled,
    activate = { AppSettings.setCompactLyricsSearchSources(!enabled) },
)

@Composable
private fun playerTransportSpacingSearchEntry(spacingDp: Float) = SettingsSearchEntry(
    title = stringResource(R.string.player_transport_button_spacing),
    subtitle = stringResource(R.string.player_transport_button_spacing_subtitle),
    keywords = listOf("player", "transport", "button", "spacing", "gap", "プレーヤー", "操作ボタン", "間隔", "余白"),
    valueLabel = if (spacingDp <= 0f) {
        stringResource(R.string.player_transport_spacing_auto)
    } else {
        stringResource(R.string.player_transport_spacing_value, spacingDp.roundToInt())
    },
    sliderValue = spacingDp,
    sliderValueRange = 0f..MAX_PLAYER_BUTTON_SPACING_DP,
    sliderSteps = MAX_PLAYER_BUTTON_SPACING_DP.toInt() - 1,
    onSliderValueChange = AppSettings::setPlayerTransportButtonSpacingDp,
    activate = {},
)

@Composable
private fun playerActionSpacingSearchEntry(spacingDp: Float) = SettingsSearchEntry(
    title = stringResource(R.string.player_action_button_spacing),
    subtitle = stringResource(R.string.player_action_button_spacing_subtitle),
    keywords = listOf("player", "action", "button", "spacing", "gap", "プレーヤー", "下部", "操作ボタン", "間隔", "余白"),
    valueLabel = if (spacingDp <= 0f) {
        stringResource(R.string.player_transport_spacing_auto)
    } else {
        stringResource(R.string.player_transport_spacing_value, spacingDp.roundToInt())
    },
    sliderValue = spacingDp,
    sliderValueRange = 0f..MAX_PLAYER_BUTTON_SPACING_DP,
    sliderSteps = MAX_PLAYER_BUTTON_SPACING_DP.toInt() - 1,
    onSliderValueChange = AppSettings::setPlayerActionButtonSpacingDp,
    activate = {},
)

@Composable
private fun playerQueueRainbowBackdropSearchEntry(enabled: Boolean) = SettingsSearchEntry(
    stringResource(R.string.player_queue_rainbow_backdrop),
    stringResource(R.string.player_queue_rainbow_backdrop_subtitle),
    listOf("player", "background", "gradient", "rainbow", "playlist", "album", "player background", "プレイヤー", "背景", "グラデーション", "虹", "プレイリスト", "アルバム"),
    enabled,
) { AppSettings.setPlayerQueueRainbowBackdrop(!enabled) }

@Composable
private fun playerSideControlSizeSearchEntry(scale: Float) = SettingsSearchEntry(
    title = stringResource(R.string.player_side_control_size),
    subtitle = stringResource(R.string.player_side_control_size_subtitle),
    keywords = listOf("player", "transport", "previous", "next", "skip", "button", "icon", "size", "scale", "プレイヤー", "前へ", "次へ", "スキップ", "アイコン", "サイズ", "大きさ"),
    valueLabel = stringResource(R.string.player_side_control_scale_value, (scale * 100f).roundToInt()),
    sliderValue = scale,
    sliderValueRange = MIN_PLAYER_SIDE_CONTROL_SCALE..MAX_PLAYER_SIDE_CONTROL_SCALE,
    sliderSteps = 20,
    onSliderValueChange = AppSettings::setPlayerSideControlScale,
    activate = {},
)

@Composable
private fun playerOuterActionControlSizeSearchEntry(scale: Float) = SettingsSearchEntry(
    title = stringResource(R.string.player_outer_action_control_size),
    subtitle = stringResource(R.string.player_outer_action_control_size_subtitle),
    keywords = listOf("player", "shuffle", "repeat", "outer", "action", "button", "icon", "size", "scale", "プレイヤー", "シャッフル", "リピート", "外側", "操作", "アイコン", "サイズ", "大きさ"),
    valueLabel = stringResource(R.string.player_side_control_scale_value, (scale * 100f).roundToInt()),
    sliderValue = scale,
    sliderValueRange = MIN_PLAYER_SIDE_CONTROL_SCALE..MAX_PLAYER_SIDE_CONTROL_SCALE,
    sliderSteps = 20,
    onSliderValueChange = AppSettings::setPlayerOuterActionControlScale,
    activate = {},
)

@Composable
private fun playerVerticalOffsetSearchEntry(
    title: Int,
    subtitle: Int,
    keywords: List<String>,
    offsetDp: Int,
    onOffsetChange: (Int) -> Unit,
    minimum: Int = MIN_PLAYER_CONTROLS_VERTICAL_OFFSET_DP,
    maximum: Int = MAX_PLAYER_CONTROLS_VERTICAL_OFFSET_DP,
) = SettingsSearchEntry(
    title = stringResource(title),
    subtitle = stringResource(subtitle),
    keywords = keywords,
    valueLabel = stringResource(R.string.player_vertical_offset_value, offsetDp),
    sliderValue = offsetDp.toFloat(),
    sliderValueRange = minimum.toFloat()..maximum.toFloat(),
    onSliderValueChange = { onOffsetChange(it.roundToInt()) },
    activate = {},
)

@Composable
private fun playerVerticalOffsetSearchEntries(): List<SettingsSearchEntry> {
    val seekBarOffset by AppSettings.playerSeekBarVerticalOffsetDp.collectAsStateWithLifecycle()
    val lyricsStripOffset by AppSettings.playerLyricsStripVerticalOffsetDp.collectAsStateWithLifecycle()
    val transportOffset by AppSettings.playerTransportVerticalOffsetDp.collectAsStateWithLifecycle()
    val bottomActionsOffset by AppSettings.playerBottomActionsVerticalOffsetDp.collectAsStateWithLifecycle()
    return listOf(
        playerVerticalOffsetSearchEntry(
            R.string.player_seek_bar_vertical_position,
            R.string.player_vertical_position_subtitle,
            listOf("player", "seek bar", "progress", "vertical", "position", "プレイヤー", "再生バー", "シークバー", "上下", "位置"),
            seekBarOffset,
            AppSettings::setPlayerSeekBarVerticalOffsetDp,
        ),
        playerVerticalOffsetSearchEntry(
            R.string.player_lyrics_strip_vertical_position,
            R.string.player_lyrics_strip_vertical_position_subtitle,
            listOf("player", "lyrics", "current lyric", "seek bar", "vertical", "position", "プレイヤー", "歌詞", "シークバー上", "上下", "位置"),
            lyricsStripOffset,
            AppSettings::setPlayerLyricsStripVerticalOffsetDp,
            MIN_PLAYER_LYRICS_STRIP_VERTICAL_OFFSET_DP,
            MAX_PLAYER_LYRICS_STRIP_VERTICAL_OFFSET_DP,
        ),
        playerVerticalOffsetSearchEntry(
            R.string.player_transport_vertical_position,
            R.string.player_vertical_position_subtitle,
            listOf("player", "previous", "next", "transport", "seek", "left", "right", "vertical", "プレイヤー", "前へ", "次へ", "左右ボタン", "上下", "位置"),
            transportOffset,
            AppSettings::setPlayerTransportVerticalOffsetDp,
        ),
        playerVerticalOffsetSearchEntry(
            R.string.player_bottom_actions_vertical_position,
            R.string.player_vertical_position_subtitle,
            listOf("player", "bottom", "actions", "shuffle", "repeat", "lyrics", "queue", "vertical", "プレイヤー", "下部ボタン", "シャッフル", "リピート", "歌詞", "再生キュー", "上下", "位置"),
            bottomActionsOffset,
            AppSettings::setPlayerBottomActionsVerticalOffsetDp,
        ),
    )
}

@Composable
private fun playerControlLayoutSearchEntries(
    sideControlScale: Float,
    outerActionControlScale: Float,
    playPauseCornerRadiusPercent: Int,
    transportSpacingDp: Float,
    actionSpacingDp: Float,
): List<SettingsSearchEntry> = listOf(
    playerSideControlSizeSearchEntry(sideControlScale),
    playerOuterActionControlSizeSearchEntry(outerActionControlScale),
) + playerVerticalOffsetSearchEntries() + listOf(
    playerPlayPauseCornerRoundnessSearchEntry(playPauseCornerRadiusPercent),
    playerTransportSpacingSearchEntry(transportSpacingDp),
    playerActionSpacingSearchEntry(actionSpacingDp),
)

@Composable
private fun PlayerVerticalOffsetSetting(
    title: Int,
    valueDp: Int,
    onValueChange: (Int) -> Unit,
    minimum: Int = MIN_PLAYER_CONTROLS_VERTICAL_OFFSET_DP,
    maximum: Int = MAX_PLAYER_CONTROLS_VERTICAL_OFFSET_DP,
) {
    SettingsRow(
        icon = Icons.Rounded.VerticalAlignTop,
        title = stringResource(title),
        subtitle = stringResource(R.string.player_vertical_position_subtitle),
        value = stringResource(R.string.player_vertical_offset_value, valueDp),
    )
    Slider(
        value = valueDp.toFloat(),
        onValueChange = { onValueChange(it.roundToInt()) },
        valueRange = minimum.toFloat()..maximum.toFloat(),
        modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 14.dp),
    )
}

@Composable
private fun rootTabLargeHeaderSearchEntry(): SettingsSearchEntry {
    val enabled by AppSettings.rootTabLargeHeader.collectAsStateWithLifecycle()
    return SettingsSearchEntry(
        stringResource(R.string.root_tab_large_header),
        stringResource(R.string.root_tab_large_header_subtitle),
        listOf("tabs", "large title", "page heading", "BitChord", "header", "タブ", "大見出し", "上部バー", "ホーム"),
        enabled,
    ) { AppSettings.setRootTabLargeHeader(!enabled) }
}

@Composable
private fun rootTabLabelsEnglishSearchEntry(): SettingsSearchEntry {
    val enabled by AppSettings.rootTabLabelsEnglish.collectAsStateWithLifecycle()
    return SettingsSearchEntry(
        stringResource(R.string.root_tab_labels_english),
        stringResource(R.string.root_tab_labels_english_subtitle),
        listOf("tabs", "English", "labels", "language", "Albums", "Library", "タブ名", "英語", "言語", "アルバム", "ライブラリ"),
        enabled,
    ) { AppSettings.setRootTabLabelsEnglish(!enabled) }
}

@Composable
private fun homeTabTitleModeSearchEntry(
    mode: HomeTabTitleMode,
    onChoose: () -> Unit,
): SettingsSearchEntry {
    val label = stringResource(
        when (mode) {
            HomeTabTitleMode.HOME -> R.string.home_tab_title_home
            HomeTabTitleMode.LISTEN_NOW -> R.string.home_tab_title_listen_now
            HomeTabTitleMode.APP_LANGUAGE -> R.string.home_tab_title_app_language
        },
    )
    return SettingsSearchEntry(
        title = stringResource(R.string.home_tab_title_mode),
        subtitle = stringResource(R.string.home_tab_title_mode_subtitle),
        keywords = listOf("home", "home tab", "listen now", "label", "language", "ホーム", "ホームタブ", "今すぐ聴く", "表示名", "言語"),
        valueLabel = label,
        activate = onChoose,
    )
}

@Composable
private fun HomeTabTitleMode.localizedLabel(): String = stringResource(
    when (this) {
        HomeTabTitleMode.HOME -> R.string.home_tab_title_home
        HomeTabTitleMode.LISTEN_NOW -> R.string.home_tab_title_listen_now
        HomeTabTitleMode.APP_LANGUAGE -> R.string.home_tab_title_app_language
    },
)

@Composable
private fun playerPlayPauseCornerRoundnessSearchEntry(roundnessPercent: Int) = SettingsSearchEntry(
    title = stringResource(R.string.player_play_pause_corner_roundness),
    subtitle = stringResource(R.string.player_play_pause_corner_roundness_subtitle),
    keywords = listOf("player", "play", "pause", "button", "corner", "roundness", "shape", "角", "丸み", "丸角", "再生ボタン"),
    valueLabel = stringResource(R.string.player_corner_roundness_value, roundnessPercent),
    sliderValue = roundnessPercent.toFloat(),
    sliderValueRange = 0f..100f,
    sliderSteps = 99,
    onSliderValueChange = { AppSettings.setPlayerPlayPauseCornerRadiusPercent(it.roundToInt()) },
    activate = {},
)

@Composable
private fun PlayerArtworkMode.localizedLabel(): String = stringResource(
    when (this) {
        PlayerArtworkMode.FULL_SCREEN -> R.string.artwork_mode_full_screen
        PlayerArtworkMode.FULL_SCREEN_LARGER -> R.string.artwork_mode_full_screen_larger
        PlayerArtworkMode.AURIS_FULL_SCREEN -> R.string.artwork_mode_auris_full_screen
        PlayerArtworkMode.BITCHORD_FULL_SCREEN -> R.string.artwork_mode_bitchord_full_screen
        PlayerArtworkMode.STANDARD_SQUARE -> R.string.artwork_mode_standard_square
        PlayerArtworkMode.STANDARD_ORIGINAL_ASPECT -> R.string.artwork_mode_standard_original_aspect
    },
)

@Composable
private fun playerArtworkModeSearchEntry(mode: PlayerArtworkMode, selectedMode: PlayerArtworkMode) =
    SettingsSearchEntry(
        title = mode.localizedLabel(),
        subtitle = stringResource(R.string.player_artwork_mode_subtitle),
        keywords = listOf("player", "artwork", "cover", "full screen", "Auris", "square", "aspect ratio", "プレイヤー", "アルバムアート", "全画面", "正方形", "縦横比"),
        checked = selectedMode == mode,
        activate = { AppSettings.setPlayerArtworkMode(mode) },
    )

@Composable
private fun fullBleedArtworkBottomBlurSearchEntry(strengthDp: Int, enabled: Boolean) = SettingsSearchEntry(
    title = stringResource(R.string.full_screen_artwork_bottom_blur_strength),
    subtitle = stringResource(R.string.full_screen_artwork_bottom_blur_strength_subtitle),
    keywords = listOf("artwork", "cover", "blur", "gradient", "full screen", "アート", "カバー", "ぼかし", "グラデーション", "全画面", "強さ"),
    valueLabel = stringResource(R.string.artwork_blur_strength_value, strengthDp),
    sliderValue = strengthDp.toFloat(),
    sliderValueRange = 0f..200f,
    sliderSteps = 199,
    enabled = enabled,
    onSliderValueChange = { AppSettings.setFullBleedArtworkBottomBlurStrengthDp(it.roundToInt()) },
    activate = {},
)

@Composable
private fun instantStatusBarOnPlayerCloseSearchEntry(enabled: Boolean) = SettingsSearchEntry(
    title = stringResource(R.string.instant_status_bar_on_player_close),
    subtitle = stringResource(R.string.instant_status_bar_on_player_close_subtitle),
    keywords = listOf("status bar", "player", "instant", "ステータスバー", "プレイヤー", "即時"),
    checked = enabled,
    activate = { AppSettings.setInstantStatusBarOnPlayerClose(!enabled) },
)

@Composable
private fun hideStatusBarInLibraryPlaylistsSearchEntry(enabled: Boolean) = SettingsSearchEntry(
    title = stringResource(R.string.hide_status_bar_in_library_playlists),
    subtitle = stringResource(R.string.hide_status_bar_in_library_playlists_subtitle),
    keywords = listOf("status bar", "library", "playlist", "ステータスバー", "ライブラリ", "プレイリスト", "battery", "電池"),
    checked = enabled,
    activate = { AppSettings.setHideStatusBarInLibraryPlaylists(!enabled) },
)

@Composable
private fun hideRadioTopLabelsSearchEntry(enabled: Boolean) = SettingsSearchEntry(
    title = stringResource(R.string.hide_radio_top_labels),
    subtitle = stringResource(R.string.hide_radio_top_labels_subtitle),
    keywords = listOf("radio", "labels", "ラジオ", "ラベル", "お気に入り", "地域", "サービス"),
    checked = enabled,
    activate = { AppSettings.setHideRadioTopLabels(!enabled) },
)

@Composable
private fun bitPerfectPlaybackSearchEntry(enabled: Boolean, onActivate: () -> Unit) = SettingsSearchEntry(
    title = stringResource(R.string.bit_perfect_playback),
    subtitle = stringResource(R.string.bit_perfect_playback_subtitle),
    keywords = listOf("bitperfect", "bit-perfect", "bit perfect", "USB DAC", "AAudio", "PCM", "ビットパーフェクト", "音質"),
    checked = enabled,
    activate = onActivate,
)

@Composable
private fun FullBleedArtworkBottomBlurSettingsRow(strengthDp: Int, enabled: Boolean) {
    SettingsRow(
        icon = Icons.Rounded.BlurOn,
        title = stringResource(R.string.full_screen_artwork_bottom_blur_strength),
        subtitle = stringResource(R.string.full_screen_artwork_bottom_blur_strength_subtitle),
        value = stringResource(R.string.artwork_blur_strength_value, strengthDp),
    )
    Slider(
        value = strengthDp.toFloat(),
        onValueChange = { AppSettings.setFullBleedArtworkBottomBlurStrengthDp(it.roundToInt()) },
        steps = 199,
        valueRange = 0f..200f,
        enabled = enabled,
        modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 14.dp),
    )
}

@Composable
private fun AudioVisualizationSettingsRows(
    showPeakMeter: Boolean,
    showSpectrum: Boolean,
    showMilkDrop: Boolean,
    onPeakMeterChange: (Boolean) -> Unit,
    onSpectrumChange: (Boolean) -> Unit,
    onMilkDropChange: (Boolean) -> Unit,
) {
    SettingsRow(
        icon = Icons.Rounded.GraphicEq,
        title = stringResource(R.string.analog_digital_peak_meter),
        subtitle = stringResource(R.string.audio_visualization_permission_subtitle),
        trailing = {
            Switch(
                checked = showPeakMeter,
                onCheckedChange = onPeakMeterChange,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                    checkedBorderColor = MaterialTheme.colorScheme.primary,
                ),
            )
        },
        onClick = { onPeakMeterChange(!showPeakMeter) },
    )
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.GraphicEq,
        title = stringResource(R.string.spectrum_analyzer),
        subtitle = stringResource(R.string.audio_visualization_permission_subtitle),
        trailing = {
            Switch(
                checked = showSpectrum,
                onCheckedChange = onSpectrumChange,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                    checkedBorderColor = MaterialTheme.colorScheme.primary,
                ),
            )
        },
        onClick = { onSpectrumChange(!showSpectrum) },
    )
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.AutoAwesome,
        title = stringResource(R.string.milkdrop_visualizer),
        subtitle = stringResource(R.string.milkdrop_visualizer_subtitle),
        trailing = {
            Switch(
                checked = showMilkDrop,
                onCheckedChange = onMilkDropChange,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                    checkedBorderColor = MaterialTheme.colorScheme.primary,
                ),
            )
        },
        onClick = { onMilkDropChange(!showMilkDrop) },
    )
    RowDivider()
}

@Composable
private fun appleMusicLyricsButtonStyleSearchEntry(enabled: Boolean) = SettingsSearchEntry(
    title = stringResource(R.string.apple_music_lyrics_button_style),
    subtitle = stringResource(R.string.apple_music_button_style_subtitle),
    keywords = listOf("player", "lyrics", "Apple Music", "button", "style", "プレーヤー", "歌詞", "Apple Music風", "アイコン"),
    checked = enabled,
    activate = { AppSettings.setAppleMusicLyricsButtonStyle(!enabled) },
)

@Composable
private fun appleMusicChromecastButtonStyleSearchEntry(enabled: Boolean) = SettingsSearchEntry(
    title = stringResource(R.string.apple_music_chromecast_button_style),
    subtitle = stringResource(R.string.apple_music_button_style_subtitle),
    keywords = listOf("player", "chromecast", "cast", "Apple Music", "button", "style", "プレーヤー", "キャスト", "Apple Music風", "アイコン"),
    checked = enabled,
    activate = { AppSettings.setAppleMusicChromecastButtonStyle(!enabled) },
)

@Composable
private fun appleMusicOutputDeviceButtonStyleSearchEntry(enabled: Boolean) = SettingsSearchEntry(
    title = stringResource(R.string.apple_music_output_device_button_style),
    subtitle = stringResource(R.string.apple_music_output_device_button_style_subtitle),
    keywords = listOf("player", "audio output", "device", "Apple Music", "chromecast", "output", "プレーヤー", "出力デバイス", "デバイス", "Apple Music風", "アイコン"),
    checked = enabled,
    activate = { AppSettings.setAppleMusicOutputDeviceButtonStyle(!enabled) },
)

@Composable
private fun appleMusicQueueButtonStyleSearchEntry(enabled: Boolean) = SettingsSearchEntry(
    title = stringResource(R.string.apple_music_queue_button_style),
    subtitle = stringResource(R.string.apple_music_button_style_subtitle),
    keywords = listOf("player", "queue", "up next", "Apple Music", "button", "style", "プレーヤー", "キュー", "再生キュー", "Apple Music風", "アイコン"),
    checked = enabled,
    activate = { AppSettings.setAppleMusicQueueButtonStyle(!enabled) },
)

@Composable
private fun appleMusicStyleMenusSearchEntry(enabled: Boolean) = SettingsSearchEntry(
    title = stringResource(R.string.apple_music_style_menus),
    subtitle = stringResource(R.string.apple_music_style_menus_subtitle),
    keywords = listOf("menu", "popover", "sleep timer", "Apple Music", "メニュー", "ポップアップ", "スリープタイマー", "Apple Music風"),
    checked = enabled,
    activate = { AppSettings.setAppleMusicStyleMenus(!enabled) },
)

@Composable
private fun hideSettingsIconOnScrollSearchEntry(enabled: Boolean) = SettingsSearchEntry(
    title = stringResource(R.string.hide_settings_icon_on_scroll),
    subtitle = stringResource(R.string.hide_settings_icon_on_scroll_subtitle),
    keywords = listOf("settings", "gear", "scroll", "sticky", "follow", "歯車", "スクロール", "固定", "追従"),
    checked = enabled,
) { AppSettings.setHideSettingsIconOnScroll(!enabled) }

@Composable
private fun musicLibraryTopBarSettingsSearchEntries(
    pinned: Boolean,
    hiddenUntilTop: Boolean,
    stopLibraryAtScrollBounds: Boolean,
): List<SettingsSearchEntry> = listOf(
    SettingsSearchEntry(
        stringResource(R.string.pin_music_library_top_bar),
        stringResource(R.string.pin_music_library_top_bar_subtitle),
        listOf("songs", "albums", "artists", "library", "search", "all", "recently played", "filters", "sources", "top bar", "header", "sticky", "スクロール", "固定", "曲", "アルバム", "アーティスト", "ライブラリ", "検索", "すべて", "最近再生した曲", "音源", "絞り込み", "上部バー"),
        pinned,
    ) { AppSettings.setPinMusicLibraryTopBar(!pinned) },
    SettingsSearchEntry(
        stringResource(R.string.keep_music_library_top_bar_hidden_until_top),
        stringResource(R.string.keep_music_library_top_bar_hidden_until_top_subtitle),
        listOf("BitChord", "tabs", "songs", "albums", "artists", "library", "search", "all", "recently played", "filters", "sources", "top bar", "header", "scroll up", "upward", "reverse scroll", "first item", "スクロール", "上に戻る", "上方向", "再表示", "上部バー", "一番上", "先頭", "曲", "アルバム", "アーティスト", "ライブラリ", "検索", "すべて", "最近再生した曲", "音源", "絞り込み"),
        hiddenUntilTop,
    ) { AppSettings.setKeepMusicLibraryTopBarHiddenUntilTop(!hiddenUntilTop) },
    SettingsSearchEntry(
        stringResource(R.string.stop_library_at_scroll_bounds),
        stringResource(R.string.stop_library_at_scroll_bounds_subtitle),
        listOf("library", "overscroll", "rubber band", "bounce", "scroll", "top", "ライブラリ", "オーバースクロール", "スクロール", "先頭", "跳ね返り"),
        stopLibraryAtScrollBounds,
    ) { AppSettings.setStopLibraryAtScrollBounds(!stopLibraryAtScrollBounds) },
)

@Composable
private fun crossfadeSettingsSearchEntries(
    durationMs: Int,
    sliderIndex: Int,
    maximumIndex: Int,
    smartFade: Boolean,
    audioOffloadEnabled: Boolean,
    darPcmUpsamplingEnabled: Boolean,
    pioneerMsrEnabled: Boolean,
    dseeHxEnabled: Boolean,
): List<SettingsSearchEntry> = listOf(
    SettingsSearchEntry(
        title = stringResource(R.string.crossfade),
        subtitle = stringResource(if (smartFade) R.string.crossfade_disabled_by_automix else R.string.crossfade_subtitle),
        keywords = listOf("crossfade", "fade", "transition", "クロスフェード", "曲間"),
        valueLabel = if (durationMs == 0) stringResource(R.string.off)
            else stringResource(R.string.crossfade_value_precise, formatCrossfadeSeconds(durationMs)),
        sliderValue = sliderIndex.toFloat(),
        sliderValueRange = 0f..maximumIndex.toFloat(),
        sliderSteps = maximumIndex - 1,
        onSliderValueChange = { AppSettings.setCrossfadeFromSlider(it.roundToInt()) },
        enabled = !smartFade,
        activate = {},
    ),
    SettingsSearchEntry(
        title = stringResource(R.string.audio_offload),
        subtitle = stringResource(
            when {
                durationMs > 0 || smartFade -> R.string.audio_offload_disabled_by_transition
                pioneerMsrEnabled -> R.string.audio_offload_disabled_by_msr
                dseeHxEnabled -> R.string.audio_offload_disabled_by_dsee
                darPcmUpsamplingEnabled -> R.string.audio_offload_disabled_by_dsp
                else -> R.string.audio_offload_subtitle
            },
        ),
        keywords = listOf("audio offload", "offload", "hardware playback", "省電力", "オフロード再生"),
        checked = audioOffloadEnabled && durationMs == 0 && !smartFade && !darPcmUpsamplingEnabled && !pioneerMsrEnabled && !dseeHxEnabled,
        enabled = durationMs == 0 && !smartFade && !darPcmUpsamplingEnabled && !pioneerMsrEnabled && !dseeHxEnabled,
        activate = {
            if (durationMs == 0 && !smartFade && !darPcmUpsamplingEnabled && !pioneerMsrEnabled && !dseeHxEnabled) {
                AppSettings.setAudioOffloadEnabled(!audioOffloadEnabled)
            }
        },
    ),
)

@Composable
private fun widgetOpacitySearchEntry(opacity: Float): SettingsSearchEntry = SettingsSearchEntry(
    title = stringResource(R.string.pill_widget_opacity),
    subtitle = stringResource(R.string.pill_widget_opacity_subtitle),
    keywords = listOf("widget", "opacity", "transparency", "ウィジェット", "透明度"),
    valueLabel = stringResource(R.string.pill_widget_opacity_value, opacity.roundToInt()),
    sliderValue = opacity,
    sliderValueRange = 0f..100f,
    onSliderValueChange = AppSettings::setWidgetOpacity,
    activate = {},
)

@Composable
private fun widgetBackgroundOpacitySearchEntry(opacity: Float): SettingsSearchEntry = SettingsSearchEntry(
    title = stringResource(R.string.widget_background_opacity),
    subtitle = stringResource(R.string.widget_background_opacity_subtitle),
    keywords = listOf("widget", "background", "opacity", "transparency", "ウィジェット", "背景", "透明度"),
    valueLabel = stringResource(R.string.pill_widget_opacity_value, opacity.roundToInt()),
    sliderValue = opacity,
    sliderValueRange = 0f..100f,
    onSliderValueChange = AppSettings::setWidgetBackgroundOpacity,
    activate = {},
)

@Composable
private fun PlayerActionButtonStyleRow(
    icon: ImageVector,
    titleRes: Int,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    SettingsRow(
        icon = icon,
        title = stringResource(titleRes),
        subtitle = stringResource(R.string.apple_music_button_style_subtitle),
        trailing = {
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                    checkedBorderColor = MaterialTheme.colorScheme.primary,
                ),
            )
        },
        onClick = { onCheckedChange(!checked) },
    )
}

private fun sponsorBlockCategoryTitleRes(category: SponsorBlockCategory): Int = when (category) {
    SponsorBlockCategory.SPONSOR -> R.string.sponsorblock_category_sponsor
    SponsorBlockCategory.SELF_PROMOTION -> R.string.sponsorblock_category_self_promotion
    SponsorBlockCategory.INTERACTION -> R.string.sponsorblock_category_interaction
    SponsorBlockCategory.INTRO -> R.string.sponsorblock_category_intro
    SponsorBlockCategory.OUTRO -> R.string.sponsorblock_category_outro
    SponsorBlockCategory.PREVIEW -> R.string.sponsorblock_category_preview
    SponsorBlockCategory.MUSIC_OFF_TOPIC -> R.string.sponsorblock_category_music_off_topic
    SponsorBlockCategory.FILLER -> R.string.sponsorblock_category_filler
}

@Composable
internal fun SponsorBlockSettingsGroup() {
    val enabled by AppSettings.sponsorBlockEnabled.collectAsStateWithLifecycle()
    val colorSegments by AppSettings.sponsorBlockSeekbarColors.collectAsStateWithLifecycle()
    val selectedCategories by AppSettings.sponsorBlockCategories.collectAsStateWithLifecycle()
    SettingsGroup(
        header = stringResource(R.string.sponsorblock_settings_title),
        footer = stringResource(R.string.sponsorblock_settings_footer),
    ) {
        SettingsRow(
            icon = Icons.Rounded.FastForward,
            title = stringResource(R.string.sponsorblock_enabled),
            subtitle = stringResource(R.string.sponsorblock_enabled_subtitle),
            trailing = {
                Switch(
                    checked = enabled,
                    onCheckedChange = AppSettings::setSponsorBlockEnabled,
                    colors = SwitchDefaults.colors(
                        checkedTrackColor = MaterialTheme.colorScheme.primary,
                        checkedBorderColor = MaterialTheme.colorScheme.primary,
                    ),
                )
            },
            onClick = { AppSettings.setSponsorBlockEnabled(!enabled) },
        )
        RowDivider()
        SettingsRow(
            icon = Icons.Rounded.Palette,
            title = stringResource(R.string.sponsorblock_seekbar_colors),
            subtitle = stringResource(R.string.sponsorblock_seekbar_colors_subtitle),
            trailing = {
                Switch(
                    checked = colorSegments,
                    onCheckedChange = AppSettings::setSponsorBlockSeekbarColors,
                    colors = SwitchDefaults.colors(
                        checkedTrackColor = MaterialTheme.colorScheme.primary,
                        checkedBorderColor = MaterialTheme.colorScheme.primary,
                    ),
                )
            },
            onClick = { AppSettings.setSponsorBlockSeekbarColors(!colorSegments) },
        )
        SponsorBlockCategory.entries.forEach { category ->
            RowDivider()
            val checked = category.apiValue in selectedCategories
            SettingsRow(
                icon = Icons.Rounded.FastForward,
                title = stringResource(sponsorBlockCategoryTitleRes(category)),
                trailing = {
                    Switch(
                        checked = checked,
                        onCheckedChange = { isChecked ->
                            val updated = if (isChecked) selectedCategories + category.apiValue
                            else selectedCategories - category.apiValue
                            AppSettings.setSponsorBlockCategories(updated)
                        },
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = {
                    val updated = if (checked) selectedCategories - category.apiValue
                    else selectedCategories + category.apiValue
                    AppSettings.setSponsorBlockCategories(updated)
                },
            )
        }
    }
}

@Composable
private fun MainNavigationLucideIconSettingsRows() {
    val lucideTabIcons by AppSettings.lucideTabIcons.collectAsStateWithLifecycle()
    SettingsRow(
        icon = Icons.Rounded.AutoAwesome,
        title = stringResource(R.string.lucide_tab_icons),
        subtitle = stringResource(R.string.lucide_tab_icons_subtitle),
    )
    MainNavigationTab.entries.forEachIndexed { index, tab ->
        if (index > 0) RowDivider()
        val titleRes = when (tab) {
            MainNavigationTab.SONGS -> R.string.songs
            MainNavigationTab.ALBUMS -> R.string.albums
            MainNavigationTab.ARTISTS -> R.string.artists
            MainNavigationTab.LIBRARY -> R.string.library
            MainNavigationTab.SEARCH -> R.string.search
            MainNavigationTab.ALBUM_ARTISTS -> R.string.album_artists
            MainNavigationTab.FOLDERS -> R.string.folders
            MainNavigationTab.RADIO -> R.string.radio
            MainNavigationTab.HOME -> R.string.listen_now
            MainNavigationTab.GENRES -> R.string.genres
            MainNavigationTab.SERVICES -> R.string.services
            MainNavigationTab.COMPOSERS -> R.string.details_composer
            MainNavigationTab.YEARS -> R.string.details_year
            MainNavigationTab.RECORD_LABELS -> R.string.details_publisher
        }
        val key = "main:${tab.name}"
        val icon = BitChordIcons.lucideTabIconPair(key)?.first ?: return@forEachIndexed
        SettingsRow(
            icon = icon,
            title = stringResource(titleRes),
            subtitle = stringResource(R.string.lucide_tab_icon_subtitle),
            trailing = {
                Switch(
                    checked = key in lucideTabIcons,
                    onCheckedChange = { AppSettings.setLucideTabIconEnabled(key, it) },
                )
            },
            onClick = { AppSettings.setLucideTabIconEnabled(key, key !in lucideTabIcons) },
        )
    }
    RowDivider()
}

@Composable
private fun sponsorBlockSearchEntries(): List<SettingsSearchEntry> {
    val sponsorBlockEnabled by AppSettings.sponsorBlockEnabled.collectAsStateWithLifecycle()
    val colorSegments by AppSettings.sponsorBlockSeekbarColors.collectAsStateWithLifecycle()
    val sponsorBlockCategories by AppSettings.sponsorBlockCategories.collectAsStateWithLifecycle()
    return buildList {
        add(SettingsSearchEntry(
            stringResource(R.string.sponsorblock_enabled),
            stringResource(R.string.sponsorblock_enabled_subtitle),
            listOf("sponsorblock", "sponsor", "youtube sponsor", "skip sponsor", "広告", "スポンサー", "スキップ"),
            sponsorBlockEnabled,
        ) { AppSettings.setSponsorBlockEnabled(!sponsorBlockEnabled) })
        add(SettingsSearchEntry(
            stringResource(R.string.sponsorblock_seekbar_colors),
            stringResource(R.string.sponsorblock_seekbar_colors_subtitle),
            listOf("sponsorblock", "seekbar", "segments", "colors", "シークバー", "区間", "色", "カラー"),
            colorSegments,
        ) { AppSettings.setSponsorBlockSeekbarColors(!colorSegments) })
        SponsorBlockCategory.entries.forEach { category ->
            val categoryName = stringResource(sponsorBlockCategoryTitleRes(category))
            add(
                SettingsSearchEntry(
                    title = stringResource(R.string.sponsorblock_category_search_title, categoryName),
                    subtitle = stringResource(R.string.sponsorblock_settings_footer),
                    keywords = listOf(
                        "sponsorblock", "skip", "segment", category.apiValue,
                        "スポンサー", "スキップ", categoryName,
                    ),
                    checked = category.apiValue in sponsorBlockCategories,
                    activate = {
                        val current = AppSettings.sponsorBlockCategories.value
                        AppSettings.setSponsorBlockCategories(
                            if (category.apiValue in current) current - category.apiValue
                            else current + category.apiValue,
                        )
                    },
                ),
            )
        }
    }
}

/**
 * Grouped settings, in the shape phones have taught people to expect: inset
 * cards of rows, a leading glyph per row, the current value on the right, and a
 * plain-language footer under any group whose effect isn't obvious from its
 * title. Anything with more than two choices opens a sheet rather than pushing
 * a row of chips into the layout.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    /** The window's width, for the gates that depend on it. */
    windowWidth: Dp,
    onOpenReplay: () -> Unit,
    onOpenServices: () -> Unit,
    onLyricsSources: () -> Unit,
    onAppLanguage: () -> Unit,
    onPreloadArtworkNow: () -> Unit,
    onPlayCueSheet: (List<com.music.bitchord.data.model.Song>) -> Unit,
    onManageSources: () -> Unit,
    onWearOs: () -> Unit,
    onOpenConnect: () -> Unit,
    onCdRipComplete: () -> Unit,
    onStartHeadphoneBurnIn: (HeadphoneBurnInSource, Int, String?) -> Unit,
    onStopHeadphoneBurnIn: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var allFilesAccessGranted by remember(context) {
        mutableStateOf(Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && Environment.isExternalStorageManager())
    }
    val allFilesAccessSettingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        allFilesAccessGranted = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
            Environment.isExternalStorageManager()
    }
    val openAllFilesAccessSettings: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val appSettingsIntent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                data = Uri.parse("package:${context.packageName}")
            }
            val generalSettingsIntent = Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
            runCatching { allFilesAccessSettingsLauncher.launch(appSettingsIntent) }
                .onFailure {
                    runCatching { allFilesAccessSettingsLauncher.launch(generalSettingsIntent) }
                        .onFailure {
                            Toast.makeText(
                                context,
                                R.string.all_files_access_settings_unavailable,
                                Toast.LENGTH_LONG,
                            ).show()
                        }
                }
        }
    }
    val musicFolderRootPicker = rememberMusicFolderRootPicker(AppSettings::addLocalMusicFolderPath)
    val settingsScrollState = rememberScrollState()
    val setAudioVisualization: (Int, Boolean) -> Unit = { setting, enabled ->
        when (setting) {
            1 -> AppSettings.setShowAnalogDigitalPeakMeter(enabled)
            2 -> AppSettings.setShowSpectrumAnalyzer(enabled)
        }
    }
    var volumeHandoffBluetoothGranted by remember(context) {
        mutableStateOf(com.music.bitchord.playback.VolumeHandoff.canHearConnections(context))
    }
    val volumeHandoffBluetoothPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted -> volumeHandoffBluetoothGranted = granted }
    val popupOverlayPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        val granted = Settings.canDrawOverlays(context)
        AppSettings.setPopupExternalAudioPlayer(granted)
        if (!granted) {
            Toast.makeText(context, R.string.popup_overlay_access_not_granted, Toast.LENGTH_SHORT).show()
        }
    }
    val setPopupExternalAudioPlayerWithPermission: (Boolean) -> Unit = { enabled ->
        when {
            !enabled -> AppSettings.setPopupExternalAudioPlayer(false)
            Settings.canDrawOverlays(context) -> AppSettings.setPopupExternalAudioPlayer(true)
            else -> runCatching {
                popupOverlayPermissionLauncher.launch(
                    Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:${context.packageName}"),
                    ),
                )
            }.onFailure {
                Toast.makeText(context, R.string.popup_overlay_access_not_granted, Toast.LENGTH_SHORT).show()
            }
        }
    }
    var pendingExternalMediaEnable by rememberSaveable { mutableStateOf(false) }
    val externalMediaPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        ExternalMedia.setEnabled(context, AppSettings.externalMediaControlEnabled.value)
        if (pendingExternalMediaEnable) {
            if (ExternalMedia.permitted) {
                AppSettings.setExternalMediaControlEnabled(true)
                onOpenServices()
            } else {
                AppSettings.setExternalMediaControlEnabled(false)
                Toast.makeText(context, R.string.notification_access_required, Toast.LENGTH_LONG).show()
            }
            pendingExternalMediaEnable = false
        }
    }
    val setExternalMediaControlWithPermission: (Boolean) -> Unit = { enabled ->
        if (!enabled) {
            pendingExternalMediaEnable = false
            AppSettings.setExternalMediaControlEnabled(false)
        } else {
            ExternalMedia.setEnabled(context, AppSettings.externalMediaControlEnabled.value)
            if (ExternalMedia.permitted) {
                AppSettings.setExternalMediaControlEnabled(true)
                onOpenServices()
            } else {
                pendingExternalMediaEnable = true
                var launched = false
                for (intent in ExternalMedia.permissionSettingsIntents(context)) {
                    if (runCatching { externalMediaPermissionLauncher.launch(intent) }.isSuccess) {
                        launched = true
                        break
                    }
                }
                if (!launched) {
                    pendingExternalMediaEnable = false
                    AppSettings.setExternalMediaControlEnabled(false)
                    Toast.makeText(context, R.string.notification_access_open_failed, Toast.LENGTH_LONG).show()
                }
            }
        }
    }
    val setSpotifyIntegrationWithSetup: (Boolean) -> Unit = { enabled ->
        AppSettings.setSpotifyIntegrationEnabled(enabled)
        if (enabled) onOpenServices()
    }

    val skipSilence by AppSettings.skipSilence.collectAsStateWithLifecycle()
    val downloadStorageMode by AppSettings.downloadStorageMode.collectAsStateWithLifecycle()
    val wifiOnlyDownloads by AppSettings.wifiOnlyDownloads.collectAsStateWithLifecycle()
    val downloadDestinationTreeUri by AppSettings.downloadDestinationTreeUri.collectAsStateWithLifecycle()
    val downloadDestinationFolderAvailable = remember(context, downloadDestinationTreeUri) {
        val selected = downloadDestinationTreeUri?.let { runCatching { Uri.parse(it) }.getOrNull() }
        selected?.let { uri ->
            context.contentResolver.persistedUriPermissions.any { it.uri == uri && it.isWritePermission }
        } == true
    }
    val audioOffloadEnabled by AppSettings.audioOffloadEnabled.collectAsStateWithLifecycle()
    val crossfadeDurationMs by AppSettings.crossfadeDurationMs.collectAsStateWithLifecycle()
    val abRepeatEnabled by AppSettings.abRepeatEnabled.collectAsStateWithLifecycle()
    val headphoneBurnInEnabled by AppSettings.headphoneBurnInEnabled.collectAsStateWithLifecycle()
    val scheduledPlaylistSpec by ScheduledPlaylistScheduler.spec.collectAsStateWithLifecycle()
    val localPlaylists by LocalPlaylistStore.playlists.collectAsStateWithLifecycle()
    val crossfadeOptions = AppSettings.crossfadeDurationOptionsMs
    val crossfadeSliderIndex = AppSettings.crossfadeSliderIndex(crossfadeDurationMs)
    val smartFade by AppSettings.smartFadeEnabled.collectAsStateWithLifecycle()
    val automixPerformance by AppSettings.automixPerformanceMode.collectAsStateWithLifecycle()
    val vocalSeparationEnabled by AppSettings.vocalSeparationEnabled.collectAsStateWithLifecycle()
    val dolbyAtmos by AppSettings.dolbyAtmos.collectAsStateWithLifecycle()
    val diracAudioEnabled by AppSettings.diracAudioEnabled.collectAsStateWithLifecycle()
    val doubleTapToSeek by AppSettings.doubleTapToSeek.collectAsStateWithLifecycle()
    val playerGesturesEnabled by AppSettings.playerGesturesEnabled.collectAsStateWithLifecycle()
    val playerSwipeUpAction by AppSettings.playerSwipeUpAction.collectAsStateWithLifecycle()
    val widgetLiquidGlass by AppSettings.widgetLiquidGlass.collectAsStateWithLifecycle()
    val seekIntervalSeconds by AppSettings.seekIntervalSeconds.collectAsStateWithLifecycle()
    val recentlyPlayedThresholdSeconds by AppSettings.recentlyPlayedThresholdSeconds.collectAsStateWithLifecycle()
    val seekButtonMode by AppSettings.seekButtonMode.collectAsStateWithLifecycle()
    val seekButtonsInsideTrackControls by AppSettings.seekButtonsInsideTrackControls.collectAsStateWithLifecycle()
    val transportLeftAction by AppSettings.transportLeftAction.collectAsStateWithLifecycle()
    val transportRightAction by AppSettings.transportRightAction.collectAsStateWithLifecycle()
    val hideSeekButtonLabels by AppSettings.hideSeekButtonLabels.collectAsStateWithLifecycle()
    val spatialAudio by AppSettings.spatialAudio.collectAsStateWithLifecycle()
    val surround360Enabled by AppSettings.surround360Enabled.collectAsStateWithLifecycle()
    val panorama360Enabled by AppSettings.panorama360Enabled.collectAsStateWithLifecycle()
    val nerdStats by AppSettings.showNerdStats.collectAsStateWithLifecycle()
    val showBestPart by AppSettings.showBestPart.collectAsStateWithLifecycle()
    val nerdStatsAlwaysOnArtwork by AppSettings.nerdStatsAlwaysOnArtwork.collectAsStateWithLifecycle()
    val showAnalogDigitalPeakMeter by AppSettings.showAnalogDigitalPeakMeter.collectAsStateWithLifecycle()
    val showSpectrumAnalyzer by AppSettings.showSpectrumAnalyzer.collectAsStateWithLifecycle()
    val milkDropVisualizerEnabled by AppSettings.milkDropVisualizerEnabled.collectAsStateWithLifecycle()
    val reduceAnimation by AppSettings.reduceAnimation.collectAsStateWithLifecycle()
    val playerArtworkTransition by AppSettings.playerArtworkTransition.collectAsStateWithLifecycle()
    val nowPlayingSkin by AppSettings.nowPlayingSkin.collectAsStateWithLifecycle()
    val nowPlayingSkinLabel = nowPlayingSkin.localizedLabel()
    val retroPlayerBackground by AppSettings.retroPlayerBackground.collectAsStateWithLifecycle()
    val pillMotionStyle by AppSettings.pillMotionStyle.collectAsStateWithLifecycle()
    val reduceDynamicBlur by AppSettings.reduceDynamicBlur.collectAsStateWithLifecycle()
    val liquidGlass by AppSettings.liquidGlass.collectAsStateWithLifecycle()
    val liquidGlassLegacy by AppSettings.liquidGlassLegacy.collectAsStateWithLifecycle()
    val liquidGlassApple by AppSettings.liquidGlassApple.collectAsStateWithLifecycle()
    val classicNavBar by AppSettings.classicNavBar.collectAsStateWithLifecycle()
    val settingsHierarchicalNavigation by AppSettings.settingsHierarchicalNavigation.collectAsStateWithLifecycle()
    val settingsBitChordCategoryStyle by AppSettings.settingsBitChordCategoryStyle.collectAsStateWithLifecycle()
    val mainNavigationTabsPopup by AppSettings.mainNavigationTabsPopup.collectAsStateWithLifecycle()
    val settingsTopBarUsesMoreIcon by AppSettings.settingsTopBarUsesMoreIcon.collectAsStateWithLifecycle()
    val rootTabFloatingSettingsOnly by AppSettings.rootTabFloatingSettingsOnly.collectAsStateWithLifecycle()
    val rootTabLargeHeader by AppSettings.rootTabLargeHeader.collectAsStateWithLifecycle()
    val rootTabLabelsEnglish by AppSettings.rootTabLabelsEnglish.collectAsStateWithLifecycle()
    val homeTabTitleMode by AppSettings.homeTabTitleMode.collectAsStateWithLifecycle()
    val hideSettingsIconOnScroll by AppSettings.hideSettingsIconOnScroll.collectAsStateWithLifecycle()
    val pinMusicLibraryTopBar by AppSettings.pinMusicLibraryTopBar.collectAsStateWithLifecycle()
    val keepMusicLibraryTopBarHiddenUntilTop by AppSettings.keepMusicLibraryTopBarHiddenUntilTop.collectAsStateWithLifecycle()
    val stopLibraryAtScrollBounds by AppSettings.stopLibraryAtScrollBounds.collectAsStateWithLifecycle()
    val hideNavBarLabels by AppSettings.hideNavigationBarLabels.collectAsStateWithLifecycle()
    val hideRadioTopLabels by AppSettings.hideRadioTopLabels.collectAsStateWithLifecycle()
    val navigationBarMatchesMiniPlayerColor by AppSettings.navigationBarMatchesMiniPlayerColor.collectAsStateWithLifecycle()
    val navigationBarPlayerBackgroundColor by AppSettings.navigationBarPlayerBackgroundColor.collectAsStateWithLifecycle()
    val forceWhiteNavigationBar by AppSettings.forceWhiteNavigationBar.collectAsStateWithLifecycle()
    val playerInkColors by AppSettings.playerInkColors.collectAsStateWithLifecycle()
    val includeRemoteSourceMediaInLibrary by AppSettings.includeRemoteSourceMediaInLibrary.collectAsStateWithLifecycle()
    val storedVisibleMainTabs by AppSettings.visibleMainNavigationTabs.collectAsStateWithLifecycle()
    val visibleMainTabs = storedVisibleMainTabs - MainNavigationTab.SERVICES
    val mainTabOrder by AppSettings.mainNavigationTabOrder.collectAsStateWithLifecycle()
    val localTabs by AppSettings.visibleLocalLibraryTabs.collectAsStateWithLifecycle()
    val localTabOrder by AppSettings.localLibraryTabOrder.collectAsStateWithLifecycle()
    val libraryCategories by AppSettings.visibleLibraryCategories.collectAsStateWithLifecycle()
    val libraryCategoryOrder by AppSettings.libraryCategoryOrder.collectAsStateWithLifecycle()
    val localFolderHierarchy by AppSettings.localFolderHierarchy.collectAsStateWithLifecycle()
    val rememberLastOpenedFolder by AppSettings.rememberLastOpenedFolder.collectAsStateWithLifecycle()
    val localMusicFolderRoots by AppSettings.localMusicFolderRoots.collectAsStateWithLifecycle()
    val fullScreenCollectionArtwork by AppSettings.fullScreenCollectionArtwork.collectAsStateWithLifecycle()
    val persistentPlaylistArtwork by AppSettings.persistentPlaylistArtwork.collectAsStateWithLifecycle()
    val refreshPlaylistTagsOnPull by AppSettings.refreshPlaylistTagsOnPull.collectAsStateWithLifecycle()
    val playlistRefreshIndicatorStyle by AppSettings.playlistRefreshIndicatorStyle.collectAsStateWithLifecycle()
    val smartPlaylistsEnabled by AppSettings.smartPlaylistsEnabled.collectAsStateWithLifecycle()
    val whiteCollectionActionButtons by AppSettings.whiteCollectionActionButtons.collectAsStateWithLifecycle()
    val whiteCollectionPlayButton by AppSettings.whiteCollectionPlayButton.collectAsStateWithLifecycle()
    val tabletFullscreenPlayer by AppSettings.tabletFullscreenPlayer.collectAsStateWithLifecycle()
    val hideCollectionTopBar by AppSettings.hideCollectionTopBar.collectAsStateWithLifecycle()
    val hideFloatingCollectionControls by AppSettings.hideFloatingCollectionControls.collectAsStateWithLifecycle()
    val redesignedSavedQueueManager by AppSettings.redesignedSavedQueueManager.collectAsStateWithLifecycle()
    val hideSavedQueueHeading by AppSettings.hideSavedQueueHeading.collectAsStateWithLifecycle()
    val hideSavedQueuesHeading by AppSettings.hideSavedQueuesHeading.collectAsStateWithLifecycle()
    val hideQueueManagerTitle by AppSettings.hideQueueManagerTitle.collectAsStateWithLifecycle()
    val frostedPlayerDetails by AppSettings.frostedPlayerDetails.collectAsStateWithLifecycle()
    val playerPopupsUseArtworkColor by AppSettings.playerPopupsUseArtworkColor.collectAsStateWithLifecycle()
    val playerMenusUsePlayerBackgroundColor by AppSettings.playerMenusUsePlayerBackgroundColor.collectAsStateWithLifecycle()
    val hidePlayerPopupHandles by AppSettings.hidePlayerPopupHandles.collectAsStateWithLifecycle()
    val detailsSheetArtworkBackdrop by AppSettings.detailsSheetArtworkBackdrop.collectAsStateWithLifecycle()
    val tagEditorUsesPlayerDesign by AppSettings.tagEditorUsesPlayerDesign.collectAsStateWithLifecycle()
    val showEmbeddedComment by AppSettings.showEmbeddedComment.collectAsStateWithLifecycle()
    val queueManagerEqualsIcon by AppSettings.queueManagerEqualsIcon.collectAsStateWithLifecycle()
    val hideQueueLabel by AppSettings.hideQueueLabel.collectAsStateWithLifecycle()
    val queueHeadingMusicNoteIcon by AppSettings.queueHeadingMusicNoteIcon.collectAsStateWithLifecycle()
    val queueHeadingItalicPlayQueue by AppSettings.queueHeadingItalicPlayQueue.collectAsStateWithLifecycle()
    val queueClearTrashIcon by AppSettings.queueClearTrashIcon.collectAsStateWithLifecycle()
    val hidePlaybackTuningTitle by AppSettings.hidePlaybackTuningTitle.collectAsStateWithLifecycle()
    val playbackTuningThinSliders by AppSettings.playbackTuningThinSliders.collectAsStateWithLifecycle()
    val launcherIcon by AppSettings.launcherIcon.collectAsStateWithLifecycle()
    val artistsOpenAlbums by AppSettings.artistsOpenAlbums.collectAsStateWithLifecycle()
    val shuffleArtistAlbums by AppSettings.shuffleArtistAlbums.collectAsStateWithLifecycle()
    val weightedShuffleEnabled by AppSettings.weightedShuffleEnabled.collectAsStateWithLifecycle()
    val onlineAlbumArtistArtwork by AppSettings.onlineAlbumArtistArtwork.collectAsStateWithLifecycle()
    val artistDeezerArtworkEnabled by AppSettings.artistDeezerArtworkEnabled.collectAsStateWithLifecycle()
    val playerArtistPageMode by AppSettings.playerArtistPageMode.collectAsStateWithLifecycle()
    val showLocalArtistSections by AppSettings.showLocalArtistSections.collectAsStateWithLifecycle()
    val showArtistRecommendations by AppSettings.showArtistRecommendations.collectAsStateWithLifecycle()
    val showArtistOverview by AppSettings.showArtistOverview.collectAsStateWithLifecycle()
    val centerArtistDetailName by AppSettings.centerArtistDetailName.collectAsStateWithLifecycle()
    val artistDetailMostPlayedLabelAsTracks by AppSettings.artistDetailMostPlayedLabelAsTracks.collectAsStateWithLifecycle()
    val artistDetailActionsLiquidGlass by AppSettings.artistDetailActionsLiquidGlass.collectAsStateWithLifecycle()
    val hideArtistAudienceStats by AppSettings.hideArtistAudienceStats.collectAsStateWithLifecycle()
    val playerArtistPageModeLabel = stringResource(
        when (playerArtistPageMode) {
            PlayerArtistPageMode.LOCAL -> R.string.player_artist_page_mode_local
            PlayerArtistPageMode.ONLINE -> R.string.player_artist_page_mode_online
            PlayerArtistPageMode.HYBRID -> R.string.player_artist_page_mode_hybrid
            PlayerArtistPageMode.OLD -> R.string.player_artist_page_mode_old
        },
    )
    val signatureApiEnabled by AppSettings.signatureApiEnabled.collectAsStateWithLifecycle()
    val loadOnlineArtworkForLocalArtists by AppSettings.loadOnlineArtworkForLocalArtists.collectAsStateWithLifecycle()
    val spotifySpdcToken by AppSettings.spotifySpdcToken.collectAsStateWithLifecycle()
    val prioritizeSpotifyCanvas by AppSettings.prioritizeSpotifyCanvas.collectAsStateWithLifecycle()
    val startupTab by AppSettings.startupTab.collectAsStateWithLifecycle()
    val quickActions by AppSettings.playerQuickActions.collectAsStateWithLifecycle()
    val hidePlayerQuickActionCircles by AppSettings.hidePlayerQuickActionCircles.collectAsStateWithLifecycle()
    val playerQuickActionScale by AppSettings.playerQuickActionScale.collectAsStateWithLifecycle()
    val playerQuickActionGlass by AppSettings.playerQuickActionLiquidGlass.collectAsStateWithLifecycle()
    val hidePlayerControlHighlightCircles by AppSettings.hidePlayerControlHighlightCircles.collectAsStateWithLifecycle()
    val externalMediaControlEnabled by AppSettings.externalMediaControlEnabled.collectAsStateWithLifecycle()
    val externalMediaAccessActive = externalMediaControlEnabled && ExternalMedia.permitted
    val spotifyIntegrationEnabled by AppSettings.spotifyIntegrationEnabled.collectAsStateWithLifecycle()
    val hiddenPlayerDetailsActions by AppSettings.hiddenPlayerDetailsActions.collectAsStateWithLifecycle()
    val playerDetailsActionOrder by AppSettings.playerDetailsActionOrder.collectAsStateWithLifecycle()
    val audioCutterEnabled by AppSettings.audioCutterEnabled.collectAsStateWithLifecycle()
    val artworkBackdropBlurDp by AppSettings.artworkBackdropBlurDp.collectAsStateWithLifecycle()
    val keepScreenOn by AppSettings.keepScreenOn.collectAsStateWithLifecycle()
    val keepScreenOnDuringLyrics by AppSettings.keepScreenOnDuringLyrics.collectAsStateWithLifecycle()
    val showStatusBar by AppSettings.showStatusBar.collectAsStateWithLifecycle()
    val hideStatusBarInLibraryPlaylists by AppSettings.hideStatusBarInLibraryPlaylists.collectAsStateWithLifecycle()
    val showPlayerStatusBar by AppSettings.showPlayerStatusBar.collectAsStateWithLifecycle()
    val shareNowPlayingScreenshot by AppSettings.shareNowPlayingScreenshot.collectAsStateWithLifecycle()
    val instantStatusBarOnPlayerClose by AppSettings.instantStatusBarOnPlayerClose.collectAsStateWithLifecycle()
    val showNavigationBar by AppSettings.showNavigationBar.collectAsStateWithLifecycle()
    val musicOnlyDeviceMode by AppSettings.musicOnlyDeviceMode.collectAsStateWithLifecycle()
    val orientationMode by AppSettings.screenOrientationMode.collectAsStateWithLifecycle()
    val favoriteUsesStar by AppSettings.favoriteUsesStar.collectAsStateWithLifecycle()
    val mediaControlFavoriteUsesStar by AppSettings.mediaControlFavoriteUsesStar.collectAsStateWithLifecycle()
    val mediaControlSecondaryAction by AppSettings.mediaControlSecondaryAction.collectAsStateWithLifecycle()
    val hideMediaControlCustomActions by AppSettings.hideMediaControlCustomActions.collectAsStateWithLifecycle()
    val restartQueueWhenEnded by AppSettings.restartQueueWhenEnded.collectAsStateWithLifecycle()
    val advanceQueueWhenRepeatOff by AppSettings.advanceQueueWhenRepeatOff.collectAsStateWithLifecycle()
    val persistentLocalArtwork by AppSettings.persistentLocalArtwork.collectAsStateWithLifecycle()
    val folderArtworkFallbackMode by AppSettings.folderArtworkFallbackMode.collectAsStateWithLifecycle()
    var showFolderArtworkFallbackModeDialog by remember { mutableStateOf(false) }
    FolderArtworkPermissionEffect(folderArtworkFallbackMode)
    var showPlaylistRefreshIndicatorStyleDialog by remember { mutableStateOf(false) }
    var showPlayerArtistPageModeDialog by remember { mutableStateOf(false) }
    var showHomeTabTitleModeDialog by remember { mutableStateOf(false) }
    val resamplerCutoffHz by AppSettings.resamplerCutoffHz.collectAsStateWithLifecycle()
    val darPcmUpsamplingEnabled by AppSettings.darPcmUpsamplingEnabled.collectAsStateWithLifecycle()
    val pioneerMsrEnabled by AppSettings.pioneerMsrEnabled.collectAsStateWithLifecycle()
    val pioneerMsrLibraryAvailable by PioneerMsrNative.libraryAvailable.collectAsStateWithLifecycle()
    val pioneerMsrDeviceSupported = PioneerMsrNative.isDeviceSupported
    val dseeHxEnabled by AppSettings.dseeHxEnabled.collectAsStateWithLifecycle()
    val pioneerMsrAvailable = pioneerMsrDeviceSupported && pioneerMsrLibraryAvailable
    val dsdPlaybackEnabled by AppSettings.dsdPlaybackEnabled.collectAsStateWithLifecycle()
    val ffmpegUnsupportedAudioTranscodeEnabled by AppSettings.ffmpegUnsupportedAudioTranscodeEnabled.collectAsStateWithLifecycle()
    val inAppVideoPlaybackEnabled by AppSettings.inAppVideoPlaybackEnabled.collectAsStateWithLifecycle()
    val showVideoAudioVersionButton by AppSettings.showVideoAudioVersionButton.collectAsStateWithLifecycle()
    val loudnessNormalization by AppSettings.loudnessNormalization.collectAsStateWithLifecycle()
    val loudnessOffOnSpeaker by AppSettings.loudnessOffOnSpeaker.collectAsStateWithLifecycle()
    val volumeBoostEnabled by AppSettings.volumeBoostEnabled.collectAsStateWithLifecycle()
    val volumeBoostDb by AppSettings.volumeBoostDb.collectAsStateWithLifecycle()
    val widgetOpacity by AppSettings.widgetOpacity.collectAsStateWithLifecycle()
    val widgetBackgroundOpacity by AppSettings.widgetBackgroundOpacity.collectAsStateWithLifecycle()
    val liquidGlassSupported = isGlassSupported()
    val lyricsBlur by AppSettings.lyricsBlur.collectAsStateWithLifecycle()
    val lyricsBlurStrength by AppSettings.lyricsBlurStrength.collectAsStateWithLifecycle()
    val lyricsFontScale by AppSettings.lyricsFontScale.collectAsStateWithLifecycle()
    val lyricsTextAlignment by AppSettings.lyricsTextAlignment.collectAsStateWithLifecycle()
    val showLyricsFurigana by AppSettings.showLyricsFurigana.collectAsStateWithLifecycle()
    val smoothCharacterLyrics by AppSettings.smoothCharacterLyrics.collectAsStateWithLifecycle()
    val autoFitOneLineLyrics by AppSettings.autoFitOneLineLyrics.collectAsStateWithLifecycle()
    val compactLyricsSearchSources by AppSettings.compactLyricsSearchSources.collectAsStateWithLifecycle()
    val preferEmbeddedLocalLyrics by AppSettings.preferEmbeddedLocalLyrics.collectAsStateWithLifecycle()
    val removeNeteaseLyricCredits by AppSettings.removeNeteaseLyricCredits.collectAsStateWithLifecycle()
    val keepJapaneseNeteaseLyricLines by AppSettings.keepJapaneseNeteaseLyricLines.collectAsStateWithLifecycle()
    val removeNeteaseLeadingBraceCredits by AppSettings.removeNeteaseLeadingBraceCredits.collectAsStateWithLifecycle()
    val convertNeteaseToJapaneseKanji by AppSettings.convertNeteaseToJapaneseKanji.collectAsStateWithLifecycle()
    val removeQqMusicLyricMetadata by AppSettings.removeQqMusicLyricMetadata.collectAsStateWithLifecycle()
    val removeQqMusicTimestampArtifacts by AppSettings.removeQqMusicTimestampArtifacts.collectAsStateWithLifecycle()
    val convertFollowLyricsToJapaneseKanji by AppSettings.convertFollowLyricsToJapaneseKanji.collectAsStateWithLifecycle()
    val convertFollowLyricsSimplifiedToJapaneseKanji by AppSettings.convertFollowLyricsSimplifiedToJapaneseKanji.collectAsStateWithLifecycle()
    val removeFollowLyricsCreditRows by AppSettings.removeFollowLyricsCreditRows.collectAsStateWithLifecycle()
    val convertKugouToJapaneseKanji by AppSettings.convertKugouToJapaneseKanji.collectAsStateWithLifecycle()
    val removeKugouLyricMetadata by AppSettings.removeKugouLyricMetadata.collectAsStateWithLifecycle()
    val translateLyricsWithPlamo by AppSettings.translateLyricsWithPlamo.collectAsStateWithLifecycle()
    val hideLyricsTranslationProgress by AppSettings.hideLyricsTranslationProgress.collectAsStateWithLifecycle()
    val showLyricsCloseButton by AppSettings.showLyricsCloseButton.collectAsStateWithLifecycle()
    val hideLyricsStatusText by AppSettings.hideLyricsStatusText.collectAsStateWithLifecycle()
    val hideLyricsSavedMessage by AppSettings.hideLyricsSavedMessage.collectAsStateWithLifecycle()
    val hideLyricsUnavailableLabel by AppSettings.hideLyricsUnavailableLabel.collectAsStateWithLifecycle()
    val hideLyricsGapNote by AppSettings.hideLyricsGapNote.collectAsStateWithLifecycle()
    val showLyricsPreviousControl by AppSettings.showLyricsPreviousControl.collectAsStateWithLifecycle()
    val showLyricsPlayPauseControl by AppSettings.showLyricsPlayPauseControl.collectAsStateWithLifecycle()
    val showLyricsNextControl by AppSettings.showLyricsNextControl.collectAsStateWithLifecycle()
    val lyricsTransportControlSize by AppSettings.lyricsTransportControlSize.collectAsStateWithLifecycle()
    val lyricsTransportControlsCentered by AppSettings.lyricsTransportControlsCentered.collectAsStateWithLifecycle()
    val artworkTapAction by AppSettings.artworkTapAction.collectAsStateWithLifecycle()
    val lyricsReplaceArtworkOnly by AppSettings.lyricsReplaceArtworkOnly.collectAsStateWithLifecycle()
    val lyricsSyncFiveSecondSeek by AppSettings.lyricsSyncFiveSecondSeek.collectAsStateWithLifecycle()
    val hidePlayerHeaderDuringLyrics by AppSettings.hidePlayerHeaderDuringLyrics.collectAsStateWithLifecycle()
    val showPlayerLyricsStrip by AppSettings.showPlayerLyricsStrip.collectAsStateWithLifecycle()
    val hidePlayerLyricsStripChevron by AppSettings.hidePlayerLyricsStripChevron.collectAsStateWithLifecycle()
    val offlineMode by AppSettings.offlineMode.collectAsStateWithLifecycle()
    val proxyEnabled by AppSettings.proxyEnabled.collectAsStateWithLifecycle()
    val proxyProtocol by AppSettings.proxyProtocol.collectAsStateWithLifecycle()
    val proxyHost by AppSettings.proxyHost.collectAsStateWithLifecycle()
    val proxyPort by AppSettings.proxyPort.collectAsStateWithLifecycle()
    val secureDnsMode by AppSettings.secureDnsMode.collectAsStateWithLifecycle()
    val secureDnsCustomUrl by AppSettings.secureDnsCustomUrl.collectAsStateWithLifecycle()
    val youtubeMusicEnabled by AppSettings.youtubeMusicEnabled.collectAsStateWithLifecycle()
    val youtubeMusicSearchDefault by AppSettings.youtubeMusicSearchDefault.collectAsStateWithLifecycle()
    val includeYoutubeMusicVideosInSearch by AppSettings.includeYoutubeMusicVideosInSearch.collectAsStateWithLifecycle()
    val hideLosslessLabel by AppSettings.hideLosslessLabel.collectAsStateWithLifecycle()
    val showTrackDurationInsteadOfRemaining by AppSettings.showTrackDurationInsteadOfRemaining.collectAsStateWithLifecycle()
    val popupExternalAudioPlayer by AppSettings.popupExternalAudioPlayer.collectAsStateWithLifecycle()
    val preventPlayAtZeroVolume by AppSettings.preventPlayAtZeroVolume.collectAsStateWithLifecycle()
    val pausePlaybackAtZeroVolume by AppSettings.pausePlaybackAtZeroVolume.collectAsStateWithLifecycle()
    val useLibraryIconForPlaylistControl by AppSettings.useLibraryIconForPlaylistControl.collectAsStateWithLifecycle()
    val visiblePlayerControls by AppSettings.visiblePlayerControls.collectAsStateWithLifecycle()
    val playerControlOrder by AppSettings.playerControlOrder.collectAsStateWithLifecycle()
    val appleMusicLyricsButtonStyle by AppSettings.appleMusicLyricsButtonStyle.collectAsStateWithLifecycle()
    val appleMusicChromecastButtonStyle by AppSettings.appleMusicChromecastButtonStyle.collectAsStateWithLifecycle()
    val appleMusicOutputDeviceButtonStyle by AppSettings.appleMusicOutputDeviceButtonStyle.collectAsStateWithLifecycle()
    val appleMusicQueueButtonStyle by AppSettings.appleMusicQueueButtonStyle.collectAsStateWithLifecycle()
    val appleMusicStyleMenus by AppSettings.appleMusicStyleMenus.collectAsStateWithLifecycle()
    val hidePlayerArtist by AppSettings.hidePlayerArtist.collectAsStateWithLifecycle()
    val hideUnknownPlayerArtist by AppSettings.hideUnknownPlayerArtist.collectAsStateWithLifecycle()
    val hideUnknownMiniPlayerArtist by AppSettings.hideUnknownMiniPlayerArtist.collectAsStateWithLifecycle()
    val hideUnknownPlaylistArtist by AppSettings.hideUnknownPlaylistArtist.collectAsStateWithLifecycle()
    val centerPlayerTrackInfo by AppSettings.centerPlayerTrackInfo.collectAsStateWithLifecycle()
    val playerDetailsVerticalMenu by AppSettings.playerDetailsVerticalMenu.collectAsStateWithLifecycle()
    val preloadAlbumArtOnStartup by AppSettings.preloadAlbumArtOnStartup.collectAsStateWithLifecycle()
    val playerArtworkMode by AppSettings.playerArtworkMode.collectAsStateWithLifecycle()
    val animateFullScreenArtworkOnTrackChange by
        AppSettings.animateFullScreenArtworkOnTrackChange.collectAsStateWithLifecycle()
    val portraitCoverArt by AppSettings.portraitCoverArt.collectAsStateWithLifecycle()
    val fullBleedArtworkBottomBlurStrengthDp by AppSettings.fullBleedArtworkBottomBlurStrengthDp.collectAsStateWithLifecycle()
    val bitChordStylePlayerBlur by AppSettings.bitChordStylePlayerBlur.collectAsStateWithLifecycle()
    val fullBleedPanelsUseSquareBackdrop by AppSettings.fullBleedPanelsUseSquareBackdrop.collectAsStateWithLifecycle()
    val preserveArtworkShapeInCompactTransitions by AppSettings.preserveArtworkShapeInCompactTransitions.collectAsStateWithLifecycle()
    val keepArtworkFullSizeWhenPaused by AppSettings.keepArtworkFullSizeWhenPaused.collectAsStateWithLifecycle()
    val legacyMeshGradient by AppSettings.legacyMeshGradient.collectAsStateWithLifecycle()
    val syncedLyrics by AppSettings.syncedLyrics.collectAsStateWithLifecycle()
    val autoSelectSyncedLyricsSearchResult by AppSettings.autoSelectSyncedLyricsSearchResult.collectAsStateWithLifecycle()
    val showLyricsSourceSwitcher by AppSettings.showLyricsSourceSwitcher.collectAsStateWithLifecycle()
    val lyricsGlobeOpensSearch by AppSettings.lyricsGlobeOpensSearch.collectAsStateWithLifecycle()
    val lyricsGlobeAutoSearch by AppSettings.lyricsGlobeAutoSearch.collectAsStateWithLifecycle()
    val artistSlashSeparators by AppSettings.artistSlashSeparators.collectAsStateWithLifecycle()
    val artistSlashSeparatorExceptions by AppSettings.artistSlashSeparatorExceptions.collectAsStateWithLifecycle()
    val autoEmbedLyrics by AppSettings.autoEmbedLyrics.collectAsStateWithLifecycle()
    val autoShowLyricsOnPlayback by AppSettings.autoShowLyricsOnPlayback.collectAsStateWithLifecycle()
    val autoFetchLyricsOnYoutubePlayback by AppSettings.autoFetchLyricsOnYoutubePlayback.collectAsStateWithLifecycle()
    val lyricsWebSearchQuery by AppSettings.lyricsWebSearchQuery.collectAsStateWithLifecycle()
    var ctcModelFilesPresent by remember(context) { mutableStateOf(CtcModelStore.hasAnyFiles(context)) }
    var showDeleteCtcModelDialog by remember { mutableStateOf(false) }
    var deletingCtcModel by remember { mutableStateOf(false) }
    var plamoModelPresent by remember(context) { mutableStateOf(false) }
    var plamoPartialBytes by remember(context) { mutableStateOf(0L) }
    var plamoDownloadPercent by remember(context) { mutableStateOf(-1) }
    var plamoDownloadCanceled by remember(context) { mutableStateOf(false) }
    var showPlamoModelDialog by remember { mutableStateOf(false) }
    var deletingPlamoModel by remember { mutableStateOf(false) }
    LaunchedEffect(context) {
        val modelState = withContext(Dispatchers.IO) {
            PlamoLyricsTranslation.hasDownloadedModel(context) to PlamoLyricsTranslation.downloadPartialBytes(context)
        }
        plamoModelPresent = modelState.first
        plamoPartialBytes = modelState.second
    }
    var showLyricsWebSearchQueryDialog by remember { mutableStateOf(false) }
    var showArtistSlashSeparatorExceptionsDialog by remember { mutableStateOf(false) }
    var lyricsWebSearchQueryDraft by remember(lyricsWebSearchQuery) { mutableStateOf(lyricsWebSearchQuery) }
    val lyricsExtensionsEnabled by AppSettings.lyricsExtensionsEnabled.collectAsStateWithLifecycle()
    val lyricsSources by AppSettings.lyricsSources.collectAsStateWithLifecycle()
    val lyricsSourceOrder by AppSettings.lyricsSourceOrder.collectAsStateWithLifecycle()
    val showLyricsLogs by AppSettings.showLyricsLogs.collectAsStateWithLifecycle()
    val theme by AppSettings.themeMode.collectAsStateWithLifecycle()
    val customFontPath by AppSettings.customFontPath.collectAsStateWithLifecycle()
    val customFontName by AppSettings.customFontName.collectAsStateWithLifecycle()
    val gridColumns by AppSettings.gridColumns.collectAsStateWithLifecycle()
    val gridTitleOverlay by AppSettings.gridTitleOverlay.collectAsStateWithLifecycle()
    val hideLibraryGridPlaylistPlayButton by AppSettings.hideLibraryGridPlaylistPlayButton.collectAsStateWithLifecycle()
    val libraryGridPlaylistMenuUsesArtworkColor by AppSettings.libraryGridPlaylistMenuUsesArtworkColor.collectAsStateWithLifecycle()
    val lockBottomBarExpanded by AppSettings.lockBottomBarExpanded.collectAsStateWithLifecycle()
    val volumeHandoff by AppSettings.volumeHandoff.collectAsStateWithLifecycle()
    val autoplaySource by AppSettings.autoplaySource.collectAsStateWithLifecycle()
    val lyricsAutoStrictness by AppSettings.lyricsAutoStrictness.collectAsStateWithLifecycle()
    val customThemeImageUri by AppSettings.customThemeImageUri.collectAsStateWithLifecycle()
    val matchButtonAccentToArtwork by AppSettings.matchButtonAccentToArtwork.collectAsStateWithLifecycle()
    val miniPlayerArtworkColor by AppSettings.miniPlayerArtworkColor.collectAsStateWithLifecycle()
    val miniPlayerPlayerBackgroundColor by AppSettings.miniPlayerPlayerBackgroundColor.collectAsStateWithLifecycle()
    val miniPlayerArtworkOutline by AppSettings.miniPlayerArtworkOutline.collectAsStateWithLifecycle()
    val miniPlayerPreviousButton by AppSettings.miniPlayerPreviousButton.collectAsStateWithLifecycle()
    val miniPlayerUseDoubleArrowSkipButtons by AppSettings.miniPlayerUseDoubleArrowSkipButtons.collectAsStateWithLifecycle()
    val playerSkipButtonsMatchMiniPlayer by AppSettings.playerSkipButtonsMatchMiniPlayer.collectAsStateWithLifecycle()
    val repeatButtonUsesReferenceIcon by AppSettings.repeatButtonUsesReferenceIcon.collectAsStateWithLifecycle()
    val miniPlayerSwipeChangesTrack by AppSettings.miniPlayerSwipeChangesTrack.collectAsStateWithLifecycle()
    val miniPlayerSwipeUpExpands by AppSettings.miniPlayerSwipeUpExpands.collectAsStateWithLifecycle()
    val miniPlayerSwipeDownDismisses by AppSettings.miniPlayerSwipeDownDismisses.collectAsStateWithLifecycle()
    val playlistTrackMenuUsesArtworkColor by AppSettings.playlistTrackMenuUsesArtworkColor.collectAsStateWithLifecycle()
    val playlistPlaybackSettingsUseArtworkColor by AppSettings.playlistPlaybackSettingsUseArtworkColor.collectAsStateWithLifecycle()
    val playerTitleFontSizeSp by AppSettings.playerTitleFontSizeSp.collectAsStateWithLifecycle()
    val playerArtistFontSizeSp by AppSettings.playerArtistFontSizeSp.collectAsStateWithLifecycle()
    val playerPlayPauseIconSizeDp by AppSettings.playerPlayPauseIconSizeDp.collectAsStateWithLifecycle()
    val playerPlayPauseCornerRadiusPercent by AppSettings.playerPlayPauseCornerRadiusPercent.collectAsStateWithLifecycle()
    val playerPlayPauseAnimation by AppSettings.playerPlayPauseAnimation.collectAsStateWithLifecycle()
    val playerSkipAnimations by AppSettings.playerSkipAnimations.collectAsStateWithLifecycle()
    val playerTransportButtonSpacingDp by AppSettings.playerTransportButtonSpacingDp.collectAsStateWithLifecycle()
    val playerActionButtonSpacingDp by AppSettings.playerActionButtonSpacingDp.collectAsStateWithLifecycle()
    val playerQueueRainbowBackdrop by AppSettings.playerQueueRainbowBackdrop.collectAsStateWithLifecycle()
    val collectionQueueRainbowBackdrop by AppSettings.collectionQueueRainbowBackdrop.collectAsStateWithLifecycle()
    val playerSideControlScale by AppSettings.playerSideControlScale.collectAsStateWithLifecycle()
    val playerOuterActionControlScale by AppSettings.playerOuterActionControlScale.collectAsStateWithLifecycle()
    val playerSeekBarVerticalOffsetDp by AppSettings.playerSeekBarVerticalOffsetDp.collectAsStateWithLifecycle()
    val playerLyricsStripVerticalOffsetDp by AppSettings.playerLyricsStripVerticalOffsetDp.collectAsStateWithLifecycle()
    val playerTransportVerticalOffsetDp by AppSettings.playerTransportVerticalOffsetDp.collectAsStateWithLifecycle()
    val playerBottomActionsVerticalOffsetDp by AppSettings.playerBottomActionsVerticalOffsetDp.collectAsStateWithLifecycle()
    val showPlayerTopGrabber by AppSettings.showPlayerTopGrabber.collectAsStateWithLifecycle()
    val parametricEqEnabled by AppSettings.parametricEqEnabled.collectAsStateWithLifecycle()
    val stereoWidthEnabled by AppSettings.stereoWidthEnabled.collectAsStateWithLifecycle()
    val crossfeedEnabled by AppSettings.crossfeedEnabled.collectAsStateWithLifecycle()
    val karaokeCenterCancellationEnabled by AppSettings.karaokeCenterCancellationEnabled.collectAsStateWithLifecycle()
    val karaokeVocalReductionPercent by AppSettings.karaokeVocalReductionPercent.collectAsStateWithLifecycle()
    val karaokeInstrumentLevelPercent by AppSettings.karaokeInstrumentLevelPercent.collectAsStateWithLifecycle()
    val ebuR128Enabled by AppSettings.ebuR128Enabled.collectAsStateWithLifecycle()
    val convolutionEqEnabled by AppSettings.convolutionEqEnabled.collectAsStateWithLifecycle()
    val tpdfDitherEnabled by AppSettings.tpdfDitherEnabled.collectAsStateWithLifecycle()
    val channelSwapEnabled by AppSettings.channelSwapEnabled.collectAsStateWithLifecycle()
    val reverbEnabled by AppSettings.reverbEnabled.collectAsStateWithLifecycle()
    val sessionId by AppSettings.audioSessionId.collectAsStateWithLifecycle()
    val outputPcmMode by AppSettings.outputPcmMode.collectAsStateWithLifecycle()
    val bitPerfectMode by AppSettings.bitPerfectMode.collectAsStateWithLifecycle()
    val bitPerfectStatus by BitPerfectOutput.status.collectAsStateWithLifecycle()
    val usbAllowFixedVolume by AppSettings.usbAllowFixedVolume.collectAsStateWithLifecycle()
    val convertForLimitedDac by AppSettings.convertForLimitedDac.collectAsStateWithLifecycle()
    val preferUsbDac by AppSettings.preferUsbDac.collectAsStateWithLifecycle()
    val speakerPlaybackAllowed by AppSettings.speakerPlaybackAllowed.collectAsStateWithLifecycle()
    val autoPlayOnHeadphoneConnect by AppSettings.autoPlayOnHeadphoneConnect.collectAsStateWithLifecycle()
    val bluetoothButtonAction by AppSettings.bluetoothButtonAction.collectAsStateWithLifecycle()
    val outputStatus by AudioOutputStatus.current.collectAsStateWithLifecycle()
    val sourceAudioStats by NerdStats.current.collectAsStateWithLifecycle()
    val availableSystemAudioEffects = remember {
        runCatching {
            AudioEffect.queryEffects().orEmpty()
                .mapNotNull { descriptor ->
                    val name = descriptor.name?.trim().orEmpty()
                    val maker = descriptor.implementor?.trim().orEmpty()
                    when {
                        name.isBlank() -> null
                        maker.isBlank() -> name
                        else -> "$name ($maker)"
                    }
                }
                .distinct()
                .take(4)
        }.getOrDefault(emptyList())
    }
    var transportActionSlot by rememberSaveable { mutableStateOf("") }
    var showBitPerfectModeDialog by remember { mutableStateOf(false) }
    var pendingBitPerfectMode by remember { mutableStateOf<BitPerfectMode?>(null) }
    var showFixedVolumeConfirmation by remember { mutableStateOf(false) }
    val bitPerfectModeLabel = stringResource(
        when (bitPerfectMode) {
            BitPerfectMode.OFF -> R.string.off
            BitPerfectMode.USB_ANDROID -> R.string.bit_perfect_mode_usb_android
            BitPerfectMode.DAP_EXCLUSIVE -> R.string.bit_perfect_mode_dap_exclusive
            BitPerfectMode.USB_DIRECT -> R.string.bit_perfect_mode_usb_direct
        },
    )
    val bitPerfectModeDescription = stringResource(
        when {
            bitPerfectMode == BitPerfectMode.USB_ANDROID && Build.VERSION.SDK_INT < 34 -> R.string.bit_perfect_requires_android_14
            bitPerfectMode == BitPerfectMode.DAP_EXCLUSIVE && Build.VERSION.SDK_INT < 27 -> R.string.bit_perfect_requires_android_8_1
            bitPerfectMode == BitPerfectMode.OFF -> R.string.bit_perfect_mode_off_subtitle
            bitPerfectMode == BitPerfectMode.USB_ANDROID -> R.string.bit_perfect_mode_usb_android_subtitle
            bitPerfectMode == BitPerfectMode.DAP_EXCLUSIVE -> R.string.bit_perfect_mode_dap_exclusive_subtitle
            else -> R.string.bit_perfect_mode_usb_direct_subtitle
        },
    )
    val bitPerfectModeStatus = if (bitPerfectStatus.active) {
        stringResource(
            R.string.bit_perfect_status_active,
            bitPerfectStatus.deviceName.orEmpty(),
            bitPerfectStatus.sampleRateHz / 1000f,
            bitPerfectStatus.outputBits,
        )
    } else bitPerfectModeDescription
    val audioFocusLevel by AppSettings.audioFocusLevel.collectAsStateWithLifecycle()
    val replayGenres by AppSettings.replayGenres.collectAsStateWithLifecycle()
    val stopOnTaskRemoved by AppSettings.stopOnTaskRemoved.collectAsStateWithLifecycle()
    val hideVolumeBar by AppSettings.hideVolumeBar.collectAsStateWithLifecycle()
    val expandFullScreenArtworkWhenVolumeBarHidden by
        AppSettings.expandFullScreenArtworkWhenVolumeBarHidden.collectAsStateWithLifecycle()
    val hideRadioPlaybackBar by AppSettings.hideRadioPlaybackBar.collectAsStateWithLifecycle()
    val playerSeekBarThicknessDp by AppSettings.playerSeekBarThicknessDp.collectAsStateWithLifecycle()
    val playerVolumeBarThicknessDp by AppSettings.playerVolumeBarThicknessDp.collectAsStateWithLifecycle()
    val swipeToPlayNext by AppSettings.swipeToPlayNext.collectAsStateWithLifecycle()
    val dontRepeatSuggestions by AppSettings.dontRepeatSuggestions.collectAsStateWithLifecycle()
    val filterNonMusicAudio by AppSettings.filterNonMusicAudio.collectAsStateWithLifecycle()
    val localMusicMinimumDurationSeconds by AppSettings.localMusicMinimumDurationSeconds.collectAsStateWithLifecycle()
    val keepWavWhenFilteringNonMusicAudio by AppSettings.keepWavWhenFilteringNonMusicAudio.collectAsStateWithLifecycle()
    val autoFitLibraryPlaylistNames by AppSettings.autoFitLibraryPlaylistNames.collectAsStateWithLifecycle()
    val playlistDetailUseCustomLogo by AppSettings.playlistDetailUseCustomLogo.collectAsStateWithLifecycle()
    val autoEnlargePlaylistDetailLogo by AppSettings.autoEnlargePlaylistDetailLogo.collectAsStateWithLifecycle()
    val playlistDetailTitleNoWrap by AppSettings.playlistDetailTitleNoWrap.collectAsStateWithLifecycle()
    val showPlaylistSongArtwork by AppSettings.showPlaylistSongArtwork.collectAsStateWithLifecycle()
    val hidePlaylistPlayButtonLabel by AppSettings.hidePlaylistPlayButtonLabel.collectAsStateWithLifecycle()
    val hideLibraryNewPlaylistTapLabel by AppSettings.hideLibraryNewPlaylistTapLabel.collectAsStateWithLifecycle()
    val hideAutoPlayQueueDescription by AppSettings.hideAutoPlayQueueDescription.collectAsStateWithLifecycle()
    val hideAutoPlayQueueSection by AppSettings.hideAutoPlayQueueSection.collectAsStateWithLifecycle()
    val playlistDetailLiquidGlassButtons by AppSettings.playlistDetailLiquidGlassButtons.collectAsStateWithLifecycle()
    val playlistDetailPlayButtonScale by AppSettings.playlistDetailPlayButtonScale.collectAsStateWithLifecycle()
    val playlistArtworkVibrancy by AppSettings.playlistArtworkVibrancy.collectAsStateWithLifecycle()
    val showCollectionSongArtwork by AppSettings.showCollectionSongArtwork.collectAsStateWithLifecycle()
    val hideLocalQuickSearch by AppSettings.hideLocalQuickSearch.collectAsStateWithLifecycle()
    val localSearchCollectionSongArtwork by AppSettings.localSearchCollectionSongArtwork.collectAsStateWithLifecycle()
    val localSearchFullScreenArtwork by AppSettings.localSearchFullScreenArtwork.collectAsStateWithLifecycle()
    val showPlayHistorySongArtwork by AppSettings.showPlayHistorySongArtwork.collectAsStateWithLifecycle()
    val songsShuffleFloatingButton by AppSettings.songsShuffleFloatingButton.collectAsStateWithLifecycle()
    val keepCollectionArtworkAspectRatio by AppSettings.keepCollectionArtworkAspectRatio.collectAsStateWithLifecycle()
    val localizeLibraryCollectionCount by AppSettings.localizeLibraryCollectionCount.collectAsStateWithLifecycle()
    val localizeLibraryAllLabel by AppSettings.localizeLibraryAllLabel.collectAsStateWithLifecycle()
    val highPerformanceMode by AppSettings.highPerformanceMode.collectAsStateWithLifecycle()
    val performanceRefreshRate by AppSettings.performanceRefreshRate.collectAsStateWithLifecycle()
    val currentDisplay = LocalView.current.display
    val supportedRefreshRates = remember(currentDisplay) {
        currentDisplay.supportedPerformanceRefreshRates()
    }
    val selectedPerformanceRefreshRate = remember(currentDisplay, performanceRefreshRate) {
        currentDisplay.resolvePerformanceRefreshRate(performanceRefreshRate)
    }
    var settingsSearchQuery by rememberSaveable { mutableStateOf("") }
    var selectedSettingsCategory by rememberSaveable { mutableStateOf<String?>(null) }
    var showProxyEditor by rememberSaveable { mutableStateOf(false) }
    var showSecureDnsSettings by rememberSaveable { mutableStateOf(false) }
    var showAudioFidelityDetails by rememberSaveable { mutableStateOf(false) }
    var showArtistSignatureEditor by rememberSaveable { mutableStateOf(false) }
    var showSpotifyCanvasEditor by rememberSaveable { mutableStateOf(false) }
    var showLauncherIconPicker by rememberSaveable { mutableStateOf(false) }
    val showThemePicker = rememberSaveable { mutableStateOf(false) }
    var showMediaControlActionPicker by rememberSaveable { mutableStateOf(false) }
    var showPlayerArtworkModePicker by rememberSaveable { mutableStateOf(false) }
    var showArtworkTapActionPicker by rememberSaveable { mutableStateOf(false) }
    var showRetroPlayerBackgroundPicker by rememberSaveable { mutableStateOf(false) }
    var playerInkDialogGroupKey by rememberSaveable { mutableStateOf<String?>(null) }
    var playerInkAutomaticSelected by rememberSaveable { mutableStateOf(true) }
    var playerInkHexDraft by rememberSaveable { mutableStateOf("#FFFFFF") }
    var showPerformanceWarning by remember { mutableStateOf(false) }
    var showEqualizerSheet by remember { mutableStateOf(false) }
    var showScheduledPlaylistDialog by rememberSaveable { mutableStateOf(false) }
    var showAutomixPerformanceSheet by rememberSaveable { mutableStateOf(false) }
    var showCdRippingSheet by rememberSaveable { mutableStateOf(false) }
    var showHeadphoneBurnInDialog by rememberSaveable { mutableStateOf(false) }
    fun openPlayerInkPicker(group: PlayerInkGroup) {
        val saved = playerInkColors[group] ?: PLAYER_INK_DEFAULT_COLOR
        playerInkAutomaticSelected = saved == PLAYER_INK_AUTOMATIC
        playerInkHexDraft = if (saved == PLAYER_INK_AUTOMATIC) PLAYER_INK_DEFAULT_COLOR else saved
        playerInkDialogGroupKey = group.name
    }
    val themeImagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { selected ->
        if (selected == null) return@rememberLauncherForActivityResult
        val retained = runCatching {
            context.contentResolver.takePersistableUriPermission(
                selected,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }.isSuccess
        if (retained) {
            customThemeImageUri
                ?.takeIf { it != selected.toString() }
                ?.let { old ->
                    runCatching {
                        context.contentResolver.releasePersistableUriPermission(
                            Uri.parse(old),
                            Intent.FLAG_GRANT_READ_URI_PERMISSION,
                        )
                    }
                }
            AppSettings.setCustomThemeImageUri(selected.toString())
            AppSettings.setThemeMode(ThemeMode.CUSTOM_IMAGE)
        } else {
            Toast.makeText(context, R.string.theme_image_permission_failed, Toast.LENGTH_LONG).show()
        }
    }
    val downloadDestinationFolderPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { selected ->
        if (selected == null) return@rememberLauncherForActivityResult
        val retained = runCatching {
            context.contentResolver.takePersistableUriPermission(
                selected,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
        }.isSuccess
        if (!retained) {
            Toast.makeText(context, R.string.download_destination_folder_permission_failed, Toast.LENGTH_LONG).show()
            return@rememberLauncherForActivityResult
        }
        AppSettings.downloadDestinationTreeUri.value
            ?.takeIf { it != selected.toString() }
            ?.let { old ->
                runCatching {
                    context.contentResolver.releasePersistableUriPermission(
                        Uri.parse(old),
                        Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                    )
                }
            }
        AppSettings.setDownloadDestinationTreeUri(selected.toString())
    }
    val chooseThemeImage: () -> Unit = { themeImagePicker.launch(arrayOf("image/*")) }
    val customFontPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { selected ->
        if (selected == null) return@rememberLauncherForActivityResult
        com.music.bitchord.ui.theme.CustomFont.import(context, selected)
            .onSuccess { name ->
                Toast.makeText(context, context.getString(R.string.font_applied, name), Toast.LENGTH_SHORT).show()
            }
            .onFailure { error ->
                Toast.makeText(context, context.getString(R.string.font_load_error, error.message.orEmpty()), Toast.LENGTH_LONG).show()
            }
    }
    val chooseCustomFont: () -> Unit = {
        customFontPicker.launch(arrayOf("font/ttf", "font/otf", "font/sfnt", "application/x-font-ttf", "application/octet-stream", "*/*"))
    }
    val settingsSearchExtras = object {
        // Keep these state-heavy entries in the extras object. The main
        // settings-search builder captures many Compose states; moving a few
        // entries here keeps its generated DEX constructor below the
        // invoke-range 255-word limit on ART.
        val outputPrecision = SettingsSearchEntry(
            title = context.getString(R.string.output_precision),
            subtitle = "${outputStatus.sink} · ${outputStatus.deviceName} · ${AudioOutputStatus.encodingLabel(outputStatus)}",
            keywords = listOf("PCM", "output format", "bit depth", "sample format", "audio output", "出力形式", "ビット深度", "PCM出力"),
            valueLabel = outputPcmMode.label,
            activate = {
                val modes = OutputPcmMode.entries
                AppSettings.setOutputPcmMode(modes[(modes.indexOf(outputPcmMode) + 1) % modes.size])
            },
        )
        val audioFidelity = SettingsSearchEntry(
            title = context.getString(R.string.audio_fidelity),
            subtitle = context.getString(R.string.audio_fidelity_subtitle),
            keywords = listOf("audio fidelity", "bit perfect", "output path", "sample rate", "audio quality", "オーディオ忠実度", "ビットパーフェクト", "出力経路", "サンプルレート", "音質"),
            activate = { showAudioFidelityDetails = true },
        )
        val secureDns = SettingsSearchEntry(
            title = context.getString(R.string.secure_dns),
            subtitle = context.getString(R.string.secure_dns_footer),
            keywords = listOf("secure dns", "dns over https", "doh", "cloudflare", "google dns", "quad9", "adguard", "セキュアDNS", "DNS over HTTPS", "暗号化DNS"),
            valueLabel = when (secureDnsMode) {
                SecureDnsMode.OFF -> context.getString(R.string.secure_dns_off_label)
                SecureDnsMode.CLOUDFLARE -> context.getString(R.string.secure_dns_cloudflare)
                SecureDnsMode.GOOGLE -> context.getString(R.string.secure_dns_google)
                SecureDnsMode.QUAD9 -> context.getString(R.string.secure_dns_quad9)
                SecureDnsMode.ADGUARD -> context.getString(R.string.secure_dns_adguard)
                SecureDnsMode.CUSTOM -> secureDnsCustomUrl.removePrefix("https://")
                    .ifBlank { context.getString(R.string.secure_dns_custom) }
            },
            activate = { showSecureDnsSettings = true },
        )
        val hideQueueManagerTitle = hideQueueManagerTitleSearchEntry(hideQueueManagerTitle)
        val playerDetailsMenuGlass = playerDetailsMenuGlassSearchEntry()
        val hideStatusBarInLibraryPlaylists = hideStatusBarInLibraryPlaylistsSearchEntry(hideStatusBarInLibraryPlaylists)
        val instantStatusBarOnPlayerClose = instantStatusBarOnPlayerCloseSearchEntry(instantStatusBarOnPlayerClose)
        val hideRadioTopLabels = hideRadioTopLabelsSearchEntry(hideRadioTopLabels)
        val seekButtonsInsideTrackControls = seekButtonsInsideTrackControlsSearchEntry(seekButtonsInsideTrackControls)
        val compactLyricsSearchSources = compactLyricsSearchSourcesSearchEntry(compactLyricsSearchSources)
        val appleMusicLyricsButtonStyle = appleMusicLyricsButtonStyleSearchEntry(appleMusicLyricsButtonStyle)
        val appleMusicChromecastButtonStyle = appleMusicChromecastButtonStyleSearchEntry(appleMusicChromecastButtonStyle)
        val appleMusicOutputDeviceButtonStyle = appleMusicOutputDeviceButtonStyleSearchEntry(appleMusicOutputDeviceButtonStyle)
        val appleMusicQueueButtonStyle = appleMusicQueueButtonStyleSearchEntry(appleMusicQueueButtonStyle)
        val appleMusicStyleMenus = appleMusicStyleMenusSearchEntry(appleMusicStyleMenus)
        val bitPerfectPlayback = bitPerfectPlaybackSearchEntry(bitPerfectMode != BitPerfectMode.OFF) { showBitPerfectModeDialog = true }
        val lyricsEditorArtworkColor = lyricsEditorArtworkColorSearchEntry()
        val autoShowLyrics = autoShowLyricsSearchEntry(autoShowLyricsOnPlayback)
        val playerArtworkModes = PlayerArtworkMode.entries.map { playerArtworkModeSearchEntry(it, playerArtworkMode) }.toTypedArray()
        val fullBleedArtworkBottomBlur = fullBleedArtworkBottomBlurSearchEntry(
            fullBleedArtworkBottomBlurStrengthDp,
            enabled = !bitChordStylePlayerBlur,
        )
        val rootTabLargeHeader = rootTabLargeHeaderSearchEntry()
        val rootTabLabelsEnglish = rootTabLabelsEnglishSearchEntry()
        val homeTabTitleMode = homeTabTitleModeSearchEntry(homeTabTitleMode) { showHomeTabTitleModeDialog = true }
        val hideSettingsIconOnScroll = hideSettingsIconOnScrollSearchEntry(hideSettingsIconOnScroll)
        val miniPlayerSwipeDownDismiss = miniPlayerSwipeDownDismissSearchEntry()
        val playerQueueRainbowBackdrop = playerQueueRainbowBackdropSearchEntry(playerQueueRainbowBackdrop)
        val playerControlLayout = playerControlLayoutSearchEntries(
            sideControlScale = playerSideControlScale,
            outerActionControlScale = playerOuterActionControlScale,
            playPauseCornerRadiusPercent = playerPlayPauseCornerRadiusPercent,
            transportSpacingDp = playerTransportButtonSpacingDp,
            actionSpacingDp = playerActionButtonSpacingDp,
        ).toTypedArray()
        val hideCollectionPlayLabel = hideCollectionPlayLabelSearchEntry(hidePlaylistPlayButtonLabel)
        val hideLibraryNewPlaylistTapLabel = hideLibraryNewPlaylistTapLabelSearchEntry(hideLibraryNewPlaylistTapLabel)
        val frostedLibraryNewPlaylistMenu = frostedLibraryNewPlaylistMenuSearchEntry()
        val frostedLibraryOverflowMenu = frostedLibraryOverflowMenuSearchEntry()
        val addToPlaylistMenuArtworkColor = addToPlaylistMenuArtworkColorSearchEntry()
        val showSongRecognitionIcon = showSongRecognitionIconSearchEntry()
        val localizeLibraryAllLabel = localizeLibraryAllLabelSearchEntry(localizeLibraryAllLabel)
        val liquidGlassApple = liquidGlassAppleSearchEntry(liquidGlassApple, liquidGlassSupported)
        val playerDetailsMenu = playerDetailsMenuSearchEntries(playerDetailsActionOrder, hiddenPlayerDetailsActions)
        val musicFolderRoot = musicFolderRootSearchEntry(localMusicFolderRoots, allFilesAccessGranted) {
            musicFolderRootPicker.launch(null)
        }
        val whiteCollectionPlayButton = whiteCollectionPlayButtonSearchEntry(whiteCollectionPlayButton)
        val queueHeaderControl = queueHeaderControlSearchEntries()
        val hideExplicitBadge = hideExplicitBadgeSearchEntry()
        val sponsorBlock = sponsorBlockSearchEntries()
        val lockScreenPlayerEntries = lockScreenPlayerSearchEntries()
        val downmixAndPauseEntries = downmixAndPauseSearchEntries()
        val queueManagerAppearanceEntries = queueManagerAppearanceSearchEntries()
        val searchArtistArtworkEntries = searchArtistArtworkSearchEntries()
        val dedicatedFontEntries = dedicatedFontSettingsSearchEntries()
        val playerVolumeBarVerticalOffsetEntries = playerVolumeBarVerticalOffsetSearchEntries()
        val expandArtworkWhenVolumeBarHidden = expandArtworkWhenVolumeBarHiddenSearchEntry()
        val playlistDisplayEntries = playlistDisplaySearchEntries(
            liquidGlassButtons = playlistDetailLiquidGlassButtons,
            playButtonScale = playlistDetailPlayButtonScale,
            hideAutoPlayDescription = hideAutoPlayQueueDescription,
            artworkVibrancy = playlistArtworkVibrancy,
            hideAutoPlayQueueSection = hideAutoPlayQueueSection,
        )
        val songsShuffleFloatingButton = songsShuffleFloatingButtonSearchEntry(songsShuffleFloatingButton)
        val playerBackdropColorEntries = playerBackdropColorSearchEntries(
            miniPlayerEnabled = miniPlayerPlayerBackgroundColor,
            navigationBarEnabled = navigationBarPlayerBackgroundColor,
        )
        val musicLibraryTopBarEntries = musicLibraryTopBarSettingsSearchEntries(
            pinned = pinMusicLibraryTopBar,
            hiddenUntilTop = keepMusicLibraryTopBarHiddenUntilTop,
            stopLibraryAtScrollBounds = stopLibraryAtScrollBounds,
        )
        val crossfadeEntries = crossfadeSettingsSearchEntries(
            durationMs = crossfadeDurationMs,
            sliderIndex = crossfadeSliderIndex,
            maximumIndex = crossfadeOptions.lastIndex,
            smartFade = smartFade,
            audioOffloadEnabled = audioOffloadEnabled,
            darPcmUpsamplingEnabled = darPcmUpsamplingEnabled,
            pioneerMsrEnabled = pioneerMsrEnabled && pioneerMsrAvailable,
            dseeHxEnabled = dseeHxEnabled,
        )
        val pioneerMsr = pioneerMsrSearchEntry(pioneerMsrEnabled, pioneerMsrDeviceSupported, pioneerMsrLibraryAvailable)
        val dseeHx = dseeHxSearchEntry(dseeHxEnabled)
        val widgetOpacityEntry = widgetOpacitySearchEntry(widgetOpacity)
        val widgetBackgroundOpacityEntry = widgetBackgroundOpacitySearchEntry(widgetBackgroundOpacity)
        val navigationTabEntries = navigationTabSettingsSearchEntries(
            mainTabOrder = mainTabOrder,
            visibleMainTabs = visibleMainTabs,
            localTabs = localTabs,
            localTabOrder = localTabOrder,
        )
        val libraryCategoryEntries = libraryCategorySettingsSearchEntries(
            visibleCategories = libraryCategories,
            showPlayHistorySongArtwork = showPlayHistorySongArtwork,
            categoryOrder = libraryCategoryOrder,
        )
        val supplementalEntries = supplementalSettingsSearchEntries(
            hierarchicalNavigation = settingsHierarchicalNavigation,
            bitChordCategoryStyle = settingsBitChordCategoryStyle,
            autoFetchYoutubeLyrics = autoFetchLyricsOnYoutubePlayback,
            lyricsWebSearchQuery = lyricsWebSearchQuery,
            removeNeteaseCredits = removeNeteaseLyricCredits,
            keepJapaneseNeteaseLines = keepJapaneseNeteaseLyricLines,
            removeNeteaseBraceCredits = removeNeteaseLeadingBraceCredits,
            convertNeteaseToJapaneseKanji = convertNeteaseToJapaneseKanji,
            removeQqMusicMetadata = removeQqMusicLyricMetadata,
            removeQqMusicTimestampArtifacts = removeQqMusicTimestampArtifacts,
            convertFollowLyricsToJapaneseKanji = convertFollowLyricsToJapaneseKanji,
            convertFollowLyricsSimplifiedToJapaneseKanji = convertFollowLyricsSimplifiedToJapaneseKanji,
            removeFollowLyricsCreditRows = removeFollowLyricsCreditRows,
            convertKugouToJapaneseKanji = convertKugouToJapaneseKanji,
            removeKugouLyricMetadata = removeKugouLyricMetadata,
            lyricsDebugLogs = showLyricsLogs,
            bitPerfectMode = bitPerfectMode,
            convertForLimitedDac = convertForLimitedDac,
            usbAllowFixedVolume = usbAllowFixedVolume,
            retroPlayerBackgroundLabel = stringResource(
                if (retroPlayerBackground == RetroPlayerBackground.BLACK) R.string.retro_player_background_black
                else R.string.retro_player_background_artwork,
            ),
            onEditLyricsSearchQuery = { showLyricsWebSearchQueryDialog = true },
            onOpenEqualizer = { showEqualizerSheet = true },
            onOpenRetroPlayerBackground = { showRetroPlayerBackgroundPicker = true },
            onConfirmUsbFixedVolume = { showFixedVolumeConfirmation = true },
        )
        val additionalArtworkEntries = additionalArtworkSettingsSearchEntries(
            playerPopupsUseArtworkColor = playerPopupsUseArtworkColor,
            playerMenusUsePlayerBackgroundColor = playerMenusUsePlayerBackgroundColor,
            playlistPlaybackSettingsUseArtworkColor = playlistPlaybackSettingsUseArtworkColor,
            hidePlayerPopupHandles = hidePlayerPopupHandles,
            hideUnknownMiniPlayerArtist = hideUnknownMiniPlayerArtist,
            queueHeadingMusicNoteIcon = queueHeadingMusicNoteIcon,
            queueHeadingItalicPlayQueue = queueHeadingItalicPlayQueue,
            smartPlaylistsEnabled = smartPlaylistsEnabled,
            artistDeezerArtworkEnabled = artistDeezerArtworkEnabled,
            playerArtistPageModeLabel = playerArtistPageModeLabel,
            showLocalArtistSections = showLocalArtistSections,
            showArtistRecommendations = showArtistRecommendations,
            showArtistOverview = showArtistOverview,
            centerArtistDetailName = centerArtistDetailName,
            artistDetailMostPlayedLabelAsTracks = artistDetailMostPlayedLabelAsTracks,
            artistDetailActionsLiquidGlass = artistDetailActionsLiquidGlass,
            hideArtistAudienceStats = hideArtistAudienceStats,
            onChoosePlayerArtistPageMode = { showPlayerArtistPageModeDialog = true },
            folderArtworkFallbackLabel = stringResource(
                when (folderArtworkFallbackMode) {
                    FolderArtworkFallbackMode.DISABLED -> R.string.folder_artwork_fallback_disabled
                    FolderArtworkFallbackMode.ALWAYS -> R.string.folder_artwork_fallback_always
                    FolderArtworkFallbackMode.SINGLE_ALBUM -> R.string.folder_artwork_fallback_single_album
                },
            ),
            onChooseFolderArtworkFallback = { showFolderArtworkFallbackModeDialog = true },
            context = context,
        )
        val collectionActionEntries = collectionActionSettingsSearchEntries()
        val playerInkEntries = PlayerInkGroup.entries.map { group ->
            playerInkSearchEntry(group, playerInkColors[group] ?: PLAYER_INK_DEFAULT_COLOR) { openPlayerInkPicker(group) }
        }
        val automixPerformanceLabel = automixPerformance.localizedLabel()
        val transportLeftActionLabel = transportLeftAction.localizedLabel()
        val transportRightActionLabel = transportRightAction.localizedLabel()
        val bluetoothButtonActionLabel = bluetoothButtonAction.localizedLabel()
        val pillMotionStyleLabel = pillMotionStyle.localizedLabel()
        val mediaControlSecondaryActionLabel = mediaControlSecondaryAction.localizedLabel()
        val themeLabel = theme.localizedLabel()
        val nowPlayingSkinEntry = nowPlayingSkinSearchEntry(nowPlayingSkin, nowPlayingSkinLabel)
    }

    val settingsSearchBuilderPartOne = object {
    fun buildPlayerSurfaceSearchEntriesPart1(): List<SettingsSearchEntry> = listOf(
        SettingsSearchEntry(context.getString(R.string.hide_lyrics_status_text), context.getString(R.string.hide_lyrics_status_text_subtitle), listOf("lyrics", "歌詞", "状態", "status"), hideLyricsStatusText) { AppSettings.setHideLyricsStatusText(!hideLyricsStatusText) },
        SettingsSearchEntry(context.getString(R.string.show_lyrics_close_button), context.getString(R.string.show_lyrics_close_button_subtitle), listOf("lyrics", "歌詞", "close", "閉じる", "×"), showLyricsCloseButton) { AppSettings.setShowLyricsCloseButton(!showLyricsCloseButton) },
        SettingsSearchEntry(context.getString(R.string.prefer_embedded_local_lyrics), context.getString(R.string.prefer_embedded_local_lyrics_subtitle), listOf("lyrics", "歌詞", "embedded", "埋め込み", "downloaded", "優先順位", "lrc"), preferEmbeddedLocalLyrics) { AppSettings.setPreferEmbeddedLocalLyrics(!preferEmbeddedLocalLyrics) },
        SettingsSearchEntry(context.getString(R.string.hide_lyrics_saved_message), context.getString(R.string.hide_lyrics_saved_message_subtitle), listOf("lyrics", "歌詞", "保存済み", "downloaded"), hideLyricsSavedMessage) { AppSettings.setHideLyricsSavedMessage(!hideLyricsSavedMessage) },
        SettingsSearchEntry(context.getString(R.string.hide_lyrics_unavailable_label), context.getString(R.string.hide_lyrics_unavailable_label_subtitle), listOf("lyrics", "歌詞", "ありません", "unavailable"), hideLyricsUnavailableLabel) { AppSettings.setHideLyricsUnavailableLabel(!hideLyricsUnavailableLabel) },
        SettingsSearchEntry(context.getString(R.string.hide_lyrics_gap_note), context.getString(R.string.hide_lyrics_gap_note_subtitle), listOf("lyrics", "歌詞", "音符", "gap", "instrumental"), hideLyricsGapNote) { AppSettings.setHideLyricsGapNote(!hideLyricsGapNote) },
        SettingsSearchEntry(context.getString(R.string.lyrics_show_previous), context.getString(R.string.lyrics_transport_visibility_subtitle), listOf("lyrics", "歌詞", "previous", "前の曲"), showLyricsPreviousControl) { AppSettings.setShowLyricsPreviousControl(!showLyricsPreviousControl) },
        SettingsSearchEntry(context.getString(R.string.lyrics_show_play_pause), context.getString(R.string.lyrics_transport_visibility_subtitle), listOf("lyrics", "歌詞", "play", "pause", "再生", "一時停止"), showLyricsPlayPauseControl) { AppSettings.setShowLyricsPlayPauseControl(!showLyricsPlayPauseControl) },
        SettingsSearchEntry(context.getString(R.string.lyrics_show_next), context.getString(R.string.lyrics_transport_visibility_subtitle), listOf("lyrics", "歌詞", "next", "次の曲"), showLyricsNextControl) { AppSettings.setShowLyricsNextControl(!showLyricsNextControl) },
        SettingsSearchEntry(context.getString(R.string.lyrics_transport_controls_centered), context.getString(R.string.lyrics_transport_controls_centered_subtitle), listOf("lyrics", "歌詞", "center", "中央揃え", "ボタン"), lyricsTransportControlsCentered) { AppSettings.setLyricsTransportControlsCentered(!lyricsTransportControlsCentered) },
        SettingsSearchEntry(
            title = context.getString(R.string.lyrics_transport_control_size),
            subtitle = context.getString(R.string.lyrics_transport_control_size_subtitle),
            keywords = listOf("lyrics", "歌詞", "button", "ボタン", "size", "サイズ", "transport"),
            valueLabel = context.getString(R.string.lyrics_transport_control_size_value, lyricsTransportControlSize.roundToInt()),
            sliderValue = lyricsTransportControlSize,
            sliderValueRange = 14f..64f,
            sliderSteps = 49,
            onSliderValueChange = AppSettings::setLyricsTransportControlSize,
            activate = {},
        ),
        SettingsSearchEntry(context.getString(R.string.hide_lossless_label), context.getString(R.string.hide_lossless_label_subtitle), listOf("lossless", "quality", "ロスレス", "高音質"), hideLosslessLabel) { AppSettings.setHideLosslessLabel(!hideLosslessLabel) },
        SettingsSearchEntry(
            context.getString(R.string.redesigned_saved_queue_manager),
            context.getString(R.string.redesigned_saved_queue_manager_subtitle),
            listOf("queue", "saved queues", "manager", "再生キュー", "保存済みキュー", "管理画面"),
            redesignedSavedQueueManager,
        ) { AppSettings.setRedesignedSavedQueueManager(!redesignedSavedQueueManager) },
        SettingsSearchEntry(
            context.getString(R.string.hide_saved_queue_heading),
            context.getString(R.string.hide_saved_queue_heading_subtitle),
            listOf("queue", "save queue", "heading", "再生キュー", "現在のキュー", "見出し"),
            hideSavedQueueHeading,
        ) { AppSettings.setHideSavedQueueHeading(!hideSavedQueueHeading) },
        SettingsSearchEntry(
            context.getString(R.string.hide_saved_queues_heading),
            context.getString(R.string.hide_saved_queues_heading_subtitle),
            listOf("queue", "saved queues", "heading", "再生キュー", "保存済み再生キュー", "見出し"),
            hideSavedQueuesHeading,
        ) { AppSettings.setHideSavedQueuesHeading(!hideSavedQueuesHeading) },
        settingsSearchExtras.hideQueueManagerTitle,
        SettingsSearchEntry(
            context.getString(R.string.frosted_player_details),
            context.getString(R.string.frosted_player_details_subtitle),
            listOf("player", "details", "glass", "frosted", "プレーヤー", "詳細", "すりガラス"),
            frostedPlayerDetails,
        ) { AppSettings.setFrostedPlayerDetails(!frostedPlayerDetails) },
        settingsSearchExtras.playerDetailsMenuGlass,
        SettingsSearchEntry(
            context.getString(R.string.details_sheet_artwork_backdrop),
            context.getString(R.string.details_sheet_artwork_backdrop_subtitle),
            listOf("metadata", "file information", "details", "artwork", "メタデータ", "ファイル情報", "詳細", "アートワーク"),
            detailsSheetArtworkBackdrop,
        ) { AppSettings.setDetailsSheetArtworkBackdrop(!detailsSheetArtworkBackdrop) },
        SettingsSearchEntry(
            context.getString(R.string.tag_editor_artwork_color),
            context.getString(R.string.tag_editor_artwork_color_subtitle),
            listOf("tag editor", "metadata", "player design", "player background", "artwork", "color", "タグ編集", "タグ", "プレイヤー", "プレイヤー背景", "アートワーク", "色"),
            tagEditorUsesPlayerDesign,
        ) { AppSettings.setTagEditorUsesPlayerDesign(!tagEditorUsesPlayerDesign) },
        SettingsSearchEntry(
            context.getString(R.string.show_embedded_comment),
            context.getString(R.string.show_embedded_comment_subtitle),
            listOf("comment", "embedded tag", "metadata", "コメント", "埋め込み", "タグ", "詳細"),
            showEmbeddedComment,
        ) { AppSettings.setShowEmbeddedComment(!showEmbeddedComment) },
        SettingsSearchEntry(
            context.getString(R.string.queue_manage_equals_icon),
            context.getString(R.string.queue_manage_equals_icon_subtitle),
            listOf("queue", "manage", "equals", "icon", "再生キュー", "管理", "イコール", "アイコン"),
            queueManagerEqualsIcon,
        ) { AppSettings.setQueueManagerEqualsIcon(!queueManagerEqualsIcon) },
        SettingsSearchEntry(
            context.getString(R.string.hide_queue_label),
            context.getString(R.string.hide_queue_label_subtitle),
            listOf("queue", "label", "hide", "再生キュー", "ラベル", "非表示"),
            hideQueueLabel,
        ) { AppSettings.setHideQueueLabel(!hideQueueLabel) },
        SettingsSearchEntry(
            context.getString(R.string.queue_clear_trash_icon),
            context.getString(R.string.queue_clear_trash_icon_subtitle),
            listOf("queue", "clear", "trash", "delete", "再生キュー", "消去", "ゴミ箱", "アイコン"),
            queueClearTrashIcon,
        ) { AppSettings.setQueueClearTrashIcon(!queueClearTrashIcon) },
        SettingsSearchEntry(
            context.getString(R.string.hide_playback_tuning_title),
            context.getString(R.string.hide_playback_tuning_title_subtitle),
            listOf("speed", "pitch", "playback", "title", "再生速度", "ピッチ", "ラベル", "非表示"),
            hidePlaybackTuningTitle,
        ) { AppSettings.setHidePlaybackTuningTitle(!hidePlaybackTuningTitle) },
        SettingsSearchEntry(
            context.getString(R.string.playback_tuning_thin_sliders),
            context.getString(R.string.playback_tuning_thin_sliders_subtitle),
            listOf("playback", "speed", "pitch", "slider", "再生速度", "ピッチ", "バー", "スライダー"),
            playbackTuningThinSliders,
        ) { AppSettings.setPlaybackTuningThinSliders(!playbackTuningThinSliders) },
        )

    fun buildPlayerSurfaceSearchEntries(): List<SettingsSearchEntry> =
        buildPlayerSurfaceSearchEntriesPart1()

    fun buildSettingsSearchEntriesPart1(): List<SettingsSearchEntry> = listOf(
        SettingsSearchEntry(
            title = context.getString(R.string.app_icon),
            subtitle = context.getString(R.string.app_icon_subtitle),
            keywords = listOf("app icon", "launcher", "pink", "black", "green", "アプリアイコン", "ホーム画面", "ピンク", "黒", "緑"),
            valueLabel = context.getString(when (launcherIcon) {
                LauncherIcon.PINK -> R.string.app_icon_pink
                LauncherIcon.BLACK -> R.string.app_icon_black
                LauncherIcon.GREEN -> R.string.app_icon_green
            }),
            activate = { showLauncherIconPicker = true },
        ),
        SettingsSearchEntry(
            context.getString(R.string.popup_external_audio_player),
            context.getString(R.string.popup_external_audio_player_subtitle),
            listOf("popup", "floating", "overlay", "external audio", "ポップアップ", "小窓", "重ねて表示"),
            popupExternalAudioPlayer,
        ) { setPopupExternalAudioPlayerWithPermission(!popupExternalAudioPlayer) },
        SettingsSearchEntry(context.getString(R.string.audio_cutter_enabled), context.getString(R.string.audio_cutter_enabled_subtitle), listOf("audio cutter", "cut", "edit", "オーディオカッター", "曲編集"), audioCutterEnabled) { AppSettings.setAudioCutterEnabled(!audioCutterEnabled) },
        SettingsSearchEntry(
            title = context.getString(R.string.cd_ripping_settings),
            subtitle = context.getString(R.string.cd_ripping_settings_subtitle),
            keywords = listOf("CD", "CD-DA", "rip", "ripping", "optical drive", "USB", "CD取り込み", "CDリッピング", "光学ドライブ"),
            activate = { showCdRippingSheet = true },
        ),
        SettingsSearchEntry(
            title = context.getString(R.string.artwork_backdrop_blur),
            subtitle = context.getString(R.string.artwork_backdrop_blur_subtitle),
            keywords = listOf("artwork", "background", "blur", "ぼかし", "背景", "アルバムアート"),
            valueLabel = context.getString(R.string.artwork_backdrop_blur_value, artworkBackdropBlurDp.roundToInt()),
            sliderValue = artworkBackdropBlurDp,
            sliderValueRange = 0f..MAX_PLAYER_ARTWORK_BLUR_DP,
            sliderSteps = 31,
            onSliderValueChange = AppSettings::setArtworkBackdropBlurDp,
            activate = {},
        ),
        SettingsSearchEntry(context.getString(R.string.offline_mode), context.getString(R.string.offline_mode_subtitle), listOf("offline", "オフライン", "通信"), offlineMode) { AppSettings.setOfflineMode(!offlineMode) },
        SettingsSearchEntry(
            title = context.getString(R.string.proxy),
            subtitle = context.getString(R.string.proxy_subtitle),
            keywords = listOf("proxy", "network proxy", "http proxy", "socks5", "プロキシ", "通信経路", "ネットワーク"),
            valueLabel = when {
                !proxyEnabled -> context.getString(R.string.proxy_off)
                proxyHost.isBlank() || proxyPort !in 1..65535 -> context.getString(R.string.proxy_not_configured)
                else -> "${proxyProtocol.name} · $proxyHost:$proxyPort"
            },
            activate = { showProxyEditor = true },
        ),
        SettingsSearchEntry(
            context.getString(R.string.youtube_music_enabled),
            context.getString(R.string.youtube_music_enabled_subtitle),
            listOf("youtube", "youtube music", "ytmusic", "ネット検索", "オンライン音楽", "通信"),
            youtubeMusicEnabled,
        ) { AppSettings.setYoutubeMusicEnabled(!youtubeMusicEnabled) },
        SettingsSearchEntry(
            context.getString(R.string.youtube_music_search_default),
            context.getString(R.string.youtube_music_search_default_subtitle),
            listOf("youtube", "youtube music", "ytmusic", "default search", "search target", "検索先", "検索対象", "初期値"),
            youtubeMusicSearchDefault,
        ) { AppSettings.setYoutubeMusicSearchDefault(!youtubeMusicSearchDefault) },
        SettingsSearchEntry(
            context.getString(R.string.youtube_music_include_videos),
            context.getString(R.string.youtube_music_include_videos_subtitle),
            listOf("youtube", "youtube music", "video", "videos", "動画", "検索結果", "MV"),
            includeYoutubeMusicVideosInSearch,
        ) { AppSettings.setIncludeYoutubeMusicVideosInSearch(!includeYoutubeMusicVideosInSearch) },
        SettingsSearchEntry(context.getString(R.string.keep_screen_on), context.getString(R.string.keep_screen_on_subtitle), listOf("screen", "display", "画面", "常時"), keepScreenOn) { AppSettings.setKeepScreenOn(!keepScreenOn) },
        SettingsSearchEntry(
            context.getString(R.string.keep_screen_on_during_lyrics),
            context.getString(R.string.keep_screen_on_during_lyrics_subtitle),
            listOf("lyrics", "screen", "stay awake", "歌詞", "画面", "消灯"),
            keepScreenOnDuringLyrics,
        ) { AppSettings.setKeepScreenOnDuringLyrics(!keepScreenOnDuringLyrics) },
        SettingsSearchEntry(
            context.getString(R.string.show_track_duration_instead_of_remaining),
            context.getString(R.string.show_track_duration_instead_of_remaining_subtitle),
            listOf("duration", "remaining", "time", "再生時間", "残り時間", "曲の長さ"),
            showTrackDurationInsteadOfRemaining,
        ) { AppSettings.setShowTrackDurationInsteadOfRemaining(!showTrackDurationInsteadOfRemaining) },
        SettingsSearchEntry(context.getString(R.string.show_status_bar), context.getString(R.string.show_status_bar_search_help), listOf("status bar", "library", "ステータスバー", "ライブラリ", "battery", "電池"), showStatusBar) { AppSettings.setShowStatusBar(!showStatusBar) },
        settingsSearchExtras.hideStatusBarInLibraryPlaylists,
        SettingsSearchEntry(context.getString(R.string.show_player_status_bar), context.getString(R.string.show_player_status_bar_subtitle), listOf("status bar", "player", "ステータスバー", "プレイヤー", "battery", "電池"), showPlayerStatusBar) { AppSettings.setShowPlayerStatusBar(!showPlayerStatusBar) },
        SettingsSearchEntry(
            context.getString(R.string.share_now_playing_screenshot),
            context.getString(R.string.share_now_playing_screenshot_subtitle),
            listOf("share", "screenshot", "player screen", "status bar", "navigation bar", "共有", "スクリーンショット", "プレイヤー画面", "ステータスバー", "ナビゲーションバー"),
            shareNowPlayingScreenshot,
        ) { AppSettings.setShareNowPlayingScreenshot(!shareNowPlayingScreenshot) },
        settingsSearchExtras.instantStatusBarOnPlayerClose,
        settingsSearchExtras.hideRadioTopLabels,
        SettingsSearchEntry(context.getString(R.string.show_navigation_bar), context.getString(R.string.show_navigation_bar_search_help), listOf("navigation bar", "ナビゲーションバー", "戻る", "home"), showNavigationBar) { AppSettings.setShowNavigationBar(!showNavigationBar) },
        SettingsSearchEntry(context.getString(R.string.music_only_device_mode), context.getString(R.string.music_only_device_mode_subtitle), listOf("music only", "screen pinning", "lock screen", "home", "音楽専用", "画面固定", "ロック画面", "ホーム"), musicOnlyDeviceMode) { AppSettings.setMusicOnlyDeviceMode(!musicOnlyDeviceMode) },
        SettingsSearchEntry(context.getString(R.string.hide_player_artist), context.getString(R.string.hide_player_artist_subtitle), listOf("artist", "アーティスト", "player", "title", "曲名", "表示"), !hidePlayerArtist) { AppSettings.setHidePlayerArtist(!hidePlayerArtist) },
        SettingsSearchEntry(context.getString(R.string.player_lyrics_strip), context.getString(R.string.player_lyrics_strip_subtitle), listOf("lyrics", "歌詞", "strip", "player"), showPlayerLyricsStrip) { AppSettings.setShowPlayerLyricsStrip(!showPlayerLyricsStrip) },
        SettingsSearchEntry(context.getString(R.string.hide_player_lyrics_strip_chevron), context.getString(R.string.hide_player_lyrics_strip_chevron_subtitle), listOf("lyrics", "歌詞", "seek bar", "chevron", "arrow", "矢印", "右向き", "シークバー"), hidePlayerLyricsStripChevron) { AppSettings.setHidePlayerLyricsStripChevron(!hidePlayerLyricsStripChevron) },
        SettingsSearchEntry(
            context.getString(R.string.lyrics_replace_artwork_only),
            context.getString(R.string.lyrics_replace_artwork_only_subtitle),
            listOf("lyrics", "歌詞", "artwork", "アルバムアート", "controls", "操作を残す"),
            lyricsReplaceArtworkOnly,
        ) { AppSettings.setLyricsReplaceArtworkOnly(!lyricsReplaceArtworkOnly) },
        SettingsSearchEntry(
            context.getString(R.string.hide_player_header_during_lyrics),
            context.getString(R.string.hide_player_header_during_lyrics_subtitle),
            listOf("lyrics", "歌詞", "header", "title", "artist", "favorite", "more", "上部", "曲名", "アーティスト", "お気に入り", "詳細"),
            hidePlayerHeaderDuringLyrics,
        ) { AppSettings.setHidePlayerHeaderDuringLyrics(!hidePlayerHeaderDuringLyrics) },
        SettingsSearchEntry(context.getString(R.string.skip_silence), context.getString(R.string.skip_silence_subtitle), listOf("silence", "無音", "再生"), skipSilence) { AppSettings.setSkipSilence(!skipSilence) },
        SettingsSearchEntry(
            context.getString(R.string.loudness_normalization),
            context.getString(R.string.loudness_normalization_subtitle),
            listOf("loudness", "normalization", "volume", "音量", "正規化", "ラウドネス"),
            loudnessNormalization,
        ) { AppSettings.setLoudnessNormalization(!loudnessNormalization) },
        SettingsSearchEntry(
            context.getString(R.string.loudness_off_on_speaker),
            context.getString(R.string.loudness_off_on_speaker_subtitle),
            listOf("loudness", "normalization", "speaker", "phone", "音量", "正規化", "スマートフォン", "スピーカー"),
            loudnessOffOnSpeaker,
            enabled = loudnessNormalization,
        ) { if (loudnessNormalization) AppSettings.setLoudnessOffOnSpeaker(!loudnessOffOnSpeaker) },
        SettingsSearchEntry(
            title = context.getString(R.string.automix),
            subtitle = context.getString(if (smartFade) R.string.automix_enabled_subtitle else R.string.automix_disabled_subtitle),
            keywords = listOf("automix", "smart fade", "mix", "オートミックス", "自動ミックス", "クロスフェード"),
            checked = smartFade,
            activate = { AppSettings.setSmartFadeEnabled(!smartFade) },
        ),
        SettingsSearchEntry(
            title = context.getString(R.string.automix_performance),
            subtitle = context.getString(R.string.automix_performance_subtitle),
            keywords = listOf("automix", "performance", "cpu", "battery", "オートミックス", "パフォーマンス", "CPU", "電池"),
            valueLabel = settingsSearchExtras.automixPerformanceLabel,
            activate = { showAutomixPerformanceSheet = true },
        ),
        SettingsSearchEntry(
            title = context.getString(R.string.vocal_separation),
            subtitle = context.getString(R.string.vocal_separation_subtitle),
            keywords = listOf("vocal separation", "stems", "demucs", "open-unmix", "ボーカル分離", "伴奏", "ステム"),
            checked = vocalSeparationEnabled,
            activate = { AppSettings.setVocalSeparationEnabled(!vocalSeparationEnabled) },
        ),
        )

    fun buildSettingsSearchEntriesPart2(): List<SettingsSearchEntry> = listOf(
        SettingsSearchEntry(
            context.getString(R.string.dolby_atmos),
            context.getString(R.string.dolby_atmos_subtitle),
            listOf("dolby", "atmos", "eac3", "ドルビー", "空間オーディオ"),
            dolbyAtmos,
        ) { AppSettings.setDolbyAtmos(!dolbyAtmos) },
        SettingsSearchEntry(
            title = context.getString(R.string.volume_boost),
            subtitle = context.getString(R.string.volume_boost_subtitle),
            keywords = listOf("volume", "boost", "gain", "音量", "ブースト", "増幅"),
            checked = volumeBoostEnabled,
            activate = { AppSettings.setVolumeBoostEnabled(!volumeBoostEnabled) },
        ),
        SettingsSearchEntry(
            title = context.getString(R.string.volume_boost),
            subtitle = context.getString(R.string.volume_boost_subtitle),
            keywords = listOf("volume", "boost", "gain", "dB", "音量", "ブースト", "増幅"),
            valueLabel = context.getString(R.string.volume_boost_value, volumeBoostDb),
            sliderValue = volumeBoostDb,
            sliderValueRange = 0f..12f,
            enabled = volumeBoostEnabled,
            onSliderValueChange = AppSettings::setVolumeBoostDb,
            activate = {},
        ),
        SettingsSearchEntry(
            context.getString(R.string.dirac_audio_eq),
            context.getString(R.string.dirac_audio_eq_subtitle),
            listOf("dirac", "eq", "equalizer", "ディラック", "イコライザー"),
            diracAudioEnabled,
        ) { AppSettings.setDiracAudioEnabled(!diracAudioEnabled) },
        SettingsSearchEntry(
            context.getString(R.string.autoeq_profiles),
            context.getString(R.string.autoeq_profiles_subtitle),
            listOf("autoeq", "headphones", "equalizer", "ヘッドホン", "自動EQ"),
            activate = { showEqualizerSheet = true },
        ),
        SettingsSearchEntry(context.getString(R.string.double_tap_to_seek), context.getString(R.string.double_tap_to_seek_subtitle), listOf("seek", "double tap", "シーク", "ダブルタップ"), doubleTapToSeek) { AppSettings.setDoubleTapToSeek(!doubleTapToSeek) },
        SettingsSearchEntry(context.getString(R.string.player_gestures_enabled), context.getString(R.string.player_gestures_enabled_subtitle), listOf("player", "gesture", "swipe", "down", "up", "プレイヤー", "ジェスチャー", "スワイプ", "上", "下"), playerGesturesEnabled) { AppSettings.setPlayerGesturesEnabled(!playerGesturesEnabled) },
        SettingsSearchEntry(context.getString(R.string.widget_liquid_glass), context.getString(R.string.widget_liquid_glass_subtitle), listOf("widget", "liquid glass", "translucent", "ウィジェット", "すりガラス", "半透明"), widgetLiquidGlass) { AppSettings.setWidgetLiquidGlass(!widgetLiquidGlass) },
        SettingsSearchEntry(
            title = context.getString(R.string.player_swipe_up_action),
            subtitle = context.getString(R.string.player_swipe_up_action_subtitle),
            keywords = listOf("player", "swipe", "lyrics", "queue", "none", "上スワイプ", "歌詞", "キュー", "何もしない"),
            valueLabel = context.getString(when (playerSwipeUpAction) {
                "QUEUE" -> R.string.player_swipe_up_queue
                "NONE" -> R.string.player_swipe_up_none
                else -> R.string.player_swipe_up_lyrics
            }),
            activate = {
                val next = when (AppSettings.playerSwipeUpAction.value) {
                    "LYRICS" -> "QUEUE"
                    "QUEUE" -> "NONE"
                    else -> "LYRICS"
                }
                AppSettings.setPlayerSwipeUpAction(next)
            },
        ),
        SettingsSearchEntry(
            title = context.getString(R.string.seek_interval),
            subtitle = context.getString(R.string.seek_interval_subtitle),
            keywords = listOf("seek", "seconds", "秒", "シーク", "ダブルタップ"),
            valueLabel = context.getString(R.string.seek_interval_value, seekIntervalSeconds),
            sliderValue = seekIntervalSeconds.toFloat(),
            sliderValueRange = 1f..60f,
            sliderSteps = 58,
            onSliderValueChange = { AppSettings.setSeekIntervalSeconds(it.roundToInt()) },
            activate = {},
        ),
        SettingsSearchEntry(
            title = context.getString(R.string.recent_play_threshold),
            subtitle = context.getString(R.string.recent_play_threshold_subtitle),
            keywords = listOf("recent", "recently played", "play count", "再生履歴", "最近再生", "再生回数", "秒"),
            valueLabel = context.getString(R.string.recent_play_threshold_value, recentlyPlayedThresholdSeconds),
            sliderValue = recentlyPlayedThresholdSeconds.toFloat(),
            sliderValueRange = 0f..AppSettings.MAX_RECENT_PLAY_THRESHOLD_SECONDS.toFloat(),
            onSliderValueChange = { AppSettings.setRecentlyPlayedThresholdSeconds(it.roundToInt()) },
            activate = {},
        ),
        SettingsSearchEntry(
            context.getString(R.string.hide_seek_button_labels),
            context.getString(R.string.hide_seek_button_labels_subtitle),
            listOf("seek", "seconds", "label", "シーク", "秒数", "ラベル"),
            hideSeekButtonLabels,
        ) { AppSettings.setHideSeekButtonLabels(!hideSeekButtonLabels) },
        SettingsSearchEntry(
            context.getString(R.string.seek_button_mode),
            context.getString(R.string.seek_button_mode_subtitle),
            listOf("seek", "button", "15 minutes", "シーク", "ボタン"),
            valueLabel = context.getString(when (seekButtonMode) {
                SeekButtonMode.OFF -> R.string.seek_buttons_off
                SeekButtonMode.ALWAYS -> R.string.seek_buttons_always
                SeekButtonMode.LONG_TRACKS_ONLY -> R.string.seek_buttons_long_tracks
            }),
            activate = {
                AppSettings.setSeekButtonMode(
                    when (seekButtonMode) {
                        SeekButtonMode.OFF -> SeekButtonMode.ALWAYS
                        SeekButtonMode.ALWAYS -> SeekButtonMode.LONG_TRACKS_ONLY
                        SeekButtonMode.LONG_TRACKS_ONLY -> SeekButtonMode.OFF
                    },
                )
            },
        ),
        settingsSearchExtras.seekButtonsInsideTrackControls,
        SettingsSearchEntry(
            title = context.getString(R.string.transport_left_action),
            subtitle = context.getString(R.string.transport_side_action_subtitle),
            keywords = listOf("transport", "left", "shuffle", "repeat", "left button", "再生", "左", "シャッフル", "リピート", "ボタン"),
            valueLabel = settingsSearchExtras.transportLeftActionLabel,
            activate = {
                val next = (TransportSideAction.entries.indexOf(transportLeftAction) + 1) % TransportSideAction.entries.size
                AppSettings.setTransportLeftAction(TransportSideAction.entries[next])
            },
        ),
        SettingsSearchEntry(
            title = context.getString(R.string.transport_right_action),
            subtitle = context.getString(R.string.transport_side_action_subtitle),
            keywords = listOf("transport", "right", "shuffle", "repeat", "right button", "再生", "右", "シャッフル", "リピート", "ボタン"),
            valueLabel = settingsSearchExtras.transportRightActionLabel,
            activate = {
                val next = (TransportSideAction.entries.indexOf(transportRightAction) + 1) % TransportSideAction.entries.size
                AppSettings.setTransportRightAction(TransportSideAction.entries[next])
            },
        ),
        SettingsSearchEntry(
            context.getString(R.string.speaker_playback_allowed),
            context.getString(R.string.speaker_playback_allowed_subtitle),
            listOf("speaker", "headphones", "bluetooth", "USB", "スピーカー", "イヤホン", "出力先", "音声出力"),
            speakerPlaybackAllowed,
        ) { AppSettings.setSpeakerPlaybackAllowed(!speakerPlaybackAllowed) },
        SettingsSearchEntry(
            context.getString(R.string.auto_play_on_headphone_connect),
            context.getString(R.string.auto_play_on_headphone_connect_subtitle),
            listOf("headphone", "headset", "bluetooth", "auto play", "イヤホン", "ヘッドホン", "接続", "自動再生"),
            autoPlayOnHeadphoneConnect,
        ) { AppSettings.setAutoPlayOnHeadphoneConnect(!autoPlayOnHeadphoneConnect) },
        SettingsSearchEntry(
            title = context.getString(R.string.bluetooth_button_action),
            subtitle = context.getString(R.string.bluetooth_button_action_subtitle),
            keywords = listOf("bluetooth", "headphone", "button", "media key", "イヤホン", "ボタン", "再生", "次", "前"),
            valueLabel = settingsSearchExtras.bluetoothButtonActionLabel,
            activate = {
                val next = (BluetoothButtonAction.entries.indexOf(bluetoothButtonAction) + 1) % BluetoothButtonAction.entries.size
                AppSettings.setBluetoothButtonAction(BluetoothButtonAction.entries[next])
            },
        ),
        SettingsSearchEntry(context.getString(R.string.lyrics_furigana), context.getString(R.string.lyrics_furigana_subtitle), listOf("lyrics", "furigana", "ruby", "ふりがな", "ルビ"), showLyricsFurigana) { AppSettings.setShowLyricsFurigana(!showLyricsFurigana) },
        SettingsSearchEntry(context.getString(R.string.smooth_character_lyrics), context.getString(R.string.smooth_character_lyrics_subtitle), listOf("lyrics", "character", "syllable", "smooth", "歌詞", "一文字", "文字単位", "滑らか"), smoothCharacterLyrics) { AppSettings.setSmoothCharacterLyrics(!smoothCharacterLyrics) },
        SettingsSearchEntry(context.getString(R.string.lyrics_auto_fit), context.getString(R.string.lyrics_auto_fit_subtitle), listOf("lyrics", "one line", "fit", "歌詞", "一行", "文字サイズ"), autoFitOneLineLyrics) { AppSettings.setAutoFitOneLineLyrics(!autoFitOneLineLyrics) },
        SettingsSearchEntry(context.getString(R.string.lyrics_translation_plamo), context.getString(R.string.lyrics_translation_plamo_subtitle), context.getString(R.string.lyrics_translation_plamo_search_keywords).split(' '), translateLyricsWithPlamo) { AppSettings.setTranslateLyricsWithPlamo(!translateLyricsWithPlamo) },
        SettingsSearchEntry(context.getString(R.string.hide_lyrics_translation_progress), context.getString(R.string.hide_lyrics_translation_progress_subtitle), listOf("lyrics", "translation", "progress", "status", "歌詞", "翻訳", "進捗", "翻訳中"), hideLyricsTranslationProgress) { AppSettings.setHideLyricsTranslationProgress(!hideLyricsTranslationProgress) },
        settingsSearchExtras.compactLyricsSearchSources,
        SettingsSearchEntry(context.getString(R.string.spatial_audio), context.getString(R.string.spatial_audio_subtitle), listOf("spatial", "空間オーディオ"), spatialAudio) { AppSettings.setSpatialAudio(!spatialAudio) },
        SettingsSearchEntry(context.getString(R.string.surround_360), context.getString(R.string.surround_360_subtitle), listOf("360", "binaural", "head tracking", "spatial audio", "surround", "ヘッドトラッキング", "バイノーラル", "サラウンド"), surround360Enabled) { AppSettings.setSurround360Enabled(!surround360Enabled) },
        SettingsSearchEntry(context.getString(R.string.panorama_360), context.getString(R.string.panorama_360_subtitle), listOf("360", "panorama", "pinna", "room reverb", "surround", "パノラマ", "耳介", "ルームリバーブ", "サラウンド"), panorama360Enabled) { AppSettings.setPanorama360Enabled(!panorama360Enabled) },
        SettingsSearchEntry(context.getString(R.string.stereo_width), context.getString(R.string.stereo_width_subtitle), listOf("stereo width", "width", "mid side", "stereo image", "ステレオ幅", "ステレオ", "広がり", "音場"), stereoWidthEnabled) { showEqualizerSheet = true },
        SettingsSearchEntry(context.getString(R.string.crossfeed), context.getString(R.string.crossfeed_subtitle), listOf("crossfeed", "headphone", "stereo", "クロスフィード", "ヘッドホン", "左右", "音場"), crossfeedEnabled) { showEqualizerSheet = true },
        *masteringDspSearchEntries(context) { showEqualizerSheet = true }.toTypedArray(),
        SettingsSearchEntry(
            context.getString(R.string.karaoke_center_cancellation),
            context.getString(R.string.karaoke_center_cancellation_subtitle),
            listOf("karaoke", "vocal reduction", "centre cancel", "center cancel", "カラオケ", "ボーカル抑制", "中央成分"),
            karaokeCenterCancellationEnabled,
        ) { AppSettings.setKaraokeCenterCancellationEnabled(!karaokeCenterCancellationEnabled) },
        SettingsSearchEntry(context.getString(R.string.parametric_eq), context.getString(R.string.parametric_eq_subtitle), listOf("parametric", "equalizer", "frequency", "Q", "gain", "パラメトリック", "イコライザー", "周波数"), parametricEqEnabled) { showEqualizerSheet = true },
        SettingsSearchEntry(context.getString(R.string.ebu_r128), context.getString(R.string.ebu_r128_search_subtitle), listOf("ebu r128", "r128", "bs.1770", "lufs", "loudness", "ラウドネス", "音量統一"), ebuR128Enabled) { showEqualizerSheet = true },
        SettingsSearchEntry(context.getString(R.string.convolution_eq), context.getString(R.string.convolution_eq_search_subtitle), listOf("convolution", "fir", "impulse response", "FIR", "畳み込み", "インパルス応答", "音響補正"), convolutionEqEnabled) { showEqualizerSheet = true },
        SettingsSearchEntry(context.getString(R.string.tpdf_dither), context.getString(R.string.tpdf_dither_subtitle), listOf("dither", "TPDF", "quantization", "PCM", "ディザー", "量子化", "音質"), tpdfDitherEnabled) { AppSettings.setTpdfDitherEnabled(!tpdfDitherEnabled) },
        SettingsSearchEntry(context.getString(R.string.channel_swap), context.getString(R.string.channel_swap_subtitle), listOf("channel swap", "swap channels", "stereo", "left", "right", "左右", "チャンネル", "反転"), channelSwapEnabled) { AppSettings.setChannelSwapEnabled(!channelSwapEnabled) },
        SettingsSearchEntry(context.getString(R.string.reverb), context.getString(R.string.reverb_subtitle), listOf("reverb", "room", "残響", "リバーブ"), reverbEnabled) { AppSettings.setReverbEnabled(!reverbEnabled) },
        SettingsSearchEntry(context.getString(R.string.favorite_icon_star), context.getString(R.string.favorite_icon_star_subtitle), listOf("favorite", "star", "お気に入り", "星", "ハート"), favoriteUsesStar) { AppSettings.setFavoriteUsesStar(!favoriteUsesStar) },
        SettingsSearchEntry(context.getString(R.string.hide_unknown_player_artist), context.getString(R.string.hide_unknown_player_artist_subtitle), listOf("artist", "unknown", "アーティスト", "unknown artist"), hideUnknownPlayerArtist) { AppSettings.setHideUnknownPlayerArtist(!hideUnknownPlayerArtist) },
        SettingsSearchEntry(context.getString(R.string.hide_unknown_playlist_artist), context.getString(R.string.hide_unknown_playlist_artist_subtitle), listOf("playlist", "artist", "unknown", "プレイリスト", "アーティスト", "不明"), hideUnknownPlaylistArtist) { AppSettings.setHideUnknownPlaylistArtist(!hideUnknownPlaylistArtist) },
        SettingsSearchEntry(context.getString(R.string.center_player_track_info), context.getString(R.string.center_player_track_info_subtitle), listOf("center", "中央", "曲情報"), centerPlayerTrackInfo) { AppSettings.setCenterPlayerTrackInfo(!centerPlayerTrackInfo) },
        )

    }

    val settingsSearchBuilderPartTwo = object {
    fun buildSettingsSearchEntriesPart3(): List<SettingsSearchEntry> = listOf(
        SettingsSearchEntry(context.getString(R.string.player_playlist_library_icon), context.getString(R.string.player_playlist_library_icon_subtitle), listOf("playlist", "library", "プレイリスト", "ライブラリ", "icon"), useLibraryIconForPlaylistControl) { AppSettings.setUseLibraryIconForPlaylistControl(!useLibraryIconForPlaylistControl) },
        settingsSearchExtras.appleMusicLyricsButtonStyle,
        settingsSearchExtras.appleMusicChromecastButtonStyle,
        settingsSearchExtras.appleMusicOutputDeviceButtonStyle,
        settingsSearchExtras.appleMusicQueueButtonStyle,
        settingsSearchExtras.appleMusicStyleMenus,
        SettingsSearchEntry(context.getString(R.string.prevent_play_at_zero_volume), context.getString(R.string.prevent_play_at_zero_volume_subtitle), listOf("volume", "音量", "zero", "0"), preventPlayAtZeroVolume) { AppSettings.setPreventPlayAtZeroVolume(!preventPlayAtZeroVolume) },
        SettingsSearchEntry(context.getString(R.string.pause_playback_at_zero_volume), context.getString(R.string.pause_playback_at_zero_volume_subtitle), listOf("volume", "音量", "zero", "0", "pause", "一時停止"), pausePlaybackAtZeroVolume) { AppSettings.setPausePlaybackAtZeroVolume(!pausePlaybackAtZeroVolume) },
        settingsSearchExtras.bitPerfectPlayback,
        SettingsSearchEntry(context.getString(R.string.preload_album_art), context.getString(R.string.preload_album_art_subtitle), listOf("artwork", "album art", "preload", "先読み", "アルバムアート"), preloadAlbumArtOnStartup) { AppSettings.setPreloadAlbumArtOnStartup(!preloadAlbumArtOnStartup) },
        SettingsSearchEntry(context.getString(R.string.persistent_local_artwork), context.getString(R.string.persistent_local_artwork_subtitle), listOf("artwork", "album art", "storage", "playlist", "full screen", "画像", "ストレージ", "プレイリスト", "全画面アート"), persistentLocalArtwork) { AppSettings.setPersistentLocalArtwork(!persistentLocalArtwork) },
        SettingsSearchEntry(context.getString(R.string.synced_lyrics), context.getString(R.string.synced_lyrics_subtitle), listOf("lyrics", "歌詞", "同期"), syncedLyrics) { AppSettings.setSyncedLyrics(!syncedLyrics) },
        SettingsSearchEntry(
            context.getString(R.string.auto_select_synced_lyrics_search_result),
            context.getString(R.string.auto_select_synced_lyrics_search_result_subtitle),
            listOf("lyrics", "search result", "synced", "plain", "歌詞", "検索結果", "同期歌詞", "通常歌詞"),
            autoSelectSyncedLyricsSearchResult,
        ) { AppSettings.setAutoSelectSyncedLyricsSearchResult(!autoSelectSyncedLyricsSearchResult) },
        SettingsSearchEntry(context.getString(R.string.show_lyrics_source_switcher), context.getString(R.string.show_lyrics_source_switcher_subtitle), listOf("lyrics", "source", "provider", "globe", "歌詞", "ソース", "地球儀"), showLyricsSourceSwitcher) { AppSettings.setShowLyricsSourceSwitcher(!showLyricsSourceSwitcher) },
        settingsSearchExtras.lyricsEditorArtworkColor,
        SettingsSearchEntry(context.getString(R.string.lyrics_globe_opens_search), context.getString(R.string.lyrics_globe_opens_search_subtitle), listOf("lyrics", "search", "globe", "source", "歌詞", "検索", "地球儀"), lyricsGlobeOpensSearch) { AppSettings.setLyricsGlobeOpensSearch(!lyricsGlobeOpensSearch) },
        *(if (lyricsGlobeOpensSearch) {
            arrayOf(
                SettingsSearchEntry(
                    context.getString(R.string.lyrics_globe_auto_search),
                    context.getString(R.string.lyrics_globe_auto_search_subtitle),
                    listOf("lyrics", "search", "globe", "source", "歌詞", "検索", "地球儀", "自動"),
                    lyricsGlobeAutoSearch,
                ) { AppSettings.setLyricsGlobeAutoSearch(!lyricsGlobeAutoSearch) },
            )
        } else emptyArray<SettingsSearchEntry>()),
        SettingsSearchEntry(context.getString(R.string.lyrics_sync_five_second_seek), context.getString(R.string.lyrics_sync_five_second_seek_subtitle), listOf("lyrics", "歌詞", "同期", "5 seconds", "5秒", "skip", "スキップ"), lyricsSyncFiveSecondSeek) { AppSettings.setLyricsSyncFiveSecondSeek(!lyricsSyncFiveSecondSeek) },
        settingsSearchExtras.autoShowLyrics,
        SettingsSearchEntry(context.getString(R.string.blur_unfocused_lyrics), context.getString(R.string.blur_unfocused_lyrics_subtitle), listOf("lyrics", "歌詞", "blur", "ぼかし"), lyricsBlur) { AppSettings.setLyricsBlur(!lyricsBlur) },
        SettingsSearchEntry(
            title = context.getString(R.string.lyrics_blur_strength),
            subtitle = context.getString(R.string.lyrics_blur_strength_subtitle),
            keywords = listOf("lyrics", "歌詞", "blur", "ぼかし", "強さ"),
            valueLabel = context.getString(R.string.lyrics_blur_strength_value, (lyricsBlurStrength * 100).roundToInt()),
            sliderValue = lyricsBlurStrength,
            sliderValueRange = 0.25f..2f,
            sliderSteps = 6,
            onSliderValueChange = AppSettings::setLyricsBlurStrength,
            activate = {},
        ),
        SettingsSearchEntry(context.getString(R.string.auto_embed_lyrics), context.getString(R.string.auto_embed_lyrics_subtitle), listOf("lyrics", "歌詞", "embed", "埋め込み"), autoEmbedLyrics) { AppSettings.setAutoEmbedLyrics(!autoEmbedLyrics) },
        SettingsSearchEntry(
            context.getString(R.string.lyrics_extensions_enabled),
            context.getString(R.string.lyrics_extensions_enabled_subtitle),
            listOf("lyrics", "歌詞", "extension", "extensions", "script", "拡張", "スクリプト", "安全", "privacy", "supply chain"),
            lyricsExtensionsEnabled,
        ) { AppSettings.setLyricsExtensionsEnabled(!lyricsExtensionsEnabled) },
        *settingsSearchExtras.playerArtworkModes,
        SettingsSearchEntry(
            context.getString(R.string.bitchord_style_player_blur),
            context.getString(R.string.bitchord_style_player_blur_subtitle),
            listOf("BitChord", "blur", "artwork", "cover", "player", "background", "color", "blend", "ぼかし", "アルバムアート", "プレイヤー", "背景", "配色", "境目", "つなぐ", "なじませる"),
            bitChordStylePlayerBlur,
        ) { AppSettings.setBitChordStylePlayerBlur(!bitChordStylePlayerBlur) },
        settingsSearchExtras.fullBleedArtworkBottomBlur,
        SettingsSearchEntry(
            context.getString(R.string.portrait_cover_art),
            context.getString(R.string.portrait_cover_art_subtitle),
            listOf("4:3", "3:4", "portrait", "cover", "artwork", "full screen", "縦長", "カバーアート", "全画面"),
            portraitCoverArt,
        ) { AppSettings.setPortraitCoverArt(!portraitCoverArt) },
        SettingsSearchEntry(
            context.getString(R.string.full_bleed_panels_square_backdrop),
            context.getString(R.string.full_bleed_panels_square_backdrop_subtitle),
            listOf("full screen artwork", "lyrics", "queue", "mesh gradient", "全画面アート", "歌詞", "再生キュー", "背景"),
            fullBleedPanelsUseSquareBackdrop,
        ) { AppSettings.setFullBleedPanelsUseSquareBackdrop(!fullBleedPanelsUseSquareBackdrop) },
        SettingsSearchEntry(context.getString(R.string.preserve_artwork_shape_in_compact_transitions), context.getString(R.string.preserve_artwork_shape_in_compact_transitions_subtitle), listOf("artwork", "cover", "aspect ratio", "mini player", "dock", "lyrics", "アート", "カバー", "縦横比", "ミニプレーヤー", "歌詞", "遷移"), preserveArtworkShapeInCompactTransitions) { AppSettings.setPreserveArtworkShapeInCompactTransitions(!preserveArtworkShapeInCompactTransitions) },
        SettingsSearchEntry(context.getString(R.string.keep_artwork_full_size_paused), context.getString(R.string.keep_artwork_full_size_paused_subtitle), listOf("artwork", "cover", "paused", "停止中", "アート"), keepArtworkFullSizeWhenPaused) { AppSettings.setKeepArtworkFullSizeWhenPaused(!keepArtworkFullSizeWhenPaused) },
        SettingsSearchEntry(context.getString(R.string.reduce_animation), context.getString(R.string.reduce_animation_subtitle), listOf("animation", "reduce", "アニメーション"), reduceAnimation) { AppSettings.setReduceAnimation(!reduceAnimation) },
        SettingsSearchEntry(context.getString(R.string.player_artwork_transition), context.getString(R.string.player_artwork_transition_subtitle), listOf("player", "artwork", "cover", "lyrics", "animation", "transition", "プレイヤー", "アート", "歌詞", "遷移", "アニメーション"), playerArtworkTransition) { AppSettings.setPlayerArtworkTransition(!playerArtworkTransition) },
        SettingsSearchEntry(
            context.getString(R.string.animate_full_screen_artwork_on_track_change),
            context.getString(R.string.animate_full_screen_artwork_on_track_change_subtitle),
            listOf("full screen", "artwork", "cover", "track change", "next song", "animation", "全画面", "アート", "アルバムアート", "曲送り", "次の曲", "アニメーション"),
            animateFullScreenArtworkOnTrackChange,
        ) { AppSettings.setAnimateFullScreenArtworkOnTrackChange(!animateFullScreenArtworkOnTrackChange) },
        settingsSearchExtras.nowPlayingSkinEntry,
        SettingsSearchEntry(context.getString(R.string.player_play_pause_animation), context.getString(R.string.player_play_pause_animation_subtitle), listOf("player", "play", "pause", "animation", "motion", "再生", "一時停止", "アニメーション"), playerPlayPauseAnimation) { AppSettings.setPlayerPlayPauseAnimation(!playerPlayPauseAnimation) },
        SettingsSearchEntry(context.getString(R.string.player_skip_animations), context.getString(R.string.player_skip_animations_subtitle), listOf("player", "next", "previous", "skip", "animation", "motion", "次へ", "前へ", "アニメーション"), playerSkipAnimations) { AppSettings.setPlayerSkipAnimations(!playerSkipAnimations) },
        SettingsSearchEntry(context.getString(R.string.repeat_button_reference_icon), context.getString(R.string.repeat_button_reference_icon_subtitle), listOf("repeat", "icon", "design", "Tinque", "Apple Music", "リピート", "アイコン", "デザイン"), repeatButtonUsesReferenceIcon) { AppSettings.setRepeatButtonUsesReferenceIcon(!repeatButtonUsesReferenceIcon) },
        SettingsSearchEntry(context.getString(R.string.player_skip_buttons_match_mini_player), context.getString(R.string.player_skip_buttons_match_mini_player_subtitle), listOf("player", "mini player", "previous", "next", "skip", "icon", "プレイヤー", "ミニプレイヤー", "前の曲", "次の曲", "アイコン"), playerSkipButtonsMatchMiniPlayer) { AppSettings.setPlayerSkipButtonsMatchMiniPlayer(!playerSkipButtonsMatchMiniPlayer) },
        SettingsSearchEntry(
            title = context.getString(R.string.pill_motion_style),
            subtitle = context.getString(R.string.pill_motion_style_subtitle),
            keywords = listOf("tab", "pill", "motion", "speed", "animation", "タブ", "ピル", "モーション", "速度"),
            valueLabel = settingsSearchExtras.pillMotionStyleLabel,
        ) {
            val next = (PillMotionStyle.entries.indexOf(pillMotionStyle) + 1) % PillMotionStyle.entries.size
            AppSettings.setPillMotionStyle(PillMotionStyle.entries[next])
        },
        SettingsSearchEntry(context.getString(R.string.reduce_dynamic_blur), context.getString(R.string.reduce_dynamic_blur_subtitle), listOf("blur", "ぼかし", "performance", "動的"), reduceDynamicBlur) { AppSettings.setReduceDynamicBlur(!reduceDynamicBlur) },
        SettingsSearchEntry(context.getString(R.string.classic_nav_bar), context.getString(R.string.classic_nav_bar_subtitle), listOf("navigation", "nav bar", "ナビゲーション", "classic"), classicNavBar) { AppSettings.setClassicNavBar(!classicNavBar) },
        SettingsSearchEntry(context.getString(R.string.navigation_bar_matches_mini_player_color), context.getString(R.string.navigation_bar_matches_mini_player_color_subtitle), listOf("navigation", "tab bar", "mini player", "artwork", "color", "タブバー", "ミニプレイヤー", "アルバムアート", "色"), navigationBarMatchesMiniPlayerColor) { AppSettings.setNavigationBarMatchesMiniPlayerColor(!navigationBarMatchesMiniPlayerColor) },
        )

    fun buildSettingsSearchEntriesPart4(): List<SettingsSearchEntry> = listOf(
        SettingsSearchEntry(context.getString(R.string.main_navigation_popup), context.getString(R.string.main_navigation_popup_subtitle), listOf("navigation", "tabs", "popup", "menu", "bottom bar", "ナビゲーション", "タブ", "ポップアップ", "メニュー"), mainNavigationTabsPopup) { AppSettings.setMainNavigationTabsPopup(!mainNavigationTabsPopup) },
        SettingsSearchEntry(context.getString(R.string.settings_top_bar_more_icon), context.getString(R.string.settings_top_bar_more_icon_subtitle), listOf("settings", "gear", "ellipsis", "more", "歯車", "設定", "三点", "︙"), settingsTopBarUsesMoreIcon) { AppSettings.setSettingsTopBarUsesMoreIcon(!settingsTopBarUsesMoreIcon) },
        settingsSearchExtras.rootTabLargeHeader,
        settingsSearchExtras.rootTabLabelsEnglish,
        settingsSearchExtras.homeTabTitleMode,
        SettingsSearchEntry(context.getString(R.string.root_tab_floating_settings_only), context.getString(R.string.root_tab_floating_settings_only_subtitle), listOf("settings", "floating", "top bar", "header", "title", "gear", "上部バー", "設定アイコン", "フローティング"), rootTabFloatingSettingsOnly) { AppSettings.setRootTabFloatingSettingsOnly(!rootTabFloatingSettingsOnly) },
        settingsSearchExtras.hideSettingsIconOnScroll,
        SettingsSearchEntry(context.getString(R.string.hide_nav_bar_labels), context.getString(R.string.hide_nav_bar_labels_subtitle), listOf("navigation", "nav bar", "label", "ラベル", "ナビゲーション"), hideNavBarLabels) { AppSettings.setHideNavigationBarLabels(!hideNavBarLabels) },
        SettingsSearchEntry(context.getString(R.string.legacy_mesh_gradient), context.getString(R.string.legacy_mesh_gradient_subtitle), listOf("theme", "gradient", "テーマ", "グラデーション"), legacyMeshGradient) { AppSettings.setLegacyMeshGradient(!legacyMeshGradient) },
        SettingsSearchEntry(
            context.getString(R.string.match_button_accent_to_artwork),
            context.getString(R.string.match_button_accent_to_artwork_subtitle),
            listOf("artwork", "button", "accent", "color", "アートワーク", "ボタン", "アクセント色"),
            matchButtonAccentToArtwork,
        ) { AppSettings.setMatchButtonAccentToArtwork(!matchButtonAccentToArtwork) },
        SettingsSearchEntry(
            context.getString(R.string.mini_player_artwork_color),
            context.getString(R.string.mini_player_artwork_color_subtitle),
            listOf("mini player", "album art", "color", "ミニプレイヤー", "アルバムアート", "色"),
            miniPlayerArtworkColor,
        ) { AppSettings.setMiniPlayerArtworkColor(!miniPlayerArtworkColor) },
        SettingsSearchEntry(
            context.getString(R.string.mini_player_artwork_outline),
            context.getString(R.string.mini_player_artwork_outline_subtitle),
            listOf("mini player", "outline", "border", "edge", "album art", "ミニプレイヤー", "枠線", "縁", "アートワーク"),
            miniPlayerArtworkOutline,
        ) { AppSettings.setMiniPlayerArtworkOutline(!miniPlayerArtworkOutline) },
        SettingsSearchEntry(
            context.getString(R.string.mini_player_previous_button),
            context.getString(R.string.mini_player_previous_button_subtitle),
            listOf("mini player", "previous", "back", "skip previous", "ミニプレイヤー", "前の曲", "前へ"),
            miniPlayerPreviousButton,
        ) { AppSettings.setMiniPlayerPreviousButton(!miniPlayerPreviousButton) },
        SettingsSearchEntry(
            context.getString(R.string.mini_player_double_arrow_skip_buttons),
            context.getString(R.string.mini_player_double_arrow_skip_buttons_subtitle),
            listOf("mini player", "previous", "next", "skip", "double arrow", "ミニプレイヤー", "前の曲", "次の曲", "二重矢印", "アイコン"),
            miniPlayerUseDoubleArrowSkipButtons,
        ) { AppSettings.setMiniPlayerUseDoubleArrowSkipButtons(!miniPlayerUseDoubleArrowSkipButtons) },
        SettingsSearchEntry(
            context.getString(R.string.mini_player_swipe_changes_track),
            context.getString(R.string.mini_player_swipe_changes_track_subtitle),
            listOf("mini player", "swipe", "gesture", "previous", "next", "ミニプレイヤー", "スワイプ", "ジェスチャー", "前の曲", "次の曲"),
            miniPlayerSwipeChangesTrack,
        ) { AppSettings.setMiniPlayerSwipeChangesTrack(!miniPlayerSwipeChangesTrack) },
        SettingsSearchEntry(
            context.getString(R.string.mini_player_swipe_up_expands),
            context.getString(R.string.mini_player_swipe_up_expands_subtitle),
            listOf("mini player", "swipe up", "expand", "open player", "ミニプレイヤー", "上スワイプ", "プレイヤーを開く"),
            miniPlayerSwipeUpExpands,
        ) { AppSettings.setMiniPlayerSwipeUpExpands(!miniPlayerSwipeUpExpands) },
        settingsSearchExtras.miniPlayerSwipeDownDismiss,
        SettingsSearchEntry(
            context.getString(R.string.playlist_track_menu_artwork_color),
            context.getString(R.string.playlist_track_menu_artwork_color_subtitle),
            listOf("playlist", "track menu", "grid menu", "tag editor", "bulk tag", "selected songs", "artwork", "color", "プレイリスト", "曲メニュー", "グリッド", "タグ編集", "一括タグ編集", "選択した曲", "アートワーク", "色"),
            playlistTrackMenuUsesArtworkColor,
        ) { AppSettings.setPlaylistTrackMenuUsesArtworkColor(!playlistTrackMenuUsesArtworkColor) },
        SettingsSearchEntry(
            title = context.getString(R.string.player_title_font_size),
            subtitle = context.getString(R.string.player_title_font_size_subtitle),
            keywords = listOf("player", "title", "font", "size", "プレーヤー", "曲名", "文字", "大きさ"),
            valueLabel = context.getString(R.string.player_font_size_value, playerTitleFontSizeSp.roundToInt()),
            sliderValue = playerTitleFontSizeSp,
            sliderValueRange = 12f..36f,
            sliderSteps = 23,
            onSliderValueChange = AppSettings::setPlayerTitleFontSizeSp,
            activate = {},
        ),
        SettingsSearchEntry(
            title = context.getString(R.string.player_artist_font_size),
            subtitle = context.getString(R.string.player_artist_font_size_subtitle),
            keywords = listOf("player", "artist", "font", "size", "プレーヤー", "アーティスト", "文字", "大きさ"),
            valueLabel = context.getString(R.string.player_font_size_value, playerArtistFontSizeSp.roundToInt()),
            sliderValue = playerArtistFontSizeSp,
            sliderValueRange = 12f..36f,
            sliderSteps = 23,
            onSliderValueChange = AppSettings::setPlayerArtistFontSizeSp,
            activate = {},
        ),
        SettingsSearchEntry(
            title = context.getString(R.string.player_play_pause_icon_size),
            subtitle = context.getString(R.string.player_play_pause_icon_size_subtitle),
            keywords = listOf("player", "play", "pause", "icon", "size", "再生", "一時停止", "アイコン", "大きさ"),
            valueLabel = context.getString(R.string.player_icon_size_value, playerPlayPauseIconSizeDp.roundToInt()),
            sliderValue = playerPlayPauseIconSizeDp,
            sliderValueRange = 40f..78f,
            sliderSteps = 37,
            onSliderValueChange = AppSettings::setPlayerPlayPauseIconSizeDp,
            activate = {},
        ),
        settingsSearchExtras.playerQueueRainbowBackdrop,
        SettingsSearchEntry(
            title = context.getString(R.string.collection_queue_rainbow_backdrop),
            subtitle = context.getString(R.string.collection_queue_rainbow_backdrop_subtitle),
            keywords = listOf("playlist", "album", "artist", "collection", "background", "gradient", "rainbow", "プレイリスト", "アルバム", "アーティスト", "曲一覧", "背景", "グラデーション", "虹"),
            enabled = collectionQueueRainbowBackdrop,
        ) { AppSettings.setCollectionQueueRainbowBackdrop(!collectionQueueRainbowBackdrop) },
        *settingsSearchExtras.playerControlLayout,
        SettingsSearchEntry(
            context.getString(R.string.show_player_top_grabber),
            context.getString(R.string.show_player_top_grabber_subtitle),
            listOf("player", "grabber", "handle", "line", "プレーヤー", "上部", "線", "バー"),
            showPlayerTopGrabber,
        ) { AppSettings.setShowPlayerTopGrabber(!showPlayerTopGrabber) },
        SettingsSearchEntry(
            title = context.getString(R.string.local_music_minimum_duration),
            subtitle = context.getString(R.string.local_music_minimum_duration_subtitle),
            keywords = listOf("filter", "audio", "music", "duration", "seconds", "clip", "音楽", "フィルター", "秒数", "時間", "音声"),
            valueLabel = context.getString(R.string.local_music_minimum_duration_value, localMusicMinimumDurationSeconds),
            sliderValue = localMusicMinimumDurationSeconds.toFloat(),
            sliderValueRange = AppSettings.MIN_LOCAL_MUSIC_DURATION_SECONDS.toFloat()..AppSettings.MAX_LOCAL_MUSIC_DURATION_SECONDS.toFloat(),
            sliderSteps = 59,
            onSliderValueChange = { AppSettings.setLocalMusicMinimumDurationSeconds(it.roundToInt()) },
            activate = {},
        ),
        SettingsSearchEntry(
            context.getString(R.string.keep_wav_when_filtering_non_music),
            context.getString(R.string.keep_wav_when_filtering_non_music_subtitle),
            listOf("filter", "audio", "music", "wav", "音楽", "フィルター", "音声", "WAV"),
            keepWavWhenFilteringNonMusicAudio,
        ) { AppSettings.setKeepWavWhenFilteringNonMusicAudio(!keepWavWhenFilteringNonMusicAudio) },
        SettingsSearchEntry(
            context.getString(R.string.auto_fit_library_playlist_names),
            context.getString(R.string.auto_fit_library_playlist_names_subtitle),
            listOf("library", "playlist", "name", "text size", "ライブラリ", "プレイリスト", "名前", "文字", "縮小"),
            autoFitLibraryPlaylistNames,
        ) { AppSettings.setAutoFitLibraryPlaylistNames(!autoFitLibraryPlaylistNames) },
        SettingsSearchEntry(
            context.getString(R.string.playlist_detail_title_no_wrap),
            context.getString(R.string.playlist_detail_title_no_wrap_subtitle),
            listOf("playlist", "title", "wrap", "line break", "プレイリスト", "タイトル", "改行", "折り返し"),
            playlistDetailTitleNoWrap,
        ) { AppSettings.setPlaylistDetailTitleNoWrap(!playlistDetailTitleNoWrap) },
        SettingsSearchEntry(
            context.getString(R.string.playlist_detail_use_custom_logo),
            context.getString(R.string.playlist_detail_use_custom_logo_subtitle),
            listOf("playlist", "logo", "title", "detail", "プレイリスト", "ロゴ", "タイトル", "詳細画面"),
            playlistDetailUseCustomLogo,
        ) { AppSettings.setPlaylistDetailUseCustomLogo(!playlistDetailUseCustomLogo) },
        SettingsSearchEntry(
            context.getString(R.string.auto_enlarge_playlist_detail_logo),
            context.getString(R.string.auto_enlarge_playlist_detail_logo_subtitle),
            listOf("playlist", "logo", "resize", "enlarge", "プレイリスト", "ロゴ", "拡大", "自動調整"),
            autoEnlargePlaylistDetailLogo,
        ) { AppSettings.setAutoEnlargePlaylistDetailLogo(!autoEnlargePlaylistDetailLogo) },
        SettingsSearchEntry(context.getString(R.string.filter_non_music_audio), context.getString(R.string.filter_non_music_audio_subtitle), listOf("filter", "audio", "music", "音楽", "フィルター"), filterNonMusicAudio) { AppSettings.setFilterNonMusicAudio(!filterNonMusicAudio) },
        SettingsSearchEntry(context.getString(R.string.playlist_song_artwork), context.getString(R.string.playlist_song_artwork_subtitle), listOf("playlist", "artwork", "プレイリスト", "アルバムアート"), showPlaylistSongArtwork) { AppSettings.setShowPlaylistSongArtwork(!showPlaylistSongArtwork) },
        SettingsSearchEntry(context.getString(R.string.refresh_playlist_tags_on_pull), context.getString(R.string.refresh_playlist_tags_on_pull_subtitle), listOf("playlist", "refresh", "metadata", "tags", "artist", "title", "プレイリスト", "更新", "タグ", "アーティスト", "曲名"), refreshPlaylistTagsOnPull) { AppSettings.setRefreshPlaylistTagsOnPull(!refreshPlaylistTagsOnPull) },
        SettingsSearchEntry(
            title = context.getString(R.string.playlist_refresh_indicator_style),
            subtitle = context.getString(R.string.playlist_refresh_indicator_style_subtitle),
            keywords = listOf("playlist", "refresh", "indicator", "spinner", "color", "opacity", "hide", "プレイリスト", "更新", "インジケーター", "色", "透明", "非表示"),
            valueLabel = context.getString(
                when (playlistRefreshIndicatorStyle) {
                    PlaylistRefreshIndicatorStyle.ORIGINAL -> R.string.playlist_refresh_indicator_original
                    PlaylistRefreshIndicatorStyle.SEMI_TRANSPARENT -> R.string.playlist_refresh_indicator_semi_transparent
                    PlaylistRefreshIndicatorStyle.HIDDEN -> R.string.playlist_refresh_indicator_hidden
                },
            ),
            activate = { showPlaylistRefreshIndicatorStyleDialog = true },
        ),
        settingsSearchExtras.hideCollectionPlayLabel,
        settingsSearchExtras.hideLibraryNewPlaylistTapLabel,
        settingsSearchExtras.frostedLibraryNewPlaylistMenu,
        settingsSearchExtras.frostedLibraryOverflowMenu,
        settingsSearchExtras.addToPlaylistMenuArtworkColor,
        settingsSearchExtras.showSongRecognitionIcon,
        SettingsSearchEntry(
            context.getString(R.string.collection_song_artwork),
            context.getString(R.string.collection_song_artwork_subtitle),
            listOf("album", "artist", "album artist", "artwork", "アルバム", "アーティスト", "アルバムアーティスト", "アートワーク"),
            showCollectionSongArtwork,
        ) { AppSettings.setShowCollectionSongArtwork(!showCollectionSongArtwork) },
        )

    }

    val settingsSearchBuilderPartThree = object {
    fun buildSettingsSearchEntriesPart5(): List<SettingsSearchEntry> = listOf(
        SettingsSearchEntry(
            context.getString(R.string.local_search_collection_song_artwork),
            context.getString(R.string.local_search_collection_song_artwork_subtitle),
            listOf("search", "this device", "artist", "album", "artwork", "検索", "この端末", "アーティスト", "アルバム", "画像", "曲番号"),
            localSearchCollectionSongArtwork,
        ) { AppSettings.setLocalSearchCollectionSongArtwork(!localSearchCollectionSongArtwork) },
        SettingsSearchEntry(
            context.getString(R.string.hide_local_quick_search),
            context.getString(R.string.hide_local_quick_search_subtitle),
            listOf("quick search", "search box", "search field", "songs", "albums", "artists", "playlists", "クイック検索", "検索欄", "検索ボックス", "曲", "アルバム", "アーティスト", "プレイリスト"),
            hideLocalQuickSearch,
        ) { AppSettings.setHideLocalQuickSearch(!hideLocalQuickSearch) },
        SettingsSearchEntry(
            context.getString(R.string.local_search_full_screen_artwork),
            context.getString(R.string.local_search_full_screen_artwork_subtitle),
            listOf("search", "this device", "artist", "album", "full screen", "検索", "この端末", "アーティスト", "アルバム", "全画面アート"),
            localSearchFullScreenArtwork,
        ) { AppSettings.setLocalSearchFullScreenArtwork(!localSearchFullScreenArtwork) },
        SettingsSearchEntry(context.getString(R.string.keep_collection_artwork_aspect_ratio), context.getString(R.string.keep_collection_artwork_aspect_ratio_subtitle), listOf("playlist", "album", "artwork", "aspect ratio", "cover", "プレイリスト", "アルバム", "アート", "縦横比"), keepCollectionArtworkAspectRatio) { AppSettings.setKeepCollectionArtworkAspectRatio(!keepCollectionArtworkAspectRatio) },
        SettingsSearchEntry(context.getString(R.string.localize_library_collection_count), context.getString(R.string.localize_library_collection_count_subtitle), listOf("library", "collections", "count", "language", "ライブラリ", "コレクション", "件数", "日本語"), localizeLibraryCollectionCount) { AppSettings.setLocalizeLibraryCollectionCount(!localizeLibraryCollectionCount) },
        SettingsSearchEntry(context.getString(R.string.artist_slash_separators), context.getString(R.string.artist_slash_separators_subtitle), listOf("artist", "split", "slash", "アーティスト", "区切り", "スラッシュ", "/", "／"), artistSlashSeparators) { AppSettings.setArtistSlashSeparators(!artistSlashSeparators) },
        SettingsSearchEntry(
            title = context.getString(R.string.artist_slash_exceptions_title),
            subtitle = context.getString(R.string.artist_slash_exceptions_subtitle),
            keywords = listOf("artist", "slash", "exception", "22/7", "アイドル", "スラッシュ", "除外", "例外"),
            valueLabel = artistSlashSeparatorExceptions.size.toString(),
            activate = { showArtistSlashSeparatorExceptionsDialog = true },
        ),
        settingsSearchExtras.localizeLibraryAllLabel,
        )

    fun buildPreviouslyUnindexedPlaybackSearchEntries(): List<SettingsSearchEntry> = listOf(
        SettingsSearchEntry(
            title = context.getString(R.string.weighted_shuffle),
            subtitle = context.getString(R.string.weighted_shuffle_subtitle),
            keywords = listOf("shuffle", "play history", "play count", "random", "シャッフル", "再生履歴", "再生回数", "加重"),
            checked = weightedShuffleEnabled,
            activate = { AppSettings.setWeightedShuffleEnabled(!weightedShuffleEnabled) },
        ),
        SettingsSearchEntry(
            title = context.getString(R.string.external_media_control),
            subtitle = context.getString(R.string.external_media_control_subtitle),
            keywords = listOf("notification access", "other player", "external app", "media control", "通知アクセス", "他のプレイヤー", "外部アプリ", "メディア操作"),
            checked = externalMediaAccessActive,
            activate = {
                if (externalMediaAccessActive) onOpenServices()
                else setExternalMediaControlWithPermission(true)
            },
        ),
        SettingsSearchEntry(
            title = context.getString(R.string.spotify_integration),
            subtitle = context.getString(R.string.spotify_integration_subtitle),
            keywords = listOf("spotify", "premium", "developer dashboard", "official app", "account", "Spotify Premium", "連携", "アカウント"),
            checked = spotifyIntegrationEnabled,
            activate = {
                if (spotifyIntegrationEnabled) onOpenServices()
                else setSpotifyIntegrationWithSetup(true)
            },
        ),
        SettingsSearchEntry(
            title = context.getString(R.string.connect_to_pc),
            subtitle = context.getString(R.string.connect_subtitle),
            keywords = listOf("pc", "computer", "desktop", "connect", "remote playback", "パソコン", "PC", "接続", "リモート再生"),
            activate = onOpenConnect,
        ),
        settingsSearchExtras.outputPrecision,
        settingsSearchExtras.audioFidelity,
        settingsSearchExtras.secureDns,
        SettingsSearchEntry(
            title = context.getString(R.string.audio_focus_level),
            subtitle = context.getString(R.string.audio_focus_level_subtitle),
            keywords = listOf("audio focus", "ducking", "other apps", "音声フォーカス", "他のアプリ", "音量低下"),
            valueLabel = audioFocusLevel.toString(),
            sliderValue = audioFocusLevel.toFloat(),
            sliderValueRange = 0f..4f,
            sliderSteps = 3,
            onSliderValueChange = { AppSettings.setAudioFocusLevel(it.roundToInt()) },
            activate = {},
        ),
        SettingsSearchEntry(
            title = context.getString(R.string.restart_queue_when_ended),
            subtitle = context.getString(R.string.restart_queue_when_ended_subtitle),
            keywords = listOf("queue", "restart", "end of queue", "再生キュー", "最後", "最初から"),
            checked = restartQueueWhenEnded,
            activate = { AppSettings.setRestartQueueWhenEnded(!restartQueueWhenEnded) },
        ),
        SettingsSearchEntry(
            title = context.getString(R.string.advance_queue_when_repeat_off),
            subtitle = context.getString(R.string.advance_queue_when_repeat_off_subtitle),
            keywords = listOf("queue", "next track", "repeat off", "再生キュー", "次の曲", "リピート", "オフ"),
            checked = advanceQueueWhenRepeatOff,
            activate = { AppSettings.setAdvanceQueueWhenRepeatOff(!advanceQueueWhenRepeatOff) },
        ),
        SettingsSearchEntry(
            title = context.getString(R.string.dont_repeat_songs),
            subtitle = context.getString(R.string.dont_repeat_songs_subtitle),
            keywords = listOf("repeat", "radio", "suggestions", "same song", "リピート", "ラジオ", "同じ曲", "重複"),
            checked = dontRepeatSuggestions,
            activate = { AppSettings.setDontRepeatSuggestions(!dontRepeatSuggestions) },
        ),
        SettingsSearchEntry(
            title = context.getString(R.string.play_next_on_swipe),
            subtitle = context.getString(if (swipeToPlayNext) R.string.swipe_plays_next else R.string.swipe_adds_to_queue),
            keywords = listOf("swipe", "play next", "queue", "スワイプ", "次に再生", "キュー"),
            checked = swipeToPlayNext,
            activate = { AppSettings.setSwipeToPlayNext(!swipeToPlayNext) },
        ),
        SettingsSearchEntry(
            title = context.getString(R.string.media_control_secondary_action),
            subtitle = context.getString(R.string.media_control_secondary_action_subtitle),
            keywords = listOf("notification", "media controls", "shuffle", "queue", "通知", "メディア操作", "シャッフル", "キュー"),
            valueLabel = settingsSearchExtras.mediaControlSecondaryActionLabel,
            activate = { showMediaControlActionPicker = true },
        ),
        SettingsSearchEntry(
            title = context.getString(R.string.media_control_favorite_star),
            subtitle = context.getString(R.string.media_control_favorite_star_subtitle),
            keywords = listOf("notification", "media controls", "favorite", "star", "通知", "メディア操作", "お気に入り", "星"),
            checked = mediaControlFavoriteUsesStar,
            activate = { AppSettings.setMediaControlFavoriteUsesStar(!mediaControlFavoriteUsesStar) },
        ),
        SettingsSearchEntry(
            title = context.getString(R.string.hide_media_control_custom_actions),
            subtitle = context.getString(R.string.hide_media_control_custom_actions_subtitle),
            keywords = listOf("notification", "media controls", "custom action", "buttons", "通知", "メディア操作", "ボタン", "非表示"),
            checked = hideMediaControlCustomActions,
            activate = { AppSettings.setHideMediaControlCustomActions(!hideMediaControlCustomActions) },
        ),
        SettingsSearchEntry(
            title = context.getString(R.string.hide_volume_bar),
            subtitle = context.getString(R.string.hide_volume_bar_subtitle),
            keywords = listOf("player", "volume", "slider", "プレイヤー", "音量", "バー", "スライダー"),
            checked = hideVolumeBar,
            activate = { AppSettings.setHideVolumeBar(!hideVolumeBar) },
        ),
        SettingsSearchEntry(
            title = context.getString(R.string.hide_radio_playback_bar),
            subtitle = context.getString(R.string.hide_radio_playback_bar_subtitle),
            keywords = listOf("radio", "playback", "player", "ラジオ", "再生バー", "プレイヤー"),
            checked = hideRadioPlaybackBar,
            activate = { AppSettings.setHideRadioPlaybackBar(!hideRadioPlaybackBar) },
        ),
        SettingsSearchEntry(
            title = context.getString(R.string.stop_music_on_close),
            subtitle = context.getString(R.string.stop_music_on_close_subtitle),
            keywords = listOf("stop playback", "close app", "exit", "task removed", "終了", "アプリを閉じる", "再生停止"),
            checked = stopOnTaskRemoved,
            activate = { AppSettings.setStopOnTaskRemoved(!stopOnTaskRemoved) },
        ),
        SettingsSearchEntry(
            title = context.getString(R.string.work_out_genres),
            subtitle = context.getString(if (replayGenres) R.string.replay_genres_enabled_subtitle else R.string.replay_genres_disabled_subtitle),
            keywords = listOf("replay", "genres", "genre tab", "再生まとめ", "ジャンル", "タブ"),
            checked = replayGenres,
            activate = { AppSettings.setReplayGenres(!replayGenres) },
        ),
    )

    fun buildPreviouslyUnindexedPlayerAndLyricsSearchEntries(): List<SettingsSearchEntry> = listOf(
        SettingsSearchEntry(
            title = context.getString(R.string.artwork_tap_action),
            subtitle = context.getString(R.string.artwork_tap_action_subtitle),
            keywords = listOf("player", "artwork", "tap", "lyrics", "play", "pause", "プレイヤー", "アルバムアート", "タップ", "歌詞", "再生", "停止"),
            valueLabel = context.getString(artworkTapAction.labelRes),
            activate = { showArtworkTapActionPicker = true },
        ),
        SettingsSearchEntry(
            title = context.getString(R.string.lyrics_font_size),
            subtitle = context.getString(R.string.lyrics_font_size_value, (lyricsFontScale * 100f).roundToInt()),
            keywords = listOf("lyrics", "font", "size", "scale", "歌詞", "文字", "サイズ", "大きさ"),
            valueLabel = context.getString(R.string.lyrics_font_size_value, (lyricsFontScale * 100f).roundToInt()),
            sliderValue = lyricsFontScale,
            sliderValueRange = 0.6f..1.6f,
            sliderSteps = 19,
            onSliderValueChange = AppSettings::setLyricsFontScale,
            activate = {},
        ),
        SettingsSearchEntry(
            title = context.getString(R.string.lyrics_text_alignment),
            subtitle = context.getString(R.string.lyrics_display),
            keywords = listOf("lyrics", "alignment", "left", "center", "right", "歌詞", "配置", "左揃え", "中央揃え", "右揃え"),
            valueLabel = context.getString(
                when (lyricsTextAlignment) {
                    LyricsTextAlignment.LEFT -> R.string.lyrics_align_left
                    LyricsTextAlignment.CENTER -> R.string.lyrics_align_center
                    LyricsTextAlignment.RIGHT -> R.string.lyrics_align_right
                },
            ),
            activate = {
                val alignments = LyricsTextAlignment.entries
                AppSettings.setLyricsTextAlignment(alignments[(alignments.indexOf(lyricsTextAlignment) + 1) % alignments.size])
            },
        ),
        SettingsSearchEntry(
            title = context.getString(R.string.player_quick_action_size),
            subtitle = context.getString(R.string.player_quick_action_size_subtitle),
            keywords = listOf("player", "quick action", "size", "プレイヤー", "クイック操作", "サイズ"),
            valueLabel = "${(playerQuickActionScale * 100f).roundToInt()}%",
            sliderValue = playerQuickActionScale,
            sliderValueRange = 0.7f..1.6f,
            sliderSteps = 8,
            onSliderValueChange = AppSettings::setPlayerQuickActionScale,
            activate = {},
        ),
        SettingsSearchEntry(
            title = context.getString(R.string.player_quick_action_glass),
            subtitle = context.getString(R.string.player_quick_action_glass_subtitle),
            keywords = listOf("player", "quick action", "liquid glass", "プレイヤー", "クイック操作", "ガラス"),
            checked = playerQuickActionGlass,
            activate = { AppSettings.setPlayerQuickActionLiquidGlass(!playerQuickActionGlass) },
        ),
        SettingsSearchEntry(
            title = context.getString(R.string.hide_player_quick_action_circles),
            subtitle = context.getString(R.string.hide_player_quick_action_circles_subtitle),
            keywords = listOf("player", "quick action", "circle", "highlight", "プレイヤー", "クイックアクション", "円", "丸"),
            checked = hidePlayerQuickActionCircles,
            activate = { AppSettings.setHidePlayerQuickActionCircles(!hidePlayerQuickActionCircles) },
        ),
        SettingsSearchEntry(
            title = context.getString(R.string.hide_player_control_highlight_circles),
            subtitle = context.getString(R.string.hide_player_control_highlight_circles_subtitle),
            keywords = listOf("player", "controls", "highlight", "circle", "buttons", "プレイヤー", "操作ボタン", "選択", "円"),
            checked = hidePlayerControlHighlightCircles,
            activate = { AppSettings.setHidePlayerControlHighlightCircles(!hidePlayerControlHighlightCircles) },
        ),
        SettingsSearchEntry(
            title = context.getString(R.string.player_details_vertical_menu),
            subtitle = context.getString(R.string.player_details_vertical_menu_subtitle),
            keywords = listOf("player", "details", "menu", "vertical", "ellipsis", "プレイヤー", "詳細", "メニュー", "縦", "︙"),
            checked = playerDetailsVerticalMenu,
            activate = { AppSettings.setPlayerDetailsVerticalMenu(!playerDetailsVerticalMenu) },
        ),
        SettingsSearchEntry(
            title = context.getString(R.string.player_seek_bar_thickness),
            subtitle = context.getString(R.string.player_bar_thickness_subtitle),
            keywords = listOf("player", "seek", "progress", "bar", "thickness", "プレイヤー", "シーク", "再生位置", "太さ"),
            valueLabel = context.getString(R.string.player_bar_thickness_value, playerSeekBarThicknessDp),
            sliderValue = playerSeekBarThicknessDp.toFloat(),
            sliderValueRange = 2f..14f,
            sliderSteps = 11,
            onSliderValueChange = { AppSettings.setPlayerSeekBarThicknessDp(it.roundToInt()) },
            activate = {},
        ),
        SettingsSearchEntry(
            title = context.getString(R.string.player_volume_bar_thickness),
            subtitle = context.getString(R.string.player_bar_thickness_subtitle),
            keywords = listOf("player", "volume", "bar", "thickness", "プレイヤー", "音量", "太さ"),
            valueLabel = context.getString(R.string.player_bar_thickness_value, playerVolumeBarThicknessDp),
            sliderValue = playerVolumeBarThicknessDp.toFloat(),
            sliderValueRange = 2f..14f,
            sliderSteps = 11,
            onSliderValueChange = { AppSettings.setPlayerVolumeBarThicknessDp(it.roundToInt()) },
            activate = {},
        ),
        SettingsSearchEntry(
            title = context.getString(R.string.resampler_cutoff),
            subtitle = context.getString(R.string.resampler_cutoff_subtitle),
            keywords = listOf("PCM", "resampler", "cutoff", "filter", "frequency", "リサンプラー", "カットオフ", "周波数", "音質"),
            checked = resamplerCutoffHz > 0,
            valueLabel = if (resamplerCutoffHz > 0) context.getString(R.string.resampler_cutoff_value, resamplerCutoffHz) else context.getString(R.string.off),
            sliderValue = resamplerCutoffHz.takeIf { it > 0 }?.toFloat(),
            sliderValueRange = 8_000f..22_000f,
            sliderSteps = 13,
            onSliderValueChange = { AppSettings.setResamplerCutoffHz(it.roundToInt()) },
            activate = { AppSettings.setResamplerCutoffHz(if (resamplerCutoffHz > 0) 0 else 20_000) },
        ),
    )

    fun buildPreviouslyUnindexedAppearanceSearchEntries(): List<SettingsSearchEntry> = listOf(
        SettingsSearchEntry(
            title = context.getString(R.string.theme),
            subtitle = settingsSearchExtras.themeLabel,
            keywords = listOf("appearance", "theme", "color", "colour", "dark", "light", "AMOLED", "外観", "テーマ", "色", "ダーク", "ライト"),
            valueLabel = settingsSearchExtras.themeLabel,
            activate = { showThemePicker.value = true },
        ),
        SettingsSearchEntry(
            title = context.getString(R.string.choose_theme_image),
            subtitle = context.getString(R.string.choose_theme_image_subtitle),
            keywords = listOf("theme", "custom image", "background", "appearance", "テーマ", "画像", "背景"),
            valueLabel = context.getString(if (customThemeImageUri.isNullOrBlank()) R.string.choose_image else R.string.theme_image_selected),
            activate = chooseThemeImage,
        ),
        SettingsSearchEntry(
            title = context.getString(R.string.liquid_glass),
            subtitle = context.getString(if (liquidGlassSupported) R.string.liquid_glass_subtitle else R.string.liquid_glass_unavailable),
            keywords = listOf("Liquid Glass", "glass", "translucent", "blur", "液体ガラス", "透明", "ぼかし", "BitChord"),
            checked = liquidGlass,
            enabled = liquidGlassSupported,
            activate = { if (liquidGlassSupported) AppSettings.setLiquidGlass(!liquidGlass) },
        ),
        settingsSearchExtras.liquidGlassApple,
        SettingsSearchEntry(
            title = context.getString(R.string.high_performance_mode),
            subtitle = if (highPerformanceMode) {
                context.getString(R.string.high_performance_active, selectedPerformanceRefreshRate)
            } else {
                context.getString(R.string.high_performance_subtitle)
            },
            keywords = listOf("performance", "refresh rate", "120Hz", "display", "パフォーマンス", "リフレッシュレート", "高性能"),
            checked = highPerformanceMode,
            activate = {
                if (highPerformanceMode) AppSettings.setHighPerformanceMode(false)
                else showPerformanceWarning = true
            },
        ),
        SettingsSearchEntry(
            title = context.getString(R.string.show_nerd_stats),
            subtitle = context.getString(R.string.show_nerd_stats_subtitle),
            keywords = listOf("technical information", "codec", "bitrate", "nerd stats", "技術情報", "コーデック", "ビットレート"),
            checked = nerdStats,
            activate = { AppSettings.setShowNerdStats(!nerdStats) },
        ),
        SettingsSearchEntry(
            title = context.getString(R.string.show_best_part),
            subtitle = context.getString(R.string.show_best_part_subtitle),
            keywords = listOf("best part", "most replayed", "chorus", "highlight", "ベストパート", "一番聴かれた", "サビ", "ハイライト"),
            checked = showBestPart,
            activate = { AppSettings.setShowBestPart(!showBestPart) },
        ),
        SettingsSearchEntry(
            title = context.getString(R.string.screen_orientation),
            subtitle = context.getString(R.string.screen_orientation_subtitle),
            keywords = listOf("rotation", "portrait", "landscape", "画面", "回転", "縦向き", "横向き"),
            valueLabel = context.getString(
                when (orientationMode) {
                    ScreenOrientationMode.SYSTEM -> R.string.orientation_system
                    ScreenOrientationMode.PORTRAIT -> R.string.orientation_portrait
                    ScreenOrientationMode.LANDSCAPE -> R.string.orientation_landscape
                },
            ),
            activate = {
                val modes = ScreenOrientationMode.entries
                AppSettings.setScreenOrientationMode(modes[(modes.indexOf(orientationMode) + 1) % modes.size])
            },
        ),
    )

    fun buildSettingsSearchTailEntries(): List<SettingsSearchEntry> =
        PlayerQuickAction.entries.map { action ->
        val titleRes = when (action) {
            PlayerQuickAction.LYRICS -> R.string.quick_action_lyrics
            PlayerQuickAction.ADD_TO_PLAYLIST -> R.string.quick_action_add_to_playlist
            PlayerQuickAction.PLAYBACK_TUNING -> R.string.quick_action_playback_tuning
            PlayerQuickAction.QUEUE -> R.string.quick_action_queue
            PlayerQuickAction.PLAYLISTS -> R.string.quick_action_playlists
            PlayerQuickAction.SEARCH -> R.string.quick_action_search
            PlayerQuickAction.ALBUM -> R.string.go_to_album
            PlayerQuickAction.ARTIST -> R.string.go_to_artist
            PlayerQuickAction.EQUALIZER -> R.string.equalizer
            PlayerQuickAction.CHROMECAST -> R.string.chromecast
            PlayerQuickAction.SLEEP_TIMER -> R.string.sleep_timer
            PlayerQuickAction.TAG_EDITOR -> R.string.tag_editor
            PlayerQuickAction.EDIT_LYRICS -> R.string.edit_lyrics
            PlayerQuickAction.DETAILS -> R.string.details
            PlayerQuickAction.SHARE_FILE -> R.string.share_file
            PlayerQuickAction.FAVORITE -> R.string.quick_action_favorite
            PlayerQuickAction.SHUFFLE -> R.string.player_control_shuffle
            PlayerQuickAction.REPEAT -> R.string.player_control_repeat
        }
        val title = context.getString(titleRes)
        SettingsSearchEntry(
            title = title,
            subtitle = context.getString(R.string.player_quick_action_order_subtitle),
            keywords = listOf("player", "quick action", "shortcut", "order", "プレーヤー", "クイック", "ショートカット", "並び替え"),
            checked = action in quickActions,
        ) {
            AppSettings.setPlayerQuickActions(
                if (action in quickActions) quickActions - action else quickActions + action,
            )
        }
    } + settingsSearchExtras.playerDetailsMenu + listOf(
        SettingsSearchEntry(
            context.getString(R.string.local_folder_hierarchy),
            context.getString(R.string.local_folder_hierarchy_subtitle),
            listOf("folder", "hierarchy", "search", "フォルダ", "階層", "検索"),
            localFolderHierarchy,
        ) { AppSettings.setLocalFolderHierarchy(!localFolderHierarchy) },
        SettingsSearchEntry(
            context.getString(R.string.remember_last_opened_folder),
            context.getString(R.string.remember_last_opened_folder_subtitle),
            listOf("folder", "recent", "last opened", "remember", "フォルダ", "最近", "前回", "開いた場所"),
            rememberLastOpenedFolder,
        ) { AppSettings.setRememberLastOpenedFolder(!rememberLastOpenedFolder) },
        SettingsSearchEntry(
            context.getString(R.string.include_remote_source_media_in_library),
            context.getString(R.string.include_remote_source_media_in_library_subtitle),
            listOf("library", "remote", "server", "webdav", "jellyfin", "navidrome", "subsonic", "nextcloud", "ライブラリ", "リモート", "サーバー", "音源"),
            includeRemoteSourceMediaInLibrary,
        ) { AppSettings.setIncludeRemoteSourceMediaInLibrary(!includeRemoteSourceMediaInLibrary) },
        settingsSearchExtras.musicFolderRoot,
        SettingsSearchEntry(
            context.getString(R.string.full_screen_collection_artwork),
            context.getString(R.string.full_screen_collection_artwork_subtitle),
            listOf("artwork", "collection", "library", "album", "全画面", "アート", "背景"),
            fullScreenCollectionArtwork,
        ) { AppSettings.setFullScreenCollectionArtwork(!fullScreenCollectionArtwork) },
        SettingsSearchEntry(
            context.getString(R.string.persistent_playlist_artwork),
            context.getString(R.string.persistent_playlist_artwork_subtitle),
            listOf("playlist", "artwork", "cache", "cover", "プレイリスト", "アート", "永続", "キャッシュ", "読み込み"),
            persistentPlaylistArtwork,
        ) { AppSettings.setPersistentPlaylistArtwork(!persistentPlaylistArtwork) },
        SettingsSearchEntry(
            context.getString(R.string.white_collection_action_buttons),
            context.getString(R.string.white_collection_action_buttons_subtitle),
            listOf("album", "playlist", "play", "shuffle", "white", "アルバム", "プレイリスト", "再生", "シャッフル", "白背景"),
            whiteCollectionActionButtons,
        ) { AppSettings.setWhiteCollectionActionButtons(!whiteCollectionActionButtons) },
        settingsSearchExtras.whiteCollectionPlayButton,
        SettingsSearchEntry(
            context.getString(R.string.tablet_lyrics_beside_player),
            context.getString(R.string.tablet_lyrics_beside_player_subtitle),
            listOf("tablet", "fullscreen", "full screen", "player", "wide screen", "タブレット", "全画面", "プレイヤー", "横長"),
            tabletFullscreenPlayer,
        ) { AppSettings.setTabletFullscreenPlayer(!tabletFullscreenPlayer) },
        SettingsSearchEntry(
            context.getString(R.string.hide_collection_top_bar),
            context.getString(R.string.hide_collection_top_bar_subtitle),
            listOf("library", "album", "artist", "playlist", "header", "ライブラリ", "アルバム", "アーティスト", "上部バー"),
            hideCollectionTopBar,
        ) { AppSettings.setHideCollectionTopBar(!hideCollectionTopBar) },
        SettingsSearchEntry(
            title = context.getString(R.string.source),
            subtitle = context.getString(R.string.sources_subtitle),
            keywords = listOf("source", "addon", "webdav", "smb", "server", "音源", "ソース", "アドオン", "WebDAV", "共有フォルダ"),
            activate = onManageSources,
        ),
        SettingsSearchEntry(
            context.getString(R.string.hide_floating_collection_controls),
            context.getString(R.string.hide_floating_collection_controls_subtitle),
            listOf("album", "playlist", "artwork", "back", "settings", "アルバム", "プレイリスト", "アート", "戻る", "設定", "ボタン"),
            hideFloatingCollectionControls,
        ) { AppSettings.setHideFloatingCollectionControls(!hideFloatingCollectionControls) },
        SettingsSearchEntry(
            context.getString(R.string.artists_open_albums),
            context.getString(R.string.artists_open_albums_subtitle),
            listOf("artist", "album", "アーティスト", "アルバム", "曲一覧"),
            artistsOpenAlbums,
        ) { AppSettings.setArtistsOpenAlbums(!artistsOpenAlbums) },
        SettingsSearchEntry(
            context.getString(R.string.shuffle_artist_albums),
            context.getString(R.string.shuffle_artist_albums_subtitle),
            listOf("artist", "album", "shuffle", "アーティスト", "アルバム", "シャッフル"),
            shuffleArtistAlbums,
        ) { AppSettings.setShuffleArtistAlbums(!shuffleArtistAlbums) },
        SettingsSearchEntry(
            context.getString(R.string.online_album_artist_artwork),
            context.getString(R.string.online_album_artist_artwork_subtitle),
            listOf("album artist", "artist image", "cover", "deezer", "アルバムアーティスト", "カバー", "画像", "オンライン", "通信"),
            onlineAlbumArtistArtwork,
        ) { AppSettings.setOnlineAlbumArtistArtwork(!onlineAlbumArtistArtwork) },
    )

    }

    val settingsSearchBuilder = object {
    fun buildSettingsSearchEntries(): List<SettingsSearchEntry> =
        settingsSearchBuilderPartOne.buildPlayerSurfaceSearchEntries() +
        settingsSearchExtras.queueHeaderControl +
        listOf(settingsSearchExtras.hideExplicitBadge) +
        settingsSearchBuilderPartOne.buildSettingsSearchEntriesPart1() +
        settingsSearchExtras.sponsorBlock +
        settingsSearchBuilderPartOne.buildSettingsSearchEntriesPart2() +
        settingsSearchBuilderPartTwo.buildSettingsSearchEntriesPart3() +
        settingsSearchBuilderPartTwo.buildSettingsSearchEntriesPart4() +
        settingsSearchBuilderPartThree.buildSettingsSearchEntriesPart5() +
        settingsSearchBuilderPartThree.buildPreviouslyUnindexedPlaybackSearchEntries() +
        settingsSearchBuilderPartThree.buildPreviouslyUnindexedPlayerAndLyricsSearchEntries() +
        settingsSearchBuilderPartThree.buildPreviouslyUnindexedAppearanceSearchEntries() +
        settingsSearchBuilderPartThree.buildSettingsSearchTailEntries()

    fun buildAllSettingsSearchEntries(): List<SettingsSearchEntry> = buildSettingsSearchEntries() +
        settingsSearchExtras.lockScreenPlayerEntries +
        settingsSearchExtras.downmixAndPauseEntries +
        settingsSearchExtras.queueManagerAppearanceEntries +
        settingsSearchExtras.searchArtistArtworkEntries +
        settingsSearchExtras.dedicatedFontEntries +
        settingsSearchExtras.playerVolumeBarVerticalOffsetEntries +
        listOf(settingsSearchExtras.expandArtworkWhenVolumeBarHidden) +
        settingsSearchExtras.playlistDisplayEntries + listOf(
        SettingsSearchEntry(
            title = context.getString(R.string.download_wifi_only),
            subtitle = "",
            keywords = listOf("download", "Wi-Fi", "WiFi", "mobile data", "cellular", "ダウンロード", "モバイルデータ"),
            checked = wifiOnlyDownloads,
            activate = { AppSettings.setWifiOnlyDownloads(!wifiOnlyDownloads) },
        ),
        SettingsSearchEntry(
            title = context.getString(R.string.download_storage_mode),
            subtitle = context.getString(R.string.download_storage_mode_subtitle),
            keywords = listOf("download", "source", "quality", "folder", "ダウンロード", "保存先", "音質", "オンラインソース"),
            valueLabel = context.getString(
                if (downloadStorageMode == DownloadStorageMode.SOURCE_BEST_TO_FOLDER) {
                    R.string.download_storage_source_best
                } else {
                    R.string.download_storage_app_managed
                },
            ),
            activate = {
                AppSettings.setDownloadStorageMode(
                    if (downloadStorageMode == DownloadStorageMode.SOURCE_BEST_TO_FOLDER) {
                        DownloadStorageMode.APP_MANAGED
                    } else {
                        DownloadStorageMode.SOURCE_BEST_TO_FOLDER
                    },
                )
            },
        ),
        SettingsSearchEntry(
            title = context.getString(R.string.download_destination_folder),
            subtitle = context.getString(
                if (!downloadDestinationFolderAvailable) R.string.download_destination_folder_not_set
                else R.string.download_destination_folder_selected,
            ),
            keywords = listOf("download", "folder", "destination", "SAF", "ダウンロード", "保存先", "フォルダ"),
            valueLabel = context.getString(
                if (!downloadDestinationFolderAvailable) R.string.download_destination_folder_not_set
                else R.string.download_destination_folder_selected,
            ),
            activate = { downloadDestinationFolderPicker.launch(null) },
        ),
        SettingsSearchEntry(
            title = context.getString(R.string.ffmpeg_unsupported_audio_transcode),
            subtitle = context.getString(R.string.ffmpeg_unsupported_audio_transcode_subtitle),
            keywords = listOf("FFmpeg", "unsupported audio", "APE", "WavPack", "TTA", "TAK", "PCM", "未対応音源", "デコード", "変換"),
            checked = ffmpegUnsupportedAudioTranscodeEnabled,
            activate = { AppSettings.setFfmpegUnsupportedAudioTranscodeEnabled(!ffmpegUnsupportedAudioTranscodeEnabled) },
        ),
        SettingsSearchEntry(
            title = context.getString(R.string.in_app_video_playback),
            subtitle = context.getString(R.string.in_app_video_playback_subtitle),
            keywords = listOf("video", "YouTube video", "local video", "動画", "映像", "ローカル動画", "YouTube"),
            checked = inAppVideoPlaybackEnabled,
            activate = { AppSettings.setInAppVideoPlaybackEnabled(!inAppVideoPlaybackEnabled) },
        ),
        SettingsSearchEntry(
            title = context.getString(R.string.show_video_audio_version_button),
            subtitle = context.getString(R.string.show_video_audio_version_button_subtitle),
            keywords = listOf("YouTube", "video", "audio version", "switch", "動画", "音声", "切り替え", "ボタン"),
            checked = showVideoAudioVersionButton,
            activate = { AppSettings.setShowVideoAudioVersionButton(!showVideoAudioVersionButton) },
        ),
    ) +
        settingsSearchExtras.songsShuffleFloatingButton +
        settingsSearchExtras.playerBackdropColorEntries +
        settingsSearchExtras.musicLibraryTopBarEntries +
        settingsSearchExtras.crossfadeEntries +
        settingsSearchExtras.pioneerMsr +
        settingsSearchExtras.dseeHx +
        listOf(
            SettingsSearchEntry(
                title = context.getString(R.string.ab_repeat),
                subtitle = context.getString(R.string.ab_repeat_subtitle),
                keywords = listOf("A-B", "AB repeat", "loop section", "リピート", "区間リピート", "A-Bリピート"),
                checked = abRepeatEnabled,
                activate = { AppSettings.setAbRepeatEnabled(!abRepeatEnabled) },
            ),
            SettingsSearchEntry(
                title = context.getString(R.string.scheduled_playlist),
                subtitle = context.getString(R.string.scheduled_playlist_subtitle),
                keywords = listOf("playlist", "schedule", "time", "alarm", "自動再生", "時刻", "プレイリスト"),
                checked = scheduledPlaylistSpec.enabled,
                activate = { showScheduledPlaylistDialog = true },
            ),
            SettingsSearchEntry(
                title = context.getString(R.string.headphone_burn_in),
                subtitle = context.getString(R.string.headphone_burn_in_subtitle),
                keywords = listOf("headphones", "earphones", "burn-in", "noise", "sweep", "慣らし", "イヤホン", "ヘッドホン", "ノイズ", "スイープ"),
                checked = headphoneBurnInEnabled,
                activate = { showHeadphoneBurnInDialog = true },
            ),
        ) +
        settingsSearchExtras.widgetOpacityEntry +
        settingsSearchExtras.widgetBackgroundOpacityEntry +
        settingsSearchExtras.navigationTabEntries +
        settingsSearchExtras.libraryCategoryEntries +
        settingsSearchExtras.supplementalEntries +
        settingsSearchExtras.additionalArtworkEntries + settingsSearchExtras.collectionActionEntries + settingsSearchExtras.playerInkEntries + SettingsSearchEntry(
        context.getString(R.string.navigation_bar_force_white),
        context.getString(R.string.navigation_bar_force_white_subtitle),
        listOf("navigation bar", "system bar", "gesture handle", "back", "home", "white", "ナビゲーションバー", "戻る", "ホーム", "ジェスチャーバー", "白"),
        forceWhiteNavigationBar,
    ) { AppSettings.setForceWhiteNavigationBar(!forceWhiteNavigationBar) } + listOf(
        SettingsSearchEntry(
            title = context.getString(R.string.artist_signatures),
            subtitle = context.getString(R.string.artist_signatures_subtitle),
            keywords = listOf("artist signature", "signature", "autograph", "Apple Music", "Apple logo", "artist logo", "アーティスト署名", "アーティストロゴ", "Apple Music公式ロゴ", "署名"),
            checked = signatureApiEnabled,
            activate = { AppSettings.setSignatureApiEnabled(!signatureApiEnabled) },
        ),
        SettingsSearchEntry(
            title = context.getString(R.string.load_online_artwork_for_local_artists),
            subtitle = context.getString(R.string.load_online_artwork_for_local_artists_subtitle),
            keywords = listOf("local artist", "online artwork", "artist logo", "this device", "ローカルアーティスト", "オンライン画像", "アーティストロゴ", "この端末"),
            checked = loadOnlineArtworkForLocalArtists,
            activate = { AppSettings.setLoadOnlineArtworkForLocalArtists(!loadOnlineArtworkForLocalArtists) },
        ),
        SettingsSearchEntry(
            title = context.getString(R.string.artist_signatures_url),
            subtitle = context.getString(R.string.artist_signatures_subtitle),
            keywords = listOf("artist signature api", "signature url", "アーティスト署名API", "署名API", "API URL"),
            activate = { showArtistSignatureEditor = true },
        ),
        SettingsSearchEntry(
            title = context.getString(R.string.spotify_canvas_setup),
            subtitle = context.getString(R.string.spotify_canvas_setup_description),
            keywords = listOf("Spotify Canvas", "Spotify", "Canvas", "sp_dc", "スポティファイ", "キャンバス"),
            valueLabel = context.getString(R.string.spotify_canvas_cookie_saved).takeIf { spotifySpdcToken.isNotBlank() },
            activate = { showSpotifyCanvasEditor = true },
        ),
        SettingsSearchEntry(
            title = context.getString(R.string.prioritize_spotify_canvas),
            subtitle = context.getString(R.string.prioritize_spotify_canvas_subtitle),
            keywords = listOf("Spotify Canvas priority", "Spotify", "Canvas", "Spotify優先", "Canvas優先"),
            checked = prioritizeSpotifyCanvas,
            activate = { AppSettings.setPrioritizeSpotifyCanvas(!prioritizeSpotifyCanvas) },
        ),
    ) + listOf(
        SettingsSearchEntry(
            title = context.getString(R.string.autoplay),
            subtitle = context.getString(R.string.autoplay_settings_subtitle),
            keywords = listOf("AutoPlay", "autoplay", "radio", "YouTube Music", "device", "自動再生", "端末内"),
            checked = autoplaySource != com.music.bitchord.data.settings.AutoplaySource.OFF,
            valueLabel = context.getString(
                when (autoplaySource) {
                    com.music.bitchord.data.settings.AutoplaySource.OFF -> R.string.autoplay_source_off
                    com.music.bitchord.data.settings.AutoplaySource.YOUTUBE_MUSIC -> R.string.autoplay_source_youtube_music
                    com.music.bitchord.data.settings.AutoplaySource.DEVICE -> R.string.autoplay_source_device
                },
            ),
            activate = {
                val next = (com.music.bitchord.data.settings.AutoplaySource.entries.indexOf(autoplaySource) + 1) %
                    com.music.bitchord.data.settings.AutoplaySource.entries.size
                AppSettings.setAutoplaySource(com.music.bitchord.data.settings.AutoplaySource.entries[next])
            },
        ),
        SettingsSearchEntry(
            title = context.getString(R.string.lyrics_auto_strictness_title),
            subtitle = context.getString(R.string.lyrics_auto_strictness_subtitle),
            keywords = listOf("lyrics", "match", "strictness", "歌詞", "検索", "厳密さ"),
            valueLabel = context.getString(
                when (com.music.bitchord.data.lyrics.LyricsStrictness.fromPreference(lyricsAutoStrictness)) {
                    com.music.bitchord.data.lyrics.LyricsStrictness.STRICT -> R.string.lyrics_strict_strict
                    com.music.bitchord.data.lyrics.LyricsStrictness.STANDARD -> R.string.lyrics_strict_standard
                    com.music.bitchord.data.lyrics.LyricsStrictness.LOOSE -> R.string.lyrics_strict_loose
                    com.music.bitchord.data.lyrics.LyricsStrictness.TITLE_ONLY -> R.string.lyrics_strict_title_only
                },
            ),
            activate = {
                val levels = com.music.bitchord.data.lyrics.LyricsStrictness.entries
                val current = com.music.bitchord.data.lyrics.LyricsStrictness.fromPreference(lyricsAutoStrictness)
                AppSettings.setLyricsAutoStrictness(levels[(current.ordinal + 1) % levels.size].name)
            },
        ),
        SettingsSearchEntry(
            title = context.getString(R.string.volume_handoff),
            subtitle = context.getString(R.string.volume_handoff_subtitle),
            keywords = listOf("volume", "sound", "audio", "音量", "アプリ別", "分ける"),
            checked = volumeHandoff,
            activate = { AppSettings.setVolumeHandoff(!volumeHandoff) },
        ),
        SettingsSearchEntry(
            title = context.getString(R.string.lock_bottom_bar_expanded),
            subtitle = context.getString(R.string.lock_bottom_bar_expanded_subtitle),
            keywords = listOf("mini player", "bottom bar", "fixed", "ミニプレイヤー", "固定", "ボトムバー"),
            checked = lockBottomBarExpanded,
            activate = { AppSettings.setLockBottomBarExpanded(!lockBottomBarExpanded) },
        ),
        SettingsSearchEntry(
            title = context.getString(R.string.font_title),
            subtitle = context.getString(R.string.font_subtitle),
            keywords = listOf("font", "typeface", "ttf", "otf", "フォント", "書体"),
            valueLabel = if (customFontPath.isNotEmpty()) customFontName.ifBlank { context.getString(R.string.font_custom) }
                else context.getString(R.string.font_default),
            activate = chooseCustomFont,
        ),
        SettingsSearchEntry(
            title = context.getString(R.string.grid_titles),
            subtitle = context.getString(R.string.grid_titles_subtitle),
            keywords = listOf("grid", "title", "artwork", "グリッド", "タイトル", "ジャケット"),
            checked = gridTitleOverlay,
            valueLabel = context.getString(if (gridTitleOverlay) R.string.grid_titles_on_art else R.string.grid_titles_below),
            activate = { AppSettings.setGridTitleOverlay(!gridTitleOverlay) },
        ),
        SettingsSearchEntry(
            title = context.getString(R.string.hide_library_grid_playlist_play_button),
            subtitle = context.getString(R.string.hide_library_grid_playlist_play_button_subtitle),
            keywords = listOf("library", "playlist", "grid", "play button", "hide", "ライブラリ", "プレイリスト", "グリッド", "再生ボタン", "非表示"),
            checked = hideLibraryGridPlaylistPlayButton,
            activate = { AppSettings.setHideLibraryGridPlaylistPlayButton(!hideLibraryGridPlaylistPlayButton) },
        ),
        SettingsSearchEntry(
            title = context.getString(R.string.library_grid_playlist_menu_artwork_color),
            subtitle = context.getString(R.string.library_grid_playlist_menu_artwork_color_subtitle),
            keywords = listOf("library", "playlist", "grid", "menu", "artwork", "color", "ライブラリ", "プレイリスト", "グリッド", "メニュー", "アルバムアート", "色"),
            checked = libraryGridPlaylistMenuUsesArtworkColor,
            activate = { AppSettings.setLibraryGridPlaylistMenuUsesArtworkColor(!libraryGridPlaylistMenuUsesArtworkColor) },
        ),
    ) + com.music.bitchord.data.settings.GridKind.entries.map { kind ->
        val label = when (kind) {
            com.music.bitchord.data.settings.GridKind.SONGS -> R.string.grid_size_songs
            com.music.bitchord.data.settings.GridKind.ALBUMS -> R.string.grid_size_albums
            com.music.bitchord.data.settings.GridKind.ARTISTS -> R.string.grid_size_artists
            com.music.bitchord.data.settings.GridKind.ALBUM_ARTISTS -> R.string.grid_size_album_artists
            com.music.bitchord.data.settings.GridKind.LIBRARY -> R.string.grid_size_library
            com.music.bitchord.data.settings.GridKind.COLLECTION_SONGS -> R.string.grid_size_collection
        }
        val current = gridColumns[kind.key] ?: kind.defaultColumns
        SettingsSearchEntry(
            title = context.getString(label),
            subtitle = context.getString(R.string.grid_size_subtitle),
            keywords = listOf("grid", "columns", "size", "グリッド", "列", "表示数", "大きさ"),
            valueLabel = context.getString(R.string.grid_columns_value, current),
            sliderValue = current.toFloat(),
            sliderValueRange = com.music.bitchord.data.settings.GridKind.MIN_COLUMNS.toFloat()..
                com.music.bitchord.data.settings.GridKind.MAX_COLUMNS.toFloat(),
            sliderSteps = com.music.bitchord.data.settings.GridKind.MAX_COLUMNS -
                com.music.bitchord.data.settings.GridKind.MIN_COLUMNS - 1,
            onSliderValueChange = { AppSettings.setGridColumns(kind, it.roundToInt()) },
            activate = {},
        )
    }


    }

    val settingsSearchEntries = settingsSearchBuilder.buildAllSettingsSearchEntries()

    LaunchedEffect(selectedPerformanceRefreshRate, performanceRefreshRate) {
        if (selectedPerformanceRefreshRate != performanceRefreshRate) {
            AppSettings.setPerformanceRefreshRate(selectedPerformanceRefreshRate)
        }
    }

    // Scrobbling states
    val lastfmEnabled by AppSettings.lastfmEnabled.collectAsStateWithLifecycle()
    val lastfmUsername by AppSettings.lastfmUsername.collectAsStateWithLifecycle()
    val lastfmSessionKey by AppSettings.lastfmSessionKey.collectAsStateWithLifecycle()
    val lastfmScrobbleEnabled by AppSettings.lastfmScrobbleEnabled.collectAsStateWithLifecycle()
    val lastfmNowPlayingEnabled by AppSettings.lastfmNowPlaying.collectAsStateWithLifecycle()
    val scrobbleMinDuration by AppSettings.scrobbleMinDuration.collectAsStateWithLifecycle()
    val scrobbleDelayPercent by AppSettings.scrobbleDelayPercent.collectAsStateWithLifecycle()
    val scrobbleDelaySeconds by AppSettings.scrobbleDelaySeconds.collectAsStateWithLifecycle()
    val listenBrainzEnabled by AppSettings.listenBrainzEnabled.collectAsStateWithLifecycle()
    val listenBrainzToken by AppSettings.listenBrainzToken.collectAsStateWithLifecycle()
    val discordRpcEnabled by AppSettings.discordRpcEnabled.collectAsStateWithLifecycle()
    val discordToken by AppSettings.discordToken.collectAsStateWithLifecycle()
    val discordUsername by AppSettings.discordUsername.collectAsStateWithLifecycle()
    val resonanceEnabled by AppSettings.resonanceEnabled.collectAsStateWithLifecycle()
    val resonanceServer by AppSettings.resonanceServer.collectAsStateWithLifecycle()
    val resonanceUsername by AppSettings.resonanceUsername.collectAsStateWithLifecycle()
    val resonanceApiKey by AppSettings.resonanceApiKey.collectAsStateWithLifecycle()
    val resonancePrimaryArtistOnly by AppSettings.resonancePrimaryArtistOnly.collectAsStateWithLifecycle()
    val resonanceConfigured = resonanceServer.isNotBlank() && resonanceUsername.isNotBlank() && resonanceApiKey.isNotBlank()

    // What the last export or import did, shown on the row that did it rather
    // than as a toast: a backup is the one action here whose outcome nobody can
    // check by looking at the app afterwards. Held per direction, or an import's
    // result reports itself under the word "Export".
    var exportStatus by remember { mutableStateOf<String?>(null) }
    var importStatus by remember { mutableStateOf<String?>(null) }
    var confirmImport by remember { mutableStateOf(false) }
    var showBackupPasswordDialog by remember { mutableStateOf(false) }
    var showPeriodicBackupSettings by remember { mutableStateOf(false) }
    var showRestoreHistoryPasswordDialog by remember { mutableStateOf(false) }
    var backupPasswordInput by remember { mutableStateOf("") }
    var backupPasswordConfirmation by remember { mutableStateOf("") }
    var restoreHistoryPassword by remember { mutableStateOf("") }
    var backupPasswordError by remember { mutableStateOf<String?>(null) }
    var pendingExportUri by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingEncryptedBackupUri by remember { mutableStateOf<Uri?>(null) }
    var showPerformanceConfirmation by remember { mutableStateOf(false) }
    var showManageFoldersSheet by remember { mutableStateOf(false) }
    var showHomeExcludedFoldersSheet by remember { mutableStateOf(false) }
    var showMusicServersSheet by rememberSaveable { mutableStateOf(false) }
    var showPlaylistOrderDialog by remember { mutableStateOf(false) }
    var preparedM3uImport by remember { mutableStateOf<PreparedM3uImport?>(null) }
    var m3uPlaylistName by remember { mutableStateOf("") }
    var preparedMusicoletBackup by remember { mutableStateOf<PreparedMusicoletBackup?>(null) }
    var selectedMusicoletPlaylistIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var pendingMusicoletBackupUri by rememberSaveable { mutableStateOf<String?>(null) }
    var showStartupTabPicker by remember { mutableStateOf(false) }
    val manageFoldersSheetState = rememberModalBottomSheetState()
    val homeExcludedFoldersSheetState = rememberModalBottomSheetState()
    val homeExcludedFolders by AppSettings.homeExcludedFolders.collectAsStateWithLifecycle()
    var discoveredFolders by remember { mutableStateOf<List<LocalFolder>>(emptyList()) }
    val lifecycleOwner = LocalLifecycleOwner.current
    // SAF result callbacks can arrive after this composable's remembered scope has
    // left composition (for example when the system picker recreates the activity).
    // Use the screen owner's lifecycle scope for the work they start.
    val backupScope = lifecycleOwner.lifecycleScope
    val backupPasswordVault: BackupPasswordVault = viewModel()

    fun importSummaryMessage(summary: Backup.Summary): String = buildString {
        append("Restored ")
        val parts = mutableListOf<String>()
        if (summary.playlists > 0) parts += "${summary.playlists} ${if (summary.playlists == 1) "playlist" else "playlists"}"
        if (summary.favorites > 0) parts += "${summary.favorites} ${if (summary.favorites == 1) "favorite" else "favorites"}"
        if (summary.hasEqualizer) parts += "equalizer"
        if (summary.queues > 0) parts += context.getString(R.string.saved_queue_count, summary.queues)
        if (summary.radioFavorites > 0) parts += context.getString(R.string.radio_recording_favorite_count, summary.radioFavorites)
        parts += "settings"
        if (summary.months > 0) parts += context.countOfMonths(summary.months)
        append(parts.joinToString(", "))
        if (summary.from.isNotBlank()) append(" from ${summary.from}")
    }

    suspend fun restoreBackup(source: Uri, password: CharArray? = null): Result<Backup.Summary> {
        val result = Backup.importFrom(context, source, password)
        importStatus = result.fold(::importSummaryMessage) {
            context.getString(R.string.import_failed, it.message ?: context.getString(R.string.unknown_error))
        }
        return result
    }

    suspend fun exportBackup(target: Uri, password: CharArray) {
        try {
            exportStatus = Backup.exportTo(context, target, password).fold(
                onSuccess = { summary ->
                    buildString {
                        append("Exported ")
                        val parts = mutableListOf<String>()
                        if (summary.playlists > 0) parts += "${summary.playlists} ${if (summary.playlists == 1) "playlist" else "playlists"}"
                        if (summary.favorites > 0) parts += "${summary.favorites} ${if (summary.favorites == 1) "favorite" else "favorites"}"
                        if (summary.hasEqualizer) parts += "equalizer"
                        if (summary.queues > 0) parts += context.getString(R.string.saved_queue_count, summary.queues)
                        if (summary.radioFavorites > 0) parts += context.getString(R.string.radio_recording_favorite_count, summary.radioFavorites)
                        parts += "settings"
                        if (summary.months > 0) parts += context.countOfMonths(summary.months)
                        append(parts.joinToString(", "))
                    }
                },
                onFailure = {
                    context.getString(R.string.export_failed, it.message ?: context.getString(R.string.unknown_error))
                },
            )
        } finally {
            password.fill('\u0000')
        }
    }

    LaunchedEffect(showManageFoldersSheet, showHomeExcludedFoldersSheet) {
        if (showManageFoldersSheet || showHomeExcludedFoldersSheet) {
            discoveredFolders = LocalMediaRepository.getAllDiscoveredFolders(context)
        }
    }

    val batterySettingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        showPerformanceConfirmation = true
    }
    /**
     * Both halves go through the system document picker rather than a path of
     * this app's own choosing. That is what puts the file somewhere the user can
     * actually find it — Drive, Files, a folder they already back up — and it
     * means neither direction needs a storage permission, since the grant
     * arrives with the document they picked.
     */
    val exportPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { target ->
        val password = backupPasswordVault.take()
        if (target == null) {
            password?.fill('\u0000')
            pendingExportUri = null
            return@rememberLauncherForActivityResult
        }
        if (password == null) {
            // The picker can cause an Activity recreation. If process state was
            // lost, ask for the password again instead of writing an unprotected
            // backup or failing after the user has chosen a destination.
            pendingExportUri = target.toString()
            backupPasswordInput = ""
            backupPasswordConfirmation = ""
            backupPasswordError = null
            showBackupPasswordDialog = true
            return@rememberLauncherForActivityResult
        }
        pendingExportUri = null
        backupScope.launch {
            exportBackup(target, password)
        }
    }
    val importPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { source ->
        if (source == null) return@rememberLauncherForActivityResult
        backupScope.launch {
            if (Backup.requiresListeningPassword(context, source)) {
                pendingEncryptedBackupUri = source
                restoreHistoryPassword = ""
                backupPasswordError = null
                showRestoreHistoryPasswordDialog = true
            } else {
                restoreBackup(source)
            }
        }
    }
    val m3uPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { source ->
        if (source == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                source,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
        backupScope.launch {
            runCatching {
                val songs = LocalMediaRepository.getLocalMusic(context)
                M3uPlaylistImporter.prepare(context, source, songs)
            }.onSuccess { prepared ->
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
            }.onFailure { error ->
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
    val cuePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { source ->
        if (source == null) return@rememberLauncherForActivityResult
        backupScope.launch {
            runCatching {
                val availableSongs = LocalMediaRepository.getLocalMusic(context)
                CueSheetImporter.prepare(context, source, availableSongs)
            }.onSuccess { prepared ->
                onPlayCueSheet(prepared.songs)
                Toast.makeText(
                    context,
                    context.getString(R.string.cue_play_result, prepared.songs.size, prepared.skippedCount),
                    Toast.LENGTH_LONG,
                ).show()
            }.onFailure {
                Toast.makeText(context, R.string.cue_play_failed, Toast.LENGTH_LONG).show()
            }
        }
    }
    fun importMusicoletBackup(source: Uri) {
        backupScope.launch {
            runCatching {
                val songs = LocalMediaRepository.getLocalMusic(context)
                MusicoletBackupImporter.prepare(context, source, songs)
            }.onSuccess { prepared ->
                preparedMusicoletBackup = prepared
                selectedMusicoletPlaylistIds = prepared.playlists.map { it.id }.toSet()
            }.onFailure { error ->
                val message = if (error is MusicoletImportException) {
                    context.getString(
                        when (error.reason) {
                            MusicoletImportFailure.CANNOT_OPEN -> R.string.musicolet_cannot_open
                            MusicoletImportFailure.EMPTY_FILE -> R.string.musicolet_empty_file
                            MusicoletImportFailure.INVALID_BACKUP -> R.string.musicolet_invalid_backup
                            MusicoletImportFailure.NO_PLAYLISTS -> R.string.musicolet_no_playlists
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
    val audioPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }
    val audioPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val source = pendingMusicoletBackupUri?.let { runCatching { Uri.parse(it) }.getOrNull() }
        pendingMusicoletBackupUri = null
        if (!granted) {
            Toast.makeText(
                context,
                context.getString(R.string.musicolet_audio_permission_denied),
                Toast.LENGTH_LONG,
            ).show()
        }
        source?.let(::importMusicoletBackup)
    }
    val musicoletBackupPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { source ->
        if (source == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                source,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
        if (ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED) {
            importMusicoletBackup(source)
        } else {
            pendingMusicoletBackupUri = source.toString()
            audioPermissionLauncher.launch(audioPermission)
        }
    }
    var showListenBrainzTokenDialog by remember { mutableStateOf(false) }
    var showLastfmLoginDialog by remember { mutableStateOf(false) }
    var showResonanceLoginDialog by remember { mutableStateOf(false) }
    var showDiscordAccountDialog by remember { mutableStateOf(false) }
    val scrobbleScope = rememberCoroutineScope()
    val settingsScope = rememberCoroutineScope()
    val startPlamoModelDownload: () -> Unit = {
        plamoDownloadCanceled = false
        plamoDownloadPercent = 0
        settingsScope.launch {
            try {
                PlamoLyricsTranslation.download(context) { received, total ->
                    plamoDownloadPercent = if (total > 0L) (received * 100L / total).toInt().coerceIn(0, 100) else 0
                }
                plamoModelPresent = true
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                if (!plamoDownloadCanceled) {
                    Toast.makeText(context, R.string.lyrics_translation_plamo_download_failed, Toast.LENGTH_LONG).show()
                }
            } finally {
                plamoModelPresent = PlamoLyricsTranslation.hasDownloadedModel(context)
                plamoPartialBytes = PlamoLyricsTranslation.downloadPartialBytes(context)
                plamoDownloadPercent = -1
                plamoDownloadCanceled = false
            }
        }
    }
    val cancelPlamoModelDownload: () -> Unit = {
        plamoDownloadCanceled = true
        PlamoLyricsTranslation.cancelDownload()
    }
    val deletePlamoModelData: () -> Unit = {
        deletingPlamoModel = true
        settingsScope.launch {
            try {
                PlamoLyricsTranslation.deleteModel(context)
                plamoModelPresent = false
                plamoPartialBytes = 0L
                showPlamoModelDialog = false
                Toast.makeText(context, R.string.lyrics_translation_plamo_delete_success, Toast.LENGTH_SHORT).show()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                Toast.makeText(context, R.string.lyrics_translation_plamo_delete_failed, Toast.LENGTH_LONG).show()
            } finally {
                deletingPlamoModel = false
            }
        }
    }

    val version = remember(context) {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: "1.0"
    }
    val settingsActionSearchEntries = listOf(
        SettingsSearchEntry(
            title = stringResource(R.string.play_cue_sheet),
            subtitle = stringResource(R.string.play_cue_sheet_subtitle),
            keywords = listOf("CUE", "sheet", "cue sheet", "CUEシート", "再生"),
            activate = {
                cuePicker.launch(arrayOf("application/x-cue", "text/plain", "application/octet-stream", "*/*"))
            },
        ),
        SettingsSearchEntry(
            title = stringResource(R.string.import_m3u_playlist),
            subtitle = stringResource(R.string.import_m3u_subtitle),
            keywords = listOf("M3U", "M3U8", "playlist", "プレイリスト", "取り込み"),
            activate = {
                m3uPicker.launch(
                    arrayOf(
                        "audio/x-mpegurl",
                        "application/vnd.apple.mpegurl",
                        "application/x-mpegurl",
                        "audio/mpegurl",
                        "text/plain",
                        "application/octet-stream",
                        "*/*",
                    ),
                )
            },
        ),
        SettingsSearchEntry(
            title = stringResource(R.string.lyrics_ctc_model_delete),
            subtitle = stringResource(R.string.lyrics_ctc_model_delete_subtitle),
            keywords = stringResource(R.string.lyrics_ctc_model_search_keywords).split(' '),
            enabled = ctcModelFilesPresent,
            activate = { showDeleteCtcModelDialog = true },
        ),
        SettingsSearchEntry(
            title = stringResource(R.string.lyrics_translation_plamo_model),
            subtitle = when {
                plamoModelPresent -> stringResource(R.string.lyrics_translation_plamo_ready)
                plamoPartialBytes > 0L -> stringResource(
                    R.string.lyrics_translation_plamo_partial_available,
                    android.text.format.Formatter.formatShortFileSize(context, plamoPartialBytes),
                )
                else -> stringResource(R.string.lyrics_translation_plamo_model_subtitle)
            },
            keywords = stringResource(R.string.lyrics_translation_plamo_search_keywords).split(' '),
            enabled = plamoModelPresent || plamoPartialBytes > 0L || PlamoLyricsTranslation.canDownload(context) || plamoDownloadPercent >= 0,
            activate = { showPlamoModelDialog = true },
        ),
        SettingsSearchEntry(
            title = stringResource(R.string.import_musicolet_backup),
            subtitle = stringResource(R.string.import_musicolet_backup_subtitle),
            keywords = listOf("Musicolet", "backup", "バックアップ", "プレイリスト", "ZIP"),
            activate = {
                musicoletBackupPicker.launch(
                    arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream", "*/*"),
                )
            },
        ),
        SettingsSearchEntry(
            title = stringResource(R.string.manage_playlist_order),
            subtitle = stringResource(R.string.manage_playlist_order_subtitle),
            keywords = listOf("playlist", "order", "並び替え", "プレイリスト"),
            activate = { showPlaylistOrderDialog = true },
        ),
        SettingsSearchEntry(
            title = stringResource(R.string.lyrics_sources),
            subtitle = lyricsSourceOrder
                .filter { it in lyricsSources }
                .joinToString(", ") { it.label }
                .ifEmpty { stringResource(R.string.no_lyrics_sources_enabled) },
            keywords = listOf("lyrics", "source", "歌詞", "検索元"),
            activate = { onLyricsSources() },
        ),
        SettingsSearchEntry(
            title = stringResource(R.string.preload_album_art_now),
            subtitle = stringResource(R.string.preload_album_art_now_subtitle),
            keywords = listOf("artwork", "preload", "先読み", "アルバムアート"),
            activate = { onPreloadArtworkNow() },
        ),
        SettingsSearchEntry(
            title = stringResource(R.string.startup_tab),
            subtitle = stringResource(R.string.startup_tab_subtitle),
            keywords = listOf("startup", "起動", "tab", "タブ"),
            activate = {
                settingsSearchQuery = ""
                showStartupTabPicker = true
            },
        ),
        SettingsSearchEntry(
            title = stringResource(R.string.export_data),
            subtitle = stringResource(R.string.export_data_subtitle),
            keywords = listOf("backup", "export", "バックアップ", "書き出し"),
            activate = {
                pendingExportUri = null
                backupPasswordInput = ""
                backupPasswordConfirmation = ""
                backupPasswordError = null
                showBackupPasswordDialog = true
            },
        ),
        SettingsSearchEntry(
            title = stringResource(R.string.import_data),
            subtitle = stringResource(R.string.import_data_subtitle),
            keywords = listOf("backup", "restore", "import", "バックアップ", "復元"),
            activate = { confirmImport = true },
        ),
        SettingsSearchEntry(
            title = stringResource(R.string.periodic_backup_title),
            subtitle = stringResource(R.string.periodic_backup_description),
            keywords = listOf("periodic backup", "sync", "定期バックアップ", "自動バックアップ", "同期"),
            activate = {
                settingsSearchQuery = ""
                showPeriodicBackupSettings = true
            },
        ),
        SettingsSearchEntry(
            title = stringResource(R.string.replay),
            subtitle = stringResource(R.string.replay_subtitle),
            keywords = listOf("replay", "yearly summary", "再生まとめ", "年間まとめ", "リプレイ"),
            activate = onOpenReplay,
        ),
        SettingsSearchEntry(
            title = stringResource(R.string.app_language),
            subtitle = stringResource(R.string.language),
            keywords = listOf("language", "locale", "言語", "アプリの言語"),
            activate = onAppLanguage,
        ),
        SettingsSearchEntry(
            title = stringResource(R.string.clear_image_cache),
            subtitle = stringResource(R.string.clear_image_cache_subtitle),
            keywords = listOf("image cache", "artwork cache", "clear cache", "画像キャッシュ", "アルバムアート", "キャッシュ削除"),
            activate = {
                val loader = SingletonImageLoader.get(context)
                loader.memoryCache?.clear()
                loader.diskCache?.clear()
                Toast.makeText(context, context.getString(R.string.image_cache_cleared), Toast.LENGTH_SHORT).show()
            },
        ),
        SettingsSearchEntry(
            title = stringResource(R.string.music_folders),
            subtitle = stringResource(R.string.music_folders_subtitle),
            keywords = listOf("music folders", "folder management", "フォルダ管理", "音楽フォルダ"),
            activate = { showManageFoldersSheet = true },
        ),
        SettingsSearchEntry(
            title = stringResource(R.string.home_excluded_folders),
            subtitle = stringResource(R.string.home_excluded_folders_subtitle),
            keywords = listOf("home", "recommendations", "exclude folder", "folder filter", "ホーム", "おすすめ", "除外", "フォルダー"),
            activate = { showHomeExcludedFoldersSheet = true },
        ),
        SettingsSearchEntry(
            title = stringResource(R.string.refresh_rate),
            subtitle = stringResource(R.string.high_performance_subtitle),
            keywords = listOf("refresh rate", "display hz", "リフレッシュレート", "画面更新"),
            valueLabel = "${selectedPerformanceRefreshRate} Hz",
            enabled = highPerformanceMode && supportedRefreshRates.size > 1,
            activate = {
                if (supportedRefreshRates.isNotEmpty()) {
                    val current = supportedRefreshRates.indexOf(selectedPerformanceRefreshRate).coerceAtLeast(0)
                    AppSettings.setPerformanceRefreshRate(supportedRefreshRates[(current + 1) % supportedRefreshRates.size])
                }
            },
        ),
        SettingsSearchEntry(
            title = stringResource(R.string.clear_theme_image),
            subtitle = stringResource(R.string.choose_theme_image_subtitle),
            keywords = listOf("theme image", "wallpaper", "background", "remove", "テーマ画像", "壁紙", "背景画像", "削除"),
            enabled = !customThemeImageUri.isNullOrBlank(),
            activate = {
                customThemeImageUri?.let { value ->
                    runCatching {
                        context.contentResolver.releasePersistableUriPermission(
                            Uri.parse(value),
                            Intent.FLAG_GRANT_READ_URI_PERMISSION,
                        )
                    }
                }
                AppSettings.setCustomThemeImageUri(null)
                if (theme == ThemeMode.CUSTOM_IMAGE) AppSettings.setThemeMode(ThemeMode.DARK)
            },
        ),
    ).let { entries ->
        if (context.packageName.endsWith(".nointernet")) entries else entries +
            musicServerSearchEntry { showMusicServersSheet = true }
    }

    Box(modifier = modifier.fillMaxSize()) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(settingsScrollState)
            .padding(contentPadding),
    ) {
        val selectedCategoryPage = SettingsSearchCategory.entries.firstOrNull {
            it.name == selectedSettingsCategory
        }
        val showBitChordCategoryPage = settingsHierarchicalNavigation &&
            settingsBitChordCategoryStyle && settingsSearchQuery.isBlank() && selectedCategoryPage != null
        val originalDeveloperLabel = stringResource(R.string.original_developer)
        Text(
            text = stringResource(
                if (showBitChordCategoryPage) selectedCategoryPage!!.titleRes else R.string.settings,
            ),
            style = MaterialTheme.typography.displayLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 14.dp),
        )

        if (!showBitChordCategoryPage) SettingsGroup(header = stringResource(R.string.settings_categories)) {
            SettingsRow(
                icon = Icons.Rounded.Tune,
                title = stringResource(R.string.settings_hierarchical_navigation),
                subtitle = stringResource(R.string.settings_hierarchical_navigation_subtitle),
                trailing = {
                    Switch(
                        checked = settingsHierarchicalNavigation,
                        onCheckedChange = AppSettings::setSettingsHierarchicalNavigation,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = { AppSettings.setSettingsHierarchicalNavigation(!settingsHierarchicalNavigation) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.AutoAwesome,
                title = stringResource(R.string.settings_bitchord_category_style),
                subtitle = stringResource(R.string.settings_bitchord_category_style_subtitle),
                enabled = settingsHierarchicalNavigation,
                trailing = {
                    Switch(
                        checked = settingsBitChordCategoryStyle,
                        onCheckedChange = AppSettings::setSettingsBitChordCategoryStyle,
                        enabled = settingsHierarchicalNavigation,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = {
                    if (settingsHierarchicalNavigation) {
                        AppSettings.setSettingsBitChordCategoryStyle(!settingsBitChordCategoryStyle)
                    }
                },
            )
        }

        if (!showBitChordCategoryPage) {
            LocalSearchField(
                query = settingsSearchQuery,
                onQueryChange = { settingsSearchQuery = it },
                onSearch = {},
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                placeholder = stringResource(R.string.search_settings),
            )
        }

        val wearSearchEntry = if (WatchInstaller.available(context)) {
                listOf(
                    SettingsSearchEntry(
                        title = stringResource(R.string.wear_os_section),
                        subtitle = stringResource(R.string.wear_os_page_title),
                        keywords = listOf("wear", "watch", "wear os", "galaxy watch", "pixel watch", "ウォッチ", "時計"),
                        activate = onWearOs,
                    ),
                )
            } else {
                emptyList()
            }
        val fontResetSearchEntry = if (customFontPath.isNotEmpty()) {
            listOf(
                SettingsSearchEntry(
                    title = stringResource(R.string.font_reset),
                    subtitle = "",
                    keywords = listOf("font", "reset", "restore", "default", "フォント", "標準", "初期化", "戻す"),
                    activate = { com.music.bitchord.ui.theme.CustomFont.reset(context) },
                ),
            )
        } else emptyList()
        val volumeHandoffPermissionSearchEntry = if (
            volumeHandoff && !volumeHandoffBluetoothGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        ) {
            listOf(
                SettingsSearchEntry(
                    title = stringResource(R.string.volume_handoff_bluetooth),
                    subtitle = stringResource(R.string.volume_handoff_bluetooth_subtitle),
                    keywords = listOf("volume", "bluetooth", "permission", "nearby devices", "音量", "Bluetooth", "権限", "付近のデバイス"),
                    activate = {
                        volumeHandoffBluetoothPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                    },
                ),
            )
        } else emptyList()
        val scrobblingSearchEntries = listOf(
            SettingsSearchEntry(
                title = stringResource(R.string.lastfm_login),
                subtitle = if (lastfmSessionKey.isNotBlank()) lastfmUsername else stringResource(R.string.lastfm_login_description),
                keywords = listOf("Last.fm", "lastfm", "scrobble", "scrobbling", "connect", "ログイン", "連携", "スクロブル", "スクロブリング"),
                valueLabel = stringResource(if (lastfmSessionKey.isNotBlank()) R.string.connected else R.string.not_connected),
                activate = { showLastfmLoginDialog = true },
            ),
            SettingsSearchEntry(
                title = stringResource(R.string.scrobble_tracks),
                subtitle = stringResource(R.string.scrobble_tracks_subtitle),
                keywords = listOf("Last.fm", "lastfm", "scrobble", "scrobbling", "track", "送信", "再生履歴"),
                checked = lastfmScrobbleEnabled,
                enabled = lastfmSessionKey.isNotBlank(),
                activate = {
                    if (lastfmSessionKey.isBlank()) showLastfmLoginDialog = true
                    else {
                        if (!lastfmScrobbleEnabled) AppSettings.setLastfmEnabled(true)
                        AppSettings.setLastfmScrobbleEnabled(!lastfmScrobbleEnabled)
                    }
                },
            ),
            SettingsSearchEntry(
                title = stringResource(R.string.listenbrainz_token),
                subtitle = if (listenBrainzToken.isNotBlank()) stringResource(R.string.connected) else stringResource(R.string.listenbrainz_token_description),
                keywords = listOf("ListenBrainz", "listen brainz", "token", "scrobble", "スクロブル", "トークン", "連携"),
                valueLabel = stringResource(if (listenBrainzToken.isNotBlank()) R.string.connected else R.string.not_connected),
                activate = { showListenBrainzTokenDialog = true },
            ),
            SettingsSearchEntry(
                title = stringResource(R.string.listenbrainz_scrobbling_enabled),
                subtitle = stringResource(R.string.scrobbling_footer),
                keywords = listOf("ListenBrainz", "scrobble", "scrobbling", "enable", "送信", "スクロブル", "有効"),
                checked = listenBrainzEnabled,
                enabled = listenBrainzToken.isNotBlank(),
                activate = {
                    if (listenBrainzToken.isBlank()) showListenBrainzTokenDialog = true
                    else AppSettings.setListenBrainzEnabled(!listenBrainzEnabled)
                },
            ),
            SettingsSearchEntry(
                title = stringResource(R.string.resonance),
                subtitle = if (resonanceConfigured) resonanceUsername else stringResource(R.string.resonance_setup),
                keywords = listOf("Resonance", "scrobble", "scrobbling", "self-hosted", "スクロブル", "スクロブリング", "自前サーバー"),
                valueLabel = stringResource(if (resonanceConfigured) R.string.connected else R.string.not_connected),
                activate = { showResonanceLoginDialog = true },
            ),
            SettingsSearchEntry(
                title = stringResource(R.string.rich_presence),
                subtitle = stringResource(R.string.rich_presence_footer),
                keywords = listOf("Discord", "rich presence", "RPC", "current track", "Discord", "プレゼンス", "再生中", "曲名"),
                checked = discordRpcEnabled,
                activate = {
                    if (!discordRpcEnabled && discordToken.isBlank()) {
                        showDiscordAccountDialog = true
                    } else {
                        AppSettings.setDiscordRpcEnabled(!discordRpcEnabled)
                    }
                },
            ),
            SettingsSearchEntry(
                title = stringResource(R.string.discord_account),
                subtitle = if (discordToken.isBlank()) {
                    stringResource(R.string.tap_to_sign_in_discord)
                } else if (discordUsername.isNotBlank()) {
                    discordUsername
                } else {
                    stringResource(R.string.connected)
                },
                keywords = listOf("Discord", "account", "register", "sign in", "login", "token", "アカウント", "登録", "ログイン", "連携"),
                valueLabel = stringResource(if (discordToken.isBlank()) R.string.not_connected else R.string.connected),
                activate = { showDiscordAccountDialog = true },
            ),
            SettingsSearchEntry(
                title = stringResource(R.string.lastfm_now_playing),
                subtitle = stringResource(R.string.lastfm_now_playing_subtitle),
                keywords = listOf("Last.fm", "lastfm", "now playing", "現在再生中", "プレゼンス"),
                checked = lastfmNowPlayingEnabled,
                enabled = lastfmSessionKey.isNotBlank() && lastfmScrobbleEnabled,
                activate = { AppSettings.setLastfmNowPlaying(!lastfmNowPlayingEnabled) },
            ),
        )
        val allFilesAccessSearchEntries = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            listOf(
                SettingsSearchEntry(
                    title = stringResource(R.string.all_files_access),
                    subtitle = stringResource(R.string.all_files_access_warning_body),
                    keywords = listOf("all files", "storage access", "manage external storage", "すべてのファイル", "全ファイル", "ストレージ権限"),
                    checked = allFilesAccessGranted,
                    activate = openAllFilesAccessSettings,
                ),
            )
        } else emptyList()
        val allSettingsSearchEntries = settingsSearchEntries + scrobblingSearchEntries + allFilesAccessSearchEntries +
            audioVisualizationSearchEntries(
                analogPeakEnabled = showAnalogDigitalPeakMeter,
                spectrumEnabled = showSpectrumAnalyzer,
                milkDropEnabled = milkDropVisualizerEnabled,
                onAnalogPeakClick = { setAudioVisualization(1, !showAnalogDigitalPeakMeter) },
                onSpectrumClick = { setAudioVisualization(2, !showSpectrumAnalyzer) },
                onMilkDropClick = { AppSettings.setMilkDropVisualizerEnabled(!milkDropVisualizerEnabled) },
            ) + listOf(
                liquidGlassLegacySearchEntry(liquidGlassLegacy),
            ) + masteringMeterSearchEntries(context) + fontResetSearchEntry +
            volumeHandoffPermissionSearchEntry + settingsActionSearchEntries + wearSearchEntry

        if (settingsSearchQuery.isNotBlank()) {
            val matches = allSettingsSearchEntries.filter { entry ->
                settingsSearchMatches(entry, settingsSearchQuery)
            }
            SettingsGroup(header = stringResource(R.string.settings_search_results)) {
                if (matches.isEmpty()) {
                    Text(
                        text = stringResource(R.string.settings_search_no_results),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                    )
                } else {
                    SettingsSearchEntryRows(matches)
                    val showPeakMeterPreview = matches.any {
                        it.title == context.getString(R.string.analog_digital_peak_meter)
                    }
                    val showSpectrumPreview = matches.any {
                        it.title == context.getString(R.string.spectrum_analyzer)
                    }
                    val showMilkDropPreview = matches.any {
                        it.title == context.getString(R.string.milkdrop_visualizer)
                    }
                    if (showPeakMeterPreview || showSpectrumPreview || showMilkDropPreview) {
                        AudioVisualizationPanel(
                            showPeakMeter = showPeakMeterPreview,
                            showSpectrum = showSpectrumPreview,
                            showMilkDrop = showMilkDropPreview,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                        )
                    }
                }
            }
        } else if (settingsHierarchicalNavigation) {
            SettingsCategoryNavigationPage(
                selectedCategory = selectedCategoryPage,
                entries = allSettingsSearchEntries,
                bitChordStyle = settingsBitChordCategoryStyle,
                onSelectCategory = { selectedSettingsCategory = it },
            )
        } else {
        val originalDeveloperLabel = stringResource(R.string.original_developer)

        SettingsGroup(header = stringResource(R.string.playback)) {
            SettingsRow(
                icon = BitChordIcons.RepeatTinque,
                title = stringResource(R.string.ab_repeat),
                subtitle = stringResource(R.string.ab_repeat_subtitle),
                trailing = {
                    Switch(
                        checked = abRepeatEnabled,
                        onCheckedChange = AppSettings::setAbRepeatEnabled,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = { AppSettings.setAbRepeatEnabled(!abRepeatEnabled) },
            )
            RowDivider()
            val scheduledPlaylistName = localPlaylists.firstOrNull { it.id == scheduledPlaylistSpec.playlistId }?.name
            SettingsRow(
                icon = Icons.Rounded.Alarm,
                title = stringResource(R.string.scheduled_playlist),
                subtitle = buildString {
                    append(stringResource(R.string.scheduled_playlist_subtitle))
                    scheduledPlaylistName?.let { append(" · ").append(it) }
                    append(" · %02d:%02d".format(scheduledPlaylistSpec.hour, scheduledPlaylistSpec.minute))
                },
                trailing = {
                    Switch(
                        checked = scheduledPlaylistSpec.enabled,
                        onCheckedChange = { enabled ->
                            if (enabled) showScheduledPlaylistDialog = true
                            else ScheduledPlaylistScheduler.save(context, scheduledPlaylistSpec.copy(enabled = false))
                        },
                    )
                },
                onClick = { showScheduledPlaylistDialog = true },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.Headphones,
                title = stringResource(R.string.headphone_burn_in),
                subtitle = stringResource(R.string.headphone_burn_in_subtitle),
                trailing = {
                    Switch(
                        checked = headphoneBurnInEnabled,
                        onCheckedChange = { enabled ->
                            if (!enabled) onStopHeadphoneBurnIn()
                            AppSettings.setHeadphoneBurnInEnabled(enabled)
                        },
                    )
                },
                onClick = { showHeadphoneBurnInDialog = true },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.Headphones,
                title = stringResource(R.string.external_media_control),
                subtitle = stringResource(R.string.external_media_control_subtitle),
                trailing = {
                    Switch(
                        checked = externalMediaAccessActive,
                        onCheckedChange = setExternalMediaControlWithPermission,
                    )
                },
                onClick = {
                    if (externalMediaAccessActive) onOpenServices()
                    else setExternalMediaControlWithPermission(true)
                },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.MusicNote,
                title = stringResource(R.string.spotify_integration),
                subtitle = stringResource(R.string.spotify_integration_subtitle),
                trailing = {
                    Switch(
                        checked = spotifyIntegrationEnabled,
                        onCheckedChange = setSpotifyIntegrationWithSetup,
                    )
                },
                onClick = {
                    if (spotifyIntegrationEnabled) onOpenServices()
                    else setSpotifyIntegrationWithSetup(true)
                },
            )
            RowDivider()
            ConnectSettingsRow(onOpenConnect)
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.GraphicEq,
                title = stringResource(R.string.output_precision),
                subtitleContent = {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = buildString {
                                append(outputStatus.sink)
                                append(" · ")
                                append(outputStatus.deviceName)
                                append(" · ")
                                append(AudioOutputStatus.encodingLabel(outputStatus))
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        sourceAudioStats?.sampleRateHz?.let { sourceRate ->
                            val appRate = outputStatus.actualSampleRateHz
                            Text(
                                text = if (appRate == null) {
                                    stringResource(R.string.audio_source_rate_only, sourceRate / 1000f)
                                } else if (sourceRate != appRate) {
                                    stringResource(R.string.audio_rate_conversion, sourceRate / 1000f, appRate / 1000f)
                                } else {
                                    stringResource(R.string.audio_rate_no_app_conversion, sourceRate / 1000f)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        outputStatus.audioTrackBufferSizeBytes?.let { bufferBytes ->
                            Text(
                                text = stringResource(R.string.audio_track_buffer_size, bufferBytes),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        AudioOutputStatus.estimatedTrackBufferDurationMs(outputStatus)?.let { durationMs ->
                            Text(
                                text = stringResource(R.string.audio_track_buffer_estimated_duration, durationMs),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = stringResource(
                                if (availableSystemAudioEffects.isEmpty()) R.string.audio_system_effects_unknown
                                else R.string.audio_system_effects_available,
                                availableSystemAudioEffects.takeIf { it.isNotEmpty() }
                                    ?.joinToString(", ")
                                    ?: "",
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = stringResource(R.string.audio_output_rate_caveat),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                        )
                    }
                },
            )
            SegmentedControl(
                options = OutputPcmMode.entries.map(OutputPcmMode::label),
                selectedIndex = OutputPcmMode.entries.indexOf(outputPcmMode),
                onSelect = { AppSettings.setOutputPcmMode(OutputPcmMode.entries[it]) },
                modifier = Modifier.padding(start = TEXT_INSET, end = ROW_INSET, bottom = 14.dp),
            )
            RowDivider()
            AudioFidelitySettingsCard(
                onClick = { showAudioFidelityDetails = true },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.GraphicEq,
                title = stringResource(R.string.bit_perfect_playback),
                subtitle = bitPerfectModeStatus,
                value = bitPerfectModeLabel,
                trailing = { Chevron() },
                onClick = { showBitPerfectModeDialog = true },
            )
            if (bitPerfectMode != BitPerfectMode.OFF) {
                RowDivider()
                SettingsRow(
                    icon = Icons.Rounded.GraphicEq,
                    title = stringResource(R.string.convert_for_limited_dac),
                    subtitle = stringResource(R.string.convert_for_limited_dac_subtitle),
                    trailing = {
                        Switch(
                            checked = convertForLimitedDac,
                            onCheckedChange = AppSettings::setConvertForLimitedDac,
                        )
                    },
                    onClick = { AppSettings.setConvertForLimitedDac(!convertForLimitedDac) },
                )
            }
            if (bitPerfectMode == BitPerfectMode.USB_DIRECT) {
                RowDivider()
                SettingsRow(
                    icon = Icons.AutoMirrored.Rounded.VolumeUp,
                    title = stringResource(R.string.usb_allow_fixed_volume),
                    subtitle = stringResource(R.string.usb_allow_fixed_volume_subtitle),
                    trailing = {
                        Switch(
                            checked = usbAllowFixedVolume,
                            onCheckedChange = { enabled ->
                                if (enabled) showFixedVolumeConfirmation = true
                                else AppSettings.setUsbAllowFixedVolume(false)
                            },
                        )
                    },
                    onClick = {
                        if (usbAllowFixedVolume) AppSettings.setUsbAllowFixedVolume(false)
                        else showFixedVolumeConfirmation = true
                    },
                )
            }
            RowDivider()
            SettingsSubRow(
                title = stringResource(R.string.prefer_usb_dac),
                checked = preferUsbDac,
                onCheckedChange = AppSettings::setPreferUsbDac,
                badge = stringResource(R.string.connected).takeIf { outputStatus.isUsb },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.Headphones,
                title = stringResource(R.string.speaker_playback_allowed),
                subtitle = stringResource(R.string.speaker_playback_allowed_subtitle),
                trailing = {
                    Switch(
                        checked = speakerPlaybackAllowed,
                        onCheckedChange = AppSettings::setSpeakerPlaybackAllowed,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = { AppSettings.setSpeakerPlaybackAllowed(!speakerPlaybackAllowed) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.Headphones,
                title = stringResource(R.string.auto_play_on_headphone_connect),
                subtitle = stringResource(R.string.auto_play_on_headphone_connect_subtitle),
                trailing = {
                    Switch(
                        checked = autoPlayOnHeadphoneConnect,
                        onCheckedChange = AppSettings::setAutoPlayOnHeadphoneConnect,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = { AppSettings.setAutoPlayOnHeadphoneConnect(!autoPlayOnHeadphoneConnect) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.Headphones,
                title = stringResource(R.string.bluetooth_button_action),
                subtitle = stringResource(R.string.bluetooth_button_action_subtitle),
                trailing = { Text(bluetoothButtonAction.localizedLabel()) },
                onClick = {
                    val next = (BluetoothButtonAction.entries.indexOf(bluetoothButtonAction) + 1) % BluetoothButtonAction.entries.size
                    AppSettings.setBluetoothButtonAction(BluetoothButtonAction.entries[next])
                },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.AutoMirrored.Rounded.VolumeOff,
                title = stringResource(R.string.skip_silence),
                subtitle = stringResource(R.string.skip_silence_subtitle),
                trailing = {
                    Switch(
                        checked = skipSilence,
                        onCheckedChange = AppSettings::setSkipSilence,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = { AppSettings.setSkipSilence(!skipSilence) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.AutoMirrored.Rounded.VolumeUp,
                title = stringResource(R.string.loudness_normalization),
                subtitle = stringResource(R.string.loudness_normalization_subtitle),
                trailing = {
                    Switch(
                        checked = loudnessNormalization,
                        onCheckedChange = AppSettings::setLoudnessNormalization,
                    )
                },
                onClick = { AppSettings.setLoudnessNormalization(!loudnessNormalization) },
            )
            if (loudnessNormalization) {
                SettingsSubRow(
                    title = stringResource(R.string.loudness_off_on_speaker),
                    subtitle = stringResource(R.string.loudness_off_on_speaker_subtitle),
                    checked = loudnessOffOnSpeaker,
                    onCheckedChange = AppSettings::setLoudnessOffOnSpeaker,
                )
            }
            RowDivider()
            SettingsRow(
                icon = Icons.AutoMirrored.Rounded.VolumeUp,
                title = stringResource(R.string.volume_boost),
                subtitle = stringResource(R.string.volume_boost_subtitle),
                trailing = {
                    Switch(
                        checked = volumeBoostEnabled,
                        onCheckedChange = AppSettings::setVolumeBoostEnabled,
                    )
                },
                onClick = { AppSettings.setVolumeBoostEnabled(!volumeBoostEnabled) },
            )
            if (volumeBoostEnabled) {
                SettingsRow(
                    icon = Icons.Rounded.Tune,
                    title = stringResource(R.string.volume_boost),
                    trailing = {
                        Text(
                            text = stringResource(R.string.volume_boost_value, volumeBoostDb),
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    },
                )
                Slider(
                    value = volumeBoostDb,
                    onValueChange = AppSettings::setVolumeBoostDb,
                    valueRange = 0f..12f,
                    modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 14.dp),
                )
            }
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.AutoAwesome,
                title = stringResource(R.string.automix),
                subtitle = stringResource(if (smartFade) R.string.automix_enabled_subtitle else R.string.automix_disabled_subtitle),
                trailing = {
                    Switch(
                        checked = smartFade,
                        onCheckedChange = AppSettings::setSmartFadeEnabled,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = { AppSettings.setSmartFadeEnabled(!smartFade) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.Tune,
                title = stringResource(R.string.automix_performance),
                subtitle = stringResource(R.string.automix_performance_subtitle),
                value = automixPerformance.localizedLabel(),
                onClick = { showAutomixPerformanceSheet = true },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.GraphicEq,
                title = stringResource(R.string.vocal_separation),
                subtitle = stringResource(R.string.vocal_separation_subtitle),
                trailing = {
                    Switch(
                        checked = vocalSeparationEnabled,
                        onCheckedChange = AppSettings::setVocalSeparationEnabled,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = { AppSettings.setVocalSeparationEnabled(!vocalSeparationEnabled) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.GraphicEq,
                title = stringResource(R.string.karaoke_center_cancellation),
                subtitle = stringResource(R.string.karaoke_center_cancellation_subtitle),
                trailing = {
                    Switch(
                        checked = karaokeCenterCancellationEnabled,
                        onCheckedChange = AppSettings::setKaraokeCenterCancellationEnabled,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = {
                    AppSettings.setKaraokeCenterCancellationEnabled(!karaokeCenterCancellationEnabled)
                },
            )
            if (karaokeCenterCancellationEnabled) {
                SettingsRow(
                    icon = Icons.Rounded.Tune,
                    title = stringResource(R.string.karaoke_vocal_reduction),
                    value = stringResource(R.string.karaoke_reduction_value, karaokeVocalReductionPercent),
                )
                Slider(
                    value = karaokeVocalReductionPercent.toFloat(),
                    onValueChange = { AppSettings.setKaraokeVocalReductionPercent(it.roundToInt()) },
                    steps = 99,
                    valueRange = 0f..100f,
                    modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 14.dp),
                )
                SettingsRow(
                    icon = Icons.Rounded.Piano,
                    title = stringResource(R.string.karaoke_instrument_level),
                    value = stringResource(R.string.karaoke_reduction_value, karaokeInstrumentLevelPercent),
                )
                Slider(
                    value = karaokeInstrumentLevelPercent.toFloat(),
                    onValueChange = { AppSettings.setKaraokeInstrumentLevelPercent(it.roundToInt()) },
                    steps = 99,
                    valueRange = 0f..100f,
                    modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 14.dp),
                )
            }
            if (!smartFade) {
                RowDivider()
                SettingsRow(
                    icon = Icons.Rounded.FastForward,
                    title = stringResource(R.string.crossfade),
                    subtitle = stringResource(R.string.crossfade_subtitle),
                    value = if (crossfadeDurationMs == 0) stringResource(R.string.off)
                        else stringResource(R.string.crossfade_value_precise, formatCrossfadeSeconds(crossfadeDurationMs)),
                )
                Slider(
                    value = crossfadeSliderIndex.toFloat(),
                    onValueChange = { AppSettings.setCrossfadeFromSlider(it.roundToInt()) },
                    steps = crossfadeOptions.size - 2,
                    valueRange = 0f..crossfadeOptions.lastIndex.toFloat(),
                    modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 14.dp),
                )
            }
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.GraphicEq,
                title = stringResource(R.string.audio_offload),
                subtitle = stringResource(
                    when {
                        crossfadeDurationMs > 0 || smartFade -> R.string.audio_offload_disabled_by_transition
                        pioneerMsrEnabled && pioneerMsrAvailable -> R.string.audio_offload_disabled_by_msr
                        dseeHxEnabled -> R.string.audio_offload_disabled_by_dsee
                        darPcmUpsamplingEnabled -> R.string.audio_offload_disabled_by_dsp
                        else -> R.string.audio_offload_subtitle
                    },
                ),
                enabled = crossfadeDurationMs == 0 && !smartFade && !darPcmUpsamplingEnabled && !dseeHxEnabled && !(pioneerMsrEnabled && pioneerMsrAvailable),
                trailing = {
                    Switch(
                        checked = audioOffloadEnabled && crossfadeDurationMs == 0 && !smartFade && !darPcmUpsamplingEnabled && !dseeHxEnabled && !(pioneerMsrEnabled && pioneerMsrAvailable),
                        onCheckedChange = { enabled ->
                            if (crossfadeDurationMs == 0 && !smartFade && !darPcmUpsamplingEnabled && !dseeHxEnabled && !(pioneerMsrEnabled && pioneerMsrAvailable)) AppSettings.setAudioOffloadEnabled(enabled)
                        },
                        enabled = crossfadeDurationMs == 0 && !smartFade && !darPcmUpsamplingEnabled && !dseeHxEnabled && !(pioneerMsrEnabled && pioneerMsrAvailable),
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = {
                    if (crossfadeDurationMs == 0 && !smartFade && !darPcmUpsamplingEnabled && !dseeHxEnabled && !(pioneerMsrEnabled && pioneerMsrAvailable)) AppSettings.setAudioOffloadEnabled(!audioOffloadEnabled)
                },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.GraphicEq,
                title = stringResource(R.string.dar_pcm_upsampling),
                subtitle = stringResource(R.string.dar_pcm_upsampling_subtitle),
                trailing = {
                    Switch(
                        checked = darPcmUpsamplingEnabled,
                        onCheckedChange = AppSettings::setDarPcmUpsamplingEnabled,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = { AppSettings.setDarPcmUpsamplingEnabled(!darPcmUpsamplingEnabled) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.GraphicEq,
                title = stringResource(R.string.pioneer_msr),
                subtitle = stringResource(
                    when {
                        !pioneerMsrDeviceSupported -> R.string.pioneer_msr_unavailable
                        !pioneerMsrLibraryAvailable -> R.string.pioneer_msr_library_missing
                        else -> R.string.pioneer_msr_subtitle
                    },
                ),
                enabled = pioneerMsrAvailable,
                trailing = {
                    Switch(
                        checked = pioneerMsrEnabled && pioneerMsrAvailable,
                        onCheckedChange = { checked -> if (pioneerMsrAvailable) AppSettings.setPioneerMsrEnabled(checked) },
                        enabled = pioneerMsrAvailable,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = { if (pioneerMsrAvailable) AppSettings.setPioneerMsrEnabled(!pioneerMsrEnabled) },
            )
            RowDivider()
            PioneerMsrLibraryRow(deviceSupported = pioneerMsrDeviceSupported)
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.GraphicEq,
                title = stringResource(R.string.sony_dsee_hx),
                subtitle = stringResource(R.string.sony_dsee_hx_subtitle),
                trailing = {
                    Switch(
                        checked = dseeHxEnabled,
                        onCheckedChange = AppSettings::setDseeHxEnabled,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = { AppSettings.setDseeHxEnabled(!dseeHxEnabled) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.GraphicEq,
                title = stringResource(R.string.dsd_playback_pcm),
                subtitle = stringResource(R.string.dsd_playback_pcm_subtitle),
                trailing = {
                    Switch(
                        checked = dsdPlaybackEnabled,
                        onCheckedChange = AppSettings::setDsdPlaybackEnabled,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = { AppSettings.setDsdPlaybackEnabled(!dsdPlaybackEnabled) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.GraphicEq,
                title = stringResource(R.string.ffmpeg_unsupported_audio_transcode),
                subtitle = stringResource(R.string.ffmpeg_unsupported_audio_transcode_subtitle),
                trailing = {
                    Switch(
                        checked = ffmpegUnsupportedAudioTranscodeEnabled,
                        onCheckedChange = AppSettings::setFfmpegUnsupportedAudioTranscodeEnabled,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = {
                    AppSettings.setFfmpegUnsupportedAudioTranscodeEnabled(!ffmpegUnsupportedAudioTranscodeEnabled)
                },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.SurroundSound,
                title = stringResource(R.string.dolby_atmos),
                subtitle = stringResource(R.string.dolby_atmos_subtitle),
                trailing = {
                    Switch(
                        checked = dolbyAtmos,
                        onCheckedChange = AppSettings::setDolbyAtmos,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = { AppSettings.setDolbyAtmos(!dolbyAtmos) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.GraphicEq,
                title = stringResource(R.string.resampler_cutoff),
                subtitle = stringResource(R.string.resampler_cutoff_subtitle),
                trailing = {
                    Switch(
                        checked = resamplerCutoffHz > 0,
                        onCheckedChange = { enabled ->
                            AppSettings.setResamplerCutoffHz(if (enabled) 20_000 else 0)
                        },
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = {
                    AppSettings.setResamplerCutoffHz(if (resamplerCutoffHz > 0) 0 else 20_000)
                },
            )
            if (resamplerCutoffHz > 0) {
                SettingsRow(
                    icon = Icons.Rounded.Tune,
                    title = stringResource(R.string.resampler_cutoff),
                    trailing = {
                        Text(
                            text = stringResource(R.string.resampler_cutoff_value, resamplerCutoffHz),
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    },
                )
                Slider(
                    value = resamplerCutoffHz.toFloat(),
                    onValueChange = { AppSettings.setResamplerCutoffHz(it.roundToInt()) },
                    steps = 13,
                    valueRange = 8_000f..22_000f,
                    modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 14.dp),
                )
            }
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.Headphones,
                title = stringResource(R.string.audio_focus_level),
                subtitle = stringResource(R.string.audio_focus_level_subtitle),
                trailing = {
                    Text(
                        text = audioFocusLevel.toString(),
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelLarge,
                    )
                },
            )
            Slider(
                value = audioFocusLevel.toFloat(),
                onValueChange = { AppSettings.setAudioFocusLevel(it.roundToInt()) },
                steps = 3,
                valueRange = 0f..4f,
                modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 14.dp),
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.FastForward,
                title = stringResource(R.string.double_tap_to_seek),
                subtitle = stringResource(R.string.double_tap_to_seek_subtitle),
                trailing = {
                    Switch(
                        checked = doubleTapToSeek,
                        onCheckedChange = AppSettings::setDoubleTapToSeek,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = { AppSettings.setDoubleTapToSeek(!doubleTapToSeek) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.ArrowDownward,
                title = stringResource(R.string.player_gestures_enabled),
                subtitle = stringResource(R.string.player_gestures_enabled_subtitle),
                trailing = {
                    Switch(
                        checked = playerGesturesEnabled,
                        onCheckedChange = AppSettings::setPlayerGesturesEnabled,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = { AppSettings.setPlayerGesturesEnabled(!playerGesturesEnabled) },
            )
            if (playerGesturesEnabled) {
                RowDivider()
                SettingsRow(
                    icon = Icons.Rounded.ArrowDownward,
                    title = stringResource(R.string.player_swipe_up_action),
                    subtitle = stringResource(R.string.player_swipe_up_action_subtitle),
                    value = stringResource(when (playerSwipeUpAction) {
                        "QUEUE" -> R.string.player_swipe_up_queue
                        "NONE" -> R.string.player_swipe_up_none
                        else -> R.string.player_swipe_up_lyrics
                    }),
                    onClick = {
                        val next = when (playerSwipeUpAction) {
                            "LYRICS" -> "QUEUE"
                            "QUEUE" -> "NONE"
                            else -> "LYRICS"
                        }
                        AppSettings.setPlayerSwipeUpAction(next)
                    },
                )
            }
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.FastForward,
                title = stringResource(R.string.seek_interval),
                subtitle = stringResource(R.string.seek_interval_subtitle),
                trailing = {
                    Text(
                        text = stringResource(R.string.seek_interval_value, seekIntervalSeconds),
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelLarge,
                    )
                },
            )
            Slider(
                value = seekIntervalSeconds.toFloat(),
                onValueChange = { AppSettings.setSeekIntervalSeconds(it.roundToInt()) },
                steps = 58,
                valueRange = 1f..60f,
                modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 14.dp),
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.Shuffle,
                title = stringResource(R.string.weighted_shuffle),
                subtitle = stringResource(R.string.weighted_shuffle_subtitle),
                trailing = {
                    Switch(
                        checked = weightedShuffleEnabled,
                        onCheckedChange = AppSettings::setWeightedShuffleEnabled,
                    )
                },
                onClick = { AppSettings.setWeightedShuffleEnabled(!weightedShuffleEnabled) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.History,
                title = stringResource(R.string.recent_play_threshold),
                subtitle = stringResource(R.string.recent_play_threshold_subtitle),
                trailing = {
                    Text(
                        text = stringResource(R.string.recent_play_threshold_value, recentlyPlayedThresholdSeconds),
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelLarge,
                    )
                },
            )
            Slider(
                value = recentlyPlayedThresholdSeconds.toFloat(),
                onValueChange = { AppSettings.setRecentlyPlayedThresholdSeconds(it.roundToInt()) },
                valueRange = 0f..AppSettings.MAX_RECENT_PLAY_THRESHOLD_SECONDS.toFloat(),
                modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 14.dp),
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.FastForward,
                title = stringResource(R.string.seek_button_mode),
                subtitle = stringResource(R.string.seek_button_mode_subtitle),
            )
            SegmentedControl(
                options = listOf(
                    stringResource(R.string.seek_buttons_off),
                    stringResource(R.string.seek_buttons_always),
                    stringResource(R.string.seek_buttons_long_tracks),
                ),
                selectedIndex = SeekButtonMode.entries.indexOf(seekButtonMode),
                onSelect = { AppSettings.setSeekButtonMode(SeekButtonMode.entries[it]) },
                modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 14.dp),
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.SwapHoriz,
                title = stringResource(R.string.seek_buttons_inside_track_controls),
                subtitle = stringResource(R.string.seek_buttons_inside_track_controls_subtitle),
                trailing = {
                    Switch(
                        checked = seekButtonsInsideTrackControls,
                        onCheckedChange = AppSettings::setSeekButtonsInsideTrackControls,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = {
                    AppSettings.setSeekButtonsInsideTrackControls(!seekButtonsInsideTrackControls)
                },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.AutoMirrored.Rounded.QueueMusic,
                title = stringResource(R.string.transport_left_action),
                subtitle = stringResource(R.string.transport_side_action_subtitle),
                value = transportLeftAction.localizedLabel(),
                onClick = { transportActionSlot = "left" },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.AutoMirrored.Rounded.QueueMusic,
                title = stringResource(R.string.transport_right_action),
                subtitle = stringResource(R.string.transport_side_action_subtitle),
                value = transportRightAction.localizedLabel(),
                onClick = { transportActionSlot = "right" },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.Schedule,
                title = stringResource(R.string.show_track_duration_instead_of_remaining),
                subtitle = stringResource(R.string.show_track_duration_instead_of_remaining_subtitle),
                trailing = {
                    Switch(
                        checked = showTrackDurationInsteadOfRemaining,
                        onCheckedChange = AppSettings::setShowTrackDurationInsteadOfRemaining,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = {
                    AppSettings.setShowTrackDurationInsteadOfRemaining(!showTrackDurationInsteadOfRemaining)
                },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.VisibilityOff,
                title = stringResource(R.string.hide_seek_button_labels),
                subtitle = stringResource(R.string.hide_seek_button_labels_subtitle),
                trailing = {
                    Switch(
                        checked = hideSeekButtonLabels,
                        onCheckedChange = AppSettings::setHideSeekButtonLabels,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = { AppSettings.setHideSeekButtonLabels(!hideSeekButtonLabels) },
            )
            RowDivider()
            PlaybackAudioProcessingSettingsRows(
                onOpenEqualizer = { showEqualizerSheet = true },
            )
            SettingsRow(
                icon = Icons.Rounded.GraphicEq,
                title = stringResource(R.string.popup_external_audio_player),
                subtitle = stringResource(R.string.popup_external_audio_player_subtitle),
                trailing = {
                    Switch(
                        checked = popupExternalAudioPlayer,
                        onCheckedChange = setPopupExternalAudioPlayerWithPermission,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = {
                    setPopupExternalAudioPlayerWithPermission(!popupExternalAudioPlayer)
                },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.History,
                title = stringResource(R.string.restart_queue_when_ended),
                subtitle = stringResource(R.string.restart_queue_when_ended_subtitle),
                trailing = {
                    Switch(
                        checked = restartQueueWhenEnded,
                        onCheckedChange = AppSettings::setRestartQueueWhenEnded,
                    )
                },
                onClick = { AppSettings.setRestartQueueWhenEnded(!restartQueueWhenEnded) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.History,
                title = stringResource(R.string.advance_queue_when_repeat_off),
                subtitle = stringResource(R.string.advance_queue_when_repeat_off_subtitle),
                trailing = {
                    Switch(
                        checked = advanceQueueWhenRepeatOff,
                        onCheckedChange = AppSettings::setAdvanceQueueWhenRepeatOff,
                    )
                },
                onClick = {
                    AppSettings.setAdvanceQueueWhenRepeatOff(!advanceQueueWhenRepeatOff)
                },
            )
            RowDivider()
            SettingsRow(
                icon = com.music.bitchord.ui.icons.BitChordIcons.Infinity,
                title = stringResource(R.string.autoplay),
                subtitle = stringResource(R.string.autoplay_settings_subtitle),
                value = stringResource(
                    when (autoplaySource) {
                        com.music.bitchord.data.settings.AutoplaySource.OFF -> R.string.autoplay_source_off
                        com.music.bitchord.data.settings.AutoplaySource.YOUTUBE_MUSIC -> R.string.autoplay_source_youtube_music
                        com.music.bitchord.data.settings.AutoplaySource.DEVICE -> R.string.autoplay_source_device
                    },
                ),
            )
            SegmentedControl(
                options = listOf(
                    stringResource(R.string.autoplay_source_off),
                    stringResource(R.string.autoplay_source_youtube_music),
                    stringResource(R.string.autoplay_source_device),
                ),
                selectedIndex = com.music.bitchord.data.settings.AutoplaySource.entries.indexOf(autoplaySource),
                onSelect = { AppSettings.setAutoplaySource(com.music.bitchord.data.settings.AutoplaySource.entries[it]) },
                modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 14.dp),
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.VisibilityOff,
                title = stringResource(R.string.hide_autoplay_queue_section),
                subtitle = stringResource(R.string.hide_autoplay_queue_section_subtitle),
                trailing = {
                    Switch(
                        checked = hideAutoPlayQueueSection,
                        onCheckedChange = AppSettings::setHideAutoPlayQueueSection,
                    )
                },
                onClick = { AppSettings.setHideAutoPlayQueueSection(!hideAutoPlayQueueSection) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.VisibilityOff,
                title = stringResource(R.string.hide_autoplay_queue_description),
                subtitle = stringResource(R.string.hide_autoplay_queue_description_subtitle),
                trailing = {
                    Switch(
                        checked = hideAutoPlayQueueDescription,
                        onCheckedChange = AppSettings::setHideAutoPlayQueueDescription,
                    )
                },
                onClick = { AppSettings.setHideAutoPlayQueueDescription(!hideAutoPlayQueueDescription) },
            )
            RowDivider()
            VolumeHandoffRows(
                canHearConnections = volumeHandoffBluetoothGranted,
                onRequestBluetoothPermission = {
                    volumeHandoffBluetoothPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                },
            )
        }

        SettingsGroup(
            header = stringResource(R.string.scrobbling),
            footer = stringResource(R.string.scrobbling_footer),
        ) {
            SettingsRow(
                icon = Icons.Rounded.MusicNote,
                title = stringResource(R.string.lastfm_login),
                subtitle = if (lastfmSessionKey.isNotBlank()) lastfmUsername else stringResource(R.string.lastfm_login_description),
                value = if (lastfmSessionKey.isNotBlank()) stringResource(R.string.connected) else null,
                onClick = { showLastfmLoginDialog = true },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.GraphicEq,
                title = stringResource(R.string.scrobble_tracks),
                subtitle = stringResource(R.string.scrobble_tracks_subtitle),
                trailing = {
                    Switch(
                        checked = lastfmScrobbleEnabled,
                        enabled = lastfmSessionKey.isNotBlank(),
                        onCheckedChange = { enabled ->
                            if (enabled && lastfmSessionKey.isBlank()) showLastfmLoginDialog = true
                            else {
                                if (enabled) AppSettings.setLastfmEnabled(true)
                                AppSettings.setLastfmScrobbleEnabled(enabled)
                            }
                        },
                    )
                },
                onClick = {
                    if (lastfmSessionKey.isBlank()) showLastfmLoginDialog = true
                    else {
                        if (!lastfmScrobbleEnabled) AppSettings.setLastfmEnabled(true)
                        AppSettings.setLastfmScrobbleEnabled(!lastfmScrobbleEnabled)
                    }
                },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.GraphicEq,
                title = stringResource(R.string.lastfm_now_playing),
                subtitle = stringResource(R.string.lastfm_now_playing_subtitle),
                trailing = {
                    Switch(
                        checked = lastfmNowPlayingEnabled,
                        enabled = lastfmSessionKey.isNotBlank() && lastfmScrobbleEnabled,
                        onCheckedChange = AppSettings::setLastfmNowPlaying,
                    )
                },
                onClick = {
                    if (lastfmSessionKey.isNotBlank() && lastfmScrobbleEnabled) {
                        AppSettings.setLastfmNowPlaying(!lastfmNowPlayingEnabled)
                    }
                },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.GraphicEq,
                title = stringResource(R.string.listenbrainz_token),
                subtitle = if (listenBrainzToken.isNotBlank()) stringResource(R.string.connected) else stringResource(R.string.listenbrainz_token_description),
                value = if (listenBrainzToken.isNotBlank()) stringResource(R.string.connected) else null,
                onClick = { showListenBrainzTokenDialog = true },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.GraphicEq,
                title = stringResource(R.string.listenbrainz_scrobbling_enabled),
                subtitle = stringResource(R.string.listenbrainz_token_description),
                trailing = {
                    Switch(
                        checked = listenBrainzEnabled,
                        enabled = listenBrainzToken.isNotBlank(),
                        onCheckedChange = { enabled ->
                            if (enabled && listenBrainzToken.isBlank()) showListenBrainzTokenDialog = true
                            else AppSettings.setListenBrainzEnabled(enabled)
                        },
                    )
                },
                onClick = {
                    if (listenBrainzToken.isBlank()) showListenBrainzTokenDialog = true
                    else AppSettings.setListenBrainzEnabled(!listenBrainzEnabled)
                },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.GraphicEq,
                title = stringResource(R.string.resonance),
                subtitle = if (resonanceConfigured) {
                    stringResource(R.string.signed_in_as, resonanceUsername)
                } else {
                    stringResource(R.string.resonance_setup)
                },
                value = if (resonanceConfigured) stringResource(R.string.connected) else null,
                trailing = {
                    Switch(
                        checked = resonanceEnabled,
                        onCheckedChange = { enabled ->
                            if (enabled && !resonanceConfigured) showResonanceLoginDialog = true
                            else AppSettings.setResonanceEnabled(enabled)
                        },
                    )
                },
                onClick = { showResonanceLoginDialog = true },
            )
            if (resonanceEnabled && resonanceConfigured) {
                RowDivider()
                SettingsRow(
                    icon = Icons.Rounded.GraphicEq,
                    title = stringResource(R.string.scrobble_primary_artist_only),
                    subtitle = stringResource(R.string.scrobble_primary_artist_only_subtitle),
                    trailing = {
                        Switch(
                            checked = resonancePrimaryArtistOnly,
                            onCheckedChange = AppSettings::setResonancePrimaryArtistOnly,
                        )
                    },
                    onClick = {
                        AppSettings.setResonancePrimaryArtistOnly(!resonancePrimaryArtistOnly)
                    },
                )
            }
        }

        SettingsGroup(header = stringResource(R.string.account_integrations)) {
            SettingsRow(
                icon = Icons.Rounded.GraphicEq,
                title = stringResource(R.string.rich_presence),
                subtitle = stringResource(R.string.rich_presence_footer),
                trailing = {
                    Switch(
                        checked = discordRpcEnabled,
                        onCheckedChange = { enabled ->
                            if (enabled && discordToken.isBlank()) showDiscordAccountDialog = true
                            else AppSettings.setDiscordRpcEnabled(enabled)
                        },
                    )
                },
                onClick = {
                    if (discordToken.isBlank()) showDiscordAccountDialog = true
                    else AppSettings.setDiscordRpcEnabled(!discordRpcEnabled)
                },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.Person,
                title = stringResource(R.string.discord_account),
                subtitle = if (discordToken.isBlank()) {
                    stringResource(R.string.tap_to_sign_in_discord)
                } else if (discordUsername.isNotBlank()) {
                    discordUsername
                } else {
                    stringResource(R.string.connected)
                },
                value = stringResource(if (discordToken.isBlank()) R.string.not_connected else R.string.connected),
                onClick = { showDiscordAccountDialog = true },
            )
        }

        SettingsGroup(header = stringResource(R.string.media_controls)) {
            SettingsRow(
                icon = Icons.Rounded.Tune,
                title = stringResource(R.string.media_control_secondary_action),
                subtitle = stringResource(R.string.media_control_secondary_action_subtitle),
                value = mediaControlSecondaryAction.localizedLabel(),
                onClick = { showMediaControlActionPicker = true },
            )
            RowDivider()
            SettingsRow(
                icon = BitChordIcons.Star,
                title = stringResource(R.string.media_control_favorite_star),
                subtitle = stringResource(R.string.media_control_favorite_star_subtitle),
                trailing = {
                    Switch(
                        checked = mediaControlFavoriteUsesStar,
                        onCheckedChange = AppSettings::setMediaControlFavoriteUsesStar,
                    )
                },
                onClick = { AppSettings.setMediaControlFavoriteUsesStar(!mediaControlFavoriteUsesStar) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.VisibilityOff,
                title = stringResource(R.string.hide_media_control_custom_actions),
                subtitle = stringResource(R.string.hide_media_control_custom_actions_subtitle),
                trailing = {
                    Switch(
                        checked = hideMediaControlCustomActions,
                        onCheckedChange = AppSettings::setHideMediaControlCustomActions,
                    )
                },
                onClick = { AppSettings.setHideMediaControlCustomActions(!hideMediaControlCustomActions) },
            )
        }

        LockScreenPlayerSettingsGroup()

        SettingsGroup(header = stringResource(R.string.player_controls)) {
            SettingsRow(
                icon = Icons.Rounded.Fullscreen,
                title = stringResource(R.string.tablet_lyrics_beside_player),
                subtitle = stringResource(R.string.tablet_lyrics_beside_player_subtitle),
                trailing = {
                    Switch(
                        checked = tabletFullscreenPlayer,
                        onCheckedChange = AppSettings::setTabletFullscreenPlayer,
                    )
                },
                onClick = { AppSettings.setTabletFullscreenPlayer(!tabletFullscreenPlayer) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.Share,
                title = stringResource(R.string.share_now_playing_screenshot),
                subtitle = stringResource(R.string.share_now_playing_screenshot_subtitle),
                trailing = {
                    Switch(
                        checked = shareNowPlayingScreenshot,
                        onCheckedChange = AppSettings::setShareNowPlayingScreenshot,
                    )
                },
                onClick = { AppSettings.setShareNowPlayingScreenshot(!shareNowPlayingScreenshot) },
            )
            RowDivider()
            playerControlOrder.forEachIndexed { index, control ->
                if (index > 0) RowDivider()
                val title = when (control) {
                    PlayerControl.SHUFFLE -> stringResource(R.string.player_control_shuffle)
                    PlayerControl.REPEAT -> stringResource(R.string.player_control_repeat)
                    PlayerControl.LYRICS -> stringResource(R.string.player_control_lyrics)
                    PlayerControl.LIKE -> stringResource(R.string.player_control_like)
                    PlayerControl.QUEUE -> stringResource(R.string.player_control_queue)
                    PlayerControl.OUTPUT -> stringResource(R.string.player_control_output)
                    PlayerControl.CHROMECAST -> stringResource(R.string.player_control_chromecast)
                    PlayerControl.PLAYLIST -> stringResource(R.string.player_control_playlist)
                    PlayerControl.SEARCH -> stringResource(R.string.player_control_search)
                }
                SettingsRow(
                    icon = Icons.Rounded.Tune,
                    title = title,
                    subtitle = stringResource(R.string.player_control_order_subtitle),
                    trailing = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                enabled = index > 0,
                                onClick = { AppSettings.movePlayerControl(control, -1) },
                            ) {
                                Icon(
                                    Icons.Rounded.ArrowUpward,
                                    stringResource(R.string.move_up),
                                    tint = if (index > 0) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.outlineVariant,
                                )
                            }
                            IconButton(
                                enabled = index < playerControlOrder.lastIndex,
                                onClick = { AppSettings.movePlayerControl(control, 1) },
                            ) {
                                Icon(
                                    Icons.Rounded.ArrowDownward,
                                    stringResource(R.string.move_down),
                                    tint = if (index < playerControlOrder.lastIndex) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.outlineVariant,
                                )
                            }
                            Switch(
                                checked = control in visiblePlayerControls,
                                onCheckedChange = { AppSettings.setPlayerControlVisible(control, it) },
                                colors = SwitchDefaults.colors(
                                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                                    checkedBorderColor = MaterialTheme.colorScheme.primary,
                                ),
                            )
                        }
                    },
                )
            }
            RowDivider()
            PlayerActionButtonStyleRow(
                icon = Icons.AutoMirrored.Rounded.Notes,
                titleRes = R.string.apple_music_lyrics_button_style,
                checked = appleMusicLyricsButtonStyle,
                onCheckedChange = AppSettings::setAppleMusicLyricsButtonStyle,
            )
            RowDivider()
            PlayerActionButtonStyleRow(
                icon = Icons.Rounded.Cast,
                titleRes = R.string.apple_music_chromecast_button_style,
                checked = appleMusicChromecastButtonStyle,
                onCheckedChange = AppSettings::setAppleMusicChromecastButtonStyle,
            )
            RowDivider()
            PlayerActionButtonStyleRow(
                icon = Icons.Rounded.Headphones,
                titleRes = R.string.apple_music_output_device_button_style,
                checked = appleMusicOutputDeviceButtonStyle,
                onCheckedChange = AppSettings::setAppleMusicOutputDeviceButtonStyle,
            )
            RowDivider()
            PlayerActionButtonStyleRow(
                icon = Icons.AutoMirrored.Rounded.QueueMusic,
                titleRes = R.string.apple_music_queue_button_style,
                checked = appleMusicQueueButtonStyle,
                onCheckedChange = AppSettings::setAppleMusicQueueButtonStyle,
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.MoreHoriz,
                title = stringResource(R.string.apple_music_style_menus),
                subtitle = stringResource(R.string.apple_music_style_menus_subtitle),
                trailing = {
                    Switch(
                        checked = appleMusicStyleMenus,
                        onCheckedChange = AppSettings::setAppleMusicStyleMenus,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = { AppSettings.setAppleMusicStyleMenus(!appleMusicStyleMenus) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.LibraryMusic,
                title = stringResource(R.string.player_playlist_library_icon),
                subtitle = stringResource(R.string.player_playlist_library_icon_subtitle),
                trailing = {
                    Switch(
                        checked = useLibraryIconForPlaylistControl,
                        onCheckedChange = AppSettings::setUseLibraryIconForPlaylistControl,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = {
                    AppSettings.setUseLibraryIconForPlaylistControl(!useLibraryIconForPlaylistControl)
                },
            )
            RowDivider()
            SettingsRow(
                icon = BitChordIcons.Star,
                title = stringResource(R.string.favorite_icon_star),
                subtitle = stringResource(R.string.favorite_icon_star_subtitle),
                trailing = {
                    Switch(
                        checked = favoriteUsesStar,
                        onCheckedChange = AppSettings::setFavoriteUsesStar,
                    )
                },
                onClick = { AppSettings.setFavoriteUsesStar(!favoriteUsesStar) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.VolumeOff,
                title = stringResource(R.string.prevent_play_at_zero_volume),
                subtitle = stringResource(R.string.prevent_play_at_zero_volume_subtitle),
                trailing = {
                    Switch(
                        checked = preventPlayAtZeroVolume,
                        onCheckedChange = AppSettings::setPreventPlayAtZeroVolume,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = { AppSettings.setPreventPlayAtZeroVolume(!preventPlayAtZeroVolume) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.VolumeOff,
                title = stringResource(R.string.pause_playback_at_zero_volume),
                subtitle = stringResource(R.string.pause_playback_at_zero_volume_subtitle),
                trailing = {
                    Switch(
                        checked = pausePlaybackAtZeroVolume,
                        onCheckedChange = AppSettings::setPausePlaybackAtZeroVolume,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = { AppSettings.setPausePlaybackAtZeroVolume(!pausePlaybackAtZeroVolume) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.Person,
                title = stringResource(R.string.hide_player_artist),
                subtitle = stringResource(R.string.hide_player_artist_subtitle),
                trailing = {
                    Switch(
                        checked = !hidePlayerArtist,
                        onCheckedChange = { show -> AppSettings.setHidePlayerArtist(!show) },
                    )
                },
                onClick = { AppSettings.setHidePlayerArtist(!hidePlayerArtist) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.Person,
                title = stringResource(R.string.hide_unknown_player_artist),
                subtitle = stringResource(R.string.hide_unknown_player_artist_subtitle),
                trailing = {
                    Switch(
                        checked = hideUnknownPlayerArtist,
                        onCheckedChange = AppSettings::setHideUnknownPlayerArtist,
                    )
                },
                onClick = { AppSettings.setHideUnknownPlayerArtist(!hideUnknownPlayerArtist) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.Person,
                title = stringResource(R.string.hide_unknown_mini_player_artist),
                subtitle = stringResource(R.string.hide_unknown_mini_player_artist_subtitle),
                trailing = {
                    Switch(
                        checked = hideUnknownMiniPlayerArtist,
                        onCheckedChange = AppSettings::setHideUnknownMiniPlayerArtist,
                    )
                },
                onClick = { AppSettings.setHideUnknownMiniPlayerArtist(!hideUnknownMiniPlayerArtist) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.Person,
                title = stringResource(R.string.hide_unknown_playlist_artist),
                subtitle = stringResource(R.string.hide_unknown_playlist_artist_subtitle),
                trailing = {
                    Switch(
                        checked = hideUnknownPlaylistArtist,
                        onCheckedChange = AppSettings::setHideUnknownPlaylistArtist,
                    )
                },
                onClick = { AppSettings.setHideUnknownPlaylistArtist(!hideUnknownPlaylistArtist) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.Tune,
                title = stringResource(R.string.center_player_track_info),
                subtitle = stringResource(R.string.center_player_track_info_subtitle),
                trailing = {
                    Switch(
                        checked = centerPlayerTrackInfo,
                        onCheckedChange = AppSettings::setCenterPlayerTrackInfo,
                    )
                },
                onClick = { AppSettings.setCenterPlayerTrackInfo(!centerPlayerTrackInfo) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.Gradient,
                title = stringResource(R.string.player_queue_rainbow_backdrop),
                subtitle = stringResource(R.string.player_queue_rainbow_backdrop_subtitle),
                trailing = {
                    Switch(
                        checked = playerQueueRainbowBackdrop,
                        onCheckedChange = AppSettings::setPlayerQueueRainbowBackdrop,
                    )
                },
                onClick = { AppSettings.setPlayerQueueRainbowBackdrop(!playerQueueRainbowBackdrop) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.Gradient,
                title = stringResource(R.string.collection_queue_rainbow_backdrop),
                subtitle = stringResource(R.string.collection_queue_rainbow_backdrop_subtitle),
                trailing = {
                    Switch(
                        checked = collectionQueueRainbowBackdrop,
                        onCheckedChange = AppSettings::setCollectionQueueRainbowBackdrop,
                    )
                },
                onClick = {
                    AppSettings.setCollectionQueueRainbowBackdrop(!collectionQueueRainbowBackdrop)
                },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.Tune,
                title = stringResource(R.string.player_title_font_size),
                subtitle = stringResource(R.string.player_title_font_size_subtitle),
                value = stringResource(R.string.player_font_size_value, playerTitleFontSizeSp.roundToInt()),
            )
            Slider(
                value = playerTitleFontSizeSp,
                onValueChange = AppSettings::setPlayerTitleFontSizeSp,
                steps = 23,
                valueRange = 12f..36f,
                modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 14.dp),
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.Tune,
                title = stringResource(R.string.player_artist_font_size),
                subtitle = stringResource(R.string.player_artist_font_size_subtitle),
                value = stringResource(R.string.player_font_size_value, playerArtistFontSizeSp.roundToInt()),
            )
            Slider(
                value = playerArtistFontSizeSp,
                onValueChange = AppSettings::setPlayerArtistFontSizeSp,
                steps = 23,
                valueRange = 12f..36f,
                modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 14.dp),
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.PlayArrow,
                title = stringResource(R.string.player_play_pause_icon_size),
                subtitle = stringResource(R.string.player_play_pause_icon_size_subtitle),
                value = stringResource(R.string.player_icon_size_value, playerPlayPauseIconSizeDp.roundToInt()),
            )
            Slider(
                value = playerPlayPauseIconSizeDp,
                onValueChange = AppSettings::setPlayerPlayPauseIconSizeDp,
                steps = 37,
                valueRange = 40f..78f,
                modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 14.dp),
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.PlayArrow,
                title = stringResource(R.string.player_play_pause_corner_roundness),
                subtitle = stringResource(R.string.player_play_pause_corner_roundness_subtitle),
                value = stringResource(R.string.player_corner_roundness_value, playerPlayPauseCornerRadiusPercent),
            )
            Slider(
                value = playerPlayPauseCornerRadiusPercent.toFloat(),
                onValueChange = { AppSettings.setPlayerPlayPauseCornerRadiusPercent(it.roundToInt()) },
                steps = 99,
                valueRange = 0f..100f,
                modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 14.dp),
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.PlayArrow,
                title = stringResource(R.string.player_play_pause_animation),
                subtitle = stringResource(R.string.player_play_pause_animation_subtitle),
                trailing = { Switch(checked = playerPlayPauseAnimation, onCheckedChange = AppSettings::setPlayerPlayPauseAnimation) },
                onClick = { AppSettings.setPlayerPlayPauseAnimation(!playerPlayPauseAnimation) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.FastForward,
                title = stringResource(R.string.player_skip_animations),
                subtitle = stringResource(R.string.player_skip_animations_subtitle),
                trailing = { Switch(checked = playerSkipAnimations, onCheckedChange = AppSettings::setPlayerSkipAnimations) },
                onClick = { AppSettings.setPlayerSkipAnimations(!playerSkipAnimations) },
            )
            RowDivider()
            SettingsRow(
                icon = if (repeatButtonUsesReferenceIcon) BitChordIcons.RepeatTinque else BitChordIcons.Repeat,
                title = stringResource(R.string.repeat_button_reference_icon),
                subtitle = stringResource(R.string.repeat_button_reference_icon_subtitle),
                trailing = { Switch(checked = repeatButtonUsesReferenceIcon, onCheckedChange = AppSettings::setRepeatButtonUsesReferenceIcon) },
                onClick = { AppSettings.setRepeatButtonUsesReferenceIcon(!repeatButtonUsesReferenceIcon) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.SkipPrevious,
                title = stringResource(R.string.player_skip_buttons_match_mini_player),
                subtitle = stringResource(R.string.player_skip_buttons_match_mini_player_subtitle),
                trailing = { Switch(checked = playerSkipButtonsMatchMiniPlayer, onCheckedChange = AppSettings::setPlayerSkipButtonsMatchMiniPlayer) },
                onClick = { AppSettings.setPlayerSkipButtonsMatchMiniPlayer(!playerSkipButtonsMatchMiniPlayer) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.Tune,
                title = stringResource(R.string.player_side_control_size),
                subtitle = stringResource(R.string.player_side_control_size_subtitle),
                value = stringResource(R.string.player_side_control_scale_value, (playerSideControlScale * 100f).roundToInt()),
            )
            Slider(
                value = playerSideControlScale,
                onValueChange = AppSettings::setPlayerSideControlScale,
                steps = 20,
                valueRange = MIN_PLAYER_SIDE_CONTROL_SCALE..MAX_PLAYER_SIDE_CONTROL_SCALE,
                modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 14.dp),
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.Tune,
                title = stringResource(R.string.player_outer_action_control_size),
                subtitle = stringResource(R.string.player_outer_action_control_size_subtitle),
                value = stringResource(
                    R.string.player_side_control_scale_value,
                    (playerOuterActionControlScale * 100f).roundToInt(),
                ),
            )
            Slider(
                value = playerOuterActionControlScale,
                onValueChange = AppSettings::setPlayerOuterActionControlScale,
                steps = 20,
                valueRange = MIN_PLAYER_SIDE_CONTROL_SCALE..MAX_PLAYER_SIDE_CONTROL_SCALE,
                modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 14.dp),
            )
            RowDivider()
            PlayerVerticalOffsetSetting(
                title = R.string.player_seek_bar_vertical_position,
                valueDp = playerSeekBarVerticalOffsetDp,
                onValueChange = AppSettings::setPlayerSeekBarVerticalOffsetDp,
            )
            RowDivider()
            PlayerVerticalOffsetSetting(
                title = R.string.player_lyrics_strip_vertical_position,
                valueDp = playerLyricsStripVerticalOffsetDp,
                onValueChange = AppSettings::setPlayerLyricsStripVerticalOffsetDp,
                minimum = MIN_PLAYER_LYRICS_STRIP_VERTICAL_OFFSET_DP,
                maximum = MAX_PLAYER_LYRICS_STRIP_VERTICAL_OFFSET_DP,
            )
            RowDivider()
            PlayerVerticalOffsetSetting(
                title = R.string.player_transport_vertical_position,
                valueDp = playerTransportVerticalOffsetDp,
                onValueChange = AppSettings::setPlayerTransportVerticalOffsetDp,
            )
            RowDivider()
            PlayerVerticalOffsetSetting(
                title = R.string.player_bottom_actions_vertical_position,
                valueDp = playerBottomActionsVerticalOffsetDp,
                onValueChange = AppSettings::setPlayerBottomActionsVerticalOffsetDp,
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.Tune,
                title = stringResource(R.string.player_transport_button_spacing),
                subtitle = stringResource(R.string.player_transport_button_spacing_subtitle),
                value = if (playerTransportButtonSpacingDp <= 0f) {
                    stringResource(R.string.player_transport_spacing_auto)
                } else {
                    stringResource(R.string.player_transport_spacing_value, playerTransportButtonSpacingDp.roundToInt())
                },
            )
            Slider(
                value = playerTransportButtonSpacingDp,
                onValueChange = AppSettings::setPlayerTransportButtonSpacingDp,
                steps = MAX_PLAYER_BUTTON_SPACING_DP.toInt() - 1,
                valueRange = 0f..MAX_PLAYER_BUTTON_SPACING_DP,
                modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 14.dp),
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.Tune,
                title = stringResource(R.string.player_action_button_spacing),
                subtitle = stringResource(R.string.player_action_button_spacing_subtitle),
                value = if (playerActionButtonSpacingDp <= 0f) {
                    stringResource(R.string.player_transport_spacing_auto)
                } else {
                    stringResource(R.string.player_transport_spacing_value, playerActionButtonSpacingDp.roundToInt())
                },
            )
            Slider(
                value = playerActionButtonSpacingDp,
                onValueChange = AppSettings::setPlayerActionButtonSpacingDp,
                steps = MAX_PLAYER_BUTTON_SPACING_DP.toInt() - 1,
                valueRange = 0f..MAX_PLAYER_BUTTON_SPACING_DP,
                modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 14.dp),
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.VisibilityOff,
                title = stringResource(R.string.show_player_top_grabber),
                subtitle = stringResource(R.string.show_player_top_grabber_subtitle),
                trailing = {
                    Switch(
                        checked = showPlayerTopGrabber,
                        onCheckedChange = AppSettings::setShowPlayerTopGrabber,
                    )
                },
                onClick = { AppSettings.setShowPlayerTopGrabber(!showPlayerTopGrabber) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.MoreVert,
                title = stringResource(R.string.player_details_vertical_menu),
                subtitle = stringResource(R.string.player_details_vertical_menu_subtitle),
                trailing = {
                    Switch(
                        checked = playerDetailsVerticalMenu,
                        onCheckedChange = AppSettings::setPlayerDetailsVerticalMenu,
                    )
                },
                onClick = {
                    AppSettings.setPlayerDetailsVerticalMenu(!playerDetailsVerticalMenu)
                },
            )
        }

        SettingsGroup(
            header = stringResource(R.string.player_quick_actions),
            footer = stringResource(R.string.player_quick_actions_subtitle),
        ) {
            SettingsRow(
                icon = Icons.Rounded.Tune,
                title = stringResource(R.string.player_quick_action_size),
                subtitle = stringResource(R.string.player_quick_action_size_subtitle),
                value = "${(playerQuickActionScale * 100f).roundToInt()}%",
            )
            Slider(
                value = playerQuickActionScale,
                onValueChange = AppSettings::setPlayerQuickActionScale,
                valueRange = 0.7f..1.6f,
                steps = 8,
                modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 14.dp),
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.AutoAwesome,
                title = stringResource(R.string.player_quick_action_glass),
                subtitle = stringResource(R.string.player_quick_action_glass_subtitle),
                trailing = { Switch(checked = playerQuickActionGlass, onCheckedChange = AppSettings::setPlayerQuickActionLiquidGlass) },
                onClick = { AppSettings.setPlayerQuickActionLiquidGlass(!playerQuickActionGlass) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.Circle,
                title = stringResource(R.string.hide_player_quick_action_circles),
                subtitle = stringResource(R.string.hide_player_quick_action_circles_subtitle),
                trailing = {
                    Switch(
                        checked = hidePlayerQuickActionCircles,
                        onCheckedChange = AppSettings::setHidePlayerQuickActionCircles,
                    )
                },
                onClick = { AppSettings.setHidePlayerQuickActionCircles(!hidePlayerQuickActionCircles) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.Circle,
                title = stringResource(R.string.hide_player_control_highlight_circles),
                subtitle = stringResource(R.string.hide_player_control_highlight_circles_subtitle),
                trailing = {
                    Switch(
                        checked = hidePlayerControlHighlightCircles,
                        onCheckedChange = AppSettings::setHidePlayerControlHighlightCircles,
                    )
                },
                onClick = {
                    AppSettings.setHidePlayerControlHighlightCircles(!hidePlayerControlHighlightCircles)
                },
            )
            RowDivider()
            PlayerQuickAction.entries.forEachIndexed { actionIndex, action ->
                if (actionIndex > 0) RowDivider()
                val titleRes = when (action) {
                    PlayerQuickAction.LYRICS -> R.string.quick_action_lyrics
                    PlayerQuickAction.ADD_TO_PLAYLIST -> R.string.quick_action_add_to_playlist
                    PlayerQuickAction.PLAYBACK_TUNING -> R.string.quick_action_playback_tuning
                    PlayerQuickAction.QUEUE -> R.string.quick_action_queue
                    PlayerQuickAction.PLAYLISTS -> R.string.quick_action_playlists
                    PlayerQuickAction.SEARCH -> R.string.quick_action_search
                    PlayerQuickAction.ALBUM -> R.string.go_to_album
                    PlayerQuickAction.ARTIST -> R.string.go_to_artist
                    PlayerQuickAction.EQUALIZER -> R.string.equalizer
                    PlayerQuickAction.CHROMECAST -> R.string.chromecast
                    PlayerQuickAction.SLEEP_TIMER -> R.string.sleep_timer
                    PlayerQuickAction.TAG_EDITOR -> R.string.tag_editor
                    PlayerQuickAction.EDIT_LYRICS -> R.string.edit_lyrics
                    PlayerQuickAction.DETAILS -> R.string.details
                    PlayerQuickAction.SHARE_FILE -> R.string.share_file
                    PlayerQuickAction.FAVORITE -> R.string.quick_action_favorite
            PlayerQuickAction.SHUFFLE -> R.string.player_control_shuffle
            PlayerQuickAction.REPEAT -> R.string.player_control_repeat
                }
                val selectedIndex = quickActions.indexOf(action)
                SettingsRow(
                    icon = when (action) {
                        PlayerQuickAction.LYRICS, PlayerQuickAction.EDIT_LYRICS -> Icons.AutoMirrored.Rounded.Notes
                        PlayerQuickAction.ADD_TO_PLAYLIST -> Icons.AutoMirrored.Rounded.PlaylistAdd
                        PlayerQuickAction.PLAYBACK_TUNING -> Icons.Rounded.Speed
                        PlayerQuickAction.QUEUE -> Icons.Rounded.PlaylistPlay
                        PlayerQuickAction.PLAYLISTS -> Icons.Rounded.LibraryMusic
                        PlayerQuickAction.SEARCH -> Icons.Rounded.FilterAlt
                        PlayerQuickAction.ALBUM -> Icons.Rounded.Album
                        PlayerQuickAction.ARTIST -> Icons.Rounded.Person
                        PlayerQuickAction.EQUALIZER -> Icons.Rounded.GraphicEq
                        PlayerQuickAction.CHROMECAST -> Icons.Rounded.Cast
                        PlayerQuickAction.SLEEP_TIMER -> Icons.Rounded.Bedtime
                        PlayerQuickAction.TAG_EDITOR -> Icons.Rounded.Edit
                        PlayerQuickAction.DETAILS -> Icons.Rounded.Info
                        PlayerQuickAction.SHARE_FILE -> Icons.Rounded.Share
                        PlayerQuickAction.FAVORITE -> BitChordIcons.Heart
                        PlayerQuickAction.SHUFFLE -> BitChordIcons.Shuffle
                        PlayerQuickAction.REPEAT -> if (repeatButtonUsesReferenceIcon) BitChordIcons.RepeatTinque else BitChordIcons.Repeat
                    },
                    title = stringResource(titleRes),
                    subtitle = if (selectedIndex >= 0) stringResource(R.string.player_quick_action_order_subtitle) else null,
                    trailing = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (selectedIndex >= 0) {
                                IconButton(
                                    enabled = selectedIndex > 0,
                                    onClick = { AppSettings.movePlayerQuickAction(action, -1) },
                                ) {
                                    Icon(
                                        Icons.Rounded.ArrowUpward,
                                        stringResource(R.string.move_up),
                                        tint = if (selectedIndex > 0) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.outlineVariant,
                                    )
                                }
                                IconButton(
                                    enabled = selectedIndex < quickActions.lastIndex,
                                    onClick = { AppSettings.movePlayerQuickAction(action, 1) },
                                ) {
                                    Icon(
                                        Icons.Rounded.ArrowDownward,
                                        stringResource(R.string.move_down),
                                        tint = if (selectedIndex < quickActions.lastIndex) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.outlineVariant,
                                    )
                                }
                            }
                            Switch(
                                checked = selectedIndex >= 0,
                                onCheckedChange = { checked ->
                                    AppSettings.setPlayerQuickActions(
                                        if (checked) quickActions + action else quickActions - action,
                                    )
                                },
                            )
                        }
                    },
                )
            }
        }

        SettingsGroup(
            header = stringResource(R.string.player_details_actions),
            footer = stringResource(R.string.player_details_actions_subtitle),
        ) {
            SettingsRow(
                icon = Icons.Rounded.AudioFile,
                title = stringResource(R.string.audio_cutter_enabled),
                subtitle = stringResource(R.string.audio_cutter_enabled_subtitle),
                trailing = {
                    Switch(
                        checked = audioCutterEnabled,
                        onCheckedChange = AppSettings::setAudioCutterEnabled,
                    )
                },
                onClick = { AppSettings.setAudioCutterEnabled(!audioCutterEnabled) },
            )
            playerDetailsActionOrder.forEachIndexed { index, action ->
                RowDivider()
                val title = action.localizedLabel()
                val visible = action !in hiddenPlayerDetailsActions
                SettingsRow(
                    icon = Icons.Rounded.MoreVert,
                    title = title,
                    trailing = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { AppSettings.movePlayerDetailsAction(action, -1) },
                                enabled = index > 0,
                                modifier = Modifier.size(36.dp),
                            ) {
                                Icon(Icons.Rounded.ArrowUpward, stringResource(R.string.move_up))
                            }
                            IconButton(
                                onClick = { AppSettings.movePlayerDetailsAction(action, 1) },
                                enabled = index < playerDetailsActionOrder.lastIndex,
                                modifier = Modifier.size(36.dp),
                            ) {
                                Icon(Icons.Rounded.ArrowDownward, stringResource(R.string.move_down))
                            }
                            Switch(
                                checked = visible,
                                onCheckedChange = { AppSettings.setPlayerDetailsActionVisible(action, it) },
                            )
                        }
                    },
                    onClick = { AppSettings.setPlayerDetailsActionVisible(action, !visible) },
                )
            }
        }

        SettingsGroup(header = stringResource(R.string.player_ink_customization)) {
            PlayerInkGroup.entries.forEachIndexed { index, group ->
                if (index > 0) RowDivider()
                SettingsRow(
                    icon = Icons.Rounded.Tune,
                    title = stringResource(group.titleResource()),
                    subtitle = stringResource(R.string.player_ink_customization_subtitle),
                    value = playerInkValueLabel(playerInkColors[group] ?: PLAYER_INK_DEFAULT_COLOR),
                    onClick = { openPlayerInkPicker(group) },
                )
            }
        }

        SettingsGroup(header = stringResource(R.string.lyrics_display)) {
            SettingsRow(
                icon = Icons.AutoMirrored.Rounded.Notes,
                title = stringResource(R.string.lyrics_font_size),
                trailing = {
                    Text(
                        text = stringResource(R.string.lyrics_font_size_value, (lyricsFontScale * 100f).roundToInt()),
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelLarge,
                    )
                },
            )
            Slider(
                value = lyricsFontScale,
                onValueChange = AppSettings::setLyricsFontScale,
                steps = 19,
                valueRange = 0.6f..1.6f,
                modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 14.dp),
            )
            RowDivider()
            PlayerLyricsCustomFontSettingsRows()
            RowDivider()
            SettingsRow(
                icon = Icons.AutoMirrored.Rounded.Notes,
                title = stringResource(R.string.lyrics_text_alignment),
            )
            SegmentedControl(
                options = listOf(
                    stringResource(R.string.lyrics_align_left),
                    stringResource(R.string.lyrics_align_center),
                    stringResource(R.string.lyrics_align_right),
                ),
                selectedIndex = LyricsTextAlignment.entries.indexOf(lyricsTextAlignment),
                onSelect = { AppSettings.setLyricsTextAlignment(LyricsTextAlignment.entries[it]) },
                modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 14.dp),
            )
            RowDivider()
            SettingsRow(
                icon = Icons.AutoMirrored.Rounded.Notes,
                title = stringResource(R.string.lyrics_furigana),
                subtitle = stringResource(R.string.lyrics_furigana_subtitle),
                trailing = { Switch(checked = showLyricsFurigana, onCheckedChange = AppSettings::setShowLyricsFurigana) },
                onClick = { AppSettings.setShowLyricsFurigana(!showLyricsFurigana) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.AutoMirrored.Rounded.Notes,
                title = stringResource(R.string.smooth_character_lyrics),
                subtitle = stringResource(R.string.smooth_character_lyrics_subtitle),
                trailing = { Switch(checked = smoothCharacterLyrics, onCheckedChange = AppSettings::setSmoothCharacterLyrics) },
                onClick = { AppSettings.setSmoothCharacterLyrics(!smoothCharacterLyrics) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.AutoMirrored.Rounded.Notes,
                title = stringResource(R.string.lyrics_auto_fit),
                subtitle = stringResource(R.string.lyrics_auto_fit_subtitle),
                trailing = { Switch(checked = autoFitOneLineLyrics, onCheckedChange = AppSettings::setAutoFitOneLineLyrics) },
                onClick = { AppSettings.setAutoFitOneLineLyrics(!autoFitOneLineLyrics) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.Language,
                title = stringResource(R.string.lyrics_translation_plamo),
                subtitle = stringResource(R.string.lyrics_translation_plamo_subtitle),
                trailing = {
                    Switch(
                        checked = translateLyricsWithPlamo,
                        onCheckedChange = AppSettings::setTranslateLyricsWithPlamo,
                    )
                },
                onClick = { AppSettings.setTranslateLyricsWithPlamo(!translateLyricsWithPlamo) },
            )
            RowDivider()
            PlamoModelSettingsRow(
                downloaded = plamoModelPresent,
                partialBytes = plamoPartialBytes,
                progressPercent = plamoDownloadPercent,
                canDownload = PlamoLyricsTranslation.canDownload(context),
                onClick = { showPlamoModelDialog = true },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.VisibilityOff,
                title = stringResource(R.string.hide_lyrics_translation_progress),
                subtitle = stringResource(R.string.hide_lyrics_translation_progress_subtitle),
                trailing = {
                    Switch(
                        checked = hideLyricsTranslationProgress,
                        onCheckedChange = AppSettings::setHideLyricsTranslationProgress,
                    )
                },
                onClick = { AppSettings.setHideLyricsTranslationProgress(!hideLyricsTranslationProgress) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.AutoMirrored.Rounded.Notes,
                title = stringResource(R.string.compact_lyrics_search_sources),
                subtitle = stringResource(R.string.compact_lyrics_search_sources_subtitle),
                trailing = { Switch(checked = compactLyricsSearchSources, onCheckedChange = AppSettings::setCompactLyricsSearchSources) },
                onClick = { AppSettings.setCompactLyricsSearchSources(!compactLyricsSearchSources) },
            )
            RowDivider()
            val strictness = com.music.bitchord.data.lyrics.LyricsStrictness.fromPreference(lyricsAutoStrictness)
            SettingsRow(
                icon = Icons.Rounded.Language,
                title = stringResource(R.string.lyrics_auto_strictness_title),
                subtitle = stringResource(R.string.lyrics_auto_strictness_subtitle),
                value = stringResource(
                    when (strictness) {
                        com.music.bitchord.data.lyrics.LyricsStrictness.STRICT -> R.string.lyrics_strict_strict
                        com.music.bitchord.data.lyrics.LyricsStrictness.STANDARD -> R.string.lyrics_strict_standard
                        com.music.bitchord.data.lyrics.LyricsStrictness.LOOSE -> R.string.lyrics_strict_loose
                        com.music.bitchord.data.lyrics.LyricsStrictness.TITLE_ONLY -> R.string.lyrics_strict_title_only
                    },
                ),
                onClick = {
                    val levels = com.music.bitchord.data.lyrics.LyricsStrictness.entries
                    AppSettings.setLyricsAutoStrictness(levels[(strictness.ordinal + 1) % levels.size].name)
                },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.DeleteSweep,
                title = stringResource(R.string.lyrics_ctc_model_delete),
                subtitle = stringResource(R.string.lyrics_ctc_model_delete_subtitle),
                enabled = ctcModelFilesPresent,
                onClick = { showDeleteCtcModelDialog = true },
            )
        }

        ModelSourcesSettingsGroup()

        SettingsGroup(header = stringResource(R.string.appearance)) {
            SettingsRow(
                icon = Icons.Rounded.Brightness4,
                title = stringResource(R.string.theme),
                value = theme.localizedLabel(),
                onClick = { showThemePicker.value = true },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.AutoAwesome,
                title = stringResource(R.string.choose_theme_image),
                subtitle = stringResource(R.string.choose_theme_image_subtitle),
                value = stringResource(if (customThemeImageUri.isNullOrBlank()) R.string.choose_image else R.string.theme_image_selected),
                onClick = chooseThemeImage,
            )
            RowDivider()
            CustomFontSettingsRows(onPickFont = chooseCustomFont)
            RowDivider()
            WidgetFontSettingsRows()
            RowDivider()
            GridSizeSettingsRows()
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.ViewStream,
                title = stringResource(R.string.pill_widget_opacity),
                subtitle = stringResource(R.string.pill_widget_opacity_subtitle),
                trailing = {
                    Text(
                        text = stringResource(R.string.pill_widget_opacity_value, widgetOpacity.roundToInt()),
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelLarge,
                    )
                },
            )
            Slider(
                value = widgetOpacity,
                onValueChange = AppSettings::setWidgetOpacity,
                valueRange = 0f..100f,
                modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 14.dp),
            )
            SettingsRow(
                icon = Icons.Rounded.Gradient,
                title = stringResource(R.string.widget_background_opacity),
                subtitle = stringResource(R.string.widget_background_opacity_subtitle),
                trailing = {
                    Text(
                        text = stringResource(R.string.pill_widget_opacity_value, widgetBackgroundOpacity.roundToInt()),
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelLarge,
                    )
                },
            )
            Slider(
                value = widgetBackgroundOpacity,
                onValueChange = AppSettings::setWidgetBackgroundOpacity,
                valueRange = 0f..100f,
                modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 14.dp),
            )
            if (!customThemeImageUri.isNullOrBlank()) {
                RowDivider()
                SettingsRow(
                    icon = Icons.Rounded.DeleteSweep,
                    title = stringResource(R.string.clear_theme_image),
                    onClick = {
                        runCatching {
                            context.contentResolver.releasePersistableUriPermission(
                                Uri.parse(customThemeImageUri),
                                Intent.FLAG_GRANT_READ_URI_PERMISSION,
                            )
                        }
                        AppSettings.setCustomThemeImageUri(null)
                        if (theme == ThemeMode.CUSTOM_IMAGE) AppSettings.setThemeMode(ThemeMode.DARK)
                    },
                )
            }
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.AutoAwesome,
                title = stringResource(R.string.details_sheet_artwork_backdrop),
                subtitle = stringResource(R.string.details_sheet_artwork_backdrop_subtitle),
                trailing = {
                    Switch(
                        checked = detailsSheetArtworkBackdrop,
                        onCheckedChange = AppSettings::setDetailsSheetArtworkBackdrop,
                    )
                },
                onClick = { AppSettings.setDetailsSheetArtworkBackdrop(!detailsSheetArtworkBackdrop) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.AutoAwesome,
                title = stringResource(R.string.tag_editor_artwork_color),
                subtitle = stringResource(R.string.tag_editor_artwork_color_subtitle),
                trailing = {
                    Switch(
                        checked = tagEditorUsesPlayerDesign,
                        onCheckedChange = AppSettings::setTagEditorUsesPlayerDesign,
                    )
                },
                onClick = { AppSettings.setTagEditorUsesPlayerDesign(!tagEditorUsesPlayerDesign) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.AutoMirrored.Rounded.Notes,
                title = stringResource(R.string.show_embedded_comment),
                subtitle = stringResource(R.string.show_embedded_comment_subtitle),
                trailing = {
                    Switch(
                        checked = showEmbeddedComment,
                        onCheckedChange = AppSettings::setShowEmbeddedComment,
                    )
                },
                onClick = { AppSettings.setShowEmbeddedComment(!showEmbeddedComment) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.AutoAwesome,
                title = stringResource(R.string.app_icon),
                subtitle = stringResource(R.string.app_icon_subtitle),
                value = stringResource(when (launcherIcon) {
                    LauncherIcon.PINK -> R.string.app_icon_pink
                    LauncherIcon.BLACK -> R.string.app_icon_black
                    LauncherIcon.GREEN -> R.string.app_icon_green
                }),
                onClick = { showLauncherIconPicker = true },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.AutoAwesome,
                title = stringResource(R.string.match_button_accent_to_artwork),
                subtitle = stringResource(R.string.match_button_accent_to_artwork_subtitle),
                trailing = {
                    Switch(
                        checked = matchButtonAccentToArtwork,
                        onCheckedChange = AppSettings::setMatchButtonAccentToArtwork,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = { AppSettings.setMatchButtonAccentToArtwork(!matchButtonAccentToArtwork) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.MoreVert,
                title = stringResource(R.string.settings_top_bar_more_icon),
                subtitle = stringResource(R.string.settings_top_bar_more_icon_subtitle),
                trailing = {
                    Switch(
                        checked = settingsTopBarUsesMoreIcon,
                        onCheckedChange = AppSettings::setSettingsTopBarUsesMoreIcon,
                    )
                },
                onClick = { AppSettings.setSettingsTopBarUsesMoreIcon(!settingsTopBarUsesMoreIcon) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.ViewStream,
                title = stringResource(R.string.root_tab_large_header),
                subtitle = stringResource(R.string.root_tab_large_header_subtitle),
                trailing = {
                    Switch(
                        checked = rootTabLargeHeader,
                        onCheckedChange = AppSettings::setRootTabLargeHeader,
                    )
                },
                onClick = { AppSettings.setRootTabLargeHeader(!rootTabLargeHeader) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.Language,
                title = stringResource(R.string.root_tab_labels_english),
                subtitle = stringResource(R.string.root_tab_labels_english_subtitle),
                trailing = {
                    Switch(
                        checked = rootTabLabelsEnglish,
                        onCheckedChange = AppSettings::setRootTabLabelsEnglish,
                    )
                },
                onClick = { AppSettings.setRootTabLabelsEnglish(!rootTabLabelsEnglish) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.Home,
                title = stringResource(R.string.home_tab_title_mode),
                subtitle = stringResource(R.string.home_tab_title_mode_subtitle),
                trailing = {
                    Text(
                        text = homeTabTitleMode.localizedLabel(),
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelLarge,
                    )
                },
                onClick = { showHomeTabTitleModeDialog = true },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.Settings,
                title = stringResource(R.string.root_tab_floating_settings_only),
                subtitle = stringResource(R.string.root_tab_floating_settings_only_subtitle),
                trailing = {
                    Switch(
                        checked = rootTabFloatingSettingsOnly,
                        onCheckedChange = AppSettings::setRootTabFloatingSettingsOnly,
                    )
                },
                onClick = { AppSettings.setRootTabFloatingSettingsOnly(!rootTabFloatingSettingsOnly) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.Settings,
                title = stringResource(R.string.hide_settings_icon_on_scroll),
                subtitle = stringResource(R.string.hide_settings_icon_on_scroll_subtitle),
                trailing = {
                    Switch(
                        checked = hideSettingsIconOnScroll,
                        onCheckedChange = AppSettings::setHideSettingsIconOnScroll,
                    )
                },
                onClick = { AppSettings.setHideSettingsIconOnScroll(!hideSettingsIconOnScroll) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.PushPin,
                title = stringResource(R.string.pin_music_library_top_bar),
                subtitle = stringResource(R.string.pin_music_library_top_bar_subtitle),
                trailing = {
                    Switch(
                        checked = pinMusicLibraryTopBar,
                        onCheckedChange = AppSettings::setPinMusicLibraryTopBar,
                    )
                },
                onClick = { AppSettings.setPinMusicLibraryTopBar(!pinMusicLibraryTopBar) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.VerticalAlignTop,
                title = stringResource(R.string.keep_music_library_top_bar_hidden_until_top),
                subtitle = stringResource(R.string.keep_music_library_top_bar_hidden_until_top_subtitle),
                trailing = {
                    Switch(
                        checked = keepMusicLibraryTopBarHiddenUntilTop,
                        onCheckedChange = AppSettings::setKeepMusicLibraryTopBarHiddenUntilTop,
                    )
                },
                onClick = {
                    AppSettings.setKeepMusicLibraryTopBarHiddenUntilTop(!keepMusicLibraryTopBarHiddenUntilTop)
                },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.MotionPhotosOff,
                title = stringResource(R.string.stop_library_at_scroll_bounds),
                subtitle = stringResource(R.string.stop_library_at_scroll_bounds_subtitle),
                trailing = {
                    Switch(
                        checked = stopLibraryAtScrollBounds,
                        onCheckedChange = AppSettings::setStopLibraryAtScrollBounds,
                    )
                },
                onClick = { AppSettings.setStopLibraryAtScrollBounds(!stopLibraryAtScrollBounds) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.AutoAwesome,
                title = stringResource(R.string.mini_player_artwork_color),
                subtitle = stringResource(R.string.mini_player_artwork_color_subtitle),
                trailing = {
                    Switch(
                        checked = miniPlayerArtworkColor,
                        onCheckedChange = AppSettings::setMiniPlayerArtworkColor,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = { AppSettings.setMiniPlayerArtworkColor(!miniPlayerArtworkColor) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.AutoAwesome,
                title = stringResource(R.string.mini_player_player_background_color),
                subtitle = stringResource(R.string.mini_player_player_background_color_subtitle),
                trailing = {
                    Switch(
                        checked = miniPlayerPlayerBackgroundColor,
                        onCheckedChange = AppSettings::setMiniPlayerPlayerBackgroundColor,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = {
                    AppSettings.setMiniPlayerPlayerBackgroundColor(!miniPlayerPlayerBackgroundColor)
                },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.ViewStream,
                title = stringResource(R.string.mini_player_artwork_outline),
                subtitle = stringResource(R.string.mini_player_artwork_outline_subtitle),
                trailing = {
                    Switch(
                        checked = miniPlayerArtworkOutline,
                        onCheckedChange = AppSettings::setMiniPlayerArtworkOutline,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = { AppSettings.setMiniPlayerArtworkOutline(!miniPlayerArtworkOutline) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.SkipPrevious,
                title = stringResource(R.string.mini_player_previous_button),
                subtitle = stringResource(R.string.mini_player_previous_button_subtitle),
                trailing = {
                    Switch(
                        checked = miniPlayerPreviousButton,
                        onCheckedChange = AppSettings::setMiniPlayerPreviousButton,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = { AppSettings.setMiniPlayerPreviousButton(!miniPlayerPreviousButton) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.FastForward,
                title = stringResource(R.string.mini_player_double_arrow_skip_buttons),
                subtitle = stringResource(R.string.mini_player_double_arrow_skip_buttons_subtitle),
                trailing = {
                    Switch(
                        checked = miniPlayerUseDoubleArrowSkipButtons,
                        onCheckedChange = AppSettings::setMiniPlayerUseDoubleArrowSkipButtons,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = { AppSettings.setMiniPlayerUseDoubleArrowSkipButtons(!miniPlayerUseDoubleArrowSkipButtons) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.SwapHoriz,
                title = stringResource(R.string.mini_player_swipe_changes_track),
                subtitle = stringResource(R.string.mini_player_swipe_changes_track_subtitle),
                trailing = {
                    Switch(
                        checked = miniPlayerSwipeChangesTrack,
                        onCheckedChange = AppSettings::setMiniPlayerSwipeChangesTrack,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = { AppSettings.setMiniPlayerSwipeChangesTrack(!miniPlayerSwipeChangesTrack) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.ArrowUpward,
                title = stringResource(R.string.mini_player_swipe_up_expands),
                subtitle = stringResource(R.string.mini_player_swipe_up_expands_subtitle),
                trailing = {
                    Switch(
                        checked = miniPlayerSwipeUpExpands,
                        onCheckedChange = AppSettings::setMiniPlayerSwipeUpExpands,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = { AppSettings.setMiniPlayerSwipeUpExpands(!miniPlayerSwipeUpExpands) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.ArrowDownward,
                title = stringResource(R.string.mini_player_swipe_down_dismisses),
                subtitle = stringResource(R.string.mini_player_swipe_down_dismisses_subtitle),
                trailing = {
                    Switch(
                        checked = miniPlayerSwipeDownDismisses,
                        onCheckedChange = AppSettings::setMiniPlayerSwipeDownDismisses,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = { AppSettings.setMiniPlayerSwipeDownDismisses(!miniPlayerSwipeDownDismisses) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.ViewStream,
                title = stringResource(R.string.lock_bottom_bar_expanded),
                subtitle = stringResource(R.string.lock_bottom_bar_expanded_subtitle),
                trailing = {
                    Switch(
                        checked = lockBottomBarExpanded,
                        onCheckedChange = AppSettings::setLockBottomBarExpanded,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = { AppSettings.setLockBottomBarExpanded(!lockBottomBarExpanded) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.AutoAwesome,
                title = stringResource(R.string.playlist_track_menu_artwork_color),
                subtitle = stringResource(R.string.playlist_track_menu_artwork_color_subtitle),
                trailing = {
                    Switch(
                        checked = playlistTrackMenuUsesArtworkColor,
                        onCheckedChange = AppSettings::setPlaylistTrackMenuUsesArtworkColor,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = { AppSettings.setPlaylistTrackMenuUsesArtworkColor(!playlistTrackMenuUsesArtworkColor) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.AutoAwesome,
                title = stringResource(R.string.playlist_playback_settings_artwork_color),
                subtitle = stringResource(R.string.playlist_playback_settings_artwork_color_subtitle),
                trailing = {
                    Switch(
                        checked = playlistPlaybackSettingsUseArtworkColor,
                        onCheckedChange = AppSettings::setPlaylistPlaybackSettingsUseArtworkColor,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = {
                    AppSettings.setPlaylistPlaybackSettingsUseArtworkColor(!playlistPlaybackSettingsUseArtworkColor)
                },
            )
            RowDivider()
            QueueManagerAppearanceSettingsRows()
            SettingsRow(
                icon = Icons.AutoMirrored.Rounded.QueueMusic,
                title = stringResource(R.string.redesigned_saved_queue_manager),
                subtitle = stringResource(R.string.redesigned_saved_queue_manager_subtitle),
                trailing = {
                    Switch(
                        checked = redesignedSavedQueueManager,
                        onCheckedChange = AppSettings::setRedesignedSavedQueueManager,
                    )
                },
                onClick = { AppSettings.setRedesignedSavedQueueManager(!redesignedSavedQueueManager) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.AutoMirrored.Rounded.QueueMusic,
                title = stringResource(R.string.hide_saved_queue_heading),
                subtitle = stringResource(R.string.hide_saved_queue_heading_subtitle),
                trailing = {
                    Switch(
                        checked = hideSavedQueueHeading,
                        onCheckedChange = AppSettings::setHideSavedQueueHeading,
                    )
                },
                onClick = { AppSettings.setHideSavedQueueHeading(!hideSavedQueueHeading) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.AutoMirrored.Rounded.QueueMusic,
                title = stringResource(R.string.hide_saved_queues_heading),
                subtitle = stringResource(R.string.hide_saved_queues_heading_subtitle),
                trailing = {
                    Switch(
                        checked = hideSavedQueuesHeading,
                        onCheckedChange = AppSettings::setHideSavedQueuesHeading,
                    )
                },
                onClick = { AppSettings.setHideSavedQueuesHeading(!hideSavedQueuesHeading) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.AutoMirrored.Rounded.QueueMusic,
                title = stringResource(R.string.hide_queue_manager_title),
                subtitle = stringResource(R.string.hide_queue_manager_title_subtitle),
                trailing = {
                    Switch(
                        checked = hideQueueManagerTitle,
                        onCheckedChange = AppSettings::setHideQueueManagerTitle,
                    )
                },
                onClick = { AppSettings.setHideQueueManagerTitle(!hideQueueManagerTitle) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.BlurOn,
                title = stringResource(R.string.frosted_player_details),
                subtitle = stringResource(R.string.frosted_player_details_subtitle),
                trailing = {
                    Switch(
                        checked = frostedPlayerDetails,
                        onCheckedChange = AppSettings::setFrostedPlayerDetails,
                    )
                },
                onClick = { AppSettings.setFrostedPlayerDetails(!frostedPlayerDetails) },
            )
            RowDivider()
            PlayerDetailsMenuGlassSettingsRow()
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.AutoAwesome,
                title = stringResource(R.string.player_popups_artwork_color),
                subtitle = stringResource(R.string.player_popups_artwork_color_subtitle),
                trailing = {
                    Switch(
                        checked = playerPopupsUseArtworkColor,
                        onCheckedChange = AppSettings::setPlayerPopupsUseArtworkColor,
                    )
                },
                onClick = { AppSettings.setPlayerPopupsUseArtworkColor(!playerPopupsUseArtworkColor) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.AutoAwesome,
                title = stringResource(R.string.player_menus_player_background_color),
                subtitle = stringResource(R.string.player_menus_player_background_color_subtitle),
                trailing = {
                    Switch(
                        checked = playerMenusUsePlayerBackgroundColor,
                        onCheckedChange = AppSettings::setPlayerMenusUsePlayerBackgroundColor,
                    )
                },
                onClick = {
                    AppSettings.setPlayerMenusUsePlayerBackgroundColor(!playerMenusUsePlayerBackgroundColor)
                },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.BlurOn,
                title = stringResource(R.string.hide_player_popup_handles),
                subtitle = stringResource(R.string.hide_player_popup_handles_subtitle),
                trailing = {
                    Switch(
                        checked = hidePlayerPopupHandles,
                        onCheckedChange = AppSettings::setHidePlayerPopupHandles,
                    )
                },
                onClick = { AppSettings.setHidePlayerPopupHandles(!hidePlayerPopupHandles) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.Tune,
                title = stringResource(R.string.queue_manage_equals_icon),
                subtitle = stringResource(R.string.queue_manage_equals_icon_subtitle),
                trailing = {
                    Switch(
                        checked = queueManagerEqualsIcon,
                        onCheckedChange = AppSettings::setQueueManagerEqualsIcon,
                    )
                },
                onClick = { AppSettings.setQueueManagerEqualsIcon(!queueManagerEqualsIcon) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.Tune,
                title = stringResource(R.string.hide_queue_label),
                subtitle = stringResource(R.string.hide_queue_label_subtitle),
                trailing = {
                    Switch(
                        checked = hideQueueLabel,
                        onCheckedChange = AppSettings::setHideQueueLabel,
                    )
                },
                onClick = { AppSettings.setHideQueueLabel(!hideQueueLabel) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.MusicNote,
                title = stringResource(R.string.queue_heading_music_note_icon),
                subtitle = stringResource(R.string.queue_heading_music_note_icon_subtitle),
                trailing = {
                    Switch(
                        checked = queueHeadingMusicNoteIcon,
                        onCheckedChange = AppSettings::setQueueHeadingMusicNoteIcon,
                    )
                },
                onClick = { AppSettings.setQueueHeadingMusicNoteIcon(!queueHeadingMusicNoteIcon) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.PlayArrow,
                title = stringResource(R.string.queue_heading_italic_play_queue),
                subtitle = stringResource(R.string.queue_heading_italic_play_queue_subtitle),
                trailing = {
                    Switch(
                        checked = queueHeadingItalicPlayQueue,
                        onCheckedChange = AppSettings::setQueueHeadingItalicPlayQueue,
                    )
                },
                onClick = { AppSettings.setQueueHeadingItalicPlayQueue(!queueHeadingItalicPlayQueue) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.Tune,
                title = stringResource(R.string.queue_clear_trash_icon),
                subtitle = stringResource(R.string.queue_clear_trash_icon_subtitle),
                trailing = {
                    Switch(
                        checked = queueClearTrashIcon,
                        onCheckedChange = AppSettings::setQueueClearTrashIcon,
                    )
                },
                onClick = { AppSettings.setQueueClearTrashIcon(!queueClearTrashIcon) },
            )
            RowDivider()
            QueueHeaderControlSettingsRows()
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.Tune,
                title = stringResource(R.string.hide_playback_tuning_title),
                subtitle = stringResource(R.string.hide_playback_tuning_title_subtitle),
                trailing = {
                    Switch(
                        checked = hidePlaybackTuningTitle,
                        onCheckedChange = AppSettings::setHidePlaybackTuningTitle,
                    )
                },
                onClick = { AppSettings.setHidePlaybackTuningTitle(!hidePlaybackTuningTitle) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.Tune,
                title = stringResource(R.string.playback_tuning_thin_sliders),
                subtitle = stringResource(R.string.playback_tuning_thin_sliders_subtitle),
                trailing = {
                    Switch(
                        checked = playbackTuningThinSliders,
                        onCheckedChange = AppSettings::setPlaybackTuningThinSliders,
                    )
                },
                onClick = { AppSettings.setPlaybackTuningThinSliders(!playbackTuningThinSliders) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.BlurOn,
                title = stringResource(R.string.artwork_backdrop_blur),
                subtitle = stringResource(R.string.artwork_backdrop_blur_subtitle),
                value = stringResource(R.string.artwork_backdrop_blur_value, artworkBackdropBlurDp.roundToInt()),
            )
            Slider(
                value = artworkBackdropBlurDp,
                onValueChange = AppSettings::setArtworkBackdropBlurDp,
                valueRange = 0f..MAX_PLAYER_ARTWORK_BLUR_DP,
                steps = 31,
                modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 14.dp),
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.Fullscreen,
                title = stringResource(R.string.keep_screen_on),
                subtitle = stringResource(R.string.keep_screen_on_subtitle),
                trailing = {
                    Switch(checked = keepScreenOn, onCheckedChange = AppSettings::setKeepScreenOn)
                },
                onClick = { AppSettings.setKeepScreenOn(!keepScreenOn) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.Fullscreen,
                title = stringResource(R.string.keep_screen_on_during_lyrics),
                subtitle = stringResource(R.string.keep_screen_on_during_lyrics_subtitle),
                trailing = {
                    Switch(
                        checked = keepScreenOnDuringLyrics,
                        onCheckedChange = AppSettings::setKeepScreenOnDuringLyrics,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = {
                    AppSettings.setKeepScreenOnDuringLyrics(!keepScreenOnDuringLyrics)
                },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.Fullscreen,
                title = stringResource(R.string.show_status_bar),
                subtitle = stringResource(R.string.show_status_bar_search_help),
                trailing = {
                    Switch(checked = showStatusBar, onCheckedChange = AppSettings::setShowStatusBar)
                },
                onClick = { AppSettings.setShowStatusBar(!showStatusBar) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.Fullscreen,
                title = stringResource(R.string.hide_status_bar_in_library_playlists),
                subtitle = stringResource(R.string.hide_status_bar_in_library_playlists_subtitle),
                trailing = {
                    Switch(
                        checked = hideStatusBarInLibraryPlaylists,
                        onCheckedChange = AppSettings::setHideStatusBarInLibraryPlaylists,
                    )
                },
                onClick = {
                    AppSettings.setHideStatusBarInLibraryPlaylists(!hideStatusBarInLibraryPlaylists)
                },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.Fullscreen,
                title = stringResource(R.string.show_player_status_bar),
                subtitle = stringResource(R.string.show_player_status_bar_subtitle),
                trailing = {
                    Switch(checked = showPlayerStatusBar, onCheckedChange = AppSettings::setShowPlayerStatusBar)
                },
                onClick = { AppSettings.setShowPlayerStatusBar(!showPlayerStatusBar) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.Fullscreen,
                title = stringResource(R.string.instant_status_bar_on_player_close),
                subtitle = stringResource(R.string.instant_status_bar_on_player_close_subtitle),
                trailing = {
                    Switch(
                        checked = instantStatusBarOnPlayerClose,
                        onCheckedChange = AppSettings::setInstantStatusBarOnPlayerClose,
                    )
                },
                onClick = { AppSettings.setInstantStatusBarOnPlayerClose(!instantStatusBarOnPlayerClose) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.Fullscreen,
                title = stringResource(R.string.show_navigation_bar),
                subtitle = stringResource(R.string.system_bar_visibility_subtitle),
                trailing = {
                    Switch(checked = showNavigationBar, onCheckedChange = AppSettings::setShowNavigationBar)
                },
                onClick = { AppSettings.setShowNavigationBar(!showNavigationBar) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.Tune,
                title = stringResource(R.string.navigation_bar_force_white),
                subtitle = stringResource(R.string.navigation_bar_force_white_subtitle),
                trailing = {
                    Switch(
                        checked = forceWhiteNavigationBar,
                        onCheckedChange = AppSettings::setForceWhiteNavigationBar,
                    )
                },
                onClick = { AppSettings.setForceWhiteNavigationBar(!forceWhiteNavigationBar) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.Headphones,
                title = stringResource(R.string.music_only_device_mode),
                subtitle = stringResource(R.string.music_only_device_mode_subtitle),
                trailing = {
                    Switch(
                        checked = musicOnlyDeviceMode,
                        onCheckedChange = AppSettings::setMusicOnlyDeviceMode,
                    )
                },
                onClick = { AppSettings.setMusicOnlyDeviceMode(!musicOnlyDeviceMode) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.ScreenRotation,
                title = stringResource(R.string.screen_orientation),
                subtitle = stringResource(R.string.screen_orientation_subtitle),
            )
            SegmentedControl(
                options = listOf(
                    stringResource(R.string.orientation_system),
                    stringResource(R.string.orientation_portrait),
                    stringResource(R.string.orientation_landscape),
                ),
                selectedIndex = ScreenOrientationMode.entries.indexOf(orientationMode),
                onSelect = { AppSettings.setScreenOrientationMode(ScreenOrientationMode.entries[it]) },
                modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 14.dp),
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.Album,
                title = stringResource(R.string.preload_album_art),
                subtitle = stringResource(R.string.preload_album_art_subtitle),
                trailing = {
                    Switch(
                        checked = preloadAlbumArtOnStartup,
                        onCheckedChange = AppSettings::setPreloadAlbumArtOnStartup,
                    )
                },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.Album,
                title = stringResource(R.string.persistent_local_artwork),
                subtitle = stringResource(R.string.persistent_local_artwork_subtitle),
                trailing = {
                    Switch(
                        checked = persistentLocalArtwork,
                        onCheckedChange = AppSettings::setPersistentLocalArtwork,
                    )
                },
                onClick = { AppSettings.setPersistentLocalArtwork(!persistentLocalArtwork) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.Album,
                title = stringResource(R.string.folder_artwork_fallback),
                subtitle = stringResource(R.string.folder_artwork_fallback_subtitle),
                value = stringResource(
                    when (folderArtworkFallbackMode) {
                        FolderArtworkFallbackMode.DISABLED -> R.string.folder_artwork_fallback_disabled
                        FolderArtworkFallbackMode.ALWAYS -> R.string.folder_artwork_fallback_always
                        FolderArtworkFallbackMode.SINGLE_ALBUM -> R.string.folder_artwork_fallback_single_album
                    },
                ),
                onClick = { showFolderArtworkFallbackModeDialog = true },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.Album,
                title = stringResource(R.string.preload_album_art_now),
                subtitle = stringResource(R.string.preload_album_art_now_subtitle),
                onClick = onPreloadArtworkNow,
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.MotionPhotosOff,
                title = stringResource(R.string.reduce_animation),
                subtitle = stringResource(R.string.reduce_animation_subtitle),
                trailing = {
                    Switch(
                        checked = reduceAnimation,
                        onCheckedChange = AppSettings::setReduceAnimation,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = { AppSettings.setReduceAnimation(!reduceAnimation) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.Fullscreen,
                title = stringResource(R.string.player_artwork_transition),
                subtitle = stringResource(R.string.player_artwork_transition_subtitle),
                trailing = {
                    Switch(
                        checked = playerArtworkTransition,
                        onCheckedChange = AppSettings::setPlayerArtworkTransition,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = { AppSettings.setPlayerArtworkTransition(!playerArtworkTransition) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.Speed,
                title = stringResource(R.string.pill_motion_style),
                subtitle = stringResource(R.string.pill_motion_style_subtitle),
            )
            SegmentedControl(
                options = PillMotionStyle.entries.map { it.localizedLabel() },
                selectedIndex = PillMotionStyle.entries.indexOf(pillMotionStyle),
                onSelect = { AppSettings.setPillMotionStyle(PillMotionStyle.entries[it]) },
                modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 14.dp),
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.BlurOff,
                title = stringResource(R.string.reduce_dynamic_blur),
                subtitle = stringResource(R.string.reduce_dynamic_blur_subtitle),
                trailing = {
                    Switch(
                        checked = reduceDynamicBlur,
                        onCheckedChange = AppSettings::setReduceDynamicBlur,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = { AppSettings.setReduceDynamicBlur(!reduceDynamicBlur) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.AutoAwesome,
                title = stringResource(R.string.liquid_glass),
                subtitle = stringResource(
                    if (liquidGlassSupported) {
                        R.string.liquid_glass_subtitle
                    } else {
                        R.string.liquid_glass_unavailable
                    },
                ),
                enabled = liquidGlassSupported,
                trailing = {
                    Switch(
                        checked = liquidGlass,
                        onCheckedChange = AppSettings::setLiquidGlass,
                        enabled = liquidGlassSupported,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = { AppSettings.setLiquidGlass(!liquidGlass) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.AutoAwesome,
                title = stringResource(R.string.liquid_glass_legacy),
                subtitle = stringResource(R.string.liquid_glass_legacy_subtitle),
                enabled = liquidGlassSupported,
                trailing = {
                    Switch(
                        checked = liquidGlassLegacy,
                        onCheckedChange = AppSettings::setLegacyLiquidGlass,
                        enabled = liquidGlassSupported,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = { if (liquidGlassSupported) AppSettings.setLegacyLiquidGlass(!liquidGlassLegacy) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.AutoAwesome,
                title = stringResource(R.string.liquid_glass_apple),
                subtitle = stringResource(
                    if (liquidGlassSupported) R.string.liquid_glass_apple_subtitle else R.string.liquid_glass_unavailable,
                ),
                enabled = liquidGlassSupported,
                trailing = {
                    Switch(
                        checked = liquidGlassApple,
                        onCheckedChange = AppSettings::setAppleLiquidGlass,
                        enabled = liquidGlassSupported,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = { if (liquidGlassSupported) AppSettings.setAppleLiquidGlass(!liquidGlassApple) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.ViewStream,
                title = stringResource(R.string.classic_nav_bar),
                subtitle = stringResource(R.string.classic_nav_bar_subtitle),
                trailing = {
                    Switch(
                        checked = classicNavBar,
                        onCheckedChange = AppSettings::setClassicNavBar,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = { AppSettings.setClassicNavBar(!classicNavBar) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.AutoAwesome,
                title = stringResource(R.string.navigation_bar_matches_mini_player_color),
                subtitle = stringResource(R.string.navigation_bar_matches_mini_player_color_subtitle),
                trailing = {
                    Switch(
                        checked = navigationBarMatchesMiniPlayerColor,
                        onCheckedChange = AppSettings::setNavigationBarMatchesMiniPlayerColor,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = { AppSettings.setNavigationBarMatchesMiniPlayerColor(!navigationBarMatchesMiniPlayerColor) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.AutoAwesome,
                title = stringResource(R.string.navigation_bar_player_background_color),
                subtitle = stringResource(R.string.navigation_bar_player_background_color_subtitle),
                trailing = {
                    Switch(
                        checked = navigationBarPlayerBackgroundColor,
                        onCheckedChange = AppSettings::setNavigationBarPlayerBackgroundColor,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = {
                    AppSettings.setNavigationBarPlayerBackgroundColor(!navigationBarPlayerBackgroundColor)
                },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.MoreVert,
                title = stringResource(R.string.main_navigation_popup),
                subtitle = stringResource(R.string.main_navigation_popup_subtitle),
                trailing = {
                    Switch(
                        checked = mainNavigationTabsPopup,
                        onCheckedChange = AppSettings::setMainNavigationTabsPopup,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = { AppSettings.setMainNavigationTabsPopup(!mainNavigationTabsPopup) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.LocalOffer,
                title = stringResource(R.string.hide_nav_bar_labels),
                subtitle = stringResource(R.string.hide_nav_bar_labels_subtitle),
                trailing = {
                    Switch(
                        checked = hideNavBarLabels,
                        onCheckedChange = AppSettings::setHideNavigationBarLabels,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = { AppSettings.setHideNavigationBarLabels(!hideNavBarLabels) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.Fullscreen,
                title = stringResource(R.string.player_artwork_mode),
                subtitle = stringResource(R.string.player_artwork_mode_subtitle),
                trailing = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            playerArtworkMode.localizedLabel(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                onClick = { showPlayerArtworkModePicker = true },
            )
            RowDivider()
            if (playerArtworkMode.usesFullScreenArtwork) {
                SettingsRow(
                    icon = Icons.Rounded.BlurOn,
                    title = stringResource(R.string.bitchord_style_player_blur),
                    subtitle = stringResource(R.string.bitchord_style_player_blur_subtitle),
                    trailing = {
                        Switch(
                            checked = bitChordStylePlayerBlur,
                            onCheckedChange = AppSettings::setBitChordStylePlayerBlur,
                        )
                    },
                    onClick = { AppSettings.setBitChordStylePlayerBlur(!bitChordStylePlayerBlur) },
                )
                RowDivider()
                FullBleedArtworkBottomBlurSettingsRow(fullBleedArtworkBottomBlurStrengthDp, !bitChordStylePlayerBlur)
                RowDivider()
                SettingsRow(
                    icon = Icons.Rounded.Album,
                    title = stringResource(R.string.portrait_cover_art),
                    subtitle = stringResource(R.string.portrait_cover_art_subtitle),
                    trailing = {
                        Switch(
                            checked = portraitCoverArt,
                            onCheckedChange = AppSettings::setPortraitCoverArt,
                        )
                    },
                    onClick = { AppSettings.setPortraitCoverArt(!portraitCoverArt) },
                )
                RowDivider()
                SettingsRow(
                    icon = Icons.Rounded.Gradient,
                    title = stringResource(R.string.full_bleed_panels_square_backdrop),
                    subtitle = stringResource(R.string.full_bleed_panels_square_backdrop_subtitle),
                    trailing = {
                        Switch(
                            checked = fullBleedPanelsUseSquareBackdrop,
                            onCheckedChange = AppSettings::setFullBleedPanelsUseSquareBackdrop,
                        )
                    },
                    onClick = {
                        AppSettings.setFullBleedPanelsUseSquareBackdrop(!fullBleedPanelsUseSquareBackdrop)
                    },
                )
                RowDivider()
                SettingsRow(
                    icon = Icons.Rounded.FastForward,
                    title = stringResource(R.string.animate_full_screen_artwork_on_track_change),
                    subtitle = stringResource(R.string.animate_full_screen_artwork_on_track_change_subtitle),
                    trailing = {
                        Switch(
                            checked = animateFullScreenArtworkOnTrackChange,
                            onCheckedChange = AppSettings::setAnimateFullScreenArtworkOnTrackChange,
                        )
                    },
                    onClick = {
                        AppSettings.setAnimateFullScreenArtworkOnTrackChange(!animateFullScreenArtworkOnTrackChange)
                    },
                )
                RowDivider()
            }
            NowPlayingSkinSetting(
                selected = nowPlayingSkin,
                retroBackground = retroPlayerBackground,
                onOpenRetroBackground = { showRetroPlayerBackgroundPicker = true },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.ViewStream,
                title = stringResource(R.string.preserve_artwork_shape_in_compact_transitions),
                subtitle = stringResource(R.string.preserve_artwork_shape_in_compact_transitions_subtitle),
                trailing = {
                    Switch(
                        checked = preserveArtworkShapeInCompactTransitions,
                        onCheckedChange = AppSettings::setPreserveArtworkShapeInCompactTransitions,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = {
                    AppSettings.setPreserveArtworkShapeInCompactTransitions(!preserveArtworkShapeInCompactTransitions)
                },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.Album,
                title = stringResource(R.string.keep_artwork_full_size_paused),
                subtitle = stringResource(R.string.keep_artwork_full_size_paused_subtitle),
                trailing = {
                    Switch(
                        checked = keepArtworkFullSizeWhenPaused,
                        onCheckedChange = AppSettings::setKeepArtworkFullSizeWhenPaused,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = {
                    AppSettings.setKeepArtworkFullSizeWhenPaused(!keepArtworkFullSizeWhenPaused)
                },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.Gradient,
                title = stringResource(R.string.legacy_mesh_gradient),
                subtitle = stringResource(R.string.legacy_mesh_gradient_subtitle),
                trailing = {
                    Switch(
                        checked = legacyMeshGradient,
                        onCheckedChange = AppSettings::setLegacyMeshGradient,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = { AppSettings.setLegacyMeshGradient(!legacyMeshGradient) },
            )

            RowDivider()
            SettingsRow(
                icon = Icons.AutoMirrored.Rounded.Notes,
                title = stringResource(R.string.synced_lyrics),
                subtitle = stringResource(R.string.synced_lyrics_subtitle),
                trailing = {
                    Switch(
                        checked = syncedLyrics,
                        onCheckedChange = AppSettings::setSyncedLyrics,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = { AppSettings.setSyncedLyrics(!syncedLyrics) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.Search,
                title = stringResource(R.string.auto_select_synced_lyrics_search_result),
                subtitle = stringResource(R.string.auto_select_synced_lyrics_search_result_subtitle),
                trailing = {
                    Switch(
                        checked = autoSelectSyncedLyricsSearchResult,
                        onCheckedChange = AppSettings::setAutoSelectSyncedLyricsSearchResult,
                    )
                },
                onClick = {
                    AppSettings.setAutoSelectSyncedLyricsSearchResult(!autoSelectSyncedLyricsSearchResult)
                },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.Language,
                title = stringResource(R.string.show_lyrics_source_switcher),
                subtitle = stringResource(R.string.show_lyrics_source_switcher_subtitle),
                trailing = {
                    Switch(
                        checked = showLyricsSourceSwitcher,
                        onCheckedChange = AppSettings::setShowLyricsSourceSwitcher,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = { AppSettings.setShowLyricsSourceSwitcher(!showLyricsSourceSwitcher) },
            )
            RowDivider()
            LyricsEditorArtworkColorSettingsRow()
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.Search,
                title = stringResource(R.string.lyrics_globe_opens_search),
                subtitle = stringResource(R.string.lyrics_globe_opens_search_subtitle),
                trailing = {
                    Switch(
                        checked = lyricsGlobeOpensSearch,
                        onCheckedChange = AppSettings::setLyricsGlobeOpensSearch,
                    )
                },
                onClick = { AppSettings.setLyricsGlobeOpensSearch(!lyricsGlobeOpensSearch) },
            )
            if (lyricsGlobeOpensSearch) {
                RowDivider()
                SettingsRow(
                    icon = Icons.Rounded.Search,
                    title = stringResource(R.string.lyrics_globe_auto_search),
                    subtitle = stringResource(R.string.lyrics_globe_auto_search_subtitle),
                    trailing = {
                        Switch(
                            checked = lyricsGlobeAutoSearch,
                            onCheckedChange = AppSettings::setLyricsGlobeAutoSearch,
                        )
                    },
                    onClick = { AppSettings.setLyricsGlobeAutoSearch(!lyricsGlobeAutoSearch) },
                )
            }
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.Language,
                title = stringResource(R.string.lyrics_translation_plamo),
                subtitle = stringResource(R.string.lyrics_translation_plamo_subtitle),
                trailing = {
                    Switch(
                        checked = translateLyricsWithPlamo,
                        onCheckedChange = AppSettings::setTranslateLyricsWithPlamo,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = { AppSettings.setTranslateLyricsWithPlamo(!translateLyricsWithPlamo) },
            )
            RowDivider()
            PlamoModelSettingsRow(
                downloaded = plamoModelPresent,
                partialBytes = plamoPartialBytes,
                progressPercent = plamoDownloadPercent,
                canDownload = PlamoLyricsTranslation.canDownload(context),
                onClick = { showPlamoModelDialog = true },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.VisibilityOff,
                title = stringResource(R.string.hide_lyrics_translation_progress),
                subtitle = stringResource(R.string.hide_lyrics_translation_progress_subtitle),
                trailing = {
                    Switch(
                        checked = hideLyricsTranslationProgress,
                        onCheckedChange = AppSettings::setHideLyricsTranslationProgress,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = { AppSettings.setHideLyricsTranslationProgress(!hideLyricsTranslationProgress) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.FastForward,
                title = stringResource(R.string.lyrics_sync_five_second_seek),
                subtitle = stringResource(R.string.lyrics_sync_five_second_seek_subtitle),
                trailing = {
                    Switch(
                        checked = lyricsSyncFiveSecondSeek,
                        onCheckedChange = AppSettings::setLyricsSyncFiveSecondSeek,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = { AppSettings.setLyricsSyncFiveSecondSeek(!lyricsSyncFiveSecondSeek) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.AutoMirrored.Rounded.Notes,
                title = stringResource(R.string.auto_show_lyrics_on_playback),
                subtitle = stringResource(R.string.auto_show_lyrics_on_playback_subtitle),
                trailing = {
                    Switch(
                        checked = autoShowLyricsOnPlayback,
                        onCheckedChange = AppSettings::setAutoShowLyricsOnPlayback,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = { AppSettings.setAutoShowLyricsOnPlayback(!autoShowLyricsOnPlayback) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.AutoMirrored.Rounded.Notes,
                title = stringResource(R.string.auto_fetch_lyrics_on_youtube_playback),
                subtitle = stringResource(R.string.auto_fetch_lyrics_on_youtube_playback_subtitle),
                trailing = {
                    Switch(
                        checked = autoFetchLyricsOnYoutubePlayback,
                        onCheckedChange = AppSettings::setAutoFetchLyricsOnYoutubePlayback,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = { AppSettings.setAutoFetchLyricsOnYoutubePlayback(!autoFetchLyricsOnYoutubePlayback) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.Search,
                title = stringResource(R.string.lyrics_web_search_query),
                subtitle = stringResource(R.string.lyrics_web_search_query_subtitle),
                value = lyricsWebSearchQuery,
                trailing = { Chevron() },
                onClick = { showLyricsWebSearchQueryDialog = true },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.AutoMirrored.Rounded.Notes,
                title = stringResource(R.string.player_lyrics_strip),
                subtitle = stringResource(R.string.player_lyrics_strip_subtitle),
                trailing = {
                    Switch(
                        checked = showPlayerLyricsStrip,
                        onCheckedChange = AppSettings::setShowPlayerLyricsStrip,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = { AppSettings.setShowPlayerLyricsStrip(!showPlayerLyricsStrip) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.AutoMirrored.Rounded.Notes,
                title = stringResource(R.string.hide_player_lyrics_strip_chevron),
                subtitle = stringResource(R.string.hide_player_lyrics_strip_chevron_subtitle),
                trailing = {
                    Switch(
                        checked = hidePlayerLyricsStripChevron,
                        onCheckedChange = AppSettings::setHidePlayerLyricsStripChevron,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = { AppSettings.setHidePlayerLyricsStripChevron(!hidePlayerLyricsStripChevron) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.AutoMirrored.Rounded.Notes,
                title = stringResource(R.string.artwork_tap_action),
                subtitle = stringResource(R.string.artwork_tap_action_subtitle),
                value = stringResource(artworkTapAction.labelRes),
                onClick = { showArtworkTapActionPicker = true },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.AutoMirrored.Rounded.Notes,
                title = stringResource(R.string.lyrics_replace_artwork_only),
                subtitle = stringResource(R.string.lyrics_replace_artwork_only_subtitle),
                trailing = {
                    Switch(
                        checked = lyricsReplaceArtworkOnly,
                        onCheckedChange = AppSettings::setLyricsReplaceArtworkOnly,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = { AppSettings.setLyricsReplaceArtworkOnly(!lyricsReplaceArtworkOnly) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.AutoMirrored.Rounded.Notes,
                title = stringResource(R.string.hide_player_header_during_lyrics),
                subtitle = stringResource(R.string.hide_player_header_during_lyrics_subtitle),
                trailing = {
                    Switch(
                        checked = hidePlayerHeaderDuringLyrics,
                        onCheckedChange = AppSettings::setHidePlayerHeaderDuringLyrics,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = { AppSettings.setHidePlayerHeaderDuringLyrics(!hidePlayerHeaderDuringLyrics) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.Close,
                title = stringResource(R.string.show_lyrics_close_button),
                subtitle = stringResource(R.string.show_lyrics_close_button_subtitle),
                trailing = {
                    Switch(
                        checked = showLyricsCloseButton,
                        onCheckedChange = AppSettings::setShowLyricsCloseButton,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = { AppSettings.setShowLyricsCloseButton(!showLyricsCloseButton) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.AutoMirrored.Rounded.Notes,
                title = stringResource(R.string.prefer_embedded_local_lyrics),
                subtitle = stringResource(R.string.prefer_embedded_local_lyrics_subtitle),
                trailing = {
                    Switch(
                        checked = preferEmbeddedLocalLyrics,
                        onCheckedChange = AppSettings::setPreferEmbeddedLocalLyrics,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = { AppSettings.setPreferEmbeddedLocalLyrics(!preferEmbeddedLocalLyrics) },
            )
            // Nothing to choose between while the feature is off, and the
            // sources are third-party services being reached on the user's
            // connection — which is the part worth being able to narrow.
            if (syncedLyrics) {
                RowDivider()
                SettingsRow(
                    icon = Icons.AutoMirrored.Rounded.Notes,
                    title = stringResource(R.string.hide_lyrics_status_text),
                    subtitle = stringResource(R.string.hide_lyrics_status_text_subtitle),
                    trailing = {
                        Switch(
                            checked = hideLyricsStatusText,
                            onCheckedChange = AppSettings::setHideLyricsStatusText,
                            colors = SwitchDefaults.colors(
                                checkedTrackColor = MaterialTheme.colorScheme.primary,
                                checkedBorderColor = MaterialTheme.colorScheme.primary,
                            ),
                        )
                    },
                    onClick = { AppSettings.setHideLyricsStatusText(!hideLyricsStatusText) },
                )
                RowDivider()
            }
            SettingsRow(
                icon = Icons.AutoMirrored.Rounded.Notes,
                title = stringResource(R.string.hide_lyrics_saved_message),
                subtitle = stringResource(R.string.hide_lyrics_saved_message_subtitle),
                trailing = {
                    Switch(
                        checked = hideLyricsSavedMessage,
                        onCheckedChange = AppSettings::setHideLyricsSavedMessage,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = { AppSettings.setHideLyricsSavedMessage(!hideLyricsSavedMessage) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.AutoMirrored.Rounded.Notes,
                title = stringResource(R.string.hide_lyrics_unavailable_label),
                subtitle = stringResource(R.string.hide_lyrics_unavailable_label_subtitle),
                trailing = {
                    Switch(
                        checked = hideLyricsUnavailableLabel,
                        onCheckedChange = AppSettings::setHideLyricsUnavailableLabel,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = { AppSettings.setHideLyricsUnavailableLabel(!hideLyricsUnavailableLabel) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.MusicNote,
                title = stringResource(R.string.hide_lyrics_gap_note),
                subtitle = stringResource(R.string.hide_lyrics_gap_note_subtitle),
                trailing = {
                    Switch(
                        checked = hideLyricsGapNote,
                        onCheckedChange = AppSettings::setHideLyricsGapNote,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = { AppSettings.setHideLyricsGapNote(!hideLyricsGapNote) },
            )
            if (hideLyricsSavedMessage || hideLyricsUnavailableLabel) {
                RowDivider()
                SettingsRow(
                    icon = Icons.Rounded.FastRewind,
                    title = stringResource(R.string.lyrics_show_previous),
                    subtitle = stringResource(R.string.lyrics_transport_visibility_subtitle),
                    trailing = {
                        Switch(
                            checked = showLyricsPreviousControl,
                            onCheckedChange = AppSettings::setShowLyricsPreviousControl,
                            colors = SwitchDefaults.colors(
                                checkedTrackColor = MaterialTheme.colorScheme.primary,
                                checkedBorderColor = MaterialTheme.colorScheme.primary,
                            ),
                        )
                    },
                    onClick = { AppSettings.setShowLyricsPreviousControl(!showLyricsPreviousControl) },
                )
                RowDivider()
                SettingsRow(
                    icon = if (showLyricsPlayPauseControl) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    title = stringResource(R.string.lyrics_show_play_pause),
                    subtitle = stringResource(R.string.lyrics_transport_visibility_subtitle),
                    trailing = {
                        Switch(
                            checked = showLyricsPlayPauseControl,
                            onCheckedChange = AppSettings::setShowLyricsPlayPauseControl,
                            colors = SwitchDefaults.colors(
                                checkedTrackColor = MaterialTheme.colorScheme.primary,
                                checkedBorderColor = MaterialTheme.colorScheme.primary,
                            ),
                        )
                    },
                    onClick = { AppSettings.setShowLyricsPlayPauseControl(!showLyricsPlayPauseControl) },
                )
                RowDivider()
                SettingsRow(
                    icon = Icons.Rounded.FastForward,
                    title = stringResource(R.string.lyrics_show_next),
                    subtitle = stringResource(R.string.lyrics_transport_visibility_subtitle),
                    trailing = {
                        Switch(
                            checked = showLyricsNextControl,
                            onCheckedChange = AppSettings::setShowLyricsNextControl,
                            colors = SwitchDefaults.colors(
                                checkedTrackColor = MaterialTheme.colorScheme.primary,
                                checkedBorderColor = MaterialTheme.colorScheme.primary,
                            ),
                        )
                    },
                    onClick = { AppSettings.setShowLyricsNextControl(!showLyricsNextControl) },
                )
                RowDivider()
                SettingsRow(
                    icon = Icons.Rounded.Tune,
                    title = stringResource(R.string.lyrics_transport_controls_centered),
                    subtitle = stringResource(R.string.lyrics_transport_controls_centered_subtitle),
                    trailing = {
                        Switch(
                            checked = lyricsTransportControlsCentered,
                            onCheckedChange = AppSettings::setLyricsTransportControlsCentered,
                            colors = SwitchDefaults.colors(
                                checkedTrackColor = MaterialTheme.colorScheme.primary,
                                checkedBorderColor = MaterialTheme.colorScheme.primary,
                            ),
                        )
                    },
                    onClick = {
                        AppSettings.setLyricsTransportControlsCentered(!lyricsTransportControlsCentered)
                    },
                )
                RowDivider()
                SettingsRow(
                    icon = Icons.Rounded.Tune,
                    title = stringResource(R.string.lyrics_transport_control_size),
                    subtitle = stringResource(R.string.lyrics_transport_control_size_subtitle),
                    trailing = {
                        Text(
                            text = stringResource(
                                R.string.lyrics_transport_control_size_value,
                                lyricsTransportControlSize.roundToInt(),
                            ),
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    },
                )
                Slider(
                    value = lyricsTransportControlSize,
                    onValueChange = AppSettings::setLyricsTransportControlSize,
                    steps = 49,
                    valueRange = 14f..64f,
                    modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 14.dp),
                )
            }
            // Source ordering and lyric lookup only matter while lyrics are on.
            if (syncedLyrics) {
                RowDivider()
            SettingsRow(
                icon = Icons.Rounded.BlurOn,
                title = stringResource(R.string.blur_unfocused_lyrics),
                subtitle = stringResource(R.string.blur_unfocused_lyrics_subtitle),
                    trailing = {
                        Switch(
                            checked = lyricsBlur,
                            onCheckedChange = AppSettings::setLyricsBlur,
                            colors = SwitchDefaults.colors(
                                checkedTrackColor = MaterialTheme.colorScheme.primary,
                                checkedBorderColor = MaterialTheme.colorScheme.primary,
                            ),
                        )
                    },
                    onClick = { AppSettings.setLyricsBlur(!lyricsBlur) },
                )
                if (lyricsBlur) {
                    SettingsRow(
                        icon = Icons.Rounded.BlurOn,
                        title = stringResource(R.string.lyrics_blur_strength),
                        subtitle = stringResource(R.string.lyrics_blur_strength_subtitle),
                        value = stringResource(
                            R.string.lyrics_blur_strength_value,
                            (lyricsBlurStrength * 100).roundToInt(),
                        ),
                    )
                    Slider(
                        value = lyricsBlurStrength,
                        onValueChange = AppSettings::setLyricsBlurStrength,
                        valueRange = 0.25f..2f,
                        steps = 6,
                        modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 14.dp),
                    )
                }
                RowDivider()
                SettingsRow(
                    icon = Icons.Rounded.FileDownload,
                    title = stringResource(R.string.auto_embed_lyrics),
                    subtitle = stringResource(R.string.auto_embed_lyrics_subtitle),
                    trailing = {
                        Switch(
                            checked = autoEmbedLyrics,
                            onCheckedChange = AppSettings::setAutoEmbedLyrics,
                            colors = SwitchDefaults.colors(
                                checkedTrackColor = MaterialTheme.colorScheme.primary,
                                checkedBorderColor = MaterialTheme.colorScheme.primary,
                            ),
                        )
                    },
                    onClick = { AppSettings.setAutoEmbedLyrics(!autoEmbedLyrics) },
                )
                RowDivider()
                SettingsRow(
                    icon = Icons.Rounded.Language,
                    title = stringResource(R.string.lyrics_extensions_enabled),
                    subtitle = stringResource(R.string.lyrics_extensions_enabled_subtitle),
                    trailing = {
                        Switch(
                            checked = lyricsExtensionsEnabled,
                            onCheckedChange = AppSettings::setLyricsExtensionsEnabled,
                            colors = SwitchDefaults.colors(
                                checkedTrackColor = MaterialTheme.colorScheme.primary,
                                checkedBorderColor = MaterialTheme.colorScheme.primary,
                            ),
                        )
                    },
                    onClick = { AppSettings.setLyricsExtensionsEnabled(!lyricsExtensionsEnabled) },
                )
                RowDivider()
                SettingsRow(
                    icon = Icons.Rounded.Language,
                    title = stringResource(R.string.lyrics_sources),
                    subtitle = lyricsSourceOrder
                        .filter { it in lyricsSources }
                        .joinToString(", ") { it.label }
                        .ifEmpty { stringResource(R.string.no_lyrics_sources_enabled) },
                    trailing = { Chevron() },
                    onClick = onLyricsSources,
                )
                RowDivider()
                SettingsRow(
                    icon = Icons.Rounded.DeleteSweep,
                    title = stringResource(R.string.remove_netease_lyric_credits),
                    subtitle = stringResource(R.string.remove_netease_lyric_credits_subtitle),
                    trailing = {
                        Switch(
                            checked = removeNeteaseLyricCredits,
                            onCheckedChange = AppSettings::setRemoveNeteaseLyricCredits,
                            colors = SwitchDefaults.colors(
                                checkedTrackColor = MaterialTheme.colorScheme.primary,
                                checkedBorderColor = MaterialTheme.colorScheme.primary,
                            ),
                        )
                    },
                    onClick = { AppSettings.setRemoveNeteaseLyricCredits(!removeNeteaseLyricCredits) },
                )
                RowDivider()
                SettingsRow(
                    icon = Icons.Rounded.Language,
                    title = stringResource(R.string.keep_japanese_netease_lyrics),
                    subtitle = stringResource(R.string.keep_japanese_netease_lyrics_subtitle),
                    trailing = {
                        Switch(
                            checked = keepJapaneseNeteaseLyricLines,
                            onCheckedChange = AppSettings::setKeepJapaneseNeteaseLyricLines,
                            colors = SwitchDefaults.colors(
                                checkedTrackColor = MaterialTheme.colorScheme.primary,
                                checkedBorderColor = MaterialTheme.colorScheme.primary,
                            ),
                        )
                    },
                    onClick = { AppSettings.setKeepJapaneseNeteaseLyricLines(!keepJapaneseNeteaseLyricLines) },
                )
                RowDivider()
                SettingsRow(
                    icon = Icons.Rounded.DeleteSweep,
                    title = stringResource(R.string.remove_netease_brace_credits),
                    subtitle = stringResource(R.string.remove_netease_brace_credits_subtitle),
                    trailing = {
                        Switch(
                            checked = removeNeteaseLeadingBraceCredits,
                            onCheckedChange = AppSettings::setRemoveNeteaseLeadingBraceCredits,
                            colors = SwitchDefaults.colors(
                                checkedTrackColor = MaterialTheme.colorScheme.primary,
                                checkedBorderColor = MaterialTheme.colorScheme.primary,
                            ),
                        )
                    },
                    onClick = { AppSettings.setRemoveNeteaseLeadingBraceCredits(!removeNeteaseLeadingBraceCredits) },
                )
                RowDivider()
                SettingsRow(
                    icon = Icons.Rounded.Language,
                    title = stringResource(R.string.netease_japanese_kanji),
                    subtitle = stringResource(R.string.netease_japanese_kanji_subtitle),
                    trailing = {
                        Switch(
                            checked = convertNeteaseToJapaneseKanji,
                            onCheckedChange = AppSettings::setConvertNeteaseToJapaneseKanji,
                            colors = SwitchDefaults.colors(
                                checkedTrackColor = MaterialTheme.colorScheme.primary,
                                checkedBorderColor = MaterialTheme.colorScheme.primary,
                            ),
                        )
                    },
                    onClick = { AppSettings.setConvertNeteaseToJapaneseKanji(!convertNeteaseToJapaneseKanji) },
                )
                RowDivider()
                SettingsRow(
                    icon = Icons.Rounded.DeleteSweep,
                    title = stringResource(R.string.remove_qq_music_lyric_metadata),
                    subtitle = stringResource(R.string.remove_qq_music_lyric_metadata_subtitle),
                    trailing = {
                        Switch(
                            checked = removeQqMusicLyricMetadata,
                            onCheckedChange = AppSettings::setRemoveQqMusicLyricMetadata,
                            colors = SwitchDefaults.colors(
                                checkedTrackColor = MaterialTheme.colorScheme.primary,
                                checkedBorderColor = MaterialTheme.colorScheme.primary,
                            ),
                        )
                    },
                    onClick = { AppSettings.setRemoveQqMusicLyricMetadata(!removeQqMusicLyricMetadata) },
                )
                RowDivider()
                SettingsRow(
                    icon = Icons.Rounded.DeleteSweep,
                    title = stringResource(R.string.remove_qq_music_timestamp_artifacts),
                    subtitle = stringResource(R.string.remove_qq_music_timestamp_artifacts_subtitle),
                    trailing = {
                        Switch(
                            checked = removeQqMusicTimestampArtifacts,
                            onCheckedChange = AppSettings::setRemoveQqMusicTimestampArtifacts,
                            colors = SwitchDefaults.colors(
                                checkedTrackColor = MaterialTheme.colorScheme.primary,
                                checkedBorderColor = MaterialTheme.colorScheme.primary,
                            ),
                        )
                    },
                    onClick = {
                        AppSettings.setRemoveQqMusicTimestampArtifacts(!removeQqMusicTimestampArtifacts)
                    },
                )
                RowDivider()
                SettingsRow(
                    icon = Icons.Rounded.Language,
                    title = stringResource(R.string.followlyrics_japanese_kanji),
                    subtitle = stringResource(R.string.followlyrics_japanese_kanji_subtitle),
                    trailing = {
                        Switch(
                            checked = convertFollowLyricsToJapaneseKanji,
                            onCheckedChange = AppSettings::setConvertFollowLyricsToJapaneseKanji,
                            colors = SwitchDefaults.colors(
                                checkedTrackColor = MaterialTheme.colorScheme.primary,
                                checkedBorderColor = MaterialTheme.colorScheme.primary,
                            ),
                        )
                    },
                    onClick = {
                        AppSettings.setConvertFollowLyricsToJapaneseKanji(!convertFollowLyricsToJapaneseKanji)
                    },
                )
                RowDivider()
                SettingsRow(
                    icon = Icons.Rounded.DeleteSweep,
                    title = stringResource(R.string.remove_followlyrics_credit_rows),
                    subtitle = stringResource(R.string.remove_followlyrics_credit_rows_subtitle),
                    trailing = {
                        Switch(
                            checked = removeFollowLyricsCreditRows,
                            onCheckedChange = AppSettings::setRemoveFollowLyricsCreditRows,
                            colors = SwitchDefaults.colors(
                                checkedTrackColor = MaterialTheme.colorScheme.primary,
                                checkedBorderColor = MaterialTheme.colorScheme.primary,
                            ),
                        )
                    },
                    onClick = { AppSettings.setRemoveFollowLyricsCreditRows(!removeFollowLyricsCreditRows) },
                )
                RowDivider()
                SettingsRow(
                    icon = Icons.Rounded.Language,
                    title = stringResource(R.string.followlyrics_simplified_japanese_kanji),
                    subtitle = stringResource(R.string.followlyrics_simplified_japanese_kanji_subtitle),
                    trailing = {
                        Switch(
                            checked = convertFollowLyricsSimplifiedToJapaneseKanji,
                            onCheckedChange = AppSettings::setConvertFollowLyricsSimplifiedToJapaneseKanji,
                            colors = SwitchDefaults.colors(
                                checkedTrackColor = MaterialTheme.colorScheme.primary,
                                checkedBorderColor = MaterialTheme.colorScheme.primary,
                            ),
                        )
                    },
                    onClick = {
                        AppSettings.setConvertFollowLyricsSimplifiedToJapaneseKanji(
                            !convertFollowLyricsSimplifiedToJapaneseKanji,
                        )
                    },
                )
                RowDivider()
                SettingsRow(
                    icon = Icons.Rounded.Language,
                    title = stringResource(R.string.kugou_japanese_kanji),
                    subtitle = stringResource(R.string.kugou_japanese_kanji_subtitle),
                    trailing = {
                        Switch(
                            checked = convertKugouToJapaneseKanji,
                            onCheckedChange = AppSettings::setConvertKugouToJapaneseKanji,
                            colors = SwitchDefaults.colors(
                                checkedTrackColor = MaterialTheme.colorScheme.primary,
                                checkedBorderColor = MaterialTheme.colorScheme.primary,
                            ),
                        )
                    },
                    onClick = { AppSettings.setConvertKugouToJapaneseKanji(!convertKugouToJapaneseKanji) },
                )
                RowDivider()
                SettingsRow(
                    icon = Icons.Rounded.DeleteSweep,
                    title = stringResource(R.string.remove_kugou_lyric_metadata),
                    subtitle = stringResource(R.string.remove_kugou_lyric_metadata_subtitle),
                    trailing = {
                        Switch(
                            checked = removeKugouLyricMetadata,
                            onCheckedChange = AppSettings::setRemoveKugouLyricMetadata,
                            colors = SwitchDefaults.colors(
                                checkedTrackColor = MaterialTheme.colorScheme.primary,
                                checkedBorderColor = MaterialTheme.colorScheme.primary,
                            ),
                        )
                    },
                    onClick = { AppSettings.setRemoveKugouLyricMetadata(!removeKugouLyricMetadata) },
                )
                KuwoTrailingTimestampSettingRow()
                LyricsTraditionalKanjiSettingRow()
            }
        }

        SettingsGroup(header = stringResource(R.string.main_navigation_tabs)) {
            val startupTitle = stringResource(when (startupTab) {
                MainNavigationTab.SONGS -> R.string.songs
                MainNavigationTab.ALBUMS -> R.string.albums
                MainNavigationTab.ARTISTS -> R.string.artists
                MainNavigationTab.LIBRARY -> R.string.library
                MainNavigationTab.SEARCH -> R.string.search
                MainNavigationTab.ALBUM_ARTISTS -> R.string.album_artists
                MainNavigationTab.FOLDERS -> R.string.folders
                MainNavigationTab.RADIO -> R.string.radio
                MainNavigationTab.HOME -> R.string.listen_now
                MainNavigationTab.GENRES -> R.string.genres
                MainNavigationTab.SERVICES -> R.string.services
                MainNavigationTab.COMPOSERS -> R.string.details_composer
                MainNavigationTab.YEARS -> R.string.details_year
                MainNavigationTab.RECORD_LABELS -> R.string.details_publisher
            })
            SettingsRow(
                icon = Icons.Rounded.MusicNote,
                title = stringResource(R.string.startup_tab),
                subtitle = stringResource(R.string.startup_tab_subtitle),
                value = startupTitle,
                onClick = { showStartupTabPicker = true },
            )
            RowDivider()
            mainTabOrder.filterNot { it == MainNavigationTab.SERVICES }.forEachIndexed { index, tab ->
                if (index > 0) RowDivider()
                val titleRes = when (tab) {
                    MainNavigationTab.SONGS -> R.string.songs
                    MainNavigationTab.ALBUMS -> R.string.albums
                    MainNavigationTab.ARTISTS -> R.string.artists
                    MainNavigationTab.LIBRARY -> R.string.library
                    MainNavigationTab.SEARCH -> R.string.search
                    MainNavigationTab.ALBUM_ARTISTS -> R.string.album_artists
                    MainNavigationTab.FOLDERS -> R.string.folders
                    MainNavigationTab.RADIO -> R.string.radio
                    MainNavigationTab.HOME -> R.string.listen_now
                    MainNavigationTab.GENRES -> R.string.genres
                    MainNavigationTab.SERVICES -> R.string.services
                    MainNavigationTab.COMPOSERS -> R.string.details_composer
                    MainNavigationTab.YEARS -> R.string.details_year
                    MainNavigationTab.RECORD_LABELS -> R.string.details_publisher
                }
                val icon = when (tab) {
                    MainNavigationTab.SONGS -> Icons.Rounded.MusicNote
                    MainNavigationTab.ALBUMS -> Icons.Rounded.Album
                    MainNavigationTab.ARTISTS -> Icons.Rounded.Person
                    MainNavigationTab.LIBRARY -> Icons.Rounded.LibraryMusic
                    MainNavigationTab.SEARCH -> BitChordIcons.Search
                    MainNavigationTab.ALBUM_ARTISTS -> BitChordIcons.AlbumArtist
                    MainNavigationTab.FOLDERS -> Icons.Rounded.Folder
                    MainNavigationTab.RADIO -> Icons.Rounded.Radio
                    MainNavigationTab.HOME -> Icons.Rounded.Home
                    MainNavigationTab.GENRES -> Icons.Rounded.LocalOffer
                    MainNavigationTab.SERVICES -> Icons.Rounded.Headphones
                    MainNavigationTab.COMPOSERS -> Icons.Rounded.MusicNote
                    MainNavigationTab.YEARS -> Icons.Rounded.CalendarToday
                    MainNavigationTab.RECORD_LABELS -> Icons.Rounded.LocalOffer
                }
                val checked = tab.localLibraryTabForSettings()?.let { it in localTabs } ?: (tab in visibleMainTabs)
                val visibleMainCount = visibleMainTabs.size + if (
                    MainNavigationTab.entries.any { mainTab ->
                        mainTab.localLibraryTabForSettings()?.let { it in localTabs } == true
                    }
                ) 1 else 0
                SettingsRow(
                    icon = icon,
                    title = stringResource(titleRes),
                    subtitle = stringResource(R.string.navigation_tab_order_subtitle),
                    enabled = checked || visibleMainCount > 1,
                    trailing = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                enabled = index > 0,
                                onClick = { AppSettings.moveMainNavigationTab(tab, -1) },
                            ) {
                                Icon(
                                    Icons.Rounded.ArrowUpward,
                                    stringResource(R.string.move_up),
                                    tint = if (index > 0) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.outlineVariant,
                                )
                            }
                            IconButton(
                                enabled = index < mainTabOrder.count { it != MainNavigationTab.SERVICES } - 1,
                                onClick = { AppSettings.moveMainNavigationTab(tab, 1) },
                            ) {
                                Icon(
                                    Icons.Rounded.ArrowDownward,
                                    stringResource(R.string.move_down),
                                    tint = if (index < mainTabOrder.count { it != MainNavigationTab.SERVICES } - 1) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.outlineVariant,
                                )
                            }
                            Switch(
                                checked = checked,
                                enabled = checked || visibleMainTabs.size > 1,
                                onCheckedChange = { AppSettings.setMainNavigationTabVisible(tab, it) },
                                colors = SwitchDefaults.colors(
                                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                                    checkedBorderColor = MaterialTheme.colorScheme.primary,
                                ),
                            )
                        }
                    },
                )
            }
            RowDivider()
            MainNavigationLucideIconSettingsRows()
            SettingsRow(
                icon = Icons.Rounded.Radio,
                title = stringResource(R.string.hide_radio_top_labels),
                subtitle = stringResource(R.string.hide_radio_top_labels_subtitle),
                trailing = {
                    Switch(
                        checked = hideRadioTopLabels,
                        onCheckedChange = AppSettings::setHideRadioTopLabels,
                    )
                },
                onClick = { AppSettings.setHideRadioTopLabels(!hideRadioTopLabels) },
            )
        }

        SettingsGroup(header = stringResource(R.string.performance)) {
            SettingsRow(
                icon = BitChordIcons.Performance,
                title = stringResource(R.string.high_performance_mode),
                subtitle = if (highPerformanceMode) {
                    stringResource(R.string.high_performance_active, selectedPerformanceRefreshRate)
                } else {
                    stringResource(R.string.high_performance_subtitle)
                },
                badge = stringResource(R.string.beta),
                trailing = {
                    Switch(
                        checked = highPerformanceMode,
                        onCheckedChange = { enabled ->
                            if (enabled) {
                                showPerformanceWarning = true
                            } else {
                                AppSettings.setHighPerformanceMode(false)
                            }
                        },
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = {
                    if (highPerformanceMode) {
                        AppSettings.setHighPerformanceMode(false)
                    } else {
                        showPerformanceWarning = true
                    }
                },
            )
            if (highPerformanceMode) {
                RowDivider()
                SettingsRow(
                    icon = BitChordIcons.FrameRate,
                    title = stringResource(R.string.refresh_rate),
                )
                SegmentedControl(
                    options = supportedRefreshRates.map { "$it Hz" },
                    selectedIndex = supportedRefreshRates.indexOf(selectedPerformanceRefreshRate),
                    onSelect = { index ->
                        AppSettings.setPerformanceRefreshRate(supportedRefreshRates[index])
                    },
                    modifier = Modifier.padding(
                        start = TEXT_INSET,
                        end = ROW_INSET,
                        bottom = 14.dp,
                    ),
                )
            }
        }

        SourcesSettingsGroup(onClick = onManageSources)

        if (WatchInstaller.available(context)) {
            WearOsSettingsRow(onClick = onWearOs)
        }

        if (!context.packageName.endsWith(".nointernet")) {
            MusicServersSettingsGroup(
                onClick = { showMusicServersSheet = true },
            )
        }

        LocalMusicSettingsGroup(
            libraryCategories = libraryCategories,
            libraryCategoryOrder = libraryCategoryOrder,
            localTabs = localTabs,
            localTabOrder = localTabOrder,
            localFolderHierarchy = localFolderHierarchy,
            rememberLastOpenedFolder = rememberLastOpenedFolder,
            includeRemoteSourceMediaInLibrary = includeRemoteSourceMediaInLibrary,
            localMusicFolderRoots = localMusicFolderRoots,
            allFilesAccessEnabled = allFilesAccessGranted,
            fullScreenCollectionArtwork = fullScreenCollectionArtwork,
            refreshPlaylistTagsOnPull = refreshPlaylistTagsOnPull,
            playlistRefreshIndicatorStyle = playlistRefreshIndicatorStyle,
            hideLocalQuickSearch = hideLocalQuickSearch,
            smartPlaylistsEnabled = smartPlaylistsEnabled,
            hideCollectionTopBar = hideCollectionTopBar,
            hideFloatingCollectionControls = hideFloatingCollectionControls,
            artistsOpenAlbums = artistsOpenAlbums,
            shuffleArtistAlbums = shuffleArtistAlbums,
            onlineAlbumArtistArtwork = onlineAlbumArtistArtwork,
            artistDeezerArtworkEnabled = artistDeezerArtworkEnabled,
            playerArtistPageModeLabel = playerArtistPageModeLabel,
            artistSlashSeparators = artistSlashSeparators,
            showLocalArtistSections = showLocalArtistSections,
            showArtistRecommendations = showArtistRecommendations,
            showArtistOverview = showArtistOverview,
            centerArtistDetailName = centerArtistDetailName,
            hideArtistAudienceStats = hideArtistAudienceStats,
            filterNonMusicAudio = filterNonMusicAudio,
            localMusicMinimumDurationSeconds = localMusicMinimumDurationSeconds,
            keepWavWhenFilteringNonMusicAudio = keepWavWhenFilteringNonMusicAudio,
            autoFitLibraryPlaylistNames = autoFitLibraryPlaylistNames,
            showPlaylistSongArtwork = showPlaylistSongArtwork,
            showCollectionSongArtwork = showCollectionSongArtwork,
            localSearchCollectionSongArtwork = localSearchCollectionSongArtwork,
            localSearchFullScreenArtwork = localSearchFullScreenArtwork,
            showPlayHistorySongArtwork = showPlayHistorySongArtwork,
            songsShuffleFloatingButton = songsShuffleFloatingButton,
            keepCollectionArtworkAspectRatio = keepCollectionArtworkAspectRatio,
            localizeLibraryCollectionCount = localizeLibraryCollectionCount,
            localizeLibraryAllLabel = localizeLibraryAllLabel,
            whiteCollectionActionButtons = whiteCollectionActionButtons,
            whiteCollectionPlayButton = whiteCollectionPlayButton,
            hidePlaylistPlayButtonLabel = hidePlaylistPlayButtonLabel,
            hideLibraryNewPlaylistTapLabel = hideLibraryNewPlaylistTapLabel,
            onManageFolders = { showManageFoldersSheet = true },
            onManageHomeExcludedFolders = { showHomeExcludedFoldersSheet = true },
            onChooseMusicFolder = { musicFolderRootPicker.launch(null) },
            onRemoveMusicFolder = { path ->
                LocalFolderGrantStore.removeRoot(context, path)
                AppSettings.removeLocalMusicFolderPath(path)
            },
            onOpenArtistSignatureEditor = { showArtistSignatureEditor = true },
            onOpenSpotifyCanvasSetup = { showSpotifyCanvasEditor = true },
            onChoosePlayerArtistPageMode = { showPlayerArtistPageModeDialog = true },
            onManageArtistSlashExceptions = { showArtistSlashSeparatorExceptionsDialog = true },
            onChoosePlaylistRefreshIndicatorStyle = { showPlaylistRefreshIndicatorStyleDialog = true },
        )

        SettingsGroup(header = stringResource(R.string.storage)) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                SettingsRow(
                    icon = Icons.Rounded.FolderSpecial,
                    title = stringResource(R.string.all_files_access),
                    subtitle = stringResource(R.string.all_files_access_warning_body),
                    value = stringResource(
                        if (allFilesAccessGranted) R.string.all_files_access_granted
                        else R.string.all_files_access_not_granted,
                    ),
                    onClick = openAllFilesAccessSettings,
                )
                RowDivider()
            }
            SettingsRow(
                icon = Icons.Rounded.FileDownload,
                title = stringResource(R.string.download_wifi_only),
                trailing = {
                    Switch(
                        checked = wifiOnlyDownloads,
                        onCheckedChange = AppSettings::setWifiOnlyDownloads,
                    )
                },
                onClick = { AppSettings.setWifiOnlyDownloads(!wifiOnlyDownloads) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.FileDownload,
                title = stringResource(R.string.download_storage_mode),
                subtitle = stringResource(R.string.download_storage_mode_subtitle),
                value = stringResource(
                    if (downloadStorageMode == DownloadStorageMode.SOURCE_BEST_TO_FOLDER) {
                        R.string.download_storage_source_best
                    } else {
                        R.string.download_storage_app_managed
                    },
                ),
                onClick = {
                    AppSettings.setDownloadStorageMode(
                        if (downloadStorageMode == DownloadStorageMode.SOURCE_BEST_TO_FOLDER) {
                            DownloadStorageMode.APP_MANAGED
                        } else {
                            DownloadStorageMode.SOURCE_BEST_TO_FOLDER
                        },
                    )
                },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.Folder,
                title = stringResource(R.string.download_destination_folder),
                subtitle = stringResource(
                    if (!downloadDestinationFolderAvailable) R.string.download_destination_folder_not_set
                    else R.string.download_destination_folder_selected,
                ),
                value = stringResource(
                    if (!downloadDestinationFolderAvailable) R.string.download_destination_folder_not_set
                    else R.string.download_destination_folder_selected,
                ),
                onClick = { downloadDestinationFolderPicker.launch(null) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.Album,
                title = stringResource(R.string.cd_ripping_settings),
                subtitle = stringResource(R.string.cd_ripping_settings_subtitle),
                onClick = { showCdRippingSheet = true },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.DeleteSweep,
                title = stringResource(R.string.clear_image_cache),
                subtitle = stringResource(R.string.clear_image_cache_subtitle),
                onClick = {
                    val loader = SingletonImageLoader.get(context)
                    loader.memoryCache?.clear()
                    loader.diskCache?.clear()
                    Toast.makeText(context, context.getString(R.string.image_cache_cleared), Toast.LENGTH_SHORT).show()
                },
            )
        }

        SettingsGroup(header = stringResource(R.string.playlist_tools)) {
            SettingsRow(
                icon = Icons.Rounded.FileUpload,
                title = stringResource(R.string.import_m3u_playlist),
                subtitle = stringResource(R.string.import_m3u_subtitle),
                onClick = {
                    m3uPicker.launch(
                        arrayOf(
                            "audio/x-mpegurl",
                            "application/vnd.apple.mpegurl",
                            "application/x-mpegurl",
                            "audio/mpegurl",
                            "text/plain",
                            "application/octet-stream",
                            "*/*",
                        ),
                    )
                },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.PlayArrow,
                title = stringResource(R.string.play_cue_sheet),
                subtitle = stringResource(R.string.play_cue_sheet_subtitle),
                onClick = {
                    cuePicker.launch(arrayOf("application/x-cue", "text/plain", "application/octet-stream", "*/*"))
                },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.PlaylistPlay,
                title = stringResource(R.string.import_musicolet_backup),
                subtitle = stringResource(R.string.import_musicolet_backup_subtitle),
                onClick = {
                    musicoletBackupPicker.launch(
                        arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream", "*/*"),
                    )
                },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.PlaylistPlay,
                title = stringResource(R.string.manage_playlist_order),
                subtitle = stringResource(R.string.manage_playlist_order_subtitle),
                onClick = { showPlaylistOrderDialog = true },
            )
        }

        SettingsGroup(header = stringResource(R.string.your_data)) {
            SettingsRow(
                icon = Icons.Rounded.BarChart,
                title = stringResource(R.string.replay),
                subtitle = stringResource(R.string.replay_subtitle),
                onClick = onOpenReplay,
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.LocalOffer,
                title = stringResource(R.string.work_out_genres),
                subtitle = if (replayGenres) {
                    stringResource(R.string.replay_genres_enabled_subtitle)
                } else {
                    stringResource(R.string.replay_genres_disabled_subtitle)
                },
                trailing = {
                    Switch(
                        checked = replayGenres,
                        onCheckedChange = AppSettings::setReplayGenres,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = { AppSettings.setReplayGenres(!replayGenres) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.FileUpload,
                title = stringResource(R.string.export_data),
                subtitle = exportStatus ?: stringResource(R.string.export_data_subtitle),
                onClick = {
                    pendingExportUri = null
                    backupPasswordInput = ""
                    backupPasswordConfirmation = ""
                    backupPasswordError = null
                    showBackupPasswordDialog = true
                },
            )
            RowDivider()
            M3uArchiveExportSettingsRow()
            SettingsRow(
                icon = Icons.Rounded.FileDownload,
                title = stringResource(R.string.import_data),
                subtitle = importStatus ?: stringResource(R.string.import_data_subtitle),
                onClick = { confirmImport = true },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.FileUpload,
                title = stringResource(R.string.periodic_backup_title),
                subtitle = stringResource(R.string.periodic_backup_description),
                onClick = { showPeriodicBackupSettings = true },
            )
        }

        SettingsGroup(
            header = stringResource(R.string.miscellaneous),
            footer = stringResource(R.string.miscellaneous_footer),
        ) {
            SettingsRow(
                icon = Icons.Rounded.PlaylistPlay,
                title = stringResource(R.string.play_next_on_swipe),
                subtitle = if (swipeToPlayNext) {
                    stringResource(R.string.swipe_plays_next)
                } else {
                    stringResource(R.string.swipe_adds_to_queue)
                },
                trailing = {
                    Switch(
                        checked = swipeToPlayNext,
                        onCheckedChange = AppSettings::setSwipeToPlayNext,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = { AppSettings.setSwipeToPlayNext(!swipeToPlayNext) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.History,
                title = stringResource(R.string.dont_repeat_songs),
                subtitle = stringResource(R.string.dont_repeat_songs_subtitle),
                trailing = {
                    Switch(
                        checked = dontRepeatSuggestions,
                        onCheckedChange = AppSettings::setDontRepeatSuggestions,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = { AppSettings.setDontRepeatSuggestions(!dontRepeatSuggestions) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.MusicOff,
                title = stringResource(R.string.stop_music_on_close),
                subtitle = stringResource(R.string.stop_music_on_close_subtitle),
                trailing = {
                    Switch(
                        checked = stopOnTaskRemoved,
                        onCheckedChange = AppSettings::setStopOnTaskRemoved,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = { AppSettings.setStopOnTaskRemoved(!stopOnTaskRemoved) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.VolumeOff,
                title = stringResource(R.string.hide_volume_bar),
                subtitle = stringResource(R.string.hide_volume_bar_subtitle),
                trailing = {
                    Switch(
                        checked = hideVolumeBar,
                        onCheckedChange = AppSettings::setHideVolumeBar,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = { AppSettings.setHideVolumeBar(!hideVolumeBar) },
            )
            if (hideVolumeBar) {
                RowDivider()
                SettingsRow(
                    icon = Icons.Rounded.Fullscreen,
                    title = stringResource(R.string.expand_artwork_when_volume_hidden),
                    subtitle = stringResource(R.string.expand_artwork_when_volume_hidden_subtitle),
                    trailing = {
                        Switch(
                            checked = expandFullScreenArtworkWhenVolumeBarHidden,
                            onCheckedChange = AppSettings::setExpandFullScreenArtworkWhenVolumeBarHidden,
                            colors = SwitchDefaults.colors(
                                checkedTrackColor = MaterialTheme.colorScheme.primary,
                                checkedBorderColor = MaterialTheme.colorScheme.primary,
                            ),
                        )
                    },
                    onClick = {
                        AppSettings.setExpandFullScreenArtworkWhenVolumeBarHidden(
                            !expandFullScreenArtworkWhenVolumeBarHidden,
                        )
                    },
                )
            }
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.Radio,
                title = stringResource(R.string.hide_radio_playback_bar),
                subtitle = stringResource(R.string.hide_radio_playback_bar_subtitle),
                trailing = {
                    Switch(
                        checked = hideRadioPlaybackBar,
                        onCheckedChange = AppSettings::setHideRadioPlaybackBar,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = { AppSettings.setHideRadioPlaybackBar(!hideRadioPlaybackBar) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.GraphicEq,
                title = stringResource(R.string.player_seek_bar_thickness),
                subtitle = stringResource(R.string.player_bar_thickness_subtitle),
                trailing = {
                    Text(
                        stringResource(R.string.player_bar_thickness_value, playerSeekBarThicknessDp),
                        color = MaterialTheme.colorScheme.primary,
                    )
                },
            )
            Slider(
                value = playerSeekBarThicknessDp.toFloat(),
                onValueChange = { AppSettings.setPlayerSeekBarThicknessDp(it.roundToInt()) },
                valueRange = 2f..14f,
                steps = 11,
                modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 12.dp),
            )
            RowDivider()
            SettingsRow(
                icon = Icons.AutoMirrored.Rounded.VolumeUp,
                title = stringResource(R.string.player_volume_bar_thickness),
                subtitle = stringResource(R.string.player_bar_thickness_subtitle),
                trailing = {
                    Text(
                        stringResource(R.string.player_bar_thickness_value, playerVolumeBarThicknessDp),
                        color = MaterialTheme.colorScheme.primary,
                    )
                },
            )
            Slider(
                value = playerVolumeBarThicknessDp.toFloat(),
                onValueChange = { AppSettings.setPlayerVolumeBarThicknessDp(it.roundToInt()) },
                valueRange = 2f..14f,
                steps = 11,
                modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 12.dp),
            )
            RowDivider()
            PlayerVolumeBarVerticalOffsetSettingsRows()
        }

        SettingsGroup(header = stringResource(R.string.language)) {
            val selectedLanguage = AppCompatDelegate.getApplicationLocales().get(0)?.language
                ?: Locale.getDefault().language
            SettingsRow(
                icon = Icons.Rounded.Language,
                title = stringResource(R.string.app_language),
                subtitle = stringResource(languageDisplayNameRes(selectedLanguage)),
                onClick = onAppLanguage,
            )
        }

        SettingsGroup(header = stringResource(R.string.advanced_options)) {
            SettingsRow(
                icon = Icons.Rounded.MusicNote,
                title = stringResource(R.string.youtube_music_enabled),
                subtitle = stringResource(R.string.youtube_music_enabled_subtitle),
                trailing = {
                    Switch(
                        checked = youtubeMusicEnabled,
                        onCheckedChange = AppSettings::setYoutubeMusicEnabled,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = { AppSettings.setYoutubeMusicEnabled(!youtubeMusicEnabled) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.Search,
                title = stringResource(R.string.youtube_music_search_default),
                subtitle = stringResource(R.string.youtube_music_search_default_subtitle),
                trailing = {
                    Switch(
                        checked = youtubeMusicSearchDefault,
                        onCheckedChange = AppSettings::setYoutubeMusicSearchDefault,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = { AppSettings.setYoutubeMusicSearchDefault(!youtubeMusicSearchDefault) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.MusicNote,
                title = stringResource(R.string.youtube_music_include_videos),
                subtitle = stringResource(R.string.youtube_music_include_videos_subtitle),
                trailing = {
                    Switch(
                        checked = includeYoutubeMusicVideosInSearch,
                        onCheckedChange = AppSettings::setIncludeYoutubeMusicVideosInSearch,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = {
                    AppSettings.setIncludeYoutubeMusicVideosInSearch(!includeYoutubeMusicVideosInSearch)
                },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.MusicNote,
                title = stringResource(R.string.in_app_video_playback),
                subtitle = stringResource(R.string.in_app_video_playback_subtitle),
                trailing = {
                    Switch(
                        checked = inAppVideoPlaybackEnabled,
                        onCheckedChange = AppSettings::setInAppVideoPlaybackEnabled,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = { AppSettings.setInAppVideoPlaybackEnabled(!inAppVideoPlaybackEnabled) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.MusicNote,
                title = stringResource(R.string.show_video_audio_version_button),
                subtitle = stringResource(R.string.show_video_audio_version_button_subtitle),
                trailing = {
                    Switch(
                        checked = showVideoAudioVersionButton,
                        onCheckedChange = AppSettings::setShowVideoAudioVersionButton,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = { AppSettings.setShowVideoAudioVersionButton(!showVideoAudioVersionButton) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.Cloud,
                title = stringResource(R.string.offline_mode),
                subtitle = stringResource(R.string.offline_mode_subtitle),
                trailing = {
                    Switch(
                        checked = offlineMode,
                        onCheckedChange = AppSettings::setOfflineMode,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = { AppSettings.setOfflineMode(!offlineMode) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.Dns,
                title = stringResource(R.string.proxy),
                subtitle = when {
                    !proxyEnabled -> stringResource(R.string.proxy_off)
                    proxyHost.isBlank() || proxyPort !in 1..65535 -> stringResource(R.string.proxy_not_configured)
                    else -> "${proxyProtocol.name} · $proxyHost:$proxyPort"
                },
                onClick = { showProxyEditor = true },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.Dns,
                title = stringResource(R.string.secure_dns),
                subtitle = when (secureDnsMode) {
                    SecureDnsMode.OFF -> stringResource(R.string.secure_dns_off_label)
                    SecureDnsMode.CLOUDFLARE -> stringResource(R.string.secure_dns_cloudflare)
                    SecureDnsMode.GOOGLE -> stringResource(R.string.secure_dns_google)
                    SecureDnsMode.QUAD9 -> stringResource(R.string.secure_dns_quad9)
                    SecureDnsMode.ADGUARD -> stringResource(R.string.secure_dns_adguard)
                    SecureDnsMode.CUSTOM -> secureDnsCustomUrl.removePrefix("https://")
                        .ifBlank { stringResource(R.string.secure_dns_custom) }
                },
                onClick = { showSecureDnsSettings = true },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.GraphicEq,
                title = stringResource(R.string.show_nerd_stats),
                subtitle = stringResource(R.string.show_nerd_stats_subtitle),
                trailing = {
                    Switch(
                        checked = nerdStats,
                        onCheckedChange = AppSettings::setShowNerdStats,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = { AppSettings.setShowNerdStats(!nerdStats) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.AutoAwesome,
                title = stringResource(R.string.show_best_part),
                subtitle = stringResource(R.string.show_best_part_subtitle),
                trailing = {
                    Switch(
                        checked = showBestPart,
                        onCheckedChange = AppSettings::setShowBestPart,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = { AppSettings.setShowBestPart(!showBestPart) },
            )
            RowDivider()
            AudioVisualizationSettingsRows(
                showPeakMeter = showAnalogDigitalPeakMeter,
                showSpectrum = showSpectrumAnalyzer,
                showMilkDrop = milkDropVisualizerEnabled,
                onPeakMeterChange = { setAudioVisualization(1, it) },
                onSpectrumChange = { setAudioVisualization(2, it) },
                onMilkDropChange = AppSettings::setMilkDropVisualizerEnabled,
            )
            if (showAnalogDigitalPeakMeter || showSpectrumAnalyzer || milkDropVisualizerEnabled) {
                AudioVisualizationPanel(
                    showPeakMeter = showAnalogDigitalPeakMeter,
                    showSpectrum = showSpectrumAnalyzer,
                    showMilkDrop = milkDropVisualizerEnabled,
                )
            }
            RowDivider()
            com.music.bitchord.ui.player.MasteringMeterSettings()
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.GraphicEq,
                title = stringResource(R.string.nerd_stats_always_on_artwork),
                subtitle = stringResource(R.string.nerd_stats_always_on_artwork_subtitle),
                trailing = {
                    Switch(
                        checked = nerdStatsAlwaysOnArtwork,
                        onCheckedChange = AppSettings::setNerdStatsAlwaysOnArtwork,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = { AppSettings.setNerdStatsAlwaysOnArtwork(!nerdStatsAlwaysOnArtwork) },
            )
            RowDivider()
            SettingsRow(
                icon = Icons.Rounded.History,
                title = stringResource(R.string.lyrics_debug_logs),
                subtitle = stringResource(R.string.lyrics_debug_logs_subtitle),
                trailing = {
                    Switch(
                        checked = showLyricsLogs,
                        onCheckedChange = AppSettings::setShowLyricsLogs,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                },
                onClick = { AppSettings.setShowLyricsLogs(!showLyricsLogs) },
            )
        }

        Text(
            text = buildAnnotatedString {
                append("MusicBeatSP $version  ")
                val linkStyles = TextLinkStyles(
                    style = SpanStyle(
                        color = MaterialTheme.colorScheme.primary,
                        textDecoration = TextDecoration.Underline,
                    ),
                )
                withLink(LinkAnnotation.Url("https://github.com/Kdroidwin/MusicBeatSP", linkStyles)) {
                    append("GitHub")
                }
                append("  ")
                withLink(LinkAnnotation.Url("https://github.com/kushagrasinghx", linkStyles)) {
                    append(originalDeveloperLabel)
                }
                append("  ")
                withLink(LinkAnnotation.Url("https://discord.gg/pDdKfrdHY6", linkStyles)) {
                    append("Discord")
                }
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 24.dp, bottom = 8.dp),
        )
        }
    }
    FastScroller(
        scrollState = settingsScrollState,
        modifier = Modifier
            .align(Alignment.CenterEnd)
            .fillMaxHeight()
            .padding(
                top = contentPadding.calculateTopPadding(),
                bottom = contentPadding.calculateBottomPadding(),
            ),
    )
    }




    SettingsPopupLayer {
        ThemeModePickerDialog(
            expanded = showThemePicker,
            theme = theme,
            onDismiss = { showThemePicker.value = false },
            onSelect = { mode ->
                showThemePicker.value = false
                if (mode == ThemeMode.CUSTOM_IMAGE && customThemeImageUri.isNullOrBlank()) {
                    chooseThemeImage()
                } else {
                    AppSettings.setThemeMode(mode)
                }
            },
        )

        if (showBitPerfectModeDialog) {
            AlertDialog(
                onDismissRequest = { showBitPerfectModeDialog = false },
                title = { Text(stringResource(R.string.bit_perfect_playback)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        BitPerfectMode.entries.forEach { mode ->
                            val label = stringResource(
                                when (mode) {
                                    BitPerfectMode.OFF -> R.string.off
                                    BitPerfectMode.USB_ANDROID -> R.string.bit_perfect_mode_usb_android
                                    BitPerfectMode.DAP_EXCLUSIVE -> R.string.bit_perfect_mode_dap_exclusive
                                    BitPerfectMode.USB_DIRECT -> R.string.bit_perfect_mode_usb_direct
                                },
                            )
                            val supported = when (mode) {
                                BitPerfectMode.OFF, BitPerfectMode.USB_DIRECT -> true
                                BitPerfectMode.USB_ANDROID -> Build.VERSION.SDK_INT >= 34
                                BitPerfectMode.DAP_EXCLUSIVE -> Build.VERSION.SDK_INT >= 27
                            }
                            val description = stringResource(
                                when {
                                    mode == BitPerfectMode.USB_ANDROID && !supported -> R.string.bit_perfect_requires_android_14
                                    mode == BitPerfectMode.DAP_EXCLUSIVE && !supported -> R.string.bit_perfect_requires_android_8_1
                                    mode == BitPerfectMode.OFF -> R.string.bit_perfect_mode_off_subtitle
                                    mode == BitPerfectMode.USB_ANDROID -> R.string.bit_perfect_mode_usb_android_subtitle
                                    mode == BitPerfectMode.DAP_EXCLUSIVE -> R.string.bit_perfect_mode_dap_exclusive_subtitle
                                    else -> R.string.bit_perfect_mode_usb_direct_subtitle
                                },
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = supported) {
                                        showBitPerfectModeDialog = false
                                        if (mode == BitPerfectMode.OFF) {
                                            AppSettings.setBitPerfectMode(mode)
                                        } else if (mode != bitPerfectMode) {
                                            pendingBitPerfectMode = mode
                                        }
                                    }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(
                                    selected = mode == bitPerfectMode,
                                    enabled = supported,
                                    onClick = {
                                        showBitPerfectModeDialog = false
                                        if (mode == BitPerfectMode.OFF) AppSettings.setBitPerfectMode(mode)
                                        else if (mode != bitPerfectMode) pendingBitPerfectMode = mode
                                    },
                                )
                                Column(Modifier.padding(start = 8.dp)) {
                                    Text(label, color = if (supported) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showBitPerfectModeDialog = false }) {
                        Text(stringResource(R.string.cancel))
                    }
                },
            )
        }
        pendingBitPerfectMode?.let { requestedMode ->
            AlertDialog(
                onDismissRequest = { pendingBitPerfectMode = null },
                title = { Text(stringResource(R.string.bit_perfect_confirm_title)) },
                text = { Text(stringResource(R.string.bit_perfect_confirm_message)) },
                confirmButton = {
                    TextButton(onClick = {
                        AppSettings.setBitPerfectMode(requestedMode)
                        pendingBitPerfectMode = null
                    }) { Text(stringResource(R.string.enable)) }
                },
                dismissButton = {
                    TextButton(onClick = { pendingBitPerfectMode = null }) { Text(stringResource(R.string.cancel)) }
                },
            )
        }
        if (showFixedVolumeConfirmation) {
            AlertDialog(
                onDismissRequest = { showFixedVolumeConfirmation = false },
                title = { Text(stringResource(R.string.usb_allow_fixed_volume_confirm_title)) },
                text = { Text(stringResource(R.string.usb_allow_fixed_volume_confirm_message)) },
                confirmButton = {
                    TextButton(onClick = {
                        AppSettings.setUsbAllowFixedVolume(true)
                        showFixedVolumeConfirmation = false
                    }) { Text(stringResource(R.string.enable)) }
                },
                dismissButton = {
                    TextButton(onClick = { showFixedVolumeConfirmation = false }) { Text(stringResource(R.string.cancel)) }
                },
            )
        }
        if (showFolderArtworkFallbackModeDialog) {
            AlertDialog(
                onDismissRequest = { showFolderArtworkFallbackModeDialog = false },
                title = { Text(stringResource(R.string.folder_artwork_fallback)) },
                text = {
                    Column {
                        FolderArtworkFallbackMode.entries.forEach { mode ->
                            val label = stringResource(
                                when (mode) {
                                    FolderArtworkFallbackMode.DISABLED -> R.string.folder_artwork_fallback_disabled
                                    FolderArtworkFallbackMode.ALWAYS -> R.string.folder_artwork_fallback_always
                                    FolderArtworkFallbackMode.SINGLE_ALBUM -> R.string.folder_artwork_fallback_single_album
                                },
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        AppSettings.setFolderArtworkFallbackMode(mode)
                                        showFolderArtworkFallbackModeDialog = false
                                    }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(
                                    selected = folderArtworkFallbackMode == mode,
                                    onClick = {
                                        AppSettings.setFolderArtworkFallbackMode(mode)
                                        showFolderArtworkFallbackModeDialog = false
                                    },
                                )
                                Text(label, modifier = Modifier.padding(start = 8.dp))
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showFolderArtworkFallbackModeDialog = false }) {
                        Text(stringResource(R.string.cancel))
                    }
                },
            )
        }

        if (showPlaylistRefreshIndicatorStyleDialog) {
            AlertDialog(
                onDismissRequest = { showPlaylistRefreshIndicatorStyleDialog = false },
                title = { Text(stringResource(R.string.playlist_refresh_indicator_style)) },
                text = {
                    Column {
                        PlaylistRefreshIndicatorStyle.entries.forEach { style ->
                            val label = stringResource(
                                when (style) {
                                    PlaylistRefreshIndicatorStyle.ORIGINAL -> R.string.playlist_refresh_indicator_original
                                    PlaylistRefreshIndicatorStyle.SEMI_TRANSPARENT -> R.string.playlist_refresh_indicator_semi_transparent
                                    PlaylistRefreshIndicatorStyle.HIDDEN -> R.string.playlist_refresh_indicator_hidden
                                },
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        AppSettings.setPlaylistRefreshIndicatorStyle(style)
                                        showPlaylistRefreshIndicatorStyleDialog = false
                                    }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(
                                    selected = playlistRefreshIndicatorStyle == style,
                                    onClick = {
                                        AppSettings.setPlaylistRefreshIndicatorStyle(style)
                                        showPlaylistRefreshIndicatorStyleDialog = false
                                    },
                                )
                                Text(label, modifier = Modifier.padding(start = 8.dp))
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showPlaylistRefreshIndicatorStyleDialog = false }) {
                        Text(stringResource(R.string.cancel))
                    }
                },
            )
        }

        if (showPlayerArtistPageModeDialog) {
            AlertDialog(
                onDismissRequest = { showPlayerArtistPageModeDialog = false },
                title = { Text(stringResource(R.string.player_artist_page_mode)) },
                text = {
                    Column {
                        PlayerArtistPageMode.entries.forEach { mode ->
                            val (label, subtitle) = when (mode) {
                                PlayerArtistPageMode.LOCAL -> R.string.player_artist_page_mode_local to R.string.player_artist_page_mode_local_subtitle
                                PlayerArtistPageMode.ONLINE -> R.string.player_artist_page_mode_online to R.string.player_artist_page_mode_online_subtitle
                                PlayerArtistPageMode.HYBRID -> R.string.player_artist_page_mode_hybrid to R.string.player_artist_page_mode_hybrid_subtitle
                                PlayerArtistPageMode.OLD -> R.string.player_artist_page_mode_old to R.string.player_artist_page_mode_old_subtitle
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        AppSettings.setPlayerArtistPageMode(mode)
                                        showPlayerArtistPageModeDialog = false
                                    }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(
                                    selected = playerArtistPageMode == mode,
                                    onClick = {
                                        AppSettings.setPlayerArtistPageMode(mode)
                                        showPlayerArtistPageModeDialog = false
                                    },
                                )
                                Column(Modifier.padding(start = 8.dp)) {
                                    Text(stringResource(label), style = MaterialTheme.typography.bodyLarge)
                                    Text(
                                        stringResource(subtitle),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showPlayerArtistPageModeDialog = false }) {
                        Text(stringResource(R.string.cancel))
                    }
                },
            )
        }

        if (showHomeTabTitleModeDialog) {
            AlertDialog(
                onDismissRequest = { showHomeTabTitleModeDialog = false },
                title = { Text(stringResource(R.string.home_tab_title_mode)) },
                text = {
                    Column {
                        HomeTabTitleMode.entries.forEach { mode ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        AppSettings.setHomeTabTitleMode(mode)
                                        showHomeTabTitleModeDialog = false
                                    }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(
                                    selected = homeTabTitleMode == mode,
                                    onClick = {
                                        AppSettings.setHomeTabTitleMode(mode)
                                        showHomeTabTitleModeDialog = false
                                    },
                                )
                                Text(
                                    text = mode.localizedLabel(),
                                    modifier = Modifier.padding(start = 8.dp),
                                    style = MaterialTheme.typography.bodyLarge,
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showHomeTabTitleModeDialog = false }) {
                        Text(stringResource(R.string.cancel))
                    }
                },
            )
        }

        if (showArtworkTapActionPicker) {
            AlertDialog(
                onDismissRequest = { showArtworkTapActionPicker = false },
                title = { Text(stringResource(R.string.artwork_tap_action)) },
                text = {
                    Column {
                        ArtworkTapAction.entries.forEach { action ->
                            Row(
                                modifier = Modifier.fillMaxWidth().clickable {
                                    AppSettings.setArtworkTapAction(action)
                                    showArtworkTapActionPicker = false
                                }.padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(selected = artworkTapAction == action, onClick = {
                                    AppSettings.setArtworkTapAction(action)
                                    showArtworkTapActionPicker = false
                                })
                                Text(stringResource(action.labelRes), modifier = Modifier.padding(start = 8.dp))
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showArtworkTapActionPicker = false }) {
                        Text(stringResource(R.string.cancel))
                    }
                },
            )
        }

        if (showPlayerArtworkModePicker) {
            AlertDialog(
                onDismissRequest = { showPlayerArtworkModePicker = false },
                title = { Text(stringResource(R.string.player_artwork_mode)) },
                text = {
                    Column(
                        modifier = Modifier
                            .heightIn(max = 420.dp)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        PlayerArtworkMode.entries.forEach { mode ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        AppSettings.setPlayerArtworkMode(mode)
                                        showPlayerArtworkModePicker = false
                                    }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(
                                    selected = playerArtworkMode == mode,
                                    onClick = {
                                        AppSettings.setPlayerArtworkMode(mode)
                                        showPlayerArtworkModePicker = false
                                    },
                                )
                                Text(mode.localizedLabel(), modifier = Modifier.padding(start = 8.dp))
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showPlayerArtworkModePicker = false }) {
                        Text(stringResource(R.string.done))
                    }
                },
            )
        }

        if (showRetroPlayerBackgroundPicker) {
            AlertDialog(
                onDismissRequest = { showRetroPlayerBackgroundPicker = false },
                title = { Text(stringResource(R.string.retro_player_background)) },
                text = {
                    Column {
                        RetroPlayerBackground.entries.forEach { option ->
                            val label = stringResource(
                                if (option == RetroPlayerBackground.BLACK) {
                                    R.string.retro_player_background_black
                                } else R.string.retro_player_background_artwork
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        AppSettings.setRetroPlayerBackground(option)
                                        showRetroPlayerBackgroundPicker = false
                                    }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(
                                    selected = retroPlayerBackground == option,
                                    onClick = {
                                        AppSettings.setRetroPlayerBackground(option)
                                        showRetroPlayerBackgroundPicker = false
                                    },
                                )
                                Text(label, modifier = Modifier.padding(start = 8.dp))
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showRetroPlayerBackgroundPicker = false }) {
                        Text(stringResource(R.string.done))
                    }
                },
            )
        }

        val playerInkDialogGroup = remember(playerInkDialogGroupKey) {
            playerInkDialogGroupKey?.let { key ->
                PlayerInkGroup.entries.firstOrNull { it.name == key }
            }
        }
        if (playerInkDialogGroup != null) {
            val normalizedHex = playerInkHexDraft.trim().uppercase(Locale.ROOT)
            val validHex = normalizedHex.matches(Regex("#[0-9A-F]{6}"))
            val previewColor = remember(playerInkHexDraft) {
                runCatching { Color(android.graphics.Color.parseColor(playerInkHexDraft)) }
                    .getOrDefault(Color.Gray)
            }
            AlertDialog(
                onDismissRequest = { playerInkDialogGroupKey = null },
                title = { Text(stringResource(playerInkDialogGroup.titleResource())) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            stringResource(R.string.player_ink_customization_subtitle),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { playerInkAutomaticSelected = true }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = playerInkAutomaticSelected,
                                onClick = { playerInkAutomaticSelected = true },
                            )
                            Text(stringResource(R.string.player_ink_automatic), modifier = Modifier.padding(start = 8.dp))
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { playerInkAutomaticSelected = false }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = !playerInkAutomaticSelected,
                                onClick = { playerInkAutomaticSelected = false },
                            )
                            Text(stringResource(R.string.player_ink_custom), modifier = Modifier.padding(start = 8.dp))
                        }
                        if (!playerInkAutomaticSelected) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = playerInkHexDraft,
                                    onValueChange = { playerInkHexDraft = it.take(16) },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true,
                                    label = { Text(stringResource(R.string.player_ink_hex_hint)) },
                                    isError = playerInkHexDraft.isNotBlank() && !validHex,
                                    supportingText = if (playerInkHexDraft.isNotBlank() && !validHex) {
                                        { Text(stringResource(R.string.player_ink_hex_invalid)) }
                                    } else null,
                                )
                                Spacer(Modifier.width(12.dp))
                                Box(
                                    Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(previewColor),
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        enabled = playerInkAutomaticSelected || validHex,
                        onClick = {
                            AppSettings.setPlayerInkColor(
                                playerInkDialogGroup,
                                if (playerInkAutomaticSelected) PLAYER_INK_AUTOMATIC else normalizedHex,
                            )
                            playerInkDialogGroupKey = null
                        },
                    ) {
                        Text(stringResource(R.string.done))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { playerInkDialogGroupKey = null }) {
                        Text(stringResource(R.string.cancel))
                    }
                },
            )
        }

        if (showMediaControlActionPicker) {
            AlertDialog(
                onDismissRequest = { showMediaControlActionPicker = false },
                title = { Text(stringResource(R.string.media_control_secondary_action)) },
                text = {
                    Column {
                        MediaControlSecondaryAction.entries.forEach { action ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        AppSettings.setMediaControlSecondaryAction(action)
                                        showMediaControlActionPicker = false
                                    }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(
                                    selected = mediaControlSecondaryAction == action,
                                    onClick = {
                                        AppSettings.setMediaControlSecondaryAction(action)
                                        showMediaControlActionPicker = false
                                    },
                                )
                                Text(action.localizedLabel(), modifier = Modifier.padding(start = 8.dp))
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showMediaControlActionPicker = false }) {
                        Text(stringResource(R.string.done))
                    }
                },
            )
        }

        if (showLauncherIconPicker) {
            AlertDialog(
                onDismissRequest = { showLauncherIconPicker = false },
                title = { Text(stringResource(R.string.app_icon)) },
                text = {
                    Column {
                        LauncherIcon.entries.forEach { icon ->
                            val label = stringResource(when (icon) {
                                LauncherIcon.PINK -> R.string.app_icon_pink
                                LauncherIcon.BLACK -> R.string.app_icon_black
                                LauncherIcon.GREEN -> R.string.app_icon_green
                            })
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        AppSettings.setLauncherIcon(icon)
                                        showLauncherIconPicker = false
                                    }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(
                                    selected = launcherIcon == icon,
                                    onClick = {
                                        AppSettings.setLauncherIcon(icon)
                                        showLauncherIconPicker = false
                                    },
                                )
                                Text(label, modifier = Modifier.padding(start = 8.dp))
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showLauncherIconPicker = false }) {
                        Text(stringResource(R.string.done))
                    }
                },
            )
        }

        if (showStartupTabPicker) {
            AlertDialog(
                onDismissRequest = { showStartupTabPicker = false },
                title = { Text(stringResource(R.string.startup_tab)) },
                text = {
                    Column {
                        mainTabOrder.filterNot { it == MainNavigationTab.SERVICES }.filter {
                            it in visibleMainTabs || it.localLibraryTabForSettings()?.let { localTab -> localTab in localTabs } == true
                        }.forEach { tab ->
                            val label = when (tab) {
                                MainNavigationTab.SONGS -> stringResource(R.string.songs)
                                MainNavigationTab.ALBUMS -> stringResource(R.string.albums)
                                MainNavigationTab.ARTISTS -> stringResource(R.string.artists)
                                MainNavigationTab.LIBRARY -> stringResource(R.string.library)
                                MainNavigationTab.SEARCH -> stringResource(R.string.search)
                                MainNavigationTab.ALBUM_ARTISTS -> stringResource(R.string.album_artists)
                                MainNavigationTab.FOLDERS -> stringResource(R.string.folders)
                                MainNavigationTab.RADIO -> stringResource(R.string.radio)
                                MainNavigationTab.HOME -> stringResource(R.string.listen_now)
                                MainNavigationTab.GENRES -> stringResource(R.string.genres)
                                MainNavigationTab.SERVICES -> stringResource(R.string.services)
                                MainNavigationTab.COMPOSERS -> stringResource(R.string.details_composer)
                                MainNavigationTab.YEARS -> stringResource(R.string.details_year)
                                MainNavigationTab.RECORD_LABELS -> stringResource(R.string.details_publisher)
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        AppSettings.setStartupTab(tab)
                                        showStartupTabPicker = false
                                    }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(
                                    selected = startupTab == tab,
                                    onClick = {
                                        AppSettings.setStartupTab(tab)
                                        showStartupTabPicker = false
                                    },
                                )
                                Text(label, modifier = Modifier.padding(start = 8.dp))
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showStartupTabPicker = false }) {
                        Text(stringResource(R.string.done))
                    }
                },
            )
        }

    ArtistSignatureApiSettingsDialog(
        show = showArtistSignatureEditor,
        onDismiss = { showArtistSignatureEditor = false },
    )
    ProxySettingsDialog(
        show = showProxyEditor,
        onDismiss = { showProxyEditor = false },
    )
    if (showSecureDnsSettings) {
        SecureDnsSettingsDialog(onDismiss = { showSecureDnsSettings = false })
    }
    if (showAudioFidelityDetails) {
        val colors = MaterialTheme.colorScheme
        AudioPipelineDialog(
            artworkPalette = ArtworkPalette(
                background = colors.surfaceContainerHigh,
                wash = colors.surfaceContainer,
                elevated = colors.surfaceContainerLow,
                accent = colors.primary,
                onBackground = colors.onSurface,
                onBackgroundVariant = colors.onSurfaceVariant,
                divider = colors.outlineVariant,
            ),
            artworkUrl = null,
            useArtworkColor = false,
            onDismiss = { showAudioFidelityDetails = false },
        )
    }
    SpotifyCanvasSetupDialog(
        show = showSpotifyCanvasEditor,
        onDismiss = { showSpotifyCanvasEditor = false },
    )

    if (showPeriodicBackupSettings) {
        PeriodicBackupDialog(onDismiss = { showPeriodicBackupSettings = false })
    }

    if (showBackupPasswordDialog) {
        AlertDialog(
            onDismissRequest = {
                showBackupPasswordDialog = false
                backupPasswordInput = ""
                backupPasswordConfirmation = ""
                backupPasswordError = null
                pendingExportUri = null
                backupPasswordVault.clear()
            },
            title = { Text(stringResource(R.string.backup_history_password_title)) },
            text = {
                Column {
                    Text(stringResource(R.string.backup_history_password_description))
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = backupPasswordInput,
                        onValueChange = { backupPasswordInput = it; backupPasswordError = null },
                        label = { Text(stringResource(R.string.backup_password)) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = backupPasswordConfirmation,
                        onValueChange = { backupPasswordConfirmation = it; backupPasswordError = null },
                        label = { Text(stringResource(R.string.backup_password_confirmation)) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    when {
                        backupPasswordInput.isNotEmpty() && backupPasswordInput.length < 8 -> Text(
                            stringResource(R.string.backup_password_too_short),
                            color = MaterialTheme.colorScheme.error,
                        )
                        backupPasswordConfirmation.isNotEmpty() && backupPasswordInput != backupPasswordConfirmation -> Text(
                            stringResource(R.string.backup_password_mismatch),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    backupPasswordError?.let { message ->
                        Spacer(Modifier.height(8.dp))
                        Text(message, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = backupPasswordInput.length >= 8 && backupPasswordInput == backupPasswordConfirmation,
                    onClick = {
                        val password = backupPasswordInput.toCharArray()
                        val previouslyChosenTarget = pendingExportUri?.let(Uri::parse)
                        pendingExportUri = null
                        backupPasswordInput = ""
                        backupPasswordConfirmation = ""
                        backupPasswordError = null
                        showBackupPasswordDialog = false
                        if (previouslyChosenTarget != null) {
                            backupScope.launch { exportBackup(previouslyChosenTarget, password) }
                        } else {
                            backupPasswordVault.put(password)
                            exportPicker.launch(Backup.suggestedName())
                        }
                    },
                ) {
                    Text(stringResource(R.string.export_data))
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showBackupPasswordDialog = false
                    backupPasswordInput = ""
                    backupPasswordConfirmation = ""
                    backupPasswordError = null
                    pendingExportUri = null
                    backupPasswordVault.clear()
                }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    if (showRestoreHistoryPasswordDialog) {
        AlertDialog(
            onDismissRequest = {
                showRestoreHistoryPasswordDialog = false
                pendingEncryptedBackupUri = null
                restoreHistoryPassword = ""
                backupPasswordError = null
            },
            title = { Text(stringResource(R.string.restore_history_password_title)) },
            text = {
                Column {
                    Text(stringResource(R.string.restore_history_password_description))
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = restoreHistoryPassword,
                        onValueChange = { restoreHistoryPassword = it; backupPasswordError = null },
                        label = { Text(stringResource(R.string.backup_password)) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    backupPasswordError?.let { message ->
                        Spacer(Modifier.height(8.dp))
                        Text(message, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = restoreHistoryPassword.isNotEmpty() && pendingEncryptedBackupUri != null,
                    onClick = {
                        val source = pendingEncryptedBackupUri ?: return@TextButton
                        val password = restoreHistoryPassword.toCharArray()
                        backupScope.launch {
                            val result = restoreBackup(source, password)
                            password.fill('\u0000')
                            if (result.isSuccess) {
                                showRestoreHistoryPasswordDialog = false
                                pendingEncryptedBackupUri = null
                                restoreHistoryPassword = ""
                                backupPasswordError = null
                            } else {
                                backupPasswordError = importStatus
                            }
                        }
                    },
                ) {
                    Text(stringResource(R.string.restore_backup))
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showRestoreHistoryPasswordDialog = false
                    pendingEncryptedBackupUri = null
                    restoreHistoryPassword = ""
                    backupPasswordError = null
                }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    // Asked before the picker opens rather than after a file is chosen: the
    // thing being confirmed is that this device's own history is about to be
    // thrown away, and that is true whichever file gets picked.
    if (confirmImport) {
        AlertDialog(
            onDismissRequest = { confirmImport = false },
            title = { Text(stringResource(R.string.import_backup_title)) },
            text = {
                Text(stringResource(R.string.import_backup_warning))
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmImport = false
                    importPicker.launch(arrayOf("application/json", "text/plain", "*/*"))
                }) {
                    Text(stringResource(R.string.choose_file))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmImport = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    preparedM3uImport?.let { prepared ->
        AlertDialog(
            onDismissRequest = { preparedM3uImport = null },
            title = { Text(stringResource(R.string.import_m3u_playlist)) },
            text = {
                Column {
                    Text(stringResource(R.string.m3u_import_ready, prepared.tracks.size, prepared.skippedCount))
                    Spacer(Modifier.height(12.dp))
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

    preparedMusicoletBackup?.let { prepared ->
        val allSelected = prepared.playlists.isNotEmpty() &&
            selectedMusicoletPlaylistIds.size == prepared.playlists.size
        AlertDialog(
            onDismissRequest = { preparedMusicoletBackup = null },
            title = { Text(stringResource(R.string.import_musicolet_backup)) },
            text = {
                Column {
                    Text(stringResource(R.string.musicolet_playlists_found, prepared.playlists.size))
                    if (prepared.playlists.sumOf { it.tracks.size } == 0 &&
                        prepared.playlists.any { it.skippedCount > 0 }
                    ) {
                        Text(
                            text = stringResource(R.string.musicolet_no_tracks_match_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                selectedMusicoletPlaylistIds = if (allSelected) emptySet()
                                else prepared.playlists.map { it.id }.toSet()
                            }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = allSelected,
                            onCheckedChange = { checked ->
                                selectedMusicoletPlaylistIds = if (checked) prepared.playlists.map { it.id }.toSet()
                                else emptySet()
                            },
                        )
                        Text(stringResource(R.string.select_all_playlists))
                    }
                    Column(
                        modifier = Modifier
                            .heightIn(max = 420.dp)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        prepared.playlists.forEachIndexed { index, playlist ->
                            if (index > 0) HorizontalDivider()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedMusicoletPlaylistIds = if (playlist.id in selectedMusicoletPlaylistIds) {
                                            selectedMusicoletPlaylistIds - playlist.id
                                        } else {
                                            selectedMusicoletPlaylistIds + playlist.id
                                        }
                                    }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(
                                    checked = playlist.id in selectedMusicoletPlaylistIds,
                                    onCheckedChange = { checked ->
                                        selectedMusicoletPlaylistIds = if (checked) {
                                            selectedMusicoletPlaylistIds + playlist.id
                                        } else {
                                            selectedMusicoletPlaylistIds - playlist.id
                                        }
                                    },
                                )
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(playlist.name, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        stringResource(
                                            R.string.musicolet_playlist_track_counts,
                                            playlist.tracks.size,
                                            playlist.skippedCount,
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = selectedMusicoletPlaylistIds.isNotEmpty(),
                    onClick = {
                        val selected = prepared.playlists.filter { it.id in selectedMusicoletPlaylistIds }
                        var addedTracks = 0
                        var skippedEntries = 0
                        selected.forEach { playlist ->
                            val imported = LocalPlaylistStore.createPlaylist(
                                name = playlist.name,
                                songIds = playlist.tracks.map { it.id },
                                songMetadata = playlist.metadata,
                                coverUrl = playlist.artworkUrl,
                            )
                            addedTracks += imported.songIds.size
                            skippedEntries += playlist.skippedCount
                        }
                        preparedMusicoletBackup = null
                        Toast.makeText(
                            context,
                            context.getString(
                                R.string.musicolet_import_summary,
                                selected.size,
                                addedTracks,
                                skippedEntries,
                            ),
                            Toast.LENGTH_LONG,
                        ).show()
                    },
                ) { Text(stringResource(R.string.import_selected_playlists)) }
            },
            dismissButton = {
                TextButton(onClick = { preparedMusicoletBackup = null }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    if (showPlaylistOrderDialog) {
        PlaylistOrderDialog(
            playlists = localPlaylists,
            onDismiss = { showPlaylistOrderDialog = false },
            onReorder = LocalPlaylistStore::importPlaylists,
        )
    }

    if (showPerformanceWarning) {
        AlertDialog(
            onDismissRequest = { showPerformanceWarning = false },
            title = { Text(stringResource(R.string.high_performance_before_enabling)) },
            text = { Text(stringResource(R.string.high_performance_battery_warning)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showPerformanceWarning = false
                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.fromParts("package", context.packageName, null)
                        }
                        val settingsIntent = intent.takeIf {
                            it.resolveActivity(context.packageManager) != null
                        } ?: Intent(Settings.ACTION_SETTINGS)
                        batterySettingsLauncher.launch(settingsIntent)
                    },
                ) {
                    Text(stringResource(R.string.open_battery_settings))
                }
            },
            dismissButton = {
                TextButton(onClick = { showPerformanceWarning = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    if (showPerformanceConfirmation) {
        AlertDialog(
            onDismissRequest = { showPerformanceConfirmation = false },
            title = { Text(stringResource(R.string.enable_high_performance_title)) },
            text = { Text(stringResource(R.string.enable_high_performance_confirmation)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showPerformanceConfirmation = false
                        AppSettings.setHighPerformanceMode(true)
                    },
                ) {
                    Text(stringResource(R.string.enable))
                }
            },
            dismissButton = {
                TextButton(onClick = { showPerformanceConfirmation = false }) {
                    Text(stringResource(R.string.not_yet))
                }
            },
        )
    }

    if (showResonanceLoginDialog) {
        var serverInput by remember { mutableStateOf(resonanceServer) }
        var usernameInput by remember { mutableStateOf(resonanceUsername) }
        var apiKeyInput by remember { mutableStateOf(resonanceApiKey) }
        var resonanceError by remember { mutableStateOf<String?>(null) }
        var resonanceLoading by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { if (!resonanceLoading) showResonanceLoginDialog = false },
            title = { Text(stringResource(R.string.resonance_login)) },
            text = {
                Column {
                    Text(
                        resonanceError ?: stringResource(R.string.resonance_login_description),
                        color = if (resonanceError != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                    OutlinedTextField(
                        value = serverInput,
                        onValueChange = { serverInput = it },
                        label = { Text(stringResource(R.string.resonance_server)) },
                        singleLine = true,
                        enabled = !resonanceLoading,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = usernameInput,
                        onValueChange = { usernameInput = it },
                        label = { Text(stringResource(R.string.username)) },
                        singleLine = true,
                        enabled = !resonanceLoading,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = apiKeyInput,
                        onValueChange = { apiKeyInput = it },
                        label = { Text(stringResource(R.string.resonance_api_key)) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        enabled = !resonanceLoading,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !resonanceLoading && serverInput.isNotBlank() &&
                        usernameInput.isNotBlank() && apiKeyInput.isNotBlank(),
                    onClick = {
                        resonanceLoading = true
                        resonanceError = null
                        scrobbleScope.launch {
                            val server = ResonanceManager.normalizeServer(serverInput)
                            try {
                                if (server.isBlank()) {
                                    resonanceError = context.getString(R.string.resonance_https_required)
                                } else if (ResonanceManager.checkCredentials(server, usernameInput.trim(), apiKeyInput.trim())) {
                                    AppSettings.setResonanceServer(server)
                                    AppSettings.setResonanceUsername(usernameInput.trim())
                                    AppSettings.setResonanceApiKey(apiKeyInput.trim())
                                    AppSettings.setResonanceEnabled(true)
                                    showResonanceLoginDialog = false
                                } else {
                                    resonanceError = context.getString(R.string.resonance_invalid)
                                }
                            } catch (error: Exception) {
                                resonanceError = error.message ?: context.getString(R.string.resonance_invalid)
                            } finally {
                                resonanceLoading = false
                            }
                        }
                    },
                ) {
                    Text(stringResource(if (resonanceLoading) R.string.checking else R.string.save))
                }
            },
            dismissButton = {
                Row {
                    if (resonanceConfigured) {
                        TextButton(
                            enabled = !resonanceLoading,
                            onClick = {
                                AppSettings.clearResonance()
                                showResonanceLoginDialog = false
                            },
                        ) { Text(stringResource(R.string.disconnect)) }
                    }
                    TextButton(
                        enabled = !resonanceLoading,
                        onClick = { showResonanceLoginDialog = false },
                    ) { Text(stringResource(R.string.cancel)) }
                }
            },
        )
    }

    if (showDiscordAccountDialog) {
        var tokenInput by remember(discordToken) { mutableStateOf(discordToken) }
        AlertDialog(
            onDismissRequest = { showDiscordAccountDialog = false },
            title = { Text(stringResource(R.string.discord_account)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = stringResource(R.string.discord_token_warning),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    OutlinedTextField(
                        value = tokenInput,
                        onValueChange = { tokenInput = it },
                        label = { Text(stringResource(R.string.discord_token)) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = tokenInput.isNotBlank(),
                    onClick = {
                        AppSettings.setDiscordToken(tokenInput.trim())
                        AppSettings.setDiscordRpcEnabled(true)
                        showDiscordAccountDialog = false
                    },
                ) {
                    Text(stringResource(R.string.save))
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (discordToken.isNotBlank()) {
                        TextButton(onClick = {
                            AppSettings.clearDiscordAccount()
                            AppSettings.setDiscordRpcEnabled(false)
                            showDiscordAccountDialog = false
                        }) {
                            Text(stringResource(R.string.disconnect))
                        }
                    }
                    TextButton(onClick = { showDiscordAccountDialog = false }) {
                        Text(stringResource(R.string.cancel))
                    }
                }
            },
        )
    }

    if (showListenBrainzTokenDialog) {
        var tokenInput by remember { mutableStateOf(listenBrainzToken) }
        AlertDialog(
            onDismissRequest = { showListenBrainzTokenDialog = false },
            title = { Text(stringResource(R.string.listenbrainz_token)) },
            text = {
                OutlinedTextField(
                    value = tokenInput,
                    onValueChange = { tokenInput = it },
                    label = { Text(stringResource(R.string.api_token)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    AppSettings.setListenBrainzToken(tokenInput.trim())
                    AppSettings.setListenBrainzEnabled(tokenInput.trim().isNotEmpty())
                    showListenBrainzTokenDialog = false
                }) {
                    Text(stringResource(R.string.save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showListenBrainzTokenDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    if (showLastfmLoginDialog) {
        var usernameInput by remember { mutableStateOf("") }
        var passwordInput by remember { mutableStateOf("") }
        var lastfmError by remember { mutableStateOf<String?>(null) }
        var lastfmLoading by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { if (!lastfmLoading) showLastfmLoginDialog = false },
            title = { Text(stringResource(R.string.lastfm_login)) },
            text = {
                Column {
                    if (lastfmError != null) {
                        Text(
                            text = lastfmError!!,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(bottom = 8.dp),
                        )
                    }
                    OutlinedTextField(
                        value = usernameInput,
                        onValueChange = { usernameInput = it },
                        label = { Text(stringResource(R.string.username)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = passwordInput,
                        onValueChange = { passwordInput = it },
                        label = { Text(stringResource(R.string.password)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        lastfmLoading = true
                        lastfmError = null
                        scrobbleScope.launch {
                            try {
                                // Use the credentials supplied for this build.
                                LastFM.initialize(
                                    apiKey = AppSettings.lastfmApiKey.value,
                                    secret = AppSettings.lastfmSecret.value,
                                )
                                LastFM.getMobileSession(usernameInput.trim(), passwordInput)
                                    .onSuccess { auth ->
                                        AppSettings.setLastfmSessionKey(auth.session.key)
                                        AppSettings.setLastfmUsername(auth.session.name)
                                        AppSettings.setLastfmEnabled(true)
                                        AppSettings.setLastfmScrobbleEnabled(true)
                                        showLastfmLoginDialog = false
                                    }
                                    .onFailure { e ->
                                        lastfmError = e.message ?: context.getString(R.string.login_failed)
                                    }
                            } catch (e: Exception) {
                                lastfmError = e.message ?: context.getString(R.string.login_failed)
                            } finally {
                                lastfmLoading = false
                            }
                        }
                    },
                    enabled = !lastfmLoading && usernameInput.isNotBlank() && passwordInput.isNotBlank(),
                ) {
                    Text(stringResource(if (lastfmLoading) R.string.signing_in else R.string.sign_in))
                }
            },
            dismissButton = {
                TextButton(onClick = { showLastfmLoginDialog = false }, enabled = !lastfmLoading) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    if (showManageFoldersSheet) {
        BlacklistedFoldersSheet(
            folders = discoveredFolders,
            onToggleBlacklist = { path, isBlacklisted ->
                AppSettings.setFolderBlacklisted(path, isBlacklisted)
                backupScope.launch {
                    discoveredFolders = LocalMediaRepository.getAllDiscoveredFolders(context)
                }
            },
            sheetState = manageFoldersSheetState,
            onDismiss = { showManageFoldersSheet = false },
        )
    }

    if (showHomeExcludedFoldersSheet) {
        HomeExcludedFoldersSheet(
            folders = discoveredFolders,
            excludedFolderPaths = homeExcludedFolders,
            onToggle = AppSettings::setHomeFolderExcluded,
            sheetState = homeExcludedFoldersSheetState,
            onDismiss = { showHomeExcludedFoldersSheet = false },
        )
    }

    MusicServerManagerSheetHost(
        visible = showMusicServersSheet,
        onDismiss = { showMusicServersSheet = false },
    )

    if (showEqualizerSheet) {
        com.music.bitchord.ui.screens.equalizer.EqualizerSheet(
            onDismiss = { showEqualizerSheet = false },
        )
    }

    if (showAutomixPerformanceSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAutomixPerformanceSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            AutomixPerformanceSheet(
                selected = automixPerformance,
                onSelect = {
                    AppSettings.setAutomixPerformanceMode(it)
                    showAutomixPerformanceSheet = false
                },
            )
        }

    }

    if (showScheduledPlaylistDialog) {
        ScheduledPlaylistSettingsDialog(onDismiss = { showScheduledPlaylistDialog = false })
    }

    if (showCdRippingSheet) {
        CdRippingDialog(
            onDismiss = { showCdRippingSheet = false },
            onRipComplete = onCdRipComplete,
        )
    }

    if (showHeadphoneBurnInDialog) {
        HeadphoneBurnInSettingsDialog(
            onDismiss = { showHeadphoneBurnInDialog = false },
            onStart = onStartHeadphoneBurnIn,
            onStop = onStopHeadphoneBurnIn,
        )
    }

    if (transportActionSlot.isNotBlank()) {
        val isLeft = transportActionSlot == "left"
        val selectedAction = if (isLeft) transportLeftAction else transportRightAction
        AlertDialog(
            onDismissRequest = { transportActionSlot = "" },
            title = {
                Text(
                    stringResource(
                        if (isLeft) R.string.transport_left_action else R.string.transport_right_action,
                    ),
                )
            },
            text = {
                Column {
                    TransportSideAction.entries.forEach { action ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (isLeft) AppSettings.setTransportLeftAction(action)
                                    else AppSettings.setTransportRightAction(action)
                                    transportActionSlot = ""
                                }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = selectedAction == action,
                                onClick = {
                                    if (isLeft) AppSettings.setTransportLeftAction(action)
                                    else AppSettings.setTransportRightAction(action)
                                    transportActionSlot = ""
                                },
                            )
                            Text(action.localizedLabel(), modifier = Modifier.padding(start = 8.dp))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { transportActionSlot = "" }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    if (showPlamoModelDialog) {
        AlertDialog(
            onDismissRequest = { if (!deletingPlamoModel) showPlamoModelDialog = false },
            title = { Text(stringResource(R.string.lyrics_translation_plamo_model)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(when {
                        plamoDownloadPercent >= 0 -> stringResource(
                            R.string.lyrics_translation_plamo_downloading,
                            plamoDownloadPercent,
                        )
                        plamoModelPresent -> stringResource(R.string.lyrics_translation_plamo_delete_message)
                        plamoPartialBytes > 0L -> stringResource(
                            R.string.lyrics_translation_plamo_partial_message,
                            android.text.format.Formatter.formatShortFileSize(context, plamoPartialBytes),
                        )
                        else -> stringResource(R.string.lyrics_translation_plamo_model_subtitle)
                    })
                    if (plamoDownloadPercent >= 0) {
                        androidx.compose.material3.LinearProgressIndicator(
                            progress = { plamoDownloadPercent / 100f },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !deletingPlamoModel && (plamoDownloadPercent >= 0 || plamoModelPresent ||
                        plamoPartialBytes == 0L || PlamoLyricsTranslation.canDownload(context)),
                    onClick = {
                        when {
                            plamoDownloadPercent >= 0 -> {
                                cancelPlamoModelDownload()
                                showPlamoModelDialog = false
                            }
                            plamoModelPresent -> deletePlamoModelData()
                            PlamoLyricsTranslation.canDownload(context) -> startPlamoModelDownload()
                        }
                    },
                ) {
                    Text(
                        stringResource(
                            when {
                                deletingPlamoModel -> R.string.lyrics_ctc_model_deleting
                                plamoDownloadPercent >= 0 -> R.string.cancel
                                plamoModelPresent -> R.string.delete
                                plamoPartialBytes > 0L -> R.string.lyrics_translation_plamo_resume
                                else -> R.string.lyrics_translation_plamo_download
                            },
                        ),
                    )
                }
            },
            dismissButton = {
                if (!plamoModelPresent && plamoPartialBytes > 0L && plamoDownloadPercent < 0) {
                    TextButton(
                        enabled = !deletingPlamoModel,
                        onClick = deletePlamoModelData,
                    ) { Text(stringResource(R.string.lyrics_translation_plamo_delete_partial)) }
                } else {
                    TextButton(
                        enabled = !deletingPlamoModel,
                        onClick = { showPlamoModelDialog = false },
                    ) { Text(stringResource(R.string.close)) }
                }
            },
        )
    }

    if (showDeleteCtcModelDialog) {
        AlertDialog(
            onDismissRequest = { if (!deletingCtcModel) showDeleteCtcModelDialog = false },
            title = { Text(stringResource(R.string.lyrics_ctc_model_delete_confirm_title)) },
            text = { Text(stringResource(R.string.lyrics_ctc_model_delete_confirm_message)) },
            confirmButton = {
                TextButton(
                    enabled = !deletingCtcModel,
                    onClick = {
                        deletingCtcModel = true
                        settingsScope.launch {
                            try {
                                CtcModelStore.deleteModel(context)
                                ctcModelFilesPresent = CtcModelStore.hasAnyFiles(context)
                                showDeleteCtcModelDialog = false
                                Toast.makeText(context, R.string.lyrics_ctc_model_delete_success, Toast.LENGTH_SHORT).show()
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (_: Exception) {
                                ctcModelFilesPresent = CtcModelStore.hasAnyFiles(context)
                                Toast.makeText(context, R.string.lyrics_ctc_model_delete_failed, Toast.LENGTH_SHORT).show()
                            } finally {
                                deletingCtcModel = false
                            }
                        }
                    },
                ) {
                    Text(
                        stringResource(
                            if (deletingCtcModel) R.string.lyrics_ctc_model_deleting
                            else R.string.delete,
                        ),
                    )
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !deletingCtcModel,
                    onClick = { showDeleteCtcModelDialog = false },
                ) { Text(stringResource(R.string.cancel)) }
            },
        )
    }

    if (showLyricsWebSearchQueryDialog) {
        AlertDialog(
            onDismissRequest = { showLyricsWebSearchQueryDialog = false },
            title = { Text(stringResource(R.string.lyrics_web_search_query)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.lyrics_web_search_query_subtitle))
                    OutlinedTextField(
                        value = lyricsWebSearchQueryDraft,
                        onValueChange = { lyricsWebSearchQueryDraft = it },
                        singleLine = true,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        AppSettings.setLyricsWebSearchQuery(lyricsWebSearchQueryDraft)
                        showLyricsWebSearchQueryDialog = false
                    },
                ) { Text(stringResource(R.string.save)) }
            },
            dismissButton = {
                TextButton(onClick = { showLyricsWebSearchQueryDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    if (showArtistSlashSeparatorExceptionsDialog) {
        ArtistSlashSeparatorExceptionsDialog(
            values = artistSlashSeparatorExceptions,
            onAdd = AppSettings::addArtistSlashSeparatorException,
            onRemove = AppSettings::removeArtistSlashSeparatorException,
            onDismiss = { showArtistSlashSeparatorExceptionsDialog = false },
        )
    }

        }
}

@Composable
private fun M3uArchiveExportSettingsRow() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var status by remember { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip"),
    ) { target ->
        val destination = target ?: return@rememberLauncherForActivityResult
        lifecycleOwner.lifecycleScope.launch {
            status = runCatching { M3uPlaylistArchiveExporter.write(context, destination) }
                .fold(
                    onSuccess = { summary ->
                        context.getString(
                            R.string.m3u_archive_export_result,
                            summary.playlists,
                            summary.exportedTracks,
                            summary.skippedTracks,
                        )
                    },
                    onFailure = { error ->
                        context.getString(
                            R.string.m3u_archive_export_failed,
                            error.message ?: context.getString(R.string.unknown_error),
                        )
                    },
                )
        }
    }
    SettingsRow(
        icon = Icons.Rounded.FileUpload,
        title = stringResource(R.string.m3u_archive_export_title),
        subtitle = status ?: stringResource(R.string.m3u_archive_export_subtitle),
        onClick = { picker.launch("MusicBeatSP_Playlists.zip") },
    )
    RowDivider()
}

@Composable
private fun AutomixPerformanceMode.localizedLabel(): String = stringResource(
    when (this) {
        AutomixPerformanceMode.EFFICIENT -> R.string.automix_mode_efficient
        AutomixPerformanceMode.BALANCED -> R.string.automix_mode_balanced
        AutomixPerformanceMode.PERFORMANCE -> R.string.automix_mode_performance
    },
)

/** The original BitChord selector for background Automix analysis load. */
@Composable
private fun AutomixPerformanceSheet(
    selected: AutomixPerformanceMode,
    onSelect: (AutomixPerformanceMode) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    Column(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
        Row(
            modifier = Modifier.padding(start = 22.dp, end = 22.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Tune,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(14.dp))
            Column {
                Text(
                    text = stringResource(R.string.automix_performance),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = stringResource(R.string.automix_performance_warning),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outline)
        AutomixPerformanceMode.entries.forEach { mode ->
            val chosen = mode == selected
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelect(mode)
                    }
                    .padding(horizontal = 22.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = mode.localizedLabel(),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = stringResource(
                            when (mode) {
                                AutomixPerformanceMode.EFFICIENT -> R.string.automix_mode_efficient_subtitle
                                AutomixPerformanceMode.BALANCED -> R.string.automix_mode_balanced_subtitle
                                AutomixPerformanceMode.PERFORMANCE -> R.string.automix_mode_performance_subtitle
                            },
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (chosen) {
                    Spacer(Modifier.width(12.dp))
                    Icon(
                        Icons.Rounded.Check,
                        contentDescription = stringResource(R.string.selected),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
    }
}


@Composable
private fun LocalMusicSettingsGroup(
    libraryCategories: Set<LibraryCategory>,
    libraryCategoryOrder: List<LibraryCategory>,
    localTabs: Set<LocalLibraryTab>,
    localTabOrder: List<LocalLibraryTab>,
    localFolderHierarchy: Boolean,
    rememberLastOpenedFolder: Boolean,
    includeRemoteSourceMediaInLibrary: Boolean,
    localMusicFolderRoots: List<String>,
    allFilesAccessEnabled: Boolean,
    fullScreenCollectionArtwork: Boolean,
    refreshPlaylistTagsOnPull: Boolean,
    playlistRefreshIndicatorStyle: PlaylistRefreshIndicatorStyle,
    hideLocalQuickSearch: Boolean,
    smartPlaylistsEnabled: Boolean,
    hideCollectionTopBar: Boolean,
    hideFloatingCollectionControls: Boolean,
    artistsOpenAlbums: Boolean,
    shuffleArtistAlbums: Boolean,
    onlineAlbumArtistArtwork: Boolean,
    artistDeezerArtworkEnabled: Boolean,
    playerArtistPageModeLabel: String,
    artistSlashSeparators: Boolean,
    onManageArtistSlashExceptions: () -> Unit,
    showLocalArtistSections: Boolean,
    showArtistRecommendations: Boolean,
    showArtistOverview: Boolean,
    centerArtistDetailName: Boolean,
    hideArtistAudienceStats: Boolean,
    filterNonMusicAudio: Boolean,
    localMusicMinimumDurationSeconds: Int,
    keepWavWhenFilteringNonMusicAudio: Boolean,
    autoFitLibraryPlaylistNames: Boolean,
    showPlaylistSongArtwork: Boolean,
    showCollectionSongArtwork: Boolean,
    localSearchCollectionSongArtwork: Boolean,
    localSearchFullScreenArtwork: Boolean,
    showPlayHistorySongArtwork: Boolean,
    songsShuffleFloatingButton: Boolean,
    keepCollectionArtworkAspectRatio: Boolean,
    localizeLibraryCollectionCount: Boolean,
    localizeLibraryAllLabel: Boolean,
    whiteCollectionActionButtons: Boolean,
    whiteCollectionPlayButton: Boolean,
    hidePlaylistPlayButtonLabel: Boolean,
    hideLibraryNewPlaylistTapLabel: Boolean,
    onManageFolders: () -> Unit,
    onManageHomeExcludedFolders: () -> Unit,
    onChooseMusicFolder: () -> Unit,
    onRemoveMusicFolder: (String) -> Unit,
    onOpenArtistSignatureEditor: () -> Unit,
    onOpenSpotifyCanvasSetup: () -> Unit,
    onChoosePlayerArtistPageMode: () -> Unit,
    onChoosePlaylistRefreshIndicatorStyle: () -> Unit,
) {
    val context = LocalContext.current
    val lucideTabIcons by AppSettings.lucideTabIcons.collectAsStateWithLifecycle()
    var showPlaylistArtworkVibrancyDialog by remember { mutableStateOf(false) }
    val persistentPlaylistArtwork by AppSettings.persistentPlaylistArtwork.collectAsStateWithLifecycle()
    val playlistDetailTitleNoWrap by AppSettings.playlistDetailTitleNoWrap.collectAsStateWithLifecycle()
    val playlistDetailUseCustomLogo by AppSettings.playlistDetailUseCustomLogo.collectAsStateWithLifecycle()
    val autoEnlargePlaylistDetailLogo by AppSettings.autoEnlargePlaylistDetailLogo.collectAsStateWithLifecycle()
    val playlistDetailActionOrder by AppSettings.playlistDetailActionOrder.collectAsStateWithLifecycle()
    val albumDetailActionOrder by AppSettings.albumDetailActionOrder.collectAsStateWithLifecycle()
    val artistDetailActionOrder by AppSettings.artistDetailActionOrder.collectAsStateWithLifecycle()
    val playlistDetailLiquidGlassButtons by AppSettings.playlistDetailLiquidGlassButtons.collectAsStateWithLifecycle()
    val playlistDetailPlayButtonScale by AppSettings.playlistDetailPlayButtonScale.collectAsStateWithLifecycle()
    val albumDetailPlayButtonScale by AppSettings.albumDetailPlayButtonScale.collectAsStateWithLifecycle()
    val playlistPlaybackSettingsSortStyle by AppSettings.playlistPlaybackSettingsSortStyle.collectAsStateWithLifecycle()
    val playlistTrackMenuSortStyle by AppSettings.playlistTrackMenuSortStyle.collectAsStateWithLifecycle()
    val playerDetailsMenuSortStyle by AppSettings.playerDetailsMenuSortStyle.collectAsStateWithLifecycle()
    val playlistArtworkVibrancy by AppSettings.playlistArtworkVibrancy.collectAsStateWithLifecycle()
    val artistDetailMostPlayedLabelAsTracks by AppSettings.artistDetailMostPlayedLabelAsTracks.collectAsStateWithLifecycle()
    val artistDetailActionsLiquidGlass by AppSettings.artistDetailActionsLiquidGlass.collectAsStateWithLifecycle()
SettingsGroup(header = stringResource(R.string.local_music)) {
    SettingsRow(
        icon = Icons.Rounded.PlayArrow,
        title = stringResource(R.string.playlist_detail_liquid_glass_buttons),
        subtitle = stringResource(R.string.playlist_detail_liquid_glass_buttons_subtitle),
        trailing = {
            Switch(
                checked = playlistDetailLiquidGlassButtons,
                onCheckedChange = AppSettings::setPlaylistDetailLiquidGlassButtons,
            )
        },
        onClick = { AppSettings.setPlaylistDetailLiquidGlassButtons(!playlistDetailLiquidGlassButtons) },
    )
    RowDivider()
    SliderRow(
        icon = Icons.Rounded.PlayArrow,
        title = stringResource(R.string.playlist_play_button_scale),
        subtitle = stringResource(R.string.playlist_play_button_scale_subtitle),
        value = stringResource(R.string.playlist_play_button_scale_value, playlistDetailPlayButtonScale),
        sliderValue = playlistDetailPlayButtonScale,
        onSliderValue = AppSettings::setPlaylistDetailPlayButtonScale,
        valueRange = 0.9f..1.7f,
        steps = 7,
    )
    RowDivider()
    SliderRow(
        icon = Icons.Rounded.Album,
        title = stringResource(R.string.album_play_button_scale),
        subtitle = stringResource(R.string.album_play_button_scale_subtitle),
        value = stringResource(R.string.playlist_play_button_scale_value, albumDetailPlayButtonScale),
        sliderValue = albumDetailPlayButtonScale,
        onSliderValue = AppSettings::setAlbumDetailPlayButtonScale,
        valueRange = 0.9f..1.7f,
        steps = 7,
    )
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.Album,
        title = stringResource(R.string.playlist_artwork_brightness),
        subtitle = stringResource(R.string.playlist_artwork_brightness_subtitle),
        value = stringResource(
            when (playlistArtworkVibrancy) {
                PlaylistArtworkVibrancy.SUBTLE -> R.string.playlist_artwork_brightness_light
                PlaylistArtworkVibrancy.MEDIUM -> R.string.playlist_artwork_brightness_medium
                PlaylistArtworkVibrancy.VIVID -> R.string.playlist_artwork_brightness_dark
                PlaylistArtworkVibrancy.MORE_VIVID -> R.string.playlist_artwork_brightness_more_vivid
                PlaylistArtworkVibrancy.WIDGET_4X1 -> R.string.playlist_artwork_brightness_widget_4x1
            },
        ),
        onClick = { showPlaylistArtworkVibrancyDialog = true },
    )
    if (showPlaylistArtworkVibrancyDialog) {
        AlertDialog(
            onDismissRequest = { showPlaylistArtworkVibrancyDialog = false },
            title = { Text(stringResource(R.string.playlist_artwork_brightness)) },
            text = {
                Column {
                    PlaylistArtworkVibrancy.entries.forEach { vibrancy ->
                        TextButton(
                            onClick = {
                                AppSettings.setPlaylistArtworkVibrancy(vibrancy)
                                showPlaylistArtworkVibrancyDialog = false
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                stringResource(
                                    when (vibrancy) {
                                        PlaylistArtworkVibrancy.SUBTLE -> R.string.playlist_artwork_brightness_light
                                        PlaylistArtworkVibrancy.MEDIUM -> R.string.playlist_artwork_brightness_medium
                                        PlaylistArtworkVibrancy.VIVID -> R.string.playlist_artwork_brightness_dark
                                        PlaylistArtworkVibrancy.MORE_VIVID -> R.string.playlist_artwork_brightness_more_vivid
                                        PlaylistArtworkVibrancy.WIDGET_4X1 -> R.string.playlist_artwork_brightness_widget_4x1
                                    },
                                ),
                                modifier = Modifier.fillMaxWidth(),
                                color = if (vibrancy == playlistArtworkVibrancy) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showPlaylistArtworkVibrancyDialog = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.Tune,
        title = stringResource(R.string.library_categories),
        subtitle = stringResource(R.string.library_categories_subtitle),
    )
    libraryCategoryOrder.forEachIndexed { index, category ->
        if (index > 0) RowDivider()
        val titleRes = when (category) {
            LibraryCategory.FAVORITES -> R.string.favorites
            LibraryCategory.PLAYLISTS -> R.string.playlists
            LibraryCategory.YOUTUBE_MUSIC -> R.string.youtube_music_saved
            LibraryCategory.ARTISTS -> R.string.artists
            LibraryCategory.YOUTUBE_DOWNLOADS -> R.string.library_youtube_downloads
            LibraryCategory.MOST_PLAYED -> R.string.most_played
            LibraryCategory.RECENTLY_PLAYED -> R.string.recently_played
            LibraryCategory.REPLAY -> R.string.replay
        }
        val visible = category in libraryCategories
        SettingsRow(
            icon = when (category) {
                LibraryCategory.FAVORITES -> BitChordIcons.Heart
                LibraryCategory.PLAYLISTS -> Icons.AutoMirrored.Rounded.QueueMusic
                LibraryCategory.YOUTUBE_MUSIC -> Icons.Rounded.SmartDisplay
                LibraryCategory.ARTISTS -> Icons.Rounded.Person
                LibraryCategory.YOUTUBE_DOWNLOADS -> Icons.Rounded.FileDownload
                LibraryCategory.MOST_PLAYED -> Icons.Rounded.BarChart
                LibraryCategory.RECENTLY_PLAYED -> Icons.Rounded.History
                LibraryCategory.REPLAY -> Icons.Rounded.BarChart
            },
            title = stringResource(titleRes),
            subtitle = stringResource(R.string.library_category_order_subtitle),
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(enabled = index > 0, onClick = { AppSettings.moveLibraryCategory(category, -1) }) {
                        Icon(Icons.Rounded.ArrowUpward, stringResource(R.string.move_up), tint = if (index > 0) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.outlineVariant)
                    }
                    IconButton(enabled = index < libraryCategoryOrder.lastIndex, onClick = { AppSettings.moveLibraryCategory(category, 1) }) {
                        Icon(Icons.Rounded.ArrowDownward, stringResource(R.string.move_down), tint = if (index < libraryCategoryOrder.lastIndex) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.outlineVariant)
                    }
                    Switch(
                        checked = visible,
                        onCheckedChange = { AppSettings.setLibraryCategoryVisible(category, it) },
                        colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.primary, checkedBorderColor = MaterialTheme.colorScheme.primary),
                    )
                }
            },
        )
    }
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.Album,
        title = stringResource(R.string.play_history_song_artwork),
        subtitle = stringResource(R.string.play_history_song_artwork_subtitle),
        trailing = {
            Switch(
                checked = showPlayHistorySongArtwork,
                onCheckedChange = AppSettings::setShowPlayHistorySongArtwork,
                colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.primary, checkedBorderColor = MaterialTheme.colorScheme.primary),
            )
        },
        onClick = { AppSettings.setShowPlayHistorySongArtwork(!showPlayHistorySongArtwork) },
    )
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.Shuffle,
        title = stringResource(R.string.songs_shuffle_floating_button),
        subtitle = stringResource(R.string.songs_shuffle_floating_button_subtitle),
        trailing = {
            Switch(
                checked = songsShuffleFloatingButton,
                onCheckedChange = AppSettings::setSongsShuffleFloatingButton,
            )
        },
        onClick = { AppSettings.setSongsShuffleFloatingButton(!songsShuffleFloatingButton) },
    )
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.Folder,
        title = stringResource(R.string.music_folders),
        subtitle = stringResource(R.string.music_folders_subtitle),
        trailing = { Chevron() },
        onClick = onManageFolders,
    )
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.FolderOff,
        title = stringResource(R.string.home_excluded_folders),
        subtitle = stringResource(R.string.home_excluded_folders_subtitle),
        trailing = { Chevron() },
        onClick = onManageHomeExcludedFolders,
    )
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.Tune,
        title = stringResource(R.string.local_library_tabs),
        subtitle = stringResource(R.string.local_library_tabs_subtitle),
    )
    localTabOrder.forEachIndexed { index, tab ->
        if (index > 0) RowDivider()
        val titleRes = when (tab) {
            LocalLibraryTab.SONGS -> R.string.songs
            LocalLibraryTab.ALBUMS -> R.string.albums
            LocalLibraryTab.ARTISTS -> R.string.artists
            LocalLibraryTab.FOLDERS -> R.string.folders
            LocalLibraryTab.PLAYLISTS -> R.string.playlists
            LocalLibraryTab.ALBUM_ARTISTS -> R.string.album_artists
            LocalLibraryTab.GENRES -> R.string.genres
            LocalLibraryTab.COMPOSERS -> R.string.details_composer
            LocalLibraryTab.YEARS -> R.string.details_year
            LocalLibraryTab.RECORD_LABELS -> R.string.details_publisher
        }
        val tabIcon = when (tab) {
            LocalLibraryTab.SONGS -> Icons.Rounded.MusicNote
            LocalLibraryTab.ALBUMS -> Icons.Rounded.Album
            LocalLibraryTab.ARTISTS -> Icons.Rounded.Person
            LocalLibraryTab.ALBUM_ARTISTS -> BitChordIcons.AlbumArtist
            LocalLibraryTab.FOLDERS -> Icons.Rounded.Folder
            LocalLibraryTab.PLAYLISTS -> Icons.Rounded.PlaylistPlay
            LocalLibraryTab.GENRES -> Icons.Rounded.LocalOffer
            LocalLibraryTab.COMPOSERS -> Icons.Rounded.MusicNote
            LocalLibraryTab.YEARS -> Icons.Rounded.CalendarToday
            LocalLibraryTab.RECORD_LABELS -> Icons.Rounded.LocalOffer
        }
        val visible = tab in localTabs
        SettingsRow(
            icon = tabIcon,
            title = stringResource(titleRes),
            subtitle = stringResource(R.string.navigation_tab_order_subtitle),
            enabled = visible || localTabs.size > 1,
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        enabled = index > 0,
                        onClick = { AppSettings.moveLocalLibraryTab(tab, -1) },
                    ) {
                        Icon(Icons.Rounded.ArrowUpward, stringResource(R.string.move_up),
                            tint = if (index > 0) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.outlineVariant)
                    }
                    IconButton(
                        enabled = index < localTabOrder.lastIndex,
                        onClick = { AppSettings.moveLocalLibraryTab(tab, 1) },
                    ) {
                        Icon(Icons.Rounded.ArrowDownward, stringResource(R.string.move_down),
                            tint = if (index < localTabOrder.lastIndex) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.outlineVariant)
                    }
                    Switch(
                        checked = visible,
                        enabled = visible || localTabs.size > 1,
                        onCheckedChange = { AppSettings.setLocalLibraryTabVisible(tab, it) },
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                }
            },
        )
    }
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.AutoAwesome,
        title = stringResource(R.string.lucide_tab_icons),
        subtitle = stringResource(R.string.lucide_tab_icons_subtitle),
    )
    LocalLibraryTab.entries.forEachIndexed { index, tab ->
        if (index > 0) RowDivider()
        val titleRes = when (tab) {
            LocalLibraryTab.SONGS -> R.string.songs
            LocalLibraryTab.ALBUMS -> R.string.albums
            LocalLibraryTab.ARTISTS -> R.string.artists
            LocalLibraryTab.FOLDERS -> R.string.folders
            LocalLibraryTab.PLAYLISTS -> R.string.playlists
            LocalLibraryTab.ALBUM_ARTISTS -> R.string.album_artists
            LocalLibraryTab.GENRES -> R.string.genres
            LocalLibraryTab.COMPOSERS -> R.string.details_composer
            LocalLibraryTab.YEARS -> R.string.details_year
            LocalLibraryTab.RECORD_LABELS -> R.string.details_publisher
        }
        val key = "library:${tab.name}"
        val icon = BitChordIcons.lucideTabIconPair(key)?.first ?: Icons.Rounded.MusicNote
        SettingsRow(
            icon = icon,
            title = stringResource(titleRes),
            subtitle = stringResource(R.string.lucide_tab_icon_subtitle),
            trailing = {
                Switch(
                    checked = key in lucideTabIcons,
                    onCheckedChange = { AppSettings.setLucideTabIconEnabled(key, it) },
                )
            },
            onClick = { AppSettings.setLucideTabIconEnabled(key, key !in lucideTabIcons) },
        )
    }
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.Folder,
        title = stringResource(R.string.local_folder_hierarchy),
        subtitle = stringResource(R.string.local_folder_hierarchy_subtitle),
        trailing = {
            Switch(checked = localFolderHierarchy, onCheckedChange = AppSettings::setLocalFolderHierarchy)
        },
        onClick = { AppSettings.setLocalFolderHierarchy(!localFolderHierarchy) },
    )
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.History,
        title = stringResource(R.string.remember_last_opened_folder),
        subtitle = stringResource(R.string.remember_last_opened_folder_subtitle),
        trailing = {
            Switch(
                checked = rememberLastOpenedFolder,
                onCheckedChange = AppSettings::setRememberLastOpenedFolder,
            )
        },
        onClick = { AppSettings.setRememberLastOpenedFolder(!rememberLastOpenedFolder) },
    )
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.Cloud,
        title = stringResource(R.string.include_remote_source_media_in_library),
        subtitle = stringResource(R.string.include_remote_source_media_in_library_subtitle),
        trailing = {
            Switch(
                checked = includeRemoteSourceMediaInLibrary,
                onCheckedChange = AppSettings::setIncludeRemoteSourceMediaInLibrary,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                    checkedBorderColor = MaterialTheme.colorScheme.primary,
                ),
            )
        },
        onClick = { AppSettings.setIncludeRemoteSourceMediaInLibrary(!includeRemoteSourceMediaInLibrary) },
    )
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.Person,
        title = stringResource(R.string.player_artist_page_mode),
        subtitle = stringResource(R.string.player_artist_page_mode_subtitle),
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(playerArtistPageModeLabel, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Chevron()
            }
        },
        onClick = onChoosePlayerArtistPageMode,
    )
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.Person,
        title = stringResource(R.string.artist_slash_separators),
        subtitle = stringResource(R.string.artist_slash_separators_subtitle),
        trailing = {
            Switch(
                checked = artistSlashSeparators,
                onCheckedChange = AppSettings::setArtistSlashSeparators,
            )
        },
        onClick = { AppSettings.setArtistSlashSeparators(!artistSlashSeparators) },
    )
    RowDivider()
    val artistSlashExceptions by AppSettings.artistSlashSeparatorExceptions.collectAsStateWithLifecycle()
    SettingsRow(
        icon = Icons.Rounded.Person,
        title = stringResource(R.string.artist_slash_exceptions_title),
        subtitle = stringResource(R.string.artist_slash_exceptions_subtitle),
        trailing = {
            Text(artistSlashExceptions.size.toString(), color = MaterialTheme.colorScheme.onSurfaceVariant)
        },
        onClick = onManageArtistSlashExceptions,
    )
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.Album,
        title = stringResource(R.string.show_local_artist_sections),
        subtitle = stringResource(R.string.show_local_artist_sections_subtitle),
        trailing = {
            Switch(
                checked = showLocalArtistSections,
                onCheckedChange = AppSettings::setShowLocalArtistSections,
            )
        },
        onClick = { AppSettings.setShowLocalArtistSections(!showLocalArtistSections) },
    )
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.Person,
        title = stringResource(R.string.show_artist_recommendations),
        subtitle = stringResource(R.string.show_artist_recommendations_subtitle),
        trailing = {
            Switch(
                checked = showArtistRecommendations,
                onCheckedChange = AppSettings::setShowArtistRecommendations,
            )
        },
        onClick = { AppSettings.setShowArtistRecommendations(!showArtistRecommendations) },
    )
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.Info,
        title = stringResource(R.string.show_artist_overview),
        subtitle = stringResource(R.string.show_artist_overview_subtitle),
        trailing = {
            Switch(
                checked = showArtistOverview,
                onCheckedChange = AppSettings::setShowArtistOverview,
            )
        },
        onClick = { AppSettings.setShowArtistOverview(!showArtistOverview) },
    )
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.Person,
        title = stringResource(R.string.center_artist_detail_name),
        subtitle = stringResource(R.string.center_artist_detail_name_subtitle),
        trailing = {
            Switch(
                checked = centerArtistDetailName,
                onCheckedChange = AppSettings::setCenterArtistDetailName,
            )
        },
        onClick = { AppSettings.setCenterArtistDetailName(!centerArtistDetailName) },
    )
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.Person,
        title = stringResource(R.string.artist_detail_actions_liquid_glass),
        subtitle = stringResource(R.string.artist_detail_actions_liquid_glass_subtitle),
        trailing = {
            Switch(
                checked = artistDetailActionsLiquidGlass,
                onCheckedChange = AppSettings::setArtistDetailActionsLiquidGlass,
            )
        },
        onClick = { AppSettings.setArtistDetailActionsLiquidGlass(!artistDetailActionsLiquidGlass) },
    )
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.Person,
        title = stringResource(R.string.artist_detail_most_played_label_as_tracks),
        subtitle = stringResource(R.string.artist_detail_most_played_label_as_tracks_subtitle),
        trailing = {
            Switch(
                checked = artistDetailMostPlayedLabelAsTracks,
                onCheckedChange = AppSettings::setArtistDetailMostPlayedLabelAsTracks,
            )
        },
        onClick = { AppSettings.setArtistDetailMostPlayedLabelAsTracks(!artistDetailMostPlayedLabelAsTracks) },
    )
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.Person,
        title = stringResource(R.string.hide_artist_audience_stats),
        subtitle = stringResource(R.string.hide_artist_audience_stats_subtitle),
        trailing = {
            Switch(
                checked = hideArtistAudienceStats,
                onCheckedChange = AppSettings::setHideArtistAudienceStats,
            )
        },
        onClick = { AppSettings.setHideArtistAudienceStats(!hideArtistAudienceStats) },
    )
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.Person,
        title = stringResource(R.string.artist_deezer_artwork_enabled),
        subtitle = stringResource(R.string.artist_deezer_artwork_enabled_subtitle),
        trailing = {
            Switch(
                checked = artistDeezerArtworkEnabled,
                onCheckedChange = AppSettings::setArtistDeezerArtworkEnabled,
            )
        },
        onClick = { AppSettings.setArtistDeezerArtworkEnabled(!artistDeezerArtworkEnabled) },
    )
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.DeleteSweep,
        title = stringResource(R.string.reset_deezer_artist_artwork),
        subtitle = stringResource(R.string.reset_deezer_artist_artwork_subtitle),
        onClick = { resetDeezerArtistArtwork(context) },
    )
    RowDivider()
    ArtistSignatureApiSettingsRow(onOpenEditor = onOpenArtistSignatureEditor)
    RowDivider()
    LocalArtistOnlineArtworkSettingsRow()
    RowDivider()
    SearchArtistOnlineArtworkSettingsRow()
    RowDivider()
    SpotifyCanvasSettingsRows(onOpenSetup = onOpenSpotifyCanvasSetup)
    RowDivider()
    LocalMusicFolderRootsSettingsRows(
        paths = localMusicFolderRoots,
        allFilesAccessEnabled = allFilesAccessEnabled,
        onChoose = onChooseMusicFolder,
        onRemove = onRemoveMusicFolder,
    )
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.Album,
        title = stringResource(R.string.full_screen_collection_artwork),
        subtitle = stringResource(R.string.full_screen_collection_artwork_subtitle),
        trailing = {
            Switch(checked = fullScreenCollectionArtwork, onCheckedChange = AppSettings::setFullScreenCollectionArtwork)
        },
        onClick = { AppSettings.setFullScreenCollectionArtwork(!fullScreenCollectionArtwork) },
    )
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.Album,
        title = stringResource(R.string.persistent_playlist_artwork),
        subtitle = stringResource(R.string.persistent_playlist_artwork_subtitle),
        trailing = {
            Switch(checked = persistentPlaylistArtwork, onCheckedChange = AppSettings::setPersistentPlaylistArtwork)
        },
        onClick = { AppSettings.setPersistentPlaylistArtwork(!persistentPlaylistArtwork) },
    )
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.Tune,
        title = stringResource(R.string.playlist_detail_action_order),
        subtitle = stringResource(R.string.playlist_detail_action_order_subtitle),
    )
    playlistDetailActionOrder.forEachIndexed { index, action ->
        val (icon, titleRes) = when (action) {
            PlaylistDetailActionButton.SHUFFLE -> Icons.Rounded.Shuffle to R.string.shuffle
            PlaylistDetailActionButton.PLAY -> Icons.Rounded.PlayArrow to R.string.play
            PlaylistDetailActionButton.VIEW_TYPE -> Icons.Rounded.Album to R.string.playlist_action_view_type
            PlaylistDetailActionButton.REORDER -> Icons.Rounded.Reorder to R.string.toggle_playlist_reorder
            PlaylistDetailActionButton.SAVE_TO_LIBRARY -> Icons.Rounded.BookmarkAdd to R.string.add_to_library
            PlaylistDetailActionButton.PLAYBACK_SETTINGS -> Icons.Rounded.Tune to R.string.playlist_playback_settings
            PlaylistDetailActionButton.MORE -> Icons.Rounded.MoreHoriz to R.string.more
        }
        SettingsRow(
            icon = icon,
            title = stringResource(titleRes),
            subtitle = stringResource(R.string.playlist_detail_action_order_row_subtitle),
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(enabled = index > 0, onClick = { AppSettings.movePlaylistDetailAction(action, -1) }) {
                        Icon(Icons.Rounded.ArrowUpward, stringResource(R.string.move_up))
                    }
                    IconButton(enabled = index < playlistDetailActionOrder.lastIndex, onClick = { AppSettings.movePlaylistDetailAction(action, 1) }) {
                        Icon(Icons.Rounded.ArrowDownward, stringResource(R.string.move_down))
                    }
                }
            },
        )
    }
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.Album,
        title = stringResource(R.string.album_detail_action_order),
        subtitle = stringResource(R.string.album_detail_action_order_subtitle),
    )
    albumDetailActionOrder.forEachIndexed { index, action ->
        val (icon, titleRes) = when (action) {
            AlbumDetailActionButton.SHUFFLE -> Icons.Rounded.Shuffle to R.string.shuffle
            AlbumDetailActionButton.PLAY -> Icons.Rounded.PlayArrow to R.string.play
            AlbumDetailActionButton.VIEW_TYPE -> Icons.Rounded.Album to R.string.playlist_action_view_type
            AlbumDetailActionButton.REORDER -> Icons.Rounded.Reorder to R.string.toggle_playlist_reorder
            AlbumDetailActionButton.SAVE_TO_LIBRARY -> Icons.Rounded.BookmarkAdd to R.string.add_to_library
            AlbumDetailActionButton.PLAYBACK_SETTINGS -> Icons.Rounded.Tune to R.string.playlist_playback_settings
            AlbumDetailActionButton.MORE -> Icons.Rounded.MoreHoriz to R.string.more
        }
        SettingsRow(
            icon = icon,
            title = stringResource(titleRes),
            subtitle = stringResource(R.string.playlist_detail_action_order_row_subtitle),
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(enabled = index > 0, onClick = { AppSettings.moveAlbumDetailAction(action, -1) }) {
                        Icon(Icons.Rounded.ArrowUpward, stringResource(R.string.move_up))
                    }
                    IconButton(enabled = index < albumDetailActionOrder.lastIndex, onClick = { AppSettings.moveAlbumDetailAction(action, 1) }) {
                        Icon(Icons.Rounded.ArrowDownward, stringResource(R.string.move_down))
                    }
                }
            },
        )
    }
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.Person,
        title = stringResource(R.string.artist_detail_action_order),
        subtitle = stringResource(R.string.artist_detail_action_order_subtitle),
    )
    artistDetailActionOrder.forEachIndexed { index, action ->
        val (icon, titleRes) = when (action) {
            ArtistDetailActionButton.SHUFFLE -> Icons.Rounded.Shuffle to R.string.shuffle
            ArtistDetailActionButton.SORT -> Icons.Rounded.Tune to R.string.sort_songs
            ArtistDetailActionButton.PLAY -> Icons.Rounded.PlayArrow to R.string.play
            ArtistDetailActionButton.FAVORITE -> Icons.Rounded.BookmarkAdd to R.string.add_artist_to_library
            ArtistDetailActionButton.ALBUM_PLAYBACK_SETTINGS -> Icons.Rounded.Album to R.string.artist_album_playback_settings
            ArtistDetailActionButton.SUBSCRIBE -> Icons.Rounded.Radio to R.string.subscribe
        }
        SettingsRow(
            icon = icon,
            title = stringResource(titleRes),
            subtitle = stringResource(R.string.playlist_detail_action_order_row_subtitle),
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(enabled = index > 0, onClick = { AppSettings.moveArtistDetailAction(action, -1) }) {
                        Icon(Icons.Rounded.ArrowUpward, stringResource(R.string.move_up))
                    }
                    IconButton(enabled = index < artistDetailActionOrder.lastIndex, onClick = { AppSettings.moveArtistDetailAction(action, 1) }) {
                        Icon(Icons.Rounded.ArrowDownward, stringResource(R.string.move_down))
                    }
                }
            },
        )
    }
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.Tune,
        title = stringResource(R.string.playlist_playback_settings_sort_style),
        subtitle = stringResource(R.string.playlist_playback_settings_sort_style_subtitle),
        trailing = { Switch(checked = playlistPlaybackSettingsSortStyle, onCheckedChange = AppSettings::setPlaylistPlaybackSettingsSortStyle) },
        onClick = { AppSettings.setPlaylistPlaybackSettingsSortStyle(!playlistPlaybackSettingsSortStyle) },
    )
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.Tune,
        title = stringResource(R.string.playlist_track_menu_sort_style),
        subtitle = stringResource(R.string.playlist_track_menu_sort_style_subtitle),
        trailing = { Switch(checked = playlistTrackMenuSortStyle, onCheckedChange = AppSettings::setPlaylistTrackMenuSortStyle) },
        onClick = { AppSettings.setPlaylistTrackMenuSortStyle(!playlistTrackMenuSortStyle) },
    )
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.Tune,
        title = stringResource(R.string.player_details_menu_sort_style),
        subtitle = stringResource(R.string.player_details_menu_sort_style_subtitle),
        trailing = { Switch(checked = playerDetailsMenuSortStyle, onCheckedChange = AppSettings::setPlayerDetailsMenuSortStyle) },
        onClick = { AppSettings.setPlayerDetailsMenuSortStyle(!playerDetailsMenuSortStyle) },
    )
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.Tune,
        title = stringResource(R.string.smart_playlists_enabled),
        subtitle = stringResource(R.string.smart_playlists_enabled_subtitle),
        trailing = {
            Switch(checked = smartPlaylistsEnabled, onCheckedChange = AppSettings::setSmartPlaylistsEnabled)
        },
        onClick = { AppSettings.setSmartPlaylistsEnabled(!smartPlaylistsEnabled) },
    )
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.PlayArrow,
        title = stringResource(R.string.white_collection_action_buttons),
        subtitle = stringResource(R.string.white_collection_action_buttons_subtitle),
        trailing = {
            Switch(
                checked = whiteCollectionActionButtons,
                onCheckedChange = AppSettings::setWhiteCollectionActionButtons,
            )
        },
        onClick = { AppSettings.setWhiteCollectionActionButtons(!whiteCollectionActionButtons) },
    )
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.PlayArrow,
        title = stringResource(R.string.white_collection_play_button),
        subtitle = stringResource(R.string.white_collection_play_button_subtitle),
        trailing = {
            Switch(
                checked = whiteCollectionPlayButton,
                onCheckedChange = AppSettings::setWhiteCollectionPlayButton,
            )
        },
        onClick = { AppSettings.setWhiteCollectionPlayButton(!whiteCollectionPlayButton) },
    )
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.VisibilityOff,
        title = stringResource(R.string.hide_playlist_play_button_label),
        subtitle = stringResource(R.string.hide_playlist_play_button_label_subtitle),
        trailing = {
            Switch(
                checked = hidePlaylistPlayButtonLabel,
                onCheckedChange = AppSettings::setHidePlaylistPlayButtonLabel,
            )
        },
        onClick = { AppSettings.setHidePlaylistPlayButtonLabel(!hidePlaylistPlayButtonLabel) },
    )
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.VisibilityOff,
        title = stringResource(R.string.hide_library_new_playlist_tap_label),
        subtitle = stringResource(R.string.hide_library_new_playlist_tap_label_subtitle),
        trailing = {
            Switch(
                checked = hideLibraryNewPlaylistTapLabel,
                onCheckedChange = AppSettings::setHideLibraryNewPlaylistTapLabel,
            )
        },
        onClick = { AppSettings.setHideLibraryNewPlaylistTapLabel(!hideLibraryNewPlaylistTapLabel) },
    )
    RowDivider()
    FrostedLibraryNewPlaylistMenuSettingsRow()
    RowDivider()
    FrostedLibraryOverflowMenuSettingsRow()
    RowDivider()
    AddToPlaylistMenuArtworkColorSettingsRow()
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.VisibilityOff,
        title = stringResource(R.string.hide_collection_top_bar),
        subtitle = stringResource(R.string.hide_collection_top_bar_subtitle),
        trailing = {
            Switch(
                checked = hideCollectionTopBar,
                onCheckedChange = AppSettings::setHideCollectionTopBar,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                    checkedBorderColor = MaterialTheme.colorScheme.primary,
                ),
            )
        },
        onClick = { AppSettings.setHideCollectionTopBar(!hideCollectionTopBar) },
    )
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.VisibilityOff,
        title = stringResource(R.string.hide_floating_collection_controls),
        subtitle = stringResource(R.string.hide_floating_collection_controls_subtitle),
        trailing = {
            Switch(
                checked = hideFloatingCollectionControls,
                onCheckedChange = AppSettings::setHideFloatingCollectionControls,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                    checkedBorderColor = MaterialTheme.colorScheme.primary,
                ),
            )
        },
        onClick = { AppSettings.setHideFloatingCollectionControls(!hideFloatingCollectionControls) },
    )
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.Person,
        title = stringResource(R.string.artists_open_albums),
        subtitle = stringResource(R.string.artists_open_albums_subtitle),
        trailing = {
            Switch(checked = artistsOpenAlbums, onCheckedChange = AppSettings::setArtistsOpenAlbums)
        },
        onClick = { AppSettings.setArtistsOpenAlbums(!artistsOpenAlbums) },
    )
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.Album,
        title = stringResource(R.string.shuffle_artist_albums),
        subtitle = stringResource(R.string.shuffle_artist_albums_subtitle),
        trailing = {
            Switch(checked = shuffleArtistAlbums, onCheckedChange = AppSettings::setShuffleArtistAlbums)
        },
        onClick = { AppSettings.setShuffleArtistAlbums(!shuffleArtistAlbums) },
    )
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.Cloud,
        title = stringResource(R.string.online_album_artist_artwork),
        subtitle = stringResource(R.string.online_album_artist_artwork_subtitle),
        trailing = {
            Switch(
                checked = onlineAlbumArtistArtwork,
                onCheckedChange = AppSettings::setOnlineAlbumArtistArtwork,
            )
        },
        onClick = { AppSettings.setOnlineAlbumArtistArtwork(!onlineAlbumArtistArtwork) },
    )
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.FilterAlt,
        title = stringResource(R.string.filter_non_music_audio),
        subtitle = stringResource(R.string.filter_non_music_audio_subtitle),
        trailing = {
            Switch(
                checked = filterNonMusicAudio,
                onCheckedChange = AppSettings::setFilterNonMusicAudio,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                    checkedBorderColor = MaterialTheme.colorScheme.primary,
                ),
            )
        },
        onClick = { AppSettings.setFilterNonMusicAudio(!filterNonMusicAudio) },
    )
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.Schedule,
        title = stringResource(R.string.local_music_minimum_duration),
        subtitle = stringResource(R.string.local_music_minimum_duration_subtitle),
        value = stringResource(R.string.local_music_minimum_duration_value, localMusicMinimumDurationSeconds),
    )
    Slider(
        value = localMusicMinimumDurationSeconds.toFloat(),
        onValueChange = { AppSettings.setLocalMusicMinimumDurationSeconds(it.roundToInt()) },
        steps = 59,
        valueRange = AppSettings.MIN_LOCAL_MUSIC_DURATION_SECONDS.toFloat()..AppSettings.MAX_LOCAL_MUSIC_DURATION_SECONDS.toFloat(),
        modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 12.dp),
    )
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.AudioFile,
        title = stringResource(R.string.keep_wav_when_filtering_non_music),
        subtitle = stringResource(R.string.keep_wav_when_filtering_non_music_subtitle),
        trailing = {
            Switch(
                checked = keepWavWhenFilteringNonMusicAudio,
                onCheckedChange = AppSettings::setKeepWavWhenFilteringNonMusicAudio,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                    checkedBorderColor = MaterialTheme.colorScheme.primary,
                ),
            )
        },
        onClick = {
            AppSettings.setKeepWavWhenFilteringNonMusicAudio(!keepWavWhenFilteringNonMusicAudio)
        },
    )
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.AutoAwesome,
        title = stringResource(R.string.auto_fit_library_playlist_names),
        subtitle = stringResource(R.string.auto_fit_library_playlist_names_subtitle),
        trailing = {
            Switch(
                checked = autoFitLibraryPlaylistNames,
                onCheckedChange = AppSettings::setAutoFitLibraryPlaylistNames,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                    checkedBorderColor = MaterialTheme.colorScheme.primary,
                ),
            )
        },
        onClick = { AppSettings.setAutoFitLibraryPlaylistNames(!autoFitLibraryPlaylistNames) },
    )
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.AutoAwesome,
        title = stringResource(R.string.playlist_detail_use_custom_logo),
        subtitle = stringResource(R.string.playlist_detail_use_custom_logo_subtitle),
        trailing = {
            Switch(
                checked = playlistDetailUseCustomLogo,
                onCheckedChange = AppSettings::setPlaylistDetailUseCustomLogo,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                    checkedBorderColor = MaterialTheme.colorScheme.primary,
                ),
            )
        },
        onClick = { AppSettings.setPlaylistDetailUseCustomLogo(!playlistDetailUseCustomLogo) },
    )
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.AutoAwesome,
        title = stringResource(R.string.auto_enlarge_playlist_detail_logo),
        subtitle = stringResource(R.string.auto_enlarge_playlist_detail_logo_subtitle),
        trailing = {
            Switch(
                checked = autoEnlargePlaylistDetailLogo,
                onCheckedChange = AppSettings::setAutoEnlargePlaylistDetailLogo,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                    checkedBorderColor = MaterialTheme.colorScheme.primary,
                ),
            )
        },
        onClick = { AppSettings.setAutoEnlargePlaylistDetailLogo(!autoEnlargePlaylistDetailLogo) },
    )
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.AutoAwesome,
        title = stringResource(R.string.playlist_detail_title_no_wrap),
        subtitle = stringResource(R.string.playlist_detail_title_no_wrap_subtitle),
        trailing = {
            Switch(
                checked = playlistDetailTitleNoWrap,
                onCheckedChange = AppSettings::setPlaylistDetailTitleNoWrap,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                    checkedBorderColor = MaterialTheme.colorScheme.primary,
                ),
            )
        },
        onClick = { AppSettings.setPlaylistDetailTitleNoWrap(!playlistDetailTitleNoWrap) },
    )
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.Album,
        title = stringResource(R.string.playlist_song_artwork),
        subtitle = stringResource(R.string.playlist_song_artwork_subtitle),
        trailing = {
            Switch(
                checked = showPlaylistSongArtwork,
                onCheckedChange = AppSettings::setShowPlaylistSongArtwork,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                    checkedBorderColor = MaterialTheme.colorScheme.primary,
                ),
            )
        },
        onClick = { AppSettings.setShowPlaylistSongArtwork(!showPlaylistSongArtwork) },
    )
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.Refresh,
        title = stringResource(R.string.refresh_playlist_tags_on_pull),
        subtitle = stringResource(R.string.refresh_playlist_tags_on_pull_subtitle),
        trailing = {
            Switch(
                checked = refreshPlaylistTagsOnPull,
                onCheckedChange = AppSettings::setRefreshPlaylistTagsOnPull,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                    checkedBorderColor = MaterialTheme.colorScheme.primary,
                ),
            )
        },
        onClick = { AppSettings.setRefreshPlaylistTagsOnPull(!refreshPlaylistTagsOnPull) },
    )
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.Refresh,
        title = stringResource(R.string.playlist_refresh_indicator_style),
        subtitle = stringResource(R.string.playlist_refresh_indicator_style_subtitle),
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(
                        when (playlistRefreshIndicatorStyle) {
                            PlaylistRefreshIndicatorStyle.ORIGINAL -> R.string.playlist_refresh_indicator_original
                            PlaylistRefreshIndicatorStyle.SEMI_TRANSPARENT -> R.string.playlist_refresh_indicator_semi_transparent
                            PlaylistRefreshIndicatorStyle.HIDDEN -> R.string.playlist_refresh_indicator_hidden
                        },
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Chevron()
            }
        },
        onClick = onChoosePlaylistRefreshIndicatorStyle,
    )
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.Album,
        title = stringResource(R.string.collection_song_artwork),
        subtitle = stringResource(R.string.collection_song_artwork_subtitle),
        trailing = {
            Switch(
                checked = showCollectionSongArtwork,
                onCheckedChange = AppSettings::setShowCollectionSongArtwork,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                    checkedBorderColor = MaterialTheme.colorScheme.primary,
                ),
            )
        },
        onClick = { AppSettings.setShowCollectionSongArtwork(!showCollectionSongArtwork) },
    )
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.Search,
        title = stringResource(R.string.hide_local_quick_search),
        subtitle = stringResource(R.string.hide_local_quick_search_subtitle),
        trailing = {
            Switch(
                checked = hideLocalQuickSearch,
                onCheckedChange = AppSettings::setHideLocalQuickSearch,
            )
        },
        onClick = { AppSettings.setHideLocalQuickSearch(!hideLocalQuickSearch) },
    )
    RowDivider()
    SongRecognitionIconSettingsRow()
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.Search,
        title = stringResource(R.string.local_search_collection_song_artwork),
        subtitle = stringResource(R.string.local_search_collection_song_artwork_subtitle),
        trailing = {
            Switch(
                checked = localSearchCollectionSongArtwork,
                onCheckedChange = AppSettings::setLocalSearchCollectionSongArtwork,
            )
        },
        onClick = { AppSettings.setLocalSearchCollectionSongArtwork(!localSearchCollectionSongArtwork) },
    )
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.Search,
        title = stringResource(R.string.local_search_full_screen_artwork),
        subtitle = stringResource(R.string.local_search_full_screen_artwork_subtitle),
        trailing = {
            Switch(
                checked = localSearchFullScreenArtwork,
                onCheckedChange = AppSettings::setLocalSearchFullScreenArtwork,
            )
        },
        onClick = { AppSettings.setLocalSearchFullScreenArtwork(!localSearchFullScreenArtwork) },
    )
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.Language,
        title = stringResource(R.string.localize_library_collection_count),
        subtitle = stringResource(R.string.localize_library_collection_count_subtitle),
        trailing = {
            Switch(
                checked = localizeLibraryCollectionCount,
                onCheckedChange = AppSettings::setLocalizeLibraryCollectionCount,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                    checkedBorderColor = MaterialTheme.colorScheme.primary,
                ),
            )
        },
        onClick = { AppSettings.setLocalizeLibraryCollectionCount(!localizeLibraryCollectionCount) },
    )
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.Language,
        title = stringResource(R.string.localize_library_all_label),
        subtitle = stringResource(R.string.localize_library_all_label_subtitle),
        trailing = {
            Switch(
                checked = localizeLibraryAllLabel,
                onCheckedChange = AppSettings::setLocalizeLibraryAllLabel,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                    checkedBorderColor = MaterialTheme.colorScheme.primary,
                ),
            )
        },
        onClick = { AppSettings.setLocalizeLibraryAllLabel(!localizeLibraryAllLabel) },
    )
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.Album,
        title = stringResource(R.string.keep_collection_artwork_aspect_ratio),
        subtitle = stringResource(R.string.keep_collection_artwork_aspect_ratio_subtitle),
        trailing = {
            Switch(
                checked = keepCollectionArtworkAspectRatio,
                onCheckedChange = AppSettings::setKeepCollectionArtworkAspectRatio,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                    checkedBorderColor = MaterialTheme.colorScheme.primary,
                ),
            )
        },
        onClick = { AppSettings.setKeepCollectionArtworkAspectRatio(!keepCollectionArtworkAspectRatio) },
    )
}
}

@Composable
private fun ArtistSignatureApiSettingsRow(onOpenEditor: () -> Unit) {
    val enabled by AppSettings.signatureApiEnabled.collectAsStateWithLifecycle()

    SettingsRow(
        icon = Icons.Rounded.Person,
        title = stringResource(R.string.artist_signatures),
        subtitle = stringResource(R.string.artist_signatures_subtitle),
        trailing = {
            Switch(
                checked = enabled,
                onCheckedChange = AppSettings::setSignatureApiEnabled,
            )
        },
        onClick = onOpenEditor,
    )
}

@Composable
private fun LocalArtistOnlineArtworkSettingsRow() {
    val enabled by AppSettings.loadOnlineArtworkForLocalArtists.collectAsStateWithLifecycle()
    SettingsRow(
        icon = Icons.Rounded.Cloud,
        title = stringResource(R.string.load_online_artwork_for_local_artists),
        subtitle = stringResource(R.string.load_online_artwork_for_local_artists_subtitle),
        trailing = {
            Switch(
                checked = enabled,
                onCheckedChange = AppSettings::setLoadOnlineArtworkForLocalArtists,
            )
        },
        onClick = { AppSettings.setLoadOnlineArtworkForLocalArtists(!enabled) },
    )
}

@Composable
private fun SearchArtistOnlineArtworkSettingsRow() {
    val enabled by AppSettings.loadOnlineArtworkForSearchArtists.collectAsStateWithLifecycle()
    SettingsRow(
        icon = Icons.Rounded.Cloud,
        title = stringResource(R.string.load_online_artwork_for_search_artists),
        subtitle = stringResource(R.string.load_online_artwork_for_search_artists_subtitle),
        trailing = {
            Switch(
                checked = enabled,
                onCheckedChange = AppSettings::setLoadOnlineArtworkForSearchArtists,
            )
        },
        onClick = { AppSettings.setLoadOnlineArtworkForSearchArtists(!enabled) },
    )
}

@Composable
private fun ArtistSignatureApiSettingsDialog(
    show: Boolean,
    onDismiss: () -> Unit,
) {
    if (!show) return
    val storedUrl by AppSettings.signatureApiUrl.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var input by remember(storedUrl) { mutableStateOf(storedUrl) }
    var testing by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf<Boolean?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.artist_signatures_url)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.artist_signatures_subtitle))
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it; testResult = null },
                    label = { Text(stringResource(R.string.artist_signatures_url)) },
                    placeholder = { Text(stringResource(R.string.artist_signatures_url_hint)) },
                    singleLine = true,
                    enabled = !testing,
                )
                testResult?.let { success ->
                    Text(
                        stringResource(if (success) R.string.connected else R.string.artist_signatures_test_failed),
                        color = if (success) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            Row {
                TextButton(
                    enabled = input.isNotBlank() && !testing,
                    onClick = {
                        val normalized = AppSettings.normalizeSignatureApiUrl(input)
                        if (!ArtistSignatureRepository.isValidBaseUrl(normalized)) {
                            testResult = false
                        } else {
                            testing = true
                            scope.launch {
                                testResult = ArtistSignatureRepository.checkHealth(normalized)
                                testing = false
                            }
                        }
                    },
                ) { Text(stringResource(R.string.artist_signatures_test)) }
                TextButton(
                    enabled = !testing,
                    onClick = {
                        AppSettings.setSignatureApiUrl(input)
                        ArtistSignatureRepository.clear()
                        onDismiss()
                    },
                ) { Text(stringResource(R.string.save)) }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}

@Composable
private fun SpotifyCanvasSettingsRows(onOpenSetup: () -> Unit) {
    val storedToken by AppSettings.spotifySpdcToken.collectAsStateWithLifecycle()
    val prioritizeSpotify by AppSettings.prioritizeSpotifyCanvas.collectAsStateWithLifecycle()

    SettingsRow(
        icon = Icons.Rounded.SmartDisplay,
        title = stringResource(R.string.spotify_canvas_setup),
        subtitle = stringResource(R.string.spotify_canvas_setup_description),
        value = if (storedToken.isBlank()) null else stringResource(R.string.spotify_canvas_cookie_saved),
        onClick = onOpenSetup,
    )
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.MotionPhotosOff,
        title = stringResource(R.string.prioritize_spotify_canvas),
        subtitle = stringResource(R.string.prioritize_spotify_canvas_subtitle),
        trailing = {
            Switch(
                checked = prioritizeSpotify,
                onCheckedChange = AppSettings::setPrioritizeSpotifyCanvas,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                    checkedBorderColor = MaterialTheme.colorScheme.primary,
                ),
            )
        },
        onClick = { AppSettings.setPrioritizeSpotifyCanvas(!prioritizeSpotify) },
    )
}

@Composable
private fun SpotifyCanvasSetupDialog(
    show: Boolean,
    onDismiss: () -> Unit,
) {
    if (!show) return
    val storedToken by AppSettings.spotifySpdcToken.collectAsStateWithLifecycle()
    var input by remember(storedToken) { mutableStateOf(storedToken) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.spotify_canvas_setup)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.spotify_canvas_setup_description))
                Text(stringResource(R.string.spotify_canvas_setup_steps))
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    label = { Text(stringResource(R.string.spdc_token)) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    AppSettings.setSpotifySpdcToken(input.trim())
                    onDismiss()
                },
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}

@Composable
private fun MusicServersSettingsGroup(
    onClick: () -> Unit,
) {
    SettingsGroup(header = stringResource(R.string.music_servers)) {
        SettingsRow(
            icon = Icons.Rounded.Cloud,
            title = stringResource(R.string.music_servers),
            subtitle = stringResource(R.string.music_servers_subtitle),
            trailing = { Chevron() },
            onClick = onClick,
        )
    }
}

@Composable
private fun SourcesSettingsGroup(onClick: () -> Unit) {
    SettingsGroup(header = stringResource(R.string.audio_quality)) {
        SettingsRow(
            icon = Icons.Rounded.Cloud,
            title = stringResource(R.string.source),
            subtitle = stringResource(R.string.sources_subtitle),
            trailing = { Chevron() },
            onClick = onClick,
        )
    }
}

@Composable
private fun MusicServerManagerSheetHost(visible: Boolean, onDismiss: () -> Unit) {
    if (visible) MusicServerManagerSheet(onDismiss = onDismiss)
}

/** Grid columns are shared with the grid's pinch gesture and saved per page. */
@Composable
private fun GridSizeSettingsRows() {
    SettingsRow(
        icon = Icons.Rounded.ViewStream,
        title = stringResource(R.string.grid_size),
        subtitle = stringResource(R.string.grid_size_subtitle),
    )
    val kinds = listOf(
        com.music.bitchord.data.settings.GridKind.SONGS to R.string.grid_size_songs,
        com.music.bitchord.data.settings.GridKind.ALBUMS to R.string.grid_size_albums,
        com.music.bitchord.data.settings.GridKind.ARTISTS to R.string.grid_size_artists,
        com.music.bitchord.data.settings.GridKind.ALBUM_ARTISTS to R.string.grid_size_album_artists,
        com.music.bitchord.data.settings.GridKind.LIBRARY to R.string.grid_size_library,
        com.music.bitchord.data.settings.GridKind.COLLECTION_SONGS to R.string.grid_size_collection,
    )
    kinds.forEach { (kind, labelRes) ->
        val columns = com.music.bitchord.ui.components.rememberGridColumns(kind)
        Column(modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(labelRes),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = stringResource(R.string.grid_columns_value, columns),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Slider(
                value = columns.toFloat(),
                onValueChange = { AppSettings.setGridColumns(kind, it.roundToInt()) },
                valueRange = com.music.bitchord.data.settings.GridKind.MIN_COLUMNS.toFloat()..
                    com.music.bitchord.data.settings.GridKind.MAX_COLUMNS.toFloat(),
                steps = com.music.bitchord.data.settings.GridKind.MAX_COLUMNS -
                    com.music.bitchord.data.settings.GridKind.MIN_COLUMNS - 1,
            )
        }
    }
    val titleOverlay by AppSettings.gridTitleOverlay.collectAsStateWithLifecycle()
    SettingsRow(
        icon = Icons.Rounded.ViewStream,
        title = stringResource(R.string.grid_titles),
        subtitle = stringResource(R.string.grid_titles_subtitle),
    )
    SegmentedControl(
        options = listOf(
            stringResource(R.string.grid_titles_below),
            stringResource(R.string.grid_titles_on_art),
        ),
        selectedIndex = if (titleOverlay) 1 else 0,
        onSelect = { AppSettings.setGridTitleOverlay(it == 1) },
        modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 14.dp),
    )
    val hidePlaylistPlayButton by AppSettings.hideLibraryGridPlaylistPlayButton.collectAsStateWithLifecycle()
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.PlayArrow,
        title = stringResource(R.string.hide_library_grid_playlist_play_button),
        subtitle = stringResource(R.string.hide_library_grid_playlist_play_button_subtitle),
        trailing = {
            Switch(
                checked = hidePlaylistPlayButton,
                onCheckedChange = AppSettings::setHideLibraryGridPlaylistPlayButton,
            )
        },
        onClick = { AppSettings.setHideLibraryGridPlaylistPlayButton(!hidePlaylistPlayButton) },
    )
    val playlistMenuUsesArtworkColor by AppSettings.libraryGridPlaylistMenuUsesArtworkColor.collectAsStateWithLifecycle()
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.AutoAwesome,
        title = stringResource(R.string.library_grid_playlist_menu_artwork_color),
        subtitle = stringResource(R.string.library_grid_playlist_menu_artwork_color_subtitle),
        trailing = {
            Switch(
                checked = playlistMenuUsesArtworkColor,
                onCheckedChange = AppSettings::setLibraryGridPlaylistMenuUsesArtworkColor,
            )
        },
        onClick = { AppSettings.setLibraryGridPlaylistMenuUsesArtworkColor(!playlistMenuUsesArtworkColor) },
    )
}

@Composable
private fun CustomFontSettingsRows(onPickFont: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val fontName by AppSettings.customFontName.collectAsStateWithLifecycle()
    val fontPath by AppSettings.customFontPath.collectAsStateWithLifecycle()
    SettingsRow(
        icon = Icons.Rounded.Language,
        title = stringResource(R.string.font_title),
        subtitle = stringResource(R.string.font_subtitle),
        value = if (fontPath.isNotEmpty()) fontName.ifBlank { stringResource(R.string.font_custom) }
            else stringResource(R.string.font_default),
        onClick = onPickFont,
    )
    if (fontPath.isNotEmpty()) {
        RowDivider()
        SettingsRow(
            icon = Icons.Rounded.DeleteSweep,
            title = stringResource(R.string.font_reset),
            onClick = { com.music.bitchord.ui.theme.CustomFont.reset(context) },
        )
    }
}

@Composable
private fun WidgetFontSettingsRows() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val liquidGlass by AppSettings.widgetLiquidGlass.collectAsStateWithLifecycle()
    val enabled by AppSettings.widgetCustomFontEnabled.collectAsStateWithLifecycle()
    val family by AppSettings.widgetFontFamily.collectAsStateWithLifecycle()
    val textColorHex by AppSettings.widgetTextColorHex.collectAsStateWithLifecycle()
    var showTextColorDialog by rememberSaveable { mutableStateOf(false) }
    SettingsRow(
        icon = Icons.Rounded.BlurOn,
        title = stringResource(R.string.widget_liquid_glass),
        subtitle = stringResource(R.string.widget_liquid_glass_subtitle),
        trailing = {
            Switch(
                checked = liquidGlass,
                onCheckedChange = AppSettings::setWidgetLiquidGlass,
            )
        },
        onClick = { AppSettings.setWidgetLiquidGlass(!liquidGlass) },
    )
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.Language,
        title = stringResource(R.string.widget_custom_font),
        subtitle = stringResource(R.string.widget_custom_font_subtitle),
        trailing = {
            Switch(
                checked = enabled,
                onCheckedChange = {
                    AppSettings.setWidgetCustomFontEnabled(it)
                    com.music.bitchord.widget.MediaWidget.refresh(context)
                },
            )
        },
        onClick = {
            AppSettings.setWidgetCustomFontEnabled(!enabled)
            com.music.bitchord.widget.MediaWidget.refresh(context)
        },
    )
    if (enabled) {
        RowDivider()
        SettingsRow(
            icon = Icons.Rounded.Language,
            title = stringResource(R.string.widget_font_family),
            subtitle = stringResource(R.string.widget_font_family_subtitle),
            value = stringResource(
                when (family) {
                    "serif" -> R.string.widget_font_serif
                    "monospace" -> R.string.widget_font_monospace
                    "noto-sans-jp" -> R.string.widget_font_noto_sans_jp
                    else -> R.string.widget_font_sans
                },
            ),
            onClick = {
                AppSettings.nextWidgetFontFamily()
                com.music.bitchord.widget.MediaWidget.refresh(context)
            },
        )
    }
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.Gradient,
        title = stringResource(R.string.widget_text_color),
        subtitle = stringResource(R.string.widget_text_color_subtitle),
        value = textColorHex ?: stringResource(R.string.widget_text_color_automatic),
        onClick = { showTextColorDialog = true },
    )
    if (showTextColorDialog) {
        WidgetTextColorEditorDialog(
            initialColorHex = textColorHex,
            onDismiss = { showTextColorDialog = false },
            onSave = { value ->
                AppSettings.setWidgetTextColorHex(value)
                com.music.bitchord.widget.MediaWidget.refresh(context)
                showTextColorDialog = false
            },
        )
    }
}

@Composable
private fun WidgetTextColorEditorDialog(
    initialColorHex: String?,
    onDismiss: () -> Unit,
    onSave: (String?) -> Unit,
) {
    var draft by remember(initialColorHex) { mutableStateOf(initialColorHex.orEmpty()) }
    val normalized = draft.trim().uppercase(Locale.ROOT)
    val isAutomatic = normalized.isEmpty()
    val validColor = isAutomatic || normalized.matches(Regex("#[0-9A-F]{6}"))
    val fallbackPreviewColor = MaterialTheme.colorScheme.onSurfaceVariant
    val previewColor = if (isAutomatic || !validColor) {
        fallbackPreviewColor
    } else {
        runCatching { Color(android.graphics.Color.parseColor(normalized)) }
            .getOrDefault(fallbackPreviewColor)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.widget_text_color)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    stringResource(R.string.widget_text_color_subtitle),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it.take(16) },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        label = { Text(stringResource(R.string.widget_text_color_hex_hint)) },
                        isError = !validColor,
                        supportingText = if (!validColor) {
                            { Text(stringResource(R.string.widget_text_color_hex_invalid)) }
                        } else null,
                    )
                    Spacer(Modifier.width(12.dp))
                    Box(
                        Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(previewColor),
                    )
                }
                if (isAutomatic) {
                    Text(
                        stringResource(R.string.widget_text_color_automatic),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = validColor,
                onClick = { onSave(normalized.takeIf(String::isNotEmpty)) },
            ) { Text(stringResource(R.string.done)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}

@Composable
private fun PlayerVolumeBarVerticalOffsetSettingsRows() {
    val offset by AppSettings.playerVolumeBarVerticalOffsetDp.collectAsStateWithLifecycle()
    SettingsRow(
        icon = Icons.AutoMirrored.Rounded.VolumeUp,
        title = stringResource(R.string.player_volume_bar_vertical_offset),
        subtitle = stringResource(R.string.player_volume_bar_vertical_offset_subtitle),
        trailing = {
            Text(
                stringResource(R.string.player_volume_bar_vertical_offset_value, offset),
                color = MaterialTheme.colorScheme.primary,
            )
        },
    )
    Slider(
        value = offset.toFloat(),
        onValueChange = { AppSettings.setPlayerVolumeBarVerticalOffsetDp(it.roundToInt()) },
        valueRange = -96f..16f,
        steps = 111,
        modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 12.dp),
    )
}

@Composable
private fun PlayerLyricsCustomFontSettingsRows() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val enabled by AppSettings.playerLyricsCustomFontEnabled.collectAsStateWithLifecycle()
    val fontPath by AppSettings.playerLyricsCustomFontPath.collectAsStateWithLifecycle()
    val fontName by AppSettings.playerLyricsCustomFontName.collectAsStateWithLifecycle()
    val fontPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { selected ->
        if (selected == null) return@rememberLauncherForActivityResult
        com.music.bitchord.ui.theme.CustomFont.importForPlayerLyrics(context, selected)
            .onSuccess { name -> Toast.makeText(context, context.getString(R.string.font_applied, name), Toast.LENGTH_SHORT).show() }
            .onFailure { error -> Toast.makeText(context, context.getString(R.string.font_load_error, error.message.orEmpty()), Toast.LENGTH_LONG).show() }
    }
    SettingsRow(
        icon = Icons.AutoMirrored.Rounded.Notes,
        title = stringResource(R.string.player_lyrics_custom_font_enabled),
        subtitle = stringResource(R.string.player_lyrics_custom_font_subtitle),
        trailing = {
            Switch(
                checked = enabled,
                onCheckedChange = AppSettings::setPlayerLyricsCustomFontEnabled,
            )
        },
        onClick = { AppSettings.setPlayerLyricsCustomFontEnabled(!enabled) },
    )
    RowDivider()
    SettingsRow(
        icon = Icons.Rounded.Language,
        title = stringResource(R.string.player_lyrics_custom_font),
        subtitle = stringResource(R.string.player_lyrics_custom_font_picker_subtitle),
        value = if (fontPath.isNotBlank()) fontName.ifBlank { stringResource(R.string.font_custom) }
            else stringResource(R.string.font_default),
        onClick = {
            fontPicker.launch(arrayOf("font/ttf", "font/otf", "font/sfnt", "application/x-font-ttf", "application/octet-stream", "*/*"))
        },
    )
    if (fontPath.isNotBlank()) {
        RowDivider()
        SettingsRow(
            icon = Icons.Rounded.DeleteSweep,
            title = stringResource(R.string.player_lyrics_custom_font_reset),
            onClick = { com.music.bitchord.ui.theme.CustomFont.resetPlayerLyrics(context) },
        )
    }
}

@Composable
private fun VolumeHandoffRows(
    canHearConnections: Boolean,
    onRequestBluetoothPermission: () -> Unit,
) {
    val enabled by AppSettings.volumeHandoff.collectAsStateWithLifecycle()
    SettingsRow(
        icon = Icons.AutoMirrored.Rounded.VolumeUp,
        title = stringResource(R.string.volume_handoff),
        subtitle = stringResource(R.string.volume_handoff_subtitle),
        trailing = {
            Switch(
                checked = enabled,
                onCheckedChange = AppSettings::setVolumeHandoff,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                    checkedBorderColor = MaterialTheme.colorScheme.primary,
                ),
            )
        },
        onClick = { AppSettings.setVolumeHandoff(!enabled) },
    )
    if (enabled && !canHearConnections && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        SettingsRow(
            icon = Icons.Rounded.Headphones,
            title = stringResource(R.string.volume_handoff_bluetooth),
            subtitle = stringResource(R.string.volume_handoff_bluetooth_subtitle),
            onClick = onRequestBluetoothPermission,
        )
    }
}

/** "3 months of listening" — the unit a backup is actually measured in. */
private fun Context.countOfMonths(months: Int): String = if (months == 0) {
    getString(R.string.no_listening_history)
} else {
    resources.getQuantityString(R.plurals.listening_month_count, months, months)
}



@Composable
private fun ThemeMode.localizedLabel(): String = stringResource(
    when (this) {
        ThemeMode.SYSTEM -> R.string.system
        ThemeMode.LIGHT -> R.string.light
        ThemeMode.DARK -> R.string.dark
        ThemeMode.AMOLED -> R.string.theme_amoled
        ThemeMode.ARTWORK -> R.string.theme_match_artwork
        ThemeMode.PLAYER_COLORS -> R.string.theme_player_screen_colors
        ThemeMode.PLAYER_BACKGROUND -> R.string.theme_player_background
        ThemeMode.CUSTOM_IMAGE -> R.string.theme_custom_image
    },
)

@Composable
private fun MediaControlSecondaryAction.localizedLabel(): String = stringResource(
    when (this) {
        MediaControlSecondaryAction.SHUFFLE -> R.string.media_control_shuffle
        MediaControlSecondaryAction.PLAYLISTS -> R.string.media_control_playlists
        MediaControlSecondaryAction.LYRICS -> R.string.media_control_lyrics
        MediaControlSecondaryAction.QUEUE -> R.string.media_control_queue
    },
)

@Composable
private fun TransportSideAction.localizedLabel(): String = stringResource(
    when (this) {
        TransportSideAction.NONE -> R.string.transport_action_none
        TransportSideAction.SHUFFLE -> R.string.shuffle
        TransportSideAction.REPEAT -> R.string.repeat_all
        TransportSideAction.FAVORITE -> R.string.quick_action_favorite
        TransportSideAction.LYRICS -> R.string.quick_action_lyrics
        TransportSideAction.QUEUE -> R.string.quick_action_queue
        TransportSideAction.PLAYLISTS -> R.string.quick_action_playlists
        TransportSideAction.SEARCH -> R.string.quick_action_search
    },
)

@Composable
private fun BluetoothButtonAction.localizedLabel(): String = stringResource(
    when (this) {
        BluetoothButtonAction.PLAY_PAUSE -> R.string.bluetooth_button_play_pause
        BluetoothButtonAction.NEXT_TRACK -> R.string.bluetooth_button_next
        BluetoothButtonAction.PREVIOUS_TRACK -> R.string.bluetooth_button_previous
        BluetoothButtonAction.TOGGLE_SHUFFLE -> R.string.bluetooth_button_shuffle
        BluetoothButtonAction.TOGGLE_FAVORITE -> R.string.bluetooth_button_favorite
    },
)

@Composable
private fun PlayerDetailsAction.localizedLabel(): String = stringResource(
    when (this) {
        PlayerDetailsAction.DOWNLOAD -> R.string.download
        PlayerDetailsAction.DELETE_DOWNLOAD -> R.string.delete_download
        PlayerDetailsAction.ALBUM -> R.string.go_to_album
        PlayerDetailsAction.ARTIST -> R.string.go_to_artist
        PlayerDetailsAction.OPEN_FOLDER -> R.string.open_folder
        PlayerDetailsAction.ADD_TO_PLAYLIST -> R.string.add_to_playlist
        PlayerDetailsAction.REGISTERED_PLAYLISTS -> R.string.song_registered_playlists
        PlayerDetailsAction.CHANGE_ARTIST_IMAGE -> R.string.change_artist_image
        PlayerDetailsAction.EQUALIZER -> R.string.equalizer
        PlayerDetailsAction.CHROMECAST -> R.string.chromecast
        PlayerDetailsAction.PLAYBACK_TUNING -> R.string.playback_tuning
        PlayerDetailsAction.SLEEP_TIMER -> R.string.sleep_timer
        PlayerDetailsAction.BOOKMARKS -> R.string.track_bookmarks
        PlayerDetailsAction.TAG_EDITOR -> R.string.tag_editor
        PlayerDetailsAction.EDIT_LYRICS -> R.string.edit_lyrics
        PlayerDetailsAction.DETAILS -> R.string.details
        PlayerDetailsAction.SHARE_FILE -> R.string.share_file
        PlayerDetailsAction.SHARE_NOW_PLAYING -> R.string.share_now_playing
    },
)

@Composable
private fun PillMotionStyle.localizedLabel(): String = stringResource(
    when (this) {
        PillMotionStyle.FAST -> R.string.pill_motion_fast
        PillMotionStyle.FLUID -> R.string.pill_motion_fluid
        PillMotionStyle.RELAXED -> R.string.pill_motion_relaxed
    },
)

private fun openEqualizer(context: Context, sessionId: Int) {
    val intent = Intent(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL).apply {
        putExtra(AudioEffect.EXTRA_AUDIO_SESSION, sessionId)
        putExtra(AudioEffect.EXTRA_PACKAGE_NAME, context.packageName)
        putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
    }
    runCatching { context.startActivity(intent) }.onFailure {
        Toast.makeText(context, context.getString(R.string.no_equalizer), Toast.LENGTH_SHORT).show()
    }
}



// ---- Building blocks --------------------------------------------------------

internal val GroupShape = RoundedCornerShape(14.dp)
internal val GROUP_INSET = 16.dp
internal val ROW_INSET = 16.dp
internal val ICON_SIZE = 22.dp
internal val ICON_GAP = 14.dp

/** Where a row's text starts — dividers are inset to match, as on iOS. */
internal val TEXT_INSET = ROW_INSET + ICON_SIZE + ICON_GAP

/**
 * One inset card of rows, with an uppercase header above and an optional
 * plain-language [footer] below. Rows are separated by [RowDivider].
 */
@Composable
internal fun SettingsGroup(
    header: String? = null,
    footer: String? = null,
    content: @Composable () -> Unit,
) {
    if (header != null) {
        Text(
            text = header.uppercase(Locale.ROOT),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(
                start = GROUP_INSET + 4.dp,
                end = GROUP_INSET,
                top = 26.dp,
                bottom = 8.dp,
            ),
        )
    } else {
        Spacer(Modifier.height(26.dp))
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = GROUP_INSET)
            .clip(GroupShape)
            .background(MaterialTheme.colorScheme.surfaceVariant),
    ) {
        // A plain background does not establish LocalContentColor. Explicitly
        // provide the theme's foreground so default click ripples and controls
        // stay visible in both dark surfaces and AMOLED black.
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
            content()
        }
    }
    if (footer != null) {
        Text(
            text = footer,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(
                start = GROUP_INSET + 4.dp,
                end = GROUP_INSET + 4.dp,
                top = 8.dp,
            ),
        )
    }
}

@Composable
internal fun RowDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = TEXT_INSET),
        thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.outline,
    )
}

/**
 * The standard row: glyph, title, optional subtitle, and on the right either
 * [trailing] (a switch, say) or the current [value] followed by a chevron.
 *
 * [iconPainter] is for the handful of rows whose glyph is a drawable rather
 * than a Material icon — the Dolby double-D, which is a mark and not something
 * to approximate with the nearest speaker outline. Exactly one of it and [icon]
 * is expected; the painter wins where both are given.
 */
@Composable
internal fun SettingsRow(
    icon: ImageVector? = null,
    title: String,
    subtitle: String? = null,
    subtitleContent: (@Composable () -> Unit)? = null,
    value: String? = null,
    badge: String? = null,
    enabled: Boolean = true,
    iconPainter: Painter? = null,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null && enabled) Modifier.clickable(onClick = onClick) else Modifier)
            .alpha(if (enabled) 1f else 0.45f)
            .heightIn(min = 52.dp)
            .padding(horizontal = ROW_INSET, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (iconPainter != null) {
            Icon(
                painter = iconPainter,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.size(ICON_SIZE),
            )
        } else if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.size(ICON_SIZE),
            )
        }
        Spacer(Modifier.width(ICON_GAP))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (badge != null) {
                    Spacer(Modifier.width(8.dp))
                    Badge(badge)
                }
            }
            if (subtitleContent != null) {
                subtitleContent()
            } else if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 5,
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        if (trailing != null) {
            trailing()
        } else if (value != null || onClick != null) {
            if (value != null) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
                Spacer(Modifier.width(4.dp))
            }
            Chevron()
        }
    }
}

@Composable
private fun PlamoModelSettingsRow(
    downloaded: Boolean,
    partialBytes: Long,
    progressPercent: Int,
    canDownload: Boolean,
    onClick: () -> Unit,
) {
    val subtitle = when {
        progressPercent >= 0 -> stringResource(R.string.lyrics_translation_plamo_downloading, progressPercent)
        downloaded -> stringResource(R.string.lyrics_translation_plamo_ready)
        partialBytes > 0L -> stringResource(
            R.string.lyrics_translation_plamo_partial_available,
            android.text.format.Formatter.formatShortFileSize(LocalContext.current, partialBytes),
        )
        !canDownload -> stringResource(R.string.lyrics_translation_plamo_model_requires_network)
        else -> stringResource(R.string.lyrics_translation_plamo_model_subtitle)
    }
    SettingsRow(
        icon = if (downloaded || partialBytes > 0L) Icons.Rounded.DeleteSweep else Icons.Rounded.FileDownload,
        title = stringResource(R.string.lyrics_translation_plamo_model),
        subtitle = subtitle,
        enabled = downloaded || partialBytes > 0L || canDownload || progressPercent >= 0,
        onClick = onClick,
        trailing = {
            if (progressPercent >= 0) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            } else {
                IconButton(onClick = onClick, enabled = downloaded || partialBytes > 0L || canDownload) {
                    Icon(
                        imageVector = if (downloaded || partialBytes > 0L) Icons.Rounded.DeleteSweep else Icons.Rounded.FileDownload,
                        contentDescription = stringResource(
                            if (downloaded || partialBytes > 0L) R.string.delete else R.string.lyrics_translation_plamo_download,
                        ),
                    )
                }
            }
        },
    )
}

/**
 * A toggle that reads as part of the option above it rather than a setting
 * of its own: no icon, no divider, and pulled up close against its parent
 * instead of getting the same breathing room a full [SettingsRow] gets.
 */
@Composable
internal fun SettingsSubRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    badge: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(start = ROW_INSET, end = ROW_INSET, top = 0.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (badge != null) {
                    Spacer(Modifier.width(8.dp))
                    Badge(badge)
                }
            }
            subtitle?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedTrackColor = MaterialTheme.colorScheme.primary,
                checkedBorderColor = MaterialTheme.colorScheme.primary,
            ),
        )
    }
}

/** Marks the connection whose ceiling is actually in force right now. */
@Composable
internal fun Badge(text: String) {
    Text(
        text = text.uppercase(Locale.ROOT),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

@Composable
internal fun Chevron() {
    Icon(
        Icons.Rounded.ChevronRight,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
        modifier = Modifier.size(20.dp),
    )
}

/** A continuous setting: label and current value on one line, track beneath. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SliderRow(
    icon: ImageVector,
    title: String,
    value: String,
    sliderValue: Float,
    onSliderValue: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    subtitle: String? = null,
) {
    val colors = SliderDefaults.colors(
        thumbColor = MaterialTheme.colorScheme.primary,
        activeTrackColor = MaterialTheme.colorScheme.primary,
        inactiveTrackColor = MaterialTheme.colorScheme.outline,
    )
    Column(Modifier.padding(start = ROW_INSET, end = ROW_INSET, top = 12.dp, bottom = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.size(ICON_SIZE),
            )
            Spacer(Modifier.width(ICON_GAP))
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Slider(
            value = sliderValue,
            onValueChange = onSliderValue,
            valueRange = valueRange,
            steps = steps,
            colors = colors,
            // Bare track: the step ticks and the end-stop dot are noise when the
            // value is already spelled out on the line above.
            track = { state ->
                SliderDefaults.Track(
                    sliderState = state,
                    colors = colors,
                    drawStopIndicator = null,
                    drawTick = { _, _ -> },
                )
            },
            modifier = Modifier.padding(start = ICON_SIZE + ICON_GAP),
        )
    }
}

/** Sign out: centered, accent-coloured, no glyph — the shape of a real one. */
@Composable
internal fun DestructiveRow(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 15.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

/** Sliding pill selector, for the handful of settings with two or three states. */
@Composable
private fun SegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.45f)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.outline)
            .padding(2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        options.forEachIndexed { index, label ->
            val chosen = index == selectedIndex
            val pill by animateColorAsState(
                targetValue = if (chosen) {
                    MaterialTheme.colorScheme.primary
                } else {
                    Color.Transparent
                },
                animationSpec = tween(160),
                label = "segmentPill",
            )
            val labelColor by animateColorAsState(
                targetValue = if (chosen) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                animationSpec = tween(160),
                label = "segmentLabel",
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(pill)
                    .then(
                        if (enabled) {
                            Modifier.clickable {
                                if (!chosen) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelect(index)
                                }
                            }
                        } else {
                            Modifier
                        }
                    )
                    .padding(vertical = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = labelColor,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun NowPlayingSkin.localizedLabel(): String = stringResource(
    when (this) {
        NowPlayingSkin.STANDARD -> R.string.now_playing_skin_standard
        NowPlayingSkin.WALKMAN -> R.string.now_playing_skin_walkman
        NowPlayingSkin.RETRO -> R.string.now_playing_skin_retro
        NowPlayingSkin.VINYL -> R.string.now_playing_skin_vinyl
        NowPlayingSkin.POSTER -> R.string.now_playing_skin_poster
        NowPlayingSkin.TAPE_DECK -> R.string.now_playing_skin_tape_deck
        NowPlayingSkin.SPEAKER -> R.string.now_playing_skin_speaker
    },
)

@Composable
private fun nowPlayingSkinSearchEntry(
    selected: NowPlayingSkin,
    label: String,
): SettingsSearchEntry = SettingsSearchEntry(
    title = stringResource(R.string.now_playing_skin),
    subtitle = stringResource(R.string.now_playing_skin_subtitle),
    keywords = listOf(
        "player", "now playing", "skin", "layout", "ReChord", "vinyl", "poster", "tape deck", "speaker",
        "walkman", "retro", "プレイヤー", "再生画面", "スキン", "レイアウト", "ウォークマン", "レトロ",
    ),
    valueLabel = label,
) {
    val next = (NowPlayingSkin.entries.indexOf(selected) + 1) % NowPlayingSkin.entries.size
    AppSettings.setNowPlayingSkin(NowPlayingSkin.entries[next])
}

@Composable
private fun NowPlayingSkinSetting(
    selected: NowPlayingSkin,
    retroBackground: RetroPlayerBackground,
    onOpenRetroBackground: () -> Unit,
) {
    var showPicker by rememberSaveable { mutableStateOf(false) }
    val label = selected.localizedLabel()
    SettingsRow(
        icon = Icons.Rounded.ViewStream,
        title = stringResource(R.string.now_playing_skin),
        subtitle = stringResource(R.string.now_playing_skin_subtitle),
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        onClick = { showPicker = true },
    )
    RowDivider()
    if (selected == NowPlayingSkin.RETRO) {
        val backgroundLabel = stringResource(
            if (retroBackground == RetroPlayerBackground.BLACK) {
                R.string.retro_player_background_black
            } else R.string.retro_player_background_artwork,
        )
        SettingsRow(
            icon = Icons.Rounded.Gradient,
            title = stringResource(R.string.retro_player_background),
            subtitle = backgroundLabel,
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        backgroundLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            onClick = onOpenRetroBackground,
        )
    }
    if (showPicker) {
        NowPlayingSkinPickerDialog(
            selected = selected,
            onSelect = {
                AppSettings.setNowPlayingSkin(it)
                showPicker = false
            },
            onDismiss = { showPicker = false },
        )
    }
}

@Composable
private fun NowPlayingSkinPickerDialog(
    selected: NowPlayingSkin,
    onSelect: (NowPlayingSkin) -> Unit,
    onDismiss: () -> Unit,
) {
    val skinGroups = listOf(
        R.string.now_playing_skin_rechord_group to listOf(
            NowPlayingSkin.STANDARD,
            NowPlayingSkin.VINYL,
            NowPlayingSkin.POSTER,
            NowPlayingSkin.TAPE_DECK,
            NowPlayingSkin.SPEAKER,
        ),
        R.string.now_playing_skin_musicbeat_group to listOf(
            NowPlayingSkin.WALKMAN,
            NowPlayingSkin.RETRO,
        ),
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.now_playing_skin)) },
        text = {
            Column {
                skinGroups.forEach { (heading, skins) ->
                    Text(
                        text = stringResource(heading),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 8.dp, bottom = 3.dp),
                    )
                    skins.forEach { skin ->
                        val label = skin.localizedLabel()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(skin) }
                                .padding(vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = selected == skin, onClick = { onSelect(skin) })
                            Text(label, modifier = Modifier.padding(start = 8.dp))
                        }
                    }
                    if (heading == R.string.now_playing_skin_musicbeat_group) {
                        Text(
                            text = stringResource(R.string.now_playing_skin_shared_standard),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 56.dp, bottom = 4.dp),
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.done)) }
        },
    )
}
