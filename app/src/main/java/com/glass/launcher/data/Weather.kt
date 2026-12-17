package com.glass.launcher.data

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.roundToInt

/** Current weather from Open-Meteo (no key needed), located by the TV's public IP. */
object Weather {
    private const val NAIROBI_LAT = -1.2864
    private const val NAIROBI_LON = 36.8172

    /** Returns text like "17°, partly cloudy", or null when offline. Call off the main thread. */
    fun current(): String? = try {
        var lat = NAIROBI_LAT
        var lon = NAIROBI_LON
        try {
            val loc = JSONObject(get("https://ipapi.co/json/"))
            if (loc.has("latitude") && loc.has("longitude")) {
                lat = loc.getDouble("latitude"); lon = loc.getDouble("longitude")
            }
        } catch (_: Exception) { }
        val json = JSONObject(
            get("https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,weather_code")
        ).getJSONObject("current")
        val temp = json.getDouble("temperature_2m").roundToInt()
        "$temp°, ${describe(json.getInt("weather_code"))}"
    } catch (_: Exception) { null }

    private fun get(url: String): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 5000
        conn.readTimeout = 5000
        conn.setRequestProperty("User-Agent", "GlassLauncher/1.0")
        return conn.inputStream.bufferedReader().use { it.readText() }
    }

    private fun describe(code: Int): String = when (code) {
        0 -> "clear"
        1 -> "mostly clear"
        2 -> "partly cloudy"
        3 -> "cloudy"
        45, 48 -> "foggy"
        51, 53, 55, 56, 57 -> "drizzle"
        61, 63, 66 -> "rain"
        65, 67 -> "heavy rain"
        71, 73, 75, 77 -> "snow"
        80, 81 -> "showers"
        82 -> "heavy showers"
        85, 86 -> "snow showers"
        95, 96, 99 -> "thunderstorms"
        else -> "cloudy"
    }
}
