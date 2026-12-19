package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PictureAsPdf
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.BusinessEntity
import com.example.data.local.InvoiceWithLines
import com.example.data.local.PartyEntity
import com.example.domain.GstCalculator
import com.example.domain.SupplyType
import com.example.pdf.InvoicePdfGenerator
import com.example.ui.components.InvoiceStatusPill
import com.example.ui.theme.LocalLedgerColors
import com.example.ui.theme.TabularMoneyLarge
import com.example.ui.theme.TabularMoneyMedium
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
) {
  val context = LocalContext.current
  val ledgerColors = LocalLedgerColors.current
  val inv = invoiceWithLines.invoice
  val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH) }
  var showCancelDialog by remember { mutableStateOf(false) }
  var showPaymentSheet by remember { mutableStateOf(false) }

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
                  "${dateFmt.format(Date(inv.invoiceDateMs))} • ${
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
