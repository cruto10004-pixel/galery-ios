package com.crez.glassgallery

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBackIosNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.haze

sealed class Entry(val key: String) {
    class Header(val title: String, k: String, val big: Boolean) : Entry("h:$k")
    class Photo(val item: MediaItem, val index: Int) : Entry("p:${item.id}")
}

/** mode: 0 Years, 1 Months, 2 Days, 3 All */
fun buildEntries(items: List<MediaItem>, mode: Int): List<Entry> {
    if (mode == 3) return items.mapIndexed { i, m -> Entry.Photo(m, i) }
    val out = ArrayList<Entry>()
    val limit = when (mode) { 0 -> 15; 1 -> 12; else -> Int.MAX_VALUE }
    var cur: String? = null
    var n = 0
    items.forEachIndexed { i, m ->
        val d = m.date()
        val k = when (mode) { 0 -> "${d.year}"; 1 -> "${d.year}-${d.monthValue}"; else -> d.toString() }
        if (k != cur) {
            cur = k; n = 0
            val t = when (mode) { 0 -> Fmt.year(m); 1 -> Fmt.month(m); else -> Fmt.day(m) }
            out.add(Entry.Header(t, k, mode == 0))
        }
        if (n++ < limit) out.add(Entry.Photo(m, i))
    }
    return out
}

@Composable
fun ScreenFrame(
    hz: GlassBackdrop,
    header: @Composable ColumnScope.() -> Unit,
    content: @Composable (PaddingValues) -> Unit,
) {
    val p = LocalPalette.current
    val density = LocalDensity.current
    var headerPx by remember { mutableIntStateOf(0) }
    val pad = PaddingValues(
        top = with(density) { headerPx.toDp() },
        bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 112.dp,
    )
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().glassSource(hz)) { content(pad) }
        Column(
            Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .onSizeChanged { headerPx = it.height }
                .background(
                    Brush.verticalGradient(
                        listOf(p.bg.copy(0.92f), p.bg.copy(0.60f), Color.Transparent)
                    )
                )
                .statusBarsPadding()
                .padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 20.dp),
            content = header,
        )
    }
}

@Composable
fun TitleRow(hz: GlassBackdrop, title: String, subtitle: String?, onBack: (() -> Unit)?) {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) {
            GlassCircleButton(hz, Icons.Filled.ArrowBackIosNew, "Back", onClick = onBack)
            Spacer(Modifier.width(10.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, color = p.fg, fontSize = 34.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) Text(subtitle, color = p.sub, fontSize = 13.sp)
        }
        GlassCircleButton(hz, Icons.Filled.MoreHoriz, "More") { }
    }
}

@Composable
fun Thumb(item: MediaItem, fav: Boolean, onClick: () -> Unit) {
    val p = LocalPalette.current
    Box(
        Modifier
            .aspectRatio(1f)
            .bouncy(0.93f, onClick = onClick)
            .background(p.sub.copy(alpha = 0.12f))
    ) {
        AsyncImage(
            model = item.uri, contentDescription = null,
            contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(),
        )
        if (item.isVideo) {
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(4.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.Black.copy(0.45f))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) { Text(Fmt.dur(item.durationMs), color = Color.White, fontSize = 11.sp) }
        }
        if (fav) {
            Icon(
                Icons.Filled.Favorite, null, tint = Color.White,
                modifier = Modifier.align(Alignment.BottomStart).padding(5.dp).size(14.dp),
            )
        }
    }
}

@Composable
fun GridScreen(
    hz: GlassBackdrop,
    all: List<MediaItem>,
    entries: List<Entry>,
    cols: Int,
    favs: Set<Long>,
    emptyText: String,
    resetKey: Any,
    onOpen: (List<MediaItem>, Int) -> Unit,
    header: @Composable ColumnScope.() -> Unit,
) {
    val p = LocalPalette.current
    val gs = rememberLazyGridState()
    LaunchedEffect(resetKey) { gs.scrollToItem(0) }
    ScreenFrame(hz, header) { pad ->
        LazyVerticalGrid(
            columns = GridCells.Fixed(cols),
            state = gs,
            modifier = Modifier.fillMaxSize(),
            contentPadding = pad,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            items(
                entries,
                key = { it.key },
                span = { e -> if (e is Entry.Header) GridItemSpan(maxLineSpan) else GridItemSpan(1) },
            ) { e ->
                when (e) {
                    is Entry.Header -> Text(
                        e.title, color = p.fg,
                        fontSize = if (e.big) 24.sp else 17.sp,
                        fontWeight = if (e.big) FontWeight.Bold else FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 16.dp, bottom = 6.dp),
                    )
                    is Entry.Photo -> Thumb(e.item, e.item.id in favs) { onOpen(all, e.index) }
                }
            }
        }
        if (entries.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(emptyText, color = p.sub, fontSize = 16.sp)
            }
        }
    }
}

@Composable
fun LibraryScreen(
    hz: GlassBackdrop,
    title: String,
    items: List<MediaItem>,
    favs: Set<Long>,
    segments: Boolean,
    onBack: (() -> Unit)?,
    onOpen: (List<MediaItem>, Int) -> Unit,
) {
    var seg by rememberSaveable { mutableIntStateOf(3) }
    val mode = if (segments) seg else 3
    val entries = remember(items, mode) { buildEntries(items, mode) }
    val cols = when (mode) { 0 -> 5; 1 -> 4; else -> 3 }
    val photos = items.count { !it.isVideo }
    val videos = items.size - photos
    GridScreen(hz, items, entries, cols, favs, "No photos or videos", mode, onOpen) {
        TitleRow(hz, title, "$photos Photos, $videos Videos", onBack)
        if (segments) {
            Spacer(Modifier.height(10.dp))
            GlassSegmented(hz, listOf("Years", "Months", "Days", "All"), seg) { seg = it }
        }
    }
}

@Composable
fun AlbumsScreen(hz: GlassBackdrop, albums: List<Album>, onPick: (String) -> Unit) {
    val p = LocalPalette.current
    ScreenFrame(hz, header = { TitleRow(hz, "Albums", "${albums.size} Albums", null) }) { pad ->
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp, end = 16.dp,
                top = pad.calculateTopPadding(), bottom = pad.calculateBottomPadding(),
            ),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            items(albums, key = { it.name }) { a ->
                Column(Modifier.bouncy(0.94f) { onPick(a.name) }) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(18.dp))
                            .background(p.sub.copy(alpha = 0.12f))
                    ) {
                        a.items.firstOrNull()?.let {
                            AsyncImage(
                                model = it.uri, contentDescription = null,
                                contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                    Text(
                        a.name, color = p.fg, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 6.dp, start = 4.dp),
                    )
                    Text("${a.items.size}", color = p.sub, fontSize = 13.sp, modifier = Modifier.padding(start = 4.dp))
                }
            }
        }
    }
}

@Composable
fun SearchScreen(
    hz: GlassBackdrop,
    items: List<MediaItem>,
    favs: Set<Long>,
    onOpen: (List<MediaItem>, Int) -> Unit,
) {
    val p = LocalPalette.current
    var q by rememberSaveable { mutableStateOf("") }
    val hay = remember(items) {
        items.map {
            it to "${it.name} ${it.bucket} ${if (it.isVideo) "video videos" else "photo photos"} ${Fmt.month(it)}".lowercase()
        }
    }
    val res = remember(hay, q) {
        val t = q.trim().lowercase()
        if (t.isEmpty()) emptyList() else hay.filter { t in it.second }.map { it.first }
    }
    val entries = remember(res) { buildEntries(res, 3) }
    val empty = if (q.isBlank()) "Search by name, album, month or type" else "No results"
    GridScreen(hz, res, entries, 3, favs, empty, q, onOpen) {
        Text("Search", color = p.fg, fontSize = 34.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .height(48.dp)
                .glass(hz, RoundedCornerShape(50))
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Search, null, tint = p.sub, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Box(Modifier.weight(1f)) {
                if (q.isEmpty()) Text("Photos, albums, months", color = p.sub, fontSize = 16.sp)
                BasicTextField(
                    value = q, onValueChange = { q = it }, singleLine = true,
                    textStyle = TextStyle(color = p.fg, fontSize = 16.sp),
                    cursorBrush = SolidColor(Accent),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (q.isNotEmpty()) {
                Icon(
                    Icons.Filled.Close, "Clear", tint = p.sub,
                    modifier = Modifier.size(20.dp).bouncy(0.7f) { q = "" },
                )
            }
        }
    }
}
