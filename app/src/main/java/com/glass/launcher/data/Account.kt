package com.glass.launcher.data

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.File

/** The TV's signed-in Google account, as the system reports it, and the profile picture saved for it. */
object Account {
    @Volatile private var cached: String? = null

    /** The Google account name (an email address), or null. Call off the main thread. */
    fun googleName(context: Context): String? {
        cached?.let { return it }
        // Saved at setup from the system account list (apps cannot read other apps' accounts).
        try {
            val f = File(context.filesDir, "account.txt")
            if (f.exists()) f.readText().trim().takeIf { it.contains("@") }?.let { cached = it; return it }
        } catch (_: Exception) { }
        if (!SessionDump.allowed(context)) return null
        return try {
            val p = Runtime.getRuntime().exec(arrayOf("dumpsys", "account"))
            val text = p.inputStream.bufferedReader().readText()
            p.waitFor()
            Regex("Account \\{name=([^,]+), type=com\\.google\\}").find(text)?.groupValues?.get(1)?.trim()
                ?.also { cached = it }
        } catch (_: Exception) { null }
    }

    fun avatar(context: Context): ImageBitmap? = try {
        val f = File(context.filesDir, "avatar.png")
        if (f.exists()) BitmapFactory.decodeFile(f.absolutePath)?.asImageBitmap() else null
    } catch (_: Exception) { null }
}
