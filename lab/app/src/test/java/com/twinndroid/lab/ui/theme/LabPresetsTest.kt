package com.twinndroid.lab.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class LabPresetsTest {
    @Test
    fun idsAreTheExpectedOnes() {
        val expected = listOf(
            "default", "candycane", "cyberpunk", "dracula", "lavender", "matcha", "midnight",
            "mint", "mono", "nord", "ocean", "rose", "sunset", "xmaslights",
        ).sorted()
        assertEquals(expected,LabPresets.all.map { it.id }.sorted())
    }

    @Test
    fun unknownIdFallsBackToDefault() {
        assertSame(LabPresets.all.first(), LabPresets.byId("nope"))
        assertEquals("default", LabPresets.byId("nope").id)
    }
}
