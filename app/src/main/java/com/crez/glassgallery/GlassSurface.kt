package com.crez.glassgallery

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeDefaults
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeChild
import kotlin.math.roundToInt

/**
 * Liquid glass surface.
 * Android 13+: backdrop is blurred, refracted at the rim (AGSL), dispersed and saturated.
 * Older: Haze blur with the same overlay. [glow] and [light] are read in the draw phase, so animating them is free.
 */
@Composable
fun Modifier.glass(
    hz: GlassBackdrop,
    shape: Shape,
    elevation: Dp = 16.dp,
    glow: () -> Float = { 0f },
    light: () -> Float = { 0.25f },
): Modifier {
    val p = LocalPalette.current
    val g = p.glass
    val base = this.shadow(
        elevation, shape, clip = false,
        ambientColor = Color.Black.copy(0.18f),
        spotColor = Color.Black.copy(0.30f),
    )
    return if (refractionSupported) base.refractive(hz, shape, g, glow, light)
    else base.hazeGlass(hz, shape, p, glow, light)
}

@Composable
private fun Modifier.hazeGlass(
    hz: GlassBackdrop, shape: Shape, p: Palette, glow: () -> Float, light: () -> Float,
): Modifier {
    val style = HazeDefaults.style(
        backgroundColor = p.glassBase,
        tint = HazeTint(p.glassBase.copy(alpha = if (p.dark) 0.16f else 0.08f)),
        blurRadius = p.glass.blur + 2.dp,
        noiseFactor = 0f,
    )
    return this
        .hazeChild(state = hz.haze, shape = shape, style = style)
        .drawBehind {
            drawGlassOverlay(shape.createOutline(size, layoutDirection, this), p.glass, glow(), light())
        }
}

@Composable
private fun Modifier.refractive(
    hz: GlassBackdrop, shape: Shape, g: GlassParams, glow: () -> Float, light: () -> Float,
): Modifier {
    val layer = rememberGraphicsLayer()
    val fx = remember { RefractionFx() }
    var pos by remember { mutableStateOf(Offset.Zero) }
    val density = LocalDensity.current.density
    return this
        .onGloballyPositioned { pos = it.positionInRoot() }
        .drawBehind {
            val w = size.width.roundToInt()
            val h = size.height.roundToInt()
            if (w <= 0 || h <= 0) return@drawBehind
            val outline = shape.createOutline(size, layoutDirection, this)
            val r = cornerOf(outline)
            val src = hz.layer
            if (src.size != IntSize.Zero) {
                layer.record(this, layoutDirection, IntSize(w, h)) {
                    translate(hz.origin.x - pos.x, hz.origin.y - pos.y) { drawLayer(src) }
                }
                layer.renderEffect = fx.effect(size.width, size.height, r, g, density)
                layer.setRoundRectOutline(Offset.Zero, size, r)
                layer.clip = true
                drawLayer(layer)
            }
            drawGlassOverlay(outline, g, glow(), light())
        }
}
