package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SavedCityDao {
  @Query("SELECT * FROM saved_cities ORDER BY isCurrentLocation DESC, sortOrder ASC, id ASC")
  fun observeAllCities(): Flow<List<SavedCityEntity>>

  @Query("SELECT * FROM saved_cities ORDER BY isCurrentLocation DESC, sortOrder ASC, id ASC")
  suspend fun getAllCitiesOnce(): List<SavedCityEntity>

  @Query("SELECT * FROM saved_cities WHERE isSelected = 1 LIMIT 1")
  suspend fun getSelectedCity(): SavedCityEntity?

  @Query("SELECT * FROM saved_cities WHERE isCurrentLocation = 1 LIMIT 1")
  suspend fun getCurrentLocationCity(): SavedCityEntity?

  @Query("SELECT * FROM saved_cities WHERE id = :id LIMIT 1")
  suspend fun getCityById(id: Long): SavedCityEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertCity(city: SavedCityEntity): Long

  @Update
  suspend fun updateCity(city: SavedCityEntity)

  @Query("DELETE FROM saved_cities WHERE id = :id")
  suspend fun deleteCityById(id: Long)

  @Query("UPDATE saved_cities SET isSelected = 0")
  suspend fun clearAllSelections()

  @Query("UPDATE saved_cities SET isSelected = 1 WHERE id = :id")
  suspend fun markSelected(id: Long)

  @Transaction
  suspend fun selectOnlyCity(id: Long) {
    clearAllSelections()
    markSelected(id)
  }

  @Query("UPDATE saved_cities SET cachedWeatherJson = :json, lastUpdatedMillis = :updatedAt WHERE id = :id")
  suspend fun updateWeatherCache(id: Long, json: String, updatedAt: Long)

  @Query("SELECT COUNT(*) FROM saved_cities")
  suspend fun countCities(): Int

  @Query("UPDATE saved_cities SET sortOrder = :sortOrder WHERE id = :id")
  suspend fun updateSortOrder(id: Long, sortOrder: Int)

  @Transaction
  suspend fun updateCityOrders(orderedIds: List<Long>) {
    orderedIds.forEachIndexed { index, cityId ->
      updateSortOrder(cityId, index)
    }
  }
}
