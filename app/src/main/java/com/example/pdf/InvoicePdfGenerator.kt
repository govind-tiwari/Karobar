package com.example.pdf

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.data.local.BusinessEntity
import com.example.data.local.InvoiceEntity
import com.example.data.local.InvoiceLineEntity
import com.example.data.local.InvoiceWithLines
import com.example.data.local.ItemEntity
import com.example.data.local.PartyEntity
import com.example.data.local.PaymentEntity
import com.example.domain.BusinessConfigCodec
import com.example.domain.GstCalculator
import com.example.domain.InvoiceExtendedConfig
import com.example.domain.InvoiceTheme
import com.example.domain.PartyLedgerRow
import com.example.domain.SupplyType
import com.example.domain.SupportedCurrencies
import com.example.domain.VoucherType
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class InvoiceRenderOptions(
  val showHsn: Boolean = true,
  val showBank: Boolean = true,
  val showSignature: Boolean = true,
  val showFreeQty: Boolean = false,
  val includeBalanceDue: Boolean = true,
  val languageCode: String = "en",
  val headerEnabledOverride: Boolean? = null,
  val headerTextOverride: String? = null,
  val headerImagePathOverride: String? = null,
  val footerEnabledOverride: Boolean? = null,
  val footerTextOverride: String? = null,
  val signaturePathOverride: String? = null,
)

data class ResolvedInvoiceCustomization(
  val headerEnabled: Boolean,
  val headerText: String,
  val headerImagePath: String,
  val footerEnabled: Boolean,
  val footerText: String,
  val showSignature: Boolean,
  val signaturePath: String,
  val themeId: String,
  val themeColorHex: String,
  val copyLabel: String,
)

internal data class PdfLabels(
  val item: String,
  val qty: String,
  val rate: String,
  val tax: String,
  val total: String,
  val subtotal: String,
  val discount: String,
  val grandTotal: String,
  val paid: String,
  val balanceDue: String,
)

internal fun pdfLabelsFor(lang: String): PdfLabels =
  when (lang) {
    "hi" -> PdfLabels("आइटम", "मात्रा", "दर", "कर", "कुल", "कर योग्य योग", "छूट", "कुल राशि (INR)", "भुगतान", "शेष देय")
    "gu" -> PdfLabels("આઇટમ", "જથ્થો", "ભાવ", "ટેક્સ", "કુલ", "કરપાત્ર કુલ", "ડિસ્કાઉન્ટ", "કુલ રકમ (INR)", "ચૂકવેલ", "બાકી રકમ")
    "hig" -> PdfLabels("Item", "Qty", "Rate", "Tax", "Total", "Taxable Subtotal", "Discount", "GRAND TOTAL (INR)", "Paid", "Baaki Balance")
    else -> PdfLabels("Item", "Qty", "Rate", "Tax", "Total", "Taxable Subtotal", "Discount", "GRAND TOTAL (INR)", "Paid", "Balance Due")
  }

object InvoicePdfGenerator {

  const val MAX_UPLOAD_IMAGE_BYTES = 5 * 1024 * 1024

  fun validateAndImportImage(
    context: Context,
    uri: Uri,
    filePrefix: String,
    maxWidthPx: Int = 900,
  ): Result<String> {
    return try {
      val mime = context.contentResolver.getType(uri)?.lowercase(Locale.ENGLISH).orEmpty()
      val allowedMimes = setOf("image/png", "image/jpeg", "image/jpg", "image/webp")
      if (mime.isNotBlank() && mime !in allowedMimes) {
        return Result.failure(IllegalArgumentException("Unsupported format ($mime). Use PNG, JPG, or WebP."))
      }
      val bytes =
        context.contentResolver.openInputStream(uri)?.use { input ->
          val bos = ByteArrayOutputStream()
          val buf = ByteArray(16 * 1024)
          var total = 0
          while (true) {
            val read = input.read(buf)
            if (read <= 0) break
            total += read
            if (total > MAX_UPLOAD_IMAGE_BYTES) {
              return Result.failure(IllegalArgumentException("File exceeds 5 MB limit. Choose a smaller image."))
            }
            bos.write(buf, 0, read)
          }
          bos.toByteArray()
        } ?: return Result.failure(IllegalArgumentException("Unable to read selected file"))

      if (bytes.isEmpty()) {
        return Result.failure(IllegalArgumentException("Selected image file is empty"))
      }
      if (!hasSupportedImageSignature(bytes)) {
        return Result.failure(IllegalArgumentException("Unsupported or corrupted image file. Select a valid PNG, JPG, or WebP."))
      }

      val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
      if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
        return Result.failure(IllegalArgumentException("Invalid or corrupted image file"))
      }

      var sample = 1
      while ((bounds.outWidth / sample) > maxWidthPx * 2 || (bounds.outHeight / sample) > maxWidthPx * 2) {
        sample *= 2
      }
      val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
      val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
        ?: return Result.failure(IllegalArgumentException("Unable to decode image"))

      val finalBmp =
        if (decoded.width > maxWidthPx) {
          val targetH = ((decoded.height.toFloat() / decoded.width.toFloat()) * maxWidthPx).toInt().coerceAtLeast(1)
          Bitmap.createScaledBitmap(decoded, maxWidthPx, targetH, true).also {
            if (it !== decoded) decoded.recycle()
          }
        } else {
          decoded
        }

      val dir = File(context.filesDir, "branding").apply { mkdirs() }
      val out = File(dir, "${filePrefix}_${System.currentTimeMillis() % 100000}.png")
      FileOutputStream(out).use { fos ->
        finalBmp.compress(Bitmap.CompressFormat.PNG, 95, fos)
      }
      finalBmp.recycle()
      Result.success(out.absolutePath)
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  private fun hasSupportedImageSignature(bytes: ByteArray): Boolean {
    if (bytes.size < 4) return false
    val isPng =
      bytes.size >= 8 &&
        bytes[0] == 0x89.toByte() &&
        bytes[1] == 0x50.toByte() &&
        bytes[2] == 0x4E.toByte() &&
        bytes[3] == 0x47.toByte()
    val isJpg = bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() && bytes[2] == 0xFF.toByte()
    val isWebp =
      bytes.size >= 12 &&
        bytes[0] == 'R'.code.toByte() &&
        bytes[1] == 'I'.code.toByte() &&
        bytes[2] == 'F'.code.toByte() &&
        bytes[3] == 'F'.code.toByte() &&
        bytes[8] == 'W'.code.toByte() &&
        bytes[9] == 'E'.code.toByte() &&
        bytes[10] == 'B'.code.toByte() &&
        bytes[11] == 'P'.code.toByte()
    val isGif =
      bytes.size >= 6 &&
        bytes[0] == 'G'.code.toByte() &&
        bytes[1] == 'I'.code.toByte() &&
        bytes[2] == 'F'.code.toByte()
    val isBmp = bytes[0] == 'B'.code.toByte() && bytes[1] == 'M'.code.toByte()
    val isHeif =
      bytes.size >= 12 &&
        bytes[4] == 'f'.code.toByte() &&
        bytes[5] == 't'.code.toByte() &&
        bytes[6] == 'y'.code.toByte() &&
        bytes[7] == 'p'.code.toByte()
    return isPng || isJpg || isWebp || isGif || isBmp || isHeif
  }

  fun fitAspectRect(
    srcW: Int,
    srcH: Int,
    box: RectF,
    alignRight: Boolean = false,
    alignCenter: Boolean = false,
  ): RectF {
    if (srcW <= 0 || srcH <= 0) return box
    val boxW = box.width()
    val boxH = box.height()
    val scale = minOf(boxW / srcW.toFloat(), boxH / srcH.toFloat())
    val drawW = srcW * scale
    val drawH = srcH * scale
    val left =
      when {
        alignRight -> box.right - drawW
        alignCenter -> box.left + (boxW - drawW) / 2f
        else -> box.left
      }
    val top = box.top + (boxH - drawH) / 2f
    return RectF(left, top, left + drawW, top + drawH)
  }

  fun resolveCustomization(
    business: BusinessEntity,
    invoice: InvoiceEntity?,
    options: InvoiceRenderOptions = InvoiceRenderOptions(),
  ): ResolvedInvoiceCustomization {
    val bizCfg = BusinessConfigCodec.parseInvoiceConfig(business.invoiceSettingsJson)
    val invCfg =
      if (invoice != null && invoice.customColumnsJson.isNotBlank()) {
        BusinessConfigCodec.parseInvoiceConfig(invoice.customColumnsJson)
      } else {
        InvoiceExtendedConfig()
      }
    val hasPerInv = invoice != null && invoice.customColumnsJson.isNotBlank()
    val headerEnabled =
      options.headerEnabledOverride
        ?: if (hasPerInv) invCfg.customHeaderEnabled else bizCfg.customHeaderEnabled
    val headerText =
      options.headerTextOverride
        ?: invCfg.customHeaderText.ifBlank { bizCfg.customHeaderText }
    val headerImg =
      options.headerImagePathOverride
        ?: invCfg.customHeaderImagePath.ifBlank { bizCfg.customHeaderImagePath }
    val footerEnabled =
      options.footerEnabledOverride
        ?: if (hasPerInv) invCfg.customFooterEnabled else bizCfg.customFooterEnabled
    val footerText =
      options.footerTextOverride
        ?: invCfg.customFooterText.ifBlank { bizCfg.customFooterText }
    val sigRemoved = hasPerInv && invCfg.signatureRemoved
    val sigPath =
      when {
        sigRemoved -> ""
        !options.signaturePathOverride.isNullOrBlank() -> options.signaturePathOverride
        invCfg.signatureImagePathOverride.isNotBlank() -> invCfg.signatureImagePathOverride
        else -> business.signaturePath
      }
    return ResolvedInvoiceCustomization(
      headerEnabled = headerEnabled,
      headerText = headerText,
      headerImagePath = headerImg,
      footerEnabled = footerEnabled,
      footerText = footerText,
      showSignature = options.showSignature && !sigRemoved,
      signaturePath = sigPath,
      themeId = invCfg.themeIdOverride.ifBlank { business.selectedThemeId },
      themeColorHex = invCfg.themeColorHexOverride.ifBlank { business.themeColorHex },
      copyLabel = invCfg.invoiceCopyLabel.ifBlank { bizCfg.invoiceCopyLabel },
    )
  }

  fun openExternalPdfViewer(context: Context, file: File): Result<Unit> =
    try {
      val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
      val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, "application/pdf")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
      context.startActivity(Intent.createChooser(intent, "Open Invoice PDF"))
      Result.success(Unit)
    } catch (e: Exception) {
      Result.failure(e)
    }

  fun savePdfToDownloads(context: Context, sourceFile: File, displayName: String = sourceFile.name): Result<String> =
    try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val cv = ContentValues().apply {
          put(MediaStore.Downloads.DISPLAY_NAME, displayName)
          put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
          put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Karobar")
        }
        val resolver = context.contentResolver
        val destUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv)
          ?: return Result.failure(IllegalStateException("Unable to create Downloads entry"))
        resolver.openOutputStream(destUri)?.use { out ->
          sourceFile.inputStream().use { inp -> inp.copyTo(out) }
        }
        Result.success("Downloads/Karobar/$displayName")
      } else {
        @Suppress("DEPRECATION")
        val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "Karobar").apply { mkdirs() }
        val dest = File(dir, displayName)
        sourceFile.copyTo(dest, overwrite = true)
        Result.success(dest.absolutePath)
      }
    } catch (e: Exception) {
      Result.failure(e)
    }

  fun renderPdfPageBitmaps(file: File, maxWidthPx: Int = 1080): List<Bitmap> {
    if (!file.exists()) return emptyList()
    return try {
      val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
      pfd.use { fd ->
        PdfRenderer(fd).use { renderer ->
          val list = mutableListOf<Bitmap>()
          for (i in 0 until renderer.pageCount.coerceAtMost(8)) {
            renderer.openPage(i).use { page ->
              val scale = (maxWidthPx.toFloat() / page.width.coerceAtLeast(1)).coerceAtMost(2.5f)
              val w = (page.width * scale).toInt().coerceAtLeast(1)
              val h = (page.height * scale).toInt().coerceAtLeast(1)
              val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
              bmp.eraseColor(Color.WHITE)
              page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
              list += bmp
            }
          }
          list
        }
      }
    } catch (_: Throwable) {
      emptyList()
    }
  }

  fun samplePreviewInvoice(business: BusinessEntity): Pair<PartyEntity, InvoiceWithLines> {
    val stateCode = business.stateCode.ifBlank { "27" }
    val stateName = business.stateName.ifBlank { "Maharashtra" }
    val party = PartyEntity(
      id = "preview_party",
      userId = business.userId,
      businessId = business.id,
      name = "Shree Ganesh Traders",
      phone = "9876543210",
      gstin = "${stateCode}AABCS1429B1Z5",
      stateCode = stateCode,
      stateName = stateName,
      billingAddress = "42 Market Yard, $stateName",
    )
    val prefix = business.invoicePrefix.ifBlank { "INV-" }
    val inv = InvoiceEntity(
      id = "preview_inv",
      userId = business.userId,
      businessId = business.id,
      partyId = party.id,
      partyName = party.name,
      partyGstin = party.gstin,
      partyStateCode = stateCode,
      invoiceNumber = "${prefix}${business.nextInvoiceNumber.toString().padStart(3, '0')}",
      invoiceSeq = business.nextInvoiceNumber,
      invoiceDateMs = System.currentTimeMillis(),
      dueDateMs = System.currentTimeMillis() + 15L * 86_400_000L,
      supplyType = SupplyType.INTRA_STATE.name,
      gstInvoice = business.gstRegistered && business.gstRegType == "REGULAR",
      subtotalPaise = 200_000L,
      discountPaise = 0L,
      additionalChargesPaise = 0L,
      cgstPaise = if (business.gstRegistered && business.gstRegType == "REGULAR") 18_000L else 0L,
      sgstPaise = if (business.gstRegistered && business.gstRegType == "REGULAR") 18_000L else 0L,
      igstPaise = 0L,
      roundOffPaise = 0L,
      grandTotalPaise = if (business.gstRegistered && business.gstRegType == "REGULAR") 236_000L else 200_000L,
      paidPaise = 100_000L,
      status = "PARTIAL",
      notes = "Thank you for your business!",
    )
    val lines = listOf(
      InvoiceLineEntity(
        id = "p_l1",
        invoiceId = inv.id,
        itemId = "it1",
        name = "LED Flood Light 50W",
        hsnSac = "9405",
        unit = "PCS",
        qtyMilli = 2_000L,
        ratePaise = 75_000L,
        discountPaise = 0L,
        taxRateBps = 1800,
        freeQtyMilli = 1_000L,
        taxablePaise = 150_000L,
        cgstPaise = 13_500L,
        sgstPaise = 13_500L,
        igstPaise = 0L,
        totalPaise = if (inv.gstInvoice) 177_000L else 150_000L,
      ),
      InvoiceLineEntity(
        id = "p_l2",
        invoiceId = inv.id,
        itemId = "it2",
        name = "Copper Wire 1.5mm",
        hsnSac = "8544",
        unit = "COIL",
        qtyMilli = 1_000L,
        ratePaise = 50_000L,
        discountPaise = 0L,
        taxRateBps = 1800,
        taxablePaise = 50_000L,
        cgstPaise = 4_500L,
        sgstPaise = 4_500L,
        igstPaise = 0L,
        totalPaise = if (inv.gstInvoice) 59_000L else 50_000L,
      ),
    )
    return party to InvoiceWithLines(inv, lines)
  }

  /**
   * Renders an offscreen preview bitmap using the exact same [drawPage] PDF layout engine.
   * Ensures 100% visual consistency between Theme Preview and exported PDFs without disk I/O.
   */
  fun renderThemePreviewBitmap(
    business: BusinessEntity,
    theme: InvoiceTheme,
    colorHex: String = business.themeColorHex,
    options: InvoiceRenderOptions = InvoiceRenderOptions(),
    invoiceWithLines: InvoiceWithLines? = null,
    party: PartyEntity? = null,
    thermalWidthMm: Int = 80,
    targetWidthPx: Int = 680,
  ): Bitmap {
    val (sampleP, sampleIwl) = rememberSampleIfNeeded(business, party, invoiceWithLines)
    val effectiveBiz = business.copy(selectedThemeId = theme.id, themeColorHex = colorHex)
    val (pageW, pageH) = resolvePageDimensions(theme, thermalWidthMm)
    val outW = targetWidthPx.coerceIn(320, 1200)
    val scale = outW.toFloat() / pageW.toFloat()
    val outH = (pageH * scale).toInt().coerceAtLeast(240)
    val bmp = Bitmap.createBitmap(outW, outH, Bitmap.Config.RGB_565)
    val canvas = Canvas(bmp)
    canvas.drawColor(Color.WHITE)
    canvas.save()
    canvas.scale(scale, scale)
    val maxLinesPerPage = if (theme.isThermal) 40 else if (theme.isA5) 10 else 16
    drawPage(
      canvas = canvas,
      pageW = pageW,
      pageH = pageH,
      business = effectiveBiz,
      party = sampleP,
      data = sampleIwl,
      chunkLines = sampleIwl.lines.take(maxLinesPerPage),
      theme = theme,
      isFirstPage = true,
      isLastPage = true,
      pageNumber = 1,
      totalPages = 1,
      options = options,
    )
    canvas.restore()
    return bmp
  }

  private fun rememberSampleIfNeeded(
    business: BusinessEntity,
    party: PartyEntity?,
    invoiceWithLines: InvoiceWithLines?,
  ): Pair<PartyEntity?, InvoiceWithLines> {
    if (invoiceWithLines != null) return party to invoiceWithLines
    val (sp, si) = samplePreviewInvoice(business)
    return sp to si
  }

  fun generateAndShareInvoice(
    context: Context,
    business: BusinessEntity,
    party: PartyEntity?,
    invoiceWithLines: InvoiceWithLines,
    themeOverride: InvoiceTheme? = null,
    thermalWidthMm: Int = 80,
    options: InvoiceRenderOptions = InvoiceRenderOptions(),
  ): Result<Uri> {
    return try {
      val custom = resolveCustomization(business, invoiceWithLines.invoice, options)
      val theme = themeOverride ?: InvoiceTheme.fromId(custom.themeId)
      val file = generatePdfFile(context, business, party, invoiceWithLines, theme, thermalWidthMm, options)
      val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
      val vType = VoucherType.fromCode(invoiceWithLines.invoice.voucherType)
      val shareIntent =
        Intent(Intent.ACTION_SEND).apply {
          type = "application/pdf"
          putExtra(Intent.EXTRA_STREAM, uri)
          putExtra(
            Intent.EXTRA_SUBJECT,
            "${vType.label} ${invoiceWithLines.invoice.invoiceNumber} from ${business.legalName}",
          )
          putExtra(
            Intent.EXTRA_TEXT,
            "Dear ${invoiceWithLines.invoice.partyName}, please find attached ${vType.label} ${invoiceWithLines.invoice.invoiceNumber} for ${GstCalculator.formatInr(invoiceWithLines.invoice.grandTotalPaise)}.",
          )
          addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
      context.startActivity(Intent.createChooser(shareIntent, "Share ${vType.shortLabel} PDF"))
      Result.success(uri)
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  fun shareExportFile(
    context: Context,
    fileName: String,
    mimeType: String,
    content: String,
    chooserTitle: String = "Export File",
  ): Result<Uri> {
    return shareBinaryExportFile(
      context = context,
      fileName = fileName,
      mimeType = mimeType,
      bytes = content.toByteArray(Charsets.UTF_8),
      chooserTitle = chooserTitle,
    )
  }

  fun shareBinaryExportFile(
    context: Context,
    fileName: String,
    mimeType: String,
    bytes: ByteArray,
    chooserTitle: String = "Export File",
  ): Result<Uri> {
    return try {
      val outDir = File(context.filesDir, "exports").apply { mkdirs() }
      val file = File(outDir, fileName)
      FileOutputStream(file).use { it.write(bytes) }
      val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
      val intent =
        Intent(Intent.ACTION_SEND).apply {
          type = mimeType
          putExtra(Intent.EXTRA_STREAM, uri)
          putExtra(Intent.EXTRA_SUBJECT, fileName)
          addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
      context.startActivity(Intent.createChooser(intent, chooserTitle))
      Result.success(uri)
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  fun sharePaymentReminder(
    context: Context,
    business: BusinessEntity,
    party: PartyEntity,
    outstandingPaise: Long,
  ) {
    val amountText = GstCalculator.formatInr(outstandingPaise)
    val upiLine =
      if (business.upiId.isNotBlank()) "\nPay easily via UPI: ${QrAndBarcodeHelper.buildUpiPaymentUri(business.upiId, business.legalName, outstandingPaise, "Balance ${business.legalName}")}"
      else ""
    val message =
      "Hello ${party.name},\nFriendly reminder from ${business.legalName}: your current pending balance is $amountText.$upiLine\nThank you for your business!"
    val phoneDigits = party.phone.filter { it.isDigit() }.let { d -> if (d.length == 10) "91$d" else d }
    if (phoneDigits.length >= 10) {
      try {
        val waUri = Uri.parse("https://wa.me/$phoneDigits?text=${Uri.encode(message)}")
        val waIntent = Intent(Intent.ACTION_VIEW, waUri)
        context.startActivity(waIntent)
        return
      } catch (_: Exception) {
        // Fallback to standard share chooser if browser/WhatsApp unavailable
      }
    }
    val intent =
      Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, message)
      }
    context.startActivity(Intent.createChooser(intent, "Send Payment Reminder"))
  }

  fun launchUpiPayIntent(
    context: Context,
    upiId: String,
    payeeName: String,
    amountPaise: Long,
    note: String,
  ): Result<Unit> {
    if (upiId.isBlank()) return Result.failure(IllegalArgumentException("Configure UPI ID in Business Settings first"))
    return try {
      val uri = Uri.parse(QrAndBarcodeHelper.buildUpiPaymentUri(upiId, payeeName, amountPaise, note))
      val intent = Intent(Intent.ACTION_VIEW, uri)
      context.startActivity(Intent.createChooser(intent, "Pay with UPI App"))
      Result.success(Unit)
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  fun resolvePageDimensions(theme: InvoiceTheme, thermalWidthMm: Int): Pair<Int, Int> =
    when {
      theme.isThermal -> (if (thermalWidthMm <= 58) 164 else 226) to 640
      theme == InvoiceTheme.A5_LANDSCAPE -> 595 to 420
      theme.isA5 -> 420 to 595
      else -> 595 to 842
    }

  fun generatePdfFile(
    context: Context,
    business: BusinessEntity,
    party: PartyEntity?,
    invoiceWithLines: InvoiceWithLines,
    theme: InvoiceTheme = InvoiceTheme.fromId(business.selectedThemeId),
    thermalWidthMm: Int = 80,
    options: InvoiceRenderOptions = InvoiceRenderOptions(),
  ): File {
    val inv = invoiceWithLines.invoice
    val resolvedCustom = resolveCustomization(business, inv, options)
    val effectiveBiz = business.copy(
      selectedThemeId = theme.id,
      themeColorHex = resolvedCustom.themeColorHex,
    )
    val (pageW, pageH) = resolvePageDimensions(theme, thermalWidthMm)
    val doc = PdfDocument()
    val lines = invoiceWithLines.lines
    val maxLinesPerPage = if (theme.isThermal) 40 else if (theme.isA5) 10 else 16
    val lineChunks = lines.chunked(maxLinesPerPage).ifEmpty { listOf(emptyList()) }

    lineChunks.forEachIndexed { pageIndex, chunk ->
      val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, pageIndex + 1).create()
      val page = doc.startPage(pageInfo)
      drawPage(
        canvas = page.canvas,
        pageW = pageW,
        pageH = pageH,
        business = effectiveBiz,
        party = party,
        data = invoiceWithLines,
        chunkLines = chunk,
        theme = theme,
        isFirstPage = pageIndex == 0,
        isLastPage = pageIndex == lineChunks.lastIndex,
        pageNumber = pageIndex + 1,
        totalPages = lineChunks.size,
        options = options,
      )
      doc.finishPage(page)
    }

    val outDir = File(context.filesDir, "invoices").apply { mkdirs() }
    val safeName = inv.invoiceNumber.replace(Regex("[^A-Za-z0-9_-]"), "_")
    val outFile = File(outDir, "voucher_${safeName}_${theme.id.lowercase()}_${thermalWidthMm}mm.pdf")
    FileOutputStream(outFile).use { fos -> doc.writeTo(fos) }
    doc.close()
    return outFile
  }

  fun generateAndSharePaymentReceiptPdf(
    context: Context,
    business: BusinessEntity,
    payment: PaymentEntity,
    party: PartyEntity?,
  ): Result<Uri> {
    return try {
      val df = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH)
      val doc = PdfDocument()
      val pageInfo = PdfDocument.PageInfo.Builder(420, 420, 1).create()
      val page = doc.startPage(pageInfo)
      val c = page.canvas
      val accent = parseAccentColor(business.themeColorHex, InvoiceTheme.MODERN)
      val titleP = Paint().apply { color = accent; textSize = 16f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
      val headP = Paint().apply { color = Color.parseColor("#171C24"); textSize = 11f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
      val bodyP = Paint().apply { color = Color.parseColor("#2B3440"); textSize = 9.5f }
      val mutedP = Paint().apply { color = Color.parseColor("#556070"); textSize = 8.5f }
      val borderP = Paint().apply { color = accent; style = Paint.Style.STROKE; strokeWidth = 1.2f }

      c.drawRect(18f, 18f, 402f, 402f, borderP)
      var y = 44f
      val title = if (payment.direction == "IN") "PAYMENT RECEIPT" else "PAYMENT VOUCHER"
      c.drawText(title, 30f, y, titleP)
      y += 18f
      c.drawText(business.legalName, 30f, y, headP); y += 13f
      if (business.gstin.isNotBlank()) { c.drawText("GSTIN: ${business.gstin}", 30f, y, mutedP); y += 12f }
      if (business.phone.isNotBlank()) { c.drawText("Ph: ${business.phone}", 30f, y, mutedP); y += 12f }
      y += 6f
      c.drawLine(30f, y, 390f, y, mutedP); y += 18f

      c.drawText(if (payment.direction == "IN") "Received From:" else "Paid To:", 30f, y, mutedP); y += 13f
      c.drawText(payment.partyName, 30f, y, headP); y += 13f
      if (!party?.phone.isNullOrBlank()) { c.drawText("Phone: ${party!!.phone}", 30f, y, mutedP); y += 12f }
      y += 8f

      if (payment.receiptNumber.isNotBlank()) { c.drawText("Receipt No: ${payment.receiptNumber}", 30f, y, headP); y += 15f }
      c.drawText("Date: ${df.format(Date(payment.paymentDateMs))}", 30f, y, bodyP); y += 15f
      c.drawText("Mode: ${payment.paymentMode} (${payment.chequeStatus})", 30f, y, bodyP); y += 15f
      if (payment.referenceNo.isNotBlank()) { c.drawText("Ref / Cheque No: ${payment.referenceNo}", 30f, y, bodyP); y += 15f }
      if (payment.bankName.isNotBlank()) { c.drawText("Bank: ${payment.bankName}", 30f, y, bodyP); y += 15f }
      if (payment.tdsPaise > 0L) { c.drawText("TDS Deducted: ${GstCalculator.formatInr(payment.tdsPaise)}", 30f, y, bodyP); y += 15f }
      if (payment.discountPaise > 0L) { c.drawText("Settlement Discount: ${GstCalculator.formatInr(payment.discountPaise)}", 30f, y, bodyP); y += 15f }
      y += 8f
      c.drawText("Amount: ${GstCalculator.formatInr(payment.amountPaise)}", 30f, y, titleP); y += 16f
      if (payment.discountPaise > 0L) {
        c.drawText("Total Settled: ${GstCalculator.formatInr(payment.amountPaise + payment.discountPaise)}", 30f, y, bodyP); y += 14f
      }
      c.drawText(GstCalculator.amountInWords(payment.amountPaise), 30f, y, mutedP); y += 18f
      if (payment.notes.isNotBlank()) { c.drawText("Notes: ${payment.notes.take(64)}", 30f, y, mutedP); y += 16f }

      c.drawText("Authorized Signatory • ${business.legalName}", 30f, 382f, mutedP)
      doc.finishPage(page)

      val outDir = File(context.filesDir, "exports").apply { mkdirs() }
      val file = File(outDir, "receipt_${payment.id.take(8)}.pdf")
      FileOutputStream(file).use { doc.writeTo(it) }
      doc.close()
      val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
      val intent = Intent(Intent.ACTION_SEND).apply {
        type = "application/pdf"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, "$title - ${payment.partyName}")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
      context.startActivity(Intent.createChooser(intent, "Share Receipt PDF"))
      Result.success(uri)
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  fun generateAndSharePartyStatementPdf(
    context: Context,
    business: BusinessEntity,
    party: PartyEntity,
    rows: List<PartyLedgerRow>,
  ): Result<Uri> {
    val df = SimpleDateFormat("dd MMM yy", Locale.ENGLISH)
    val tableRows =
      rows.map { r ->
        listOf(
          if (r.dateMs == 0L) "-" else df.format(Date(r.dateMs)),
          r.voucherNo.take(14),
          r.label.take(18),
          if (r.debitPaise > 0L) GstCalculator.paiseToPlainRupees(r.debitPaise) else "-",
          if (r.creditPaise > 0L) GstCalculator.paiseToPlainRupees(r.creditPaise) else "-",
          GstCalculator.formatInr(r.runningBalancePaise),
        )
      }
    return generateAndShareTabularReportPdf(
      context = context,
      fileName = "statement_${party.name.replace(Regex("[^A-Za-z0-9]"), "_").take(20)}.pdf",
      title = "PARTY STATEMENT • ${party.name}",
      subtitle = "${business.legalName} | Opening: ${GstCalculator.formatInr(party.openingBalancePaise)} | Closing: ${GstCalculator.formatInr(rows.lastOrNull()?.runningBalancePaise ?: party.openingBalancePaise)}",
      headers = listOf("Date", "Ref #", "Particulars", "Debit", "Credit", "Balance"),
      rows = tableRows,
    )
  }

  fun generateAndShareCatalogPdf(
    context: Context,
    business: BusinessEntity,
    items: List<ItemEntity>,
    categoryFilter: String = "",
  ): Result<Uri> {
    val rows =
      items
        .filter { !it.deleted && (categoryFilter.isBlank() || it.categoryId == categoryFilter) }
        .map { item ->
          listOf(
            item.name.take(26),
            item.hsnSac.ifBlank { "-" },
            item.unit,
            GstCalculator.formatInr(item.salePricePaise),
            if (item.mrpPaise > 0L) GstCalculator.formatInr(item.mrpPaise) else "-",
            GstCalculator.formatTaxRate(item.taxRateBps),
          )
        }
    return generateAndShareTabularReportPdf(
      context = context,
      fileName = "catalogue_${business.legalName.replace(Regex("[^A-Za-z0-9]"), "_").take(16)}.pdf",
      title = "${business.legalName} — PRODUCT CATALOGUE",
      subtitle = listOfNotNull(
        business.phone.takeIf { it.isNotBlank() }?.let { "Ph: $it" },
        business.upiId.takeIf { it.isNotBlank() }?.let { "UPI: $it" },
      ).joinToString(" | ").ifBlank { "Price List & GST Catalogue" },
      headers = listOf("Item", "HSN", "Unit", "Sale Price", "MRP", "GST"),
      rows = rows,
    )
  }

  fun generateAndShareBusinessCardPdf(
    context: Context,
    business: BusinessEntity,
    greetingHeader: String,
    greetingMessage: String,
  ): Result<Uri> {
    return try {
      val doc = PdfDocument()
      val pageInfo = PdfDocument.PageInfo.Builder(540, 320, 1).create()
      val page = doc.startPage(pageInfo)
      val c = page.canvas
      val accent = parseAccentColor(business.themeColorHex, InvoiceTheme.MODERN)
      val bgPaint = Paint().apply { color = accent; style = Paint.Style.FILL }
      c.drawRect(0f, 0f, 540f, 110f, bgPaint)

      val whiteBold = Paint().apply { color = Color.WHITE; textSize = 18f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
      val whiteSub = Paint().apply { color = Color.parseColor("#E2E8F0"); textSize = 11f }
      val darkBold = Paint().apply { color = Color.parseColor("#0F172A"); textSize = 14f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
      val darkBody = Paint().apply { color = Color.parseColor("#334155"); textSize = 11f }

      c.drawText(greetingHeader.ifBlank { business.legalName }, 28f, 48f, whiteBold)
      c.drawText(business.tradeName.ifBlank { business.stateName }, 28f, 72f, whiteSub)

      var y = 144f
      if (greetingMessage.isNotBlank()) {
        c.drawText(greetingMessage.take(64), 28f, y, darkBold)
        y += 26f
      }
      if (business.phone.isNotBlank()) { c.drawText("Phone: ${business.phone}", 28f, y, darkBody); y += 18f }
      if (business.email.isNotBlank()) { c.drawText("Email: ${business.email}", 28f, y, darkBody); y += 18f }
      if (business.gstin.isNotBlank()) { c.drawText("GSTIN: ${business.gstin}", 28f, y, darkBody); y += 18f }
      if (business.address.isNotBlank()) { c.drawText("Address: ${business.address.take(56)}", 28f, y, darkBody); y += 18f }

      if (business.upiId.isNotBlank()) {
        val qr = QrAndBarcodeHelper.generateQrBitmap(
          QrAndBarcodeHelper.buildUpiPaymentUri(business.upiId, business.legalName, 0L, "Pay ${business.legalName}"),
          120,
        )
        if (qr != null) {
          c.drawBitmap(qr, null, RectF(404f, 140f, 504f, 240f), null)
          c.drawText("Scan UPI", 428f, 256f, darkBody)
        }
      }
      doc.finishPage(page)

      val outDir = File(context.filesDir, "exports").apply { mkdirs() }
      val file = File(outDir, "business_card_${business.id.take(8)}.pdf")
      FileOutputStream(file).use { doc.writeTo(it) }
      doc.close()
      val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
      val intent = Intent(Intent.ACTION_SEND).apply {
        type = "application/pdf"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, "${business.legalName} Business Card")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
      context.startActivity(Intent.createChooser(intent, "Share Business Card / Greeting"))
      Result.success(uri)
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  fun generateAndShareTabularReportPdf(
    context: Context,
    fileName: String,
    title: String,
    subtitle: String,
    headers: List<String>,
    rows: List<List<String>>,
  ): Result<Uri> {
    return try {
      val doc = PdfDocument()
      val pageW = 595
      val pageH = 842
      val margin = 28f
      val chunks = rows.chunked(28).ifEmpty { listOf(emptyList()) }
      val titleP = Paint().apply { color = Color.parseColor("#1E3A5F"); textSize = 14f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
      val subP = Paint().apply { color = Color.parseColor("#475569"); textSize = 9f }
      val hdrP = Paint().apply { color = Color.parseColor("#0F172A"); textSize = 9f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
      val cellP = Paint().apply { color = Color.parseColor("#1E293B"); textSize = 8.5f }
      val bgP = Paint().apply { color = Color.parseColor("#EEF2F7"); style = Paint.Style.FILL }

      chunks.forEachIndexed { pageIdx, chunk ->
        val page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageIdx + 1).create())
        val c = page.canvas
        var y = margin + 16f
        c.drawText(title, margin, y, titleP); y += 14f
        c.drawText(subtitle.take(92), margin, y, subP); y += 16f

        val colW = (pageW - margin * 2f) / headers.size.coerceAtLeast(1)
        c.drawRect(margin, y, pageW - margin, y + 18f, bgP)
        headers.forEachIndexed { idx, h ->
          c.drawText(h.take(18), margin + idx * colW + 3f, y + 13f, hdrP)
        }
        y += 28f
        for (row in chunk) {
          row.forEachIndexed { idx, cell ->
            c.drawText(cell.take(22), margin + idx * colW + 3f, y, cellP)
          }
          y += 18f
        }
        c.drawText("Page ${pageIdx + 1} of ${chunks.size} • Generated by Karobar", margin, pageH - margin, subP)
        doc.finishPage(page)
      }

      val outDir = File(context.filesDir, "exports").apply { mkdirs() }
      val file = File(outDir, fileName)
      FileOutputStream(file).use { doc.writeTo(it) }
      doc.close()
      val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
      val intent = Intent(Intent.ACTION_SEND).apply {
        type = "application/pdf"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, title)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
      context.startActivity(Intent.createChooser(intent, "Share Report PDF"))
      Result.success(uri)
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  private fun parseAccentColor(hex: String, theme: InvoiceTheme): Int {
    if (theme == InvoiceTheme.SIMPLE || theme == InvoiceTheme.TALLY || theme == InvoiceTheme.THERMAL) {
      return Color.parseColor("#111827")
    }
    if (theme == InvoiceTheme.LUXURY) return Color.parseColor("#78350F")
    return try {
      Color.parseColor(hex.ifBlank { "#1E3A5F" })
    } catch (_: Exception) {
      Color.parseColor("#1E3A5F")
    }
  }

  private fun drawPage(
    canvas: Canvas,
    pageW: Int,
    pageH: Int,
    business: BusinessEntity,
    party: PartyEntity?,
    data: InvoiceWithLines,
    chunkLines: List<com.example.data.local.InvoiceLineEntity>,
    theme: InvoiceTheme,
    isFirstPage: Boolean,
    isLastPage: Boolean,
    pageNumber: Int,
    totalPages: Int,
    options: InvoiceRenderOptions = InvoiceRenderOptions(),
  ) {
    val inv = data.invoice
    val custom = resolveCustomization(business, inv, options)
    val dateFmt = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)
    val margin = if (theme.isThermal) (if (pageW < 200) 8f else 12f) else if (theme.isA5) 22f else 32f
    val rightX = pageW - margin
    val accent = parseAccentColor(custom.themeColorHex.ifBlank { business.themeColorHex }, theme)
    val scale =
      when {
        theme.isThermal -> if (pageW < 200) 0.62f else 0.72f
        theme == InvoiceTheme.A5_LANDSCAPE -> 0.74f
        theme.isA5 -> 0.85f
        else -> 1f
      }

    val titlePaint =
      Paint().apply {
        color = accent
        textSize = 17f * scale
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      }
    val headerPaint =
      Paint().apply {
        color = Color.parseColor("#171C24")
        textSize = 11.5f * scale
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      }
    val bodyPaint = Paint().apply { color = Color.parseColor("#2B3440"); textSize = 9f * scale }
    val mutedPaint = Paint().apply { color = Color.parseColor("#556070"); textSize = 8f * scale }
    val linePaint = Paint().apply { color = Color.parseColor("#CBD5E1"); strokeWidth = 0.9f }
    val boxBorderPaint =
      Paint().apply {
        color = if (theme == InvoiceTheme.TALLY || theme == InvoiceTheme.BILLBOOK || theme == InvoiceTheme.BILLBOOK_A5) accent else Color.parseColor("#CBD5E1")
        style = Paint.Style.STROKE
        strokeWidth = if (theme == InvoiceTheme.LUXURY) 1.5f else 0.9f
      }
    val headerFillPaint =
      Paint().apply {
        color =
          when (theme) {
            InvoiceTheme.STYLISH, InvoiceTheme.MODERN, InvoiceTheme.LUXURY -> Color.argb(26, Color.red(accent), Color.green(accent), Color.blue(accent))
            InvoiceTheme.SIMPLE, InvoiceTheme.THERMAL -> Color.parseColor("#F8FAFC")
            else -> Color.parseColor("#EEF2F7")
          }
        style = Paint.Style.FILL
      }

    if (theme == InvoiceTheme.TALLY || theme == InvoiceTheme.LUXURY || theme == InvoiceTheme.BILLBOOK || theme == InvoiceTheme.BILLBOOK_A5) {
      canvas.drawRect(margin - 6f, margin - 6f, rightX + 6f, pageH - margin + 6f, boxBorderPaint)
    }

    var y = margin + 12f
    val vType = VoucherType.fromCode(inv.voucherType)
    val docTitle = resolveDocumentTitle(business, inv)
    val complianceFootnote = resolveComplianceFootnote(business, inv)

    // Optional Custom Header (Image Banner and/or Header Text)
    if (isFirstPage && custom.headerEnabled) {
      var drewHeader = false
      if (!theme.isThermal && custom.headerImagePath.isNotBlank()) {
        val hFile = File(custom.headerImagePath)
        if (hFile.exists()) {
          val hBmp = BitmapFactory.decodeFile(hFile.absolutePath)
          if (hBmp != null) {
            val maxH = 38f * scale
            val box = RectF(margin, y - 6f, rightX, y - 6f + maxH)
            val dst = fitAspectRect(hBmp.width, hBmp.height, box, alignCenter = true)
            canvas.drawBitmap(hBmp, null, dst, null)
            hBmp.recycle()
            y = dst.bottom + 8f * scale
            drewHeader = true
          }
        }
      }
      if (custom.headerText.isNotBlank()) {
        val linesH = custom.headerText.lines().map { it.trim() }.filter { it.isNotEmpty() }.take(2)
        if (linesH.isNotEmpty()) {
          val stripPaint = Paint().apply {
            color = Color.argb(18, Color.red(accent), Color.green(accent), Color.blue(accent))
            style = Paint.Style.FILL
          }
          val hBoxTop = y - 6f
          val hBoxBot = hBoxTop + (linesH.size * 11f * scale) + 6f
          canvas.drawRect(margin, hBoxTop, rightX, hBoxBot, stripPaint)
          val hTextPaint = Paint(mutedPaint).apply {
            color = accent
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
          }
          var ty = hBoxTop + 11f * scale
          linesH.forEach { hl ->
            canvas.drawText(hl.take(78), pageW / 2f, ty, hTextPaint)
            ty += 11f * scale
          }
          y = hBoxBot + 8f * scale
          drewHeader = true
        }
      }
      if (drewHeader) {
        canvas.drawLine(margin, y - 4f, rightX, y - 4f, linePaint)
      }
    }

    if (theme == InvoiceTheme.STYLISH) {
      val bannerPaint = Paint().apply { color = accent; style = Paint.Style.FILL }
      val bTop = y - 6f
      canvas.drawRect(margin, bTop, rightX, bTop + 28f * scale, bannerPaint)
      val whiteTitle = Paint(titlePaint).apply { color = Color.WHITE }
      canvas.drawText(docTitle, margin + 8f, bTop + 19f * scale, whiteTitle)
      headerPaint.textAlign = Paint.Align.RIGHT
      val whiteNum = Paint(headerPaint).apply { color = Color.WHITE }
      canvas.drawText("# ${inv.invoiceNumber}", rightX - 8f, bTop + 19f * scale, whiteNum)
      headerPaint.textAlign = Paint.Align.LEFT
      y = bTop + 40f * scale
    } else {
      canvas.drawText(docTitle, margin, y, titlePaint)
      if (!theme.isThermal) {
        headerPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText("# ${inv.invoiceNumber}", rightX, y, headerPaint)
        if (custom.copyLabel.isNotBlank()) {
          mutedPaint.textAlign = Paint.Align.RIGHT
          canvas.drawText(custom.copyLabel, rightX, y + 10f * scale, mutedPaint)
          mutedPaint.textAlign = Paint.Align.LEFT
        }
        headerPaint.textAlign = Paint.Align.LEFT
      }
      y += 14f * scale
    }

    if (isFirstPage) {
      var bizTextStartX = margin
      if (!theme.isThermal && business.logoPath.isNotBlank()) {
        val logoFile = File(business.logoPath)
        if (logoFile.exists()) {
          val bmp = BitmapFactory.decodeFile(logoFile.absolutePath)
          if (bmp != null) {
            val size = 40f * scale
            val dst = fitAspectRect(bmp.width, bmp.height, RectF(margin, y, margin + size, y + size))
            canvas.drawBitmap(bmp, null, dst, null)
            bmp.recycle()
            bizTextStartX = margin + size + 8f
          }
        }
      }

      if (!theme.isThermal) {
        mutedPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText("Date: ${dateFmt.format(Date(inv.invoiceDateMs))}", rightX, y, mutedPaint)
        if (inv.dueDateMs != null && vType == VoucherType.SALES_INVOICE) {
          canvas.drawText("Due: ${dateFmt.format(Date(inv.dueDateMs))}", rightX, y + 11f * scale, mutedPaint)
        }
        mutedPaint.textAlign = Paint.Align.LEFT
      } else {
        canvas.drawText("# ${inv.invoiceNumber} • ${dateFmt.format(Date(inv.invoiceDateMs))}", margin, y, mutedPaint)
        y += 10f
      }

      canvas.drawText(business.legalName, bizTextStartX, y, headerPaint)
      y += 12f * scale
      if (business.gstin.isNotBlank()) {
        canvas.drawText("GSTIN: ${business.gstin}", bizTextStartX, y, bodyPaint)
        y += 10f * scale
      }
      if (complianceFootnote.isNotBlank()) {
        canvas.drawText(complianceFootnote, bizTextStartX, y, mutedPaint)
        y += 10f * scale
      }
      canvas.drawText("State: ${business.stateName} (${business.stateCode})", bizTextStartX, y, mutedPaint)
      y += 10f * scale
      if (business.address.isNotBlank()) {
        canvas.drawText(business.address.take(64), bizTextStartX, y, mutedPaint)
        y += 10f * scale
      }
      if (business.phone.isNotBlank()) {
        canvas.drawText("Ph: ${business.phone}", bizTextStartX, y, mutedPaint)
        y += 10f * scale
      }

      y += 6f
      canvas.drawLine(margin, y, rightX, y, linePaint)
      y += 12f * scale

      canvas.drawText("PARTY / BILL TO", margin, y, mutedPaint)
      if (!theme.isThermal) {
        canvas.drawText("PLACE OF SUPPLY", pageW * 0.56f, y, mutedPaint)
      }
      y += 11f * scale
      canvas.drawText(inv.partyName, margin, y, headerPaint)
      if (!theme.isThermal) {
        val supplyLabel =
          if (inv.supplyType == SupplyType.INTRA_STATE.name) "Intra-State (CGST+SGST)"
          else "Inter-State (IGST)"
        canvas.drawText(supplyLabel, pageW * 0.56f, y, bodyPaint)
      }
      y += 11f * scale
      if (inv.partyGstin.isNotBlank()) {
        canvas.drawText("GSTIN: ${inv.partyGstin}", margin, y, bodyPaint)
      }
      if (!theme.isThermal) {
        val pState = party?.stateName ?: inv.partyStateCode
        canvas.drawText("State: $pState (${inv.partyStateCode})", pageW * 0.56f, y, mutedPaint)
      }
      y += 11f * scale
      if (!party?.billingAddress.isNullOrBlank()) {
        canvas.drawText(party!!.billingAddress.take(58), margin, y, mutedPaint)
        y += 11f * scale
      }
      if (inv.shippingAddress.isNotBlank() && !theme.isThermal) {
        canvas.drawText("Ship To: ${inv.shippingAddress.take(52)}", margin, y, mutedPaint)
        y += 10f * scale
      }
      if (inv.poNumber.isNotBlank() && !theme.isThermal) {
        canvas.drawText("PO #: ${inv.poNumber}", margin, y, mutedPaint)
        y += 10f * scale
      }
      y += 4f
    }

    val tblH = 18f * scale
    canvas.drawRect(margin, y, rightX, y + tblH, headerFillPaint)
    val hy = y + 12.5f * scale
    val colItem = margin + 4f
    val colQty = if (theme.isThermal) margin + (pageW * 0.45f) else pageW * 0.46f
    val colRate = if (theme.isThermal) margin + (pageW * 0.62f) else pageW * 0.58f
    val colTax = pageW * 0.72f
    val colAmt = rightX - 4f

    val pdfLbl = pdfLabelsFor(options.languageCode)
    canvas.drawText(pdfLbl.item, colItem, hy, headerPaint)
    canvas.drawText(pdfLbl.qty, colQty, hy, headerPaint)
    if (!theme.isThermal) {
      canvas.drawText(pdfLbl.rate, colRate, hy, headerPaint)
      if (inv.gstInvoice) canvas.drawText(pdfLbl.tax, colTax, hy, headerPaint)
    }
    headerPaint.textAlign = Paint.Align.RIGHT
    canvas.drawText(pdfLbl.total, colAmt, hy, headerPaint)
    headerPaint.textAlign = Paint.Align.LEFT
    y += tblH + 10f * scale

    for (line in chunkLines) {
      val nameLabel =
        if (options.showHsn && line.hsnSac.isNotBlank() && !theme.isThermal) {
          "${line.name.take(24)} (${line.hsnSac})"
        } else {
          line.name.take(if (theme.isThermal) (if (pageW < 200) 13 else 18) else 28)
        }
      canvas.drawText(nameLabel, colItem, y, bodyPaint)
      val qtyTxt = GstCalculator.formatQty(line.qtyMilli) + if (options.showFreeQty && line.freeQtyMilli > 0L) "+${GstCalculator.formatQty(line.freeQtyMilli)}F" else ""
      canvas.drawText("$qtyTxt ${line.unit.take(4)}", colQty, y, bodyPaint)
      if (!theme.isThermal) {
        canvas.drawText(GstCalculator.paiseToPlainRupees(line.ratePaise), colRate, y, bodyPaint)
        if (inv.gstInvoice) {
          canvas.drawText(GstCalculator.formatTaxRate(line.taxRateBps), colTax, y, bodyPaint)
        }
      }
      bodyPaint.textAlign = Paint.Align.RIGHT
      canvas.drawText(GstCalculator.formatInr(line.totalPaise), colAmt, y, bodyPaint)
      bodyPaint.textAlign = Paint.Align.LEFT
      y += 14f * scale
      if (line.batchNo.isNotBlank() && !theme.isThermal) {
        canvas.drawText("  Batch: ${line.batchNo}", colItem, y - 3f, mutedPaint)
        y += 9f * scale
      }
      if (line.serialNumbersJson.isNotBlank()) {
        canvas.drawText("  SN/IMEI: ${line.serialNumbersJson.take(if (theme.isThermal) 20 else 56)}", colItem, y - 3f, mutedPaint)
        y += 9f * scale
      }
      val customCols = com.example.domain.BusinessConfigCodec.parseLineColumnValues(line.customColumnsJson)
      if (customCols.isNotEmpty() && !theme.isThermal) {
        val colText = customCols.entries.joinToString(" • ") { "${it.key}: ${it.value}" }
        canvas.drawText("  ${colText.take(64)}", colItem, y - 3f, mutedPaint)
        y += 9f * scale
      }
    }

    if (isLastPage) {
      y += 4f
      canvas.drawLine(margin, y, rightX, y, linePaint)
      y += 12f * scale

      fun drawSummaryRow(label: String, value: String, bold: Boolean = false) {
        val p = if (bold) headerPaint else bodyPaint
        val sx = if (theme.isThermal) margin else pageW * 0.54f
        canvas.drawText(label, sx, y, p)
        p.textAlign = Paint.Align.RIGHT
        canvas.drawText(value, rightX, y, p)
        p.textAlign = Paint.Align.LEFT
        y += 12f * scale
      }

      drawSummaryRow(pdfLbl.subtotal, GstCalculator.formatInr(inv.subtotalPaise))
      if (inv.cgstPaise > 0) drawSummaryRow("CGST", GstCalculator.formatInr(inv.cgstPaise))
      if (inv.sgstPaise > 0) drawSummaryRow("SGST", GstCalculator.formatInr(inv.sgstPaise))
      if (inv.igstPaise > 0) drawSummaryRow("IGST", GstCalculator.formatInr(inv.igstPaise))
      if (inv.cessPaise > 0) drawSummaryRow("Cess", GstCalculator.formatInr(inv.cessPaise))
      if (inv.discountPaise > 0) drawSummaryRow(pdfLbl.discount, "-${GstCalculator.formatInr(inv.discountPaise)}")
      val namedCharges = com.example.domain.BusinessConfigCodec.parseExtraCharges(inv.extraChargesJson)
      if (namedCharges.isNotEmpty()) {
        namedCharges.forEach { ch ->
          drawSummaryRow(ch.name, GstCalculator.formatInr(ch.amountPaise))
        }
      } else if (inv.additionalChargesPaise > 0) {
        drawSummaryRow("Additional Charges", GstCalculator.formatInr(inv.additionalChargesPaise))
      }
      if (inv.tcsPaise > 0) drawSummaryRow("TCS (${inv.taxSourceName})", "+${GstCalculator.formatInr(inv.tcsPaise)}")
      if (inv.tdsPaise > 0) drawSummaryRow("TDS (${inv.taxSourceName})", "-${GstCalculator.formatInr(inv.tdsPaise)}")
      if (inv.roundOffPaise != 0L) drawSummaryRow("Round Off", GstCalculator.paiseToPlainRupees(inv.roundOffPaise))
      drawSummaryRow(pdfLbl.grandTotal, GstCalculator.formatInr(inv.grandTotalPaise), bold = true)
      if (inv.currencyCode != "INR" && inv.exchangeRateMicros > 0L) {
        val foreignOpt = SupportedCurrencies.find(inv.currencyCode)
        val foreignMinor = GstCalculator.inrPaiseToForeignMinor(inv.grandTotalPaise, inv.exchangeRateMicros)
        drawSummaryRow("Equivalent (${inv.currencyCode})", GstCalculator.formatCurrency(foreignMinor, foreignOpt.symbol))
      }
      if (inv.paidPaise > 0) drawSummaryRow(pdfLbl.paid, GstCalculator.formatInr(inv.paidPaise))
      val due = (inv.grandTotalPaise - inv.paidPaise).coerceAtLeast(0L)
      if (options.includeBalanceDue) {
        drawSummaryRow(pdfLbl.balanceDue, GstCalculator.formatInr(due), bold = true)
      }

      if (inv.ewayBillNo.isNotBlank() && !theme.isThermal) {
        y += 4f
        canvas.drawText("E-Way Bill: ${inv.ewayBillNo} • Vehicle: ${inv.vehicleNo} • ${inv.transporterName}", margin, y, mutedPaint)
        y += 11f * scale
      }

      if (!theme.isThermal) {
        y += 6f
        canvas.drawText("Amount in Words: ${GstCalculator.amountInWords(inv.grandTotalPaise)}", margin, y, mutedPaint)
        y += 14f * scale

        val qrStartY = y
        if (options.showBank && business.upiId.isNotBlank() && due > 0L) {
          val upiUri = QrAndBarcodeHelper.buildUpiPaymentUri(business.upiId, business.legalName, due, inv.invoiceNumber)
          val qrBmp = QrAndBarcodeHelper.generateQrBitmap(upiUri, 140)
          if (qrBmp != null) {
            val qrSize = 56f * scale
            canvas.drawBitmap(qrBmp, null, RectF(margin, qrStartY, margin + qrSize, qrStartY + qrSize), null)
            canvas.drawText("Scan to Pay via UPI", margin, qrStartY + qrSize + 9f, mutedPaint)
          }
        }

        if (custom.showSignature) {
          if (custom.signaturePath.isNotBlank()) {
            val sigFile = File(custom.signaturePath)
            if (sigFile.exists()) {
              val sigBmp = BitmapFactory.decodeFile(sigFile.absolutePath)
              if (sigBmp != null) {
                val box = RectF(rightX - 96f * scale, qrStartY, rightX, qrStartY + 38f * scale)
                val dst = fitAspectRect(sigBmp.width, sigBmp.height, box, alignRight = true)
                canvas.drawBitmap(sigBmp, null, dst, null)
                sigBmp.recycle()
              }
            }
          }
          mutedPaint.textAlign = Paint.Align.RIGHT
          canvas.drawText("For ${business.legalName}", rightX, qrStartY + 48f * scale, mutedPaint)
          canvas.drawText("Authorized Signatory", rightX, qrStartY + 58f * scale, mutedPaint)
          mutedPaint.textAlign = Paint.Align.LEFT
        }

        val hasCustomFooter = custom.footerEnabled && custom.footerText.isNotBlank()
        val termsY = if (hasCustomFooter) pageH - margin - 26f * scale else pageH - margin - 14f * scale
        if (business.termsAndConditions.isNotBlank()) {
          canvas.drawText("Terms: ${business.termsAndConditions.take(88)}", margin, termsY, mutedPaint)
        }
      }
    }

    if (!theme.isThermal) {
      if (custom.footerEnabled && custom.footerText.isNotBlank()) {
        val footerY = pageH - margin - 12f * scale
        canvas.drawLine(margin, footerY - 9f * scale, rightX, footerY - 9f * scale, linePaint)
        val fp = Paint(mutedPaint).apply { color = accent }
        canvas.drawText(custom.footerText.replace('\n', ' ').take(96), margin, footerY, fp)
      }
      mutedPaint.textAlign = Paint.Align.RIGHT
      canvas.drawText("Page $pageNumber of $totalPages • ${theme.displayName}", rightX, pageH - margin, mutedPaint)
      mutedPaint.textAlign = Paint.Align.LEFT
    } else if (custom.footerEnabled && custom.footerText.isNotBlank()) {
      mutedPaint.textAlign = Paint.Align.CENTER
      canvas.drawText(custom.footerText.replace('\n', ' ').take(34), pageW / 2f, (y + 12f).coerceAtMost(pageH - margin), mutedPaint)
      mutedPaint.textAlign = Paint.Align.LEFT
    }
  }

  fun resolveDocumentTitle(
    business: BusinessEntity,
    invoice: com.example.data.local.InvoiceEntity,
  ): String {
    val vType = VoucherType.fromCode(invoice.voucherType)
    val isComposition = business.gstRegType == "COMPOSITION"
    return when (vType) {
      VoucherType.SALES_INVOICE ->
        if (invoice.gstInvoice && !isComposition && business.gstRegType != "UNREGISTERED") "TAX INVOICE"
        else "BILL OF SUPPLY"
      else -> vType.label.uppercase()
    }
  }

  fun resolveComplianceFootnote(
    business: BusinessEntity,
    invoice: com.example.data.local.InvoiceEntity,
  ): String {
    val vType = VoucherType.fromCode(invoice.voucherType)
    return if (business.gstRegType == "COMPOSITION" && vType == VoucherType.SALES_INVOICE) {
      "Composition taxable person, not eligible to collect tax"
    } else ""
  }

  /**
   * Generates and shares a structured monthly staff payslip PDF using Android [PdfDocument].
   */
  fun generateAndSharePayslipPdf(
    context: Context,
    business: BusinessEntity,
    staffName: String,
    staffRole: String,
    monthKey: String,
    presentDays: Double,
    absentDays: Double,
    paidLeaveDays: Double,
    dailyRatePaise: Long,
    earnedBasePaise: Long,
    overtimePaise: Long,
    bonusPaise: Long,
    advanceAndDeductionsPaise: Long,
    salaryPaidPaise: Long,
    netPayablePaise: Long,
  ): Result<Uri> {
    return generateAndShareTabularReportPdf(
      context = context,
      fileName = "payslip_${staffName.replace(Regex("[^A-Za-z0-9]"), "_").take(18)}_$monthKey.pdf",
      title = "STAFF PAYSLIP • $monthKey",
      subtitle = "${business.legalName} | $staffName ($staffRole) | Daily Rate: ${GstCalculator.formatInr(dailyRatePaise)}",
      headers = listOf("Component", "Details", "Amount (INR)"),
      rows = listOf(
        listOf("Attendance", "P+WO: $presentDays d | PL: $paidLeaveDays d | A: $absentDays d", GstCalculator.formatInr(earnedBasePaise)),
        listOf("Overtime Pay", "Month $monthKey", "+${GstCalculator.formatInr(overtimePaise)}"),
        listOf("Bonus / Additions", "Extras", "+${GstCalculator.formatInr(bonusPaise)}"),
        listOf("Advances / Deductions", "Adjusted", "-${GstCalculator.formatInr(advanceAndDeductionsPaise)}"),
        listOf("Salary Paid", "Disbursed", GstCalculator.formatInr(salaryPaidPaise)),
        listOf("Net Balance Due", if (netPayablePaise >= 0L) "Payable" else "Advance Recoverable", GstCalculator.formatInr(netPayablePaise)),
      ),
    )
  }

  fun generateAndShareTransferSlipPdf(
    context: Context,
    business: BusinessEntity,
    fromGodownName: String,
    toGodownName: String,
    rows: List<Triple<String, String, String>>, // (Item, Qty, Remarks)
  ): Result<Uri> {
    return generateAndShareTabularReportPdf(
      context = context,
      fileName = "godown_transfer_${System.currentTimeMillis() % 100000}.pdf",
      title = "STOCK TRANSFER CHALLAN • ${business.legalName}",
      subtitle = "From: $fromGodownName -> To: $toGodownName",
      headers = listOf("Item", "Quantity", "Remarks"),
      rows = rows.map { listOf(it.first, it.second, it.third) },
    )
  }

  fun generateAndShareAccountPassbookPdf(
    context: Context,
    business: BusinessEntity,
    account: com.example.data.local.BankAccountEntity,
    txns: List<com.example.data.local.CashBankTxnEntity>,
  ): Result<Uri> {
    val df = SimpleDateFormat("dd MMM yy", Locale.ENGLISH)
    val rows =
      txns
        .filter { !it.deleted }
        .sortedBy { it.txnDateMs }
        .map { t ->
          val sign = if (t.txnType == "ADD" || t.txnType == "PAYMENT_IN") "+" else "-"
          listOf(
            df.format(Date(t.txnDateMs)),
            t.txnType,
            t.notes.ifBlank { "-" }.take(24),
            "$sign${GstCalculator.formatInr(t.amountPaise)}",
          )
        }
    return generateAndShareTabularReportPdf(
      context = context,
      fileName = "passbook_${account.aliasName.replace(Regex("[^A-Za-z0-9]"), "_").take(16)}.pdf",
      title = "ACCOUNT PASSBOOK • ${account.aliasName}",
      subtitle = "${business.legalName} | Type: ${account.accountType} | Opening: ${GstCalculator.formatInr(account.openingBalancePaise)} | Closing: ${GstCalculator.formatInr(account.currentBalancePaise)}",
      headers = listOf("Date", "Type", "Particulars", "Amount"),
      rows = rows,
    )
  }

  fun generateAndShareExpenseVoucherPdf(
    context: Context,
    business: BusinessEntity,
    expense: com.example.data.local.ExpenseEntity,
    lines: List<com.example.data.local.ExpenseLineEntity>,
  ): Result<Uri> {
    val rows =
      if (lines.isNotEmpty()) {
        lines.map { l ->
          listOf(l.itemName, GstCalculator.formatQty(l.qtyMilli), GstCalculator.formatInr(l.ratePaise), GstCalculator.formatInr(l.amountPaise))
        }
      } else {
        listOf(listOf(expense.categoryName, "1", GstCalculator.formatInr(expense.amountPaise), GstCalculator.formatInr(expense.amountPaise)))
      }
    return generateAndShareTabularReportPdf(
      context = context,
      fileName = "expense_${expense.expenseNumber}.pdf",
      title = "EXPENSE VOUCHER • ${expense.expenseNumber}",
      subtitle = "${business.legalName} | Category: ${expense.categoryName} | Mode: ${expense.paymentMode} | GST ITC: ${GstCalculator.formatInr(expense.gstPaise)}",
      headers = listOf("Particulars", "Qty", "Rate", "Amount"),
      rows = rows,
    )
  }
}
