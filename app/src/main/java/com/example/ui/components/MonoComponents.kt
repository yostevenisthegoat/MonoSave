package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.rememberAsyncImagePainter
import com.example.R
import com.example.data.model.MediaType
import com.example.data.model.SavedMediaEntity
import com.example.ui.DownloadState
import com.example.ui.MainTab
import com.example.ui.MonoSaveViewModel
import com.example.ui.theme.MonoActionButton
import com.example.ui.theme.MonoBlack
import com.example.ui.theme.MonoBorder
import com.example.ui.theme.MonoCard
import com.example.ui.theme.MonoCardElevated
import com.example.ui.theme.MonoError
import com.example.ui.theme.MonoMuted
import com.example.ui.theme.MonoOffWhite
import com.example.ui.theme.MonoPillActive
import com.example.ui.theme.MonoSuccess
import com.example.ui.theme.MonoWhite
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MonoBookmarkLogoTile(modifier: Modifier = Modifier) {
  Surface(
    modifier = modifier.size(54.dp),
    shape = RoundedCornerShape(16.dp),
    color = MonoCard,
    border = BorderStroke(1.dp, MonoBorder),
  ) {
    Box(contentAlignment = Alignment.Center) {
      Icon(
        imageVector = Icons.Rounded.Bookmark,
        contentDescription = stringResource(R.string.cd_app_logo),
        tint = MonoOffWhite,
        modifier = Modifier.size(28.dp),
      )
    }
  }
}

@Composable
fun MonoCircleIconButton(
  icon: ImageVector,
  contentDescription: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier.size(48.dp).clip(CircleShape).clickable(onClick = onClick),
    shape = CircleShape,
    color = MonoCard,
    border = BorderStroke(1.dp, MonoBorder),
  ) {
    Box(contentAlignment = Alignment.Center) {
      Icon(
        imageVector = icon,
        contentDescription = contentDescription,
        tint = MonoWhite,
        modifier = Modifier.size(22.dp),
      )
    }
  }
}

@Composable
fun MonoSectionHeader(
  icon: ImageVector,
  title: String,
  actionLabel: String = stringResource(R.string.see_all),
  onActionClick: (() -> Unit)? = null,
  actionTag: String = "",
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = MonoOffWhite,
        modifier = Modifier.size(20.dp),
      )
      Spacer(modifier = Modifier.width(10.dp))
      Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
        color = MonoWhite,
      )
    }
    if (onActionClick != null) {
      Row(
        modifier =
          Modifier
            .clip(RoundedCornerShape(12.dp))
            .minimumInteractiveComponentSize()
            .clickable(onClick = onActionClick)
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .then(if (actionTag.isNotEmpty()) Modifier.testTag(actionTag) else Modifier),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = actionLabel,
          style = MaterialTheme.typography.bodyMedium,
          color = MonoMuted,
        )
        Spacer(modifier = Modifier.width(4.dp))
        Icon(
          imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
          contentDescription = actionLabel,
          tint = MonoMuted,
          modifier = Modifier.size(16.dp),
        )
      }
    }
  }
}

@Composable
fun MonoLinkInputCard(
  linkInput: String,
  onLinkChange: (String) -> Unit,
  onDownloadClick: () -> Unit,
  onSaveLinkClick: (() -> Unit)? = null,
  onCancelDownload: () -> Unit = {},
  downloadState: DownloadState,
  onDismissStatus: () -> Unit,
) {
  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(24.dp),
    color = MonoCard,
    border = BorderStroke(1.dp, MonoBorder),
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(
          imageVector = Icons.Rounded.Link,
          contentDescription = stringResource(R.string.cd_link_icon),
          tint = MonoOffWhite,
          modifier = Modifier.size(22.dp),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Box(modifier = Modifier.weight(1f)) {
          if (linkInput.isEmpty()) {
            Text(
              text = stringResource(R.string.paste_link_hint),
              style = MaterialTheme.typography.bodyLarge,
              color = MonoMuted,
            )
          }
          BasicTextField(
            value = linkInput,
            onValueChange = onLinkChange,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = MonoWhite),
            cursorBrush = SolidColor(MonoWhite),
            keyboardOptions =
              KeyboardOptions(
                keyboardType = KeyboardType.Uri,
                imeAction = ImeAction.Go,
              ),
            keyboardActions = KeyboardActions(onGo = { onDownloadClick() }),
            modifier = Modifier.fillMaxWidth().testTag("link_input_field"),
          )
        }
        if (linkInput.isNotEmpty()) {
          IconButton(
            onClick = { onLinkChange("") },
            modifier = Modifier.size(32.dp).testTag("clear_link_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Close,
              contentDescription = "Clear link",
              tint = MonoMuted,
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(14.dp))

      val isBusy =
        downloadState is DownloadState.Inspecting ||
          downloadState is DownloadState.Downloading ||
          downloadState is DownloadState.ChoosingStream
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(
          modifier =
            Modifier
              .weight(1f)
              .height(52.dp)
              .clip(RoundedCornerShape(26.dp))
              .clickable(onClick = { if (downloadState is DownloadState.Downloading) onCancelDownload() else if (!isBusy) onDownloadClick() })
              .testTag("download_button"),
          shape = RoundedCornerShape(26.dp),
          color = MonoActionButton,
        ) {
          Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
          ) {
            if (isBusy) {
              CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                color = MonoWhite,
                strokeWidth = 2.dp,
              )
            } else {
              Icon(
                imageVector = Icons.Rounded.Download,
                contentDescription = stringResource(R.string.cd_download_icon),
                tint = MonoWhite,
                modifier = Modifier.size(20.dp),
              )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text =
                when (downloadState) {
                  is DownloadState.Inspecting -> "Inspecting…"
                  is DownloadState.Downloading -> "${downloadState.statusText} (Cancel)"
                  else -> stringResource(R.string.download_button)
                },
              style = MaterialTheme.typography.titleMedium,
              color = MonoWhite,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        if (onSaveLinkClick != null) {
          Surface(
            modifier =
              Modifier
                .height(52.dp)
                .clip(RoundedCornerShape(26.dp))
                .clickable(enabled = !isBusy, onClick = onSaveLinkClick)
                .testTag("home_save_link_button"),
            shape = RoundedCornerShape(26.dp),
            color = MonoCardElevated,
            border = BorderStroke(1.dp, MonoBorder),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 16.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.Center,
            ) {
              Icon(
                imageVector = Icons.Rounded.BookmarkAdd,
                contentDescription = "Save Link",
                tint = MonoOffWhite,
                modifier = Modifier.size(20.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = "Save Link",
                style = MaterialTheme.typography.labelLarge,
                color = MonoOffWhite,
                maxLines = 1,
              )
            }
          }
        }
      }

      when (downloadState) {
        is DownloadState.Downloading -> {
          Spacer(modifier = Modifier.height(12.dp))
          if (downloadState.progress > 0) {
            LinearProgressIndicator(
              progress = { (downloadState.progress / 100f).coerceIn(0.05f, 1f) },
              modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
              color = MonoWhite,
              trackColor = MonoCardElevated,
            )
          } else {
            LinearProgressIndicator(
              modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
              color = MonoWhite,
              trackColor = MonoCardElevated,
            )
          }
        }
        is DownloadState.Error -> {
          Spacer(modifier = Modifier.height(10.dp))
          Row(
            modifier =
              Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(MonoCardElevated)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = downloadState.message,
              style = MaterialTheme.typography.bodyMedium,
              color = MonoError,
              modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onDismissStatus, modifier = Modifier.size(28.dp)) {
              Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Dismiss error",
                tint = MonoMuted,
                modifier = Modifier.size(16.dp),
              )
            }
          }
        }
        is DownloadState.Success -> {
          Spacer(modifier = Modifier.height(10.dp))
          Row(
            modifier =
              Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(MonoCardElevated)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
              Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = MonoSuccess,
                modifier = Modifier.size(16.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = "Saved ${downloadState.item.fileName}",
                style = MaterialTheme.typography.bodyMedium,
                color = MonoOffWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            IconButton(onClick = onDismissStatus, modifier = Modifier.size(28.dp)) {
              Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Dismiss",
                tint = MonoMuted,
                modifier = Modifier.size(16.dp),
              )
            }
          }
        }
        else -> Unit
      }
    }
  }
}

@Composable
fun MonoQuickActionTile(
  icon: ImageVector,
  label: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier.height(74.dp).clip(RoundedCornerShape(18.dp)).clickable(onClick = onClick),
    shape = RoundedCornerShape(18.dp),
    color = MonoCard,
    border = BorderStroke(1.dp, MonoBorder),
  ) {
    Row(
      modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = label,
        tint = MonoOffWhite,
        modifier = Modifier.size(24.dp),
      )
      Spacer(modifier = Modifier.width(14.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.titleMedium,
        color = MonoWhite,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
fun MonoPlatformTile(
  platformId: String,
  label: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier =
      modifier
        .clip(RoundedCornerShape(16.dp))
        .clickable(onClick = onClick)
        .padding(vertical = 4.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Surface(
      modifier = Modifier.size(54.dp),
      shape = RoundedCornerShape(16.dp),
      color = MonoCard,
      border = BorderStroke(1.dp, MonoBorder),
    ) {
      Box(contentAlignment = Alignment.Center) {
        PlatformMonochromeGlyph(platformId = platformId, modifier = Modifier.size(26.dp))
      }
    }
    Spacer(modifier = Modifier.height(6.dp))
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = MonoMuted,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      textAlign = TextAlign.Center,
    )
  }
}

@Composable
fun PlatformMonochromeGlyph(platformId: String, modifier: Modifier = Modifier) {
  val drawableRes =
    when (platformId) {
      "tiktok" -> R.drawable.ic_platform_tiktok
      "youtube" -> R.drawable.ic_platform_youtube
      "instagram" -> R.drawable.ic_platform_instagram
      "x" -> R.drawable.ic_platform_x
      "spotify" -> R.drawable.ic_platform_spotify
      "soundcloud" -> R.drawable.ic_platform_soundcloud
      "reddit" -> R.drawable.ic_platform_reddit
      "facebook" -> R.drawable.ic_platform_facebook
      "pinterest" -> R.drawable.ic_platform_pinterest
      "vimeo" -> R.drawable.ic_platform_vimeo
      "twitch" -> R.drawable.ic_platform_twitch
      "weibo" -> R.drawable.ic_platform_weibo
      "bilibili" -> R.drawable.ic_platform_bilibili
      "threads" -> R.drawable.ic_platform_threads
      "tumblr" -> R.drawable.ic_platform_tumblr
      else -> null
    }

  when {
    drawableRes != null -> {
      Icon(
        painter = painterResource(id = drawableRes),
        contentDescription = platformId,
        tint = MonoOffWhite,
        modifier = modifier,
      )
    }
    platformId == "more" -> {
      Icon(
        imageVector = Icons.Rounded.MoreHoriz,
        contentDescription = "More platforms",
        tint = MonoOffWhite,
        modifier = modifier,
      )
    }
    platformId == "direct" -> {
      Icon(
        imageVector = Icons.Rounded.Link,
        contentDescription = "Direct Media URL",
        tint = MonoOffWhite,
        modifier = modifier,
      )
    }
    else -> {
      Box(
        modifier =
          modifier
            .clip(CircleShape)
            .background(MonoCardElevated),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = platformId.take(2).uppercase(),
          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
          color = MonoOffWhite,
        )
      }
    }
  }
}

@Composable
fun MonoSavedMediaRow(
  item: SavedMediaEntity,
  monochromeThumbnails: Boolean,
  isSelected: Boolean = false,
  selectionMode: Boolean = false,
  onClick: () -> Unit,
  onToggleFavorite: () -> Unit,
  onExport: () -> Unit,
  onShare: () -> Unit,
  onDelete: () -> Unit,
) {
  var menuExpanded by remember { mutableStateOf(false) }
  val grayscaleFilter =
    remember(monochromeThumbnails) {
      if (monochromeThumbnails) {
        ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
      } else {
        null
      }
    }

  Surface(
    modifier =
      Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(18.dp))
        .clickable(onClick = onClick)
        .testTag("saved_item_${item.id}"),
    shape = RoundedCornerShape(18.dp),
    color = if (isSelected) MonoCardElevated else MonoCard,
    border = BorderStroke(1.dp, if (isSelected) MonoWhite else MonoBorder),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier =
          Modifier
            .width(84.dp)
            .height(54.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MonoCardElevated),
        contentAlignment = Alignment.Center,
      ) {
        val thumbFile by
          produceState<File?>(initialValue = null, item.thumbnailPath) {
            value =
              withContext(Dispatchers.IO) {
                item.thumbnailPath?.let(::File)?.takeIf { it.exists() }
              }
          }
        val activeThumb = thumbFile
        if (activeThumb != null) {
          Image(
            painter = rememberAsyncImagePainter(model = activeThumb),
            contentDescription = item.fileName,
            contentScale = ContentScale.Crop,
            colorFilter = grayscaleFilter,
            modifier = Modifier.fillMaxSize(),
          )
        } else {
          val fallbackIcon =
            when (item.resolvedMediaType()) {
              MediaType.VIDEO -> Icons.Outlined.Videocam
              MediaType.AUDIO -> Icons.Outlined.AudioFile
              MediaType.IMAGE -> Icons.Outlined.Image
              MediaType.PDF -> Icons.Outlined.PictureAsPdf
            }
          Icon(
            imageVector = fallbackIcon,
            contentDescription = item.mediaType,
            tint = MonoMuted,
            modifier = Modifier.size(24.dp),
          )
        }
        if (item.isFavorite) {
          Box(
            modifier =
              Modifier
                .align(Alignment.TopStart)
                .padding(4.dp)
                .size(18.dp)
                .clip(CircleShape)
                .background(MonoBlack.copy(alpha = 0.72f)),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Rounded.Star,
              contentDescription = "Favorite",
              tint = MonoWhite,
              modifier = Modifier.size(11.dp),
            )
          }
        }
      }

      Spacer(modifier = Modifier.width(14.dp))

      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = item.fileName,
          style = MaterialTheme.typography.titleMedium,
          color = MonoWhite,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(4.dp))
        val formattedSize = MonoSaveViewModel.formatByteSize(item.fileSizeBytes)
        val formattedTime = formatSavedTimestamp(item.createdAt)
        Text(
          text = "$formattedSize • $formattedTime",
          style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
          color = MonoMuted,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      if (!selectionMode) {
        Spacer(modifier = Modifier.width(6.dp))
        Surface(
          modifier =
            Modifier
              .minimumInteractiveComponentSize()
              .size(38.dp)
              .clip(CircleShape)
              .clickable(onClick = onClick)
              .testTag("play_saved_${item.id}"),
          shape = CircleShape,
          color = MonoCardElevated,
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Rounded.PlayArrow,
              contentDescription = stringResource(R.string.cd_play_media),
              tint = MonoWhite,
              modifier = Modifier.size(20.dp),
            )
          }
        }

        Box {
          IconButton(
            onClick = { menuExpanded = true },
            modifier = Modifier.testTag("menu_saved_${item.id}"),
          ) {
            Icon(
              imageVector = Icons.Rounded.MoreVert,
              contentDescription = stringResource(R.string.cd_more_options),
              tint = MonoMuted,
            )
          }
          DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false },
            containerColor = MonoCardElevated,
          ) {
            DropdownMenuItem(
              text = {
                Text(
                  if (item.isFavorite) "Remove Favorite" else "Add to Favorites",
                  color = MonoWhite,
                )
              },
              onClick = {
                menuExpanded = false
                onToggleFavorite()
              },
            )
            DropdownMenuItem(
              text = { Text("Export to Device", color = MonoWhite) },
              onClick = {
                menuExpanded = false
                onExport()
              },
            )
            DropdownMenuItem(
              text = { Text("Share", color = MonoWhite) },
              onClick = {
                menuExpanded = false
                onShare()
              },
            )
            DropdownMenuItem(
              text = { Text("Delete", color = MonoError) },
              onClick = {
                menuExpanded = false
                onDelete()
              },
            )
          }
        }
      }
    }
  }
}

@Composable
fun MonoBottomNavBar(
  activeTab: MainTab,
  onSelectTab: (MainTab) -> Unit,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .padding(horizontal = 14.dp, vertical = 10.dp),
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      modifier = Modifier.fillMaxWidth(),
      shape = RoundedCornerShape(34.dp),
      color = MonoCard,
      border = BorderStroke(1.dp, MonoBorder),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        val items =
          listOf(
            Triple(MainTab.HOME, stringResource(R.string.nav_home), Icons.Rounded.Home to Icons.Outlined.Home),
            Triple(MainTab.LINKS, stringResource(R.string.nav_links), Icons.Rounded.Bookmarks to Icons.Outlined.Bookmarks),
            Triple(MainTab.FAVORITES, stringResource(R.string.nav_favorites), Icons.Rounded.Star to Icons.Outlined.StarOutline),
            Triple(MainTab.LIBRARY, stringResource(R.string.nav_library), Icons.Rounded.Folder to Icons.Outlined.Folder),
            Triple(MainTab.MORE, stringResource(R.string.nav_more), Icons.Rounded.GridView to Icons.Outlined.GridView),
          )
        items.forEach { (tab, label, icons) ->
          val selected = tab == activeTab
          Box(
            modifier =
              Modifier
                .weight(1f)
                .height(54.dp)
                .clip(RoundedCornerShape(27.dp))
                .background(if (selected) MonoPillActive else Color.Transparent)
                .clickable { onSelectTab(tab) }
                .testTag("nav_${tab.name.lowercase()}"),
            contentAlignment = Alignment.Center,
          ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Icon(
                imageVector = if (selected) icons.first else icons.second,
                contentDescription = label,
                tint = if (selected) MonoWhite else MonoMuted,
                modifier = Modifier.size(21.dp),
              )
              Spacer(modifier = Modifier.height(2.dp))
              Text(
                text = label,
                style =
                  MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                  ),
                color = if (selected) MonoWhite else MonoMuted,
                maxLines = 1,
                softWrap = false,
              )
            }
          }
        }
      }
    }
  }
}

private fun formatSavedTimestamp(millis: Long): String {
  val fmt = SimpleDateFormat("MMM d, h:mm a", Locale.US)
  return fmt.format(Date(millis))
}
