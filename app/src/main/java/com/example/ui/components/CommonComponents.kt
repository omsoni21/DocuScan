package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.DocumentEntity
import com.example.data.FolderEntity
import com.example.ui.theme.DocuBlue
import com.example.ui.theme.PdfBadgeRed
import java.io.File

enum class BottomTab(
  val route: String,
  val label: String,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
) {
  HOME("home", "Home", Icons.Filled.Home, Icons.Outlined.Home),
  DOCUMENTS("documents", "Documents", Icons.Filled.Folder, Icons.Outlined.Folder),
  SEARCH("search", "Search", Icons.Filled.Search, Icons.Outlined.Search),
  SETTINGS("settings", "Settings", Icons.Filled.Settings, Icons.Outlined.Settings),
}

@Composable
fun DocuScanBottomBar(
  currentRoute: String,
  onSelectTab: (BottomTab) -> Unit,
) {
  Surface(
    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
    shadowElevation = 8.dp,
  ) {
    Column {
      HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.75f), thickness = 0.8.dp)
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .navigationBarsPadding()
          .height(66.dp)
          .padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.SpaceAround,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        BottomTab.entries.forEach { tab ->
          val selected = currentRoute == tab.route
          val tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
          Column(
            modifier = Modifier
              .weight(1f)
              .clip(RoundedCornerShape(14.dp))
              .clickable { onSelectTab(tab) }
              .padding(vertical = 5.dp)
              .testTag("bottom_tab_${tab.route}"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
          ) {
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(
                  if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                )
                .padding(horizontal = 14.dp, vertical = 4.dp),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                contentDescription = tab.label,
                tint = tint,
                modifier = Modifier.size(22.dp),
              )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
              text = tab.label,
              fontSize = 11.sp,
              fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
              color = tint,
              maxLines = 1,
            )
          }
        }
      }
    }
  }
}

@Composable
fun DocumentThumbnailBox(
  document: DocumentEntity,
  modifier: Modifier = Modifier,
  showBadge: Boolean = true,
) {
  Box(
    modifier = modifier
      .clip(RoundedCornerShape(10.dp))
      .background(MaterialTheme.colorScheme.surfaceVariant)
      .border(0.8.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp)),
    contentAlignment = Alignment.Center,
  ) {
    val thumbFile = remember(document.thumbnailPath, document.filePath) {
      val t = document.thumbnailPath.takeIf { it.isNotBlank() && File(it).exists() }
      t ?: document.filePath.takeIf { !document.fileType.equals("PDF", true) && File(it).exists() }
    }
    if (thumbFile != null) {
      AsyncImage(
        model = File(thumbFile),
        contentDescription = document.name,
        contentScale = ContentScale.Crop,
        modifier = Modifier.matchParentSize(),
      )
    } else {
      // Clean miniature paper placeholder lines matching the mockup
      Column(
        modifier = Modifier.padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        repeat(4) { idx ->
          Box(
            modifier = Modifier
              .fillMaxWidth(if (idx == 0) 0.5f else 0.85f)
              .height(3.dp)
              .clip(RoundedCornerShape(2.dp))
              .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f)),
          )
        }
      }
    }

    if (showBadge) {
      val isPdf = document.fileType.equals("PDF", ignoreCase = true)
      Box(
        modifier = Modifier
          .align(Alignment.BottomEnd)
          .padding(6.dp)
          .clip(RoundedCornerShape(4.dp))
          .background(if (isPdf) PdfBadgeRed else DocuBlue)
          .padding(horizontal = 5.dp, vertical = 2.dp),
      ) {
        Text(
          text = if (isPdf) "PDF" else "IMG",
          color = Color.White,
          fontSize = 9.sp,
          fontWeight = FontWeight.Bold,
        )
      }
    }
  }
}

@Composable
fun TextInputDialog(
  title: String,
  label: String,
  initialValue: String,
  confirmLabel: String,
  onDismiss: () -> Unit,
  onConfirm: (String) -> Unit,
) {
  var value by remember(initialValue) { mutableStateOf(initialValue) }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title, fontWeight = FontWeight.SemiBold) },
    text = {
      OutlinedTextField(
        value = value,
        onValueChange = { value = it },
        label = { Text(label) },
        singleLine = true,
        modifier = Modifier
          .fillMaxWidth()
          .testTag("dialog_text_input"),
      )
    },
    confirmButton = {
      Button(
        onClick = { onConfirm(value) },
        enabled = value.trim().isNotEmpty(),
        modifier = Modifier.testTag("dialog_confirm_button"),
      ) {
        Text(confirmLabel)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancel")
      }
    },
  )
}

@Composable
fun MoveDestinationDialog(
  title: String,
  folders: List<FolderEntity>,
  excludedFolderId: Long? = null,
  onDismiss: () -> Unit,
  onSelectFolder: (Long?) -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title, fontWeight = FontWeight.SemiBold) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = MaterialTheme.colorScheme.surfaceVariant,
          modifier = Modifier
            .fillMaxWidth()
            .clickable { onSelectFolder(null) },
        ) {
          Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(Icons.Filled.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.width(10.dp))
            Text("My Documents (Root)", fontWeight = FontWeight.Medium)
          }
        }
        folders.filter { it.id != excludedFolderId }.forEach { folder ->
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
            modifier = Modifier
              .fillMaxWidth()
              .clickable { onSelectFolder(folder.id) },
          ) {
            Row(
              modifier = Modifier.padding(12.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(Icons.Outlined.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
              Spacer(modifier = Modifier.width(10.dp))
              Text(
                text = folder.name,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontWeight = FontWeight.Medium,
              )
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) { Text("Close") }
    },
  )
}

@Composable
fun ConfirmDeleteDialog(
  title: String,
  message: String,
  confirmLabel: String = "Delete",
  onDismiss: () -> Unit,
  onConfirm: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title, fontWeight = FontWeight.SemiBold) },
    text = { Text(message) },
    confirmButton = {
      TextButton(onClick = onConfirm) {
        Text(confirmLabel, color = PdfBadgeRed, fontWeight = FontWeight.SemiBold)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}

@Composable
fun DocumentActionMenu(
  expanded: Boolean,
  onDismiss: () -> Unit,
  onOpen: () -> Unit,
  onExtractOcr: () -> Unit,
  onRename: () -> Unit,
  onMove: () -> Unit,
  onShare: () -> Unit,
  onExport: () -> Unit,
  onDelete: () -> Unit,
) {
  DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
    DropdownMenuItem(text = { Text("Open") }, onClick = { onDismiss(); onOpen() })
    DropdownMenuItem(text = { Text("Extract Text (OCR)") }, onClick = { onDismiss(); onExtractOcr() })
    DropdownMenuItem(text = { Text("Rename") }, onClick = { onDismiss(); onRename() })
    DropdownMenuItem(text = { Text("Move to Folder") }, onClick = { onDismiss(); onMove() })
    DropdownMenuItem(text = { Text("Share") }, onClick = { onDismiss(); onShare() })
    DropdownMenuItem(text = { Text("Export") }, onClick = { onDismiss(); onExport() })
    HorizontalDivider()
    DropdownMenuItem(
      text = { Text("Delete", color = PdfBadgeRed) },
      onClick = { onDismiss(); onDelete() },
    )
  }
}
