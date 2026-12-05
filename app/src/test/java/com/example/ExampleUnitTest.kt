package com.example

import com.example.data.local.DownloadPreset
import com.example.data.model.MediaType
import com.example.data.network.LinkExtractorEngine
import com.example.ui.MonoSaveViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
  @Test
  fun platformDetection_recognizesSupportedHosts() {
    val engine = LinkExtractorEngine()
    assertEquals("TikTok", engine.detectPlatform("https://www.tiktok.com/@creator/video/123"))
    assertEquals("YouTube", engine.detectPlatform("https://youtu.be/dQw4w9WgXcQ"))
    assertEquals("Instagram", engine.detectPlatform("https://www.instagram.com/reel/abc"))
    assertEquals("X", engine.detectPlatform("https://x.com/user/status/123"))
    assertEquals("Spotify", engine.detectPlatform("https://open.spotify.com/track/xyz"))
    assertEquals("SoundCloud", engine.detectPlatform("https://soundcloud.com/artist/track"))
    assertEquals("Reddit", engine.detectPlatform("https://www.reddit.com/r/videos/comments/abc/title/"))
    assertEquals("Facebook", engine.detectPlatform("https://fb.watch/abc123/"))
    assertEquals("Pinterest", engine.detectPlatform("https://pin.it/abc123"))
    assertEquals("Vimeo", engine.detectPlatform("https://vimeo.com/123456789"))
    assertEquals("Twitch", engine.detectPlatform("https://clips.twitch.tv/FunClipSlug"))
    assertEquals("Weibo", engine.detectPlatform("https://m.weibo.cn/status/123456789"))
    assertEquals("Bilibili", engine.detectPlatform("https://www.bilibili.com/video/BV1xx411c7mD"))
    assertEquals("Threads", engine.detectPlatform("https://www.threads.net/@user/post/abc123"))
    assertEquals("Tumblr", engine.detectPlatform("https://www.tumblr.com/blog/post/123"))
    assertEquals("Shortlink", engine.detectPlatform("https://bit.ly/3xyz"))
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
  fun formattingAndPresets_workAsExpected() {
    assertEquals("512 B", MonoSaveViewModel.formatByteSize(512L))
    assertEquals("2.4 MB", MonoSaveViewModel.formatByteSize((2.4 * 1024 * 1024).toLong()))
    assertEquals("3:05", MonoSaveViewModel.formatDurationSeconds(185))
    assertEquals("1:01:05", MonoSaveViewModel.formatDurationSeconds(3665))
    assertTrue(DownloadPreset.AUDIO_ONLY.isAudioOnly)
    assertFalse(DownloadPreset.BEST_MP4.isAudioOnly)
  }

  @Test
  fun youtubeIdExtraction_handlesAllUrlVariants() {
    val extractors = com.example.data.network.PlatformExtractors(okhttp3.OkHttpClient(), "MonoSaveTest/1.0")
    assertEquals("dQw4w9WgXcQ", extractors.extractYouTubeId("https://www.youtube.com/watch?v=dQw4w9WgXcQ&t=5s"))
    assertEquals("dQw4w9WgXcQ", extractors.extractYouTubeId("https://youtu.be/dQw4w9WgXcQ?si=abc"))
    assertEquals("dQw4w9WgXcQ", extractors.extractYouTubeId("https://youtube.com/shorts/dQw4w9WgXcQ?feature=share"))
    assertEquals("dQw4w9WgXcQ", extractors.extractYouTubeId("https://www.youtube.com/live/dQw4w9WgXcQ"))
    assertEquals(
      "dQw4w9WgXcQ",
      extractors.extractYouTubeId("https://consent.youtube.com/m?continue=https%3A%2F%2Fwww.youtube.com%2Fwatch%3Fv%3DdQw4w9WgXcQ"),
    )
  }

  @Test
  fun urlNormalizer_stripsTrackingAndStandardizesForDuplicateCheck() {
    val a =
      com.example.data.model.UrlNormalizer.normalizeForDuplicateCheck(
        "https://www.github.com/kotlin/kotlinx.coroutines/?utm_source=twitter&si=123"
      )
    val b =
      com.example.data.model.UrlNormalizer.normalizeForDuplicateCheck(
        "github.com/kotlin/kotlinx.coroutines"
      )
    assertEquals("github.com/kotlin/kotlinx.coroutines", a)
    assertEquals(a, b)
    assertEquals(
      "youtube.com/watch?v=dQw4w9WgXcQ",
      com.example.data.model.UrlNormalizer.normalizeForDuplicateCheck(
        "https://www.youtube.com/watch?v=dQw4w9WgXcQ&si=tracking"
      ),
    )
  }

  @Test
  fun domainRecognizerAndAutoCategorizer_classifyWebsitesAccurately() {
    val gh = com.example.data.model.DomainRecognizer.recognize("https://github.com/JetBrains/compose-multiplatform")
    assertEquals("GitHub", gh.name)
    assertEquals("Development", gh.defaultCategory)

    val reddit = com.example.data.model.DomainRecognizer.recognize("https://www.reddit.com/r/androiddev")
    assertEquals("Reddit", reddit.name)
    assertEquals("Community", reddit.defaultCategory)

    val fb = com.example.data.model.DomainRecognizer.recognize("https://fb.watch/abc")
    assertEquals("Facebook", fb.name)
    assertEquals("Social", fb.defaultCategory)

    assertEquals(
      "Reading & Articles",
      com.example.data.model.AutoCategorizer.categorize(
        url = "https://example.org/post",
        title = "Complete Engineering Guide",
        description = "An in-depth article and essay on mobile architecture",
      ),
    )
  }

  @Test
  fun readingStatusAndUserSettingsDefaults_matchRequirements() {
    assertEquals(
      com.example.data.model.ReadingStatus.READING,
      com.example.data.model.ReadingStatus.UNREAD.next(),
    )
    assertEquals(
      com.example.data.model.ReadingStatus.COMPLETED,
      com.example.data.model.ReadingStatus.READING.next(),
    )
    assertEquals(
      com.example.data.model.ReadingStatus.UNREAD,
      com.example.data.model.ReadingStatus.COMPLETED.next(),
    )

    val defaults = com.example.data.local.UserSettings()
    assertTrue(defaults.askFormatBeforeDownload)
  }
}
