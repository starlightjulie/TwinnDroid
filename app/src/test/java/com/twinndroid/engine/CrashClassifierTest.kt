package com.twinndroid.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CrashClassifierTest {
    private fun fixture(name: String): String =
        javaClass.classLoader!!.getResource("crash/$name")!!.readText()

    private fun classify(pkg: String, name: String) = CrashClassifier.classify(pkg, fixture(name))

    @Test fun supercellCloneIsAntiTamper() {
        val r = classify("com.supercell.clashroyale.twin", "supercell_clone.txt")
        assertEquals(CrashCause.ANTI_TAMPER, r.cause)
        assertTrue(r.evidence!!.contains("libsupercell_"))
    }

    // Android 16: the protection throws while its own library loads, so the stack trace only shows
    // Runtime.nativeLoad and the library's name is in the nativeloader line just before the crash.
    @Test fun supercellOnAndroid16IsAntiTamper() {
        val r = classify("com.supercell.clashroyale.twinn2", "supercell_android16.txt")
        assertEquals(CrashCause.ANTI_TAMPER, r.cause)
        assertTrue(r.evidence!!.contains("libsupercell_clashroyale.so"))
    }

    private fun loadCrash(loaderPid: Int, library: String) = """
        DEAD
        12-03 10:00:00.100  1000  1100 I ActivityManager: Start proc 4242:com.foo/u0a123 for activity {com.foo/.Main}
        12-03 10:00:00.300  $loaderPid  $loaderPid D nativeloader: Load /data/app/com.foo/lib/arm64/$library using class loader ns clns-9: ok
        12-03 10:00:00.400  4242  4242 E AndroidRuntime: FATAL EXCEPTION: main
        12-03 10:00:00.400  4242  4242 E AndroidRuntime: Process: com.foo, PID: 4242
        12-03 10:00:00.400  4242  4242 E AndroidRuntime: a.b: 01
        12-03 10:00:00.400  4242  4242 E AndroidRuntime: 	at java.lang.Runtime.nativeLoad(Native Method)
        12-03 10:00:00.400  4242  4242 E AndroidRuntime: 	at java.lang.System.loadLibrary(System.java:1764)
    """.trimIndent()

    @Test fun crashWhileLoadingAnOrdinaryLibraryIsNotAntiTamper() =
        assertEquals(CrashCause.UNKNOWN, CrashClassifier.classify("com.foo", loadCrash(4242, "libgame.so")).cause)

    @Test fun shieldLibraryLoadedByAnotherProcessDoesNotCount() =
        assertEquals(CrashCause.UNKNOWN, CrashClassifier.classify("com.foo", loadCrash(5151, "libsupercell_game.so")).cause)

    @Test fun crashWhileLoadingAShieldLibraryIsAntiTamper() =
        assertEquals(CrashCause.ANTI_TAMPER, CrashClassifier.classify("com.foo", loadCrash(4242, "libsupercell_game.so")).cause)

    @Test fun signatureCheck() =
        assertEquals(CrashCause.SIGNATURE_CHECK, classify("com.example.bank.twin", "signature_check.txt").cause)

    @Test fun missingGms() =
        assertEquals(CrashCause.MISSING_PART, classify("com.example.maps.twin", "missing_gms.txt").cause)

    @Test fun permission() =
        assertEquals(CrashCause.PERMISSION, classify("com.example.notes.twin", "permission.txt").cause)

    @Test fun fineWhenAlive() =
        assertEquals(CrashCause.STARTED_FINE, classify("org.fdroid.fdroid.twin", "fine.txt").cause)

    @Test fun ignoresOtherPackages() {
        val r = classify("com.example.mine.twin", "other_app_noise.txt")
        assertEquals(CrashCause.STARTED_FINE, r.cause)
    }

    @Test fun otherPackagesNoiseDoesNotCountEvenWhenDead() {
        val out = fixture("other_app_noise.txt").replaceFirst("ALIVE", "DEAD")
        assertEquals(CrashCause.UNKNOWN, CrashClassifier.classify("com.example.mine.twin", out).cause)
    }

    @Test fun deadWithNoLinesIsUnknown() {
        val r = CrashClassifier.classify("com.foo", "DEAD\n")
        assertEquals(CrashCause.UNKNOWN, r.cause)
        assertTrue(r.lines.isEmpty())
    }

    @Test fun aliveButFatalIsNotFine() {
        val out = """
            ALIVE
            12-03 10:00:00.100  1000  1100 I ActivityManager: Start proc 4242:com.foo/u0a123 for activity {com.foo/.Main}
            12-03 10:00:00.400  4242  4242 E AndroidRuntime: FATAL EXCEPTION: main
            12-03 10:00:00.400  4242  4242 E AndroidRuntime: Process: com.foo, PID: 4242
            12-03 10:00:00.400  4242  4242 E AndroidRuntime: java.lang.IllegalStateException: boom
        """.trimIndent()
        assertNotEquals(CrashCause.STARTED_FINE, CrashClassifier.classify("com.foo", out).cause)
    }

    @Test fun failedStartIsUnknownWithAmLineAsEvidence() {
        val out = "DEAD\nAM: Error: Activity class {com.foo/com.foo.Main} does not exist.\n"
        val r = CrashClassifier.classify("com.foo", out)
        assertEquals(CrashCause.UNKNOWN, r.cause)
        assertEquals("AM: Error: Activity class {com.foo/com.foo.Main} does not exist.", r.evidence)
    }

    @Test fun aliveWithAmErrorIsNotFine() {
        val r = CrashClassifier.classify("com.foo", "ALIVE\nAM: Error: Activity not started, unable to resolve Intent\n")
        assertEquals(CrashCause.UNKNOWN, r.cause)
    }

    @Test fun evidenceIsTheMatchedLine() {
        val r = classify("com.example.maps.twin", "missing_gms.txt")
        assertNotNull(r.evidence)
        // The first line of the block that matches a rule is the evidence.
        assertTrue(r.evidence!!.contains("Google Play services missing"))
        assertTrue(r.lines.contains(r.evidence))
    }

    @Test fun antiTamperBeatsSignature() {
        val out = """
            DEAD
            12-03 10:00:00.100  1000  1100 I ActivityManager: Start proc 4242:com.foo/u0a123 for activity {com.foo/.Main}
            12-03 10:00:00.400  4242  4242 E AndroidRuntime: FATAL EXCEPTION: main
            12-03 10:00:00.400  4242  4242 E AndroidRuntime: Process: com.foo, PID: 4242
            12-03 10:00:00.400  4242  4242 E AndroidRuntime: java.lang.Error: Signature mismatch, detected by libshield.so
        """.trimIndent()
        assertEquals(CrashCause.ANTI_TAMPER, CrashClassifier.classify("com.foo", out).cause)
    }

    @Test fun benignWordsDoNotMatchWhenDead() {
        val out = """
            DEAD
            12-03 10:00:00.100  1000  1100 I ActivityManager: Start proc 4242:com.foo/u0a123 for activity {com.foo/.Main}
            12-03 10:00:00.200  4242  4242 W PackageManager: signature of cache entry refreshed
            12-03 10:00:00.300  4242  4242 W Foo: permission dialog shown
        """.trimIndent()
        assertEquals(CrashCause.UNKNOWN, CrashClassifier.classify("com.foo", out).cause)
    }

    private fun deadWithCrash(vararg msg: String): String {
        val head = "DEAD\n12-03 10:00:00.100  1000  1100 I ActivityManager: Start proc 4242:com.foo/u0a123 for activity {com.foo/.Main}\n"
        val block = listOf("FATAL EXCEPTION: main", "Process: com.foo, PID: 4242") + msg
        return head + block.joinToString("\n") { "12-03 10:00:00.400  4242  4242 E AndroidRuntime: $it" }
    }

    private fun causeOf(vararg msg: String) = CrashClassifier.classify("com.foo", deadWithCrash(*msg)).cause

    @Test fun handledWarningsDoNotDecideTheCause() {
        val out = """
            DEAD
            12-03 10:00:00.100  1000  1100 I ActivityManager: Start proc 4242:com.foo/u0a123 for activity {com.foo/.Main}
            12-03 10:00:00.200  4242  4242 W System.err: java.lang.SecurityException: Permission Denial: caught and ignored
            12-03 10:00:00.250  4242  4242 W GmsClient: Google Play services out of date
            12-03 10:00:00.300  4242  4242 W Foo: GooglePlayServicesNotAvailableException handled
            12-03 10:00:00.400  4242  4242 E AndroidRuntime: FATAL EXCEPTION: main
            12-03 10:00:00.400  4242  4242 E AndroidRuntime: Process: com.foo, PID: 4242
            12-03 10:00:00.400  4242  4242 E AndroidRuntime: java.lang.NullPointerException: x
        """.trimIndent()
        val r = CrashClassifier.classify("com.foo", out)
        assertEquals(CrashCause.UNKNOWN, r.cause)
        assertTrue(r.evidence!!.contains("NullPointerException"))
    }

    @Test fun causedByLinesCount() =
        assertEquals(
            CrashCause.PERMISSION,
            causeOf("java.lang.RuntimeException: wrapper", "Caused by: java.lang.SecurityException: not allowed"),
        )

    @Test fun missingNativeLibrary() =
        assertEquals(
            CrashCause.MISSING_PART,
            causeOf("java.lang.UnsatisfiedLinkError: dlopen failed: library \"libfoo.so\" not found"),
        )

    @Test fun missingResource() =
        assertEquals(CrashCause.MISSING_PART, causeOf("android.content.res.Resources${'$'}NotFoundException: Resource ID #0x7f0a0001"))

    @Test fun missingClass() =
        assertEquals(
            CrashCause.MISSING_PART,
            causeOf("java.lang.ClassNotFoundException: Didn't find class \"com.foo.Bar\" on path: DexPathList"),
        )

    @Test fun missingClassDefinition() =
        assertEquals(CrashCause.MISSING_PART, causeOf("java.lang.NoClassDefFoundError: Failed resolution of: Lcom/foo/Bar;"))

    @Test fun tombstoneOfAnotherPackageIsIgnored() {
        val dump = fixture("supercell_clone.txt").replace(">>> com.supercell.clashroyale.twin <<<", ">>> com.other <<<")
        assertEquals(CrashCause.UNKNOWN, CrashClassifier.classify("com.supercell.clashroyale.twin", dump).cause)
    }

    @Test fun linesDropHeaderAndAreCapped() {
        val body = (1..500).joinToString("\n") { "12-03 10:00:00.100  4242  4242 I Foo: line $it" }
        val out = "ALIVE\nAM: Warning: x\n12-03 10:00:00.100  1000  1100 I ActivityManager: Start proc 4242:com.foo/u0a123 for activity {a}\n$body"
        val r = CrashClassifier.classify("com.foo", out)
        assertEquals(400, r.lines.size)
        assertTrue(r.lines.none { it == "ALIVE" })
    }
}
