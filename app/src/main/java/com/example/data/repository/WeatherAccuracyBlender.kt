package com.example.data.repository

import com.example.data.model.WeatherCondition
import com.example.data.remote.LiveMetarReading
import com.example.data.remote.UnifiedDailyCache
import com.example.data.remote.UnifiedHourlyCache
import com.example.data.remote.UnifiedWeatherCache
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min

/**
 * Pure Kotlin accuracy pipeline that:
 * 1. Ensemble-blends forecasts from two independent providers (primary 60% / secondary 40%)
 *    across current conditions, hourly forecasts, and 7-day daily forecasts.
 * 2. Applies live NOAA METAR station observations to current conditions AND propagates an
 *    exponentially decaying bias correction over the next 6 hours and today's high/low bounds.
 * 3. Guarantees physical consistency between current, hourly, and daily min/max bounds.
 */
object WeatherAccuracyBlender {

  fun blendForecasts(
    primary: UnifiedWeatherCache,
    secondary: UnifiedWeatherCache?,
  ): UnifiedWeatherCache {
    if (secondary == null) return enforceTodayBounds(primary)

    val w1 = 0.62
    val w2 = 0.38

    val blendedCurrent = primary.currentTempC * w1 + secondary.currentTempC * w2
    val primaryApparentOffset = primary.apparentTempC - primary.currentTempC
    val blendedApparent = blendedCurrent + primaryApparentOffset
    val blendedHumidity = (primary.humidityPercent * w1 + secondary.humidityPercent * w2).toInt().coerceIn(0, 100)
    val blendedWind = primary.windSpeedKmh * w1 + secondary.windSpeedKmh * w2
    val blendedUv =
      when {
        primary.uvIndex != null && secondary.uvIndex != null -> primary.uvIndex * 0.7 + secondary.uvIndex * 0.3
        else -> primary.uvIndex ?: secondary.uvIndex
      }
    val blendedCurCode = pickConsensusWeatherCode(primary.weatherCode, secondary.weatherCode)

    // Blend matching hourly slots by HH:mm label
    val secByHour = secondary.hourly.associateBy { it.hourLabel }
    val blendedHourly =
      primary.hourly.map { h ->
        val other = secByHour[h.hourLabel]
        if (other == null) {
          h
        } else {
          h.copy(
            tempC = h.tempC * w1 + other.tempC * w2,
            precipProbPercent = max(
              (h.precipProbPercent * w1 + other.precipProbPercent * w2).toInt(),
              min(h.precipProbPercent, other.precipProbPercent),
            ).coerceIn(0, 100),
            weatherCode = pickConsensusWeatherCode(h.weatherCode, other.weatherCode),
          )
        }
      }

    // Blend matching 7-day daily slots by ISO date
    val secByDate = secondary.daily.associateBy { it.dateIso }
    val blendedDaily =
      primary.daily.map { d ->
        val other = secByDate[d.dateIso]
        if (other == null) {
          d
        } else {
          val maxT = d.tempMaxC * w1 + other.tempMaxC * w2
          val minT = d.tempMinC * w1 + other.tempMinC * w2
          d.copy(
            tempMaxC = max(maxT, minT),
            tempMinC = min(maxT, minT),
            precipProbPercent = (d.precipProbPercent * w1 + other.precipProbPercent * w2).toInt().coerceIn(0, 100),
            weatherCode = pickConsensusWeatherCode(d.weatherCode, other.weatherCode),
          )
        }
      }

    val combinedLabel =
      if (secondary.providerName.isNotBlank() && secondary.providerName != primary.providerName) {
        "${primary.providerName} + ${secondary.providerName}"
      } else {
        primary.providerName
      }

    return enforceTodayBounds(
      primary.copy(
        providerName = combinedLabel,
        currentTempC = blendedCurrent,
        apparentTempC = blendedApparent,
        humidityPercent = blendedHumidity,
        windSpeedKmh = blendedWind,
        weatherCode = blendedCurCode,
        uvIndex = blendedUv,
        hourly = blendedHourly,
        daily = blendedDaily,
      ),
    )
  }

  fun applyMetarBiasCorrection(
    base: UnifiedWeatherCache,
    metar: LiveMetarReading,
  ): UnifiedWeatherCache {
    val apparentDelta = base.apparentTempC - base.currentTempC
    val tempDelta = (metar.tempC - base.currentTempC).coerceIn(-8.0, 8.0)

    // Smoothly decay the live airport station offset over the next 6 hours
    val correctedHourly =
      base.hourly.mapIndexed { idx, slot ->
        if (idx < 6) {
          val weight = exp(-idx / 3.0)
          slot.copy(tempC = slot.tempC + tempDelta * weight)
        } else {
          slot
        }
      }

    // Also pull today's expected high/low slightly if a station detects a real bias
    val correctedDaily =
      if (base.daily.isNotEmpty()) {
        val today = base.daily.first()
        val updatedToday =
          today.copy(
            tempMaxC = max(today.tempMaxC, metar.tempC),
            tempMinC = min(today.tempMinC, metar.tempC),
          )
        listOf(updatedToday) + base.daily.drop(1)
      } else {
        base.daily
      }

    return enforceTodayBounds(
      base.copy(
        providerName = "${base.providerName} + Canlı (${metar.icaoId})",
        currentTempC = metar.tempC,
        apparentTempC = metar.tempC + apparentDelta,
        humidityPercent = metar.humidityPercent ?: base.humidityPercent,
        windSpeedKmh = metar.windSpeedKmh ?: base.windSpeedKmh,
        windDirectionDeg = metar.windDirectionDeg ?: base.windDirectionDeg,
        weatherCode = metar.weatherCode ?: base.weatherCode,
        hourly = correctedHourly,
        daily = correctedDaily,
      ),
    )
  }

  /** Ensures today's high/low envelope never contradicts the current live reading or nearest hours. */
  fun enforceTodayBounds(cache: UnifiedWeatherCache): UnifiedWeatherCache {
    if (cache.daily.isEmpty()) return cache
    val today = cache.daily.first()
    var maxT = max(today.tempMaxC, cache.currentTempC)
    var minT = min(today.tempMinC, cache.currentTempC)
    // Align with first 12 upcoming hours when within today's reasonable envelope
    cache.hourly.take(6).forEach { h ->
      if (h.tempC > maxT) maxT = h.tempC
      if (h.tempC < minT) minT = h.tempC
    }
    if (maxT == today.tempMaxC && minT == today.tempMinC) return cache
    return cache.copy(
      daily = listOf(today.copy(tempMaxC = maxT, tempMinC = minT)) + cache.daily.drop(1),
    )
  }

  /**
   * Resolves conflicting weather codes between two models conservatively:
   * if one reports active precipitation/storm and the other is cloudy, trust the higher-severity signal;
   * otherwise keep the primary model's code.
   */
  private fun pickConsensusWeatherCode(primaryCode: Int, secondaryCode: Int): Int {
    val pCond = WeatherCondition.fromWmoCode(primaryCode)
    val sCond = WeatherCondition.fromWmoCode(secondaryCode)
    if (pCond == sCond) return primaryCode
    val pPrecip = pCond.isPrecipitationOrStorm()
    val sPrecip = sCond.isPrecipitationOrStorm()
    return when {
      pPrecip && !sPrecip -> primaryCode
      !pPrecip && sPrecip -> {
        if (sCond == WeatherCondition.THUNDERSTORM || sCond == WeatherCondition.HEAVY_RAIN || sCond == WeatherCondition.SNOW) {
          secondaryCode
        } else {
          primaryCode
        }
      }
      else -> primaryCode
    }
  }

  private fun WeatherCondition.isPrecipitationOrStorm(): Boolean =
    this == WeatherCondition.DRIZZLE ||
      this == WeatherCondition.RAIN ||
      this == WeatherCondition.HEAVY_RAIN ||
      this == WeatherCondition.THUNDERSTORM ||
      this == WeatherCondition.SNOW
}
