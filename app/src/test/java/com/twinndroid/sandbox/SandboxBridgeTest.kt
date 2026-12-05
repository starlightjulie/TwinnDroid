package com.twinndroid.sandbox

import android.content.pm.ApplicationInfo
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SandboxBridgeTest {
    @Test fun acceptsAndroidsOwnForwarder() =
        assertTrue(SandboxBridge.isSystemForwarder("android", ApplicationInfo.FLAG_SYSTEM))

    @Test fun refusesAnotherAppThatClaimsTheAction() =
        assertFalse(SandboxBridge.isSystemForwarder("com.example.evil", 0))

    @Test fun refusesAnotherCopyOfTwinnDroid() =
        assertFalse(SandboxBridge.isSystemForwarder("com.twinndroid.hinttest", 0))

    @Test fun refusesAnUpdatedSystemAppThatIsNotTheFramework() =
        assertFalse(SandboxBridge.isSystemForwarder("com.vendor.tool", ApplicationInfo.FLAG_SYSTEM))

    @Test fun refusesTheFrameworkNameWithoutTheSystemFlag() =
        assertFalse(SandboxBridge.isSystemForwarder("android", 0))
}
