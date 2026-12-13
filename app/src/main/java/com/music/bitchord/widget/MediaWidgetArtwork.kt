package com.music.bitchord.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.widget.RemoteViews
import com.music.bitchord.MainActivity
import com.music.bitchord.R
import com.music.bitchord.playback.PlayerDeepLink
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

/** Separate, art-only square widget inspired by the large lock-screen cover. */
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

    override fun onDeleted(context: Context, ids: IntArray) {
        ids.forEach(lastArtwork::remove)
    }

    override fun onDisabled(context: Context) {
        lastArtwork.clear()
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
        private const val ART_SIZE_DP = 180
        private const val MAX_ART_SIZE_PX = 1_000
        private const val REQUEST_OPEN_PLAYER = 81
        private const val NO_ARTWORK = "artwork-only-widget-no-art"

        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private val lastArtwork = ConcurrentHashMap<Int, Pair<String, Bitmap>>()

        /** Refreshes only this new provider; all existing providers keep their own renderers. */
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
            val key = snapshot.artworkUrl?.takeIf(String::isNotBlank) ?: NO_ARTWORK
            val density = context.resources.displayMetrics.density
            val sizePx = (ART_SIZE_DP * density).roundToInt().coerceIn(1, MAX_ART_SIZE_PX)
            for (id in ids) {
                val previous = lastArtwork[id]
                val cached = previous?.takeIf { it.first == key }?.second
                val views = RemoteViews(context.packageName, R.layout.widget_media_artwork)
                views.setOnClickPendingIntent(R.id.widget_artwork_root, openPlayer(context))
                (cached ?: previous?.second?.takeIf { !snapshot.artworkUrl.isNullOrBlank() })?.let {
                    views.setImageViewBitmap(R.id.widget_artwork_image, it)
                }
                WidgetOpacity.apply(views, R.id.widget_artwork_root)
                runCatching { manager.updateAppWidget(id, views) }

                val art = cached ?: runCatching {
                    MediaWidgetArt.loadSquareCover(context, snapshot.artworkUrl, sizePx)
                }.getOrNull()
                if (art != null) {
                    lastArtwork[id] = key to art
                    views.setImageViewBitmap(R.id.widget_artwork_image, art)
                    runCatching { manager.updateAppWidget(id, views) }
                } else if (snapshot.artworkUrl.isNullOrBlank()) {
                    lastArtwork.remove(id)
                    views.setImageViewResource(R.id.widget_artwork_image, R.drawable.widget_lock_art_preview)
                    runCatching { manager.updateAppWidget(id, views) }
                }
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
