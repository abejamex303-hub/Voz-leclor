package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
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
import androidx.compose.ui.graphics.Color
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

@Composable
fun VoiceWaveformCanvas(
    isActive: Boolean,
    speedFactor: Float,
    activeColor: Color,
    inactiveColor: Color,
    modifier: Modifier = Modifier,
    barCount: Int = 22,
) {
    val transition = rememberInfiniteTransition(label = "voice_wave")
    val durationMs = (1150f / speedFactor.coerceIn(0.6f, 2.2f)).toInt().coerceIn(480, 1800)
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "wave_phase",
    )

    Canvas(modifier = modifier) {
        val totalWidth = size.width
        val totalHeight = size.height
        if (totalWidth <= 0f || totalHeight <= 0f || barCount <= 0) return@Canvas

        val slot = totalWidth / barCount
        val barWidth = (slot * 0.52f).coerceAtLeast(2f)
        val radius = CornerRadius(barWidth / 2f, barWidth / 2f)
        val centerY = totalHeight / 2f

        for (i in 0 until barCount) {
            val normalizedPos = i.toFloat() / (barCount - 1).coerceAtLeast(1)
            val envelope = sin(normalizedPos * PI).toFloat().coerceIn(0.18f, 1f)
            val wave = if (isActive) {
                val primary = abs(sin(phase + i * 0.55f))
                val secondary = abs(sin(phase * 1.4f - i * 0.31f))
                (0.24f + 0.76f * (primary * 0.65f + secondary * 0.35f)) * envelope
            } else {
                0.2f + 0.25f * envelope * abs(sin(i * 0.8f))
            }

            val barHeight = (totalHeight * wave).coerceIn(barWidth, totalHeight)
            val left = i * slot + (slot - barWidth) / 2f
            val top = centerY - barHeight / 2f
            drawRoundRect(
                color = if (isActive) activeColor else inactiveColor,
                topLeft = Offset(left, top),
                size = Size(barWidth, barHeight),
                cornerRadius = radius,
                alpha = if (isActive) 0.55f + 0.45f * envelope else 0.55f,
            )
        }
    }
}
