package com.example

import androidx.compose.ui.geometry.Offset
import com.example.scanner.document_detection.DocumentDetector
import com.example.scanner.document_detection.NormalizedQuad
import com.example.storage.DocumentStorage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.opencv.core.Point

class ExampleUnitTest {
  private val detector = DocumentDetector()

  @Test
  fun orderCorners_sortsClockwiseFromTopLeft_forSkewedTrapezoid() {
    val shuffled = listOf(
      Point(900.0, 1200.0), // BR
      Point(100.0, 120.0),  // TL
      Point(120.0, 1180.0), // BL
      Point(880.0, 140.0),  // TR
    )
    val ordered = detector.orderCorners(shuffled)
    assertEquals(100.0, ordered[0].x, 0.01) // TL
    assertEquals(880.0, ordered[1].x, 0.01) // TR
    assertEquals(900.0, ordered[2].x, 0.01) // BR
    assertEquals(120.0, ordered[3].x, 0.01) // BL
  }

  @Test
  fun validateQuadGeometry_acceptsPerspectiveDocumentQuad() {
    val validQuad = listOf(
      Point(110.0, 90.0),
      Point(540.0, 110.0),
      Point(570.0, 760.0),
      Point(80.0, 740.0),
    )
    assertTrue(detector.validateQuadGeometry(validQuad, frameWidth = 640, frameHeight = 850))
  }

  @Test
  fun validateQuadGeometry_rejectsTinyFrameNoiseAndConcaveShapes() {
    val tinyNoise = listOf(
      Point(200.0, 200.0),
      Point(240.0, 200.0),
      Point(240.0, 240.0),
      Point(200.0, 240.0),
    )
    assertFalse(detector.validateQuadGeometry(tinyNoise, frameWidth = 640, frameHeight = 850))

    val concave = listOf(
      Point(100.0, 100.0),
      Point(540.0, 100.0),
      Point(320.0, 320.0),
      Point(500.0, 720.0),
    )
    assertFalse(detector.validateQuadGeometry(concave, frameWidth = 640, frameHeight = 850))

    val fullBorder = listOf(
      Point(0.0, 0.0),
      Point(640.0, 0.0),
      Point(640.0, 850.0),
      Point(0.0, 850.0),
    )
    assertFalse(detector.validateQuadGeometry(fullBorder, frameWidth = 640, frameHeight = 850))
  }

  @Test
  fun smoothDetectedCorners_interpolatesSmallMovesAndSnapsLargeMoves() {
    val prev = NormalizedQuad(
      topLeft = Offset(0.1f, 0.1f),
      topRight = Offset(0.9f, 0.1f),
      bottomRight = Offset(0.9f, 0.9f),
      bottomLeft = Offset(0.1f, 0.9f),
      confidence = 0.8f,
    )
    val curr = NormalizedQuad(
      topLeft = Offset(0.2f, 0.2f),
      topRight = Offset(0.8f, 0.2f),
      bottomRight = Offset(0.8f, 0.8f),
      bottomLeft = Offset(0.2f, 0.8f),
      confidence = 0.9f,
    )
    val smoothed = detector.smoothDetectedCorners(prev, curr, alpha = 0.5f)
    assertNotNull(smoothed)
    assertEquals(0.15f, smoothed!!.topLeft.x, 0.001f)
    assertEquals(0.85f, smoothed.topRight.x, 0.001f)

    val panned = NormalizedQuad(
      topLeft = Offset(0.45f, 0.1f),
      topRight = Offset(0.95f, 0.1f),
      bottomRight = Offset(0.95f, 0.9f),
      bottomLeft = Offset(0.45f, 0.9f),
      confidence = 0.9f,
    )
    val snapped = detector.smoothDetectedCorners(prev, panned, alpha = 0.35f)
    assertNotNull(snapped)
    assertEquals(0.345f, snapped!!.topLeft.x, 0.001f)
  }

  @Test
  fun defaultInsetQuad_producesBoundedFallbackCorners() {
    val fallback = NormalizedQuad.defaultInset()
    assertEquals(0f, fallback.confidence, 0.0001f)
    assertTrue(fallback.topLeft.x in 0.01f..0.2f)
    assertTrue(fallback.bottomRight.y in 0.8f..0.99f)
  }

  @Test
  fun autoForegroundFallback_buildsValidPaddedQuadFromContentBoxes() {
    val boxes = listOf(
      org.opencv.core.Rect(90, 120, 420, 220),
      org.opencv.core.Rect(110, 380, 390, 260),
    )
    val quad = detector.buildAutoFallbackQuadFromBoxes(boxes, frameWidth = 640, frameHeight = 850)
    assertNotNull(quad)
    assertEquals(4, quad!!.size)
    assertTrue(detector.validateQuadGeometry(quad, frameWidth = 640, frameHeight = 850))
  }

  @Test
  fun clampQuadPoints_keepsRotatedBoundingCornersInsideFrame() {
    val outOfBounds = listOf(
      Point(-15.0, 20.0),
      Point(660.0, 15.0),
      Point(655.0, 870.0),
      Point(-10.0, 860.0),
    )
    val clamped = detector.clampQuadPoints(outOfBounds, frameWidth = 640, frameHeight = 850)
    assertEquals(0.0, clamped[0].x, 0.001)
    assertEquals(640.0, clamped[1].x, 0.001)
    assertEquals(850.0, clamped[2].y, 0.001)
  }

  @Test
  fun devanagariScriptAndBilingualBlockMerging_preserveHindiAndRefineEnglish() {
    assertTrue(com.example.ocr.TextRecognitionManager.containsDevanagari("दस्तावेज़ संख्या 123"))
    assertFalse(com.example.ocr.TextRecognitionManager.containsDevanagari("Invoice No. 12345"))

    val devaBlocks = listOf(
      com.example.ocr.RecognizedBlockInfo("सरकारी सूचना पत्र", left = 20, top = 20, right = 400, bottom = 80),
      com.example.ocr.RecognizedBlockInfo("Invoice No: l2345", left = 20, top = 110, right = 350, bottom = 160),
    )
    val latinBlocks = listOf(
      com.example.ocr.RecognizedBlockInfo("Garbled", left = 20, top = 20, right = 400, bottom = 80),
      com.example.ocr.RecognizedBlockInfo("Invoice No: 12345", left = 20, top = 110, right = 350, bottom = 160),
      com.example.ocr.RecognizedBlockInfo("Total: Rs. 500", left = 20, top = 200, right = 320, bottom = 250),
    )

    val merged = com.example.ocr.TextRecognitionManager.mergeBilingualBlocks(devaBlocks, latinBlocks)
    assertEquals(3, merged.size)
    assertEquals("सरकारी सूचना पत्र", merged[0])
    assertEquals("Invoice No: 12345", merged[1])
    assertEquals("Total: Rs. 500", merged[2])
  }

  @Test
  fun sanitizeAndFormatStorageHelpers_workCorrectly() {
    assertEquals("Medical_Report_2026", DocumentStorage.sanitizeFileName("Medical/Report:2026"))
    assertEquals("Document", DocumentStorage.sanitizeFileName("   "))
    assertEquals("512 B", DocumentStorage.formatBytes(512L))
    assertEquals("1.0 MB", DocumentStorage.formatBytes(1024L * 1024L))
  }
}
