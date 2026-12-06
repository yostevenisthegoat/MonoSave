package com.example.data.network

import com.example.data.model.MediaType
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

internal data class PlatformExtractPayload(
  val title: String,
  val uploader: String? = null,
  val description: String? = null,
  val durationSeconds: Int = 0,
  val thumbnailUrl: String? = null,
  val streams: List<StreamOption> = emptyList(),
)

internal class PlatformExtractors(
  private val client: OkHttpClient,
  private val userAgent: String,
) {
  private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
  private val fastClient: OkHttpClient by lazy {
    client.newBuilder()
      .connectTimeout(6, TimeUnit.SECONDS)
      .readTimeout(9, TimeUnit.SECONDS)
      .build()
  }

  @Volatile private var cachedInvidiousInstances: List<String> = emptyList()
  @Volatile private var invidiousCacheTimeMs: Long = 0L
  @Volatile private var cachedPipedInstances: List<String> = emptyList()
  @Volatile private var pipedCacheTimeMs: Long = 0L

  fun extractCustomEndpoint(
    endpointUrl: String,
    targetUrl: String,
    preferAudio: Boolean,
  ): PlatformExtractPayload? {
    if (endpointUrl.isBlank()) return null
    return runCatching {
      val bodyJson =
        JSONObject()
          .put("url", targetUrl)
          .put("videoQuality", "1080")
          .put("downloadMode", if (preferAudio) "audio" else "auto")
          .toString()
      val req =
        Request.Builder()
          .url(endpointUrl)
          .post(bodyJson.toRequestBody(jsonMediaType))
          .header("Accept", "application/json")
          .header("Content-Type", "application/json")
          .header("User-Agent", userAgent)
          .build()
      client.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) return@runCatching null
        val root = JSONObject(resp.body?.string().orEmpty())
        val streams = mutableListOf<StreamOption>()
        val directUrl = root.optString("url").takeIf { it.startsWith("http") }
          ?: root.optJSONObject("data")?.optString("url")?.takeIf { it.startsWith("http") }
        if (directUrl != null) {
          val filename = root.optString("filename").ifBlank { "MonoSave Media" }
          val isAudio = preferAudio || filename.endsWith(".mp3", true) || filename.endsWith(".m4a", true)
          streams.add(
            StreamOption(
              id = "custom_primary",
              label = if (isAudio) "Audio Stream" else "Remote Endpoint Stream",
              url = directUrl,
              mediaType = if (isAudio) MediaType.AUDIO else MediaType.VIDEO,
              mimeType = if (isAudio) "audio/mpeg" else "video/mp4",
              height = if (isAudio) 0 else 1080,
            )
          )
          return@runCatching PlatformExtractPayload(title = filename, streams = streams)
        }
        val picker = root.optJSONArray("picker") ?: root.optJSONArray("downloads")
        if (picker != null) {
          for (i in 0 until picker.length()) {
            val item = picker.optJSONObject(i) ?: continue
            val u = item.optString("url").takeIf { it.startsWith("http") } ?: continue
            val typeStr = item.optString("type").lowercase()
            val mt =
              when {
                typeStr.contains("photo") || typeStr.contains("image") -> MediaType.IMAGE
                typeStr.contains("audio") -> MediaType.AUDIO
                else -> MediaType.VIDEO
              }
            streams.add(
              StreamOption(
                id = "custom_$i",
                label = item.optString("label").ifBlank { "Stream ${i + 1}" },
                url = u,
                mediaType = mt,
                mimeType =
                  when (mt) {
                    MediaType.IMAGE -> "image/jpeg"
                    MediaType.AUDIO -> "audio/mpeg"
                    else -> "video/mp4"
                  },
              )
            )
          }
        }
        if (streams.isNotEmpty()) {
          PlatformExtractPayload(title = root.optString("title").ifBlank { "MonoSave Media" }, streams = streams)
        } else null
      }
    }.getOrNull()
  }

  fun extractTikTok(url: String): PlatformExtractPayload? {
    // Primary: TikWM JSON API
    runCatching {
      val form = FormBody.Builder().add("url", url).add("hd", "1").build()
      val req =
        Request.Builder()
          .url("https://www.tikwm.com/api/")
          .post(form)
          .header("User-Agent", userAgent)
          .header("Accept", "application/json")
          .build()
      client.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) return@runCatching null
        val root = JSONObject(resp.body?.string().orEmpty())
        if (root.optInt("code", -1) != 0) return@runCatching null
        val data = root.optJSONObject("data") ?: return@runCatching null
        val title = data.optString("title").ifBlank { "TikTok Video" }
        val author = data.optJSONObject("author")?.optString("nickname")?.takeIf { it.isNotBlank() }
        val duration = data.optInt("duration", 0)
        val cover =
          data.optString("origin_cover").takeIf { it.startsWith("http") }
            ?: data.optString("cover").takeIf { it.startsWith("http") }
            ?: data.optString("ai_dynamic_cover").takeIf { it.startsWith("http") }
        val uniqueId = data.optJSONObject("author")?.optString("unique_id")?.takeIf { it.isNotBlank() }
        val descParts =
          buildList {
            if (!author.isNullOrBlank()) {
              add(if (!uniqueId.isNullOrBlank()) "$author (@$uniqueId)" else author)
            }
            if (duration > 0) add("${duration}s video")
            if (title.isNotBlank() && title != "TikTok Video") add(title)
          }
        val streams = mutableListOf<StreamOption>()

        fun normalizeTikWmUrl(raw: String): String? {
          val trimmed = raw.trim()
          return when {
            trimmed.startsWith("http") -> trimmed
            trimmed.startsWith("/") -> "https://www.tikwm.com$trimmed"
            else -> null
          }
        }
        val hdPlay = normalizeTikWmUrl(data.optString("hdplay"))
        val play = normalizeTikWmUrl(data.optString("play"))
        val music = normalizeTikWmUrl(data.optString("music"))
        val images = data.optJSONArray("images")

        if (hdPlay != null) {
          streams.add(
            StreamOption(
              id = "tt_hd",
              label = "HD Video (No Watermark)",
              url = hdPlay,
              mediaType = MediaType.VIDEO,
              mimeType = "video/mp4",
              height = 1080,
            )
          )
        }
        if (play != null && play != hdPlay) {
          streams.add(
            StreamOption(
              id = "tt_sd",
              label = "Standard Video (No Watermark)",
              url = play,
              mediaType = MediaType.VIDEO,
              mimeType = "video/mp4",
              height = 720,
            )
          )
        }
        if (images != null) {
          for (i in 0 until images.length()) {
            val imgUrl = images.optString(i).takeIf { it.startsWith("http") } ?: continue
            streams.add(
              StreamOption(
                id = "tt_img_$i",
                label = "Photo Slide ${i + 1}",
                url = imgUrl,
                mediaType = MediaType.IMAGE,
                mimeType = "image/jpeg",
              )
            )
          }
        }
        if (music != null) {
          streams.add(
            StreamOption(
              id = "tt_audio",
              label = "Original Audio (MP3)",
              url = music,
              mediaType = MediaType.AUDIO,
              mimeType = "audio/mpeg",
            )
          )
        }
        if (streams.isNotEmpty() || title != "TikTok Video" || cover != null) {
          return PlatformExtractPayload(
            title = title,
            uploader = author,
            description = descParts.joinToString(" • ").ifBlank { "TikTok video" },
            durationSeconds = duration,
            thumbnailUrl = cover,
            streams = streams,
          )
        }
      }
    }

    // Fallback: TikTok oEmbed + HTML rehydration / OpenGraph
    runCatching {
      val enc = URLEncoder.encode(url, "UTF-8")
      val req = Request.Builder().url("https://www.tiktok.com/oembed?url=$enc").header("User-Agent", userAgent).get().build()
      fastClient.newCall(req).execute().use { resp ->
        if (resp.isSuccessful) {
          val j = JSONObject(resp.body?.string().orEmpty())
          val oTitle = j.optString("title").takeIf { it.isNotBlank() }
          val oAuthor = j.optString("author_name").takeIf { it.isNotBlank() }
          val oThumb = j.optString("thumbnail_url").takeIf { it.startsWith("http") }
          if (oTitle != null || oThumb != null) {
            return PlatformExtractPayload(
              title = oTitle ?: (oAuthor?.let { "$it on TikTok" } ?: "TikTok Post"),
              uploader = oAuthor,
              description = listOfNotNull(oAuthor?.let { "By $it on TikTok" }, oTitle).joinToString(" — ").ifBlank { "TikTok post" },
              thumbnailUrl = oThumb,
              streams = emptyList(),
            )
          }
        }
      }
    }
    return extractOpenGraphOrHtml(url, "TikTok")
  }

  private data class InnerTubeClientSpec(
    val clientName: String,
    val clientId: String,
    val clientVersion: String,
    val userAgent: String,
    val extraFields: Map<String, Any>,
    val thirdPartyEmbed: String? = null,
  )

  fun extractYouTube(url: String, preferAudio: Boolean = false): PlatformExtractPayload? {
    val videoId = extractYouTubeId(url) ?: return null

    // Strategy 1: InnerTube player clients with exact client User-Agent + reachability probe
    val clients =
      listOf(
        InnerTubeClientSpec(
          clientName = "ANDROID_VR",
          clientId = "28",
          clientVersion = "1.65.10",
          userAgent = "com.google.android.apps.youtube.vr.oculus/1.65.10 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip",
          extraFields = mapOf("deviceMake" to "Oculus", "deviceModel" to "Quest 3", "androidSdkVersion" to 32, "osName" to "Android", "osVersion" to "12L"),
        ),
        InnerTubeClientSpec(
          clientName = "IOS",
          clientId = "5",
          clientVersion = "20.11.6",
          userAgent = "com.google.ios.youtube/20.11.6 (iPhone16,2; U; CPU iOS 18_3_1 like Mac OS X)",
          extraFields = mapOf("deviceMake" to "Apple", "deviceModel" to "iPhone16,2", "osName" to "iOS", "osVersion" to "18.3.1"),
        ),
        InnerTubeClientSpec(
          clientName = "ANDROID",
          clientId = "3",
          clientVersion = "20.10.38",
          userAgent = "com.google.android.youtube/20.10.38 (Linux; U; Android 15; Pixel 9) gzip",
          extraFields = mapOf("androidSdkVersion" to 35, "osName" to "Android", "osVersion" to "15"),
        ),
        InnerTubeClientSpec(
          clientName = "TVHTML5_SIMPLY_EMBEDDED_PLAYER",
          clientId = "85",
          clientVersion = "2.0",
          userAgent = "Mozilla/5.0 (ChromiumStylePlatform) Cobalt/Version",
          extraFields = mapOf("platform" to "TV", "osName" to "TV", "osVersion" to "4.0"),
          thirdPartyEmbed = "https://www.youtube.com/",
        ),
      )

    for (spec in clients) {
      val payload = queryInnerTube(videoId, spec)
      if (payload != null && payload.streams.isNotEmpty() && verifyPayloadReachable(payload, preferAudio)) {
        return payload
      }
    }

    // Strategy 2: Live Invidious public instances using local=true server-proxied streams
    for (base in getInvidiousInstances()) {
      val payload = queryInvidiousInstance(base, videoId)
      if (payload != null && payload.streams.isNotEmpty() && verifyPayloadReachable(payload, preferAudio)) {
        return payload
      }
    }

    // Strategy 3: Live Piped public API instances (pipedproxy streams)
    for (base in getPipedInstances()) {
      val payload = queryPipedInstance(base, videoId)
      if (payload != null && payload.streams.isNotEmpty() && verifyPayloadReachable(payload, preferAudio)) {
        return payload
      }
    }

    // Strategy 4: Watch HTML ytInitialPlayerResponse progressive formats
    queryYouTubeWatchHtml(videoId)?.let { payload ->
      if (payload.streams.isNotEmpty() && verifyPayloadReachable(payload, preferAudio)) {
        return payload
      }
    }

    // Strategy 5: Public cloud converter JSON API fallback (bypasses datacenter IP blocks)
    queryOceanSaverFallback(videoId, preferAudio)?.let { payload ->
      if (payload.streams.isNotEmpty()) {
        return payload
      }
    }

    return null
  }

  private fun verifyPayloadReachable(payload: PlatformExtractPayload, preferAudio: Boolean): Boolean {
    val candidates =
      if (preferAudio) {
        payload.streams.filter { it.mediaType == MediaType.AUDIO } + payload.streams
      } else {
        payload.streams.filter { it.mediaType == MediaType.VIDEO } + payload.streams
      }
    return candidates.distinct().take(3).any { stream ->
      val mainOk = probeStreamReachable(stream.url, stream.userAgent, stream.referer)
      val audioOk = stream.audioUrl == null || probeStreamReachable(stream.audioUrl, stream.userAgent, stream.referer)
      mainOk && audioOk
    }
  }

  private fun queryInnerTube(videoId: String, spec: InnerTubeClientSpec): PlatformExtractPayload? {
    return runCatching {
      val clientObj =
        JSONObject()
          .put("clientName", spec.clientName)
          .put("clientVersion", spec.clientVersion)
          .put("hl", "en")
          .put("gl", "US")
      spec.extraFields.forEach { (k, v) -> clientObj.put(k, v) }
      val contextObj = JSONObject().put("client", clientObj)
      if (spec.thirdPartyEmbed != null) {
        contextObj.put("thirdParty", JSONObject().put("embedUrl", spec.thirdPartyEmbed))
      }
      val body =
        JSONObject()
          .put("context", contextObj)
          .put("videoId", videoId)
          .put("contentCheckOk", true)
          .put("racyCheckOk", true)
          .toString()

      val req =
        Request.Builder()
          .url("https://www.youtube.com/youtubei/v1/player?prettyPrint=false")
          .post(body.toRequestBody(jsonMediaType))
          .header("Content-Type", "application/json")
          .header("Origin", "https://www.youtube.com")
          .header("X-YouTube-Client-Name", spec.clientId)
          .header("X-YouTube-Client-Version", spec.clientVersion)
          .header("User-Agent", spec.userAgent)
          .build()

      fastClient.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) return@runCatching null
        val root = JSONObject(resp.body?.string().orEmpty())
        val status = root.optJSONObject("playabilityStatus")?.optString("status")
        if (status != "OK") return@runCatching null
        parseYouTubePlayerJson(root, clientUserAgent = spec.userAgent)
      }
    }.getOrNull()
  }

  private fun parseYouTubePlayerJson(
    root: JSONObject,
    clientUserAgent: String,
  ): PlatformExtractPayload? {
    val details = root.optJSONObject("videoDetails")
    val videoId = details?.optString("videoId")?.takeIf { it.isNotBlank() }
    val title = details?.optString("title")?.takeIf { it.isNotBlank() } ?: "YouTube Video"
    val author = details?.optString("author")?.takeIf { it.isNotBlank() }
    val shortDesc = details?.optString("shortDescription")?.trim()?.takeIf { it.isNotBlank() }
    val duration = details?.optString("lengthSeconds")?.toIntOrNull() ?: 0
    val thumb =
      details?.optJSONObject("thumbnail")?.optJSONArray("thumbnails")?.let { arr ->
        if (arr.length() > 0) arr.optJSONObject(arr.length() - 1)?.optString("url")?.takeIf { it.startsWith("http") } else null
      } ?: videoId?.let { "https://i.ytimg.com/vi/$it/hqdefault.jpg" }

    val streaming = root.optJSONObject("streamingData") ?: return null
    val streams = mutableListOf<StreamOption>()

    // 1. Progressive muxed streams (audio + video in a single URL)
    val formats = streaming.optJSONArray("formats") ?: JSONArray()
    for (i in 0 until formats.length()) {
      val f = formats.optJSONObject(i) ?: continue
      val u = f.optString("url").takeIf { it.startsWith("http") } ?: continue
      val mime = f.optString("mimeType").substringBefore(';').ifBlank { "video/mp4" }
      val h = f.optInt("height", 360)
      val qualityLabel = f.optString("qualityLabel").ifBlank { "${h}p" }
      streams.add(
        StreamOption(
          id = "yt_prog_${f.optInt("itag", i)}",
          label = "Video $qualityLabel (MP4)",
          url = u,
          mediaType = MediaType.VIDEO,
          mimeType = mime,
          height = h,
          userAgent = clientUserAgent,
        )
      )
    }

    // 2. Adaptive streams (separate H.264 MP4 video + AAC M4A audio -> paired with MediaMuxer)
    val adaptive = streaming.optJSONArray("adaptiveFormats") ?: JSONArray()
    val audioCandidates = mutableListOf<Pair<Int, String>>()
    for (i in 0 until adaptive.length()) {
      val f = adaptive.optJSONObject(i) ?: continue
      val u = f.optString("url").takeIf { it.startsWith("http") } ?: continue
      val mime = f.optString("mimeType").lowercase()
      if (mime.startsWith("audio/mp4")) {
        val br = f.optInt("bitrate", 0)
        audioCandidates.add(br to u)
      }
    }
    audioCandidates.sortByDescending { it.first }
    val bestAudioUrl = audioCandidates.firstOrNull()?.second
    val standardAudioUrl = audioCandidates.lastOrNull()?.takeIf { audioCandidates.size > 1 && it.second != bestAudioUrl }?.second

    if (bestAudioUrl != null) {
      val seenHeights = streams.map { it.height }.toMutableSet()
      for (i in 0 until adaptive.length()) {
        val f = adaptive.optJSONObject(i) ?: continue
        val u = f.optString("url").takeIf { it.startsWith("http") } ?: continue
        val mime = f.optString("mimeType").lowercase()
        if (mime.startsWith("video/mp4") && mime.contains("avc1")) {
          val h = f.optInt("height", 0)
          if (h >= 360 && h !in seenHeights) {
            seenHeights.add(h)
            val qLabel = f.optString("qualityLabel").ifBlank { "${h}p" }
            streams.add(
              StreamOption(
                id = "yt_mux_${f.optInt("itag", i)}",
                label = "Video $qLabel (MP4)",
                url = u,
                audioUrl = bestAudioUrl,
                mediaType = MediaType.VIDEO,
                mimeType = "video/mp4",
                height = h,
                userAgent = clientUserAgent,
              )
            )
          }
        }
      }
      val highKbps = (audioCandidates.first().first / 1000).takeIf { it > 0 }
      streams.add(
        StreamOption(
          id = "yt_audio_high",
          label = if (highKbps != null) "High Quality Audio ${highKbps}kbps (M4A)" else "High Quality Audio (M4A)",
          url = bestAudioUrl,
          mediaType = MediaType.AUDIO,
          mimeType = "audio/mp4",
          userAgent = clientUserAgent,
        )
      )
      if (standardAudioUrl != null) {
        val lowKbps = (audioCandidates.last().first / 1000).takeIf { it > 0 }
        streams.add(
          StreamOption(
            id = "yt_audio_std",
            label = if (lowKbps != null) "Standard Audio ${lowKbps}kbps (M4A)" else "Standard Audio (M4A)",
            url = standardAudioUrl,
            mediaType = MediaType.AUDIO,
            mimeType = "audio/mp4",
            userAgent = clientUserAgent,
          )
        )
      }
    }

    if (streams.isEmpty()) return null
    val descText =
      shortDesc
        ?: listOfNotNull(author?.let { "By $it on YouTube" }, if (duration > 0) "${duration}s" else null)
          .joinToString(" • ")
          .ifBlank { "YouTube video" }
    return PlatformExtractPayload(
      title = title,
      uploader = author,
      description = descText.take(360),
      durationSeconds = duration,
      thumbnailUrl = thumb,
      streams = streams.sortedByDescending { it.height },
    )
  }

  private fun getInvidiousInstances(): List<String> {
    val now = System.currentTimeMillis()
    val fallback =
      listOf(
        "https://inv.nadeko.net",
        "https://invidious.nerdvpn.de",
        "https://yewtu.be",
        "https://invidious.privacydev.net",
        "https://yt.artemislena.eu",
        "https://iv.melmac.space",
      )
    if (cachedInvidiousInstances.isNotEmpty() && now - invidiousCacheTimeMs < 600_000L) {
      return cachedInvidiousInstances
    }
    val discovered =
      runCatching {
        val req =
          Request.Builder()
            .url("https://api.invidious.io/instances.json?sort_by=health,api")
            .header("User-Agent", userAgent)
            .get()
            .build()
        fastClient.newCall(req).execute().use { resp ->
          if (!resp.isSuccessful) return@runCatching emptyList<String>()
          val arr = JSONArray(resp.body?.string().orEmpty())
          val list = mutableListOf<String>()
          for (i in 0 until arr.length()) {
            val pair = arr.optJSONArray(i) ?: continue
            val meta = pair.optJSONObject(1) ?: continue
            if (meta.optString("type") == "https" && meta.optBoolean("api", false)) {
              val uri = meta.optString("uri").trimEnd('/')
              if (uri.startsWith("https://")) list.add(uri)
            }
          }
          list.take(6)
        }
      }.getOrDefault(emptyList())
    val merged = (discovered + fallback).distinct().take(8)
    cachedInvidiousInstances = merged
    invidiousCacheTimeMs = now
    return merged
  }

  private fun getPipedInstances(): List<String> {
    val now = System.currentTimeMillis()
    val fallback =
      listOf(
        "https://pipedapi.kavin.rocks",
        "https://pipedapi-libre.kavin.rocks",
        "https://pipedapi.adminforge.de",
        "https://api.piped.private.coffee",
        "https://pipedapi.ducks.party",
        "https://pipedapi.leptons.xyz",
        "https://api.piped.yt",
      )
    if (cachedPipedInstances.isNotEmpty() && now - pipedCacheTimeMs < 600_000L) {
      return cachedPipedInstances
    }
    val discovered =
      runCatching {
        val req =
          Request.Builder()
            .url("https://raw.githubusercontent.com/TeamPiped/documentation/main/content/docs/public-instances/index.md")
            .header("User-Agent", userAgent)
            .get()
            .build()
        fastClient.newCall(req).execute().use { resp ->
          if (!resp.isSuccessful) return@runCatching emptyList<String>()
          val md = resp.body?.string().orEmpty()
          Regex("""https://(?:pipedapi|api\.piped)[a-zA-Z0-9.-]*""")
            .findAll(md)
            .map { it.value.trimEnd('/') }
            .distinct()
            .take(6)
            .toList()
        }
      }.getOrDefault(emptyList())
    val merged = (discovered + fallback).distinct().take(8)
    cachedPipedInstances = merged
    pipedCacheTimeMs = now
    return merged
  }

  private fun queryPipedInstance(baseUrl: String, videoId: String): PlatformExtractPayload? {
    return runCatching {
      val req =
        Request.Builder()
          .url("$baseUrl/streams/$videoId")
          .header("User-Agent", userAgent)
          .header("Accept", "application/json")
          .get()
          .build()
      fastClient.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) return@runCatching null
        val root = JSONObject(resp.body?.string().orEmpty())
        val title = root.optString("title").ifBlank { "YouTube Video" }
        val uploader = root.optString("uploader").takeIf { it.isNotBlank() }
        val duration = root.optInt("duration", 0)
        val thumb = root.optString("thumbnailUrl").takeIf { it.startsWith("http") }

        val audioStreams = root.optJSONArray("audioStreams") ?: JSONArray()
        val pipedAudios = mutableListOf<Pair<Int, String>>()
        for (i in 0 until audioStreams.length()) {
          val a = audioStreams.optJSONObject(i) ?: continue
          val u = a.optString("url").takeIf { it.startsWith("http") } ?: continue
          val mime = a.optString("mimeType").lowercase()
          val br = a.optInt("bitrate", 0)
          if (mime.contains("mp4")) {
            pipedAudios.add(br to u)
          }
        }
        pipedAudios.sortByDescending { it.first }
        val bestM4aUrl = pipedAudios.firstOrNull()?.second
        val stdM4aUrl = pipedAudios.lastOrNull()?.takeIf { pipedAudios.size > 1 && it.second != bestM4aUrl }?.second

        val streams = mutableListOf<StreamOption>()
        val videoStreams = root.optJSONArray("videoStreams") ?: JSONArray()
        for (i in 0 until videoStreams.length()) {
          val v = videoStreams.optJSONObject(i) ?: continue
          val u = v.optString("url").takeIf { it.startsWith("http") } ?: continue
          val mime = v.optString("mimeType").substringBefore(';').lowercase()
          val codec = v.optString("codec").lowercase()
          if (!mime.contains("mp4") || codec.contains("av01")) continue
          val videoOnly = v.optBoolean("videoOnly", true)
          val height = v.optInt("height", 0)
          val q = v.optString("quality").ifBlank { "${height}p" }
          if (!videoOnly) {
            streams.add(
              StreamOption(
                id = "piped_prog_$i",
                label = "Video $q (MP4)",
                url = u,
                mediaType = MediaType.VIDEO,
                mimeType = "video/mp4",
                height = height,
              )
            )
          } else if (bestM4aUrl != null && height >= 360) {
            streams.add(
              StreamOption(
                id = "piped_mux_$i",
                label = "Video $q (MP4)",
                url = u,
                audioUrl = bestM4aUrl,
                mediaType = MediaType.VIDEO,
                mimeType = "video/mp4",
                height = height,
              )
            )
          }
        }

        if (bestM4aUrl != null) {
          val highKbps = (pipedAudios.first().first / 1000).takeIf { it > 0 }
          streams.add(
            StreamOption(
              id = "piped_audio_high",
              label = if (highKbps != null) "High Quality Audio ${highKbps}kbps (M4A)" else "High Quality Audio (M4A)",
              url = bestM4aUrl,
              mediaType = MediaType.AUDIO,
              mimeType = "audio/mp4",
            )
          )
        }
        if (stdM4aUrl != null) {
          val lowKbps = (pipedAudios.last().first / 1000).takeIf { it > 0 }
          streams.add(
            StreamOption(
              id = "piped_audio_std",
              label = if (lowKbps != null) "Standard Audio ${lowKbps}kbps (M4A)" else "Standard Audio (M4A)",
              url = stdM4aUrl,
              mediaType = MediaType.AUDIO,
              mimeType = "audio/mp4",
            )
          )
        }
        if (streams.isEmpty()) return@runCatching null
        val pipedDesc = root.optString("description").trim().takeIf { it.isNotBlank() }
          ?: uploader?.let { "By $it on YouTube" }
        PlatformExtractPayload(
          title = title,
          uploader = uploader,
          description = pipedDesc?.take(360),
          durationSeconds = duration,
          thumbnailUrl = thumb ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg",
          streams = streams.distinctBy { it.label }.sortedByDescending { it.height },
        )
      }
    }.getOrNull()
  }

  private fun queryInvidiousInstance(baseUrl: String, videoId: String): PlatformExtractPayload? {
    return runCatching {
      val req =
        Request.Builder()
          .url("$baseUrl/api/v1/videos/$videoId?local=true")
          .header("User-Agent", userAgent)
          .header("Accept", "application/json")
          .get()
          .build()
      fastClient.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) return@runCatching null
        val root = JSONObject(resp.body?.string().orEmpty())
        val title = root.optString("title").ifBlank { "YouTube Video" }
        val author = root.optString("author").takeIf { it.isNotBlank() }
        val duration = root.optInt("lengthSeconds", 0)
        val streams = mutableListOf<StreamOption>()

        fun toProxiedUrl(rawUrl: String, itag: String): String {
          val resolved =
            when {
              rawUrl.startsWith("http") -> rawUrl
              rawUrl.startsWith("/") -> "$baseUrl$rawUrl"
              else -> "$baseUrl/latest_version?id=$videoId&itag=$itag&local=true"
            }
          return if (resolved.contains("googlevideo.com", ignoreCase = true) && itag.isNotBlank()) {
            "$baseUrl/latest_version?id=$videoId&itag=$itag&local=true"
          } else if (resolved.startsWith(baseUrl) && !resolved.contains("local=true")) {
            val sep = if ('?' in resolved) '&' else '?'
            "${resolved}${sep}local=true"
          } else {
            resolved
          }
        }

        val formatStreams = root.optJSONArray("formatStreams") ?: JSONArray()
        for (i in 0 until formatStreams.length()) {
          val f = formatStreams.optJSONObject(i) ?: continue
          val rawU = f.optString("url")
          val itag = f.optString("itag")
          if (rawU.isBlank() && itag.isBlank()) continue
          val u = toProxiedUrl(rawU, itag)
          val q = f.optString("qualityLabel").ifBlank { "MP4" }
          val height = q.filter { it.isDigit() }.toIntOrNull() ?: 360
          streams.add(
            StreamOption(
              id = "inv_fmt_$i",
              label = "Video $q (MP4)",
              url = u,
              mediaType = MediaType.VIDEO,
              mimeType = "video/mp4",
              height = height,
            )
          )
        }

        val adaptive = root.optJSONArray("adaptiveFormats") ?: JSONArray()
        var bestAudioUrl: String? = null
        var bestAudioBitrate = -1
        for (i in 0 until adaptive.length()) {
          val f = adaptive.optJSONObject(i) ?: continue
          val type = f.optString("type").lowercase()
          if (type.startsWith("audio/mp4")) {
            val rawU = f.optString("url")
            val itag = f.optString("itag")
            if (rawU.isBlank() && itag.isBlank()) continue
            val br = f.optString("bitrate").toIntOrNull() ?: f.optInt("bitrate", 0)
            if (br > bestAudioBitrate) {
              bestAudioBitrate = br
              bestAudioUrl = toProxiedUrl(rawU, itag)
            }
          }
        }

        if (bestAudioUrl != null) {
          for (i in 0 until adaptive.length()) {
            val f = adaptive.optJSONObject(i) ?: continue
            val type = f.optString("type").lowercase()
            if (type.startsWith("video/mp4") && type.contains("avc1")) {
              val rawU = f.optString("url")
              val itag = f.optString("itag")
              if (rawU.isBlank() && itag.isBlank()) continue
              val q = f.optString("qualityLabel").ifBlank { "SD" }
              val height = q.filter { it.isDigit() }.toIntOrNull() ?: 0
              if (height >= 360) {
                streams.add(
                  StreamOption(
                    id = "inv_mux_$i",
                    label = "Video $q (MP4)",
                    url = toProxiedUrl(rawU, itag),
                    audioUrl = bestAudioUrl,
                    mediaType = MediaType.VIDEO,
                    mimeType = "video/mp4",
                    height = height,
                  )
                )
              }
            }
          }
          streams.add(
            StreamOption(
              id = "inv_audio",
              label = "Audio Track (M4A)",
              url = bestAudioUrl,
              mediaType = MediaType.AUDIO,
              mimeType = "audio/mp4",
            )
          )
        }

        if (streams.isEmpty()) return@runCatching null
        val invDesc = root.optString("description").trim().takeIf { it.isNotBlank() }
          ?: author?.let { "By $it on YouTube" }
        PlatformExtractPayload(
          title = title,
          uploader = author,
          description = invDesc?.take(360),
          durationSeconds = duration,
          thumbnailUrl = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg",
          streams = streams.distinctBy { it.label }.sortedByDescending { it.height },
        )
      }
    }.getOrNull()
  }

  private fun queryYouTubeWatchHtml(videoId: String): PlatformExtractPayload? {
    return runCatching {
      val req =
        Request.Builder()
          .url("https://www.youtube.com/watch?v=$videoId&bpctr=9999999999&has_verified=1")
          .header("User-Agent", userAgent)
          .header("Accept-Language", "en-US,en;q=0.9")
          .get()
          .build()
      val html =
        fastClient.newCall(req).execute().use { resp ->
          if (!resp.isSuccessful) return@runCatching null
          resp.body?.string().orEmpty()
        }
      val jsonText = extractBalancedJsonAfter(html, "ytInitialPlayerResponse") ?: return@runCatching null
      val root = JSONObject(jsonText)
      val status = root.optJSONObject("playabilityStatus")?.optString("status")
      if (status != "OK") return@runCatching null
      parseYouTubePlayerJson(root, clientUserAgent = userAgent)
    }.getOrNull()
  }

  private fun extractBalancedJsonAfter(text: String, marker: String): String? {
    val idx = text.indexOf(marker)
    if (idx < 0) return null
    val braceStart = text.indexOf('{', idx)
    if (braceStart < 0) return null
    var depth = 0
    var inString = false
    var escaped = false
    for (i in braceStart until text.length) {
      val c = text[i]
      if (escaped) {
        escaped = false
        continue
      }
      if (c == '\\' && inString) {
        escaped = true
        continue
      }
      if (c == '"') {
        inString = !inString
        continue
      }
      if (!inString) {
        if (c == '{') depth++
        else if (c == '}') {
          depth--
          if (depth == 0) return text.substring(braceStart, i + 1)
        }
      }
    }
    return null
  }

  private fun queryOceanSaverFallback(videoId: String, preferAudio: Boolean): PlatformExtractPayload? {
    return runCatching {
      val watchUrl = "https://www.youtube.com/watch?v=$videoId"
      val encoded = URLEncoder.encode(watchUrl, "UTF-8")
      val (oembedTitle, oembedAuthor, oembedThumb) = fetchYouTubeOEmbed(watchUrl)
      val formatsToTry = if (preferAudio) listOf("mp3") else listOf("720", "360", "mp4")

      for (fmt in formatsToTry) {
        val initReq =
          Request.Builder()
            .url("https://p.oceansaver.in/ajax/download.php?copyright=0&format=$fmt&url=$encoded")
            .header("User-Agent", userAgent)
            .header("Accept", "application/json")
            .get()
            .build()
        val initJson =
          fastClient.newCall(initReq).execute().use { resp ->
            if (!resp.isSuccessful) null else runCatching { JSONObject(resp.body?.string().orEmpty()) }.getOrNull()
          } ?: continue

        if (!initJson.optBoolean("success", false)) continue
        val taskId = initJson.optString("id")
        val progressUrl =
          initJson.optString("progress_url").takeIf { it.startsWith("http") }
            ?: if (taskId.isNotBlank()) "https://p.oceansaver.in/ajax/progress.php?id=$taskId" else null
            ?: continue
        val infoObj = initJson.optJSONObject("info")
        val title =
          infoObj?.optString("title")?.takeIf { it.isNotBlank() }
            ?: oembedTitle
            ?: "YouTube Video"
        val thumb =
          infoObj?.optString("image")?.takeIf { it.startsWith("http") }
            ?: oembedThumb

        for (poll in 0 until 15) {
          val pReq =
            Request.Builder()
              .url(progressUrl)
              .header("User-Agent", userAgent)
              .header("Accept", "application/json")
              .get()
              .build()
          val pJson =
            fastClient.newCall(pReq).execute().use { resp ->
              if (!resp.isSuccessful) null else runCatching { JSONObject(resp.body?.string().orEmpty()) }.getOrNull()
            }
          if (pJson != null) {
            val dlUrl = pJson.optString("download_url").takeIf { it.startsWith("http") }
            if (dlUrl != null && probeStreamReachable(dlUrl, userAgent, null)) {
              val isAudio = fmt == "mp3"
              return@runCatching PlatformExtractPayload(
                title = title,
                uploader = oembedAuthor,
                thumbnailUrl = thumb,
                streams =
                  listOf(
                    StreamOption(
                      id = "os_$fmt",
                      label = if (isAudio) "Audio Track (MP3)" else "Video ${fmt}p (MP4)",
                      url = dlUrl,
                      mediaType = if (isAudio) MediaType.AUDIO else MediaType.VIDEO,
                      mimeType = if (isAudio) "audio/mpeg" else "video/mp4",
                      height = if (isAudio) 0 else (fmt.toIntOrNull() ?: 720),
                      userAgent = userAgent,
                    )
                  ),
              )
            }
            val successFlag = pJson.optInt("success", 1)
            val progressVal = pJson.optInt("progress", 0)
            if (successFlag == 0 || (progressVal >= 1000 && dlUrl == null)) break
          }
          Thread.sleep(1500L)
        }
      }
      null
    }.getOrNull()
  }

  internal fun fetchYouTubePreviewFast(url: String): PlatformExtractPayload? {
    val videoId = extractYouTubeId(url) ?: return null
    val canonicalWatchUrl = "https://www.youtube.com/watch?v=$videoId"
    val (oTitle, oAuthor, oThumb) = fetchYouTubeOEmbed(canonicalWatchUrl)
    val ytImgFallback = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"

    // Try fast InnerTube player metadata or watch HTML to also get rich description & playable video stream
    val playerPayload =
      runCatching {
        val vrClient =
          InnerTubeClientSpec(
            clientName = "ANDROID_VR",
            clientId = "28",
            clientVersion = "1.65.10",
            userAgent = "com.google.android.apps.youtube.vr.oculus/1.65.10 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip",
            extraFields = mapOf("deviceMake" to "Oculus", "deviceModel" to "Quest 3", "androidSdkVersion" to 32, "osName" to "Android", "osVersion" to "12L"),
          )
        queryInnerTube(videoId, vrClient) ?: queryYouTubeWatchHtml(videoId)
      }.getOrNull()

    val htmlMeta =
      if (playerPayload == null || playerPayload.description.isNullOrBlank()) {
        extractOpenGraphOrHtml(canonicalWatchUrl, "YouTube", allowMetadataOnly = true)
      } else null

    val title =
      oTitle
        ?: playerPayload?.title
        ?: htmlMeta?.title
        ?: "YouTube Video ($videoId)"
    val author = oAuthor ?: playerPayload?.uploader
    val description =
      playerPayload?.description?.takeIf { it.isNotBlank() }
        ?: htmlMeta?.description?.takeIf { it.isNotBlank() }
        ?: listOfNotNull(author?.let { "YouTube video by $it" }, playerPayload?.durationSeconds?.takeIf { it > 0 }?.let { "${it}s" })
          .joinToString(" • ")
          .ifBlank { "YouTube video" }
    val thumb =
      oThumb
        ?: playerPayload?.thumbnailUrl
        ?: htmlMeta?.thumbnailUrl
        ?: ytImgFallback

    return PlatformExtractPayload(
      title = title,
      uploader = author,
      description = description.take(360),
      durationSeconds = playerPayload?.durationSeconds ?: 0,
      thumbnailUrl = thumb,
      streams = playerPayload?.streams.orEmpty(),
    )
  }

  private fun fetchYouTubeOEmbed(watchUrl: String): Triple<String?, String?, String?> {
    return runCatching {
      val enc = URLEncoder.encode(watchUrl, "UTF-8")
      val req =
        Request.Builder()
          .url("https://www.youtube.com/oembed?url=$enc&format=json")
          .header("User-Agent", userAgent)
          .get()
          .build()
      fastClient.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) return@runCatching Triple(null, null, null)
        val j = JSONObject(resp.body?.string().orEmpty())
        Triple(
          j.optString("title").takeIf { it.isNotBlank() },
          j.optString("author_name").takeIf { it.isNotBlank() },
          j.optString("thumbnail_url").takeIf { it.startsWith("http") },
        )
      }
    }.getOrDefault(Triple(null, null, null))
  }

  private fun probeStreamReachable(
    url: String,
    streamUserAgent: String?,
    referer: String?,
  ): Boolean =
    runCatching {
      val builder =
        Request.Builder()
          .url(url)
          .header("User-Agent", streamUserAgent?.takeIf { it.isNotBlank() } ?: userAgent)
          .header("Range", "bytes=0-1023")
          .get()
      if (!referer.isNullOrBlank()) {
        builder.header("Referer", referer)
      }
      fastClient.newCall(builder.build()).execute().use { resp ->
        resp.code in 200..299 || resp.code == 416
      }
    }.getOrDefault(false)

  fun extractXTwitter(url: String): PlatformExtractPayload? {
    val statusId = Regex("""/status/(\d+)""").find(url)?.groupValues?.get(1) ?: return null
    val pathSegs = runCatching { URI(url).path?.trim('/')?.split('/').orEmpty() }.getOrDefault(emptyList())
    val user = pathSegs.firstOrNull()?.takeIf { it.isNotBlank() && it != "status" } ?: "i"

    // Primary: FxTwitter JSON API
    runCatching {
      val req =
        Request.Builder()
          .url("https://api.fxtwitter.com/$user/status/$statusId")
          .header("User-Agent", userAgent)
          .header("Accept", "application/json")
          .get()
          .build()
      client.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) return@runCatching null
        val root = JSONObject(resp.body?.string().orEmpty())
        val tweet = root.optJSONObject("tweet") ?: return@runCatching null
        val fullText = tweet.optString("text").trim()
        val text = fullText.ifBlank { "X Post $statusId" }.take(80)
        val author = tweet.optJSONObject("author")?.optString("name")?.takeIf { it.isNotBlank() }
        val screenName = tweet.optJSONObject("author")?.optString("screen_name")?.takeIf { it.isNotBlank() }
        val media = tweet.optJSONObject("media") ?: return@runCatching null
        val streams = mutableListOf<StreamOption>()
        var thumb: String? = null

        val videos = media.optJSONArray("videos") ?: JSONArray()
        for (i in 0 until videos.length()) {
          val v = videos.optJSONObject(i) ?: continue
          if (thumb == null) {
            thumb = v.optString("thumbnail_url").takeIf { it.startsWith("http") }
          }
          val variants = v.optJSONArray("variants")
          var bestUrl = v.optString("url").takeIf { it.startsWith("http") }
          var bestBitrate = -1L
          if (variants != null) {
            for (j in 0 until variants.length()) {
              val varObj = variants.optJSONObject(j) ?: continue
              if (varObj.optString("content_type").contains("mp4")) {
                val br = varObj.optLong("bitrate", 0L)
                val vu = varObj.optString("url").takeIf { it.startsWith("http") }
                if (vu != null && br >= bestBitrate) {
                  bestBitrate = br
                  bestUrl = vu
                }
              }
            }
          }
          if (bestUrl != null) {
            streams.add(
              StreamOption(
                id = "x_vid_$i",
                label = "Video ${if (i == 0) "(Best MP4)" else "#${i + 1}"}",
                url = bestUrl,
                mediaType = MediaType.VIDEO,
                mimeType = "video/mp4",
                height = v.optInt("height", 720),
              )
            )
          }
        }

        val photos = media.optJSONArray("photos") ?: JSONArray()
        for (i in 0 until photos.length()) {
          val p = photos.optJSONObject(i) ?: continue
          val pu = p.optString("url").takeIf { it.startsWith("http") } ?: continue
          if (thumb == null) thumb = pu
          streams.add(
            StreamOption(
              id = "x_img_$i",
              label = "Photo ${i + 1}",
              url = pu,
              mediaType = MediaType.IMAGE,
              mimeType = "image/jpeg",
            )
          )
        }

        if (streams.isNotEmpty() || fullText.isNotBlank()) {
          val titleLabel =
            when {
              author != null && screenName != null -> "$author (@$screenName) on X"
              author != null -> "$author on X"
              else -> text
            }
          return PlatformExtractPayload(
            title = titleLabel,
            uploader = author,
            description = fullText.ifBlank { "Saved X post" }.take(360),
            thumbnailUrl = thumb,
            streams = streams,
          )
        }
      }
    }

    // Secondary: VxTwitter JSON API
    return runCatching {
      val req =
        Request.Builder()
          .url("https://api.vxtwitter.com/$user/status/$statusId")
          .header("User-Agent", userAgent)
          .get()
          .build()
      client.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) return@runCatching null
        val root = JSONObject(resp.body?.string().orEmpty())
        val fullText = root.optString("text").trim()
        val text = fullText.ifBlank { "X Post $statusId" }.take(80)
        val author = root.optString("user_name").takeIf { it.isNotBlank() }
        val ext = root.optJSONArray("media_extended") ?: JSONArray()
        val streams = mutableListOf<StreamOption>()
        var thumb: String? = null
        for (i in 0 until ext.length()) {
          val item = ext.optJSONObject(i) ?: continue
          val mu = item.optString("url").takeIf { it.startsWith("http") } ?: continue
          if (thumb == null) {
            thumb = item.optString("thumbnail_url").takeIf { it.startsWith("http") }
              ?: if (item.optString("type").lowercase() == "image") mu else null
          }
          val t = item.optString("type").lowercase()
          val isVid = t == "video" || t == "gif"
          streams.add(
            StreamOption(
              id = "vx_$i",
              label = if (isVid) "Video ${i + 1} (MP4)" else "Photo ${i + 1}",
              url = mu,
              mediaType = if (isVid) MediaType.VIDEO else MediaType.IMAGE,
              mimeType = if (isVid) "video/mp4" else "image/jpeg",
              height = if (isVid) 720 else 0,
            )
          )
        }
        if (streams.isNotEmpty() || fullText.isNotBlank()) {
          PlatformExtractPayload(
            title = author?.let { "$it on X" } ?: text,
            uploader = author,
            description = fullText.ifBlank { "Saved X post" }.take(360),
            thumbnailUrl = thumb,
            streams = streams,
          )
        } else null
      }
    }.getOrNull()
  }

  fun extractReddit(url: String): PlatformExtractPayload? {
    return runCatching {
      val clean = url.substringBefore('?').trimEnd('/')
      val jsonUrl = if (clean.endsWith(".json")) clean else "$clean.json"
      val req =
        Request.Builder()
          .url(jsonUrl)
          .header("User-Agent", "MonoSaveAndroid/1.0")
          .header("Accept", "application/json")
          .get()
          .build()
      client.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) return@runCatching null
        val rootArr = JSONArray(resp.body?.string().orEmpty())
        val post =
          rootArr.optJSONObject(0)
            ?.optJSONObject("data")
            ?.optJSONArray("children")
            ?.optJSONObject(0)
            ?.optJSONObject("data")
            ?: return@runCatching null

        val title = post.optString("title").ifBlank { "Reddit Post" }
        val author = post.optString("author").takeIf { it.isNotBlank() }
        val sub = post.optString("subreddit_name_prefixed").ifBlank { "Reddit" }
        val selftext = post.optString("selftext").trim()
        val previewImg =
          post.optJSONObject("preview")
            ?.optJSONArray("images")
            ?.optJSONObject(0)
            ?.optJSONObject("source")
            ?.optString("url")
            ?.replace("&amp;", "&")
            ?.takeIf { it.startsWith("http") }
        val thumb =
          previewImg
            ?: post.optString("thumbnail").takeIf { it.startsWith("http") }
        val streams = mutableListOf<StreamOption>()

        val redditVid =
          post.optJSONObject("secure_media")?.optJSONObject("reddit_video")
            ?: post.optJSONObject("media")?.optJSONObject("reddit_video")
        if (redditVid != null) {
          val fallback = redditVid.optString("fallback_url").substringBefore('?')
          if (fallback.startsWith("http")) {
            val baseFolder = fallback.substringBeforeLast('/')
            val audioCandidate =
              listOf("CMAF_AUDIO_128.mp4", "DASH_AUDIO_128.mp4", "DASH_audio.mp4")
                .map { "$baseFolder/$it" }
                .firstOrNull { urlExists(it) }
            streams.add(
              StreamOption(
                id = "rd_vid",
                label = "Reddit Video (MP4)",
                url = fallback,
                audioUrl = audioCandidate,
                mediaType = MediaType.VIDEO,
                mimeType = "video/mp4",
                height = redditVid.optInt("height", 720),
              )
            )
          }
        }

        val mediaMeta = post.optJSONObject("media_metadata")
        if (mediaMeta != null) {
          val keys = mediaMeta.keys()
          var idx = 0
          while (keys.hasNext()) {
            val k = keys.next()
            val entry = mediaMeta.optJSONObject(k)
            val sUrl = entry?.optJSONObject("s")?.optString("u")?.replace("&amp;", "&")
            if (!sUrl.isNullOrBlank() && sUrl.startsWith("http")) {
              idx++
              streams.add(
                StreamOption(
                  id = "rd_gal_$idx",
                  label = "Gallery Image $idx",
                  url = sUrl,
                  mediaType = MediaType.IMAGE,
                  mimeType = "image/jpeg",
                )
              )
            }
          }
        }

        val directDest = post.optString("url_overridden_by_dest").ifBlank { post.optString("url") }
        if (streams.isEmpty() && directDest.startsWith("http")) {
          val lower = directDest.lowercase().substringBefore('?')
          if (lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".png") || lower.endsWith(".gif") || lower.endsWith(".webp")) {
            streams.add(
              StreamOption(
                id = "rd_img",
                label = "Image",
                url = directDest,
                mediaType = MediaType.IMAGE,
                mimeType = "image/jpeg",
              )
            )
          } else if (lower.endsWith(".mp4")) {
            streams.add(
              StreamOption(
                id = "rd_mp4",
                label = "Video (MP4)",
                url = directDest,
                mediaType = MediaType.VIDEO,
                mimeType = "video/mp4",
                height = 720,
              )
            )
          }
        }

        val resolvedThumb =
          thumb
            ?: streams.firstOrNull { it.mediaType == MediaType.IMAGE }?.url
        val desc =
          selftext.ifBlank {
            listOfNotNull("Posted in $sub", author?.let { "by u/$it" }).joinToString(" ")
          }.take(360)

        PlatformExtractPayload(
          title = title,
          uploader = author,
          description = desc,
          durationSeconds = redditVid?.optInt("duration", 0) ?: 0,
          thumbnailUrl = resolvedThumb,
          streams = streams,
        )
      }
    }.getOrNull() ?: run {
      val vReddId = Regex("""v\.redd\.it/([A-Za-z0-9]+)""").find(url)?.groupValues?.get(1)
      if (vReddId != null) {
        val base = "https://v.redd.it/$vReddId"
        val videoUrl =
          listOf("DASH_720.mp4", "DASH_480.mp4", "DASH_360.mp4")
            .map { "$base/$it" }
            .firstOrNull { urlExists(it) }
        if (videoUrl != null) {
          val audioUrl =
            listOf("CMAF_AUDIO_128.mp4", "DASH_AUDIO_128.mp4", "DASH_audio.mp4")
              .map { "$base/$it" }
              .firstOrNull { urlExists(it) }
          return PlatformExtractPayload(
            title = "Reddit Video $vReddId",
            description = "Reddit video clip ($vReddId)",
            streams =
              listOf(
                StreamOption(
                  id = "rd_direct",
                  label = "Reddit Video (MP4)",
                  url = videoUrl,
                  audioUrl = audioUrl,
                  mediaType = MediaType.VIDEO,
                  mimeType = "video/mp4",
                  height = 720,
                )
              ),
          )
        }
      }
      null
    }
  }

  fun extractVimeo(url: String): PlatformExtractPayload? {
    val clipId = Regex("""vimeo\.com/(?:.*/)?(\d+)""").find(url)?.groupValues?.get(1)
    if (clipId != null) {
      val configPayload =
        runCatching {
          val req =
            Request.Builder()
              .url("https://player.vimeo.com/video/$clipId/config")
              .header("User-Agent", userAgent)
              .header("Referer", "https://vimeo.com/")
              .get()
              .build()
          client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching null
            val root = JSONObject(resp.body?.string().orEmpty())
            val video = root.optJSONObject("video")
            val title = video?.optString("title")?.ifBlank { "Vimeo $clipId" } ?: "Vimeo $clipId"
            val owner = video?.optJSONObject("owner")?.optString("name")?.takeIf { it.isNotBlank() }
            val duration = video?.optInt("duration", 0) ?: 0
            val thumb = video?.optJSONObject("thumbs")?.optString("base")?.takeIf { it.startsWith("http") }

            val progressive =
              root.optJSONObject("request")?.optJSONObject("files")?.optJSONArray("progressive")
            val streams = mutableListOf<StreamOption>()
            if (progressive != null) {
              for (i in 0 until progressive.length()) {
                val p = progressive.optJSONObject(i) ?: continue
                val u = p.optString("url").takeIf { it.startsWith("http") } ?: continue
                val h = p.optInt("height", 360)
                val q = p.optString("quality").ifBlank { "${h}p" }
                streams.add(
                  StreamOption(
                    id = "vimeo_$i",
                    label = "Vimeo $q (MP4)",
                    url = u,
                    mediaType = MediaType.VIDEO,
                    mimeType = "video/mp4",
                    height = h,
                  )
                )
              }
            }
            PlatformExtractPayload(
              title = title,
              uploader = owner,
              description = listOfNotNull(owner?.let { "Vimeo video by $it" }, duration.takeIf { it > 0 }?.let { "${it}s" }).joinToString(" • ").ifBlank { "Vimeo video" },
              durationSeconds = duration,
              thumbnailUrl = thumb,
              streams = streams.sortedByDescending { it.height },
            )
          }
        }.getOrNull()
      if (configPayload != null && configPayload.streams.isNotEmpty()) return configPayload
    }

    // Fallback: Vimeo oEmbed (rich title, description, author, thumbnail)
    return runCatching {
      val enc = URLEncoder.encode(url, "UTF-8")
      val req = Request.Builder().url("https://vimeo.com/api/oembed.json?url=$enc").header("User-Agent", userAgent).get().build()
      fastClient.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) return@runCatching null
        val j = JSONObject(resp.body?.string().orEmpty())
        val title = j.optString("title").takeIf { it.isNotBlank() } ?: return@runCatching null
        val author = j.optString("author_name").takeIf { it.isNotBlank() }
        val desc = j.optString("description").trim().takeIf { it.isNotBlank() }
          ?: author?.let { "Vimeo video by $it" }
          ?: "Vimeo video"
        val thumb = j.optString("thumbnail_url").takeIf { it.startsWith("http") }
        PlatformExtractPayload(
          title = title,
          uploader = author,
          description = desc.take(360),
          durationSeconds = j.optInt("duration", 0),
          thumbnailUrl = thumb,
        )
      }
    }.getOrNull() ?: extractOpenGraphOrHtml(url, "Vimeo", allowMetadataOnly = true)
  }

  fun extractBilibili(url: String): PlatformExtractPayload? {
    val bvid = Regex("""(BV[0-9A-Za-z]+)""").find(url)?.groupValues?.get(1) ?: return null
    return runCatching {
      val viewReq =
        Request.Builder()
          .url("https://api.bilibili.com/x/web-interface/view?bvid=$bvid")
          .header("User-Agent", userAgent)
          .header("Referer", "https://www.bilibili.com/")
          .get()
          .build()
      val viewData =
        client.newCall(viewReq).execute().use { resp ->
          if (!resp.isSuccessful) return@runCatching null
          JSONObject(resp.body?.string().orEmpty()).optJSONObject("data")
        } ?: return@runCatching null

      val title = viewData.optString("title").ifBlank { bvid }
      val owner = viewData.optJSONObject("owner")?.optString("name").orEmpty()
      val desc = viewData.optString("desc").trim().takeIf { it.isNotBlank() && it != "-" }
        ?: owner.takeIf { it.isNotBlank() }?.let { "Bilibili video by $it" }
      val cid = viewData.optLong("cid", 0L)
      val duration = viewData.optInt("duration", 0)
      val pic = viewData.optString("pic").replaceFirst("http://", "https://").takeIf { it.startsWith("http") }

      val streams = mutableListOf<StreamOption>()
      if (cid != 0L) {
        val playReq =
          Request.Builder()
            .url("https://api.bilibili.com/x/player/playurl?bvid=$bvid&cid=$cid&qn=80&fnval=1&platform=html5&high_quality=1")
            .header("User-Agent", userAgent)
            .header("Referer", "https://www.bilibili.com/")
            .get()
            .build()
        runCatching {
          client.newCall(playReq).execute().use { resp ->
            if (resp.isSuccessful) {
              val durl =
                JSONObject(resp.body?.string().orEmpty())
                  .optJSONObject("data")
                  ?.optJSONArray("durl")
              val streamUrl = durl?.optJSONObject(0)?.optString("url")?.takeIf { it.startsWith("http") }
              if (streamUrl != null) {
                streams.add(
                  StreamOption(
                    id = "bili_mp4",
                    label = "Bilibili Video (MP4)",
                    url = streamUrl,
                    mediaType = MediaType.VIDEO,
                    mimeType = "video/mp4",
                    height = 720,
                    referer = "https://www.bilibili.com/",
                  )
                )
              }
            }
          }
        }
      }

      PlatformExtractPayload(
        title = title,
        uploader = owner.takeIf { it.isNotBlank() },
        description = desc?.take(360),
        durationSeconds = duration,
        thumbnailUrl = pic,
        streams = streams,
      )
    }.getOrNull()
  }

  fun extractSoundCloud(url: String): PlatformExtractPayload? {
    val desktopUrl = url.replace("://m.soundcloud.com/", "://soundcloud.com/")
    return runCatching {
      val pageReq = Request.Builder().url(desktopUrl).header("User-Agent", userAgent).get().build()
      val html =
        client.newCall(pageReq).execute().use { resp ->
          if (!resp.isSuccessful) return@runCatching null
          resp.body?.string().orEmpty()
        }
      val hydrationMatch =
        Regex("""window\.__sc_hydration\s*=\s*(\[.*?]);</script>""", RegexOption.DOT_MATCHES_ALL)
          .find(html)
          ?.groupValues
          ?.get(1)
      if (hydrationMatch != null) {
        val arr = JSONArray(hydrationMatch)
        for (i in 0 until arr.length()) {
          val obj = arr.optJSONObject(i) ?: continue
          if (obj.optString("hydratable") == "sound") {
            val data = obj.optJSONObject("data") ?: continue
            val title = data.optString("title").ifBlank { "SoundCloud Track" }
            val artist = data.optJSONObject("user")?.optString("username")?.takeIf { it.isNotBlank() }
            val desc = data.optString("description").trim().takeIf { it.isNotBlank() }
              ?: artist?.let { "SoundCloud track by $it" }
            val duration = (data.optLong("duration", 0L) / 1000L).toInt()
            val art = data.optString("artwork_url").takeIf { it.startsWith("http") }
            val transcodings = data.optJSONObject("media")?.optJSONArray("transcodings") ?: JSONArray()
            var progUrl: String? = null
            for (j in 0 until transcodings.length()) {
              val t = transcodings.optJSONObject(j) ?: continue
              if (t.optJSONObject("format")?.optString("protocol") == "progressive") {
                progUrl = t.optString("url").takeIf { it.startsWith("http") }
                break
              }
            }
            if (progUrl != null) {
              val clientId = findSoundCloudClientId(html)
              if (clientId != null) {
                val sep = if ('?' in progUrl) '&' else '?'
                val resolveReq =
                  Request.Builder()
                    .url("$progUrl${sep}client_id=$clientId")
                    .header("User-Agent", userAgent)
                    .get()
                    .build()
                val directMp3 =
                  client.newCall(resolveReq).execute().use { r ->
                    if (r.isSuccessful) JSONObject(r.body?.string().orEmpty()).optString("url") else null
                  }
                if (!directMp3.isNullOrBlank() && directMp3.startsWith("http")) {
                  return@runCatching PlatformExtractPayload(
                    title = title,
                    uploader = artist,
                    description = desc?.take(360),
                    durationSeconds = duration,
                    thumbnailUrl = art,
                    streams =
                      listOf(
                        StreamOption(
                          id = "sc_mp3",
                          label = "Track Audio (MP3)",
                          url = directMp3,
                          mediaType = MediaType.AUDIO,
                          mimeType = "audio/mpeg",
                        )
                      ),
                  )
                }
              }
            }
          }
        }
      }
      // Fallback: oEmbed artwork
      val encoded = URLEncoder.encode(url, "UTF-8")
      val oReq = Request.Builder().url("https://soundcloud.com/oembed?format=json&url=$encoded").get().build()
      client.newCall(oReq).execute().use { resp ->
        if (!resp.isSuccessful) return@runCatching null
        val j = JSONObject(resp.body?.string().orEmpty())
        val thumb = j.optString("thumbnail_url").takeIf { it.startsWith("http") }
        val title = j.optString("title").ifBlank { "SoundCloud" }
        val author = j.optString("author_name").takeIf { it.isNotBlank() }
        val desc = j.optString("description").trim().takeIf { it.isNotBlank() }
          ?: author?.let { "SoundCloud audio by $it" }
        PlatformExtractPayload(
          title = title,
          uploader = author,
          description = desc?.take(360),
          thumbnailUrl = thumb,
          streams =
            if (thumb != null) {
              listOf(
                StreamOption(
                  id = "sc_cover",
                  label = "Track Cover Art",
                  url = thumb,
                  mediaType = MediaType.IMAGE,
                  mimeType = "image/jpeg",
                )
              )
            } else emptyList(),
        )
      }
    }.getOrNull()
  }

  private fun findSoundCloudClientId(html: String): String? {
    val scriptUrls =
      Regex("""https://a-v2\.sndcdn\.com/assets/[^"']+\.js""")
        .findAll(html)
        .map { it.value }
        .toList()
        .takeLast(3)
    for (sUrl in scriptUrls.reversed()) {
      val js =
        runCatching {
          client.newCall(Request.Builder().url(sUrl).header("User-Agent", userAgent).get().build()).execute().use {
            if (it.isSuccessful) it.body?.string().orEmpty() else ""
          }
        }.getOrDefault("")
      val match = Regex("""client_id\s*:\s*"([a-zA-Z0-9]{20,40})"""").find(js)
      if (match != null) return match.groupValues[1]
    }
    return null
  }

  fun extractSpotify(url: String): PlatformExtractPayload? {
    return runCatching {
      val trackId = Regex("""/(track|episode)/([a-zA-Z0-9]+)""").find(url)
      val embedUrl =
        if (trackId != null) {
          "https://open.spotify.com/embed/${trackId.groupValues[1]}/${trackId.groupValues[2]}"
        } else null

      val streams = mutableListOf<StreamOption>()
      var title = "Spotify Track"
      var thumb: String? = null

      if (embedUrl != null) {
        val html =
          client.newCall(Request.Builder().url(embedUrl).header("User-Agent", userAgent).get().build()).execute().use {
            if (it.isSuccessful) it.body?.string().orEmpty() else ""
          }
        val preview =
          Regex(""""audioPreview"\s*:\s*\{\s*"url"\s*:\s*"(https:[^"]+)"""")
            .find(html)
            ?.groupValues
            ?.get(1)
            ?.replace("\\u0026", "&")
            ?: Regex("""https://p\.scdn\.co/mp3-preview/[a-zA-Z0-9_-]+""")
              .find(html)
              ?.value
        if (!preview.isNullOrBlank()) {
          streams.add(
            StreamOption(
              id = "sp_preview",
              label = "Audio Preview (MP3)",
              url = preview,
              mediaType = MediaType.AUDIO,
              mimeType = "audio/mpeg",
            )
          )
        }
      }

      val encoded = URLEncoder.encode(url, "UTF-8")
      val oReq = Request.Builder().url("https://open.spotify.com/oembed?url=$encoded").get().build()
      var oAuthor: String? = null
      client.newCall(oReq).execute().use { resp ->
        if (resp.isSuccessful) {
          val j = JSONObject(resp.body?.string().orEmpty())
          title = j.optString("title").ifBlank { title }
          oAuthor = j.optString("author_name").takeIf { it.isNotBlank() }
          thumb = j.optString("thumbnail_url").takeIf { it.startsWith("http") }
          if (thumb != null) {
            streams.add(
              StreamOption(
                id = "sp_cover",
                label = "Album / Cover Art",
                url = thumb!!,
                mediaType = MediaType.IMAGE,
                mimeType = "image/jpeg",
              )
            )
          }
        }
      }

      if (streams.isEmpty() && title == "Spotify Track") return@runCatching null
      PlatformExtractPayload(
        title = title,
        uploader = oAuthor,
        description = oAuthor?.let { "Spotify audio by $it" } ?: "Spotify track / episode",
        thumbnailUrl = thumb,
        streams = streams,
      )
    }.getOrNull()
  }

  fun extractInstagram(url: String): PlatformExtractPayload? {
    val clean = url.substringBefore('?').trimEnd('/')
    val shortcode = Regex("""/(?:p|reel|reels|tv)/([A-Za-z0-9_-]+)""").find(clean)?.groupValues?.get(1)
    val candidates =
      buildList {
        add("$clean/embed/captioned/")
        add("$clean/embed/")
        if (shortcode != null) {
          add("https://www.instagram.com/p/$shortcode/embed/captioned/")
        }
        add(url)
      }.distinct()

    for (target in candidates) {
      val payload = extractOpenGraphOrHtml(target, "Instagram", allowMetadataOnly = true)
      if (payload != null && payload.streams.any { it.mediaType == MediaType.VIDEO }) {
        return payload
      }
    }

    // Fallback via embed OpenGraph mirror for public reels/posts
    if (shortcode != null) {
      for (mirror in listOf("https://d.ddinstagram.com/p/$shortcode", "https://ddinstagram.com/p/$shortcode")) {
        val payload = extractOpenGraphOrHtml(mirror, "Instagram", allowMetadataOnly = true)
        if (payload != null && (payload.streams.isNotEmpty() || !payload.thumbnailUrl.isNullOrBlank() || !payload.description.isNullOrBlank())) {
          return payload
        }
      }
    }
    return extractOpenGraphOrHtml("$clean/embed/captioned/", "Instagram", allowMetadataOnly = true)
      ?: extractOpenGraphOrHtml(clean, "Instagram", allowMetadataOnly = true)
  }

  fun extractFacebook(url: String): PlatformExtractPayload? {
    val desktopUa =
      "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
    return runCatching {
      val targets =
        listOf(
          url,
          "https://www.facebook.com/plugins/video.php?href=${URLEncoder.encode(url, "UTF-8")}",
        )
      for (target in targets) {
        val req =
          Request.Builder()
            .url(target)
            .header("User-Agent", desktopUa)
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            .header("Accept-Language", "en-US,en;q=0.9")
            .header("Sec-Fetch-Mode", "navigate")
            .get()
            .build()
        val html =
          fastClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) "" else resp.body?.string().orEmpty()
          }
        if (html.isBlank()) continue
        val streams = mutableListOf<StreamOption>()
        val seen = mutableSetOf<String>()
        fun addVid(raw: String, label: String, h: Int) {
          val cleaned = raw.replace("\\u0026", "&").replace("\\/", "/").replace("&amp;", "&").trim()
          if (cleaned.startsWith("http") && seen.add(cleaned)) {
            streams.add(StreamOption("fb_${streams.size}", label, cleaned, mediaType = MediaType.VIDEO, mimeType = "video/mp4", height = h))
          }
        }
        val hdKeys = listOf("browser_native_hd_url", "playable_url_quality_hd", "hd_src_no_ratelimit", "hd_src")
        val sdKeys = listOf("browser_native_sd_url", "playable_url", "sd_src_no_ratelimit", "sd_src")
        hdKeys.forEach { k ->
          Regex(""""$k"\s*:\s*"(https?:[^"]+)"""").find(html)?.groupValues?.get(1)?.let { addVid(it, "HD Video (MP4)", 1080) }
        }
        sdKeys.forEach { k ->
          Regex(""""$k"\s*:\s*"(https?:[^"]+)"""").find(html)?.groupValues?.get(1)?.let { addVid(it, "Standard Video (MP4)", 720) }
        }
        val title = cleanEntityText(extractMeta(html, "og:title") ?: extractMeta(html, "twitter:title")) ?: "Facebook Video"
        val desc = cleanEntityText(extractMeta(html, "og:description") ?: extractMeta(html, "twitter:description") ?: extractMeta(html, "description"))
        val thumb = extractMeta(html, "og:image")?.replace("&amp;", "&")
        if (streams.isNotEmpty() || thumb != null || !desc.isNullOrBlank()) {
          return@runCatching PlatformExtractPayload(
            title = title.take(120),
            description = desc?.take(360),
            thumbnailUrl = thumb,
            streams = streams,
          )
        }
      }
      extractOpenGraphOrHtml(url, "Facebook", allowMetadataOnly = true)
    }.getOrNull()
  }

  fun extractPinterest(url: String): PlatformExtractPayload? {
    return runCatching {
      val req =
        Request.Builder()
          .url(url)
          .header("User-Agent", userAgent)
          .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
          .get()
          .build()
      val html =
        fastClient.newCall(req).execute().use { resp ->
          if (!resp.isSuccessful) return@runCatching null
          resp.body?.string().orEmpty()
        }
      val streams = mutableListOf<StreamOption>()
      val seen = mutableSetOf<String>()

      // Extract direct Pinterest CDN MP4 videos (v1.pinimg.com/videos/...)
      Regex("""https://v\d*\.pinimg\.com/videos/[^"'\s\\]+\.mp4""")
        .findAll(html)
        .forEach { m ->
          val u = m.value.replace("\\/", "/")
          if (seen.add(u)) {
            streams.add(StreamOption("pin_vid_${streams.size}", "Pin Video (MP4)", u, mediaType = MediaType.VIDEO, mimeType = "video/mp4", height = 720))
          }
        }
      // Extract original resolution Pinterest images
      Regex("""https://i\.pinimg\.com/originals/[^"'\s\\]+\.(?:jpg|jpeg|png|webp|gif)""")
        .findAll(html)
        .forEach { m ->
          val u = m.value.replace("\\/", "/")
          if (seen.add(u)) {
            streams.add(StreamOption("pin_img_${streams.size}", "Original Image", u, mediaType = MediaType.IMAGE, mimeType = "image/jpeg"))
          }
        }
      val title = cleanEntityText(extractMeta(html, "og:title") ?: extractMeta(html, "twitter:title")) ?: "Pinterest Pin"
      val desc = cleanEntityText(extractMeta(html, "og:description") ?: extractMeta(html, "twitter:description") ?: extractMeta(html, "description"))
      val thumb = extractMeta(html, "og:image")?.replace("&amp;", "&")
      if (streams.isNotEmpty() || thumb != null || !desc.isNullOrBlank()) {
        PlatformExtractPayload(
          title = title.take(120),
          description = desc?.take(360),
          thumbnailUrl = thumb ?: streams.firstOrNull { it.mediaType == MediaType.IMAGE }?.url,
          streams = streams,
        )
      } else {
        extractOpenGraphOrHtml(url, "Pinterest", allowMetadataOnly = true)
      }
    }.getOrNull()
  }

  fun extractTwitch(url: String): PlatformExtractPayload? {
    val slug =
      Regex("""clips\.twitch\.tv/([A-Za-z0-9_-]+)""").find(url)?.groupValues?.get(1)
        ?: Regex("""twitch\.tv/(?:[^/]+/)?clip/([A-Za-z0-9_-]+)""").find(url)?.groupValues?.get(1)
        ?: return extractOpenGraphOrHtml(url, "Twitch")

    return runCatching {
      val gqlQuery =
        """[{"operationName":"VideoAccessToken_Clip","variables":{"slug":"$slug"},"extensions":{"persistedQuery":{"version":1,"sha256Hash":"36b89d2507fce29e5ca551df756d27c1cfe079e2609642b4390aa4c35796eb11"}}}]"""
      val req =
        Request.Builder()
          .url("https://gql.twitch.tv/gql")
          .post(gqlQuery.toRequestBody(jsonMediaType))
          .header("Client-Id", "kimne78kx3ncx6brgo4mv6wki5h1ko")
          .header("User-Agent", userAgent)
          .header("Content-Type", "application/json")
          .build()
      fastClient.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) return@runCatching null
        val arr = JSONArray(resp.body?.string().orEmpty())
        val clip = arr.optJSONObject(0)?.optJSONObject("data")?.optJSONObject("clip") ?: return@runCatching null
        val tokenObj = clip.optJSONObject("playbackAccessToken") ?: return@runCatching null
        val sig = tokenObj.optString("signature")
        val value = tokenObj.optString("value")
        if (sig.isBlank() || value.isBlank()) return@runCatching null
        val encToken = URLEncoder.encode(value, "UTF-8")

        val qualities = clip.optJSONArray("videoQualities") ?: return@runCatching null
        val streams = mutableListOf<StreamOption>()
        for (i in 0 until qualities.length()) {
          val q = qualities.optJSONObject(i) ?: continue
          val src = q.optString("sourceURL").takeIf { it.startsWith("http") } ?: continue
          val quality = q.optString("quality").ifBlank { "720" }
          val height = quality.filter { it.isDigit() }.toIntOrNull() ?: 720
          val sep = if ('?' in src) '&' else '?'
          val signedUrl = "$src${sep}sig=$sig&token=$encToken"
          streams.add(
            StreamOption(
              id = "tw_$i",
              label = "Clip ${quality}p (MP4)",
              url = signedUrl,
              mediaType = MediaType.VIDEO,
              mimeType = "video/mp4",
              height = height,
            )
          )
        }
        if (streams.isEmpty()) return@runCatching null
        val ogFallback = extractOpenGraphOrHtml(url, "Twitch", allowMetadataOnly = true)
        PlatformExtractPayload(
          title = ogFallback?.title ?: "Twitch Clip $slug",
          uploader = ogFallback?.uploader,
          description = ogFallback?.description ?: "Twitch clip ($slug)",
          thumbnailUrl = ogFallback?.thumbnailUrl,
          streams = streams.sortedByDescending { it.height },
        )
      }
    }.getOrNull() ?: extractOpenGraphOrHtml(url, "Twitch", allowMetadataOnly = true)
  }

  fun extractWeibo(url: String): PlatformExtractPayload? {
    val idMatch =
      Regex("""(?:m\.weibo\.cn/(?:status|detail)/|weibo\.com/\d+/)([A-Za-z0-9]+)""").find(url)?.groupValues?.get(1)
    if (idMatch != null) {
      val payload =
        runCatching {
          val req =
            Request.Builder()
              .url("https://m.weibo.cn/statuses/show?id=$idMatch")
              .header("User-Agent", userAgent)
              .header("Referer", "https://m.weibo.cn/")
              .header("Accept", "application/json")
              .get()
              .build()
          fastClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching null
            val data = JSONObject(resp.body?.string().orEmpty()).optJSONObject("data") ?: return@runCatching null
            val rawText = data.optString("text").replace(Regex("<[^>]+>"), " ").trim()
            val title = data.optString("status_title").ifBlank { rawText.take(64).ifBlank { "Weibo $idMatch" } }
            val author = data.optJSONObject("user")?.optString("screen_name")?.takeIf { it.isNotBlank() }
            val streams = mutableListOf<StreamOption>()
            var thumb =
              data.optJSONObject("page_info")?.optJSONObject("page_pic")?.optString("url")
                ?.takeIf { it.startsWith("http") }

            val mediaInfo = data.optJSONObject("page_info")?.optJSONObject("media_info")
            if (mediaInfo != null) {
              val urlsObj = data.optJSONObject("page_info")?.optJSONObject("urls")
              val hdUrl =
                urlsObj?.optString("mp4_720p_mp4")?.takeIf { it.startsWith("http") }
                  ?: mediaInfo.optString("stream_url_hd").takeIf { it.startsWith("http") }
              val sdUrl =
                urlsObj?.optString("mp4_ld_mp4")?.takeIf { it.startsWith("http") }
                  ?: mediaInfo.optString("stream_url").takeIf { it.startsWith("http") }
              if (hdUrl != null) {
                streams.add(StreamOption("wb_hd", "HD Video (MP4)", hdUrl, mediaType = MediaType.VIDEO, mimeType = "video/mp4", height = 720, referer = "https://m.weibo.cn/"))
              }
              if (sdUrl != null && sdUrl != hdUrl) {
                streams.add(StreamOption("wb_sd", "Standard Video (MP4)", sdUrl, mediaType = MediaType.VIDEO, mimeType = "video/mp4", height = 480, referer = "https://m.weibo.cn/"))
              }
            }

            val pics = data.optJSONArray("pics")
            if (pics != null) {
              for (i in 0 until pics.length()) {
                val p = pics.optJSONObject(i) ?: continue
                val pu = p.optJSONObject("large")?.optString("url")?.takeIf { it.startsWith("http") }
                  ?: p.optString("url").takeIf { it.startsWith("http") }
                  ?: continue
                if (thumb == null) thumb = pu
                streams.add(StreamOption("wb_img_$i", "Photo ${i + 1}", pu, mediaType = MediaType.IMAGE, mimeType = "image/jpeg", referer = "https://m.weibo.cn/"))
              }
            }
            if (streams.isNotEmpty() || rawText.isNotBlank()) {
              PlatformExtractPayload(
                title = title.take(100),
                uploader = author,
                description = rawText.ifBlank { author?.let { "Weibo post by $it" } ?: "Weibo post" }.take(360),
                thumbnailUrl = thumb,
                streams = streams,
              )
            } else null
          }
        }.getOrNull()
      if (payload != null) return payload
    }
    return extractOpenGraphOrHtml(url, "Weibo", allowMetadataOnly = true)
  }

  fun extractTumblr(url: String): PlatformExtractPayload? {
    return runCatching {
      val req =
        Request.Builder()
          .url(url)
          .header("User-Agent", userAgent)
          .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
          .get()
          .build()
      val html =
        fastClient.newCall(req).execute().use { resp ->
          if (!resp.isSuccessful) return@runCatching null
          resp.body?.string().orEmpty()
        }
      val streams = mutableListOf<StreamOption>()
      val seen = mutableSetOf<String>()

      Regex("""https://va\.media\.tumblr\.com/[^"'\s\\]+\.mp4""")
        .findAll(html)
        .forEach { m ->
          val u = m.value.replace("\\/", "/")
          if (seen.add(u)) {
            streams.add(StreamOption("tm_vid_${streams.size}", "Tumblr Video (MP4)", u, mediaType = MediaType.VIDEO, mimeType = "video/mp4", height = 720))
          }
        }
      if (streams.isEmpty()) {
        return@runCatching extractOpenGraphOrHtml(url, "Tumblr", allowMetadataOnly = true)
      }
      val title = cleanEntityText(extractMeta(html, "og:title")) ?: "Tumblr Post"
      val desc = cleanEntityText(extractMeta(html, "og:description") ?: extractMeta(html, "description"))
      val thumb = extractMeta(html, "og:image")?.replace("&amp;", "&")
      PlatformExtractPayload(title = title.take(100), description = desc?.take(360), thumbnailUrl = thumb, streams = streams)
    }.getOrNull()
  }

  fun extractThreads(url: String): PlatformExtractPayload? {
    val clean = url.substringBefore('?').trimEnd('/')
    val candidates =
      listOf(
        "$clean/embed",
        url,
        clean.replace("://www.threads.com/", "://www.threads.net/") + "/embed",
      ).distinct()
    for (target in candidates) {
      val payload = extractOpenGraphOrHtml(target, "Threads", allowMetadataOnly = true)
      if (payload != null && payload.streams.any { it.mediaType == MediaType.VIDEO }) {
        return payload
      }
    }
    for (target in candidates) {
      val payload = extractOpenGraphOrHtml(target, "Threads", allowMetadataOnly = true)
      if (payload != null && (payload.streams.isNotEmpty() || !payload.thumbnailUrl.isNullOrBlank() || !payload.description.isNullOrBlank())) {
        return payload
      }
    }
    return null
  }

  fun extractOpenGraphOrHtml(
    url: String,
    platform: String,
    allowMetadataOnly: Boolean = false,
  ): PlatformExtractPayload? {
    return runCatching {
      val req =
        Request.Builder()
          .url(url)
          .header("User-Agent", userAgent)
          .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
          .header("Accept-Language", "en-US,en;q=0.9")
          .get()
          .build()
      val html =
        client.newCall(req).execute().use { resp ->
          if (!resp.isSuccessful) return@runCatching null
          resp.body?.string().orEmpty()
        }
      val streams = mutableListOf<StreamOption>()
      val seenUrls = mutableSetOf<String>()

      fun addCandidate(rawCandidate: String, label: String, type: MediaType, mime: String, h: Int = 0) {
        val cleaned =
          rawCandidate
            .replace("\\u0026", "&")
            .replace("\\/", "/")
            .replace("&amp;", "&")
            .trim()
        if (cleaned.startsWith("http") && seenUrls.add(cleaned)) {
          streams.add(StreamOption("web_${streams.size}", label, cleaned, mediaType = type, mimeType = mime, height = h))
        }
      }

      val embedUser =
        Regex("""class=["'][^"']*UsernameText[^"']*["'][^>]*>(.*?)<""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
          .find(html)?.groupValues?.get(1)?.let { cleanEntityText(it) }
      val embedCaption =
        Regex("""<div[^>]+class=["'][^"']*Caption[^"']*["'][^>]*>(.*?)</div>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
          .find(html)?.groupValues?.get(1)?.replace(Regex("<[^>]+>"), " ")?.let { cleanEntityText(it) }

      val title =
        cleanEntityText(
          extractMeta(html, "og:title")
            ?: extractMeta(html, "twitter:title")
            ?: Regex("""<title[^>]*>(.*?)</title>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
              .find(html)?.groupValues?.get(1)
        )?.ifBlank { null }
          ?: embedUser?.let { "$it on $platform" }
          ?: "$platform Media"

      val rawDesc =
        cleanEntityText(
          extractMeta(html, "og:description")
            ?: extractMeta(html, "twitter:description")
            ?: extractMeta(html, "description")
            ?: embedCaption
        )

      // JSON embedded HD/SD video properties (Instagram, Facebook, Threads, TikTok, Pinterest)
      val jsonVideoKeys =
        listOf(
          "playable_url_quality_hd" to "HD Video (MP4)",
          "browser_native_hd_url" to "HD Video (MP4)",
          "video_url" to "Video (MP4)",
          "downloadAddr" to "Video (MP4)",
          "playAddr" to "Video (MP4)",
          "playable_url" to "Standard Video (MP4)",
          "browser_native_sd_url" to "Standard Video (MP4)",
        )
      for ((key, lbl) in jsonVideoKeys) {
        val m = Regex(""""$key"\s*:\s*"(https?:[^"]+)"""").find(html)
        if (m != null) {
          addCandidate(m.groupValues[1], lbl, MediaType.VIDEO, "video/mp4", 720)
        }
      }

      // Instagram / Threads video_versions[0].url
      Regex(""""video_versions"\s*:\s*\[\s*\{[^}]*"url"\s*:\s*"(https?:[^"]+)"""")
        .findAll(html)
        .forEach { addCandidate(it.groupValues[1], "HD Video (MP4)", MediaType.VIDEO, "video/mp4", 1080) }

      // OpenGraph & Twitter video tags
      listOf("og:video:secure_url", "og:video:url", "og:video", "twitter:player:stream").forEach { tag ->
        extractMeta(html, tag)?.let { addCandidate(it, "Video Stream (MP4)", MediaType.VIDEO, "video/mp4", 720) }
      }

      // Direct HTML5 <video>/<source>/<audio>
      Regex("""<(?:video|source)[^>]+src=["'](https?://[^"']+)["']""", RegexOption.IGNORE_CASE)
        .findAll(html)
        .forEach { addCandidate(it.groupValues[1], "Embedded Video", MediaType.VIDEO, "video/mp4", 720) }
      Regex("""<audio[^>]+src=["'](https?://[^"']+)["']""", RegexOption.IGNORE_CASE)
        .findAll(html)
        .forEach { addCandidate(it.groupValues[1], "Embedded Audio", MediaType.AUDIO, "audio/mpeg") }

      val videoPoster =
        Regex("""<video[^>]+poster=["'](https?://[^"']+)["']""", RegexOption.IGNORE_CASE)
          .find(html)?.groupValues?.get(1)
      val imageSrcLink =
        Regex("""<link[^>]+rel=["']image_src["'][^>]+href=["'](https?://[^"']+)["']""", RegexOption.IGNORE_CASE)
          .find(html)?.groupValues?.get(1)

      val ogImg =
        (extractMeta(html, "og:image:secure_url")
          ?: extractMeta(html, "og:image")
          ?: extractMeta(html, "twitter:image:src")
          ?: extractMeta(html, "twitter:image")
          ?: videoPoster
          ?: imageSrcLink)
          ?.replace("&amp;", "&")
          ?.takeIf { it.startsWith("http") }

      if (ogImg != null) {
        addCandidate(ogImg, "Image / Cover", MediaType.IMAGE, "image/jpeg")
      }
      Regex(""""display_url"\s*:\s*"(https?:[^"]+)"""")
        .find(html)
        ?.groupValues
        ?.get(1)
        ?.let { addCandidate(it, "Original Photo", MediaType.IMAGE, "image/jpeg") }

      if (streams.isEmpty() && !allowMetadataOnly) return@runCatching null
      PlatformExtractPayload(
        title = title.take(140),
        uploader = embedUser,
        description = rawDesc?.take(360),
        thumbnailUrl = ogImg,
        streams = streams,
      )
    }.getOrNull()
  }

  private fun cleanEntityText(raw: String?): String? {
    val t =
      raw
        ?.replace("&amp;", "&")
        ?.replace("&quot;", "\"")
        ?.replace("&#39;", "'")
        ?.replace("&apos;", "'")
        ?.replace("&lt;", "<")
        ?.replace("&gt;", ">")
        ?.replace("&nbsp;", " ")
        ?.replace(Regex("""\s+"""), " ")
        ?.trim()
    return t?.takeIf { it.isNotBlank() }
  }

  private fun extractMeta(html: String, prop: String): String? {
    val esc = Regex.escape(prop)
    val r1 = Regex("""<meta[^>]+(?:property|name)=["']$esc["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
    val r2 = Regex("""<meta[^>]+content=["']([^"']+)["'][^>]+(?:property|name)=["']$esc["']""", RegexOption.IGNORE_CASE)
    return (r1.find(html) ?: r2.find(html))?.groupValues?.get(1)
  }

  internal fun extractYouTubeId(url: String): String? {
    val decoded = runCatching { URLDecoder.decode(url, "UTF-8") }.getOrDefault(url)
    val patterns =
      listOf(
        Regex("""[?&]v=([a-zA-Z0-9_-]{11})"""),
        Regex("""youtu\.be/([a-zA-Z0-9_-]{11})"""),
        Regex("""/(?:shorts|embed|live|v|watch)/([a-zA-Z0-9_-]{11})"""),
      )
    return patterns.firstNotNullOfOrNull { it.find(url)?.groupValues?.get(1) }
      ?: patterns.firstNotNullOfOrNull { it.find(decoded)?.groupValues?.get(1) }
  }

  private fun urlExists(url: String): Boolean =
    runCatching {
      val req = Request.Builder().url(url).head().header("User-Agent", userAgent).build()
      client.newCall(req).execute().use { it.isSuccessful }
    }.getOrDefault(false)
}
