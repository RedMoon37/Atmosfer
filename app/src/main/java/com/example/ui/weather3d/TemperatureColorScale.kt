package com.example.ui.weather3d

import android.graphics.Color as AndroidColor
import androidx.compose.ui.graphics.Color
import com.example.data.local.WidgetSettings

/**
 * Smooth, high-contrast thermal color scale mapping real Celsius temperatures
 * to legible colors across dark, dusk, twilight, and bright daylight skies.
 */
object TemperatureColorScale {

  val HIGH_TEMP_RED_ARGB: Int = AndroidColor.rgb(248, 92, 92)      // crisp red for all highs
  val LOW_TEMP_BLUE_ARGB: Int = AndroidColor.rgb(96, 165, 250)     // crisp blue for all lows
  val SUNRISE_GOLD_ARGB: Int = AndroidColor.rgb(254, 240, 138)     // warm sunrise gold
  val SUNSET_NIGHT_BLUE_ARGB: Int = AndroidColor.rgb(75, 123, 255) // readable gece mavisi for sunset

  val HIGH_TEMP_RED: Color = Color(HIGH_TEMP_RED_ARGB)
  val LOW_TEMP_BLUE: Color = Color(LOW_TEMP_BLUE_ARGB)
  val SUNRISE_GOLD: Color = Color(SUNRISE_GOLD_ARGB)
  val SUNSET_NIGHT_BLUE: Color = Color(SUNSET_NIGHT_BLUE_ARGB)

  private val stops: Array<Pair<Double, Int>> = arrayOf(
    -12.0 to AndroidColor.rgb(147, 197, 253), // deep freeze: bright frost blue
    0.0 to AndroidColor.rgb(56, 189, 248),    // freezing: crisp ice cyan-blue
    10.0 to AndroidColor.rgb(45, 212, 191),   // cool: fresh teal-aqua
    18.0 to AndroidColor.rgb(110, 231, 183),  // mild: soft mint green
    24.0 to AndroidColor.rgb(253, 224, 71),   // warm: sunny gold
    30.0 to AndroidColor.rgb(251, 146, 60),   // hot: vibrant amber-orange
    38.0 to AndroidColor.rgb(248, 113, 113),  // very hot: warm coral-red
  )

  fun colorArgbForCelsius(tempC: Double): Int {
    if (tempC <= stops.first().first) return stops.first().second
    if (tempC >= stops.last().first) return stops.last().second
    for (i in 0 until stops.lastIndex) {
      val (t0, c0) = stops[i]
      val (t1, c1) = stops[i + 1]
      if (tempC in t0..t1) {
        val f = ((tempC - t0) / (t1 - t0)).toFloat().coerceIn(0f, 1f)
        val r = (AndroidColor.red(c0) + (AndroidColor.red(c1) - AndroidColor.red(c0)) * f).toInt()
        val g = (AndroidColor.green(c0) + (AndroidColor.green(c1) - AndroidColor.green(c0)) * f).toInt()
        val b = (AndroidColor.blue(c0) + (AndroidColor.blue(c1) - AndroidColor.blue(c0)) * f).toInt()
        return AndroidColor.rgb(r.coerceIn(0, 255), g.coerceIn(0, 255), b.coerceIn(0, 255))
      }
    }
    return AndroidColor.WHITE
  }

  fun composeColorForCelsius(tempC: Double): Color = Color(colorArgbForCelsius(tempC))

  /**
   * Resolves the active clock color (main time, seconds, AM/PM suffix).
   * When [WidgetSettings.clockFollowsFeelsLikeColor] is true and a live temperature exists,
   * the clock dynamically reflects the feels-like thermal color.
   */
  fun resolveClockColorArgb(settings: WidgetSettings, apparentTempC: Double?): Int {
    return if (settings.clockFollowsFeelsLikeColor && apparentTempC != null) {
      colorArgbForCelsius(apparentTempC)
    } else {
      settings.clockColorArgb
    }
  }

  fun resolveTempColorArgb(
    settings: WidgetSettings,
    tempC: Double?,
    fallbackArgb: Int,
  ): Int {
    return if (settings.autoTempColor && tempC != null) {
      colorArgbForCelsius(tempC)
    } else {
      fallbackArgb
    }
  }

  fun resolveTempColor(
    settings: WidgetSettings,
    tempC: Double?,
    fallback: Color,
  ): Color {
    return if (settings.autoTempColor && tempC != null) {
      composeColorForCelsius(tempC)
    } else {
      fallback
    }
  }
}
