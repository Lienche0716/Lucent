package com.lienche.lucent.ui.theme

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Living Aurora Mesh Backdrop with optional Cover-Art Ambient Bloom.
 * Provides high-contrast luminous color gradients underneath Liquid Glass panels
 * so real optical lens refraction and chromatic edge dispersion shine clearly.
 */
@Composable
fun AuroraBackdrop(
    ambientCoverUrl: String?,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLucentColors.current
    val transition = rememberInfiniteTransition(label = "aurora_orbit")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 22000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "aurora_phase",
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.backgroundBase),
    ) {
        // Living multi-orb liquid light mesh
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val baseAlpha = if (colors.isDark) 0.54f else 0.62f

            // Orb 1: Glacier Cyan drifting top-left
            val c1 = Offset(
                x = w * (0.20f + 0.14f * cos(phase)),
                y = h * (0.16f + 0.08f * sin(phase * 1.2f)),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        colors.auroraOrb1.copy(alpha = baseAlpha),
                        colors.auroraOrb1.copy(alpha = baseAlpha * 0.35f),
                        Color.Transparent,
                    ),
                    center = c1,
                    radius = w * 0.85f,
                ),
                radius = w * 0.85f,
                center = c1,
            )

            // Orb 2: Opal Violet drifting center-right
            val c2 = Offset(
                x = w * (0.82f + 0.12f * sin(phase * 0.85f)),
                y = h * (0.36f + 0.10f * cos(phase)),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        colors.auroraOrb2.copy(alpha = baseAlpha * 0.95f),
                        colors.auroraOrb2.copy(alpha = baseAlpha * 0.28f),
                        Color.Transparent,
                    ),
                    center = c2,
                    radius = w * 0.90f,
                ),
                radius = w * 0.90f,
                center = c2,
            )

            // Orb 3: Rose Prism drifting bottom-left
            val c3 = Offset(
                x = w * (0.24f + 0.16f * sin(phase + 1.4f)),
                y = h * (0.76f + 0.09f * cos(phase * 1.1f)),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        colors.auroraOrb3.copy(alpha = baseAlpha * 0.82f),
                        colors.auroraOrb3.copy(alpha = baseAlpha * 0.22f),
                        Color.Transparent,
                    ),
                    center = c3,
                    radius = w * 0.82f,
                ),
                radius = w * 0.82f,
                center = c3,
            )

            // Orb 4: Mint Ribbon drifting bottom-right
            val c4 = Offset(
                x = w * (0.78f + 0.10f * cos(phase * 1.3f + 2.1f)),
                y = h * (0.88f + 0.07f * sin(phase)),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        colors.auroraOrb4.copy(alpha = baseAlpha * 0.68f),
                        Color.Transparent,
                    ),
                    center = c4,
                    radius = w * 0.72f,
                ),
                radius = w * 0.72f,
                center = c4,
            )

            // Subtle diagonal crystalline light caustics so lens refraction edges catch light
            drawLine(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.White.copy(alpha = if (colors.isDark) 0.09f else 0.35f),
                        Color.Transparent,
                    ),
                    start = Offset(0f, h * 0.25f),
                    end = Offset(w, h * 0.55f),
                ),
                start = Offset(-w * 0.1f, h * (0.22f + 0.04f * sin(phase))),
                end = Offset(w * 1.1f, h * (0.58f + 0.04f * cos(phase))),
                strokeWidth = w * 0.18f,
            )
        }

        // Dynamic Video Cover Ambient Bloom when a video is parsed
        AnimatedVisibility(
            visible = !ambientCoverUrl.isNullOrBlank(),
            enter = fadeIn(tween(650)),
            exit = fadeOut(tween(450)),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                AsyncImage(
                    model = ambientCoverUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .blur(42.dp),
                    alpha = if (colors.isDark) 0.42f else 0.30f,
                )
                // Soft veil to preserve legibility while letting vibrant color bleed through glass
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = if (colors.isDark) {
                                    listOf(
                                        Color(0x88060913),
                                        Color(0x55060913),
                                        Color(0xAA060913),
                                    )
                                } else {
                                    listOf(
                                        Color(0x88EAF2FA),
                                        Color(0x55EAF2FA),
                                        Color(0xAAEAF2FA),
                                    )
                                },
                            ),
                        ),
                )
            }
        }
    }
}
