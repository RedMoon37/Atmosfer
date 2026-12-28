package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppLanguage
import com.example.data.local.ClockFontStyle
import com.example.data.local.LookPreset
import com.example.data.local.WallpaperDoubleTapAction
import com.example.data.local.WidgetSettings
import com.example.data.local.WidgetSettingsBackup
import com.example.data.local.WidgetSettingsStore
import com.example.data.location.LocationTracker
import com.example.data.model.CityWeatherSnapshot
import com.example.data.model.CountdownMode
import com.example.data.model.GeocodingCityResult
import com.example.data.model.HorizonStyle
import com.example.data.model.IpLocationProvider
import com.example.data.model.NewsCategory
import com.example.data.model.NewsHeadline
import com.example.data.model.PopularSportsClubs
import com.example.data.model.TempUnit
import com.example.data.model.WallpaperPetType
import com.example.data.model.WeatherProviderType
import com.example.data.model.WindUnit
import com.example.data.remote.NewsCache
import com.example.data.repository.WeatherRepository
import com.example.updater.AppUpdateManager
import com.example.worker.WeatherSyncWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class WeatherViewModel(application: Application) : AndroidViewModel(application) {
  private val appContext = application.applicationContext
  private val repository = WeatherRepository(appContext)
  private val settingsStore = WidgetSettingsStore(appContext)
  private val locationTracker = LocationTracker(appContext)

  val savedCities: StateFlow<List<CityWeatherSnapshot>> =
    repository.savedSnapshotsFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = emptyList(),
    )

  val widgetSettings: StateFlow<WidgetSettings> =
    settingsStore.settingsFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = WidgetSettings(),
    )

  private val _nowMillis = MutableStateFlow(System.currentTimeMillis())
  val nowMillis: StateFlow<Long> = _nowMillis.asStateFlow()

  private val _searchQuery = MutableStateFlow("")
  val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

  private val _searchResults = MutableStateFlow<List<GeocodingCityResult>>(emptyList())
  val searchResults: StateFlow<List<GeocodingCityResult>> = _searchResults.asStateFlow()

  private val _isSearching = MutableStateFlow(false)
  val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()

  private val _isRefreshing = MutableStateFlow(false)
  val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

  private val _statusMessage = MutableStateFlow<String?>(null)
  val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

  private val _hasLocationPermission = MutableStateFlow(locationTracker.hasLocationPermission())
  val hasLocationPermission: StateFlow<Boolean> = _hasLocationPermission.asStateFlow()

  private val _newsHeadlines = MutableStateFlow<List<NewsHeadline>>(emptyList())
  val newsHeadlines: StateFlow<List<NewsHeadline>> = _newsHeadlines.asStateFlow()

  private val _isRefreshingNews = MutableStateFlow(false)
  val isRefreshingNews: StateFlow<Boolean> = _isRefreshingNews.asStateFlow()

  private val _isTestingIpProvider = MutableStateFlow(false)
  val isTestingIpProvider: StateFlow<Boolean> = _isTestingIpProvider.asStateFlow()

  private val _ipTestResult = MutableStateFlow<String?>(null)
  val ipTestResult: StateFlow<String?> = _ipTestResult.asStateFlow()

  private var searchJob: Job? = null
  private var newsJob: Job? = null
  private var clockTickerJob: Job? = null
  private var wakeRefreshJob: Job? = null
  private var isAppInForeground = true

  init {
    startClockTicker()
    viewModelScope.launch {
      val cachedNews = withContext(Dispatchers.IO) { NewsCache.load(appContext) }
      if (_newsHeadlines.value.isEmpty() && cachedNews.isNotEmpty()) {
        _newsHeadlines.value = cachedNews
      }
      repository.ensureInitialCityAndRefresh()
      val settings = settingsStore.getSettingsOnce()
      WeatherSyncWorker.schedulePeriodic(appContext, settings.updateIntervalMinutes, replaceExisting = false)
      if (settings.autoLocationEnabled) {
        repository.updateFromCurrentLocation(selectIfUpdated = true, refreshWeather = false)
      }
      repository.refreshAllCities()
      if (settings.showBreakingNewsInBanner) {
        val selected = repository.getSelectedSnapshotOnce()
        _newsHeadlines.value = NewsCache.refreshIfNeeded(
          context = appContext,
          settings = settings,
          force = false,
          localCityName = selected?.name,
          localAdminArea = selected?.adminArea,
        )
      }
      AppUpdateManager.checkAndStartSilentUpdate(appContext)
    }
  }

  private fun startClockTicker() {
    if (clockTickerJob?.isActive == true) return
    clockTickerJob = viewModelScope.launch {
      while (isAppInForeground) {
        _nowMillis.value = System.currentTimeMillis()
        delay(1_000L)
      }
    }
  }

  fun onAppForegroundChanged(inForeground: Boolean) {
    if (isAppInForeground == inForeground) return
    isAppInForeground = inForeground
    if (!inForeground) {
      clockTickerJob?.cancel()
      clockTickerJob = null
      wakeRefreshJob?.cancel()
      wakeRefreshJob = null
      return
    }

    _nowMillis.value = System.currentTimeMillis()
    startClockTicker()
    wakeRefreshJob?.cancel()
    wakeRefreshJob = viewModelScope.launch {
      val settings = settingsStore.getSettingsOnce()
      val intervalMs = settings.updateIntervalMinutes.coerceIn(15, 360) * 60_000L
      val now = System.currentTimeMillis()
      val selected = repository.getSelectedSnapshotOnce()
      val weatherStale = selected == null || (now - selected.updatedAtMillis) >= intervalMs
      if (weatherStale) {
        if (settings.autoLocationEnabled) {
          repository.updateFromCurrentLocation(selectIfUpdated = false, refreshWeather = false)
        }
        repository.refreshAllCities()
      }
      if (settings.showBreakingNewsInBanner) {
        val refreshedCity = repository.getSelectedSnapshotOnce() ?: selected
        val newsStale = (now - NewsCache.getLastUpdatedMillis(appContext)) >= intervalMs
        if (newsStale || _newsHeadlines.value.isEmpty()) {
          _newsHeadlines.value = NewsCache.refreshIfNeeded(
            context = appContext,
            settings = settings,
            force = false,
            localCityName = refreshedCity?.name,
            localAdminArea = refreshedCity?.adminArea,
          )
        }
      }
    }
  }

  fun refreshLocationPermissionState() {
    _hasLocationPermission.value = locationTracker.hasLocationPermission()
  }

  fun onLocationPermissionGranted() {
    _hasLocationPermission.value = true
    viewModelScope.launch {
      _isRefreshing.value = true
      val result = repository.updateFromCurrentLocation(selectIfUpdated = true)
      if (result.getOrDefault(false)) {
        _statusMessage.value = "Konumunuzla hava durumu güncellendi."
      } else {
        _statusMessage.value = "Konum alınamadı, lütfen konum servisini kontrol edin."
      }
      _isRefreshing.value = false
    }
  }

  fun refreshAll() {
    viewModelScope.launch {
      _isRefreshing.value = true
      _statusMessage.value = null
      val settings = settingsStore.getSettingsOnce()
      if (settings.autoLocationEnabled) {
        repository.updateFromCurrentLocation(selectIfUpdated = false, refreshWeather = false)
      }
      val res = repository.refreshAllCities()
      if (res.isFailure) {
        _statusMessage.value = "Hava durumu güncellenemedi. Bağlantınızı kontrol edin."
      }
      if (settings.showBreakingNewsInBanner) {
        val selected = repository.getSelectedSnapshotOnce()
        _newsHeadlines.value = NewsCache.refreshIfNeeded(
          context = appContext,
          settings = settings,
          force = false,
          localCityName = selected?.name,
          localAdminArea = selected?.adminArea,
        )
      }
      _isRefreshing.value = false
    }
  }

  fun selectCity(cityId: Long) {
    viewModelScope.launch {
      repository.selectCity(cityId)
    }
  }

  fun onSearchQueryChanged(query: String) {
    _searchQuery.value = query
    searchJob?.cancel()
    if (query.trim().length < 2) {
      _searchResults.value = emptyList()
      _isSearching.value = false
      return
    }
    searchJob =
      viewModelScope.launch {
        delay(320L)
        _isSearching.value = true
        val res = repository.searchCities(query)
        _isSearching.value = false
        res.onSuccess { list -> _searchResults.value = list }
        res.onFailure {
          _searchResults.value = emptyList()
          _statusMessage.value = "Şehir araması başarısız oldu."
        }
      }
  }

  fun addCity(city: GeocodingCityResult) {
    viewModelScope.launch {
      _isRefreshing.value = true
      val res =
        repository.addCity(
          name = city.name,
          adminArea = city.admin1.orEmpty(),
          country = city.country.orEmpty(),
          latitude = city.latitude,
          longitude = city.longitude,
          selectImmediately = true,
        )
      if (res.isSuccess) {
        _searchQuery.value = ""
        _searchResults.value = emptyList()
        _statusMessage.value = "${city.name} eklendi ve seçildi."
      } else {
        _statusMessage.value = "Şehir eklenirken bir hata oluştu."
      }
      _isRefreshing.value = false
    }
  }

  fun deleteCity(cityId: Long) {
    viewModelScope.launch {
      repository.deleteCity(cityId)
    }
  }

  fun setAutoLocationEnabled(enabled: Boolean) {
    viewModelScope.launch {
      settingsStore.setAutoLocationEnabled(enabled)
      if (enabled && locationTracker.hasLocationPermission()) {
        repository.updateFromCurrentLocation(selectIfUpdated = true)
      }
    }
  }

  fun setUse24HourClock(use24h: Boolean) {
    viewModelScope.launch {
      settingsStore.setUse24HourClock(use24h)
    }
  }

  fun setOverlay3dIntensity(intensity: Float) {
    viewModelScope.launch {
      settingsStore.setOverlay3dIntensity(intensity)
    }
  }

  fun setWallpaperHudEnabled(enabled: Boolean) {
    viewModelScope.launch {
      settingsStore.setWallpaperHudEnabled(enabled)
    }
  }

  fun setWallpaperHudVerticalPos(pos: Float) {
    viewModelScope.launch {
      settingsStore.setWallpaperHudVerticalPos(pos)
    }
  }

  fun setWallpaperHudScale(scale: Float) {
    viewModelScope.launch {
      settingsStore.setWallpaperHudScale(scale)
    }
  }

  fun setWallpaperHudOpacity(opacity: Float) {
    viewModelScope.launch {
      settingsStore.setWallpaperHudOpacity(opacity)
    }
  }

  fun setWallpaperHudWidthFraction(fraction: Float) {
    viewModelScope.launch {
      settingsStore.setWallpaperHudWidthFraction(fraction)
    }
  }

  fun setWallpaperHudHeightScale(scale: Float) {
    viewModelScope.launch {
      settingsStore.setWallpaperHudHeightScale(scale)
    }
  }

  fun setShowSeconds(show: Boolean) {
    viewModelScope.launch {
      settingsStore.setShowSeconds(show)
    }
  }

  fun setShowYearInDate(show: Boolean) {
    viewModelScope.launch {
      settingsStore.setShowYearInDate(show)
    }
  }

  fun setUpdateIntervalMinutes(minutes: Int) {
    viewModelScope.launch {
      val clamped = minutes.coerceIn(15, 360)
      settingsStore.setUpdateIntervalMinutes(clamped)
      WeatherSyncWorker.schedulePeriodic(appContext, clamped, replaceExisting = true)
      val label = if (clamped >= 60) "${clamped / 60} saat" else "$clamped dakika"
      _statusMessage.value = "Güncelleme sıklığı $label olarak ayarlandı."
    }
  }

  fun setShowTurkeyHolidays(show: Boolean) {
    viewModelScope.launch {
      settingsStore.setShowTurkeyHolidays(show)
    }
  }

  fun setShowCurrentWeatherIcon(show: Boolean) {
    viewModelScope.launch {
      settingsStore.setShowCurrentWeatherIcon(show)
    }
  }

  fun setWallpaperTargetFps(fps: Int) {
    viewModelScope.launch {
      settingsStore.setWallpaperTargetFps(fps)
    }
  }

  fun setShowHourlyForecast(show: Boolean) {
    viewModelScope.launch {
      settingsStore.setShowHourlyForecast(show)
    }
  }

  fun setShowDailyForecast(show: Boolean) {
    viewModelScope.launch {
      settingsStore.setShowDailyForecast(show)
    }
  }

  fun setClockColorArgb(argb: Int) {
    viewModelScope.launch {
      settingsStore.setClockColorArgb(argb)
    }
  }

  fun setClockSizeScale(scale: Float) {
    viewModelScope.launch {
      settingsStore.setClockSizeScale(scale)
    }
  }

  fun setEnableGyroParallax(enabled: Boolean) {
    viewModelScope.launch { settingsStore.setEnableGyroParallax(enabled) }
  }

  fun setGyroParallaxStrength(strength: Float) {
    viewModelScope.launch { settingsStore.setGyroParallaxStrength(strength) }
  }

  fun setHorizonStyle(style: HorizonStyle) {
    viewModelScope.launch { settingsStore.setHorizonStyle(style) }
  }

  fun setAmoledNightMode(enabled: Boolean) {
    viewModelScope.launch { settingsStore.setAmoledNightMode(enabled) }
  }

  fun setAutoContrastMode(enabled: Boolean) {
    viewModelScope.launch { settingsStore.setAutoContrastMode(enabled) }
  }

  fun setEnableGlassDrops(enabled: Boolean) {
    viewModelScope.launch { settingsStore.setEnableGlassDrops(enabled) }
  }

  fun setEnableNightAurora(enabled: Boolean) {
    viewModelScope.launch { settingsStore.setEnableNightAurora(enabled) }
  }

  fun setShowHourlyPrecipProb(show: Boolean) {
    viewModelScope.launch { settingsStore.setShowHourlyPrecipProb(show) }
  }

  fun setShowExtraMetricsRow(show: Boolean) {
    viewModelScope.launch { settingsStore.setShowExtraMetricsRow(show) }
  }

  fun setShowWeatherAlerts(show: Boolean) {
    viewModelScope.launch { settingsStore.setShowWeatherAlerts(show) }
  }

  fun setSmartBatterySaver(enabled: Boolean) {
    viewModelScope.launch { settingsStore.setSmartBatterySaver(enabled) }
  }

  fun setTempUnit(unit: TempUnit) {
    viewModelScope.launch { settingsStore.setTempUnit(unit) }
  }

  fun setWindUnit(unit: WindUnit) {
    viewModelScope.launch { settingsStore.setWindUnit(unit) }
  }

  fun setCountdownMode(mode: CountdownMode) {
    viewModelScope.launch { settingsStore.setCountdownMode(mode) }
  }

  fun setCustomCountdown(title: String, dateIso: String) {
    viewModelScope.launch { settingsStore.setCustomCountdown(title, dateIso) }
  }

  fun setCelestialSizeScale(scale: Float) {
    viewModelScope.launch { settingsStore.setCelestialSizeScale(scale) }
  }

  fun setShowOnlyFeelsLike(show: Boolean) {
    viewModelScope.launch { settingsStore.setShowOnlyFeelsLike(show) }
  }

  fun setAutoTempColor(enabled: Boolean) {
    viewModelScope.launch { settingsStore.setAutoTempColor(enabled) }
  }

  fun setClockFollowsFeelsLikeColor(enabled: Boolean) {
    viewModelScope.launch { settingsStore.setClockFollowsFeelsLikeColor(enabled) }
  }

  fun setClockFontStyle(style: ClockFontStyle) {
    viewModelScope.launch { settingsStore.setClockFontStyle(style) }
  }

  fun setDoubleTapAction(action: WallpaperDoubleTapAction) {
    viewModelScope.launch { settingsStore.setDoubleTapAction(action) }
  }

  fun setWeatherNotificationsEnabled(enabled: Boolean) {
    viewModelScope.launch { settingsStore.setWeatherNotificationsEnabled(enabled) }
  }

  fun setQuietHours(startHour: Int, endHour: Int) {
    viewModelScope.launch { settingsStore.setQuietHours(startHour, endHour) }
  }

  fun completeOnboarding() {
    viewModelScope.launch { settingsStore.setOnboardingCompleted(true) }
  }

  fun setPet1Type(type: WallpaperPetType) {
    viewModelScope.launch { settingsStore.setPet1Type(type) }
  }

  fun setPet2Type(type: WallpaperPetType) {
    viewModelScope.launch { settingsStore.setPet2Type(type) }
  }

  fun setPetSizeScale(scale: Float) {
    viewModelScope.launch { settingsStore.setPetSizeScale(scale) }
  }

  fun setAppLanguage(language: AppLanguage) {
    viewModelScope.launch {
      settingsStore.setAppLanguage(language)
      val updated = settingsStore.getSettingsOnce().copy(appLanguage = language)
      if (updated.showBreakingNewsInBanner) {
        refreshBreakingNewsInternal(updated, force = true)
      }
    }
  }

  fun setShowBreakingNewsInBanner(show: Boolean) {
    viewModelScope.launch {
      settingsStore.setShowBreakingNewsInBanner(show)
      if (show) {
        val updated = settingsStore.getSettingsOnce().copy(showBreakingNewsInBanner = true)
        refreshBreakingNewsInternal(updated, force = true)
      } else {
        NewsCache.clear(appContext)
        _newsHeadlines.value = emptyList()
      }
    }
  }

  fun toggleNewsCategory(category: NewsCategory) {
    viewModelScope.launch {
      val cur = settingsStore.getSettingsOnce()
      val next = cur.newsCategories.toMutableSet()
      if (next.contains(category)) {
        if (next.size > 1) next.remove(category)
      } else {
        next.add(category)
      }
      settingsStore.setNewsCategories(next)
      if (cur.showBreakingNewsInBanner) {
        refreshBreakingNewsInternal(cur.copy(newsCategories = next), force = true)
      }
    }
  }

  fun toggleSportsClub(clubName: String) {
    viewModelScope.launch {
      val clean = PopularSportsClubs.sanitizeClubName(clubName)
      if (clean.length < 2) return@launch
      val cur = settingsStore.getSettingsOnce()
      val next = cur.favoriteSportsClubs.toMutableSet()
      val existing = next.firstOrNull { it.equals(clean, ignoreCase = true) }
      if (existing != null) {
        next.remove(existing)
      } else if (next.size < PopularSportsClubs.MAX_CLUBS) {
        next.add(clean)
      }
      settingsStore.setFavoriteSportsClubs(next)
      if (cur.showBreakingNewsInBanner && cur.newsCategories.contains(NewsCategory.SPORTS)) {
        refreshBreakingNewsInternal(cur.copy(favoriteSportsClubs = next), force = true)
      }
    }
  }

  fun addCustomSportsClub(clubName: String) {
    viewModelScope.launch {
      val clean = PopularSportsClubs.sanitizeClubName(clubName)
      if (clean.length < 2) return@launch
      val cur = settingsStore.getSettingsOnce()
      if (cur.favoriteSportsClubs.any { it.equals(clean, ignoreCase = true) }) return@launch
      if (cur.favoriteSportsClubs.size >= PopularSportsClubs.MAX_CLUBS) return@launch
      val next = LinkedHashSet(cur.favoriteSportsClubs).apply { add(clean) }
      settingsStore.setFavoriteSportsClubs(next)
      if (cur.showBreakingNewsInBanner && cur.newsCategories.contains(NewsCategory.SPORTS)) {
        refreshBreakingNewsInternal(cur.copy(favoriteSportsClubs = next), force = true)
      }
    }
  }

  fun removeSportsClub(clubName: String) {
    viewModelScope.launch {
      val cur = settingsStore.getSettingsOnce()
      val next = cur.favoriteSportsClubs.filterNot { it.equals(clubName, ignoreCase = true) }.toSet()
      settingsStore.setFavoriteSportsClubs(next)
      if (cur.showBreakingNewsInBanner && cur.newsCategories.contains(NewsCategory.SPORTS)) {
        refreshBreakingNewsInternal(cur.copy(favoriteSportsClubs = next), force = true)
      }
    }
  }

  fun refreshBreakingNews() {
    viewModelScope.launch {
      val cur = settingsStore.getSettingsOnce()
      refreshBreakingNewsInternal(cur, force = true)
    }
  }

  fun setCustomPhotoTransform(zoom: Float, offsetX: Float, offsetY: Float) {
    viewModelScope.launch {
      settingsStore.setCustomPhotoTransform(zoom, offsetX, offsetY)
    }
  }

  fun setBannerMaxLines(maxLines: Int) {
    viewModelScope.launch {
      settingsStore.setBannerMaxLines(maxLines)
    }
  }

  fun setBannerRotationSeconds(seconds: Int) {
    viewModelScope.launch {
      settingsStore.setBannerRotationSeconds(seconds)
    }
  }

  private fun refreshBreakingNewsInternal(settings: WidgetSettings, force: Boolean) {
    if (!settings.showBreakingNewsInBanner) return
    newsJob?.cancel()
    newsJob = viewModelScope.launch {
      _isRefreshingNews.value = true
      val selected = repository.getSelectedSnapshotOnce()
      val fresh = NewsCache.refreshIfNeeded(
        context = appContext,
        settings = settings,
        force = force,
        localCityName = selected?.name,
        localAdminArea = selected?.adminArea,
      )
      _newsHeadlines.value = fresh
      _isRefreshingNews.value = false
    }
  }

  fun applyLookPreset(preset: LookPreset) {
    viewModelScope.launch {
      val cur = settingsStore.getSettingsOnce()
      settingsStore.applySettings(preset.applyTo(cur))
      _statusMessage.value = "\"${preset.labelTr}\" şablonu uygulandı."
    }
  }

  fun autoFitAboveIcons() {
    viewModelScope.launch {
      val cur = settingsStore.getSettingsOnce()
      settingsStore.applySettings(
        cur.copy(
          wallpaperHudEnabled = true,
          wallpaperHudVerticalPos = 0.06f,
          wallpaperHudScale = 0.88f,
          wallpaperHudHeightScale = 0.84f,
          wallpaperHudWidthFraction = 0.92f,
        ),
      )
      _statusMessage.value = "Ana ekran simgelerinin üstüne hizalandı."
    }
  }

  fun resetSettingsToDefaults() {
    viewModelScope.launch {
      settingsStore.resetToDefaults(keepOnboarding = true)
      _statusMessage.value = "Tüm ayarlar varsayılana sıfırlandı."
    }
  }

  fun importSettingsJson(raw: String) {
    viewModelScope.launch {
      val cur = settingsStore.getSettingsOnce()
      WidgetSettingsBackup.importFromJson(raw, cur)
        .onSuccess { restored ->
          settingsStore.applySettings(restored.copy(hasCompletedOnboarding = true))
          WeatherSyncWorker.schedulePeriodic(appContext, restored.updateIntervalMinutes, replaceExisting = true)
          _statusMessage.value = "Ayar yedeği başarıyla geri yüklendi."
        }
        .onFailure {
          _statusMessage.value = "Geçersiz ayar yedeği. Lütfen geçerli bir yedek metni yapıştırın."
        }
    }
  }

  fun moveCity(cityId: Long, moveUp: Boolean) {
    viewModelScope.launch {
      val list = savedCities.value.toMutableList()
      val idx = list.indexOfFirst { it.cityId == cityId }
      if (idx < 0) return@launch
      val target = if (moveUp) idx - 1 else idx + 1
      if (target !in list.indices) return@launch
      // Keep current-location city anchored only if it is flagged isCurrentLocation
      if (list[idx].isCurrentLocation || list[target].isCurrentLocation) return@launch
      val item = list.removeAt(idx)
      list.add(target, item)
      repository.reorderCities(list.map { it.cityId })
    }
  }

  fun setWeatherProvider(provider: WeatherProviderType) {
    viewModelScope.launch {
      _isRefreshing.value = true
      settingsStore.setWeatherProvider(provider)
      val res = repository.refreshAllCities()
      if (res.isSuccess) {
        _statusMessage.value = "${provider.displayName} üzerinden güncellendi."
      } else {
        _statusMessage.value =
          res.exceptionOrNull()?.message
            ?: "${provider.displayName} yanıt vermedi; bağlantıyı kontrol edin."
      }
      _isRefreshing.value = false
    }
  }

  fun setIpLocationProvider(provider: IpLocationProvider) {
    viewModelScope.launch {
      settingsStore.setIpLocationProvider(provider)
      _ipTestResult.value = null
      if (provider == IpLocationProvider.OFF) {
        _statusMessage.value = "Yedek IP konum belirleme kapatıldı."
        return@launch
      }
      val cur = settingsStore.getSettingsOnce()
      if (cur.autoLocationEnabled) {
        repository.updateFromCurrentLocation(selectIfUpdated = false, refreshWeather = true)
      }
      _statusMessage.value = "Yedek IP konum servisi: ${provider.displayName}"
    }
  }

  fun testSelectedIpProvider(provider: IpLocationProvider) {
    if (provider == IpLocationProvider.OFF) {
      _ipTestResult.value = "IP yedek servisi kapalı."
      return
    }
    viewModelScope.launch {
      _isTestingIpProvider.value = true
      _ipTestResult.value = null
      val res = locationTracker.testIpProvider(provider)
      _ipTestResult.value =
        if (res != null) {
          val regionText = if (res.adminArea.isNotBlank()) ", ${res.adminArea}" else ""
          "${provider.displayName} → ${res.cityName}$regionText (${res.country})"
        } else {
          "${provider.displayName} yanıt vermedi. Başka bir servis deneyin."
        }
      _isTestingIpProvider.value = false
    }
  }

  fun clearStatusMessage() {
    _statusMessage.value = null
  }
}
