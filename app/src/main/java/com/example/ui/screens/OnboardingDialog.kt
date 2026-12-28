package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.LookPreset

@Composable
fun OnboardingDialog(
  onRequestLocation: () -> Unit,
  onSelectPreset: (LookPreset) -> Unit,
  onSetLiveWallpaper: () -> Unit,
  onFinish: () -> Unit,
) {
  var step by remember { mutableIntStateOf(0) }
  var selectedPreset by remember { mutableStateOf(LookPreset.DETAILED) }

  AlertDialog(
    onDismissRequest = onFinish,
    modifier = Modifier.testTag("onboarding_dialog"),
    title = {
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
          text = "Adım ${step + 1} / 3",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.primary,
        )
        Text(
          text = when (step) {
            0 -> "Konumunuzu Algılayalım"
            1 -> "Görünüm Profili Seçin"
            else -> "Canlı Duvar Kağıdını Açın"
          },
          style = MaterialTheme.typography.headlineSmall,
        )
      }
    },
    text = {
      when (step) {
        0 -> {
          Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(
              imageVector = Icons.Rounded.LocationOn,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(36.dp),
            )
            Text(
              text = "Atmosfer, mahallenize ve hava durumunuza en yakın istasyonlardan otomatik olarak doğru tahmin alabilmek için konum izni ister.",
              style = MaterialTheme.typography.bodyMedium,
            )
            Text(
              text = "Konumunuz reklam veya izleme için asla kullanılmaz.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(
              onClick = {
                onRequestLocation()
                step = 1
              },
              modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("onboarding_grant_location_button"),
            ) {
              Icon(Icons.Rounded.LocationOn, contentDescription = null)
              Spacer(modifier = Modifier.width(8.dp))
              Text("Konum İznini Ver")
            }
          }
        }

        1 -> {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.AutoFixHigh,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
              )
              Text(
                text = "İstediğiniz zaman Stüdyo'dan değiştirebilirsiniz.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            LookPreset.entries.forEach { preset ->
              val isSelected = selectedPreset == preset
              Surface(
                onClick = { selectedPreset = preset },
                shape = RoundedCornerShape(14.dp),
                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("onboarding_preset_${preset.id}"),
              ) {
                Column(modifier = Modifier.padding(12.dp)) {
                  Text(
                    text = preset.labelTr,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                  )
                  Text(
                    text = preset.descriptionTr,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          }
        }

        else -> {
          Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(
              imageVector = Icons.Rounded.Wallpaper,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(36.dp),
            )
            Text(
              text = "3D gökyüzü, gerçek Ay evreleri ve hava tahminlerini ana ekranınızda görmek için Atmosfer'i canlı duvar kağıdı olarak ayarlayabilirsiniz.",
              style = MaterialTheme.typography.bodyMedium,
            )
            Button(
              onClick = {
                onSetLiveWallpaper()
                onFinish()
              },
              modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("onboarding_set_wallpaper_button"),
            ) {
              Icon(Icons.Rounded.Wallpaper, contentDescription = null)
              Spacer(modifier = Modifier.width(8.dp))
              Text("Canlı Duvar Kağıdını Seç")
            }
          }
        }
      }
    },
    confirmButton = {
      if (step < 2) {
        Button(
          onClick = {
            if (step == 1) {
              onSelectPreset(selectedPreset)
            }
            step += 1
          },
          modifier = Modifier.testTag("onboarding_next_button"),
        ) {
          Text("İleri")
        }
      } else {
        TextButton(
          onClick = onFinish,
          modifier = Modifier.testTag("onboarding_finish_button"),
        ) {
          Text("Uygulamaya Başla")
        }
      }
    },
    dismissButton = {
      TextButton(
        onClick = onFinish,
        modifier = Modifier.testTag("onboarding_skip_button"),
      ) {
        Text("Şimdi Değil")
      }
    },
  )
}
