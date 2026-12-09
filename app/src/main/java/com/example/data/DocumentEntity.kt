package com.example.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
  tableName = "documents",
  foreignKeys = [
    ForeignKey(
      entity = FolderEntity::class,
      parentColumns = ["id"],
      childColumns = ["parentFolderId"],
      onDelete = ForeignKey.CASCADE,
    )
  ],
  indices = [
    Index("parentFolderId"),
    Index("modifiedAt"),
    Index("fileType"),
  ],
)
data class DocumentEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val name: String,
  val filePath: String,
  val fileType: String, // "PDF" or "IMAGE"
  val parentFolderId: Long? = null,
  val createdAt: Long = System.currentTimeMillis(),
  val modifiedAt: Long = System.currentTimeMillis(),
  val pageCount: Int = 1,
  val ocrText: String = "",
  val thumbnailPath: String = "",
  val fileSize: Long = 0L,
)
