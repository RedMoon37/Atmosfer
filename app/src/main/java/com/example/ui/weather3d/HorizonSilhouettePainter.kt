package com.example.ui.weather3d

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import com.example.data.model.HorizonStyle
import com.example.data.model.TimeOfDayPhase
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Photorealistic multi-layer atmospheric horizon silhouettes combining pre-bundled
 * panoramic photography mattes (Mountains, Alpine Lake reflection, Pine Forest,
 * Metropolitan Skyline, Istanbul Bosphorus, Medieval Castle) with aerial haze,
 * rim lighting, dynamic night beacons, reflections, and seamless mirror overdraw
 * so even 200% gyroscope parallax on tablets never reveals canvas edges.
 */
internal class HorizonSilhouettePainter {

  private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
  private val reflectPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
  private val srcStrip = Rect()
  private val dstStrip = RectF()
  private val tintMatrix = ColorMatrix()
  private var lastTintKey: String = ""

  private data class CityTower(
    val xFrac: Float,
    val wFrac: Float,
    val hFrac: Float,
    val roofType: Int, // 0=flat, 1=stepped, 2=spire, 3=angled, 4=domed
    val hasBeacon: Boolean,
    val seed: Int,
  )

  private data class ConiferTree(
    val xFrac: Float,
    val hFrac: Float,
    val wFactor: Float,
    val lean: Float,
    val tierCount: Int,
    val layer: Int, // 0=far hazy, 1=near crisp
    val seed: Int,
  )

  private data class VillageHouse(
    val xFrac: Float,
    val wFrac: Float,
    val hFrac: Float,
    val roofPitch: Float,
    val hasChimney: Boolean,
    val seed: Int,
  )

  private val farBuildings: List<CityTower> = generateSkyline(seed = 3109, minW = 0.040f, maxW = 0.080f, peakMult = 1.15f)
  private val nearBuildings: List<CityTower> = generateSkyline(seed = 4207, minW = 0.036f, maxW = 0.072f, peakMult = 0.96f)

  private val forestTrees: List<ConiferTree> = run {
    val r = Random(5150)
    val list = mutableListOf<ConiferTree>()
    for (i in 0 until 42) {
      val frac = -0.36f + (i.toFloat() / 41f) * 1.72f + (r.nextFloat() - 0.5f) * 0.022f
      list.add(
        ConiferTree(
          xFrac = frac,
          hFrac = 0.034f + r.nextFloat() * 0.038f,
          wFactor = 0.42f + r.nextFloat() * 0.16f,
          lean = (r.nextFloat() - 0.5f) * 0.06f,
          tierCount = 3 + r.nextInt(3),
          layer = 0,
          seed = 100 + i * 17,
        ),
      )
    }
    for (i in 0 until 38) {
      val frac = -0.36f + (i.toFloat() / 37f) * 1.72f + (r.nextFloat() - 0.5f) * 0.028f
      list.add(
        ConiferTree(
          xFrac = frac,
          hFrac = 0.052f + r.nextFloat() * 0.054f,
          wFactor = 0.46f + r.nextFloat() * 0.18f,
          lean = (r.nextFloat() - 0.5f) * 0.08f,
          tierCount = 4 + r.nextInt(2),
          layer = 1,
          seed = 900 + i * 23,
        ),
      )
    }
    list
  }

  private val villageHouses: List<VillageHouse> = run {
    val r = Random(7741)
    listOf(
      VillageHouse(-0.18f, 0.062f, 0.034f, 0.55f, true, 11),
      VillageHouse(-0.08f, 0.052f, 0.028f, 0.48f, false, 19),
      VillageHouse(0.06f, 0.072f, 0.038f, 0.58f, true, 23),
      VillageHouse(0.15f, 0.054f, 0.031f, 0.52f, false, 31),
      VillageHouse(0.24f, 0.066f, 0.036f, 0.50f, true, 41),
      VillageHouse(0.56f, 0.060f, 0.034f, 0.56f, false, 53),
      VillageHouse(0.64f, 0.078f, 0.041f, 0.54f, true, 67),
      VillageHouse(0.75f, 0.056f, 0.030f, 0.48f, false, 71),
      VillageHouse(0.84f, 0.068f, 0.036f, 0.55f, true, 83),
      VillageHouse(1.04f, 0.064f, 0.035f, 0.52f, false, 97),
      VillageHouse(1.14f, 0.058f, 0.032f, 0.50f, true, 109),
    ).map { h -> h.copy(roofPitch = h.roofPitch + (r.nextFloat() - 0.5f) * 0.06f) }
  }

  private val path = Path()
  private val rect = RectF()
  private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
  private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.STROKE
    strokeCap = Paint.Cap.ROUND
    strokeJoin = Paint.Join.ROUND
  }
  private val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG)

  private fun generateSkyline(seed: Int, minW: Float, maxW: Float, peakMult: Float): List<CityTower> {
    val r = Random(seed)
    val list = mutableListOf<CityTower>()
    var cursor = -0.38f
    var i = 0
    while (cursor < 1.38f) {
      val w = minW + r.nextFloat() * (maxW - minW)
      val centerDist = abs(cursor + w * 0.5f - 0.5f)
      val cluster = (1.0f - centerDist * 0.75f).coerceIn(0.42f, 1.0f)
      val h = (0.042f + r.nextFloat() * 0.095f) * cluster * peakMult
      val roofType = when {
        h > 0.105f && r.nextFloat() < 0.45f -> 2
        r.nextFloat() < 0.25f -> 1
        r.nextFloat() < 0.18f -> 3
        r.nextFloat() < 0.12f -> 4
        else -> 0
      }
      list.add(
        CityTower(
          xFrac = cursor,
          wFrac = w,
          hFrac = h,
          roofType = roofType,
          hasBeacon = (roofType == 2 || h > 0.115f) && r.nextFloat() < 0.75f,
          seed = seed + i * 37,
        ),
      )
      cursor += w * (0.82f + r.nextFloat() * 0.20f)
      i++
    }
    return list
  }

  fun draw(
    canvas: Canvas,
    w: Float,
    h: Float,
    style: HorizonStyle,
    phase: TimeOfDayPhase,
    timeSeconds: Float,
    parallaxX: Float,
    parallaxY: Float,
    amoledNight: Boolean,
    showMoon: Boolean,
    context: Context? = null,
  ) {
    if (style == HorizonStyle.NONE) return
    val isNight = phase.isNightLike
    val isWarm = phase == TimeOfDayPhase.GOLDEN_HOUR || phase == TimeOfDayPhase.DAWN
    val shiftFar = parallaxX * w * 0.048f
    val shiftBack = parallaxX * w * 0.088f
    val shiftMid = parallaxX * w * 0.126f
    val shiftFront = parallaxX * w * 0.165f
    val shiftY = parallaxY * h * 0.040f

    paint.shader = null
    strokePaint.shader = null
    accentPaint.shader = null

    val highRes = maxOf(w, h) >= 1200f
    val matted = HorizonBitmapCache.get(context, style, highRes)
    if (matted != null) {
      drawPhotorealisticHorizon(
        canvas = canvas,
        w = w,
        h = h,
        style = style,
        matted = matted,
        shiftBack = shiftBack,
        shiftFront = shiftFront,
        shiftY = shiftY,
        isNight = isNight,
        isWarm = isWarm,
        timeSeconds = timeSeconds,
        amoledNight = amoledNight,
        showMoon = showMoon,
      )
      return
    }

    when (style) {
      HorizonStyle.MOUNTAINS -> drawMountains(canvas, w, h, shiftFar, shiftBack, shiftFront, shiftY, isNight, isWarm, amoledNight)
      HorizonStyle.FOREST -> drawForest(canvas, w, h, shiftFar, shiftBack, shiftFront, shiftY, timeSeconds, isNight, isWarm, amoledNight)
      HorizonStyle.CITY -> drawCity(canvas, w, h, shiftBack, shiftFront, shiftY, isNight, isWarm, timeSeconds, amoledNight)
      HorizonStyle.SEA -> drawSea(canvas, w, h, shiftBack, shiftFront, shiftY, isNight, isWarm, timeSeconds, amoledNight, showMoon)
      HorizonStyle.ISTANBUL -> drawIstanbul(canvas, w, h, shiftFar, shiftBack, shiftMid, shiftFront, shiftY, isNight, isWarm, timeSeconds, amoledNight, showMoon)
      HorizonStyle.LAKE -> drawLake(canvas, w, h, shiftFar, shiftBack, shiftFront, shiftY, isNight, isWarm, timeSeconds, amoledNight, showMoon)
      HorizonStyle.DESERT -> drawDesert(canvas, w, h, shiftFar, shiftMid, shiftFront, shiftY, isNight, isWarm, amoledNight)
      HorizonStyle.VILLAGE -> drawVillage(canvas, w, h, shiftFar, shiftBack, shiftFront, shiftY, timeSeconds, isNight, isWarm, amoledNight)
      HorizonStyle.CASTLE -> drawCastle(canvas, w, h, shiftFar, shiftBack, shiftFront, shiftY, timeSeconds, isNight, isWarm, amoledNight)
      HorizonStyle.NONE -> Unit
    }
  }

  private fun updateAtmosphericTint(isNight: Boolean, isWarm: Boolean, amoledNight: Boolean) {
    val key = "${isNight}_${isWarm}_$amoledNight"
    if (key == lastTintKey) return
    lastTintKey = key
    val m =
      when {
        amoledNight && isNight -> floatArrayOf(
          0.32f, 0f, 0f, 0f, 0f,
          0f, 0.36f, 0f, 0f, 1f,
          0f, 0f, 0.48f, 0f, 4f,
          0f, 0f, 0f, 1f, 0f,
        )
        isNight -> floatArrayOf(
          0.62f, 0f, 0f, 0f, 4f,
          0f, 0.72f, 0f, 0f, 8f,
          0f, 0f, 0.96f, 0f, 20f,
          0f, 0f, 0f, 1f, 0f,
        )
        isWarm -> floatArrayOf(
          0.95f, 0f, 0f, 0f, 18f,
          0f, 0.70f, 0f, 0f, 8f,
          0f, 0f, 0.66f, 0f, 10f,
          0f, 0f, 0f, 1f, 0f,
        )
        else -> floatArrayOf(
          0.78f, 0f, 0f, 0f, 10f,
          0f, 0.88f, 0f, 0f, 20f,
          0f, 0f, 1.02f, 0f, 34f,
          0f, 0f, 0f, 1f, 0f,
        )
      }
    tintMatrix.set(m)
    bitmapPaint.colorFilter = ColorMatrixColorFilter(tintMatrix)
    reflectPaint.colorFilter = ColorMatrixColorFilter(tintMatrix)
  }

  private fun drawMirroredHorizontalBitmap(
    canvas: Canvas,
    bmp: Bitmap,
    drawW: Float,
    topY: Float,
    bottomY: Float,
    centerOffsetX: Float,
    screenW: Float,
    paintToUse: Paint,
  ) {
    val startX = (screenW - drawW) * 0.5f + centerOffsetX
    srcStrip.set(0, 0, bmp.width, bmp.height)
    dstStrip.set(startX, topY, startX + drawW, bottomY)
    canvas.drawBitmap(bmp, srcStrip, dstStrip, paintToUse)

    // Seamlessly mirror left/right if high parallax or wide tablet exposes an edge
    if (startX > 0f) {
      canvas.save()
      canvas.translate(startX, 0f)
      canvas.scale(-1f, 1f)
      dstStrip.set(0f, topY, drawW, bottomY)
      canvas.drawBitmap(bmp, srcStrip, dstStrip, paintToUse)
      canvas.restore()
    }
    if (startX + drawW < screenW) {
      canvas.save()
      canvas.translate(startX + drawW, 0f)
      canvas.scale(-1f, 1f)
      dstStrip.set(-drawW, topY, 0f, bottomY)
      canvas.drawBitmap(bmp, srcStrip, dstStrip, paintToUse)
      canvas.restore()
    }
  }

  private fun drawPhotorealisticHorizon(
    canvas: Canvas,
    w: Float,
    h: Float,
    style: HorizonStyle,
    matted: HorizonBitmapCache.MattedHorizon,
    shiftBack: Float,
    shiftFront: Float,
    shiftY: Float,
    isNight: Boolean,
    isWarm: Boolean,
    timeSeconds: Float,
    amoledNight: Boolean,
    showMoon: Boolean,
  ) {
    val bmp = matted.bitmap
    val aspect = bmp.width.toFloat() / bmp.height.toFloat().coerceAtLeast(1f)
    val isLandscape = w > h * 1.05f
    val botY = h + h * 0.08f
    updateAtmosphericTint(isNight, isWarm, amoledNight)

    if (style == HorizonStyle.LAKE) {
      val shoreY = h * (if (isLandscape) 0.84f else 0.865f) + shiftY
      val peakH = h * (if (isLandscape) 0.24f else 0.16f)
      val drawW = maxOf(w * 1.24f, peakH * aspect)

      // Distant aerial haze behind alpine lake peaks
      drawMistBand(canvas, w, shoreY - peakH * 0.85f, shoreY + h * 0.02f, isNight, isWarm, amoledNight, alphaScale = 0.85f)

      // Upright photorealistic alpine mountain range above water line
      drawMirroredHorizontalBitmap(canvas, bmp, drawW, shoreY - peakH, shoreY + 2f, shiftBack, w, bitmapPaint)

      // Deep glassy lake water gradient
      val wTop = when {
        amoledNight && isNight -> AndroidColor.rgb(6, 12, 22)
        isNight -> AndroidColor.rgb(16, 32, 58)
        isWarm -> AndroidColor.argb(236, 88, 70, 96)
        else -> AndroidColor.argb(232, 28, 78, 120)
      }
      paint.shader = LinearGradient(0f, shoreY, 0f, botY, wTop, AndroidColor.rgb(2, 6, 14), Shader.TileMode.CLAMP)
      canvas.drawRect(-w * 0.42f, shoreY, w * 1.42f, botY, paint)
      paint.shader = null

      // Inverted mountain reflection with animated sinusoidal horizontal ripple strips
      val reflectH = (h - shoreY).coerceAtLeast(24f)
      val strips = 14
      val baseStartX = (w - drawW) * 0.5f + shiftBack
      val srcRowStep = (bmp.height.toFloat() / strips).coerceAtLeast(1f)
      val dstRowStep = reflectH / strips
      for (i in 0 until strips) {
        val t = i.toFloat() / strips
        val syTop = (bmp.height - (i + 1) * srcRowStep).toInt().coerceIn(0, bmp.height - 1)
        val syBot = (bmp.height - i * srcRowStep).toInt().coerceIn(syTop + 1, bmp.height)
        val rippleX = sin(timeSeconds * 1.8f + i * 0.85f) * w * (0.002f + t * 0.007f)
        val dyTop = shoreY + i * dstRowStep
        val dyBot = dyTop + dstRowStep + 0.8f
        reflectPaint.alpha = ((1f - t * 0.62f) * (if (isNight) 130f else 118f)).toInt().coerceIn(18, 145)
        canvas.save()
        canvas.translate(0f, dyTop + dyBot)
        canvas.scale(1f, -1f)
        srcStrip.set(0, syTop, bmp.width, syBot)
        dstStrip.set(baseStartX + rippleX, dyTop, baseStartX + drawW + rippleX, dyBot)
        canvas.drawBitmap(bmp, srcStrip, dstStrip, reflectPaint)
        canvas.restore()
      }

      // Shimmer lines & shoreline mist
      val sR = if (showMoon) 216 else 255
      val sG = if (showMoon) 232 else 230
      val sB = if (showMoon) 255 else 188
      for (i in 0 until 10) {
        val t = i / 9f
        val ry = shoreY + 4f + t * (h - shoreY) * 0.85f
        val ox = sin(timeSeconds * 1.2f + i * 1.15f) * w * 0.022f
        val halfLen = w * (0.045f + (i * 19 % 5) * 0.020f)
        val cx = w * ((0.16f + i * 0.17f) % 0.84f) + ox + shiftFront * 0.12f
        strokePaint.strokeWidth = 1.0f + t * 1.2f
        strokePaint.color = AndroidColor.argb((30 + (1f - t) * 48).toInt(), sR, sG, sB)
        canvas.drawLine(cx - halfLen, ry, cx + halfLen, ry, strokePaint)
      }
      drawMistBand(canvas, w, shoreY - h * 0.022f, shoreY + h * 0.026f, isNight, isWarm, amoledNight, alphaScale = 0.85f)
      return
    }

    // Standard full-bleed photorealistic horizon band
    val targetH =
      when (style) {
        HorizonStyle.MOUNTAINS -> h * (if (isLandscape) 0.30f else 0.21f)
        HorizonStyle.FOREST -> h * (if (isLandscape) 0.26f else 0.19f)
        HorizonStyle.CITY -> h * (if (isLandscape) 0.30f else 0.22f)
        HorizonStyle.ISTANBUL -> h * (if (isLandscape) 0.30f else 0.23f)
        HorizonStyle.CASTLE -> h * (if (isLandscape) 0.33f else 0.24f)
        else -> h * 0.22f
      }
    val drawW = maxOf(w * 1.24f, targetH * aspect)
    val baseY = h + h * 0.015f + shiftY
    val topY = baseY - targetH

    // Subtle atmospheric sky-glow dome behind skylines/mountains at dusk & night
    if (isNight || isWarm) {
      val glowRgb =
        when {
          isWarm -> Triple(252, 168, 96)
          style == HorizonStyle.CITY || style == HorizonStyle.ISTANBUL -> Triple(112, 148, 210)
          else -> Triple(82, 114, 168)
        }
      val glowA =
        when {
          amoledNight && isNight -> 28
          isNight -> 52
          else -> 64
        }
      paint.shader = RadialGradient(
        w * 0.50f + shiftBack * 0.25f,
        baseY - targetH * 0.22f,
        w * 0.72f,
        AndroidColor.argb(glowA, glowRgb.first, glowRgb.second, glowRgb.third),
        AndroidColor.TRANSPARENT,
        Shader.TileMode.CLAMP,
      )
      canvas.drawRect(-w * 0.35f, topY - targetH * 0.65f, w * 1.35f, baseY, paint)
      paint.shader = null
    }

    // Soft valley aerial mist right behind the real silhouette edge
    drawMistBand(canvas, w, topY - h * 0.025f, baseY - targetH * 0.18f, isNight, isWarm, amoledNight, alphaScale = 0.72f)

    // Draw razor-sharp photorealistic silhouette with seamless edge mirroring
    drawMirroredHorizontalBitmap(canvas, bmp, drawW, topY, baseY + 2f, shiftBack, w, bitmapPaint)

    // Subtle twinkling city / Istanbul night accents hovering cleanly over dark buildings
    if ((style == HorizonStyle.CITY || style == HorizonStyle.ISTANBUL) && (isNight || isWarm)) {
      val lightCount = if (style == HorizonStyle.CITY) 34 else 22
      val rSeed = Random(if (style == HorizonStyle.CITY) 2201 else 3307)
      for (i in 0 until lightCount) {
        val lx = w * (0.04f + rSeed.nextFloat() * 0.92f) + shiftBack
        val ly = baseY - targetH * (0.14f + rSeed.nextFloat() * 0.42f)
        val pulse = 0.60f + 0.40f * sin(timeSeconds * (1.2f + rSeed.nextFloat() * 1.5f) + i * 1.7f)
        val warm = rSeed.nextFloat() > 0.24f
        val alpha = ((if (isNight) 138 else 96) * pulse).toInt().coerceIn(20, 185)
        accentPaint.color =
          if (warm) AndroidColor.argb(alpha, 253, 224, 132)
          else AndroidColor.argb(alpha, 182, 226, 255)
        canvas.drawCircle(lx, ly, (h / 540f).coerceIn(1.1f, 2.4f), accentPaint)
      }
      // Gentle red blinking aviation beacons along tallest towers
      val beaconFracs = if (style == HorizonStyle.CITY) floatArrayOf(0.24f, 0.29f, 0.62f, 0.79f) else floatArrayOf(0.84f)
      beaconFracs.forEachIndexed { idx, bf ->
        val bx = w * bf + shiftBack
        val by = topY + targetH * (if (style == HorizonStyle.CITY) 0.08f else 0.32f)
        val bp = (0.4f + 0.6f * sin(timeSeconds * 3.0f + idx * 1.9f)).coerceIn(0.1f, 1f)
        accentPaint.color = AndroidColor.argb((120 * bp).toInt(), 248, 64, 64)
        canvas.drawCircle(bx, by, (h / 260f).coerceIn(2.0f, 4.2f), accentPaint)
        accentPaint.color = AndroidColor.argb((235 * bp).toInt(), 255, 168, 158)
        canvas.drawCircle(bx, by, (h / 540f).coerceIn(1.0f, 2.1f), accentPaint)
      }
    }

    // Soft bottom vignette anchor so silhouette melts seamlessly into device navigation bar / edge
    val anchorColor =
      when {
        amoledNight && isNight -> AndroidColor.BLACK
        isNight -> AndroidColor.rgb(2, 5, 12)
        else -> AndroidColor.argb(235, 6, 12, 22)
      }
    paint.shader = LinearGradient(
      0f,
      baseY - targetH * 0.22f,
      0f,
      botY,
      AndroidColor.TRANSPARENT,
      anchorColor,
      Shader.TileMode.CLAMP,
    )
    canvas.drawRect(-w * 0.42f, baseY - targetH * 0.22f, w * 1.42f, botY, paint)
    paint.shader = null
  }

  private fun drawMistBand(
    canvas: Canvas,
    w: Float,
    topY: Float,
    bottomY: Float,
    isNight: Boolean,
    isWarm: Boolean,
    amoledNight: Boolean,
    alphaScale: Float = 1f,
  ) {
    val rgb = when {
      amoledNight && isNight -> Triple(34, 48, 72)
      isNight -> Triple(76, 102, 146)
      isWarm -> Triple(252, 186, 134)
      else -> Triple(210, 228, 246)
    }
    val maxA = ((if (isNight) 44 else 68) * alphaScale).toInt().coerceIn(8, 120)
    paint.shader = LinearGradient(
      0f, topY, 0f, bottomY,
      intArrayOf(
        AndroidColor.TRANSPARENT,
        AndroidColor.argb(maxA, rgb.first, rgb.second, rgb.third),
        AndroidColor.TRANSPARENT,
      ),
      floatArrayOf(0f, 0.55f, 1f),
      Shader.TileMode.CLAMP,
    )
    canvas.drawRect(-w * 0.4f, topY, w * 1.4f, bottomY, paint)
    paint.shader = null
  }

  private fun drawMountains(
    canvas: Canvas,
    w: Float,
    h: Float,
    shiftFar: Float,
    shiftBack: Float,
    shiftFront: Float,
    shiftY: Float,
    isNight: Boolean,
    isWarm: Boolean,
    amoledNight: Boolean,
  ) {
    val botY = h + h * 0.08f

    // 1. Far misty alpine peaks
    val farPts = floatArrayOf(
      -0.36f, 0.01f, -0.22f, -0.048f, -0.08f, -0.012f, 0.05f, -0.078f,
      0.16f, -0.032f, 0.28f, -0.105f, 0.39f, -0.058f, 0.50f, -0.082f,
      0.62f, -0.025f, 0.75f, -0.098f, 0.87f, -0.040f, 1.02f, -0.074f,
      1.18f, -0.020f, 1.36f, 0.015f,
    )
    val farBase = h * 0.855f + shiftY * 0.65f
    buildPolylineMountain(path, w, h, farPts, farBase, shiftFar, botY)
    paint.shader = LinearGradient(
      0f, farBase - h * 0.11f, 0f, botY,
      when {
        amoledNight && isNight -> AndroidColor.rgb(20, 29, 46)
        isNight -> AndroidColor.rgb(38, 56, 88)
        isWarm -> AndroidColor.argb(200, 126, 98, 122)
        else -> AndroidColor.argb(190, 96, 126, 162)
      },
      when {
        amoledNight && isNight -> AndroidColor.rgb(6, 10, 18)
        isNight -> AndroidColor.rgb(16, 26, 46)
        isWarm -> AndroidColor.argb(225, 76, 62, 86)
        else -> AndroidColor.argb(220, 56, 82, 118)
      },
      Shader.TileMode.CLAMP,
    )
    canvas.drawPath(path, paint)
    paint.shader = null

    // Snow-cap lit facets on the tallest far alpine peaks
    drawMountainSnowCaps(canvas, w, h, farPts, farBase, shiftFar, isNight, isWarm)

    // Aerial haze veil between far and mid ridges
    drawMistBand(canvas, w, farBase - h * 0.045f, farBase + h * 0.055f, isNight, isWarm, amoledNight, alphaScale = 0.95f)

    // 2. Mid-range rugged mountain ridge
    val midPts = floatArrayOf(
      -0.36f, 0.02f, -0.20f, -0.056f, -0.04f, -0.018f, 0.11f, -0.072f,
      0.24f, -0.022f, 0.37f, -0.062f, 0.51f, -0.018f, 0.66f, -0.078f,
      0.81f, -0.028f, 0.96f, -0.068f, 1.12f, -0.022f, 1.28f, -0.055f, 1.38f, 0.02f,
    )
    val midBase = h * 0.892f + shiftY * 0.95f
    buildPolylineMountain(path, w, h, midPts, midBase, shiftBack, botY)
    paint.shader = LinearGradient(
      0f, midBase - h * 0.08f, 0f, botY,
      when {
        amoledNight && isNight -> AndroidColor.rgb(11, 16, 26)
        isNight -> AndroidColor.rgb(20, 32, 54)
        isWarm -> AndroidColor.argb(225, 76, 56, 72)
        else -> AndroidColor.argb(220, 48, 74, 106)
      },
      when {
        amoledNight && isNight -> AndroidColor.rgb(3, 5, 10)
        isNight -> AndroidColor.rgb(9, 16, 30)
        isWarm -> AndroidColor.argb(245, 36, 28, 42)
        else -> AndroidColor.argb(240, 26, 44, 68)
      },
      Shader.TileMode.CLAMP,
    )
    canvas.drawPath(path, paint)
    paint.shader = null

    drawMistBand(canvas, w, midBase - h * 0.028f, midBase + h * 0.055f, isNight, isWarm, amoledNight, alphaScale = 0.72f)

    // 3. Foreground dark rocky foothills with subtle rim light
    val nearPts = floatArrayOf(
      -0.36f, 0.018f, -0.16f, -0.045f, 0.02f, -0.010f, 0.19f, -0.052f,
      0.35f, -0.008f, 0.54f, -0.044f, 0.71f, -0.006f, 0.89f, -0.056f,
      1.07f, -0.014f, 1.24f, -0.042f, 1.38f, 0.022f,
    )
    val nearBase = h * 0.935f + shiftY * 1.25f
    buildPolylineMountain(path, w, h, nearPts, nearBase, shiftFront, botY)
    paint.shader = LinearGradient(
      0f, nearBase - h * 0.06f, 0f, botY,
      when {
        amoledNight && isNight -> AndroidColor.rgb(4, 6, 12)
        isNight -> AndroidColor.rgb(10, 16, 28)
        isWarm -> AndroidColor.argb(245, 34, 24, 34)
        else -> AndroidColor.argb(245, 22, 34, 52)
      },
      AndroidColor.rgb(2, 4, 8),
      Shader.TileMode.CLAMP,
    )
    canvas.drawPath(path, paint)
    paint.shader = null

    // Subtle ridge rim highlight
    strokePaint.strokeWidth = (h / 640f).coerceAtLeast(1.1f)
    strokePaint.color = when {
      isNight -> AndroidColor.argb(56, 148, 184, 232)
      isWarm -> AndroidColor.argb(85, 255, 200, 146)
      else -> AndroidColor.argb(72, 226, 240, 255)
    }
    path.reset()
    path.moveTo(nearPts[0] * w + shiftFront, nearBase + nearPts[1] * h)
    for (i in 2 until nearPts.size step 2) {
      path.lineTo(nearPts[i] * w + shiftFront, nearBase + nearPts[i + 1] * h)
    }
    canvas.drawPath(path, strokePaint)
  }

  private fun drawMountainSnowCaps(
    canvas: Canvas,
    w: Float,
    h: Float,
    pts: FloatArray,
    baseY: Float,
    shiftX: Float,
    isNight: Boolean,
    isWarm: Boolean,
  ) {
    val litColor = when {
      isNight -> AndroidColor.argb(76, 208, 226, 250)
      isWarm -> AndroidColor.argb(128, 255, 222, 186)
      else -> AndroidColor.argb(138, 244, 249, 255)
    }
    val shadeColor = when {
      isNight -> AndroidColor.argb(38, 110, 138, 178)
      isWarm -> AndroidColor.argb(65, 168, 132, 152)
      else -> AndroidColor.argb(72, 148, 178, 212)
    }
    for (i in 2 until pts.size - 2 step 2) {
      val prevY = pts[i - 1]
      val curY = pts[i + 1]
      val nextY = pts[i + 3]
      if (curY < prevY && curY < nextY && curY < -0.060f) {
        val px = pts[i] * w + shiftX
        val py = baseY + curY * h
        val lx = (pts[i] * 0.65f + pts[i - 2] * 0.35f) * w + shiftX
        val ly = baseY + (curY * 0.65f + prevY * 0.35f) * h
        val rx = (pts[i] * 0.65f + pts[i + 2] * 0.35f) * w + shiftX
        val ry = baseY + (curY * 0.65f + nextY * 0.35f) * h
        val midX = px + (rx - lx) * 0.08f
        val midY = (ly + ry) * 0.5f + h * 0.008f

        // Left lit snow slope
        path.reset()
        path.moveTo(px, py)
        path.lineTo(lx, ly)
        path.lineTo(midX, midY)
        path.close()
        paint.color = litColor
        canvas.drawPath(path, paint)

        // Right shadowed snow slope
        path.reset()
        path.moveTo(px, py)
        path.lineTo(midX, midY)
        path.lineTo(rx, ry)
        path.close()
        paint.color = shadeColor
        canvas.drawPath(path, paint)
      }
    }
  }

  private fun buildPolylineMountain(
    target: Path,
    w: Float,
    h: Float,
    pts: FloatArray,
    baseY: Float,
    shiftX: Float,
    botY: Float,
  ) {
    target.reset()
    target.moveTo(-w * 0.42f, botY)
    for (i in pts.indices step 2) {
      target.lineTo(pts[i] * w + shiftX, baseY + pts[i + 1] * h)
    }
    target.lineTo(w * 1.42f, botY)
    target.close()
  }

  private fun drawForest(
    canvas: Canvas,
    w: Float,
    h: Float,
    shiftFar: Float,
    shiftBack: Float,
    shiftFront: Float,
    shiftY: Float,
    timeSeconds: Float,
    isNight: Boolean,
    isWarm: Boolean,
    amoledNight: Boolean,
  ) {
    val botY = h + h * 0.08f

    // 1. Distant misty pine hillside
    val farGround = h * 0.865f + shiftY * 0.6f
    path.reset()
    path.moveTo(-w * 0.42f, botY)
    for (s in 0..24) {
      val fx = -0.40f + s * 0.075f
      val hy = farGround + sin(fx * 4.4f + 0.5f) * h * 0.024f + cos(fx * 8.1f) * h * 0.008f
      path.lineTo(fx * w + shiftFar, hy)
    }
    path.lineTo(w * 1.42f, botY)
    path.close()
    paint.shader = LinearGradient(
      0f, farGround - h * 0.03f, 0f, botY,
      when {
        amoledNight && isNight -> AndroidColor.rgb(12, 20, 26)
        isNight -> AndroidColor.rgb(24, 42, 52)
        isWarm -> AndroidColor.argb(200, 74, 68, 72)
        else -> AndroidColor.argb(200, 58, 92, 96)
      },
      when {
        amoledNight && isNight -> AndroidColor.rgb(4, 8, 12)
        isNight -> AndroidColor.rgb(10, 20, 28)
        else -> AndroidColor.argb(225, 32, 58, 62)
      },
      Shader.TileMode.CLAMP,
    )
    canvas.drawPath(path, paint)
    paint.shader = null

    // Drifting forest valley mist
    drawMistBand(canvas, w, farGround - h * 0.02f, farGround + h * 0.068f, isNight, isWarm, amoledNight, alphaScale = 0.9f)

    // 2. Far row of hazy conifer silhouettes
    val midGround = h * 0.896f + shiftY * 0.9f
    val farTreeColor = when {
      amoledNight && isNight -> AndroidColor.rgb(8, 15, 20)
      isNight -> AndroidColor.rgb(16, 30, 38)
      isWarm -> AndroidColor.argb(215, 44, 46, 50)
      else -> AndroidColor.argb(210, 34, 62, 64)
    }
    paint.color = farTreeColor
    path.reset()
    path.moveTo(-w * 0.42f, botY)
    for (s in 0..24) {
      val fx = -0.40f + s * 0.075f
      val hy = midGround + sin(fx * 5.2f + 1.8f) * h * 0.018f
      path.lineTo(fx * w + shiftBack, hy)
    }
    path.lineTo(w * 1.42f, botY)
    path.close()
    canvas.drawPath(path, paint)

    for (tree in forestTrees) {
      if (tree.layer != 0) continue
      val tx = tree.xFrac * w + shiftBack
      val baseY = midGround + sin(tree.xFrac * 5.2f + 1.8f) * h * 0.018f + h * 0.012f
      val sway = sin(timeSeconds * 0.85f + tree.seed) * 0.008f
      drawOrganicConifer(canvas, tx, baseY, tree.hFrac * h, tree.hFrac * h * tree.wFactor, tree.lean + sway, tree.tierCount, farTreeColor)
    }

    drawMistBand(canvas, w, midGround - h * 0.01f, midGround + h * 0.055f, isNight, isWarm, amoledNight, alphaScale = 0.65f)

    // 3. Crisp dark foreground pine forest
    val nearGround = h * 0.932f + shiftY * 1.2f
    val nearTreeColor = when {
      amoledNight && isNight -> AndroidColor.rgb(2, 5, 7)
      isNight -> AndroidColor.rgb(6, 14, 18)
      isWarm -> AndroidColor.argb(248, 18, 22, 24)
      else -> AndroidColor.argb(246, 14, 30, 28)
    }
    paint.color = nearTreeColor
    canvas.drawRect(-w * 0.42f, nearGround + h * 0.006f, w * 1.42f, botY, paint)

    for (tree in forestTrees) {
      if (tree.layer != 1) continue
      val tx = tree.xFrac * w + shiftFront
      val baseY = nearGround + sin(tree.xFrac * 4.1f) * h * 0.012f + h * 0.018f
      val sway = sin(timeSeconds * 1.05f + tree.seed * 0.7f) * 0.014f
      drawOrganicConifer(canvas, tx, baseY, tree.hFrac * h, tree.hFrac * h * tree.wFactor, tree.lean + sway, tree.tierCount, nearTreeColor)
    }
  }

  private fun drawOrganicConifer(
    canvas: Canvas,
    cx: Float,
    baseY: Float,
    treeH: Float,
    treeW: Float,
    lean: Float,
    tiers: Int,
    color: Int,
  ) {
    val tipX = cx + treeH * lean
    val tipY = baseY - treeH
    paint.color = color
    path.reset()
    path.moveTo(tipX, tipY)
    // Right jagged drooping boughs
    for (t in 1..tiers) {
      val frac = t.toFloat() / tiers
      val centerOffset = treeH * lean * (1f - frac)
      val boughY = tipY + treeH * (frac * 0.90f)
      val boughX = cx + centerOffset + treeW * (0.20f + frac * 0.36f)
      val notchY = boughY - treeH * 0.04f
      val notchX = cx + centerOffset + treeW * (0.09f + frac * 0.16f)
      path.lineTo(boughX, boughY)
      if (t < tiers) path.lineTo(notchX, notchY)
    }
    path.lineTo(cx + treeW * 0.08f, baseY + 2f)
    path.lineTo(cx - treeW * 0.08f, baseY + 2f)
    // Left jagged drooping boughs
    for (t in tiers downTo 1) {
      val frac = t.toFloat() / tiers
      val centerOffset = treeH * lean * (1f - frac)
      val boughY = tipY + treeH * (frac * 0.90f)
      val boughX = cx + centerOffset - treeW * (0.20f + frac * 0.36f)
      val notchY = boughY - treeH * 0.04f
      val notchX = cx + centerOffset - treeW * (0.09f + frac * 0.16f)
      path.lineTo(boughX, boughY)
      if (t > 1) path.lineTo(notchX, notchY)
    }
    path.close()
    canvas.drawPath(path, paint)
  }

  private fun drawCity(
    canvas: Canvas,
    w: Float,
    h: Float,
    shiftBack: Float,
    shiftFront: Float,
    shiftY: Float,
    isNight: Boolean,
    isWarm: Boolean,
    timeSeconds: Float,
    amoledNight: Boolean,
  ) {
    val horizonY = h * 0.946f + shiftY
    val botY = h + h * 0.08f

    // Subtle urban sky-glow light dome behind skyline at night / dusk
    if (isNight || isWarm) {
      val glowAlpha = when {
        amoledNight && isNight -> 34
        isNight -> 58
        else -> 68
      }
      val glowRgb = if (isNight) Triple(96, 132, 198) else Triple(252, 168, 96)
      paint.shader = RadialGradient(
        w * 0.50f + shiftBack * 0.35f,
        horizonY,
        w * 0.65f,
        AndroidColor.argb(glowAlpha, glowRgb.first, glowRgb.second, glowRgb.third),
        AndroidColor.TRANSPARENT,
        Shader.TileMode.CLAMP,
      )
      canvas.drawRect(-w * 0.3f, horizonY - h * 0.25f, w * 1.3f, horizonY + h * 0.05f, paint)
      paint.shader = null
    }

    // 1. Distant hazy skyscraper layer
    val backColor = when {
      amoledNight && isNight -> AndroidColor.rgb(9, 13, 22)
      isNight -> AndroidColor.rgb(18, 28, 46)
      isWarm -> AndroidColor.argb(190, 74, 58, 76)
      else -> AndroidColor.argb(175, 58, 78, 106)
    }
    paint.color = backColor
    farBuildings.forEach { b ->
      drawTowerSilhouette(canvas, b, w, h, horizonY, shiftBack, botY, backColor, drawSpire = b.roofType == 2)
    }

    drawMistBand(canvas, w, horizonY - h * 0.065f, horizonY + h * 0.015f, isNight, isWarm, amoledNight, alphaScale = 0.60f)

    // 2. Foreground detailed skyline with roof profiles, windows & aviation beacons
    val frontColor = when {
      amoledNight && isNight -> AndroidColor.rgb(2, 4, 9)
      isNight -> AndroidColor.rgb(7, 12, 22)
      isWarm -> AndroidColor.argb(242, 24, 22, 32)
      else -> AndroidColor.argb(240, 20, 30, 46)
    }
    paint.color = frontColor
    canvas.drawRect(-w * 0.42f, horizonY, w * 1.42f, botY, paint)

    nearBuildings.forEach { b ->
      val left = b.xFrac * w + shiftFront
      val bw = b.wFrac * w
      val bh = b.hFrac * h
      val top = horizonY - bh
      drawTowerSilhouette(canvas, b, w, h, horizonY, shiftFront, botY, frontColor, drawSpire = true)

      // Twinkling warm/cool window grid
      if (isNight || isWarm || (b.seed % 3 == 0)) {
        val cols = (bw / (w * 0.013f)).toInt().coerceIn(2, 5)
        val rows = (bh / (h * 0.013f)).toInt().coerceIn(2, 7)
        val padX = bw * 0.14f
        val stepX = (bw - padX * 2f) / cols
        val stepY = (bh - h * 0.010f) / rows
        val winW = (stepX * 0.50f).coerceAtLeast(1.6f)
        val winH = (stepY * 0.40f).coerceAtLeast(1.5f)
        val winRng = Random(b.seed)
        val litProb = when {
          isNight -> 0.44f
          isWarm -> 0.28f
          else -> 0.12f
        }
        for (ry in 0 until rows) {
          for (cx in 0 until cols) {
            if (winRng.nextFloat() < litProb) {
              val twinkle = 0.72f + 0.28f * sin(timeSeconds * 0.9f + b.seed + ry * 1.3f + cx)
              val warm = winRng.nextFloat() > 0.26f
              val baseA = if (isNight) 172 else if (isWarm) 128 else 58
              val a = (baseA * twinkle).toInt().coerceIn(18, 225)
              accentPaint.color =
                if (warm) AndroidColor.argb(a, 253, 224, 132)
                else AndroidColor.argb(a, 182, 226, 255)
              val wx = left + padX + cx * stepX
              val wy = top + h * 0.006f + ry * stepY
              canvas.drawRect(wx, wy, wx + winW, wy + winH, accentPaint)
            }
          }
        }
      }

      // Red blinking aviation warning beacon on tallest spires at night
      if (b.hasBeacon && (isNight || isWarm)) {
        val pulse = (0.45f + 0.55f * sin(timeSeconds * 3.1f + b.seed)).coerceIn(0.1f, 1f)
        val beaconX = left + bw * 0.5f
        val beaconY = top - (if (b.roofType == 2) h * 0.032f else h * 0.016f)
        accentPaint.color = AndroidColor.argb((115 * pulse).toInt(), 248, 64, 64)
        canvas.drawCircle(beaconX, beaconY, (h / 260f).coerceAtLeast(2.2f), accentPaint)
        accentPaint.color = AndroidColor.argb((230 * pulse).toInt(), 255, 160, 150)
        canvas.drawCircle(beaconX, beaconY, (h / 520f).coerceAtLeast(1.1f), accentPaint)
      }
    }
  }

  private fun drawTowerSilhouette(
    canvas: Canvas,
    b: CityTower,
    w: Float,
    h: Float,
    horizonY: Float,
    shiftX: Float,
    botY: Float,
    color: Int,
    drawSpire: Boolean,
  ) {
    val left = b.xFrac * w + shiftX
    val bw = b.wFrac * w
    val bh = b.hFrac * h
    val top = horizonY - bh
    paint.color = color
    when (b.roofType) {
      1 -> {
        // Stepped Art-Deco crown
        canvas.drawRect(left, top + bh * 0.14f, left + bw, botY, paint)
        canvas.drawRect(left + bw * 0.14f, top + bh * 0.05f, left + bw * 0.86f, top + bh * 0.15f, paint)
        canvas.drawRect(left + bw * 0.30f, top, left + bw * 0.70f, top + bh * 0.06f, paint)
      }
      2 -> {
        // Tapered skyscraper with needle antenna spire
        canvas.drawRect(left, top + bh * 0.10f, left + bw, botY, paint)
        canvas.drawRect(left + bw * 0.16f, top, left + bw * 0.84f, top + bh * 0.12f, paint)
        if (drawSpire) {
          strokePaint.color = color
          strokePaint.strokeWidth = (w / 320f).coerceAtLeast(1.2f)
          canvas.drawLine(left + bw * 0.5f, top, left + bw * 0.5f, top - h * 0.032f, strokePaint)
        }
      }
      3 -> {
        // Slanted modern glass tower roof
        path.reset()
        path.moveTo(left, botY)
        path.lineTo(left, top + bh * 0.18f)
        path.lineTo(left + bw, top)
        path.lineTo(left + bw, botY)
        path.close()
        canvas.drawPath(path, paint)
      }
      4 -> {
        // Domed historic civic building
        canvas.drawRect(left, top + bh * 0.18f, left + bw, botY, paint)
        rect.set(left + bw * 0.16f, top - bh * 0.06f, left + bw * 0.84f, top + bh * 0.34f)
        canvas.drawArc(rect, 180f, 180f, true, paint)
      }
      else -> {
        canvas.drawRect(left, top, left + bw, botY, paint)
        if (drawSpire && b.hasBeacon) {
          strokePaint.color = color
          strokePaint.strokeWidth = (w / 360f).coerceAtLeast(1.0f)
          canvas.drawLine(left + bw * 0.5f, top, left + bw * 0.5f, top - h * 0.016f, strokePaint)
        }
      }
    }
  }

  private fun drawSea(
    canvas: Canvas,
    w: Float,
    h: Float,
    shiftBack: Float,
    shiftFront: Float,
    shiftY: Float,
    isNight: Boolean,
    isWarm: Boolean,
    timeSeconds: Float,
    amoledNight: Boolean,
    showMoon: Boolean,
  ) {
    val waterTop = h * 0.850f + shiftY
    val botY = h + h * 0.08f

    // Distant horizon mist glow
    drawMistBand(canvas, w, waterTop - h * 0.025f, waterTop + h * 0.022f, isNight, isWarm, amoledNight, alphaScale = 0.85f)

    // Deep perspective ocean gradient
    val topCol = when {
      amoledNight && isNight -> AndroidColor.rgb(5, 12, 24)
      isNight -> AndroidColor.rgb(16, 36, 66)
      isWarm -> AndroidColor.argb(230, 82, 68, 92)
      else -> AndroidColor.argb(225, 22, 86, 134)
    }
    val botCol = when {
      amoledNight && isNight -> AndroidColor.rgb(0, 2, 6)
      isNight -> AndroidColor.rgb(4, 10, 22)
      isWarm -> AndroidColor.argb(248, 22, 30, 52)
      else -> AndroidColor.argb(245, 5, 34, 62)
    }
    paint.shader = LinearGradient(0f, waterTop, 0f, botY, topCol, botCol, Shader.TileMode.CLAMP)
    canvas.drawRect(-w * 0.42f, waterTop, w * 1.42f, botY, paint)
    paint.shader = null

    val shimmerR = if (showMoon) 216 else if (isWarm) 255 else 245
    val shimmerG = if (showMoon) 232 else if (isWarm) 204 else 246
    val shimmerB = if (showMoon) 255 else if (isWarm) 148 else 220

    // Crisp horizon glint line
    strokePaint.strokeWidth = (h / 680f).coerceAtLeast(1.2f)
    strokePaint.color = AndroidColor.argb(if (isNight) 96 else 148, shimmerR, shimmerG, shimmerB)
    canvas.drawLine(-w * 0.42f, waterTop, w * 1.42f, waterTop, strokePaint)

    // Subtle shimmering Moon/Sun glitter path
    val reflectCx = w * 0.50f + shiftBack * 0.10f
    for (i in 0 until 18) {
      val t = i / 17f
      val ry = waterTop + 3f + (t * t) * (h - waterTop)
      val waveOffset = sin(timeSeconds * 1.85f + i * 0.92f) * w * (0.010f + t * 0.022f)
      val halfLen = w * (0.026f + t * 0.11f) * (0.68f + 0.32f * cos(timeSeconds * 2.3f + i * 1.2f))
      val alpha = ((1f - t * 0.52f) * (if (isNight) 138f else 160f)).toInt().coerceIn(18, 185)
      strokePaint.strokeWidth = (1.3f + t * 2.8f)
      strokePaint.color = AndroidColor.argb(alpha, shimmerR, shimmerG, shimmerB)
      canvas.drawLine(reflectCx + waveOffset - halfLen, ry, reflectCx + waveOffset + halfLen, ry, strokePaint)
    }

    // Layered sinusoidal rolling ocean wave crests
    for (wave in 0 until 5) {
      val t = wave / 4f
      val wy = waterTop + h * (0.026f + t * 0.088f)
      val amp = h * (0.004f + t * 0.006f)
      val freq = 7.0f - t * 2.4f
      val speed = 0.75f + t * 0.55f
      val shift = if (wave < 2) shiftBack * (0.4f + t * 0.5f) else shiftFront * (0.65f + t * 0.35f)
      path.reset()
      path.moveTo(-w * 0.42f, botY)
      for (s in 0..28) {
        val fx = -0.40f + s * 0.066f
        val py = wy + sin(fx * freq + timeSeconds * speed + wave * 1.7f) * amp +
          cos(fx * freq * 1.9f - timeSeconds * 0.5f) * amp * 0.35f
        path.lineTo(fx * w + shift, py)
      }
      path.lineTo(w * 1.42f, botY)
      path.close()
      val waveAlpha = (38 + wave * 28).coerceAtMost(185)
      paint.color = when {
        amoledNight && isNight -> AndroidColor.argb(waveAlpha, 2, 6, 14)
        isNight -> AndroidColor.argb(waveAlpha, 5, 16, 34)
        else -> AndroidColor.argb(waveAlpha, 8, 42, 74)
      }
      canvas.drawPath(path, paint)

      // Delicate foam crest highlight
      strokePaint.strokeWidth = (0.8f + t * 0.8f)
      strokePaint.color = AndroidColor.argb((26 + (1f - t) * 28).toInt(), shimmerR, shimmerG, shimmerB)
      path.reset()
      for (s in 0..28) {
        val fx = -0.40f + s * 0.066f
        val py = wy + sin(fx * freq + timeSeconds * speed + wave * 1.7f) * amp +
          cos(fx * freq * 1.9f - timeSeconds * 0.5f) * amp * 0.35f
        if (s == 0) path.moveTo(fx * w + shift, py) else path.lineTo(fx * w + shift, py)
      }
      canvas.drawPath(path, strokePaint)
    }
  }

  /**
   * Istanbul Bosphorus skyline: Anatolian hills, suspension bridge with twin H-pylons,
   * parabolic cables, vertical suspenders, shimmering deck lights, and Ottoman imperial
   * mosque silhouette with central dome, semi-domes, and slender minarets with şerefe balconies.
   */
  private fun drawIstanbul(
    canvas: Canvas,
    w: Float,
    h: Float,
    shiftFar: Float,
    shiftBack: Float,
    shiftMid: Float,
    shiftFront: Float,
    shiftY: Float,
    isNight: Boolean,
    isWarm: Boolean,
    timeSeconds: Float,
    amoledNight: Boolean,
    showMoon: Boolean,
  ) {
    val waterY = h * 0.905f + shiftY
    val botY = h + h * 0.08f

    // Distant Anatolian hills across the Bosphorus
    val hillPts = floatArrayOf(
      -0.38f, 0.01f, -0.18f, -0.042f, 0.05f, -0.024f, 0.25f, -0.055f,
      0.48f, -0.026f, 0.72f, -0.058f, 0.95f, -0.022f, 1.18f, -0.048f, 1.38f, 0.01f,
    )
    buildPolylineMountain(path, w, h, hillPts, waterY, shiftFar, botY)
    paint.color = when {
      amoledNight && isNight -> AndroidColor.rgb(10, 14, 24)
      isNight -> AndroidColor.rgb(20, 30, 52)
      isWarm -> AndroidColor.argb(195, 92, 68, 86)
      else -> AndroidColor.argb(185, 68, 92, 122)
    }
    canvas.drawPath(path, paint)

    drawMistBand(canvas, w, waterY - h * 0.045f, waterY + h * 0.018f, isNight, isWarm, amoledNight, alphaScale = 0.8f)

    // Bosphorus Suspension Bridge spanning the middle background
    val bridgeColor = when {
      amoledNight && isNight -> AndroidColor.rgb(6, 10, 18)
      isNight -> AndroidColor.rgb(14, 22, 38)
      isWarm -> AndroidColor.argb(230, 44, 34, 48)
      else -> AndroidColor.argb(225, 36, 48, 68)
    }
    val deckY = waterY - h * 0.026f
    val towerH = h * 0.095f
    val p1X = w * 0.36f + shiftBack
    val p2X = w * 0.74f + shiftBack
    val towerTopY = deckY - towerH + h * 0.014f
    val pylonW = (w * 0.0085f).coerceAtLeast(2.6f)

    // Twin H-shaped pylons
    paint.color = bridgeColor
    listOf(p1X, p2X).forEach { px ->
      canvas.drawRect(px - pylonW * 1.4f, towerTopY, px - pylonW * 0.4f, waterY, paint)
      canvas.drawRect(px + pylonW * 0.4f, towerTopY, px + pylonW * 1.4f, waterY, paint)
      canvas.drawRect(px - pylonW * 1.3f, towerTopY + towerH * 0.16f, px + pylonW * 1.3f, towerTopY + towerH * 0.22f, paint)
      canvas.drawRect(px - pylonW * 1.3f, towerTopY + towerH * 0.46f, px + pylonW * 1.3f, towerTopY + towerH * 0.52f, paint)
    }

    // Bridge road deck
    strokePaint.color = bridgeColor
    strokePaint.strokeWidth = (h / 280f).coerceAtLeast(2.0f)
    canvas.drawLine(w * 0.14f + shiftBack, deckY, w * 0.96f + shiftBack, deckY, strokePaint)

    // Main parabolic suspension cables
    strokePaint.strokeWidth = (h / 460f).coerceAtLeast(1.2f)
    path.reset()
    path.moveTo(w * 0.16f + shiftBack, deckY)
    path.quadTo(w * 0.27f + shiftBack, deckY - towerH * 0.36f, p1X, towerTopY)
    path.quadTo((p1X + p2X) * 0.5f, deckY - h * 0.008f, p2X, towerTopY)
    path.quadTo(w * 0.84f + shiftBack, deckY - towerH * 0.36f, w * 0.95f + shiftBack, deckY)
    canvas.drawPath(path, strokePaint)

    // Vertical suspender cables
    strokePaint.strokeWidth = (h / 950f).coerceAtLeast(0.7f)
    strokePaint.color = AndroidColor.argb(130, AndroidColor.red(bridgeColor), AndroidColor.green(bridgeColor), AndroidColor.blue(bridgeColor))
    val cables = 14
    for (i in 1 until cables) {
      val t = i.toFloat() / cables
      val cx = p1X + (p2X - p1X) * t
      val u = 1f - t
      val cableY = u * u * towerTopY + 2f * u * t * (deckY - h * 0.008f) + t * t * towerTopY
      canvas.drawLine(cx, cableY, cx, deckY, strokePaint)
    }

    // Glowing bridge deck lights & pylon spotlights at night/dusk
    if (isNight || isWarm) {
      val lightColor = if (isWarm) AndroidColor.argb(165, 255, 224, 150) else AndroidColor.argb(185, 255, 232, 168)
      accentPaint.color = lightColor
      for (i in 0..24) {
        val lx = w * (0.18f + i * 0.031f) + shiftBack
        canvas.drawCircle(lx, deckY - 1.2f, (h / 650f).coerceAtLeast(1.1f), accentPaint)
      }
      // Subtle animated blue/rose accent glow on bridge cables
      val accentR = if (isWarm) 251 else (120 + 60 * sin(timeSeconds * 0.4f)).toInt()
      val accentB = if (isWarm) 146 else 245
      strokePaint.strokeWidth = (h / 520f).coerceAtLeast(1.0f)
      strokePaint.color = AndroidColor.argb(if (isNight) 90 else 55, accentR, 175, accentB)
      path.reset()
      path.moveTo(p1X, towerTopY)
      path.quadTo((p1X + p2X) * 0.5f, deckY - h * 0.008f, p2X, towerTopY)
      canvas.drawPath(path, strokePaint)
    }

    // Foreground historic European peninsula silhouette with Ottoman imperial mosque
    val fgColor = when {
      amoledNight && isNight -> AndroidColor.rgb(2, 4, 8)
      isNight -> AndroidColor.rgb(6, 10, 18)
      isWarm -> AndroidColor.argb(245, 22, 18, 28)
      else -> AndroidColor.argb(245, 18, 26, 40)
    }
    paint.color = fgColor

    val mCx = w * 0.22f + shiftFront
    val mBase = waterY + h * 0.006f
    // Peninsula ground shelf under mosque
    path.reset()
    path.moveTo(-w * 0.42f, mBase + h * 0.01f)
    path.lineTo(-w * 0.42f, waterY - h * 0.022f)
    path.lineTo(w * 0.36f + shiftFront, waterY - h * 0.018f)
    path.lineTo(w * 0.42f + shiftFront, mBase)
    path.close()
    canvas.drawPath(path, paint)

    // Mosque sanctuary walls
    val hallW = w * 0.19f
    val hallH = h * 0.044f
    canvas.drawRect(mCx - hallW * 0.5f, mBase - hallH, mCx + hallW * 0.5f, mBase + 2f, paint)

    // Central great Ottoman dome + flanking semi-domes
    val domeR = w * 0.056f
    rect.set(mCx - domeR, mBase - hallH - domeR * 0.85f, mCx + domeR, mBase - hallH + domeR * 0.72f)
    canvas.drawArc(rect, 180f, 180f, true, paint)
    val subR = domeR * 0.62f
    rect.set(mCx - domeR * 1.15f - subR, mBase - hallH - subR * 0.6f, mCx - domeR * 1.15f + subR, mBase - hallH + subR * 0.6f)
    canvas.drawArc(rect, 180f, 180f, true, paint)
    rect.set(mCx + domeR * 1.15f - subR, mBase - hallH - subR * 0.6f, mCx + domeR * 1.15f + subR, mBase - hallH + subR * 0.6f)
    canvas.drawArc(rect, 180f, 180f, true, paint)
    // Alem finial on main dome
    strokePaint.color = fgColor
    strokePaint.strokeWidth = (w / 320f).coerceAtLeast(1.1f)
    canvas.drawLine(mCx, mBase - hallH - domeR * 0.85f, mCx, mBase - hallH - domeR * 1.16f, strokePaint)

    // Four slender minarets with conical spires and şerefe balconies
    val minaretSpecs = floatArrayOf(-0.118f, 0.105f, -0.078f, 0.082f, 0.078f, 0.082f, 0.118f, 0.105f)
    for (i in minaretSpecs.indices step 2) {
      val mx = mCx + minaretSpecs[i] * w
      val mh = minaretSpecs[i + 1] * h
      val mw = (w * 0.009f).coerceAtLeast(2.4f)
      canvas.drawRect(mx - mw * 0.5f, mBase - mh, mx + mw * 0.5f, mBase + 2f, paint)
      // Şerefe balconies
      canvas.drawRect(mx - mw * 0.92f, mBase - mh * 0.72f, mx + mw * 0.92f, mBase - mh * 0.695f, paint)
      if (mh > h * 0.095f) {
        canvas.drawRect(mx - mw * 0.88f, mBase - mh * 0.52f, mx + mw * 0.88f, mBase - mh * 0.495f, paint)
      }
      // Conical spire
      path.reset()
      path.moveTo(mx, mBase - mh - h * 0.022f)
      path.lineTo(mx + mw * 0.56f, mBase - mh + 1f)
      path.lineTo(mx - mw * 0.56f, mBase - mh + 1f)
      path.close()
      canvas.drawPath(path, paint)
    }

    // Small Anatolian Galata-style tower silhouette on the right shore
    val gX = w * 0.92f + shiftMid
    val gW = w * 0.036f
    val gH = h * 0.088f
    canvas.drawRect(gX - gW * 0.5f, waterY - gH, gX + gW * 0.5f, waterY + 2f, paint)
    path.reset()
    path.moveTo(gX, waterY - gH - h * 0.032f)
    path.lineTo(gX + gW * 0.56f, waterY - gH + 1f)
    path.lineTo(gX - gW * 0.56f, waterY - gH + 1f)
    path.close()
    canvas.drawPath(path, paint)
    canvas.drawRect(w * 0.80f + shiftMid, waterY - h * 0.018f, w * 1.42f, mBase + h * 0.01f, paint)

    // Reflective Bosphorus water below
    val waterTopCol = when {
      amoledNight && isNight -> AndroidColor.rgb(4, 10, 20)
      isNight -> AndroidColor.rgb(12, 26, 52)
      isWarm -> AndroidColor.argb(235, 62, 54, 78)
      else -> AndroidColor.argb(230, 18, 66, 108)
    }
    paint.shader = LinearGradient(0f, waterY, 0f, botY, waterTopCol, AndroidColor.rgb(2, 6, 14), Shader.TileMode.CLAMP)
    canvas.drawRect(-w * 0.42f, waterY, w * 1.42f, botY, paint)
    paint.shader = null

    // Water shimmer lines
    val sR = if (showMoon) 216 else 255
    val sG = if (showMoon) 232 else 218
    val sB = if (showMoon) 255 else 160
    for (i in 0 until 12) {
      val t = i / 11f
      val ry = waterY + 3f + t * (h - waterY) * 0.85f
      val rx = w * (0.20f + (i * 0.07f) % 0.65f) + sin(timeSeconds * 1.4f + i) * w * 0.018f
      val len = w * (0.04f + t * 0.05f)
      strokePaint.strokeWidth = 1.2f + t * 1.4f
      strokePaint.color = AndroidColor.argb((46 + (1f - t) * 48).toInt(), sR, sG, sB)
      canvas.drawLine(rx - len * 0.5f, ry, rx + len * 0.5f, ry, strokePaint)
    }
  }

  /**
   * Mirror alpine lake: distant snow-capped peaks, shoreline evergreens, glassy lake
   * reflecting the sky + inverted mountain silhouettes, gentle ripple lines, and low mist.
   */
  private fun drawLake(
    canvas: Canvas,
    w: Float,
    h: Float,
    shiftFar: Float,
    shiftBack: Float,
    shiftFront: Float,
    shiftY: Float,
    isNight: Boolean,
    isWarm: Boolean,
    timeSeconds: Float,
    amoledNight: Boolean,
    showMoon: Boolean,
  ) {
    val shoreY = h * 0.870f + shiftY
    val botY = h + h * 0.08f

    val peakPts = floatArrayOf(
      -0.36f, 0.01f, -0.18f, -0.058f, -0.04f, -0.018f, 0.14f, -0.086f,
      0.30f, -0.032f, 0.48f, -0.092f, 0.66f, -0.030f, 0.82f, -0.080f,
      0.98f, -0.025f, 1.15f, -0.068f, 1.36f, 0.01f,
    )
    val peakColor = when {
      amoledNight && isNight -> AndroidColor.rgb(12, 18, 30)
      isNight -> AndroidColor.rgb(24, 38, 62)
      isWarm -> AndroidColor.argb(215, 92, 72, 92)
      else -> AndroidColor.argb(210, 62, 92, 124)
    }
    buildPolylineMountain(path, w, h, peakPts, shoreY, shiftFar, shoreY + 4f)
    paint.color = peakColor
    canvas.drawPath(path, paint)
    drawMountainSnowCaps(canvas, w, h, peakPts, shoreY, shiftFar, isNight, isWarm)

    // Shoreline dark pines
    val pineColor = when {
      amoledNight && isNight -> AndroidColor.rgb(4, 8, 12)
      isNight -> AndroidColor.rgb(9, 20, 24)
      isWarm -> AndroidColor.argb(238, 28, 30, 32)
      else -> AndroidColor.argb(235, 22, 46, 44)
    }
    for (i in 0 until 22) {
      val tx = (-0.28f + i * 0.072f) * w + shiftBack
      val th = h * (0.022f + (i * 19 % 7) * 0.004f)
      drawOrganicConifer(canvas, tx, shoreY + 2f, th, th * 0.50f, 0f, 3, pineColor)
    }

    // Mirror water base gradient
    val wTop = when {
      amoledNight && isNight -> AndroidColor.rgb(8, 14, 24)
      isNight -> AndroidColor.rgb(18, 34, 58)
      isWarm -> AndroidColor.argb(232, 96, 78, 102)
      else -> AndroidColor.argb(228, 34, 86, 128)
    }
    paint.shader = LinearGradient(0f, shoreY, 0f, botY, wTop, AndroidColor.rgb(3, 8, 18), Shader.TileMode.CLAMP)
    canvas.drawRect(-w * 0.42f, shoreY, w * 1.42f, botY, paint)
    paint.shader = null

    // Inverted mountain reflection on the glassy lake
    path.reset()
    path.moveTo(-w * 0.42f, shoreY)
    for (i in peakPts.indices step 2) {
      path.lineTo(peakPts[i] * w + shiftFar, shoreY - peakPts[i + 1] * h * 0.72f)
    }
    path.lineTo(w * 1.42f, shoreY)
    path.close()
    paint.color = AndroidColor.argb(if (isNight) 96 else 82, AndroidColor.red(peakColor), AndroidColor.green(peakColor), AndroidColor.blue(peakColor))
    canvas.drawPath(path, paint)

    // Delicate glassy horizontal ripples
    val sR = if (showMoon) 216 else 255
    val sG = if (showMoon) 232 else 235
    val sB = if (showMoon) 255 else 198
    for (i in 0 until 14) {
      val t = i / 13f
      val ry = shoreY + 4f + t * (h - shoreY) * 0.90f
      val ox = sin(timeSeconds * 1.15f + i * 1.1f) * w * 0.025f
      val halfW = w * (0.04f + (i * 23 % 5) * 0.022f)
      val cx = w * ((0.14f + i * 0.19f) % 0.85f) + ox + shiftFront * 0.14f
      strokePaint.strokeWidth = 1.0f + t * 1.2f
      strokePaint.color = AndroidColor.argb((32 + (1f - t) * 52).toInt(), sR, sG, sB)
      canvas.drawLine(cx - halfW, ry, cx + halfW, ry, strokePaint)
    }

    drawMistBand(canvas, w, shoreY - h * 0.022f, shoreY + h * 0.028f, isNight, isWarm, amoledNight, alphaScale = 0.88f)
  }

  /**
   * Saharan / Cappadocia-inspired layered desert sand dunes with sharp lit windward crests,
   * deep shadowed leeward slopes, subtle dust haze, and oasis date palms.
   */
  private fun drawDesert(
    canvas: Canvas,
    w: Float,
    h: Float,
    shiftFar: Float,
    shiftMid: Float,
    shiftFront: Float,
    shiftY: Float,
    isNight: Boolean,
    isWarm: Boolean,
    amoledNight: Boolean,
  ) {
    val botY = h + h * 0.08f
    val farBase = h * 0.875f + shiftY * 0.6f
    val midBase = h * 0.910f + shiftY * 0.95f
    val nearBase = h * 0.946f + shiftY * 1.25f

    // 1. Distant pale dune sweep
    drawDuneCurve(
      canvas, w, h, farBase, shiftFar, botY,
      amp = 0.056f, freq = 3.1f, phaseOffset = 0.4f,
      topColor = when {
        amoledNight && isNight -> AndroidColor.rgb(24, 24, 34)
        isNight -> AndroidColor.rgb(48, 52, 74)
        isWarm -> AndroidColor.argb(235, 212, 138, 92)
        else -> AndroidColor.argb(230, 216, 178, 128)
      },
      botColor = when {
        amoledNight && isNight -> AndroidColor.rgb(10, 10, 16)
        isNight -> AndroidColor.rgb(26, 30, 48)
        isWarm -> AndroidColor.argb(245, 142, 76, 52)
        else -> AndroidColor.argb(240, 170, 128, 84)
      },
      rimColor = when {
        isNight -> AndroidColor.argb(46, 186, 200, 232)
        isWarm -> AndroidColor.argb(120, 255, 214, 152)
        else -> AndroidColor.argb(95, 255, 236, 198)
      },
    )

    drawMistBand(canvas, w, farBase - h * 0.02f, midBase + h * 0.01f, isNight, isWarm, amoledNight, alphaScale = 0.55f)

    // 2. Mid dune ridge
    drawDuneCurve(
      canvas, w, h, midBase, shiftMid, botY,
      amp = 0.048f, freq = 3.6f, phaseOffset = 2.1f,
      topColor = when {
        amoledNight && isNight -> AndroidColor.rgb(16, 15, 22)
        isNight -> AndroidColor.rgb(32, 34, 52)
        isWarm -> AndroidColor.argb(245, 172, 92, 56)
        else -> AndroidColor.argb(242, 188, 142, 92)
      },
      botColor = when {
        amoledNight && isNight -> AndroidColor.rgb(6, 6, 10)
        isNight -> AndroidColor.rgb(16, 18, 30)
        isWarm -> AndroidColor.argb(252, 94, 46, 32)
        else -> AndroidColor.argb(250, 124, 82, 48)
      },
      rimColor = when {
        isNight -> AndroidColor.argb(58, 204, 216, 240)
        isWarm -> AndroidColor.argb(135, 255, 208, 140)
        else -> AndroidColor.argb(110, 255, 232, 186)
      },
    )

    // Tiny oasis date palm silhouettes nestled on the mid dune crest
    val palmBaseY = midBase - sin(0.76f * 3.6f + 2.1f) * h * 0.048f
    val palmColor = when {
      amoledNight && isNight -> AndroidColor.rgb(4, 4, 8)
      isNight -> AndroidColor.rgb(10, 12, 22)
      else -> AndroidColor.rgb(34, 22, 18)
    }
    drawDatePalm(canvas, w * 0.76f + shiftMid, palmBaseY + h * 0.004f, h * 0.056f, palmColor, lean = -0.14f)
    drawDatePalm(canvas, w * 0.80f + shiftMid, palmBaseY + h * 0.009f, h * 0.044f, palmColor, lean = 0.16f)

    // 3. Dark foreground sculpted sand dune
    drawDuneCurve(
      canvas, w, h, nearBase, shiftFront, botY,
      amp = 0.040f, freq = 2.8f, phaseOffset = 4.2f,
      topColor = when {
        amoledNight && isNight -> AndroidColor.rgb(8, 7, 12)
        isNight -> AndroidColor.rgb(16, 18, 30)
        isWarm -> AndroidColor.argb(252, 92, 44, 30)
        else -> AndroidColor.argb(252, 118, 76, 44)
      },
      botColor = AndroidColor.rgb(4, 3, 6),
      rimColor = when {
        isNight -> AndroidColor.argb(66, 210, 222, 245)
        isWarm -> AndroidColor.argb(128, 255, 198, 128)
        else -> AndroidColor.argb(96, 255, 222, 168)
      },
    )
  }

  private fun drawDuneCurve(
    canvas: Canvas,
    w: Float,
    h: Float,
    baseY: Float,
    shiftX: Float,
    botY: Float,
    amp: Float,
    freq: Float,
    phaseOffset: Float,
    topColor: Int,
    botColor: Int,
    rimColor: Int,
  ) {
    path.reset()
    path.moveTo(-w * 0.42f, botY)
    for (s in 0..32) {
      val fx = -0.40f + s * 0.058f
      val py = baseY - sin(fx * freq + phaseOffset) * h * amp
      path.lineTo(fx * w + shiftX, py)
    }
    path.lineTo(w * 1.42f, botY)
    path.close()
    paint.shader = LinearGradient(0f, baseY - h * amp, 0f, botY, topColor, botColor, Shader.TileMode.CLAMP)
    canvas.drawPath(path, paint)
    paint.shader = null

    // Crisp illuminated windward dune crest line
    strokePaint.strokeWidth = (h / 560f).coerceAtLeast(1.2f)
    strokePaint.color = rimColor
    path.reset()
    for (s in 0..32) {
      val fx = -0.40f + s * 0.058f
      val py = baseY - sin(fx * freq + phaseOffset) * h * amp
      if (s == 0) path.moveTo(fx * w + shiftX, py) else path.lineTo(fx * w + shiftX, py)
    }
    canvas.drawPath(path, strokePaint)
  }

  private fun drawDatePalm(canvas: Canvas, bx: Float, by: Float, height: Float, color: Int, lean: Float) {
    val topX = bx + height * lean
    val topY = by - height
    strokePaint.color = color
    strokePaint.strokeWidth = (height * 0.085f).coerceAtLeast(1.8f)
    path.reset()
    path.moveTo(bx, by)
    path.quadTo(bx + height * lean * 0.25f, by - height * 0.55f, topX, topY)
    canvas.drawPath(path, strokePaint)

    strokePaint.strokeWidth = (height * 0.048f).coerceAtLeast(1.1f)
    val angles = floatArrayOf(-2.7f, -2.1f, -1.35f, -0.75f, -0.25f, 0.3f)
    for (ang in angles) {
      val frondLen = height * 0.42f
      val ex = topX + cos(ang) * frondLen
      val ey = topY + sin(ang) * frondLen + frondLen * 0.28f
      val cx = topX + cos(ang) * frondLen * 0.55f
      val cy = topY + sin(ang) * frondLen * 0.55f - frondLen * 0.14f
      path.reset()
      path.moveTo(topX, topY)
      path.quadTo(cx, cy, ex, ey)
      canvas.drawPath(path, strokePaint)
    }
  }

  /**
   * Quiet Anatolian hillside village: rolling soft hills, pitched-roof cottages with
   * warm glowing windows, slender cypress trees, and drifting translucent chimney smoke wisps.
   */
  private fun drawVillage(
    canvas: Canvas,
    w: Float,
    h: Float,
    shiftFar: Float,
    shiftBack: Float,
    shiftFront: Float,
    shiftY: Float,
    timeSeconds: Float,
    isNight: Boolean,
    isWarm: Boolean,
    amoledNight: Boolean,
  ) {
    val botY = h + h * 0.08f
    val backBase = h * 0.880f + shiftY * 0.6f
    path.reset()
    path.moveTo(-w * 0.42f, botY)
    for (s in 0..24) {
      val fx = -0.40f + s * 0.075f
      val hy = backBase + sin(fx * 3.8f + 0.9f) * h * 0.028f
      path.lineTo(fx * w + shiftFar, hy)
    }
    path.lineTo(w * 1.42f, botY)
    path.close()
    paint.color = when {
      amoledNight && isNight -> AndroidColor.rgb(12, 16, 26)
      isNight -> AndroidColor.rgb(22, 34, 52)
      isWarm -> AndroidColor.argb(215, 88, 66, 76)
      else -> AndroidColor.argb(210, 62, 92, 98)
    }
    canvas.drawPath(path, paint)

    drawMistBand(canvas, w, backBase - h * 0.025f, backBase + h * 0.045f, isNight, isWarm, amoledNight, alphaScale = 0.72f)

    // Mid hillside with cypress trees
    val midBase = h * 0.916f + shiftY * 0.95f
    val midColor = when {
      amoledNight && isNight -> AndroidColor.rgb(6, 9, 15)
      isNight -> AndroidColor.rgb(14, 22, 34)
      isWarm -> AndroidColor.argb(235, 48, 38, 46)
      else -> AndroidColor.argb(230, 32, 56, 56)
    }
    paint.color = midColor
    path.reset()
    path.moveTo(-w * 0.42f, botY)
    for (s in 0..24) {
      val fx = -0.40f + s * 0.075f
      val hy = midBase + sin(fx * 4.5f + 2.4f) * h * 0.022f
      path.lineTo(fx * w + shiftBack, hy)
    }
    path.lineTo(w * 1.42f, botY)
    path.close()
    canvas.drawPath(path, paint)

    // Foreground village ridge
    val nearBase = h * 0.942f + shiftY * 1.2f
    val fgColor = when {
      amoledNight && isNight -> AndroidColor.rgb(2, 4, 8)
      isNight -> AndroidColor.rgb(8, 12, 20)
      isWarm -> AndroidColor.argb(248, 22, 18, 24)
      else -> AndroidColor.argb(246, 18, 28, 32)
    }
    paint.color = fgColor
    canvas.drawRect(-w * 0.42f, nearBase, w * 1.42f, botY, paint)

    // Slender cypress tree accents between cottages
    floatArrayOf(-0.24f, 0.01f, 0.34f, 0.48f, 0.94f, 1.24f).forEachIndexed { idx, frac ->
      val tx = frac * w + shiftFront
      val th = h * (0.048f + (idx % 3) * 0.012f)
      val tw = th * 0.24f
      rect.set(tx - tw, nearBase - th, tx + tw, nearBase + h * 0.008f)
      canvas.drawOval(rect, paint)
    }

    // Cottages with pitched roofs, glowing warm windows & drifting chimney smoke
    villageHouses.forEach { house ->
      val hx = house.xFrac * w + shiftFront
      val hw = house.wFrac * w
      val hh = house.hFrac * h
      val hy = nearBase + h * 0.006f
      val roofPeak = hy - hh - hh * house.roofPitch

      paint.color = fgColor
      canvas.drawRect(hx, hy - hh, hx + hw, hy + 2f, paint)
      path.reset()
      path.moveTo(hx - hw * 0.12f, hy - hh + 1f)
      path.lineTo(hx + hw * 0.5f, roofPeak)
      path.lineTo(hx + hw * 1.12f, hy - hh + 1f)
      path.close()
      canvas.drawPath(path, paint)

      if (house.hasChimney) {
        val chX = hx + hw * 0.72f
        val chTop = roofPeak + hh * 0.20f
        canvas.drawRect(chX - hw * 0.07f, chTop, chX + hw * 0.07f, hy - hh + 2f, paint)
        // Animated soft curling chimney smoke wisps
        for (p in 0..2) {
          val phaseT = ((timeSeconds * 0.36f + house.seed * 0.13f + p * 0.33f) % 1.0f)
          val sx = chX + sin(timeSeconds * 0.9f + p * 2.1f) * hw * 0.28f + phaseT * hw * 0.55f
          val sy = chTop - phaseT * h * 0.056f
          val sr = (hw * (0.08f + phaseT * 0.18f))
          val sa = ((1f - phaseT) * (if (isNight) 54f else 72f)).toInt().coerceIn(4, 90)
          accentPaint.color = AndroidColor.argb(sa, 212, 222, 236)
          canvas.drawCircle(sx, sy, sr, accentPaint)
        }
      }

      // Cozy glowing cottage windows
      val winAlpha = if (isNight) 215 else if (isWarm) 160 else 72
      val flicker = 0.85f + 0.15f * sin(timeSeconds * 1.8f + house.seed)
      accentPaint.color = AndroidColor.argb((winAlpha * flicker).toInt(), 255, 212, 128)
      val winW = hw * 0.18f
      val winH = hh * 0.26f
      val winY = hy - hh * 0.62f
      canvas.drawRect(hx + hw * 0.20f, winY, hx + hw * 0.20f + winW, winY + winH, accentPaint)
      canvas.drawRect(hx + hw * 0.62f, winY, hx + hw * 0.62f + winW, winY + winH, accentPaint)
    }
  }

  /**
   * Dramatic cliffside medieval fortress: misty rugged crags, crenellated battlements,
   * cylindrical watchtowers with conical slate roofs, tall keep, warm torchlit arch windows,
   * and gently fluttering banner pennants.
   */
  private fun drawCastle(
    canvas: Canvas,
    w: Float,
    h: Float,
    shiftFar: Float,
    shiftBack: Float,
    shiftFront: Float,
    shiftY: Float,
    timeSeconds: Float,
    isNight: Boolean,
    isWarm: Boolean,
    amoledNight: Boolean,
  ) {
    val botY = h + h * 0.08f

    // Distant hazy ridge
    val farPts = floatArrayOf(
      -0.36f, 0.01f, -0.14f, -0.056f, 0.08f, -0.022f, 0.30f, -0.068f,
      0.54f, -0.028f, 0.78f, -0.074f, 1.05f, -0.024f, 1.36f, 0.012f,
    )
    val farBase = h * 0.880f + shiftY * 0.65f
    buildPolylineMountain(path, w, h, farPts, farBase, shiftFar, botY)
    paint.color = when {
      amoledNight && isNight -> AndroidColor.rgb(14, 18, 30)
      isNight -> AndroidColor.rgb(26, 36, 58)
      isWarm -> AndroidColor.argb(210, 88, 66, 84)
      else -> AndroidColor.argb(205, 64, 86, 114)
    }
    canvas.drawPath(path, paint)

    drawMistBand(canvas, w, farBase - h * 0.032f, farBase + h * 0.045f, isNight, isWarm, amoledNight, alphaScale = 0.88f)

    // Rocky crag cliff supporting the fortress
    val cliffPts = floatArrayOf(
      -0.36f, 0.02f, -0.12f, -0.038f, 0.14f, -0.018f, 0.32f, -0.060f,
      0.44f, -0.068f, 0.64f, -0.068f, 0.78f, -0.040f, 0.98f, -0.052f,
      1.18f, -0.020f, 1.38f, 0.02f,
    )
    val cliffBase = h * 0.935f + shiftY * 1.15f
    val fgColor = when {
      amoledNight && isNight -> AndroidColor.rgb(3, 5, 10)
      isNight -> AndroidColor.rgb(9, 13, 24)
      isWarm -> AndroidColor.argb(248, 24, 19, 29)
      else -> AndroidColor.argb(246, 20, 26, 38)
    }
    buildPolylineMountain(path, w, h, cliffPts, cliffBase, shiftFront, botY)
    paint.color = fgColor
    canvas.drawPath(path, paint)

    // Medieval castle silhouette centered on cliff plateau
    val castleCx = w * 0.52f + shiftFront
    val wallBase = cliffBase - h * 0.062f
    val wallW = w * 0.28f
    val wallH = h * 0.042f

    // Curtain wall with crenellations (merlons)
    canvas.drawRect(castleCx - wallW * 0.5f, wallBase - wallH, castleCx + wallW * 0.5f, wallBase + h * 0.02f, paint)
    val merlonCount = 9
    val merlonW = wallW / (merlonCount * 1.9f)
    for (i in 0 until merlonCount) {
      val mx = castleCx - wallW * 0.48f + i * (wallW * 0.96f / merlonCount)
      canvas.drawRect(mx, wallBase - wallH - h * 0.008f, mx + merlonW, wallBase - wallH + 1f, paint)
    }

    // Tall central keep + twin flanking watchtowers
    val keepW = w * 0.088f
    val keepH = h * 0.098f
    canvas.drawRect(castleCx - keepW * 0.5f, wallBase - keepH, castleCx + keepW * 0.5f, wallBase + 2f, paint)
    // Keep conical spire
    path.reset()
    path.moveTo(castleCx, wallBase - keepH - h * 0.036f)
    path.lineTo(castleCx + keepW * 0.58f, wallBase - keepH + 1f)
    path.lineTo(castleCx - keepW * 0.58f, wallBase - keepH + 1f)
    path.close()
    canvas.drawPath(path, paint)
    drawBannerFlag(canvas, castleCx, wallBase - keepH - h * 0.036f, h * 0.026f, w * 0.028f, timeSeconds, fgColor)

    // Left & right cylindrical watchtowers
    listOf(-wallW * 0.5f, wallW * 0.5f).forEachIndexed { idx, offset ->
      val tx = castleCx + offset
      val tw = w * 0.052f
      val th = h * (if (idx == 0) 0.078f else 0.072f)
      canvas.drawRect(tx - tw * 0.5f, wallBase - th, tx + tw * 0.5f, wallBase + h * 0.015f, paint)
      path.reset()
      path.moveTo(tx, wallBase - th - h * 0.028f)
      path.lineTo(tx + tw * 0.62f, wallBase - th + 1f)
      path.lineTo(tx - tw * 0.62f, wallBase - th + 1f)
      path.close()
      canvas.drawPath(path, paint)
      drawBannerFlag(canvas, tx, wallBase - th - h * 0.028f, h * 0.018f, w * 0.019f, timeSeconds + idx * 1.4f, fgColor)
    }

    // Subtle secondary distant rampart on the right crag
    val subX = w * 0.90f + shiftBack
    val subBase = farBase - h * 0.020f
    paint.color = when {
      amoledNight && isNight -> AndroidColor.rgb(10, 14, 24)
      isNight -> AndroidColor.rgb(18, 28, 46)
      else -> AndroidColor.argb(215, 42, 54, 74)
    }
    canvas.drawRect(subX - w * 0.030f, subBase - h * 0.036f, subX + w * 0.030f, farBase + 6f, paint)

    // Torchlit arched fortress windows
    val torchAlpha = if (isNight) 220 else if (isWarm) 170 else 78
    val flicker = 0.80f + 0.20f * sin(timeSeconds * 4.2f)
    accentPaint.color = AndroidColor.argb((torchAlpha * flicker).toInt(), 255, 198, 92)
    val winR = (w * 0.008f).coerceAtLeast(2.0f)
    listOf(
      castleCx to (wallBase - keepH * 0.72f),
      castleCx - keepW * 0.22f to (wallBase - keepH * 0.44f),
      castleCx + keepW * 0.22f to (wallBase - keepH * 0.44f),
      castleCx - wallW * 0.5f to (wallBase - h * 0.052f),
      castleCx + wallW * 0.5f to (wallBase - h * 0.048f),
    ).forEach { (wx, wy) ->
      rect.set(wx - winR, wy - winR * 1.2f, wx + winR, wy + winR * 1.4f)
      canvas.drawRoundRect(rect, winR, winR, accentPaint)
    }
  }

  private fun drawBannerFlag(
    canvas: Canvas,
    baseX: Float,
    baseY: Float,
    poleH: Float,
    flagW: Float,
    timeSeconds: Float,
    color: Int,
  ) {
    strokePaint.color = color
    strokePaint.strokeWidth = 1.4f
    canvas.drawLine(baseX, baseY, baseX, baseY - poleH, strokePaint)
    val wave = sin(timeSeconds * 3.8f) * poleH * 0.18f
    paint.color = color
    path.reset()
    path.moveTo(baseX, baseY - poleH)
    path.quadTo(baseX + flagW * 0.5f, baseY - poleH + wave, baseX + flagW, baseY - poleH + poleH * 0.12f - wave * 0.6f)
    path.lineTo(baseX, baseY - poleH + poleH * 0.28f)
    path.close()
    canvas.drawPath(path, paint)
  }
}
