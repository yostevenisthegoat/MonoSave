package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.LinkRepository
import com.example.data.SaveLinkOutcome
import com.example.data.local.MonoDatabase
import com.example.data.model.LinkCollectionEntity
import com.example.data.model.LinkDateFilter
import com.example.data.model.LinkHealthStatus
import com.example.data.model.LinkLifecycleStatus
import com.example.data.model.LinkSmartView
import com.example.data.model.LinkSortOption
import com.example.data.model.ReadingStatus
import com.example.data.model.SavedLinkEntity
import com.example.data.network.LinkMetadataFetcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LinkFilterState(
  val query: String = "",
  val smartView: LinkSmartView = LinkSmartView.ALL,
  val sortOption: LinkSortOption = LinkSortOption.DATE_DESC,
  val dateFilter: LinkDateFilter = LinkDateFilter.ALL,
  val domainFilter: String? = null,
  val categoryFilter: String? = null,
  val tagFilter: String? = null,
  val collectionId: Long? = null,
)

data class DuplicateLinkPrompt(
  val pendingUrl: String,
  val existing: SavedLinkEntity,
  val pendingTitle: String,
  val pendingNotes: String,
  val pendingCollectionId: Long?,
  val pendingTags: List<String>,
)

data class HealthScanState(
  val isScanning: Boolean = false,
  val checkedCount: Int = 0,
  val totalCount: Int = 0,
  val brokenCount: Int = 0,
)

class LinkSaverViewModel(application: Application) : AndroidViewModel(application) {
  private val repository =
    LinkRepository(
      dao = MonoDatabase.getInstance(application).savedLinkDao(),
      metadataFetcher = LinkMetadataFetcher(context = application),
    )

  val allLinks: StateFlow<List<SavedLinkEntity>> =
    repository.allLinks.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

  val favoriteLinks: StateFlow<List<SavedLinkEntity>> =
    repository.favoriteLinks.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

  val collections: StateFlow<List<LinkCollectionEntity>> =
    repository.allCollections.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

  private val _quickLinkInput = MutableStateFlow("")
  val quickLinkInput: StateFlow<String> = _quickLinkInput.asStateFlow()

  private val _isSaving = MutableStateFlow(false)
  val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

  private val _saveError = MutableStateFlow<String?>(null)
  val saveError: StateFlow<String?> = _saveError.asStateFlow()

  private val _filterState = MutableStateFlow(LinkFilterState())
  val filterState: StateFlow<LinkFilterState> = _filterState.asStateFlow()

  private val _selectedLinkIds = MutableStateFlow<Set<Long>>(emptySet())
  val selectedLinkIds: StateFlow<Set<Long>> = _selectedLinkIds.asStateFlow()

  private val _editingLink = MutableStateFlow<SavedLinkEntity?>(null)
  val editingLink: StateFlow<SavedLinkEntity?> = _editingLink.asStateFlow()

  private val _duplicatePrompt = MutableStateFlow<DuplicateLinkPrompt?>(null)
  val duplicatePrompt: StateFlow<DuplicateLinkPrompt?> = _duplicatePrompt.asStateFlow()

  private val _showCollectionsManager = MutableStateFlow(false)
  val showCollectionsManager: StateFlow<Boolean> = _showCollectionsManager.asStateFlow()

  private val _healthScanState = MutableStateFlow(HealthScanState())
  val healthScanState: StateFlow<HealthScanState> = _healthScanState.asStateFlow()

  private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
  val messages: SharedFlow<String> = _messages.asSharedFlow()

  val availableDomains: StateFlow<List<String>> =
    allLinks
      .combine(MutableStateFlow(Unit)) { links, _ ->
        links
          .filter { it.resolvedLifecycleStatus() != LinkLifecycleStatus.TRASHED }
          .map { it.platformName }
          .distinct()
          .sorted()
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

  val availableCategories: StateFlow<List<String>> =
    allLinks
      .combine(MutableStateFlow(Unit)) { links, _ ->
        links
          .filter { it.resolvedLifecycleStatus() != LinkLifecycleStatus.TRASHED }
          .map { it.category }
          .distinct()
          .sorted()
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

  val availableTags: StateFlow<List<String>> =
    allLinks
      .combine(MutableStateFlow(Unit)) { links, _ ->
        links
          .filter { it.resolvedLifecycleStatus() != LinkLifecycleStatus.TRASHED }
          .flatMap { it.tagList() }
          .distinctBy { it.lowercase() }
          .sorted()
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

  val filteredLinks: StateFlow<List<SavedLinkEntity>> =
    combine(allLinks, collections, _filterState) { links, allCols, filter ->
      val now = System.currentTimeMillis()
      val targetCollectionIds = filter.collectionId?.let { collectDescendantIds(it, allCols) }

      val filtered =
        links.filter { link ->
          val lifecycle = link.resolvedLifecycleStatus()
          val matchesView =
            when (filter.smartView) {
              LinkSmartView.ALL -> lifecycle == LinkLifecycleStatus.ACTIVE
              LinkSmartView.FAVORITES -> link.isFavorite && lifecycle != LinkLifecycleStatus.TRASHED
              LinkSmartView.RECENTLY_SAVED ->
                lifecycle == LinkLifecycleStatus.ACTIVE && (now - link.createdAt) <= 7L * 24 * 60 * 60 * 1000
              LinkSmartView.RECENTLY_OPENED ->
                lifecycle != LinkLifecycleStatus.TRASHED && link.lastOpenedAt != null
              LinkSmartView.UNREAD ->
                lifecycle == LinkLifecycleStatus.ACTIVE && link.resolvedReadingStatus() == ReadingStatus.UNREAD
              LinkSmartView.READING ->
                lifecycle == LinkLifecycleStatus.ACTIVE && link.resolvedReadingStatus() == ReadingStatus.READING
              LinkSmartView.COMPLETED ->
                lifecycle == LinkLifecycleStatus.ACTIVE && link.resolvedReadingStatus() == ReadingStatus.COMPLETED
              LinkSmartView.BROKEN ->
                lifecycle != LinkLifecycleStatus.TRASHED && link.resolvedHealthStatus() == LinkHealthStatus.BROKEN
              LinkSmartView.ARCHIVE -> lifecycle == LinkLifecycleStatus.ARCHIVED
              LinkSmartView.TRASH -> lifecycle == LinkLifecycleStatus.TRASHED
            }
          if (!matchesView) return@filter false

          if (targetCollectionIds != null && link.collectionId !in targetCollectionIds) {
            return@filter false
          }

          if (filter.domainFilter != null && link.platformName != filter.domainFilter) {
            return@filter false
          }

          if (filter.categoryFilter != null && link.category != filter.categoryFilter) {
            return@filter false
          }

          if (filter.tagFilter != null && link.tagList().none { it.equals(filter.tagFilter, ignoreCase = true) }) {
            return@filter false
          }

          val days = filter.dateFilter.daysBack
          if (days != null && (now - link.createdAt) > days.toLong() * 24 * 60 * 60 * 1000) {
            return@filter false
          }

          val q = filter.query.trim().lowercase()
          if (q.isNotEmpty()) {
            val hit =
              link.title.lowercase().contains(q) ||
                link.url.lowercase().contains(q) ||
                link.description.lowercase().contains(q) ||
                link.notes.lowercase().contains(q) ||
                link.domain.lowercase().contains(q) ||
                link.platformName.lowercase().contains(q) ||
                link.category.lowercase().contains(q) ||
                link.tagsCsv.lowercase().contains(q)
            if (!hit) return@filter false
          }
          true
        }

      val effectiveSort =
        if (filter.smartView == LinkSmartView.RECENTLY_OPENED && filter.sortOption == LinkSortOption.DATE_DESC) {
          LinkSortOption.RECENTLY_OPENED
        } else {
          filter.sortOption
        }

      when (effectiveSort) {
        LinkSortOption.DATE_DESC -> filtered.sortedByDescending { it.createdAt }
        LinkSortOption.DATE_ASC -> filtered.sortedBy { it.createdAt }
        LinkSortOption.RECENTLY_OPENED -> filtered.sortedByDescending { it.lastOpenedAt ?: 0L }
        LinkSortOption.TITLE_ASC -> filtered.sortedBy { it.title.lowercase() }
        LinkSortOption.DOMAIN_ASC -> filtered.sortedBy { it.domain.lowercase() }
        LinkSortOption.MANUAL -> filtered.sortedBy { it.manualOrder }
      }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

  fun updateQuickLinkInput(value: String) {
    _quickLinkInput.value = value
    _saveError.value = null
  }

  fun dismissSaveError() {
    _saveError.value = null
  }

  fun saveLink(
    rawUrl: String = _quickLinkInput.value,
    customTitle: String = "",
    notes: String = "",
    collectionId: Long? = _filterState.value.collectionId,
    tags: List<String> = emptyList(),
    allowDuplicate: Boolean = false,
  ) {
    val trimmed = rawUrl.trim()
    if (trimmed.isBlank()) {
      _saveError.value = "Paste or type a URL to save."
      return
    }
    viewModelScope.launch {
      _isSaving.value = true
      _saveError.value = null
      runCatching {
        repository.saveLinkWithPreview(
          rawUrl = trimmed,
          customTitle = customTitle,
          notes = notes,
          collectionId = collectionId,
          tags = tags,
          allowDuplicate = allowDuplicate,
        )
      }.onSuccess { outcome ->
        _isSaving.value = false
        when (outcome) {
          is SaveLinkOutcome.Saved -> {
            if (rawUrl == _quickLinkInput.value) _quickLinkInput.value = ""
            _duplicatePrompt.value = null
            emitMessage(
              if (outcome.metadataFetched) "Link saved: ${outcome.link.title}"
              else "Link saved (preview unavailable)"
            )
          }
          is SaveLinkOutcome.DuplicateFound -> {
            _duplicatePrompt.value =
              DuplicateLinkPrompt(
                pendingUrl = outcome.normalizedInputUrl,
                existing = outcome.existing,
                pendingTitle = customTitle,
                pendingNotes = notes,
                pendingCollectionId = collectionId,
                pendingTags = tags,
              )
          }
        }
      }.onFailure { err ->
        _isSaving.value = false
        _saveError.value = err.message ?: "Could not save link."
      }
    }
  }

  fun dismissDuplicatePrompt() {
    _duplicatePrompt.value = null
  }

  fun saveDuplicateCopyAnyway() {
    val prompt = _duplicatePrompt.value ?: return
    _duplicatePrompt.value = null
    saveLink(
      rawUrl = prompt.pendingUrl,
      customTitle = prompt.pendingTitle,
      notes = prompt.pendingNotes,
      collectionId = prompt.pendingCollectionId,
      tags = prompt.pendingTags,
      allowDuplicate = true,
    )
  }

  fun openDuplicateExistingForEdit() {
    val prompt = _duplicatePrompt.value ?: return
    _duplicatePrompt.value = null
    _quickLinkInput.value = ""
    _editingLink.value = prompt.existing
  }

  fun openEditor(link: SavedLinkEntity?) {
    _editingLink.value = link
  }

  fun saveEditedLink(
    existing: SavedLinkEntity,
    title: String,
    description: String,
    notes: String,
    category: String,
    collectionId: Long?,
    tags: List<String>,
    readingStatus: ReadingStatus,
  ) {
    viewModelScope.launch {
      val updated =
        repository.updateLinkDetails(
          existing = existing,
          title = title,
          description = description,
          notes = notes,
          category = category,
          collectionId = collectionId,
          tags = tags,
          readingStatus = readingStatus,
        )
      _editingLink.value = null
      emitMessage("Updated ${updated.title}")
    }
  }

  fun refreshLinkPreview(link: SavedLinkEntity) {
    viewModelScope.launch {
      val updated = repository.refreshMetadata(link)
      if (_editingLink.value?.id == link.id) {
        _editingLink.value = updated
      }
      emitMessage("Preview refreshed")
    }
  }

  fun toggleFavorite(id: Long) {
    viewModelScope.launch {
      repository.toggleFavorite(id)
      _editingLink.value?.let { current ->
        if (current.id == id) _editingLink.value = current.copy(isFavorite = !current.isFavorite)
      }
    }
  }

  fun cycleReadingStatus(link: SavedLinkEntity) {
    viewModelScope.launch {
      repository.cycleReadingStatus(link)
    }
  }

  fun markOpened(link: SavedLinkEntity) {
    viewModelScope.launch {
      repository.markOpened(link.id)
    }
  }

  fun archiveLink(link: SavedLinkEntity) {
    viewModelScope.launch {
      repository.setLifecycleStatus(link.id, LinkLifecycleStatus.ARCHIVED)
      if (_editingLink.value?.id == link.id) _editingLink.value = null
      emitMessage("Archived ${link.title}")
    }
  }

  fun restoreLink(link: SavedLinkEntity) {
    viewModelScope.launch {
      repository.setLifecycleStatus(link.id, LinkLifecycleStatus.ACTIVE)
      if (_editingLink.value?.id == link.id) _editingLink.value = null
      emitMessage("Restored ${link.title}")
    }
  }

  fun moveToTrash(link: SavedLinkEntity) {
    viewModelScope.launch {
      repository.setLifecycleStatus(link.id, LinkLifecycleStatus.TRASHED)
      if (_editingLink.value?.id == link.id) _editingLink.value = null
      emitMessage("Moved to Trash")
    }
  }

  fun deletePermanently(link: SavedLinkEntity) {
    viewModelScope.launch {
      repository.deletePermanently(link.id)
      if (_editingLink.value?.id == link.id) _editingLink.value = null
      emitMessage("Deleted permanently")
    }
  }

  fun emptyTrash() {
    viewModelScope.launch {
      repository.emptyTrash()
      emitMessage("Trash emptied")
    }
  }

  fun checkSingleLink(link: SavedLinkEntity) {
    viewModelScope.launch {
      val result = repository.checkLinkHealth(link)
      emitMessage("${link.domain}: ${result.detail}")
    }
  }

  fun runBrokenLinkScan() {
    if (_healthScanState.value.isScanning) return
    viewModelScope.launch {
      val targets = repository.getActiveLinksSnapshot()
      if (targets.isEmpty()) {
        emitMessage("No active links to check")
        return@launch
      }
      _healthScanState.value = HealthScanState(isScanning = true, checkedCount = 0, totalCount = targets.size, brokenCount = 0)
      var checked = 0
      var broken = 0
      targets.chunked(4).forEach { batch ->
        val results =
          batch.map { link ->
            async(Dispatchers.IO) { repository.checkLinkHealth(link) }
          }.awaitAll()
        results.forEach { res ->
          checked++
          if (res.status == LinkHealthStatus.BROKEN) broken++
        }
        _healthScanState.value =
          HealthScanState(isScanning = true, checkedCount = checked, totalCount = targets.size, brokenCount = broken)
      }
      _healthScanState.value =
        HealthScanState(isScanning = false, checkedCount = checked, totalCount = targets.size, brokenCount = broken)
      emitMessage(
        if (broken == 0) "All $checked links reachable"
        else "$broken of $checked links look broken"
      )
    }
  }

  fun moveLinkManually(link: SavedLinkEntity, moveUp: Boolean) {
    val visible = filteredLinks.value
    val index = visible.indexOfFirst { it.id == link.id }
    if (index < 0) return
    val swapIndex = if (moveUp) index - 1 else index + 1
    if (swapIndex !in visible.indices) return
    viewModelScope.launch {
      repository.swapManualOrder(visible[index], visible[swapIndex])
    }
  }

  // Filters & Sorting
  fun setSearchQuery(q: String) = _filterState.update { it.copy(query = q) }

  fun setSmartView(view: LinkSmartView) {
    _selectedLinkIds.value = emptySet()
    _filterState.update { it.copy(smartView = view) }
  }

  fun setSortOption(sort: LinkSortOption) = _filterState.update { it.copy(sortOption = sort) }

  fun setDateFilter(dateFilter: LinkDateFilter) = _filterState.update { it.copy(dateFilter = dateFilter) }

  fun setDomainFilter(domain: String?) = _filterState.update { it.copy(domainFilter = domain) }

  fun setCategoryFilter(category: String?) = _filterState.update { it.copy(categoryFilter = category) }

  fun setTagFilter(tag: String?) = _filterState.update { it.copy(tagFilter = tag) }

  fun setCollectionFilter(collectionId: Long?) = _filterState.update { it.copy(collectionId = collectionId) }

  fun clearAllFilters() {
    _filterState.value = LinkFilterState()
  }

  // Selection & Bulk Actions
  fun toggleSelection(id: Long) {
    _selectedLinkIds.update { current -> if (id in current) current - id else current + id }
  }

  fun selectAllVisible() {
    _selectedLinkIds.value = filteredLinks.value.map { it.id }.toSet()
  }

  fun clearSelection() {
    _selectedLinkIds.value = emptySet()
  }

  fun bulkFavorite(favorite: Boolean) {
    val ids = _selectedLinkIds.value.toList()
    if (ids.isEmpty()) return
    viewModelScope.launch {
      repository.bulkFavorite(ids, favorite)
      _selectedLinkIds.value = emptySet()
      emitMessage(if (favorite) "Pinned ${ids.size} links" else "Unpinned ${ids.size} links")
    }
  }

  fun bulkArchive() {
    val ids = _selectedLinkIds.value.toList()
    if (ids.isEmpty()) return
    viewModelScope.launch {
      repository.bulkLifecycle(ids, LinkLifecycleStatus.ARCHIVED)
      _selectedLinkIds.value = emptySet()
      emitMessage("Archived ${ids.size} links")
    }
  }

  fun bulkRestore() {
    val ids = _selectedLinkIds.value.toList()
    if (ids.isEmpty()) return
    viewModelScope.launch {
      repository.bulkLifecycle(ids, LinkLifecycleStatus.ACTIVE)
      _selectedLinkIds.value = emptySet()
      emitMessage("Restored ${ids.size} links")
    }
  }

  fun bulkTrashOrDelete() {
    val ids = _selectedLinkIds.value.toList()
    if (ids.isEmpty()) return
    val inTrash = _filterState.value.smartView == LinkSmartView.TRASH
    viewModelScope.launch {
      if (inTrash) {
        repository.bulkDeletePermanently(ids)
        emitMessage("Deleted ${ids.size} links permanently")
      } else {
        repository.bulkLifecycle(ids, LinkLifecycleStatus.TRASHED)
        emitMessage("Moved ${ids.size} links to Trash")
      }
      _selectedLinkIds.value = emptySet()
    }
  }

  fun bulkAssignCollection(collectionId: Long?) {
    val ids = _selectedLinkIds.value.toList()
    if (ids.isEmpty()) return
    viewModelScope.launch {
      repository.bulkAssignCollection(ids, collectionId)
      _selectedLinkIds.value = emptySet()
      emitMessage("Moved ${ids.size} links to collection")
    }
  }

  fun bulkAddTag(tag: String) {
    val ids = _selectedLinkIds.value.toList()
    if (ids.isEmpty() || tag.isBlank()) return
    viewModelScope.launch {
      repository.bulkAddTag(ids, tag)
      _selectedLinkIds.value = emptySet()
      emitMessage("Tagged ${ids.size} links")
    }
  }

  fun bulkSetReadingStatus(status: ReadingStatus) {
    val ids = _selectedLinkIds.value.toList()
    if (ids.isEmpty()) return
    viewModelScope.launch {
      repository.bulkReadingStatus(ids, status)
      _selectedLinkIds.value = emptySet()
      emitMessage("Marked ${ids.size} links as ${status.label}")
    }
  }

  // Collections Management
  fun setShowCollectionsManager(show: Boolean) {
    _showCollectionsManager.value = show
  }

  fun createCollection(name: String, parentId: Long?) {
    viewModelScope.launch {
      runCatching { repository.createCollection(name, parentId) }
        .onSuccess { emitMessage("Created collection \"$name\"") }
        .onFailure { emitMessage(it.message ?: "Could not create collection") }
    }
  }

  fun renameCollection(id: Long, name: String) {
    viewModelScope.launch {
      repository.renameCollection(id, name)
      emitMessage("Collection renamed")
    }
  }

  fun deleteCollection(collection: LinkCollectionEntity) {
    viewModelScope.launch {
      if (_filterState.value.collectionId == collection.id) {
        _filterState.update { it.copy(collectionId = null) }
      }
      repository.deleteCollection(collection)
      emitMessage("Deleted collection \"${collection.name}\"")
    }
  }

  private fun collectDescendantIds(rootId: Long, allCols: List<LinkCollectionEntity>): Set<Long> {
    val result = mutableSetOf(rootId)
    val queue = ArrayDeque<Long>()
    queue.add(rootId)
    while (queue.isNotEmpty()) {
      val current = queue.removeFirst()
      allCols.filter { it.parentId == current }.forEach { child ->
        if (result.add(child.id)) queue.add(child.id)
      }
    }
    return result
  }

  private fun emitMessage(msg: String) {
    _messages.tryEmit(msg)
  }
}
