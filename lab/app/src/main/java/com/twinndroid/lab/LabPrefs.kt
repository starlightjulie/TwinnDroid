package com.twinndroid.lab

import android.content.Context
import com.twinndroid.lab.ui.theme.LabBackdrop
import com.twinndroid.lab.ui.theme.LabPresets
import com.twinndroid.lab.ui.theme.ThemeMode

/** Lab's own look settings. Unknown stored values fall back to the defaults. */
class LabPrefs(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences("lab_prefs", Context.MODE_PRIVATE)

    var presetId: String
        get() = parsePreset(sp.getString(KEY_PRESET, null))
        set(value) = sp.edit().putString(KEY_PRESET, value).apply()

    var themeMode: ThemeMode
        get() = parseMode(sp.getString(KEY_MODE, null))
        set(value) = sp.edit().putString(KEY_MODE, value.name).apply()

    /** Use the wallpaper colours (Material You) instead of a preset. Only does anything on Android 12+. */
    var dynamicColor: Boolean
        get() = sp.getBoolean(KEY_DYNAMIC, false)
        set(value) = sp.edit().putBoolean(KEY_DYNAMIC, value).apply()

    /** The moving background. Off unless picked, or brought along by a holiday preset. */
    var backdrop: LabBackdrop
        get() = parseBackdrop(sp.getString(KEY_BACKDROP, null))
        set(value) = sp.edit().putString(KEY_BACKDROP, value.name).apply()

    /** The chosen home-screen icon, as its alias (see [LabIcons]). */
    var icon: String
        get() = LabIcons.byAlias(sp.getString(KEY_ICON, null)).alias
        set(value) = sp.edit().putString(KEY_ICON, value).apply()

    /** Whether Lab may ask GitHub for a newer Lab release once per start. On by default. */
    var checkUpdates: Boolean
        get() = sp.getBoolean(KEY_UPDATES, true)
        set(value) = sp.edit().putBoolean(KEY_UPDATES, value).apply()

    companion object {
        private const val KEY_UPDATES = "check_updates"
        private const val KEY_PRESET = "preset"
        private const val KEY_MODE = "mode"
        private const val KEY_DYNAMIC = "dynamic"
        private const val KEY_BACKDROP = "backdrop"
        private const val KEY_ICON = "icon"

        fun parsePreset(stored: String?): String = LabPresets.all.firstOrNull { it.id == stored }?.id ?: "default"

        fun parseBackdrop(stored: String?): LabBackdrop = LabBackdrop.values().firstOrNull { it.name == stored } ?: LabBackdrop.NONE

        fun parseMode(stored: String?): ThemeMode = ThemeMode.values().firstOrNull { it.name == stored } ?: ThemeMode.SYSTEM
    }
}
