package com.twinndroid.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class UpdateDownloaderCleanupTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun put(cache: File, name: String) = File(File(cache, "update").apply { mkdirs() }, name).apply { writeText("x") }

    @Test fun cleanupForOneSpecLeavesTheOtherAlone() {
        val cache = tmp.newFolder()
        val twinn = put(cache, ApkSpecs.TWINNDROID.assetName)
        val lab = put(cache, ApkSpecs.LAB.assetName)
        UpdateDownloader.cleanupIn(cache, ApkSpecs.LAB)
        assertFalse(lab.exists())
        assertTrue(twinn.exists())
        UpdateDownloader.cleanupIn(cache, ApkSpecs.TWINNDROID)
        assertFalse(twinn.exists())
    }

    @Test fun cleanupAlsoRemovesThatSpecsPartFilesOnly() {
        val cache = tmp.newFolder()
        val labPart = put(cache, UpdateDownloader.partName(ApkSpecs.LAB.assetName, "ab12cd34"))
        val twinnPart = put(cache, UpdateDownloader.partName(ApkSpecs.TWINNDROID.assetName, "ef56ab78"))
        UpdateDownloader.cleanupIn(cache, ApkSpecs.LAB)
        assertFalse(labPart.exists())
        assertTrue(twinnPart.exists())
    }

    @Test fun partNamesAreUniquePerJobAndNeverTheFinalName() {
        val a = UpdateDownloader.partName(ApkSpecs.LAB.assetName, "one")
        val b = UpdateDownloader.partName(ApkSpecs.LAB.assetName, "two")
        assertTrue(a != b)
        assertTrue(UpdateDownloader.isPartOf(ApkSpecs.LAB.assetName, a))
        assertFalse(UpdateDownloader.isPartOf(ApkSpecs.LAB.assetName, ApkSpecs.LAB.assetName))
        assertFalse(UpdateDownloader.isPartOf(ApkSpecs.TWINNDROID.assetName, a))
    }

    @Test fun cleanupWithNothingThereDoesNotThrow() {
        UpdateDownloader.cleanupIn(tmp.newFolder(), ApkSpecs.LAB)
    }
}
