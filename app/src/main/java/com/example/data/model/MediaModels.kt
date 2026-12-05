package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class MediaType(val label: String) {
  VIDEO("Video"),
  AUDIO("Audio"),
  IMAGE("Image"),
  PDF("PDF"),
}

@Entity(tableName = "saved_media")
data class SavedMediaEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val title: String,
  val fileName: String,
  val mediaType: String,
  val mimeType: String,
  val platform: String,
  val sourceUrl: String,
  val localFilePath: String,
  val thumbnailPath: String? = null,
  val fileSizeBytes: Long = 0L,
  val durationMs: Long = 0L,
  val isFavorite: Boolean = false,
  val createdAt: Long = System.currentTimeMillis(),
) {
  fun resolvedMediaType(): MediaType =
    runCatching { MediaType.valueOf(mediaType) }.getOrDefault(MediaType.IMAGE)
}

data class PlatformInfo(
  val id: String,
  val name: String,
  val shortTag: String,
  val domains: List<String>,
  val sampleHint: String,
  val capabilities: String,
  val featuredOnHome: Boolean = false,
)

object SupportedPlatformsCatalog {
  val all: List<PlatformInfo> =
    listOf(
      PlatformInfo(
        id = "tiktok",
        name = "TikTok",
        shortTag = "TT",
        domains = listOf("tiktok.com", "vm.tiktok.com", "vt.tiktok.com"),
        sampleHint = "https://www.tiktok.com/@creator/video/...",
        capabilities = "Public metadata, shortlink unwrapping & custom server stream",
        featuredOnHome = true,
      ),
      PlatformInfo(
        id = "youtube",
        name = "YouTube",
        shortTag = "YT",
        domains = listOf("youtube.com", "youtu.be", "music.youtube.com"),
        sampleHint = "https://youtu.be/...",
        capabilities = "Public oEmbed info, thumbnail save & custom server stream",
        featuredOnHome = true,
      ),
      PlatformInfo(
        id = "instagram",
        name = "Instagram",
        shortTag = "IG",
        domains = listOf("instagram.com", "instagr.am"),
        sampleHint = "https://www.instagram.com/reel/...",
        capabilities = "OpenGraph media extraction & custom server stream",
        featuredOnHome = true,
      ),
      PlatformInfo(
        id = "x",
        name = "X",
        shortTag = "X",
        domains = listOf("x.com", "twitter.com", "t.co"),
        sampleHint = "https://x.com/user/status/...",
        capabilities = "Redirect tracing, OpenGraph preview & custom server stream",
        featuredOnHome = true,
      ),
      PlatformInfo(
        id = "spotify",
        name = "Spotify",
        shortTag = "SP",
        domains = listOf("open.spotify.com", "spotify.link"),
        sampleHint = "https://open.spotify.com/track/...",
        capabilities = "Track/album oEmbed metadata, artwork & custom server",
        featuredOnHome = true,
      ),
      PlatformInfo(
        id = "soundcloud",
        name = "SoundCloud",
        shortTag = "SC",
        domains = listOf("soundcloud.com", "on.soundcloud.com"),
        sampleHint = "https://soundcloud.com/artist/track",
        capabilities = "Shortlink resolution, oEmbed & artwork extraction",
      ),
      PlatformInfo(
        id = "reddit",
        name = "Reddit",
        shortTag = "RD",
        domains = listOf("reddit.com", "redd.it", "v.redd.it", "i.redd.it"),
        sampleHint = "https://www.reddit.com/r/.../comments/...",
        capabilities = "Public JSON post media & direct i.redd.it/v.redd.it extraction",
      ),
      PlatformInfo(
        id = "facebook",
        name = "Facebook",
        shortTag = "FB",
        domains = listOf("facebook.com", "fb.watch", "fb.com"),
        sampleHint = "https://fb.watch/...",
        capabilities = "Shortlink resolution & OpenGraph video/image extraction",
      ),
      PlatformInfo(
        id = "pinterest",
        name = "Pinterest",
        shortTag = "PI",
        domains = listOf("pinterest.com", "pin.it"),
        sampleHint = "https://pin.it/...",
        capabilities = "Shortlink unwrapping & high-res pin media extraction",
      ),
      PlatformInfo(
        id = "vimeo",
        name = "Vimeo",
        shortTag = "VM",
        domains = listOf("vimeo.com", "player.vimeo.com"),
        sampleHint = "https://vimeo.com/...",
        capabilities = "oEmbed metadata & OpenGraph video discovery",
      ),
      PlatformInfo(
        id = "twitch",
        name = "Twitch",
        shortTag = "TW",
        domains = listOf("twitch.tv", "clips.twitch.tv"),
        sampleHint = "https://clips.twitch.tv/...",
        capabilities = "Clip metadata & custom server stream support",
      ),
      PlatformInfo(
        id = "weibo",
        name = "Weibo",
        shortTag = "WB",
        domains = listOf("weibo.com", "weibo.cn", "m.weibo.cn"),
        sampleHint = "https://weibo.com/...",
        capabilities = "Public post media & image extraction",
      ),
      PlatformInfo(
        id = "bilibili",
        name = "Bilibili",
        shortTag = "BL",
        domains = listOf("bilibili.com", "b23.tv"),
        sampleHint = "https://b23.tv/...",
        capabilities = "Shortlink unwrapping & cover/metadata capture",
      ),
      PlatformInfo(
        id = "threads",
        name = "Threads",
        shortTag = "TH",
        domains = listOf("threads.net", "threads.com"),
        sampleHint = "https://www.threads.net/@user/post/...",
        capabilities = "OpenGraph media & post snapshot",
      ),
      PlatformInfo(
        id = "tumblr",
        name = "Tumblr",
        shortTag = "TM",
        domains = listOf("tumblr.com"),
        sampleHint = "https://www.tumblr.com/...",
        capabilities = "Direct media tag & OpenGraph extraction",
      ),
      PlatformInfo(
        id = "direct",
        name = "Direct Media & Shortlinks",
        shortTag = "URL",
        domains = listOf("bit.ly", "tinyurl.com", "t.co", "safelinku.com", "boost.ink"),
        sampleHint = "https://example.com/clip.mp4",
        capabilities = "Direct MP4/MP3/PNG/PDF download & multi-hop redirect unwrapping",
      ),
    )

  val homeFeatured: List<PlatformInfo> = all.filter { it.featuredOnHome }
}
