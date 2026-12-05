package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.SavedMediaEntity
import com.example.ui.LibraryFilter
import com.example.ui.MonoSaveViewModel
import com.example.ui.components.MonoCircleIconButton
import com.example.ui.components.MonoSavedMediaRow
import com.example.ui.theme.MonoBlack
import com.example.ui.theme.MonoBorder
import com.example.ui.theme.MonoCard
import com.example.ui.theme.MonoCardElevated
import com.example.ui.theme.MonoError
import com.example.ui.theme.MonoMuted
import com.example.ui.theme.MonoWhite

@Composable
fun FavoritesScreen(
  favorites: List<SavedMediaEntity>,
  favoriteLinks: List<com.example.data.model.SavedLinkEntity> = emptyList(),
  monochromeThumbnails: Boolean,
  onOpenSearch: () -> Unit,
  onOpenItem: (SavedMediaEntity) -> Unit,
  onToggleFavorite: (Long) -> Unit,
  onExportItem: (SavedMediaEntity) -> Unit,
  onShareItem: (SavedMediaEntity) -> Unit,
  onDeleteItem: (SavedMediaEntity) -> Unit,
  onOpenLink: (com.example.data.model.SavedLinkEntity) -> Unit = {},
  onToggleLinkFavorite: (Long) -> Unit = {},
) {
  var segment by remember { mutableIntStateOf(0) }
  val showMedia = segment == 0 || segment == 1
  val showLinks = segment == 0 || segment == 2
  val visibleMedia = if (showMedia) favorites else emptyList()
  val visibleLinks = if (showLinks) favoriteLinks else emptyList()
  val totalCount = favorites.size + favoriteLinks.size

  Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 680.dp),
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 108.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column {
            Text(
              text = stringResource(R.string.nav_favorites),
              style = MaterialTheme.typography.headlineLarge,
              color = MonoWhite,
            )
            Text(
              text = "$totalCount pinned (${favorites.size} media • ${favoriteLinks.size} links)",
              style = MaterialTheme.typography.bodyMedium,
              color = MonoMuted,
            )
          }
          MonoCircleIconButton(
            icon = Icons.Rounded.Search,
            contentDescription = stringResource(R.string.cd_search),
            onClick = onOpenSearch,
            modifier = Modifier.testTag("favorites_search_button"),
          )
        }
      }

      item {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          listOf("All ($totalCount)", "Media (${favorites.size})", "Links (${favoriteLinks.size})").forEachIndexed { idx, label ->
            val sel = segment == idx
            Surface(
              modifier = Modifier.clip(RoundedCornerShape(18.dp)).clickable { segment = idx },
              shape = RoundedCornerShape(18.dp),
              color = if (sel) MonoWhite else MonoCard,
              border = BorderStroke(1.dp, if (sel) MonoWhite else MonoBorder),
            ) {
              Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (sel) MonoBlack else MonoMuted,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
              )
            }
          }
        }
      }

      if (visibleMedia.isEmpty() && visibleLinks.isEmpty()) {
        item {
          Surface(
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            shape = RoundedCornerShape(20.dp),
            color = MonoCard,
            border = BorderStroke(1.dp, MonoBorder),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(28.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              Icon(
                imageVector = Icons.Outlined.StarOutline,
                contentDescription = null,
                tint = MonoMuted,
                modifier = Modifier.size(34.dp),
              )
              Spacer(modifier = Modifier.height(10.dp))
              Text(
                text = stringResource(R.string.empty_favorites_title),
                style = MaterialTheme.typography.titleMedium,
                color = MonoWhite,
              )
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = "Star any downloaded video, audio file, or saved link to pin it here for quick access.",
                style = MaterialTheme.typography.bodyMedium,
                color = MonoMuted,
                textAlign = TextAlign.Center,
              )
            }
          }
        }
      } else {
        if (visibleMedia.isNotEmpty()) {
          items(visibleMedia, key = { "fav_m_${it.id}" }) { item ->
            MonoSavedMediaRow(
              item = item,
              monochromeThumbnails = monochromeThumbnails,
              onClick = { onOpenItem(item) },
              onToggleFavorite = { onToggleFavorite(item.id) },
              onExport = { onExportItem(item) },
              onShare = { onShareItem(item) },
              onDelete = { onDeleteItem(item) },
            )
          }
        }
        if (visibleLinks.isNotEmpty()) {
          items(visibleLinks, key = { "fav_l_${it.id}" }) { link ->
            Surface(
              modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable { onOpenLink(link) },
              shape = RoundedCornerShape(18.dp),
              color = MonoCard,
              border = BorderStroke(1.dp, MonoBorder),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                  Text("${link.platformName} • ${link.category}", style = MaterialTheme.typography.labelSmall, color = MonoMuted)
                  Text(link.title, style = MaterialTheme.typography.titleMedium, color = MonoWhite, maxLines = 1)
                  Text(link.description.ifBlank { link.url }, style = MaterialTheme.typography.bodyMedium, color = MonoMuted, maxLines = 1)
                }
                IconButton(onClick = { onToggleLinkFavorite(link.id) }) {
                  Icon(Icons.Rounded.Star, contentDescription = "Unfavorite link", tint = MonoWhite)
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
fun LibraryScreen(
  items: List<SavedMediaEntity>,
  activeFilter: LibraryFilter,
  selectedIds: Set<Long>,
  monochromeThumbnails: Boolean,
  onFilterSelected: (LibraryFilter) -> Unit,
  onToggleSelect: (Long) -> Unit,
  onClearSelection: () -> Unit,
  onBatchFavorite: () -> Unit,
  onBatchDelete: () -> Unit,
  onOpenSearch: () -> Unit,
  onOpenItem: (SavedMediaEntity) -> Unit,
  onToggleFavorite: (Long) -> Unit,
  onExportItem: (SavedMediaEntity) -> Unit,
  onShareItem: (SavedMediaEntity) -> Unit,
  onDeleteItem: (SavedMediaEntity) -> Unit,
) {
  val selectionMode = selectedIds.isNotEmpty()
  val totalBytes = items.sumOf { it.fileSizeBytes }

  Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 680.dp),
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 108.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column {
            Text(
              text = stringResource(R.string.nav_library),
              style = MaterialTheme.typography.headlineLarge,
              color = MonoWhite,
            )
            Text(
              text = "${items.size} items • ${MonoSaveViewModel.formatByteSize(totalBytes)}",
              style = MaterialTheme.typography.bodyMedium,
              color = MonoMuted,
            )
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MonoCircleIconButton(
              icon = Icons.Rounded.CheckBox,
              contentDescription = "Batch select",
              onClick = {
                if (selectionMode) onClearSelection()
                else items.firstOrNull()?.let { onToggleSelect(it.id) }
              },
              modifier = Modifier.testTag("library_batch_button"),
            )
            MonoCircleIconButton(
              icon = Icons.Rounded.Search,
              contentDescription = stringResource(R.string.cd_search),
              onClick = onOpenSearch,
              modifier = Modifier.testTag("library_search_button"),
            )
          }
        }
      }

      if (selectionMode) {
        item {
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = MonoCardElevated,
            border = BorderStroke(1.dp, MonoWhite),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClearSelection) {
                  Icon(Icons.Rounded.Close, contentDescription = "Cancel selection", tint = MonoWhite)
                }
                Text(
                  text = "${selectedIds.size} selected",
                  style = MaterialTheme.typography.titleMedium,
                  color = MonoWhite,
                )
              }
              Row {
                IconButton(
                  onClick = onBatchFavorite,
                  modifier = Modifier.testTag("batch_favorite_button"),
                ) {
                  Icon(Icons.Rounded.Star, contentDescription = "Favorite selected", tint = MonoWhite)
                }
                IconButton(
                  onClick = onBatchDelete,
                  modifier = Modifier.testTag("batch_delete_button"),
                ) {
                  Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete selected", tint = MonoError)
                }
              }
            }
          }
        }
      }

      item {
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          LibraryFilter.entries.forEach { filter ->
            val selected = filter == activeFilter
            Surface(
              modifier =
                Modifier
                  .clip(RoundedCornerShape(20.dp))
                  .clickable { onFilterSelected(filter) }
                  .testTag("filter_${filter.name.lowercase()}"),
              shape = RoundedCornerShape(20.dp),
              color = if (selected) MonoWhite else MonoCard,
              border = BorderStroke(1.dp, if (selected) MonoWhite else MonoBorder),
            ) {
              Text(
                text = filter.label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) MonoBlack else MonoMuted,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
              )
            }
          }
        }
      }

      if (items.isEmpty()) {
        item {
          Surface(
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            shape = RoundedCornerShape(20.dp),
            color = MonoCard,
            border = BorderStroke(1.dp, MonoBorder),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(28.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              Icon(
                imageVector = Icons.Rounded.FolderOpen,
                contentDescription = null,
                tint = MonoMuted,
                modifier = Modifier.size(34.dp),
              )
              Spacer(modifier = Modifier.height(10.dp))
              Text(
                text = "Nothing in ${activeFilter.label} yet",
                style = MaterialTheme.typography.titleMedium,
                color = MonoWhite,
              )
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = "Downloaded media and offline tool outputs appear here automatically.",
                style = MaterialTheme.typography.bodyMedium,
                color = MonoMuted,
                textAlign = TextAlign.Center,
              )
            }
          }
        }
      } else {
        items(items, key = { it.id }) { item ->
          MonoSavedMediaRow(
            item = item,
            monochromeThumbnails = monochromeThumbnails,
            isSelected = item.id in selectedIds,
            selectionMode = selectionMode,
            onClick = {
              if (selectionMode) onToggleSelect(item.id) else onOpenItem(item)
            },
            onToggleFavorite = { onToggleFavorite(item.id) },
            onExport = { onExportItem(item) },
            onShare = { onShareItem(item) },
            onDelete = { onDeleteItem(item) },
          )
        }
      }
    }
  }
}
