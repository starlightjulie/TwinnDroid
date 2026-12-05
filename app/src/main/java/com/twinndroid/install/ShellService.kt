package com.twinndroid.install

import android.content.Context
import android.os.ParcelFileDescriptor
import androidx.annotation.Keep
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.system.exitProcess

/**
 * Shizuku user service. Runs as the shell user, so it can drive `pm install-*` directly — this is
 * what makes installs silent. APK contents are streamed in over file descriptors.
 */
@Keep
class ShellService() : IShellService.Stub() {

    @Keep
    @Suppress("UNUSED_PARAMETER")
    constructor(context: Context) : this()

    override fun destroy() = exitProcess(0)

    override fun installApks(apks: List<ParcelFileDescriptor>, sizes: LongArray): String {
        val create = run(ShellArgs.SLOW_SECONDS, "pm", "install-create", "--user", "current", "-r", "-S", sizes.sum().toString())
        val session = Regex("\\[(\\d+)]").find(create)?.groupValues?.get(1)
            ?: return if (create.startsWith("Failure:")) create else "Failure: $create"
        try {
            apks.forEachIndexed { i, fd ->
                val proc = ProcessBuilder("pm", "install-write", "-S", sizes[i].toString(), session, "$i.apk", "-")
                    .redirectErrorStream(true)
                    .start()
                ParcelFileDescriptor.AutoCloseInputStream(fd).use { input ->
                    proc.outputStream.use { input.copyTo(it) }
                }
                val out = proc.inputStream.bufferedReader().readText()
                proc.waitFor()
                if (!out.contains("Success")) {
                    run("pm", "install-abandon", session)
                    return if (out.startsWith("Failure:")) out else "Failure: $out"
                }
            }
            return run(ShellArgs.SLOW_SECONDS, "pm", "install-commit", session)
        } catch (t: Throwable) {
            run("pm", "install-abandon", session)
            return "Failure: ${t.message}"
        }
    }

    override fun allowAppOp(packageName: String, op: String): String {
        // Only the special-access ops TwinnDroid offers, and only a well-formed package name, so this
        // can't be used to run anything else as the shell user.
        val byUid = ALLOWED_OPS[op] ?: return "Failure: op not allowed"
        if (!ShellArgs.isPackageName(packageName)) return "Failure: bad package name"
        val args = buildList {
            add("appops"); add("set")
            if (byUid) add("--uid")
            add(packageName); add(op); add("allow")
        }
        val out = run(*args.toTypedArray())
        return if (out.isEmpty()) "Success" else if (out.startsWith("Failure:")) out else "Failure: $out"
    }

    // Spaces: clone profiles TwinnDroid creates. Every call that touches one first checks that the user
    // really is a clone profile named by TwinnDroid, so none of this can reach the personal profile,
    // the sandbox, Secure Folder or anyone else's profiles.

    override fun cloneLimit(): Int = UserDump.cloneLimit(run("dumpsys", "user"))

    override fun createSpace(parentUserId: Int, number: Int): String {
        if (parentUserId < 0 || number !in 1..99) return "Failure: bad arguments"
        val out = run(ShellArgs.SLOW_SECONDS, "pm", "create-user", "--profileOf", parentUserId.toString(), "--user-type", UserDump.CLONE_TYPE, "${UserDump.SPACE_PREFIX} $number")
        val id = Regex("created user id (\\d+)").find(out)?.groupValues?.get(1) ?: return if (out.startsWith("Failure:")) out else "Failure: $out"
        run("am", "start-user", id)
        return "Success:$id"
    }

    override fun removeSpace(userId: Int): String {
        if (!isOurSpace(userId)) return "Failure: not a TwinnDroid space"
        return run(ShellArgs.SLOW_SECONDS, "pm", "remove-user", userId.toString())
    }

    override fun installExisting(packageName: String, userId: Int): String {
        if (!ShellArgs.isPackage(packageName)) return "Failure: bad package name"
        if (!isOurSpace(userId)) return "Failure: not a TwinnDroid space"
        return run(ShellArgs.SLOW_SECONDS, "pm", "install-existing", "--user", userId.toString(), packageName)
    }

    override fun uninstallFromSpace(packageName: String, userId: Int): String {
        if (!ShellArgs.isPackageName(packageName)) return "Failure: bad package name"
        if (!isOurSpace(userId)) return "Failure: not a TwinnDroid space"
        return run(ShellArgs.SLOW_SECONDS, "pm", "uninstall", "--user", userId.toString(), packageName)
    }

    override fun trimSpace(userId: Int, keep: List<String>): String {
        if (!isOurSpace(userId)) return "Failure: not a TwinnDroid space"
        if (keep.any { !ShellArgs.isPackageName(it) }) return "Failure: bad package name"
        val user = userId.toString()
        val intent = arrayOf("-a", "android.intent.action.MAIN", "-c", "android.intent.category.LAUNCHER")
        // Direct-boot aware and unaware both, so a space that's still locked lists everything it has
        var launcher = run("cmd", "package", "query-activities", "--components", "--query-flags", "786432", "--user", user, *intent)
        if (!launcher.contains('/')) launcher = run("cmd", "package", "query-activities", "--components", "--user", user, *intent)
        val system = run("pm", "list", "packages", "-s", "--user", user)
        if (system.startsWith("Failure")) return system
        val removed = SpaceTrim.extras(launcher, system, keep.toSet()).count { pkg ->
            run(ShellArgs.SLOW_SECONDS, "pm", "uninstall", "--user", user, pkg).contains("Success")
        }
        return "Success:$removed"
    }

    override fun startSpace(userId: Int): String {
        if (!isOurSpace(userId)) return "Failure: not a TwinnDroid space"
        return run("am", "start-user", userId.toString())
    }

    override fun listSpaces(): String {
        val dump = run("dumpsys", "user")
        val users = run("pm", "list", "users")
        return UserDump.spaceNumbers(users).filterKeys { UserDump.isClone(dump, it) }.entries.joinToString("\n") { (id, number) ->
            val apps = run("pm", "list", "packages", "--user", id.toString(), "-3").lines()
                .map { it.removePrefix("package:").trim() }.filter { ShellArgs.isPackageName(it) }
            "$id|$number|${apps.joinToString(",")}"
        }
    }

    override fun stopSpace(userId: Int): String {
        if (!isOurSpace(userId)) return "Failure: not a TwinnDroid space"
        // No -w: its wait has no timeout. Prints nothing when it works.
        val out = run("am", "stop-user", "-f", userId.toString())
        return if (out.isEmpty()) "Success" else if (out.startsWith("Failure:")) out else "Failure: $out"
    }

    override fun runningUsers(): String {
        val users = UserDump.runningUsers(run("dumpsys", "user"))
        // User 0 always runs, so nothing at all means the dump couldn't be read
        return if (users.isNullOrEmpty()) "Failure: unknown" else users.sorted().joinToString(",")
    }

    override fun testLaunch(component: String, seconds: Int): String {
        if (!ShellArgs.isComponent(component)) return "Failure: bad component"
        val pkg = component.substringBefore('/')
        // The phone's own clock, since this runs on the phone
        val since = SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.US).format(Date(System.currentTimeMillis()))
        val started = run("am", "start", "-W", "-n", component)
        val amLines = started.lines().map { it.trim() }.filter { it.startsWith("Error:") || it.startsWith("Warning:") }.map { "AM: $it" }
        try { Thread.sleep(ShellArgs.clampSeconds(seconds) * 1000L) } catch (_: InterruptedException) { Thread.currentThread().interrupt() }
        // Only processes of the main user, so the same app running in a space or the sandbox can't pass for this one
        val pids = LaunchLog.parsePids(run("pidof", pkg)).filter { pid ->
            val uid = try { LaunchLog.uidOf(File("/proc/$pid/status").readText()) } catch (_: Exception) { null }
            uid != null && LaunchLog.isUser0(uid)
        }.toSet()
        // Only system_server's own "Start proc" lines are believed; any app can log a fake one
        val systemPids = LaunchLog.parsePids(run("pidof", "system_server"))
        // Read only: never clears the log
        val log = run("logcat", "-d", "-b", "crash,main,system", "-T", since, "-v", "threadtime")
        val kept = LaunchLog.filter(log.lines(), pkg, pids, systemPids)
        // Binder carries about 1 MB, so the reply is cut to whole lines well below that
        return LaunchLog.capReply(listOf(if (pids.isEmpty()) "DEAD" else "ALIVE") + amLines + kept)
    }

    private fun isOurSpace(userId: Int): Boolean = UserDump.isSpace(run("dumpsys", "user"), run("pm", "list", "users"), userId)

    private companion object {
        // op -> whether Android tracks it per uid (true) or per package (false)
        val ALLOWED_OPS = mapOf(
            "MANAGE_EXTERNAL_STORAGE" to true,
            "REQUEST_INSTALL_PACKAGES" to false,
            "SYSTEM_ALERT_WINDOW" to false,
        )
    }

    /** Runs a fixed command with the quick time limit. */
    private fun run(vararg cmd: String): String = run(ShellArgs.QUICK_SECONDS, *cmd)

    /** Runs a fixed command and returns its output. Gives up after [seconds] and then returns [ShellArgs.TIMED_OUT]. */
    private fun run(seconds: Long, vararg cmd: String): String {
        val proc = ProcessBuilder(*cmd).redirectErrorStream(true).start()
        val out = StringBuffer()
        // Read on the side so a full pipe can't stall the command
        val reader = Thread { try { proc.inputStream.bufferedReader().forEachLine { out.append(it).append('\n') } } catch (_: Exception) {} }
        reader.isDaemon = true
        reader.start()
        var timedOut = false
        try {
            if (!proc.waitFor(seconds, TimeUnit.SECONDS)) { timedOut = true; proc.destroyForcibly() }
            reader.join(2000)
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
            timedOut = true
            proc.destroyForcibly()
        }
        return ShellArgs.result(out.toString().trim(), timedOut)
    }
}
