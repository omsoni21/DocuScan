package com.example.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.AppThemeMode

private val DarkColorScheme = darkColorScheme(
  primary = Color(0xFF4D8DFF),
  onPrimary = Color.White,
  primaryContainer = Color(0xFF1A3260),
  onPrimaryContainer = Color(0xFFD6E3FF),
  secondary = DocuBlueOutline,
  onSecondary = Color.White,
  background = DarkBackground,
  onBackground = TextPrimaryDark,
  surface = DarkSurface,
  onSurface = TextPrimaryDark,
  surfaceVariant = DarkSurfaceAlt,
  onSurfaceVariant = TextSecondaryDark,
  outline = DarkBorder,
  error = Color(0xFFF87171),
  errorContainer = Color(0xFF451B1E),
  onErrorContainer = Color(0xFFFECACA),
)

private val LightColorScheme = lightColorScheme(
  primary = DocuBlue,
  onPrimary = Color.White,
  primaryContainer = DocuBlueSoft,
  onPrimaryContainer = DocuBlueDark,
  secondary = DocuBlueOutline,
  onSecondary = Color.White,
  background = LightBackground,
  onBackground = TextPrimaryLight,
  surface = LightSurface,
  onSurface = TextPrimaryLight,
  surfaceVariant = LightSurfaceAlt,
  onSurfaceVariant = TextSecondaryLight,
  outline = LightBorder,
  error = DangerRed,
  errorContainer = DangerRedSoft,
  onErrorContainer = DangerRed,
)

val DocuScanShapes = Shapes(
  small = RoundedCornerShape(10.dp),
  medium = RoundedCornerShape(16.dp),
  large = RoundedCornerShape(22.dp),
  extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun DocuScanTheme(
  themeMode: AppThemeMode = AppThemeMode.SYSTEM,
  content: @Composable () -> Unit,
) {
  val useDark = when (themeMode) {
    AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    AppThemeMode.LIGHT -> false
    AppThemeMode.DARK -> true
  }

  MaterialTheme(
    colorScheme = if (useDark) DarkColorScheme else LightColorScheme,
    typography = Typography,
    shapes = DocuScanShapes,
    content = content,
  )
}

/**
 * Airy, ultra-light soft-blue atmospheric backdrop that keeps cards crisp and readable
 * while giving every light screen a polished, cohesive soft-blue finish.
 */
@Composable
fun SoftBlueBackdrop(
  modifier: Modifier = Modifier,
  content: @Composable BoxScope.() -> Unit,
) {
  val isDark = MaterialTheme.colorScheme.background == DarkBackground
  val topColor = if (isDark) DarkBackgroundTop else LightBackgroundTop
  val midColor = if (isDark) DarkBackground else LightBackground
  val bottomColor = if (isDark) DarkBackgroundBottom else LightBackgroundBottom
  val orbPrimary = if (isDark) DocuBlue.copy(alpha = 0.14f) else DocuBlueGlow.copy(alpha = 0.42f)
  val orbSecondary = if (isDark) DocuBlueOutline.copy(alpha = 0.09f) else DocuBlueTint.copy(alpha = 0.36f)

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(
        Brush.verticalGradient(
          colors = listOf(topColor, midColor, bottomColor),
        )
      ),
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      drawCircle(
        brush = Brush.radialGradient(
          colors = listOf(orbPrimary, Color.Transparent),
          center = Offset(size.width * 0.85f, size.height * 0.08f),
          radius = size.width * 0.65f,
        ),
        center = Offset(size.width * 0.85f, size.height * 0.08f),
        radius = size.width * 0.65f,
      )
      drawCircle(
        brush = Brush.radialGradient(
          colors = listOf(orbSecondary, Color.Transparent),
          center = Offset(size.width * 0.12f, size.height * 0.78f),
          radius = size.width * 0.60f,
        ),
        center = Offset(size.width * 0.12f, size.height * 0.78f),
        radius = size.width * 0.60f,
      )
    }
    content()
  }
}
