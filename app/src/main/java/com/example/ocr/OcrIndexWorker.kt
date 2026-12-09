package com.example.ocr

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.DocuScanApp
import com.example.data.UserSettings
import kotlinx.coroutines.flow.firstOrNull

class OcrIndexWorker(
  appContext: Context,
  workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {

  override suspend fun doWork(): Result {
    val docId = inputData.getLong(KEY_DOC_ID, -1L)
    if (docId <= 0L) return Result.failure()

    val app = applicationContext as? DocuScanApp ?: return Result.failure()
    val doc = app.documentRepository.getDocumentById(docId) ?: return Result.success()
    if (doc.ocrText.isNotBlank()) return Result.success()

    val settings = app.settingsDataStore.settingsFlow.firstOrNull() ?: UserSettings()
    val ocrResult = app.textRecognitionManager.recognizeTextFromFile(
      filePath = doc.filePath,
      fileType = doc.fileType,
      pdfViewer = app.pdfViewer,
      language = settings.ocrLanguage,
    )
    ocrResult.onSuccess { output ->
      if (output.fullText.isNotBlank()) {
        app.documentRepository.updateOcrText(doc.id, output.fullText)
      }
    }
    return Result.success()
  }

  companion object {
    const val KEY_DOC_ID = "doc_id"

    fun enqueue(context: Context, docId: Long) {
      val data = Data.Builder().putLong(KEY_DOC_ID, docId).build()
      val request = OneTimeWorkRequestBuilder<OcrIndexWorker>()
        .setInputData(data)
        .build()
      WorkManager.getInstance(context).enqueue(request)
    }
  }
}
