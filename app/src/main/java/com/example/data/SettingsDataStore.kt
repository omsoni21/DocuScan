package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import com.example.pdf.PdfQuality
import com.example.scanner.image_processing.EnhancementMode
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

enum class EdgeSensitivity(val label: String) {
  LOW("Low"),
  MEDIUM("Medium"),
  HIGH("High"),
}

enum class FlashMode(val label: String) {
  OFF("Off"),
  ON("On"),
  AUTO("Auto"),
}

data class CameraSettings(
  // Capture Settings
  val autoCaptureEnabled: Boolean = true,
  val manualCaptureMode: Boolean = false,
  val captureCountdownEnabled: Boolean = true,
  val multiPageScanningEnabled: Boolean = true,

  // Detection Settings
  val autoEdgeDetectionEnabled: Boolean = true,
  val detectionDelaySeconds: Int = 2,
  val edgeSensitivity: EdgeSensitivity = EdgeSensitivity.MEDIUM,
  val blurDetectionEnabled: Boolean = true,
  val stabilityDetectionEnabled: Boolean = true,

  // Image Processing
  val autoCropEnabled: Boolean = true,
  val autoEnhanceEnabled: Boolean = true,
  val perspectiveCorrectionEnabled: Boolean = true,
  val defaultFilter: EnhancementMode = EnhancementMode.AUTO_ENHANCE,
  val imageQualityIndicatorEnabled: Boolean = true,

  // Camera Controls
  val flashMode: FlashMode = FlashMode.OFF,
  val gridLinesEnabled: Boolean = false,
  val cameraSoundEnabled: Boolean = true,
  val hapticFeedbackEnabled: Boolean = true,
)

data class UserSettings(
  val profileName: String = "Om Soni",
  val profileSubtitle: String = "",
  val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
  val language: String = OcrLanguage.ENGLISH_HINDI.label,
  val pdfQuality: PdfQuality = PdfQuality.HIGH,
  val cameraSettings: CameraSettings = CameraSettings(),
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

    // Camera Settings Keys
    val CAM_AUTO_CAPTURE = booleanPreferencesKey("cam_auto_capture")
    val CAM_MANUAL_MODE = booleanPreferencesKey("cam_manual_mode")
    val CAM_COUNTDOWN = booleanPreferencesKey("cam_countdown")
    val CAM_MULTI_PAGE = booleanPreferencesKey("cam_multi_page")
    val CAM_AUTO_EDGE = booleanPreferencesKey("cam_auto_edge")
    val CAM_DETECTION_DELAY = intPreferencesKey("cam_detection_delay")
    val CAM_SENSITIVITY = stringPreferencesKey("cam_sensitivity")
    val CAM_BLUR_DETECTION = booleanPreferencesKey("cam_blur_detection")
    val CAM_STABILITY_DETECTION = booleanPreferencesKey("cam_stability_detection")
    val CAM_AUTO_CROP = booleanPreferencesKey("cam_auto_crop")
    val CAM_AUTO_ENHANCE = booleanPreferencesKey("cam_auto_enhance")
    val CAM_PERSPECTIVE_CORRECTION = booleanPreferencesKey("cam_perspective_correction")
    val CAM_DEFAULT_FILTER = stringPreferencesKey("cam_default_filter")
    val CAM_QUALITY_INDICATOR = booleanPreferencesKey("cam_quality_indicator")
    val CAM_FLASH_MODE = stringPreferencesKey("cam_flash_mode")
    val CAM_GRID_LINES = booleanPreferencesKey("cam_grid_lines")
    val CAM_CAMERA_SOUND = booleanPreferencesKey("cam_camera_sound")
    val CAM_HAPTIC_FEEDBACK = booleanPreferencesKey("cam_haptic_feedback")
  }

  val settingsFlow: Flow<UserSettings> = context.settingsDataStore.data.map { prefs ->
    val themeName = prefs[Keys.THEME_MODE] ?: AppThemeMode.SYSTEM.name
    val qualityName = prefs[Keys.PDF_QUALITY] ?: PdfQuality.HIGH.name

    val sensitivityStr = prefs[Keys.CAM_SENSITIVITY] ?: EdgeSensitivity.MEDIUM.name
    val sensitivity = runCatching { EdgeSensitivity.valueOf(sensitivityStr) }.getOrDefault(EdgeSensitivity.MEDIUM)

    val filterStr = prefs[Keys.CAM_DEFAULT_FILTER] ?: EnhancementMode.AUTO_ENHANCE.name
    val defaultFilter = runCatching { EnhancementMode.valueOf(filterStr) }.getOrDefault(EnhancementMode.AUTO_ENHANCE)

    val flashStr = prefs[Keys.CAM_FLASH_MODE] ?: FlashMode.OFF.name
    val flashMode = runCatching { FlashMode.valueOf(flashStr) }.getOrDefault(FlashMode.OFF)

    val cameraSettings = CameraSettings(
      autoCaptureEnabled = prefs[Keys.CAM_AUTO_CAPTURE] ?: true,
      manualCaptureMode = prefs[Keys.CAM_MANUAL_MODE] ?: false,
      captureCountdownEnabled = prefs[Keys.CAM_COUNTDOWN] ?: true,
      multiPageScanningEnabled = prefs[Keys.CAM_MULTI_PAGE] ?: true,
      autoEdgeDetectionEnabled = prefs[Keys.CAM_AUTO_EDGE] ?: true,
      detectionDelaySeconds = prefs[Keys.CAM_DETECTION_DELAY] ?: 2,
      edgeSensitivity = sensitivity,
      blurDetectionEnabled = prefs[Keys.CAM_BLUR_DETECTION] ?: true,
      stabilityDetectionEnabled = prefs[Keys.CAM_STABILITY_DETECTION] ?: true,
      autoCropEnabled = prefs[Keys.CAM_AUTO_CROP] ?: true,
      autoEnhanceEnabled = prefs[Keys.CAM_AUTO_ENHANCE] ?: true,
      perspectiveCorrectionEnabled = prefs[Keys.CAM_PERSPECTIVE_CORRECTION] ?: true,
      defaultFilter = defaultFilter,
      imageQualityIndicatorEnabled = prefs[Keys.CAM_QUALITY_INDICATOR] ?: true,
      flashMode = flashMode,
      gridLinesEnabled = prefs[Keys.CAM_GRID_LINES] ?: false,
      cameraSoundEnabled = prefs[Keys.CAM_CAMERA_SOUND] ?: true,
      hapticFeedbackEnabled = prefs[Keys.CAM_HAPTIC_FEEDBACK] ?: true,
    )

    UserSettings(
      profileName = prefs[Keys.PROFILE_NAME] ?: "Om Soni",
      profileSubtitle = prefs[Keys.PROFILE_SUBTITLE] ?: "",
      themeMode = runCatching { AppThemeMode.valueOf(themeName) }.getOrDefault(AppThemeMode.SYSTEM),
      language = prefs[Keys.LANGUAGE] ?: OcrLanguage.ENGLISH_HINDI.label,
      pdfQuality = runCatching { PdfQuality.valueOf(qualityName) }.getOrDefault(PdfQuality.HIGH),
      cameraSettings = cameraSettings,
    )
  }

  suspend fun updateCameraSettings(settings: CameraSettings) {
    context.settingsDataStore.edit { prefs ->
      prefs[Keys.CAM_AUTO_CAPTURE] = settings.autoCaptureEnabled
      prefs[Keys.CAM_MANUAL_MODE] = settings.manualCaptureMode
      prefs[Keys.CAM_COUNTDOWN] = settings.captureCountdownEnabled
      prefs[Keys.CAM_MULTI_PAGE] = settings.multiPageScanningEnabled
      prefs[Keys.CAM_AUTO_EDGE] = settings.autoEdgeDetectionEnabled
      prefs[Keys.CAM_DETECTION_DELAY] = settings.detectionDelaySeconds
      prefs[Keys.CAM_SENSITIVITY] = settings.edgeSensitivity.name
      prefs[Keys.CAM_BLUR_DETECTION] = settings.blurDetectionEnabled
      prefs[Keys.CAM_STABILITY_DETECTION] = settings.stabilityDetectionEnabled
      prefs[Keys.CAM_AUTO_CROP] = settings.autoCropEnabled
      prefs[Keys.CAM_AUTO_ENHANCE] = settings.autoEnhanceEnabled
      prefs[Keys.CAM_PERSPECTIVE_CORRECTION] = settings.perspectiveCorrectionEnabled
      prefs[Keys.CAM_DEFAULT_FILTER] = settings.defaultFilter.name
      prefs[Keys.CAM_QUALITY_INDICATOR] = settings.imageQualityIndicatorEnabled
      prefs[Keys.CAM_FLASH_MODE] = settings.flashMode.name
      prefs[Keys.CAM_GRID_LINES] = settings.gridLinesEnabled
      prefs[Keys.CAM_CAMERA_SOUND] = settings.cameraSoundEnabled
      prefs[Keys.CAM_HAPTIC_FEEDBACK] = settings.hapticFeedbackEnabled
    }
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
