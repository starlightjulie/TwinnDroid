package com.twinndroid.lab.engine

import android.content.Context
import android.graphics.drawable.Drawable
import android.util.Log
import java.io.File
import top.niunaijun.blackbox.BlackBoxCore

data class LabSpace(val id: Int, val name: String)

data class LabApp(val packageName: String, val label: String, val icon: Drawable?)

/**
 * A small facade over the BlackBox engine, with named spaces on top.
 *
 * Everything here is synchronous and talks to the engine, so call it off the main thread
 * (the view model wraps it in Dispatchers.IO).
 *
 * Expected engine failures do not throw: [apps] returns null, [add] returns the error text,
 * [open], [deleteSpace] and [remove] return false, [createSpace] returns null, and the rest log and
 * carry on. No English text of our own is returned for the UI to show.
 */
object LabEngine {
    private const val TAG = "LabEngine"
    private const val PREFS = "lab_spaces"
    private const val KEY_NAMES = "names"

    private fun core() = BlackBoxCore.get()

    private fun loadNames(context: Context): Map<Int, String> =
        LabSpaces.decode(
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_NAMES, "") ?: ""
        )

    private fun saveNames(context: Context, names: Map<Int, String>) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_NAMES, LabSpaces.encode(names)).apply()
    }

    /**
     * Spaces the engine has, with their stored names. Names for ids the engine does not have
     * are dropped, ids with no name get the default one. On first run it creates space 0.
     */
    fun spaces(context: Context): List<LabSpace> {
        val ids = try {
            var users = core().users.map { it.id }
            if (users.isEmpty()) {
                core().createUser(0)
                users = core().users.map { it.id }
            }
            users.distinct().sorted()
        } catch (e: Exception) {
            Log.w(TAG, "spaces failed: ${e.message}")
            emptyList()
        }
        val stored = loadNames(context)
        val kept = stored.filterKeys { it in ids }
        if (ids.isNotEmpty() && kept.size != stored.size) saveNames(context, kept)
        return ids.map { id ->
            LabSpace(id, kept[id]?.takeIf { it.isNotBlank() } ?: LabSpaces.defaultName(id))
        }
    }

    /** The new space, or null if the engine refused to make one. */
    fun createSpace(context: Context, name: String): LabSpace? {
        val existing = core().users.map { it.id }.toSet()
        val id = LabSpaces.nextId(existing)
        if (core().createUser(id) == null) return null
        val finalName = name.trim().ifBlank { LabSpaces.defaultName(id) }
        saveNames(context, loadNames(context) + (id to finalName))
        return LabSpace(id, LabSpaces.decode(LabSpaces.encode(mapOf(id to finalName)))[id] ?: finalName)
    }

    fun renameSpace(context: Context, id: Int, name: String) {
        val clean = name.trim()
        val names = loadNames(context)
        saveNames(context, if (clean.isBlank()) names - id else names + (id to clean))
    }

    /**
     * Space 0 cannot be deleted: asking for it does nothing and returns false. Returns false if
     * the engine fails, and then the space and its name are kept. Otherwise drops the name too.
     */
    fun deleteSpace(context: Context, id: Int): Boolean {
        if (!LabSpaces.canDelete(id)) return false
        try {
            core().deleteUser(id)
        } catch (e: Exception) {
            Log.w(TAG, "deleteSpace $id failed: ${e.message}")
            return false
        }
        saveNames(context, loadNames(context) - id)
        return true
    }

    /** Apps in a space, labels and icons from the host package manager. Null if the engine fails (an empty list means the space is empty). */
    fun apps(context: Context, spaceId: Int): List<LabApp>? {
        return try {
            val list = core().getInstalledApplications(0, spaceId) ?: return emptyList()
            val pm = BlackBoxCore.getPackageManager()
            list.mapNotNull { info ->
                val pkg = info?.packageName
                if (pkg.isNullOrBlank() || core().isBlackBoxApp(pkg)) return@mapNotNull null
                val label = try { pm.getApplicationLabel(info).toString() } catch (e: Exception) { pkg }
                val icon = try { pm.getApplicationIcon(info) } catch (e: Exception) { null }
                LabApp(pkg, label, icon)
            }.sortedBy { it.label.lowercase() }
        } catch (e: Exception) {
            Log.w(TAG, "apps failed for $spaceId: ${e.message}")
            null
        }
    }

    /**
     * Clones an app already installed on the phone into a space. Null means it worked. On failure it
     * returns the engine's own text, or an empty string when there is none (the UI words that itself).
     */
    fun add(packageName: String, spaceId: Int): String? {
        // A null result means the engine process died during the call; never show that as raw text.
        val result = EngineRetry.once { core().installPackageAsUser(packageName, spaceId) } ?: return ""
        return if (result.success) null else result.msg ?: ""
    }

    /** Adds an app from an unpacked file (see [LabImport]) to a space. Same answers as [add]. */
    fun addFile(base: File, spaceId: Int): String? {
        val pkg = LabImport.identify(base)?.packageName ?: return ""
        val result = EngineRetry.once { core().installPackageAsUser(base, spaceId) } ?: return ""
        if (!result.success) return result.msg ?: ""
        // The engine can call it a success after an internal failure, so check the app is really there.
        return if (core().isInstalled(pkg, spaceId)) null else ""
    }

    fun open(packageName: String, spaceId: Int): Boolean =
        try { core().launchApk(packageName, spaceId) } catch (e: Exception) {
            Log.w(TAG, "open $packageName failed: ${e.message}")
            false
        }

    fun clear(packageName: String, spaceId: Int) = quietly("clear") { core().clearPackage(packageName, spaceId) }

    fun stop(packageName: String, spaceId: Int) = quietly("stop") { core().stopPackage(packageName, spaceId) }

    /** False if the engine failed. */
    fun remove(packageName: String, spaceId: Int): Boolean {
        // The engine swallows its own failures here, so check the app is really gone before saying so.
        val gone = EngineRetry.once(accept = { it }) {
            core().uninstallPackageAsUser(packageName, spaceId)
            !core().isInstalled(packageName, spaceId)
        }
        if (gone == null) Log.w(TAG, "remove failed for $packageName in $spaceId")
        return gone == true
    }

    private inline fun quietly(what: String, block: () -> Unit) {
        try { block() } catch (e: Exception) { Log.w(TAG, "$what failed: ${e.message}") }
    }
}
