package com.example

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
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
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.rounded.Bookmarks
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.DownloadPreset
import com.example.data.model.LinkLifecycleStatus
import com.example.data.model.SavedLinkEntity
import com.example.ui.DownloadState
import com.example.ui.LinkSaverViewModel
import com.example.ui.MainTab
import com.example.ui.MonoSaveViewModel
import com.example.ui.ToolRoute
import com.example.ui.components.MonoBottomNavBar
import com.example.ui.screens.AllPlatformsSheet
import com.example.ui.screens.AllQuickActionsSheet
import com.example.ui.screens.BulkMoveCollectionDialog
import com.example.ui.screens.BulkReadingStatusDialog
import com.example.ui.screens.BulkTagDialog
import com.example.ui.screens.CollectionsManagerSheet
import com.example.ui.screens.DiagnosticsScreen
import com.example.ui.screens.DuplicateLinkDialog
import com.example.ui.screens.ExtractAudioDialog
import com.example.ui.screens.FavoritesScreen
import com.example.ui.screens.FormatStreamDialog
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.LinkDetailAndEditSheet
import com.example.ui.screens.LinksScreen
import com.example.ui.screens.MediaPreviewDialog
import com.example.ui.screens.MoreToolsHubScreen
import com.example.ui.screens.PlatformDetailDialog
import com.example.ui.screens.ScanExtractorSheet
import com.example.ui.screens.SearchModalSheet
import com.example.ui.screens.SettingsModalSheet
import com.example.ui.screens.ShareIntakeDialog
import com.example.ui.screens.TypeLinkDialog
import com.example.ui.screens.UrlResolverScreen
import com.example.ui.theme.MonoBlack
import com.example.ui.theme.MonoCard
import com.example.ui.theme.MonoCardElevated
import com.example.ui.theme.MonoMuted
import com.example.ui.theme.MonoSaveTheme
import com.example.ui.theme.MonoWhite
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
  private val viewModel: MonoSaveViewModel by viewModels()
  private val linkSaverViewModel: LinkSaverViewModel by viewModels()

  override fun onCreate(savedInstanceState: Bundle?) {
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.dark(AndroidColor.BLACK),
      navigationBarStyle = SystemBarStyle.dark(AndroidColor.BLACK),
    )
    super.onCreate(savedInstanceState)
    handleShareIntent(intent)
    setContent {
      MonoSaveTheme {
        MonoSaveApp(viewModel = viewModel, linkViewModel = linkSaverViewModel)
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
fun MonoSaveApp(
  viewModel: MonoSaveViewModel,
  linkViewModel: LinkSaverViewModel,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val snackbarHostState = remember { SnackbarHostState() }
  var showExtractAudioDialog by remember { mutableStateOf(false) }
  var showBulkMoveDialog by remember { mutableStateOf(false) }
  var showBulkTagDialog by remember { mutableStateOf(false) }
  var showBulkStatusDialog by remember { mutableStateOf(false) }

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
  val pendingSharedUrl by viewModel.pendingSharedUrl.collectAsStateWithLifecycle()

  val resolverState by viewModel.resolverState.collectAsStateWithLifecycle()
  val diagnosticsState by viewModel.diagnosticsState.collectAsStateWithLifecycle()

  // Link Saver state
  val quickLinkInput by linkViewModel.quickLinkInput.collectAsStateWithLifecycle()
  val isSavingLink by linkViewModel.isSaving.collectAsStateWithLifecycle()
  val saveLinkError by linkViewModel.saveError.collectAsStateWithLifecycle()
  val allSavedLinks by linkViewModel.allLinks.collectAsStateWithLifecycle()
  val filteredLinks by linkViewModel.filteredLinks.collectAsStateWithLifecycle()
  val favoriteLinks by linkViewModel.favoriteLinks.collectAsStateWithLifecycle()
  val collections by linkViewModel.collections.collectAsStateWithLifecycle()
  val linkFilterState by linkViewModel.filterState.collectAsStateWithLifecycle()
  val availableDomains by linkViewModel.availableDomains.collectAsStateWithLifecycle()
  val availableCategories by linkViewModel.availableCategories.collectAsStateWithLifecycle()
  val availableTags by linkViewModel.availableTags.collectAsStateWithLifecycle()
  val selectedLinkIds by linkViewModel.selectedLinkIds.collectAsStateWithLifecycle()
  val editingLink by linkViewModel.editingLink.collectAsStateWithLifecycle()
  val duplicatePrompt by linkViewModel.duplicatePrompt.collectAsStateWithLifecycle()
  val showCollectionsManager by linkViewModel.showCollectionsManager.collectAsStateWithLifecycle()
  val healthScanState by linkViewModel.healthScanState.collectAsStateWithLifecycle()

  LaunchedEffect(Unit) {
    launch {
      viewModel.messages.collect { msg -> snackbarHostState.showSnackbar(msg) }
    }
    launch {
      linkViewModel.messages.collect { msg -> snackbarHostState.showSnackbar(msg) }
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

  val openLinkInBrowser: (SavedLinkEntity) -> Unit = { link ->
    linkViewModel.markOpened(link)
    runCatching {
      context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link.url)))
    }.onFailure {
      scope.launch { snackbarHostState.showSnackbar("No browser available to open link") }
    }
  }

  val copyLinkUrl: (SavedLinkEntity) -> Unit = { link ->
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cm?.setPrimaryClip(ClipData.newPlainText(link.title, link.url))
    scope.launch { snackbarHostState.showSnackbar("Copied URL") }
  }

  val shareLinkUrl: (SavedLinkEntity) -> Unit = { link ->
    val intent =
      Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, link.title)
        putExtra(Intent.EXTRA_TEXT, link.url)
      }
    context.startActivity(Intent.createChooser(intent, "Share ${link.title}"))
  }

  val pasteFromClipboard: () -> Unit = {
    val clip = readClipboardText(context)
    if (!clip.isNullOrBlank()) {
      val urls = viewModel.extractUrlsFromScannedText(clip)
      viewModel.updateLinkInput(urls.firstOrNull() ?: clip.trim())
    }
  }

  val pasteIntoLinkSaver: () -> Unit = {
    val clip = readClipboardText(context)
    if (!clip.isNullOrBlank()) {
      val urls = viewModel.extractUrlsFromScannedText(clip)
      linkViewModel.updateQuickLinkInput(urls.firstOrNull() ?: clip.trim())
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
            onResolve = viewModel::runUrlInspector,
            onDownloadStream = viewModel::sendInspectedStreamToDownload,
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
                      Triple(MainTab.LINKS, "Links", Icons.Rounded.Bookmarks to Icons.Outlined.Bookmarks),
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
                      onDownloadClick = { viewModel.startDownloadFromInput() },
                      onSaveLinkClick = {
                        if (linkInput.isBlank()) {
                          viewModel.selectTab(MainTab.LINKS)
                        } else {
                          linkViewModel.saveLink(rawUrl = linkInput)
                          viewModel.selectTab(MainTab.LINKS)
                        }
                      },
                      onCancelDownload = viewModel::cancelActiveDownload,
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
                  MainTab.LINKS -> {
                    LinksScreen(
                      quickInput = quickLinkInput,
                      isSaving = isSavingLink,
                      saveError = saveLinkError,
                      links = filteredLinks,
                      collections = collections,
                      filterState = linkFilterState,
                      availableDomains = availableDomains,
                      availableCategories = availableCategories,
                      availableTags = availableTags,
                      selectedIds = selectedLinkIds,
                      healthScan = healthScanState,
                      monochromeThumbnails = settings.monochromeThumbnails,
                      onQuickInputChange = linkViewModel::updateQuickLinkInput,
                      onPasteUrl = pasteIntoLinkSaver,
                      onSaveLinkClick = { linkViewModel.saveLink() },
                      onDismissError = linkViewModel::dismissSaveError,
                      onQueryChange = linkViewModel::setSearchQuery,
                      onSmartViewSelected = linkViewModel::setSmartView,
                      onSortSelected = linkViewModel::setSortOption,
                      onDateFilterSelected = linkViewModel::setDateFilter,
                      onDomainFilterSelected = linkViewModel::setDomainFilter,
                      onCategoryFilterSelected = linkViewModel::setCategoryFilter,
                      onTagFilterSelected = linkViewModel::setTagFilter,
                      onCollectionSelected = linkViewModel::setCollectionFilter,
                      onClearFilters = linkViewModel::clearAllFilters,
                      onOpenCollectionsManager = { linkViewModel.setShowCollectionsManager(true) },
                      onRunBrokenLinkScan = linkViewModel::runBrokenLinkScan,
                      onEmptyTrash = linkViewModel::emptyTrash,
                      onToggleSelect = linkViewModel::toggleSelection,
                      onSelectAllVisible = linkViewModel::selectAllVisible,
                      onClearSelection = linkViewModel::clearSelection,
                      onBulkFavorite = { linkViewModel.bulkFavorite(true) },
                      onBulkMoveCollection = { showBulkMoveDialog = true },
                      onBulkAddTag = { showBulkTagDialog = true },
                      onBulkReadingStatus = { showBulkStatusDialog = true },
                      onBulkArchiveOrRestore = {
                        if (linkFilterState.smartView == com.example.data.model.LinkSmartView.ARCHIVE ||
                          linkFilterState.smartView == com.example.data.model.LinkSmartView.TRASH
                        ) {
                          linkViewModel.bulkRestore()
                        } else {
                          linkViewModel.bulkArchive()
                        }
                      },
                      onBulkTrashOrDelete = linkViewModel::bulkTrashOrDelete,
                      onOpenCard = linkViewModel::openEditor,
                      onOpenInBrowser = openLinkInBrowser,
                      onCopyUrl = copyLinkUrl,
                      onShareUrl = shareLinkUrl,
                      onToggleFavorite = { linkViewModel.toggleFavorite(it.id) },
                      onCycleReadingStatus = linkViewModel::cycleReadingStatus,
                      onCheckSingleLink = linkViewModel::checkSingleLink,
                      onRefreshPreview = linkViewModel::refreshLinkPreview,
                      onDownloadMediaFromLink = { link ->
                        viewModel.updateLinkInput(link.url)
                        viewModel.selectTab(MainTab.HOME)
                        viewModel.startDownloadFromInput()
                      },
                      onArchiveLink = linkViewModel::archiveLink,
                      onRestoreLink = linkViewModel::restoreLink,
                      onTrashLink = linkViewModel::moveToTrash,
                      onDeleteForever = linkViewModel::deletePermanently,
                      onMoveManual = linkViewModel::moveLinkManually,
                    )
                  }
                  MainTab.FAVORITES -> {
                    FavoritesScreen(
                      favorites = favoriteSaves,
                      favoriteLinks = favoriteLinks,
                      monochromeThumbnails = settings.monochromeThumbnails,
                      onOpenSearch = { viewModel.setShowSearch(true) },
                      onOpenItem = viewModel::openPreview,
                      onToggleFavorite = viewModel::toggleFavorite,
                      onExportItem = viewModel::exportToDevice,
                      onShareItem = shareMedia,
                      onDeleteItem = viewModel::deleteItem,
                      onOpenLink = linkViewModel::openEditor,
                      onToggleLinkFavorite = linkViewModel::toggleFavorite,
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
                      onExtractAudio = { showExtractAudioDialog = true },
                      onOpenTool = viewModel::openTool,
                      onOpenScan = { viewModel.setShowScanSheet(true) },
                      onOpenAllPlatforms = { viewModel.setShowAllPlatforms(true) },
                      onOpenSettings = { viewModel.setShowSettings(true) },
                      onOpenLinkSaver = { viewModel.selectTab(MainTab.LINKS) },
                      onRunBrokenLinkScan = {
                        viewModel.selectTab(MainTab.LINKS)
                        linkViewModel.runBrokenLinkScan()
                      },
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
    val q = searchQuery.trim().lowercase()
    val matchingLinks =
      if (q.isEmpty()) allSavedLinks.filter { it.resolvedLifecycleStatus() != LinkLifecycleStatus.TRASHED }.take(15)
      else {
        allSavedLinks.filter {
          it.resolvedLifecycleStatus() != LinkLifecycleStatus.TRASHED &&
            (it.title.lowercase().contains(q) ||
              it.url.lowercase().contains(q) ||
              it.description.lowercase().contains(q) ||
              it.notes.lowercase().contains(q) ||
              it.tagsCsv.lowercase().contains(q))
        }
      }
    SearchModalSheet(
      query = searchQuery,
      results = searchResults,
      linkResults = matchingLinks,
      monochromeThumbnails = settings.monochromeThumbnails,
      onQueryChange = viewModel::updateSearchQuery,
      onDismiss = { viewModel.setShowSearch(false) },
      onOpenItem = viewModel::openPreview,
      onToggleFavorite = viewModel::toggleFavorite,
      onExportItem = viewModel::exportToDevice,
      onShareItem = shareMedia,
      onDeleteItem = viewModel::deleteItem,
      onOpenSavedLink = { link -> linkViewModel.openEditor(link) },
    )
  }

  if (showSettings) {
    SettingsModalSheet(
      settings = settings,
      onSelectPreset = viewModel::saveDefaultPreset,
      onToggleAskFormat = viewModel::toggleAskFormatBeforeDownload,
      onToggleMonoThumbnails = viewModel::toggleMonochromeThumbnails,
      onToggleAutoClipboard = viewModel::toggleAutoCheckClipboard,
      onSaveCustomEndpoint = viewModel::saveCustomEndpointUrl,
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
      onExtractAudio = { showExtractAudioDialog = true },
      onOpenTool = viewModel::openTool,
      onDismiss = { viewModel.setShowAllQuickActions(false) },
    )
  }

  if (showTypeLinkDialog) {
    TypeLinkDialog(
      initialUrl = linkInput,
      onConfirm = { typed ->
        viewModel.updateLinkInput(typed)
        viewModel.startDownloadFromInput()
      },
      onDismiss = { viewModel.setShowTypeLinkDialog(false) },
    )
  }

  if (showExtractAudioDialog) {
    ExtractAudioDialog(
      initialUrl = linkInput,
      onConfirm = { typed ->
        viewModel.updateLinkInput(typed)
        viewModel.selectTab(MainTab.HOME)
        viewModel.executeDownload(typed, DownloadPreset.AUDIO_ONLY)
      },
      onDismiss = { showExtractAudioDialog = false },
    )
  }

  if (showScanSheet) {
    var initialScanSnippet by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
      initialScanSnippet = readClipboardText(context).orEmpty()
    }
    ScanExtractorSheet(
      initialSnippet = initialScanSnippet,
      extractUrls = viewModel::extractUrlsFromScannedText,
      onPickUrl = { chosen ->
        viewModel.updateLinkInput(chosen)
        viewModel.startDownloadFromInput()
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
  if (currentDownload is DownloadState.ChoosingStream) {
    FormatStreamDialog(
      info = currentDownload.info,
      onSelectStream = { stream ->
        viewModel.executeDownload(
          rawUrl = currentDownload.info.resolvedUrl,
          preset = settings.defaultPreset,
          explicitStream = stream,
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

  // Link Saver Modals & Share Intake
  pendingSharedUrl?.let { sharedUrl ->
    ShareIntakeDialog(
      sharedUrl = sharedUrl,
      onSaveLink = {
        viewModel.dismissSharedUrlPrompt()
        linkViewModel.saveLink(rawUrl = sharedUrl)
        viewModel.selectTab(MainTab.LINKS)
      },
      onDownloadMedia = {
        viewModel.dismissSharedUrlPrompt()
        viewModel.updateLinkInput(sharedUrl)
        viewModel.selectTab(MainTab.HOME)
        viewModel.startDownloadFromInput()
      },
      onBoth = {
        viewModel.dismissSharedUrlPrompt()
        linkViewModel.saveLink(rawUrl = sharedUrl)
        viewModel.updateLinkInput(sharedUrl)
        viewModel.selectTab(MainTab.HOME)
        viewModel.startDownloadFromInput()
      },
      onDismiss = viewModel::dismissSharedUrlPrompt,
    )
  }

  duplicatePrompt?.let { prompt ->
    DuplicateLinkDialog(
      prompt = prompt,
      onOpenExisting = linkViewModel::openDuplicateExistingForEdit,
      onSaveCopyAnyway = linkViewModel::saveDuplicateCopyAnyway,
      onDismiss = linkViewModel::dismissDuplicatePrompt,
    )
  }

  editingLink?.let { link ->
    LinkDetailAndEditSheet(
      link = link,
      collections = collections,
      existingTags = availableTags,
      onSaveEdits = { title, desc, notes, cat, colId, tags, status ->
        linkViewModel.saveEditedLink(link, title, desc, notes, cat, colId, tags, status)
      },
      onToggleFavorite = { linkViewModel.toggleFavorite(link.id) },
      onRefreshPreview = { linkViewModel.refreshLinkPreview(link) },
      onCheckHealth = { linkViewModel.checkSingleLink(link) },
      onOpenInBrowser = { openLinkInBrowser(link) },
      onCopyUrl = { copyLinkUrl(link) },
      onShareUrl = { shareLinkUrl(link) },
      onDownloadMedia = {
        viewModel.updateLinkInput(link.url)
        viewModel.selectTab(MainTab.HOME)
        viewModel.startDownloadFromInput()
      },
      onArchiveOrRestore = {
        if (link.resolvedLifecycleStatus() == LinkLifecycleStatus.ACTIVE) {
          linkViewModel.archiveLink(link)
        } else {
          linkViewModel.restoreLink(link)
        }
      },
      onTrashOrDelete = {
        if (link.resolvedLifecycleStatus() == LinkLifecycleStatus.TRASHED) {
          linkViewModel.deletePermanently(link)
        } else {
          linkViewModel.moveToTrash(link)
        }
      },
      onDismiss = { linkViewModel.openEditor(null) },
    )
  }

  if (showCollectionsManager) {
    CollectionsManagerSheet(
      collections = collections,
      onCreateCollection = linkViewModel::createCollection,
      onDeleteCollection = linkViewModel::deleteCollection,
      onSelectCollection = { colId -> linkViewModel.setCollectionFilter(colId) },
      onDismiss = { linkViewModel.setShowCollectionsManager(false) },
    )
  }

  if (showBulkMoveDialog) {
    BulkMoveCollectionDialog(
      collections = collections,
      onSelectCollection = linkViewModel::bulkAssignCollection,
      onDismiss = { showBulkMoveDialog = false },
    )
  }

  if (showBulkTagDialog) {
    BulkTagDialog(
      onConfirm = linkViewModel::bulkAddTag,
      onDismiss = { showBulkTagDialog = false },
    )
  }

  if (showBulkStatusDialog) {
    BulkReadingStatusDialog(
      onSelectStatus = linkViewModel::bulkSetReadingStatus,
      onDismiss = { showBulkStatusDialog = false },
    )
  }
}

private fun readClipboardText(context: Context): String? {
  val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return null
  val clip = cm.primaryClip ?: return null
  if (clip.itemCount <= 0) return null
  return clip.getItemAt(0).coerceToText(context)?.toString()
}
