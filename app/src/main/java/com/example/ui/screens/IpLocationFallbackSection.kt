package com.example.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.IpLocationProvider

@Composable
fun IpLocationFallbackSectionContent(
  selectedProvider: IpLocationProvider,
  isTesting: Boolean,
  testResult: String?,
  onProviderChange: (IpLocationProvider) -> Unit,
  onTestProvider: (IpLocationProvider) -> Unit,
) {
  val context = LocalContext.current

  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Icon(
      imageVector = Icons.Rounded.Public,
      contentDescription = null,
      tint = MaterialTheme.colorScheme.primary,
    )
    Text(
      text = "Cihaz GPS servisi kapalıysa veya konum alınamazsa seçtiğiniz ücretsiz HTTPS IP servisi devreye girer. IP konumları kalıcı önbelleğe yazılmaz.",
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }

  IpLocationProvider.entries.forEach { provider ->
    val selected = selectedProvider == provider
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = 48.dp)
        .clip(RoundedCornerShape(14.dp))
        .background(
          if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
          else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        )
        .clickable { onProviderChange(provider) }
        .padding(horizontal = 12.dp, vertical = 10.dp)
        .testTag("ip_provider_option_${provider.id}"),
    ) {
      RadioButton(
        selected = selected,
        onClick = { onProviderChange(provider) },
      )
      Spacer(modifier = Modifier.width(6.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(text = provider.displayName, style = MaterialTheme.typography.titleSmall)
        Text(
          text = provider.descriptionTr,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      if (selected) {
        Icon(
          imageVector = Icons.Rounded.CheckCircle,
          contentDescription = "Seçili",
          tint = MaterialTheme.colorScheme.tertiary,
          modifier = Modifier.size(20.dp),
        )
      }
    }
  }

  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    OutlinedButton(
      onClick = { onTestProvider(selectedProvider) },
      enabled = !isTesting && selectedProvider != IpLocationProvider.OFF,
      modifier = Modifier
        .weight(1f)
        .heightIn(min = 48.dp)
        .testTag("test_ip_provider_button"),
    ) {
      if (isTesting) {
        CircularProgressIndicator(
          modifier = Modifier.size(16.dp),
          strokeWidth = 2.dp,
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text("Deneniyor...")
      } else {
        Text("Servisi Test Et")
      }
    }
    OutlinedButton(
      onClick = {
        runCatching {
          context.startActivity(
            Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS).apply {
              addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
          )
        }
      },
      modifier = Modifier
        .weight(1f)
        .heightIn(min = 48.dp)
        .testTag("open_location_settings_button"),
    ) {
      Icon(
        imageVector = Icons.Rounded.MyLocation,
        contentDescription = null,
        modifier = Modifier.size(16.dp),
      )
      Spacer(modifier = Modifier.width(6.dp))
      Text("Konum Ayarları")
    }
  }

  if (!testResult.isNullOrBlank()) {
    Text(
      text = testResult,
      style = MaterialTheme.typography.bodySmall,
      fontWeight = FontWeight.Medium,
      color = MaterialTheme.colorScheme.primary,
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(12.dp))
        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f))
        .padding(horizontal = 12.dp, vertical = 8.dp)
        .testTag("ip_provider_test_result"),
    )
  }
}
