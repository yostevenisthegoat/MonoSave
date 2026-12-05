package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.rememberAsyncImagePainter
import com.example.data.model.SavedMediaEntity
import com.example.data.tools.ImageOutputFormat
import com.example.data.tools.PdfPagePreset
import com.example.ui.DiagnosticsUiState
import com.example.ui.ImageConverterUiState
import com.example.ui.ImagesToPdfUiState
import com.example.ui.MonoSaveViewModel
import com.example.ui.PdfToImagesUiState
import com.example.ui.ResolverUiState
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

@Composable
private fun ToolScaffold(
  title: String,
  subtitle: String,
  onBack: () -> Unit,
  content: @Composable () -> Unit,
) {
  BackHandler(onBack = onBack)
  Column(
    modifier =
      Modifier
        .fillMaxSize()
        .background(MonoBlack)
        .statusBarsPadding()
        .navigationBarsPadding(),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().widthIn(max = 680.dp).padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(onClick = onBack, modifier = Modifier.testTag("tool_back_button")) {
        Icon(
          imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
          contentDescription = "Back",
          tint = MonoWhite,
        )
      }
      Spacer(modifier = Modifier.width(6.dp))
      Column {
        Text(text = title, style = MaterialTheme.typography.titleLarge, color = MonoWhite)
        Text(text = subtitle, style = MaterialTheme.typography.bodyMedium, color = MonoMuted)
      }
    }
    Box(modifier = Modifier.weight(1f).fillMaxWidth().widthIn(max = 680.dp)) {
      content()
    }
  }
}

@Composable
fun UrlResolverScreen(
  state: ResolverUiState,
  onInputChange: (String) -> Unit,
  onResolve: () -> Unit,
  onSendToDownload: (String) -> Unit,
  onBack: () -> Unit,
) {
  ToolScaffold(
    title = "URL & Shortlink Resolver",
    subtitle = "Trace redirects & uncover direct media streams",
    onBack = onBack,
  ) {
    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        OutlinedTextField(
          value = state.inputUrl,
          onValueChange = onInputChange,
          label = { Text("Wrapped or shortened URL") },
          placeholder = { Text("https://bit.ly/... or https://...") },
          singleLine = true,
          colors = monoTextFieldColors(),
          modifier = Modifier.fillMaxWidth().testTag("resolver_input"),
        )
        Spacer(modifier = Modifier.height(12.dp))
        Button(
          onClick = onResolve,
          enabled = !state.isLoading,
          colors = ButtonDefaults.buttonColors(containerColor = MonoWhite, contentColor = MonoBlack),
          shape = RoundedCornerShape(24.dp),
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("resolver_run_button"),
        ) {
          if (state.isLoading) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = MonoBlack, strokeWidth = 2.dp)
            Spacer(modifier = Modifier.width(8.dp))
          }
          Text(if (state.isLoading) "Tracing Redirects…" else "Resolve Link")
        }
      }

      if (state.error != null) {
        item {
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = MonoCard,
            border = BorderStroke(1.dp, MonoError),
          ) {
            Text(
              text = state.error,
              color = MonoError,
              style = MaterialTheme.typography.bodyMedium,
              modifier = Modifier.padding(14.dp),
            )
          }
        }
      }

      state.result?.let { res ->
        item {
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = MonoCard,
            border = BorderStroke(1.dp, MonoBorder),
          ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Text("Destination Summary", style = MaterialTheme.typography.titleMedium, color = MonoWhite)
              Text("Platform: ${res.platform}", style = MaterialTheme.typography.bodyMedium, color = MonoOffWhite)
              Text("Title: ${res.title}", style = MaterialTheme.typography.bodyMedium, color = MonoMuted)
              Text("Final URL: ${res.finalUrl}", style = MaterialTheme.typography.bodyMedium, color = MonoOffWhite)
              Button(
                onClick = { onSendToDownload(res.finalUrl) },
                colors = ButtonDefaults.buttonColors(containerColor = MonoActionButton, contentColor = MonoWhite),
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Download Final URL")
              }
            }
          }
        }

        if (res.decodedTargets.isNotEmpty()) {
          item {
            Surface(
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(18.dp),
              color = MonoCard,
              border = BorderStroke(1.dp, MonoBorder),
            ) {
              Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Decoded Embedded Targets", style = MaterialTheme.typography.titleMedium, color = MonoWhite)
                res.decodedTargets.forEach { target ->
                  Text(target, style = MaterialTheme.typography.bodyMedium, color = MonoSuccess)
                }
              }
            }
          }
        }

        item {
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = MonoCard,
            border = BorderStroke(1.dp, MonoBorder),
          ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Text(
                "Redirect Chain (${res.redirectChain.size} hops)",
                style = MaterialTheme.typography.titleMedium,
                color = MonoWhite,
              )
              res.redirectChain.forEachIndexed { idx, hop ->
                Text(
                  text = "${idx + 1}. $hop",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MonoMuted,
                )
              }
            }
          }
        }

        if (res.candidates.isNotEmpty()) {
          item {
            Surface(
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(18.dp),
              color = MonoCard,
              border = BorderStroke(1.dp, MonoBorder),
            ) {
              Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Discovered Media Streams", style = MaterialTheme.typography.titleMedium, color = MonoWhite)
                res.candidates.forEach { candidate ->
                  Surface(
                    modifier = Modifier.fillMaxWidth().clickable { onSendToDownload(candidate.url) },
                    shape = RoundedCornerShape(14.dp),
                    color = MonoCardElevated,
                  ) {
                    Row(
                      modifier = Modifier.fillMaxWidth().padding(12.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                      Column(modifier = Modifier.weight(1f)) {
                        Text(candidate.label, style = MaterialTheme.typography.titleMedium, color = MonoWhite)
                        Text(
                          candidate.url,
                          style = MaterialTheme.typography.bodyMedium,
                          color = MonoMuted,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                        )
                      }
                      Spacer(modifier = Modifier.width(8.dp))
                      Icon(Icons.Rounded.Download, contentDescription = "Download stream", tint = MonoWhite)
                    }
                  }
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
fun ImageConverterScreen(
  state: ImageConverterUiState,
  onPickImage: (Uri?) -> Unit,
  onFormatChange: (ImageOutputFormat) -> Unit,
  onQualityChange: (Int) -> Unit,
  onScaleChange: (Int) -> Unit,
  onConvert: () -> Unit,
  onOpenSaved: (SavedMediaEntity) -> Unit,
  onBack: () -> Unit,
) {
  val picker =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) onPickImage(uri)
    }

  ToolScaffold(
    title = "Image Converter & Resizer",
    subtitle = "Convert format, quality & dimensions offline",
    onBack = onBack,
  ) {
    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        Surface(
          modifier =
            Modifier
              .fillMaxWidth()
              .height(200.dp)
              .clip(RoundedCornerShape(20.dp))
              .clickable {
                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
              }
              .testTag("pick_image_convert"),
          shape = RoundedCornerShape(20.dp),
          color = MonoCard,
          border = BorderStroke(1.dp, MonoBorder),
        ) {
          if (state.selectedUri != null) {
            Image(
              painter = rememberAsyncImagePainter(state.selectedUri),
              contentDescription = "Selected image",
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize(),
            )
          } else {
            Column(
              modifier = Modifier.fillMaxSize(),
              verticalArrangement = Arrangement.Center,
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, tint = MonoWhite, modifier = Modifier.size(36.dp))
              Spacer(modifier = Modifier.height(8.dp))
              Text("Tap to pick a photo", style = MaterialTheme.typography.titleMedium, color = MonoWhite)
              Text("Uses zero-permission Android Photo Picker", style = MaterialTheme.typography.bodyMedium, color = MonoMuted)
            }
          }
        }
      }

      item {
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(18.dp),
          color = MonoCard,
          border = BorderStroke(1.dp, MonoBorder),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("Output Format", style = MaterialTheme.typography.titleMedium, color = MonoWhite)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              ImageOutputFormat.entries.forEach { fmt ->
                val selected = fmt == state.format
                Surface(
                  modifier =
                    Modifier
                      .weight(1f)
                      .clip(RoundedCornerShape(14.dp))
                      .clickable { onFormatChange(fmt) },
                  shape = RoundedCornerShape(14.dp),
                  color = if (selected) MonoWhite else MonoCardElevated,
                ) {
                  Box(modifier = Modifier.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                    Text(
                      fmt.label,
                      style = MaterialTheme.typography.labelLarge,
                      color = if (selected) MonoBlack else MonoWhite,
                    )
                  }
                }
              }
            }

            Column {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Quality", style = MaterialTheme.typography.bodyMedium, color = MonoOffWhite)
                Text("${state.quality}%", style = MaterialTheme.typography.bodyMedium, color = MonoMuted)
              }
              Slider(
                value = state.quality.toFloat(),
                onValueChange = { onQualityChange(it.toInt()) },
                valueRange = 20f..100f,
                colors = SliderDefaults.colors(thumbColor = MonoWhite, activeTrackColor = MonoWhite),
              )
            }

            Column {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Scale Resolution", style = MaterialTheme.typography.bodyMedium, color = MonoOffWhite)
                Text("${state.scalePercent}%", style = MaterialTheme.typography.bodyMedium, color = MonoMuted)
              }
              Slider(
                value = state.scalePercent.toFloat(),
                onValueChange = { onScaleChange(it.toInt()) },
                valueRange = 25f..100f,
                colors = SliderDefaults.colors(thumbColor = MonoWhite, activeTrackColor = MonoWhite),
              )
            }

            Button(
              onClick = onConvert,
              enabled = state.selectedUri != null && !state.isProcessing,
              colors = ButtonDefaults.buttonColors(containerColor = MonoWhite, contentColor = MonoBlack),
              shape = RoundedCornerShape(24.dp),
              modifier = Modifier.fillMaxWidth().height(50.dp).testTag("convert_image_button"),
            ) {
              if (state.isProcessing) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = MonoBlack, strokeWidth = 2.dp)
                Spacer(modifier = Modifier.width(8.dp))
              }
              Text(if (state.isProcessing) "Processing…" else "Convert & Save to Library")
            }
          }
        }
      }

      if (state.error != null) {
        item {
          Text(state.error, color = MonoError, style = MaterialTheme.typography.bodyMedium)
        }
      }

      state.savedItem?.let { saved ->
        item {
          SavedResultBanner(item = saved, onOpen = { onOpenSaved(saved) })
        }
      }
    }
  }
}

@Composable
fun ImagesToPdfScreen(
  state: ImagesToPdfUiState,
  onAddImages: (List<Uri>) -> Unit,
  onRemoveImage: (Int) -> Unit,
  onMoveImage: (Int, Int) -> Unit,
  onNameChange: (String) -> Unit,
  onPresetChange: (PdfPagePreset) -> Unit,
  onCreatePdf: () -> Unit,
  onOpenSaved: (SavedMediaEntity) -> Unit,
  onBack: () -> Unit,
) {
  val multiPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(20)) { uris ->
      if (uris.isNotEmpty()) onAddImages(uris)
    }

  ToolScaffold(
    title = "Images to PDF",
    subtitle = "Combine photos into a clean local PDF",
    onBack = onBack,
  ) {
    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        OutlinedButton(
          onClick = {
            multiPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
          },
          border = BorderStroke(1.dp, MonoBorder),
          shape = RoundedCornerShape(18.dp),
          modifier = Modifier.fillMaxWidth().height(52.dp).testTag("pick_images_for_pdf"),
        ) {
          Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, tint = MonoWhite)
          Spacer(modifier = Modifier.width(8.dp))
          Text("Add Photos (${state.selectedUris.size} selected)", color = MonoWhite)
        }
      }

      item {
        OutlinedTextField(
          value = state.documentName,
          onValueChange = onNameChange,
          label = { Text("PDF File Name") },
          singleLine = true,
          colors = monoTextFieldColors(),
          modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          PdfPagePreset.entries.forEach { preset ->
            val selected = preset == state.preset
            Surface(
              modifier =
                Modifier
                  .weight(1f)
                  .clip(RoundedCornerShape(14.dp))
                  .clickable { onPresetChange(preset) },
              shape = RoundedCornerShape(14.dp),
              color = if (selected) MonoWhite else MonoCard,
              border = BorderStroke(1.dp, MonoBorder),
            ) {
              Box(modifier = Modifier.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                Text(preset.label, color = if (selected) MonoBlack else MonoWhite, style = MaterialTheme.typography.labelLarge)
              }
            }
          }
        }
      }

      itemsIndexed(state.selectedUris) { index, uri ->
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(16.dp),
          color = MonoCard,
          border = BorderStroke(1.dp, MonoBorder),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Image(
              painter = rememberAsyncImagePainter(uri),
              contentDescription = "Page ${index + 1}",
              contentScale = ContentScale.Crop,
              modifier = Modifier.size(56.dp).clip(RoundedCornerShape(10.dp)),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text("Page ${index + 1}", style = MaterialTheme.typography.titleMedium, color = MonoWhite, modifier = Modifier.weight(1f))
            IconButton(onClick = { onMoveImage(index, index - 1) }, enabled = index > 0) {
              Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move up", tint = if (index > 0) MonoWhite else MonoMuted)
            }
            IconButton(onClick = { onMoveImage(index, index + 1) }, enabled = index < state.selectedUris.lastIndex) {
              Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move down", tint = if (index < state.selectedUris.lastIndex) MonoWhite else MonoMuted)
            }
            IconButton(onClick = { onRemoveImage(index) }) {
              Icon(Icons.Rounded.Close, contentDescription = "Remove", tint = MonoError)
            }
          }
        }
      }

      item {
        Button(
          onClick = onCreatePdf,
          enabled = state.selectedUris.isNotEmpty() && !state.isProcessing,
          colors = ButtonDefaults.buttonColors(containerColor = MonoWhite, contentColor = MonoBlack),
          shape = RoundedCornerShape(24.dp),
          modifier = Modifier.fillMaxWidth().height(50.dp).testTag("create_pdf_button"),
        ) {
          if (state.isProcessing) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = MonoBlack, strokeWidth = 2.dp)
            Spacer(modifier = Modifier.width(8.dp))
          }
          Text(if (state.isProcessing) "Building PDF…" else "Create PDF & Save")
        }
      }

      if (state.error != null) {
        item { Text(state.error, color = MonoError, style = MaterialTheme.typography.bodyMedium) }
      }

      state.savedItem?.let { saved ->
        item { SavedResultBanner(item = saved, onOpen = { onOpenSaved(saved) }) }
      }
    }
  }
}

@Composable
fun PdfToImagesScreen(
  state: PdfToImagesUiState,
  onPickPdf: (Uri) -> Unit,
  onTogglePage: (Int) -> Unit,
  onSelectAll: (Boolean) -> Unit,
  onFormatChange: (ImageOutputFormat) -> Unit,
  onExportPages: () -> Unit,
  onOpenSaved: (SavedMediaEntity) -> Unit,
  onBack: () -> Unit,
) {
  val docLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) onPickPdf(uri)
    }

  ToolScaffold(
    title = "PDF to Images",
    subtitle = "Render PDF pages into local PNG, JPG or WebP files",
    onBack = onBack,
  ) {
    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        OutlinedButton(
          onClick = { docLauncher.launch(arrayOf("application/pdf")) },
          border = BorderStroke(1.dp, MonoBorder),
          shape = RoundedCornerShape(18.dp),
          modifier = Modifier.fillMaxWidth().height(52.dp).testTag("pick_pdf_button"),
        ) {
          Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, tint = MonoWhite)
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            if (state.selectedPdfUri == null) "Select PDF Document"
            else "Change PDF (${state.pageCount} pages)",
            color = MonoWhite,
          )
        }
      }

      if (state.isLoadingPreview) {
        item {
          Row(verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = MonoWhite, strokeWidth = 2.dp)
            Spacer(modifier = Modifier.width(10.dp))
            Text("Rendering page previews…", color = MonoMuted)
          }
        }
      }

      if (state.pages.isNotEmpty()) {
        item {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              "Select Pages (${state.pages.count { it.selected }}/${state.pageCount})",
              style = MaterialTheme.typography.titleMedium,
              color = MonoWhite,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
              Text(
                "All",
                color = MonoWhite,
                modifier = Modifier.clickable { onSelectAll(true) }.padding(4.dp),
              )
              Text(
                "None",
                color = MonoMuted,
                modifier = Modifier.clickable { onSelectAll(false) }.padding(4.dp),
              )
            }
          }
          Spacer(modifier = Modifier.height(10.dp))
          LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            itemsIndexed(state.pages) { _, page ->
              Surface(
                modifier =
                  Modifier
                    .width(110.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onTogglePage(page.index) },
                shape = RoundedCornerShape(14.dp),
                color = MonoCard,
                border = BorderStroke(2.dp, if (page.selected) MonoWhite else MonoBorder),
              ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(6.dp)) {
                  if (page.bitmap != null) {
                    Image(
                      bitmap = page.bitmap.asImageBitmap(),
                      contentDescription = "Page ${page.index + 1}",
                      modifier = Modifier.fillMaxWidth().height(130.dp).clip(RoundedCornerShape(10.dp)),
                      contentScale = ContentScale.Crop,
                    )
                  } else {
                    Box(
                      modifier = Modifier.fillMaxWidth().height(130.dp).background(MonoCardElevated),
                      contentAlignment = Alignment.Center,
                    ) {
                      Text("P${page.index + 1}", color = MonoWhite)
                    }
                  }
                  Spacer(modifier = Modifier.height(6.dp))
                  Text(
                    "Page ${page.index + 1}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (page.selected) MonoWhite else MonoMuted,
                  )
                }
              }
            }
          }
        }

        item {
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ImageOutputFormat.entries.forEach { fmt ->
              val selected = fmt == state.format
              Surface(
                modifier =
                  Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onFormatChange(fmt) },
                shape = RoundedCornerShape(14.dp),
                color = if (selected) MonoWhite else MonoCard,
                border = BorderStroke(1.dp, MonoBorder),
              ) {
                Box(modifier = Modifier.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                  Text(fmt.label, color = if (selected) MonoBlack else MonoWhite, style = MaterialTheme.typography.labelLarge)
                }
              }
            }
          }
          Spacer(modifier = Modifier.height(12.dp))
          Button(
            onClick = onExportPages,
            enabled = !state.isProcessing && state.pages.any { it.selected },
            colors = ButtonDefaults.buttonColors(containerColor = MonoWhite, contentColor = MonoBlack),
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("export_pdf_pages_button"),
          ) {
            if (state.isProcessing) {
              CircularProgressIndicator(modifier = Modifier.size(18.dp), color = MonoBlack, strokeWidth = 2.dp)
              Spacer(modifier = Modifier.width(8.dp))
            }
            Text(if (state.isProcessing) "Exporting Pages…" else "Export Selected Pages")
          }
        }
      }

      if (state.error != null) {
        item { Text(state.error, color = MonoError, style = MaterialTheme.typography.bodyMedium) }
      }

      if (state.savedItems.isNotEmpty()) {
        item {
          SavedResultBanner(
            item = state.savedItems.first(),
            customText = "Exported ${state.savedItems.size} page images to Library",
            onOpen = { onOpenSaved(state.savedItems.first()) },
          )
        }
      }
    }
  }
}

@Composable
fun DiagnosticsScreen(
  state: DiagnosticsUiState,
  onRunCheck: () -> Unit,
  onClearCache: () -> Unit,
  onBack: () -> Unit,
) {
  ToolScaffold(
    title = "Diagnostics",
    subtitle = "System health, network & local storage check",
    onBack = onBack,
  ) {
    Column(
      modifier = Modifier.fillMaxSize().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MonoCard,
        border = BorderStroke(1.dp, MonoBorder),
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Connectivity & Parser Engine", style = MaterialTheme.typography.titleMedium, color = MonoWhite)
          Text(
            text = state.networkMessage,
            style = MaterialTheme.typography.bodyMedium,
            color =
              when (state.networkOk) {
                true -> MonoSuccess
                false -> MonoError
                null -> MonoMuted
              },
          )
          Text(
            text =
              if (state.customServerConfigured) "Custom Server URL: Configured"
              else "Custom Server URL: Not set (using public parser)",
            style = MaterialTheme.typography.bodyMedium,
            color = MonoMuted,
          )
        }
      }

      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MonoCard,
        border = BorderStroke(1.dp, MonoBorder),
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Local Storage", style = MaterialTheme.typography.titleMedium, color = MonoWhite)
          Text("Saved items: ${state.totalSavesCount}", style = MaterialTheme.typography.bodyMedium, color = MonoOffWhite)
          Text(
            "App media footprint: ${MonoSaveViewModel.formatByteSize(state.storageUsedBytes)}",
            style = MaterialTheme.typography.bodyMedium,
            color = MonoMuted,
          )
        }
      }

      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(
          onClick = onRunCheck,
          enabled = !state.isRunning,
          colors = ButtonDefaults.buttonColors(containerColor = MonoWhite, contentColor = MonoBlack),
          shape = RoundedCornerShape(22.dp),
          modifier = Modifier.weight(1f).height(48.dp),
        ) {
          Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(if (state.isRunning) "Checking…" else "Run Check")
        }
        OutlinedButton(
          onClick = onClearCache,
          border = BorderStroke(1.dp, MonoBorder),
          shape = RoundedCornerShape(22.dp),
          modifier = Modifier.weight(1f).height(48.dp),
        ) {
          Icon(Icons.Rounded.DeleteSweep, contentDescription = null, tint = MonoWhite, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Clear Cache", color = MonoWhite)
        }
      }
    }
  }
}

@Composable
private fun SavedResultBanner(
  item: SavedMediaEntity,
  customText: String? = null,
  onOpen: () -> Unit,
) {
  Surface(
    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = onOpen),
    shape = RoundedCornerShape(16.dp),
    color = MonoCardElevated,
    border = BorderStroke(1.dp, MonoSuccess),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MonoSuccess)
        Spacer(modifier = Modifier.width(10.dp))
        Text(
          text = customText ?: "Saved ${item.fileName} • Tap to preview",
          style = MaterialTheme.typography.bodyMedium,
          color = MonoWhite,
        )
      }
    }
  }
}

@Composable
fun monoTextFieldColors() =
  OutlinedTextFieldDefaults.colors(
    focusedTextColor = MonoWhite,
    unfocusedTextColor = MonoWhite,
    focusedBorderColor = MonoWhite,
    unfocusedBorderColor = MonoBorder,
    focusedLabelColor = MonoWhite,
    unfocusedLabelColor = MonoMuted,
    cursorColor = MonoWhite,
  )
