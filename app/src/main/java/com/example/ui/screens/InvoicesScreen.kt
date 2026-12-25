package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MergeType
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.BusinessEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.InvoiceWithLines
import com.example.data.local.PartyEntity
import com.example.data.local.PaymentEntity
import com.example.data.local.StaffMemberEntity
import com.example.domain.GstCalculator
import com.example.domain.VoucherType
import com.example.pdf.InvoicePdfGenerator
import com.example.ui.AppLocalization
import com.example.ui.AppStrings
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.minimumInteractiveComponentSize
import com.example.ui.components.EmptyLedgerCard
import com.example.ui.components.FlobizFilterChip
import com.example.ui.components.FlobizSearchBar
import com.example.ui.components.InvoiceStatusPill
import com.example.ui.theme.KarobarShapes
import com.example.ui.theme.LocalLedgerColors
import com.example.ui.theme.TabularMoneyMedium
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun InvoicesScreen(
  invoices: List<InvoiceWithLines>,
  onCreateInvoice: () -> Unit,
  onOpenInvoice: (String) -> Unit,
  contentPadding: PaddingValues,
  onOpenRecycleBin: () -> Unit = {},
  strings: AppStrings = AppLocalization.forLang("en"),
  payments: List<PaymentEntity> = emptyList(),
  expenses: List<ExpenseEntity> = emptyList(),
  staffMembers: List<StaffMemberEntity> = emptyList(),
  onOpenExpenses: (() -> Unit)? = null,
  onOpenPartyDetail: ((String) -> Unit)? = null,
  business: BusinessEntity? = null,
  parties: List<PartyEntity> = emptyList(),
  onMergeChallans: ((List<String>) -> Unit)? = null,
) {
  val context = LocalContext.current
  val ledgerColors = LocalLedgerColors.current
  val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH) }
  var query by remember { mutableStateOf("") }
  var statusFilter by remember { mutableStateOf("ALL") }
  var typeFilter by remember { mutableStateOf("ALL") }
  var ledgerMode by remember { mutableStateOf("VOUCHERS") }
  var selectedStaffId by remember { mutableStateOf("ALL") }
  var selectedUnifiedPay by remember { mutableStateOf<PaymentEntity?>(null) }
  var showMergeChallansDialog by remember { mutableStateOf(false) }

  val openChallans =
    remember(invoices) {
      invoices.filter { it.invoice.voucherType == VoucherType.DELIVERY_CHALLAN.code && it.invoice.status != "CANCELLED" }
    }

  val filtered =
    remember(invoices, query, statusFilter, typeFilter, selectedStaffId) {
      invoices.filter { item ->
        val inv = item.invoice
        val matchesQuery =
          query.isBlank() ||
            inv.partyName.contains(query, ignoreCase = true) ||
            inv.invoiceNumber.contains(query, ignoreCase = true) ||
            inv.createdByStaffName.contains(query, ignoreCase = true)
        val matchesStatus = statusFilter == "ALL" || inv.status == statusFilter
        val matchesType = typeFilter == "ALL" || inv.voucherType == typeFilter
        val matchesStaff = selectedStaffId == "ALL" || inv.createdByStaffId == selectedStaffId
        matchesQuery && matchesStatus && matchesType && matchesStaff
      }
    }

  val unifiedTxns =
    remember(ledgerMode, filtered, payments, expenses, query, selectedStaffId) {
      if (ledgerMode != "ALL_TXNS") {
        emptyList()
      } else {
        buildList<Triple<Long, String, () -> Unit>> {
          filtered.forEach { iw ->
            val inv = iw.invoice
            add(Triple(inv.invoiceDateMs, "INV|${inv.id}", { onOpenInvoice(inv.id) }))
          }
          if (selectedStaffId == "ALL") {
            payments.filter { p ->
              query.isBlank() ||
                p.partyName.contains(query, true) ||
                p.referenceNo.contains(query, true) ||
                p.paymentMode.contains(query, true)
            }.forEach { p ->
              add(Triple(p.paymentDateMs, "PAY|${p.id}", { selectedUnifiedPay = p }))
            }
            expenses.filter { e ->
              query.isBlank() ||
                e.categoryName.contains(query, true) ||
                e.partyName.contains(query, true) ||
                e.notes.contains(query, true)
            }.forEach { e ->
              add(Triple(e.expenseDateMs, "EXP|${e.id}", { onOpenExpenses?.invoke() }))
            }
          }
        }.sortedByDescending { it.first }
      }
    }

  Box(modifier = Modifier.fillMaxSize()) {
  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding =
      PaddingValues(
        top = contentPadding.calculateTopPadding() + 12.dp,
        bottom = contentPadding.calculateBottomPadding() + 92.dp,
        start = 16.dp,
        end = 16.dp,
      ),
    verticalArrangement = Arrangement.spacedBy(10.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    item {
      Column(
        modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            strings.billsTitle,
            style = MaterialTheme.typography.headlineSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (onMergeChallans != null && openChallans.size >= 2) {
              OutlinedButton(
                onClick = { showMergeChallansDialog = true },
                shape = KarobarShapes.Control,
                modifier = Modifier.testTag("merge_challans_btn"),
              ) {
                Icon(Icons.AutoMirrored.Filled.MergeType, contentDescription = null)
                Spacer(modifier = Modifier.padding(horizontal = 2.dp))
                Text("Merge (${openChallans.size})")
              }
            }
            IconButton(onClick = onOpenRecycleBin) {
              Icon(Icons.Filled.DeleteSweep, contentDescription = strings.recycleBin)
            }
          }
        }

        FlobizSearchBar(
          query = query,
          onQueryChange = { query = it },
          placeholder = if (ledgerMode == "ALL_TXNS") "Search bills, payments & expenses..." else strings.searchBillsHint,
          trailingIcon = {
            if (query.isNotBlank()) {
              IconButton(onClick = { query = "" }, modifier = Modifier.testTag("clear_invoices_search_btn")) {
                Icon(Icons.Filled.Close, contentDescription = "Clear search")
              }
            }
          },
          modifier = Modifier.testTag("search_invoices_input"),
        )

        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          FlobizFilterChip(
            selected = ledgerMode == "VOUCHERS",
            onClick = { ledgerMode = "VOUCHERS" },
            label = "Vouchers (${filtered.size})",
            modifier = Modifier.testTag("ledger_mode_vouchers"),
          )
          FlobizFilterChip(
            selected = ledgerMode == "ALL_TXNS",
            onClick = { ledgerMode = "ALL_TXNS" },
            label = "All Txns (${invoices.size + payments.size + expenses.size})",
            modifier = Modifier.testTag("ledger_mode_all_txns"),
          )
          if (staffMembers.isNotEmpty()) {
            staffMembers.forEach { st ->
              FlobizFilterChip(
                selected = selectedStaffId == st.id,
                onClick = { selectedStaffId = if (selectedStaffId == st.id) "ALL" else st.id },
                label = "Staff: ${st.name}",
              )
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          FlobizFilterChip(
            selected = typeFilter == "ALL",
            onClick = { typeFilter = "ALL" },
            label = strings.allLabel,
          )
          VoucherType.entries.forEach { vt ->
            FlobizFilterChip(
              selected = typeFilter == vt.code,
              onClick = { typeFilter = vt.code },
              label = vt.shortLabel,
            )
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          listOf("ALL", "UNPAID", "PARTIAL", "PAID", "CANCELLED").forEach { status ->
            val label =
              when (status) {
                "ALL" -> strings.allLabel
                "UNPAID" -> strings.unpaidLabel
                "PAID" -> strings.paidLabel
                else -> status.lowercase().replaceFirstChar { it.uppercase() }
              }
            FlobizFilterChip(
              selected = statusFilter == status,
              onClick = { statusFilter = status },
              label = label,
            )
          }
        }
      }
    }

    if (ledgerMode == "ALL_TXNS") {
      if (unifiedTxns.isEmpty()) {
        item {
          EmptyLedgerCard(
            title = "No matching transactions",
            subtitle = "Bills, payments, and expenses will appear together in this chronological timeline.",
            actionLabel = strings.createBill,
            onAction = onCreateInvoice,
            modifier = Modifier.widthIn(max = 720.dp),
          )
        }
      } else {
        items(unifiedTxns, key = { it.second }) { (_, keyToken, clickAction) ->
          val parts = keyToken.split("|", limit = 2)
          val kind = parts[0]
          val rawId = parts[1]
          when (kind) {
            "INV" -> {
              val item = filtered.firstOrNull { it.invoice.id == rawId }
              if (item != null) {
                val inv = item.invoice
                Card(
                  colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                  shape = RoundedCornerShape(14.dp),
                  border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                  modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth().clickable { clickAction() },
                ) {
                  Row(modifier = Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text("${VoucherType.fromCode(inv.voucherType).shortLabel} • ${inv.partyName}", style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                      Text(
                        "${inv.invoiceNumber} • ${dateFmt.format(Date(inv.invoiceDateMs))}${if (inv.createdByStaffName.isNotBlank()) " • by ${inv.createdByStaffName}" else ""}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                      Text(GstCalculator.formatInr(inv.grandTotalPaise), style = TabularMoneyMedium, maxLines = 1, softWrap = false)
                      InvoiceStatusPill(inv.status)
                    }
                  }
                }
              }
            }
            "PAY" -> {
              val p = payments.firstOrNull { it.id == rawId }
              if (p != null) {
                Card(
                  colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                  shape = RoundedCornerShape(14.dp),
                  border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                  modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth().clickable { clickAction() }.testTag("unified_pay_${p.id}"),
                ) {
                  Row(modifier = Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        "${if (p.direction == "IN") "Payment In" else "Payment Out"} • ${p.partyName}",
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                      Text(
                        "${p.referenceNo.ifBlank { p.paymentMode }} • ${dateFmt.format(Date(p.paymentDateMs))}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                    }
                    Text(
                      (if (p.direction == "IN") "+ " else "- ") + GstCalculator.formatInr(p.amountPaise),
                      style = TabularMoneyMedium,
                      color = if (p.direction == "IN") ledgerColors.collect else ledgerColors.pay,
                      maxLines = 1,
                      softWrap = false,
                    )
                  }
                }
              }
            }
            else -> {
              val e = expenses.firstOrNull { it.id == rawId }
              if (e != null) {
                Card(
                  colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                  shape = RoundedCornerShape(14.dp),
                  border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                  modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth().clickable { clickAction() },
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        "Expense • ${e.categoryName}",
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                      Text(
                        "${e.partyName.ifBlank { e.paymentMode }} • ${dateFmt.format(Date(e.expenseDateMs))}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                    }
                    Text(
                      "- ${GstCalculator.formatInr(e.amountPaise)}",
                      style = TabularMoneyMedium,
                      color = ledgerColors.pay,
                      maxLines = 1,
                      softWrap = false,
                    )
                  }
                }
              }
            }
          }
        }
      }
    } else if (filtered.isEmpty()) {
      val hasActiveFilters = query.isNotBlank() || statusFilter != "ALL" || typeFilter != "ALL" || selectedStaffId != "ALL"
      item {
        EmptyLedgerCard(
          title = if (invoices.isEmpty()) strings.noBillsYet else "No matching invoices",
          subtitle = if (invoices.isNotEmpty() && hasActiveFilters) "No vouchers match your current search or filter chips." else "Create GST or Non-GST bills with instant CGST/SGST or IGST calculation and PDF export.",
          actionLabel = if (invoices.isNotEmpty() && hasActiveFilters) "Clear Filters" else strings.createBill,
          onAction = {
            if (invoices.isNotEmpty() && hasActiveFilters) {
              query = ""
              statusFilter = "ALL"
              typeFilter = "ALL"
              selectedStaffId = "ALL"
            } else {
              onCreateInvoice()
            }
          },
          modifier = Modifier.widthIn(max = 720.dp),
        )
      }
    } else {
      items(filtered, key = { it.invoice.id }) { item ->
        val inv = item.invoice
        val duePaise = (inv.grandTotalPaise - inv.paidPaise).coerceAtLeast(0L)
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          shape = KarobarShapes.Card,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier =
            Modifier.widthIn(max = 720.dp)
              .fillMaxWidth()
              .clickable { onOpenInvoice(inv.id) }
              .testTag("invoice_row_${inv.invoiceNumber}"),
        ) {
          Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                  inv.partyName,
                  style = MaterialTheme.typography.titleMedium,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f, fill = false),
                )
                if (inv.voucherType != VoucherType.SALES_INVOICE.code) {
                  Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(6.dp),
                  ) {
                    Text(
                      VoucherType.fromCode(inv.voucherType).shortLabel,
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSecondaryContainer,
                      modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                  }
                }
                if (inv.ewayBillNo.isNotBlank()) {
                  Surface(
                    color = ledgerColors.gstContainer,
                    shape = RoundedCornerShape(6.dp),
                  ) {
                    Text(
                      strings.ewayBillLabel,
                      style = MaterialTheme.typography.labelSmall,
                      color = ledgerColors.onGstContainer,
                      modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                  }
                }
              }
              Spacer(modifier = Modifier.height(2.dp))
              Text(
                "${inv.invoiceNumber} • ${dateFmt.format(Date(inv.invoiceDateMs))} • ${item.lines.size} ${if (item.lines.size == 1) "item" else "items"}${if (inv.poNumber.isNotBlank()) " • PO: ${inv.poNumber}" else ""}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              if (duePaise > 0L && inv.status != "CANCELLED") {
                Spacer(modifier = Modifier.height(2.dp))
                val isOverdue = inv.dueDateMs != null && inv.dueDateMs < System.currentTimeMillis()
                Text(
                  buildString {
                    append("Due: ${GstCalculator.formatInr(duePaise)}")
                    inv.dueDateMs?.let { append(" • ${dateFmt.format(Date(it))}") }
                    if (isOverdue) append(" (${strings.overdueBillsLabel})")
                  },
                  style = MaterialTheme.typography.labelSmall,
                  color = if (isOverdue) MaterialTheme.colorScheme.error else ledgerColors.pay,
                )
              }
            }
            Column(horizontalAlignment = Alignment.End) {
              Text(
                GstCalculator.formatInr(inv.grandTotalPaise),
                style = TabularMoneyMedium,
                maxLines = 1,
                softWrap = false,
              )
              Spacer(modifier = Modifier.height(4.dp))
              InvoiceStatusPill(inv.status)
            }
          }
        }
      }
    }
  }
  ExtendedFloatingActionButton(
    onClick = onCreateInvoice,
    icon = { Icon(Icons.Filled.Add, contentDescription = null) },
    text = { Text(strings.createBill) },
    containerColor = MaterialTheme.colorScheme.primary,
    contentColor = MaterialTheme.colorScheme.onPrimary,
    modifier = Modifier
      .align(Alignment.BottomEnd)
      .padding(end = 16.dp, bottom = contentPadding.calculateBottomPadding() + 16.dp)
      .testTag("create_invoice_fab"),
  )
  }

  selectedUnifiedPay?.let { pay ->
    AlertDialog(
      onDismissRequest = { selectedUnifiedPay = null },
      title = { Text(if (pay.direction == "IN") "Payment Receipt" else "Payment Out") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          if (pay.receiptNumber.isNotBlank()) Text("Receipt #: ${pay.receiptNumber}", style = MaterialTheme.typography.labelLarge)
          Text("Party: ${pay.partyName}", style = MaterialTheme.typography.bodyMedium)
          Text("Amount: ${GstCalculator.formatInr(pay.amountPaise)}", style = TabularMoneyMedium)
          Text("Mode: ${pay.paymentMode}${if (pay.paymentMode == "CHEQUE") " (${pay.chequeStatus})" else ""}", style = MaterialTheme.typography.bodySmall)
          Text("Date: ${dateFmt.format(Date(pay.paymentDateMs))}", style = MaterialTheme.typography.bodySmall)
          if (pay.referenceNo.isNotBlank()) Text("Ref #: ${pay.referenceNo}", style = MaterialTheme.typography.bodySmall)
        }
      },
      confirmButton = {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          if (business != null) {
            OutlinedButton(onClick = {
              val pEntity = parties.firstOrNull { it.id == pay.partyId }
              InvoicePdfGenerator.generateAndSharePaymentReceiptPdf(context, business, pay, pEntity)
            }) {
              Icon(Icons.Filled.PictureAsPdf, contentDescription = null)
              Spacer(modifier = Modifier.padding(horizontal = 2.dp))
              Text("Receipt")
            }
          }
          if (onOpenPartyDetail != null) {
            Button(onClick = {
              selectedUnifiedPay = null
              onOpenPartyDetail(pay.partyId)
            }) { Text("Open Party Ledger") }
          } else {
            TextButton(onClick = { selectedUnifiedPay = null }) { Text("Close") }
          }
        }
      },
      dismissButton = {
        if (onOpenPartyDetail != null) {
          TextButton(onClick = { selectedUnifiedPay = null }) { Text("Close") }
        }
      },
    )
  }

  if (showMergeChallansDialog && onMergeChallans != null) {
    val selectedIds = remember { mutableStateListOf<String>() }
    val firstPartyId = openChallans.firstOrNull { it.invoice.id in selectedIds }?.invoice?.partyId
    AlertDialog(
      onDismissRequest = { showMergeChallansDialog = false },
      title = { Text(strings.mergeChallansLabel) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text("Pick delivery challans for the same party to combine into one GST Tax Invoice:", style = MaterialTheme.typography.bodySmall)
          openChallans.forEach { ch ->
            val checked = ch.invoice.id in selectedIds
            val allowed = firstPartyId == null || firstPartyId == ch.invoice.partyId
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .minimumInteractiveComponentSize()
                  .clickable(enabled = allowed) {
                    if (checked) selectedIds.remove(ch.invoice.id)
                    else selectedIds.add(ch.invoice.id)
                  }
                  .padding(vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Checkbox(
                checked = checked,
                enabled = allowed,
                onCheckedChange = { on ->
                  if (on && allowed) selectedIds.add(ch.invoice.id) else selectedIds.remove(ch.invoice.id)
                },
                modifier = Modifier.testTag("merge_challan_cb_${ch.invoice.id}"),
              )
              Column(modifier = Modifier.weight(1f)) {
                Text("${ch.invoice.invoiceNumber} • ${ch.invoice.partyName}", style = MaterialTheme.typography.titleSmall)
                Text("${ch.lines.size} ${if (ch.lines.size == 1) "item" else "items"} • ${GstCalculator.formatInr(ch.invoice.grandTotalPaise)}", style = MaterialTheme.typography.bodySmall)
              }
            }
          }
        }
      },
      confirmButton = {
        Button(
          enabled = selectedIds.isNotEmpty(),
          onClick = {
            onMergeChallans(selectedIds.toList())
            showMergeChallansDialog = false
          },
          modifier = Modifier.testTag("confirm_merge_challans_btn"),
        ) { Text("Create Merged Invoice (${selectedIds.size})") }
      },
      dismissButton = { TextButton(onClick = { showMergeChallansDialog = false }) { Text("Cancel") } },
    )
  }
}
