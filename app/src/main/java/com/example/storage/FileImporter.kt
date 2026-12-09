package com.example.storage

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.provider.OpenableColumns
import android.media.ExifInterface
import com.example.pdf.PdfViewer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

data class ImportedFileResult(
  val displayName: String,
  val filePath: String,
  val fileType: String, // "PDF" or "IMAGE"
  val thumbnailPath: String,
  val pageCount: Int,
  val fileSize: Long,
  val mimeType: String,
)

class FileImporter(
  private val context: Context,
  private val storage: DocumentStorage,
  private val pdfViewer: PdfViewer,
) {

  suspend fun importUri(uri: Uri): Result<ImportedFileResult> = withContext(Dispatchers.IO) {
    runCatching {
      val resolver = context.contentResolver
      val rawMime = resolver.getType(uri) ?: ""
      val rawName = queryDisplayName(uri) ?: "Imported_Document"
      val lowerName = rawName.lowercase()

      val isPdf = rawMime.equals("application/pdf", ignoreCase = true) || lowerName.endsWith(".pdf")
      val extension = when {
        isPdf -> "pdf"
        rawMime.contains("png") || lowerName.endsWith(".png") -> "png"
        else -> "jpg"
      }

      val destFile = storage.createUniqueDocIdFile(extension)
      resolver.openInputStream(uri)?.use { input ->
        FileOutputStream(destFile).use { output ->
          input.copyTo(output)
          output.flush()
        }
      } ?: error("Unable to read selected file")

      val thumbFile = storage.createThumbnailFile()
      val cleanTitle = rawName.substringBeforeLast('.').ifBlank { "Imported Document" }

      if (isPdf) {
        val pageCount = pdfViewer.getPageCount(destFile).coerceAtLeast(1)
        pdfViewer.generateThumbnail(destFile, thumbFile)
        ImportedFileResult(
          displayName = cleanTitle,
          filePath = destFile.absolutePath,
          fileType = "PDF",
          thumbnailPath = if (thumbFile.exists()) thumbFile.absolutePath else "",
          pageCount = pageCount,
          fileSize = destFile.length(),
          mimeType = "application/pdf",
        )
      } else {
        // Normalize EXIF orientation on imported JPEG/PNG into a crisp local file + thumbnail
        val decoded = decodeOrientedBitmap(destFile)
          ?: error("Unsupported or corrupted image file")
        try {
          storage.generateImageThumbnail(decoded, thumbFile)
          // Re-save upright JPEG if EXIF rotation was applied
          storage.saveBitmapAsJpeg(decoded, destFile, quality = 94)
        } finally {
          decoded.recycle()
        }
        ImportedFileResult(
          displayName = cleanTitle,
          filePath = destFile.absolutePath,
          fileType = "IMAGE",
          thumbnailPath = if (thumbFile.exists()) thumbFile.absolutePath else "",
          pageCount = 1,
          fileSize = destFile.length(),
          mimeType = if (extension == "png") "image/png" else "image/jpeg",
        )
      }
    }
  }

  suspend fun exportFileToUri(sourcePath: String, targetUri: Uri): Result<Unit> =
    withContext(Dispatchers.IO) {
      runCatching {
        val src = File(sourcePath)
        require(src.exists()) { "Source file no longer exists" }
        context.contentResolver.openOutputStream(targetUri)?.use { out ->
          src.inputStream().use { input ->
            input.copyTo(out)
            out.flush()
          }
        } ?: error("Unable to open destination file")
        Unit
      }
    }

  private fun queryDisplayName(uri: Uri): String? {
    return runCatching {
      context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        ?.use { cursor ->
          if (cursor.moveToFirst()) {
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0) cursor.getString(idx) else null
          } else null
        }
    }.getOrNull()
  }

  private fun decodeOrientedBitmap(file: File): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, bounds)
    val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
    var sample = 1
    while (maxDim / sample > 2400) {
      sample *= 2
    }
    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
    val bmp = BitmapFactory.decodeFile(file.absolutePath, opts) ?: return null

    val orientation = runCatching {
      ExifInterface(file.absolutePath).getAttributeInt(
        ExifInterface.TAG_ORIENTATION,
        ExifInterface.ORIENTATION_NORMAL,
      )
    }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

    val degrees = when (orientation) {
      ExifInterface.ORIENTATION_ROTATE_90 -> 90f
      ExifInterface.ORIENTATION_ROTATE_180 -> 180f
      ExifInterface.ORIENTATION_ROTATE_270 -> 270f
      else -> 0f
    }
    if (degrees == 0f) return bmp
    val matrix = Matrix().apply { postRotate(degrees) }
    val rotated = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, matrix, true)
    if (rotated !== bmp) bmp.recycle()
    return rotated
  }
}
