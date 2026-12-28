package com.example.ui.weather3d

import androidx.compose.ui.graphics.Color
import com.example.data.model.TimeOfDayPhase
import com.example.data.model.WeatherCondition

data class AtmospherePalette(
  val skyTop: Color,
  val skyMid: Color,
  val skyBottom: Color,
  val horizonGlow: Color,
  val cardTint: Color,
  val accent: Color,
  val isNight: Boolean,
) {
  companion object {
    fun forState(phase: TimeOfDayPhase, condition: WeatherCondition): AtmospherePalette {
      val base =
        when (phase) {
          TimeOfDayPhase.DAWN ->
            AtmospherePalette(
              skyTop = Color(0xFF1A244D),
              skyMid = Color(0xFF5D4674),
              skyBottom = Color(0xFFE07A5F),
              horizonGlow = Color(0xFFFFB48A),
              cardTint = Color(0xFF1E1E3F),
              accent = Color(0xFFFFB703),
              isNight = false,
            )
          TimeOfDayPhase.MORNING ->
            AtmospherePalette(
              skyTop = Color(0xFF0A4D8C),
              skyMid = Color(0xFF1D84B5),
              skyBottom = Color(0xFF70C1E8),
              horizonGlow = Color(0xFFFDE68A),
              cardTint = Color(0xFF0B355E),
              accent = Color(0xFF38BDF8),
              isNight = false,
            )
          TimeOfDayPhase.AFTERNOON ->
            AtmospherePalette(
              skyTop = Color(0xFF073B76),
              skyMid = Color(0xFF0F6BAE),
              skyBottom = Color(0xFF52B6E8),
              horizonGlow = Color(0xFFBAE6FD),
              cardTint = Color(0xFF082D57),
              accent = Color(0xFFFACC15),
              isNight = false,
            )
          TimeOfDayPhase.GOLDEN_HOUR ->
            AtmospherePalette(
              skyTop = Color(0xFF2B2250),
              skyMid = Color(0xFF8C3B5D),
              skyBottom = Color(0xFFF28444),
              horizonGlow = Color(0xFFFDBA74),
              cardTint = Color(0xFF2A1D3D),
              accent = Color(0xFFFB923C),
              isNight = false,
            )
          TimeOfDayPhase.TWILIGHT ->
            AtmospherePalette(
              skyTop = Color(0xFF090F24),
              skyMid = Color(0xFF1E2952),
              skyBottom = Color(0xFF4A3B6B),
              horizonGlow = Color(0xFF818CF8),
              cardTint = Color(0xFF111936),
              accent = Color(0xFFA5B4FC),
              isNight = true,
            )
          TimeOfDayPhase.NIGHT ->
            AtmospherePalette(
              skyTop = Color(0xFF030712),
              skyMid = Color(0xFF0A1428),
              skyBottom = Color(0xFF172542),
              horizonGlow = Color(0xFF38BDF8),
              cardTint = Color(0xFF0A1224),
              accent = Color(0xFF7DD3FC),
              isNight = true,
            )
        }

      return when (condition) {
        WeatherCondition.CLOUDY, WeatherCondition.FOG ->
          base.copy(
            skyTop = blend(base.skyTop, Color(0xFF263344), 0.5f),
            skyMid = blend(base.skyMid, Color(0xFF475569), 0.55f),
            skyBottom = blend(base.skyBottom, Color(0xFF64748B), 0.55f),
            horizonGlow = blend(base.horizonGlow, Color(0xFF94A3B8), 0.6f),
          )
        WeatherCondition.DRIZZLE, WeatherCondition.RAIN, WeatherCondition.HEAVY_RAIN ->
          base.copy(
            skyTop = blend(base.skyTop, Color(0xFF0F172A), 0.55f),
            skyMid = blend(base.skyMid, Color(0xFF1E293B), 0.6f),
            skyBottom = blend(base.skyBottom, Color(0xFF334155), 0.6f),
            horizonGlow = Color(0xFF38BDF8),
            accent = Color(0xFF38BDF8),
          )
        WeatherCondition.THUNDERSTORM ->
          base.copy(
            skyTop = Color(0xFF090B16),
            skyMid = Color(0xFF1A1F36),
            skyBottom = Color(0xFF2B2E4A),
            horizonGlow = Color(0xFFC084FC),
            accent = Color(0xFFFDE047),
            isNight = true,
          )
        WeatherCondition.SNOW ->
          base.copy(
            skyTop = blend(base.skyTop, Color(0xFF1E293B), 0.45f),
            skyMid = blend(base.skyMid, Color(0xFF475569), 0.45f),
            skyBottom = blend(base.skyBottom, Color(0xFF94A3B8), 0.5f),
            horizonGlow = Color(0xFFE0F2FE),
            accent = Color(0xFFE0F2FE),
          )
        else -> base
      }
    }

    private fun blend(a: Color, b: Color, ratio: Float): Color {
      val inv = 1f - ratio
      return Color(
        red = a.red * inv + b.red * ratio,
        green = a.green * inv + b.green * ratio,
        blue = a.blue * inv + b.blue * ratio,
        alpha = 1f,
      )
    }
  }
}
