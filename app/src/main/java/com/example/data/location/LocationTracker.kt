package com.example.data.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.data.model.IpLocationProvider
import com.example.data.remote.GeoAndMetarUtils
import com.example.data.remote.NetworkModule
import com.google.android.gms.location.CurrentLocationRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

data class ResolvedLocation(
  val latitude: Double,
  val longitude: Double,
  val cityName: String,
  val adminArea: String,
  val country: String,
  val source: String = "gps", // "gps", "cache", or "ip"
)

/**
 * Overwrite-only local cache holding strictly the latest valid GPS location record.
 * IP-based fallback estimates are intentionally NEVER persisted here.
 */
object LocationCache {
  private const val PREFS = "atmosfer_last_location"
  private const val KEY_LAT = "lat"
  private const val KEY_LON = "lon"
  private const val KEY_CITY = "city"
  private const val KEY_ADMIN = "admin"
  private const val KEY_COUNTRY = "country"
  private const val KEY_SOURCE = "source"
  private const val KEY_UPDATED_MS = "updated_ms"

  fun save(context: Context, loc: ResolvedLocation) {
    // Never write IP-derived fallback estimates to persistent cache
    if (loc.source.equals("ip", ignoreCase = true)) return
    if (loc.latitude !in -90.0..90.0 || loc.longitude !in -180.0..180.0) return
    if (loc.cityName.isBlank() || loc.cityName == "Mevcut Konum") return
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
      .edit()
      .clear()
      .putString(KEY_LAT, loc.latitude.toString())
      .putString(KEY_LON, loc.longitude.toString())
      .putString(KEY_CITY, loc.cityName.take(64))
      .putString(KEY_ADMIN, loc.adminArea.take(96))
      .putString(KEY_COUNTRY, loc.country.take(48))
      .putString(KEY_SOURCE, loc.source.take(16))
      .putLong(KEY_UPDATED_MS, System.currentTimeMillis())
      .apply()
  }

  fun load(context: Context): ResolvedLocation? {
    val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    val storedSource = prefs.getString(KEY_SOURCE, null).orEmpty()
    // Purge legacy IP entries written by older app versions so they never stick
    if (storedSource.equals("ip", ignoreCase = true)) {
      clear(context)
      return null
    }
    val lat = prefs.getString(KEY_LAT, null)?.toDoubleOrNull() ?: return null
    val lon = prefs.getString(KEY_LON, null)?.toDoubleOrNull() ?: return null
    val city = prefs.getString(KEY_CITY, null)?.takeIf { it.isNotBlank() } ?: return null
    if (lat !in -90.0..90.0 || lon !in -180.0..180.0) return null
    return ResolvedLocation(
      latitude = lat,
      longitude = lon,
      cityName = city,
      adminArea = prefs.getString(KEY_ADMIN, "").orEmpty(),
      country = prefs.getString(KEY_COUNTRY, "Türkiye").orEmpty(),
      source = "cache",
    )
  }

  fun clear(context: Context) {
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
  }
}

class LocationTracker(private val context: Context) {
  private val fusedClient by lazy { LocationServices.getFusedLocationProviderClient(context) }

  // Respect OpenStreetMap Nominatim 1 req/sec & caching policy
  @Volatile private var cachedGeoLat: Double = Double.NaN
  @Volatile private var cachedGeoLon: Double = Double.NaN
  @Volatile private var cachedGeoResult: Triple<String, String, String>? = null
  @Volatile private var lastNominatimRequestMs: Long = 0L

  fun hasLocationPermission(): Boolean {
    val coarse =
      ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED
    return coarse || hasFineLocationPermission()
  }

  fun hasFineLocationPermission(): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
      PackageManager.PERMISSION_GRANTED

  @SuppressLint("MissingPermission")
  suspend fun getCurrentResolvedLocation(): ResolvedLocation? {
    if (!hasLocationPermission()) return null

    val location =
      (if (hasFineLocationPermission()) fetchFreshLocation(Priority.PRIORITY_HIGH_ACCURACY) else null)
        ?: fetchFreshLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY)
        ?: fetchLastLocation()
        ?: return null

    val (name, admin, country) = reverseGeocodeNeighborhood(location.latitude, location.longitude)
    val resolved = ResolvedLocation(
      latitude = location.latitude,
      longitude = location.longitude,
      cityName = name,
      adminArea = admin,
      country = country,
      source = "gps",
    )
    LocationCache.save(context, resolved)
    return resolved
  }

  /**
   * 3-tier hybrid location resolver:
   * 1) Device GPS / Balanced Network Location (overwrites cache on success)
   * 2) Cached last valid GPS city/district/neighborhood (never IP)
   * 3) User-selected free HTTPS IP geolocation fallback (never persisted to cache)
   */
  suspend fun getHybridResolvedLocation(
    ipProvider: IpLocationProvider = IpLocationProvider.AUTO,
  ): ResolvedLocation? {
    val gps = getCurrentResolvedLocation()
    if (gps != null) return gps

    val cached = LocationCache.load(context)
    if (cached != null) return cached

    if (ipProvider == IpLocationProvider.OFF) return null
    return fetchIpFallbackLocation(ipProvider)
  }

  /** Tests a specific IP geolocation provider directly without touching persistent cache. */
  suspend fun testIpProvider(provider: IpLocationProvider): ResolvedLocation? =
    fetchIpFallbackLocation(provider)

  private suspend fun fetchIpFallbackLocation(provider: IpLocationProvider): ResolvedLocation? =
    withContext(Dispatchers.IO) {
      if (provider == IpLocationProvider.OFF) return@withContext null
      val candidates =
        if (provider == IpLocationProvider.AUTO) IpLocationProvider.autoOrder
        else listOf(provider)
      for (candidate in candidates) {
        val url = candidate.endpointUrl ?: continue
        val resolved = runCatching {
          val req = Request.Builder()
            .url(url)
            .header("User-Agent", "AtmosferWeather/1.0")
            .header("Accept", "application/json")
            .build()
          ipHttpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@use null
            val raw = resp.body?.string() ?: return@use null
            if (raw.length > 24_576) return@use null
            parseIpLocationJson(raw, candidate)
          }
        }.getOrNull()
        if (resolved != null) return@withContext resolved
      }
      null
    }

  @SuppressLint("MissingPermission")
  private suspend fun fetchFreshLocation(priority: Int): android.location.Location? =
    suspendCancellableCoroutine { cont ->
      val cts = CancellationTokenSource()
      cont.invokeOnCancellation { cts.cancel() }
      try {
        val request =
          CurrentLocationRequest.Builder()
            .setPriority(priority)
            .setMaxUpdateAgeMillis(30_000L)
            .setDurationMillis(8_000L)
            .build()
        fusedClient
          .getCurrentLocation(request, cts.token)
          .addOnSuccessListener { loc ->
            if (cont.isActive) cont.resume(loc)
          }
          .addOnFailureListener {
            if (cont.isActive) cont.resume(null)
          }
      } catch (_: SecurityException) {
        if (cont.isActive) cont.resume(null)
      } catch (_: Exception) {
        if (cont.isActive) cont.resume(null)
      }
    }

  @SuppressLint("MissingPermission")
  private suspend fun fetchLastLocation(): android.location.Location? =
    suspendCancellableCoroutine { cont ->
      try {
        fusedClient.lastLocation
          .addOnSuccessListener { loc ->
            if (cont.isActive) cont.resume(loc)
          }
          .addOnFailureListener {
            if (cont.isActive) cont.resume(null)
          }
      } catch (_: SecurityException) {
        if (cont.isActive) cont.resume(null)
      } catch (_: Exception) {
        if (cont.isActive) cont.resume(null)
      }
    }

  @Suppress("DEPRECATION")
  private suspend fun reverseGeocodeNeighborhood(
    latitude: Double,
    longitude: Double,
  ): Triple<String, String, String> =
    withContext(Dispatchers.IO) {
      val cached = cachedGeoResult
      if (cached != null && !cachedGeoLat.isNaN() &&
        GeoAndMetarUtils.haversineKm(cachedGeoLat, cachedGeoLon, latitude, longitude) < 0.15
      ) {
        return@withContext cached
      }

      var mahalle: String? = null
      var district: String? = null
      var province: String? = null
      var country = "Türkiye"

      // 1. Query Android Geocoder with multiple candidates to grab subLocality (mahalle)
      if (Geocoder.isPresent()) {
        try {
          val geocoder = Geocoder(context, Locale.forLanguageTag("tr-TR"))
          val addresses: List<Address> =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
              suspendCancellableCoroutine { cont ->
                geocoder.getFromLocation(latitude, longitude, 3) { list ->
                  if (cont.isActive) cont.resume(list)
                }
              }
            } else {
              geocoder.getFromLocation(latitude, longitude, 3).orEmpty()
            }

          for (addr in addresses) {
            if (mahalle.isNullOrBlank()) {
              mahalle =
                addr.subLocality?.takeIf { it.isNotBlank() }?.let {
                  GeoAndMetarUtils.formatCompactTurkishLocality(it)
                } ?: GeoAndMetarUtils.extractMahalleFromAddressLine(addr.getAddressLine(0))
            }
            if (district.isNullOrBlank()) {
              district =
                addr.subAdminArea?.takeIf { it.isNotBlank() }
                  ?: addr.locality?.takeIf { it.isNotBlank() }
            }
            if (province.isNullOrBlank()) {
              province = addr.adminArea?.takeIf { it.isNotBlank() }
            }
            if (!addr.countryName.isNullOrBlank()) {
              country = addr.countryName
            }
          }
        } catch (_: Exception) {
          // Fall back to OpenStreetMap Nominatim below
        }
      }

      // 2. If Android Geocoder missed the neighborhood (very common in Turkey), enrich via Nominatim
      val hasTrueNeighborhood =
        !mahalle.isNullOrBlank() &&
          !mahalle.equals(district, ignoreCase = true) &&
          !mahalle.equals(province, ignoreCase = true)

      if (!hasTrueNeighborhood) {
        val nowMs = System.currentTimeMillis()
        if (nowMs - lastNominatimRequestMs >= 1_100L) {
          lastNominatimRequestMs = nowMs
          try {
            val nom = NetworkModule.nominatimApi.reverseGeocode(latitude = latitude, longitude = longitude)
            val pair = GeoAndMetarUtils.formatNominatimLocation(nom)
            if (pair != null) {
              val (nomPrimary, nomAdmin) = pair
              val nomCountry = nom.address?.country?.takeIf { it.isNotBlank() } ?: country
              val result = Triple(nomPrimary, nomAdmin, nomCountry)
              cachedGeoLat = latitude
              cachedGeoLon = longitude
              cachedGeoResult = result
              return@withContext result
            }
          } catch (_: Exception) {
            // Keep Geocoder fallback
          }
        }
      }

      val primary =
        mahalle?.takeIf { it.isNotBlank() }
          ?: district?.takeIf { it.isNotBlank() }
          ?: province?.takeIf { it.isNotBlank() }
          ?: "Mevcut Konum"

      val adminParts = buildList {
        val d = district?.trim().orEmpty()
        val p = province?.trim().orEmpty()
        if (d.isNotEmpty() && !d.equals(primary, ignoreCase = true)) add(d)
        if (p.isNotEmpty() && !p.equals(primary, ignoreCase = true) && !p.equals(d, ignoreCase = true)) add(p)
      }
      val result = Triple(primary, adminParts.joinToString(", "), country)
      if (primary != "Mevcut Konum") {
        cachedGeoLat = latitude
        cachedGeoLon = longitude
        cachedGeoResult = result
      }
      result
    }

  companion object {
    private val ipHttpClient: OkHttpClient by lazy {
      OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()
    }

    /**
     * Parses JSON from any supported free HTTPS IP geolocation provider while strictly
     * validating error flags, coordinate bounds, and field lengths.
     */
    fun parseIpLocationJson(
      raw: String,
      provider: IpLocationProvider = IpLocationProvider.IPAPI_CO,
    ): ResolvedLocation? {
      return runCatching {
        val obj = JSONObject(raw)
        val lat: Double
        val lon: Double
        val city: String
        val region: String
        val country: String

        when (provider) {
          IpLocationProvider.IPWHO_IS -> {
            if (!obj.optBoolean("success", true)) return@runCatching null
            lat = obj.optDouble("latitude", Double.NaN)
            lon = obj.optDouble("longitude", Double.NaN)
            city = obj.optString("city").trim()
            region = obj.optString("region").trim()
            country = obj.optString("country").trim()
          }
          IpLocationProvider.IPINFO_IO -> {
            if (obj.has("bogon") && obj.optBoolean("bogon", false)) return@runCatching null
            val locParts = obj.optString("loc").split(",")
            if (locParts.size != 2) return@runCatching null
            lat = locParts[0].trim().toDoubleOrNull() ?: Double.NaN
            lon = locParts[1].trim().toDoubleOrNull() ?: Double.NaN
            city = obj.optString("city").trim()
            region = obj.optString("region").trim()
            country = obj.optString("country").trim()
          }
          IpLocationProvider.GEOJS_IO -> {
            lat = obj.optString("latitude").trim().toDoubleOrNull()
              ?: obj.optDouble("latitude", Double.NaN)
            lon = obj.optString("longitude").trim().toDoubleOrNull()
              ?: obj.optDouble("longitude", Double.NaN)
            city = obj.optString("city").trim()
            region = obj.optString("region").trim()
            country = obj.optString("country").trim()
          }
          IpLocationProvider.FREEIPAPI -> {
            lat = obj.optDouble("latitude", Double.NaN)
            lon = obj.optDouble("longitude", Double.NaN)
            city = obj.optString("cityName").trim()
            region = obj.optString("regionName").trim()
            country = obj.optString("countryName").trim()
          }
          IpLocationProvider.IPAPI_IS -> {
            if (obj.optBoolean("is_bogon", false)) return@runCatching null
            val locObj = obj.optJSONObject("location")
            lat = locObj?.optDouble("latitude", Double.NaN)
              ?.takeIf { !it.isNaN() }
              ?: obj.optDouble("lat", Double.NaN)
            lon = locObj?.optDouble("longitude", Double.NaN)
              ?.takeIf { !it.isNaN() }
              ?: obj.optDouble("lon", Double.NaN)
            city = (locObj?.optString("city")?.takeIf { it.isNotBlank() } ?: obj.optString("city")).trim()
            region = (locObj?.optString("state")?.takeIf { it.isNotBlank() } ?: obj.optString("region")).trim()
            country = (locObj?.optString("country")?.takeIf { it.isNotBlank() } ?: obj.optString("country")).trim()
          }
          IpLocationProvider.IPAPI_CO,
          IpLocationProvider.AUTO,
          IpLocationProvider.OFF,
          -> {
            if (obj.optBoolean("error", false)) return@runCatching null
            lat = obj.optDouble("latitude", Double.NaN)
            lon = obj.optDouble("longitude", Double.NaN)
            city = obj.optString("city").trim()
            region = obj.optString("region").trim()
            country = obj.optString("country_name").trim().ifBlank {
              obj.optString("country").trim()
            }
          }
        }

        if (lat.isNaN() || lon.isNaN() || lat !in -90.0..90.0 || lon !in -180.0..180.0) {
          return@runCatching null
        }
        val cleanCity = city.take(64)
        val cleanRegion = region.take(64)
        val cleanCountry = country.take(48)
        val primary = cleanCity.ifBlank { cleanRegion }.ifBlank { return@runCatching null }
        val admin = if (cleanRegion.isNotBlank() && !cleanRegion.equals(primary, ignoreCase = true)) {
          cleanRegion
        } else {
          ""
        }
        ResolvedLocation(
          latitude = lat,
          longitude = lon,
          cityName = primary,
          adminArea = admin,
          country = cleanCountry.ifBlank { "Türkiye" },
          source = "ip",
        )
      }.getOrNull()
    }
  }
}
