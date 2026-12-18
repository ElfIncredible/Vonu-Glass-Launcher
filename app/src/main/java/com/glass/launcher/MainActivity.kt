package com.glass.launcher

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import com.glass.launcher.data.Apps
import com.glass.launcher.data.Prefs
import com.glass.launcher.data.Preview
import com.glass.launcher.data.TvApp
import com.glass.launcher.data.WatchNext
import com.glass.launcher.ui.AllAppsScreen
import com.glass.launcher.ui.HomeScreen
import com.glass.launcher.ui.LocalAccent
import com.glass.launcher.ui.LocalScreen
import com.glass.launcher.ui.LocalU
import com.glass.launcher.ui.LocalWall
import com.glass.launcher.ui.SettingsScreen
import com.glass.launcher.ui.Walls
import com.glass.launcher.ui.drawWall
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private enum class Screen { Home, Apps, Settings }

class MainActivity : ComponentActivity() {

    companion object {
        const val EXTRA_HOME = "glass_home"
    }

    private lateinit var prefs: Prefs
    private var tick by mutableIntStateOf(0)
    private var homeRequests by mutableIntStateOf(0)
    /** Debug builds only: `--es vonu_screen apps|settings` opens that screen (used for README screenshots). */
    private var requestedScreen by mutableStateOf<String?>(null)

    private fun readDebugScreen(intent: Intent?) {
        if (isDebuggable()) intent?.getStringExtra("vonu_screen")?.let { requestedScreen = it + ":" + System.nanoTime() }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        if (!Apps.canReadTvListings(this)) {
            try { requestPermissions(arrayOf(WatchNext.READ_EPG), 7) } catch (_: Exception) { }
        }
        setContent { Root() }
        readDebugScreen(intent)
        forwardIfRestored(intent)
    }

    /** With "Use as default home screen" off, Home goes straight on to the stock home screen. */
    private fun forwardIfRestored(intent: Intent?): Boolean {
        if (prefs.overrideHome || intent?.hasCategory(Intent.CATEGORY_HOME) != true) return false
        openStock()
        return true
    }

    private fun openStock() {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val stock = packageManager.queryIntentActivities(home, 0)
            .map { it.activityInfo }
            .sortedByDescending { it.packageName in Apps.STOCK_LAUNCHERS }
            .firstOrNull { it.packageName != packageName && !it.name.endsWith("FallbackHome") }
        if (stock != null) {
            try {
                startActivity(Intent(home).setClassName(stock.packageName, stock.name)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (_: Exception) { }
        }
    }

    private fun isDebuggable() = (applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0

    override fun onResume() {
        super.onResume()
        com.glass.launcher.data.SystemSetup.ensureHomeService(this)
        tick++
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (!forwardIfRestored(intent)) homeRequests++
        readDebugScreen(intent)
    }

    @Deprecated("Deprecated in Java")
    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        @Suppress("DEPRECATION")
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        tick++
    }

    /**
     * Hands Home back to Google TV. If its home app is switched off (as Vonu sets it up), open that
     * app's page in Settings so the person can press Enable; apps cannot switch other apps back on.
     */
    private fun restoreStock() {
        prefs.setOverride(false)
        val stock = "com.google.android.apps.tv.launcherx"
        val off = try {
            packageManager.getApplicationEnabledSetting(stock) >= android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        } catch (_: Exception) { false }
        if (off) {
            tryStartAny(
                Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.fromParts("package", stock, null)),
                Intent(android.provider.Settings.ACTION_MANAGE_ALL_APPLICATIONS_SETTINGS),
                Intent(android.provider.Settings.ACTION_APPLICATION_SETTINGS),
            )
        } else openStock()
    }

    private fun tryStartAny(vararg intents: Intent) {
        for (i in intents) {
            try { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return } catch (_: Exception) { }
        }
    }

    @androidx.compose.runtime.Composable
    private fun Root() {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val density = LocalDensity.current
            val screenPx = with(density) { Size(maxWidth.toPx(), maxHeight.toPx()) }
            val u = maxWidth.value / 1920f
            val wall = Walls[prefs.wallpaperIndex % Walls.size]
            var photo by remember { mutableStateOf<com.glass.launcher.data.WallPhoto?>(null) }
            val shownPhoto = if (prefs.onlineWallpapers) photo else null
            val accent = when {
                !prefs.colorsFromWallpaper -> Color(0xFFE6E9FF)
                shownPhoto != null -> shownPhoto.accent
                else -> wall.accent
            }

            // A random online photo at start, then a new one every 20 minutes. Built-in wallpaper if offline.
            LaunchedEffect(prefs.onlineWallpapers) {
                while (prefs.onlineWallpapers) {
                    val next = withContext(Dispatchers.IO) {
                        com.glass.launcher.data.OnlineWallpapers.random(this@MainActivity,
                            avoid = com.glass.launcher.data.OnlineWallpapers.lastUrl)
                    }
                    if (next != null) photo = next
                    delay(if (next != null) 20 * 60_000L else 5 * 60_000L)
                }
            }

            var screen by remember { mutableStateOf(Screen.Home) }
            var all by remember { mutableStateOf(emptyList<TvApp>()) }
            var recents by remember { mutableStateOf(emptyList<TvApp>()) }
            var previews by remember { mutableStateOf(emptyMap<String, Preview?>()) }
            val firstTile = remember { FocusRequester() }

            LaunchedEffect(homeRequests) { screen = Screen.Home }
            LaunchedEffect(requestedScreen) {
                when (requestedScreen?.substringBefore(':')) {
                    "apps" -> screen = Screen.Apps
                    "settings" -> screen = Screen.Settings
                    "home" -> screen = Screen.Home
                }
            }

            LaunchedEffect(tick, prefs.recentCount) {
                val (a, r) = withContext(Dispatchers.IO) {
                    val a = Apps.all(this@MainActivity)
                    a to Apps.recents(this@MainActivity, a, prefs.recentCount)
                }
                all = a
                recents = r
                previews = withContext(Dispatchers.IO) {
                    r.associate { app ->
                        // Details the app reported, else the last screen it showed; that screen also fills in missing art.
                        var p = WatchNext.forPackage(this@MainActivity, app.packageName)
                        val screen = if (prefs.screenPreviews) com.glass.launcher.data.ScreenArt.path(this@MainActivity, app.packageName) else null
                        if (p == null && screen != null) {
                            p = Preview(title = app.label, meta = "", progress = null, action = "Open", intent = null, artUri = screen)
                        } else if (p != null && p.artUri == null && screen != null) {
                            p = p.copy(artUri = screen)
                        }
                        app.packageName to p?.also { q ->
                            q.artUri?.let { uri -> q.art = WatchNext.loadArt(this@MainActivity, uri) }
                        }
                    }.also { if (isDebuggable()) com.glass.launcher.data.Diagnostics.write(this@MainActivity) }
                }
            }

            LaunchedEffect(screen, recents.isNotEmpty()) {
                if (screen == Screen.Home && recents.isNotEmpty()) {
                    delay(80)
                    try { firstTile.requestFocus() } catch (_: Exception) { }
                }
            }

            CompositionLocalProvider(
                LocalU provides u,
                LocalScreen provides screenPx,
                LocalWall provides wall,
                LocalAccent provides accent,
                com.glass.launcher.ui.LocalPhoto provides shownPhoto?.image,
            ) {
                Canvas(Modifier.fillMaxSize()) { drawWall(wall, size, shownPhoto?.image) }
                shownPhoto?.let { com.glass.launcher.ui.PhotoCredit(it.credit) }
                when (screen) {
                    Screen.Home -> {
                        BackHandler { /* Already home: nothing behind the launcher. */ }
                        HomeScreen(
                            recents = recents,
                            previews = previews,
                            showPreview = prefs.showPreview,
                            firstFocus = firstTile,
                            onOpenApps = { screen = Screen.Apps },
                            onOpenSettings = { screen = Screen.Settings },
                        )
                    }
                    Screen.Apps -> AllAppsScreen(all) { screen = Screen.Home }
                    Screen.Settings -> SettingsScreen(prefs, tick, onBack = { screen = Screen.Home }) { restoreStock() }
                }
            }
        }
    }
}
