package com.twinndroid.engine

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CloneSplitsTest {
    private val fb = "com.facebook.katana"
    private val clone = "com.facebook.katana.twinn2"

    @Test
    fun metasBrowserPiecesStayOutOfClones() {
        for (split in listOf("heliumcore", "heliumiab", "heliumiab.config.arm64_v8a", "config.heliumiab", "heliumiabexp"))
            assertTrue(split, CloneSplits.leaveOut(split, fb, clone))
        assertTrue(CloneSplits.leaveOut("heliumcore", "com.instagram.android", "com.instagram.android.twinn2"))
    }

    @Test
    fun everythingElseGoesIn() {
        for (split in listOf(null, "config.arm64_v8a", "pytorch", "helium")) assertFalse("$split", CloneSplits.leaveOut(split, fb, clone))
        assertFalse(CloneSplits.leaveOut("heliumcore", "com.example.balloons", "com.example.balloons.twinn2"))
    }

    @Test
    fun anAppThatKeepsItsNameKeepsItsBrowser() {
        assertFalse(CloneSplits.leaveOut("heliumiab", fb, fb))
    }
}
