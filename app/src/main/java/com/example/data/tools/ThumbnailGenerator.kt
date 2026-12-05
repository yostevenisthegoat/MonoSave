package com.example.data.tools

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.media.MediaMetadataRetriever
import android.os.ParcelFileDescriptor
import com.example.data.model.MediaType
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class GeneratedThumbnail(
  val thumbPath: String?,
  val durationMs: Long,
)

class ThumbnailGenerator {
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
              FileOutputStream(thumbFile).use { out ->
                bmp.compress(Bitmap.CompressFormat.JPEG, 82, out)
              }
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
              retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
                ?: 0L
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
              retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
                ?: 0L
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
              FileOutputStream(thumbFile).use { out ->
                thumb.compress(Bitmap.CompressFormat.JPEG, 85, out)
              }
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
      val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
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
}
