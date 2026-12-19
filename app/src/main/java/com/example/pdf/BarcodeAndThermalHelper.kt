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
  ): Result<Uri> {
    return try {
      val printable = items.filter { !it.deleted && (it.barcodeValue.isNotBlank() || it.sku.isNotBlank() || it.id.isNotBlank()) }
      val doc = PdfDocument()
      val pageWidth = 595
      val pageHeight = 842
      val cols = 4
      val rowsPerPage = 8
      val cellW = (pageWidth - 40f) / cols
      val cellH = (pageHeight - 60f) / rowsPerPage

      val namePaint = Paint().apply { color = Color.BLACK; textSize = 8f; isFakeBoldText = true }
      val pricePaint = Paint().apply { color = Color.DKGRAY; textSize = 8f }
      val borderPaint = Paint().apply { color = Color.LTGRAY; style = Paint.Style.STROKE; strokeWidth = 0.7f }

      val chunks = printable.chunked(cols * rowsPerPage).ifEmpty { listOf(emptyList()) }
      chunks.forEachIndexed { pageIdx, chunk ->
        val page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageIdx + 1).create())
        val canvas: Canvas = page.canvas
        chunk.forEachIndexed { idx, item ->
          val r = idx / cols
          val c = idx % cols
          val x = 20f + c * cellW
          val y = 30f + r * cellH
          canvas.drawRect(x + 2f, y + 2f, x + cellW - 2f, y + cellH - 2f, borderPaint)
          canvas.drawText(item.name.take(20), x + 6f, y + 14f, namePaint)
          val code = item.barcodeValue.ifBlank { item.sku.ifBlank { item.id.take(10) } }
          val bmp = QrAndBarcodeHelper.generateCode128Bitmap(code, 180, 44)
          if (bmp != null) {
            canvas.drawBitmap(bmp, null, android.graphics.RectF(x + 8f, y + 20f, x + cellW - 8f, y + 60f), null)
          }
          canvas.drawText(code.take(18), x + 8f, y + 71f, pricePaint)
          val mrpOrSale = if (item.mrpPaise > 0L) item.mrpPaise else item.salePricePaise
          canvas.drawText("${business.legalName.take(10)} • ${GstCalculator.formatInr(mrpOrSale)}", x + 8f, y + 83f, pricePaint)
        }
        doc.finishPage(page)
      }

      val outDir = File(context.filesDir, "barcodes").apply { mkdirs() }
      val file = File(outDir, "barcode_labels.pdf")
      FileOutputStream(file).use { doc.writeTo(it) }
      doc.close()

      val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
      val intent =
        Intent(Intent.ACTION_SEND).apply {
          type = "application/pdf"
          putExtra(Intent.EXTRA_STREAM, uri)
          addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
      context.startActivity(Intent.createChooser(intent, "Share Barcode Labels PDF"))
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

  fun buildReceiptBytes(
    business: BusinessEntity,
    data: InvoiceWithLines,
    paperWidthMm: Int = 80,
  ): ByteArray {
    val cols = if (paperWidthMm <= 58) 32 else 48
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
    line("Thank you for your business!")
    line("\n\n\n")
    writeCmd(0x1D, 0x56, 0x41, 0x10) // Partial cut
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
