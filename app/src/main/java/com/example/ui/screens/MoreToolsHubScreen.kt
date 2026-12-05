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
import androidx.compose.material.icons.rounded.AutoAwesomeMosaic
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Transform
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
  onOpenTool: (ToolRoute) -> Unit,
  onOpenScan: () -> Unit,
  onOpenAllPlatforms: () -> Unit,
  onOpenSettings: () -> Unit,
) {
  val entries =
    listOf(
      ToolHubEntry(
        title = "Shortlink & Media URL Resolver",
        subtitle = "Trace redirects, decode wrapped links & inspect media streams",
        badge = "Network",
        icon = Icons.Rounded.Link,
        tag = "tool_url_resolver",
        onClick = { onOpenTool(ToolRoute.URL_RESOLVER) },
      ),
      ToolHubEntry(
        title = "Image Converter & Resizer",
        subtitle = "Convert between WebP, JPG & PNG with scale and quality control",
        badge = "Offline",
        icon = Icons.Rounded.Transform,
        tag = "tool_image_converter",
        onClick = { onOpenTool(ToolRoute.IMAGE_CONVERTER) },
      ),
      ToolHubEntry(
        title = "Images to PDF",
        subtitle = "Combine multiple photos into an A4 or Fit-to-Image PDF",
        badge = "Offline",
        icon = Icons.Rounded.PictureAsPdf,
        tag = "tool_images_to_pdf",
        onClick = { onOpenTool(ToolRoute.IMAGES_TO_PDF) },
      ),
      ToolHubEntry(
        title = "PDF to Images",
        subtitle = "Render and export selected PDF pages as crisp PNG or JPG files",
        badge = "Offline",
        icon = Icons.Rounded.PhotoLibrary,
        tag = "tool_pdf_to_images",
        onClick = { onOpenTool(ToolRoute.PDF_TO_IMAGES) },
      ),
      ToolHubEntry(
        title = "Link & Text Scanner",
        subtitle = "Extract clean URLs from copied messages, notes & snippets",
        badge = "Utility",
        icon = Icons.Rounded.QrCodeScanner,
        tag = "tool_scan_links",
        onClick = onOpenScan,
      ),
      ToolHubEntry(
        title = "Supported Platforms",
        subtitle = "Browse 16+ supported media platforms & URL patterns",
        badge = "Catalog",
        icon = Icons.Rounded.Star,
        tag = "tool_platforms",
        onClick = onOpenAllPlatforms,
      ),
      ToolHubEntry(
        title = "Diagnostics & Storage",
        subtitle = "Test network reachability, custom server status & cache usage",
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
          Column {
            Text(
              text = "Tools & More",
              style = MaterialTheme.typography.headlineLarge,
              color = MonoWhite,
            )
            Text(
              text = "Client-side utilities with zero tracking",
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

      item {
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(20.dp),
          color = MonoCardElevated,
          border = BorderStroke(1.dp, MonoBorder),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = Icons.Rounded.AutoAwesomeMosaic,
              contentDescription = null,
              tint = MonoWhite,
              modifier = Modifier.size(24.dp),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
              Text(
                text = "Local-First Utility Suite",
                style = MaterialTheme.typography.titleMedium,
                color = MonoWhite,
              )
              Spacer(modifier = Modifier.height(2.dp))
              Text(
                text = "All image conversions and PDF workflows run natively on-device.",
                style = MaterialTheme.typography.bodyMedium,
                color = MonoMuted,
              )
            }
          }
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
