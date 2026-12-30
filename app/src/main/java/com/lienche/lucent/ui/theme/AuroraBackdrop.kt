package com.lienche.lucent.ui.theme

import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.lienche.lucent.ui.glass.LiquidGlassShaders

/**
 * Editorial GPU Volumetric Silk Studio Wallpaper (zero tacky RGB blobs, zero idle GPU burn!).
 *
 * - On Android 13+ (API 33+): renders a crisp, sculptural AGSL procedural silk-fold studio surface
 *   with high-contrast luminous silk ridges specifically tuned so Liquid Glass lenses visibly curve
 *   and refract light along every glass bevel.
 * - On Android 8–12: renders smooth layered Bézier silk ribbons.
 * - Static high-craft studio lighting (no wasteful 120fps per-frame background re-rasterization!)
 *   so scrolling & Liquid Glass refraction stay butter-smooth at full 120Hz!
 */
@Composable
fun AuroraBackdrop(
    ambientCoverUrl: String?,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLucentColors.current
    val silkShader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(LiquidGlassShaders.SCULPTED_SILK_WALLPAPER_SHADER) }.getOrNull()
        } else null
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.backgroundBase),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && silkShader != null) {
                silkShader.setFloatUniform("resolution", size.width, size.height)
                silkShader.setFloatUniform("time", 2.4f)
                silkShader.setColorUniform("colorBase", colors.silkBase.toArgb())
                silkShader.setColorUniform("colorMid", colors.silkMid.toArgb())
                silkShader.setColorUniform("colorSilk", colors.silkRibbon.toArgb())
                silkShader.setColorUniform("colorHighlight", colors.silkHighlight.toArgb())
                silkShader.setFloatUniform("isLight", if (colors.isDark) 0f else 1f)
                drawRect(ShaderBrush(silkShader))
            } else {
                // Sculpted layered Bézier silk folds fallback (API 26–32)
                drawRect(
                    Brush.verticalGradient(
                        colors = listOf(colors.silkBase, colors.silkMid, colors.silkBase),
                    ),
                )
                val w = size.width
                val h = size.height

                val ribbon1 = Path().apply {
                    moveTo(-w * 0.1f, h * 0.28f)
                    cubicTo(w * 0.25f, h * 0.10f, w * 0.68f, h * 0.44f, w * 1.1f, h * 0.22f)
                    lineTo(w * 1.1f, h * 0.65f)
                    cubicTo(w * 0.65f, h * 0.78f, w * 0.30f, h * 0.42f, -w * 0.1f, h * 0.58f)
                    close()
                }
                drawPath(
                    path = ribbon1,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            colors.silkRibbon.copy(alpha = 0.65f),
                            colors.silkHighlight.copy(alpha = if (colors.isDark) 0.22f else 0.55f),
                            colors.silkMid.copy(alpha = 0.35f),
                        ),
                    ),
                )

                val ribbon2 = Path().apply {
                    moveTo(-w * 0.1f, h * 0.64f)
                    cubicTo(w * 0.32f, h * 0.50f, w * 0.72f, h * 0.86f, w * 1.1f, h * 0.68f)
                    lineTo(w * 1.1f, h * 1.05f)
                    lineTo(-w * 0.1f, h * 1.05f)
                    close()
                }
                drawPath(
                    path = ribbon2,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            colors.silkHighlight.copy(alpha = if (colors.isDark) 0.18f else 0.48f),
                            colors.silkRibbon.copy(alpha = 0.45f),
                            colors.silkBase,
                        ),
                    ),
                )
            }
        }

        // Refined Cover-Art Ambient Canvas (crisp enough to visibly refract colors & shapes through Liquid Glass!)
        AnimatedVisibility(
            visible = !ambientCoverUrl.isNullOrBlank(),
            enter = fadeIn(tween(520)),
            exit = fadeOut(tween(380)),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                AsyncImage(
                    model = ambientCoverUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .blur(18.dp),
                    alpha = if (colors.isDark) 0.48f else 0.36f,
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = if (colors.isDark) {
                                    listOf(
                                        Color(0x90050811),
                                        Color(0x4D050811),
                                        Color(0xAA050811),
                                    )
                                } else {
                                    listOf(
                                        Color(0x90F2F5FA),
                                        Color(0x4DF2F5FA),
                                        Color(0xAAF2F5FA),
                                    )
                                },
                            ),
                        ),
                )
            }
        }
    }
}
