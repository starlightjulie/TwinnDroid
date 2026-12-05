package com.twinndroid.data

/**
 * Which official APK to download and how to check it. One download and verify path serves both
 * TwinnDroid and Lab, and each spec only ever accepts its own asset name, package and signing key.
 */
data class ApkSpec(
    /** Exact release asset name, for example `TwinnDroid.apk`. */
    val assetName: String,
    /** The package the archive must declare. */
    val packageName: String,
    /** SHA-256 of the only certificate allowed to sign it (hex, any case, colons ignored). */
    val certSha256: String,
    /** True when the archive must be newer than the installed copy of [packageName]. */
    val requireNewer: Boolean,
)

object ApkSpecs {
    /** TwinnDroid itself: signed by the official key and must be newer than what is installed. */
    val TWINNDROID = ApkSpec(
        assetName = "TwinnDroid.apk",
        packageName = "com.twinndroid",
        certSha256 = OfficialBuild.CERT_SHA256,
        requireNewer = true,
    )

    /** TwinnDroid Lab: its own package and its own key. Any version may be installed. */
    val LAB = ApkSpec(
        assetName = "TwinnDroid_Lab.apk",
        packageName = "com.twinndroid.lab",
        certSha256 = "13E9674F4EBCC39822992A4DFEC523CB551E04C72C05C5927AC88493598B300A",
        requireNewer = false,
    )
}
