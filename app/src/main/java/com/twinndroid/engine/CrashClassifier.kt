package com.twinndroid.engine

import com.twinndroid.install.LaunchLog

/** Why a clone did not start, in terms the "Why won't it start?" screen can explain. */
enum class CrashCause { SIGNATURE_CHECK, ANTI_TAMPER, MISSING_PART, PERMISSION, STARTED_FINE, UNKNOWN }

/** [evidence] is the one log line that settled the cause (or the `AM: Error` line); [lines] is the log without the ALIVE/DEAD header. */
data class CrashResult(val cause: CrashCause, val evidence: String?, val lines: List<String>)

/**
 * Turns the output of a test launch (`ALIVE`/`DEAD`, then `AM:` lines, then `logcat -v threadtime` lines)
 * into a plain cause. Pure, so it is tested without a phone.
 *
 * The rules only read the crash itself: the Java crash block (with its `Caused by:` lines), the native
 * crash dump block, and the `AM: Error` lines. Other lines of the app, like a handled warning, never decide the cause.
 */
object CrashClassifier {
    private const val MAX_LINES = 400

    // Checked in this order, first match wins. Anti-tamper goes before signature because
    // protection libraries also read and compare signatures. Anti-tamper is the library list from TamperScan.
    private val SIGNATURE = Regex(
        "(?i)(signatures?\\s+(mismatch|do(es)?\\s+not\\s+match|verification\\s+failed|check\\s+failed|is\\s+invalid)|" +
            "invalid\\s+signature|getPackageInfo.*GET_SIGNATURES|GET_SIGNATURES.*getPackageInfo|" +
            "(certificate|signing\\s+key)\\s+mismatch)",
    )
    private val MISSING = Regex(
        "(NameNotFoundException:\\s*(com\\.google\\.android\\.(gms|gsf)|com\\.android\\.vending)\\b|" +
            "ClassNotFoundException:.*com\\.google\\.android\\.gms|" +
            "GooglePlayServices(NotAvailable|Repairable)Exception|" +
            "(?i:Google Play services\\s+(is\\s+)?(missing|not\\s+available|not\\s+installed|out\\s+of\\s+date))|" +
            "UnsatisfiedLinkError:.*dlopen failed.*not found|" +
            "Resources[$]NotFoundException|" +
            "ClassNotFoundException:\\s*Didn't find class|" +
            "NoClassDefFoundError)",
    )
    private val PERMISSION = Regex("(SecurityException|Permission Denial:)")
    private val NATIVE_LOAD = Regex("at java\\.lang\\.(Runtime\\.nativeLoad|Runtime\\.loadLibrary0|System\\.loadLibrary)\\(")

    private fun isAntiTamper(line: String): Boolean {
        val l = line.lowercase()
        return TamperScan.SHIELD_LIBRARIES.any { l.contains(it) }
    }

    private val RULES: List<Pair<CrashCause, (String) -> Boolean>> = listOf(
        CrashCause.ANTI_TAMPER to ::isAntiTamper,
        CrashCause.SIGNATURE_CHECK to { l -> SIGNATURE.containsMatchIn(l) },
        CrashCause.MISSING_PART to { l -> MISSING.containsMatchIn(l) },
        CrashCause.PERMISSION to { l -> PERMISSION.containsMatchIn(l) },
    )

    fun classify(packageName: String, output: String): CrashResult {
        val all = output.lines().map { it.trimEnd() }.filter { it.isNotBlank() }
        val header = all.firstOrNull()?.trim()
        val alive = header == "ALIVE"
        val body = if (header == "ALIVE" || header == "DEAD") all.drop(1) else all
        val lines = body.takeLast(MAX_LINES)

        val amErrors = body.filter { it.startsWith("AM: Error:") }
        val entries = LaunchLog.parse(body)

        val pkg = Regex.escape(packageName)
        val startProc = Regex("^Start proc (\\d+):$pkg/")
        val processLine = Regex("^Process: $pkg(,| |$)")

        // Our process ids come from Start proc and from our crash blocks.
        val pids = HashSet<Int>()
        for (e in entries) if (e.tag == "ActivityManager") startProc.find(e.msg)?.let { pids += it.groupValues[1].toInt() }

        // The crash evidence: our Java crash blocks and our native crash dump blocks.
        val crash = LinkedHashSet<Int>()
        for ((i, e) in entries.withIndex()) {
            if (e.tag == "AndroidRuntime" && e.msg.startsWith("FATAL EXCEPTION")) {
                var j = i + 1
                while (j < entries.size && entries[j].tag == "AndroidRuntime" && entries[j].pid == e.pid &&
                    !entries[j].msg.startsWith("FATAL EXCEPTION")
                ) j++
                if ((i until j).any { processLine.containsMatchIn(entries[it].msg) }) {
                    pids += e.pid
                    for (k in i until j) crash += k
                }
            }
        }
        val tombstone = LaunchLog.tombstoneIndexes(entries, packageName)
        crash += tombstone
        val nativeSignal = entries.any { it.pid in pids && it.tag == "libc" && it.msg.startsWith("Fatal signal") }
        val crashed = crash.isNotEmpty() || nativeSignal

        if (alive && !crashed && amErrors.isEmpty()) return CrashResult(CrashCause.STARTED_FINE, null, lines)

        val evidenceLines = crash.sorted().map { entries[it].raw } + amErrors
        for ((cause, matches) in RULES) {
            evidenceLines.firstOrNull(matches)?.let { return CrashResult(cause, it.trim(), lines) }
        }
        // Some protections (Supercell's on Android 16) throw while their own library loads. The stack trace
        // then only shows Runtime.nativeLoad, and the library's name is in our last nativeloader line before it.
        val firstCrash = crash.minOrNull()
        if (firstCrash != null && crash.any { entries[it].msg.contains(NATIVE_LOAD) }) {
            entries.subList(0, firstCrash)
                .lastOrNull { it.pid in pids && it.tag == "nativeloader" && it.msg.startsWith("Load ") }
                ?.takeIf { isAntiTamper(it.msg) }
                ?.let { return CrashResult(CrashCause.ANTI_TAMPER, it.raw.trim(), lines) }
        }
        // No crash block to read (for example a process that quit by itself): only an unmistakable
        // protection library in one of our warnings or errors still counts.
        entries.firstOrNull { it.pid in pids && it.level in "WEF" && isAntiTamper(it.raw) }
            ?.let { return CrashResult(CrashCause.ANTI_TAMPER, it.raw.trim(), lines) }

        val evidence = amErrors.firstOrNull() ?: evidenceLines.firstOrNull { it.contains("Exception") || it.contains("Error:") }?.trim()
        return CrashResult(CrashCause.UNKNOWN, evidence, lines)
    }
}
