package org.iseroff.flowssh.data.updater

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import org.iseroff.flowssh.BuildConfig
import org.iseroff.flowssh.data.diagnostics.AppLogger
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

data class ReleaseInfo(
    val tagName: String,
    val normalizedVersion: String,
    val releaseNotes: String,
    val htmlUrl: String,
    val apkDownloadUrl: String?,
    val apkSizeBytes: Long
)

sealed interface UpdateCheckResult {
    data class UpdateAvailable(val release: ReleaseInfo) : UpdateCheckResult
    data class UpToDate(val currentVersion: String) : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}

sealed interface UpdateDownloadState {
    data object Idle : UpdateDownloadState
    data class Downloading(
        val progressPercent: Int,
        val downloadedBytes: Long,
        val totalBytes: Long
    ) : UpdateDownloadState
    data class ReadyToInstall(val apkFile: File) : UpdateDownloadState
    data class Error(val message: String) : UpdateDownloadState
}

object SemanticVersionComparator {

    private data class ParsedVersion(
        val major: Int,
        val minor: Int,
        val patch: Int,
        val preRelease: String?
    )

    fun normalizeVersion(raw: String): String =
        raw.trim().removePrefix("v").removePrefix("V")

    fun compareVersions(v1: String, v2: String): Int {
        val p1 = parse(v1)
        val p2 = parse(v2)

        if (p1.major != p2.major) return p1.major.compareTo(p2.major)
        if (p1.minor != p2.minor) return p1.minor.compareTo(p2.minor)
        if (p1.patch != p2.patch) return p1.patch.compareTo(p2.patch)

        return when {
            p1.preRelease == null && p2.preRelease == null -> 0
            p1.preRelease == null -> 1 // stable > pre-release
            p2.preRelease == null -> -1 // pre-release < stable
            else -> p1.preRelease.compareTo(p2.preRelease, ignoreCase = true)
        }
    }

    fun isNewerVersion(currentVersion: String, remoteVersion: String): Boolean =
        compareVersions(remoteVersion, currentVersion) > 0

    private fun parse(raw: String): ParsedVersion {
        val clean = normalizeVersion(raw)
        val dashIdx = clean.indexOf('-')
        val corePart = if (dashIdx >= 0) clean.substring(0, dashIdx) else clean
        val preRelease = if (dashIdx >= 0) clean.substring(dashIdx + 1).takeIf { it.isNotBlank() } else null

        val parts = corePart.split('.')
        val major = parts.getOrNull(0)?.toIntOrNull() ?: 0
        val minor = parts.getOrNull(1)?.toIntOrNull() ?: 0
        val patch = parts.getOrNull(2)?.toIntOrNull() ?: 0

        return ParsedVersion(
            major = major,
            minor = minor,
            patch = patch,
            preRelease = preRelease
        )
    }
}

object ReleaseJsonParser {

    private const val FALLBACK_RELEASE_URL = "https://github.com/iseroff/FlowSSH/releases/latest"

    fun parseLatestRelease(rawJson: String): ReleaseInfo {
        val json = JSONObject(rawJson)
        val tagName = json.optString("tag_name", "").trim()
        if (tagName.isEmpty()) {
            throw IllegalArgumentException("В ответе GitHub отсутствует tag_name")
        }
        val releaseNotes = json.optString("body", "").trim()
        val htmlUrl = json.optString("html_url", "").trim().ifEmpty { FALLBACK_RELEASE_URL }

        var apkUrl: String? = null
        var apkSize = 0L
        val assets = json.optJSONArray("assets")
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name", "")
                if (name.endsWith(".apk", ignoreCase = true)) {
                    apkUrl = asset.optString("browser_download_url", "").takeIf { it.isNotBlank() }
                    apkSize = asset.optLong("size", 0L).coerceAtLeast(0L)
                    if (apkUrl != null) break
                }
            }
        }

        return ReleaseInfo(
            tagName = tagName,
            normalizedVersion = SemanticVersionComparator.normalizeVersion(tagName),
            releaseNotes = releaseNotes,
            htmlUrl = htmlUrl,
            apkDownloadUrl = apkUrl,
            apkSizeBytes = apkSize
        )
    }
}

class AppUpdateManager(
    private val context: Context
) {

    suspend fun checkForUpdates(
        currentVersion: String = BuildConfig.VERSION_NAME
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        AppLogger.i(TAG, "Checking for updates (current=$currentVersion)")
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(LATEST_RELEASE_API).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "FlowSSH/$currentVersion")
            }

            val code = connection.responseCode
            if (code !in 200..299) {
                val msg = when (code) {
                    404 -> "Опубликованных релизов пока не найдено"
                    403 -> "Превышен лимит запросов к GitHub API, попробуйте позже"
                    else -> "GitHub API вернул код $code"
                }
                AppLogger.w(TAG, "Update check HTTP $code")
                return@withContext UpdateCheckResult.Error(msg)
            }

            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val release = ReleaseJsonParser.parseLatestRelease(body)
            val isNewer = SemanticVersionComparator.isNewerVersion(
                currentVersion = currentVersion,
                remoteVersion = release.tagName
            )
            if (isNewer) {
                AppLogger.i(TAG, "Update available: ${release.tagName} (apk=${release.apkDownloadUrl != null})")
                UpdateCheckResult.UpdateAvailable(release)
            } else {
                AppLogger.i(TAG, "App is up to date (remote=${release.tagName})")
                UpdateCheckResult.UpToDate(currentVersion)
            }
        } catch (e: Exception) {
            AppLogger.e(TAG, "Update check failed", e)
            UpdateCheckResult.Error(
                e.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "Не удалось проверить обновления"
            )
        } finally {
            connection?.disconnect()
        }
    }

    fun downloadApk(release: ReleaseInfo): Flow<UpdateDownloadState> = flow {
        val downloadUrl = release.apkDownloadUrl
        if (downloadUrl.isNullOrBlank()) {
            emit(UpdateDownloadState.Error("APK-файл не найден в релизе ${release.tagName}"))
            return@flow
        }

        val updatesDir = File(context.cacheDir, UPDATES_DIR_NAME).apply { mkdirs() }
        updatesDir.listFiles()?.forEach { it.delete() }

        val tempFile = File(updatesDir, "$UPDATE_APK_FILE_NAME.part")
        val targetFile = File(updatesDir, UPDATE_APK_FILE_NAME)

        AppLogger.i(TAG, "Downloading APK ${release.tagName} from $downloadUrl")
        emit(UpdateDownloadState.Downloading(progressPercent = 0, downloadedBytes = 0L, totalBytes = release.apkSizeBytes))

        val connection = openConnectionFollowingRedirects(downloadUrl)
        try {
            val code = connection.responseCode
            if (code !in 200..299) {
                throw IOException("Сервер загрузки вернул код $code")
            }

            val totalBytes = connection.contentLengthLong.takeIf { it > 0L } ?: release.apkSizeBytes
            val buffer = ByteArray(8192)
            var downloaded = 0L
            var lastEmittedPercent = -1
            var lastEmitMs = 0L

            connection.inputStream.use { input ->
                FileOutputStream(tempFile).use { output ->
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read

                        val percent = if (totalBytes > 0L) {
                            ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
                        } else {
                            0
                        }
                        val now = System.currentTimeMillis()
                        if (percent != lastEmittedPercent || now - lastEmitMs >= 120L) {
                            lastEmittedPercent = percent
                            lastEmitMs = now
                            emit(
                                UpdateDownloadState.Downloading(
                                    progressPercent = percent,
                                    downloadedBytes = downloaded,
                                    totalBytes = totalBytes
                                )
                            )
                        }
                    }
                    output.flush()
                }
            }

            if (targetFile.exists()) {
                targetFile.delete()
            }
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }

            AppLogger.i(TAG, "APK downloaded successfully (${targetFile.length()} bytes)")
            emit(UpdateDownloadState.ReadyToInstall(targetFile))
        } finally {
            connection.disconnect()
        }
    }.catch { err ->
        AppLogger.e(TAG, "APK download failed", err)
        emit(
            UpdateDownloadState.Error(
                err.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "Ошибка загрузки APK"
            )
        )
    }.flowOn(Dispatchers.IO)

    fun launchApkInstaller(apkFile: File): Result<Unit> = runCatching {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        AppLogger.i(TAG, "Launching Android package installer for ${apkFile.name}")
        context.startActivity(intent)
    }.onFailure { err ->
        AppLogger.e(TAG, "Failed to launch APK installer", err)
    }

    private fun openConnectionFollowingRedirects(initialUrl: String): HttpURLConnection {
        var currentUrl = initialUrl
        var redirects = 0
        while (redirects < MAX_REDIRECTS) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = TIMEOUT_MS
                readTimeout = DOWNLOAD_READ_TIMEOUT_MS
                setRequestProperty("User-Agent", "FlowSSH/${BuildConfig.VERSION_NAME}")
            }
            val code = conn.responseCode
            if (code in listOf(
                    HttpURLConnection.HTTP_MOVED_PERM,
                    HttpURLConnection.HTTP_MOVED_TEMP,
                    HttpURLConnection.HTTP_SEE_OTHER,
                    307,
                    308
                )
            ) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) {
                    throw IOException("Некорректный редирект при загрузке APK")
                }
                currentUrl = URL(URL(currentUrl), location).toString()
                redirects++
            } else {
                return conn
            }
        }
        throw IOException("Слишком много редиректов при загрузке APK")
    }

    companion object {
        private const val TAG = "Updater"
        private const val LATEST_RELEASE_API = "https://api.github.com/repos/iseroff/FlowSSH/releases/latest"
        private const val UPDATES_DIR_NAME = "updates"
        private const val UPDATE_APK_FILE_NAME = "FlowSSH-update.apk"
        private const val TIMEOUT_MS = 10_000
        private const val DOWNLOAD_READ_TIMEOUT_MS = 30_000
        private const val MAX_REDIRECTS = 5
    }
}
