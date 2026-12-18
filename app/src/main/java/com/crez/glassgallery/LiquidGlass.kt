package com.crez.glassgallery

import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.IntSize
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.haze

/**
 * The single source of "what is behind the glass".
 * Android 13+: the content is recorded into [layer] and re-drawn through an AGSL refraction shader.
 * Android 11-12: the same content is fed to Haze (blur only).
 * One backdrop per visual root (gallery, viewer); every glass surface under it shares it.
 */
@Stable
class GlassBackdrop(val haze: HazeState, val layer: GraphicsLayer) {
    var origin by mutableStateOf(Offset.Zero)
}

@Composable
fun rememberGlassBackdrop(): GlassBackdrop {
    val layer = rememberGraphicsLayer()
    return remember { GlassBackdrop(HazeState(), layer) }
}

val refractionSupported: Boolean get() = Build.VERSION.SDK_INT >= 33

/** Marks the content that glass surfaces should see through themselves. */
@Composable
fun Modifier.glassSource(bd: GlassBackdrop): Modifier {
    if (!refractionSupported) return this.haze(bd.haze)
    val bg = LocalPalette.current.bg
    return this
        .onGloballyPositioned { bd.origin = it.positionInRoot() }
        .drawWithContent {
            bd.layer.record(this, layoutDirection, IntSize(size.width.toInt(), size.height.toInt())) {
                drawRect(bg)
                this@drawWithContent.drawContent()
            }
            drawLayer(bd.layer)
        }
}

@Suppress("unused")
private fun DrawScope.unused() = Unit
