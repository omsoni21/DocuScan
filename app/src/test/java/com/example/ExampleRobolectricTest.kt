package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppDatabase
import com.example.data.DocumentEntity
import com.example.data.FolderRepository
import com.example.storage.DocumentStorage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  private lateinit var context: Context
  private lateinit var db: AppDatabase
  private lateinit var storage: DocumentStorage
  private lateinit var folderRepo: FolderRepository

  @Before
  fun setup() {
    context = ApplicationProvider.getApplicationContext()
    db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    storage = DocumentStorage(context)
    folderRepo = FolderRepository(db.folderDao(), db.documentDao(), storage)
  }

  @After
  fun teardown() {
    db.close()
  }

  @Test
  fun `read app name string from context`() {
    val appName = context.getString(R.string.app_name)
    assertEquals("DocuScan", appName)
  }

  @Test
  fun `create folder prevents duplicates and saves document inside folder`() = runTest {
    val createdId = folderRepo.createFolder("Medical Files", null).getOrThrow()
    val duplicate = folderRepo.createFolder("medical files", null)
    assertTrue(duplicate.isFailure)

    val docId = db.documentDao().insertDocument(
      DocumentEntity(
        name = "Medical_Report",
        filePath = "/tmp/medical.pdf",
        fileType = "PDF",
        parentFolderId = createdId,
        pageCount = 2,
        ocrText = "Invoice No 12345",
      )
    )
    assertTrue(docId > 0L)

    val docsInFolder = db.documentDao().observeDocumentsInFolder(createdId).first()
    assertEquals(1, docsInFolder.size)
    assertEquals("Medical_Report", docsInFolder.first().name)

    val ocrMatches = db.documentDao().searchDocuments("12345").first()
    assertEquals(1, ocrMatches.size)
  }
}
