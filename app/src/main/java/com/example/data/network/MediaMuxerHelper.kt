package com.example.data.network

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import java.io.File
import java.nio.ByteBuffer

object MediaMuxerHelper {
  /**
   * Muxes an MP4 video track and an M4A/AAC audio track into a single progressive MP4
   * using Android's built-in MediaExtractor + MediaMuxer (API 24+).
   */
  fun muxVideoAndAudio(videoFile: File, audioFile: File, outputFile: File): Boolean {
    var videoExtractor: MediaExtractor? = null
    var audioExtractor: MediaExtractor? = null
    var muxer: MediaMuxer? = null
    return try {
      videoExtractor = MediaExtractor().apply { setDataSource(videoFile.absolutePath) }
      audioExtractor = MediaExtractor().apply { setDataSource(audioFile.absolutePath) }

      val videoTrackIdx = findTrackIndex(videoExtractor, "video/")
      val audioTrackIdx = findTrackIndex(audioExtractor, "audio/")
      if (videoTrackIdx < 0 || audioTrackIdx < 0) return false

      videoExtractor.selectTrack(videoTrackIdx)
      audioExtractor.selectTrack(audioTrackIdx)

      val videoFormat = videoExtractor.getTrackFormat(videoTrackIdx)
      val audioFormat = audioExtractor.getTrackFormat(audioTrackIdx)

      outputFile.parentFile?.mkdirs()
      muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
      val outVideoIdx = muxer.addTrack(videoFormat)
      val outAudioIdx = muxer.addTrack(audioFormat)
      muxer.start()

      copyTrackSamples(videoExtractor, muxer, outVideoIdx, videoFormat)
      copyTrackSamples(audioExtractor, muxer, outAudioIdx, audioFormat)

      muxer.stop()
      outputFile.exists() && outputFile.length() > 0L
    } catch (_: Throwable) {
      runCatching { outputFile.delete() }
      false
    } finally {
      runCatching { muxer?.release() }
      runCatching { videoExtractor?.release() }
      runCatching { audioExtractor?.release() }
    }
  }

  fun extractAudioTrack(mediaFile: File, outputFile: File): Boolean {
    var extractor: MediaExtractor? = null
    var muxer: MediaMuxer? = null
    return try {
      extractor = MediaExtractor().apply { setDataSource(mediaFile.absolutePath) }
      val audioTrackIdx = findTrackIndex(extractor, "audio/")
      if (audioTrackIdx < 0) return false
      extractor.selectTrack(audioTrackIdx)
      val audioFormat = extractor.getTrackFormat(audioTrackIdx)
      outputFile.parentFile?.mkdirs()
      muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
      val outIdx = muxer.addTrack(audioFormat)
      muxer.start()
      copyTrackSamples(extractor, muxer, outIdx, audioFormat)
      muxer.stop()
      outputFile.exists() && outputFile.length() > 0L
    } catch (_: Throwable) {
      runCatching { outputFile.delete() }
      false
    } finally {
      runCatching { muxer?.release() }
      runCatching { extractor?.release() }
    }
  }

  private fun findTrackIndex(extractor: MediaExtractor, mimePrefix: String): Int {
    for (i in 0 until extractor.trackCount) {
      val mime = extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME).orEmpty()
      if (mime.startsWith(mimePrefix)) return i
    }
    return -1
  }

  private fun copyTrackSamples(
    extractor: MediaExtractor,
    muxer: MediaMuxer,
    muxerTrackIndex: Int,
    format: MediaFormat,
  ) {
    val maxInputSize =
      if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
        format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE).coerceAtLeast(256 * 1024)
      } else {
        1024 * 1024
      }
    val buffer = ByteBuffer.allocate(maxInputSize)
    val bufferInfo = MediaCodec.BufferInfo()
    var lastPts = -1L

    while (true) {
      bufferInfo.offset = 0
      val sampleSize = extractor.readSampleData(buffer, 0)
      if (sampleSize < 0) break

      val pts = extractor.sampleTime
      if (pts >= 0 && pts >= lastPts) {
        bufferInfo.size = sampleSize
        bufferInfo.presentationTimeUs = pts
        @Suppress("DEPRECATION")
        bufferInfo.flags = extractor.sampleFlags
        muxer.writeSampleData(muxerTrackIndex, buffer, bufferInfo)
        lastPts = pts
      }
      extractor.advance()
    }
  }
}
