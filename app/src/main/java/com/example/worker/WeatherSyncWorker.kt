package com.example.worker

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.local.WidgetSettingsStore
import com.example.data.repository.WeatherRepository
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.first

class WeatherSyncWorker(
  appContext: Context,
  workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {

  override suspend fun doWork(): Result {
    val repository = WeatherRepository(applicationContext)
    val settingsStore = WidgetSettingsStore(applicationContext)
    val settings = settingsStore.getSettingsOnce()

    if (settings.autoLocationEnabled) {
      repository.updateFromCurrentLocation(selectIfUpdated = false, refreshWeather = false)
    }
    repository.refreshAllCities()
    if (settings.weatherNotificationsEnabled) {
      val list = repository.savedSnapshotsFlow.first()
      val selected = list.firstOrNull { it.isSelected } ?: list.firstOrNull()
      if (selected != null) {
        com.example.notifications.WeatherNotificationHelper.maybeNotify(
          context = applicationContext,
          snapshot = selected,
          settings = settings,
          settingsStore = settingsStore,
        )
      }
    }
    return Result.success()
  }

  companion object {
    private const val PERIODIC_WORK_NAME = "atmosfer_weather_periodic_sync"

    fun schedulePeriodic(
      context: Context,
      intervalMinutes: Int = 30,
      replaceExisting: Boolean = false,
    ) {
      val safeMinutes = intervalMinutes.coerceIn(15, 360).toLong()
      val constraints =
        Constraints.Builder()
          .setRequiredNetworkType(NetworkType.CONNECTED)
          .build()

      val request =
        PeriodicWorkRequestBuilder<WeatherSyncWorker>(safeMinutes, TimeUnit.MINUTES)
          .setConstraints(constraints)
          .build()

      val policy =
        if (replaceExisting) ExistingPeriodicWorkPolicy.UPDATE
        else ExistingPeriodicWorkPolicy.KEEP

      WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
        PERIODIC_WORK_NAME,
        policy,
        request,
      )
    }
  }
}
