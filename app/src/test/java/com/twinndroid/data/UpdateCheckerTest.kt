package com.twinndroid.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCheckerTest {

    private val good =
        "https://github.com/starlightjulie/TwinnDroid/releases/download/3.0.1/TwinnDroid.apk"

    private fun release(vararg assets: Pair<String, String>): JsonObject = buildJsonObject {
        putJsonArray("assets") {
            for ((n, u) in assets) add(buildJsonObject { put("name", n); put("browser_download_url", u) })
        }
    }

    private val labGood =
        "https://github.com/starlightjulie/TwinnDroid/releases/download/3.0.0/TwinnDroid_Lab.apk"

    private fun pickTd(r: JsonObject) = UpdateChecker.pickAsset(r, ApkSpecs.TWINNDROID.assetName)

    @Test
    fun pickAssetTakesLabWhenBothAreAttached() {
        val r = release("TwinnDroid.apk" to good, "TwinnDroid_Lab.apk" to labGood)
        assertEquals(labGood, UpdateChecker.pickAsset(r, ApkSpecs.LAB.assetName))
        assertEquals(good, UpdateChecker.pickAsset(r, ApkSpecs.TWINNDROID.assetName))
    }

    @Test
    fun pickAssetRefusesBadLabAssets() {
        val lab = ApkSpecs.LAB.assetName
        assertNull(UpdateChecker.pickAsset(release("TwinnDroid_Lab.apk.zip" to labGood + ".zip"), lab))
        assertNull(
            UpdateChecker.pickAsset(
                release("TwinnDroid_Lab.apk" to labGood.replace("starlightjulie/TwinnDroid", "someone-else/TwinnDroid")),
                lab,
            ),
        )
        // A TwinnDroid-only release has no Lab to offer.
        assertNull(UpdateChecker.pickAsset(release("TwinnDroid.apk" to good), lab))
    }

    @Test
    fun lookupSeparatesFailedFromNotAttached() {
        val lab = ApkSpecs.LAB.assetName
        assertEquals(AssetLookup.Failed, UpdateChecker.lookup(null, lab))
        assertEquals(AssetLookup.NotAttached, UpdateChecker.lookup(release("TwinnDroid.apk" to good), lab))
        assertEquals(AssetLookup.Found(labGood), UpdateChecker.lookup(release("TwinnDroid_Lab.apk" to labGood), lab))
    }

    @Test
    fun officialUrlIsPerAssetName() {
        assertTrue(UpdateChecker.isOfficialAssetUrl(labGood, "TwinnDroid_Lab.apk"))
        assertFalse(UpdateChecker.isOfficialAssetUrl(labGood, "TwinnDroid.apk"))
        assertFalse(UpdateChecker.isOfficialAssetUrl(good, "TwinnDroid_Lab.apk"))
    }

    @Test
    fun labUrlTricksAreRefusedToo() {
        val base = "https://github.com/starlightjulie/TwinnDroid/releases/download/x/TwinnDroid_Lab.apk"
        val tricks = listOf(
            "https://github.com@evil.io/starlightjulie/TwinnDroid/releases/download/x/TwinnDroid_Lab.apk",
            "https://github.com:8443/starlightjulie/TwinnDroid/releases/download/x/TwinnDroid_Lab.apk",
            "https://github.com/starlightjulie/TwinnDroid/releases/download/../TwinnDroid_Lab.apk",
            "https://github.com/starlightjulie/TwinnDroid/releases/download/%2e%2e/TwinnDroid_Lab.apk",
            "https://github.com/starlightjulie/TwinnDroid/releases/download/x/TwinnDroid_Lab%2Eapk",
            "$base?a=b",
            "$base#f",
            " $base",
            base.replace("https://", "http://"),
            base.replace("/x/", "//"),
            base.replace("/x/", "/a/b/"),
            base.replace("starlightjulie/TwinnDroid", "starlightjulie/TwinnDroid-evil"),
        )
        for (url in tricks) {
            assertFalse("should refuse <$url>", UpdateChecker.isOfficialAssetUrl(url, "TwinnDroid_Lab.apk"))
            assertFalse("should refuse <$url>", UpdateChecker.isOfficialAssetUrl(url, "TwinnDroid.apk"))
        }
    }

    @Test
    fun pickApkTakesExactNameAndOfficialUrl() {
        assertEquals(good, pickTd(release("TwinnDroid.apk" to good)))
    }

    @Test
    fun pickApkAcceptsRealWorldTags() {
        for (tag in listOf("3.0.1", "v3.0.1", "3.0.1-rc1")) {
            val url = good.replace("3.0.1/", "$tag/")
            assertEquals(url, pickTd(release("TwinnDroid.apk" to url)))
        }
    }

    @Test
    fun pickApkSkipsLabAndTakesTheRealOne() {
        val lab = good.replace("TwinnDroid.apk", "TwinnDroid_Lab.apk")
        assertEquals(
            good,
            pickTd(release("TwinnDroid_Lab.apk" to lab, "TwinnDroid.apk" to good)),
        )
    }

    @Test
    fun pickApkRefusesLookalikes() {
        val bad = listOf(
            "TwinnDroid.apk.zip" to good.replace("TwinnDroid.apk", "TwinnDroid.apk.zip"),
            "twinndroid.apk" to good.replace("TwinnDroid.apk", "twinndroid.apk"),
            "TwinnDroid.apk" to good.replace("starlightjulie/TwinnDroid", "someone-else/TwinnDroid"),
            "TwinnDroid.apk" to good.replace("https://", "http://"),
            "TwinnDroid.apk" to "https://github.com.evil.io/starlightjulie/TwinnDroid/releases/download/x/TwinnDroid.apk",
        )
        for ((name, url) in bad) {
            assertNull("should refuse $name $url", pickTd(release(name to url)))
        }
    }

    @Test
    fun pickApkRefusesUrlTricks() {
        val tricks = listOf(
            // userinfo: the real host is evil.io
            "https://github.com@evil.io/starlightjulie/TwinnDroid/releases/download/x/TwinnDroid.apk",
            "https://github.com:pw@evil.io/starlightjulie/TwinnDroid/releases/download/x/TwinnDroid.apk",
            "https://starlightjulie@github.com/starlightjulie/TwinnDroid/releases/download/x/TwinnDroid.apk",
            // other port
            "https://github.com:8443/starlightjulie/TwinnDroid/releases/download/x/TwinnDroid.apk",
            "https://github.com:443/starlightjulie/TwinnDroid/releases/download/x/TwinnDroid.apk",
            // dot segments climbing out of the prefix
            "https://github.com/starlightjulie/TwinnDroid/releases/download/../../../../evil/x/releases/download/x/TwinnDroid.apk",
            "https://github.com/starlightjulie/TwinnDroid/releases/download/x/../TwinnDroid.apk",
            "https://github.com/starlightjulie/TwinnDroid/releases/download/./TwinnDroid.apk",
            // percent-encoded dots, slashes and letters
            "https://github.com/starlightjulie/TwinnDroid/releases/download/%2e%2e/%2e%2e/evil/TwinnDroid.apk",
            "https://github.com/starlightjulie/TwinnDroid/releases/download/x%2FTwinnDroid.apk",
            "https://github.com/starlightjulie/Twinn%44roid/releases/download/x/TwinnDroid.apk",
            "https://github.com/starlightjulie/TwinnDroid/releases/download/x/TwinnDroid%2Eapk",
            // case in host or path
            "https://GitHub.com/starlightjulie/TwinnDroid/releases/download/x/TwinnDroid.apk",
            "https://github.com/StarlightJulie/TwinnDroid/releases/download/x/TwinnDroid.apk",
            // query or fragment tacked on
            "https://github.com/starlightjulie/TwinnDroid/releases/download/x/TwinnDroid.apk?a=b",
            "https://github.com/starlightjulie/TwinnDroid/releases/download/x/TwinnDroid.apk#frag",
            // backslash, whitespace, control chars
            "https://github.com\\@evil.io/starlightjulie/TwinnDroid/releases/download/x/TwinnDroid.apk",
            " https://github.com/starlightjulie/TwinnDroid/releases/download/x/TwinnDroid.apk",
            "https://github.com/starlightjulie/TwinnDroid/releases/download/x/TwinnDroid.apk ",
            // wrong schemes, empty tag, extra path depth
            "ftp://github.com/starlightjulie/TwinnDroid/releases/download/x/TwinnDroid.apk",
            "//github.com/starlightjulie/TwinnDroid/releases/download/x/TwinnDroid.apk",
            "https://github.com/starlightjulie/TwinnDroid/releases/download//TwinnDroid.apk",
            "https://github.com/starlightjulie/TwinnDroid/releases/download/a/b/TwinnDroid.apk",
            "https://github.com/starlightjulie/TwinnDroid/releases/download/TwinnDroid.apk",
            // sibling repo with the same prefix text
            "https://github.com/starlightjulie/TwinnDroid-evil/releases/download/x/TwinnDroid.apk",
            "https://github.com/starlightjulie/TwinnDroid/releases/downloadx/x/TwinnDroid.apk",
            "",
        )
        for (name in listOf("TwinnDroid.apk", "TwinnDroid_Lab.apk")) {
            for (trick in tricks) {
                val url = trick.replace("TwinnDroid.apk", name)
                assertFalse("should refuse <$url> for $name", UpdateChecker.isOfficialAssetUrl(url, name))
                assertNull("should refuse <$url> for $name", UpdateChecker.pickAsset(release(name to url), name))
            }
        }
    }

    @Test
    fun unknownAssetNamesAreRefused() {
        val empty = "https://github.com/starlightjulie/TwinnDroid/releases/download/x/"
        assertFalse(UpdateChecker.isOfficialAssetUrl(empty, ""))
        assertNull(UpdateChecker.pickAsset(release("" to empty), ""))
        val renamed = ApkSpecs.LAB.copy(assetName = "Other.apk")
        val url = "https://github.com/starlightjulie/TwinnDroid/releases/download/x/Other.apk"
        assertFalse(UpdateChecker.isOfficialAssetUrl(url, renamed.assetName))
        assertNull(UpdateChecker.pickAsset(release("Other.apk" to url), renamed.assetName))
    }

    @Test
    fun pickApkIgnoresLabAsset() {
        val lab = good.replace("TwinnDroid.apk", "TwinnDroid_Lab.apk")
        assertNull(pickTd(release("TwinnDroid_Lab.apk" to lab)))
    }

    @Test
    fun pickApkHandlesMissingOrOddAssets() {
        assertNull(pickTd(Json.parseToJsonElement("{}").jsonObject))
        assertNull(pickTd(Json.parseToJsonElement("""{"assets":"x"}""").jsonObject))
        assertNull(pickTd(Json.parseToJsonElement("""{"assets":[1,{"name":"TwinnDroid.apk"}]}""").jsonObject))
        assertNull(pickTd(Json.parseToJsonElement("""{"assets":[{"name":"TwinnDroid.apk","browser_download_url":null}]}""").jsonObject))
    }

    @Test
    fun pickApkIgnoresAnEvilAssetAndTakesALaterGoodOne() {
        val evil = "https://evil.io/starlightjulie/TwinnDroid/releases/download/x/TwinnDroid.apk"
        assertEquals(
            good,
            pickTd(release("TwinnDroid.apk" to evil, "TwinnDroid.apk" to good)),
        )
    }

    @Test
    fun judgeAcceptsOfficialNewer() {
        assertEquals(
            VerifyResult.Ok,
            UpdateDownloader.judge(listOf(OfficialBuild.CERT_SHA256), 15, 14L, ApkSpecs.TWINNDROID),
        )
    }

    @Test
    fun judgeRefusesOtherSigner() {
        val other = "AB".repeat(32)
        assertEquals(
            VerifyResult.WrongSigner,
            UpdateDownloader.judge(listOf(other), 15, 14L, ApkSpecs.TWINNDROID),
        )
        assertEquals(
            VerifyResult.WrongSigner,
            UpdateDownloader.judge(listOf(OfficialBuild.CERT_SHA256, other), 15, 14L, ApkSpecs.TWINNDROID),
        )
    }

    @Test
    fun judgeRefusesNoSigner() {
        assertEquals(
            VerifyResult.WrongSigner,
            UpdateDownloader.judge(emptyList(), 15, 14L, ApkSpecs.TWINNDROID),
        )
    }

    @Test
    fun judgeRefusesSameOrOlder() {
        assertEquals(
            VerifyResult.NotNewer,
            UpdateDownloader.judge(listOf(OfficialBuild.CERT_SHA256), 14, 14L, ApkSpecs.TWINNDROID),
        )
        assertEquals(
            VerifyResult.NotNewer,
            UpdateDownloader.judge(listOf(OfficialBuild.CERT_SHA256), 13, 14L, ApkSpecs.TWINNDROID),
        )
    }

    @Test
    fun judgeChecksSignerBeforeVersion() {
        assertEquals(
            VerifyResult.WrongSigner,
            UpdateDownloader.judge(listOf("AB".repeat(32)), 14, 14L, ApkSpecs.TWINNDROID),
        )
    }

    @Test
    fun judgeIsCaseInsensitiveAndIgnoresColons() {
        val lower = OfficialBuild.CERT_SHA256.lowercase()
        assertEquals(
            VerifyResult.Ok,
            UpdateDownloader.judge(listOf(lower), 15, 14L, ApkSpecs.TWINNDROID),
        )
        val colons = OfficialBuild.CERT_SHA256.chunked(2).joinToString(":")
        assertEquals(
            VerifyResult.Ok,
            UpdateDownloader.judge(listOf(colons), 15, 14L, ApkSpecs.TWINNDROID),
        )
        assertEquals(
            VerifyResult.Ok,
            UpdateDownloader.judge(listOf(OfficialBuild.CERT_SHA256), 15, 14L, ApkSpecs.TWINNDROID.copy(certSha256 = colons.lowercase())),
        )
    }

    @Test
    fun judgeRefusesEmptyExpected() {
        assertEquals(
            VerifyResult.WrongSigner,
            UpdateDownloader.judge(listOf(""), 15, 14L, ApkSpecs.TWINNDROID.copy(certSha256 = "")),
        )
    }
}
