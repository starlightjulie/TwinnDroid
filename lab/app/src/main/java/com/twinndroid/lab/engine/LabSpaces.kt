package com.twinndroid.lab.engine

/**
 * Pure helpers for named spaces. No Android classes, so they run in plain JVM tests.
 *
 * Names are stored as a tiny text format: one `id<TAB>name` per line.
 * Tabs and line breaks are stripped from names when encoding.
 */
object LabSpaces {
    /** Smallest id that is not in [existing]. */
    fun nextId(existing: Set<Int>): Int {
        var id = 0
        while (id in existing) id++
        return id
    }

    fun defaultName(id: Int): String = "Lab ${id + 1}"

    fun encode(names: Map<Int, String>): String =
        names.entries.joinToString("\n") { (id, name) ->
            "$id\t${name.filterNot { it == '\t' || it == '\n' || it == '\r' }}"
        }

    /** Reads what [encode] wrote. Skips malformed lines; garbage or "" gives an empty map. */
    fun decode(json: String): Map<Int, String> {
        val out = LinkedHashMap<Int, String>()
        for (raw in json.split('\n')) {
            val line = raw.trimEnd('\r')
            val tab = line.indexOf('\t')
            if (tab <= 0) continue
            val id = line.substring(0, tab).toIntOrNull() ?: continue
            if (id < 0) continue
            out[id] = line.substring(tab + 1)
        }
        return out
    }

    /** Space 0 is the first one and always stays. */
    fun canDelete(id: Int): Boolean = id != 0

    /** Which space to show after [deleted] goes away: space 0 if it is there, else the first left. */
    fun fallback(ids: List<Int>, deleted: Int): Int {
        val left = ids.filter { it != deleted }
        return if (0 in left) 0 else left.firstOrNull() ?: 0
    }
}
