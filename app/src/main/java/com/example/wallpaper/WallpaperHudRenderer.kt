package com.example.wallpaper

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import com.example.data.local.AqiUtils
import com.example.data.local.AppStrings
import com.example.data.local.ClockFontStyle
import com.example.data.local.WidgetSettings
import com.example.data.model.CityWeatherSnapshot
import com.example.data.model.CountdownMode
import com.example.data.model.CustomCountdown
import com.example.data.model.LunarPhase
import com.example.data.model.NewsCategory
import com.example.data.model.NewsHeadline
import com.example.data.model.TurkeyHolidays
import com.example.data.model.WeatherCondition
import com.example.ui.weather3d.TemperatureColorScale
import com.example.ui.weather3d.WeatherIconRenderer
import com.example.ui.weather3d.WeatherMiniIcons
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

/**
 * Draws a crisp, borderless, Live Wallpaper HUD showing:
 * - Left column: Live clock (seconds at 2/3 size), day, date (optional year), city, sunrise/sunset
 * - Right column: Temp (clock size) + feels-like (2/3 clock size), high/low, condition, wind + arrow, humidity & UV
 * - Unified banner pill below hero: weather alerts alternating with Turkey holidays/countdown (same color)
 * - Optional 7-hour forecast row with animated icons & optional precip probability (%)
 * - Optional 7-day forecast row with animated icons
 */
@Suppress("UNUSED_PARAMETER")
class WallpaperHudRenderer(context: Context? = null) {

  private val displayTypeface: Typeface = Typeface.DEFAULT_BOLD
  private val lightTypeface: Typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
  private val serifTypeface: Typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
  private val monoTypeface: Typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
  private val bodyTypeface: Typeface = Typeface.DEFAULT

  private fun resolveClockTypeface(style: ClockFontStyle): Pair<Typeface, Boolean> =
    when (style) {
      ClockFontStyle.BOLD -> displayTypeface to true
      ClockFontStyle.MODERN_LIGHT -> lightTypeface to false
      ClockFontStyle.SERIF -> serifTypeface to false
      ClockFontStyle.MONO -> monoTypeface to false
    }

  private val panelRect = RectF()
  private val badgeRect = RectF()
  private val guideRect = RectF()
  private val panelPaint = Paint(Paint.ANTI_ALIAS_FLAG)
  private val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG)
  private val alertBgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
  private val alertTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = UNIFIED_BANNER_TEXT_COLOR
    typeface = displayTypeface
    isFakeBoldText = true
    textAlign = Paint.Align.CENTER
  }
  private val metricsPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = AndroidColor.argb(230, 224, 242, 254)
    typeface = bodyTypeface
    isFakeBoldText = true
    textAlign = Paint.Align.RIGHT
  }
  private val sunPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = TemperatureColorScale.SUNRISE_GOLD_ARGB
    typeface = bodyTypeface
    isFakeBoldText = true
    textAlign = Paint.Align.LEFT
  }
  private val sunSepPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = AndroidColor.argb(190, 226, 232, 240)
    typeface = bodyTypeface
    isFakeBoldText = true
    textAlign = Paint.Align.LEFT
  }
  private val sunsetPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = TemperatureColorScale.LOW_TEMP_BLUE_ARGB
    typeface = bodyTypeface
    isFakeBoldText = true
    textAlign = Paint.Align.LEFT
  }
  private val precipPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = AndroidColor.rgb(125, 211, 252)
    typeface = bodyTypeface
    isFakeBoldText = true
    textAlign = Paint.Align.CENTER
  }
  private val guideStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.STROKE
    color = AndroidColor.argb(120, 255, 255, 255)
    pathEffect = DashPathEffect(floatArrayOf(8f, 6f), 0f)
  }
  private val guideFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.FILL
    color = AndroidColor.argb(26, 255, 255, 255)
  }

  private val clockPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = AndroidColor.WHITE
    typeface = displayTypeface
    isFakeBoldText = true
  }
  private val clockSecPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = AndroidColor.WHITE
    typeface = displayTypeface
    isFakeBoldText = true
  }
  private val clockSuffixPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = AndroidColor.WHITE
    typeface = bodyTypeface
    isFakeBoldText = true
  }
  private val tempPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = AndroidColor.WHITE
    typeface = displayTypeface
    textAlign = Paint.Align.RIGHT
    isFakeBoldText = true
  }
  private val feelsPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = AndroidColor.WHITE
    typeface = displayTypeface
    textAlign = Paint.Align.RIGHT
    isFakeBoldText = true
  }
  private val conditionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = AndroidColor.rgb(186, 230, 253)
    typeface = bodyTypeface
    textAlign = Paint.Align.RIGHT
    isFakeBoldText = true
  }
  private val dayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = AndroidColor.rgb(241, 245, 249)
    typeface = bodyTypeface
    isFakeBoldText = true
  }
  private val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = AndroidColor.rgb(226, 232, 240)
    typeface = bodyTypeface
  }
  private val cityPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = AndroidColor.rgb(241, 245, 249)
    typeface = displayTypeface
  }
  private val highPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = TemperatureColorScale.HIGH_TEMP_RED_ARGB
    typeface = bodyTypeface
    isFakeBoldText = true
    textAlign = Paint.Align.RIGHT
  }
  private val lowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = TemperatureColorScale.LOW_TEMP_BLUE_ARGB
    typeface = bodyTypeface
    isFakeBoldText = true
    textAlign = Paint.Align.RIGHT
  }
  private val windPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = AndroidColor.rgb(186, 230, 253)
    typeface = bodyTypeface
    isFakeBoldText = true
    textAlign = Paint.Align.RIGHT
  }
  private val slotLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = AndroidColor.rgb(226, 232, 240)
    typeface = bodyTypeface
    isFakeBoldText = true
    textAlign = Paint.Align.CENTER
  }
  private val slotValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = AndroidColor.WHITE
    typeface = bodyTypeface
    isFakeBoldText = true
    textAlign = Paint.Align.CENTER
  }

  fun release() {
    // No retained bitmaps to recycle — forecast icons render directly via Canvas shaders.
  }

  private fun isDarkColor(color: Int): Boolean {
    val lum = (0.299 * AndroidColor.red(color) + 0.587 * AndroidColor.green(color) + 0.114 * AndroidColor.blue(color)) / 255.0
    return lum < 0.35
  }

  private fun drawAnimatedIcon(
    canvas: Canvas,
    left: Float,
    top: Float,
    size: Float,
    condition: WeatherCondition,
    isDay: Boolean,
    phaseOffset: Float,
    moonPhaseFraction: Double,
  ) {
    canvas.save()
    canvas.translate(left, top)
    WeatherIconRenderer.drawIcon(
      canvas = canvas,
      s = size,
      condition = condition,
      isDay = isDay,
      phaseOffset = phaseOffset,
      moonPhaseFraction = moonPhaseFraction,
    )
    canvas.restore()
  }

  private data class HudLayout(
    val unit: Float,
    val heightScale: Float,
    val panelLeft: Float,
    val panelRight: Float,
    val panelTop: Float,
    val innerPadY: Float,
    val contentLeft: Float,
    val contentRight: Float,
    val contentWidth: Float,
    val colCount: Int,
    val colWidth: Float,
    val heroIconSize: Float,
    val feelsGap: Float,
    val rowGap: Float,
    val stripIconSize: Float,
    val heroBlockH: Float,
    val heroCenterY: Float,
    val row1BaselineOffset: Float,
    val row2BaselineOffset: Float,
    val row3BaselineOffset: Float,
    val row4BaselineOffset: Float,
    val row5BaselineOffset: Float,
    val hasRow5: Boolean,
    val bannerBlockH: Float,
    val baseStripH: Float,
    val precipExtraH: Float,
    val totalPanelH: Float,
    val timeMainPart: String,
    val timeSecPart: String,
    val timeSuffixPart: String,
    val tempStr: String,
    val feelsStr: String,
    val sunriseText: String?,
    val sunsetText: String?,
    val metricsLine: String?,
    val bannerText: String?,
    val bannerLines: List<String>,
  )

  private fun computeLayout(
    width: Float,
    height: Float,
    snapshot: CityWeatherSnapshot?,
    settings: WidgetSettings,
    nowMillis: Long,
    parallaxX: Float,
    parallaxY: Float,
    newsHeadlines: List<NewsHeadline> = emptyList(),
  ): HudLayout {
    val scale = settings.wallpaperHudScale.coerceIn(0.75f, 1.25f)
    val heightScale = settings.wallpaperHudHeightScale.coerceIn(0.75f, 1.45f)
    val widthFrac = settings.wallpaperHudWidthFraction.coerceIn(0.65f, 0.98f)
    val clockSizeScale = settings.clockSizeScale.coerceIn(0.70f, 1.55f)
    val isDay = snapshot?.isDay ?: true
    val autoContrastDay = settings.autoContrastMode && isDay

    val isLandscape = width > height * 1.05f
    val refWidth =
      if (isLandscape) {
        minOf(width * 0.62f, height * 1.02f)
      } else {
        minOf(width, height * 0.62f)
      }.coerceAtLeast(220f)
    val unit = (refWidth / 400f) * scale
    val maxPanelW = if (isLandscape) minOf(width * widthFrac, height * 1.38f) else minOf(width * widthFrac, height * 0.72f)
    val panelW = maxPanelW.coerceAtLeast(180f)
    val panelLeft = (width - panelW) * 0.5f + parallaxX * width * 0.042f
    val panelRight = panelLeft + panelW
    val innerPadX = (15f * unit).coerceAtMost(panelW * 0.08f)
    val innerPadY = 12f * unit * heightScale
    val contentLeft = panelLeft + innerPadX
    val contentRight = panelRight - innerPadX
    val contentWidth = (contentRight - contentLeft).coerceAtLeast(60f)

    val widthFit = (contentWidth / 320f).coerceIn(0.72f, 1.15f)
    val activeClockColor = TemperatureColorScale.resolveClockColorArgb(settings, snapshot?.apparentTempC)
    val shadowBlur = (if (autoContrastDay) 7.5f else 6f) * unit
    val shadowColor =
      if (autoContrastDay) AndroidColor.argb(215, 2, 8, 20)
      else AndroidColor.argb(175, 4, 10, 22)
    val clockShadow =
      if (isDarkColor(activeClockColor)) AndroidColor.argb(165, 255, 255, 255)
      else shadowColor

    val timeStr =
      snapshot?.formattedLocalTime(
        use24Hour = settings.use24HourClock,
        nowMillis = nowMillis,
        showSeconds = settings.showSeconds,
      ) ?: run {
        val pattern = when {
          settings.use24HourClock && settings.showSeconds -> "HH:mm:ss"
          settings.use24HourClock -> "HH:mm"
          settings.showSeconds -> "hh:mm:ss a"
          else -> "hh:mm a"
        }
        SimpleDateFormat(pattern, Locale.forLanguageTag("tr-TR")).format(Date(nowMillis))
      }
    val (timeMainPart, timeSecPart, timeSuffixPart) = splitClockDisplayParts(timeStr)
    val mainTempValue = if (settings.showOnlyFeelsLike) snapshot?.apparentTempC else snapshot?.currentTempC
    val tempStr = mainTempValue?.let { settings.tempUnit.formatShort(it) } ?: "--°"
    val feelsStr =
      if (settings.showOnlyFeelsLike) ""
      else snapshot?.let { settings.tempUnit.formatShort(it.apparentTempC) } ?: "--°"

    val heroIconSize = if (settings.showCurrentWeatherIcon) minOf(56f * unit, contentWidth * 0.18f) else 0f
    val iconReserve = if (settings.showCurrentWeatherIcon) heroIconSize + 6f * unit else 0f
    val feelsGap = if (feelsStr.isEmpty()) 0f else 5f * unit
    val centerMinGap = 12f * unit

    // Measure at target size so clock : temp : seconds : feels-like stay strictly 1 : 1 : 2/3 : 2/3
    val targetClockSize = 42f * clockSizeScale * unit
    val secondaryRatio = 2f / 3f
    val suffixRatio = 0.38f

    val (clockTf, clockFakeBold) = resolveClockTypeface(settings.clockFontStyle)
    clockPaint.typeface = clockTf
    clockPaint.isFakeBoldText = clockFakeBold
    clockSecPaint.typeface = clockTf
    clockSecPaint.isFakeBoldText = clockFakeBold
    tempPaint.typeface = clockTf
    tempPaint.isFakeBoldText = clockFakeBold
    feelsPaint.typeface = clockTf
    feelsPaint.isFakeBoldText = clockFakeBold

    clockPaint.color = activeClockColor
    clockSecPaint.color = activeClockColor
    clockSuffixPaint.color = activeClockColor
    tempPaint.color =
      TemperatureColorScale.resolveTempColorArgb(
        settings = settings,
        tempC = mainTempValue,
        fallbackArgb = AndroidColor.WHITE,
      )
    feelsPaint.color =
      TemperatureColorScale.resolveTempColorArgb(
        settings = settings,
        tempC = snapshot?.apparentTempC,
        fallbackArgb = activeClockColor,
      )

    clockPaint.textSize = targetClockSize
    clockSecPaint.textSize = targetClockSize * secondaryRatio
    clockSuffixPaint.textSize = targetClockSize * suffixRatio
    tempPaint.textSize = targetClockSize
    feelsPaint.textSize = targetClockSize * secondaryRatio

    val rawLeftW =
      clockPaint.measureText(timeMainPart) +
        (if (timeSecPart.isNotEmpty()) clockSecPaint.measureText(timeSecPart) else 0f) +
        (if (timeSuffixPart.isNotEmpty()) clockSuffixPaint.measureText(" $timeSuffixPart") else 0f)
    val rawRightW =
      tempPaint.measureText(tempStr) +
        (if (feelsStr.isNotEmpty()) feelsGap + feelsPaint.measureText(feelsStr) else 0f)
    val availableForText = (contentWidth - iconReserve - centerMinGap).coerceAtLeast(60f)
    val fitRatio =
      if (rawLeftW + rawRightW > availableForText && (rawLeftW + rawRightW) > 0f) {
        (availableForText / (rawLeftW + rawRightW)).coerceIn(0.42f, 1.0f)
      } else {
        1.0f
      }
    val clockSize = targetClockSize * fitRatio

    clockPaint.textSize = clockSize
    clockPaint.setShadowLayer(shadowBlur, 0f, 2f * unit, clockShadow)
    clockSecPaint.textSize = clockSize * secondaryRatio
    clockSecPaint.setShadowLayer(shadowBlur * 0.75f, 0f, 1.5f * unit, clockShadow)
    clockSuffixPaint.textSize = clockSize * suffixRatio
    clockSuffixPaint.setShadowLayer(shadowBlur * 0.55f, 0f, 1f * unit, clockShadow)
    tempPaint.textSize = clockSize
    tempPaint.setShadowLayer(shadowBlur, 0f, 2f * unit, shadowColor)
    feelsPaint.textSize = clockSize * secondaryRatio
    feelsPaint.setShadowLayer(shadowBlur * 0.7f, 0f, 1.5f * unit, clockShadow)

    conditionPaint.textSize = 11.5f * unit * widthFit
    conditionPaint.setShadowLayer(shadowBlur * 0.5f, 0f, 1f * unit, shadowColor)
    dayPaint.textSize = 13f * unit * widthFit
    dayPaint.setShadowLayer(shadowBlur * 0.6f, 0f, 1f * unit, shadowColor)
    datePaint.textSize = 12.5f * unit * widthFit
    datePaint.setShadowLayer(shadowBlur * 0.6f, 0f, 1f * unit, shadowColor)
    cityPaint.textSize = 13.5f * unit * widthFit
    cityPaint.setShadowLayer(shadowBlur * 0.6f, 0f, 1f * unit, shadowColor)
    highPaint.textSize = 12f * unit * widthFit
    highPaint.setShadowLayer(shadowBlur * 0.5f, 0f, 1f * unit, shadowColor)
    lowPaint.textSize = 12f * unit * widthFit
    lowPaint.setShadowLayer(shadowBlur * 0.5f, 0f, 1f * unit, shadowColor)
    windPaint.textSize = 11.2f * unit * widthFit
    windPaint.setShadowLayer(shadowBlur * 0.5f, 0f, 1f * unit, shadowColor)
    sunPaint.textSize = 10.6f * unit * widthFit
    sunPaint.setShadowLayer(shadowBlur * 0.5f, 0f, 1f * unit, shadowColor)
    sunSepPaint.textSize = 10.6f * unit * widthFit
    sunSepPaint.setShadowLayer(shadowBlur * 0.5f, 0f, 1f * unit, shadowColor)
    sunsetPaint.textSize = 10.6f * unit * widthFit
    sunsetPaint.setShadowLayer(shadowBlur * 0.65f, 0f, 1f * unit, AndroidColor.argb(225, 2, 6, 18))
    metricsPaint.textSize = 10.6f * unit * widthFit
    metricsPaint.setShadowLayer(shadowBlur * 0.5f, 0f, 1f * unit, shadowColor)
    alertTextPaint.textSize = 10.6f * unit * widthFit

    val colCount = 7
    val colWidth = contentWidth / colCount
    slotLabelPaint.textSize = minOf(10.5f * unit, colWidth * 0.25f)
    slotLabelPaint.setShadowLayer(shadowBlur * 0.5f, 0f, 1f * unit, shadowColor)
    slotValuePaint.textSize = minOf(10.2f * unit, colWidth * 0.225f)
    slotValuePaint.setShadowLayer(shadowBlur * 0.5f, 0f, 1f * unit, shadowColor)
    precipPaint.textSize = minOf(8.6f * unit, colWidth * 0.20f)
    precipPaint.setShadowLayer(shadowBlur * 0.4f, 0f, 1f * unit, shadowColor)

    val sunriseText = snapshot?.formattedSunrise()
    val sunsetText = snapshot?.formattedSunset()

    val metricsLine: String? = null

    val bannerText = resolveBannerText(snapshot, settings, nowMillis, newsHeadlines)
    val precipExtraH = if (settings.showHourlyPrecipProb) precipPaint.textSize + 2f * unit * heightScale else 0f

    // Shared 5-row vertical grid using actual fontMetrics so descenders (e.g. ş, ğ, p, y) never crowd row spacing
    val hasRow5 = true
    val row1BaselineOffset = clockSize * 0.86f
    val row2Asc = -minOf(dayPaint.fontMetrics.ascent, highPaint.fontMetrics.ascent)
    val row2Desc = maxOf(dayPaint.fontMetrics.descent, highPaint.fontMetrics.descent)
    val row3Asc = -minOf(datePaint.fontMetrics.ascent, conditionPaint.fontMetrics.ascent)
    val row3Desc = maxOf(datePaint.fontMetrics.descent, conditionPaint.fontMetrics.descent)
    val row4Asc = -minOf(cityPaint.fontMetrics.ascent, windPaint.fontMetrics.ascent)
    val row4Desc = maxOf(cityPaint.fontMetrics.descent, windPaint.fontMetrics.descent)
    val row5Asc = -minOf(sunPaint.fontMetrics.ascent, metricsPaint.fontMetrics.ascent)
    val row5Desc = maxOf(sunPaint.fontMetrics.descent, metricsPaint.fontMetrics.descent)

    val rowGapOptical = 4.0f * unit * heightScale
    val row2BaselineOffset = row1BaselineOffset + 4.5f * unit * heightScale + row2Asc
    val row3BaselineOffset = row2BaselineOffset + row2Desc + rowGapOptical + row3Asc
    val row4BaselineOffset = row3BaselineOffset + row3Desc + rowGapOptical + row4Asc
    val row5BaselineOffset =
      if (hasRow5) {
        row4BaselineOffset + row4Desc + rowGapOptical + row5Asc
      } else {
        row4BaselineOffset
      }
    val heroTextH = row5BaselineOffset + (if (hasRow5) row5Desc else row4Desc) + 2f * unit * heightScale
    val heroBlockH = maxOf(heroTextH, heroIconSize + 6f * unit * heightScale)

    val rowGap = 9f * unit * heightScale
    val stripIconSize = minOf(28f * unit, colWidth * 0.66f)
    val maxBannerTextW = (contentWidth - 22f * unit).coerceAtLeast(40f)
    val bannerLines =
      if (bannerText != null) {
        wrapBannerLines(bannerText, alertTextPaint, maxBannerTextW, settings.bannerMaxLines.coerceIn(1, 3))
      } else {
        emptyList()
      }
    val bannerLineH = (-alertTextPaint.fontMetrics.ascent + alertTextPaint.fontMetrics.descent) + 2f * unit
    val bannerBlockH =
      if (bannerLines.isNotEmpty()) {
        bannerLines.size * bannerLineH + 14f * unit * heightScale
      } else {
        0f
      }
    val baseStripH =
      slotLabelPaint.textSize + stripIconSize + slotValuePaint.textSize + 10f * unit * heightScale
    val hourlyBlockH = if (settings.showHourlyForecast) rowGap + baseStripH + precipExtraH else 0f
    val dailyBlockH = if (settings.showDailyForecast) rowGap + baseStripH else 0f

    val totalPanelH =
      innerPadY * 2f +
        heroBlockH +
        bannerBlockH +
        hourlyBlockH +
        dailyBlockH

    val maxTop = (height - totalPanelH - height * 0.03f).coerceAtLeast(0f)
    val verticalBias = if (isLandscape) (settings.wallpaperHudVerticalPos * 0.55f).coerceIn(0.0f, 0.25f) else settings.wallpaperHudVerticalPos
    val panelTop = (height * verticalBias + parallaxY * height * 0.022f).coerceIn(0f, maxTop)
    val heroCenterY = panelTop + innerPadY + heroBlockH * 0.5f

    return HudLayout(
      unit = unit,
      heightScale = heightScale,
      panelLeft = panelLeft,
      panelRight = panelRight,
      panelTop = panelTop,
      innerPadY = innerPadY,
      contentLeft = contentLeft,
      contentRight = contentRight,
      contentWidth = contentWidth,
      colCount = colCount,
      colWidth = colWidth,
      heroIconSize = heroIconSize,
      feelsGap = feelsGap,
      rowGap = rowGap,
      stripIconSize = stripIconSize,
      heroBlockH = heroBlockH,
      heroCenterY = heroCenterY,
      row1BaselineOffset = row1BaselineOffset,
      row2BaselineOffset = row2BaselineOffset,
      row3BaselineOffset = row3BaselineOffset,
      row4BaselineOffset = row4BaselineOffset,
      row5BaselineOffset = row5BaselineOffset,
      hasRow5 = hasRow5,
      bannerBlockH = bannerBlockH,
      baseStripH = baseStripH,
      precipExtraH = precipExtraH,
      totalPanelH = totalPanelH,
      timeMainPart = timeMainPart,
      timeSecPart = timeSecPart,
      timeSuffixPart = timeSuffixPart,
      tempStr = tempStr,
      feelsStr = feelsStr,
      sunriseText = sunriseText,
      sunsetText = sunsetText,
      metricsLine = metricsLine,
      bannerText = bannerText,
      bannerLines = bannerLines,
    )
  }

  /**
   * Returns the exact vertical midpoint of the HUD hero block (clock/temp columns)
   * so the Sun/Moon disc centers evenly between the two side columns.
   */
  fun computeHeroCenterY(
    width: Float,
    height: Float,
    snapshot: CityWeatherSnapshot?,
    settings: WidgetSettings,
    nowMillis: Long = System.currentTimeMillis(),
    newsHeadlines: List<NewsHeadline> = emptyList(),
  ): Float? {
    if (!settings.wallpaperHudEnabled || width <= 10f || height <= 10f) return null
    return computeLayout(width, height, snapshot, settings, nowMillis, parallaxX = 0f, parallaxY = 0f, newsHeadlines = newsHeadlines).heroCenterY
  }

  /**
   * Returns the exact bottom edge (Y coordinate) of the HUD panel so custom wallpaper
   * photos can be automatically fitted below the panel without being obscured behind it.
   */
  fun computePanelBottomY(
    width: Float,
    height: Float,
    snapshot: CityWeatherSnapshot?,
    settings: WidgetSettings,
    nowMillis: Long = System.currentTimeMillis(),
    parallaxY: Float = 0f,
    newsHeadlines: List<NewsHeadline> = emptyList(),
  ): Float? {
    if (!settings.wallpaperHudEnabled || width <= 10f || height <= 10f) return null
    val layout = computeLayout(width, height, snapshot, settings, nowMillis, parallaxX = 0f, parallaxY = parallaxY, newsHeadlines = newsHeadlines)
    return (layout.panelTop + layout.totalPanelH + 4f * layout.unit).coerceIn(0f, height - 32f)
  }

  fun draw(
    canvas: Canvas,
    width: Float,
    height: Float,
    snapshot: CityWeatherSnapshot?,
    settings: WidgetSettings,
    nowMillis: Long = System.currentTimeMillis(),
    parallaxX: Float = 0f,
    parallaxY: Float = 0f,
    animTimeSec: Float = 0f,
    showLayoutGuide: Boolean = false,
    newsHeadlines: List<NewsHeadline> = emptyList(),
  ) {
    if (width <= 10f || height <= 10f) return

    if (showLayoutGuide) {
      drawPhoneLayoutGuide(canvas, width, height)
    }

    if (!settings.wallpaperHudEnabled) return

    val layout = computeLayout(width, height, snapshot, settings, nowMillis, parallaxX, parallaxY, newsHeadlines)
    val unit = layout.unit
    val heightScale = layout.heightScale
    val contentLeft = layout.contentLeft
    val contentRight = layout.contentRight
    val contentWidth = layout.contentWidth
    val colCount = layout.colCount
    val colWidth = layout.colWidth
    val rowGap = layout.rowGap
    val stripIconSize = layout.stripIconSize
    val moonPhase = LunarPhase.phaseFraction(nowMillis)
    val baseAnimPhase = (animTimeSec * 0.42f) % 1f
    val isDay = snapshot?.isDay ?: true
    val autoContrastDay = settings.autoContrastMode && isDay

    panelRect.set(layout.panelLeft, layout.panelTop, layout.panelRight, layout.panelTop + layout.totalPanelH)

    // Optional borderless translucent scrim (boosts slightly on bright day sky when autoContrast is on)
    val baseOpacity = settings.wallpaperHudOpacity.coerceIn(0f, 0.85f)
    val effectiveOpacity =
      when {
        settings.amoledNightMode && !isDay -> (baseOpacity * 0.72f).coerceIn(0f, 0.65f)
        autoContrastDay && baseOpacity > 0.01f -> (baseOpacity + 0.12f).coerceAtMost(0.85f)
        else -> baseOpacity
      }
    val bgAlpha = (effectiveOpacity * 255f).toInt()
    if (bgAlpha > 0) {
      panelPaint.color =
        if (settings.amoledNightMode && !isDay) AndroidColor.argb(bgAlpha, 0, 0, 0)
        else AndroidColor.argb(bgAlpha, 8, 16, 34)
      val corner = 26f * unit
      canvas.drawRoundRect(panelRect, corner, corner, panelPaint)
    }

    val strings = AppStrings.forLanguage(settings.appLanguage)
    val locale = settings.appLanguage.toLocale()
    val tz = TimeZone.getTimeZone("GMT").apply { rawOffset = (snapshot?.utcOffsetSeconds ?: 10800) * 1000 }
    val condition = snapshot?.condition ?: WeatherCondition.PARTLY_CLOUDY
    val dayStr = SimpleDateFormat("EEEE", locale).apply { timeZone = tz }.format(Date(nowMillis))
    val datePattern = if (settings.showYearInDate) "d MMMM yyyy" else "d MMMM"
    val dateStr = SimpleDateFormat(datePattern, locale).apply { timeZone = tz }.format(Date(nowMillis))
    val cityStr = snapshot?.name ?: "İstanbul"

    // 1. Symmetrical 5-row hero block aligned with centered Sun/Moon
    var y = layout.panelTop + layout.innerPadY
    val row1Y = y + layout.row1BaselineOffset
    val row2Y = y + layout.row2BaselineOffset
    val row3Y = y + layout.row3BaselineOffset
    val row4Y = y + layout.row4BaselineOffset
    val row5Y = y + layout.row5BaselineOffset

    // Left column: Clock -> Day -> Date -> City -> Sunrise/Sunset
    canvas.drawText(layout.timeMainPart, contentLeft, row1Y, clockPaint)
    var clockCursorX = contentLeft + clockPaint.measureText(layout.timeMainPart)
    if (layout.timeSecPart.isNotEmpty()) {
      canvas.drawText(layout.timeSecPart, clockCursorX, row1Y, clockSecPaint)
      clockCursorX += clockSecPaint.measureText(layout.timeSecPart)
    }
    if (layout.timeSuffixPart.isNotEmpty()) {
      canvas.drawText(" ${layout.timeSuffixPart}", clockCursorX, row1Y, clockSuffixPaint)
    }
    canvas.drawText(dayStr, contentLeft, row2Y, dayPaint)
    canvas.drawText(dateStr, contentLeft, row3Y, datePaint)
    // Optional current weather icon on far right edge, vertically centered with hero block
    val tempRight =
      if (settings.showCurrentWeatherIcon) {
        val iconLeft = contentRight - layout.heroIconSize
        val iconTop = y + (layout.heroBlockH - layout.heroIconSize) * 0.5f
        drawAnimatedIcon(
          canvas = canvas,
          left = iconLeft,
          top = iconTop,
          size = layout.heroIconSize,
          condition = condition,
          isDay = isDay,
          phaseOffset = baseAnimPhase,
          moonPhaseFraction = moonPhase,
        )
        iconLeft - 6f * unit
      } else {
        contentRight
      }

    // Shared optical icon sizing and midlines for Row 4 & Row 5
    val row4MidY = row4Y + (metricsPaint.fontMetrics.ascent + metricsPaint.fontMetrics.descent) * 0.5f
    val row4IconSize = metricsPaint.textSize * 1.14f
    val cityIconSize = cityPaint.textSize * 1.05f
    val cityMidY = row4Y + (cityPaint.fontMetrics.ascent + cityPaint.fontMetrics.descent) * 0.5f
    val row5MidY = row5Y + (sunPaint.fontMetrics.ascent + sunPaint.fontMetrics.descent) * 0.5f
    val row5IconSize = sunPaint.textSize * 1.16f
    val windIconSize = windPaint.textSize * 1.12f

    val innerIconGap = 1.6f * unit
    val uvAqiGap = 4.5f * unit
    val windHumGap = 5.0f * unit

    // Row 4 right: [flame] uv  [colored leaf] aqi (label)
    val showExtras = settings.showExtraMetricsRow && snapshot != null
    val uvText = if (showExtras) snapshot!!.uvIndex?.roundToInt()?.toString() else null
    val aqiVal = if (showExtras) snapshot!!.airQualityIndex else null
    val aqiText = aqiVal?.let { "$it (${strings.aqiLabel(it)})" }

    var rightRow4W = 0f
    if (uvText != null) rightRow4W += row4IconSize * 0.92f + innerIconGap + metricsPaint.measureText(uvText)
    if (aqiText != null) {
      if (uvText != null) rightRow4W += uvAqiGap
      rightRow4W += row4IconSize * 0.94f + innerIconGap + metricsPaint.measureText(aqiText)
    }

    // Left Row 4: Animated blue location pin + city name
    val pinGap = 2.5f * unit
    val pinOffset = cityIconSize + pinGap
    val maxCityW =
      (tempRight - rightRow4W - contentLeft - pinOffset - (if (rightRow4W > 0f) 6f * unit else 0f))
        .coerceAtLeast(36f * unit)
    val fittedCityStr =
      if (cityPaint.measureText(cityStr) > maxCityW) {
        var count = cityStr.length
        while (count > 3 && cityPaint.measureText("${cityStr.substring(0, count)}…") > maxCityW) {
          count--
        }
        "${cityStr.substring(0, count)}…"
      } else {
        cityStr
      }
    WeatherMiniIcons.drawLocationPin(
      canvas = canvas,
      cx = contentLeft + cityIconSize * 0.5f,
      cy = cityMidY,
      size = cityIconSize,
      animTimeSec = animTimeSec,
    )
    canvas.drawText(fittedCityStr, contentLeft + pinOffset, row4Y, cityPaint)

    // Left Row 5: Animated sun + sunrise, tight gap, animated full moon + sunset (LOW_TEMP_BLUE)
    var sunCursorX = contentLeft
    layout.sunriseText?.let { rise ->
      WeatherMiniIcons.drawSunriseSun(
        canvas = canvas,
        cx = sunCursorX + row5IconSize * 0.5f,
        cy = row5MidY,
        size = row5IconSize,
        animTimeSec = animTimeSec,
      )
      sunCursorX += row5IconSize + 2.0f * unit
      canvas.drawText(rise, sunCursorX, row5Y, sunPaint)
      sunCursorX += sunPaint.measureText(rise)
    }
    if (layout.sunriseText != null && layout.sunsetText != null) {
      sunCursorX += 5.5f * unit
    }
    layout.sunsetText?.let { set ->
      sunsetPaint.color = TemperatureColorScale.LOW_TEMP_BLUE_ARGB
      WeatherMiniIcons.drawSunsetFullMoon(
        canvas = canvas,
        cx = sunCursorX + row5IconSize * 0.5f,
        cy = row5MidY,
        size = row5IconSize,
        animTimeSec = animTimeSec,
      )
      sunCursorX += row5IconSize + 2.0f * unit
      canvas.drawText(set, sunCursorX, row5Y, sunsetPaint)
    }

    // Right column: Temp+Feels -> High/Low -> Condition -> UV+AQI (Row 4) -> Wind+Arrow+Humidity (Row 5)
    val feelsWidth =
      if (layout.feelsStr.isNotEmpty()) {
        canvas.drawText(layout.feelsStr, tempRight, row1Y, feelsPaint)
        feelsPaint.measureText(layout.feelsStr)
      } else {
        0f
      }
    canvas.drawText(layout.tempStr, tempRight - feelsWidth - layout.feelsGap, row1Y, tempPaint)

    val today = snapshot?.dailyForecasts?.firstOrNull()
    val highStr = if (today != null) "↑${settings.tempUnit.formatShort(today.tempMaxC)}" else "↑--°"
    val lowStr = if (today != null) "↓${settings.tempUnit.formatShort(today.tempMinC)}" else "↓--°"
    highPaint.color = TemperatureColorScale.HIGH_TEMP_RED_ARGB
    lowPaint.color = TemperatureColorScale.LOW_TEMP_BLUE_ARGB
    canvas.drawText(lowStr, tempRight, row2Y, lowPaint)
    val lowWidth = lowPaint.measureText(lowStr)
    canvas.drawText(highStr, tempRight - lowWidth - 7f * unit, row2Y, highPaint)

    canvas.drawText(strings.conditionLabel(condition), tempRight, row3Y, conditionPaint)

    // Draw Row 4 right items right-to-left: [flame] UV   [leaf] AQI (label)
    var cursorR4 = tempRight
    if (aqiText != null && aqiVal != null) {
      canvas.drawText(aqiText, cursorR4, row4Y, metricsPaint)
      cursorR4 -= metricsPaint.measureText(aqiText) + innerIconGap
      val leafSize = row4IconSize * 0.94f
      WeatherMiniIcons.drawAqiLeaf(
        canvas = canvas,
        cx = cursorR4 - leafSize * 0.5f,
        cy = row4MidY,
        size = leafSize,
        leafColorArgb = AqiUtils.colorArgb(aqiVal),
        animTimeSec = animTimeSec,
      )
      cursorR4 -= leafSize + uvAqiGap
    }
    if (uvText != null) {
      canvas.drawText(uvText, cursorR4, row4Y, metricsPaint)
      cursorR4 -= metricsPaint.measureText(uvText) + innerIconGap
      val flameSize = row4IconSize * 0.92f
      WeatherMiniIcons.drawUvFlame(
        canvas = canvas,
        cx = cursorR4 - flameSize * 0.5f,
        cy = row4MidY,
        size = flameSize,
        animTimeSec = animTimeSec,
      )
    }

    // Draw Row 5 right items right-to-left: [wind] speed [blue arrow]   [drop] %humidity
    val windSpeedText = snapshot?.let { settings.windUnit.format(it.windSpeedKmh) } ?: "-- ${settings.windUnit.suffix}"
    val windFromDeg = snapshot?.windDirectionDeg
    val humText = if (showExtras) "%${snapshot!!.humidityPercent}" else null
    val row5RightMidY = row5Y + (windPaint.fontMetrics.ascent + windPaint.fontMetrics.descent) * 0.5f
    var cursorR5 = tempRight
    if (humText != null) {
      canvas.drawText(humText, cursorR5, row5Y, metricsPaint)
      cursorR5 -= metricsPaint.measureText(humText) + innerIconGap
      val dropSize = windIconSize * 0.90f
      WeatherMiniIcons.drawWaterDrop(
        canvas = canvas,
        cx = cursorR5 - dropSize * 0.5f,
        cy = row5RightMidY,
        size = dropSize,
        animTimeSec = animTimeSec,
      )
      cursorR5 -= dropSize + windHumGap
    }
    if (windFromDeg != null) {
      val arrowSize = windIconSize * 0.92f
      WeatherMiniIcons.drawWindDirectionArrow(
        canvas = canvas,
        cx = cursorR5 - arrowSize * 0.5f,
        cy = row5RightMidY,
        size = arrowSize,
        windFromDeg = windFromDeg,
        animTimeSec = animTimeSec,
      )
      cursorR5 -= arrowSize + innerIconGap
    }
    canvas.drawText(windSpeedText, cursorR5, row5Y, windPaint)
    cursorR5 -= windPaint.measureText(windSpeedText) + innerIconGap
    WeatherMiniIcons.drawWindSwirl(
      canvas = canvas,
      cx = cursorR5 - windIconSize * 0.5f,
      cy = row5RightMidY,
      size = windIconSize,
      animTimeSec = animTimeSec,
    )

    y += layout.heroBlockH + 4f * unit * heightScale

    // 1.5 Unified alternating Weather Alert, Holiday/Countdown & Breaking News Banner (multi-line configurable)
    val bannerLines = layout.bannerLines
    if (bannerLines.isNotEmpty()) {
      val widestLine = bannerLines.maxOf { alertTextPaint.measureText(it) }
      val badgeW = (widestLine + 24f * unit).coerceAtMost(contentWidth)
      val fm = alertTextPaint.fontMetrics
      val singleLineH = (-fm.ascent + fm.descent) + 2f * unit
      val padV = 8f * unit * heightScale
      val badgeH = bannerLines.size * singleLineH + padV
      val badgeLeft = panelRect.centerX() - badgeW * 0.5f
      badgeRect.set(badgeLeft, y + 2f * unit, badgeLeft + badgeW, y + 2f * unit + badgeH)
      alertBgPaint.color = UNIFIED_BANNER_BG_COLOR
      alertTextPaint.color = UNIFIED_BANNER_TEXT_COLOR
      val cornerR = if (bannerLines.size == 1) badgeH * 0.5f else minOf(badgeH * 0.36f, 16f * unit)
      canvas.drawRoundRect(badgeRect, cornerR, cornerR, alertBgPaint)
      val firstLineTop = badgeRect.centerY() - (bannerLines.size * singleLineH) * 0.5f
      bannerLines.forEachIndexed { idx, line ->
        val lineCenterY = firstLineTop + idx * singleLineH + singleLineH * 0.5f
        val baseline = lineCenterY - (fm.ascent + fm.descent) * 0.5f
        canvas.drawText(line, badgeRect.centerX(), baseline, alertTextPaint)
      }
      y += layout.bannerBlockH
    }

    dividerPaint.color = AndroidColor.argb(46, 255, 255, 255)
    dividerPaint.strokeWidth = (1f * unit).coerceAtLeast(1f)

    // 2. Optional 7-Hour Forecast Row with weather-driven animations & optional precip %
    if (settings.showHourlyForecast) {
      canvas.drawLine(contentLeft, y + rowGap * 0.45f, contentRight, y + rowGap * 0.45f, dividerPaint)
      y += rowGap

      val hourlyItems = snapshot?.hourlyForecasts.orEmpty().take(colCount)
      val hourlyY = y + 2f * unit * heightScale

      for (i in 0 until colCount) {
        val cx = contentLeft + colWidth * i + colWidth * 0.5f
        val h = hourlyItems.getOrNull(i)
        val label = h?.hourLabel ?: "--:--"
        val cond = h?.condition ?: condition
        val hIsDay = h?.isDay ?: isDay
        val temp = h?.let { settings.tempUnit.formatShort(it.tempC) } ?: "--°"

        canvas.drawText(label, cx, hourlyY + slotLabelPaint.textSize, slotLabelPaint)
        val icTop = hourlyY + slotLabelPaint.textSize + 3f * unit * heightScale
        drawAnimatedIcon(
          canvas = canvas,
          left = cx - stripIconSize * 0.5f,
          top = icTop,
          size = stripIconSize,
          condition = cond,
          isDay = hIsDay,
          phaseOffset = (baseAnimPhase + i * 0.13f) % 1f,
          moonPhaseFraction = moonPhase,
        )
        val valBaseline = icTop + stripIconSize + slotValuePaint.textSize + 1f * unit * heightScale
        slotValuePaint.color =
          TemperatureColorScale.resolveTempColorArgb(
            settings = settings,
            tempC = h?.tempC,
            fallbackArgb = AndroidColor.WHITE,
          )
        canvas.drawText(temp, cx, valBaseline, slotValuePaint)

        if (settings.showHourlyPrecipProb) {
          val prob = h?.precipProbPercent ?: 0
          val probText = if (prob > 0) "%$prob" else "%0"
          precipPaint.alpha = if (prob >= 20) 245 else 115
          canvas.drawText(probText, cx, valBaseline + precipPaint.textSize + 2f * unit * heightScale, precipPaint)
        }
      }

      y += layout.baseStripH + layout.precipExtraH
    }

    // 3. Optional 7-Day Forecast Row
    if (settings.showDailyForecast) {
      canvas.drawLine(contentLeft, y + rowGap * 0.45f, contentRight, y + rowGap * 0.45f, dividerPaint)
      y += rowGap

      val dailyItems = snapshot?.dailyForecasts.orEmpty().take(colCount)
      val dailyY = y + 2f * unit * heightScale

      for (i in 0 until colCount) {
        val cx = contentLeft + colWidth * i + colWidth * 0.5f
        val d = dailyItems.getOrNull(i)
        val label = d?.dayShortTr ?: "---"
        val cond = d?.condition ?: condition

        canvas.drawText(label, cx, dailyY + slotLabelPaint.textSize, slotLabelPaint)
        val icTop = dailyY + slotLabelPaint.textSize + 3f * unit * heightScale
        drawAnimatedIcon(
          canvas = canvas,
          left = cx - stripIconSize * 0.5f,
          top = icTop,
          size = stripIconSize,
          condition = cond,
          isDay = true,
          phaseOffset = (baseAnimPhase + i * 0.17f + 0.08f) % 1f,
          moonPhaseFraction = moonPhase,
        )
        val baseline = icTop + stripIconSize + slotValuePaint.textSize + 1f * unit * heightScale
        val maxStr = if (d != null) settings.tempUnit.formatShort(d.tempMaxC) else "--"
        val slashStr = "/"
        val minStr = if (d != null) settings.tempUnit.formatShort(d.tempMinC) else "--"
        val totalW =
          slotValuePaint.measureText(maxStr) +
            slotValuePaint.measureText(slashStr) +
            slotValuePaint.measureText(minStr)
        val prevAlign = slotValuePaint.textAlign
        slotValuePaint.textAlign = Paint.Align.LEFT
        var curX = cx - totalW * 0.5f
        slotValuePaint.color = TemperatureColorScale.HIGH_TEMP_RED_ARGB
        canvas.drawText(maxStr, curX, baseline, slotValuePaint)
        curX += slotValuePaint.measureText(maxStr)
        slotValuePaint.color = AndroidColor.argb(190, 226, 232, 240)
        canvas.drawText(slashStr, curX, baseline, slotValuePaint)
        curX += slotValuePaint.measureText(slashStr)
        slotValuePaint.color = TemperatureColorScale.LOW_TEMP_BLUE_ARGB
        canvas.drawText(minStr, curX, baseline, slotValuePaint)
        slotValuePaint.textAlign = prevAlign
      }
    }
  }

  /**
   * Draws a sleek, translucent frosted pill near the lower center of the wallpaper
   * for transient gesture feedback (e.g. "Güncelleniyor...", "Bekleyin (18 sn)", "📍 Ankara").
   */
  fun drawStatusToast(
    canvas: Canvas,
    width: Float,
    height: Float,
    message: String,
    alphaFraction: Float,
  ) {
    val clean = message.trim()
    val a = alphaFraction.coerceIn(0f, 1f)
    if (clean.isEmpty() || a <= 0.01f || width <= 10f || height <= 10f) return

    val unit = (minOf(width, height * 0.62f) / 400f).coerceAtLeast(0.6f)
    val toastTextPaint = alertTextPaint
    val prevSize = toastTextPaint.textSize
    val prevColor = toastTextPaint.color
    val prevAlign = toastTextPaint.textAlign

    toastTextPaint.textSize = 13.5f * unit
    toastTextPaint.textAlign = Paint.Align.CENTER
    toastTextPaint.color = AndroidColor.argb((a * 250f).toInt(), 248, 250, 252)

    val maxW = (width * 0.80f).coerceAtLeast(80f)
    val textW = toastTextPaint.measureText(clean).coerceAtMost(maxW - 28f * unit)
    val pillW = (textW + 30f * unit).coerceAtMost(maxW)
    val fm = toastTextPaint.fontMetrics
    val pillH = (-fm.ascent + fm.descent) + 18f * unit
    val cx = width * 0.5f
    val cy = height * 0.62f

    badgeRect.set(cx - pillW * 0.5f, cy - pillH * 0.5f, cx + pillW * 0.5f, cy + pillH * 0.5f)
    panelPaint.color = AndroidColor.argb((a * 200f).toInt(), 8, 16, 34)
    canvas.drawRoundRect(badgeRect, pillH * 0.5f, pillH * 0.5f, panelPaint)

    dividerPaint.color = AndroidColor.argb((a * 92f).toInt(), 186, 230, 253)
    dividerPaint.strokeWidth = (1.1f * unit).coerceAtLeast(1f)
    val prevStyle = dividerPaint.style
    dividerPaint.style = Paint.Style.STROKE
    canvas.drawRoundRect(badgeRect, pillH * 0.5f, pillH * 0.5f, dividerPaint)
    dividerPaint.style = prevStyle

    val baseline = cy - (fm.ascent + fm.descent) * 0.5f
    val fitted =
      if (toastTextPaint.measureText(clean) > maxW - 24f * unit) {
        wrapBannerLines(clean, toastTextPaint, maxW - 24f * unit, 1).firstOrNull() ?: clean
      } else {
        clean
      }
    canvas.drawText(fitted, cx, baseline, toastTextPaint)

    toastTextPaint.textSize = prevSize
    toastTextPaint.color = prevColor
    toastTextPaint.textAlign = prevAlign
  }

  private fun resolveBannerText(
    snapshot: CityWeatherSnapshot?,
    settings: WidgetSettings,
    nowMillis: Long,
    newsHeadlines: List<NewsHeadline>,
  ): String? {
    val intervalMs = settings.bannerRotationSeconds.coerceIn(3, 15) * 1000L
    val alertText =
      if (settings.showWeatherAlerts) snapshot?.weatherAlertTr(settings.tempUnit) else null
    val countdownText = resolveBannerCountdownLine(snapshot, settings, nowMillis, intervalMs)
    val items = buildList {
      if (!alertText.isNullOrBlank()) add(alertText)
      if (!countdownText.isNullOrBlank()) add(countdownText)
      if (settings.showBreakingNewsInBanner && newsHeadlines.isNotEmpty()) {
        val strings = AppStrings.forLanguage(settings.appLanguage)
        val newsIdx = ((nowMillis / intervalMs) % newsHeadlines.size).toInt().coerceIn(0, newsHeadlines.lastIndex)
        val headline = newsHeadlines[newsIdx]
        val catLabel = NewsCategory.fromId(headline.categoryId)?.let { strings.categoryLabel(it) }
        add(headline.formattedBannerLine(categoryLabel = catLabel, localCityName = snapshot?.name))
      }
    }
    if (items.isEmpty()) return null
    val idx = ((nowMillis / intervalMs) % items.size).toInt().coerceIn(0, items.lastIndex)
    return items[idx]
  }

  private fun resolveBannerCountdownLine(
    snapshot: CityWeatherSnapshot?,
    settings: WidgetSettings,
    nowMillis: Long,
    intervalMs: Long,
  ): String? {
    val utcOffset = snapshot?.utcOffsetSeconds ?: 10800
    val holidayLine =
      if (settings.showTurkeyHolidays) {
        TurkeyHolidays.formatSummaryLine(nowMillis = nowMillis, utcOffsetSeconds = utcOffset)
      } else {
        null
      }
    val customLine =
      CustomCountdown.formatLine(
        title = settings.customCountdownTitle,
        dateIso = settings.customCountdownDateIso,
        nowMillis = nowMillis,
        utcOffsetSeconds = utcOffset,
      )
    return when (settings.countdownMode) {
      CountdownMode.HOLIDAYS -> holidayLine
      CountdownMode.CUSTOM -> customLine ?: holidayLine
      CountdownMode.ALTERNATE -> {
        if (customLine == null) holidayLine
        else if (holidayLine == null) customLine
        else if (((nowMillis / intervalMs) % 2L) == 0L) holidayLine
        else customLine
      }
    }
  }

  private fun splitClockDisplayParts(timeStr: String): Triple<String, String, String> {
    val trimmed = timeStr.trim()
    val spaceIdx = trimmed.indexOf(' ')
    val core = if (spaceIdx >= 0) trimmed.substring(0, spaceIdx) else trimmed
    val suffix = if (spaceIdx >= 0) trimmed.substring(spaceIdx + 1).trim() else ""
    val parts = core.split(':')
    return if (parts.size == 3) {
      Triple("${parts[0]}:${parts[1]}", ":${parts[2]}", suffix)
    } else {
      Triple(core, "", suffix)
    }
  }

  /**
   * Preview-only translucent outline of typical Android home screen app icon rows & dock
   * so users can align the Live Wallpaper HUD cleanly without overlapping icons.
   */
  private fun drawPhoneLayoutGuide(canvas: Canvas, w: Float, h: Float) {
    val cols = 4
    val marginX = w * 0.08f
    val gridW = w - marginX * 2f
    val cellW = gridW / cols
    val iconSize = (cellW * 0.56f).coerceAtMost(h * 0.10f)
    val corner = iconSize * 0.24f
    guideStrokePaint.strokeWidth = (w / 240f).coerceAtLeast(1.2f)

    // Bottom 2 sample app icon rows + dock row
    val rowsY = floatArrayOf(h * 0.65f, h * 0.77f, h * 0.90f)
    rowsY.forEachIndexed { rIdx, cy ->
      if (rIdx == 2) {
        guideRect.set(marginX - w * 0.02f, cy - iconSize * 0.66f, w - marginX + w * 0.02f, cy + iconSize * 0.66f)
        canvas.drawRoundRect(guideRect, corner * 1.4f, corner * 1.4f, guideFillPaint)
      }
      for (c in 0 until cols) {
        val cx = marginX + cellW * c + cellW * 0.5f
        guideRect.set(cx - iconSize * 0.5f, cy - iconSize * 0.5f, cx + iconSize * 0.5f, cy + iconSize * 0.5f)
        canvas.drawRoundRect(guideRect, corner, corner, guideStrokePaint)
      }
    }
  }

  companion object {
    val UNIFIED_BANNER_BG_COLOR: Int = AndroidColor.argb(148, 180, 83, 9)
    val UNIFIED_BANNER_TEXT_COLOR: Int = AndroidColor.rgb(254, 243, 199)

    /**
     * Wraps [text] cleanly onto at most [maxLines] lines fitting within [maxWidthPx]
     * using [paint], ellipsizing the final line if remaining content overflows.
     */
    fun wrapBannerLines(
      text: String,
      paint: Paint,
      maxWidthPx: Float,
      maxLines: Int,
    ): List<String> {
      val clean = text.replace('\n', ' ').replace(Regex("\\s+"), " ").trim()
      if (clean.isEmpty()) return emptyList()
      val safeMaxLines = maxLines.coerceIn(1, 3)
      val safeMaxW = maxWidthPx.coerceAtLeast(24f)

      fun ellipsizeLine(raw: String): String {
        if (paint.measureText(raw) <= safeMaxW) return raw
        var end = raw.length
        while (end > 1 && paint.measureText("${raw.substring(0, end).trimEnd()}…") > safeMaxW) {
          end--
        }
        return "${raw.substring(0, end).trimEnd()}…"
      }

      if (safeMaxLines == 1 || paint.measureText(clean) <= safeMaxW) {
        return listOf(ellipsizeLine(clean))
      }

      val words = clean.split(' ')
      val lines = mutableListOf<String>()
      var current = ""
      var idx = 0
      while (idx < words.size) {
        val word = words[idx]
        val candidate = if (current.isEmpty()) word else "$current $word"
        if (paint.measureText(candidate) <= safeMaxW) {
          current = candidate
          idx++
        } else if (lines.size == safeMaxLines - 1) {
          val remaining = buildString {
            if (current.isNotEmpty()) append(current).append(' ')
            append(words.subList(idx, words.size).joinToString(" "))
          }
          lines.add(ellipsizeLine(remaining))
          return lines
        } else {
          if (current.isNotEmpty()) {
            lines.add(current)
            current = ""
          } else {
            // Single oversized word: split by character width
            var cut = word.length
            while (cut > 1 && paint.measureText(word.substring(0, cut)) > safeMaxW) {
              cut--
            }
            lines.add(word.substring(0, cut))
            current = word.substring(cut)
            idx++
          }
        }
      }
      if (current.isNotEmpty() && lines.size < safeMaxLines) {
        lines.add(ellipsizeLine(current))
      }
      return lines.ifEmpty { listOf(ellipsizeLine(clean)) }
    }
  }
}
