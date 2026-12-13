package com.music.bitchord.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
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
import kotlin.math.roundToInt

/** Independent, square album-art tile inspired by the artwork view in iOS playback. */
class MediaWidgetArtwork : AppWidgetProvider() {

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
        private const val DEFAULT_SIZE_DP = 110
        private const val MAX_IMAGE_SIZE_PX = 900
        private const val MAX_CACHE_KB = 8 * 1024
        private const val REQUEST_OPEN_PLAYER = 420
        private const val NO_ARTWORK = "ios-artwork-widget-empty"
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private val artworkCache = object : LruCache<String, android.graphics.Bitmap>(MAX_CACHE_KB) {
            override fun sizeOf(key: String, value: android.graphics.Bitmap): Int =
                (value.byteCount / 1024).coerceAtLeast(1)
        }

        /** Refresh only instances of this provider; all existing widget providers stay independent. */
        fun refresh(context: Context) {
            val app = context.applicationContext
            scope.launch {
                val manager = runCatching { AppWidgetManager.getInstance(app) }.getOrNull() ?: return@launch
                val ids = runCatching {
                    manager.getAppWidgetIds(ComponentName(app, MediaWidgetArtwork::class.java))
                }.getOrNull() ?: return@launch
                if (ids.isNotEmpty()) withTimeoutOrNull(RENDER_TIMEOUT_MS) { render(app, ids) }
            }
        }

        private suspend fun render(context: Context, ids: IntArray) {
            val manager = runCatching { AppWidgetManager.getInstance(context) }.getOrNull() ?: return
            val snapshot = MediaWidgetSnapshot.load(context)
            val artworkKey = snapshot.artworkUrl?.takeIf(String::isNotBlank) ?: NO_ARTWORK

            ids.forEach { id ->
                val options = runCatching { manager.getAppWidgetOptions(id) }.getOrNull()
                val widthDp = maxOf(
                    options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH) ?: 0,
                    options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH) ?: 0,
                ).takeIf { it > 0 } ?: DEFAULT_SIZE_DP
                val heightDp = maxOf(
                    options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT) ?: 0,
                    options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT) ?: 0,
                ).takeIf { it > 0 } ?: DEFAULT_SIZE_DP
                val density = context.resources.displayMetrics.density
                val requestedPx = (maxOf(widthDp, heightDp) * density)
                    .roundToInt()
                    .coerceIn(1, MAX_IMAGE_SIZE_PX)
                val artwork = if (artworkKey == NO_ARTWORK) {
                    null
                } else {
                    artworkCache.get("$artworkKey@$requestedPx")
                        ?: runCatching {
                            MediaWidgetArt.loadSquareCover(context, snapshot.artworkUrl, requestedPx)
                        }.getOrNull()?.also { bitmap ->
                            artworkCache.put("$artworkKey@$requestedPx", bitmap)
                        }
                }

                val views = RemoteViews(context.packageName, R.layout.widget_media_ios_artwork)
                if (artwork != null) {
                    views.setImageViewBitmap(R.id.widget_ios_artwork_image, artwork)
                } else {
                    views.setImageViewResource(
                        R.id.widget_ios_artwork_image,
                        R.drawable.widget_ios_art_cover_placeholder,
                    )
                }
                views.setOnClickPendingIntent(R.id.widget_ios_artwork_root, openPlayer(context))
                WidgetOpacity.apply(views, R.id.widget_ios_artwork_root)
                runCatching { manager.updateAppWidget(id, views) }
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
    }
}
