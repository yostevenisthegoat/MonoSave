package com.example.data

import com.example.data.local.SavedLinkDao
import com.example.data.model.AutoCategorizer
import com.example.data.model.DomainRecognizer
import com.example.data.model.LinkCollectionEntity
import com.example.data.model.LinkHealthStatus
import com.example.data.model.LinkLifecycleStatus
import com.example.data.model.ReadingStatus
import com.example.data.model.SavedLinkEntity
import com.example.data.model.UrlNormalizer
import com.example.data.network.LinkHealthCheckResult
import com.example.data.network.LinkMetadataFetcher
import com.example.data.network.VideoFrameThumbnailHelper
import kotlinx.coroutines.flow.Flow

sealed interface SaveLinkOutcome {
  data class Saved(val link: SavedLinkEntity, val metadataFetched: Boolean) : SaveLinkOutcome
  data class DuplicateFound(val existing: SavedLinkEntity, val normalizedInputUrl: String) : SaveLinkOutcome
}

class LinkRepository(
  private val dao: SavedLinkDao,
  private val metadataFetcher: LinkMetadataFetcher,
) {
  val allLinks: Flow<List<SavedLinkEntity>> = dao.observeAll()
  val favoriteLinks: Flow<List<SavedLinkEntity>> = dao.observeFavorites()
  val allCollections: Flow<List<LinkCollectionEntity>> = dao.observeCollections()

  suspend fun findDuplicate(rawUrl: String): SavedLinkEntity? {
    val norm = UrlNormalizer.normalizeForDuplicateCheck(rawUrl)
    if (norm.isBlank()) return null
    return dao.findByNormalizedUrl(norm)
  }

  suspend fun saveLinkWithPreview(
    rawUrl: String,
    customTitle: String = "",
    notes: String = "",
    collectionId: Long? = null,
    tags: List<String> = emptyList(),
    allowDuplicate: Boolean = false,
  ): SaveLinkOutcome {
    val ensuredUrl = UrlNormalizer.ensureScheme(rawUrl)
    require(ensuredUrl.isNotBlank()) { "Please enter a valid link." }

    val normalizedInput = UrlNormalizer.normalizeForDuplicateCheck(ensuredUrl)
    if (!allowDuplicate) {
      val existing = dao.findByNormalizedUrl(normalizedInput)
      if (existing != null) {
        return SaveLinkOutcome.DuplicateFound(existing, ensuredUrl)
      }
    }

    val preview = metadataFetcher.fetchPreview(ensuredUrl)
    val finalNorm = UrlNormalizer.normalizeForDuplicateCheck(preview.resolvedUrl)
    if (!allowDuplicate && finalNorm != normalizedInput) {
      val resolvedDup = dao.findByNormalizedUrl(finalNorm)
      if (resolvedDup != null) {
        return SaveLinkOutcome.DuplicateFound(resolvedDup, preview.resolvedUrl)
      }
    }

    val now = System.currentTimeMillis()
    val nextOrder = dao.getMaxManualOrder() + 1
    val finalTitle = customTitle.trim().ifBlank { preview.title }
    val cleanTags = tags.map { it.trim() }.filter { it.isNotBlank() }.distinct().joinToString(", ")

    val entity =
      SavedLinkEntity(
        url = preview.resolvedUrl,
        normalizedUrl = finalNorm,
        title = finalTitle,
        description = preview.description,
        notes = notes.trim(),
        thumbnailUrl = preview.thumbnailUrl,
        faviconUrl = preview.faviconUrl,
        domain = preview.domain,
        platformName = preview.platformName,
        category = preview.suggestedCategory,
        collectionId = collectionId,
        tagsCsv = cleanTags,
        readingStatus = ReadingStatus.UNREAD.name,
        lifecycleStatus = LinkLifecycleStatus.ACTIVE.name,
        isFavorite = false,
        healthStatus =
          if (preview.metadataAvailable) LinkHealthStatus.HEALTHY.name else LinkHealthStatus.UNKNOWN.name,
        lastHttpCode = if (preview.metadataAvailable) 200 else null,
        lastCheckedAt = if (preview.metadataAvailable) now else null,
        openCount = 0,
        lastOpenedAt = null,
        manualOrder = nextOrder,
        createdAt = now,
        updatedAt = now,
      )
    val id = dao.insertLink(entity)
    return SaveLinkOutcome.Saved(entity.copy(id = id), preview.metadataAvailable)
  }

  suspend fun refreshMetadata(link: SavedLinkEntity): SavedLinkEntity {
    val preview = metadataFetcher.fetchPreview(link.url)
    val now = System.currentTimeMillis()
    val newThumb = preview.thumbnailUrl ?: link.thumbnailUrl
    if (preview.thumbnailUrl != null && preview.thumbnailUrl != link.thumbnailUrl) {
      VideoFrameThumbnailHelper.deleteManagedThumbIfLocal(link.thumbnailUrl)
    }
    val updated =
      link.copy(
        title = if (preview.metadataAvailable && preview.title.isNotBlank()) preview.title else link.title,
        description =
          if (preview.metadataAvailable && preview.description.isNotBlank()) preview.description else link.description,
        thumbnailUrl = newThumb,
        faviconUrl = preview.faviconUrl ?: link.faviconUrl,
        domain = preview.domain,
        platformName = preview.platformName,
        category =
          if (link.category == "General") AutoCategorizer.categorize(link.url, preview.title, preview.description)
          else link.category,
        healthStatus = if (preview.metadataAvailable) LinkHealthStatus.HEALTHY.name else link.healthStatus,
        lastCheckedAt = if (preview.metadataAvailable) now else link.lastCheckedAt,
        updatedAt = now,
      )
    dao.updateLink(updated)
    return updated
  }

  suspend fun updateLinkDetails(
    existing: SavedLinkEntity,
    title: String,
    description: String,
    notes: String,
    category: String,
    collectionId: Long?,
    tags: List<String>,
    readingStatus: ReadingStatus,
  ): SavedLinkEntity {
    val cleanTitle = title.trim().ifBlank { DomainRecognizer.recognize(existing.url).name }
    val updated =
      existing.copy(
        title = cleanTitle,
        description = description.trim(),
        notes = notes.trim(),
        category = category.trim().ifBlank { existing.category },
        collectionId = collectionId,
        tagsCsv = tags.map { it.trim() }.filter { it.isNotBlank() }.distinct().joinToString(", "),
        readingStatus = readingStatus.name,
        updatedAt = System.currentTimeMillis(),
      )
    dao.updateLink(updated)
    return updated
  }

  suspend fun toggleFavorite(id: Long) = dao.toggleFavorite(id)

  suspend fun cycleReadingStatus(link: SavedLinkEntity) {
    val next = link.resolvedReadingStatus().next()
    dao.setReadingStatus(link.id, next.name)
  }

  suspend fun setReadingStatus(id: Long, status: ReadingStatus) = dao.setReadingStatus(id, status.name)

  suspend fun setLifecycleStatus(id: Long, status: LinkLifecycleStatus) =
    dao.setLifecycleStatus(id, status.name)

  suspend fun deletePermanently(id: Long) {
    val existing = dao.getById(id)
    VideoFrameThumbnailHelper.deleteManagedThumbIfLocal(existing?.thumbnailUrl)
    dao.deleteById(id)
  }

  suspend fun emptyTrash() {
    dao.getTrashed().forEach { VideoFrameThumbnailHelper.deleteManagedThumbIfLocal(it.thumbnailUrl) }
    dao.emptyTrash()
  }

  suspend fun markOpened(id: Long) = dao.markOpened(id)

  suspend fun checkLinkHealth(link: SavedLinkEntity): LinkHealthCheckResult {
    val res = metadataFetcher.checkLinkHealth(link.url)
    dao.updateHealth(link.id, res.status.name, res.httpCode)
    return res
  }

  suspend fun getActiveLinksSnapshot(): List<SavedLinkEntity> = dao.getAllActive()

  suspend fun swapManualOrder(first: SavedLinkEntity, second: SavedLinkEntity) {
    val firstOrder = first.manualOrder
    val secondOrder = second.manualOrder
    if (firstOrder == secondOrder) {
      dao.updateManualOrder(first.id, secondOrder + 1)
      dao.updateManualOrder(second.id, firstOrder)
    } else {
      dao.updateManualOrder(first.id, secondOrder)
      dao.updateManualOrder(second.id, firstOrder)
    }
  }

  // Bulk operations
  suspend fun bulkFavorite(ids: List<Long>, favorite: Boolean) = dao.setFavoriteForIds(ids, favorite)

  suspend fun bulkLifecycle(ids: List<Long>, status: LinkLifecycleStatus) =
    dao.setLifecycleStatusForIds(ids, status.name)

  suspend fun bulkReadingStatus(ids: List<Long>, status: ReadingStatus) =
    dao.setReadingStatusForIds(ids, status.name)

  suspend fun bulkAssignCollection(ids: List<Long>, collectionId: Long?) =
    dao.setCollectionForIds(ids, collectionId)

  suspend fun bulkAddTag(ids: List<Long>, tag: String) {
    val cleanTag = tag.trim()
    if (cleanTag.isBlank()) return
    val now = System.currentTimeMillis()
    ids.forEach { id ->
      val current = dao.getById(id) ?: return@forEach
      val merged = (current.tagList() + cleanTag).distinctBy { it.lowercase() }.joinToString(", ")
      dao.updateLink(current.copy(tagsCsv = merged, updatedAt = now))
    }
  }

  suspend fun bulkDeletePermanently(ids: List<Long>) {
    ids.forEach { id -> VideoFrameThumbnailHelper.deleteManagedThumbIfLocal(dao.getById(id)?.thumbnailUrl) }
    dao.deleteByIds(ids)
  }

  // Collections & Nested Collections
  suspend fun createCollection(name: String, parentId: Long?): Long {
    val clean = name.trim()
    require(clean.isNotBlank()) { "Collection name cannot be empty." }
    return dao.insertCollection(LinkCollectionEntity(name = clean, parentId = parentId))
  }

  suspend fun renameCollection(id: Long, newName: String) {
    val clean = newName.trim()
    if (clean.isNotBlank()) dao.renameCollection(id, clean)
  }

  suspend fun deleteCollection(collection: LinkCollectionEntity) {
    dao.clearCollectionFromLinks(collection.id)
    dao.reparentChildCollections(collection.id, collection.parentId)
    dao.deleteCollectionById(collection.id)
  }
}
