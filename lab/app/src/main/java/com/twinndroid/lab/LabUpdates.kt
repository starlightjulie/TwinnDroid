package com.twinndroid.lab

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Lab's own update check. It only asks GitHub whether a newer Lab release exists; it never
 * downloads or installs anything. The dialog sends the user to [RELEASE_URL] in the browser.
 */
object LabUpdates {
    const val RELEASE_URL = "https://github.com/starlightjulie/TwinnDroid/releases/latest"
    const val ASSET = "TwinnDroid_Lab.apk"
    private const val API_URL = "https://api.github.com/repos/starlightjulie/TwinnDroid/releases/latest"
    private const val TIMEOUT_MS = 8000

    // Case-sensitive "TwinnDroid Lab", a space, then 2 to 4 numeric parts. A suffix such as -beta is ignored.
    // It has to start a line (leading spaces and markdown markers like -, *, #, >, ** are fine), so a
    // sentence that merely mentions a future version doesn't count.
    private val LAB_LINE = Regex("""(?m)^[ \t\-*#>+_]*TwinnDroid Lab (\d+(?:\.\d+){1,3})(?![\d.]*\d)""")

    /** The Lab version named in release [notes], or null when there is no `TwinnDroid Lab x.y.z` text. */
    fun labVersion(notes: String): String? = LAB_LINE.find(notes)?.groupValues?.get(1)

    /** True when [remote] is a higher version than [current]. Missing parts count as 0; bad input is false. */
    fun isNewer(remote: String, current: String): Boolean {
        val r = parts(remote) ?: return false
        val c = parts(current) ?: return false
        for (i in 0 until maxOf(r.size, c.size)) {
            val a = r.getOrElse(i) { 0 }
            val b = c.getOrElse(i) { 0 }
            if (a != b) return a > b
        }
        return false
    }

    private fun parts(version: String): List<Int>? {
        val p = version.split(".")
        if (p.size !in 2..4) return null
        return p.map { it.toIntOrNull()?.takeIf { n -> n >= 0 } ?: return null }
    }

    /** The release decision on already-parsed fields: the new version, or null for "no prompt". */
    fun pick(draft: Boolean, prerelease: Boolean, assetNames: List<String>, body: String, current: String): String? {
        if (draft || prerelease) return null
        if (ASSET !in assetNames) return null
        val version = labVersion(body) ?: return null
        return if (isNewer(version, current)) version else null
    }

    /** Asks GitHub for the latest release. Returns the newer Lab version, or null for anything else, failures included. */
    suspend fun check(current: String): String? = withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(API_URL).openConnection() as HttpURLConnection).apply {
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                requestMethod = "GET"
                setRequestProperty("User-Agent", "TwinnDroidLab/$current")
                setRequestProperty("Accept", "application/vnd.github+json")
            }
            if (conn.responseCode != 200) return@withContext null
            val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
            val assets = json.optJSONArray("assets")
            val names = (0 until (assets?.length() ?: 0)).mapNotNull { assets?.optJSONObject(it)?.optString("name") }
            pick(
                draft = json.optBoolean("draft", false),
                prerelease = json.optBoolean("prerelease", false),
                assetNames = names,
                body = json.optString("body", ""),
                current = current,
            )
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Throwable) {
            null
        } finally {
            conn?.disconnect()
        }
    }
}
