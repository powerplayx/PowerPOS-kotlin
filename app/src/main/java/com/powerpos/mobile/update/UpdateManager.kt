package com.powerpos.mobile.update

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.powerpos.mobile.BuildConfig
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.math.max

data class UpdateAsset(
    val name: String,
    val downloadUrl: String,
    val size: Long,
)

data class AvailableUpdate(
    val tagName: String,
    val version: String,
    val releaseName: String,
    val notes: String,
    val htmlUrl: String,
    val publishedAt: String,
    val asset: UpdateAsset,
)

sealed interface UpdateCheck {
    data class Available(val update: AvailableUpdate) : UpdateCheck
    data class UpToDate(val currentVersion: String, val latestVersion: String) : UpdateCheck
    data object NoRelease : UpdateCheck
    data class Unavailable(val message: String) : UpdateCheck
}

class UpdateException(message: String) : Exception(message)

/**
 * Checks the latest public GitHub release for this repository, downloads its
 * APK and validates the package/version before Android's installer is invoked.
 * GitHub release tags are the version source of truth (for example v2.1.1).
 */
object UpdateManager {
    const val REPO = "powerplayx/PowerPOS-kotlin"
    const val LATEST_RELEASE_URL = "https://api.github.com/repos/$REPO/releases/latest"
    private const val MAX_APK_BYTES = 300L * 1024L * 1024L

    /** Returns the numeric components of a release tag or version name. */
    fun versionParts(raw: String?): List<Int>? {
        if (raw.isNullOrBlank()) return null
        val match = Regex("^[vV]?(\\d+(?:\\.\\d+)*)").find(raw.trim()) ?: return null
        val parts = match.groupValues[1].split('.').mapNotNull { it.toIntOrNull() }
        return parts.takeIf { it.isNotEmpty() }
    }

    /** Compares numeric version components; missing components count as zero. */
    fun compareVersions(latest: String?, current: String?): Int {
        val a = versionParts(latest) ?: return 0
        val b = versionParts(current) ?: return 0
        val size = max(a.size, b.size)
        for (i in 0 until size) {
            val left = a.getOrElse(i) { 0 }
            val right = b.getOrElse(i) { 0 }
            if (left != right) return if (left > right) 1 else -1
        }
        return 0
    }

    fun isNewerVersion(latest: String?, current: String?): Boolean =
        compareVersions(latest, current) > 0

    fun parseAssets(array: JSONArray?): List<UpdateAsset> {
        if (array == null) return emptyList()
        val assets = mutableListOf<UpdateAsset>()
        for (i in 0 until array.length()) {
            val asset = array.optJSONObject(i) ?: continue
            val name = asset.optString("name").trim()
            val url = asset.optString("browser_download_url").trim()
            if (name.isEmpty() || url.isEmpty()) continue
            assets += UpdateAsset(name, url, asset.optLong("size", 0L).coerceAtLeast(0L))
        }
        return assets
    }

    /** Selects a release APK, preferring a PowerPOS-named asset over any other APK. */
    fun selectApkAsset(assets: List<UpdateAsset>): UpdateAsset? {
        val apks = assets.filter { it.name.endsWith(".apk", ignoreCase = true) }
        return apks.firstOrNull { it.name.startsWith("PowerPOS", ignoreCase = true) }
            ?: apks.firstOrNull()
    }

    /**
     * Converts release metadata into an update decision. Kept independent of
     * Android/network APIs so it can be unit-tested with captured payloads.
     */
    fun parseRelease(jsonText: String, currentVersion: String): UpdateCheck {
        return try {
            val root = JSONObject(jsonText)
            val tag = root.optString("tag_name").trim()
            if (tag.isEmpty()) return UpdateCheck.Unavailable("The latest GitHub release has no version tag.")
            val version = versionParts(tag)?.joinToString(".") ?: tag.trimStart('v', 'V')
            val assets = parseAssets(root.optJSONArray("assets"))
            val asset = selectApkAsset(assets)
                ?: return UpdateCheck.Unavailable("The latest GitHub release does not include an APK asset yet.")
            if (!asset.downloadUrl.startsWith("https://", ignoreCase = true)) {
                return UpdateCheck.Unavailable("The release APK link is not a secure HTTPS URL.")
            }
            if (!isNewerVersion(version, currentVersion)) {
                return UpdateCheck.UpToDate(currentVersion, version)
            }
            UpdateCheck.Available(
                AvailableUpdate(
                    tagName = tag,
                    version = version,
                    releaseName = root.optString("name").trim().ifEmpty { "PowerPOS Kotlin $version" },
                    notes = root.optString("body").trim(),
                    htmlUrl = root.optString("html_url").trim(),
                    publishedAt = root.optString("published_at").trim(),
                    asset = asset,
                ),
            )
        } catch (exception: Exception) {
            UpdateCheck.Unavailable("GitHub returned release information PowerPOS could not read.")
        }
    }

    /** Fetches the latest published, non-prerelease release from GitHub. */
    fun fetchLatestRelease(currentVersion: String = BuildConfig.VERSION_NAME): UpdateCheck {
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(LATEST_RELEASE_URL).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8_000
                readTimeout = 10_000
                instanceFollowRedirects = true
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
                setRequestProperty("User-Agent", "PowerPOS-Kotlin/${BuildConfig.VERSION_NAME}")
            }
            when (val code = connection.responseCode) {
                HttpURLConnection.HTTP_OK -> {
                    val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    parseRelease(body, currentVersion)
                }
                HttpURLConnection.HTTP_NOT_FOUND -> UpdateCheck.NoRelease
                403, 429 -> UpdateCheck.Unavailable("GitHub's update service is busy or rate-limited. Try again later.")
                else -> UpdateCheck.Unavailable("GitHub returned HTTP $code while checking for updates.")
            }
        } catch (exception: Exception) {
            UpdateCheck.Unavailable("Could not reach GitHub. Check the internet connection and try again.")
        } finally {
            connection?.disconnect()
        }
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "unknown size"
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb >= 1.0) String.format(Locale.US, "%.1f MB", mb)
        else String.format(Locale.US, "%.0f KB", bytes / 1024.0)
    }

    /**
     * Downloads the release APK to cache and reports progress. A .part file is
     * used so a cancelled or failed download is never mistaken for a finished
     * APK. Returns the completed file.
     */
    fun downloadApk(
        update: AvailableUpdate,
        destinationDir: File,
        onProgress: (downloaded: Long, total: Long?) -> Unit,
    ): File {
        val url = update.asset.downloadUrl
        if (!url.startsWith("https://", ignoreCase = true)) {
            throw UpdateException("The release APK link is not a secure HTTPS URL.")
        }
        if (update.asset.size > MAX_APK_BYTES) {
            throw UpdateException("The release APK is larger than PowerPOS is allowed to download.")
        }
        if (!destinationDir.exists() && !destinationDir.mkdirs()) {
            throw UpdateException("The update folder could not be created.")
        }
        val safeVersion = update.version.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val target = File(destinationDir, "PowerPOS-update-$safeVersion.apk")
        val part = File(destinationDir, target.name + ".part")
        var connection: HttpURLConnection? = null
        try {
            part.delete()
            connection = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 30_000
                instanceFollowRedirects = true
                setRequestProperty("Accept", "application/octet-stream, application/vnd.android.package-archive")
                setRequestProperty("User-Agent", "PowerPOS-Kotlin/${BuildConfig.VERSION_NAME}")
            }
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                throw UpdateException("GitHub could not provide the update APK (HTTP ${connection.responseCode}).")
            }
            val headerLength = connection.contentLengthLong.takeIf { it > 0L }
            val total = headerLength ?: update.asset.size.takeIf { it > 0L }
            if (total != null && total > MAX_APK_BYTES) {
                throw UpdateException("The release APK is larger than PowerPOS is allowed to download.")
            }
            var downloaded = 0L
            connection.inputStream.use { input ->
                FileOutputStream(part).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        downloaded += read
                        if (downloaded > MAX_APK_BYTES) {
                            throw UpdateException("The update APK is larger than PowerPOS is allowed to download.")
                        }
                        output.write(buffer, 0, read)
                        onProgress(downloaded, total)
                    }
                    output.flush()
                }
            }
            if (downloaded <= 0L) throw UpdateException("The downloaded update APK was empty.")
            if (total != null && downloaded != total) {
                throw UpdateException("The update download was incomplete. Try again.")
            }
            if (target.exists()) target.delete()
            if (!part.renameTo(target)) {
                part.copyTo(target, overwrite = true)
                part.delete()
            }
            return target
        } catch (exception: UpdateException) {
            part.delete()
            throw exception
        } catch (exception: Exception) {
            part.delete()
            throw UpdateException("The update download failed. Check the connection and try again.")
        } finally {
            connection?.disconnect()
        }
    }

    /**
     * Confirms the downloaded file is an APK for this application whose
     * versionCode is strictly newer than the installed build.
     */
    fun verifyDownloadedApk(
        context: Context,
        file: File,
        expectedPackage: String,
        installedVersionCode: Long,
    ): Long {
        if (!file.exists() || file.length() == 0L) throw UpdateException("The downloaded update file is missing.")
        val packageManager = context.packageManager
        @Suppress("DEPRECATION")
        val info = if (Build.VERSION.SDK_INT >= 33) {
            packageManager.getPackageArchiveInfo(file.absolutePath, PackageManager.PackageInfoFlags.of(0))
        } else {
            packageManager.getPackageArchiveInfo(file.absolutePath, 0)
        }
        if (info == null) throw UpdateException("The downloaded file is not a valid Android APK.")
        if (info.packageName != expectedPackage) {
            throw UpdateException("The release APK belongs to a different app and was not installed.")
        }
        val versionCode = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else info.versionCode.toLong()
        if (versionCode <= installedVersionCode) {
            throw UpdateException("The latest release APK is not newer than the installed build. No update was installed.")
        }
        return versionCode
    }
}
