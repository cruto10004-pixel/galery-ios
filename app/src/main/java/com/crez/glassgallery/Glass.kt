package com.crez.glassgallery

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.HazeDefaults
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeChild

@Immutable
data class Palette(val dark: Boolean, val bg: Color, val fg: Color, val sub: Color, val glassBase: Color)

val DarkPalette = Palette(true, Color.Black, Color.White, Color(0x99EBEBF5), Color(0xFF1C1C1E))
val LightPalette = Palette(false, Color.White, Color.Black, Color(0x993C3C43), Color(0xFFF2F2F7))
val LocalPalette = staticCompositionLocalOf { DarkPalette }
val Accent = Color(0xFF0A84FF)

@Composable
fun GlassTheme(content: @Composable () -> Unit) {
    val p = if (isSystemInDarkTheme()) DarkPalette else LightPalette
    CompositionLocalProvider(LocalPalette provides p, content = content)
}

/** Liquid glass surface: backdrop blur + vertical sheen + specular rim + drop shadow. */
@Composable
fun Modifier.glass(hz: HazeState, shape: Shape): Modifier {
    val p = LocalPalette.current
    val style = HazeDefaults.style(backgroundColor = p.glassBase, blurRadius = 28.dp)
    val top = if (p.dark) 0.20f else 0.60f
    val bot = if (p.dark) 0.06f else 0.28f
    return this
        .shadow(
            16.dp, shape,
            ambientColor = Color.Black.copy(0.25f),
            spotColor = Color.Black.copy(0.35f),
        )
        .hazeChild(state = hz, shape = shape, style = style)
        .background(
            Brush.verticalGradient(listOf(Color.White.copy(top), Color.White.copy(bot))),
            shape,
        )
        .border(
            0.9.dp,
            Brush.linearGradient(
                listOf(Color.White.copy(0.75f), Color.White.copy(0.06f), Color.White.copy(0.40f))
            ),
            shape,
        )
}

@Composable
fun GlassCircleButton(
    hz: HazeState,
    icon: ImageVector,
    desc: String,
    size: Dp = 44.dp,
    tint: Color? = null,
    onClick: () -> Unit,
) {
    val p = LocalPalette.current
    Box(
        Modifier
            .size(size)
            .glass(hz, CircleShape)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, desc, tint = tint ?: p.fg, modifier = Modifier.size(size * 0.46f))
    }
}

@Composable
fun GlassSegmented(hz: HazeState, labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(50)
    Row(
        Modifier
            .fillMaxWidth()
            .height(44.dp)
            .glass(hz, shape)
            .padding(4.dp)
    ) {
        labels.forEachIndexed { i, l ->
            val sel = i == selected
            val bg by animateColorAsState(
                if (sel) Color.White.copy(if (p.dark) 0.24f else 0.85f) else Color.Transparent,
                label = "seg",
            )
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(shape)
                    .background(bg)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { onSelect(i) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    l, color = p.fg, fontSize = 14.sp,
                    fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Medium,
                )
            }
        }
    }
}

@Composable
fun GlassTabBar(hz: HazeState, tab: Int, onTab: (Int) -> Unit, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(35.dp)
    val tabs = listOf(
        Triple("Library", Icons.Filled.PhotoLibrary, 0),
        Triple("Albums", Icons.Filled.Collections, 1),
        Triple("Search", Icons.Filled.Search, 2),
    )
    Row(
        modifier
            .fillMaxWidth()
            .height(70.dp)
            .glass(hz, shape)
            .padding(5.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        tabs.forEach { (label, icon, idx) ->
            val sel = tab == idx
            val bg by animateColorAsState(
                if (sel) Color.White.copy(if (p.dark) 0.20f else 0.80f) else Color.Transparent,
                label = "tab",
            )
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(30.dp))
                    .background(bg)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { onTab(idx) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(icon, label, tint = if (sel) Accent else p.sub, modifier = Modifier.size(24.dp))
                Text(
                    label, fontSize = 11.sp, fontWeight = FontWeight.Medium,
                    color = if (sel) Accent else p.sub,
                )
            }
        }
    }
}
