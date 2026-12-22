package com.music.bitchord.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.music.bitchord.R
import com.music.bitchord.data.settings.ArtworkDisplayCrop
import com.music.bitchord.ui.components.ArtworkRevealContentScale
import kotlin.math.roundToInt

/** Edits a viewport in memory. The artwork source is never written to. */
@Composable
fun ArtworkCropEditor(
    image: Any?,
    crop: ArtworkDisplayCrop?,
    onChange: (ArtworkDisplayCrop?) -> Unit,
) {
    val current = crop ?: ArtworkDisplayCrop()
    val latest by rememberUpdatedState(current)
    val change by rememberUpdatedState(onChange)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.artwork_crop_title), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Switch(checked = crop != null, onCheckedChange = { onChange(if (it) current else null) })
    }
    if (crop == null) return
    Text(stringResource(R.string.artwork_crop_hint), style = MaterialTheme.typography.bodySmall)
    Box(
        Modifier.fillMaxWidth().aspectRatio(0.85f).heightIn(max = 260.dp)
            .clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceVariant)
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val current = latest
                    val nextZoom = (current.zoom * zoom).coerceIn(ArtworkDisplayCrop.MIN_ZOOM, ArtworkDisplayCrop.MAX_ZOOM)
                    val margin = (nextZoom - 1f) / 2f
                    change(current.copy(
                        zoom = nextZoom,
                        x = if (margin > 0f) (current.x * (current.zoom - 1f) / 2f + pan.x / size.width / nextZoom) .div(margin).coerceIn(-1f, 1f) else 0f,
                        y = if (margin > 0f) (current.y * (current.zoom - 1f) / 2f + pan.y / size.height / nextZoom) .div(margin).coerceIn(-1f, 1f) else 0f,
                    ))
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        val revealFraction = if (current.zoom < 1f) {
            ((1f - current.zoom) / (1f - ArtworkDisplayCrop.MIN_ZOOM)).coerceIn(0f, 1f)
        } else {
            0f
        }
        AsyncImage(
            model = image,
            contentDescription = null,
            contentScale = if (current.zoom < 1f) {
                ArtworkRevealContentScale(revealFraction)
            } else {
                ContentScale.Crop
            },
            alignment = if (current.zoom < 1f) Alignment.TopCenter else Alignment.Center,
            modifier = Modifier.fillMaxSize().graphicsLayer {
                if (current.zoom >= 1f) {
                    scaleX = current.zoom
                    scaleY = current.zoom
                    translationX = size.width * (current.zoom - 1f) / 2f * current.x
                    translationY = size.height * (current.zoom - 1f) / 2f * current.y
                }
            },
        )
    }
    Text(stringResource(R.string.artwork_crop_zoom, (current.zoom * 100).roundToInt()))
    Slider(
        value = current.zoom,
        onValueChange = {
            onChange(current.copy(
                zoom = it,
                x = if (it <= 1f) 0f else current.x,
                y = if (it <= 1f) 0f else current.y,
            ))
        },
        valueRange = ArtworkDisplayCrop.MIN_ZOOM..ArtworkDisplayCrop.MAX_ZOOM,
    )
    TextButton(onClick = { onChange(ArtworkDisplayCrop()) }) { Text(stringResource(R.string.artwork_crop_reset)) }
}
