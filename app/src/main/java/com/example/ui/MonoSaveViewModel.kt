package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.MediaRepository
import com.example.data.local.MonoDatabase
import com.example.data.local.SettingsStore
import com.example.data.local.UserSettings
import com.example.data.model.MediaType
import com.example.data.model.PlatformInfo
import com.example.data.model.SavedMediaEntity
import com.example.data.network.LinkExtractorEngine
import com.example.data.network.LinkResolutionResult
import com.example.data.network.MediaCandidate
import com.example.data.tools.ImageOutputFormat
import com.example.data.tools.OfflineMediaEngine
import com.example.data.tools.PdfPagePreset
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
  FAVORITES,
  LIBRARY,
  MORE,
}

enum class ToolRoute {
  NONE,
  URL_RESOLVER,
  IMAGE_CONVERTER,
  IMAGES_TO_PDF,
  PDF_TO_IMAGES,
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
  data class Resolving(val url: String) : DownloadState
  data class ChoosingCandidate(val resolution: LinkResolutionResult) : DownloadState
  data class Downloading(val title: String, val progress: Int) : DownloadState
  data class Success(val item: SavedMediaEntity) : DownloadState
  data class Error(val message: String) : DownloadState
}

data class ResolverUiState(
  val inputUrl: String = "",
  val isLoading: Boolean = false,
  val result: LinkResolutionResult? = null,
  val error: String? = null,
)

data class ImageConverterUiState(
  val selectedUri: Uri? = null,
  val format: ImageOutputFormat = ImageOutputFormat.WEBP,
  val quality: Int = 88,
  val scalePercent: Int = 100,
  val isProcessing: Boolean = false,
  val savedItem: SavedMediaEntity? = null,
  val error: String? = null,
)

data class ImagesToPdfUiState(
  val selectedUris: List<Uri> = emptyList(),
  val documentName: String = "MonoSave_Document",
  val preset: PdfPagePreset = PdfPagePreset.A4,
  val isProcessing: Boolean = false,
  val savedItem: SavedMediaEntity? = null,
  val error: String? = null,
)

data class PdfPagePreview(
  val index: Int,
  val bitmap: Bitmap?,
  val selected: Boolean = true,
)

data class PdfToImagesUiState(
  val selectedPdfUri: Uri? = null,
  val pageCount: Int = 0,
  val pages: List<PdfPagePreview> = emptyList(),
  val format: ImageOutputFormat = ImageOutputFormat.PNG,
  val quality: Int = 92,
  val isLoadingPreview: Boolean = false,
  val isProcessing: Boolean = false,
  val savedItems: List<SavedMediaEntity> = emptyList(),
  val error: String? = null,
)

data class DiagnosticsUiState(
  val isRunning: Boolean = false,
  val networkOk: Boolean? = null,
  val networkMessage: String = "Tap Run Check to test connectivity",
  val customServerConfigured: Boolean = false,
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
      offlineEngine = OfflineMediaEngine(application),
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

  private val _resolverState = MutableStateFlow(ResolverUiState())
  val resolverState: StateFlow<ResolverUiState> = _resolverState.asStateFlow()

  private val _imageConverterState = MutableStateFlow(ImageConverterUiState())
  val imageConverterState: StateFlow<ImageConverterUiState> = _imageConverterState.asStateFlow()

  private val _imagesToPdfState = MutableStateFlow(ImagesToPdfUiState())
  val imagesToPdfState: StateFlow<ImagesToPdfUiState> = _imagesToPdfState.asStateFlow()

  private val _pdfToImagesState = MutableStateFlow(PdfToImagesUiState())
  val pdfToImagesState: StateFlow<PdfToImagesUiState> = _pdfToImagesState.asStateFlow()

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
      _activeTab.value = MainTab.HOME
      _activeTool.value = ToolRoute.NONE
      emitMessage("Link loaded from Share")
    }
  }

  fun startDownloadFromInput() {
    val raw = _linkInput.value.trim()
    if (raw.isBlank()) {
      _downloadState.value = DownloadState.Error("Paste or type a link first.")
      return
    }
    resolveAndDownload(raw)
  }

  fun resolveAndDownload(rawUrl: String) {
    viewModelScope.launch {
      _downloadState.value = DownloadState.Resolving(rawUrl)
      runCatching {
        repository.resolveLink(rawUrl, userSettings.value.customServerUrl)
      }.onSuccess { resolution ->
        when {
          resolution.candidates.isEmpty() -> {
            _downloadState.value =
              DownloadState.Error(
                resolution.note ?: "No downloadable media found on that page."
              )
          }
          resolution.candidates.size == 1 -> {
            executeCandidateDownload(
              candidate = resolution.candidates.first(),
              title = resolution.title,
              platform = resolution.platform,
              sourceUrl = resolution.finalUrl,
            )
          }
          else -> {
            _downloadState.value = DownloadState.ChoosingCandidate(resolution)
          }
        }
      }.onFailure { err ->
        _downloadState.value =
          DownloadState.Error(err.message ?: "Failed to inspect link.")
      }
    }
  }

  fun executeCandidateDownload(
    candidate: MediaCandidate,
    title: String,
    platform: String,
    sourceUrl: String,
  ) {
    viewModelScope.launch {
      _downloadState.value = DownloadState.Downloading(title, 0)
      runCatching {
        repository.downloadCandidate(
          candidate = candidate,
          title = title,
          platform = platform,
          sourceUrl = sourceUrl,
          onProgress = { pct ->
            _downloadState.value = DownloadState.Downloading(title, pct)
          },
        )
      }.onSuccess { saved ->
        _downloadState.value = DownloadState.Success(saved)
        _linkInput.value = ""
        emitMessage("Saved ${saved.fileName}")
      }.onFailure { err ->
        _downloadState.value =
          DownloadState.Error(err.message ?: "Download failed.")
      }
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
  fun saveCustomServerUrl(url: String) {
    viewModelScope.launch { repository.updateCustomServerUrl(url) }
  }

  fun toggleMonochromeThumbnails(enabled: Boolean) {
    viewModelScope.launch { repository.updateMonochromeThumbnails(enabled) }
  }

  fun toggleAutoCheckClipboard(enabled: Boolean) {
    viewModelScope.launch { repository.updateAutoCheckClipboard(enabled) }
  }

  fun setDefaultImageFormat(format: String) {
    viewModelScope.launch { repository.updateDefaultImageFormat(format) }
  }

  fun setDefaultImageQuality(quality: Int) {
    viewModelScope.launch { repository.updateDefaultImageQuality(quality) }
  }

  // URL Resolver Tool
  fun updateResolverInput(url: String) {
    _resolverState.update { it.copy(inputUrl = url, error = null) }
  }

  fun runUrlResolver() {
    val raw = _resolverState.value.inputUrl.trim()
    if (raw.isBlank()) {
      _resolverState.update { it.copy(error = "Enter a URL or shortlink to resolve.") }
      return
    }
    viewModelScope.launch {
      _resolverState.update { it.copy(isLoading = true, error = null) }
      runCatching {
        repository.resolveLink(raw, userSettings.value.customServerUrl)
      }.onSuccess { result ->
        _resolverState.update { it.copy(isLoading = false, result = result) }
      }.onFailure { err ->
        _resolverState.update {
          it.copy(isLoading = false, error = err.message ?: "Resolution failed.")
        }
      }
    }
  }

  fun sendResolvedUrlToHome(url: String) {
    _linkInput.value = url
    _activeTool.value = ToolRoute.NONE
    _activeTab.value = MainTab.HOME
    resolveAndDownload(url)
  }

  // Image Converter Tool
  fun setImageConverterSource(uri: Uri?) {
    val settings = userSettings.value
    val fmt =
      runCatching { ImageOutputFormat.valueOf(settings.defaultImageFormat) }
        .getOrDefault(ImageOutputFormat.WEBP)
    _imageConverterState.update {
      it.copy(
        selectedUri = uri,
        format = fmt,
        quality = settings.defaultImageQuality,
        savedItem = null,
        error = null,
      )
    }
  }

  fun updateImageConverterFormat(format: ImageOutputFormat) {
    _imageConverterState.update { it.copy(format = format, savedItem = null) }
  }

  fun updateImageConverterQuality(quality: Int) {
    _imageConverterState.update { it.copy(quality = quality, savedItem = null) }
  }

  fun updateImageConverterScale(scale: Int) {
    _imageConverterState.update { it.copy(scalePercent = scale, savedItem = null) }
  }

  fun runImageConversion() {
    val state = _imageConverterState.value
    val uri = state.selectedUri ?: return
    viewModelScope.launch {
      _imageConverterState.update { it.copy(isProcessing = true, error = null) }
      runCatching {
        repository.convertImageAndSave(uri, state.format, state.quality, state.scalePercent)
      }.onSuccess { saved ->
        _imageConverterState.update { it.copy(isProcessing = false, savedItem = saved) }
        emitMessage("Saved ${saved.fileName}")
      }.onFailure { err ->
        _imageConverterState.update {
          it.copy(isProcessing = false, error = err.message ?: "Image conversion failed.")
        }
      }
    }
  }

  // Images to PDF Tool
  fun addImagesForPdf(uris: List<Uri>) {
    if (uris.isEmpty()) return
    _imagesToPdfState.update {
      it.copy(
        selectedUris = (it.selectedUris + uris).distinct(),
        savedItem = null,
        error = null,
      )
    }
  }

  fun removeImageForPdf(index: Int) {
    _imagesToPdfState.update { state ->
      val updated = state.selectedUris.toMutableList().apply {
        if (index in indices) removeAt(index)
      }
      state.copy(selectedUris = updated, savedItem = null)
    }
  }

  fun moveImageForPdf(from: Int, to: Int) {
    _imagesToPdfState.update { state ->
      val list = state.selectedUris.toMutableList()
      if (from in list.indices && to in list.indices) {
        val item = list.removeAt(from)
        list.add(to, item)
      }
      state.copy(selectedUris = list, savedItem = null)
    }
  }

  fun updatePdfDocumentName(name: String) {
    _imagesToPdfState.update { it.copy(documentName = name) }
  }

  fun updatePdfPreset(preset: PdfPagePreset) {
    _imagesToPdfState.update { it.copy(preset = preset) }
  }

  fun generatePdfFromImages() {
    val state = _imagesToPdfState.value
    if (state.selectedUris.isEmpty()) {
      _imagesToPdfState.update { it.copy(error = "Pick one or more images first.") }
      return
    }
    viewModelScope.launch {
      _imagesToPdfState.update { it.copy(isProcessing = true, error = null) }
      runCatching {
        repository.convertImagesToPdfAndSave(state.selectedUris, state.preset, state.documentName)
      }.onSuccess { saved ->
        _imagesToPdfState.update { it.copy(isProcessing = false, savedItem = saved) }
        emitMessage("Created ${saved.fileName}")
      }.onFailure { err ->
        _imagesToPdfState.update {
          it.copy(isProcessing = false, error = err.message ?: "PDF creation failed.")
        }
      }
    }
  }

  // PDF to Images Tool
  fun loadPdfForExport(uri: Uri) {
    viewModelScope.launch {
      _pdfToImagesState.update {
        it.copy(
          selectedPdfUri = uri,
          isLoadingPreview = true,
          pages = emptyList(),
          savedItems = emptyList(),
          error = null,
        )
      }
      runCatching {
        val count = repository.offlineEngine.inspectPdfPageCount(uri)
        val previews =
          (0 until count).map { idx ->
            PdfPagePreview(
              index = idx,
              bitmap =
                if (idx < 24) repository.offlineEngine.renderPdfPreviewThumb(uri, idx) else null,
              selected = true,
            )
          }
        count to previews
      }.onSuccess { (count, previews) ->
        _pdfToImagesState.update {
          it.copy(isLoadingPreview = false, pageCount = count, pages = previews)
        }
      }.onFailure { err ->
        _pdfToImagesState.update {
          it.copy(isLoadingPreview = false, error = err.message ?: "Unable to load PDF.")
        }
      }
    }
  }

  fun togglePdfPageSelected(index: Int) {
    _pdfToImagesState.update { state ->
      state.copy(
        pages =
          state.pages.map { page ->
            if (page.index == index) page.copy(selected = !page.selected) else page
          }
      )
    }
  }

  fun selectAllPdfPages(selected: Boolean) {
    _pdfToImagesState.update { state ->
      state.copy(pages = state.pages.map { it.copy(selected = selected) })
    }
  }

  fun updatePdfToImagesFormat(format: ImageOutputFormat) {
    _pdfToImagesState.update { it.copy(format = format) }
  }

  fun exportSelectedPdfPages() {
    val state = _pdfToImagesState.value
    val uri = state.selectedPdfUri ?: return
    val indices = state.pages.filter { it.selected }.map { it.index }
    if (indices.isEmpty()) {
      _pdfToImagesState.update { it.copy(error = "Select at least one page.") }
      return
    }
    viewModelScope.launch {
      _pdfToImagesState.update { it.copy(isProcessing = true, error = null) }
      runCatching {
        repository.exportPdfToImagesAndSave(uri, indices, state.format, state.quality)
      }.onSuccess { saved ->
        _pdfToImagesState.update { it.copy(isProcessing = false, savedItems = saved) }
        emitMessage("Exported ${saved.size} page images")
      }.onFailure { err ->
        _pdfToImagesState.update {
          it.copy(isProcessing = false, error = err.message ?: "PDF export failed.")
        }
      }
    }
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
          customServerConfigured = userSettings.value.customServerUrl.isNotBlank(),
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
  }
}
