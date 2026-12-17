package com.glass.launcher.data

import android.content.Context
import android.media.tv.TvContract
import java.io.File

/** Writes what each source reports to files/diag.txt, to see why an app's preview stays empty. */
object Diagnostics {
    @Volatile var sessionLog: String = "(media listener not connected yet)"

    fun write(context: Context) {
        val sb = StringBuilder()
        sb.append("time=").append(System.currentTimeMillis()).append('\n')
        sb.append("tvListings=").append(Apps.canReadTvListings(context))
            .append(" dump=").append(SessionDump.allowed(context)).append('\n')
        sb.append("account=").append(Account.googleName(context)).append('\n')
        for ((label, uri) in listOf("watch_next" to TvContract.WatchNextPrograms.CONTENT_URI,
            "preview_program" to TvContract.PreviewPrograms.CONTENT_URI, "channel" to TvContract.Channels.CONTENT_URI)) {
            try {
                context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                    val counts = HashMap<String, Int>()
                    val pi = c.getColumnIndex("package_name")
                    while (c.moveToNext()) {
                        val p = if (pi >= 0) c.getString(pi) ?: "?" else "?"
                        counts[p] = (counts[p] ?: 0) + 1
                    }
                    sb.append(label).append(": ").append(c.count).append(' ').append(counts).append('\n')
                } ?: sb.append(label).append(": null cursor\n")
            } catch (e: Exception) { sb.append(label).append(": ").append(e.javaClass.simpleName).append(' ').append(e.message).append('\n') }
        }
        sb.append("sessions: ").append(sessionLog).append('\n')
        val sp = context.getSharedPreferences("now_playing", Context.MODE_PRIVATE)
        sb.append("now_playing: ").append(sp.all.filterKeys { !it.endsWith(".art") }).append('\n')
        try { File(context.filesDir, "diag.txt").writeText(sb.toString()) } catch (_: Exception) { }
    }
}
