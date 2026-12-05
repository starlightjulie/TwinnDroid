package com.twinndroid.lab

/**
 * The "Open in Lab" request TwinnDroid can send: an action plus one package name. Lab accepts
 * nothing else from it and always asks the user before adding anything.
 */
object OpenInLab {
    const val ACTION_ADD = "com.twinndroid.lab.action.ADD_APP"
    const val EXTRA_PACKAGE = "com.twinndroid.lab.extra.PACKAGE"

    /** The package to offer, or null if this isn't a well-formed request (or names Lab itself). */
    fun requested(action: String?, pkg: String?, ownPackage: String): String? =
        if (action == ACTION_ADD && LabPackages.isValid(pkg) && pkg != ownPackage) pkg else null
}
