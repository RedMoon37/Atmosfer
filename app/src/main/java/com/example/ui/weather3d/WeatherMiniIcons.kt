package com.example.ui.weather3d

import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Path
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Shared animated micro-icons rendered directly on Android Canvas for both
 * the Live Wallpaper HUD and Jetpack Compose WeatherHomeScreen.
 *
 * Frequencies are multiples of (2π / 2.4s) so loops wrap seamlessly.
 */
object WeatherMiniIcons {

  private const val BASE_PERIOD_SEC = 2.4f
  private const val TWO_PI = (2.0 * PI).toFloat()

  private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
  private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.STROKE
    strokeCap = Paint.Cap.ROUND
    strokeJoin = Paint.Join.ROUND
  }
  private val tempPath = Path()

  private val PIN_BLUE = AndroidColor.rgb(59, 130, 246)
  private val PIN_LIGHT = AndroidColor.rgb(191, 219, 254)
  private val ARROW_BLUE = AndroidColor.rgb(96, 165, 250)
  private val ARROW_CORE = AndroidColor.rgb(191, 219, 254)
  private val WIND_CYAN = AndroidColor.rgb(186, 230, 253)
  private val DROP_BLUE = AndroidColor.rgb(56, 189, 248)
  private val DROP_GLINT = AndroidColor.rgb(224, 242, 254)
  private val SUN_GOLD = TemperatureColorScale.SUNRISE_GOLD_ARGB
  private val SUN_CORE = AndroidColor.rgb(251, 191, 36)
  private val MOON_LIGHT = AndroidColor.rgb(226, 232, 240)
  private val MOON_CRATER = AndroidColor.rgb(148, 163, 184)
  private val FLAME_OUTER = AndroidColor.rgb(249, 115, 22)
  private val FLAME_INNER = AndroidColor.rgb(253, 224, 71)

  private fun phaseRad(animTimeSec: Float, cyclesPerPeriod: Float = 1f): Float =
    (animTimeSec / BASE_PERIOD_SEC) * TWO_PI * cyclesPerPeriod

  /** Animated blue location pin with gentle vertical bob and soft pulse ring. */
  fun drawLocationPin(canvas: Canvas, cx: Float, cy: Float, size: Float, animTimeSec: Float) {
    val ph = phaseRad(animTimeSec, 1f)
    val bobY = -sin(ph) * size * 0.06f
    val pulse = (sin(ph) * 0.5f + 0.5f)
    val r = size * 0.30f

    canvas.save()
    // Soft expanding ripple beneath the pin tip
    fillPaint.color = AndroidColor.argb((45 + (1f - pulse) * 55).toInt(), 96, 165, 250)
    canvas.drawOval(
      cx - r * (0.55f + pulse * 0.55f),
      cy + size * 0.32f - r * 0.22f,
      cx + r * (0.55f + pulse * 0.55f),
      cy + size * 0.32f + r * 0.22f,
      fillPaint,
    )

    val py = cy + bobY - size * 0.10f
    tempPath.reset()
    tempPath.moveTo(cx, py + size * 0.52f)
    tempPath.cubicTo(cx - r * 1.15f, py + r * 0.95f, cx - r * 1.15f, py - r * 0.95f, cx, py - r * 0.98f)
    tempPath.cubicTo(cx + r * 1.15f, py - r * 0.95f, cx + r * 1.15f, py + r * 0.95f, cx, py + size * 0.52f)
    tempPath.close()

    canvas.save()
    canvas.translate(0f, size * 0.055f)
    fillPaint.color = AndroidColor.argb(95, 2, 6, 23)
    canvas.drawPath(tempPath, fillPaint)
    canvas.restore()
    fillPaint.color = PIN_BLUE
    canvas.drawPath(tempPath, fillPaint)

    fillPaint.color = PIN_LIGHT
    canvas.drawCircle(cx, py - r * 0.05f, r * 0.38f, fillPaint)
    canvas.restore()
  }

  /** Animated warm sunrise sun with pulsing glow and rotating rays. */
  fun drawSunriseSun(canvas: Canvas, cx: Float, cy: Float, size: Float, animTimeSec: Float) {
    val ph = phaseRad(animTimeSec, 1f)
    val pulse = 1f + sin(ph) * 0.10f
    val coreR = size * 0.26f

    canvas.save()
    // Warm halo
    fillPaint.color = AndroidColor.argb((65 + (sin(ph) * 0.5f + 0.5f) * 45).toInt(), 253, 224, 71)
    canvas.drawCircle(cx, cy, coreR * 1.65f * pulse, fillPaint)

    // Rotating rays
    strokePaint.color = SUN_GOLD
    strokePaint.strokeWidth = (size * 0.095f).coerceAtLeast(1.1f)
    val rayInner = coreR * 1.28f
    val rayOuter = size * 0.48f * (0.94f + (sin(ph) * 0.5f + 0.5f) * 0.10f)
    val rotOffset = ph * 0.5f
    for (i in 0 until 8) {
      val ang = rotOffset + i * (TWO_PI / 8f)
      canvas.drawLine(
        cx + cos(ang) * rayInner,
        cy + sin(ang) * rayInner,
        cx + cos(ang) * rayOuter,
        cy + sin(ang) * rayOuter,
        strokePaint,
      )
    }

    // Core disc
    fillPaint.color = SUN_CORE
    canvas.drawCircle(cx, cy, coreR * 1.05f, fillPaint)
    fillPaint.color = SUN_GOLD
    canvas.drawCircle(cx - coreR * 0.12f, cy - coreR * 0.12f, coreR * 0.72f, fillPaint)
    canvas.restore()
  }

  /** Animated luminous full moon with soft breathing halo and subtle lunar craters. */
  fun drawSunsetFullMoon(canvas: Canvas, cx: Float, cy: Float, size: Float, animTimeSec: Float) {
    val ph = phaseRad(animTimeSec, 1f)
    val glowPulse = sin(ph) * 0.5f + 0.5f
    val r = size * 0.36f

    canvas.save()
    // Subtle moon glow matching low-temp/night blue tone
    fillPaint.color = AndroidColor.argb((42 + glowPulse * 48).toInt(), 96, 165, 250)
    canvas.drawCircle(cx, cy, r * (1.35f + glowPulse * 0.22f), fillPaint)

    // Full moon disc
    fillPaint.color = MOON_LIGHT
    canvas.drawCircle(cx, cy, r, fillPaint)

    // Subtle craters
    fillPaint.color = AndroidColor.argb(115, AndroidColor.red(MOON_CRATER), AndroidColor.green(MOON_CRATER), AndroidColor.blue(MOON_CRATER))
    canvas.drawCircle(cx - r * 0.30f, cy - r * 0.22f, r * 0.22f, fillPaint)
    canvas.drawCircle(cx + r * 0.26f, cy + r * 0.20f, r * 0.26f, fillPaint)
    canvas.drawCircle(cx + r * 0.14f, cy - r * 0.34f, r * 0.12f, fillPaint)
    fillPaint.color = AndroidColor.argb(95, 255, 255, 255)
    canvas.drawCircle(cx - r * 0.18f, cy - r * 0.15f, r * 0.52f, fillPaint)
    canvas.restore()
  }

  /** Animated wind icon with three gently drifting airflow lines. */
  fun drawWindSwirl(canvas: Canvas, cx: Float, cy: Float, size: Float, animTimeSec: Float) {
    val ph = phaseRad(animTimeSec, 2f)
    val halfW = size * 0.44f
    val sw = (size * 0.10f).coerceAtLeast(1.1f)
    val drift1 = sin(ph) * size * 0.08f
    val drift2 = sin(ph - 1.2f) * size * 0.09f
    val drift3 = sin(ph - 2.3f) * size * 0.07f

    canvas.save()
    strokePaint.color = WIND_CYAN
    strokePaint.strokeWidth = sw

    // Top swirl curling up
    val y1 = cy - size * 0.18f
    tempPath.reset()
    tempPath.moveTo(cx - halfW + drift1, y1)
    tempPath.lineTo(cx + halfW * 0.45f + drift1, y1)
    tempPath.cubicTo(
      cx + halfW * 0.90f + drift1, y1,
      cx + halfW * 0.90f + drift1, y1 - size * 0.24f,
      cx + halfW * 0.45f + drift1, y1 - size * 0.22f,
    )
    canvas.drawPath(tempPath, strokePaint)

    // Middle long breeze
    val y2 = cy + size * 0.03f
    canvas.drawLine(cx - halfW * 0.85f + drift2, y2, cx + halfW * 0.92f + drift2, y2, strokePaint)

    // Bottom swirl curling down
    val y3 = cy + size * 0.24f
    tempPath.reset()
    tempPath.moveTo(cx - halfW * 0.65f + drift3, y3)
    tempPath.lineTo(cx + halfW * 0.25f + drift3, y3)
    tempPath.cubicTo(
      cx + halfW * 0.62f + drift3, y3,
      cx + halfW * 0.62f + drift3, y3 + size * 0.22f,
      cx + halfW * 0.22f + drift3, y3 + size * 0.19f,
    )
    canvas.drawPath(tempPath, strokePaint)
    canvas.restore()
  }

  /**
   * Animated blue wind direction arrow pointing accurately to where wind blows TO
   * (meteorological degrees indicate where wind comes FROM, so rotated +180°).
   */
  fun drawWindDirectionArrow(
    canvas: Canvas,
    cx: Float,
    cy: Float,
    size: Float,
    windFromDeg: Int,
    animTimeSec: Float,
  ) {
    val blowingToDeg = ((windFromDeg + 180) % 360 + 360) % 360
    val ph = phaseRad(animTimeSec, 2f)
    val nudgeY = -sin(ph) * size * 0.09f
    val r = size * 0.40f

    canvas.save()
    canvas.translate(cx, cy)
    canvas.rotate(blowingToDeg.toFloat())
    canvas.translate(0f, nudgeY)

    tempPath.reset()
    tempPath.moveTo(0f, -r)
    tempPath.lineTo(r * 0.72f, r * 0.78f)
    tempPath.lineTo(0f, r * 0.36f)
    tempPath.lineTo(-r * 0.72f, r * 0.78f)
    tempPath.close()

    canvas.save()
    canvas.translate(0f, size * 0.05f)
    fillPaint.color = AndroidColor.argb(95, 2, 6, 23)
    canvas.drawPath(tempPath, fillPaint)
    canvas.restore()
    fillPaint.color = ARROW_BLUE
    canvas.drawPath(tempPath, fillPaint)

    strokePaint.color = ARROW_CORE
    strokePaint.strokeWidth = (size * 0.06f).coerceAtLeast(0.8f)
    canvas.drawLine(0f, -r * 0.75f, 0f, r * 0.25f, strokePaint)
    canvas.restore()
  }

  /** Animated cyan-blue water droplet icon replacing "Nem:" text. */
  fun drawWaterDrop(canvas: Canvas, cx: Float, cy: Float, size: Float, animTimeSec: Float) {
    val ph = phaseRad(animTimeSec, 1f)
    val scaleY = 1f + sin(ph) * 0.06f
    val scaleX = 1f - sin(ph) * 0.04f
    val r = size * 0.32f

    canvas.save()
    canvas.translate(cx, cy + sin(ph) * size * 0.04f)
    canvas.scale(scaleX, scaleY)

    tempPath.reset()
    tempPath.moveTo(0f, -r * 1.32f)
    tempPath.cubicTo(r * 1.15f, -r * 0.05f, r * 1.05f, r * 1.08f, 0f, r * 1.08f)
    tempPath.cubicTo(-r * 1.05f, r * 1.08f, -r * 1.15f, -r * 0.05f, 0f, -r * 1.32f)
    tempPath.close()

    canvas.save()
    canvas.translate(0f, size * 0.05f)
    fillPaint.color = AndroidColor.argb(90, 2, 6, 23)
    canvas.drawPath(tempPath, fillPaint)
    canvas.restore()
    fillPaint.color = DROP_BLUE
    canvas.drawPath(tempPath, fillPaint)

    // Specular highlight glint
    fillPaint.color = DROP_GLINT
    canvas.drawOval(-r * 0.42f, r * 0.02f, -r * 0.14f, r * 0.56f, fillPaint)
    canvas.restore()
  }

  /** Animated flickering flame icon replacing "UV:" text. */
  fun drawUvFlame(canvas: Canvas, cx: Float, cy: Float, size: Float, animTimeSec: Float) {
    val ph1 = phaseRad(animTimeSec, 2f)
    val ph2 = phaseRad(animTimeSec, 3f)
    val tipSway = sin(ph1) * size * 0.08f
    val stretch = 1f + sin(ph2) * 0.09f
    val r = size * 0.34f

    canvas.save()
    canvas.translate(cx, cy + r * 0.12f)
    canvas.scale(1f, stretch)

    // Outer orange flame
    tempPath.reset()
    tempPath.moveTo(tipSway, -r * 1.35f)
    tempPath.cubicTo(r * 0.95f, -r * 0.45f, r * 1.05f, r * 0.85f, 0f, r * 0.92f)
    tempPath.cubicTo(-r * 1.05f, r * 0.85f, -r * 0.95f, -r * 0.35f, tipSway, -r * 1.35f)
    tempPath.close()

    canvas.save()
    canvas.scale(1.18f, 1.12f)
    fillPaint.color = AndroidColor.argb(72, 234, 88, 12)
    canvas.drawPath(tempPath, fillPaint)
    canvas.restore()
    fillPaint.color = FLAME_OUTER
    canvas.drawPath(tempPath, fillPaint)

    // Inner bright yellow tongue
    tempPath.reset()
    tempPath.moveTo(tipSway * 0.55f, -r * 0.58f)
    tempPath.cubicTo(r * 0.52f, -r * 0.05f, r * 0.56f, r * 0.68f, 0f, r * 0.72f)
    tempPath.cubicTo(-r * 0.56f, r * 0.68f, -r * 0.52f, -r * 0.05f, tipSway * 0.55f, -r * 0.58f)
    tempPath.close()
    fillPaint.color = FLAME_INNER
    canvas.drawPath(tempPath, fillPaint)
    canvas.restore()
  }

  /** Animated leaf icon tinted by AQI status replacing "HK:" text. */
  fun drawAqiLeaf(
    canvas: Canvas,
    cx: Float,
    cy: Float,
    size: Float,
    leafColorArgb: Int,
    animTimeSec: Float,
  ) {
    val ph = phaseRad(animTimeSec, 1f)
    val swayDeg = sin(ph) * 10f
    val r = size * 0.38f

    canvas.save()
    canvas.translate(cx - r * 0.25f, cy + r * 0.45f)
    canvas.rotate(swayDeg)
    canvas.translate(r * 0.25f, -r * 0.45f)

    // Leaf body tilted diagonally
    tempPath.reset()
    tempPath.moveTo(-r * 0.70f, r * 0.78f)
    tempPath.cubicTo(-r * 0.95f, -r * 0.35f, -r * 0.05f, -r * 1.05f, r * 0.92f, -r * 0.88f)
    tempPath.cubicTo(r * 0.98f, r * 0.15f, r * 0.25f, r * 0.98f, -r * 0.70f, r * 0.78f)
    tempPath.close()

    canvas.save()
    canvas.translate(0f, size * 0.045f)
    fillPaint.color = AndroidColor.argb(85, 2, 6, 23)
    canvas.drawPath(tempPath, fillPaint)
    canvas.restore()
    fillPaint.color = leafColorArgb
    canvas.drawPath(tempPath, fillPaint)

    // Central vein
    strokePaint.color = AndroidColor.argb(190, 255, 255, 255)
    strokePaint.strokeWidth = (size * 0.07f).coerceAtLeast(0.9f)
    canvas.drawLine(-r * 0.65f, r * 0.72f, r * 0.50f, -r * 0.45f, strokePaint)
    canvas.restore()
  }
}
