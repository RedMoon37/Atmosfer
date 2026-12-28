package com.example.ui.screens

import android.app.DatePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.EditCalendar
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.WidgetSettings
import com.example.data.model.CountdownMode
import com.example.data.model.CustomCountdown
import com.example.data.model.HorizonStyle
import com.example.data.model.TempUnit
import com.example.data.model.TimeOfDayPhase
import com.example.data.model.WeatherCondition
import com.example.data.model.WindUnit
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

data class PreviewSimulationPreset(
  val id: String,
  val label: String,
  val condition: WeatherCondition? = null,
  val phase: TimeOfDayPhase? = null,
  val forceFullMoon: Boolean = false,
  val windSpeedKmh: Float? = null,
)

object StudioSimulationPresets {
  val all: List<PreviewSimulationPreset> = listOf(
    PreviewSimulationPreset(id = "live", label = "Gerçek Hava"),
    PreviewSimulationPreset(
      id = "sunny",
      label = "Güneşli",
      condition = WeatherCondition.CLEAR,
      phase = TimeOfDayPhase.AFTERNOON,
      windSpeedKmh = 9f,
    ),
    PreviewSimulationPreset(
      id = "full_moon",
      label = "Dolunay",
      condition = WeatherCondition.CLEAR,
      phase = TimeOfDayPhase.NIGHT,
      forceFullMoon = true,
      windSpeedKmh = 10f,
    ),
    PreviewSimulationPreset(
      id = "storm",
      label = "Fırtına",
      condition = WeatherCondition.THUNDERSTORM,
      phase = TimeOfDayPhase.NIGHT,
      windSpeedKmh = 46f,
    ),
    PreviewSimulationPreset(
      id = "rain",
      label = "Yağmur",
      condition = WeatherCondition.RAIN,
      phase = TimeOfDayPhase.TWILIGHT,
      windSpeedKmh = 24f,
    ),
    PreviewSimulationPreset(
      id = "snow",
      label = "Kar",
      condition = WeatherCondition.SNOW,
      phase = TimeOfDayPhase.MORNING,
      windSpeedKmh = 16f,
    ),
    PreviewSimulationPreset(
      id = "sunset",
      label = "Gün Batımı",
      condition = WeatherCondition.PARTLY_CLOUDY,
      phase = TimeOfDayPhase.GOLDEN_HOUR,
      windSpeedKmh = 14f,
    ),
    PreviewSimulationPreset(
      id = "fog",
      label = "Sisli",
      condition = WeatherCondition.FOG,
      phase = TimeOfDayPhase.DAWN,
      windSpeedKmh = 8f,
    ),
  )
}

@Composable
fun AtmosphereHorizonCard(
  settings: WidgetSettings,
  onCelestialSizeChange: (Float) -> Unit,
  onHorizonStyleChange: (HorizonStyle) -> Unit,
  onEnableGyroParallaxChange: (Boolean) -> Unit,
  onGyroParallaxStrengthChange: (Float) -> Unit,
  onAmoledNightModeChange: (Boolean) -> Unit,
  onAutoContrastModeChange: (Boolean) -> Unit,
  onEnableGlassDropsChange: (Boolean) -> Unit,
  onEnableNightAuroraChange: (Boolean) -> Unit,
  wrapInCard: Boolean = true,
) {
  val body: @Composable () -> Unit = {
    Column(
      modifier = if (wrapInCard) Modifier.padding(16.dp) else Modifier,
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      if (wrapInCard) {
        Text(
          text = "Atmosfer, Derinlik ve Ufuk",
          style = MaterialTheme.typography.titleMedium,
        )
      }
      Text(
        text = "Güneş / Ay Boyutu: ${(settings.celestialSizeScale * 100).roundToInt()}%",
        style = MaterialTheme.typography.labelLarge,
      )
      Slider(
        value = settings.celestialSizeScale,
        onValueChange = onCelestialSizeChange,
        valueRange = 0.60f..1.60f,
        modifier = Modifier.testTag("celestial_size_slider"),
      )
      Text(
        text = "Ufuk Silueti",
        style = MaterialTheme.typography.labelLarge,
      )
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        HorizonStyle.entries.forEach { style ->
          FilterChip(
            selected = settings.horizonStyle == style,
            onClick = { onHorizonStyleChange(style) },
            label = { Text(style.labelTr) },
            modifier = Modifier.testTag("horizon_style_${style.id}"),
          )
        }
      }
      EnhancementSwitch(
        label = "Jiroskop ile 3D Eğim Derinliği",
        checked = settings.enableGyroParallax,
        onCheckedChange = onEnableGyroParallaxChange,
      )
      if (settings.enableGyroParallax) {
        Text(
          text = "Eğim Derinliği Seviyesi: ${(settings.gyroParallaxStrength * 100).roundToInt()}%",
          style = MaterialTheme.typography.labelLarge,
        )
        Slider(
          value = settings.gyroParallaxStrength,
          onValueChange = onGyroParallaxStrengthChange,
          valueRange = 0.20f..2.00f,
          modifier = Modifier.testTag("gyro_strength_slider"),
        )
      }
      EnhancementSwitch(
        label = "AMOLED Saf Siyah Gece Modu",
        checked = settings.amoledNightMode,
        onCheckedChange = onAmoledNightModeChange,
      )
      EnhancementSwitch(
        label = "Otomatik Gündüz / Gece Kontrastı",
        checked = settings.autoContrastMode,
        onCheckedChange = onAutoContrastModeChange,
      )
      EnhancementSwitch(
        label = "Yağmurda Camda Su Damlaları",
        checked = settings.enableGlassDrops,
        onCheckedChange = onEnableGlassDropsChange,
      )
      EnhancementSwitch(
        label = "Gece Samanyolu ve Kutup Parıltısı",
        checked = settings.enableNightAurora,
        onCheckedChange = onEnableNightAuroraChange,
      )
    }
  }
  if (wrapInCard) {
    Card(
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      shape = RoundedCornerShape(22.dp),
      modifier = Modifier.fillMaxWidth(),
    ) { body() }
  } else {
    body()
  }
}

@Composable
fun ExtraMetricsAlertsCountdownCard(
  settings: WidgetSettings,
  nowMillis: Long,
  onShowHourlyPrecipProbChange: (Boolean) -> Unit,
  onShowExtraMetricsRowChange: (Boolean) -> Unit,
  onShowWeatherAlertsChange: (Boolean) -> Unit,
  onCountdownModeChange: (CountdownMode) -> Unit,
  onCustomCountdownSave: (String, String) -> Unit,
  onBannerMaxLinesChange: (Int) -> Unit = {},
  onBannerRotationSecondsChange: (Int) -> Unit = {},
  wrapInCard: Boolean = true,
) {
  var showCountdownDialog by remember { mutableStateOf(false) }

  val body: @Composable () -> Unit = {
    Column(
      modifier = if (wrapInCard) Modifier.padding(16.dp) else Modifier,
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      if (wrapInCard) {
        Text(
          text = "Ek Bilgiler, Uyarı ve Geri Sayım",
          style = MaterialTheme.typography.titleMedium,
        )
      }
      EnhancementSwitch(
        label = "Saatlik Yağış İhtimalini (%) Göster",
        checked = settings.showHourlyPrecipProb,
        onCheckedChange = onShowHourlyPrecipProbChange,
      )
      EnhancementSwitch(
        label = "Nem ve UV İndeksi Satırı",
        checked = settings.showExtraMetricsRow,
        onCheckedChange = onShowExtraMetricsRowChange,
      )
      EnhancementSwitch(
        label = "Hava Uyarı Bandı (Fırtına, Don, Rüzgar)",
        checked = settings.showWeatherAlerts,
        onCheckedChange = onShowWeatherAlertsChange,
      )
      BannerDisplayControls(
        bannerMaxLines = settings.bannerMaxLines,
        bannerRotationSeconds = settings.bannerRotationSeconds,
        onBannerMaxLinesChange = onBannerMaxLinesChange,
        onBannerRotationSecondsChange = onBannerRotationSecondsChange,
      )

      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = "Uyarı Bandı Geri Sayım Modu",
        style = MaterialTheme.typography.labelLarge,
      )
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        CountdownMode.entries.forEach { mode ->
          FilterChip(
            selected = settings.countdownMode == mode,
            onClick = { onCountdownModeChange(mode) },
            label = { Text(mode.labelTr) },
            modifier = Modifier.testTag("countdown_mode_${mode.id}"),
          )
        }
      }

      val customPreview =
        CustomCountdown.formatLine(
          title = settings.customCountdownTitle,
          dateIso = settings.customCountdownDateIso,
          nowMillis = nowMillis,
        )
      if (!customPreview.isNullOrBlank()) {
        Text(
          text = customPreview,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.primary,
        )
      }

      OutlinedButton(
        onClick = { showCountdownDialog = true },
        modifier = Modifier
          .fillMaxWidth()
          .height(48.dp)
          .testTag("edit_custom_countdown_button"),
      ) {
        Icon(Icons.Rounded.EditCalendar, contentDescription = null)
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          if (settings.customCountdownTitle.isBlank()) "Özel Geri Sayım Ekle"
          else "Özel Geri Sayımı Düzenle",
        )
      }
    }
  }
  if (wrapInCard) {
    Card(
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      shape = RoundedCornerShape(22.dp),
      modifier = Modifier.fillMaxWidth(),
    ) { body() }
  } else {
    body()
  }

  if (showCountdownDialog) {
    CustomCountdownDialog(
      initialTitle = settings.customCountdownTitle,
      initialDateIso = settings.customCountdownDateIso,
      onDismiss = { showCountdownDialog = false },
      onSave = { title, dateIso ->
        onCustomCountdownSave(title, dateIso)
        showCountdownDialog = false
      },
    )
  }
}

@Composable
private fun CustomCountdownDialog(
  initialTitle: String,
  initialDateIso: String,
  onDismiss: () -> Unit,
  onSave: (String, String) -> Unit,
) {
  val context = LocalContext.current
  var title by remember { mutableStateOf(initialTitle) }
  var dateIso by remember {
    mutableStateOf(
      initialDateIso.ifBlank {
        val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 30) }
        String.format(
          Locale.US,
          "%04d-%02d-%02d",
          cal.get(Calendar.YEAR),
          cal.get(Calendar.MONTH) + 1,
          cal.get(Calendar.DAY_OF_MONTH),
        )
      },
    )
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Özel Geri Sayım") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
          value = title,
          onValueChange = { title = it.take(40) },
          label = { Text("Etkinlik Adı (ör. Doğum Günü)") },
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("custom_countdown_title_input"),
        )
        OutlinedButton(
          onClick = {
            val parts = dateIso.split('-')
            val cal = Calendar.getInstance()
            val y = parts.getOrNull(0)?.toIntOrNull() ?: cal.get(Calendar.YEAR)
            val m = (parts.getOrNull(1)?.toIntOrNull() ?: (cal.get(Calendar.MONTH) + 1)) - 1
            val d = parts.getOrNull(2)?.toIntOrNull() ?: cal.get(Calendar.DAY_OF_MONTH)
            DatePickerDialog(
              context,
              { _, pickedYear, pickedMonth, pickedDay ->
                dateIso = String.format(Locale.US, "%04d-%02d-%02d", pickedYear, pickedMonth + 1, pickedDay)
              },
              y,
              m,
              d,
            ).show()
          },
          modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag("custom_countdown_date_button"),
        ) {
          Icon(Icons.Rounded.CalendarMonth, contentDescription = null)
          Spacer(modifier = Modifier.width(8.dp))
          Text("Tarih: $dateIso")
        }
      }
    },
    confirmButton = {
      Button(
        onClick = { onSave(title, dateIso) },
        modifier = Modifier.testTag("custom_countdown_save_button"),
      ) {
        Text("Kaydet")
      }
    },
    dismissButton = {
      Row {
        if (initialTitle.isNotBlank()) {
          TextButton(onClick = { onSave("", "") }) {
            Text("Temizle")
          }
        }
        TextButton(onClick = onDismiss) {
          Text("Vazgeç")
        }
      }
    },
  )
}

@Composable
fun UnitsAndSmartBatteryCard(
  settings: WidgetSettings,
  onTempUnitChange: (TempUnit) -> Unit,
  onWindUnitChange: (WindUnit) -> Unit,
  onSmartBatterySaverChange: (Boolean) -> Unit,
  wrapInCard: Boolean = true,
) {
  val body: @Composable () -> Unit = {
    Column(
      modifier = if (wrapInCard) Modifier.padding(16.dp) else Modifier,
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      if (wrapInCard) {
        Text(
          text = "Birimler ve Akıllı Pil",
          style = MaterialTheme.typography.titleMedium,
        )
      }
      Text(
        text = "Sıcaklık Birimi",
        style = MaterialTheme.typography.labelLarge,
      )
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TempUnit.entries.forEach { unit ->
          FilterChip(
            selected = settings.tempUnit == unit,
            onClick = { onTempUnitChange(unit) },
            label = { Text(unit.labelTr) },
            modifier = Modifier.testTag("temp_unit_${unit.id}"),
          )
        }
      }

      Text(
        text = "Rüzgar Hızı Birimi",
        style = MaterialTheme.typography.labelLarge,
      )
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        WindUnit.entries.forEach { unit ->
          FilterChip(
            selected = settings.windUnit == unit,
            onClick = { onWindUnitChange(unit) },
            label = { Text(unit.labelTr) },
            modifier = Modifier.testTag("wind_unit_${unit.id}"),
          )
        }
      }

      EnhancementSwitch(
        label = "Akıllı Pil Tasarrufu",
        checked = settings.smartBatterySaver,
        onCheckedChange = onSmartBatterySaverChange,
      )
      Text(
        text = "Pil tasarruf modu açıldığında veya şarj %20'nin altına indiğinde animasyonlar otomatik olarak 15 FPS'e düşer.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
  if (wrapInCard) {
    Card(
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      shape = RoundedCornerShape(22.dp),
      modifier = Modifier.fillMaxWidth(),
    ) { body() }
  } else {
    body()
  }
}

@Composable
private fun EnhancementSwitch(
  label: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(vertical = 2.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodyLarge,
      modifier = Modifier
        .weight(1f)
        .padding(end = 12.dp),
    )
    Switch(checked = checked, onCheckedChange = onCheckedChange)
  }
}

@Composable
fun CustomClockColorDialog(
  initialColorArgb: Int,
  onDismiss: () -> Unit,
  onColorPicked: (Int) -> Unit,
) {
  val initialHsv = remember(initialColorArgb) {
    FloatArray(3).also { android.graphics.Color.colorToHSV(initialColorArgb, it) }
  }
  var hue by remember(initialColorArgb) { mutableStateOf(initialHsv[0]) }
  var sat by remember(initialColorArgb) { mutableStateOf(initialHsv[1]) }
  var brightness by remember(initialColorArgb) { mutableStateOf(initialHsv[2].coerceAtLeast(0.15f)) }

  val previewArgb = android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, brightness))
  val hexLabel = String.format(Locale.US, "#%06X", 0xFFFFFF and previewArgb)

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Özel Saat Rengi") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Box(
            modifier = Modifier
              .size(44.dp)
              .clip(CircleShape)
              .background(Color(previewArgb))
              .border(2.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
          )
          Text(
            text = "Önizleme: $hexLabel",
            style = MaterialTheme.typography.titleMedium,
          )
        }
        Text(
          text = "Ton: ${hue.roundToInt()}°",
          style = MaterialTheme.typography.labelLarge,
        )
        Slider(
          value = hue,
          onValueChange = { hue = it },
          valueRange = 0f..360f,
          modifier = Modifier.testTag("custom_color_hue_slider"),
        )
        Text(
          text = "Doygunluk: ${(sat * 100).roundToInt()}%",
          style = MaterialTheme.typography.labelLarge,
        )
        Slider(
          value = sat,
          onValueChange = { sat = it },
          valueRange = 0f..1f,
          modifier = Modifier.testTag("custom_color_sat_slider"),
        )
        Text(
          text = "Parlaklık: ${(brightness * 100).roundToInt()}%",
          style = MaterialTheme.typography.labelLarge,
        )
        Slider(
          value = brightness,
          onValueChange = { brightness = it },
          valueRange = 0.08f..1f,
          modifier = Modifier.testTag("custom_color_val_slider"),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onColorPicked(previewArgb) },
        modifier = Modifier.testTag("custom_color_apply_button"),
      ) {
        Text("Uygula")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Vazgeç")
      }
    },
  )
}
