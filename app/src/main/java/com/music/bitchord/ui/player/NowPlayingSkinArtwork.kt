package com.music.bitchord.ui.player

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.music.bitchord.data.settings.NowPlayingSkin
import kotlin.math.min

/** Artwork-stage hardware for the ReChord-inspired player skins. */
@Composable
internal fun NowPlayingSkinArtwork(skin: NowPlayingSkin, isPlaying: Boolean, modifier: Modifier = Modifier) {
    val movement by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0f,
        animationSpec = tween(420),
        label = "nowPlayingSkinMovement",
    )
    Canvas(modifier) {
        val shortSide = min(size.width, size.height)
        val center = Offset(size.width / 2f, size.height / 2f)
        val stroke = 1.dp.toPx()
        when (skin) {
            NowPlayingSkin.VINYL -> {
                val radius = shortSide * 0.48f
                drawCircle(Color(0xFF111216), radius, center)
                drawCircle(Color(0xFF24262B), radius * 0.96f, center, style = Stroke(stroke * 1.4f))
                for (groove in 1..13) {
                    val grooveRadius = radius * (0.38f + groove * 0.041f)
                    drawCircle(
                        color = Color.White.copy(alpha = if (groove % 3 == 0) 0.105f else 0.055f),
                        radius = grooveRadius,
                        center = center,
                        style = Stroke(stroke),
                    )
                }
                drawCircle(Color(0xFFB7A28D), radius * 0.265f, center)
                drawCircle(Color(0xFF28252A), radius * 0.045f, center)
                // The moving highlight gives the disc a slow turn while music is playing.
                val angle = movement * 0.72f
                val markStart = center + Offset(kotlin.math.cos(angle), kotlin.math.sin(angle)) * radius * 0.76f
                val markEnd = center + Offset(kotlin.math.cos(angle), kotlin.math.sin(angle)) * radius * 0.9f
                drawLine(Color.White.copy(alpha = 0.22f), markStart, markEnd, strokeWidth = stroke * 1.5f)
            }

            NowPlayingSkin.POSTER -> {
                val posterWidth = size.width * 0.77f
                val posterHeight = size.height * 0.94f
                val topLeft = Offset((size.width - posterWidth) / 2f, (size.height - posterHeight) / 2f)
                drawRoundRect(
                    color = Color(0xFF15161A),
                    topLeft = topLeft,
                    size = Size(posterWidth, posterHeight),
                    cornerRadius = CornerRadius(12.dp.toPx()),
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.34f),
                    topLeft = topLeft,
                    size = Size(posterWidth, posterHeight),
                    cornerRadius = CornerRadius(12.dp.toPx()),
                    style = Stroke(stroke),
                )
                val inset = posterWidth * 0.055f
                drawRoundRect(
                    color = Color.Black.copy(alpha = 0.22f),
                    topLeft = topLeft + Offset(inset, posterHeight * 0.73f),
                    size = Size(posterWidth - inset * 2f, posterHeight * 0.19f),
                    cornerRadius = CornerRadius(5.dp.toPx()),
                )
            }

            NowPlayingSkin.TAPE_DECK -> {
                val left = size.width * 0.06f
                val top = size.height * 0.12f
                val deckWidth = size.width * 0.88f
                val deckHeight = size.height * 0.76f
                drawRoundRect(
                    color = Color(0xFF1C2026),
                    topLeft = Offset(left, top),
                    size = Size(deckWidth, deckHeight),
                    cornerRadius = CornerRadius(14.dp.toPx()),
                )
                drawRoundRect(
                    color = Color(0xFF777D84).copy(alpha = 0.62f),
                    topLeft = Offset(left, top),
                    size = Size(deckWidth, deckHeight),
                    cornerRadius = CornerRadius(14.dp.toPx()),
                    style = Stroke(stroke * 1.4f),
                )
                val reelY = top + deckHeight * 0.34f
                val reelRadius = min(deckWidth * 0.17f, deckHeight * 0.23f)
                listOf(left + deckWidth * 0.25f, left + deckWidth * 0.75f).forEach { x ->
                    drawCircle(Color(0xFF090A0D), reelRadius, Offset(x, reelY))
                    drawCircle(Color(0xFF9EA4AA).copy(alpha = 0.76f), reelRadius * 0.73f, Offset(x, reelY), style = Stroke(stroke * 1.7f))
                    drawCircle(Color(0xFF30353A), reelRadius * 0.16f, Offset(x, reelY))
                }
                drawRoundRect(
                    color = Color(0xFF0C0E11),
                    topLeft = Offset(left + deckWidth * 0.12f, top + deckHeight * 0.64f),
                    size = Size(deckWidth * 0.76f, deckHeight * 0.18f),
                    cornerRadius = CornerRadius(4.dp.toPx()),
                )
            }

            NowPlayingSkin.SPEAKER -> {
                val radius = shortSide * 0.47f
                val coneRadius = radius * (0.58f + movement * 0.035f)
                drawRoundRect(
                    color = Color(0xFF17191D),
                    topLeft = Offset(size.width * 0.04f, size.height * 0.04f),
                    size = Size(size.width * 0.92f, size.height * 0.92f),
                    cornerRadius = CornerRadius(22.dp.toPx()),
                )
                drawCircle(Color(0xFF090A0D), radius, center)
                drawCircle(Color(0xFF777D84).copy(alpha = 0.55f), radius, center, style = Stroke(stroke * 1.6f))
                drawCircle(Color(0xFF25282D), coneRadius, center)
                drawCircle(Color(0xFF90969C).copy(alpha = 0.5f), coneRadius, center, style = Stroke(stroke * 1.2f))
                drawCircle(Color(0xFF121417), radius * 0.18f, center)
            }

            NowPlayingSkin.STANDARD,
            NowPlayingSkin.WALKMAN,
            NowPlayingSkin.RETRO,
            -> Unit
        }
    }
}
