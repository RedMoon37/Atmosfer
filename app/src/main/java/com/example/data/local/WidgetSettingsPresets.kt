package com.example.data.local

import com.example.data.model.CountdownMode
import com.example.data.model.HorizonStyle
import com.example.data.model.IpLocationProvider
import com.example.data.model.NewsCategory
import com.example.data.model.PopularSportsClubs
import com.example.data.model.TempUnit
import com.example.data.model.WallpaperPetType
import com.example.data.model.WeatherProviderType
import com.example.data.model.WindUnit
import org.json.JSONObject

enum class ClockFontStyle(val id: String, val labelTr: String) {
  BOLD("bold", "Kalın"),
  MODERN_LIGHT("light", "İnce Modern"),
  SERIF("serif", "Klasik"),
  MONO("mono", "Dijital");

  companion object {
    fun fromId(id: String?): ClockFontStyle =
      entries.firstOrNull { it.id == id } ?: BOLD
  }
}

enum class WallpaperDoubleTapAction(val id: String, val labelTr: String) {
  NONE("none", "Kapalı"),
  CYCLE_IP_PROVIDER("cycle_ip_provider", "Yedek IP Değiştir"),
  REFRESH("refresh", "Hava Yenile"),
  NEXT_CITY("next_city", "Sonraki Şehir"),
  OPEN_APP("open_app", "Uygulamayı Aç");

  companion object {
    fun fromId(id: String?): WallpaperDoubleTapAction =
      entries.firstOrNull { it.id == id } ?: CYCLE_IP_PROVIDER
  }
}

enum class LookPreset(
  val id: String,
  val labelTr: String,
  val descriptionTr: String,
) {
  MINIMALIST("minimalist", "Minimalist", "Temiz saat, anlık derece ve sade görünüm"),
  AMOLED_NIGHT("amoled", "AMOLED Gece", "Saf siyah gökyüzü, düşük ışık ve pil dostu"),
  DETAILED("detailed", "Detaylı Tahmin", "Saatlik, 7 günlük, nem, UV ve yağış oranı"),
  PANORAMIC("panoramic", "Panoramik", "Geniş ufuk manzarası ve güçlü 3D eğim");

  fun applyTo(base: WidgetSettings): WidgetSettings =
    when (this) {
      MINIMALIST -> base.copy(
        wallpaperHudEnabled = true,
        wallpaperHudOpacity = 0.0f,
        wallpaperHudVerticalPos = 0.14f,
        wallpaperHudScale = 1.0f,
        wallpaperHudHeightScale = 0.90f,
        showSeconds = false,
        showYearInDate = false,
        showHourlyForecast = false,
        showDailyForecast = false,
        showExtraMetricsRow = false,
        showHourlyPrecipProb = false,
        showWeatherAlerts = true,
        showTurkeyHolidays = false,
        clockFontStyle = ClockFontStyle.MODERN_LIGHT,
        clockSizeScale = 1.15f,
        horizonStyle = HorizonStyle.MOUNTAINS,
        amoledNightMode = false,
        celestialSizeScale = 1.05f,
        gyroParallaxStrength = 1.0f,
      )

      AMOLED_NIGHT -> base.copy(
        wallpaperHudEnabled = true,
        wallpaperHudOpacity = 0.0f,
        wallpaperHudVerticalPos = 0.18f,
        wallpaperHudScale = 0.95f,
        wallpaperHudHeightScale = 0.95f,
        showSeconds = false,
        showHourlyForecast = true,
        showDailyForecast = false,
        showExtraMetricsRow = false,
        showHourlyPrecipProb = true,
        showWeatherAlerts = true,
        amoledNightMode = true,
        enableNightAurora = true,
        smartBatterySaver = true,
        wallpaperTargetFps = 15,
        clockFontStyle = ClockFontStyle.MONO,
        clockColorArgb = 0xFFE2E8F0.toInt(),
        horizonStyle = HorizonStyle.CITY,
      )

      DETAILED -> base.copy(
        wallpaperHudEnabled = true,
        wallpaperHudOpacity = 0.28f,
        wallpaperHudVerticalPos = 0.11f,
        wallpaperHudScale = 0.98f,
        wallpaperHudWidthFraction = 0.94f,
        wallpaperHudHeightScale = 1.0f,
        showSeconds = true,
        showYearInDate = true,
        showCurrentWeatherIcon = true,
        showHourlyForecast = true,
        showDailyForecast = true,
        showHourlyPrecipProb = true,
        showExtraMetricsRow = true,
        showWeatherAlerts = true,
        showTurkeyHolidays = true,
        autoTempColor = true,
        clockFontStyle = ClockFontStyle.BOLD,
        horizonStyle = HorizonStyle.ISTANBUL,
      )

      PANORAMIC -> base.copy(
        wallpaperHudEnabled = true,
        wallpaperHudOpacity = 0.08f,
        wallpaperHudVerticalPos = 0.08f,
        wallpaperHudScale = 0.88f,
        wallpaperHudHeightScale = 0.86f,
        showHourlyForecast = true,
        showDailyForecast = false,
        showExtraMetricsRow = false,
        enableGyroParallax = true,
        gyroParallaxStrength = 1.65f,
        celestialSizeScale = 1.35f,
        enableGlassDrops = true,
        enableNightAurora = true,
        horizonStyle = HorizonStyle.LAKE,
        clockFontStyle = ClockFontStyle.SERIF,
        wallpaperTargetFps = 60,
      )
    }
}

object AqiUtils {
  fun labelTr(aqi: Int): String =
    when {
      aqi <= 20 -> "Çok İyi"
      aqi <= 40 -> "İyi"
      aqi <= 60 -> "Orta"
      aqi <= 80 -> "Hassas"
      aqi <= 100 -> "Kötü"
      else -> "Çok Kötü"
    }

  fun colorArgb(aqi: Int): Int =
    when {
      aqi <= 20 -> android.graphics.Color.rgb(52, 211, 153)
      aqi <= 40 -> android.graphics.Color.rgb(110, 231, 183)
      aqi <= 60 -> android.graphics.Color.rgb(253, 224, 71)
      aqi <= 80 -> android.graphics.Color.rgb(251, 146, 60)
      aqi <= 100 -> android.graphics.Color.rgb(248, 113, 113)
      else -> android.graphics.Color.rgb(192, 132, 252)
    }
}

object WidgetSettingsBackup {
  private const val SCHEMA_VERSION = 1

  fun exportToJson(s: WidgetSettings): String {
    val obj = JSONObject()
    obj.put("version", SCHEMA_VERSION)
    obj.put("use24HourClock", s.use24HourClock)
    obj.put("overlay3dIntensity", s.overlay3dIntensity.toDouble())
    obj.put("weatherProvider", s.weatherProvider.id)
    obj.put("wallpaperHudEnabled", s.wallpaperHudEnabled)
    obj.put("wallpaperHudVerticalPos", s.wallpaperHudVerticalPos.toDouble())
    obj.put("wallpaperHudScale", s.wallpaperHudScale.toDouble())
    obj.put("wallpaperHudOpacity", s.wallpaperHudOpacity.toDouble())
    obj.put("wallpaperHudWidthFraction", s.wallpaperHudWidthFraction.toDouble())
    obj.put("wallpaperHudHeightScale", s.wallpaperHudHeightScale.toDouble())
    obj.put("showSeconds", s.showSeconds)
    obj.put("showYearInDate", s.showYearInDate)
    obj.put("updateIntervalMinutes", s.updateIntervalMinutes)
    obj.put("showTurkeyHolidays", s.showTurkeyHolidays)
    obj.put("showCurrentWeatherIcon", s.showCurrentWeatherIcon)
    obj.put("wallpaperTargetFps", s.wallpaperTargetFps)
    obj.put("showHourlyForecast", s.showHourlyForecast)
    obj.put("showDailyForecast", s.showDailyForecast)
    obj.put("clockColorArgb", s.clockColorArgb)
    obj.put("clockSizeScale", s.clockSizeScale.toDouble())
    obj.put("clockFontStyle", s.clockFontStyle.id)
    obj.put("enableGyroParallax", s.enableGyroParallax)
    obj.put("gyroParallaxStrength", s.gyroParallaxStrength.toDouble())
    obj.put("horizonStyle", s.horizonStyle.id)
    obj.put("amoledNightMode", s.amoledNightMode)
    obj.put("autoContrastMode", s.autoContrastMode)
    obj.put("enableGlassDrops", s.enableGlassDrops)
    obj.put("enableNightAurora", s.enableNightAurora)
    obj.put("showHourlyPrecipProb", s.showHourlyPrecipProb)
    obj.put("showExtraMetricsRow", s.showExtraMetricsRow)
    obj.put("showWeatherAlerts", s.showWeatherAlerts)
    obj.put("smartBatterySaver", s.smartBatterySaver)
    obj.put("tempUnit", s.tempUnit.id)
    obj.put("windUnit", s.windUnit.id)
    obj.put("countdownMode", s.countdownMode.id)
    obj.put("customCountdownTitle", s.customCountdownTitle)
    obj.put("customCountdownDateIso", s.customCountdownDateIso)
    obj.put("celestialSizeScale", s.celestialSizeScale.toDouble())
    obj.put("showOnlyFeelsLike", s.showOnlyFeelsLike)
    obj.put("autoTempColor", s.autoTempColor)
    obj.put("clockFollowsFeelsLikeColor", s.clockFollowsFeelsLikeColor)
    obj.put("doubleTapAction", s.doubleTapAction.id)
    obj.put("weatherNotificationsEnabled", s.weatherNotificationsEnabled)
    obj.put("quietHoursStart", s.quietHoursStart)
    obj.put("quietHoursEnd", s.quietHoursEnd)
    obj.put("pet1Type", s.pet1Type.id)
    obj.put("pet2Type", s.pet2Type.id)
    obj.put("petSizeScale", s.petSizeScale.toDouble())
    obj.put("appLanguage", s.appLanguage.id)
    obj.put("showBreakingNewsInBanner", s.showBreakingNewsInBanner)
    obj.put("newsCategories", NewsCategory.encodeSet(s.newsCategories))
    obj.put("favoriteSportsClubs", PopularSportsClubs.encodeSet(s.favoriteSportsClubs))
    obj.put("customPhotoZoom", s.customPhotoZoom.toDouble())
    obj.put("customPhotoOffsetX", s.customPhotoOffsetX.toDouble())
    obj.put("customPhotoOffsetY", s.customPhotoOffsetY.toDouble())
    obj.put("bannerMaxLines", s.bannerMaxLines)
    obj.put("bannerRotationSeconds", s.bannerRotationSeconds)
    obj.put("ipLocationProvider", s.ipLocationProvider.id)
    return obj.toString()
  }

  fun importFromJson(raw: String, current: WidgetSettings): Result<WidgetSettings> =
    runCatching {
      val trimmed = raw.trim()
      require(trimmed.startsWith("{") && trimmed.endsWith("}")) { "Geçersiz yedek formatı." }
      require(trimmed.length <= 8_192) { "Yedek verisi çok büyük." }
      val obj = JSONObject(trimmed)
      val fpsRaw = obj.optInt("wallpaperTargetFps", current.wallpaperTargetFps)
      val safeFps = when (fpsRaw) {
        15 -> 15
        60 -> 60
        else -> 30
      }
      current.copy(
        use24HourClock = obj.optBoolean("use24HourClock", current.use24HourClock),
        overlay3dIntensity = obj.optDouble("overlay3dIntensity", current.overlay3dIntensity.toDouble()).toFloat().coerceIn(0.2f, 1f),
        weatherProvider = WeatherProviderType.fromId(obj.optString("weatherProvider", current.weatherProvider.id)),
        wallpaperHudEnabled = obj.optBoolean("wallpaperHudEnabled", current.wallpaperHudEnabled),
        wallpaperHudVerticalPos = obj.optDouble("wallpaperHudVerticalPos", current.wallpaperHudVerticalPos.toDouble()).toFloat().coerceIn(0.0f, 0.58f),
        wallpaperHudScale = obj.optDouble("wallpaperHudScale", current.wallpaperHudScale.toDouble()).toFloat().coerceIn(0.75f, 1.25f),
        wallpaperHudOpacity = obj.optDouble("wallpaperHudOpacity", current.wallpaperHudOpacity.toDouble()).toFloat().coerceIn(0f, 0.85f),
        wallpaperHudWidthFraction = obj.optDouble("wallpaperHudWidthFraction", current.wallpaperHudWidthFraction.toDouble()).toFloat().coerceIn(0.65f, 0.98f),
        wallpaperHudHeightScale = obj.optDouble("wallpaperHudHeightScale", current.wallpaperHudHeightScale.toDouble()).toFloat().coerceIn(0.75f, 1.45f),
        showSeconds = obj.optBoolean("showSeconds", current.showSeconds),
        showYearInDate = obj.optBoolean("showYearInDate", current.showYearInDate),
        updateIntervalMinutes = obj.optInt("updateIntervalMinutes", current.updateIntervalMinutes).coerceIn(15, 360),
        showTurkeyHolidays = obj.optBoolean("showTurkeyHolidays", current.showTurkeyHolidays),
        showCurrentWeatherIcon = obj.optBoolean("showCurrentWeatherIcon", current.showCurrentWeatherIcon),
        wallpaperTargetFps = safeFps,
        showHourlyForecast = obj.optBoolean("showHourlyForecast", current.showHourlyForecast),
        showDailyForecast = obj.optBoolean("showDailyForecast", current.showDailyForecast),
        clockColorArgb = obj.optInt("clockColorArgb", current.clockColorArgb),
        clockSizeScale = obj.optDouble("clockSizeScale", current.clockSizeScale.toDouble()).toFloat().coerceIn(0.70f, 1.55f),
        clockFontStyle = ClockFontStyle.fromId(obj.optString("clockFontStyle", current.clockFontStyle.id)),
        enableGyroParallax = obj.optBoolean("enableGyroParallax", current.enableGyroParallax),
        gyroParallaxStrength = obj.optDouble("gyroParallaxStrength", current.gyroParallaxStrength.toDouble()).toFloat().coerceIn(0.20f, 2.00f),
        horizonStyle = HorizonStyle.fromId(obj.optString("horizonStyle", current.horizonStyle.id)),
        amoledNightMode = obj.optBoolean("amoledNightMode", current.amoledNightMode),
        autoContrastMode = obj.optBoolean("autoContrastMode", current.autoContrastMode),
        enableGlassDrops = obj.optBoolean("enableGlassDrops", current.enableGlassDrops),
        enableNightAurora = obj.optBoolean("enableNightAurora", current.enableNightAurora),
        showHourlyPrecipProb = obj.optBoolean("showHourlyPrecipProb", current.showHourlyPrecipProb),
        showExtraMetricsRow = obj.optBoolean("showExtraMetricsRow", current.showExtraMetricsRow),
        showWeatherAlerts = obj.optBoolean("showWeatherAlerts", current.showWeatherAlerts),
        smartBatterySaver = obj.optBoolean("smartBatterySaver", current.smartBatterySaver),
        tempUnit = TempUnit.fromId(obj.optString("tempUnit", current.tempUnit.id)),
        windUnit = WindUnit.fromId(obj.optString("windUnit", current.windUnit.id)),
        countdownMode = CountdownMode.fromId(obj.optString("countdownMode", current.countdownMode.id)),
        customCountdownTitle = obj.optString("customCountdownTitle", current.customCountdownTitle).trim().take(40),
        customCountdownDateIso = obj.optString("customCountdownDateIso", current.customCountdownDateIso).trim().take(10),
        celestialSizeScale = obj.optDouble("celestialSizeScale", current.celestialSizeScale.toDouble()).toFloat().coerceIn(0.60f, 1.60f),
        showOnlyFeelsLike = obj.optBoolean("showOnlyFeelsLike", current.showOnlyFeelsLike),
        autoTempColor = obj.optBoolean("autoTempColor", current.autoTempColor),
        clockFollowsFeelsLikeColor = obj.optBoolean("clockFollowsFeelsLikeColor", current.clockFollowsFeelsLikeColor),
        doubleTapAction = WallpaperDoubleTapAction.fromId(obj.optString("doubleTapAction", current.doubleTapAction.id)),
        weatherNotificationsEnabled = obj.optBoolean("weatherNotificationsEnabled", current.weatherNotificationsEnabled),
        quietHoursStart = obj.optInt("quietHoursStart", current.quietHoursStart).coerceIn(0, 23),
        quietHoursEnd = obj.optInt("quietHoursEnd", current.quietHoursEnd).coerceIn(0, 23),
        pet1Type = WallpaperPetType.fromId(obj.optString("pet1Type", current.pet1Type.id)),
        pet2Type = WallpaperPetType.fromId(obj.optString("pet2Type", current.pet2Type.id)),
        petSizeScale = obj.optDouble("petSizeScale", current.petSizeScale.toDouble()).toFloat().coerceIn(0.55f, 1.85f),
        appLanguage = AppLanguage.fromId(obj.optString("appLanguage", current.appLanguage.id)),
        showBreakingNewsInBanner = obj.optBoolean("showBreakingNewsInBanner", current.showBreakingNewsInBanner),
        newsCategories =
          if (obj.has("newsCategories")) NewsCategory.decodeSet(obj.optString("newsCategories"))
          else current.newsCategories,
        favoriteSportsClubs =
          if (obj.has("favoriteSportsClubs")) PopularSportsClubs.decodeSet(obj.optString("favoriteSportsClubs"))
          else current.favoriteSportsClubs,
        customPhotoZoom = obj.optDouble("customPhotoZoom", current.customPhotoZoom.toDouble()).toFloat().coerceIn(1.0f, 3.5f),
        customPhotoOffsetX = obj.optDouble("customPhotoOffsetX", current.customPhotoOffsetX.toDouble()).toFloat().coerceIn(-1.0f, 1.0f),
        customPhotoOffsetY = obj.optDouble("customPhotoOffsetY", current.customPhotoOffsetY.toDouble()).toFloat().coerceIn(-1.0f, 1.0f),
        bannerMaxLines = obj.optInt("bannerMaxLines", current.bannerMaxLines).coerceIn(1, 3),
        bannerRotationSeconds = obj.optInt("bannerRotationSeconds", current.bannerRotationSeconds).coerceIn(3, 15),
        ipLocationProvider = IpLocationProvider.fromId(
          obj.optString("ipLocationProvider", current.ipLocationProvider.id),
        ),
      )
    }
}
