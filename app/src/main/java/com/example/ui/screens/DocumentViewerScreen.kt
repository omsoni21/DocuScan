package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TextSnippet
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.DocuScanApp
import com.example.data.DocumentEntity
import com.example.ui.components.DocumentActionMenu
import com.example.ui.theme.DocuBlue
import com.example.ui.theme.DocuBlueSoft
import com.example.ui.theme.SoftBlueBackdrop
import java.io.File

@Composable
fun DocumentViewerScreen(
  document: DocumentEntity?,
  onExtractOcr: (DocumentEntity) -> Unit,
  onShare: (DocumentEntity) -> Unit,
  onExport: (DocumentEntity) -> Unit,
  onRename: (DocumentEntity) -> Unit,
  onMove: (DocumentEntity) -> Unit,
  onDelete: (DocumentEntity) -> Unit,
  onBack: () -> Unit,
) {
  BackHandler(onBack = onBack)

  val context = LocalContext.current
  val app = context.applicationContext as DocuScanApp
  val pdfViewer = app.pdfViewer

  if (document == null) {
    SoftBlueBackdrop {
      Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text("Document not found")
      }
    }
    return
  }

  val isPdf = document.fileType.equals("PDF", ignoreCase = true)
  var currentPageIndex by remember(document.id) { mutableIntStateOf(0) }
  var totalPages by remember(document.id) { mutableIntStateOf(document.pageCount.coerceAtLeast(1)) }
  var renderedPage by remember(document.id) { mutableStateOf<Bitmap?>(null) }
  var isLoadingPage by remember(document.id) { mutableStateOf(false) }
  var menuExpanded by remember { mutableStateOf(false) }

  LaunchedEffect(document.id, document.filePath, currentPageIndex) {
    if (isPdf) {
      isLoadingPage = true
      val file = File(document.filePath)
      val count = pdfViewer.getPageCount(file).coerceAtLeast(1)
      totalPages = count
      val clampedIdx = currentPageIndex.coerceIn(0, count - 1)
      if (clampedIdx != currentPageIndex) currentPageIndex = clampedIdx
      val bmp = pdfViewer.renderPage(file, clampedIdx, targetWidth = 1400)
      renderedPage = bmp
      isLoadingPage = false
    }
  }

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
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Back")
          }
          Text(
            text = document.name,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
          IconButton(onClick = { onExport(document) }) {
            Icon(Icons.Filled.Download, contentDescription = "Export")
          }
          Box {
            IconButton(onClick = { menuExpanded = true }) {
              Icon(Icons.Filled.MoreVert, contentDescription = "More options")
            }
            DocumentActionMenu(
              expanded = menuExpanded,
              onDismiss = { menuExpanded = false },
              onOpen = {},
              onExtractOcr = { onExtractOcr(document) },
              onRename = { onRename(document) },
              onMove = { onMove(document) },
              onShare = { onShare(document) },
              onExport = { onExport(document) },
              onDelete = { onDelete(document) },
            )
          }
        }

        Surface(
          shape = RoundedCornerShape(22.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
          shadowElevation = 4.dp,
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth(),
        ) {
          Box(
            modifier = Modifier
              .fillMaxSize()
              .padding(14.dp),
            contentAlignment = Alignment.Center,
          ) {
            if (isPdf) {
              when {
                isLoadingPage -> CircularProgressIndicator(color = DocuBlue)
                renderedPage != null -> Image(
                  bitmap = renderedPage!!.asImageBitmap(),
                  contentDescription = "${document.name} page ${currentPageIndex + 1}",
                  contentScale = ContentScale.Fit,
                  modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(8.dp)),
                )
                else -> Text("Unable to render PDF page", color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
            } else {
              AsyncImage(
                model = File(document.filePath),
                contentDescription = document.name,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                  .fillMaxSize()
                  .clip(RoundedCornerShape(8.dp)),
              )
            }
          }
        }

        if (isPdf && totalPages > 1) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            IconButton(
              onClick = { if (currentPageIndex > 0) currentPageIndex-- },
              enabled = currentPageIndex > 0,
            ) {
              Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous page")
            }
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.surface,
              border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline),
            ) {
              Text(
                text = "${currentPageIndex + 1} / $totalPages",
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp),
              )
            }
            IconButton(
              onClick = { if (currentPageIndex < totalPages - 1) currentPageIndex++ },
              enabled = currentPageIndex < totalPages - 1,
            ) {
              Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next page")
            }
          }
        } else {
          Spacer(modifier = Modifier.height(12.dp))
        }

        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 14.dp),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          OutlinedButton(
            onClick = { onExtractOcr(document) },
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.outlinedButtonColors(
              containerColor = DocuBlueSoft,
              contentColor = DocuBlue,
            ),
            border = BorderStroke(1.dp, DocuBlue.copy(alpha = 0.25f)),
            modifier = Modifier
              .weight(1f)
              .height(50.dp),
          ) {
            Icon(Icons.Filled.TextSnippet, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("OCR Text", fontWeight = FontWeight.SemiBold)
          }

          Button(
            onClick = { onShare(document) },
            shape = RoundedCornerShape(14.dp),
            elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp),
            colors = ButtonDefaults.buttonColors(containerColor = DocuBlue, contentColor = Color.White),
            modifier = Modifier
              .weight(1f)
              .height(50.dp),
          ) {
            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Share", fontWeight = FontWeight.SemiBold)
          }
        }
      }
    }
  }
}
