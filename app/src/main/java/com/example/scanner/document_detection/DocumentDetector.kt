package com.example.scanner.document_detection

import android.graphics.Bitmap
import android.graphics.ImageFormat
import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageProxy
import androidx.compose.ui.geometry.Offset
import org.opencv.android.Utils
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.MatOfPoint
import org.opencv.core.MatOfPoint2f
import org.opencv.core.Point
import org.opencv.core.Rect
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

import com.example.data.EdgeSensitivity

/**
 * Four document corners in normalized [0f..1f] coordinates relative to the upright frame.
 */
data class NormalizedQuad(
  val topLeft: Offset,
  val topRight: Offset,
  val bottomRight: Offset,
  val bottomLeft: Offset,
  val confidence: Float = 1f,
) {
  fun asList(): List<Offset> = listOf(topLeft, topRight, bottomRight, bottomLeft)

  companion object {
    fun defaultInset(inset: Float = 0.1f): NormalizedQuad =
      NormalizedQuad(
        topLeft = Offset(inset, inset),
        topRight = Offset(1f - inset, inset),
        bottomRight = Offset(1f - inset, 1f - inset),
        bottomLeft = Offset(inset, 1f - inset),
        confidence = 0f,
      )
  }
}

data class DetectionResult(
  val quad: NormalizedQuad?,
  val confidence: Float,
  val isStable: Boolean,
  val frameWidth: Int,
  val frameHeight: Int,
  val blurVariance: Double = 250.0,
  val isBlurry: Boolean = false,
  val meanBrightness: Double = 120.0,
  val isLowLight: Boolean = false,
  val cornerDisplacement: Float = 0f,
)

class DocumentDetector {

  private var smoothedQuad: NormalizedQuad? = null
  private var consecutiveValidFrames = 0
  private var missedFrames = 0

  fun resetStabilizer() {
    smoothedQuad = null
    consecutiveValidFrames = 0
    missedFrames = 0
  }

  /**
   * Real-time detection from a CameraX [ImageProxy].
   * Caller must close [imageProxy] in a finally block or let this function read and release cleanly.
   */
  fun detectFromImageProxy(
    imageProxy: ImageProxy,
    sensitivity: EdgeSensitivity = EdgeSensitivity.MEDIUM,
    blurDetectionEnabled: Boolean = true,
  ): DetectionResult {
    val rotation = imageProxy.imageInfo.rotationDegrees
    var bgrMat: Mat? = null
    var rotatedMat: Mat? = null
    return try {
      bgrMat = imageProxyToBgrMat(imageProxy) ?: return DetectionResult(
        quad = smoothedQuad,
        confidence = 0f,
        isStable = false,
        frameWidth = imageProxy.width,
        frameHeight = imageProxy.height,
      )
      rotatedMat = rotateMat(bgrMat, rotation)

      // Calculate lighting (mean gray intensity) and blur (Laplacian variance)
      val grayMat = Mat()
      var meanVal = 120.0
      var blurVal = 250.0
      try {
        Imgproc.cvtColor(rotatedMat, grayMat, Imgproc.COLOR_BGR2GRAY)
        meanVal = computeMedianIntensity(grayMat)
        if (blurDetectionEnabled) {
          blurVal = calculateBlurVariance(grayMat)
        }
      } finally {
        grayMat.release()
      }

      val isLowLight = meanVal < 45.0
      val isBlurry = blurDetectionEnabled && blurVal < 70.0

      val minConfThreshold = when (sensitivity) {
        EdgeSensitivity.LOW -> 0.62f
        EdgeSensitivity.MEDIUM -> 0.48f
        EdgeSensitivity.HIGH -> 0.38f
      }

      val rawResult = detectDocumentCorners(rotatedMat)
      val currentDisplacement = computeCornerDisplacement(smoothedQuad, rawResult.quad)

      if (rawResult.quad != null && rawResult.confidence >= minConfThreshold && !isBlurry) {
        missedFrames = 0
        consecutiveValidFrames++
        val stabilized = smoothDetectedCorners(smoothedQuad, rawResult.quad)
        smoothedQuad = stabilized
        val reachesStability = consecutiveValidFrames >= 3 && currentDisplacement < 0.04f
        rawResult.copy(
          quad = stabilized,
          isStable = reachesStability,
          blurVariance = blurVal,
          isBlurry = isBlurry,
          meanBrightness = meanVal,
          isLowLight = isLowLight,
          cornerDisplacement = currentDisplacement,
        )
      } else {
        missedFrames++
        if (missedFrames >= 5) {
          consecutiveValidFrames = 0
          smoothedQuad = null
        }
        rawResult.copy(
          quad = if (missedFrames < 5) smoothedQuad else null,
          isStable = false,
          blurVariance = blurVal,
          isBlurry = isBlurry,
          meanBrightness = meanVal,
          isLowLight = isLowLight,
          cornerDisplacement = currentDisplacement,
        )
      }
    } finally {
      bgrMat?.release()
      if (rotatedMat !== bgrMat) rotatedMat?.release()
    }
  }

  fun detectDocumentCornersFromBitmap(
    bitmap: Bitmap,
    allowForegroundFallback: Boolean = true,
  ): DetectionResult {
    val rgbaMat = Mat()
    val bgrMat = Mat()
    return try {
      Utils.bitmapToMat(bitmap, rgbaMat)
      Imgproc.cvtColor(rgbaMat, bgrMat, Imgproc.COLOR_RGBA2BGR)
      detectDocumentCorners(bgrMat, allowForegroundFallback = allowForegroundFallback)
    } finally {
      rgbaMat.release()
      bgrMat.release()
    }
  }

  /**
   * Multi-strategy OpenCV automatic document detection pipeline:
   * 1) Morphological close + dynamic Canny
   * 2) CLAHE local contrast enhancement + Canny (for low-contrast light surfaces)
   * 3) Otsu thresholding + morphological cleanup (for soft-shadow / high-contrast sheets)
   * 4) Adaptive threshold + Convex Hull + minAreaRect (for curled/partially occluded corners)
   * 5) Gradient-saliency foreground auto-crop fallback (for captured/imported images with faint borders)
   */
  fun detectDocumentCorners(
    bgrMat: Mat,
    allowForegroundFallback: Boolean = false,
  ): DetectionResult {
    val origW = bgrMat.cols()
    val origH = bgrMat.rows()
    if (origW <= 0 || origH <= 0) {
      return DetectionResult(null, 0f, false, 0, 0)
    }

    val targetLongEdge = 640.0
    val scale = min(1.0, targetLongEdge / max(origW, origH).toDouble())
    val procW = max(1, (origW * scale).toInt())
    val procH = max(1, (origH * scale).toInt())

    val resized = Mat()
    val gray = Mat()
    return try {
      if (scale < 1.0) {
        Imgproc.resize(bgrMat, resized, Size(procW.toDouble(), procH.toDouble()), 0.0, 0.0, Imgproc.INTER_AREA)
      } else {
        bgrMat.copyTo(resized)
      }
      Imgproc.cvtColor(resized, gray, Imgproc.COLOR_BGR2GRAY)

      // Strategy 1: Standard morphological close + dynamic Canny
      var best = detectViaCanny(gray, procW, procH, useClahe = false)

      // Strategy 2: CLAHE contrast enhancement + Canny for low-contrast backgrounds
      if (best == null || best.second < 0.55f) {
        val claheCandidate = detectViaCanny(gray, procW, procH, useClahe = true)
        if (claheCandidate != null && (best == null || claheCandidate.second > best.second)) {
          best = claheCandidate
        }
      }

      // Strategy 3: Otsu binarization fallback when Canny edges are fragmented
      if (best == null) {
        best = detectViaOtsu(gray, procW, procH)
      }

      // Strategy 4: Adaptive threshold + Convex Hull + minAreaRect fallback
      if (best == null) {
        best = detectViaAdaptiveHullAndMinAreaRect(gray, procW, procH)
      }

      // Strategy 5: Automatic foreground-saliency crop fallback (for still captures & imports)
      if (best == null && allowForegroundFallback) {
        best = detectViaForegroundAutoCrop(gray, procW, procH)
      }

      val normalized = best?.let { (pts, score) ->
        NormalizedQuad(
          topLeft = Offset((pts[0].x / procW).toFloat().coerceIn(0f, 1f), (pts[0].y / procH).toFloat().coerceIn(0f, 1f)),
          topRight = Offset((pts[1].x / procW).toFloat().coerceIn(0f, 1f), (pts[1].y / procH).toFloat().coerceIn(0f, 1f)),
          bottomRight = Offset((pts[2].x / procW).toFloat().coerceIn(0f, 1f), (pts[2].y / procH).toFloat().coerceIn(0f, 1f)),
          bottomLeft = Offset((pts[3].x / procW).toFloat().coerceIn(0f, 1f), (pts[3].y / procH).toFloat().coerceIn(0f, 1f)),
          confidence = score,
        )
      }

      DetectionResult(
        quad = normalized,
        confidence = best?.second ?: 0f,
        isStable = normalized != null,
        frameWidth = origW,
        frameHeight = origH,
      )
    } finally {
      resized.release()
      gray.release()
    }
  }

  private fun detectViaCanny(
    gray: Mat,
    procW: Int,
    procH: Int,
    useClahe: Boolean,
  ): Pair<List<Point>, Float>? {
    val prepared = Mat()
    val blurred = Mat()
    val morph = Mat()
    val edges = Mat()
    val dilated = Mat()
    val closeKernel = Imgproc.getStructuringElement(Imgproc.MORPH_RECT, Size(5.0, 5.0))
    val dilateKernel = Imgproc.getStructuringElement(Imgproc.MORPH_RECT, Size(3.0, 3.0))
    val hierarchy = Mat()
    val contours = ArrayList<MatOfPoint>()

    return try {
      if (useClahe) {
        val clahe = Imgproc.createCLAHE(2.8, Size(8.0, 8.0))
        clahe.apply(gray, prepared)
      } else {
        gray.copyTo(prepared)
      }

      Imgproc.GaussianBlur(prepared, blurred, Size(5.0, 5.0), 0.0)
      Imgproc.morphologyEx(blurred, morph, Imgproc.MORPH_CLOSE, closeKernel)

      val medianVal = computeMedianIntensity(morph)
      val lowThresh = if (useClahe) 35.0 else max(25.0, 0.66 * medianVal)
      val highThresh = if (useClahe) 115.0 else min(220.0, max(90.0, 1.33 * medianVal))

      Imgproc.Canny(morph, edges, lowThresh, highThresh)
      Imgproc.dilate(edges, dilated, dilateKernel)

      Imgproc.findContours(dilated, contours, hierarchy, Imgproc.RETR_LIST, Imgproc.CHAIN_APPROX_SIMPLE)
      findBestQuadFromContours(contours, dilated, gray, procW, procH)
    } finally {
      contours.forEach { it.release() }
      hierarchy.release()
      closeKernel.release()
      dilateKernel.release()
      prepared.release()
      blurred.release()
      morph.release()
      edges.release()
      dilated.release()
    }
  }

  private fun detectViaOtsu(
    gray: Mat,
    procW: Int,
    procH: Int,
  ): Pair<List<Point>, Float>? {
    val blurred = Mat()
    val thresh = Mat()
    val cleaned = Mat()
    val edges = Mat()
    val kernel = Imgproc.getStructuringElement(Imgproc.MORPH_RECT, Size(7.0, 7.0))
    val hierarchy = Mat()
    val contours = ArrayList<MatOfPoint>()

    return try {
      Imgproc.GaussianBlur(gray, blurred, Size(7.0, 7.0), 0.0)
      Imgproc.threshold(blurred, thresh, 0.0, 255.0, Imgproc.THRESH_BINARY or Imgproc.THRESH_OTSU)
      Imgproc.morphologyEx(thresh, cleaned, Imgproc.MORPH_CLOSE, kernel)
      Imgproc.Canny(cleaned, edges, 50.0, 150.0)
      Imgproc.findContours(cleaned, contours, hierarchy, Imgproc.RETR_EXTERNAL, Imgproc.CHAIN_APPROX_SIMPLE)
      findBestQuadFromContours(contours, edges, gray, procW, procH)
    } finally {
      contours.forEach { it.release() }
      hierarchy.release()
      kernel.release()
      blurred.release()
      thresh.release()
      cleaned.release()
      edges.release()
    }
  }

  /**
   * Automatic fallback #4: handles uneven illumination, shadows, and slightly curled/rounded corners
   * by combining adaptive thresholding, convex hull simplification, and rotated minAreaRect fitting.
   */
  private fun detectViaAdaptiveHullAndMinAreaRect(
    gray: Mat,
    procW: Int,
    procH: Int,
  ): Pair<List<Point>, Float>? {
    val blurred = Mat()
    val adaptive = Mat()
    val morphed = Mat()
    val kernel = Imgproc.getStructuringElement(Imgproc.MORPH_RECT, Size(9.0, 9.0))
    val hierarchy = Mat()
    val contours = ArrayList<MatOfPoint>()

    return try {
      Imgproc.GaussianBlur(gray, blurred, Size(5.0, 5.0), 0.0)
      Imgproc.adaptiveThreshold(
        blurred,
        adaptive,
        255.0,
        Imgproc.ADAPTIVE_THRESH_GAUSSIAN_C,
        Imgproc.THRESH_BINARY,
        25,
        8.0,
      )
      Imgproc.morphologyEx(adaptive, morphed, Imgproc.MORPH_CLOSE, kernel)
      Imgproc.findContours(morphed, contours, hierarchy, Imgproc.RETR_EXTERNAL, Imgproc.CHAIN_APPROX_SIMPLE)

      val frameArea = (procW * procH).toDouble()
      val candidates = contours
        .sortedByDescending { Imgproc.contourArea(it) }
        .take(8)

      for (contour in candidates) {
        val area = Imgproc.contourArea(contour)
        if (area < frameArea * 0.12 || area > frameArea * 0.94) continue

        val hullIndices = org.opencv.core.MatOfInt()
        val hullPoints2f = MatOfPoint2f()
        val approx2f = MatOfPoint2f()
        try {
          Imgproc.convexHull(contour, hullIndices)
          val contourPts = contour.toArray()
          val idxArr = hullIndices.toArray()
          val hullPts = idxArr.map { contourPts[it] }
          if (hullPts.size < 4) continue
          hullPoints2f.fromList(hullPts)

          val peri = Imgproc.arcLength(hullPoints2f, true)
          for (eps in doubleArrayOf(0.02, 0.035, 0.05)) {
            Imgproc.approxPolyDP(hullPoints2f, approx2f, eps * peri, true)
            val approxPts = approx2f.toList()
            if (approxPts.size == 4) {
              val ordered = orderCorners(clampQuadPoints(approxPts, procW, procH))
              if (validateQuadGeometry(ordered, procW, procH)) {
                return ordered to 0.50f
              }
            }
          }

          // If hull still has >4 vertices (e.g. rounded/curled page corners), fit rotated bounding quad
          val minRect = Imgproc.minAreaRect(hullPoints2f)
          val rectPts = Array(4) { Point() }
          minRect.points(rectPts)
          val clamped = orderCorners(clampQuadPoints(rectPts.toList(), procW, procH))
          if (validateQuadGeometry(clamped, procW, procH)) {
            return clamped to 0.48f
          }
        } finally {
          hullIndices.release()
          hullPoints2f.release()
          approx2f.release()
        }
      }
      null
    } finally {
      contours.forEach { it.release() }
      hierarchy.release()
      kernel.release()
      blurred.release()
      adaptive.release()
      morphed.release()
    }
  }

  /**
   * Automatic fallback #5 (used on still capture/import when page edges blend into background):
   * detects the dense foreground document region via Sobel gradient energy + Otsu masking and fits
   * a padded automatic crop quad around the document content.
   */
  private fun detectViaForegroundAutoCrop(
    gray: Mat,
    procW: Int,
    procH: Int,
  ): Pair<List<Point>, Float>? {
    val gradX = Mat()
    val gradY = Mat()
    val absX = Mat()
    val absY = Mat()
    val grad = Mat()
    val blurred = Mat()
    val binary = Mat()
    val closed = Mat()
    val kernel = Imgproc.getStructuringElement(Imgproc.MORPH_RECT, Size(19.0, 19.0))
    val hierarchy = Mat()
    val contours = ArrayList<MatOfPoint>()

    return try {
      Imgproc.Sobel(gray, gradX, CvType.CV_16S, 1, 0)
      Imgproc.Sobel(gray, gradY, CvType.CV_16S, 0, 1)
      Core.convertScaleAbs(gradX, absX)
      Core.convertScaleAbs(gradY, absY)
      Core.addWeighted(absX, 0.5, absY, 0.5, 0.0, grad)
      Imgproc.GaussianBlur(grad, blurred, Size(11.0, 11.0), 0.0)
      Imgproc.threshold(blurred, binary, 0.0, 255.0, Imgproc.THRESH_BINARY or Imgproc.THRESH_OTSU)
      Imgproc.morphologyEx(binary, closed, Imgproc.MORPH_CLOSE, kernel)
      Imgproc.findContours(closed, contours, hierarchy, Imgproc.RETR_EXTERNAL, Imgproc.CHAIN_APPROX_SIMPLE)

      val boxes = contours
        .filter { Imgproc.contourArea(it) > (procW * procH) * 0.004 }
        .map { Imgproc.boundingRect(it) }

      val fallback = buildAutoFallbackQuadFromBoxes(boxes, procW, procH) ?: return null
      fallback to 0.45f
    } finally {
      contours.forEach { it.release() }
      hierarchy.release()
      kernel.release()
      gradX.release()
      gradY.release()
      absX.release()
      absY.release()
      grad.release()
      blurred.release()
      binary.release()
      closed.release()
    }
  }

  fun clampQuadPoints(points: List<Point>, frameWidth: Int, frameHeight: Int): List<Point> =
    points.map { pt ->
      Point(
        pt.x.coerceIn(0.0, frameWidth.toDouble()),
        pt.y.coerceIn(0.0, frameHeight.toDouble()),
      )
    }

  fun buildAutoFallbackQuadFromBoxes(
    boxes: List<org.opencv.core.Rect>,
    frameWidth: Int,
    frameHeight: Int,
  ): List<Point>? {
    if (boxes.isEmpty() || frameWidth <= 0 || frameHeight <= 0) return null
    val minX = boxes.minOf { it.x }.toDouble()
    val minY = boxes.minOf { it.y }.toDouble()
    val maxX = boxes.maxOf { it.x + it.width }.toDouble()
    val maxY = boxes.maxOf { it.y + it.height }.toDouble()

    val padX = frameWidth * 0.035
    val padY = frameHeight * 0.035
    val left = max(0.0, minX - padX)
    val top = max(0.0, minY - padY)
    val right = min(frameWidth.toDouble(), maxX + padX)
    val bottom = min(frameHeight.toDouble(), maxY + padY)

    val quad = listOf(
      Point(left, top),
      Point(right, top),
      Point(right, bottom),
      Point(left, bottom),
    )
    return if (validateQuadGeometry(quad, frameWidth, frameHeight)) quad else null
  }

  private fun findBestQuadFromContours(
    contours: List<MatOfPoint>,
    edgeMat: Mat,
    gray: Mat,
    procW: Int,
    procH: Int,
  ): Pair<List<Point>, Float>? {
    val frameArea = (procW * procH).toDouble()
    var bestQuad: List<Point>? = null
    var bestScore = 0f

    val sortedContours = contours
      .sortedByDescending { Imgproc.contourArea(it) }
      .take(15)

    val epsilons = doubleArrayOf(0.02, 0.03, 0.04)

    for (contour in sortedContours) {
      val area = Imgproc.contourArea(contour)
      if (area < frameArea * 0.08 || area > frameArea * 0.94) continue

      val contour2f = MatOfPoint2f(*contour.toArray())
      val approx2f = MatOfPoint2f()
      try {
        val peri = Imgproc.arcLength(contour2f, true)
        for (eps in epsilons) {
          Imgproc.approxPolyDP(contour2f, approx2f, eps * peri, true)
          val approxPts = approx2f.toList()
          if (approxPts.size != 4) continue

          val ordered = orderCorners(approxPts)
          if (!validateDocumentContour(ordered, procW, procH, gray)) continue

          val confidence = calculateDetectionConfidence(ordered, frameArea, edgeMat)
          if (confidence >= MIN_CONFIDENCE && confidence > bestScore) {
            bestScore = confidence
            bestQuad = ordered
          }
          break
        }
      } finally {
        contour2f.release()
        approx2f.release()
      }
    }

    return bestQuad?.let { it to bestScore }
  }

  fun calculateBlurVariance(grayMat: Mat): Double {
    val laplacian = Mat()
    val meanVal = org.opencv.core.MatOfDouble()
    val stdDevVal = org.opencv.core.MatOfDouble()
    return try {
      Imgproc.Laplacian(grayMat, laplacian, CvType.CV_64F)
      Core.meanStdDev(laplacian, meanVal, stdDevVal)
      val stdDev = stdDevVal.get(0, 0)[0]
      stdDev * stdDev
    } catch (_: Throwable) {
      250.0
    } finally {
      laplacian.release()
      meanVal.release()
      stdDevVal.release()
    }
  }

  fun computeCornerDisplacement(prev: NormalizedQuad?, curr: NormalizedQuad?): Float {
    if (prev == null || curr == null) return 0f
    val d1 = hypot((prev.topLeft.x - curr.topLeft.x).toDouble(), (prev.topLeft.y - curr.topLeft.y).toDouble())
    val d2 = hypot((prev.topRight.x - curr.topRight.x).toDouble(), (prev.topRight.y - curr.topRight.y).toDouble())
    val d3 = hypot((prev.bottomRight.x - curr.bottomRight.x).toDouble(), (prev.bottomRight.y - curr.bottomRight.y).toDouble())
    val d4 = hypot((prev.bottomLeft.x - curr.bottomLeft.x).toDouble(), (prev.bottomLeft.y - curr.bottomLeft.y).toDouble())
    return ((d1 + d2 + d3 + d4) / 4.0).toFloat()
  }

  /**
   * Orders 4 arbitrary polygon points into [Top-Left, Top-Right, Bottom-Right, Bottom-Left].
   */
  fun orderCorners(points: List<Point>): List<Point> {
    require(points.size == 4) { "Expected 4 corners, got ${points.size}" }
    val tl = points.minBy { it.x + it.y }
    val br = points.maxBy { it.x + it.y }
    val remaining = points.filter { it !== tl && it !== br }
    val tr: Point
    val bl: Point
    if (remaining.size == 2) {
      val p0 = remaining[0]
      val p1 = remaining[1]
      if ((p0.y - p0.x) < (p1.y - p1.x)) {
        tr = p0
        bl = p1
      } else {
        tr = p1
        bl = p0
      }
    } else {
      tr = points.minBy { it.y - it.x }
      bl = points.maxBy { it.y - it.x }
    }
    return listOf(tl, tr, br, bl)
  }

  /**
   * Validates contour convexity, area, border proximity (avoids full-frame background false positives),
   * interior angles, and aspect ratio.
   */
  fun validateDocumentContour(
    orderedCorners: List<Point>,
    frameWidth: Int,
    frameHeight: Int,
    @Suppress("UNUSED_PARAMETER") grayMat: Mat,
  ): Boolean = validateQuadGeometry(orderedCorners, frameWidth, frameHeight)

  /**
   * Pure-Kotlin geometry validator (safe to run both on device and in JVM unit tests).
   */
  fun validateQuadGeometry(
    orderedCorners: List<Point>,
    frameWidth: Int,
    frameHeight: Int,
  ): Boolean {
    if (orderedCorners.size != 4 || frameWidth <= 0 || frameHeight <= 0) return false
    if (!isConvexQuad(orderedCorners)) return false

    val area = polygonArea(orderedCorners)
    val frameArea = frameWidth.toDouble() * frameHeight.toDouble()
    if (area < frameArea * 0.08 || area > frameArea * 0.94) return false

    // Reject contours that hug almost all 4 edges of the camera frame (table/wall border)
    val borderMarginX = frameWidth * 0.015
    val borderMarginY = frameHeight * 0.015
    val borderCorners = orderedCorners.count { pt ->
      pt.x <= borderMarginX || pt.x >= frameWidth - borderMarginX ||
        pt.y <= borderMarginY || pt.y >= frameHeight - borderMarginY
    }
    if (borderCorners >= 4) return false

    // Edge lengths & aspect ratio
    val topWidth = distance(orderedCorners[0], orderedCorners[1])
    val bottomWidth = distance(orderedCorners[3], orderedCorners[2])
    val leftHeight = distance(orderedCorners[0], orderedCorners[3])
    val rightHeight = distance(orderedCorners[1], orderedCorners[2])

    val minSide = min(min(topWidth, bottomWidth), min(leftHeight, rightHeight))
    if (minSide < min(frameWidth, frameHeight) * 0.14) return false

    val avgW = (topWidth + bottomWidth) / 2.0
    val avgH = (leftHeight + rightHeight) / 2.0
    val aspect = max(avgW, avgH) / max(1.0, min(avgW, avgH))
    if (aspect > 4.2) return false

    // Opposite sides should be reasonably balanced for perspective-projected rectangles
    val widthRatio = max(topWidth, bottomWidth) / max(1.0, min(topWidth, bottomWidth))
    val heightRatio = max(leftHeight, rightHeight) / max(1.0, min(leftHeight, rightHeight))
    if (widthRatio > 2.4 || heightRatio > 2.4) return false

    // Check all 4 interior angles are reasonable (45° .. 135°)
    for (i in 0 until 4) {
      val prev = orderedCorners[(i + 3) % 4]
      val curr = orderedCorners[i]
      val next = orderedCorners[(i + 1) % 4]
      val angle = interiorAngleDegrees(prev, curr, next)
      if (angle < 45.0 || angle > 135.0) return false
    }

    return true
  }

  fun isConvexQuad(pts: List<Point>): Boolean {
    if (pts.size != 4) return false
    var sign = 0
    for (i in 0 until 4) {
      val a = pts[i]
      val b = pts[(i + 1) % 4]
      val c = pts[(i + 2) % 4]
      val cross = (b.x - a.x) * (c.y - b.y) - (b.y - a.y) * (c.x - b.x)
      if (abs(cross) < 1e-6) return false
      val curSign = if (cross > 0) 1 else -1
      if (sign == 0) {
        sign = curSign
      } else if (sign != curSign) {
        return false
      }
    }
    return true
  }

  /**
   * Computes confidence [0..1] combining contour area coverage, rectangularity, and perimeter edge density.
   */
  fun calculateDetectionConfidence(
    orderedCorners: List<Point>,
    frameArea: Double,
    edgeMat: Mat,
  ): Float {
    val area = polygonArea(orderedCorners)
    val areaRatio = (area / max(1.0, frameArea)).coerceIn(0.0, 1.0)
    // Prefer documents covering 18%..80% of the frame
    val areaScore = when {
      areaRatio < 0.15 -> (areaRatio / 0.15) * 0.7
      areaRatio > 0.85 -> max(0.2, 1.0 - (areaRatio - 0.85) * 4.0)
      else -> 0.7 + ((areaRatio - 0.15) / 0.70) * 0.3
    }

    // Angle closeness to 90 degrees
    var anglePenalty = 0.0
    for (i in 0 until 4) {
      val angle = interiorAngleDegrees(
        orderedCorners[(i + 3) % 4],
        orderedCorners[i],
        orderedCorners[(i + 1) % 4],
      )
      anglePenalty += abs(90.0 - angle) / 45.0
    }
    val rectScore = (1.0 - (anglePenalty / 4.0)).coerceIn(0.0, 1.0)

    // Sample perimeter edge support from Canny dilated edge map
    val edgeSupport = samplePerimeterEdgeStrength(orderedCorners, edgeMat)

    val combined = (0.35 * areaScore + 0.35 * rectScore + 0.30 * edgeSupport)
    return combined.toFloat().coerceIn(0f, 1f)
  }

  /**
   * Smooths detected corners across frames with jump rejection so UI overlays don't jitter.
   */
  fun smoothDetectedCorners(
    previous: NormalizedQuad?,
    current: NormalizedQuad?,
    alpha: Float = 0.35f,
  ): NormalizedQuad? {
    if (current == null) return previous
    if (previous == null) return current

    val maxJump = maxOf(
      hypot((previous.topLeft.x - current.topLeft.x).toDouble(), (previous.topLeft.y - current.topLeft.y).toDouble()),
      hypot((previous.topRight.x - current.topRight.x).toDouble(), (previous.topRight.y - current.topRight.y).toDouble()),
      hypot((previous.bottomRight.x - current.bottomRight.x).toDouble(), (previous.bottomRight.y - current.bottomRight.y).toDouble()),
      hypot((previous.bottomLeft.x - current.bottomLeft.x).toDouble(), (previous.bottomLeft.y - current.bottomLeft.y).toDouble()),
    )

    // Snap immediately on genuine large relocation (e.g. moving camera to new document)
    val effectiveAlpha = if (maxJump > 0.25) 0.7f else alpha

    fun lerpOffset(a: Offset, b: Offset): Offset =
      Offset(
        x = a.x + (b.x - a.x) * effectiveAlpha,
        y = a.y + (b.y - a.y) * effectiveAlpha,
      )

    return NormalizedQuad(
      topLeft = lerpOffset(previous.topLeft, current.topLeft),
      topRight = lerpOffset(previous.topRight, current.topRight),
      bottomRight = lerpOffset(previous.bottomRight, current.bottomRight),
      bottomLeft = lerpOffset(previous.bottomLeft, current.bottomLeft),
      confidence = current.confidence,
    )
  }

  private fun samplePerimeterEdgeStrength(corners: List<Point>, edgeMat: Mat): Double {
    val rows = edgeMat.rows()
    val cols = edgeMat.cols()
    if (rows <= 0 || cols <= 0) return 0.0

    var hits = 0
    var total = 0
    val samplesPerEdge = 16
    for (i in 0 until 4) {
      val a = corners[i]
      val b = corners[(i + 1) % 4]
      for (s in 0 until samplesPerEdge) {
        val t = s.toDouble() / samplesPerEdge
        val x = (a.x + (b.x - a.x) * t).toInt().coerceIn(0, cols - 1)
        val y = (a.y + (b.y - a.y) * t).toInt().coerceIn(0, rows - 1)
        total++
        // Check a 3x3 neighborhood for an edge pixel
        var found = false
        for (dy in -1..1) {
          for (dx in -1..1) {
            val nx = (x + dx).coerceIn(0, cols - 1)
            val ny = (y + dy).coerceIn(0, rows - 1)
            val v = edgeMat.get(ny, nx)?.getOrNull(0) ?: 0.0
            if (v > 128.0) {
              found = true
              break
            }
          }
          if (found) break
        }
        if (found) hits++
      }
    }
    return if (total == 0) 0.0 else hits.toDouble() / total.toDouble()
  }

  private fun computeMedianIntensity(grayMat: Mat): Double {
    val meanScalar = Core.mean(grayMat)
    return meanScalar.`val`[0].coerceIn(30.0, 220.0)
  }

  private fun polygonArea(pts: List<Point>): Double {
    var sum = 0.0
    for (i in pts.indices) {
      val a = pts[i]
      val b = pts[(i + 1) % pts.size]
      sum += (a.x * b.y) - (b.x * a.y)
    }
    return abs(sum) / 2.0
  }

  private fun distance(a: Point, b: Point): Double = hypot(a.x - b.x, a.y - b.y)

  private fun interiorAngleDegrees(a: Point, b: Point, c: Point): Double {
    val bax = a.x - b.x
    val bay = a.y - b.y
    val bcx = c.x - b.x
    val bcy = c.y - b.y
    val magBA = sqrt(bax * bax + bay * bay)
    val magBC = sqrt(bcx * bcx + bcy * bcy)
    if (magBA < 1e-5 || magBC < 1e-5) return 0.0
    val cosTheta = ((bax * bcx + bay * bcy) / (magBA * magBC)).coerceIn(-1.0, 1.0)
    return Math.toDegrees(acos(cosTheta))
  }

  private fun rotateMat(src: Mat, rotationDegrees: Int): Mat {
    val normalized = ((rotationDegrees % 360) + 360) % 360
    if (normalized == 0) return src
    val dst = Mat()
    val code = when (normalized) {
      90 -> Core.ROTATE_90_CLOCKWISE
      180 -> Core.ROTATE_180
      270 -> Core.ROTATE_90_COUNTERCLOCKWISE
      else -> return src
    }
    Core.rotate(src, dst, code)
    return dst
  }

  @OptIn(ExperimentalGetImage::class)
  private fun imageProxyToBgrMat(imageProxy: ImageProxy): Mat? {
    val image = imageProxy.image ?: return null
    if (image.format == ImageFormat.YUV_420_888 && image.planes.size >= 3) {
      val width = image.width
      val height = image.height
      val yPlane = image.planes[0]
      val uPlane = image.planes[1]
      val vPlane = image.planes[2]

      val yBuffer = yPlane.buffer
      val uBuffer = uPlane.buffer
      val vBuffer = vPlane.buffer

      val ySize = width * height
      val uvSize = ySize / 4
      val i420 = ByteArray(ySize + uvSize * 2)

      // Copy Y plane
      val yRowStride = yPlane.rowStride
      val yPixelStride = yPlane.pixelStride
      var pos = 0
      if (yRowStride == width && yPixelStride == 1) {
        yBuffer.get(i420, 0, ySize)
        pos = ySize
      } else {
        val row = ByteArray(yRowStride)
        for (r in 0 until height) {
          yBuffer.position(r * yRowStride)
          yBuffer.get(row, 0, min(yRowStride, yBuffer.remaining()))
          for (c in 0 until width) {
            i420[pos++] = row[c * yPixelStride]
          }
        }
      }

      // Copy U & V planes into I420 planar layout
      val uvHeight = height / 2
      val uvWidth = width / 2
      val uRowStride = uPlane.rowStride
      val uPixelStride = uPlane.pixelStride
      val vRowStride = vPlane.rowStride
      val vPixelStride = vPlane.pixelStride
      var uPos = ySize
      var vPos = ySize + uvSize

      for (r in 0 until uvHeight) {
        for (c in 0 until uvWidth) {
          val uIdx = r * uRowStride + c * uPixelStride
          val vIdx = r * vRowStride + c * vPixelStride
          i420[uPos++] = uBuffer.get(uIdx)
          i420[vPos++] = vBuffer.get(vIdx)
        }
      }

      val yuvMat = Mat(height + height / 2, width, CvType.CV_8UC1)
      val bgrMat = Mat()
      return try {
        yuvMat.put(0, 0, i420)
        Imgproc.cvtColor(yuvMat, bgrMat, Imgproc.COLOR_YUV2BGR_I420)
        bgrMat
      } finally {
        yuvMat.release()
      }
    }

    // Fallback RGBA_8888 (e.g., ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
    if (imageProxy.planes.size == 1) {
      val plane = imageProxy.planes[0]
      val width = imageProxy.width
      val height = imageProxy.height
      val rgbaMat = Mat(height, width, CvType.CV_8UC4)
      val bgrMat = Mat()
      return try {
        val buf = plane.buffer
        val bytes = ByteArray(buf.remaining())
        buf.get(bytes)
        rgbaMat.put(0, 0, bytes)
        Imgproc.cvtColor(rgbaMat, bgrMat, Imgproc.COLOR_RGBA2BGR)
        bgrMat
      } finally {
        rgbaMat.release()
      }
    }

    return null
  }

  companion object {
    private const val MIN_CONFIDENCE = 0.45f
  }
}
