package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.DocumentEntity
import com.example.data.FolderEntity
import com.example.ui.components.DocumentThumbnailBox
import com.example.ui.theme.DocuBlue
import com.example.ui.theme.DocuBlueSoft
import com.example.ui.theme.SoftBlueBackdrop

@Composable
fun SearchScreen(
  query: String,
  matchingFolders: List<FolderEntity>,
  matchingDocuments: List<DocumentEntity>,
  onQueryChange: (String) -> Unit,
  onOpenFolder: (FolderEntity) -> Unit,
  onOpenDocument: (DocumentEntity) -> Unit,
  modifier: Modifier = Modifier,
) {
  SoftBlueBackdrop(modifier = modifier) {
    Box(
      modifier = Modifier.fillMaxSize(),
      contentAlignment = Alignment.TopCenter,
    ) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .widthIn(max = 600.dp)
          .statusBarsPadding()
          .padding(horizontal = 20.dp),
      ) {
        Spacer(modifier = Modifier.height(12.dp))
        Text(
          text = "Search",
          style = MaterialTheme.typography.headlineMedium,
          color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
          value = query,
          onValueChange = onQueryChange,
          placeholder = { Text("Search file name, folder, or OCR text…") },
          leadingIcon = {
            Icon(Icons.Filled.Search, contentDescription = null, tint = DocuBlue)
          },
          trailingIcon = {
            if (query.isNotEmpty()) {
              IconButton(onClick = { onQueryChange("") }) {
                Icon(Icons.Filled.Close, contentDescription = "Clear search")
              }
            }
          },
          singleLine = true,
          shape = RoundedCornerShape(16.dp),
          colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            focusedBorderColor = DocuBlue,
            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
          ),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("search_input"),
        )

        Spacer(modifier = Modifier.height(14.dp))

        if (matchingFolders.isEmpty() && matchingDocuments.isEmpty()) {
          Box(
            modifier = Modifier
              .weight(1f)
              .fillMaxWidth(),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = if (query.isBlank()) "No documents saved yet" else "No matching folders or documents",
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        } else {
          LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            if (matchingFolders.isNotEmpty()) {
              item {
                Text(
                  text = "Folders",
                  style = MaterialTheme.typography.labelLarge,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              items(matchingFolders, key = { "search_folder_${it.id}" }) { folder ->
                Surface(
                  shape = RoundedCornerShape(16.dp),
                  color = MaterialTheme.colorScheme.surface,
                  shadowElevation = 2.dp,
                  border = BorderStroke(0.9.dp, MaterialTheme.colorScheme.outline),
                  modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onOpenFolder(folder) },
                ) {
                  Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Surface(
                      shape = RoundedCornerShape(10.dp),
                      color = DocuBlueSoft,
                      modifier = Modifier.size(40.dp),
                    ) {
                      Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Folder, contentDescription = null, tint = DocuBlue)
                      }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(folder.name, style = MaterialTheme.typography.titleSmall)
                  }
                }
              }
            }

            if (matchingDocuments.isNotEmpty()) {
              item {
                Text(
                  text = "Documents",
                  style = MaterialTheme.typography.labelLarge,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              items(matchingDocuments, key = { "search_doc_${it.id}" }) { doc ->
                Surface(
                  shape = RoundedCornerShape(16.dp),
                  color = MaterialTheme.colorScheme.surface,
                  shadowElevation = 2.dp,
                  border = BorderStroke(0.9.dp, MaterialTheme.colorScheme.outline),
                  modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onOpenDocument(doc) },
                ) {
                  Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    DocumentThumbnailBox(
                      document = doc,
                      showBadge = true,
                      modifier = Modifier.size(width = 48.dp, height = 56.dp),
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = doc.name,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                      val pageLabel = if (doc.pageCount == 1) "1 page" else "${doc.pageCount} pages"
                      Text(
                        text = "$pageLabel • ${doc.fileType}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                      if (query.isNotBlank() && doc.ocrText.contains(query, ignoreCase = true)) {
                        val snippet = doc.ocrText.replace("\n", " ").take(80)
                        Text(
                          text = "OCR: $snippet…",
                          fontSize = 11.sp,
                          color = DocuBlue,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                        )
                      }
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}
