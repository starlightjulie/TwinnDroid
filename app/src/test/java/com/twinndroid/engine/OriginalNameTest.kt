package com.twinndroid.engine

import com.twinndroid.data.CloneConfig
import com.twinndroid.data.SourceKind
import com.twinndroid.data.keepsOriginalName
import com.twinndroid.data.originalNameFree
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OriginalNameTest {
    private val file = CloneConfig(
        id = "a", sourceKind = SourceKind.FILE, sourcePackage = "com.example.app", sourceLabel = "App",
        clonePackage = "com.example.app.twinn2", label = "App 2",
    )

    @Test
    fun anImportedAppCanKeepItsNameWhenThePhoneDoesntHaveIt() {
        assertTrue(originalNameFree(file, saved = null, originalInstalled = false))
    }

    @Test
    fun theNameIsTakenWhileTheOriginalIsInstalled() {
        assertFalse(originalNameFree(file, saved = null, originalInstalled = true))
    }

    @Test
    fun rebuildingAnAppThatAlreadyKeptItsNameStillWorks() {
        val built = file.copy(clonePackage = "com.example.app", builtVersionCode = 5)
        assertTrue(originalNameFree(built, saved = built, originalInstalled = true))
    }

    @Test
    fun aFailedBuildDoesntCountAsOurs() {
        val tried = file.copy(clonePackage = "com.example.app")
        assertFalse(originalNameFree(tried, saved = tried, originalInstalled = true))
    }

    @Test
    fun aCloneOfAnInstalledAppCanNever() {
        assertFalse(originalNameFree(file.copy(sourceKind = SourceKind.INSTALLED), saved = null, originalInstalled = false))
    }

    @Test
    fun keepsOriginalNameComparesThePackages() {
        assertFalse(file.keepsOriginalName)
        assertTrue(file.copy(clonePackage = "com.example.app").keepsOriginalName)
    }

    @Test
    fun authoritiesStayPutWhenTheNameDoes() {
        assertEquals("shared.files;com.example.app.data", ManifestPatcher.scopedAuthorities("shared.files; com.example.app.data", "com.example.app", "com.example.app"))
        assertEquals("com.b.shared.files", ManifestPatcher.scopedAuthorities("shared.files", "com.a", "com.b"))
    }
}
