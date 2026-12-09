package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.FilterBAndW
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Divider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CameraSettings
import com.example.data.EdgeSensitivity
import com.example.data.FlashMode
import com.example.scanner.image_processing.EnhancementMode
import com.example.ui.theme.DocuBlue
import com.example.ui.theme.DocuBlueOutline
import com.example.ui.theme.ScannerPanel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CameraSettingsBottomSheet(
  settings: CameraSettings,
  onUpdateSettings: (CameraSettings) -> Unit,
  onDismiss: () -> Unit,
  sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
) {
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = Color(0xFF1E1E2C),
    contentColor = Color.White,
    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp)
        .padding(bottom = 24.dp)
        .verticalScroll(rememberScrollState()),
    ) {
      // Header
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = DocuBlue.copy(alpha = 0.25f),
            modifier = Modifier.size(36.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.Tune,
              contentDescription = null,
              tint = DocuBlueOutline,
              modifier = Modifier.padding(6.dp),
            )
          }
          Spacer(modifier = Modifier.width(12.dp))
          Text(
            text = "Camera & Scan Settings",
            color = Color.White,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
          )
        }
        IconButton(onClick = onDismiss) {
          Icon(Icons.Filled.Close, contentDescription = "Close", tint = Color.White.copy(alpha = 0.7f))
        }
      }

      Spacer(modifier = Modifier.height(16.dp))

      // Section 1: Capture Settings
      SettingsSectionHeader(title = "Capture Settings", icon = Icons.Filled.CameraAlt)
      
      SettingToggleItem(
        title = "Auto Capture",
        subtitle = "Automatically trigger capture when document is steady",
        checked = settings.autoCaptureEnabled,
        onCheckedChange = { onUpdateSettings(settings.copy(autoCaptureEnabled = it, manualCaptureMode = !it)) },
      )
      SettingToggleItem(
        title = "Manual Capture Mode",
        subtitle = "Disable automatic triggering and require manual shutter tap",
        checked = settings.manualCaptureMode,
        onCheckedChange = { onUpdateSettings(settings.copy(manualCaptureMode = it, autoCaptureEnabled = !it)) },
      )
      SettingToggleItem(
        title = "Capture Countdown Timer",
        subtitle = "Display 3-2-1 countdown before auto-capturing",
        checked = settings.captureCountdownEnabled,
        onCheckedChange = { onUpdateSettings(settings.copy(captureCountdownEnabled = it)) },
      )
      SettingToggleItem(
        title = "Multi-Page Scanning",
        subtitle = "Keep camera open to scan multiple pages sequentially",
        checked = settings.multiPageScanningEnabled,
        onCheckedChange = { onUpdateSettings(settings.copy(multiPageScanningEnabled = it)) },
      )

      HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = Color.White.copy(alpha = 0.12f))

      // Section 2: Detection Settings
      SettingsSectionHeader(title = "Detection & Stability", icon = Icons.Filled.Speed)

      SettingToggleItem(
        title = "Auto Edge Detection",
        subtitle = "Highlight document borders with live OpenCV overlay",
        checked = settings.autoEdgeDetectionEnabled,
        onCheckedChange = { onUpdateSettings(settings.copy(autoEdgeDetectionEnabled = it)) },
      )

      Text(
        text = "Detection Delay",
        color = Color.White,
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
      )
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(1, 2, 3).forEach { sec ->
          FilterChip(
            selected = settings.detectionDelaySeconds == sec,
            onClick = { onUpdateSettings(settings.copy(detectionDelaySeconds = sec)) },
            label = { Text("${sec}s Delay") },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = DocuBlue,
              selectedLabelColor = Color.White,
              containerColor = Color.White.copy(alpha = 0.08f),
              labelColor = Color.White.copy(alpha = 0.8f),
            ),
          )
        }
      }

      Text(
        text = "Edge Sensitivity",
        color = Color.White,
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 10.dp, bottom = 4.dp),
      )
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        EdgeSensitivity.entries.forEach { sens ->
          FilterChip(
            selected = settings.edgeSensitivity == sens,
            onClick = { onUpdateSettings(settings.copy(edgeSensitivity = sens)) },
            label = { Text(sens.label) },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = DocuBlue,
              selectedLabelColor = Color.White,
              containerColor = Color.White.copy(alpha = 0.08f),
              labelColor = Color.White.copy(alpha = 0.8f),
            ),
          )
        }
      }

      SettingToggleItem(
        title = "Blur Detection",
        subtitle = "Prevent capturing when camera or document is out of focus",
        checked = settings.blurDetectionEnabled,
        onCheckedChange = { onUpdateSettings(settings.copy(blurDetectionEnabled = it)) },
      )
      SettingToggleItem(
        title = "Stability Detection",
        subtitle = "Require movement stabilization before lock",
        checked = settings.stabilityDetectionEnabled,
        onCheckedChange = { onUpdateSettings(settings.copy(stabilityDetectionEnabled = it)) },
      )

      HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = Color.White.copy(alpha = 0.12f))

      // Section 3: Image Processing
      SettingsSectionHeader(title = "Image Processing & Filters", icon = Icons.Filled.FilterBAndW)

      SettingToggleItem(
        title = "Auto Crop",
        subtitle = "Automatically trim background around document edges",
        checked = settings.autoCropEnabled,
        onCheckedChange = { onUpdateSettings(settings.copy(autoCropEnabled = it)) },
      )
      SettingToggleItem(
        title = "Auto Enhancement",
        subtitle = "Boost contrast, unsharp mask, and clean background color",
        checked = settings.autoEnhanceEnabled,
        onCheckedChange = { onUpdateSettings(settings.copy(autoEnhanceEnabled = it)) },
      )
      SettingToggleItem(
        title = "Perspective Correction",
        subtitle = "Warp angled captures to flat rectangular perspective",
        checked = settings.perspectiveCorrectionEnabled,
        onCheckedChange = { onUpdateSettings(settings.copy(perspectiveCorrectionEnabled = it)) },
      )

      Text(
        text = "Default Filter Mode",
        color = Color.White,
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 10.dp, bottom = 6.dp),
      )
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        EnhancementMode.entries.forEach { mode ->
          FilterChip(
            selected = settings.defaultFilter == mode,
            onClick = { onUpdateSettings(settings.copy(defaultFilter = mode)) },
            label = { Text(mode.label) },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = DocuBlue,
              selectedLabelColor = Color.White,
              containerColor = Color.White.copy(alpha = 0.08f),
              labelColor = Color.White.copy(alpha = 0.8f),
            ),
          )
        }
      }

      SettingToggleItem(
        title = "Image Quality Indicator",
        subtitle = "Show live resolution and quality rating badge",
        checked = settings.imageQualityIndicatorEnabled,
        onCheckedChange = { onUpdateSettings(settings.copy(imageQualityIndicatorEnabled = it)) },
      )

      HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = Color.White.copy(alpha = 0.12f))

      // Section 4: Camera Controls
      SettingsSectionHeader(title = "Camera Controls & Feedback", icon = Icons.Filled.GridOn)

      Text(
        text = "Flashlight Mode",
        color = Color.White,
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 6.dp, bottom = 4.dp),
      )
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FlashMode.entries.forEach { flash ->
          FilterChip(
            selected = settings.flashMode == flash,
            onClick = { onUpdateSettings(settings.copy(flashMode = flash)) },
            label = { Text(flash.label) },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = DocuBlue,
              selectedLabelColor = Color.White,
              containerColor = Color.White.copy(alpha = 0.08f),
              labelColor = Color.White.copy(alpha = 0.8f),
            ),
          )
        }
      }

      SettingToggleItem(
        title = "Grid Lines",
        subtitle = "Show 3x3 rule-of-thirds grid on camera preview",
        checked = settings.gridLinesEnabled,
        onCheckedChange = { onUpdateSettings(settings.copy(gridLinesEnabled = it)) },
      )
      SettingToggleItem(
        title = "Camera Sound",
        subtitle = "Play shutter sound on capture",
        checked = settings.cameraSoundEnabled,
        onCheckedChange = { onUpdateSettings(settings.copy(cameraSoundEnabled = it)) },
      )
      SettingToggleItem(
        title = "Haptic Feedback",
        subtitle = "Vibrate device on document lock and capture",
        checked = settings.hapticFeedbackEnabled,
        onCheckedChange = { onUpdateSettings(settings.copy(hapticFeedbackEnabled = it)) },
      )
    }
  }
}

@Composable
private fun SettingsSectionHeader(title: String, icon: ImageVector) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier.padding(top = 10.dp, bottom = 8.dp),
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = DocuBlueOutline,
      modifier = Modifier.size(18.dp),
    )
    Spacer(modifier = Modifier.width(8.dp))
    Text(
      text = title,
      color = DocuBlueOutline,
      fontSize = 13.sp,
      fontWeight = FontWeight.Bold,
      letterSpacing = 0.5.sp,
    )
  }
}

@Composable
private fun SettingToggleItem(
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(vertical = 6.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        color = Color.White,
        fontSize = 15.sp,
        fontWeight = FontWeight.Medium,
      )
      Text(
        text = subtitle,
        color = Color.White.copy(alpha = 0.65f),
        fontSize = 12.sp,
        lineHeight = 16.sp,
      )
    }
    Spacer(modifier = Modifier.width(12.dp))
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      colors = SwitchDefaults.colors(
        checkedThumbColor = Color.White,
        checkedTrackColor = DocuBlue,
        uncheckedThumbColor = Color.White.copy(alpha = 0.6f),
        uncheckedTrackColor = Color.White.copy(alpha = 0.15f),
      ),
    )
  }
}
