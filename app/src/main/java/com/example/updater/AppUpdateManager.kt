package com.example.updater

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.data.remote.GitHubUpdateChecker
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Handles silent background APK downloads from GitHub Releases via DownloadManager
 * and opens the Android system package installer automatically upon completion.
 */
object AppUpdateManager {
  private const val PREFS_NAME = "atmosfer_updater"
  private const val KEY_DOWNLOAD_ID = "download_id"
  private const val KEY_TARGET_TAG = "target_tag"
  private const val KEY_TARGET_FILE = "target_file"
  private const val KEY_PENDING_INSTALL_PATH = "pending_install_path"
  private const val KEY_WAITING_FOR_INSTALL_PERM = "waiting_for_install_perm"
  private const val APK_MIME_TYPE = "application/vnd.android.package-archive"

  suspend fun checkAndStartSilentUpdate(context: Context) = withContext(Dispatchers.IO) {
    val appCtx = context.applicationContext
    val update = GitHubUpdateChecker.checkForUpdate() ?: return@withContext
    val apkUrl = update.apkDownloadUrl ?: return@withContext
    if (!apkUrl.startsWith("https://")) return@withContext

    val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val existingTag = prefs.getString(KEY_TARGET_TAG, null)
    val existingDownloadId = prefs.getLong(KEY_DOWNLOAD_ID, -1L)
    val downloadManager = appCtx.getSystemService(DownloadManager::class.java) ?: return@withContext

    // If the same tag is already downloading or finished waiting for permission, avoid duplicate downloads
    if (existingTag == update.tagName && existingDownloadId > 0L) {
      val status = queryDownloadStatus(downloadManager, existingDownloadId)
      if (status == DownloadManager.STATUS_RUNNING || status == DownloadManager.STATUS_PENDING) {
        return@withContext
      }
      val pendingPath = prefs.getString(KEY_PENDING_INSTALL_PATH, null)
      if (status == DownloadManager.STATUS_SUCCESSFUL && !pendingPath.isNullOrBlank()) {
        val file = File(pendingPath)
        if (file.exists() && isInsideUpdatesDir(appCtx, file)) {
          launchInstallerOrRequestPermission(appCtx, file)
          return@withContext
        }
      }
    }

    val downloadsDir = appCtx.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: return@withContext
    if (!downloadsDir.exists()) downloadsDir.mkdirs()

    val safeTag = GitHubUpdateChecker.sanitizeTagForFileName(update.tagName)
    val fileName = "atmosfer-update-$safeTag.apk"
    val targetFile = File(downloadsDir, fileName)
    if (targetFile.exists()) {
      targetFile.delete()
    }

    val request = DownloadManager.Request(Uri.parse(apkUrl)).apply {
      addRequestHeader("User-Agent", GitHubUpdateChecker.USER_AGENT)
      setMimeType(APK_MIME_TYPE)
      setTitle("Atmosfer $safeTag")
      setAllowedOverMetered(true)
      setAllowedOverRoaming(true)
      setDestinationInExternalFilesDir(appCtx, Environment.DIRECTORY_DOWNLOADS, fileName)
      runCatching {
        setNotificationVisibility(DownloadManager.Request.VISIBILITY_HIDDEN)
      }.onFailure {
        setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE)
      }
    }

    val downloadId = runCatching { downloadManager.enqueue(request) }.getOrNull() ?: return@withContext
    prefs.edit()
      .putLong(KEY_DOWNLOAD_ID, downloadId)
      .putString(KEY_TARGET_TAG, update.tagName)
      .putString(KEY_TARGET_FILE, targetFile.absolutePath)
      .putString(KEY_PENDING_INSTALL_PATH, null)
      .putBoolean(KEY_WAITING_FOR_INSTALL_PERM, false)
      .apply()
  }

  fun handleDownloadComplete(context: Context, completedDownloadId: Long) {
    if (completedDownloadId <= 0L) return
    val appCtx = context.applicationContext
    val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val expectedId = prefs.getLong(KEY_DOWNLOAD_ID, -1L)
    if (expectedId != completedDownloadId) return

    val downloadManager = appCtx.getSystemService(DownloadManager::class.java) ?: return
    val status = queryDownloadStatus(downloadManager, completedDownloadId)
    if (status != DownloadManager.STATUS_SUCCESSFUL) return

    val targetPath = prefs.getString(KEY_TARGET_FILE, null) ?: return
    val apkFile = File(targetPath)
    if (!apkFile.exists() || !isInsideUpdatesDir(appCtx, apkFile)) return

    prefs.edit()
      .putString(KEY_PENDING_INSTALL_PATH, apkFile.absolutePath)
      .apply()

    launchInstallerOrRequestPermission(appCtx, apkFile)
  }

  /**
   * Called from MainActivity.onResume() so that if the user just enabled
   * "Install unknown apps" in Settings, the pending APK installer launches automatically.
   */
  fun resumePendingInstallIfPermitted(context: Context) {
    val appCtx = context.applicationContext
    val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    if (!prefs.getBoolean(KEY_WAITING_FOR_INSTALL_PERM, false)) return
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !appCtx.packageManager.canRequestPackageInstalls()) {
      return
    }
    val pendingPath = prefs.getString(KEY_PENDING_INSTALL_PATH, null) ?: return
    val apkFile = File(pendingPath)
    if (!apkFile.exists() || !isInsideUpdatesDir(appCtx, apkFile)) {
      prefs.edit().putBoolean(KEY_WAITING_FOR_INSTALL_PERM, false).apply()
      return
    }
    prefs.edit().putBoolean(KEY_WAITING_FOR_INSTALL_PERM, false).apply()
    openSystemApkInstaller(appCtx, apkFile)
  }

  private fun launchInstallerOrRequestPermission(context: Context, apkFile: File) {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
      prefs.edit().putBoolean(KEY_WAITING_FOR_INSTALL_PERM, true).apply()
      val settingsIntent = Intent(
        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
        Uri.parse("package:${context.packageName}"),
      ).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
      runCatching { context.startActivity(settingsIntent) }
      return
    }
    prefs.edit().putBoolean(KEY_WAITING_FOR_INSTALL_PERM, false).apply()
    openSystemApkInstaller(context, apkFile)
  }

  private fun openSystemApkInstaller(context: Context, apkFile: File) {
    runCatching {
      val authority = "${context.packageName}.fileprovider"
      val contentUri = FileProvider.getUriForFile(context, authority, apkFile)
      val installIntent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(contentUri, APK_MIME_TYPE)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
      context.startActivity(installIntent)
    }
  }

  private fun queryDownloadStatus(downloadManager: DownloadManager, downloadId: Long): Int {
    return runCatching {
      val query = DownloadManager.Query().setFilterById(downloadId)
      downloadManager.query(query)?.use { cursor ->
        if (cursor.moveToFirst()) {
          val col = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS)
          if (col >= 0) cursor.getInt(col) else -1
        } else {
          -1
        }
      } ?: -1
    }.getOrDefault(-1)
  }

  private fun isInsideUpdatesDir(context: Context, file: File): Boolean {
    val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: return false
    return runCatching {
      val dirPath = dir.canonicalPath
      val filePath = file.canonicalPath
      filePath.startsWith(dirPath + File.separator)
    }.getOrDefault(false)
  }
}
