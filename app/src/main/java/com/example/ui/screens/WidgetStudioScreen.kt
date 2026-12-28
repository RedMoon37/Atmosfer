package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.data.local.AppLanguage
import com.example.data.local.ClockColorPresets
import com.example.data.local.ClockFontStyle
import com.example.data.local.LocalAppStrings
import com.example.data.local.LookPreset
import com.example.data.local.WallpaperDoubleTapAction
import com.example.data.local.WidgetSettings
import com.example.data.model.CityWeatherSnapshot
import com.example.data.model.CountdownMode
import com.example.data.model.HorizonStyle
import com.example.data.model.IpLocationProvider
import com.example.data.model.NewsCategory
import com.example.data.model.NewsHeadline
import com.example.data.model.Season
import com.example.data.model.TempUnit
import com.example.data.model.TimeOfDayPhase
import com.example.data.model.WallpaperPetType
import com.example.data.model.WeatherCondition
import com.example.data.model.WeatherProviderType
import com.example.data.model.WindUnit
import com.example.ui.weather3d.Weather3dSceneCanvas
import com.example.ui.weather3d.rememberDeviceTiltParallax
import com.example.wallpaper.CustomWallpaperStorage
import com.example.wallpaper.WallpaperHudRenderer
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun WidgetStudioScreen(
  selectedCity: CityWeatherSnapshot?,
  settings: WidgetSettings,
  nowMillis: Long,
  onUse24HourChange: (Boolean) -> Unit,
  onProviderChange: (WeatherProviderType) -> Unit,
  onOverlay3dIntensityChange: (Float) -> Unit,
  onWallpaperHudEnabledChange: (Boolean) -> Unit,
  onWallpaperHudVerticalPosChange: (Float) -> Unit,
  onWallpaperHudScaleChange: (Float) -> Unit,
  onWallpaperHudOpacityChange: (Float) -> Unit,
  onWallpaperHudWidthChange: (Float) -> Unit,
  onWallpaperHudHeightChange: (Float) -> Unit,
  onShowSecondsChange: (Boolean) -> Unit,
  onShowYearInDateChange: (Boolean) -> Unit,
  onUpdateIntervalChange: (Int) -> Unit,
  onShowTurkeyHolidaysChange: (Boolean) -> Unit,
  onShowCurrentIconChange: (Boolean) -> Unit,
  onWallpaperTargetFpsChange: (Int) -> Unit,
  onShowHourlyForecastChange: (Boolean) -> Unit,
  onShowDailyForecastChange: (Boolean) -> Unit,
  onClockColorChange: (Int) -> Unit,
  onClockSizeChange: (Float) -> Unit,
  onCelestialSizeChange: (Float) -> Unit,
  onEnableGyroParallaxChange: (Boolean) -> Unit,
  onGyroParallaxStrengthChange: (Float) -> Unit,
  onHorizonStyleChange: (HorizonStyle) -> Unit,
  onAmoledNightModeChange: (Boolean) -> Unit,
  onAutoContrastModeChange: (Boolean) -> Unit,
  onEnableGlassDropsChange: (Boolean) -> Unit,
  onEnableNightAuroraChange: (Boolean) -> Unit,
  onShowHourlyPrecipProbChange: (Boolean) -> Unit,
  onShowExtraMetricsRowChange: (Boolean) -> Unit,
  onShowWeatherAlertsChange: (Boolean) -> Unit,
  onSmartBatterySaverChange: (Boolean) -> Unit,
  onTempUnitChange: (TempUnit) -> Unit,
  onWindUnitChange: (WindUnit) -> Unit,
  onCountdownModeChange: (CountdownMode) -> Unit,
  onCustomCountdownSave: (String, String) -> Unit,
  onShowOnlyFeelsLikeChange: (Boolean) -> Unit,
  onAutoTempColorChange: (Boolean) -> Unit,
  onClockFollowsFeelsLikeColorChange: (Boolean) -> Unit,
  onClockFontStyleChange: (ClockFontStyle) -> Unit = {},
  onDoubleTapActionChange: (WallpaperDoubleTapAction) -> Unit = {},
  onWeatherNotificationsEnabledChange: (Boolean) -> Unit = {},
  onQuietHoursChange: (Int, Int) -> Unit = { _, _ -> },
  onApplyLookPreset: (LookPreset) -> Unit = {},
  onAutoFitAboveIcons: () -> Unit = {},
  onResetDefaults: () -> Unit = {},
  onImportSettingsJson: (String, (Result<WidgetSettings>) -> Unit) -> Unit = { _, _ -> },
  onPet1TypeChange: (WallpaperPetType) -> Unit = {},
  onPet2TypeChange: (WallpaperPetType) -> Unit = {},
  onPetSizeScaleChange: (Float) -> Unit = {},
  newsHeadlines: List<NewsHeadline> = emptyList(),
  isRefreshingNews: Boolean = false,
  onAppLanguageChange: (AppLanguage) -> Unit = {},
  onToggleBreakingNews: (Boolean) -> Unit = {},
  onToggleNewsCategory: (NewsCategory) -> Unit = {},
  onToggleSportsClub: (String) -> Unit = {},
  onAddCustomSportsClub: (String) -> Unit = {},
  onRemoveSportsClub: (String) -> Unit = {},
  onRefreshNews: () -> Unit = {},
  onCustomPhotoTransformChange: (Float, Float, Float) -> Unit = { _, _, _ -> },
  onBannerMaxLinesChange: (Int) -> Unit = {},
  onBannerRotationSecondsChange: (Int) -> Unit = {},
  photoCropAutoOpenToken: Int = 0,
  hasCustomWallpaperPhoto: Boolean,
  onPickCustomWallpaperPhoto: () -> Unit,
  onClearCustomWallpaperPhoto: () -> Unit,
  onSetLiveWallpaperClick: () -> Unit,
  onLaunch3dScreenClick: () -> Unit,
  savedCities: List<CityWeatherSnapshot> = emptyList(),
  onSelectCity: (Long) -> Unit = {},
  onDeleteCity: (Long) -> Unit = {},
  onManageCitiesClick: () -> Unit = {},
  onIpLocationProviderChange: (IpLocationProvider) -> Unit = {},
  onTestIpLocationProvider: (IpLocationProvider) -> Unit = {},
  isTestingIpProvider: Boolean = false,
  ipTestResult: String? = null,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val strings = LocalAppStrings.current
  val previewHudRenderer = remember(context) { WallpaperHudRenderer(context) }
  DisposableEffect(previewHudRenderer) {
    onDispose { previewHudRenderer.release() }
  }
  var customBackdropBitmap by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
  LaunchedEffect(hasCustomWallpaperPhoto, photoCropAutoOpenToken, context) {
    val loaded = if (hasCustomWallpaperPhoto) {
      withContext(Dispatchers.IO) {
        CustomWallpaperStorage.loadBitmap(context)
      }
    } else {
      null
    }
    customBackdropBitmap = loaded
  }
  DisposableEffect(Unit) {
    onDispose {
      customBackdropBitmap = null
    }
  }
  val hudTransition = rememberInfiniteTransition(label = "hud_preview_anim")
  val hudAnimTimeState = hudTransition.animateFloat(
    initialValue = 0f,
    targetValue = 2.4f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 2400, easing = LinearEasing),
      repeatMode = RepeatMode.Restart,
    ),
    label = "hud_preview_phase",
  )

  var selectedPresetId by remember { mutableStateOf("live") }
  var showLayoutGuide by remember { mutableStateOf(false) }
  var showCustomColorDialog by remember { mutableStateOf(false) }
  var showPhotoCropDialog by remember { mutableStateOf(false) }
  LaunchedEffect(photoCropAutoOpenToken, hasCustomWallpaperPhoto) {
    if (photoCropAutoOpenToken > 0 && hasCustomWallpaperPhoto) {
      showPhotoCropDialog = true
    }
  }
  val tiltState = rememberDeviceTiltParallax(
    enabled = settings.enableGyroParallax,
    strength = settings.gyroParallaxStrength,
  )
  val (tiltX, tiltY) = tiltState.value

  val activePreset = StudioSimulationPresets.all.firstOrNull { it.id == selectedPresetId }
    ?: StudioSimulationPresets.all.first()

  val condition = activePreset.condition ?: selectedCity?.condition ?: WeatherCondition.PARTLY_CLOUDY
  val phase = activePreset.phase ?: selectedCity?.currentPhase(nowMillis) ?: TimeOfDayPhase.AFTERNOON
  val showMoon =
    if (activePreset.forceFullMoon) true
    else if (activePreset.phase != null) activePreset.phase.isNightLike
    else selectedCity?.isAfterSunset(nowMillis) ?: phase.isNightLike
  val windSpeedKmh = activePreset.windSpeedKmh ?: selectedCity?.windSpeedKmh?.toFloat() ?: 12f
  val season = selectedCity?.currentSeason(nowMillis) ?: Season.fromDate(nowMillis)

  // Reference Full Moon timestamp (synodic cycle half past J2000 new moon) for Dolunay preview
  val previewNowMillis =
    if (activePreset.forceFullMoon) {
      val refNewMoon = 947_182_440_000L
      val synodicMs = (29.530588853 * 86_400_000.0).toLong()
      refNewMoon + synodicMs / 2 + ((nowMillis - refNewMoon) / synodicMs) * synodicMs
    } else {
      nowMillis
    }

  val previewSnapshot =
    if (activePreset.id == "live" || selectedCity == null) {
      selectedCity
    } else {
      val simWmo =
        when (activePreset.condition) {
          WeatherCondition.CLEAR -> 0
          WeatherCondition.PARTLY_CLOUDY -> 2
          WeatherCondition.FOG -> 45
          WeatherCondition.RAIN -> 61
          WeatherCondition.SNOW -> 73
          WeatherCondition.THUNDERSTORM -> 95
          else -> selectedCity.weatherCode
        }
      selectedCity.copy(
        weatherCode = simWmo,
        isDay = !showMoon,
        windSpeedKmh = windSpeedKmh.toDouble(),
      )
    }

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background),
    contentAlignment = Alignment.TopCenter,
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 760.dp)
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Text(
        text = strings.studioTitle,
        style = MaterialTheme.typography.headlineLarge,
      )
      Text(
        text = strings.studioSubtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      // Live Interactive Phone Preview + Simulation + Layout Guide Card
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "${strings.livePreviewLabel} • ${settings.wallpaperTargetFps} FPS",
              style = MaterialTheme.typography.titleMedium,
            )
            FilterChip(
              selected = showLayoutGuide,
              onClick = { showLayoutGuide = !showLayoutGuide },
              leadingIcon = {
                Icon(
                  imageVector = Icons.Rounded.GridView,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
              },
              label = { Text(strings.iconGuideLabel) },
              modifier = Modifier.testTag("toggle_layout_guide_chip"),
            )
          }

          BoxWithConstraints(
            modifier = Modifier
              .fillMaxWidth()
              .height(360.dp)
              .clip(RoundedCornerShape(24.dp)),
          ) {
            val density = LocalDensity.current
            val previewWidthPx = with(density) { maxWidth.toPx() }
            val previewHeightPx = with(density) { maxHeight.toPx() }
            val activeHeadlines = if (settings.showBreakingNewsInBanner) newsHeadlines else emptyList()
            val heroCenterY =
              previewHudRenderer.computeHeroCenterY(
                width = previewWidthPx,
                height = previewHeightPx,
                snapshot = previewSnapshot,
                settings = settings,
                nowMillis = previewNowMillis,
                newsHeadlines = activeHeadlines,
              )
            val panelBottomY =
              if (customBackdropBitmap != null && settings.wallpaperHudEnabled) {
                previewHudRenderer.computePanelBottomY(
                  width = previewWidthPx,
                  height = previewHeightPx,
                  snapshot = previewSnapshot,
                  settings = settings,
                  nowMillis = previewNowMillis,
                  parallaxY = tiltY,
                  newsHeadlines = activeHeadlines,
                )
              } else {
                null
              }
            Weather3dSceneCanvas(
              condition = condition,
              phase = phase,
              intensity = settings.overlay3dIntensity,
              drawSkyBackdrop = customBackdropBitmap == null,
              customBackdrop = customBackdropBitmap,
              nowMillis = previewNowMillis,
              sunriseLabel = null,
              sunsetLabel = null,
              showMoon = showMoon,
              windSpeedKmh = windSpeedKmh,
              season = season,
              horizonStyle = settings.horizonStyle,
              amoledNightMode = settings.amoledNightMode,
              enableGlassDrops = settings.enableGlassDrops,
              enableNightAurora = settings.enableNightAurora,
              parallaxX = tiltX,
              parallaxY = tiltY,
              celestialSizeScale = settings.celestialSizeScale,
              celestialCenterY = heroCenterY,
              customBackdropTopY = panelBottomY,
              customBackdropZoom = settings.customPhotoZoom,
              customBackdropOffsetX = settings.customPhotoOffsetX,
              customBackdropOffsetY = settings.customPhotoOffsetY,
              pet1Type = settings.pet1Type,
              pet2Type = settings.pet2Type,
              petSizeScale = settings.petSizeScale,
              targetFps = settings.wallpaperTargetFps,
              modifier = Modifier.fillMaxSize(),
            )
            Canvas(modifier = Modifier.fillMaxSize()) {
              drawIntoCanvas { canvas ->
                previewHudRenderer.draw(
                  canvas = canvas.nativeCanvas,
                  width = size.width,
                  height = size.height,
                  snapshot = previewSnapshot,
                  settings = settings,
                  nowMillis = previewNowMillis,
                  parallaxX = tiltX,
                  parallaxY = tiltY,
                  animTimeSec = hudAnimTimeState.value,
                  showLayoutGuide = showLayoutGuide,
                  newsHeadlines = activeHeadlines,
                )
              }
            }
          }

          // Instant Weather Simulation Chips
          Text(
            text = "Hızlı Simülasyon",
            style = MaterialTheme.typography.labelLarge,
          )
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            StudioSimulationPresets.all.forEach { preset ->
              FilterChip(
                selected = selectedPresetId == preset.id,
                onClick = { selectedPresetId = preset.id },
                label = { Text(preset.label) },
                modifier = Modifier.testTag("sim_preset_${preset.id}"),
              )
            }
          }

          Button(
            onClick = onSetLiveWallpaperClick,
            modifier = Modifier
              .fillMaxWidth()
              .height(50.dp)
              .testTag("set_live_wallpaper_button"),
          ) {
            Icon(Icons.Rounded.Wallpaper, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(strings.enableLiveWallpaper)
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            OutlinedButton(
              onClick = onPickCustomWallpaperPhoto,
              modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("pick_custom_wallpaper_button"),
            ) {
              Icon(Icons.Rounded.Image, contentDescription = null)
              Spacer(modifier = Modifier.width(6.dp))
              Text(if (hasCustomWallpaperPhoto) strings.changePhotoLabel else strings.myPhotoLabel)
            }
            if (hasCustomWallpaperPhoto) {
              OutlinedButton(
                onClick = onClearCustomWallpaperPhoto,
                modifier = Modifier
                  .height(48.dp)
                  .testTag("clear_custom_wallpaper_button"),
              ) {
                Text(strings.dynamicSkyLabel)
              }
            }
          }
          if (hasCustomWallpaperPhoto) {
            OutlinedButton(
              onClick = { showPhotoCropDialog = true },
              enabled = customBackdropBitmap != null,
              modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("edit_custom_photo_crop_button"),
            ) {
              Icon(Icons.Rounded.Crop, contentDescription = null)
              Spacer(modifier = Modifier.width(6.dp))
              Text(strings.adjustPhotoLabel)
            }
            Text(
              text = strings.photoFittedBelowHint,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          OutlinedButton(
            onClick = onLaunch3dScreenClick,
            modifier = Modifier
              .fillMaxWidth()
              .height(48.dp)
              .testTag("studio_launch_3d_button"),
          ) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(strings.inApp3dPreviewLabel)
          }
        }
      }

      // One-tap Look Presets, Auto-Fit Above Icons & Reset
      LookPresetsCard(
        onApplyPreset = onApplyLookPreset,
        onAutoFitAboveIcons = onAutoFitAboveIcons,
        onResetDefaults = onResetDefaults,
      )

      // Display & Content Settings Section (expanded by default)
      CollapsibleStudioSection(
        title = "Saat, Görünüm ve Renk",
        subtitle = "Yazı tipi, renk, konum ve gösterilecek bilgiler",
        initiallyExpanded = true,
        tagId = "clock_display",
      ) {
          StudioSwitch("Saat, Tarih ve Tahminleri Göster", settings.wallpaperHudEnabled, onWallpaperHudEnabledChange)
          StudioSwitch("24 Saat Formatı", settings.use24HourClock, onUse24HourChange)
          StudioSwitch("Saatte Saniyeleri Göster", settings.showSeconds, onShowSecondsChange)
          StudioSwitch("Tarihte Yılı Göster", settings.showYearInDate, onShowYearInDateChange)
          StudioSwitch("Anlık Hava Durumu Simgesini Göster", settings.showCurrentWeatherIcon, onShowCurrentIconChange)
          StudioSwitch("Saatlik Tahminleri Göster", settings.showHourlyForecast, onShowHourlyForecastChange)
          StudioSwitch("Günlük Tahminleri Göster", settings.showDailyForecast, onShowDailyForecastChange)
          StudioSwitch("Resmi Tatilleri Göster", settings.showTurkeyHolidays, onShowTurkeyHolidaysChange)
          StudioSwitch("Sadece Hissedilen Sıcaklığı Göster", settings.showOnlyFeelsLike, onShowOnlyFeelsLikeChange)
          StudioSwitch("Sıcaklığa Göre Otomatik Renk", settings.autoTempColor, onAutoTempColorChange)
          StudioSwitch("Saat Rengi Hissedilen Sıcaklığı Takip Etsin", settings.clockFollowsFeelsLikeColor, onClockFollowsFeelsLikeColorChange)

          Text(text = "Saat Yazı Tipi", style = MaterialTheme.typography.labelLarge)
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            ClockFontStyle.entries.forEach { font ->
              FilterChip(
                selected = settings.clockFontStyle == font,
                onClick = { onClockFontStyleChange(font) },
                label = { Text(font.labelTr) },
                modifier = Modifier.testTag("clock_font_${font.id}"),
              )
            }
          }

          Text(text = "Saat Rengi", style = MaterialTheme.typography.labelLarge)
          if (settings.clockFollowsFeelsLikeColor) {
            Text(
              text = "Hissedilen sıcaklığa göre otomatik renk etkin.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.primary,
            )
          }
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            ClockColorPresets.options.forEach { (argb, label) ->
              val isSelected = settings.clockColorArgb == argb
              val isDarkSwatch =
                android.graphics.Color.red(argb) * 0.299 +
                  android.graphics.Color.green(argb) * 0.587 +
                  android.graphics.Color.blue(argb) * 0.114 < 145.0
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                  .size(48.dp)
                  .clip(CircleShape)
                  .clickable { onClockColorChange(argb) }
                  .semantics { contentDescription = "Saat rengi: $label" }
                  .testTag("clock_color_$label"),
              ) {
                Box(
                  contentAlignment = Alignment.Center,
                  modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Color(argb))
                    .border(
                      width = if (isSelected) 3.dp else 1.5.dp,
                      color = if (isSelected) MaterialTheme.colorScheme.primary else Color(0x66FFFFFF),
                      shape = CircleShape,
                    ),
                ) {
                  if (isSelected) {
                    Icon(
                      imageVector = Icons.Rounded.Check,
                      contentDescription = null,
                      tint = if (isDarkSwatch) Color.White else Color(0xFF0F172A),
                      modifier = Modifier.size(18.dp),
                    )
                  }
                }
              }
            }
            val isCustomSelected = ClockColorPresets.options.none { it.first == settings.clockColorArgb }
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable { showCustomColorDialog = true }
                .semantics { contentDescription = "Özel saat rengi seç" }
                .testTag("clock_color_custom_button"),
            ) {
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                  .size(34.dp)
                  .clip(CircleShape)
                  .background(
                    if (isCustomSelected) Color(settings.clockColorArgb)
                    else MaterialTheme.colorScheme.secondaryContainer,
                  )
                  .border(
                    width = if (isCustomSelected) 3.dp else 1.5.dp,
                    color = if (isCustomSelected) MaterialTheme.colorScheme.primary else Color(0x66FFFFFF),
                    shape = CircleShape,
                  ),
              ) {
                val isCustomDark =
                  android.graphics.Color.red(settings.clockColorArgb) * 0.299 +
                    android.graphics.Color.green(settings.clockColorArgb) * 0.587 +
                    android.graphics.Color.blue(settings.clockColorArgb) * 0.114 < 145.0
                Icon(
                  imageVector = Icons.Rounded.Palette,
                  contentDescription = null,
                  tint =
                    if (!isCustomSelected) MaterialTheme.colorScheme.onSecondaryContainer
                    else if (isCustomDark) Color.White
                    else Color(0xFF0F172A),
                  modifier = Modifier.size(18.dp),
                )
              }
            }
          }
          if (showCustomColorDialog) {
            CustomClockColorDialog(
              initialColorArgb = settings.clockColorArgb,
              onDismiss = { showCustomColorDialog = false },
              onColorPicked = { picked ->
                onClockColorChange(picked)
                showCustomColorDialog = false
              },
            )
          }

          Text(
            text = "Saat Boyutu: ${(settings.clockSizeScale * 100).roundToInt()}%",
            style = MaterialTheme.typography.labelLarge,
          )
          Slider(
            value = settings.clockSizeScale,
            onValueChange = onClockSizeChange,
            valueRange = 0.70f..1.55f,
            modifier = Modifier.testTag("clock_size_slider"),
          )

          if (settings.wallpaperHudEnabled) {
            Text(
              text = "Dikey Konum: ${(settings.wallpaperHudVerticalPos * 100).roundToInt()}%",
              style = MaterialTheme.typography.labelLarge,
            )
            Slider(
              value = settings.wallpaperHudVerticalPos,
              onValueChange = onWallpaperHudVerticalPosChange,
              valueRange = 0.0f..0.58f,
              modifier = Modifier.testTag("wallpaper_hud_pos_slider"),
            )

            Text(
              text = "Panel Genişliği: ${(settings.wallpaperHudWidthFraction * 100).roundToInt()}%",
              style = MaterialTheme.typography.labelLarge,
            )
            Slider(
              value = settings.wallpaperHudWidthFraction,
              onValueChange = onWallpaperHudWidthChange,
              valueRange = 0.65f..0.98f,
              modifier = Modifier.testTag("wallpaper_hud_width_slider"),
            )

            Text(
              text = "Panel Yüksekliği: ${(settings.wallpaperHudHeightScale * 100).roundToInt()}%",
              style = MaterialTheme.typography.labelLarge,
            )
            Slider(
              value = settings.wallpaperHudHeightScale,
              onValueChange = onWallpaperHudHeightChange,
              valueRange = 0.75f..1.45f,
              modifier = Modifier.testTag("wallpaper_hud_height_slider"),
            )

            Text(
              text = "Yazı / Simge Boyutu: ${(settings.wallpaperHudScale * 100).roundToInt()}%",
              style = MaterialTheme.typography.labelLarge,
            )
            Slider(
              value = settings.wallpaperHudScale,
              onValueChange = onWallpaperHudScaleChange,
              valueRange = 0.75f..1.25f,
              modifier = Modifier.testTag("wallpaper_hud_scale_slider"),
            )

            Text(
              text = "Arka Plan Opaklığı: ${(settings.wallpaperHudOpacity * 100).roundToInt()}%",
              style = MaterialTheme.typography.labelLarge,
            )
            Slider(
              value = settings.wallpaperHudOpacity,
              onValueChange = onWallpaperHudOpacityChange,
              valueRange = 0f..0.85f,
              modifier = Modifier.testTag("wallpaper_hud_opacity_slider"),
            )
          }
      }

      // Atmosphere, Parallax & Horizon Section
      CollapsibleStudioSection(
        title = "Atmosfer, Derinlik ve Ufuk",
        subtitle = "Ufuk silueti, jiroskop eğimi, AMOLED ve yağmur damlaları",
        initiallyExpanded = false,
        tagId = "atmosphere",
      ) {
        AtmosphereHorizonCard(
          settings = settings,
          onCelestialSizeChange = onCelestialSizeChange,
          onHorizonStyleChange = onHorizonStyleChange,
          onEnableGyroParallaxChange = onEnableGyroParallaxChange,
          onGyroParallaxStrengthChange = onGyroParallaxStrengthChange,
          onAmoledNightModeChange = onAmoledNightModeChange,
          onAutoContrastModeChange = onAutoContrastModeChange,
          onEnableGlassDropsChange = onEnableGlassDropsChange,
          onEnableNightAuroraChange = onEnableNightAuroraChange,
          wrapInCard = false,
        )
      }

      // Cute Free-Roaming Wallpaper Pets Section
      CollapsibleStudioSection(
        title = strings.sectionPetsTitle,
        subtitle = strings.sectionPetsSub,
        initiallyExpanded = false,
        tagId = "pets",
      ) {
        WallpaperPetsSectionContent(
          settings = settings,
          animTimeSecProvider = { hudAnimTimeState.value },
          onPet1Change = onPet1TypeChange,
          onPet2Change = onPet2TypeChange,
          onPetSizeChange = onPetSizeScaleChange,
        )
      }

      // Breaking News Headlines & Sports Clubs Section
      CollapsibleStudioSection(
        title = strings.sectionNewsTitle,
        subtitle = strings.sectionNewsSub,
        initiallyExpanded = false,
        tagId = "news",
      ) {
        BreakingNewsSectionContent(
          settings = settings,
          headlines = newsHeadlines,
          isRefreshingNews = isRefreshingNews,
          onToggleBreakingNews = onToggleBreakingNews,
          onToggleCategory = onToggleNewsCategory,
          onToggleClub = onToggleSportsClub,
          onAddCustomClub = onAddCustomSportsClub,
          onRemoveClub = onRemoveSportsClub,
          onRefreshNews = onRefreshNews,
          onBannerMaxLinesChange = onBannerMaxLinesChange,
          onBannerRotationSecondsChange = onBannerRotationSecondsChange,
        )
      }

      // App Language Section
      CollapsibleStudioSection(
        title = strings.sectionLanguageTitle,
        subtitle = strings.sectionLanguageSub,
        initiallyExpanded = false,
        tagId = "language",
      ) {
        LanguageSelectorSectionContent(
          selectedLanguage = settings.appLanguage,
          onLanguageChange = onAppLanguageChange,
        )
      }

      // Extra Metrics, Alerts & Custom Countdown Section
      CollapsibleStudioSection(
        title = "Ek Bilgiler, Uyarı ve Geri Sayım",
        subtitle = "Nem, UV, yağış yüzdesi, hava uyarı bandı ve özel geri sayım",
        initiallyExpanded = false,
        tagId = "extras",
      ) {
        ExtraMetricsAlertsCountdownCard(
          settings = settings,
          nowMillis = nowMillis,
          onShowHourlyPrecipProbChange = onShowHourlyPrecipProbChange,
          onShowExtraMetricsRowChange = onShowExtraMetricsRowChange,
          onShowWeatherAlertsChange = onShowWeatherAlertsChange,
          onCountdownModeChange = onCountdownModeChange,
          onCustomCountdownSave = onCustomCountdownSave,
          onBannerMaxLinesChange = onBannerMaxLinesChange,
          onBannerRotationSecondsChange = onBannerRotationSecondsChange,
          wrapInCard = false,
        )
      }

      // Smart Notifications, Touch Gestures & Saved Locations Section
      CollapsibleStudioSection(
        title = "Bildirimler, Dokunma ve Lokasyonlar",
        subtitle = "Tek/çift/üç tıklama, sessiz uyarılar ve kayıtlı şehirler",
        initiallyExpanded = false,
        tagId = "notifications",
      ) {
        NotificationsAndDoubleTapSectionContent(
          settings = settings,
          onNotificationsEnabledChange = onWeatherNotificationsEnabledChange,
          onQuietHoursChange = onQuietHoursChange,
          onDoubleTapActionChange = onDoubleTapActionChange,
          savedCities = savedCities,
          onSelectCity = onSelectCity,
          onDeleteCity = onDeleteCity,
          onManageCitiesClick = onManageCitiesClick,
        )
      }

      // Units & Smart Battery Section
      CollapsibleStudioSection(
        title = "Birimler ve Akıllı Pil",
        subtitle = "°C/°F, rüzgar birimi ve düşük pil tasarrufu",
        initiallyExpanded = false,
        tagId = "units_battery",
      ) {
        UnitsAndSmartBatteryCard(
          settings = settings,
          onTempUnitChange = onTempUnitChange,
          onWindUnitChange = onWindUnitChange,
          onSmartBatterySaverChange = onSmartBatterySaverChange,
          wrapInCard = false,
        )
      }

      // Performance & Refresh Section
      CollapsibleStudioSection(
        title = "Performans ve Güncelleme",
        subtitle = "Yenileme sıklığı, FPS ve parçacık yoğunluğu",
        initiallyExpanded = false,
        tagId = "performance",
      ) {
          Text(
            text = "Hava Durumu Güncelleme Sıklığı",
            style = MaterialTheme.typography.labelLarge,
          )
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            listOf(15 to "15 dk", 30 to "30 dk", 60 to "1 sa", 180 to "3 sa", 360 to "6 sa")
              .forEach { (minutes, label) ->
                FilterChip(
                  selected = settings.updateIntervalMinutes == minutes,
                  onClick = { onUpdateIntervalChange(minutes) },
                  label = { Text(label) },
                  modifier = Modifier.testTag("update_interval_$minutes"),
                )
              }
          }

          Text(
            text = "Animasyon Hızı (FPS / Pil Tasarrufu)",
            style = MaterialTheme.typography.labelLarge,
          )
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(15, 30, 60).forEach { fps ->
              FilterChip(
                selected = settings.wallpaperTargetFps == fps,
                onClick = { onWallpaperTargetFpsChange(fps) },
                label = { Text("$fps FPS") },
                modifier = Modifier.testTag("wallpaper_fps_$fps"),
              )
            }
          }

          Text(
            text = "3D Parçacık Yoğunluğu: ${(settings.overlay3dIntensity * 100).roundToInt()}%",
            style = MaterialTheme.typography.labelLarge,
          )
          Slider(
            value = settings.overlay3dIntensity,
            onValueChange = onOverlay3dIntensityChange,
            valueRange = 0.25f..1f,
            modifier = Modifier.testTag("overlay_intensity_slider"),
          )
      }

      // Free / No-API-Key Weather Providers Section
      CollapsibleStudioSection(
        title = "Hava Durumu Sağlayıcıları",
        subtitle = "Ücretsiz, API anahtarsız veri kaynakları",
        initiallyExpanded = false,
        tagId = "providers",
      ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(
              imageVector = Icons.Rounded.CloudQueue,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
            )
            Text(
              text = "Tüm sağlayıcılar kayıt veya API anahtarı gerektirmeden anlık, saatlik ve günlük veri sunar.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          WeatherProviderType.entries.forEach { provider ->
            val selected = settings.weatherProvider == provider
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(
                  if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                  else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                )
                .clickable { onProviderChange(provider) }
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .testTag("provider_option_${provider.id}"),
            ) {
              RadioButton(
                selected = selected,
                onClick = { onProviderChange(provider) },
              )
              Spacer(modifier = Modifier.width(6.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(text = provider.displayName, style = MaterialTheme.typography.titleMedium)
                Text(
                  text = provider.descriptionTr,
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              if (selected) {
                Icon(
                  imageVector = Icons.Rounded.CheckCircle,
                  contentDescription = "Seçili",
                  tint = MaterialTheme.colorScheme.tertiary,
                  modifier = Modifier.size(20.dp),
                )
              }
            }
          }
      }

      // Free / No-API-Key IP Fallback Location Providers Section
      CollapsibleStudioSection(
        title = "Yedek Konum (Ücretsiz IP Servisleri)",
        subtitle = "Seçili: ${settings.ipLocationProvider.displayName}",
        initiallyExpanded = false,
        tagId = "ip_location_fallback",
      ) {
        IpLocationFallbackSectionContent(
          selectedProvider = settings.ipLocationProvider,
          isTesting = isTestingIpProvider,
          testResult = ipTestResult,
          onProviderChange = onIpLocationProviderChange,
          onTestProvider = onTestIpLocationProvider,
        )
      }

      // Backup & Privacy Section
      CollapsibleStudioSection(
        title = "Yedekleme ve Gizlilik",
        subtitle = "Ayarları paylaş / geri yükle ve gizlilik özeti",
        initiallyExpanded = false,
        tagId = "backup_privacy",
      ) {
        BackupAndPrivacySectionContent(
          settings = settings,
          onImportJson = onImportSettingsJson,
        )
      }

      Spacer(modifier = Modifier.height(16.dp))
    }
  }

  val activeCropBitmap = customBackdropBitmap
  if (showPhotoCropDialog && activeCropBitmap != null && !activeCropBitmap.isRecycled) {
    val activeHeadlines = if (settings.showBreakingNewsInBanner) newsHeadlines else emptyList()
    val phonePanelBottom =
      if (settings.wallpaperHudEnabled) {
        previewHudRenderer.computePanelBottomY(
          width = 1080f,
          height = 2400f,
          snapshot = previewSnapshot,
          settings = settings,
          nowMillis = previewNowMillis,
          newsHeadlines = activeHeadlines,
        ) ?: 0f
      } else {
        0f
      }
    val remainingH = (2400f - phonePanelBottom).coerceAtLeast(600f)
    val cropAspect = (1080f / remainingH).coerceIn(0.55f, 1.65f)
    PhotoCropDialog(
      bitmap = activeCropBitmap,
      initialZoom = settings.customPhotoZoom,
      initialOffsetX = settings.customPhotoOffsetX,
      initialOffsetY = settings.customPhotoOffsetY,
      viewportAspectRatio = cropAspect,
      onDismiss = { showPhotoCropDialog = false },
      onSave = { zoom, offX, offY ->
        onCustomPhotoTransformChange(zoom, offX, offY)
        showPhotoCropDialog = false
      },
    )
  }
}

@Composable
private fun StudioSwitch(
  label: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(vertical = 2.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodyLarge,
      modifier = Modifier
        .weight(1f)
        .padding(end = 12.dp),
    )
    Switch(checked = checked, onCheckedChange = onCheckedChange)
  }
}
