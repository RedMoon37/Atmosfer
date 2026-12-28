package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "saved_cities")
data class SavedCityEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val name: String,
  val adminArea: String = "",
  val country: String = "",
  val latitude: Double,
  val longitude: Double,
  val isCurrentLocation: Boolean = false,
  val isSelected: Boolean = false,
  val sortOrder: Int = 0,
  val cachedWeatherJson: String? = null,
  val lastUpdatedMillis: Long = 0L,
)
