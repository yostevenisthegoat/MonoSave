package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.model.SavedMediaEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SavedMediaDao {
  @Query("SELECT * FROM saved_media ORDER BY createdAt DESC")
  fun observeAll(): Flow<List<SavedMediaEntity>>

  @Query("SELECT * FROM saved_media WHERE isFavorite = 1 ORDER BY createdAt DESC")
  fun observeFavorites(): Flow<List<SavedMediaEntity>>

  @Query("SELECT * FROM saved_media ORDER BY createdAt DESC LIMIT :limit")
  fun observeRecent(limit: Int = 10): Flow<List<SavedMediaEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insert(item: SavedMediaEntity): Long

  @Query("UPDATE saved_media SET isFavorite = NOT isFavorite WHERE id = :id")
  suspend fun toggleFavorite(id: Long)

  @Query("UPDATE saved_media SET isFavorite = :favorite WHERE id IN (:ids)")
  suspend fun setFavoriteForIds(ids: List<Long>, favorite: Boolean)

  @Query("DELETE FROM saved_media WHERE id = :id")
  suspend fun deleteById(id: Long)

  @Query("DELETE FROM saved_media WHERE id IN (:ids)")
  suspend fun deleteByIds(ids: List<Long>)

  @Query("SELECT * FROM saved_media WHERE id = :id LIMIT 1")
  suspend fun getById(id: Long): SavedMediaEntity?

  @Query("SELECT * FROM saved_media WHERE id IN (:ids)")
  suspend fun getByIds(ids: List<Long>): List<SavedMediaEntity>
}
