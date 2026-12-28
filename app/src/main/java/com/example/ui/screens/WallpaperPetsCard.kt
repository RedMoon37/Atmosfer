package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.LocalAppStrings
import com.example.data.local.WidgetSettings
import com.example.data.model.PetMovement
import com.example.data.model.WallpaperPetType
import com.example.ui.weather3d.WallpaperPetsRenderer
import kotlin.math.roundToInt

/**
 * Studio controls for picking up to 2 cute free-roaming animated wallpaper pets
 * with live procedural mini-avatars and an adjustable size slider.
 */
@Composable
fun WallpaperPetsSectionContent(
  settings: WidgetSettings,
  animTimeSecProvider: () -> Float,
  onPet1Change: (WallpaperPetType) -> Unit,
  onPet2Change: (WallpaperPetType) -> Unit,
  onPetSizeChange: (Float) -> Unit,
) {
  val strings = LocalAppStrings.current
  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Text(
      text = strings.petIntroText,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    PetPickerRow(
      title = strings.pet1Label,
      selected = settings.pet1Type,
      animTimeSecProvider = animTimeSecProvider,
      tagPrefix = "pet1",
      onSelect = onPet1Change,
    )

    PetPickerRow(
      title = strings.pet2Label,
      selected = settings.pet2Type,
      animTimeSecProvider = animTimeSecProvider,
      tagPrefix = "pet2",
      onSelect = onPet2Change,
    )

    val pct = (settings.petSizeScale * 100).roundToInt()
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = strings.petSizeLabel,
        style = MaterialTheme.typography.labelLarge,
      )
      Text(
        text = "%$pct",
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.primary,
      )
    }
    Slider(
      value = settings.petSizeScale,
      onValueChange = onPetSizeChange,
      valueRange = 0.55f..1.85f,
      modifier = Modifier.testTag("pet_size_slider"),
    )
  }
}

@Composable
private fun PetPickerRow(
  title: String,
  selected: WallpaperPetType,
  animTimeSecProvider: () -> Float,
  tagPrefix: String,
  onSelect: (WallpaperPetType) -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(text = title, style = MaterialTheme.typography.labelLarge)
      Text(
        text =
          if (selected == WallpaperPetType.NONE) {
            LocalAppStrings.current.petOffLabel
          } else {
            "${selected.labelTr} • ${selected.movement.labelTr()}"
          },
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }

    LazyRow(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      items(WallpaperPetType.entries, key = { it.id }) { pet ->
        val isSelected = selected == pet
        val bgColor =
          if (isSelected) MaterialTheme.colorScheme.primaryContainer
          else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        val borderColor =
          if (isSelected) MaterialTheme.colorScheme.primary
          else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
        val contentColor =
          if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
          else MaterialTheme.colorScheme.onSurface

        Box(
          modifier = Modifier
            .heightIn(min = 68.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(bgColor)
            .border(
              width = if (isSelected) 2.dp else 1.dp,
              color = borderColor,
              shape = RoundedCornerShape(16.dp),
            )
            .clickable { onSelect(pet) }
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .semantics { contentDescription = "$title: ${pet.labelTr}" }
            .testTag("${tagPrefix}_${pet.id}"),
          contentAlignment = Alignment.Center,
        ) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            if (pet == WallpaperPetType.NONE) {
              Box(
                modifier = Modifier.size(34.dp),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = Icons.Rounded.Block,
                  contentDescription = null,
                  tint = contentColor.copy(alpha = 0.72f),
                  modifier = Modifier.size(22.dp),
                )
              }
            } else {
              Canvas(modifier = Modifier.size(34.dp)) {
                drawIntoCanvas { canvas ->
                  WallpaperPetsRenderer.drawStaticPreview(
                    canvas = canvas.nativeCanvas,
                    cx = size.width / 2f,
                    cy = size.height / 2f,
                    size = minOf(size.width, size.height),
                    type = pet,
                    // Only animate the selected chip so 30+ unselected mini-pets don't redraw every frame.
                    animTimeSec = if (isSelected) animTimeSecProvider() else 0f,
                  )
                }
              }
            }
            Text(
              text = pet.labelTr,
              style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
              ),
              color = contentColor,
              maxLines = 1,
            )
          }
        }
      }
      item { Spacer(modifier = Modifier.width(2.dp)) }
    }
  }
}

private fun PetMovement.labelTr(): String =
  when (this) {
    PetMovement.WALK -> "Yürür"
    PetMovement.HOP -> "Zıplar"
    PetMovement.FLY -> "Uçar"
  }
