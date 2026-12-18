package com.crez.glassgallery

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import android.provider.MediaStore.Files.FileColumns
import android.provider.MediaStore.MediaColumns
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

data class MediaItem(
    val id: Long,
    val uri: Uri,
    val isVideo: Boolean,
    val name: String,
    val takenMs: Long,
    val durationMs: Long,
    val bucket: String,
    val width: Int,
    val height: Int,
    val size: Long,
)

data class Album(val name: String, val items: List<MediaItem>)

fun MediaItem.zdt(): ZonedDateTime = Instant.ofEpochMilli(takenMs).atZone(ZoneId.systemDefault())
fun MediaItem.date(): LocalDate = zdt().toLocalDate()

object Fmt {
    private fun f(p: String) = DateTimeFormatter.ofPattern(p, Locale.getDefault())
    fun day(m: MediaItem): String = f("EEEE, d MMMM").format(m.zdt())
    fun month(m: MediaItem): String = f("LLLL yyyy").format(m.zdt())
    fun year(m: MediaItem): String = f("yyyy").format(m.zdt())
    fun full(m: MediaItem): String = f("d MMMM yyyy").format(m.zdt())
    fun time(m: MediaItem): String = f("HH:mm").format(m.zdt())
    fun dur(ms: Long): String {
        val s = ms / 1000
        return "%d:%02d".format(s / 60, s % 60)
    }
    fun size(b: Long): String = when {
        b >= 1_048_576 -> "%.1f MB".format(b / 1_048_576.0)
        else -> "%d KB".format(b / 1024)
    }
}

object MediaRepo {
    fun load(ctx: Context): List<MediaItem> {
        val out = ArrayList<MediaItem>()
        val coll = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)
        val proj = arrayOf(
            FileColumns._ID, FileColumns.MEDIA_TYPE, MediaColumns.DISPLAY_NAME,
            MediaColumns.DATE_TAKEN, MediaColumns.DATE_ADDED, MediaColumns.DURATION,
            MediaColumns.BUCKET_DISPLAY_NAME, MediaColumns.WIDTH, MediaColumns.HEIGHT, MediaColumns.SIZE,
        )
        val sel = "${FileColumns.MEDIA_TYPE}=? OR ${FileColumns.MEDIA_TYPE}=?"
        val args = arrayOf(
            FileColumns.MEDIA_TYPE_IMAGE.toString(),
            FileColumns.MEDIA_TYPE_VIDEO.toString(),
        )
        val cursor = try {
            ctx.contentResolver.query(coll, proj, sel, args, "${MediaColumns.DATE_ADDED} DESC")
        } catch (e: SecurityException) { null } catch (e: IllegalArgumentException) { null }
        cursor?.use { c ->
            val iId = c.getColumnIndexOrThrow(FileColumns._ID)
            val iType = c.getColumnIndexOrThrow(FileColumns.MEDIA_TYPE)
            val iName = c.getColumnIndexOrThrow(MediaColumns.DISPLAY_NAME)
            val iTaken = c.getColumnIndexOrThrow(MediaColumns.DATE_TAKEN)
            val iAdded = c.getColumnIndexOrThrow(MediaColumns.DATE_ADDED)
            val iDur = c.getColumnIndexOrThrow(MediaColumns.DURATION)
            val iBucket = c.getColumnIndexOrThrow(MediaColumns.BUCKET_DISPLAY_NAME)
            val iW = c.getColumnIndexOrThrow(MediaColumns.WIDTH)
            val iH = c.getColumnIndexOrThrow(MediaColumns.HEIGHT)
            val iSize = c.getColumnIndexOrThrow(MediaColumns.SIZE)
            while (c.moveToNext()) {
                val id = c.getLong(iId)
                val video = c.getInt(iType) == FileColumns.MEDIA_TYPE_VIDEO
                val base = if (video) MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                val taken = if (c.isNull(iTaken)) 0L else c.getLong(iTaken)
                val added = c.getLong(iAdded) * 1000
                out += MediaItem(
                    id = id,
                    uri = ContentUris.withAppendedId(base, id),
                    isVideo = video,
                    name = c.getString(iName) ?: "",
                    takenMs = if (taken > 0) taken else added,
                    durationMs = if (c.isNull(iDur)) 0L else c.getLong(iDur),
                    bucket = c.getString(iBucket) ?: "Other",
                    width = c.getInt(iW),
                    height = c.getInt(iH),
                    size = c.getLong(iSize),
                )
            }
        }
        return out.sortedByDescending { it.takenMs }
    }
}

object Prefs {
    private fun sp(c: Context) = c.getSharedPreferences("glass", Context.MODE_PRIVATE)
    fun favs(c: Context): Set<Long> =
        (sp(c).getStringSet("favs", emptySet()) ?: emptySet()).mapNotNull { it.toLongOrNull() }.toSet()

    fun saveFavs(c: Context, s: Set<Long>) {
        sp(c).edit().putStringSet("favs", s.map { it.toString() }.toSet()).apply()
    }
}

fun buildAlbums(items: List<MediaItem>, favs: Set<Long>): List<Album> {
    val smart = buildList {
        add(Album("Recents", items))
        val f = items.filter { it.id in favs }
        if (f.isNotEmpty()) add(Album("Favorites", f))
        val v = items.filter { it.isVideo }
        if (v.isNotEmpty()) add(Album("Videos", v))
    }
    val real = items.groupBy { it.bucket }
        .map { Album(it.key, it.value) }
        .sortedByDescending { it.items.size }
    return smart + real
}
