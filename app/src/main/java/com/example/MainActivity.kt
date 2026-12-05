package com.example

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.DownloadState
import com.example.ui.MainTab
import com.example.ui.MonoSaveViewModel
import com.example.ui.ToolRoute
import com.example.ui.components.MonoBottomNavBar
import com.example.ui.screens.AllPlatformsSheet
import com.example.ui.screens.AllQuickActionsSheet
import com.example.ui.screens.CandidatePickerDialog
import com.example.ui.screens.DiagnosticsScreen
import com.example.ui.screens.FavoritesScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ImageConverterScreen
import com.example.ui.screens.ImagesToPdfScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.MediaPreviewDialog
import com.example.ui.screens.MoreToolsHubScreen
import com.example.ui.screens.PdfToImagesScreen
import com.example.ui.screens.PlatformDetailDialog
import com.example.ui.screens.ScanExtractorSheet
import com.example.ui.screens.SearchModalSheet
import com.example.ui.screens.SettingsModalSheet
import com.example.ui.screens.TypeLinkDialog
import com.example.ui.screens.UrlResolverScreen
import com.example.ui.theme.MonoBlack
import com.example.ui.theme.MonoCard
import com.example.ui.theme.MonoCardElevated
import com.example.ui.theme.MonoMuted
import com.example.ui.theme.MonoSaveTheme
import com.example.ui.theme.MonoWhite

class MainActivity : ComponentActivity() {
  private val viewModel: MonoSaveViewModel by viewModels()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.dark(AndroidColor.BLACK),
      navigationBarStyle = SystemBarStyle.dark(AndroidColor.BLACK),
    )
    handleShareIntent(intent)
    setContent {
      MonoSaveTheme {
        MonoSaveApp(viewModel = viewModel)
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    handleShareIntent(intent)
  }

  private fun handleShareIntent(intent: Intent?) {
    if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
      val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
      if (!sharedText.isNullOrBlank()) {
        viewModel.handleSharedText(sharedText)
      }
    }
  }
}

@Composable
fun MonoSaveApp(viewModel: MonoSaveViewModel) {
  val context = LocalContext.current
  val snackbarHostState = remember { SnackbarHostState() }

  val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
  val activeTool by viewModel.activeTool.collectAsStateWithLifecycle()
  val linkInput by viewModel.linkInput.collectAsStateWithLifecycle()
  val downloadState by viewModel.downloadState.collectAsStateWithLifecycle()
  val recentSaves by viewModel.recentSaves.collectAsStateWithLifecycle()
  val favoriteSaves by viewModel.favoriteSaves.collectAsStateWithLifecycle()
  val filteredLibrarySaves by viewModel.filteredLibrarySaves.collectAsStateWithLifecycle()
  val libraryFilter by viewModel.libraryFilter.collectAsStateWithLifecycle()
  val selectedLibraryIds by viewModel.selectedLibraryIds.collectAsStateWithLifecycle()
  val settings by viewModel.userSettings.collectAsStateWithLifecycle()

  val showSearch by viewModel.showSearch.collectAsStateWithLifecycle()
  val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
  val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()
  val showSettings by viewModel.showSettings.collectAsStateWithLifecycle()
  val showAllPlatforms by viewModel.showAllPlatforms.collectAsStateWithLifecycle()
  val showAllQuickActions by viewModel.showAllQuickActions.collectAsStateWithLifecycle()
  val showTypeLinkDialog by viewModel.showTypeLinkDialog.collectAsStateWithLifecycle()
  val showScanSheet by viewModel.showScanSheet.collectAsStateWithLifecycle()
  val selectedPlatformSheet by viewModel.selectedPlatformSheet.collectAsStateWithLifecycle()
  val previewItem by viewModel.previewItem.collectAsStateWithLifecycle()

  val resolverState by viewModel.resolverState.collectAsStateWithLifecycle()
  val imageConverterState by viewModel.imageConverterState.collectAsStateWithLifecycle()
  val imagesToPdfState by viewModel.imagesToPdfState.collectAsStateWithLifecycle()
  val pdfToImagesState by viewModel.pdfToImagesState.collectAsStateWithLifecycle()
  val diagnosticsState by viewModel.diagnosticsState.collectAsStateWithLifecycle()

  LaunchedEffect(Unit) {
    viewModel.messages.collect { msg ->
      snackbarHostState.showSnackbar(msg)
    }
  }

  LaunchedEffect(settings.autoCheckClipboard) {
    if (settings.autoCheckClipboard && linkInput.isBlank()) {
      readClipboardText(context)?.let { clip ->
        val urls = viewModel.extractUrlsFromScannedText(clip)
        if (urls.isNotEmpty()) {
          viewModel.updateLinkInput(urls.first())
        }
      }
    }
  }

  if (activeTool == ToolRoute.NONE && activeTab != MainTab.HOME) {
    BackHandler { viewModel.selectTab(MainTab.HOME) }
  }

  val shareMedia: (com.example.data.model.SavedMediaEntity) -> Unit = { item ->
    val shareIntent = viewModel.shareIntentFor(item)
    if (shareIntent != null) {
      context.startActivity(Intent.createChooser(shareIntent, "Share ${item.fileName}"))
    }
  }

  val pasteFromClipboard: () -> Unit = {
    val clip = readClipboardText(context)
    if (!clip.isNullOrBlank()) {
      val urls = viewModel.extractUrlsFromScannedText(clip)
      viewModel.updateLinkInput(urls.firstOrNull() ?: clip.trim())
    }
  }

  Scaffold(
    containerColor = MonoBlack,
    snackbarHost = {
      SnackbarHost(hostState = snackbarHostState) { data ->
        Snackbar(
          snackbarData = data,
          containerColor = MonoCardElevated,
          contentColor = MonoWhite,
        )
      }
    },
  ) { innerPadding ->
    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .background(MonoBlack)
          .padding(top = innerPadding.calculateTopPadding()),
    ) {
      when (activeTool) {
        ToolRoute.URL_RESOLVER -> {
          UrlResolverScreen(
            state = resolverState,
            onInputChange = viewModel::updateResolverInput,
            onResolve = viewModel::runUrlResolver,
            onSendToDownload = viewModel::sendResolvedUrlToHome,
            onBack = viewModel::closeTool,
          )
        }
        ToolRoute.IMAGE_CONVERTER -> {
          ImageConverterScreen(
            state = imageConverterState,
            onPickImage = viewModel::setImageConverterSource,
            onFormatChange = viewModel::updateImageConverterFormat,
            onQualityChange = viewModel::updateImageConverterQuality,
            onScaleChange = viewModel::updateImageConverterScale,
            onConvert = viewModel::runImageConversion,
            onOpenSaved = viewModel::openPreview,
            onBack = viewModel::closeTool,
          )
        }
        ToolRoute.IMAGES_TO_PDF -> {
          ImagesToPdfScreen(
            state = imagesToPdfState,
            onAddImages = viewModel::addImagesForPdf,
            onRemoveImage = viewModel::removeImageForPdf,
            onMoveImage = viewModel::moveImageForPdf,
            onNameChange = viewModel::updatePdfDocumentName,
            onPresetChange = viewModel::updatePdfPreset,
            onCreatePdf = viewModel::generatePdfFromImages,
            onOpenSaved = viewModel::openPreview,
            onBack = viewModel::closeTool,
          )
        }
        ToolRoute.PDF_TO_IMAGES -> {
          PdfToImagesScreen(
            state = pdfToImagesState,
            onPickPdf = viewModel::loadPdfForExport,
            onTogglePage = viewModel::togglePdfPageSelected,
            onSelectAll = viewModel::selectAllPdfPages,
            onFormatChange = viewModel::updatePdfToImagesFormat,
            onExportPages = viewModel::exportSelectedPdfPages,
            onOpenSaved = viewModel::openPreview,
            onBack = viewModel::closeTool,
          )
        }
        ToolRoute.DIAGNOSTICS -> {
          DiagnosticsScreen(
            state = diagnosticsState,
            onRunCheck = viewModel::runDiagnostics,
            onClearCache = viewModel::clearAppCache,
            onBack = viewModel::closeTool,
          )
        }
        ToolRoute.NONE -> {
          BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 840.dp
            Row(modifier = Modifier.fillMaxSize()) {
              if (useRail) {
                NavigationRail(
                  containerColor = MonoCard,
                  modifier = Modifier.fillMaxHeight().statusBarsPadding(),
                ) {
                  val railItems =
                    listOf(
                      Triple(MainTab.HOME, "Home", Icons.Rounded.Home to Icons.Outlined.Home),
                      Triple(MainTab.FAVORITES, "Favorites", Icons.Rounded.Star to Icons.Outlined.StarOutline),
                      Triple(MainTab.LIBRARY, "Library", Icons.Rounded.Folder to Icons.Outlined.Folder),
                      Triple(MainTab.MORE, "More", Icons.Rounded.GridView to Icons.Outlined.GridView),
                    )
                  railItems.forEach { (tab, label, icons) ->
                    val selected = tab == activeTab
                    NavigationRailItem(
                      selected = selected,
                      onClick = { viewModel.selectTab(tab) },
                      icon = {
                        Icon(
                          imageVector = if (selected) icons.first else icons.second,
                          contentDescription = label,
                        )
                      },
                      label = { Text(label) },
                      colors =
                        NavigationRailItemDefaults.colors(
                          selectedIconColor = MonoWhite,
                          selectedTextColor = MonoWhite,
                          unselectedIconColor = MonoMuted,
                          unselectedTextColor = MonoMuted,
                          indicatorColor = MonoCardElevated,
                        ),
                    )
                  }
                }
              }

              Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                when (activeTab) {
                  MainTab.HOME -> {
                    HomeScreen(
                      linkInput = linkInput,
                      downloadState = downloadState,
                      recentSaves = recentSaves,
                      monochromeThumbnails = settings.monochromeThumbnails,
                      onLinkChange = viewModel::updateLinkInput,
                      onDownloadClick = viewModel::startDownloadFromInput,
                      onDismissStatus = viewModel::dismissDownloadState,
                      onPasteLink = pasteFromClipboard,
                      onTypeLink = { viewModel.setShowTypeLinkDialog(true) },
                      onScanClick = { viewModel.setShowScanSheet(true) },
                      onMoreQuickActions = { viewModel.selectTab(MainTab.MORE) },
                      onSeeAllQuickActions = { viewModel.setShowAllQuickActions(true) },
                      onPlatformClick = { viewModel.selectPlatformSheet(it) },
                      onSeeAllPlatforms = { viewModel.setShowAllPlatforms(true) },
                      onSeeAllRecent = { viewModel.selectTab(MainTab.LIBRARY) },
                      onOpenSearch = { viewModel.setShowSearch(true) },
                      onOpenSettings = { viewModel.setShowSettings(true) },
                      onOpenItem = viewModel::openPreview,
                      onToggleFavorite = viewModel::toggleFavorite,
                      onExportItem = viewModel::exportToDevice,
                      onShareItem = shareMedia,
                      onDeleteItem = viewModel::deleteItem,
                    )
                  }
                  MainTab.FAVORITES -> {
                    FavoritesScreen(
                      favorites = favoriteSaves,
                      monochromeThumbnails = settings.monochromeThumbnails,
                      onOpenSearch = { viewModel.setShowSearch(true) },
                      onOpenItem = viewModel::openPreview,
                      onToggleFavorite = viewModel::toggleFavorite,
                      onExportItem = viewModel::exportToDevice,
                      onShareItem = shareMedia,
                      onDeleteItem = viewModel::deleteItem,
                    )
                  }
                  MainTab.LIBRARY -> {
                    LibraryScreen(
                      items = filteredLibrarySaves,
                      activeFilter = libraryFilter,
                      selectedIds = selectedLibraryIds,
                      monochromeThumbnails = settings.monochromeThumbnails,
                      onFilterSelected = viewModel::setLibraryFilter,
                      onToggleSelect = viewModel::toggleLibrarySelection,
                      onClearSelection = viewModel::clearLibrarySelection,
                      onBatchFavorite = { viewModel.favoriteSelectedLibraryItems(true) },
                      onBatchDelete = viewModel::deleteSelectedLibraryItems,
                      onOpenSearch = { viewModel.setShowSearch(true) },
                      onOpenItem = viewModel::openPreview,
                      onToggleFavorite = viewModel::toggleFavorite,
                      onExportItem = viewModel::exportToDevice,
                      onShareItem = shareMedia,
                      onDeleteItem = viewModel::deleteItem,
                    )
                  }
                  MainTab.MORE -> {
                    MoreToolsHubScreen(
                      onOpenTool = viewModel::openTool,
                      onOpenScan = { viewModel.setShowScanSheet(true) },
                      onOpenAllPlatforms = { viewModel.setShowAllPlatforms(true) },
                      onOpenSettings = { viewModel.setShowSettings(true) },
                    )
                  }
                }

                if (!useRail) {
                  MonoBottomNavBar(
                    activeTab = activeTab,
                    onSelectTab = viewModel::selectTab,
                    modifier = Modifier.align(Alignment.BottomCenter),
                  )
                }
              }
            }
          }
        }
      }
    }
  }

  // Modals, Sheets, and Previewer
  if (showSearch) {
    SearchModalSheet(
      query = searchQuery,
      results = searchResults,
      monochromeThumbnails = settings.monochromeThumbnails,
      onQueryChange = viewModel::updateSearchQuery,
      onDismiss = { viewModel.setShowSearch(false) },
      onOpenItem = viewModel::openPreview,
      onToggleFavorite = viewModel::toggleFavorite,
      onExportItem = viewModel::exportToDevice,
      onShareItem = shareMedia,
      onDeleteItem = viewModel::deleteItem,
    )
  }

  if (showSettings) {
    SettingsModalSheet(
      settings = settings,
      onSaveServerUrl = viewModel::saveCustomServerUrl,
      onToggleMonoThumbnails = viewModel::toggleMonochromeThumbnails,
      onToggleAutoClipboard = viewModel::toggleAutoCheckClipboard,
      onOpenDiagnostics = { viewModel.openTool(ToolRoute.DIAGNOSTICS) },
      onDismiss = { viewModel.setShowSettings(false) },
    )
  }

  if (showAllPlatforms) {
    AllPlatformsSheet(
      onPlatformSelect = { info ->
        viewModel.setShowAllPlatforms(false)
        viewModel.selectPlatformSheet(info)
      },
      onDismiss = { viewModel.setShowAllPlatforms(false) },
    )
  }

  if (showAllQuickActions) {
    AllQuickActionsSheet(
      onPasteLink = pasteFromClipboard,
      onTypeLink = { viewModel.setShowTypeLinkDialog(true) },
      onScan = { viewModel.setShowScanSheet(true) },
      onOpenTool = viewModel::openTool,
      onDismiss = { viewModel.setShowAllQuickActions(false) },
    )
  }

  if (showTypeLinkDialog) {
    TypeLinkDialog(
      initialUrl = linkInput,
      onConfirm = { typed ->
        viewModel.updateLinkInput(typed)
        viewModel.resolveAndDownload(typed)
      },
      onDismiss = { viewModel.setShowTypeLinkDialog(false) },
    )
  }

  if (showScanSheet) {
    ScanExtractorSheet(
      initialSnippet = readClipboardText(context).orEmpty(),
      extractUrls = viewModel::extractUrlsFromScannedText,
      onPickUrl = { chosen ->
        viewModel.updateLinkInput(chosen)
        viewModel.resolveAndDownload(chosen)
      },
      onDismiss = { viewModel.setShowScanSheet(false) },
    )
  }

  selectedPlatformSheet?.let { info ->
    PlatformDetailDialog(
      platform = info,
      onPasteSample = { hint -> viewModel.updateLinkInput(hint) },
      onDismiss = { viewModel.selectPlatformSheet(null) },
    )
  }

  val currentDownload = downloadState
  if (currentDownload is DownloadState.ChoosingCandidate) {
    CandidatePickerDialog(
      resolution = currentDownload.resolution,
      onSelectCandidate = { candidate ->
        viewModel.executeCandidateDownload(
          candidate = candidate,
          title = currentDownload.resolution.title,
          platform = currentDownload.resolution.platform,
          sourceUrl = currentDownload.resolution.finalUrl,
        )
      },
      onDismiss = viewModel::dismissDownloadState,
    )
  }

  previewItem?.let { item ->
    MediaPreviewDialog(
      item = item,
      onToggleFavorite = { viewModel.toggleFavorite(item.id) },
      onExport = { viewModel.exportToDevice(item) },
      onShare = { shareMedia(item) },
      onDismiss = { viewModel.openPreview(null) },
    )
  }
}

private fun readClipboardText(context: Context): String? {
  val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return null
  val clip = cm.primaryClip ?: return null
  if (clip.itemCount <= 0) return null
  return clip.getItemAt(0).coerceToText(context)?.toString()
}
