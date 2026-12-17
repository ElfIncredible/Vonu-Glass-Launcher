package com.glass.launcher.data

import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Process
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap

data class TvApp(
    val packageName: String,
    val label: String,
    val icon: ImageBitmap?,
    val lastUsed: Long = 0L,
    val banner: ImageBitmap? = null,
)

object Apps {
    /** Stock home screens the launcher steps in front of; never shown as apps. */
    val STOCK_LAUNCHERS = setOf(
        "com.google.android.apps.tv.launcherx",
        "com.google.android.tvlauncher",
        "com.google.android.leanbacklauncher",
        "com.google.android.tungsten.setupwraith",
        "com.gathin.tvhome",
    )

    private val FALLBACK_RECENTS = listOf(
        "com.netflix.ninja",
        "com.google.android.youtube.tv",
        "com.amazon.amazonvideo.livingroom",
    )

    private val iconCache = HashMap<String, ImageBitmap?>()

    fun all(context: Context): List<TvApp> {
        val pm = context.packageManager
        val seen = LinkedHashMap<String, TvApp>()
        val categories = listOf(Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER)
        for (cat in categories) {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(cat)
            for (ri in pm.queryIntentActivities(intent, 0)) {
                val pkg = ri.activityInfo.packageName
                if (pkg == context.packageName || pkg in STOCK_LAUNCHERS || seen.containsKey(pkg)) continue
                val label = ri.loadLabel(pm).toString()
                seen[pkg] = TvApp(pkg, label, icon(context, pkg), banner = banner(context, pkg))
            }
        }
        return seen.values.sortedBy { it.label.lowercase() }
    }

    fun icon(context: Context, pkg: String): ImageBitmap? = iconCache.getOrPut(pkg) {
        try {
            context.packageManager.getApplicationIcon(pkg).toBitmap(96, 96).asImageBitmap()
        } catch (e: Exception) {
            null
        }
    }

    private val bannerCache = HashMap<String, ImageBitmap?>()

    /** The app's own TV banner (the wide artwork Android TV shows in app rows), if it has one. */
    fun banner(context: Context, pkg: String): ImageBitmap? = bannerCache.getOrPut(pkg) {
        try {
            context.packageManager.getApplicationBanner(pkg)?.toBitmap(464, 261)?.asImageBitmap()
        } catch (e: Exception) { null }
    }

    fun hasUsageAccess(context: Context): Boolean {
        val ops = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        @Suppress("DEPRECATION")
        val mode = ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        return mode == AppOpsManager.MODE_ALLOWED
    }

    /** The [count] most recently used apps, newest first. */
    fun recents(context: Context, installed: List<TvApp>, count: Int = 3): List<TvApp> {
        val byPkg = installed.associateBy { it.packageName }
        val result = ArrayList<TvApp>()
        if (hasUsageAccess(context)) {
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
            val now = System.currentTimeMillis()
            val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_BEST, now - 30L * 24 * 3600 * 1000, now)
            stats.groupBy { it.packageName }
                .mapValues { (_, list) -> list.maxOf { it.lastTimeUsed } }
                .filter { (pkg, t) -> t > 0 && byPkg.containsKey(pkg) && !isSystemUtility(pkg) }
                .entries.sortedByDescending { it.value }
                .forEach { (pkg, t) -> if (result.size < count) result += byPkg.getValue(pkg).copy(lastUsed = t) }
        }
        for (pkg in FALLBACK_RECENTS) {
            if (result.size >= count) break
            val app = byPkg[pkg] ?: continue
            if (result.none { it.packageName == pkg }) result += app
        }
        for (app in installed) {
            if (result.size >= count) break
            if (isSystemUtility(app.packageName)) continue
            if (result.none { it.packageName == app.packageName }) result += app
        }
        return result
    }

    /** TV settings and similar tools are opened for chores, not watching: keep them out of recents. */
    private fun isSystemUtility(pkg: String): Boolean =
        pkg.contains(".settings") || pkg.endsWith(".tvsettings") || pkg == "com.android.vending" ||
            pkg.startsWith("com.google.android.katniss") || pkg.contains("setupwizard")

    fun launch(context: Context, pkg: String) {
        val pm = context.packageManager
        val intent = pm.getLeanbackLaunchIntentForPackage(pkg) ?: pm.getLaunchIntentForPackage(pkg) ?: return
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try { context.startActivity(intent) } catch (_: Exception) { }
    }

    fun canReadTvListings(context: Context): Boolean =
        context.checkSelfPermission(WatchNext.READ_EPG) == PackageManager.PERMISSION_GRANTED
}
