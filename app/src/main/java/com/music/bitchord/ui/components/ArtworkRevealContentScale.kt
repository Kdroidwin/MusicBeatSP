package com.music.bitchord.ui.components

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.ScaleFactor

/** Interpolates an edge-to-edge crop into a complete, uncropped artwork view. */
internal data class ArtworkRevealContentScale(
    val revealFraction: Float,
    val baseZoom: Float = 1f,
) : ContentScale {
    override fun computeScaleFactor(srcSize: Size, dstSize: Size): ScaleFactor {
        val reveal = revealFraction.coerceIn(0f, 1f)
        val crop = ContentScale.Crop.computeScaleFactor(srcSize, dstSize)
        val fit = ContentScale.Fit.computeScaleFactor(srcSize, dstSize)
        return ScaleFactor(
            scaleX = crop.scaleX * baseZoom + (fit.scaleX - crop.scaleX * baseZoom) * reveal,
            scaleY = crop.scaleY * baseZoom + (fit.scaleY - crop.scaleY * baseZoom) * reveal,
        )
    }
}
