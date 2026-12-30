package com.example.ui.components

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import com.example.ui.theme.swipeDownToDismiss
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.example.data.local.BusinessEntity
import com.example.data.local.InvoiceWithLines
import com.example.data.local.PartyEntity
import com.example.domain.GstCalculator
import com.example.domain.InvoiceTheme
import com.example.domain.VoucherType
import com.example.pdf.InvoicePdfGenerator
import com.example.pdf.InvoiceRenderOptions
import com.example.ui.AppStrings
import java.io.File

/**
 * Single-source-of-truth live preview rendering through [InvoicePdfGenerator.renderThemePreviewBitmap].
 * Matches the generated PDF layout, pagination, header, footer, signature, logo, and theme accent directly.
 * Includes multi-page navigation and tap-to-inspect fullscreen pinch-zoom preview.
 */
@Composable
fun InvoiceThemeLivePreviewCard(
  business: BusinessEntity,
  theme: InvoiceTheme,
  colorHex: String,
  options: InvoiceRenderOptions = InvoiceRenderOptions(),
  invoiceWithLines: InvoiceWithLines? = null,
  party: PartyEntity? = null,
  thermalWidthMm: Int = 80,
  modifier: Modifier = Modifier,
  maxPreviewHeight: Dp = 420.dp,
  showZoomButton: Boolean = true,
  strings: AppStrings? = null,
) {
  val accentColor = remember(colorHex, theme) {
    val effectiveHex =
      when (theme) {
        InvoiceTheme.SIMPLE, InvoiceTheme.TALLY, InvoiceTheme.THERMAL -> "#111827"
        InvoiceTheme.LUXURY -> "#78350F"
        else -> colorHex.ifBlank { "#1E3A5F" }
      }
    runCatching { Color(android.graphics.Color.parseColor(effectiveHex)) }.getOrElse { Color(0xFF1E3A5F) }
  }
  val totalPages = remember(
    business.legalName,
    business.gstin,
    business.stateCode,
    business.address,
    business.phone,
    business.upiId,
    business.termsAndConditions,
    business.logoPath,
    business.signaturePath,
    business.invoiceSettingsJson,
    theme.id,
    colorHex,
    options,
    invoiceWithLines,
    party,
    thermalWidthMm,
  ) {
    InvoicePdfGenerator.countPreviewPages(
      business = business,
      theme = theme,
      colorHex = colorHex,
      options = options,
      invoiceWithLines = invoiceWithLines,
      party = party,
      thermalWidthMm = thermalWidthMm,
    )
  }
  var currentPageIndex by remember { mutableIntStateOf(0) }
  LaunchedEffect(totalPages) {
    if (currentPageIndex >= totalPages) currentPageIndex = (totalPages - 1).coerceAtLeast(0)
  }
  var showFullZoom by remember { mutableStateOf(false) }

  val previewBitmap =
    remember(
      business.legalName,
      business.gstin,
      business.stateCode,
      business.address,
      business.phone,
      business.upiId,
      business.termsAndConditions,
      business.logoPath,
      business.signaturePath,
      business.invoiceSettingsJson,
      theme.id,
      colorHex,
      options,
      invoiceWithLines,
      party,
      thermalWidthMm,
      currentPageIndex,
    ) {
      InvoicePdfGenerator.renderThemePreviewBitmap(
        business = business,
        theme = theme,
        colorHex = colorHex,
        options = options,
        invoiceWithLines = invoiceWithLines,
        party = party,
        thermalWidthMm = thermalWidthMm,
        targetWidthPx = 880,
        pageIndex = currentPageIndex,
      )
    }

  val paperBadge =
    when {
      theme.isThermal -> "${thermalWidthMm}mm Roll"
      theme == InvoiceTheme.A5_LANDSCAPE -> "A5 Landscape"
      theme.isA5 -> "A5 Portrait"
      else -> "A4 Standard"
    }

  if (showFullZoom) {
    ZoomableInvoicePreviewDialog(
      title = "${theme.displayName} • $paperBadge",
      business = business,
      theme = theme,
      colorHex = colorHex,
      options = options,
      invoiceWithLines = invoiceWithLines,
      party = party,
      thermalWidthMm = thermalWidthMm,
      totalPages = totalPages,
      initialPage = currentPageIndex,
      onDismiss = { showFullZoom = false },
      strings = strings,
    )
  }

  Surface(
    color = Color.White,
    shape = RoundedCornerShape(14.dp),
    border = BorderStroke(1.5.dp, accentColor.copy(alpha = 0.6f)),
    shadowElevation = 3.dp,
    modifier = modifier.fillMaxWidth().testTag("invoice_live_preview_card"),
  ) {
    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "${strings?.pdfLivePreview ?: "LIVE PREVIEW"} • ${theme.displayName}",
          style = MaterialTheme.typography.labelMedium,
          fontWeight = FontWeight.Bold,
          color = accentColor,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(6.dp))
        StatusPill(
          text = if (totalPages > 1) "$paperBadge • ${currentPageIndex + 1}/$totalPages" else paperBadge,
          containerColor = accentColor.copy(alpha = 0.12f),
          contentColor = accentColor,
        )
        if (showZoomButton) {
          IconButton(
            onClick = { showFullZoom = true },
            modifier = Modifier.size(48.dp).testTag("invoice_preview_fullscreen_btn"),
          ) {
            Icon(Icons.Filled.Fullscreen, contentDescription = "Inspect invoice fullscreen", tint = accentColor, modifier = Modifier.size(20.dp))
          }
        }
      }
      Surface(
        color = Color(0xFFE2E8F0),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(0.8.dp, Color(0xFFCBD5E1)),
        modifier = Modifier.fillMaxWidth().clickable { showFullZoom = true },
      ) {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 160.dp, max = maxPreviewHeight)
            .padding(8.dp),
          contentAlignment = Alignment.Center,
        ) {
          val bmpAspect = (previewBitmap.width.toFloat() / previewBitmap.height.toFloat().coerceAtLeast(1f)).coerceIn(0.35f, 2.2f)
          Surface(
            color = Color.White,
            shape = RoundedCornerShape(4.dp),
            shadowElevation = 4.dp,
            modifier = Modifier
              .heightIn(max = (maxPreviewHeight - 16.dp).coerceAtLeast(120.dp))
              .aspectRatio(bmpAspect, matchHeightConstraintsFirst = true),
          ) {
            Image(
              bitmap = previewBitmap.asImageBitmap(),
              contentDescription = "Live preview of ${theme.displayName} invoice theme for ${business.legalName}",
              contentScale = ContentScale.Fit,
              modifier = Modifier.fillMaxSize(),
            )
          }
        }
      }
      if (totalPages > 1) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          OutlinedButton(
            onClick = { if (currentPageIndex > 0) currentPageIndex-- },
            enabled = currentPageIndex > 0,
            modifier = Modifier.testTag("preview_prev_page_btn"),
          ) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = null, modifier = Modifier.size(16.dp))
            Text(strings?.pdfPrev ?: "Prev", maxLines = 1, softWrap = false)
          }
          Text(
            text = strings?.pdfPageOf?.let { String.format(it, currentPageIndex + 1, totalPages) }
              ?: "Page ${currentPageIndex + 1} of $totalPages",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          OutlinedButton(
            onClick = { if (currentPageIndex < totalPages - 1) currentPageIndex++ },
            enabled = currentPageIndex < totalPages - 1,
            modifier = Modifier.testTag("preview_next_page_btn"),
          ) {
            Text(strings?.pdfNext ?: "Next", maxLines = 1, softWrap = false)
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, modifier = Modifier.size(16.dp))
          }
        }
      }
    }
  }
}

/**
 * Full-screen pinch-to-zoom, pan & multi-page inspector for live invoice previews.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZoomableInvoicePreviewDialog(
  title: String,
  business: BusinessEntity,
  theme: InvoiceTheme,
  colorHex: String,
  options: InvoiceRenderOptions,
  invoiceWithLines: InvoiceWithLines?,
  party: PartyEntity?,
  thermalWidthMm: Int,
  totalPages: Int,
  initialPage: Int = 0,
  onDismiss: () -> Unit,
  strings: AppStrings? = null,
) {
  var pageIdx by remember { mutableIntStateOf(initialPage.coerceIn(0, (totalPages - 1).coerceAtLeast(0))) }
  var zoom by remember(pageIdx) { mutableFloatStateOf(1f) }
  var pan by remember(pageIdx) { mutableStateOf(Offset.Zero) }
  val transformState = rememberTransformableState { zoomChange, panChange, _ ->
    val nextZoom = (zoom * zoomChange).coerceIn(1f, 4f)
    zoom = nextZoom
    pan = if (nextZoom <= 1.01f) Offset.Zero else pan + panChange
  }
  val pageBmp = remember(business, theme, colorHex, options, invoiceWithLines, party, thermalWidthMm, pageIdx) {
    InvoicePdfGenerator.renderThemePreviewBitmap(
      business = business,
      theme = theme,
      colorHex = colorHex,
      options = options,
      invoiceWithLines = invoiceWithLines,
      party = party,
      thermalWidthMm = thermalWidthMm,
      targetWidthPx = 1120,
      pageIndex = pageIdx,
    )
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      modifier = Modifier
        .fillMaxSize()
        .swipeDownToDismiss(enabled = zoom <= 1.05f, onDismiss = onDismiss),
      color = Color(0xFF0F172A),
    ) {
      Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
        Box(modifier = Modifier.fillMaxWidth().padding(top = 8.dp), contentAlignment = Alignment.Center) {
          Box(
            modifier = Modifier
              .width(36.dp)
              .height(4.dp)
              .clip(RoundedCornerShape(2.dp))
              .background(Color.White.copy(alpha = 0.45f)),
          )
        }
        TopAppBar(
          title = { Text(title, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis) },
          navigationIcon = {
            IconButton(onClick = onDismiss) {
              Icon(Icons.Filled.Close, contentDescription = strings?.pdfClose ?: "Close zoom preview", tint = Color.White)
            }
          },
          actions = {
            IconButton(onClick = { zoom = (zoom - 0.5f).coerceAtLeast(1f); if (zoom <= 1.01f) pan = Offset.Zero }) {
              Icon(Icons.Filled.ZoomOut, contentDescription = "Zoom out", tint = Color.White)
            }
            IconButton(onClick = { zoom = (zoom + 0.5f).coerceAtMost(4f) }) {
              Icon(Icons.Filled.ZoomIn, contentDescription = "Zoom in", tint = Color.White)
            }
          },
          colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFF0F172A)),
        )
        Box(
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .background(Color(0xFF1E293B))
            .pointerInput(pageIdx) {
              detectTapGestures(onDoubleTap = {
                zoom = if (zoom > 1.5f) 1f else 2.2f
                pan = Offset.Zero
              })
            }
            .transformable(state = transformState)
            .padding(12.dp),
          contentAlignment = Alignment.Center,
        ) {
          Surface(
            color = Color.White,
            shape = RoundedCornerShape(4.dp),
            shadowElevation = 6.dp,
            modifier = Modifier.graphicsLayer {
              scaleX = zoom
              scaleY = zoom
              translationX = pan.x
              translationY = pan.y
            },
          ) {
            Image(
              bitmap = pageBmp.asImageBitmap(),
              contentDescription = "Fullscreen invoice page ${pageIdx + 1}",
              contentScale = ContentScale.Fit,
            )
          }
        }
        if (totalPages > 1) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            OutlinedButton(onClick = { if (pageIdx > 0) pageIdx-- }, enabled = pageIdx > 0) {
              Text(strings?.pdfPrev ?: "Prev", color = Color.White, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            }
            Text(
              strings?.pdfPageOf?.let { String.format(it, pageIdx + 1, totalPages) } ?: "Page ${pageIdx + 1} / $totalPages",
              color = Color.White,
              style = MaterialTheme.typography.labelLarge,
              maxLines = 1,
              softWrap = false,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f),
              textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            OutlinedButton(onClick = { if (pageIdx < totalPages - 1) pageIdx++ }, enabled = pageIdx < totalPages - 1) {
              Text(strings?.pdfNext ?: "Next", color = Color.White, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            }
          }
        }
      }
    }
  }
}

/**
 * In-app read-only PDF viewer dialog for viewing an invoice before sharing or downloading.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InvoicePdfViewerDialog(
  pdfFile: File?,
  business: BusinessEntity,
  party: PartyEntity?,
  invoiceWithLines: InvoiceWithLines,
  options: InvoiceRenderOptions,
  thermalWidthMm: Int,
  onDismiss: () -> Unit,
  onShowMessage: (String) -> Unit,
  strings: AppStrings? = null,
) {
  val context = LocalContext.current
  val inv = invoiceWithLines.invoice
  val vType = VoucherType.fromCode(inv.voucherType)
  val custom = remember(business, inv, options) {
    InvoicePdfGenerator.resolveCustomization(business, inv, options)
  }
  val pages =
    remember(pdfFile?.absolutePath, pdfFile?.lastModified(), custom, options) {
      val rendered = pdfFile?.let { InvoicePdfGenerator.renderPdfPageBitmaps(it, maxWidthPx = 1080) }.orEmpty()
      if (rendered.isNotEmpty()) rendered
      else {
        listOf(
          InvoicePdfGenerator.renderThemePreviewBitmap(
            business = business,
            theme = InvoiceTheme.fromId(custom.themeId),
            colorHex = custom.themeColorHex,
            options = options,
            invoiceWithLines = invoiceWithLines,
            party = party,
            thermalWidthMm = thermalWidthMm,
            targetWidthPx = 920,
          )
        )
      }
    }

  fun resolveOrCreatePdf(): Result<File> =
    pdfFile?.takeIf { it.exists() }?.let { Result.success(it) }
      ?: runCatching {
        InvoicePdfGenerator.generatePdfFile(
          context = context,
          business = business,
          party = party,
          invoiceWithLines = invoiceWithLines,
          theme = InvoiceTheme.fromId(custom.themeId),
          thermalWidthMm = thermalWidthMm,
          options = options,
        )
      }

  fun downloadPdf() {
    resolveOrCreatePdf()
      .fold(
        onSuccess = { f ->
          val readableName = InvoicePdfGenerator.buildDocumentFileName(business, inv)
          InvoicePdfGenerator.savePdfToDownloads(context, f, readableName)
            .fold(
              onSuccess = { path -> onShowMessage("Saved to $path") },
              onFailure = { err -> onShowMessage("Save failed: ${err.message}") },
            )
        },
        onFailure = { err -> onShowMessage("Save failed: ${err.message}") },
      )
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    dragHandle = null,
    shape = RectangleShape,
    containerColor = MaterialTheme.colorScheme.background,
  ) {
    Column(modifier = Modifier.fillMaxWidth().fillMaxHeight(0.9f).navigationBarsPadding().imePadding()) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .background(MaterialTheme.colorScheme.surface)
          .padding(top = 8.dp, bottom = 2.dp),
        contentAlignment = Alignment.Center,
      ) {
        Box(
          modifier = Modifier
            .width(36.dp)
            .height(4.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)),
        )
      }
      TopAppBar(
        windowInsets = WindowInsets(0),
        title = {
          Column {
            Text(inv.invoiceNumber, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
              "${pages.size} page(s) • ${InvoiceTheme.fromId(custom.themeId).displayName}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
            )
          }
        },
        navigationIcon = {
          IconButton(onClick = onDismiss, modifier = Modifier.testTag("pdf_viewer_close_btn")) {
            Icon(Icons.Filled.Close, contentDescription = strings?.pdfClose ?: "Close viewer")
          }
        },
        actions = {
          IconButton(
            onClick = { downloadPdf() },
            modifier = Modifier.testTag("pdf_viewer_download_btn"),
          ) {
            Icon(Icons.Filled.Download, contentDescription = strings?.pdfDownload ?: "Download PDF")
          }
          IconButton(
            onClick = {
              resolveOrCreatePdf().fold(
                onSuccess = { f ->
                  InvoicePdfGenerator.openExternalPdfViewer(context, f).onFailure { err ->
                    onShowMessage("No external PDF app: ${err.message}")
                  }
                },
                onFailure = { err -> onShowMessage("Unable to open PDF app: ${err.message}") },
              )
            },
          ) {
            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Open in PDF app")
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
      )

      var viewerZoom by remember { mutableFloatStateOf(1f) }
      var viewerPan by remember { mutableStateOf(Offset.Zero) }
      val viewerTransform = rememberTransformableState { zc, pc, _ ->
        val next = (viewerZoom * zc).coerceIn(1f, 3.5f)
        viewerZoom = next
        viewerPan = if (next <= 1.01f) Offset.Zero else viewerPan + pc
      }
      Box(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .background(Color(0xFFE2E8F0))
          .pointerInput(Unit) {
            detectTapGestures(onDoubleTap = {
              viewerZoom = if (viewerZoom > 1.5f) 1f else 2f
              viewerPan = Offset.Zero
            })
          }
          .transformable(state = viewerTransform),
      ) {
        LazyColumn(
          modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
              scaleX = viewerZoom
              scaleY = viewerZoom
              translationX = viewerPan.x
              translationY = viewerPan.y
            },
          userScrollEnabled = viewerZoom <= 1.01f,
          verticalArrangement = Arrangement.spacedBy(12.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          if (pages.isEmpty()) {
            item {
              KarobarSkeletonList(
                count = 2,
                cardHeight = 220.dp,
                modifier = Modifier.widthIn(max = 760.dp).padding(horizontal = 12.dp, vertical = 12.dp),
              )
            }
          }
          itemsIndexed(pages) { idx, pageBmp ->
            Column(
              modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              Surface(
                color = Color.White,
                shape = RoundedCornerShape(6.dp),
                shadowElevation = 4.dp,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Image(
                  bitmap = pageBmp.asImageBitmap(),
                  contentDescription = "Invoice page ${idx + 1}",
                  contentScale = ContentScale.FillWidth,
                  modifier = Modifier.fillMaxWidth(),
                )
              }
              if (pages.size > 1) {
                Text(
                  text = strings?.pdfPageOf?.let { String.format(it, idx + 1, pages.size) }
                    ?: "Page ${idx + 1} of ${pages.size}",
                  style = MaterialTheme.typography.labelSmall,
                  color = Color(0xFF475569),
                  modifier = Modifier.padding(top = 4.dp),
                )
              }
            }
          }
        }
      }

      Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp, shadowElevation = 6.dp) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          OutlinedButton(
            onClick = { downloadPdf() },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f).testTag("pdf_viewer_bottom_download_btn"),
          ) {
            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(strings?.pdfDownload ?: "Download", maxLines = 1, overflow = TextOverflow.Ellipsis)
          }
          Button(
            onClick = {
              resolveOrCreatePdf().fold(
                onSuccess = { f ->
                  runCatching {
                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", f)
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                      type = "application/pdf"
                      putExtra(Intent.EXTRA_STREAM, uri)
                      putExtra(Intent.EXTRA_SUBJECT, "${vType.label} ${inv.invoiceNumber} from ${business.legalName}")
                      putExtra(
                        Intent.EXTRA_TEXT,
                        "Dear ${inv.partyName}, please find attached ${vType.label} ${inv.invoiceNumber} for ${GstCalculator.formatInr(inv.grandTotalPaise)}.",
                      )
                      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(shareIntent, "Share ${vType.shortLabel} PDF"))
                  }.onFailure { err ->
                    onShowMessage("Share failed: ${err.message}")
                  }
                },
                onFailure = { err -> onShowMessage("Share failed: ${err.message}") },
              )
            },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f).testTag("pdf_viewer_share_btn"),
          ) {
            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(strings?.pdfSharePdf ?: "Share PDF", maxLines = 1, overflow = TextOverflow.Ellipsis)
          }
        }
      }
    }
  }
}

/**
 * Shared optional Header, Footer (Text + Image Banner) & Signature (Upload + Crop + Type + Draw + Remove)
 * editor used across [InvoiceSettingsScreen] and [CreateInvoiceScreen].
 */
@Composable
fun InvoiceBrandingCustomizationSection(
  headerEnabled: Boolean,
  onHeaderEnabledChange: (Boolean) -> Unit,
  headerText: String,
  onHeaderTextChange: (String) -> Unit,
  headerImagePath: String,
  onHeaderImageChange: (String) -> Unit,
  footerEnabled: Boolean,
  onFooterEnabledChange: (Boolean) -> Unit,
  footerText: String,
  onFooterTextChange: (String) -> Unit,
  signaturePath: String,
  onSignaturePathChange: (String) -> Unit,
  onOpenSignaturePad: () -> Unit,
  onShowMessage: (String) -> Unit,
  footerImagePath: String = "",
  onFooterImageChange: (String) -> Unit = {},
  signatureMode: String = "",
  typedSignatureText: String = "",
  typedSignatureStyle: String = TypedSignatureStyle.CLASSIC_SCRIPT.id,
  typedSignatureColorHex: String = "#0F172A",
  onSaveTypedSignature: ((text: String, styleId: String, colorHex: String) -> Unit)? = null,
  onClearTypedSignature: (() -> Unit)? = null,
  collapsible: Boolean = false,
  initiallyExpanded: Boolean = true,
  modifier: Modifier = Modifier,
) {
  var expanded by remember(collapsible, initiallyExpanded) { mutableStateOf(!collapsible || initiallyExpanded) }
  var pendingHeaderCropUri by remember { mutableStateOf<Uri?>(null) }
  var pendingFooterCropUri by remember { mutableStateOf<Uri?>(null) }
  var pendingSigCropUri by remember { mutableStateOf<Uri?>(null) }
  var showTypedSigSheet by remember { mutableStateOf(false) }

  val headerImagePicker =
    rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
      if (uri != null) pendingHeaderCropUri = uri
    }

  val footerImagePicker =
    rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
      if (uri != null) pendingFooterCropUri = uri
    }

  val sigImagePicker =
    rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
      if (uri != null) pendingSigCropUri = uri
    }

  pendingHeaderCropUri?.let { uri ->
    ImageCropperDialog(
      title = "Crop Header Banner",
      sourceUri = uri,
      filePrefix = "inv_header",
      defaultPreset = CropPreset.BANNER,
      outputMaxWidthPx = 1200,
      onReplaceImage = {
        pendingHeaderCropUri = null
        headerImagePicker.launch("image/*")
      },
      onDismiss = { pendingHeaderCropUri = null },
      onCroppedSaved = { path ->
        onHeaderImageChange(path)
        onHeaderEnabledChange(true)
        pendingHeaderCropUri = null
      },
      onError = { msg -> onShowMessage(msg) },
    )
  }

  pendingFooterCropUri?.let { uri ->
    ImageCropperDialog(
      title = "Crop Footer Banner",
      sourceUri = uri,
      filePrefix = "inv_footer",
      defaultPreset = CropPreset.BANNER,
      outputMaxWidthPx = 1200,
      onReplaceImage = {
        pendingFooterCropUri = null
        footerImagePicker.launch("image/*")
      },
      onDismiss = { pendingFooterCropUri = null },
      onCroppedSaved = { path ->
        onFooterImageChange(path)
        onFooterEnabledChange(true)
        pendingFooterCropUri = null
      },
      onError = { msg -> onShowMessage(msg) },
    )
  }

  pendingSigCropUri?.let { uri ->
    ImageCropperDialog(
      title = "Crop Signature",
      sourceUri = uri,
      filePrefix = "inv_sig",
      defaultPreset = CropPreset.SIGNATURE,
      outputMaxWidthPx = 800,
      onReplaceImage = {
        pendingSigCropUri = null
        sigImagePicker.launch("image/*")
      },
      onDismiss = { pendingSigCropUri = null },
      onCroppedSaved = { path ->
        onSignaturePathChange(path)
        pendingSigCropUri = null
      },
      onError = { msg -> onShowMessage(msg) },
    )
  }

  if (showTypedSigSheet && onSaveTypedSignature != null) {
    TypedSignatureGeneratorSheet(
      initialText = typedSignatureText,
      initialStyleId = typedSignatureStyle.ifBlank { TypedSignatureStyle.CLASSIC_SCRIPT.id },
      initialColorHex = typedSignatureColorHex.ifBlank { "#0F172A" },
      onDismiss = { showTypedSigSheet = false },
      onSave = { text, styleId, colorHex ->
        onSaveTypedSignature(text, styleId, colorHex)
        showTypedSigSheet = false
      },
      onClear = onClearTypedSignature,
    )
  }

  FlobizSectionCard(modifier = modifier.fillMaxWidth()) {
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .then(if (collapsible) Modifier.clickable { expanded = !expanded } else Modifier),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text("Header, Footer & Signature (Optional)", style = MaterialTheme.typography.titleMedium)
          Text(
            "Customize optional invoice header banner, footer note & uploaded signature",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        if (collapsible) {
          Icon(
            if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
            contentDescription = "Toggle Header Footer Signature",
          )
        }
      }

      if (expanded) {
        HorizontalDivider()

        // A. Optional Custom Header
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Enable Custom Header", style = MaterialTheme.typography.titleSmall)
            Text("Add a top banner text or image above the invoice title", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
          Switch(
            checked = headerEnabled,
            onCheckedChange = onHeaderEnabledChange,
            modifier = Modifier.testTag("toggle_custom_header_switch"),
          )
        }
        if (headerEnabled) {
          OutlinedTextField(
            value = headerText,
            onValueChange = { onHeaderTextChange(it.take(240)) },
            label = { Text("Custom Header Text / Tagline (Optional)") },
            placeholder = { Text("e.g. Authorized Distributor • ISO 9001:2015 Certified") },
            maxLines = 2,
            modifier = Modifier.fillMaxWidth().testTag("custom_header_text_input"),
          )
          val headerBmp = remember(headerImagePath) {
            if (headerImagePath.isNotBlank() && File(headerImagePath).exists()) BitmapFactory.decodeFile(headerImagePath) else null
          }
          if (headerBmp != null) {
            Surface(
              color = Color.White,
              shape = RoundedCornerShape(8.dp),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Image(
                bitmap = headerBmp.asImageBitmap(),
                contentDescription = "Custom header banner preview",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxWidth().height(70.dp).padding(6.dp),
              )
            }
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
              onClick = { headerImagePicker.launch("image/*") },
              modifier = Modifier.weight(1f).testTag("upload_header_image_btn"),
            ) {
              Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text(if (headerImagePath.isNotBlank()) "Replace Image" else "Header Image", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (headerImagePath.isNotBlank() || headerText.isNotBlank()) {
              TextButton(
                onClick = {
                  onHeaderImageChange("")
                  onHeaderTextChange("")
                  onHeaderEnabledChange(false)
                },
                modifier = Modifier.testTag("remove_header_btn"),
              ) {
                Icon(Icons.Filled.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Remove", color = MaterialTheme.colorScheme.error)
              }
            }
          }
        }

        HorizontalDivider()

        // B. Optional Custom Footer
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Enable Custom Footer", style = MaterialTheme.typography.titleSmall)
            Text("Print a custom footer note above the page number", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
          Switch(
            checked = footerEnabled,
            onCheckedChange = onFooterEnabledChange,
            modifier = Modifier.testTag("toggle_custom_footer_switch"),
          )
        }
        if (footerEnabled) {
          OutlinedTextField(
            value = footerText,
            onValueChange = { onFooterTextChange(it.take(240)) },
            label = { Text("Custom Footer Note") },
            placeholder = { Text("e.g. Subject to Mumbai Jurisdiction • E.&O.E.") },
            maxLines = 2,
            modifier = Modifier.fillMaxWidth().testTag("custom_footer_text_input"),
          )
          val footerBmp = remember(footerImagePath) {
            if (footerImagePath.isNotBlank() && File(footerImagePath).exists()) BitmapFactory.decodeFile(footerImagePath) else null
          }
          if (footerBmp != null) {
            Surface(
              color = Color.White,
              shape = RoundedCornerShape(8.dp),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
              modifier = Modifier.fillMaxWidth().testTag("footer_image_preview_box"),
            ) {
              Image(
                bitmap = footerBmp.asImageBitmap(),
                contentDescription = "Custom footer banner preview",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxWidth().height(70.dp).padding(6.dp),
              )
            }
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
              onClick = { footerImagePicker.launch("image/*") },
              modifier = Modifier.weight(1f).testTag("upload_footer_image_btn"),
            ) {
              Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text(if (footerImagePath.isNotBlank()) "Replace Footer" else "Footer Image", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            }
            if (footerImagePath.isNotBlank() || footerText.isNotBlank()) {
              TextButton(
                onClick = {
                  onFooterImageChange("")
                  onFooterTextChange("")
                  onFooterEnabledChange(false)
                },
                modifier = Modifier.testTag("remove_footer_btn"),
              ) {
                Icon(Icons.Filled.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Remove", color = MaterialTheme.colorScheme.error, maxLines = 1, softWrap = false)
              }
            }
          }
        }

        HorizontalDivider()

        // C. Optional Signature Upload / Type / Draw / Preview / Remove
        Text("Signature (Upload, Type, or Draw)", style = MaterialTheme.typography.titleSmall)
        val useTypedPreview =
          (signatureMode.equals("TYPED", ignoreCase = true) && typedSignatureText.isNotBlank()) ||
            (signaturePath.isBlank() && typedSignatureText.isNotBlank())
        val sigBmp = remember(signaturePath) {
          if (signaturePath.isNotBlank() && File(signaturePath).exists()) BitmapFactory.decodeFile(signaturePath) else null
        }
        if (useTypedPreview) {
          TypedSignaturePreviewBox(
            text = typedSignatureText,
            styleId = typedSignatureStyle,
            colorHex = typedSignatureColorHex,
            modifier = Modifier.fillMaxWidth().height(84.dp).testTag("typed_signature_active_preview"),
          )
          Text(
            "Typed style: ${TypedSignatureStyle.fromId(typedSignatureStyle).label} • Decorative display signature",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        } else if (sigBmp != null) {
          Surface(
            color = Color.White,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth().testTag("signature_preview_box"),
          ) {
            Box(modifier = Modifier.fillMaxWidth().height(84.dp).padding(8.dp), contentAlignment = Alignment.Center) {
              Image(
                bitmap = sigBmp.asImageBitmap(),
                contentDescription = "Signature preview",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(4.dp)),
              )
            }
          }
        } else {
          Text(
            "No signature selected. Upload a PNG/JPG/WebP (max 5 MB), type your name, or draw one.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        val sigBtnPad = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 10.dp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
          OutlinedButton(
            onClick = { sigImagePicker.launch("image/*") },
            contentPadding = sigBtnPad,
            modifier = Modifier.weight(1f).testTag("upload_signature_btn"),
          ) {
            Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(3.dp))
            Text(if (sigBmp != null) "Replace" else "Upload", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
          }
          if (onSaveTypedSignature != null) {
            OutlinedButton(
              onClick = { showTypedSigSheet = true },
              contentPadding = sigBtnPad,
              modifier = Modifier.weight(1f).testTag("type_signature_btn"),
            ) {
              Icon(Icons.Filled.EditNote, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(3.dp))
              Text(if (useTypedPreview) "Edit Type" else "Type", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            }
          }
          OutlinedButton(
            onClick = onOpenSignaturePad,
            contentPadding = sigBtnPad,
            modifier = Modifier.weight(1f).testTag("draw_signature_btn"),
          ) {
            Icon(Icons.Filled.Draw, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(3.dp))
            Text("Draw", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
          }
        }
        if (signaturePath.isNotBlank() || typedSignatureText.isNotBlank()) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(
              onClick = {
                if (useTypedPreview && onClearTypedSignature != null) onClearTypedSignature()
                onSignaturePathChange("")
              },
              modifier = Modifier.testTag("remove_signature_btn"),
            ) {
              Icon(Icons.Filled.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("Remove Signature", color = MaterialTheme.colorScheme.error, maxLines = 1, softWrap = false)
            }
          }
        }
      }
    }
  }
}
