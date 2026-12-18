package com.crez.glassgallery

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/**
 * Glass pill with a liquid glass "bubble" selector. Tap a cell, or grab the bubble and drag:
 * it follows the finger, stretches along the motion, inflates (and magnifies the backdrop) while held,
 * and springs into the nearest cell on release.
 */
@Composable
fun GlassSwitcher(
    hz: GlassBackdrop,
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
        if (!dragging) pos.animateTo(selected.toFloat(), GlassSprings.bubble())
    }
    val inflate by animateFloatAsState(if (held) 1.14f else 1f, GlassSprings.inflate(), label = "inflate")
    val stretch = min(abs(pos.value - selected), 2f) * 0.2f
    val near = pos.value.roundToInt().coerceIn(0, count - 1)

    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .glass(hz, shape, light = { if (count > 1) pos.value / (count - 1) else 0.3f })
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
                            scope.launch { pos.animateTo(target.toFloat(), GlassSprings.bubble()) }
                        } else {
                            val i = ((down.position.x - padPx) / cellPx).toInt().coerceIn(0, count - 1)
                            onSel(i)
                            scope.launch { pos.animateTo(i.toFloat(), GlassSprings.bubble()) }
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
                .glass(
                    hz, shape, elevation = 6.dp,
                    glow = { ((inflate - 1f) / 0.14f).coerceIn(0f, 1f) },
                    light = { 0.3f },
                )
                .background(Color.White.copy(if (p.dark) 0.10f else 0.30f), shape)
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
fun GlassSegmented(hz: GlassBackdrop, labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val p = LocalPalette.current
    GlassSwitcher(hz, labels.size, selected, onSelect, height = 44.dp, pad = 4.dp) { i, active ->
        Text(
            labels[i], color = p.fg, fontSize = 14.sp,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
        )
    }
}

@Composable
fun GlassTabBar(hz: GlassBackdrop, tab: Int, onTab: (Int) -> Unit, modifier: Modifier = Modifier) {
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
