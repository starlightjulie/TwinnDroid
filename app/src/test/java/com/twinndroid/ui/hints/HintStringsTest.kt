package com.twinndroid.ui.hints

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HintStringsTest {

    private fun englishStrings(): String {
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (dir != null && !File(dir, "app/src/main/res/values/strings.xml").exists()) dir = dir.parentFile
        return File(requireNotNull(dir) { "repo root not found" }, "app/src/main/res/values/strings.xml").readText()
    }

    @Test
    fun everyHintHasTitleBodyAndMoreInEnglish() {
        val xml = englishStrings()
        for (hint in HintCatalog.all) {
            for (part in listOf("title", "body", "more")) {
                val m = Regex("<string name=\"hint_${hint.id}_$part\">(.*?)</string>", RegexOption.DOT_MATCHES_ALL).find(xml)
                assertTrue("missing hint_${hint.id}_$part", m != null)
                assertTrue("hint_${hint.id}_$part is empty", m!!.groupValues[1].isNotBlank())
            }
        }
    }

    @Test
    fun hintIdsAreUniqueAndAllListed() {
        val ids = HintCatalog.all.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        val declared = HintIds::class.java.declaredFields
            .filter { java.lang.reflect.Modifier.isStatic(it.modifiers) && it.type == String::class.java }
            .map { it.also { f -> f.isAccessible = true }.get(null) as String }
        assertEquals(declared.toSet(), ids.toSet())
    }

    @Test
    fun showHintsAgainStringsExist() {
        val xml = englishStrings()
        assertTrue(xml.contains("name=\"hints_back_on\""))
        assertTrue(xml.contains("name=\"hints_show_again\""))
    }
}
