package com.example

import com.example.data.model.MediaType
import com.example.data.network.LinkExtractorEngine
import com.example.ui.MonoSaveViewModel
import org.junit.Assert.assertEquals
import org.junit.Test

class ExampleUnitTest {
  @Test
  fun platformDetection_recognizesSupportedHosts() {
    val engine = LinkExtractorEngine()
    assertEquals("YouTube", engine.detectPlatform("https://youtu.be/dQw4w9WgXcQ"))
    assertEquals("TikTok", engine.detectPlatform("https://www.tiktok.com/@creator/video/123"))
    assertEquals("Instagram", engine.detectPlatform("https://www.instagram.com/reel/abc"))
    assertEquals("X", engine.detectPlatform("https://x.com/user/status/123"))
    assertEquals("Spotify", engine.detectPlatform("https://open.spotify.com/track/xyz"))
    assertEquals("Direct", engine.detectPlatform("https://cdn.example.com/clip.mp4"))
  }

  @Test
  fun urlExtraction_isolatesLinksFromText() {
    val engine = LinkExtractorEngine()
    val extracted =
      engine.extractUrlsFromText("Check this clip https://example.com/video.mp4 and save it!")
    assertEquals(listOf("https://example.com/video.mp4"), extracted)
  }

  @Test
  fun mimeAndExtensionInference_handlesMediaTypes() {
    val engine = LinkExtractorEngine()
    val mp4Mime = engine.inferMimeFromUrl("https://example.com/nature.mp4?token=1")
    assertEquals("video/mp4", mp4Mime)
    assertEquals(MediaType.VIDEO, engine.mediaTypeFromMime(mp4Mime))
    assertEquals("mp4", engine.extensionFor(MediaType.VIDEO, mp4Mime))

    val pdfMime = engine.inferMimeFromUrl("https://example.com/doc.pdf")
    assertEquals("application/pdf", pdfMime)
    assertEquals(MediaType.PDF, engine.mediaTypeFromMime(pdfMime))
  }

  @Test
  fun byteFormatting_formatsReadableSizes() {
    assertEquals("512 B", MonoSaveViewModel.formatByteSize(512L))
    assertEquals("2.4 MB", MonoSaveViewModel.formatByteSize((2.4 * 1024 * 1024).toLong()))
  }
}
