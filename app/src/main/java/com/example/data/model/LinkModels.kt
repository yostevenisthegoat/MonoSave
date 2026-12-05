package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.net.URI
import java.util.Locale

enum class ReadingStatus(val label: String) {
  UNREAD("Unread"),
  READING("Reading"),
  COMPLETED("Completed");

  fun next(): ReadingStatus =
    when (this) {
      UNREAD -> READING
      READING -> COMPLETED
      COMPLETED -> UNREAD
    }
}

enum class LinkLifecycleStatus(val label: String) {
  ACTIVE("Active"),
  ARCHIVED("Archived"),
  TRASHED("Trash"),
}

enum class LinkHealthStatus(val label: String) {
  UNKNOWN("Unchecked"),
  HEALTHY("Reachable"),
  BROKEN("Broken"),
}

enum class LinkSortOption(val label: String) {
  DATE_DESC("Newest Saved"),
  DATE_ASC("Oldest Saved"),
  RECENTLY_OPENED("Recently Opened"),
  TITLE_ASC("Title A–Z"),
  DOMAIN_ASC("Domain A–Z"),
  MANUAL("Manual Order"),
}

enum class LinkDateFilter(val label: String, val daysBack: Int?) {
  ALL("Any Time", null),
  TODAY("Today", 1),
  WEEK("Last 7 Days", 7),
  MONTH("Last 30 Days", 30),
}

enum class LinkSmartView(val label: String) {
  ALL("All"),
  FAVORITES("Favorites"),
  RECENTLY_SAVED("Recently Saved"),
  RECENTLY_OPENED("Recently Opened"),
  UNREAD("Unread"),
  READING("Reading"),
  COMPLETED("Completed"),
  BROKEN("Broken"),
  ARCHIVE("Archive"),
  TRASH("Trash"),
}

@Entity(tableName = "saved_links")
data class SavedLinkEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val url: String,
  val normalizedUrl: String,
  val title: String,
  val description: String = "",
  val notes: String = "",
  val thumbnailUrl: String? = null,
  val faviconUrl: String? = null,
  val domain: String,
  val platformName: String,
  val category: String,
  val collectionId: Long? = null,
  val tagsCsv: String = "",
  val readingStatus: String = ReadingStatus.UNREAD.name,
  val lifecycleStatus: String = LinkLifecycleStatus.ACTIVE.name,
  val isFavorite: Boolean = false,
  val healthStatus: String = LinkHealthStatus.UNKNOWN.name,
  val lastHttpCode: Int? = null,
  val lastCheckedAt: Long? = null,
  val openCount: Int = 0,
  val lastOpenedAt: Long? = null,
  val manualOrder: Int = 0,
  val createdAt: Long = System.currentTimeMillis(),
  val updatedAt: Long = System.currentTimeMillis(),
) {
  fun resolvedReadingStatus(): ReadingStatus =
    runCatching { ReadingStatus.valueOf(readingStatus) }.getOrDefault(ReadingStatus.UNREAD)

  fun resolvedLifecycleStatus(): LinkLifecycleStatus =
    runCatching { LinkLifecycleStatus.valueOf(lifecycleStatus) }.getOrDefault(LinkLifecycleStatus.ACTIVE)

  fun resolvedHealthStatus(): LinkHealthStatus =
    runCatching { LinkHealthStatus.valueOf(healthStatus) }.getOrDefault(LinkHealthStatus.UNKNOWN)

  fun tagList(): List<String> =
    tagsCsv
      .split(',')
      .map { it.trim() }
      .filter { it.isNotBlank() }
      .distinctBy { it.lowercase(Locale.US) }
}

@Entity(tableName = "link_collections")
data class LinkCollectionEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val name: String,
  val parentId: Long? = null,
  val createdAt: Long = System.currentTimeMillis(),
)

object UrlNormalizer {
  private val trackingParams =
    setOf(
      "utm_source",
      "utm_medium",
      "utm_campaign",
      "utm_term",
      "utm_content",
      "fbclid",
      "gclid",
      "igshid",
      "si",
    )

  fun ensureScheme(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isBlank()) return ""
    return if (trimmed.startsWith("http://", ignoreCase = true) ||
      trimmed.startsWith("https://", ignoreCase = true)
    ) {
      trimmed
    } else {
      "https://$trimmed"
    }
  }

  fun normalizeForDuplicateCheck(raw: String): String {
    val withScheme = ensureScheme(raw)
    if (withScheme.isBlank()) return ""
    return runCatching {
      val uri = URI(withScheme)
      val host = uri.host?.lowercase(Locale.US)?.removePrefix("www.") ?: return withScheme.lowercase(Locale.US)
      val path = (uri.rawPath ?: "").trimEnd('/')
      val filteredQuery =
        uri.rawQuery
          ?.split('&')
          ?.filter { pair ->
            val key = pair.substringBefore('=').lowercase(Locale.US)
            pair.isNotBlank() && key !in trackingParams
          }
          ?.sorted()
          ?.joinToString("&")
          ?.takeIf { it.isNotBlank() }
      buildString {
        append(host)
        append(path)
        if (filteredQuery != null) {
          append('?')
          append(filteredQuery)
        }
      }
    }.getOrDefault(withScheme.trim().trimEnd('/').lowercase(Locale.US))
  }

  fun extractDomain(url: String): String {
    val withScheme = ensureScheme(url)
    return runCatching {
      URI(withScheme).host?.lowercase(Locale.US)?.removePrefix("www.").orEmpty()
    }.getOrDefault("").ifBlank { "web" }
  }
}

object DomainRecognizer {
  data class RecognizedSite(
    val name: String,
    val defaultCategory: String,
    val defaultFaviconUrl: String?,
  )

  fun recognize(url: String): RecognizedSite {
    val domain = UrlNormalizer.extractDomain(url)
    val favicon = if (domain != "web") "https://$domain/favicon.ico" else null
    val site =
      when {
        matches(domain, "youtube.com", "youtu.be", "music.youtube.com") ->
          "YouTube" to "Video & Media"
        matches(domain, "tiktok.com", "vm.tiktok.com", "vt.tiktok.com") ->
          "TikTok" to "Video & Media"
        matches(domain, "instagram.com", "instagr.am") ->
          "Instagram" to "Social"
        matches(domain, "x.com", "twitter.com", "t.co") ->
          "X" to "Social"
        matches(domain, "reddit.com", "redd.it", "v.redd.it", "i.redd.it") ->
          "Reddit" to "Community"
        matches(domain, "github.com", "gist.github.com", "github.io") ->
          "GitHub" to "Development"
        matches(domain, "stackoverflow.com", "stackexchange.com", "developer.android.com", "kotlinlang.org") ->
          "Tech Docs" to "Development"
        matches(domain, "facebook.com", "fb.watch", "fb.com") ->
          "Facebook" to "Social"
        matches(domain, "threads.net", "threads.com") ->
          "Threads" to "Social"
        matches(domain, "linkedin.com") ->
          "LinkedIn" to "Career & Social"
        matches(domain, "spotify.com", "open.spotify.com", "spotify.link") ->
          "Spotify" to "Audio & Music"
        matches(domain, "soundcloud.com", "on.soundcloud.com") ->
          "SoundCloud" to "Audio & Music"
        matches(domain, "vimeo.com", "player.vimeo.com") ->
          "Vimeo" to "Video & Media"
        matches(domain, "twitch.tv", "clips.twitch.tv") ->
          "Twitch" to "Video & Media"
        matches(domain, "pinterest.com", "pin.it") ->
          "Pinterest" to "Design & Inspiration"
        matches(domain, "figma.com", "dribbble.com", "behance.net") ->
          "Design" to "Design & Inspiration"
        matches(domain, "medium.com", "substack.com", "dev.to", "hashnode.dev") ->
          "Articles" to "Reading & Articles"
        matches(domain, "wikipedia.org", "arxiv.org", "scholar.google.com") ->
          "Reference" to "Research & Docs"
        matches(domain, "notion.so", "notion.site", "docs.google.com") ->
          "Workspace" to "Research & Docs"
        matches(domain, "amazon.com", "ebay.com", "etsy.com") ->
          "Shopping" to "Shopping"
        matches(domain, "weibo.com", "weibo.cn", "m.weibo.cn") ->
          "Weibo" to "Social"
        matches(domain, "bilibili.com", "b23.tv") ->
          "Bilibili" to "Video & Media"
        matches(domain, "tumblr.com") ->
          "Tumblr" to "Social"
        else -> prettyHost(domain) to "General"
      }
    return RecognizedSite(
      name = site.first,
      defaultCategory = site.second,
      defaultFaviconUrl = favicon,
    )
  }

  private fun matches(host: String, vararg targets: String): Boolean =
    targets.any { t -> host == t || host.endsWith(".$t") }

  private fun prettyHost(domain: String): String {
    val core = domain.substringBeforeLast('.').ifBlank { domain }
    return core.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString() }
  }
}

object AutoCategorizer {
  val presetCategories =
    listOf(
      "Video & Media",
      "Development",
      "Reading & Articles",
      "Social",
      "Audio & Music",
      "Research & Docs",
      "Design & Inspiration",
      "Community",
      "Shopping",
      "General",
    )

  fun categorize(url: String, title: String, description: String): String {
    val recognized = DomainRecognizer.recognize(url)
    if (recognized.defaultCategory != "General") return recognized.defaultCategory

    val text = "${url.lowercase(Locale.US)} ${title.lowercase(Locale.US)} ${description.lowercase(Locale.US)}"
    return when {
      containsAny(text, "github", "api", "sdk", "kotlin", "python", "code", "programming", "docs", "tutorial") ->
        "Development"
      containsAny(text, "video", "watch", "trailer", "stream", "episode", "clip", "movie") ->
        "Video & Media"
      containsAny(text, "music", "podcast", "album", "song", "playlist", "audio", "track") ->
        "Audio & Music"
      containsAny(text, "article", "blog", "news", "essay", "guide", "review", "report") ->
        "Reading & Articles"
      containsAny(text, "research", "paper", "study", "wiki", "reference", "journal") ->
        "Research & Docs"
      containsAny(text, "design", "ui", "ux", "typography", "illustration", "portfolio", "photo") ->
        "Design & Inspiration"
      containsAny(text, "buy", "price", "shop", "store", "deal", "product", "cart") ->
        "Shopping"
      else -> "General"
    }
  }

  private fun containsAny(haystack: String, vararg words: String): Boolean =
    words.any { haystack.contains(it) }
}
