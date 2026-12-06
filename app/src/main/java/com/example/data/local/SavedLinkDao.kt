package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.LinkCollectionEntity
import com.example.data.model.SavedLinkEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SavedLinkDao {
  @Query("SELECT * FROM saved_links ORDER BY createdAt DESC")
  fun observeAll(): Flow<List<SavedLinkEntity>>

  @Query("SELECT * FROM saved_links WHERE isFavorite = 1 AND lifecycleStatus != 'TRASHED' ORDER BY updatedAt DESC")
  fun observeFavorites(): Flow<List<SavedLinkEntity>>

  @Query("SELECT * FROM link_collections ORDER BY parentId IS NOT NULL, name COLLATE NOCASE ASC")
  fun observeCollections(): Flow<List<LinkCollectionEntity>>

  @Query("SELECT * FROM saved_links WHERE normalizedUrl = :normalizedUrl AND lifecycleStatus != 'TRASHED' LIMIT 1")
  suspend fun findByNormalizedUrl(normalizedUrl: String): SavedLinkEntity?

  @Query("SELECT * FROM saved_links WHERE id = :id LIMIT 1")
  suspend fun getById(id: Long): SavedLinkEntity?

  @Query("SELECT * FROM saved_links WHERE lifecycleStatus = 'ACTIVE'")
  suspend fun getAllActive(): List<SavedLinkEntity>

  @Query("SELECT * FROM saved_links WHERE lifecycleStatus = 'TRASHED'")
  suspend fun getTrashed(): List<SavedLinkEntity>

  @Query("SELECT COALESCE(MAX(manualOrder), 0) FROM saved_links")
  suspend fun getMaxManualOrder(): Int

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertLink(link: SavedLinkEntity): Long

  @Update
  suspend fun updateLink(link: SavedLinkEntity)

  @Query("UPDATE saved_links SET isFavorite = NOT isFavorite, updatedAt = :now WHERE id = :id")
  suspend fun toggleFavorite(id: Long, now: Long = System.currentTimeMillis())

  @Query("UPDATE saved_links SET isFavorite = :favorite, updatedAt = :now WHERE id IN (:ids)")
  suspend fun setFavoriteForIds(ids: List<Long>, favorite: Boolean, now: Long = System.currentTimeMillis())

  @Query("UPDATE saved_links SET lifecycleStatus = :status, updatedAt = :now WHERE id = :id")
  suspend fun setLifecycleStatus(id: Long, status: String, now: Long = System.currentTimeMillis())

  @Query("UPDATE saved_links SET lifecycleStatus = :status, updatedAt = :now WHERE id IN (:ids)")
  suspend fun setLifecycleStatusForIds(ids: List<Long>, status: String, now: Long = System.currentTimeMillis())

  @Query("UPDATE saved_links SET readingStatus = :status, updatedAt = :now WHERE id = :id")
  suspend fun setReadingStatus(id: Long, status: String, now: Long = System.currentTimeMillis())

  @Query("UPDATE saved_links SET readingStatus = :status, updatedAt = :now WHERE id IN (:ids)")
  suspend fun setReadingStatusForIds(ids: List<Long>, status: String, now: Long = System.currentTimeMillis())

  @Query("UPDATE saved_links SET collectionId = :collectionId, updatedAt = :now WHERE id IN (:ids)")
  suspend fun setCollectionForIds(ids: List<Long>, collectionId: Long?, now: Long = System.currentTimeMillis())

  @Query("UPDATE saved_links SET openCount = openCount + 1, lastOpenedAt = :now WHERE id = :id")
  suspend fun markOpened(id: Long, now: Long = System.currentTimeMillis())

  @Query("UPDATE saved_links SET healthStatus = :health, lastHttpCode = :httpCode, lastCheckedAt = :checkedAt WHERE id = :id")
  suspend fun updateHealth(id: Long, health: String, httpCode: Int?, checkedAt: Long = System.currentTimeMillis())

  @Query("UPDATE saved_links SET manualOrder = :order WHERE id = :id")
  suspend fun updateManualOrder(id: Long, order: Int)

  @Query("DELETE FROM saved_links WHERE id = :id")
  suspend fun deleteById(id: Long)

  @Query("DELETE FROM saved_links WHERE id IN (:ids)")
  suspend fun deleteByIds(ids: List<Long>)

  @Query("DELETE FROM saved_links WHERE lifecycleStatus = 'TRASHED'")
  suspend fun emptyTrash()

  // Collections
  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertCollection(collection: LinkCollectionEntity): Long

  @Query("UPDATE link_collections SET name = :name WHERE id = :id")
  suspend fun renameCollection(id: Long, name: String)

  @Query("UPDATE saved_links SET collectionId = NULL WHERE collectionId = :collectionId")
  suspend fun clearCollectionFromLinks(collectionId: Long)

  @Query("UPDATE link_collections SET parentId = :newParentId WHERE parentId = :deletedCollectionId")
  suspend fun reparentChildCollections(deletedCollectionId: Long, newParentId: Long?)

  @Query("DELETE FROM link_collections WHERE id = :id")
  suspend fun deleteCollectionById(id: Long)
}
