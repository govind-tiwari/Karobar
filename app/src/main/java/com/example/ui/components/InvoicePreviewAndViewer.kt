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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.UploadFile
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.data.local.BusinessEntity
import com.example.data.local.InvoiceWithLines
import com.example.data.local.PartyEntity
import com.example.domain.GstCalculator
import com.example.domain.InvoiceTheme
import com.example.domain.VoucherType
import com.example.pdf.InvoicePdfGenerator
import com.example.pdf.InvoiceRenderOptions
import java.io.File

/**
 * Single-source-of-truth live preview rendering through [InvoicePdfGenerator.renderThemePreviewBitmap].
 * Matches the generated PDF layout, header, footer, signature, logo, and theme accent directly.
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
  maxPreviewHeight: Dp = 360.dp,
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
    ) {
      InvoicePdfGenerator.renderThemePreviewBitmap(
        business = business,
        theme = theme,
        colorHex = colorHex,
        options = options,
        invoiceWithLines = invoiceWithLines,
        party = party,
        thermalWidthMm = thermalWidthMm,
        targetWidthPx = 680,
      )
    }

  val paperBadge =
    when {
      theme.isThermal -> "${thermalWidthMm}mm Roll"
      theme == InvoiceTheme.A5_LANDSCAPE -> "A5 Landscape"
      theme.isA5 -> "A5 Portrait"
      else -> "A4 Standard"
    }

  Surface(
    color = Color.White,
    shape = RoundedCornerShape(12.dp),
    border = BorderStroke(1.5.dp, accentColor.copy(alpha = 0.65f)),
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
          text = "LIVE PREVIEW • ${theme.displayName}",
          style = MaterialTheme.typography.labelMedium,
          fontWeight = FontWeight.Bold,
          color = accentColor,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(6.dp))
        StatusPill(
          text = paperBadge,
          containerColor = accentColor.copy(alpha = 0.12f),
          contentColor = accentColor,
        )
      }
      Surface(
        color = Color.White,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(0.8.dp, Color(0xFFE2E8F0)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Image(
          bitmap = previewBitmap.asImageBitmap(),
          contentDescription = "Live preview of ${theme.displayName} invoice theme for ${business.legalName}",
          contentScale = ContentScale.FillWidth,
          modifier = Modifier.fillMaxWidth().heightIn(max = maxPreviewHeight),
        )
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
          InvoicePdfGenerator.savePdfToDownloads(context, f, "${inv.invoiceNumber.replace(Regex("[^A-Za-z0-9_-]"), "_")}.pdf")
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
    Column(modifier = Modifier.fillMaxWidth().fillMaxHeight(0.9f).navigationBarsPadding()) {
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
            Icon(Icons.Filled.Close, contentDescription = "Close viewer")
          }
        },
        actions = {
          IconButton(
            onClick = { downloadPdf() },
            modifier = Modifier.testTag("pdf_viewer_download_btn"),
          ) {
            Icon(Icons.Filled.Download, contentDescription = "Download PDF")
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

      LazyColumn(
        modifier = Modifier.weight(1f).fillMaxWidth().background(Color(0xFFE2E8F0)),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        itemsIndexed(pages) { idx, pageBmp ->
          Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
            Surface(
              color = Color.White,
              shape = RoundedCornerShape(8.dp),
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
                text = "Page ${idx + 1} of ${pages.size}",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF475569),
                modifier = Modifier.padding(top = 4.dp).align(Alignment.CenterHorizontally),
              )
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
            Text("Download", maxLines = 1, overflow = TextOverflow.Ellipsis)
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
            Text("Share PDF", maxLines = 1, overflow = TextOverflow.Ellipsis)
          }
        }
      }
    }
  }
}

/**
 * Shared optional Header, Footer & Signature (Upload + Draw + Remove) editor used in both
 * [InvoiceSettingsScreen] and [CreateInvoiceScreen].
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
  collapsible: Boolean = false,
  initiallyExpanded: Boolean = true,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  var expanded by remember(collapsible, initiallyExpanded) { mutableStateOf(!collapsible || initiallyExpanded) }

  val headerImagePicker =
    rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
      if (uri != null) {
        InvoicePdfGenerator.validateAndImportImage(
          context = context,
          uri = uri,
          filePrefix = "inv_header",
          maxWidthPx = 1200,
        ).fold(
          onSuccess = { path -> onHeaderImageChange(path) },
          onFailure = { err -> onShowMessage(err.message ?: "Unable to load header image") },
        )
      }
    }

  val sigImagePicker =
    rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
      if (uri != null) {
        InvoicePdfGenerator.validateAndImportImage(
          context = context,
          uri = uri,
          filePrefix = "inv_sig",
          maxWidthPx = 800,
        ).fold(
          onSuccess = { path -> onSignaturePathChange(path) },
          onFailure = { err -> onShowMessage(err.message ?: "Unable to upload signature") },
        )
      }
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
          if (footerText.isNotBlank()) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
              TextButton(
                onClick = {
                  onFooterTextChange("")
                  onFooterEnabledChange(false)
                },
                modifier = Modifier.testTag("remove_footer_btn"),
              ) {
                Icon(Icons.Filled.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Remove Footer", color = MaterialTheme.colorScheme.error)
              }
            }
          }
        }

        HorizontalDivider()

        // C. Optional Signature Upload / Draw / Preview / Remove
        Text("Signature (Upload Image or Draw)", style = MaterialTheme.typography.titleSmall)
        val sigBmp = remember(signaturePath) {
          if (signaturePath.isNotBlank() && File(signaturePath).exists()) BitmapFactory.decodeFile(signaturePath) else null
        }
        if (sigBmp != null) {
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
            "No signature image selected. Upload a PNG/JPG/WebP (max 5 MB) or draw one.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
          OutlinedButton(
            onClick = { sigImagePicker.launch("image/*") },
            modifier = Modifier.weight(1f).testTag("upload_signature_btn"),
          ) {
            Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(if (sigBmp != null) "Replace" else "Upload", maxLines = 1, overflow = TextOverflow.Ellipsis)
          }
          OutlinedButton(
            onClick = onOpenSignaturePad,
            modifier = Modifier.weight(1f).testTag("draw_signature_btn"),
          ) {
            Icon(Icons.Filled.Draw, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Draw", maxLines = 1, overflow = TextOverflow.Ellipsis)
          }
          if (signaturePath.isNotBlank()) {
            TextButton(
              onClick = { onSignaturePathChange("") },
              modifier = Modifier.testTag("remove_signature_btn"),
            ) {
              Icon(Icons.Filled.DeleteOutline, contentDescription = "Remove signature", tint = MaterialTheme.colorScheme.error)
            }
          }
        }
      }
    }
  }
}
