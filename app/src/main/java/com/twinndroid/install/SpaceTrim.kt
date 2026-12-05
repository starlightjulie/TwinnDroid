package com.twinndroid.install

/**
 * Picks the built-in apps to take out of a new space. Some phones put every built-in app the maker
 * didn't list into each new profile, so a space starts with its own YouTube, Camera, Gallery and so on.
 *
 * Only built-in apps with a home-screen icon go. Background parts (Google Play services, WebView,
 * media storage, the permission screens) have no icon, so they stay and apps in the space keep working.
 * Taking an app out only affects that space and can be undone with `pm install-existing`.
 */
object SpaceTrim {
    /** Built-in apps with an icon that apps in a space can need. */
    private val KEEP = setOf(
        "com.android.settings",
        "com.android.vending",
        "com.google.android.gms",
        "com.android.chrome",
        "com.google.android.webview",
        "com.android.webview",
        "com.google.android.documentsui",
        "com.android.documentsui",
        // Keyboards: apps in the space need one, and Android refuses to take the one in use out anyway
        "com.google.android.inputmethod.latin",
        "com.samsung.android.honeyboard",
        "com.android.inputmethod.latin",
    )

    fun keeps(packageName: String): Boolean = packageName in KEEP

    /**
     * [launcher] is the output of `cmd package query-activities --components` for the launcher intent, and
     * [system] is `pm list packages -s`, both for the space. [keep] are apps you put in the space yourself.
     * Returns the packages to take out, in the order they were listed.
     */
    fun extras(launcher: String, system: String, keep: Set<String> = emptySet()): List<String> {
        val builtIn = system.lines().map { it.trim().removePrefix("package:") }.filter { ShellArgs.isPackageName(it) }.toSet()
        return launcher.lines()
            .map { it.trim() }
            .filter { ShellArgs.isComponent(it) }
            .map { it.substringBefore('/') }
            .distinct()
            .filter { it in builtIn && !keeps(it) && it !in keep }
    }
}
