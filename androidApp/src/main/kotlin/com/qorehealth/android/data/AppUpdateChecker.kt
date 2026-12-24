package com.qorehealth.android.data

import com.qorehealth.android.BuildConfig
import com.qorehealth.core.domain.usecase.VersionComparator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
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
        val hasApkAsset: Boolean
    ) : AppUpdateState

    data class Downloading(
        val latestVersion: String,
        val progress: Float,
        val downloadedMb: Float,
        val totalMb: Float?
    ) : AppUpdateState

    data class ReadyToInstall(
        val latestVersion: String,
        val apkFile: File
    ) : AppUpdateState

    data class DownloadFailed(
        val latestVersion: String,
        val message: String,
        val downloadUrl: String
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
 * Privacy-first, user-initiated inbuilt updater.
 * Queries GitHub Releases only when the user taps "Check for updates",
 * downloads the APK directly inside the app with live progress, and hands
 * it to Android's native package installer without opening an external browser.
 */
class AppUpdateChecker(
    private val cacheDir: File? = null,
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
            when (conn.responseCode) {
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
                            downloadUrl = apkAsset?.browserDownloadUrl.orEmpty(),
                            hasApkAsset = apkAsset != null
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
                    message = "GitHub asked us to slow down. Try again shortly.",
                    repoUrl = repoHtmlUrl
                )
                else -> AppUpdateState.Error(
                    message = "Couldn't check for updates right now.",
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

    suspend fun downloadApk(
        downloadUrl: String,
        onProgress: (progress: Float, downloadedMb: Float, totalMb: Float?) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        val root = cacheDir ?: return@withContext Result.failure(
            IllegalStateException("App cache unavailable.")
        )
        if (downloadUrl.isBlank()) {
            return@withContext Result.failure(
                IllegalStateException("No APK attached to this release.")
            )
        }

        val updatesDir = File(root, "updates").apply { mkdirs() }
        val partFile = File(updatesDir, "qore-health-update.apk.part")
        val targetFile = File(updatesDir, "qore-health-update.apk")
        if (partFile.exists()) partFile.delete()

        var conn: HttpURLConnection? = null
        try {
            conn = openFollowingRedirects(downloadUrl)
            if (conn.responseCode != HttpURLConnection.HTTP_OK) {
                return@withContext Result.failure(
                    IllegalStateException("Download failed (HTTP ${conn.responseCode}).")
                )
            }

            val totalBytes = conn.contentLengthLong.takeIf { it > 0L }
            val totalMb = totalBytes?.let { it / (1024f * 1024f) }
            var downloaded = 0L
            var lastEmitMs = 0L
            val buffer = ByteArray(16 * 1024)

            conn.inputStream.use { input ->
                FileOutputStream(partFile).use { output ->
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        val nowMs = System.currentTimeMillis()
                        if (nowMs - lastEmitMs >= 100L || (totalBytes != null && downloaded == totalBytes)) {
                            lastEmitMs = nowMs
                            val pct = if (totalBytes != null) {
                                (downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                            } else {
                                0.5f
                            }
                            onProgress(pct, downloaded / (1024f * 1024f), totalMb)
                        }
                    }
                    output.flush()
                }
            }

            if (targetFile.exists()) targetFile.delete()
            if (!partFile.renameTo(targetFile)) {
                partFile.copyTo(targetFile, overwrite = true)
                partFile.delete()
            }
            Result.success(targetFile)
        } catch (e: kotlinx.coroutines.CancellationException) {
            partFile.delete()
            throw e
        } catch (e: Exception) {
            partFile.delete()
            Result.failure(e)
        } finally {
            conn?.disconnect()
        }
    }

    private fun openFollowingRedirects(initialUrl: String): HttpURLConnection {
        var currentUrl = initialUrl
        repeat(6) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 30_000
                setRequestProperty("User-Agent", "QoreHealth-Android/$currentVersion")
                setRequestProperty("Accept", "application/octet-stream")
            }
            val code = conn.responseCode
            if (code in listOf(301, 302, 303, 307, 308)) {
                val next = conn.getHeaderField("Location")
                conn.disconnect()
                if (next.isNullOrBlank()) {
                    throw IllegalStateException("Redirect missing target URL.")
                }
                currentUrl = URL(URL(currentUrl), next).toString()
            } else {
                return conn
            }
        }
        throw IllegalStateException("Too many redirects while downloading update.")
    }
}
