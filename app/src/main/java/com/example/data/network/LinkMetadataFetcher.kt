package com.example.data.network

import android.content.Context
import com.example.data.model.AutoCategorizer
import com.example.data.model.DomainRecognizer
import com.example.data.model.LinkHealthStatus
import com.example.data.model.MediaType
import com.example.data.model.UrlNormalizer
import java.net.URI
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject

data class LinkPreviewResult(
  val resolvedUrl: String,
  val title: String,
  val description: String,
  val thumbnailUrl: String?,
  val faviconUrl: String?,
  val domain: String,
  val platformName: String,
  val suggestedCategory: String,
  val metadataAvailable: Boolean,
)

data class LinkHealthCheckResult(
  val status: LinkHealthStatus,
  val httpCode: Int?,
  val detail: String,
)

class LinkMetadataFetcher(
  private val context: Context? = null,
  private val extractorEngine: LinkExtractorEngine = LinkExtractorEngine(),
) {
  private val client: OkHttpClient by lazy {
    OkHttpClient.Builder()
      .connectTimeout(8, TimeUnit.SECONDS)
      .readTimeout(12, TimeUnit.SECONDS)
      .followRedirects(true)
      .followSslRedirects(true)
      .build()
  }

  private val browserUserAgent =
    "Mozilla/5.0 (Linux; Android 15; Pixel 9) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

  suspend fun fetchPreview(rawUrl: String): LinkPreviewResult =
    withContext(Dispatchers.IO) {
      val startUrl = UrlNormalizer.ensureScheme(rawUrl)
      val fallbackSite = DomainRecognizer.recognize(startUrl)
      val fallbackDomain = UrlNormalizer.extractDomain(startUrl)
      val fallbackTitle = buildFallbackTitle(startUrl, fallbackSite.name)
      val googleFavicon =
        if (fallbackDomain != "web") {
          "https://www.google.com/s2/favicons?domain=${URLEncoder.encode(fallbackDomain, "UTF-8")}&sz=128"
        } else null

      // 1. Multi-platform metadata + stream resolution (covers YouTube, TikTok, Instagram, Facebook,
      // X, Reddit, Vimeo, Twitch, Bilibili, SoundCloud, Spotify, Pinterest, Weibo, Tumblr, Direct videos, etc.)
      val engineInfo = extractorEngine.inspectMetadataBestEffort(startUrl)
      val effectiveUrl = engineInfo?.resolvedUrl ?: startUrl

      // 2. Specialized fast JSON/oEmbed enrichment (if needed or for extra fields)
      val specialized =
        if (engineInfo == null || engineInfo.description.isNullOrBlank() || engineInfo.thumbnailUrl.isNullOrBlank()) {
          fetchSpecializedMetadata(effectiveUrl)
        } else {
          null
        }

      // 3. Direct HTML OpenGraph / Twitter card / description / favicon pass (skipped if YouTube already resolved cleanly)
      val needHtmlPass =
        engineInfo == null ||
          engineInfo.description.isNullOrBlank() ||
          engineInfo.thumbnailUrl.isNullOrBlank()
      val htmlResult =
        if (needHtmlPass) {
          fetchHtmlOpenGraph(effectiveUrl, googleFavicon)
        } else {
          null
        }

      val resolvedUrl = htmlResult?.resolvedUrl ?: specialized?.resolvedUrl ?: effectiveUrl
      val recognized = DomainRecognizer.recognize(resolvedUrl)
      val resolvedDomain = UrlNormalizer.extractDomain(resolvedUrl)

      val bestTitle =
        listOfNotNull(
          engineInfo?.title?.takeIf { !isGenericTitle(it, recognized.name) },
          specialized?.title?.takeIf { !isGenericTitle(it, recognized.name) },
          htmlResult?.title?.takeIf { !isGenericTitle(it, recognized.name) },
          engineInfo?.title,
          specialized?.title,
          htmlResult?.title,
        ).firstOrNull { it.isNotBlank() } ?: fallbackTitle

      val bestDescription =
        listOfNotNull(
          engineInfo?.description?.takeIf { !isGenericDescription(it) },
          specialized?.description?.takeIf { !isGenericDescription(it) },
          htmlResult?.description?.takeIf { !isGenericDescription(it) },
        ).firstOrNull { it.isNotBlank() }
          ?: buildRichFallbackDescription(engineInfo, recognized.name, resolvedDomain)

      // Choose candidate thumbnail URL and verify if remote image is reachable
      val candidateThumbs =
        listOfNotNull(
          engineInfo?.thumbnailUrl,
          specialized?.thumbnailUrl,
          htmlResult?.thumbnailUrl,
          engineInfo?.streams?.firstOrNull { it.mediaType == MediaType.IMAGE }?.url,
        ).distinct()

      var finalThumbnail = candidateThumbs.firstOrNull { isImageUrlReachable(it) }

      // Random Video Frame Fallback: if thumbnail is missing or blocked/unreachable,
      // capture a random non-black frame directly from a playable video stream!
      if (finalThumbnail == null) {
        val videoStreams =
          engineInfo?.streams
            ?.filter { it.mediaType == MediaType.VIDEO }
            ?.sortedWith(compareBy<StreamOption> { it.audioUrl != null }.thenBy { it.height.takeIf { h -> h > 0 } ?: 9999 })
            .orEmpty()

        for (vs in videoStreams.take(2)) {
          val captured =
            VideoFrameThumbnailHelper.captureRandomFrame(
              context = context,
              client = client,
              videoUrl = vs.url,
              userAgent = vs.userAgent?.takeIf { it.isNotBlank() } ?: browserUserAgent,
              referer = vs.referer,
            )
          if (captured != null) {
            finalThumbnail = captured
            break
          }
        }
      }

      // If it's a direct video URL that didn't go through streams (or stream wasn't captured), try URL itself if video
      if (finalThumbnail == null && isLikelyDirectVideoUrl(resolvedUrl)) {
        finalThumbnail =
          VideoFrameThumbnailHelper.captureRandomFrame(
            context = context,
            client = client,
            videoUrl = resolvedUrl,
            userAgent = browserUserAgent,
          )
      }

      // Last-resort candidate even if HEAD probe was strict (Coil handles GET with its own UA)
      if (finalThumbnail == null) {
        finalThumbnail = candidateThumbs.firstOrNull()
      }

      val resolvedFavicon =
        htmlResult?.faviconUrl
          ?: specialized?.faviconUrl
          ?: recognized.defaultFaviconUrl
          ?: if (resolvedDomain != "web") {
            "https://www.google.com/s2/favicons?domain=${URLEncoder.encode(resolvedDomain, "UTF-8")}&sz=128"
          } else googleFavicon

      val hasMetadata =
        engineInfo != null ||
          specialized != null ||
          htmlResult?.metadataAvailable == true ||
          finalThumbnail != null

      LinkPreviewResult(
        resolvedUrl = resolvedUrl,
        title = cleanHtmlText(bestTitle).take(180).ifBlank { fallbackTitle },
        description = cleanHtmlText(bestDescription).take(360),
        thumbnailUrl = finalThumbnail,
        faviconUrl = resolvedFavicon,
        domain = resolvedDomain,
        platformName = recognized.name,
        suggestedCategory = AutoCategorizer.categorize(resolvedUrl, bestTitle, bestDescription),
        metadataAvailable = hasMetadata,
      )
    }

  private fun fetchHtmlOpenGraph(
    targetUrl: String,
    googleFavicon: String?,
  ): LinkPreviewResult? =
    runCatching {
      val req =
        Request.Builder()
          .url(targetUrl)
          .header("User-Agent", browserUserAgent)
          .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
          .header("Accept-Language", "en-US,en;q=0.9")
          .get()
          .build()
      client.newCall(req).execute().use { resp ->
        val finalUrl = resp.request.url.toString()
        if (!resp.isSuccessful) return@runCatching null
        val contentType = resp.header("Content-Type").orEmpty().lowercase(Locale.US)
        if (!contentType.contains("html") && !contentType.contains("xml") && contentType.isNotBlank()) {
          val recognized = DomainRecognizer.recognize(finalUrl)
          val dom = UrlNormalizer.extractDomain(finalUrl)
          return@runCatching LinkPreviewResult(
            resolvedUrl = finalUrl,
            title = buildFallbackTitle(finalUrl, recognized.name),
            description = "Direct ${contentType.substringBefore(';')} resource on $dom",
            thumbnailUrl = if (contentType.startsWith("image/")) finalUrl else null,
            faviconUrl = googleFavicon ?: recognized.defaultFaviconUrl,
            domain = dom,
            platformName = recognized.name,
            suggestedCategory = recognized.defaultCategory,
            metadataAvailable = true,
          )
        }
        val html = readHtmlPrefix(resp.body)
        val recognized = DomainRecognizer.recognize(finalUrl)
        val dom = UrlNormalizer.extractDomain(finalUrl)
        val title =
          cleanHtmlText(
            extractMeta(html, "og:title")
              ?: extractMeta(html, "twitter:title")
              ?: extractTitleTag(html)
          ).ifBlank { buildFallbackTitle(finalUrl, recognized.name) }
        val description =
          cleanHtmlText(
            extractMeta(html, "og:description")
              ?: extractMeta(html, "twitter:description")
              ?: extractMeta(html, "description")
              ?: extractFirstParagraph(html)
          ).ifBlank { "Saved from $dom" }
        val thumb =
          resolveUrl(
            finalUrl,
            extractMeta(html, "og:image:secure_url")
              ?: extractMeta(html, "og:image")
              ?: extractMeta(html, "twitter:image:src")
              ?: extractMeta(html, "twitter:image")
              ?: extractVideoPoster(html)
              ?: extractImageSrcLink(html),
          )
        val icon =
          resolveUrl(finalUrl, extractFaviconHref(html))
            ?: recognized.defaultFaviconUrl
            ?: googleFavicon

        LinkPreviewResult(
          resolvedUrl = finalUrl,
          title = title.take(180),
          description = description.take(360),
          thumbnailUrl = thumb,
          faviconUrl = icon,
          domain = dom,
          platformName = recognized.name,
          suggestedCategory = AutoCategorizer.categorize(finalUrl, title, description),
          metadataAvailable = true,
        )
      }
    }.getOrNull()

  suspend fun checkLinkHealth(rawUrl: String): LinkHealthCheckResult =
    withContext(Dispatchers.IO) {
      val url = UrlNormalizer.ensureScheme(rawUrl)
      if (url.isBlank()) {
        return@withContext LinkHealthCheckResult(LinkHealthStatus.BROKEN, null, "Invalid URL")
      }
      runCatching {
        val headReq =
          Request.Builder()
            .url(url)
            .head()
            .header("User-Agent", browserUserAgent)
            .build()
        val headResult =
          client.newCall(headReq).execute().use { resp ->
            resp.code
          }
        if (headResult in 200..399) {
          return@withContext LinkHealthCheckResult(LinkHealthStatus.HEALTHY, headResult, "HTTP $headResult OK")
        }
        // Retry with GET Range since some servers reject HEAD
        val getReq =
          Request.Builder()
            .url(url)
            .get()
            .header("User-Agent", browserUserAgent)
            .header("Range", "bytes=0-1023")
            .build()
        val getCode =
          client.newCall(getReq).execute().use { resp ->
            resp.code
          }
        if (getCode in 200..399 || getCode == 416) {
          LinkHealthCheckResult(LinkHealthStatus.HEALTHY, getCode, "HTTP $getCode OK")
        } else {
          LinkHealthCheckResult(LinkHealthStatus.BROKEN, getCode, "HTTP $getCode")
        }
      }.getOrElse { err ->
        LinkHealthCheckResult(
          status = LinkHealthStatus.BROKEN,
          httpCode = null,
          detail = err.message ?: "Unreachable",
        )
      }
    }

  private fun isImageUrlReachable(url: String): Boolean {
    if (!url.startsWith("http")) return false
    return runCatching {
      val req =
        Request.Builder()
          .url(url)
          .head()
          .header("User-Agent", browserUserAgent)
          .build()
      client.newCall(req).execute().use { resp ->
        if (resp.isSuccessful) {
          val ct = resp.header("Content-Type").orEmpty().lowercase(Locale.US)
          ct.isBlank() || ct.startsWith("image/") || ct.contains("octet-stream")
        } else {
          // Some CDNs block HEAD; try tiny GET range
          val getReq =
            Request.Builder()
              .url(url)
              .get()
              .header("User-Agent", browserUserAgent)
              .header("Range", "bytes=0-63")
              .build()
          client.newCall(getReq).execute().use { r2 ->
            (r2.isSuccessful || r2.code == 416) &&
              r2.header("Content-Type").orEmpty().lowercase(Locale.US).let {
                it.isBlank() || it.startsWith("image/") || it.contains("octet-stream")
              }
          }
        }
      }
    }.getOrDefault(false)
  }

  private fun isLikelyDirectVideoUrl(url: String): Boolean {
    val clean = url.lowercase(Locale.US).substringBefore('?').substringBefore('#')
    return clean.endsWith(".mp4") || clean.endsWith(".webm") || clean.endsWith(".mov") || clean.endsWith(".m4v")
  }

  private fun isGenericTitle(title: String, platform: String): Boolean {
    val t = title.trim()
    return t.isBlank() ||
      t.equals(platform, ignoreCase = true) ||
      t.equals("$platform Media", ignoreCase = true) ||
      t.equals("$platform Video", ignoreCase = true) ||
      t.equals("$platform Post", ignoreCase = true)
  }

  private fun isGenericDescription(desc: String): Boolean {
    val d = desc.trim()
    return d.isBlank() ||
      d.startsWith("Saved from ", ignoreCase = true) ||
      d.startsWith("Saved link from ", ignoreCase = true)
  }

  private fun buildRichFallbackDescription(
    info: InspectedMediaInfo?,
    platformName: String,
    domain: String,
  ): String {
    if (info == null) {
      return "Saved link from $domain"
    }
    val parts =
      buildList {
        info.uploader?.takeIf { it.isNotBlank() }?.let { add("By $it") }
        if (info.durationSeconds > 0) add("${info.durationSeconds}s")
        val hasVideo = info.streams.any { it.mediaType == MediaType.VIDEO }
        val hasAudio = info.streams.any { it.mediaType == MediaType.AUDIO }
        when {
          hasVideo -> add("$platformName video")
          hasAudio -> add("$platformName audio")
          else -> add("Saved from $domain")
        }
      }
    return parts.joinToString(" • ")
  }

  private fun fetchSpecializedMetadata(url: String): LinkPreviewResult? {
    val domain = UrlNormalizer.extractDomain(url)
    return when {
      domain.contains("youtube.com") || domain == "youtu.be" -> {
        val ytId = PlatformExtractors(client, browserUserAgent).extractYouTubeId(url)
        val canonical = ytId?.let { "https://www.youtube.com/watch?v=$it" } ?: url
        fetchOEmbed(
          oembedEndpoint = "https://www.youtube.com/oembed?format=json&url=${URLEncoder.encode(canonical, "UTF-8")}",
          originalUrl = url,
          fallbackDescPrefix = "YouTube video",
        )
      }
      domain.contains("spotify.com") -> fetchOEmbed(
        oembedEndpoint = "https://open.spotify.com/oembed?url=${URLEncoder.encode(url, "UTF-8")}",
        originalUrl = url,
        fallbackDescPrefix = "Spotify audio",
      )
      domain.contains("vimeo.com") -> fetchOEmbed(
        oembedEndpoint = "https://vimeo.com/api/oembed.json?url=${URLEncoder.encode(url, "UTF-8")}",
        originalUrl = url,
        fallbackDescPrefix = "Vimeo video",
      )
      domain.contains("soundcloud.com") -> fetchOEmbed(
        oembedEndpoint = "https://soundcloud.com/oembed?format=json&url=${URLEncoder.encode(url, "UTF-8")}",
        originalUrl = url,
        fallbackDescPrefix = "SoundCloud track",
      )
      domain.contains("tiktok.com") -> fetchOEmbed(
        oembedEndpoint = "https://www.tiktok.com/oembed?url=${URLEncoder.encode(url, "UTF-8")}",
        originalUrl = url,
        fallbackDescPrefix = "TikTok video",
      )
      domain == "x.com" || domain == "twitter.com" -> fetchFxTwitterPreview(url)
      domain.contains("reddit.com") && url.contains("/comments/") -> fetchRedditPreview(url)
      else -> null
    }
  }

  private fun fetchOEmbed(
    oembedEndpoint: String,
    originalUrl: String,
    fallbackDescPrefix: String,
  ): LinkPreviewResult? =
    runCatching {
      val req = Request.Builder().url(oembedEndpoint).header("User-Agent", browserUserAgent).get().build()
      client.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) return@runCatching null
        val json = JSONObject(resp.body?.string().orEmpty())
        val title = json.optString("title").takeIf { it.isNotBlank() } ?: return@runCatching null
        val author = json.optString("author_name").takeIf { it.isNotBlank() }
        val apiDesc = json.optString("description").trim().takeIf { it.isNotBlank() }
        val thumb = json.optString("thumbnail_url").takeIf { it.startsWith("http") }
        val desc =
          apiDesc
            ?: if (author != null) "$fallbackDescPrefix by $author" else fallbackDescPrefix
        val recognized = DomainRecognizer.recognize(originalUrl)
        LinkPreviewResult(
          resolvedUrl = originalUrl,
          title = cleanHtmlText(title),
          description = cleanHtmlText(desc),
          thumbnailUrl = thumb,
          faviconUrl = recognized.defaultFaviconUrl,
          domain = UrlNormalizer.extractDomain(originalUrl),
          platformName = recognized.name,
          suggestedCategory = recognized.defaultCategory,
          metadataAvailable = true,
        )
      }
    }.getOrNull()

  private fun fetchFxTwitterPreview(url: String): LinkPreviewResult? =
    runCatching {
      val statusId = Regex("""/status/(\d+)""").find(url)?.groupValues?.get(1) ?: return@runCatching null
      val pathSegs = URI(url).path?.trim('/')?.split('/').orEmpty()
      val user = pathSegs.firstOrNull()?.takeIf { it.isNotBlank() && it != "status" } ?: "i"
      val req =
        Request.Builder()
          .url("https://api.fxtwitter.com/$user/status/$statusId")
          .header("User-Agent", browserUserAgent)
          .get()
          .build()
      client.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) return@runCatching null
        val tweet = JSONObject(resp.body?.string().orEmpty()).optJSONObject("tweet") ?: return@runCatching null
        val text = tweet.optString("text").trim()
        val author = tweet.optJSONObject("author")?.optString("name")?.takeIf { it.isNotBlank() }
        val screenName = tweet.optJSONObject("author")?.optString("screen_name")?.takeIf { it.isNotBlank() }
        val media = tweet.optJSONObject("media")
        val thumb =
          media?.optJSONArray("photos")?.optJSONObject(0)?.optString("url")?.takeIf { it.startsWith("http") }
            ?: media?.optJSONArray("videos")?.optJSONObject(0)?.optString("thumbnail_url")?.takeIf { it.startsWith("http") }
        val title =
          when {
            author != null && screenName != null -> "$author (@$screenName) on X"
            author != null -> "$author on X"
            else -> "X Post $statusId"
          }
        LinkPreviewResult(
          resolvedUrl = url,
          title = title,
          description = text.ifBlank { "Saved X post" }.take(320),
          thumbnailUrl = thumb,
          faviconUrl = "https://x.com/favicon.ico",
          domain = "x.com",
          platformName = "X",
          suggestedCategory = "Social",
          metadataAvailable = true,
        )
      }
    }.getOrNull()

  private fun fetchRedditPreview(url: String): LinkPreviewResult? =
    runCatching {
      val clean = url.substringBefore('?').trimEnd('/')
      val jsonUrl = if (clean.endsWith(".json")) clean else "$clean.json"
      val req = Request.Builder().url(jsonUrl).header("User-Agent", "MonoSaveAndroid/1.0").get().build()
      client.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) return@runCatching null
        val post =
          JSONArray(resp.body?.string().orEmpty())
            .optJSONObject(0)
            ?.optJSONObject("data")
            ?.optJSONArray("children")
            ?.optJSONObject(0)
            ?.optJSONObject("data")
            ?: return@runCatching null
        val title = post.optString("title").takeIf { it.isNotBlank() } ?: return@runCatching null
        val sub = post.optString("subreddit_name_prefixed").ifBlank { "Reddit" }
        val selftext = post.optString("selftext").trim()
        val thumb =
          post.optJSONObject("preview")
            ?.optJSONArray("images")
            ?.optJSONObject(0)
            ?.optJSONObject("source")
            ?.optString("url")
            ?.replace("&amp;", "&")
            ?.takeIf { it.startsWith("http") }
            ?: post.optString("thumbnail").takeIf { it.startsWith("http") }
        LinkPreviewResult(
          resolvedUrl = url,
          title = cleanHtmlText(title),
          description = selftext.ifBlank { "Posted in $sub" }.take(320),
          thumbnailUrl = thumb,
          faviconUrl = "https://www.reddit.com/favicon.ico",
          domain = "reddit.com",
          platformName = "Reddit",
          suggestedCategory = "Community",
          metadataAvailable = true,
        )
      }
    }.getOrNull()

  private fun readHtmlPrefix(body: okhttp3.ResponseBody?): String {
    if (body == null) return ""
    val reader = body.charStream()
    val buffer = CharArray(8192)
    val sb = StringBuilder()
    var total = 0
    while (total < 240_000) {
      val read = reader.read(buffer)
      if (read <= 0) break
      sb.append(buffer, 0, read)
      total += read
      if (sb.indexOf("</head>", ignoreCase = true) >= 0 && total > 64_000) break
    }
    return sb.toString()
  }

  private fun extractMeta(html: String, prop: String): String? {
    val esc = Regex.escape(prop)
    val r1 = Regex("""<meta[^>]+(?:property|name)=["']$esc["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
    val r2 = Regex("""<meta[^>]+content=["']([^"']+)["'][^>]+(?:property|name)=["']$esc["']""", RegexOption.IGNORE_CASE)
    return (r1.find(html) ?: r2.find(html))?.groupValues?.get(1)
  }

  private fun extractTitleTag(html: String): String? =
    Regex("""<title[^>]*>(.*?)</title>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
      .find(html)
      ?.groupValues
      ?.get(1)

  private fun extractFirstParagraph(html: String): String? {
    val matches = Regex("""<p[^>]*>(.*?)</p>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)).findAll(html)
    for (m in matches) {
      val cleaned = cleanHtmlText(m.groupValues[1].replace(Regex("<[^>]+>"), " "))
      if (cleaned.length >= 28) return cleaned
    }
    return null
  }

  private fun extractVideoPoster(html: String): String? =
    Regex("""<video[^>]+poster=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
      .find(html)?.groupValues?.get(1)

  private fun extractImageSrcLink(html: String): String? =
    Regex("""<link[^>]+rel=["']image_src["'][^>]+href=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
      .find(html)?.groupValues?.get(1)

  private fun extractFaviconHref(html: String): String? {
    val patterns =
      listOf(
        Regex("""<link[^>]+rel=["'][^"']*apple-touch-icon[^"']*["'][^>]+href=["']([^"']+)["']""", RegexOption.IGNORE_CASE),
        Regex("""<link[^>]+rel=["'][^"']*icon[^"']*["'][^>]+href=["']([^"']+)["']""", RegexOption.IGNORE_CASE),
        Regex("""<link[^>]+href=["']([^"']+)["'][^>]+rel=["'][^"']*icon[^"']*["']""", RegexOption.IGNORE_CASE),
      )
    return patterns.firstNotNullOfOrNull { it.find(html)?.groupValues?.get(1) }
  }

  private fun resolveUrl(baseUrl: String, raw: String?): String? {
    val trimmed = raw?.trim()?.replace("&amp;", "&") ?: return null
    if (trimmed.isBlank()) return null
    return runCatching {
      val resolved = URI(baseUrl).resolve(trimmed).toString()
      resolved.takeIf { it.startsWith("http://") || it.startsWith("https://") }
    }.getOrNull()
  }

  private fun cleanHtmlText(raw: String?): String {
    if (raw.isNullOrBlank()) return ""
    return raw
      .replace("&amp;", "&")
      .replace("&quot;", "\"")
      .replace("&#39;", "'")
      .replace("&apos;", "'")
      .replace("&lt;", "<")
      .replace("&gt;", ">")
      .replace("&nbsp;", " ")
      .replace(Regex("""\s+"""), " ")
      .trim()
  }

  private fun buildFallbackTitle(url: String, platformName: String): String {
    val path =
      runCatching { URI(url).path?.trim('/') }
        .getOrNull()
        ?.takeIf { it.isNotBlank() }
        ?.replace('-', ' ')
        ?.replace('_', ' ')
    return if (!path.isNullOrBlank()) {
      "$platformName — ${path.take(64)}"
    } else {
      platformName
    }
  }
}
