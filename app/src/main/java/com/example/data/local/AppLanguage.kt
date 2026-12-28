package com.example.data.local

import java.util.Locale

/**
 * Supported in-app display languages. Also drives localized weather labels,
 * calendar day/month formatting, and breaking-news RSS region/language feeds.
 */
enum class AppLanguage(
  val id: String,
  val nativeName: String,
  val langCode: String,
  val regionCode: String,
) {
  SYSTEM("system", "Sistem / System", "", ""),
  TR("tr", "Türkçe", "tr", "TR"),
  EN("en", "English", "en", "US"),
  DE("de", "Deutsch", "de", "DE"),
  FR("fr", "Français", "fr", "FR"),
  ES("es", "Español", "es", "ES"),
  IT("it", "Italiano", "it", "IT"),
  RU("ru", "Русский", "ru", "RU"),
  AR("ar", "العربية", "ar", "EG");

  fun resolveEffective(deviceLocale: Locale = Locale.getDefault()): AppLanguage {
    if (this != SYSTEM) return this
    val devLang = deviceLocale.language.lowercase(Locale.ROOT)
    return entries.firstOrNull { it != SYSTEM && it.langCode == devLang } ?: EN
  }

  fun toLocale(deviceLocale: Locale = Locale.getDefault()): Locale {
    val eff = resolveEffective(deviceLocale)
    return Locale.forLanguageTag("${eff.langCode}-${eff.regionCode}")
  }

  /** Returns (hl, gl, ceid) query parameters for official Google News RSS feeds. */
  fun newsLocaleParams(deviceLocale: Locale = Locale.getDefault()): Triple<String, String, String> {
    val eff = resolveEffective(deviceLocale)
    return when (eff) {
      TR -> Triple("tr", "TR", "TR:tr")
      EN -> Triple("en-US", "US", "US:en")
      DE -> Triple("de", "DE", "DE:de")
      FR -> Triple("fr", "FR", "FR:fr")
      ES -> Triple("es", "ES", "ES:es")
      IT -> Triple("it", "IT", "IT:it")
      RU -> Triple("ru", "RU", "RU:ru")
      AR -> Triple("ar", "EG", "EG:ar")
      SYSTEM -> Triple("en-US", "US", "US:en")
    }
  }

  val isRtl: Boolean
    get() = resolveEffective() == AR

  companion object {
    fun fromId(id: String?): AppLanguage =
      entries.firstOrNull { it.id == id } ?: SYSTEM
  }
}
