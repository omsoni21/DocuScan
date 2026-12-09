package com.example.ocr

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import com.example.data.OcrLanguage
import com.example.pdf.PdfViewer
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.max
import kotlin.math.min

data class OcrOutput(
  val fullText: String,
  val blocks: List<String>,
  val pageCount: Int,
)

data class RecognizedBlockInfo(
  val text: String,
  val left: Int,
  val top: Int,
  val right: Int,
  val bottom: Int,
) {
  val width: Int get() = max(0, right - left)
  val height: Int get() = max(0, bottom - top)
  val area: Int get() = width * height
}

class TextRecognitionManager {

  private val latinRecognizer: TextRecognizer by lazy {
    TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
  }

  // ML Kit Devanagari recognizer handles Hindi, Marathi, Nepali, Sanskrit & embedded Latin text
  private val devanagariRecognizer: TextRecognizer by lazy {
    TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build())
  }

  suspend fun recognizeTextFromBitmap(
    bitmap: Bitmap,
    language: OcrLanguage = OcrLanguage.ENGLISH_HINDI,
  ): Result<OcrOutput> = withContext(Dispatchers.Default) {
    runCatching {
      val (prepared, ownsBitmap) = ensureOcrSafeBitmap(bitmap)
      try {
        val (fullText, blocks) = recognizeSingleBitmap(prepared, language)
        OcrOutput(
          fullText = fullText,
          blocks = blocks,
          pageCount = 1,
        )
      } finally {
        if (ownsBitmap && !prepared.isRecycled) prepared.recycle()
      }
    }
  }

  suspend fun recognizeTextFromBitmaps(
    bitmaps: List<Bitmap>,
    language: OcrLanguage = OcrLanguage.ENGLISH_HINDI,
  ): Result<OcrOutput> = withContext(Dispatchers.Default) {
    runCatching {
      val pageTexts = mutableListOf<String>()
      val allBlocks = mutableListOf<String>()
      bitmaps.forEachIndexed { index, bitmap ->
        val (prepared, ownsBitmap) = ensureOcrSafeBitmap(bitmap)
        try {
          val (cleaned, blocks) = recognizeSingleBitmap(prepared, language)
          if (cleaned.isNotEmpty()) {
            if (bitmaps.size > 1) {
              pageTexts.add("--- Page ${index + 1} ---\n$cleaned")
            } else {
              pageTexts.add(cleaned)
            }
            allBlocks.addAll(blocks)
          }
        } finally {
          if (ownsBitmap && !prepared.isRecycled) prepared.recycle()
        }
      }
      OcrOutput(
        fullText = pageTexts.joinToString("\n\n"),
        blocks = allBlocks,
        pageCount = bitmaps.size,
      )
    }
  }

  suspend fun recognizeTextFromFile(
    filePath: String,
    fileType: String,
    pdfViewer: PdfViewer,
    language: OcrLanguage = OcrLanguage.ENGLISH_HINDI,
  ): Result<OcrOutput> = withContext(Dispatchers.IO) {
    runCatching {
      val file = File(filePath)
      require(file.exists()) { "Document file not found" }

      if (fileType.equals("PDF", ignoreCase = true)) {
        val pageCount = pdfViewer.getPageCount(file).coerceAtLeast(1)
        val pageTexts = mutableListOf<String>()
        val allBlocks = mutableListOf<String>()
        val maxPagesToScan = pageCount.coerceAtMost(25)
        for (i in 0 until maxPagesToScan) {
          val rendered = pdfViewer.renderPage(file, i, targetWidth = 1400) ?: continue
          try {
            val (text, blocks) = recognizeSingleBitmap(rendered, language)
            if (text.isNotEmpty()) {
              if (pageCount > 1) {
                pageTexts.add("--- Page ${i + 1} ---\n$text")
              } else {
                pageTexts.add(text)
              }
              allBlocks.addAll(blocks)
            }
          } finally {
            if (!rendered.isRecycled) rendered.recycle()
          }
        }
        OcrOutput(
          fullText = pageTexts.joinToString("\n\n"),
          blocks = allBlocks,
          pageCount = pageCount,
        )
      } else {
        val bitmap = decodeUprightBitmap(file, maxEdge = 2200)
          ?: error("Unable to decode image file")
        val (prepared, ownsBitmap) = ensureOcrSafeBitmap(bitmap)
        try {
          val (text, blocks) = recognizeSingleBitmap(prepared, language)
          OcrOutput(
            fullText = text,
            blocks = blocks,
            pageCount = 1,
          )
        } finally {
          if (ownsBitmap && !prepared.isRecycled) prepared.recycle()
          if (!bitmap.isRecycled) bitmap.recycle()
        }
      }
    }
  }

  fun close() {
    runCatching { latinRecognizer.close() }
    runCatching { devanagariRecognizer.close() }
  }

  private suspend fun recognizeSingleBitmap(
    bitmap: Bitmap,
    language: OcrLanguage,
  ): Pair<String, List<String>> {
    val image = InputImage.fromBitmap(bitmap, 0)
    return when (language) {
      OcrLanguage.ENGLISH -> {
        val text = processInputImage(image, latinRecognizer)
        val blocks = text.toBlockInfos().map { it.text }
        text.text.trim() to blocks
      }

      OcrLanguage.HINDI -> {
        val text = processInputImage(image, devanagariRecognizer)
        val blocks = text.toBlockInfos().map { it.text }
        text.text.trim() to blocks
      }

      OcrLanguage.ENGLISH_HINDI -> coroutineScope {
        val devaDeferred = async { processInputImage(image, devanagariRecognizer) }
        val latinDeferred = async { processInputImage(image, latinRecognizer) }

        val devaResult = runCatching { devaDeferred.await() }.getOrNull()
        val latinResult = runCatching { latinDeferred.await() }.getOrNull()

        if (devaResult == null && latinResult == null) {
          error("Failed to run bilingual Hindi and English OCR")
        }

        val devaBlocks = devaResult?.toBlockInfos().orEmpty()
        val latinBlocks = latinResult?.toBlockInfos().orEmpty()
        val mergedBlocks = mergeBilingualBlocks(devaBlocks, latinBlocks)
        val combinedText = if (mergedBlocks.isNotEmpty()) {
          mergedBlocks.joinToString("\n\n")
        } else {
          devaResult?.text?.trim().orEmpty().ifBlank { latinResult?.text?.trim().orEmpty() }
        }
        combinedText to mergedBlocks
      }
    }
  }

  private fun Text.toBlockInfos(): List<RecognizedBlockInfo> =
    textBlocks.mapNotNull { block ->
      val cleaned = block.text.trim()
      if (cleaned.isEmpty()) return@mapNotNull null
      val box = block.boundingBox
      RecognizedBlockInfo(
        text = cleaned,
        left = box?.left ?: 0,
        top = box?.top ?: 0,
        right = box?.right ?: 0,
        bottom = box?.bottom ?: 0,
      )
    }

  private fun ensureOcrSafeBitmap(bitmap: Bitmap): Pair<Bitmap, Boolean> {
    val w = bitmap.width
    val h = bitmap.height
    val maxEdge = 2200
    val minEdge = 32

    val needsDownscale = max(w, h) > maxEdge
    val needsUpscale = min(w, h) < minEdge
    val needsConfig = bitmap.config != Bitmap.Config.ARGB_8888

    if (!needsDownscale && !needsUpscale && !needsConfig) {
      return bitmap to false
    }

    val scale = when {
      needsUpscale -> minEdge.toFloat() / max(1, min(w, h)).toFloat()
      needsDownscale -> maxEdge.toFloat() / max(w, h).toFloat()
      else -> 1f
    }
    val targetW = max(minEdge, (w * scale).toInt())
    val targetH = max(minEdge, (h * scale).toInt())

    val resized = Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    if (resized.config == Bitmap.Config.ARGB_8888) {
      return resized to true
    }
    val argb = resized.copy(Bitmap.Config.ARGB_8888, false)
    if (resized !== bitmap && !resized.isRecycled) resized.recycle()
    return argb to true
  }

  private fun decodeUprightBitmap(file: File, maxEdge: Int): Bitmap? {
    val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, boundsOpts)
    val srcW = boundsOpts.outWidth
    val srcH = boundsOpts.outHeight
    if (srcW <= 0 || srcH <= 0) return null

    var sampleSize = 1
    while (max(srcW, srcH) / sampleSize > maxEdge * 2) {
      sampleSize *= 2
    }
    val decodeOpts = BitmapFactory.Options().apply {
      inSampleSize = sampleSize
      inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    val decoded = BitmapFactory.decodeFile(file.absolutePath, decodeOpts) ?: return null
    val rotationDegrees = readExifRotationDegrees(file)
    if (rotationDegrees == 0) return decoded

    val matrix = Matrix().apply { postRotate(rotationDegrees.toFloat()) }
    val rotated = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
    if (rotated !== decoded && !decoded.isRecycled) decoded.recycle()
    return rotated
  }

  private fun readExifRotationDegrees(file: File): Int =
    runCatching {
      when (
        ExifInterface(file.absolutePath).getAttributeInt(
          ExifInterface.TAG_ORIENTATION,
          ExifInterface.ORIENTATION_NORMAL,
        )
      ) {
        ExifInterface.ORIENTATION_ROTATE_90 -> 90
        ExifInterface.ORIENTATION_ROTATE_180 -> 180
        ExifInterface.ORIENTATION_ROTATE_270 -> 270
        else -> 0
      }
    }.getOrDefault(0)

  private suspend fun processInputImage(
    image: InputImage,
    recognizer: TextRecognizer,
  ): Text =
    suspendCancellableCoroutine { cont ->
      recognizer.process(image)
        .addOnSuccessListener { result ->
          if (cont.isActive) cont.resume(result)
        }
        .addOnFailureListener { ex ->
          if (cont.isActive) cont.resumeWithException(ex)
        }
    }

  companion object {
    /**
     * Checks whether [text] contains any Devanagari Unicode code points (Hindi, Marathi, Nepali, Sanskrit).
     */
    fun containsDevanagari(text: String): Boolean =
      text.any { ch ->
        val code = ch.code
        code in 0x0900..0x097F || code in 0xA8E0..0xA8FF || code in 0x1CD0..0x1CFF
      }

    /**
     * Merges Devanagari and Latin OCR results for bilingual Hindi + English documents:
     * - Blocks containing Devanagari script retain Devanagari recognizer output.
     * - Pure-English/numeric blocks prefer the overlapping Latin recognizer output when available.
     * - Unmatched Latin-only blocks (e.g. English tables missed by Devanagari) are included.
     * - Output preserves top-to-bottom, left-to-right reading order.
     */
    fun mergeBilingualBlocks(
      devanagariBlocks: List<RecognizedBlockInfo>,
      latinBlocks: List<RecognizedBlockInfo>,
    ): List<String> {
      if (devanagariBlocks.isEmpty()) return sortReadingOrder(latinBlocks).map { it.text }
      if (latinBlocks.isEmpty()) return sortReadingOrder(devanagariBlocks).map { it.text }

      // Pure English document scanned under English + Hindi mode: use sharper Latin blocks directly
      val hasAnyDevanagari = devanagariBlocks.any { containsDevanagari(it.text) }
      if (!hasAnyDevanagari && latinBlocks.sumOf { it.text.length } >= devanagariBlocks.sumOf { it.text.length } * 0.85) {
        return sortReadingOrder(latinBlocks).map { it.text }
      }

      val usedLatinIndices = mutableSetOf<Int>()
      val merged = mutableListOf<RecognizedBlockInfo>()

      for (dBlock in devanagariBlocks) {
        val overlappingIdx = findBestOverlappingIndex(dBlock, latinBlocks, minOverlap = 0.35f)
        if (containsDevanagari(dBlock.text)) {
          if (overlappingIdx != null) usedLatinIndices.add(overlappingIdx)
          merged.add(dBlock)
        } else if (overlappingIdx != null) {
          usedLatinIndices.add(overlappingIdx)
          merged.add(latinBlocks[overlappingIdx])
        } else {
          merged.add(dBlock)
        }
      }

      latinBlocks.forEachIndexed { idx, lBlock ->
        if (idx !in usedLatinIndices) {
          val coveredByDeva = devanagariBlocks.any { overlapRatio(lBlock, it) >= 0.35f }
          if (!coveredByDeva) {
            merged.add(lBlock)
          }
        }
      }

      return sortReadingOrder(merged).map { it.text }
    }

    private fun sortReadingOrder(blocks: List<RecognizedBlockInfo>): List<RecognizedBlockInfo> =
      blocks.sortedWith(
        compareBy<RecognizedBlockInfo> { it.top / 24 }
          .thenBy { it.left },
      )

    private fun findBestOverlappingIndex(
      target: RecognizedBlockInfo,
      candidates: List<RecognizedBlockInfo>,
      minOverlap: Float,
    ): Int? {
      var bestIdx: Int? = null
      var bestScore = minOverlap
      candidates.forEachIndexed { idx, candidate ->
        val score = overlapRatio(target, candidate)
        if (score >= bestScore) {
          bestScore = score
          bestIdx = idx
        }
      }
      return bestIdx
    }

    fun overlapRatio(a: RecognizedBlockInfo, b: RecognizedBlockInfo): Float {
      val interLeft = max(a.left, b.left)
      val interTop = max(a.top, b.top)
      val interRight = min(a.right, b.right)
      val interBottom = min(a.bottom, b.bottom)
      if (interRight <= interLeft || interBottom <= interTop) return 0f

      val interArea = (interRight - interLeft) * (interBottom - interTop)
      val minArea = min(a.area, b.area).coerceAtLeast(1)
      return interArea.toFloat() / minArea.toFloat()
    }
  }
}
