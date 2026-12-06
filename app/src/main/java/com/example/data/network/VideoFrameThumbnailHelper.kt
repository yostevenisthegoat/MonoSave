package com.example.data.network

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.media.MediaMetadataRetriever
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import kotlin.random.Random
import okhttp3.OkHttpClient
import okhttp3.Request

object VideoFrameThumbnailHelper {
  private const val MAX_PARTIAL_VIDEO_BYTES = 2_621_440L // ~2.5 MB fallback buffer
  private const val MAX_THUMB_WIDTH = 720

  fun captureRandomFrame(
    context: Context?,
    client: OkHttpClient,
    videoUrl: String,
    userAgent: String,
    referer: String? = null,
  ): String? {
    if (context == null || !videoUrl.startsWith("http")) return null

    // Strategy 1: Direct remote MediaMetadataRetriever
    val directBitmap = tryRemoteFrame(videoUrl, userAgent, referer)
    if (directBitmap != null) {
      return saveBitmapThumbnail(context, directBitmap)
    }

    // Strategy 2: Buffered prefix download -> local MediaMetadataRetriever
    val tempFile = File(context.cacheDir, "tmp_frame_${System.currentTimeMillis()}_${Random.nextInt(100, 999)}.mp4")
    return try {
      val downloaded = downloadVideoPrefix(client, videoUrl, userAgent, referer, tempFile)
      if (!downloaded) return null
      val localBitmap = tryLocalFrame(tempFile.absolutePath) ?: return null
      saveBitmapThumbnail(context, localBitmap)
    } catch (_: Throwable) {
      null
    } finally {
      runCatching { tempFile.delete() }
    }
  }

  private fun tryRemoteFrame(
    videoUrl: String,
    userAgent: String,
    referer: String?,
  ): Bitmap? {
    val retriever = MediaMetadataRetriever()
    return try {
      val headers = buildMap {
        put("User-Agent", userAgent)
        if (!referer.isNullOrBlank()) put("Referer", referer)
      }
      retriever.setDataSource(videoUrl, headers)
      extractNonBlackRandomFrame(retriever)
    } catch (_: Throwable) {
      null
    } finally {
      runCatching { retriever.release() }
    }
  }

  private fun tryLocalFrame(path: String): Bitmap? {
    val retriever = MediaMetadataRetriever()
    return try {
      retriever.setDataSource(path)
      extractNonBlackRandomFrame(retriever)
    } catch (_: Throwable) {
      null
    } finally {
      runCatching { retriever.release() }
    }
  }

  private fun extractNonBlackRandomFrame(retriever: MediaMetadataRetriever): Bitmap? {
    val durationMs =
      retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L

    val candidateTimesUs =
      if (durationMs > 2_500L) {
        val minMs = (durationMs * 0.15).toLong().coerceAtLeast(800L)
        val maxMs = (durationMs * 0.80).toLong().coerceAtLeast(minMs + 500L)
        val randomPick1 = Random.nextLong(minMs, maxMs + 1L) * 1000L
        val randomPick2 = Random.nextLong(minMs, maxMs + 1L) * 1000L
        val midPick = (durationMs * 400L) // ~40%
        listOf(randomPick1, randomPick2, midPick, 1_500_000L, 0L)
      } else if (durationMs > 400L) {
        val randomPick = Random.nextLong(200L, durationMs) * 1000L
        listOf(randomPick, (durationMs * 500L), 0L)
      } else {
        listOf(1_200_000L, 500_000L, 0L)
      }

    var fallbackBitmap: Bitmap? = null
    for (timeUs in candidateTimesUs) {
      val bmp =
        runCatching {
          retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        }.getOrNull() ?: continue

      if (!isMostlyBlack(bmp)) {
        fallbackBitmap?.let { if (it !== bmp) runCatching { it.recycle() } }
        return bmp
      }
      if (fallbackBitmap == null) {
        fallbackBitmap = bmp
      } else {
        runCatching { bmp.recycle() }
      }
    }
    return fallbackBitmap
      ?: runCatching { retriever.frameAtTime }.getOrNull()
  }

  private fun isMostlyBlack(bitmap: Bitmap): Boolean {
    val w = bitmap.width
    val h = bitmap.height
    if (w <= 4 || h <= 4) return true
    var brightSamples = 0
    for (gx in 1..3) {
      for (gy in 1..3) {
        val px = bitmap.getPixel((w * gx) / 4, (h * gy) / 4)
        val lum = (Color.red(px) * 299 + Color.green(px) * 587 + Color.blue(px) * 114) / 1000
        if (lum > 18) brightSamples++
      }
    }
    return brightSamples == 0
  }

  private fun downloadVideoPrefix(
    client: OkHttpClient,
    videoUrl: String,
    userAgent: String,
    referer: String?,
    destFile: File,
  ): Boolean {
    return runCatching {
      val builder =
        Request.Builder()
          .url(videoUrl)
          .header("User-Agent", userAgent)
          .header("Range", "bytes=0-${MAX_PARTIAL_VIDEO_BYTES - 1}")
          .get()
      if (!referer.isNullOrBlank()) {
        builder.header("Referer", referer)
      }
      client.newCall(builder.build()).execute().use { resp ->
        if (!resp.isSuccessful && resp.code != 206) return@runCatching false
        val body = resp.body ?: return@runCatching false
        var total = 0L
        body.byteStream().use { input ->
          FileOutputStream(destFile).use { output ->
            val buf = ByteArray(16 * 1024)
            while (total < MAX_PARTIAL_VIDEO_BYTES) {
              val n = input.read(buf)
              if (n == -1) break
              val toWrite = minOf(n.toLong(), MAX_PARTIAL_VIDEO_BYTES - total).toInt()
              output.write(buf, 0, toWrite)
              total += toWrite
            }
            output.flush()
          }
        }
        total > 32_768L
      }
    }.getOrDefault(false)
  }

  private fun saveBitmapThumbnail(context: Context, source: Bitmap): String? {
    return runCatching {
      val dir = File(context.filesDir, "link_thumbs").apply { mkdirs() }
      val scaled =
        if (source.width > MAX_THUMB_WIDTH) {
          val ratio = MAX_THUMB_WIDTH.toFloat() / source.width.toFloat()
          val targetH = (source.height * ratio).toInt().coerceAtLeast(1)
          Bitmap.createScaledBitmap(source, MAX_THUMB_WIDTH, targetH, true)
        } else {
          source
        }
      val outFile = File(dir, "frame_${System.currentTimeMillis()}_${Random.nextInt(1000, 9999)}.jpg")
      FileOutputStream(outFile).use { fos ->
        scaled.compress(Bitmap.CompressFormat.JPEG, 86, fos)
        fos.flush()
      }
      if (scaled !== source) runCatching { scaled.recycle() }
      runCatching { source.recycle() }
      Uri.fromFile(outFile).toString()
    }.getOrNull()
  }

  fun deleteManagedThumbIfLocal(thumbnailUrl: String?) {
    if (thumbnailUrl.isNullOrBlank() || !thumbnailUrl.startsWith("file://")) return
    runCatching {
      val path = Uri.parse(thumbnailUrl).path ?: return
      val file = File(path)
      if (file.parentFile?.name == "link_thumbs" && file.exists()) {
        file.delete()
      }
    }
  }
}
