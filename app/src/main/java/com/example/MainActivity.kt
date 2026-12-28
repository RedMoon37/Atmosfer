package com.example

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LocationCity
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.rounded.LocationCity
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.local.AppStrings
import com.example.data.local.LocalAppStrings
import com.example.data.local.WidgetSettingsBackup
import com.example.notifications.WeatherNotificationHelper
import com.example.ui.WeatherViewModel
import com.example.ui.overlay.Wallpaper3dActivity
import com.example.ui.screens.CitiesScreen
import com.example.ui.screens.OnboardingDialog
import com.example.ui.screens.WeatherHomeScreen
import com.example.ui.screens.WidgetStudioScreen
import com.example.ui.theme.AtmosferTheme
import com.example.updater.AppUpdateManager
import com.example.wallpaper.AtmosferLiveWallpaperService
import com.example.wallpaper.CustomWallpaperStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class AtmosferTab(val label: String) {
  WEATHER("Hava & 3D"),
  CITIES("Şehirler"),
  WALLPAPER("Duvar Kağıdı"),
}

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      AtmosferTheme {
        AtmosferApp()
      }
    }
  }
}

@Composable
private fun AtmosferApp(viewModel: WeatherViewModel = viewModel()) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val scope = rememberCoroutineScope()
  val snackbarHostState = remember { SnackbarHostState() }

  DisposableEffect(lifecycleOwner, viewModel) {
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_RESUME -> {
          viewModel.onAppForegroundChanged(true)
          AppUpdateManager.resumePendingInstallIfPermitted(context)
        }
        Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> viewModel.onAppForegroundChanged(false)
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  val cities by viewModel.savedCities.collectAsStateWithLifecycle()
  val settings by viewModel.widgetSettings.collectAsStateWithLifecycle()
  val nowMillis by viewModel.nowMillis.collectAsStateWithLifecycle()
  val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
  val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()
  val isSearching by viewModel.isSearching.collectAsStateWithLifecycle()
  val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
  val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
  val hasLocationPermission by viewModel.hasLocationPermission.collectAsStateWithLifecycle()
  val newsHeadlines by viewModel.newsHeadlines.collectAsStateWithLifecycle()
  val isRefreshingNews by viewModel.isRefreshingNews.collectAsStateWithLifecycle()
  val isTestingIpProvider by viewModel.isTestingIpProvider.collectAsStateWithLifecycle()
  val ipTestResult by viewModel.ipTestResult.collectAsStateWithLifecycle()

  val appStrings = remember(settings.appLanguage) { AppStrings.forLanguage(settings.appLanguage) }
  val layoutDir = remember(settings.appLanguage) {
    if (settings.appLanguage.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
  }

  val selectedCity = cities.firstOrNull { it.isSelected } ?: cities.firstOrNull()
  var currentTab by remember { mutableStateOf(AtmosferTab.WEATHER) }
  var hasCustomWallpaperPhoto by remember { mutableStateOf(false) }
  LaunchedEffect(context) {
    hasCustomWallpaperPhoto = withContext(Dispatchers.IO) {
      CustomWallpaperStorage.hasCustomBackdrop(context)
    }
  }
  var photoCropAutoOpenToken by remember { mutableStateOf(0) }

  // Handle back button from secondary tabs to main weather tab
  BackHandler(enabled = currentTab != AtmosferTab.WEATHER) {
    currentTab = AtmosferTab.WEATHER
  }

  val locationLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
      val granted =
        grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true ||
          grants[Manifest.permission.ACCESS_FINE_LOCATION] == true
      if (granted) {
        viewModel.onLocationPermissionGranted()
      } else {
        viewModel.refreshLocationPermissionState()
        scope.launch {
          snackbarHostState.showSnackbar("Konum izni verilmedi. Şehirleri manuel ekleyebilirsiniz.")
        }
      }
    }

  val notificationPermissionLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
      if (granted) {
        viewModel.setWeatherNotificationsEnabled(true)
        scope.launch {
          snackbarHostState.showSnackbar("Akıllı hava uyarı bildirimleri etkinleştirildi.")
        }
      } else {
        viewModel.setWeatherNotificationsEnabled(false)
        scope.launch {
          snackbarHostState.showSnackbar("Bildirim izni verilmedi.")
        }
      }
    }

  LaunchedEffect(statusMessage) {
    val msg = statusMessage
    if (!msg.isNullOrBlank()) {
      snackbarHostState.showSnackbar(msg)
      viewModel.clearStatusMessage()
    }
  }

  val photoPickerLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
      if (uri != null) {
        scope.launch {
          val ok = CustomWallpaperStorage.saveFromUri(context, uri)
          hasCustomWallpaperPhoto = CustomWallpaperStorage.hasCustomBackdrop(context)
          if (ok) {
            viewModel.setCustomPhotoTransform(1.0f, 0.0f, 0.0f)
            photoCropAutoOpenToken++
          }
          snackbarHostState.showSnackbar(
            if (ok) {
              "Fotoğrafınız kaydedildi. Görünecek kısmı sürükleyip yakınlaştırabilirsiniz."
            } else {
              "Fotoğraf okunamadı. Lütfen başka bir görsel deneyin."
            },
          )
        }
      }
    }

  val launch3dOverlay = {
    context.startActivity(Intent(context, Wallpaper3dActivity::class.java))
  }

  val launchLiveWallpaper = {
    val launched = AtmosferLiveWallpaperService.launchLiveWallpaperPicker(context)
    if (!launched) {
      scope.launch {
        snackbarHostState.showSnackbar(
          "Telefon ayarlarındaki Duvar Kağıdı bölümünden Atmosfer 3D Canlı Hava'yı seçebilirsiniz.",
        )
      }
    }
  }

  if (!settings.hasCompletedOnboarding) {
    OnboardingDialog(
      onRequestLocation = {
        locationLauncher.launch(
          arrayOf(
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.ACCESS_FINE_LOCATION,
          ),
        )
      },
      onSelectPreset = { preset -> viewModel.applyLookPreset(preset) },
      onSetLiveWallpaper = launchLiveWallpaper,
      onFinish = { viewModel.completeOnboarding() },
    )
  }

  CompositionLocalProvider(
    LocalAppStrings provides appStrings,
    LocalLayoutDirection provides layoutDir,
  ) {
  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useRail = maxWidth >= 700.dp

    fun tabLabel(tab: AtmosferTab): String = when (tab) {
      AtmosferTab.WEATHER -> appStrings.navWeather
      AtmosferTab.CITIES -> appStrings.navCities
      AtmosferTab.WALLPAPER -> appStrings.navWallpaper
    }

    Scaffold(
      snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
      bottomBar = {
        if (!useRail) {
          NavigationBar {
            AtmosferTab.entries.forEach { tab ->
              val selected = currentTab == tab
              val icon =
                when (tab) {
                  AtmosferTab.WEATHER ->
                    if (selected) Icons.Rounded.WbSunny else Icons.Outlined.WbSunny
                  AtmosferTab.CITIES ->
                    if (selected) Icons.Rounded.LocationCity else Icons.Outlined.LocationCity
                  AtmosferTab.WALLPAPER ->
                    if (selected) Icons.Rounded.Wallpaper else Icons.Outlined.Wallpaper
                }
              val label = tabLabel(tab)
              NavigationBarItem(
                selected = selected,
                onClick = { currentTab = tab },
                icon = { Icon(icon, contentDescription = label) },
                label = { Text(label) },
                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}"),
              )
            }
          }
        }
      },
    ) { innerPadding ->
      Row(
        modifier = Modifier
          .fillMaxSize()
          .padding(innerPadding),
      ) {
        if (useRail) {
          NavigationRail {
            AtmosferTab.entries.forEach { tab ->
              val selected = currentTab == tab
              val icon =
                when (tab) {
                  AtmosferTab.WEATHER ->
                    if (selected) Icons.Rounded.WbSunny else Icons.Outlined.WbSunny
                  AtmosferTab.CITIES ->
                    if (selected) Icons.Rounded.LocationCity else Icons.Outlined.LocationCity
                  AtmosferTab.WALLPAPER ->
                    if (selected) Icons.Rounded.Wallpaper else Icons.Outlined.Wallpaper
                }
              val label = tabLabel(tab)
              NavigationRailItem(
                selected = selected,
                onClick = { currentTab = tab },
                icon = { Icon(icon, contentDescription = label) },
                label = { Text(label) },
              )
            }
          }
        }

        when (currentTab) {
          AtmosferTab.WEATHER ->
            WeatherHomeScreen(
              cities = cities,
              selectedCity = selectedCity,
              settings = settings,
              nowMillis = nowMillis,
              isRefreshing = isRefreshing,
              onSelectCity = { viewModel.selectCity(it) },
              onRefresh = { viewModel.refreshAll() },
              onLaunch3dScreen = launch3dOverlay,
              onSetLiveWallpaper = launchLiveWallpaper,
              newsHeadlines = newsHeadlines,
              modifier = Modifier.weight(1f),
            )

          AtmosferTab.CITIES ->
            CitiesScreen(
              cities = cities,
              searchQuery = searchQuery,
              searchResults = searchResults,
              isSearching = isSearching,
              autoLocationEnabled = settings.autoLocationEnabled,
              hasLocationPermission = hasLocationPermission,
              use24HourClock = settings.use24HourClock,
              nowMillis = nowMillis,
              onSearchQueryChange = { viewModel.onSearchQueryChanged(it) },
              onAddCity = {
                viewModel.addCity(it)
                currentTab = AtmosferTab.WEATHER
              },
              onSelectCity = {
                viewModel.selectCity(it)
                currentTab = AtmosferTab.WEATHER
              },
              onDeleteCity = { viewModel.deleteCity(it) },
              onMoveCity = { id, moveUp -> viewModel.moveCity(id, moveUp) },
              onToggleAutoLocation = { enabled ->
                viewModel.setAutoLocationEnabled(enabled)
                if (enabled && !hasLocationPermission) {
                  locationLauncher.launch(
                    arrayOf(
                      Manifest.permission.ACCESS_COARSE_LOCATION,
                      Manifest.permission.ACCESS_FINE_LOCATION,
                    ),
                  )
                }
              },
              onRequestLocationPermission = {
                locationLauncher.launch(
                  arrayOf(
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                    Manifest.permission.ACCESS_FINE_LOCATION,
                  ),
                )
              },
              settings = settings,
              modifier = Modifier.weight(1f),
            )

          AtmosferTab.WALLPAPER ->
            WidgetStudioScreen(
              selectedCity = selectedCity,
              settings = settings,
              nowMillis = nowMillis,
              onUse24HourChange = { viewModel.setUse24HourClock(it) },
              onProviderChange = { viewModel.setWeatherProvider(it) },
              onOverlay3dIntensityChange = { viewModel.setOverlay3dIntensity(it) },
              onWallpaperHudEnabledChange = { viewModel.setWallpaperHudEnabled(it) },
              onWallpaperHudVerticalPosChange = { viewModel.setWallpaperHudVerticalPos(it) },
              onWallpaperHudScaleChange = { viewModel.setWallpaperHudScale(it) },
              onWallpaperHudOpacityChange = { viewModel.setWallpaperHudOpacity(it) },
              onWallpaperHudWidthChange = { viewModel.setWallpaperHudWidthFraction(it) },
              onWallpaperHudHeightChange = { viewModel.setWallpaperHudHeightScale(it) },
              onShowSecondsChange = { viewModel.setShowSeconds(it) },
              onShowYearInDateChange = { viewModel.setShowYearInDate(it) },
              onUpdateIntervalChange = { viewModel.setUpdateIntervalMinutes(it) },
              onShowTurkeyHolidaysChange = { viewModel.setShowTurkeyHolidays(it) },
              onShowCurrentIconChange = { viewModel.setShowCurrentWeatherIcon(it) },
              onWallpaperTargetFpsChange = { viewModel.setWallpaperTargetFps(it) },
              onShowHourlyForecastChange = { viewModel.setShowHourlyForecast(it) },
              onShowDailyForecastChange = { viewModel.setShowDailyForecast(it) },
              onClockColorChange = { viewModel.setClockColorArgb(it) },
              onClockSizeChange = { viewModel.setClockSizeScale(it) },
              onCelestialSizeChange = { viewModel.setCelestialSizeScale(it) },
              onEnableGyroParallaxChange = { viewModel.setEnableGyroParallax(it) },
              onGyroParallaxStrengthChange = { viewModel.setGyroParallaxStrength(it) },
              onHorizonStyleChange = { viewModel.setHorizonStyle(it) },
              onAmoledNightModeChange = { viewModel.setAmoledNightMode(it) },
              onAutoContrastModeChange = { viewModel.setAutoContrastMode(it) },
              onEnableGlassDropsChange = { viewModel.setEnableGlassDrops(it) },
              onEnableNightAuroraChange = { viewModel.setEnableNightAurora(it) },
              onShowHourlyPrecipProbChange = { viewModel.setShowHourlyPrecipProb(it) },
              onShowExtraMetricsRowChange = { viewModel.setShowExtraMetricsRow(it) },
              onShowWeatherAlertsChange = { viewModel.setShowWeatherAlerts(it) },
              onSmartBatterySaverChange = { viewModel.setSmartBatterySaver(it) },
              onTempUnitChange = { viewModel.setTempUnit(it) },
              onWindUnitChange = { viewModel.setWindUnit(it) },
              onCountdownModeChange = { viewModel.setCountdownMode(it) },
              onCustomCountdownSave = { title, dateIso -> viewModel.setCustomCountdown(title, dateIso) },
              onShowOnlyFeelsLikeChange = { viewModel.setShowOnlyFeelsLike(it) },
              onAutoTempColorChange = { viewModel.setAutoTempColor(it) },
              onClockFollowsFeelsLikeColorChange = { viewModel.setClockFollowsFeelsLikeColor(it) },
              onClockFontStyleChange = { viewModel.setClockFontStyle(it) },
              onDoubleTapActionChange = { viewModel.setDoubleTapAction(it) },
              onWeatherNotificationsEnabledChange = { enabled ->
                if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !WeatherNotificationHelper.hasNotificationPermission(context)) {
                  notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                  viewModel.setWeatherNotificationsEnabled(enabled)
                }
              },
              onQuietHoursChange = { start, end -> viewModel.setQuietHours(start, end) },
              onApplyLookPreset = { preset -> viewModel.applyLookPreset(preset) },
              onAutoFitAboveIcons = { viewModel.autoFitAboveIcons() },
              onResetDefaults = { viewModel.resetSettingsToDefaults() },
              onImportSettingsJson = { raw, callback ->
                val result = WidgetSettingsBackup.importFromJson(raw, settings)
                callback(result)
                if (result.isSuccess) {
                  viewModel.importSettingsJson(raw)
                }
              },
              onPet1TypeChange = { viewModel.setPet1Type(it) },
              onPet2TypeChange = { viewModel.setPet2Type(it) },
              onPetSizeScaleChange = { viewModel.setPetSizeScale(it) },
              newsHeadlines = newsHeadlines,
              isRefreshingNews = isRefreshingNews,
              onAppLanguageChange = { viewModel.setAppLanguage(it) },
              onToggleBreakingNews = { viewModel.setShowBreakingNewsInBanner(it) },
              onToggleNewsCategory = { viewModel.toggleNewsCategory(it) },
              onToggleSportsClub = { viewModel.toggleSportsClub(it) },
              onAddCustomSportsClub = { viewModel.addCustomSportsClub(it) },
              onRemoveSportsClub = { viewModel.removeSportsClub(it) },
              onRefreshNews = { viewModel.refreshBreakingNews() },
              onCustomPhotoTransformChange = { zoom, ox, oy -> viewModel.setCustomPhotoTransform(zoom, ox, oy) },
              onBannerMaxLinesChange = { viewModel.setBannerMaxLines(it) },
              onBannerRotationSecondsChange = { viewModel.setBannerRotationSeconds(it) },
              photoCropAutoOpenToken = photoCropAutoOpenToken,
              hasCustomWallpaperPhoto = hasCustomWallpaperPhoto,
              onPickCustomWallpaperPhoto = {
                photoPickerLauncher.launch(
                  PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                )
              },
              onClearCustomWallpaperPhoto = {
                CustomWallpaperStorage.clear(context)
                hasCustomWallpaperPhoto = false
                viewModel.setCustomPhotoTransform(1.0f, 0.0f, 0.0f)
                scope.launch {
                  snackbarHostState.showSnackbar("Dinamik gökyüzü arka planı etkinleştirildi.")
                }
              },
              onSetLiveWallpaperClick = launchLiveWallpaper,
              onLaunch3dScreenClick = launch3dOverlay,
              savedCities = cities,
              onSelectCity = { viewModel.selectCity(it) },
              onDeleteCity = { viewModel.deleteCity(it) },
              onManageCitiesClick = { currentTab = AtmosferTab.CITIES },
              onIpLocationProviderChange = { viewModel.setIpLocationProvider(it) },
              onTestIpLocationProvider = { viewModel.testSelectedIpProvider(it) },
              isTestingIpProvider = isTestingIpProvider,
              ipTestResult = ipTestResult,
              modifier = Modifier.weight(1f),
            )
        }
      }
    }
  }
  }
}
