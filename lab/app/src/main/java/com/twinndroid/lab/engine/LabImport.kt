package com.twinndroid.lab.engine

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.ZipException
import java.util.zip.ZipFile

/** Who an APK says it is. [split] is null for a base APK. */
data class ApkIdentity(val packageName: String, val split: String?)

/**
 * Turns a picked .apk, .apks, .xapk or .apkm file into a folder the engine can install from: `base.apk`
 * with any `split_*.apk` pieces next to it. Plain JVM code, so it runs in unit tests.
 */
object LabImport {
    enum class Problem { NOT_AN_APP, WRONG_CPU }

    class ImportException(val problem: Problem) : Exception(problem.name)

    private val CPUS = setOf("arm64_v8a", "armeabi_v7a", "armeabi", "x86", "x86_64", "mips", "mips64", "riscv64")

    /**
     * Unpacks [picked] into [dest] and returns the base APK. Pieces for another CPU than [abis] (like
     * "arm64-v8a") are left out. OBB files and metadata in a bundle are ignored.
     */
    fun unpack(picked: File, dest: File, abis: List<String>): File {
        dest.mkdirs()
        val base = File(dest, "base.apk")
        try {
            ZipFile(picked).use { zip ->
                if (zip.getEntry(MANIFEST) != null) {
                    // A plain APK. A lone piece of a split app can't run by itself.
                    if (identify(picked)?.split != null) throw ImportException(Problem.NOT_AN_APP)
                    picked.copyTo(base, overwrite = true)
                    return base
                }
                unpackBundle(zip, dest, base, abis.map { it.replace('-', '_') })
            }
        } catch (e: ZipException) {
            throw ImportException(Problem.NOT_AN_APP)
        }
        return base
    }

    private fun unpackBundle(zip: ZipFile, dest: File, base: File, cpus: List<String>) {
        var entries = zip.entries().asSequence().filter { !it.isDirectory && it.name.endsWith(".apk", ignoreCase = true) }.toList()
        // A bundletool .apks also carries whole APKs for old phones; the pieces are what we want.
        if (entries.any { it.name.startsWith("splits/") }) entries = entries.filter { it.name.startsWith("splits/") }

        var owner: String? = null
        val seen = HashSet<String>()
        var cpuPieces = 0
        var cpuMatches = 0
        for (entry in entries.sortedBy { it.name }) {
            val tmp = File(dest, "piece.tmp")
            zip.getInputStream(entry).use { i -> tmp.outputStream().use { i.copyTo(it) } }
            val id = identify(tmp)
            val split = id?.split
            val cpu = split?.split('.')?.lastOrNull()?.takeIf { it in CPUS }
            if (cpu != null) cpuPieces++
            when {
                id == null || (cpu != null && cpu !in cpus) -> tmp.delete()
                // The first of each wins: later ones are variants for newer Android versions.
                split == null -> if (owner == null) { owner = id.packageName; tmp.renameTo(base) } else tmp.delete()
                !seen.add(split) -> tmp.delete()
                else -> {
                    if (cpu != null) cpuMatches++
                    tmp.renameTo(File(dest, "split_" + split.replace(Regex("[^A-Za-z0-9._-]"), "_") + ".apk"))
                }
            }
        }
        if (owner == null) throw ImportException(Problem.NOT_AN_APP)
        if (cpuPieces > 0 && cpuMatches == 0) throw ImportException(Problem.WRONG_CPU)
    }

    /** Reads the package and split name out of an APK, or null if it isn't one. */
    fun identify(apk: File): ApkIdentity? = try {
        ZipFile(apk).use { zip -> zip.getEntry(MANIFEST)?.let { e -> parseManifest(zip.getInputStream(e).use { it.readBytes() }) } }
    } catch (e: Exception) {
        null
    }

    private const val MANIFEST = "AndroidManifest.xml"
    private const val STRING_POOL = 0x0001
    private const val START_ELEMENT = 0x0102
    private const val UTF8 = 0x100

    /** Android's binary XML, just far enough to read the attributes of the first element, `<manifest>`. */
    internal fun parseManifest(bytes: ByteArray): ApkIdentity? {
        val b = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        fun u16(at: Int) = b.getShort(at).toInt() and 0xFFFF
        var strings: (Int) -> String? = { null }
        var pos = u16(2)
        while (pos + 8 <= bytes.size) {
            val size = b.getInt(pos + 4)
            if (size < 8) return null
            when (u16(pos)) {
                STRING_POOL -> {
                    val chunk = pos
                    val count = b.getInt(chunk + 8)
                    val utf8 = b.getInt(chunk + 16) and UTF8 != 0
                    val data = chunk + b.getInt(chunk + 20)
                    val index = chunk + u16(chunk + 2)
                    strings = { i -> if (i in 0 until count) readString(b, data + b.getInt(index + i * 4), utf8) else null }
                }
                START_ELEMENT -> {
                    val body = pos + 16
                    if (strings(b.getInt(body + 4)) != "manifest") return null
                    val first = body + u16(body + 8)
                    val step = u16(body + 10)
                    val attrs = (0 until u16(body + 12)).associate { i ->
                        val a = first + i * step
                        strings(b.getInt(a + 4)) to strings(b.getInt(a + 8))
                    }
                    val pkg = attrs["package"]?.takeIf { it.isNotBlank() } ?: return null
                    return ApkIdentity(pkg, attrs["split"]?.takeIf { it.isNotBlank() })
                }
            }
            pos += size
        }
        return null
    }

    private fun readString(b: ByteBuffer, start: Int, utf8: Boolean): String {
        var at = start
        fun u8() = b.get(at++).toInt() and 0xFF
        fun u16() = (b.getShort(at).toInt() and 0xFFFF).also { at += 2 }
        return if (utf8) {
            // Length in characters, then in bytes. Each takes one byte, or two when the top bit is set.
            if (u8() and 0x80 != 0) at++
            val first = u8()
            val len = if (first and 0x80 != 0) ((first and 0x7F) shl 8) or u8() else first
            String(ByteArray(len) { b.get(at + it) }, Charsets.UTF_8)
        } else {
            val first = u16()
            val len = if (first and 0x8000 != 0) ((first and 0x7FFF) shl 16) or u16() else first
            String(CharArray(len) { b.getChar(at + it * 2) })
        }
    }
}
