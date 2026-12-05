package com.twinndroid.install

/** Picks the lines of a `logcat -v threadtime` capture that belong to one app. Pure, so it's tested without a phone. */
object LaunchLog {
    internal val LINE = Regex("^\\d\\d-\\d\\d \\d\\d:\\d\\d:\\d\\d\\.\\d+\\s+(\\d+)\\s+\\d+\\s+([VDIWEF])\\s+(.+?)\\s*: (.*)$")

    internal class Entry(val raw: String, val pid: Int, val level: Char, val tag: String, val msg: String)

    /** The threadtime lines among [lines], parsed. Anything else (AM: lines, noise) is skipped. */
    internal fun parse(lines: List<String>): List<Entry> = lines.mapNotNull { l ->
        LINE.find(l)?.let { Entry(l, it.groupValues[1].toInt(), it.groupValues[2][0], it.groupValues[3], it.groupValues[4]) }
    }

    /**
     * Indexes of the native crash dump (tombstone) blocks that belong to [pkg]. crash_dump logs them under tag
     * `DEBUG` with its own pid, from a `*** *** ***` line until its next one. A block counts when its
     * `>>> pkg <<<` line names the package exactly.
     */
    internal fun tombstoneIndexes(entries: List<Entry>, pkg: String): Set<Int> {
        val target = Regex(">>> ${Regex.escape(pkg)}(:[^ ]*)? <<<")
        val out = HashSet<Int>()
        for ((i, e) in entries.withIndex()) {
            if (e.tag != "DEBUG" || !e.msg.startsWith("*** *** ***")) continue
            val block = arrayListOf(i)
            for (j in i + 1 until entries.size) {
                val n = entries[j]
                if (n.tag != "DEBUG" || n.pid != e.pid) continue
                if (n.msg.startsWith("*** *** ***")) break
                block += j
            }
            if (block.any { target.containsMatchIn(entries[it].msg) }) out += block
        }
        return out
    }

    /** Process ids from `pidof` output. */
    fun parsePids(pidof: String): Set<Int> =
        pidof.trim().split(Regex("\\s+")).mapNotNull { it.toIntOrNull() }.toSet()

    /** The real uid from the text of `/proc/<pid>/status`, or null. */
    fun uidOf(status: String): Int? = Regex("(?m)^Uid:\\s+(\\d+)").find(status)?.groupValues?.get(1)?.toIntOrNull()

    /** Whether a uid belongs to the main user (user 0): apps there are 10000..99999. */
    fun isUser0(uid: Int): Boolean = uid in 0 until 100000

    /** [pkg] as a whole package name: `com.foo` doesn't match `com.foobar` or `com.foo.bar`. */
    internal fun naming(pkg: String) = Regex("(?<![A-Za-z0-9_.])${Regex.escape(pkg)}(?![A-Za-z0-9_]|\\.[A-Za-z0-9_])")

    /** The most bytes a test launch reply may carry, well under binder's 1 MB limit. */
    const val MAX_REPLY_BYTES = 256 * 1024

    /** [lines] joined, cut to whole lines so the result stays within [maxBytes]. The first line is always kept. */
    fun capReply(lines: List<String>, maxBytes: Int = MAX_REPLY_BYTES): String {
        val out = StringBuilder()
        var used = 0
        for ((i, l) in lines.withIndex()) {
            val n = l.toByteArray(Charsets.UTF_8).size + (if (i > 0) 1 else 0)
            if (i > 0 && used + n > maxBytes) break
            if (i > 0) out.append('\n')
            out.append(l)
            used += n
        }
        return out.toString()
    }

    fun filter(lines: List<String>, pkg: String, extraPids: Set<Int>, systemPids: Set<Int> = emptySet(), cap: Int = 400): List<String> {
        val entries = parse(lines)
        val named = naming(pkg)
        val start = Regex("^Start proc (\\d+):${Regex.escape(pkg)}/u0a")
        val pids = HashSet<Int>(extraPids)
        for (e in entries) if (e.tag == "ActivityManager" && e.pid in systemPids) start.find(e.msg)?.let { pids += it.groupValues[1].toInt() }

        val keep = BooleanArray(entries.size)
        for ((i, e) in entries.withIndex()) {
            if (e.pid in pids || (e.tag == "ActivityManager" && e.pid in systemPids && start.containsMatchIn(e.msg)) || ((e.tag == "libc" || e.tag == "DEBUG") && named.containsMatchIn(e.msg))) keep[i] = true
        }
        // A crash block: the FATAL EXCEPTION line and the AndroidRuntime lines after it from the same process
        val processLine = Regex("^Process: ${Regex.escape(pkg)}(,| |$)")
        var i = 0
        while (i < entries.size) {
            val e = entries[i]
            if (e.tag == "AndroidRuntime" && e.msg.startsWith("FATAL EXCEPTION")) {
                var j = i + 1
                while (j < entries.size && entries[j].tag == "AndroidRuntime" && entries[j].pid == e.pid && !entries[j].msg.startsWith("FATAL EXCEPTION")) j++
                if ((i until j).any { processLine.containsMatchIn(entries[it].msg) }) for (k in i until j) keep[k] = true
                i = j
            } else i++
        }
        for (k in tombstoneIndexes(entries, pkg)) keep[k] = true
        return entries.filterIndexed { idx, _ -> keep[idx] }.map { it.raw }.takeLast(cap)
    }
}
