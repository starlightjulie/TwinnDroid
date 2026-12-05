package com.twinndroid.lab.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class LabPresetsTest {
    @Test
    fun idsAreTheExpectedTwelve() {
        val expected = listOf(
            "default", "cyberpunk", "dracula", "lavender", "matcha", "midnight",
            "mint", "mono", "nord", "ocean", "rose", "sunset",
        ).sorted()
        assertEquals(expected,LabPresets.all.map { it.id }.sorted())
    }

    @Test
    fun unknownIdFallsBackToDefault() {
        assertSame(LabPresets.all.first(), LabPresets.byId("nope"))
        assertEquals("default", LabPresets.byId("nope").id)
    }
}
