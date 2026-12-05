package com.twinndroid.lab

import com.twinndroid.lab.ui.theme.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LabPrefsTest {
    @Test fun unknownPresetFallsBack() {
        assertEquals("default", LabPrefs.parsePreset(null))
        assertEquals("default", LabPrefs.parsePreset("nope"))
        assertEquals("nord", LabPrefs.parsePreset("nord"))
    }

    @Test fun unknownModeFallsBack() {
        assertEquals(ThemeMode.SYSTEM, LabPrefs.parseMode(null))
        assertEquals(ThemeMode.SYSTEM, LabPrefs.parseMode("PURPLE"))
        assertEquals(ThemeMode.DARK, LabPrefs.parseMode("DARK"))
    }
}

class LabLocalesTest {
    @Test fun has23UniqueTags() {
        assertEquals(23, LabLocales.all.size)
        assertEquals(23, LabLocales.all.map { it.tag.lowercase() }.toSet().size)
        assertTrue(LabLocales.all.none { it.nativeName.isBlank() })
    }

    @Test fun matchesStoredTags() {
        assertEquals("", LabLocales.match(null))
        assertEquals("", LabLocales.match(""))
        assertEquals("", LabLocales.match("xx"))
        assertEquals("pt-BR", LabLocales.match("pt-BR"))
        assertEquals("ar-EG", LabLocales.match("ar-EG"))
        assertEquals("ar", LabLocales.match("ar-SA"))
        assertEquals("id", LabLocales.match("in"))
        assertEquals("id", LabLocales.match("id-ID"))
        assertEquals("zh-CN", LabLocales.match("zh-CN,en"))
    }
}
