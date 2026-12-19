package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.BusinessEntity
import com.example.data.local.InvoiceWithLines
import com.example.data.local.PartyEntity
import com.example.data.local.PaymentEntity
import com.example.domain.GstCalculator
import com.example.pdf.InvoicePdfGenerator
import com.example.ui.PartyWithBalance
import com.example.ui.components.InvoiceStatusPill
import com.example.ui.theme.LocalLedgerColors
import com.example.ui.theme.TabularMoneyLarge
import com.example.ui.theme.TabularMoneyMedium
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private sealed interface LedgerEntry {
  val dateMs: Long

  data class InvEntry(val item: InvoiceWithLines) : LedgerEntry {
    override val dateMs: Long = item.invoice.invoiceDateMs
  }

  data class PayEntry(val item: PaymentEntity) : LedgerEntry {
    override val dateMs: Long = item.paymentDateMs
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PartyDetailScreen(
  business: BusinessEntity,
  partyWithBalance: PartyWithBalance,
  invoices: List<InvoiceWithLines>,
  payments: List<PaymentEntity>,
  onBack: () -> Unit,
  onOpenInvoice: (String) -> Unit,
  onUpdateParty: (
    existingId: String,
    name: String,
    partyType: String,
    phone: String,
    email: String,
    gstin: String,
    stateCode: String,
    billingAddress: String,
    openingBalancePaise: Long,
    creditLimitPaise: Long,
  ) -> Unit,
  onDeleteParty: (PartyEntity) -> Unit,
  onRecordPayment: (
    party: PartyEntity,
    invoiceId: String?,
    direction: String,
    paymentMode: String,
    amountPaise: Long,
    referenceNo: String,
    notes: String,
  ) -> Unit,
) {
  val context = LocalContext.current
  val ledgerColors = LocalLedgerColors.current
  val party = partyWithBalance.party
  val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH) }

  var showEditSheet by remember { mutableStateOf(false) }
  var showPaymentSheet by remember { mutableStateOf(false) }

  val timeline =
    remember(invoices, payments) {
      (invoices.map { LedgerEntry.InvEntry(it) } + payments.map { LedgerEntry.PayEntry(it) })
        .sortedByDescending { it.dateMs }
    }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text(party.name) },
        navigationIcon = {
          IconButton(onClick = onBack, modifier = Modifier.testTag("party_detail_back")) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        actions = {
          IconButton(onClick = { showEditSheet = true }, modifier = Modifier.testTag("edit_party_btn")) {
            Icon(Icons.Filled.Edit, contentDescription = "Edit Party")
          }
          IconButton(
            onClick = {
              onDeleteParty(party)
              onBack()
            },
            modifier = Modifier.testTag("delete_party_btn"),
          ) {
            Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete Party")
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
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            val bal = partyWithBalance.balancePaise
            val balColor =
              when {
                bal > 0L -> ledgerColors.collect
                bal < 0L -> ledgerColors.pay
                else -> MaterialTheme.colorScheme.onSurfaceVariant
              }
            Text(
              text =
                when {
                  bal > 0L -> "Net Balance (To Collect)"
                  bal < 0L -> "Net Balance (To Pay)"
                  else -> "Net Balance (Settled)"
                },
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
              text = GstCalculator.formatInr(kotlin.math.abs(bal)),
              style = TabularMoneyLarge,
              color = balColor,
            )

            if (party.gstin.isNotBlank() || party.phone.isNotBlank()) {
              Text(
                text =
                  listOfNotNull(
                    party.phone.takeIf { it.isNotBlank() }?.let { "Ph: $it" },
                    party.gstin.takeIf { it.isNotBlank() }?.let { "GSTIN: $it" },
                    "${party.stateName} (${party.stateCode})",
                  ).joinToString(" • "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              Button(
                onClick = { showPaymentSheet = true },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f).testTag("record_party_payment_btn"),
              ) {
                Icon(Icons.Filled.Payments, contentDescription = null)
                Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                Text("Record Payment")
              }
              if (bal > 0L) {
                OutlinedButton(
                  onClick = {
                    InvoicePdfGenerator.sharePaymentReminder(context, business, party, bal)
                  },
                  shape = RoundedCornerShape(12.dp),
                  modifier = Modifier.weight(1f).testTag("share_payment_reminder_btn"),
                ) {
                  Icon(Icons.Filled.Share, contentDescription = null)
                  Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                  Text("Remind")
                }
              }
            }
          }
        }
      }

      item {
        Text(
          "Ledger Timeline (${timeline.size})",
          style = MaterialTheme.typography.titleMedium,
          modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
        )
      }

      items(timeline) { entry ->
        when (entry) {
          is LedgerEntry.InvEntry -> {
            val inv = entry.item.invoice
            Card(
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              shape = RoundedCornerShape(14.dp),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
              modifier =
                Modifier.widthIn(max = 720.dp)
                  .fillMaxWidth()
                  .clickable { onOpenInvoice(inv.id) },
            ) {
              Row(
                modifier = Modifier.padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column {
                  Text("Sale • ${inv.invoiceNumber}", style = MaterialTheme.typography.titleSmall)
                  Text(
                    dateFmt.format(Date(inv.invoiceDateMs)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                Column(horizontalAlignment = Alignment.End) {
                  Text(
                    GstCalculator.formatInr(inv.grandTotalPaise),
                    style = TabularMoneyMedium,
                  )
                  Spacer(modifier = Modifier.height(4.dp))
                  InvoiceStatusPill(inv.status)
                }
              }
            }
          }
          is LedgerEntry.PayEntry -> {
            val pay = entry.item
            val isIn = pay.direction == "IN"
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
                Column {
                  Text(
                    if (isIn) "Payment In • ${pay.paymentMode}" else "Payment Out • ${pay.paymentMode}",
                    style = MaterialTheme.typography.titleSmall,
                  )
                  Text(
                    "${dateFmt.format(Date(pay.paymentDateMs))}${if (pay.referenceNo.isNotBlank()) " • Ref: ${pay.referenceNo}" else ""}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                Text(
                  text = GstCalculator.formatInr(pay.amountPaise),
                  style = TabularMoneyMedium,
                  color = if (isIn) ledgerColors.collect else ledgerColors.pay,
                )
              }
            }
          }
        }
      }
    }
  }

  if (showEditSheet) {
    PartyEditorBottomSheet(
      existing = party,
      defaultStateCode = business.stateCode,
      onDismiss = { showEditSheet = false },
      onSave = { name, type, phone, email, gstin, stateCode, addr, openBal, creditLimit ->
        onUpdateParty(party.id, name, type, phone, email, gstin, stateCode, addr, openBal, creditLimit)
        showEditSheet = false
      },
    )
  }

  if (showPaymentSheet) {
    RecordPaymentBottomSheet(
      party = party,
      unpaidInvoices =
        invoices.filter {
          it.invoice.status != "CANCELLED" && it.invoice.paidPaise < it.invoice.grandTotalPaise
        },
      onDismiss = { showPaymentSheet = false },
      onSave = { invoiceId, direction, mode, amountPaise, refNo, notes ->
        onRecordPayment(party, invoiceId, direction, mode, amountPaise, refNo, notes)
        showPaymentSheet = false
      },
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordPaymentBottomSheet(
  party: PartyEntity,
  unpaidInvoices: List<InvoiceWithLines>,
  onDismiss: () -> Unit,
  onSave: (
    invoiceId: String?,
    direction: String,
    paymentMode: String,
    amountPaise: Long,
    referenceNo: String,
    notes: String,
  ) -> Unit,
) {
  var direction by remember { mutableStateOf("IN") }
  var mode by remember { mutableStateOf("UPI") }
  var selectedInvoiceId by remember { mutableStateOf(unpaidInvoices.firstOrNull()?.invoice?.id) }
  var amountRupees by remember {
    mutableStateOf(
      unpaidInvoices.firstOrNull()?.invoice?.let {
        GstCalculator.paiseToPlainRupees((it.grandTotalPaise - it.paidPaise).coerceAtLeast(0L))
      } ?: ""
    )
  }
  var referenceNo by remember { mutableStateOf("") }
  var notes by remember { mutableStateOf("") }

  ModalBottomSheet(onDismissRequest = onDismiss) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text("Record Payment — ${party.name}", style = MaterialTheme.typography.headlineSmall)

      SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        listOf("IN" to "Payment In", "OUT" to "Payment Out").forEachIndexed { idx, (key, label) ->
          SegmentedButton(
            selected = direction == key,
            onClick = { direction = key },
            shape = SegmentedButtonDefaults.itemShape(index = idx, count = 2),
          ) {
            Text(label)
          }
        }
      }

      if (direction == "IN" && unpaidInvoices.isNotEmpty()) {
        Text("Link to Unpaid Bill (Optional)", style = MaterialTheme.typography.labelMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          unpaidInvoices.take(3).forEach { inv ->
            val due = (inv.invoice.grandTotalPaise - inv.invoice.paidPaise).coerceAtLeast(0L)
            OutlinedButton(
              onClick = {
                selectedInvoiceId = inv.invoice.id
                amountRupees = GstCalculator.paiseToPlainRupees(due)
              },
              shape = RoundedCornerShape(10.dp),
            ) {
              Text("${inv.invoice.invoiceNumber} (${GstCalculator.formatInr(due)})")
            }
          }
        }
      }

      SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        listOf("CASH", "UPI", "BANK").forEachIndexed { idx, m ->
          SegmentedButton(
            selected = mode == m,
            onClick = { mode = m },
            shape = SegmentedButtonDefaults.itemShape(index = idx, count = 3),
          ) {
            Text(m)
          }
        }
      }

      OutlinedTextField(
        value = amountRupees,
        onValueChange = { amountRupees = it },
        label = { Text("Amount (₹) *") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("payment_amount_input"),
      )

      OutlinedTextField(
        value = referenceNo,
        onValueChange = { referenceNo = it },
        label = { Text("UTR / Cheque / Ref No (Optional)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )

      OutlinedTextField(
        value = notes,
        onValueChange = { notes = it },
        label = { Text("Notes (Optional)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )

      Button(
        onClick = {
          val paise = GstCalculator.parseRupeesToPaise(amountRupees)
          onSave(
            if (direction == "IN") selectedInvoiceId else null,
            direction,
            mode,
            paise,
            referenceNo,
            notes,
          )
        },
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("save_payment_button"),
      ) {
        Text("Save Payment")
      }
      Spacer(modifier = Modifier.height(16.dp))
    }
  }
}
