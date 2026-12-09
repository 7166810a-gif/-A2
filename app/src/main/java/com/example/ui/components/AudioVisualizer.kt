package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

@Composable
fun KineticSpectrumVisualizer(
    isPlaying: Boolean,
    bpm: Float,
    energy: Float,
    primaryColor: Color,
    secondaryColor: Color,
    modifier: Modifier = Modifier,
    barCount: Int = 28
) {
    val cycleDurationMs = ((60_000f / bpm.coerceIn(70f, 175f)) * 2f).toInt().coerceIn(500, 1800)
    val transition = rememberInfiniteTransition(label = "spectrum")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = cycleDurationMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "spectrum_phase"
    )
    val activityScale by animateFloatAsState(
        targetValue = if (isPlaying) (0.55f + energy.coerceIn(0.2f, 1f) * 0.45f) else 0.14f,
        animationSpec = tween(350),
        label = "spectrum_active"
    )

    Canvas(modifier = modifier) {
        val totalWidth = size.width
        val maxHeight = size.height
        val slotWidth = totalWidth / barCount
        val barWidth = (slotWidth * 0.56f).coerceAtLeast(3f)
        val brush = Brush.verticalGradient(listOf(primaryColor, secondaryColor))

        for (i in 0 until barCount) {
            val normPos = i.toFloat() / (barCount - 1).coerceAtLeast(1)
            val envelope = sin(normPos * PI).toFloat().coerceAtLeast(0.25f)
            val wave1 = abs(sin(phase + i * 0.55f))
            val wave2 = abs(sin(phase * 1.7f - i * 0.33f))
            val heightRatio = (0.12f + (wave1 * 0.55f + wave2 * 0.45f) * envelope * activityScale)
                .coerceIn(0.10f, 1.0f)

            val barHeight = maxHeight * heightRatio
            val x = i * slotWidth + (slotWidth - barWidth) / 2f
            val y = (maxHeight - barHeight) / 2f

            drawRoundRect(
                brush = brush,
                topLeft = Offset(x, y),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
                alpha = if (isPlaying) 0.92f else 0.45f
            )
        }
    }
}

@Composable
fun HarmonicWaveformVisualizer(
    isPlaying: Boolean,
    bpm: Float,
    primaryColor: Color,
    secondaryColor: Color,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "wave")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )

    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height
        val midY = height / 2f
        val path1 = Path()
        val path2 = Path()

        path1.moveTo(0f, midY)
        path2.moveTo(0f, midY)

        val steps = 100
        for (i in 0..steps) {
            val x = (i.toFloat() / steps) * width
            val norm = i.toFloat() / steps
            val amplitude = if (isPlaying) (height * 0.35f) else (height * 0.08f)
            val y1 = midY + amplitude * sin(norm * 4f * PI.toFloat() + phase) * sin(norm * PI.toFloat())
            val y2 = midY + amplitude * 0.7f * sin(norm * 6f * PI.toFloat() - phase * 1.5f) * sin(norm * PI.toFloat())

            if (i == 0) {
                path1.moveTo(x, y1)
                path2.moveTo(x, y2)
            } else {
                path1.lineTo(x, y1)
                path2.lineTo(x, y2)
            }
        }

        drawPath(
            path = path1,
            color = primaryColor,
            style = Stroke(width = 3.5f)
        )
        drawPath(
            path = path2,
            color = secondaryColor.copy(alpha = 0.7f),
            style = Stroke(width = 2.5f)
        )
    }
}

@Composable
fun MiniPlayingBars(
    isPlaying: Boolean,
    color: Color,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "mini_bars")
    val p by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 820, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "mini_bars_phase"
    )
    Canvas(modifier = modifier) {
        val barW = size.width / 5f
        val gap = barW
        val heights = if (isPlaying) {
            listOf(
                0.35f + 0.6f * abs(sin(p)),
                0.45f + 0.55f * abs(sin(p + 1.4f)),
                0.30f + 0.65f * abs(sin(p + 2.7f))
            )
        } else {
            listOf(0.35f, 0.65f, 0.45f)
        }
        heights.forEachIndexed { idx, h ->
            val bh = size.height * h.coerceIn(0.2f, 1f)
            val x = idx * (barW + gap)
            drawRoundRect(
                color = color,
                topLeft = Offset(x, size.height - bh),
                size = Size(barW, bh),
                cornerRadius = CornerRadius(barW / 2f, barW / 2f)
            )
        }
    }
}
