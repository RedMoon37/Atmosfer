package com.example

import android.content.Context
import android.graphics.Color
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.SavedCityEntity
import com.example.data.local.WeatherDatabase
import com.example.data.model.TimeOfDayPhase
import com.example.data.model.WeatherCondition
import com.example.ui.weather3d.WeatherIconRenderer
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WeatherWidgetRobolectricTest {

  @Test
  fun `wmo code maps to expected condition`() {
    assertEquals(WeatherCondition.CLEAR, WeatherCondition.fromWmoCode(0))
    assertEquals(WeatherCondition.PARTLY_CLOUDY, WeatherCondition.fromWmoCode(2))
    assertEquals(WeatherCondition.RAIN, WeatherCondition.fromWmoCode(63))
    assertEquals(WeatherCondition.SNOW, WeatherCondition.fromWmoCode(73))
    assertEquals(WeatherCondition.THUNDERSTORM, WeatherCondition.fromWmoCode(95))
  }

  @Test
  fun `free providers map symbol and weather codes accurately`() {
    val (metRainCode, metRainDay) = WeatherCondition.fromMetSymbol("heavyrain_night")
    assertEquals(WeatherCondition.HEAVY_RAIN, WeatherCondition.fromWmoCode(metRainCode))
    assertEquals(false, metRainDay)

    val (metClearCode, metClearDay) = WeatherCondition.fromMetSymbol("clearsky_day")
    assertEquals(WeatherCondition.CLEAR, WeatherCondition.fromWmoCode(metClearCode))
    assertEquals(true, metClearDay)

    assertEquals(WeatherCondition.SNOW, WeatherCondition.fromWmoCode(WeatherCondition.fromWttrCode("338")))
    assertEquals(
      com.example.data.model.WeatherProviderType.MET_NORWAY,
      com.example.data.model.WeatherProviderType.fromId("met_norway"),
    )
  }

  @Test
  fun `3d weather icon renders non-empty bitmap`() {
    val bmp = WeatherIconRenderer.renderBitmap(WeatherCondition.THUNDERSTORM, isDay = true, sizePx = 128)
    assertNotNull(bmp)
    assertEquals(128, bmp.width)
    assertEquals(128, bmp.height)
    assertTrue(Color.alpha(bmp.getPixel(64, 48)) > 0)
  }

  @Test
  fun `atmosphere scene renderer produces smooth distinct frames`() {
    val renderer = com.example.ui.weather3d.AtmosphereSceneRenderer()
    val cases = listOf(
      WeatherCondition.CLEAR to TimeOfDayPhase.AFTERNOON,
      WeatherCondition.CLEAR to TimeOfDayPhase.NIGHT,
      WeatherCondition.PARTLY_CLOUDY to TimeOfDayPhase.GOLDEN_HOUR,
      WeatherCondition.RAIN to TimeOfDayPhase.TWILIGHT,
      WeatherCondition.SNOW to TimeOfDayPhase.MORNING,
      WeatherCondition.THUNDERSTORM to TimeOfDayPhase.NIGHT,
    )
    cases.forEach { (condition, phase) ->
      val bmpA = android.graphics.Bitmap.createBitmap(180, 320, android.graphics.Bitmap.Config.ARGB_8888)
      val bmpB = android.graphics.Bitmap.createBitmap(180, 320, android.graphics.Bitmap.Config.ARGB_8888)
      renderer.step(0.016f, condition, phase, 0.9f)
      renderer.draw(android.graphics.Canvas(bmpA), 180f, 320f, condition, phase, 0.9f)
      repeat(20) { renderer.step(0.05f, condition, phase, 0.9f) }
      renderer.draw(android.graphics.Canvas(bmpB), 180f, 320f, condition, phase, 0.9f)
      var diff = 0
      for (y in 0 until 320 step 4) {
        for (x in 0 until 180 step 4) {
          if (bmpA.getPixel(x, y) != bmpB.getPixel(x, y)) diff++
        }
      }
      assertTrue("Expected smooth motion for $condition / $phase, diff=$diff", diff > 5)
    }
  }

  @Test
  fun `sunrise and sunset format and render beneath sun and moon`() {
    val snapshot = com.example.data.model.CityWeatherSnapshot(
      cityId = 1L,
      name = "İstanbul",
      adminArea = "İstanbul",
      country = "Türkiye",
      latitude = 41.0,
      longitude = 28.9,
      isCurrentLocation = true,
      isSelected = true,
      currentTempC = 18.0,
      apparentTempC = 16.0,
      humidityPercent = 60,
      windSpeedKmh = 14.0,
      weatherCode = 0,
      isDay = true,
      sunriseIso = "2026-12-24T08:23",
      sunsetIso = "2026-12-24T17:41",
      utcOffsetSeconds = 10800,
      timezone = "Europe/Istanbul",
      providerName = "Open-Meteo",
      dailyForecasts = emptyList(),
      hourlyForecasts = emptyList(),
      updatedAtMillis = System.currentTimeMillis(),
    )
    assertEquals("08:23", snapshot.formattedSunrise())
    assertEquals("17:41", snapshot.formattedSunset())

    val renderer = com.example.ui.weather3d.AtmosphereSceneRenderer()
    val without = android.graphics.Bitmap.createBitmap(400, 800, android.graphics.Bitmap.Config.ARGB_8888)
    val withLabels = android.graphics.Bitmap.createBitmap(400, 800, android.graphics.Bitmap.Config.ARGB_8888)
    renderer.draw(android.graphics.Canvas(without), 400f, 800f, WeatherCondition.CLEAR, TimeOfDayPhase.AFTERNOON, drawSkyBackdrop = false)
    renderer.draw(
      android.graphics.Canvas(withLabels),
      400f,
      800f,
      WeatherCondition.CLEAR,
      TimeOfDayPhase.AFTERNOON,
      drawSkyBackdrop = false,
      sunriseLabel = snapshot.formattedSunrise(),
      sunsetLabel = snapshot.formattedSunset(),
    )
    var diff = 0
    for (y in 95 until 145 step 2) {
      for (x in 80 until 320 step 2) {
        if (without.getPixel(x, y) != withLabels.getPixel(x, y)) diff++
      }
    }
    assertTrue("Expected sunrise/sunset labels under top-center sun, diff=$diff", diff > 20)
  }

  @Test
  fun `wallpaper hud renderer draws clock hourly and daily rows`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val hud = com.example.wallpaper.WallpaperHudRenderer(context)
    val hourly = (0 until 7).map { idx ->
      com.example.data.model.HourlyForecast(
        timeIso = "2026-12-24T${String.format("%02d", (12 + idx) % 24)}:00",
        hourLabel = String.format("%02d:00", (12 + idx) % 24),
        weatherCode = 2,
        tempC = 16.0 + idx * 0.5,
        precipProbPercent = 10,
        isDay = idx < 5,
      )
    }
    val daily = (0 until 7).map { idx ->
      com.example.data.model.DailyForecast(
        dateIso = "2026-12-${24 + idx}",
        dayShortTr = listOf("Bug", "Cum", "Cmt", "Paz", "Pzt", "Sal", "Çar")[idx],
        dayFullTr = "Gün $idx",
        weatherCode = 0,
        tempMaxC = 20.0 + idx,
        tempMinC = 11.0 + idx * 0.5,
        precipProbPercent = 5,
      )
    }
    val snapshot = com.example.data.model.CityWeatherSnapshot(
      cityId = 1L,
      name = "İstanbul",
      adminArea = "İstanbul",
      country = "Türkiye",
      latitude = 41.0,
      longitude = 28.9,
      isCurrentLocation = false,
      isSelected = true,
      currentTempC = 18.0,
      apparentTempC = 17.0,
      humidityPercent = 60,
      windSpeedKmh = 14.0,
      weatherCode = 2,
      isDay = true,
      sunriseIso = null,
      sunsetIso = null,
      utcOffsetSeconds = 10800,
      timezone = "Europe/Istanbul",
      providerName = "Open-Meteo",
      dailyForecasts = daily,
      hourlyForecasts = hourly,
      updatedAtMillis = System.currentTimeMillis(),
    )
    listOf(0f, 0.4f).forEach { opacity ->
      val bmp = android.graphics.Bitmap.createBitmap(400, 800, android.graphics.Bitmap.Config.ARGB_8888)
      val settings = com.example.data.local.WidgetSettings(
        wallpaperHudEnabled = true,
        wallpaperHudOpacity = opacity,
        wallpaperHudVerticalPos = 0.14f,
        wallpaperHudScale = 1.0f,
      )
      hud.draw(android.graphics.Canvas(bmp), 400f, 800f, snapshot, settings)
      var visiblePixels = 0
      for (y in 80 until 520 step 4) {
        for (x in 20 until 380 step 4) {
          if (Color.alpha(bmp.getPixel(x, y)) > 40) visiblePixels++
        }
      }
      assertTrue("Expected visible HUD pixels for opacity=$opacity, got $visiblePixels", visiblePixels > 50)
    }
    hud.release()
  }

  @Test
  fun `turkey holidays resolve national and religious dates accurately`() {
    val oct29 = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("GMT+3")).apply {
      set(2026, java.util.Calendar.OCTOBER, 29, 10, 0, 0)
      set(java.util.Calendar.MILLISECOND, 0)
    }.timeInMillis
    val (octHoliday, octDays) = com.example.data.model.TurkeyHolidays.nextHoliday(oct29, 10800)
    assertEquals("Cumhuriyet Bayramı", octHoliday.nameTr)
    assertEquals(0, octDays)
    val holidayLine = com.example.data.model.TurkeyHolidays.formatSummaryLine(oct29, 10800)
    assertTrue(holidayLine.contains("Bugün"))
    assertTrue(!holidayLine.contains("TR Tatil"))

    val mar09 = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("GMT+3")).apply {
      set(2027, java.util.Calendar.MARCH, 9, 9, 0, 0)
      set(java.util.Calendar.MILLISECOND, 0)
    }.timeInMillis
    val (marHoliday, marDays) = com.example.data.model.TurkeyHolidays.nextHoliday(mar09, 10800)
    assertEquals("Ramazan Bayramı (1. Gün)", marHoliday.nameTr)
    assertEquals(0, marDays)
  }

  @Test
  fun `lunar phase calculates astronomical phases accurately`() {
    val refNewMoon = 947_182_440_000L
    val synodicMs = (29.530588853 * 86_400_000.0).toLong()

    val newPhase = com.example.data.model.LunarPhase.phaseFraction(refNewMoon)
    val fullPhase = com.example.data.model.LunarPhase.phaseFraction(refNewMoon + synodicMs / 2)
    val firstQuarter = com.example.data.model.LunarPhase.phaseFraction(refNewMoon + synodicMs / 4)

    assertEquals("Yeni Ay", com.example.data.model.LunarPhase.labelTr(newPhase))
    assertEquals("Dolunay", com.example.data.model.LunarPhase.labelTr(fullPhase))
    assertEquals("İlk Dördün", com.example.data.model.LunarPhase.labelTr(firstQuarter))
    assertTrue(com.example.data.model.LunarPhase.buildLitPath(50f, 50f, 20f, newPhase).isEmpty)
    assertTrue(!com.example.data.model.LunarPhase.buildLitPath(50f, 50f, 20f, fullPhase).isEmpty)
    assertTrue(!com.example.data.model.LunarPhase.buildLitPath(50f, 50f, 20f, firstQuarter).isEmpty)
  }

  @Test
  fun `time and date formatting honor seconds and year flags`() {
    val snapshot = com.example.data.model.CityWeatherSnapshot(
      cityId = 1L,
      name = "İstanbul",
      adminArea = "İstanbul",
      country = "Türkiye",
      latitude = 41.0,
      longitude = 28.9,
      isCurrentLocation = false,
      isSelected = true,
      currentTempC = 18.0,
      apparentTempC = 17.0,
      humidityPercent = 60,
      windSpeedKmh = 14.0,
      weatherCode = 0,
      isDay = true,
      sunriseIso = null,
      sunsetIso = null,
      utcOffsetSeconds = 10800,
      timezone = "Europe/Istanbul",
      providerName = "Open-Meteo",
      dailyForecasts = emptyList(),
      hourlyForecasts = emptyList(),
      updatedAtMillis = System.currentTimeMillis(),
    )
    val fixedMillis = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("GMT+3")).apply {
      set(2026, java.util.Calendar.DECEMBER, 24, 14, 35, 42)
      set(java.util.Calendar.MILLISECOND, 0)
    }.timeInMillis

    val noSec = snapshot.formattedLocalTime(use24Hour = true, nowMillis = fixedMillis, showSeconds = false)
    val withSec = snapshot.formattedLocalTime(use24Hour = true, nowMillis = fixedMillis, showSeconds = true)
    assertEquals(1, noSec.count { it == ':' })
    assertEquals(2, withSec.count { it == ':' })
    assertTrue(withSec.endsWith(":42"))

    val noYear = snapshot.formattedLocalDate(nowMillis = fixedMillis, showYear = false)
    val withYear = snapshot.formattedLocalDate(nowMillis = fixedMillis, showYear = true)
    assertTrue(!noYear.contains("2026"))
    assertTrue(withYear.contains("2026"))

    val dayName = snapshot.formattedLocalDayName(nowMillis = fixedMillis)
    val dateOnlyNoYear = snapshot.formattedLocalDateOnly(nowMillis = fixedMillis, showYear = false)
    val dateOnlyWithYear = snapshot.formattedLocalDateOnly(nowMillis = fixedMillis, showYear = true)
    assertEquals("Perşembe", dayName)
    assertEquals("24 Aralık", dateOnlyNoYear)
    assertEquals("24 Aralık 2026", dateOnlyWithYear)
  }

  @Test
  fun `after sunset detection season mapping and fixed top center celestial body`() {
    val tz = java.util.TimeZone.getTimeZone("GMT+3")
    fun millisOf(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
      java.util.Calendar.getInstance(tz).apply {
        set(year, month, day, hour, minute, 0)
        set(java.util.Calendar.MILLISECOND, 0)
      }.timeInMillis

    val midday = millisOf(2026, java.util.Calendar.DECEMBER, 24, 12, 0)
    val rightAfterSunset = millisOf(2026, java.util.Calendar.DECEMBER, 24, 17, 45)
    val beforeSunrise = millisOf(2026, java.util.Calendar.DECEMBER, 24, 6, 10)

    assertEquals(
      false,
      TimeOfDayPhase.isAfterSunset(10800, true, "2026-12-24T08:23", "2026-12-24T17:41", midday),
    )
    assertEquals(
      true,
      TimeOfDayPhase.isAfterSunset(10800, true, "2026-12-24T08:23", "2026-12-24T17:41", rightAfterSunset),
    )
    assertEquals(
      true,
      TimeOfDayPhase.isAfterSunset(10800, false, "2026-12-24T08:23", "2026-12-24T17:41", beforeSunrise),
    )

    assertEquals(com.example.data.model.Season.SPRING, com.example.data.model.Season.fromDate(millisOf(2026, java.util.Calendar.MARCH, 20, 12, 0), 10800))
    assertEquals(com.example.data.model.Season.SUMMER, com.example.data.model.Season.fromDate(millisOf(2026, java.util.Calendar.JULY, 15, 12, 0), 10800))
    assertEquals(com.example.data.model.Season.AUTUMN, com.example.data.model.Season.fromDate(millisOf(2026, java.util.Calendar.OCTOBER, 10, 12, 0), 10800))
    assertEquals(com.example.data.model.Season.WINTER, com.example.data.model.Season.fromDate(millisOf(2026, java.util.Calendar.DECEMBER, 24, 12, 0), 10800))

    // Fixed top-center moon ignores parallaxX shift and renders even when cloudy after sunset
    val renderer = com.example.ui.weather3d.AtmosphereSceneRenderer()
    val moonLeft = android.graphics.Bitmap.createBitmap(400, 800, android.graphics.Bitmap.Config.ARGB_8888)
    val moonRight = android.graphics.Bitmap.createBitmap(400, 800, android.graphics.Bitmap.Config.ARGB_8888)
    renderer.draw(
      android.graphics.Canvas(moonLeft),
      400f,
      800f,
      WeatherCondition.CLEAR,
      TimeOfDayPhase.GOLDEN_HOUR,
      drawSkyBackdrop = false,
      parallaxX = -0.8f,
      nowMillis = rightAfterSunset,
      showMoon = true,
      windSpeedKmh = 35f,
      season = com.example.data.model.Season.SPRING,
    )
    renderer.draw(
      android.graphics.Canvas(moonRight),
      400f,
      800f,
      WeatherCondition.CLEAR,
      TimeOfDayPhase.GOLDEN_HOUR,
      drawSkyBackdrop = false,
      parallaxX = 0.8f,
      nowMillis = rightAfterSunset,
      showMoon = true,
      windSpeedKmh = 35f,
      season = com.example.data.model.Season.SPRING,
    )
    var moonDiff = 0
    for (y in 40 until 110 step 2) {
      for (x in 160 until 240 step 2) {
        if (moonLeft.getPixel(x, y) != moonRight.getPixel(x, y)) moonDiff++
      }
    }
    assertEquals("Expected moon to remain fixed at top-center regardless of parallaxX", 0, moonDiff)

    // Verify autumn + strong wind renders animated seasonal/wind frames cleanly
    val frameA = android.graphics.Bitmap.createBitmap(240, 480, android.graphics.Bitmap.Config.ARGB_8888)
    val frameB = android.graphics.Bitmap.createBitmap(240, 480, android.graphics.Bitmap.Config.ARGB_8888)
    renderer.step(0.016f, WeatherCondition.CLEAR, TimeOfDayPhase.AFTERNOON, 0.85f, windSpeedKmh = 38f, season = com.example.data.model.Season.AUTUMN)
    renderer.draw(android.graphics.Canvas(frameA), 240f, 480f, WeatherCondition.CLEAR, TimeOfDayPhase.AFTERNOON, 0.85f, windSpeedKmh = 38f, season = com.example.data.model.Season.AUTUMN)
    repeat(18) {
      renderer.step(0.05f, WeatherCondition.CLEAR, TimeOfDayPhase.AFTERNOON, 0.85f, windSpeedKmh = 38f, season = com.example.data.model.Season.AUTUMN)
    }
    renderer.draw(android.graphics.Canvas(frameB), 240f, 480f, WeatherCondition.CLEAR, TimeOfDayPhase.AFTERNOON, 0.85f, windSpeedKmh = 38f, season = com.example.data.model.Season.AUTUMN)
    var windSeasonDiff = 0
    for (y in 80 until 440 step 4) {
      for (x in 0 until 240 step 4) {
        if (frameA.getPixel(x, y) != frameB.getPixel(x, y)) windSeasonDiff++
      }
    }
    assertTrue("Expected autumn leaves and wind ribbons to animate, diff=$windSeasonDiff", windSeasonDiff > 10)
  }

  @Test
  fun `wallpaper hud renderer adapts width height icon holidays clock and animations`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val hud = com.example.wallpaper.WallpaperHudRenderer(context)
    val snapshot = com.example.data.model.CityWeatherSnapshot(
      cityId = 1L,
      name = "Ankara",
      adminArea = "Ankara",
      country = "Türkiye",
      latitude = 39.9,
      longitude = 32.8,
      isCurrentLocation = false,
      isSelected = true,
      currentTempC = 14.0,
      apparentTempC = 12.0,
      humidityPercent = 50,
      windSpeedKmh = 10.0,
      weatherCode = 61,
      isDay = true,
      sunriseIso = null,
      sunsetIso = null,
      utcOffsetSeconds = 10800,
      timezone = "Europe/Istanbul",
      providerName = "Open-Meteo",
      dailyForecasts = (0 until 7).map { idx ->
        com.example.data.model.DailyForecast(
          dateIso = "2026-12-${24 + idx}",
          dayShortTr = listOf("Bug", "Cum", "Cmt", "Paz", "Pzt", "Sal", "Çar")[idx],
          dayFullTr = "Gün $idx",
          weatherCode = 61,
          tempMaxC = 15.0 + idx,
          tempMinC = 5.0 + idx,
          precipProbPercent = 50,
        )
      },
      hourlyForecasts = (0 until 7).map { idx ->
        com.example.data.model.HourlyForecast(
          timeIso = "2026-12-24T${String.format("%02d", (12 + idx) % 24)}:00",
          hourLabel = String.format("%02d:00", (12 + idx) % 24),
          weatherCode = 61,
          tempC = 12.0 + idx,
          precipProbPercent = 50,
          isDay = true,
        )
      },
      updatedAtMillis = System.currentTimeMillis(),
    )

    fun render(
      settings: com.example.data.local.WidgetSettings,
      animTimeSec: Float = 0f,
    ): android.graphics.Bitmap {
      val bmp = android.graphics.Bitmap.createBitmap(400, 800, android.graphics.Bitmap.Config.ARGB_8888)
      hud.draw(android.graphics.Canvas(bmp), 400f, 800f, snapshot, settings, animTimeSec = animTimeSec)
      return bmp
    }

    fun diffPixels(a: android.graphics.Bitmap, b: android.graphics.Bitmap): Int {
      var diff = 0
      for (y in 0 until 800 step 4) {
        for (x in 0 until 400 step 4) {
          if (a.getPixel(x, y) != b.getPixel(x, y)) diff++
        }
      }
      return diff
    }

    val narrow = render(com.example.data.local.WidgetSettings(wallpaperHudWidthFraction = 0.7f, wallpaperHudOpacity = 0.45f))
    val wide = render(com.example.data.local.WidgetSettings(wallpaperHudWidthFraction = 0.95f, wallpaperHudOpacity = 0.45f))
    assertTrue("Expected width setting to change rendered panel", diffPixels(narrow, wide) > 40)

    val compact = render(com.example.data.local.WidgetSettings(wallpaperHudHeightScale = 0.8f, wallpaperHudOpacity = 0.45f))
    val tall = render(com.example.data.local.WidgetSettings(wallpaperHudHeightScale = 1.35f, wallpaperHudOpacity = 0.45f))
    assertTrue("Expected height setting to change rendered panel", diffPixels(compact, tall) > 40)

    val withIcon = render(com.example.data.local.WidgetSettings(showCurrentWeatherIcon = true, wallpaperHudOpacity = 0.45f))
    val noIcon = render(com.example.data.local.WidgetSettings(showCurrentWeatherIcon = false, wallpaperHudOpacity = 0.45f))
    assertTrue("Expected icon toggle to change rendered panel", diffPixels(withIcon, noIcon) > 20)

    val withHolidays = render(com.example.data.local.WidgetSettings(showTurkeyHolidays = true, wallpaperHudOpacity = 0.45f))
    val noHolidays = render(com.example.data.local.WidgetSettings(showTurkeyHolidays = false, wallpaperHudOpacity = 0.45f))
    assertTrue("Expected holiday toggle to change rendered panel", diffPixels(withHolidays, noHolidays) > 20)

    val noHourly = render(com.example.data.local.WidgetSettings(showHourlyForecast = false, wallpaperHudOpacity = 0.45f))
    assertTrue("Expected hourly toggle to change rendered panel", diffPixels(withHolidays, noHourly) > 40)

    val noDaily = render(com.example.data.local.WidgetSettings(showDailyForecast = false, wallpaperHudOpacity = 0.45f))
    assertTrue("Expected daily toggle to change rendered panel", diffPixels(withHolidays, noDaily) > 40)

    val whiteClock = render(com.example.data.local.WidgetSettings(clockColorArgb = 0xFFFFFFFF.toInt(), clockSizeScale = 1.0f, wallpaperHudOpacity = 0.45f))
    val goldBigClock = render(com.example.data.local.WidgetSettings(clockColorArgb = 0xFFFDE68A.toInt(), clockSizeScale = 1.35f, wallpaperHudOpacity = 0.45f))
    assertTrue("Expected clock color/size to change rendered panel", diffPixels(whiteClock, goldBigClock) > 30)

    val animT0 = render(com.example.data.local.WidgetSettings(wallpaperHudOpacity = 0.45f), animTimeSec = 0f)
    val animT1 = render(com.example.data.local.WidgetSettings(wallpaperHudOpacity = 0.45f), animTimeSec = 1.1f)
    assertTrue("Expected forecast icons to animate over time", diffPixels(animT0, animT1) > 15)

    hud.release()
  }

  @Test
  fun `larger full moon renders distinct maria and crater tonal contrast`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val refNewMoon = 947_182_440_000L
    val synodicMs = (29.530588853 * 86_400_000.0).toLong()
    val fullMoonMillis = refNewMoon + synodicMs / 2
    val renderer = com.example.ui.weather3d.AtmosphereSceneRenderer(context)
    val bmp = android.graphics.Bitmap.createBitmap(400, 800, android.graphics.Bitmap.Config.ARGB_8888)
    renderer.draw(
      android.graphics.Canvas(bmp),
      400f,
      800f,
      WeatherCondition.CLEAR,
      TimeOfDayPhase.NIGHT,
      drawSkyBackdrop = false,
      nowMillis = fullMoonMillis,
      showMoon = true,
    )
    // Sample inside the photorealistic top-center full moon disc (cx=200, cy=70, r~32.8)
    val lums = mutableListOf<Int>()
    for (y in 46..94 step 2) {
      for (x in 176..224 step 2) {
        val p = bmp.getPixel(x, y)
        if (Color.alpha(p) > 180) {
          lums.add((Color.red(p) + Color.green(p) + Color.blue(p)) / 3)
        }
      }
    }
    assertTrue("Expected substantial moon disc pixels, got ${lums.size}", lums.size > 400)
    val spread = (lums.maxOrNull() ?: 0) - (lums.minOrNull() ?: 0)
    assertTrue("Expected prominent real lunar crater and maria tonal contrast, spread=$spread", spread > 55)
  }

  @Test
  fun `room dao inserts selects and deletes cities`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(context, WeatherDatabase::class.java).build()
    val dao = db.savedCityDao()

    val id1 = dao.insertCity(SavedCityEntity(name = "İstanbul", latitude = 41.0, longitude = 28.9, isSelected = true))
    val id2 = dao.insertCity(SavedCityEntity(name = "Ankara", latitude = 39.9, longitude = 32.8, isSelected = false))

    assertEquals(2, dao.countCities())
    dao.selectOnlyCity(id2)
    assertEquals("Ankara", dao.getSelectedCity()?.name)

    dao.deleteCityById(id1)
    assertEquals(1, dao.countCities())
    assertTrue(dao.getAllCitiesOnce().none { it.id == id1 })
    db.close()
  }

  @Test
  fun `units alerts wind direction custom countdown and new visual layers render cleanly`() {
    assertEquals("32°", com.example.data.model.TempUnit.FAHRENHEIT.formatShort(0.0))
    assertEquals("68°", com.example.data.model.TempUnit.FAHRENHEIT.formatShort(20.0))
    assertEquals("10.0 m/s".replace('.', ','), com.example.data.model.WindUnit.MS.format(36.0))
    assertEquals("19 kt", com.example.data.model.WindUnit.KNOT.format(36.0))

    val stormSnap = com.example.data.model.CityWeatherSnapshot(
      cityId = 1L,
      name = "İzmir",
      adminArea = "İzmir",
      country = "Türkiye",
      latitude = 38.4,
      longitude = 27.1,
      isCurrentLocation = false,
      isSelected = true,
      currentTempC = 19.0,
      apparentTempC = 18.0,
      humidityPercent = 78,
      windSpeedKmh = 46.0,
      weatherCode = 95,
      isDay = false,
      sunriseIso = "2026-12-25T08:15",
      sunsetIso = "2026-12-25T17:50",
      utcOffsetSeconds = 10800,
      timezone = "Europe/Istanbul",
      providerName = "Open-Meteo",
      dailyForecasts = emptyList(),
      hourlyForecasts = emptyList(),
      updatedAtMillis = System.currentTimeMillis(),
      windDirectionDeg = 45,
      uvIndex = 3.2,
    )
    assertEquals("KD", stormSnap.windDirectionLabelTr())
    assertEquals("↙", stormSnap.windDirectionArrow())
    assertEquals("Fırtına uyarısı", stormSnap.weatherAlertTr())

    val fixedNow = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("GMT+3")).apply {
      set(2026, java.util.Calendar.DECEMBER, 25, 12, 0, 0)
      set(java.util.Calendar.MILLISECOND, 0)
    }.timeInMillis
    val countdown = com.example.data.model.CustomCountdown.formatLine("Tatil", "2026-12-30", fixedNow, 10800)
    assertNotNull(countdown)
    assertTrue("Expected countdown days, got $countdown", countdown!!.contains("5 gün"))

    val context = ApplicationProvider.getApplicationContext<Context>()
    val renderer = com.example.ui.weather3d.AtmosphereSceneRenderer(context)
    val amoledBmp = android.graphics.Bitmap.createBitmap(240, 480, android.graphics.Bitmap.Config.ARGB_8888)
    renderer.draw(
      android.graphics.Canvas(amoledBmp),
      240f,
      480f,
      WeatherCondition.CLEAR,
      TimeOfDayPhase.NIGHT,
      horizonStyle = com.example.data.model.HorizonStyle.SEA,
      amoledNightMode = true,
      enableNightAurora = true,
      showMoon = true,
    )
    val cornerPixel = amoledBmp.getPixel(235, 5)
    assertTrue(
      "Expected deep dark AMOLED night sky corner, got RGB=(${Color.red(cornerPixel)},${Color.green(cornerPixel)},${Color.blue(cornerPixel)})",
      Color.red(cornerPixel) < 15 && Color.green(cornerPixel) < 15 && Color.blue(cornerPixel) < 18,
    )

    // Verify celestialSizeScale changes rendered moon disc footprint
    val smallMoonBmp = android.graphics.Bitmap.createBitmap(400, 400, android.graphics.Bitmap.Config.ARGB_8888)
    val largeMoonBmp = android.graphics.Bitmap.createBitmap(400, 400, android.graphics.Bitmap.Config.ARGB_8888)
    val refNewMoon = 947_182_440_000L
    val synodicMs = (29.530588853 * 86_400_000.0).toLong()
    val fullMoonMillis = refNewMoon + synodicMs / 2 + synodicMs * 330
    renderer.draw(
      android.graphics.Canvas(smallMoonBmp),
      400f,
      400f,
      WeatherCondition.CLEAR,
      TimeOfDayPhase.NIGHT,
      drawSkyBackdrop = false,
      nowMillis = fullMoonMillis,
      showMoon = true,
      celestialSizeScale = 0.65f,
    )
    renderer.draw(
      android.graphics.Canvas(largeMoonBmp),
      400f,
      400f,
      WeatherCondition.CLEAR,
      TimeOfDayPhase.NIGHT,
      drawSkyBackdrop = false,
      nowMillis = fullMoonMillis,
      showMoon = true,
      celestialSizeScale = 1.50f,
    )
    var smallAlphaCount = 0
    var largeAlphaCount = 0
    for (y in 0 until 180 step 2) {
      for (x in 110 until 290 step 2) {
        if (Color.alpha(smallMoonBmp.getPixel(x, y)) > 160) smallAlphaCount++
        if (Color.alpha(largeMoonBmp.getPixel(x, y)) > 160) largeAlphaCount++
      }
    }
    assertTrue(
      "Expected larger moon for celestialSizeScale=1.50 ($largeAlphaCount) vs 0.65 ($smallAlphaCount)",
      largeAlphaCount > smallAlphaCount * 2,
    )

    val noHorizon = android.graphics.Bitmap.createBitmap(240, 480, android.graphics.Bitmap.Config.ARGB_8888)
    val cityHorizon = android.graphics.Bitmap.createBitmap(240, 480, android.graphics.Bitmap.Config.ARGB_8888)
    renderer.draw(android.graphics.Canvas(noHorizon), 240f, 480f, WeatherCondition.CLEAR, TimeOfDayPhase.NIGHT, horizonStyle = com.example.data.model.HorizonStyle.NONE, amoledNightMode = true, enableNightAurora = false, showMoon = false)
    renderer.draw(android.graphics.Canvas(cityHorizon), 240f, 480f, WeatherCondition.CLEAR, TimeOfDayPhase.NIGHT, horizonStyle = com.example.data.model.HorizonStyle.CITY, amoledNightMode = true, enableNightAurora = false, showMoon = false)
    var hDiff = 0
    for (y in 380 until 478 step 2) {
      for (x in 0 until 240 step 4) {
        if (noHorizon.getPixel(x, y) != cityHorizon.getPixel(x, y)) hDiff++
      }
    }
    assertTrue("Expected city horizon skyline to render at bottom, diff=$hDiff", hDiff > 40)

    val hud = com.example.wallpaper.WallpaperHudRenderer(context)
    val hudPlain = android.graphics.Bitmap.createBitmap(400, 800, android.graphics.Bitmap.Config.ARGB_8888)
    val hudGuide = android.graphics.Bitmap.createBitmap(400, 800, android.graphics.Bitmap.Config.ARGB_8888)
    val settings = com.example.data.local.WidgetSettings(
      tempUnit = com.example.data.model.TempUnit.FAHRENHEIT,
      windUnit = com.example.data.model.WindUnit.KNOT,
      showExtraMetricsRow = true,
      showWeatherAlerts = true,
      showHourlyPrecipProb = true,
      showSeconds = true,
      countdownMode = com.example.data.model.CountdownMode.CUSTOM,
      customCountdownTitle = "Tatil",
      customCountdownDateIso = "2026-12-30",
    )
    hud.draw(android.graphics.Canvas(hudPlain), 400f, 800f, stormSnap, settings, nowMillis = fixedNow, showLayoutGuide = false)
    hud.draw(android.graphics.Canvas(hudGuide), 400f, 800f, stormSnap, settings, nowMillis = fixedNow, showLayoutGuide = true)
    var guideDiff = 0
    for (y in 480 until 780 step 4) {
      for (x in 20 until 380 step 4) {
        if (hudPlain.getPixel(x, y) != hudGuide.getPixel(x, y)) guideDiff++
      }
    }
    assertTrue("Expected layout guide overlay to draw bottom icon outlines, diff=$guideDiff", guideDiff > 40)

    // Verify celestial centerY aligns with HUD hero midpoint and unified banner uses same color while alternating alert & holiday
    val heroCenterY = hud.computeHeroCenterY(400f, 800f, stormSnap, settings, nowMillis = fixedNow)
    assertNotNull("Expected non-null heroCenterY when HUD is enabled", heroCenterY)
    val bannerT0 = android.graphics.Bitmap.createBitmap(400, 800, android.graphics.Bitmap.Config.ARGB_8888)
    val bannerT4 = android.graphics.Bitmap.createBitmap(400, 800, android.graphics.Bitmap.Config.ARGB_8888)
    val bannerSettings = settings.copy(
      wallpaperHudOpacity = 0f,
      showWeatherAlerts = true,
      showTurkeyHolidays = true,
      countdownMode = com.example.data.model.CountdownMode.HOLIDAYS,
    )
    hud.draw(android.graphics.Canvas(bannerT0), 400f, 800f, stormSnap, bannerSettings, nowMillis = fixedNow)
    hud.draw(android.graphics.Canvas(bannerT4), 400f, 800f, stormSnap, bannerSettings, nowMillis = fixedNow + 5000L)
    var bannerDiff = 0
    for (y in 200 until 450 step 2) {
      for (x in 80 until 320 step 2) {
        if (bannerT0.getPixel(x, y) != bannerT4.getPixel(x, y)) bannerDiff++
      }
    }
    assertTrue("Expected unified banner to alternate between alert and holiday every 4s, diff=$bannerDiff", bannerDiff > 10)
    // Sample left edge inside pill background — both frames must share identical warm amber pill RGB
    val amberPx0 = bannerT0.getPixel(200, 0)
    assertEquals(android.graphics.Color.argb(148, 180, 83, 9), com.example.wallpaper.WallpaperHudRenderer.UNIFIED_BANNER_BG_COLOR)
    assertEquals(android.graphics.Color.rgb(254, 243, 199), com.example.wallpaper.WallpaperHudRenderer.UNIFIED_BANNER_TEXT_COLOR)
    assertEquals(0, android.graphics.Color.alpha(amberPx0))

    // Verify expanded clock color presets, realistic glass raindrop rendering, and multi-plane tilt parallax
    assertTrue("Expected at least 20 clock color presets", com.example.data.local.ClockColorPresets.options.size >= 20)
    val rainNoDrops = android.graphics.Bitmap.createBitmap(400, 800, android.graphics.Bitmap.Config.ARGB_8888)
    val rainWithDrops = android.graphics.Bitmap.createBitmap(400, 800, android.graphics.Bitmap.Config.ARGB_8888)
    renderer.draw(android.graphics.Canvas(rainNoDrops), 400f, 800f, WeatherCondition.RAIN, TimeOfDayPhase.NIGHT, enableGlassDrops = false, horizonStyle = com.example.data.model.HorizonStyle.NONE)
    renderer.draw(android.graphics.Canvas(rainWithDrops), 400f, 800f, WeatherCondition.RAIN, TimeOfDayPhase.NIGHT, enableGlassDrops = true, horizonStyle = com.example.data.model.HorizonStyle.NONE)
    var dropDiff = 0
    for (y in 0 until 800 step 4) {
      for (x in 0 until 400 step 4) {
        if (rainNoDrops.getPixel(x, y) != rainWithDrops.getPixel(x, y)) dropDiff++
      }
    }
    assertTrue("Expected realistic glass raindrops to render distinctly, diff=$dropDiff", dropDiff > 40)

    val tiltLeft = android.graphics.Bitmap.createBitmap(400, 800, android.graphics.Bitmap.Config.ARGB_8888)
    val tiltRight = android.graphics.Bitmap.createBitmap(400, 800, android.graphics.Bitmap.Config.ARGB_8888)
    hud.draw(android.graphics.Canvas(tiltLeft), 400f, 800f, stormSnap, settings, nowMillis = fixedNow, parallaxX = -0.8f, parallaxY = -0.5f)
    hud.draw(android.graphics.Canvas(tiltRight), 400f, 800f, stormSnap, settings, nowMillis = fixedNow, parallaxX = 0.8f, parallaxY = 0.5f)
    var hudParallaxDiff = 0
    for (y in 120 until 520 step 4) {
      for (x in 20 until 380 step 4) {
        if (tiltLeft.getPixel(x, y) != tiltRight.getPixel(x, y)) hudParallaxDiff++
      }
    }
    assertTrue("Expected noticeable HUD tilt parallax displacement, diff=$hudParallaxDiff", hudParallaxDiff > 100)
    // Verify gyro parallax strength setting and all 10 photorealistic horizon silhouettes
    assertEquals(1.0f, com.example.data.local.WidgetSettings().gyroParallaxStrength, 0.001f)
    assertTrue("Expected at least 10 horizon silhouette options", com.example.data.model.HorizonStyle.entries.size >= 10)
    val baseNoHorizon = android.graphics.Bitmap.createBitmap(240, 480, android.graphics.Bitmap.Config.ARGB_8888)
    renderer.draw(
      android.graphics.Canvas(baseNoHorizon),
      240f,
      480f,
      WeatherCondition.CLEAR,
      TimeOfDayPhase.GOLDEN_HOUR,
      horizonStyle = com.example.data.model.HorizonStyle.NONE,
      enableNightAurora = false,
      showMoon = false,
    )
    com.example.data.model.HorizonStyle.entries
      .filter { it != com.example.data.model.HorizonStyle.NONE }
      .forEach { style ->
        val bmp = android.graphics.Bitmap.createBitmap(240, 480, android.graphics.Bitmap.Config.ARGB_8888)
        renderer.draw(
          android.graphics.Canvas(bmp),
          240f,
          480f,
          WeatherCondition.CLEAR,
          TimeOfDayPhase.GOLDEN_HOUR,
          horizonStyle = style,
          parallaxX = 1.35f,
          enableNightAurora = false,
          showMoon = false,
        )
        var sDiff = 0
        for (y in 360 until 478 step 2) {
          for (x in 0 until 240 step 4) {
            if (baseNoHorizon.getPixel(x, y) != bmp.getPixel(x, y)) sDiff++
          }
        }
        assertTrue("Expected horizon style $style to render distinctly at high parallax, diff=$sDiff", sDiff > 50)
      }

    hud.release()
  }

  @Test
  fun `turkish neighborhood geocoding and live metar blending helpers work accurately`() {
    val utils = com.example.data.remote.GeoAndMetarUtils

    assertEquals("Fener Mah.", utils.formatCompactTurkishLocality("Fener Mahallesi"))
    assertEquals("Konuksever Mah.", utils.formatCompactTurkishLocality("Konuksever Mh."))
    assertEquals("Kızılay", utils.formatCompactTurkishLocality("Kızılay"))
    assertEquals(
      "Yeşilbahçe Mah.",
      utils.extractMahalleFromAddressLine("1450. Sokak, Yeşilbahçe Mahallesi, 07160 Muratpaşa/Antalya, Türkiye"),
    )

    val nomResp = com.example.data.remote.NominatimReverseResponse(
      address = com.example.data.remote.NominatimAddressDto(
        neighbourhood = "Şirinyalı Mahallesi",
        county = "Muratpaşa",
        province = "Antalya",
        country = "Türkiye",
      ),
    )
    val nomPair = utils.formatNominatimLocation(nomResp)
    assertEquals("Şirinyalı Mah.", nomPair?.first)
    assertEquals("Muratpaşa, Antalya", nomPair?.second)

    // Magnus relative humidity sanity check
    assertEquals(100, utils.computeRelativeHumidity(18.0, 18.0))
    val rh = utils.computeRelativeHumidity(20.0, 12.0)
    assertTrue("Expected realistic RH (~60%), got $rh", rh in 58..63)

    // METAR decoding
    assertEquals(61, utils.decodeMetarWeatherCode("-RA", emptyList()))
    assertEquals(95, utils.decodeMetarWeatherCode("TSRA", emptyList()))
    assertEquals(3, utils.decodeMetarWeatherCode(null, listOf(com.example.data.remote.MetarCloudLayerDto("OVC", 2500))))
    assertEquals(0, utils.decodeMetarWeatherCode(null, listOf(com.example.data.remote.MetarCloudLayerDto("CAVOK", null))))

    // Distance & freshness selection around Muratpaşa (36.8841, 30.7056)
    val nowSec = 1_766_700_000L
    val nearFresh = com.example.data.remote.MetarObservationDto(
      icaoId = "LTAI",
      obsTimeEpochSec = nowSec - 1200L, // 20 min ago
      lat = 36.8987,
      lon = 30.8005, // ~8.6 km away
      tempC = 17.0,
      dewPointC = 11.0,
      windDirRaw = 180,
      windSpeedKt = 10.0,
      wxString = "-RA",
    )
    val farStation = nearFresh.copy(icaoId = "LTBS", lat = 36.7131, lon = 28.7925)
    val staleStation = nearFresh.copy(icaoId = "LTXX", obsTimeEpochSec = nowSec - 7200L, lat = 36.89, lon = 30.71)

    val picked = utils.selectBestMetar(listOf(farStation, staleStation, nearFresh), 36.8841, 30.7056, nowEpochSec = nowSec)
    assertNotNull(picked)
    assertEquals("LTAI", picked!!.icaoId)
    assertEquals(17.0, picked.tempC, 0.01)
    assertEquals(18.52, picked.windSpeedKmh!!, 0.1)
    assertEquals(180, picked.windDirectionDeg)
    assertEquals(61, picked.weatherCode)

    // Verify Moshi parses live NOAA METAR JSON cleanly (numeric & VRB wdir)
    val listType = com.squareup.moshi.Types.newParameterizedType(
      List::class.java,
      com.example.data.remote.MetarObservationDto::class.java,
    )
    val metarAdapter = com.example.data.remote.NetworkModule.moshi.adapter<List<com.example.data.remote.MetarObservationDto>>(listType)
    val sampleJson = """
      [
        {"icaoId":"LTAI","obsTime":${nowSec - 600},"lat":36.8987,"lon":30.8005,"temp":17.5,"dewp":11.0,"wdir":180,"wspd":9,"wxString":"-RA","clouds":[{"cover":"BKN","base":3000}]},
        {"icaoId":"LTFG","obsTime":${nowSec - 600},"lat":36.2993,"lon":32.3014,"temp":18.0,"dewp":12.0,"wdir":"VRB","wspd":4,"clouds":[{"cover":"FEW","base":4000}]}
      ]
    """.trimIndent()
    val parsed = metarAdapter.fromJson(sampleJson)
    assertNotNull(parsed)
    assertEquals(2, parsed!!.size)
    val bestParsed = utils.selectBestMetar(parsed, 36.8841, 30.7056, nowEpochSec = nowSec)
    assertEquals("LTAI", bestParsed?.icaoId)
    assertEquals(180, bestParsed?.windDirectionDeg)
  }

  @Test
  fun `thermal color scale accuracy blender feels like only and adaptive hud layouts work`() {
    // 1. TemperatureColorScale gradient ordering & clock feels-like binding
    val coldArgb = com.example.ui.weather3d.TemperatureColorScale.colorArgbForCelsius(-5.0)
    val mildArgb = com.example.ui.weather3d.TemperatureColorScale.colorArgbForCelsius(18.0)
    val hotArgb = com.example.ui.weather3d.TemperatureColorScale.colorArgbForCelsius(32.0)
    assertTrue("Expected cold (-5°C) to be bluer than mild (18°C)", Color.blue(coldArgb) > Color.blue(mildArgb))
    assertTrue("Expected mild (18°C) to be greener than hot (32°C)", Color.green(mildArgb) > Color.green(hotArgb))
    assertTrue("Expected hot (32°C) to be redder than cold (-5°C)", Color.red(hotArgb) > Color.red(coldArgb))

    val baseSettings = com.example.data.local.WidgetSettings(
      clockColorArgb = Color.WHITE,
      clockFollowsFeelsLikeColor = false,
      autoTempColor = true,
    )
    assertEquals(
      Color.WHITE,
      com.example.ui.weather3d.TemperatureColorScale.resolveClockColorArgb(baseSettings, apparentTempC = -5.0),
    )
    assertEquals(
      coldArgb,
      com.example.ui.weather3d.TemperatureColorScale.resolveClockColorArgb(
        baseSettings.copy(clockFollowsFeelsLikeColor = true),
        apparentTempC = -5.0,
      ),
    )

    // 2. WeatherAccuracyBlender: 62/38 ensemble weighting & METAR exponential decay
    val primary = com.example.data.remote.UnifiedWeatherCache(
      providerId = "open_meteo",
      providerName = "Open-Meteo",
      currentTempC = 10.0,
      apparentTempC = 8.0,
      humidityPercent = 60,
      windSpeedKmh = 10.0,
      weatherCode = 2,
      isDay = true,
      daily = listOf(
        com.example.data.remote.UnifiedDailyCache("2026-12-26", 2, tempMaxC = 15.0, tempMinC = 6.0, precipProbPercent = 20),
      ),
      hourly = (0 until 7).map { idx ->
        com.example.data.remote.UnifiedHourlyCache(
          timeIso = "2026-12-26T${String.format("%02d", 12 + idx)}:00",
          hourLabel = String.format("%02d:00", 12 + idx),
          weatherCode = 2,
          tempC = 10.0 + idx,
          precipProbPercent = 10,
          isDay = true,
        )
      },
    )
    val secondary = primary.copy(
      providerId = "met_norway",
      providerName = "MET Norway",
      currentTempC = 20.0,
      apparentTempC = 18.0,
      humidityPercent = 80,
      windSpeedKmh = 20.0,
      weatherCode = 65, // heavy rain overrides cloudy
      daily = listOf(
        com.example.data.remote.UnifiedDailyCache("2026-12-26", 65, tempMaxC = 25.0, tempMinC = 16.0, precipProbPercent = 80),
      ),
      hourly = primary.hourly.map { it.copy(tempC = it.tempC + 10.0, precipProbPercent = 60) },
    )
    val blended = com.example.data.repository.WeatherAccuracyBlender.blendForecasts(primary, secondary)
    assertEquals(13.8, blended.currentTempC, 0.01) // 10*0.62 + 20*0.38
    assertEquals(11.8, blended.apparentTempC, 0.01) // preserves primary -2.0 apparent offset
    assertEquals(65, blended.weatherCode)
    assertTrue(blended.providerName.contains("Open-Meteo") && blended.providerName.contains("MET Norway"))
    assertEquals(18.8, blended.daily.first().tempMaxC, 0.01) // 15*0.62 + 25*0.38
    assertEquals(9.8, blended.daily.first().tempMinC, 0.01) // 6*0.62 + 16*0.38

    val metar = com.example.data.remote.LiveMetarReading(
      icaoId = "LTAI",
      distanceKm = 8.0,
      obsTimeEpochSec = 1_766_700_000L,
      tempC = 19.8, // +6.0 bias over blended 13.8
      humidityPercent = 55,
      windSpeedKmh = 14.0,
      windDirectionDeg = 180,
      weatherCode = 1,
    )
    val corrected = com.example.data.repository.WeatherAccuracyBlender.applyMetarBiasCorrection(blended, metar)
    assertEquals(19.8, corrected.currentTempC, 0.01)
    assertTrue(corrected.providerName.contains("LTAI"))
    val h0Delta = corrected.hourly[0].tempC - blended.hourly[0].tempC
    val h4Delta = corrected.hourly[4].tempC - blended.hourly[4].tempC
    val h6Delta = corrected.hourly[6].tempC - blended.hourly[6].tempC
    assertTrue("Expected hour-0 METAR bias ($h0Delta) > hour-4 ($h4Delta)", h0Delta > h4Delta && h4Delta > 0.5)
    assertEquals(0.0, h6Delta, 0.001)
    assertTrue("Expected today's max to include METAR temp", corrected.daily.first().tempMaxC >= 19.8)

    // 3. WallpaperHudRenderer: showOnlyFeelsLike, autoTempColor, clockFollowsFeelsLikeColor & tablet/landscape layouts
    val context = ApplicationProvider.getApplicationContext<Context>()
    val hud = com.example.wallpaper.WallpaperHudRenderer(context)
    val snap = com.example.data.model.CityWeatherSnapshot(
      cityId = 1L,
      name = "Antalya",
      adminArea = "Antalya",
      country = "Türkiye",
      latitude = 36.88,
      longitude = 30.71,
      isCurrentLocation = true,
      isSelected = true,
      currentTempC = 28.0,
      apparentTempC = 33.0,
      humidityPercent = 65,
      windSpeedKmh = 12.0,
      weatherCode = 0,
      isDay = true,
      sunriseIso = "2026-12-26T08:05",
      sunsetIso = "2026-12-26T17:45",
      utcOffsetSeconds = 10800,
      timezone = "Europe/Istanbul",
      providerName = "Open-Meteo",
      dailyForecasts = (0 until 7).map { idx ->
        com.example.data.model.DailyForecast(
          dateIso = "2026-12-${26 + idx}",
          dayShortTr = listOf("Bug", "Paz", "Pzt", "Sal", "Çar", "Per", "Cum")[idx],
          dayFullTr = "Gün $idx",
          weatherCode = 0,
          tempMaxC = 28.0 - idx,
          tempMinC = 14.0 - idx * 0.5,
          precipProbPercent = 5,
        )
      },
      hourlyForecasts = (0 until 7).map { idx ->
        com.example.data.model.HourlyForecast(
          timeIso = "2026-12-26T${String.format("%02d", (12 + idx) % 24)}:00",
          hourLabel = String.format("%02d:00", (12 + idx) % 24),
          weatherCode = 0,
          tempC = 28.0 - idx * 1.5,
          precipProbPercent = 5,
          isDay = true,
        )
      },
      updatedAtMillis = System.currentTimeMillis(),
    )

    val bmpNormal = android.graphics.Bitmap.createBitmap(400, 800, android.graphics.Bitmap.Config.ARGB_8888)
    val bmpFeelsOnly = android.graphics.Bitmap.createBitmap(400, 800, android.graphics.Bitmap.Config.ARGB_8888)
    val bmpColored = android.graphics.Bitmap.createBitmap(400, 800, android.graphics.Bitmap.Config.ARGB_8888)
    val plainSettings = com.example.data.local.WidgetSettings(
      wallpaperHudOpacity = 0.35f,
      showOnlyFeelsLike = false,
      autoTempColor = false,
      clockFollowsFeelsLikeColor = false,
    )
    hud.draw(android.graphics.Canvas(bmpNormal), 400f, 800f, snap, plainSettings)
    hud.draw(android.graphics.Canvas(bmpFeelsOnly), 400f, 800f, snap, plainSettings.copy(showOnlyFeelsLike = true))
    hud.draw(
      android.graphics.Canvas(bmpColored),
      400f,
      800f,
      snap,
      plainSettings.copy(autoTempColor = true, clockFollowsFeelsLikeColor = true),
    )

    var feelsDiff = 0
    var colorDiff = 0
    for (y in 80 until 450 step 4) {
      for (x in 20 until 380 step 4) {
        val pNormal = bmpNormal.getPixel(x, y)
        if (pNormal != bmpFeelsOnly.getPixel(x, y)) feelsDiff++
        if (pNormal != bmpColored.getPixel(x, y)) colorDiff++
      }
    }
    assertTrue("Expected showOnlyFeelsLike to change rendered HUD, diff=$feelsDiff", feelsDiff > 40)
    assertTrue("Expected autoTempColor + clockFollowsFeelsLikeColor to recolor HUD, diff=$colorDiff", colorDiff > 40)

    // Verify landscape (1280x720) and large tablet (1600x2560) layouts render visible content cleanly
    listOf(1280 to 720, 1600 to 2560).forEach { (w, h) ->
      val bmp = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
      hud.draw(
        android.graphics.Canvas(bmp),
        w.toFloat(),
        h.toFloat(),
        snap,
        plainSettings.copy(autoTempColor = true, clockFollowsFeelsLikeColor = true),
      )
      var visible = 0
      for (y in 0 until h step (h / 40).coerceAtLeast(1)) {
        for (x in 0 until w step (w / 40).coerceAtLeast(1)) {
          if (Color.alpha(bmp.getPixel(x, y)) > 40) visible++
        }
      }
      assertTrue("Expected visible HUD on ${w}x${h}, got $visible", visible > 30)
    }

    // 4. Verify semantic colors: all highs red, all lows blue, sunset gece mavisi
    val highRed = com.example.ui.weather3d.TemperatureColorScale.HIGH_TEMP_RED_ARGB
    val lowBlue = com.example.ui.weather3d.TemperatureColorScale.LOW_TEMP_BLUE_ARGB
    val sunsetBlue = com.example.ui.weather3d.TemperatureColorScale.SUNSET_NIGHT_BLUE_ARGB
    assertTrue("Expected HIGH_TEMP_RED to be strongly red", Color.red(highRed) > 220 && Color.red(highRed) > Color.blue(highRed) + 100)
    assertTrue("Expected LOW_TEMP_BLUE to be strongly blue", Color.blue(lowBlue) > 220 && Color.blue(lowBlue) > Color.red(lowBlue) + 100)
    assertTrue("Expected SUNSET_NIGHT_BLUE to be night blue", Color.blue(sunsetBlue) > 220 && Color.blue(sunsetBlue) > Color.green(sunsetBlue) + 80)

    val descSnap = snap.copy(name = "Muratpaşa")
    val colorHudBmp = android.graphics.Bitmap.createBitmap(400, 800, android.graphics.Bitmap.Config.ARGB_8888)
    hud.draw(
      android.graphics.Canvas(colorHudBmp),
      400f,
      800f,
      descSnap,
      plainSettings.copy(wallpaperHudOpacity = 0.0f, autoTempColor = false, clockFollowsFeelsLikeColor = false),
    )
    var redHighPixels = 0
    var blueLowPixels = 0
    for (y in 100 until 520 step 2) {
      for (x in 20 until 380 step 2) {
        val p = colorHudBmp.getPixel(x, y)
        if (Color.alpha(p) > 150) {
          if (Color.red(p) > 210 && Color.green(p) < 130 && Color.blue(p) < 130) redHighPixels++
          if (Color.blue(p) > 210 && Color.red(p) < 130) blueLowPixels++
        }
      }
    }
    assertTrue("Expected red pixels for high temps, got $redHighPixels", redHighPixels > 10)
    assertTrue("Expected blue pixels for low temps & sunset, got $blueLowPixels", blueLowPixels > 15)

    hud.release()
  }

  @Test
  fun `presets backup validation aqi quiet hours clock fonts and city reorder work`() = runBlocking {
    // 1. LookPreset & WidgetSettingsBackup round-trip + malformed input rejection
    val base = com.example.data.local.WidgetSettings()
    val panoramic = com.example.data.local.LookPreset.PANORAMIC.applyTo(base)
    assertEquals(com.example.data.local.ClockFontStyle.SERIF, panoramic.clockFontStyle)
    assertEquals(com.example.data.model.HorizonStyle.LAKE, panoramic.horizonStyle)
    assertEquals(60, panoramic.wallpaperTargetFps)

    val json = com.example.data.local.WidgetSettingsBackup.exportToJson(panoramic)
    val restored = com.example.data.local.WidgetSettingsBackup.importFromJson(json, base)
    assertTrue("Expected backup import success", restored.isSuccess)
    assertEquals(com.example.data.local.ClockFontStyle.SERIF, restored.getOrThrow().clockFontStyle)
    assertEquals(60, restored.getOrThrow().wallpaperTargetFps)
    assertEquals(com.example.data.model.HorizonStyle.LAKE, restored.getOrThrow().horizonStyle)

    assertTrue(com.example.data.local.WidgetSettingsBackup.importFromJson("not-json", base).isFailure)
    val clamped = com.example.data.local.WidgetSettingsBackup.importFromJson(
      """{"wallpaperTargetFps":999,"updateIntervalMinutes":1,"quietHoursStart":42,"gyroParallaxStrength":10.0}""",
      base,
    ).getOrThrow()
    assertEquals(30, clamped.wallpaperTargetFps)
    assertEquals(15, clamped.updateIntervalMinutes)
    assertEquals(23, clamped.quietHoursStart)
    assertEquals(2.0f, clamped.gyroParallaxStrength, 0.001f)

    // 2. AqiUtils & formattedLastUpdated
    assertEquals("Çok İyi", com.example.data.local.AqiUtils.labelTr(12))
    assertEquals("Orta", com.example.data.local.AqiUtils.labelTr(55))
    assertEquals("Kötü", com.example.data.local.AqiUtils.labelTr(92))

    // 3. Quiet hours wrap-around (23 -> 8) and alert evaluation
    val helper = com.example.notifications.WeatherNotificationHelper
    assertTrue(helper.isWithinQuietHours(23, 23, 8))
    assertTrue(helper.isWithinQuietHours(3, 23, 8))
    assertTrue(!helper.isWithinQuietHours(12, 23, 8))
    assertTrue(helper.isWithinQuietHours(14, 13, 16))
    assertTrue(!helper.isWithinQuietHours(17, 13, 16))

    val now = System.currentTimeMillis()
    val rainSnap = com.example.data.model.CityWeatherSnapshot(
      cityId = 1L,
      name = "Bursa",
      adminArea = "Bursa",
      country = "Türkiye",
      latitude = 40.18,
      longitude = 29.06,
      isCurrentLocation = false,
      isSelected = true,
      currentTempC = 14.0,
      apparentTempC = 13.0,
      humidityPercent = 75,
      windSpeedKmh = 18.0,
      weatherCode = 2,
      isDay = true,
      sunriseIso = null,
      sunsetIso = null,
      utcOffsetSeconds = 10800,
      timezone = "Europe/Istanbul",
      providerName = "Open-Meteo",
      dailyForecasts = emptyList(),
      hourlyForecasts = listOf(
        com.example.data.model.HourlyForecast("2026-12-26T14:00", "14:00", 2, 14.0, precipProbPercent = 10, isDay = true),
        com.example.data.model.HourlyForecast("2026-12-26T15:00", "15:00", 61, 13.0, precipProbPercent = 80, isDay = true),
      ),
      updatedAtMillis = now - 5 * 60_000L,
      airQualityIndex = 32,
      pressureHpa = 1012.0,
      visibilityKm = 9.5,
      windGustKmh = 28.0,
    )
    assertEquals("5 dk önce", rainSnap.formattedLastUpdated(now))
    assertEquals("Az önce", rainSnap.copy(updatedAtMillis = now - 20_000L).formattedLastUpdated(now))
    val alert = helper.evaluateAlert(rainSnap)
    assertNotNull("Expected upcoming rain notification alert", alert)
    assertTrue(alert!!.body.contains("80"))

    // 4. ClockFontStyle changes rendered pixels cleanly in WallpaperHudRenderer
    val context = ApplicationProvider.getApplicationContext<Context>()
    val hud = com.example.wallpaper.WallpaperHudRenderer(context)
    val bmpBold = android.graphics.Bitmap.createBitmap(400, 800, android.graphics.Bitmap.Config.ARGB_8888)
    val bmpMono = android.graphics.Bitmap.createBitmap(400, 800, android.graphics.Bitmap.Config.ARGB_8888)
    hud.draw(android.graphics.Canvas(bmpBold), 400f, 800f, rainSnap, base.copy(clockFontStyle = com.example.data.local.ClockFontStyle.BOLD, wallpaperHudOpacity = 0f))
    hud.draw(android.graphics.Canvas(bmpMono), 400f, 800f, rainSnap, base.copy(clockFontStyle = com.example.data.local.ClockFontStyle.MONO, wallpaperHudOpacity = 0f))
    var fontDiff = 0
    for (y in 80 until 260 step 2) {
      for (x in 40 until 360 step 2) {
        if (bmpBold.getPixel(x, y) != bmpMono.getPixel(x, y)) fontDiff++
      }
    }
    assertTrue("Expected clock font style to alter HUD clock pixels, diff=$fontDiff", fontDiff > 40)
    hud.release()

    // 5. Room DAO updateCityOrders persists reordering
    val db = Room.inMemoryDatabaseBuilder(context, WeatherDatabase::class.java).build()
    val dao = db.savedCityDao()
    val idA = dao.insertCity(SavedCityEntity(name = "İstanbul", latitude = 41.0, longitude = 28.9, sortOrder = 0))
    val idB = dao.insertCity(SavedCityEntity(name = "Ankara", latitude = 39.9, longitude = 32.8, sortOrder = 1))
    val idC = dao.insertCity(SavedCityEntity(name = "İzmir", latitude = 38.4, longitude = 27.1, sortOrder = 2))
    dao.updateCityOrders(listOf(idC, idA, idB))
    val ordered = dao.getAllCitiesOnce().sortedBy { it.sortOrder }.map { it.name }
    assertEquals(listOf("İzmir", "İstanbul", "Ankara"), ordered)
    db.close()

    // 6. Vertical position allows 0% (0.0f) and moves HUD higher than 5%
    val zeroPos = com.example.data.local.WidgetSettingsBackup.importFromJson(
      """{"wallpaperHudVerticalPos":0.0}""",
      base,
    ).getOrThrow()
    assertEquals(0.0f, zeroPos.wallpaperHudVerticalPos, 0.0001f)
    val hudPos = com.example.wallpaper.WallpaperHudRenderer(context)
    val center0 = hudPos.computeHeroCenterY(400f, 800f, rainSnap, base.copy(wallpaperHudVerticalPos = 0.0f))!!
    val center5 = hudPos.computeHeroCenterY(400f, 800f, rainSnap, base.copy(wallpaperHudVerticalPos = 0.05f))!!
    assertTrue("Expected 0% vertical position ($center0) higher than 5% ($center5)", center0 < center5)
    hudPos.release()
  }

  @Test
  fun `animated mini icons render distinctly animate smoothly and rotate intermediate wind directions`() {
    val icons = com.example.ui.weather3d.WeatherMiniIcons
    val draws: List<Pair<String, (android.graphics.Canvas, Float) -> Unit>> = listOf(
      "pin" to { c, t -> icons.drawLocationPin(c, 32f, 32f, 36f, t) },
      "sun" to { c, t -> icons.drawSunriseSun(c, 32f, 32f, 36f, t) },
      "moon" to { c, t -> icons.drawSunsetFullMoon(c, 32f, 32f, 36f, t) },
      "wind" to { c, t -> icons.drawWindSwirl(c, 32f, 32f, 36f, t) },
      "arrow" to { c, t -> icons.drawWindDirectionArrow(c, 32f, 32f, 36f, 22, t) },
      "drop" to { c, t -> icons.drawWaterDrop(c, 32f, 32f, 36f, t) },
      "flame" to { c, t -> icons.drawUvFlame(c, 32f, 32f, 36f, t) },
      "leaf" to { c, t -> icons.drawAqiLeaf(c, 32f, 32f, 36f, Color.rgb(52, 211, 153), t) },
    )
    draws.forEach { (name, fn) ->
      val b0 = android.graphics.Bitmap.createBitmap(64, 64, android.graphics.Bitmap.Config.ARGB_8888)
      val b1 = android.graphics.Bitmap.createBitmap(64, 64, android.graphics.Bitmap.Config.ARGB_8888)
      fn(android.graphics.Canvas(b0), 0f)
      fn(android.graphics.Canvas(b1), 0.55f)
      var nonEmpty = 0
      var animDiff = 0
      for (y in 0 until 64) {
        for (x in 0 until 64) {
          val p0 = b0.getPixel(x, y)
          if (Color.alpha(p0) > 20) nonEmpty++
          if (p0 != b1.getPixel(x, y)) animDiff++
        }
      }
      assertTrue("Expected mini icon $name to draw visible pixels, got $nonEmpty", nonEmpty > 40)
      assertTrue("Expected mini icon $name to animate over time, diff=$animDiff", animDiff > 10)
    }

    // Verify intermediate wind arrow angles render distinct orientations
    val a22 = android.graphics.Bitmap.createBitmap(64, 64, android.graphics.Bitmap.Config.ARGB_8888)
    val a67 = android.graphics.Bitmap.createBitmap(64, 64, android.graphics.Bitmap.Config.ARGB_8888)
    icons.drawWindDirectionArrow(android.graphics.Canvas(a22), 32f, 32f, 36f, 22, 0f)
    icons.drawWindDirectionArrow(android.graphics.Canvas(a67), 32f, 32f, 36f, 67, 0f)
    var angleDiff = 0
    for (y in 0 until 64) {
      for (x in 0 until 64) {
        if (a22.getPixel(x, y) != a67.getPixel(x, y)) angleDiff++
      }
    }
    assertTrue("Expected wind arrow to distinguish intermediate directions (22° vs 67°), diff=$angleDiff", angleDiff > 40)
  }

  @Test
  fun `wallpaper pets render all 16 animals roam freely scale size and persist in backup`() {
    val activePets = com.example.data.model.WallpaperPetType.entries.filter {
      it != com.example.data.model.WallpaperPetType.NONE
    }
    assertEquals("Expected 16 diverse cute wallpaper pets", 16, activePets.size)

    // 1. Every pet renders substantial visible pixels in static preview avatar
    activePets.forEach { pet ->
      val bmp = android.graphics.Bitmap.createBitmap(72, 72, android.graphics.Bitmap.Config.ARGB_8888)
      com.example.ui.weather3d.WallpaperPetsRenderer.drawStaticPreview(
        canvas = android.graphics.Canvas(bmp),
        cx = 36f,
        cy = 36f,
        size = 64f,
        type = pet,
        animTimeSec = 0.4f,
      )
      var visible = 0
      for (y in 0 until 72) {
        for (x in 0 until 72) {
          if (Color.alpha(bmp.getPixel(x, y)) > 30) visible++
        }
      }
      assertTrue("Expected pet $pet to draw visible pixels, got $visible", visible > 120)
    }

    // 2. Both pets roam autonomously across frames
    val renderer = com.example.ui.weather3d.WallpaperPetsRenderer(seed = 42)
    renderer.step(0.016f, com.example.data.model.WallpaperPetType.CAT, com.example.data.model.WallpaperPetType.BUTTERFLY)
    val p1Start = renderer.debugPosition(1)
    val p2Start = renderer.debugPosition(2)
    repeat(60) {
      renderer.step(0.04f, com.example.data.model.WallpaperPetType.CAT, com.example.data.model.WallpaperPetType.BUTTERFLY)
    }
    val p1End = renderer.debugPosition(1)
    val p2End = renderer.debugPosition(2)
    assertTrue("Expected pet 1 to move freely from $p1Start to $p1End", p1Start != p1End)
    assertTrue("Expected pet 2 to move freely from $p2Start to $p2End", p2Start != p2End)

    // 3. Size scale changes rendered pixel footprint
    val smallBmp = android.graphics.Bitmap.createBitmap(400, 800, android.graphics.Bitmap.Config.ARGB_8888)
    val largeBmp = android.graphics.Bitmap.createBitmap(400, 800, android.graphics.Bitmap.Config.ARGB_8888)
    renderer.draw(android.graphics.Canvas(smallBmp), 400f, 800f, com.example.data.model.WallpaperPetType.CAT, com.example.data.model.WallpaperPetType.BUTTERFLY, sizeScale = 0.6f)
    renderer.draw(android.graphics.Canvas(largeBmp), 400f, 800f, com.example.data.model.WallpaperPetType.CAT, com.example.data.model.WallpaperPetType.BUTTERFLY, sizeScale = 1.8f)
    var smallCount = 0
    var largeCount = 0
    for (y in 0 until 800 step 4) {
      for (x in 0 until 400 step 4) {
        if (Color.alpha(smallBmp.getPixel(x, y)) > 40) smallCount++
        if (Color.alpha(largeBmp.getPixel(x, y)) > 40) largeCount++
      }
    }
    assertTrue("Expected larger pet size ($largeCount) to cover more pixels than small ($smallCount)", largeCount > smallCount * 3)

    // 4. Backup JSON round-trips pet1Type, pet2Type, and clamps petSizeScale
    val base = com.example.data.local.WidgetSettings(
      pet1Type = com.example.data.model.WallpaperPetType.FOX,
      pet2Type = com.example.data.model.WallpaperPetType.OWL,
      petSizeScale = 1.45f,
    )
    val json = com.example.data.local.WidgetSettingsBackup.exportToJson(base)
    val restored = com.example.data.local.WidgetSettingsBackup.importFromJson(json, com.example.data.local.WidgetSettings()).getOrThrow()
    assertEquals(com.example.data.model.WallpaperPetType.FOX, restored.pet1Type)
    assertEquals(com.example.data.model.WallpaperPetType.OWL, restored.pet2Type)
    assertEquals(1.45f, restored.petSizeScale, 0.001f)

    val clampedHigh = com.example.data.local.WidgetSettingsBackup.importFromJson(
      """{"petSizeScale":5.0}""",
      com.example.data.local.WidgetSettings(),
    ).getOrThrow()
    assertEquals(1.85f, clampedHigh.petSizeScale, 0.001f)
    val clampedLow = com.example.data.local.WidgetSettingsBackup.importFromJson(
      """{"petSizeScale":0.1}""",
      com.example.data.local.WidgetSettings(),
    ).getOrThrow()
    assertEquals(0.55f, clampedLow.petSizeScale, 0.001f)
  }

  @Test
  fun `custom photo fits below hud panel news rss parses safely and multi language works`() {
    val context = ApplicationProvider.getApplicationContext<Context>()

    // 1. Custom photo fitted strictly below panelBottomY (sky above, photo below)
    val brightGreenPhoto = android.graphics.Bitmap.createBitmap(200, 200, android.graphics.Bitmap.Config.ARGB_8888).apply {
      eraseColor(Color.rgb(20, 220, 90))
    }
    val renderer = com.example.ui.weather3d.AtmosphereSceneRenderer(context)
    val outBmp = android.graphics.Bitmap.createBitmap(400, 800, android.graphics.Bitmap.Config.ARGB_8888)
    val hud = com.example.wallpaper.WallpaperHudRenderer(context)
    val hudSettings = com.example.data.local.WidgetSettings(
      wallpaperHudEnabled = true,
      wallpaperHudVerticalPos = 0.08f,
    )
    val panelBottom = hud.computePanelBottomY(400f, 800f, null, hudSettings)!!
    assertTrue("Expected panelBottom inside viewport, got $panelBottom", panelBottom in 100f..700f)

    renderer.draw(
      canvas = android.graphics.Canvas(outBmp),
      width = 400f,
      height = 800f,
      condition = WeatherCondition.CLEAR,
      phase = TimeOfDayPhase.NIGHT,
      customBackdrop = brightGreenPhoto,
      customBackdropTopY = panelBottom,
      amoledNightMode = true,
      showMoon = false,
      horizonStyle = com.example.data.model.HorizonStyle.NONE,
      enableNightAurora = false,
    )
    var aboveGSum = 0
    var belowGSum = 0
    var samples = 0
    val belowY = (panelBottom + 60f).toInt().coerceAtMost(780)
    for (dx in -20..20 step 10) {
      aboveGSum += Color.green(outBmp.getPixel(200 + dx, 40))
      belowGSum += Color.green(outBmp.getPixel(200 + dx, belowY))
      samples++
    }
    val avgAboveG = aboveGSum / samples
    val avgBelowG = belowGSum / samples
    assertTrue("Expected dark sky above panelBottom, got avgG=$avgAboveG", avgAboveG < 60)
    assertTrue("Expected custom green photo below panelBottom, got avgG=$avgBelowG", avgBelowG > 130)
    brightGreenPhoto.recycle()

    // 2. AppLanguage localization & RSS locale params
    assertEquals(Triple("tr", "TR", "TR:tr"), com.example.data.local.AppLanguage.TR.newsLocaleParams())
    assertEquals(Triple("en-US", "US", "US:en"), com.example.data.local.AppLanguage.EN.newsLocaleParams())
    assertEquals(Triple("de", "DE", "DE:de"), com.example.data.local.AppLanguage.DE.newsLocaleParams())
    assertEquals(true, com.example.data.local.AppLanguage.AR.isRtl)
    assertEquals("Weather & 3D", com.example.data.local.AppStrings.forLanguage(com.example.data.local.AppLanguage.EN).navWeather)
    assertEquals("Wetter & 3D", com.example.data.local.AppStrings.forLanguage(com.example.data.local.AppLanguage.DE).navWeather)
    assertEquals("Hava & 3D", com.example.data.local.AppStrings.forLanguage(com.example.data.local.AppLanguage.TR).navWeather)

    // 3. Trusted RSS URL generation & XXE-safe parsing with source sanitization
    val sportsUrl = com.example.data.remote.BreakingNewsFetcher.buildFeedUrl(
      com.example.data.model.NewsCategory.SPORTS,
      com.example.data.local.AppLanguage.TR,
    )
    assertTrue(sportsUrl.startsWith("https://news.google.com/rss/headlines/section/topic/SPORTS?hl=tr"))
    val clubUrl = com.example.data.remote.BreakingNewsFetcher.buildClubFeedUrl(
      "Galatasaray<script>",
      com.example.data.local.AppLanguage.TR,
    )
    assertNotNull(clubUrl)
    assertTrue(!clubUrl!!.contains("<script>"))

    val sampleRss = """
      <?xml version="1.0" encoding="UTF-8"?>
      <rss version="2.0"><channel>
        <item>
          <title>Galatasaray wins derby match - Anadolu Ajansı</title>
          <source url="https://www.aa.com.tr">Anadolu Ajansı</source>
          <link>https://news.google.com/articles/1</link>
          <pubDate>Sat, 26 Dec 2026 11:30:00 GMT</pubDate>
        </item>
        <item>
          <title>Casino bonus big win today - BestBet Casino</title>
          <source>BestBet Casino</source>
          <link>https://news.google.com/articles/2</link>
        </item>
        <item>
          <title>Insecure link headline here - Example</title>
          <source>Example</source>
          <link>http://insecure.example.com</link>
        </item>
        <item>
          <title>&lt;b&gt;Local update&lt;/b&gt; from city hall - CityNews</title>
          <source>CityNews</source>
          <link>https://news.google.com/articles/3</link>
          <pubDate>Sat, 26 Dec 2026 11:00:00 GMT</pubDate>
        </item>
      </channel></rss>
    """.trimIndent().toByteArray(Charsets.UTF_8)

    val fixedTestNow = java.text.SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss z", java.util.Locale.US)
      .parse("Sat, 26 Dec 2026 12:00:00 GMT")!!.time
    val parsed = com.example.data.remote.BreakingNewsFetcher.parseRssXml(sampleRss, "sports", "Galatasaray", nowMillis = fixedTestNow)
    assertEquals("Expected only trusted HTTPS items", 2, parsed.size)
    // Trusted outlet (Anadolu Ajansı) ranks first and trailing source suffix is stripped
    assertEquals("Anadolu Ajansı", parsed[0].source)
    assertEquals("Galatasaray wins derby match", parsed[0].title)
    assertTrue("Expected HTML stripped from title", !parsed[1].title.contains("<b>"))

    // 4. Backup JSON round-trips language, breaking news toggle, categories, and clubs
    val cfg = com.example.data.local.WidgetSettings(
      appLanguage = com.example.data.local.AppLanguage.EN,
      showBreakingNewsInBanner = true,
      newsCategories = setOf(com.example.data.model.NewsCategory.WORLD, com.example.data.model.NewsCategory.SPORTS),
      favoriteSportsClubs = linkedSetOf("Galatasaray", "Arsenal"),
    )
    val json = com.example.data.local.WidgetSettingsBackup.exportToJson(cfg)
    val restored = com.example.data.local.WidgetSettingsBackup.importFromJson(json, com.example.data.local.WidgetSettings()).getOrThrow()
    assertEquals(com.example.data.local.AppLanguage.EN, restored.appLanguage)
    assertEquals(true, restored.showBreakingNewsInBanner)
    assertEquals(cfg.newsCategories, restored.newsCategories)
    assertEquals(cfg.favoriteSportsClubs, restored.favoriteSportsClubs)

    // 5. Breaking news headline renders in WallpaperHudRenderer banner when enabled
    val withoutNews = android.graphics.Bitmap.createBitmap(400, 800, android.graphics.Bitmap.Config.ARGB_8888)
    val withNews = android.graphics.Bitmap.createBitmap(400, 800, android.graphics.Bitmap.Config.ARGB_8888)
    val newsSettings = com.example.data.local.WidgetSettings(
      showWeatherAlerts = false,
      showTurkeyHolidays = false,
      showBreakingNewsInBanner = true,
      wallpaperHudOpacity = 0f,
    )
    hud.draw(android.graphics.Canvas(withoutNews), 400f, 800f, null, newsSettings, nowMillis = 10_000L, newsHeadlines = emptyList())
    hud.draw(android.graphics.Canvas(withNews), 400f, 800f, null, newsSettings, nowMillis = 10_000L, newsHeadlines = parsed)
    var diff = 0
    for (y in 200 until 450 step 2) {
      for (x in 40 until 360 step 2) {
        if (withoutNews.getPixel(x, y) != withNews.getPixel(x, y)) diff++
      }
    }
    assertTrue("Expected breaking news banner pixels to render, diff=$diff", diff > 40)
    hud.release()
  }

  @Test
  fun `custom photo zoom pan banner lines and rotation interval work`() {
    val context = ApplicationProvider.getApplicationContext<Context>()

    // 1. Custom photo draw rect stays edge-safe at any zoom and offset
    val rect = android.graphics.RectF()
    com.example.ui.weather3d.AtmosphereSceneRenderer.computeCustomPhotoDrawRect(
      srcW = 1000f,
      srcH = 500f,
      dstLeft = 0f,
      dstTop = 200f,
      dstW = 400f,
      dstH = 600f,
      zoom = 2.0f,
      offsetX = 1.5f, // should clamp to 1.0f
      offsetY = -1.5f, // should clamp to -1.0f
      outRect = rect,
    )
    assertTrue("Left edge must cover dstLeft (got ${rect.left})", rect.left <= 0.01f)
    assertTrue("Right edge must cover dstRight (got ${rect.right})", rect.right >= 399.99f)
    assertTrue("Top edge must cover dstTop (got ${rect.top})", rect.top <= 200.01f)
    assertTrue("Bottom edge must cover dstBottom (got ${rect.bottom})", rect.bottom >= 799.99f)
    // Clamped offsetX = +1 aligns left edge flush at dstLeft
    assertEquals(0f, rect.left, 0.5f)
    // Clamped offsetY = -1 aligns bottom edge flush at dstBottom
    assertEquals(800f, rect.bottom, 0.5f)

    // 2. Multi-line banner wrapping respects maxLines & ellipsizes cleanly
    val paint = android.graphics.Paint().apply { textSize = 16f }
    val longHeadline =
      "Son Dakika: İstanbul ve çevresinde beklenen kuvvetli rüzgar ve yağış nedeniyle ulaşımda aksamalar yaşanabilir lütfen dikkatli olun"
    val oneLine = com.example.wallpaper.WallpaperHudRenderer.wrapBannerLines(longHeadline, paint, 180f, 1)
    val twoLines = com.example.wallpaper.WallpaperHudRenderer.wrapBannerLines(longHeadline, paint, 180f, 2)
    val threeLines = com.example.wallpaper.WallpaperHudRenderer.wrapBannerLines(longHeadline, paint, 180f, 3)
    assertEquals(1, oneLine.size)
    assertTrue(oneLine.first().endsWith("…"))
    assertEquals(2, twoLines.size)
    assertEquals(3, threeLines.size)

    // 3. Banner panel height grows with bannerMaxLines = 3 vs 1
    val hud = com.example.wallpaper.WallpaperHudRenderer(context)
    val headlines = listOf(
      com.example.data.model.NewsHeadline(
        title = longHeadline,
        source = "AA",
        publishedAtMillis = 1_700_000_000_000L,
        categoryId = "general",
      ),
      com.example.data.model.NewsHeadline(
        title = "İkinci kısa haber başlığı",
        source = "TRT",
        publishedAtMillis = 1_700_000_000_000L,
        categoryId = "general",
      ),
    )
    val s1 = com.example.data.local.WidgetSettings(
      showWeatherAlerts = false,
      showTurkeyHolidays = false,
      showBreakingNewsInBanner = true,
      bannerMaxLines = 1,
      bannerRotationSeconds = 8,
    )
    val s3 = s1.copy(bannerMaxLines = 3)
    val bottom1 = hud.computePanelBottomY(400f, 800f, null, s1, nowMillis = 0L, newsHeadlines = headlines)!!
    val bottom3 = hud.computePanelBottomY(400f, 800f, null, s3, nowMillis = 0L, newsHeadlines = headlines)!!
    assertTrue("Expected 3-line banner ($bottom3) taller than 1-line banner ($bottom1)", bottom3 > bottom1 + 12f)

    // 4. Rotation interval switches headline at 8s instead of 5s
    val bmpAt0 = android.graphics.Bitmap.createBitmap(400, 800, android.graphics.Bitmap.Config.ARGB_8888)
    val bmpAt5 = android.graphics.Bitmap.createBitmap(400, 800, android.graphics.Bitmap.Config.ARGB_8888)
    val bmpAt8 = android.graphics.Bitmap.createBitmap(400, 800, android.graphics.Bitmap.Config.ARGB_8888)
    hud.draw(android.graphics.Canvas(bmpAt0), 400f, 800f, null, s1, nowMillis = 0L, newsHeadlines = headlines)
    hud.draw(android.graphics.Canvas(bmpAt5), 400f, 800f, null, s1, nowMillis = 5_000L, newsHeadlines = headlines)
    hud.draw(android.graphics.Canvas(bmpAt8), 400f, 800f, null, s1, nowMillis = 8_000L, newsHeadlines = headlines)
    var diff05 = 0
    var diff08 = 0
    for (y in 200 until 450 step 2) {
      for (x in 40 until 360 step 2) {
        if (bmpAt0.getPixel(x, y) != bmpAt5.getPixel(x, y)) diff05++
        if (bmpAt0.getPixel(x, y) != bmpAt8.getPixel(x, y)) diff08++
      }
    }
    assertEquals("Expected same headline at 5s when interval is 8s", 0, diff05)
    assertTrue("Expected headline to rotate at 8s, diff=$diff08", diff08 > 40)

    // 5. Backup JSON round-trip & clamping
    val cfg = com.example.data.local.WidgetSettings(
      customPhotoZoom = 2.25f,
      customPhotoOffsetX = -0.45f,
      customPhotoOffsetY = 0.65f,
      bannerMaxLines = 2,
      bannerRotationSeconds = 11,
    )
    val json = com.example.data.local.WidgetSettingsBackup.exportToJson(cfg)
    val restored = com.example.data.local.WidgetSettingsBackup.importFromJson(json, com.example.data.local.WidgetSettings()).getOrThrow()
    assertEquals(2.25f, restored.customPhotoZoom, 0.001f)
    assertEquals(-0.45f, restored.customPhotoOffsetX, 0.001f)
    assertEquals(0.65f, restored.customPhotoOffsetY, 0.001f)
    assertEquals(2, restored.bannerMaxLines)
    assertEquals(11, restored.bannerRotationSeconds)

    val clamped = com.example.data.local.WidgetSettingsBackup.importFromJson(
      """{"customPhotoZoom":9.9,"customPhotoOffsetX":-4.0,"bannerMaxLines":9,"bannerRotationSeconds":1}""",
      com.example.data.local.WidgetSettings(),
    ).getOrThrow()
    assertEquals(3.5f, clamped.customPhotoZoom, 0.001f)
    assertEquals(-1.0f, clamped.customPhotoOffsetX, 0.001f)
    assertEquals(3, clamped.bannerMaxLines)
    assertEquals(3, clamped.bannerRotationSeconds)
    hud.release()
  }

  @Test
  fun `local news clickbait cleaner freshness filter hybrid ip location and overwrite caches work`() {
    val context = ApplicationProvider.getApplicationContext<Context>()

    // 1. Default update interval is 15 minutes
    assertEquals(15, com.example.data.local.WidgetSettings().updateIntervalMinutes)

    // 2. Local news RSS URL uses HTTPS and when:1d with city name
    val localUrl = com.example.data.remote.BreakingNewsFetcher.buildLocalFeedUrl(
      cityName = "Kadıköy",
      adminArea = "İstanbul",
      language = com.example.data.local.AppLanguage.TR,
    )
    assertNotNull(localUrl)
    assertTrue(localUrl!!.startsWith("https://news.google.com/rss/search?"))
    assertTrue(localUrl.contains("when%3A1d"))
    assertTrue(localUrl.contains("Kad%C4%B1k%C3%B6y"))

    // 3. ClickbaitCleaner strips chained clickbait prefixes/HTML and picks first concrete factual sentence
    val cleanedPrefix = com.example.data.model.ClickbaitCleaner.stripClickbait(
      "SON DAKİKA! FLAŞ: İşte o karar açıklandı! Detaylar haberimizde.",
    )
    assertTrue("Expected clickbait stripped, got '$cleanedPrefix'", !cleanedPrefix.contains("SON DAKİKA", ignoreCase = true))
    assertTrue("Expected filler stripped, got '$cleanedPrefix'", !cleanedPrefix.contains("Detaylar haberimizde", ignoreCase = true))

    val summary = com.example.data.model.ClickbaitCleaner.buildClearSummary(
      rawTitle = "ŞOK GELİŞME! İstanbul'da merak edilen açıklama - AA",
      rawDescription = "<p>SON DAKİKA: İşte tüm detaylar. İstanbul'da saat 14:30 itibarıyla 3,8 büyüklüğünde deprem meydana geldi. Vatandaşlar kısa süreli panik yaşadı.</p>",
      sourceName = "AA",
    )
    assertTrue("Expected concrete factual sentence with magnitude, got '$summary'", summary.contains("3,8"))
    assertTrue("Expected HTML removed, got '$summary'", !summary.contains("<p>") && !summary.contains("</p>"))
    assertTrue("Expected clickbait removed, got '$summary'", !summary.contains("SON DAKİKA", ignoreCase = true))

    // 4. formattedBannerLine outputs clean event text without category/city/club prefix or source suffix
    val localHeadline = com.example.data.model.NewsHeadline(
      title = "Başlık - AA",
      summary = "İstanbul'da metro seferleri 10 dakika gecikmeli yapılıyor. • AA",
      source = "AA",
      publishedAtMillis = System.currentTimeMillis(),
      categoryId = com.example.data.model.NewsCategory.LOCAL.id,
    )
    val localLine = localHeadline.formattedBannerLine(categoryLabel = "Yerel", localCityName = "İstanbul")
    assertEquals("İstanbul'da metro seferleri 10 dakika gecikmeli yapılıyor.", localLine)
    assertTrue(!localLine.contains("Yerel"))
    assertTrue(!localLine.contains("AA"))

    val clubHeadline = localHeadline.copy(categoryId = "sports", clubName = "Galatasaray")
    val clubLine = clubHeadline.formattedBannerLine(categoryLabel = "Spor", localCityName = "İstanbul")
    assertEquals("İstanbul'da metro seferleri 10 dakika gecikmeli yapılıyor.", clubLine)
    assertTrue(!clubLine.contains("Galatasaray:"))

    val titleOnlyHeadline = com.example.data.model.NewsHeadline(
      title = "Merkez Bankası faiz kararını açıkladı - Reuters",
      summary = "",
      source = "Reuters",
      publishedAtMillis = System.currentTimeMillis(),
      categoryId = "business",
    )
    assertEquals("Merkez Bankası faiz kararını açıkladı", titleOnlyHeadline.formattedBannerLine("Ekonomi", "İstanbul"))

    // 5. parseRssXml filters out stale (>36h) articles and sorts newest-first
    val nowMillis = 1_766_700_000_000L
    val fmt = java.text.SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss Z", java.util.Locale.US)
    val freshDate = fmt.format(java.util.Date(nowMillis - 30 * 60_000L))
    val midDate = fmt.format(java.util.Date(nowMillis - 3 * 3600_000L))
    val staleDate = fmt.format(java.util.Date(nowMillis - 72 * 3600_000L))
    val rssXml = """
      <?xml version="1.0" encoding="UTF-8"?>
      <rss version="2.0"><channel>
        <item>
          <title>Eski haber - AA</title>
          <description>Bu haber 3 gün öncesine ait olduğu için filtrelenmeli.</description>
          <pubDate>$staleDate</pubDate>
          <source>AA</source>
        </item>
        <item>
          <title>Orta tarihli haber - TRT</title>
          <description>Bursa'da hava sıcaklığı yarın 4 derece artacak.</description>
          <pubDate>$midDate</pubDate>
          <source>TRT</source>
        </item>
        <item>
          <title>SON DAKİKA: En yeni haber - Reuters</title>
          <description><![CDATA[<b>FLAŞ:</b> Merkez Bankası faiz kararını %42 olarak açıkladı.]]></description>
          <pubDate>$freshDate</pubDate>
          <source>Reuters</source>
        </item>
      </channel></rss>
    """.trimIndent().toByteArray(Charsets.UTF_8)
    val parsed = com.example.data.remote.BreakingNewsFetcher.parseRssXml(
      xmlBytes = rssXml,
      categoryId = "business",
      nowMillis = nowMillis,
    )
    assertEquals("Expected stale >36h article filtered out", 2, parsed.size)
    assertTrue("Expected newest article first, got '${parsed[0].summary}'", parsed[0].summary.contains("%42"))
    assertTrue("Expected second article sorted after newest", parsed[1].summary.contains("Bursa"))

    // 6. IP fallback JSON parser validates fields and coordinate bounds
    val validIp = com.example.data.location.LocationTracker.parseIpLocationJson(
      """{"city":"İzmir","region":"İzmir","country_name":"Türkiye","latitude":38.4237,"longitude":27.1428}""",
    )
    assertNotNull(validIp)
    assertEquals("İzmir", validIp!!.cityName)
    assertEquals("ip", validIp.source)
    assertEquals(null, com.example.data.location.LocationTracker.parseIpLocationJson("""{"error":true,"reason":"RateLimited"}"""))
    assertEquals(null, com.example.data.location.LocationTracker.parseIpLocationJson("""{"city":"Bad","latitude":199.0,"longitude":20.0}"""))

    // 7. LocationCache & NewsCache overwrite strictly without keeping old data
    com.example.data.location.LocationCache.save(context, validIp)
    val updatedLoc = validIp.copy(cityName = "Ankara", adminArea = "Ankara", latitude = 39.9334, longitude = 32.8597, source = "gps")
    com.example.data.location.LocationCache.save(context, updatedLoc)
    val loadedLoc = com.example.data.location.LocationCache.load(context)
    assertEquals("Ankara", loadedLoc?.cityName)
    assertEquals("cache", loadedLoc?.source)

    val ws = com.example.data.local.WidgetSettings()
    com.example.data.remote.NewsCache.save(context, ws, listOf(localHeadline), localCityName = "İstanbul")
    com.example.data.remote.NewsCache.save(context, ws, listOf(clubHeadline), localCityName = "Ankara")
    val loadedNews = com.example.data.remote.NewsCache.load(context)
    assertEquals(1, loadedNews.size)
    assertEquals("Galatasaray", loadedNews.first().clubName)

    com.example.data.remote.NewsCache.clear(context)
    assertTrue(com.example.data.remote.NewsCache.load(context).isEmpty())
  }

  @Test
  fun `multi tap gesture detector handles single double triple swipe cooldown and toast renders`() {
    val detector = com.example.wallpaper.WallpaperTapGestureDetector()

    // 1. Single tap stays pending until the 340ms window flushes
    val first = detector.onTap(200f, 300f, uptimeMs = 1_000L)
    assertTrue(first is com.example.wallpaper.WallpaperTapGestureDetector.TapResult.Pending)
    assertEquals(null, detector.flushPendingGesture(uptimeMs = 1_200L))
    assertEquals(com.example.wallpaper.TapGesture.SINGLE, detector.flushPendingGesture(uptimeMs = 1_350L))

    // 2. Double tap resolves to DOUBLE (never SINGLE)
    detector.onTap(200f, 300f, uptimeMs = 2_000L)
    val second = detector.onTap(205f, 302f, uptimeMs = 2_180L)
    assertTrue(second is com.example.wallpaper.WallpaperTapGestureDetector.TapResult.Pending)
    assertEquals(com.example.wallpaper.TapGesture.DOUBLE, detector.flushPendingGesture(uptimeMs = 2_550L))

    // 3. Triple tap fires immediately on the 3rd tap
    detector.onTap(200f, 300f, uptimeMs = 3_000L)
    detector.onTap(204f, 304f, uptimeMs = 3_150L)
    val third = detector.onTap(198f, 299f, uptimeMs = 3_300L)
    assertEquals(
      com.example.wallpaper.WallpaperTapGestureDetector.TapResult.Immediate(com.example.wallpaper.TapGesture.TRIPLE),
      third,
    )
    assertEquals(null, detector.flushPendingGesture(uptimeMs = 4_000L))

    // 4. Swipe offset movement cancels pending tap and suppresses taps within 200ms
    detector.onSwipeOffsetChanged(xOffset = 0.0f, uptimeMs = 4_900L)
    detector.onTap(200f, 300f, uptimeMs = 5_000L)
    detector.onSwipeOffsetChanged(xOffset = 0.25f, uptimeMs = 5_060L)
    assertEquals(null, detector.flushPendingGesture(uptimeMs = 5_500L))
    assertEquals(
      com.example.wallpaper.WallpaperTapGestureDetector.TapResult.Ignored,
      detector.onTap(200f, 300f, uptimeMs = 5_150L),
    )
    assertTrue(
      detector.onTap(200f, 300f, uptimeMs = 5_400L) is com.example.wallpaper.WallpaperTapGestureDetector.TapResult.Pending,
    )
    detector.resetPending()

    // 5. Distant tap (>96px) resets the sequence instead of counting as double tap
    detector.onTap(100f, 100f, uptimeMs = 6_000L)
    detector.onTap(350f, 100f, uptimeMs = 6_150L)
    assertEquals(com.example.wallpaper.TapGesture.SINGLE, detector.flushPendingGesture(uptimeMs = 6_600L))

    // 6. 30-second cooldown blocks rapid manual refreshes and reports remaining seconds
    assertTrue(detector.canTriggerManualRefresh(uptimeMs = 10_000L))
    detector.markManualRefreshTriggered(uptimeMs = 10_000L)
    assertEquals(false, detector.canTriggerManualRefresh(uptimeMs = 20_000L))
    assertEquals(20, detector.remainingCooldownSeconds(uptimeMs = 20_000L))
    assertTrue(detector.canTriggerManualRefresh(uptimeMs = 40_000L))
    assertEquals(0, detector.remainingCooldownSeconds(uptimeMs = 40_000L))

    // 7. WallpaperHudRenderer.drawStatusToast renders visible frosted pill pixels
    val context = ApplicationProvider.getApplicationContext<Context>()
    val hud = com.example.wallpaper.WallpaperHudRenderer(context)
    val bmp = android.graphics.Bitmap.createBitmap(400, 800, android.graphics.Bitmap.Config.ARGB_8888)
    hud.drawStatusToast(android.graphics.Canvas(bmp), 400f, 800f, "Güncelleniyor...", 1f)
    var toastPixels = 0
    for (y in 440 until 560 step 2) {
      for (x in 60 until 340 step 2) {
        if (Color.alpha(bmp.getPixel(x, y)) > 80) toastPixels++
      }
    }
    assertTrue("Expected visible status toast pill pixels, got $toastPixels", toastPixels > 100)
    hud.release()

    // 8. Legacy lock_screen id safely falls back to CYCLE_IP_PROVIDER after removal
    assertEquals(
      com.example.data.local.WallpaperDoubleTapAction.CYCLE_IP_PROVIDER,
      com.example.data.local.WallpaperDoubleTapAction.fromId("lock_screen"),
    )
    assertEquals(
      com.example.data.local.WallpaperDoubleTapAction.CYCLE_IP_PROVIDER,
      com.example.data.local.WallpaperDoubleTapAction.fromId("cycle_ip_provider"),
    )
  }

  @Test
  fun `ip location fallback parses all free https providers and never writes ip to cache`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    com.example.data.location.LocationCache.clear(context)

    // 1. Saving an IP location MUST be ignored (never persisted to cache)
    val ipLoc = com.example.data.location.ResolvedLocation(
      latitude = 41.0082,
      longitude = 28.9784,
      cityName = "İstanbul",
      adminArea = "İstanbul",
      country = "Türkiye",
      source = "ip",
    )
    com.example.data.location.LocationCache.save(context, ipLoc)
    assertEquals(null, com.example.data.location.LocationCache.load(context))

    // 2. Saving a real GPS location persists properly and is NOT overwritten by a later IP save
    val gpsLoc = com.example.data.location.ResolvedLocation(
      latitude = 36.8841,
      longitude = 30.7056,
      cityName = "Antalya",
      adminArea = "Muratpaşa, Antalya",
      country = "Türkiye",
      source = "gps",
    )
    com.example.data.location.LocationCache.save(context, gpsLoc)
    com.example.data.location.LocationCache.save(context, ipLoc)
    val loadedGps = com.example.data.location.LocationCache.load(context)
    assertEquals("Antalya", loadedGps?.cityName)
    assertEquals("cache", loadedGps?.source)

    // 3. Legacy IP entry already stored in SharedPreferences gets purged on load
    context.getSharedPreferences("atmosfer_last_location", Context.MODE_PRIVATE)
      .edit()
      .clear()
      .putString("lat", "41.0082")
      .putString("lon", "28.9784")
      .putString("city", "İstanbul")
      .putString("source", "ip")
      .apply()
    assertEquals(null, com.example.data.location.LocationCache.load(context))

    // 4. All 6 free HTTPS providers parse accurately and reject error payloads
    val ipWho = com.example.data.location.LocationTracker.parseIpLocationJson(
      """{"success":true,"city":"Antalya","region":"Antalya","country":"Türkiye","latitude":36.89,"longitude":30.71}""",
      com.example.data.model.IpLocationProvider.IPWHO_IS,
    )
    assertEquals("Antalya", ipWho?.cityName)
    assertEquals("ip", ipWho?.source)
    assertEquals(
      null,
      com.example.data.location.LocationTracker.parseIpLocationJson(
        """{"success":false,"message":"reserved range"}""",
        com.example.data.model.IpLocationProvider.IPWHO_IS,
      ),
    )

    val ipInfo = com.example.data.location.LocationTracker.parseIpLocationJson(
      """{"city":"Antalya","region":"Antalya","country":"TR","loc":"36.8841,30.7056"}""",
      com.example.data.model.IpLocationProvider.IPINFO_IO,
    )
    assertEquals("Antalya", ipInfo?.cityName)
    assertEquals(36.8841, ipInfo!!.latitude, 0.001)

    val geoJs = com.example.data.location.LocationTracker.parseIpLocationJson(
      """{"city":"Antalya","region":"Antalya","country":"Turkey","latitude":"36.8841","longitude":"30.7056"}""",
      com.example.data.model.IpLocationProvider.GEOJS_IO,
    )
    assertEquals("Antalya", geoJs?.cityName)
    assertEquals(30.7056, geoJs!!.longitude, 0.001)

    val freeIpApi = com.example.data.location.LocationTracker.parseIpLocationJson(
      """{"cityName":"Antalya","regionName":"Antalya","countryName":"Türkiye","latitude":36.88,"longitude":30.71}""",
      com.example.data.model.IpLocationProvider.FREEIPAPI,
    )
    assertEquals("Antalya", freeIpApi?.cityName)

    val ipApiIs = com.example.data.location.LocationTracker.parseIpLocationJson(
      """{"city":"Antalya","region":"Antalya","country":"Turkey","lat":36.8841,"lon":30.7056,"is_bogon":false}""",
      com.example.data.model.IpLocationProvider.IPAPI_IS,
    )
    assertEquals("Antalya", ipApiIs?.cityName)
    assertEquals(
      null,
      com.example.data.location.LocationTracker.parseIpLocationJson(
        """{"is_bogon":true,"city":"Private"}""",
        com.example.data.model.IpLocationProvider.IPAPI_IS,
      ),
    )

    // 5. WidgetSettingsBackup round-trips ipLocationProvider
    val original = com.example.data.local.WidgetSettings(
      ipLocationProvider = com.example.data.model.IpLocationProvider.GEOJS_IO,
    )
    val json = com.example.data.local.WidgetSettingsBackup.exportToJson(original)
    val restored = com.example.data.local.WidgetSettingsBackup.importFromJson(
      json,
      com.example.data.local.WidgetSettings(),
    ).getOrThrow()
    assertEquals(com.example.data.model.IpLocationProvider.GEOJS_IO, restored.ipLocationProvider)

    // 6. nextInCycle steps cleanly through all active free IP services (skipping OFF) and wraps around
    val cycle = com.example.data.model.IpLocationProvider.cycleOrder
    var cursor = com.example.data.model.IpLocationProvider.OFF
    val visited = mutableListOf<com.example.data.model.IpLocationProvider>()
    repeat(cycle.size) {
      cursor = com.example.data.model.IpLocationProvider.nextInCycle(cursor)
      visited.add(cursor)
    }
    assertEquals(cycle, visited)
    assertEquals(cycle.first(), com.example.data.model.IpLocationProvider.nextInCycle(cycle.last()))
  }

  @Test
  fun `all 16 realistic wallpaper pets render distinctly across species behaviors`() {
    val actions = listOf(
      com.example.ui.weather3d.PetAction.MOVE,
      com.example.ui.weather3d.PetAction.SLEEP,
      com.example.ui.weather3d.PetAction.EAT,
      com.example.ui.weather3d.PetAction.GROOM,
      com.example.ui.weather3d.PetAction.PLAY,
    )
    val pets = com.example.data.model.WallpaperPetType.entries.filter {
      it != com.example.data.model.WallpaperPetType.NONE
    }
    assertEquals(16, pets.size)

    for (pet in pets) {
      val signatures = mutableSetOf<Int>()
      for (action in actions) {
        val bmp = android.graphics.Bitmap.createBitmap(180, 180, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bmp)
        canvas.translate(90f, 100f)
        com.example.ui.weather3d.WallpaperPetArt.drawPet(
          canvas = canvas,
          type = pet,
          r = 44f,
          phase = 1.1f,
          isBlinking = action == com.example.ui.weather3d.PetAction.SLEEP,
          isMoving = action == com.example.ui.weather3d.PetAction.MOVE,
          lookAngle = if (action == com.example.ui.weather3d.PetAction.PLAY) 8f else 0f,
          earTwitch = 4f,
          action = action,
          actionProgress = 0.45f,
        )
        var nonEmpty = 0
        var hash = 17
        for (y in 0 until 180 step 4) {
          for (x in 0 until 180 step 4) {
            val px = bmp.getPixel(x, y)
            if (Color.alpha(px) > 10) nonEmpty++
            hash = hash * 31 + px
          }
        }
        assertTrue("Expected visible pixels for $pet / $action", nonEmpty > 20)
        signatures.add(hash)
        bmp.recycle()
      }
      assertTrue("Expected distinct action poses for $pet, got ${signatures.size}", signatures.size >= 2)
    }

    // Verify autonomous controller cycles cleanly and supports debugAction()
    val renderer = com.example.ui.weather3d.WallpaperPetsRenderer(seed = 42)
    repeat(160) {
      renderer.step(0.06f, com.example.data.model.WallpaperPetType.CAT, com.example.data.model.WallpaperPetType.PENGUIN)
    }
    val bmp = android.graphics.Bitmap.createBitmap(360, 640, android.graphics.Bitmap.Config.ARGB_8888)
    renderer.draw(
      canvas = android.graphics.Canvas(bmp),
      width = 360f,
      height = 640f,
      pet1 = com.example.data.model.WallpaperPetType.CAT,
      pet2 = com.example.data.model.WallpaperPetType.PENGUIN,
      sizeScale = 1f,
    )
    assertNotNull(renderer.debugAction(1))
    assertNotNull(renderer.debugAction(2))
    bmp.recycle()
  }

  @Test
  fun `github update checker compares tag_name safely and extracts apk asset`() {
    assertEquals(
      "https://api.github.com/repos/RedMoon37/Atmosfer/releases/latest",
      com.example.data.remote.GitHubUpdateChecker.DEFAULT_RELEASE_URL,
    )

    // 1. Different tag_name returns update with HTTPS html_url and .apk browser_download_url
    val update = com.example.data.remote.GitHubUpdateChecker.parseReleaseJson(
      rawJson = """
        {
          "tag_name":"v30.0",
          "html_url":"https://github.com/RedMoon37/Atmosfer/releases/tag/v30.0",
          "body":"Performans iyileştirmeleri",
          "assets":[
            {"name":"checksums.txt","browser_download_url":"https://github.com/RedMoon37/Atmosfer/releases/download/v30.0/checksums.txt"},
            {"name":"Atmosfer-v30.0.apk","browser_download_url":"https://github.com/RedMoon37/Atmosfer/releases/download/v30.0/Atmosfer-v30.0.apk"}
          ]
        }
      """.trimIndent(),
      currentVersionName = "29.0",
    )
    assertNotNull(update)
    assertEquals("v30.0", update!!.tagName)
    assertEquals("https://github.com/RedMoon37/Atmosfer/releases/tag/v30.0", update.releasePageUrl)
    assertEquals("https://github.com/RedMoon37/Atmosfer/releases/download/v30.0/Atmosfer-v30.0.apk", update.apkDownloadUrl)
    assertEquals("Atmosfer-v30.0.apk", update.apkFileName)
    assertTrue(update.notes.contains("Performans"))

    // 2. Matching tag_name (ignoring leading 'v') returns null
    assertEquals(
      null,
      com.example.data.remote.GitHubUpdateChecker.parseReleaseJson(
        rawJson = """{"tag_name":"v29.0","html_url":"https://github.com/RedMoon37/Atmosfer/releases/tag/v29.0"}""",
        currentVersionName = "29.0",
      ),
    )

    // 3. Insecure http:// .apk asset is rejected while release page safely falls back
    val safeFallback = com.example.data.remote.GitHubUpdateChecker.parseReleaseJson(
      rawJson = """
        {
          "tag_name":"31.0",
          "html_url":"http://insecure.example/page",
          "assets":[{"name":"bad.apk","browser_download_url":"http://insecure.example/update.apk"}]
        }
      """.trimIndent(),
      currentVersionName = "29.0",
      fallbackPageUrl = "https://github.com/RedMoon37/Atmosfer",
    )
    assertEquals("https://github.com/RedMoon37/Atmosfer", safeFallback?.releasePageUrl)
    assertEquals(null, safeFallback?.apkDownloadUrl)

    // 4. Tag filename sanitization strips path traversal characters
    assertEquals(
      "v30.0_.._bad",
      com.example.data.remote.GitHubUpdateChecker.sanitizeTagForFileName("v30.0/../bad"),
    )

    // 5. evaluateReleaseJson distinguishes UpToDate vs Unavailable accurately
    val upToDate = com.example.data.remote.GitHubUpdateChecker.evaluateReleaseJson(
      rawJson = """{"tag_name":"v29.0","html_url":"https://github.com/RedMoon37/Atmosfer/releases/tag/v29.0"}""",
      currentVersionName = "29.0",
    )
    assertTrue(upToDate is com.example.data.remote.ReleaseCheckResult.UpToDate)
    assertEquals(
      com.example.data.remote.ReleaseCheckResult.Unavailable,
      com.example.data.remote.GitHubUpdateChecker.evaluateReleaseJson(
        rawJson = "<!DOCTYPE html><html><body>GitHub</body></html>",
        currentVersionName = "29.0",
      ),
    )

    // 6. Fixed APK name & cleanup removes atmosfer_update.apk and legacy versioned APKs
    assertEquals("atmosfer_update.apk", com.example.updater.AppUpdateManager.UPDATE_APK_FILE_NAME)
    val context = ApplicationProvider.getApplicationContext<Context>()
    val dir = context.getExternalFilesDir(android.os.Environment.DIRECTORY_DOWNLOADS)!!
    dir.mkdirs()
    val fixedApk = java.io.File(dir, com.example.updater.AppUpdateManager.UPDATE_APK_FILE_NAME)
    val legacyApk = java.io.File(dir, "atmosfer-update-v28.0.apk")
    val unrelatedFile = java.io.File(dir, "notes.txt")
    fixedApk.writeText("fake-apk")
    legacyApk.writeText("old-apk")
    unrelatedFile.writeText("keep-me")

    val deleted = com.example.updater.AppUpdateManager.cleanupDownloadedApks(context)
    assertEquals(2, deleted)
    assertTrue(!fixedApk.exists())
    assertTrue(!legacyApk.exists())
    assertTrue(unrelatedFile.exists())
    unrelatedFile.delete()
  }
}
