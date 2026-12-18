package com.crez.glassgallery

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.launch

/** Shared spring specs so every glass element moves with the same "feel". */
object GlassSprings {
    fun press() = spring<Float>(dampingRatio = 0.55f, stiffness = 800f)
    fun release() = spring<Float>(dampingRatio = 0.28f, stiffness = 380f)
    fun bubble() = spring<Float>(dampingRatio = 0.5f, stiffness = 360f)
    fun inflate() = spring<Float>(dampingRatio = 0.45f, stiffness = 500f)
    fun glow() = spring<Float>(dampingRatio = 1f, stiffness = 500f)
    fun panel() = spring<Float>(dampingRatio = 0.75f, stiffness = 420f)
}

/** Press feedback: shrinks under the finger, springs back with an overshoot (a small pulse). */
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
                    scope.launch { scale.animateTo(pressedScale, GlassSprings.press()) }
                    tryAwaitRelease()
                    held?.invoke(false)
                    scope.launch { scale.animateTo(1f, GlassSprings.release()) }
                },
                onTap = { click() },
            )
        }
}
