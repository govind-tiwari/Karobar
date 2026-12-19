package com.example.pdf

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.local.BusinessEntity
import com.example.data.local.InvoiceWithLines
import com.example.data.local.PartyEntity
import com.example.domain.GstCalculator
import com.example.domain.SupplyType
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object InvoicePdfGenerator {
  private const val PAGE_WIDTH = 595 // A4 at 72 dpi
  private const val PAGE_HEIGHT = 842
  private const val MARGIN = 36f

  fun generateAndShareInvoice(
    context: Context,
    business: BusinessEntity,
    party: PartyEntity?,
    invoiceWithLines: InvoiceWithLines,
  ): Result<Uri> {
    return try {
      val file = generatePdfFile(context, business, party, invoiceWithLines)
      val uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
      val shareIntent =
        Intent(Intent.ACTION_SEND).apply {
          type = "application/pdf"
          putExtra(Intent.EXTRA_STREAM, uri)
          putExtra(
            Intent.EXTRA_SUBJECT,
            "Invoice ${invoiceWithLines.invoice.invoiceNumber} from ${business.legalName}",
          )
          putExtra(
            Intent.EXTRA_TEXT,
            "Dear ${invoiceWithLines.invoice.partyName}, please find attached Invoice ${invoiceWithLines.invoice.invoiceNumber} for ${GstCalculator.formatInr(invoiceWithLines.invoice.grandTotalPaise)}.",
          )
          addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
      context.startActivity(Intent.createChooser(shareIntent, "Share GST Invoice PDF"))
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
      if (business.upiId.isNotBlank()) "\nPay easily via UPI ID: ${business.upiId}" else ""
    val message =
      "Hello ${party.name},\nFriendly reminder from ${business.legalName}: your current pending balance is $amountText.$upiLine\nThank you for your business!"
    val intent =
      Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, message)
      }
    context.startActivity(Intent.createChooser(intent, "Send Payment Reminder"))
  }

  fun generatePdfFile(
    context: Context,
    business: BusinessEntity,
    party: PartyEntity?,
    invoiceWithLines: InvoiceWithLines,
  ): File {
    val inv = invoiceWithLines.invoice
    val lines = invoiceWithLines.lines
    val doc = PdfDocument()
    val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
    val page = doc.startPage(pageInfo)
    val canvas = page.canvas

    drawInvoicePage(canvas, business, party, invoiceWithLines, lines.size)

    doc.finishPage(page)

    val outDir = File(context.filesDir, "invoices").apply { mkdirs() }
    val safeName = inv.invoiceNumber.replace(Regex("[^A-Za-z0-9_-]"), "_")
    val outFile = File(outDir, "invoice_$safeName.pdf")
    FileOutputStream(outFile).use { fos -> doc.writeTo(fos) }
    doc.close()
    return outFile
  }

  private fun drawInvoicePage(
    canvas: Canvas,
    business: BusinessEntity,
    party: PartyEntity?,
    data: InvoiceWithLines,
    @Suppress("UNUSED_PARAMETER") lineCount: Int,
  ) {
    val inv = data.invoice
    val dateFmt = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)

    val titlePaint =
      Paint().apply {
        color = Color.parseColor("#1E3A5F")
        textSize = 18f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      }
    val headerPaint =
      Paint().apply {
        color = Color.parseColor("#171C24")
        textSize = 12f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      }
    val bodyPaint =
      Paint().apply {
        color = Color.parseColor("#2B3440")
        textSize = 9.5f
      }
    val mutedPaint =
      Paint().apply {
        color = Color.parseColor("#556070")
        textSize = 8.5f
      }
    val linePaint =
      Paint().apply {
        color = Color.parseColor("#CBD5E1")
        strokeWidth = 1f
      }
    val fillHeaderPaint =
      Paint().apply {
        color = Color.parseColor("#EEF2F7")
        style = Paint.Style.FILL
      }

    var y = MARGIN + 10f
    val rightX = PAGE_WIDTH - MARGIN

    // Document Title
    val docTitle = if (inv.gstInvoice) "TAX INVOICE" else "BILL OF SUPPLY"
    canvas.drawText(docTitle, MARGIN, y, titlePaint)
    bodyPaint.textAlign = Paint.Align.RIGHT
    canvas.drawText("Invoice #: ${inv.invoiceNumber}", rightX, y - 4f, headerPaint.apply { textAlign = Paint.Align.RIGHT })
    headerPaint.textAlign = Paint.Align.LEFT
    bodyPaint.textAlign = Paint.Align.LEFT
    y += 14f
    mutedPaint.textAlign = Paint.Align.RIGHT
    canvas.drawText("Date: ${dateFmt.format(Date(inv.invoiceDateMs))}", rightX, y, mutedPaint)
    mutedPaint.textAlign = Paint.Align.LEFT

    // Business Info
    canvas.drawText(business.legalName, MARGIN, y, headerPaint)
    y += 13f
    if (business.gstin.isNotBlank()) {
      canvas.drawText("GSTIN: ${business.gstin}", MARGIN, y, bodyPaint)
      y += 12f
    }
    canvas.drawText("State: ${business.stateName} (${business.stateCode})", MARGIN, y, mutedPaint)
    y += 11f
    if (business.address.isNotBlank()) {
      canvas.drawText(business.address.take(80), MARGIN, y, mutedPaint)
      y += 11f
    }
    if (business.phone.isNotBlank()) {
      canvas.drawText("Ph: ${business.phone}", MARGIN, y, mutedPaint)
      y += 11f
    }

    y += 6f
    canvas.drawLine(MARGIN, y, rightX, y, linePaint)
    y += 14f

    // Bill To
    canvas.drawText("BILL TO", MARGIN, y, mutedPaint)
    canvas.drawText("PLACE OF SUPPLY", 340f, y, mutedPaint)
    y += 13f
    canvas.drawText(inv.partyName, MARGIN, y, headerPaint)
    val supplyLabel =
      if (inv.supplyType == SupplyType.INTRA_STATE.name) "Intra-State (CGST + SGST)"
      else "Inter-State (IGST)"
    canvas.drawText(supplyLabel, 340f, y, bodyPaint)
    y += 12f
    if (inv.partyGstin.isNotBlank()) {
      canvas.drawText("GSTIN: ${inv.partyGstin}", MARGIN, y, bodyPaint)
    }
    val partyStateName = party?.stateName ?: inv.partyStateCode
    canvas.drawText("State: $partyStateName (${inv.partyStateCode})", 340f, y, mutedPaint)
    y += 12f
    if (!party?.billingAddress.isNullOrBlank()) {
      canvas.drawText(party!!.billingAddress.take(65), MARGIN, y, mutedPaint)
      y += 12f
    }

    y += 8f
    // Table Header
    canvas.drawRect(MARGIN, y, rightX, y + 20f, fillHeaderPaint)
    val thY = y + 13f
    canvas.drawText("#", MARGIN + 4f, thY, headerPaint.apply { textSize = 9f })
    canvas.drawText("Item & HSN", MARGIN + 22f, thY, headerPaint)
    canvas.drawText("Qty", 250f, thY, headerPaint)
    canvas.drawText("Rate", 300f, thY, headerPaint)
    canvas.drawText("Taxable", 365f, thY, headerPaint)
    canvas.drawText("GST", 435f, thY, headerPaint)
    headerPaint.textAlign = Paint.Align.RIGHT
    canvas.drawText("Total", rightX - 4f, thY, headerPaint)
    headerPaint.textAlign = Paint.Align.LEFT
    headerPaint.textSize = 12f
    y += 28f

    // Line items
    data.lines.take(18).forEachIndexed { idx, line ->
      canvas.drawText("${idx + 1}", MARGIN + 4f, y, bodyPaint)
      val hsnSuffix = if (line.hsnSac.isNotBlank()) " (${line.hsnSac})" else ""
      canvas.drawText((line.name + hsnSuffix).take(34), MARGIN + 22f, y, bodyPaint)
      canvas.drawText("${GstCalculator.formatQty(line.qtyMilli)} ${line.unit}", 250f, y, bodyPaint)
      canvas.drawText(GstCalculator.paiseToPlainRupees(line.ratePaise), 300f, y, bodyPaint)
      canvas.drawText(GstCalculator.paiseToPlainRupees(line.taxablePaise), 365f, y, bodyPaint)
      val taxTotal = line.cgstPaise + line.sgstPaise + line.igstPaise
      val pct = line.taxRateBps / 100
      canvas.drawText("${pct}% (${GstCalculator.paiseToPlainRupees(taxTotal)})", 430f, y, mutedPaint)
      bodyPaint.textAlign = Paint.Align.RIGHT
      canvas.drawText(GstCalculator.paiseToPlainRupees(line.totalPaise), rightX - 4f, y, bodyPaint)
      bodyPaint.textAlign = Paint.Align.LEFT
      y += 16f
      canvas.drawLine(MARGIN, y - 4f, rightX, y - 4f, linePaint)
      y += 4f
    }

    y += 8f
    // Totals block
    val summaryLeft = 330f
    fun drawSummaryRow(label: String, value: String, bold: Boolean = false) {
      val p = if (bold) headerPaint.apply { textSize = 11f } else bodyPaint
      canvas.drawText(label, summaryLeft, y, p)
      p.textAlign = Paint.Align.RIGHT
      canvas.drawText(value, rightX - 4f, y, p)
      p.textAlign = Paint.Align.LEFT
      if (bold) headerPaint.textSize = 12f
      y += 15f
    }

    drawSummaryRow("Taxable Subtotal", GstCalculator.formatInr(inv.subtotalPaise))
    if (inv.discountPaise > 0L) {
      drawSummaryRow("Total Discount", "-${GstCalculator.formatInr(inv.discountPaise)}")
    }
    if (inv.additionalChargesPaise > 0L) {
      drawSummaryRow("Additional Charges", GstCalculator.formatInr(inv.additionalChargesPaise))
    }
    if (inv.cgstPaise > 0L) {
      drawSummaryRow("CGST", GstCalculator.formatInr(inv.cgstPaise))
      drawSummaryRow("SGST", GstCalculator.formatInr(inv.sgstPaise))
    }
    if (inv.igstPaise > 0L) {
      drawSummaryRow("IGST", GstCalculator.formatInr(inv.igstPaise))
    }
    if (inv.roundOffPaise != 0L) {
      drawSummaryRow("Round Off", GstCalculator.formatInr(inv.roundOffPaise, includeSign = true))
    }
    canvas.drawLine(summaryLeft, y - 6f, rightX, y - 6f, linePaint)
    drawSummaryRow("GRAND TOTAL", GstCalculator.formatInr(inv.grandTotalPaise), bold = true)
    drawSummaryRow("Paid", GstCalculator.formatInr(inv.paidPaise))
    drawSummaryRow("Balance Due", GstCalculator.formatInr((inv.grandTotalPaise - inv.paidPaise).coerceAtLeast(0L)), bold = true)

    y += 10f
    canvas.drawText("Amount in Words:", MARGIN, y, mutedPaint)
    y += 12f
    canvas.drawText(GstCalculator.amountInWords(inv.grandTotalPaise), MARGIN, y, bodyPaint)
    y += 18f

    if (business.upiId.isNotBlank()) {
      canvas.drawText("UPI ID: ${business.upiId}", MARGIN, y, headerPaint.apply { textSize = 10f })
      headerPaint.textSize = 12f
      y += 14f
    }

    if (business.termsAndConditions.isNotBlank()) {
      canvas.drawText("Terms & Conditions:", MARGIN, y, mutedPaint)
      y += 11f
      canvas.drawText(business.termsAndConditions.take(100), MARGIN, y, mutedPaint)
    }

    // Footer
    canvas.drawText(
      "Generated offline with LekhaBill",
      MARGIN,
      PAGE_HEIGHT - 24f,
      mutedPaint,
    )
  }
}
