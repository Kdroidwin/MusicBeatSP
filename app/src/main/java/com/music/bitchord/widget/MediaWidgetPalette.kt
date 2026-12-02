package com.music.bitchord.widget

import android.graphics.Bitmap
import android.graphics.Color
import androidx.core.graphics.ColorUtils
import androidx.palette.graphics.Palette

/** The shared colour calculation for the Now Playing 4×1 widget. */
internal object MediaWidgetPalette {
    const val DEFAULT_SURFACE = 0xFF303442.toInt()
    const val DEFAULT_ACCENT = 0xFF8B91A4.toInt()
    const val DEFAULT_FOREGROUND = Color.WHITE

    data class Colors(
        val surface: Int,
        val foreground: Int,
        val accent: Int,
    )

    fun from(bitmap: Bitmap): Colors {
        val palette = Palette.from(bitmap).maximumColorCount(20).generate()
        val sample = (palette.darkMutedSwatch ?: palette.mutedSwatch ?: palette.dominantSwatch)
            ?.rgb ?: DEFAULT_SURFACE
        val vibrant = (palette.lightVibrantSwatch ?: palette.vibrantSwatch ?: palette.dominantSwatch)
            ?.rgb ?: DEFAULT_ACCENT
        val surface = ColorUtils.blendARGB(sample, Color.BLACK, 0.34f)
        return Colors(
            surface = surface,
            foreground = if (ColorUtils.calculateContrast(Color.WHITE, surface) >= 4.5) {
                Color.WHITE
            } else {
                Color.BLACK
            },
            accent = ColorUtils.blendARGB(vibrant, surface, 0.38f),
        )
    }
}
