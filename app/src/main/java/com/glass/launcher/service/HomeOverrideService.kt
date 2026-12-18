package com.glass.launcher.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import com.glass.launcher.MainActivity
import com.glass.launcher.data.Apps
import com.glass.launcher.data.Prefs
import com.glass.launcher.data.SessionDump
import com.glass.launcher.data.ScreenArt

/**
 * Makes the remote's Home button open Glass Launcher while the stock Google TV
 * home stays installed. Turning off "Use as default home screen" (or Restore
 * stock launcher) in Glass settings makes this service do nothing.
 */
class HomeOverrideService : AccessibilityService() {
    private var lastPkg: String? = null
    private val handler = android.os.Handler(android.os.Looper.getMainLooper())

    /** While a video or music app is in front, note what it is playing every 10 s (apps drop their session on exit). */
    private val poll = object : Runnable {
        override fun run() {
            val p = lastPkg
            if (p != null && p != packageName && p !in Apps.STOCK_LAUNCHERS && isUserApp(p)) {
                Thread { SessionDump.snapshot(applicationContext, force = true) }.start()
                if (com.glass.launcher.data.Prefs.screenPreviewsEnabled(this@HomeOverrideService)) captureScreen(p)
            }
            handler.postDelayed(this, 8_000)
        }
    }

    private val userApps = HashMap<String, Boolean>()

    /** Apps with a TV or phone launcher entry: the ones whose screens are worth remembering. */
    private fun isUserApp(pkg: String): Boolean = userApps.getOrPut(pkg) {
        packageManager.getLeanbackLaunchIntentForPackage(pkg) != null ||
            packageManager.getLaunchIntentForPackage(pkg) != null
    }

    private fun captureScreen(pkg: String) {
        if (android.os.Build.VERSION.SDK_INT < 30) return
        try {
            takeScreenshot(android.view.Display.DEFAULT_DISPLAY, mainExecutor,
                object : TakeScreenshotCallback {
                    override fun onSuccess(result: ScreenshotResult) {
                        Thread {
                            try {
                                val hb = result.hardwareBuffer
                                val bmp = android.graphics.Bitmap.wrapHardwareBuffer(hb, result.colorSpace)
                                    ?.copy(android.graphics.Bitmap.Config.ARGB_8888, false)
                                hb.close()
                                // Only keep it if that app is still the one in front.
                                if (bmp != null && lastPkg == pkg) ScreenArt.save(applicationContext, pkg, bmp)
                            } catch (_: Exception) { }
                        }.start()
                    }
                    override fun onFailure(errorCode: Int) {}
                })
        } catch (_: Exception) { }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        handler.removeCallbacks(poll)
        handler.post(poll)
    }

    override fun onDestroy() {
        handler.removeCallbacks(poll)
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg in Apps.STOCK_LAUNCHERS && Prefs.overrideEnabled(this)) openGlass()
        // Leaving an app is the best moment to note what it was playing, while its session is still alive.
        if (pkg != lastPkg) {
            lastPkg = pkg
            Thread { SessionDump.snapshot(applicationContext) }.start()
        }
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode != KeyEvent.KEYCODE_HOME || !Prefs.overrideEnabled(this)) return false
        if (event.action == KeyEvent.ACTION_UP) openGlass()
        return true
    }

    private fun openGlass() {
        val intent = Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(MainActivity.EXTRA_HOME, true)
        try { startActivity(intent) } catch (_: Exception) { }
    }

    override fun onInterrupt() {}
}
