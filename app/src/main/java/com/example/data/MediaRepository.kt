package com.example.data

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.data.local.SavedMediaDao
import com.example.data.local.SettingsStore
import com.example.data.local.UserSettings
import com.example.data.model.MediaType
import com.example.data.model.SavedMediaEntity
import com.example.data.network.LinkExtractorEngine
import com.example.data.network.LinkResolutionResult
import com.example.data.network.MediaCandidate
import com.example.data.tools.ImageOutputFormat
import com.example.data.tools.OfflineMediaEngine
import com.example.data.tools.PdfPagePreset
import java.io.File
import java.io.FileInputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class MediaRepository(
  private val context: Context,
  private val dao: SavedMediaDao,
  private val settingsStore: SettingsStore,
  val linkEngine: LinkExtractorEngine,
  val offlineEngine: OfflineMediaEngine,
) {
  private val mediaDir: File = File(context.filesDir, "saved_media").apply { mkdirs() }
  private val thumbDir: File = File(context.filesDir, "thumbnails").apply { mkdirs() }

  val allSaves: Flow<List<SavedMediaEntity>> = dao.observeAll()
  val favoriteSaves: Flow<List<SavedMediaEntity>> = dao.observeFavorites()
  val recentSaves: Flow<List<SavedMediaEntity>> = dao.observeRecent(10)
  val userSettings: Flow<UserSettings> = settingsStore.settings

  suspend fun resolveLink(rawUrl: String, customServerUrl: String): LinkResolutionResult =
    linkEngine.resolveLink(rawUrl, customServerUrl)

  suspend fun downloadCandidate(
    candidate: MediaCandidate,
    title: String,
    platform: String,
    sourceUrl: String,
    onProgress: (Int) -> Unit,
  ): SavedMediaEntity {
    val cleanTitle = sanitizeFileStem(title.ifBlank { "$platform Save" })
    val ext = linkEngine.extensionFor(candidate.mediaType, candidate.mimeType, candidate.url)
    val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
    val fileName = "${cleanTitle}_$stamp.$ext"
    val destFile = File(mediaDir, fileName)

    val result = linkEngine.downloadToFile(candidate.url, destFile, onProgress)
    val effectiveType = linkEngine.mediaTypeFromMime(result.mimeType, candidate.url)
    val thumb = offlineEngine.generateThumbnail(result.file, effectiveType, thumbDir)

    val entity =
      SavedMediaEntity(
        title = title.ifBlank { fileName },
        fileName = fileName,
        mediaType = effectiveType.name,
        mimeType = result.mimeType,
        platform = platform,
        sourceUrl = sourceUrl,
        localFilePath = result.file.absolutePath,
        thumbnailPath = thumb.thumbPath,
        fileSizeBytes = result.bytesWritten,
        durationMs = thumb.durationMs,
        isFavorite = false,
      )
    val id = dao.insert(entity)
    return entity.copy(id = id)
  }

  suspend fun convertImageAndSave(
    sourceUri: Uri,
    format: ImageOutputFormat,
    quality: Int,
    scalePercent: Int,
  ): SavedMediaEntity {
    val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
    val fileName = "Mono_Image_$stamp.${format.ext}"
    val destFile = File(mediaDir, fileName)
    val res = offlineEngine.convertAndResizeImage(sourceUri, format, quality, scalePercent, destFile)
    val thumb = offlineEngine.generateThumbnail(res.file, MediaType.IMAGE, thumbDir)
    val entity =
      SavedMediaEntity(
        title = "Converted ${res.width}x${res.height}",
        fileName = fileName,
        mediaType = MediaType.IMAGE.name,
        mimeType = res.mimeType,
        platform = "Image Tool",
        sourceUrl = sourceUri.toString(),
        localFilePath = res.file.absolutePath,
        thumbnailPath = thumb.thumbPath,
        fileSizeBytes = res.sizeBytes,
      )
    val id = dao.insert(entity)
    return entity.copy(id = id)
  }

  suspend fun convertImagesToPdfAndSave(
    imageUris: List<Uri>,
    preset: PdfPagePreset,
    documentName: String,
  ): SavedMediaEntity {
    val stem = sanitizeFileStem(documentName.ifBlank { "Mono_Document" })
    val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
    val fileName = "${stem}_$stamp.pdf"
    val destFile = File(mediaDir, fileName)
    val pdfFile = offlineEngine.imagesToPdf(imageUris, preset, destFile)
    val thumb = offlineEngine.generateThumbnail(pdfFile, MediaType.PDF, thumbDir)
    val entity =
      SavedMediaEntity(
        title = "${documentName.ifBlank { "Document" }} (${imageUris.size}p)",
        fileName = fileName,
        mediaType = MediaType.PDF.name,
        mimeType = "application/pdf",
        platform = "PDF Tool",
        sourceUrl = "local://img2pdf",
        localFilePath = pdfFile.absolutePath,
        thumbnailPath = thumb.thumbPath,
        fileSizeBytes = pdfFile.length(),
      )
    val id = dao.insert(entity)
    return entity.copy(id = id)
  }

  suspend fun exportPdfToImagesAndSave(
    pdfUri: Uri,
    pageIndices: List<Int>,
    format: ImageOutputFormat,
    quality: Int,
  ): List<SavedMediaEntity> {
    val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
    val files =
      offlineEngine.pdfToImages(
        pdfUri = pdfUri,
        pageIndices = pageIndices,
        format = format,
        quality = quality,
        outputDir = mediaDir,
        baseName = "Mono_PDF_$stamp",
      )
    return files.map { file ->
      val thumb = offlineEngine.generateThumbnail(file, MediaType.IMAGE, thumbDir)
      val entity =
        SavedMediaEntity(
          title = file.nameWithoutExtension,
          fileName = file.name,
          mediaType = MediaType.IMAGE.name,
          mimeType = format.mimeType,
          platform = "PDF to Image",
          sourceUrl = pdfUri.toString(),
          localFilePath = file.absolutePath,
          thumbnailPath = thumb.thumbPath,
          fileSizeBytes = file.length(),
        )
      val id = dao.insert(entity)
      entity.copy(id = id)
    }
  }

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

  suspend fun updateCustomServerUrl(url: String) = settingsStore.updateCustomServerUrl(url)

  suspend fun updateMonochromeThumbnails(enabled: Boolean) =
    settingsStore.updateMonochromeThumbnails(enabled)

  suspend fun updateAutoCheckClipboard(enabled: Boolean) =
    settingsStore.updateAutoCheckClipboard(enabled)

  suspend fun updateDefaultImageFormat(format: String) =
    settingsStore.updateDefaultImageFormat(format)

  suspend fun updateDefaultImageQuality(quality: Int) =
    settingsStore.updateDefaultImageQuality(quality)

  private fun sanitizeFileStem(raw: String): String =
    raw.replace(Regex("""[^a-zA-Z0-9._-]"""), "_").trim('_').take(36).ifBlank { "MonoSave" }
}
