package com.crez.glassgallery

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import coil.Coil
import coil.ImageLoader
import coil.decode.VideoFrameDecoder
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Coil.setImageLoader(
            ImageLoader.Builder(this)
                .components { add(VideoFrameDecoder.Factory()) }
                .crossfade(true)
                .build()
        )
        setContent { GlassTheme { App() } }
    }
}

private data class ViewerState(val list: List<MediaItem>, val startId: Long)

/** Android 14+: the user may grant only selected photos (READ_MEDIA_VISUAL_USER_SELECTED). */
private fun mediaPermissions(): Array<String> = when {
    Build.VERSION.SDK_INT >= 34 -> arrayOf(
        Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO,
        "android.permission.READ_MEDIA_VISUAL_USER_SELECTED",
    )
    Build.VERSION.SDK_INT >= 33 -> arrayOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO)
    else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
}

private fun hasMediaAccess(ctx: android.content.Context): Boolean {
    fun ok(p: String) = ContextCompat.checkSelfPermission(ctx, p) == PackageManager.PERMISSION_GRANTED
    return when {
        Build.VERSION.SDK_INT >= 34 ->
            ok(Manifest.permission.READ_MEDIA_IMAGES) || ok(Manifest.permission.READ_MEDIA_VIDEO) ||
                ok("android.permission.READ_MEDIA_VISUAL_USER_SELECTED")
        Build.VERSION.SDK_INT >= 33 -> ok(Manifest.permission.READ_MEDIA_IMAGES) || ok(Manifest.permission.READ_MEDIA_VIDEO)
        else -> ok(Manifest.permission.READ_EXTERNAL_STORAGE)
    }
}

@Composable
fun App() {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    val perms = mediaPermissions()
    var granted by remember { mutableStateOf(hasMediaAccess(ctx)) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        granted = hasMediaAccess(ctx)
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { granted = hasMediaAccess(ctx) }
    LaunchedEffect(Unit) { if (!granted) launcher.launch(perms) }

    Box(Modifier.fillMaxSize().background(p.bg)) {
        if (granted) Gallery() else {
            Column(
                Modifier.fillMaxSize().padding(40.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
            ) {
                Text("Photos", color = p.fg, fontSize = 34.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text(
                    "Allow access to your photos and videos to open the library.",
                    color = p.sub, fontSize = 16.sp, textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(24.dp))
                Box(
                    Modifier
                        .bouncy(0.9f) { launcher.launch(perms) }
                        .clip(RoundedCornerShape(50))
                        .background(Accent)
                        .padding(horizontal = 28.dp, vertical = 14.dp)
                ) { Text("Allow Access", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
            }
        }
    }
}

@Composable
fun Gallery() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val hz = rememberGlassBackdrop()
    var items by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    var favs by remember { mutableStateOf(Prefs.favs(ctx)) }
    var tab by remember { mutableIntStateOf(0) }
    var albumSel by remember { mutableStateOf<String?>(null) }
    var viewer by remember { mutableStateOf<ViewerState?>(null) }

    fun reload() {
        scope.launch { items = withContext(Dispatchers.IO) { MediaRepo.load(ctx) } }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { reload() }

    val delLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        if (it.resultCode == Activity.RESULT_OK) { viewer = null; reload() }
    }

    fun toggleFav(m: MediaItem) {
        val n = if (m.id in favs) favs - m.id else favs + m.id
        favs = n
        Prefs.saveFavs(ctx, n)
    }
    fun share(m: MediaItem) {
        val i = Intent(Intent.ACTION_SEND).apply {
            type = if (m.isVideo) "video/*" else "image/*"
            putExtra(Intent.EXTRA_STREAM, m.uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        ctx.startActivity(Intent.createChooser(i, null))
    }
    fun delete(m: MediaItem) {
        val pi = MediaStore.createDeleteRequest(ctx.contentResolver, listOf(m.uri))
        delLauncher.launch(IntentSenderRequest.Builder(pi.intentSender).build())
    }
    fun play(m: MediaItem) {
        val i = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(m.uri, "video/*")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        ctx.startActivity(i)
    }

    val albums = remember(items, favs) { buildAlbums(items, favs) }
    val open: (List<MediaItem>, Int) -> Unit = { l, i -> l.getOrNull(i)?.let { viewer = ViewerState(l, it.id) } }

    BackHandler(albumSel != null && viewer == null) { albumSel = null }

    Box(Modifier.fillMaxSize()) {
        when (tab) {
            0 -> LibraryScreen(hz, "Library", items, favs, true, null, open)
            1 -> {
                val a = albums.firstOrNull { it.name == albumSel }
                if (a == null) AlbumsScreen(hz, albums) { albumSel = it }
                else LibraryScreen(hz, a.name, a.items, favs, false, { albumSel = null }, open)
            }
            else -> SearchScreen(hz, items, favs, open)
        }

        GlassTabBar(
            hz, tab, { tab = it },
            Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 24.dp, vertical = 12.dp),
        )

        viewer?.let { v ->
            // The viewer always shows what still exists: items deleted/removed meanwhile drop out, position follows the id.
            val live = remember(v, items) {
                val ids = items.mapTo(HashSet()) { it.id }
                v.list.filter { it.id in ids }
            }
            if (live.isEmpty()) LaunchedEffect(Unit) { viewer = null }
            else Viewer(
                list = live, start = live.indexOfFirst { it.id == v.startId }.coerceAtLeast(0), favs = favs,
                onFav = ::toggleFav, onShare = ::share, onDelete = ::delete,
                onPlay = ::play, onClose = { viewer = null },
            )
        }
    }
}
