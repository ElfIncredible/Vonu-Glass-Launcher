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
    /** Random photos from Wikimedia Commons; off means one of the built-in wallpapers. */
    var onlineWallpapers by mutableStateOf(sp.getBoolean(KEY_ONLINE, true))
        private set
    /** Keep a small picture of each app's last screen for its preview. */
    var screenPreviews by mutableStateOf(sp.getBoolean(KEY_SCREENS, true))
        private set

    fun changeScreenPreviews(v: Boolean) {
        screenPreviews = v; sp.edit().putBoolean(KEY_SCREENS, v).apply()
        if (!v) ScreenArt.clear(context)
    }

    fun setOverride(v: Boolean) { overrideHome = v; sp.edit().putBoolean(KEY_OVERRIDE, v).apply() }
    fun setColors(v: Boolean) { colorsFromWallpaper = v; sp.edit().putBoolean(KEY_COLORS, v).apply() }
    fun setPreview(v: Boolean) { showPreview = v; sp.edit().putBoolean(KEY_PREVIEW, v).apply() }
    /** Three or four recent apps: more would not fit the dock on a TV screen. */
    fun cycleRecentCount() {
        recentCount = if (recentCount >= 4) 3 else recentCount + 1
        sp.edit().putInt(KEY_RECENTS, recentCount).apply()
    }
    /** Online photos, then each built-in wallpaper in turn, then back to online photos. */
    fun nextWallpaper(count: Int) {
        when {
            onlineWallpapers -> { onlineWallpapers = false; wallpaperIndex = 0 }
            wallpaperIndex + 1 >= count -> { onlineWallpapers = true; wallpaperIndex = 0 }
            else -> wallpaperIndex += 1
        }
        sp.edit().putInt(KEY_WALL, wallpaperIndex).putBoolean(KEY_ONLINE, onlineWallpapers).apply()
    }

    companion object {
        private const val FILE = "glass"
        private const val KEY_OVERRIDE = "override_home"
        private const val KEY_COLORS = "colors_from_wallpaper"
        private const val KEY_PREVIEW = "show_preview"
        private const val KEY_WALL = "wallpaper"
        private const val KEY_RECENTS = "recent_count"
        private const val KEY_ONLINE = "online_wallpapers"
        private const val KEY_SCREENS = "screen_previews"

        fun screenPreviewsEnabled(context: Context): Boolean =
            context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean(KEY_SCREENS, true)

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
