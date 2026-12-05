package com.twinndroid.lab.ui

/** One launchable app on the phone, as the Add app sheet lists it. */
data class PickApp(val packageName: String, val label: String, val isSystem: Boolean)

/**
 * Pure helpers for the Add app sheet and the name dialogs. No Android classes, so they run in
 * plain JVM tests.
 */
object AppFilter {
    const val SELF = "com.twinndroid.lab"
    const val MAX_SPACE_NAME = 30

    /**
     * What the sheet shows. Lab itself is never listed. [preselect], if the phone has it, is
     * always first, whatever the search or the system toggle say. The rest are filtered by
     * [query] (case-insensitive, on label and package) and hide system apps unless
     * [showSystem], then sorted by label.
     */
    fun filter(all: List<PickApp>, query: String, showSystem: Boolean, preselect: String?): List<PickApp> {
        val usable = all.filter { it.packageName != SELF }
        val pinned = preselect?.let { p -> usable.firstOrNull { it.packageName == p } }
        val q = query.trim()
        val rest = usable.asSequence()
            .filter { it.packageName != pinned?.packageName }
            .filter { showSystem || !it.isSystem }
            .filter { q.isEmpty() || it.label.contains(q, ignoreCase = true) || it.packageName.contains(q, ignoreCase = true) }
            .sortedBy { it.label.lowercase() }
            .toList()
        return if (pinned != null) listOf(pinned) + rest else rest
    }

    /** Trims, caps at [MAX_SPACE_NAME] characters and trims again. Blank stays blank (the engine then uses the default name). */
    fun cleanName(raw: String): String = raw.trim().take(MAX_SPACE_NAME).trim()
}
