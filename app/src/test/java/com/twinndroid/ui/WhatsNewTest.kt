package com.twinndroid.ui

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WhatsNewTest {

    @Test
    fun keepsOrderNewChangedFixedRemoved() {
        val groups = WhatsNew.groups(listOf("a"), listOf("c"), listOf("f"), listOf("r"))
        assertEquals(
            listOf(WhatsNewKind.NEW, WhatsNewKind.CHANGED, WhatsNewKind.FIXED, WhatsNewKind.REMOVED),
            groups.map { it.kind },
        )
    }

    @Test
    fun dropsBlankItemsAndTrimsTheRest() {
        val groups = WhatsNew.groups(listOf("  ", "", " one "), emptyList(), emptyList(), emptyList())
        assertEquals(listOf("one"), groups.single().items)
    }

    @Test
    fun dropsAGroupWithOnlyBlankItems() {
        val groups = WhatsNew.groups(listOf("a"), listOf(" ", ""), listOf("f"), emptyList())
        assertEquals(listOf(WhatsNewKind.NEW, WhatsNewKind.FIXED), groups.map { it.kind })
    }

    @Test
    fun allEmptyGivesNoGroups() {
        assertTrue(WhatsNew.groups(emptyList(), emptyList(), emptyList(), emptyList()).isEmpty())
    }

    @Test
    fun boldLeadBoldsOnlyTheName() {
        val a = boldLead("Spaces: more room. Really: yes")
        assertEquals("Spaces: more room. Really: yes", a.text)
        assertEquals(listOf(0 to 7), a.spanStyles.map { it.start to it.end })
        assertEquals(listOf(0 to 19), boldLead("Why won't it start? It runs it").spanStyles.map { it.start to it.end })
        assertTrue(boldLead("No lead-in here.").spanStyles.isEmpty())
    }

    @Test
    fun everyLanguageHasTheSameArrays() {
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (dir != null && !File(dir, "app/src/main/res/values/strings.xml").exists()) dir = dir.parentFile
        val res = File(requireNotNull(dir) { "repo root not found" }, "app/src/main/res")
        val names = listOf("whats_new_latest", "whats_new_added", "whats_new_changed", "whats_new_fixed", "whats_new_removed")
        val files = res.listFiles { f -> f.isDirectory && f.name.startsWith("values") }!!
            .map { File(it, "strings.xml") }.filter { it.exists() }
        for (file in files) {
            val text = file.readText()
            val has = names.filter { text.contains("name=\"$it\"") }
            if (has.isNotEmpty()) assertEquals("${file.parentFile.name} is missing arrays", names, has)
        }
        val english = File(res, "values/strings.xml").readText()
        val added = Regex("<string-array name=\"whats_new_added\">(.*?)</string-array>", RegexOption.DOT_MATCHES_ALL)
            .find(english)!!.groupValues[1]
        assertTrue(Regex("<item>").findAll(added).count() >= 6)
        // Every other language must have the arrays too, with as many items as English.
        for (file in files) assertTrue("${file.parentFile.name} lacks whats_new_added", file.readText().contains("name=\"whats_new_added\""))
        val englishCounts = names.map { itemCount(english, it) }
        for (file in files) {
            assertEquals("${file.parentFile.name} item counts", englishCounts, names.map { itemCount(file.readText(), it) })
        }
    }

    /** Items in a string-array; a self-closing array has none. */
    private fun itemCount(xml: String, name: String): Int {
        val body = Regex("<string-array name=\"$name\">(.*?)</string-array>", RegexOption.DOT_MATCHES_ALL)
            .find(xml)?.groupValues?.get(1) ?: return 0
        return Regex("<item>").findAll(body).count()
    }
}
