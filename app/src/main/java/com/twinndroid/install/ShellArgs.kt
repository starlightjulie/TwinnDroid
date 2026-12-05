package com.twinndroid.install

/**
 * Checks for anything the shell service is about to pass to a command. The service runs with shell
 * rights, so every value that comes in over the binder has to pass one of these first.
 */
object ShellArgs {
    const val SELF = "com.twinndroid"

    private const val IDENT = "[A-Za-z_$][A-Za-z0-9_$]*"
    private val PACKAGE = Regex("^[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+$")
    private val CLASS_NAME = Regex("^\\.?$IDENT(\\.$IDENT)*$")

    /** A well-formed package name, whatever it is. */
    fun isPackageName(s: String): Boolean = PACKAGE.matches(s)

    /** A well-formed package name that isn't TwinnDroid itself. Its clones are fine. */
    fun isPackage(s: String): Boolean = isPackageName(s) && s != SELF

    /** `package/.Class` or `package/full.Class`, nothing else. */
    fun isComponent(s: String): Boolean {
        val parts = s.split('/')
        return parts.size == 2 && isPackage(parts[0]) && CLASS_NAME.matches(parts[1])
    }

    /** Seconds a quick command may run (dumpsys, pidof, am start, logcat, stop-user) before it is killed. */
    const val QUICK_SECONDS = 15L

    /** Seconds a command that writes packages or users may run. Big clone installs are slow on weak phones. */
    const val SLOW_SECONDS = 600L

    /** What the service returns when it had to kill a command. Starts with `Failure:`, so no caller reads it as success. */
    const val TIMED_OUT = "Failure: timed out"

    /** The reply for a finished command: its output, or [TIMED_OUT] when it was killed (partial output is dropped). */
    fun result(output: String, timedOut: Boolean): String = if (timedOut) TIMED_OUT else output

    /** How long a test launch may wait: 3 to 10 seconds. */
    fun clampSeconds(n: Int): Int = n.coerceIn(3, 10)
}
