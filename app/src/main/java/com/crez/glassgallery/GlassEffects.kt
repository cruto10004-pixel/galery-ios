package com.crez.glassgallery

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import androidx.annotation.RequiresApi
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.dp
import kotlin.math.max

/**
 * Refraction of a rounded-rect lens: near the rim the backdrop is pulled inward (convex glass),
 * with a small per-channel offset (dispersion), saturation boost and body tint.
 */
private const val GLASS_AGSL = """
uniform shader content;
uniform float2 size;
uniform float radius;
uniform float bezel;
uniform float refr;
uniform float disp;
uniform float sat;
uniform float4 tint;

float sdRR(float2 p, float2 hs, float r) {
    float2 q = abs(p) - hs + float2(r);
    return min(max(q.x, q.y), 0.0) + length(max(q, float2(0.0))) - r;
}

half4 main(float2 c) {
    float2 hs = size * 0.5;
    float2 p = c - hs;
    float sd = sdRR(p, hs, radius);
    float t = clamp(1.0 + sd / bezel, 0.0, 1.0);
    float2 g = float2(
        sdRR(p + float2(1.0, 0.0), hs, radius) - sdRR(p - float2(1.0, 0.0), hs, radius),
        sdRR(p + float2(0.0, 1.0), hs, radius) - sdRR(p - float2(0.0, 1.0), hs, radius));
    float2 n = g / max(length(g), 0.0001);
    float2 off = -n * (refr * t * t);
    half r = content.eval(c + off * (1.0 + disp)).r;
    half gr = content.eval(c + off).g;
    half b = content.eval(c + off * (1.0 - disp)).b;
    half3 col = half3(r, gr, b);
    half l = dot(col, half3(0.299, 0.587, 0.114));
    col = mix(half3(l), col, half(sat));
    col = mix(col, half3(tint.rgb), half(tint.a));
    return half4(col, 1.0);
}
"""

/** Caches the RenderEffect for a given surface so it is not rebuilt on every frame. */
@RequiresApi(33)
class RefractionFx {
    private val shader = RuntimeShader(GLASS_AGSL)
    private var key: List<Any>? = null
    private var effect: androidx.compose.ui.graphics.RenderEffect? = null

    fun effect(w: Float, h: Float, radius: Float, g: GlassParams, density: Float): androidx.compose.ui.graphics.RenderEffect {
        val k = listOf(w, h, radius, g, density)
        if (k != key || effect == null) {
            shader.setFloatUniform("size", w, h)
            shader.setFloatUniform("radius", radius)
            shader.setFloatUniform("bezel", g.bezel.value * density)
            shader.setFloatUniform("refr", g.refraction.value * density)
            shader.setFloatUniform("disp", g.dispersion)
            shader.setFloatUniform("sat", g.saturation)
            shader.setFloatUniform("tint", g.tint.red, g.tint.green, g.tint.blue, g.tint.alpha)
            val blurPx = g.blur.value * density
            val blur = RenderEffect.createBlurEffect(blurPx, blurPx, Shader.TileMode.CLAMP)
            val refr = RenderEffect.createRuntimeShaderEffect(shader, "content")
            effect = RenderEffect.createChainEffect(refr, blur).asComposeRenderEffect()
            key = k
        }
        return effect!!
    }
}

fun cornerOf(outline: Outline): Float = when (outline) {
    is Outline.Rounded -> outline.roundRect.topLeftCornerRadius.x
    else -> 0f
}

fun Outline.toPath(): Path = when (this) {
    is Outline.Rectangle -> Path().apply { addRect(rect) }
    is Outline.Rounded -> Path().apply { addRoundRect(roundRect) }
    is Outline.Generic -> path
}

/**
 * Everything drawn on top of the refracted backdrop: body sheen, inner edge light/shadow (volume),
 * dynamic specular glow and the rim. [glow] (0..1) is press/focus energy, [light] (0..1) moves the highlight.
 */
fun DrawScope.drawGlassOverlay(outline: Outline, g: GlassParams, glow: Float, light: Float) {
    val path = outline.toPath()
    val w = size.width
    val h = size.height
    val edge = 12.dp.toPx()
    clipPath(path) {
        drawRect(
            Brush.verticalGradient(
                0f to Color.White.copy(0.12f + 0.10f * glow),
                0.45f to Color.Transparent,
                1f to Color.White.copy(0.05f),
            )
        )
        drawPath(
            path,
            Brush.linearGradient(
                0f to Color.White.copy(g.innerLight),
                0.45f to Color.Transparent,
                1f to Color.Black.copy(g.innerShadow),
                start = Offset(0f, 0f), end = Offset(w, h),
            ),
            style = Stroke(width = edge * 2),
        )
        drawRect(
            Brush.radialGradient(
                listOf(Color.White.copy((g.specular + 0.35f * glow).coerceAtMost(0.9f)), Color.Transparent),
                center = Offset(w * light, 0f),
                radius = max(w, h) * 0.65f,
            )
        )
    }
    drawPath(
        path,
        Brush.linearGradient(
            listOf(
                Color.White.copy(0.95f * g.rim),
                Color.White.copy(0.08f),
                Color.White.copy(0.12f),
                Color.White.copy(0.70f * g.rim),
            ),
            start = Offset(w * light * 0.6f, 0f), end = Offset(w * (1.2f - light * 0.6f), h),
        ),
        style = Stroke(width = 1.3.dp.toPx()),
    )
}

@Suppress("unused")
private val unusedCorner = CornerRadius.Zero
