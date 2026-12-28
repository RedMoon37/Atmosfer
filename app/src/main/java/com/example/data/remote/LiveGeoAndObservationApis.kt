package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Query

// --- OpenStreetMap Nominatim Reverse Geocoding (Free, zero API key, Turkish mahalle support) ---
interface NominatimReverseApi {
  @GET("reverse")
  suspend fun reverseGeocode(
    @Query("lat") latitude: Double,
    @Query("lon") longitude: Double,
    @Query("format") format: String = "jsonv2",
    @Query("zoom") zoom: Int = 18,
    @Query("addressdetails") addressDetails: Int = 1,
    @Query("accept-language") language: String = "tr",
    @Header("User-Agent") userAgent: String = "AtmosferWeatherLiveWallpaper/1.0 contact@atmosfer.app",
  ): NominatimReverseResponse
}

@JsonClass(generateAdapter = true)
data class NominatimReverseResponse(
  @Json(name = "display_name") val displayName: String? = null,
  @Json(name = "address") val address: NominatimAddressDto? = null,
)

@JsonClass(generateAdapter = true)
data class NominatimAddressDto(
  @Json(name = "neighbourhood") val neighbourhood: String? = null,
  @Json(name = "quarter") val quarter: String? = null,
  @Json(name = "suburb") val suburb: String? = null,
  @Json(name = "village") val village: String? = null,
  @Json(name = "town") val town: String? = null,
  @Json(name = "city_district") val cityDistrict: String? = null,
  @Json(name = "county") val county: String? = null,
  @Json(name = "district") val district: String? = null,
  @Json(name = "city") val city: String? = null,
  @Json(name = "state") val state: String? = null,
  @Json(name = "province") val province: String? = null,
  @Json(name = "country") val country: String? = null,
)

// --- NOAA AviationWeather Center METAR Live Station Observations (Free, zero API key) ---
interface AviationMetarApi {
  @GET("api/data/metar")
  suspend fun getMetarsInBbox(
    @Query("bbox") bbox: String,
    @Query("format") format: String = "json",
    @Query("hours") hours: Int = 2,
    @Header("User-Agent") userAgent: String = "AtmosferWeatherLiveWallpaper/1.0 contact@atmosfer.app",
  ): List<MetarObservationDto>
}

@JsonClass(generateAdapter = true)
data class MetarObservationDto(
  @Json(name = "icaoId") val icaoId: String? = null,
  @Json(name = "obsTime") val obsTimeEpochSec: Long? = null,
  @Json(name = "lat") val lat: Double? = null,
  @Json(name = "lon") val lon: Double? = null,
  @Json(name = "temp") val tempC: Double? = null,
  @Json(name = "dewp") val dewPointC: Double? = null,
  @Json(name = "wdir") val windDirRaw: Any? = null,
  @Json(name = "wspd") val windSpeedKt: Double? = null,
  @Json(name = "wxString") val wxString: String? = null,
  @Json(name = "clouds") val clouds: List<MetarCloudLayerDto>? = null,
)

@JsonClass(generateAdapter = true)
data class MetarCloudLayerDto(
  @Json(name = "cover") val cover: String? = null,
  @Json(name = "base") val baseFeet: Int? = null,
)

data class LiveMetarReading(
  val icaoId: String,
  val distanceKm: Double,
  val obsTimeEpochSec: Long,
  val tempC: Double,
  val humidityPercent: Int?,
  val windSpeedKmh: Double?,
  val windDirectionDeg: Int?,
  val weatherCode: Int?,
)

object GeoAndMetarUtils {

  private val mahalleRegex = Regex("""([A-Za-zÇĞİÖŞÜçğıöşü0-9\s\-']+?)\s+(?:Mahallesi|Mah\.|Mh\.)""", RegexOption.IGNORE_CASE)

  /**
   * Shortens verbose Turkish neighborhood suffixes cleanly for compact HUD display
   * (e.g. "Fener Mahallesi" -> "Fener Mah.").
   */
  fun formatCompactTurkishLocality(raw: String?): String {
    val trimmed = raw?.trim().orEmpty()
    if (trimmed.isEmpty()) return ""
    return trimmed
      .replace(Regex("""\s+Mahallesi$""", RegexOption.IGNORE_CASE), " Mah.")
      .replace(Regex("""\s+Mh\.$""", RegexOption.IGNORE_CASE), " Mah.")
      .replace(Regex("""\s+Köyü$""", RegexOption.IGNORE_CASE), " Köyü")
      .trim()
  }

  /**
   * Extracts a Turkish neighborhood (mahalle) from an Android Geocoder addressLine(0)
   * when subLocality is null on some devices/OEM backends.
   */
  fun extractMahalleFromAddressLine(addressLine: String?): String? {
    if (addressLine.isNullOrBlank()) return null
    val parts = addressLine.split(',')
    for (part in parts) {
      val clean = part.trim()
      if (clean.contains("Mahallesi", ignoreCase = true) ||
        clean.endsWith(" Mah.", ignoreCase = true) ||
        clean.endsWith(" Mh.", ignoreCase = true)
      ) {
        return formatCompactTurkishLocality(clean)
      }
      val m = mahalleRegex.find(clean)
      if (m != null) {
        return formatCompactTurkishLocality(m.value)
      }
    }
    return null
  }

  fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val r = 6371.0
    val dLat = Math.toRadians(lat2 - lat1)
    val dLon = Math.toRadians(lon2 - lon1)
    val a =
      sin(dLat / 2.0) * sin(dLat / 2.0) +
        cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
        sin(dLon / 2.0) * sin(dLon / 2.0)
    return 2.0 * r * atan2(sqrt(a), sqrt(1.0 - a))
  }

  /** Computes relative humidity (%) from ambient temp and dew point using Magnus approximation. */
  fun computeRelativeHumidity(tempC: Double, dewPointC: Double): Int {
    val a = 17.625
    val b = 243.04
    val sat = exp((a * tempC) / (b + tempC))
    val act = exp((a * dewPointC) / (b + dewPointC))
    return ((act / sat) * 100.0).roundToInt().coerceIn(5, 100)
  }

  /**
   * Maps METAR present weather string (wxString) and cloud cover layers into a WMO code
   * compatible with Atmosfer's WeatherCondition enum.
   */
  fun decodeMetarWeatherCode(wxString: String?, clouds: List<MetarCloudLayerDto>?): Int? {
    val wx = wxString.orEmpty().uppercase(Locale.US).trim()
    if (wx.isNotEmpty()) {
      return when {
        wx.contains("TS") -> 95
        wx.contains("SN") || wx.contains("SG") || wx.contains("GS") || wx.contains("GR") -> 73
        wx.contains("RASN") || wx.contains("SNRA") -> 73
        wx.contains("+RA") || wx.contains("+SHRA") -> 65
        wx.contains("RA") || wx.contains("SH") -> 61
        wx.contains("DZ") -> 51
        wx.contains("FG") || wx.contains("BR") || wx.contains("HZ") -> 45
        else -> null
      }
    }
    val layers = clouds.orEmpty()
    if (layers.isEmpty()) return null
    val covers = layers.mapNotNull { it.cover?.uppercase(Locale.US)?.trim() }
    return when {
      covers.any { it == "OVC" } -> 3
      covers.any { it == "BKN" } -> 2
      covers.any { it == "SCT" || it == "FEW" } -> 1
      covers.any { it in setOf("CLR", "SKC", "CAVOK", "NSC", "NCD") } -> 0
      else -> null
    }
  }

  /**
   * Selects the closest fresh METAR station observation within maxDistanceKm and maxAgeMinutes.
   */
  fun selectBestMetar(
    observations: List<MetarObservationDto>,
    targetLat: Double,
    targetLon: Double,
    nowEpochSec: Long = System.currentTimeMillis() / 1000L,
    maxDistanceKm: Double = 35.0,
    maxAgeMinutes: Long = 90L,
  ): LiveMetarReading? {
    return observations
      .mapNotNull { dto ->
        val icao = dto.icaoId?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
        val obsLat = dto.lat ?: return@mapNotNull null
        val obsLon = dto.lon ?: return@mapNotNull null
        val obsTime = dto.obsTimeEpochSec ?: return@mapNotNull null
        val temp = dto.tempC ?: return@mapNotNull null
        val ageMinutes = (nowEpochSec - obsTime) / 60L
        if (ageMinutes > maxAgeMinutes || ageMinutes < -10L) return@mapNotNull null
        val dist = haversineKm(targetLat, targetLon, obsLat, obsLon)
        if (dist > maxDistanceKm) return@mapNotNull null

        val windDir =
          when (val raw = dto.windDirRaw) {
            is Number -> raw.toInt().takeIf { it in 0..360 }
            is String -> raw.toIntOrNull()?.takeIf { it in 0..360 }
            else -> null
          }
        val windKmh = dto.windSpeedKt?.takeIf { it >= 0.0 }?.times(1.852)
        val humidity = dto.dewPointC?.let { computeRelativeHumidity(temp, it) }
        val wmo = decodeMetarWeatherCode(dto.wxString, dto.clouds)

        LiveMetarReading(
          icaoId = icao,
          distanceKm = dist,
          obsTimeEpochSec = obsTime,
          tempC = temp,
          humidityPercent = humidity,
          windSpeedKmh = windKmh,
          windDirectionDeg = windDir,
          weatherCode = wmo,
        )
      }
      .minWithOrNull(compareBy<LiveMetarReading> { it.distanceKm }.thenByDescending { it.obsTimeEpochSec })
  }

  /** Builds a Nominatim display pair: (compactPrimaryName, districtAndProvinceSubtitle). */
  fun formatNominatimLocation(response: NominatimReverseResponse?): Pair<String, String>? {
    val addr = response?.address ?: return null
    val mahalleRaw =
      addr.neighbourhood?.takeIf { it.isNotBlank() }
        ?: addr.quarter?.takeIf { it.isNotBlank() }
        ?: addr.suburb?.takeIf { it.isNotBlank() }
        ?: addr.village?.takeIf { it.isNotBlank() }
    val ilceRaw =
      addr.town?.takeIf { it.isNotBlank() }
        ?: addr.county?.takeIf { it.isNotBlank() }
        ?: addr.cityDistrict?.takeIf { it.isNotBlank() }
        ?: addr.district?.takeIf { it.isNotBlank() }
    val ilRaw =
      addr.province?.takeIf { it.isNotBlank() }
        ?: addr.state?.takeIf { it.isNotBlank() }
        ?: addr.city?.takeIf { it.isNotBlank() }

    val primary =
      formatCompactTurkishLocality(mahalleRaw)
        .ifBlank { ilceRaw.orEmpty().trim() }
        .ifBlank { ilRaw.orEmpty().trim() }
    if (primary.isBlank()) return null

    val subtitleParts = buildList {
      val ilce = ilceRaw?.trim().orEmpty()
      val il = ilRaw?.trim().orEmpty()
      if (ilce.isNotEmpty() && !ilce.equals(primary, ignoreCase = true)) add(ilce)
      if (il.isNotEmpty() && !il.equals(primary, ignoreCase = true) && !il.equals(ilce, ignoreCase = true)) add(il)
    }
    return primary to subtitleParts.joinToString(", ")
  }
}
