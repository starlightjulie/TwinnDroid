package com.twinndroid.lab

import android.content.Context
import android.content.Intent
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.core.graphics.drawable.toBitmap
import com.twinndroid.lab.engine.LabApp
import top.niunaijun.blackboxa.R
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Home-screen shortcuts into Lab's spaces. Every shortcut carries a secret key made once per install,
 * so other apps can't start a clone by sending [ShortcutActivity] a plain intent.
 */
object LabShortcuts {
    const val EXTRA_PACKAGE = "com.twinndroid.lab.extra.SHORTCUT_PACKAGE"
    const val EXTRA_SPACE = "com.twinndroid.lab.extra.SHORTCUT_SPACE"
    const val EXTRA_KEY = "com.twinndroid.lab.extra.SHORTCUT_KEY"

    private const val PREFS = "lab_shortcuts"

    /** A random 32-byte hex secret, made once and kept in private prefs. */
    @Synchronized
    fun key(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.getString("key", null)?.takeIf { it.isNotEmpty() }?.let { return it }
        val bytes = ByteArray(32).also { SecureRandom().nextBytes(it) }
        val hex = bytes.joinToString("") { "%02x".format(it) }
        // commit(), not apply(): a shortcut pinned right now must never carry a key that isn't saved yet.
        prefs.edit().putString("key", hex).commit()
        return hex
    }

    /** The stable shortcut id for one app in one space. */
    fun shortcutId(spaceId: Int, packageName: String): String = "lab_${spaceId}_$packageName"

    /**
     * Disables the pinned shortcuts for [packageNames] in [spaceId] (and drops any dynamic ones), so a
     * shortcut left from a deleted space or removed app can't later open a newer one that reused the id.
     */
    fun disable(context: Context, spaceId: Int, packageNames: Collection<String>) {
        if (packageNames.isEmpty()) return
        val ids = packageNames.map { shortcutId(spaceId, it) }
        // A launcher or shortcut service hiccup must never break deleting a space or removing an app,
        // and one failing call must not skip the other.
        try {
            ShortcutManagerCompat.removeDynamicShortcuts(context, ids)
        } catch (e: Exception) {
        }
        try {
            ShortcutManagerCompat.disableShortcuts(context, ids, context.getString(R.string.lab_shortcut_gone))
        } catch (e: Exception) {
        }
    }

    /**
     * True only for the right key, a well-formed package and a space id that is not negative.
     * The key is compared in constant time. The key itself is global, not per space.
     */
    fun accepts(expectedKey: String, givenKey: String?, packageName: String?, spaceId: Int): Boolean {
        if (expectedKey.isEmpty() || givenKey.isNullOrEmpty()) return false
        if (!LabPackages.isValid(packageName) || spaceId < 0) return false
        return MessageDigest.isEqual(expectedKey.toByteArray(Charsets.UTF_8), givenKey.toByteArray(Charsets.UTF_8))
    }

    /**
     * Asks the launcher to pin a shortcut for [app] in space [spaceId]. The id is stable per
     * (space, package), so pinning twice updates the same shortcut. Returns false if the launcher can't pin.
     * [spaceName] goes into the long label when given.
     */
    fun pin(context: Context, app: LabApp, spaceId: Int, spaceName: String? = null): Boolean {
        if (!ShortcutManagerCompat.isRequestPinShortcutSupported(context)) return false
        val intent = Intent(context, ShortcutActivity::class.java)
            .setAction(Intent.ACTION_VIEW)
            .putExtra(EXTRA_PACKAGE, app.packageName)
            .putExtra(EXTRA_SPACE, spaceId)
            .putExtra(EXTRA_KEY, key(context))
        val bitmap = runCatching { app.icon?.toBitmap(192, 192) }.getOrNull()
        val builder = ShortcutInfoCompat.Builder(context, shortcutId(spaceId, app.packageName))
            .setShortLabel(app.label)
            .setIcon(bitmap?.let(IconCompat::createWithBitmap) ?: IconCompat.createWithResource(context, R.mipmap.ic_launcher))
            .setIntent(intent)
        if (spaceId != 0 && !spaceName.isNullOrBlank()) builder.setLongLabel("${app.label} ($spaceName)")
        // An app removed and added again reuses its id, and a disabled pinned shortcut stays dead
        // until it is enabled. The intent is the same space and app, so turning it back on is safe.
        try {
            ShortcutManagerCompat.enableShortcuts(context, listOf(builder.build()))
        } catch (e: Exception) {
        }
        return ShortcutManagerCompat.requestPinShortcut(context, builder.build(), null)
    }
}
