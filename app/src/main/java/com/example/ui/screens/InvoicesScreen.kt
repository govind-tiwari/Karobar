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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.InvoiceWithLines
import com.example.domain.GstCalculator
import com.example.domain.VoucherType
import com.example.ui.AppLocalization
import com.example.ui.AppStrings
import com.example.ui.components.EmptyLedgerCard
import com.example.ui.components.InvoiceStatusPill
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
) {
  val ledgerColors = LocalLedgerColors.current
  val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH) }
  var query by remember { mutableStateOf("") }
  var statusFilter by remember { mutableStateOf("ALL") }
  var typeFilter by remember { mutableStateOf("ALL") }

  val filtered =
    remember(invoices, query, statusFilter, typeFilter) {
      invoices.filter { item ->
        val inv = item.invoice
        val matchesQuery =
          query.isBlank() ||
            inv.partyName.contains(query, ignoreCase = true) ||
            inv.invoiceNumber.contains(query, ignoreCase = true)
        val matchesStatus = statusFilter == "ALL" || inv.status == statusFilter
        val matchesType = typeFilter == "ALL" || inv.voucherType == typeFilter
        matchesQuery && matchesStatus && matchesType
      }
    }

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
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(strings.billsTitle, style = MaterialTheme.typography.headlineSmall)
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconButton(onClick = onOpenRecycleBin) {
              Icon(Icons.Filled.DeleteSweep, contentDescription = strings.recycleBin)
            }
            FloatingActionButton(
              onClick = onCreateInvoice,
              containerColor = MaterialTheme.colorScheme.primary,
              modifier = Modifier.testTag("create_invoice_fab"),
            ) {
              Icon(Icons.Filled.Add, contentDescription = strings.createBill)
            }
          }
        }

        OutlinedTextField(
          value = query,
          onValueChange = { query = it },
          placeholder = { Text(strings.searchBillsHint) },
          leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
          singleLine = true,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().testTag("search_invoices_input"),
        )

        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          FilterChip(
            selected = typeFilter == "ALL",
            onClick = { typeFilter = "ALL" },
            label = { Text(strings.allLabel) },
          )
          VoucherType.entries.forEach { vt ->
            FilterChip(
              selected = typeFilter == vt.code,
              onClick = { typeFilter = vt.code },
              label = { Text(vt.shortLabel) },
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
            FilterChip(
              selected = statusFilter == status,
              onClick = { statusFilter = status },
              label = { Text(label) },
            )
          }
        }
      }
    }

    if (filtered.isEmpty()) {
      item {
        EmptyLedgerCard(
          title = if (invoices.isEmpty()) strings.noBillsYet else "No matching invoices",
          subtitle = "Create GST or Non-GST bills with instant CGST/SGST or IGST calculation and PDF export.",
          actionLabel = strings.createBill,
          onAction = onCreateInvoice,
          modifier = Modifier.widthIn(max = 720.dp),
        )
      }
    } else {
      items(filtered, key = { it.invoice.id }) { item ->
        val inv = item.invoice
        val duePaise = (inv.grandTotalPaise - inv.paidPaise).coerceAtLeast(0L)
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          shape = RoundedCornerShape(16.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier =
            Modifier.widthIn(max = 720.dp)
              .fillMaxWidth()
              .clickable { onOpenInvoice(inv.id) }
              .testTag("invoice_row_${inv.invoiceNumber}"),
        ) {
          Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(inv.partyName, style = MaterialTheme.typography.titleMedium)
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
                "${inv.invoiceNumber} • ${dateFmt.format(Date(inv.invoiceDateMs))} • ${item.lines.size} item(s)${if (inv.poNumber.isNotBlank()) " • PO: ${inv.poNumber}" else ""}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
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
              )
              Spacer(modifier = Modifier.height(4.dp))
              InvoiceStatusPill(inv.status)
            }
          }
        }
      }
    }
  }
}
