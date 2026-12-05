package com.twinndroid.lab

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OpenInLabTest {
    private val own = "com.twinndroid.lab"
    private fun req(pkg: String?, action: String? = OpenInLab.ACTION_ADD) = OpenInLab.requested(action, pkg, own)

    @Test fun validRequest() = assertEquals("com.example", req("com.example"))
    @Test fun otherActionIgnored() = assertNull(req("com.example", "android.intent.action.MAIN"))
    @Test fun nullAction() = assertNull(req("com.example", null))
    @Test fun missingOrBlankPackage() { assertNull(req(null)); assertNull(req("")); assertNull(req("   ")) }
    @Test fun badNames() {
        assertNull(req("../x"))
        assertNull(req("com.foo;x"))
        assertNull(req("com." + "a".repeat(296)))
    }
    @Test fun ownPackageRejected() = assertNull(req(own))
}
