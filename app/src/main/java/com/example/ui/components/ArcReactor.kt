package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.PlasmaTeal
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusEmerald
import kotlin.math.abs
import kotlin.math.sin

enum class ReactorMode {
    IDLE, LISTENING, THINKING, SPEAKING
}

@Composable
fun ArcReactor(
    mode: ReactorMode,
    modifier: Modifier = Modifier,
    size: Dp = 188.dp,
    rmsLevel: Float = 0f
) {
    val transition = rememberInfiniteTransition(label = "arc_reactor")
    val outerAngle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (mode) {
                    ReactorMode.THINKING -> 2600
                    ReactorMode.LISTENING -> 5000
                    ReactorMode.SPEAKING -> 4200
                    ReactorMode.IDLE -> 11000
                },
                easing = LinearEasing
            )
        ),
        label = "outer_angle"
    )
    val innerAngle by transition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (mode) {
                    ReactorMode.THINKING -> 1800
                    ReactorMode.LISTENING -> 3200
                    ReactorMode.SPEAKING -> 2800
                    ReactorMode.IDLE -> 7500
                },
                easing = LinearEasing
            )
        ),
        label = "inner_angle"
    )
    val pulse by transition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    val coreColor = when (mode) {
        ReactorMode.IDLE -> NeonCyan
        ReactorMode.LISTENING -> StatusEmerald
        ReactorMode.THINKING -> StatusAmber
        ReactorMode.SPEAKING -> PlasmaTeal
    }

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val minDim = this.size.minDimension
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val dynamicPulse = pulse + (rmsLevel.coerceIn(0f, 1f) * 0.14f)

            // Soft holographic glow backdrop
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        coreColor.copy(alpha = 0.28f * dynamicPulse),
                        ElectricBlue.copy(alpha = 0.12f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = minDim * 0.50f
                ),
                radius = minDim * 0.50f,
                center = center
            )

            // Outer dashed telemetry ring
            rotate(degrees = outerAngle, pivot = center) {
                val r = minDim * 0.44f
                val arcSize = Size(r * 2f, r * 2f)
                val topLeft = Offset(center.x - r, center.y - r)
                for (i in 0 until 6) {
                    drawArc(
                        color = if (i % 2 == 0) coreColor else ElectricBlue,
                        startAngle = i * 60f + 8f,
                        sweepAngle = 40f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = minDim * 0.028f, cap = StrokeCap.Round)
                    )
                }
            }

            // Middle precision ring
            drawCircle(
                color = ElectricBlue.copy(alpha = 0.5f),
                radius = minDim * 0.36f,
                center = center,
                style = Stroke(width = minDim * 0.01f)
            )

            // Counter-rotating inner energy arcs
            rotate(degrees = innerAngle, pivot = center) {
                val r = minDim * 0.29f
                val arcSize = Size(r * 2f, r * 2f)
                val topLeft = Offset(center.x - r, center.y - r)
                for (i in 0 until 3) {
                    drawArc(
                        color = coreColor.copy(alpha = 0.92f),
                        startAngle = i * 120f + 12f,
                        sweepAngle = 76f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = minDim * 0.036f, cap = StrokeCap.Round)
                    )
                }
            }

            // Luminous inner nucleus
            val innerR = minDim * 0.165f * dynamicPulse
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White, coreColor, ElectricBlue.copy(alpha = 0.6f)),
                    center = center,
                    radius = innerR
                ),
                radius = innerR,
                center = center
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.85f),
                radius = innerR * 0.38f,
                center = center
            )
        }
    }
}

@Composable
fun VoiceWaveform(
    active: Boolean,
    rmsLevel: Float,
    color: Color = NeonCyan,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "waveform")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2).toFloat(),
        animationSpec = infiniteRepeatable(tween(950, easing = LinearEasing)),
        label = "wave_phase"
    )
    Row(
        modifier = modifier.height(38.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val barCount = 15
        for (i in 0 until barCount) {
            val centerBias = 1f - (abs(i - barCount / 2f) / (barCount / 2f + 1f))
            val wave = if (active) {
                val amp = (0.35f + rmsLevel.coerceIn(0f, 1f) * 0.65f)
                (0.25f + abs(sin(phase + i * 0.55f)) * 0.75f * amp) * (0.4f + centerBias * 0.6f)
            } else {
                0.18f + centerBias * 0.14f
            }
            val barHeight = (34f * wave).dp.coerceIn(5.dp, 34.dp)
            Surface(
                modifier = Modifier
                    .width(4.dp)
                    .height(barHeight),
                color = if (active) color else color.copy(alpha = 0.45f),
                shape = RoundedCornerShape(2.dp)
            ) {}
        }
    }
}
