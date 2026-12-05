package com.twinndroid.lab.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LabSpacesTest {
    @Test fun nextIdFillsFirstGap() = assertEquals(2, LabSpaces.nextId(setOf(0, 1, 3)))

    @Test fun nextIdOfNothingIsZero() = assertEquals(0, LabSpaces.nextId(emptySet()))

    @Test fun defaultNameIsOneBased() {
        assertEquals("Lab 1", LabSpaces.defaultName(0))
        assertEquals("Lab 4", LabSpaces.defaultName(3))
    }

    @Test fun roundTripKeepsUnicode() {
        val names = mapOf(0 to "Lab 1", 2 to "Kaffee \u2615 und \u00dcbung", 7 to "\u65e5\u672c\u8a9e")
        assertEquals(names, LabSpaces.decode(LabSpaces.encode(names)))
    }

    @Test fun garbageAndEmptyDecodeToEmpty() {
        assertTrue(LabSpaces.decode("garbage").isEmpty())
        assertTrue(LabSpaces.decode("").isEmpty())
    }

    @Test fun decodeSkipsBadLinesButKeepsGoodOnes() {
        val text = "0\tOne\nno tab here\nx\tBad id\n-3\tNegative\n4\tFour\n"
        assertEquals(mapOf(0 to "One", 4 to "Four"), LabSpaces.decode(text))
    }

    @Test fun encodeStripsTabsAndNewlines() {
        val out = LabSpaces.decode(LabSpaces.encode(mapOf(1 to "a\tb\nc\r\nd")))
        assertEquals(mapOf(1 to "abcd"), out)
    }

    @Test fun spaceZeroCannotBeDeleted() {
        assertFalse(LabSpaces.canDelete(0))
        assertTrue(LabSpaces.canDelete(2))
    }

    @Test fun fallbackPicksSpaceZeroWhenItExists() {
        assertEquals(0, LabSpaces.fallback(listOf(0, 2, 5), 2))
        assertEquals(0, LabSpaces.fallback(listOf(0, 5), 5))
    }

    @Test fun fallbackWhenDeletedIdIsNotInTheList() {
        assertEquals(0, LabSpaces.fallback(listOf(0, 5), 9))
        assertEquals(3, LabSpaces.fallback(listOf(3, 5), 9))
    }
}
