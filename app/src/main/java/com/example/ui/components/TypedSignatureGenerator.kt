package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * Built-in offline signature typography presets using guaranteed Android system Typefaces.
 * Avoids bundling extra proprietary font files (zero licensing risk, minimal APK impact)
 * and always falls back safely to SERIF ITALIC if a device lacks a cursive font alias.
 */
enum class TypedSignatureStyle(
  val id: String,
  val label: String,
  val fontFamilyName: String,
  val styleFlags: Int,
  val skewX: Float,
  val letterSpacing: Float,
  val flourishType: Int,
) {
  CLASSIC_SCRIPT(
    id = "classic_script",
    label = "Classic Script",
    fontFamilyName = "cursive",
    styleFlags = Typeface.BOLD_ITALIC,
    skewX = -0.08f,
    letterSpacing = 0.01f,
    flourishType = 1,
  ),
  ELEGANT_SERIF(
    id = "elegant_serif",
    label = "Elegant Serif",
    fontFamilyName = "serif",
    styleFlags = Typeface.ITALIC,
    skewX = -0.14f,
    letterSpacing = 0.03f,
    flourishType = 2,
  ),
  MODERN_MINIMAL(
    id = "modern_minimal",
    label = "Modern Minimal",
    fontFamilyName = "sans-serif-light",
    styleFlags = Typeface.ITALIC,
    skewX = -0.06f,
    letterSpacing = 0.08f,
    flourishType = 2,
  ),
  BOLD_INK(
    id = "bold_ink",
    label = "Bold Ink",
    fontFamilyName = "cursive",
    styleFlags = Typeface.BOLD,
    skewX = -0.04f,
    letterSpacing = 0.0f,
    flourishType = 1,
  ),
  CALLIGRAPHY(
    id = "calligraphy",
    label = "Calligraphic",
    fontFamilyName = "serif",
    styleFlags = Typeface.BOLD_ITALIC,
    skewX = -0.18f,
    letterSpacing = 0.02f,
    flourishType = 3,
  ),
  ;

  companion object {
    fun fromId(id: String?): TypedSignatureStyle =
      entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: CLASSIC_SCRIPT
  }
}

/**
 * Shared single-source-of-truth renderer for decorative typed signatures.
 * Used identically by:
 * - [TypedSignatureGeneratorSheet] live preview
 * - Branding / Settings / Setup preview cards
 * - [com.example.pdf.InvoicePdfGenerator] live invoice preview & final exported PDF
 */
object TypedSignatureRenderer {

  const val MAX_SIGNATURE_LENGTH = 64

  val inkOptions: List<Pair<String, String>> = listOf(
    "#0F172A" to "Ink Black",
    "#1D4ED8" to "Royal Blue",
    "#3730A3" to "Indigo",
    "#334155" to "Slate",
  )

  fun normalizeText(raw: String): String =
    raw.replace('\r', ' ').replace('\n', ' ').trim().replace(Regex("\\s+"), " ").take(MAX_SIGNATURE_LENGTH)

  fun parseInkColor(hex: String?): Int {
    if (hex.isNullOrBlank()) return AndroidColor.parseColor("#0F172A")
    return runCatching { AndroidColor.parseColor(hex) }
      .getOrElse { AndroidColor.parseColor("#0F172A") }
  }

  fun resolveTypeface(style: TypedSignatureStyle): Typeface {
    val primary = runCatching { Typeface.create(style.fontFamilyName, style.styleFlags) }.getOrNull()
    return primary ?: runCatching { Typeface.create(Typeface.SERIF, Typeface.ITALIC) }.getOrNull() ?: Typeface.DEFAULT
  }

  /**
   * Computes the largest font size that fits [text] cleanly inside [maxWidth] x [maxHeight]
   * without clipping or overflowing. Purely deterministic for tests and PDF rendering.
   */
  fun computeFittedTextSize(
    text: String,
    maxWidth: Float,
    maxHeight: Float,
    measureWidth: (String, Float) -> Float,
  ): Float {
    val targetW = maxWidth.coerceAtLeast(16f)
    val targetH = maxHeight.coerceAtLeast(12f)
    var size = (targetH * 0.62f).coerceIn(10f, 72f)
    val minSize = 6.5f
    while (size > minSize && measureWidth(text, size) > targetW) {
      size -= 0.75f
    }
    return size.coerceAtLeast(minSize)
  }

  fun computeFittedTextSize(
    paint: Paint,
    text: String,
    maxWidth: Float,
    maxHeight: Float,
  ): Float = computeFittedTextSize(text, maxWidth, maxHeight) { s, sz ->
    paint.textSize = sz
    paint.measureText(s)
  }

  fun drawOnCanvas(
    canvas: Canvas,
    bounds: RectF,
    rawText: String,
    styleId: String?,
    colorHex: String? = "#0F172A",
  ) {
    val text = normalizeText(rawText)
    if (text.isEmpty() || bounds.width() <= 4f || bounds.height() <= 4f) return

    val style = TypedSignatureStyle.fromId(styleId)
    val ink = parseInkColor(colorHex)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = ink
      typeface = resolveTypeface(style)
      textSkewX = style.skewX
      letterSpacing = style.letterSpacing
      textAlign = Paint.Align.CENTER
    }

    val safeW = bounds.width() * 0.90f
    val safeH = bounds.height() * 0.74f
    val fittedSize = computeFittedTextSize(paint, text, safeW, safeH)
    paint.textSize = fittedSize

    val fm = paint.fontMetrics
    val flourishRoom = (bounds.height() * 0.16f).coerceIn(3f, 16f)
    val contentCenterY = bounds.top + (bounds.height() - flourishRoom) / 2f
    val baselineY = contentCenterY - (fm.ascent + fm.descent) / 2f
    val textWidth = paint.measureText(text).coerceAtMost(safeW)

    canvas.save()
    canvas.clipRect(bounds)
    canvas.drawText(text, bounds.centerX(), baselineY, paint)

    // Subtle pen flourish below the baseline scaled proportionally to text width
    val flourishHalfW = (textWidth * 0.56f).coerceAtLeast(bounds.width() * 0.22f).coerceAtMost(bounds.width() * 0.44f)
    val lineY = (baselineY + fm.descent + (flourishRoom * 0.22f)).coerceAtMost(bounds.bottom - 2f)
    val flourishPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = AndroidColor.argb(185, AndroidColor.red(ink), AndroidColor.green(ink), AndroidColor.blue(ink))
      this.style = Paint.Style.STROKE
      strokeCap = Paint.Cap.ROUND
      strokeWidth = (fittedSize * 0.045f).coerceIn(0.8f, 2.6f)
    }

    when (style.flourishType) {
      1 -> {
        val path = Path().apply {
          moveTo(bounds.centerX() - flourishHalfW, lineY + flourishRoom * 0.18f)
          quadTo(
            bounds.centerX(),
            lineY - flourishRoom * 0.28f,
            bounds.centerX() + flourishHalfW,
            lineY + flourishRoom * 0.05f,
          )
        }
        canvas.drawPath(path, flourishPaint)
      }
      3 -> {
        val path = Path().apply {
          moveTo(bounds.centerX() - flourishHalfW, lineY + flourishRoom * 0.08f)
          quadTo(
            bounds.centerX() - flourishHalfW * 0.25f,
            lineY - flourishRoom * 0.22f,
            bounds.centerX() + flourishHalfW * 0.85f,
            lineY + flourishRoom * 0.05f,
          )
        }
        canvas.drawPath(path, flourishPaint)
        flourishPaint.strokeWidth = flourishPaint.strokeWidth * 0.65f
        canvas.drawLine(
          bounds.centerX() - flourishHalfW * 0.45f,
          lineY + flourishRoom * 0.26f,
          bounds.centerX() + flourishHalfW * 0.35f,
          lineY + flourishRoom * 0.18f,
          flourishPaint,
        )
      }
      else -> {
        canvas.drawLine(
          bounds.centerX() - flourishHalfW * 0.9f,
          lineY + flourishRoom * 0.08f,
          bounds.centerX() + flourishHalfW * 0.9f,
          lineY + flourishRoom * 0.08f,
          flourishPaint,
        )
      }
    }
    canvas.restore()
  }

  fun renderPreviewBitmap(
    text: String,
    styleId: String?,
    colorHex: String? = "#0F172A",
    widthPx: Int = 600,
    heightPx: Int = 180,
  ): Bitmap {
    val bmp = Bitmap.createBitmap(widthPx.coerceAtLeast(100), heightPx.coerceAtLeast(48), Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    canvas.drawColor(AndroidColor.WHITE)
    val padX = widthPx * 0.05f
    val padY = heightPx * 0.10f
    drawOnCanvas(canvas, RectF(padX, padY, widthPx - padX, heightPx - padY), text, styleId, colorHex)
    return bmp
  }
}

/**
 * Interactive preview card used in Settings, Business Setup, and Invoice Branding forms
 * to show the exact saved typed signature (rendered via [TypedSignatureRenderer]).
 */
@Composable
fun TypedSignaturePreviewBox(
  text: String,
  styleId: String,
  colorHex: String,
  modifier: Modifier = Modifier,
) {
  val bmp = remember(text, styleId, colorHex) {
    if (text.isNotBlank()) TypedSignatureRenderer.renderPreviewBitmap(text, styleId, colorHex) else null
  }
  if (bmp != null) {
    Surface(
      color = Color.White,
      shape = RoundedCornerShape(8.dp),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      modifier = modifier,
    ) {
      Image(
        bitmap = bmp.asImageBitmap(),
        contentDescription = "Typed signature preview for $text",
        contentScale = ContentScale.Fit,
        modifier = Modifier.fillMaxSize().padding(6.dp),
      )
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TypedSignatureGeneratorSheet(
  initialText: String = "",
  initialStyleId: String = TypedSignatureStyle.CLASSIC_SCRIPT.id,
  initialColorHex: String = "#0F172A",
  onDismiss: () -> Unit,
  onSave: (text: String, styleId: String, colorHex: String) -> Unit,
  onClear: (() -> Unit)? = null,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var nameDraft by remember(initialText) { mutableStateOf(initialText) }
  var selectedStyle by remember(initialStyleId) { mutableStateOf(TypedSignatureStyle.fromId(initialStyleId)) }
  var selectedColorHex by remember(initialColorHex) {
    mutableStateOf(initialColorHex.ifBlank { "#0F172A" })
  }
  var showEmptyError by remember { mutableStateOf(false) }

  val cleanPreviewText = nameDraft.ifBlank { "Your Name" }
  val previewBmp = remember(cleanPreviewText, selectedStyle, selectedColorHex) {
    TypedSignatureRenderer.renderPreviewBitmap(cleanPreviewText, selectedStyle.id, selectedColorHex, 720, 210)
  }

  ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .navigationBarsPadding()
        .imePadding()
        .padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(Icons.Filled.TextFields, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Text("Type Your Signature", style = MaterialTheme.typography.titleLarge)
      }

      Text(
        "Decorative typed signature for invoice display. It is not a cryptographically verified or legally authenticated digital signature.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      OutlinedTextField(
        value = nameDraft,
        onValueChange = {
          nameDraft = it.take(TypedSignatureRenderer.MAX_SIGNATURE_LENGTH)
          if (showEmptyError && it.isNotBlank()) showEmptyError = false
        },
        label = { Text("Full Name or Signatory Text") },
        placeholder = { Text("e.g. Rajesh Kumar") },
        singleLine = true,
        isError = showEmptyError,
        supportingText = {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
              text = if (showEmptyError) "Enter a name to generate a signature" else "Editable anytime • Auto-fits long names",
              modifier = if (showEmptyError) Modifier.testTag("typed_sig_error_text") else Modifier,
            )
            Text("${nameDraft.length}/${TypedSignatureRenderer.MAX_SIGNATURE_LENGTH}")
          }
        },
        trailingIcon = {
          if (nameDraft.isNotEmpty()) {
            IconButton(onClick = { nameDraft = "" }) {
              Icon(Icons.Filled.Clear, contentDescription = "Clear signature text")
            }
          }
        },
        modifier = Modifier.fillMaxWidth().testTag("typed_sig_name_input"),
      )

      // Live Rendered Preview (identical engine to PDF)
      Surface(
        color = Color.White,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().height(118.dp).testTag("typed_sig_preview_box"),
      ) {
        Image(
          bitmap = previewBmp.asImageBitmap(),
          contentDescription = "Generated typed signature preview",
          contentScale = ContentScale.Fit,
          modifier = Modifier.fillMaxSize().padding(10.dp),
        )
      }

      // Style Presets
      Text("Signature Style", style = MaterialTheme.typography.titleSmall)
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        TypedSignatureStyle.entries.forEach { style ->
          FilterChip(
            selected = selectedStyle == style,
            onClick = { selectedStyle = style },
            label = { Text(style.label, maxLines = 1, softWrap = false) },
            modifier = Modifier.testTag("typed_sig_style_${style.id}"),
          )
        }
      }

      // Ink Color Selector
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text("Ink Color", style = MaterialTheme.typography.titleSmall)
        TypedSignatureRenderer.inkOptions.forEach { (hex, label) ->
          val swatch = Color(android.graphics.Color.parseColor(hex))
          val selected = selectedColorHex.equals(hex, ignoreCase = true)
          Box(
            modifier = Modifier
              .size(34.dp)
              .clip(CircleShape)
              .background(swatch)
              .border(
                width = if (selected) 2.5.dp else 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else Color.LightGray,
                shape = CircleShape,
              )
              .clickable { selectedColorHex = hex },
            contentAlignment = Alignment.Center,
          ) {
            if (selected) {
              Icon(
                Icons.Filled.Check,
                contentDescription = "$label selected",
                tint = Color.White,
                modifier = Modifier.size(16.dp),
              )
            }
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        if (onClear != null && initialText.isNotBlank()) {
          TextButton(
            onClick = {
              onClear()
              onDismiss()
            },
            modifier = Modifier.testTag("typed_sig_clear_btn"),
          ) {
            Icon(Icons.Filled.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Clear", color = MaterialTheme.colorScheme.error, maxLines = 1, softWrap = false)
          }
        }
        OutlinedButton(
          onClick = onDismiss,
          modifier = Modifier.weight(1f),
        ) {
          Text("Cancel", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
        }
        Button(
          onClick = {
            val cleaned = TypedSignatureRenderer.normalizeText(nameDraft)
            if (cleaned.isEmpty()) {
              showEmptyError = true
            } else {
              onSave(cleaned, selectedStyle.id, selectedColorHex)
            }
          },
          modifier = Modifier.weight(1.3f).testTag("typed_sig_save_btn"),
        ) {
          Text("Save Signature", fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
        }
      }
      Spacer(modifier = Modifier.height(6.dp))
    }
  }
}
