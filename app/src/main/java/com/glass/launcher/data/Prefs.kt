package com.glass.launcher.data

import android.content.Context
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Launcher settings, saved on the TV and mirrored into Compose state. */
class Prefs(private val context: Context) {
    private val sp = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    var overrideHome by mutableStateOf(sp.getBoolean(KEY_OVERRIDE, true))
        private set
    var colorsFromWallpaper by mutableStateOf(sp.getBoolean(KEY_COLORS, true))
        private set
    var showPreview by mutableStateOf(sp.getBoolean(KEY_PREVIEW, true))
        private set
    var wallpaperIndex by mutableIntStateOf(sp.getInt(KEY_WALL, 0))
        private set
    var recentCount by mutableIntStateOf(sp.getInt(KEY_RECENTS, 3))
        private set

    fun setOverride(v: Boolean) { overrideHome = v; sp.edit().putBoolean(KEY_OVERRIDE, v).apply() }
    fun setColors(v: Boolean) { colorsFromWallpaper = v; sp.edit().putBoolean(KEY_COLORS, v).apply() }
    fun setPreview(v: Boolean) { showPreview = v; sp.edit().putBoolean(KEY_PREVIEW, v).apply() }
    /** Three or four recent apps: more would not fit the dock on a TV screen. */
    fun cycleRecentCount() {
        recentCount = if (recentCount >= 4) 3 else recentCount + 1
        sp.edit().putInt(KEY_RECENTS, recentCount).apply()
    }
    fun nextWallpaper(count: Int) {
        wallpaperIndex = (wallpaperIndex + 1) % count
        sp.edit().putInt(KEY_WALL, wallpaperIndex).apply()
    }

    companion object {
        private const val FILE = "glass"
        private const val KEY_OVERRIDE = "override_home"
        private const val KEY_COLORS = "colors_from_wallpaper"
        private const val KEY_PREVIEW = "show_preview"
        private const val KEY_WALL = "wallpaper"
        private const val KEY_RECENTS = "recent_count"

        /** Read directly by the Home button service, which has no Compose state. */
        fun overrideEnabled(context: Context): Boolean =
            context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean(KEY_OVERRIDE, true)

        fun homeServiceEnabled(context: Context): Boolean {
            val list = Settings.Secure.getString(
                context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            return list.split(':').any { it.startsWith(context.packageName + "/") }
        }
    }
}
