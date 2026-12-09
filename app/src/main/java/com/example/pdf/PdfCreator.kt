package com.example.pdf

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.min

enum class PdfQuality(val label: String, val maxPageWidthPx: Int, val jpegQuality: Int) {
  LOW("Standard (Small)", 1000, 72),
  MEDIUM("Balanced", 1400, 82),
  HIGH("High", 1900, 92),
}

class PdfCreator {

  companion object {
    // Standard A4 in PostScript points (72 dpi): 595 x 842
    private const val A4_WIDTH_PT = 595
    private const val A4_HEIGHT_PT = 842
  }

  /**
   * Generates a multi-page A4 PDF (portrait or landscape automatically matched per page)
   * using Android's native [PdfDocument] API.
   */
  suspend fun createPdfFromBitmaps(
    pages: List<Bitmap>,
    outputFile: File,
    quality: PdfQuality = PdfQuality.HIGH,
  ): Result<File> = withContext(Dispatchers.IO) {
    runCatching {
      require(pages.isNotEmpty()) { "Cannot create PDF with zero pages" }
      outputFile.parentFile?.mkdirs()

      val pdfDocument = PdfDocument()
      val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

      try {
        pages.forEachIndexed { index, rawBitmap ->
          val isLandscape = rawBitmap.width > rawBitmap.height
          // Scale page canvas proportionally to quality setting while preserving A4 aspect ratio
          val scaleFactor = quality.maxPageWidthPx.toFloat() / A4_WIDTH_PT.toFloat()
          val pageWidth = if (isLandscape) (A4_HEIGHT_PT * scaleFactor).toInt() else (A4_WIDTH_PT * scaleFactor).toInt()
          val pageHeight = if (isLandscape) (A4_WIDTH_PT * scaleFactor).toInt() else (A4_HEIGHT_PT * scaleFactor).toInt()

          val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, index + 1).create()
          val page = pdfDocument.startPage(pageInfo)
          val canvas: Canvas = page.canvas
          canvas.drawColor(Color.WHITE)

          val margin = pageWidth * 0.03f
          val availW = pageWidth - margin * 2f
          val availH = pageHeight - margin * 2f

          val fitScale = min(availW / rawBitmap.width.toFloat(), availH / rawBitmap.height.toFloat())
          val drawnW = rawBitmap.width * fitScale
          val drawnH = rawBitmap.height * fitScale
          val left = (pageWidth - drawnW) / 2f
          val top = (pageHeight - drawnH) / 2f

          val destRect = RectF(left, top, left + drawnW, top + drawnH)
          val scaledBitmap = scaleBitmapForQuality(rawBitmap, drawnW.toInt().coerceAtLeast(1), drawnH.toInt().coerceAtLeast(1))
          try {
            canvas.drawBitmap(scaledBitmap, null, destRect, paint)
          } finally {
            if (scaledBitmap !== rawBitmap) {
              scaledBitmap.recycle()
            }
          }

          pdfDocument.finishPage(page)
        }

        val tempFile = File(outputFile.parentFile, "${outputFile.name}.tmp")
        FileOutputStream(tempFile).use { fos ->
          pdfDocument.writeTo(fos)
          fos.flush()
        }
        if (outputFile.exists()) outputFile.delete()
        if (!tempFile.renameTo(outputFile)) {
          tempFile.copyTo(outputFile, overwrite = true)
          tempFile.delete()
        }
        outputFile
      } finally {
        pdfDocument.close()
      }
    }
  }

  private fun scaleBitmapForQuality(src: Bitmap, targetW: Int, targetH: Int): Bitmap {
    if (src.width <= targetW && src.height <= targetH) return src
    val matrix = Matrix().apply {
      setScale(targetW.toFloat() / src.width.toFloat(), targetH.toFloat() / src.height.toFloat())
    }
    return Bitmap.createBitmap(src, 0, 0, src.width, src.height, matrix, true)
  }
}
