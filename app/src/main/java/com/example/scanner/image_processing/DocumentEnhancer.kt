package com.example.scanner.image_processing

import android.graphics.Bitmap
import org.opencv.android.Utils
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import kotlin.math.max
import kotlin.math.roundToInt

enum class EnhancementMode(val label: String) {
  ORIGINAL_COLOR("Original"),
  AUTO_ENHANCE("Auto Enhance"),
  GRAYSCALE("Grayscale"),
  BLACK_AND_WHITE("B&W"),
  DOCUMENT_TEXT("Doc Text"),
  PHOTO_MODE("Photo"),
}

class DocumentEnhancer {

  /**
   * Processes [sourceBitmap] using OpenCV according to the chosen [mode], plus optional
   * brightness (-60..+60) and contrast (0.6..1.6) adjustments.
   */
  fun enhance(
    sourceBitmap: Bitmap,
    mode: EnhancementMode,
    brightness: Float = 0f,
    contrast: Float = 1f,
  ): Bitmap {
    val rgbaMat = Mat()
    val bgrMat = Mat()
    var processedBgr: Mat? = null
    var adjustedBgr: Mat? = null
    val outRgba = Mat()

    return try {
      Utils.bitmapToMat(sourceBitmap, rgbaMat)
      Imgproc.cvtColor(rgbaMat, bgrMat, Imgproc.COLOR_RGBA2BGR)

      processedBgr = when (mode) {
        EnhancementMode.ORIGINAL_COLOR -> bgrMat.clone()
        EnhancementMode.AUTO_ENHANCE -> applyAutoEnhance(bgrMat)
        EnhancementMode.GRAYSCALE -> applyGrayscale(bgrMat)
        EnhancementMode.BLACK_AND_WHITE -> applyBlackAndWhite(bgrMat)
        EnhancementMode.DOCUMENT_TEXT -> applyDocumentText(bgrMat)
        EnhancementMode.PHOTO_MODE -> applyPhotoMode(bgrMat)
      }

      adjustedBgr = if (brightness != 0f || contrast != 1f) {
        val dst = Mat()
        processedBgr.convertTo(dst, -1, contrast.toDouble(), brightness.toDouble())
        dst
      } else {
        processedBgr
      }

      Imgproc.cvtColor(adjustedBgr, outRgba, Imgproc.COLOR_BGR2RGBA)
      val outBitmap = Bitmap.createBitmap(outRgba.cols(), outRgba.rows(), Bitmap.Config.ARGB_8888)
      Utils.matToBitmap(outRgba, outBitmap)
      outBitmap
    } finally {
      rgbaMat.release()
      bgrMat.release()
      if (adjustedBgr !== processedBgr) adjustedBgr?.release()
      processedBgr?.release()
      outRgba.release()
    }
  }

  /**
   * CLAHE in LAB color space + gentle unsharp masking + normalization.
   */
  private fun applyAutoEnhance(bgr: Mat): Mat {
    val lab = Mat()
    val channels = ArrayList<Mat>(3)
    val clahe = Imgproc.createCLAHE(2.2, Size(8.0, 8.0))
    val enhancedBgr = Mat()
    val blurred = Mat()
    val sharpened = Mat()

    return try {
      Imgproc.cvtColor(bgr, lab, Imgproc.COLOR_BGR2Lab)
      Core.split(lab, channels)
      val lChannel = channels[0]
      clahe.apply(lChannel, lChannel)
      Core.merge(channels, lab)
      Imgproc.cvtColor(lab, enhancedBgr, Imgproc.COLOR_Lab2BGR)

      Imgproc.GaussianBlur(enhancedBgr, blurred, Size(0.0, 0.0), 1.5)
      Core.addWeighted(enhancedBgr, 1.35, blurred, -0.35, 0.0, sharpened)
      Core.normalize(sharpened, sharpened, 0.0, 255.0, Core.NORM_MINMAX)
      sharpened
    } finally {
      channels.forEach { it.release() }
      lab.release()
      enhancedBgr.release()
      blurred.release()
    }
  }

  private fun applyGrayscale(bgr: Mat): Mat {
    val gray = Mat()
    val claheOut = Mat()
    val normalized = Mat()
    val resultBgr = Mat()
    val clahe = Imgproc.createCLAHE(2.0, Size(8.0, 8.0))
    return try {
      Imgproc.cvtColor(bgr, gray, Imgproc.COLOR_BGR2GRAY)
      clahe.apply(gray, claheOut)
      Core.normalize(claheOut, normalized, 0.0, 255.0, Core.NORM_MINMAX)
      Imgproc.cvtColor(normalized, resultBgr, Imgproc.COLOR_GRAY2BGR)
      resultBgr
    } finally {
      gray.release()
      claheOut.release()
      normalized.release()
    }
  }

  private fun applyBlackAndWhite(bgr: Mat): Mat {
    val gray = Mat()
    val denoised = Mat()
    val binary = Mat()
    val cleaned = Mat()
    val kernel = Imgproc.getStructuringElement(Imgproc.MORPH_RECT, Size(2.0, 2.0))
    val resultBgr = Mat()
    return try {
      Imgproc.cvtColor(bgr, gray, Imgproc.COLOR_BGR2GRAY)
      Imgproc.GaussianBlur(gray, denoised, Size(3.0, 3.0), 0.0)
      val blockSize = (max(bgr.cols(), bgr.rows()) / 40).let { if (it % 2 == 0) it + 1 else it }.coerceIn(15, 45)
      Imgproc.adaptiveThreshold(
        denoised,
        binary,
        255.0,
        Imgproc.ADAPTIVE_THRESH_GAUSSIAN_C,
        Imgproc.THRESH_BINARY,
        blockSize,
        11.0,
      )
      Imgproc.morphologyEx(binary, cleaned, Imgproc.MORPH_CLOSE, kernel)
      Imgproc.cvtColor(cleaned, resultBgr, Imgproc.COLOR_GRAY2BGR)
      resultBgr
    } finally {
      gray.release()
      denoised.release()
      binary.release()
      cleaned.release()
      kernel.release()
    }
  }

  /**
   * Removes uneven shadows and background tint via illumination division, producing a bright clean page
   * with sharp dark text.
   */
  private fun applyDocumentText(bgr: Mat): Mat {
    val gray = Mat()
    val background = Mat()
    val grayFloat = Mat()
    val bgFloat = Mat()
    val divided = Mat()
    val normGray = Mat()
    val sharpened = Mat()
    val blurred = Mat()
    val resultBgr = Mat()

    return try {
      Imgproc.cvtColor(bgr, gray, Imgproc.COLOR_BGR2GRAY)
      val bgKernel = (max(bgr.cols(), bgr.rows()) / 18).let { if (it % 2 == 0) it + 1 else it }.coerceIn(31, 101)
      Imgproc.GaussianBlur(gray, background, Size(bgKernel.toDouble(), bgKernel.toDouble()), 0.0)

      gray.convertTo(grayFloat, CvType.CV_32F)
      background.convertTo(bgFloat, CvType.CV_32F)
      Core.max(bgFloat, Scalar(1.0), bgFloat)
      Core.divide(grayFloat, bgFloat, divided, 255.0)
      divided.convertTo(normGray, CvType.CV_8UC1)

      // Stretch contrast slightly so paper background becomes clean white and ink becomes deep dark
      normGray.convertTo(normGray, -1, 1.25, -28.0)

      Imgproc.GaussianBlur(normGray, blurred, Size(0.0, 0.0), 1.0)
      Core.addWeighted(normGray, 1.4, blurred, -0.4, 0.0, sharpened)
      Imgproc.cvtColor(sharpened, resultBgr, Imgproc.COLOR_GRAY2BGR)
      resultBgr
    } finally {
      gray.release()
      background.release()
      grayFloat.release()
      bgFloat.release()
      divided.release()
      normGray.release()
      sharpened.release()
      blurred.release()
    }
  }

  private fun applyPhotoMode(bgr: Mat): Mat {
    val denoised = Mat()
    val hsv = Mat()
    val channels = ArrayList<Mat>(3)
    val resultBgr = Mat()
    return try {
      Imgproc.bilateralFilter(bgr, denoised, 5, 35.0, 35.0)
      Imgproc.cvtColor(denoised, hsv, Imgproc.COLOR_BGR2HSV)
      Core.split(hsv, channels)
      // Gentle saturation boost & slight brightness polish
      channels[1].convertTo(channels[1], -1, 1.15, 0.0)
      channels[2].convertTo(channels[2], -1, 1.06, 4.0)
      Core.merge(channels, hsv)
      Imgproc.cvtColor(hsv, resultBgr, Imgproc.COLOR_HSV2BGR)
      resultBgr
    } finally {
      denoised.release()
      hsv.release()
      channels.forEach { it.release() }
    }
  }
}
