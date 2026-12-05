package com.twinndroid.lab

/**
 * Checks a package name that arrived from outside (a shortcut, a link) before Lab does anything with it.
 * Same rule as TwinnDroid's `ShellArgs.isPackageName`: dotted segments, each starting with a letter.
 */
object LabPackages {
    private const val MAX_LENGTH = 255
    private val PACKAGE = Regex("^[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+$")

    /** A well-formed package name of at most 255 characters. Null, empty and single-segment names are not. */
    fun isValid(name: String?): Boolean = name != null && name.length <= MAX_LENGTH && PACKAGE.matches(name)
}
