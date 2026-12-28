package com.example.ui.weather3d

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.os.Looper
import androidx.compose.ui.graphics.toArgb
import com.example.R
import com.example.data.model.HorizonStyle
import com.example.data.model.LunarPhase
import com.example.data.model.Season
import com.example.data.model.TimeOfDayPhase
import com.example.data.model.WeatherCondition
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Shared high-craft volumetric 3D weather renderer using native Android Canvas shaders.
 * Drives both the 60fps Home Screen Live Wallpaper (WallpaperService) and the in-app
 * Compose 3D preview (Weather3dSceneCanvas) with identical photorealistic shading,
 * smooth delta-time physics, and zero per-frame object churn.
 */
class AtmosphereSceneRenderer(context: Context? = null) {

  private val appContext: Context? = context?.applicationContext
  private val horizonEffects = HorizonAndEffectsRenderer()
  private var moonBitmap: Bitmap? = null
  private val moonSrcRect = Rect()
  private val moonDstRect = RectF()
  private val moonPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
  private val earthshinePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
    // Cool dimmed bluish-slate earthshine tint over the real lunar photograph
    val cm = ColorMatrix(
      floatArrayOf(
        0.28f, 0f, 0f, 0f, 12f,
        0f, 0.34f, 0f, 0f, 20f,
        0f, 0f, 0.46f, 0f, 36f,
        0f, 0f, 0f, 0.62f, 0f,
      ),
    )
    colorFilter = ColorMatrixColorFilter(cm)
  }

  private data class CloudPuff(
    val ox: Float,
    val oy: Float,
    val r: Float,
    val shadeBias: Float, // -1 (dark belly) .. +1 (bright sunlit crest)
  )

  private data class VolumetricCloud(
    var x: Float,      // normalized -1.8 .. 1.8
    val y: Float,      // normalized vertical slot
    val z: Float,      // depth 0.55 (near) .. 2.0 (far)
    val scale: Float,
    val speed: Float,
    val puffs: List<CloudPuff>,
  )

  private data class Particle(
    var x: Float,      // normalized -1.3 .. 1.3
    var y: Float,      // normalized -1.3 .. 1.3
    var z: Float,      // depth 0.25 (near) .. 2.1 (far)
    var speedY: Float,
    var speedX: Float,
    var size: Float,
    var phase: Float,
    var spin: Float,
  )

  private data class SplashRing(
    var x: Float,
    var y: Float,
    var z: Float,
    var age: Float,
    val maxAge: Float,
  )

  private data class Star(
    val x: Float,
    val y: Float,
    val size: Float,
    val phase: Float,
    val brightness: Float,
    val tintWarm: Boolean,
  )

  private data class SeasonalParticle(
    var x: Float,
    var y: Float,
    var z: Float,
    var speedX: Float,
    var speedY: Float,
    var size: Float,
    var phase: Float,
    var spin: Float,
    val colorIdx: Int,
  )

  private data class WindRibbon(
    var x: Float,
    val y: Float,
    val length: Float,
    val speed: Float,
    val phase: Float,
    val amp: Float,
  )

  private var configuredKey: String = ""
  private var clouds: MutableList<VolumetricCloud> = mutableListOf()
  private var particles: MutableList<Particle> = mutableListOf()
  private var seasonalParticles: MutableList<SeasonalParticle> = mutableListOf()
  private var windRibbons: MutableList<WindRibbon> = mutableListOf()
  private var splashes: MutableList<SplashRing> = mutableListOf()
  private var stars: MutableList<Star> = mutableListOf()

  private var timeSeconds: Float = 0f
  val currentAnimTimeSec: Float
    get() = timeSeconds
  private var lightningTimer: Float = 2.8f
  private var lightningAge: Float = 99f
  private var lightningSeedX: Float = 0.48f
  private var shootingStarTimer: Float = 5.5f
  private var shootingStarAge: Float = 99f
  private var shootingStarStartX: Float = 0.2f
  private var shootingStarStartY: Float = 0.14f

  private val rng = Random(2026)

  // Reusable paints & paths to avoid per-frame allocations
  private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
  private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
  private val puffPaint = Paint(Paint.ANTI_ALIAS_FLAG)
  private val rayPaint = Paint(Paint.ANTI_ALIAS_FLAG)
  private val streakPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
  private val splashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
  private val boltGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.STROKE
    strokeCap = Paint.Cap.ROUND
    strokeJoin = Paint.Join.ROUND
  }
  private val boltCorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.STROKE
    strokeCap = Paint.Cap.ROUND
    strokeJoin = Paint.Join.ROUND
  }
  private val starPaint = Paint(Paint.ANTI_ALIAS_FLAG)
  private val snowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
  private val fogPaint = Paint(Paint.ANTI_ALIAS_FLAG)
  private val celestialTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    textAlign = Paint.Align.CENTER
    typeface = android.graphics.Typeface.DEFAULT_BOLD
  }
  private val seasonalPaint = Paint(Paint.ANTI_ALIAS_FLAG)
  private val windRibbonPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.STROKE
    strokeCap = Paint.Cap.ROUND
  }
  private val tempPath = Path()
  private val tempRect = RectF()

  private var cachedSkyW: Int = -1
  private var cachedSkyH: Int = -1
  private var cachedSkyKey: String = ""
  private var cachedSkyShader: LinearGradient? = null

  fun invalidateSizeCache() {
    cachedSkyW = -1
    cachedSkyH = -1
    cachedSkyShader = null
  }

  private fun ensureConfigured(
    condition: WeatherCondition,
    phase: TimeOfDayPhase,
    intensity: Float,
  ) {
    val clamped = intensity.coerceIn(0.2f, 1f)
    val key = "${condition.name}_${phase.name}_${(clamped * 20).toInt()}"
    if (key == configuredKey) return
    configuredKey = key

    val seedRng = Random(condition.ordinal * 733 + phase.ordinal * 41)

    // Build realistic multi-puff volumetric clouds
    val cloudCount =
      when (condition) {
        WeatherCondition.CLEAR -> 0
        WeatherCondition.PARTLY_CLOUDY -> 5
        WeatherCondition.CLOUDY -> 9
        WeatherCondition.FOG -> 6
        WeatherCondition.DRIZZLE -> 7
        WeatherCondition.RAIN -> 8
        WeatherCondition.HEAVY_RAIN, WeatherCondition.THUNDERSTORM -> 10
        WeatherCondition.SNOW -> 7
      }

    clouds = MutableList(cloudCount) { idx ->
      val z = 0.60f + (idx.toFloat() / cloudCount.coerceAtLeast(1)) * 1.25f
      val spread = if (condition == WeatherCondition.PARTLY_CLOUDY) 0.42f else 0.62f
      val yBase = -0.78f + seedRng.nextFloat() * spread
      VolumetricCloud(
        x = seedRng.nextFloat() * 3.0f - 1.5f,
        y = yBase,
        z = z,
        scale = 0.72f + seedRng.nextFloat() * 0.58f,
        speed = (0.020f + seedRng.nextFloat() * 0.024f) / z,
        puffs = buildCloudPuffs(seedRng, dramatic = condition == WeatherCondition.THUNDERSTORM || condition == WeatherCondition.HEAVY_RAIN),
      )
    }

    // Build depth-sorted precipitation / bokeh particles
    val particleCount =
      when (condition) {
        WeatherCondition.HEAVY_RAIN, WeatherCondition.THUNDERSTORM -> (170 * clamped).toInt()
        WeatherCondition.RAIN -> (120 * clamped).toInt()
        WeatherCondition.DRIZZLE -> (70 * clamped).toInt()
        WeatherCondition.SNOW -> (110 * clamped).toInt()
        WeatherCondition.CLEAR -> if (phase.isNightLike) 0 else (34 * clamped).toInt()
        WeatherCondition.PARTLY_CLOUDY -> (26 * clamped).toInt()
        else -> (20 * clamped).toInt()
      }

    particles = MutableList(particleCount) {
      Particle(
        x = seedRng.nextFloat() * 2.6f - 1.3f,
        y = seedRng.nextFloat() * 2.6f - 1.3f,
        z = 0.28f + seedRng.nextFloat() * 1.85f,
        speedY = 0.52f + seedRng.nextFloat() * 0.85f,
        speedX = (seedRng.nextFloat() - 0.5f) * 0.14f,
        size = 0.65f + seedRng.nextFloat() * 1.25f,
        phase = seedRng.nextFloat() * (2f * PI.toFloat()),
        spin = (seedRng.nextFloat() - 0.5f) * 1.8f,
      )
    }

    // Multi-tier starfield for twilight/night
    val starCount = if (phase.isNightLike) 115 else 0
    stars = MutableList(starCount) {
      val bright = seedRng.nextFloat() > 0.84f
      Star(
        x = seedRng.nextFloat(),
        y = seedRng.nextFloat() * 0.78f,
        size = if (bright) 2.2f + seedRng.nextFloat() * 1.6f else 0.7f + seedRng.nextFloat() * 1.3f,
        phase = seedRng.nextFloat() * 2f * PI.toFloat(),
        brightness = if (bright) 0.85f + seedRng.nextFloat() * 0.15f else 0.30f + seedRng.nextFloat() * 0.55f,
        tintWarm = seedRng.nextFloat() > 0.7f,
      )
    }

    splashes = MutableList(22) { SplashRing(0f, 0.82f, 1f, 99f, 0.55f) }

    seasonalParticles = MutableList(22) { idx ->
      SeasonalParticle(
        x = seedRng.nextFloat() * 2.6f - 1.3f,
        y = seedRng.nextFloat() * 2.6f - 1.3f,
        z = 0.55f + seedRng.nextFloat() * 1.15f,
        speedX = 0.08f + seedRng.nextFloat() * 0.14f,
        speedY = 0.07f + seedRng.nextFloat() * 0.12f,
        size = 0.75f + seedRng.nextFloat() * 0.9f,
        phase = seedRng.nextFloat() * (2f * PI.toFloat()),
        spin = (seedRng.nextFloat() - 0.5f) * 2.6f,
        colorIdx = idx % 4,
      )
    }

    windRibbons = MutableList(7) { idx ->
      WindRibbon(
        x = seedRng.nextFloat() * 2.8f - 1.4f,
        y = 0.22f + (idx / 7f) * 0.68f + seedRng.nextFloat() * 0.05f,
        length = 0.22f + seedRng.nextFloat() * 0.24f,
        speed = 0.42f + seedRng.nextFloat() * 0.38f,
        phase = seedRng.nextFloat() * (2f * PI.toFloat()),
        amp = 0.012f + seedRng.nextFloat() * 0.018f,
      )
    }
  }

  private fun buildCloudPuffs(r: Random, dramatic: Boolean): List<CloudPuff> {
    val puffs = mutableListOf<CloudPuff>()
    // Flat dense ambient-occluded lower shelf
    val baseCount = if (dramatic) 6 else 5
    for (i in 0 until baseCount) {
      val t = i.toFloat() / (baseCount - 1).coerceAtLeast(1) - 0.5f
      puffs.add(
        CloudPuff(
          ox = t * 0.82f + (r.nextFloat() - 0.5f) * 0.08f,
          oy = 0.08f + r.nextFloat() * 0.08f,
          r = 0.17f + r.nextFloat() * 0.08f,
          shadeBias = -0.75f + r.nextFloat() * 0.25f,
        ),
      )
    }
    // Mid billowing body puffs
    val midCount = if (dramatic) 6 else 5
    for (i in 0 until midCount) {
      val t = i.toFloat() / (midCount - 1).coerceAtLeast(1) - 0.5f
      val arc = 1f - t * t * 3.1f
      puffs.add(
        CloudPuff(
          ox = t * 0.68f + (r.nextFloat() - 0.5f) * 0.1f,
          oy = -0.02f - arc.coerceAtLeast(0f) * (0.14f + r.nextFloat() * 0.08f),
          r = 0.18f + arc.coerceAtLeast(0f) * 0.11f,
          shadeBias = 0.05f + arc * 0.35f,
        ),
      )
    }
    // Bright sunlit / silver-lining crowns
    for (i in 0 until 4) {
      val t = (i - 1.5f) * 0.22f + (r.nextFloat() - 0.5f) * 0.07f
      val heightBoost = if (i == 1 || i == 2) 0.24f else 0.15f
      puffs.add(
        CloudPuff(
          ox = t,
          oy = -heightBoost - r.nextFloat() * 0.09f,
          r = 0.14f + r.nextFloat() * 0.09f,
          shadeBias = 0.85f + r.nextFloat() * 0.15f,
        ),
      )
    }
    return puffs
  }

  /**
   * Advances simulation physics using smooth wall-clock delta time.
   */
  fun step(
    dtSeconds: Float,
    condition: WeatherCondition,
    phase: TimeOfDayPhase,
    intensity: Float,
    windSpeedKmh: Float = 12f,
    season: Season = Season.fromDate(),
  ) {
    ensureConfigured(condition, phase, intensity)
    val dt = dtSeconds.coerceIn(0f, 0.05f)
    timeSeconds += dt

    val windFactor = (windSpeedKmh / 24f).coerceIn(0.18f, 2.8f)
    val gust = 0.76f + 0.24f * sin(timeSeconds * 0.82f)
    val effectiveWind = windFactor * gust

    clouds.forEach { cloud ->
      cloud.x += cloud.speed * (0.45f + effectiveWind * 0.85f) * dt
      if (cloud.x > 1.75f) cloud.x = -1.75f
    }

    val isRain =
      condition == WeatherCondition.DRIZZLE ||
        condition == WeatherCondition.RAIN ||
        condition == WeatherCondition.HEAVY_RAIN ||
        condition == WeatherCondition.THUNDERSTORM
    val isSnow = condition == WeatherCondition.SNOW

    particles.forEachIndexed { idx, p ->
      when {
        isRain -> {
          val mult =
            when (condition) {
              WeatherCondition.HEAVY_RAIN, WeatherCondition.THUNDERSTORM -> 2.1f
              WeatherCondition.RAIN -> 1.55f
              else -> 1.15f
            }
          p.y += (p.speedY * mult / p.z) * dt
          p.x -= ((0.08f + effectiveWind * 0.24f) / p.z) * dt
          if (p.y > 1.22f) {
            val splash = splashes[idx % splashes.size]
            splash.x = p.x
            splash.y = 0.80f + ((p.z - 0.5f) * 0.08f).coerceIn(-0.08f, 0.12f)
            splash.z = p.z.coerceIn(0.6f, 1.8f)
            splash.age = 0f
            p.y = -1.25f - rng.nextFloat() * 0.25f
            p.x = rng.nextFloat() * 2.7f - 1.2f
          }
          if (p.x < -1.35f) p.x = 1.35f
        }
        isSnow -> {
          p.y += (p.speedY * 0.24f / p.z) * dt
          p.x += (sin(timeSeconds * 0.95f + p.phase) * 0.14f / p.z - effectiveWind * 0.09f / p.z) * dt
          if (p.y > 1.2f) {
            p.y = -1.2f
            p.x = rng.nextFloat() * 2.6f - 1.3f
          }
          if (p.x > 1.35f) p.x = -1.35f
          if (p.x < -1.35f) p.x = 1.35f
        }
        else -> {
          p.y -= (0.032f / p.z) * dt
          p.x += (p.speedX * 0.18f - effectiveWind * 0.045f / p.z) * dt
          if (p.y < -1.2f) p.y = 1.2f
          if (p.x > 1.3f) p.x = -1.3f
          if (p.x < -1.3f) p.x = 1.3f
        }
      }
    }

    // Seasonal ambient particles (petals / fireflies / leaves / frost sparkles)
    seasonalParticles.forEach { sp ->
      when (season) {
        Season.SPRING, Season.AUTUMN -> {
          val fallMult = if (season == Season.AUTUMN) 1.25f else 0.85f
          sp.y += (sp.speedY * fallMult / sp.z) * dt
          sp.x += (sin(timeSeconds * 1.1f + sp.phase) * 0.09f - sp.speedX * effectiveWind * 1.15f) / sp.z * dt
          sp.phase += sp.spin * dt
          if (sp.y > 1.25f) {
            sp.y = -1.25f
            sp.x = rng.nextFloat() * 2.6f - 1.3f
          }
          if (sp.x < -1.35f) sp.x = 1.35f
          if (sp.x > 1.35f) sp.x = -1.35f
        }
        Season.SUMMER -> {
          sp.y += sin(timeSeconds * 0.7f + sp.phase) * 0.025f * dt
          sp.x += (cos(timeSeconds * 0.55f + sp.phase) * 0.025f - effectiveWind * 0.04f) / sp.z * dt
          if (sp.x < -1.3f) sp.x = 1.3f
          if (sp.x > 1.3f) sp.x = -1.3f
        }
        Season.WINTER -> {
          sp.y += (sp.speedY * 0.65f / sp.z) * dt
          sp.x += (sin(timeSeconds * 0.8f + sp.phase) * 0.05f - effectiveWind * 0.08f) / sp.z * dt
          if (sp.y > 1.2f) {
            sp.y = -1.2f
            sp.x = rng.nextFloat() * 2.6f - 1.3f
          }
          if (sp.x < -1.35f) sp.x = 1.35f
        }
      }
    }

    // Wind ribbons sweep smoothly across the sky
    windRibbons.forEach { wr ->
      wr.x += wr.speed * (0.55f + effectiveWind * 0.95f) * dt
      if (wr.x > 1.45f) wr.x = -1.45f
    }

    splashes.forEach { s ->
      if (s.age < s.maxAge) s.age += dt
    }
    horizonEffects.step(dt, isRain, windSpeedKmh)

    if (condition == WeatherCondition.THUNDERSTORM) {
      lightningAge += dt
      lightningTimer -= dt
      if (lightningTimer <= 0f) {
        lightningAge = 0f
        lightningSeedX = 0.22f + rng.nextFloat() * 0.56f
        lightningTimer = 3.2f + rng.nextFloat() * 4.0f
      }
    } else {
      lightningAge = 99f
    }

    if (phase.isNightLike && (condition == WeatherCondition.CLEAR || condition == WeatherCondition.PARTLY_CLOUDY)) {
      shootingStarAge += dt
      shootingStarTimer -= dt
      if (shootingStarTimer <= 0f) {
        shootingStarAge = 0f
        shootingStarStartX = 0.15f + rng.nextFloat() * 0.55f
        shootingStarStartY = 0.08f + rng.nextFloat() * 0.22f
        shootingStarTimer = 6.5f + rng.nextFloat() * 6.5f
      }
    } else {
      shootingStarAge = 99f
    }
  }

  /**
   * Renders the complete 3D atmospheric scene directly to [canvas].
   * Pass [customBackdrop] when the user has selected their own wallpaper photo via Photo Picker.
   * Pass [parallaxX] in -0.5f..0.5f (from WallpaperService.onOffsetsChanged) for 3D swipe depth.
   */
  fun draw(
    canvas: Canvas,
    width: Float,
    height: Float,
    condition: WeatherCondition,
    phase: TimeOfDayPhase,
    intensity: Float = 0.85f,
    drawSkyBackdrop: Boolean = true,
    customBackdrop: Bitmap? = null,
    parallaxX: Float = 0f,
    parallaxY: Float = 0f,
    nowMillis: Long = System.currentTimeMillis(),
    sunriseLabel: String? = null,
    sunsetLabel: String? = null,
    showMoon: Boolean = phase.isNightLike,
    windSpeedKmh: Float = 12f,
    season: Season = Season.fromDate(nowMillis),
    horizonStyle: HorizonStyle = HorizonStyle.MOUNTAINS,
    amoledNightMode: Boolean = false,
    enableGlassDrops: Boolean = true,
    enableNightAurora: Boolean = true,
    celestialSizeScale: Float = 1.0f,
    celestialCenterY: Float? = null,
    customBackdropTopY: Float? = null,
    customBackdropZoom: Float = 1.0f,
    customBackdropOffsetX: Float = 0.0f,
    customBackdropOffsetY: Float = 0.0f,
  ) {
    ensureConfigured(condition, phase, intensity)
    if (width <= 1f || height <= 1f) return

    val palette = AtmospherePalette.forState(phase, condition)
    val cx = width * 0.5f
    val cy = height * 0.45f
    val camX = sin(timeSeconds * 0.28f) * 0.028f + parallaxX * 0.85f
    val camY = cos(timeSeconds * 0.22f) * 0.016f + parallaxY * 0.55f

    // 1. Background (user's photo fitted cleanly below the HUD panel OR full atmospheric sky)
    val safeBackdrop = customBackdrop?.takeIf { !it.isRecycled }
    val safeBackdropTopY = customBackdropTopY
    val fitBelowPanel = safeBackdrop != null && safeBackdropTopY != null && safeBackdropTopY > 8f
    if (safeBackdrop != null && !fitBelowPanel) {
      drawCenterCropBitmap(
        canvas,
        safeBackdrop,
        width,
        height,
        zoom = customBackdropZoom,
        offsetX = customBackdropOffsetX,
        offsetY = customBackdropOffsetY,
      )
      // Subtle atmospheric mood tint so particles/clouds read naturally on top of photo
      val moodAlpha =
        when {
          condition == WeatherCondition.THUNDERSTORM -> 95
          condition == WeatherCondition.HEAVY_RAIN -> 68
          condition == WeatherCondition.RAIN -> 48
          condition == WeatherCondition.FOG -> 40
          phase.isNightLike -> 72
          else -> 24
        }
      canvas.drawColor(applyAlpha(palette.skyTop.toArgb(), moodAlpha))
    } else if (drawSkyBackdrop || fitBelowPanel) {
      val useAmoled = amoledNightMode && phase.isNightLike
      val skyKey = "${condition.name}_${phase.name}_$useAmoled"
      if (cachedSkyW != width.toInt() || cachedSkyH != height.toInt() || cachedSkyKey != skyKey) {
        cachedSkyW = width.toInt()
        cachedSkyH = height.toInt()
        cachedSkyKey = skyKey
        cachedSkyShader = LinearGradient(
          0f,
          0f,
          0f,
          height,
          if (useAmoled) {
            intArrayOf(
              AndroidColor.BLACK,
              AndroidColor.rgb(3, 6, 14),
              AndroidColor.BLACK,
            )
          } else {
            intArrayOf(
              palette.skyTop.toArgb(),
              palette.skyMid.toArgb(),
              palette.skyBottom.toArgb(),
            )
          },
          floatArrayOf(0f, 0.58f, 1f),
          Shader.TileMode.CLAMP,
        )
      }
      bgPaint.shader = cachedSkyShader
      canvas.drawRect(0f, 0f, width, height, bgPaint)

      // Horizon atmospheric scattering bloom (dimmed for OLED battery savings in AMOLED mode)
      if (!useAmoled) {
        val hx = width * (0.52f + camX * 0.15f)
        val hy = height * 0.80f
        val hr = width.coerceAtLeast(height) * 0.72f
        glowPaint.shader = RadialGradient(
          hx,
          hy,
          hr,
          intArrayOf(
            applyAlpha(palette.horizonGlow.toArgb(), if (phase.isNightLike) 68 else 120),
            applyAlpha(palette.horizonGlow.toArgb(), 24),
            AndroidColor.TRANSPARENT,
          ),
          floatArrayOf(0f, 0.5f, 1f),
          Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(hx, hy, hr, glowPaint)
      }
    }

    // 2. Night Milky Way haze + polar aurora + realistic twinkling starfield + shooting star
    if (phase.isNightLike && condition != WeatherCondition.HEAVY_RAIN && condition != WeatherCondition.THUNDERSTORM) {
      if (enableNightAurora && (condition == WeatherCondition.CLEAR || condition == WeatherCondition.PARTLY_CLOUDY)) {
        horizonEffects.drawMilkyWayAndAurora(
          canvas = canvas,
          w = width,
          h = height,
          timeSeconds = timeSeconds,
          camX = camX,
          condition = condition,
          amoledNight = amoledNightMode,
        )
      }
      drawRealisticStarfield(canvas, width, height, camX, condition)
      if (shootingStarAge < 1.15f) {
        drawShootingStar(canvas, width, height, shootingStarAge / 1.15f)
      }
    }

    // Draw custom photo cleanly fitted BELOW the HUD panel with rounded top corners
    // (placed after starfield/aurora so stars stay in the sky and never dot the photo)
    if (fitBelowPanel) {
      val photoTop = safeBackdropTopY.coerceIn(0f, height - 32f)
      val cornerR = (minOf(width, height) * 0.05f).coerceIn(14f, 36f)
      val radii = floatArrayOf(cornerR, cornerR, cornerR, cornerR, 0f, 0f, 0f, 0f)
      tempPath.reset()
      tempPath.addRoundRect(0f, photoTop, width, height, radii, Path.Direction.CW)
      canvas.save()
      canvas.clipPath(tempPath)
      drawCenterCropBitmapInRect(
        canvas,
        safeBackdrop,
        0f,
        photoTop,
        width,
        height - photoTop,
        zoom = customBackdropZoom,
        offsetX = customBackdropOffsetX,
        offsetY = customBackdropOffsetY,
      )
      val moodAlpha =
        when {
          condition == WeatherCondition.THUNDERSTORM -> 72
          condition == WeatherCondition.HEAVY_RAIN -> 52
          condition == WeatherCondition.RAIN -> 36
          condition == WeatherCondition.FOG -> 30
          phase.isNightLike -> 56
          else -> 16
        }
      canvas.drawColor(applyAlpha(palette.skyTop.toArgb(), moodAlpha))
      canvas.restore()

      // Crisp subtle highlight rim separating panel sky and custom photo
      windRibbonPaint.color = AndroidColor.argb(68, 255, 255, 255)
      windRibbonPaint.strokeWidth = (width / 360f).coerceIn(1.0f, 2.5f)
      canvas.drawPath(tempPath, windRibbonPaint)
    }

    // 3. Celestial body fixed horizontally at top-center; vertically aligned with HUD hero when provided
    var celestialLabelX = -1f
    var celestialLabelY = -1f
    var celestialLabelIsNight = false
    val safeCelestialScale = celestialSizeScale.coerceIn(0.60f, 1.60f)
    val resolvedCelestialY = (celestialCenterY ?: (height * 0.088f)).coerceIn(height * 0.05f, height * 0.65f)
    if (showMoon) {
      val labelPos = drawRealisticMoon(
        canvas = canvas,
        w = width,
        h = height,
        nowMillis = nowMillis,
        subtle = condition != WeatherCondition.CLEAR && condition != WeatherCondition.PARTLY_CLOUDY,
        sizeScale = safeCelestialScale,
        centerY = resolvedCelestialY,
      )
      celestialLabelX = labelPos.first
      celestialLabelY = labelPos.second
      celestialLabelIsNight = true
    } else if (!phase.isNightLike && (condition == WeatherCondition.CLEAR || condition == WeatherCondition.PARTLY_CLOUDY || condition == WeatherCondition.FOG)) {
      drawRealisticSun(
        canvas = canvas,
        w = width,
        h = height,
        phase = phase,
        subtle = condition == WeatherCondition.FOG,
        sunriseLabel = null,
        sunsetLabel = null,
        sizeScale = safeCelestialScale,
        centerY = resolvedCelestialY,
      )
      celestialLabelX = width * 0.50f
      celestialLabelY = resolvedCelestialY + minOf(width, height) * 0.068f * safeCelestialScale * 1.48f
      celestialLabelIsNight = false
    }

    // 4. Lightning cloud illumination + jagged multi-branch lightning
    val flashStrength =
      if (condition == WeatherCondition.THUNDERSTORM && lightningAge < 0.42f) {
        when {
          lightningAge < 0.08f -> 1f
          lightningAge < 0.16f -> 0.25f
          lightningAge < 0.26f -> 0.85f
          else -> (1f - (lightningAge - 0.26f) / 0.16f).coerceIn(0f, 1f) * 0.4f
        }
      } else {
        0f
      }
    if (flashStrength > 0.01f) {
      canvas.drawColor(AndroidColor.argb((flashStrength * 88).toInt(), 215, 226, 255))
      // Internal radial cloud illumination centered near the lightning discharge
      val flashCx = width * lightningSeedX
      val flashCy = height * 0.22f
      val flashR = minOf(width, height) * 0.58f
      glowPaint.shader = RadialGradient(
        flashCx,
        flashCy,
        flashR,
        intArrayOf(
          AndroidColor.argb((flashStrength * 165).toInt(), 230, 240, 255),
          AndroidColor.argb((flashStrength * 75).toInt(), 147, 197, 253),
          AndroidColor.TRANSPARENT,
        ),
        floatArrayOf(0f, 0.45f, 1f),
        Shader.TileMode.CLAMP,
      )
      canvas.drawCircle(flashCx, flashCy, flashR, glowPaint)
      glowPaint.shader = null
      drawForkedLightning(canvas, width, height, lightningSeedX, flashStrength)
    }

    // 5. Far-to-near multi-puff volumetric clouds
    val isStormy = condition == WeatherCondition.THUNDERSTORM || condition == WeatherCondition.HEAVY_RAIN
    val isOvercast = condition == WeatherCondition.CLOUDY || condition == WeatherCondition.RAIN || condition == WeatherCondition.DRIZZLE
    clouds.sortedByDescending { it.z }.forEach { cloud ->
      val px = cx + ((cloud.x + camX * (1.7f - cloud.z)) / cloud.z) * width * 0.56f
      val py = cy * 0.62f + ((cloud.y + camY) / cloud.z) * height * 0.42f
      val cw = (width * 0.88f * cloud.scale) / cloud.z
      drawVolumetricCloud(
        canvas = canvas,
        cloud = cloud,
        centerX = px,
        centerY = py,
        width = cw,
        isNight = phase.isNightLike,
        isStormy = isStormy,
        isOvercast = isOvercast,
        lightningFlash = flashStrength,
        opacity = (0.94f / (0.55f + cloud.z * 0.45f)).coerceIn(0.32f, 0.88f),
      )
    }

    // 5.5 Draw sunrise/sunset hours cleanly above drifting clouds so they stay crisp & readable
    if (celestialLabelX >= 0f) {
      drawSunRiseSetLabel(
        canvas = canvas,
        centerX = celestialLabelX,
        baselineY = celestialLabelY,
        minDim = minOf(width, height),
        sunriseLabel = sunriseLabel,
        sunsetLabel = sunsetLabel,
        isNight = celestialLabelIsNight,
      )
    }

    // 6. Layered drifting volumetric fog banks
    if (condition == WeatherCondition.FOG) {
      for (band in 0..4) {
        val drift = sin(timeSeconds * 0.18f + band * 1.4f) * width * 0.12f
        val by = height * (0.34f + band * 0.135f)
        val bh = height * 0.17f
        fogPaint.shader = LinearGradient(
          drift - width * 0.15f,
          by,
          width * 1.15f + drift,
          by,
          intArrayOf(
            AndroidColor.TRANSPARENT,
            AndroidColor.argb(52, 226, 232, 240),
            AndroidColor.argb(38, 203, 213, 225),
            AndroidColor.TRANSPARENT,
          ),
          floatArrayOf(0f, 0.36f, 0.68f, 1f),
          Shader.TileMode.CLAMP,
        )
        tempRect.set(drift - width * 0.18f, by, width * 1.18f + drift, by + bh)
        canvas.drawRoundRect(tempRect, bh * 0.5f, bh * 0.5f, fogPaint)
      }
    }

    // 7. Depth-sorted foreground precipitation & sunlit dust motes
    val isRain =
      condition == WeatherCondition.DRIZZLE ||
        condition == WeatherCondition.RAIN ||
        condition == WeatherCondition.HEAVY_RAIN ||
        condition == WeatherCondition.THUNDERSTORM

    if (isRain) {
      val windFactor = (windSpeedKmh / 24f).coerceIn(0.18f, 2.8f)
      val lenBase = if (condition == WeatherCondition.HEAVY_RAIN || condition == WeatherCondition.THUNDERSTORM) 64f else 42f
      particles.sortedByDescending { it.z }.forEach { p ->
        val px = cx + ((p.x + camX * (2.0f - p.z)) / p.z) * width * 0.58f
        val py = cy + ((p.y + camY) / p.z) * height * 0.56f
        val len = (lenBase * (height / 1080f).coerceAtLeast(0.65f)) / p.z
        val dx = -len * (0.06f + windFactor * 0.19f)
        val alpha = (195f / p.z).toInt().coerceIn(45, 205)
        streakPaint.strokeWidth = (2.7f / p.z).coerceIn(0.9f, 4.2f)
        streakPaint.shader = LinearGradient(
          px - dx,
          py - len,
          px,
          py,
          intArrayOf(
            AndroidColor.TRANSPARENT,
            AndroidColor.argb(alpha, 196, 232, 255),
          ),
          floatArrayOf(0f, 1f),
          Shader.TileMode.CLAMP,
        )
        canvas.drawLine(px - dx, py - len, px, py, streakPaint)
      }
      streakPaint.shader = null

      // Elliptical perspective splash rings
      splashes.forEach { s ->
        if (s.age < s.maxAge) {
          val prog = s.age / s.maxAge
          val sx = cx + ((s.x + camX * 0.6f) / s.z) * width * 0.58f
          val sy = cy + (s.y / s.z) * height * 0.56f
          val rx = (28f / s.z) * prog * (width / 720f).coerceAtLeast(0.6f)
          val ry = rx * 0.30f
          splashPaint.strokeWidth = (2.0f / s.z).coerceIn(0.8f, 2.6f)
          splashPaint.color = AndroidColor.argb(((1f - prog) * 125).toInt(), 186, 230, 253)
          tempRect.set(sx - rx, sy - ry, sx + rx, sy + ry)
          canvas.drawOval(tempRect, splashPaint)
        }
      }
    } else if (condition == WeatherCondition.SNOW) {
      particles.sortedByDescending { it.z }.forEach { p ->
        val px = cx + ((p.x + camX * (2.0f - p.z)) / p.z) * width * 0.58f
        val py = cy + ((p.y + camY) / p.z) * height * 0.56f
        val rad = ((7.5f / p.z) * p.size) * (width / 720f).coerceAtLeast(0.65f)
        val alpha = (230f / p.z).toInt().coerceIn(70, 235)
        snowPaint.shader = RadialGradient(
          px,
          py,
          rad * 1.55f,
          intArrayOf(
            AndroidColor.argb(alpha, 255, 255, 255),
            AndroidColor.argb((alpha * 0.55f).toInt(), 226, 240, 255),
            AndroidColor.TRANSPARENT,
          ),
          floatArrayOf(0f, 0.52f, 1f),
          Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(px, py, rad * 1.55f, snowPaint)
      }
      snowPaint.shader = null
    } else if (!showMoon) {
      // Subtle sunlit golden atmospheric bokeh motes drifting gently
      particles.forEach { p ->
        val px = cx + ((p.x + camX * (1.8f - p.z)) / p.z) * width * 0.52f
        val py = cy + ((p.y + camY) / p.z) * height * 0.50f
        val pulse = 0.35f + 0.65f * ((sin(timeSeconds * 0.9f + p.phase) + 1f) * 0.5f)
        val rad = ((16f / p.z) * p.size) * (width / 720f).coerceAtLeast(0.6f)
        val alpha = (pulse * 34f).toInt().coerceIn(0, 48)
        glowPaint.shader = RadialGradient(
          px,
          py,
          rad,
          intArrayOf(AndroidColor.argb(alpha, 255, 246, 200), AndroidColor.TRANSPARENT),
          floatArrayOf(0f, 1f),
          Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(px, py, rad, glowPaint)
      }
    }

    // 8. Wind ribbons (visible when breeze/wind picks up >= 16 km/h)
    if (windSpeedKmh >= 16f) {
      drawWindRibbons(canvas, width, height, windSpeedKmh)
    }

    // 9. Seasonal ambient atmosphere (blossom petals, summer fireflies/pollen, autumn leaves, winter frost)
    if (condition != WeatherCondition.HEAVY_RAIN && condition != WeatherCondition.THUNDERSTORM &&
      !(season == Season.WINTER && condition == WeatherCondition.SNOW)
    ) {
      drawSeasonalEffects(canvas, width, height, season, showMoon)
    }

    // 10. Optional bottom horizon silhouette (Mountains, Forest, City skyline, Reflecting Sea)
    if (horizonStyle != HorizonStyle.NONE) {
      horizonEffects.drawHorizon(
        canvas = canvas,
        w = width,
        h = height,
        style = horizonStyle,
        phase = phase,
        timeSeconds = timeSeconds,
        parallaxX = parallaxX,
        parallaxY = parallaxY,
        amoledNight = amoledNightMode,
        showMoon = showMoon,
        context = appContext,
      )
    }

    // 11. Subtle sliding rain droplets clinging to the virtual glass pane
    if (isRain && enableGlassDrops) {
      horizonEffects.drawGlassDrops(canvas, width, height, intensity, parallaxX, parallaxY)
    }
  }

  private fun drawWindRibbons(canvas: Canvas, w: Float, h: Float, windSpeedKmh: Float) {
    val strength = ((windSpeedKmh - 14f) / 36f).coerceIn(0.18f, 1f)
    val baseAlpha = (strength * 56f).toInt().coerceIn(10, 62)
    windRibbonPaint.strokeWidth = (w / 420f).coerceIn(1.2f, 3.0f)
    windRibbons.forEach { wr ->
      val startX = wr.x * w
      val endX = startX + wr.length * w
      val midX = (startX + endX) * 0.5f
      val baseY = wr.y * h
      val wave = sin(timeSeconds * 1.4f + wr.phase) * wr.amp * h
      tempPath.reset()
      tempPath.moveTo(startX, baseY)
      tempPath.quadTo(midX, baseY + wave, endX, baseY - wave * 0.5f)
      windRibbonPaint.shader = LinearGradient(
        startX,
        baseY,
        endX,
        baseY,
        intArrayOf(
          AndroidColor.TRANSPARENT,
          AndroidColor.argb(baseAlpha, 224, 242, 254),
          AndroidColor.TRANSPARENT,
        ),
        floatArrayOf(0f, 0.5f, 1f),
        Shader.TileMode.CLAMP,
      )
      canvas.drawPath(tempPath, windRibbonPaint)
    }
    windRibbonPaint.shader = null
  }

  private fun drawSeasonalEffects(
    canvas: Canvas,
    w: Float,
    h: Float,
    season: Season,
    isNight: Boolean,
  ) {
    val scale = (minOf(w, h) / 720f).coerceAtLeast(0.55f)
    seasonalParticles.forEach { sp ->
      val px = w * 0.5f + (sp.x / sp.z) * w * 0.56f
      val py = h * 0.5f + (sp.y / sp.z) * h * 0.56f
      val sz = sp.size * scale
      when (season) {
        Season.SPRING -> {
          // Soft pink & ivory blossom petals gently tumbling
          val colors = intArrayOf(
            AndroidColor.argb(145, 253, 186, 206),
            AndroidColor.argb(135, 255, 228, 238),
            AndroidColor.argb(130, 254, 205, 211),
            AndroidColor.argb(140, 255, 245, 247),
          )
          seasonalPaint.shader = null
          seasonalPaint.color = colors[sp.colorIdx]
          canvas.save()
          canvas.translate(px, py)
          canvas.rotate(sp.phase * 57.3f)
          tempRect.set(-9f * sz, -4.5f * sz, 9f * sz, 4.5f * sz)
          canvas.drawOval(tempRect, seasonalPaint)
          canvas.restore()
        }
        Season.AUTUMN -> {
          // Warm amber, rust & golden falling autumn leaves
          val colors = intArrayOf(
            AndroidColor.argb(155, 217, 119, 6),
            AndroidColor.argb(150, 194, 65, 12),
            AndroidColor.argb(145, 234, 179, 8),
            AndroidColor.argb(140, 154, 52, 18),
          )
          seasonalPaint.shader = null
          seasonalPaint.color = colors[sp.colorIdx]
          canvas.save()
          canvas.translate(px, py)
          canvas.rotate(sp.phase * 57.3f)
          tempPath.reset()
          tempPath.moveTo(-12f * sz, 0f)
          tempPath.quadTo(0f, -8f * sz, 12f * sz, 0f)
          tempPath.quadTo(0f, 8f * sz, -12f * sz, 0f)
          tempPath.close()
          canvas.drawPath(tempPath, seasonalPaint)
          canvas.restore()
        }
        Season.SUMMER -> {
          // Night fireflies or warm golden summer pollen motes
          val pulse = 0.25f + 0.75f * ((sin(timeSeconds * 1.9f + sp.phase) + 1f) * 0.5f)
          val rad = (if (isNight) 13f else 10f) * sz
          val colorRgb =
            if (isNight) AndroidColor.argb((pulse * 125f).toInt(), 217, 249, 157)
            else AndroidColor.argb((pulse * 62f).toInt(), 254, 240, 138)
          seasonalPaint.shader = RadialGradient(
            px,
            py,
            rad,
            intArrayOf(colorRgb, AndroidColor.TRANSPARENT),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP,
          )
          canvas.drawCircle(px, py, rad, seasonalPaint)
          seasonalPaint.shader = null
        }
        Season.WINTER -> {
          // Delicate icy frost sparkles drifting subtly
          val twinkle = 0.30f + 0.70f * ((sin(timeSeconds * 1.5f + sp.phase) + 1f) * 0.5f)
          val rad = 5.5f * sz
          seasonalPaint.shader = RadialGradient(
            px,
            py,
            rad,
            intArrayOf(
              AndroidColor.argb((twinkle * 115f).toInt(), 224, 242, 254),
              AndroidColor.TRANSPARENT,
            ),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP,
          )
          canvas.drawCircle(px, py, rad, seasonalPaint)
          seasonalPaint.shader = null
        }
      }
    }
  }

  private fun drawCenterCropBitmap(
    canvas: Canvas,
    bmp: Bitmap,
    dstW: Float,
    dstH: Float,
    zoom: Float = 1.0f,
    offsetX: Float = 0.0f,
    offsetY: Float = 0.0f,
  ) {
    drawCenterCropBitmapInRect(canvas, bmp, 0f, 0f, dstW, dstH, zoom, offsetX, offsetY)
  }

  private fun drawCenterCropBitmapInRect(
    canvas: Canvas,
    bmp: Bitmap,
    dstLeft: Float,
    dstTop: Float,
    dstW: Float,
    dstH: Float,
    zoom: Float = 1.0f,
    offsetX: Float = 0.0f,
    offsetY: Float = 0.0f,
  ) {
    if (dstW <= 1f || dstH <= 1f) return
    computeCustomPhotoDrawRect(
      srcW = bmp.width.toFloat(),
      srcH = bmp.height.toFloat(),
      dstLeft = dstLeft,
      dstTop = dstTop,
      dstW = dstW,
      dstH = dstH,
      zoom = zoom,
      offsetX = offsetX,
      offsetY = offsetY,
      outRect = tempRect,
    )
    canvas.drawBitmap(bmp, null, tempRect, null)
  }

  private fun drawRealisticSun(
    canvas: Canvas,
    w: Float,
    h: Float,
    phase: TimeOfDayPhase,
    subtle: Boolean,
    sunriseLabel: String?,
    sunsetLabel: String?,
    sizeScale: Float = 1.0f,
    centerY: Float = h * 0.088f,
  ) {
    // Fixed horizontally at center; vertically synced with HUD hero block when provided
    val sx = w * 0.50f
    val sy = centerY
    val baseR = minOf(w, h) * 0.068f * sizeScale
    val alphaMult = if (subtle) 0.45f else 1f
    val warmTint = phase == TimeOfDayPhase.DAWN || phase == TimeOfDayPhase.GOLDEN_HOUR

    // 1. Wide atmospheric Mie scattering halo
    val outerR = baseR * 6.2f
    glowPaint.shader = RadialGradient(
      sx,
      sy,
      outerR,
      intArrayOf(
        AndroidColor.argb((95 * alphaMult).toInt(), 255, if (warmTint) 198 else 244, if (warmTint) 120 else 196),
        AndroidColor.argb((42 * alphaMult).toInt(), 255, if (warmTint) 160 else 218, if (warmTint) 90 else 140),
        AndroidColor.TRANSPARENT,
      ),
      floatArrayOf(0f, 0.38f, 1f),
      Shader.TileMode.CLAMP,
    )
    canvas.drawCircle(sx, sy, outerR, glowPaint)

    // 2. Soft feathered conical crepuscular god-rays (NO hard stick lines)
    canvas.save()
    canvas.rotate(timeSeconds * 1.4f, sx, sy)
    val rayCount = 7
    val rayLen = maxOf(w, h) * 0.68f
    for (i in 0 until rayCount) {
      val angle = (i * (360f / rayCount) + sin(timeSeconds * 0.35f + i) * 3f) * PI.toFloat() / 180f
      val halfSpread = if (i % 2 == 0) 0.085f else 0.052f
      val x1 = sx + cos(angle - halfSpread) * rayLen
      val y1 = sy + sin(angle - halfSpread) * rayLen
      val x2 = sx + cos(angle + halfSpread) * rayLen
      val y2 = sy + sin(angle + halfSpread) * rayLen
      tempPath.reset()
      tempPath.moveTo(sx, sy)
      tempPath.lineTo(x1, y1)
      tempPath.lineTo(x2, y2)
      tempPath.close()
      val rayAlpha = ((if (i % 2 == 0) 32 else 20) * alphaMult).toInt()
      rayPaint.shader = RadialGradient(
        sx,
        sy,
        rayLen,
        intArrayOf(
          AndroidColor.argb(rayAlpha, 255, 245, 200),
          AndroidColor.argb((rayAlpha * 0.35f).toInt(), 255, 224, 150),
          AndroidColor.TRANSPARENT,
        ),
        floatArrayOf(0f, 0.45f, 1f),
        Shader.TileMode.CLAMP,
      )
      canvas.drawPath(tempPath, rayPaint)
    }
    canvas.restore()

    // 3. Soft inner solar corona bloom
    val coronaR = baseR * 2.4f
    glowPaint.shader = RadialGradient(
      sx,
      sy,
      coronaR,
      intArrayOf(
        AndroidColor.argb((240 * alphaMult).toInt(), 255, 255, 242),
        AndroidColor.argb((145 * alphaMult).toInt(), 255, 226, 138),
        AndroidColor.argb((40 * alphaMult).toInt(), 251, 168, 52),
        AndroidColor.TRANSPARENT,
      ),
      floatArrayOf(0f, 0.34f, 0.68f, 1f),
      Shader.TileMode.CLAMP,
    )
    canvas.drawCircle(sx, sy, coronaR, glowPaint)

    // 4. Photosphere glowing disc (feathered limb darkening)
    glowPaint.shader = RadialGradient(
      sx,
      sy,
      baseR * 1.18f,
      intArrayOf(
        AndroidColor.argb((255 * alphaMult).toInt(), 255, 255, 250),
        AndroidColor.argb((245 * alphaMult).toInt(), 255, 240, 186),
        AndroidColor.argb((180 * alphaMult).toInt(), 253, 186, 65),
        AndroidColor.TRANSPARENT,
      ),
      floatArrayOf(0f, 0.56f, 0.84f, 1f),
      Shader.TileMode.CLAMP,
    )
    canvas.drawCircle(sx, sy, baseR * 1.18f, glowPaint)

    // 5. Delicate diagonal lens-flare bokeh rings
    if (!subtle) {
      val dirX = w * 0.5f - sx
      val dirY = h * 0.5f - sy
      val flareOffsets = floatArrayOf(0.32f, 0.58f, 0.88f)
      val flareSizes = floatArrayOf(baseR * 0.32f, baseR * 0.52f, baseR * 0.24f)
      for (i in flareOffsets.indices) {
        val fx = sx + dirX * flareOffsets[i]
        val fy = sy + dirY * flareOffsets[i]
        val fr = flareSizes[i]
        glowPaint.shader = RadialGradient(
          fx,
          fy,
          fr,
          intArrayOf(
            AndroidColor.argb(14, 255, 232, 175),
            AndroidColor.argb(26, 255, 244, 200),
            AndroidColor.TRANSPARENT,
          ),
          floatArrayOf(0f, 0.72f, 1f),
          Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(fx, fy, fr, glowPaint)
      }
    }

    drawSunRiseSetLabel(canvas, sx, sy + baseR * 1.48f, minOf(w, h), sunriseLabel, sunsetLabel, isNight = false)
  }

  private fun drawSunRiseSetLabel(
    canvas: Canvas,
    centerX: Float,
    baselineY: Float,
    minDim: Float,
    sunriseLabel: String?,
    sunsetLabel: String?,
    isNight: Boolean,
  ) {
    val riseText = if (!sunriseLabel.isNullOrBlank()) "↑ $sunriseLabel" else null
    val setText = if (!sunsetLabel.isNullOrBlank()) "↓ $sunsetLabel" else null
    if (riseText == null && setText == null) return
    val sep = "  •  "
    val textSize = (minDim * 0.029f).coerceIn(10f, 34f)
    celestialTextPaint.textSize = textSize
    val prevAlign = celestialTextPaint.textAlign
    celestialTextPaint.textAlign = Paint.Align.LEFT
    val totalW =
      (riseText?.let { celestialTextPaint.measureText(it) } ?: 0f) +
        (if (riseText != null && setText != null) celestialTextPaint.measureText(sep) else 0f) +
        (setText?.let { celestialTextPaint.measureText(it) } ?: 0f)
    var curX = centerX - totalW * 0.5f
    val y = baselineY + textSize * 0.4f
    celestialTextPaint.setShadowLayer(textSize * 0.45f, 0f, textSize * 0.08f, AndroidColor.argb(215, 2, 6, 18))
    if (riseText != null) {
      celestialTextPaint.color =
        if (isNight) TemperatureColorScale.SUNRISE_GOLD_ARGB
        else AndroidColor.argb(238, 255, 248, 225)
      canvas.drawText(riseText, curX, y, celestialTextPaint)
      curX += celestialTextPaint.measureText(riseText)
    }
    if (riseText != null && setText != null) {
      celestialTextPaint.color = AndroidColor.argb(210, 226, 232, 240)
      canvas.drawText(sep, curX, y, celestialTextPaint)
      curX += celestialTextPaint.measureText(sep)
    }
    if (setText != null) {
      celestialTextPaint.color = TemperatureColorScale.LOW_TEMP_BLUE_ARGB
      canvas.drawText(setText, curX, y, celestialTextPaint)
    }
    celestialTextPaint.textAlign = prevAlign
  }

  private fun ensureMoonBitmap(): Bitmap? {
    moonBitmap?.takeIf { !it.isRecycled }?.let { return it }
    cachedMoonBitmap?.takeIf { !it.isRecycled }?.let {
      moonBitmap = it
      return it
    }
    if (moonLoadFailed) return null
    val ctx = appContext ?: return null

    // Never block the main UI thread decoding/masking the high-res lunar texture (prevents SurfaceSyncGroup timeouts).
    if (Looper.myLooper() == Looper.getMainLooper()) {
      if (!moonLoadingStarted) {
        synchronized(moonLock) {
          if (!moonLoadingStarted && cachedMoonBitmap == null && !moonLoadFailed) {
            moonLoadingStarted = true
            Thread(
              {
                decodeAndCacheMoonBitmap(ctx)
              },
              "AtmosferMoonLoader",
            ).apply {
              isDaemon = true
              start()
            }
          }
        }
      }
      return null
    }

    return decodeAndCacheMoonBitmap(ctx)?.also { moonBitmap = it }
  }

  private fun decodeAndCacheMoonBitmap(ctx: Context): Bitmap? {
    synchronized(moonLock) {
      cachedMoonBitmap?.takeIf { !it.isRecycled }?.let { return it }
      if (moonLoadFailed) return null
      val loaded =
        try {
          val dm = ctx.resources.displayMetrics
          val maxScreenDim = maxOf(dm.widthPixels, dm.heightPixels)
          val opts = BitmapFactory.Options().apply { inSampleSize = if (maxScreenDim >= 1400) 1 else 2 }
          val raw = BitmapFactory.decodeResource(ctx.resources, R.drawable.img_lunar_surface_1798125755572, opts)
          if (raw == null) {
            null
          } else {
            val rw = raw.width
            val rh = raw.height
            // Bulk pixel read instead of 25,600 individual JNI getPixel() calls
            val allPixels = IntArray(rw * rh)
            raw.getPixels(allPixels, 0, rw, 0, 0, rw, rh)
            var minX = rw
            var minY = rh
            var maxX = 0
            var maxY = 0
            val step = (minOf(rw, rh) / 160).coerceAtLeast(1)
            for (y in 0 until rh step step) {
              val rowOffset = y * rw
              for (x in 0 until rw step step) {
                val px = allPixels[rowOffset + x]
                val lum = maxOf((px shr 16) and 0xFF, maxOf((px shr 8) and 0xFF, px and 0xFF))
                if (lum > 24) {
                  if (x < minX) minX = x
                  if (y < minY) minY = y
                  if (x > maxX) maxX = x
                  if (y > maxY) maxY = y
                }
              }
            }
            val size = if (maxScreenDim >= 1400) 768 else 512
            val cxSrc = if (maxX > minX) (minX + maxX) * 0.5f else rw * 0.5f
            val cySrc = if (maxY > minY) (minY + maxY) * 0.5f else rh * 0.5f
            val halfSpan =
              if (maxX > minX && maxY > minY) {
                maxOf(maxX - minX, maxY - minY) * 0.502f
              } else {
                minOf(rw, rh) * 0.44f
              }
            val src = Rect(
              (cxSrc - halfSpan).toInt().coerceIn(0, rw - 1),
              (cySrc - halfSpan).toInt().coerceIn(0, rh - 1),
              (cxSrc + halfSpan).toInt().coerceIn(1, rw),
              (cySrc + halfSpan).toInt().coerceIn(1, rh),
            )
            val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val c = Canvas(out)
            val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            c.drawCircle(size * 0.5f, size * 0.5f, size * 0.498f, maskPaint)
            maskPaint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
            c.drawBitmap(raw, src, Rect(0, 0, size, size), maskPaint)
            maskPaint.xfermode = null
            if (raw !== out) raw.recycle()
            out
          }
        } catch (_: Throwable) {
          null
        }
      if (loaded != null) {
        cachedMoonBitmap = loaded
      } else {
        moonLoadFailed = true
      }
      moonLoadingStarted = false
      return loaded
    }
  }

  private fun drawRealisticMoon(
    canvas: Canvas,
    w: Float,
    h: Float,
    nowMillis: Long,
    subtle: Boolean,
    sizeScale: Float = 1.0f,
    centerY: Float = h * 0.088f,
  ): Pair<Float, Float> {
    // Fixed horizontally at center; vertically synced with HUD hero block when provided
    val minDim = minOf(w, h)
    val mx = w * 0.50f
    val my = centerY
    val r = minDim * 0.082f * sizeScale
    val alphaMult = if (subtle) 0.78f else 1f
    val lunarPhase = LunarPhase.phaseFraction(nowMillis)
    val illumination = LunarPhase.illumination(lunarPhase).toFloat().coerceIn(0f, 1f)
    val glowStrength = 0.28f + 0.72f * illumination
    val lightDir = if (lunarPhase <= 0.5) 1f else -1f

    // Cool atmospheric moonlight scattering halo scaled by real lunar illumination
    glowPaint.alpha = 255
    glowPaint.shader = RadialGradient(
      mx,
      my,
      r * 3.1f,
      intArrayOf(
        AndroidColor.argb((84 * alphaMult * glowStrength).toInt(), 210, 230, 255),
        AndroidColor.argb((28 * alphaMult * glowStrength).toInt(), 138, 178, 245),
        AndroidColor.TRANSPARENT,
      ),
      floatArrayOf(0f, 0.45f, 1f),
      Shader.TileMode.CLAMP,
    )
    canvas.drawCircle(mx, my, r * 3.1f, glowPaint)
    glowPaint.shader = null

    val bmp = ensureMoonBitmap()
    moonDstRect.set(mx - r, my - r, mx + r, my + r)

    if (bmp != null && !bmp.isRecycled) {
      moonSrcRect.set(0, 0, bmp.width, bmp.height)

      // 1. Subtle dark earthshine disc using the real NASA texture so dark limb feels organic
      earthshinePaint.alpha = (210 * alphaMult).toInt().coerceIn(0, 255)
      canvas.drawBitmap(bmp, moonSrcRect, moonDstRect, earthshinePaint)

      // 2. Date-accurate illuminated phase clipped over the crisp real lunar photograph
      val litPath = LunarPhase.buildLitPath(mx, my, r, lunarPhase)
      if (!litPath.isEmpty) {
        val saveCount = canvas.save()
        canvas.clipPath(litPath)

        moonPaint.alpha = (255 * alphaMult).toInt().coerceIn(0, 255)
        canvas.drawBitmap(bmp, moonSrcRect, moonDstRect, moonPaint)

        // Subtle spherical limb shading so the photograph reads as a 3D globe in space
        glowPaint.alpha = 255
        glowPaint.shader = RadialGradient(
          mx + lightDir * r * 0.24f,
          my - r * 0.14f,
          r * 1.18f,
          intArrayOf(
            AndroidColor.argb((24 * alphaMult).toInt(), 255, 252, 242),
            AndroidColor.TRANSPARENT,
            AndroidColor.argb((92 * alphaMult).toInt(), 18, 26, 42),
          ),
          floatArrayOf(0f, 0.62f, 1f),
          Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(mx, my, r, glowPaint)
        glowPaint.shader = null
        canvas.restoreToCount(saveCount)
      }
    } else {
      // Minimal fallback disc when no Android Context is available (e.g. headless test)
      glowPaint.alpha = 255
      glowPaint.shader = RadialGradient(
        mx - lightDir * r * 0.2f,
        my - r * 0.2f,
        r * 1.4f,
        intArrayOf(
          AndroidColor.argb((74 * alphaMult).toInt(), 168, 192, 224),
          AndroidColor.argb((36 * alphaMult).toInt(), 58, 76, 108),
        ),
        floatArrayOf(0f, 1f),
        Shader.TileMode.CLAMP,
      )
      canvas.drawCircle(mx, my, r, glowPaint)
      val litPath = LunarPhase.buildLitPath(mx, my, r, lunarPhase)
      if (!litPath.isEmpty) {
        val saveCount = canvas.save()
        canvas.clipPath(litPath)
        glowPaint.shader = RadialGradient(
          mx + lightDir * r * 0.25f,
          my - r * 0.12f,
          r * 1.3f,
          intArrayOf(
            AndroidColor.argb((250 * alphaMult).toInt(), 246, 246, 242),
            AndroidColor.argb((215 * alphaMult).toInt(), 196, 204, 218),
            AndroidColor.argb((148 * alphaMult).toInt(), 118, 130, 152),
          ),
          floatArrayOf(0f, 0.56f, 1f),
          Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(mx, my, r, glowPaint)
        canvas.restoreToCount(saveCount)
      }
      glowPaint.shader = null
    }

    // Ultra-delicate atmospheric edge hairline
    splashPaint.strokeWidth = (r * 0.018f).coerceAtLeast(0.8f)
    splashPaint.color = AndroidColor.argb((42 * alphaMult).toInt(), 220, 230, 245)
    canvas.drawCircle(mx, my, r, splashPaint)

    return mx to (my + r * 1.30f)
  }

  companion object {
    private val moonLock = Any()

    @Volatile
    private var cachedMoonBitmap: Bitmap? = null

    @Volatile
    private var moonLoadingStarted: Boolean = false

    @Volatile
    private var moonLoadFailed: Boolean = false

    /**
     * Computes an edge-safe draw RectF for a custom backdrop bitmap inside a target
     * viewport using center-crop * [zoom] and normalized pan offsets in [-1f, 1f].
     * Guarantees zero blank margins at any aspect ratio or zoom level.
     */
    fun computeCustomPhotoDrawRect(
      srcW: Float,
      srcH: Float,
      dstLeft: Float,
      dstTop: Float,
      dstW: Float,
      dstH: Float,
      zoom: Float = 1.0f,
      offsetX: Float = 0.0f,
      offsetY: Float = 0.0f,
      outRect: RectF,
    ) {
      val safeSrcW = srcW.coerceAtLeast(1f)
      val safeSrcH = srcH.coerceAtLeast(1f)
      val safeZoom = zoom.coerceIn(1.0f, 3.5f)
      val baseScale = maxOf(dstW / safeSrcW, dstH / safeSrcH)
      val scale = baseScale * safeZoom
      val scaledW = safeSrcW * scale
      val scaledH = safeSrcH * scale
      val slackX = ((scaledW - dstW) * 0.5f).coerceAtLeast(0f)
      val slackY = ((scaledH - dstH) * 0.5f).coerceAtLeast(0f)
      val left = dstLeft + (dstW - scaledW) * 0.5f + offsetX.coerceIn(-1f, 1f) * slackX
      val top = dstTop + (dstH - scaledH) * 0.5f + offsetY.coerceIn(-1f, 1f) * slackY
      outRect.set(left, top, left + scaledW, top + scaledH)
    }
  }

  private fun drawRealisticStarfield(
    canvas: Canvas,
    w: Float,
    h: Float,
    camX: Float,
    condition: WeatherCondition,
  ) {
    val cloudDim = if (condition == WeatherCondition.CLEAR) 1f else 0.55f
    stars.forEach { star ->
      val sx = (star.x + camX * 0.06f + 1f) % 1f * w
      val sy = star.y * h
      val twinkle = 0.42f + 0.58f * ((sin(timeSeconds * 1.6f + star.phase) + 1f) * 0.5f)
      val alpha = (star.brightness * twinkle * cloudDim * 240f).toInt().coerceIn(0, 255)
      val rr = if (star.tintWarm) 255 else 212
      val gg = if (star.tintWarm) 244 else 230
      val bb = if (star.tintWarm) 220 else 255
      starPaint.color = AndroidColor.argb(alpha, rr, gg, bb)
      canvas.drawCircle(sx, sy, star.size, starPaint)
      if (star.size > 2.6f && twinkle > 0.72f) {
        starPaint.color = AndroidColor.argb((alpha * 0.45f).toInt(), rr, gg, bb)
        val spike = star.size * 3.2f
        canvas.drawLine(sx - spike, sy, sx + spike, sy, starPaint)
        canvas.drawLine(sx, sy - spike, sx, sy + spike, starPaint)
      }
    }
  }

  private fun drawShootingStar(canvas: Canvas, w: Float, h: Float, progress: Float) {
    val headX = w * (shootingStarStartX + progress * 0.34f)
    val headY = h * (shootingStarStartY + progress * 0.16f)
    val tailLen = w * 0.18f * (1f - progress * 0.4f)
    val alpha = (sin(progress * PI.toFloat()) * 240f).toInt().coerceIn(0, 240)
    streakPaint.strokeWidth = 2.4f
    streakPaint.shader = LinearGradient(
      headX - tailLen,
      headY - tailLen * 0.47f,
      headX,
      headY,
      intArrayOf(AndroidColor.TRANSPARENT, AndroidColor.argb(alpha, 255, 255, 255)),
      floatArrayOf(0f, 1f),
      Shader.TileMode.CLAMP,
    )
    canvas.drawLine(headX - tailLen, headY - tailLen * 0.47f, headX, headY, streakPaint)
    streakPaint.shader = null
  }

  private fun drawVolumetricCloud(
    canvas: Canvas,
    cloud: VolumetricCloud,
    centerX: Float,
    centerY: Float,
    width: Float,
    isNight: Boolean,
    isStormy: Boolean,
    isOvercast: Boolean,
    lightningFlash: Float,
    opacity: Float,
  ) {
    val flashBoost = lightningFlash * 0.42f
    // Painterly three-tone atmospheric palette for realistic depth
    val brightR: Int
    val brightG: Int
    val brightB: Int
    val darkR: Int
    val darkG: Int
    val darkB: Int
    when {
      isStormy -> {
        brightR = (130 + 110 * flashBoost).toInt().coerceAtMost(255)
        brightG = (144 + 100 * flashBoost).toInt().coerceAtMost(255)
        brightB = (168 + 87 * flashBoost).toInt().coerceAtMost(255)
        darkR = (42 + 65 * flashBoost).toInt().coerceAtMost(255)
        darkG = (52 + 65 * flashBoost).toInt().coerceAtMost(255)
        darkB = (74 + 78 * flashBoost).toInt().coerceAtMost(255)
      }
      isNight -> {
        brightR = 148; brightG = 166; brightB = 198
        darkR = 38; darkG = 50; darkB = 78
      }
      isOvercast -> {
        brightR = 232; brightG = 238; brightB = 246
        darkR = 112; darkG = 128; darkB = 152
      }
      else -> {
        brightR = 255; brightG = 253; brightB = 250
        darkR = 168; darkG = 190; darkB = 216
      }
    }

    cloud.puffs.forEach { puff ->
      val px = centerX + puff.ox * width
      val py = centerY + puff.oy * width
      val pr = puff.r * width
      val t = ((puff.shadeBias + 1f) * 0.5f).coerceIn(0f, 1f)
      val cr = (darkR + (brightR - darkR) * t).toInt()
      val cg = (darkG + (brightG - darkG) * t).toInt()
      val cb = (darkB + (brightB - darkB) * t).toInt()
      val coreAlpha = ((0.50f + t * 0.24f) * opacity * 255f).toInt().coerceIn(25, 220)
      val midAlpha = (coreAlpha * 0.55f).toInt()

      puffPaint.shader = RadialGradient(
        px - pr * 0.16f,
        py - pr * 0.22f,
        pr * 1.18f,
        intArrayOf(
          AndroidColor.argb(coreAlpha, cr, cg, cb),
          AndroidColor.argb(midAlpha, cr, cg, cb),
          AndroidColor.TRANSPARENT,
        ),
        floatArrayOf(0f, 0.52f, 1f),
        Shader.TileMode.CLAMP,
      )
      canvas.drawCircle(px, py, pr * 1.18f, puffPaint)
    }
    puffPaint.shader = null
  }

  private fun drawForkedLightning(
    canvas: Canvas,
    w: Float,
    h: Float,
    seedX: Float,
    strength: Float,
  ) {
    val startX = w * seedX
    val boltRng = Random((seedX * 10_000).toInt())
    tempPath.reset()
    var cx = startX
    var cy = h * 0.12f
    tempPath.moveTo(cx, cy)
    val segments = 8
    val targetBottom = h * 0.64f
    val stepY = (targetBottom - cy) / segments
    for (i in 1..segments) {
      cx += (boltRng.nextFloat() - 0.5f) * w * 0.12f
      cy += stepY * (0.8f + boltRng.nextFloat() * 0.4f)
      tempPath.lineTo(cx, cy)
      if (i == 3 || i == 5) {
        val branch = Path()
        branch.moveTo(cx, cy)
        var bx = cx
        var by = cy
        for (b in 1..3) {
          bx += (if (i == 3) -1 else 1) * (w * (0.025f + boltRng.nextFloat() * 0.045f))
          by += stepY * 0.85f
          branch.lineTo(bx, by)
        }
        boltGlowPaint.strokeWidth = 10f
        boltGlowPaint.color = AndroidColor.argb((125 * strength).toInt(), 165, 190, 255)
        canvas.drawPath(branch, boltGlowPaint)
        boltCorePaint.strokeWidth = 2.4f
        boltCorePaint.color = AndroidColor.argb((230 * strength).toInt(), 248, 250, 255)
        canvas.drawPath(branch, boltCorePaint)
      }
    }
    boltGlowPaint.strokeWidth = 18f
    boltGlowPaint.color = AndroidColor.argb((140 * strength).toInt(), 147, 197, 253)
    canvas.drawPath(tempPath, boltGlowPaint)
    boltCorePaint.strokeWidth = 3.8f
    boltCorePaint.color = AndroidColor.argb((255 * strength).toInt(), 255, 255, 255)
    canvas.drawPath(tempPath, boltCorePaint)
  }

  private fun applyAlpha(rgbColor: Int, alpha: Int): Int {
    return AndroidColor.argb(
      alpha.coerceIn(0, 255),
      AndroidColor.red(rgbColor),
      AndroidColor.green(rgbColor),
      AndroidColor.blue(rgbColor),
    )
  }
}
