package com.twinndroid.spaces

import com.twinndroid.install.ShellArgs
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** One space as a backup remembers it: a name and the apps in it. No user ids, no app data. */
data class SpacePlan(val name: String, val packages: List<String>)

/** What goes in a backup's spaces.json. Android's user ids mean nothing on another phone, so they stay out. */
object SpacesBackup {
    @Serializable
    private class Entry(val name: String = "", val packages: List<String> = emptyList())

    @Serializable
    private class File(val spaces: List<Entry> = emptyList())

    /** A backup can't ask for more than this, so a crafted file can't make a pile of real Android users. */
    const val MAX_SPACES = 20
    const val MAX_PACKAGES = 200

    /**
     * The space on this phone a [plan] is already restored into: same name (ignoring case and spaces at the ends),
     * and not one of the ids in [taken]. Restoring a backup on the phone it came from then reuses its spaces
     * instead of making copies.
     */
    fun existingFor(plan: SpacePlan, existing: List<Space>, taken: Set<Int> = emptySet()): Space? =
        existing.firstOrNull { it.userId !in taken && it.name.trim().equals(plan.name.trim(), ignoreCase = true) }

    /** The packages of [plan] that [space] doesn't have yet. */
    fun missingIn(plan: SpacePlan, space: Space): List<String> = plan.packages.filter { it !in space.apps }

    /** Whether a failure message from the phone means its limit on spaces was reached (it says "couldn't create"). */
    fun isLimitRefusal(message: String?): Boolean = message.orEmpty().contains("couldn't create", ignoreCase = true)

    private val json = Json { ignoreUnknownKeys = true }

    fun encode(spaces: List<Space>): String =
        json.encodeToString(File.serializer(), File(spaces.map { Entry(it.name, it.apps) }))

    /** Anything unreadable gives an empty list. Invalid package names are dropped. */
    fun decode(text: String): List<SpacePlan> = runCatching {
        json.decodeFromString(File.serializer(), text).spaces.take(MAX_SPACES).map { e ->
            SpacePlan(e.name.trim().take(30), e.packages.filter { ShellArgs.isPackage(it) }.distinct().take(MAX_PACKAGES))
        }
    }.getOrDefault(emptyList())
}
