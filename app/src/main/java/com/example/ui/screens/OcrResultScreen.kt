package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.OcrLanguage
import com.example.documents.OcrViewState
import com.example.ui.theme.DocuBlue
import com.example.ui.theme.DocuBlueSoft
import com.example.ui.theme.DocuBlueTint
import com.example.ui.theme.SoftBlueBackdrop
import com.example.ui.theme.SuccessGreen

@Composable
fun OcrResultScreen(
  ocrState: OcrViewState,
  activeLanguage: OcrLanguage,
  onSelectLanguageAndRerun: (OcrLanguage) -> Unit,
  onSaveEditedText: (String) -> Unit,
  onCopiedFeedback: () -> Unit,
  onBack: () -> Unit,
) {
  BackHandler(onBack = onBack)

  val clipboard = LocalClipboardManager.current
  var isEditing by remember(ocrState.documentId) { mutableStateOf(false) }
  var editableText by remember(ocrState.text) { mutableStateOf(ocrState.text) }

  fun copyAll() {
    val content = if (isEditing) editableText else ocrState.text
    if (content.isNotBlank()) {
      clipboard.setText(AnnotatedString(content))
      onCopiedFeedback()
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
        // Top Bar: <-   OCR Result   [Copy]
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
              .testTag("ocr_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = "Back",
              tint = MaterialTheme.colorScheme.onBackground,
            )
          }

          Text(
            text = stringResource(R.string.ocr_result),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
          )

          IconButton(
            onClick = { copyAll() },
            modifier = Modifier
              .size(48.dp)
              .testTag("ocr_top_copy_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.ContentCopy,
              contentDescription = "Copy text",
              tint = MaterialTheme.colorScheme.onBackground,
            )
          }
        }

        if (ocrState.isProcessing) {
          Box(
            modifier = Modifier
              .weight(1f)
              .fillMaxWidth(),
            contentAlignment = Alignment.Center,
          ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              CircularProgressIndicator(color = DocuBlue)
              Spacer(modifier = Modifier.height(14.dp))
              Text("Extracting text…", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
          }
        } else {
          // Success / Status Banner
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 2.dp,
            border = BorderStroke(0.9.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Surface(
                shape = CircleShape,
                color = SuccessGreen,
                modifier = Modifier.size(26.dp),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp),
                  )
                }
              }
              Spacer(modifier = Modifier.width(12.dp))
              Text(
                text = ocrState.error ?: stringResource(R.string.text_recognized_successfully),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
              )
              if (ocrState.documentId != null) {
                TextButton(
                  onClick = {
                    if (isEditing) {
                      onSaveEditedText(editableText)
                      isEditing = false
                    } else {
                      isEditing = true
                    }
                  },
                ) {
                  Icon(
                    imageVector = if (isEditing) Icons.Filled.Save else Icons.Filled.Edit,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                  )
                  Spacer(modifier = Modifier.width(4.dp))
                  Text(if (isEditing) "Save" else "Edit", fontSize = 12.sp)
                }
              }
            }
          }

          // Compact OCR Language Switcher (English + Hindi / Hindi / English)
          if (ocrState.documentId != null) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              OcrLanguage.entries.forEach { lang ->
                val selected = lang == activeLanguage
                Surface(
                  shape = RoundedCornerShape(10.dp),
                  color = if (selected) DocuBlueSoft else MaterialTheme.colorScheme.surface,
                  border = BorderStroke(
                    0.9.dp,
                    if (selected) DocuBlue else MaterialTheme.colorScheme.outline,
                  ),
                  modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onSelectLanguageAndRerun(lang) },
                ) {
                  Text(
                    text = lang.label,
                    color = if (selected) DocuBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    maxLines = 1,
                    modifier = Modifier.padding(vertical = 7.dp, horizontal = 4.dp),
                  )
                }
              }
            }
          }

          Spacer(modifier = Modifier.height(12.dp))

          // White Card with Selectable or Editable Recognized Text
          Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            shadowElevation = 3.dp,
            modifier = Modifier
              .weight(1f)
              .fillMaxWidth(),
          ) {
            if (isEditing) {
              OutlinedTextField(
                value = editableText,
                onValueChange = { editableText = it },
                modifier = Modifier
                  .fillMaxSize()
                  .padding(12.dp),
              )
            } else {
              SelectionContainer {
                Text(
                  text = ocrState.text.ifBlank { "No text recognized." },
                  style = MaterialTheme.typography.bodyLarge,
                  color = MaterialTheme.colorScheme.onSurface,
                  modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                )
              }
            }
          }

          Spacer(modifier = Modifier.height(14.dp))

          // Bottom Soft-Blue "Copy Text" Button
          Button(
            onClick = { copyAll() },
            shape = RoundedCornerShape(14.dp),
            elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp),
            colors = ButtonDefaults.buttonColors(
              containerColor = DocuBlueTint,
              contentColor = DocuBlue,
            ),
            modifier = Modifier
              .fillMaxWidth()
              .height(52.dp)
              .testTag("ocr_bottom_copy_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.ContentCopy,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = stringResource(R.string.copy_text),
              fontSize = 15.sp,
              fontWeight = FontWeight.SemiBold,
            )
          }

          Spacer(modifier = Modifier.height(14.dp))
        }
      }
    }
  }
}
