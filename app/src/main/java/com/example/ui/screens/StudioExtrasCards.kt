package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.VerticalAlignTop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.LookPreset
import com.example.data.local.WallpaperDoubleTapAction
import com.example.data.local.WidgetSettings
import com.example.data.local.WidgetSettingsBackup
import com.example.data.model.CityWeatherSnapshot
import java.util.Locale

@Composable
fun CollapsibleStudioSection(
  title: String,
  subtitle: String? = null,
  initiallyExpanded: Boolean = false,
  tagId: String,
  content: @Composable ColumnScope.() -> Unit,
) {
  var expanded by rememberSaveable(tagId) { mutableStateOf(initiallyExpanded) }
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    shape = RoundedCornerShape(22.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 56.dp)
          .clickable { expanded = !expanded }
          .padding(horizontal = 16.dp, vertical = 12.dp)
          .testTag("studio_section_toggle_$tagId"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
          Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
          )
          if (!subtitle.isNullOrBlank()) {
            Text(
              text = subtitle,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        Icon(
          imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
          contentDescription = if (expanded) "Bölümü daralt" else "Bölümü genişlet",
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      AnimatedVisibility(visible = expanded) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
          content = content,
        )
      }
    }
  }
}

@Composable
fun LookPresetsCard(
  onApplyPreset: (LookPreset) -> Unit,
  onAutoFitAboveIcons: () -> Unit,
  onResetDefaults: () -> Unit,
) {
  var showResetDialog by remember { mutableStateOf(false) }

  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    shape = RoundedCornerShape(22.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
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
          text = "Hazır Görünüm Profilleri",
          style = MaterialTheme.typography.titleMedium,
        )
      }
      Text(
        text = "Tek dokunuşla uyumlu saat, tahmin ve atmosfer düzeni uygulayın.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        LookPreset.entries.forEach { preset ->
          Surface(
            onClick = { onApplyPreset(preset) },
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
            modifier = Modifier
              .width(156.dp)
              .testTag("look_preset_${preset.id}"),
          ) {
            Column(
              modifier = Modifier.padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Text(
                text = preset.labelTr,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = preset.descriptionTr,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
              )
            }
          }
        }
      }
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedButton(
          onClick = onAutoFitAboveIcons,
          modifier = Modifier
            .weight(1f)
            .heightIn(min = 48.dp)
            .testTag("autofit_above_icons_button"),
        ) {
          Icon(Icons.Rounded.VerticalAlignTop, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("İkonların Üstüne Sığdır", maxLines = 1)
        }
        OutlinedButton(
          onClick = { showResetDialog = true },
          modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag("reset_defaults_button"),
        ) {
          Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("Sıfırla")
        }
      }
    }
  }

  if (showResetDialog) {
    AlertDialog(
      onDismissRequest = { showResetDialog = false },
      title = { Text("Varsayılanlara Sıfırla") },
      text = {
        Text("Tüm saat, renk, atmosfer ve bildirim ayarları başlangıç değerlerine döndürülecek. Kayıtlı şehirleriniz silinmez.")
      },
      confirmButton = {
        Button(
          onClick = {
            showResetDialog = false
            onResetDefaults()
          },
          modifier = Modifier.testTag("confirm_reset_defaults_button"),
        ) {
          Text("Sıfırla")
        }
      },
      dismissButton = {
        TextButton(onClick = { showResetDialog = false }) {
          Text("Vazgeç")
        }
      },
    )
  }
}

@Composable
fun NotificationsAndDoubleTapSectionContent(
  settings: WidgetSettings,
  onNotificationsEnabledChange: (Boolean) -> Unit,
  onQuietHoursChange: (Int, Int) -> Unit,
  onDoubleTapActionChange: (WallpaperDoubleTapAction) -> Unit,
  savedCities: List<CityWeatherSnapshot> = emptyList(),
  onSelectCity: (Long) -> Unit = {},
  onDeleteCity: (Long) -> Unit = {},
  onManageCitiesClick: () -> Unit = {},
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Icon(
      imageVector = Icons.Rounded.NotificationsActive,
      contentDescription = null,
      tint = MaterialTheme.colorScheme.primary,
    )
    Text(
      text = "Akıllı Hava Uyarıları",
      style = MaterialTheme.typography.titleSmall,
      modifier = Modifier.weight(1f),
    )
    Switch(
      checked = settings.weatherNotificationsEnabled,
      onCheckedChange = onNotificationsEnabledChange,
      modifier = Modifier.testTag("notifications_enabled_switch"),
    )
  }
  Text(
    text = "Fırtına, don, kuvvetli rüzgar veya 2 saat içinde yüksek yağış ihtimali olduğunda sessiz bildirim gönderir.",
    style = MaterialTheme.typography.bodySmall,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
  )

  if (settings.weatherNotificationsEnabled) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Text(
        text = "Sessiz Saatler (Bildirim Gönderilmez)",
        style = MaterialTheme.typography.labelLarge,
      )
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        QuietHourStepper(
          label = "Başlangıç",
          hour = settings.quietHoursStart,
          tagPrefix = "quiet_start",
          onChange = { onQuietHoursChange(it, settings.quietHoursEnd) },
        )
        QuietHourStepper(
          label = "Bitiş",
          hour = settings.quietHoursEnd,
          tagPrefix = "quiet_end",
          onChange = { onQuietHoursChange(settings.quietHoursStart, it) },
        )
      }
    }
  }

  Spacer(modifier = Modifier.height(6.dp))
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Icon(
      imageVector = Icons.Rounded.TouchApp,
      contentDescription = null,
      tint = MaterialTheme.colorScheme.primary,
    )
    Text(
      text = "Duvar Kağıdı Dokunma Etkileşimleri",
      style = MaterialTheme.typography.titleSmall,
    )
  }
  Text(
    text = "• Tek Tıklama: Hava durumu ve haberleri anında yeniler (30 sn bekleme süreli, \"Güncelleniyor...\" göstergeli).\n" +
      "• Çift Tıklama: Aşağıdan seçtiğiniz eylemi çalıştırır (varsayılan: Yedek IP servisleri arasında geçiş).\n" +
      "• Üç Tıklama: Mevcut konum ve kayıtlı lokasyonlar arasında sırayla geçiş yapar (yerel haberlerle birlikte).",
    style = MaterialTheme.typography.bodySmall,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
  )
  Text(
    text = "Çift Tıklama Eylemi",
    style = MaterialTheme.typography.labelLarge,
  )
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .horizontalScroll(rememberScrollState()),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    WallpaperDoubleTapAction.entries.forEach { action ->
      FilterChip(
        selected = settings.doubleTapAction == action,
        onClick = { onDoubleTapActionChange(action) },
        label = { Text(action.labelTr) },
        modifier = Modifier.testTag("double_tap_${action.id}"),
      )
    }
  }
  Spacer(modifier = Modifier.height(4.dp))
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Icon(
        imageVector = Icons.Rounded.LocationOn,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(18.dp),
      )
      Text(
        text = "Kayıtlı Lokasyonlar (${savedCities.size})",
        style = MaterialTheme.typography.titleSmall,
      )
    }
    OutlinedButton(
      onClick = onManageCitiesClick,
      modifier = Modifier
        .heightIn(min = 48.dp)
        .testTag("manage_saved_locations_button"),
    ) {
      Text("Şehir Ekle")
    }
  }
  if (savedCities.isEmpty()) {
    Text(
      text = "Üç tıklamayla geçiş yapmak için Şehirler sekmesinden konum ekleyin.",
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  } else {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
      savedCities.forEachIndexed { idx, city ->
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
              if (city.isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
              else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            )
            .clickable { onSelectCity(city.cityId) }
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("saved_location_item_${city.cityId}"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            val title = buildString {
              append("${idx + 1}. ${city.name}")
              if (city.isCurrentLocation) append(" (GPS)")
            }
            Text(
              text = title,
              style = MaterialTheme.typography.bodyMedium,
              fontWeight = if (city.isSelected) FontWeight.Bold else FontWeight.Normal,
            )
            if (city.adminArea.isNotBlank() && !city.adminArea.equals(city.name, ignoreCase = true)) {
              Text(
                text = city.adminArea,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
          if (!city.isCurrentLocation && savedCities.size > 1) {
            IconButton(
              onClick = { onDeleteCity(city.cityId) },
              modifier = Modifier.testTag("delete_saved_location_${city.cityId}"),
            ) {
              Icon(
                imageVector = Icons.Rounded.DeleteOutline,
                contentDescription = "${city.name} sil",
                tint = MaterialTheme.colorScheme.error,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun QuietHourStepper(
  label: String,
  hour: Int,
  tagPrefix: String,
  onChange: (Int) -> Unit,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    IconButton(
      onClick = { onChange((hour + 23) % 24) },
      modifier = Modifier.testTag("${tagPrefix}_dec"),
    ) {
      Text("−", style = MaterialTheme.typography.titleMedium)
    }
    Text(
      text = String.format(Locale.US, "%02d:00", hour),
      style = MaterialTheme.typography.titleSmall,
      fontWeight = FontWeight.SemiBold,
    )
    IconButton(
      onClick = { onChange((hour + 1) % 24) },
      modifier = Modifier.testTag("${tagPrefix}_inc"),
    ) {
      Text("+", style = MaterialTheme.typography.titleMedium)
    }
  }
}

@Composable
fun BackupAndPrivacySectionContent(
  settings: WidgetSettings,
  onImportJson: (String, (Result<WidgetSettings>) -> Unit) -> Unit,
) {
  val context = LocalContext.current
  var statusMessage by remember { mutableStateOf<String?>(null) }
  var showImportDialog by remember { mutableStateOf(false) }

  Text(
    text = "Ayarlarınızı JSON metni olarak kopyalayıp paylaşabilir veya başka bir cihazdan geri yükleyebilirsiniz. Depolama izni gerekmez.",
    style = MaterialTheme.typography.bodySmall,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
  )

  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    OutlinedButton(
      onClick = {
        val json = WidgetSettingsBackup.exportToJson(settings)
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("Atmosfer Ayar Yedeği", json))
        statusMessage = "Ayarlar panoya kopyalandı."
      },
      modifier = Modifier
        .weight(1f)
        .heightIn(min = 48.dp)
        .testTag("backup_copy_button"),
    ) {
      Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
      Spacer(modifier = Modifier.width(6.dp))
      Text("Kopyala")
    }
    OutlinedButton(
      onClick = {
        val json = WidgetSettingsBackup.exportToJson(settings)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
          type = "text/plain"
          putExtra(Intent.EXTRA_SUBJECT, "Atmosfer Ayar Yedeği")
          putExtra(Intent.EXTRA_TEXT, json)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Ayarları Paylaş"))
      },
      modifier = Modifier
        .weight(1f)
        .heightIn(min = 48.dp)
        .testTag("backup_share_button"),
    ) {
      Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
      Spacer(modifier = Modifier.width(6.dp))
      Text("Paylaş")
    }
  }

  OutlinedButton(
    onClick = { showImportDialog = true },
    modifier = Modifier
      .fillMaxWidth()
      .heightIn(min = 48.dp)
      .testTag("backup_import_button"),
  ) {
    Icon(Icons.Rounded.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
    Spacer(modifier = Modifier.width(6.dp))
    Text("Yedekten İçe Aktar")
  }

  if (!statusMessage.isNullOrBlank()) {
    Text(
      text = statusMessage!!,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.primary,
      modifier = Modifier.testTag("backup_status_text"),
    )
  }

  Spacer(modifier = Modifier.height(6.dp))
  Box(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(16.dp))
      .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
      .padding(14.dp)
      .testTag("privacy_summary_card"),
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.Shield,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(20.dp),
        )
        Text(
          text = "Gizlilik Özeti",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
        )
      }
      Text(
        text = "• Reklam, izleme veya analiz SDK'sı yoktur.\n" +
          "• Hesap girişi veya bulut veritabanı kullanılmaz; ayarlar ve şehirleriniz yalnızca cihazınızda saklanır.\n" +
          "• Konum bilgisi sadece anlık hava verisi almak için ücretsiz hava sağlayıcılarına (Open-Meteo, MET Norway, NOAA) iletilir.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }

  if (showImportDialog) {
    ImportSettingsDialog(
      onDismiss = { showImportDialog = false },
      onConfirm = { raw ->
        onImportJson(raw) { result ->
          statusMessage = if (result.isSuccess) {
            "Ayarlar başarıyla içe aktarıldı."
          } else {
            "İçe aktarma başarısız: ${result.exceptionOrNull()?.message ?: "Geçersiz veri"}"
          }
        }
        showImportDialog = false
      },
    )
  }
}

@Composable
private fun ImportSettingsDialog(
  onDismiss: () -> Unit,
  onConfirm: (String) -> Unit,
) {
  val context = LocalContext.current
  var input by remember { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Ayar Yedeğini İçe Aktar") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "Paylaşılan veya kopyalanan JSON metnini aşağıya yapıştırın.",
          style = MaterialTheme.typography.bodySmall,
        )
        OutlinedButton(
          onClick = {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val clipText = clipboard.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()
            if (!clipText.isNullOrBlank()) {
              input = clipText
            }
          },
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("backup_paste_button"),
        ) {
          Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Panodan Yapıştır")
        }
        OutlinedTextField(
          value = input,
          onValueChange = { input = it.take(8_192) },
          label = { Text("JSON Yedek Metni") },
          minLines = 3,
          maxLines = 6,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("backup_import_input"),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onConfirm(input) },
        enabled = input.isNotBlank(),
        modifier = Modifier.testTag("backup_import_confirm_button"),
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
