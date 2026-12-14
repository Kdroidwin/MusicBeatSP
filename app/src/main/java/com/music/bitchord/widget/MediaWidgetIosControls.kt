package com.music.bitchord.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.os.Bundle
import android.util.LruCache
import android.widget.RemoteViews
import androidx.core.graphics.ColorUtils
import androidx.palette.graphics.Palette
import com.music.bitchord.MainActivity
import com.music.bitchord.R
import com.music.bitchord.playback.PlayerDeepLink
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.roundToInt

/** A separate compact player card; it does not replace or alter MediaWidgetMini. */
class MediaWidgetIosControls : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        renderAsync(context, ids)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        manager: AppWidgetManager,
        id: Int,
        newOptions: Bundle?,
    ) {
        renderAsync(context, intArrayOf(id))
    }

    private fun renderAsync(context: Context, ids: IntArray) {
        val pending = goAsync()
        val app = context.applicationContext
        scope.launch {
            try {
                withTimeoutOrNull(RENDER_TIMEOUT_MS) { render(app, ids) }
            } finally {
                runCatching { pending.finish() }
            }
        }
    }

    companion object {
        private const val RENDER_TIMEOUT_MS = 7_500L
        private const val DEFAULT_WIDTH_DP = 250
        private const val DEFAULT_HEIGHT_DP = 150
        private const val MAX_SURFACE_PX = 1_000
        private const val MAX_ART_CACHE_KB = 1_024
        private const val REQUEST_OPEN_PLAYER = 421
        private const val ALPHA_ENABLED = 255
        private const val ALPHA_DISABLED = 96
        private const val NO_ARTWORK = "ios-mini-widget-empty"
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private val progressRefreshQueued = AtomicBoolean(false)

        private data class CardColors(
            val top: Int,
            val bottom: Int,
            val accent: Int,
            val foreground: Int,
        )

        private data class CachedArt(val bitmap: Bitmap?, val colors: CardColors)

        private val defaultColors = CardColors(
            top = Color.rgb(239, 243, 249),
            bottom = Color.rgb(221, 231, 242),
            accent = Color.rgb(95, 153, 214),
            foreground = Color.rgb(31, 38, 48),
        )

        private val artCache = object : LruCache<String, CachedArt>(MAX_ART_CACHE_KB) {
            override fun sizeOf(key: String, value: CachedArt): Int =
                (value.bitmap?.byteCount?.div(1024) ?: 1).coerceAtLeast(1)
        }

        /** Refresh only instances of this new provider. */
        fun refresh(context: Context) {
            val app = context.applicationContext
            scope.launch {
                val manager = runCatching { AppWidgetManager.getInstance(app) }.getOrNull() ?: return@launch
                val ids = runCatching {
                    manager.getAppWidgetIds(ComponentName(app, MediaWidgetIosControls::class.java))
                }.getOrNull() ?: return@launch
                if (ids.isNotEmpty()) withTimeoutOrNull(RENDER_TIMEOUT_MS) { render(app, ids) }
            }
        }

        /** Small, partial RemoteViews update: no artwork fetch or panel redraw on progress ticks. */
        fun refreshProgress(context: Context, positionMs: Long, durationMs: Long) {
            if (!progressRefreshQueued.compareAndSet(false, true)) return
            val app = context.applicationContext
            scope.launch {
                try {
                    val manager = runCatching { AppWidgetManager.getInstance(app) }.getOrNull() ?: return@launch
                    val ids = runCatching {
                        manager.getAppWidgetIds(ComponentName(app, MediaWidgetIosControls::class.java))
                    }.getOrNull() ?: return@launch
                    if (ids.isEmpty()) return@launch
                    val update = RemoteViews(app.packageName, R.layout.widget_media_ios_controls)
                    applyProgress(update, positionMs, durationMs)
                    runCatching { manager.partiallyUpdateAppWidget(ids, update) }
                } finally {
                    progressRefreshQueued.set(false)
                }
            }
        }

        private suspend fun render(context: Context, ids: IntArray) {
            val manager = runCatching { AppWidgetManager.getInstance(context) }.getOrNull() ?: return
            val snapshot = MediaWidgetSnapshot.load(context)
            val key = snapshot.artworkUrl?.takeIf(String::isNotBlank) ?: NO_ARTWORK
            val cached = artCache.get(key) ?: loadArt(context, snapshot.artworkUrl).also { loaded ->
                // Do not pin a transient image failure in the cache.
                if (loaded.bitmap != null || key == NO_ARTWORK) artCache.put(key, loaded)
            }

            ids.forEach { id ->
                val size = measure(context, manager, id)
                val views = RemoteViews(context.packageName, R.layout.widget_media_ios_controls)
                views.setImageViewBitmap(
                    R.id.widget_ios_controls_surface,
                    surfaceBitmap(size.widthPx, size.heightPx, cached.colors, context.resources.displayMetrics.density),
                )
                if (cached.bitmap != null) {
                    views.setImageViewBitmap(R.id.widget_ios_controls_art, cached.bitmap)
                } else {
                    views.setImageViewResource(
                        R.id.widget_ios_controls_art,
                        R.drawable.widget_ios_art_cover_placeholder,
                    )
                }

                val title = if (snapshot.hasTrack) snapshot.title else context.getString(R.string.widget_nothing_played)
                views.setTextViewText(R.id.widget_ios_controls_title, WidgetFont.apply(context, title))
                views.setTextViewText(R.id.widget_ios_controls_artist, WidgetFont.apply(context, snapshot.artist))
                views.setTextColor(R.id.widget_ios_controls_title, cached.colors.foreground)
                views.setTextColor(
                    R.id.widget_ios_controls_artist,
                    ColorUtils.setAlphaComponent(cached.colors.foreground, 190),
                )
                views.setTextColor(R.id.widget_ios_controls_elapsed, cached.colors.foreground)
                views.setTextColor(R.id.widget_ios_controls_remaining, cached.colors.foreground)
                WidgetFont.applyTextColor(
                    context,
                    views,
                    R.id.widget_ios_controls_title,
                    R.id.widget_ios_controls_artist,
                    R.id.widget_ios_controls_elapsed,
                    R.id.widget_ios_controls_remaining,
                )

                views.setImageViewResource(
                    R.id.widget_ios_controls_toggle,
                    if (snapshot.isPlaying) R.drawable.widget_ios_controls_pause else R.drawable.widget_ios_controls_play,
                )
                views.setImageAlpha(
                    R.id.widget_ios_controls_previous,
                    if (snapshot.hasPrevious) ALPHA_ENABLED else ALPHA_DISABLED,
                )
                views.setImageAlpha(
                    R.id.widget_ios_controls_next,
                    if (snapshot.hasNext) ALPHA_ENABLED else ALPHA_DISABLED,
                )
                views.setImageAlpha(
                    R.id.widget_ios_controls_waveform,
                    if (snapshot.isPlaying) ALPHA_ENABLED else ALPHA_DISABLED,
                )
                views.setContentDescription(
                    R.id.widget_ios_controls_toggle,
                    context.getString(if (snapshot.isPlaying) R.string.widget_pause else R.string.widget_play),
                )
                views.setContentDescription(R.id.widget_ios_controls_previous, context.getString(R.string.widget_previous))
                views.setContentDescription(R.id.widget_ios_controls_next, context.getString(R.string.widget_next))
                applyProgress(views, snapshot.positionMs, snapshot.durationMs)

                val openPlayer = openPlayer(context)
                views.setOnClickPendingIntent(R.id.widget_ios_controls_root, openPlayer)
                if (snapshot.hasTrack) {
                    views.setOnClickPendingIntent(
                        R.id.widget_ios_controls_previous,
                        MediaWidgetActions.pendingIntent(context, MediaWidgetActions.ACTION_PREVIOUS),
                    )
                    views.setOnClickPendingIntent(
                        R.id.widget_ios_controls_toggle,
                        MediaWidgetActions.pendingIntent(context, MediaWidgetActions.ACTION_TOGGLE),
                    )
                    views.setOnClickPendingIntent(
                        R.id.widget_ios_controls_next,
                        MediaWidgetActions.pendingIntent(context, MediaWidgetActions.ACTION_NEXT),
                    )
                } else {
                    TRANSPORT.forEach { button ->
                        views.setImageAlpha(button, ALPHA_DISABLED)
                        views.setOnClickPendingIntent(button, openPlayer)
                    }
                }
                views.setOnClickPendingIntent(R.id.widget_ios_controls_output, openOutputPicker(context))

                WidgetOpacity.applyBackground(views, R.id.widget_ios_controls_surface)
                WidgetOpacity.apply(views, R.id.widget_ios_controls_root)
                runCatching { manager.updateAppWidget(id, views) }
            }
        }

        private suspend fun loadArt(context: Context, url: String?): CachedArt {
            val sizePx = (52 * context.resources.displayMetrics.density).roundToInt().coerceAtLeast(1)
            val bitmap = url?.let {
                runCatching { MediaWidgetArt.loadSquareCover(context, it, sizePx) }.getOrNull()
            }
            val colors = bitmap?.let(::colorsFrom) ?: defaultColors
            return CachedArt(bitmap, colors)
        }

        private fun colorsFrom(bitmap: Bitmap): CardColors {
            val palette = runCatching { Palette.from(bitmap).maximumColorCount(16).generate() }.getOrNull()
            val base = (palette?.mutedSwatch ?: palette?.dominantSwatch)?.rgb ?: defaultColors.bottom
            val vivid = (palette?.lightVibrantSwatch ?: palette?.vibrantSwatch)?.rgb ?: defaultColors.accent
            val paleBase = ColorUtils.blendARGB(base, Color.WHITE, 0.84f)
            val paleAccent = ColorUtils.blendARGB(vivid, Color.WHITE, 0.88f)
            return CardColors(
                top = ColorUtils.blendARGB(Color.WHITE, paleAccent, 0.34f),
                bottom = ColorUtils.blendARGB(paleBase, paleAccent, 0.42f),
                accent = ColorUtils.blendARGB(vivid, Color.WHITE, 0.42f),
                // The panel is deliberately kept bright, so a stable charcoal
                // foreground preserves the contrast of the iOS-style surface.
                foreground = Color.rgb(31, 38, 48),
            )
        }

        private fun surfaceBitmap(width: Int, height: Int, colors: CardColors, density: Float): Bitmap {
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val radius = 22f * density
            val bounds = RectF(0f, 0f, width.toFloat(), height.toFloat())
            val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f,
                    0f,
                    width.toFloat(),
                    height.toFloat(),
                    ColorUtils.setAlphaComponent(colors.top, 194),
                    ColorUtils.setAlphaComponent(colors.bottom, 194),
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawRoundRect(bounds, radius, radius, fill)
            val gloss = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f,
                    0f,
                    0f,
                    height * 0.68f,
                    intArrayOf(0x24FFFFFF, 0x08FFFFFF, 0x00FFFFFF),
                    null,
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawRoundRect(bounds, radius, radius, gloss)
            val stroke = (density * 0.65f).coerceAtLeast(1f)
            canvas.drawRoundRect(
                RectF(stroke / 2f, stroke / 2f, width - stroke / 2f, height - stroke / 2f),
                radius,
                radius,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = ColorUtils.setAlphaComponent(colors.accent, 48)
                    style = Paint.Style.STROKE
                    strokeWidth = stroke
                },
            )
            return bitmap
        }

        private fun measure(context: Context, manager: AppWidgetManager, id: Int): Size {
            val options = runCatching { manager.getAppWidgetOptions(id) }.getOrNull()
            val widthDp = maxOf(
                options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH) ?: 0,
                options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH) ?: 0,
            ).takeIf { it > 0 } ?: DEFAULT_WIDTH_DP
            val heightDp = maxOf(
                options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT) ?: 0,
                options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT) ?: 0,
            ).takeIf { it > 0 } ?: DEFAULT_HEIGHT_DP
            val density = context.resources.displayMetrics.density
            val rawWidth = widthDp * density
            val rawHeight = heightDp * density
            val scale = (MAX_SURFACE_PX / maxOf(rawWidth, rawHeight)).coerceAtMost(1f)
            return Size(
                widthPx = (rawWidth * scale).roundToInt().coerceAtLeast(1),
                heightPx = (rawHeight * scale).roundToInt().coerceAtLeast(1),
            )
        }

        private fun applyProgress(views: RemoteViews, positionMs: Long, durationMs: Long) {
            val duration = durationMs.coerceAtLeast(0L)
            val position = if (duration > 0L) positionMs.coerceIn(0L, duration) else 0L
            val progress = if (duration > 0L) {
                (position.toDouble() * PROGRESS_MAX / duration).roundToInt().coerceIn(0, PROGRESS_MAX)
            } else {
                0
            }
            views.setProgressBar(R.id.widget_ios_controls_progress, PROGRESS_MAX, progress, false)
            views.setTextViewText(R.id.widget_ios_controls_elapsed, formatTime(position))
            views.setTextViewText(
                R.id.widget_ios_controls_remaining,
                if (duration > 0L) "−${formatTime(duration - position)}" else "0:00",
            )
        }

        private fun formatTime(positionMs: Long): String {
            val seconds = positionMs.coerceAtLeast(0L) / 1_000L
            val hours = seconds / 3_600L
            val minutes = (seconds % 3_600L) / 60L
            val remainder = seconds % 60L
            return if (hours > 0L) {
                String.format(Locale.getDefault(), "%d:%02d:%02d", hours, minutes, remainder)
            } else {
                String.format(Locale.getDefault(), "%d:%02d", minutes, remainder)
            }
        }

        private fun openPlayer(context: Context): PendingIntent {
            val intent = Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(PlayerDeepLink.EXTRA_OPEN_PLAYER, true)
            return PendingIntent.getActivity(
                context,
                REQUEST_OPEN_PLAYER,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        private fun openOutputPicker(context: Context): PendingIntent {
            val intent = Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(PlayerDeepLink.EXTRA_OPEN_PLAYER, true)
                .putExtra(PlayerDeepLink.EXTRA_OPEN_OUTPUT_DEVICES, true)
            return PendingIntent.getActivity(
                context,
                REQUEST_OPEN_OUTPUT_DEVICES,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        private fun RemoteViews.setImageAlpha(viewId: Int, alpha: Int) {
            setInt(viewId, "setImageAlpha", alpha)
        }

        private val TRANSPORT = intArrayOf(
            R.id.widget_ios_controls_previous,
            R.id.widget_ios_controls_toggle,
            R.id.widget_ios_controls_next,
        )
        private const val PROGRESS_MAX = 1_000
        private const val REQUEST_OPEN_OUTPUT_DEVICES = 422

        private data class Size(val widthPx: Int, val heightPx: Int)
    }
}
