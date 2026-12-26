package com.twinndroid.lab

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import androidx.compose.ui.graphics.Color
import top.niunaijun.blackboxa.R

/** A home-screen icon for Lab, backed by an <activity-alias> with the name [alias]. */
class LabIcon(val alias: String, val name: String, val foreground: Int, val bgStart: Color, val bgEnd: Color)

object LabIcons {
    /** The first is the one that's on in the manifest. It keeps the launcher screen's old name, so icons already on a home screen stay put. */
    val all = listOf(
        LabIcon("com.twinndroid.lab.ui.LabActivity", "TwinnDroid Lab", R.drawable.ic_launcher_foreground, Color(0xFF1E1450), Color(0xFF7C4DFF)),
        LabIcon("com.twinndroid.lab.LauncherCandyCane", "Candy cane", R.drawable.ic_launcher_candycane_foreground, Color(0xFF0B4A2D), Color(0xFF1C8A52)),
        LabIcon("com.twinndroid.lab.LauncherXmasLights", "Xmas lights", R.drawable.ic_launcher_xmaslights_foreground, Color(0xFF0A1230), Color(0xFF24367A)),
    )

    fun byAlias(alias: String?): LabIcon = all.firstOrNull { it.alias == alias } ?: all.first()

    /**
     * Switches to the chosen icon. Android closes a task whose entry gets switched off, so this runs once
     * Lab is in the background. The chosen one goes on first, so there's never a moment with none.
     */
    fun apply(context: Context, alias: String) {
        val icon = byAlias(alias)
        val pm = context.packageManager
        fun name(i: LabIcon) = ComponentName(context.packageName, i.alias)
        fun on(i: LabIcon) = when (pm.getComponentEnabledSetting(name(i))) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
            PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> i === all.first()
            else -> false
        }
        try {
            if (!on(icon)) pm.setComponentEnabledSetting(name(icon), PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
            for (other in all) {
                if (other !== icon && on(other)) {
                    pm.setComponentEnabledSetting(name(other), PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
                }
            }
        } catch (e: Exception) {
            Log.w("LabIcons", "Couldn't switch the icon: ${e.message}")
        }
    }
}
