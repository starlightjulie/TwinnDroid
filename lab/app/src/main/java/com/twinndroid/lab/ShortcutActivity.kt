package com.twinndroid.lab

import android.app.Activity
import android.os.Bundle
import android.widget.Toast
import com.twinndroid.lab.engine.LabEngine
import top.niunaijun.blackboxa.R

/**
 * Opens a clone from a pinned shortcut. Shows nothing and finishes at once. An intent with a missing
 * or wrong key does nothing at all. Like the old shortcut screen it launches on the main thread.
 */
class ShortcutActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            val pkg = intent?.getStringExtra(LabShortcuts.EXTRA_PACKAGE)
            val space = intent?.getIntExtra(LabShortcuts.EXTRA_SPACE, -1) ?: -1
            val key = intent?.getStringExtra(LabShortcuts.EXTRA_KEY)
            if (LabShortcuts.accepts(LabShortcuts.key(this), key, pkg, space) && pkg != null) {
                if (!LabEngine.open(pkg, space)) {
                    Toast.makeText(this, R.string.lab_shortcut_gone, Toast.LENGTH_SHORT).show()
                }
            }
        } catch (e: Exception) {
            // Finish quietly, whatever went wrong.
        }
        finish()
    }
}
