package com.example.pdf

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.media.ExifInterface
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
import java.io.ByteArrayInputStream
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
  val footerImagePathOverride: String? = null,
  val signaturePathOverride: String? = null,
  val signatureModeOverride: String? = null,
  val typedSignatureTextOverride: String? = null,
  val typedSignatureStyleOverride: String? = null,
  val typedSignatureColorHexOverride: String? = null,
  val termsOverride: String? = null,
  val showKarobarFooter: Boolean = false,
)

data class ResolvedInvoiceCustomization(
  val headerEnabled: Boolean,
  val headerText: String,
  val headerImagePath: String,
  val footerEnabled: Boolean,
  val footerText: String,
  val footerImagePath: String,
  val showSignature: Boolean,
  val signaturePath: String,
  val signatureMode: String,
  val typedSignatureText: String,
  val typedSignatureStyle: String,
  val typedSignatureColorHex: String,
  val themeId: String,
  val themeColorHex: String,
  val copyLabel: String,
  val termsText: String = "",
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
  val billTo: String = "BILL TO",
  val placeOfSupply: String = "PLACE OF SUPPLY & META",
  val invoiceNumber: String = "Invoice #",
  val invoiceDate: String = "Invoice Date",
  val dueDate: String = "Due Date",
  val validTill: String = "Valid Till",
  val gstin: String = "GSTIN",
  val phone: String = "Ph",
  val authorizedSignatory: String = "Authorized Signatory",
  val hsnSac: String = "HSN/SAC",
  val page: String = "Page",
  val of: String = "of",
  val continuedOnPage: String = "Continued on page",
  val paymentReceipt: String = "PAYMENT RECEIPT",
  val receiptNumber: String = "Receipt No",
  val amountReceived: String = "Amount",
  val paymentMode: String = "Mode",
  val createdFreeWithKarobar: String = "Created free with Karobar — Free GST Billing App",
  val amountInWords: String = "AMOUNT IN WORDS",
  val termsAndConditions: String = "TERMS & CONDITIONS",
  val forLabel: String = "For",
  val signature: String = "Signature",
  val originalForRecipient: String = "ORIGINAL FOR RECIPIENT",
)

internal fun pdfLabelsFor(lang: String): PdfLabels =
  when (lang) {
    "hi" -> PdfLabels(
      item = "आइटम",
      qty = "मात्रा",
      rate = "दर",
      tax = "कर",
      total = "कुल",
      subtotal = "कर योग्य योग",
      discount = "छूट",
      grandTotal = "कुल राशि (INR)",
      paid = "भुगतान",
      balanceDue = "शेष देय",
      billTo = "बिल प्राप्तकर्ता",
      placeOfSupply = "आपूर्ति का स्थान",
      invoiceNumber = "बिल संख्या",
      invoiceDate = "बिल तिथि",
      dueDate = "देय तिथि",
      validTill = "वैधता तिथि",
      gstin = "GSTIN",
      phone = "फ़ोन",
      authorizedSignatory = "अधिकृत हस्ताक्षरकर्ता",
      hsnSac = "HSN/SAC",
      page = "पेज",
      of = "में से",
      continuedOnPage = "अगले पेज पर जारी",
      paymentReceipt = "भुगतान रसीद",
      receiptNumber = "रसीद संख्या",
      amountReceived = "प्राप्त राशि",
      paymentMode = "भुगतान माध्यम",
      createdFreeWithKarobar = "Karobar से मुफ़्त बनाया गया — मुफ़्त GST बिलिंग ऐप",
      amountInWords = "राशि शब्दों में",
      termsAndConditions = "नियम एवं शर्तें",
      forLabel = "वास्ते",
      signature = "हस्ताक्षर",
      originalForRecipient = "प्राप्तकर्ता हेतु मूल प्रति",
    )
    "gu" -> PdfLabels(
      item = "આઇટમ",
      qty = "જથ્થો",
      rate = "ભાવ",
      tax = "ટેક્સ",
      total = "કુલ",
      subtotal = "કરપાત્ર કુલ",
      discount = "ડિસ્કાઉન્ટ",
      grandTotal = "કુલ રકમ (INR)",
      paid = "ચૂકવેલ",
      balanceDue = "બાકી રકમ",
      billTo = "બિલ મેળવનાર",
      placeOfSupply = "સપ્લાયનું સ્થળ",
      invoiceNumber = "બિલ નંબર",
      invoiceDate = "બિલ તારીખ",
      dueDate = "છેલ્લી તારીખ",
      validTill = "માન્ય તારીખ",
      gstin = "GSTIN",
      phone = "ફોન",
      authorizedSignatory = "અધિકૃત સહી કરનાર",
      hsnSac = "HSN/SAC",
      page = "પેજ",
      of = "માંથી",
      continuedOnPage = "આગળના પેજ પર ચાલુ",
      paymentReceipt = "પેમેન્ટ રસીદ",
      receiptNumber = "રસીદ નંબર",
      amountReceived = "મળેલ રકમ",
      paymentMode = "ચુકવણી પદ્ધતિ",
      createdFreeWithKarobar = "Karobar થી મફત બનાવેલ — મફત GST બિલિંગ એપ",
      amountInWords = "રકમ શબ્દોમાં",
      termsAndConditions = "નિયમો અને શરતો",
      forLabel = "વતી",
      signature = "સહી",
      originalForRecipient = "મેળવનાર માટે મૂળ પ્રત",
    )
    "hig" -> PdfLabels(
      item = "Item",
      qty = "Qty",
      rate = "Rate",
      tax = "Tax",
      total = "Total",
      subtotal = "Taxable Subtotal",
      discount = "Discount",
      grandTotal = "GRAND TOTAL (INR)",
      paid = "Paid",
      balanceDue = "Baaki Balance",
      billTo = "BILL TO",
      placeOfSupply = "PLACE OF SUPPLY",
      invoiceNumber = "Bill No #",
      invoiceDate = "Bill Date",
      dueDate = "Due Date",
      validTill = "Valid Till",
      gstin = "GSTIN",
      phone = "Phone",
      authorizedSignatory = "Authorized Signatory",
      hsnSac = "HSN/SAC",
      page = "Page",
      of = "of",
      continuedOnPage = "Agle page par jaari",
      paymentReceipt = "PAYMENT RASEED",
      receiptNumber = "Raseed No",
      amountReceived = "Mili Raqam",
      paymentMode = "Payment Mode",
      createdFreeWithKarobar = "Karobar se free banaya gaya — Free GST Billing App",
      amountInWords = "RAQAM SHABDON MEIN",
      termsAndConditions = "SHARTEIN (TERMS & CONDITIONS)",
      forLabel = "For",
      signature = "Signature",
      originalForRecipient = "ORIGINAL FOR RECIPIENT",
    )
    else -> PdfLabels(
      item = "Item",
      qty = "Qty",
      rate = "Rate",
      tax = "Tax",
      total = "Total",
      subtotal = "Taxable Subtotal",
      discount = "Discount",
      grandTotal = "GRAND TOTAL (INR)",
      paid = "Paid",
      balanceDue = "Balance Due",
    )
  }

internal data class HsnTaxSummaryRow(
  val hsnSac: String,
  val taxablePaise: Long,
  val cgstPaise: Long,
  val sgstPaise: Long,
  val igstPaise: Long,
  val cessPaise: Long,
) {
  val totalTaxPaise: Long get() = cgstPaise + sgstPaise + igstPaise + cessPaise
}

internal data class ThemeStyleSpec(
  val outerFrame: String, // NONE, SINGLE, ACCENT_BOX, DOUBLE_GOLD
  val headerVariant: String, // LEFT_STRIPE, FULL_BANNER, MINIMAL, CENTER_CREST, GRID_BOX, COMPACT_A5L, GST_HEADER
  val tableGrid: String, // CLEAN_RULE, VERTICAL_BOXED
  val useSerif: Boolean = false,
  val showHsnSummary: Boolean = false,
  val filledGrandTotal: Boolean = false,
)

internal data class PreparedInvoiceLine(
  val globalIndex: Int,
  val line: InvoiceLineEntity,
  val nameLines: List<String>,
  val metaLines: List<String>,
  val rowH: Float,
)

internal data class InvoicePageSlice(
  val lines: List<PreparedInvoiceLine>,
  val isFirstPage: Boolean,
  val isLastPage: Boolean,
  val showSummaryOnly: Boolean = false,
)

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
      val rawDecoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
        ?: return Result.failure(IllegalArgumentException("Unable to decode image"))
      val decoded = applyExifOrientation(bytes, rawDecoded)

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

  private fun applyExifOrientation(bytes: ByteArray, bitmap: Bitmap): Bitmap {
    return try {
      val orientation = ExifInterface(ByteArrayInputStream(bytes))
        .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
      val matrix = Matrix()
      when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
        ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
        ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
        ExifInterface.ORIENTATION_TRANSPOSE -> { matrix.postRotate(90f); matrix.postScale(-1f, 1f) }
        ExifInterface.ORIENTATION_TRANSVERSE -> { matrix.postRotate(270f); matrix.postScale(-1f, 1f) }
        else -> return bitmap
      }
      Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true).also {
        if (it !== bitmap) bitmap.recycle()
      }
    } catch (_: Throwable) {
      bitmap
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

  internal fun computeBannerOuterMetrics(
    pageW: Float,
    margin: Float,
    scale: Float,
    bmpW: Int,
    bmpH: Int,
    maxInnerHeight: Float,
    minInnerHeight: Float,
  ): Pair<Float, Float> {
    val bannerWidth = (pageW - margin * 2f).coerceAtLeast(100f)
    val bannerPad = 4f * scale
    val innerW = (bannerWidth - bannerPad * 2f).coerceAtLeast(60f)
    val natH = (bmpH.toFloat() / bmpW.toFloat().coerceAtLeast(1f)) * innerW
    val drawH = natH.coerceIn(minInnerHeight * scale, maxInnerHeight * scale)
    return bannerWidth to (drawH + bannerPad * 2f)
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
    val footerImg =
      options.footerImagePathOverride
        ?: invCfg.customFooterImagePath.ifBlank { bizCfg.customFooterImagePath }
    val sigRemoved = hasPerInv && invCfg.signatureRemoved
    val typedText =
      when {
        sigRemoved -> ""
        options.typedSignatureTextOverride != null -> options.typedSignatureTextOverride
        invCfg.typedSignatureText.isNotBlank() -> invCfg.typedSignatureText
        else -> bizCfg.typedSignatureText
      }
    val typedStyle =
      options.typedSignatureStyleOverride?.ifBlank { null }
        ?: invCfg.typedSignatureStyle.ifBlank { bizCfg.typedSignatureStyle }
    val typedColor =
      options.typedSignatureColorHexOverride?.ifBlank { null }
        ?: invCfg.typedSignatureColorHex.ifBlank { bizCfg.typedSignatureColorHex.ifBlank { "#0F172A" } }
    val sigPath =
      when {
        sigRemoved -> ""
        !options.signaturePathOverride.isNullOrBlank() -> options.signaturePathOverride
        invCfg.signatureImagePathOverride.isNotBlank() -> invCfg.signatureImagePathOverride
        else -> business.signaturePath
      }
    val sigMode =
      when {
        sigRemoved -> ""
        !options.signatureModeOverride.isNullOrBlank() -> options.signatureModeOverride
        invCfg.signatureMode.isNotBlank() -> invCfg.signatureMode
        bizCfg.signatureMode.isNotBlank() -> bizCfg.signatureMode
        sigPath.isNotBlank() -> "IMAGE"
        typedText.isNotBlank() -> "TYPED"
        else -> ""
      }
    val resolvedTerms =
      when {
        options.termsOverride != null -> options.termsOverride
        invCfg.termsTextOverride.isNotBlank() -> invCfg.termsTextOverride
        else -> BusinessConfigCodec.resolveDefaultTermsText(business.termsAndConditions, bizCfg, invoice?.voucherType)
      }
    return ResolvedInvoiceCustomization(
      headerEnabled = headerEnabled,
      headerText = headerText,
      headerImagePath = headerImg,
      footerEnabled = footerEnabled,
      footerText = footerText,
      footerImagePath = footerImg,
      showSignature = options.showSignature && !sigRemoved,
      signaturePath = sigPath,
      signatureMode = sigMode,
      typedSignatureText = typedText,
      typedSignatureStyle = typedStyle,
      typedSignatureColorHex = typedColor,
      themeId = invCfg.themeIdOverride.ifBlank { business.selectedThemeId },
      themeColorHex = invCfg.themeColorHexOverride.ifBlank { business.themeColorHex },
      copyLabel = invCfg.invoiceCopyLabel.ifBlank { bizCfg.invoiceCopyLabel },
      termsText = resolvedTerms,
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

  internal fun themeStyleSpec(theme: InvoiceTheme): ThemeStyleSpec =
    when (theme) {
      InvoiceTheme.MODERN -> ThemeStyleSpec(outerFrame = "SINGLE", headerVariant = "LEFT_STRIPE", tableGrid = "CLEAN_RULE", filledGrandTotal = true)
      InvoiceTheme.SIMPLE -> ThemeStyleSpec(outerFrame = "NONE", headerVariant = "MINIMAL", tableGrid = "CLEAN_RULE")
      InvoiceTheme.ADVANCED_GST, InvoiceTheme.ADVANCED_GST_A5 -> ThemeStyleSpec(outerFrame = "SINGLE", headerVariant = "GST_HEADER", tableGrid = "VERTICAL_BOXED", showHsnSummary = true, filledGrandTotal = true)
      InvoiceTheme.BILLBOOK, InvoiceTheme.BILLBOOK_A5 -> ThemeStyleSpec(outerFrame = "ACCENT_BOX", headerVariant = "GRID_BOX", tableGrid = "VERTICAL_BOXED", filledGrandTotal = true)
      InvoiceTheme.A5_LANDSCAPE -> ThemeStyleSpec(outerFrame = "SINGLE", headerVariant = "COMPACT_A5L", tableGrid = "CLEAN_RULE")
      InvoiceTheme.STYLISH -> ThemeStyleSpec(outerFrame = "SINGLE", headerVariant = "FULL_BANNER", tableGrid = "CLEAN_RULE", filledGrandTotal = true)
      InvoiceTheme.TALLY -> ThemeStyleSpec(outerFrame = "ACCENT_BOX", headerVariant = "GRID_BOX", tableGrid = "VERTICAL_BOXED")
      InvoiceTheme.LUXURY -> ThemeStyleSpec(outerFrame = "DOUBLE_GOLD", headerVariant = "CENTER_CREST", tableGrid = "CLEAN_RULE", useSerif = true)
      InvoiceTheme.THERMAL -> ThemeStyleSpec(outerFrame = "NONE", headerVariant = "MINIMAL", tableGrid = "CLEAN_RULE")
    }

  internal fun buildHsnTaxSummary(lines: List<InvoiceLineEntity>): List<HsnTaxSummaryRow> =
    lines
      .groupBy { it.hsnSac.ifBlank { "N/A" } }
      .entries
      .sortedBy { it.key }
      .map { (hsn, grp) ->
        HsnTaxSummaryRow(
          hsnSac = hsn,
          taxablePaise = grp.sumOf { it.taxablePaise },
          cgstPaise = grp.sumOf { it.cgstPaise },
          sgstPaise = grp.sumOf { it.sgstPaise },
          igstPaise = grp.sumOf { it.igstPaise },
          cessPaise = grp.sumOf { it.cessPaise },
        )
      }

  /**
   * Pure deterministic content-aware paginator shared by BOTH live preview and final PDF export.
   * Prevents silently dropped lines and prevents summary/signatory collision with footer banners.
   */
  internal fun paginatePreparedLines(
    prepared: List<PreparedInvoiceLine>,
    page1BodyBudget: Float,
    contBodyBudget: Float,
    summaryBlockHeight: Float,
    isThermal: Boolean,
  ): List<InvoicePageSlice> {
    if (isThermal) {
      return listOf(InvoicePageSlice(lines = prepared, isFirstPage = true, isLastPage = true))
    }
    if (prepared.isEmpty()) {
      return listOf(InvoicePageSlice(lines = emptyList(), isFirstPage = true, isLastPage = true))
    }
    val slices = mutableListOf<InvoicePageSlice>()
    var idx = 0
    var pageNum = 0
    while (idx < prepared.size) {
      val budget = (if (pageNum == 0) page1BodyBudget else contBodyBudget).coerceAtLeast(48f)
      val chunk = mutableListOf<PreparedInvoiceLine>()
      var usedH = 0f
      while (idx < prepared.size) {
        val next = prepared[idx]
        if (chunk.isNotEmpty() && usedH + next.rowH > budget) break
        chunk += next
        usedH += next.rowH
        idx++
      }
      val reachedEnd = idx >= prepared.size
      if (!reachedEnd) {
        slices += InvoicePageSlice(lines = chunk, isFirstPage = pageNum == 0, isLastPage = false)
      } else {
        if (usedH + summaryBlockHeight <= budget) {
          slices += InvoicePageSlice(lines = chunk, isFirstPage = pageNum == 0, isLastPage = true)
        } else {
          slices += InvoicePageSlice(lines = chunk, isFirstPage = pageNum == 0, isLastPage = false)
          slices += InvoicePageSlice(lines = emptyList(), isFirstPage = false, isLastPage = true, showSummaryOnly = true)
        }
      }
      pageNum++
    }
    return slices
  }

  private fun computePagination(
    business: BusinessEntity,
    party: PartyEntity?,
    data: InvoiceWithLines,
    theme: InvoiceTheme,
    pageW: Int,
    pageH: Int,
    options: InvoiceRenderOptions,
  ): List<InvoicePageSlice> {
    if (theme.isThermal) {
      val prep = data.lines.mapIndexed { idx, l ->
        PreparedInvoiceLine(idx, l, listOf(l.name), emptyList(), 16f)
      }
      return listOf(InvoicePageSlice(prep, isFirstPage = true, isLastPage = true))
    }
    val inv = data.invoice
    val custom = resolveCustomization(business, inv, options)
    val spec = themeStyleSpec(theme)
    val margin = resolveMargin(theme, pageW)
    val rightX = pageW - margin
    val scale = resolveScale(theme, pageW)
    val baseFamily = if (spec.useSerif) Typeface.SERIF else Typeface.DEFAULT
    val bodyPaint = Paint().apply { textSize = 8.6f * scale; typeface = Typeface.create(baseFamily, Typeface.NORMAL) }
    val mutedPaint = Paint().apply { textSize = 7.6f * scale; typeface = Typeface.create(baseFamily, Typeface.NORMAL) }

    val colItem = margin + 22f * scale
    val colQtyRight = pageW * if (theme == InvoiceTheme.A5_LANDSCAPE) 0.58f else 0.54f
    val itemMaxW = (colQtyRight - colItem - 34f * scale).coerceAtLeast(100f)

    val prepared = data.lines.mapIndexed { idx, line ->
      val fullName = if (options.showHsn && line.hsnSac.isNotBlank()) "${line.name}  [HSN: ${line.hsnSac}]" else line.name
      val nameWrapped = wrapLinesSimple(fullName, bodyPaint, itemMaxW, 3).ifEmpty { listOf(line.name.take(36)) }
      val metaLines = buildList {
        if (line.batchNo.isNotBlank()) add("Batch: ${line.batchNo}")
        if (line.serialNumbersJson.isNotBlank()) add("SN: ${line.serialNumbersJson.take(54)}")
        val customCols = com.example.domain.BusinessConfigCodec.parseLineColumnValues(line.customColumnsJson)
        if (customCols.isNotEmpty()) add(customCols.entries.joinToString(" • ") { "${it.key}: ${it.value}" }.take(64))
      }
      val rowH = maxOf(18f * scale, (nameWrapped.size * 10.2f + metaLines.size * 8.2f + 7f) * scale)
      PreparedInvoiceLine(idx, line, nameWrapped, metaLines, rowH)
    }

    val footerReserve = computeFooterReserve(theme, pageW, scale, margin, custom)
    val bannerH =
      if (custom.headerEnabled && custom.headerImagePath.isNotBlank() && File(custom.headerImagePath).exists()) {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(custom.headerImagePath, opts)
        if (opts.outWidth > 0 && opts.outHeight > 0) {
          computeBannerOuterMetrics(pageW.toFloat(), margin, scale, opts.outWidth, opts.outHeight, 100f, 30f).second + 8f * scale
        } else 0f
      } else 0f
    val headerTextH = if (custom.headerEnabled && custom.headerText.isNotBlank()) 26f * scale else 0f
    val titleBandH = if (theme == InvoiceTheme.A5_LANDSCAPE) 34f * scale else 44f * scale
    val sellerAndPartyH =
      when {
        theme == InvoiceTheme.A5_LANDSCAPE -> 74f * scale
        spec.headerVariant == "CENTER_CREST" -> 142f * scale
        spec.headerVariant == "FULL_BANNER" -> 126f * scale
        else -> 136f * scale
      }
    val tblHdrH = 22f * scale
    val contHdrH = 22f * scale + tblHdrH
    val page1HdrH = bannerH + headerTextH + titleBandH + sellerAndPartyH + tblHdrH + 14f * scale

    val hsnCount = if (spec.showHsnSummary && inv.gstInvoice) buildHsnTaxSummary(data.lines).size else 0
    val hsnTableH = if (hsnCount > 0) (26f + hsnCount * 13f) * scale + 10f * scale else 0f
    val totalsRowCount = 4 +
      (if (inv.cgstPaise > 0) 1 else 0) +
      (if (inv.sgstPaise > 0) 1 else 0) +
      (if (inv.igstPaise > 0) 1 else 0) +
      (if (inv.cessPaise > 0) 1 else 0) +
      (if (inv.discountPaise > 0) 1 else 0) +
      (if (inv.additionalChargesPaise > 0) 1 else 0) +
      (if (inv.tcsPaise > 0) 1 else 0) +
      (if (inv.tdsPaise > 0) 1 else 0) +
      (if (inv.roundOffPaise != 0L) 1 else 0) +
      (if (inv.paidPaise > 0) 1 else 0)
    val sigH = if (custom.showSignature) 82f * scale else 0f
    val rightSummaryH = (totalsRowCount * 13.5f + 16f) * scale + sigH
    val effectiveTermsText = custom.termsText
    val termParagraphLines =
      if (effectiveTermsText.isNotBlank()) {
        effectiveTermsText.lines().map { it.trim() }.filter { it.isNotEmpty() }.size.coerceIn(1, 8)
      } else 0
    val leftSummaryH =
      (if (options.showBank && business.upiId.isNotBlank() && inv.grandTotalPaise > inv.paidPaise) 68f * scale else 0f) +
        (if (termParagraphLines > 0) (16f + termParagraphLines * 10f) * scale else 0f) +
        48f * scale
    val summaryBlockH = maxOf(rightSummaryH, leftSummaryH) + hsnTableH + 14f * scale

    val usableH = (pageH - margin * 2f - footerReserve - 8f * scale).coerceAtLeast(120f)
    val page1Budget = (usableH - page1HdrH).coerceAtLeast(48f)
    val contBudget = (usableH - contHdrH).coerceAtLeast(60f)
    return paginatePreparedLines(prepared, page1Budget, contBudget, summaryBlockH, isThermal = false)
  }

  private fun resolveMargin(theme: InvoiceTheme, pageW: Int): Float =
    when {
      theme.isThermal -> if (pageW < 200) 8f else 12f
      theme == InvoiceTheme.A5_LANDSCAPE -> 18f
      theme.isA5 -> 20f
      else -> 28f
    }

  private fun resolveScale(theme: InvoiceTheme, pageW: Int): Float =
    when {
      theme.isThermal -> if (pageW < 200) 0.62f else 0.72f
      theme == InvoiceTheme.A5_LANDSCAPE -> 0.74f
      theme.isA5 -> 0.84f
      else -> 1f
    }

  private fun computeFooterReserve(
    theme: InvoiceTheme,
    pageW: Int,
    scale: Float,
    margin: Float,
    custom: ResolvedInvoiceCustomization,
  ): Float {
    if (theme.isThermal) return 22f
    val hasFooterText = custom.footerEnabled && custom.footerText.isNotBlank()
    val footerImgFile = if (custom.footerEnabled && custom.footerImagePath.isNotBlank()) File(custom.footerImagePath).takeIf { it.exists() } else null
    val footerOuterH = footerImgFile?.let { f ->
      val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      BitmapFactory.decodeFile(f.absolutePath, opts)
      if (opts.outWidth > 0 && opts.outHeight > 0) {
        computeBannerOuterMetrics(pageW.toFloat(), margin, scale, opts.outWidth, opts.outHeight, 84f, 26f).second
      } else 0f
    } ?: 0f
    var r = 20f * scale
    if (hasFooterText) r += 16f * scale
    if (footerOuterH > 0f) r += footerOuterH + 10f * scale
    return r
  }

  private fun ellipsizeToWidth(text: String, paint: Paint, maxWidth: Float): String {
    if (text.isEmpty() || maxWidth <= 0f) return ""
    if (paint.measureText(text) <= maxWidth) return text
    val ellipsis = "…"
    val ellipsisW = paint.measureText(ellipsis)
    if (ellipsisW >= maxWidth) return ellipsis
    var count = paint.breakText(text, true, (maxWidth - ellipsisW).coerceAtLeast(0f), null)
    if (count > 0 && count < text.length && Character.isHighSurrogate(text[count - 1])) {
      count -= 1
    }
    return if (count <= 0) ellipsis else text.substring(0, count).trimEnd() + ellipsis
  }

  private fun wrapLinesSimple(text: String, paint: Paint, maxWidth: Float, maxLines: Int = 3): List<String> {
    val clean = text.replace('\r', ' ').replace('\n', ' ').trim()
    if (clean.isEmpty()) return emptyList()
    val words = clean.split(Regex("\\s+"))
    val out = mutableListOf<String>()
    var current = ""
    for (w in words) {
      val candidate = if (current.isEmpty()) w else "$current $w"
      if (paint.measureText(candidate) <= maxWidth) {
        current = candidate
      } else {
        if (current.isNotEmpty()) out.add(current)
        if (out.size >= maxLines) break
        current = w
      }
    }
    if (current.isNotEmpty() && out.size < maxLines) out.add(current)
    return out
  }

  /**
   * Returns the exact total number of pages for the current invoice + theme + options
   * using the shared [computePagination] engine.
   */
  fun countPreviewPages(
    business: BusinessEntity,
    theme: InvoiceTheme,
    colorHex: String = business.themeColorHex,
    options: InvoiceRenderOptions = InvoiceRenderOptions(),
    invoiceWithLines: InvoiceWithLines? = null,
    party: PartyEntity? = null,
    thermalWidthMm: Int = 80,
  ): Int {
    val (sampleP, sampleIwl) = rememberSampleIfNeeded(business, party, invoiceWithLines)
    val effectiveBiz = business.copy(selectedThemeId = theme.id, themeColorHex = colorHex)
    val (pageW, pageH) = resolvePageDimensions(theme, thermalWidthMm)
    return computePagination(effectiveBiz, sampleP, sampleIwl, theme, pageW, pageH, options).size.coerceAtLeast(1)
  }

  /**
   * Renders an offscreen preview bitmap using the exact same [computePagination] and [drawPage] PDF layout engine.
   * Ensures 100% visual consistency between Theme Preview, Multi-Page Live Preview, and exported PDFs without disk I/O.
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
    pageIndex: Int = 0,
  ): Bitmap {
    val (sampleP, sampleIwl) = rememberSampleIfNeeded(business, party, invoiceWithLines)
    val effectiveBiz = business.copy(selectedThemeId = theme.id, themeColorHex = colorHex)
    val (pageW, pageH) = resolvePageDimensions(theme, thermalWidthMm)
    val outW = targetWidthPx.coerceIn(320, 1280)
    val scale = outW.toFloat() / pageW.toFloat()
    val outH = (pageH * scale).toInt().coerceAtLeast(240)
    val bmp = Bitmap.createBitmap(outW, outH, Bitmap.Config.RGB_565)
    val canvas = Canvas(bmp)
    canvas.drawColor(Color.WHITE)
    canvas.save()
    canvas.scale(scale, scale)
    val slices = computePagination(effectiveBiz, sampleP, sampleIwl, theme, pageW, pageH, options)
    val safeIdx = pageIndex.coerceIn(0, slices.lastIndex)
    val slice = slices[safeIdx]
    drawPage(
      canvas = canvas,
      pageW = pageW,
      pageH = pageH,
      business = effectiveBiz,
      party = sampleP,
      data = sampleIwl,
      preparedLines = slice.lines,
      theme = theme,
      isFirstPage = slice.isFirstPage,
      isLastPage = slice.isLastPage,
      showSummaryOnly = slice.showSummaryOnly,
      pageNumber = safeIdx + 1,
      totalPages = slices.size,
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

  /**
   * Builds a deterministic, human-readable PDF filename identifying business, optional GSTIN,
   * document type (Invoice / Quotation / Proforma / etc.), and stable document number.
   * Never uses random numbers and never mutates the underlying invoice/quotation number.
   */
  fun buildDocumentFileName(
    business: BusinessEntity,
    invoice: InvoiceEntity,
  ): String {
    fun cleanSegment(raw: String, maxLen: Int): String =
      raw
        .trim()
        .replace(Regex("[\\\\/:*?\"<>|\\s\\r\\n]+"), "_")
        .replace(Regex("[^A-Za-z0-9._-]"), "_")
        .replace(Regex("_+"), "_")
        .trim('_', '.')
        .take(maxLen)
        .trim('_', '.')

    val bizPart = cleanSegment(business.legalName, 36).ifBlank { "Business" }
    val gstPart = cleanSegment(business.gstin.uppercase(Locale.ENGLISH), 15)
    val docTypePart = when (VoucherType.fromCode(invoice.voucherType)) {
      VoucherType.SALES_INVOICE -> "Invoice"
      VoucherType.QUOTATION -> "Quotation"
      VoucherType.PROFORMA -> "Proforma"
      VoucherType.SALES_ORDER -> "SalesOrder"
      VoucherType.DELIVERY_CHALLAN -> "Challan"
      VoucherType.CREDIT_NOTE -> "CreditNote"
      VoucherType.PURCHASE -> "Purchase"
      VoucherType.PURCHASE_ORDER -> "PurchaseOrder"
      VoucherType.DEBIT_NOTE -> "DebitNote"
    }
    val numPart = cleanSegment(invoice.invoiceNumber, 32).ifBlank { "DOC" }
    val segments = buildList {
      add(bizPart)
      if (gstPart.isNotBlank()) add(gstPart)
      add(docTypePart)
      add(numPart)
    }
    return "${segments.joinToString("_")}.pdf"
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
    val slices = computePagination(effectiveBiz, party, invoiceWithLines, theme, pageW, pageH, options)

    slices.forEachIndexed { pageIndex, slice ->
      val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, pageIndex + 1).create()
      val page = doc.startPage(pageInfo)
      drawPage(
        canvas = page.canvas,
        pageW = pageW,
        pageH = pageH,
        business = effectiveBiz,
        party = party,
        data = invoiceWithLines,
        preparedLines = slice.lines,
        theme = theme,
        isFirstPage = slice.isFirstPage,
        isLastPage = slice.isLastPage,
        showSummaryOnly = slice.showSummaryOnly,
        pageNumber = pageIndex + 1,
        totalPages = slices.size,
        options = options,
      )
      doc.finishPage(page)
    }

    val outDir = File(context.filesDir, "invoices").apply { mkdirs() }
    val fileName = buildDocumentFileName(business, inv)
    val outFile = File(outDir, fileName)
    FileOutputStream(outFile).use { fos -> doc.writeTo(fos) }
    doc.close()
    return outFile
  }

  fun generateAndSharePaymentReceiptPdf(
    context: Context,
    business: BusinessEntity,
    payment: PaymentEntity,
    party: PartyEntity?,
    languageCode: String = "en",
  ): Result<Uri> {
    return try {
      val pdfLbl = pdfLabelsFor(languageCode)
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
      val title = if (payment.direction == "IN") pdfLbl.paymentReceipt else "PAYMENT VOUCHER"
      c.drawText(title, 30f, y, titleP)
      y += 18f
      c.drawText(business.legalName, 30f, y, headP); y += 13f
      if (business.gstin.isNotBlank()) { c.drawText("${pdfLbl.gstin}: ${business.gstin}", 30f, y, mutedP); y += 12f }
      if (business.phone.isNotBlank()) { c.drawText("${pdfLbl.phone}: ${business.phone}", 30f, y, mutedP); y += 12f }
      y += 6f
      c.drawLine(30f, y, 390f, y, mutedP); y += 18f

      c.drawText(if (payment.direction == "IN") "Received From:" else "Paid To:", 30f, y, mutedP); y += 13f
      c.drawText(payment.partyName, 30f, y, headP); y += 13f
      party?.phone?.takeIf { it.isNotBlank() }?.let { c.drawText("${pdfLbl.phone}: $it", 30f, y, mutedP); y += 12f }
      y += 8f

      if (payment.receiptNumber.isNotBlank()) { c.drawText("${pdfLbl.receiptNumber}: ${payment.receiptNumber}", 30f, y, headP); y += 15f }
      c.drawText("Date: ${df.format(Date(payment.paymentDateMs))}", 30f, y, bodyP); y += 15f
      c.drawText("${pdfLbl.paymentMode}: ${payment.paymentMode} (${payment.chequeStatus})", 30f, y, bodyP); y += 15f
      if (payment.referenceNo.isNotBlank()) { c.drawText("Ref / Cheque No: ${payment.referenceNo}", 30f, y, bodyP); y += 15f }
      if (payment.bankName.isNotBlank()) { c.drawText("Bank: ${payment.bankName}", 30f, y, bodyP); y += 15f }
      if (payment.tdsPaise > 0L) { c.drawText("TDS Deducted: ${GstCalculator.formatInr(payment.tdsPaise)}", 30f, y, bodyP); y += 15f }
      if (payment.discountPaise > 0L) { c.drawText("Settlement Discount: ${GstCalculator.formatInr(payment.discountPaise)}", 30f, y, bodyP); y += 15f }
      y += 8f
      c.drawText("${pdfLbl.amountReceived}: ${GstCalculator.formatInr(payment.amountPaise)}", 30f, y, titleP); y += 16f
      if (payment.discountPaise > 0L) {
        c.drawText("Total Settled: ${GstCalculator.formatInr(payment.amountPaise + payment.discountPaise)}", 30f, y, bodyP); y += 14f
      }
      c.drawText(GstCalculator.amountInWords(payment.amountPaise), 30f, y, mutedP); y += 18f
      if (payment.notes.isNotBlank()) { c.drawText("Notes: ${payment.notes.take(64)}", 30f, y, mutedP); y += 16f }

      c.drawText("${pdfLbl.authorizedSignatory} • ${business.legalName}", 30f, 382f, mutedP)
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
    preparedLines: List<PreparedInvoiceLine>,
    theme: InvoiceTheme,
    isFirstPage: Boolean,
    isLastPage: Boolean,
    showSummaryOnly: Boolean = false,
    pageNumber: Int,
    totalPages: Int,
    options: InvoiceRenderOptions = InvoiceRenderOptions(),
  ) {
    val inv = data.invoice
    val custom = resolveCustomization(business, inv, options)
    val spec = themeStyleSpec(theme)
    val dateFmt = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)
    val margin = resolveMargin(theme, pageW)
    val rightX = pageW - margin
    val accent = parseAccentColor(custom.themeColorHex.ifBlank { business.themeColorHex }, theme)
    val scale = resolveScale(theme, pageW)
    val baseFamily = if (spec.useSerif) Typeface.SERIF else Typeface.DEFAULT

    val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = accent
      textSize = 16.5f * scale
      typeface = Typeface.create(baseFamily, Typeface.BOLD)
    }
    val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.parseColor("#0F172A")
      textSize = 10.2f * scale
      typeface = Typeface.create(baseFamily, Typeface.BOLD)
    }
    val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.parseColor("#1E293B")
      textSize = 8.6f * scale
      typeface = Typeface.create(baseFamily, Typeface.NORMAL)
    }
    val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.parseColor("#64748B")
      textSize = 7.6f * scale
      typeface = Typeface.create(baseFamily, Typeface.NORMAL)
    }
    val smallBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.parseColor("#334155")
      textSize = 7.3f * scale
      typeface = Typeface.create(baseFamily, Typeface.BOLD)
    }
    val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#CBD5E1"); strokeWidth = 0.8f }
    val lightDividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E2E8F0"); strokeWidth = 0.55f }
    val boxFillSoft = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F8FAFC"); style = Paint.Style.FILL }
    val zebraFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (spec.useSerif) Color.parseColor("#FDFBF7") else Color.parseColor("#F8FAFC"); style = Paint.Style.FILL }
    val accentTintFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(16, Color.red(accent), Color.green(accent), Color.blue(accent)); style = Paint.Style.FILL }
    val accentStrongFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(30, Color.red(accent), Color.green(accent), Color.blue(accent)); style = Paint.Style.FILL }
    val headerFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color =
        when (theme) {
          InvoiceTheme.STYLISH, InvoiceTheme.MODERN -> Color.argb(24, Color.red(accent), Color.green(accent), Color.blue(accent))
          InvoiceTheme.LUXURY -> Color.parseColor("#FAF5EB")
          InvoiceTheme.SIMPLE, InvoiceTheme.THERMAL -> Color.parseColor("#F1F5F9")
          InvoiceTheme.TALLY -> Color.parseColor("#E2E8F0")
          else -> Color.parseColor("#EEF2F7")
        }
      style = Paint.Style.FILL
    }

    // Distinct Outer Page Frame per Theme
    if (!theme.isThermal) {
      val frameRect = RectF(margin - 8f, margin - 8f, rightX + 8f, pageH - margin + 8f)
      when (spec.outerFrame) {
        "DOUBLE_GOLD" -> {
          canvas.drawRect(frameRect, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent; style = Paint.Style.STROKE; strokeWidth = 1.6f })
          val inner = RectF(frameRect.left + 3.5f, frameRect.top + 3.5f, frameRect.right - 3.5f, frameRect.bottom - 3.5f)
          canvas.drawRect(inner, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#B48A3E"); style = Paint.Style.STROKE; strokeWidth = 0.7f })
        }
        "ACCENT_BOX" -> {
          canvas.drawRect(frameRect, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent; style = Paint.Style.STROKE; strokeWidth = 1.15f })
        }
        "SINGLE" -> {
          canvas.drawRoundRect(frameRect, 4f, 4f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#CBD5E1"); style = Paint.Style.STROKE; strokeWidth = 0.8f })
        }
        else -> { /* SIMPLE minimalist: crisp open page whitespace */ }
      }
    }

    var y = margin + (if (spec.outerFrame == "DOUBLE_GOLD") 6f else 4f)
    val docTitle = resolveDocumentTitle(business, inv)
    val complianceFootnote = resolveComplianceFootnote(business, inv)
    val hasFooterText = custom.footerEnabled && custom.footerText.isNotBlank()
    val bannerPad = 4f * scale
    val footerImgFile =
      if (!theme.isThermal && custom.footerEnabled && custom.footerImagePath.isNotBlank()) {
        File(custom.footerImagePath).takeIf { it.exists() }
      } else null
    val footerBmpBounds = footerImgFile?.let { f ->
      val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      BitmapFactory.decodeFile(f.absolutePath, opts)
      if (opts.outWidth > 0 && opts.outHeight > 0) opts.outWidth to opts.outHeight else null
    }
    val footerOuterH =
      if (footerBmpBounds != null) {
        computeBannerOuterMetrics(pageW.toFloat(), margin, scale, footerBmpBounds.first, footerBmpBounds.second, 84f, 26f).second
      } else 0f
    val hasFooterImage = footerImgFile != null && footerOuterH > 0f
    val footerReserve = computeFooterReserve(theme, pageW, scale, margin, custom)

    // Optional Custom Header Banner / Text (broad printable width inside intentional margins + padding)
    if (isFirstPage && custom.headerEnabled) {
      var drewHeader = false
      if (!theme.isThermal && custom.headerImagePath.isNotBlank()) {
        val hFile = File(custom.headerImagePath)
        if (hFile.exists()) {
          val hBmp = BitmapFactory.decodeFile(hFile.absolutePath)
          if (hBmp != null) {
            val headerOuterH = computeBannerOuterMetrics(pageW.toFloat(), margin, scale, hBmp.width, hBmp.height, 100f, 30f).second
            val outerBox = RectF(margin, y, rightX, y + headerOuterH)
            canvas.drawRoundRect(outerBox, 4f, 4f, boxFillSoft)
            canvas.drawRoundRect(outerBox, 4f, 4f, Paint(lightDividerPaint).apply { style = Paint.Style.STROKE })
            val innerBox = RectF(outerBox.left + bannerPad, outerBox.top + bannerPad, outerBox.right - bannerPad, outerBox.bottom - bannerPad)
            val dst = fitAspectRect(hBmp.width, hBmp.height, innerBox, alignCenter = true)
            canvas.drawBitmap(hBmp, null, dst, null)
            hBmp.recycle()
            y = outerBox.bottom + 6f * scale
            drewHeader = true
          }
        }
      }
      if (custom.headerText.isNotBlank()) {
        val linesH = custom.headerText.lines().map { it.trim() }.filter { it.isNotEmpty() }.take(2)
        if (linesH.isNotEmpty()) {
          val hBoxBot = y + (linesH.size * 10.5f * scale) + 8f * scale
          canvas.drawRoundRect(RectF(margin, y, rightX, hBoxBot), 3f, 3f, accentTintFill)
          val hTextPaint = Paint(mutedPaint).apply {
            color = accent
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(baseFamily, Typeface.BOLD)
          }
          var ty = y + 11f * scale
          val hdrMaxW = (rightX - margin - 12f * scale).coerceAtLeast(40f)
          linesH.forEach { hl ->
            canvas.drawText(ellipsizeToWidth(hl, hTextPaint, hdrMaxW), pageW / 2f, ty, hTextPaint)
            ty += 10.5f * scale
          }
          y = hBoxBot + 6f * scale
          drewHeader = true
        }
      }
      if (drewHeader) {
        canvas.drawLine(margin, y, rightX, y, lightDividerPaint)
        y += 6f * scale
      }
    }

    val pdfLbl = pdfLabelsFor(options.languageCode)

    // Helper: draw Seller logo + wrapped info inside bounded width
    fun drawSellerDetails(xStart: Float, yStart: Float, maxW: Float, textColor: Int, mutedColor: Int, allowLogo: Boolean = true): Float {
      var textX = xStart
      val topY = yStart
      val logoBoxSize = 44f * scale
      if (allowLogo && !theme.isThermal && business.logoPath.isNotBlank()) {
        val logoFile = File(business.logoPath)
        if (logoFile.exists()) {
          val bmp = BitmapFactory.decodeFile(logoFile.absolutePath)
          if (bmp != null) {
            val logoBox = RectF(xStart, topY, xStart + logoBoxSize, topY + logoBoxSize)
            canvas.drawRoundRect(logoBox, 4f, 4f, Paint().apply { color = Color.WHITE; style = Paint.Style.FILL })
            canvas.drawRoundRect(logoBox, 4f, 4f, Paint(lightDividerPaint).apply { style = Paint.Style.STROKE })
            val innerBox = RectF(logoBox.left + 3f, logoBox.top + 3f, logoBox.right - 3f, logoBox.bottom - 3f)
            canvas.drawBitmap(bmp, null, fitAspectRect(bmp.width, bmp.height, innerBox, alignCenter = true), null)
            bmp.recycle()
            textX = logoBox.right + 9f * scale
          }
        }
      }
      val availW = (maxW - (textX - xStart)).coerceAtLeast(80f)
      val nameP = Paint(headerPaint).apply { color = textColor; textSize = (if (theme.isThermal) 10f else 11.8f) * scale }
      val infoP = Paint(mutedPaint).apply { color = mutedColor }
      val gstP = Paint(smallBoldPaint).apply { color = textColor }
      var sy = topY + 10f * scale
      wrapLinesSimple(business.legalName, nameP, availW, 2).forEach { ln ->
        canvas.drawText(ln, textX, sy, nameP); sy += 11.5f * scale
      }
      if (business.tradeName.isNotBlank() && !business.tradeName.equals(business.legalName, ignoreCase = true)) {
        wrapLinesSimple(business.tradeName, infoP, availW, 1).forEach { ln ->
          canvas.drawText(ln, textX, sy, infoP); sy += 9.2f * scale
        }
      }
      if (business.gstin.isNotBlank()) {
        canvas.drawText("${pdfLbl.gstin}: ${business.gstin}", textX, sy, gstP); sy += 9.2f * scale
      }
      if (complianceFootnote.isNotBlank()) {
        wrapLinesSimple(complianceFootnote, infoP, availW, 1).forEach { ln ->
          canvas.drawText(ln, textX, sy, infoP); sy += 9f * scale
        }
      }
      val contact = listOfNotNull(
        business.phone.takeIf { it.isNotBlank() }?.let { "${pdfLbl.phone}: $it" },
        business.email.takeIf { it.isNotBlank() },
      ).joinToString("  •  ")
      if (contact.isNotBlank()) {
        wrapLinesSimple(contact, infoP, availW, 1).forEach { ln ->
          canvas.drawText(ln, textX, sy, infoP); sy += 9f * scale
        }
      }
      val addrText = if (business.address.isNotBlank()) "${business.address}, ${business.stateName} (${business.stateCode})" else "State: ${business.stateName} (${business.stateCode})"
      wrapLinesSimple(addrText, infoP, availW, 2).forEach { ln ->
        canvas.drawText(ln, textX, sy, infoP); sy += 9f * scale
      }
      return maxOf(sy, if (textX > xStart) topY + logoBoxSize + 4f * scale else sy)
    }

    // Helper: draw bordered 2-column Bill To & Supply Metadata card
    fun drawBillToGrid(topY: Float, boxed: Boolean, compact: Boolean = false): Float {
      val midX = margin + (rightX - margin) * (if (compact) 0.50f else 0.56f)
      val leftMaxW = (midX - margin - 14f).coerceAtLeast(80f)
      val rightMaxW = (rightX - midX - 14f).coerceAtLeast(80f)
      val partyNameLines = wrapLinesSimple(inv.partyName, headerPaint, leftMaxW, 2).ifEmpty { listOf(inv.partyName) }
      val billAddrLines = party?.billingAddress?.takeIf { it.isNotBlank() }?.let { wrapLinesSimple(it, mutedPaint, leftMaxW, 2) }.orEmpty()
      val shipLines = inv.shippingAddress.takeIf { it.isNotBlank() }?.let { wrapLinesSimple("Ship To: $it", mutedPaint, rightMaxW, 2) }.orEmpty()
      val supplyLabel = if (inv.supplyType == SupplyType.INTRA_STATE.name) "Intra-State (CGST + SGST)" else "Inter-State (IGST)"
      val pState = party?.stateName ?: inv.partyStateCode

      val leftH = 14f * scale + partyNameLines.size * 10.5f * scale +
        (if (inv.partyGstin.isNotBlank()) 9.5f * scale else 0f) +
        (if (!party?.phone.isNullOrBlank()) 9.2f * scale else 0f) +
        billAddrLines.size * 9f * scale
      val rightH = 34f * scale +
        (if (inv.poNumber.isNotBlank()) 9.2f * scale else 0f) +
        shipLines.size * 9f * scale
      val infoH = maxOf(leftH, rightH, if (compact) 42f * scale else 50f * scale) + 8f * scale
      val rect = RectF(margin, topY, rightX, topY + infoH)
      if (boxed) {
        canvas.drawRect(rect, boxFillSoft)
        canvas.drawRect(rect, Paint(linePaint).apply { color = if (spec.outerFrame == "ACCENT_BOX") accent else Color.parseColor("#CBD5E1"); style = Paint.Style.STROKE; strokeWidth = 0.8f })
        canvas.drawLine(midX, topY, midX, topY + infoH, linePaint)
      } else {
        canvas.drawRoundRect(rect, 4f, 4f, boxFillSoft)
        canvas.drawRoundRect(rect, 4f, 4f, Paint(lightDividerPaint).apply { style = Paint.Style.STROKE })
        canvas.drawLine(midX, topY + 6f, midX, topY + infoH - 6f, lightDividerPaint)
      }
      var ly = topY + 11f * scale
      canvas.drawText(pdfLbl.billTo, margin + 8f, ly, Paint(smallBoldPaint).apply { color = accent }); ly += 10.5f * scale
      partyNameLines.forEach { ln -> canvas.drawText(ln, margin + 8f, ly, headerPaint); ly += 10.5f * scale }
      if (inv.partyGstin.isNotBlank()) { canvas.drawText("${pdfLbl.gstin}: ${inv.partyGstin}", margin + 8f, ly, bodyPaint); ly += 9.5f * scale }
      if (!party?.phone.isNullOrBlank()) { canvas.drawText("${pdfLbl.phone}: ${party.phone}", margin + 8f, ly, mutedPaint); ly += 9.2f * scale }
      billAddrLines.forEach { ln -> canvas.drawText(ln, margin + 8f, ly, mutedPaint); ly += 9f * scale }

      var ry = topY + 11f * scale
      canvas.drawText(pdfLbl.placeOfSupply, midX + 8f, ry, Paint(smallBoldPaint).apply { color = accent }); ry += 10.5f * scale
      canvas.drawText(supplyLabel, midX + 8f, ry, bodyPaint); ry += 9.8f * scale
      canvas.drawText("State: $pState (${inv.partyStateCode})", midX + 8f, ry, mutedPaint); ry += 9.2f * scale
      if (inv.poNumber.isNotBlank()) { canvas.drawText("PO / Ref #: ${inv.poNumber}", midX + 8f, ry, mutedPaint); ry += 9.2f * scale }
      shipLines.forEach { ln -> canvas.drawText(ln, midX + 8f, ry, mutedPaint); ry += 9f * scale }
      return topY + infoH + 8f * scale
    }

    // =========================================================================
    // DISTINCT THEME HEADERS
    // =========================================================================
    if (theme.isThermal) {
      titlePaint.textAlign = Paint.Align.CENTER
      canvas.drawText(business.legalName.take(28), pageW / 2f, y + 10f, titlePaint)
      titlePaint.textAlign = Paint.Align.LEFT
      y += 14f
      mutedPaint.textAlign = Paint.Align.CENTER
      if (business.gstin.isNotBlank()) { canvas.drawText("${pdfLbl.gstin}: ${business.gstin}", pageW / 2f, y, mutedPaint); y += 9f }
      if (business.phone.isNotBlank()) { canvas.drawText("${pdfLbl.phone}: ${business.phone}", pageW / 2f, y, mutedPaint); y += 9f }
      canvas.drawText("$docTitle  #${inv.invoiceNumber}", pageW / 2f, y, smallBoldPaint.apply { textAlign = Paint.Align.CENTER }); smallBoldPaint.textAlign = Paint.Align.LEFT; y += 9f
      canvas.drawText(dateFmt.format(Date(inv.invoiceDateMs)), pageW / 2f, y, mutedPaint); y += 8f
      mutedPaint.textAlign = Paint.Align.LEFT
      val dashP = Paint(linePaint).apply { pathEffect = android.graphics.DashPathEffect(floatArrayOf(4f, 3f), 0f) }
      canvas.drawLine(margin, y, rightX, y, dashP); y += 9f
      canvas.drawText("${pdfLbl.billTo}: ${inv.partyName.take(24)}", margin, y, bodyPaint); y += 9f
      if (inv.partyGstin.isNotBlank()) { canvas.drawText("${pdfLbl.gstin}: ${inv.partyGstin}", margin, y, mutedPaint); y += 8f }
    } else if (!isFirstPage) {
      // Sleek continuation page header
      val contBarH = 20f * scale
      canvas.drawRoundRect(RectF(margin, y, rightX, y + contBarH), 3f, 3f, headerFillPaint)
      val rightLbl = Paint(mutedPaint).apply { textAlign = Paint.Align.RIGHT }
      val rightText = ellipsizeToWidth("Continued — ${pdfLbl.page} $pageNumber ${pdfLbl.of} $totalPages", rightLbl, (rightX - margin) * 0.42f)
      val rightW = rightLbl.measureText(rightText)
      val leftMaxW = (rightX - margin - 24f - rightW).coerceAtLeast(60f)
      canvas.drawText(ellipsizeToWidth("${business.legalName}  •  $docTitle #${inv.invoiceNumber}", smallBoldPaint, leftMaxW), margin + 8f, y + 13f * scale, smallBoldPaint)
      canvas.drawText(rightText, rightX - 8f, y + 13f * scale, rightLbl)
      y += contBarH + 8f * scale
    } else {
      when (spec.headerVariant) {
        "FULL_BANNER" -> {
          // STYLISH: Bold full-width deep accent banner with white seller info + pill Invoice # badge
          val bandH = 82f * scale
          val bandRect = RectF(margin, y, rightX, y + bandH)
          canvas.drawRoundRect(bandRect, 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent; style = Paint.Style.FILL })
          val pillW = (148f * scale).coerceAtMost((rightX - margin) * 0.42f)
          val pillRect = RectF(rightX - pillW - 10f, y + 10f * scale, rightX - 10f, y + 66f * scale)
          val sellerMaxW = (pillRect.left - (margin + 12f) - 10f * scale).coerceAtLeast(80f)
          drawSellerDetails(margin + 12f, y + 10f * scale, sellerMaxW, Color.WHITE, Color.argb(225, 255, 255, 255), allowLogo = true)
          canvas.drawRoundRect(pillRect, 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(42, 255, 255, 255); style = Paint.Style.FILL })
          val wt = Paint(titlePaint).apply { color = Color.WHITE; textSize = 12.5f * scale; textAlign = Paint.Align.RIGHT }
          val wn = Paint(headerPaint).apply { color = Color.WHITE; textAlign = Paint.Align.RIGHT }
          val ws = Paint(mutedPaint).apply { color = Color.argb(235, 255, 255, 255); textAlign = Paint.Align.RIGHT }
          val pillInnerW = (pillRect.width() - 16f).coerceAtLeast(40f)
          canvas.drawText(ellipsizeToWidth(docTitle, wt, pillInnerW), pillRect.right - 8f, pillRect.top + 15f * scale, wt)
          canvas.drawText(ellipsizeToWidth("# ${inv.invoiceNumber}", wn, pillInnerW), pillRect.right - 8f, pillRect.top + 28f * scale, wn)
          canvas.drawText(ellipsizeToWidth("Date: ${dateFmt.format(Date(inv.invoiceDateMs))}", ws, pillInnerW), pillRect.right - 8f, pillRect.top + 39f * scale, ws)
          if (inv.dueDateMs != null) {
            val dLbl = if (VoucherType.fromCode(inv.voucherType) == VoucherType.QUOTATION) pdfLbl.validTill else pdfLbl.dueDate
            canvas.drawText(ellipsizeToWidth("$dLbl: ${dateFmt.format(Date(inv.dueDateMs))}", ws, pillInnerW), pillRect.right - 8f, pillRect.top + 49f * scale, ws)
          }
          y = bandRect.bottom + 10f * scale
          y = drawBillToGrid(y, boxed = false)
        }
        "CENTER_CREST" -> {
          // LUXURY: Centered classic serif stationery header with gold ornament line
          val gold = Color.parseColor("#B48A3E")
          val centerX = pageW / 2f
          val crestTitle = Paint(titlePaint).apply { textAlign = Paint.Align.CENTER; textSize = 17.5f * scale; letterSpacing = 0.08f }
          val subSerif = Paint(mutedPaint).apply { textAlign = Paint.Align.CENTER; color = Color.parseColor("#475569") }
          val crestMaxW = (rightX - margin - 24f).coerceAtLeast(80f)
          if (business.logoPath.isNotBlank() && File(business.logoPath).exists()) {
            val lb = BitmapFactory.decodeFile(business.logoPath)
            if (lb != null) {
              val sz = 36f * scale
              canvas.drawBitmap(lb, null, fitAspectRect(lb.width, lb.height, RectF(centerX - sz / 2f, y, centerX + sz / 2f, y + sz), alignCenter = true), null)
              lb.recycle()
              y += sz + 4f * scale
            }
          }
          wrapLinesSimple(business.legalName.uppercase(), crestTitle, crestMaxW, 2).forEach { ln ->
            canvas.drawText(ln, centerX, y + 12f * scale, crestTitle); y += 16f * scale
          }
          if (business.gstin.isNotBlank()) { canvas.drawText(ellipsizeToWidth("${pdfLbl.gstin}: ${business.gstin}", subSerif, crestMaxW), centerX, y + 6f * scale, subSerif); y += 10f * scale }
          val metaLine = listOfNotNull(business.address.takeIf { it.isNotBlank() }, business.phone.takeIf { it.isNotBlank() }?.let { "${pdfLbl.phone}: $it" }).joinToString("  •  ")
          if (metaLine.isNotBlank()) {
            wrapLinesSimple(metaLine, subSerif, (rightX - margin - 32f).coerceAtLeast(80f), 1).forEach { ln -> canvas.drawText(ln, centerX, y + 6f * scale, subSerif); y += 10f * scale }
          }
          y += 4f * scale
          canvas.drawLine(margin + 24f, y, rightX - 24f, y, Paint().apply { color = gold; strokeWidth = 1f })
          y += 14f * scale
          val docP = Paint(smallBoldPaint).apply { color = accent; textAlign = Paint.Align.CENTER; letterSpacing = 0.14f; textSize = 9.5f * scale }
          canvas.drawText(ellipsizeToWidth("$docTitle  —  #${inv.invoiceNumber}  •  ${dateFmt.format(Date(inv.invoiceDateMs))}", docP, crestMaxW), centerX, y, docP)
          if (custom.copyLabel.isNotBlank()) {
            y += 9.5f * scale
            val cpP = Paint(mutedPaint).apply { textAlign = Paint.Align.CENTER }
            canvas.drawText(ellipsizeToWidth(custom.copyLabel, cpP, crestMaxW), centerX, y, cpP)
          }
          y += 10f * scale
          y = drawBillToGrid(y, boxed = false)
        }
        "MINIMAL" -> {
          // SIMPLE: Open whitespace editorial layout, zero borders, crisp bottom rule
          val leftEnd = drawSellerDetails(margin, y, (rightX - margin) * 0.56f, Color.parseColor("#0F172A"), Color.parseColor("#64748B"))
          val mpTitle = Paint(titlePaint).apply { textAlign = Paint.Align.RIGHT; textSize = 18f * scale }
          val mpSub = Paint(mutedPaint).apply { textAlign = Paint.Align.RIGHT }
          val mpNum = Paint(headerPaint).apply { textAlign = Paint.Align.RIGHT }
          val rightColMaxW = ((rightX - margin) * 0.40f).coerceAtLeast(60f)
          var ry = y + 14f * scale
          canvas.drawText(ellipsizeToWidth(docTitle, mpTitle, rightColMaxW), rightX, ry, mpTitle); ry += 14f * scale
          canvas.drawText(ellipsizeToWidth("# ${inv.invoiceNumber}", mpNum, rightColMaxW), rightX, ry, mpNum); ry += 11f * scale
          canvas.drawText(ellipsizeToWidth("Date: ${dateFmt.format(Date(inv.invoiceDateMs))}", mpSub, rightColMaxW), rightX, ry, mpSub); ry += 10f * scale
          if (inv.dueDateMs != null) {
            val dLbl = if (VoucherType.fromCode(inv.voucherType) == VoucherType.QUOTATION) pdfLbl.validTill else pdfLbl.dueDate
            canvas.drawText(ellipsizeToWidth("$dLbl: ${dateFmt.format(Date(inv.dueDateMs))}", mpSub, rightColMaxW), rightX, ry, mpSub); ry += 10f * scale
          }
          y = maxOf(leftEnd, ry) + 6f * scale
          canvas.drawLine(margin, y, rightX, y, Paint().apply { color = Color.parseColor("#0F172A"); strokeWidth = 1.2f })
          y += 10f * scale
          y = drawBillToGrid(y, boxed = false)
        }
        "GRID_BOX" -> {
          // TALLY & BILLBOOK: Iconic structured boxed GST header grid
          val boxTop = y
          val hdrH = 26f * scale
          canvas.drawRect(margin, boxTop, rightX, boxTop + hdrH, if (theme == InvoiceTheme.BILLBOOK || theme == InvoiceTheme.BILLBOOK_A5) Paint().apply { color = accent; style = Paint.Style.FILL } else headerFillPaint)
          val titleCol = if (theme == InvoiceTheme.BILLBOOK || theme == InvoiceTheme.BILLBOOK_A5) Color.WHITE else Color.parseColor("#0F172A")
          val copyPaint = Paint(mutedPaint).apply { color = titleCol; textAlign = Paint.Align.RIGHT }
          val copyDrawn = if (custom.copyLabel.isNotBlank()) ellipsizeToWidth(custom.copyLabel, copyPaint, (rightX - margin) * 0.36f) else ""
          val copyW = if (copyDrawn.isNotEmpty()) copyPaint.measureText(copyDrawn) else 0f
          val hdrTitlePaint = Paint(titlePaint).apply { color = titleCol; textSize = 13f * scale }
          val titleMaxW = (rightX - margin - 24f - copyW).coerceAtLeast(60f)
          canvas.drawText(ellipsizeToWidth(docTitle, hdrTitlePaint, titleMaxW), margin + 8f, boxTop + 17f * scale, hdrTitlePaint)
          if (copyDrawn.isNotEmpty()) {
            canvas.drawText(copyDrawn, rightX - 8f, boxTop + 16f * scale, copyPaint)
          }
          val gridTop = boxTop + hdrH
          val midX = margin + (rightX - margin) * 0.58f
          val sellerEnd = drawSellerDetails(margin + 8f, gridTop + 6f * scale, (midX - margin - 14f), Color.parseColor("#0F172A"), Color.parseColor("#475569"))
          var my = gridTop + 16f * scale
          val metaLbl = Paint(mutedPaint)
          val metaVal = Paint(smallBoldPaint).apply { textAlign = Paint.Align.RIGHT }
          fun drawMeta(k: String, v: String) {
            val kW = metaLbl.measureText(k)
            val vMaxW = (rightX - midX - 20f - kW).coerceAtLeast(40f)
            canvas.drawText(k, midX + 8f, my, metaLbl)
            canvas.drawText(ellipsizeToWidth(v, metaVal, vMaxW), rightX - 8f, my, metaVal)
            my += 12.5f * scale
            canvas.drawLine(midX, my - 8.5f * scale, rightX, my - 8.5f * scale, lightDividerPaint)
          }
          drawMeta(pdfLbl.invoiceNumber, inv.invoiceNumber)
          drawMeta(pdfLbl.invoiceDate, dateFmt.format(Date(inv.invoiceDateMs)))
          if (inv.dueDateMs != null) drawMeta(if (VoucherType.fromCode(inv.voucherType) == VoucherType.QUOTATION) pdfLbl.validTill else pdfLbl.dueDate, dateFmt.format(Date(inv.dueDateMs)))
          if (inv.poNumber.isNotBlank()) drawMeta("PO / Ref #", inv.poNumber)
          val gridBot = maxOf(sellerEnd + 6f * scale, my)
          canvas.drawRect(margin, boxTop, rightX, gridBot, Paint().apply { color = accent; style = Paint.Style.STROKE; strokeWidth = 0.9f })
          canvas.drawLine(midX, gridTop, midX, gridBot, Paint().apply { color = accent; strokeWidth = 0.7f })
          y = gridBot + 6f * scale
          y = drawBillToGrid(y, boxed = true)
        }
        "COMPACT_A5L" -> {
          // A5 LANDSCAPE: Crisp horizontal compact header band maximizing vertical item room
          val barH = 30f * scale
          canvas.drawRoundRect(RectF(margin, y, rightX, y + barH), 3f, 3f, accentTintFill)
          canvas.drawRect(margin, y, margin + 4f, y + barH, Paint().apply { color = accent; style = Paint.Style.FILL })
          val rightHdrP = Paint(headerPaint).apply { textAlign = Paint.Align.RIGHT }
          val rightCopyP = Paint(mutedPaint).apply { textAlign = Paint.Align.RIGHT }
          val rightColMaxW = ((rightX - margin) * 0.42f).coerceAtLeast(60f)
          val r1 = ellipsizeToWidth("#${inv.invoiceNumber}  •  ${dateFmt.format(Date(inv.invoiceDateMs))}", rightHdrP, rightColMaxW)
          val r2 = if (custom.copyLabel.isNotBlank()) ellipsizeToWidth(custom.copyLabel, rightCopyP, rightColMaxW) else ""
          val leftHdrP = Paint(headerPaint).apply { color = accent }
          val left1MaxW = (rightX - margin - 26f - rightHdrP.measureText(r1)).coerceAtLeast(60f)
          val left2MaxW = (rightX - margin - 26f - if (r2.isNotEmpty()) rightCopyP.measureText(r2) else 0f).coerceAtLeast(60f)
          canvas.drawText(ellipsizeToWidth("${business.legalName}  •  $docTitle", leftHdrP, left1MaxW), margin + 10f, y + 13f * scale, leftHdrP)
          val bizMeta = listOfNotNull(business.gstin.takeIf { it.isNotBlank() }?.let { "${pdfLbl.gstin}: $it" }, business.phone.takeIf { it.isNotBlank() }?.let { "${pdfLbl.phone}: $it" }).joinToString("  •  ")
          canvas.drawText(ellipsizeToWidth(bizMeta, mutedPaint, left2MaxW), margin + 10f, y + 23f * scale, mutedPaint)
          canvas.drawText(r1, rightX - 8f, y + 13f * scale, rightHdrP)
          if (r2.isNotEmpty()) canvas.drawText(r2, rightX - 8f, y + 23f * scale, rightCopyP)
          y += barH + 6f * scale
          y = drawBillToGrid(y, boxed = false, compact = true)
        }
        else -> {
          // MODERN (LEFT_STRIPE) & ADVANCED_GST (GST_HEADER)
          val stripeTop = y
          val bandH = 38f * scale
          canvas.drawRoundRect(RectF(margin, y, rightX, y + bandH), 4f, 4f, accentTintFill)
          canvas.drawRoundRect(RectF(margin, y, margin + 4.5f, y + bandH), 2f, 2f, Paint().apply { color = accent; style = Paint.Style.FILL })
          val rNumP = Paint(headerPaint).apply { color = accent; textAlign = Paint.Align.RIGHT }
          val rSubP = Paint(mutedPaint).apply { textAlign = Paint.Align.RIGHT }
          val rightColMaxW = ((rightX - margin) * 0.44f).coerceAtLeast(60f)
          val rNum = ellipsizeToWidth("# ${inv.invoiceNumber}", rNumP, rightColMaxW)
          val rDate = ellipsizeToWidth("Date: ${dateFmt.format(Date(inv.invoiceDateMs))}", rSubP, rightColMaxW)
          val rDue = inv.dueDateMs?.let {
            val dLbl = if (VoucherType.fromCode(inv.voucherType) == VoucherType.QUOTATION) pdfLbl.validTill else pdfLbl.dueDate
            ellipsizeToWidth("$dLbl: ${dateFmt.format(Date(it))}", rSubP, rightColMaxW)
          }
          val maxRightW = maxOf(rNumP.measureText(rNum), rSubP.measureText(rDate), rDue?.let { rSubP.measureText(it) } ?: 0f)
          val leftMaxW = (rightX - margin - 28f - maxRightW).coerceAtLeast(60f)
          val lTitleP = Paint(titlePaint).apply { textSize = 15f * scale }
          canvas.drawText(ellipsizeToWidth(docTitle, lTitleP, leftMaxW), margin + 12f, y + 16.5f * scale, lTitleP)
          if (custom.copyLabel.isNotBlank()) {
            canvas.drawText(ellipsizeToWidth(custom.copyLabel, mutedPaint, leftMaxW), margin + 12f, y + 29f * scale, mutedPaint)
          }
          canvas.drawText(rNum, rightX - 10f, y + 14f * scale, rNumP)
          canvas.drawText(rDate, rightX - 10f, y + 24f * scale, rSubP)
          if (rDue != null) {
            canvas.drawText(rDue, rightX - 10f, y + 33f * scale, rSubP)
          }
          y += bandH + 8f * scale
          y = drawSellerDetails(margin, y, rightX - margin - 4f, Color.parseColor("#0F172A"), Color.parseColor("#64748B")) + 6f * scale
          y = drawBillToGrid(y, boxed = spec.headerVariant == "GST_HEADER")
          if (spec.headerVariant == "GST_HEADER" && stripeTop >= 0f) {
            // Subtle accent underline reinforcing official Tax Invoice header
            canvas.drawLine(margin, y - 4f * scale, rightX, y - 4f * scale, Paint().apply { color = accent; strokeWidth = 1f })
          }
        }
      }
    }

    // =========================================================================
    // ITEMS TABLE (with continuous global numbering & optional vertical grid)
    // =========================================================================
    val showGrid = spec.tableGrid == "VERTICAL_BOXED" && !theme.isThermal
    val colNo = margin + 4f
    val colNoEnd = margin + 21f * scale
    val colItem = if (theme.isThermal) margin + 2f else margin + 24f * scale
    val colQtyRight = if (theme.isThermal) pageW * 0.62f else pageW * (if (theme == InvoiceTheme.A5_LANDSCAPE) 0.58f else 0.54f)
    val colRateRight = if (theme.isThermal) pageW * 0.78f else pageW * 0.68f
    val colTaxRight = pageW * 0.79f
    val colAmtRight = rightX - 6f

    if (!showSummaryOnly) {
      val tblH = 21f * scale
      val tableTopY = y
      canvas.drawRect(margin, y, rightX, y + tblH, headerFillPaint)
      canvas.drawLine(margin, y, rightX, y, Paint().apply { color = accent; strokeWidth = 1.2f })
      canvas.drawLine(margin, y + tblH, rightX, y + tblH, Paint().apply { color = accent; strokeWidth = 0.8f })
      val hy = y + 14f * scale
      val tblHeadP = Paint(headerPaint).apply { color = accent; textSize = 8.4f * scale }
      if (!theme.isThermal) canvas.drawText("#", colNo, hy, tblHeadP)
      canvas.drawText(pdfLbl.item, colItem, hy, tblHeadP)
      tblHeadP.textAlign = Paint.Align.RIGHT
      canvas.drawText(pdfLbl.qty, colQtyRight, hy, tblHeadP)
      if (!theme.isThermal) {
        canvas.drawText(pdfLbl.rate, colRateRight, hy, tblHeadP)
        if (inv.gstInvoice) canvas.drawText(pdfLbl.tax, colTaxRight, hy, tblHeadP)
      }
      canvas.drawText(pdfLbl.total, colAmtRight, hy, tblHeadP)
      y += tblH

      preparedLines.forEachIndexed { localIdx, prep ->
        val line = prep.line
        val rowH = prep.rowH
        if (!theme.isThermal && localIdx % 2 == 1) {
          canvas.drawRect(margin, y, rightX, y + rowH, zebraFill)
        }
        var ty = y + 12f * scale
        if (!theme.isThermal) canvas.drawText("${prep.globalIndex + 1}", colNo, ty, mutedPaint)
        prep.nameLines.forEach { nLn ->
          canvas.drawText(nLn, colItem, ty, bodyPaint)
          ty += 10.2f * scale
        }
        prep.metaLines.forEach { mLn ->
          canvas.drawText(mLn, colItem, ty - 1f, mutedPaint)
          ty += 8.2f * scale
        }
        val numY = y + 12f * scale
        val qtyTxt = GstCalculator.formatQty(line.qtyMilli) + if (options.showFreeQty && line.freeQtyMilli > 0L) "+${GstCalculator.formatQty(line.freeQtyMilli)}F" else ""
        bodyPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText("$qtyTxt ${line.unit.take(4)}", colQtyRight, numY, bodyPaint)
        if (!theme.isThermal) {
          canvas.drawText(GstCalculator.paiseToPlainRupees(line.ratePaise), colRateRight, numY, bodyPaint)
          if (inv.gstInvoice) canvas.drawText(GstCalculator.formatTaxRate(line.taxRateBps), colTaxRight, numY, bodyPaint)
        }
        val rowAmtP = Paint(bodyPaint).apply { typeface = Typeface.create(baseFamily, Typeface.BOLD); textAlign = Paint.Align.RIGHT }
        canvas.drawText(GstCalculator.formatInr(line.totalPaise), colAmtRight, numY, rowAmtP)
        bodyPaint.textAlign = Paint.Align.LEFT
        y += rowH
        canvas.drawLine(margin, y, rightX, y, lightDividerPaint)
      }

      if (showGrid) {
        val gridBorder = Paint().apply { color = Color.parseColor("#CBD5E1"); style = Paint.Style.STROKE; strokeWidth = 0.7f }
        canvas.drawRect(margin, tableTopY, rightX, y, gridBorder)
        listOf(colNoEnd, colQtyRight + 4f, colRateRight + 4f).forEach { vx ->
          canvas.drawLine(vx, tableTopY, vx, y, gridBorder)
        }
        if (inv.gstInvoice) canvas.drawLine(colTaxRight + 4f, tableTopY, colTaxRight + 4f, y, gridBorder)
      }

      if (!isLastPage && !theme.isThermal) {
        mutedPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText("${pdfLbl.continuedOnPage} ${pageNumber + 1} ${pdfLbl.of} $totalPages…", rightX, y + 14f * scale, mutedPaint)
        mutedPaint.textAlign = Paint.Align.LEFT
      }
    } else {
      canvas.drawText("Summary & Tax Breakdown — #${inv.invoiceNumber}", margin, y + 8f * scale, smallBoldPaint)
      y += 14f * scale
    }

    // =========================================================================
    // SUMMARY, HSN TAX BREAKDOWN, QR, TERMS & SIGNATORY (Last Page Only)
    // =========================================================================
    if (isLastPage) {
      y += 10f * scale
      val bottomLimit = pageH - margin - footerReserve

      if (theme.isThermal) {
        val dashP = Paint(linePaint).apply { pathEffect = android.graphics.DashPathEffect(floatArrayOf(4f, 3f), 0f) }
        canvas.drawLine(margin, y - 4f, rightX, y - 4f, dashP)
        y += 6f
        fun drawThermalRow(label: String, value: String, bold: Boolean = false) {
          val p = if (bold) headerPaint else bodyPaint
          canvas.drawText(label, margin, y, p)
          p.textAlign = Paint.Align.RIGHT
          canvas.drawText(value, rightX, y, p)
          p.textAlign = Paint.Align.LEFT
          y += 11f
        }
        drawThermalRow(pdfLbl.subtotal, GstCalculator.formatInr(inv.subtotalPaise))
        if (inv.cgstPaise > 0) drawThermalRow("CGST", GstCalculator.formatInr(inv.cgstPaise))
        if (inv.sgstPaise > 0) drawThermalRow("SGST", GstCalculator.formatInr(inv.sgstPaise))
        if (inv.igstPaise > 0) drawThermalRow("IGST", GstCalculator.formatInr(inv.igstPaise))
        if (inv.discountPaise > 0) drawThermalRow(pdfLbl.discount, "-${GstCalculator.formatInr(inv.discountPaise)}")
        drawThermalRow(pdfLbl.grandTotal, GstCalculator.formatInr(inv.grandTotalPaise), bold = true)
        if (inv.paidPaise > 0) drawThermalRow(pdfLbl.paid, GstCalculator.formatInr(inv.paidPaise))
        val due = (inv.grandTotalPaise - inv.paidPaise).coerceAtLeast(0L)
        if (options.includeBalanceDue) drawThermalRow(pdfLbl.balanceDue, GstCalculator.formatInr(due), bold = true)
      } else {
        // Optional Dedicated HSN/SAC GST Tax Summary Table (ADVANCED_GST / ADVANCED_GST_A5)
        if (spec.showHsnSummary && inv.gstInvoice && data.lines.isNotEmpty()) {
          val hsnRows = buildHsnTaxSummary(data.lines)
          if (hsnRows.isNotEmpty() && y + (26f + hsnRows.size * 13f) * scale < bottomLimit - 60f * scale) {
            val hHdrH = 16f * scale
            canvas.drawRect(margin, y, rightX, y + hHdrH, headerFillPaint)
            val hp = Paint(smallBoldPaint).apply { color = accent }
            val cHsn = margin + 5f
            val cTaxable = margin + (rightX - margin) * 0.34f
            val cCgst = margin + (rightX - margin) * 0.52f
            val cSgst = margin + (rightX - margin) * 0.68f
            val cIgst = margin + (rightX - margin) * 0.84f
            val cTot = rightX - 5f
            canvas.drawText(pdfLbl.hsnSac, cHsn, y + 11f * scale, hp)
            hp.textAlign = Paint.Align.RIGHT
            canvas.drawText("Taxable", cTaxable, y + 11f * scale, hp)
            canvas.drawText("CGST", cCgst, y + 11f * scale, hp)
            canvas.drawText("SGST", cSgst, y + 11f * scale, hp)
            canvas.drawText("IGST", cIgst, y + 11f * scale, hp)
            canvas.drawText("Total Tax", cTot, y + 11f * scale, hp)
            val hStart = y
            y += hHdrH
            val hVal = Paint(mutedPaint).apply { textAlign = Paint.Align.RIGHT; color = Color.parseColor("#1E293B") }
            hsnRows.forEach { hr ->
              canvas.drawText(hr.hsnSac.take(10), cHsn, y + 9.5f * scale, mutedPaint)
              canvas.drawText(GstCalculator.paiseToPlainRupees(hr.taxablePaise), cTaxable, y + 9.5f * scale, hVal)
              canvas.drawText(GstCalculator.paiseToPlainRupees(hr.cgstPaise), cCgst, y + 9.5f * scale, hVal)
              canvas.drawText(GstCalculator.paiseToPlainRupees(hr.sgstPaise), cSgst, y + 9.5f * scale, hVal)
              canvas.drawText(GstCalculator.paiseToPlainRupees(hr.igstPaise), cIgst, y + 9.5f * scale, hVal)
              canvas.drawText(GstCalculator.paiseToPlainRupees(hr.totalTaxPaise), cTot, y + 9.5f * scale, hVal)
              y += 12.5f * scale
              canvas.drawLine(margin, y, rightX, y, lightDividerPaint)
            }
            canvas.drawRect(margin, hStart, rightX, y, Paint().apply { color = Color.parseColor("#CBD5E1"); style = Paint.Style.STROKE; strokeWidth = 0.7f })
            y += 10f * scale
          }
        }

        val colSplitX = margin + (rightX - margin) * 0.52f
        val totalsLeft = colSplitX + 12f * scale
        val summaryStartY = y
        val due = (inv.grandTotalPaise - inv.paidPaise).coerceAtLeast(0L)

        // Left: Amount in Words + E-Way + UPI QR + Terms
        val wordsBoxW = colSplitX - margin
        val wordsLines = wrapLinesSimple(GstCalculator.amountInWords(inv.grandTotalPaise), smallBoldPaint, wordsBoxW - 14f, 3)
        val wordsH = (16f + wordsLines.size * 10f) * scale
        canvas.drawRoundRect(RectF(margin, summaryStartY, colSplitX, summaryStartY + wordsH), 4f, 4f, boxFillSoft)
        canvas.drawText(pdfLbl.amountInWords, margin + 7f, summaryStartY + 10f * scale, Paint(mutedPaint).apply { color = accent })
        var wy = summaryStartY + 20f * scale
        wordsLines.forEach { wLn -> canvas.drawText(wLn, margin + 7f, wy, smallBoldPaint); wy += 10f * scale }

        var leftY = summaryStartY + wordsH + 8f * scale
        if (inv.ewayBillNo.isNotBlank() && leftY + 16f * scale < bottomLimit) {
          canvas.drawText("E-Way: ${inv.ewayBillNo} • Veh: ${inv.vehicleNo}", margin, leftY + 8f * scale, mutedPaint)
          leftY += 16f * scale
        }
        if (options.showBank && business.upiId.isNotBlank() && due > 0L && leftY + 62f * scale < bottomLimit) {
          val upiUri = QrAndBarcodeHelper.buildUpiPaymentUri(business.upiId, business.legalName, due, inv.invoiceNumber)
          val qrBmp = QrAndBarcodeHelper.generateQrBitmap(upiUri, 140)
          if (qrBmp != null) {
            val qrSize = 52f * scale
            canvas.drawRoundRect(RectF(margin, leftY, margin + qrSize + 8f, leftY + qrSize + 8f), 4f, 4f, Paint(linePaint).apply { style = Paint.Style.STROKE })
            canvas.drawBitmap(qrBmp, null, RectF(margin + 4f, leftY + 4f, margin + qrSize + 4f, leftY + qrSize + 4f), null)
            canvas.drawText("Scan to Pay via UPI", margin + qrSize + 14f, leftY + 18f * scale, smallBoldPaint)
            wrapLinesSimple(business.upiId, mutedPaint, (colSplitX - (margin + qrSize + 14f)).coerceAtLeast(40f), 2).forEachIndexed { i, ln ->
              canvas.drawText(ln, margin + qrSize + 14f, leftY + (29f + i * 9.5f) * scale, mutedPaint)
            }
            leftY += qrSize + 16f * scale
          }
        }
        if (custom.termsText.isNotBlank() && leftY + 18f * scale < bottomLimit) {
          val termLines = buildList {
            custom.termsText.lines().map { it.trim() }.filter { it.isNotEmpty() }.forEach { para ->
              addAll(wrapLinesSimple(para, mutedPaint, wordsBoxW - 6f, 4))
            }
          }.take(10)
          canvas.drawText(pdfLbl.termsAndConditions, margin, leftY + 8f * scale, smallBoldPaint)
          var tty = leftY + 18f * scale
          termLines.forEach { tLn ->
            if (tty < bottomLimit) {
              canvas.drawText(tLn, margin, tty, mutedPaint)
              tty += 9.5f * scale
            }
          }
        }

        // Right: Totals Breakdown (distinct highlight per theme)
        val summaryRows = buildList<Triple<String, String, Boolean>> {
          add(Triple(pdfLbl.subtotal, GstCalculator.formatInr(inv.subtotalPaise), false))
          if (inv.cgstPaise > 0) add(Triple("CGST", GstCalculator.formatInr(inv.cgstPaise), false))
          if (inv.sgstPaise > 0) add(Triple("SGST", GstCalculator.formatInr(inv.sgstPaise), false))
          if (inv.igstPaise > 0) add(Triple("IGST", GstCalculator.formatInr(inv.igstPaise), false))
          if (inv.cessPaise > 0) add(Triple("Cess", GstCalculator.formatInr(inv.cessPaise), false))
          if (inv.discountPaise > 0) add(Triple(pdfLbl.discount, "-${GstCalculator.formatInr(inv.discountPaise)}", false))
          val namedCharges = com.example.domain.BusinessConfigCodec.parseExtraCharges(inv.extraChargesJson)
          if (namedCharges.isNotEmpty()) {
            namedCharges.forEach { ch -> add(Triple(ch.name, GstCalculator.formatInr(ch.amountPaise), false)) }
          } else if (inv.additionalChargesPaise > 0) {
            add(Triple("Additional Charges", GstCalculator.formatInr(inv.additionalChargesPaise), false))
          }
          if (inv.tcsPaise > 0) add(Triple("TCS (${inv.taxSourceName})", "+${GstCalculator.formatInr(inv.tcsPaise)}", false))
          if (inv.tdsPaise > 0) add(Triple("TDS (${inv.taxSourceName})", "-${GstCalculator.formatInr(inv.tdsPaise)}", false))
          if (inv.roundOffPaise != 0L) add(Triple("Round Off", GstCalculator.paiseToPlainRupees(inv.roundOffPaise), false))
          add(Triple(pdfLbl.grandTotal, GstCalculator.formatInr(inv.grandTotalPaise), true))
          if (inv.currencyCode != "INR" && inv.exchangeRateMicros > 0L) {
            val foreignOpt = SupportedCurrencies.find(inv.currencyCode)
            val foreignMinor = GstCalculator.inrPaiseToForeignMinor(inv.grandTotalPaise, inv.exchangeRateMicros)
            add(Triple("Equivalent (${inv.currencyCode})", GstCalculator.formatCurrency(foreignMinor, foreignOpt.symbol), false))
          }
          if (inv.paidPaise > 0) add(Triple(pdfLbl.paid, GstCalculator.formatInr(inv.paidPaise), false))
          if (options.includeBalanceDue) add(Triple(pdfLbl.balanceDue, GstCalculator.formatInr(due), true))
        }
        val rowStep = 13.5f * scale
        val totalsH = summaryRows.size * rowStep + 8f * scale
        val totalsBox = RectF(totalsLeft, summaryStartY, rightX, summaryStartY + totalsH)
        canvas.drawRoundRect(totalsBox, 4f, 4f, Paint(linePaint).apply { style = Paint.Style.STROKE })
        var ry = summaryStartY + 4f * scale
        summaryRows.forEach { (label, value, isBold) ->
          val isGrand = label == pdfLbl.grandTotal
          val isDue = label == pdfLbl.balanceDue
          val useSolidFill = isGrand && spec.filledGrandTotal
          if (useSolidFill) {
            canvas.drawRect(totalsLeft + 0.5f, ry, rightX - 0.5f, ry + rowStep, Paint().apply { color = accent; style = Paint.Style.FILL })
          } else if (isBold) {
            canvas.drawRect(totalsLeft + 0.5f, ry, rightX - 0.5f, ry + rowStep, if (isDue) accentStrongFill else accentTintFill)
          }
          val p = when {
            useSolidFill -> Paint(headerPaint).apply { color = Color.WHITE; textSize = 9.2f * scale }
            isBold -> Paint(headerPaint).apply { color = if (isGrand) accent else Color.parseColor("#0F172A"); textSize = 9.2f * scale }
            else -> bodyPaint
          }
          val baseline = ry + rowStep * 0.7f
          canvas.drawText(label, totalsLeft + 7f, baseline, p)
          p.textAlign = Paint.Align.RIGHT
          canvas.drawText(value, rightX - 7f, baseline, p)
          p.textAlign = Paint.Align.LEFT
          ry += rowStep
        }

        // Authorized Signatory Box — guaranteed spacing, aligned flush right, never clips/disappears
        if (custom.showSignature) {
          val minSigTop = totalsBox.bottom + 10f * scale
          val availSigH = (bottomLimit - minSigTop - 4f).coerceAtLeast(0f)
          if (availSigH >= 28f * scale) {
            val sigBoxH = minOf(66f * scale, availSigH)
            val sigBox = RectF(totalsLeft, minSigTop, rightX, minSigTop + sigBoxH)
            canvas.drawRoundRect(sigBox, 4f, 4f, Paint(linePaint).apply { style = Paint.Style.STROKE })
            val forLabel = wrapLinesSimple("${pdfLbl.forLabel} ${business.legalName}", smallBoldPaint, sigBox.width() - 12f, 1).firstOrNull() ?: pdfLbl.signature
            smallBoldPaint.textAlign = Paint.Align.CENTER
            canvas.drawText(forLabel, sigBox.centerX(), sigBox.top + 10.5f * scale, smallBoldPaint)
            smallBoldPaint.textAlign = Paint.Align.LEFT
            val sigArea = RectF(
              sigBox.left + 10f * scale,
              sigBox.top + 14f * scale,
              sigBox.right - 10f * scale,
              (sigBox.bottom - 13.5f * scale).coerceAtLeast(sigBox.top + 18f * scale),
            )
            val useTypedSig =
              (custom.signatureMode.equals("TYPED", ignoreCase = true) && custom.typedSignatureText.isNotBlank()) ||
                (custom.signaturePath.isBlank() && custom.typedSignatureText.isNotBlank())
            if (useTypedSig) {
              com.example.ui.components.TypedSignatureRenderer.drawOnCanvas(
                canvas = canvas,
                bounds = sigArea,
                rawText = custom.typedSignatureText,
                styleId = custom.typedSignatureStyle,
                colorHex = custom.typedSignatureColorHex,
              )
            } else if (custom.signaturePath.isNotBlank()) {
              val sigFile = File(custom.signaturePath)
              if (sigFile.exists()) {
                val sigBmp = BitmapFactory.decodeFile(sigFile.absolutePath)
                if (sigBmp != null) {
                  canvas.drawBitmap(sigBmp, null, fitAspectRect(sigBmp.width, sigBmp.height, sigArea, alignCenter = true), null)
                  sigBmp.recycle()
                }
              }
            }
            mutedPaint.textAlign = Paint.Align.CENTER
            canvas.drawText(pdfLbl.authorizedSignatory, sigBox.centerX(), sigBox.bottom - 4.5f * scale, mutedPaint)
            mutedPaint.textAlign = Paint.Align.LEFT
          }
        }
      }
    }

    // Bottom Optional Custom Footer Image + Text + Page Number Bar
    if (!theme.isThermal) {
      var fy = pageH - margin - 4f * scale
      val pageLabel = "${pdfLbl.page} $pageNumber ${pdfLbl.of} $totalPages • ${theme.displayName}"
      val pageLabelMaxW = (rightX - margin) * (if (options.showKarobarFooter) 0.48f else 1f)
      val drawnPageLabel = ellipsizeToWidth(pageLabel, mutedPaint, pageLabelMaxW)
      val pageLabelW = mutedPaint.measureText(drawnPageLabel)
      mutedPaint.textAlign = Paint.Align.RIGHT
      canvas.drawText(drawnPageLabel, rightX, fy, mutedPaint)
      mutedPaint.textAlign = Paint.Align.LEFT
      if (options.showKarobarFooter) {
        val karobarMaxW = (rightX - margin - pageLabelW - 10f * scale).coerceAtLeast(40f)
        canvas.drawText(ellipsizeToWidth(pdfLbl.createdFreeWithKarobar, mutedPaint, karobarMaxW), margin, fy, mutedPaint)
      }
      fy -= 11f * scale
      canvas.drawLine(margin, fy, rightX, fy, lightDividerPaint)

      if (hasFooterText) {
        fy -= 5f * scale
        val fp = Paint(mutedPaint).apply { color = accent; textAlign = Paint.Align.CENTER; typeface = Typeface.create(baseFamily, Typeface.BOLD) }
        canvas.drawText(ellipsizeToWidth(custom.footerText.replace('\n', ' '), fp, (rightX - margin - 8f * scale).coerceAtLeast(40f)), pageW / 2f, fy, fp)
        fy -= 10f * scale
      }
      if (hasFooterImage) {
        val fBmp = footerImgFile?.let { BitmapFactory.decodeFile(it.absolutePath) }
        if (fBmp != null) {
          val outerBot = fy - 4f * scale
          val outerTop = outerBot - footerOuterH
          val outerBox = RectF(margin, outerTop, rightX, outerBot)
          canvas.drawRoundRect(outerBox, 4f, 4f, boxFillSoft)
          canvas.drawRoundRect(outerBox, 4f, 4f, Paint(lightDividerPaint).apply { style = Paint.Style.STROKE })
          val innerBox = RectF(outerBox.left + bannerPad, outerBox.top + bannerPad, outerBox.right - bannerPad, outerBox.bottom - bannerPad)
          canvas.drawBitmap(fBmp, null, fitAspectRect(fBmp.width, fBmp.height, innerBox, alignCenter = true), null)
          fBmp.recycle()
        }
      }
    } else if (hasFooterText || options.showKarobarFooter) {
      mutedPaint.textAlign = Paint.Align.CENTER
      val thermalMaxW = (rightX - margin).coerceAtLeast(40f)
      var tfy = (y + 12f).coerceAtMost(pageH - margin - (if (hasFooterText && options.showKarobarFooter) 10f else 0f))
      if (hasFooterText) {
        canvas.drawText(ellipsizeToWidth(custom.footerText.replace('\n', ' '), mutedPaint, thermalMaxW), pageW / 2f, tfy, mutedPaint)
        tfy += 10f
      }
      if (options.showKarobarFooter) {
        canvas.drawText(ellipsizeToWidth(pdfLbl.createdFreeWithKarobar.substringBefore(" — "), mutedPaint, thermalMaxW), pageW / 2f, tfy.coerceAtMost(pageH - margin), mutedPaint)
      }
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
