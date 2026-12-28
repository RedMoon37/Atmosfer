package com.example.data.remote

import com.example.BuildConfig
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

data class AppReleaseUpdate(
  val tagName: String,
  val releasePageUrl: String,
  val apkDownloadUrl: String? = null,
  val apkFileName: String? = null,
  val notes: String = "",
)

/**
 * Checks GitHub Releases for RedMoon37/Atmosfer over HTTPS with User-Agent: AtmosferApp
 * and extracts both the release page URL and the first HTTPS .apk asset download URL.
 */
object GitHubUpdateChecker {
  const val DEFAULT_RELEASE_URL = "https://api.github.com/repos/RedMoon37/Atmosfer/releases/latest"
  const val USER_AGENT = "AtmosferApp"

  private val client: OkHttpClient by lazy {
    OkHttpClient.Builder()
      .connectTimeout(6, TimeUnit.SECONDS)
      .readTimeout(8, TimeUnit.SECONDS)
      .followRedirects(true)
      .build()
  }

  suspend fun checkForUpdate(
    endpointUrl: String = DEFAULT_RELEASE_URL,
    currentVersionName: String = BuildConfig.VERSION_NAME,
  ): AppReleaseUpdate? = withContext(Dispatchers.IO) {
    if (!endpointUrl.startsWith("https://")) return@withContext null
    runCatching {
      val request = Request.Builder()
        .url(endpointUrl)
        .header("User-Agent", USER_AGENT)
        .header("Accept", "application/vnd.github+json")
        .build()
      client.newCall(request).execute().use { response ->
        if (!response.isSuccessful) return@use null
        val contentType = response.header("Content-Type").orEmpty()
        if (contentType.contains("text/html", ignoreCase = true)) return@use null
        val raw = response.body?.string() ?: return@use null
        if (raw.length > 262_144) return@use null
        parseReleaseJson(raw, currentVersionName, fallbackPageUrl = endpointUrl)
      }
    }.getOrNull()
  }

  fun parseReleaseJson(
    rawJson: String,
    currentVersionName: String,
    fallbackPageUrl: String = DEFAULT_RELEASE_URL,
  ): AppReleaseUpdate? {
    val trimmed = rawJson.trimStart()
    if (!trimmed.startsWith("{")) return null
    return runCatching {
      val obj = JSONObject(trimmed)
      val tag = obj.optString("tag_name").trim()
      if (tag.isEmpty()) return@runCatching null

      if (normalizeVersion(tag).equals(normalizeVersion(currentVersionName), ignoreCase = true)) {
        return@runCatching null
      }

      val htmlUrl = obj.optString("html_url").trim()
      val targetUrl =
        when {
          htmlUrl.startsWith("https://") -> htmlUrl
          fallbackPageUrl.startsWith("https://") -> fallbackPageUrl
          else -> DEFAULT_RELEASE_URL
        }

      var apkUrl: String? = null
      var apkName: String? = null
      val assets = obj.optJSONArray("assets")
      if (assets != null) {
        for (i in 0 until assets.length()) {
          val asset = assets.optJSONObject(i) ?: continue
          val name = asset.optString("name").trim()
          val dlUrl = asset.optString("browser_download_url").trim()
          val isApk = name.endsWith(".apk", ignoreCase = true) || dlUrl.endsWith(".apk", ignoreCase = true)
          if (isApk && dlUrl.startsWith("https://")) {
            apkUrl = dlUrl
            apkName = name.takeIf { it.isNotBlank() }
            break
          }
        }
      }

      val notes = obj.optString("body").trim().take(240)
      AppReleaseUpdate(
        tagName = tag,
        releasePageUrl = targetUrl,
        apkDownloadUrl = apkUrl,
        apkFileName = apkName,
        notes = notes,
      )
    }.getOrNull()
  }

  fun sanitizeTagForFileName(tagName: String): String =
    tagName.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(40).ifBlank { "latest" }

  private fun normalizeVersion(raw: String): String =
    raw.trim().removePrefix("v").removePrefix("V").trim()
}
