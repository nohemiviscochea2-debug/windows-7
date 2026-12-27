package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.core.network.PingSample
import com.example.ui.theme.AbyssBg
import com.example.ui.theme.AeroGlassFill
import com.example.ui.theme.AeroGlassFillStrong
import com.example.ui.theme.AeroGlassHighlight
import com.example.ui.theme.AeroGlassRim
import com.example.ui.theme.AeroGlassSheen
import com.example.ui.theme.AeroIceCyan
import com.example.ui.theme.AeroSapphire
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.ObsidianBg
import kotlinx.coroutines.delay

/**
 * Fondo animado Aero Glass con orbes de aurora azul zafiro y cian hielo.
 * Funciona fluidamente a 60 FPS desde Android 7 hasta Android 17 sin Blur de hardware costoso.
 */
@Composable
fun AuroraGlassBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val transition = rememberInfiniteTransition(label = "aero_aurora")
    val drift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 14000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "aurora_drift",
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(ObsidianBg, AbyssBg, ObsidianBg),
                ),
            )
            .drawBehind {
                val w = size.width
                val h = size.height

                // Orbe superior izquierdo azul zafiro
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            AeroSapphire.copy(alpha = 0.24f),
                            Color.Transparent,
                        ),
                        center = Offset(w * (0.15f + 0.14f * drift), h * (0.10f + 0.05f * drift)),
                        radius = w * 0.72f,
                    ),
                    radius = w * 0.72f,
                    center = Offset(w * (0.15f + 0.14f * drift), h * (0.10f + 0.05f * drift)),
                )

                // Orbe derecho cian hielo
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            AeroIceCyan.copy(alpha = 0.16f),
                            Color.Transparent,
                        ),
                        center = Offset(w * (0.88f - 0.12f * drift), h * (0.36f + 0.10f * drift)),
                        radius = w * 0.60f,
                    ),
                    radius = w * 0.60f,
                    center = Offset(w * (0.88f - 0.12f * drift), h * (0.36f + 0.10f * drift)),
                )

                // Brillo inferior suave esmeralda/zafiro
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF0E7490).copy(alpha = 0.16f),
                            Color.Transparent,
                        ),
                        center = Offset(w * (0.42f + 0.16f * drift), h * 0.90f),
                        radius = w * 0.66f,
                    ),
                    radius = w * 0.66f,
                    center = Offset(w * (0.42f + 0.16f * drift), h * 0.90f),
                )
            },
        content = content,
    )
}

/**
 * Superficie estilo Aero Glass moderno con borde especular superior,
 * reflejo de cristal y opción de respuesta elástica + foco TV D-Pad.
 */
@Composable
fun AeroGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 22.dp,
    strongFill: Boolean = false,
    enableShimmer: Boolean = false,
    accentGlow: Color = AeroIceCyan,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(cornerRadius)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    var focused by remember { mutableStateOf(false) }

    val scale by animateFloatAsState(
        targetValue = when {
            pressed -> 0.972f
            focused -> 1.022f
            else -> 1f
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "glass_card_scale",
    )

    val sheenTransition = if (enableShimmer) {
        rememberInfiniteTransition(label = "glass_sheen")
    } else null
    val sheenOffset by (sheenTransition?.animateFloat(
        initialValue = -0.6f,
        targetValue = 1.6f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "sheen_pos",
    ) ?: remember { mutableStateOf(-2f) })

    val borderBrush = if (focused) {
        Brush.linearGradient(listOf(accentGlow, AeroGlassHighlight, accentGlow))
    } else {
        Brush.verticalGradient(listOf(AeroGlassHighlight, AeroGlassRim, Color(0x14FFFFFF)))
    }

    val baseFill = if (strongFill) AeroGlassFillStrong else AeroGlassFill

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        baseFill.copy(alpha = (baseFill.alpha + 0.08f).coerceAtMost(0.95f)),
                        baseFill,
                        Color(0xD8081426),
                    ),
                ),
            )
            .drawWithContent {
                drawContent()
                // Arco especular superior estilo cristal Aero
                drawRect(
                    brush = Brush.verticalGradient(
                        0.0f to Color.White.copy(alpha = 0.13f),
                        0.32f to Color.White.copy(alpha = 0.03f),
                        0.33f to Color.Transparent,
                        1.0f to Color.Transparent,
                    ),
                )
                // Destello diagonal animado opcional
                if (enableShimmer && sheenOffset > -1f) {
                    val x = size.width * sheenOffset
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.Transparent,
                                AeroGlassSheen,
                                Color.Transparent,
                            ),
                            start = Offset(x - size.width * 0.28f, 0f),
                            end = Offset(x + size.width * 0.28f, size.height),
                        ),
                    )
                }
            }
            .border(
                width = if (focused) 2.2.dp else 1.dp,
                brush = borderBrush,
                shape = shape,
            )
            .then(
                if (onClick != null) {
                    Modifier
                        .onFocusChanged { focused = it.isFocused }
                        .focusable()
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            onClick = onClick,
                        )
                } else {
                    Modifier
                },
            ),
        content = content,
    )
}

/**
 * Revelación escalonada con física de resorte suave para tarjetas y resultados LAN.
 */
@Composable
fun StaggeredAeroReveal(
    index: Int,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay((index.coerceAtMost(8) * 45L))
        visible = true
    }
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn(animationSpec = tween(260)) + slideInVertically(
            initialOffsetY = { (it * 0.22f).toInt().coerceAtLeast(24) },
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessMediumLow,
            ),
        ),
    ) {
        content()
    }
}

/**
 * Indicador tipo esfera/píldora cristalina Aero Glass.
 */
@Composable
fun AeroGlassPill(
    text: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = accent.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
        )
    }
}

/**
 * Radar orbital animado para el Escáner LAN automático.
 */
@Composable
fun AeroRadarPulse(
    isScanning: Boolean,
    progress: Float,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "lan_radar")
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "radar_wave",
    )
    val sweepAngle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "radar_sweep",
    )

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxR = (size.minDimension / 2f) - 6f

            // Anillos concéntricos de radar
            listOf(0.35f, 0.68f, 1f).forEach { factor ->
                drawCircle(
                    color = AeroIceCyan.copy(alpha = 0.18f),
                    radius = maxR * factor,
                    center = center,
                    style = Stroke(width = 1.5f),
                )
            }

            if (isScanning) {
                // Onda expansiva
                val waveR = maxR * pulse
                drawCircle(
                    color = AeroIceCyan.copy(alpha = (1f - pulse) * 0.55f),
                    radius = waveR,
                    center = center,
                    style = Stroke(width = 3f),
                )
                // Haz rotativo tipo sonar
                drawArc(
                    brush = Brush.sweepGradient(
                        0f to Color.Transparent,
                        0.72f to Color.Transparent,
                        0.98f to AeroIceCyan.copy(alpha = 0.55f),
                        1f to Color.Transparent,
                        center = center,
                    ),
                    startAngle = sweepAngle,
                    sweepAngle = 90f,
                    useCenter = true,
                )
            }

            // Arco de progreso de subred
            drawArc(
                color = if (isScanning) AeroIceCyan else EmeraldLive,
                startAngle = -90f,
                sweepAngle = 360f * progress.coerceIn(0f, 1f),
                useCenter = false,
                style = Stroke(width = 5f, cap = StrokeCap.Round),
            )

            // Núcleo luminoso
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(AeroIceCyan, AeroSapphire.copy(alpha = 0.2f)),
                    center = center,
                    radius = 18f,
                ),
                radius = 12f,
                center = center,
            )
        }
        Text(
            text = "${(progress * 100).toInt()}%",
            style = MaterialTheme.typography.labelMedium,
            color = Color.White,
        )
    }
}

/**
 * Gráfica animada en vivo del monitor Ping (RTT / Jitter / Pérdida).
 */
@Composable
fun AeroPingGraphCanvas(
    samples: List<PingSample>,
    modifier: Modifier = Modifier,
) {
    val maxRtt = remember(samples) {
        val peak = samples.filter { it.reachable }.maxOfOrNull { it.rttMs } ?: 60
        peak.coerceAtLeast(40) * 1.25f
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        // Líneas horizontales guía
        listOf(0.25f, 0.5f, 0.75f).forEach { ratio ->
            drawLine(
                color = Color.White.copy(alpha = 0.07f),
                start = Offset(0f, h * ratio),
                end = Offset(w, h * ratio),
                strokeWidth = 1f,
            )
        }

        if (samples.isEmpty()) return@Canvas

        val lastReachable = samples.lastOrNull()?.reachable == true
        val lastRtt = samples.lastOrNull()?.rttMs ?: 0
        val lineColor = when {
            !lastReachable -> CrimsonAlert
            lastRtt >= 200 -> AmberWarn
            lastRtt >= 80 -> AeroIceCyan
            else -> EmeraldLive
        }

        val stepX = if (samples.size <= 1) w else w / (samples.size - 1).toFloat()
        val linePath = Path()
        val fillPath = Path()

        samples.forEachIndexed { idx, sample ->
            val x = idx * stepX
            val normalized = if (!sample.reachable) 1f else (sample.rttMs / maxRtt).coerceIn(0.04f, 0.96f)
            val y = if (!sample.reachable) h - 4f else h - (normalized * (h - 14f)) - 6f

            if (idx == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, h)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }

            if (!sample.reachable) {
                drawCircle(
                    color = CrimsonAlert,
                    radius = 4f,
                    center = Offset(x, h - 6f),
                )
            }
        }

        fillPath.lineTo((samples.size - 1) * stepX, h)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                listOf(lineColor.copy(alpha = 0.36f), Color.Transparent),
            ),
        )
        drawPath(
            path = linePath,
            color = lineColor,
            style = Stroke(width = 3.2f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )

        // Punto luminoso en la muestra más reciente
        val lastSample = samples.last()
        val lastX = (samples.size - 1) * stepX
        val lastY = if (!lastSample.reachable) {
            h - 6f
        } else {
            h - ((lastSample.rttMs / maxRtt).coerceIn(0.04f, 0.96f) * (h - 14f)) - 6f
        }
        drawCircle(color = lineColor.copy(alpha = 0.30f), radius = 11f, center = Offset(lastX, lastY))
        drawCircle(color = Color.White, radius = 4.5f, center = Offset(lastX, lastY))
    }
}
