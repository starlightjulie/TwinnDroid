package com.twinndroid.lab

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LabShortcutsTest {
    private val k = "a1b2c3d4"

    @Test fun rightKeyPackageAndSpace() {
        assertTrue(LabShortcuts.accepts(k, k, "com.foo", 0))
        assertTrue(LabShortcuts.accepts(k, k, "com.foo", 3))
    }

    @Test fun wrongOrMissingKey() {
        assertFalse(LabShortcuts.accepts(k, "other", "com.foo", 0))
        assertFalse(LabShortcuts.accepts(k, k + "x", "com.foo", 0))
        assertFalse(LabShortcuts.accepts(k, null, "com.foo", 0))
        assertFalse(LabShortcuts.accepts(k, "", "com.foo", 0))
    }

    @Test fun emptyExpectedKeyNeverMatches() {
        assertFalse(LabShortcuts.accepts("", "", "com.foo", 0))
    }

    @Test fun shortcutIdIsStablePerSpaceAndPackage() {
        assertEquals("lab_0_com.foo", LabShortcuts.shortcutId(0, "com.foo"))
        assertEquals("lab_3_com.foo", LabShortcuts.shortcutId(3, "com.foo"))
        assertNotEquals(LabShortcuts.shortcutId(1, "com.foo"), LabShortcuts.shortcutId(2, "com.foo"))
    }

    @Test fun badPackageOrSpace() {
        assertFalse(LabShortcuts.accepts(k, k, null, 0))
        assertFalse(LabShortcuts.accepts(k, k, "com.foo;x", 0))
        assertFalse(LabShortcuts.accepts(k, k, "com.foo", -1))
    }
}
