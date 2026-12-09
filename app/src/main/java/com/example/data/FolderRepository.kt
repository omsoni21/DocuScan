package com.example.data

import com.example.storage.DocumentStorage
import kotlinx.coroutines.flow.Flow

class FolderRepository(
  private val folderDao: FolderDao,
  private val documentDao: DocumentDao,
  private val storage: DocumentStorage,
) {

  val allFolders: Flow<List<FolderEntity>> = folderDao.observeAllFolders()

  fun foldersInParent(parentFolderId: Long?): Flow<List<FolderEntity>> =
    folderDao.observeFoldersInParent(parentFolderId)

  fun observeFolder(id: Long): Flow<FolderEntity?> =
    folderDao.observeFolderById(id)

  suspend fun getFolderById(id: Long): FolderEntity? =
    folderDao.getFolderById(id)

  fun searchFolders(query: String): Flow<List<FolderEntity>> =
    folderDao.searchFolders(query.trim())

  suspend fun createFolder(name: String, parentFolderId: Long?): Result<Long> = runCatching {
    val trimmed = name.trim()
    require(trimmed.isNotEmpty()) { "Folder name cannot be empty" }
    val duplicates = folderDao.countDuplicateName(trimmed, parentFolderId)
    require(duplicates == 0) { "A folder named \"$trimmed\" already exists here" }
    val now = System.currentTimeMillis()
    folderDao.insertFolder(
      FolderEntity(
        name = trimmed,
        parentFolderId = parentFolderId,
        createdAt = now,
        modifiedAt = now,
      )
    )
  }

  suspend fun renameFolder(id: Long, newName: String): Result<Unit> = runCatching {
    val trimmed = newName.trim()
    require(trimmed.isNotEmpty()) { "Folder name cannot be empty" }
    val existing = folderDao.getFolderById(id) ?: error("Folder not found")
    val duplicates = folderDao.countDuplicateName(trimmed, existing.parentFolderId, excludeId = id)
    require(duplicates == 0) { "A folder named \"$trimmed\" already exists here" }
    folderDao.renameFolder(id, trimmed)
  }

  suspend fun moveFolder(id: Long, targetParentId: Long?): Result<Unit> = runCatching {
    require(id != targetParentId) { "Cannot move a folder into itself" }
    val folder = folderDao.getFolderById(id) ?: error("Folder not found")
    if (targetParentId != null && isDescendant(candidateId = targetParentId, ancestorId = id)) {
      error("Cannot move a folder into one of its subfolders")
    }
    val duplicates = folderDao.countDuplicateName(folder.name, targetParentId, excludeId = id)
    require(duplicates == 0) { "A folder named \"${folder.name}\" already exists in destination" }
    folderDao.moveFolder(id, targetParentId)
  }

  private suspend fun isDescendant(candidateId: Long, ancestorId: Long): Boolean {
    var currentId: Long? = candidateId
    var guard = 0
    while (currentId != null && guard < 64) {
      if (currentId == ancestorId) return true
      currentId = folderDao.getFolderById(currentId)?.parentFolderId
      guard++
    }
    return false
  }

  suspend fun deleteFolderRecursively(folderId: Long) {
    // Delete files for all documents inside this folder and its descendants before deleting rows
    val children = folderDao.getChildFoldersSync(folderId)
    for (child in children) {
      deleteFolderRecursively(child.id)
    }
    val docs = documentDao.getDocumentsInFolderSync(folderId)
    for (doc in docs) {
      storage.deleteFileQuietly(doc.filePath)
      storage.deleteFileQuietly(doc.thumbnailPath)
      documentDao.deleteDocument(doc)
    }
    folderDao.deleteFolderById(folderId)
  }

  suspend fun getBreadcrumbPath(folderId: Long?): List<FolderEntity> {
    val chain = mutableListOf<FolderEntity>()
    var currentId = folderId
    var guard = 0
    while (currentId != null && guard < 32) {
      val folder = folderDao.getFolderById(currentId) ?: break
      chain.add(folder)
      currentId = folder.parentFolderId
      guard++
    }
    return chain.reversed()
  }

  suspend fun clearAllFolders() {
    folderDao.deleteAllFolders()
  }
}
