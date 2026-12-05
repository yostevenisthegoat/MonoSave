package com.example.data.network

import android.util.Base64
import com.example.data.model.MediaType
import com.example.data.model.SupportedPlatformsCatalog
import java.io.File
import java.io.FileOutputStream
import java.net.URI
import java.net.URLDecoder
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

data class MediaCandidate(
  val url: String,
  val label: String,
  val mediaType: MediaType,
  val mimeType: String,
)

data class LinkResolutionResult(
  val originalUrl: String,
  val finalUrl: String,
  val redirectChain: List<String>,
  val decodedTargets: List<String>,
  val platform: String,
  val title: String,
  val candidates: List<MediaCandidate>,
  val customServerUsed: Boolean = false,
  val note: String? = null,
)

data class DownloadFileResult(
  val file: File,
  val bytesWritten: Long,
  val mimeType: String,
)

class LinkExtractorEngine {
  private val client: OkHttpClient =
    OkHttpClient.Builder()
      .connectTimeout(15, TimeUnit.SECONDS)
      .readTimeout(45, TimeUnit.SECONDS)
      .writeTimeout(30, TimeUnit.SECONDS)
      .followRedirects(true)
      .followSslRedirects(true)
      .build()

  private val noRedirectClient: OkHttpClient =
    client.newBuilder().followRedirects(false).followSslRedirects(false).build()

  private val userAgent =
    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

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

  suspend fun resolveLink(rawUrl: String, customServerUrl: String): LinkResolutionResult =
    withContext(Dispatchers.IO) {
      val normalized = normalizeUrl(rawUrl)
      require(normalized.isNotBlank()) { "Please enter a valid link." }

      val decodedTargets = extractEmbeddedOrBase64Targets(normalized)
      val traceStart = decodedTargets.firstOrNull() ?: normalized

      val redirectChain = mutableListOf(traceStart)
      var currentUrl = traceStart
      for (hop in 0 until 8) {
        val hopReq =
          Request.Builder().url(currentUrl).header("User-Agent", userAgent).get().build()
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

        if (nextLocation != null && nextLocation !in redirectChain) {
          redirectChain.add(nextLocation)
          currentUrl = nextLocation
        } else {
          break
        }
      }

      val platform = detectPlatform(currentUrl)
      val candidates = mutableListOf<MediaCandidate>()
      var title = suggestTitleFromUrl(currentUrl, platform)
      var customServerUsed = false
      var note: String? = null

      // 1. Optional Custom Server URL (Cobalt-compatible / JSON extractor endpoint)
      val cleanServer = customServerUrl.trim()
      if (cleanServer.isNotEmpty()) {
        val serverCandidates = queryCustomServer(cleanServer, currentUrl)
        if (serverCandidates.isNotEmpty()) {
          customServerUsed = true
          candidates.addAll(serverCandidates)
        }
      }

      // 2. Direct media URL check via HEAD/GET headers
      val directCheck = inspectUrlContent(currentUrl)
      if (directCheck.isDirectMedia) {
        candidates.add(
          MediaCandidate(
            url = currentUrl,
            label = "Direct ${directCheck.mediaType.label}",
            mediaType = directCheck.mediaType,
            mimeType = directCheck.mimeType,
          )
        )
      } else {
        // 3. Platform-specific public JSON / oEmbed + OpenGraph HTML extraction
        if (platform == "Reddit") {
          extractRedditPublicMedia(currentUrl)?.let { (redditTitle, redditCandidates) ->
            if (redditTitle.isNotBlank()) title = redditTitle
            candidates.addAll(redditCandidates)
          }
        }

        fetchOEmbedMetadata(currentUrl, platform)?.let { (oembedTitle, thumbUrl) ->
          if (oembedTitle.isNotBlank()) title = oembedTitle
          if (!thumbUrl.isNullOrBlank()) {
            candidates.add(
              MediaCandidate(
                url = thumbUrl,
                label = "Cover Artwork (JPG)",
                mediaType = MediaType.IMAGE,
                mimeType = "image/jpeg",
              )
            )
          }
        }

        // 4. HTML OpenGraph & media tag inspection
        val html = directCheck.htmlBody
        if (!html.isNullOrBlank()) {
          extractTitleFromHtml(html)?.let { if (it.isNotBlank()) title = it }
          extractMetaRefreshUrl(html, currentUrl)?.let { metaUrl ->
            if (metaUrl !in redirectChain) redirectChain.add(metaUrl)
          }
          candidates.addAll(extractMediaFromHtml(html, currentUrl))
        }
      }

      val distinctCandidates = candidates.distinctBy { it.url }
      if (distinctCandidates.isEmpty()) {
        note =
          if (cleanServer.isEmpty()) {
            "Public page metadata did not expose a direct media file. Configure a Custom Server URL in Settings for protected platform streams."
          } else {
            "No downloadable media stream was returned for this link."
          }
      }

      LinkResolutionResult(
        originalUrl = normalized,
        finalUrl = currentUrl,
        redirectChain = redirectChain,
        decodedTargets = decodedTargets,
        platform = platform,
        title = title,
        candidates = distinctCandidates,
        customServerUsed = customServerUsed,
        note = note,
      )
    }

  suspend fun downloadToFile(
    url: String,
    destFile: File,
    onProgress: (Int) -> Unit,
  ): DownloadFileResult =
    withContext(Dispatchers.IO) {
      val request = Request.Builder().url(url).header("User-Agent", userAgent).get().build()
      client.newCall(request).execute().use { response ->
        if (!response.isSuccessful) {
          throw IllegalStateException("Download failed with HTTP ${response.code}")
        }
        val body = response.body ?: throw IllegalStateException("Empty response body")
        val contentType = response.header("Content-Type")?.substringBefore(';')?.trim().orEmpty()
        val total = body.contentLength()
        destFile.parentFile?.mkdirs()

        var downloaded = 0L
        var lastPercent = -1
        body.byteStream().use { input ->
          FileOutputStream(destFile).use { output ->
            val buffer = ByteArray(16 * 1024)
            while (true) {
              val read = input.read(buffer)
              if (read == -1) break
              output.write(buffer, 0, read)
              downloaded += read
              if (total > 0) {
                val pct = ((downloaded * 100L) / total).toInt().coerceIn(0, 100)
                if (pct != lastPercent) {
                  lastPercent = pct
                  onProgress(pct)
                }
              }
            }
            output.flush()
          }
        }
        onProgress(100)
        if (downloaded == 0L) {
          destFile.delete()
          throw IllegalStateException("Downloaded file was empty")
        }
        DownloadFileResult(
          file = destFile,
          bytesWritten = downloaded,
          mimeType = contentType.ifBlank { inferMimeFromUrl(url) },
        )
      }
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
          (resp.code in 200..399) to "HTTP ${resp.code} • Network ready"
        }
      }.getOrElse { false to (it.message ?: "Offline or unreachable") }
    }

  private fun queryCustomServer(serverBaseUrl: String, targetUrl: String): List<MediaCandidate> {
    return runCatching {
      val endpoint = serverBaseUrl.trimEnd('/')
      val payload = JSONObject().put("url", targetUrl).toString()
      val req =
        Request.Builder()
          .url(endpoint)
          .header("Accept", "application/json")
          .header("Content-Type", "application/json")
          .header("User-Agent", userAgent)
          .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
          .build()

      client.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) return emptyList()
        val raw = resp.body?.string().orEmpty()
        if (raw.isBlank()) return emptyList()
        val json = JSONObject(raw)
        val out = mutableListOf<MediaCandidate>()

        val directUrl = json.optString("url")
        if (directUrl.startsWith("http")) {
          val mime = inferMimeFromUrl(directUrl)
          val mediaType = mediaTypeFromMime(mime, directUrl)
          out.add(MediaCandidate(directUrl, "Custom Server (${mediaType.label})", mediaType, mime))
        }
        val audioUrl = json.optString("audio")
        if (audioUrl.startsWith("http")) {
          out.add(MediaCandidate(audioUrl, "Custom Server Audio", MediaType.AUDIO, "audio/mpeg"))
        }
        val picker: JSONArray? = json.optJSONArray("picker")
        if (picker != null) {
          for (i in 0 until picker.length()) {
            val item = picker.optJSONObject(i) ?: continue
            val itemUrl = item.optString("url")
            if (itemUrl.startsWith("http")) {
              val kind = item.optString("type").lowercase()
              val mt =
                when (kind) {
                  "video" -> MediaType.VIDEO
                  "audio" -> MediaType.AUDIO
                  else -> mediaTypeFromMime(inferMimeFromUrl(itemUrl), itemUrl)
                }
              out.add(
                MediaCandidate(
                  itemUrl,
                  "Custom Server Item ${i + 1}",
                  mt,
                  defaultMimeFor(mt),
                )
              )
            }
          }
        }
        out
      }
    }.getOrDefault(emptyList())
  }

  private data class UrlInspection(
    val isDirectMedia: Boolean,
    val mediaType: MediaType,
    val mimeType: String,
    val htmlBody: String?,
  )

  private fun inspectUrlContent(url: String): UrlInspection {
    return runCatching {
      val req = Request.Builder().url(url).header("User-Agent", userAgent).get().build()
      client.newCall(req).execute().use { resp ->
        val rawMime = resp.header("Content-Type")?.substringBefore(';')?.trim()?.lowercase().orEmpty()
        val isDirect =
          rawMime.startsWith("video/") ||
            rawMime.startsWith("audio/") ||
            rawMime.startsWith("image/") ||
            rawMime == "application/pdf" ||
            url.lowercase().substringBefore('?').let { clean ->
              clean.endsWith(".mp4") ||
                clean.endsWith(".webm") ||
                clean.endsWith(".mov") ||
                clean.endsWith(".mp3") ||
                clean.endsWith(".m4a") ||
                clean.endsWith(".wav") ||
                clean.endsWith(".png") ||
                clean.endsWith(".jpg") ||
                clean.endsWith(".jpeg") ||
                clean.endsWith(".webp") ||
                clean.endsWith(".pdf")
            }

        if (isDirect) {
          val mime = rawMime.ifBlank { inferMimeFromUrl(url) }
          UrlInspection(true, mediaTypeFromMime(mime, url), mime, null)
        } else {
          val html =
            if (rawMime.contains("html") || rawMime.contains("text") || rawMime.isEmpty()) {
              resp.body?.string()?.take(250_000)
            } else {
              null
            }
          UrlInspection(false, MediaType.IMAGE, rawMime, html)
        }
      }
    }.getOrElse {
      val guessedMime = inferMimeFromUrl(url)
      val guessedDirect = guessedMime != "application/octet-stream"
      UrlInspection(guessedDirect, mediaTypeFromMime(guessedMime, url), guessedMime, null)
    }
  }

  private fun extractRedditPublicMedia(url: String): Pair<String, List<MediaCandidate>>? {
    return runCatching {
      val clean = url.substringBefore('?').trimEnd('/')
      if (!clean.contains("reddit.com")) return null
      val jsonUrl = "$clean.json"
      val req = Request.Builder().url(jsonUrl).header("User-Agent", userAgent).get().build()
      client.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) return null
        val text = resp.body?.string().orEmpty()
        val arr = JSONArray(text)
        val post =
          arr.optJSONObject(0)
            ?.optJSONObject("data")
            ?.optJSONArray("children")
            ?.optJSONObject(0)
            ?.optJSONObject("data") ?: return null
        val title = post.optString("title")
        val list = mutableListOf<MediaCandidate>()
        val fallbackVideo =
          post.optJSONObject("secure_media")?.optJSONObject("reddit_video")?.optString("fallback_url")
            ?: post.optJSONObject("media")?.optJSONObject("reddit_video")?.optString("fallback_url")
        if (!fallbackVideo.isNullOrBlank() && fallbackVideo.startsWith("http")) {
          list.add(MediaCandidate(fallbackVideo, "Reddit Video (MP4)", MediaType.VIDEO, "video/mp4"))
        }
        val dest = post.optString("url_overridden_by_dest")
        if (dest.startsWith("http") &&
          (dest.endsWith(".jpg") || dest.endsWith(".png") || dest.endsWith(".webp") || dest.endsWith(".gif") || dest.endsWith(".mp4"))
        ) {
          val mime = inferMimeFromUrl(dest)
          list.add(MediaCandidate(dest, "Reddit Post Media", mediaTypeFromMime(mime, dest), mime))
        }
        title to list
      }
    }.getOrNull()
  }

  private fun fetchOEmbedMetadata(url: String, platform: String): Pair<String, String?>? {
    val endpoint =
      when (platform) {
        "YouTube" -> "https://www.youtube.com/oembed?format=json&url=${java.net.URLEncoder.encode(url, "UTF-8")}"
        "TikTok" -> "https://www.tiktok.com/oembed?url=${java.net.URLEncoder.encode(url, "UTF-8")}"
        "SoundCloud" -> "https://soundcloud.com/oembed?format=json&url=${java.net.URLEncoder.encode(url, "UTF-8")}"
        "Spotify" -> "https://open.spotify.com/oembed?url=${java.net.URLEncoder.encode(url, "UTF-8")}"
        "Vimeo" -> "https://vimeo.com/api/oembed.json?url=${java.net.URLEncoder.encode(url, "UTF-8")}"
        else -> return null
      }
    return runCatching {
      val req = Request.Builder().url(endpoint).header("User-Agent", userAgent).get().build()
      client.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) return null
        val json = JSONObject(resp.body?.string().orEmpty())
        val title = json.optString("title")
        val thumb = json.optString("thumbnail_url").takeIf { it.startsWith("http") }
        title to thumb
      }
    }.getOrNull()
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

  private fun extractTitleFromHtml(html: String): String? {
    val ogTitle = extractMetaContent(html, "og:title")
    if (!ogTitle.isNullOrBlank()) return decodeHtmlEntities(ogTitle)
    val titleRegex = Regex("""<title[^>]*>(.*?)</title>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    return titleRegex.find(html)?.groupValues?.getOrNull(1)?.let { decodeHtmlEntities(it.trim()) }
  }

  private fun extractMetaRefreshUrl(html: String, baseUrl: String): String? {
    val regex = Regex("""http-equiv=["']refresh["'][^>]*content=["'][^"']*url=([^"'\s>]+)""", RegexOption.IGNORE_CASE)
    val raw = regex.find(html)?.groupValues?.getOrNull(1) ?: return null
    return resolveRelativeUrl(baseUrl, decodeHtmlEntities(raw))
  }

  private fun extractMediaFromHtml(html: String, baseUrl: String): List<MediaCandidate> {
    val results = mutableListOf<MediaCandidate>()
    listOf("og:video:secure_url", "og:video:url", "og:video", "twitter:player:stream").forEach { prop ->
      extractMetaContent(html, prop)?.let { raw ->
        val resolved = resolveRelativeUrl(baseUrl, decodeHtmlEntities(raw))
        if (resolved.startsWith("http") && !resolved.endsWith(".html")) {
          results.add(MediaCandidate(resolved, "Page Video ($prop)", MediaType.VIDEO, "video/mp4"))
        }
      }
    }
    listOf("og:audio:secure_url", "og:audio").forEach { prop ->
      extractMetaContent(html, prop)?.let { raw ->
        val resolved = resolveRelativeUrl(baseUrl, decodeHtmlEntities(raw))
        if (resolved.startsWith("http")) {
          results.add(MediaCandidate(resolved, "Page Audio", MediaType.AUDIO, "audio/mpeg"))
        }
      }
    }
    listOf("og:image:secure_url", "og:image", "twitter:image").forEach { prop ->
      extractMetaContent(html, prop)?.let { raw ->
        val resolved = resolveRelativeUrl(baseUrl, decodeHtmlEntities(raw))
        if (resolved.startsWith("http")) {
          val mime = inferMimeFromUrl(resolved).let { if (it == "application/octet-stream") "image/jpeg" else it }
          results.add(MediaCandidate(resolved, "Preview Image", MediaType.IMAGE, mime))
        }
      }
    }
    val mediaSrcRegex =
      Regex("""<(?:video|audio|source)[^>]+src=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
    mediaSrcRegex.findAll(html).take(4).forEach { match ->
      val resolved = resolveRelativeUrl(baseUrl, decodeHtmlEntities(match.groupValues[1]))
      if (resolved.startsWith("http")) {
        val mime = inferMimeFromUrl(resolved)
        val mt = mediaTypeFromMime(mime, resolved)
        results.add(MediaCandidate(resolved, "Embedded ${mt.label}", mt, mime))
      }
    }
    return results
  }

  private fun extractMetaContent(html: String, key: String): String? {
    val escaped = Regex.escape(key)
    val pattern1 =
      Regex(
        """<meta[^>]+(?:property|name)=["']$escaped["'][^>]+content=["']([^"']+)["']""",
        RegexOption.IGNORE_CASE,
      )
    val pattern2 =
      Regex(
        """<meta[^>]+content=["']([^"']+)["'][^>]+(?:property|name)=["']$escaped["']""",
        RegexOption.IGNORE_CASE,
      )
    return pattern1.find(html)?.groupValues?.getOrNull(1)
      ?: pattern2.find(html)?.groupValues?.getOrNull(1)
  }

  private fun resolveRelativeUrl(baseUrl: String, target: String): String {
    return runCatching { URI(baseUrl).resolve(target).toString() }.getOrDefault(target)
  }

  private fun decodeHtmlEntities(text: String): String =
    text
      .replace("&amp;", "&")
      .replace("&quot;", "\"")
      .replace("&#39;", "'")
      .replace("&lt;", "<")
      .replace("&gt;", ">")
      .trim()

  private fun suggestTitleFromUrl(url: String, platform: String): String {
    val segment =
      runCatching { URI(url).path?.trimEnd('/')?.substringAfterLast('/') }.getOrNull().orEmpty()
    return if (segment.isNotBlank() && segment.length <= 48) {
      segment
    } else {
      "$platform Save"
    }
  }

  fun inferMimeFromUrl(url: String): String {
    val clean = url.lowercase().substringBefore('?').substringBefore('#')
    return when {
      clean.endsWith(".mp4") -> "video/mp4"
      clean.endsWith(".webm") -> "video/webm"
      clean.endsWith(".mov") -> "video/quicktime"
      clean.endsWith(".mp3") -> "audio/mpeg"
      clean.endsWith(".m4a") -> "audio/mp4"
      clean.endsWith(".wav") -> "audio/wav"
      clean.endsWith(".png") -> "image/png"
      clean.endsWith(".webp") -> "image/webp"
      clean.endsWith(".gif") -> "image/gif"
      clean.endsWith(".jpg") || clean.endsWith(".jpeg") -> "image/jpeg"
      clean.endsWith(".pdf") -> "application/pdf"
      else -> "application/octet-stream"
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

  private fun defaultMimeFor(mediaType: MediaType): String =
    when (mediaType) {
      MediaType.VIDEO -> "video/mp4"
      MediaType.AUDIO -> "audio/mpeg"
      MediaType.IMAGE -> "image/jpeg"
      MediaType.PDF -> "application/pdf"
    }
}
