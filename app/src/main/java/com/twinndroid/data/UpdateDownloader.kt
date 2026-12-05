package com.twinndroid.data

import android.content.Context
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.UUID
import kotlin.coroutines.coroutineContext

/** What [UpdateDownloader.verify] decided about a downloaded APK. */
sealed interface VerifyResult {
    /** Safe to hand to the installer. */
    data object Ok : VerifyResult

    /** Not signed only by the expected key. */
    data object WrongSigner : VerifyResult

    /** Same version or older than what is installed (only when the spec asks for newer). */
    data object NotNewer : VerifyResult

    /** Could not be read, or is not the expected app. */
    data object Unreadable : VerifyResult
}

/**
 * Downloads an update APK into the app's cache and checks it before anything installs it.
 * Callers must only pass URLs that came from [UpdateChecker.pickAsset].
 */
object UpdateDownloader {
    private const val DIR = "update"

    /**
     * Saves [url] to the cache as `update/<spec.assetName>`, replacing any older file. It downloads to
     * a temp `.part` file of its own first and renames it only once it is complete. [onProgress] gets
     * 0..1, or -1f when the server does not say how big the file is, and is called on an IO thread.
     * Throws [IOException] on a bad response, and removes its own partial file on any failure or
     * cancel. Only the two [ApkSpecs] constants are accepted.
     */
    suspend fun download(context: Context, spec: ApkSpec, url: String, onProgress: (Float) -> Unit): File =
        withContext(Dispatchers.IO) {
            require(isKnownSpec(spec)) { "Unknown APK spec" }
            require(UpdateChecker.isOfficialAssetUrl(url, spec.assetName)) { "Not an official update URL" }
            val dir = File(context.cacheDir, DIR).apply { mkdirs() }
            val finalFile = File(dir, spec.assetName)
            // Each job writes to its own temp file, so a cancelled job can only ever delete its own bytes.
            val out = File(dir, partName(spec.assetName, UUID.randomUUID().toString().take(8)))
            var conn: HttpURLConnection? = null
            try {
                conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15_000
                    readTimeout = 15_000
                    setRequestProperty("User-Agent", "TwinnDroid")
                }
                if (conn.responseCode != 200) throw IOException("HTTP ${conn.responseCode}")
                val total = conn.contentLengthLong
                onProgress(if (total > 0) 0f else -1f)
                conn.inputStream.use { input ->
                    out.outputStream().use { output ->
                        val buf = ByteArray(32 * 1024)
                        var done = 0L
                        while (true) {
                            coroutineContext.ensureActive()
                            val n = input.read(buf)
                            if (n < 0) break
                            output.write(buf, 0, n)
                            done += n
                            onProgress(if (total > 0) (done.toFloat() / total).coerceIn(0f, 1f) else -1f)
                        }
                    }
                }
                coroutineContext.ensureActive()
                // Only a finished download takes the real name; a newer job's rename simply wins.
                if (!out.renameTo(finalFile)) {
                    finalFile.delete()
                    if (!out.renameTo(finalFile)) throw IOException("Could not save the download")
                }
                finalFile
            } catch (t: Throwable) {
                out.delete()
                throw t
            } finally {
                conn?.disconnect()
            }
        }

    /** Reads the APK's own signer and version and decides with [judge]. Never throws. */
    suspend fun verify(context: Context, spec: ApkSpec, apk: File): VerifyResult = withContext(Dispatchers.IO) {
        verifyBlocking(context, spec, apk)
    }

    private fun verifyBlocking(context: Context, spec: ApkSpec, apk: File): VerifyResult = try {
        if (!isKnownSpec(spec)) throw IllegalArgumentException("Unknown APK spec")
        val pm = context.packageManager
        val sdk28 = Build.VERSION.SDK_INT >= 28
        // Android 9 only collects an archive's certificates when GET_SIGNATURES is also set;
        // with GET_SIGNING_CERTIFICATES alone signingInfo comes back null there.
        @Suppress("DEPRECATION")
        val flags = if (sdk28) {
            PackageManager.GET_SIGNING_CERTIFICATES or PackageManager.GET_SIGNATURES
        } else {
            PackageManager.GET_SIGNATURES
        }
        val info = pm.getPackageArchiveInfo(apk.absolutePath, flags)
        if (info == null || info.packageName != spec.packageName) {
            VerifyResult.Unreadable
        } else {
            val signers: List<Signature> = if (sdk28) {
                info.signingInfo?.apkContentsSigners?.toList().orEmpty()
            } else {
                @Suppress("DEPRECATION")
                info.signatures?.toList().orEmpty()
            }
            val installed = if (spec.requireNewer) {
                // The fail-closed guard lives here: if the app is not found this throws and gives
                // Unreadable. judge() itself treats a null version as "nothing installed".
                versionCode(pm.getPackageInfo(spec.packageName, 0))
            } else {
                null
            }
            judge(
                signerSha256 = signers.map { sha256Hex(it.toByteArray()) },
                apkVersionCode = versionCode(info),
                installedVersionCode = installed,
                spec = spec,
            )
        }
    } catch (_: Exception) {
        VerifyResult.Unreadable
    }

    /**
     * Pure decision. Every signer must match the spec's certificate (hex, any case, colons ignored)
     * and an empty list never passes. When the spec wants a newer version, the APK must have a
     * higher version code than [installedVersionCode]; null means not installed, which counts as
     * nothing to be older than.
     */
    fun judge(
        signerSha256: List<String>,
        apkVersionCode: Long,
        installedVersionCode: Long?,
        spec: ApkSpec,
    ): VerifyResult {
        val expected = normalise(spec.certSha256)
        if (expected.isEmpty() || signerSha256.isEmpty()) return VerifyResult.WrongSigner
        if (signerSha256.any { normalise(it) != expected }) return VerifyResult.WrongSigner
        if (spec.requireNewer && installedVersionCode != null && apkVersionCode <= installedVersionCode) {
            return VerifyResult.NotNewer
        }
        return VerifyResult.Ok
    }

    private fun isKnownSpec(spec: ApkSpec) = spec == ApkSpecs.TWINNDROID || spec == ApkSpecs.LAB

    /** Deletes every cached download (startup only: a dialog must use the spec version). */
    fun cleanup(context: Context) {
        File(context.cacheDir, DIR).deleteRecursively()
    }

    /** Deletes only [spec]'s cached download, so TwinnDroid's and Lab's downloads never clear each other. */
    fun cleanup(context: Context, spec: ApkSpec) = cleanupIn(context.cacheDir, spec)

    internal fun cleanupIn(cacheDir: File, spec: ApkSpec) {
        require(isKnownSpec(spec)) { "Unknown APK spec" }
        val dir = File(cacheDir, DIR)
        File(dir, spec.assetName).delete()
        dir.listFiles()?.forEach { if (isPartOf(spec.assetName, it.name)) it.delete() }
    }

    /** The temp name a job downloads to: `<asset>.<token>.part`. */
    internal fun partName(assetName: String, token: String) = "$assetName.$token.part"

    /** True for any temp file made by [partName] for [assetName], whatever its token. */
    internal fun isPartOf(assetName: String, fileName: String) =
        fileName.startsWith("$assetName.") && fileName.endsWith(".part")

    private fun normalise(hex: String) = hex.replace(":", "").uppercase()

    private fun sha256Hex(bytes: ByteArray) =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02X".format(it) }

    private fun versionCode(info: android.content.pm.PackageInfo): Long =
        if (Build.VERSION.SDK_INT >= 28) info.longVersionCode
        else @Suppress("DEPRECATION") info.versionCode.toLong()
}
