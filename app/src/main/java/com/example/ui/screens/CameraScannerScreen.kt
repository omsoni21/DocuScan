package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.provider.Settings
import android.util.Size
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FlashAuto
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.MotionPhotosOff
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Scanner
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.material3.ExperimentalMaterial3Api
import com.example.DocuScanApp
import com.example.R
import com.example.data.CameraSettings
import com.example.data.FlashMode
import com.example.scanner.ScannerUiState
import com.example.scanner.document_detection.NormalizedQuad
import com.example.ui.theme.DocuBlue
import com.example.ui.theme.DocuBlueOutline
import com.example.ui.theme.ScannerBg
import com.example.ui.theme.ScannerPanel
import java.util.concurrent.Executors
import kotlin.math.max

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CameraScannerScreen(
  uiState: ScannerUiState,
  onDetectionResult: (com.example.scanner.document_detection.DetectionResult, () -> Unit) -> Unit,
  onToggleFlash: () -> Unit,
  onToggleAutoCapture: () -> Unit,
  onToggleCameraLens: () -> Unit,
  onUpdateCameraSettings: (CameraSettings) -> Unit,
  onToggleSettingsBottomSheet: (Boolean) -> Unit,
  onPhotoCaptured: (Bitmap, NormalizedQuad?) -> Unit,
  onImportFromGallery: (Uri) -> Unit,
  onClose: () -> Unit,
) {
  BackHandler(onBack = onClose)

  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val app = context.applicationContext as DocuScanApp
  val detector = app.documentDetector

  var hasCameraPermission by remember {
    mutableStateOf(
      ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
        PackageManager.PERMISSION_GRANTED
    )
  }
  var permissionRequestedOnce by remember { mutableStateOf(false) }

  val permissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
  ) { granted ->
    hasCameraPermission = granted
    permissionRequestedOnce = true
  }

  val galleryPicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
  ) { uri ->
    uri?.let(onImportFromGallery)
  }

  LaunchedEffect(Unit) {
    if (!hasCameraPermission) {
      permissionLauncher.launch(Manifest.permission.CAMERA)
    }
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(ScannerBg),
  ) {
    if (!hasCameraPermission) {
      CameraPermissionFallback(
        canShowOpenSettings = permissionRequestedOnce,
        onGrantClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
        onOpenSettings = {
          val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
          }
          context.startActivity(intent)
        },
        onImportImage = {
          galleryPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        },
        onClose = onClose,
      )
      return@Box
    }

    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    val mainExecutor = remember { ContextCompat.getMainExecutor(context) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var camera by remember { mutableStateOf<Camera?>(null) }
    var analyzedFrameSize by remember { mutableStateOf(IntSize(480, 640)) }
    var isCapturing by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
      onDispose {
        analysisExecutor.shutdown()
      }
    }

    val previewView = remember {
      PreviewView(context).apply {
        scaleType = PreviewView.ScaleType.FILL_CENTER
        implementationMode = PreviewView.ImplementationMode.COMPATIBLE
      }
    }

    fun triggerCapture() {
      val capture = imageCapture ?: return
      if (isCapturing || uiState.isProcessing) return
      isCapturing = true
      val snapshotQuad = uiState.detectedQuad
      capture.takePicture(
        mainExecutor,
        object : ImageCapture.OnImageCapturedCallback() {
          override fun onCaptureSuccess(image: ImageProxy) {
            try {
              val bitmap = imageProxyToUprightBitmap(image)
              if (bitmap != null) {
                onPhotoCaptured(bitmap, snapshotQuad)
              }
            } finally {
              image.close()
              isCapturing = false
            }
          }

          override fun onError(exception: ImageCaptureException) {
            isCapturing = false
          }
        },
      )
    }

    LaunchedEffect(hasCameraPermission, uiState.useFrontCamera) {
      val providerFuture = ProcessCameraProvider.getInstance(context)
      providerFuture.addListener(
        {
          val cameraProvider = providerFuture.get()
          val preview = Preview.Builder().build().also {
            it.surfaceProvider = previewView.surfaceProvider
          }

          val capture = ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
            .build()
          imageCapture = capture

          val analysisResolution = ResolutionSelector.Builder()
            .setResolutionStrategy(
              ResolutionStrategy(Size(720, 960), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER)
            )
            .build()

          val analysis = ImageAnalysis.Builder()
            .setResolutionSelector(analysisResolution)
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .build()

          analysis.setAnalyzer(analysisExecutor) { imageProxy ->
            try {
              val result = detector.detectFromImageProxy(
                imageProxy = imageProxy,
                sensitivity = uiState.cameraSettings.edgeSensitivity,
                blurDetectionEnabled = uiState.cameraSettings.blurDetectionEnabled,
              )
              val uprightW = if (imageProxy.imageInfo.rotationDegrees % 180 != 0) imageProxy.height else imageProxy.width
              val uprightH = if (imageProxy.imageInfo.rotationDegrees % 180 != 0) imageProxy.width else imageProxy.height
              mainExecutor.execute {
                analyzedFrameSize = IntSize(uprightW.coerceAtLeast(1), uprightH.coerceAtLeast(1))
                onDetectionResult(result) { triggerCapture() }
              }
            } finally {
              imageProxy.close()
            }
          }

          val cameraSelector = if (uiState.useFrontCamera) {
            CameraSelector.DEFAULT_FRONT_CAMERA
          } else {
            CameraSelector.DEFAULT_BACK_CAMERA
          }

          runCatching {
            cameraProvider.unbindAll()
            camera = cameraProvider.bindToLifecycle(
              lifecycleOwner,
              cameraSelector,
              preview,
              capture,
              analysis,
            )
          }
        },
        mainExecutor,
      )
    }

    LaunchedEffect(uiState.flashEnabled, camera, uiState.cameraSettings.flashMode) {
      val enableTorch = uiState.cameraSettings.flashMode == FlashMode.ON ||
        (uiState.cameraSettings.flashMode == FlashMode.AUTO && uiState.isLowLight)
      camera?.cameraControl?.enableTorch(enableTorch)
    }

    // Live CameraX Preview
    AndroidView(
      factory = { previewView },
      modifier = Modifier.fillMaxSize(),
    )

    // Optional Grid Lines Overlay (3x3 rule of thirds)
    if (uiState.cameraSettings.gridLinesEnabled) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val gridColor = Color.White.copy(alpha = 0.22f)
        val strokeWidth = 1.dp.toPx()

        drawLine(gridColor, Offset(w / 3f, 0f), Offset(w / 3f, h), strokeWidth = strokeWidth)
        drawLine(gridColor, Offset(w * 2f / 3f, 0f), Offset(w * 2f / 3f, h), strokeWidth = strokeWidth)
        drawLine(gridColor, Offset(0f, h / 3f), Offset(w, h / 3f), strokeWidth = strokeWidth)
        drawLine(gridColor, Offset(0f, h * 2f / 3f), Offset(w, h * 2f / 3f), strokeWidth = strokeWidth)
      }
    }

    // Real-time OpenCV Detected Document Bounding Overlay & Corner Indicators
    if (uiState.cameraSettings.autoEdgeDetectionEnabled) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        val quad = uiState.detectedQuad ?: return@Canvas
        val frameW = analyzedFrameSize.width.toFloat().coerceAtLeast(1f)
        val frameH = analyzedFrameSize.height.toFloat().coerceAtLeast(1f)
        val scale = max(size.width / frameW, size.height / frameH)
        val drawnW = frameW * scale
        val drawnH = frameH * scale
        val offsetX = (size.width - drawnW) / 2f
        val offsetY = (size.height - drawnH) / 2f

        fun mapPt(norm: Offset): Offset =
          Offset(
            x = offsetX + norm.x * drawnW,
            y = offsetY + norm.y * drawnH,
          )

        val tl = mapPt(quad.topLeft)
        val tr = mapPt(quad.topRight)
        val br = mapPt(quad.bottomRight)
        val bl = mapPt(quad.bottomLeft)

        val path = Path().apply {
          moveTo(tl.x, tl.y)
          lineTo(tr.x, tr.y)
          lineTo(br.x, br.y)
          lineTo(bl.x, bl.y)
          close()
        }

        val outlineColor = when {
          uiState.isDetectionStable -> Color(0xFF4CAF50)
          uiState.detectedQuad != null -> Color(0xFFFFC107)
          else -> DocuBlueOutline
        }

        drawPath(
          path = path,
          color = outlineColor.copy(alpha = 0.16f),
        )
        drawPath(
          path = path,
          color = outlineColor,
          style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )

        listOf(tl, tr, br, bl).forEach { corner ->
          drawCircle(
            color = Color.White,
            radius = 9.dp.toPx(),
            center = corner,
          )
          drawCircle(
            color = outlineColor,
            radius = 9.dp.toPx(),
            center = corner,
            style = Stroke(width = 3.dp.toPx()),
          )
        }
      }
    }

    // Countdown Badge Display
    if (uiState.isCountdownActive && uiState.countdownSeconds != null) {
      Surface(
        shape = CircleShape,
        color = Color(0xFF4CAF50),
        modifier = Modifier
          .align(Alignment.TopCenter)
          .padding(top = 90.dp)
          .size(68.dp),
        shadowElevation = 8.dp,
      ) {
        Box(contentAlignment = Alignment.Center) {
          Text(
            text = "${uiState.countdownSeconds}",
            color = Color.White,
            fontSize = 34.sp,
            fontWeight = FontWeight.ExtraBold,
          )
        }
      }
    }

    // Quality and Warning Badges
    Column(
      modifier = Modifier
        .align(Alignment.TopCenter)
        .padding(top = 165.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      if (uiState.isLowLight) {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = Color(0xFFFF9800).copy(alpha = 0.9f),
          modifier = Modifier.padding(bottom = 6.dp),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(Icons.Filled.WbSunny, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Low light • Flash recommended", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
          }
        }
      }

      if (uiState.isBlurry && uiState.cameraSettings.blurDetectionEnabled) {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = Color(0xFFE53935).copy(alpha = 0.9f),
          modifier = Modifier.padding(bottom = 6.dp),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(Icons.Filled.MotionPhotosOff, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Blurry frame • Hold steady", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
          }
        }
      }

      if (uiState.cameraSettings.imageQualityIndicatorEnabled && uiState.detectedQuad != null) {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = Color.Black.copy(alpha = 0.6f),
        ) {
          val conf = (uiState.detectionConfidence * 100).toInt()
          Text(
            text = "Quality: ${if (conf > 75) "Excellent" else "Good"} ($conf%)",
            color = Color.White.copy(alpha = 0.9f),
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
          )
        }
      }
    }

    // Top Bar: Close (X), Page Counter, Flash (⚡), Settings (⚙️)
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .statusBarsPadding()
        .padding(horizontal = 16.dp, vertical = 12.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(
        onClick = onClose,
        modifier = Modifier
          .size(44.dp)
          .testTag("scanner_close_button"),
      ) {
        Icon(
          imageVector = Icons.Filled.Close,
          contentDescription = "Close scanner",
          tint = Color.White,
          modifier = Modifier.size(26.dp),
        )
      }

      if (uiState.pages.isNotEmpty()) {
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = Color.Black.copy(alpha = 0.55f),
        ) {
          Text(
            text = "${uiState.pages.size} page${if (uiState.pages.size > 1) "s" else ""}",
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
          )
        }
      }

      Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(
          onClick = onToggleCameraLens,
          modifier = Modifier
            .size(44.dp)
            .testTag("scanner_flip_camera_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.Cameraswitch,
            contentDescription = "Switch camera lens",
            tint = if (uiState.useFrontCamera) DocuBlueOutline else Color.White,
            modifier = Modifier.size(24.dp),
          )
        }

        Spacer(modifier = Modifier.width(4.dp))

        IconButton(
          onClick = onToggleFlash,
          modifier = Modifier
            .size(44.dp)
            .testTag("scanner_flash_button"),
        ) {
          val flashIcon = when (uiState.cameraSettings.flashMode) {
            FlashMode.ON -> Icons.Filled.FlashOn
            FlashMode.AUTO -> Icons.Filled.FlashAuto
            FlashMode.OFF -> Icons.Filled.FlashOff
          }
          Icon(
            imageVector = flashIcon,
            contentDescription = "Toggle flash",
            tint = if (uiState.cameraSettings.flashMode != FlashMode.OFF) Color(0xFFFFD54F) else Color.White,
            modifier = Modifier.size(24.dp),
          )
        }

        Spacer(modifier = Modifier.width(4.dp))

        IconButton(
          onClick = { onToggleSettingsBottomSheet(true) },
          modifier = Modifier
            .size(44.dp)
            .testTag("scanner_settings_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.Settings,
            contentDescription = "Camera settings",
            tint = Color.White,
            modifier = Modifier.size(24.dp),
          )
        }
      }
    }

    // Bottom Controls (Status pill + Gallery / Shutter / Auto-capture)
    Column(
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .fillMaxWidth()
        .background(Color.Black.copy(alpha = 0.55f))
        .navigationBarsPadding()
        .padding(top = 14.dp, bottom = 22.dp, start = 24.dp, end = 24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color.Black.copy(alpha = 0.65f),
      ) {
        Text(
          text = uiState.statusMessage,
          color = Color.White,
          fontSize = 13.sp,
          fontWeight = FontWeight.Medium,
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
        )
      }

      Spacer(modifier = Modifier.height(18.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        // Gallery Import Button
        Box(
          modifier = Modifier
            .size(52.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(ScannerPanel)
            .clickable {
              galleryPicker.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
              )
            }
            .testTag("scanner_gallery_button"),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Filled.PhotoLibrary,
            contentDescription = "Import from gallery",
            tint = Color.White,
            modifier = Modifier.size(24.dp),
          )
        }

        // Large Circular Shutter Button
        Box(
          modifier = Modifier
            .size(76.dp)
            .clip(CircleShape)
            .border(3.5.dp, Color.White, CircleShape)
            .padding(6.dp)
            .clip(CircleShape)
            .background(if (uiState.isDetectionStable) Color.White else Color.White.copy(alpha = 0.92f))
            .clickable(enabled = !isCapturing && !uiState.isProcessing) { triggerCapture() }
            .testTag("scanner_capture_button"),
          contentAlignment = Alignment.Center,
        ) {
          if (isCapturing) {
            Box(
              modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(DocuBlue),
            )
          }
        }

        // Auto-Capture Toggle Button
        Box(
          modifier = Modifier
            .size(52.dp)
            .clip(CircleShape)
            .background(if (uiState.cameraSettings.autoCaptureEnabled) DocuBlue else ScannerPanel)
            .clickable(onClick = onToggleAutoCapture)
            .testTag("scanner_auto_toggle_button"),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = if (uiState.cameraSettings.autoCaptureEnabled) Icons.Filled.AutoAwesome else Icons.Filled.Scanner,
            contentDescription = if (uiState.cameraSettings.autoCaptureEnabled) "Auto capture on" else "Auto capture off",
            tint = Color.White,
            modifier = Modifier.size(24.dp),
          )
        }
      }
    }

    // Camera Settings Bottom Sheet
    if (uiState.showSettingsBottomSheet) {
      CameraSettingsBottomSheet(
        settings = uiState.cameraSettings,
        onUpdateSettings = onUpdateCameraSettings,
        onDismiss = { onToggleSettingsBottomSheet(false) },
      )
    }
  }
}

@Composable
private fun CameraPermissionFallback(
  canShowOpenSettings: Boolean,
  onGrantClick: () -> Unit,
  onOpenSettings: () -> Unit,
  onImportImage: () -> Unit,
  onClose: () -> Unit,
) {
  Column(
    modifier = Modifier
      .fillMaxSize()
      .statusBarsPadding()
      .navigationBarsPadding()
      .padding(24.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    Surface(
      shape = CircleShape,
      color = DocuBlue.copy(alpha = 0.2f),
      modifier = Modifier.size(72.dp),
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(
          imageVector = Icons.Filled.CameraAlt,
          contentDescription = null,
          tint = DocuBlueOutline,
          modifier = Modifier.size(34.dp),
        )
      }
    }
    Spacer(modifier = Modifier.height(20.dp))
    Text(
      text = stringResource(R.string.camera_permission_title),
      color = Color.White,
      fontSize = 20.sp,
      fontWeight = FontWeight.Bold,
      textAlign = TextAlign.Center,
    )
    Spacer(modifier = Modifier.height(8.dp))
    Text(
      text = stringResource(R.string.camera_permission_rationale),
      color = Color.White.copy(alpha = 0.78f),
      fontSize = 14.sp,
      textAlign = TextAlign.Center,
    )
    Spacer(modifier = Modifier.height(24.dp))
    Button(
      onClick = onGrantClick,
      colors = ButtonDefaults.buttonColors(containerColor = DocuBlue),
      shape = RoundedCornerShape(14.dp),
      modifier = Modifier
        .fillMaxWidth()
        .height(48.dp),
    ) {
      Text(stringResource(R.string.grant_permission), fontWeight = FontWeight.SemiBold)
    }
    if (canShowOpenSettings) {
      Spacer(modifier = Modifier.height(10.dp))
      OutlinedButton(
        onClick = onOpenSettings,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
          .fillMaxWidth()
          .height(48.dp),
      ) {
        Text(stringResource(R.string.open_settings), color = Color.White)
      }
    }
    Spacer(modifier = Modifier.height(10.dp))
    OutlinedButton(
      onClick = onImportImage,
      shape = RoundedCornerShape(14.dp),
      modifier = Modifier
        .fillMaxWidth()
        .height(48.dp),
    ) {
      Text("Import from Gallery Instead", color = Color.White)
    }
    Spacer(modifier = Modifier.height(12.dp))
    IconButton(onClick = onClose) {
      Icon(Icons.Filled.Close, contentDescription = "Close", tint = Color.White)
    }
  }
}

private fun imageProxyToUprightBitmap(imageProxy: ImageProxy): Bitmap? {
  val buffer = imageProxy.planes.firstOrNull()?.buffer ?: return null
  val bytes = ByteArray(buffer.remaining())
  buffer.get(bytes)
  val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
  val rotation = imageProxy.imageInfo.rotationDegrees
  if (rotation == 0) return decoded
  val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
  val upright = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
  if (upright !== decoded) decoded.recycle()
  return upright
}
