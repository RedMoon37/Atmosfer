package com.example.data.remote

import android.content.Context
import com.example.data.local.AppLanguage
import com.example.data.local.WidgetSettings
import com.example.data.location.LocationCache
import com.example.data.model.ClickbaitCleaner
import com.example.data.model.NewsCategory
import com.example.data.model.NewsHeadline
import com.example.data.model.PopularSportsClubs
import com.example.data.model.TrustedNewsFilter
import java.io.ByteArrayInputStream
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory

/**
 * Fetches verified breaking & local news headlines in the user's selected language over HTTPS
 * via official Google News RSS feeds, with XXE-safe XML parsing, rule-based clickbait
 * removal & single-sentence summarization, freshness filtering, and overwrite-only caching.
 */
object BreakingNewsFetcher {
  private const val MAX_RSS_BYTES = 512_000
  private const val MAX_ITEMS_PER_FEED = 6
  private const val MAX_TOTAL_HEADLINES = 24
  private const val MAX_ARTICLE_AGE_MS = 36L * 60L * 60L * 1000L // Filter out stale (>36h) articles

  private val client: OkHttpClient by lazy {
    OkHttpClient.Builder()
      .connectTimeout(10, TimeUnit.SECONDS)
      .readTimeout(10, TimeUnit.SECONDS)
      .followRedirects(true)
      .build()
  }

  private val rfc822Formats = listOf(
    "EEE, dd MMM yyyy HH:mm:ss zzz",
    "EEE, dd MMM yyyy HH:mm:ss Z",
  )

  fun buildFeedUrl(
    category: NewsCategory,
    language: AppLanguage,
    deviceLocale: Locale = Locale.getDefault(),
  ): String {
    val (hl, gl, ceid) = language.newsLocaleParams(deviceLocale)
    return if (category.googleTopic == null) {
      "https://news.google.com/rss?hl=$hl&gl=$gl&ceid=$ceid"
    } else {
      "https://news.google.com/rss/headlines/section/topic/${category.googleTopic}?hl=$hl&gl=$gl&ceid=$ceid"
    }
  }

  fun buildLocalFeedUrl(
    cityName: String,
    adminArea: String = "",
    language: AppLanguage,
    deviceLocale: Locale = Locale.getDefault(),
  ): String? {
    val safeCity = TrustedNewsFilter.sanitizeText(cityName, 40)
      .replace(Regex("[\\p{Cntrl}<>\"'&;]"), " ")
      .trim()
    val safeAdmin = TrustedNewsFilter.sanitizeText(adminArea, 40)
      .replace(Regex("[\\p{Cntrl}<>\"'&;]"), " ")
      .trim()
    val queryCore =
      when {
        safeCity.length >= 2 && safeAdmin.length >= 2 && !safeAdmin.contains(safeCity, ignoreCase = true) -> {
          val mainProvince = safeAdmin.split(',').lastOrNull()?.trim().orEmpty()
          if (mainProvince.length >= 2 && !mainProvince.equals(safeCity, ignoreCase = true)) {
            "\"$safeCity\" OR \"$mainProvince\""
          } else {
            "\"$safeCity\""
          }
        }
        safeCity.length >= 2 -> "\"$safeCity\""
        safeAdmin.length >= 2 -> "\"${safeAdmin.split(',').lastOrNull()?.trim().orEmpty()}\""
        else -> return null
      }
    val (hl, gl, ceid) = language.newsLocaleParams(deviceLocale)
    val encoded = URLEncoder.encode("$queryCore when:1d", "UTF-8")
    return "https://news.google.com/rss/search?q=$encoded&hl=$hl&gl=$gl&ceid=$ceid"
  }

  fun buildClubFeedUrl(
    clubName: String,
    language: AppLanguage,
    deviceLocale: Locale = Locale.getDefault(),
  ): String? {
    val safeClub = PopularSportsClubs.sanitizeClubName(clubName)
    if (safeClub.length < 2) return null
    val (hl, gl, ceid) = language.newsLocaleParams(deviceLocale)
    val encoded = URLEncoder.encode("$safeClub when:1d", "UTF-8")
    return "https://news.google.com/rss/search?q=$encoded&hl=$hl&gl=$gl&ceid=$ceid"
  }

  /**
   * XXE-safe XML parser for RSS feeds. Never loads external entities or DTDs.
   * Extracts `<description>` summaries and applies rule-based clickbait cleaning so every
   * banner item conveys the concrete event clearly in a single sentence.
   */
  fun parseRssXml(
    xmlBytes: ByteArray,
    categoryId: String,
    clubName: String? = null,
    limit: Int = MAX_ITEMS_PER_FEED,
    nowMillis: Long = System.currentTimeMillis(),
  ): List<NewsHeadline> {
    if (xmlBytes.isEmpty() || xmlBytes.size > MAX_RSS_BYTES) return emptyList()
    val results = mutableListOf<NewsHeadline>()
    runCatching {
      val factory = XmlPullParserFactory.newInstance().apply {
        isNamespaceAware = false
        runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
        runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
        runCatching { setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL, false) }
      }
      val parser = factory.newPullParser()
      parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")

      var insideItem = false
      var currentTag = ""
      var title = ""
      var description = ""
      var source = ""
      var link = ""
      var pubDate = ""

      var event = parser.eventType
      while (event != XmlPullParser.END_DOCUMENT && results.size < limit * 3) {
        when (event) {
          XmlPullParser.START_TAG -> {
            currentTag = parser.name.orEmpty().lowercase(Locale.ROOT)
            if (currentTag == "item") {
              insideItem = true
              title = ""
              description = ""
              source = ""
              link = ""
              pubDate = ""
            }
          }
          XmlPullParser.TEXT, XmlPullParser.CDSECT -> {
            if (insideItem) {
              val txt = parser.text.orEmpty()
              when (currentTag) {
                "title" -> title += txt
                "description" -> description += txt
                "source" -> source += txt
                "link" -> link += txt
                "pubdate" -> pubDate += txt
              }
            }
          }
          XmlPullParser.END_TAG -> {
            val tag = parser.name.orEmpty().lowercase(Locale.ROOT)
            if (tag == "item" && insideItem) {
              insideItem = false
              val safeLink = link.trim()
              val cleanSource = TrustedNewsFilter.sanitizeText(source, maxLen = 48)
              val cleanTitle = ClickbaitCleaner.stripClickbait(
                TrustedNewsFilter.stripTrailingSource(title, cleanSource),
              )
              val cleanSummary = ClickbaitCleaner.buildClearSummary(
                rawTitle = title,
                rawDescription = description,
                sourceName = cleanSource,
                maxLen = 156,
              )
              val pubMs = parsePubDate(pubDate)
              val isFresh = pubMs == 0L || (nowMillis - pubMs) <= MAX_ARTICLE_AGE_MS
              if (
                isFresh &&
                cleanTitle.length >= 10 &&
                (safeLink.isEmpty() || safeLink.startsWith("https://")) &&
                (cleanSource.isEmpty() || TrustedNewsFilter.isTrustedSource(cleanSource))
              ) {
                results.add(
                  NewsHeadline(
                    title = cleanTitle,
                    source = cleanSource,
                    publishedAtMillis = pubMs,
                    categoryId = categoryId,
                    clubName = clubName,
                    summary = cleanSummary,
                  ),
                )
              }
            }
            currentTag = ""
          }
        }
        event = parser.next()
      }
    }
    return results
      .sortedWith(
        compareByDescending<NewsHeadline> { it.publishedAtMillis }
          .thenByDescending { TrustedNewsFilter.sourcePriorityScore(it.source) },
      )
      .take(limit)
  }

  private fun parsePubDate(raw: String): Long {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return 0L
    for (pattern in rfc822Formats) {
      val parsed = runCatching {
        SimpleDateFormat(pattern, Locale.US).parse(trimmed)?.time
      }.getOrNull()
      if (parsed != null) return parsed
    }
    return 0L
  }

  private fun fetchBytes(url: String): ByteArray? {
    if (!url.startsWith("https://news.google.com/rss")) return null
    return runCatching {
      val req = Request.Builder()
        .url(url)
        .header("User-Agent", "AtmosferWeather/1.0")
        .header("Accept", "application/rss+xml, application/xml;q=0.9")
        .build()
      client.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) return@use null
        val body = resp.body ?: return@use null
        val bytes = body.bytes()
        if (bytes.size > MAX_RSS_BYTES) null else bytes
      }
    }.getOrNull()
  }

  suspend fun fetchHeadlines(
    settings: WidgetSettings,
    localCityName: String? = null,
    localAdminArea: String? = null,
  ): List<NewsHeadline> = withContext(Dispatchers.IO) {
    if (!settings.showBreakingNewsInBanner) return@withContext emptyList()
    val cats = settings.newsCategories.ifEmpty { setOf(NewsCategory.GENERAL) }
    val clubs =
      if (cats.contains(NewsCategory.SPORTS)) {
        settings.favoriteSportsClubs.take(PopularSportsClubs.MAX_CLUBS)
      } else {
        emptyList()
      }

    val jobs = coroutineScope {
      val catDeferred = cats.map { cat ->
        async {
          if (cat == NewsCategory.LOCAL) {
            val city = localCityName.orEmpty()
            val admin = localAdminArea.orEmpty()
            val localUrl = buildLocalFeedUrl(city, admin, settings.appLanguage)
              ?: buildFeedUrl(NewsCategory.GENERAL, settings.appLanguage)
            val bytes = fetchBytes(localUrl) ?: return@async emptyList()
            parseRssXml(bytes, categoryId = NewsCategory.LOCAL.id, limit = MAX_ITEMS_PER_FEED)
          } else {
            val bytes = fetchBytes(buildFeedUrl(cat, settings.appLanguage)) ?: return@async emptyList()
            parseRssXml(bytes, categoryId = cat.id, limit = MAX_ITEMS_PER_FEED)
          }
        }
      }
      val clubDeferred = clubs.map { club ->
        async {
          val url = buildClubFeedUrl(club, settings.appLanguage) ?: return@async emptyList()
          val bytes = fetchBytes(url) ?: return@async emptyList()
          parseRssXml(bytes, categoryId = NewsCategory.SPORTS.id, clubName = club, limit = 4)
        }
      }
      (catDeferred + clubDeferred).awaitAll()
    }

    interleaveAndDedupe(jobs)
  }

  private fun interleaveAndDedupe(buckets: List<List<NewsHeadline>>): List<NewsHeadline> {
    val seen = HashSet<String>()
    val merged = mutableListOf<NewsHeadline>()
    val maxLen = buckets.maxOfOrNull { it.size } ?: 0
    for (idx in 0 until maxLen) {
      for (bucket in buckets) {
        val item = bucket.getOrNull(idx) ?: continue
        val dedupeText = item.summary.ifBlank { item.title }
        val key = dedupeText.lowercase(Locale.ROOT).take(50)
        if (seen.add(key)) {
          merged.add(item)
          if (merged.size >= MAX_TOTAL_HEADLINES) return merged
        }
      }
    }
    return merged
  }
}

/**
 * Overwrite-only SharedPreferences cache keeping strictly the latest news snapshot
 * (never accumulates history) so Live Wallpaper, Home screen, and Studio stay synced.
 */
object NewsCache {
  private const val PREFS = "atmosfer_news_cache"
  private const val KEY_JSON = "headlines_json"
  private const val KEY_UPDATED_MS = "updated_ms"
  private const val KEY_CONFIG_SIG = "config_sig"
  private const val MAX_CACHE_AGE_MS = 36L * 60L * 60L * 1000L

  fun configSignature(settings: WidgetSettings, localCityName: String? = null): String =
    "${settings.appLanguage.resolveEffective().id}|${NewsCategory.encodeSet(settings.newsCategories)}|${PopularSportsClubs.encodeSet(settings.favoriteSportsClubs)}|${localCityName.orEmpty().trim().lowercase(Locale.ROOT)}"

  fun load(context: Context): List<NewsHeadline> {
    val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    val raw = prefs.getString(KEY_JSON, null) ?: return emptyList()
    val now = System.currentTimeMillis()
    return runCatching {
      val arr = JSONArray(raw)
      buildList {
        for (i in 0 until arr.length()) {
          val o = arr.getJSONObject(i)
          val pubMs = o.optLong("p", 0L)
          if (pubMs > 0L && (now - pubMs) > MAX_CACHE_AGE_MS) continue
          val title = TrustedNewsFilter.sanitizeText(o.optString("t"), 130)
          val summary = TrustedNewsFilter.sanitizeText(o.optString("m"), 160)
          if (title.isNotEmpty()) {
            add(
              NewsHeadline(
                title = title,
                source = TrustedNewsFilter.sanitizeText(o.optString("s"), 48),
                publishedAtMillis = pubMs,
                categoryId = o.optString("c", "general"),
                clubName = o.optString("k").takeIf { it.isNotBlank() },
                summary = summary,
              ),
            )
          }
        }
      }
    }.getOrDefault(emptyList())
  }

  /** Always overwrites the previous payload cleanly with no historical accumulation. */
  fun save(
    context: Context,
    settings: WidgetSettings,
    headlines: List<NewsHeadline>,
    localCityName: String? = null,
  ) {
    val arr = JSONArray()
    headlines.take(24).forEach { h ->
      arr.put(
        JSONObject().apply {
          put("t", h.title)
          put("s", h.source)
          put("p", h.publishedAtMillis)
          put("c", h.categoryId)
          if (!h.clubName.isNullOrBlank()) put("k", h.clubName)
          if (h.summary.isNotBlank()) put("m", h.summary)
        },
      )
    }
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
      .edit()
      .clear()
      .putString(KEY_JSON, arr.toString())
      .putLong(KEY_UPDATED_MS, System.currentTimeMillis())
      .putString(KEY_CONFIG_SIG, configSignature(settings, localCityName))
      .apply()
  }

  fun clear(context: Context) {
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
  }

  fun getLastUpdatedMillis(context: Context): Long =
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong(KEY_UPDATED_MS, 0L)

  fun needsRefresh(
    context: Context,
    settings: WidgetSettings,
    localCityName: String? = null,
  ): Boolean {
    if (!settings.showBreakingNewsInBanner) return false
    val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    val lastMs = prefs.getLong(KEY_UPDATED_MS, 0L)
    val sig = prefs.getString(KEY_CONFIG_SIG, "")
    val refreshIntervalMs = settings.updateIntervalMinutes.coerceIn(15, 360) * 60_000L
    return sig != configSignature(settings, localCityName) ||
      (System.currentTimeMillis() - lastMs) > refreshIntervalMs
  }

  suspend fun refreshIfNeeded(
    context: Context,
    settings: WidgetSettings,
    force: Boolean = false,
    localCityName: String? = null,
    localAdminArea: String? = null,
  ): List<NewsHeadline> {
    if (!settings.showBreakingNewsInBanner) {
      clear(context)
      return emptyList()
    }
    val cachedLoc = LocationCache.load(context)
    val city = localCityName?.takeIf { it.isNotBlank() } ?: cachedLoc?.cityName
    val admin = localAdminArea?.takeIf { it.isNotBlank() } ?: cachedLoc?.adminArea

    if (!force && !needsRefresh(context, settings, city)) {
      val cached = load(context)
      if (cached.isNotEmpty()) return cached
    }
    val fresh = BreakingNewsFetcher.fetchHeadlines(settings, localCityName = city, localAdminArea = admin)
    if (fresh.isNotEmpty()) {
      save(context, settings, fresh, localCityName = city)
      return fresh
    }
    return load(context)
  }
}
