package com.crez.glassgallery

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBackIosNew
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.haze

@Composable
fun Viewer(
    list: List<MediaItem>,
    start: Int,
    favs: Set<Long>,
    onFav: (MediaItem) -> Unit,
    onShare: (MediaItem) -> Unit,
    onDelete: (MediaItem) -> Unit,
    onPlay: (MediaItem) -> Unit,
    onClose: () -> Unit,
) {
    CompositionLocalProvider(LocalPalette provides DarkPalette) {
        val p = LocalPalette.current
        val hz = rememberGlassBackdrop()
        val pager = rememberPagerState(initialPage = start.coerceIn(0, list.lastIndex)) { list.size }
        var bars by remember { mutableStateOf(true) }
        var info by remember { mutableStateOf(false) }
        val anim = remember { Animatable(0f) }
        LaunchedEffect(Unit) { anim.animateTo(1f, tween(240)) }
        val scope = rememberCoroutineScope()
        val close: () -> Unit = { scope.launch { anim.animateTo(0f, tween(180)); onClose() } }
        BackHandler { if (info) info = false else close() }
        val cur = list[pager.currentPage.coerceIn(0, list.lastIndex)]
        val navPad = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = anim.value
                    val s = 0.94f + 0.06f * anim.value
                    scaleX = s; scaleY = s
                }
                .background(Color.Black)
        ) {
            Box(Modifier.fillMaxSize().glassSource(hz)) {
                HorizontalPager(
                    state = pager,
                    modifier = Modifier.fillMaxSize(),
                    pageSpacing = 12.dp,
                    key = { list[it].id },
                ) { i ->
                    ZoomPage(
                        list[i], current = pager.currentPage == i,
                        onTap = { bars = !bars }, onPlay = { onPlay(list[i]) },
                    )
                }
            }

            AnimatedVisibility(
                bars, Modifier.align(Alignment.TopCenter),
                enter = fadeIn() + slideInVertically(spring(0.8f, 400f)) { -it / 2 },
                exit = fadeOut() + slideOutVertically { -it / 2 },
            ) {
                Row(
                    Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GlassCircleButton(hz, Icons.Filled.ArrowBackIosNew, "Back", onClick = close)
                    Spacer(Modifier.weight(1f))
                    Column(
                        Modifier
                            .glass(hz, RoundedCornerShape(50))
                            .padding(horizontal = 22.dp, vertical = 7.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(Fmt.full(cur), color = p.fg, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Text(Fmt.time(cur), color = p.sub, fontSize = 12.sp)
                    }
                    Spacer(Modifier.weight(1f))
                    Spacer(Modifier.size(44.dp))
                }
            }

            AnimatedVisibility(
                bars, Modifier.align(Alignment.BottomCenter),
                enter = fadeIn() + slideInVertically(spring(0.8f, 400f)) { it / 2 } + scaleIn(spring(0.8f, 400f), initialScale = 0.92f),
                exit = fadeOut() + slideOutVertically { it / 2 } + scaleOut(targetScale = 0.92f),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    AnimatedVisibility(
                        info,
                        enter = fadeIn() + expandVertically(spring(0.8f, 400f)),
                        exit = fadeOut() + shrinkVertically(),
                    ) { InfoCard(hz, cur) }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(start = 36.dp, end = 36.dp, bottom = navPad + 16.dp, top = 12.dp)
                            .height(60.dp)
                            .glass(hz, RoundedCornerShape(30.dp)),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BarIcon(Icons.Filled.Share, "Share") { onShare(cur) }
                        val fav = cur.id in favs
                        BarIcon(
                            if (fav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                            "Favorite", if (fav) Color(0xFFFF375F) else p.fg, pulse = fav,
                        ) { onFav(cur) }
                        BarIcon(Icons.Filled.Info, "Info") { info = !info }
                        BarIcon(Icons.Filled.Delete, "Delete") { onDelete(cur) }
                    }
                }
            }
        }
    }
}

@Composable
private fun BarIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    desc: String,
    tint: Color = LocalPalette.current.fg,
    pulse: Boolean = false,
    onClick: () -> Unit,
) {
    val pop = remember { Animatable(1f) }
    LaunchedEffect(pulse) {
        if (pulse) { pop.snapTo(0.55f); pop.animateTo(1f, spring(0.25f, 260f)) }
    }
    Box(
        Modifier.size(48.dp).bouncy(0.78f, onClick = onClick).clip(CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon, desc, tint = tint,
            modifier = Modifier.size(24.dp).graphicsLayer { scaleX = pop.value; scaleY = pop.value },
        )
    }
}

@Composable
private fun InfoCard(hz: GlassBackdrop, m: MediaItem) {
    val p = LocalPalette.current
    Column(
        Modifier
            .padding(horizontal = 36.dp)
            .fillMaxWidth()
            .glass(hz, RoundedCornerShape(26.dp))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(m.name, color = p.fg, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        InfoRow("Date", "${Fmt.day(m)}, ${Fmt.time(m)}")
        if (m.width > 0) InfoRow("Size", "${m.width} × ${m.height}")
        InfoRow("File", Fmt.size(m.size))
        InfoRow("Album", m.bucket)
        if (m.isVideo) InfoRow("Duration", Fmt.dur(m.durationMs))
    }
}

@Composable
private fun InfoRow(k: String, v: String) {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth()) {
        Text(k, color = p.sub, fontSize = 13.sp, modifier = Modifier.width(72.dp))
        Text(v, color = p.fg, fontSize = 13.sp)
    }
}

@Composable
private fun ZoomPage(item: MediaItem, current: Boolean, onTap: () -> Unit, onPlay: () -> Unit) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var size by remember { mutableStateOf(IntSize.Zero) }

    // A page that is no longer current always comes back unzoomed.
    LaunchedEffect(current) { if (!current) { scale = 1f; offset = Offset.Zero } }

    fun clamp(o: Offset, s: Float): Offset {
        val mx = size.width * (s - 1f) / 2f
        val my = size.height * (s - 1f) / 2f
        return Offset(o.x.coerceIn(-mx, mx), o.y.coerceIn(-my, my))
    }

    Box(
        Modifier
            .fillMaxSize()
            .onSizeChanged { size = it }
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { onTap() },
                    onDoubleTap = { tap ->
                        if (scale > 1f) { scale = 1f; offset = Offset.Zero } else {
                            val ns = 2.5f
                            scale = ns
                            offset = clamp(
                                Offset((size.width / 2f - tap.x) * (ns - 1f), (size.height / 2f - tap.y) * (ns - 1f)), ns,
                            )
                        }
                    },
                )
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val ev = awaitPointerEvent(PointerEventPass.Main)
                        val multi = ev.changes.count { it.pressed } > 1
                        if (multi || scale > 1f) {
                            val z = ev.calculateZoom()
                            val pan = ev.calculatePan()
                            val ns = (scale * z).coerceIn(1f, 5f)
                            val target = if (ns <= 1f) Offset.Zero else offset + pan
                            val cl = if (ns <= 1f) Offset.Zero else clamp(target, ns)
                            // Single finger pushing against the image edge: hand the gesture to the pager.
                            val pagerTakesOver = !multi && ns > 1f &&
                                kotlin.math.abs(target.x - cl.x) > 0.5f && kotlin.math.abs(pan.x) > kotlin.math.abs(pan.y)
                            scale = ns
                            offset = cl
                            if (!pagerTakesOver) ev.changes.forEach { if (it.positionChanged()) it.consume() }
                        }
                    } while (ev.changes.any { it.pressed })
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        AsyncImage(
            model = item.uri, contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale; scaleY = scale
                    translationX = offset.x; translationY = offset.y
                },
        )
        if (item.isVideo) {
            Box(
                Modifier
                    .size(72.dp)
                    .bouncy(0.85f, onClick = onPlay)
                    .clip(CircleShape)
                    .background(Color.Black.copy(0.45f)),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.PlayArrow, "Play", tint = Color.White, modifier = Modifier.size(40.dp)) }
        }
    }
}
