package com.example.ui.weather3d

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.model.LunarPhase
import com.example.data.model.WeatherCondition
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Renders soft, volumetric, photorealistic weather icons with smooth weather-specific
 * animations (rotating sun bloom, date-accurate moon phases + twinkling stars, drifting
 * multi-layered clouds, falling glossy rain drops, swaying snowflakes, pulsing lightning,
 * and gliding mist ribbons).
 */
object WeatherIconRenderer {

  private val staticBitmapCache = ConcurrentHashMap<String, ImageBitmap>()

  fun getCachedImageBitmap(
    condition: WeatherCondition,
    isDay: Boolean,
    sizePx: Int,
    phaseOffset: Float = 0f,
    moonPhaseFraction: Double = LunarPhase.phaseFraction(),
  ): ImageBitmap {
    val clampedSize = sizePx.coerceIn(64, 224)
    val phaseBucket = ((phaseOffset % 1f + 1f) % 1f * 20f).roundToInt()
    val moonBucket = if (condition == WeatherCondition.CLEAR || condition == WeatherCondition.PARTLY_CLOUDY) {
      if (isDay) 0 else (moonPhaseFraction * 16.0).roundToInt()
    } else {
      0
    }
    val key = "${condition.name}_${isDay}_${clampedSize}_${phaseBucket}_$moonBucket"
    staticBitmapCache[key]?.let { return it }
    if (staticBitmapCache.size > 64) {
      staticBitmapCache.clear()
    }
    val created = renderBitmap(
      condition = condition,
      isDay = isDay,
      sizePx = clampedSize,
      phaseOffset = phaseOffset,
      moonPhaseFraction = moonPhaseFraction,
    ).asImageBitmap()
    staticBitmapCache[key] = created
    return created
  }

  fun renderBitmap(
    condition: WeatherCondition,
    isDay: Boolean,
    sizePx: Int = 224,
    phaseOffset: Float = 0f,
    moonPhaseFraction: Double = LunarPhase.phaseFraction(),
  ): Bitmap {
    val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    drawIcon(canvas, sizePx.toFloat(), condition, isDay, phaseOffset, moonPhaseFraction)
    return bmp
  }

  /**
   * Draws an animated weather icon directly into [canvas] inside (0, 0)..([s], [s]).
   * [phaseOffset] loops continuously over 0f..1f for silky 60fps animation.
   */
  fun drawIcon(
    canvas: Canvas,
    s: Float,
    condition: WeatherCondition,
    isDay: Boolean,
    phaseOffset: Float = 0f,
    moonPhaseFraction: Double = LunarPhase.phaseFraction(),
  ) {
    val phase = ((phaseOffset % 1f) + 1f) % 1f
    val angleRad = phase * 2f * PI.toFloat()
    val floatY = sin(angleRad) * s * 0.028f
    val driftX = cos(angleRad) * s * 0.036f
    val pulse = 0.92f + 0.12f * ((sin(angleRad) + 1f) * 0.5f)
    val twinkle = 0.45f + 0.55f * ((cos(angleRad * 2f) + 1f) * 0.5f)
    val boltFlash = when {
      phase in 0.10f..0.20f -> 1f
      phase in 0.24f..0.31f -> 0.72f
      else -> 0.25f + 0.15f * ((sin(angleRad) + 1f) * 0.5f)
    }

    canvas.save()
    canvas.translate(0f, floatY)

    when (condition) {
      WeatherCondition.CLEAR -> {
        if (isDay) {
          drawPhotorealSun(canvas, s * 0.50f, s * 0.50f, s * 0.24f, pulse, phase)
        } else {
          drawAccurateMoon(canvas, s * 0.50f, s * 0.50f, s * 0.25f, pulse, twinkle, moonPhaseFraction)
        }
      }
      WeatherCondition.PARTLY_CLOUDY -> {
        if (isDay) {
          drawPhotorealSun(canvas, s * 0.64f, s * 0.34f, s * 0.165f, pulse, phase)
        } else {
          drawAccurateMoon(canvas, s * 0.66f, s * 0.33f, s * 0.175f, pulse, twinkle, moonPhaseFraction)
        }
        drawVolumetricIconCloud(canvas, s * 0.44f + driftX, s * 0.59f, s * 0.72f, dark = false, storm = false)
      }
      WeatherCondition.CLOUDY -> {
        drawVolumetricIconCloud(canvas, s * 0.59f - driftX * 0.85f, s * 0.40f, s * 0.58f, dark = true, storm = false)
        drawVolumetricIconCloud(canvas, s * 0.44f + driftX, s * 0.57f, s * 0.74f, dark = false, storm = false)
      }
      WeatherCondition.FOG -> {
        drawVolumetricIconCloud(canvas, s * 0.49f + driftX * 0.55f, s * 0.40f, s * 0.68f, dark = false, storm = false)
        drawSoftMistRibbons(canvas, s, driftX * 1.4f)
      }
      WeatherCondition.DRIZZLE -> {
        drawVolumetricIconCloud(canvas, s * 0.50f + driftX * 0.45f, s * 0.40f, s * 0.70f, dark = false, storm = false)
        drawGlossyRainDrops(canvas, s, count = 3, heavy = false, dropProgress = phase)
      }
      WeatherCondition.RAIN -> {
        drawVolumetricIconCloud(canvas, s * 0.50f + driftX * 0.45f, s * 0.38f, s * 0.74f, dark = true, storm = false)
        drawGlossyRainDrops(canvas, s, count = 4, heavy = false, dropProgress = phase)
      }
      WeatherCondition.HEAVY_RAIN -> {
        drawVolumetricIconCloud(canvas, s * 0.50f + driftX * 0.45f, s * 0.36f, s * 0.76f, dark = true, storm = true)
        drawGlossyRainDrops(canvas, s, count = 5, heavy = true, dropProgress = phase)
      }
      WeatherCondition.SNOW -> {
        drawVolumetricIconCloud(canvas, s * 0.50f + driftX * 0.4f, s * 0.38f, s * 0.72f, dark = false, storm = false)
        drawSoftSnowflakes(canvas, s, dropProgress = phase)
      }
      WeatherCondition.THUNDERSTORM -> {
        drawVolumetricIconCloud(canvas, s * 0.50f + driftX * 0.4f, s * 0.34f, s * 0.76f, dark = true, storm = true, flash = boltFlash)
        drawForkedLightningIcon(canvas, s, boltFlash)
        drawGlossyRainDrops(canvas, s, count = 2, heavy = true, dropProgress = phase)
      }
    }

    canvas.restore()
  }

  private fun drawPhotorealSun(
    canvas: Canvas,
    cx: Float,
    cy: Float,
    r: Float,
    pulse: Float,
    phase: Float,
  ) {
    // 1. Wide soft atmospheric bloom
    val outerGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      shader = RadialGradient(
        cx,
        cy,
        r * 2.15f * pulse,
        intArrayOf(
          AndroidColor.argb(148, 255, 232, 138),
          AndroidColor.argb(66, 251, 180, 56),
          AndroidColor.argb(20, 245, 130, 18),
          AndroidColor.TRANSPARENT,
        ),
        floatArrayOf(0.22f, 0.48f, 0.74f, 1f),
        Shader.TileMode.CLAMP,
      )
    }
    canvas.drawCircle(cx, cy, r * 2.15f * pulse, outerGlow)

    // 2. Gently rotating feathered soft corona rays
    canvas.save()
    canvas.rotate(phase * 360f * 0.25f, cx, cy)
    val rayPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    val rayPath = Path()
    val rayCount = 8
    val rayLen = r * 1.92f
    for (i in 0 until rayCount) {
      val a = (i * (360f / rayCount)) * PI.toFloat() / 180f
      val spread = 0.14f
      rayPath.reset()
      rayPath.moveTo(cx, cy)
      rayPath.lineTo(cx + cos(a - spread) * rayLen, cy + sin(a - spread) * rayLen)
      rayPath.lineTo(cx + cos(a + spread) * rayLen, cy + sin(a + spread) * rayLen)
      rayPath.close()
      rayPaint.shader = RadialGradient(
        cx,
        cy,
        rayLen,
        intArrayOf(
          AndroidColor.argb(72, 255, 245, 195),
          AndroidColor.TRANSPARENT,
        ),
        floatArrayOf(0.32f, 1f),
        Shader.TileMode.CLAMP,
      )
      canvas.drawPath(rayPath, rayPaint)
    }
    canvas.restore()

    // 3. Soft feathered corona halo ring
    val corona = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      shader = RadialGradient(
        cx,
        cy,
        r * 1.48f,
        intArrayOf(
          AndroidColor.argb(190, 255, 250, 224),
          AndroidColor.argb(95, 254, 215, 102),
          AndroidColor.TRANSPARENT,
        ),
        floatArrayOf(0.42f, 0.76f, 1f),
        Shader.TileMode.CLAMP,
      )
    }
    canvas.drawCircle(cx, cy, r * 1.48f, corona)

    // 4. Soft glowing photosphere orb
    val orb = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      shader = RadialGradient(
        cx - r * 0.24f,
        cy - r * 0.26f,
        r * 1.28f,
        intArrayOf(
          AndroidColor.rgb(255, 255, 245),
          AndroidColor.rgb(255, 228, 128),
          AndroidColor.rgb(249, 166, 36),
          AndroidColor.rgb(228, 114, 18),
        ),
        floatArrayOf(0f, 0.42f, 0.78f, 1f),
        Shader.TileMode.CLAMP,
      )
    }
    canvas.drawCircle(cx, cy, r, orb)

    // 5. Delicate upper-left specular warmth
    val spec = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      shader = RadialGradient(
        cx - r * 0.30f,
        cy - r * 0.32f,
        r * 0.56f,
        intArrayOf(AndroidColor.argb(150, 255, 255, 255), AndroidColor.TRANSPARENT),
        floatArrayOf(0f, 1f),
        Shader.TileMode.CLAMP,
      )
    }
    canvas.drawCircle(cx - r * 0.22f, cy - r * 0.24f, r * 0.56f, spec)
  }

  private fun drawAccurateMoon(
    canvas: Canvas,
    cx: Float,
    cy: Float,
    r: Float,
    pulse: Float,
    twinkle: Float,
    moonPhaseFraction: Double,
  ) {
    val illum = LunarPhase.illumination(moonPhaseFraction).toFloat().coerceIn(0f, 1f)
    val glowMult = 0.32f + 0.68f * illum

    val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      shader = RadialGradient(
        cx,
        cy,
        r * 1.95f * pulse,
        intArrayOf(
          AndroidColor.argb((122 * glowMult).toInt(), 196, 226, 255),
          AndroidColor.argb((42 * glowMult).toInt(), 125, 179, 245),
          AndroidColor.TRANSPARENT,
        ),
        floatArrayOf(0.24f, 0.62f, 1f),
        Shader.TileMode.CLAMP,
      )
    }
    canvas.drawCircle(cx, cy, r * 1.95f * pulse, glow)

    // Faint dark earthshine disc
    val earthshine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = AndroidColor.argb(56, 176, 204, 240)
    }
    canvas.drawCircle(cx, cy, r * 0.96f, earthshine)

    val litPath = LunarPhase.buildLitPath(cx, cy, r, moonPhaseFraction)
    if (!litPath.isEmpty) {
      val saveCount = canvas.save()
      canvas.clipPath(litPath)
      val biasX = if (moonPhaseFraction <= 0.5) r * 0.32f else -r * 0.32f
      val litPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(
          cx + biasX,
          cy + r * 0.08f,
          r * 1.32f,
          intArrayOf(
            AndroidColor.rgb(252, 253, 255),
            AndroidColor.rgb(214, 226, 244),
            AndroidColor.rgb(142, 164, 196),
          ),
          floatArrayOf(0f, 0.58f, 1f),
          Shader.TileMode.CLAMP,
        )
      }
      canvas.drawCircle(cx, cy, r, litPaint)

      // Subtle maria shading
      val maria = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.argb(44, 100, 116, 139)
      }
      canvas.drawCircle(cx + r * 0.36f, cy + r * 0.16f, r * 0.22f, maria)
      canvas.drawCircle(cx - r * 0.24f, cy - r * 0.18f, r * 0.18f, maria)
      canvas.drawCircle(cx + r * 0.18f, cy - r * 0.38f, r * 0.14f, maria)
      canvas.restoreToCount(saveCount)
    }

    // Two tiny delicate twinkling companion stars
    val starPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = AndroidColor.argb((120 + twinkle * 130).toInt().coerceIn(0, 255), 240, 249, 255)
    }
    drawFourPointStar(canvas, cx - r * 0.92f, cy - r * 0.58f, r * 0.19f * (0.85f + twinkle * 0.2f), starPaint)
    drawFourPointStar(canvas, cx - r * 0.58f, cy - r * 0.95f, r * 0.12f * (1.1f - twinkle * 0.2f), starPaint)
  }

  private fun drawFourPointStar(canvas: Canvas, x: Float, y: Float, r: Float, paint: Paint) {
    val path = Path().apply {
      moveTo(x, y - r)
      quadTo(x, y, x + r, y)
      quadTo(x, y, x, y + r)
      quadTo(x, y, x - r, y)
      quadTo(x, y, x, y - r)
      close()
    }
    canvas.drawPath(path, paint)
  }

  private fun drawVolumetricIconCloud(
    canvas: Canvas,
    cx: Float,
    cy: Float,
    width: Float,
    dark: Boolean,
    storm: Boolean,
    flash: Float = 0f,
  ) {
    // 1. Soft diffuse ambient shadow under cloud belly
    val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      shader = RadialGradient(
        cx,
        cy + width * 0.14f,
        width * 0.52f,
        intArrayOf(
          AndroidColor.argb(if (storm) 95 else 55, 8, 16, 36),
          AndroidColor.TRANSPARENT,
        ),
        floatArrayOf(0f, 1f),
        Shader.TileMode.CLAMP,
      )
    }
    canvas.save()
    canvas.scale(1f, 0.36f, cx, cy + width * 0.18f)
    canvas.drawCircle(cx, cy + width * 0.18f, width * 0.52f, shadowPaint)
    canvas.restore()

    val flashBoost = if (storm) (flash * 0.35f).coerceIn(0f, 0.35f) else 0f
    val botR: Int; val botG: Int; val botB: Int
    val topR: Int; val topG: Int; val topB: Int
    when {
      storm -> {
        botR = (46 + 90 * flashBoost).toInt().coerceAtMost(255)
        botG = (58 + 90 * flashBoost).toInt().coerceAtMost(255)
        botB = (82 + 100 * flashBoost).toInt().coerceAtMost(255)
        topR = (148 + 95 * flashBoost).toInt().coerceAtMost(255)
        topG = (163 + 85 * flashBoost).toInt().coerceAtMost(255)
        topB = (188 + 65 * flashBoost).toInt().coerceAtMost(255)
      }
      dark -> {
        botR = 96; botG = 116; botB = 144
        topR = 232; topG = 240; topB = 250
      }
      else -> {
        botR = 172; botG = 194; botB = 220
        topR = 255; topG = 255; topB = 255
      }
    }

    val puffs = listOf(
      floatArrayOf(-0.28f, 0.08f, 0.21f, 0.12f),
      floatArrayOf(-0.10f, 0.11f, 0.24f, 0.08f),
      floatArrayOf(0.12f, 0.10f, 0.24f, 0.10f),
      floatArrayOf(0.28f, 0.08f, 0.19f, 0.16f),
      floatArrayOf(-0.22f, -0.02f, 0.22f, 0.52f),
      floatArrayOf(0.22f, -0.02f, 0.20f, 0.58f),
      floatArrayOf(-0.04f, -0.07f, 0.27f, 0.72f),
      floatArrayOf(0.08f, -0.13f, 0.24f, 0.90f),
      floatArrayOf(-0.14f, -0.11f, 0.21f, 0.94f),
      floatArrayOf(0.01f, -0.18f, 0.19f, 1.00f),
    )

    val puffPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    puffs.forEach { p ->
      val px = cx + p[0] * width
      val py = cy + p[1] * width
      val pr = p[2] * width
      val t = p[3]
      val cr = (botR + (topR - botR) * t).toInt()
      val cg = (botG + (topG - botG) * t).toInt()
      val cb = (botB + (topB - botB) * t).toInt()
      val alphaCore = (205 + t * 48).toInt().coerceIn(0, 255)
      puffPaint.shader = RadialGradient(
        px - pr * 0.20f,
        py - pr * 0.26f,
        pr * 1.15f,
        intArrayOf(
          AndroidColor.argb(alphaCore, cr, cg, cb),
          AndroidColor.argb((alphaCore * 0.78f).toInt(), (cr * 0.96f).toInt(), (cg * 0.97f).toInt(), cb),
          AndroidColor.TRANSPARENT,
        ),
        floatArrayOf(0f, 0.62f, 1f),
        Shader.TileMode.CLAMP,
      )
      canvas.drawCircle(px, py, pr * 1.15f, puffPaint)
    }

    val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      shader = RadialGradient(
        cx - width * 0.04f,
        cy - width * 0.22f,
        width * 0.34f,
        intArrayOf(
          AndroidColor.argb(if (storm) 95 else 175, 255, 255, 255),
          AndroidColor.TRANSPARENT,
        ),
        floatArrayOf(0f, 1f),
        Shader.TileMode.CLAMP,
      )
    }
    canvas.drawCircle(cx - width * 0.04f, cy - width * 0.16f, width * 0.34f, rim)
  }

  private fun drawGlossyRainDrops(
    canvas: Canvas,
    s: Float,
    count: Int,
    heavy: Boolean,
    dropProgress: Float,
  ) {
    val startX = s * 0.26f
    val span = s * 0.48f
    val spacing = if (count <= 1) 0f else span / (count - 1)
    val streakPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      strokeCap = Paint.Cap.ROUND
    }
    for (i in 0 until count) {
      val local = (dropProgress + i * 0.29f) % 1f
      val alphaFade = sin(local * PI.toFloat()).coerceIn(0f, 1f)
      val x = startX + i * spacing - local * s * 0.06f
      val yTop = s * 0.54f + local * s * 0.26f
      val len = if (heavy) s * 0.18f else s * 0.135f
      val w = if (heavy) s * 0.036f else s * 0.028f
      streakPaint.strokeWidth = w
      streakPaint.shader = LinearGradient(
        x + len * 0.16f,
        yTop,
        x,
        yTop + len,
        intArrayOf(
          AndroidColor.argb((35 * alphaFade).toInt(), 186, 230, 253),
          AndroidColor.argb((235 * alphaFade).toInt(), 125, 211, 252),
          AndroidColor.argb((255 * alphaFade).toInt(), 56, 189, 248),
        ),
        floatArrayOf(0f, 0.55f, 1f),
        Shader.TileMode.CLAMP,
      )
      canvas.drawLine(x + len * 0.16f, yTop, x, yTop + len, streakPaint)
    }
  }

  private fun drawSoftSnowflakes(canvas: Canvas, s: Float, dropProgress: Float) {
    val spots = listOf(0.26f, 0.42f, 0.58f, 0.74f, 0.35f)
    val flakePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    spots.forEachIndexed { idx, fx ->
      val local = (dropProgress + idx * 0.23f) % 1f
      val fade = sin(local * PI.toFloat()).coerceIn(0f, 1f)
      val cx = s * fx + sin(local * 2f * PI.toFloat() + idx * 1.4f) * s * 0.048f
      val cy = s * 0.54f + local * s * 0.34f
      val rad = s * (if (idx % 2 == 0) 0.048f else 0.036f)
      flakePaint.shader = RadialGradient(
        cx,
        cy,
        rad,
        intArrayOf(
          AndroidColor.argb((248 * fade).toInt(), 255, 255, 255),
          AndroidColor.argb((175 * fade).toInt(), 224, 242, 254),
          AndroidColor.TRANSPARENT,
        ),
        floatArrayOf(0f, 0.55f, 1f),
        Shader.TileMode.CLAMP,
      )
      canvas.drawCircle(cx, cy, rad, flakePaint)
    }
  }

  private fun drawForkedLightningIcon(canvas: Canvas, s: Float, flash: Float) {
    val path = Path().apply {
      moveTo(s * 0.53f, s * 0.48f)
      lineTo(s * 0.43f, s * 0.67f)
      lineTo(s * 0.52f, s * 0.68f)
      lineTo(s * 0.44f, s * 0.91f)
      lineTo(s * 0.62f, s * 0.64f)
      lineTo(s * 0.52f, s * 0.63f)
      close()
    }
    // Hardware-safe soft outer glow using wide translucent stroke (no BlurMaskFilter stalls)
    val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.STROKE
      strokeWidth = s * 0.075f
      strokeJoin = Paint.Join.ROUND
      color = AndroidColor.argb((175 * flash).toInt().coerceIn(0, 255), 147, 197, 253)
    }
    val core = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      alpha = (165 + 90 * flash).toInt().coerceIn(0, 255)
      shader = LinearGradient(
        s * 0.45f,
        s * 0.48f,
        s * 0.56f,
        s * 0.91f,
        AndroidColor.WHITE,
        AndroidColor.rgb(253, 224, 71),
        Shader.TileMode.CLAMP,
      )
    }
    canvas.drawPath(path, glow)
    canvas.drawPath(path, core)
  }

  private fun drawSoftMistRibbons(canvas: Canvas, s: Float, driftX: Float) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val rows = listOf(0.60f to 0.72f, 0.71f to 0.64f, 0.82f to 0.56f)
    rows.forEachIndexed { idx, (ry, widthFrac) ->
      val shift = if (idx % 2 == 0) driftX else -driftX
      val left = s * (0.5f - widthFrac * 0.5f) + shift
      val right = s * (0.5f + widthFrac * 0.5f) + shift
      val cy = s * ry
      paint.shader = LinearGradient(
        left,
        cy,
        right,
        cy,
        intArrayOf(
          AndroidColor.TRANSPARENT,
          AndroidColor.argb(195, 226, 232, 240),
          AndroidColor.TRANSPARENT,
        ),
        floatArrayOf(0f, 0.5f, 1f),
        Shader.TileMode.CLAMP,
      )
      canvas.drawRoundRect(
        left,
        cy - s * 0.036f,
        right,
        cy + s * 0.036f,
        s * 0.036f,
        s * 0.036f,
        paint,
      )
    }
  }
}

@Composable
fun RealisticWeatherIcon(
  condition: WeatherCondition,
  isDay: Boolean,
  modifier: Modifier = Modifier,
  size: Dp = 64.dp,
  phaseOffset: Float = 0f,
  animate: Boolean = false,
  moonPhaseFraction: Double? = null,
) {
  val effectiveMoonPhase = remember(moonPhaseFraction) {
    moonPhaseFraction ?: LunarPhase.phaseFraction()
  }

  if (animate) {
    val transition = rememberInfiniteTransition(label = "weather_icon_anim")
    val animPhase by transition.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(
        animation = tween(durationMillis = 2600, easing = LinearEasing),
        repeatMode = RepeatMode.Restart,
      ),
      label = "weather_icon_phase",
    )
    ComposeCanvas(
      modifier = modifier
        .size(size)
        .semantics { contentDescription = condition.labelTr },
    ) {
      drawIntoCanvas { canvas ->
        WeatherIconRenderer.drawIcon(
          canvas = canvas.nativeCanvas,
          s = this.size.minDimension,
          condition = condition,
          isDay = isDay,
          phaseOffset = animPhase + phaseOffset,
          moonPhaseFraction = effectiveMoonPhase,
        )
      }
    }
  } else {
    val density = LocalDensity.current.density
    val sizePx = remember(size, density) { (size.value * density).roundToInt().coerceIn(64, 224) }
    val bitmap =
      remember(condition, isDay, sizePx, phaseOffset, effectiveMoonPhase) {
        WeatherIconRenderer.getCachedImageBitmap(
          condition = condition,
          isDay = isDay,
          sizePx = sizePx,
          phaseOffset = phaseOffset,
          moonPhaseFraction = effectiveMoonPhase,
        )
      }
    Image(
      bitmap = bitmap,
      contentDescription = condition.labelTr,
      modifier = modifier.size(size),
    )
  }
}
