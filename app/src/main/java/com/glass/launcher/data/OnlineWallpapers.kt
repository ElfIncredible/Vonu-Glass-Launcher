package com.glass.launcher.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder
import java.security.MessageDigest

/** A downloaded wallpaper, the credit it must carry, and a tint taken from it. */
class WallPhoto(val image: ImageBitmap, val credit: String, val accent: Color)

/**
 * Random wallpapers from Wikimedia Commons featured pictures: freely licensed photos whose
 * author and licence come with them, shown as a small credit on the wallpaper.
 * The list is refreshed once a day; up to 12 images are kept on the TV.
 */
object OnlineWallpapers {
    private val CATEGORIES = listOf(
        "Featured pictures of landscapes",
        "Featured pictures of astronomy",
        "Featured pictures of mountains",
        "Featured pictures of sunsets",
    )
    private const val LIST_FILE = "wallpapers.json"
    private const val MAX_IMAGE_BYTES = 12 * 1024 * 1024
    private const val KEEP = 12

    private data class Entry(val title: String, val url: String, val artist: String, val license: String)

    /** Picks a random photo, downloading it if needed. Returns null offline. Call off the main thread. */
    fun random(context: Context, avoid: String? = null): WallPhoto? = try {
        val list = entries(context)
        val pick = list.filter { it.url != avoid }.ifEmpty { list }.randomOrNull() ?: return null
        val file = imageFile(context, pick.url)
        if (!file.exists()) {
            val bytes = Net.get(pick.url, MAX_IMAGE_BYTES)
            file.writeBytes(bytes)
            trimCache(context)
        }
        val bmp = decode(file) ?: return null
        lastUrl = pick.url
        WallPhoto(bmp.asImageBitmap(), "Photo: ${pick.artist}, ${pick.license}, via Wikimedia Commons", accentOf(bmp))
    } catch (_: Exception) { null }

    @Volatile var lastUrl: String? = null
        private set

    private fun entries(context: Context): List<Entry> {
        val f = File(context.filesDir, LIST_FILE)
        if (f.exists() && System.currentTimeMillis() - f.lastModified() < 24 * 3600_000L) {
            parseCache(f.readText()).takeIf { it.isNotEmpty() }?.let { return it }
        }
        val fresh = ArrayList<Entry>()
        for (cat in CATEGORIES.shuffled().take(2)) {
            try { fresh += fetch(cat) } catch (_: Exception) { }
        }
        if (fresh.isEmpty()) return if (f.exists()) parseCache(f.readText()) else emptyList()
        val arr = JSONArray()
        fresh.forEach { arr.put(JSONObject().put("t", it.title).put("u", it.url).put("a", it.artist).put("l", it.license)) }
        f.writeText(arr.toString())
        return fresh
    }

    private fun fetch(category: String): List<Entry> {
        val cat = URLEncoder.encode("Category:$category", "UTF-8")
        val api = "https://commons.wikimedia.org/w/api.php?action=query&format=json&formatversion=2" +
            "&generator=categorymembers&gcmtitle=$cat&gcmtype=file&gcmlimit=40" +
            "&prop=imageinfo&iiprop=url%7Csize%7Cextmetadata&iiurlwidth=1920" +
            "&iiextmetadatafilter=Artist%7CLicenseShortName"
        val pages = JSONObject(Net.getText(api, 1024 * 1024)).optJSONObject("query")?.optJSONArray("pages") ?: return emptyList()
        val out = ArrayList<Entry>()
        for (i in 0 until pages.length()) {
            val page = pages.optJSONObject(i) ?: continue
            val info = page.optJSONArray("imageinfo")?.optJSONObject(0) ?: continue
            val w = info.optInt("width"); val h = info.optInt("height")
            if (w < h * 1.3 || w < 1600) continue                      // landscape photos only, big enough for a TV
            val url = info.optString("thumburl")
            if (!url.startsWith("https://upload.wikimedia.org/")) continue
            val meta = info.optJSONObject("extmetadata")
            val artist = clean(meta?.optJSONObject("Artist")?.optString("value")).ifEmpty { "Unknown author" }
            val license = clean(meta?.optJSONObject("LicenseShortName")?.optString("value")).ifEmpty { "free licence" }
            out += Entry(page.optString("title"), url, artist.take(60), license.take(30))
        }
        return out
    }

    /** Commons credits are HTML; keep the plain text. */
    private fun clean(html: String?): String =
        (html ?: "").replace(Regex("<[^>]*>"), " ").replace("&amp;", "&").replace("&quot;", "\"")
            .replace("&#039;", "'").replace(Regex("&[a-z#0-9]+;"), " ").replace(Regex("\\s+"), " ").trim()

    private fun parseCache(text: String): List<Entry> = try {
        val arr = JSONArray(text)
        (0 until arr.length()).mapNotNull { i ->
            arr.optJSONObject(i)?.let { o -> Entry(o.optString("t"), o.optString("u"), o.optString("a"), o.optString("l")) }
        }.filter { it.url.startsWith("https://upload.wikimedia.org/") }
    } catch (_: Exception) { emptyList() }

    private fun imageFile(context: Context, url: String): File {
        val dir = File(context.cacheDir, "wallpapers").apply { mkdirs() }
        val hash = MessageDigest.getInstance("SHA-256").digest(url.toByteArray()).joinToString("") { "%02x".format(it) }.take(24)
        return File(dir, "$hash.jpg")
    }

    private fun trimCache(context: Context) {
        val files = File(context.cacheDir, "wallpapers").listFiles()?.sortedByDescending { it.lastModified() } ?: return
        files.drop(KEEP).forEach { it.delete() }
    }

    private fun decode(file: File): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0) { file.delete(); return null }
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= 1920) sample *= 2
        return BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
    }

    /** Average colour of the photo, lifted to a light tint so text and highlights stay readable on dark glass. */
    private fun accentOf(b: Bitmap): Color {
        val s = Bitmap.createScaledBitmap(b, 24, 14, true)
        var r = 0L; var g = 0L; var bl = 0L; var n = 0
        for (y in 0 until s.height) for (x in 0 until s.width) {
            val c = s.getPixel(x, y); r += c shr 16 and 0xFF; g += c shr 8 and 0xFF; bl += c and 0xFF; n++
        }
        val hsv = FloatArray(3)
        android.graphics.Color.RGBToHSV((r / n).toInt(), (g / n).toInt(), (bl / n).toInt(), hsv)
        hsv[1] = hsv[1].coerceIn(0.25f, 0.55f)
        hsv[2] = 1f
        return Color(android.graphics.Color.HSVToColor(hsv))
    }
}
