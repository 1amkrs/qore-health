package com.qorehealth.core.domain.usecase

/**
 * Pure semantic version comparator for GitHub release tags vs. app BuildConfig.VERSION_NAME.
 * Examples:
 * - "v0.2.0" > "0.1.0-alpha"
 * - "0.1.0" > "0.1.0-alpha" (stable release supersedes pre-release of same version)
 * - "0.1.0" == "v0.1.0"
 */
object VersionComparator {
    data class ParsedVersion(
        val major: Int,
        val minor: Int,
        val patch: Int,
        val isPreRelease: Boolean
    )

    fun parse(raw: String): ParsedVersion? {
        val cleaned = raw.trim().removePrefix("v").removePrefix("V")
        if (cleaned.isEmpty()) return null
        val parts = cleaned.split("-", limit = 2)
        val nums = parts[0].split(".")
        if (nums.isEmpty()) return null
        val major = nums.getOrNull(0)?.toIntOrNull() ?: return null
        val minor = nums.getOrNull(1)?.toIntOrNull() ?: 0
        val patch = nums.getOrNull(2)?.toIntOrNull() ?: 0
        return ParsedVersion(
            major = major,
            minor = minor,
            patch = patch,
            isPreRelease = parts.size > 1 && parts[1].isNotBlank()
        )
    }

    /**
     * Returns true strictly when [remoteTag] represents a newer release than [currentVersion].
     */
    fun isNewer(currentVersion: String, remoteTag: String): Boolean {
        val cur = parse(currentVersion) ?: return false
        val rem = parse(remoteTag) ?: return false
        if (rem.major != cur.major) return rem.major > cur.major
        if (rem.minor != cur.minor) return rem.minor > cur.minor
        if (rem.patch != cur.patch) return rem.patch > cur.patch
        return cur.isPreRelease && !rem.isPreRelease
    }
}
