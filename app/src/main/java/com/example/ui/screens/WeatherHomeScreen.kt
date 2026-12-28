package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.AqiUtils
import com.example.data.local.ClockFontStyle
import com.example.data.local.LocalAppStrings
import com.example.data.local.WidgetSettings
import com.example.data.model.CityWeatherSnapshot
import com.example.data.model.CountdownMode
import com.example.data.model.CustomCountdown
import com.example.data.model.DailyForecast
import com.example.data.model.HourlyForecast
import com.example.data.model.NewsCategory
import com.example.data.model.NewsHeadline
import com.example.data.model.Season
import com.example.data.model.TimeOfDayPhase
import com.example.data.model.TurkeyHolidays
import com.example.data.model.WeatherCondition
import com.example.ui.weather3d.RealisticWeatherIcon
import com.example.ui.weather3d.TemperatureColorScale
import com.example.ui.weather3d.Weather3dSceneCanvas
import com.example.ui.weather3d.WeatherMiniIcons
import com.example.ui.weather3d.rememberDeviceTiltParallax
import kotlin.math.roundToInt

@Composable
fun WeatherHomeScreen(
  cities: List<CityWeatherSnapshot>,
  selectedCity: CityWeatherSnapshot?,
  settings: WidgetSettings,
  nowMillis: Long,
  isRefreshing: Boolean,
  onSelectCity: (Long) -> Unit,
  onRefresh: () -> Unit,
  onLaunch3dScreen: () -> Unit,
  onSetLiveWallpaper: () -> Unit,
  newsHeadlines: List<NewsHeadline> = emptyList(),
  modifier: Modifier = Modifier,
) {
  val strings = LocalAppStrings.current
  val condition = selectedCity?.condition ?: WeatherCondition.PARTLY_CLOUDY
  val phase = selectedCity?.currentPhase(nowMillis) ?: TimeOfDayPhase.AFTERNOON
  val isDay = selectedCity?.isDay ?: !phase.isNightLike
  val showMoon = selectedCity?.isAfterSunset(nowMillis) ?: phase.isNightLike
  val windSpeedKmh = selectedCity?.windSpeedKmh?.toFloat() ?: 12f
  val season = selectedCity?.currentSeason(nowMillis) ?: Season.fromDate(nowMillis)
  val tiltState = rememberDeviceTiltParallax(
    enabled = settings.enableGyroParallax,
    strength = settings.gyroParallaxStrength,
  )
  val (tiltX, tiltY) = tiltState.value
  var detailHourly by remember { mutableStateOf<HourlyForecast?>(null) }
  var detailDaily by remember { mutableStateOf<DailyForecast?>(null) }
  val miniIconTransition = rememberInfiniteTransition(label = "mini_icons_anim")
  val miniIconAnimState = miniIconTransition.animateFloat(
    initialValue = 0f,
    targetValue = 2.4f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 2400, easing = LinearEasing),
      repeatMode = RepeatMode.Restart,
    ),
    label = "mini_icons_phase",
  )
  val (clockFontFamily, clockFontWeight) =
    when (settings.clockFontStyle) {
      ClockFontStyle.BOLD -> FontFamily.Default to FontWeight.Bold
      ClockFontStyle.MODERN_LIGHT -> FontFamily.SansSerif to FontWeight.Light
      ClockFontStyle.SERIF -> FontFamily.Serif to FontWeight.Bold
      ClockFontStyle.MONO -> FontFamily.Monospace to FontWeight.Bold
    }

  Box(modifier = modifier.fillMaxSize()) {
    Weather3dSceneCanvas(
      condition = condition,
      phase = phase,
      intensity = settings.overlay3dIntensity,
      drawSkyBackdrop = true,
      nowMillis = nowMillis,
      sunriseLabel = null,
      sunsetLabel = null,
      showMoon = showMoon,
      windSpeedKmh = windSpeedKmh,
      season = season,
      horizonStyle = settings.horizonStyle,
      amoledNightMode = settings.amoledNightMode,
      enableGlassDrops = settings.enableGlassDrops,
      enableNightAurora = settings.enableNightAurora,
      parallaxX = tiltX,
      parallaxY = tiltY,
      celestialSizeScale = settings.celestialSizeScale,
      targetFps = settings.wallpaperTargetFps,
      modifier = Modifier.fillMaxSize(),
    )

    Column(
      modifier = Modifier
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 14.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .widthIn(max = 760.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        // Top action row: City switcher pills + Refresh
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
            modifier = Modifier
              .weight(1f)
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            cities.forEach { city ->
              val isSel = city.cityId == selectedCity?.cityId
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                  .clip(RoundedCornerShape(50))
                  .background(
                    if (isSel) Color(0x55FFFFFF) else Color(0x26081224),
                  )
                  .border(
                    width = 1.dp,
                    color = if (isSel) Color(0xAAFFFFFF) else Color(0x33FFFFFF),
                    shape = RoundedCornerShape(50),
                  )
                  .clickable { onSelectCity(city.cityId) }
                  .padding(horizontal = 14.dp, vertical = 10.dp),
              ) {
                Text(
                  text = city.name,
                  style = MaterialTheme.typography.labelLarge,
                  color = Color.White,
                )
              }
            }
          }

          Spacer(modifier = Modifier.width(8.dp))

          IconButton(
            onClick = onRefresh,
            modifier = Modifier
              .background(Color(0x33081224), CircleShape)
              .testTag("home_refresh_button"),
          ) {
            if (isRefreshing) {
              CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                color = Color.White,
                strokeWidth = 2.dp,
              )
            } else {
              Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = "Yenile",
                tint = Color.White,
              )
            }
          }
        }

        // Hero Weather & Time Card
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .background(Color(0x45081224), RoundedCornerShape(28.dp))
            .border(1.dp, Color(0x40FFFFFF), RoundedCornerShape(28.dp))
            .padding(20.dp),
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            val activeClockColor =
              Color(TemperatureColorScale.resolveClockColorArgb(settings, selectedCity?.apparentTempC))
            val mainTempValue = if (settings.showOnlyFeelsLike) selectedCity?.apparentTempC else selectedCity?.currentTempC
            val mainTempColor =
              TemperatureColorScale.resolveTempColor(settings, mainTempValue, Color.White)
            val feelsTempColor =
              TemperatureColorScale.resolveTempColor(settings, selectedCity?.apparentTempC, activeClockColor)

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
              val localTimeStr =
                selectedCity?.formattedLocalTime(
                  settings.use24HourClock,
                  nowMillis,
                  showSeconds = settings.showSeconds,
                ) ?: "--:--"
              val spaceIdx = localTimeStr.trim().indexOf(' ')
              val timeCore = if (spaceIdx >= 0) localTimeStr.trim().substring(0, spaceIdx) else localTimeStr.trim()
              val timeSuffix = if (spaceIdx >= 0) localTimeStr.trim().substring(spaceIdx + 1).trim() else ""
              val timeParts = timeCore.split(':')
              val timeMain = if (timeParts.size == 3) "${timeParts[0]}:${timeParts[1]}" else timeCore
              val timeSec = if (timeParts.size == 3) ":${timeParts[2]}" else ""

              // Keep clock : temp : seconds : feels-like strictly 1 : 1 : 2/3 : 2/3 without overflow
              val baseClockSp = 40f * settings.clockSizeScale.coerceIn(0.70f, 1.45f)
              val tempStr = mainTempValue?.let { settings.tempUnit.formatShort(it) } ?: "--°"
              val feelsStr =
                if (settings.showOnlyFeelsLike) ""
                else selectedCity?.let { settings.tempUnit.formatShort(it.apparentTempC) } ?: "--°"
              val estimatedChars =
                timeMain.length * 0.62f +
                  timeSec.length * 0.42f +
                  (if (timeSuffix.isNotEmpty()) (timeSuffix.length + 1) * 0.28f else 0f) +
                  tempStr.length * 0.60f +
                  (if (feelsStr.isNotEmpty()) feelsStr.length * 0.42f else 0f) +
                  1.1f
              val maxFitSp = ((maxWidth.value - 8f) / estimatedChars).coerceAtLeast(18f)
              val clockFontSize = minOf(baseClockSp, maxFitSp).sp
              val secondaryFontSize = clockFontSize * (2f / 3f)
              val suffixFontSize = clockFontSize * 0.38f

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = buildAnnotatedString {
                      append(timeMain)
                      if (timeSec.isNotEmpty()) {
                        withStyle(SpanStyle(fontSize = secondaryFontSize)) {
                          append(timeSec)
                        }
                      }
                      if (timeSuffix.isNotEmpty()) {
                        withStyle(SpanStyle(fontSize = suffixFontSize)) {
                          append(" $timeSuffix")
                        }
                      }
                    },
                    style = MaterialTheme.typography.displayMedium.copy(
                      fontSize = clockFontSize,
                      lineHeight = clockFontSize * 1.08f,
                      fontFamily = clockFontFamily,
                      fontWeight = clockFontWeight,
                    ),
                    color = activeClockColor,
                    maxLines = 1,
                    softWrap = false,
                  )
                  Spacer(modifier = Modifier.height(2.dp))
                  Text(
                    text = selectedCity?.formattedLocalDayName(nowMillis) ?: "",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color(0xFFF1F5F9),
                  )
                  Text(
                    text = selectedCity?.formattedLocalDateOnly(
                      nowMillis,
                      showYear = settings.showYearInDate,
                    ) ?: "",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFE2E8F0),
                  )
                  Spacer(modifier = Modifier.height(3.dp))
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                  ) {
                    MiniWeatherIcon(size = 15.dp) { c, cx, cy, s ->
                      WeatherMiniIcons.drawLocationPin(c, cx, cy, s, miniIconAnimState.value)
                    }
                    Text(
                      text = selectedCity?.name ?: "İstanbul",
                      style = MaterialTheme.typography.titleMedium,
                      color = Color.White,
                      maxLines = 1,
                    )
                  }
                  val subArea = selectedCity?.adminArea?.takeIf {
                    it.isNotBlank() && !it.equals(selectedCity.name, ignoreCase = true)
                  }
                  if (subArea != null) {
                    Text(
                      text = subArea,
                      style = MaterialTheme.typography.labelMedium,
                      color = Color(0xCCFFFFFF),
                      maxLines = 1,
                    )
                  }
                  val sunriseHm = selectedCity?.formattedSunrise()
                  val sunsetHm = selectedCity?.formattedSunset()
                  if (sunriseHm != null || sunsetHm != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                      if (sunriseHm != null) {
                        Row(
                          verticalAlignment = Alignment.CenterVertically,
                          horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                          MiniWeatherIcon(size = 14.dp) { c, cx, cy, s ->
                            WeatherMiniIcons.drawSunriseSun(c, cx, cy, s, miniIconAnimState.value)
                          }
                          Text(
                            text = sunriseHm,
                            style = MaterialTheme.typography.labelMedium.copy(lineHeight = 16.sp),
                            color = TemperatureColorScale.SUNRISE_GOLD,
                            maxLines = 1,
                          )
                        }
                      }
                      if (sunsetHm != null) {
                        Row(
                          verticalAlignment = Alignment.CenterVertically,
                          horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                          MiniWeatherIcon(size = 14.dp) { c, cx, cy, s ->
                            WeatherMiniIcons.drawSunsetFullMoon(c, cx, cy, s, miniIconAnimState.value)
                          }
                          Text(
                            text = sunsetHm,
                            style = MaterialTheme.typography.labelMedium.copy(lineHeight = 16.sp),
                            color = TemperatureColorScale.LOW_TEMP_BLUE,
                            maxLines = 1,
                          )
                        }
                      }
                    }
                  }
                }

                Column(horizontalAlignment = Alignment.End) {
                  if (settings.showCurrentWeatherIcon) {
                    RealisticWeatherIcon(
                      condition = condition,
                      isDay = isDay,
                      size = 76.dp,
                      animate = true,
                    )
                  }
                  Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    Text(
                      text = tempStr,
                      style = MaterialTheme.typography.displayMedium.copy(
                        fontSize = clockFontSize,
                        lineHeight = clockFontSize * 1.08f,
                        fontFamily = clockFontFamily,
                        fontWeight = clockFontWeight,
                      ),
                      color = mainTempColor,
                      maxLines = 1,
                      softWrap = false,
                    )
                    if (feelsStr.isNotEmpty()) {
                      Text(
                        text = feelsStr,
                        style = MaterialTheme.typography.displayMedium.copy(
                          fontSize = secondaryFontSize,
                          lineHeight = secondaryFontSize * 1.08f,
                          fontFamily = clockFontFamily,
                          fontWeight = clockFontWeight,
                        ),
                        color = feelsTempColor,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(bottom = 2.dp),
                      )
                    }
                  }
                  val todayForecast = selectedCity?.dailyForecasts?.firstOrNull()
                  Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                      text = if (todayForecast != null) "↑${settings.tempUnit.formatShort(todayForecast.tempMaxC)}" else "↑--°",
                      style = MaterialTheme.typography.labelLarge,
                      color = TemperatureColorScale.HIGH_TEMP_RED,
                    )
                    Text(
                      text = if (todayForecast != null) "↓${settings.tempUnit.formatShort(todayForecast.tempMinC)}" else "↓--°",
                      style = MaterialTheme.typography.labelLarge,
                      color = TemperatureColorScale.LOW_TEMP_BLUE,
                    )
                  }
                  Spacer(modifier = Modifier.height(2.dp))
                  Text(
                    text = strings.conditionLabel(condition),
                    style = MaterialTheme.typography.labelLarge,
                    color = Color(0xFFBAE6FD),
                  )
                  Spacer(modifier = Modifier.height(2.dp))
                  if (settings.showExtraMetricsRow && selectedCity != null && (selectedCity.uvIndex != null || selectedCity.airQualityIndex != null)) {
                    Row(
                      horizontalArrangement = Arrangement.spacedBy(5.dp),
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      selectedCity.uvIndex?.let { uv ->
                        Row(
                          verticalAlignment = Alignment.CenterVertically,
                          horizontalArrangement = Arrangement.spacedBy(1.5.dp),
                        ) {
                          MiniWeatherIcon(size = 12.dp) { c, cx, cy, s ->
                            WeatherMiniIcons.drawUvFlame(c, cx, cy, s, miniIconAnimState.value)
                          }
                          Text(
                            text = "${uv.roundToInt()}",
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp),
                            color = Color(0xFFE0F2FE),
                            maxLines = 1,
                            softWrap = false,
                          )
                        }
                      }
                      selectedCity.airQualityIndex?.let { aqi ->
                        Row(
                          verticalAlignment = Alignment.CenterVertically,
                          horizontalArrangement = Arrangement.spacedBy(1.5.dp),
                        ) {
                          MiniWeatherIcon(size = 12.dp) { c, cx, cy, s ->
                            WeatherMiniIcons.drawAqiLeaf(c, cx, cy, s, AqiUtils.colorArgb(aqi), miniIconAnimState.value)
                          }
                          Text(
                            text = "$aqi (${strings.aqiLabel(aqi)})",
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp),
                            color = Color(0xFFE0F2FE),
                            maxLines = 1,
                            softWrap = false,
                          )
                        }
                      }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                  }
                  Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                      MiniWeatherIcon(size = 13.dp) { c, cx, cy, s ->
                        WeatherMiniIcons.drawWindSwirl(c, cx, cy, s, miniIconAnimState.value)
                      }
                      Text(
                        text = selectedCity?.let { settings.windUnit.format(it.windSpeedKmh) }
                          ?: "-- ${settings.windUnit.suffix}",
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp),
                        color = Color(0xFFBAE6FD),
                        maxLines = 1,
                        softWrap = false,
                      )
                      selectedCity?.windDirectionDeg?.let { deg ->
                        MiniWeatherIcon(size = 12.dp) { c, cx, cy, s ->
                          WeatherMiniIcons.drawWindDirectionArrow(c, cx, cy, s, deg, miniIconAnimState.value)
                        }
                      }
                    }
                    if (settings.showExtraMetricsRow && selectedCity != null) {
                      Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(1.5.dp),
                      ) {
                        MiniWeatherIcon(size = 12.dp) { c, cx, cy, s ->
                          WeatherMiniIcons.drawWaterDrop(c, cx, cy, s, miniIconAnimState.value)
                        }
                        Text(
                          text = "%${selectedCity.humidityPercent}",
                          style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp),
                          color = Color(0xFFE0F2FE),
                          maxLines = 1,
                          softWrap = false,
                        )
                      }
                    }
                  }
                }
              }
            }

            // Unified alternating weather alert & official holiday/countdown banner (same color)
            val utcOffset = selectedCity?.utcOffsetSeconds ?: 10800
            val alertMsg = if (settings.showWeatherAlerts) selectedCity?.weatherAlertTr(settings.tempUnit) else null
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
            val bannerIntervalMs = settings.bannerRotationSeconds.coerceIn(3, 15) * 1000L
            val countdownLine =
              when (settings.countdownMode) {
                CountdownMode.HOLIDAYS -> holidayLine
                CountdownMode.CUSTOM -> customLine ?: holidayLine
                CountdownMode.ALTERNATE -> {
                  if (customLine == null) holidayLine
                  else if (holidayLine == null) customLine
                  else if (((nowMillis / bannerIntervalMs) % 2L) == 0L) holidayLine
                  else customLine
                }
              }
            val bannerItems = buildList {
              if (!alertMsg.isNullOrBlank()) add(alertMsg)
              if (!countdownLine.isNullOrBlank()) add(countdownLine)
              if (settings.showBreakingNewsInBanner && newsHeadlines.isNotEmpty()) {
                val nIdx = ((nowMillis / bannerIntervalMs) % newsHeadlines.size).toInt().coerceIn(0, newsHeadlines.lastIndex)
                val headline = newsHeadlines[nIdx]
                val catLabel = NewsCategory.fromId(headline.categoryId)?.let { strings.categoryLabel(it) }
                add(headline.formattedBannerLine(categoryLabel = catLabel, localCityName = selectedCity?.name))
              }
            }
            val bannerText =
              if (bannerItems.isEmpty()) null
              else bannerItems[((nowMillis / bannerIntervalMs) % bannerItems.size).toInt().coerceIn(0, bannerItems.lastIndex)]
            if (bannerText != null) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .background(Color(0x99B45309), RoundedCornerShape(14.dp))
                  .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.Center,
              ) {
                Text(
                  text = bannerText,
                  style = MaterialTheme.typography.labelLarge,
                  color = Color(0xFFFEF3C7),
                  maxLines = settings.bannerMaxLines.coerceIn(1, 3),
                  overflow = TextOverflow.Ellipsis,
                  textAlign = TextAlign.Center,
                )
              }
            }

            // Season, phase & optional AQI / pressure strip
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .background(Color(0x28FFFFFF), RoundedCornerShape(18.dp))
                .padding(horizontal = 16.dp, vertical = 10.dp),
              horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
              WeatherMetricPill(
                icon = Icons.Rounded.AutoAwesome,
                label = season.labelTr,
                value = phase.labelTr,
              )
              selectedCity?.airQualityIndex?.let { aqi ->
                WeatherMetricPill(
                  icon = Icons.Rounded.AutoAwesome,
                  label = strings.airQualityLabel,
                  value = "$aqi • ${strings.aqiLabel(aqi)}",
                )
              } ?: selectedCity?.pressureHpa?.let { p ->
                WeatherMetricPill(
                  icon = Icons.Rounded.AutoAwesome,
                  label = strings.pressureLabel,
                  value = "${p.roundToInt()} hPa",
                )
              }
            }

            val updatedStr = selectedCity?.formattedLastUpdated(nowMillis)
            val sourceLine = buildList {
              add("${strings.sourcePrefix}: ${selectedCity?.providerName ?: settings.weatherProvider.displayName}")
              if (!updatedStr.isNullOrBlank()) add(updatedStr)
            }.joinToString("  •  ")
            Text(
              text = sourceLine,
              style = MaterialTheme.typography.labelMedium,
              color = Color(0xFFCBD5E1),
            )

            // Activate smooth 60fps full-screen Live Wallpaper behind home screen icons
            Button(
              onClick = onSetLiveWallpaper,
              contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
              colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xE6FFFFFF),
                contentColor = Color(0xFF081224),
              ),
              shape = RoundedCornerShape(18.dp),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("home_live_wallpaper_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.Wallpaper,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = strings.enableLiveWallpaper,
                style = MaterialTheme.typography.labelLarge,
              )
            }

            OutlinedButton(
              onClick = onLaunch3dScreen,
              contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
              border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x66FFFFFF)),
              colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
              shape = RoundedCornerShape(18.dp),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("launch_3d_screen_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = strings.inApp3dPreviewLabel,
                style = MaterialTheme.typography.labelLarge,
              )
            }
          }
        }

        // Hourly Forecast Strip
        val hourly = selectedCity?.hourlyForecasts.orEmpty()
        if (settings.showHourlyForecast && hourly.isNotEmpty()) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .background(Color(0x4D081224), RoundedCornerShape(28.dp))
              .border(1.dp, Color(0x38FFFFFF), RoundedCornerShape(28.dp))
              .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            HourlyTemperatureChart(
              items = hourly,
              settings = settings,
            )

            Row(
              modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              hourly.take(16).forEachIndexed { idx, item ->
                HourlyForecastChip(
                  item = item,
                  settings = settings,
                  phaseOffset = idx * 0.13f,
                  onClick = { detailHourly = item; detailDaily = null },
                )
              }
            }
          }
        }

        // Weekly 7-Day Forecast Card
        val weekly = selectedCity?.dailyForecasts.orEmpty()
        if (settings.showDailyForecast && weekly.isNotEmpty()) {
          val globalMin = weekly.minOf { it.tempMinC }.toFloat()
          val globalMax = weekly.maxOf { it.tempMaxC }.toFloat().coerceAtLeast(globalMin + 1f)

          Column(
            modifier = Modifier
              .fillMaxWidth()
              .background(Color(0x4D081224), RoundedCornerShape(28.dp))
              .border(1.dp, Color(0x38FFFFFF), RoundedCornerShape(28.dp))
              .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            weekly.forEachIndexed { idx, day ->
              WeeklyDayRow(
                day = day,
                settings = settings,
                globalMin = globalMin,
                globalMax = globalMax,
                phaseOffset = idx * 0.17f,
                onClick = { detailDaily = day; detailHourly = null },
              )
              if (idx < weekly.lastIndex) {
                HorizontalDivider(color = Color(0x1FFFFFFF))
              }
            }
          }
        }

        Spacer(modifier = Modifier.height(12.dp))
      }
    }

    if (detailHourly != null || detailDaily != null) {
      ForecastDetailSheet(
        city = selectedCity,
        hourly = detailHourly,
        daily = detailDaily,
        settings = settings,
        onDismiss = {
          detailHourly = null
          detailDaily = null
        },
      )
    }
  }
}

@Composable
private fun HourlyForecastChip(
  item: HourlyForecast,
  settings: WidgetSettings,
  phaseOffset: Float = 0f,
  onClick: () -> Unit = {},
) {
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(6.dp),
    modifier = Modifier
      .clip(RoundedCornerShape(18.dp))
      .background(Color(0x22FFFFFF), RoundedCornerShape(18.dp))
      .border(1.dp, Color(0x24FFFFFF), RoundedCornerShape(18.dp))
      .clickable(onClick = onClick)
      .padding(horizontal = 12.dp, vertical = 10.dp),
  ) {
    Text(
      text = item.hourLabel,
      style = MaterialTheme.typography.labelMedium,
      color = Color(0xFFE2E8F0),
    )
    RealisticWeatherIcon(
      condition = item.condition,
      isDay = item.isDay,
      size = 32.dp,
      phaseOffset = 0f,
      animate = false,
    )
    Text(
      text = settings.tempUnit.formatShort(item.tempC),
      style = MaterialTheme.typography.titleMedium,
      color = TemperatureColorScale.resolveTempColor(settings, item.tempC, Color.White),
    )
    if (settings.showHourlyPrecipProb && item.precipProbPercent >= 15) {
      Text(
        text = "%${item.precipProbPercent}",
        style = MaterialTheme.typography.labelMedium,
        color = Color(0xFF7DD3FC),
      )
    }
  }
}

@Composable
private fun WeatherMetricPill(
  icon: ImageVector,
  label: String,
  value: String,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Icon(
      imageVector = icon,
      contentDescription = label,
      tint = Color(0xFFBAE6FD),
      modifier = Modifier.size(18.dp),
    )
    Column {
      Text(
        text = label,
        style = MaterialTheme.typography.bodyMedium,
        color = Color(0xFFCBD5E1),
      )
      Text(
        text = value,
        style = MaterialTheme.typography.titleMedium,
        color = Color.White,
      )
    }
  }
}

@Composable
private fun WeeklyDayRow(
  day: DailyForecast,
  settings: WidgetSettings,
  globalMin: Float,
  globalMax: Float,
  phaseOffset: Float = 0f,
  onClick: () -> Unit = {},
) {
  val span = (globalMax - globalMin).coerceAtLeast(1f)
  val startFrac = ((day.tempMinC.toFloat() - globalMin) / span).coerceIn(0f, 1f)
  val endFrac = ((day.tempMaxC.toFloat() - globalMin) / span).coerceIn(startFrac + 0.08f, 1f)

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(14.dp))
      .clickable(onClick = onClick)
      .padding(vertical = 6.dp, horizontal = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = day.dayFullTr,
      style = MaterialTheme.typography.bodyLarge,
      color = Color.White,
      modifier = Modifier.weight(1.25f),
    )

    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.width(66.dp),
      horizontalArrangement = Arrangement.Center,
    ) {
      RealisticWeatherIcon(
        condition = day.condition,
        isDay = true,
        size = 30.dp,
        phaseOffset = 0f,
        animate = false,
      )
      if (day.precipProbPercent >= 15) {
        Text(
          text = "%${day.precipProbPercent}",
          style = MaterialTheme.typography.labelMedium,
          color = Color(0xFF7DD3FC),
        )
      }
    }

    Text(
      text = settings.tempUnit.formatShort(day.tempMinC),
      style = MaterialTheme.typography.labelMedium,
      color = TemperatureColorScale.LOW_TEMP_BLUE,
      modifier = Modifier.width(34.dp),
    )

    Box(
      modifier = Modifier
        .weight(1f)
        .height(7.dp)
        .clip(RoundedCornerShape(50))
        .background(Color(0x28FFFFFF)),
    ) {
      Row(modifier = Modifier.fillMaxSize()) {
        if (startFrac > 0.01f) {
          Spacer(modifier = Modifier.weight(startFrac))
        }
        Box(
          modifier = Modifier
            .weight((endFrac - startFrac).coerceAtLeast(0.08f))
            .height(7.dp)
            .clip(RoundedCornerShape(50))
            .background(
              Brush.horizontalGradient(
                colors = listOf(
                  TemperatureColorScale.LOW_TEMP_BLUE,
                  TemperatureColorScale.HIGH_TEMP_RED,
                ),
              ),
            ),
        )
        val tail = (1f - endFrac).coerceAtLeast(0f)
        if (tail > 0.01f) {
          Spacer(modifier = Modifier.weight(tail))
        }
      }
    }

    Spacer(modifier = Modifier.width(8.dp))

    Text(
      text = settings.tempUnit.formatShort(day.tempMaxC),
      style = MaterialTheme.typography.titleMedium,
      color = TemperatureColorScale.HIGH_TEMP_RED,
      modifier = Modifier.width(36.dp),
    )
  }
}

@Composable
private fun MiniWeatherIcon(
  size: Dp,
  drawIcon: (android.graphics.Canvas, Float, Float, Float) -> Unit,
) {
  Canvas(modifier = Modifier.size(size)) {
    drawIntoCanvas { canvas ->
      drawIcon(canvas.nativeCanvas, this.size.width * 0.5f, this.size.height * 0.5f, this.size.minDimension)
    }
  }
}
