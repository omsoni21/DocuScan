package com.example.data

import com.example.storage.DocumentStorage
import kotlinx.coroutines.flow.Flow

class DocumentRepository(
  private val documentDao: DocumentDao,
  private val storage: DocumentStorage,
) {

  val allDocuments: Flow<List<DocumentEntity>> = documentDao.observeAllDocuments()

  fun recentDocuments(limit: Int = 10): Flow<List<DocumentEntity>> =
    documentDao.observeRecentDocuments(limit)

  fun documentsInFolder(folderId: Long?): Flow<List<DocumentEntity>> =
    documentDao.observeDocumentsInFolder(folderId)

  fun observeDocument(id: Long): Flow<DocumentEntity?> =
    documentDao.observeDocumentById(id)

  suspend fun getDocumentById(id: Long): DocumentEntity? =
    documentDao.getDocumentById(id)

  fun searchDocuments(query: String): Flow<List<DocumentEntity>> =
    documentDao.searchDocuments(query.trim())

  suspend fun insertDocument(document: DocumentEntity): Long =
    documentDao.insertDocument(document)

  suspend fun renameDocument(id: Long, newName: String): Result<Unit> = runCatching {
    val trimmed = newName.trim()
    require(trimmed.isNotEmpty()) { "Document name cannot be empty" }
    documentDao.renameDocument(id, trimmed)
  }

  suspend fun moveDocument(id: Long, targetFolderId: Long?) {
    documentDao.moveDocument(id, targetFolderId)
  }

  suspend fun updateOcrText(id: Long, ocrText: String) {
    documentDao.updateOcrText(id, ocrText)
  }

  suspend fun deleteDocument(document: DocumentEntity) {
    storage.deleteFileQuietly(document.filePath)
    storage.deleteFileQuietly(document.thumbnailPath)
    documentDao.deleteDocument(document)
  }

  suspend fun clearAllDocuments() {
    documentDao.deleteAllDocuments()
  }
}
