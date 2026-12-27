package com.music.bitchord.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Rect
import android.net.Uri
import androidx.compose.runtime.mutableStateMapOf
import com.music.bitchord.data.model.DetailPage
import com.music.bitchord.data.model.HomeShelf
import com.music.bitchord.data.model.UserPlaylist
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * The pictures picked for playlists on this device, by raw playlist id. YouTube is given each as well; the
 * copy here is what shows at once, and still shows should YouTube not have taken it.
 */
object PlaylistCovers {
    private const val SIDE = 800
    private val covers = mutableStateMapOf<String, String>()
    private var folder: File? = null

    fun init(context: Context) {
        val dir = File(context.filesDir, "covers").apply { mkdirs() }
        folder = dir
        dir.listFiles().orEmpty().sortedBy { it.lastModified() }.forEach { covers[it.name.substringBeforeLast('@')] = Uri.fromFile(it).toString() }
    }

    fun of(browseId: String?): String? = browseId?.let { covers[it.removePrefix("VL")] }

    /** [picture] cut square and made small enough to send; null when it can't be read. */
    fun read(context: Context, picture: Uri): ByteArray? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(picture).use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (minOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= SIDE) sample *= 2
        val whole = context.contentResolver.openInputStream(picture).use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: return null
        val side = minOf(whole.width, whole.height)
        val left = (whole.width - side) / 2
        val top = (whole.height - side) / 2
        val square = Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888)
        android.graphics.Canvas(square).drawBitmap(
            whole, Rect(left, top, left + side, top + side), Rect(0, 0, SIDE, SIDE),
            android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG),
        )
        ByteArrayOutputStream().also { square.compress(Bitmap.CompressFormat.JPEG, 88, it) }.toByteArray()
    }.getOrNull()

    fun keep(playlistId: String, jpeg: ByteArray) {
        val dir = folder ?: return
        forget(playlistId)
        // A new name each time, or the picture cache would go on showing the old one.
        val file = File(dir, "$playlistId@${System.currentTimeMillis()}")
        if (runCatching { file.writeBytes(jpeg) }.isSuccess) covers[playlistId] = Uri.fromFile(file).toString()
    }

    fun forget(playlistId: String) {
        covers.remove(playlistId)
        folder?.listFiles { f -> f.name.substringBeforeLast('@') == playlistId }?.forEach { it.delete() }
    }

    fun on(page: DetailPage): DetailPage = of(page.browseId)?.let { page.copy(thumbnailUrl = it) } ?: page
    fun on(playlist: UserPlaylist): UserPlaylist = of(playlist.browseId)?.let { playlist.copy(thumbnailUrl = it) } ?: playlist
    fun on(shelf: HomeShelf): HomeShelf =
        if (covers.isEmpty()) shelf else shelf.copy(items = shelf.items.map { item -> of(item.browseId)?.let { item.copy(thumbnailUrl = it) } ?: item })
}
