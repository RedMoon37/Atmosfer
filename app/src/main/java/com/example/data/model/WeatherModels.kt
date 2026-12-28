package com.example.data.model

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

enum class WeatherProviderType(
  val id: String,
  val displayName: String,
  val descriptionTr: String,
) {
  OPEN_METEO(
    id = "open_meteo",
    displayName = "Open-Meteo",
    descriptionTr = "API anahtarsız küresel tahmin (ECMWF / ICON)",
  ),
  MET_NORWAY(
    id = "met_norway",
    displayName = "MET Norway (Yr.no)",
    descriptionTr = "Norveç Meteoroloji Enstitüsü anahtarsız servisi",
  ),
  WTTR_IN(
    id = "wttr_in",
    displayName = "Wttr.in",
    descriptionTr = "API anahtarsız açık kaynak hava servisi",
  );

  companion object {
    fun fromId(id: String?): WeatherProviderType =
      entries.firstOrNull { it.id == id } ?: OPEN_METEO
  }
}

enum class WeatherCondition(val labelTr: String) {
  CLEAR("Açık"),
  PARTLY_CLOUDY("Parçalı Bulutlu"),
  CLOUDY("Çok Bulutlu"),
  FOG("Sisli"),
  DRIZZLE("Çiseleyen Yağmur"),
  RAIN("Yağmurlu"),
  HEAVY_RAIN("Sağanak Yağış"),
  SNOW("Kar Yağışlı"),
  THUNDERSTORM("Gök Gürültülü Fırtına");

  companion object {
    fun fromWmoCode(code: Int): WeatherCondition =
      when (code) {
        0 -> CLEAR
        1, 2 -> PARTLY_CLOUDY
        3 -> CLOUDY
        45, 48 -> FOG
        51, 53, 55, 56, 57 -> DRIZZLE
        61, 63, 80, 81 -> RAIN
        65, 66, 67, 82 -> HEAVY_RAIN
        71, 73, 75, 77, 85, 86 -> SNOW
        95, 96, 99 -> THUNDERSTORM
        else -> PARTLY_CLOUDY
      }

    fun fromMetSymbol(symbolCode: String?): Pair<Int, Boolean> {
      val s = symbolCode.orEmpty().lowercase(Locale.US)
      val isDay = !s.contains("night")
      val wmo =
        when {
          s.contains("thunder") -> 95
          s.contains("snow") || s.contains("sleet") -> 73
          s.contains("heavyrain") -> 65
          s.contains("rain") -> 61
          s.contains("drizzle") -> 51
          s.contains("fog") -> 45
          s.contains("cloudy") && !s.contains("partly") -> 3
          s.contains("partlycloudy") || s.contains("fair") -> 2
          s.contains("clearsky") -> 0
          else -> 2
        }
      return wmo to isDay
    }

    fun fromWttrCode(codeStr: String?): Int {
      return when (codeStr?.toIntOrNull()) {
        113 -> 0
        116 -> 2
        119, 122 -> 3
        143, 248, 260 -> 45
        176, 263, 266, 293 -> 51
        296, 299, 302, 353 -> 61
        305, 308, 356, 359 -> 65
        179, 182, 185, 227, 230, 323, 326, 329, 332, 335, 338, 368, 371 -> 73
        200, 386, 389, 392, 395 -> 95
        else -> 2
      }
    }
  }
}

enum class TimeOfDayPhase(val labelTr: String) {
  DAWN("Şafak Vakti"),
  MORNING("Sabah"),
  AFTERNOON("Öğle"),
  GOLDEN_HOUR("Gün Batımı"),
  TWILIGHT("Alacakaranlık"),
  NIGHT("Gece");

  val isNightLike: Boolean
    get() = this == NIGHT || this == TWILIGHT

  companion object {
    fun compute(
      utcOffsetSeconds: Int,
      isDayFlag: Boolean,
      sunriseIso: String?,
      sunsetIso: String?,
      nowMillis: Long = System.currentTimeMillis(),
    ): TimeOfDayPhase {
      val tz = TimeZone.getTimeZone("UTC")
      val cal = Calendar.getInstance(tz).apply {
        timeInMillis = nowMillis + utcOffsetSeconds * 1000L
      }
      val currentMinutes = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
      val sunriseMin = parseIsoTimeMinutes(sunriseIso) ?: (6 * 60 + 30)
      val sunsetMin = parseIsoTimeMinutes(sunsetIso) ?: (18 * 60 + 30)

      return when {
        currentMinutes in (sunriseMin - 40)..(sunriseMin + 45) -> DAWN
        currentMinutes in (sunriseMin + 46)..(11 * 60 + 59) -> MORNING
        currentMinutes in (12 * 60)..(sunsetMin - 65) -> AFTERNOON
        currentMinutes in (sunsetMin - 64)..(sunsetMin + 20) -> GOLDEN_HOUR
        currentMinutes in (sunsetMin + 21)..(sunsetMin + 65) -> TWILIGHT
        !isDayFlag -> NIGHT
        else -> NIGHT
      }
    }

    private fun parseIsoTimeMinutes(iso: String?): Int? {
      if (iso.isNullOrBlank()) return null
      val tIndex = iso.indexOf('T')
      if (tIndex == -1 || iso.length < tIndex + 6) return null
      val parts = iso.substring(tIndex + 1, tIndex + 6).split(':')
      if (parts.size != 2) return null
      val h = parts[0].toIntOrNull() ?: return null
      val m = parts[1].toIntOrNull() ?: return null
      return h * 60 + m
    }

    fun isAfterSunset(
      utcOffsetSeconds: Int,
      isDayFlag: Boolean,
      sunriseIso: String?,
      sunsetIso: String?,
      nowMillis: Long = System.currentTimeMillis(),
    ): Boolean {
      val tz = TimeZone.getTimeZone("UTC")
      val cal = Calendar.getInstance(tz).apply {
        timeInMillis = nowMillis + utcOffsetSeconds * 1000L
      }
      val currentMinutes = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
      val sunriseMin = parseIsoTimeMinutes(sunriseIso)
      val sunsetMin = parseIsoTimeMinutes(sunsetIso)
      return if (sunriseMin != null && sunsetMin != null) {
        currentMinutes >= sunsetMin || currentMinutes < sunriseMin
      } else {
        !isDayFlag
      }
    }
  }
}

enum class Season(val labelTr: String) {
  SPRING("İlkbahar"),
  SUMMER("Yaz"),
  AUTUMN("Sonbahar"),
  WINTER("Kış");

  companion object {
    fun fromDate(
      nowMillis: Long = System.currentTimeMillis(),
      utcOffsetSeconds: Int = 10800,
    ): Season {
      val cal = Calendar.getInstance(TimeZone.getTimeZone("GMT")).apply {
        timeInMillis = nowMillis + utcOffsetSeconds * 1000L
      }
      return when (cal.get(Calendar.MONTH) + 1) {
        3, 4, 5 -> SPRING
        6, 7, 8 -> SUMMER
        9, 10, 11 -> AUTUMN
        else -> WINTER
      }
    }
  }
}

enum class HorizonStyle(val id: String, val labelTr: String) {
  NONE("none", "Yok"),
  MOUNTAINS("mountains", "Dağlar"),
  FOREST("forest", "Orman"),
  CITY("city", "Şehir"),
  SEA("sea", "Deniz"),
  ISTANBUL("istanbul", "İstanbul"),
  LAKE("lake", "Göl"),
  DESERT("desert", "Çöl"),
  VILLAGE("village", "Köy"),
  CASTLE("castle", "Kale");

  companion object {
    fun fromId(id: String?): HorizonStyle =
      entries.firstOrNull { it.id == id } ?: MOUNTAINS
  }
}

enum class TempUnit(val id: String, val symbol: String, val labelTr: String) {
  CELSIUS("c", "°C", "°C (Celsius)"),
  FAHRENHEIT("f", "°F", "°F (Fahrenheit)");

  fun convert(tempC: Double): Double =
    when (this) {
      CELSIUS -> tempC
      FAHRENHEIT -> tempC * 9.0 / 5.0 + 32.0
    }

  fun formatShort(tempC: Double): String = "${Math.round(convert(tempC))}°"

  companion object {
    fun fromId(id: String?): TempUnit =
      entries.firstOrNull { it.id == id } ?: CELSIUS
  }
}

enum class WindUnit(val id: String, val suffix: String, val labelTr: String) {
  KMH("kmh", "km/s", "km/s"),
  MS("ms", "m/s", "m/s"),
  KNOT("knot", "kt", "knot");

  fun convert(windKmh: Double): Double =
    when (this) {
      KMH -> windKmh
      MS -> windKmh / 3.6
      KNOT -> windKmh / 1.852
    }

  fun format(windKmh: Double): String =
    when (this) {
      KMH -> "${Math.round(convert(windKmh))} $suffix"
      MS -> String.format(Locale.forLanguageTag("tr-TR"), "%.1f %s", convert(windKmh), suffix)
      KNOT -> "${Math.round(convert(windKmh))} $suffix"
    }

  companion object {
    fun fromId(id: String?): WindUnit =
      entries.firstOrNull { it.id == id } ?: KMH
  }
}

enum class CountdownMode(val id: String, val labelTr: String) {
  HOLIDAYS("holidays", "Resmi Tatiller"),
  CUSTOM("custom", "Özel Tarih"),
  ALTERNATE("alternate", "Dönüşümlü");

  companion object {
    fun fromId(id: String?): CountdownMode =
      entries.firstOrNull { it.id == id } ?: HOLIDAYS
  }
}

object CustomCountdown {
  private val trMonths = listOf(
    "Oca", "Şub", "Mar", "Nis", "May", "Haz",
    "Tem", "Ağu", "Eyl", "Eki", "Kas", "Ara",
  )

  fun formatLine(
    title: String,
    dateIso: String,
    nowMillis: Long = System.currentTimeMillis(),
    utcOffsetSeconds: Int = 10800,
  ): String? {
    val cleanTitle = title.trim()
    if (cleanTitle.isEmpty() || dateIso.length < 10) return null
    val parts = dateIso.take(10).split('-')
    if (parts.size != 3) return null
    val year = parts[0].toIntOrNull() ?: return null
    val month = parts[1].toIntOrNull()?.takeIf { it in 1..12 } ?: return null
    val day = parts[2].toIntOrNull()?.takeIf { it in 1..31 } ?: return null

    val tz = TimeZone.getTimeZone("GMT")
    val todayCal = Calendar.getInstance(tz).apply {
      timeInMillis = nowMillis + utcOffsetSeconds * 1000L
      set(Calendar.HOUR_OF_DAY, 0)
      set(Calendar.MINUTE, 0)
      set(Calendar.SECOND, 0)
      set(Calendar.MILLISECOND, 0)
    }
    val targetCal = Calendar.getInstance(tz).apply {
      set(year, month - 1, day, 0, 0, 0)
      set(Calendar.MILLISECOND, 0)
    }
    val diffDays = ((targetCal.timeInMillis - todayCal.timeInMillis) / 86_400_000L).toInt()
    val dateLabel = "$day ${trMonths[month - 1]} $year"
    return when {
      diffDays == 0 -> "$cleanTitle • Bugün"
      diffDays == 1 -> "$cleanTitle • $dateLabel (Yarın)"
      diffDays > 1 -> "$cleanTitle • $dateLabel ($diffDays gün)"
      else -> "$cleanTitle • $dateLabel (${-diffDays} gün önce)"
    }
  }
}

data class DailyForecast(
  val dateIso: String,
  val dayShortTr: String,
  val dayFullTr: String,
  val weatherCode: Int,
  val tempMaxC: Double,
  val tempMinC: Double,
  val precipProbPercent: Int,
  val uvIndexMax: Double? = null,
  val windSpeedMaxKmh: Double? = null,
  val precipSumMm: Double? = null,
) {
  val condition: WeatherCondition
    get() = WeatherCondition.fromWmoCode(weatherCode)
}

data class HourlyForecast(
  val timeIso: String,
  val hourLabel: String,
  val weatherCode: Int,
  val tempC: Double,
  val precipProbPercent: Int,
  val isDay: Boolean,
  val apparentTempC: Double? = null,
  val humidityPercent: Int? = null,
  val windSpeedKmh: Double? = null,
  val pressureHpa: Double? = null,
) {
  val condition: WeatherCondition
    get() = WeatherCondition.fromWmoCode(weatherCode)
}

data class CityWeatherSnapshot(
  val cityId: Long,
  val name: String,
  val adminArea: String,
  val country: String,
  val latitude: Double,
  val longitude: Double,
  val isCurrentLocation: Boolean,
  val isSelected: Boolean,
  val currentTempC: Double,
  val apparentTempC: Double,
  val humidityPercent: Int,
  val windSpeedKmh: Double,
  val weatherCode: Int,
  val isDay: Boolean,
  val sunriseIso: String?,
  val sunsetIso: String?,
  val utcOffsetSeconds: Int,
  val timezone: String,
  val providerName: String,
  val dailyForecasts: List<DailyForecast>,
  val hourlyForecasts: List<HourlyForecast>,
  val updatedAtMillis: Long,
  val windDirectionDeg: Int? = null,
  val uvIndex: Double? = null,
  val airQualityIndex: Int? = null,
  val pm25: Double? = null,
  val pm10: Double? = null,
  val pressureHpa: Double? = null,
  val visibilityKm: Double? = null,
  val windGustKmh: Double? = null,
) {
  val condition: WeatherCondition
    get() = WeatherCondition.fromWmoCode(weatherCode)

  fun windDirectionLabelTr(): String? {
    val deg = windDirectionDeg ?: return null
    val normalized = ((deg % 360) + 360) % 360
    val dirs = arrayOf("K", "KD", "D", "GD", "G", "GB", "B", "KB")
    val idx = ((normalized + 22.5) / 45.0).toInt() % 8
    return dirs[idx]
  }

  /**
   * Returns a Unicode arrow pointing toward the direction the wind is blowing
   * (meteorological degrees indicate where wind comes FROM, so we rotate +180°).
   */
  fun windDirectionArrow(): String? {
    val deg = windDirectionDeg ?: return null
    val blowingTo = ((deg + 180) % 360 + 360) % 360
    val arrows = arrayOf("↑", "↗", "→", "↘", "↓", "↙", "←", "↖")
    val idx = ((blowingTo + 22.5) / 45.0).toInt() % 8
    return arrows[idx]
  }

  fun weatherAlertTr(tempUnit: TempUnit = TempUnit.CELSIUS): String? {
    val today = dailyForecasts.firstOrNull()
    val minC = today?.tempMinC ?: currentTempC
    val maxC = today?.tempMaxC ?: currentTempC
    return when {
      condition == WeatherCondition.THUNDERSTORM -> "Fırtına uyarısı"
      condition == WeatherCondition.HEAVY_RAIN -> "Yoğun sağanak uyarısı"
      windSpeedKmh >= 40.0 -> "Kuvvetli rüzgar"
      currentTempC <= 0.0 || minC <= 0.0 -> "Don riski (${tempUnit.formatShort(minOf(currentTempC, minC))})"
      currentTempC >= 36.0 || maxC >= 37.0 -> "Aşırı sıcak uyarısı"
      condition == WeatherCondition.FOG -> "Görüş mesafesi düşük"
      else -> null
    }
  }

  fun currentPhase(nowMillis: Long = System.currentTimeMillis()): TimeOfDayPhase =
    TimeOfDayPhase.compute(
      utcOffsetSeconds = utcOffsetSeconds,
      isDayFlag = isDay,
      sunriseIso = sunriseIso,
      sunsetIso = sunsetIso,
      nowMillis = nowMillis,
    )

  fun isAfterSunset(nowMillis: Long = System.currentTimeMillis()): Boolean =
    TimeOfDayPhase.isAfterSunset(
      utcOffsetSeconds = utcOffsetSeconds,
      isDayFlag = isDay,
      sunriseIso = sunriseIso,
      sunsetIso = sunsetIso,
      nowMillis = nowMillis,
    )

  fun currentSeason(nowMillis: Long = System.currentTimeMillis()): Season =
    Season.fromDate(nowMillis, utcOffsetSeconds)

  fun formattedLocalTime(
    use24Hour: Boolean = true,
    nowMillis: Long = System.currentTimeMillis(),
    showSeconds: Boolean = false,
  ): String {
    val pattern =
      when {
        use24Hour && showSeconds -> "HH:mm:ss"
        use24Hour -> "HH:mm"
        showSeconds -> "hh:mm:ss a"
        else -> "hh:mm a"
      }
    val sdf = SimpleDateFormat(pattern, Locale.forLanguageTag("tr-TR"))
    sdf.timeZone = TimeZone.getTimeZone("GMT")
    val adjusted = nowMillis + utcOffsetSeconds * 1000L
    return sdf.format(adjusted)
  }

  fun formattedLocalDayName(nowMillis: Long = System.currentTimeMillis()): String {
    val sdf = SimpleDateFormat("EEEE", Locale.forLanguageTag("tr-TR"))
    sdf.timeZone = TimeZone.getTimeZone("GMT")
    val adjusted = nowMillis + utcOffsetSeconds * 1000L
    return sdf.format(adjusted)
  }

  fun formattedLocalDateOnly(
    nowMillis: Long = System.currentTimeMillis(),
    showYear: Boolean = false,
  ): String {
    val pattern = if (showYear) "d MMMM yyyy" else "d MMMM"
    val sdf = SimpleDateFormat(pattern, Locale.forLanguageTag("tr-TR"))
    sdf.timeZone = TimeZone.getTimeZone("GMT")
    val adjusted = nowMillis + utcOffsetSeconds * 1000L
    return sdf.format(adjusted)
  }

  fun formattedLocalDate(
    nowMillis: Long = System.currentTimeMillis(),
    showYear: Boolean = false,
  ): String {
    val pattern = if (showYear) "d MMMM yyyy EEEE" else "d MMMM EEEE"
    val sdf = SimpleDateFormat(pattern, Locale.forLanguageTag("tr-TR"))
    sdf.timeZone = TimeZone.getTimeZone("GMT")
    val adjusted = nowMillis + utcOffsetSeconds * 1000L
    return sdf.format(adjusted)
  }

  fun formattedSunrise(): String? = extractClockHm(sunriseIso)

  fun formattedSunset(): String? = extractClockHm(sunsetIso)

  fun formattedLastUpdated(nowMillis: Long = System.currentTimeMillis()): String {
    if (updatedAtMillis <= 0L) return "Henüz güncellenmedi"
    val diffSec = ((nowMillis - updatedAtMillis) / 1000L).coerceAtLeast(0L)
    return when {
      diffSec < 60L -> "Az önce"
      diffSec < 3600L -> "${diffSec / 60L} dk önce"
      diffSec < 86400L -> "${diffSec / 3600L} sa önce"
      else -> "${diffSec / 86400L} gün önce"
    }
  }

  private fun extractClockHm(iso: String?): String? {
    if (iso.isNullOrBlank()) return null
    val candidate =
      when {
        iso.contains('T') -> iso.substringAfter('T').take(5)
        iso.length >= 5 -> iso.take(5)
        else -> return null
      }
    val parts = candidate.split(':')
    if (parts.size != 2) return null
    val h = parts[0].toIntOrNull() ?: return null
    val m = parts[1].toIntOrNull() ?: return null
    if (h !in 0..23 || m !in 0..59) return null
    return String.format(Locale.US, "%02d:%02d", h, m)
  }
}

data class GeocodingCityResult(
  val id: Long,
  val name: String,
  val admin1: String?,
  val country: String?,
  val latitude: Double,
  val longitude: Double,
) {
  val displaySubtitle: String
    get() = listOfNotNull(admin1?.takeIf { it.isNotBlank() }, country?.takeIf { it.isNotBlank() })
      .joinToString(", ")
}
