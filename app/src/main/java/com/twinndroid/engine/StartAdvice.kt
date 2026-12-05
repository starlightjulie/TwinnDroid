package com.twinndroid.engine

import com.twinndroid.data.IssueFields

/** Which suggestion buttons the "Why won't it start?" sheet shows. */
data class StartSuggestions(val space: Boolean, val sandbox: Boolean, val lab: Boolean, val report: Boolean) {
    val any: Boolean get() = space || sandbox || lab || report
}

/** The pure decisions behind the "Why won't it start?" sheet, kept apart from the UI so they can be tested. */
object StartAdvice {
    /** A space can take an app when the phone allows at least one (-1 means no limit). Unknown counts as no. */
    fun spaceAllowed(limit: Int?): Boolean = limit != null && (limit > 0 || limit == -1)

    /**
     * Buttons for a [cause]. A clone that started fine needs none. [canTrySpace] is already true only when the
     * original is installed and spaces are allowed. A null [cause] is the check without Shizuku, where the
     * tamper scan is all there is, so every way out is offered.
     */
    fun suggestions(cause: CrashCause?, canTrySpace: Boolean): StartSuggestions =
        if (cause == CrashCause.STARTED_FINE) StartSuggestions(false, false, false, false)
        else StartSuggestions(space = canTrySpace, sandbox = true, lab = true, report = true)

    /** The plain-English cause used in a report. The form is read on GitHub, so it isn't translated. */
    fun causeText(cause: CrashCause): String = when (cause) {
        CrashCause.SIGNATURE_CHECK -> "The app checks its own signature"
        CrashCause.ANTI_TAMPER -> "Anti-tamper protection"
        CrashCause.MISSING_PART -> "A part it needs is missing"
        CrashCause.PERMISSION -> "A permission was refused"
        CrashCause.STARTED_FINE -> "It started and kept running"
        CrashCause.UNKNOWN -> "Unknown cause"
    }

    /** Form fields for "Report this app" after a check. The app is the original, as in the editor's report. */
    fun reportPrefill(
        sourceLabel: String,
        sourcePackage: String,
        sourceVersion: String?,
        cause: CrashCause?,
        evidence: String?,
        tamper: String?,
    ): Map<String, String> = buildMap {
        put(IssueFields.APP_NAME, sourceLabel)
        put(IssueFields.PACKAGE, sourcePackage)
        sourceVersion?.let { put(IssueFields.APP_VERSION, it) }
        tamper?.let { put(IssueFields.TAMPER, it) }
        put(IssueFields.PROBLEM, IssueFields.PROBLEM_OPTIONS[1])
        put(IssueFields.TRIED, IssueFields.TRIED_OPTIONS[0])
        if (cause != null) {
            put(
                IssueFields.WHAT_HAPPENED,
                buildString {
                    append("Why won't it start? check: ").append(causeText(cause))
                    if (!evidence.isNullOrBlank()) append("\n").append(evidence.trim())
                },
            )
        }
    }
}
