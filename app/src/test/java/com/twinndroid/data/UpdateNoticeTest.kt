package com.twinndroid.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateNoticeTest {
    @Test
    fun pingsOnceForANewVersion() {
        assertTrue(UpdateNotice.shouldNotify(checkUpdates = true, installInApp = false, latest = "3.0.2", notified = null))
    }

    @Test
    fun doesNotPingTwiceForTheSameVersion() {
        assertFalse(UpdateNotice.shouldNotify(checkUpdates = true, installInApp = false, latest = "3.0.2", notified = "3.0.2"))
    }

    @Test
    fun pingsAgainForAnEvenNewerVersion() {
        assertTrue(UpdateNotice.shouldNotify(checkUpdates = true, installInApp = false, latest = "3.1.0", notified = "3.0.2"))
    }

    @Test
    fun staysQuietWithInAppUpdatesOn() {
        assertFalse(UpdateNotice.shouldNotify(checkUpdates = true, installInApp = true, latest = "3.0.2", notified = null))
    }

    @Test
    fun staysQuietWithTheUpdateCheckOff() {
        assertFalse(UpdateNotice.shouldNotify(checkUpdates = false, installInApp = false, latest = "3.0.2", notified = null))
    }

    @Test
    fun staysQuietWithNoUpdate() {
        assertFalse(UpdateNotice.shouldNotify(checkUpdates = true, installInApp = false, latest = null, notified = null))
    }
}
