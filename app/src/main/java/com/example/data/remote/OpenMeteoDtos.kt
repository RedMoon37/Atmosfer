package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class OpenMeteoForecastResponse(
  @Json(name = "latitude") val latitude: Double,
  @Json(name = "longitude") val longitude: Double,
  @Json(name = "utc_offset_seconds") val utcOffsetSeconds: Int = 0,
  @Json(name = "timezone") val timezone: String = "UTC",
  @Json(name = "current") val current: CurrentWeatherDto? = null,
  @Json(name = "hourly") val hourly: HourlyWeatherDto? = null,
  @Json(name = "daily") val daily: DailyWeatherDto? = null,
)

@JsonClass(generateAdapter = true)
data class CurrentWeatherDto(
  @Json(name = "temperature_2m") val temperature2m: Double = 0.0,
  @Json(name = "relative_humidity_2m") val relativeHumidity2m: Int = 0,
  @Json(name = "apparent_temperature") val apparentTemperature: Double = 0.0,
  @Json(name = "is_day") val isDay: Int = 1,
  @Json(name = "weather_code") val weatherCode: Int = 0,
  @Json(name = "precipitation") val precipitationMm: Double? = null,
  @Json(name = "wind_speed_10m") val windSpeed10m: Double = 0.0,
  @Json(name = "wind_direction_10m") val windDirection10m: Int? = null,
  @Json(name = "wind_gusts_10m") val windGusts10m: Double? = null,
  @Json(name = "pressure_msl") val pressureMsl: Double? = null,
  @Json(name = "uv_index") val uvIndex: Double? = null,
)

@JsonClass(generateAdapter = true)
data class HourlyWeatherDto(
  @Json(name = "time") val time: List<String> = emptyList(),
  @Json(name = "temperature_2m") val temperature2m: List<Double> = emptyList(),
  @Json(name = "apparent_temperature") val apparentTemperature: List<Double?> = emptyList(),
  @Json(name = "relative_humidity_2m") val relativeHumidity2m: List<Int?> = emptyList(),
  @Json(name = "wind_speed_10m") val windSpeed10m: List<Double?> = emptyList(),
  @Json(name = "pressure_msl") val pressureMsl: List<Double?> = emptyList(),
  @Json(name = "visibility") val visibility: List<Double?> = emptyList(),
  @Json(name = "weather_code") val weatherCode: List<Int> = emptyList(),
  @Json(name = "precipitation_probability") val precipitationProbability: List<Int?> = emptyList(),
  @Json(name = "is_day") val isDay: List<Int> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class DailyWeatherDto(
  @Json(name = "time") val time: List<String> = emptyList(),
  @Json(name = "weather_code") val weatherCode: List<Int> = emptyList(),
  @Json(name = "temperature_2m_max") val temperature2mMax: List<Double> = emptyList(),
  @Json(name = "temperature_2m_min") val temperature2mMin: List<Double> = emptyList(),
  @Json(name = "sunrise") val sunrise: List<String> = emptyList(),
  @Json(name = "sunset") val sunset: List<String> = emptyList(),
  @Json(name = "precipitation_probability_max") val precipitationProbabilityMax: List<Int?> = emptyList(),
  @Json(name = "uv_index_max") val uvIndexMax: List<Double?> = emptyList(),
  @Json(name = "wind_speed_10m_max") val windSpeed10mMax: List<Double?> = emptyList(),
  @Json(name = "precipitation_sum") val precipitationSum: List<Double?> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class OpenMeteoAirQualityResponse(
  @Json(name = "current") val current: AirQualityCurrentDto? = null,
)

@JsonClass(generateAdapter = true)
data class AirQualityCurrentDto(
  @Json(name = "european_aqi") val europeanAqi: Int? = null,
  @Json(name = "pm2_5") val pm25: Double? = null,
  @Json(name = "pm10") val pm10: Double? = null,
)

@JsonClass(generateAdapter = true)
data class OpenMeteoGeocodingResponse(
  @Json(name = "results") val results: List<GeocodingResultDto>? = null,
)

@JsonClass(generateAdapter = true)
data class GeocodingResultDto(
  @Json(name = "id") val id: Long,
  @Json(name = "name") val name: String,
  @Json(name = "latitude") val latitude: Double,
  @Json(name = "longitude") val longitude: Double,
  @Json(name = "country") val country: String? = null,
  @Json(name = "admin1") val admin1: String? = null,
)

/**
 * Normalized provider-agnostic forecast payload stored in Room cache so Open-Meteo,
 * MET Norway, and Wttr.in all map cleanly into the same cached structure.
 */
@JsonClass(generateAdapter = true)
data class UnifiedWeatherCache(
  val providerId: String,
  val providerName: String,
  val utcOffsetSeconds: Int = 10800,
  val timezone: String = "Europe/Istanbul",
  val currentTempC: Double,
  val apparentTempC: Double,
  val humidityPercent: Int,
  val windSpeedKmh: Double,
  val weatherCode: Int,
  val isDay: Boolean,
  val sunriseIso: String? = null,
  val sunsetIso: String? = null,
  val daily: List<UnifiedDailyCache> = emptyList(),
  val hourly: List<UnifiedHourlyCache> = emptyList(),
  val windDirectionDeg: Int? = null,
  val uvIndex: Double? = null,
  val airQualityIndex: Int? = null,
  val pm25: Double? = null,
  val pm10: Double? = null,
  val pressureHpa: Double? = null,
  val visibilityKm: Double? = null,
  val windGustKmh: Double? = null,
)

@JsonClass(generateAdapter = true)
data class UnifiedDailyCache(
  val dateIso: String,
  val weatherCode: Int,
  val tempMaxC: Double,
  val tempMinC: Double,
  val precipProbPercent: Int,
  val uvIndexMax: Double? = null,
  val windSpeedMaxKmh: Double? = null,
  val precipSumMm: Double? = null,
)

@JsonClass(generateAdapter = true)
data class UnifiedHourlyCache(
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
)
