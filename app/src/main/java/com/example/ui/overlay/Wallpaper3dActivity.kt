package com.example.ui.overlay

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.WidgetSettingsStore
import com.example.data.model.CityWeatherSnapshot
import com.example.data.model.TimeOfDayPhase
import com.example.data.model.WeatherCondition
import com.example.data.repository.WeatherRepository
import com.example.ui.theme.AtmosferTheme
import com.example.ui.weather3d.RealisticWeatherIcon
import com.example.ui.weather3d.TemperatureColorScale
import com.example.ui.weather3d.Weather3dSceneCanvas
import com.example.ui.weather3d.rememberDeviceTiltParallax

/**
 * Displays live 3D perspective weather animations directly over the phone's existing
 * wallpaper (via windowShowWallpaper=true) without modifying the user's wallpaper.
 */
class Wallpaper3dActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()

    val repository = WeatherRepository(this)
    val settingsStore = WidgetSettingsStore(this)

    setContent {
      AtmosferTheme {
        var snapshot by remember { mutableStateOf<CityWeatherSnapshot?>(null) }
        var intensity by remember { mutableFloatStateOf(0.85f) }
        var use24h by remember { mutableStateOf(true) }
        var settings by remember { mutableStateOf(com.example.data.local.WidgetSettings()) }
        var overrideCondition by remember { mutableStateOf<WeatherCondition?>(null) }

        LaunchedEffect(Unit) {
          snapshot = repository.getSelectedSnapshotOnce()
          val s = settingsStore.getSettingsOnce()
          settings = s
          intensity = s.overlay3dIntensity
          use24h = s.use24HourClock
        }

        BackHandler { finish() }

        Wallpaper3dOverlayScreen(
          snapshot = snapshot,
          settings = settings,
          overrideCondition = overrideCondition,
          intensity = intensity,
          use24h = use24h,
          onSelectCondition = { overrideCondition = it },
          onClose = { finish() },
        )
      }
    }
  }
}

@Composable
private fun Wallpaper3dOverlayScreen(
  snapshot: CityWeatherSnapshot?,
  settings: com.example.data.local.WidgetSettings,
  overrideCondition: WeatherCondition?,
  intensity: Float,
  use24h: Boolean,
  onSelectCondition: (WeatherCondition?) -> Unit,
  onClose: () -> Unit,
) {
  val condition = overrideCondition ?: snapshot?.condition ?: WeatherCondition.RAIN
  val phase = snapshot?.currentPhase() ?: TimeOfDayPhase.AFTERNOON
  val isDay = snapshot?.isDay ?: !phase.isNightLike
  val tiltState = rememberDeviceTiltParallax(
    enabled = settings.enableGyroParallax,
    strength = settings.gyroParallaxStrength,
  )
  val (tiltX, tiltY) = tiltState.value

  Box(modifier = Modifier.fillMaxSize()) {
    // Transparent backdrop: the user's actual phone wallpaper remains untouched behind!
    Weather3dSceneCanvas(
      condition = condition,
      phase = phase,
      intensity = intensity,
      drawSkyBackdrop = false,
      sunriseLabel = snapshot?.formattedSunrise(),
      sunsetLabel = snapshot?.formattedSunset(),
      showMoon = snapshot?.isAfterSunset() ?: phase.isNightLike,
      windSpeedKmh = snapshot?.windSpeedKmh?.toFloat() ?: 12f,
      season = snapshot?.currentSeason() ?: com.example.data.model.Season.fromDate(),
      horizonStyle = settings.horizonStyle,
      amoledNightMode = settings.amoledNightMode,
      enableGlassDrops = settings.enableGlassDrops,
      enableNightAurora = settings.enableNightAurora,
      parallaxX = tiltX,
      parallaxY = tiltY,
      celestialSizeScale = settings.celestialSizeScale,
      pet1Type = settings.pet1Type,
      pet2Type = settings.pet2Type,
      petSizeScale = settings.petSizeScale,
      targetFps = settings.wallpaperTargetFps,
      modifier = Modifier.fillMaxSize(),
    )

    Column(
      modifier = Modifier
        .fillMaxSize()
        .safeDrawingPadding()
        .padding(16.dp),
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      // Top floating glass header showing live time, city, temperature, and close button
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .background(Color(0x66081224), RoundedCornerShape(24.dp))
          .border(1.dp, Color(0x44FFFFFF), RoundedCornerShape(24.dp))
          .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          modifier = Modifier.weight(1f),
        ) {
          RealisticWeatherIcon(
            condition = condition,
            isDay = isDay,
            size = 48.dp,
          )
          Column {
            Text(
              text = snapshot?.let { "${it.formattedLocalTime(use24h)} • ${it.name}" } ?: "Canlı 3D Ekran",
              style = MaterialTheme.typography.titleMedium,
              color = Color.White,
            )
            val shownTempC = if (settings.showOnlyFeelsLike) snapshot?.apparentTempC else snapshot?.currentTempC
            Text(
              text = "${shownTempC?.let { settings.tempUnit.formatShort(it) } ?: "--°"} • ${condition.labelTr}",
              style = MaterialTheme.typography.bodyMedium,
              color = TemperatureColorScale.resolveTempColor(settings, shownTempC, Color(0xFFE2E8F0)),
            )
          }
        }

        IconButton(
          onClick = onClose,
          modifier = Modifier.testTag("close_3d_overlay_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = "Kapat",
            tint = Color.White,
          )
        }
      }

      // Bottom controls: preview different 3D effects over wallpaper + close button
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .background(Color(0x66081224), RoundedCornerShape(24.dp))
          .border(1.dp, Color(0x3DFFFFFF), RoundedCornerShape(24.dp))
          .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = "Duvar kağıdınız korunarak 3D hava efekti oynatılıyor",
          style = MaterialTheme.typography.bodyMedium,
          color = Color(0xFFE2E8F0),
        )

        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          val demos = listOf(
            null to "Anlık Hava",
            WeatherCondition.RAIN to "3D Yağmur",
            WeatherCondition.SNOW to "3D Kar",
            WeatherCondition.THUNDERSTORM to "Fırtına",
            WeatherCondition.CLEAR to "Güneş / Yıldız",
          )
          demos.forEach { (demoCond, label) ->
            val selected = overrideCondition == demoCond
            FilterChip(
              selected = selected,
              onClick = { onSelectCondition(demoCond) },
              label = { Text(label) },
              colors = FilterChipDefaults.filterChipColors(
                containerColor = Color(0x33FFFFFF),
                selectedContainerColor = Color(0xFF38BDF8),
                labelColor = Color.White,
                selectedLabelColor = Color(0xFF070D19),
              ),
            )
          }
        }

        Spacer(modifier = Modifier.height(2.dp))

        Button(
          onClick = onClose,
          colors = ButtonDefaults.buttonColors(
            containerColor = Color(0xCCFFFFFF),
            contentColor = Color(0xFF070D19),
          ),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text("Uygulamaya Dön")
        }
      }
    }
  }
}
