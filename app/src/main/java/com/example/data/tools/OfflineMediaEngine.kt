package com.example.data.tools

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.media.ExifInterface
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import com.example.data.model.MediaType
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class ImageOutputFormat(val ext: String, val mimeType: String, val label: String) {
  WEBP("webp", "image/webp", "WebP"),
  JPG("jpg", "image/jpeg", "JPG"),
  PNG("png", "image/png", "PNG"),
}

enum class PdfPagePreset(val label: String) {
  A4("A4 Portrait"),
  FIT("Fit to Image"),
}

data class ConvertedImageResult(
  val file: File,
  val width: Int,
  val height: Int,
  val sizeBytes: Long,
  val mimeType: String,
)

data class GeneratedThumbnail(
  val thumbPath: String?,
  val durationMs: Long,
)

class OfflineMediaEngine(private val context: Context) {

  suspend fun convertAndResizeImage(
    sourceUri: Uri,
    format: ImageOutputFormat,
    quality: Int,
    scalePercent: Int,
    outputFile: File,
  ): ConvertedImageResult =
    withContext(Dispatchers.IO) {
      val decoded = decodeOrientedBitmap(sourceUri, maxDimension = 4096)
        ?: throw IllegalArgumentException("Unable to read selected image.")
      try {
        val factor = scalePercent.coerceIn(10, 100) / 100f
        val targetW = max(1, (decoded.width * factor).roundToInt())
        val targetH = max(1, (decoded.height * factor).roundToInt())
        val finalBitmap =
          if (targetW != decoded.width || targetH != decoded.height) {
            Bitmap.createScaledBitmap(decoded, targetW, targetH, true)
          } else {
            decoded
          }

        try {
          outputFile.parentFile?.mkdirs()
          FileOutputStream(outputFile).use { out ->
            finalBitmap.compress(compressFormatFor(format), quality.coerceIn(10, 100), out)
            out.flush()
          }
          ConvertedImageResult(
            file = outputFile,
            width = finalBitmap.width,
            height = finalBitmap.height,
            sizeBytes = outputFile.length(),
            mimeType = format.mimeType,
          )
        } finally {
          if (finalBitmap !== decoded) finalBitmap.recycle()
        }
      } finally {
        decoded.recycle()
      }
    }

  suspend fun imagesToPdf(
    imageUris: List<Uri>,
    preset: PdfPagePreset,
    outputFile: File,
  ): File =
    withContext(Dispatchers.IO) {
      require(imageUris.isNotEmpty()) { "Select at least one image." }
      outputFile.parentFile?.mkdirs()
      val document = PdfDocument()
      try {
        imageUris.forEachIndexed { index, uri ->
          val bitmap = decodeOrientedBitmap(uri, maxDimension = 1800) ?: return@forEachIndexed
          try {
            val (pageWidth, pageHeight) =
              when (preset) {
                PdfPagePreset.A4 -> 595 to 842
                PdfPagePreset.FIT -> {
                  val maxEdge = 1200f
                  val scale = min(1f, maxEdge / max(bitmap.width, bitmap.height).toFloat())
                  max(100, (bitmap.width * scale).roundToInt()) to
                    max(100, (bitmap.height * scale).roundToInt())
                }
              }

            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, index + 1).create()
            val page = document.startPage(pageInfo)
            val canvas = page.canvas
            canvas.drawColor(Color.WHITE)

            val scale =
              min(pageWidth.toFloat() / bitmap.width, pageHeight.toFloat() / bitmap.height)
            val drawW = (bitmap.width * scale).roundToInt()
            val drawH = (bitmap.height * scale).roundToInt()
            val left = (pageWidth - drawW) / 2
            val top = (pageHeight - drawH) / 2
            val dst = Rect(left, top, left + drawW, top + drawH)
            val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
            canvas.drawBitmap(bitmap, null, dst, paint)
            document.finishPage(page)
          } finally {
            bitmap.recycle()
          }
        }
        FileOutputStream(outputFile).use { out ->
          document.writeTo(out)
          out.flush()
        }
        outputFile
      } finally {
        document.close()
      }
    }

  suspend fun inspectPdfPageCount(pdfUri: Uri): Int =
    withContext(Dispatchers.IO) {
      val pfd =
        context.contentResolver.openFileDescriptor(pdfUri, "r")
          ?: throw IllegalArgumentException("Could not open selected PDF.")
      pfd.use { descriptor ->
        PdfRenderer(descriptor).use { renderer -> renderer.pageCount }
      }
    }

  suspend fun renderPdfPreviewThumb(pdfUri: Uri, pageIndex: Int): Bitmap? =
    withContext(Dispatchers.IO) {
      runCatching {
        val pfd = context.contentResolver.openFileDescriptor(pdfUri, "r") ?: return@runCatching null
        pfd.use { descriptor ->
          PdfRenderer(descriptor).use { renderer ->
            if (pageIndex !in 0 until renderer.pageCount) return@runCatching null
            renderer.openPage(pageIndex).use { page ->
              val targetW = 360
              val targetH = max(1, (targetW * page.height.toFloat() / page.width).roundToInt())
              val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
              Canvas(bmp).drawColor(Color.WHITE)
              page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
              bmp
            }
          }
        }
      }.getOrNull()
    }

  suspend fun pdfToImages(
    pdfUri: Uri,
    pageIndices: List<Int>,
    format: ImageOutputFormat,
    quality: Int,
    outputDir: File,
    baseName: String,
  ): List<File> =
    withContext(Dispatchers.IO) {
      val pfd =
        context.contentResolver.openFileDescriptor(pdfUri, "r")
          ?: throw IllegalArgumentException("Could not open selected PDF.")
      outputDir.mkdirs()
      val generated = mutableListOf<File>()
      pfd.use { descriptor ->
        PdfRenderer(descriptor).use { renderer ->
          val validPages = pageIndices.filter { it in 0 until renderer.pageCount }
          require(validPages.isNotEmpty()) { "No valid PDF pages selected." }
          for (index in validPages) {
            renderer.openPage(index).use { page ->
              val renderW = min(2160, max(1080, page.width * 2))
              val renderH = max(1, (renderW * page.height.toFloat() / page.width).roundToInt())
              val bmp = Bitmap.createBitmap(renderW, renderH, Bitmap.Config.ARGB_8888)
              try {
                Canvas(bmp).drawColor(Color.WHITE)
                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                val outFile = File(outputDir, "${baseName}_page_${index + 1}.${format.ext}")
                FileOutputStream(outFile).use { out ->
                  bmp.compress(compressFormatFor(format), quality.coerceIn(10, 100), out)
                  out.flush()
                }
                generated.add(outFile)
              } finally {
                bmp.recycle()
              }
            }
          }
        }
      }
      generated
    }

  suspend fun generateThumbnail(
    file: File,
    mediaType: MediaType,
    thumbDir: File,
  ): GeneratedThumbnail =
    withContext(Dispatchers.IO) {
      thumbDir.mkdirs()
      val thumbFile = File(thumbDir, "${file.nameWithoutExtension}_thumb.jpg")
      when (mediaType) {
        MediaType.IMAGE -> {
          val bmp = decodeSampledBitmapFromFile(file, 360, 240)
          if (bmp != null) {
            try {
              FileOutputStream(thumbFile).use { out -> bmp.compress(Bitmap.CompressFormat.JPEG, 82, out) }
              GeneratedThumbnail(thumbFile.absolutePath, 0L)
            } finally {
              bmp.recycle()
            }
          } else {
            GeneratedThumbnail(null, 0L)
          }
        }
        MediaType.VIDEO -> {
          val retriever = MediaMetadataRetriever()
          try {
            retriever.setDataSource(file.absolutePath)
            val durationMs =
              retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val frame =
              retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.getFrameAtTime(0L)
            if (frame != null) {
              try {
                val scaled = scaleDownToMax(frame, 360)
                try {
                  FileOutputStream(thumbFile).use { out ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, 82, out)
                  }
                } finally {
                  if (scaled !== frame) scaled.recycle()
                }
                GeneratedThumbnail(thumbFile.absolutePath, durationMs)
              } finally {
                frame.recycle()
              }
            } else {
              GeneratedThumbnail(null, durationMs)
            }
          } catch (_: Throwable) {
            GeneratedThumbnail(null, 0L)
          } finally {
            runCatching { retriever.release() }
          }
        }
        MediaType.AUDIO -> {
          val retriever = MediaMetadataRetriever()
          val durationMs =
            try {
              retriever.setDataSource(file.absolutePath)
              retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            } catch (_: Throwable) {
              0L
            } finally {
              runCatching { retriever.release() }
            }
          GeneratedThumbnail(null, durationMs)
        }
        MediaType.PDF -> {
          val thumb = renderPdfFileThumb(file)
          if (thumb != null) {
            try {
              FileOutputStream(thumbFile).use { out -> thumb.compress(Bitmap.CompressFormat.JPEG, 85, out) }
              GeneratedThumbnail(thumbFile.absolutePath, 0L)
            } finally {
              thumb.recycle()
            }
          } else {
            GeneratedThumbnail(null, 0L)
          }
        }
      }
    }

  private fun renderPdfFileThumb(file: File): Bitmap? =
    runCatching {
      val pfd = android.os.ParcelFileDescriptor.open(file, android.os.ParcelFileDescriptor.MODE_READ_ONLY)
      pfd.use { descriptor ->
        PdfRenderer(descriptor).use { renderer ->
          if (renderer.pageCount <= 0) return@runCatching null
          renderer.openPage(0).use { page ->
            val w = 320
            val h = max(1, (w * page.height.toFloat() / page.width).roundToInt())
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            Canvas(bmp).drawColor(Color.WHITE)
            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            bmp
          }
        }
      }
    }.getOrNull()

  private fun decodeOrientedBitmap(uri: Uri, maxDimension: Int): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

    var sample = 1
    while (bounds.outWidth / sample > maxDimension * 2 || bounds.outHeight / sample > maxDimension * 2) {
      sample *= 2
    }
    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
    val raw =
      context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        ?: return null

    val orientation =
      runCatching {
        context.contentResolver.openInputStream(uri)?.use { input ->
          ExifInterface(input).getAttributeInt(
            ExifInterface.TAG_ORIENTATION,
            ExifInterface.ORIENTATION_NORMAL,
          )
        } ?: ExifInterface.ORIENTATION_NORMAL
      }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

    val degrees =
      when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> 90f
        ExifInterface.ORIENTATION_ROTATE_180 -> 180f
        ExifInterface.ORIENTATION_ROTATE_270 -> 270f
        else -> 0f
      }
    val oriented =
      if (degrees != 0f) {
        val m = Matrix().apply { postRotate(degrees) }
        Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, m, true).also {
          if (it !== raw) raw.recycle()
        }
      } else {
        raw
      }

    return scaleDownToMax(oriented, maxDimension).also {
      if (it !== oriented) oriented.recycle()
    }
  }

  private fun decodeSampledBitmapFromFile(file: File, reqW: Int, reqH: Int): Bitmap? {
    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, opts)
    var inSample = 1
    if (opts.outHeight > reqH || opts.outWidth > reqW) {
      val halfH = opts.outHeight / 2
      val halfW = opts.outWidth / 2
      while (halfH / inSample >= reqH && halfW / inSample >= reqW) {
        inSample *= 2
      }
    }
    val decodeOpts = BitmapFactory.Options().apply { inSampleSize = inSample }
    return BitmapFactory.decodeFile(file.absolutePath, decodeOpts)
  }

  private fun scaleDownToMax(bitmap: Bitmap, maxEdge: Int): Bitmap {
    val longest = max(bitmap.width, bitmap.height)
    if (longest <= maxEdge) return bitmap
    val ratio = maxEdge.toFloat() / longest.toFloat()
    val w = max(1, (bitmap.width * ratio).roundToInt())
    val h = max(1, (bitmap.height * ratio).roundToInt())
    return Bitmap.createScaledBitmap(bitmap, w, h, true)
  }

  private fun compressFormatFor(format: ImageOutputFormat): Bitmap.CompressFormat =
    when (format) {
      ImageOutputFormat.JPG -> Bitmap.CompressFormat.JPEG
      ImageOutputFormat.PNG -> Bitmap.CompressFormat.PNG
      ImageOutputFormat.WEBP ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
          Bitmap.CompressFormat.WEBP_LOSSY
        } else {
          @Suppress("DEPRECATION")
          Bitmap.CompressFormat.WEBP
        }
    }
}
