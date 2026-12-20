package com.example.ui.components

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.canhub.cropper.CropImageContract
import com.canhub.cropper.CropImageContractOptions
import com.canhub.cropper.CropImageOptions
import com.canhub.cropper.CropImageView
import com.example.pdf.InvoicePdfGenerator
import kotlin.math.roundToInt

enum class CropPreset(
  val label: String,
  val ratio: Float?,
  val ratioX: Int = 1,
  val ratioY: Int = 1,
) {
  LOGO("1:1 Logo", 1f, 1, 1),
  SIGNATURE("3:1 Sign", 3f, 3, 1),
  BANNER("5:1 Banner", 5f, 5, 1),
  WIDE("4:1 Wide", 4f, 4, 1),
  FREE("Free", null, 1, 1),
}

internal data class CropSourceBounds(val left: Int, val top: Int, val width: Int, val height: Int)

/**
 * Deterministic source-bounds helper preserved for JVM crop-ratio verification tests.
 */
internal fun computeCropSourceBounds(
  sourceWidth: Int,
  sourceHeight: Int,
  cropFrameInView: Rect,
  viewSize: Size,
  zoom: Float,
  panOffset: Offset,
): CropSourceBounds {
  val srcW = sourceWidth.toFloat().coerceAtLeast(1f)
  val srcH = sourceHeight.toFloat().coerceAtLeast(1f)
  val baseScale = minOf(viewSize.width / srcW, viewSize.height / srcH).coerceAtLeast(0.001f)
  val totalScale = baseScale * zoom.coerceIn(1f, 6f)
  val drawnW = srcW * totalScale
  val drawnH = srcH * totalScale
  val imgLeft = (viewSize.width - drawnW) / 2f + panOffset.x
  val imgTop = (viewSize.height - drawnH) / 2f + panOffset.y

  val rawLeft = ((cropFrameInView.left - imgLeft) / totalScale).roundToInt()
  val rawTop = ((cropFrameInView.top - imgTop) / totalScale).roundToInt()
  val rawRight = ((cropFrameInView.right - imgLeft) / totalScale).roundToInt()
  val rawBottom = ((cropFrameInView.bottom - imgTop) / totalScale).roundToInt()

  val clampedLeft = rawLeft.coerceIn(0, (sourceWidth - 1).coerceAtLeast(0))
  val clampedTop = rawTop.coerceIn(0, (sourceHeight - 1).coerceAtLeast(0))
  val clampedRight = rawRight.coerceIn(clampedLeft + 1, sourceWidth)
  val clampedBottom = rawBottom.coerceIn(clampedTop + 1, sourceHeight)
  return CropSourceBounds(
    left = clampedLeft,
    top = clampedTop,
    width = (clampedRight - clampedLeft).coerceAtLeast(1),
    height = (clampedBottom - clampedTop).coerceAtLeast(1),
  )
}

internal fun buildLibraryCropOptions(
  title: String,
  preset: CropPreset,
  outputMaxWidthPx: Int = 1000,
): CropImageOptions =
  CropImageOptions(
    guidelines = CropImageView.Guidelines.ON,
    cropShape = CropImageView.CropShape.RECTANGLE,
    fixAspectRatio = preset.ratio != null,
    aspectRatioX = preset.ratioX,
    aspectRatioY = preset.ratioY,
    allowRotation = true,
    allowCounterRotation = true,
    allowFlipping = true,
    autoZoomEnabled = true,
    multiTouchEnabled = true,
    outputCompressFormat = Bitmap.CompressFormat.PNG,
    outputCompressQuality = 95,
    outputRequestWidth = outputMaxWidthPx.coerceIn(200, 1600),
    outputRequestHeight = outputMaxWidthPx.coerceIn(200, 1600),
    outputRequestSizeOptions = CropImageView.RequestSizeOptions.RESIZE_INSIDE,
    activityTitle = title,
    cropMenuCropButtonTitle = "Save Crop",
    imageSourceIncludeCamera = false,
    imageSourceIncludeGallery = true,
  )

/**
 * Production image upload & cropping flow powered by `com.vanniktech:android-image-cropper:4.7.0`.
 *
 * Lets users choose **either**:
 * 1. **Use Full Image** (no forced crop — preserves complete original image & aspect ratio), OR
 * 2. **Crop / Adjust** (opens the library cropper with pinch-zoom, drag, rotate, flip & aspect ratio presets).
 *
 * Used uniformly across every image-upload location in Karobar:
 * - Business Logo & Signature (`BusinessSetupScreen`, `SettingsScreen`)
 * - Invoice Header / Footer / Signature (`InvoiceSettingsScreen`, `CreateInvoiceScreen`)
 * - Product / Item Photo (`ItemsScreen`)
 */
@Composable
fun ImageCropperDialog(
  title: String,
  sourceUri: Uri,
  filePrefix: String,
  defaultPreset: CropPreset,
  outputMaxWidthPx: Int = 1000,
  onReplaceImage: (() -> Unit)? = null,
  onDismiss: () -> Unit,
  onCroppedSaved: (String) -> Unit,
  onError: (String) -> Unit,
) {
  val context = LocalContext.current
  var activePreset by remember(defaultPreset) { mutableStateOf(defaultPreset) }
  var showChoiceDialog by remember(sourceUri) { mutableStateOf(true) }

  val cropLauncher = rememberLauncherForActivityResult(CropImageContract()) { result ->
    if (result.isSuccessful) {
      val croppedUri = result.uriContent
      if (croppedUri == null) {
        onError("Cropper did not return an output image")
        onDismiss()
        return@rememberLauncherForActivityResult
      }
      InvoicePdfGenerator.validateAndImportImage(
        context = context,
        uri = croppedUri,
        filePrefix = filePrefix,
        maxWidthPx = outputMaxWidthPx,
      ).fold(
        onSuccess = { savedPath -> onCroppedSaved(savedPath) },
        onFailure = { err ->
          onError(err.message ?: "Failed to save cropped image")
          onDismiss()
        },
      )
    } else {
      val err = result.error
      if (err != null) {
        onError(err.message ?: "Unable to crop selected image")
      }
      onDismiss()
    }
  }

  if (showChoiceDialog) {
    AlertDialog(
      onDismissRequest = onDismiss,
      title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            "Use the complete original image as-is, or open the cropper to zoom, rotate & adjust aspect ratio.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            CropPreset.entries.forEach { preset ->
              FilterChip(
                selected = activePreset == preset,
                onClick = { activePreset = preset },
                label = { Text(preset.label, maxLines = 1, softWrap = false) },
                modifier = Modifier.testTag("crop_preset_${preset.name}"),
              )
            }
          }
          OutlinedButton(
            onClick = {
              showChoiceDialog = false
              InvoicePdfGenerator.validateAndImportImage(
                context = context,
                uri = sourceUri,
                filePrefix = "${filePrefix}_full",
                maxWidthPx = outputMaxWidthPx.coerceAtLeast(1200),
              ).fold(
                onSuccess = { savedPath -> onCroppedSaved(savedPath) },
                onFailure = { err ->
                  onError(err.message ?: "Unable to import full image")
                  onDismiss()
                },
              )
            },
            modifier = Modifier.fillMaxWidth().testTag("use_full_image_btn"),
          ) {
            Text("Use Full Image (No Crop)", maxLines = 1, softWrap = false)
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            showChoiceDialog = false
            cropLauncher.launch(
              CropImageContractOptions(
                uri = sourceUri,
                cropImageOptions = buildLibraryCropOptions(title, activePreset, outputMaxWidthPx),
              )
            )
          },
          modifier = Modifier.testTag("crop_apply_btn"),
        ) {
          Text("Crop / Adjust", maxLines = 1, softWrap = false)
        }
      },
      dismissButton = {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          if (onReplaceImage != null) {
            TextButton(onClick = onReplaceImage) { Text("Replace") }
          }
          TextButton(onClick = onDismiss, modifier = Modifier.testTag("crop_cancel_btn")) { Text("Cancel") }
        }
      },
    )
  }
}
