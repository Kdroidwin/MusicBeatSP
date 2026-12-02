package com.music.bitchord.feature.library.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.rememberAsyncImagePainter
import androidx.compose.ui.layout.ContentScale

/** Shows a user-selected playlist wordmark in the title position, or the editable playlist title. */
@Composable
fun PlaylistNameOrLogo(
    name: String,
    logoUrl: String?,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.titleMedium,
    color: Color = MaterialTheme.colorScheme.onSurface,
    maxLogoHeight: Dp = 48.dp,
) {
    if (logoUrl.isNullOrBlank()) {
        AutoFitPlaylistName(name, modifier, style, color)
        return
    }

    val painter = rememberAsyncImagePainter(logoUrl)
    val intrinsic = painter.intrinsicSize
    val aspectRatio = if (
        intrinsic.width.isFinite() && intrinsic.height.isFinite() && intrinsic.width > 0f && intrinsic.height > 0f
    ) {
        intrinsic.width / intrinsic.height
    } else {
        3f
    }.coerceIn(0.5f, 12f)

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val imageHeight = (maxWidth / aspectRatio).coerceAtMost(maxLogoHeight).coerceAtLeast(24.dp)
        Image(
            painter = painter,
            contentDescription = name,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxWidth().height(imageHeight),
        )
    }
}

/** A standalone logo image for a playlist detail header. */
@Composable
fun PlaylistLogoImage(
    name: String,
    logoUrl: String,
    modifier: Modifier = Modifier,
    maxLogoHeight: Dp = 76.dp,
) {
    PlaylistNameOrLogo(
        name = name,
        logoUrl = logoUrl,
        modifier = modifier,
        maxLogoHeight = maxLogoHeight,
    )
}
