package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Label
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.rememberAsyncImagePainter
import com.example.data.model.LinkCollectionEntity
import com.example.data.model.LinkDateFilter
import com.example.data.model.LinkHealthStatus
import com.example.data.model.LinkLifecycleStatus
import com.example.data.model.LinkSmartView
import com.example.data.model.LinkSortOption
import com.example.data.model.ReadingStatus
import com.example.data.model.SavedLinkEntity
import com.example.ui.HealthScanState
import com.example.ui.LinkFilterState
import com.example.ui.components.MonoCircleIconButton
import com.example.ui.theme.MonoActionButton
import com.example.ui.theme.MonoBlack
import com.example.ui.theme.MonoBorder
import com.example.ui.theme.MonoCard
import com.example.ui.theme.MonoCardElevated
import com.example.ui.theme.MonoError
import com.example.ui.theme.MonoMuted
import com.example.ui.theme.MonoOffWhite
import com.example.ui.theme.MonoSuccess
import com.example.ui.theme.MonoWhite

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LinksScreen(
  quickInput: String,
  isSaving: Boolean,
  saveError: String?,
  links: List<SavedLinkEntity>,
  collections: List<LinkCollectionEntity>,
  filterState: LinkFilterState,
  availableDomains: List<String>,
  availableCategories: List<String>,
  availableTags: List<String>,
  selectedIds: Set<Long>,
  healthScan: HealthScanState,
  monochromeThumbnails: Boolean,
  onQuickInputChange: (String) -> Unit,
  onPasteUrl: () -> Unit,
  onSaveLinkClick: () -> Unit,
  onDismissError: () -> Unit,
  onQueryChange: (String) -> Unit,
  onSmartViewSelected: (LinkSmartView) -> Unit,
  onSortSelected: (LinkSortOption) -> Unit,
  onDateFilterSelected: (LinkDateFilter) -> Unit,
  onDomainFilterSelected: (String?) -> Unit,
  onCategoryFilterSelected: (String?) -> Unit,
  onTagFilterSelected: (String?) -> Unit,
  onCollectionSelected: (Long?) -> Unit,
  onClearFilters: () -> Unit,
  onOpenCollectionsManager: () -> Unit,
  onRunBrokenLinkScan: () -> Unit,
  onEmptyTrash: () -> Unit,
  onToggleSelect: (Long) -> Unit,
  onSelectAllVisible: () -> Unit,
  onClearSelection: () -> Unit,
  onBulkFavorite: () -> Unit,
  onBulkMoveCollection: () -> Unit,
  onBulkAddTag: () -> Unit,
  onBulkReadingStatus: () -> Unit,
  onBulkArchiveOrRestore: () -> Unit,
  onBulkTrashOrDelete: () -> Unit,
  onOpenCard: (SavedLinkEntity) -> Unit,
  onOpenInBrowser: (SavedLinkEntity) -> Unit,
  onCopyUrl: (SavedLinkEntity) -> Unit,
  onShareUrl: (SavedLinkEntity) -> Unit,
  onToggleFavorite: (SavedLinkEntity) -> Unit,
  onCycleReadingStatus: (SavedLinkEntity) -> Unit,
  onCheckSingleLink: (SavedLinkEntity) -> Unit,
  onRefreshPreview: (SavedLinkEntity) -> Unit,
  onDownloadMediaFromLink: (SavedLinkEntity) -> Unit,
  onArchiveLink: (SavedLinkEntity) -> Unit,
  onRestoreLink: (SavedLinkEntity) -> Unit,
  onTrashLink: (SavedLinkEntity) -> Unit,
  onDeleteForever: (SavedLinkEntity) -> Unit,
  onMoveManual: (SavedLinkEntity, Boolean) -> Unit,
) {
  val selectionMode = selectedIds.isNotEmpty()
  var showAdvancedFilters by remember { mutableStateOf(false) }
  var sortMenuExpanded by remember { mutableStateOf(false) }
  val hasExtraFilters =
    filterState.domainFilter != null ||
      filterState.categoryFilter != null ||
      filterState.tagFilter != null ||
      filterState.dateFilter != LinkDateFilter.ALL

  val collectionMap = remember(collections) { collections.associateBy { it.id } }

  Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 680.dp),
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 112.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // Header
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Link Saver", style = MaterialTheme.typography.headlineLarge, color = MonoWhite)
            Text(
              text = "${links.size} links • ${collections.size} folders",
              style = MaterialTheme.typography.bodyMedium,
              color = MonoMuted,
            )
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MonoCircleIconButton(
              icon = Icons.Rounded.NetworkCheck,
              contentDescription = "Check broken links",
              onClick = onRunBrokenLinkScan,
              modifier = Modifier.testTag("links_health_scan_button"),
            )
            MonoCircleIconButton(
              icon = Icons.Outlined.CreateNewFolder,
              contentDescription = "Manage collections",
              onClick = onOpenCollectionsManager,
              modifier = Modifier.testTag("links_collections_button"),
            )
            MonoCircleIconButton(
              icon = Icons.Rounded.CheckBox,
              contentDescription = "Select links",
              onClick = {
                if (selectionMode) onClearSelection()
                else links.firstOrNull()?.let { onToggleSelect(it.id) }
              },
              modifier = Modifier.testTag("links_batch_button"),
            )
          }
        }
      }

      // Quick Save Card
      item {
        QuickSaveLinkCard(
          input = quickInput,
          isSaving = isSaving,
          errorText = saveError,
          onInputChange = onQuickInputChange,
          onPasteClick = onPasteUrl,
          onSaveClick = onSaveLinkClick,
          onDismissError = onDismissError,
        )
      }

      // Broken link scan progress
      if (healthScan.isScanning) {
        item {
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = MonoCard,
            border = BorderStroke(1.dp, MonoBorder),
          ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Text(
                text = "Checking links: ${healthScan.checkedCount}/${healthScan.totalCount} (${healthScan.brokenCount} broken)",
                style = MaterialTheme.typography.bodyMedium,
                color = MonoOffWhite,
              )
              LinearProgressIndicator(
                progress = {
                  if (healthScan.totalCount > 0) healthScan.checkedCount.toFloat() / healthScan.totalCount else 0f
                },
                modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                color = MonoWhite,
                trackColor = MonoCardElevated,
              )
            }
          }
        }
      }

      // Bulk Actions Bar
      if (selectionMode) {
        item {
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = MonoCardElevated,
            border = BorderStroke(1.dp, MonoWhite),
          ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  IconButton(onClick = onClearSelection) {
                    Icon(Icons.Rounded.Close, contentDescription = "Cancel selection", tint = MonoWhite)
                  }
                  Text("${selectedIds.size} selected", style = MaterialTheme.typography.titleMedium, color = MonoWhite)
                }
                IconButton(onClick = onSelectAllVisible) {
                  Icon(Icons.Rounded.SelectAll, contentDescription = "Select all visible", tint = MonoWhite)
                }
              }
              Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                BulkActionChip(Icons.Rounded.Star, "Favorite", onBulkFavorite)
                BulkActionChip(Icons.Outlined.Folder, "Collection", onBulkMoveCollection)
                BulkActionChip(Icons.Outlined.Label, "Tag", onBulkAddTag)
                BulkActionChip(Icons.Outlined.Edit, "Status", onBulkReadingStatus)
                BulkActionChip(
                  icon =
                    if (filterState.smartView == LinkSmartView.ARCHIVE || filterState.smartView == LinkSmartView.TRASH) {
                      Icons.Rounded.Unarchive
                    } else {
                      Icons.Outlined.Archive
                    },
                  label =
                    if (filterState.smartView == LinkSmartView.ARCHIVE || filterState.smartView == LinkSmartView.TRASH) {
                      "Restore"
                    } else {
                      "Archive"
                    },
                  onClick = onBulkArchiveOrRestore,
                )
                BulkActionChip(
                  icon = Icons.Rounded.DeleteOutline,
                  label = if (filterState.smartView == LinkSmartView.TRASH) "Delete" else "Trash",
                  isDestructive = true,
                  onClick = onBulkTrashOrDelete,
                )
              }
            }
          }
        }
      }

      // Smart Search + Sort + Filter Toggles
      item {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            OutlinedTextField(
              value = filterState.query,
              onValueChange = onQueryChange,
              placeholder = { Text("Search titles, URLs, notes, tags…", maxLines = 1, overflow = TextOverflow.Ellipsis) },
              leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = MonoMuted) },
              trailingIcon = {
                if (filterState.query.isNotEmpty()) {
                  IconButton(onClick = { onQueryChange("") }) {
                    Icon(Icons.Rounded.Close, contentDescription = "Clear search", tint = MonoMuted)
                  }
                }
              },
              singleLine = true,
              colors = monoTextFieldColors(),
              shape = RoundedCornerShape(18.dp),
              modifier = Modifier.weight(1f).testTag("links_search_input"),
            )
            Box {
              Surface(
                modifier = Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).clickable { sortMenuExpanded = true },
                shape = RoundedCornerShape(16.dp),
                color = MonoCard,
                border = BorderStroke(1.dp, MonoBorder),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(Icons.Rounded.Sort, contentDescription = "Sort links", tint = MonoWhite)
                }
              }
              DropdownMenu(
                expanded = sortMenuExpanded,
                onDismissRequest = { sortMenuExpanded = false },
                containerColor = MonoCardElevated,
              ) {
                LinkSortOption.entries.forEach { opt ->
                  DropdownMenuItem(
                    text = {
                      Text(
                        text = if (opt == filterState.sortOption) "• ${opt.label}" else opt.label,
                        color = if (opt == filterState.sortOption) MonoWhite else MonoOffWhite,
                        fontWeight = if (opt == filterState.sortOption) FontWeight.SemiBold else FontWeight.Normal,
                      )
                    },
                    onClick = {
                      sortMenuExpanded = false
                      onSortSelected(opt)
                    },
                  )
                }
              }
            }
            Surface(
              modifier =
                Modifier
                  .size(52.dp)
                  .clip(RoundedCornerShape(16.dp))
                  .clickable { showAdvancedFilters = !showAdvancedFilters },
              shape = RoundedCornerShape(16.dp),
              color = if (showAdvancedFilters || hasExtraFilters) MonoWhite else MonoCard,
              border = BorderStroke(1.dp, if (showAdvancedFilters || hasExtraFilters) MonoWhite else MonoBorder),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  Icons.Rounded.FilterList,
                  contentDescription = "Smart filters",
                  tint = if (showAdvancedFilters || hasExtraFilters) MonoBlack else MonoWhite,
                )
              }
            }
          }

          AnimatedVisibility(visible = showAdvancedFilters) {
            Surface(
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(18.dp),
              color = MonoCard,
              border = BorderStroke(1.dp, MonoBorder),
            ) {
              Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text("Smart Filters (${filterState.sortOption.label})", style = MaterialTheme.typography.labelLarge, color = MonoWhite)
                  if (hasExtraFilters || filterState.collectionId != null || filterState.query.isNotEmpty()) {
                    Text(
                      text = "Reset",
                      style = MaterialTheme.typography.labelLarge,
                      color = MonoOffWhite,
                      modifier = Modifier.clickable(onClick = onClearFilters).padding(4.dp),
                    )
                  }
                }

                // Date filter
                FilterPillGroup(
                  label = "Date",
                  options = LinkDateFilter.entries.map { it.label to (it == filterState.dateFilter) },
                  onClick = { idx -> onDateFilterSelected(LinkDateFilter.entries[idx]) },
                )

                // Domain filter
                if (availableDomains.isNotEmpty()) {
                  FilterPillGroup(
                    label = "Domain",
                    options = listOf("All Domains" to (filterState.domainFilter == null)) + availableDomains.map { it to (it == filterState.domainFilter) },
                    onClick = { idx ->
                      onDomainFilterSelected(if (idx == 0) null else availableDomains[idx - 1])
                    },
                  )
                }

                // Category filter
                if (availableCategories.isNotEmpty()) {
                  FilterPillGroup(
                    label = "Category",
                    options = listOf("All Categories" to (filterState.categoryFilter == null)) + availableCategories.map { it to (it == filterState.categoryFilter) },
                    onClick = { idx ->
                      onCategoryFilterSelected(if (idx == 0) null else availableCategories[idx - 1])
                    },
                  )
                }

                // Tag filter
                if (availableTags.isNotEmpty()) {
                  FilterPillGroup(
                    label = "Tag",
                    options = listOf("All Tags" to (filterState.tagFilter == null)) + availableTags.map { "#$it" to (it == filterState.tagFilter) },
                    onClick = { idx ->
                      onTagFilterSelected(if (idx == 0) null else availableTags[idx - 1])
                    },
                  )
                }
              }
            }
          }
        }
      }

      // Smart Views strip
      item {
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          LinkSmartView.entries.forEach { view ->
            val selected = view == filterState.smartView
            Surface(
              modifier =
                Modifier
                  .clip(RoundedCornerShape(20.dp))
                  .clickable { onSmartViewSelected(view) }
                  .testTag("link_view_${view.name.lowercase()}"),
              shape = RoundedCornerShape(20.dp),
              color = if (selected) MonoWhite else MonoCard,
              border = BorderStroke(1.dp, if (selected) MonoWhite else MonoBorder),
            ) {
              Text(
                text = view.label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) MonoBlack else MonoMuted,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
              )
            }
          }
        }
      }

      // Collections / Nested folders strip
      item {
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          val allSelected = filterState.collectionId == null
          Surface(
            modifier = Modifier.clip(RoundedCornerShape(16.dp)).clickable { onCollectionSelected(null) },
            shape = RoundedCornerShape(16.dp),
            color = if (allSelected) MonoCardElevated else MonoCard,
            border = BorderStroke(1.dp, if (allSelected) MonoWhite else MonoBorder),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(Icons.Outlined.Folder, contentDescription = null, tint = MonoWhite, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("All Folders", style = MaterialTheme.typography.labelMedium, color = MonoWhite)
            }
          }

          collections.forEach { col ->
            val selected = filterState.collectionId == col.id
            val label = buildCollectionBreadcrumb(col, collectionMap)
            Surface(
              modifier = Modifier.clip(RoundedCornerShape(16.dp)).clickable { onCollectionSelected(col.id) },
              shape = RoundedCornerShape(16.dp),
              color = if (selected) MonoWhite else MonoCard,
              border = BorderStroke(1.dp, if (selected) MonoWhite else MonoBorder),
            ) {
              Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) MonoBlack else MonoOffWhite,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
              )
            }
          }

          Surface(
            modifier = Modifier.clip(RoundedCornerShape(16.dp)).clickable(onClick = onOpenCollectionsManager),
            shape = RoundedCornerShape(16.dp),
            color = MonoCard,
            border = BorderStroke(1.dp, MonoBorder),
          ) {
            Text(
              text = "+ Manage Folders",
              style = MaterialTheme.typography.labelMedium,
              color = MonoMuted,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            )
          }
        }
      }

      if (filterState.smartView == LinkSmartView.TRASH && links.isNotEmpty()) {
        item {
          Surface(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onEmptyTrash),
            shape = RoundedCornerShape(14.dp),
            color = MonoCardElevated,
            border = BorderStroke(1.dp, MonoError.copy(alpha = 0.6f)),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
              horizontalArrangement = Arrangement.Center,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = MonoError, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(8.dp))
              Text("Empty Trash Permanently", style = MaterialTheme.typography.labelLarge, color = MonoError)
            }
          }
        }
      }

      if (links.isEmpty()) {
        item {
          Surface(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            shape = RoundedCornerShape(20.dp),
            color = MonoCard,
            border = BorderStroke(1.dp, MonoBorder),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(28.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              Icon(Icons.Outlined.BookmarkBorder, contentDescription = null, tint = MonoMuted, modifier = Modifier.size(34.dp))
              Spacer(modifier = Modifier.height(10.dp))
              Text("No links in ${filterState.smartView.label}", style = MaterialTheme.typography.titleMedium, color = MonoWhite)
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = "Paste or share any URL from your browser, YouTube, Reddit, or GitHub to auto-fetch previews and organize it here.",
                style = MaterialTheme.typography.bodyMedium,
                color = MonoMuted,
                textAlign = TextAlign.Center,
              )
            }
          }
        }
      } else {
        itemsIndexed(links, key = { _, item -> item.id }) { idx, link ->
          SavedLinkCard(
            link = link,
            collectionLabel = link.collectionId?.let { collectionMap[it]?.let { c -> buildCollectionBreadcrumb(c, collectionMap) } },
            isSelected = link.id in selectedIds,
            selectionMode = selectionMode,
            showManualControls = filterState.sortOption == LinkSortOption.MANUAL,
            canMoveUp = idx > 0,
            canMoveDown = idx < links.lastIndex,
            monochromeThumbnails = monochromeThumbnails,
            onClick = { if (selectionMode) onToggleSelect(link.id) else onOpenCard(link) },
            onOpenInBrowser = { onOpenInBrowser(link) },
            onCopyUrl = { onCopyUrl(link) },
            onShareUrl = { onShareUrl(link) },
            onToggleFavorite = { onToggleFavorite(link) },
            onCycleStatus = { onCycleReadingStatus(link) },
            onCheckLink = { onCheckSingleLink(link) },
            onRefreshPreview = { onRefreshPreview(link) },
            onDownloadMedia = { onDownloadMediaFromLink(link) },
            onArchive = { onArchiveLink(link) },
            onRestore = { onRestoreLink(link) },
            onTrash = { onTrashLink(link) },
            onDeleteForever = { onDeleteForever(link) },
            onMoveUp = { onMoveManual(link, true) },
            onMoveDown = { onMoveManual(link, false) },
          )
        }
      }
    }
  }
}

@Composable
private fun QuickSaveLinkCard(
  input: String,
  isSaving: Boolean,
  errorText: String?,
  onInputChange: (String) -> Unit,
  onPasteClick: () -> Unit,
  onSaveClick: () -> Unit,
  onDismissError: () -> Unit,
) {
  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(22.dp),
    color = MonoCard,
    border = BorderStroke(1.dp, MonoBorder),
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(Icons.Rounded.Link, contentDescription = null, tint = MonoOffWhite, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(10.dp))
        Box(modifier = Modifier.weight(1f)) {
          if (input.isEmpty()) {
            Text("Save article, repo, video, or website URL…", style = MaterialTheme.typography.bodyMedium, color = MonoMuted)
          }
          BasicTextField(
            value = input,
            onValueChange = onInputChange,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = MonoWhite),
            cursorBrush = SolidColor(MonoWhite),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onSaveClick() }),
            modifier = Modifier.fillMaxWidth().testTag("quick_save_link_input"),
          )
        }
        if (input.isNotEmpty()) {
          IconButton(onClick = { onInputChange("") }, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = MonoMuted, modifier = Modifier.size(18.dp))
          }
        } else {
          IconButton(onClick = onPasteClick, modifier = Modifier.size(34.dp)) {
            Icon(Icons.Rounded.ContentPaste, contentDescription = "Paste URL", tint = MonoOffWhite, modifier = Modifier.size(18.dp))
          }
        }
      }
      Spacer(modifier = Modifier.height(10.dp))
      Surface(
        modifier =
          Modifier
            .fillMaxWidth()
            .height(46.dp)
            .clip(RoundedCornerShape(23.dp))
            .clickable(enabled = !isSaving, onClick = onSaveClick)
            .testTag("quick_save_link_button"),
        shape = RoundedCornerShape(23.dp),
        color = MonoActionButton,
      ) {
        Row(
          modifier = Modifier.fillMaxSize(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center,
        ) {
          if (isSaving) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = MonoWhite, strokeWidth = 2.dp)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Fetching Preview & Saving…", style = MaterialTheme.typography.titleMedium, color = MonoWhite)
          } else {
            Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, tint = MonoWhite, modifier = Modifier.size(19.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Save Link with Preview", style = MaterialTheme.typography.titleMedium, color = MonoWhite)
          }
        }
      }
      if (!errorText.isNullOrBlank()) {
        Spacer(modifier = Modifier.height(8.dp))
        Row(
          modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(MonoCardElevated).padding(horizontal = 12.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(errorText, color = MonoError, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
          IconButton(onClick = onDismissError, modifier = Modifier.size(24.dp)) {
            Icon(Icons.Rounded.Close, contentDescription = "Dismiss", tint = MonoMuted, modifier = Modifier.size(16.dp))
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SavedLinkCard(
  link: SavedLinkEntity,
  collectionLabel: String?,
  isSelected: Boolean,
  selectionMode: Boolean,
  showManualControls: Boolean,
  canMoveUp: Boolean,
  canMoveDown: Boolean,
  monochromeThumbnails: Boolean,
  onClick: () -> Unit,
  onOpenInBrowser: () -> Unit,
  onCopyUrl: () -> Unit,
  onShareUrl: () -> Unit,
  onToggleFavorite: () -> Unit,
  onCycleStatus: () -> Unit,
  onCheckLink: () -> Unit,
  onRefreshPreview: () -> Unit,
  onDownloadMedia: () -> Unit,
  onArchive: () -> Unit,
  onRestore: () -> Unit,
  onTrash: () -> Unit,
  onDeleteForever: () -> Unit,
  onMoveUp: () -> Unit,
  onMoveDown: () -> Unit,
) {
  var menuExpanded by remember { mutableStateOf(false) }
  val status = link.resolvedReadingStatus()
  val lifecycle = link.resolvedLifecycleStatus()
  val health = link.resolvedHealthStatus()
  val grayscale =
    remember(monochromeThumbnails) {
      if (monochromeThumbnails) ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }) else null
    }

  Surface(
    modifier =
      Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(20.dp))
        .clickable(onClick = onClick)
        .testTag("saved_link_card_${link.id}"),
    shape = RoundedCornerShape(20.dp),
    color = if (isSelected) MonoCardElevated else MonoCard,
    border = BorderStroke(1.dp, if (isSelected) MonoWhite else MonoBorder),
  ) {
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      // Top meta row: Favicon + Domain + Category + Status + Health
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          modifier = Modifier.weight(1f),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Box(
            modifier = Modifier.size(22.dp).clip(CircleShape).background(MonoCardElevated),
            contentAlignment = Alignment.Center,
          ) {
            if (!link.faviconUrl.isNullOrBlank()) {
              Image(
                painter = rememberAsyncImagePainter(link.faviconUrl),
                contentDescription = link.platformName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
              )
            } else {
              Icon(Icons.Outlined.Language, contentDescription = link.domain, tint = MonoMuted, modifier = Modifier.size(14.dp))
            }
          }
          Text(
            text = "${link.platformName} • ${link.domain}",
            style = MaterialTheme.typography.labelMedium,
            color = MonoOffWhite,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
          )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
          if (health == LinkHealthStatus.BROKEN) {
            Surface(shape = RoundedCornerShape(10.dp), color = MonoError.copy(alpha = 0.16f)) {
              Row(
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Icon(Icons.Rounded.BrokenImage, contentDescription = "Broken link", tint = MonoError, modifier = Modifier.size(12.dp))
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                  text = link.lastHttpCode?.let { "HTTP $it" } ?: "Broken",
                  style = MaterialTheme.typography.labelSmall,
                  color = MonoError,
                )
              }
            }
          }
          Surface(
            modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onCycleStatus),
            shape = RoundedCornerShape(12.dp),
            color = if (status == ReadingStatus.COMPLETED) MonoSuccess.copy(alpha = 0.18f) else MonoCardElevated,
            border = BorderStroke(1.dp, MonoBorder),
          ) {
            Text(
              text = status.label,
              style = MaterialTheme.typography.labelSmall,
              color = if (status == ReadingStatus.COMPLETED) MonoSuccess else MonoOffWhite,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
          }
        }
      }

      // Preview Row: Thumbnail + Title + Description
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
      ) {
        Box(
          modifier = Modifier.size(width = 96.dp, height = 72.dp).clip(RoundedCornerShape(14.dp)).background(MonoCardElevated),
          contentAlignment = Alignment.Center,
        ) {
          if (!link.thumbnailUrl.isNullOrBlank()) {
            Image(
              painter = rememberAsyncImagePainter(link.thumbnailUrl),
              contentDescription = link.title,
              contentScale = ContentScale.Crop,
              colorFilter = grayscale,
              modifier = Modifier.fillMaxSize(),
            )
          } else {
            Text(
              text = link.platformName.take(2).uppercase(),
              style = MaterialTheme.typography.titleMedium,
              color = MonoMuted,
            )
          }
        }

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            text = link.title,
            style = MaterialTheme.typography.titleMedium,
            color = MonoWhite,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = link.description.ifBlank { link.url },
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
            color = MonoMuted,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      // Personal Notes preview if attached
      if (link.notes.isNotBlank()) {
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(10.dp),
          color = MonoCardElevated,
        ) {
          Text(
            text = "Note: ${link.notes}",
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
            color = MonoOffWhite,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
          )
        }
      }

      // Category, Folder & Tags chips
      val tags = link.tagList()
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        MetaBadge(text = link.category)
        if (!collectionLabel.isNullOrBlank()) {
          MetaBadge(text = collectionLabel)
        }
        tags.forEach { tag ->
          MetaBadge(text = "#$tag")
        }
      }

      // Bottom action bar
      if (!selectionMode) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            SmallIconAction(Icons.AutoMirrored.Rounded.OpenInNew, "Open link", onOpenInBrowser)
            SmallIconAction(Icons.Outlined.ContentCopy, "Copy URL", onCopyUrl)
            SmallIconAction(Icons.Outlined.Edit, "Edit link", onClick)
            SmallIconAction(
              icon = if (link.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
              desc = "Favorite",
              tint = if (link.isFavorite) MonoWhite else MonoMuted,
              onClick = onToggleFavorite,
            )
            if (showManualControls) {
              if (canMoveUp) SmallIconAction(Icons.Rounded.ArrowUpward, "Move up", onMoveUp)
              if (canMoveDown) SmallIconAction(Icons.Rounded.ArrowDownward, "Move down", onMoveDown)
            }
          }

          Row(verticalAlignment = Alignment.CenterVertically) {
            if (link.openCount > 0) {
              Text(
                text = "${link.openCount} opens",
                style = MaterialTheme.typography.labelSmall,
                color = MonoMuted,
              )
              Spacer(modifier = Modifier.width(4.dp))
            }
            Box {
              IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Rounded.MoreVert, contentDescription = "More link options", tint = MonoMuted)
              }
              DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                containerColor = MonoCardElevated,
              ) {
                DropdownMenuItem(
                  text = { Text("Download Video / Audio", color = MonoWhite) },
                  leadingIcon = { Icon(Icons.Rounded.Download, contentDescription = null, tint = MonoWhite) },
                  onClick = {
                    menuExpanded = false
                    onDownloadMedia()
                  },
                )
                DropdownMenuItem(
                  text = { Text("Refresh Link Preview", color = MonoWhite) },
                  onClick = {
                    menuExpanded = false
                    onRefreshPreview()
                  },
                )
                DropdownMenuItem(
                  text = { Text("Check Link Health", color = MonoWhite) },
                  onClick = {
                    menuExpanded = false
                    onCheckLink()
                  },
                )
                DropdownMenuItem(
                  text = { Text("Share URL", color = MonoWhite) },
                  onClick = {
                    menuExpanded = false
                    onShareUrl()
                  },
                )
                if (lifecycle == LinkLifecycleStatus.ACTIVE) {
                  DropdownMenuItem(
                    text = { Text("Archive", color = MonoWhite) },
                    onClick = {
                      menuExpanded = false
                      onArchive()
                    },
                  )
                } else {
                  DropdownMenuItem(
                    text = { Text("Restore to Active", color = MonoWhite) },
                    onClick = {
                      menuExpanded = false
                      onRestore()
                    },
                  )
                }
                if (lifecycle == LinkLifecycleStatus.TRASHED) {
                  DropdownMenuItem(
                    text = { Text("Delete Permanently", color = MonoError) },
                    onClick = {
                      menuExpanded = false
                      onDeleteForever()
                    },
                  )
                } else {
                  DropdownMenuItem(
                    text = { Text("Move to Trash", color = MonoError) },
                    onClick = {
                      menuExpanded = false
                      onTrash()
                    },
                  )
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun BulkActionChip(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  label: String,
  onClick: () -> Unit,
  isDestructive: Boolean = false,
) {
  Surface(
    modifier = Modifier.clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick),
    shape = RoundedCornerShape(14.dp),
    color = MonoCard,
    border = BorderStroke(1.dp, if (isDestructive) MonoError.copy(alpha = 0.5f) else MonoBorder),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      Icon(icon, contentDescription = label, tint = if (isDestructive) MonoError else MonoWhite, modifier = Modifier.size(16.dp))
      Text(label, style = MaterialTheme.typography.labelMedium, color = if (isDestructive) MonoError else MonoWhite)
    }
  }
}

@Composable
private fun FilterPillGroup(
  label: String,
  options: List<Pair<String, Boolean>>,
  onClick: (Int) -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
    Text(label, style = MaterialTheme.typography.labelSmall, color = MonoMuted)
    Row(
      modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      options.forEachIndexed { idx, (text, selected) ->
        Surface(
          modifier = Modifier.clip(RoundedCornerShape(14.dp)).clickable { onClick(idx) },
          shape = RoundedCornerShape(14.dp),
          color = if (selected) MonoWhite else MonoCardElevated,
          border = BorderStroke(1.dp, if (selected) MonoWhite else MonoBorder),
        ) {
          Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) MonoBlack else MonoOffWhite,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun MetaBadge(text: String) {
  Surface(
    shape = RoundedCornerShape(10.dp),
    color = MonoCardElevated,
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelSmall,
      color = MonoMuted,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
    )
  }
}

@Composable
private fun SmallIconAction(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  desc: String,
  onClick: () -> Unit,
  tint: androidx.compose.ui.graphics.Color = MonoOffWhite,
) {
  IconButton(onClick = onClick, modifier = Modifier.size(36.dp)) {
    Icon(icon, contentDescription = desc, tint = tint, modifier = Modifier.size(19.dp))
  }
}

fun buildCollectionBreadcrumb(
  col: LinkCollectionEntity,
  map: Map<Long, LinkCollectionEntity>,
): String {
  val parts = mutableListOf(col.name)
  var curr = col.parentId
  var guard = 0
  while (curr != null && guard < 4) {
    val parent = map[curr] ?: break
    parts.add(0, parent.name)
    curr = parent.parentId
    guard++
  }
  return parts.joinToString(" / ")
}
