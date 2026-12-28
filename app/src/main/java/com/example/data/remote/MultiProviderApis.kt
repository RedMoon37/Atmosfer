package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Path
import retrofit2.http.Query

// --- MET Norway (Yr.no) API: Free, global, zero API key ---
interface MetNorwayApi {
  @GET("weatherapi/locationforecast/2.0/compact")
  suspend fun getForecast(
    @Query("lat") latitude: Double,
    @Query("lon") longitude: Double,
    @Header("User-Agent") userAgent: String = "AtmosferWeatherWidget/1.0 contact@atmosfer.app",
  ): MetNorwayResponse
}

@JsonClass(generateAdapter = true)
data class MetNorwayResponse(
  @Json(name = "properties") val properties: MetProperties? = null,
)

@JsonClass(generateAdapter = true)
data class MetProperties(
  @Json(name = "timeseries") val timeseries: List<MetTimeseries> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class MetTimeseries(
  @Json(name = "time") val time: String = "",
  @Json(name = "data") val data: MetData? = null,
)

@JsonClass(generateAdapter = true)
data class MetData(
  @Json(name = "instant") val instant: MetInstant? = null,
  @Json(name = "next_1_hours") val next1Hours: MetPeriod? = null,
  @Json(name = "next_6_hours") val next6Hours: MetPeriod? = null,
)

@JsonClass(generateAdapter = true)
data class MetInstant(
  @Json(name = "details") val details: MetInstantDetails? = null,
)

@JsonClass(generateAdapter = true)
data class MetInstantDetails(
  @Json(name = "air_temperature") val airTemperature: Double? = null,
  @Json(name = "relative_humidity") val relativeHumidity: Double? = null,
  @Json(name = "wind_speed") val windSpeedMs: Double? = null,
  @Json(name = "wind_from_direction") val windFromDirection: Double? = null,
  @Json(name = "ultraviolet_index_clear_sky") val uvIndexClearSky: Double? = null,
)

@JsonClass(generateAdapter = true)
data class MetPeriod(
  @Json(name = "summary") val summary: MetSummary? = null,
  @Json(name = "details") val details: MetPeriodDetails? = null,
)

@JsonClass(generateAdapter = true)
data class MetSummary(
  @Json(name = "symbol_code") val symbolCode: String? = null,
)

@JsonClass(generateAdapter = true)
data class MetPeriodDetails(
  @Json(name = "precipitation_amount") val precipitationAmount: Double? = null,
)

// --- Wttr.in JSON API: Free, global, zero API key ---
interface WttrApi {
  @GET("{coords}")
  suspend fun getForecast(
    @Path("coords") coords: String,
    @Query("format") format: String = "j1",
  ): WttrResponse
}

@JsonClass(generateAdapter = true)
data class WttrResponse(
  @Json(name = "current_condition") val currentCondition: List<WttrCurrentDto> = emptyList(),
  @Json(name = "weather") val weather: List<WttrDayDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class WttrCurrentDto(
  @Json(name = "temp_C") val tempC: String? = null,
  @Json(name = "FeelsLikeC") val feelsLikeC: String? = null,
  @Json(name = "humidity") val humidity: String? = null,
  @Json(name = "windspeedKmph") val windspeedKmph: String? = null,
  @Json(name = "winddirDegree") val winddirDegree: String? = null,
  @Json(name = "uvIndex") val uvIndex: String? = null,
  @Json(name = "weatherCode") val weatherCode: String? = null,
)

@JsonClass(generateAdapter = true)
data class WttrDayDto(
  @Json(name = "date") val date: String? = null,
  @Json(name = "maxtempC") val maxtempC: String? = null,
  @Json(name = "mintempC") val mintempC: String? = null,
  @Json(name = "astronomy") val astronomy: List<WttrAstronomyDto> = emptyList(),
  @Json(name = "hourly") val hourly: List<WttrHourlyDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class WttrAstronomyDto(
  @Json(name = "sunrise") val sunrise: String? = null,
  @Json(name = "sunset") val sunset: String? = null,
)

@JsonClass(generateAdapter = true)
data class WttrHourlyDto(
  @Json(name = "time") val time: String? = null,
  @Json(name = "tempC") val tempC: String? = null,
  @Json(name = "weatherCode") val weatherCode: String? = null,
  @Json(name = "chanceofrain") val chanceOfRain: String? = null,
)
