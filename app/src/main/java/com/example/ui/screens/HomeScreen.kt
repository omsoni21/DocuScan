package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.DocumentEntity
import com.example.ui.components.DocumentActionMenu
import com.example.ui.components.DocumentThumbnailBox
import com.example.ui.theme.DocuBlue
import com.example.ui.theme.DocuBlueSoft
import com.example.ui.theme.DocuBlueTint
import com.example.ui.theme.PdfBadgeRed
import com.example.ui.theme.PdfBadgeSoft
import com.example.ui.theme.SoftBlueBackdrop

@Composable
fun HomeScreen(
  recentDocuments: List<DocumentEntity>,
  onScanDocument: () -> Unit,
  onImportImage: () -> Unit,
  onImportPdf: () -> Unit,
  onOpenMyFiles: () -> Unit,
  onOpenSearch: () -> Unit,
  onOpenSettings: () -> Unit = {},
  onSeeAllDocuments: () -> Unit,
  onOpenDocument: (DocumentEntity) -> Unit,
  onExtractOcr: (DocumentEntity) -> Unit,
  onRenameDocument: (DocumentEntity) -> Unit,
  onMoveDocument: (DocumentEntity) -> Unit,
  onShareDocument: (DocumentEntity) -> Unit,
  onExportDocument: (DocumentEntity) -> Unit,
  onDeleteDocument: (DocumentEntity) -> Unit,
  modifier: Modifier = Modifier,
) {
  SoftBlueBackdrop(modifier = modifier) {
    Box(
      modifier = Modifier.fillMaxSize(),
      contentAlignment = Alignment.TopCenter,
    ) {
      LazyColumn(
        modifier = Modifier
          .fillMaxSize()
          .widthIn(max = 600.dp)
          .statusBarsPadding(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        // Top Logo + Settings Gear
        item {
          Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Surface(
              shape = RoundedCornerShape(16.dp),
              color = MaterialTheme.colorScheme.surface,
              shadowElevation = 3.dp,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
              modifier = Modifier.size(50.dp),
            ) {
              Box(
                modifier = Modifier
                  .fillMaxSize()
                  .background(Brush.linearGradient(listOf(DocuBlueSoft, DocuBlueTint))),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = Icons.Filled.DocumentScanner,
                  contentDescription = stringResource(R.string.app_name),
                  tint = DocuBlue,
                  modifier = Modifier.size(26.dp),
                )
              }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
              text = stringResource(R.string.app_name),
              style = MaterialTheme.typography.headlineLarge,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
              text = stringResource(R.string.tagline),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        // Hero Card ("Scan Your Documents")
        item {
          Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 4.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier
                .background(
                  Brush.verticalGradient(
                    colors = listOf(
                      MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                      MaterialTheme.colorScheme.surface,
                    ),
                  )
                )
                .padding(18.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              Image(
                painter = painterResource(id = R.drawable.img_scan_hero),
                contentDescription = stringResource(R.string.scan_your_documents),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                  .fillMaxWidth(0.76f)
                  .height(134.dp)
                  .clip(RoundedCornerShape(16.dp)),
              )

              Spacer(modifier = Modifier.height(14.dp))
              Text(
                text = stringResource(R.string.scan_your_documents),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
              )
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = stringResource(R.string.turn_paper_into_digital),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
              )
              Spacer(modifier = Modifier.height(16.dp))

              Button(
                onClick = onScanDocument,
                shape = RoundedCornerShape(14.dp),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp),
                colors = ButtonDefaults.buttonColors(
                  containerColor = DocuBlue,
                  contentColor = Color.White,
                ),
                modifier = Modifier
                  .fillMaxWidth()
                  .height(52.dp)
                  .testTag("home_scan_document_button"),
              ) {
                Icon(
                  imageVector = Icons.Filled.CameraAlt,
                  contentDescription = null,
                  modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                  text = stringResource(R.string.scan_document),
                  fontSize = 15.sp,
                  fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                  imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
              }
            }
          }
        }

        // 2x2 Quick Action Grid with soft icon containers
        item {
          Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              HomeQuickActionCard(
                title = stringResource(R.string.import_image),
                icon = Icons.Filled.Image,
                iconTint = DocuBlue,
                iconBg = DocuBlueSoft,
                onClick = onImportImage,
                modifier = Modifier
                  .weight(1f)
                  .testTag("home_import_image_card"),
              )
              HomeQuickActionCard(
                title = stringResource(R.string.import_pdf),
                icon = Icons.Filled.PictureAsPdf,
                iconTint = PdfBadgeRed,
                iconBg = PdfBadgeSoft,
                onClick = onImportPdf,
                modifier = Modifier
                  .weight(1f)
                  .testTag("home_import_pdf_card"),
              )
            }
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              HomeQuickActionCard(
                title = stringResource(R.string.my_files),
                icon = Icons.Filled.Folder,
                iconTint = DocuBlue,
                iconBg = DocuBlueSoft,
                onClick = onOpenMyFiles,
                modifier = Modifier
                  .weight(1f)
                  .testTag("home_my_files_card"),
              )
              HomeQuickActionCard(
                title = stringResource(R.string.search),
                icon = Icons.Filled.Search,
                iconTint = DocuBlue,
                iconBg = DocuBlueSoft,
                onClick = onOpenSearch,
                modifier = Modifier
                  .weight(1f)
                  .testTag("home_search_card"),
              )
            }
          }
        }

        // Recent Documents Header
        item {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = stringResource(R.string.recent_documents),
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Row(
              modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onSeeAllDocuments)
                .padding(horizontal = 8.dp, vertical = 4.dp)
                .testTag("home_see_all_button"),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = stringResource(R.string.see_all),
                color = DocuBlue,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
              )
              Spacer(modifier = Modifier.width(3.dp))
              Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = DocuBlue,
                modifier = Modifier.size(14.dp),
              )
            }
          }
        }

        if (recentDocuments.isEmpty()) {
          item {
            Surface(
              shape = RoundedCornerShape(18.dp),
              color = MaterialTheme.colorScheme.surface,
              shadowElevation = 2.dp,
              border = BorderStroke(0.9.dp, MaterialTheme.colorScheme.outline),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = DocuBlueSoft,
                  modifier = Modifier.size(44.dp),
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Icon(
                      imageVector = Icons.Filled.DocumentScanner,
                      contentDescription = null,
                      tint = DocuBlue,
                      modifier = Modifier.size(22.dp),
                    )
                  }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                  Text(
                    text = "No documents yet",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  Text(
                    text = "Tap Scan Document or import a file to start.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          }
        } else {
          items(recentDocuments, key = { it.id }) { doc ->
            RecentDocumentRow(
              document = doc,
              onClick = { onOpenDocument(doc) },
              onExtractOcr = { onExtractOcr(doc) },
              onRename = { onRenameDocument(doc) },
              onMove = { onMoveDocument(doc) },
              onShare = { onShareDocument(doc) },
              onExport = { onExportDocument(doc) },
              onDelete = { onDeleteDocument(doc) },
            )
          }
        }

        item { Spacer(modifier = Modifier.height(8.dp)) }
      }
    }
  }
}

@Composable
private fun HomeQuickActionCard(
  title: String,
  icon: ImageVector,
  iconTint: Color,
  iconBg: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(18.dp),
    color = MaterialTheme.colorScheme.surface,
    shadowElevation = 2.dp,
    border = BorderStroke(0.9.dp, MaterialTheme.colorScheme.outline),
    modifier = modifier
      .clip(RoundedCornerShape(18.dp))
      .clickable(onClick = onClick),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(vertical = 15.dp, horizontal = 12.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = iconBg,
        modifier = Modifier.size(42.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = icon,
            contentDescription = title,
            tint = iconTint,
            modifier = Modifier.size(23.dp),
          )
        }
      }
      Spacer(modifier = Modifier.height(9.dp))
      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun RecentDocumentRow(
  document: DocumentEntity,
  onClick: () -> Unit,
  onExtractOcr: () -> Unit,
  onRename: () -> Unit,
  onMove: () -> Unit,
  onShare: () -> Unit,
  onExport: () -> Unit,
  onDelete: () -> Unit,
) {
  var menuExpanded by remember { mutableStateOf(false) }

  Surface(
    shape = RoundedCornerShape(18.dp),
    color = MaterialTheme.colorScheme.surface,
    shadowElevation = 2.dp,
    border = BorderStroke(0.9.dp, MaterialTheme.colorScheme.outline),
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(18.dp))
      .clickable(onClick = onClick)
      .testTag("recent_doc_card_${document.id}"),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      DocumentThumbnailBox(
        document = document,
        showBadge = false,
        modifier = Modifier.size(width = 44.dp, height = 52.dp),
      )
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = document.name,
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(2.dp))
        val pageLabel = if (document.pageCount == 1) "1 page" else "${document.pageCount} pages"
        Text(
          text = "$pageLabel • ${document.fileType}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Box {
        IconButton(onClick = { menuExpanded = true }) {
          Icon(
            imageVector = Icons.Filled.MoreVert,
            contentDescription = "Document options",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        DocumentActionMenu(
          expanded = menuExpanded,
          onDismiss = { menuExpanded = false },
          onOpen = onClick,
          onExtractOcr = onExtractOcr,
          onRename = onRename,
          onMove = onMove,
          onShare = onShare,
          onExport = onExport,
          onDelete = onDelete,
        )
      }
    }
  }
}
