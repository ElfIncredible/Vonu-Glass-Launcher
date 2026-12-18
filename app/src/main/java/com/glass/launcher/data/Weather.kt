package com.glass.launcher.data

import org.json.JSONObject
import kotlin.math.roundToInt

data class WeatherInfo(val text: String, val place: String?)

/** Current weather from Open-Meteo (no key needed), placed by the TV's approximate location. */
object Weather {
    private const val NAIROBI_LAT = -1.2864
    private const val NAIROBI_LON = 36.8172

    private data class Place(val lat: Double, val lon: Double, val city: String?)

    @Volatile private var place: Place? = null
    @Volatile private var placeTime = 0L

    /** Approximate place from the public IP, cached for 6 hours. */
    private fun place(): Place {
        val cached = place
        if (cached != null && System.currentTimeMillis() - placeTime < 6 * 3600_000L) return cached
        val found = try {
            val loc = JSONObject(Net.getText("https://ipapi.co/json/", 64 * 1024))
            val lat = loc.optDouble("latitude", Double.NaN)
            val lon = loc.optDouble("longitude", Double.NaN)
            val city = loc.optString("city", "").trim().take(40).takeIf { it.isNotEmpty() && it.all { c -> c.isLetter() || c in " -'." } }
            if (lat in -90.0..90.0 && lon in -180.0..180.0) Place(lat, lon, city) else null
        } catch (_: Exception) { null }
        val result = found ?: cached ?: Place(NAIROBI_LAT, NAIROBI_LON, null)
        if (found != null) { place = found; placeTime = System.currentTimeMillis() }
        return result
    }

    /** Returns e.g. "17°, partly cloudy" and "Nairobi", or null when offline. Call off the main thread. */
    fun current(): WeatherInfo? = try {
        val p = place()
        val lat = "%.3f".format(java.util.Locale.US, p.lat)
        val lon = "%.3f".format(java.util.Locale.US, p.lon)
        val json = JSONObject(
            Net.getText("https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,weather_code", 64 * 1024)
        ).getJSONObject("current")
        val temp = json.getDouble("temperature_2m").roundToInt()
        WeatherInfo("$temp°, ${describe(json.getInt("weather_code"))}", p.city)
    } catch (_: Exception) { null }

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
