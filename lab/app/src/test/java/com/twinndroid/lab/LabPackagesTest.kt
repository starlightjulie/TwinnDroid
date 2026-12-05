package com.twinndroid.lab

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LabPackagesTest {
    @Test fun validNames() {
        assertTrue(LabPackages.isValid("com.foo"))
        assertTrue(LabPackages.isValid("org.fdroid.fdroid"))
    }

    @Test fun invalidNames() {
        assertFalse(LabPackages.isValid(null))
        assertFalse(LabPackages.isValid(""))
        assertFalse(LabPackages.isValid("com.foo;x"))
        assertFalse(LabPackages.isValid("../x"))
        assertFalse(LabPackages.isValid("com..foo"))
        assertFalse(LabPackages.isValid("foo"))
        assertFalse(LabPackages.isValid("com.1foo"))
    }

    @Test fun tooLong() {
        val long = "com." + "a".repeat(296)
        assertFalse(LabPackages.isValid(long))
        assertTrue(LabPackages.isValid("com." + "a".repeat(251)))
        assertFalse(LabPackages.isValid("com." + "a".repeat(252)))
    }
}
