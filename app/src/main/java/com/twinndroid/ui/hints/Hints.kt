package com.twinndroid.ui.hints

import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Build
import androidx.annotation.StringRes
import androidx.core.content.edit
import com.twinndroid.data.CloneRepository

/** One first-time hint: the id of the target it points at, and its three strings. */
data class Hint(
    val id: String,
    @param:StringRes val title: Int,
    @param:StringRes val body: Int,
    @param:StringRes val more: Int,
)

/** Who gets hints. Pure, so it can be unit tested. */
object HintRules {
    /** Only a fresh install with no clones and no restored backup. Updates from 2.x get no hints. */
    fun eligible(firstInstall: Long, lastUpdate: Long, hasClones: Boolean, restored: Boolean): Boolean =
        firstInstall == lastUpdate && !hasClones && !restored
}

/** Which hint of a screen comes next. Pure, so it can be unit tested. */
object HintSequence {
    /**
     * The first hint not yet seen whose target is laid out. A hint whose target isn't there
     * (for example no clones yet) is skipped for now, not marked seen, so it can show later.
     */
    fun next(screen: List<Hint>, seen: Set<String>, laidOut: Set<String>): Hint? =
        screen.firstOrNull { it.id !in seen && it.id in laidOut }
}

/** Stored hints state: whether hints are on, and which ones were already seen. */
class HintPrefs(context: Context) {
    internal val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    /** True once [decideOnce] (or a backup restore) has settled whether hints are on. */
    var decided: Boolean
        get() = prefs.getBoolean(KEY_DECIDED, false)
        set(value) = prefs.edit { putBoolean(KEY_DECIDED, value) }

    var enabled: Boolean
        get() = prefs.getBoolean(KEY_ENABLED, false)
        set(value) = prefs.edit { putBoolean(KEY_ENABLED, value) }

    /** Ids of hints already done. A copy, safe to keep. */
    val seen: Set<String>
        get() = prefs.getStringSet(KEY_SEEN, null)?.toSet().orEmpty()

    fun markSeen(id: String) {
        val now = seen
        if (id !in now) prefs.edit { putStringSet(KEY_SEEN, now + id) }
    }

    /** Turns all remaining hints off. */
    fun skipAll() {
        enabled = false
    }

    /** Forgets which hints were seen. "Show hints again" calls this and then sets [enabled]. */
    fun reset() {
        prefs.edit { remove(KEY_SEEN) }
    }

    /**
     * On the first launch only, decides whether this install gets hints. Anything that goes
     * wrong counts as "no hints", so this never crashes the app.
     */
    fun decideOnce(context: Context) {
        if (decided) return
        val on = runCatching {
            val pm = context.packageManager
            val info = if (Build.VERSION.SDK_INT >= 33) {
                pm.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(context.packageName, 0)
            }
            HintRules.eligible(
                firstInstall = info.firstInstallTime,
                lastUpdate = info.lastUpdateTime,
                hasClones = CloneRepository.get(context).clones.value.isNotEmpty(),
                // A restore settles the decision itself (see BackupManager.restore), so reaching
                // here means nothing was restored since this install.
                restored = false,
            )
        }.getOrDefault(false)
        prefs.edit {
            putBoolean(KEY_ENABLED, on)
            putBoolean(KEY_DECIDED, true)
        }
    }

    companion object {
        const val NAME = "hints"
        internal const val KEY_DECIDED = "decided"
        internal const val KEY_ENABLED = "enabled"
        internal const val KEY_SEEN = "seen"
    }
}
