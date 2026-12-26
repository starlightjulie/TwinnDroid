package com.twinndroid.lab.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.twinndroid.lab.LabShortcuts
import com.twinndroid.lab.engine.LabApp
import com.twinndroid.lab.engine.LabEngine
import com.twinndroid.lab.engine.LabImport
import com.twinndroid.lab.engine.LabSpace
import com.twinndroid.lab.engine.LabSpaces
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import top.niunaijun.blackbox.BlackBoxCore
import top.niunaijun.blackboxa.R

/**
 * State for the home screen. Every engine call runs on Dispatchers.IO inside a try/catch, so an
 * engine failure becomes a plain [message] and never a crash. [busy] is always reset in finally.
 * The chosen space and a pending add request live in a [SavedStateHandle], so process death keeps them.
 */
class LabViewModel(application: Application, private val state: SavedStateHandle) : AndroidViewModel(application) {
    private val app get() = getApplication<Application>()
    private val prefs = app.getSharedPreferences("lab", Context.MODE_PRIVATE)

    var spaces by mutableStateOf<List<LabSpace>>(emptyList()); private set
    var selected by mutableStateOf(state.get<Int>(KEY_SELECTED) ?: 0); private set

    private fun chooseSpace(id: Int) {
        selected = id
        state[KEY_SELECTED] = id
    }

    /** Null while loading. */
    var apps by mutableStateOf<List<LabApp>?>(null); private set
    var busy by mutableStateOf(false); private set

    /** A plain sentence for a dialog, or null. Clear it with [dismissMessage]. */
    var message by mutableStateOf<String?>(null); private set
    var warningExpanded by mutableStateOf(!prefs.getBoolean(KEY_COLLAPSED, false)); private set

    /** A package the Add app sheet should pin and highlight. Set by [requestAdd], cleared by [clearPendingAdd]. */
    var pendingAdd by mutableStateOf(state.get<String>(KEY_PENDING)); private set

    private fun holdPending(pkg: String?) {
        pendingAdd = pkg
        state[KEY_PENDING] = pkg
    }

    fun clearPendingAdd() = holdPending(null)

    /**
     * An app another app (TwinnDroid) asked Lab to add. Opens the Add sheet with it preselected if
     * it is installed, otherwise says so. Nothing is added until the user taps Add.
     */
    fun requestAdd(packageName: String) {
        val installed = try {
            app.packageManager.getPackageInfo(packageName, 0); true
        } catch (e: Exception) {
            false
        }
        if (installed) holdPending(packageName) else fail(app.getString(R.string.lab_err_not_installed))
    }

    private var appsLoad = 0

    /** True while the last spaces or apps read failed, so coming back to Lab should try again. */
    private var needsRetry = false
    private var refreshing = false

    init {
        refresh()
    }

    private fun fail(text: String) { message = text }
    fun dismissMessage() { message = null }

    fun toggleWarning() {
        warningExpanded = !warningExpanded
        prefs.edit().putBoolean(KEY_COLLAPSED, !warningExpanded).apply()
    }

    /** Runs [block] off the main thread, blocking double taps, and turns any failure into a message. */
    private fun guarded(onError: (Exception) -> String = { app.getString(R.string.lab_err_generic, it.message ?: "") }, block: suspend () -> Unit) {
        if (busy) return
        busy = true
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                fail(onError(e))
            } finally {
                busy = false
            }
        }
    }

    /** Reloads spaces, keeps the selection if it still exists, then reloads its apps. */
    fun refresh() {
        if (refreshing) return
        refreshing = true
        viewModelScope.launch {
            try {
                val list = withContext(Dispatchers.IO) { LabEngine.spaces(app) }
                spaces = list
                if (list.isEmpty()) {
                    apps = emptyList()
                    needsRetry = true
                    fail(app.getString(R.string.lab_err_spaces))
                    return@launch
                }
                if (list.none { it.id == selected }) chooseSpace(LabSpaces.fallback(list.map { it.id }, -1))
                loadApps()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                apps = emptyList()
                needsRetry = true
                fail(app.getString(R.string.lab_err_spaces))
            } finally {
                refreshing = false
            }
        }
    }

    /** Called when Lab comes back to the front. Retries only after a failure, so it costs nothing normally. */
    fun retryIfFailed() {
        if (needsRetry && !refreshing && !busy) refresh()
    }

    private suspend fun loadApps() {
        val ticket = ++appsLoad
        val space = selected
        apps = null
        val loaded = try {
            withContext(Dispatchers.IO) { LabEngine.apps(app, space) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
        // A newer load or a different space replaced this one: drop the stale result, error included.
        if (ticket == appsLoad && space == selected) {
            if (loaded == null) {
                needsRetry = true
                fail(app.getString(R.string.lab_err_apps))
            } else {
                needsRetry = false
            }
            apps = loaded ?: emptyList()
        }
    }

    private fun reloadApps() {
        viewModelScope.launch { loadApps() }
    }

    fun select(id: Int) {
        if (id == selected || spaces.none { it.id == id }) return
        chooseSpace(id)
        reloadApps()
    }

    fun newSpace(name: String) = guarded(onError = { app.getString(R.string.lab_err_space, it.message ?: "") }) {
        val clean = AppFilter.cleanName(name)
        val created = withContext(Dispatchers.IO) { LabEngine.createSpace(app, clean) }
        if (created == null) {
            fail(app.getString(R.string.lab_err_space, clean))
            return@guarded
        }
        spaces = withContext(Dispatchers.IO) { LabEngine.spaces(app) }
        chooseSpace(created.id)
        loadApps()
    }

    fun rename(name: String) = guarded {
        withContext(Dispatchers.IO) { LabEngine.renameSpace(app, selected, AppFilter.cleanName(name)) }
        spaces = withContext(Dispatchers.IO) { LabEngine.spaces(app) }
    }

    fun deleteSpace() {
        val id = selected
        if (!LabSpaces.canDelete(id)) return
        guarded {
            val deleted = withContext(Dispatchers.IO) {
                val packages = LabEngine.apps(app, id)?.map { it.packageName }.orEmpty()
                LabEngine.deleteSpace(app, id).also { if (it) LabShortcuts.disable(app, id, packages) }
            }
            if (!deleted) {
                fail(app.getString(R.string.lab_err_delete, spaces.firstOrNull { it.id == id }?.name ?: ""))
                return@guarded
            }
            val list = withContext(Dispatchers.IO) { LabEngine.spaces(app) }
            spaces = list
            if (list.none { it.id == selected } || selected == id) {
                chooseSpace(LabSpaces.fallback(list.map { it.id }.ifEmpty { listOf(0, id) }, id))
            }
            loadApps()
        }
    }

    fun add(packageName: String) {
        val space = selected
        guarded {
            val error = withContext(Dispatchers.IO) { LabEngine.add(packageName, space) }
            if (error != null) fail(app.getString(R.string.lab_err_add, error.ifBlank { packageName }))
            if (space == selected) loadApps()
        }
    }

    /** Adds an app from an .apk, .apks, .xapk or .apkm file the user picked. */
    fun addFile(uri: Uri) {
        val space = selected
        guarded {
            val error = withContext(Dispatchers.IO) { importFile(uri, space) }
            if (error != null) fail(error)
            if (space == selected) loadApps()
        }
    }

    /** Null if it worked, otherwise what to tell the user. Always cleans up after itself. */
    private fun importFile(uri: Uri, space: Int): String? {
        val work = File(app.cacheDir, "import")
        try {
            work.deleteRecursively()
            work.mkdirs()
            val picked = File(work, "picked")
            app.contentResolver.openInputStream(uri)?.use { i -> picked.outputStream().use { i.copyTo(it) } }
                ?: return app.getString(R.string.lab_err_file)
            val abis = if (BlackBoxCore.is64Bit()) Build.SUPPORTED_64_BIT_ABIS else Build.SUPPORTED_32_BIT_ABIS
            val base = LabImport.unpack(picked, File(work, "app"), abis.toList())
            picked.delete()
            val error = LabEngine.addFile(base, space) ?: return null
            return if (error.isBlank()) app.getString(R.string.lab_err_file) else app.getString(R.string.lab_err_add, error)
        } catch (e: LabImport.ImportException) {
            return app.getString(if (e.problem == LabImport.Problem.WRONG_CPU) R.string.lab_err_file_cpu else R.string.lab_err_file)
        } finally {
            work.deleteRecursively()
        }
    }

    fun open(a: LabApp) {
        val space = selected
        guarded {
            val ok = withContext(Dispatchers.IO) { LabEngine.open(a.packageName, space) }
            if (!ok) fail(app.getString(R.string.lab_err_open, a.label))
        }
    }

    fun clear(a: LabApp) {
        val space = selected
        guarded { withContext(Dispatchers.IO) { LabEngine.clear(a.packageName, space) } }
    }

    fun stop(a: LabApp) {
        val space = selected
        guarded { withContext(Dispatchers.IO) { LabEngine.stop(a.packageName, space) } }
    }

    fun remove(a: LabApp) {
        val space = selected
        guarded {
            val removed = withContext(Dispatchers.IO) {
                LabEngine.remove(a.packageName, space).also { if (it) LabShortcuts.disable(app, space, listOf(a.packageName)) }
            }
            if (!removed) fail(app.getString(R.string.lab_err_remove, a.label))
            if (space == selected) loadApps()
        }
    }

    /** Pins a home-screen shortcut for [a] in the current space. A plain message if the launcher can't. */
    fun onAddShortcut(a: LabApp) {
        val space = selected
        val name = spaces.firstOrNull { it.id == space }?.name
        try {
            if (!LabShortcuts.pin(app, a, space, name)) fail(app.getString(R.string.lab_shortcut_unsupported))
        } catch (e: Exception) {
            fail(app.getString(R.string.lab_shortcut_unsupported))
        }
    }

    companion object {
        private const val KEY_COLLAPSED = "warning_collapsed"
        private const val KEY_SELECTED = "selected_space"
        private const val KEY_PENDING = "pending_add"
    }
}
