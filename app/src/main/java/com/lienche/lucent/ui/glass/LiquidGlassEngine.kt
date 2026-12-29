package com.lienche.lucent.ui.glass

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lienche.lucent.ui.theme.LocalLucentColors
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * Shared backdrop capture handle for real-time Liquid Glass sampling.
 */
@Stable
class LiquidBackdrop(
    val graphicsLayer: GraphicsLayer,
) {
    var coordinates: LayoutCoordinates? by mutableStateOf(null)
    var chromaticDispersionEnabled: Boolean by mutableStateOf(true)
    var refractionStrength: Float by mutableStateOf(1.0f)
}

@Composable
fun rememberLiquidBackdrop(
    chromaticDispersionEnabled: Boolean = true,
    refractionStrength: Float = 1.0f,
): LiquidBackdrop {
    val layer = rememberGraphicsLayer()
    val backdrop = remember(layer) { LiquidBackdrop(layer) }
    backdrop.chromaticDispersionEnabled = chromaticDispersionEnabled
    backdrop.refractionStrength = refractionStrength
    return backdrop
}

val LocalLiquidBackdrop = compositionLocalOf<LiquidBackdrop?> { null }

/**
 * Marks the underlying visual canvas whose rendered pixels are sampled by floating Liquid Glass panels.
 */
fun Modifier.captureLiquidBackdrop(backdrop: LiquidBackdrop): Modifier = this
    .onGloballyPositioned { coords ->
        if (coords.isAttached) {
            backdrop.coordinates = coords
        }
    }
    .drawWithContent {
        val w = size.width.roundToInt()
        val h = size.height.roundToInt()
        if (w > 0 && h > 0) {
            backdrop.graphicsLayer.record(size = IntSize(w, h)) {
                this@drawWithContent.drawContent()
            }
            drawLayer(backdrop.graphicsLayer)
        } else {
            drawContent()
        }
    }

data class LiquidGlassConfig(
    val blurRadius: Dp = 18.dp,
    val refractionHeight: Dp = 13.dp,
    val refractionAmount: Dp = 20.dp,
    val vibrancySaturation: Float = 1.48f,
    val surfaceTint: Color = Color.Unspecified,
    val accentTint: Color = Color.Unspecified,
    val rimWidth: Dp = 1.25.dp,
    val elevation: Dp = 10.dp,
    val depthEffect: Boolean = true,
    val enableDispersion: Boolean = true,
)

/**
 * Applies authentic multi-layer Liquid Glass rendering:
 * - API 33+ (Android 13–15+): Real-time backdrop capture + Vibrancy ColorMatrix + Gaussian Blur +
 *   AGSL SDF Convex Lens Refraction + 7-band Chromatic Prism Dispersion + AGSL Specular Rim Highlight
 * - API 31–32 (Android 12): Real-time backdrop capture + Vibrancy + Gaussian Blur + Luminous Rim
 * - API 26–30 (Android 8–11): Multi-layer frosted translucent sheen + Luminous Rim
 */
fun Modifier.liquidGlass(
    shape: CornerBasedShape = RoundedCornerShape(26.dp),
    config: LiquidGlassConfig = LiquidGlassConfig(),
): Modifier = composed {
    val backdrop = LocalLiquidBackdrop.current
    val lucentColors = LocalLucentColors.current
    val glassLayer = rememberGraphicsLayer()
    var selfCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }

    val refractionShader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(LiquidGlassShaders.REFRACTION_SHADER) }.getOrNull()
        } else null
    }
    val dispersionShader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(LiquidGlassShaders.REFRACTION_WITH_DISPERSION_SHADER) }.getOrNull()
        } else null
    }
    val highlightShader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(LiquidGlassShaders.SPECULAR_HIGHLIGHT_SHADER) }.getOrNull()
        } else null
    }

    val effectiveSurfaceTint = if (config.surfaceTint != Color.Unspecified) {
        config.surfaceTint
    } else {
        lucentColors.glassSurface
    }
    val dispersionOn = (backdrop?.chromaticDispersionEnabled ?: true) && config.enableDispersion
    val strength = (backdrop?.refractionStrength ?: 1.0f).coerceIn(0f, 1.5f)

    this
        .shadow(
            elevation = config.elevation,
            shape = shape,
            ambientColor = lucentColors.shadowColor,
            spotColor = lucentColors.shadowColor,
            clip = false,
        )
        .onGloballyPositioned { coords ->
            if (coords.isAttached) {
                selfCoordinates = coords
            }
        }
        .drawWithCache {
            val outline = shape.createOutline(size, layoutDirection, this)
            val clipPath = androidx.compose.ui.graphics.Path().apply {
                when (outline) {
                    is androidx.compose.ui.graphics.Outline.Rounded -> addRoundRect(outline.roundRect)
                    is androidx.compose.ui.graphics.Outline.Rectangle -> addRect(outline.rect)
                    is androidx.compose.ui.graphics.Outline.Generic -> addPath(outline.path)
                }
            }

            val blurPx = config.blurRadius.toPx().coerceAtLeast(0.5f)
            val refractionHeightPx = config.refractionHeight.toPx() * strength
            val refractionAmountPx = config.refractionAmount.toPx() * strength
            val paddingPx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                ceil(maxOf(blurPx, refractionHeightPx)).toInt().coerceIn(0, 64)
            } else {
                0
            }

            // Compute corner radii array for SDF shader (TL, TR, BR, BL)
            val maxR = size.minDimension / 2f
            val isLtr = layoutDirection == LayoutDirection.Ltr
            val tl = (if (isLtr) shape.topStart else shape.topEnd).toPx(size, this).coerceAtMost(maxR)
            val tr = (if (isLtr) shape.topEnd else shape.topStart).toPx(size, this).coerceAtMost(maxR)
            val br = (if (isLtr) shape.bottomEnd else shape.bottomStart).toPx(size, this).coerceAtMost(maxR)
            val bl = (if (isLtr) shape.bottomStart else shape.bottomEnd).toPx(size, this).coerceAtMost(maxR)
            val radii = floatArrayOf(tl, tr, br, bl)

            // Build RenderEffect chain (cached per size / config)
            val nativeEffect: RenderEffect? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && size.width > 2f && size.height > 2f) {
                var chain: RenderEffect = RenderEffect.createColorFilterEffect(
                    createVibrancyColorFilter(config.vibrancySaturation),
                )
                chain = RenderEffect.createBlurEffect(
                    blurPx,
                    blurPx,
                    chain,
                    Shader.TileMode.CLAMP,
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    refractionHeightPx > 1f &&
                    refractionAmountPx > 1f
                ) {
                    val activeShader = if (dispersionOn) dispersionShader else refractionShader
                    if (activeShader != null) {
                        activeShader.setFloatUniform("size", size.width, size.height)
                        activeShader.setFloatUniform("offset", -paddingPx.toFloat(), -paddingPx.toFloat())
                        activeShader.setFloatUniform("cornerRadii", radii)
                        activeShader.setFloatUniform("refractionHeight", refractionHeightPx)
                        activeShader.setFloatUniform("refractionAmount", -refractionAmountPx)
                        activeShader.setFloatUniform("depthEffect", if (config.depthEffect) 1f else 0f)
                        if (dispersionOn) {
                            activeShader.setFloatUniform("chromaticAberration", 1.1f * strength)
                        }
                        val lensEffect = RenderEffect.createRuntimeShaderEffect(activeShader, "content")
                        chain = RenderEffect.createChainEffect(lensEffect, chain)
                    }
                }
                chain
            } else {
                null
            }

            // Prepare directional specular rim highlight brush
            val rimBrush: Brush = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                highlightShader != null &&
                size.width > 2f &&
                size.height > 2f
            ) {
                highlightShader.setFloatUniform("size", size.width, size.height)
                highlightShader.setFloatUniform("cornerRadii", radii)
                highlightShader.setColorUniform("color", lucentColors.glassRimTop.toArgb())
                highlightShader.setFloatUniform("angle", (-PI * 0.28).toFloat())
                highlightShader.setFloatUniform("falloff", 1.35f)
                ShaderBrush(highlightShader)
            } else {
                Brush.linearGradient(
                    colors = listOf(
                        lucentColors.glassRimTop,
                        lucentColors.glassRimBottom,
                        lucentColors.glassRimTop.copy(alpha = 0.45f),
                    ),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height),
                )
            }

            val topSheenBrush = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = if (lucentColors.isDark) 0.16f else 0.36f),
                    Color.Transparent,
                    Color.White.copy(alpha = if (lucentColors.isDark) 0.05f else 0.12f),
                ),
            )

            val rimStroke = Stroke(width = config.rimWidth.toPx())

            onDrawWithContent {
                val bgCoords = backdrop?.coordinates
                val myCoords = selfCoordinates
                val canSampleBackdrop = backdrop != null &&
                    bgCoords != null && bgCoords.isAttached &&
                    myCoords != null && myCoords.isAttached &&
                    size.width > 2f && size.height > 2f

                clipPath(clipPath) {
                    if (canSampleBackdrop && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        val offset = try {
                            bgCoords!!.localPositionOf(myCoords!!)
                        } catch (_: Exception) {
                            myCoords!!.positionInWindow() - bgCoords!!.positionInWindow()
                        }

                        val recordW = (size.width.roundToInt() + paddingPx * 2).coerceAtLeast(1)
                        val recordH = (size.height.roundToInt() + paddingPx * 2).coerceAtLeast(1)

                        glassLayer.renderEffect = nativeEffect?.asComposeRenderEffect()
                        glassLayer.record(size = IntSize(recordW, recordH)) {
                            withTransform({
                                translate(
                                    left = paddingPx - offset.x,
                                    top = paddingPx - offset.y,
                                )
                            }) {
                                drawLayer(backdrop!!.graphicsLayer)
                            }
                        }
                        glassLayer.topLeft = IntOffset(-paddingPx, -paddingPx)
                        drawLayer(glassLayer)
                    } else {
                        // Graceful API 26-30 frosted glass surface
                        drawRect(
                            color = if (lucentColors.isDark) Color(0xCC11182C) else Color(0xDDF4F8FF),
                        )
                    }

                    // Translucent material wash + optional accent glass tint
                    drawRect(effectiveSurfaceTint)
                    if (config.accentTint != Color.Unspecified) {
                        drawRect(
                            Brush.linearGradient(
                                colors = listOf(
                                    config.accentTint.copy(alpha = 0.28f),
                                    config.accentTint.copy(alpha = 0.10f),
                                ),
                            ),
                        )
                    }

                    // Inner specular sheen gradient
                    drawRect(topSheenBrush)

                    // Foreground unblurred UI content
                    this@onDrawWithContent.drawContent()
                }

                // Crisp Fresnel specular glass bevel rim
                drawOutline(
                    outline = outline,
                    brush = rimBrush,
                    style = rimStroke,
                )
            }
        }
        .clip(shape)
}

private fun createVibrancyColorFilter(saturation: Float): ColorMatrixColorFilter {
    val invSat = 1f - saturation
    val r = 0.213f * invSat
    val g = 0.715f * invSat
    val b = 0.072f * invSat
    val matrix = ColorMatrix(
        floatArrayOf(
            r + saturation, g, b, 0f, 6f,
            r, g + saturation, b, 0f, 6f,
            r, g, b + saturation, 0f, 6f,
            0f, 0f, 0f, 1f, 0f,
        ),
    )
    return ColorMatrixColorFilter(matrix)
}

@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 28.dp,
    accentTint: Color = Color.Unspecified,
    blurRadius: Dp = 20.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = LocalLucentColors.current
    Box(
        modifier = modifier.liquidGlass(
            shape = RoundedCornerShape(cornerRadius),
            config = LiquidGlassConfig(
                blurRadius = blurRadius,
                refractionHeight = 14.dp,
                refractionAmount = 22.dp,
                surfaceTint = colors.glassSurface,
                accentTint = accentTint,
                elevation = 12.dp,
            ),
        ),
        content = content,
    )
}

/**
 * Interactive Liquid Glass capsule button with tactile liquid spring compression.
 */
@Composable
fun LiquidGlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accentTint: Color = Color.Unspecified,
    height: Dp = 50.dp,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = LocalLucentColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.955f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "liquid_btn_scale",
    )

    Row(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.52f
            }
            .height(height)
            .liquidGlass(
                shape = RoundedCornerShape(50),
                config = LiquidGlassConfig(
                    blurRadius = 14.dp,
                    refractionHeight = 11.dp,
                    refractionAmount = 20.dp,
                    surfaceTint = if (accentTint != Color.Unspecified) {
                        accentTint.copy(alpha = if (colors.isDark) 0.24f else 0.18f)
                    } else {
                        colors.glassSurfaceElevated
                    },
                    accentTint = accentTint,
                    elevation = if (pressed) 4.dp else 10.dp,
                ),
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

@Composable
fun LiquidGlassChip(
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    accentTint: Color = Color.Unspecified,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = LocalLucentColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && onClick != null) 0.94f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "chip_scale",
    )

    Row(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .liquidGlass(
                shape = RoundedCornerShape(50),
                config = LiquidGlassConfig(
                    blurRadius = 12.dp,
                    refractionHeight = 8.dp,
                    refractionAmount = 14.dp,
                    surfaceTint = colors.glassSurfaceElevated,
                    accentTint = accentTint,
                    elevation = 4.dp,
                    rimWidth = 1.dp,
                ),
            )
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        role = Role.Button,
                        onClick = onClick,
                    )
                } else Modifier,
            )
            .padding(horizontal = 12.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

data class LiquidNavTab(
    val label: String,
    val icon: ImageVector,
    val badgeDot: Boolean = false,
)

/**
 * Floating iOS 26-inspired Liquid Glass Bottom Navigation Dock
 * with a spring-gliding luminous glass capsule indicator.
 */
@Composable
fun LiquidGlassBottomNav(
    tabs: List<LiquidNavTab>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLucentColors.current
    Box(
        modifier = modifier
            .height(66.dp)
            .liquidGlass(
                shape = RoundedCornerShape(50),
                config = LiquidGlassConfig(
                    blurRadius = 22.dp,
                    refractionHeight = 14.dp,
                    refractionAmount = 24.dp,
                    surfaceTint = colors.glassSurfaceElevated,
                    elevation = 16.dp,
                ),
            )
            .padding(5.dp),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val tabWidth = maxWidth / tabs.size
            val indicatorOffset by animateDpAsState(
                targetValue = tabWidth * selectedIndex,
                animationSpec = spring(
                    dampingRatio = 0.74f,
                    stiffness = Spring.StiffnessMediumLow,
                ),
                label = "nav_pill_offset",
            )

            // Gliding luminous inner lens pill
            Box(
                modifier = Modifier
                    .offset(x = indicatorOffset)
                    .width(tabWidth)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(50))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                colors.pillActiveFill,
                                colors.pillActiveFill.copy(alpha = colors.pillActiveFill.alpha * 0.55f),
                            ),
                        ),
                    ),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                tabs.forEachIndexed { index, tab ->
                    val isSelected = index == selectedIndex
                    val tint = if (isSelected) colors.textPrimary else colors.textMuted
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(50))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { onSelect(index) },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Box {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = tab.label,
                                    tint = if (isSelected) colors.accentCyan else tint,
                                    modifier = Modifier.size(22.dp),
                                )
                                if (tab.badgeDot) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .align(Alignment.TopEnd)
                                            .offset(x = 3.dp, y = (-2).dp)
                                            .clip(RoundedCornerShape(50))
                                            .background(colors.accentRose),
                                    )
                                }
                            }
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                    fontSize = 10.5.sp,
                                ),
                                color = tint,
                            )
                        }
                    }
                }
            }
        }
    }
}
