package com.twinndroid.lab.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.twinndroid.lab.engine.EngineRetry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.niunaijun.blackbox.BlackBoxCore
import top.niunaijun.blackboxa.R

/**
 * State for the Google services card. Every engine call runs on Dispatchers.IO inside a try/catch,
 * so a failure becomes a plain [message] and never a crash. [working] is always reset in finally.
 */
class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val app get() = getApplication<Application>()

    /** Whether the engine can install Google services at all. */
    var gmsSupported by mutableStateOf(false); private set

    /** Null while unknown. */
    var gmsInstalled by mutableStateOf<Boolean?>(null); private set
    var working by mutableStateOf(false); private set
    var message by mutableStateOf<String?>(null); private set

    /** The space the screen is showing right now (null for none). Reloaded when a running job ends. */
    private var wantedId: Int? = null

    fun dismissMessage() { message = null }

    /**
     * Reads support, and install state for [userId] when there is a space. Cheap to call again.
     * While a job runs only [wantedId] is recorded; the job reloads it when it finishes.
     */
    fun load(userId: Int?) {
        wantedId = userId
        if (working) return
        viewModelScope.launch {
            try {
                val (supported, installed) = withContext(Dispatchers.IO) {
                    val core = BlackBoxCore.get()
                    val s = core.isSupportGms()
                    s to (if (s && userId != null) core.isInstallGms(userId) else null)
                }
                if (wantedId == userId) {
                    gmsSupported = supported
                    gmsInstalled = installed
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                gmsSupported = false
                gmsInstalled = null
            }
        }
    }

    fun install(userId: Int) = run(userId) {
        val result = withContext(Dispatchers.IO) { EngineRetry.once { BlackBoxCore.get().installGms(userId) } }
        message = if (result == null) {
            // Same as adding an app: with no reason from the engine, name what failed.
            app.getString(R.string.lab_set_gms_fail_install, "com.google.android.gms")
        } else if (result.success) {
            app.getString(R.string.lab_set_gms_done_install)
        } else {
            app.getString(R.string.lab_set_gms_fail_install, result.msg ?: "")
        }
    }

    fun uninstall(userId: Int) = run(userId) {
        val ok = withContext(Dispatchers.IO) {
            val core = BlackBoxCore.get()
            EngineRetry.once(accept = { it }) { !core.isInstallGms(userId) || core.uninstallGms(userId) } == true
        }
        message = app.getString(if (ok) R.string.lab_set_gms_done_remove else R.string.lab_set_gms_fail_remove)
    }

    private fun run(userId: Int, block: suspend () -> Unit) {
        if (working) return
        working = true
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                message = app.getString(R.string.lab_err_generic, e.message ?: "")
            } finally {
                working = false
                load(wantedId)
            }
        }
    }
}
