package com.music.bitchord.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.os.Bundle
import android.view.View
import android.util.LruCache
import android.widget.RemoteViews
import com.music.bitchord.MainActivity
import com.music.bitchord.R
import com.music.bitchord.playback.PlayerDeepLink
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.math.roundToInt

/** Separate thumbnail mini-player with a timeline, based on the compact lock-screen card. */
class MediaWidgetLockMini : AppWidgetProvider() {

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

    override fun onDisabled(context: Context) {
        artworkCache.evictAll()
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
        private const val RENDER_TIMEOUT_MS = 8_000L
        private const val ART_SIZE_DP = 52
        private const val DEFAULT_WIDTH_DP = 250
        private const val DEFAULT_HEIGHT_DP = 116
        private const val MAX_BITMAP_PX = 1_200f
        private const val MAX_ART_CACHE_KB = 512
        private const val REQUEST_OPEN_PLAYER = 82
        private const val NO_ARTWORK = "lock-mini-widget-no-art"
        private const val PROGRESS_MAX = 1_000
        private const val DEFAULT_FOREGROUND = 0xFF26313D.toInt()
        private const val SECONDARY_FOREGROUND = 0xB326313D.toInt()
        private const val CORNER_RADIUS_DP = 22f
        private const val ALPHA_DISABLED = 90

        private data class Artwork(val bitmap: Bitmap?)

        private data class Size(val widthPx: Int, val heightPx: Int)

        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private val artworkCache = object : LruCache<String, Artwork>(MAX_ART_CACHE_KB) {
            override fun sizeOf(key: String, value: Artwork): Int =
                (value.bitmap?.byteCount?.div(1024) ?: 1).coerceAtLeast(1)
        }

        /** Refreshes track metadata and button state without touching other widgets. */
        fun refresh(context: Context) {
            val app = context.applicationContext
            scope.launch {
                val manager = runCatching { AppWidgetManager.getInstance(app) }.getOrNull() ?: return@launch
                val ids = runCatching {
                    manager.getAppWidgetIds(ComponentName(app, MediaWidgetLockMini::class.java))
                }.getOrNull() ?: return@launch
                if (ids.isNotEmpty()) withTimeoutOrNull(RENDER_TIMEOUT_MS) { render(app, ids) }
            }
        }

        /** Updates only the time labels and progress bar on the playback sampler's five-second tick. */
        fun refreshProgress(context: Context, positionMs: Long, durationMs: Long) {
            val app = context.applicationContext
            scope.launch {
                val manager = runCatching { AppWidgetManager.getInstance(app) }.getOrNull() ?: return@launch
                val ids = runCatching {
                    manager.getAppWidgetIds(ComponentName(app, MediaWidgetLockMini::class.java))
                }.getOrNull() ?: return@launch
                if (ids.isEmpty()) return@launch
                val duration = durationMs.coerceAtLeast(0L)
                val position = if (duration > 0L) positionMs.coerceIn(0L, duration) else positionMs.coerceAtLeast(0L)
                val views = RemoteViews(app.packageName, R.layout.widget_media_lock_mini).apply {
                    setProgressBar(R.id.widget_lock_mini_progress, PROGRESS_MAX, progress(position, duration), false)
                    setTextViewText(R.id.widget_lock_mini_elapsed, formatTime(position))
                    setTextViewText(R.id.widget_lock_mini_remaining, "-${formatTime((duration - position).coerceAtLeast(0L))}")
                    WidgetFont.applyTextColor(
                        app,
                        this,
                        R.id.widget_lock_mini_elapsed,
                        R.id.widget_lock_mini_remaining,
                    )
                }
                runCatching { manager.partiallyUpdateAppWidget(ids, views) }
            }
        }

        private suspend fun render(context: Context, ids: IntArray) {
            val manager = runCatching { AppWidgetManager.getInstance(context) }.getOrNull() ?: return
            val snapshot = MediaWidgetSnapshot.load(context)
            val key = snapshot.artworkUrl?.takeIf(String::isNotBlank) ?: NO_ARTWORK
            val artwork = artworkCache.get(key) ?: loadArtwork(context, snapshot.artworkUrl).also {
                // Retry a missing/remote cover on a later refresh instead of pinning a fallback.
                if (it.bitmap != null || key == NO_ARTWORK) artworkCache.put(key, it)
            }
            ids.forEach { id ->
                val size = measure(context, manager, id)
                val views = RemoteViews(context.packageName, R.layout.widget_media_lock_mini)
                views.setImageViewBitmap(
                    R.id.widget_lock_mini_surface,
                    frostedSurface(context, size.widthPx, size.heightPx, artwork.bitmap),
                )
                artwork.bitmap?.let { views.setImageViewBitmap(R.id.widget_lock_mini_art, it) }
                views.setTextViewText(
                    R.id.widget_lock_mini_title,
                    WidgetFont.apply(
                        context,
                        if (snapshot.hasTrack) snapshot.title else context.getString(R.string.widget_nothing_played),
                    ),
                )
                views.setTextViewText(R.id.widget_lock_mini_artist, WidgetFont.apply(context, snapshot.artist))
                views.setTextColor(R.id.widget_lock_mini_title, DEFAULT_FOREGROUND)
                views.setTextColor(R.id.widget_lock_mini_artist, SECONDARY_FOREGROUND)
                views.setTextViewText(R.id.widget_lock_mini_elapsed, formatTime(snapshot.positionMs))
                views.setTextViewText(
                    R.id.widget_lock_mini_remaining,
                    "-${formatTime((snapshot.durationMs - snapshot.positionMs).coerceAtLeast(0L))}",
                )
                views.setProgressBar(
                    R.id.widget_lock_mini_progress,
                    PROGRESS_MAX,
                    progress(snapshot.positionMs, snapshot.durationMs),
                    false,
                )
                views.setTextColor(R.id.widget_lock_mini_elapsed, DEFAULT_FOREGROUND)
                views.setTextColor(R.id.widget_lock_mini_remaining, DEFAULT_FOREGROUND)
                WidgetFont.applyTextColor(
                    context,
                    views,
                    R.id.widget_lock_mini_title,
                    R.id.widget_lock_mini_artist,
                    R.id.widget_lock_mini_elapsed,
                    R.id.widget_lock_mini_remaining,
                )
                views.setImageViewResource(
                    R.id.widget_lock_mini_toggle,
                    if (snapshot.isPlaying) R.drawable.widget_lock_pause else R.drawable.widget_lock_play,
                )
                views.setViewVisibility(
                    R.id.widget_lock_mini_equalizer,
                    if (snapshot.isPlaying) View.VISIBLE else View.GONE,
                )
                views.setInt(
                    R.id.widget_lock_mini_previous,
                    "setImageAlpha",
                    if (snapshot.hasPrevious) 255 else ALPHA_DISABLED,
                )
                views.setInt(
                    R.id.widget_lock_mini_next,
                    "setImageAlpha",
                    if (snapshot.hasNext) 255 else ALPHA_DISABLED,
                )
                views.setContentDescription(
                    R.id.widget_lock_mini_toggle,
                    context.getString(if (snapshot.isPlaying) R.string.widget_pause else R.string.widget_play),
                )

                val openPlayer = openPlayer(context)
                views.setOnClickPendingIntent(R.id.widget_lock_mini_root, openPlayer)
                if (snapshot.hasTrack) {
                    views.setOnClickPendingIntent(
                        R.id.widget_lock_mini_previous,
                        MediaWidgetActions.pendingIntent(context, MediaWidgetActions.ACTION_PREVIOUS),
                    )
                    views.setOnClickPendingIntent(
                        R.id.widget_lock_mini_toggle,
                        MediaWidgetActions.pendingIntent(context, MediaWidgetActions.ACTION_TOGGLE),
                    )
                    views.setOnClickPendingIntent(
                        R.id.widget_lock_mini_next,
                        MediaWidgetActions.pendingIntent(context, MediaWidgetActions.ACTION_NEXT),
                    )
                } else {
                    TRANSPORT.forEach { button ->
                        views.setInt(button, "setImageAlpha", ALPHA_DISABLED)
                        views.setOnClickPendingIntent(button, openPlayer)
                    }
                }
                WidgetOpacity.applyBackground(views, R.id.widget_lock_mini_surface)
                WidgetOpacity.apply(views, R.id.widget_lock_mini_root)
                runCatching { manager.updateAppWidget(id, views) }
            }
        }

        private suspend fun loadArtwork(context: Context, url: String?): Artwork {
            val px = (ART_SIZE_DP * context.resources.displayMetrics.density).roundToInt().coerceAtLeast(1)
            val bitmap = url?.let {
                runCatching { MediaWidgetArt.loadSquareCover(context, it, px) }.getOrNull()
            }
            return Artwork(bitmap)
        }

        /** Soft, translucent album-art material like the lock-screen player card. */
        private fun frostedSurface(context: Context, width: Int, height: Int, artwork: Bitmap?): Bitmap {
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val density = context.resources.displayMetrics.density
            val radius = CORNER_RADIUS_DP * density
            val bounds = RectF(0f, 0f, width.toFloat(), height.toFloat())
            val clip = Path().apply { addRoundRect(bounds, radius, radius, Path.Direction.CW) }
            canvas.save()
            canvas.clipPath(clip)

            if (artwork != null && !artwork.isRecycled) {
                // Downscaling then smoothly enlarging produces a soft album-art
                // wash without needing unsupported real-time widget blur APIs.
                val sampleWidth = (width / 32).coerceAtLeast(10)
                val sampleHeight = (height / 24).coerceAtLeast(8)
                val softened = Bitmap.createScaledBitmap(artwork, sampleWidth, sampleHeight, true)
                canvas.drawBitmap(
                    softened,
                    null,
                    bounds,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        isFilterBitmap = true
                        isDither = true
                    },
                )
                if (softened !== artwork) softened.recycle()
            } else {
                canvas.drawRect(
                    bounds,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = LinearGradient(
                            0f,
                            0f,
                            width.toFloat(),
                            height.toFloat(),
                            0xFFE7EEF4.toInt(),
                            0xFFD3DFE9.toInt(),
                            Shader.TileMode.CLAMP,
                        )
                    },
                )
            }

            canvas.drawRect(
                bounds,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        0f,
                        0f,
                        0f,
                        height.toFloat(),
                        0xBDF6F9FC.toInt(),
                        0xC9E6EDF4.toInt(),
                        Shader.TileMode.CLAMP,
                    )
                },
            )
            canvas.restore()
            return bitmap
        }

        private fun measure(context: Context, manager: AppWidgetManager, id: Int): Size {
            val options = runCatching { manager.getAppWidgetOptions(id) }.getOrNull()
            val widthDp = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
                ?.takeIf { it > 0 } ?: DEFAULT_WIDTH_DP
            val heightDp = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)
                ?.takeIf { it > 0 } ?: DEFAULT_HEIGHT_DP
            val density = context.resources.displayMetrics.density
            val width = widthDp * density
            val height = heightDp * density
            val scale = (MAX_BITMAP_PX / maxOf(width, height)).coerceAtMost(1f)
            return Size((width * scale).roundToInt().coerceAtLeast(1), (height * scale).roundToInt().coerceAtLeast(1))
        }

        private fun progress(positionMs: Long, durationMs: Long): Int =
            if (durationMs <= 0L) 0 else ((positionMs.coerceIn(0L, durationMs) * PROGRESS_MAX) / durationMs).toInt()

        private fun formatTime(timeMs: Long): String {
            val seconds = timeMs.coerceAtLeast(0L) / 1_000L
            return String.format(Locale.getDefault(), "%d:%02d", seconds / 60L, seconds % 60L)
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

        private val TRANSPORT = intArrayOf(
            R.id.widget_lock_mini_previous,
            R.id.widget_lock_mini_toggle,
            R.id.widget_lock_mini_next,
        )
    }
}
