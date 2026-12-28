package com.example.wallpaper

import android.app.WallpaperManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.service.wallpaper.WallpaperService
import android.view.Choreographer
import android.view.SurfaceHolder
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.data.local.WallpaperDoubleTapAction
import com.example.data.local.WidgetSettings
import com.example.data.local.WidgetSettingsStore
import com.example.data.location.LocationTracker
import com.example.data.model.CityWeatherSnapshot
import com.example.data.model.IpLocationProvider
import com.example.data.model.NewsHeadline
import com.example.data.model.Season
import com.example.data.model.TimeOfDayPhase
import com.example.data.model.WeatherCondition
import com.example.data.remote.NewsCache
import com.example.data.repository.WeatherRepository
import com.example.ui.weather3d.AtmosphereSceneRenderer
import com.example.ui.weather3d.DeviceTiltTracker
import com.example.ui.weather3d.WallpaperPetsRenderer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Native Android Live Wallpaper rendering silky-smooth 3D weather, parallax horizons,
 * real lunar phases, HUD alerts/forecasts, tilt parallax, and smart battery throttling.
 */
class AtmosferLiveWallpaperService : WallpaperService() {

  override fun onCreateEngine(): Engine = AtmosferEngine()

  private inner class AtmosferEngine : Engine(), Choreographer.FrameCallback {
    private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val renderer = AtmosphereSceneRenderer(applicationContext)
    private val petsRenderer = WallpaperPetsRenderer()
    private val hudRenderer = WallpaperHudRenderer(applicationContext)
    private val choreographer = Choreographer.getInstance()
    private val powerManager = applicationContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
    private val tiltTracker = DeviceTiltTracker(applicationContext)

    private var visible = false
    private var screenInteractive = powerManager?.isInteractive ?: true
    private var frameScheduled = false
    private var lastFrameNanos = 0L
    private var lastBatteryCheckMillis = 0L
    private var batteryLowCached = false
    private var resumeRefreshJob: Job? = null
    private var screenReceiverRegistered = false

    private val screenReceiver = object : BroadcastReceiver() {
      override fun onReceive(context: Context?, intent: Intent?) {
        when (intent?.action) {
          Intent.ACTION_SCREEN_OFF -> {
            screenInteractive = false
            haltRenderingAndWork()
          }
          Intent.ACTION_SCREEN_ON -> {
            screenInteractive = true
            if (visible) resumeRenderingAndRefreshIfStale()
          }
        }
      }
    }

    private var swipeOffsetX = 0f
    private var tiltSmoothX = 0f
    private var tiltSmoothY = 0f

    private val mainHandler = Handler(Looper.getMainLooper())
    private val tapDetector = WallpaperTapGestureDetector()
    private val pendingTapFlushRunnable = Runnable {
      val resolved = tapDetector.flushPendingGesture(SystemClock.uptimeMillis())
      if (resolved != null) handleTapGesture(resolved)
    }

    @Volatile private var toastMessage: String = ""
    @Volatile private var toastStartedUptimeMs: Long = 0L
    @Volatile private var toastDurationMs: Long = 0L

    private val repository by lazy { WeatherRepository(applicationContext) }

    @Volatile private var latestSnapshot: CityWeatherSnapshot? = null
    @Volatile private var latestSettings: WidgetSettings = WidgetSettings()
    @Volatile private var latestHeadlines: List<NewsHeadline> = emptyList()
    @Volatile private var customBackdrop: Bitmap? = null
    @Volatile private var lastBackdropStamp: Long = -1L

    override fun onCreate(surfaceHolder: SurfaceHolder?) {
      super.onCreate(surfaceHolder)
      setOffsetNotificationsEnabled(true)

      if (!screenReceiverRegistered) {
        val filter = IntentFilter().apply {
          addAction(Intent.ACTION_SCREEN_OFF)
          addAction(Intent.ACTION_SCREEN_ON)
        }
        ContextCompat.registerReceiver(
          applicationContext,
          screenReceiver,
          filter,
          ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        screenReceiverRegistered = true
      }

      val settingsStore = WidgetSettingsStore(applicationContext)
      latestHeadlines = NewsCache.load(applicationContext)

      engineScope.launch {
        settingsStore.settingsFlow.collectLatest { settings ->
          latestSettings = settings
          refreshCustomBackdropIfNeeded()
          updateSensorRegistration()
          if (settings.showBreakingNewsInBanner && isActivelyVisible()) {
            val snap = latestSnapshot
            latestHeadlines = NewsCache.refreshIfNeeded(
              applicationContext,
              settings,
              force = false,
              localCityName = snap?.name,
              localAdminArea = snap?.adminArea,
            )
          } else if (!settings.showBreakingNewsInBanner) {
            NewsCache.clear(applicationContext)
            latestHeadlines = emptyList()
          }
        }
      }
      engineScope.launch {
        repository.savedSnapshotsFlow.collectLatest { list ->
          latestSnapshot = list.firstOrNull { it.isSelected } ?: list.firstOrNull()
        }
      }
    }

    private fun isActivelyVisible(): Boolean = visible && screenInteractive && (powerManager?.isInteractive ?: true)

    private fun updateSensorRegistration() {
      val shouldListen = isActivelyVisible() && latestSettings.enableGyroParallax && tiltTracker.hasSensor
      if (shouldListen) {
        tiltTracker.start()
      } else {
        tiltTracker.stop()
      }
    }

    private fun haltRenderingAndWork() {
      removeScheduledFrame()
      mainHandler.removeCallbacks(pendingTapFlushRunnable)
      tapDetector.resetPending()
      tiltTracker.stop()
      resumeRefreshJob?.cancel()
      resumeRefreshJob = null
      lastFrameNanos = 0L
    }

    private fun resumeRenderingAndRefreshIfStale() {
      if (!isActivelyVisible()) return
      updateSensorRegistration()
      lastFrameNanos = 0L
      scheduleNextFrame()
      resumeRefreshJob?.cancel()
      resumeRefreshJob = engineScope.launch {
        refreshCustomBackdropIfNeeded()
        val s = latestSettings
        val snap = latestSnapshot
        val nowMs = System.currentTimeMillis()
        val intervalMs = s.updateIntervalMinutes.coerceIn(15, 360) * 60_000L
        val weatherStale = snap == null || (nowMs - snap.updatedAtMillis) >= intervalMs
        if (weatherStale) {
          if (s.autoLocationEnabled) {
            repository.updateFromCurrentLocation(selectIfUpdated = false, refreshWeather = false)
          }
          repository.refreshAllCities()
        }
        if (s.showBreakingNewsInBanner) {
          val curSnap = latestSnapshot
          latestHeadlines = NewsCache.refreshIfNeeded(
            applicationContext,
            s,
            force = false,
            localCityName = curSnap?.name,
            localAdminArea = curSnap?.adminArea,
          )
        }
      }
    }

    private fun isSmartBatteryThrottled(nowMillis: Long): Boolean {
      if (!latestSettings.smartBatterySaver) return false
      if (powerManager?.isPowerSaveMode == true) return true
      if (nowMillis - lastBatteryCheckMillis > 30_000L) {
        lastBatteryCheckMillis = nowMillis
        batteryLowCached =
          try {
            val intent = applicationContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            if (intent != null) {
              val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
              val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
              val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
              val charging =
                status == BatteryManager.BATTERY_STATUS_CHARGING ||
                  status == BatteryManager.BATTERY_STATUS_FULL
              val pct = (level * 100) / scale
              !charging && pct in 0..19
            } else {
              false
            }
          } catch (_: Throwable) {
            false
          }
      }
      return batteryLowCached
    }

    private fun refreshCustomBackdropIfNeeded() {
      val stamp = CustomWallpaperStorage.getLastModified(applicationContext)
      if (stamp == lastBackdropStamp) return
      lastBackdropStamp = stamp
      val previous = customBackdrop
      customBackdrop = if (stamp > 0L) CustomWallpaperStorage.loadBitmap(applicationContext) else null
      if (previous != null && previous !== customBackdrop && !previous.isRecycled) {
        previous.recycle()
      }
    }

    private fun showToast(message: String, durationMs: Long = 2_000L) {
      toastMessage = message
      toastStartedUptimeMs = SystemClock.uptimeMillis()
      toastDurationMs = durationMs
      mainHandler.post {
        if (isActivelyVisible()) scheduleNextFrame()
      }
    }

    private fun currentToastAlpha(uptimeMs: Long): Float {
      val msg = toastMessage
      val dur = toastDurationMs
      if (msg.isEmpty() || dur <= 0L) return 0f
      val elapsed = uptimeMs - toastStartedUptimeMs
      if (elapsed < 0L || elapsed >= dur) {
        toastMessage = ""
        return 0f
      }
      val fadeInMs = 160f
      val fadeOutMs = 380f
      return when {
        elapsed < fadeInMs -> (elapsed / fadeInMs).coerceIn(0f, 1f)
        elapsed > dur - fadeOutMs -> ((dur - elapsed) / fadeOutMs).coerceIn(0f, 1f)
        else -> 1f
      }
    }

    private fun triggerManualRefreshWithToast(forceNews: Boolean = true) {
      val nowUptime = SystemClock.uptimeMillis()
      if (!tapDetector.canTriggerManualRefresh(nowUptime)) {
        val remainSec = tapDetector.remainingCooldownSeconds(nowUptime)
        showToast("Bekleyin ($remainSec sn)", durationMs = 1_500L)
        return
      }
      tapDetector.markManualRefreshTriggered(nowUptime)
      showToast("Güncelleniyor...", durationMs = 4_500L)
      engineScope.launch {
        val s = latestSettings
        if (s.autoLocationEnabled) {
          repository.updateFromCurrentLocation(selectIfUpdated = false, refreshWeather = false)
        }
        val weatherRes = repository.refreshAllCities()
        if (s.showBreakingNewsInBanner) {
          val curSnap = latestSnapshot
          latestHeadlines = NewsCache.refreshIfNeeded(
            applicationContext,
            s,
            force = forceNews,
            localCityName = curSnap?.name,
            localAdminArea = curSnap?.adminArea,
          )
        }
        showToast(
          if (weatherRes.isSuccess) "Güncellendi ✓" else "Bağlantı hatası",
          durationMs = 1_800L,
        )
      }
    }

    private fun handleTapGesture(gesture: TapGesture) {
      when (gesture) {
        TapGesture.SINGLE -> {
          triggerManualRefreshWithToast(forceNews = true)
        }
        TapGesture.DOUBLE -> {
          when (latestSettings.doubleTapAction) {
            WallpaperDoubleTapAction.CYCLE_IP_PROVIDER -> {
              switchToNextIpProvider()
            }
            WallpaperDoubleTapAction.REFRESH -> {
              triggerManualRefreshWithToast(forceNews = true)
            }
            WallpaperDoubleTapAction.NEXT_CITY -> {
              switchToNextSavedLocation()
            }
            WallpaperDoubleTapAction.OPEN_APP -> {
              runCatching {
                val intent = Intent(applicationContext, MainActivity::class.java).apply {
                  addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                }
                applicationContext.startActivity(intent)
              }
            }
            WallpaperDoubleTapAction.NONE -> Unit
          }
        }
        TapGesture.TRIPLE -> {
          switchToNextSavedLocation()
        }
      }
    }

    private fun switchToNextIpProvider() {
      engineScope.launch {
        val next = IpLocationProvider.nextInCycle(latestSettings.ipLocationProvider)
        WidgetSettingsStore(applicationContext).setIpLocationProvider(next)
        latestSettings = latestSettings.copy(ipLocationProvider = next)
        showToast("🌐 IP: ${next.displayName}...", durationMs = 3_500L)
        val resolved = LocationTracker(applicationContext).testIpProvider(next)
        if (resolved == null) {
          showToast("🌐 ${next.displayName}: Yanıt yok", durationMs = 2_200L)
          return@launch
        }
        repository.applyResolvedCurrentLocation(
          resolved = resolved,
          selectIfUpdated = true,
          refreshWeather = true,
        )
        showToast("🌐 ${next.displayName}: ${resolved.cityName}", durationMs = 2_400L)
        val s = latestSettings
        if (s.showBreakingNewsInBanner) {
          latestHeadlines = NewsCache.refreshIfNeeded(
            applicationContext,
            s,
            force = true,
            localCityName = resolved.cityName,
            localAdminArea = resolved.adminArea,
          )
        }
      }
    }

    private fun switchToNextSavedLocation() {
      engineScope.launch {
        val next = repository.selectNextCity()
        if (next == null) {
          showToast("Kayıtlı lokasyon bulunamadı", durationMs = 1_800L)
          return@launch
        }
        latestSnapshot = next
        val label = if (next.isCurrentLocation) "📍 ${next.name} (Konum)" else "📍 ${next.name}"
        showToast(label, durationMs = 2_300L)
        val s = latestSettings
        if (s.showBreakingNewsInBanner) {
          latestHeadlines = NewsCache.refreshIfNeeded(
            applicationContext,
            s,
            force = true,
            localCityName = next.name,
            localAdminArea = next.adminArea,
          )
        }
      }
    }

    override fun onOffsetsChanged(
      xOffset: Float,
      yOffset: Float,
      xOffsetStep: Float,
      yOffsetStep: Float,
      xPixelOffset: Int,
      yPixelOffset: Int,
    ) {
      swipeOffsetX = (xOffset - 0.5f).coerceIn(-0.5f, 0.5f)
      val uptime = SystemClock.uptimeMillis()
      tapDetector.onSwipeOffsetChanged(xOffset, uptime)
      if (xOffsetStep > 0f) {
        mainHandler.removeCallbacks(pendingTapFlushRunnable)
      }
    }

    override fun onCommand(
      action: String?,
      x: Int,
      y: Int,
      z: Int,
      extras: android.os.Bundle?,
      resultRequested: Boolean,
    ): android.os.Bundle? {
      if (action == WallpaperManager.COMMAND_TAP) {
        val now = SystemClock.uptimeMillis()
        when (val result = tapDetector.onTap(x.toFloat(), y.toFloat(), now)) {
          is WallpaperTapGestureDetector.TapResult.Immediate -> {
            mainHandler.removeCallbacks(pendingTapFlushRunnable)
            handleTapGesture(result.gesture)
          }
          is WallpaperTapGestureDetector.TapResult.Pending -> {
            mainHandler.removeCallbacks(pendingTapFlushRunnable)
            mainHandler.postDelayed(pendingTapFlushRunnable, result.flushDelayMs)
          }
          WallpaperTapGestureDetector.TapResult.Ignored -> Unit
        }
      }
      return super.onCommand(action, x, y, z, extras, resultRequested)
    }

    override fun onVisibilityChanged(isVisible: Boolean) {
      visible = isVisible
      screenInteractive = powerManager?.isInteractive ?: true
      if (isActivelyVisible()) {
        resumeRenderingAndRefreshIfStale()
      } else {
        haltRenderingAndWork()
      }
    }

    override fun onSurfaceChanged(holder: SurfaceHolder?, format: Int, width: Int, height: Int) {
      super.onSurfaceChanged(holder, format, width, height)
      renderer.invalidateSizeCache()
      tiltTracker.resetNeutral()
      if (isActivelyVisible() && width > 0 && height > 0) {
        val nowMillis = System.currentTimeMillis()
        drawFrame(0f, nowMillis, isSmartBatteryThrottled(nowMillis))
        scheduleNextFrame()
      }
    }

    override fun onSurfaceDestroyed(holder: SurfaceHolder?) {
      visible = false
      haltRenderingAndWork()
      super.onSurfaceDestroyed(holder)
    }

    override fun onDestroy() {
      visible = false
      haltRenderingAndWork()
      if (screenReceiverRegistered) {
        runCatching { applicationContext.unregisterReceiver(screenReceiver) }
        screenReceiverRegistered = false
      }
      engineScope.cancel()
      hudRenderer.release()
      customBackdrop?.takeIf { !it.isRecycled }?.recycle()
      customBackdrop = null
      super.onDestroy()
    }

    private fun scheduleNextFrame() {
      if (!frameScheduled && isActivelyVisible()) {
        frameScheduled = true
        choreographer.postFrameCallback(this)
      }
    }

    private fun removeScheduledFrame() {
      if (frameScheduled) {
        choreographer.removeFrameCallback(this)
        frameScheduled = false
      }
    }

    override fun doFrame(frameTimeNanos: Long) {
      frameScheduled = false
      if (!isActivelyVisible()) return

      val nowMillis = System.currentTimeMillis()
      val throttled = isSmartBatteryThrottled(nowMillis)
      val requestedFps = when (latestSettings.wallpaperTargetFps) {
        15 -> 15
        60 -> 60
        else -> 30
      }
      val targetFps = if (throttled) 15 else requestedFps
      val minFrameIntervalNanos = 1_000_000_000L / targetFps

      if (lastFrameNanos != 0L) {
        val elapsedNanos = frameTimeNanos - lastFrameNanos
        // Leave a 2ms slack margin so 30/15 FPS stays steady against vsync jitter
        if (elapsedNanos < minFrameIntervalNanos - 2_000_000L) {
          scheduleNextFrame()
          return
        }
      }

      val dt =
        if (lastFrameNanos == 0L) {
          1f / targetFps.toFloat()
        } else {
          ((frameTimeNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0f, 0.08f)
        }
      lastFrameNanos = frameTimeNanos

      // Smoothly damp rotation-vector tilt toward target for silky 3D depth
      val (sx, sy) = tiltTracker.step(dt, enabled = latestSettings.enableGyroParallax && !throttled)
      tiltSmoothX = sx
      tiltSmoothY = sy

      drawFrame(dt, nowMillis, throttled)
      scheduleNextFrame()
    }

    private fun drawFrame(dt: Float, nowMillis: Long, throttled: Boolean) {
      val holder = surfaceHolder ?: return
      val canvas =
        try {
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            holder.lockHardwareCanvas()
          } else {
            holder.lockCanvas()
          }
        } catch (_: Throwable) {
          null
        } ?: return

      try {
        val snap = latestSnapshot
        val s = latestSettings
        val condition = snap?.condition ?: WeatherCondition.PARTLY_CLOUDY
        val phase = snap?.currentPhase(nowMillis) ?: TimeOfDayPhase.AFTERNOON
        val intensity = if (throttled) minOf(s.overlay3dIntensity, 0.55f) else s.overlay3dIntensity
        val photo = customBackdrop?.takeIf { !it.isRecycled }
        val gyroStrength = s.gyroParallaxStrength.coerceIn(0.20f, 2.00f)
        val effectiveTiltX = tiltSmoothX * gyroStrength
        val effectiveTiltY = (tiltSmoothY * gyroStrength).coerceIn(-1.20f, 1.20f)
        val combinedParallaxX = (swipeOffsetX * 0.65f + effectiveTiltX).coerceIn(-1.45f, 1.45f)

        val showMoon = snap?.isAfterSunset(nowMillis) ?: phase.isNightLike
        val windSpeed = snap?.windSpeedKmh?.toFloat() ?: 12f
        val season = snap?.currentSeason(nowMillis) ?: Season.fromDate(nowMillis)
        val wF = canvas.width.toFloat()
        val hF = canvas.height.toFloat()
        val headlines = if (s.showBreakingNewsInBanner) latestHeadlines else emptyList()
        val heroCenterY = hudRenderer.computeHeroCenterY(wF, hF, snap, s, nowMillis, newsHeadlines = headlines)
        val panelBottomY =
          if (photo != null && s.wallpaperHudEnabled) {
            hudRenderer.computePanelBottomY(wF, hF, snap, s, nowMillis, parallaxY = effectiveTiltY, newsHeadlines = headlines)
          } else {
            null
          }
        renderer.step(dt, condition, phase, intensity, windSpeed, season)
        renderer.draw(
          canvas = canvas,
          width = wF,
          height = hF,
          condition = condition,
          phase = phase,
          intensity = intensity,
          drawSkyBackdrop = photo == null,
          customBackdrop = photo,
          parallaxX = combinedParallaxX,
          parallaxY = effectiveTiltY,
          nowMillis = nowMillis,
          sunriseLabel = null,
          sunsetLabel = null,
          showMoon = showMoon,
          windSpeedKmh = windSpeed,
          season = season,
          horizonStyle = s.horizonStyle,
          amoledNightMode = s.amoledNightMode,
          enableGlassDrops = s.enableGlassDrops && !throttled,
          enableNightAurora = s.enableNightAurora && !throttled,
          celestialSizeScale = s.celestialSizeScale,
          celestialCenterY = heroCenterY,
          customBackdropTopY = panelBottomY,
          customBackdropZoom = s.customPhotoZoom,
          customBackdropOffsetX = s.customPhotoOffsetX,
          customBackdropOffsetY = s.customPhotoOffsetY,
        )
        petsRenderer.step(dt, s.pet1Type, s.pet2Type)
        petsRenderer.draw(
          canvas = canvas,
          width = wF,
          height = hF,
          pet1 = s.pet1Type,
          pet2 = s.pet2Type,
          sizeScale = s.petSizeScale,
          parallaxX = combinedParallaxX,
          parallaxY = effectiveTiltY,
        )
        hudRenderer.draw(
          canvas = canvas,
          width = wF,
          height = hF,
          snapshot = snap,
          settings = s,
          nowMillis = nowMillis,
          parallaxX = combinedParallaxX,
          parallaxY = effectiveTiltY,
          animTimeSec = renderer.currentAnimTimeSec,
          newsHeadlines = headlines,
        )
        val toastAlpha = currentToastAlpha(SystemClock.uptimeMillis())
        if (toastAlpha > 0.01f && toastMessage.isNotEmpty()) {
          hudRenderer.drawStatusToast(canvas, wF, hF, toastMessage, toastAlpha)
        }
      } finally {
        try {
          holder.unlockCanvasAndPost(canvas)
        } catch (_: Throwable) {
          // Surface may have been torn down mid-frame
        }
      }
    }
  }

  companion object {
    fun launchLiveWallpaperPicker(context: Context): Boolean {
      return try {
        val component = ComponentName(context, AtmosferLiveWallpaperService::class.java)
        val intent = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
          putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, component)
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
      } catch (_: Throwable) {
        try {
          val fallback = Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
          }
          context.startActivity(fallback)
          true
        } catch (_: Throwable) {
          false
        }
      }
    }
  }
}
