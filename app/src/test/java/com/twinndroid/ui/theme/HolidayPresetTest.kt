package com.twinndroid.ui.theme

import com.twinndroid.ui.AppIcons
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HolidayPresetTest {
    private val candy = ThemePresets.byId("candycane")
    private val lights = ThemePresets.byId("xmaslights")
    private val ocean = ThemePresets.byId("ocean")

    @Test
    fun holidayPresetsBringTheirBackground() {
        assertEquals(BgAnimation.CANDY, ThemeConfig().usingPreset(candy).background)
        assertEquals(BgAnimation.LIGHTS, ThemeConfig().usingPreset(lights).background)
    }

    @Test
    fun leavingOneGivesYourOwnBackgroundBack() {
        val mine = ThemeConfig(background = BgAnimation.MESH)
        val back = mine.usingPreset(candy).usingPreset(lights).usingPreset(ocean)
        assertEquals(BgAnimation.MESH, back.background)
        assertEquals("ocean", back.presetId)
        assertEquals(ThemeConfig(background = BgAnimation.MESH, presetId = "ocean"), back)
    }

    @Test
    fun aBackgroundPickedMeanwhileStays() {
        val picked = ThemeConfig(background = BgAnimation.MESH).usingPreset(candy).copy(background = BgAnimation.SNOW)
        assertEquals(BgAnimation.SNOW, picked.usingPreset(ocean).background)
        assertEquals(BgAnimation.SNOW, picked.usingPreset(lights).usingPreset(ocean).background)
    }

    @Test
    fun tappingTheSamePresetAgainLosesNothing() {
        val twice = ThemeConfig(background = BgAnimation.MESH).usingPreset(candy).usingPreset(candy)
        assertEquals(BgAnimation.MESH, twice.usingPreset(ocean).background)
    }

    @Test
    fun otherPresetsLeaveTheBackgroundAlone() {
        val c = ThemeConfig(background = BgAnimation.CANDY, custom = Palette(1, 2, 3, 4, 5, 6, 7), dynamicColor = true).usingPreset(ocean)
        assertEquals(BgAnimation.CANDY, c.background)
        assertEquals(null, c.custom)
        assertFalse(c.dynamicColor)
    }

    @Test
    fun randomOnlyPicksChristmasAroundChristmas() {
        assertTrue(BgAnimation.CANDY in BgAnimation.randomPool(12))
        assertFalse(BgAnimation.CANDY in BgAnimation.randomPool(7))
        assertFalse(BgAnimation.LIGHTS in BgAnimation.randomPool(1))
        for (m in 1..12) assertFalse(BgAnimation.NONE in BgAnimation.randomPool(m) || BgAnimation.RANDOM in BgAnimation.randomPool(m))
    }

    @Test
    fun everyPresetHasItsIcon() {
        for (p in ThemePresets.all) assertNotNull(p.id, AppIcons.byAlias(p.icon))
    }
}
