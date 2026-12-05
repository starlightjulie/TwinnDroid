package com.twinndroid.lab

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LabUpdatesTest {
    @Test fun findsPlainLine() {
        assertEquals("0.2.0", LabUpdates.labVersion("Notes\nTwinnDroid Lab 0.2.0\nmore"))
    }

    @Test fun findsBoldBulletAndExperimental() {
        assertEquals("0.2.0", LabUpdates.labVersion("**TwinnDroid Lab 0.2.0**"))
        assertEquals("0.2.0", LabUpdates.labVersion("- TwinnDroid Lab 0.2.0 (experimental)"))
    }

    @Test fun findsOtherLineStarts() {
        assertEquals("0.2.0", LabUpdates.labVersion("  TwinnDroid Lab 0.2.0"))
        assertEquals("0.2.0", LabUpdates.labVersion("## TwinnDroid Lab 0.2.0"))
        assertEquals("0.2.0", LabUpdates.labVersion("> TwinnDroid Lab 0.2.0"))
        assertEquals("0.2.0", LabUpdates.labVersion("* **TwinnDroid Lab 0.2.0**"))
        assertEquals("0.2.0", LabUpdates.labVersion("intro\r\n- TwinnDroid Lab 0.2.0\r\n"))
    }

    @Test fun ignoresMidSentenceMentions() {
        assertNull(LabUpdates.labVersion("Soon TwinnDroid Lab 0.3.0 will add things"))
        assertNull(LabUpdates.labVersion("Next, TwinnDroid Lab 0.3.0 will add things"))
        assertNull(LabUpdates.labVersion("Lab 0.3.0 will add things"))
    }

    @Test fun ignoresPreReleaseSuffix() {
        assertEquals("0.2.0", LabUpdates.labVersion("TwinnDroid Lab 0.2.0-beta1"))
    }

    @Test fun takesFirstMatch() {
        assertEquals("0.3.0", LabUpdates.labVersion("TwinnDroid Lab 0.3.0\nTwinnDroid Lab 0.2.0"))
    }

    @Test fun rejectsLookalikes() {
        assertNull(LabUpdates.labVersion("TwinnDroid 3.0.1"))
        assertNull(LabUpdates.labVersion("twinndroid lab 0.2.0"))
        assertNull(LabUpdates.labVersion("TwinnDroid Labs 0.2.0"))
        assertNull(LabUpdates.labVersion("TwinnDroid Lab 7"))
        assertNull(LabUpdates.labVersion("TwinnDroid Lab 1.2.3.4.5"))
        assertNull(LabUpdates.labVersion(""))
    }

    @Test fun comparesNumerically() {
        assertTrue(LabUpdates.isNewer("0.1.10", "0.1.9"))
        assertFalse(LabUpdates.isNewer("0.1.0", "0.1.0"))
        assertFalse(LabUpdates.isNewer("0.1.9", "0.1.10"))
        assertTrue(LabUpdates.isNewer("0.2", "0.1.9"))
        assertFalse(LabUpdates.isNewer("0.1", "0.1.0"))
        assertTrue(LabUpdates.isNewer("1.0.0.1", "1.0.0"))
    }

    @Test fun badInputIsNeverNewer() {
        assertFalse(LabUpdates.isNewer("abc", "0.1.0"))
        assertFalse(LabUpdates.isNewer("0.2.0", "abc"))
        assertFalse(LabUpdates.isNewer("", ""))
        assertFalse(LabUpdates.isNewer("1.0.0.1.1", "0.1.0"))
    }

    private val apk = listOf("other.zip", "TwinnDroid_Lab.apk")
    private val notes = "TwinnDroid Lab 0.2.0"

    @Test fun pickNewer() {
        assertEquals("0.2.0", LabUpdates.pick(false, false, apk, notes, "0.1.0"))
    }

    @Test fun pickRejectsEqualOrOlder() {
        assertNull(LabUpdates.pick(false, false, apk, notes, "0.2.0"))
        assertNull(LabUpdates.pick(false, false, apk, notes, "0.3.0"))
    }

    @Test fun pickRejectsDraftAndPrerelease() {
        assertNull(LabUpdates.pick(true, false, apk, notes, "0.1.0"))
        assertNull(LabUpdates.pick(false, true, apk, notes, "0.1.0"))
    }

    @Test fun pickNeedsExactAsset() {
        assertNull(LabUpdates.pick(false, false, emptyList(), notes, "0.1.0"))
        assertNull(LabUpdates.pick(false, false, listOf("TwinnDroid_Lab.apk.zip"), notes, "0.1.0"))
        assertNull(LabUpdates.pick(false, false, listOf("twinndroid_lab.apk"), notes, "0.1.0"))
    }

    @Test fun pickNeedsLabLine() {
        assertNull(LabUpdates.pick(false, false, apk, "TwinnDroid 3.0.1", "0.1.0"))
        assertNull(LabUpdates.pick(false, false, apk, "", "0.1.0"))
    }
}
