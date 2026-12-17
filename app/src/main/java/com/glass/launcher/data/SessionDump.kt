package com.glass.launcher.data

import android.content.Context
import android.content.pm.PackageManager

/**
 * Reads what each app reports through its media session, from the system's own
 * media-session report. Used on TVs that do not allow media listeners (low-memory
 * models). Needs the DUMP permission, which is granted over adb at setup.
 */
object SessionDump {
    private var lastRun = 0L

    fun allowed(context: Context): Boolean =
        context.checkSelfPermission("android.permission.DUMP") == PackageManager.PERMISSION_GRANTED

    /** Saves the latest title and subtitle of every app with a media session. Call off the main thread. */
    fun snapshot(context: Context, force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && now - lastRun < 8_000) return
        lastRun = now
        if (!allowed(context)) return
        val text = try {
            val p = Runtime.getRuntime().exec(arrayOf("dumpsys", "media_session"))
            val out = p.inputStream.bufferedReader().readText()
            p.waitFor()
            out
        } catch (_: Exception) { return }

        var pkg: String? = null
        var position = -1L
        for (raw in text.lineSequence()) {
            val line = raw.trim()
            when {
                line.startsWith("package=") -> { pkg = line.removePrefix("package=").trim(); position = -1L }
                line.startsWith("state=PlaybackState") -> {
                    position = Regex("position=(\\d+)").find(line)?.groupValues?.get(1)?.toLongOrNull() ?: -1L
                }
                line.startsWith("metadata:") && pkg != null -> {
                    val desc = line.substringAfter("description=", "").trim()
                    if (desc.isEmpty() || desc == "null") continue
                    // MediaDescription prints "title, subtitle, description".
                    val parts = desc.split(", ")
                    val title = parts[0]
                    val sub = parts.getOrNull(1)
                    if (title.isNotBlank() && title != "null") {
                        NowPlaying.saveText(context, pkg!!, title.trim(), sub?.takeIf { it != "null" }?.trim(), position)
                    }
                }
            }
        }
    }
}
