package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "monosave_prefs")

enum class DownloadPreset(val label: String, val shortLabel: String, val isAudioOnly: Boolean) {
  BEST_MP4("Best Quality (MP4)", "Best", false),
  HD_1080("1080p HD (MP4)", "1080p", false),
  SD_720("720p (MP4)", "720p", false),
  AUDIO_ONLY("Audio Only (M4A / MP3)", "Audio", true),
}

data class UserSettings(
  val defaultPreset: DownloadPreset = DownloadPreset.BEST_MP4,
  val askFormatBeforeDownload: Boolean = false,
  val monochromeThumbnails: Boolean = true,
  val autoCheckClipboard: Boolean = false,
  val customEndpointUrl: String = "",
)

class SettingsStore(private val context: Context) {
  private object Keys {
    val DEFAULT_PRESET = stringPreferencesKey("default_preset")
    val ASK_FORMAT = booleanPreferencesKey("ask_format_before_download")
    val MONOCHROME_THUMBNAILS = booleanPreferencesKey("monochrome_thumbnails")
    val AUTO_CHECK_CLIPBOARD = booleanPreferencesKey("auto_check_clipboard")
    val CUSTOM_ENDPOINT_URL = stringPreferencesKey("custom_endpoint_url")
  }

  val settings: Flow<UserSettings> =
    context.dataStore.data.map { prefs ->
      val preset =
        runCatching {
          DownloadPreset.valueOf(prefs[Keys.DEFAULT_PRESET] ?: DownloadPreset.BEST_MP4.name)
        }.getOrDefault(DownloadPreset.BEST_MP4)
      UserSettings(
        defaultPreset = preset,
        askFormatBeforeDownload = prefs[Keys.ASK_FORMAT] ?: false,
        monochromeThumbnails = prefs[Keys.MONOCHROME_THUMBNAILS] ?: true,
        autoCheckClipboard = prefs[Keys.AUTO_CHECK_CLIPBOARD] ?: false,
        customEndpointUrl = prefs[Keys.CUSTOM_ENDPOINT_URL] ?: "",
      )
    }

  suspend fun updateDefaultPreset(preset: DownloadPreset) {
    context.dataStore.edit { it[Keys.DEFAULT_PRESET] = preset.name }
  }

  suspend fun updateAskFormatBeforeDownload(enabled: Boolean) {
    context.dataStore.edit { it[Keys.ASK_FORMAT] = enabled }
  }

  suspend fun updateMonochromeThumbnails(enabled: Boolean) {
    context.dataStore.edit { it[Keys.MONOCHROME_THUMBNAILS] = enabled }
  }

  suspend fun updateAutoCheckClipboard(enabled: Boolean) {
    context.dataStore.edit { it[Keys.AUTO_CHECK_CLIPBOARD] = enabled }
  }

  suspend fun updateCustomEndpointUrl(url: String) {
    context.dataStore.edit { it[Keys.CUSTOM_ENDPOINT_URL] = url.trim() }
  }
}
