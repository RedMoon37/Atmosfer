package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.AppLanguage
import com.example.data.local.LocalAppStrings
import com.example.data.local.WidgetSettings
import com.example.data.model.NewsCategory
import com.example.data.model.NewsHeadline
import com.example.data.model.PopularSportsClubs

/**
 * In-app language picker affecting the entire UI, calendar/weather wording,
 * Live Wallpaper HUD, and breaking-news RSS region/language.
 */
@Composable
fun LanguageSelectorSectionContent(
  selectedLanguage: AppLanguage,
  onLanguageChange: (AppLanguage) -> Unit,
) {
  val strings = LocalAppStrings.current
  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Icon(
        imageVector = Icons.Rounded.Language,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(20.dp),
      )
      Text(
        text = strings.languageHint,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }

    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      AppLanguage.entries.forEach { lang ->
        FilterChip(
          selected = selectedLanguage == lang,
          onClick = { onLanguageChange(lang) },
          label = { Text(lang.nativeName) },
          modifier = Modifier.testTag("lang_chip_${lang.id}"),
        )
      }
    }
  }
}

/**
 * Studio controls for verified breaking news headlines in the unified alert banner,
 * including multi-category selection and favorite sports club tracking.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BreakingNewsSectionContent(
  settings: WidgetSettings,
  headlines: List<NewsHeadline>,
  isRefreshingNews: Boolean,
  onToggleBreakingNews: (Boolean) -> Unit,
  onToggleCategory: (NewsCategory) -> Unit,
  onToggleClub: (String) -> Unit,
  onAddCustomClub: (String) -> Unit,
  onRemoveClub: (String) -> Unit,
  onRefreshNews: () -> Unit,
  onBannerMaxLinesChange: (Int) -> Unit = {},
  onBannerRotationSecondsChange: (Int) -> Unit = {},
) {
  val strings = LocalAppStrings.current
  var customClubText by remember { mutableStateOf("") }

  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = strings.showBreakingNewsSwitch,
        style = MaterialTheme.typography.bodyLarge,
        modifier = Modifier
          .weight(1f)
          .padding(end = 12.dp),
      )
      Switch(
        checked = settings.showBreakingNewsInBanner,
        onCheckedChange = onToggleBreakingNews,
        modifier = Modifier.testTag("toggle_breaking_news_switch"),
      )
    }

    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Icon(
        imageVector = Icons.Rounded.VerifiedUser,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.tertiary,
        modifier = Modifier.size(18.dp),
      )
      Text(
        text = strings.trustedSourcesNote,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }

    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    BannerDisplayControls(
      bannerMaxLines = settings.bannerMaxLines,
      bannerRotationSeconds = settings.bannerRotationSeconds,
      onBannerMaxLinesChange = onBannerMaxLinesChange,
      onBannerRotationSecondsChange = onBannerRotationSecondsChange,
    )

    if (settings.showBreakingNewsInBanner) {
      Text(
        text = strings.newsCategoriesTitle,
        style = MaterialTheme.typography.labelLarge,
      )
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        NewsCategory.entries.forEach { cat ->
          val selected = settings.newsCategories.contains(cat)
          FilterChip(
            selected = selected,
            onClick = { onToggleCategory(cat) },
            label = { Text(strings.categoryLabel(cat)) },
            modifier = Modifier.testTag("news_cat_${cat.id}"),
          )
        }
      }

      if (settings.newsCategories.contains(NewsCategory.SPORTS)) {
        Spacer(modifier = Modifier.height(4.dp))
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.SportsSoccer,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
          )
          Text(
            text = strings.sportsClubsTitle,
            style = MaterialTheme.typography.labelLarge,
          )
        }
        Text(
          text = strings.sportsClubsSub,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        // Custom club entry
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedTextField(
            value = customClubText,
            onValueChange = { customClubText = it.take(32) },
            placeholder = { Text(strings.addCustomClubHint) },
            singleLine = true,
            modifier = Modifier
              .weight(1f)
              .testTag("custom_club_input"),
          )
          Button(
            onClick = {
              val cleaned = PopularSportsClubs.sanitizeClubName(customClubText)
              if (cleaned.length >= 2) {
                onAddCustomClub(cleaned)
                customClubText = ""
              }
            },
            enabled = customClubText.trim().length >= 2,
            modifier = Modifier
              .height(52.dp)
              .testTag("add_custom_club_button"),
          ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(strings.addButton)
          }
        }

        // Selected custom clubs not in curated list
        val extraClubs = settings.favoriteSportsClubs.filter { c ->
          PopularSportsClubs.curatedClubs.none { it.equals(c, ignoreCase = true) }
        }
        if (extraClubs.isNotEmpty()) {
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            extraClubs.forEach { club ->
              InputChip(
                selected = true,
                onClick = { onRemoveClub(club) },
                label = { Text(club) },
                trailingIcon = {
                  Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = club,
                    modifier = Modifier.size(16.dp),
                  )
                },
                modifier = Modifier.testTag("extra_club_$club"),
              )
            }
          }
        }

        // Curated popular clubs across Turkey & Europe
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          PopularSportsClubs.curatedClubs.forEach { club ->
            val selected = settings.favoriteSportsClubs.any { it.equals(club, ignoreCase = true) }
            FilterChip(
              selected = selected,
              onClick = { onToggleClub(club) },
              label = { Text(club) },
              modifier = Modifier.testTag("club_chip_$club"),
            )
          }
        }
      }

      OutlinedButton(
        onClick = onRefreshNews,
        enabled = !isRefreshingNews,
        modifier = Modifier
          .fillMaxWidth()
          .height(48.dp)
          .testTag("refresh_news_button"),
      ) {
        if (isRefreshingNews) {
          CircularProgressIndicator(
            modifier = Modifier.size(18.dp),
            strokeWidth = 2.dp,
          )
        } else {
          Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(strings.refreshNewsButton)
      }

      if (headlines.isNotEmpty()) {
        Surface(
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            headlines.take(3).forEach { h ->
              Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Newspaper,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier
                    .padding(top = 2.dp)
                    .size(15.dp),
                )
                Column {
                  val catLabel = NewsCategory.fromId(h.categoryId)?.let { strings.categoryLabel(it) }
                  val prefix = h.clubName?.takeIf { it.isNotBlank() } ?: catLabel
                  val body = h.summary.ifBlank { h.title }
                  Text(
                    text = if (!prefix.isNullOrBlank()) "$prefix: $body" else body,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    maxLines = 3,
                  )
                  if (h.source.isNotBlank()) {
                    Text(
                      text = h.source,
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
              }
            }
          }
        }
      } else {
        Text(
          text = strings.noHeadlinesYet,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

/**
 * Shared controls for alert/news banner line count (1–3 lines) and rotation interval (3–15 s).
 */
@Composable
fun BannerDisplayControls(
  bannerMaxLines: Int,
  bannerRotationSeconds: Int,
  onBannerMaxLinesChange: (Int) -> Unit,
  onBannerRotationSecondsChange: (Int) -> Unit,
) {
  val strings = LocalAppStrings.current
  val safeLines = bannerMaxLines.coerceIn(1, 3)
  val safeSeconds = bannerRotationSeconds.coerceIn(3, 15)

  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(
      text = strings.bannerLinesLabel,
      style = MaterialTheme.typography.labelLarge,
    )
    Row(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      listOf(1, 2, 3).forEach { count ->
        FilterChip(
          selected = safeLines == count,
          onClick = { onBannerMaxLinesChange(count) },
          label = { Text(count.toString()) },
          modifier = Modifier.testTag("banner_lines_chip_$count"),
        )
      }
    }

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = strings.bannerIntervalLabel,
          style = MaterialTheme.typography.labelLarge,
        )
        Text(
          text = "$safeSeconds ${strings.secondsShort}",
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.primary,
        )
      }
      Slider(
        value = safeSeconds.toFloat(),
        onValueChange = { onBannerRotationSecondsChange(it.toInt().coerceIn(3, 15)) },
        valueRange = 3f..15f,
        steps = 11,
        modifier = Modifier
          .fillMaxWidth()
          .testTag("banner_interval_slider"),
      )
    }
  }
}
