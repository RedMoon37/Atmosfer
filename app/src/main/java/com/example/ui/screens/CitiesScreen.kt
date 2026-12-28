package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.LocalAppStrings
import com.example.data.local.WidgetSettings
import com.example.data.model.CityWeatherSnapshot
import com.example.data.model.GeocodingCityResult
import com.example.ui.weather3d.AtmospherePalette
import com.example.ui.weather3d.RealisticWeatherIcon
import com.example.ui.weather3d.TemperatureColorScale

@Composable
fun CitiesScreen(
  cities: List<CityWeatherSnapshot>,
  searchQuery: String,
  searchResults: List<GeocodingCityResult>,
  isSearching: Boolean,
  autoLocationEnabled: Boolean,
  hasLocationPermission: Boolean,
  use24HourClock: Boolean,
  nowMillis: Long,
  onSearchQueryChange: (String) -> Unit,
  onAddCity: (GeocodingCityResult) -> Unit,
  onSelectCity: (Long) -> Unit,
  onDeleteCity: (Long) -> Unit,
  onMoveCity: (Long, Boolean) -> Unit = { _, _ -> },
  onToggleAutoLocation: (Boolean) -> Unit,
  onRequestLocationPermission: () -> Unit,
  settings: WidgetSettings = WidgetSettings(),
  modifier: Modifier = Modifier,
) {
  val strings = LocalAppStrings.current
  Box(
    modifier = modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background),
    contentAlignment = Alignment.TopCenter,
  ) {
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 760.dp)
        .padding(horizontal = 20.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item {
        Spacer(modifier = Modifier.height(12.dp))
        Text(
          text = strings.citiesTitle,
          style = MaterialTheme.typography.headlineLarge,
        )
        Text(
          text = strings.citiesSubtitle,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      // Auto-location card
      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          shape = RoundedCornerShape(22.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
              ) {
                Icon(
                  imageVector = Icons.Rounded.MyLocation,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                  Text(
                    text = strings.autoLocationTitle,
                    style = MaterialTheme.typography.titleMedium,
                  )
                  Text(
                    text = strings.autoLocationSub,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
              Switch(
                checked = autoLocationEnabled,
                onCheckedChange = onToggleAutoLocation,
                modifier = Modifier.testTag("auto_location_switch"),
              )
            }

            if (autoLocationEnabled && !hasLocationPermission) {
              Button(
                onClick = onRequestLocationPermission,
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("grant_location_button"),
              ) {
                Text(strings.grantLocationPermission)
              }
            }
          }
        }
      }

      // City Search Bar
      item {
        OutlinedTextField(
          value = searchQuery,
          onValueChange = onSearchQueryChange,
          placeholder = { Text(strings.searchCityHint) },
          leadingIcon = {
            Icon(Icons.Rounded.Search, contentDescription = "Şehir Ara")
          },
          trailingIcon = {
            if (isSearching) {
              CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            } else if (searchQuery.isNotEmpty()) {
              IconButton(onClick = { onSearchQueryChange("") }) {
                Icon(Icons.Rounded.Close, contentDescription = "Temizle")
              }
            }
          },
          singleLine = true,
          shape = RoundedCornerShape(18.dp),
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
          ),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("city_search_input"),
        )
      }

      // Search Results
      if (searchResults.isNotEmpty()) {
        items(searchResults, key = { "search_${it.id}" }) { result ->
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
              .fillMaxWidth()
              .clickable { onAddCity(result) }
              .testTag("search_result_${result.id}"),
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(text = result.name, style = MaterialTheme.typography.titleMedium)
                if (result.displaySubtitle.isNotBlank()) {
                  Text(
                    text = result.displaySubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
              IconButton(onClick = { onAddCity(result) }) {
                Icon(
                  imageVector = Icons.Rounded.AddCircleOutline,
                  contentDescription = "${result.name} ekle",
                  tint = MaterialTheme.colorScheme.primary,
                )
              }
            }
          }
        }
      }

      // Saved Cities Section
      item {
        Text(
          text = "Kayıtlı Şehirler (${cities.size})",
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(top = 6.dp),
        )
      }

      if (cities.isEmpty()) {
        item {
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.LocationOn,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp),
              )
              Text("Henüz şehir eklenmedi", style = MaterialTheme.typography.titleMedium)
              Text(
                "Yukarıdaki arama kutusundan şehir ekleyebilir veya konum izni verebilirsiniz.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      } else {
        items(cities, key = { it.cityId }) { city ->
          val idx = cities.indexOf(city)
          val canMoveUp = !city.isCurrentLocation && idx > 0 && !cities[idx - 1].isCurrentLocation
          val canMoveDown = !city.isCurrentLocation && idx in 0 until cities.lastIndex && !cities[idx + 1].isCurrentLocation
          SavedCityCard(
            city = city,
            settings = settings,
            use24HourClock = use24HourClock,
            nowMillis = nowMillis,
            canMoveUp = canMoveUp,
            canMoveDown = canMoveDown,
            onMoveUp = { onMoveCity(city.cityId, true) },
            onMoveDown = { onMoveCity(city.cityId, false) },
            onSelect = { onSelectCity(city.cityId) },
            onDelete = { onDeleteCity(city.cityId) },
          )
        }
      }

      item { Spacer(modifier = Modifier.height(16.dp)) }
    }
  }
}

@Composable
private fun SavedCityCard(
  city: CityWeatherSnapshot,
  settings: WidgetSettings,
  use24HourClock: Boolean,
  nowMillis: Long,
  canMoveUp: Boolean,
  canMoveDown: Boolean,
  onMoveUp: () -> Unit,
  onMoveDown: () -> Unit,
  onSelect: () -> Unit,
  onDelete: () -> Unit,
) {
  val phase = city.currentPhase(nowMillis)
  val palette = AtmospherePalette.forState(phase, city.condition)

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(22.dp))
      .background(
        Brush.horizontalGradient(
          colors = listOf(palette.skyTop, palette.skyMid, palette.skyBottom),
        ),
      )
      .border(
        width = if (city.isSelected) 2.dp else 1.dp,
        color = if (city.isSelected) Color.White else Color(0x33FFFFFF),
        shape = RoundedCornerShape(22.dp),
      )
      .clickable(onClick = onSelect)
      .padding(horizontal = 16.dp, vertical = 14.dp)
      .testTag("saved_city_card_${city.cityId}"),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    RealisticWeatherIcon(
      condition = city.condition,
      isDay = city.isDay,
      size = 48.dp,
    )

    Spacer(modifier = Modifier.width(12.dp))

    Column(modifier = Modifier.weight(1f)) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          text = city.name,
          style = MaterialTheme.typography.headlineSmall,
          color = Color.White,
        )
        if (city.isSelected) {
          Icon(
            imageVector = Icons.Rounded.CheckCircle,
            contentDescription = "Seçili",
            tint = Color(0xFF34D399),
            modifier = Modifier.size(18.dp),
          )
        }
      }

      if (city.adminArea.isNotBlank() && !city.adminArea.equals(city.name, ignoreCase = true)) {
        Text(
          text = city.adminArea,
          style = MaterialTheme.typography.bodySmall,
          color = Color(0xCCFFFFFF),
          maxLines = 1,
        )
      }

      Text(
        text = "${city.formattedLocalTime(use24HourClock, nowMillis)} • ${city.condition.labelTr}",
        style = MaterialTheme.typography.bodyMedium,
        color = Color(0xFFE2E8F0),
      )
    }

    val shownTempC = if (settings.showOnlyFeelsLike) city.apparentTempC else city.currentTempC
    Text(
      text = settings.tempUnit.formatShort(shownTempC),
      style = MaterialTheme.typography.displayMedium,
      color = TemperatureColorScale.resolveTempColor(settings, shownTempC, Color.White),
    )

    if (!city.isCurrentLocation && (canMoveUp || canMoveDown)) {
      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(
          onClick = onMoveUp,
          enabled = canMoveUp,
          modifier = Modifier.testTag("move_city_up_${city.cityId}"),
        ) {
          Icon(
            imageVector = Icons.Rounded.KeyboardArrowUp,
            contentDescription = "${city.name} şehrini yukarı taşı",
            tint = if (canMoveUp) Color.White else Color(0x55FFFFFF),
          )
        }
        IconButton(
          onClick = onMoveDown,
          enabled = canMoveDown,
          modifier = Modifier.testTag("move_city_down_${city.cityId}"),
        ) {
          Icon(
            imageVector = Icons.Rounded.KeyboardArrowDown,
            contentDescription = "${city.name} şehrini aşağı taşı",
            tint = if (canMoveDown) Color.White else Color(0x55FFFFFF),
          )
        }
      }
    }

    IconButton(
      onClick = onDelete,
      modifier = Modifier.testTag("delete_city_button_${city.cityId}"),
    ) {
      Icon(
        imageVector = Icons.Rounded.DeleteOutline,
        contentDescription = "${city.name} şehrini sil",
        tint = Color(0xFFFCA5A5),
      )
    }
  }
}
