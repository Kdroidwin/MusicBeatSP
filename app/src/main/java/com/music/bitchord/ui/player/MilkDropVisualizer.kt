package com.music.bitchord.ui.player

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.music.bitchord.playback.AudioVisualizationData
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/** A light-weight, PCM-reactive MilkDrop-inspired radial visualizer. */
@Composable
internal fun MilkDropVisualizerCanvas(
    modifier: Modifier = Modifier,
    opacity: Float = 0.78f,
) {
    var frame by remember { mutableStateOf(AudioVisualizationData.current()) }
    val colors = remember(opacity) {
        List(96) { index -> Color.hsl(index / 96f * 360f, 0.88f, 0.63f, alpha = opacity.coerceIn(0f, 1f)) }
    }
    LaunchedEffect(Unit) {
        while (true) {
            frame = AudioVisualizationData.current()
            delay(33)
        }
    }
    Canvas(modifier = modifier) {
        val age = (android.os.SystemClock.elapsedRealtime() - frame.capturedAtMs).coerceAtLeast(0L)
        val decay = when {
            !frame.hasSignal || age > 650L -> 0f
            age <= 90L -> 1f
            else -> (1f - (age - 90L) / 560f).coerceIn(0f, 1f)
        }
        val spectrum = frame.spectrum
        var bassSum = 0f
        repeat(5) { bassSum += spectrum[it] }
        val bass = bassSum / 5f * decay
        val center = Offset(size.width * 0.5f, size.height * 0.51f)
        val minSide = minOf(size.width, size.height)
        val baseRadius = minSide * (0.18f + bass * 0.045f)
        // Three interleaved, audio-deformed loops give the radial ribbon a
        // liquid, kaleidoscopic silhouette without allocating per PCM frame.
        repeat(3) { ring ->
            val path = Path()
            val points = 160
            for (point in 0..points) {
                val phase = point.toFloat() / points
                val angle = phase * 2f * PI.toFloat() + ring * 0.39f
                val bar = spectrum[((phase * spectrum.size).toInt() + ring * 7) % spectrum.size] * decay
                val secondary = spectrum[((phase * spectrum.size * 0.5f).toInt() + 11) % spectrum.size] * decay
                val wave = sin(angle * (3f + ring) + ring * 1.2f) * (0.018f + bar * 0.075f)
                val radius = baseRadius * (1f + wave + secondary * 0.075f) + ring * minSide * 0.055f
                val pointOffset = Offset(
                    center.x + cos(angle).toFloat() * radius,
                    center.y + sin(angle).toFloat() * radius,
                )
                if (point == 0) path.moveTo(pointOffset.x, pointOffset.y) else path.lineTo(pointOffset.x, pointOffset.y)
            }
            path.close()
            drawPath(
                path = path,
                color = colors[ring * 23].copy(alpha = opacity * (0.48f + decay * 0.32f)),
                style = Stroke(width = (1.1f + ring * 0.45f).dp.toPx()),
            )
        }

        val spokes = 72
        repeat(spokes) { index ->
            val phase = index.toFloat() / spokes
            val angle = phase * 2f * PI.toFloat()
            val band = spectrum[(index * spectrum.size / spokes).coerceAtMost(spectrum.lastIndex)] * decay
            val low = spectrum[(index * 3 + 5) % spectrum.size] * decay
            val innerRadius = baseRadius * (1.36f + low * 0.12f)
            val outerRadius = innerRadius + minSide * (0.012f + band * 0.095f)
            drawLine(
                color = colors[(index * 96 / spokes) % colors.size].copy(alpha = opacity * (0.32f + band * 0.68f)),
                start = Offset(center.x + cos(angle).toFloat() * innerRadius, center.y + sin(angle).toFloat() * innerRadius),
                end = Offset(center.x + cos(angle).toFloat() * outerRadius, center.y + sin(angle).toFloat() * outerRadius),
                strokeWidth = max(1f, minSide * 0.0022f),
            )
        }
        if (decay > 0f) {
            drawCircle(
                color = Color.White.copy(alpha = opacity * (0.08f + bass * 0.16f)),
                radius = baseRadius * (0.4f + bass * 0.16f),
                center = center,
                style = Stroke(width = 1.5.dp.toPx()),
            )
        }
    }
}
