package com.example.data.repository

import android.content.Context
import com.example.data.local.SavedCityDao
import com.example.data.local.SavedCityEntity
import com.example.data.local.WeatherDatabase
import com.example.data.local.WidgetSettingsStore
import com.example.data.location.LocationTracker
import com.example.data.model.CityWeatherSnapshot
import com.example.data.model.DailyForecast
import com.example.data.model.GeocodingCityResult
import com.example.data.model.HourlyForecast
import com.example.data.model.WeatherCondition
import com.example.data.model.WeatherProviderType
import com.example.data.remote.GeoAndMetarUtils
import com.example.data.remote.MetNorwayResponse
import com.example.data.remote.NetworkModule
import com.example.data.remote.OpenMeteoForecastResponse
import com.example.data.remote.UnifiedDailyCache
import com.example.data.remote.UnifiedHourlyCache
import com.example.data.remote.UnifiedWeatherCache
import com.example.data.remote.WttrResponse
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class WeatherRepository(
  private val context: Context,
  private val dao: SavedCityDao = WeatherDatabase.getInstance(context).savedCityDao(),
  private val locationTracker: LocationTracker = LocationTracker(context),
  private val settingsStore: WidgetSettingsStore = WidgetSettingsStore(context),
) {
  private val unifiedAdapter = NetworkModule.moshi.adapter(UnifiedWeatherCache::class.java)
  private val legacyOpenMeteoAdapter =
    NetworkModule.moshi.adapter(OpenMeteoForecastResponse::class.java)

  val savedSnapshotsFlow: Flow<List<CityWeatherSnapshot>> =
    dao.observeAllCities().map { entities ->
      entities.mapNotNull { entity -> entityToSnapshot(entity) }
    }

  suspend fun ensureInitialCityAndRefresh() {
    val count = dao.countCities()
    if (count == 0) {
      val defaultId =
        dao.insertCity(
          SavedCityEntity(
            name = "İstanbul",
            adminArea = "İstanbul",
            country = "Türkiye",
            latitude = 41.0082,
            longitude = 28.9784,
            isCurrentLocation = false,
            isSelected = true,
            sortOrder = 0,
          )
        )
      refreshCityWeather(defaultId)
    } else {
      val selected = dao.getSelectedCity()
      if (selected == null) {
        dao.getAllCitiesOnce().firstOrNull()?.let { dao.selectOnlyCity(it.id) }
      }
    }
  }

  suspend fun searchCities(query: String): Result<List<GeocodingCityResult>> =
    withContext(Dispatchers.IO) {
      val trimmed = query.trim()
      if (trimmed.length < 2) return@withContext Result.success(emptyList())
      try {
        val response = NetworkModule.geocodingApi.searchCities(name = trimmed, count = 12)
        val mapped =
          response.results.orEmpty().map {
            GeocodingCityResult(
              id = it.id,
              name = it.name,
              admin1 = it.admin1,
              country = it.country,
              latitude = it.latitude,
              longitude = it.longitude,
            )
          }
        Result.success(mapped)
      } catch (e: Exception) {
        Result.failure(e)
      }
    }

  suspend fun addCity(
    name: String,
    adminArea: String,
    country: String,
    latitude: Double,
    longitude: Double,
    selectImmediately: Boolean = true,
  ): Result<Long> =
    withContext(Dispatchers.IO) {
      try {
        val existing =
          dao.getAllCitiesOnce().firstOrNull {
            !it.isCurrentLocation &&
              kotlin.math.abs(it.latitude - latitude) < 0.05 &&
              kotlin.math.abs(it.longitude - longitude) < 0.05
          }
        val cityId =
          if (existing != null) {
            existing.id
          } else {
            val nextOrder = (dao.getAllCitiesOnce().maxOfOrNull { it.sortOrder } ?: 0) + 1
            dao.insertCity(
              SavedCityEntity(
                name = name,
                adminArea = adminArea,
                country = country,
                latitude = latitude,
                longitude = longitude,
                isCurrentLocation = false,
                isSelected = false,
                sortOrder = nextOrder,
              )
            )
          }
        if (selectImmediately) {
          dao.selectOnlyCity(cityId)
        }
        refreshCityWeather(cityId)
        Result.success(cityId)
      } catch (e: Exception) {
        Result.failure(e)
      }
    }

  suspend fun deleteCity(cityId: Long) =
    withContext(Dispatchers.IO) {
      val wasSelected = dao.getCityById(cityId)?.isSelected == true
      dao.deleteCityById(cityId)
      if (wasSelected) {
        dao.getAllCitiesOnce().firstOrNull()?.let { dao.selectOnlyCity(it.id) }
      }
    }

  suspend fun selectCity(cityId: Long) =
    withContext(Dispatchers.IO) {
      dao.selectOnlyCity(cityId)
    }

  suspend fun cycleNextSelectedCity(): Long? =
    withContext(Dispatchers.IO) {
      val all = dao.getAllCitiesOnce()
      if (all.isEmpty()) return@withContext null
      val currentIndex = all.indexOfFirst { it.isSelected }
      val nextIndex = if (currentIndex == -1) 0 else (currentIndex + 1) % all.size
      val nextCity = all[nextIndex]
      dao.selectOnlyCity(nextCity.id)
      nextCity.id
    }

  suspend fun updateFromCurrentLocation(
    selectIfUpdated: Boolean = true,
    refreshWeather: Boolean = true,
  ): Result<Boolean> =
    withContext(Dispatchers.IO) {
      val ipProvider = settingsStore.getSettingsOnce().ipLocationProvider
      val resolved = locationTracker.getHybridResolvedLocation(ipProvider = ipProvider)
        ?: return@withContext Result.success(false)
      applyResolvedCurrentLocation(
        resolved = resolved,
        selectIfUpdated = selectIfUpdated,
        refreshWeather = refreshWeather,
      )
    }

  /**
   * Updates the displayed current-location city row and weather snapshot without
   * writing IP fallback coordinates into persistent [LocationCache].
   */
  suspend fun applyResolvedCurrentLocation(
    resolved: com.example.data.location.ResolvedLocation,
    selectIfUpdated: Boolean = true,
    refreshWeather: Boolean = true,
  ): Result<Boolean> =
    withContext(Dispatchers.IO) {
      val existingLoc = dao.getCurrentLocationCity()
      val locId =
        if (existingLoc != null) {
          dao.updateCity(
            existingLoc.copy(
              name = resolved.cityName,
              adminArea = resolved.adminArea,
              country = resolved.country,
              latitude = resolved.latitude,
              longitude = resolved.longitude,
            )
          )
          existingLoc.id
        } else {
          dao.insertCity(
            SavedCityEntity(
              name = resolved.cityName,
              adminArea = resolved.adminArea,
              country = resolved.country,
              latitude = resolved.latitude,
              longitude = resolved.longitude,
              isCurrentLocation = true,
              isSelected = selectIfUpdated,
              sortOrder = -1,
            )
          )
        }
      if (selectIfUpdated) {
        dao.selectOnlyCity(locId)
      }
      if (refreshWeather) {
        refreshCityWeather(locId)
      }
      Result.success(true)
    }

  suspend fun refreshCityWeather(cityId: Long): Result<CityWeatherSnapshot?> =
    withContext(Dispatchers.IO) {
      val entity = dao.getCityById(cityId) ?: return@withContext Result.success(null)
      val provider = settingsStore.getSettingsOnce().weatherProvider
      try {
        val unified = fetchUnifiedFromProvider(provider, entity.latitude, entity.longitude)
        val json = unifiedAdapter.toJson(unified)
        val now = System.currentTimeMillis()
        dao.updateWeatherCache(entity.id, json, now)
        val updatedEntity = entity.copy(cachedWeatherJson = json, lastUpdatedMillis = now)
        Result.success(entityToSnapshot(updatedEntity))
      } catch (e: Exception) {
        Result.failure(e)
      }
    }

  suspend fun refreshAllCities(): Result<Unit> =
    withContext(Dispatchers.IO) {
      val cities = dao.getAllCitiesOnce()
      val provider = settingsStore.getSettingsOnce().weatherProvider
      var lastError: Exception? = null
      for (city in cities) {
        try {
          val unified = fetchUnifiedFromProvider(provider, city.latitude, city.longitude)
          val json = unifiedAdapter.toJson(unified)
          dao.updateWeatherCache(city.id, json, System.currentTimeMillis())
        } catch (e: Exception) {
          lastError = e
        }
      }
      if (cities.isNotEmpty() && lastError != null) {
        Result.failure(lastError)
      } else {
        Result.success(Unit)
      }
    }

  suspend fun getSelectedSnapshotOnce(): CityWeatherSnapshot? =
    withContext(Dispatchers.IO) {
      val selected = dao.getSelectedCity() ?: dao.getAllCitiesOnce().firstOrNull()
      selected?.let { entityToSnapshot(it) }
    }

  private suspend fun fetchUnifiedFromProvider(
    provider: WeatherProviderType,
    latitude: Double,
    longitude: Double,
  ): UnifiedWeatherCache = coroutineScope {
    val primaryDeferred = async {
      when (provider) {
        WeatherProviderType.OPEN_METEO -> fetchOpenMeteo(latitude, longitude)
        WeatherProviderType.MET_NORWAY -> fetchMetNorway(latitude, longitude)
        WeatherProviderType.WTTR_IN -> fetchWttrIn(latitude, longitude)
      }
    }
    // Cross-validate & ensemble-blend hourly and 7-day forecasts with an independent model
    val secondaryDeferred = async {
      try {
        when (provider) {
          WeatherProviderType.OPEN_METEO -> fetchMetNorway(latitude, longitude)
          WeatherProviderType.MET_NORWAY -> fetchOpenMeteo(latitude, longitude)
          WeatherProviderType.WTTR_IN -> fetchOpenMeteo(latitude, longitude)
        }
      } catch (_: Exception) {
        null
      }
    }
    val aqiDeferred = async {
      try {
        NetworkModule.airQualityApi.getAirQuality(latitude = latitude, longitude = longitude).current
      } catch (_: Exception) {
        null
      }
    }
    val primary = primaryDeferred.await()
    val secondary = secondaryDeferred.await()
    val aqi = aqiDeferred.await()
    val blended = WeatherAccuracyBlender.blendForecasts(primary, secondary)
    val withMetar = enrichWithLiveMetar(blended, latitude, longitude)
    if (aqi != null) {
      withMetar.copy(
        airQualityIndex = aqi.europeanAqi,
        pm25 = aqi.pm25,
        pm10 = aqi.pm10,
      )
    } else {
      withMetar
    }
  }

  /**
   * Blends live physical airport station weather (NOAA METAR) into current conditions and decays
   * the temperature bias across the first 6 upcoming hours plus today's min/max bounds.
   */
  private suspend fun enrichWithLiveMetar(
    base: UnifiedWeatherCache,
    lat: Double,
    lon: Double,
  ): UnifiedWeatherCache {
    val bbox = String.format(Locale.US, "%.3f,%.3f,%.3f,%.3f", lat - 0.35, lon - 0.35, lat + 0.35, lon + 0.35)
    val obs =
      try {
        NetworkModule.metarApi.getMetarsInBbox(bbox = bbox)
      } catch (_: Exception) {
        return base
      }
    val best = GeoAndMetarUtils.selectBestMetar(obs, lat, lon) ?: return base
    return WeatherAccuracyBlender.applyMetarBiasCorrection(base, best)
  }

  private suspend fun fetchOpenMeteo(lat: Double, lon: Double): UnifiedWeatherCache {
    val resp = NetworkModule.weatherApi.getForecast(latitude = lat, longitude = lon)
    return normalizeOpenMeteo(resp)
  }

  private suspend fun fetchMetNorway(lat: Double, lon: Double): UnifiedWeatherCache {
    val resp = NetworkModule.metNorwayApi.getForecast(latitude = lat, longitude = lon)
    return normalizeMetNorway(resp)
  }

  private suspend fun fetchWttrIn(lat: Double, lon: Double): UnifiedWeatherCache {
    val coords = String.format(Locale.US, "%.4f,%.4f", lat, lon)
    val resp = NetworkModule.wttrApi.getForecast(coords = coords)
    return normalizeWttr(resp)
  }

  private fun normalizeOpenMeteo(resp: OpenMeteoForecastResponse): UnifiedWeatherCache {
    val cur = resp.current
    val daily = resp.daily
    val hourly = resp.hourly

    val dailyList =
      if (daily != null) {
        daily.time.indices.map { idx ->
          UnifiedDailyCache(
            dateIso = daily.time.getOrElse(idx) { "" },
            weatherCode = daily.weatherCode.getOrElse(idx) { 1 },
            tempMaxC = daily.temperature2mMax.getOrElse(idx) { 0.0 },
            tempMinC = daily.temperature2mMin.getOrElse(idx) { 0.0 },
            precipProbPercent = daily.precipitationProbabilityMax.getOrElse(idx) { 0 } ?: 0,
            uvIndexMax = daily.uvIndexMax.getOrElse(idx) { null },
            windSpeedMaxKmh = daily.windSpeed10mMax.getOrElse(idx) { null },
            precipSumMm = daily.precipitationSum.getOrElse(idx) { null },
          )
        }
      } else {
        emptyList()
      }

    val hourlyList =
      if (hourly != null) {
        hourly.time.indices.take(24).map { idx ->
          val iso = hourly.time.getOrElse(idx) { "" }
          val hourLabel = if (iso.length >= 16) iso.substring(11, 16) else iso
          UnifiedHourlyCache(
            timeIso = iso,
            hourLabel = hourLabel,
            weatherCode = hourly.weatherCode.getOrElse(idx) { 1 },
            tempC = hourly.temperature2m.getOrElse(idx) { 0.0 },
            precipProbPercent = hourly.precipitationProbability.getOrElse(idx) { 0 } ?: 0,
            isDay = hourly.isDay.getOrElse(idx) { 1 } == 1,
            apparentTempC = hourly.apparentTemperature.getOrElse(idx) { null },
            humidityPercent = hourly.relativeHumidity2m.getOrElse(idx) { null },
            windSpeedKmh = hourly.windSpeed10m.getOrElse(idx) { null },
            pressureHpa = hourly.pressureMsl.getOrElse(idx) { null },
          )
        }
      } else {
        emptyList()
      }

    val rawCode = cur?.weatherCode ?: 1
    val livePrecip = cur?.precipitationMm ?: 0.0
    val reconciledCode =
      if (rawCode < 51 && livePrecip >= 0.1) {
        if (livePrecip >= 4.0) 65 else if (livePrecip >= 0.5) 61 else 51
      } else {
        rawCode
      }
    val visibilityKm = hourly?.visibility?.firstOrNull()?.let { it / 1000.0 }

    return UnifiedWeatherCache(
      providerId = WeatherProviderType.OPEN_METEO.id,
      providerName = WeatherProviderType.OPEN_METEO.displayName,
      utcOffsetSeconds = resp.utcOffsetSeconds,
      timezone = resp.timezone,
      currentTempC = cur?.temperature2m ?: 0.0,
      apparentTempC = cur?.apparentTemperature ?: 0.0,
      humidityPercent = cur?.relativeHumidity2m ?: 0,
      windSpeedKmh = cur?.windSpeed10m ?: 0.0,
      weatherCode = reconciledCode,
      isDay = (cur?.isDay ?: 1) == 1,
      sunriseIso = daily?.sunrise?.firstOrNull(),
      sunsetIso = daily?.sunset?.firstOrNull(),
      daily = dailyList,
      hourly = hourlyList,
      windDirectionDeg = cur?.windDirection10m,
      uvIndex = cur?.uvIndex,
      pressureHpa = cur?.pressureMsl,
      visibilityKm = visibilityKm,
      windGustKmh = cur?.windGusts10m,
    )
  }

  private fun normalizeMetNorway(resp: MetNorwayResponse): UnifiedWeatherCache {
    val series = resp.properties?.timeseries.orEmpty()
    val first = series.firstOrNull()
    val firstInstant = first?.data?.instant?.details
    val firstSymbol =
      first?.data?.next1Hours?.summary?.symbolCode
        ?: first?.data?.next6Hours?.summary?.symbolCode
    val (curCode, curIsDay) = WeatherCondition.fromMetSymbol(firstSymbol)

    val tzOffset = TimeZone.getDefault().rawOffset / 1000
    val isoParser = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
      timeZone = TimeZone.getTimeZone("UTC")
    }
    val localHourFmt = SimpleDateFormat("HH:mm", Locale.forLanguageTag("tr-TR"))
    val localDateFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    val hourlyList =
      series.take(24).map { entry ->
        val date = try {
          isoParser.parse(entry.time)
        } catch (_: Exception) {
          null
        }
        val sym =
          entry.data?.next1Hours?.summary?.symbolCode
            ?: entry.data?.next6Hours?.summary?.symbolCode
        val (code, isDay) = WeatherCondition.fromMetSymbol(sym)
        val precipMm =
          entry.data?.next1Hours?.details?.precipitationAmount
            ?: entry.data?.next6Hours?.details?.precipitationAmount
            ?: 0.0
        val prob = if (precipMm > 0.1) (precipMm * 30).roundToInt().coerceIn(20, 95) else 0
        UnifiedHourlyCache(
          timeIso = entry.time,
          hourLabel = date?.let { localHourFmt.format(it) } ?: "--:--",
          weatherCode = code,
          tempC = entry.data?.instant?.details?.airTemperature ?: 0.0,
          precipProbPercent = prob,
          isDay = isDay,
        )
      }

    // Aggregate timeseries into daily min/max + representative midday symbol
    val groupedByDay =
      series.groupBy { entry ->
        val d = try {
          isoParser.parse(entry.time)
        } catch (_: Exception) {
          null
        }
        d?.let { localDateFmt.format(it) } ?: entry.time.take(10)
      }

    val dailyList =
      groupedByDay.entries.take(7).map { (dateIso, entries) ->
        val temps = entries.mapNotNull { it.data?.instant?.details?.airTemperature }
        val maxT = temps.maxOrNull() ?: 0.0
        val minT = temps.minOrNull() ?: 0.0
        val midEntry =
          entries.minByOrNull { entry ->
            val d = try { isoParser.parse(entry.time) } catch (_: Exception) { null }
            val h = d?.let { localHourFmt.format(it).take(2).toIntOrNull() } ?: 12
            kotlin.math.abs(h - 13)
          } ?: entries[entries.size / 2]
        val sym =
          midEntry.data?.next6Hours?.summary?.symbolCode
            ?: midEntry.data?.next1Hours?.summary?.symbolCode
        val (code, _) = WeatherCondition.fromMetSymbol(sym)
        val maxPrecip =
          entries.maxOfOrNull {
            it.data?.next1Hours?.details?.precipitationAmount
              ?: it.data?.next6Hours?.details?.precipitationAmount
              ?: 0.0
          } ?: 0.0
        val prob = if (maxPrecip > 0.1) (maxPrecip * 30).roundToInt().coerceIn(20, 95) else 0
        UnifiedDailyCache(
          dateIso = dateIso,
          weatherCode = code,
          tempMaxC = maxT,
          tempMinC = minT,
          precipProbPercent = prob,
        )
      }

    val temp = firstInstant?.airTemperature ?: 0.0
    val windKmh = (firstInstant?.windSpeedMs ?: 0.0) * 3.6
    return UnifiedWeatherCache(
      providerId = WeatherProviderType.MET_NORWAY.id,
      providerName = WeatherProviderType.MET_NORWAY.displayName,
      utcOffsetSeconds = tzOffset,
      timezone = TimeZone.getDefault().id,
      currentTempC = temp,
      apparentTempC = temp,
      humidityPercent = firstInstant?.relativeHumidity?.roundToInt() ?: 0,
      windSpeedKmh = windKmh,
      weatherCode = curCode,
      isDay = curIsDay,
      daily = dailyList,
      hourly = hourlyList,
      windDirectionDeg = firstInstant?.windFromDirection?.roundToInt(),
      uvIndex = firstInstant?.uvIndexClearSky,
    )
  }

  private fun normalizeWttr(resp: WttrResponse): UnifiedWeatherCache {
    val cur = resp.currentCondition.firstOrNull()
    val tzOffset = TimeZone.getDefault().rawOffset / 1000
    val calHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    val isDayNow = calHour in 6..19

    val dailyList =
      resp.weather.take(7).map { day ->
        val midSlot = day.hourly.getOrNull(day.hourly.size / 2)
        val maxRain = day.hourly.maxOfOrNull { it.chanceOfRain?.toIntOrNull() ?: 0 } ?: 0
        UnifiedDailyCache(
          dateIso = day.date.orEmpty(),
          weatherCode = WeatherCondition.fromWttrCode(midSlot?.weatherCode),
          tempMaxC = day.maxtempC?.toDoubleOrNull() ?: 0.0,
          tempMinC = day.mintempC?.toDoubleOrNull() ?: 0.0,
          precipProbPercent = maxRain,
        )
      }

    // Flatten 3-hourly entries across available days starting from the current local hour
    val currentDateStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Calendar.getInstance().time)
    val allSlots =
      resp.weather.flatMap { day ->
        day.hourly.map { slot ->
          val rawTime = slot.time?.toIntOrNull() ?: 0
          val hh = (rawTime / 100).coerceIn(0, 23)
          val label = String.format(Locale.US, "%02d:00", hh)
          val iso = "${day.date}T$label"
          Triple(day.date.orEmpty(), hh, UnifiedHourlyCache(
            timeIso = iso,
            hourLabel = label,
            weatherCode = WeatherCondition.fromWttrCode(slot.weatherCode),
            tempC = slot.tempC?.toDoubleOrNull() ?: 0.0,
            precipProbPercent = slot.chanceOfRain?.toIntOrNull() ?: 0,
            isDay = hh in 6..19,
          ))
        }
      }
    val upcomingSlots =
      allSlots.filter { (dStr, hh, _) ->
        dStr > currentDateStr || (dStr == currentDateStr && hh >= calHour)
      }
    val hourlyList = (if (upcomingSlots.isNotEmpty()) upcomingSlots else allSlots).map { it.third }.take(24)

    return UnifiedWeatherCache(
      providerId = WeatherProviderType.WTTR_IN.id,
      providerName = WeatherProviderType.WTTR_IN.displayName,
      utcOffsetSeconds = tzOffset,
      timezone = TimeZone.getDefault().id,
      currentTempC = cur?.tempC?.toDoubleOrNull() ?: 0.0,
      apparentTempC = cur?.feelsLikeC?.toDoubleOrNull() ?: 0.0,
      humidityPercent = cur?.humidity?.toIntOrNull() ?: 0,
      windSpeedKmh = cur?.windspeedKmph?.toDoubleOrNull() ?: 0.0,
      weatherCode = WeatherCondition.fromWttrCode(cur?.weatherCode),
      isDay = isDayNow,
      daily = dailyList,
      hourly = hourlyList,
      windDirectionDeg = cur?.winddirDegree?.toIntOrNull(),
      uvIndex = cur?.uvIndex?.toDoubleOrNull(),
    )
  }

  private fun entityToSnapshot(entity: SavedCityEntity): CityWeatherSnapshot? {
    val raw = entity.cachedWeatherJson
    val unified: UnifiedWeatherCache? =
      if (!raw.isNullOrBlank()) {
        try {
          val u = unifiedAdapter.fromJson(raw)
          if (u != null && u.providerId.isNotBlank()) u else null
        } catch (_: Exception) {
          null
        } ?: try {
          legacyOpenMeteoAdapter.fromJson(raw)?.let { normalizeOpenMeteo(it) }
        } catch (_: Exception) {
          null
        }
      } else {
        null
      }

    val dailyList =
      unified?.daily.orEmpty().mapIndexed { idx, d ->
        val (shortDay, fullDay) = formatTurkishDayNames(d.dateIso, idx)
        DailyForecast(
          dateIso = d.dateIso,
          dayShortTr = shortDay,
          dayFullTr = fullDay,
          weatherCode = d.weatherCode,
          tempMaxC = d.tempMaxC,
          tempMinC = d.tempMinC,
          precipProbPercent = d.precipProbPercent,
          uvIndexMax = d.uvIndexMax,
          windSpeedMaxKmh = d.windSpeedMaxKmh,
          precipSumMm = d.precipSumMm,
        )
      }

    val hourlyList =
      unified?.hourly.orEmpty().map { h ->
        HourlyForecast(
          timeIso = h.timeIso,
          hourLabel = h.hourLabel,
          weatherCode = h.weatherCode,
          tempC = h.tempC,
          precipProbPercent = h.precipProbPercent,
          isDay = h.isDay,
          apparentTempC = h.apparentTempC,
          humidityPercent = h.humidityPercent,
          windSpeedKmh = h.windSpeedKmh,
          pressureHpa = h.pressureHpa,
        )
      }

    return CityWeatherSnapshot(
      cityId = entity.id,
      name = entity.name,
      adminArea = entity.adminArea,
      country = entity.country,
      latitude = entity.latitude,
      longitude = entity.longitude,
      isCurrentLocation = entity.isCurrentLocation,
      isSelected = entity.isSelected,
      currentTempC = unified?.currentTempC ?: 0.0,
      apparentTempC = unified?.apparentTempC ?: 0.0,
      humidityPercent = unified?.humidityPercent ?: 0,
      windSpeedKmh = unified?.windSpeedKmh ?: 0.0,
      weatherCode = unified?.weatherCode ?: 1,
      isDay = unified?.isDay ?: true,
      sunriseIso = unified?.sunriseIso,
      sunsetIso = unified?.sunsetIso,
      utcOffsetSeconds = unified?.utcOffsetSeconds ?: 10800,
      timezone = unified?.timezone ?: "Europe/Istanbul",
      providerName = unified?.providerName ?: WeatherProviderType.OPEN_METEO.displayName,
      dailyForecasts = dailyList,
      hourlyForecasts = hourlyList,
      updatedAtMillis = entity.lastUpdatedMillis,
      windDirectionDeg = unified?.windDirectionDeg,
      uvIndex = unified?.uvIndex,
      airQualityIndex = unified?.airQualityIndex,
      pm25 = unified?.pm25,
      pm10 = unified?.pm10,
      pressureHpa = unified?.pressureHpa,
      visibilityKm = unified?.visibilityKm,
      windGustKmh = unified?.windGustKmh,
    )
  }

  suspend fun reorderCities(orderedIds: List<Long>) =
    withContext(Dispatchers.IO) {
      dao.updateCityOrders(orderedIds)
    }

  suspend fun selectNextCity(): CityWeatherSnapshot? =
    withContext(Dispatchers.IO) {
      val list = dao.getAllCitiesOnce()
      if (list.size <= 1) return@withContext list.firstOrNull()?.let { entityToSnapshot(it) }
      val curIdx = list.indexOfFirst { it.isSelected }.coerceAtLeast(0)
      val next = list[(curIdx + 1) % list.size]
      dao.selectOnlyCity(next.id)
      entityToSnapshot(next.copy(isSelected = true))
    }

  private fun formatTurkishDayNames(dateIso: String, index: Int): Pair<String, String> {
    if (index == 0) return "Bugün" to "Bugün"
    return try {
      val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
      val date = parser.parse(dateIso) ?: return "---" to dateIso
      val trLocale = Locale.forLanguageTag("tr-TR")
      val shortFmt = SimpleDateFormat("EEE", trLocale)
      val fullFmt = SimpleDateFormat("EEEE", trLocale)
      val short = shortFmt.format(date).replaceFirstChar { it.titlecase(trLocale) }
      val full = fullFmt.format(date).replaceFirstChar { it.titlecase(trLocale) }
      short to full
    } catch (_: Exception) {
      "---" to dateIso
    }
  }
}
