package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.example.live.ZoyaState
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.NeonCrimson
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.NeonPurple
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun ZoyaHeroOrb(
    state: ZoyaState,
    audioLevel: Float,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "orb_transition")

    val wavePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )

    val ring1Angle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ring1"
    )

    val ring2Angle by infiniteTransition.animateFloat(
        initialValue = 60f,
        targetValue = 420f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 8200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ring2"
    )

    val ring3Angle by infiniteTransition.animateFloat(
        initialValue = 120f,
        targetValue = -240f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ring3"
    )

    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (state) {
                    ZoyaState.SPEAKING -> 420
                    ZoyaState.LISTENING -> 900
                    ZoyaState.THINKING -> 650
                    ZoyaState.IDLE -> 2200
                },
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    val scaleAnim = remember { Animatable(1f) }
    LaunchedEffect(state, audioLevel) {
        val target = when (state) {
            ZoyaState.IDLE -> 0.96f
            ZoyaState.LISTENING -> 1.03f + audioLevel * 0.08f
            ZoyaState.THINKING -> 1.04f
            ZoyaState.SPEAKING -> 1.06f + audioLevel * 0.12f
        }
        scaleAnim.animateTo(target, animationSpec = tween(140))
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(210.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val baseRadius = (size.minDimension * 0.255f) * scaleAnim.value

            val primaryGlow = when (state) {
                ZoyaState.IDLE -> NeonPurple
                ZoyaState.LISTENING -> NeonMagenta
                ZoyaState.THINKING -> NeonAmber
                ZoyaState.SPEAKING -> NeonCyan
            }
            val secondaryGlow = when (state) {
                ZoyaState.IDLE -> NeonBlue
                ZoyaState.LISTENING -> NeonPurple
                ZoyaState.THINKING -> NeonMagenta
                ZoyaState.SPEAKING -> NeonEmerald
            }
            val ribbonColor = when (state) {
                ZoyaState.IDLE -> Color(0xFF4D1D48)
                ZoyaState.LISTENING -> Color(0xFF9C1746)
                ZoyaState.THINKING -> Color(0xFF99481A)
                ZoyaState.SPEAKING -> Color(0xFF8C1B58)
            }

            // 1. Flowing horizontal ribbon waves behind the orb
            for (layer in 0..2) {
                val path = Path()
                val amplitude = (18f + layer * 10f + audioLevel * 22f)
                val frequency = 0.011f + layer * 0.003f
                val phaseOffset = wavePhase + layer * 1.4f
                val verticalShift = (layer - 1) * 16f

                val topPoints = mutableListOf<Offset>()
                val bottomPoints = mutableListOf<Offset>()
                val steps = 40
                for (i in 0..steps) {
                    val x = (size.width / steps) * i
                    val env = sin((i.toFloat() / steps) * PI).toFloat()
                    val yMid = center.y + verticalShift + sin(x * frequency + phaseOffset) * amplitude * env
                    val halfThickness = (24f + layer * 12f) * (0.4f + 0.6f * env)
                    topPoints.add(Offset(x, yMid - halfThickness))
                    bottomPoints.add(Offset(x, yMid + halfThickness))
                }
                path.moveTo(topPoints.first().x, topPoints.first().y)
                for (pt in topPoints) path.lineTo(pt.x, pt.y)
                for (pt in bottomPoints.reversed()) path.lineTo(pt.x, pt.y)
                path.close()

                drawPath(
                    path = path,
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            ribbonColor.copy(alpha = 0.16f + (2 - layer) * 0.06f),
                            primaryGlow.copy(alpha = 0.20f),
                            ribbonColor.copy(alpha = 0.16f + (2 - layer) * 0.06f),
                            Color.Transparent
                        )
                    )
                )
            }

            // 2. Ambient radial glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryGlow.copy(alpha = 0.36f * pulseAlpha),
                        secondaryGlow.copy(alpha = 0.14f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = baseRadius * 2.5f
                ),
                center = center,
                radius = baseRadius * 2.5f
            )

            // 3. Outer segmented dashed tech rings
            rotate(ring3Angle * 0.5f, center) {
                drawCircle(
                    color = primaryGlow.copy(alpha = 0.38f),
                    radius = baseRadius * 1.62f,
                    center = center,
                    style = Stroke(
                        width = 2.2f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f)
                    )
                )
            }
            drawCircle(
                color = secondaryGlow.copy(alpha = 0.22f),
                radius = baseRadius * 1.44f,
                center = center,
                style = Stroke(width = 1.6f)
            )
            rotate(-ring1Angle * 0.4f, center) {
                drawCircle(
                    color = NeonBlue.copy(alpha = 0.32f),
                    radius = baseRadius * 1.32f,
                    center = center,
                    style = Stroke(
                        width = 2.5f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(28f, 18f), 0f)
                    )
                )
            }

            // 4. Glass Sphere Core
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF0C1022),
                        Color(0xFF1A1238),
                        primaryGlow.copy(alpha = 0.68f),
                        secondaryGlow.copy(alpha = 0.85f)
                    ),
                    center = center,
                    radius = baseRadius * 1.08f
                ),
                center = center,
                radius = baseRadius
            )

            // Glowing pink/magenta inner nebula flare
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.92f),
                        Color(0xFFA0E9FF).copy(alpha = 0.72f),
                        primaryGlow.copy(alpha = 0.55f),
                        Color.Transparent
                    ),
                    center = Offset(center.x - baseRadius * 0.08f, center.y - baseRadius * 0.08f),
                    radius = baseRadius * 0.65f
                ),
                center = center,
                radius = baseRadius * 0.65f
            )

            // 5. Intersecting Atomic Orbital Ellipses inside the sphere
            val speed = if (state == ZoyaState.SPEAKING || state == ZoyaState.THINKING) 1.6f else 1f
            val rx = baseRadius * 0.92f
            val ry = baseRadius * 0.34f

            fun drawOrbit(angle: Float, c1: Color, c2: Color, stroke: Float) {
                rotate(angle, center) {
                    drawOval(
                        brush = Brush.sweepGradient(
                            colors = listOf(c1, c2, Color.White.copy(alpha = 0.85f), c1),
                            center = center
                        ),
                        topLeft = Offset(center.x - rx, center.y - ry),
                        size = Size(rx * 2f, ry * 2f),
                        style = Stroke(width = stroke)
                    )
                }
            }

            drawOrbit(ring1Angle * speed, NeonCyan, NeonBlue, 3.2f)
            drawOrbit(ring2Angle * speed + 55f, NeonMagenta, NeonPurple, 3.2f)
            drawOrbit(ring3Angle * speed - 45f, Color(0xFFFF80AB), NeonCyan, 2.4f)

            // Outer glass dome specular rim
            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.45f),
                        Color.Transparent,
                        primaryGlow.copy(alpha = 0.45f)
                    ),
                    start = Offset(center.x - baseRadius, center.y - baseRadius),
                    end = Offset(center.x + baseRadius, center.y + baseRadius)
                ),
                center = center,
                radius = baseRadius,
                style = Stroke(width = 2.4f)
            )
        }
    }
}

@Composable
fun AudioWaveformBars(
    state: ZoyaState,
    audioLevel: Float,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "wave_bars")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "bars_phase"
    )

    val barCount = 17
    val barColor = when (state) {
        ZoyaState.IDLE -> NeonCrimson.copy(alpha = 0.45f)
        ZoyaState.LISTENING -> NeonCrimson
        ZoyaState.THINKING -> NeonAmber
        ZoyaState.SPEAKING -> NeonMagenta
    }

    Row(
        modifier = modifier.height(26.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val mid = (barCount - 1) / 2f
        for (i in 0 until barCount) {
            val distanceNorm = 1f - (kotlin.math.abs(i - mid) / (mid + 1f))
            val dynamicOsc = if (state == ZoyaState.IDLE) {
                0.22f
            } else {
                0.35f + 0.65f * kotlin.math.abs(sin(phase + i * 0.55f)) * (0.45f + audioLevel * 0.85f)
            }
            val barHeightDp = (5f + 20f * distanceNorm * dynamicOsc).coerceIn(4f, 25f)

            Canvas(
                modifier = Modifier
                    .width(3.dp)
                    .height(barHeightDp.dp)
            ) {
                drawLine(
                    color = barColor,
                    start = Offset(size.width / 2f, 0f),
                    end = Offset(size.width / 2f, size.height),
                    strokeWidth = size.width,
                    cap = StrokeCap.Round
                )
            }
        }
    }
}
