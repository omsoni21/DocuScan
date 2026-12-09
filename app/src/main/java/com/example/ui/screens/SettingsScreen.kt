package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AppThemeMode
import com.example.data.UserSettings
import com.example.pdf.PdfQuality
import com.example.storage.DocumentStorage
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DangerRedSoft
import com.example.ui.theme.DocuBlue
import com.example.ui.theme.DocuBlueSoft
import com.example.ui.theme.DocuBlueTint
import com.example.ui.theme.SoftBlueBackdrop

@Composable
fun SettingsScreen(
  settings: UserSettings,
  storageBytes: Long,
  onSelectTheme: (AppThemeMode) -> Unit,
  onSelectQuality: (PdfQuality) -> Unit,
  onSelectLanguage: (String) -> Unit,
  onUpdateProfile: (String, String) -> Unit,
  onClearAllData: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var showProfileDialog by remember { mutableStateOf(false) }
  var showThemeDialog by remember { mutableStateOf(false) }
  var showQualityDialog by remember { mutableStateOf(false) }
  var showLanguageDialog by remember { mutableStateOf(false) }
  var showStorageDialog by remember { mutableStateOf(false) }
  var showAboutDialog by remember { mutableStateOf(false) }
  var showHelpDialog by remember { mutableStateOf(false) }
  var showClearConfirm by remember { mutableStateOf(false) }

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
        item {
          Text(
            text = stringResource(R.string.settings),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
          )
        }

        // Profile Card with soft-blue avatar ring
        item {
          Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 3.dp,
            border = BorderStroke(0.9.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(20.dp))
              .clickable { showProfileDialog = true },
          ) {
            Row(
              modifier = Modifier.padding(16.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Surface(
                shape = CircleShape,
                color = DocuBlueSoft,
                border = BorderStroke(1.5.dp, DocuBlueTint),
                modifier = Modifier.size(54.dp),
              ) {
                Box(
                  modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.linearGradient(listOf(DocuBlueSoft, DocuBlueTint))),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(
                    imageVector = Icons.Filled.Person,
                    contentDescription = null,
                    tint = DocuBlue,
                    modifier = Modifier.size(28.dp),
                  )
                }
              }
              Spacer(modifier = Modifier.width(14.dp))
              Text(
                text = settings.profileName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
              )
              Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        item {
          Text(
            text = "App Settings",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
          )
        }

        // Grouped App Settings Card with soft-blue icon containers
        item {
          Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 3.dp,
            border = BorderStroke(0.9.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column {
              SettingsRow(
                icon = Icons.Filled.Brightness6,
                title = "Theme",
                trailingValue = settings.themeMode.label,
                onClick = { showThemeDialog = true },
              )
              HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
              SettingsRow(
                icon = Icons.Filled.Language,
                title = "Language",
                trailingValue = settings.language,
                onClick = { showLanguageDialog = true },
              )
              HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
              SettingsRow(
                icon = Icons.Filled.PictureAsPdf,
                title = "PDF Quality",
                trailingValue = settings.pdfQuality.label,
                onClick = { showQualityDialog = true },
              )
              HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
              SettingsRow(
                icon = Icons.Filled.Storage,
                title = "Storage Info",
                trailingValue = "${DocumentStorage.formatBytes(storageBytes)} used",
                onClick = { showStorageDialog = true },
              )
              HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
              SettingsRow(
                icon = Icons.Filled.Info,
                title = "About App",
                trailingValue = null,
                onClick = { showAboutDialog = true },
              )
              HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
              SettingsRow(
                icon = Icons.Filled.HelpOutline,
                title = "Help & Support",
                trailingValue = null,
                onClick = { showHelpDialog = true },
              )
            }
          }
        }

        // Clear All Data Button
        item {
          Spacer(modifier = Modifier.height(6.dp))
          Button(
            onClick = { showClearConfirm = true },
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
              containerColor = DangerRedSoft,
              contentColor = DangerRed,
            ),
            modifier = Modifier
              .fillMaxWidth()
              .height(52.dp)
              .testTag("settings_clear_all_button"),
          ) {
            Icon(Icons.Filled.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = stringResource(R.string.clear_all_data),
              fontSize = 15.sp,
              fontWeight = FontWeight.SemiBold,
            )
          }
        }
      }
    }
  }

  if (showThemeDialog) {
    AlertDialog(
      onDismissRequest = { showThemeDialog = false },
      title = { Text("Theme", fontWeight = FontWeight.SemiBold) },
      text = {
        Column {
          AppThemeMode.entries.forEach { mode ->
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clickable {
                  onSelectTheme(mode)
                  showThemeDialog = false
                }
                .padding(vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              RadioButton(
                selected = mode == settings.themeMode,
                onClick = {
                  onSelectTheme(mode)
                  showThemeDialog = false
                },
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(mode.label)
            }
          }
        }
      },
      confirmButton = {
        TextButton(onClick = { showThemeDialog = false }) { Text("Close") }
      },
    )
  }

  if (showQualityDialog) {
    AlertDialog(
      onDismissRequest = { showQualityDialog = false },
      title = { Text("Default PDF Quality", fontWeight = FontWeight.SemiBold) },
      text = {
        Column {
          PdfQuality.entries.forEach { quality ->
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clickable {
                  onSelectQuality(quality)
                  showQualityDialog = false
                }
                .padding(vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              RadioButton(
                selected = quality == settings.pdfQuality,
                onClick = {
                  onSelectQuality(quality)
                  showQualityDialog = false
                },
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(quality.label)
            }
          }
        }
      },
      confirmButton = {
        TextButton(onClick = { showQualityDialog = false }) { Text("Close") }
      },
    )
  }

  if (showLanguageDialog) {
    AlertDialog(
      onDismissRequest = { showLanguageDialog = false },
      title = { Text("OCR Language", fontWeight = FontWeight.SemiBold) },
      text = {
        Column {
          com.example.data.OcrLanguage.entries.forEach { langOption ->
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clickable {
                  onSelectLanguage(langOption.label)
                  showLanguageDialog = false
                }
                .padding(vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              RadioButton(
                selected = langOption == settings.ocrLanguage,
                onClick = {
                  onSelectLanguage(langOption.label)
                  showLanguageDialog = false
                },
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(langOption.label)
            }
          }
        }
      },
      confirmButton = {
        TextButton(onClick = { showLanguageDialog = false }) { Text("Close") }
      },
    )
  }

  if (showProfileDialog) {
    var name by remember { mutableStateOf(settings.profileName) }
    AlertDialog(
      onDismissRequest = { showProfileDialog = false },
      title = { Text("Profile Name", fontWeight = FontWeight.SemiBold) },
      text = {
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text("Name") },
          singleLine = true,
        )
      },
      confirmButton = {
        Button(
          onClick = {
            onUpdateProfile(name, settings.profileSubtitle)
            showProfileDialog = false
          },
          enabled = name.trim().isNotEmpty(),
        ) { Text("Save") }
      },
      dismissButton = {
        TextButton(onClick = { showProfileDialog = false }) { Text("Cancel") }
      },
    )
  }

  if (showStorageDialog) {
    AlertDialog(
      onDismissRequest = { showStorageDialog = false },
      title = { Text("Storage Usage", fontWeight = FontWeight.SemiBold) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Local App Storage:")
          Text(
            "• Documents & PDFs: ${DocumentStorage.formatBytes(storageBytes)}",
            fontWeight = FontWeight.Bold,
          )
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            "All scanned images, cropped pages, and generated PDFs are stored locally on your device for complete privacy.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      },
      confirmButton = {
        TextButton(onClick = { showStorageDialog = false }) { Text("OK") }
      },
    )
  }

  if (showAboutDialog) {
    AlertDialog(
      onDismissRequest = { showAboutDialog = false },
      title = { Text("About DocuScan", fontWeight = FontWeight.SemiBold) },
      text = {
        Text(
          "DocuScan makes it easy to scan paper documents, notes, receipts, and forms with your phone.\n\n" +
            "• Scan single or multi-page documents and save them as crisp PDFs\n" +
            "• Crop, rotate, and enhance pages for clear readability\n" +
            "• Extract and copy text from scanned pages and PDFs\n" +
            "• Organize files into folders and share them anytime\n\n" +
            "Version 1.0 • Storage used: ${DocumentStorage.formatBytes(storageBytes)}"
        )
      },
      confirmButton = {
        TextButton(onClick = { showAboutDialog = false }) { Text("OK") }
      },
    )
  }

  if (showHelpDialog) {
    AlertDialog(
      onDismissRequest = { showHelpDialog = false },
      title = { Text("Tips for Best Scans", fontWeight = FontWeight.SemiBold) },
      text = {
        Text(
          "• Place your document on a flat, well-lit surface.\n" +
            "• Align the page inside the frame until the blue corner guides lock onto the edges.\n" +
            "• Use Crop & Edit to adjust corners, rotate pages, or apply Black & White and Document Text filters.\n" +
            "• Open any folder in My Documents and tap the camera button to save new scans directly inside that folder."
        )
      },
      confirmButton = {
        TextButton(onClick = { showHelpDialog = false }) { Text("Got it") }
      },
    )
  }

  if (showClearConfirm) {
    ConfirmDeleteDialog(
      title = "Clear All Local Data?",
      message = "This permanently deletes all scanned PDFs, imported files, folders, and OCR text stored in DocuScan.",
      confirmLabel = "Clear All",
      onDismiss = { showClearConfirm = false },
      onConfirm = {
        showClearConfirm = false
        onClearAllData()
      },
    )
  }
}

@Composable
private fun SettingsRow(
  icon: ImageVector,
  title: String,
  trailingValue: String?,
  onClick: () -> Unit,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clickable(onClick = onClick)
      .padding(horizontal = 16.dp, vertical = 13.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Surface(
      shape = RoundedCornerShape(10.dp),
      color = DocuBlueSoft,
      modifier = Modifier.size(34.dp),
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = DocuBlue,
          modifier = Modifier.size(18.dp),
        )
      }
    }
    Spacer(modifier = Modifier.width(13.dp))
    Text(
      text = title,
      style = MaterialTheme.typography.bodyLarge,
      modifier = Modifier.weight(1f),
    )
    if (trailingValue != null) {
      Text(
        text = trailingValue,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(modifier = Modifier.width(6.dp))
    }
    Icon(
      imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
      contentDescription = null,
      tint = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.size(20.dp),
    )
  }
}
