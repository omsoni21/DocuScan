package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Description
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.DocuBlue
import com.example.ui.theme.DocuBlueOutline
import com.example.ui.theme.DocuBlueSoft
import com.example.ui.theme.DocuBlueTint

@Composable
fun ProcessingScreen(
  title: String = stringResource(R.string.processing_title),
  subtitle: String = stringResource(R.string.processing_subtitle),
  onCancel: (() -> Unit)? = null,
) {
  val infinite = rememberInfiniteTransition(label = "processing_ring")
  val startAngle by infinite.animateFloat(
    initialValue = 0f,
    targetValue = 360f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 1200, easing = LinearEasing),
      repeatMode = RepeatMode.Restart,
    ),
    label = "angle",
  )

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
      .statusBarsPadding(),
  ) {
    // Subtle decorative bottom wave matching Screen 4 in the reference
    Canvas(modifier = Modifier.fillMaxSize()) {
      val w = size.width
      val h = size.height
      val wavePath = Path().apply {
        moveTo(0f, h * 0.84f)
        cubicTo(
          w * 0.30f, h * 0.77f,
          w * 0.70f, h * 0.90f,
          w, h * 0.82f,
        )
        lineTo(w, h)
        lineTo(0f, h)
        close()
      }
      drawPath(
        path = wavePath,
        brush = Brush.verticalGradient(
          colors = listOf(DocuBlueSoft, DocuBlueTint.copy(alpha = 0.65f)),
        ),
      )
    }

    if (onCancel != null) {
      IconButton(
        onClick = onCancel,
        modifier = Modifier
          .align(Alignment.TopStart)
          .padding(12.dp),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
          contentDescription = "Back",
          tint = MaterialTheme.colorScheme.onBackground,
          modifier = Modifier.size(30.dp),
        )
      }
    }

    Column(
      modifier = Modifier
        .align(Alignment.Center)
        .padding(horizontal = 32.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      Box(
        modifier = Modifier.size(152.dp),
        contentAlignment = Alignment.Center,
      ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
          drawArc(
            color = DocuBlueSoft,
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round),
          )
          drawArc(
            brush = Brush.sweepGradient(listOf(DocuBlueOutline.copy(alpha = 0.2f), DocuBlue)),
            startAngle = startAngle,
            sweepAngle = 220f,
            useCenter = false,
            style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round),
          )
        }

        Surface(
          shape = RoundedCornerShape(18.dp),
          color = DocuBlueTint,
          shadowElevation = 2.dp,
          modifier = Modifier.size(72.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Filled.Description,
              contentDescription = null,
              tint = DocuBlue,
              modifier = Modifier.size(34.dp),
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(28.dp))
      Text(
        text = title,
        fontSize = 22.sp,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onBackground,
        textAlign = TextAlign.Center,
      )
      Spacer(modifier = Modifier.height(8.dp))
      Text(
        text = subtitle,
        fontSize = 14.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )
    }
  }
}
