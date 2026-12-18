package com.crez.glassgallery

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Physical-ish parameters of the glass material; different for light and dark themes. */
@Immutable
data class GlassParams(
    val blur: Dp,           // backdrop blur radius
    val refraction: Dp,     // max displacement of the backdrop at the very edge
    val bezel: Dp,          // width of the refracting rim
    val dispersion: Float,  // chromatic split at the rim
    val saturation: Float,  // backdrop saturation boost
    val tint: Color,        // body tint
    val rim: Float,         // rim highlight strength
    val specular: Float,    // base strength of the soft specular glow
    val innerLight: Float,  // inner edge light (lit side)
    val innerShadow: Float, // inner edge shadow (far side)
)

val DarkGlass = GlassParams(
    blur = 5.dp, refraction = 18.dp, bezel = 20.dp, dispersion = 0.07f, saturation = 1.35f,
    tint = Color(0x2E1C1C1E), rim = 0.9f, specular = 0.20f, innerLight = 0.30f, innerShadow = 0.34f,
)
val LightGlass = GlassParams(
    blur = 7.dp, refraction = 16.dp, bezel = 18.dp, dispersion = 0.05f, saturation = 1.55f,
    tint = Color(0x2EFFFFFF), rim = 1.0f, specular = 0.42f, innerLight = 0.55f, innerShadow = 0.12f,
)

@Immutable
data class Palette(
    val dark: Boolean, val bg: Color, val fg: Color, val sub: Color, val glassBase: Color,
    val glass: GlassParams,
)

val DarkPalette = Palette(true, Color.Black, Color.White, Color(0x99EBEBF5), Color(0xFF1C1C1E), DarkGlass)
val LightPalette = Palette(false, Color.White, Color.Black, Color(0x993C3C43), Color(0xFFF2F2F7), LightGlass)
val LocalPalette = staticCompositionLocalOf { DarkPalette }
val Accent = Color(0xFF0A84FF)

@Composable
fun GlassTheme(content: @Composable () -> Unit) {
    val p = if (isSystemInDarkTheme()) DarkPalette else LightPalette
    CompositionLocalProvider(LocalPalette provides p, content = content)
}
