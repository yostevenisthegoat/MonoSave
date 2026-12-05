package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "monosave_prefs")

data class UserSettings(
  val customServerUrl: String = "",
  val monochromeThumbnails: Boolean = true,
  val autoCheckClipboard: Boolean = false,
  val defaultImageFormat: String = "WEBP",
  val defaultImageQuality: Int = 88,
)

class SettingsStore(private val context: Context) {
  private object Keys {
    val CUSTOM_SERVER_URL = stringPreferencesKey("custom_server_url")
    val MONOCHROME_THUMBNAILS = booleanPreferencesKey("monochrome_thumbnails")
    val AUTO_CHECK_CLIPBOARD = booleanPreferencesKey("auto_check_clipboard")
    val DEFAULT_IMAGE_FORMAT = stringPreferencesKey("default_image_format")
    val DEFAULT_IMAGE_QUALITY = intPreferencesKey("default_image_quality")
  }

  val settings: Flow<UserSettings> =
    context.dataStore.data.map { prefs ->
      UserSettings(
        customServerUrl = prefs[Keys.CUSTOM_SERVER_URL] ?: "",
        monochromeThumbnails = prefs[Keys.MONOCHROME_THUMBNAILS] ?: true,
        autoCheckClipboard = prefs[Keys.AUTO_CHECK_CLIPBOARD] ?: false,
        defaultImageFormat = prefs[Keys.DEFAULT_IMAGE_FORMAT] ?: "WEBP",
        defaultImageQuality = prefs[Keys.DEFAULT_IMAGE_QUALITY] ?: 88,
      )
    }

  suspend fun updateCustomServerUrl(url: String) {
    context.dataStore.edit { it[Keys.CUSTOM_SERVER_URL] = url.trim() }
  }

  suspend fun updateMonochromeThumbnails(enabled: Boolean) {
    context.dataStore.edit { it[Keys.MONOCHROME_THUMBNAILS] = enabled }
  }

  suspend fun updateAutoCheckClipboard(enabled: Boolean) {
    context.dataStore.edit { it[Keys.AUTO_CHECK_CLIPBOARD] = enabled }
  }

  suspend fun updateDefaultImageFormat(format: String) {
    context.dataStore.edit { it[Keys.DEFAULT_IMAGE_FORMAT] = format }
  }

  suspend fun updateDefaultImageQuality(quality: Int) {
    context.dataStore.edit { it[Keys.DEFAULT_IMAGE_QUALITY] = quality.coerceIn(10, 100) }
  }
}
