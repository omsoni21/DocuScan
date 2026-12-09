package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.DocumentEntity
import com.example.data.FolderEntity
import com.example.documents.DocumentFilter
import com.example.documents.DocumentSortOrder
import com.example.ui.components.DocumentActionMenu
import com.example.ui.components.DocumentThumbnailBox
import com.example.ui.theme.DocuBlue
import com.example.ui.theme.DocuBlueSoft
import com.example.ui.theme.DocuBlueTint
import com.example.ui.theme.PdfBadgeRed
import com.example.ui.theme.SoftBlueBackdrop

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyDocumentsScreen(
  currentFolderId: Long?,
  breadcrumbs: List<FolderEntity>,
  folders: List<FolderEntity>,
  documents: List<DocumentEntity>,
  activeFilter: DocumentFilter,
  activeSort: DocumentSortOrder,
  onBackFolder: () -> Unit,
  onOpenFolder: (Long?) -> Unit,
  onSelectFilter: (DocumentFilter) -> Unit,
  onSelectSort: (DocumentSortOrder) -> Unit,
  onOpenSearch: () -> Unit,
  onCreateFolderClick: () -> Unit,
  onImportFileClick: () -> Unit,
  onScanInCurrentFolder: () -> Unit,
  onRenameFolder: (FolderEntity) -> Unit,
  onMoveFolder: (FolderEntity) -> Unit,
  onDeleteFolder: (FolderEntity) -> Unit,
  onOpenDocument: (DocumentEntity) -> Unit,
  onExtractOcr: (DocumentEntity) -> Unit,
  onRenameDocument: (DocumentEntity) -> Unit,
  onMoveDocument: (DocumentEntity) -> Unit,
  onShareDocument: (DocumentEntity) -> Unit,
  onExportDocument: (DocumentEntity) -> Unit,
  onDeleteDocument: (DocumentEntity) -> Unit,
  modifier: Modifier = Modifier,
) {
  if (currentFolderId != null) {
    BackHandler { onBackFolder() }
  }

  var showAddSheet by remember { mutableStateOf(false) }
  var showMoreMenu by remember { mutableStateOf(false) }

  SoftBlueBackdrop(modifier = modifier) {
    Box(
      modifier = Modifier.fillMaxSize(),
      contentAlignment = Alignment.TopCenter,
    ) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .widthIn(max = 600.dp)
          .statusBarsPadding(),
      ) {
        // Top Bar: My Documents (or folder name)   Search  [+]  [⋮]
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          if (currentFolderId != null) {
            IconButton(
              onClick = onBackFolder,
              modifier = Modifier
                .size(40.dp)
                .testTag("folder_back_button"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDescription = "Back to parent folder",
              )
            }
            Spacer(modifier = Modifier.width(4.dp))
          }

          Text(
            text = breadcrumbs.lastOrNull()?.name ?: stringResource(R.string.my_documents),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )

          IconButton(
            onClick = onOpenSearch,
            modifier = Modifier.testTag("documents_search_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.Search,
              contentDescription = stringResource(R.string.search),
              tint = MaterialTheme.colorScheme.onBackground,
            )
          }

          // Polished soft-blue Plus (+) button in top-right
          Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.size(38.dp),
          ) {
            IconButton(
              onClick = { showAddSheet = true },
              modifier = Modifier.testTag("documents_plus_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = "Create folder or import file",
                tint = DocuBlue,
                modifier = Modifier.size(21.dp),
              )
            }
          }

          Box {
            IconButton(
              onClick = { showMoreMenu = true },
              modifier = Modifier.testTag("documents_more_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.MoreVert,
                contentDescription = "Sort and options",
                tint = MaterialTheme.colorScheme.onBackground,
              )
            }
            DropdownMenu(
              expanded = showMoreMenu,
              onDismissRequest = { showMoreMenu = false },
            ) {
              DocumentSortOrder.entries.forEach { order ->
                DropdownMenuItem(
                  text = {
                    Text(
                      text = if (order == activeSort) "✓ ${order.label}" else order.label,
                      fontWeight = if (order == activeSort) FontWeight.SemiBold else FontWeight.Normal,
                    )
                  },
                  onClick = {
                    showMoreMenu = false
                    onSelectSort(order)
                  },
                )
              }
            }
          }
        }

        // Breadcrumbs when inside a subfolder
        if (breadcrumbs.isNotEmpty()) {
          LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            item {
              Text(
                text = "My Documents",
                color = DocuBlue,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clickable { onOpenFolder(null) },
              )
            }
            items(breadcrumbs) { crumb ->
              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                  imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(16.dp),
                )
                Text(
                  text = crumb.name,
                  color = if (crumb.id == currentFolderId) MaterialTheme.colorScheme.onBackground else DocuBlue,
                  fontSize = 12.sp,
                  fontWeight = FontWeight.SemiBold,
                  modifier = Modifier.clickable { onOpenFolder(crumb.id) },
                )
              }
            }
          }
        }

        // Segmented Filter Pill Container: All | PDF | Images
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
          border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline),
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            DocumentFilter.entries.forEach { filter ->
              val selected = filter == activeFilter
              Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
                shadowElevation = if (selected) 2.dp else 0.dp,
                modifier = Modifier
                  .weight(1f)
                  .clip(RoundedCornerShape(10.dp))
                  .clickable { onSelectFilter(filter) }
                  .testTag("filter_chip_${filter.name}"),
              ) {
                Text(
                  text = filter.label,
                  color = if (selected) DocuBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                  fontSize = 13.sp,
                  fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                  textAlign = TextAlign.Center,
                  modifier = Modifier.padding(vertical = 8.dp),
                )
              }
            }
          }
        }

        // Folders + 2-Column Document Grid
        if (folders.isEmpty() && documents.isEmpty()) {
          Box(
            modifier = Modifier
              .weight(1f)
              .fillMaxWidth()
              .padding(32.dp),
            contentAlignment = Alignment.Center,
          ) {
            Surface(
              shape = RoundedCornerShape(22.dp),
              color = MaterialTheme.colorScheme.surface,
              shadowElevation = 2.dp,
              border = BorderStroke(0.9.dp, MaterialTheme.colorScheme.outline),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
              ) {
                Surface(
                  shape = CircleShape,
                  color = DocuBlueSoft,
                  modifier = Modifier.size(64.dp),
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Icon(
                      imageVector = Icons.Filled.Folder,
                      contentDescription = null,
                      tint = DocuBlue,
                      modifier = Modifier.size(32.dp),
                    )
                  }
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                  text = if (currentFolderId == null) "No documents yet" else "This folder is empty",
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                  text = "Tap + to create a folder or import files, or scan directly into this location.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  textAlign = TextAlign.Center,
                )
              }
            }
          }
        } else {
          LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f),
          ) {
            if (folders.isNotEmpty()) {
              items(folders, key = { "folder_${it.id}" }) { folder ->
                FolderGridCard(
                  folder = folder,
                  onOpen = { onOpenFolder(folder.id) },
                  onRename = { onRenameFolder(folder) },
                  onMove = { onMoveFolder(folder) },
                  onDelete = { onDeleteFolder(folder) },
                )
              }
            }

            if (documents.isNotEmpty()) {
              if (folders.isNotEmpty()) {
                item(span = { GridItemSpan(2) }) {
                  Spacer(modifier = Modifier.height(2.dp))
                }
              }
              items(documents, key = { "doc_${it.id}" }) { doc ->
                DocumentGridCard(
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
          }
        }
      }

      if (currentFolderId != null) {
        FloatingActionButton(
          onClick = onScanInCurrentFolder,
          containerColor = DocuBlue,
          contentColor = Color.White,
          modifier = Modifier
            .align(Alignment.BottomEnd)
            .padding(20.dp)
            .testTag("folder_scan_fab"),
        ) {
          Icon(Icons.Filled.CameraAlt, contentDescription = "Scan document into folder")
        }
      }
    }
  }

  // Plus (+) Popup Bottom Sheet: Create Folder & Import File
  if (showAddSheet) {
    ModalBottomSheet(
      onDismissRequest = { showAddSheet = false },
      containerColor = MaterialTheme.colorScheme.surface,
      shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = "Add to ${breadcrumbs.lastOrNull()?.name ?: "My Documents"}",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.padding(bottom = 4.dp),
        )

        Surface(
          shape = RoundedCornerShape(16.dp),
          color = DocuBlueSoft,
          border = BorderStroke(0.8.dp, DocuBlueTint),
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable {
              showAddSheet = false
              onCreateFolderClick()
            }
            .testTag("plus_sheet_create_folder"),
        ) {
          Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = MaterialTheme.colorScheme.surface,
              modifier = Modifier.size(40.dp),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.CreateNewFolder, contentDescription = null, tint = DocuBlue)
              }
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column {
              Text(stringResource(R.string.create_folder), fontWeight = FontWeight.SemiBold)
              Text(
                "Organize scans and documents locally",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        Surface(
          shape = RoundedCornerShape(16.dp),
          color = DocuBlueSoft,
          border = BorderStroke(0.8.dp, DocuBlueTint),
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable {
              showAddSheet = false
              onImportFileClick()
            }
            .testTag("plus_sheet_import_file"),
        ) {
          Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = MaterialTheme.colorScheme.surface,
              modifier = Modifier.size(40.dp),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.UploadFile, contentDescription = null, tint = DocuBlue)
              }
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column {
              Text(stringResource(R.string.import_file), fontWeight = FontWeight.SemiBold)
              Text(
                "Import PDF, JPG, JPEG, or PNG files",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(14.dp))
      }
    }
  }
}

@Composable
private fun FolderGridCard(
  folder: FolderEntity,
  onOpen: () -> Unit,
  onRename: () -> Unit,
  onMove: () -> Unit,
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
      .clickable(onClick = onOpen)
      .testTag("folder_card_${folder.id}"),
  ) {
    Row(
      modifier = Modifier.padding(start = 12.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = DocuBlueSoft,
        modifier = Modifier.size(40.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = Icons.Filled.Folder,
            contentDescription = folder.name,
            tint = DocuBlue,
            modifier = Modifier.size(22.dp),
          )
        }
      }
      Spacer(modifier = Modifier.width(10.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = folder.name,
          style = MaterialTheme.typography.titleSmall,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = "Folder",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Box {
        IconButton(
          onClick = { menuExpanded = true },
          modifier = Modifier.size(36.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.MoreVert,
            contentDescription = "Folder options",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
          )
        }
        DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
          DropdownMenuItem(text = { Text("Open") }, onClick = { menuExpanded = false; onOpen() })
          DropdownMenuItem(text = { Text("Rename") }, onClick = { menuExpanded = false; onRename() })
          DropdownMenuItem(text = { Text("Move") }, onClick = { menuExpanded = false; onMove() })
          HorizontalDivider()
          DropdownMenuItem(
            text = { Text("Delete", color = PdfBadgeRed) },
            onClick = { menuExpanded = false; onDelete() },
          )
        }
      }
    }
  }
}

@Composable
private fun DocumentGridCard(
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
      .testTag("doc_grid_card_${document.id}"),
  ) {
    Column(modifier = Modifier.padding(10.dp)) {
      DocumentThumbnailBox(
        document = document,
        showBadge = true,
        modifier = Modifier
          .fillMaxWidth()
          .height(108.dp),
      )

      Spacer(modifier = Modifier.height(10.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = document.name,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Spacer(modifier = Modifier.height(2.dp))
          val pageLabel = if (document.pageCount == 1) "1 page" else "${document.pageCount} pages"
          Text(
            text = "$pageLabel • ${document.fileType}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
          )
        }
        Box {
          IconButton(
            onClick = { menuExpanded = true },
            modifier = Modifier.size(32.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.MoreVert,
              contentDescription = "Document options",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(18.dp),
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
}
