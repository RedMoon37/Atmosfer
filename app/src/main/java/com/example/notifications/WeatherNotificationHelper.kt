package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.WidgetSettings
import com.example.data.local.WidgetSettingsStore
import com.example.data.model.CityWeatherSnapshot
import com.example.data.model.TempUnit
import com.example.data.model.WeatherCondition
import java.util.Calendar
import java.util.TimeZone

data class EvaluatedWeatherAlert(
  val dedupeKey: String,
  val title: String,
  val body: String,
)

object WeatherNotificationHelper {
  const val CHANNEL_ID = "atmosfer_weather_alerts"
  private const val NOTIFICATION_ID = 4102

  fun hasNotificationPermission(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
    } else {
      true
    }
  }

  /**
   * Returns true if [hourOfDay] (0..23) falls inside the user's quiet hours window.
   * Supports overnight wrap-around (e.g. start=23, end=8 covers 23,0..7).
   */
  fun isWithinQuietHours(hourOfDay: Int, startHour: Int, endHour: Int): Boolean {
    val h = ((hourOfDay % 24) + 24) % 24
    val s = ((startHour % 24) + 24) % 24
    val e = ((endHour % 24) + 24) % 24
    if (s == e) return false
    return if (s < e) {
      h in s until e
    } else {
      h >= s || h < e
    }
  }

  fun evaluateAlert(
    snapshot: CityWeatherSnapshot,
    tempUnit: TempUnit = TempUnit.CELSIUS,
    nowMillis: Long = System.currentTimeMillis(),
  ): EvaluatedWeatherAlert? {
    val city = snapshot.name.ifBlank { "Konumunuz" }
    val today = snapshot.dailyForecasts.firstOrNull()
    val dateStamp = today?.dateIso ?: (nowMillis / 86_400_000L).toString()

    // 1. Severe active conditions
    val activeAlert = snapshot.weatherAlertTr(tempUnit)
    if (activeAlert != null &&
      (snapshot.condition == WeatherCondition.THUNDERSTORM ||
        snapshot.condition == WeatherCondition.HEAVY_RAIN ||
        snapshot.windSpeedKmh >= 40.0 ||
        snapshot.currentTempC <= 0.0 ||
        (today != null && today.tempMinC <= 0.0))
    ) {
      val key = "${snapshot.cityId}_${dateStamp}_${activeAlert}"
      return EvaluatedWeatherAlert(
        dedupeKey = key,
        title = "$city • $activeAlert",
        body = "Anlık: ${tempUnit.formatShort(snapshot.currentTempC)}, ${snapshot.condition.labelTr}.",
      )
    }

    // 2. Upcoming precipitation within next 2 hours
    val upcomingWet = snapshot.hourlyForecasts.drop(1).take(2).firstOrNull {
      it.precipProbPercent >= 65 ||
        it.condition == WeatherCondition.RAIN ||
        it.condition == WeatherCondition.HEAVY_RAIN ||
        it.condition == WeatherCondition.THUNDERSTORM ||
        it.condition == WeatherCondition.SNOW
    }
    if (upcomingWet != null) {
      val key = "${snapshot.cityId}_${upcomingWet.timeIso}_rain"
      return EvaluatedWeatherAlert(
        dedupeKey = key,
        title = "$city • Yaklaşan ${upcomingWet.condition.labelTr}",
        body = "${upcomingWet.hourLabel} civarında %${upcomingWet.precipProbPercent} yağış ihtimali bekleniyor.",
      )
    }

    return null
  }

  fun ensureChannel(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val mgr = context.getSystemService(NotificationManager::class.java) ?: return
      val existing = mgr.getNotificationChannel(CHANNEL_ID)
      if (existing == null) {
        val channel = NotificationChannel(
          CHANNEL_ID,
          "Hava Uyarıları",
          NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
          description = "Yağmur, fırtına, don ve kuvvetli rüzgar için isteğe bağlı uyarılar"
        }
        mgr.createNotificationChannel(channel)
      }
    }
  }

  suspend fun maybeNotify(
    context: Context,
    snapshot: CityWeatherSnapshot,
    settings: WidgetSettings,
    settingsStore: WidgetSettingsStore,
    nowMillis: Long = System.currentTimeMillis(),
  ) {
    if (!settings.weatherNotificationsEnabled) return
    if (!hasNotificationPermission(context)) return

    val cal = Calendar.getInstance(TimeZone.getTimeZone("GMT")).apply {
      timeInMillis = nowMillis + snapshot.utcOffsetSeconds * 1000L
    }
    val localHour = cal.get(Calendar.HOUR_OF_DAY)
    if (isWithinQuietHours(localHour, settings.quietHoursStart, settings.quietHoursEnd)) return

    val alert = evaluateAlert(snapshot, settings.tempUnit, nowMillis) ?: return
    if (alert.dedupeKey == settings.lastNotifiedAlertKey) return

    ensureChannel(context)
    val openIntent = Intent(context, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    val pending = PendingIntent.getActivity(
      context,
      0,
      openIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    val notification = NotificationCompat.Builder(context, CHANNEL_ID)
      .setSmallIcon(R.mipmap.ic_launcher)
      .setContentTitle(alert.title)
      .setContentText(alert.body)
      .setPriority(NotificationCompat.PRIORITY_DEFAULT)
      .setAutoCancel(true)
      .setContentIntent(pending)
      .build()

    try {
      NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
      settingsStore.setLastNotifiedAlertKey(alert.dedupeKey)
    } catch (_: SecurityException) {
      // Permission may have been revoked between check and post
    }
  }
}
