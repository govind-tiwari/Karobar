package com.example.pdf

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.local.BusinessEntity
import com.example.data.local.InvoiceWithLines
import com.example.data.local.ItemEntity
import com.example.domain.GstCalculator
import com.example.domain.VoucherType
import com.google.zxing.BarcodeFormat
import com.google.zxing.MultiFormatWriter
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object QrAndBarcodeHelper {

  fun buildUpiPaymentUri(
    upiId: String,
    payeeName: String,
    amountPaise: Long,
    note: String,
  ): String {
    val amtStr = GstCalculator.paiseToPlainRupees(amountPaise.coerceAtLeast(0L))
    return Uri.Builder()
      .scheme("upi")
      .authority("pay")
      .appendQueryParameter("pa", upiId.trim())
      .appendQueryParameter("pn", payeeName.trim().take(40))
      .apply {
        if (amountPaise > 0L) appendQueryParameter("am", amtStr)
      }
      .appendQueryParameter("cu", "INR")
      .appendQueryParameter("tn", note.trim().take(40))
      .build()
      .toString()
  }

  fun generateQrBitmap(content: String, sizePx: Int = 240): Bitmap? {
    if (content.isBlank()) return null
    return try {
      val matrix = MultiFormatWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx)
      Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888).apply {
        for (x in 0 until sizePx) {
          for (y in 0 until sizePx) {
            setPixel(x, y, if (matrix[x, y]) Color.BLACK else Color.WHITE)
          }
        }
      }
    } catch (_: Exception) {
      null
    }
  }

  fun generateCode128Bitmap(content: String, widthPx: Int = 260, heightPx: Int = 72): Bitmap? {
    if (content.isBlank()) return null
    return try {
      val matrix = MultiFormatWriter().encode(content, BarcodeFormat.CODE_128, widthPx, heightPx)
      Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888).apply {
        for (x in 0 until widthPx) {
          for (y in 0 until heightPx) {
            setPixel(x, y, if (matrix[x, y]) Color.BLACK else Color.WHITE)
          }
        }
      }
    } catch (_: Exception) {
      null
    }
  }
}

object BarcodeLabelGenerator {
  fun generateAndShareBarcodeSheet(
    context: Context,
    business: BusinessEntity,
    items: List<ItemEntity>,
  ): Result<Uri> =
    generateAndShareBatchStickerSheetPdf(
      context = context,
      business = business,
      itemsWithQty = items.filter { !it.deleted }.map { it to 1 },
      cols = 4,
      rowsPerPage = 8,
    )

  /**
   * Generates an A4 adhesive sticker label sheet supporting multiple copies per SKU
   * (e.g., 3x7 = 21 stickers per page or 4x8 = 32 compact labels per page).
   */
  fun generateAndShareBatchStickerSheetPdf(
    context: Context,
    business: BusinessEntity,
    itemsWithQty: List<Pair<ItemEntity, Int>>,
    cols: Int = 3,
    rowsPerPage: Int = 7,
  ): Result<Uri> {
    return try {
      val expanded = mutableListOf<ItemEntity>()
      itemsWithQty.forEach { (item, qty) ->
        if (!item.deleted && qty > 0) {
          val safeQty = qty.coerceIn(1, 200)
          repeat(safeQty) { expanded += item }
        }
      }
      val doc = PdfDocument()
      val pageWidth = 595
      val pageHeight = 842
      val safeCols = cols.coerceIn(2, 4)
      val safeRows = rowsPerPage.coerceIn(5, 8)
      val cellW = (pageWidth - 40f) / safeCols
      val cellH = (pageHeight - 60f) / safeRows

      val namePaint = Paint().apply { color = Color.BLACK; textSize = if (safeCols <= 3) 9f else 8f; isFakeBoldText = true }
      val pricePaint = Paint().apply { color = Color.DKGRAY; textSize = if (safeCols <= 3) 8.5f else 7.5f }
      val borderPaint = Paint().apply { color = Color.LTGRAY; style = Paint.Style.STROKE; strokeWidth = 0.7f }

      val chunks = expanded.chunked(safeCols * safeRows).ifEmpty { listOf(emptyList()) }
      chunks.forEachIndexed { pageIdx, chunk ->
        val page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageIdx + 1).create())
        val canvas: Canvas = page.canvas
        chunk.forEachIndexed { idx, item ->
          val r = idx / safeCols
          val c = idx % safeCols
          val x = 20f + c * cellW
          val y = 30f + r * cellH
          canvas.drawRect(x + 2f, y + 2f, x + cellW - 2f, y + cellH - 2f, borderPaint)
          canvas.drawText(item.name.take(if (safeCols <= 3) 26 else 20), x + 6f, y + 14f, namePaint)
          val code = item.barcodeValue.ifBlank { item.sku.ifBlank { item.id.take(10) } }
          val bmp = QrAndBarcodeHelper.generateCode128Bitmap(code, 220, 46)
          if (bmp != null) {
            val barBottom = (y + cellH - 28f).coerceAtLeast(y + 42f)
            canvas.drawBitmap(bmp, null, android.graphics.RectF(x + 8f, y + 20f, x + cellW - 8f, barBottom), null)
          }
          canvas.drawText(code.take(22), x + 8f, y + cellH - 16f, pricePaint)
          val mrpOrSale = if (item.mrpPaise > 0L) item.mrpPaise else item.salePricePaise
          val tagLabel = if (item.mrpPaise > 0L) "MRP ${GstCalculator.formatInr(mrpOrSale)}" else GstCalculator.formatInr(mrpOrSale)
          canvas.drawText("${business.legalName.take(12)} • $tagLabel", x + 8f, y + cellH - 5f, pricePaint)
        }
        doc.finishPage(page)
      }

      val outDir = File(context.filesDir, "barcodes").apply { mkdirs() }
      val file = File(outDir, "barcode_labels_${safeCols}x${safeRows}.pdf")
      FileOutputStream(file).use { doc.writeTo(it) }
      doc.close()

      val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
      val intent =
        Intent(Intent.ACTION_SEND).apply {
          type = "application/pdf"
          putExtra(Intent.EXTRA_STREAM, uri)
          addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
      context.startActivity(Intent.createChooser(intent, "Share Barcode Sticker Sheet PDF"))
      Result.success(uri)
    } catch (e: Exception) {
      Result.failure(e)
    }
  }
}

object EscPosThermalPrinter {
  private val SPP_UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

  @SuppressLint("MissingPermission")
  fun getPairedDevices(context: Context): List<BluetoothDevice> {
    return try {
      val mgr = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
      val adapter: BluetoothAdapter? = mgr?.adapter
      adapter?.bondedDevices?.toList().orEmpty()
    } catch (_: Exception) {
      emptyList()
    }
  }

  /**
   * Converts an Android [Bitmap] into an ESC/POS `GS v 0` monochrome raster command
   * compatible with 58mm and 80mm thermal printers.
   */
  fun bitmapToEscPosRaster(source: Bitmap, maxWidthPx: Int = 256): ByteArray {
    val targetW = if (source.width > maxWidthPx) maxWidthPx else source.width
    val targetH = ((source.height.toFloat() / source.width.coerceAtLeast(1)) * targetW).toInt().coerceAtLeast(1)
    val scaled = if (targetW != source.width || targetH != source.height) {
      Bitmap.createScaledBitmap(source, targetW, targetH, false)
    } else {
      source
    }
    val widthBytes = (scaled.width + 7) / 8
    val out = ByteArrayOutputStream()
    out.write(0x1D) // GS
    out.write(0x76) // 'v'
    out.write(0x30) // '0'
    out.write(0x00) // normal mode
    out.write(widthBytes and 0xFF)
    out.write((widthBytes shr 8) and 0xFF)
    out.write(scaled.height and 0xFF)
    out.write((scaled.height shr 8) and 0xFF)
    for (y in 0 until scaled.height) {
      for (xByte in 0 until widthBytes) {
        var slice = 0
        for (bit in 0 until 8) {
          val x = xByte * 8 + bit
          if (x < scaled.width) {
            val px = scaled.getPixel(x, y)
            val alpha = (px ushr 24) and 0xFF
            val r = (px ushr 16) and 0xFF
            val g = (px ushr 8) and 0xFF
            val b = px and 0xFF
            val luma = (299 * r + 587 * g + 114 * b) / 1000
            if (alpha > 128 && luma < 140) {
              slice = slice or (1 shl (7 - bit))
            }
          }
        }
        out.write(slice)
      }
    }
    return out.toByteArray()
  }

  fun buildReceiptBytes(
    business: BusinessEntity,
    data: InvoiceWithLines,
    paperWidthMm: Int = 80,
    includeRasterImages: Boolean = true,
  ): ByteArray {
    val cols = if (paperWidthMm <= 58) 32 else 48
    val maxImgW = if (paperWidthMm <= 58) 192 else 256
    val sep = "-".repeat(cols)
    val inv = data.invoice
    val df = SimpleDateFormat("dd-MM-yyyy hh:mm a", Locale.ENGLISH)
    val vType = VoucherType.fromCode(inv.voucherType)
    val out = ByteArrayOutputStream()

    fun writeCmd(vararg bytes: Int) {
      bytes.forEach { out.write(it) }
    }
    fun line(text: String) {
      out.write((text + "\n").toByteArray(Charsets.UTF_8))
    }
    fun twoCol(left: String, right: String) {
      val r = right.take(cols / 2)
      val maxL = (cols - r.length - 1).coerceAtLeast(1)
      val l = left.take(maxL)
      val spaces = (cols - l.length - r.length).coerceAtLeast(1)
      line(l + " ".repeat(spaces) + r)
    }

    writeCmd(0x1B, 0x40) // ESC @ initialize
    writeCmd(0x1B, 0x61, 0x01) // Center
    if (includeRasterImages && business.logoPath.isNotBlank()) {
      runCatching {
        val f = File(business.logoPath)
        if (f.exists()) {
          android.graphics.BitmapFactory.decodeFile(f.absolutePath)?.let { logoBmp ->
            out.write(bitmapToEscPosRaster(logoBmp, maxImgW))
            line("")
          }
        }
      }
    }
    writeCmd(0x1B, 0x45, 0x01) // Bold on
    line(business.legalName.take(cols))
    writeCmd(0x1B, 0x45, 0x00) // Bold off
    if (business.gstin.isNotBlank()) line("GSTIN: ${business.gstin}")
    if (business.phone.isNotBlank()) line("Ph: ${business.phone}")
    line(sep)
    line(vType.label.uppercase())
    writeCmd(0x1B, 0x61, 0x00) // Left
    twoCol("# ${inv.invoiceNumber}", df.format(Date(inv.invoiceDateMs)))
    line("Party: ${inv.partyName}")
    if (inv.partyGstin.isNotBlank()) line("Party GSTIN: ${inv.partyGstin}")
    line(sep)
    twoCol("Item x Qty", "Amount")
    line(sep)
    for (l in data.lines) {
      line(l.name.take(cols))
      val qtyStr = "${GstCalculator.formatQty(l.qtyMilli)} ${l.unit} x ${GstCalculator.paiseToPlainRupees(l.ratePaise)}"
      val amtStr = GstCalculator.paiseToPlainRupees(l.totalPaise)
      twoCol("  $qtyStr", amtStr)
    }
    line(sep)
    twoCol("Subtotal", GstCalculator.paiseToPlainRupees(inv.subtotalPaise))
    if (inv.cgstPaise > 0) twoCol("CGST", GstCalculator.paiseToPlainRupees(inv.cgstPaise))
    if (inv.sgstPaise > 0) twoCol("SGST", GstCalculator.paiseToPlainRupees(inv.sgstPaise))
    if (inv.igstPaise > 0) twoCol("IGST", GstCalculator.paiseToPlainRupees(inv.igstPaise))
    if (inv.discountPaise > 0) twoCol("Discount", "-${GstCalculator.paiseToPlainRupees(inv.discountPaise)}")
    writeCmd(0x1B, 0x45, 0x01)
    twoCol("GRAND TOTAL", "Rs.${GstCalculator.paiseToPlainRupees(inv.grandTotalPaise)}")
    writeCmd(0x1B, 0x45, 0x00)
    twoCol("Paid", GstCalculator.paiseToPlainRupees(inv.paidPaise))
    twoCol("Balance", GstCalculator.paiseToPlainRupees((inv.grandTotalPaise - inv.paidPaise).coerceAtLeast(0L)))
    line(sep)
    writeCmd(0x1B, 0x61, 0x01)
    val duePaise = (inv.grandTotalPaise - inv.paidPaise).coerceAtLeast(0L)
    if (includeRasterImages && business.upiId.isNotBlank() && duePaise > 0L) {
      val upiUri = QrAndBarcodeHelper.buildUpiPaymentUri(business.upiId, business.legalName, duePaise, inv.invoiceNumber)
      QrAndBarcodeHelper.generateQrBitmap(upiUri, maxImgW.coerceAtMost(200))?.let { qrBmp ->
        out.write(bitmapToEscPosRaster(qrBmp, maxImgW.coerceAtMost(200)))
        line("Scan UPI QR to Pay")
      }
    }
    line("Thank you for your business!")
    line("\n\n\n")
    writeCmd(0x1D, 0x56, 0x41, 0x10) // Partial cut
    return out.toByteArray()
  }

  /**
   * Builds ESC/POS receipt bytes for a standalone Payment In / Out receipt voucher.
   */
  fun buildPaymentReceiptBytes(
    business: BusinessEntity,
    payment: com.example.data.local.PaymentEntity,
    party: com.example.data.local.PartyEntity?,
    paperWidthMm: Int = 80,
    includeRasterImages: Boolean = true,
  ): ByteArray {
    val cols = if (paperWidthMm <= 58) 32 else 48
    val maxImgW = if (paperWidthMm <= 58) 192 else 256
    val sep = "-".repeat(cols)
    val df = SimpleDateFormat("dd-MM-yyyy hh:mm a", Locale.ENGLISH)
    val out = ByteArrayOutputStream()

    fun writeCmd(vararg bytes: Int) { bytes.forEach { out.write(it) } }
    fun line(text: String) { out.write((text + "\n").toByteArray(Charsets.UTF_8)) }
    fun twoCol(left: String, right: String) {
      val r = right.take(cols / 2)
      val maxL = (cols - r.length - 1).coerceAtLeast(1)
      val l = left.take(maxL)
      val spaces = (cols - l.length - r.length).coerceAtLeast(1)
      line(l + " ".repeat(spaces) + r)
    }

    writeCmd(0x1B, 0x40)
    writeCmd(0x1B, 0x61, 0x01)
    if (includeRasterImages && business.logoPath.isNotBlank()) {
      runCatching {
        val f = File(business.logoPath)
        if (f.exists()) {
          android.graphics.BitmapFactory.decodeFile(f.absolutePath)?.let { logoBmp ->
            out.write(bitmapToEscPosRaster(logoBmp, maxImgW))
            line("")
          }
        }
      }
    }
    writeCmd(0x1B, 0x45, 0x01)
    line(business.legalName.take(cols))
    writeCmd(0x1B, 0x45, 0x00)
    if (business.phone.isNotBlank()) line("Ph: ${business.phone}")
    line(sep)
    line(if (payment.direction == "IN") "PAYMENT RECEIPT" else "PAYMENT VOUCHER")
    writeCmd(0x1B, 0x61, 0x00)
    twoCol(payment.receiptNumber.ifBlank { payment.id.take(8) }, df.format(Date(payment.paymentDateMs)))
    line("Party: ${party?.name ?: payment.partyName}")
    twoCol("Mode", "${payment.paymentMode}${if (payment.paymentMode == "CHEQUE") " (${payment.chequeStatus})" else ""}")
    if (payment.referenceNo.isNotBlank()) twoCol("Ref #", payment.referenceNo)
    if (payment.discountPaise > 0L) twoCol("Discount", GstCalculator.paiseToPlainRupees(payment.discountPaise))
    line(sep)
    writeCmd(0x1B, 0x45, 0x01)
    twoCol("AMOUNT", "Rs.${GstCalculator.paiseToPlainRupees(payment.amountPaise)}")
    writeCmd(0x1B, 0x45, 0x00)
    if (payment.notes.isNotBlank()) line("Notes: ${payment.notes.take(cols - 7)}")
    line(sep)
    writeCmd(0x1B, 0x61, 0x01)
    line("Thank you!")
    line("\n\n\n")
    writeCmd(0x1D, 0x56, 0x41, 0x10)
    return out.toByteArray()
  }

  @SuppressLint("MissingPermission")
  suspend fun printBytes(device: BluetoothDevice, bytes: ByteArray): Result<Unit> =
    withContext(Dispatchers.IO) {
      try {
        val socket = device.createRfcommSocketToServiceRecord(SPP_UUID)
        socket.use { sock ->
          sock.connect()
          sock.outputStream.use { os ->
            os.write(bytes)
            os.flush()
          }
        }
        Result.success(Unit)
      } catch (e: Exception) {
        Result.failure(e)
      }
    }
}
