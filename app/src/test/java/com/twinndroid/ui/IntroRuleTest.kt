package com.twinndroid.ui

import androidx.compose.ui.graphics.toArgb
import com.twinndroid.ui.theme.OpeningAnimation
import com.twinndroid.ui.theme.Palette
import com.twinndroid.ui.theme.ThemeConfig
import com.twinndroid.ui.theme.ThemePresets
import com.twinndroid.ui.theme.ThemeRepository
import com.twinndroid.ui.theme.toColorScheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IntroRuleTest {
    @Test
    fun playsOnAFreshLauncherStart() {
        assertTrue(IntroRule.shouldPlay(OpeningAnimation.DEFAULT, recreated = false, animatorScale = 1f, launcherStart = true))
        assertTrue(IntroRule.shouldPlay(OpeningAnimation.FAST, recreated = false, animatorScale = 1f, launcherStart = true))
    }

    @Test
    fun offMeansOff() {
        assertFalse(IntroRule.shouldPlay(OpeningAnimation.OFF, recreated = false, animatorScale = 1f, launcherStart = true))
    }

    @Test
    fun skipsWhenRecreated() {
        assertFalse(IntroRule.shouldPlay(OpeningAnimation.DEFAULT, recreated = true, animatorScale = 1f, launcherStart = true))
    }

    @Test
    fun skipsWhenAnimationsAreRemoved() {
        assertFalse(IntroRule.shouldPlay(OpeningAnimation.DEFAULT, recreated = false, animatorScale = 0f, launcherStart = true))
        assertFalse(IntroRule.shouldPlay(OpeningAnimation.DEFAULT, recreated = false, animatorScale = Float.NaN, launcherStart = true))
    }

    @Test
    fun skipsForShortcutsAndOtherStarts() {
        assertFalse(IntroRule.shouldPlay(OpeningAnimation.DEFAULT, recreated = false, animatorScale = 1f, launcherStart = false))
    }

    @Test
    fun onlyAFreshLauncherIntentCountsAsALauncherStart() {
        val main = android.content.Intent.ACTION_MAIN
        val history = android.content.Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY
        assertTrue(IntroRule.isLauncherStart(main, hasLauncherCategory = true, flags = 0))
        // Recents brings back the launcher intent with this flag, even when no state was saved.
        assertFalse(IntroRule.isLauncherStart(main, hasLauncherCategory = true, flags = history))
        assertFalse(IntroRule.isLauncherStart(main, hasLauncherCategory = false, flags = 0))
        assertFalse(IntroRule.isLauncherStart(null, hasLauncherCategory = true, flags = 0))
        assertFalse(IntroRule.isLauncherStart("android.intent.action.VIEW", hasLauncherCategory = true, flags = 0))
    }

    @Test
    fun durations() {
        assertEquals(1200, IntroRule.durationMs(OpeningAnimation.DEFAULT))
        assertEquals(550, IntroRule.durationMs(OpeningAnimation.FAST))
        assertEquals(0, IntroRule.durationMs(OpeningAnimation.OFF))
    }

    @Test
    fun aFasterAnimatorScaleShortensItButASlowerOneNeverStretchesIt() {
        assertEquals(600, IntroRule.durationMs(OpeningAnimation.DEFAULT, animatorScale = 0.5f))
        assertEquals(275, IntroRule.durationMs(OpeningAnimation.FAST, animatorScale = 0.5f))
        assertEquals(1200, IntroRule.durationMs(OpeningAnimation.DEFAULT, animatorScale = 1f))
        assertEquals(1200, IntroRule.durationMs(OpeningAnimation.DEFAULT, animatorScale = 10f))
        assertEquals(0, IntroRule.durationMs(OpeningAnimation.DEFAULT, animatorScale = 0f))
        assertEquals(0, IntroRule.durationMs(OpeningAnimation.DEFAULT, animatorScale = Float.NaN))
        assertEquals(0, IntroRule.durationMs(OpeningAnimation.OFF, animatorScale = 0.5f))
    }

    @Test
    fun theSplashMatchesTheDefaultThemesRealBackground() {
        // The system splash hands over to the intro, which draws colorScheme.background: they must be the same colour.
        // The default config: the twinn preset, Material You and pure black off.
        val twinn = ThemePresets.byId(ThemeConfig().presetId)
        fun background(p: Palette) = String.format("#%08X", p.toColorScheme().background.toArgb())
        assertEquals(background(twinn.light), splashBackground("values"))
        assertEquals(background(twinn.dark), splashBackground("values-night"))
    }

    private fun splashBackground(folder: String): String {
        var dir: java.io.File? = java.io.File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (dir != null && !java.io.File(dir, "app/src/main/res/values/themes.xml").exists()) dir = dir.parentFile
        val xml = java.io.File(requireNotNull(dir) { "repo root not found" }, "app/src/main/res/$folder/themes.xml").readText()
        val style = xml.substringAfter("name=\"Theme.TwinnDroid.Starting\"").substringBefore("</style>")
        return Regex("""name="windowSplashScreenBackground">([^<]+)<""").find(style)!!.groupValues[1].trim().uppercase()
    }

    @Test
    fun anOldSavedConfigDecodesToDefault() {
        // What 2.3.0 saved: every field it knew, but no openingAnimation.
        val old = """{"presetId":"ocean","mode":"DARK","dynamicColor":false,"custom":null,"fontScale":1.1,""" +
            """"background":"SNOW","parallax":true,"pureBlack":false,"outlines":true,"glassCards":true,"matchIcon":false,""" +
            """"header":{"style":"GLASS","opacity":1.0,"blur":18.0,"radius":32.0,"floating":false,"pills":false,""" +
            """"pillOpacity":0.35,"pillBlur":12.0,"pillRadius":50.0},"savedThemes":[]}"""
        val cfg = ThemeRepository.json.decodeFromString<ThemeConfig>(old)
        assertEquals(OpeningAnimation.DEFAULT, cfg.openingAnimation)
        assertEquals("ocean", cfg.presetId)
    }

    @Test
    fun anUnknownValueFallsBackToDefaultAndKeepsTheRest() {
        // A newer version might add a choice; going back must not throw the whole theme away.
        val cfg = ThemeRepository.json.decodeFromString<ThemeConfig>("""{"presetId":"rose","openingAnimation":"SLOW"}""")
        assertEquals(OpeningAnimation.DEFAULT, cfg.openingAnimation)
        assertEquals("rose", cfg.presetId)
    }

    @Test
    fun theSettingRoundTrips() {
        val json = ThemeRepository.json
        val cfg = ThemeConfig(openingAnimation = OpeningAnimation.FAST)
        assertEquals(cfg, json.decodeFromString<ThemeConfig>(json.encodeToString(ThemeConfig.serializer(), cfg)))
    }

    @Test
    fun savedThemesLeaveTheOpeningAnimationAlone() {
        val colours = Palette(1, 2, 3, 4, 5, 6, 7)
        val saved = ThemeConfig(openingAnimation = OpeningAnimation.FAST).savingTheme("Mine", colours)
        val theme = saved.savedThemes.single()
        // Changing the opening animation doesn't make the saved theme look unused...
        val off = saved.copy(openingAnimation = OpeningAnimation.OFF)
        assertEquals(theme.look, off.lookOnly())
        // ...and using a saved theme doesn't change it.
        assertEquals(OpeningAnimation.OFF, off.usingTheme(theme).openingAnimation)
    }
}
