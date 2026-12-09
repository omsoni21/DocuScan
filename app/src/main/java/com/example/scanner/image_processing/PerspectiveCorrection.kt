package com.example.scanner.image_processing

import android.graphics.Bitmap
import android.graphics.Matrix
import com.example.scanner.document_detection.NormalizedQuad
import org.opencv.android.Utils
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.MatOfPoint2f
import org.opencv.core.Point
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt

class PerspectiveCorrection {

  /**
   * Performs OpenCV perspective warp and crops out surrounding background using the 4 detected
   * or user-adjusted normalized corners.
   */
  fun correctPerspective(sourceBitmap: Bitmap, normalizedCorners: NormalizedQuad): Bitmap {
    val rgbaMat = Mat()
    val bgrMat = Mat()
    var warpedBgr: Mat? = null
    val outRgba = Mat()
    return try {
      Utils.bitmapToMat(sourceBitmap, rgbaMat)
      Imgproc.cvtColor(rgbaMat, bgrMat, Imgproc.COLOR_RGBA2BGR)

      val corners = transformDocumentCorners(normalizedCorners, bgrMat.cols(), bgrMat.rows())
      warpedBgr = cropDocument(bgrMat, corners)

      Imgproc.cvtColor(warpedBgr, outRgba, Imgproc.COLOR_BGR2RGBA)
      val result = Bitmap.createBitmap(outRgba.cols(), outRgba.rows(), Bitmap.Config.ARGB_8888)
      Utils.matToBitmap(outRgba, result)
      result
    } finally {
      rgbaMat.release()
      bgrMat.release()
      warpedBgr?.release()
      outRgba.release()
    }
  }

  /**
   * Warps a BGR [Mat] to a flat rectangle defined by [corners] (TL, TR, BR, BL).
   */
  fun cropDocument(sourceMat: Mat, corners: List<Point>): Mat {
    require(corners.size == 4) { "Expected 4 corners for perspective crop" }
    val outputSize = calculateOutputDimensions(corners)
    val dstW = outputSize.width
    val dstH = outputSize.height

    val srcPts = MatOfPoint2f(corners[0], corners[1], corners[2], corners[3])
    val dstPts = MatOfPoint2f(
      Point(0.0, 0.0),
      Point(dstW - 1.0, 0.0),
      Point(dstW - 1.0, dstH - 1.0),
      Point(0.0, dstH - 1.0),
    )

    val transform = Imgproc.getPerspectiveTransform(srcPts, dstPts)
    val warped = Mat()
    return try {
      Imgproc.warpPerspective(
        sourceMat,
        warped,
        transform,
        Size(dstW, dstH),
        Imgproc.INTER_CUBIC,
        org.opencv.core.Core.BORDER_REPLICATE,
      )
      warped
    } finally {
      srcPts.release()
      dstPts.release()
      transform.release()
    }
  }

  /**
   * Computes crisp output pixel dimensions while capping the longest edge to prevent OOM.
   */
  fun calculateOutputDimensions(corners: List<Point>, maxEdgePx: Double = 2400.0): Size {
    val tl = corners[0]
    val tr = corners[1]
    val br = corners[2]
    val bl = corners[3]

    val widthTop = hypot(tr.x - tl.x, tr.y - tl.y)
    val widthBottom = hypot(br.x - bl.x, br.y - bl.y)
    val maxWidth = max(widthTop, widthBottom).coerceAtLeast(120.0)

    val heightLeft = hypot(bl.x - tl.x, bl.y - tl.y)
    val heightRight = hypot(br.x - tr.x, br.y - tr.y)
    val maxHeight = max(heightLeft, heightRight).coerceAtLeast(120.0)

    val longest = max(maxWidth, maxHeight)
    val scale = if (longest > maxEdgePx) maxEdgePx / longest else 1.0

    return Size(
      (maxWidth * scale).roundToInt().coerceAtLeast(64).toDouble(),
      (maxHeight * scale).roundToInt().coerceAtLeast(64).toDouble(),
    )
  }

  /**
   * Maps normalized [0..1] corners into pixel coordinates on a frame of [width] x [height].
   */
  fun transformDocumentCorners(
    normalizedCorners: NormalizedQuad,
    width: Int,
    height: Int,
  ): List<Point> {
    val w = width.toDouble()
    val h = height.toDouble()
    return listOf(
      Point((normalizedCorners.topLeft.x * w).coerceIn(0.0, w - 1.0), (normalizedCorners.topLeft.y * h).coerceIn(0.0, h - 1.0)),
      Point((normalizedCorners.topRight.x * w).coerceIn(0.0, w - 1.0), (normalizedCorners.topRight.y * h).coerceIn(0.0, h - 1.0)),
      Point((normalizedCorners.bottomRight.x * w).coerceIn(0.0, w - 1.0), (normalizedCorners.bottomRight.y * h).coerceIn(0.0, h - 1.0)),
      Point((normalizedCorners.bottomLeft.x * w).coerceIn(0.0, w - 1.0), (normalizedCorners.bottomLeft.y * h).coerceIn(0.0, h - 1.0)),
    )
  }

  fun rotateBitmap(bitmap: Bitmap, degrees: Int): Bitmap {
    val normalized = ((degrees % 360) + 360) % 360
    if (normalized == 0) return bitmap
    val matrix = Matrix().apply { postRotate(normalized.toFloat()) }
    return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
  }
}
