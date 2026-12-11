package com.navai.browser.updater

/**
 * Pure JVM Semantic Version parser & comparator for Free GitHub Releases OTA updates.
 * Handles tags like "v1.0.1", "0.4.0", "v0.4.0-beta.1", "0.4.0-debug" safely without throwing.
 */
data class SemanticVersion(
    val major: Int,
    val minor: Int,
    val patch: Int,
    val preRelease: String? = null
) : Comparable<SemanticVersion> {

    override fun compareTo(other: SemanticVersion): Int {
        if (major != other.major) return major.compareTo(other.major)
        if (minor != other.minor) return minor.compareTo(other.minor)
        if (patch != other.patch) return patch.compareTo(other.patch)

        // Stable release (preRelease == null) is strictly newer than pre-release of same x.y.z
        return when {
            preRelease == null && other.preRelease == null -> 0
            preRelease == null -> 1
            other.preRelease == null -> -1
            else -> preRelease.compareTo(other.preRelease, ignoreCase = true)
        }
    }

    companion object {
        private val SEMVER_REGEX = Regex("""^[vV]?(\d+)(?:\.(\d+))?(?:\.(\d+))?(?:-([0-9A-Za-z.-]+))?.*$""")

        fun parseOrNull(raw: String?): SemanticVersion? {
            if (raw.isNullOrBlank()) return null
            val cleaned = raw.trim()
            val match = SEMVER_REGEX.matchEntire(cleaned) ?: return null
            val major = match.groupValues[1].toIntOrNull() ?: return null
            val minor = match.groupValues[2].toIntOrNull() ?: 0
            val patch = match.groupValues[3].toIntOrNull() ?: 0
            val pre = match.groupValues[4].takeIf { it.isNotBlank() }
            return SemanticVersion(major = major, minor = minor, patch = patch, preRelease = pre)
        }

        fun isNewer(remoteVersion: String, currentVersion: String): Boolean {
            val remote = parseOrNull(remoteVersion) ?: return false
            val current = parseOrNull(currentVersion) ?: return false
            return remote > current
        }
    }
}

data class GitHubReleaseInfo(
    val tagName: String,
    val versionName: String,
    val releaseName: String,
    val releaseNotes: String,
    val apkDownloadUrl: String,
    val apkFileName: String,
    val apkSizeBytes: Long,
    val htmlUrl: String
)

sealed class OtaCheckOutcome {
    data class UpdateAvailable(val release: GitHubReleaseInfo) : OtaCheckOutcome()
    data class UpToDate(val currentVersion: String) : OtaCheckOutcome()
    data class NotConfigured(val message: String) : OtaCheckOutcome()
    data class OfflineOrError(val message: String) : OtaCheckOutcome()
}
