package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.MediaRepository
import com.example.data.local.DownloadPreset
import com.example.data.local.MonoDatabase
import com.example.data.local.SettingsStore
import com.example.data.local.UserSettings
import com.example.data.model.MediaType
import com.example.data.model.PlatformInfo
import com.example.data.model.SavedMediaEntity
import com.example.data.network.InspectedMediaInfo
import com.example.data.network.LinkExtractorEngine
import com.example.data.network.StreamOption
import com.example.data.tools.ThumbnailGenerator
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

enum class MainTab {
  HOME,
  LINKS,
  FAVORITES,
  LIBRARY,
  MORE,
}

enum class ToolRoute {
  NONE,
  URL_RESOLVER,
  DIAGNOSTICS,
}

enum class LibraryFilter(val label: String, val type: MediaType?) {
  ALL("All", null),
  VIDEO("Video", MediaType.VIDEO),
  AUDIO("Audio", MediaType.AUDIO),
  IMAGE("Images", MediaType.IMAGE),
  PDF("PDFs", MediaType.PDF),
}

sealed interface DownloadState {
  data object Idle : DownloadState
  data class Inspecting(val url: String) : DownloadState
  data class ChoosingStream(val info: InspectedMediaInfo) : DownloadState
  data class Downloading(
    val title: String,
    val progress: Int,
    val statusText: String,
    val processId: String,
  ) : DownloadState
  data class Success(val item: SavedMediaEntity) : DownloadState
  data class Error(val message: String) : DownloadState
}

data class ResolverUiState(
  val inputUrl: String = "",
  val isLoading: Boolean = false,
  val info: InspectedMediaInfo? = null,
  val error: String? = null,
)

data class DiagnosticsUiState(
  val isRunning: Boolean = false,
  val networkOk: Boolean? = null,
  val networkMessage: String = "Tap Run Check to test online connectivity",
  val customEndpointConfigured: Boolean = false,
  val storageUsedBytes: Long = 0L,
  val totalSavesCount: Int = 0,
)

class MonoSaveViewModel(application: Application) : AndroidViewModel(application) {
  private val repository: MediaRepository =
    MediaRepository(
      context = application,
      dao = MonoDatabase.getInstance(application).savedMediaDao(),
      settingsStore = SettingsStore(application),
      linkEngine = LinkExtractorEngine(),
      thumbnailGenerator = ThumbnailGenerator(),
    )

  val userSettings: StateFlow<UserSettings> =
    repository.userSettings.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = UserSettings(),
    )

  val recentSaves: StateFlow<List<SavedMediaEntity>> =
    repository.recentSaves.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = emptyList(),
    )

  val allSaves: StateFlow<List<SavedMediaEntity>> =
    repository.allSaves.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = emptyList(),
    )

  val favoriteSaves: StateFlow<List<SavedMediaEntity>> =
    repository.favoriteSaves.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = emptyList(),
    )

  private val _activeTab = MutableStateFlow(MainTab.HOME)
  val activeTab: StateFlow<MainTab> = _activeTab.asStateFlow()

  private val _activeTool = MutableStateFlow(ToolRoute.NONE)
  val activeTool: StateFlow<ToolRoute> = _activeTool.asStateFlow()

  private val _linkInput = MutableStateFlow("")
  val linkInput: StateFlow<String> = _linkInput.asStateFlow()

  private val _downloadState = MutableStateFlow<DownloadState>(DownloadState.Idle)
  val downloadState: StateFlow<DownloadState> = _downloadState.asStateFlow()

  private val _libraryFilter = MutableStateFlow(LibraryFilter.ALL)
  val libraryFilter: StateFlow<LibraryFilter> = _libraryFilter.asStateFlow()

  private val _selectedLibraryIds = MutableStateFlow<Set<Long>>(emptySet())
  val selectedLibraryIds: StateFlow<Set<Long>> = _selectedLibraryIds.asStateFlow()

  val filteredLibrarySaves: StateFlow<List<SavedMediaEntity>> =
    combine(allSaves, _libraryFilter) { items, filter ->
      val type = filter.type
      if (type == null) items else items.filter { it.resolvedMediaType() == type }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

  private val _searchQuery = MutableStateFlow("")
  val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

  val searchResults: StateFlow<List<SavedMediaEntity>> =
    combine(allSaves, _searchQuery) { items, query ->
      val q = query.trim().lowercase()
      if (q.isEmpty()) items
      else {
        items.filter {
          it.title.lowercase().contains(q) ||
            it.fileName.lowercase().contains(q) ||
            it.platform.lowercase().contains(q)
        }
      }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

  private val _showSearch = MutableStateFlow(false)
  val showSearch: StateFlow<Boolean> = _showSearch.asStateFlow()

  private val _showSettings = MutableStateFlow(false)
  val showSettings: StateFlow<Boolean> = _showSettings.asStateFlow()

  private val _showAllPlatforms = MutableStateFlow(false)
  val showAllPlatforms: StateFlow<Boolean> = _showAllPlatforms.asStateFlow()

  private val _showAllQuickActions = MutableStateFlow(false)
  val showAllQuickActions: StateFlow<Boolean> = _showAllQuickActions.asStateFlow()

  private val _showTypeLinkDialog = MutableStateFlow(false)
  val showTypeLinkDialog: StateFlow<Boolean> = _showTypeLinkDialog.asStateFlow()

  private val _showScanSheet = MutableStateFlow(false)
  val showScanSheet: StateFlow<Boolean> = _showScanSheet.asStateFlow()

  private val _selectedPlatformSheet = MutableStateFlow<PlatformInfo?>(null)
  val selectedPlatformSheet: StateFlow<PlatformInfo?> = _selectedPlatformSheet.asStateFlow()

  private val _previewItem = MutableStateFlow<SavedMediaEntity?>(null)
  val previewItem: StateFlow<SavedMediaEntity?> = _previewItem.asStateFlow()

  private val _pendingSharedUrl = MutableStateFlow<String?>(null)
  val pendingSharedUrl: StateFlow<String?> = _pendingSharedUrl.asStateFlow()

  private val _resolverState = MutableStateFlow(ResolverUiState())
  val resolverState: StateFlow<ResolverUiState> = _resolverState.asStateFlow()

  private val _diagnosticsState = MutableStateFlow(DiagnosticsUiState())
  val diagnosticsState: StateFlow<DiagnosticsUiState> = _diagnosticsState.asStateFlow()

  private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
  val messages: SharedFlow<String> = _messages.asSharedFlow()

  fun selectTab(tab: MainTab) {
    _activeTab.value = tab
    if (tab != MainTab.LIBRARY) {
      _selectedLibraryIds.value = emptySet()
    }
  }

  fun openTool(route: ToolRoute) {
    _activeTool.value = route
    if (route == ToolRoute.DIAGNOSTICS) {
      runDiagnostics()
    }
  }

  fun closeTool() {
    _activeTool.value = ToolRoute.NONE
  }

  fun updateLinkInput(value: String) {
    _linkInput.value = value
    if (_downloadState.value is DownloadState.Error || _downloadState.value is DownloadState.Success) {
      _downloadState.value = DownloadState.Idle
    }
  }

  fun handleSharedText(text: String) {
    val urls = repository.linkEngine.extractUrlsFromText(text)
    val chosen = urls.firstOrNull() ?: text.trim()
    if (chosen.isNotBlank()) {
      _linkInput.value = chosen
      _pendingSharedUrl.value = chosen
      _activeTool.value = ToolRoute.NONE
    }
  }

  fun dismissSharedUrlPrompt() {
    _pendingSharedUrl.value = null
  }

  fun startDownloadFromInput(presetOverride: DownloadPreset? = null) {
    val raw = _linkInput.value.trim()
    if (raw.isBlank()) {
      _downloadState.value = DownloadState.Error("Paste or type a link first.")
      return
    }
    if (presetOverride == null && userSettings.value.askFormatBeforeDownload) {
      inspectAndChooseStream(raw)
    } else {
      executeDownload(raw, presetOverride ?: userSettings.value.defaultPreset)
    }
  }

  fun inspectAndChooseStream(rawUrl: String) {
    viewModelScope.launch {
      _downloadState.value = DownloadState.Inspecting(rawUrl)
      runCatching { repository.inspectLink(rawUrl) }
        .onSuccess { info ->
          if (info.streams.isEmpty()) {
            _downloadState.value = DownloadState.Error("No playable streams found for this link.")
          } else {
            _downloadState.value = DownloadState.ChoosingStream(info)
          }
        }
        .onFailure { err ->
          _downloadState.value =
            DownloadState.Error(err.message ?: "Failed to inspect link.")
        }
    }
  }

  fun executeDownload(
    rawUrl: String,
    preset: DownloadPreset,
    explicitStream: StreamOption? = null,
  ) {
    val processId = "mono_${System.currentTimeMillis()}"
    viewModelScope.launch {
      _downloadState.value =
        DownloadState.Downloading(
          title = rawUrl,
          progress = 0,
          statusText = "Connecting to MonoSave…",
          processId = processId,
        )
      runCatching {
        repository.downloadMedia(
          rawUrl = rawUrl,
          preset = preset,
          processId = processId,
          explicitStream = explicitStream,
          onProgress = { pct, statusText ->
            val current = _downloadState.value
            if (current is DownloadState.Downloading && current.processId == processId) {
              _downloadState.value =
                current.copy(progress = pct, statusText = statusText)
            }
          },
        )
      }.onSuccess { saved ->
        _downloadState.value = DownloadState.Success(saved)
        _linkInput.value = ""
        emitMessage("Saved ${saved.fileName}")
      }.onFailure { err ->
        val msg = err.message ?: "Download failed."
        _downloadState.value = DownloadState.Error(msg)
      }
    }
  }

  fun cancelActiveDownload() {
    val current = _downloadState.value
    if (current is DownloadState.Downloading) {
      repository.cancelDownload(current.processId)
      _downloadState.value = DownloadState.Idle
      emitMessage("Download cancelled")
    }
  }

  fun dismissDownloadState() {
    _downloadState.value = DownloadState.Idle
  }

  fun toggleFavorite(id: Long) {
    viewModelScope.launch {
      repository.toggleFavorite(id)
      _previewItem.value?.let { current ->
        if (current.id == id) {
          _previewItem.value = current.copy(isFavorite = !current.isFavorite)
        }
      }
    }
  }

  fun deleteItem(item: SavedMediaEntity) {
    viewModelScope.launch {
      repository.deleteItem(item)
      if (_previewItem.value?.id == item.id) _previewItem.value = null
      emitMessage("Deleted ${item.fileName}")
    }
  }

  fun exportToDevice(item: SavedMediaEntity) {
    viewModelScope.launch {
      repository.exportToDeviceStorage(item).onSuccess { msg ->
        emitMessage(msg)
      }.onFailure { err ->
        emitMessage(err.message ?: "Export failed")
      }
    }
  }

  fun shareIntentFor(item: SavedMediaEntity) = repository.createShareIntent(item)

  fun setLibraryFilter(filter: LibraryFilter) {
    _libraryFilter.value = filter
  }

  fun toggleLibrarySelection(id: Long) {
    _selectedLibraryIds.update { current ->
      if (id in current) current - id else current + id
    }
  }

  fun clearLibrarySelection() {
    _selectedLibraryIds.value = emptySet()
  }

  fun favoriteSelectedLibraryItems(favorite: Boolean) {
    val ids = _selectedLibraryIds.value.toList()
    if (ids.isEmpty()) return
    viewModelScope.launch {
      repository.setFavoriteForIds(ids, favorite)
      _selectedLibraryIds.value = emptySet()
      emitMessage(if (favorite) "Added to Favorites" else "Removed from Favorites")
    }
  }

  fun deleteSelectedLibraryItems() {
    val ids = _selectedLibraryIds.value.toList()
    if (ids.isEmpty()) return
    viewModelScope.launch {
      repository.deleteItemsByIds(ids)
      _selectedLibraryIds.value = emptySet()
      emitMessage("Deleted ${ids.size} items")
    }
  }

  fun setShowSearch(show: Boolean) {
    _showSearch.value = show
    if (!show) _searchQuery.value = ""
  }

  fun updateSearchQuery(q: String) {
    _searchQuery.value = q
  }

  fun setShowSettings(show: Boolean) {
    _showSettings.value = show
  }

  fun setShowAllPlatforms(show: Boolean) {
    _showAllPlatforms.value = show
  }

  fun setShowAllQuickActions(show: Boolean) {
    _showAllQuickActions.value = show
  }

  fun setShowTypeLinkDialog(show: Boolean) {
    _showTypeLinkDialog.value = show
  }

  fun setShowScanSheet(show: Boolean) {
    _showScanSheet.value = show
  }

  fun selectPlatformSheet(platform: PlatformInfo?) {
    _selectedPlatformSheet.value = platform
  }

  fun openPreview(item: SavedMediaEntity?) {
    _previewItem.value = item
  }

  fun extractUrlsFromScannedText(text: String): List<String> =
    repository.linkEngine.extractUrlsFromText(text)

  // Settings mutations
  fun saveDefaultPreset(preset: DownloadPreset) {
    viewModelScope.launch { repository.updateDefaultPreset(preset) }
  }

  fun toggleAskFormatBeforeDownload(enabled: Boolean) {
    viewModelScope.launch { repository.updateAskFormatBeforeDownload(enabled) }
  }

  fun toggleMonochromeThumbnails(enabled: Boolean) {
    viewModelScope.launch { repository.updateMonochromeThumbnails(enabled) }
  }

  fun toggleAutoCheckClipboard(enabled: Boolean) {
    viewModelScope.launch { repository.updateAutoCheckClipboard(enabled) }
  }

  fun saveCustomEndpointUrl(url: String) {
    viewModelScope.launch {
      repository.updateCustomEndpointUrl(url)
      emitMessage(if (url.isBlank()) "Remote endpoint cleared" else "Remote endpoint saved")
    }
  }

  // URL & Stream Inspector Tool
  fun updateResolverInput(url: String) {
    _resolverState.update { it.copy(inputUrl = url, error = null) }
  }

  fun runUrlInspector() {
    val raw = _resolverState.value.inputUrl.trim()
    if (raw.isBlank()) {
      _resolverState.update { it.copy(error = "Enter a URL or shortlink to inspect.") }
      return
    }
    viewModelScope.launch {
      _resolverState.update { it.copy(isLoading = true, error = null) }
      runCatching { repository.inspectLink(raw) }
        .onSuccess { info ->
          _resolverState.update { it.copy(isLoading = false, info = info) }
        }
        .onFailure { err ->
          _resolverState.update {
            it.copy(isLoading = false, error = err.message ?: "Inspection failed.")
          }
        }
    }
  }

  fun sendInspectedStreamToDownload(url: String, stream: StreamOption) {
    _linkInput.value = url
    _activeTool.value = ToolRoute.NONE
    _activeTab.value = MainTab.HOME
    executeDownload(url, DownloadPreset.BEST_MP4, explicitStream = stream)
  }

  // Diagnostics
  fun runDiagnostics() {
    viewModelScope.launch {
      _diagnosticsState.update { it.copy(isRunning = true) }
      val (ok, netMsg) = repository.linkEngine.checkConnectivity()
      val bytes = repository.getTotalStorageBytes()
      _diagnosticsState.value =
        DiagnosticsUiState(
          isRunning = false,
          networkOk = ok,
          networkMessage = netMsg,
          customEndpointConfigured = userSettings.value.customEndpointUrl.isNotBlank(),
          storageUsedBytes = bytes,
          totalSavesCount = allSaves.value.size,
        )
    }
  }

  fun clearAppCache() {
    viewModelScope.launch {
      val freed = repository.clearThumbnailCache()
      runDiagnostics()
      emitMessage("Cleared ${formatByteSize(freed)} cache")
    }
  }

  private fun emitMessage(msg: String) {
    _messages.tryEmit(msg)
  }

  companion object {
    fun formatByteSize(bytes: Long): String {
      if (bytes <= 0L) return "0 B"
      val kb = 1024.0
      val mb = kb * 1024.0
      val gb = mb * 1024.0
      return when {
        bytes >= gb -> String.format(java.util.Locale.US, "%.1f GB", bytes / gb)
        bytes >= mb -> String.format(java.util.Locale.US, "%.1f MB", bytes / mb)
        bytes >= kb -> String.format(java.util.Locale.US, "%.0f KB", bytes / kb)
        else -> "$bytes B"
      }
    }

    fun formatDurationSeconds(seconds: Int): String {
      if (seconds <= 0) return "--:--"
      val h = seconds / 3600
      val m = (seconds % 3600) / 60
      val s = seconds % 60
      return if (h > 0) String.format(java.util.Locale.US, "%d:%02d:%02d", h, m, s)
      else String.format(java.util.Locale.US, "%d:%02d", m, s)
    }
  }
}
