package com.twinndroid.data

import java.net.URLDecoder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IssueLinkTest {

    private val base = "https://github.com/starlightjulie/TwinnDroid/issues/new"

    @Test
    fun bugLinkUsesTemplateAndFieldIds() {
        val result = IssueLink.build(
            IssueDraft(
                IssueKind.BUG,
                "Crash",
                mapOf("what-happened" to "It closed", "android-version" to "16"),
            ),
        )
        assertTrue(result.url.startsWith("$base?template=bug_report.yml&title="))
        assertTrue(result.url.contains("&what-happened=It%20closed"))
        assertTrue(result.url.contains("&android-version=16"))
        assertFalse(result.trimmed)
    }

    @Test
    fun encodesUnicodeAndReservedCharacters() {
        val result = IssueLink.build(
            IssueDraft(IssueKind.BUG, "Ça & ok?", mapOf("what-happened" to "مرحبا #1")),
        )
        assertTrue(result.url.contains("title=%5BBug%5D%3A%20%C3%87a%20%26%20ok%3F"))
        assertTrue(result.url.contains("%D9%85%D8%B1%D8%AD%D8%A8%D8%A7%20%231"))
        assertFalse(result.url.contains("+"))
    }

    @Test
    fun trimsLongestFieldAndSaysSo() {
        val result = IssueLink.build(
            IssueDraft(
                IssueKind.BUG,
                "Crash",
                mapOf("what-happened" to "x".repeat(20_000), "steps" to "open it"),
            ),
        )
        assertTrue(result.url.length <= IssueLink.MAX_LENGTH)
        assertTrue(result.trimmed)
        val raw = result.url.substringAfter("&what-happened=").substringBefore("&")
        val decoded = URLDecoder.decode(raw, "UTF-8")
        assertTrue(decoded.endsWith("\n\n(trimmed to fit the link)"))
        assertTrue(result.url.contains("&steps=open%20it"))
    }

    @Test
    fun trimsMultibyteFieldWithoutBreakingCharacters() {
        val result = IssueLink.build(
            IssueDraft(IssueKind.BUG, "Crash", mapOf("what-happened" to "مرحبا".repeat(5_000))),
        )
        assertTrue(result.url.length <= IssueLink.MAX_LENGTH)
        assertTrue(result.trimmed)
        val raw = result.url.substringAfter("&what-happened=")
        val decoded = URLDecoder.decode(raw, "UTF-8")
        assertFalse(decoded.contains('\uFFFD'))
    }

    @Test
    fun titleGetsTheFormsPrefixOnce() {
        val plain = IssueLink.build(IssueDraft(IssueKind.APP_COMPAT, "Foo", emptyMap())).url
        assertTrue(plain.contains("title=%5BApp%5D%3A%20Foo"))
        val already = IssueLink.build(IssueDraft(IssueKind.SUGGESTION, "[Suggestion]: Foo", emptyMap())).url
        assertTrue(already.contains("title=%5BSuggestion%5D%3A%20Foo&") || already.endsWith("title=%5BSuggestion%5D%3A%20Foo"))
        assertFalse(already.contains("Suggestion%5D%3A%20%5BSuggestion"))
    }

    @Test
    fun prefixesMatchTheYaml() {
        val dir = findIssueTemplateDir()
        for (kind in IssueKind.values()) {
            val line = java.io.File(dir, kind.template).readLines().first { it.startsWith("title:") }
            assertEquals(kind.titlePrefix, line.removePrefix("title:").trim().removeSurrounding("\""))
        }
    }

    @Test
    fun otherFormsFieldsAreNotSent() {
        val result = IssueLink.build(
            IssueDraft(IssueKind.SUGGESTION, "Idea", mapOf("description" to "hi", "what-happened" to "leftover", "package" to "com.x")),
        )
        assertTrue(result.url.contains("&description=hi"))
        assertFalse(result.url.contains("what-happened"))
        assertFalse(result.url.contains("package="))
    }

    @Test
    fun skipsBlankFields() {
        val result = IssueLink.build(
            IssueDraft(IssueKind.BUG, "Crash", mapOf("what-happened" to "hi", "steps" to "  ")),
        )
        assertFalse(result.url.contains("steps="))
        assertTrue(result.url.contains("what-happened=hi"))
    }

    @Test
    fun dropdownValuesPassThrough() {
        val result = IssueLink.build(
            IssueDraft(IssueKind.APP_COMPAT, "App", mapOf("problem" to "Closes straight away")),
        )
        assertTrue(result.url.contains("&problem=Closes%20straight%20away"))
        assertTrue(result.url.contains("template=app_compat.yml"))
    }

    @Test
    fun formOptionTextsMatchTheYaml() {
        val dir = findIssueTemplateDir()
        val compat = optionLines(java.io.File(dir, "app_compat.yml"))
        val bug = optionLines(java.io.File(dir, "bug_report.yml"))
        assertEquals(IssueFields.PROBLEM_OPTIONS, compat.filter { it in IssueFields.PROBLEM_OPTIONS })
        assertEquals(IssueFields.TRIED_OPTIONS, compat.filter { it in IssueFields.TRIED_OPTIONS })
        assertEquals(IssueFields.OFFICIAL_OPTIONS, bug.filter { it in IssueFields.OFFICIAL_OPTIONS })
    }

    /** Every list item in the form, whole line, minus the "- ", any "label: " and surrounding quotes. */
    private fun optionLines(file: java.io.File): List<String> =
        file.readLines()
            .map { it.trim() }
            .filter { it.startsWith("- ") }
            .map { it.removePrefix("- ").removePrefix("label: ").trim().removeSurrounding("\"") }

    /** Walks up from the working directory until .github/ISSUE_TEMPLATE turns up. */
    private fun findIssueTemplateDir(): java.io.File {
        var dir: java.io.File? = java.io.File("").absoluteFile
        while (dir != null) {
            val candidate = java.io.File(dir, ".github/ISSUE_TEMPLATE")
            if (candidate.isDirectory) return candidate
            dir = dir.parentFile
        }
        throw AssertionError(".github/ISSUE_TEMPLATE not found above ${java.io.File("").absolutePath}")
    }
}
