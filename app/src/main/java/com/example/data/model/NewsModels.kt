package com.example.data.model

import java.util.Locale

enum class NewsCategory(
  val id: String,
  val googleTopic: String?,
) {
  GENERAL("general", null),
  LOCAL("local", null),
  WORLD("world", "WORLD"),
  BUSINESS("business", "BUSINESS"),
  TECHNOLOGY("technology", "TECHNOLOGY"),
  SCIENCE("science", "SCIENCE"),
  HEALTH("health", "HEALTH"),
  ENTERTAINMENT("entertainment", "ENTERTAINMENT"),
  SPORTS("sports", "SPORTS");

  companion object {
    fun fromId(id: String?): NewsCategory? =
      entries.firstOrNull { it.id == id?.trim()?.lowercase(Locale.ROOT) }

    fun decodeSet(raw: String?): Set<NewsCategory> {
      if (raw.isNullOrBlank()) return setOf(GENERAL)
      val parsed = raw.split(',').mapNotNull { fromId(it) }.toSet()
      return parsed.ifEmpty { setOf(GENERAL) }
    }

    fun encodeSet(categories: Set<NewsCategory>): String =
      categories.ifEmpty { setOf(GENERAL) }.joinToString(",") { it.id }
  }
}

data class NewsHeadline(
  val title: String,
  val source: String,
  val publishedAtMillis: Long,
  val categoryId: String,
  val clubName: String? = null,
  val summary: String = "",
) {
  fun formattedBannerLine(
    @Suppress("UNUSED_PARAMETER") categoryLabel: String? = null,
    @Suppress("UNUSED_PARAMETER") localCityName: String? = null,
  ): String {
    var bodyText = (summary.ifBlank { title }).trim()
    val cleanSource = source.trim()
    if (cleanSource.isNotEmpty()) {
      val escaped = Regex.escape(cleanSource)
      bodyText = bodyText
        .replace(Regex("\\s*[\\-–—•|]\\s*$escaped\\s*$", RegexOption.IGNORE_CASE), "")
        .trim()
    }
    return bodyText
  }
}

object PopularSportsClubs {
  val curatedClubs: List<String> = listOf(
    "Galatasaray",
    "Fenerbahçe",
    "Beşiktaş",
    "Trabzonspor",
    "Başakşehir",
    "Samsunspor",
    "Göztepe",
    "Real Madrid",
    "Barcelona",
    "Manchester City",
    "Liverpool",
    "Arsenal",
    "Manchester United",
    "Chelsea",
    "Bayern München",
    "Paris Saint-Germain",
    "Juventus",
    "Inter",
    "AC Milan",
    "Borussia Dortmund",
  )

  const val MAX_CLUBS = 12

  fun sanitizeClubName(raw: String): String {
    val cleaned = raw
      .replace(Regex("[\\p{Cntrl}<>\"'&;]"), " ")
      .replace(Regex("\\s+"), " ")
      .trim()
      .take(32)
    return cleaned
  }

  fun decodeSet(raw: String?): Set<String> {
    if (raw.isNullOrBlank()) return emptySet()
    return raw.split('|')
      .map { sanitizeClubName(it) }
      .filter { it.length >= 2 }
      .take(MAX_CLUBS)
      .toCollection(LinkedHashSet())
  }

  fun encodeSet(clubs: Set<String>): String =
    clubs.map { sanitizeClubName(it) }
      .filter { it.length >= 2 }
      .take(MAX_CLUBS)
      .joinToString("|")
}

/**
 * Sanitizes untrusted RSS text and prefers reputable, established news outlets.
 */
object TrustedNewsFilter {
  private val trustedOutletKeywords = listOf(
    // Turkey
    "anadolu ajansı", "aa.com", "trt", "ntv", "bbc türkçe", "dw türkçe", "euronews",
    "habertürk", "cnntürk", "cnn türk", "sözcü", "cumhuriyet", "milliyet", "hürriyet",
    "sabah", "t24", "bloomberg ht", "diken", "fanatik", "sporx", "beinsports", "bein sports",
    // Global / English / Europe / Arabic / Russian
    "reuters", "associated press", "ap news", "bbc", "guardian", "nytimes", "new york times",
    "washington post", "bloomberg", "cnbc", "cnn", "nbc news", "abc news", "cbs news",
    "espn", "sky sports", "the athletic", "goal.com", "france 24", "le monde", "le figaro",
    "l'équipe", "spiegel", "dw", "deutsche welle", "faz", "zdf", "tagesschau", "kicker",
    "el país", "elmundo", "el mundo", "marca", "as.com", "ansa", "corriere", "repubblica",
    "gazzetta", "al jazeera", "sky news", "euronews", "tass", "rbc", "interfax", "kommersant",
    "forbes", "techcrunch", "the verge", "wired", "nature", "nasa",
  )

  private val blockedOutletKeywords = listOf(
    "bet", "casino", "bahis", "iddaa kupon", "clickbait",
  )

  private val htmlTagRegex = Regex("<[^>]*>")
  private val multiSpaceRegex = Regex("\\s+")
  private val ctrlRegex = Regex("[\\p{Cntrl}]+")

  fun isTrustedSource(sourceName: String): Boolean {
    val norm = sourceName.trim().lowercase(Locale.ROOT)
    if (norm.isEmpty()) return false
    if (blockedOutletKeywords.any { norm.contains(it) }) return false
    // Any recognized outlet passes; also allow clean Google News publisher names without spam keywords
    if (trustedOutletKeywords.any { norm.contains(it) }) return true
    return norm.length in 2..48
  }

  fun sourcePriorityScore(sourceName: String): Int {
    val norm = sourceName.trim().lowercase(Locale.ROOT)
    return if (trustedOutletKeywords.any { norm.contains(it) }) 10 else 1
  }

  fun sanitizeText(raw: String, maxLen: Int = 110): String {
    val unescaped = raw
      .replace("&amp;", "&")
      .replace("&quot;", "\"")
      .replace("&#39;", "'")
      .replace("&apos;", "'")
      .replace("&lt;", "<")
      .replace("&gt;", ">")
      .replace("&nbsp;", " ")
      .replace(htmlTagRegex, " ")
      .replace(ctrlRegex, " ")
      .replace(multiSpaceRegex, " ")
      .trim()
    return if (unescaped.length > maxLen) {
      unescaped.substring(0, maxLen - 1).trimEnd() + "…"
    } else {
      unescaped
    }
  }

  fun stripTrailingSource(rawTitle: String, sourceName: String): String {
    val cleanTitle = sanitizeText(rawTitle, maxLen = 130)
    val cleanSource = sanitizeText(sourceName, maxLen = 48)
    if (cleanSource.isNotEmpty()) {
      val dashSuffix = " - $cleanSource"
      if (cleanTitle.endsWith(dashSuffix, ignoreCase = true)) {
        return cleanTitle.dropLast(dashSuffix.length).trim()
      }
      val pipeSuffix = " | $cleanSource"
      if (cleanTitle.endsWith(pipeSuffix, ignoreCase = true)) {
        return cleanTitle.dropLast(pipeSuffix.length).trim()
      }
    }
    return sanitizeText(cleanTitle, maxLen = 108)
  }
}

/**
 * Zero-API-key, rule-based clickbait cleaner and concise event summarizer.
 * Prefers substantive RSS <description> content over sensational headlines, removes
 * teaser prefixes/HTML/trailing sources, and picks the clearest factual sentence.
 */
object ClickbaitCleaner {
  private val htmlEntityRegex = Regex("&#(\\d+);")
  private val hexEntityRegex = Regex("&#x([0-9a-fA-F]+);")
  private val urlRegex = Regex("https?://\\S+")
  private val sentenceSplitRegex = Regex("(?<=[.!?])\\s+")

  private val clickbaitPrefixPatterns = listOf(
    Regex("^(son\\s+dakika|flaş|şok\\s+gelişme|şok|az\\s+önce|acil|önemli\\s+gelişme|sıcak\\s+gelişme|dikkat|duyuru)\\s*[:!\\-–—|]+\\s*", RegexOption.IGNORE_CASE),
    Regex("^(işte\\s+o|herkes\\s+bunu\\s+konuşuyor|merak\\s+edilen|gündem\\s+oldu|olay\\s+oldu|belli\\s+oldu|açıklandı|yeni\\s+gelişme)\\s*[:!\\-–—|.]*\\s*", RegexOption.IGNORE_CASE),
    Regex("^(breaking\\s+news|breaking|just\\s+in|update|alert|watch|video|live|developing)\\s*[:!\\-–—|]+\\s*", RegexOption.IGNORE_CASE),
    Regex("^(eilmeldung|aktuell|jetzt|dernière\\s+minute|alerte|última\\s+hora|urgente|ultim'ora|срочно|عاجل)\\s*[:!\\-–—|]+\\s*", RegexOption.IGNORE_CASE),
  )

  private val fillerPhrasePatterns = listOf(
    Regex("\\b(işte\\s+tüm\\s+detaylar|detaylar\\s+haberimizde|tüm\\s+detaylar\\s+için\\s+tıklayın|ayrıntılar\\s+geliyor|merakla\\s+beklenen|tıkla\\s+öğren)\\b[.!…]*", RegexOption.IGNORE_CASE),
    Regex("\\b(click\\s+here\\s+for\\s+more|read\\s+more\\s+here|you\\s+won't\\s+believe|here's\\s+what\\s+you\\s+need\\s+to\\s+know|full\\s+story\\s+inside)\\b[.!…]*", RegexOption.IGNORE_CASE),
  )

  private val concreteFactRegex = Regex(
    "(\\d+[.,]?\\d*\\s*(%|tl|usd|eur|₺|\\$|€|milyon|milyar|bin|kişi|km|saat|gün|derece|şiddetinde|büyüklüğünde|puan|gol|yaşında|mahalle|ilçe)?|\\b(istanbul|ankara|izmir|bursa|antalya|deprem|yağış|kar|fırtına|zam|indirim|faiz|dolar|euro|enflasyon|maç|galibiyet|transfer|karar|kaza|yangın|trafik)\\b)",
    RegexOption.IGNORE_CASE,
  )

  fun stripHtmlAndEntities(raw: String): String {
    var s = raw
      .replace("&amp;", "&")
      .replace("&quot;", "\"")
      .replace("&#39;", "'")
      .replace("&apos;", "'")
      .replace("&lt;", "<")
      .replace("&gt;", ">")
      .replace("&nbsp;", " ")
      .replace("&raquo;", " ")
      .replace("&laquo;", " ")
    s = htmlEntityRegex.replace(s) { m ->
      val code = m.groupValues[1].toIntOrNull()
      if (code != null && code in 32..65535) code.toChar().toString() else " "
    }
    s = hexEntityRegex.replace(s) { m ->
      val code = m.groupValues[1].toIntOrNull(16)
      if (code != null && code in 32..65535) code.toChar().toString() else " "
    }
    return s
      .replace(urlRegex, " ")
      .replace(Regex("<[^>]*>"), " ")
      .replace(Regex("[\\p{Cntrl}]+"), " ")
      .replace(Regex("\\s+"), " ")
      .trim()
  }

  fun stripClickbait(raw: String): String {
    var text = raw.trim()
    // Apply up to 3 passes in case multiple sensational prefixes are chained (e.g. "SON DAKİKA! FLAŞ:")
    repeat(3) {
      var changed = false
      for (pattern in clickbaitPrefixPatterns) {
        val next = pattern.replaceFirst(text, "").trim()
        if (next != text) {
          text = next
          changed = true
        }
      }
      if (!changed) return@repeat
    }
    for (pattern in fillerPhrasePatterns) {
      text = pattern.replace(text, " ").trim()
    }
    return text
      .replace(Regex("\\s+([,.!?;:])"), "$1")
      .replace(Regex("\\s+"), " ")
      .trim(' ', '-', '–', '—', '|', ':')
  }

  /**
   * Builds one concise, concrete, clickbait-free sentence fitting comfortably in a 3-line banner.
   */
  fun buildClearSummary(
    rawTitle: String,
    rawDescription: String,
    sourceName: String,
    maxLen: Int = 156,
  ): String {
    val cleanTitle = stripClickbait(TrustedNewsFilter.stripTrailingSource(rawTitle, sourceName))
    val cleanDescRaw = stripHtmlAndEntities(rawDescription)
    val descNoSource =
      if (sourceName.isNotBlank() && cleanDescRaw.endsWith(sourceName, ignoreCase = true)) {
        cleanDescRaw.dropLast(sourceName.length).trim(' ', '-', '–', '—', '|', '·', '•')
      } else {
        cleanDescRaw
      }
    val cleanDesc = stripClickbait(descNoSource)

    // Choose RSS description if it genuinely adds detail beyond repeating the headline/source
    val titleNorm = cleanTitle.lowercase(Locale.ROOT).take(32)
    val descAddsContext =
      cleanDesc.length >= 28 &&
        !cleanDesc.equals(sourceName.trim(), ignoreCase = true) &&
        cleanDesc.lowercase(Locale.ROOT) != cleanTitle.lowercase(Locale.ROOT) &&
        !(cleanDesc.length <= cleanTitle.length + 14 && cleanDesc.lowercase(Locale.ROOT).startsWith(titleNorm))

    val baseText = if (descAddsContext) cleanDesc else cleanTitle
    val candidates = sentenceSplitRegex.split(baseText)
      .map { stripClickbait(it) }
      .filter { it.length >= 18 }

    val bestSentence =
      when {
        candidates.isEmpty() -> baseText
        candidates.size == 1 -> candidates.first()
        else -> {
          // Prefer the first sentence that contains concrete facts (numbers, amounts, locations, events)
          candidates.firstOrNull { concreteFactRegex.containsMatchIn(it) } ?: candidates.first()
        }
      }

    val finalClean = TrustedNewsFilter.sanitizeText(bestSentence, maxLen = maxLen)
    return if (finalClean.length >= 12) finalClean else cleanTitle.take(maxLen)
  }
}

