package com.glass.launcher.data

import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.graphics.BitmapFactory
import android.media.tv.TvContract
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

/** What an app last played or suggests next, read from the TV's home screen data. */
data class Preview(
    val title: String,
    val meta: String,
    val progress: Float?,
    val action: String,
    val intent: Intent?,
    val artUri: String?,
    var art: ImageBitmap? = null,
)

object WatchNext {
    const val READ_EPG = "com.android.providers.tv.permission.READ_EPG_DATA"

    /** Best available details for [pkg]: the TV's Watch next row, then what the app last played, then its channel. */
    fun forPackage(context: Context, pkg: String): Preview? {
        SessionDump.snapshot(context)
        val listings = Apps.canReadTvListings(context)
        return (if (listings) fromWatchNext(context, pkg) else null)
            ?: NowPlaying.get(context, pkg)
            ?: (if (listings) fromChannels(context, pkg) else null)
    }

    private fun fromWatchNext(context: Context, pkg: String): Preview? = try {
        context.contentResolver.query(TvContract.WatchNextPrograms.CONTENT_URI, null, null, null, null)?.use { c ->
            var best: Preview? = null
            var bestTime = -1L
            while (c.moveToNext()) {
                if (c.str("package_name") != pkg) continue
                val t = c.long("last_engagement_time_utc_millis") ?: 0L
                if (t < bestTime) continue
                bestTime = t
                best = build(c, pkg, fromWatchNext = true)
            }
            best
        }
    } catch (_: Exception) { null }

    private fun fromChannels(context: Context, pkg: String): Preview? = try {
        context.contentResolver.query(TvContract.PreviewPrograms.CONTENT_URI, null, null, null, null)?.use { c ->
            var found: Preview? = null
            while (found == null && c.moveToNext()) {
                if (c.str("package_name") == pkg) found = build(c, pkg, fromWatchNext = false)
            }
            found
        }
    } catch (_: Exception) { null }

    private fun build(c: Cursor, pkg: String, fromWatchNext: Boolean): Preview? {
        val title = c.str("title")?.takeIf { it.isNotBlank() } ?: return null
        val season = c.str("season_display_number")
        val episode = c.str("episode_display_number")
        val duration = c.long("duration_millis") ?: 0L
        val position = c.long("last_playback_position_millis") ?: 0L
        val remaining = if (duration > 0 && position > 0) duration - position else 0L

        val parts = ArrayList<String>()
        if (!season.isNullOrBlank() && !episode.isNullOrBlank()) parts += "Season $season, Episode $episode"
        else if (!episode.isNullOrBlank()) parts += "Episode $episode"
        else c.str("author")?.takeIf { it.isNotBlank() }?.let { parts += it }
        if (remaining > 60_000) parts += formatLeft(remaining)

        val progress = if (duration > 0 && position > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else null
        val intent = c.str("intent_uri")?.let { safeIntent(it, pkg) }
        return Preview(
            title = title,
            meta = parts.joinToString(", "),
            progress = progress,
            action = if (fromWatchNext && progress != null) "Resume" else "Play",
            intent = intent,
            artUri = c.str("poster_art_uri") ?: c.str("thumbnail_uri"),
        )
    }

    /**
     * An app's "play this" link, made safe to launch: it may only open the app that published it,
     * cannot carry a selector or URI permission grants, and must be a plain activity start.
     */
    private fun safeIntent(uri: String, pkg: String): Intent? = try {
        val i = Intent.parseUri(uri, Intent.URI_INTENT_SCHEME)
        val target = i.component?.packageName ?: i.`package`
        if (target != null && target != pkg) null
        else {
            i.selector = null
            i.setPackage(pkg)
            i.removeFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                    Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or Intent.FLAG_GRANT_PREFIX_URI_PERMISSION
            )
            i.clipData = null
            i
        }
    } catch (_: Exception) { null }

    private fun formatLeft(ms: Long): String {
        val min = (ms / 60_000).toInt()
        return if (min >= 60) "${min / 60} h ${min % 60} min left" else "$min min left"
    }

    /** Loads poster art at a small size; call off the main thread. */
    fun loadArt(context: Context, uri: String): ImageBitmap? = try {
        // Artwork comes from other apps, so: our own files only from our own folder, web images only over
        // HTTPS and at most 4 MB, and content:// links through the system's normal permission checks.
        val open: () -> InputStream? = {
            when {
                uri.startsWith("/") -> {
                    val f = java.io.File(uri).canonicalFile
                    if (f.path.startsWith(context.filesDir.canonicalPath)) f.inputStream() else null
                }
                uri.startsWith("https://") -> {
                    val conn = (URL(uri).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 4000; readTimeout = 6000; instanceFollowRedirects = false
                        setRequestProperty("User-Agent", Net.USER_AGENT)
                    }
                    if (conn.responseCode !in 200..299 || conn.contentLengthLong > 4L * 1024 * 1024) { conn.disconnect(); null }
                    else conn.inputStream
                }
                uri.startsWith("content://") || uri.startsWith("android.resource://") ->
                    context.contentResolver.openInputStream(Uri.parse(uri))
                else -> null
            }
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        open()?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= 480) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        open()?.use { BitmapFactory.decodeStream(it, null, opts) }?.asImageBitmap()
    } catch (_: Exception) { null }

    private fun Cursor.str(col: String): String? {
        val i = getColumnIndex(col)
        return if (i >= 0 && !isNull(i)) getString(i) else null
    }

    private fun Cursor.long(col: String): Long? {
        val i = getColumnIndex(col)
        return if (i >= 0 && !isNull(i)) getLong(i) else null
    }
}
