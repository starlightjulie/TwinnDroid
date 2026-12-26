package com.twinndroid.lab.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class LabImportTest {
    @get:Rule val tmp = TemporaryFolder()
    private lateinit var out: File
    private val arm64 = listOf("arm64-v8a")

    @Before fun setUp() { out = File(tmp.root, "out") }

    private fun names() = out.list()!!.sorted()

    @Test fun plainApkBecomesTheBase() {
        val base = LabImport.unpack(file("app.apk", apk("com.example.app")), out, arm64)
        assertEquals("base.apk", base.name)
        assertEquals(ApkIdentity("com.example.app", null), LabImport.identify(base))
        assertEquals(listOf("base.apk"), names())
    }

    /** An .xapk names its base after the package, so file names can't be trusted. */
    @Test fun bundleIsSortedByWhatThePiecesSayTheyAre() {
        val picked = file(
            "app.xapk",
            zip(
                "config.arm64_v8a.apk" to apk("com.example.app", "config.arm64_v8a"),
                "config.x86_64.apk" to apk("com.example.app", "config.x86_64"),
                "config.en.apk" to apk("com.example.app", "config.en"),
                "com.example.app.apk" to apk("com.example.app"),
                "manifest.json" to "{}".toByteArray(),
                "Android/obb/main.obb" to ByteArray(4),
            ),
        )
        LabImport.unpack(picked, out, arm64)
        assertEquals(listOf("base.apk", "split_config.arm64_v8a.apk", "split_config.en.apk"), names())
        assertEquals(ApkIdentity("com.example.app", null), LabImport.identify(File(out, "base.apk")))
    }

    @Test fun bundletoolSetsUseThePiecesOnce() {
        val picked = file(
            "app.apks",
            zip(
                "standalones/standalone-arm64.apk" to apk("com.example.app"),
                "splits/base-master.apk" to apk("com.example.app"),
                "splits/base-master_2.apk" to apk("com.example.app"),
                "splits/base-arm64_v8a.apk" to apk("com.example.app", "config.arm64_v8a"),
                "splits/base-arm64_v8a_2.apk" to apk("com.example.app", "config.arm64_v8a"),
            ),
        )
        LabImport.unpack(picked, out, arm64)
        assertEquals(listOf("base.apk", "split_config.arm64_v8a.apk"), names())
    }

    @Test fun otherCpusAreRefused() {
        val picked = file("app.apks", zip("base.apk" to apk("a.b"), "x.apk" to apk("a.b", "config.x86")))
        assertProblem(LabImport.Problem.WRONG_CPU, picked)
    }

    @Test fun thingsThatArentAppsAreRefused() {
        assertProblem(LabImport.Problem.NOT_AN_APP, file("a.txt", "hello".toByteArray()))
        assertProblem(LabImport.Problem.NOT_AN_APP, file("a.zip", zip("readme.md" to ByteArray(3))))
        assertProblem(LabImport.Problem.NOT_AN_APP, file("s.apk", apk("a.b", "config.en")))
        assertProblem(LabImport.Problem.NOT_AN_APP, file("s.apks", zip("s.apk" to apk("a.b", "config.en"))))
    }

    /** A split's name comes from the file, so it must not be able to write outside the folder. */
    @Test fun splitNamesCantEscapeTheFolder() {
        val picked = file("app.apks", zip("base.apk" to apk("a.b"), "e.apk" to apk("a.b", "../../evil")))
        LabImport.unpack(picked, out, arm64)
        assertEquals(listOf("base.apk", "split_.._.._evil.apk"), names())
    }

    @Test fun readsBothStringEncodings() {
        assertEquals(ApkIdentity("com.example.app", "x"), LabImport.parseManifest(manifest("com.example.app", "x", utf8 = true)))
        assertEquals(ApkIdentity("com.example.app", "x"), LabImport.parseManifest(manifest("com.example.app", "x", utf8 = false)))
    }

    @Test fun nonsenseIsNull() = assertNull(LabImport.identify(file("n.apk", zip("AndroidManifest.xml" to ByteArray(40)))))

    /** Set LAB_TEST_APK to a real APK to check the reader against it. */
    @Test fun readsARealApk() {
        val path = System.getenv("LAB_TEST_APK")
        assumeTrue(path != null)
        for (p in path!!.split(',')) println("$p -> ${LabImport.identify(File(p)) ?: error("not read: $p")}")
    }

    private fun assertProblem(problem: LabImport.Problem, picked: File) {
        out.deleteRecursively()
        assertEquals(problem, assertThrows(LabImport.ImportException::class.java) { LabImport.unpack(picked, out, arm64) }.problem)
    }

    private fun file(name: String, bytes: ByteArray) = File(tmp.root, name).apply { writeBytes(bytes) }

    private fun zip(vararg entries: Pair<String, ByteArray>): ByteArray {
        val o = ByteArrayOutputStream()
        ZipOutputStream(o).use { z -> for ((n, b) in entries) { z.putNextEntry(ZipEntry(n)); z.write(b); z.closeEntry() } }
        return o.toByteArray()
    }

    private fun apk(pkg: String, split: String? = null) = zip("AndroidManifest.xml" to manifest(pkg, split, utf8 = split == null))

    /** The smallest binary manifest that has a string pool and a <manifest> element. */
    private fun manifest(pkg: String, split: String?, utf8: Boolean): ByteArray {
        val strings = listOfNotNull("manifest", "package", pkg, split?.let { "split" }, split)
        val offsets = ArrayList<Int>()
        val data = ByteArrayOutputStream()
        for (s in strings) {
            offsets += data.size()
            if (utf8) {
                data.write(s.length); data.write(s.length); data.write(s.toByteArray()); data.write(0)
            } else {
                data.write(byteArrayOf(s.length.toByte(), 0)); data.write(s.toByteArray(Charsets.UTF_16LE)); data.write(byteArrayOf(0, 0))
            }
        }
        while (data.size() % 4 != 0) data.write(0)
        val poolSize = 28 + offsets.size * 4 + data.size()
        val attrs = if (split == null) 1 else 2
        val elementSize = 36 + attrs * 20
        val b = ByteBuffer.allocate(8 + poolSize + elementSize).order(ByteOrder.LITTLE_ENDIAN)
        b.putShort(3).putShort(8).putInt(b.capacity())
        b.putShort(1).putShort(28).putInt(poolSize).putInt(strings.size).putInt(0)
            .putInt(if (utf8) 0x100 else 0).putInt(28 + offsets.size * 4).putInt(0)
        offsets.forEach { b.putInt(it) }
        b.put(data.toByteArray())
        b.putShort(0x0102).putShort(16).putInt(elementSize).putInt(1).putInt(-1)
            .putInt(-1).putInt(0).putShort(20).putShort(20).putShort(attrs.toShort()).putShort(0).putShort(0).putShort(0)
        for (i in 0 until attrs) b.putInt(-1).putInt(1 + i * 2).putInt(2 + i * 2).putShort(8).put(0).put(3).putInt(2 + i * 2)
        return b.array()
    }
}
