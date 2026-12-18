package com.glass.launcher.data

import android.content.Context
import android.graphics.Bitmap
import java.io.File

/**
 * The last thing each app showed on screen, kept as a small picture so every app's
 * preview has something to show, even apps that report nothing about what they play.
 * Copy-protected video comes out black; those frames are skipped.
 */
object ScreenArt {
    private fun file(context: Context, pkg: String) =
        File(File(context.filesDir, "art").apply { mkdirs() }, "$pkg-screen.jpg")

    /** Deletes every saved screen picture (when screen previews are turned off). */
    fun clear(context: Context) {
        File(context.filesDir, "art").listFiles()?.filter { it.name.endsWith("-screen.jpg") }?.forEach { it.delete() }
    }

    fun path(context: Context, pkg: String): String? = file(context, pkg).takeIf { it.exists() }?.absolutePath

    fun save(context: Context, pkg: String, full: Bitmap) {
        val small = Bitmap.createScaledBitmap(full, 480, (480f * full.height / full.width).toInt().coerceAtLeast(1), true)
        if (isMostlyBlack(small)) return
        try { file(context, pkg).outputStream().use { small.compress(Bitmap.CompressFormat.JPEG, 82, it) } } catch (_: Exception) { }
    }

    private fun isMostlyBlack(b: Bitmap): Boolean {
        var sum = 0L; var n = 0
        var y = 0
        while (y < b.height) {
            var x = 0
            while (x < b.width) {
                val c = b.getPixel(x, y)
                sum += ((c shr 16 and 0xFF) * 3 + (c shr 8 and 0xFF) * 6 + (c and 0xFF)) / 10
                n++; x += 24
            }
            y += 24
        }
        return n == 0 || sum / n < 14
    }
}
