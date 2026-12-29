package com.pureshield.app.update

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.content.FileProvider
import com.pureshield.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class ReleaseUpdateInfo(
    val tagName: String,
    val releaseName: String,
    val htmlUrl: String,
    val apkDownloadUrl: String?,
    val body: String
)

/**
 * Checks GitHub Releases for newer PureShield versions using only stdlib HttpURLConnection
 * (zero extra dependencies, zero telemetry — only hits the public GitHub release endpoint).
 */
object UpdateChecker {

    private const val RELEASES_API_URL =
        "https://api.github.com/repos/1mosallam1/PureShield/releases/latest"
    const val CHANNEL_UPDATES = "pureshield_updates"
    private const val NOTIFICATION_ID_UPDATE = 2001

    suspend fun checkForUpdate(): ReleaseUpdateInfo? = withContext(Dispatchers.IO) {
        val connection = (URL(RELEASES_API_URL).openConnection() as? HttpURLConnection)
            ?: return@withContext null
        try {
            connection.requestMethod = "GET"
            connection.connectTimeout = 8000
            connection.readTimeout = 8000
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            connection.setRequestProperty("User-Agent", "PureShield-Android")

            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                return@withContext null
            }

            val jsonText = connection.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(jsonText)
            val tagName = json.optString("tag_name", "").trim()
            if (tagName.isEmpty()) return@withContext null

            val currentVersion = BuildConfig.VERSION_NAME
            if (!isNewerVersion(remoteTag = tagName, currentVersion = currentVersion)) {
                return@withContext null
            }

            var apkUrl: String? = null
            val assets = json.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name", "")
                    if (name.endsWith(".apk", ignoreCase = true)) {
                        apkUrl = asset.optString("browser_download_url", null)
                        break
                    }
                }
            }

            ReleaseUpdateInfo(
                tagName = tagName,
                releaseName = json.optString("name", tagName),
                htmlUrl = json.optString("html_url", "https://github.com/1mosallam1/PureShield/releases"),
                apkDownloadUrl = apkUrl,
                body = json.optString("body", "")
            )
        } catch (_: Exception) {
            null
        } finally {
            connection.disconnect()
        }
    }

    /**
     * Compares semantic version prefixes (e.g. "v1.0.1" > "1.0.0", "v0.4.0-phase4" > "0.3.1-phase3").
     */
    fun isNewerVersion(remoteTag: String, currentVersion: String): Boolean {
        val remoteParts = extractNumericParts(remoteTag)
        val currentParts = extractNumericParts(currentVersion)
        val maxLen = maxOf(remoteParts.size, currentParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val c = currentParts.getOrElse(i) { 0 }
            if (r > c) return true
            if (r < c) return false
        }
        return false
    }

    private fun extractNumericParts(version: String): List<Int> {
        val clean = version.trim().removePrefix("v").removePrefix("V")
        val core = clean.substringBefore("-")
        return core.split(".")
            .mapNotNull { it.filter(Char::isDigit).toIntOrNull() }
    }

    fun showUpdateNotification(context: Context, info: ReleaseUpdateInfo) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_UPDATES,
                "PureShield Updates",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Notifications when a new PureShield release is available on GitHub"
            }
            manager.createNotificationChannel(channel)
        }

        val targetUrl = info.apkDownloadUrl ?: info.htmlUrl
        val openIntent = Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID_UPDATE,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val isArabic = context.resources.configuration.locales[0].language.startsWith("ar")
        val title = if (isArabic) {
            "تحديث جديد متاح (${info.tagName})"
        } else {
            "New Update Available (${info.tagName})"
        }
        val text = if (isArabic) {
            "اضغط لتحميل أحدث نسخة من درع الحماية من GitHub."
        } else {
            "Tap to download the latest PureShield release from GitHub."
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_UPDATES)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle(title)
            .setContentText(text)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .build()

        runCatching { manager.notify(NOTIFICATION_ID_UPDATE, notification) }
    }

    /**
     * Downloads the release APK into app cache/updates/ while reporting progress (0..100).
     * Handles HTTP redirects from GitHub Releases to CDN asset storage.
     */
    suspend fun downloadApk(
        context: Context,
        info: ReleaseUpdateInfo,
        onProgress: (Int) -> Unit
    ): File? = withContext(Dispatchers.IO) {
        val downloadUrl = info.apkDownloadUrl ?: return@withContext null
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        // Clean old downloaded APKs to save space
        updatesDir.listFiles()?.forEach { runCatching { it.delete() } }

        val targetFile = File(updatesDir, "PureShield-${info.tagName}.apk")
        var currentUrl = downloadUrl
        var connection: HttpURLConnection? = null

        try {
            // Follow up to 5 redirects manually (handles cross-protocol/host GitHub redirects)
            for (i in 0 until 5) {
                val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = true
                    connectTimeout = 15000
                    readTimeout = 30000
                    setRequestProperty("User-Agent", "PureShield-Android")
                }
                val code = conn.responseCode
                if (code in 300..399) {
                    val location = conn.getHeaderField("Location") ?: return@withContext null
                    conn.disconnect()
                    currentUrl = location
                    continue
                }
                if (code != HttpURLConnection.HTTP_OK) {
                    conn.disconnect()
                    return@withContext null
                }
                connection = conn
                break
            }

            val conn = connection ?: return@withContext null
            val totalBytes = conn.contentLengthLong
            var downloadedBytes = 0L
            var lastPercent = -1

            conn.inputStream.use { input ->
                FileOutputStream(targetFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloadedBytes += read
                        if (totalBytes > 0L) {
                            val percent = ((downloadedBytes * 100L) / totalBytes).toInt().coerceIn(0, 100)
                            if (percent != lastPercent) {
                                lastPercent = percent
                                withContext(Dispatchers.Main) { onProgress(percent) }
                            }
                        }
                    }
                    output.flush()
                }
            }
            withContext(Dispatchers.Main) { onProgress(100) }
            targetFile
        } catch (_: Exception) {
            runCatching { targetFile.delete() }
            null
        } finally {
            connection?.disconnect()
        }
    }

    /**
     * Launches the Android package installer for the downloaded APK.
     * Returns true if the installer was launched, false if "Install unknown apps" permission is needed first.
     */
    fun installApk(context: Context, apkFile: File): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(intent) }
            return false
        }

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(installIntent)
            true
        }.getOrDefault(false)
    }
}
