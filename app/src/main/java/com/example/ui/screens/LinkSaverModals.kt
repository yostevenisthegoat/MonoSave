package com.example.ui.screens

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.NetworkCheck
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.rememberAsyncImagePainter
import com.example.data.model.AutoCategorizer
import com.example.data.model.LinkCollectionEntity
import com.example.data.model.LinkHealthStatus
import com.example.data.model.LinkLifecycleStatus
import com.example.data.model.ReadingStatus
import com.example.data.model.SavedLinkEntity
import com.example.ui.DuplicateLinkPrompt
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
fun ShareIntakeDialog(
  sharedUrl: String,
  onSaveLink: () -> Unit,
  onDownloadMedia: () -> Unit,
  onBoth: () -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MonoCard,
    title = { Text("Shared Link Detected", color = MonoWhite) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = sharedUrl,
          style = MaterialTheme.typography.bodyMedium,
          color = MonoOffWhite,
          maxLines = 3,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = "Choose how MonoSave should handle this shared URL:",
          style = MaterialTheme.typography.bodyMedium,
          color = MonoMuted,
        )
        Surface(
          modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onSaveLink),
          shape = RoundedCornerShape(14.dp),
          color = MonoCardElevated,
          border = BorderStroke(1.dp, MonoBorder),
        ) {
          Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, tint = MonoWhite)
            Spacer(modifier = Modifier.width(10.dp))
            Column {
              Text("Save to Link Saver", style = MaterialTheme.typography.titleMedium, color = MonoWhite)
              Text("Fetch title, thumbnail & description", style = MaterialTheme.typography.bodyMedium, color = MonoMuted)
            }
          }
        }
        Surface(
          modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onDownloadMedia),
          shape = RoundedCornerShape(14.dp),
          color = MonoCardElevated,
          border = BorderStroke(1.dp, MonoBorder),
        ) {
          Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Download, contentDescription = null, tint = MonoWhite)
            Spacer(modifier = Modifier.width(10.dp))
            Column {
              Text("Download Video / Audio", style = MaterialTheme.typography.titleMedium, color = MonoWhite)
              Text("Choose MP4 quality or MP3 / M4A audio", style = MaterialTheme.typography.bodyMedium, color = MonoMuted)
            }
          }
        }
        Surface(
          modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onBoth),
          shape = RoundedCornerShape(14.dp),
          color = MonoActionButton,
        ) {
          Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Star, contentDescription = null, tint = MonoWhite)
            Spacer(modifier = Modifier.width(10.dp))
            Column {
              Text("Save Link & Download Media", style = MaterialTheme.typography.titleMedium, color = MonoWhite)
              Text("Bookmark page + pick media stream", style = MaterialTheme.typography.bodyMedium, color = MonoOffWhite)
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
fun DuplicateLinkDialog(
  prompt: DuplicateLinkPrompt,
  onOpenExisting: () -> Unit,
  onSaveCopyAnyway: () -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MonoCard,
    title = { Text("Link Already Saved", color = MonoWhite) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "This URL matches an existing saved link in your library:",
          style = MaterialTheme.typography.bodyMedium,
          color = MonoMuted,
        )
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MonoCardElevated,
          border = BorderStroke(1.dp, MonoBorder),
        ) {
          Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(prompt.existing.title, style = MaterialTheme.typography.titleMedium, color = MonoWhite, maxLines = 2)
            Text(prompt.existing.url, style = MaterialTheme.typography.bodyMedium, color = MonoMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = onOpenExisting,
        colors = ButtonDefaults.buttonColors(containerColor = MonoWhite, contentColor = MonoBlack),
      ) {
        Text("Edit Existing")
      }
    },
    dismissButton = {
      Row {
        TextButton(onClick = onSaveCopyAnyway) { Text("Save Copy", color = MonoOffWhite) }
        TextButton(onClick = onDismiss) { Text("Cancel", color = MonoMuted) }
      }
    },
  )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LinkDetailAndEditSheet(
  link: SavedLinkEntity,
  collections: List<LinkCollectionEntity>,
  existingTags: List<String>,
  onSaveEdits: (
    title: String,
    description: String,
    notes: String,
    category: String,
    collectionId: Long?,
    tags: List<String>,
    readingStatus: ReadingStatus,
  ) -> Unit,
  onToggleFavorite: () -> Unit,
  onRefreshPreview: () -> Unit,
  onCheckHealth: () -> Unit,
  onOpenInBrowser: () -> Unit,
  onCopyUrl: () -> Unit,
  onShareUrl: () -> Unit,
  onDownloadMedia: () -> Unit,
  onArchiveOrRestore: () -> Unit,
  onTrashOrDelete: () -> Unit,
  onDismiss: () -> Unit,
) {
  var title by remember(link.id, link.title) { mutableStateOf(link.title) }
  var description by remember(link.id, link.description) { mutableStateOf(link.description) }
  var notes by remember(link.id, link.notes) { mutableStateOf(link.notes) }
  var category by remember(link.id, link.category) { mutableStateOf(link.category) }
  var collectionId by remember(link.id, link.collectionId) { mutableStateOf(link.collectionId) }
  var tags by remember(link.id, link.tagsCsv) { mutableStateOf(link.tagList()) }
  var tagDraft by remember { mutableStateOf("") }
  var readingStatus by remember(link.id, link.readingStatus) { mutableStateOf(link.resolvedReadingStatus()) }

  val collectionMap = remember(collections) { collections.associateBy { it.id } }
  val health = link.resolvedHealthStatus()
  val lifecycle = link.resolvedLifecycleStatus()

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    containerColor = MonoCard,
    contentColor = MonoWhite,
  ) {
    LazyColumn(
      modifier = Modifier.fillMaxWidth().heightIn(max = 660.dp).padding(horizontal = 18.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!link.faviconUrl.isNullOrBlank()) {
              Image(
                painter = rememberAsyncImagePainter(link.faviconUrl),
                contentDescription = link.domain,
                modifier = Modifier.size(22.dp).clip(CircleShape),
                contentScale = ContentScale.Crop,
              )
            }
            Text("${link.platformName} • ${link.domain}", style = MaterialTheme.typography.titleMedium, color = MonoOffWhite)
          }
          Row {
            IconButton(onClick = onToggleFavorite) {
              Icon(
                imageVector = if (link.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                contentDescription = "Favorite",
                tint = MonoWhite,
              )
            }
            IconButton(onClick = onRefreshPreview) {
              Icon(Icons.Outlined.Refresh, contentDescription = "Refresh preview", tint = MonoWhite)
            }
            IconButton(onClick = onCheckHealth) {
              Icon(Icons.Rounded.NetworkCheck, contentDescription = "Check link health", tint = MonoWhite)
            }
          }
        }
      }

      if (!link.thumbnailUrl.isNullOrBlank()) {
        item {
          Box(
            modifier = Modifier.fillMaxWidth().height(160.dp).clip(RoundedCornerShape(18.dp)).background(MonoCardElevated),
          ) {
            Image(
              painter = rememberAsyncImagePainter(link.thumbnailUrl),
              contentDescription = link.title,
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize(),
            )
          }
        }
      }

      item {
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(14.dp),
          color = MonoCardElevated,
        ) {
          Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(link.url, style = MaterialTheme.typography.bodyMedium, color = MonoOffWhite)
            val healthText =
              when (health) {
                LinkHealthStatus.HEALTHY -> "Reachable (${link.lastHttpCode ?: 200})"
                LinkHealthStatus.BROKEN -> "Broken (${link.lastHttpCode?.let { "HTTP $it" } ?: "Unreachable"})"
                LinkHealthStatus.UNKNOWN -> "Not checked yet"
              }
            Text(
              text = "Status: $healthText • Opens: ${link.openCount}",
              style = MaterialTheme.typography.labelSmall,
              color = if (health == LinkHealthStatus.BROKEN) MonoError else if (health == LinkHealthStatus.HEALTHY) MonoSuccess else MonoMuted,
            )
          }
        }
      }

      // Quick external actions
      item {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedButton(
            onClick = onOpenInBrowser,
            border = BorderStroke(1.dp, MonoBorder),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.weight(1f),
          ) {
            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, tint = MonoWhite, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Open", color = MonoWhite)
          }
          OutlinedButton(
            onClick = onCopyUrl,
            border = BorderStroke(1.dp, MonoBorder),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.weight(1f),
          ) {
            Icon(Icons.Outlined.ContentCopy, contentDescription = null, tint = MonoWhite, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Copy", color = MonoWhite)
          }
          OutlinedButton(
            onClick = onShareUrl,
            border = BorderStroke(1.dp, MonoBorder),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.weight(1f),
          ) {
            Icon(Icons.Rounded.Share, contentDescription = null, tint = MonoWhite, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Share", color = MonoWhite)
          }
        }
      }

      item {
        OutlinedButton(
          onClick = {
            onDismiss()
            onDownloadMedia()
          },
          border = BorderStroke(1.dp, MonoBorder),
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Icon(Icons.Rounded.Download, contentDescription = null, tint = MonoWhite, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Download Video / Audio from This Link", color = MonoWhite)
        }
      }

      // Title, Description, Notes
      item {
        OutlinedTextField(
          value = title,
          onValueChange = { title = it },
          label = { Text("Custom Title") },
          colors = monoTextFieldColors(),
          modifier = Modifier.fillMaxWidth().testTag("edit_link_title"),
        )
      }
      item {
        OutlinedTextField(
          value = description,
          onValueChange = { description = it },
          label = { Text("Description") },
          minLines = 2,
          maxLines = 4,
          colors = monoTextFieldColors(),
          modifier = Modifier.fillMaxWidth().testTag("edit_link_description"),
        )
      }
      item {
        OutlinedTextField(
          value = notes,
          onValueChange = { notes = it },
          label = { Text("Personal Notes") },
          placeholder = { Text("Add private thoughts, timestamps, or reminders…") },
          minLines = 2,
          maxLines = 4,
          colors = monoTextFieldColors(),
          modifier = Modifier.fillMaxWidth().testTag("edit_link_notes"),
        )
      }

      // Reading Status
      item {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text("Reading Status", style = MaterialTheme.typography.titleMedium, color = MonoWhite)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ReadingStatus.entries.forEach { st ->
              val sel = st == readingStatus
              Surface(
                modifier = Modifier.clip(RoundedCornerShape(16.dp)).clickable { readingStatus = st },
                shape = RoundedCornerShape(16.dp),
                color = if (sel) MonoWhite else MonoCardElevated,
                border = BorderStroke(1.dp, if (sel) MonoWhite else MonoBorder),
              ) {
                Text(
                  text = st.label,
                  style = MaterialTheme.typography.labelLarge,
                  color = if (sel) MonoBlack else MonoOffWhite,
                  modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                )
              }
            }
          }
        }
      }

      // Category
      item {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text("Category", style = MaterialTheme.typography.titleMedium, color = MonoWhite)
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            AutoCategorizer.presetCategories.forEach { cat ->
              val sel = cat == category
              Surface(
                modifier = Modifier.clip(RoundedCornerShape(14.dp)).clickable { category = cat },
                shape = RoundedCornerShape(14.dp),
                color = if (sel) MonoWhite else MonoCardElevated,
                border = BorderStroke(1.dp, if (sel) MonoWhite else MonoBorder),
              ) {
                Text(
                  text = cat,
                  style = MaterialTheme.typography.labelMedium,
                  color = if (sel) MonoBlack else MonoOffWhite,
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                )
              }
            }
          }
        }
      }

      // Collection
      item {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text("Collection Folder", style = MaterialTheme.typography.titleMedium, color = MonoWhite)
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            val noneSel = collectionId == null
            Surface(
              modifier = Modifier.clip(RoundedCornerShape(14.dp)).clickable { collectionId = null },
              shape = RoundedCornerShape(14.dp),
              color = if (noneSel) MonoWhite else MonoCardElevated,
              border = BorderStroke(1.dp, if (noneSel) MonoWhite else MonoBorder),
            ) {
              Text(
                text = "Unfiled",
                style = MaterialTheme.typography.labelMedium,
                color = if (noneSel) MonoBlack else MonoOffWhite,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
              )
            }
            collections.forEach { col ->
              val sel = collectionId == col.id
              Surface(
                modifier = Modifier.clip(RoundedCornerShape(14.dp)).clickable { collectionId = col.id },
                shape = RoundedCornerShape(14.dp),
                color = if (sel) MonoWhite else MonoCardElevated,
                border = BorderStroke(1.dp, if (sel) MonoWhite else MonoBorder),
              ) {
                Text(
                  text = buildCollectionBreadcrumb(col, collectionMap),
                  style = MaterialTheme.typography.labelMedium,
                  color = if (sel) MonoBlack else MonoOffWhite,
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                )
              }
            }
          }
        }
      }

      // Tags
      item {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Tags & Labels", style = MaterialTheme.typography.titleMedium, color = MonoWhite)
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
              value = tagDraft,
              onValueChange = { tagDraft = it },
              placeholder = { Text("Add tag…") },
              singleLine = true,
              colors = monoTextFieldColors(),
              modifier = Modifier.weight(1f),
            )
            Button(
              onClick = {
                val clean = tagDraft.trim()
                if (clean.isNotBlank() && tags.none { it.equals(clean, ignoreCase = true) }) {
                  tags = tags + clean
                  tagDraft = ""
                }
              },
              colors = ButtonDefaults.buttonColors(containerColor = MonoWhite, contentColor = MonoBlack),
            ) {
              Text("Add")
            }
          }
          if (tags.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              tags.forEach { t ->
                Surface(
                  modifier = Modifier.clip(RoundedCornerShape(14.dp)).clickable { tags = tags.filterNot { it == t } },
                  shape = RoundedCornerShape(14.dp),
                  color = MonoWhite,
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Text("#$t", style = MaterialTheme.typography.labelMedium, color = MonoBlack)
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(Icons.Rounded.Close, contentDescription = "Remove $t", tint = MonoBlack, modifier = Modifier.size(14.dp))
                  }
                }
              }
            }
          }
          val suggestions = existingTags.filter { cand -> tags.none { it.equals(cand, ignoreCase = true) } }
          if (suggestions.isNotEmpty()) {
            Row(
              modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              suggestions.take(10).forEach { sug ->
                Surface(
                  modifier = Modifier.clip(RoundedCornerShape(14.dp)).clickable { tags = tags + sug },
                  shape = RoundedCornerShape(14.dp),
                  color = MonoCardElevated,
                  border = BorderStroke(1.dp, MonoBorder),
                ) {
                  Text("+$sug", style = MaterialTheme.typography.labelSmall, color = MonoMuted, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
                }
              }
            }
          }
        }
      }

      // Save & Lifecycle controls
      item {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Button(
            onClick = { onSaveEdits(title, description, notes, category, collectionId, tags, readingStatus) },
            colors = ButtonDefaults.buttonColors(containerColor = MonoWhite, contentColor = MonoBlack),
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_link_edits_button"),
          ) {
            Text("Save Changes")
          }
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
              onClick = onArchiveOrRestore,
              border = BorderStroke(1.dp, MonoBorder),
              shape = RoundedCornerShape(18.dp),
              modifier = Modifier.weight(1f),
            ) {
              Text(if (lifecycle == LinkLifecycleStatus.ACTIVE) "Archive" else "Restore", color = MonoWhite)
            }
            OutlinedButton(
              onClick = onTrashOrDelete,
              border = BorderStroke(1.dp, MonoError.copy(alpha = 0.6f)),
              shape = RoundedCornerShape(18.dp),
              modifier = Modifier.weight(1f),
            ) {
              Text(if (lifecycle == LinkLifecycleStatus.TRASHED) "Delete Forever" else "Move to Trash", color = MonoError)
            }
          }
          Spacer(modifier = Modifier.height(16.dp))
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CollectionsManagerSheet(
  collections: List<LinkCollectionEntity>,
  onCreateCollection: (name: String, parentId: Long?) -> Unit,
  onDeleteCollection: (LinkCollectionEntity) -> Unit,
  onSelectCollection: (Long) -> Unit,
  onDismiss: () -> Unit,
) {
  var nameInput by remember { mutableStateOf("") }
  var selectedParentId by remember { mutableStateOf<Long?>(null) }
  val collectionMap = remember(collections) { collections.associateBy { it.id } }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    containerColor = MonoCard,
    contentColor = MonoWhite,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().heightIn(max = 600.dp).padding(horizontal = 18.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Outlined.CreateNewFolder, contentDescription = null, tint = MonoWhite)
        Spacer(modifier = Modifier.width(8.dp))
        Text("Collections & Nested Folders", style = MaterialTheme.typography.titleLarge, color = MonoWhite)
      }
      OutlinedTextField(
        value = nameInput,
        onValueChange = { nameInput = it },
        label = { Text("New collection or subcollection name") },
        singleLine = true,
        colors = monoTextFieldColors(),
        modifier = Modifier.fillMaxWidth().testTag("new_collection_input"),
      )
      Text("Parent Folder (Optional for Nested Collection):", style = MaterialTheme.typography.labelMedium, color = MonoMuted)
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Surface(
          modifier = Modifier.clip(RoundedCornerShape(14.dp)).clickable { selectedParentId = null },
          shape = RoundedCornerShape(14.dp),
          color = if (selectedParentId == null) MonoWhite else MonoCardElevated,
          border = BorderStroke(1.dp, MonoBorder),
        ) {
          Text(
            text = "Top-Level",
            style = MaterialTheme.typography.labelMedium,
            color = if (selectedParentId == null) MonoBlack else MonoOffWhite,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
          )
        }
        collections.forEach { col ->
          val sel = selectedParentId == col.id
          Surface(
            modifier = Modifier.clip(RoundedCornerShape(14.dp)).clickable { selectedParentId = col.id },
            shape = RoundedCornerShape(14.dp),
            color = if (sel) MonoWhite else MonoCardElevated,
            border = BorderStroke(1.dp, MonoBorder),
          ) {
            Text(
              text = buildCollectionBreadcrumb(col, collectionMap),
              style = MaterialTheme.typography.labelMedium,
              color = if (sel) MonoBlack else MonoOffWhite,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            )
          }
        }
      }
      Button(
        onClick = {
          if (nameInput.isNotBlank()) {
            onCreateCollection(nameInput, selectedParentId)
            nameInput = ""
          }
        },
        enabled = nameInput.isNotBlank(),
        colors = ButtonDefaults.buttonColors(containerColor = MonoWhite, contentColor = MonoBlack),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth().testTag("create_collection_button"),
      ) {
        Text(if (selectedParentId == null) "Create Collection" else "Create Subcollection")
      }

      LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(collections, key = { it.id }) { col ->
          Surface(
            modifier =
              Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable {
                  onSelectCollection(col.id)
                  onDismiss()
                },
            shape = RoundedCornerShape(14.dp),
            color = MonoCardElevated,
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(Icons.Outlined.Folder, contentDescription = null, tint = MonoWhite, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(10.dp))
                Text(buildCollectionBreadcrumb(col, collectionMap), style = MaterialTheme.typography.titleMedium, color = MonoWhite)
              }
              IconButton(onClick = { onDeleteCollection(col) }, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete collection", tint = MonoError, modifier = Modifier.size(18.dp))
              }
            }
          }
        }
      }
      Spacer(modifier = Modifier.height(10.dp))
    }
  }
}

@Composable
fun BulkMoveCollectionDialog(
  collections: List<LinkCollectionEntity>,
  onSelectCollection: (Long?) -> Unit,
  onDismiss: () -> Unit,
) {
  val map = remember(collections) { collections.associateBy { it.id } }
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MonoCard,
    title = { Text("Move Selected to Folder", color = MonoWhite) },
    text = {
      LazyColumn(modifier = Modifier.heightIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
          Surface(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onSelectCollection(null); onDismiss() },
            shape = RoundedCornerShape(12.dp),
            color = MonoCardElevated,
          ) {
            Text("Unfiled (No Collection)", color = MonoOffWhite, modifier = Modifier.padding(12.dp))
          }
        }
        items(collections, key = { it.id }) { col ->
          Surface(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onSelectCollection(col.id); onDismiss() },
            shape = RoundedCornerShape(12.dp),
            color = MonoCardElevated,
          ) {
            Text(buildCollectionBreadcrumb(col, map), color = MonoWhite, modifier = Modifier.padding(12.dp))
          }
        }
      }
    },
    confirmButton = {},
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = MonoMuted) } },
  )
}

@Composable
fun BulkTagDialog(
  onConfirm: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  var tag by remember { mutableStateOf("") }
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MonoCard,
    title = { Text("Add Tag to Selected", color = MonoWhite) },
    text = {
      OutlinedTextField(
        value = tag,
        onValueChange = { tag = it },
        label = { Text("Tag name") },
        singleLine = true,
        colors = monoTextFieldColors(),
        modifier = Modifier.fillMaxWidth(),
      )
    },
    confirmButton = {
      Button(
        onClick = { onConfirm(tag); onDismiss() },
        enabled = tag.isNotBlank(),
        colors = ButtonDefaults.buttonColors(containerColor = MonoWhite, contentColor = MonoBlack),
      ) {
        Text("Apply Tag")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = MonoMuted) } },
  )
}

@Composable
fun BulkReadingStatusDialog(
  onSelectStatus: (ReadingStatus) -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MonoCard,
    title = { Text("Set Reading Status", color = MonoWhite) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ReadingStatus.entries.forEach { st ->
          Surface(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onSelectStatus(st); onDismiss() },
            shape = RoundedCornerShape(12.dp),
            color = MonoCardElevated,
          ) {
            Text(st.label, color = MonoWhite, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(14.dp))
          }
        }
      }
    },
    confirmButton = {},
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = MonoMuted) } },
  )
}
