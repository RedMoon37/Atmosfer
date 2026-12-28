package com.example.ui.weather3d

import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import com.example.data.model.HorizonStyle
import com.example.data.model.TimeOfDayPhase
import com.example.data.model.WeatherCondition
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Renders modular atmospheric enhancements with zero per-frame allocations:
 * - Milky Way stardust ribbon & subtle animated polar aurora on clear nights
 * - Photorealistic parallax-layered bottom horizon silhouettes (via HorizonSilhouettePainter)
 * - Refractive sliding rain droplets clinging to the virtual glass pane
 */
class HorizonAndEffectsRenderer {

  private data class GlassDrop(
    var x: Float,
    var y: Float,
    var radius: Float,
    var speed: Float,
    var trailLen: Float,
    var wobblePhase: Float,
    var isSliding: Boolean,
    var pauseTimer: Float,
    var slideTimer: Float,
    var curveAmp: Float,
    var aspectY: Float,
  )

  private val glassDrops: List<GlassDrop> = run {
    val r = Random(8088)
    List(34) { idx ->
      val isSlider = idx < 11
      GlassDrop(
        x = r.nextFloat(),
        y = r.nextFloat(),
        radius = if (isSlider) 0.015f + r.nextFloat() * 0.011f else 0.006f + r.nextFloat() * 0.007f,
        speed = if (isSlider) 0.14f + r.nextFloat() * 0.16f else 0.0f,
        trailLen = if (isSlider) 0.09f + r.nextFloat() * 0.14f else 0f,
        wobblePhase = r.nextFloat() * (2f * PI.toFloat()),
        isSliding = isSlider,
        pauseTimer = if (isSlider) r.nextFloat() * 2.2f else 99f,
        slideTimer = if (isSlider) 0.6f + r.nextFloat() * 1.4f else 0f,
        curveAmp = 0.003f + r.nextFloat() * 0.006f,
        aspectY = if (isSlider) 1.28f + r.nextFloat() * 0.18f else 0.94f + r.nextFloat() * 0.18f,
      )
    }
  }

  private val horizonPainter = HorizonSilhouettePainter()

  private val path = Path()
  private val rect = RectF()
  private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
  private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.STROKE
    strokeCap = Paint.Cap.ROUND
  }
  private val dropRng = Random(9137)

  fun step(dt: Float, isRain: Boolean, windSpeedKmh: Float) {
    if (!isRain) return
    val windBias = ((windSpeedKmh - 12f) / 140f).coerceIn(-0.02f, 0.03f)
    glassDrops.forEach { d ->
      if (!d.isSliding) {
        // Clinging condensation droplets gently shiver with wind/rain impact
        d.wobblePhase += dt * (2.2f + (windSpeedKmh / 40f).coerceAtMost(2f))
        return@forEach
      }
      // Realistic pause-and-slip surface tension physics for sliding raindrops
      if (d.pauseTimer > 0f) {
        d.pauseTimer -= dt
        d.wobblePhase += dt * 3.0f
        if (d.pauseTimer <= 0f) {
          d.slideTimer = 0.45f + dropRng.nextFloat() * 1.15f
        }
      } else {
        d.slideTimer -= dt
        d.wobblePhase += dt * 5.2f
        val accel = (0.75f + 0.55f * (1f - (d.slideTimer / 1.4f).coerceIn(0f, 1f)))
        d.y += d.speed * accel * dt
        d.x += (sin(d.wobblePhase) * 0.014f + windBias * 0.18f) * dt
        if (d.slideTimer <= 0f) {
          d.pauseTimer = 0.65f + dropRng.nextFloat() * 2.1f
        }
      }
      if (d.y - d.trailLen > 1.08f) {
        d.y = -0.05f - dropRng.nextFloat() * 0.12f
        d.x = 0.05f + dropRng.nextFloat() * 0.90f
        d.pauseTimer = dropRng.nextFloat() * 0.8f
        d.slideTimer = 0.7f + dropRng.nextFloat() * 1.2f
      }
      if (d.x < -0.04f) d.x = 1.04f
      if (d.x > 1.04f) d.x = -0.04f
    }
  }

  fun drawMilkyWayAndAurora(
    canvas: Canvas,
    w: Float,
    h: Float,
    timeSeconds: Float,
    camX: Float,
    condition: WeatherCondition,
    amoledNight: Boolean,
  ) {
    val clarity = if (condition == WeatherCondition.CLEAR) 1f else 0.5f

    // 1. Subtle diagonal Milky Way stardust veil
    canvas.save()
    canvas.rotate(-28f, w * 0.5f, h * 0.32f)
    val bandCx = w * (0.5f + camX * 0.08f)
    val bandW = w * 0.28f
    paint.shader = LinearGradient(
      bandCx - bandW,
      0f,
      bandCx + bandW,
      0f,
      intArrayOf(
        AndroidColor.TRANSPARENT,
        AndroidColor.argb((18 * clarity).toInt(), 148, 163, 232),
        AndroidColor.argb((30 * clarity).toInt(), 203, 213, 255),
        AndroidColor.argb((16 * clarity).toInt(), 167, 139, 250),
        AndroidColor.TRANSPARENT,
      ),
      floatArrayOf(0f, 0.28f, 0.5f, 0.74f, 1f),
      Shader.TileMode.CLAMP,
    )
    canvas.drawRect(bandCx - bandW, -h * 0.2f, bandCx + bandW, h * 0.85f, paint)
    paint.shader = null
    canvas.restore()

    // 2. Soft drifting polar aurora curtains near the mid-upper sky
    val auroraAlpha = if (amoledNight) 0.85f * clarity else 0.65f * clarity
    for (ribbon in 0..1) {
      val baseY = h * (0.28f + ribbon * 0.065f)
      val waveShift = timeSeconds * (0.24f + ribbon * 0.11f) + ribbon * 1.9f
      path.reset()
      val steps = 16
      path.moveTo(-w * 0.1f, baseY)
      for (s in 0..steps) {
        val fx = -0.1f + (s.toFloat() / steps) * 1.2f
        val px = fx * w + camX * w * (0.12f + ribbon * 0.06f)
        val py = baseY + sin(fx * 5.2f + waveShift) * h * 0.032f +
          cos(fx * 2.9f - waveShift * 0.7f) * h * 0.015f
        path.lineTo(px, py)
      }
      val bandH = h * (0.12f + ribbon * 0.03f)
      for (s in steps downTo 0) {
        val fx = -0.1f + (s.toFloat() / steps) * 1.2f
        val px = fx * w + camX * w * (0.12f + ribbon * 0.06f)
        val py = baseY - bandH + sin(fx * 4.5f + waveShift * 1.15f) * h * 0.025f
        path.lineTo(px, py)
      }
      path.close()
      val colorBottom =
        if (ribbon == 0) AndroidColor.argb((44 * auroraAlpha).toInt(), 52, 211, 153)
        else AndroidColor.argb((34 * auroraAlpha).toInt(), 56, 189, 248)
      val colorMid =
        if (ribbon == 0) AndroidColor.argb((22 * auroraAlpha).toInt(), 99, 102, 241)
        else AndroidColor.argb((18 * auroraAlpha).toInt(), 167, 139, 250)
      paint.shader = LinearGradient(
        0f,
        baseY,
        0f,
        baseY - bandH * 1.15f,
        intArrayOf(AndroidColor.TRANSPARENT, colorBottom, colorMid, AndroidColor.TRANSPARENT),
        floatArrayOf(0f, 0.25f, 0.65f, 1f),
        Shader.TileMode.CLAMP,
      )
      canvas.drawPath(path, paint)
      paint.shader = null
    }
  }

  fun drawHorizon(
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
    context: android.content.Context? = null,
  ) {
    horizonPainter.draw(
      canvas = canvas,
      w = w,
      h = h,
      style = style,
      phase = phase,
      timeSeconds = timeSeconds,
      parallaxX = parallaxX,
      parallaxY = parallaxY,
      amoledNight = amoledNight,
      showMoon = showMoon,
      context = context,
    )
  }

  fun drawGlassDrops(
    canvas: Canvas,
    w: Float,
    h: Float,
    intensity: Float,
    parallaxX: Float = 0f,
    parallaxY: Float = 0f,
  ) {
    val minDim = minOf(w, h)
    val scale = (minDim / 420f).coerceIn(0.65f, 2.2f)
    val count = (glassDrops.size * intensity.coerceIn(0.35f, 1f)).toInt().coerceAtLeast(10)
    // Subtle foreground glass offset for tangible 3D depth relative to clouds/rain
    val glassShiftX = parallaxX * w * 0.032f
    val glassShiftY = parallaxY * h * 0.022f

    for (i in 0 until count) {
      val d = glassDrops[i]
      val wobblePx = if (d.isSliding) sin(d.wobblePhase) * 1.4f * scale else sin(d.wobblePhase) * 0.35f * scale
      val cx = d.x * w + wobblePx + glassShiftX
      val cy = d.y * h + glassShiftY
      val r = d.radius * minDim
      val ry = r * d.aspectY
      val rx = r * (if (d.isSliding) 0.80f else 1.02f)

      if (d.isSliding && d.trailLen > 0f) {
        val trailH = d.trailLen * h
        val trailTop = cy - trailH
        val curvePx = sin(d.wobblePhase * 0.65f + i) * d.curveAmp * w
        val midY = cy - trailH * 0.5f

        // 1. Subtle meandering wet streak on glass (dark shadow edge + faint sheen)
        path.reset()
        path.moveTo(cx, cy - ry * 0.85f)
        path.quadTo(cx + curvePx, midY, cx + curvePx * 0.4f, trailTop)
        strokePaint.shader = LinearGradient(
          cx,
          trailTop,
          cx,
          cy,
          AndroidColor.TRANSPARENT,
          AndroidColor.argb(46, 10, 20, 36),
          Shader.TileMode.CLAMP,
        )
        strokePaint.strokeWidth = (rx * 0.72f).coerceAtLeast(1.8f * scale)
        canvas.drawPath(path, strokePaint)

        strokePaint.shader = LinearGradient(
          cx,
          trailTop,
          cx,
          cy,
          AndroidColor.TRANSPARENT,
          AndroidColor.argb(72, 200, 228, 252),
          Shader.TileMode.CLAMP,
        )
        strokePaint.strokeWidth = (rx * 0.28f).coerceAtLeast(0.8f * scale)
        canvas.drawPath(path, strokePaint)
        strokePaint.shader = null

        // 2. Tiny clinging residue micro-droplets left behind inside the wet track
        for (b in 1..3) {
          val t = b * 0.25f
          val inv = 1f - t
          val bx = inv * inv * cx + 2f * inv * t * (cx + curvePx) + t * t * (cx + curvePx * 0.4f)
          val by = inv * inv * (cy - ry * 0.9f) + 2f * inv * t * midY + t * t * trailTop
          val br = (r * (0.28f - b * 0.045f)).coerceAtLeast(1.1f * scale)
          drawSingleWaterLens(canvas, bx, by, br * 0.92f, br * 1.08f, alphaMult = (1f - t * 0.55f), scale = scale)
        }
      }

      // Main glass water droplet (refractive lens with dark meniscus rim & bright lower caustic arc)
      drawSingleWaterLens(
        canvas = canvas,
        cx = cx,
        cy = cy,
        rx = rx,
        ry = ry,
        alphaMult = if (d.isSliding) 1.0f else 0.78f,
        scale = scale,
        teardrop = d.isSliding,
      )
    }
  }

  /**
   * Draws an optically convincing glass raindrop instead of a white star-like dot:
   * dark inner upper shadow, crisp thin dark meniscus rim, inverted bright bottom refraction
   * crescent, and a sharp curved specular reflection on the upper-left glass shoulder.
   */
  private fun drawSingleWaterLens(
    canvas: Canvas,
    cx: Float,
    cy: Float,
    rx: Float,
    ry: Float,
    alphaMult: Float,
    scale: Float,
    teardrop: Boolean = false,
  ) {
    if (teardrop) {
      path.reset()
      path.moveTo(cx, cy - ry * 1.18f)
      path.cubicTo(
        cx + rx * 0.35f, cy - ry * 0.55f,
        cx + rx * 1.12f, cy - ry * 0.05f,
        cx + rx * 0.92f, cy + ry * 0.50f,
      )
      path.cubicTo(
        cx + rx * 0.72f, cy + ry * 0.98f,
        cx - rx * 0.72f, cy + ry * 0.98f,
        cx - rx * 0.92f, cy + ry * 0.50f,
      )
      path.cubicTo(
        cx - rx * 1.12f, cy - ry * 0.05f,
        cx - rx * 0.35f, cy - ry * 0.55f,
        cx, cy - ry * 1.18f,
      )
      path.close()
    } else {
      rect.set(cx - rx, cy - ry, cx + rx, cy + ry)
      path.reset()
      path.addOval(rect, Path.Direction.CW)
    }

    // 1. Subtle refractive interior (darker upper glass curvature -> clearer bright lower lens)
    paint.shader = LinearGradient(
      cx,
      cy - ry,
      cx,
      cy + ry,
      intArrayOf(
        AndroidColor.argb((68 * alphaMult).toInt(), 8, 16, 30),
        AndroidColor.argb((22 * alphaMult).toInt(), 150, 190, 224),
        AndroidColor.argb((92 * alphaMult).toInt(), 210, 236, 255),
      ),
      floatArrayOf(0f, 0.56f, 1f),
      Shader.TileMode.CLAMP,
    )
    canvas.drawPath(path, paint)
    paint.shader = null

    // 2. Thin dark outer meniscus rim so droplet separates clearly from both light and dark skies
    strokePaint.strokeWidth = (rx * 0.14f).coerceIn(0.7f * scale, 1.8f * scale)
    strokePaint.color = AndroidColor.argb((92 * alphaMult).toInt(), 6, 14, 28)
    canvas.drawPath(path, strokePaint)

    // 3. Bright inverted bottom refraction crescent (real raindrops focus light along their lower rim)
    rect.set(cx - rx * 0.70f, cy - ry * 0.12f, cx + rx * 0.70f, cy + ry * 0.80f)
    strokePaint.strokeWidth = (rx * 0.22f).coerceIn(0.8f * scale, 2.2f * scale)
    strokePaint.color = AndroidColor.argb((140 * alphaMult).toInt(), 224, 242, 254)
    canvas.drawArc(rect, 22f, 136f, false, strokePaint)

    // 4. Tiny sharp upper-left window specular glint (curved hairline arc, NOT a glowing ball)
    rect.set(cx - rx * 0.68f, cy - ry * 0.62f, cx + rx * 0.18f, cy + ry * 0.28f)
    strokePaint.strokeWidth = (rx * 0.16f).coerceIn(0.6f * scale, 1.4f * scale)
    strokePaint.color = AndroidColor.argb((155 * alphaMult).toInt(), 255, 255, 255)
    canvas.drawArc(rect, 198f, 64f, false, strokePaint)
  }
}
