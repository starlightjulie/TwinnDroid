package com.twinndroid.spaces

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpacesBackupTest {
    private val two = listOf(
        Space(10, "Work", listOf("org.fdroid.fdroid", "com.example.app"), 1),
        Space(13, "Games", listOf("com.game.one"), 2),
    )

    @Test
    fun roundTripKeepsNamesAndPackages() {
        val plans = SpacesBackup.decode(SpacesBackup.encode(two))
        assertEquals(listOf(SpacePlan("Work", listOf("org.fdroid.fdroid", "com.example.app")), SpacePlan("Games", listOf("com.game.one"))), plans)
    }

    @Test
    fun emptyOrBrokenInputGivesNothing() {
        assertTrue(SpacesBackup.decode("{}").isEmpty())
        assertTrue(SpacesBackup.decode("").isEmpty())
        assertTrue(SpacesBackup.decode("not json").isEmpty())
        assertTrue(SpacesBackup.decode(SpacesBackup.encode(emptyList())).isEmpty())
    }

    @Test
    fun badPackagesAreDropped() {
        val json = """{"spaces":[{"name":"A","packages":["good.app","bad name","../x","com.twinndroid","good.app"]}]}"""
        assertEquals(listOf(SpacePlan("A", listOf("good.app"))), SpacesBackup.decode(json))
    }

    @Test
    fun userIdsAndNumbersAreNotWritten() {
        val json = SpacesBackup.encode(two)
        assertFalse(json.contains("10"))
        assertFalse(json.contains("13"))
        assertFalse(json.contains("userId"))
        assertFalse(json.contains("number"))
        assertTrue(json.contains("Work"))
    }

    @Test
    fun aCraftedFileCantAskForTooMany() {
        val packages = (1..300).joinToString(",") { "\"app.p$it\"" }
        val entries = (1..50).joinToString(",") { """{"name":"S$it","packages":[$packages]}""" }
        val plans = SpacesBackup.decode("""{"spaces":[$entries]}""")
        assertEquals(SpacesBackup.MAX_SPACES, plans.size)
        assertTrue(plans.all { it.packages.size == SpacesBackup.MAX_PACKAGES })
    }

    @Test
    fun restoringOnTheSamePhoneReusesSpacesByName() {
        val work = SpacePlan(" work ", listOf("org.fdroid.fdroid", "new.app"))
        val match = SpacesBackup.existingFor(work, two)
        assertEquals(10, match?.userId)
        assertEquals(listOf("new.app"), SpacesBackup.missingIn(work, match!!))
        // A second plan with the same name doesn't claim the same space twice
        assertEquals(null, SpacesBackup.existingFor(work, two, setOf(10)))
        assertEquals(null, SpacesBackup.existingFor(SpacePlan("Other", emptyList()), two))
    }

    @Test
    fun onlyTheLimitCountsAsFull() {
        assertTrue(SpacesBackup.isLimitRefusal("Error: couldn't create User"))
        assertFalse(SpacesBackup.isLimitRefusal("timed out"))
        assertFalse(SpacesBackup.isLimitRefusal(null))
    }
}
