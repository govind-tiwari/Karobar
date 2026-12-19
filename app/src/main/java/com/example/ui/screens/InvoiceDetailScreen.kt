package com.example.ui.screens

import android.Manifest
import android.bluetooth.BluetoothDevice
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.local.BusinessEntity
import com.example.data.local.InvoiceWithLines
import com.example.data.local.PartyEntity
import com.example.domain.GstCalculator
import com.example.domain.InvoiceTheme
import com.example.domain.SupplyType
import com.example.domain.VoucherType
import com.example.pdf.EscPosThermalPrinter
import com.example.pdf.InvoicePdfGenerator
import com.example.pdf.QrAndBarcodeHelper
import com.example.ui.components.InvoiceStatusPill
import com.example.ui.theme.LocalLedgerColors
import com.example.ui.theme.TabularMoneyLarge
import com.example.ui.theme.TabularMoneyMedium
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InvoiceDetailScreen(
  business: BusinessEntity,
  party: PartyEntity?,
  invoiceWithLines: InvoiceWithLines,
  onBack: () -> Unit,
  onRecordPayment: (
    party: PartyEntity,
    invoiceId: String?,
    direction: String,
    paymentMode: String,
    amountPaise: Long,
    referenceNo: String,
    notes: String,
  ) -> Unit,
  onCancelInvoice: (String) -> Unit,
  onShowMessage: (String) -> Unit,
  onConvertVoucher: (sourceId: String, targetType: String) -> Unit = { _, _ -> },
  onMoveToRecycleBin: (String) -> Unit = {},
  printerPaperWidthMm: Int = 80,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val ledgerColors = LocalLedgerColors.current
  val inv = invoiceWithLines.invoice
  val voucherType = VoucherType.fromCode(inv.voucherType)
  val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH) }
  var showCancelDialog by remember { mutableStateOf(false) }
  var showDeleteDialog by remember { mutableStateOf(false) }
  var showPaymentSheet by remember { mutableStateOf(false) }
  var showThemePicker by remember { mutableStateOf(false) }
  var showThermalDialog by remember { mutableStateOf(false) }
  var pairedDevices by remember { mutableStateOf<List<BluetoothDevice>>(emptyList()) }

  val btPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted) {
        pairedDevices = EscPosThermalPrinter.getPairedDevices(context)
        showThermalDialog = true
      } else {
        onShowMessage("Bluetooth permission needed for thermal printer")
      }
    }

  val balanceDue = (inv.grandTotalPaise - inv.paidPaise).coerceAtLeast(0L)

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text(inv.invoiceNumber) },
        navigationIcon = {
          IconButton(onClick = onBack, modifier = Modifier.testTag("invoice_detail_back")) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        actions = {
          if (inv.status != "CANCELLED") {
            IconButton(
              onClick = { showCancelDialog = true },
              modifier = Modifier.testTag("cancel_invoice_btn"),
            ) {
              Icon(Icons.Filled.Cancel, contentDescription = "Cancel Invoice")
            }
          }
          IconButton(onClick = { showDeleteDialog = true }) {
            Icon(Icons.Filled.DeleteOutline, contentDescription = "Move to Recycle Bin")
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
      )
    }
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding =
        PaddingValues(
          top = innerPadding.calculateTopPadding() + 12.dp,
          bottom = innerPadding.calculateBottomPadding() + 24.dp,
          start = 16.dp,
          end = 16.dp,
        ),
      verticalArrangement = Arrangement.spacedBy(12.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          shape = RoundedCornerShape(18.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column {
                Text(inv.partyName, style = MaterialTheme.typography.titleLarge)
                Text(
                  "${voucherType.shortLabel} • ${dateFmt.format(Date(inv.invoiceDateMs))} • ${
                    if (inv.supplyType == SupplyType.INTRA_STATE.name) "Intra-State" else "Inter-State"
                  }",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              InvoiceStatusPill(inv.status)
            }

            if (inv.partyGstin.isNotBlank()) {
              Text(
                "Party GSTIN: ${inv.partyGstin}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column {
                Text("Grand Total", style = MaterialTheme.typography.labelMedium)
                Text(GstCalculator.formatInr(inv.grandTotalPaise), style = TabularMoneyLarge)
              }
              Column(horizontalAlignment = Alignment.End) {
                Text("Balance Due", style = MaterialTheme.typography.labelMedium)
                Text(
                  GstCalculator.formatInr(balanceDue),
                  style = TabularMoneyLarge,
                  color = if (balanceDue > 0L) ledgerColors.pay else ledgerColors.collect,
                )
              }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              Button(
                onClick = {
                  val res =
                    InvoicePdfGenerator.generateAndShareInvoice(
                      context = context,
                      business = business,
                      party = party,
                      invoiceWithLines = invoiceWithLines,
                    )
                  if (res.isFailure) {
                    onShowMessage("Unable to generate PDF: ${res.exceptionOrNull()?.message}")
                  }
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f).testTag("share_invoice_pdf_btn"),
              ) {
                Icon(Icons.Filled.PictureAsPdf, contentDescription = null)
                Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                Text("Share PDF")
              }

              if (balanceDue > 0L && inv.status != "CANCELLED" && party != null) {
                OutlinedButton(
                  onClick = { showPaymentSheet = true },
                  shape = RoundedCornerShape(12.dp),
                  modifier = Modifier.weight(1f).testTag("record_invoice_payment_btn"),
                ) {
                  Icon(Icons.Filled.Payments, contentDescription = null)
                  Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                  Text("Receive")
                }
              }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedButton(
                onClick = { showThemePicker = true },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f),
              ) {
                Icon(Icons.Filled.Palette, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.padding(horizontal = 3.dp))
                Text("Theme PDF")
              }
              OutlinedButton(
                onClick = {
                  if (Build.VERSION.SDK_INT >= 31 &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) !=
                      PackageManager.PERMISSION_GRANTED
                  ) {
                    btPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                  } else {
                    pairedDevices = EscPosThermalPrinter.getPairedDevices(context)
                    showThermalDialog = true
                  }
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f),
              ) {
                Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.padding(horizontal = 3.dp))
                Text("Thermal")
              }
            }

            if (voucherType.convertsTo != null && inv.status != "CANCELLED") {
              val targetType = VoucherType.fromCode(voucherType.convertsTo)
              Button(
                onClick = { onConvertVoucher(inv.id, targetType.code) },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Icon(Icons.Filled.SwapHoriz, contentDescription = null)
                Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                Text("Convert to ${targetType.label}")
              }
            }
          }
        }
      }

      if (balanceDue > 0L && business.upiId.isNotBlank() && inv.status != "CANCELLED") {
        item {
          val upiUri =
            remember(inv.id, balanceDue, business.upiId) {
              QrAndBarcodeHelper.buildUpiPaymentUri(business.upiId, business.legalName, balanceDue, inv.invoiceNumber)
            }
          val qrBitmap = remember(upiUri) { QrAndBarcodeHelper.generateQrBitmap(upiUri, 200) }
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(14.dp),
              horizontalArrangement = Arrangement.spacedBy(12.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              if (qrBitmap != null) {
                Image(
                  bitmap = qrBitmap.asImageBitmap(),
                  contentDescription = "UPI QR",
                  modifier = Modifier.size(84.dp),
                )
              }
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Instant UPI Collection", style = MaterialTheme.typography.titleSmall)
                Text("${business.upiId} • ${GstCalculator.formatInr(balanceDue)}", style = MaterialTheme.typography.bodySmall)
                OutlinedButton(
                  onClick = {
                    val res = InvoicePdfGenerator.launchUpiPayIntent(context, business.upiId, business.legalName, balanceDue, inv.invoiceNumber)
                    if (res.isFailure) onShowMessage(res.exceptionOrNull()?.message ?: "Unable to open UPI app")
                  },
                  shape = RoundedCornerShape(10.dp),
                ) {
                  Icon(Icons.Filled.QrCode2, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(modifier = Modifier.padding(horizontal = 3.dp))
                  Text("Open UPI App")
                }
              }
            }
          }
        }
      }

      item {
        Text(
          "Line Items (${invoiceWithLines.lines.size})",
          style = MaterialTheme.typography.titleMedium,
          modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
        )
      }

      items(invoiceWithLines.lines, key = { it.id }) { line ->
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          shape = RoundedCornerShape(14.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(line.name, style = MaterialTheme.typography.titleSmall)
              Text(
                "${GstCalculator.formatQty(line.qtyMilli)} ${line.unit} × ${GstCalculator.formatInr(line.ratePaise)} • GST ${line.taxRateBps / 100}%",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              if (line.hsnSac.isNotBlank()) {
                Text(
                  "HSN/SAC: ${line.hsnSac}",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            Text(GstCalculator.formatInr(line.totalPaise), style = TabularMoneyMedium)
          }
        }
      }

      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          shape = RoundedCornerShape(16.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text("GST & Tax Breakdown", style = MaterialTheme.typography.titleMedium)
            BreakdownRow("Taxable Value", GstCalculator.formatInr(inv.subtotalPaise))
            if (inv.discountPaise > 0L) {
              BreakdownRow("Discount", "-${GstCalculator.formatInr(inv.discountPaise)}")
            }
            if (inv.additionalChargesPaise > 0L) {
              BreakdownRow("Additional Charges", GstCalculator.formatInr(inv.additionalChargesPaise))
            }
            if (inv.cgstPaise > 0L) {
              BreakdownRow("CGST", GstCalculator.formatInr(inv.cgstPaise))
              BreakdownRow("SGST", GstCalculator.formatInr(inv.sgstPaise))
            }
            if (inv.igstPaise > 0L) {
              BreakdownRow("IGST", GstCalculator.formatInr(inv.igstPaise))
            }
            if (inv.tdsPaise > 0L) {
              BreakdownRow("TDS", "-${GstCalculator.formatInr(inv.tdsPaise)}")
            }
            if (inv.tcsPaise > 0L) {
              BreakdownRow("TCS", GstCalculator.formatInr(inv.tcsPaise))
            }
            if (inv.currencyCode != "INR") {
              BreakdownRow("Currency Rate", "1 ${inv.currencyCode} = ₹${inv.exchangeRateMicros / 1_000_000.0}")
            }
            if (inv.roundOffPaise != 0L) {
              BreakdownRow(
                "Round Off",
                GstCalculator.formatInr(inv.roundOffPaise, includeSign = true),
              )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            BreakdownRow("Paid", GstCalculator.formatInr(inv.paidPaise))
            Text(
              text = GstCalculator.amountInWords(inv.grandTotalPaise),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }
  }

  if (showCancelDialog) {
    AlertDialog(
      onDismissRequest = { showCancelDialog = false },
      title = { Text("Cancel ${inv.invoiceNumber}?") },
      text = {
        Text("This marks the bill as cancelled, removes it from receivables, and restores deducted item stock.")
      },
      confirmButton = {
        TextButton(
          onClick = {
            onCancelInvoice(inv.id)
            showCancelDialog = false
          }
        ) {
          Text("Cancel Bill")
        }
      },
      dismissButton = {
        TextButton(onClick = { showCancelDialog = false }) { Text("Keep") }
      },
    )
  }

  if (showPaymentSheet && party != null) {
    RecordPaymentBottomSheet(
      party = party,
      unpaidInvoices = listOf(invoiceWithLines),
      onDismiss = { showPaymentSheet = false },
      onSave = { invoiceId, direction, mode, amountPaise, refNo, notes ->
        onRecordPayment(party, invoiceId, direction, mode, amountPaise, refNo, notes)
        showPaymentSheet = false
      },
    )
  }

  if (showDeleteDialog) {
    AlertDialog(
      onDismissRequest = { showDeleteDialog = false },
      title = { Text("Move ${inv.invoiceNumber} to Recycle Bin?") },
      text = { Text("Stock will be restored and the voucher can be recovered anytime from Tools -> Recycle Bin.") },
      confirmButton = {
        TextButton(onClick = {
          showDeleteDialog = false
          onMoveToRecycleBin(inv.id)
          onBack()
        }) { Text("Move to Bin") }
      },
      dismissButton = { TextButton(onClick = { showDeleteDialog = false }) { Text("Cancel") } },
    )
  }

  if (showThemePicker) {
    InvoiceThemePickerSheet(
      currentThemeId = business.selectedThemeId,
      currentColorHex = business.themeColorHex,
      onDismiss = { showThemePicker = false },
      onSelect = { tid, _ ->
        showThemePicker = false
        val res =
          InvoicePdfGenerator.generateAndShareInvoice(
            context = context,
            business = business,
            party = party,
            invoiceWithLines = invoiceWithLines,
            themeOverride = InvoiceTheme.fromId(tid),
          )
        if (res.isFailure) onShowMessage("Unable to generate PDF: ${res.exceptionOrNull()?.message}")
      },
    )
  }

  if (showThermalDialog) {
    AlertDialog(
      onDismissRequest = { showThermalDialog = false },
      title = { Text("Bluetooth Thermal Print (${printerPaperWidthMm}mm)") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          if (pairedDevices.isEmpty()) {
            Text("No paired Bluetooth printers found. Pair your thermal printer in Android Bluetooth settings first.")
          } else {
            Text("Tap a paired printer to send ESC/POS receipt:")
            pairedDevices.forEach { dev ->
              @Suppress("MissingPermission")
              val name = dev.name ?: dev.address
              Surface(
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth().clickable {
                  showThermalDialog = false
                  scope.launch {
                    val bytes = EscPosThermalPrinter.buildReceiptBytes(business, invoiceWithLines, printerPaperWidthMm)
                    val res = EscPosThermalPrinter.printBytes(dev, bytes)
                    onShowMessage(if (res.isSuccess) "Sent to printer $name" else "Print failed: ${res.exceptionOrNull()?.message}")
                  }
                },
              ) {
                Text(name, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.titleSmall)
              }
            }
          }
        }
      },
      confirmButton = { TextButton(onClick = { showThermalDialog = false }) { Text("Close") } },
    )
  }
}

@Composable
private fun BreakdownRow(label: String, value: String) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(
      label,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(value, style = TabularMoneyMedium)
  }
}
