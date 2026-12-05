package com.example.data.network

import com.example.data.model.AutoCategorizer
import com.example.data.model.DomainRecognizer
import com.example.data.model.LinkHealthStatus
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

class LinkMetadataFetcher {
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

      // Try specialized fast JSON/oEmbed metadata for social/media sites first when helpful
      fetchSpecializedMetadata(startUrl)?.let { special ->
        val resolvedDomain = UrlNormalizer.extractDomain(special.resolvedUrl)
        val recognized = DomainRecognizer.recognize(special.resolvedUrl)
        val cat = AutoCategorizer.categorize(special.resolvedUrl, special.title, special.description)
        return@withContext LinkPreviewResult(
          resolvedUrl = special.resolvedUrl,
          title = special.title,
          description = special.description,
          thumbnailUrl = special.thumbnailUrl,
          faviconUrl = special.faviconUrl ?: recognized.defaultFaviconUrl ?: googleFavicon,
          domain = resolvedDomain,
          platformName = recognized.name,
          suggestedCategory = cat,
          metadataAvailable = true,
        )
      }

      // General HTML OpenGraph / Meta / Favicon extraction
      val htmlResult =
        runCatching {
          val req =
            Request.Builder()
              .url(startUrl)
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
              ).ifBlank { "Saved from $dom" }
            val thumb =
              resolveUrl(
                finalUrl,
                extractMeta(html, "og:image:secure_url")
                  ?: extractMeta(html, "og:image")
                  ?: extractMeta(html, "twitter:image:src")
                  ?: extractMeta(html, "twitter:image"),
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

      htmlResult
        ?: LinkPreviewResult(
          resolvedUrl = startUrl,
          title = fallbackTitle,
          description = "Saved link from $fallbackDomain (preview unavailable offline or blocked)",
          thumbnailUrl = null,
          faviconUrl = fallbackSite.defaultFaviconUrl ?: googleFavicon,
          domain = fallbackDomain,
          platformName = fallbackSite.name,
          suggestedCategory = AutoCategorizer.categorize(startUrl, fallbackTitle, ""),
          metadataAvailable = false,
        )
    }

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

  private fun fetchSpecializedMetadata(url: String): LinkPreviewResult? {
    val domain = UrlNormalizer.extractDomain(url)
    return when {
      domain.contains("youtube.com") || domain == "youtu.be" -> fetchOEmbed(
        oembedEndpoint = "https://www.youtube.com/oembed?format=json&url=${URLEncoder.encode(url, "UTF-8")}",
        originalUrl = url,
        fallbackDescPrefix = "YouTube video",
      )
      domain.contains("spotify.com") -> fetchOEmbed(
        oembedEndpoint = "https://open.spotify.com/oembed?url=${URLEncoder.encode(url, "UTF-8")}",
        originalUrl = url,
        fallbackDescPrefix = "Spotify audio",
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
        val thumb = json.optString("thumbnail_url").takeIf { it.startsWith("http") }
        val desc =
          if (author != null) "$fallbackDescPrefix by $author" else fallbackDescPrefix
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
      if (sb.indexOf("</head>", ignoreCase = true) >= 0 && total > 32_000) break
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
