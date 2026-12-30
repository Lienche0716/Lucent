package com.lienche.lucent.ui.glass

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.lienche.lucent.ui.theme.LocalLucentColors
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * Shared real-time backdrop capture surface.
 * Uses plain mutable fields (NOT Compose snapshot state on scroll coordinates)
 * paired with Modifier.Node to keep scrolling locked at 120fps with zero recompositions.
 */
@Stable
class LiquidBackdrop(
    val graphicsLayer: GraphicsLayer,
) {
    var coordinates: LayoutCoordinates? = null
    var chromaticDispersionEnabled: Boolean by mutableStateOf(true)
    var refractionStrength: Float by mutableFloatStateOf(1.0f)

    private val drawListeners = mutableSetOf<() -> Unit>()

    internal fun registerListener(listener: () -> Unit) {
        drawListeners.add(listener)
    }

    internal fun unregisterListener(listener: () -> Unit) {
        drawListeners.remove(listener)
    }

    internal fun notifyRedrawn() {
        drawListeners.forEach { it.invoke() }
    }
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

/** Wallpaper-tier backdrop (captured behind main page cards). */
val LocalLiquidBackdrop = compositionLocalOf<LiquidBackdrop?> { null }

/** Full-page-tier backdrop (captures wallpaper + all scrolling cards/covers/text behind floating overlays & bottom nav). */
val LocalPageBackdrop = compositionLocalOf<LiquidBackdrop?> { null }

// --- Modifier.Node for Zero-Recomposition Backdrop Recording ---

fun Modifier.captureLiquidBackdrop(backdrop: LiquidBackdrop): Modifier =
    this.then(CaptureBackdropElement(backdrop))

private data class CaptureBackdropElement(
    val backdrop: LiquidBackdrop,
) : ModifierNodeElement<CaptureBackdropNode>() {
    override fun create() = CaptureBackdropNode(backdrop)
    override fun update(node: CaptureBackdropNode) {
        node.backdrop = backdrop
    }
    override fun InspectorInfo.inspectableProperties() {
        name = "captureLiquidBackdrop"
    }
}

private class CaptureBackdropNode(
    var backdrop: LiquidBackdrop,
) : Modifier.Node(), GlobalPositionAwareModifierNode, DrawModifierNode {

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        if (coordinates.isAttached) {
            backdrop.coordinates = coordinates
        }
    }

    override fun ContentDrawScope.draw() {
        val w = size.width.roundToInt()
        val h = size.height.roundToInt()
        if (w > 0 && h > 0) {
            backdrop.graphicsLayer.record(size = IntSize(w, h)) {
                this@draw.drawContent()
            }
            drawLayer(backdrop.graphicsLayer)
            backdrop.notifyRedrawn()
        } else {
            drawContent()
        }
    }
}

// --- Optical Presets matching iOS 26 / Kyant0 Liquid Glass physics ---

data class LiquidGlassConfig(
    val blurRadius: Dp = 10.dp,
    val refractionHeight: Dp = 18.dp,
    val refractionAmount: Dp = 30.dp,
    val vibrancySaturation: Float = 1.52f,
    val surfaceTint: Color = Color.Unspecified,
    val accentTint: Color = Color.Unspecified,
    val rimWidth: Dp = 1.35.dp,
    val elevation: Dp = 14.dp,
    val depthEffect: Boolean = true,
    val enableDispersion: Boolean = true,
    val dispersionBoost: Float = 1.35f,
)

/**
 * High-performance Modifier.Node Liquid Glass renderer.
 * - Zero `composed {}` wrapper, zero recomposition on scroll
 * - Releases native `GraphicsLayer` on detach
 * - Caches compiled AGSL `RuntimeShader` & `RenderEffect` per geometry change
 * - Crystal-clear optical lens refraction + 7-band chromatic dispersion + dual Fresnel specular rim
 */
fun Modifier.liquidGlass(
    backdrop: LiquidBackdrop?,
    shape: CornerBasedShape = RoundedCornerShape(28.dp),
    config: LiquidGlassConfig = LiquidGlassConfig(),
    isDark: Boolean = true,
    rimColor: Color = if (isDark) Color(0xCCFFFFFF) else Color(0xF2FFFFFF),
    shadowColor: Color = if (isDark) Color(0x70000000) else Color(0x280D1B2A),
    touchSpotlightOffset: Offset? = null,
    touchSpotlightProgress: Float = 0f,
): Modifier = this
    .shadow(
        elevation = config.elevation,
        shape = shape,
        ambientColor = shadowColor,
        spotColor = shadowColor,
        clip = false,
    )
    .then(
        LiquidGlassElement(
            backdrop = backdrop,
            shape = shape,
            config = config,
            isDark = isDark,
            rimColor = rimColor,
            touchSpotlightOffset = touchSpotlightOffset,
            touchSpotlightProgress = touchSpotlightProgress,
        ),
    )
    .clip(shape)

private data class LiquidGlassElement(
    val backdrop: LiquidBackdrop?,
    val shape: CornerBasedShape,
    val config: LiquidGlassConfig,
    val isDark: Boolean,
    val rimColor: Color,
    val touchSpotlightOffset: Offset?,
    val touchSpotlightProgress: Float,
) : ModifierNodeElement<LiquidGlassNode>() {
    override fun create() = LiquidGlassNode(
        backdrop = backdrop,
        shape = shape,
        config = config,
        isDark = isDark,
        rimColor = rimColor,
        touchSpotlightOffset = touchSpotlightOffset,
        touchSpotlightProgress = touchSpotlightProgress,
    )

    override fun update(node: LiquidGlassNode) {
        val effectDirty = node.config != config ||
            node.shape != shape ||
            node.isDark != isDark ||
            node.rimColor != rimColor
        val oldBackdrop = node.backdrop
        node.backdrop = backdrop
        if (oldBackdrop !== backdrop) {
            node.rebindBackdrop(oldBackdrop, backdrop)
        }
        node.shape = shape
        node.config = config
        node.isDark = isDark
        node.rimColor = rimColor
        node.touchSpotlightOffset = touchSpotlightOffset
        node.touchSpotlightProgress = touchSpotlightProgress
        if (effectDirty) {
            node.invalidateEffectCache()
        }
        node.invalidateDraw()
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "liquidGlass"
    }
}

private class LiquidGlassNode(
    var backdrop: LiquidBackdrop?,
    var shape: CornerBasedShape,
    var config: LiquidGlassConfig,
    var isDark: Boolean,
    var rimColor: Color,
    var touchSpotlightOffset: Offset?,
    var touchSpotlightProgress: Float,
) : Modifier.Node(), GlobalPositionAwareModifierNode, DrawModifierNode {

    private var selfCoordinates: LayoutCoordinates? = null
    private var glassLayer: GraphicsLayer? = null

    private var refractionShader: RuntimeShader? = null
    private var dispersionShader: RuntimeShader? = null
    private var highlightShader: RuntimeShader? = null
    private var spotlightShader: RuntimeShader? = null

    // Geometry-cached optical pipeline
    private var cachedSize: Size = Size.Unspecified
    private var cachedDispersion: Boolean = true
    private var cachedStrength: Float = -1f
    private var cachedPaddingPx: Int = 0
    private var cachedNativeEffect: RenderEffect? = null
    private var cachedOutline: Outline? = null
    private var cachedClipPath: Path? = null
    private var cachedRimBrush: Brush? = null

    private val backdropInvalidator: () -> Unit = {
        if (isAttached) invalidateDraw()
    }

    override fun onAttach() {
        glassLayer = requireGraphicsContext().createGraphicsLayer()
        backdrop?.registerListener(backdropInvalidator)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            refractionShader = runCatching { RuntimeShader(LiquidGlassShaders.REFRACTION_SHADER) }.getOrNull()
            dispersionShader = runCatching { RuntimeShader(LiquidGlassShaders.REFRACTION_WITH_DISPERSION_SHADER) }.getOrNull()
            highlightShader = runCatching { RuntimeShader(LiquidGlassShaders.SPECULAR_HIGHLIGHT_SHADER) }.getOrNull()
            spotlightShader = runCatching { RuntimeShader(LiquidGlassShaders.TOUCH_SPOTLIGHT_SHADER) }.getOrNull()
        }
    }

    override fun onDetach() {
        backdrop?.unregisterListener(backdropInvalidator)
        glassLayer?.let { requireGraphicsContext().releaseGraphicsLayer(it) }
        glassLayer = null
        selfCoordinates = null
    }

    fun rebindBackdrop(old: LiquidBackdrop?, new: LiquidBackdrop?) {
        old?.unregisterListener(backdropInvalidator)
        if (isAttached) new?.registerListener(backdropInvalidator)
    }

    fun invalidateEffectCache() {
        cachedSize = Size.Unspecified
    }

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        if (coordinates.isAttached) {
            selfCoordinates = coordinates
            invalidateDraw()
        }
    }

    private fun ContentDrawScope.ensureOpticalCache(dispersionOn: Boolean, strength: Float) {
        if (cachedSize == size && cachedDispersion == dispersionOn && cachedStrength == strength && cachedOutline != null) {
            return
        }
        cachedSize = size
        cachedDispersion = dispersionOn
        cachedStrength = strength

        val outline = shape.createOutline(size, layoutDirection, this)
        cachedOutline = outline
        cachedClipPath = Path().apply {
            when (outline) {
                is Outline.Rounded -> addRoundRect(outline.roundRect)
                is Outline.Rectangle -> addRect(outline.rect)
                is Outline.Generic -> addPath(outline.path)
            }
        }

        val blurPx = config.blurRadius.toPx()
        val refractionHeightPx = config.refractionHeight.toPx() * strength
        val refractionAmountPx = config.refractionAmount.toPx() * strength

        val pad = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ceil(maxOf(blurPx, refractionHeightPx * 1.15f)).toInt().coerceIn(0, 72)
        } else 0
        cachedPaddingPx = pad

        val maxR = size.minDimension / 2f
        val isLtr = layoutDirection == LayoutDirection.Ltr
        val tl = (if (isLtr) shape.topStart else shape.topEnd).toPx(size, this).coerceAtMost(maxR)
        val tr = (if (isLtr) shape.topEnd else shape.topStart).toPx(size, this).coerceAtMost(maxR)
        val br = (if (isLtr) shape.bottomEnd else shape.bottomStart).toPx(size, this).coerceAtMost(maxR)
        val bl = (if (isLtr) shape.bottomStart else shape.bottomEnd).toPx(size, this).coerceAtMost(maxR)
        val radii = floatArrayOf(tl, tr, br, bl)

        cachedNativeEffect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && size.width > 2f && size.height > 2f) {
            var chain: RenderEffect = RenderEffect.createColorFilterEffect(
                createVibrancyColorFilter(config.vibrancySaturation, isDark),
            )
            if (blurPx >= 0.6f) {
                chain = RenderEffect.createBlurEffect(
                    blurPx,
                    blurPx,
                    chain,
                    Shader.TileMode.CLAMP,
                )
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                refractionHeightPx > 1f &&
                refractionAmountPx > 1f
            ) {
                val activeShader = if (dispersionOn) dispersionShader else refractionShader
                if (activeShader != null) {
                    activeShader.setFloatUniform("size", size.width, size.height)
                    activeShader.setFloatUniform("offset", -pad.toFloat(), -pad.toFloat())
                    activeShader.setFloatUniform("cornerRadii", radii)
                    activeShader.setFloatUniform("refractionHeight", refractionHeightPx)
                    activeShader.setFloatUniform("refractionAmount", -refractionAmountPx)
                    activeShader.setFloatUniform("depthEffect", if (config.depthEffect) 1f else 0f)
                    if (dispersionOn) {
                        activeShader.setFloatUniform("chromaticAberration", config.dispersionBoost * strength)
                    }
                    val lensEffect = RenderEffect.createRuntimeShaderEffect(activeShader, "content")
                    chain = RenderEffect.createChainEffect(lensEffect, chain)
                }
            }
            chain
        } else null

        cachedRimBrush = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            highlightShader != null &&
            size.width > 2f &&
            size.height > 2f
        ) {
            highlightShader!!.setFloatUniform("size", size.width, size.height)
            highlightShader!!.setFloatUniform("cornerRadii", radii)
            highlightShader!!.setColorUniform("color", rimColor.toArgb())
            highlightShader!!.setFloatUniform("angle", (-PI * 0.25).toFloat())
            highlightShader!!.setFloatUniform("falloff", 1.6f)
            ShaderBrush(highlightShader!!)
        } else {
            Brush.linearGradient(
                colors = listOf(
                    rimColor,
                    rimColor.copy(alpha = 0.14f),
                    rimColor.copy(alpha = 0.55f),
                ),
                start = Offset.Zero,
                end = Offset(size.width, size.height),
            )
        }
    }

    override fun ContentDrawScope.draw() {
        val currentBackdrop = backdrop
        val dispersionOn = (currentBackdrop?.chromaticDispersionEnabled ?: true) && config.enableDispersion
        val strength = (currentBackdrop?.refractionStrength ?: 1.0f).coerceIn(0f, 1.5f)

        ensureOpticalCache(dispersionOn, strength)

        val clipPath = cachedClipPath ?: run {
            drawContent()
            return
        }
        val outline = cachedOutline ?: return
        val layer = glassLayer

        val bgCoords = currentBackdrop?.coordinates
        val myCoords = selfCoordinates
        val canSample = currentBackdrop != null &&
            layer != null &&
            bgCoords != null && bgCoords.isAttached &&
            myCoords != null && myCoords.isAttached &&
            size.width > 2f && size.height > 2f

        clipPath(clipPath) {
            if (canSample && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val offset = try {
                    bgCoords!!.localPositionOf(myCoords!!)
                } catch (_: Exception) {
                    myCoords!!.positionInWindow() - bgCoords!!.positionInWindow()
                }
                val pad = cachedPaddingPx
                val recordW = (size.width.roundToInt() + pad * 2).coerceAtLeast(1)
                val recordH = (size.height.roundToInt() + pad * 2).coerceAtLeast(1)

                layer!!.renderEffect = cachedNativeEffect?.asComposeRenderEffect()
                layer.record(size = IntSize(recordW, recordH)) {
                    withTransform({
                        translate(left = pad - offset.x, top = pad - offset.y)
                    }) {
                        drawLayer(currentBackdrop!!.graphicsLayer)
                    }
                }
                layer.topLeft = IntOffset(-pad, -pad)
                drawLayer(layer)
            } else {
                drawRect(if (isDark) Color(0xCC0D1322) else Color(0xE0F5F8FC))
            }

            // Ultra-clean crystal glass surface tint (NO muddy opaque white sticker wash!)
            val tint = if (config.surfaceTint != Color.Unspecified) {
                config.surfaceTint
            } else {
                if (isDark) Color(0x400A0E18) else Color(0x52FFFFFF)
            }
            drawRect(tint)

            if (config.accentTint != Color.Unspecified) {
                drawRect(
                    Brush.linearGradient(
                        colors = listOf(
                            config.accentTint.copy(alpha = if (isDark) 0.24f else 0.18f),
                            config.accentTint.copy(alpha = if (isDark) 0.08f else 0.06f),
                        ),
                    ),
                )
            }

            // Delicate top-edge crystal caustic glint (confined strictly to top 22% so center stays crystal clear)
            drawRect(
                Brush.verticalGradient(
                    0f to Color.White.copy(alpha = if (isDark) 0.14f else 0.34f),
                    0.22f to Color.Transparent,
                    0.85f to Color.Transparent,
                    1f to (if (isDark) Color(0x22000000) else Color(0x140A192F)),
                ),
            )

            // Real-time interactive fingertip optical spotlight (BlendMode.Plus)
            if (touchSpotlightProgress > 0.01f && touchSpotlightOffset != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && spotlightShader != null) {
                    spotlightShader!!.setFloatUniform("size", size.width, size.height)
                    spotlightShader!!.setColorUniform(
                        "color",
                        Color.White.copy(alpha = 0.22f * touchSpotlightProgress).toArgb(),
                    )
                    spotlightShader!!.setFloatUniform("radius", size.minDimension * 1.45f)
                    spotlightShader!!.setFloatUniform(
                        "position",
                        touchSpotlightOffset!!.x.coerceIn(0f, size.width),
                        touchSpotlightOffset!!.y.coerceIn(0f, size.height),
                    )
                    drawRect(ShaderBrush(spotlightShader!!), blendMode = BlendMode.Plus)
                } else {
                    drawRect(
                        Color.White.copy(alpha = 0.14f * touchSpotlightProgress),
                        blendMode = BlendMode.Plus,
                    )
                }
            }

            // Foreground crisp content
            this@draw.drawContent()
        }

        // Dual physical glass edge: subtle dark refraction bevel + razor-crisp AGSL Fresnel specular rim
        drawOutline(
            outline = outline,
            color = if (isDark) Color(0x38000000) else Color(0x1A0F1E36),
            style = Stroke(width = (config.rimWidth + 1.1.dp).toPx()),
        )
        cachedRimBrush?.let { brush ->
            drawOutline(
                outline = outline,
                brush = brush,
                style = Stroke(width = config.rimWidth.toPx()),
            )
        }
    }
}

private fun createVibrancyColorFilter(saturation: Float, isDark: Boolean): ColorMatrixColorFilter {
    val invSat = 1f - saturation
    val r = 0.213f * invSat
    val g = 0.715f * invSat
    val b = 0.072f * invSat
    val lift = if (isDark) 8f else 4f
    val matrix = ColorMatrix(
        floatArrayOf(
            r + saturation, g, b, 0f, lift,
            r, g + saturation, b, 0f, lift,
            r, g, b + saturation, 0f, lift,
            0f, 0f, 0f, 1f, 0f,
        ),
    )
    return ColorMatrixColorFilter(matrix)
}

// --- High-Craft Liquid Glass Components ---

/**
 * Primary Liquid Glass content card sampling the sculpted wallpaper backdrop.
 * Uses crisp low-fog optical clarity (10dp blur + 18dp edge lens + dispersion).
 */
@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 28.dp,
    accentTint: Color = Color.Unspecified,
    blurRadius: Dp = 10.dp,
    usePageBackdrop: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = LocalLucentColors.current
    val backdrop = if (usePageBackdrop) {
        LocalPageBackdrop.current ?: LocalLiquidBackdrop.current
    } else {
        LocalLiquidBackdrop.current
    }

    Box(
        modifier = modifier.liquidGlass(
            backdrop = backdrop,
            shape = RoundedCornerShape(cornerRadius),
            config = LiquidGlassConfig(
                blurRadius = blurRadius,
                refractionHeight = 18.dp,
                refractionAmount = 28.dp,
                surfaceTint = colors.glassSurface,
                accentTint = accentTint,
                elevation = 14.dp,
                dispersionBoost = 1.35f,
            ),
            isDark = colors.isDark,
            rimColor = colors.glassRimTop,
            shadowColor = colors.shadowColor,
        ),
        content = content,
    )
}

/**
 * Tactile iOS 26 Liquid Glass Capsule Button with:
 * - Crystal-clear 4dp optical blur + strong 26dp convex lens refraction
 * - Fingertip-tracking AGSL radial light bloom (`BlendMode.Plus`)
 * - Damped spring elastic press feel + subtle haptic tap
 */
@Composable
fun LiquidGlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accentTint: Color = Color.Unspecified,
    height: Dp = 50.dp,
    usePageBackdrop: Boolean = false,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = LocalLucentColors.current
    val haptic = LocalHapticFeedback.current
    val backdrop = if (usePageBackdrop) {
        LocalPageBackdrop.current ?: LocalLiquidBackdrop.current
    } else {
        LocalLiquidBackdrop.current
    }
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    var pressOffset by remember { mutableStateOf<Offset?>(null) }

    val pressProgress by animateFloatAsState(
        targetValue = if (pressed && enabled) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 420f),
        label = "btn_press_progress",
    )
    val scale = lerp(1f, 0.962f, pressProgress)

    Row(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.48f
            }
            .height(height)
            .liquidGlass(
                backdrop = backdrop,
                shape = RoundedCornerShape(50),
                config = LiquidGlassConfig(
                    blurRadius = 4.dp,
                    refractionHeight = 14.dp,
                    refractionAmount = 26.dp,
                    surfaceTint = if (accentTint != Color.Unspecified) {
                        accentTint.copy(alpha = if (colors.isDark) 0.28f else 0.22f)
                    } else {
                        colors.glassSurfaceElevated
                    },
                    accentTint = accentTint,
                    elevation = if (pressed) 4.dp else 12.dp,
                    dispersionBoost = 1.45f,
                ),
                isDark = colors.isDark,
                rimColor = colors.glassRimTop,
                shadowColor = colors.shadowColor,
                touchSpotlightOffset = pressOffset,
                touchSpotlightProgress = pressProgress,
            )
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures(
                    onPress = { offset ->
                        pressOffset = offset
                        tryAwaitRelease()
                    },
                )
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            )
            .padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/**
 * Lightweight 120fps Micro-Crystal Pill for badges and inline controls INSIDE glass cards.
 * Follows Apple iOS 26 Liquid Glass HIG: avoid nesting heavy GPU blur layers inside already-refracted cards!
 */
@Composable
fun LiquidGlassChip(
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    accentTint: Color = Color.Unspecified,
    floatingOverlay: Boolean = false,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = LocalLucentColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && onClick != null) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 450f),
        label = "chip_scale",
    )

    val chipModifier = if (floatingOverlay) {
        val pageBackdrop = LocalPageBackdrop.current ?: LocalLiquidBackdrop.current
        Modifier.liquidGlass(
            backdrop = pageBackdrop,
            shape = RoundedCornerShape(50),
            config = LiquidGlassConfig(
                blurRadius = 5.dp,
                refractionHeight = 12.dp,
                refractionAmount = 22.dp,
                surfaceTint = colors.glassSurfaceElevated,
                accentTint = accentTint,
                elevation = 10.dp,
                rimWidth = 1.2.dp,
                dispersionBoost = 1.5f,
            ),
            isDark = colors.isDark,
            rimColor = colors.glassRimTop,
            shadowColor = colors.shadowColor,
        )
    } else {
        val bg = if (accentTint != Color.Unspecified) {
            accentTint.copy(alpha = if (colors.isDark) 0.20f else 0.16f)
        } else {
            if (colors.isDark) Color(0x1EFFFFFF) else Color(0x70FFFFFF)
        }
        val borderBrush = Brush.linearGradient(
            colors = listOf(
                colors.glassRimTop.copy(alpha = 0.55f),
                colors.glassRimBottom.copy(alpha = 0.18f),
                colors.glassRimTop.copy(alpha = 0.35f),
            ),
        )
        Modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .border(0.9.dp, borderBrush, RoundedCornerShape(50))
    }

    Row(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .then(chipModifier)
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
            .padding(horizontal = 13.dp, vertical = 7.dp),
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
 * Authentic iOS 26 / Kyant0-style Draggable Liquid Glass Floating Bottom Tab Bar:
 * - Samples the LIVE scrolling page (`LocalPageBackdrop`) — covers, cards, and text bend & disperse in real time underneath!
 * - Supports BOTH tapping AND smooth horizontal dragging across tabs
 * - Crystal-clear 0dp-blur convex liquid lens thumb with velocity-driven elastic squash/stretch & 7-band chromatic dispersion!
 */
@Composable
fun LiquidGlassBottomNav(
    tabs: List<LiquidNavTab>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLucentColors.current
    val haptic = LocalHapticFeedback.current
    val pageBackdrop = LocalPageBackdrop.current ?: LocalLiquidBackdrop.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    val thumbPos = remember { Animatable(selectedIndex.toFloat()) }
    var isDragging by remember { mutableStateOf(false) }
    var dragVelocity by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(selectedIndex) {
        if (!isDragging) {
            thumbPos.animateTo(
                targetValue = selectedIndex.toFloat(),
                animationSpec = spring(dampingRatio = 0.72f, stiffness = 360f),
            )
        }
    }

    val liftProgress by animateFloatAsState(
        targetValue = if (isDragging) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 380f),
        label = "nav_lens_lift",
    )

    val containerScale = lerp(1f, 1.022f, liftProgress)

    BoxWithConstraints(
        modifier = modifier
            .graphicsLayer {
                scaleX = containerScale
                scaleY = containerScale
            }
            .height(66.dp)
            .liquidGlass(
                backdrop = pageBackdrop,
                shape = RoundedCornerShape(50),
                config = LiquidGlassConfig(
                    blurRadius = 6.dp,
                    refractionHeight = 22.dp,
                    refractionAmount = 34.dp,
                    vibrancySaturation = 1.6f,
                    surfaceTint = if (colors.isDark) Color(0x52101420) else Color(0x5CFFFFFF),
                    elevation = 20.dp,
                    rimWidth = 1.4.dp,
                    dispersionBoost = 1.65f,
                ),
                isDark = colors.isDark,
                rimColor = colors.glassRimTop,
                shadowColor = colors.shadowColor,
            )
            .padding(5.dp),
    ) {
        val totalWidthPx = with(density) { maxWidth.toPx() }
        val tabWidthDp = maxWidth / tabs.size
        val tabWidthPx = totalWidthPx / tabs.size

        // Draggable crystal-clear magnifying Liquid Lens Thumb
        val lensOffsetDp = tabWidthDp * thumbPos.value
        val stretchX = lerp(1f, 1.12f, liftProgress) + (abs(dragVelocity) * 0.08f).coerceAtMost(0.16f)
        val squashY = lerp(1f, 1.08f, liftProgress) - (abs(dragVelocity) * 0.04f).coerceAtMost(0.08f)

        Box(
            modifier = Modifier
                .offset(x = lensOffsetDp)
                .width(tabWidthDp)
                .fillMaxHeight()
                .graphicsLayer {
                    scaleX = stretchX
                    scaleY = squashY
                }
                .liquidGlass(
                    backdrop = pageBackdrop,
                    shape = RoundedCornerShape(50),
                    config = LiquidGlassConfig(
                        // Pure crystal optical lens (0dp blur while dragging, 1.5dp at rest -> visibly bends & disperses!)
                        blurRadius = lerp(1.5f, 0f, liftProgress).dp,
                        refractionHeight = lerp(14f, 20f, liftProgress).dp,
                        refractionAmount = lerp(20f, 34f, liftProgress).dp,
                        vibrancySaturation = 1.7f,
                        surfaceTint = if (colors.isDark) {
                            Color.White.copy(alpha = lerp(0.14f, 0.07f, liftProgress))
                        } else {
                            Color.White.copy(alpha = lerp(0.45f, 0.22f, liftProgress))
                        },
                        elevation = lerp(4f, 12f, liftProgress).dp,
                        rimWidth = 1.25.dp,
                        dispersionBoost = lerp(1.4f, 2.2f, liftProgress),
                    ),
                    isDark = colors.isDark,
                    rimColor = colors.glassRimTop,
                    shadowColor = colors.shadowColor,
                ),
        )

        // Interactive Tabs Layer (tap OR smooth drag)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .pointerInput(tabs.size, tabWidthPx) {
                    detectHorizontalDragGestures(
                        onDragStart = {
                            isDragging = true
                            dragVelocity = 0f
                        },
                        onHorizontalDrag = { _, dragAmount ->
                            dragVelocity = (dragAmount / 24f).coerceIn(-2f, 2f)
                            val next = (thumbPos.value + dragAmount / tabWidthPx)
                                .coerceIn(0f, (tabs.size - 1).toFloat())
                            scope.launch { thumbPos.snapTo(next) }
                        },
                        onDragEnd = {
                            isDragging = false
                            dragVelocity = 0f
                            val snapped = thumbPos.value.roundToInt().coerceIn(0, tabs.size - 1)
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelect(snapped)
                            scope.launch {
                                thumbPos.animateTo(
                                    snapped.toFloat(),
                                    spring(dampingRatio = 0.68f, stiffness = 360f),
                                )
                            }
                        },
                        onDragCancel = {
                            isDragging = false
                            dragVelocity = 0f
                            scope.launch {
                                thumbPos.animateTo(
                                    selectedIndex.toFloat(),
                                    spring(dampingRatio = 0.72f, stiffness = 360f),
                                )
                            }
                        },
                    )
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEachIndexed { index, tab ->
                val proximity = (1f - abs(thumbPos.value - index)).coerceIn(0f, 1f)
                val iconScale = lerp(0.95f, 1.12f, proximity)
                val tint = if (proximity > 0.5f) colors.accentCyan else colors.textMuted
                val labelColor = if (proximity > 0.5f) colors.textPrimary else colors.textMuted

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(50))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {
                                if (index != selectedIndex) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelect(index)
                                }
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.graphicsLayer {
                            scaleX = iconScale
                            scaleY = iconScale
                        },
                    ) {
                        Box {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.label,
                                tint = tint,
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
                                fontWeight = if (proximity > 0.5f) FontWeight.SemiBold else FontWeight.Medium,
                                fontSize = 10.5.sp,
                            ),
                            color = labelColor,
                        )
                    }
                }
            }
        }
    }
}
