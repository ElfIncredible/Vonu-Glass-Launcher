package com.glass.launcher.data

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.PlaybackState
import java.io.File

/**
 * Remembers the last thing each app played, as the app itself reported it through
 * its media session (title, episode or channel, artwork, how far in). Filled by
 * [com.glass.launcher.service.MediaWatcher]; read by the preview popup.
 */
object NowPlaying {
    private const val FILE = "now_playing"

    fun save(context: Context, pkg: String, meta: MediaMetadata?, state: PlaybackState?) {
        if (meta == null) return
        val title = (meta.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ?: meta.getString(MediaMetadata.METADATA_KEY_TITLE))?.trim()
        if (title.isNullOrEmpty()) return
        val sub = listOf(
            MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE,
            MediaMetadata.METADATA_KEY_ARTIST,
            MediaMetadata.METADATA_KEY_ALBUM,
        ).firstNotNullOfOrNull { k -> meta.getString(k)?.trim()?.takeIf { it.isNotEmpty() && it != title } } ?: ""
        val duration = meta.getLong(MediaMetadata.METADATA_KEY_DURATION)
        val position = state?.position ?: -1L

        val sp = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        val titleChanged = sp.getString("$pkg.title", null) != title
        val edit = sp.edit()
            .putString("$pkg.title", title)
            .putString("$pkg.sub", sub)
            .putLong("$pkg.dur", duration)
            .putLong("$pkg.time", System.currentTimeMillis())
        if (position >= 0) edit.putLong("$pkg.pos", position)
        else if (titleChanged) edit.remove("$pkg.pos")

        val artFile = File(File(context.filesDir, "art").apply { mkdirs() }, "$pkg.jpg")
        val bmp: Bitmap? = meta.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: meta.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: meta.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        if (bmp != null && (titleChanged || !artFile.exists())) {
            try {
                val w = minOf(bmp.width, 480)
                val h = (bmp.height * (w.toFloat() / bmp.width)).toInt().coerceAtLeast(1)
                val scaled = if (w == bmp.width) bmp else Bitmap.createScaledBitmap(bmp, w, h, true)
                artFile.outputStream().use { scaled.compress(Bitmap.CompressFormat.JPEG, 88, it) }
                edit.putString("$pkg.art", artFile.absolutePath)
            } catch (_: Exception) { }
        } else if (bmp == null && titleChanged) {
            val uri = listOf(
                MediaMetadata.METADATA_KEY_ART_URI,
                MediaMetadata.METADATA_KEY_ALBUM_ART_URI,
                MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI,
            ).firstNotNullOfOrNull { k -> meta.getString(k)?.takeIf { it.isNotBlank() } }
            if (uri != null) edit.putString("$pkg.art", uri) else edit.remove("$pkg.art")
        }
        edit.apply()
    }

    /** Title-only update from the system media report (no artwork or duration there). */
    fun saveText(context: Context, pkg: String, title: String, sub: String?, position: Long) {
        val sp = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        val same = sp.getString("$pkg.title", null) == title
        val edit = sp.edit().putString("$pkg.title", title).putLong("$pkg.time", System.currentTimeMillis())
        if (sub != null) edit.putString("$pkg.sub", sub) else if (!same) edit.putString("$pkg.sub", "")
        if (!same) { edit.remove("$pkg.art"); edit.putLong("$pkg.dur", 0L) }
        if (position >= 0) edit.putLong("$pkg.pos", position)
        edit.apply()
    }

    fun get(context: Context, pkg: String): Preview? {
        val sp = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        val title = sp.getString("$pkg.title", null) ?: return null
        val sub = sp.getString("$pkg.sub", "") ?: ""
        val dur = sp.getLong("$pkg.dur", 0L)
        val pos = sp.getLong("$pkg.pos", -1L)
        val parts = ArrayList<String>()
        if (sub.isNotEmpty()) parts += sub
        val progress = if (dur > 0 && pos > 0) (pos.toFloat() / dur).coerceIn(0f, 1f) else null
        if (dur > 0 && pos > 0 && dur - pos > 60_000) {
            val min = ((dur - pos) / 60_000).toInt()
            parts += if (min >= 60) "${min / 60} h ${min % 60} min left" else "$min min left"
        }
        return Preview(
            title = title,
            meta = parts.joinToString(", "),
            progress = progress,
            action = if (progress != null) "Continue" else "Open",
            intent = null,
            artUri = sp.getString("$pkg.art", null),
        )
    }
}
