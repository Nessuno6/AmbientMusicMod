package com.deang.nowplaying.utils

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.kieronquinn.app.ambientmusicmod.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * Checks GitHub Releases for Nessuno6/AmbientMusicMod, downloads the latest APK asset,
 * and launches Android's package installer via FileProvider.
 */
object GitHubUpdater {

    const val REPO = "Nessuno6/AmbientMusicMod"
    const val RELEASES_WEB_URL = "https://github.com/$REPO/releases"
    private const val LATEST_API_URL = "https://api.github.com/repos/$REPO/releases/latest"

    sealed class UpdateResult {
        data class UpdateAvailable(
            val tagName: String,
            val releaseName: String,
            val notes: String,
            val htmlUrl: String,
            val apkUrl: String?,
            val apkName: String?,
            val apkSizeBytes: Long
        ) : UpdateResult()

        data class UpToDate(
            val currentVersion: String,
            val latestTag: String,
            val htmlUrl: String
        ) : UpdateResult()

        data class NoReleases(val htmlUrl: String = RELEASES_WEB_URL) : UpdateResult()
        data class Error(val message: String) : UpdateResult()
    }

    suspend fun checkLatestRelease(): UpdateResult = withContext(Dispatchers.IO) {
        val conn = (URL(LATEST_API_URL).openConnection() as? HttpURLConnection)
            ?: return@withContext UpdateResult.Error("Unable to open network connection")
        try {
            conn.connectTimeout = 8000
            conn.readTimeout = 8000
            conn.setRequestProperty("Accept", "application/vnd.github+json")
            conn.setRequestProperty("User-Agent", "NowPlaying-OneUI/${BuildConfig.VERSION_NAME}")
            val code = conn.responseCode
            if (code == 404) {
                return@withContext UpdateResult.NoReleases(RELEASES_WEB_URL)
            }
            if (code !in 200..299) {
                return@withContext UpdateResult.Error("GitHub API returned HTTP $code")
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val tagName = json.optString("tag_name").trim()
            val releaseName = json.optString("name").ifBlank { tagName }
            val notes = json.optString("body").trim()
            val htmlUrl = json.optString("html_url").ifBlank { RELEASES_WEB_URL }

            var apkUrl: String? = null
            var apkName: String? = null
            var apkSize = 0L
            val assets = json.optJSONArray("assets")
            if (assets != null) {
                var fallbackUrl: String? = null
                var fallbackName: String? = null
                var fallbackSize = 0L
                for (i in 0 until assets.length()) {
                    val asset = assets.getJSONObject(i)
                    val name = asset.optString("name")
                    if (!name.endsWith(".apk", ignoreCase = true)) continue
                    // Never select the paired Pixel Ambient Music companion APK as the app update.
                    if (name.contains("PixelAmbientMusic", ignoreCase = true) ||
                        name.startsWith("PAM", ignoreCase = true)
                    ) {
                        continue
                    }
                    val url = asset.optString("browser_download_url").takeIf { it.isNotBlank() }
                    val size = asset.optLong("size", 0L)
                    if (name.contains("NowPlaying-OneUI", ignoreCase = true) ||
                        name.contains("AmbientMusicMod", ignoreCase = true)
                    ) {
                        apkUrl = url
                        apkName = name
                        apkSize = size
                        break
                    }
                    if (fallbackUrl == null) {
                        fallbackUrl = url
                        fallbackName = name
                        fallbackSize = size
                    }
                }
                if (apkUrl == null) {
                    apkUrl = fallbackUrl
                    apkName = fallbackName
                    apkSize = fallbackSize
                }
            }

            if (isVersionNewer(tagName, BuildConfig.VERSION_NAME)) {
                UpdateResult.UpdateAvailable(
                    tagName = tagName,
                    releaseName = releaseName,
                    notes = notes,
                    htmlUrl = htmlUrl,
                    apkUrl = apkUrl,
                    apkName = apkName,
                    apkSizeBytes = apkSize
                )
            } else {
                UpdateResult.UpToDate(
                    currentVersion = BuildConfig.VERSION_NAME,
                    latestTag = tagName.ifBlank { BuildConfig.VERSION_NAME },
                    htmlUrl = htmlUrl
                )
            }
        } catch (t: Throwable) {
            UpdateResult.Error(t.message ?: "Failed to reach GitHub")
        } finally {
            conn.disconnect()
        }
    }

    suspend fun downloadAndInstall(
        context: Context,
        apkUrl: String,
        apkName: String,
        onProgress: (Int) -> Unit
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val updatesDir = File(context.cacheDir, "updates").apply { if (!exists()) mkdirs() }
            val outFile = File(updatesDir, apkName.ifBlank { "nowplaying-update.apk" })

            val conn = (URL(apkUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15000
                readTimeout = 30000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "NowPlaying-OneUI/${BuildConfig.VERSION_NAME}")
            }
            try {
                if (conn.responseCode !in 200..299) {
                    error("Download failed (HTTP ${conn.responseCode})")
                }
                val total = conn.contentLengthLong
                var downloaded = 0L
                conn.inputStream.use { input ->
                    FileOutputStream(outFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            if (total > 0) {
                                val pct = ((downloaded * 100L) / total).toInt().coerceIn(0, 100)
                                withContext(Dispatchers.Main) { onProgress(pct) }
                            }
                        }
                    }
                }
            } finally {
                conn.disconnect()
            }

            withContext(Dispatchers.Main) {
                launchApkInstaller(context, outFile)
            }
        }
    }

    private fun launchApkInstaller(context: Context, apkFile: File) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            val settingsIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(settingsIntent)
            return
        }
        val uri = FileProvider.getUriForFile(
            context,
            "${BuildConfig.APPLICATION_ID}.provider",
            apkFile
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(installIntent)
    }

    fun isVersionNewer(remoteVersion: String, localVersion: String): Boolean {
        val remote = remoteVersion.trim().removePrefix("v").removePrefix("V").trim()
        val local = localVersion.trim().removePrefix("v").removePrefix("V").trim()
        if (remote.isBlank() || remote.equals(local, ignoreCase = true)) return false

        val remoteNums = remote.substringBefore('-').split('.').mapNotNull { it.toIntOrNull() }
        val localNums = local.substringBefore('-').split('.').mapNotNull { it.toIntOrNull() }
        if (remoteNums.isNotEmpty() && localNums.isNotEmpty()) {
            val maxLen = maxOf(remoteNums.size, localNums.size)
            for (i in 0 until maxLen) {
                val r = remoteNums.getOrElse(i) { 0 }
                val l = localNums.getOrElse(i) { 0 }
                if (r != l) return r > l
            }
            return false
        }
        return remote != local
    }

    fun openReleasesPage(context: Context, url: String = RELEASES_WEB_URL) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Throwable) {}
    }
}
