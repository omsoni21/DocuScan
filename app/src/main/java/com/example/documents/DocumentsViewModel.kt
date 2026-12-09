package com.example.documents

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.DocuScanApp
import com.example.data.AppThemeMode
import com.example.data.DocumentEntity
import com.example.data.FolderEntity
import com.example.data.UserSettings
import com.example.ocr.OcrIndexWorker
import com.example.pdf.PdfQuality
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class DocumentFilter(val label: String) {
  ALL("All"),
  PDF("PDF"),
  IMAGES("Images"),
}

enum class DocumentSortOrder(val label: String) {
  DATE_DESC("Newest First"),
  NAME_ASC("Name (A–Z)"),
  SIZE_DESC("Size (Largest)"),
}

data class OcrViewState(
  val documentId: Long? = null,
  val title: String = "OCR Result",
  val text: String = "",
  val isProcessing: Boolean = false,
  val error: String? = null,
)

data class DocumentsUiMessage(
  val message: String,
  val isError: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
class DocumentsViewModel(application: Application) : AndroidViewModel(application) {

  private val app = application as DocuScanApp
  private val docRepo = app.documentRepository
  private val folderRepo = app.folderRepository
  private val storage = app.documentStorage
  private val fileImporter = app.fileImporter
  private val pdfViewer = app.pdfViewer
  private val ocrManager = app.textRecognitionManager
  private val settingsStore = app.settingsDataStore

  private val _currentFolderId = MutableStateFlow<Long?>(null)
  val currentFolderId: StateFlow<Long?> = _currentFolderId.asStateFlow()

  private val _filter = MutableStateFlow(DocumentFilter.ALL)
  val filter: StateFlow<DocumentFilter> = _filter.asStateFlow()

  private val _sortOrder = MutableStateFlow(DocumentSortOrder.DATE_DESC)
  val sortOrder: StateFlow<DocumentSortOrder> = _sortOrder.asStateFlow()

  private val _searchQuery = MutableStateFlow("")
  val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

  private val _breadcrumbs = MutableStateFlow<List<FolderEntity>>(emptyList())
  val breadcrumbs: StateFlow<List<FolderEntity>> = _breadcrumbs.asStateFlow()

  private val _storageBytes = MutableStateFlow(0L)
  val storageBytes: StateFlow<Long> = _storageBytes.asStateFlow()

  private val _ocrState = MutableStateFlow(OcrViewState())
  val ocrState: StateFlow<OcrViewState> = _ocrState.asStateFlow()

  private val _uiMessage = MutableStateFlow<DocumentsUiMessage?>(null)
  val uiMessage: StateFlow<DocumentsUiMessage?> = _uiMessage.asStateFlow()

  private val _isBusy = MutableStateFlow(false)
  val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

  val userSettings: StateFlow<UserSettings> = settingsStore.settingsFlow
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserSettings())

  val recentDocuments: StateFlow<List<DocumentEntity>> = docRepo.recentDocuments(6)
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val allDocuments: StateFlow<List<DocumentEntity>> = docRepo.allDocuments
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val allFolders: StateFlow<List<FolderEntity>> = folderRepo.allFolders
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val foldersInCurrent: StateFlow<List<FolderEntity>> = _currentFolderId
    .flatMapLatest { folderId -> folderRepo.foldersInParent(folderId) }
    .combine(_sortOrder) { folders, sort ->
      when (sort) {
        DocumentSortOrder.DATE_DESC -> folders.sortedByDescending { it.modifiedAt }
        DocumentSortOrder.NAME_ASC -> folders.sortedBy { it.name.lowercase() }
        DocumentSortOrder.SIZE_DESC -> folders.sortedBy { it.name.lowercase() }
      }
    }
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val documentsInCurrent: StateFlow<List<DocumentEntity>> = _currentFolderId
    .flatMapLatest { folderId -> docRepo.documentsInFolder(folderId) }
    .combine(_filter) { docs, filter ->
      when (filter) {
        DocumentFilter.ALL -> docs
        DocumentFilter.PDF -> docs.filter { it.fileType.equals("PDF", ignoreCase = true) }
        DocumentFilter.IMAGES -> docs.filter { !it.fileType.equals("PDF", ignoreCase = true) }
      }
    }
    .combine(_sortOrder) { docs, sort ->
      when (sort) {
        DocumentSortOrder.DATE_DESC -> docs.sortedByDescending { it.modifiedAt }
        DocumentSortOrder.NAME_ASC -> docs.sortedBy { it.name.lowercase() }
        DocumentSortOrder.SIZE_DESC -> docs.sortedByDescending { it.fileSize }
      }
    }
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val searchDocumentsResult: StateFlow<List<DocumentEntity>> = _searchQuery
    .flatMapLatest { q ->
      if (q.isBlank()) docRepo.allDocuments else docRepo.searchDocuments(q)
    }
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val searchFoldersResult: StateFlow<List<FolderEntity>> = _searchQuery
    .flatMapLatest { q ->
      if (q.isBlank()) flowOf(emptyList()) else folderRepo.searchFolders(q)
    }
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  init {
    refreshStorageStats()
  }

  fun refreshStorageStats() {
    viewModelScope.launch {
      _storageBytes.value = storage.calculateTotalStorageBytes()
    }
  }

  fun clearMessage() {
    _uiMessage.value = null
  }

  fun openFolder(folderId: Long?) {
    _currentFolderId.value = folderId
    viewModelScope.launch {
      _breadcrumbs.value = folderRepo.getBreadcrumbPath(folderId)
    }
  }

  fun navigateUpFolder(): Boolean {
    val chain = _breadcrumbs.value
    if (chain.isEmpty()) return false
    val parentId = chain.last().parentFolderId
    openFolder(parentId)
    return true
  }

  fun setFilter(filter: DocumentFilter) {
    _filter.value = filter
  }

  fun setSortOrder(order: DocumentSortOrder) {
    _sortOrder.value = order
  }

  fun setSearchQuery(query: String) {
    _searchQuery.value = query
  }

  fun createFolder(name: String, onDone: (Boolean) -> Unit = {}) {
    viewModelScope.launch {
      val result = folderRepo.createFolder(name, _currentFolderId.value)
      result.onSuccess {
        _uiMessage.value = DocumentsUiMessage("Folder \"${name.trim()}\" created")
        onDone(true)
      }.onFailure { err ->
        _uiMessage.value = DocumentsUiMessage(err.message ?: "Unable to create folder", isError = true)
        onDone(false)
      }
    }
  }

  fun renameFolder(folderId: Long, newName: String) {
    viewModelScope.launch {
      folderRepo.renameFolder(folderId, newName)
        .onSuccess {
          _breadcrumbs.value = folderRepo.getBreadcrumbPath(_currentFolderId.value)
          _uiMessage.value = DocumentsUiMessage("Folder renamed")
        }
        .onFailure { err ->
          _uiMessage.value = DocumentsUiMessage(err.message ?: "Unable to rename folder", isError = true)
        }
    }
  }

  fun moveFolder(folderId: Long, targetParentId: Long?) {
    viewModelScope.launch {
      folderRepo.moveFolder(folderId, targetParentId)
        .onSuccess {
          _breadcrumbs.value = folderRepo.getBreadcrumbPath(_currentFolderId.value)
          _uiMessage.value = DocumentsUiMessage("Folder moved")
        }
        .onFailure { err ->
          _uiMessage.value = DocumentsUiMessage(err.message ?: "Unable to move folder", isError = true)
        }
    }
  }

  fun deleteFolder(folderId: Long) {
    viewModelScope.launch {
      folderRepo.deleteFolderRecursively(folderId)
      if (_currentFolderId.value == folderId) {
        openFolder(null)
      }
      refreshStorageStats()
      _uiMessage.value = DocumentsUiMessage("Folder deleted")
    }
  }

  fun renameDocument(documentId: Long, newName: String) {
    viewModelScope.launch {
      docRepo.renameDocument(documentId, newName)
        .onSuccess { _uiMessage.value = DocumentsUiMessage("Document renamed") }
        .onFailure { err -> _uiMessage.value = DocumentsUiMessage(err.message ?: "Rename failed", isError = true) }
    }
  }

  fun moveDocument(documentId: Long, targetFolderId: Long?) {
    viewModelScope.launch {
      docRepo.moveDocument(documentId, targetFolderId)
      _uiMessage.value = DocumentsUiMessage("Document moved")
    }
  }

  fun deleteDocument(document: DocumentEntity) {
    viewModelScope.launch {
      docRepo.deleteDocument(document)
      refreshStorageStats()
      _uiMessage.value = DocumentsUiMessage("\"${document.name}\" deleted")
    }
  }

  fun importFiles(uris: List<Uri>, targetFolderId: Long? = _currentFolderId.value) {
    if (uris.isEmpty()) return
    viewModelScope.launch {
      _isBusy.value = true
      var importedCount = 0
      var lastError: String? = null
      for (uri in uris) {
        val res = fileImporter.importUri(uri)
        res.onSuccess { imported ->
          val now = System.currentTimeMillis()
          val doc = DocumentEntity(
            name = imported.displayName,
            filePath = imported.filePath,
            fileType = imported.fileType,
            parentFolderId = targetFolderId,
            createdAt = now,
            modifiedAt = now,
            pageCount = imported.pageCount,
            ocrText = "",
            thumbnailPath = imported.thumbnailPath,
            fileSize = imported.fileSize,
          )
          val id = docRepo.insertDocument(doc)
          OcrIndexWorker.enqueue(app, id)
          importedCount++
        }.onFailure { err ->
          lastError = err.message
        }
      }
      _isBusy.value = false
      refreshStorageStats()
      if (importedCount > 0) {
        _uiMessage.value = DocumentsUiMessage(
          if (importedCount == 1) "File imported successfully" else "$importedCount files imported",
        )
      } else {
        _uiMessage.value = DocumentsUiMessage(lastError ?: "Import failed", isError = true)
      }
    }
  }

  fun exportDocument(document: DocumentEntity, targetUri: Uri) {
    viewModelScope.launch {
      fileImporter.exportFileToUri(document.filePath, targetUri)
        .onSuccess {
          _uiMessage.value = DocumentsUiMessage("Exported \"${document.name}\"")
        }
        .onFailure { err ->
          _uiMessage.value = DocumentsUiMessage(err.message ?: "Export failed", isError = true)
        }
    }
  }

  fun openOcrForDocument(document: DocumentEntity) {
    if (document.ocrText.isNotBlank()) {
      _ocrState.value = OcrViewState(
        documentId = document.id,
        title = document.name,
        text = document.ocrText,
        isProcessing = false,
      )
      return
    }
    runOcrOnDocument(document, userSettings.value.ocrLanguage)
  }

  fun reRunOcrForCurrentDocument(language: com.example.data.OcrLanguage) {
    val docId = _ocrState.value.documentId ?: return
    viewModelScope.launch {
      val doc = docRepo.getDocumentById(docId) ?: return@launch
      runOcrOnDocument(doc, language)
    }
  }

  private fun runOcrOnDocument(
    document: DocumentEntity,
    language: com.example.data.OcrLanguage,
  ) {
    viewModelScope.launch {
      _ocrState.value = OcrViewState(
        documentId = document.id,
        title = document.name,
        text = "",
        isProcessing = true,
      )
      val result = ocrManager.recognizeTextFromFile(
        filePath = document.filePath,
        fileType = document.fileType,
        pdfViewer = pdfViewer,
        language = language,
      )
      result.onSuccess { output ->
        val recognized = output.fullText
        if (recognized.isNotBlank()) {
          docRepo.updateOcrText(document.id, recognized)
        }
        _ocrState.value = OcrViewState(
          documentId = document.id,
          title = document.name,
          text = recognized.ifBlank { "No readable text detected in this document." },
          isProcessing = false,
        )
      }.onFailure { err ->
        _ocrState.value = OcrViewState(
          documentId = document.id,
          title = document.name,
          text = "",
          isProcessing = false,
          error = err.message ?: "OCR recognition failed",
        )
      }
    }
  }

  fun setDirectOcrText(title: String, text: String) {
    _ocrState.value = OcrViewState(
      documentId = null,
      title = title,
      text = text.ifBlank { "No readable text detected in this document." },
      isProcessing = false,
    )
  }

  fun saveEditedOcrText(newText: String) {
    val state = _ocrState.value
    _ocrState.update { it.copy(text = newText) }
    val docId = state.documentId ?: return
    viewModelScope.launch {
      docRepo.updateOcrText(docId, newText)
      _uiMessage.value = DocumentsUiMessage("OCR text saved locally")
    }
  }

  fun updateThemeMode(mode: AppThemeMode) {
    viewModelScope.launch { settingsStore.updateThemeMode(mode) }
  }

  fun updatePdfQuality(quality: PdfQuality) {
    viewModelScope.launch { settingsStore.updatePdfQuality(quality) }
  }

  fun updateLanguage(language: String) {
    viewModelScope.launch { settingsStore.updateLanguage(language) }
  }

  fun updateProfile(name: String, subtitle: String) {
    viewModelScope.launch { settingsStore.updateProfile(name, subtitle) }
  }

  fun clearAllData() {
    viewModelScope.launch {
      withContext(Dispatchers.IO) {
        docRepo.clearAllDocuments()
        folderRepo.clearAllFolders()
        storage.clearAllLocalFiles()
      }
      _currentFolderId.value = null
      _breadcrumbs.value = emptyList()
      refreshStorageStats()
      _uiMessage.value = DocumentsUiMessage("All local documents and folders cleared")
    }
  }

  suspend fun getDocumentById(id: Long): DocumentEntity? = docRepo.getDocumentById(id)
}
