package com.glass.launcher.data

import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings

/**
 * Keeps the launcher's Home button service switched on. Android turns an app's
 * accessibility service off when the app is force-stopped; with the
 * WRITE_SECURE_SETTINGS permission granted at setup, the launcher turns it back on.
 */
object SystemSetup {
    fun ensureHomeService(context: Context) {
        if (context.checkSelfPermission("android.permission.WRITE_SECURE_SETTINGS") != PackageManager.PERMISSION_GRANTED) return
        val svc = context.packageName + "/" + context.packageName + ".service.HomeOverrideService"
        try {
            val cr = context.contentResolver
            val cur = Settings.Secure.getString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: ""
            if (!cur.split(':').contains(svc)) {
                val next = if (cur.isBlank()) svc else "$cur:$svc"
                Settings.Secure.putString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, next)
            }
            Settings.Secure.putInt(cr, Settings.Secure.ACCESSIBILITY_ENABLED, 1)
        } catch (_: Exception) { }
    }
}
