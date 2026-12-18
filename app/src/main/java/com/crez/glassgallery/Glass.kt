package com.crez.glassgallery

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import dev.chrisbanes.haze.HazeTint
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt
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

/** Liquid glass surface: clear (barely blurred) backdrop, bright specular rim, soft depth shadow. */
@Composable
fun Modifier.glass(hz: HazeState, shape: Shape): Modifier {
    val p = LocalPalette.current
    val style = HazeDefaults.style(
        backgroundColor = p.glassBase,
        tint = HazeTint(p.glassBase.copy(alpha = if (p.dark) 0.16f else 0.08f)),
        blurRadius = 7.dp,
        noiseFactor = 0f,
    )
    val a = if (p.dark) 1f else 1.4f
    return this
        .shadow(
            14.dp, shape,
            ambientColor = Color.Black.copy(0.18f),
            spotColor = Color.Black.copy(0.28f),
        )
        .hazeChild(state = hz, shape = shape, style = style)
        .background(
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(0.26f * a),
                    Color.White.copy(0.03f),
                    Color.White.copy(0.12f * a),
                )
            ),
            shape,
        )
        .border(
            1.2.dp,
            Brush.linearGradient(
                listOf(
                    Color.White.copy(0.95f),
                    Color.White.copy(0.10f),
                    Color.White.copy(0.15f),
                    Color.White.copy(0.70f),
                )
            ),
            shape,
        )
}

/** Press feedback: shrinks under the finger, springs back with an overshoot (a little pulse). */
fun Modifier.bouncy(
    pressedScale: Float = 0.86f,
    onHeld: ((Boolean) -> Unit)? = null,
    onClick: () -> Unit,
): Modifier = composed {
    val scale = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    val click by rememberUpdatedState(onClick)
    val held by rememberUpdatedState(onHeld)
    this
        .graphicsLayer { scaleX = scale.value; scaleY = scale.value }
        .semantics(mergeDescendants = true) { onClick { click(); true } }
        .pointerInput(Unit) {
            detectTapGestures(
                onPress = {
                    held?.invoke(true)
                    scope.launch { scale.animateTo(pressedScale, spring(0.55f, 800f)) }
                    tryAwaitRelease()
                    held?.invoke(false)
                    scope.launch { scale.animateTo(1f, spring(0.28f, 380f)) }
                },
                onTap = { click() },
            )
        }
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
    var held by remember { mutableStateOf(false) }
    val glow by animateFloatAsState(if (held) 0.32f else 0f, spring(stiffness = 600f), label = "glow")
    Box(
        Modifier
            .size(size)
            .bouncy(0.82f, onHeld = { held = it }, onClick = onClick)
            .glass(hz, CircleShape)
            .clip(CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.fillMaxSize().background(Color.White.copy(glow)))
        Icon(icon, desc, tint = tint ?: p.fg, modifier = Modifier.size(size * 0.46f))
    }
}

/**
 * Glass pill with a liquid "bubble" selector. Tap a cell, or grab the bubble and drag it:
 * it follows the finger, stretches while moving, inflates while held and springs into place.
 */
@Composable
fun GlassSwitcher(
    hz: HazeState,
    count: Int,
    selected: Int,
    onSelect: (Int) -> Unit,
    height: Dp,
    pad: Dp,
    modifier: Modifier = Modifier,
    content: @Composable (index: Int, active: Boolean) -> Unit,
) {
    val p = LocalPalette.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val pos = remember { Animatable(selected.toFloat()) }
    var held by remember { mutableStateOf(false) }
    var dragging by remember { mutableStateOf(false) }
    var widthPx by remember { mutableIntStateOf(0) }
    val padPx = with(density) { pad.toPx() }
    val cellPx = if (widthPx > 0) (widthPx - 2 * padPx) / count else 1f
    val shape = RoundedCornerShape(50)
    val onSel by rememberUpdatedState(onSelect)

    LaunchedEffect(selected) {
        if (!dragging) pos.animateTo(selected.toFloat(), spring(0.55f, 380f))
    }
    val inflate by animateFloatAsState(if (held) 1.12f else 1f, spring(0.45f, 500f), label = "inflate")
    val stretch = min(abs(pos.value - selected), 2f) * 0.2f
    val near = pos.value.roundToInt().coerceIn(0, count - 1)

    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .glass(hz, shape)
            .onSizeChanged { widthPx = it.width }
            .pointerInput(count, cellPx) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    held = true
                    try {
                        val slop = awaitHorizontalTouchSlopOrCancellation(down.id) { c, _ -> c.consume() }
                        if (slop != null) {
                            dragging = true
                            var cur = pos.value
                            horizontalDrag(slop.id) { c ->
                                cur = (cur + c.positionChange().x / cellPx).coerceIn(0f, (count - 1).toFloat())
                                scope.launch { pos.snapTo(cur) }
                                c.consume()
                            }
                            val target = cur.roundToInt().coerceIn(0, count - 1)
                            dragging = false
                            onSel(target)
                            scope.launch { pos.animateTo(target.toFloat(), spring(0.5f, 360f)) }
                        } else {
                            val i = ((down.position.x - padPx) / cellPx).toInt().coerceIn(0, count - 1)
                            onSel(i)
                            scope.launch { pos.animateTo(i.toFloat(), spring(0.5f, 360f)) }
                        }
                    } finally {
                        dragging = false
                        held = false
                    }
                }
            },
    ) {
        Box(
            Modifier
                .offset { IntOffset((padPx + pos.value * cellPx).roundToInt(), padPx.roundToInt()) }
                .size(width = with(density) { cellPx.toDp() }, height = height - pad * 2)
                .graphicsLayer {
                    scaleX = inflate * (1f + stretch)
                    scaleY = inflate * (1f - stretch * 0.35f)
                }
                .clip(shape)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(if (p.dark) 0.34f else 0.95f),
                            Color.White.copy(if (p.dark) 0.14f else 0.55f),
                        )
                    )
                )
                .border(
                    1.dp,
                    Brush.linearGradient(listOf(Color.White.copy(0.9f), Color.White.copy(0.15f), Color.White.copy(0.6f))),
                    shape,
                )
        )
        Row(Modifier.fillMaxSize().padding(pad)) {
            repeat(count) { i ->
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    content(i, near == i)
                }
            }
        }
    }
}

@Composable
fun GlassSegmented(hz: HazeState, labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val p = LocalPalette.current
    GlassSwitcher(hz, labels.size, selected, onSelect, height = 44.dp, pad = 4.dp) { i, active ->
        Text(
            labels[i], color = p.fg, fontSize = 14.sp,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
        )
    }
}

@Composable
fun GlassTabBar(hz: HazeState, tab: Int, onTab: (Int) -> Unit, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val tabs = listOf(
        "Library" to Icons.Filled.PhotoLibrary,
        "Albums" to Icons.Filled.Collections,
        "Search" to Icons.Filled.Search,
    )
    GlassSwitcher(hz, tabs.size, tab, onTab, height = 70.dp, pad = 5.dp, modifier = modifier) { i, active ->
        val (label, icon) = tabs[i]
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, label, tint = if (active) Accent else p.sub, modifier = Modifier.size(24.dp))
            Text(
                label, fontSize = 11.sp, fontWeight = FontWeight.Medium,
                color = if (active) Accent else p.sub,
            )
        }
    }
}
