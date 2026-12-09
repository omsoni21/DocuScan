package com.example.scanner

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaActionSound
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.DocuScanApp
import com.example.data.CameraSettings
import com.example.data.DocumentEntity
import com.example.data.FlashMode
import com.example.data.OcrLanguage
import com.example.pdf.PdfQuality
import com.example.scanner.document_detection.DetectionResult
import com.example.scanner.document_detection.NormalizedQuad
import com.example.scanner.image_processing.EnhancementMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.ceil

data class ScannedPageItem(
  val id: String = UUID.randomUUID().toString(),
  val rawFilePath: String,
  val editedFilePath: String,
  val corners: NormalizedQuad,
  val rotationDegrees: Int = 0,
  val enhancementMode: EnhancementMode = EnhancementMode.AUTO_ENHANCE,
  val brightness: Float = 0f,
  val contrast: Float = 1f,
  val wasAutoDetected: Boolean = true,
)

data class ScannerUiState(
  val targetFolderId: Long? = null,
  val detectedQuad: NormalizedQuad? = null,
  val detectionConfidence: Float = 0f,
  val isDetectionStable: Boolean = false,
  val isBlurry: Boolean = false,
  val isLowLight: Boolean = false,
  val cornerDisplacement: Float = 0f,
  val statusMessage: String = "Searching for document…",
  val countdownSeconds: Int? = null,
  val isCountdownActive: Boolean = false,
  val cameraSettings: CameraSettings = CameraSettings(),
  val flashEnabled: Boolean = false,
  val useFrontCamera: Boolean = false,
  val pages: List<ScannedPageItem> = emptyList(),
  val activeEditIndex: Int = 0,
  val previewPageIndex: Int = 0,
  val isProcessing: Boolean = false,
  val processingTitle: String = "Processing…",
  val processingSubtitle: String = "Detecting edges, enhancing quality…",
  val retakingIndex: Int? = null,
  val errorMessage: String? = null,
  val ocrTextPreview: String = "",
  val showSettingsBottomSheet: Boolean = false,
)

class ScannerViewModel(application: Application) : AndroidViewModel(application) {

  private val app = application as DocuScanApp
  private val storage = app.documentStorage
  private val detector = app.documentDetector
  private val perspectiveCorrection = app.perspectiveCorrection
  private val enhancer = app.documentEnhancer
  private val pdfCreator = app.pdfCreator
  private val pdfViewer = app.pdfViewer
  private val ocrManager = app.textRecognitionManager
  private val documentRepo = app.documentRepository

  private val _uiState = MutableStateFlow(ScannerUiState())
  val uiState: StateFlow<ScannerUiState> = _uiState.asStateFlow()

  private var lastAutoCaptureTimestamp = 0L
  private var stabilityStartTime = 0L
  private var mediaActionSound: MediaActionSound? = null

  init {
    try {
      mediaActionSound = MediaActionSound()
      mediaActionSound?.load(MediaActionSound.SHUTTER_CLICK)
    } catch (_: Throwable) {}

    viewModelScope.launch {
      app.settingsDataStore.settingsFlow.collectLatest { userSettings ->
        _uiState.update { currentState ->
          currentState.copy(
            cameraSettings = userSettings.cameraSettings,
            flashEnabled = userSettings.cameraSettings.flashMode == FlashMode.ON,
          )
        }
      }
    }
  }

  override fun onCleared() {
    super.onCleared()
    try {
      mediaActionSound?.release()
    } catch (_: Throwable) {}
  }

  fun updateCameraSettings(newSettings: CameraSettings) {
    _uiState.update { it.copy(cameraSettings = newSettings) }
    viewModelScope.launch {
      app.settingsDataStore.updateCameraSettings(newSettings)
    }
  }

  fun toggleSettingsBottomSheet(show: Boolean) {
    _uiState.update { it.copy(showSettingsBottomSheet = show) }
  }

  fun startNewSession(folderId: Long?) {
    storage.clearTempScanPages()
    detector.resetStabilizer()
    stabilityStartTime = 0L
    _uiState.value = ScannerUiState(
      targetFolderId = folderId,
      cameraSettings = _uiState.value.cameraSettings,
    )
  }

  fun setTargetFolderId(folderId: Long?) {
    _uiState.update { it.copy(targetFolderId = folderId) }
  }

  fun toggleFlash() {
    _uiState.update { currentState ->
      val currentMode = currentState.cameraSettings.flashMode
      val nextMode = when (currentMode) {
        FlashMode.OFF -> FlashMode.ON
        FlashMode.ON -> FlashMode.AUTO
        FlashMode.AUTO -> FlashMode.OFF
      }
      val updatedSettings = currentState.cameraSettings.copy(flashMode = nextMode)
      viewModelScope.launch { app.settingsDataStore.updateCameraSettings(updatedSettings) }
      currentState.copy(
        flashEnabled = nextMode == FlashMode.ON,
        cameraSettings = updatedSettings,
      )
    }
  }

  fun toggleCameraLens() {
    _uiState.update { currentState ->
      currentState.copy(useFrontCamera = !currentState.useFrontCamera)
    }
  }

  fun toggleAutoCapture() {
    _uiState.update { currentState ->
      val newAuto = !currentState.cameraSettings.autoCaptureEnabled
      val updatedSettings = currentState.cameraSettings.copy(
        autoCaptureEnabled = newAuto,
        manualCaptureMode = !newAuto,
      )
      viewModelScope.launch { app.settingsDataStore.updateCameraSettings(updatedSettings) }
      currentState.copy(cameraSettings = updatedSettings)
    }
  }

  fun clearError() {
    _uiState.update { it.copy(errorMessage = null) }
  }

  fun playShutterSoundAndHaptic() {
    val settings = _uiState.value.cameraSettings
    if (settings.cameraSoundEnabled) {
      try {
        mediaActionSound?.play(MediaActionSound.SHUTTER_CLICK)
      } catch (_: Throwable) {}
    }
    if (settings.hapticFeedbackEnabled) {
      try {
        val context = getApplication<Application>()
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
          val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
          vibratorManager?.defaultVibrator
        } else {
          @Suppress("DEPRECATION")
          context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
          vibrator?.vibrate(VibrationEffect.createOneShot(50, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
          @Suppress("DEPRECATION")
          vibrator?.vibrate(50)
        }
      } catch (_: Throwable) {}
    }
  }

  fun onCameraDetection(result: DetectionResult, onTriggerAutoCapture: () -> Unit) {
    val settings = _uiState.value.cameraSettings
    val autoCaptureOn = settings.autoCaptureEnabled && !settings.manualCaptureMode
    val now = System.currentTimeMillis()

    val statusMsg: String
    var remainingSeconds: Int? = null
    var countdownActive = false

    if (result.quad != null && result.isStable && !result.isBlurry) {
      if (stabilityStartTime == 0L) {
        stabilityStartTime = now
      }
      val elapsedMs = now - stabilityStartTime
      val delayMs = settings.detectionDelaySeconds * 1000L

      if (settings.captureCountdownEnabled && autoCaptureOn) {
        val remainingMs = (delayMs - elapsedMs).coerceAtLeast(0L)
        val sec = ceil(remainingMs / 1000.0).toInt().coerceIn(1, settings.detectionDelaySeconds)
        remainingSeconds = sec
        countdownActive = true
        statusMsg = "Hold steady • Capturing in $sec…"
      } else {
        statusMsg = "Document verified • Ready to capture"
      }

      if (autoCaptureOn && elapsedMs >= delayMs && !_uiState.value.isProcessing) {
        if (now - lastAutoCaptureTimestamp > 2500L) {
          lastAutoCaptureTimestamp = now
          stabilityStartTime = 0L
          playShutterSoundAndHaptic()
          onTriggerAutoCapture()
        }
      }
    } else {
      stabilityStartTime = 0L
      statusMsg = when {
        result.isBlurry -> "Document blurry • Hold camera still"
        result.isLowLight -> "Low light • Turn on flash"
        result.cornerDisplacement > 0.04f -> "Movement detected • Hold steady"
        result.quad != null -> "Document detected • Aligning corners"
        else -> "Searching for document…"
      }
    }

    _uiState.update {
      it.copy(
        detectedQuad = result.quad,
        detectionConfidence = result.confidence,
        isDetectionStable = result.isStable,
        isBlurry = result.isBlurry,
        isLowLight = result.isLowLight,
        cornerDisplacement = result.cornerDisplacement,
        statusMessage = statusMsg,
        countdownSeconds = remainingSeconds,
        isCountdownActive = countdownActive,
      )
    }
  }

  fun processCapturedBitmap(
    rawBitmap: Bitmap,
    initialQuad: NormalizedQuad?,
    onReadyForCropEdit: () -> Unit,
  ) {
    viewModelScope.launch {
      _uiState.update {
        it.copy(
          isProcessing = true,
          processingTitle = "Processing…",
          processingSubtitle = "Detecting edges, enhancing quality…",
          errorMessage = null,
        )
      }
      try {
        val processedPage = withContext(Dispatchers.Default) {
          val rawFile = storage.createTempPageFile("raw")
          storage.saveBitmapAsJpeg(rawBitmap, rawFile, quality = 94)

          val camSettings = _uiState.value.cameraSettings
          val highResDetected = if (camSettings.autoCropEnabled) {
            initialQuad ?: detector.detectDocumentCornersFromBitmap(rawBitmap, allowForegroundFallback = true).quad
          } else {
            NormalizedQuad.defaultInset(0f)
          }
          val autoDetected = highResDetected != null
          val resolvedQuad = highResDetected ?: NormalizedQuad.defaultInset(0.04f)

          val warped = if (camSettings.perspectiveCorrectionEnabled && camSettings.autoCropEnabled) {
            perspectiveCorrection.correctPerspective(rawBitmap, resolvedQuad)
          } else {
            rawBitmap.copy(rawBitmap.config ?: Bitmap.Config.ARGB_8888, true)
          }

          val filterMode = if (camSettings.autoEnhanceEnabled) {
            camSettings.defaultFilter
          } else {
            EnhancementMode.ORIGINAL_COLOR
          }

          val editedFile = storage.createTempPageFile("edit")
          val enhanced = try {
            enhancer.enhance(warped, filterMode)
          } finally {
            if (warped !== rawBitmap) warped.recycle()
          }

          try {
            storage.saveBitmapAsJpeg(enhanced, editedFile, quality = 92)
          } finally {
            enhanced.recycle()
          }

          ScannedPageItem(
            rawFilePath = rawFile.absolutePath,
            editedFilePath = editedFile.absolutePath,
            corners = resolvedQuad,
            rotationDegrees = 0,
            enhancementMode = filterMode,
            wasAutoDetected = autoDetected,
          )
        }

        _uiState.update { state ->
          val retakeIdx = state.retakingIndex
          val updatedPages = if (retakeIdx != null && retakeIdx in state.pages.indices) {
            state.pages.toMutableList().apply { set(retakeIdx, processedPage) }
          } else {
            state.pages + processedPage
          }
          val activeIdx = if (retakeIdx != null && retakeIdx in updatedPages.indices) {
            retakeIdx
          } else {
            updatedPages.lastIndex
          }
          state.copy(
            pages = updatedPages,
            activeEditIndex = activeIdx,
            previewPageIndex = activeIdx,
            retakingIndex = null,
            isProcessing = false,
          )
        }
        onReadyForCropEdit()
      } catch (t: Throwable) {
        _uiState.update {
          it.copy(
            isProcessing = false,
            errorMessage = t.message ?: "Failed to process captured document",
          )
        }
      }
    }
  }

  fun importImageUriForScanning(
    uri: android.net.Uri,
    onReadyForCropEdit: () -> Unit,
  ) {
    viewModelScope.launch {
      _uiState.update {
        it.copy(
          isProcessing = true,
          processingTitle = "Processing…",
          processingSubtitle = "Detecting document edges…",
        )
      }
      try {
        val context = getApplication<Application>()
        val bitmap = withContext(Dispatchers.IO) {
          context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream)
          }
        } ?: error("Could not decode selected image")
        processCapturedBitmap(bitmap, initialQuad = null, onReadyForCropEdit = onReadyForCropEdit)
      } catch (t: Throwable) {
        _uiState.update {
          it.copy(
            isProcessing = false,
            errorMessage = t.message ?: "Unable to import image",
          )
        }
      }
    }
  }

  fun selectPageForEdit(index: Int) {
    if (index in _uiState.value.pages.indices) {
      _uiState.update { it.copy(activeEditIndex = index) }
    }
  }

  fun setPreviewPageIndex(index: Int) {
    if (index in _uiState.value.pages.indices) {
      _uiState.update { it.copy(previewPageIndex = index) }
    }
  }

  fun updateActiveCorners(corners: NormalizedQuad) {
    val idx = _uiState.value.activeEditIndex
    val page = _uiState.value.pages.getOrNull(idx) ?: return
    reprocessPage(
      index = idx,
      updatedPage = page.copy(corners = corners, wasAutoDetected = true),
      showProcessingOverlay = false,
    )
  }

  fun resetActiveCrop() {
    val idx = _uiState.value.activeEditIndex
    val page = _uiState.value.pages.getOrNull(idx) ?: return
    viewModelScope.launch {
      val (detected, found) = withContext(Dispatchers.Default) {
        val raw = storage.loadBitmap(page.rawFilePath)
          ?: return@withContext NormalizedQuad.defaultInset(0.05f) to false
        try {
          val quad = detector.detectDocumentCornersFromBitmap(raw).quad
          if (quad != null) quad to true else NormalizedQuad.defaultInset(0.05f) to false
        } finally {
          raw.recycle()
        }
      }
      reprocessPage(idx, page.copy(corners = detected, wasAutoDetected = found), showProcessingOverlay = false)
    }
  }

  fun rotateActivePage() {
    val idx = _uiState.value.activeEditIndex
    val page = _uiState.value.pages.getOrNull(idx) ?: return
    val newRotation = (page.rotationDegrees + 90) % 360
    reprocessPage(idx, page.copy(rotationDegrees = newRotation), showProcessingOverlay = false)
  }

  fun applyEnhancementToActivePage(
    mode: EnhancementMode,
    brightness: Float = _uiState.value.pages.getOrNull(_uiState.value.activeEditIndex)?.brightness ?: 0f,
    contrast: Float = _uiState.value.pages.getOrNull(_uiState.value.activeEditIndex)?.contrast ?: 1f,
  ) {
    val idx = _uiState.value.activeEditIndex
    val page = _uiState.value.pages.getOrNull(idx) ?: return
    reprocessPage(
      index = idx,
      updatedPage = page.copy(
        enhancementMode = mode,
        brightness = brightness,
        contrast = contrast,
      ),
      showProcessingOverlay = false,
    )
  }

  private fun reprocessPage(
    index: Int,
    updatedPage: ScannedPageItem,
    showProcessingOverlay: Boolean,
  ) {
    viewModelScope.launch {
      if (showProcessingOverlay) {
        _uiState.update { it.copy(isProcessing = true) }
      }
      try {
        val newEditedPath = withContext(Dispatchers.Default) {
          val raw = storage.loadBitmap(updatedPage.rawFilePath, maxEdge = 2200)
            ?: error("Original scan page missing")
          var warped: Bitmap? = null
          var rotated: Bitmap? = null
          var enhanced: Bitmap? = null
          try {
            warped = perspectiveCorrection.correctPerspective(raw, updatedPage.corners)
            rotated = perspectiveCorrection.rotateBitmap(warped, updatedPage.rotationDegrees)
            enhanced = enhancer.enhance(
              rotated,
              updatedPage.enhancementMode,
              updatedPage.brightness,
              updatedPage.contrast,
            )
            val newFile = storage.createTempPageFile("edit")
            storage.saveBitmapAsJpeg(enhanced, newFile, quality = 92)
            storage.deleteFileQuietly(updatedPage.editedFilePath)
            newFile.absolutePath
          } finally {
            raw.recycle()
            if (warped !== raw) warped?.recycle()
            if (rotated !== warped) rotated?.recycle()
            enhanced?.recycle()
          }
        }
        _uiState.update { state ->
          if (index !in state.pages.indices) return@update state
          val list = state.pages.toMutableList()
          list[index] = updatedPage.copy(editedFilePath = newEditedPath)
          state.copy(pages = list, isProcessing = false)
        }
      } catch (t: Throwable) {
        _uiState.update {
          it.copy(
            isProcessing = false,
            errorMessage = t.message ?: "Failed to update page",
          )
        }
      }
    }
  }

  fun deletePage(index: Int) {
    _uiState.update { state ->
      if (index !in state.pages.indices) return@update state
      val removed = state.pages[index]
      storage.deleteFileQuietly(removed.rawFilePath)
      storage.deleteFileQuietly(removed.editedFilePath)
      val remaining = state.pages.toMutableList().apply { removeAt(index) }
      val newPreviewIdx = remaining.indices.let { range ->
        if (range.isEmpty()) 0 else state.previewPageIndex.coerceIn(range)
      }
      state.copy(
        pages = remaining,
        previewPageIndex = newPreviewIdx,
        activeEditIndex = newPreviewIdx,
      )
    }
  }

  fun movePage(fromIndex: Int, toIndex: Int) {
    _uiState.update { state ->
      if (fromIndex !in state.pages.indices || toIndex !in state.pages.indices || fromIndex == toIndex) {
        return@update state
      }
      val mutable = state.pages.toMutableList()
      val item = mutable.removeAt(fromIndex)
      mutable.add(toIndex, item)
      state.copy(pages = mutable, previewPageIndex = toIndex, activeEditIndex = toIndex)
    }
  }

  fun prepareRetakePage(index: Int) {
    _uiState.update { it.copy(retakingIndex = index) }
  }

  fun saveSessionAsPdf(
    documentName: String,
    quality: PdfQuality,
    onSaved: (DocumentEntity) -> Unit,
  ) {
    val currentPages = _uiState.value.pages
    if (currentPages.isEmpty()) {
      _uiState.update { it.copy(errorMessage = "Scan at least one page before saving") }
      return
    }
    viewModelScope.launch {
      _uiState.update {
        it.copy(
          isProcessing = true,
          processingTitle = "Creating PDF…",
          processingSubtitle = "Building multi-page document & indexing text…",
          errorMessage = null,
        )
      }
      try {
        val cleanName = documentName.trim().ifEmpty { defaultScanName() }
        val targetFolderId = _uiState.value.targetFolderId

        val entity = withContext(Dispatchers.IO) {
          val bitmaps = currentPages.mapNotNull { storage.loadBitmap(it.editedFilePath, maxEdge = quality.maxPageWidthPx) }
          require(bitmaps.isNotEmpty()) { "Scanned pages could not be loaded" }
          try {
            val outPdfFile = storage.createDocumentFile(cleanName, "pdf")
            pdfCreator.createPdfFromBitmaps(bitmaps, outPdfFile, quality).getOrThrow()

            val thumbFile = storage.createThumbnailFile()
            pdfViewer.generateThumbnail(outPdfFile, thumbFile)

            // Run on-device ML Kit OCR (supporting English & Hindi) so saved PDF is searchable
            val ocrLang = app.settingsDataStore.settingsFlow.firstOrNull()?.ocrLanguage
              ?: OcrLanguage.ENGLISH_HINDI
            val ocrText = ocrManager.recognizeTextFromBitmaps(bitmaps, language = ocrLang)
              .map { it.fullText }
              .getOrDefault("")

            val now = System.currentTimeMillis()
            val newDoc = DocumentEntity(
              name = cleanName,
              filePath = outPdfFile.absolutePath,
              fileType = "PDF",
              parentFolderId = targetFolderId,
              createdAt = now,
              modifiedAt = now,
              pageCount = bitmaps.size,
              ocrText = ocrText,
              thumbnailPath = if (thumbFile.exists()) thumbFile.absolutePath else "",
              fileSize = outPdfFile.length(),
            )
            val insertedId = documentRepo.insertDocument(newDoc)
            newDoc.copy(id = insertedId)
          } finally {
            bitmaps.forEach { it.recycle() }
          }
        }

        storage.clearTempScanPages()
        _uiState.update {
          ScannerUiState(targetFolderId = targetFolderId)
        }
        onSaved(entity)
      } catch (t: Throwable) {
        _uiState.update {
          it.copy(
            isProcessing = false,
            errorMessage = t.message ?: "Failed to create PDF",
          )
        }
      }
    }
  }

  fun extractOcrFromCurrentPages(onComplete: (String) -> Unit) {
    val currentPages = _uiState.value.pages
    if (currentPages.isEmpty()) return
    viewModelScope.launch {
      _uiState.update {
        it.copy(
          isProcessing = true,
          processingTitle = "Recognizing Text…",
          processingSubtitle = "Running on-device ML Kit OCR…",
        )
      }
      try {
        val text = withContext(Dispatchers.Default) {
          val ocrLang = app.settingsDataStore.settingsFlow.firstOrNull()?.ocrLanguage
            ?: OcrLanguage.ENGLISH_HINDI
          val bitmaps = currentPages.mapNotNull { storage.loadBitmap(it.editedFilePath, maxEdge = 1800) }
          try {
            ocrManager.recognizeTextFromBitmaps(bitmaps, language = ocrLang).getOrThrow().fullText
          } finally {
            bitmaps.forEach { it.recycle() }
          }
        }
        _uiState.update { it.copy(isProcessing = false, ocrTextPreview = text) }
        onComplete(text)
      } catch (t: Throwable) {
        _uiState.update {
          it.copy(
            isProcessing = false,
            errorMessage = t.message ?: "OCR recognition failed",
          )
        }
      }
    }
  }

  fun defaultScanName(): String {
    val fmt = SimpleDateFormat("MMM dd, HHmm", Locale.getDefault())
    return "Scan_${fmt.format(Date())}"
  }
}
