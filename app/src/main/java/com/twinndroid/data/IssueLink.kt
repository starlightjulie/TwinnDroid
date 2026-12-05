package com.twinndroid.data

import java.net.URLEncoder

/** Which GitHub issue form a report opens. */
enum class IssueKind(val template: String, val titlePrefix: String) {
    BUG("bug_report.yml", "[Bug]: "),
    SUGGESTION("suggestion.yml", "[Suggestion]: "),
    APP_COMPAT("app_compat.yml", "[App]: "),
}

/** What the app knows about the phone and itself, used to pre-fill the device fields. */
data class DeviceInfo(
    val twinnVersion: String,
    val official: Boolean,
    val android: String,
    val phone: String,
) {
    companion object
}

/** A report as typed in the app. Keys of [fields] are the form field ids in [IssueFields]. */
data class IssueDraft(
    val kind: IssueKind,
    val title: String,
    val fields: Map<String, String>,
)

/** The finished link, and whether some text was cut to make it fit. */
data class IssueResult(val url: String, val trimmed: Boolean)

/**
 * Field ids and fixed option texts used by the forms in `.github/ISSUE_TEMPLATE`.
 * The option texts are written exactly as they appear in the YAML.
 */
object IssueFields {
    const val WHAT_HAPPENED = "what-happened"
    const val EXPECTED = "expected"
    const val STEPS = "steps"
    const val VERSION = "twinndroid-version"
    const val OFFICIAL = "official-build"
    const val ANDROID = "android-version"
    const val PHONE = "phone-model"
    const val DESCRIPTION = "description"
    const val APP_NAME = "app-name"
    const val PACKAGE = "package"
    const val APP_VERSION = "app-version"
    const val PROBLEM = "problem"
    const val TAMPER = "tamper-scan"
    const val TRIED = "tried"

    /** The field ids each form really has, so text typed in another form is never sent along. */
    fun idsFor(kind: IssueKind): Set<String> = when (kind) {
        IssueKind.BUG -> setOf(WHAT_HAPPENED, EXPECTED, STEPS, VERSION, OFFICIAL, ANDROID, PHONE)
        IssueKind.SUGGESTION -> setOf(DESCRIPTION)
        IssueKind.APP_COMPAT -> setOf(APP_NAME, PACKAGE, APP_VERSION, TAMPER, PROBLEM, TRIED, VERSION, ANDROID, PHONE, OFFICIAL, WHAT_HAPPENED)
    }

    val OFFICIAL_OPTIONS = listOf("Yes", "No", "Not sure")

    val PROBLEM_OPTIONS = listOf(
        "Won't install",
        "Closes straight away",
        "Crashes later",
        "Sign-in fails",
        "Other",
    )

    val TRIED_OPTIONS = listOf("As a clone", "In the sandbox", "In a space", "In Lab")
}

/** Builds a pre-filled "new issue" link for the GitHub forms. */
object IssueLink {
    /** GitHub starts refusing very long links a little above this. */
    const val MAX_LENGTH = 7_500

    private const val BASE = "https://github.com/starlightjulie/TwinnDroid/issues/new"
    private const val NOTE = "\n\n(trimmed to fit the link)"
    private const val MIN_TITLE = 80

    fun build(draft: IssueDraft): IssueResult {
        // The title= parameter replaces the form's own title, so the form's prefix goes in front here
        val title = if (draft.title.startsWith(draft.kind.titlePrefix)) draft.title else draft.kind.titlePrefix + draft.title
        val ids = IssueFields.idsFor(draft.kind)
        val fields = LinkedHashMap<String, String>()
        draft.fields.forEach { (key, value) -> if (key in ids && value.isNotBlank()) fields[key] = value }
        var trimmed = false

        fun url(t: String) = link(draft.kind, t, fields)

        // Cut the longest field first, then the next, until the link fits.
        val cut = HashSet<String>()
        while (url(title).length > MAX_LENGTH) {
            val key = fields.keys.filter { it !in cut }.maxByOrNull { enc(fields.getValue(it)).length } ?: break
            cut += key
            val original = fields.getValue(key)
            val keep = longestFit(original.length) { n ->
                fields[key] = original.cutAt(n) + NOTE
                url(title).length <= MAX_LENGTH
            }
            if (keep == null) fields.remove(key) else fields[key] = original.cutAt(keep) + NOTE
            trimmed = true
        }

        // Last resort: shorten the title, but not below MIN_TITLE characters.
        var finalTitle = title
        if (url(title).length > MAX_LENGTH && title.length > MIN_TITLE) {
            val keep = longestFit(title.length) { n -> url(title.cutAt(n)).length <= MAX_LENGTH }
            finalTitle = title.cutAt(maxOf(keep ?: 0, MIN_TITLE))
            trimmed = true
        }
        return IssueResult(url(finalTitle), trimmed)
    }

    private fun link(kind: IssueKind, title: String, fields: Map<String, String>): String =
        buildString {
            append(BASE).append("?template=").append(kind.template)
            append("&title=").append(enc(title))
            fields.forEach { (key, value) -> append('&').append(key).append('=').append(enc(value)) }
        }

    private fun enc(s: String): String = URLEncoder.encode(s, "UTF-8").replace("+", "%20")

    /** Largest n in 0..max for which [fits] is true, or null when even 0 does not fit. */
    private fun longestFit(max: Int, fits: (Int) -> Boolean): Int? {
        if (!fits(0)) return null
        var lo = 0
        var hi = max
        while (lo < hi) {
            val mid = (lo + hi + 1) / 2
            if (fits(mid)) lo = mid else hi = mid - 1
        }
        return lo
    }

    /** First [n] characters, without leaving half of a surrogate pair at the end. */
    private fun String.cutAt(n: Int): String {
        if (n >= length) return this
        val end = if (n > 0 && this[n - 1].isHighSurrogate()) n - 1 else n
        return substring(0, end)
    }
}
