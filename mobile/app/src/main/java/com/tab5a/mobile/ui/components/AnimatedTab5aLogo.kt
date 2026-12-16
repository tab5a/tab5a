package com.tab5a.mobile.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tab5a.mobile.ui.theme.PomegranateDark
import com.tab5a.mobile.ui.theme.PomegranateRuby
import com.tab5a.mobile.ui.theme.PotBrown
import com.tab5a.mobile.ui.theme.SaffronGold
import com.tab5a.mobile.ui.theme.Tab5aBackground
import kotlin.math.abs
import kotlin.math.sin

/**
 * Brand Tab5a simmering pot logo with animated lid rattle, rising steam curls,
 * and pulsing halo ring for loading/verification states.
 */
@Composable
fun AnimatedTab5aLogo(
    modifier: Modifier = Modifier,
    size: Dp = 104.dp,
    isAnimating: Boolean = true,
    ringColor: Color = PomegranateRuby,
    showCardFrame: Boolean = true
) {
    val infiniteTransition = rememberInfiniteTransition(label = "Tab5aSimmerLogo")

    val haloScale by infiniteTransition.animateFloat(
        initialValue = 0.95f,
        targetValue = if (isAnimating) 1.16f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "HaloScale"
    )

    val haloAlpha by infiniteTransition.animateFloat(
        initialValue = if (isAnimating) 0.28f else 0f,
        targetValue = if (isAnimating) 0.06f else 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "HaloAlpha"
    )

    val simmerProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "SimmerProgress"
    )

    val lidAngle = if (isAnimating) {
        (sin(simmerProgress * Math.PI * 4.0) * 3.0).toFloat()
    } else {
        0f
    }

    val lidLift = if (isAnimating) {
        (-2.2f * ((sin(simmerProgress * Math.PI * 2.0).toFloat() + 1f) / 2f)) -
            (abs(sin(simmerProgress * Math.PI * 4.0)).toFloat() * 1.8f)
    } else {
        0f
    }

    val steamClock by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "SteamClock"
    )

    val outerSize = if (showCardFrame) size + 24.dp else size

    Box(
        modifier = modifier.size(outerSize),
        contentAlignment = Alignment.Center
    ) {
        if (isAnimating && showCardFrame) {
            Box(
                modifier = Modifier
                    .size(size + 14.dp)
                    .scale(haloScale)
                    .clip(CircleShape)
                    .background(ringColor.copy(alpha = haloAlpha))
            )
        }

        val potCanvas: @Composable (Modifier) -> Unit = { canvasModifier ->
            Canvas(modifier = canvasModifier) {
                val s = minOf(this.size.width, this.size.height) / 200f
                val simmerWave = if (isAnimating) sin(simmerProgress * Math.PI * 2.0).toFloat() else 0f
                val potOffsetY = if (isAnimating) -2.2f * ((simmerWave + 1f) / 2f) else 0f

                withTransform({
                    scale(s, s, pivot = Offset.Zero)
                }) {
                    // Under-pot shadow
                    val shadowScaleX = if (isAnimating) 1f - 0.08f * ((simmerWave + 1f) / 2f) else 1f
                    val shadowAlpha = if (isAnimating) 0.16f - 0.05f * ((simmerWave + 1f) / 2f) else 0.14f
                    withTransform({
                        scale(shadowScaleX, 1f, pivot = Offset(100f, 166f))
                    }) {
                        drawOval(
                            color = PotBrown.copy(alpha = shadowAlpha),
                            topLeft = Offset(56f, 159f),
                            size = Size(88f, 14f)
                        )
                    }

                    // 3 staggered rising steam curls
                    val steamSpecs = listOf(
                        Triple(78f, 0.0f, 5.5f),
                        Triple(100f, 0.33f, 6.0f),
                        Triple(122f, 0.66f, 5.5f)
                    )
                    steamSpecs.forEach { (baseX, phaseOffset, strokeWidth) ->
                        val t = if (isAnimating) (steamClock + phaseOffset) % 1f else 0.35f
                        val alpha = if (!isAnimating) {
                            0.9f
                        } else when {
                            t < 0.25f -> t / 0.25f
                            t > 0.72f -> ((1f - t) / 0.28f).coerceAtLeast(0f)
                            else -> 1f
                        }
                        val riseY = if (isAnimating) 8f - 26f * t else 0f
                        val swayX = if (isAnimating) sin(t * Math.PI * 2.0).toFloat() * 2.2f else 0f

                        withTransform({
                            translate(left = swayX, top = riseY)
                        }) {
                            val steamPath = Path().apply {
                                moveTo(baseX, 66f)
                                cubicTo(baseX - 6f, 56f, baseX + 6f, 48f, baseX - 1f, 34f)
                            }
                            drawPath(
                                path = steamPath,
                                color = SaffronGold.copy(alpha = alpha),
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                            )
                        }
                    }

                    // Simmering pot body + handles
                    withTransform({
                        translate(top = potOffsetY)
                    }) {
                        val leftHandle = Path().apply {
                            moveTo(52f, 110f)
                            cubicTo(36f, 110f, 36f, 128f, 52f, 128f)
                        }
                        drawPath(leftHandle, PomegranateRuby, style = Stroke(width = 8f, cap = StrokeCap.Round))

                        val rightHandle = Path().apply {
                            moveTo(148f, 110f)
                            cubicTo(164f, 110f, 164f, 128f, 148f, 128f)
                        }
                        drawPath(rightHandle, PomegranateRuby, style = Stroke(width = 8f, cap = StrokeCap.Round))

                        val bowlPath = Path().apply {
                            moveTo(52f, 104f)
                            lineTo(148f, 104f)
                            cubicTo(150f, 144f, 134f, 162f, 100f, 162f)
                            cubicTo(66f, 162f, 50f, 144f, 52f, 104f)
                            close()
                        }
                        drawPath(bowlPath, PomegranateRuby)

                        val bandPath = Path().apply {
                            moveTo(53f, 125f)
                            quadraticTo(100f, 133f, 147f, 125f)
                            lineTo(146f, 133f)
                            quadraticTo(100f, 141f, 54f, 133f)
                            close()
                        }
                        drawPath(bandPath, SaffronGold)

                        drawRoundRect(
                            color = PomegranateDark,
                            topLeft = Offset(46f, 99f),
                            size = Size(108f, 10f),
                            cornerRadius = CornerRadius(5f, 5f)
                        )

                        val highlightPath = Path().apply {
                            moveTo(64f, 116f)
                            cubicTo(63f, 132f, 68f, 144f, 77f, 150f)
                        }
                        drawPath(
                            highlightPath,
                            Color.White.copy(alpha = 0.45f),
                            style = Stroke(width = 4f, cap = StrokeCap.Round)
                        )
                    }

                    // Rattling lid + knob
                    withTransform({
                        translate(top = lidLift)
                        rotate(degrees = lidAngle, pivot = Offset(100f, 96f))
                    }) {
                        drawCircle(color = PomegranateDark, radius = 7.5f, center = Offset(100f, 74f))
                        drawCircle(color = Color.White.copy(alpha = 0.55f), radius = 2.2f, center = Offset(98f, 72f))

                        val lidPath = Path().apply {
                            moveTo(52f, 99f)
                            cubicTo(56f, 80f, 144f, 80f, 148f, 99f)
                            close()
                        }
                        drawPath(lidPath, PomegranateRuby)

                        val lidTrim = Path().apply {
                            moveTo(54f, 96f)
                            quadraticTo(100f, 101f, 146f, 96f)
                        }
                        drawPath(lidTrim, SaffronGold, style = Stroke(width = 3.5f, cap = StrokeCap.Round))

                        val lidHighlight = Path().apply {
                            moveTo(68f, 90f)
                            cubicTo(78f, 83f, 94f, 81f, 104f, 82f)
                        }
                        drawPath(
                            lidHighlight,
                            Color.White.copy(alpha = 0.45f),
                            style = Stroke(width = 3.5f, cap = StrokeCap.Round)
                        )
                    }
                }
            }
        }

        if (showCardFrame) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                shadowElevation = 6.dp,
                color = Tab5aBackground,
                modifier = Modifier.size(size)
            ) {
                potCanvas(Modifier.fillMaxSize().padding(6.dp))
            }
        } else {
            potCanvas(Modifier.fillMaxSize())
        }
    }
}
