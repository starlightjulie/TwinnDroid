package com.twinndroid.engine

/** Optional pieces of an app that can't work in a clone and only make it crash. */
object CloneSplits {
    private val META_APPS = listOf("com.facebook.", "com.instagram.")
    private val HELIUM = listOf("heliumcore", "heliumiab")

    /**
     * Facebook and Instagram download their own browser engine, Helium, as on-demand splits. Its code
     * starts its page processes under the original package name, which Android refuses from a clone, and
     * the whole app goes down with it. Being on-demand, the app also has to run on phones that never got
     * them, so a clone goes without.
     */
    fun leaveOut(split: String?, oldPkg: String, newPkg: String): Boolean {
        if (split == null || oldPkg == newPkg || META_APPS.none { oldPkg.startsWith(it) }) return false
        return split.split('.').any { part -> HELIUM.any { part.startsWith(it) } }
    }
}
