package com.twinndroid.data

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.twinndroid.install.ShellArgs

/** What the Get Lab button does right now. */
enum class LabGet { OPEN, INSTALL_IN_APP, OPEN_RELEASE_PAGE }

/**
 * The one-way link to TwinnDroid Lab, a separate companion app that runs apps which refuse to be cloned.
 *
 * TwinnDroid only sends Lab an outgoing intent carrying a package name. It never binds to Lab,
 * never reads anything back from it and never hands it a permission grant.
 */
object LabLink {
    const val PACKAGE = "com.twinndroid.lab"
    const val ACTION_ADD = "com.twinndroid.lab.action.ADD_APP"
    const val EXTRA_PACKAGE = "com.twinndroid.lab.extra.PACKAGE"

    /** Everything the add intent carries. Pure, so tests can check it without Android. */
    data class AddSpec(
        val targetPackage: String,
        val action: String,
        val extraKey: String,
        val extraValue: String,
        val flags: Int,
    )

    /** The add intent's contents. No flags: it must never carry a URI or file grant. */
    fun addSpec(packageName: String): AddSpec =
        AddSpec(PACKAGE, ACTION_ADD, EXTRA_PACKAGE, packageName, flags = 0)

    /** The package if it's a well-formed name we may send, otherwise null. */
    fun checked(packageName: String?): String? = packageName?.takeIf { ShellArgs.isPackage(it) }

    fun installed(context: Context): Boolean =
        runCatching { context.packageManager.getPackageInfo(PACKAGE, 0) }.isSuccess

    /** Pure rule: open Lab if it's there, install it here only with the switch on and an official build, else the release page. */
    fun getAction(installed: Boolean, inAppOn: Boolean, official: Boolean): LabGet = when {
        installed -> LabGet.OPEN
        inAppOn && official -> LabGet.INSTALL_IN_APP
        else -> LabGet.OPEN_RELEASE_PAGE
    }

    fun getAction(context: Context): LabGet =
        getAction(installed(context), Settings(context).installUpdatesInApp, OfficialBuild.isOfficial(context))

    /** Intent that asks Lab to add [packageName]. Aimed at Lab's package only. */
    fun addIntent(packageName: String): Intent {
        val spec = addSpec(packageName)
        return Intent(spec.action).setPackage(spec.targetPackage).putExtra(spec.extraKey, spec.extraValue).setFlags(spec.flags)
    }

    /**
     * Opens Lab, asking it to add [packageName] when that's a valid package. With no (or an invalid)
     * package it just opens Lab. If Lab isn't installed this opens the release page instead.
     */
    fun open(context: Context, packageName: String?) {
        if (!installed(context)) {
            launch(context, Intent(Intent.ACTION_VIEW, Uri.parse(UpdateChecker.RELEASES_URL)))
            return
        }
        val valid = checked(packageName)
        if (valid != null && launch(context, addIntent(valid))) return
        // No package, or Lab is too old to handle the action: open it normally.
        val launcher = context.packageManager.getLaunchIntentForPackage(PACKAGE)
        if (launcher != null) launch(context, launcher)
        else launch(context, Intent(Intent.ACTION_VIEW, Uri.parse(UpdateChecker.RELEASES_URL)))
    }

    private fun launch(context: Context, intent: Intent): Boolean {
        if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { context.startActivity(intent) }.isSuccess
    }
}
