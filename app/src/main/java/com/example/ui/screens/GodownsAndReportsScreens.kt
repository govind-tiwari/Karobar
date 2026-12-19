package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Warehouse
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.BankAccountEntity
import com.example.data.local.BusinessEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.GodownEntity
import com.example.data.local.InvoiceWithLines
import com.example.data.local.ItemEntity
import com.example.data.local.ItemGodownStockEntity
import com.example.data.local.PaymentEntity
import com.example.data.local.StockMovementEntity
import com.example.domain.GstCalculator
import com.example.domain.ReportsAndComplianceEngine
import com.example.pdf.InvoicePdfGenerator
import com.example.ui.PartyWithBalance
import com.example.ui.theme.LocalLedgerColors
import com.example.ui.theme.TabularMoneyLarge
import com.example.ui.theme.TabularMoneyMedium
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GodownsScreen(
  godowns: List<GodownEntity>,
  items: List<ItemEntity>,
  godownStocks: List<ItemGodownStockEntity>,
  movements: List<StockMovementEntity>,
  onBack: () -> Unit,
  onSaveGodown: (String, String) -> Unit,
  onTransferStock: (itemId: String, fromId: String, toId: String, qtyMilli: Long, remarks: String) -> Unit,
) {
  val dateFmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.ENGLISH) }
  var showAddGodown by remember { mutableStateOf(false) }
  var showTransfer by remember { mutableStateOf(false) }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("Godowns & Stock Log") },
        navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
      )
    },
    floatingActionButton = {
      FloatingActionButton(onClick = { showAddGodown = true }) { Icon(Icons.Filled.Add, contentDescription = "Add Godown") }
    },
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(
        top = innerPadding.calculateTopPadding() + 12.dp,
        bottom = innerPadding.calculateBottomPadding() + 88.dp,
        start = 16.dp,
        end = 16.dp,
      ),
      verticalArrangement = Arrangement.spacedBy(10.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      if (godowns.size >= 2 && items.isNotEmpty()) {
        item {
          Button(onClick = { showTransfer = true }, modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
            Icon(Icons.Filled.SwapHoriz, contentDescription = null)
            Spacer(modifier = Modifier.padding(4.dp))
            Text("Transfer Stock Between Godowns")
          }
        }
      }

      item {
        Text("Warehouses / Godowns (${godowns.size})", style = MaterialTheme.typography.titleMedium, modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth())
      }

      items(godowns, key = { it.id }) { g ->
        val gStocks = godownStocks.filter { it.godownId == g.id && it.qtyMilli > 0L }
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          shape = RoundedCornerShape(14.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Icon(Icons.Filled.Warehouse, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
              Text(g.name, style = MaterialTheme.typography.titleSmall)
              if (g.isDefault) Text("(Default)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
            if (g.address.isNotBlank()) Text(g.address, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("${gStocks.size} stocked SKUs", style = MaterialTheme.typography.labelSmall)
          }
        }
      }

      item {
        Text("Stock Movement Timeline (${movements.size})", style = MaterialTheme.typography.titleMedium, modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth())
      }

      items(movements.take(50), key = { it.id }) { m ->
        val itemName = items.firstOrNull { it.id == m.itemId }?.name ?: "Item"
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          shape = RoundedCornerShape(12.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
        ) {
          Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
              Text("$itemName • ${m.movementType}", style = MaterialTheme.typography.titleSmall)
              Text("${dateFmt.format(Date(m.occurredAtMs))} • ${m.remarks}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            val prefix = if (m.qtyDeltaMilli >= 0) "+" else ""
            Text("$prefix${GstCalculator.formatQty(m.qtyDeltaMilli)}", style = TabularMoneyMedium)
          }
        }
      }
    }
  }

  if (showAddGodown) {
    var name by remember { mutableStateOf("") }
    var addr by remember { mutableStateOf("") }
    ModalBottomSheet(onDismissRequest = { showAddGodown = false }) {
      Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Add Godown / Warehouse", style = MaterialTheme.typography.titleLarge)
        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Godown Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = addr, onValueChange = { addr = it }, label = { Text("Address / Location") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Button(
          onClick = {
            if (name.isNotBlank()) {
              onSaveGodown(name, addr)
              showAddGodown = false
            }
          },
          modifier = Modifier.fillMaxWidth(),
        ) { Text("Save Godown") }
        Spacer(modifier = Modifier.height(12.dp))
      }
    }
  }

  if (showTransfer && godowns.size >= 2 && items.isNotEmpty()) {
    var itemId by remember { mutableStateOf(items.first().id) }
    var fromId by remember { mutableStateOf(godowns.first().id) }
    var toId by remember { mutableStateOf(godowns[1].id) }
    var qtyStr by remember { mutableStateOf("1") }
    var remarks by remember { mutableStateOf("") }
    ModalBottomSheet(onDismissRequest = { showTransfer = false }) {
      Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Transfer Stock", style = MaterialTheme.typography.titleLarge)
        Text("Item", style = MaterialTheme.typography.labelMedium)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items.filter { it.itemType == "PRODUCT" }.forEach { it ->
            FilterChip(selected = itemId == it.id, onClick = { itemId = it.id }, label = { Text(it.name) })
          }
        }
        Text("From Godown", style = MaterialTheme.typography.labelMedium)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          godowns.forEach { g -> FilterChip(selected = fromId == g.id, onClick = { fromId = g.id }, label = { Text(g.name) }) }
        }
        Text("To Godown", style = MaterialTheme.typography.labelMedium)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          godowns.filter { it.id != fromId }.forEach { g -> FilterChip(selected = toId == g.id, onClick = { toId = g.id }, label = { Text(g.name) }) }
        }
        OutlinedTextField(value = qtyStr, onValueChange = { qtyStr = it }, label = { Text("Quantity *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = remarks, onValueChange = { remarks = it }, label = { Text("Remarks") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Button(
          onClick = {
            onTransferStock(itemId, fromId, toId, GstCalculator.parseQtyToMilli(qtyStr), remarks)
            showTransfer = false
          },
          modifier = Modifier.fillMaxWidth(),
        ) { Text("Confirm Transfer") }
        Spacer(modifier = Modifier.height(12.dp))
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
  business: BusinessEntity,
  parties: List<PartyWithBalance>,
  items: List<ItemEntity>,
  invoices: List<InvoiceWithLines>,
  payments: List<PaymentEntity>,
  expenses: List<ExpenseEntity>,
  bankAccounts: List<BankAccountEntity>,
  onBack: () -> Unit,
  onShowMessage: (String) -> Unit,
) {
  val context = LocalContext.current
  val ledgerColors = LocalLedgerColors.current
  var selectedTab by remember { mutableIntStateOf(0) }
  val tabs = listOf("P&L", "Balance Sheet", "GST & Tally", "Daybook", "Stock")

  val itemsById = remember(items) { items.associateBy { it.id } }
  val pnl = remember(invoices, expenses, itemsById) { ReportsAndComplianceEngine.computeProfitAndLoss(invoices, expenses, itemsById) }
  val billProfit = remember(invoices, itemsById) { ReportsAndComplianceEngine.computeBillWiseProfit(invoices, itemsById) }
  val balSheet = remember(bankAccounts, parties, items) {
    ReportsAndComplianceEngine.computeBalanceSheet(bankAccounts, parties.map { it.balancePaise }, items)
  }
  val gstr1 = remember(invoices) { ReportsAndComplianceEngine.computeGstrSummary(invoices, forSales = true) }
  val gstr2 = remember(invoices) { ReportsAndComplianceEngine.computeGstrSummary(invoices, forSales = false) }
  val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH) }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("Reports & GST Exports") },
        navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
      )
    }
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(
        top = innerPadding.calculateTopPadding() + 8.dp,
        bottom = innerPadding.calculateBottomPadding() + 24.dp,
        start = 16.dp,
        end = 16.dp,
      ),
      verticalArrangement = Arrangement.spacedBy(12.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      item {
        Row(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          tabs.forEachIndexed { i, title ->
            FilterChip(selected = selectedTab == i, onClick = { selectedTab = i }, label = { Text(title) })
          }
        }
      }

      when (selectedTab) {
        0 -> {
          item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
              Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Profit & Loss Summary", style = MaterialTheme.typography.titleMedium)
                ReportRow("Gross Sales (Taxable)", GstCalculator.formatInr(pnl.grossSalesPaise))
                ReportRow("Less: Credit Notes / Returns", GstCalculator.formatInr(pnl.salesReturnPaise))
                ReportRow("Net Sales", GstCalculator.formatInr(pnl.netSalesPaise), bold = true)
                ReportRow("Est. Cost of Goods Sold", GstCalculator.formatInr(pnl.estimatedCogsPaise))
                ReportRow("Gross Profit", GstCalculator.formatInr(pnl.grossProfitPaise), bold = true)
                ReportRow("Less: Business Expenses", GstCalculator.formatInr(pnl.totalExpensesPaise))
                HorizontalDivider()
                ReportRow(
                  "Net Profit / Loss",
                  GstCalculator.formatInr(pnl.netProfitPaise, includeSign = true),
                  bold = true,
                )
              }
            }
          }
          item { Text("Bill-Wise Profit (${billProfit.size})", style = MaterialTheme.typography.titleMedium, modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) }
          items(billProfit.take(30), key = { it.invoiceId }) { row ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
              Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                  Text("${row.invoiceNumber} • ${row.partyName}", style = MaterialTheme.typography.titleSmall)
                  Text("Sale: ${GstCalculator.formatInr(row.saleTaxablePaise)} • Cost: ${GstCalculator.formatInr(row.costPaise)}", style = MaterialTheme.typography.bodySmall)
                }
                Text(
                  GstCalculator.formatInr(row.profitPaise, includeSign = true),
                  style = TabularMoneyMedium,
                  color = if (row.profitPaise >= 0L) ledgerColors.collect else ledgerColors.pay,
                )
              }
            }
          }
        }
        1 -> {
          item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
              Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Balance Sheet Snapshot", style = MaterialTheme.typography.titleMedium)
                ReportRow("Cash & Bank Balances", GstCalculator.formatInr(balSheet.cashAndBankPaise))
                ReportRow("Accounts Receivable", GstCalculator.formatInr(balSheet.receivablesPaise))
                ReportRow("Closing Stock Value", GstCalculator.formatInr(balSheet.closingStockCostPaise))
                HorizontalDivider()
                ReportRow("Total Current Assets", GstCalculator.formatInr(balSheet.totalAssetsPaise), bold = true)
                ReportRow("Accounts Payable", GstCalculator.formatInr(balSheet.payablesPaise))
                HorizontalDivider()
                ReportRow("Net Working Capital", GstCalculator.formatInr(balSheet.netWorthEstimatePaise, includeSign = true), bold = true)
              }
            }
          }
        }
        2 -> {
          item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
              Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("GSTR-1 (Outward Supplies)", style = MaterialTheme.typography.titleMedium)
                ReportRow("B2B / B2C / Credit Notes", "${gstr1.b2bCount} / ${gstr1.b2cCount} / ${gstr1.cdnCount}")
                ReportRow("Taxable Value", GstCalculator.formatInr(gstr1.totalTaxablePaise))
                ReportRow("CGST + SGST + IGST", "${GstCalculator.formatInr(gstr1.cgstPaise)} + ${GstCalculator.formatInr(gstr1.sgstPaise)} + ${GstCalculator.formatInr(gstr1.igstPaise)}")
                HorizontalDivider()
                Text("GSTR-2 (Inward Purchases)", style = MaterialTheme.typography.titleMedium)
                ReportRow("Taxable Purchase", GstCalculator.formatInr(gstr2.totalTaxablePaise))
                ReportRow("Input Tax Credit (GST)", GstCalculator.formatInr(gstr2.cgstPaise + gstr2.sgstPaise + gstr2.igstPaise))
                HorizontalDivider()
                Text("GSTR-3B Net Liability Est.", style = MaterialTheme.typography.titleSmall)
                val outTax = gstr1.cgstPaise + gstr1.sgstPaise + gstr1.igstPaise
                val inTax = gstr2.cgstPaise + gstr2.sgstPaise + gstr2.igstPaise
                ReportRow("Net Tax Payable (Out - ITC)", GstCalculator.formatInr((outTax - inTax).coerceAtLeast(0L)), bold = true)
              }
            }
          }
          item {
            Column(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Button(
                onClick = {
                  val cal = Calendar.getInstance()
                  val fp = "${(cal.get(Calendar.MONTH) + 1).toString().padStart(2, '0')}${cal.get(Calendar.YEAR)}"
                  val json = ReportsAndComplianceEngine.buildGstr1Json(business, invoices, fp)
                  InvoicePdfGenerator.shareExportFile(context, "GSTR1_$fp.json", "application/json", json, "Export GSTR-1 JSON")
                    .onFailure { onShowMessage("Export failed: ${it.message}") }
                },
                modifier = Modifier.fillMaxWidth(),
              ) {
                Icon(Icons.Filled.Download, contentDescription = null)
                Spacer(modifier = Modifier.padding(4.dp))
                Text("Export GSTR-1 JSON (GST Portal)")
              }
              OutlinedButton(
                onClick = {
                  val xml = ReportsAndComplianceEngine.buildTallyXml(business, invoices)
                  InvoicePdfGenerator.shareExportFile(context, "tally_vouchers.xml", "application/xml", xml, "Export Tally XML")
                    .onFailure { onShowMessage("Export failed: ${it.message}") }
                },
                modifier = Modifier.fillMaxWidth(),
              ) { Text("Export Tally XML") }
              OutlinedButton(
                onClick = {
                  val csv = ReportsAndComplianceEngine.buildVouchersCsv(invoices)
                  InvoicePdfGenerator.shareExportFile(context, "vouchers_report.csv", "text/csv", csv, "Export Vouchers CSV")
                    .onFailure { onShowMessage("Export failed: ${it.message}") }
                },
                modifier = Modifier.fillMaxWidth(),
              ) { Text("Export Vouchers CSV") }
            }
          }
        }
        3 -> {
          item { Text("Daybook (${invoices.size} bills, ${payments.size} payments, ${expenses.size} expenses)", style = MaterialTheme.typography.titleMedium, modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) }
          items(invoices.take(35), key = { it.invoice.id }) { iw ->
            val i = iw.invoice
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
              Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                  Text("${i.invoiceNumber} • ${i.voucherType}", style = MaterialTheme.typography.titleSmall)
                  Text("${i.partyName} • ${dateFmt.format(Date(i.invoiceDateMs))}", style = MaterialTheme.typography.bodySmall)
                }
                Text(GstCalculator.formatInr(i.grandTotalPaise), style = TabularMoneyMedium)
              }
            }
          }
        }
        4 -> {
          item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
              Column(modifier = Modifier.padding(16.dp)) {
                Text("Total Stock Valuation (Cost)", style = MaterialTheme.typography.labelMedium)
                Text(GstCalculator.formatInr(balSheet.closingStockCostPaise), style = TabularMoneyLarge, color = MaterialTheme.colorScheme.primary)
              }
            }
          }
          items(items.filter { it.itemType == "PRODUCT" }, key = { it.id }) { item ->
            val unitVal = if (item.purchasePricePaise > 0L) item.purchasePricePaise else item.salePricePaise
            val totalVal = (item.stockQtyMilli * unitVal) / 1000L
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
              Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                  Text(item.name, style = MaterialTheme.typography.titleSmall)
                  Text("Qty: ${GstCalculator.formatQty(item.stockQtyMilli)} ${item.unit} • Rate: ${GstCalculator.formatInr(unitVal)}", style = MaterialTheme.typography.bodySmall)
                }
                Text(GstCalculator.formatInr(totalVal), style = TabularMoneyMedium)
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun ReportRow(label: String, value: String, bold: Boolean = false) {
  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
    Text(label, style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium)
    Text(value, style = if (bold) TabularMoneyMedium else MaterialTheme.typography.bodyMedium)
  }
}
