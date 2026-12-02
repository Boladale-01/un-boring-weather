package com.unboring.weather.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.unboring.weather.BuildConfig
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

data class AppReleaseInfo(
  val tagName: String,
  val notes: String,
  val apkDownloadUrl: String,
  val htmlUrl: String
)

/**
 * Tsukiyomi-style GitHub Releases auto-updater:
 * checks Boladale-01/un-boring-weather, streams APK to externalCacheDir with live progress,
 * supports skipping versions, and launches Android package installer via FileProvider.
 */
class AppUpdater(private val context: Context) {

  companion object {
    const val GITHUB_OWNER = "Boladale-01"
    const val GITHUB_REPO = "un-boring-weather"
    private const val PREFS = "unboring_updater"
    private const val KEY_SKIPPED = "skipped_version"
  }

  private val json = Json { ignoreUnknownKeys = true }
  private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
  private val updateFile: File
    get() = File(context.externalCacheDir ?: context.cacheDir, "update.apk")

  suspend fun checkForUpdate(forceCheck: Boolean = false): AppReleaseInfo? = withContext(Dispatchers.IO) {
    try {
      val url = "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"
      val conn = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 8000
        readTimeout = 8000
        setRequestProperty("Accept", "application/vnd.github+json")
      }
      if (conn.responseCode !in 200..299) return@withContext null
      val body = conn.inputStream.bufferedReader().use { it.readText() }
      val root = json.parseToJsonElement(body).jsonObject
      val tag = root["tag_name"]?.jsonPrimitive?.content ?: return@withContext null
      val cleanRemote = tag.removePrefix("v").trim()
      if (!isNewerVersion(cleanRemote, BuildConfig.VERSION_NAME)) return@withContext null

      if (!forceCheck && prefs.getString(KEY_SKIPPED, null) == tag) {
        return@withContext null
      }

      val htmlUrl = root["html_url"]?.jsonPrimitive?.content
        ?: "https://github.com/$GITHUB_OWNER/$GITHUB_REPO/releases"
      val notes = root["body"]?.jsonPrimitive?.content?.ifBlank { "New build available on GitHub." }
        ?: "New build available on GitHub."
      val assets = root["assets"]?.jsonArray
      val apkUrl = assets?.firstOrNull {
        it.jsonObject["name"]?.jsonPrimitive?.content?.endsWith(".apk", ignoreCase = true) == true
      }?.jsonObject?.get("browser_download_url")?.jsonPrimitive?.content ?: htmlUrl

      AppReleaseInfo(tagName = tag, notes = notes, apkDownloadUrl = apkUrl, htmlUrl = htmlUrl)
    } catch (_: Exception) {
      null
    }
  }

  fun skipVersion(tagName: String) {
    prefs.edit().putString(KEY_SKIPPED, tagName).apply()
  }

  suspend fun downloadApkWithProgress(
    apkUrl: String,
    onProgress: (Int) -> Unit
  ): Result<Unit> = withContext(Dispatchers.IO) {
    try {
      if (!apkUrl.endsWith(".apk", ignoreCase = true)) {
        val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse(apkUrl)).apply {
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(browserIntent)
        return@withContext Result.success(Unit)
      }

      val conn = (URL(apkUrl).openConnection() as HttpURLConnection).apply {
        instanceFollowRedirects = true
        connectTimeout = 15000
        readTimeout = 30000
      }
      val totalBytes = conn.contentLengthLong.coerceAtLeast(1L)
      var downloaded = 0L
      var lastPct = -1

      conn.inputStream.use { input ->
        FileOutputStream(updateFile).use { output ->
          val buf = ByteArray(16 * 1024)
          while (true) {
            val read = input.read(buf)
            if (read <= 0) break
            output.write(buf, 0, read)
            downloaded += read
            val pct = ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
            if (pct != lastPct) {
              lastPct = pct
              onProgress(pct)
            }
          }
        }
      }
      onProgress(100)
      Result.success(Unit)
    } catch (e: Exception) {
      updateFile.delete()
      Result.failure(e)
    }
  }

  fun installDownloadedApk() {
    val uri = FileProvider.getUriForFile(
      context,
      "${context.packageName}.fileprovider",
      updateFile
    )
    val installIntent = Intent(Intent.ACTION_VIEW).apply {
      setDataAndType(uri, "application/vnd.android.package-archive")
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(installIntent)
  }

  private fun isNewerVersion(remote: String, current: String): Boolean {
    val rParts = remote.split(".").map { it.toIntOrNull() ?: 0 }
    val cParts = current.split(".").map { it.toIntOrNull() ?: 0 }
    val maxLen = maxOf(rParts.size, cParts.size)
    for (i in 0 until maxLen) {
      val r = rParts.getOrElse(i) { 0 }
      val c = cParts.getOrElse(i) { 0 }
      if (r != c) return r > c
    }
    return false
  }
}
