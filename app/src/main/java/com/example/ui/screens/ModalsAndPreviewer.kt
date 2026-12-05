package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.media.MediaPlayer
import android.os.ParcelFileDescriptor
import android.widget.MediaController
import android.widget.VideoView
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.rememberAsyncImagePainter
import com.example.data.local.UserSettings
import com.example.data.model.MediaType
import com.example.data.model.PlatformInfo
import com.example.data.model.SavedMediaEntity
import com.example.data.model.SupportedPlatformsCatalog
import com.example.data.network.LinkResolutionResult
import com.example.data.network.MediaCandidate
import com.example.ui.MonoSaveViewModel
import com.example.ui.ToolRoute
import com.example.ui.components.MonoSavedMediaRow
import com.example.ui.components.PlatformMonochromeGlyph
import com.example.ui.theme.MonoActionButton
import com.example.ui.theme.MonoBlack
import com.example.ui.theme.MonoBorder
import com.example.ui.theme.MonoCard
import com.example.ui.theme.MonoCardElevated
import com.example.ui.theme.MonoMuted
import com.example.ui.theme.MonoOffWhite
import com.example.ui.theme.MonoWhite
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchModalSheet(
  query: String,
  results: List<SavedMediaEntity>,
  monochromeThumbnails: Boolean,
  onQueryChange: (String) -> Unit,
  onDismiss: () -> Unit,
  onOpenItem: (SavedMediaEntity) -> Unit,
  onToggleFavorite: (Long) -> Unit,
  onExportItem: (SavedMediaEntity) -> Unit,
  onShareItem: (SavedMediaEntity) -> Unit,
  onDeleteItem: (SavedMediaEntity) -> Unit,
) {
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    containerColor = MonoCard,
    contentColor = MonoWhite,
  ) {
    Column(modifier = Modifier.fillMaxWidth().heightIn(min = 380.dp, max = 620.dp).padding(16.dp)) {
      Text("Search Library", style = MaterialTheme.typography.titleLarge, color = MonoWhite)
      Spacer(modifier = Modifier.height(12.dp))
      OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = { Text("Filter by filename or platform…") },
        singleLine = true,
        colors = monoTextFieldColors(),
        modifier = Modifier.fillMaxWidth().testTag("search_sheet_input"),
      )
      Spacer(modifier = Modifier.height(14.dp))
      if (results.isEmpty()) {
        Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
          Text("No matching saved items.", color = MonoMuted, style = MaterialTheme.typography.bodyMedium)
        }
      } else {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          items(results, key = { it.id }) { item ->
            MonoSavedMediaRow(
              item = item,
              monochromeThumbnails = monochromeThumbnails,
              onClick = {
                onDismiss()
                onOpenItem(item)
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
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsModalSheet(
  settings: UserSettings,
  onSaveServerUrl: (String) -> Unit,
  onToggleMonoThumbnails: (Boolean) -> Unit,
  onToggleAutoClipboard: (Boolean) -> Unit,
  onOpenDiagnostics: () -> Unit,
  onDismiss: () -> Unit,
) {
  var serverInput by remember(settings.customServerUrl) { mutableStateOf(settings.customServerUrl) }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    containerColor = MonoCard,
    contentColor = MonoWhite,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Text("MonoSave Settings", style = MaterialTheme.typography.titleLarge, color = MonoWhite)

      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Custom Extractor Server URL (Optional)", style = MaterialTheme.typography.titleMedium, color = MonoWhite)
        Text(
          "Configure a self-hosted Cobalt-compatible or JSON stream endpoint for social platform downloads.",
          style = MaterialTheme.typography.bodyMedium,
          color = MonoMuted,
        )
        OutlinedTextField(
          value = serverInput,
          onValueChange = { serverInput = it },
          placeholder = { Text("https://your-extractor.example/api/json") },
          singleLine = true,
          colors = monoTextFieldColors(),
          modifier = Modifier.fillMaxWidth().testTag("settings_server_url_input"),
        )
        Button(
          onClick = { onSaveServerUrl(serverInput) },
          colors = ButtonDefaults.buttonColors(containerColor = MonoWhite, contentColor = MonoBlack),
          shape = RoundedCornerShape(18.dp),
          modifier = Modifier.align(Alignment.End),
        ) {
          Text("Save Server URL")
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text("Monochrome Thumbnails", style = MaterialTheme.typography.titleMedium, color = MonoWhite)
          Text("Render saved item previews in grayscale", style = MaterialTheme.typography.bodyMedium, color = MonoMuted)
        }
        Switch(
          checked = settings.monochromeThumbnails,
          onCheckedChange = onToggleMonoThumbnails,
          colors = SwitchDefaults.colors(checkedThumbColor = MonoBlack, checkedTrackColor = MonoWhite),
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text("Auto-Detect Clipboard URL", style = MaterialTheme.typography.titleMedium, color = MonoWhite)
          Text("Prompt or pre-fill links copied before opening", style = MaterialTheme.typography.bodyMedium, color = MonoMuted)
        }
        Switch(
          checked = settings.autoCheckClipboard,
          onCheckedChange = onToggleAutoClipboard,
          colors = SwitchDefaults.colors(checkedThumbColor = MonoBlack, checkedTrackColor = MonoWhite),
        )
      }

      OutlinedButton(
        onClick = {
          onDismiss()
          onOpenDiagnostics()
        },
        border = BorderStroke(1.dp, MonoBorder),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text("Open System Diagnostics", color = MonoWhite)
      }
      Spacer(modifier = Modifier.height(12.dp))
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AllPlatformsSheet(
  onPlatformSelect: (PlatformInfo) -> Unit,
  onDismiss: () -> Unit,
) {
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    containerColor = MonoCard,
    contentColor = MonoWhite,
  ) {
    Column(modifier = Modifier.fillMaxWidth().heightIn(max = 600.dp).padding(16.dp)) {
      Text("Supported Platforms (${SupportedPlatformsCatalog.all.size})", style = MaterialTheme.typography.titleLarge, color = MonoWhite)
      Spacer(modifier = Modifier.height(4.dp))
      Text("Tap any platform to inspect supported URLs or paste a link.", style = MaterialTheme.typography.bodyMedium, color = MonoMuted)
      Spacer(modifier = Modifier.height(12.dp))
      LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(SupportedPlatformsCatalog.all, key = { it.id }) { info ->
          Surface(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable { onPlatformSelect(info) },
            shape = RoundedCornerShape(16.dp),
            color = MonoCardElevated,
            border = BorderStroke(1.dp, MonoBorder),
          ) {
            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
              PlatformMonochromeGlyph(platformId = info.id, modifier = Modifier.size(28.dp))
              Spacer(modifier = Modifier.width(14.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(info.name, style = MaterialTheme.typography.titleMedium, color = MonoWhite)
                Text(info.capabilities, style = MaterialTheme.typography.bodyMedium, color = MonoMuted)
              }
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AllQuickActionsSheet(
  onPasteLink: () -> Unit,
  onTypeLink: () -> Unit,
  onScan: () -> Unit,
  onOpenTool: (ToolRoute) -> Unit,
  onDismiss: () -> Unit,
) {
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    containerColor = MonoCard,
    contentColor = MonoWhite,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(20.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text("All Quick Actions", style = MaterialTheme.typography.titleLarge, color = MonoWhite)
      QuickSheetRow("Paste Link", "Read URL directly from system clipboard") { onDismiss(); onPasteLink() }
      QuickSheetRow("Type Link", "Enter or edit a link manually") { onDismiss(); onTypeLink() }
      QuickSheetRow("Scan Text / Snippet", "Extract links from pasted text or messages") { onDismiss(); onScan() }
      QuickSheetRow("Shortlink & Media Resolver", "Trace redirects and unwrap base64 targets") { onDismiss(); onOpenTool(ToolRoute.URL_RESOLVER) }
      QuickSheetRow("Image Converter & Resizer", "Convert WebP, JPG & PNG offline") { onDismiss(); onOpenTool(ToolRoute.IMAGE_CONVERTER) }
      QuickSheetRow("Images to PDF", "Combine photos into a PDF document") { onDismiss(); onOpenTool(ToolRoute.IMAGES_TO_PDF) }
      QuickSheetRow("PDF to Images", "Export PDF pages to crisp images") { onDismiss(); onOpenTool(ToolRoute.PDF_TO_IMAGES) }
      Spacer(modifier = Modifier.height(10.dp))
    }
  }
}

@Composable
private fun QuickSheetRow(title: String, subtitle: String, onClick: () -> Unit) {
  Surface(
    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick),
    shape = RoundedCornerShape(14.dp),
    color = MonoCardElevated,
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      Text(title, style = MaterialTheme.typography.titleMedium, color = MonoWhite)
      Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MonoMuted)
    }
  }
}

@Composable
fun PlatformDetailDialog(
  platform: PlatformInfo,
  onPasteSample: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MonoCard,
    title = {
      Row(verticalAlignment = Alignment.CenterVertically) {
        PlatformMonochromeGlyph(platformId = platform.id, modifier = Modifier.size(26.dp))
        Spacer(modifier = Modifier.width(10.dp))
        Text(platform.name, color = MonoWhite)
      }
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(platform.capabilities, style = MaterialTheme.typography.bodyMedium, color = MonoOffWhite)
        Text("Domains: ${platform.domains.joinToString(", ")}", style = MaterialTheme.typography.bodyMedium, color = MonoMuted)
        Text("Format: ${platform.sampleHint}", style = MaterialTheme.typography.bodyMedium, color = MonoMuted)
      }
    },
    confirmButton = {
      Button(
        onClick = {
          onPasteSample(platform.sampleHint)
          onDismiss()
        },
        colors = ButtonDefaults.buttonColors(containerColor = MonoWhite, contentColor = MonoBlack),
      ) {
        Text("Use Template")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Close", color = MonoMuted) }
    },
  )
}

@Composable
fun TypeLinkDialog(
  initialUrl: String,
  onConfirm: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  var text by remember { mutableStateOf(initialUrl) }
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MonoCard,
    title = { Text("Type Link", color = MonoWhite) },
    text = {
      OutlinedTextField(
        value = text,
        onValueChange = { text = it },
        label = { Text("Media or page URL") },
        placeholder = { Text("https://...") },
        singleLine = true,
        colors = monoTextFieldColors(),
        modifier = Modifier.fillMaxWidth(),
      )
    },
    confirmButton = {
      Button(
        onClick = {
          onConfirm(text)
          onDismiss()
        },
        colors = ButtonDefaults.buttonColors(containerColor = MonoWhite, contentColor = MonoBlack),
      ) {
        Text("Download")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel", color = MonoMuted) }
    },
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScanExtractorSheet(
  initialSnippet: String,
  extractUrls: (String) -> List<String>,
  onPickUrl: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  var rawText by remember { mutableStateOf(initialSnippet) }
  val detected = remember(rawText) { extractUrls(rawText) }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    containerColor = MonoCard,
    contentColor = MonoWhite,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(20.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text("Link & Snippet Scanner", style = MaterialTheme.typography.titleLarge, color = MonoWhite)
      Text(
        "Paste any message, caption, or shared text block to scan and isolate downloadable links.",
        style = MaterialTheme.typography.bodyMedium,
        color = MonoMuted,
      )
      OutlinedTextField(
        value = rawText,
        onValueChange = { rawText = it },
        label = { Text("Text containing URLs") },
        minLines = 3,
        maxLines = 5,
        colors = monoTextFieldColors(),
        modifier = Modifier.fillMaxWidth(),
      )
      if (detected.isEmpty()) {
        Text("No http/https URLs detected yet.", style = MaterialTheme.typography.bodyMedium, color = MonoMuted)
      } else {
        detected.forEach { url ->
          Surface(
            modifier =
              Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable {
                  onDismiss()
                  onPickUrl(url)
                },
            shape = RoundedCornerShape(14.dp),
            color = MonoCardElevated,
          ) {
            Row(
              modifier = Modifier.padding(12.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(Icons.Rounded.Link, contentDescription = null, tint = MonoWhite, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(10.dp))
              Text(
                text = url,
                style = MaterialTheme.typography.bodyMedium,
                color = MonoWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
              )
              Icon(Icons.Rounded.Download, contentDescription = "Use link", tint = MonoWhite, modifier = Modifier.size(18.dp))
            }
          }
        }
      }
      Spacer(modifier = Modifier.height(10.dp))
    }
  }
}

@Composable
fun CandidatePickerDialog(
  resolution: LinkResolutionResult,
  onSelectCandidate: (MediaCandidate) -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MonoCard,
    title = { Text("Choose Stream (${resolution.platform})", color = MonoWhite) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(resolution.title, style = MaterialTheme.typography.bodyMedium, color = MonoMuted, maxLines = 2)
        resolution.candidates.forEach { candidate ->
          Surface(
            modifier =
              Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable { onSelectCandidate(candidate) },
            shape = RoundedCornerShape(14.dp),
            color = MonoCardElevated,
          ) {
            Row(
              modifier = Modifier.padding(12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(candidate.label, style = MaterialTheme.typography.titleMedium, color = MonoWhite)
                Text(candidate.mimeType, style = MaterialTheme.typography.bodyMedium, color = MonoMuted)
              }
              Icon(Icons.Rounded.Download, contentDescription = "Download", tint = MonoWhite)
            }
          }
        }
      }
    },
    confirmButton = {},
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel", color = MonoMuted) }
    },
  )
}

@Composable
fun MediaPreviewDialog(
  item: SavedMediaEntity,
  onToggleFavorite: () -> Unit,
  onExport: () -> Unit,
  onShare: () -> Unit,
  onDismiss: () -> Unit,
) {
  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      modifier = Modifier.fillMaxSize().padding(14.dp),
      shape = RoundedCornerShape(24.dp),
      color = MonoBlack,
      border = BorderStroke(1.dp, MonoBorder),
    ) {
      Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = item.fileName,
              style = MaterialTheme.typography.titleMedium,
              color = MonoWhite,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = "${item.platform} • ${MonoSaveViewModel.formatByteSize(item.fileSizeBytes)}",
              style = MaterialTheme.typography.bodyMedium,
              color = MonoMuted,
            )
          }
          Row {
            IconButton(onClick = onToggleFavorite) {
              Icon(
                imageVector = if (item.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                contentDescription = "Favorite",
                tint = MonoWhite,
              )
            }
            IconButton(onClick = onDismiss) {
              Icon(Icons.Rounded.Close, contentDescription = "Close preview", tint = MonoWhite)
            }
          }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Box(
          modifier =
            Modifier
              .weight(1f)
              .fillMaxWidth()
              .clip(RoundedCornerShape(18.dp))
              .background(MonoCard),
          contentAlignment = Alignment.Center,
        ) {
          val localFile = File(item.localFilePath)
          if (!localFile.exists()) {
            Text("Local file missing.", color = MonoMuted)
          } else {
            when (item.resolvedMediaType()) {
              MediaType.IMAGE -> {
                Image(
                  painter = rememberAsyncImagePainter(localFile),
                  contentDescription = item.fileName,
                  contentScale = ContentScale.Fit,
                  modifier = Modifier.fillMaxSize().padding(8.dp),
                )
              }
              MediaType.VIDEO -> {
                AndroidView(
                  factory = { ctx ->
                    VideoView(ctx).apply {
                      setVideoPath(localFile.absolutePath)
                      val controller = MediaController(ctx)
                      controller.setAnchorView(this)
                      setMediaController(controller)
                      setOnPreparedListener { mp ->
                        mp.isLooping = true
                        start()
                      }
                    }
                  },
                  modifier = Modifier.fillMaxSize(),
                )
              }
              MediaType.AUDIO -> {
                AudioPlayerPanel(file = localFile, title = item.title)
              }
              MediaType.PDF -> {
                PdfInlineViewer(file = localFile)
              }
            }
          }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedButton(
            onClick = onExport,
            border = BorderStroke(1.dp, MonoBorder),
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier.weight(1f).height(48.dp),
          ) {
            Icon(Icons.Rounded.SaveAlt, contentDescription = null, tint = MonoWhite, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Save to Device", color = MonoWhite)
          }
          Button(
            onClick = onShare,
            colors = ButtonDefaults.buttonColors(containerColor = MonoActionButton, contentColor = MonoWhite),
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier.weight(1f).height(48.dp),
          ) {
            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Share")
          }
        }
      }
    }
  }
}

@Composable
private fun AudioPlayerPanel(file: File, title: String) {
  var isPlaying by remember { mutableStateOf(false) }
  var progress by remember { mutableIntStateOf(0) }
  var duration by remember { mutableIntStateOf(1) }
  val player = remember(file.absolutePath) { MediaPlayer() }

  DisposableEffect(file.absolutePath) {
    runCatching {
      player.setDataSource(file.absolutePath)
      player.prepare()
      duration = player.duration.coerceAtLeast(1)
      player.setOnCompletionListener { isPlaying = false }
    }
    onDispose {
      runCatching {
        if (player.isPlaying) player.stop()
        player.release()
      }
    }
  }

  LaunchedEffect(isPlaying) {
    while (isPlaying) {
      progress = runCatching { player.currentPosition }.getOrDefault(0)
      kotlinx.coroutines.delay(250)
    }
  }

  Column(
    modifier = Modifier.fillMaxWidth().padding(24.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    Surface(modifier = Modifier.size(72.dp), shape = CircleShape, color = MonoCardElevated) {
      Box(contentAlignment = Alignment.Center) {
        Icon(Icons.Outlined.AudioFile, contentDescription = null, tint = MonoWhite, modifier = Modifier.size(34.dp))
      }
    }
    Text(title, style = MaterialTheme.typography.titleMedium, color = MonoWhite)
    Slider(
      value = progress.toFloat().coerceIn(0f, duration.toFloat()),
      onValueChange = { pos ->
        progress = pos.toInt()
        runCatching { player.seekTo(progress) }
      },
      valueRange = 0f..duration.toFloat(),
      colors = SliderDefaults.colors(thumbColor = MonoWhite, activeTrackColor = MonoWhite),
    )
    Button(
      onClick = {
        runCatching {
          if (player.isPlaying) {
            player.pause()
            isPlaying = false
          } else {
            player.start()
            isPlaying = true
          }
        }
      },
      colors = ButtonDefaults.buttonColors(containerColor = MonoWhite, contentColor = MonoBlack),
      shape = CircleShape,
      modifier = Modifier.size(56.dp),
    ) {
      Icon(
        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
        contentDescription = if (isPlaying) "Pause" else "Play",
      )
    }
  }
}

@Composable
private fun PdfInlineViewer(file: File) {
  var pageIndex by remember { mutableIntStateOf(0) }
  var pageCount by remember { mutableIntStateOf(0) }
  var bitmap by remember { mutableStateOf<Bitmap?>(null) }

  LaunchedEffect(file.absolutePath, pageIndex) {
    withContext(Dispatchers.IO) {
      runCatching {
        val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        pfd.use { descriptor ->
          PdfRenderer(descriptor).use { renderer ->
            pageCount = renderer.pageCount
            if (pageCount > 0) {
              val safeIndex = pageIndex.coerceIn(0, pageCount - 1)
              renderer.openPage(safeIndex).use { page ->
                val w = 900
                val h = ((w * page.height.toFloat()) / page.width).toInt().coerceAtLeast(1)
                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                android.graphics.Canvas(bmp).drawColor(android.graphics.Color.WHITE)
                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                bitmap = bmp
              }
            }
          }
        }
      }
    }
  }

  Column(modifier = Modifier.fillMaxSize().padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
      bitmap?.let { bmp ->
        Image(
          bitmap = bmp.asImageBitmap(),
          contentDescription = "PDF Page ${pageIndex + 1}",
          contentScale = ContentScale.Fit,
          modifier = Modifier.fillMaxSize(),
        )
      } ?: Text("Loading PDF…", color = MonoMuted)
    }
    if (pageCount > 1) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(onClick = { if (pageIndex > 0) pageIndex-- }, enabled = pageIndex > 0) {
          Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous page", tint = MonoWhite)
        }
        Text("Page ${pageIndex + 1} / $pageCount", color = MonoWhite, style = MaterialTheme.typography.bodyMedium)
        IconButton(onClick = { if (pageIndex < pageCount - 1) pageIndex++ }, enabled = pageIndex < pageCount - 1) {
          Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next page", tint = MonoWhite)
        }
      }
    }
  }
}
