package com.example

import android.app.Application
import android.util.Log
import com.example.data.AppDatabase
import com.example.data.DocumentRepository
import com.example.data.FolderRepository
import com.example.data.SettingsDataStore
import com.example.ocr.TextRecognitionManager
import com.example.pdf.PdfCreator
import com.example.pdf.PdfViewer
import com.example.scanner.document_detection.DocumentDetector
import com.example.scanner.image_processing.DocumentEnhancer
import com.example.scanner.image_processing.PerspectiveCorrection
import com.example.storage.DocumentStorage
import com.example.storage.FileImporter
import org.opencv.android.OpenCVLoader

class DocuScanApp : Application() {

  var isOpenCvInitialized: Boolean = false
    private set

  val database: AppDatabase by lazy { AppDatabase.getInstance(this) }
  val documentStorage: DocumentStorage by lazy { DocumentStorage(this) }
  val pdfCreator: PdfCreator by lazy { PdfCreator() }
  val pdfViewer: PdfViewer by lazy { PdfViewer() }
  val textRecognitionManager: TextRecognitionManager by lazy { TextRecognitionManager() }
  val documentDetector: DocumentDetector by lazy { DocumentDetector() }
  val perspectiveCorrection: PerspectiveCorrection by lazy { PerspectiveCorrection() }
  val documentEnhancer: DocumentEnhancer by lazy { DocumentEnhancer() }
  val fileImporter: FileImporter by lazy { FileImporter(this, documentStorage, pdfViewer) }
  val settingsDataStore: SettingsDataStore by lazy { SettingsDataStore(this) }

  val documentRepository: DocumentRepository by lazy {
    DocumentRepository(database.documentDao(), documentStorage)
  }

  val folderRepository: FolderRepository by lazy {
    FolderRepository(database.folderDao(), database.documentDao(), documentStorage)
  }

  override fun onCreate() {
    super.onCreate()
    isOpenCvInitialized = runCatching {
      OpenCVLoader.initLocal()
    }.onFailure { err ->
      Log.e(TAG, "OpenCV initialization threw exception", err)
    }.getOrDefault(false)

    if (isOpenCvInitialized) {
      Log.i(TAG, "OpenCV initialized successfully")
    } else {
      Log.e(TAG, "OpenCV failed to initialize")
    }
  }

  companion object {
    private const val TAG = "DocuScanApp"
  }
}
