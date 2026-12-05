package com.twinndroid.data

import org.junit.Assert.assertEquals
import org.junit.Test

class ApkSpecTest {

    private val labCert = "13E9674F4EBCC39822992A4DFEC523CB551E04C72C05C5927AC88493598B300A"
    private val other = "AB".repeat(32)

    @Test
    fun specsHoldTheExpectedValues() {
        assertEquals(ApkSpec("TwinnDroid.apk", "com.twinndroid", OfficialBuild.CERT_SHA256, true), ApkSpecs.TWINNDROID)
        assertEquals(ApkSpec("TwinnDroid_Lab.apk", "com.twinndroid.lab", labCert, false), ApkSpecs.LAB)
    }

    @Test
    fun labKeyIsNeverAcceptedForTwinnDroid() {
        assertEquals(VerifyResult.WrongSigner, UpdateDownloader.judge(listOf(labCert), 1, null, ApkSpecs.TWINNDROID))
    }

    @Test
    fun twinnDroidKeyIsNeverAcceptedForLab() {
        assertEquals(
            VerifyResult.WrongSigner,
            UpdateDownloader.judge(listOf(OfficialBuild.CERT_SHA256), 1, null, ApkSpecs.LAB),
        )
    }

    @Test
    fun labAcceptsItsKeyInAnyFormat() {
        val colonsLower = labCert.chunked(2).joinToString(":").lowercase()
        assertEquals(VerifyResult.Ok, UpdateDownloader.judge(listOf(colonsLower), 1, null, ApkSpecs.LAB))
    }

    @Test
    fun everySignerMustMatch() {
        assertEquals(VerifyResult.WrongSigner, UpdateDownloader.judge(listOf(labCert, other), 1, null, ApkSpecs.LAB))
    }

    @Test
    fun noSignerFails() {
        assertEquals(VerifyResult.WrongSigner, UpdateDownloader.judge(emptyList(), 1, null, ApkSpecs.LAB))
    }

    @Test
    fun twinnDroidNeedsANewerVersion() {
        assertEquals(
            VerifyResult.NotNewer,
            UpdateDownloader.judge(listOf(OfficialBuild.CERT_SHA256), 14, 14, ApkSpecs.TWINNDROID),
        )
        assertEquals(
            VerifyResult.Ok,
            UpdateDownloader.judge(listOf(OfficialBuild.CERT_SHA256), 15, 14, ApkSpecs.TWINNDROID),
        )
    }

    @Test
    fun nullInstalledVersionMeansNothingInstalled() {
        assertEquals(
            VerifyResult.Ok,
            UpdateDownloader.judge(listOf(OfficialBuild.CERT_SHA256), 15, null, ApkSpecs.TWINNDROID),
        )
    }

    @Test
    fun labDoesNotNeedANewerVersion() {
        assertEquals(VerifyResult.Ok, UpdateDownloader.judge(listOf(labCert), 1, 5, ApkSpecs.LAB))
    }
}
