package com.qorehealth.android.data

import com.qorehealth.android.BuildConfig
import com.qorehealth.core.domain.usecase.VersionComparator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.net.HttpURLConnection
import java.net.URL

sealed interface AppUpdateState {
    data object Idle : AppUpdateState
    data object Checking : AppUpdateState
    data class UpdateAvailable(
        val currentVersion: String,
        val latestVersion: String,
        val title: String,
        val notes: String,
        val downloadUrl: String,
        val releasePageUrl: String
    ) : AppUpdateState

    data class UpToDate(val currentVersion: String, val latestTag: String) : AppUpdateState
    data class NoReleasesYet(val repoSlug: String) : AppUpdateState
    data class Error(val message: String, val repoUrl: String) : AppUpdateState
}

@Serializable
private data class GitHubReleaseDto(
    @SerialName("tag_name") val tagName: String,
    @SerialName("name") val name: String? = null,
    @SerialName("body") val body: String? = null,
    @SerialName("html_url") val htmlUrl: String,
    @SerialName("assets") val assets: List<GitHubAssetDto> = emptyList()
)

@Serializable
private data class GitHubAssetDto(
    @SerialName("name") val name: String,
    @SerialName("browser_download_url") val browserDownloadUrl: String
)

/**
 * Privacy-first, user-initiated update checker.
 * Queries ONLY the public GitHub Releases API when the user taps "Check for updates".
 * Never sends device identifiers, analytics, or background pings.
 */
class AppUpdateChecker(
    val repoSlug: String = BuildConfig.QORE_GITHUB_REPO,
    val currentVersion: String = BuildConfig.VERSION_NAME
) {
    private val json = Json { ignoreUnknownKeys = true }

    val repoHtmlUrl: String
        get() = "https://github.com/$repoSlug"

    suspend fun checkLatestRelease(): AppUpdateState = withContext(Dispatchers.IO) {
        val apiUrl = "https://api.github.com/repos/$repoSlug/releases/latest"
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(apiUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8_000
                readTimeout = 8_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "QoreHealth-Android/$currentVersion")
            }
            val code = conn.responseCode
            when (code) {
                200 -> {
                    val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    val release = json.decodeFromString<GitHubReleaseDto>(body)
                    if (VersionComparator.isNewer(currentVersion, release.tagName)) {
                        val apkAsset = release.assets.firstOrNull {
                            it.name.endsWith(".apk", ignoreCase = true)
                        }
                        AppUpdateState.UpdateAvailable(
                            currentVersion = currentVersion,
                            latestVersion = release.tagName,
                            title = release.name?.takeIf { it.isNotBlank() } ?: "Update ${release.tagName}",
                            notes = release.body?.trim().orEmpty().ifBlank { "Bug fixes and improvements." },
                            downloadUrl = apkAsset?.browserDownloadUrl ?: release.htmlUrl,
                            releasePageUrl = release.htmlUrl
                        )
                    } else {
                        AppUpdateState.UpToDate(
                            currentVersion = currentVersion,
                            latestTag = release.tagName
                        )
                    }
                }
                404 -> AppUpdateState.NoReleasesYet(repoSlug = repoSlug)
                403 -> AppUpdateState.Error(
                    message = "GitHub asked us to slow down for a minute. Try again shortly.",
                    repoUrl = repoHtmlUrl
                )
                else -> AppUpdateState.Error(
                    message = "Couldn't check for updates right now. Try again later.",
                    repoUrl = repoHtmlUrl
                )
            }
        } catch (_: Exception) {
            AppUpdateState.Error(
                message = "No internet connection or GitHub couldn't be reached.",
                repoUrl = repoHtmlUrl
            )
        } finally {
            conn?.disconnect()
        }
    }
}
