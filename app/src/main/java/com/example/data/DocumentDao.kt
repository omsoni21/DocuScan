package com.example.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface DocumentDao {

  @Query("SELECT * FROM documents ORDER BY modifiedAt DESC")
  fun observeAllDocuments(): Flow<List<DocumentEntity>>

  @Query("SELECT * FROM documents ORDER BY modifiedAt DESC LIMIT :limit")
  fun observeRecentDocuments(limit: Int = 10): Flow<List<DocumentEntity>>

  @Query(
    """
    SELECT * FROM documents
    WHERE (:folderId IS NULL AND parentFolderId IS NULL) OR parentFolderId = :folderId
    ORDER BY modifiedAt DESC
    """
  )
  fun observeDocumentsInFolder(folderId: Long?): Flow<List<DocumentEntity>>

  @Query("SELECT * FROM documents WHERE id = :id LIMIT 1")
  fun observeDocumentById(id: Long): Flow<DocumentEntity?>

  @Query("SELECT * FROM documents WHERE id = :id LIMIT 1")
  suspend fun getDocumentById(id: Long): DocumentEntity?

  @Query(
    """
    SELECT * FROM documents
    WHERE name LIKE '%' || :query || '%'
       OR ocrText LIKE '%' || :query || '%'
    ORDER BY modifiedAt DESC
    """
  )
  fun searchDocuments(query: String): Flow<List<DocumentEntity>>

  @Query("SELECT * FROM documents WHERE parentFolderId = :folderId")
  suspend fun getDocumentsInFolderSync(folderId: Long): List<DocumentEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertDocument(document: DocumentEntity): Long

  @Update
  suspend fun updateDocument(document: DocumentEntity)

  @Query("UPDATE documents SET name = :newName, modifiedAt = :modifiedAt WHERE id = :id")
  suspend fun renameDocument(id: Long, newName: String, modifiedAt: Long = System.currentTimeMillis())

  @Query("UPDATE documents SET parentFolderId = :targetFolderId, modifiedAt = :modifiedAt WHERE id = :id")
  suspend fun moveDocument(id: Long, targetFolderId: Long?, modifiedAt: Long = System.currentTimeMillis())

  @Query("UPDATE documents SET ocrText = :ocrText, modifiedAt = :modifiedAt WHERE id = :id")
  suspend fun updateOcrText(id: Long, ocrText: String, modifiedAt: Long = System.currentTimeMillis())

  @Delete
  suspend fun deleteDocument(document: DocumentEntity)

  @Query("DELETE FROM documents WHERE id = :id")
  suspend fun deleteDocumentById(id: Long)

  @Query("DELETE FROM documents")
  suspend fun deleteAllDocuments()
}
