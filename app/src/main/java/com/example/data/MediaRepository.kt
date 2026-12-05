package com.example.data

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.data.local.DownloadPreset
import com.example.data.local.SavedMediaDao
import com.example.data.local.SettingsStore
import com.example.data.local.UserSettings
import com.example.data.model.MediaType
import com.example.data.model.SavedMediaEntity
import com.example.data.network.InspectedMediaInfo
import com.example.data.network.LinkExtractorEngine
import com.example.data.network.StreamOption
import com.example.data.tools.ThumbnailGenerator
import java.io.File
import java.io.FileInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

class MediaRepository(
  private val context: Context,
  private val dao: SavedMediaDao,
  private val settingsStore: SettingsStore,
  val linkEngine: LinkExtractorEngine,
  private val thumbnailGenerator: ThumbnailGenerator,
) {
  private val mediaDir: File = File(context.filesDir, "saved_media")
  private val thumbDir: File = File(context.filesDir, "thumbnails")

  val allSaves: Flow<List<SavedMediaEntity>> = dao.observeAll()
  val favoriteSaves: Flow<List<SavedMediaEntity>> = dao.observeFavorites()
  val recentSaves: Flow<List<SavedMediaEntity>> = dao.observeRecent(10)
  val userSettings: Flow<UserSettings> = settingsStore.settings

  suspend fun inspectLink(rawUrl: String, preferAudio: Boolean = false): InspectedMediaInfo {
    val customEndpoint = settingsStore.settings.first().customEndpointUrl
    return linkEngine.inspectLink(
      rawUrl = rawUrl,
      customEndpointUrl = customEndpoint,
      preferAudio = preferAudio,
    )
  }

  suspend fun downloadMedia(
    rawUrl: String,
    preset: DownloadPreset,
    processId: String,
    explicitStream: StreamOption? = null,
    onProgress: (Int, String) -> Unit,
  ): SavedMediaEntity {
    val customEndpoint = settingsStore.settings.first().customEndpointUrl
    val result =
      linkEngine.downloadMedia(
        rawUrl = rawUrl,
        preset = preset,
        customEndpointUrl = customEndpoint,
        outputDir = mediaDir,
        processId = processId,
        explicitStream = explicitStream,
        onProgress = onProgress,
      )
    val thumb = thumbnailGenerator.generateThumbnail(result.file, result.mediaType, thumbDir)
    val entity =
      SavedMediaEntity(
        title = result.title,
        fileName = result.file.name,
        mediaType = result.mediaType.name,
        mimeType = result.mimeType,
        platform = result.platform,
        sourceUrl = rawUrl,
        localFilePath = result.file.absolutePath,
        thumbnailPath = thumb.thumbPath,
        fileSizeBytes = result.bytesWritten,
        durationMs = thumb.durationMs,
        isFavorite = false,
      )
    val id = dao.insert(entity)
    return entity.copy(id = id)
  }

  fun cancelDownload(processId: String) = linkEngine.cancelDownload(processId)

  suspend fun toggleFavorite(id: Long) = dao.toggleFavorite(id)

  suspend fun setFavoriteForIds(ids: List<Long>, favorite: Boolean) =
    dao.setFavoriteForIds(ids, favorite)

  suspend fun deleteItem(item: SavedMediaEntity) {
    withContext(Dispatchers.IO) {
      runCatching { File(item.localFilePath).delete() }
      item.thumbnailPath?.let { runCatching { File(it).delete() } }
    }
    dao.deleteById(item.id)
  }

  suspend fun deleteItemsByIds(ids: List<Long>) {
    val items = dao.getByIds(ids)
    withContext(Dispatchers.IO) {
      items.forEach { item ->
        runCatching { File(item.localFilePath).delete() }
        item.thumbnailPath?.let { runCatching { File(it).delete() } }
      }
    }
    dao.deleteByIds(ids)
  }

  suspend fun exportToDeviceStorage(item: SavedMediaEntity): Result<String> =
    withContext(Dispatchers.IO) {
      runCatching {
        val src = File(item.localFilePath)
        require(src.exists()) { "Local file no longer exists." }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
          val mediaType = item.resolvedMediaType()
          val (collection, relPath) =
            when (mediaType) {
              MediaType.IMAGE ->
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI to "${Environment.DIRECTORY_PICTURES}/MonoSave"
              MediaType.VIDEO ->
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI to "${Environment.DIRECTORY_MOVIES}/MonoSave"
              MediaType.AUDIO ->
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI to "${Environment.DIRECTORY_MUSIC}/MonoSave"
              MediaType.PDF ->
                MediaStore.Downloads.EXTERNAL_CONTENT_URI to "${Environment.DIRECTORY_DOWNLOADS}/MonoSave"
            }
          val values =
            ContentValues().apply {
              put(MediaStore.MediaColumns.DISPLAY_NAME, item.fileName)
              put(MediaStore.MediaColumns.MIME_TYPE, item.mimeType)
              put(MediaStore.MediaColumns.RELATIVE_PATH, relPath)
              put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
          val resolver = context.contentResolver
          val uri = resolver.insert(collection, values)
            ?: throw IllegalStateException("Could not create MediaStore entry")
          resolver.openOutputStream(uri)?.use { out ->
            FileInputStream(src).use { input -> input.copyTo(out) }
          } ?: throw IllegalStateException("Could not write exported file")
          values.clear()
          values.put(MediaStore.MediaColumns.IS_PENDING, 0)
          resolver.update(uri, values, null, null)
          "Saved to $relPath/${item.fileName}"
        } else {
          @Suppress("DEPRECATION")
          val downloads =
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
          val destDir = File(downloads, "MonoSave").apply { mkdirs() }
          val dest = File(destDir, item.fileName)
          src.copyTo(dest, overwrite = true)
          "Saved to Downloads/MonoSave/${item.fileName}"
        }
      }
    }

  fun createShareIntent(item: SavedMediaEntity): Intent? {
    val file = File(item.localFilePath)
    if (!file.exists()) return null
    val uri =
      FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    return Intent(Intent.ACTION_SEND).apply {
      type = item.mimeType
      putExtra(Intent.EXTRA_STREAM, uri)
      putExtra(Intent.EXTRA_SUBJECT, item.title)
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
  }

  suspend fun clearThumbnailCache(): Long =
    withContext(Dispatchers.IO) {
      var freed = 0L
      context.cacheDir.walkBottomUp().forEach { f ->
        if (f.isFile) {
          freed += f.length()
          f.delete()
        }
      }
      freed
    }

  suspend fun getTotalStorageBytes(): Long =
    withContext(Dispatchers.IO) {
      mediaDir.walkTopDown().filter { it.isFile }.sumOf { it.length() } +
        thumbDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

  suspend fun updateDefaultPreset(preset: DownloadPreset) =
    settingsStore.updateDefaultPreset(preset)

  suspend fun updateAskFormatBeforeDownload(enabled: Boolean) =
    settingsStore.updateAskFormatBeforeDownload(enabled)

  suspend fun updateMonochromeThumbnails(enabled: Boolean) =
    settingsStore.updateMonochromeThumbnails(enabled)

  suspend fun updateAutoCheckClipboard(enabled: Boolean) =
    settingsStore.updateAutoCheckClipboard(enabled)

  suspend fun updateCustomEndpointUrl(url: String) =
    settingsStore.updateCustomEndpointUrl(url)
}
