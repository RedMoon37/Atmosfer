package com.example.wallpaper

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Stores an optional user-selected wallpaper image (obtained via the zero-permission
 * Android Photo Picker) in app-internal storage so the Live Wallpaper can render
 * smooth 60fps 3D weather directly over the user's own photo.
 */
object CustomWallpaperStorage {
  private const val FILE_NAME = "custom_wallpaper_bg.jpg"
  private const val MAX_DIM = 1920

  private fun targetFile(context: Context): File = File(context.filesDir, FILE_NAME)

  fun hasCustomBackdrop(context: Context): Boolean = targetFile(context).exists()

  fun getLastModified(context: Context): Long {
    val f = targetFile(context)
    return if (f.exists()) f.lastModified() else 0L
  }

  suspend fun saveFromUri(context: Context, uri: Uri): Boolean = withContext(Dispatchers.IO) {
    try {
      val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      context.contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, bounds)
      }
      if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext false

      var sample = 1
      while (bounds.outWidth / sample > MAX_DIM || bounds.outHeight / sample > MAX_DIM) {
        sample *= 2
      }
      val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
      val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, decodeOpts)
      } ?: return@withContext false

      val outFile = targetFile(context)
      FileOutputStream(outFile).use { fos ->
        decoded.compress(Bitmap.CompressFormat.JPEG, 88, fos)
      }
      decoded.recycle()
      true
    } catch (_: Throwable) {
      false
    }
  }

  fun loadBitmap(context: Context): Bitmap? {
    val f = targetFile(context)
    if (!f.exists()) return null
    return try {
      BitmapFactory.decodeFile(f.absolutePath)
    } catch (_: Throwable) {
      null
    }
  }

  fun clear(context: Context) {
    val f = targetFile(context)
    if (f.exists()) f.delete()
  }
}
