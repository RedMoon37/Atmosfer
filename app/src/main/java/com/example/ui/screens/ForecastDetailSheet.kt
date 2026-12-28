package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.dp
import com.example.data.local.AqiUtils
import com.example.data.local.WidgetSettings
import com.example.data.model.CityWeatherSnapshot
import com.example.data.model.DailyForecast
import com.example.data.model.HourlyForecast
import com.example.ui.weather3d.RealisticWeatherIcon
import com.example.ui.weather3d.TemperatureColorScale
import kotlin.math.roundToInt

/**
 * Smooth Canvas temperature trend curve plotted above/below the hourly chips.
 */
@Composable
fun HourlyTemperatureChart(
  items: List<HourlyForecast>,
  settings: WidgetSettings,
  modifier: Modifier = Modifier,
) {
  if (items.size < 2) return
  val points = items.take(12)
  val minT = points.minOf { it.tempC }
  val maxT = points.maxOf { it.tempC }.coerceAtLeast(minT + 1.0)
  val span = (maxT - minT).coerceAtLeast(1.0)

  Canvas(
    modifier = modifier
      .fillMaxWidth()
      .height(68.dp),
  ) {
    val padX = 24f
    val padTop = 26f
    val padBottom = 16f
    val usableW = (size.width - padX * 2f).coerceAtLeast(20f)
    val usableH = (size.height - padTop - padBottom).coerceAtLeast(16f)

    val coords = points.mapIndexed { idx, h ->
      val x = padX + usableW * (idx.toFloat() / (points.lastIndex.toFloat().coerceAtLeast(1f)))
      val frac = ((h.tempC - minT) / span).toFloat().coerceIn(0f, 1f)
      val y = padTop + usableH * (1f - frac)
      Offset(x, y)
    }

    val linePath = Path().apply {
      moveTo(coords.first().x, coords.first().y)
      for (i in 0 until coords.lastIndex) {
        val c0 = coords[i]
        val c1 = coords[i + 1]
        val midX = (c0.x + c1.x) * 0.5f
        cubicTo(midX, c0.y, midX, c1.y, c1.x, c1.y)
      }
    }

    val fillPath = Path().apply {
      addPath(linePath)
      lineTo(coords.last().x, size.height)
      lineTo(coords.first().x, size.height)
      close()
    }

    drawPath(
      path = fillPath,
      brush = Brush.verticalGradient(
        colors = listOf(Color(0x5538BDF8), Color(0x0038BDF8)),
        startY = padTop,
        endY = size.height,
      ),
    )

    drawPath(
      path = linePath,
      brush = Brush.horizontalGradient(
        colors = listOf(
          TemperatureColorScale.LOW_TEMP_BLUE,
          Color(0xFFFDE047),
          TemperatureColorScale.HIGH_TEMP_RED,
        ),
      ),
      style = Stroke(width = 4.5f, cap = StrokeCap.Round),
    )

    val labelPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
      color = android.graphics.Color.WHITE
      textSize = 26f
      textAlign = android.graphics.Paint.Align.CENTER
      isFakeBoldText = true
    }

    coords.forEachIndexed { idx, pt ->
      val tempC = points[idx].tempC
      val dotColor =
        if (settings.autoTempColor) TemperatureColorScale.composeColorForCelsius(tempC)
        else Color.White
      drawCircle(color = Color(0xAA081224), radius = 8f, center = pt)
      drawCircle(color = dotColor, radius = 5.5f, center = pt)
      if (idx == 0 || idx == coords.lastIndex || idx % 2 == 0) {
        labelPaint.color =
          if (settings.autoTempColor) TemperatureColorScale.colorArgbForCelsius(tempC)
          else android.graphics.Color.WHITE
        drawContext.canvas.nativeCanvas.drawText(
          settings.tempUnit.formatShort(tempC),
          pt.x,
          pt.y - 12f,
          labelPaint,
        )
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ForecastDetailSheet(
  city: CityWeatherSnapshot?,
  hourly: HourlyForecast?,
  daily: DailyForecast?,
  settings: WidgetSettings,
  onDismiss: () -> Unit,
) {
  if (hourly == null && daily == null) return
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 24.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      if (hourly != null) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = "${city?.name ?: ""} • ${hourly.hourLabel}",
              style = MaterialTheme.typography.titleLarge,
            )
            Text(
              text = hourly.condition.labelTr,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RealisticWeatherIcon(condition = hourly.condition, isDay = hourly.isDay, size = 44.dp)
            Text(
              text = settings.tempUnit.formatShort(hourly.tempC),
              style = MaterialTheme.typography.displaySmall,
              color = TemperatureColorScale.resolveTempColor(
                settings,
                hourly.tempC,
                MaterialTheme.colorScheme.onSurface,
              ),
            )
          }
        }

        DetailGridRow(
          leftLabel = "Hissedilen",
          leftValue = hourly.apparentTempC?.let { settings.tempUnit.formatShort(it) } ?: "—",
          rightLabel = "Yağış İhtimali",
          rightValue = "%${hourly.precipProbPercent}",
        )
        DetailGridRow(
          leftLabel = "Nem",
          leftValue = hourly.humidityPercent?.let { "%$it" } ?: "—",
          rightLabel = "Rüzgar",
          rightValue = hourly.windSpeedKmh?.let { settings.windUnit.format(it) } ?: "—",
        )
        DetailGridRow(
          leftLabel = "Basınç",
          leftValue = hourly.pressureHpa?.let { "${it.roundToInt()} hPa" } ?: "—",
          rightLabel = "Görüş Mesafesi",
          rightValue = city?.visibilityKm?.let { String.format("%.1f km", it) } ?: "—",
        )
      } else if (daily != null) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = "${city?.name ?: ""} • ${daily.dayFullTr}",
              style = MaterialTheme.typography.titleLarge,
            )
            Text(
              text = daily.condition.labelTr,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          RealisticWeatherIcon(condition = daily.condition, isDay = true, size = 48.dp)
        }

        DetailGridRow(
          leftLabel = "En Yüksek",
          leftValue = settings.tempUnit.formatShort(daily.tempMaxC),
          rightLabel = "En Düşük",
          rightValue = settings.tempUnit.formatShort(daily.tempMinC),
          leftColor = TemperatureColorScale.HIGH_TEMP_RED,
          rightColor = TemperatureColorScale.LOW_TEMP_BLUE,
        )
        DetailGridRow(
          leftLabel = "Yağış İhtimali",
          leftValue = "%${daily.precipProbPercent}",
          rightLabel = "Toplam Yağış",
          rightValue = daily.precipSumMm?.let { String.format("%.1f mm", it) } ?: "—",
        )
        DetailGridRow(
          leftLabel = "Maks. Rüzgar",
          leftValue = daily.windSpeedMaxKmh?.let { settings.windUnit.format(it) } ?: "—",
          rightLabel = "Maks. UV İndeksi",
          rightValue = daily.uvIndexMax?.let { "${it.roundToInt()}" } ?: "—",
        )
      }

      // Show current Air Quality when available
      city?.airQualityIndex?.let { aqi ->
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color(AqiUtils.colorArgb(aqi)).copy(alpha = 0.16f))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column {
              Text(
                text = "Hava Kalitesi (Avrupa AQI)",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
              )
              val pmDetail = buildList {
                city.pm25?.let { add("PM2.5: ${it.roundToInt()}") }
                city.pm10?.let { add("PM10: ${it.roundToInt()}") }
              }.joinToString(" • ")
              if (pmDetail.isNotEmpty()) {
                Text(
                  text = pmDetail,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            Text(
              text = "$aqi • ${AqiUtils.labelTr(aqi)}",
              style = MaterialTheme.typography.titleMedium,
              color = Color(AqiUtils.colorArgb(aqi)),
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(16.dp))
    }
  }
}

@Composable
private fun DetailGridRow(
  leftLabel: String,
  leftValue: String,
  rightLabel: String,
  rightValue: String,
  leftColor: Color = MaterialTheme.colorScheme.onSurface,
  rightColor: Color = MaterialTheme.colorScheme.onSurface,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    DetailMetricTile(leftLabel, leftValue, leftColor, Modifier.weight(1f))
    DetailMetricTile(rightLabel, rightValue, rightColor, Modifier.weight(1f))
  }
}

@Composable
private fun DetailMetricTile(
  label: String,
  value: String,
  valueColor: Color,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier
      .clip(RoundedCornerShape(16.dp))
      .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
      .padding(horizontal = 14.dp, vertical = 10.dp),
    verticalArrangement = Arrangement.spacedBy(2.dp),
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
      text = value,
      style = MaterialTheme.typography.titleMedium,
      color = valueColor,
    )
  }
}
