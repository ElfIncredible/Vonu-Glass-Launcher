package com.glass.launcher.data

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * The launcher's only way onto the network: HTTPS to a fixed list of hosts, with
 * timeouts and a size cap on every response. Redirects are followed by hand so
 * they cannot leave the list.
 */
object Net {
    const val USER_AGENT = "VonuGlassLauncher/1.1 (+https://github.com/ElfIncredible/Vonu-Glass-Launcher)"

    private val ALLOWED_HOSTS = setOf(
        "ipapi.co",                  // approximate location (city, coordinates) from the TV's IP
        "api.open-meteo.com",        // weather
        "commons.wikimedia.org",     // wallpaper list and credits
        "upload.wikimedia.org",      // wallpaper images
    )

    fun allowed(url: URL): Boolean = url.protocol == "https" && url.host in ALLOWED_HOSTS

    /** GETs [address] and returns at most [maxBytes] bytes, or throws. Call off the main thread. */
    fun get(address: String, maxBytes: Int = 512 * 1024): ByteArray {
        var url = URL(address)
        repeat(4) {
            if (!allowed(url)) throw IOException("Blocked host or scheme: ${url.protocol}://${url.host}")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 6_000
                readTimeout = 10_000
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", USER_AGENT)
            }
            try {
                when (val code = conn.responseCode) {
                    in 200..299 -> {
                        val declared = conn.contentLengthLong
                        if (declared > maxBytes) throw IOException("Response too large: $declared bytes")
                        return readCapped(conn, maxBytes)
                    }
                    in 300..399 -> {
                        val next = conn.getHeaderField("Location") ?: throw IOException("Redirect without location")
                        url = URL(url, next)
                    }
                    else -> throw IOException("HTTP $code")
                }
            } finally {
                conn.disconnect()
            }
        }
        throw IOException("Too many redirects")
    }

    fun getText(address: String, maxBytes: Int = 512 * 1024): String = String(get(address, maxBytes), Charsets.UTF_8)

    private fun readCapped(conn: HttpURLConnection, maxBytes: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(16 * 1024)
        conn.inputStream.use { input ->
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                if (out.size() + n > maxBytes) throw IOException("Response over $maxBytes bytes")
                out.write(buf, 0, n)
            }
        }
        return out.toByteArray()
    }
}
