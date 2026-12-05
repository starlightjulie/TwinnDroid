package com.twinndroid.lab.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class AppFilterTest {
    private val apps = listOf(
        PickApp("org.fdroid.fdroid", "F-Droid", false),
        PickApp("com.android.settings", "Settings", true),
        PickApp("com.twinndroid.lab", "TwinnDroid Lab", false),
        PickApp("com.example.zebra", "Zebra", false),
        PickApp("com.example.apple", "apple", false),
    )

    private fun pkgs(l: List<PickApp>) = l.map { it.packageName }

    @Test fun excludesSelfAndHidesSystemByDefault() {
        assertEquals(
            listOf("com.example.apple", "org.fdroid.fdroid", "com.example.zebra"),
            pkgs(AppFilter.filter(apps, "", false, null)),
        )
    }

    @Test fun showSystemIncludesSystemApps() {
        assertEquals(4, AppFilter.filter(apps, "", true, null).size)
    }

    @Test fun searchIsCaseInsensitiveOnLabelAndPackage() {
        assertEquals(listOf("org.fdroid.fdroid"), pkgs(AppFilter.filter(apps, "F-DROID", false, null)))
        assertEquals(listOf("com.example.zebra"), pkgs(AppFilter.filter(apps, "EXAMPLE.ZEB", false, null)))
    }

    @Test fun preselectIsPinnedFirstEvenWhenSystemOrNotMatchingSearch() {
        val out = AppFilter.filter(apps, "zebra", false, "com.android.settings")
        assertEquals(listOf("com.android.settings", "com.example.zebra"), pkgs(out))
    }

    @Test fun preselectIsNotListedTwice() {
        val out = AppFilter.filter(apps, "", false, "com.example.zebra")
        assertEquals("com.example.zebra", out.first().packageName)
        assertEquals(1, out.count { it.packageName == "com.example.zebra" })
    }

    @Test fun preselectForSelfOrMissingAppIsIgnored() {
        assertEquals(3, AppFilter.filter(apps, "", false, "com.twinndroid.lab").size)
        assertEquals("com.example.apple", AppFilter.filter(apps, "", false, "no.such.app").first().packageName)
    }

    @Test fun cleanNameTrimsAndCaps() {
        assertEquals("", AppFilter.cleanName("   "))
        assertEquals("Work", AppFilter.cleanName("  Work "))
        assertEquals(30, AppFilter.cleanName("x".repeat(50)).length)
        assertEquals("a".repeat(29), AppFilter.cleanName("a".repeat(29) + " " + "b".repeat(5)))
    }
}
