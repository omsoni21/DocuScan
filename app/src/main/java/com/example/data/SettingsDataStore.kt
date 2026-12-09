package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.pdf.PdfQuality
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "docuscan_settings")

enum class AppThemeMode(val label: String) {
  SYSTEM("System"),
  LIGHT("Light"),
  DARK("Dark"),
}

enum class OcrLanguage(val label: String) {
  ENGLISH_HINDI("English + Hindi"),
  HINDI("Hindi (हिन्दी)"),
  ENGLISH("English"),
  ;

  companion object {
    fun fromLabel(label: String): OcrLanguage =
      entries.firstOrNull { it.label.equals(label, ignoreCase = true) } ?: ENGLISH_HINDI
  }
}

data class UserSettings(
  val profileName: String = "Om Soni",
  val profileSubtitle: String = "",
  val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
  val language: String = OcrLanguage.ENGLISH_HINDI.label,
  val pdfQuality: PdfQuality = PdfQuality.HIGH,
) {
  val ocrLanguage: OcrLanguage
    get() = OcrLanguage.fromLabel(language)
}

class SettingsDataStore(private val context: Context) {

  private object Keys {
    val PROFILE_NAME = stringPreferencesKey("profile_name")
    val PROFILE_SUBTITLE = stringPreferencesKey("profile_subtitle")
    val THEME_MODE = stringPreferencesKey("theme_mode")
    val LANGUAGE = stringPreferencesKey("language")
    val PDF_QUALITY = stringPreferencesKey("pdf_quality")
  }

  val settingsFlow: Flow<UserSettings> = context.settingsDataStore.data.map { prefs ->
    val themeName = prefs[Keys.THEME_MODE] ?: AppThemeMode.SYSTEM.name
    val qualityName = prefs[Keys.PDF_QUALITY] ?: PdfQuality.HIGH.name
    UserSettings(
      profileName = prefs[Keys.PROFILE_NAME] ?: "Om Soni",
      profileSubtitle = prefs[Keys.PROFILE_SUBTITLE] ?: "",
      themeMode = runCatching { AppThemeMode.valueOf(themeName) }.getOrDefault(AppThemeMode.SYSTEM),
      language = prefs[Keys.LANGUAGE] ?: OcrLanguage.ENGLISH_HINDI.label,
      pdfQuality = runCatching { PdfQuality.valueOf(qualityName) }.getOrDefault(PdfQuality.HIGH),
    )
  }

  suspend fun updateThemeMode(mode: AppThemeMode) {
    context.settingsDataStore.edit { it[Keys.THEME_MODE] = mode.name }
  }

  suspend fun updatePdfQuality(quality: PdfQuality) {
    context.settingsDataStore.edit { it[Keys.PDF_QUALITY] = quality.name }
  }

  suspend fun updateLanguage(language: String) {
    context.settingsDataStore.edit { it[Keys.LANGUAGE] = language }
  }

  suspend fun updateProfile(name: String, subtitle: String) {
    context.settingsDataStore.edit {
      it[Keys.PROFILE_NAME] = name.trim().ifEmpty { "DocuScan User" }
      it[Keys.PROFILE_SUBTITLE] = subtitle.trim()
    }
  }
}
