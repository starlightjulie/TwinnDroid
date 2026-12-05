package com.twinndroid.ui

import android.app.Application
import android.content.pm.PackageManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.twinndroid.R
import com.twinndroid.install.ShizukuInstaller
import com.twinndroid.sandbox.SandboxShortcuts
import com.twinndroid.spaces.Space
import com.twinndroid.spaces.SpaceApp
import com.twinndroid.spaces.SpaceException
import com.twinndroid.spaces.SpacePlan
import com.twinndroid.spaces.Spaces
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku

private const val NL = "\n"

class SpaceEntry(val app: SpaceApp, val icon: ImageBitmap?)

/** The Spaces next to the sandbox on the Sandbox tab. [selected] is null while the sandbox itself is shown. */
class SpacesViewModel(app: Application) : AndroidViewModel(app) {
    private val ctx get() = getApplication<Application>()

    var spaces by mutableStateOf(Spaces.all(app))
        private set
    var selected by mutableStateOf<Int?>(null)
        private set
    var apps by mutableStateOf<List<SpaceEntry>?>(null)
        private set
    var busy by mutableStateOf(false)
        private set
    /** Ids of the users running now. Null when that isn't known (no Shizuku), which isn't the same as paused. */
    var running by mutableStateOf<Set<Int>?>(null)
        private set
    /** How many spaces the phone allows: 0 none, -1 no limit, null if not read yet. */
    var limit by mutableStateOf<Int?>(null)
        private set
    var message by mutableStateOf<String?>(null)

    val current: Space? get() = spaces.firstOrNull { it.userId == selected }

    /** What to do once Shizuku says yes, so you don't have to tap the same thing twice. */
    private var afterPermission: (() -> Unit)? = null
    private val permissionListener = Shizuku.OnRequestPermissionResultListener { code, result ->
        if (code != ShizukuInstaller.PERMISSION_REQUEST_CODE) return@OnRequestPermissionResultListener
        val next = afterPermission
        afterPermission = null
        if (result == PackageManager.PERMISSION_GRANTED && next != null) viewModelScope.launch(Dispatchers.Main) { next() }
    }

    init {
        runCatching { Shizuku.addRequestPermissionResultListener(permissionListener) }
    }

    override fun onCleared() {
        runCatching { Shizuku.removeRequestPermissionResultListener(permissionListener) }
    }

    /** Only true when the phone said the space isn't running. */
    fun isPaused(space: Space): Boolean = running?.let { space.userId !in it } == true

    /** A new space can be made unless the phone's limit is known to be reached. */
    val canCreate: Boolean get() = limit.let { it == null || it == -1 || spaces.size < it }

    /** Counts reads of [running], so a slow older one can't overwrite a newer answer. */
    private var runningRead = 0

    /** The one place [running] is written. Null without Shizuku, which [Spaces.running] reports itself. */
    private suspend fun loadRunning() {
        val mine = ++runningRead
        val value = runCatching { Spaces.running(ctx) }.getOrNull()
        if (mine == runningRead) running = value
    }

    fun refreshRunning() {
        viewModelScope.launch { loadRunning() }
    }

    /** Reads the phone's space limit when Shizuku is there to ask. */
    fun loadLimit() {
        if (!Spaces.shizukuReady()) return
        viewModelScope.launch { limit = runCatching { Spaces.limit(ctx) }.getOrNull() }
    }

    fun nextNumber(): Int = runCatching { Spaces.nextNumber(ctx) }.getOrDefault(1)

    fun refresh() {
        if (Spaces.shizukuReady()) {
            viewModelScope.launch {
                if (runCatching { Spaces.adopt(ctx) }.getOrDefault(0) > 0) spaces = Spaces.all(ctx)
            }
        }
        spaces = Spaces.all(ctx)
        if (selected != null && current == null) selected = null
        if (selected != null) loadApps()
        refreshRunning()
    }

    fun select(userId: Int?) {
        selected = userId
        apps = null
        if (userId != null) { loadApps(); refreshRunning() }
    }

    private fun loadApps() {
        val space = current ?: return
        viewModelScope.launch {
            apps = withContext(Dispatchers.IO) {
                Spaces.apps(ctx, space).map { a ->
                    SpaceEntry(a, runCatching { a.info.getBadgedIcon(0).toBitmap(144, 144).asImageBitmap() }.getOrNull())
                }
            }
        }
    }

    /** Changes need Shizuku. Asks for its permission if it's running, then carries on with [retry]; otherwise says why it's needed. */
    private fun shizuku(retry: () -> Unit): Boolean {
        if (Spaces.shizukuReady()) return true
        if (ShizukuInstaller.isRunning()) {
            afterPermission = retry
            ShizukuInstaller.requestPermission()
        } else {
            message = ctx.getString(R.string.spaces_need_shizuku)
        }
        return false
    }

    fun create(name: String) {
        if (!shizuku { create(name) }) return
        work {
            if (Spaces.limit(ctx) == 0) throw SpaceException(ctx.getString(R.string.spaces_unsupported))
            val space = try {
                Spaces.create(ctx, name)
            } catch (e: SpaceException) {
                // Android refuses once the phone's own limit is reached, and doesn't say why.
                throw if (e.message.orEmpty().contains("couldn't create", ignoreCase = true)) SpaceException(ctx.getString(R.string.spaces_full)) else e
            }
            spaces = Spaces.all(ctx)
            select(space.userId)
        }
    }

    fun rename(name: String) {
        val space = current ?: return
        if (name.isBlank()) return
        Spaces.rename(ctx, space.userId, name)
        spaces = Spaces.all(ctx)
    }

    fun delete() {
        val space = current ?: return
        if (!shizuku { delete() }) return
        work {
            Spaces.delete(ctx, space)
            spaces = Spaces.all(ctx)
            select(null)
        }
    }

    fun add(packageName: String) {
        val space = current ?: return
        if (!shizuku { add(packageName) }) return
        work {
            Spaces.add(ctx, space, packageName)
            spaces = Spaces.all(ctx)
            loadApps()
        }
    }

    fun remove(entry: SpaceEntry) {
        val space = current ?: return
        if (!shizuku { remove(entry) }) return
        work {
            Spaces.remove(ctx, space, entry.app.packageName)
            spaces = Spaces.all(ctx)
            loadApps()
        }
    }

    /** Takes the built-in apps a phone copied into the space back out, and says how many went. */
    fun trim() {
        val space = current ?: return
        if (busy) return
        if (!shizuku { trim() }) return
        work {
            val removed = Spaces.trim(ctx, space)
            message = if (removed == 0) ctx.getString(R.string.spaces_trim_none) else ctx.getString(R.string.spaces_trimmed, removed)
        }
    }

    fun pause() {
        val space = current ?: return
        if (busy) return
        if (!shizuku { pause() }) return
        // Read again whatever happens, so a failed pause doesn't leave a stale badge.
        work { try { Spaces.pause(ctx, space) } finally { loadRunning(); loadApps() } }
    }

    fun resume() {
        val space = current ?: return
        if (busy) return
        if (!shizuku { resume() }) return
        work { try { Spaces.resume(ctx, space) } finally { loadRunning(); loadApps() } }
    }

    /** A paused space is started first, so the app doesn't just fail to open. */
    fun open(entry: SpaceEntry) {
        val space = current ?: return
        if (isPaused(space)) {
            if (busy) return
            if (!shizuku { open(entry) }) return
            work {
                try { Spaces.resume(ctx, space) } finally { loadRunning() }
                // Resuming doesn't wait for the space to be up, so the first launch can be too early.
                if (launch(space.userId, entry) != null) {
                    delay(500)
                    launch(space.userId, entry)?.let { message = ctx.getString(R.string.spaces_failed, it.message.orEmpty()) }
                }
            }
        } else {
            launch(space.userId, entry)?.let { message = ctx.getString(R.string.spaces_failed, it.message.orEmpty()) }
        }
    }

    /** Null if it started, otherwise why not. */
    private fun launch(userId: Int, entry: SpaceEntry): Throwable? =
        runCatching { Spaces.launch(ctx, userId, entry.app.activity) }.exceptionOrNull()

    /** Copies the original [packageName] into the space [userId], or into a new one when [userId] is null. */
    fun installOriginal(packageName: String, userId: Int?) {
        if (busy) return
        if (!shizuku { installOriginal(packageName, userId) }) return
        work {
            val space = if (userId == null) {
                if (Spaces.limit(ctx) == 0) throw SpaceException(ctx.getString(R.string.spaces_unsupported))
                Spaces.create(ctx, ctx.getString(R.string.spaces_default_name, Spaces.nextNumber(ctx)))
            } else {
                Spaces.find(ctx, userId) ?: throw SpaceException(ctx.getString(R.string.spaces_failed, ""))
            }
            Spaces.add(ctx, space, packageName)
            spaces = Spaces.all(ctx)
            message = ctx.getString(R.string.spaces_installed, space.name)
        }
    }

    /** Recreates spaces from a backup, then says what it couldn't bring back. [done] runs once they're made. */
    fun recreate(plans: List<SpacePlan>, done: () -> Unit) {
        if (busy) return
        if (!shizuku { recreate(plans, done) }) return
        work {
            if (Spaces.limit(ctx) == 0) throw SpaceException(ctx.getString(R.string.spaces_unsupported))
            val result = Spaces.recreate(ctx, plans)
            spaces = Spaces.all(ctx)
            done()
            message = buildString {
                append(ctx.resources.getQuantityString(R.plurals.spaces_restored, result.spaces, result.spaces))
                if (result.notMade > 0) append(NL).append(result.failure?.let { ctx.getString(R.string.spaces_failed, it) } ?: ctx.getString(R.string.spaces_full))
                if (result.skipped.isNotEmpty()) append(NL).append(ctx.getString(R.string.spaces_restore_skipped, result.skipped.joinToString(", ")))
            }
        }
    }

    fun addShortcut(entry: SpaceEntry) {
        val space = current ?: return
        if (!SandboxShortcuts.pinSpaceLaunch(ctx, space, entry.app)) message = ctx.getString(R.string.shortcut_unsupported)
    }

    private fun work(block: suspend () -> Unit) {
        viewModelScope.launch {
            busy = true
            try {
                block()
            } catch (e: Exception) {
                message = if (e is SpaceException) e.message else ctx.getString(R.string.spaces_failed, e.message.orEmpty())
            } finally {
                busy = false
            }
        }
    }
}
