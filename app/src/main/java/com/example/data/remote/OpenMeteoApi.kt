package com.example.data.remote

import com.example.BuildConfig
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query

interface OpenMeteoWeatherApi {
  @GET("v1/forecast")
  suspend fun getForecast(
    @Query("latitude") latitude: Double,
    @Query("longitude") longitude: Double,
    @Query("current")
    current: String =
      "temperature_2m,relative_humidity_2m,apparent_temperature,is_day,weather_code,precipitation,wind_speed_10m,wind_direction_10m,wind_gusts_10m,pressure_msl,uv_index",
    @Query("hourly")
    hourly: String =
      "temperature_2m,apparent_temperature,relative_humidity_2m,wind_speed_10m,pressure_msl,visibility,weather_code,precipitation_probability,is_day",
    @Query("daily")
    daily: String =
      "weather_code,temperature_2m_max,temperature_2m_min,sunrise,sunset,precipitation_probability_max,uv_index_max,wind_speed_10m_max,precipitation_sum",
    @Query("models") models: String = "best_match",
    @Query("timezone") timezone: String = "auto",
    @Query("forecast_days") forecastDays: Int = 7,
    @Query("forecast_hours") forecastHours: Int = 24,
  ): OpenMeteoForecastResponse
}

interface OpenMeteoAirQualityApi {
  @GET("v1/air-quality")
  suspend fun getAirQuality(
    @Query("latitude") latitude: Double,
    @Query("longitude") longitude: Double,
    @Query("current") current: String = "european_aqi,pm2_5,pm10",
  ): OpenMeteoAirQualityResponse
}

interface OpenMeteoGeocodingApi {
  @GET("v1/search")
  suspend fun searchCities(
    @Query("name") name: String,
    @Query("count") count: Int = 10,
    @Query("language") language: String = "tr",
    @Query("format") format: String = "json",
  ): OpenMeteoGeocodingResponse
}

object NetworkModule {
  val moshi: Moshi by lazy {
    Moshi.Builder()
      .addLast(KotlinJsonAdapterFactory())
      .build()
  }

  private val okHttpClient: OkHttpClient by lazy {
    val logging = HttpLoggingInterceptor().apply {
      level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BASIC else HttpLoggingInterceptor.Level.NONE
    }
    OkHttpClient.Builder()
      .connectTimeout(15, TimeUnit.SECONDS)
      .readTimeout(15, TimeUnit.SECONDS)
      .addInterceptor(logging)
      .build()
  }

  val weatherApi: OpenMeteoWeatherApi by lazy {
    Retrofit.Builder()
      .baseUrl("https://api.open-meteo.com/")
      .client(okHttpClient)
      .addConverterFactory(MoshiConverterFactory.create(moshi))
      .build()
      .create(OpenMeteoWeatherApi::class.java)
  }

  val geocodingApi: OpenMeteoGeocodingApi by lazy {
    Retrofit.Builder()
      .baseUrl("https://geocoding-api.open-meteo.com/")
      .client(okHttpClient)
      .addConverterFactory(MoshiConverterFactory.create(moshi))
      .build()
      .create(OpenMeteoGeocodingApi::class.java)
  }

  val metNorwayApi: MetNorwayApi by lazy {
    Retrofit.Builder()
      .baseUrl("https://api.met.no/")
      .client(okHttpClient)
      .addConverterFactory(MoshiConverterFactory.create(moshi))
      .build()
      .create(MetNorwayApi::class.java)
  }

  private val fastOkHttpClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
      .connectTimeout(6, TimeUnit.SECONDS)
      .readTimeout(6, TimeUnit.SECONDS)
      .build()
  }

  val wttrApi: WttrApi by lazy {
    Retrofit.Builder()
      .baseUrl("https://wttr.in/")
      .client(okHttpClient)
      .addConverterFactory(MoshiConverterFactory.create(moshi))
      .build()
      .create(WttrApi::class.java)
  }

  val nominatimApi: NominatimReverseApi by lazy {
    Retrofit.Builder()
      .baseUrl("https://nominatim.openstreetmap.org/")
      .client(fastOkHttpClient)
      .addConverterFactory(MoshiConverterFactory.create(moshi))
      .build()
      .create(NominatimReverseApi::class.java)
  }

  val metarApi: AviationMetarApi by lazy {
    Retrofit.Builder()
      .baseUrl("https://aviationweather.gov/")
      .client(fastOkHttpClient)
      .addConverterFactory(MoshiConverterFactory.create(moshi))
      .build()
      .create(AviationMetarApi::class.java)
  }

  val airQualityApi: OpenMeteoAirQualityApi by lazy {
    Retrofit.Builder()
      .baseUrl("https://air-quality-api.open-meteo.com/")
      .client(fastOkHttpClient)
      .addConverterFactory(MoshiConverterFactory.create(moshi))
      .build()
      .create(OpenMeteoAirQualityApi::class.java)
  }
}
