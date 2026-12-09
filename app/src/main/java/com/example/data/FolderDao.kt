package com.example.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface FolderDao {

  @Query("SELECT * FROM folders ORDER BY name COLLATE NOCASE ASC")
  fun observeAllFolders(): Flow<List<FolderEntity>>

  @Query(
    """
    SELECT * FROM folders
    WHERE (:parentFolderId IS NULL AND parentFolderId IS NULL) OR parentFolderId = :parentFolderId
    ORDER BY name COLLATE NOCASE ASC
    """
  )
  fun observeFoldersInParent(parentFolderId: Long?): Flow<List<FolderEntity>>

  @Query("SELECT * FROM folders WHERE id = :id LIMIT 1")
  suspend fun getFolderById(id: Long): FolderEntity?

  @Query("SELECT * FROM folders WHERE id = :id LIMIT 1")
  fun observeFolderById(id: Long): Flow<FolderEntity?>

  @Query(
    """
    SELECT COUNT(*) FROM folders
    WHERE LOWER(TRIM(name)) = LOWER(TRIM(:name))
      AND ((:parentFolderId IS NULL AND parentFolderId IS NULL) OR parentFolderId = :parentFolderId)
      AND id != :excludeId
    """
  )
  suspend fun countDuplicateName(
    name: String,
    parentFolderId: Long?,
    excludeId: Long = -1L,
  ): Int

  @Query("SELECT * FROM folders WHERE parentFolderId = :parentId")
  suspend fun getChildFoldersSync(parentId: Long): List<FolderEntity>

  @Query("SELECT * FROM folders WHERE name LIKE '%' || :query || '%' ORDER BY name COLLATE NOCASE ASC")
  fun searchFolders(query: String): Flow<List<FolderEntity>>

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insertFolder(folder: FolderEntity): Long

  @Update
  suspend fun updateFolder(folder: FolderEntity)

  @Query("UPDATE folders SET name = :newName, modifiedAt = :modifiedAt WHERE id = :id")
  suspend fun renameFolder(id: Long, newName: String, modifiedAt: Long = System.currentTimeMillis())

  @Query("UPDATE folders SET parentFolderId = :targetParentId, modifiedAt = :modifiedAt WHERE id = :id")
  suspend fun moveFolder(id: Long, targetParentId: Long?, modifiedAt: Long = System.currentTimeMillis())

  @Delete
  suspend fun deleteFolder(folder: FolderEntity)

  @Query("DELETE FROM folders WHERE id = :id")
  suspend fun deleteFolderById(id: Long)

  @Query("DELETE FROM folders")
  suspend fun deleteAllFolders()
}
