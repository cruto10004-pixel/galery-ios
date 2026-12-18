package com.crez.glassgallery

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun GlassCircleButton(
    hz: GlassBackdrop,
    icon: ImageVector,
    desc: String,
    size: Dp = 44.dp,
    tint: Color? = null,
    onClick: () -> Unit,
) {
    val p = LocalPalette.current
    var held by remember { mutableStateOf(false) }
    val glow by animateFloatAsState(if (held) 1f else 0f, GlassSprings.glow(), label = "glow")
    Box(
        Modifier
            .size(size)
            .bouncy(0.82f, onHeld = { held = it }, onClick = onClick)
            .glass(hz, CircleShape, elevation = 12.dp, glow = { glow }),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, desc, tint = tint ?: p.fg, modifier = Modifier.size(size * 0.46f))
    }
}

/** Glass popup menu that opens from the top-right corner; tapping outside dismisses it. */
@Composable
fun BoxScope.GlassMenu(
    hz: GlassBackdrop,
    visible: Boolean,
    topPadding: Dp,
    onDismiss: () -> Unit,
    items: List<Pair<String, () -> Unit>>,
) {
    val p = LocalPalette.current
    if (visible) {
        Box(
            Modifier
                .fillMaxSize()
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onDismiss() }
        )
    }
    AnimatedVisibility(
        visible,
        Modifier.align(Alignment.TopEnd).padding(top = topPadding, end = 16.dp),
        enter = scaleIn(spring(0.7f, 450f), transformOrigin = TransformOrigin(1f, 0f)) + fadeIn(),
        exit = scaleOut(transformOrigin = TransformOrigin(1f, 0f)) + fadeOut(),
    ) {
        Column(
            Modifier
                .width(220.dp)
                .glass(hz, RoundedCornerShape(24.dp), elevation = 20.dp)
                .padding(vertical = 8.dp),
        ) {
            items.forEach { (label, action) ->
                Box(
                    Modifier
                        .fillMaxWidth()
                        .bouncy(0.96f) { action(); onDismiss() }
                        .padding(horizontal = 18.dp, vertical = 13.dp)
                ) { Text(label, color = p.fg, fontSize = 16.sp, fontWeight = FontWeight.Medium) }
            }
        }
    }
}

@Suppress("unused")
private val unusedClip = Modifier.clip(CircleShape)
