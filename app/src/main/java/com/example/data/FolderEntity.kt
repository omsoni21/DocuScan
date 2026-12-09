package com.example.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
  tableName = "folders",
  indices = [
    Index("parentFolderId"),
  ],
)
data class FolderEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val name: String,
  val parentFolderId: Long? = null,
  val createdAt: Long = System.currentTimeMillis(),
  val modifiedAt: Long = System.currentTimeMillis(),
)
