package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.LocalAppStrings
import com.example.ui.weather3d.AtmosphereSceneRenderer
import java.util.Locale

/**
 * Interactive drag-and-pinch-to-zoom dialog letting users frame the exact portion of
 * their custom wallpaper photo shown below the Live Wallpaper HUD panel.
 */
@Composable
fun PhotoCropDialog(
  bitmap: Bitmap,
  initialZoom: Float,
  initialOffsetX: Float,
  initialOffsetY: Float,
  viewportAspectRatio: Float = 0.92f,
  onDismiss: () -> Unit,
  onSave: (zoom: Float, offsetX: Float, offsetY: Float) -> Unit,
) {
  val strings = LocalAppStrings.current
  var zoom by remember { mutableFloatStateOf(initialZoom.coerceIn(1.0f, 3.5f)) }
  var offsetX by remember { mutableFloatStateOf(initialOffsetX.coerceIn(-1.0f, 1.0f)) }
  var offsetY by remember { mutableFloatStateOf(initialOffsetY.coerceIn(-1.0f, 1.0f)) }
  val drawRect = remember { RectF() }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      shape = RoundedCornerShape(24.dp),
      color = MaterialTheme.colorScheme.surface,
      tonalElevation = 6.dp,
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp)
        .testTag("photo_crop_dialog"),
    ) {
      Column(
        modifier = Modifier.padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.Crop,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
          )
          Text(
            text = strings.photoCropTitle,
            style = MaterialTheme.typography.titleLarge,
          )
        }
        Text(
          text = strings.photoCropHint,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        val safeAspect = viewportAspectRatio.coerceIn(0.55f, 1.80f)
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(safeAspect)
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xFF0B1120))
            .border(
              width = 1.5.dp,
              color = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
              shape = RoundedCornerShape(18.dp),
            )
            .pointerInput(bitmap) {
              detectTransformGestures { _, pan, gestureZoom, _ ->
                val dstW = size.width.toFloat().coerceAtLeast(1f)
                val dstH = size.height.toFloat().coerceAtLeast(1f)
                val nextZoom = (zoom * gestureZoom).coerceIn(1.0f, 3.5f)
                val srcW = bitmap.width.toFloat().coerceAtLeast(1f)
                val srcH = bitmap.height.toFloat().coerceAtLeast(1f)
                val baseScale = maxOf(dstW / srcW, dstH / srcH)
                val scaledW = srcW * baseScale * nextZoom
                val scaledH = srcH * baseScale * nextZoom
                val slackX = ((scaledW - dstW) * 0.5f).coerceAtLeast(0f)
                val slackY = ((scaledH - dstH) * 0.5f).coerceAtLeast(0f)
                val nextOffX =
                  if (slackX > 0.5f) (offsetX + pan.x / slackX).coerceIn(-1f, 1f) else 0f
                val nextOffY =
                  if (slackY > 0.5f) (offsetY + pan.y / slackY).coerceIn(-1f, 1f) else 0f
                zoom = nextZoom
                offsetX = nextOffX
                offsetY = nextOffY
              }
            }
            .testTag("photo_crop_surface"),
        ) {
          Canvas(modifier = Modifier.fillMaxSize()) {
            if (!bitmap.isRecycled) {
              AtmosphereSceneRenderer.computeCustomPhotoDrawRect(
                srcW = bitmap.width.toFloat(),
                srcH = bitmap.height.toFloat(),
                dstLeft = 0f,
                dstTop = 0f,
                dstW = size.width,
                dstH = size.height,
                zoom = zoom,
                offsetX = offsetX,
                offsetY = offsetY,
                outRect = drawRect,
              )
              drawIntoCanvas { canvas ->
                canvas.nativeCanvas.drawBitmap(bitmap, null, drawRect, null)
              }
            }
            // Subtle rule-of-thirds framing grid
            val gridColor = Color.White.copy(alpha = 0.32f)
            val stroke = 1.dp.toPx()
            for (i in 1..2) {
              val x = size.width * (i / 3f)
              val y = size.height * (i / 3f)
              drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = stroke)
              drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = stroke)
            }
          }
        }

        // Accessible zoom slider complementing pinch-to-zoom
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = strings.photoZoomLabel,
              style = MaterialTheme.typography.labelLarge,
            )
            Text(
              text = String.format(Locale.US, "%.2fx", zoom),
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.primary,
            )
          }
          Slider(
            value = zoom,
            onValueChange = { next -> zoom = next.coerceIn(1.0f, 3.5f) },
            valueRange = 1.0f..3.5f,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("photo_zoom_slider"),
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          TextButton(
            onClick = {
              zoom = 1.0f
              offsetX = 0.0f
              offsetY = 0.0f
            },
            modifier = Modifier
              .height(48.dp)
              .testTag("photo_crop_reset_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.RestartAlt,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(strings.resetButton)
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
              onClick = onDismiss,
              modifier = Modifier
                .height(48.dp)
                .testTag("photo_crop_cancel_button"),
            ) {
              Text(strings.cancelButton)
            }
            Button(
              onClick = { onSave(zoom, offsetX, offsetY) },
              modifier = Modifier
                .height(48.dp)
                .testTag("photo_crop_save_button"),
            ) {
              Text(strings.saveButton)
            }
          }
        }
      }
    }
  }
}
