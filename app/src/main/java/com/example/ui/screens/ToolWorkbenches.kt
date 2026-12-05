package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.network.StreamOption
import com.example.ui.DiagnosticsUiState
import com.example.ui.MonoSaveViewModel
import com.example.ui.ResolverUiState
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
      modifier =
        Modifier
          .fillMaxWidth()
          .widthIn(max = 680.dp)
          .padding(horizontal = 12.dp, vertical = 10.dp),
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
  onDownloadStream: (String, StreamOption) -> Unit,
  onBack: () -> Unit,
) {
  ToolScaffold(
    title = "URL & Stream Inspector",
    subtitle = "Resolve redirects, inspect metadata & download streams",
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
          label = { Text("Media or shortlink URL") },
          placeholder = { Text("https://...") },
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
          Text(if (state.isLoading) "Resolving Streams…" else "Inspect Link")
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

      state.info?.let { info ->
        item {
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = MonoCard,
            border = BorderStroke(1.dp, MonoBorder),
          ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Text("Media Summary", style = MaterialTheme.typography.titleMedium, color = MonoWhite)
              Text("Platform: ${info.platform}", style = MaterialTheme.typography.bodyMedium, color = MonoOffWhite)
              Text("Title: ${info.title}", style = MaterialTheme.typography.bodyMedium, color = MonoMuted)
              if (!info.uploader.isNullOrBlank()) {
                Text("Creator: ${info.uploader}", style = MaterialTheme.typography.bodyMedium, color = MonoMuted)
              }
              if (info.durationSeconds > 0) {
                Text(
                  "Duration: ${MonoSaveViewModel.formatDurationSeconds(info.durationSeconds)}",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MonoMuted,
                )
              }
              Text(
                "Resolved URL: ${info.resolvedUrl}",
                style = MaterialTheme.typography.bodyMedium,
                color = MonoOffWhite,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
              )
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
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
              Text("Available Streams (${info.streams.size})", style = MaterialTheme.typography.titleMedium, color = MonoWhite)
              info.streams.forEach { stream ->
                Surface(
                  modifier =
                    Modifier
                      .fillMaxWidth()
                      .clip(RoundedCornerShape(14.dp))
                      .clickable { onDownloadStream(info.resolvedUrl, stream) },
                  shape = RoundedCornerShape(14.dp),
                  color = MonoCardElevated,
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                  ) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(stream.label, style = MaterialTheme.typography.titleMedium, color = MonoWhite)
                      Text(stream.mimeType, style = MaterialTheme.typography.bodyMedium, color = MonoMuted)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(Icons.Rounded.Download, contentDescription = "Download ${stream.label}", tint = MonoWhite)
                  }
                }
              }
            }
          }
        }

        if (info.decodedTargets.isNotEmpty()) {
          item {
            Surface(
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(18.dp),
              color = MonoCard,
              border = BorderStroke(1.dp, MonoBorder),
            ) {
              Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Decoded Embedded Targets", style = MaterialTheme.typography.titleMedium, color = MonoWhite)
                info.decodedTargets.forEach { target ->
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
                "Redirect Chain (${info.redirectChain.size} hops)",
                style = MaterialTheme.typography.titleMedium,
                color = MonoWhite,
              )
              info.redirectChain.forEachIndexed { idx, hop ->
                Text(
                  text = "${idx + 1}. $hop",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MonoMuted,
                )
              }
            }
          }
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
    subtitle = "MonoSave connectivity, endpoint & storage status",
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
          Text("Online Connection & Resolvers", style = MaterialTheme.typography.titleMedium, color = MonoWhite)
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
              if (state.customEndpointConfigured) "Remote Endpoint: Configured"
              else "Remote Endpoint: Default MonoSave cloud extractors",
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
          Text("Saved Library Storage", style = MaterialTheme.typography.titleMedium, color = MonoWhite)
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
          modifier = Modifier.weight(1f).height(48.dp).testTag("diagnostics_run_button"),
        ) {
          Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(if (state.isRunning) "Checking…" else "Run Check")
        }
        OutlinedButton(
          onClick = onClearCache,
          border = BorderStroke(1.dp, MonoBorder),
          shape = RoundedCornerShape(22.dp),
          modifier = Modifier.weight(1f).height(48.dp).testTag("diagnostics_clear_cache_button"),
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
