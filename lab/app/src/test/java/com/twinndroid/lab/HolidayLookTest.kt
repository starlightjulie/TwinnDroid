package com.twinndroid.lab

import com.twinndroid.lab.ui.theme.LabBackdrop
import com.twinndroid.lab.ui.theme.LabPresets
import org.junit.Assert.assertEquals
import org.junit.Test

class HolidayLookTest {
    private fun after(current: LabBackdrop, from: String, to: String) =
        LabBackdrop.afterPreset(current, LabPresets.byId(from), LabPresets.byId(to))

    @Test fun holidayPresetsBringTheirBackground() {
        assertEquals(LabBackdrop.CANDY, after(LabBackdrop.NONE, "default", "candycane"))
        assertEquals(LabBackdrop.LIGHTS, after(LabBackdrop.CANDY, "candycane", "xmaslights"))
    }

    @Test fun leavingOneTurnsItOffAgain() = assertEquals(LabBackdrop.NONE, after(LabBackdrop.LIGHTS, "xmaslights", "ocean"))

    @Test fun oneYouPickedYourselfStays() {
        assertEquals(LabBackdrop.LIGHTS, after(LabBackdrop.LIGHTS, "ocean", "default"))
        assertEquals(LabBackdrop.LIGHTS, after(LabBackdrop.LIGHTS, "candycane", "default"))
    }

    @Test fun unknownStoredValuesFallBack() {
        assertEquals(LabBackdrop.NONE, LabPrefs.parseBackdrop(null))
        assertEquals(LabBackdrop.NONE, LabPrefs.parseBackdrop("FIREWORKS"))
        assertEquals(LabBackdrop.CANDY, LabPrefs.parseBackdrop("CANDY"))
        assertEquals(LabIcons.all.first(), LabIcons.byAlias("nope"))
    }

    /** Home-screen icons from before the choice existed point at this name, so it has to stay. */
    @Test fun theDefaultIconKeepsItsOldName() = assertEquals("com.twinndroid.lab.ui.LabActivity", LabIcons.all.first().alias)
}
