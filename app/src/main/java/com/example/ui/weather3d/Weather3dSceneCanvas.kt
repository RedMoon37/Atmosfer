package com.example.ui.weather3d

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.model.HorizonStyle
import com.example.data.model.Season
import com.example.data.model.TimeOfDayPhase
import com.example.data.model.WallpaperPetType
import com.example.data.model.WeatherCondition

/**
 * Compose wrapper around the shared zero-allocation volumetric [AtmosphereSceneRenderer].
 * Pauses completely when the app is backgrounded or screen-locked, and strictly locks
 * frame stepping/rendering to [targetFps] (15, 30, or 60 FPS).
 */
@Composable
fun Weather3dSceneCanvas(
  condition: WeatherCondition,
  phase: TimeOfDayPhase,
  intensity: Float = 0.85f,
  drawSkyBackdrop: Boolean = true,
  customBackdrop: Bitmap? = null,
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
  parallaxX: Float = 0f,
  parallaxY: Float = 0f,
  celestialSizeScale: Float = 1.0f,
  celestialCenterY: Float? = null,
  customBackdropTopY: Float? = null,
  customBackdropZoom: Float = 1.0f,
  customBackdropOffsetX: Float = 0.0f,
  customBackdropOffsetY: Float = 0.0f,
  pet1Type: WallpaperPetType = WallpaperPetType.NONE,
  pet2Type: WallpaperPetType = WallpaperPetType.NONE,
  petSizeScale: Float = 1.0f,
  targetFps: Int = 30,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val renderer = remember(context) { AtmosphereSceneRenderer(context) }
  val petsRenderer = remember { WallpaperPetsRenderer() }
  var frameTick by remember { mutableLongStateOf(0L) }
  var isLifecycleActive by remember {
    mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
  }

  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      isLifecycleActive = when (event) {
        Lifecycle.Event.ON_RESUME -> true
        Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP, Lifecycle.Event.ON_DESTROY -> false
        else -> isLifecycleActive
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  val lockedFps = when (targetFps) {
    15 -> 15
    60 -> 60
    else -> 30
  }
  val minIntervalNanos = 1_000_000_000L / lockedFps

  LaunchedEffect(isLifecycleActive, lockedFps, condition, phase, intensity, windSpeedKmh, season, pet1Type, pet2Type) {
    if (!isLifecycleActive) return@LaunchedEffect
    var lastNanos = 0L
    while (true) {
      withFrameNanos { frameNanos ->
        if (lastNanos == 0L) {
          lastNanos = frameNanos
          frameTick = frameNanos
        } else {
          val elapsedNanos = frameNanos - lastNanos
          // Strictly honor selected FPS (15 / 30 / 60) with small jitter margin
          if (elapsedNanos >= minIntervalNanos - 1_500_000L) {
            val dt = (elapsedNanos / 1_000_000_000f).coerceIn(0f, 0.08f)
            renderer.step(dt, condition, phase, intensity, windSpeedKmh, season)
            petsRenderer.step(dt, pet1Type, pet2Type)
            lastNanos = frameNanos
            frameTick = frameNanos
          }
        }
      }
    }
  }

  Canvas(modifier = modifier.fillMaxSize()) {
    // Read frameTick so Compose invalidates draw scope strictly at lockedFps
    @Suppress("UNUSED_EXPRESSION")
    frameTick
    drawIntoCanvas { canvas ->
      renderer.draw(
        canvas = canvas.nativeCanvas,
        width = size.width,
        height = size.height,
        condition = condition,
        phase = phase,
        intensity = intensity,
        drawSkyBackdrop = drawSkyBackdrop,
        customBackdrop = customBackdrop,
        parallaxX = parallaxX,
        parallaxY = parallaxY,
        nowMillis = nowMillis,
        sunriseLabel = sunriseLabel,
        sunsetLabel = sunsetLabel,
        showMoon = showMoon,
        windSpeedKmh = windSpeedKmh,
        season = season,
        horizonStyle = horizonStyle,
        amoledNightMode = amoledNightMode,
        enableGlassDrops = enableGlassDrops,
        enableNightAurora = enableNightAurora,
        celestialSizeScale = celestialSizeScale,
        celestialCenterY = celestialCenterY,
        customBackdropTopY = customBackdropTopY,
        customBackdropZoom = customBackdropZoom,
        customBackdropOffsetX = customBackdropOffsetX,
        customBackdropOffsetY = customBackdropOffsetY,
      )
      petsRenderer.draw(
        canvas = canvas.nativeCanvas,
        width = size.width,
        height = size.height,
        pet1 = pet1Type,
        pet2 = pet2Type,
        sizeScale = petSizeScale,
        parallaxX = parallaxX,
        parallaxY = parallaxY,
      )
    }
  }
}
