package com.example.updater

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Receives DownloadManager completion broadcasts and forwards the downloaded APK
 * to [AppUpdateManager] to launch the system package installer automatically.
 */
class AppUpdateDownloadReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context?, intent: Intent?) {
    if (context == null || intent == null) return
    if (intent.action != DownloadManager.ACTION_DOWNLOAD_COMPLETE) return
    val downloadId = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
    if (downloadId <= 0L) return
    AppUpdateManager.handleDownloadComplete(context, downloadId)
  }
}
