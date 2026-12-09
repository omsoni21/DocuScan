package com.example.storage

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

class DocumentStorage(private val context: Context) {

  val documentsDir: File
    get() = File(context.filesDir, "documents").apply { mkdirs() }

  val thumbnailsDir: File
    get() = File(context.filesDir, "thumbnails").apply { mkdirs() }

  val tempScanDir: File
    get() = File(context.filesDir, "scan_pages").apply { mkdirs() }

  fun createDocumentFile(baseName: String, extension: String): File {
    val sanitized = sanitizeFileName(baseName)
    var candidate = File(documentsDir, "$sanitized.$extension")
    var counter = 1
    while (candidate.exists()) {
      candidate = File(documentsDir, "${sanitized}_$counter.$extension")
      counter++
    }
    return candidate
  }

  fun createUniqueDocIdFile(extension: String): File {
    val id = UUID.randomUUID().toString()
    return File(documentsDir, "$id.$extension")
  }

  fun createThumbnailFile(): File {
    val id = UUID.randomUUID().toString()
    return File(thumbnailsDir, "$id.jpg")
  }

  fun createTempPageFile(prefix: String = "page"): File {
    val id = UUID.randomUUID().toString()
    return File(tempScanDir, "${prefix}_$id.jpg")
  }

  suspend fun saveBitmapAsJpeg(bitmap: Bitmap, outFile: File, quality: Int = 92): File =
    withContext(Dispatchers.IO) {
      outFile.parentFile?.mkdirs()
      FileOutputStream(outFile).use { fos ->
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, fos)
        fos.flush()
      }
      outFile
    }

  suspend fun generateImageThumbnail(bitmap: Bitmap, thumbnailFile: File): File =
    withContext(Dispatchers.IO) {
      val maxWidth = 420
      val scale = if (bitmap.width > maxWidth) maxWidth.toFloat() / bitmap.width.toFloat() else 1f
      val targetW = (bitmap.width * scale).toInt().coerceAtLeast(1)
      val targetH = (bitmap.height * scale).toInt().coerceAtLeast(1)
      val thumb = if (scale < 1f) Bitmap.createScaledBitmap(bitmap, targetW, targetH, true) else bitmap
      try {
        thumbnailFile.parentFile?.mkdirs()
        FileOutputStream(thumbnailFile).use { fos ->
          thumb.compress(Bitmap.CompressFormat.JPEG, 82, fos)
          fos.flush()
        }
        thumbnailFile
      } finally {
        if (thumb !== bitmap) thumb.recycle()
      }
    }

  suspend fun loadBitmap(filePath: String, maxEdge: Int = 2200): Bitmap? =
    withContext(Dispatchers.IO) {
      val file = File(filePath)
      if (!file.exists()) return@withContext null
      val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      BitmapFactory.decodeFile(filePath, boundsOpts)
      val maxDim = maxOf(boundsOpts.outWidth, boundsOpts.outHeight)
      var sample = 1
      while (maxDim / sample > maxEdge) {
        sample *= 2
      }
      val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
      BitmapFactory.decodeFile(filePath, decodeOpts)
    }

  fun deleteFileQuietly(path: String?) {
    if (path.isNullOrBlank()) return
    runCatching { File(path).delete() }
  }

  fun clearTempScanPages() {
    tempScanDir.listFiles()?.forEach { it.delete() }
  }

  fun clearAllLocalFiles() {
    documentsDir.deleteRecursively()
    thumbnailsDir.deleteRecursively()
    tempScanDir.deleteRecursively()
    documentsDir.mkdirs()
    thumbnailsDir.mkdirs()
    tempScanDir.mkdirs()
  }

  suspend fun calculateTotalStorageBytes(): Long = withContext(Dispatchers.IO) {
    dirSize(documentsDir) + dirSize(thumbnailsDir) + dirSize(tempScanDir)
  }

  private fun dirSize(dir: File): Long {
    if (!dir.exists()) return 0L
    return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
  }

  companion object {
    fun sanitizeFileName(raw: String): String {
      val cleaned = raw.trim().replace(Regex("[^a-zA-Z0-9._ -]"), "_").trim()
      return cleaned.ifEmpty { "Document" }
    }

    fun formatBytes(bytes: Long): String {
      if (bytes < 1024L) return "$bytes B"
      val kb = bytes / 1024.0
      if (kb < 1024.0) return String.format("%.1f KB", kb)
      val mb = kb / 1024.0
      if (mb < 1024.0) return String.format("%.1f MB", mb)
      val gb = mb / 1024.0
      return String.format("%.2f GB", gb)
    }
  }
}
