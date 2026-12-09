package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.TextSnippet
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.pdf.PdfQuality
import com.example.scanner.ScannerUiState
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DangerRedSoft
import com.example.ui.theme.DocuBlue
import com.example.ui.theme.DocuBlueSoft
import com.example.ui.theme.SoftBlueBackdrop
import java.io.File

@Composable
fun PreviewScreen(
  uiState: ScannerUiState,
  defaultPdfName: String,
  defaultQuality: PdfQuality,
  onSelectPage: (Int) -> Unit,
  onEditPage: (Int) -> Unit,
  onRotateCurrentPage: () -> Unit,
  onRetakePage: (Int) -> Unit,
  onMovePage: (Int, Int) -> Unit,
  onAddPage: () -> Unit,
  onDeleteCurrentPage: () -> Unit,
  onExtractOcr: () -> Unit,
  onSavePdf: (String, PdfQuality) -> Unit,
  onBack: () -> Unit,
) {
  BackHandler(onBack = onBack)

  val pages = uiState.pages
  val currentIndex = uiState.previewPageIndex.coerceIn(0, (pages.size - 1).coerceAtLeast(0))
  val currentPage = pages.getOrNull(currentIndex)
  var showSaveDialog by remember { mutableStateOf(false) }

  SoftBlueBackdrop {
    Box(
      modifier = Modifier.fillMaxSize(),
      contentAlignment = Alignment.TopCenter,
    ) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .widthIn(max = 600.dp)
          .statusBarsPadding()
          .navigationBarsPadding()
          .padding(horizontal = 20.dp),
      ) {
        // Top Bar: <   Preview   [OCR / Save]
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          IconButton(
            onClick = onBack,
            modifier = Modifier
              .size(48.dp)
              .testTag("preview_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
              contentDescription = "Back",
              tint = MaterialTheme.colorScheme.onBackground,
              modifier = Modifier.size(30.dp),
            )
          }

          Text(
            text = stringResource(R.string.preview),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground,
          )

          Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
              onClick = onExtractOcr,
              enabled = pages.isNotEmpty(),
              modifier = Modifier
                .size(48.dp)
                .testTag("preview_ocr_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.TextSnippet,
                contentDescription = "Extract text with OCR",
                tint = DocuBlue,
              )
            }
            IconButton(
              onClick = { if (pages.isNotEmpty()) showSaveDialog = true },
              enabled = pages.isNotEmpty(),
              modifier = Modifier
                .size(48.dp)
                .testTag("preview_export_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.Download,
                contentDescription = "Save as PDF",
                tint = MaterialTheme.colorScheme.onBackground,
              )
            }
          }
        }

        // Main Page Preview Card
        Surface(
          shape = RoundedCornerShape(22.dp),
          color = MaterialTheme.colorScheme.surface,
          shadowElevation = 4.dp,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth(),
        ) {
          Box(
            modifier = Modifier
              .fillMaxSize()
              .padding(16.dp),
            contentAlignment = Alignment.Center,
          ) {
            if (currentPage != null) {
              AsyncImage(
                model = File(currentPage.editedFilePath),
                contentDescription = "Scanned page ${currentIndex + 1}",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                  .fillMaxSize()
                  .clip(RoundedCornerShape(10.dp))
                  .clickable { onEditPage(currentIndex) },
              )
            } else {
              Text(
                text = "No scanned pages. Tap Add Page to scan.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Quick Page Tools Row (Crop/Filter, Rotate, Retake, Reorder)
        if (currentPage != null) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            TextButton(onClick = { onEditPage(currentIndex) }) {
              Icon(Icons.Filled.Crop, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("Edit", fontSize = 12.sp)
            }
            TextButton(onClick = onRotateCurrentPage) {
              Icon(Icons.Filled.RotateRight, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("Rotate", fontSize = 12.sp)
            }
            TextButton(onClick = { onRetakePage(currentIndex) }) {
              Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("Retake", fontSize = 12.sp)
            }
            if (pages.size > 1) {
              IconButton(
                onClick = { onMovePage(currentIndex, currentIndex - 1) },
                enabled = currentIndex > 0,
                modifier = Modifier.size(36.dp),
              ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Move page left", modifier = Modifier.size(16.dp))
              }
              IconButton(
                onClick = { onMovePage(currentIndex, currentIndex + 1) },
                enabled = currentIndex < pages.lastIndex,
                modifier = Modifier.size(36.dp),
              ) {
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Move page right", modifier = Modifier.size(16.dp))
              }
            }
          }
        }

        // Page Navigation (< [1 / N] >)
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
          horizontalArrangement = Arrangement.Center,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          IconButton(
            onClick = { if (currentIndex > 0) onSelectPage(currentIndex - 1) },
            enabled = currentIndex > 0,
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
              contentDescription = "Previous page",
            )
          }
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline),
          ) {
            Text(
              text = if (pages.isEmpty()) "0 / 0" else "${currentIndex + 1} / ${pages.size}",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.SemiBold,
              modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp),
            )
          }
          IconButton(
            onClick = { if (currentIndex < pages.lastIndex) onSelectPage(currentIndex + 1) },
            enabled = currentIndex < pages.lastIndex,
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
              contentDescription = "Next page",
            )
          }
        }

        // Multi-page thumbnail strip
        if (pages.size > 1) {
          LazyRow(
            contentPadding = PaddingValues(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            itemsIndexed(pages, key = { _, item -> item.id }) { idx, page ->
              val selected = idx == currentIndex
              Box(
                modifier = Modifier
                  .size(width = 48.dp, height = 62.dp)
                  .clip(RoundedCornerShape(8.dp))
                  .border(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) DocuBlue else MaterialTheme.colorScheme.outline,
                    shape = RoundedCornerShape(8.dp),
                  )
                  .clickable { onSelectPage(idx) },
              ) {
                AsyncImage(
                  model = File(page.editedFilePath),
                  contentDescription = "Thumbnail ${idx + 1}",
                  contentScale = ContentScale.Crop,
                  modifier = Modifier.fillMaxSize(),
                )
              }
            }
          }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Side-by-side "+ Add Page" and "Delete"
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          OutlinedButton(
            onClick = onAddPage,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            colors = ButtonDefaults.outlinedButtonColors(
              containerColor = MaterialTheme.colorScheme.surface,
              contentColor = DocuBlue,
            ),
            modifier = Modifier
              .weight(1f)
              .height(48.dp)
              .testTag("preview_add_page_button"),
          ) {
            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.add_page), fontWeight = FontWeight.SemiBold)
          }

          OutlinedButton(
            onClick = onDeleteCurrentPage,
            enabled = pages.isNotEmpty(),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, DangerRed.copy(alpha = 0.25f)),
            colors = ButtonDefaults.outlinedButtonColors(
              containerColor = DangerRedSoft,
              contentColor = DangerRed,
            ),
            modifier = Modifier
              .weight(1f)
              .height(48.dp)
              .testTag("preview_delete_page_button"),
          ) {
            Icon(Icons.Filled.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.delete), fontWeight = FontWeight.SemiBold)
          }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Primary Full-Width "Save as PDF" Button
        Button(
          onClick = { showSaveDialog = true },
          enabled = pages.isNotEmpty(),
          shape = RoundedCornerShape(14.dp),
          elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp),
          colors = ButtonDefaults.buttonColors(
            containerColor = DocuBlue,
            contentColor = Color.White,
          ),
          modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .testTag("preview_save_pdf_button"),
        ) {
          Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(20.dp))
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = stringResource(R.string.save_as_pdf),
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
          )
        }

        Spacer(modifier = Modifier.height(14.dp))
      }
    }
  }

  if (showSaveDialog) {
    SavePdfDialog(
      initialName = defaultPdfName,
      initialQuality = defaultQuality,
      onDismiss = { showSaveDialog = false },
      onConfirm = { name, quality ->
        showSaveDialog = false
        onSavePdf(name, quality)
      },
    )
  }
}

@Composable
private fun SavePdfDialog(
  initialName: String,
  initialQuality: PdfQuality,
  onDismiss: () -> Unit,
  onConfirm: (String, PdfQuality) -> Unit,
) {
  var name by remember(initialName) { mutableStateOf(initialName) }
  var selectedQuality by remember(initialQuality) { mutableStateOf(initialQuality) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Save as PDF", fontWeight = FontWeight.SemiBold) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text("PDF File Name") },
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("save_pdf_name_input"),
        )
        Text(
          text = "PDF Quality",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          PdfQuality.entries.forEach { quality ->
            val selected = quality == selectedQuality
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = if (selected) DocuBlueSoft else MaterialTheme.colorScheme.surfaceVariant,
              border = BorderStroke(
                1.dp,
                if (selected) DocuBlue else MaterialTheme.colorScheme.outline,
              ),
              modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(10.dp))
                .clickable { selectedQuality = quality },
            ) {
              Text(
                text = when (quality) {
                  PdfQuality.LOW -> "Standard"
                  PdfQuality.MEDIUM -> "Balanced"
                  PdfQuality.HIGH -> "High"
                },
                color = if (selected) DocuBlue else MaterialTheme.colorScheme.onSurface,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
              )
            }
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = { onConfirm(name, selectedQuality) },
        enabled = name.trim().isNotEmpty(),
        modifier = Modifier.testTag("save_pdf_confirm_button"),
      ) {
        Text("Save PDF")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}
