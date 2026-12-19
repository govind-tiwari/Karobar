package com.example.pdf

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.local.BusinessEntity
import com.example.data.local.InvoiceWithLines
import com.example.data.local.PartyEntity
import com.example.domain.GstCalculator
import com.example.domain.InvoiceTheme
import com.example.domain.SupplyType
import com.example.domain.SupportedCurrencies
import com.example.domain.VoucherType
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object InvoicePdfGenerator {

  fun generateAndShareInvoice(
    context: Context,
    business: BusinessEntity,
    party: PartyEntity?,
    invoiceWithLines: InvoiceWithLines,
    themeOverride: InvoiceTheme? = null,
  ): Result<Uri> {
    return try {
      val theme = themeOverride ?: InvoiceTheme.fromId(business.selectedThemeId)
      val file = generatePdfFile(context, business, party, invoiceWithLines, theme)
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
    return try {
      val outDir = File(context.filesDir, "exports").apply { mkdirs() }
      val file = File(outDir, fileName)
      file.writeText(content, Charsets.UTF_8)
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

  fun generatePdfFile(
    context: Context,
    business: BusinessEntity,
    party: PartyEntity?,
    invoiceWithLines: InvoiceWithLines,
    theme: InvoiceTheme = InvoiceTheme.fromId(business.selectedThemeId),
  ): File {
    val inv = invoiceWithLines.invoice
    val (pageW, pageH) =
      when {
        theme.isThermal -> 226 to 640 // 80mm thermal roll width at 72 dpi
        theme.isA5 -> 420 to 595 // A5
        else -> 595 to 842 // A4
      }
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
        business = business,
        party = party,
        data = invoiceWithLines,
        chunkLines = chunk,
        theme = theme,
        isFirstPage = pageIndex == 0,
        isLastPage = pageIndex == lineChunks.lastIndex,
        pageNumber = pageIndex + 1,
        totalPages = lineChunks.size,
      )
      doc.finishPage(page)
    }

    val outDir = File(context.filesDir, "invoices").apply { mkdirs() }
    val safeName = inv.invoiceNumber.replace(Regex("[^A-Za-z0-9_-]"), "_")
    val outFile = File(outDir, "voucher_${safeName}_${theme.id.lowercase()}.pdf")
    FileOutputStream(outFile).use { fos -> doc.writeTo(fos) }
    doc.close()
    return outFile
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
  ) {
    val inv = data.invoice
    val dateFmt = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)
    val margin = if (theme.isThermal) 12f else if (theme.isA5) 22f else 32f
    val rightX = pageW - margin
    val accent = parseAccentColor(business.themeColorHex, theme)
    val scale = if (theme.isThermal) 0.72f else if (theme.isA5) 0.85f else 1f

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
    val docTitle =
      when (vType) {
        VoucherType.SALES_INVOICE -> if (inv.gstInvoice) "TAX INVOICE" else "BILL OF SUPPLY"
        else -> vType.label.uppercase()
      }

    if (theme == InvoiceTheme.STYLISH) {
      val bannerPaint = Paint().apply { color = accent; style = Paint.Style.FILL }
      canvas.drawRect(margin, margin, rightX, margin + 28f * scale, bannerPaint)
      val whiteTitle = Paint(titlePaint).apply { color = Color.WHITE }
      canvas.drawText(docTitle, margin + 8f, margin + 19f * scale, whiteTitle)
      y = margin + 40f * scale
    } else {
      canvas.drawText(docTitle, margin, y, titlePaint)
      if (!theme.isThermal) {
        headerPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText("# ${inv.invoiceNumber}", rightX, y, headerPaint)
        headerPaint.textAlign = Paint.Align.LEFT
      }
      y += 14f * scale
    }

    if (isFirstPage) {
      // Optional Business Logo
      var bizTextStartX = margin
      if (!theme.isThermal && business.logoPath.isNotBlank()) {
        val logoFile = File(business.logoPath)
        if (logoFile.exists()) {
          val bmp = BitmapFactory.decodeFile(logoFile.absolutePath)
          if (bmp != null) {
            val size = 40f * scale
            canvas.drawBitmap(bmp, null, RectF(margin, y, margin + size, y + size), null)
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
      y += 4f
    }

    // Table Header
    val tblH = 18f * scale
    canvas.drawRect(margin, y, rightX, y + tblH, headerFillPaint)
    val hy = y + 12.5f * scale
    val colItem = margin + 4f
    val colQty = if (theme.isThermal) margin + 96f else pageW * 0.46f
    val colRate = if (theme.isThermal) margin + 132f else pageW * 0.58f
    val colTax = pageW * 0.72f
    val colAmt = rightX - 4f

    canvas.drawText("Item", colItem, hy, headerPaint)
    canvas.drawText("Qty", colQty, hy, headerPaint)
    if (!theme.isThermal) {
      canvas.drawText("Rate", colRate, hy, headerPaint)
      if (inv.gstInvoice) canvas.drawText("Tax", colTax, hy, headerPaint)
    }
    headerPaint.textAlign = Paint.Align.RIGHT
    canvas.drawText("Total", colAmt, hy, headerPaint)
    headerPaint.textAlign = Paint.Align.LEFT
    y += tblH + 10f * scale

    val currSym = SupportedCurrencies.find(inv.currencyCode).symbol
    for (line in chunkLines) {
      val nameLabel =
        if (line.hsnSac.isNotBlank() && !theme.isThermal && (theme == InvoiceTheme.ADVANCED_GST || theme == InvoiceTheme.ADVANCED_GST_A5 || theme == InvoiceTheme.TALLY)) {
          "${line.name.take(24)} (${line.hsnSac})"
        } else {
          line.name.take(if (theme.isThermal) 18 else 28)
        }
      canvas.drawText(nameLabel, colItem, y, bodyPaint)
      val qtyTxt = GstCalculator.formatQty(line.qtyMilli) + if (line.freeQtyMilli > 0L) "+${GstCalculator.formatQty(line.freeQtyMilli)}" else ""
      canvas.drawText("$qtyTxt ${line.unit.take(4)}", colQty, y, bodyPaint)
      if (!theme.isThermal) {
        canvas.drawText(GstCalculator.paiseToPlainRupees(line.ratePaise), colRate, y, bodyPaint)
        if (inv.gstInvoice) {
          canvas.drawText(GstCalculator.formatTaxRate(line.taxRateBps), colTax, y, bodyPaint)
        }
      }
      bodyPaint.textAlign = Paint.Align.RIGHT
      canvas.drawText("$currSym${GstCalculator.paiseToPlainRupees(line.totalPaise)}", colAmt, y, bodyPaint)
      bodyPaint.textAlign = Paint.Align.LEFT
      y += 14f * scale
      if (line.batchNo.isNotBlank() && !theme.isThermal) {
        canvas.drawText("  Batch: ${line.batchNo}", colItem, y - 3f, mutedPaint)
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

      drawSummaryRow("Taxable Subtotal", "$currSym${GstCalculator.paiseToPlainRupees(inv.subtotalPaise)}")
      if (inv.cgstPaise > 0) drawSummaryRow("CGST", "$currSym${GstCalculator.paiseToPlainRupees(inv.cgstPaise)}")
      if (inv.sgstPaise > 0) drawSummaryRow("SGST", "$currSym${GstCalculator.paiseToPlainRupees(inv.sgstPaise)}")
      if (inv.igstPaise > 0) drawSummaryRow("IGST", "$currSym${GstCalculator.paiseToPlainRupees(inv.igstPaise)}")
      if (inv.cessPaise > 0) drawSummaryRow("Cess", "$currSym${GstCalculator.paiseToPlainRupees(inv.cessPaise)}")
      if (inv.discountPaise > 0) drawSummaryRow("Discount", "-$currSym${GstCalculator.paiseToPlainRupees(inv.discountPaise)}")
      if (inv.additionalChargesPaise > 0) drawSummaryRow("Additional Charges", "$currSym${GstCalculator.paiseToPlainRupees(inv.additionalChargesPaise)}")
      if (inv.tcsPaise > 0) drawSummaryRow("TCS (${inv.taxSourceName})", "+$currSym${GstCalculator.paiseToPlainRupees(inv.tcsPaise)}")
      if (inv.tdsPaise > 0) drawSummaryRow("TDS (${inv.taxSourceName})", "-$currSym${GstCalculator.paiseToPlainRupees(inv.tdsPaise)}")
      if (inv.roundOffPaise != 0L) drawSummaryRow("Round Off", GstCalculator.paiseToPlainRupees(inv.roundOffPaise))
      drawSummaryRow("GRAND TOTAL", "$currSym${GstCalculator.paiseToPlainRupees(inv.grandTotalPaise)}", bold = true)
      if (inv.paidPaise > 0) drawSummaryRow("Paid", "$currSym${GstCalculator.paiseToPlainRupees(inv.paidPaise)}")
      val due = (inv.grandTotalPaise - inv.paidPaise).coerceAtLeast(0L)
      drawSummaryRow("Balance Due", "$currSym${GstCalculator.paiseToPlainRupees(due)}", bold = true)

      if (!theme.isThermal) {
        y += 6f
        canvas.drawText("Amount in Words: ${GstCalculator.amountInWords(inv.grandTotalPaise)}", margin, y, mutedPaint)
        y += 14f * scale

        // UPI QR Code on bottom-left if configured
        val qrStartY = y
        if (business.upiId.isNotBlank() && due > 0L) {
          val upiUri = QrAndBarcodeHelper.buildUpiPaymentUri(business.upiId, business.legalName, due, inv.invoiceNumber)
          val qrBmp = QrAndBarcodeHelper.generateQrBitmap(upiUri, 140)
          if (qrBmp != null) {
            val qrSize = 56f * scale
            canvas.drawBitmap(qrBmp, null, RectF(margin, qrStartY, margin + qrSize, qrStartY + qrSize), null)
            canvas.drawText("Scan to Pay via UPI", margin, qrStartY + qrSize + 9f, mutedPaint)
          }
        }

        // Digital signature on bottom-right if saved
        if (business.signaturePath.isNotBlank()) {
          val sigFile = File(business.signaturePath)
          if (sigFile.exists()) {
            val sigBmp = BitmapFactory.decodeFile(sigFile.absolutePath)
            if (sigBmp != null) {
              canvas.drawBitmap(sigBmp, null, RectF(rightX - 95f, qrStartY, rightX, qrStartY + 38f), null)
            }
          }
        }
        mutedPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText("For ${business.legalName}", rightX, qrStartY + 48f, mutedPaint)
        canvas.drawText("Authorized Signatory", rightX, qrStartY + 58f, mutedPaint)
        mutedPaint.textAlign = Paint.Align.LEFT

        if (business.termsAndConditions.isNotBlank()) {
          canvas.drawText("Terms: ${business.termsAndConditions.take(90)}", margin, pageH - margin - 14f, mutedPaint)
        }
      }
    }

    if (!theme.isThermal) {
      mutedPaint.textAlign = Paint.Align.RIGHT
      canvas.drawText("Page $pageNumber of $totalPages • ${theme.displayName}", rightX, pageH - margin, mutedPaint)
      mutedPaint.textAlign = Paint.Align.LEFT
    }
  }
}
