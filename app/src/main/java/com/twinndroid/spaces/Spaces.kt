package com.twinndroid.spaces

import android.content.ComponentName
import android.content.Context
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import androidx.core.content.edit
import com.twinndroid.install.ShizukuInstaller
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** Android's user ids and app ids share one number: uid = userId * 100000 + appId. */
private const val PER_USER_RANGE = 100_000

/** A space TwinnDroid created: one of Android's clone profiles. [userId] is Android's user id for it. */
data class Space(val userId: Int, val name: String, val apps: List<String> = emptyList(), val number: Int = 0) {
    val user: UserHandle get() = UserHandle.getUserHandleForUid(userId * PER_USER_RANGE)
}

/** An app inside a space, as the launcher sees it. */
class SpaceApp(val packageName: String, val label: String, val activity: ComponentName, val info: LauncherActivityInfo)

class SpaceException(message: String) : Exception(message)

/**
 * Spaces are Android's clone profiles, the thing phone makers use for "dual apps". Each is a real
 * Android user with its own app data, and apps in it keep their original package name and signature.
 *
 * Creating one, adding or removing apps and deleting it need shell rights, so they go through
 * Shizuku. Listing and opening apps use the launcher API, which works without Shizuku, so shortcuts
 * keep working after a reboot.
 */
object Spaces {
    private const val PREFS = "spaces"

    // ---- What TwinnDroid remembers, checked against the profiles that really exist

    fun all(context: Context): List<Space> {
        val existing = context.getSystemService(UserManager::class.java).userProfiles.toSet()
        val saved = load(context)
        val alive = saved.filter { it.user in existing && it.user != Process.myUserHandle() }
        if (alive.size != saved.size) save(context, alive)
        return alive
    }

    fun find(context: Context, userId: Int): Space? = all(context).firstOrNull { it.userId == userId }

    fun rename(context: Context, userId: Int, name: String) =
        save(context, load(context).map { if (it.userId == userId) it.copy(name = name.trim().take(30)) else it })

    private fun remember(context: Context, space: Space) =
        save(context, load(context).filterNot { it.userId == space.userId } + space)

    private fun forget(context: Context, userId: Int) = save(context, load(context).filterNot { it.userId == userId })

    private fun setApps(context: Context, userId: Int, change: (List<String>) -> List<String>) =
        save(context, load(context).map { if (it.userId == userId) it.copy(apps = change(it.apps).distinct()) else it })

    internal fun load(context: Context): List<Space> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("list", null) ?: return emptyList()
        return runCatching { decode(raw) }.getOrDefault(emptyList())
    }

    private fun save(context: Context, spaces: List<Space>) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putString("list", encode(spaces)) }

    internal fun encode(spaces: List<Space>): String = JSONArray().apply {
        spaces.forEach { s ->
            put(JSONObject().put("id", s.userId).put("name", s.name).put("apps", JSONArray(s.apps)).put("number", s.number))
        }
    }.toString()

    internal fun decode(raw: String): List<Space> {
        val array = JSONArray(raw)
        return (0 until array.length()).map { i ->
            val o = array.getJSONObject(i)
            val apps = o.optJSONArray("apps") ?: JSONArray()
            Space(o.getInt("id"), o.getString("name"), (0 until apps.length()).map { apps.getString(it) }, o.optInt("number"))
        }
    }

    // ---- Apps in a space, without Shizuku

    /** The apps you've added to [space] that Android can still launch there. */
    fun apps(context: Context, space: Space): List<SpaceApp> {
        val launcher = context.getSystemService(LauncherApps::class.java)
        val wanted = space.apps.toSet()
        return runCatching { launcher.getActivityList(null, space.user) }.getOrDefault(emptyList())
            .filter { it.componentName.packageName in wanted }
            .distinctBy { it.componentName.packageName }
            .map { SpaceApp(it.componentName.packageName, it.label.toString(), it.componentName, it) }
            .sortedBy { it.label.lowercase() }
    }

    fun launch(context: Context, userId: Int, activity: ComponentName) {
        val user = UserHandle.getUserHandleForUid(userId * PER_USER_RANGE)
        context.getSystemService(LauncherApps::class.java).startMainActivity(activity, user, null, null)
    }

    // ---- Changes, through Shizuku

    fun shizukuReady(): Boolean = ShizukuInstaller.hasPermission()

    /** 0 if the phone doesn't allow any, -1 if it allows as many as you like. */
    suspend fun limit(context: Context): Int = withContext(Dispatchers.IO) { ShizukuInstaller.shell(context).cloneLimit() }

    /** The lowest number no space is using, so names don't repeat after one is deleted. */
    fun nextNumber(context: Context): Int {
        val used = load(context).map { it.number }.toSet()
        return (1..99).firstOrNull { it !in used } ?: throw SpaceException("No space numbers left")
    }

    /**
     * Picks up spaces TwinnDroid made but no longer remembers, after its data was cleared or it was
     * reinstalled. Android hides clone profiles from Settings, so without this they'd be stuck.
     */
    suspend fun adopt(context: Context): Int = withContext(Dispatchers.IO) {
        val known = load(context).map { it.userId }.toSet()
        val found = ShizukuInstaller.shell(context).listSpaces().lines().mapNotNull { line ->
            val parts = line.split('|')
            val id = parts.getOrNull(0)?.toIntOrNull() ?: return@mapNotNull null
            val number = parts.getOrNull(1)?.toIntOrNull() ?: 0
            val apps = parts.getOrNull(2).orEmpty().split(',').filter { it.isNotBlank() }
            Space(id, "Space $number", apps, number).takeIf { id !in known }
        }
        found.forEach { remember(context, it) }
        found.size
    }

    suspend fun create(context: Context, name: String): Space = withContext(Dispatchers.IO) {
        val number = nextNumber(context)
        val out = ShizukuInstaller.shell(context).createSpace(Process.myUid() / PER_USER_RANGE, number)
        val id = out.removePrefix("Success:").toIntOrNull()
            ?: throw SpaceException(out.removePrefix("Failure:").trim())
        val space = Space(id, name.trim().ifEmpty { "Space $number" }, number = number).also { remember(context, it) }
        // Some phones fill a new profile with every built-in app. A space that keeps them still works, so this can't fail the create.
        runCatching { trim(context, space) }
        space
    }

    /** Takes the built-in apps with an icon out of [space], apart from the few apps inside need. Returns how many went. */
    suspend fun trim(context: Context, space: Space): Int = withContext(Dispatchers.IO) {
        val out = ShizukuInstaller.shell(context).trimSpace(space.userId, space.apps)
        out.removePrefix("Success:").toIntOrNull() ?: throw SpaceException(out.removePrefix("Failure:").trim())
    }

    suspend fun delete(context: Context, space: Space) = withContext(Dispatchers.IO) {
        val out = ShizukuInstaller.shell(context).removeSpace(space.userId)
        if (!out.contains("Success")) throw SpaceException(out.removePrefix("Failure:").trim())
        forget(context, space.userId)
    }

    suspend fun add(context: Context, space: Space, packageName: String) = withContext(Dispatchers.IO) {
        val out = ShizukuInstaller.shell(context).installExisting(packageName, space.userId)
        if (!out.contains("installed for user")) throw SpaceException(out.removePrefix("Failure:").trim())
        setApps(context, space.userId) { it + packageName }
    }

    suspend fun remove(context: Context, space: Space, packageName: String) = withContext(Dispatchers.IO) {
        val out = ShizukuInstaller.shell(context).uninstallFromSpace(packageName, space.userId)
        if (!out.contains("Success")) throw SpaceException(out.removePrefix("Failure:").trim())
        setApps(context, space.userId) { it - packageName }
    }

    /** Ids of the users that are running now, or null when that can't be told (no Shizuku, or the phone wouldn't say). */
    suspend fun running(context: Context): Set<Int>? = withContext(Dispatchers.IO) {
        if (!shizukuReady()) return@withContext null
        val out = runCatching { ShizukuInstaller.shell(context).runningUsers() }.getOrNull() ?: return@withContext null
        if (out.startsWith("Failure")) return@withContext null
        out.split(',').mapNotNull { it.trim().toIntOrNull() }.toSet()
    }

    /** Stops [space]'s apps until it's started again. Its apps and data stay. */
    suspend fun pause(context: Context, space: Space) = withContext(Dispatchers.IO) {
        val out = ShizukuInstaller.shell(context).stopSpace(space.userId)
        if (out != "Success") throw SpaceException(out.removePrefix("Failure:").trim())
    }

    suspend fun resume(context: Context, space: Space) = withContext(Dispatchers.IO) {
        val out = ShizukuInstaller.shell(context).startSpace(space.userId)
        if (!out.contains("Success")) throw SpaceException(out.removePrefix("Failure:").trim())
    }

    /** What [recreate] did: how many spaces it made, and the packages it left out. */
    class Recreated(val spaces: Int, val skipped: List<String>, val notMade: Int, val failure: String? = null)

    /**
     * Makes a space for each of [plans] and adds the apps that are installed on this phone.
     * A plan whose name matches a space already here fills that space in instead of making a copy.
     * The rest are skipped, since a space can only copy an app that's already here.
     * If the phone refuses for a reason other than its limit, that reason comes back in [Recreated.failure].
     */
    suspend fun recreate(context: Context, plans: List<SpacePlan>): Recreated {
        val skipped = mutableListOf<String>()
        var made = 0
        var failure: String? = null
        // Never more than the phone allows, and never more than there are free numbers.
        val limit = limit(context)
        val existing = all(context)
        val room = if (limit > 0) (limit - existing.size).coerceAtLeast(0) else Int.MAX_VALUE
        val taken = HashSet<Int>()
        var newOnes = 0
        var stopNew = false
        for (plan in plans) {
            val space = SpacesBackup.existingFor(plan, existing, taken)?.also { taken += it.userId }
                ?: run {
                    // After a refusal from the phone or no numbers left, stop making new ones rather than fail each in turn
                    if (stopNew || newOnes >= room) return@run null
                    try { create(context, plan.name).also { newOnes++ } } catch (e: SpaceException) {
                        stopNew = true
                        if (!SpacesBackup.isLimitRefusal(e.message)) failure = e.message.orEmpty()
                        null
                    }
                }
            // Plans that match an existing space can still be filled in after the new ones stop
            if (space == null) continue
            made++
            for (pkg in SpacesBackup.missingIn(plan, space)) {
                if (!installedHere(context, pkg)) { skipped += pkg; continue }
                runCatching { add(context, space, pkg) }.onFailure { skipped += pkg }
            }
        }
        return Recreated(made, skipped.distinct(), plans.size - made, failure)
    }

    private fun installedHere(context: Context, packageName: String): Boolean =
        runCatching { context.packageManager.getPackageInfo(packageName, 0) }.isSuccess
}
