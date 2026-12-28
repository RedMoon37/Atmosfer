package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.CountdownMode
import com.example.data.model.HorizonStyle
import com.example.data.model.IpLocationProvider
import com.example.data.model.NewsCategory
import com.example.data.model.PopularSportsClubs
import com.example.data.model.TempUnit
import com.example.data.model.WallpaperPetType
import com.example.data.model.WeatherProviderType
import com.example.data.model.WindUnit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.widgetPrefsDataStore: DataStore<Preferences> by
  preferencesDataStore(name = "atmosfer_widget_settings")

data class WidgetSettings(
  val autoLocationEnabled: Boolean = true,
  val use24HourClock: Boolean = true,
  val overlay3dIntensity: Float = 0.85f,
  val weatherProvider: WeatherProviderType = WeatherProviderType.OPEN_METEO,
  val wallpaperHudEnabled: Boolean = true,
  val wallpaperHudVerticalPos: Float = 0.215f,
  val wallpaperHudScale: Float = 1.0f,
  val wallpaperHudOpacity: Float = 0.24f,
  val wallpaperHudWidthFraction: Float = 0.90f,
  val wallpaperHudHeightScale: Float = 1.0f,
  val showSeconds: Boolean = false,
  val showYearInDate: Boolean = false,
  val updateIntervalMinutes: Int = 15,
  val showTurkeyHolidays: Boolean = true,
  val showCurrentWeatherIcon: Boolean = true,
  val wallpaperTargetFps: Int = 30,
  val showHourlyForecast: Boolean = true,
  val showDailyForecast: Boolean = true,
  val clockColorArgb: Int = 0xFFFFFFFF.toInt(),
  val clockSizeScale: Float = 1.0f,
  val enableGyroParallax: Boolean = true,
  val horizonStyle: HorizonStyle = HorizonStyle.MOUNTAINS,
  val amoledNightMode: Boolean = false,
  val autoContrastMode: Boolean = true,
  val enableGlassDrops: Boolean = true,
  val enableNightAurora: Boolean = true,
  val showHourlyPrecipProb: Boolean = true,
  val showExtraMetricsRow: Boolean = true,
  val showWeatherAlerts: Boolean = true,
  val smartBatterySaver: Boolean = true,
  val tempUnit: TempUnit = TempUnit.CELSIUS,
  val windUnit: WindUnit = WindUnit.KMH,
  val countdownMode: CountdownMode = CountdownMode.HOLIDAYS,
  val customCountdownTitle: String = "",
  val customCountdownDateIso: String = "",
  val celestialSizeScale: Float = 1.0f,
  val gyroParallaxStrength: Float = 1.0f,
  val showOnlyFeelsLike: Boolean = false,
  val autoTempColor: Boolean = false,
  val clockFollowsFeelsLikeColor: Boolean = false,
  val clockFontStyle: ClockFontStyle = ClockFontStyle.BOLD,
  val doubleTapAction: WallpaperDoubleTapAction = WallpaperDoubleTapAction.CYCLE_IP_PROVIDER,
  val weatherNotificationsEnabled: Boolean = false,
  val quietHoursStart: Int = 23,
  val quietHoursEnd: Int = 8,
  val lastNotifiedAlertKey: String = "",
  val hasCompletedOnboarding: Boolean = false,
  val pet1Type: WallpaperPetType = WallpaperPetType.NONE,
  val pet2Type: WallpaperPetType = WallpaperPetType.NONE,
  val petSizeScale: Float = 1.0f,
  val appLanguage: AppLanguage = AppLanguage.SYSTEM,
  val showBreakingNewsInBanner: Boolean = false,
  val newsCategories: Set<NewsCategory> = setOf(NewsCategory.GENERAL),
  val favoriteSportsClubs: Set<String> = emptySet(),
  val customPhotoZoom: Float = 1.0f,
  val customPhotoOffsetX: Float = 0.0f,
  val customPhotoOffsetY: Float = 0.0f,
  val bannerMaxLines: Int = 1,
  val bannerRotationSeconds: Int = 5,
  val ipLocationProvider: IpLocationProvider = IpLocationProvider.AUTO,
)

object ClockColorPresets {
  val options: List<Pair<Int, String>> = listOf(
    0xFFFFFFFF.toInt() to "Beyaz",
    0xFFE2E8F0.toInt() to "Buz Beyazı",
    0xFFFEF3C7.toInt() to "Krem",
    0xFFFDE68A.toInt() to "Altın",
    0xFFF59E0B.toInt() to "Amber",
    0xFFFB923C.toInt() to "Turuncu",
    0xFFFCA5A5.toInt() to "Mercan",
    0xFFF472B6.toInt() to "Gül",
    0xFFEF4444.toInt() to "Kırmızı",
    0xFFE879F9.toInt() to "Fuşya",
    0xFFC4B5FD.toInt() to "Lavanta",
    0xFF8B5CF6.toInt() to "Mor",
    0xFF7DD3FC.toInt() to "Buz Mavisi",
    0xFF38BDF8.toInt() to "Gökyüzü",
    0xFF3B82F6.toInt() to "Elektrik Mavi",
    0xFF2DD4BF.toInt() to "Turkuaz",
    0xFF6EE7B7.toInt() to "Nane",
    0xFF34D399.toInt() to "Zümrüt",
    0xFFA3E635.toInt() to "Limon Yeşil",
    0xFF0F172A.toInt() to "Koyu",
  )
}

class WidgetSettingsStore(private val context: Context) {
  private object Keys {
    val AUTO_LOCATION = booleanPreferencesKey("auto_location_enabled")
    val USE_24H_CLOCK = booleanPreferencesKey("use_24h_clock")
    val OVERLAY_3D_INTENSITY = floatPreferencesKey("overlay_3d_intensity")
    val WEATHER_PROVIDER = stringPreferencesKey("weather_provider")
    val WALLPAPER_HUD_ENABLED = booleanPreferencesKey("wallpaper_hud_enabled")
    val WALLPAPER_HUD_VERTICAL_POS = floatPreferencesKey("wallpaper_hud_vertical_pos")
    val WALLPAPER_HUD_SCALE = floatPreferencesKey("wallpaper_hud_scale")
    val WALLPAPER_HUD_OPACITY = floatPreferencesKey("wallpaper_hud_opacity")
    val WALLPAPER_HUD_WIDTH_FRACTION = floatPreferencesKey("wallpaper_hud_width_fraction")
    val WALLPAPER_HUD_HEIGHT_SCALE = floatPreferencesKey("wallpaper_hud_height_scale")
    val SHOW_SECONDS = booleanPreferencesKey("show_seconds")
    val SHOW_YEAR_IN_DATE = booleanPreferencesKey("show_year_in_date")
    val UPDATE_INTERVAL_MINUTES = intPreferencesKey("update_interval_minutes")
    val SHOW_TURKEY_HOLIDAYS = booleanPreferencesKey("show_turkey_holidays")
    val SHOW_CURRENT_WEATHER_ICON = booleanPreferencesKey("show_current_weather_icon")
    val WALLPAPER_TARGET_FPS = intPreferencesKey("wallpaper_target_fps")
    val SHOW_HOURLY_FORECAST = booleanPreferencesKey("show_hourly_forecast")
    val SHOW_DAILY_FORECAST = booleanPreferencesKey("show_daily_forecast")
    val CLOCK_COLOR_ARGB = intPreferencesKey("clock_color_argb")
    val CLOCK_SIZE_SCALE = floatPreferencesKey("clock_size_scale")
    val ENABLE_GYRO_PARALLAX = booleanPreferencesKey("enable_gyro_parallax")
    val HORIZON_STYLE = stringPreferencesKey("horizon_style")
    val AMOLED_NIGHT_MODE = booleanPreferencesKey("amoled_night_mode")
    val AUTO_CONTRAST_MODE = booleanPreferencesKey("auto_contrast_mode")
    val ENABLE_GLASS_DROPS = booleanPreferencesKey("enable_glass_drops")
    val ENABLE_NIGHT_AURORA = booleanPreferencesKey("enable_night_aurora")
    val SHOW_HOURLY_PRECIP_PROB = booleanPreferencesKey("show_hourly_precip_prob")
    val SHOW_EXTRA_METRICS_ROW = booleanPreferencesKey("show_extra_metrics_row")
    val SHOW_WEATHER_ALERTS = booleanPreferencesKey("show_weather_alerts")
    val SMART_BATTERY_SAVER = booleanPreferencesKey("smart_battery_saver")
    val TEMP_UNIT = stringPreferencesKey("temp_unit")
    val WIND_UNIT = stringPreferencesKey("wind_unit")
    val COUNTDOWN_MODE = stringPreferencesKey("countdown_mode")
    val CUSTOM_COUNTDOWN_TITLE = stringPreferencesKey("custom_countdown_title")
    val CUSTOM_COUNTDOWN_DATE_ISO = stringPreferencesKey("custom_countdown_date_iso")
    val CELESTIAL_SIZE_SCALE = floatPreferencesKey("celestial_size_scale")
    val GYRO_PARALLAX_STRENGTH = floatPreferencesKey("gyro_parallax_strength")
    val SHOW_ONLY_FEELS_LIKE = booleanPreferencesKey("show_only_feels_like")
    val AUTO_TEMP_COLOR = booleanPreferencesKey("auto_temp_color")
    val CLOCK_FOLLOWS_FEELS_LIKE_COLOR = booleanPreferencesKey("clock_follows_feels_like_color")
    val CLOCK_FONT_STYLE = stringPreferencesKey("clock_font_style")
    val DOUBLE_TAP_ACTION = stringPreferencesKey("double_tap_action")
    val WEATHER_NOTIFICATIONS_ENABLED = booleanPreferencesKey("weather_notifications_enabled")
    val QUIET_HOURS_START = intPreferencesKey("quiet_hours_start")
    val QUIET_HOURS_END = intPreferencesKey("quiet_hours_end")
    val LAST_NOTIFIED_ALERT_KEY = stringPreferencesKey("last_notified_alert_key")
    val HAS_COMPLETED_ONBOARDING = booleanPreferencesKey("has_completed_onboarding")
    val PET_1_TYPE = stringPreferencesKey("pet_1_type")
    val PET_2_TYPE = stringPreferencesKey("pet_2_type")
    val PET_SIZE_SCALE = floatPreferencesKey("pet_size_scale")
    val APP_LANGUAGE = stringPreferencesKey("app_language")
    val SHOW_BREAKING_NEWS = booleanPreferencesKey("show_breaking_news_in_banner")
    val NEWS_CATEGORIES = stringPreferencesKey("news_categories")
    val FAVORITE_SPORTS_CLUBS = stringPreferencesKey("favorite_sports_clubs")
    val CUSTOM_PHOTO_ZOOM = floatPreferencesKey("custom_photo_zoom")
    val CUSTOM_PHOTO_OFFSET_X = floatPreferencesKey("custom_photo_offset_x")
    val CUSTOM_PHOTO_OFFSET_Y = floatPreferencesKey("custom_photo_offset_y")
    val BANNER_MAX_LINES = intPreferencesKey("banner_max_lines")
    val BANNER_ROTATION_SECONDS = intPreferencesKey("banner_rotation_seconds")
    val IP_LOCATION_PROVIDER = stringPreferencesKey("ip_location_provider")
  }

  val settingsFlow: Flow<WidgetSettings> =
    context.widgetPrefsDataStore.data.map { prefs ->
      WidgetSettings(
        autoLocationEnabled = prefs[Keys.AUTO_LOCATION] ?: true,
        use24HourClock = prefs[Keys.USE_24H_CLOCK] ?: true,
        overlay3dIntensity = (prefs[Keys.OVERLAY_3D_INTENSITY] ?: 0.85f).coerceIn(0.2f, 1f),
        weatherProvider = WeatherProviderType.fromId(prefs[Keys.WEATHER_PROVIDER]),
        wallpaperHudEnabled = prefs[Keys.WALLPAPER_HUD_ENABLED] ?: true,
        wallpaperHudVerticalPos = (prefs[Keys.WALLPAPER_HUD_VERTICAL_POS] ?: 0.215f).coerceIn(0.0f, 0.58f),
        wallpaperHudScale = (prefs[Keys.WALLPAPER_HUD_SCALE] ?: 1.0f).coerceIn(0.75f, 1.25f),
        wallpaperHudOpacity = (prefs[Keys.WALLPAPER_HUD_OPACITY] ?: 0.24f).coerceIn(0f, 0.85f),
        wallpaperHudWidthFraction = (prefs[Keys.WALLPAPER_HUD_WIDTH_FRACTION] ?: 0.90f).coerceIn(0.65f, 0.98f),
        wallpaperHudHeightScale = (prefs[Keys.WALLPAPER_HUD_HEIGHT_SCALE] ?: 1.0f).coerceIn(0.75f, 1.45f),
        showSeconds = prefs[Keys.SHOW_SECONDS] ?: false,
        showYearInDate = prefs[Keys.SHOW_YEAR_IN_DATE] ?: false,
        updateIntervalMinutes = (prefs[Keys.UPDATE_INTERVAL_MINUTES] ?: 15).coerceIn(15, 360),
        showTurkeyHolidays = prefs[Keys.SHOW_TURKEY_HOLIDAYS] ?: true,
        showCurrentWeatherIcon = prefs[Keys.SHOW_CURRENT_WEATHER_ICON] ?: true,
        wallpaperTargetFps = when (prefs[Keys.WALLPAPER_TARGET_FPS] ?: 30) {
          15 -> 15
          60 -> 60
          else -> 30
        },
        showHourlyForecast = prefs[Keys.SHOW_HOURLY_FORECAST] ?: true,
        showDailyForecast = prefs[Keys.SHOW_DAILY_FORECAST] ?: true,
        clockColorArgb = prefs[Keys.CLOCK_COLOR_ARGB] ?: 0xFFFFFFFF.toInt(),
        clockSizeScale = (prefs[Keys.CLOCK_SIZE_SCALE] ?: 1.0f).coerceIn(0.70f, 1.55f),
        enableGyroParallax = prefs[Keys.ENABLE_GYRO_PARALLAX] ?: true,
        horizonStyle = HorizonStyle.fromId(prefs[Keys.HORIZON_STYLE]),
        amoledNightMode = prefs[Keys.AMOLED_NIGHT_MODE] ?: false,
        autoContrastMode = prefs[Keys.AUTO_CONTRAST_MODE] ?: true,
        enableGlassDrops = prefs[Keys.ENABLE_GLASS_DROPS] ?: true,
        enableNightAurora = prefs[Keys.ENABLE_NIGHT_AURORA] ?: true,
        showHourlyPrecipProb = prefs[Keys.SHOW_HOURLY_PRECIP_PROB] ?: true,
        showExtraMetricsRow = prefs[Keys.SHOW_EXTRA_METRICS_ROW] ?: true,
        showWeatherAlerts = prefs[Keys.SHOW_WEATHER_ALERTS] ?: true,
        smartBatterySaver = prefs[Keys.SMART_BATTERY_SAVER] ?: true,
        tempUnit = TempUnit.fromId(prefs[Keys.TEMP_UNIT]),
        windUnit = WindUnit.fromId(prefs[Keys.WIND_UNIT]),
        countdownMode = CountdownMode.fromId(prefs[Keys.COUNTDOWN_MODE]),
        customCountdownTitle = prefs[Keys.CUSTOM_COUNTDOWN_TITLE] ?: "",
        customCountdownDateIso = prefs[Keys.CUSTOM_COUNTDOWN_DATE_ISO] ?: "",
        celestialSizeScale = (prefs[Keys.CELESTIAL_SIZE_SCALE] ?: 1.0f).coerceIn(0.60f, 1.60f),
        gyroParallaxStrength = (prefs[Keys.GYRO_PARALLAX_STRENGTH] ?: 1.0f).coerceIn(0.20f, 2.00f),
        showOnlyFeelsLike = prefs[Keys.SHOW_ONLY_FEELS_LIKE] ?: false,
        autoTempColor = prefs[Keys.AUTO_TEMP_COLOR] ?: false,
        clockFollowsFeelsLikeColor = prefs[Keys.CLOCK_FOLLOWS_FEELS_LIKE_COLOR] ?: false,
        clockFontStyle = ClockFontStyle.fromId(prefs[Keys.CLOCK_FONT_STYLE]),
        doubleTapAction = WallpaperDoubleTapAction.fromId(prefs[Keys.DOUBLE_TAP_ACTION]),
        weatherNotificationsEnabled = prefs[Keys.WEATHER_NOTIFICATIONS_ENABLED] ?: false,
        quietHoursStart = (prefs[Keys.QUIET_HOURS_START] ?: 23).coerceIn(0, 23),
        quietHoursEnd = (prefs[Keys.QUIET_HOURS_END] ?: 8).coerceIn(0, 23),
        lastNotifiedAlertKey = prefs[Keys.LAST_NOTIFIED_ALERT_KEY] ?: "",
        hasCompletedOnboarding = prefs[Keys.HAS_COMPLETED_ONBOARDING] ?: false,
        pet1Type = WallpaperPetType.fromId(prefs[Keys.PET_1_TYPE]),
        pet2Type = WallpaperPetType.fromId(prefs[Keys.PET_2_TYPE]),
        petSizeScale = (prefs[Keys.PET_SIZE_SCALE] ?: 1.0f).coerceIn(0.55f, 1.85f),
        appLanguage = AppLanguage.fromId(prefs[Keys.APP_LANGUAGE]),
        showBreakingNewsInBanner = prefs[Keys.SHOW_BREAKING_NEWS] ?: false,
        newsCategories = NewsCategory.decodeSet(prefs[Keys.NEWS_CATEGORIES]),
        favoriteSportsClubs = PopularSportsClubs.decodeSet(prefs[Keys.FAVORITE_SPORTS_CLUBS]),
        customPhotoZoom = (prefs[Keys.CUSTOM_PHOTO_ZOOM] ?: 1.0f).coerceIn(1.0f, 3.5f),
        customPhotoOffsetX = (prefs[Keys.CUSTOM_PHOTO_OFFSET_X] ?: 0.0f).coerceIn(-1.0f, 1.0f),
        customPhotoOffsetY = (prefs[Keys.CUSTOM_PHOTO_OFFSET_Y] ?: 0.0f).coerceIn(-1.0f, 1.0f),
        bannerMaxLines = (prefs[Keys.BANNER_MAX_LINES] ?: 1).coerceIn(1, 3),
        bannerRotationSeconds = (prefs[Keys.BANNER_ROTATION_SECONDS] ?: 5).coerceIn(3, 15),
        ipLocationProvider = IpLocationProvider.fromId(prefs[Keys.IP_LOCATION_PROVIDER]),
      )
    }

  suspend fun getSettingsOnce(): WidgetSettings = settingsFlow.first()

  suspend fun setAutoLocationEnabled(enabled: Boolean) {
    context.widgetPrefsDataStore.edit { it[Keys.AUTO_LOCATION] = enabled }
  }

  suspend fun setUse24HourClock(use24h: Boolean) {
    context.widgetPrefsDataStore.edit { it[Keys.USE_24H_CLOCK] = use24h }
  }

  suspend fun setOverlay3dIntensity(intensity: Float) {
    context.widgetPrefsDataStore.edit { it[Keys.OVERLAY_3D_INTENSITY] = intensity.coerceIn(0.2f, 1f) }
  }

  suspend fun setWeatherProvider(provider: WeatherProviderType) {
    context.widgetPrefsDataStore.edit { it[Keys.WEATHER_PROVIDER] = provider.id }
  }

  suspend fun setWallpaperHudEnabled(enabled: Boolean) {
    context.widgetPrefsDataStore.edit { it[Keys.WALLPAPER_HUD_ENABLED] = enabled }
  }

  suspend fun setWallpaperHudVerticalPos(pos: Float) {
    context.widgetPrefsDataStore.edit { it[Keys.WALLPAPER_HUD_VERTICAL_POS] = pos.coerceIn(0.0f, 0.58f) }
  }

  suspend fun setWallpaperHudScale(scale: Float) {
    context.widgetPrefsDataStore.edit { it[Keys.WALLPAPER_HUD_SCALE] = scale.coerceIn(0.75f, 1.25f) }
  }

  suspend fun setWallpaperHudOpacity(opacity: Float) {
    context.widgetPrefsDataStore.edit { it[Keys.WALLPAPER_HUD_OPACITY] = opacity.coerceIn(0f, 0.85f) }
  }

  suspend fun setWallpaperHudWidthFraction(fraction: Float) {
    context.widgetPrefsDataStore.edit { it[Keys.WALLPAPER_HUD_WIDTH_FRACTION] = fraction.coerceIn(0.65f, 0.98f) }
  }

  suspend fun setWallpaperHudHeightScale(scale: Float) {
    context.widgetPrefsDataStore.edit { it[Keys.WALLPAPER_HUD_HEIGHT_SCALE] = scale.coerceIn(0.75f, 1.45f) }
  }

  suspend fun setShowSeconds(show: Boolean) {
    context.widgetPrefsDataStore.edit { it[Keys.SHOW_SECONDS] = show }
  }

  suspend fun setShowYearInDate(show: Boolean) {
    context.widgetPrefsDataStore.edit { it[Keys.SHOW_YEAR_IN_DATE] = show }
  }

  suspend fun setUpdateIntervalMinutes(minutes: Int) {
    context.widgetPrefsDataStore.edit { it[Keys.UPDATE_INTERVAL_MINUTES] = minutes.coerceIn(15, 360) }
  }

  suspend fun setShowTurkeyHolidays(show: Boolean) {
    context.widgetPrefsDataStore.edit { it[Keys.SHOW_TURKEY_HOLIDAYS] = show }
  }

  suspend fun setShowCurrentWeatherIcon(show: Boolean) {
    context.widgetPrefsDataStore.edit { it[Keys.SHOW_CURRENT_WEATHER_ICON] = show }
  }

  suspend fun setWallpaperTargetFps(fps: Int) {
    val safe = when (fps) {
      15 -> 15
      60 -> 60
      else -> 30
    }
    context.widgetPrefsDataStore.edit { it[Keys.WALLPAPER_TARGET_FPS] = safe }
  }

  suspend fun setShowHourlyForecast(show: Boolean) {
    context.widgetPrefsDataStore.edit { it[Keys.SHOW_HOURLY_FORECAST] = show }
  }

  suspend fun setShowDailyForecast(show: Boolean) {
    context.widgetPrefsDataStore.edit { it[Keys.SHOW_DAILY_FORECAST] = show }
  }

  suspend fun setClockColorArgb(argb: Int) {
    context.widgetPrefsDataStore.edit { it[Keys.CLOCK_COLOR_ARGB] = argb }
  }

  suspend fun setClockSizeScale(scale: Float) {
    context.widgetPrefsDataStore.edit { it[Keys.CLOCK_SIZE_SCALE] = scale.coerceIn(0.70f, 1.55f) }
  }

  suspend fun setEnableGyroParallax(enabled: Boolean) {
    context.widgetPrefsDataStore.edit { it[Keys.ENABLE_GYRO_PARALLAX] = enabled }
  }

  suspend fun setHorizonStyle(style: HorizonStyle) {
    context.widgetPrefsDataStore.edit { it[Keys.HORIZON_STYLE] = style.id }
  }

  suspend fun setAmoledNightMode(enabled: Boolean) {
    context.widgetPrefsDataStore.edit { it[Keys.AMOLED_NIGHT_MODE] = enabled }
  }

  suspend fun setAutoContrastMode(enabled: Boolean) {
    context.widgetPrefsDataStore.edit { it[Keys.AUTO_CONTRAST_MODE] = enabled }
  }

  suspend fun setEnableGlassDrops(enabled: Boolean) {
    context.widgetPrefsDataStore.edit { it[Keys.ENABLE_GLASS_DROPS] = enabled }
  }

  suspend fun setEnableNightAurora(enabled: Boolean) {
    context.widgetPrefsDataStore.edit { it[Keys.ENABLE_NIGHT_AURORA] = enabled }
  }

  suspend fun setShowHourlyPrecipProb(show: Boolean) {
    context.widgetPrefsDataStore.edit { it[Keys.SHOW_HOURLY_PRECIP_PROB] = show }
  }

  suspend fun setShowExtraMetricsRow(show: Boolean) {
    context.widgetPrefsDataStore.edit { it[Keys.SHOW_EXTRA_METRICS_ROW] = show }
  }

  suspend fun setShowWeatherAlerts(show: Boolean) {
    context.widgetPrefsDataStore.edit { it[Keys.SHOW_WEATHER_ALERTS] = show }
  }

  suspend fun setSmartBatterySaver(enabled: Boolean) {
    context.widgetPrefsDataStore.edit { it[Keys.SMART_BATTERY_SAVER] = enabled }
  }

  suspend fun setTempUnit(unit: TempUnit) {
    context.widgetPrefsDataStore.edit { it[Keys.TEMP_UNIT] = unit.id }
  }

  suspend fun setWindUnit(unit: WindUnit) {
    context.widgetPrefsDataStore.edit { it[Keys.WIND_UNIT] = unit.id }
  }

  suspend fun setCountdownMode(mode: CountdownMode) {
    context.widgetPrefsDataStore.edit { it[Keys.COUNTDOWN_MODE] = mode.id }
  }

  suspend fun setCustomCountdown(title: String, dateIso: String) {
    context.widgetPrefsDataStore.edit {
      it[Keys.CUSTOM_COUNTDOWN_TITLE] = title.trim().take(40)
      it[Keys.CUSTOM_COUNTDOWN_DATE_ISO] = dateIso.trim().take(10)
    }
  }

  suspend fun setCelestialSizeScale(scale: Float) {
    context.widgetPrefsDataStore.edit {
      it[Keys.CELESTIAL_SIZE_SCALE] = scale.coerceIn(0.60f, 1.60f)
    }
  }

  suspend fun setGyroParallaxStrength(strength: Float) {
    context.widgetPrefsDataStore.edit {
      it[Keys.GYRO_PARALLAX_STRENGTH] = strength.coerceIn(0.20f, 2.00f)
    }
  }

  suspend fun setShowOnlyFeelsLike(show: Boolean) {
    context.widgetPrefsDataStore.edit { it[Keys.SHOW_ONLY_FEELS_LIKE] = show }
  }

  suspend fun setAutoTempColor(enabled: Boolean) {
    context.widgetPrefsDataStore.edit { it[Keys.AUTO_TEMP_COLOR] = enabled }
  }

  suspend fun setClockFollowsFeelsLikeColor(enabled: Boolean) {
    context.widgetPrefsDataStore.edit { it[Keys.CLOCK_FOLLOWS_FEELS_LIKE_COLOR] = enabled }
  }

  suspend fun setClockFontStyle(style: ClockFontStyle) {
    context.widgetPrefsDataStore.edit { it[Keys.CLOCK_FONT_STYLE] = style.id }
  }

  suspend fun setDoubleTapAction(action: WallpaperDoubleTapAction) {
    context.widgetPrefsDataStore.edit { it[Keys.DOUBLE_TAP_ACTION] = action.id }
  }

  suspend fun setWeatherNotificationsEnabled(enabled: Boolean) {
    context.widgetPrefsDataStore.edit { it[Keys.WEATHER_NOTIFICATIONS_ENABLED] = enabled }
  }

  suspend fun setQuietHours(startHour: Int, endHour: Int) {
    context.widgetPrefsDataStore.edit {
      it[Keys.QUIET_HOURS_START] = startHour.coerceIn(0, 23)
      it[Keys.QUIET_HOURS_END] = endHour.coerceIn(0, 23)
    }
  }

  suspend fun setLastNotifiedAlertKey(key: String) {
    context.widgetPrefsDataStore.edit { it[Keys.LAST_NOTIFIED_ALERT_KEY] = key.take(120) }
  }

  suspend fun setOnboardingCompleted(completed: Boolean) {
    context.widgetPrefsDataStore.edit { it[Keys.HAS_COMPLETED_ONBOARDING] = completed }
  }

  suspend fun setPet1Type(type: WallpaperPetType) {
    context.widgetPrefsDataStore.edit { it[Keys.PET_1_TYPE] = type.id }
  }

  suspend fun setPet2Type(type: WallpaperPetType) {
    context.widgetPrefsDataStore.edit { it[Keys.PET_2_TYPE] = type.id }
  }

  suspend fun setPetSizeScale(scale: Float) {
    context.widgetPrefsDataStore.edit { it[Keys.PET_SIZE_SCALE] = scale.coerceIn(0.55f, 1.85f) }
  }

  suspend fun setAppLanguage(language: AppLanguage) {
    context.widgetPrefsDataStore.edit { it[Keys.APP_LANGUAGE] = language.id }
  }

  suspend fun setShowBreakingNewsInBanner(show: Boolean) {
    context.widgetPrefsDataStore.edit { it[Keys.SHOW_BREAKING_NEWS] = show }
  }

  suspend fun setNewsCategories(categories: Set<NewsCategory>) {
    context.widgetPrefsDataStore.edit { it[Keys.NEWS_CATEGORIES] = NewsCategory.encodeSet(categories) }
  }

  suspend fun setFavoriteSportsClubs(clubs: Set<String>) {
    context.widgetPrefsDataStore.edit { it[Keys.FAVORITE_SPORTS_CLUBS] = PopularSportsClubs.encodeSet(clubs) }
  }

  suspend fun setCustomPhotoTransform(zoom: Float, offsetX: Float, offsetY: Float) {
    context.widgetPrefsDataStore.edit {
      it[Keys.CUSTOM_PHOTO_ZOOM] = zoom.coerceIn(1.0f, 3.5f)
      it[Keys.CUSTOM_PHOTO_OFFSET_X] = offsetX.coerceIn(-1.0f, 1.0f)
      it[Keys.CUSTOM_PHOTO_OFFSET_Y] = offsetY.coerceIn(-1.0f, 1.0f)
    }
  }

  suspend fun setBannerMaxLines(maxLines: Int) {
    context.widgetPrefsDataStore.edit { it[Keys.BANNER_MAX_LINES] = maxLines.coerceIn(1, 3) }
  }

  suspend fun setBannerRotationSeconds(seconds: Int) {
    context.widgetPrefsDataStore.edit { it[Keys.BANNER_ROTATION_SECONDS] = seconds.coerceIn(3, 15) }
  }

  suspend fun setIpLocationProvider(provider: IpLocationProvider) {
    context.widgetPrefsDataStore.edit { it[Keys.IP_LOCATION_PROVIDER] = provider.id }
  }

  suspend fun applySettings(s: WidgetSettings) {
    context.widgetPrefsDataStore.edit {
      it[Keys.AUTO_LOCATION] = s.autoLocationEnabled
      it[Keys.USE_24H_CLOCK] = s.use24HourClock
      it[Keys.OVERLAY_3D_INTENSITY] = s.overlay3dIntensity.coerceIn(0.2f, 1f)
      it[Keys.WEATHER_PROVIDER] = s.weatherProvider.id
      it[Keys.WALLPAPER_HUD_ENABLED] = s.wallpaperHudEnabled
      it[Keys.WALLPAPER_HUD_VERTICAL_POS] = s.wallpaperHudVerticalPos.coerceIn(0.0f, 0.58f)
      it[Keys.WALLPAPER_HUD_SCALE] = s.wallpaperHudScale.coerceIn(0.75f, 1.25f)
      it[Keys.WALLPAPER_HUD_OPACITY] = s.wallpaperHudOpacity.coerceIn(0f, 0.85f)
      it[Keys.WALLPAPER_HUD_WIDTH_FRACTION] = s.wallpaperHudWidthFraction.coerceIn(0.65f, 0.98f)
      it[Keys.WALLPAPER_HUD_HEIGHT_SCALE] = s.wallpaperHudHeightScale.coerceIn(0.75f, 1.45f)
      it[Keys.SHOW_SECONDS] = s.showSeconds
      it[Keys.SHOW_YEAR_IN_DATE] = s.showYearInDate
      it[Keys.UPDATE_INTERVAL_MINUTES] = s.updateIntervalMinutes.coerceIn(15, 360)
      it[Keys.SHOW_TURKEY_HOLIDAYS] = s.showTurkeyHolidays
      it[Keys.SHOW_CURRENT_WEATHER_ICON] = s.showCurrentWeatherIcon
      it[Keys.WALLPAPER_TARGET_FPS] = when (s.wallpaperTargetFps) { 15 -> 15; 60 -> 60; else -> 30 }
      it[Keys.SHOW_HOURLY_FORECAST] = s.showHourlyForecast
      it[Keys.SHOW_DAILY_FORECAST] = s.showDailyForecast
      it[Keys.CLOCK_COLOR_ARGB] = s.clockColorArgb
      it[Keys.CLOCK_SIZE_SCALE] = s.clockSizeScale.coerceIn(0.70f, 1.55f)
      it[Keys.CLOCK_FONT_STYLE] = s.clockFontStyle.id
      it[Keys.ENABLE_GYRO_PARALLAX] = s.enableGyroParallax
      it[Keys.GYRO_PARALLAX_STRENGTH] = s.gyroParallaxStrength.coerceIn(0.20f, 2.00f)
      it[Keys.HORIZON_STYLE] = s.horizonStyle.id
      it[Keys.AMOLED_NIGHT_MODE] = s.amoledNightMode
      it[Keys.AUTO_CONTRAST_MODE] = s.autoContrastMode
      it[Keys.ENABLE_GLASS_DROPS] = s.enableGlassDrops
      it[Keys.ENABLE_NIGHT_AURORA] = s.enableNightAurora
      it[Keys.SHOW_HOURLY_PRECIP_PROB] = s.showHourlyPrecipProb
      it[Keys.SHOW_EXTRA_METRICS_ROW] = s.showExtraMetricsRow
      it[Keys.SHOW_WEATHER_ALERTS] = s.showWeatherAlerts
      it[Keys.SMART_BATTERY_SAVER] = s.smartBatterySaver
      it[Keys.TEMP_UNIT] = s.tempUnit.id
      it[Keys.WIND_UNIT] = s.windUnit.id
      it[Keys.COUNTDOWN_MODE] = s.countdownMode.id
      it[Keys.CUSTOM_COUNTDOWN_TITLE] = s.customCountdownTitle.trim().take(40)
      it[Keys.CUSTOM_COUNTDOWN_DATE_ISO] = s.customCountdownDateIso.trim().take(10)
      it[Keys.CELESTIAL_SIZE_SCALE] = s.celestialSizeScale.coerceIn(0.60f, 1.60f)
      it[Keys.SHOW_ONLY_FEELS_LIKE] = s.showOnlyFeelsLike
      it[Keys.AUTO_TEMP_COLOR] = s.autoTempColor
      it[Keys.CLOCK_FOLLOWS_FEELS_LIKE_COLOR] = s.clockFollowsFeelsLikeColor
      it[Keys.DOUBLE_TAP_ACTION] = s.doubleTapAction.id
      it[Keys.WEATHER_NOTIFICATIONS_ENABLED] = s.weatherNotificationsEnabled
      it[Keys.QUIET_HOURS_START] = s.quietHoursStart.coerceIn(0, 23)
      it[Keys.QUIET_HOURS_END] = s.quietHoursEnd.coerceIn(0, 23)
      it[Keys.HAS_COMPLETED_ONBOARDING] = s.hasCompletedOnboarding
      it[Keys.PET_1_TYPE] = s.pet1Type.id
      it[Keys.PET_2_TYPE] = s.pet2Type.id
      it[Keys.PET_SIZE_SCALE] = s.petSizeScale.coerceIn(0.55f, 1.85f)
      it[Keys.APP_LANGUAGE] = s.appLanguage.id
      it[Keys.SHOW_BREAKING_NEWS] = s.showBreakingNewsInBanner
      it[Keys.NEWS_CATEGORIES] = NewsCategory.encodeSet(s.newsCategories)
      it[Keys.FAVORITE_SPORTS_CLUBS] = PopularSportsClubs.encodeSet(s.favoriteSportsClubs)
      it[Keys.CUSTOM_PHOTO_ZOOM] = s.customPhotoZoom.coerceIn(1.0f, 3.5f)
      it[Keys.CUSTOM_PHOTO_OFFSET_X] = s.customPhotoOffsetX.coerceIn(-1.0f, 1.0f)
      it[Keys.CUSTOM_PHOTO_OFFSET_Y] = s.customPhotoOffsetY.coerceIn(-1.0f, 1.0f)
      it[Keys.BANNER_MAX_LINES] = s.bannerMaxLines.coerceIn(1, 3)
      it[Keys.BANNER_ROTATION_SECONDS] = s.bannerRotationSeconds.coerceIn(3, 15)
      it[Keys.IP_LOCATION_PROVIDER] = s.ipLocationProvider.id
    }
  }

  suspend fun resetToDefaults(keepOnboarding: Boolean = true) {
    val cur = getSettingsOnce()
    applySettings(
      WidgetSettings(
        autoLocationEnabled = cur.autoLocationEnabled,
        hasCompletedOnboarding = keepOnboarding,
      ),
    )
  }
}
