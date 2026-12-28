package com.example.data.model

/**
 * Free, no-API-key HTTPS IP geolocation providers used as a fallback when device
 * GPS / network location is disabled or unavailable.
 */
enum class IpLocationProvider(
  val id: String,
  val displayName: String,
  val descriptionTr: String,
  val endpointUrl: String?,
) {
  AUTO(
    id = "auto",
    displayName = "Otomatik (Sırayla Dene)",
    descriptionTr = "Tüm ücretsiz HTTPS servislerini sırayla deneyip ilk geçerli sonucu kullanır.",
    endpointUrl = null,
  ),
  IPWHO_IS(
    id = "ipwho_is",
    displayName = "ipwho.is",
    descriptionTr = "Hızlı, ücretsiz ve API anahtarsız HTTPS IP konum servisi.",
    endpointUrl = "https://ipwho.is/",
  ),
  IPAPI_CO(
    id = "ipapi_co",
    displayName = "ipapi.co",
    descriptionTr = "Ayrıntılı şehir ve bölge bilgisi (günlük istek limitli).",
    endpointUrl = "https://ipapi.co/json/",
  ),
  IPINFO_IO(
    id = "ipinfo_io",
    displayName = "ipinfo.io",
    descriptionTr = "Yaygın küresel IP haritalaması ve yüksek kararlılık.",
    endpointUrl = "https://ipinfo.io/json",
  ),
  GEOJS_IO(
    id = "geojs_io",
    displayName = "geojs.io",
    descriptionTr = "Hafif, hızlı ve limitsiz HTTPS şehir tespiti.",
    endpointUrl = "https://get.geojs.io/v1/ip/geo.json",
  ),
  FREEIPAPI(
    id = "freeipapi",
    displayName = "freeipapi.com",
    descriptionTr = "Güncel şehir ve bölge veritabanı ile HTTPS yanıtı.",
    endpointUrl = "https://freeipapi.com/api/json",
  ),
  IPAPI_IS(
    id = "ipapi_is",
    displayName = "ipapi.is",
    descriptionTr = "Düz JSON şemalı ücretsiz HTTPS IP konum servisi.",
    endpointUrl = "https://api.ipapi.is/",
  ),
  OFF(
    id = "off",
    displayName = "Kapalı",
    descriptionTr = "GPS alınamazsa IP tahmini yapılmaz; kayıtlı şehir korunur.",
    endpointUrl = null,
  );

  companion object {
    val autoOrder: List<IpLocationProvider> = listOf(
      IPWHO_IS,
      IPAPI_CO,
      IPINFO_IO,
      GEOJS_IO,
      FREEIPAPI,
      IPAPI_IS,
    )

    val cycleOrder: List<IpLocationProvider> = listOf(
      IPWHO_IS,
      IPAPI_CO,
      IPINFO_IO,
      GEOJS_IO,
      FREEIPAPI,
      IPAPI_IS,
      AUTO,
    )

    fun nextInCycle(current: IpLocationProvider): IpLocationProvider {
      val idx = cycleOrder.indexOf(current)
      return if (idx == -1) cycleOrder.first() else cycleOrder[(idx + 1) % cycleOrder.size]
    }

    fun fromId(id: String?): IpLocationProvider =
      entries.firstOrNull { it.id == id } ?: AUTO
  }
}
