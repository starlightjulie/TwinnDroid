package com.twinndroid.lab.engine

import android.app.Service
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Binder
import android.os.IBinder
import android.util.Log

/**
 * Runs in the engine's process and does nothing. Lab's screen and every app running in Lab bind to it,
 * so Android gives the engine the priority of whichever of them matters most. Without that, the engine
 * looks idle while Lab is in use, Android freezes it, and the next call into it gets it killed
 * ("Sync transaction while frozen"), which loses whatever Lab was doing.
 */
class EngineKeepAlive : Service() {
    private val binder = Binder()

    override fun onBind(intent: Intent?): IBinder = binder

    companion object {
        private const val TAG = "EngineKeepAlive"

        @Volatile private var held = false

        private val connection = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName?, service: IBinder?) {}
            // Android restarts the service and reconnects by itself, since the binding stays.
            override fun onServiceDisconnected(name: ComponentName?) {}
        }

        /** Binds once for the life of this process. Never call it from the engine's own process. */
        @Synchronized
        fun hold(context: Context) {
            if (held) return
            try {
                held = context.bindService(Intent(context, EngineKeepAlive::class.java), connection, Context.BIND_AUTO_CREATE)
            } catch (e: Exception) {
                Log.w(TAG, "couldn't bind: ${e.message}")
            }
        }
    }
}
