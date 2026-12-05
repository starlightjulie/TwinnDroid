package com.twinndroid.install

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpaceTrimTest {
    // Shape of `cmd package query-activities --brief ... -c android.intent.category.LAUNCHER`
    private val launcher = """
        6 activities found:
          Activity #0:
            priority=0 preferredOrder=0 match=0x108000 specificIndex=-1 isDefault=true
            com.google.android.youtube/.app.honeycomb.Shell${'$'}HomeActivity
          Activity #1:
            priority=0 preferredOrder=0 match=0x108000 specificIndex=-1 isDefault=true
            com.android.settings/.Settings
          Activity #2:
            priority=0 preferredOrder=0 match=0x108000 specificIndex=-1 isDefault=true
            com.motorola.camera5/com.motorola.camera.Camera
          Activity #3:
            priority=0 preferredOrder=0 match=0x108000 specificIndex=-1 isDefault=true
            com.reddit.frontpage/launcher.default
          Activity #4:
            priority=0 preferredOrder=0 match=0x108000 specificIndex=-1 isDefault=true
            com.google.android.documentsui/com.android.documentsui.LauncherActivity
          Activity #5:
            priority=0 preferredOrder=0 match=0x108000 specificIndex=-1 isDefault=true
            com.motorola.camera5/com.motorola.camera.SecondEntry
    """.trimIndent()

    private val system = """
        package:com.google.android.youtube
        package:com.android.settings
        package:com.motorola.camera5
        package:com.google.android.documentsui
        package:com.google.android.gms
        package:com.android.providers.media.module
    """.trimIndent()

    @Test
    fun removesBuiltInAppsWithAnIcon() {
        assertEquals(listOf("com.google.android.youtube", "com.motorola.camera5"), SpaceTrim.extras(launcher, system))
    }

    @Test
    fun neverTouchesAppsYouInstalled() {
        // Reddit has an icon but isn't a built-in app
        assertTrue("com.reddit.frontpage" !in SpaceTrim.extras(launcher, system))
    }

    @Test
    fun keepsWhatAppsInsideNeed() {
        val out = SpaceTrim.extras(launcher, system)
        assertTrue("com.android.settings" !in out)
        assertTrue("com.google.android.documentsui" !in out)
    }

    @Test
    fun leavesBackgroundPartsAlone() {
        // Play services and media storage have no icon, so they stay
        val out = SpaceTrim.extras(launcher, system)
        assertTrue("com.google.android.gms" !in out)
        assertTrue("com.android.providers.media.module" !in out)
    }

    @Test
    fun keepListCoversStoreBrowserWebViewAndKeyboards() {
        for (p in listOf("com.android.vending", "com.android.chrome", "com.google.android.webview", "com.android.documentsui",
            "com.google.android.inputmethod.latin", "com.samsung.android.honeyboard")) {
            assertTrue(p, SpaceTrim.keeps(p))
        }
    }

    @Test
    fun ignoresJunkLines() {
        val junk = "Activity #0:\n  not a component\n  ../evil/x\n  com.ok.app/.Main;rm -rf\n"
        assertEquals(emptyList<String>(), SpaceTrim.extras(junk, "package:com.ok.app"))
    }

    @Test
    fun keepsBuiltInAppsYouAddedToTheSpace() {
        assertEquals(listOf("com.google.android.youtube"), SpaceTrim.extras(launcher, system, keep = setOf("com.motorola.camera5")))
    }

    @Test
    fun emptyOutputMeansNothingToRemove() {
        assertEquals(emptyList<String>(), SpaceTrim.extras("", ""))
    }
}
