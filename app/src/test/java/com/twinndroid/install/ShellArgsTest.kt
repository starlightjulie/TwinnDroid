package com.twinndroid.install

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShellArgsTest {
    @Test
    fun packages() {
        assertTrue(ShellArgs.isPackage("com.example.app"))
        // TwinnDroid itself is never a target, its clones are fine
        assertFalse(ShellArgs.isPackage("com.twinndroid"))
        assertTrue(ShellArgs.isPackage("com.twinndroid.clone.x"))
        for (bad in listOf("a", "com.foo;reboot", "../x", "com.foo bar", "", "com.foo\nreboot", "com.foo-bar.x")) {
            assertFalse(bad, ShellArgs.isPackage(bad))
        }
    }

    @Test
    fun components() {
        assertTrue(ShellArgs.isComponent("com.foo/.Main"))
        assertTrue(ShellArgs.isComponent("com.foo/com.foo.Main"))
        assertTrue(ShellArgs.isComponent("com.foo/.Outer\$Inner"))
        for (bad in listOf(
            "com.foo", "com.foo/", "com.foo/.Main --user 0", "com.twinndroid/.MainActivity", "/.Main",
            "com.foo/.Main;reboot", "com.foo/..Main", "com.foo/.Main.", "com.foo/a/b", "com.foo/.Main\n", "com.foo/ .Main", "com.foo/-n",
        )) {
            assertFalse(bad, ShellArgs.isComponent(bad))
        }
    }

    @Test
    fun timeoutNeverLooksLikeSuccess() {
        assertEquals("Failure: timed out", ShellArgs.result("partial output", true))
        assertTrue(ShellArgs.result("", true).startsWith("Failure:"))
        assertEquals("Success", ShellArgs.result("Success", false))
        assertEquals("", ShellArgs.result("", false))
    }

    @Test
    fun seconds() {
        assertEquals(3, ShellArgs.clampSeconds(0))
        assertEquals(5, ShellArgs.clampSeconds(5))
        assertEquals(10, ShellArgs.clampSeconds(99))
        assertEquals(3, ShellArgs.clampSeconds(-4))
    }
}
