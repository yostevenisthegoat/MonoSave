package com.example.data.network

import android.util.Base64
import com.example.data.local.DownloadPreset
import com.example.data.model.MediaType
import com.example.data.model.SupportedPlatformsCatalog
import java.io.File
import java.io.FileOutputStream
import java.net.URI
import java.net.URLDecoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request

data class StreamOption(
  val id: String,
  val label: String,
  val url: String,
  val audioUrl: String? = null,
  val mediaType: MediaType,
  val mimeType: String,
  val height: Int = 0,
  val referer: String? = null,
  val userAgent: String? = null,
  val extractAudioFromVideo: Boolean = false,
)

data class InspectedMediaInfo(
  val originalUrl: String,
  val resolvedUrl: String,
  val redirectChain: List<String>,
  val decodedTargets: List<String>,
  val platform: String,
  val title: String,
  val uploader: String?,
  val description: String? = null,
  val durationSeconds: Int,
  val thumbnailUrl: String?,
  val streams: List<StreamOption>,
)

data class EngineDownloadResult(
  val file: File,
  val title: String,
  val platform: String,
  val mediaType: MediaType,
  val mimeType: String,
  val bytesWritten: Long,
)

class LinkExtractorEngine {
  private val client: OkHttpClient by lazy {
    OkHttpClient.Builder()
      .connectTimeout(15, TimeUnit.SECONDS)
      .readTimeout(60, TimeUnit.SECONDS)
      .writeTimeout(30, TimeUnit.SECONDS)
      .followRedirects(true)
      .followSslRedirects(true)
      .build()
  }

  private val noRedirectClient: OkHttpClient by lazy {
    client.newBuilder().followRedirects(false).followSslRedirects(false).build()
  }

  private val userAgent =
    "Mozilla/5.0 (Linux; Android 15; Pixel 9) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

  private val platformExtractors: PlatformExtractors by lazy {
    PlatformExtractors(client, userAgent)
  }
  private val activeCalls = ConcurrentHashMap<String, Call>()
  private val cancelledIds = ConcurrentHashMap.newKeySet<String>()

  fun normalizeUrl(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return ""
    return if (trimmed.startsWith("http://", ignoreCase = true) ||
      trimmed.startsWith("https://", ignoreCase = true)
    ) {
      trimmed
    } else {
      "https://$trimmed"
    }
  }

  fun extractUrlsFromText(text: String): List<String> {
    val regex = Regex("""https?://[^\s<>"'\)\]]+""", RegexOption.IGNORE_CASE)
    return regex.findAll(text).map { it.value.trimEnd('.', ',', ';', '!', '?') }.distinct().toList()
  }

  fun detectPlatform(url: String): String {
    val host = runCatching { URI(url).host?.lowercase().orEmpty() }.getOrDefault("")
    val match =
      SupportedPlatformsCatalog.all.firstOrNull { info ->
        info.id != "direct" && info.domains.any { domain -> host == domain || host.endsWith(".$domain") }
      }
    if (match != null) return match.name
    val lower = url.lowercase()
    return when {
      lower.contains("safelinku") || lower.contains("boost.ink") || lower.contains("move2link") ||
        lower.contains("bit.ly") || lower.contains("tinyurl.com") -> "Shortlink"
      else -> "Direct"
    }
  }

  suspend fun inspectLink(
    rawUrl: String,
    customEndpointUrl: String = "",
    preferAudio: Boolean = false,
  ): InspectedMediaInfo =
    withContext(Dispatchers.IO) {
      val normalized = normalizeUrl(rawUrl)
      require(normalized.isNotBlank()) { "Please enter a valid link." }

      val decodedTargets = extractEmbeddedOrBase64Targets(normalized)
      val traceStart = decodedTargets.firstOrNull() ?: normalized
      val initialPlatform = detectPlatform(traceStart)
      val redirectChain =
        if (initialPlatform == "YouTube") {
          listOf(traceStart)
        } else {
          traceRedirects(traceStart)
        }
      val finalUrl = redirectChain.lastOrNull() ?: traceStart
      val platform = detectPlatform(finalUrl)

      // 1. Direct media file check (.mp4, .mp3, .png, .jpg, .pdf, etc.)
      val directMime = checkDirectMediaMime(finalUrl)
      if (directMime != null) {
        val mt = mediaTypeFromMime(directMime, finalUrl)
        val title = suggestTitleFromUrl(finalUrl, platform)
        return@withContext InspectedMediaInfo(
          originalUrl = normalized,
          resolvedUrl = finalUrl,
          redirectChain = redirectChain,
          decodedTargets = decodedTargets,
          platform = platform,
          title = title,
          uploader = null,
          durationSeconds = 0,
          thumbnailUrl = if (mt == MediaType.IMAGE) finalUrl else null,
          streams =
            listOf(
              StreamOption(
                id = "direct_file",
                label = "Direct ${mt.label}",
                url = finalUrl,
                mediaType = mt,
                mimeType = directMime,
                height = if (mt == MediaType.VIDEO) 1080 else 0,
              )
            ),
        )
      }

      // 2. Optional user-configured remote extractor endpoint
      val customPayload =
        platformExtractors.extractCustomEndpoint(customEndpointUrl, finalUrl, preferAudio)

      // 3. Dedicated online platform extractors
      val payload =
        customPayload
          ?: when (platform) {
            "TikTok" -> platformExtractors.extractTikTok(finalUrl)
            "YouTube" -> platformExtractors.extractYouTube(finalUrl, preferAudio)
            "Instagram" -> platformExtractors.extractInstagram(finalUrl)
            "X" -> platformExtractors.extractXTwitter(finalUrl)
            "Reddit" -> platformExtractors.extractReddit(finalUrl)
            "Facebook" -> platformExtractors.extractFacebook(finalUrl)
            "Pinterest" -> platformExtractors.extractPinterest(finalUrl)
            "Vimeo" -> platformExtractors.extractVimeo(finalUrl)
            "Twitch" -> platformExtractors.extractTwitch(finalUrl)
            "Weibo" -> platformExtractors.extractWeibo(finalUrl)
            "Bilibili" -> platformExtractors.extractBilibili(finalUrl)
            "SoundCloud" -> platformExtractors.extractSoundCloud(finalUrl)
            "Spotify" -> platformExtractors.extractSpotify(finalUrl)
            "Threads" -> platformExtractors.extractThreads(finalUrl)
            "Tumblr" -> platformExtractors.extractTumblr(finalUrl)
            else -> platformExtractors.extractOpenGraphOrHtml(finalUrl, platform)
          }
          ?: if (platform != "YouTube") {
            platformExtractors.extractOpenGraphOrHtml(finalUrl, platform)
          } else {
            null
          }

      if (payload == null || payload.streams.isEmpty()) {
        throw IllegalStateException(
          if (platform == "YouTube") {
            "Could not extract a playable stream for this YouTube video right now. Try again, switch to Audio Only, or set a Remote Endpoint in Settings."
          } else {
            "No downloadable stream found for this $platform link. Try another link or configure a Remote Endpoint in Settings."
          }
        )
      }

      val enrichedStreams =
        buildList {
          addAll(payload.streams)
          val hasAudio = payload.streams.any { it.mediaType == MediaType.AUDIO }
          val bestVideo = payload.streams.filter { it.mediaType == MediaType.VIDEO }.maxByOrNull { it.height }
          if (!hasAudio && bestVideo != null) {
            val directAudio = bestVideo.audioUrl
            add(
              StreamOption(
                id = "extracted_audio_m4a",
                label = "Audio Track (M4A)",
                url = directAudio ?: bestVideo.url,
                mediaType = MediaType.AUDIO,
                mimeType = "audio/mp4",
                referer = bestVideo.referer,
                userAgent = bestVideo.userAgent,
                extractAudioFromVideo = (directAudio == null),
              )
            )
          }
        }

      InspectedMediaInfo(
        originalUrl = normalized,
        resolvedUrl = finalUrl,
        redirectChain = redirectChain,
        decodedTargets = decodedTargets,
        platform = platform,
        title = payload.title,
        uploader = payload.uploader,
        description = payload.description,
        durationSeconds = payload.durationSeconds,
        thumbnailUrl = payload.thumbnailUrl,
        streams = enrichedStreams,
      )
    }

  suspend fun inspectMetadataBestEffort(rawUrl: String): InspectedMediaInfo? =
    withContext(Dispatchers.IO) {
      runCatching {
        val normalized = normalizeUrl(rawUrl)
        if (normalized.isBlank()) return@runCatching null

        val decodedTargets = extractEmbeddedOrBase64Targets(normalized)
        val traceStart = decodedTargets.firstOrNull() ?: normalized
        val initialPlatform = detectPlatform(traceStart)
        val redirectChain =
          if (initialPlatform == "YouTube") listOf(traceStart) else traceRedirects(traceStart)
        val finalUrl = redirectChain.lastOrNull() ?: traceStart
        val platform = detectPlatform(finalUrl)

        val directMime = checkDirectMediaMime(finalUrl)
        if (directMime != null) {
          val mt = mediaTypeFromMime(directMime, finalUrl)
          val title = suggestTitleFromUrl(finalUrl, platform)
          return@runCatching InspectedMediaInfo(
            originalUrl = normalized,
            resolvedUrl = finalUrl,
            redirectChain = redirectChain,
            decodedTargets = decodedTargets,
            platform = platform,
            title = title,
            uploader = null,
            description = "Direct ${mt.label} file ($directMime)",
            durationSeconds = 0,
            thumbnailUrl = if (mt == MediaType.IMAGE) finalUrl else null,
            streams =
              listOf(
                StreamOption(
                  id = "direct_file",
                  label = "Direct ${mt.label}",
                  url = finalUrl,
                  mediaType = mt,
                  mimeType = directMime,
                  height = if (mt == MediaType.VIDEO) 1080 else 0,
                )
              ),
          )
        }

        val payload =
          when (platform) {
            "TikTok" -> platformExtractors.extractTikTok(finalUrl)
            "YouTube" -> platformExtractors.fetchYouTubePreviewFast(finalUrl)
            "Instagram" -> platformExtractors.extractInstagram(finalUrl)
            "X" -> platformExtractors.extractXTwitter(finalUrl)
            "Reddit" -> platformExtractors.extractReddit(finalUrl)
            "Facebook" -> platformExtractors.extractFacebook(finalUrl)
            "Pinterest" -> platformExtractors.extractPinterest(finalUrl)
            "Vimeo" -> platformExtractors.extractVimeo(finalUrl)
            "Twitch" -> platformExtractors.extractTwitch(finalUrl)
            "Weibo" -> platformExtractors.extractWeibo(finalUrl)
            "Bilibili" -> platformExtractors.extractBilibili(finalUrl)
            "SoundCloud" -> platformExtractors.extractSoundCloud(finalUrl)
            "Spotify" -> platformExtractors.extractSpotify(finalUrl)
            "Threads" -> platformExtractors.extractThreads(finalUrl)
            "Tumblr" -> platformExtractors.extractTumblr(finalUrl)
            else -> platformExtractors.extractOpenGraphOrHtml(finalUrl, platform, allowMetadataOnly = true)
          }
            ?: if (platform != "YouTube") {
              platformExtractors.extractOpenGraphOrHtml(finalUrl, platform, allowMetadataOnly = true)
            } else null

        if (payload == null) return@runCatching null

        InspectedMediaInfo(
          originalUrl = normalized,
          resolvedUrl = finalUrl,
          redirectChain = redirectChain,
          decodedTargets = decodedTargets,
          platform = platform,
          title = payload.title,
          uploader = payload.uploader,
          description = payload.description,
          durationSeconds = payload.durationSeconds,
          thumbnailUrl = payload.thumbnailUrl,
          streams = payload.streams,
        )
      }.getOrNull()
    }

  suspend fun downloadMedia(
    rawUrl: String,
    preset: DownloadPreset,
    customEndpointUrl: String,
    outputDir: File,
    processId: String,
    explicitStream: StreamOption? = null,
    onProgress: (Int, String) -> Unit,
  ): EngineDownloadResult =
    withContext(Dispatchers.IO) {
      cancelledIds.remove(processId)
      outputDir.mkdirs()

      onProgress(5, "Resolving media stream…")
      val inspected =
        if (explicitStream != null) {
          val normalized = normalizeUrl(rawUrl)
          val platform = detectPlatform(normalized)
          InspectedMediaInfo(
            originalUrl = normalized,
            resolvedUrl = normalized,
            redirectChain = listOf(normalized),
            decodedTargets = emptyList(),
            platform = platform,
            title = suggestTitleFromUrl(normalized, platform),
            uploader = null,
            durationSeconds = 0,
            thumbnailUrl = null,
            streams = listOf(explicitStream),
          )
        } else {
          inspectLink(rawUrl, customEndpointUrl, preferAudio = preset.isAudioOnly)
        }

      if (processId in cancelledIds) throw InterruptedException("Download cancelled")

      val primary = explicitStream ?: pickStreamForPreset(inspected.streams, preset)
      val candidates =
        if (explicitStream != null) {
          listOf(explicitStream)
        } else {
          buildList {
            add(primary)
            val sameType = inspected.streams.filter { it != primary && it.mediaType == primary.mediaType }
            addAll(sameType)
          }
        }

      var lastError: Throwable? = null
      for (candidate in candidates) {
        if (processId in cancelledIds) throw InterruptedException("Download cancelled")
        val ext = extensionFor(candidate.mediaType, candidate.mimeType, candidate.url)
        val stem = sanitizeFileStem(inspected.title)
        val finalFile = File(outputDir, "${stem}_${System.currentTimeMillis()}.$ext")
        val attempt =
          runCatching {
            downloadSingleCandidate(candidate, finalFile, outputDir, processId, onProgress)
          }
        if (attempt.isSuccess) {
          onProgress(100, "Saved")
          return@withContext EngineDownloadResult(
            file = finalFile,
            title = inspected.title,
            platform = inspected.platform,
            mediaType = candidate.mediaType,
            mimeType = candidate.mimeType,
            bytesWritten = finalFile.length(),
          )
        } else {
          runCatching { finalFile.delete() }
          val err = attempt.exceptionOrNull()
          if (err is InterruptedException || processId in cancelledIds) throw err ?: InterruptedException("Download cancelled")
          lastError = err
        }
      }

      throw (lastError ?: IllegalStateException("Download failed."))
    }

  private fun downloadSingleCandidate(
    selected: StreamOption,
    finalFile: File,
    outputDir: File,
    processId: String,
    onProgress: (Int, String) -> Unit,
  ) {
    if (selected.extractAudioFromVideo && selected.mediaType == MediaType.AUDIO) {
      val tempVid = File(outputDir, ".tmp_av_${System.currentTimeMillis()}.mp4")
      try {
        onProgress(10, "Downloading source stream…")
        downloadUrlToFile(selected.url, tempVid, selected.referer, selected.userAgent, processId) { pct ->
          onProgress(10 + (pct * 75 / 100), "Downloading stream $pct%")
        }
        if (processId in cancelledIds) throw InterruptedException("Download cancelled")

        onProgress(90, "Extracting audio track…")
        val extracted = MediaMuxerHelper.extractAudioTrack(tempVid, finalFile)
        if (!extracted) {
          throw IllegalStateException("This video does not contain an extractable AAC audio track")
        }
      } finally {
        runCatching { tempVid.delete() }
      }
    } else if (selected.audioUrl != null && selected.mediaType == MediaType.VIDEO) {
      val tempVid = File(outputDir, ".tmp_v_${System.currentTimeMillis()}.mp4")
      val tempAud = File(outputDir, ".tmp_a_${System.currentTimeMillis()}.m4a")
      try {
        onProgress(10, "Downloading video track…")
        downloadUrlToFile(selected.url, tempVid, selected.referer, selected.userAgent, processId) { pct ->
          onProgress(10 + (pct * 55 / 100), "Downloading video $pct%")
        }
        if (processId in cancelledIds) throw InterruptedException("Download cancelled")

        onProgress(68, "Downloading audio track…")
        downloadUrlToFile(selected.audioUrl, tempAud, selected.referer, selected.userAgent, processId) { pct ->
          onProgress(68 + (pct * 22 / 100), "Downloading audio $pct%")
        }
        if (processId in cancelledIds) throw InterruptedException("Download cancelled")

        onProgress(92, "Finalizing MP4…")
        val muxed = MediaMuxerHelper.muxVideoAndAudio(tempVid, tempAud, finalFile)
        if (!muxed) {
          throw IllegalStateException("Could not combine video and audio tracks")
        }
      } finally {
        runCatching { tempVid.delete() }
        runCatching { tempAud.delete() }
      }
    } else {
      onProgress(10, "Downloading ${selected.label}…")
      downloadUrlToFile(selected.url, finalFile, selected.referer, selected.userAgent, processId) { pct ->
        onProgress(pct.coerceIn(10, 99), "Downloading $pct%")
      }
    }
  }

  private fun pickStreamForPreset(streams: List<StreamOption>, preset: DownloadPreset): StreamOption {
    if (preset.isAudioOnly) {
      streams.firstOrNull { it.mediaType == MediaType.AUDIO }?.let { return it }
    }
    val videos = streams.filter { it.mediaType == MediaType.VIDEO }
    if (videos.isNotEmpty()) {
      return when (preset) {
        DownloadPreset.BEST_MP4 -> videos.maxByOrNull { it.height } ?: videos.first()
        DownloadPreset.HD_1080 ->
          videos.filter { it.height <= 1080 }.maxByOrNull { it.height }
            ?: videos.minByOrNull { it.height }
            ?: videos.first()
        DownloadPreset.SD_720 ->
          videos.filter { it.height <= 720 }.maxByOrNull { it.height }
            ?: videos.minByOrNull { it.height }
            ?: videos.first()
        DownloadPreset.AUDIO_ONLY -> videos.first()
      }
    }
    return streams.first()
  }

  fun cancelDownload(processId: String) {
    cancelledIds.add(processId)
    activeCalls.remove(processId)?.cancel()
  }

  suspend fun checkConnectivity(): Pair<Boolean, String> =
    withContext(Dispatchers.IO) {
      runCatching {
        val req =
          Request.Builder()
            .url("https://www.google.com/generate_204")
            .head()
            .header("User-Agent", userAgent)
            .build()
        client.newCall(req).execute().use { resp ->
          (resp.code in 200..399) to "HTTP ${resp.code} • Online extractor ready"
        }
      }.getOrElse { false to (it.message ?: "Offline or unreachable") }
    }

  private fun traceRedirects(startUrl: String): List<String> {
    val chain = mutableListOf(startUrl)
    var currentUrl = startUrl
    for (hop in 0 until 8) {
      val hopReq = Request.Builder().url(currentUrl).header("User-Agent", userAgent).get().build()
      val nextLocation =
        runCatching {
          noRedirectClient.newCall(hopReq).execute().use { resp ->
            if (resp.code in 300..399) {
              val loc = resp.header("Location")
              if (!loc.isNullOrBlank()) resolveRelativeUrl(currentUrl, loc) else null
            } else {
              null
            }
          }
        }.getOrNull()

      if (nextLocation != null && nextLocation !in chain) {
        chain.add(nextLocation)
        currentUrl = nextLocation
      } else {
        break
      }
    }
    return chain
  }

  private fun checkDirectMediaMime(url: String): String? {
    val clean = url.lowercase().substringBefore('?').substringBefore('#')
    val knownDirectExts =
      listOf(".mp4", ".webm", ".mov", ".mkv", ".mp3", ".m4a", ".wav", ".png", ".jpg", ".jpeg", ".webp", ".gif", ".pdf")
    if (knownDirectExts.any { clean.endsWith(it) }) {
      return inferMimeFromUrl(url)
    }
    return runCatching {
      val req = Request.Builder().url(url).head().header("User-Agent", userAgent).build()
      client.newCall(req).execute().use { resp ->
        val rawMime = resp.header("Content-Type")?.substringBefore(';')?.trim()?.lowercase().orEmpty()
        if (rawMime.startsWith("video/") || rawMime.startsWith("audio/") ||
          rawMime.startsWith("image/") || rawMime == "application/pdf"
        ) {
          rawMime
        } else null
      }
    }.getOrNull()
  }

  private fun downloadUrlToFile(
    url: String,
    destFile: File,
    referer: String?,
    streamUserAgent: String?,
    processId: String,
    onProgress: (Int) -> Unit,
  ): Long {
    val builder =
      Request.Builder()
        .url(url)
        .header("User-Agent", streamUserAgent?.takeIf { it.isNotBlank() } ?: userAgent)
        .get()
    if (!referer.isNullOrBlank()) {
      builder.header("Referer", referer)
    }
    val call = client.newCall(builder.build())
    activeCalls[processId] = call
    try {
      call.execute().use { response ->
        if (!response.isSuccessful) {
          throw IllegalStateException("Download failed with HTTP ${response.code}")
        }
        val body = response.body ?: throw IllegalStateException("Empty response body")
        val total = body.contentLength()
        destFile.parentFile?.mkdirs()

        var downloaded = 0L
        var lastPct = -1
        body.byteStream().use { input ->
          FileOutputStream(destFile).use { output ->
            val buffer = ByteArray(16 * 1024)
            while (true) {
              if (processId in cancelledIds) throw InterruptedException("Download cancelled")
              val read = input.read(buffer)
              if (read == -1) break
              output.write(buffer, 0, read)
              downloaded += read
              if (total > 0) {
                val pct = ((downloaded * 100L) / total).toInt().coerceIn(0, 100)
                if (pct != lastPct) {
                  lastPct = pct
                  onProgress(pct)
                }
              }
            }
            output.flush()
          }
        }
        if (downloaded == 0L) {
          destFile.delete()
          throw IllegalStateException("Downloaded file was empty")
        }
        return downloaded
      }
    } finally {
      activeCalls.remove(processId)
    }
  }

  private fun extractEmbeddedOrBase64Targets(url: String): List<String> {
    val found = mutableListOf<String>()
    val query = runCatching { URI(url).rawQuery }.getOrNull().orEmpty()
    if (query.isNotEmpty()) {
      for (part in query.split('&')) {
        val value = part.substringAfter('=', "")
        if (value.isBlank()) continue
        val decoded = runCatching { URLDecoder.decode(value, "UTF-8") }.getOrDefault(value)
        if (decoded.startsWith("http://") || decoded.startsWith("https://")) {
          found.add(decoded)
        } else if (decoded.length >= 12) {
          val b64 = tryDecodeBase64Url(decoded)
          if (b64 != null && (b64.startsWith("http://") || b64.startsWith("https://"))) {
            found.add(b64)
          }
        }
      }
    }
    return found.distinct()
  }

  private fun tryDecodeBase64Url(input: String): String? {
    return runCatching {
      val padded = input.replace('-', '+').replace('_', '/')
      val bytes = Base64.decode(padded, Base64.DEFAULT)
      val text = String(bytes, Charsets.UTF_8).trim()
      text.takeIf { it.startsWith("http://") || it.startsWith("https://") }
    }.getOrNull()
  }

  private fun resolveRelativeUrl(baseUrl: String, target: String): String {
    return runCatching { URI(baseUrl).resolve(target).toString() }.getOrDefault(target)
  }

  private fun suggestTitleFromUrl(url: String, platform: String): String {
    val segment =
      runCatching { URI(url).path?.trimEnd('/')?.substringAfterLast('/') }.getOrNull().orEmpty()
    return if (segment.isNotBlank() && segment.length <= 48) segment else "$platform Save"
  }

  private fun sanitizeFileStem(raw: String): String =
    raw.replace(Regex("""[^a-zA-Z0-9._-]"""), "_").trim('_').take(40).ifBlank { "MonoSave" }

  fun inferMimeFromUrl(url: String): String {
    val clean = url.lowercase().substringBefore('?').substringBefore('#')
    return when {
      clean.endsWith(".mp4") -> "video/mp4"
      clean.endsWith(".webm") -> "video/webm"
      clean.endsWith(".mkv") -> "video/x-matroska"
      clean.endsWith(".mov") -> "video/quicktime"
      clean.endsWith(".mp3") -> "audio/mpeg"
      clean.endsWith(".m4a") -> "audio/mp4"
      clean.endsWith(".opus") -> "audio/opus"
      clean.endsWith(".wav") -> "audio/wav"
      clean.endsWith(".png") -> "image/png"
      clean.endsWith(".webp") -> "image/webp"
      clean.endsWith(".gif") -> "image/gif"
      clean.endsWith(".jpg") || clean.endsWith(".jpeg") -> "image/jpeg"
      clean.endsWith(".pdf") -> "application/pdf"
      else -> "video/mp4"
    }
  }

  fun mediaTypeFromMime(mime: String, url: String = ""): MediaType {
    val lower = mime.lowercase()
    return when {
      lower.startsWith("video/") -> MediaType.VIDEO
      lower.startsWith("audio/") -> MediaType.AUDIO
      lower == "application/pdf" || url.lowercase().substringBefore('?').endsWith(".pdf") -> MediaType.PDF
      else -> MediaType.IMAGE
    }
  }

  fun extensionFor(mediaType: MediaType, mime: String, url: String = ""): String {
    val lower = mime.lowercase()
    return when {
      lower.contains("mp4") && mediaType == MediaType.VIDEO -> "mp4"
      lower.contains("webm") -> "webm"
      lower.contains("quicktime") -> "mov"
      lower.contains("mpeg") && mediaType == MediaType.AUDIO -> "mp3"
      lower.contains("mp4") && mediaType == MediaType.AUDIO -> "m4a"
      lower.contains("wav") -> "wav"
      lower.contains("png") -> "png"
      lower.contains("webp") -> "webp"
      lower.contains("gif") -> "gif"
      lower.contains("jpeg") || lower.contains("jpg") -> "jpg"
      lower.contains("pdf") -> "pdf"
      else -> when (mediaType) {
        MediaType.VIDEO -> "mp4"
        MediaType.AUDIO -> "mp3"
        MediaType.IMAGE -> "jpg"
        MediaType.PDF -> "pdf"
      }
    }
  }
}
