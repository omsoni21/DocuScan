package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.FilterBAndW
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.scanner.ScannedPageItem
import com.example.scanner.document_detection.NormalizedQuad
import com.example.scanner.image_processing.EnhancementMode
import com.example.ui.theme.DocuBlue
import com.example.ui.theme.DocuBlueOutline
import com.example.ui.theme.ScannerBg
import com.example.ui.theme.ScannerPanel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.hypot
import kotlin.math.min

private enum class CropEditTool { NONE, CROP, FILTER, ENHANCE }

@Composable
fun CropEditScreen(
  page: ScannedPageItem?,
  onRotate: () -> Unit,
  onApplyCorners: (NormalizedQuad) -> Unit,
  onResetCrop: () -> Unit,
  onSelectEnhancement: (EnhancementMode, Float, Float) -> Unit,
  onBack: () -> Unit,
  onConfirm: () -> Unit,
) {
  BackHandler(onBack = onBack)

  var activeTool by remember(page?.id) { mutableStateOf(CropEditTool.NONE) }
  var editableQuad by remember(page?.id, page?.corners) {
    mutableStateOf(page?.corners ?: NormalizedQuad.defaultInset())
  }
  var brightness by remember(page?.id) { mutableFloatStateOf(page?.brightness ?: 0f) }
  var contrast by remember(page?.id) { mutableFloatStateOf(page?.contrast ?: 1f) }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(ScannerBg)
      .statusBarsPadding()
      .navigationBarsPadding(),
  ) {
    // Top App Bar: <   Crop & Edit   ✓
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 10.dp, vertical = 8.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(
        onClick = onBack,
        modifier = Modifier
          .size(48.dp)
          .testTag("crop_edit_back_button"),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
          contentDescription = "Back",
          tint = Color.White,
          modifier = Modifier.size(30.dp),
        )
      }

      Text(
        text = stringResource(R.string.crop_and_edit),
        color = Color.White,
        fontSize = 18.sp,
        fontWeight = FontWeight.SemiBold,
      )

      IconButton(
        onClick = {
          if (activeTool == CropEditTool.CROP) {
            onApplyCorners(editableQuad)
            activeTool = CropEditTool.NONE
          } else {
            onConfirm()
          }
        },
        modifier = Modifier
          .size(48.dp)
          .testTag("crop_edit_confirm_button"),
      ) {
        Icon(
          imageVector = Icons.Filled.Check,
          contentDescription = "Confirm edit",
          tint = Color.White,
          modifier = Modifier.size(26.dp),
        )
      }
    }

    // Main Document Canvas
    Box(
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth()
        .padding(horizontal = 18.dp, vertical = 8.dp),
      contentAlignment = Alignment.Center,
    ) {
      if (page != null) {
        if (activeTool == CropEditTool.CROP) {
          InteractiveCropCanvas(
            rawImagePath = page.rawFilePath,
            quad = editableQuad,
            onQuadChange = { editableQuad = it },
          )
        } else {
          AsyncImage(
            model = File(page.editedFilePath),
            contentDescription = "Edited document page",
            contentScale = ContentScale.Fit,
            modifier = Modifier
              .fillMaxSize()
              .clip(RoundedCornerShape(6.dp)),
          )
        }
      }
    }

    // Contextual Sub-Panel (Crop actions / Filter chips / Enhance sliders)
    when (activeTool) {
      CropEditTool.CROP -> {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 6.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          TextButton(onClick = onResetCrop) {
            Icon(Icons.Filled.RestartAlt, contentDescription = null, tint = Color.White)
            Spacer(modifier = Modifier.width(6.dp))
            Text("Reset Auto Crop", color = Color.White)
          }
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = DocuBlue,
            modifier = Modifier.clickable {
              onApplyCorners(editableQuad)
              activeTool = CropEditTool.NONE
            },
          ) {
            Text(
              text = "Apply Crop",
              color = Color.White,
              fontSize = 13.sp,
              fontWeight = FontWeight.SemiBold,
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            )
          }
        }
      }

      CropEditTool.FILTER -> {
        LazyRow(
          contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          items(EnhancementMode.entries) { mode ->
            val selected = page?.enhancementMode == mode
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = if (selected) DocuBlue else ScannerPanel,
              modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .clickable {
                  onSelectEnhancement(mode, brightness, contrast)
                }
                .testTag("filter_mode_${mode.name}"),
            ) {
              Text(
                text = mode.label,
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
              )
            }
          }
        }
      }

      CropEditTool.ENHANCE -> {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 6.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text("Brightness", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
            Text("${brightness.toInt()}", color = Color.White, fontSize = 12.sp)
          }
          Slider(
            value = brightness,
            onValueChange = { brightness = it },
            onValueChangeFinished = {
              val mode = page?.enhancementMode ?: EnhancementMode.AUTO_ENHANCE
              onSelectEnhancement(mode, brightness, contrast)
            },
            valueRange = -50f..50f,
            colors = SliderDefaults.colors(thumbColor = DocuBlueOutline, activeTrackColor = DocuBlue),
          )
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text("Contrast", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
            Text(String.format("%.2fx", contrast), color = Color.White, fontSize = 12.sp)
          }
          Slider(
            value = contrast,
            onValueChange = { contrast = it },
            onValueChangeFinished = {
              val mode = page?.enhancementMode ?: EnhancementMode.AUTO_ENHANCE
              onSelectEnhancement(mode, brightness, contrast)
            },
            valueRange = 0.7f..1.6f,
            colors = SliderDefaults.colors(thumbColor = DocuBlueOutline, activeTrackColor = DocuBlue),
          )
        }
      }

      CropEditTool.NONE -> Unit
    }

    // Bottom 4 Tool Tiles matching mockup: Rotate, Crop, Filter, Enhance
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 18.dp, vertical = 14.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      CropToolTile(
        label = "Rotate",
        icon = Icons.Filled.RotateRight,
        selected = false,
        onClick = {
          if (activeTool == CropEditTool.CROP) {
            onApplyCorners(editableQuad)
            activeTool = CropEditTool.NONE
          }
          onRotate()
        },
        modifier = Modifier
          .weight(1f)
          .testTag("tool_rotate"),
      )
      CropToolTile(
        label = "Crop",
        icon = Icons.Filled.Crop,
        selected = activeTool == CropEditTool.CROP,
        onClick = {
          activeTool = if (activeTool == CropEditTool.CROP) {
            onApplyCorners(editableQuad)
            CropEditTool.NONE
          } else {
            CropEditTool.CROP
          }
        },
        modifier = Modifier
          .weight(1f)
          .testTag("tool_crop"),
      )
      CropToolTile(
        label = "Filter",
        icon = Icons.Filled.FilterBAndW,
        selected = activeTool == CropEditTool.FILTER,
        onClick = {
          activeTool = if (activeTool == CropEditTool.FILTER) CropEditTool.NONE else CropEditTool.FILTER
        },
        modifier = Modifier
          .weight(1f)
          .testTag("tool_filter"),
      )
      CropToolTile(
        label = "Enhance",
        icon = Icons.Filled.Tune,
        selected = activeTool == CropEditTool.ENHANCE,
        onClick = {
          activeTool = if (activeTool == CropEditTool.ENHANCE) CropEditTool.NONE else CropEditTool.ENHANCE
        },
        modifier = Modifier
          .weight(1f)
          .testTag("tool_enhance"),
      )
    }
  }
}

@Composable
private fun CropToolTile(
  label: String,
  icon: ImageVector,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = if (selected) DocuBlue else ScannerPanel,
    modifier = modifier
      .height(68.dp)
      .clip(RoundedCornerShape(14.dp))
      .clickable(onClick = onClick),
  ) {
    Column(
      modifier = Modifier.fillMaxSize(),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = label,
        tint = Color.White,
        modifier = Modifier.size(22.dp),
      )
      Spacer(modifier = Modifier.height(5.dp))
      Text(
        text = label,
        color = Color.White,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
      )
    }
  }
}

@Composable
private fun InteractiveCropCanvas(
  rawImagePath: String,
  quad: NormalizedQuad,
  onQuadChange: (NormalizedQuad) -> Unit,
) {
  var rawBitmap by remember(rawImagePath) { mutableStateOf<android.graphics.Bitmap?>(null) }
  LaunchedEffect(rawImagePath) {
    rawBitmap = withContext(Dispatchers.IO) {
      val opts = android.graphics.BitmapFactory.Options().apply { inSampleSize = 2 }
      android.graphics.BitmapFactory.decodeFile(rawImagePath, opts)
    }
  }

  val bmp = rawBitmap ?: return
  var draggedCornerIndex by remember { mutableStateOf<Int?>(null) }
  val density = LocalDensity.current

  val currentQuadState by rememberUpdatedState(quad)
  val onQuadChangeState by rememberUpdatedState(onQuadChange)

  BoxWithConstraints(
    modifier = Modifier.fillMaxSize(),
    contentAlignment = Alignment.Center,
  ) {
    val boxW = with(density) { maxWidth.toPx() }
    val boxH = with(density) { maxHeight.toPx() }
    val scale = min(boxW / bmp.width.toFloat(), boxH / bmp.height.toFloat())
    val drawnW = bmp.width * scale
    val drawnH = bmp.height * scale
    val offsetX = (boxW - drawnW) / 2f
    val offsetY = (boxH - drawnH) / 2f

    fun toScreen(norm: Offset): Offset = Offset(offsetX + norm.x * drawnW, offsetY + norm.y * drawnH)
    fun toNorm(screen: Offset): Offset = Offset(
      ((screen.x - offsetX) / drawnW).coerceIn(0.005f, 0.995f),
      ((screen.y - offsetY) / drawnH).coerceIn(0.005f, 0.995f),
    )

    Image(
      bitmap = bmp.asImageBitmap(),
      contentDescription = "Raw scan for cropping",
      contentScale = ContentScale.Fit,
      modifier = Modifier.fillMaxSize(),
    )

    Canvas(
      modifier = Modifier
        .fillMaxSize()
        .pointerInput(drawnW, drawnH, offsetX, offsetY) {
          val hitRadiusPx = 60.dp.toPx()
          detectDragGestures(
            onDragStart = { startPos ->
              val q = currentQuadState
              val corners = listOf(
                toScreen(q.topLeft),
                toScreen(q.topRight),
                toScreen(q.bottomRight),
                toScreen(q.bottomLeft),
              )
              var bestIdx: Int? = null
              var bestDist = Float.MAX_VALUE
              corners.forEachIndexed { idx, pt ->
                val d = hypot(pt.x - startPos.x, pt.y - startPos.y)
                if (d < hitRadiusPx && d < bestDist) {
                  bestDist = d
                  bestIdx = idx
                }
              }
              draggedCornerIndex = bestIdx
            },
            onDragEnd = { draggedCornerIndex = null },
            onDragCancel = { draggedCornerIndex = null },
            onDrag = { change, _ ->
              val idx = draggedCornerIndex ?: return@detectDragGestures
              change.consume()
              val touchNorm = toNorm(change.position)
              val q = currentQuadState
              val nextQuad = when (idx) {
                0 -> q.copy(topLeft = touchNorm)
                1 -> q.copy(topRight = touchNorm)
                2 -> q.copy(bottomRight = touchNorm)
                else -> q.copy(bottomLeft = touchNorm)
              }
              onQuadChangeState(nextQuad)
            },
          )
        },
    ) {
      val q = currentQuadState
      val tl = toScreen(q.topLeft)
      val tr = toScreen(q.topRight)
      val br = toScreen(q.bottomRight)
      val bl = toScreen(q.bottomLeft)

      val path = Path().apply {
        moveTo(tl.x, tl.y)
        lineTo(tr.x, tr.y)
        lineTo(br.x, br.y)
        lineTo(bl.x, bl.y)
        close()
      }
      drawPath(path, DocuBlueOutline.copy(alpha = 0.16f))

      // Subtle 3x3 alignment grid inside quad
      for (i in 1..2) {
        val t = i / 3f
        val leftPt = Offset(tl.x + (bl.x - tl.x) * t, tl.y + (bl.y - tl.y) * t)
        val rightPt = Offset(tr.x + (br.x - tr.x) * t, tr.y + (br.y - tr.y) * t)
        drawLine(
          color = Color.White.copy(alpha = 0.45f),
          start = leftPt,
          end = rightPt,
          strokeWidth = 1.dp.toPx(),
        )
        val topPt = Offset(tl.x + (tr.x - tl.x) * t, tl.y + (tr.y - tl.y) * t)
        val botPt = Offset(bl.x + (br.x - bl.x) * t, bl.y + (br.y - bl.y) * t)
        drawLine(
          color = Color.White.copy(alpha = 0.45f),
          start = topPt,
          end = botPt,
          strokeWidth = 1.dp.toPx(),
        )
      }

      drawPath(
        path,
        DocuBlueOutline,
        style = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
      )

      val corners = listOf(tl, tr, br, bl)
      corners.forEachIndexed { idx, corner ->
        val isDragged = idx == draggedCornerIndex
        val outerR = if (isDragged) 13.dp.toPx() else 9.dp.toPx()
        val innerR = if (isDragged) 9.dp.toPx() else 6.dp.toPx()

        drawCircle(Color.White, radius = outerR, center = corner)
        drawCircle(
          color = if (isDragged) Color(0xFF00E5FF) else DocuBlueOutline,
          radius = innerR,
          center = corner,
        )

        // Magnifier indicator crosshair offset above the dragged corner
        if (isDragged) {
          val lensCenter = Offset(corner.x, corner.y - 60.dp.toPx())
          drawLine(
            color = Color(0xFF00E5FF).copy(alpha = 0.7f),
            start = corner,
            end = lensCenter,
            strokeWidth = 1.5.dp.toPx(),
          )
          drawCircle(Color.Black.copy(alpha = 0.5f), radius = 26.dp.toPx(), center = lensCenter)
          drawCircle(Color.White, radius = 26.dp.toPx(), center = lensCenter, style = Stroke(width = 2.dp.toPx()))
          drawCircle(Color(0xFF00E5FF), radius = 24.dp.toPx(), center = lensCenter, style = Stroke(width = 2.dp.toPx()))
          drawLine(
            color = Color(0xFF00E5FF),
            start = Offset(lensCenter.x - 10.dp.toPx(), lensCenter.y),
            end = Offset(lensCenter.x + 10.dp.toPx(), lensCenter.y),
            strokeWidth = 1.5.dp.toPx(),
          )
          drawLine(
            color = Color(0xFF00E5FF),
            start = Offset(lensCenter.x, lensCenter.y - 10.dp.toPx()),
            end = Offset(lensCenter.x, lensCenter.y + 10.dp.toPx()),
            strokeWidth = 1.5.dp.toPx(),
          )
        }
      }
    }
  }
}
