package com.twinndroid.data

import com.twinndroid.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL

/** A newer TwinnDroid release found on GitHub. */
data class AppUpdate(
    val version: String,
    val title: String,
    val notes: String,
    /** Direct link to the official APK, or null when the release has no acceptable one. */
    val apkUrl: String? = null,
)

/** Result of looking for a release asset. */
sealed interface AssetLookup {
    data class Found(val url: String) : AssetLookup
    /** The latest release was fetched but doesn't carry the asset. */
    data object NotAttached : AssetLookup
    /** Offline, GitHub said no, or the answer couldn't be read. */
    data object Failed : AssetLookup
}

/**
 * Checks the official GitHub repo for a newer release. It only ever talks to GitHub's public API.
 * The release page link is always [LATEST_RELEASE_URL]. The only link taken from the response is
 * the APK address, and [pickAsset] accepts it only when the asset is named exactly the wanted name
 * (`TwinnDroid.apk` or `TwinnDroid_Lab.apk`) and the address is exactly
 * `[DOWNLOAD_PREFIX]<tag>/<name>` (https, github.com, no login part, port, query, encoding or dot
 * segments).
 */
object UpdateChecker {
    const val REPO = "starlightjulie/TwinnDroid"
    const val LATEST_RELEASE_URL = "https://github.com/$REPO/releases/latest"
    /** The list of all releases; Lab's APK is only on the release it shipped with, not always the latest. */
    const val RELEASES_URL = "https://github.com/$REPO/releases"
    /** Every update APK must start with this exact address. */
    const val DOWNLOAD_PREFIX = "https://github.com/$REPO/releases/download/"
    private const val API_URL = "https://api.github.com/repos/$REPO/releases/latest"

    suspend fun check(currentVersion: String): AppUpdate? = withContext(Dispatchers.IO) {
        runCatching {
            val json = fetchLatestRelease(currentVersion) ?: return@runCatching null
            val tag = json["tag_name"]?.jsonPrimitive?.contentOrNull?.removePrefix("v") ?: return@runCatching null
            if (compare(tag, currentVersion) <= 0) return@runCatching null
            AppUpdate(
                version = tag,
                title = json["name"]?.jsonPrimitive?.contentOrNull ?: "TwinnDroid $tag",
                notes = plainText(json["body"]?.jsonPrimitive?.contentOrNull.orEmpty()),
                apkUrl = pickAsset(json, ApkSpecs.TWINNDROID.assetName),
            )
        }.getOrNull()
    }

    /**
     * The official address of [assetName] on the latest release (not a draft, not a prerelease),
     * or null when there is no such release, it lacks that asset, or the request fails.
     */
    suspend fun latestAssetUrl(assetName: String): String? = (latestAsset(assetName) as? AssetLookup.Found)?.url

    /** Like [latestAssetUrl], but says whether the release lacks the asset or the lookup itself failed. */
    suspend fun latestAsset(assetName: String): AssetLookup = withContext(Dispatchers.IO) {
        runCatching { lookup(fetchLatestRelease(BuildConfig.VERSION_NAME), assetName) }
            .getOrElse { AssetLookup.Failed }
    }

    /** Pure mapping: no release fetched is a failure; a fetched release without a good asset is not attached. */
    fun lookup(release: JsonObject?, assetName: String): AssetLookup {
        if (release == null) return AssetLookup.Failed
        val url = pickAsset(release, assetName) ?: return AssetLookup.NotAttached
        return AssetLookup.Found(url)
    }

    /** The latest release's JSON, or null when GitHub says no, or it is a draft or prerelease. */
    private fun fetchLatestRelease(userAgentVersion: String): JsonObject? {
        val conn = (URL(API_URL).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8_000
            readTimeout = 8_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "TwinnDroid/$userAgentVersion")
        }
        try {
            if (conn.responseCode != 200) return null
            val json = Json.parseToJsonElement(conn.inputStream.bufferedReader().readText()).jsonObject
            if (json["draft"]?.jsonPrimitive?.booleanOrNull == true) return null
            if (json["prerelease"]?.jsonPrimitive?.booleanOrNull == true) return null
            return json
        } finally {
            conn.disconnect()
        }
    }

    /**
     * Picks one APK out of a release's assets: the asset must be named exactly [assetName] and its
     * address must be exactly `DOWNLOAD_PREFIX<tag>/<assetName>` on github.com over https, with no
     * login part, port, query, fragment, percent-encoding or dot segments.
     * Returns null when nothing qualifies.
     */
    fun pickAsset(release: JsonObject, assetName: String): String? {
        if (!isKnownAsset(assetName)) return null
        val assets = release["assets"] as? JsonArray ?: return null
        for (asset in assets) {
            val obj = asset as? JsonObject ?: continue
            val name = (obj["name"] as? JsonPrimitive)?.contentOrNull
            if (name != assetName) continue
            val url = (obj["browser_download_url"] as? JsonPrimitive)?.contentOrNull ?: continue
            if (isOfficialAssetUrl(url, assetName)) return url
        }
        return null
    }

    /** Only the two official asset names are ever accepted. */
    private fun isKnownAsset(assetName: String) =
        assetName == ApkSpecs.TWINNDROID.assetName || assetName == ApkSpecs.LAB.assetName

    internal fun isOfficialAssetUrl(url: String, assetName: String): Boolean {
        if (!isKnownAsset(assetName)) return false
        if (!url.startsWith(DOWNLOAD_PREFIX)) return false
        val uri = try { URI(url) } catch (_: Exception) { return false }
        if (uri.scheme != "https" || uri.host != "github.com") return false
        if (uri.rawUserInfo != null || uri.port != -1) return false
        if (uri.rawQuery != null || uri.rawFragment != null) return false
        val path = uri.rawPath ?: return false
        if (path.contains('%') || path.contains('\\')) return false
        val rest = path.removePrefix("/$REPO/releases/download/")
        if (rest == path) return false
        val parts = rest.split('/')
        if (parts.size != 2 || parts[1] != assetName) return false
        val tag = parts[0]
        return tag.isNotEmpty() && tag != "." && tag != ".." && tag.none { it.isISOControl() || it.isWhitespace() }
    }

    /** Compares dotted version names numerically ("1.1.10" > "1.1.9"). */
    fun compare(a: String, b: String): Int {
        val x = a.split('.', '-').map { it.toIntOrNull() ?: 0 }
        val y = b.split('.', '-').map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(x.size, y.size)) {
            val d = x.getOrElse(i) { 0 } - y.getOrElse(i) { 0 }
            if (d != 0) return d
        }
        return 0
    }

    /** Turns the release's Markdown into readable plain text for the dialog. */
    private fun plainText(md: String): String = md
        .replace(Regex("\\[([^\\]]+)]\\([^)]+\\)"), "$1")
        .replace(Regex("(?m)^#{1,6}\\s*"), "")
        .replace(Regex("\\*\\*([^*]+)\\*\\*"), "$1")
        .replace(Regex("`([^`]+)`"), "$1")
        .replace(Regex("(?m)^\\s*[-*]\\s+"), "• ")
        .replace(Regex("\n{3,}"), "\n\n")
        .trim()
}
