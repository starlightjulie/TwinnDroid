package com.twinndroid.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ApkInstallGateTest {
    @Test fun enterAndLeaveBalanceAndNeverGoNegative() {
        assertFalse(ApkInstallGate.active)
        ApkInstallGate.enter()
        ApkInstallGate.enter()
        assertTrue(ApkInstallGate.active)
        ApkInstallGate.leave()
        assertTrue(ApkInstallGate.active)
        ApkInstallGate.leave()
        assertFalse(ApkInstallGate.active)
        ApkInstallGate.leave()
        assertFalse(ApkInstallGate.active)
        ApkInstallGate.enter()
        assertTrue(ApkInstallGate.active)
        ApkInstallGate.leave()
        assertFalse(ApkInstallGate.active)
    }
}
