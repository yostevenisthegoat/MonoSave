package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.ToolRoute
import com.example.ui.components.MonoCircleIconButton
import com.example.ui.theme.MonoBorder
import com.example.ui.theme.MonoCard
import com.example.ui.theme.MonoCardElevated
import com.example.ui.theme.MonoMuted
import com.example.ui.theme.MonoOffWhite
import com.example.ui.theme.MonoWhite

private data class ToolHubEntry(
  val title: String,
  val subtitle: String,
  val badge: String,
  val icon: ImageVector,
  val tag: String,
  val onClick: () -> Unit,
)

@Composable
fun MoreToolsHubScreen(
  onExtractAudio: () -> Unit,
  onOpenTool: (ToolRoute) -> Unit,
  onOpenScan: () -> Unit,
  onOpenAllPlatforms: () -> Unit,
  onOpenSettings: () -> Unit,
  onOpenLinkSaver: () -> Unit = {},
  onRunBrokenLinkScan: () -> Unit = {},
) {
  val entries =
    listOf(
      ToolHubEntry(
        title = "Link Saver & Collections",
        subtitle = "Save web links with auto-previews, folders, tags, notes & status",
        badge = "Links",
        icon = Icons.Rounded.Bookmarks,
        tag = "tool_link_saver",
        onClick = onOpenLinkSaver,
      ),
      ToolHubEntry(
        title = "Broken Link Checker",
        subtitle = "Scan saved links for 404 errors or unreachable URLs",
        badge = "Health",
        icon = Icons.Rounded.NetworkCheck,
        tag = "tool_broken_links",
        onClick = onRunBrokenLinkScan,
      ),
      ToolHubEntry(
        title = "Extract Audio",
        subtitle = "Save audio tracks directly from supported video and music links",
        badge = "Audio",
        icon = Icons.Rounded.Audiotrack,
        tag = "tool_extract_audio",
        onClick = onExtractAudio,
      ),
      ToolHubEntry(
        title = "URL & Stream Inspector",
        subtitle = "Trace redirects, inspect metadata & pick video or audio streams",
        badge = "Online",
        icon = Icons.Rounded.Link,
        tag = "tool_url_resolver",
        onClick = { onOpenTool(ToolRoute.URL_RESOLVER) },
      ),
      ToolHubEntry(
        title = "Link & Text Scanner",
        subtitle = "Extract clean URLs from copied messages, notes & snippets",
        badge = "Scanner",
        icon = Icons.Rounded.QrCodeScanner,
        tag = "tool_scan_links",
        onClick = onOpenScan,
      ),
      ToolHubEntry(
        title = "Supported Platforms",
        subtitle = "Browse supported social, music & direct media platforms",
        badge = "Catalog",
        icon = Icons.Rounded.Star,
        tag = "tool_platforms",
        onClick = onOpenAllPlatforms,
      ),
      ToolHubEntry(
        title = "Diagnostics & Storage",
        subtitle = "Test network reachability, remote endpoint & cache footprint",
        badge = "System",
        icon = Icons.Rounded.MonitorHeart,
        tag = "tool_diagnostics",
        onClick = { onOpenTool(ToolRoute.DIAGNOSTICS) },
      ),
    )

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
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Tools & More",
              style = MaterialTheme.typography.headlineLarge,
              color = MonoWhite,
            )
            Text(
              text = "MonoSave online media & link tools",
              style = MaterialTheme.typography.bodyMedium,
              color = MonoMuted,
            )
          }
          MonoCircleIconButton(
            icon = Icons.Rounded.Settings,
            contentDescription = "Settings",
            onClick = onOpenSettings,
            modifier = Modifier.testTag("more_settings_button"),
          )
        }
      }

      items(entries, key = { it.tag }) { entry ->
        Surface(
          modifier =
            Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(18.dp))
              .clickable(onClick = entry.onClick)
              .testTag(entry.tag),
          shape = RoundedCornerShape(18.dp),
          color = MonoCard,
          border = BorderStroke(1.dp, MonoBorder),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Surface(
              modifier = Modifier.size(46.dp),
              shape = RoundedCornerShape(14.dp),
              color = MonoCardElevated,
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = entry.icon,
                  contentDescription = entry.title,
                  tint = MonoOffWhite,
                  modifier = Modifier.size(22.dp),
                )
              }
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                  text = entry.title,
                  style = MaterialTheme.typography.titleMedium,
                  color = MonoWhite,
                  modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                  shape = RoundedCornerShape(8.dp),
                  color = MonoCardElevated,
                ) {
                  Text(
                    text = entry.badge,
                    style = MaterialTheme.typography.labelSmall,
                    color = MonoMuted,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                  )
                }
              }
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = entry.subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MonoMuted,
              )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
              contentDescription = null,
              tint = MonoMuted,
            )
          }
        }
      }
    }
  }
}
