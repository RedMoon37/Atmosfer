package com.example.ui.weather3d

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import android.os.Looper
import com.example.R
import com.example.data.model.HorizonStyle
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

/**
 * Loads and alpha-mattes the pre-bundled photorealistic panoramic horizon silhouettes once per
 * process off the UI thread so the first frame renders instantaneously with vector fallback
 * silhouettes and seamlessly upgrades to razor-sharp real photography as soon as decoding finishes.
 */
internal object HorizonBitmapCache {

  data class MattedHorizon(
    val bitmap: Bitmap,
    val contentTopFraction: Float, // first non-transparent row fraction (0..1)
  )

  private val cache = ConcurrentHashMap<Int, MattedHorizon>()
  private val failed = ConcurrentHashMap<Int, Boolean>()
  private val loading = ConcurrentHashMap<Int, Boolean>()
  private val loaderExecutor = Executors.newSingleThreadExecutor { runnable ->
    Thread(runnable, "AtmosferHorizonLoader").apply { isDaemon = true }
  }

  fun get(context: Context?, style: HorizonStyle, highRes: Boolean): MattedHorizon? {
    val ctx = context?.applicationContext ?: return null
    val resId =
      when (style) {
        HorizonStyle.MOUNTAINS, HorizonStyle.LAKE -> R.drawable.img_horizon_mountains_1798274067492
        HorizonStyle.FOREST -> R.drawable.img_horizon_forest_1798274065434
        HorizonStyle.CITY -> R.drawable.img_horizon_city_1798274068307
        HorizonStyle.ISTANBUL -> R.drawable.img_horizon_istanbul_1798274068701
        HorizonStyle.CASTLE -> R.drawable.img_horizon_castle_1798274069328
        else -> return null
      }
    cache[resId]?.let { existing ->
      if (!existing.bitmap.isRecycled) return existing
      cache.remove(resId)
    }
    if (failed[resId] == true) return null

    val floodFillSky = style == HorizonStyle.MOUNTAINS || style == HorizonStyle.LAKE
    // Never decode or flood-fill multi-megapixel bitmaps on the UI thread (avoids SurfaceSyncGroup timeouts).
    if (Looper.myLooper() == Looper.getMainLooper()) {
      if (loading.putIfAbsent(resId, true) == null) {
        loaderExecutor.execute {
          try {
            loadAndStore(ctx, resId, floodFillSky = floodFillSky, highRes = highRes)
          } finally {
            loading.remove(resId)
          }
        }
      }
      return null
    }

    return loadAndStore(ctx, resId, floodFillSky = floodFillSky, highRes = highRes)
  }

  private fun loadAndStore(
    ctx: Context,
    resId: Int,
    floodFillSky: Boolean,
    highRes: Boolean,
  ): MattedHorizon? {
    synchronized(this) {
      cache[resId]?.let { existing ->
        if (!existing.bitmap.isRecycled) return existing
      }
      if (failed[resId] == true) return null
      val loaded =
        try {
          decodeAndMatte(ctx, resId, floodFillSky = floodFillSky, highRes = highRes)
        } catch (_: Throwable) {
          null
        }
      if (loaded != null) {
        cache[resId] = loaded
      } else {
        failed[resId] = true
      }
      return loaded
    }
  }

  private fun decodeAndMatte(
    ctx: Context,
    resId: Int,
    floodFillSky: Boolean,
    highRes: Boolean,
  ): MattedHorizon? {
    // Check image dimensions first so we stay sharp on tablets while protecting low-RAM phones
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeResource(ctx.resources, resId, bounds)
    val maxTargetW = if (highRes) 1920 else 1280
    var sample = 1
    while (bounds.outWidth / sample > maxTargetW) {
      sample *= 2
    }
    val opts = BitmapFactory.Options().apply {
      inSampleSize = sample
      inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    val decoded = BitmapFactory.decodeResource(ctx.resources, resId, opts) ?: return null
    val w = decoded.width
    val h = decoded.height
    val pixels = IntArray(w * h)
    decoded.getPixels(pixels, 0, w, 0, 0, w, h)

    if (floodFillSky) {
      applyTopDownSkyFloodFill(pixels, w, h)
    } else {
      applyLuminanceSkyMatte(pixels, w, h)
    }

    // Find top-most visible pixel row so renderer positions the ridge consistently
    var topRow = h
    outer@ for (y in 0 until h) {
      val rowOffset = y * w
      for (x in 0 until w step 4) {
        if ((pixels[rowOffset + x] ushr 24) > 24) {
          topRow = y
          break@outer
        }
      }
    }
    val contentTop = (topRow.toFloat() / h.toFloat()).coerceIn(0.05f, 0.72f)

    // Crop away empty transparent sky above the silhouette to save RAM & draw faster
    val cropTop = (topRow - (h * 0.02f).toInt()).coerceIn(0, h - 1)
    val cropH = (h - cropTop).coerceAtLeast(1)
    val out = Bitmap.createBitmap(w, cropH, Bitmap.Config.ARGB_8888)
    out.setPixels(pixels, cropTop * w, w, 0, 0, w, cropH)
    if (decoded !== out && !decoded.isRecycled) {
      decoded.recycle()
    }
    return MattedHorizon(out, contentTop)
  }

  /**
   * Smooth luminance matte: removes solid pure-white sky even inside delicate pine needle gaps,
   * skyscraper cranes, mosque arches, and suspension bridge cables.
   */
  private fun applyLuminanceSkyMatte(pixels: IntArray, w: Int, h: Int) {
    val total = w * h
    for (i in 0 until total) {
      val c = pixels[i]
      val r = (c shr 16) and 0xFF
      val g = (c shr 8) and 0xFF
      val b = c and 0xFF
      val lum = (r * 299 + g * 587 + b * 114) / 1000
      val alpha =
        when {
          lum >= 242 -> 0
          lum <= 198 -> 255
          else -> (((242 - lum) * 255) / 44).coerceIn(0, 255)
        }
      // Subtle premultiplied edge darkening removes any faint white halo fringe
      pixels[i] =
        if (alpha == 0) {
          0
        } else if (alpha < 255) {
          val nr = ((r * alpha) / 255).coerceIn(0, 255)
          val ng = ((g * alpha) / 255).coerceIn(0, 255)
          val nb = ((b * alpha) / 255).coerceIn(0, 255)
          AndroidColor.argb(alpha, nr, ng, nb)
        } else {
          c or 0xFF000000.toInt()
        }
    }
  }

  /**
   * Top-down BFS flood-fill matte: strips the connected white sky cleanly while keeping
   * bright snow caps and glacier facets inside the mountain ridges 100% opaque.
   */
  private fun applyTopDownSkyFloodFill(pixels: IntArray, w: Int, h: Int) {
    val total = w * h
    val isSky = BooleanArray(total)
    val queue = IntArray(total)
    var head = 0
    var tail = 0

    fun isNearWhite(c: Int): Boolean {
      val r = (c shr 16) and 0xFF
      val g = (c shr 8) and 0xFF
      val b = c and 0xFF
      val minC = minOf(r, g, b)
      return minC >= 218
    }

    for (x in 0 until w) {
      if (isNearWhite(pixels[x])) {
        isSky[x] = true
        queue[tail++] = x
      }
    }

    while (head < tail) {
      val idx = queue[head++]
      val x = idx % w
      val y = idx / w
      if (x > 0) {
        val n = idx - 1
        if (!isSky[n] && isNearWhite(pixels[n])) {
          isSky[n] = true
          queue[tail++] = n
        }
      }
      if (x < w - 1) {
        val n = idx + 1
        if (!isSky[n] && isNearWhite(pixels[n])) {
          isSky[n] = true
          queue[tail++] = n
        }
      }
      if (y < h - 1) {
        val n = idx + w
        if (!isSky[n] && isNearWhite(pixels[n])) {
          isSky[n] = true
          queue[tail++] = n
        }
      }
      if (y > 0) {
        val n = idx - w
        if (!isSky[n] && isNearWhite(pixels[n])) {
          isSky[n] = true
          queue[tail++] = n
        }
      }
    }

    // Apply soft anti-aliased fringe along pixels touching removed sky
    for (y in 0 until h) {
      val row = y * w
      for (x in 0 until w) {
        val idx = row + x
        if (isSky[idx]) {
          pixels[idx] = 0
        } else {
          val touchesSky =
            (x > 0 && isSky[idx - 1]) ||
              (x < w - 1 && isSky[idx + 1]) ||
              (y > 0 && isSky[idx - w]) ||
              (y < h - 1 && isSky[idx + w])
          if (touchesSky) {
            val c = pixels[idx]
            val r = (c shr 16) and 0xFF
            val g = (c shr 8) and 0xFF
            val b = c and 0xFF
            val lum = (r * 299 + g * 587 + b * 114) / 1000
            if (lum > 155) {
              val alpha = (((240 - lum) * 255) / 85).coerceIn(48, 235)
              val nr = ((r * alpha) / 255).coerceIn(0, 255)
              val ng = ((g * alpha) / 255).coerceIn(0, 255)
              val nb = ((b * alpha) / 255).coerceIn(0, 255)
              pixels[idx] = AndroidColor.argb(alpha, nr, ng, nb)
            }
          }
        }
      }
    }
  }
}
