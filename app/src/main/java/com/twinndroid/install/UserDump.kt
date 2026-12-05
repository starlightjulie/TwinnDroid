package com.twinndroid.install

/**
 * Reads the bits of `dumpsys user` and `pm list users` that Spaces need. Kept apart from the shell
 * service so it can be tested without a phone.
 */
object UserDump {
    const val CLONE_TYPE = "android.os.usertype.profile.CLONE"
    const val SPACE_PREFIX = "TwinnDroid Space"

    /** How many clone profiles Android allows per user: 0 if none, -1 if any number. */
    fun cloneLimit(dumpsys: String): Int {
        val start = dumpsys.indexOf("mName: $CLONE_TYPE")
        if (start < 0) return 0
        val end = dumpsys.indexOf("mName: ", start + 1).let { if (it < 0) dumpsys.length else it }
        val section = dumpsys.substring(start, end)
        if (Regex("mEnabled: false").containsMatchIn(section)) return 0
        return Regex("mMaxAllowedPerParent: (-?\\d+)").find(section)?.groupValues?.get(1)?.toIntOrNull() ?: 0
    }

    /** Whether [userId] is a clone profile, going by its `dumpsys user` entry. */
    fun isClone(dumpsys: String, userId: Int): Boolean {
        val start = dumpsys.indexOf("UserInfo{$userId:")
        if (start < 0) return false
        val end = dumpsys.indexOf("UserInfo{", start + 1).let { if (it < 0) dumpsys.length else it }
        return dumpsys.substring(start, end).contains("Type: $CLONE_TYPE")
    }

    /**
     * TwinnDroid's spaces in `pm list users`, as user id to the number in their name. `dumpsys user`
     * hides names on release builds, so names have to come from here.
     */
    fun spaceNumbers(pmListUsers: String): Map<Int, Int> =
        Regex("UserInfo\\{(\\d+):${Regex.escape(SPACE_PREFIX)} (\\d+):").findAll(pmListUsers)
            .associate { it.groupValues[1].toInt() to it.groupValues[2].toInt() }

    /** A space only counts if it's named by TwinnDroid and really is a clone profile. */
    fun isSpace(dumpsys: String, pmListUsers: String, userId: Int): Boolean =
        userId > 0 && userId in spaceNumbers(pmListUsers) && isClone(dumpsys, userId)

    /**
     * Ids of the users that are really running, from `Started users state: [0=RUNNING_UNLOCKED, 14=...]`
     * (some builds print `{...}`). Users that are STOPPING or SHUTDOWN still sit in that list, so they
     * don't count. Null if the line is missing, which means the dump couldn't be read.
     */
    fun runningUsers(dumpsys: String): Set<Int>? {
        val inner = Regex("Started users state: [\\[{]([^\\]}]*)[\\]}]").find(dumpsys)?.groupValues?.get(1) ?: return null
        return Regex("(\\d+)=([A-Z_]+)").findAll(inner)
            .filter { it.groupValues[2] == "BOOTING" || it.groupValues[2].startsWith("RUNNING_") }
            .map { it.groupValues[1].toInt() }.toSet()
    }
}
