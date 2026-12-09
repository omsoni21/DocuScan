package com.example.pdf

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class PdfViewer {

  private val renderMutex = Mutex()

  suspend fun getPageCount(pdfFile: File): Int = withContext(Dispatchers.IO) {
    renderMutex.withLock {
      if (!pdfFile.exists()) return@withLock 0
      ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
        PdfRenderer(pfd).use { renderer ->
          renderer.pageCount
        }
      }
    }
  }

  suspend fun renderPage(
    pdfFile: File,
    pageIndex: Int,
    targetWidth: Int = 1080,
  ): Bitmap? = withContext(Dispatchers.IO) {
    renderMutex.withLock {
      if (!pdfFile.exists()) return@withLock null
      runCatching {
        ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
          PdfRenderer(pfd).use { renderer ->
            if (pageIndex < 0 || pageIndex >= renderer.pageCount) return@use null
            renderer.openPage(pageIndex).use { page ->
              val aspect = page.height.toFloat() / page.width.toFloat().coerceAtLeast(1f)
              val width = targetWidth.coerceIn(120, 2200)
              val height = (width * aspect).toInt().coerceAtLeast(120)
              val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
              val canvas = Canvas(bitmap)
              canvas.drawColor(Color.WHITE)
              page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
              bitmap
            }
          }
        }
      }.getOrNull()
    }
  }

  suspend fun generateThumbnail(pdfFile: File, thumbnailFile: File): Boolean = withContext(Dispatchers.IO) {
    val firstPage = renderPage(pdfFile, 0, targetWidth = 420) ?: return@withContext false
    try {
      thumbnailFile.parentFile?.mkdirs()
      FileOutputStream(thumbnailFile).use { fos ->
        firstPage.compress(Bitmap.CompressFormat.JPEG, 85, fos)
      }
      true
    } finally {
      firstPage.recycle()
    }
  }
}
