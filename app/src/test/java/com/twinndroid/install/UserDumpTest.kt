package com.twinndroid.install

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Trimmed from real `dumpsys user` and `pm list users` output on a Moto G 5G 2024 (Android 15) and an S25 Ultra (Android 16). */
class UserDumpTest {
    private val moto = """
        User types (14 types):
            mName: android.os.usertype.profile.MANAGED
            mBaseType: PROFILE
            mEnabled: true
            mMaxAllowed: -1
            mMaxAllowedPerParent: 1
            mName: android.os.usertype.profile.CLONE
            mBaseType: PROFILE
            mEnabled: true
            mMaxAllowed: -1
            mMaxAllowedPerParent: 5
            mName: android.os.usertype.profile.PRIVATE
            mEnabled: true
            mMaxAllowedPerParent: 1
        Users:
          UserInfo{0:xxx:4c13} serialNo=0 isPrimary=true parentId=0
            Type: android.os.usertype.full.SYSTEM
          UserInfo{10:xxx:1030} serialNo=10 isPrimary=false parentId=0
            Type: android.os.usertype.profile.MANAGED
          UserInfo{14:xxx:1010} serialNo=14 isPrimary=false parentId=0
            Type: android.os.usertype.profile.CLONE
          UserInfo{15:xxx:1010} serialNo=15 isPrimary=false parentId=0
            Type: android.os.usertype.profile.CLONE
    """.trimIndent()

    private val motoUsers = """
        Users:
        	UserInfo{0:Owner:4c13} running
        	UserInfo{10:TwinnDroid Sandbox:1030} running
        	UserInfo{14:TwinnDroid Space 1:1010} running
        	UserInfo{15:Dual apps:1010} running
    """.trimIndent()

    @Test
    fun readsTheCloneLimit() {
        assertEquals(5, UserDump.cloneLimit(moto))
        assertEquals(1, UserDump.cloneLimit(moto.replace("mMaxAllowedPerParent: 5", "mMaxAllowedPerParent: 1")))
    }

    @Test
    fun noClonesWhenTheTypeIsOffOrMissing() {
        assertEquals(0, UserDump.cloneLimit(moto.replace("mEnabled: true\n    mMaxAllowed: -1\n    mMaxAllowedPerParent: 5", "mEnabled: false\n    mMaxAllowed: -1\n    mMaxAllowedPerParent: 5")))
        assertEquals(0, UserDump.cloneLimit("User types:\n    mName: android.os.usertype.profile.MANAGED\n"))
    }

    @Test
    fun onlyTwinnDroidsOwnClonesCountAsSpaces() {
        assertTrue(UserDump.isSpace(moto, motoUsers, 14))
        // A clone profile the phone made for its own dual apps
        assertFalse(UserDump.isSpace(moto, motoUsers, 15))
        // The sandbox is a work profile, the owner is the personal side
        assertFalse(UserDump.isSpace(moto, motoUsers, 10))
        assertFalse(UserDump.isSpace(moto, motoUsers, 0))
        // Named like a space but not a clone profile
        assertFalse(UserDump.isSpace(moto, motoUsers.replace("10:TwinnDroid Sandbox", "10:TwinnDroid Space 9"), 10))
        assertFalse(UserDump.isSpace(moto, motoUsers, 99))
    }

    @Test
    fun readsSpaceNumbersFromNames() {
        assertEquals(mapOf(14 to 1), UserDump.spaceNumbers(motoUsers))
        assertEquals(mapOf(14 to 1, 16 to 12), UserDump.spaceNumbers(motoUsers + "\n\tUserInfo{16:TwinnDroid Space 12:1010}"))
    }

    private fun fixture(name: String) = javaClass.classLoader!!.getResourceAsStream(name)!!.bufferedReader().readText()

    @Test
    fun runningUsersFromRealDumps() {
        // Real dump with no clone running: the owner (0) and the sandbox (10)
        assertEquals(setOf(0, 10), UserDump.runningUsers(fixture("dumpsys_user_moto.txt")))
    }

    @Test
    fun runningUsersFromTheStartedLine() {
        val line = "  Started users state: [0=RUNNING_UNLOCKED, 10=RUNNING_UNLOCKED, 14=RUNNING_LOCKED, 15=BOOTING, 16=RUNNING_UNLOCKING]\n  Cached user IDs: [0, 10]"
        assertEquals(setOf(0, 10, 14, 15, 16), UserDump.runningUsers(line))
        assertEquals(setOf(0), UserDump.runningUsers("  Started users state: [0=RUNNING_UNLOCKED]"))
        assertEquals(emptySet<Int>(), UserDump.runningUsers("  Started users state: []"))
    }

    @Test
    fun stoppingUsersDontCountAsRunning() {
        assertEquals(setOf(0), UserDump.runningUsers("  Started users state: [0=RUNNING_UNLOCKED, 14=STOPPING, 15=SHUTDOWN]"))
    }

    @Test
    fun acceptsBracesAndReportsAMissingLine() {
        assertEquals(setOf(0, 14), UserDump.runningUsers("  Started users state: {0=RUNNING_UNLOCKED, 14=RUNNING_UNLOCKED}"))
        assertNull(UserDump.runningUsers("nothing here"))
    }
}
