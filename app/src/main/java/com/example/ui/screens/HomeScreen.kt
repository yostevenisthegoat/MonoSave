package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Pending
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.PlatformInfo
import com.example.data.model.SavedMediaEntity
import com.example.data.model.SupportedPlatformsCatalog
import com.example.ui.DownloadState
import com.example.ui.components.MonoBookmarkLogoTile
import com.example.ui.components.MonoCircleIconButton
import com.example.ui.components.MonoLinkInputCard
import com.example.ui.components.MonoPlatformTile
import com.example.ui.components.MonoQuickActionTile
import com.example.ui.components.MonoSavedMediaRow
import com.example.ui.components.MonoSectionHeader
import com.example.ui.theme.MonoBorder
import com.example.ui.theme.MonoCard
import com.example.ui.theme.MonoMuted
import com.example.ui.theme.MonoWhite

@Composable
fun HomeScreen(
  linkInput: String,
  downloadState: DownloadState,
  recentSaves: List<SavedMediaEntity>,
  monochromeThumbnails: Boolean,
  onLinkChange: (String) -> Unit,
  onDownloadClick: () -> Unit,
  onSaveLinkClick: () -> Unit,
  onCancelDownload: () -> Unit,
  onDismissStatus: () -> Unit,
  onPasteLink: () -> Unit,
  onTypeLink: () -> Unit,
  onScanClick: () -> Unit,
  onMoreQuickActions: () -> Unit,
  onSeeAllQuickActions: () -> Unit,
  onPlatformClick: (PlatformInfo) -> Unit,
  onSeeAllPlatforms: () -> Unit,
  onSeeAllRecent: () -> Unit,
  onOpenSearch: () -> Unit,
  onOpenSettings: () -> Unit,
  onOpenItem: (SavedMediaEntity) -> Unit,
  onToggleFavorite: (Long) -> Unit,
  onExportItem: (SavedMediaEntity) -> Unit,
  onShareItem: (SavedMediaEntity) -> Unit,
  onDeleteItem: (SavedMediaEntity) -> Unit,
) {
  Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 680.dp),
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 108.dp),
      verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
      // Header matching MonoSave screenshot
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            MonoBookmarkLogoTile()
            Spacer(modifier = Modifier.width(14.dp))
            Column {
              Text(
                text = stringResource(R.string.brand_header),
                style = MaterialTheme.typography.headlineLarge,
                color = MonoWhite,
              )
              Text(
                text = stringResource(R.string.brand_tagline),
                style = MaterialTheme.typography.bodyMedium,
                color = MonoMuted,
              )
            }
          }
          Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MonoCircleIconButton(
              icon = Icons.Rounded.Search,
              contentDescription = stringResource(R.string.cd_search),
              onClick = onOpenSearch,
              modifier = Modifier.testTag("header_search_button"),
            )
            MonoCircleIconButton(
              icon = Icons.Rounded.Settings,
              contentDescription = stringResource(R.string.cd_settings),
              onClick = onOpenSettings,
              modifier = Modifier.testTag("header_settings_button"),
            )
          }
        }
      }

      // Primary Link Input + Download Card
      item {
        MonoLinkInputCard(
          linkInput = linkInput,
          onLinkChange = onLinkChange,
          onDownloadClick = onDownloadClick,
          onSaveLinkClick = onSaveLinkClick,
          onCancelDownload = onCancelDownload,
          downloadState = downloadState,
          onDismissStatus = onDismissStatus,
        )
      }

      // Quick Actions 2x2 Grid
      item {
        Column {
          MonoSectionHeader(
            icon = Icons.Rounded.GridView,
            title = stringResource(R.string.quick_actions),
            onActionClick = onSeeAllQuickActions,
            actionTag = "see_all_quick_actions",
          )
          Spacer(modifier = Modifier.height(14.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            MonoQuickActionTile(
              icon = Icons.AutoMirrored.Outlined.Assignment,
              label = "Paste Link",
              onClick = onPasteLink,
              modifier = Modifier.weight(1f).testTag("quick_paste_link"),
            )
            MonoQuickActionTile(
              icon = Icons.Outlined.Keyboard,
              label = "Type Link",
              onClick = onTypeLink,
              modifier = Modifier.weight(1f).testTag("quick_type_link"),
            )
          }
          Spacer(modifier = Modifier.height(12.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            MonoQuickActionTile(
              icon = Icons.Rounded.QrCodeScanner,
              label = "Scan",
              onClick = onScanClick,
              modifier = Modifier.weight(1f).testTag("quick_scan"),
            )
            MonoQuickActionTile(
              icon = Icons.Outlined.Pending,
              label = "More",
              onClick = onMoreQuickActions,
              modifier = Modifier.weight(1f).testTag("quick_more"),
            )
          }
        }
      }

      // Supported Platforms Strip
      item {
        Column {
          MonoSectionHeader(
            icon = Icons.Rounded.Star,
            title = stringResource(R.string.supported_platforms),
            onActionClick = onSeeAllPlatforms,
            actionTag = "see_all_platforms",
          )
          Spacer(modifier = Modifier.height(14.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            SupportedPlatformsCatalog.homeFeatured.forEach { platform ->
              MonoPlatformTile(
                platformId = platform.id,
                label = platform.name,
                onClick = { onPlatformClick(platform) },
                modifier = Modifier.weight(1f).testTag("platform_${platform.id}"),
              )
            }
            MonoPlatformTile(
              platformId = "more",
              label = "More",
              onClick = onSeeAllPlatforms,
              modifier = Modifier.weight(1f).testTag("platform_more"),
            )
          }
        }
      }

      // Recent Saves Header
      item {
        MonoSectionHeader(
          icon = Icons.Rounded.History,
          title = stringResource(R.string.recent_saves),
          onActionClick = onSeeAllRecent,
          actionTag = "see_all_recent",
        )
      }

      if (recentSaves.isEmpty()) {
        item {
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = MonoCard,
            border = BorderStroke(1.dp, MonoBorder),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(24.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              Icon(
                imageVector = Icons.Rounded.BookmarkBorder,
                contentDescription = null,
                tint = MonoMuted,
                modifier = Modifier.size(32.dp),
              )
              Spacer(modifier = Modifier.height(10.dp))
              Text(
                text = stringResource(R.string.empty_recent_title),
                style = MaterialTheme.typography.titleMedium,
                color = MonoWhite,
              )
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = stringResource(R.string.empty_recent_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MonoMuted,
                textAlign = TextAlign.Center,
              )
            }
          }
        }
      } else {
        items(recentSaves, key = { it.id }) { item ->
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
    }
  }
}
