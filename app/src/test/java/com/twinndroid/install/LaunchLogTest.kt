package com.twinndroid.install

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LaunchLogTest {
    private val log = """
        12-03 10:00:00.100  1000  1100 I ActivityManager: Start proc 4242:com.foo/u0a123 for activity {com.foo/.Main}
        12-03 10:00:00.200  4242  4242 D Foo: hello from the app
        12-03 10:00:00.250  5555  5555 D Other: noise from another app
        12-03 10:00:00.300  1000  1100 I ActivityManager: Start proc 6000:com.foobar/u0a124 for activity {com.foobar/.Main}
        12-03 10:00:00.310  6000  6000 D Bar: foobar app line
        12-03 10:00:00.400  4242  4242 E AndroidRuntime: FATAL EXCEPTION: main
        12-03 10:00:00.400  4242  4242 E AndroidRuntime: Process: com.foo, PID: 4242
        12-03 10:00:00.400  4242  4242 E AndroidRuntime: java.lang.IllegalStateException: boom
        12-03 10:00:00.400  4242  4242 E AndroidRuntime: 	at com.foo.Main.onCreate(Main.java:10)
        12-03 10:00:00.500  7000  7000 E AndroidRuntime: FATAL EXCEPTION: main
        12-03 10:00:00.500  7000  7000 E AndroidRuntime: Process: com.other, PID: 7000
        12-03 10:00:00.500  7000  7000 E AndroidRuntime: java.lang.RuntimeException: not ours
        12-03 10:00:00.600  8000  8000 F libc    : Fatal signal 11 (SIGSEGV) in tid 8000 (x), pid 8000 (com.foo)
        12-03 10:00:00.700  8001  8001 F DEBUG   : Cmdline: com.foobar
        12-03 10:00:00.800  8002  8002 F DEBUG   : Cmdline: com.foo
        not a log line at all
    """.trimIndent().lines()

    @Test
    fun keepsOnlyThePackagesOwnLines() {
        val kept = LaunchLog.filter(log, "com.foo", emptySet(), setOf(1000))
        assertTrue(kept.any { it.contains("hello from the app") })
        assertTrue(kept.any { it.contains("Start proc 4242") })
        assertFalse(kept.any { it.contains("noise from another app") })
        assertFalse(kept.any { it.contains("foobar") })
        // whole crash block of our package
        assertTrue(kept.any { it.contains("IllegalStateException: boom") })
        assertTrue(kept.any { it.contains("at com.foo.Main.onCreate") })
        // crash of someone else
        assertFalse(kept.any { it.contains("not ours") })
        // libc and DEBUG lines that name the package exactly
        assertTrue(kept.any { it.contains("Fatal signal 11") })
        assertTrue(kept.any { it.contains("Cmdline: com.foo") && !it.contains("foobar") })
        assertFalse(kept.any { it.contains("not a log line") })
    }

    @Test
    fun pidofPidsCountToo() {
        val kept = LaunchLog.filter(log, "com.nothing", setOf(5555), setOf(1000))
        assertEquals(1, kept.size)
        assertTrue(kept[0].contains("noise from another app"))
    }

    @Test
    fun capsAtTheLastLines() {
        val many = (1..500).map { "12-03 10:00:00.100  4242  4242 D Foo: line $it" }
        val kept = LaunchLog.filter(many, "com.foo", setOf(4242), cap = 400)
        assertEquals(400, kept.size)
        assertTrue(kept.last().endsWith("line 500"))
    }

    @Test
    fun keepsTheWholeTombstoneBlockOfThePackage() {
        val dump = listOf(
            "12-03 10:00:00.100  4300  4300 F DEBUG   : *** *** *** *** *** *** *** ***",
            "12-03 10:00:00.100  4300  4300 F DEBUG   : pid: 4242, tid: 4242, name: foo  >>> com.foo <<<",
            "12-03 10:00:00.100  4300  4300 F DEBUG   : backtrace:",
            "12-03 10:00:00.100  4300  4300 F DEBUG   :       #00 pc 0001  /data/app/x/lib/arm64/libshield.so",
            "12-03 10:00:00.200  4400  4400 F DEBUG   : *** *** *** *** *** *** *** ***",
            "12-03 10:00:00.200  4400  4400 F DEBUG   : pid: 5, tid: 5, name: foobar  >>> com.foobar <<<",
            "12-03 10:00:00.200  4400  4400 F DEBUG   :       #00 pc 0002  /data/app/y/lib/arm64/libother.so",
        )
        val kept = LaunchLog.filter(dump, "com.foo", emptySet(), emptySet())
        assertEquals(dump.take(4), kept)
    }

    @Test
    fun parsesPidofOutput() {
        assertEquals(setOf(12, 345), LaunchLog.parsePids("12 345\n"))
        assertEquals(emptySet<Int>(), LaunchLog.parsePids(""))
        assertEquals(emptySet<Int>(), LaunchLog.parsePids("pidof: bad"))
    }

    @Test
    fun crashBlockIsKeptEvenFromAnUnknownPid() {
        val block = listOf(
            "12-03 10:00:01.000  9999  9999 E AndroidRuntime: FATAL EXCEPTION: main",
            "12-03 10:00:01.000  9999  9999 E AndroidRuntime: Process: com.foo, PID: 9999",
            "12-03 10:00:01.000  9999  9999 E AndroidRuntime: java.lang.Error: whole block",
            "12-03 10:00:01.000  9999  9999 E AndroidRuntime: \tat com.foo.Main.run(Main.java:1)",
        )
        assertEquals(block, LaunchLog.filter(block, "com.foo", emptySet(), emptySet()))
    }

    @Test
    fun onlySystemServerAndUser0StartProcLinesCount() {
        val fake = "12-03 10:00:00.100  3333  3333 I ActivityManager: Start proc 4242:com.foo/u0a123 for activity"
        val other = "12-03 10:00:00.100  1000  1100 I ActivityManager: Start proc 4343:com.foo/u10a123 for activity"
        val app = listOf("12-03 10:00:00.200  4242  4242 D Foo: x", "12-03 10:00:00.200  4343  4343 D Foo: y")
        // a fake line from an app, or a start in another user, adds no pids
        assertEquals(emptyList<String>(), LaunchLog.filter(listOf(fake) + app, "com.foo", emptySet(), setOf(1000)))
        assertEquals(emptyList<String>(), LaunchLog.filter(listOf(other) + app, "com.foo", emptySet(), setOf(1000)))
    }

    @Test
    fun uidsBelongToUser0() {
        assertEquals(10123, LaunchLog.uidOf("Name:\tx\nUid:\t10123\t10123\t10123\t10123\n"))
        assertEquals(null, LaunchLog.uidOf("nothing"))
        assertTrue(LaunchLog.isUser0(10123))
        assertFalse(LaunchLog.isUser0(1010123))
        assertFalse(LaunchLog.isUser0(10 * 100000 + 10123))
    }

    @Test fun replyIsCutToWholeLinesAndKeepsFirst() {
        val lines = listOf("ALIVE", "aaaa", "bbbb", "cccc")
        assertEquals("ALIVE\naaaa\nbbbb\ncccc", LaunchLog.capReply(lines))
        assertEquals("ALIVE\naaaa", LaunchLog.capReply(lines, 12))
        assertEquals("ALIVE", LaunchLog.capReply(lines, 2))
    }
}
