package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TableView
import androidx.compose.material.icons.filled.Warehouse
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.components.FlobizSectionCard
import com.example.ui.components.LedgerAmountText
import com.example.ui.components.LedgerMetricCardRow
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
import com.example.domain.StaffRole
import com.example.domain.XlsxSheet
import com.example.domain.XlsxWorkbookWriter
import com.example.pdf.InvoicePdfGenerator
import com.example.ui.AppLocalization
import com.example.ui.AppStrings
import com.example.ui.PartyWithBalance
import com.example.ui.theme.LocalLedgerColors
import com.example.ui.theme.TabularMoneyLarge
import com.example.ui.theme.TabularMoneyMedium
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

internal enum class ReportDateRangePreset {
  ALL,
  TODAY,
  YESTERDAY,
  LAST_7_DAYS,
  THIS_MONTH,
  LAST_MONTH,
  THIS_QUARTER,
  THIS_FY,
  LAST_FY,
  CUSTOM,
}

internal fun resolveReportDateBounds(
  preset: ReportDateRangePreset,
  customStartMs: Long?,
  customEndMs: Long?,
): Pair<Long?, Long?> {
  val now = Calendar.getInstance()
  return when (preset) {
    ReportDateRangePreset.ALL -> null to null
    ReportDateRangePreset.TODAY -> {
      val s = (now.clone() as Calendar).apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
      }
      val e = (s.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, 1); add(Calendar.MILLISECOND, -1) }
      s.timeInMillis to e.timeInMillis
    }
    ReportDateRangePreset.YESTERDAY -> {
      val s = (now.clone() as Calendar).apply {
        add(Calendar.DAY_OF_MONTH, -1)
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
      }
      val e = (s.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, 1); add(Calendar.MILLISECOND, -1) }
      s.timeInMillis to e.timeInMillis
    }
    ReportDateRangePreset.LAST_7_DAYS -> {
      val e = (now.clone() as Calendar).apply {
        set(Calendar.HOUR_OF_DAY, 23); set(Calendar.MINUTE, 59); set(Calendar.SECOND, 59); set(Calendar.MILLISECOND, 999)
      }
      val s = (now.clone() as Calendar).apply {
        add(Calendar.DAY_OF_MONTH, -6)
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
      }
      s.timeInMillis to e.timeInMillis
    }
    ReportDateRangePreset.THIS_MONTH -> {
      val s = (now.clone() as Calendar).apply {
        set(Calendar.DAY_OF_MONTH, 1); set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
      }
      val e = (s.clone() as Calendar).apply { add(Calendar.MONTH, 1); add(Calendar.MILLISECOND, -1) }
      s.timeInMillis to e.timeInMillis
    }
    ReportDateRangePreset.LAST_MONTH -> {
      val s = (now.clone() as Calendar).apply {
        add(Calendar.MONTH, -1); set(Calendar.DAY_OF_MONTH, 1); set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
      }
      val e = (s.clone() as Calendar).apply { add(Calendar.MONTH, 1); add(Calendar.MILLISECOND, -1) }
      s.timeInMillis to e.timeInMillis
    }
    ReportDateRangePreset.THIS_QUARTER -> {
      val curMonth = now.get(Calendar.MONTH)
      val qStartMonth = (curMonth / 3) * 3
      val s = (now.clone() as Calendar).apply {
        set(Calendar.MONTH, qStartMonth); set(Calendar.DAY_OF_MONTH, 1); set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
      }
      val e = (s.clone() as Calendar).apply { add(Calendar.MONTH, 3); add(Calendar.MILLISECOND, -1) }
      s.timeInMillis to e.timeInMillis
    }
    ReportDateRangePreset.THIS_FY -> {
      val curY = now.get(Calendar.YEAR)
      val fyStartYear = if (now.get(Calendar.MONTH) >= Calendar.APRIL) curY else curY - 1
      val s = Calendar.getInstance().apply {
        set(fyStartYear, Calendar.APRIL, 1, 0, 0, 0)
        set(Calendar.MILLISECOND, 0)
      }
      val e = (s.clone() as Calendar).apply { add(Calendar.YEAR, 1); add(Calendar.MILLISECOND, -1) }
      s.timeInMillis to e.timeInMillis
    }
    ReportDateRangePreset.LAST_FY -> {
      val curY = now.get(Calendar.YEAR)
      val fyStartYear = (if (now.get(Calendar.MONTH) >= Calendar.APRIL) curY else curY - 1) - 1
      val s = Calendar.getInstance().apply {
        set(fyStartYear, Calendar.APRIL, 1, 0, 0, 0)
        set(Calendar.MILLISECOND, 0)
      }
      val e = (s.clone() as Calendar).apply { add(Calendar.YEAR, 1); add(Calendar.MILLISECOND, -1) }
      s.timeInMillis to e.timeInMillis
    }
    ReportDateRangePreset.CUSTOM -> {
      val start = customStartMs
      val end = customEndMs?.let { it + 86_399_999L }
      start to end
    }
  }
}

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
  business: BusinessEntity? = null,
  onBulkTransferStock: ((transfers: List<Pair<String, Long>>, fromId: String, toId: String, remarks: String) -> Unit)? = null,
  onUpdateGodown: ((GodownEntity, String, String) -> Unit)? = null,
  onDeleteGodown: ((GodownEntity) -> Unit)? = null,
  strings: AppStrings = AppLocalization.forLang("en"),
) {
  val context = LocalContext.current
  val dateFmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.ENGLISH) }
  var showAddGodown by remember { mutableStateOf(false) }
  var editingGodown by remember { mutableStateOf<GodownEntity?>(null) }
  var deletingGodown by remember { mutableStateOf<GodownEntity?>(null) }
  var showTransfer by remember { mutableStateOf(false) }
  var showBulkTransfer by remember { mutableStateOf(false) }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text(strings.godowns) },
        navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.backLabel) } },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
      )
    },
    floatingActionButton = {
      FloatingActionButton(onClick = { showAddGodown = true }, modifier = Modifier.testTag("add_godown_fab")) {
        Icon(Icons.Filled.Add, contentDescription = strings.addGodown)
      }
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
          Row(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { showTransfer = true }, modifier = Modifier.weight(1f)) {
              Icon(Icons.Filled.SwapHoriz, contentDescription = null)
              Spacer(modifier = Modifier.padding(4.dp))
              Text(strings.transferStock)
            }
            if (onBulkTransferStock != null) {
              OutlinedButton(
                onClick = { showBulkTransfer = true },
                modifier = Modifier.weight(1f).testTag("bulk_godown_transfer_btn"),
              ) {
                Text("Bulk Transfer & Slip")
              }
            }
          }
        }
      }

      item {
        Text("${strings.godowns} (${godowns.size})", style = MaterialTheme.typography.titleMedium, modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth())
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
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                Icon(Icons.Filled.Warehouse, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(g.name, style = MaterialTheme.typography.titleSmall)
                if (g.isDefault) Text("(Default)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
              }
              Row {
                if (onUpdateGodown != null) {
                  IconButton(onClick = { editingGodown = g }) {
                    Icon(Icons.Filled.Edit, contentDescription = "Edit Godown")
                  }
                }
                if (onDeleteGodown != null && !g.isDefault && godowns.size > 1) {
                  IconButton(onClick = { deletingGodown = g }) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete Godown")
                  }
                }
              }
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
          Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
              Text("$itemName • ${m.movementType}", style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
              Text("${dateFmt.format(Date(m.occurredAtMs))} • ${m.remarks}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            val prefix = if (m.qtyDeltaMilli >= 0) "+" else ""
            Text("$prefix${GstCalculator.formatQty(m.qtyDeltaMilli)}", style = TabularMoneyMedium, maxLines = 1, softWrap = false)
          }
        }
      }
    }
  }

  if (showAddGodown || editingGodown != null) {
    val target = editingGodown
    var name by remember(target) { mutableStateOf(target?.name ?: "") }
    var addr by remember(target) { mutableStateOf(target?.address ?: "") }
    ModalBottomSheet(onDismissRequest = { showAddGodown = false; editingGodown = null }) {
      Column(
        modifier = Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(if (target == null) strings.addGodown else "Edit Godown", style = MaterialTheme.typography.titleLarge)
        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Godown Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = addr, onValueChange = { addr = it }, label = { Text("Address / Location") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Button(
          onClick = {
            if (name.isNotBlank()) {
              if (target != null && onUpdateGodown != null) {
                onUpdateGodown(target, name, addr)
              } else {
                onSaveGodown(name, addr)
              }
              showAddGodown = false
              editingGodown = null
            }
          },
          modifier = Modifier.fillMaxWidth(),
        ) { Text(strings.saveLabel) }
        Spacer(modifier = Modifier.height(12.dp))
      }
    }
  }

  deletingGodown?.let { g ->
    AlertDialog(
      onDismissRequest = { deletingGodown = null },
      title = { Text("Delete Warehouse?") },
      text = { Text("Remove godown \"${g.name}\"? Existing stock movements remain in audit history.") },
      confirmButton = {
        Button(onClick = {
          onDeleteGodown?.invoke(g)
          deletingGodown = null
        }) { Text(strings.deleteLabel) }
      },
      dismissButton = { TextButton(onClick = { deletingGodown = null }) { Text(strings.cancelLabel) } },
    )
  }

  if (showTransfer && godowns.size >= 2 && items.isNotEmpty()) {
    var itemId by remember { mutableStateOf(items.first().id) }
    var fromId by remember { mutableStateOf(godowns.first().id) }
    var toId by remember { mutableStateOf(godowns[1].id) }
    var qtyStr by remember { mutableStateOf("1") }
    var remarks by remember { mutableStateOf("") }
    ModalBottomSheet(onDismissRequest = { showTransfer = false }) {
      Column(
        modifier = Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(strings.transferStock, style = MaterialTheme.typography.titleLarge)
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
        ) { Text(strings.saveLabel) }
        Spacer(modifier = Modifier.height(12.dp))
      }
    }
  }

  if (showBulkTransfer && onBulkTransferStock != null && godowns.size >= 2) {
    var fromId by remember { mutableStateOf(godowns.first().id) }
    var toId by remember { mutableStateOf(godowns[1].id) }
    var remarks by remember { mutableStateOf("Warehouse Replenishment") }
    val qtyMap = remember { androidx.compose.runtime.mutableStateMapOf<String, String>() }
    val productItems = remember(items) { items.filter { it.itemType == "PRODUCT" && !it.deleted } }
    ModalBottomSheet(onDismissRequest = { showBulkTransfer = false }) {
      Column(
        modifier = Modifier.fillMaxWidth().navigationBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text("Bulk Godown Transfer & Slip", style = MaterialTheme.typography.titleLarge)
        Text("From Godown", style = MaterialTheme.typography.labelMedium)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          godowns.forEach { g -> FilterChip(selected = fromId == g.id, onClick = { fromId = g.id }, label = { Text(g.name) }) }
        }
        Text("To Godown", style = MaterialTheme.typography.labelMedium)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          godowns.filter { it.id != fromId }.forEach { g -> FilterChip(selected = toId == g.id, onClick = { toId = g.id }, label = { Text(g.name) }) }
        }
        OutlinedTextField(value = remarks, onValueChange = { remarks = it }, label = { Text("Transfer Remarks") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        productItems.take(15).forEach { prod ->
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(prod.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            OutlinedTextField(
              value = qtyMap[prod.id] ?: "",
              onValueChange = { qtyMap[prod.id] = it },
              placeholder = { Text("0") },
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
              singleLine = true,
              modifier = Modifier.width(88.dp),
            )
          }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Button(
            onClick = {
              val pairs = qtyMap.entries.mapNotNull { (id, s) ->
                val q = GstCalculator.parseQtyToMilli(s)
                if (q > 0L) id to q else null
              }
              if (pairs.isNotEmpty()) {
                onBulkTransferStock(pairs, fromId, toId, remarks)
                showBulkTransfer = false
              }
            },
            modifier = Modifier.weight(1f),
          ) { Text("Transfer All") }
          if (business != null) {
            OutlinedButton(
              onClick = {
                val slipRows = qtyMap.entries.mapNotNull { (id, s) ->
                  val q = GstCalculator.parseQtyToMilli(s)
                  if (q > 0L) {
                    val nm = productItems.firstOrNull { it.id == id }?.name ?: "Item"
                    Triple(nm, GstCalculator.formatQty(q), remarks)
                  } else null
                }
                if (slipRows.isNotEmpty()) {
                  val fromName = godowns.firstOrNull { it.id == fromId }?.name ?: "Source"
                  val toName = godowns.firstOrNull { it.id == toId }?.name ?: "Destination"
                  InvoicePdfGenerator.generateAndShareTransferSlipPdf(context, business, fromName, toName, slipRows)
                }
              },
              modifier = Modifier.weight(1f),
            ) { Text("Share Slip PDF") }
          }
        }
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
  staffMembers: List<com.example.data.local.StaffMemberEntity> = emptyList(),
  cashTxns: List<com.example.data.local.CashBankTxnEntity> = emptyList(),
  strings: AppStrings = AppLocalization.forLang("en"),
  staffRole: StaffRole = StaffRole.ADMIN,
  entitlement: com.example.domain.EntitlementState = com.example.domain.EntitlementState(billingEnforcementEnabled = false),
  onRequestUpgrade: ((com.example.domain.GatedFeature) -> Unit)? = null,
  itemBatches: List<com.example.data.local.ItemBatchEntity> = emptyList(),
) {
  val context = LocalContext.current
  val ledgerColors = LocalLedgerColors.current
  var selectedTab by remember(staffRole) { mutableIntStateOf(if (staffRole.canViewFinancialReports) 0 else 2) }
  var gstr2bCsvInput by remember { mutableStateOf("") }
  val gstr2bCsvPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
      if (uri != null) {
        runCatching {
          context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
        }.onSuccess { text ->
          if (text.isNotBlank()) gstr2bCsvInput = text
        }.onFailure { onShowMessage("Unable to read CSV: ${it.message}") }
      }
    }
  val tabs = listOf(
    strings.profitAndLossTab,
    strings.balanceSheetTab,
    strings.gstAndTallyTab,
    strings.hsnAnd3bTab,
    strings.partyAgeingTab,
    strings.itemProfitTab,
    strings.expensesItcTab,
    strings.tdsTcsTab,
    strings.trialBalanceTab,
    strings.daybookTab,
    strings.stockTab,
    "Party by Item",
    "Item by Party",
    "Rate List",
    "Batch & Expiry",
    "Purchases",
    "Margins %",
    strings.lowStockLabel,
    "Valuation",
    strings.cashFlowTab,
    strings.gstr2bMatchLabel,
  )
  val restrictedFinanceTabs = setOf(0, 1, 5, 8, 16, 19)

  var datePreset by remember { mutableStateOf(ReportDateRangePreset.ALL) }
  var customStartMs by remember { mutableStateOf<Long?>(null) }
  var customEndMs by remember { mutableStateOf<Long?>(null) }
  var showCustomDateDialog by remember { mutableStateOf(false) }
  var staffFilterId by remember { mutableStateOf("ALL") }
  val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH) }

  val (rangeStartMs, rangeEndMs) =
    remember(datePreset, customStartMs, customEndMs) {
      resolveReportDateBounds(datePreset, customStartMs, customEndMs)
    }

  val filteredInvoices =
    remember(invoices, rangeStartMs, rangeEndMs, staffFilterId) {
      invoices.filter { iw ->
        val dt = iw.invoice.invoiceDateMs
        val dateOk = (rangeStartMs == null || dt >= rangeStartMs) && (rangeEndMs == null || dt <= rangeEndMs)
        val staffOk = staffFilterId == "ALL" || iw.invoice.createdByStaffId == staffFilterId
        dateOk && staffOk
      }
    }
  val filteredPayments =
    remember(payments, rangeStartMs, rangeEndMs) {
      payments.filter { p ->
        val dt = p.paymentDateMs
        (rangeStartMs == null || dt >= rangeStartMs) && (rangeEndMs == null || dt <= rangeEndMs)
      }
    }
  val filteredExpenses =
    remember(expenses, rangeStartMs, rangeEndMs) {
      expenses.filter { e ->
        val dt = e.expenseDateMs
        (rangeStartMs == null || dt >= rangeStartMs) && (rangeEndMs == null || dt <= rangeEndMs)
      }
    }

  val itemsById = remember(items) { items.associateBy { it.id } }
  val pnl = remember(filteredInvoices, filteredExpenses, itemsById) { ReportsAndComplianceEngine.computeProfitAndLoss(filteredInvoices, filteredExpenses, itemsById) }
  val billProfit = remember(filteredInvoices, itemsById) { ReportsAndComplianceEngine.computeBillWiseProfit(filteredInvoices, itemsById) }
  val balSheet = remember(bankAccounts, parties, items) {
    ReportsAndComplianceEngine.computeBalanceSheet(bankAccounts, parties.map { it.balancePaise }, items)
  }
  val gstr1 = remember(filteredInvoices) { ReportsAndComplianceEngine.computeGstrSummary(filteredInvoices, forSales = true) }
  val gstr2 = remember(filteredInvoices) { ReportsAndComplianceEngine.computeGstrSummary(filteredInvoices, forSales = false) }
  val gstr3b = remember(business, filteredInvoices, filteredExpenses) { ReportsAndComplianceEngine.computeGstr3bSummary(business, filteredInvoices, filteredExpenses) }
  val hsnRows = remember(filteredInvoices) { ReportsAndComplianceEngine.computeHsnSummary(filteredInvoices) }
  val ageingRows = remember(parties, filteredInvoices) { ReportsAndComplianceEngine.computePartyAgeing(parties.map { it.party }, filteredInvoices) }
  val itemProfitRows = remember(filteredInvoices, itemsById) { ReportsAndComplianceEngine.computeItemProfitability(filteredInvoices, itemsById) }
  val tdsTcsSummary = remember(filteredInvoices, filteredPayments) { ReportsAndComplianceEngine.computeTdsTcsSummary(filteredInvoices, filteredPayments) }
  val trialBalanceRows = remember(bankAccounts, parties, items, filteredInvoices, filteredExpenses) {
    ReportsAndComplianceEngine.computeTrialBalance(bankAccounts, parties.map { it.balancePaise }, items, filteredInvoices, filteredExpenses)
  }
  val partyByItemRows = remember(filteredInvoices) { ReportsAndComplianceEngine.computePartyReportByItem(filteredInvoices) }
  val itemByPartyRows = remember(filteredInvoices) { ReportsAndComplianceEngine.computeItemReportByParty(filteredInvoices) }
  val rateListRows = remember(items) { ReportsAndComplianceEngine.computeRateList(items) }
  val batchExpiryRows = remember(items, itemBatches) {
    ReportsAndComplianceEngine.computeBatchExpiryReport(items, batches = itemBatches)
  }
  val purchaseRegRows = remember(filteredInvoices) { ReportsAndComplianceEngine.computePurchaseRegister(filteredInvoices) }
  val billMarginRows = remember(filteredInvoices, itemsById) { ReportsAndComplianceEngine.computeBillMarginReport(filteredInvoices, itemsById) }
  val lowStockItems = remember(items) {
    items.filter { !it.deleted && it.itemType == "PRODUCT" && it.stockQtyMilli <= it.lowStockAlertMilli }.sortedBy { it.stockQtyMilli }
  }
  val stockValRows = remember(items, filteredInvoices) { ReportsAndComplianceEngine.computeStockValuationSummary(items, filteredInvoices) }
  val cashFlowRows = remember(filteredPayments, filteredExpenses, cashTxns) {
    ReportsAndComplianceEngine.computeCashFlowReport(filteredPayments, filteredExpenses, cashTxns)
  }
  val gstr2bRows = remember(gstr2bCsvInput, filteredInvoices) {
    if (gstr2bCsvInput.isBlank()) emptyList()
    else ReportsAndComplianceEngine.reconcileGstr2bCsv(gstr2bCsvInput, filteredInvoices)
  }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text(strings.reports) },
        navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
        actions = {
          IconButton(
            onClick = {
              if (!com.example.domain.FeatureGate.isAllowed(com.example.domain.GatedFeature.CA_EXPORT_PACK, entitlement)) {
                onRequestUpgrade?.invoke(com.example.domain.GatedFeature.CA_EXPORT_PACK)
                return@IconButton
              }
              val sheets =
                listOf(
                  XlsxSheet(
                    name = "Profit & Loss",
                    headers = listOf("Metric", "Amount (INR)"),
                    rows = listOf(
                      listOf("Gross Sales", GstCalculator.paiseToPlainRupees(pnl.grossSalesPaise)),
                      listOf("Credit Notes", GstCalculator.paiseToPlainRupees(pnl.salesReturnPaise)),
                      listOf("Net Sales", GstCalculator.paiseToPlainRupees(pnl.netSalesPaise)),
                      listOf("COGS", GstCalculator.paiseToPlainRupees(pnl.estimatedCogsPaise)),
                      listOf("Gross Profit", GstCalculator.paiseToPlainRupees(pnl.grossProfitPaise)),
                      listOf("Expenses", GstCalculator.paiseToPlainRupees(pnl.totalExpensesPaise)),
                      listOf("Net Profit", GstCalculator.paiseToPlainRupees(pnl.netProfitPaise)),
                    ),
                  ),
                  XlsxSheet(
                    name = "Vouchers",
                    headers = listOf("Number", "Type", "Date", "Party", "Taxable", "GST", "Total", "Status"),
                    rows = filteredInvoices.map { iw ->
                      val inv = iw.invoice
                      listOf(
                        inv.invoiceNumber,
                        inv.voucherType,
                        dateFmt.format(Date(inv.invoiceDateMs)),
                        inv.partyName,
                        GstCalculator.paiseToPlainRupees(inv.subtotalPaise),
                        GstCalculator.paiseToPlainRupees(inv.cgstPaise + inv.sgstPaise + inv.igstPaise),
                        GstCalculator.paiseToPlainRupees(inv.grandTotalPaise),
                        inv.status,
                      )
                    },
                  ),
                  XlsxSheet(
                    name = "HSN Summary",
                    headers = listOf("HSN/SAC", "UQC", "GST %", "Qty", "Taxable", "Tax", "Total"),
                    rows = hsnRows.map { r ->
                      listOf(
                        r.hsnSac,
                        r.uqc,
                        "${r.taxRateBps / 100.0}",
                        GstCalculator.formatQty(r.totalQtyMilli),
                        GstCalculator.paiseToPlainRupees(r.taxablePaise),
                        GstCalculator.paiseToPlainRupees(r.taxPaise),
                        GstCalculator.paiseToPlainRupees(r.totalValuePaise),
                      )
                    },
                  ),
                  XlsxSheet(
                    name = "Party Ageing",
                    headers = listOf("Party", "0-30d", "31-60d", "61-90d", "90+d", "Total"),
                    rows = ageingRows.map { r ->
                      listOf(
                        r.partyName,
                        GstCalculator.paiseToPlainRupees(r.bucket0To30Paise),
                        GstCalculator.paiseToPlainRupees(r.bucket31To60Paise),
                        GstCalculator.paiseToPlainRupees(r.bucket61To90Paise),
                        GstCalculator.paiseToPlainRupees(r.bucketOver90Paise),
                        GstCalculator.paiseToPlainRupees(r.totalOutstandingPaise),
                      )
                    },
                  ),
                )
              val bytes = XlsxWorkbookWriter.writeWorkbookBytes(sheets)
              InvoicePdfGenerator.shareBinaryExportFile(
                context = context,
                fileName = "Karobar_Reports.xlsx",
                mimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                bytes = bytes,
                chooserTitle = "Export Excel Workbook (.xlsx)",
              ).onFailure { onShowMessage("Excel export failed: ${it.message}") }
            },
            modifier = Modifier.testTag("export_reports_excel_btn"),
          ) {
            Icon(Icons.Filled.TableView, contentDescription = "Export Excel (.xlsx)")
          }
          IconButton(
            onClick = {
              if (!com.example.domain.FeatureGate.isReportTabAllowed(selectedTab, entitlement)) {
                onRequestUpgrade?.invoke(com.example.domain.GatedFeature.ADVANCED_REPORTS)
                return@IconButton
              }
              val (title, headers, rows) =
                when (selectedTab) {
                  4 -> Triple(
                    "PARTY AGEING REPORT",
                    listOf("Party", "0-30d", "31-60d", "61-90d", "90+d", "Total"),
                    ageingRows.map { r ->
                      listOf(r.partyName.take(16), GstCalculator.paiseToPlainRupees(r.bucket0To30Paise), GstCalculator.paiseToPlainRupees(r.bucket31To60Paise), GstCalculator.paiseToPlainRupees(r.bucket61To90Paise), GstCalculator.paiseToPlainRupees(r.bucketOver90Paise), GstCalculator.formatInr(r.totalOutstandingPaise))
                    },
                  )
                  5 -> Triple(
                    "ITEM PROFITABILITY",
                    listOf("Item", "Qty", "Revenue", "Cost", "Margin", "Margin %"),
                    itemProfitRows.map { r ->
                      listOf(r.name.take(16), GstCalculator.formatQty(r.qtySoldMilli), GstCalculator.paiseToPlainRupees(r.revenuePaise), GstCalculator.paiseToPlainRupees(r.costPaise), GstCalculator.paiseToPlainRupees(r.marginPaise), "${r.marginPct}%")
                    },
                  )
                  11 -> Triple(
                    "PARTY REPORT BY ITEM",
                    listOf("Party", "Item", "Qty", "Sales Value"),
                    partyByItemRows.map { r ->
                      listOf(r.partyName.take(18), r.itemName.take(18), GstCalculator.formatQty(r.qtyMilli), GstCalculator.formatInr(r.amountPaise))
                    },
                  )
                  12 -> Triple(
                    "ITEM REPORT BY PARTY",
                    listOf("Item", "Party", "Bills", "Qty", "Total"),
                    itemByPartyRows.map { r ->
                      listOf(r.itemName.take(16), r.partyName.take(16), r.voucherCount.toString(), GstCalculator.formatQty(r.qtyMilli), GstCalculator.formatInr(r.totalPaise))
                    },
                  )
                  13 -> Triple(
                    "ITEM RATE LIST",
                    listOf("Item", "HSN", "Unit", "Sale Price", "Purchase", "GST"),
                    rateListRows.map { r ->
                      listOf(r.itemName.take(18), r.hsnSac.ifBlank { "-" }, r.unit, GstCalculator.paiseToPlainRupees(r.salePricePaise), GstCalculator.paiseToPlainRupees(r.purchasePricePaise), GstCalculator.formatTaxRate(r.taxRateBps))
                    },
                  )
                  14 -> Triple(
                    "BATCH & EXPIRY REPORT",
                    listOf("Item", "Batch", "Qty", "Expiry", "Days Left"),
                    batchExpiryRows.map { r ->
                      listOf(r.itemName.take(18), r.batchNo.take(12), "${GstCalculator.formatQty(r.stockQtyMilli)} ${r.unit}", dateFmt.format(Date(r.expiryMs)), "${r.daysRemaining}d")
                    },
                  )
                  15 -> Triple(
                    "PURCHASE REGISTER",
                    listOf("Bill #", "Supplier", "Date", "Taxable", "GST", "Total"),
                    purchaseRegRows.map { r ->
                      listOf(r.invoiceNumber, r.supplierName.take(16), dateFmt.format(Date(r.dateMs)), GstCalculator.paiseToPlainRupees(r.taxablePaise), GstCalculator.paiseToPlainRupees(r.gstPaise), GstCalculator.formatInr(r.grandTotalPaise))
                    },
                  )
                  16 -> Triple(
                    "BILL PROFIT MARGIN %",
                    listOf("Bill #", "Party", "Sale", "Profit", "Margin %"),
                    billMarginRows.map { r ->
                      listOf(r.invoiceNumber, r.partyName.take(16), GstCalculator.paiseToPlainRupees(r.salePaise), GstCalculator.paiseToPlainRupees(r.profitPaise), "${String.format(Locale.ENGLISH, "%.1f", r.marginPct)}%")
                    },
                  )
                  17 -> Triple(
                    "LOW STOCK SUMMARY",
                    listOf("Item", "Stock", "Alert Level", "Buy Price"),
                    lowStockItems.map { it ->
                      listOf(it.name.take(20), "${GstCalculator.formatQty(it.stockQtyMilli)} ${it.unit}", GstCalculator.formatQty(it.lowStockAlertMilli), GstCalculator.formatInr(it.purchasePricePaise))
                    },
                  )
                  18 -> Triple(
                    "STOCK VALUATION DETAIL",
                    listOf("Item", "In", "Out", "Closing", "Cost Val", "Sale Val"),
                    stockValRows.map { r ->
                      listOf(r.itemName.take(16), GstCalculator.formatQty(r.inQtyMilli), GstCalculator.formatQty(r.outQtyMilli), GstCalculator.formatQty(r.closingQtyMilli), GstCalculator.paiseToPlainRupees(r.costValuationPaise), GstCalculator.paiseToPlainRupees(r.saleValuationPaise))
                    },
                  )
                  19 -> Triple(
                    "CASH FLOW & BANK BOOK",
                    listOf("Mode", "Inflow", "Outflow", "Net"),
                    cashFlowRows.map { r ->
                      listOf(r.label, GstCalculator.paiseToPlainRupees(r.totalInflowPaise), GstCalculator.paiseToPlainRupees(r.totalOutflowPaise), GstCalculator.formatInr(r.netFlowPaise, includeSign = true))
                    },
                  )
                  20 -> Triple(
                    "GSTR-2B RECONCILIATION",
                    listOf("Bill #", "Supplier", "Books", "2B Portal", "Status"),
                    gstr2bRows.map { r ->
                      listOf(r.invoiceNumber, r.supplierName.take(16), GstCalculator.paiseToPlainRupees(r.booksTotalPaise), GstCalculator.paiseToPlainRupees(r.portalTotalPaise), r.status)
                    },
                  )
                  else -> Triple(
                    "SUMMARY VOUCHER REPORT",
                    listOf("Number", "Type", "Party", "Taxable", "GST", "Total"),
                    filteredInvoices.take(80).map { iw ->
                      val inv = iw.invoice
                      listOf(inv.invoiceNumber, inv.voucherType.take(8), inv.partyName.take(15), GstCalculator.paiseToPlainRupees(inv.subtotalPaise), GstCalculator.paiseToPlainRupees(inv.cgstPaise + inv.sgstPaise + inv.igstPaise), GstCalculator.formatInr(inv.grandTotalPaise))
                    },
                  )
                }
              InvoicePdfGenerator.generateAndShareTabularReportPdf(
                context = context,
                fileName = "lekhabil_report.pdf",
                title = "${business.legalName} • $title",
                subtitle = "Generated ${dateFmt.format(Date())} • Period: ${datePreset.name}",
                headers = headers,
                rows = rows,
              ).onFailure { onShowMessage("PDF export failed: ${it.message}") }
            },
            modifier = Modifier.testTag("export_reports_pdf_btn"),
          ) {
            Icon(Icons.Filled.PictureAsPdf, contentDescription = "Export Report PDF")
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
      )
    }
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier.fillMaxSize().testTag("reports_list"),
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
        // Reconciled KPI Overview Strip (excludes cancelled & non-posting quotations/orders)
        val salesBills = remember(filteredInvoices) {
          filteredInvoices.map { it.invoice }.filter { it.voucherType == "SALES_INVOICE" && it.status != "CANCELLED" }
        }
        val nowMs = remember { System.currentTimeMillis() }
        val totalSalesPaise = remember(salesBills) { salesBills.sumOf { it.grandTotalPaise } }
        val totalCollectedPaise = remember(salesBills) { salesBills.sumOf { it.paidPaise.coerceAtMost(it.grandTotalPaise) } }
        val totalOutstandingPaise = remember(salesBills) { salesBills.sumOf { (it.grandTotalPaise - it.paidPaise).coerceAtLeast(0L) } }
        val overduePaise = remember(salesBills, nowMs) {
          salesBills.filter { it.paidPaise < it.grandTotalPaise && it.dueDateMs != null && it.dueDateMs < nowMs }
            .sumOf { (it.grandTotalPaise - it.paidPaise).coerceAtLeast(0L) }
        }
        Column(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Card(
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              shape = RoundedCornerShape(12.dp),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
              modifier = Modifier.weight(1f).clickable { if (staffRole.canViewFinancialReports) selectedTab = 0 },
            ) {
              Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Total Sales", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                LedgerAmountText(GstCalculator.formatInr(totalSalesPaise), color = MaterialTheme.colorScheme.onSurface)
              }
            }
            Card(
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              shape = RoundedCornerShape(12.dp),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
              modifier = Modifier.weight(1f).clickable { if (staffRole.canViewFinancialReports) selectedTab = 19 },
            ) {
              Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Collected", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                LedgerAmountText(GstCalculator.formatInr(totalCollectedPaise), color = ledgerColors.collect)
              }
            }
          }
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Card(
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              shape = RoundedCornerShape(12.dp),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
              modifier = Modifier.weight(1f).clickable { selectedTab = 4 },
            ) {
              Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Outstanding", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                LedgerAmountText(GstCalculator.formatInr(totalOutstandingPaise), color = ledgerColors.gstBadge)
              }
            }
            Card(
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              shape = RoundedCornerShape(12.dp),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
              modifier = Modifier.weight(1f).clickable { selectedTab = 4 },
            ) {
              Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Overdue", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                LedgerAmountText(GstCalculator.formatInr(overduePaise), color = if (overduePaise > 0L) ledgerColors.pay else MaterialTheme.colorScheme.onSurface)
              }
            }
          }
        }
      }

      item {
        // Grouped 6-category navigation replacing endless flat 21-chip scrolling
        val reportGroups = listOf(
          "Overview" to listOf(0, 1, 8, 9),
          "Sales" to listOf(16, 15, 11, 12),
          "Payments" to listOf(19, 6),
          "Customers" to listOf(4),
          "Inventory" to listOf(10, 5, 13, 14, 17, 18),
          "GST & Tax" to listOf(2, 3, 7, 20),
        )
        val activeGroupIdx = reportGroups.indexOfFirst { selectedTab in it.second }.coerceAtLeast(0)
        Column(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            reportGroups.forEachIndexed { gIdx, (groupName, tabIds) ->
              val allowed = tabIds.filter { staffRole.canViewFinancialReports || it !in restrictedFinanceTabs }
              if (allowed.isNotEmpty()) {
                FilterChip(
                  selected = gIdx == activeGroupIdx,
                  onClick = { if (selectedTab !in allowed) selectedTab = allowed.first() },
                  label = { Text(groupName, maxLines = 1, softWrap = false) },
                  modifier = Modifier.testTag("report_group_$gIdx"),
                )
              }
            }
          }
          Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val activeTabs = reportGroups[activeGroupIdx].second
            activeTabs.forEach { i ->
              if (staffRole.canViewFinancialReports || i !in restrictedFinanceTabs) {
                val tabAllowed = com.example.domain.FeatureGate.isReportTabAllowed(i, entitlement)
                FilterChip(
                  selected = selectedTab == i,
                  onClick = { selectedTab = i },
                  label = {
                    Text(
                      if (tabAllowed) tabs[i] else "${tabs[i]} (Plus)",
                      maxLines = 1,
                      softWrap = false,
                    )
                  },
                  modifier = Modifier.testTag("report_tab_$i"),
                )
              }
            }
          }
        }
      }

      if (selectedTab != 1 && selectedTab != 10) {
        item {
          Column(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              val presets =
                listOf(
                  ReportDateRangePreset.ALL to strings.dateFilterAll,
                  ReportDateRangePreset.TODAY to strings.dateFilterToday,
                  ReportDateRangePreset.YESTERDAY to "Yesterday",
                  ReportDateRangePreset.LAST_7_DAYS to "Last 7 Days",
                  ReportDateRangePreset.THIS_MONTH to strings.dateFilterThisMonth,
                  ReportDateRangePreset.LAST_MONTH to strings.dateFilterLastMonth,
                  ReportDateRangePreset.THIS_QUARTER to strings.dateFilterQuarter,
                  ReportDateRangePreset.THIS_FY to "This FY",
                  ReportDateRangePreset.LAST_FY to "Last FY",
                  ReportDateRangePreset.CUSTOM to strings.dateFilterCustom,
                )
              presets.forEach { (preset, label) ->
                FilterChip(
                  selected = datePreset == preset,
                  onClick = {
                    if (preset == ReportDateRangePreset.CUSTOM) {
                      showCustomDateDialog = true
                    } else {
                      datePreset = preset
                    }
                  },
                  label = { Text(label) },
                  modifier = Modifier.testTag("report_date_filter_${preset.name}"),
                )
              }
            }
            if (rangeStartMs != null && rangeEndMs != null) {
              Text(
                text = "${dateFmt.format(Date(rangeStartMs))} — ${dateFmt.format(Date(rangeEndMs))}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
              )
            }
          }
        }
      }

      if (!com.example.domain.FeatureGate.isReportTabAllowed(selectedTab, entitlement)) {
        item {
          FlobizSectionCard(
            modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth().testTag("report_locked_teaser"),
          ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
              Text("${tabs[selectedTab]} — Karobar Plus", style = MaterialTheme.typography.titleMedium)
              Text(
                com.example.domain.GatedFeature.ADVANCED_REPORTS.pitch,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Text(
                "Core reports (P&L, Party Ageing, Daybook, Stock & GSTR-1 summary) remain 100% free forever.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Button(
                onClick = { onRequestUpgrade?.invoke(com.example.domain.GatedFeature.ADVANCED_REPORTS) },
                modifier = Modifier.fillMaxWidth().testTag("unlock_report_btn"),
              ) {
                Text(
                  "Unlock All 21 Reports — ₹${com.example.domain.KarobarPricingCatalog.plusAnnual.amountInr}/yr",
                  maxLines = 1,
                  softWrap = false,
                )
              }
            }
          }
        }
      } else when (selectedTab) {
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
                Text(
                  "Taxable sales less credit notes, COGS & expenses • Excludes cancelled bills & quotations",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
          item { Text("Bill-Wise Profit (${billProfit.size})", style = MaterialTheme.typography.titleMedium, modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) }
          items(billProfit.take(30), key = { it.invoiceId }) { row ->
            LedgerMetricCardRow(
              title = "${row.invoiceNumber} • ${row.partyName}",
              subtitle = "Sale: ${GstCalculator.formatInr(row.saleTaxablePaise)} • Cost: ${GstCalculator.formatInr(row.costPaise)}",
              amountText = GstCalculator.formatInr(row.profitPaise, includeSign = true),
              amountColor = if (row.profitPaise >= 0L) ledgerColors.collect else ledgerColors.pay,
              modifier = Modifier.widthIn(max = 720.dp),
            )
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
                ReportRow("Accounts Payable & Loans", GstCalculator.formatInr(balSheet.payablesPaise))
                HorizontalDivider()
                ReportRow("Net Working Capital", GstCalculator.formatInr(balSheet.netWorthEstimatePaise, includeSign = true), bold = true)
              }
            }
          }
        }
        2 -> {
          item {
            Card(
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth().testTag("report_gst_reg_banner"),
            ) {
              Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("GST Mode: ${business.gstRegType}", style = MaterialTheme.typography.titleSmall)
                Text(
                  when (business.gstRegType) {
                    "COMPOSITION" -> "Composition scheme (CMP-08): outward sales issue Bill of Supply without charging GST; flat 1% turnover estimate applies."
                    "UNREGISTERED" -> "Unregistered supplier: GST collection and GSTR-1 portal filing are disabled."
                    else -> "Regular GST taxpayer: eligible for B2B/B2C tax invoices, GSTR-1/2/3B & Input Tax Credit."
                  },
                  style = MaterialTheme.typography.bodySmall,
                )
              }
            }
          }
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
                ReportRow("Input Tax Credit (Purchases + Expenses)", GstCalculator.formatInr(gstr3b.inwardItcEligibleTaxPaise))
                HorizontalDivider()
                Text("GSTR-3B Net Liability Est.", style = MaterialTheme.typography.titleSmall)
                ReportRow("Net Tax Payable", GstCalculator.formatInr(gstr3b.netGstPayablePaise), bold = true)
              }
            }
          }
          item {
            Column(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Button(
                onClick = {
                  val cal = Calendar.getInstance().apply { if (rangeStartMs != null) timeInMillis = rangeStartMs }
                  val fp = "${(cal.get(Calendar.MONTH) + 1).toString().padStart(2, '0')}${cal.get(Calendar.YEAR)}"
                  val json = ReportsAndComplianceEngine.buildGstr1Json(business, filteredInvoices, fp)
                  InvoicePdfGenerator.shareExportFile(context, "GSTR1_$fp.json", "application/json", json, "Export GSTR-1 JSON")
                    .onFailure { onShowMessage("Export failed: ${it.message}") }
                },
                enabled = business.gstRegType == "REGULAR",
                modifier = Modifier.fillMaxWidth(),
              ) {
                Icon(Icons.Filled.Download, contentDescription = null)
                Spacer(modifier = Modifier.padding(4.dp))
                Text("Export GSTR-1 JSON (GST Portal)")
              }
              OutlinedButton(
                onClick = {
                  val cal = Calendar.getInstance().apply { if (rangeStartMs != null) timeInMillis = rangeStartMs }
                  val fp = "${(cal.get(Calendar.MONTH) + 1).toString().padStart(2, '0')}${cal.get(Calendar.YEAR)}"
                  val json = ReportsAndComplianceEngine.buildGstr3bJson(business, filteredInvoices, filteredExpenses, fp)
                  InvoicePdfGenerator.shareExportFile(context, "GSTR3B_$fp.json", "application/json", json, "Export GSTR-3B JSON")
                    .onFailure { onShowMessage("Export failed: ${it.message}") }
                },
                modifier = Modifier.fillMaxWidth(),
              ) { Text("Export GSTR-3B JSON") }
              OutlinedButton(
                onClick = {
                  val xml = ReportsAndComplianceEngine.buildTallyXml(business, filteredInvoices)
                  InvoicePdfGenerator.shareExportFile(context, "tally_vouchers.xml", "application/xml", xml, "Export Tally XML")
                    .onFailure { onShowMessage("Export failed: ${it.message}") }
                },
                modifier = Modifier.fillMaxWidth(),
              ) { Text("Export Tally XML") }
              OutlinedButton(
                onClick = {
                  val csv = ReportsAndComplianceEngine.buildVouchersCsv(filteredInvoices)
                  InvoicePdfGenerator.shareExportFile(context, "vouchers_report.csv", "text/csv", csv, "Export Vouchers CSV")
                    .onFailure { onShowMessage("Export failed: ${it.message}") }
                },
                modifier = Modifier.fillMaxWidth(),
              ) { Text("Export Vouchers CSV") }
            }
          }
        }
        3 -> {
          item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
              Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("GSTR-3B Summary", style = MaterialTheme.typography.titleMedium)
                ReportRow("Outward Taxable", GstCalculator.formatInr(gstr3b.outwardTaxablePaise))
                ReportRow("Outward Tax", GstCalculator.formatInr(gstr3b.outwardTaxPaise))
                ReportRow("Eligible Input Tax Credit (ITC)", GstCalculator.formatInr(gstr3b.inwardItcEligibleTaxPaise))
                ReportRow("Net GST Payable", GstCalculator.formatInr(gstr3b.netGstPayablePaise), bold = true)
                if (business.gstRegType == "COMPOSITION") {
                  HorizontalDivider()
                  ReportRow("CMP-08 Composition Turnover", GstCalculator.formatInr(gstr3b.compositionTurnoverPaise))
                  ReportRow("Est. Composition Tax (1%)", GstCalculator.formatInr(gstr3b.compositionTaxPaise), bold = true)
                }
              }
            }
          }
          item { Text("HSN-Wise Outward Summary (${hsnRows.size})", style = MaterialTheme.typography.titleMedium, modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) }
          items(hsnRows) { row ->
            LedgerMetricCardRow(
              title = "HSN ${row.hsnSac} • GST ${GstCalculator.formatTaxRate(row.taxRateBps)}",
              subtitle = "Qty: ${GstCalculator.formatQty(row.totalQtyMilli)} ${row.uqc} • Taxable: ${GstCalculator.formatInr(row.taxablePaise)}",
              amountText = GstCalculator.formatInr(row.totalValuePaise),
              amountSubtitle = "Tax ${GstCalculator.formatInr(row.taxPaise)}",
              modifier = Modifier.widthIn(max = 720.dp),
            )
          }
        }
        4 -> {
          item { Text("Receivable / Payable Ageing (${ageingRows.size})", style = MaterialTheme.typography.titleMedium, modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) }
          items(ageingRows, key = { it.partyId }) { row ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
              Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    "${row.partyName} (${row.partyType})",
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                  )
                  LedgerAmountText(
                    text = GstCalculator.formatInr(row.totalOutstandingPaise),
                    color = if (row.totalOutstandingPaise >= 0L) ledgerColors.collect else ledgerColors.pay,
                  )
                }
                Text(
                  "0-30d: ${GstCalculator.formatInr(row.bucket0To30Paise)} • 31-60d: ${GstCalculator.formatInr(row.bucket31To60Paise)} • 61-90d: ${GstCalculator.formatInr(row.bucket61To90Paise)} • 90+d: ${GstCalculator.formatInr(row.bucketOver90Paise)}",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
        5 -> {
          item { Text("Item Profitability (${itemProfitRows.size})", style = MaterialTheme.typography.titleMedium, modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) }
          items(itemProfitRows, key = { it.itemId }) { row ->
            LedgerMetricCardRow(
              title = row.name,
              subtitle = "Sold: ${GstCalculator.formatQty(row.qtySoldMilli)} • Rev: ${GstCalculator.formatInr(row.revenuePaise)} • Cost: ${GstCalculator.formatInr(row.costPaise)}",
              amountText = GstCalculator.formatInr(row.marginPaise, includeSign = true),
              amountColor = if (row.marginPaise >= 0L) ledgerColors.collect else ledgerColors.pay,
              amountSubtitle = "${row.marginPct}% margin",
              modifier = Modifier.widthIn(max = 720.dp),
            )
          }
        }
        6 -> {
          val byCategory = filteredExpenses.groupBy { it.categoryName }
          item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
              Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Expenses & Eligible ITC", style = MaterialTheme.typography.titleMedium)
                ReportRow("Total Expenses", GstCalculator.formatInr(filteredExpenses.sumOf { it.amountPaise }))
                ReportRow("Expense Input GST (ITC)", GstCalculator.formatInr(filteredExpenses.sumOf { it.gstPaise }), bold = true)
              }
            }
          }
          items(byCategory.entries.toList()) { (cat, list) ->
            val entryWord = if (list.size == 1) "entry" else "entries"
            LedgerMetricCardRow(
              title = cat,
              subtitle = "${list.size} $entryWord • ITC ${GstCalculator.formatInr(list.sumOf { it.gstPaise })}",
              amountText = GstCalculator.formatInr(list.sumOf { it.amountPaise }),
              amountColor = ledgerColors.pay,
              modifier = Modifier.widthIn(max = 720.dp),
            )
          }
        }
        7 -> {
          item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
              Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("TDS & TCS Compliance Summary", style = MaterialTheme.typography.titleMedium)
                ReportRow("Total TDS Deducted", GstCalculator.formatInr(tdsTcsSummary.totalTdsDeductedPaise))
                ReportRow("Total TCS Collected", GstCalculator.formatInr(tdsTcsSummary.totalTcsCollectedPaise))
                if (tdsTcsSummary.breakdownBySection.isNotEmpty()) {
                  HorizontalDivider()
                  tdsTcsSummary.breakdownBySection.forEach { (sec, amt) ->
                    ReportRow(sec, GstCalculator.formatInr(amt))
                  }
                }
              }
            }
          }
        }
        8 -> {
          item { Text("Trial Balance (${trialBalanceRows.size} ledgers)", style = MaterialTheme.typography.titleMedium, modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) }
          items(trialBalanceRows) { row ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
              Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(row.ledgerName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                  Text(row.groupName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Column(horizontalAlignment = Alignment.End) {
                  if (row.debitPaise > 0L) Text("Dr ${GstCalculator.formatInr(row.debitPaise)}", style = TabularMoneyMedium, maxLines = 1, softWrap = false)
                  if (row.creditPaise > 0L) Text("Cr ${GstCalculator.formatInr(row.creditPaise)}", style = TabularMoneyMedium, color = MaterialTheme.colorScheme.primary, maxLines = 1, softWrap = false)
                }
              }
            }
          }
        }
        9 -> {
          if (staffMembers.isNotEmpty()) {
            item {
              Row(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = staffFilterId == "ALL", onClick = { staffFilterId = "ALL" }, label = { Text("All Staff") })
                staffMembers.filter { !it.deleted && it.active }.forEach { st ->
                  FilterChip(selected = staffFilterId == st.id, onClick = { staffFilterId = st.id }, label = { Text(st.name) })
                }
              }
            }
          }
          item { Text("Daybook (${filteredInvoices.size} bills, ${filteredPayments.size} payments, ${filteredExpenses.size} expenses)", style = MaterialTheme.typography.titleMedium, modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) }
          items(filteredInvoices.take(35), key = { it.invoice.id }) { iw ->
            val i = iw.invoice
            LedgerMetricCardRow(
              title = "${i.invoiceNumber} • ${i.voucherType.replace('_', ' ')}",
              subtitle = "${i.partyName} • ${dateFmt.format(Date(i.invoiceDateMs))}",
              amountText = GstCalculator.formatInr(i.grandTotalPaise),
              modifier = Modifier.widthIn(max = 720.dp),
            )
          }
        }
        10 -> {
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
            LedgerMetricCardRow(
              title = item.name,
              subtitle = "Qty: ${GstCalculator.formatQty(item.stockQtyMilli)} ${item.unit} • Rate: ${GstCalculator.formatInr(unitVal)}",
              amountText = GstCalculator.formatInr(totalVal),
              modifier = Modifier.widthIn(max = 720.dp),
            )
          }
        }
        11 -> {
          item { Text("Party Report by Item (${partyByItemRows.size})", style = MaterialTheme.typography.titleMedium, modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) }
          items(partyByItemRows) { row ->
            LedgerMetricCardRow(
              title = row.partyName,
              subtitle = "${row.itemName} • Qty: ${GstCalculator.formatQty(row.qtyMilli)}",
              amountText = GstCalculator.formatInr(row.amountPaise),
              modifier = Modifier.widthIn(max = 720.dp),
            )
          }
        }
        12 -> {
          item { Text("Item Report by Party (${itemByPartyRows.size})", style = MaterialTheme.typography.titleMedium, modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) }
          items(itemByPartyRows) { row ->
            val billWord = if (row.voucherCount == 1) "bill" else "bills"
            LedgerMetricCardRow(
              title = row.itemName,
              subtitle = "${row.partyName} • ${row.voucherCount} $billWord • Qty: ${GstCalculator.formatQty(row.qtyMilli)}",
              amountText = GstCalculator.formatInr(row.totalPaise),
              modifier = Modifier.widthIn(max = 720.dp),
            )
          }
        }
        13 -> {
          item { Text("Item Rate List (${rateListRows.size} items)", style = MaterialTheme.typography.titleMedium, modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) }
          items(rateListRows, key = { it.itemId }) { row ->
            LedgerMetricCardRow(
              title = row.itemName,
              subtitle = "HSN: ${row.hsnSac.ifBlank { "-" }} • GST ${GstCalculator.formatTaxRate(row.taxRateBps)} • Buy ${GstCalculator.formatInr(row.purchasePricePaise)}",
              amountText = GstCalculator.formatInr(row.salePricePaise),
              amountSubtitle = "per ${row.unit}",
              modifier = Modifier.widthIn(max = 720.dp),
            )
          }
        }
        14 -> {
          item { Text("Batch & Expiry Report (${batchExpiryRows.size} tracked)", style = MaterialTheme.typography.titleMedium, modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) }
          items(batchExpiryRows, key = { it.itemId }) { row ->
            LedgerMetricCardRow(
              title = "${row.itemName} (Batch ${row.batchNo})",
              subtitle = "Exp: ${dateFmt.format(Date(row.expiryMs))} • Stock: ${GstCalculator.formatQty(row.stockQtyMilli)} ${row.unit}",
              amountText = if (row.daysRemaining < 0L) "Expired" else "${row.daysRemaining}d left",
              amountColor = if (row.daysRemaining <= 30L) ledgerColors.pay else ledgerColors.collect,
              modifier = Modifier.widthIn(max = 720.dp),
            )
          }
        }
        15 -> {
          item { Text("Purchase Register (${purchaseRegRows.size} bills)", style = MaterialTheme.typography.titleMedium, modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) }
          items(purchaseRegRows, key = { it.invoiceId }) { row ->
            LedgerMetricCardRow(
              title = "${row.invoiceNumber} • ${row.supplierName}",
              subtitle = "${dateFmt.format(Date(row.dateMs))} • GST ${GstCalculator.formatInr(row.gstPaise)} • ${row.status}",
              amountText = GstCalculator.formatInr(row.grandTotalPaise),
              modifier = Modifier.widthIn(max = 720.dp),
            )
          }
        }
        16 -> {
          item { Text("Bill Profit Margin % (${billMarginRows.size} bills)", style = MaterialTheme.typography.titleMedium, modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) }
          items(billMarginRows, key = { it.invoiceId }) { row ->
            LedgerMetricCardRow(
              title = "${row.invoiceNumber} • ${row.partyName}",
              subtitle = "Taxable Sale: ${GstCalculator.formatInr(row.salePaise)}",
              amountText = GstCalculator.formatInr(row.profitPaise, includeSign = true),
              amountColor = if (row.profitPaise >= 0L) ledgerColors.collect else ledgerColors.pay,
              amountSubtitle = "${String.format(Locale.ENGLISH, "%.1f", row.marginPct)}% margin",
              modifier = Modifier.widthIn(max = 720.dp),
            )
          }
        }
        17 -> {
          item { Text("Low Stock Summary (${lowStockItems.size} items)", style = MaterialTheme.typography.titleMedium, modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) }
          items(lowStockItems, key = { it.id }) { it ->
            LedgerMetricCardRow(
              title = it.name,
              subtitle = "Min Alert: ${GstCalculator.formatQty(it.lowStockAlertMilli)} ${it.unit}",
              amountText = "${GstCalculator.formatQty(it.stockQtyMilli)} ${it.unit}",
              amountColor = ledgerColors.pay,
              modifier = Modifier.widthIn(max = 720.dp),
            )
          }
        }
        18 -> {
          item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
              Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Stock Valuation Summary (${stockValRows.size} SKUs)", style = MaterialTheme.typography.titleMedium)
                ReportRow("Total Closing Cost Value", GstCalculator.formatInr(stockValRows.sumOf { it.costValuationPaise }), bold = true)
                ReportRow("Total Closing Sale Value", GstCalculator.formatInr(stockValRows.sumOf { it.saleValuationPaise }))
              }
            }
          }
          items(stockValRows, key = { it.itemId }) { row ->
            LedgerMetricCardRow(
              title = row.itemName,
              subtitle = "In: ${GstCalculator.formatQty(row.inQtyMilli)} • Out: ${GstCalculator.formatQty(row.outQtyMilli)} • Close: ${GstCalculator.formatQty(row.closingQtyMilli)} ${row.unit}",
              amountText = GstCalculator.formatInr(row.costValuationPaise),
              modifier = Modifier.widthIn(max = 720.dp),
            )
          }
        }
        19 -> {
          item { Text("Cash Flow & Bank Book (${cashFlowRows.size} modes)", style = MaterialTheme.typography.titleMedium, modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) }
          items(cashFlowRows) { row ->
            LedgerMetricCardRow(
              title = row.label,
              subtitle = "In: ${GstCalculator.formatInr(row.totalInflowPaise)} • Out: ${GstCalculator.formatInr(row.totalOutflowPaise)}",
              amountText = GstCalculator.formatInr(row.netFlowPaise, includeSign = true),
              amountColor = if (row.netFlowPaise >= 0L) ledgerColors.collect else ledgerColors.pay,
              modifier = Modifier.widthIn(max = 720.dp),
            )
          }
        }
        20 -> {
          item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
              Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Offline GSTR-2B Reconciliation", style = MaterialTheme.typography.titleMedium)
                Text(
                  "Paste GSTR-2B portal CSV rows (BillNo,SupplierGSTIN,SupplierName,TotalRupees) to match against recorded Purchases offline.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                  value = gstr2bCsvInput,
                  onValueChange = { gstr2bCsvInput = it },
                  label = { Text("GSTR-2B CSV Rows") },
                  minLines = 3,
                  maxLines = 6,
                  modifier = Modifier.fillMaxWidth().testTag("gstr2b_csv_input"),
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  OutlinedButton(
                    onClick = { gstr2bCsvPicker.launch("text/*") },
                    modifier = Modifier.weight(1f).testTag("gstr2b_pick_csv_btn"),
                  ) {
                    Text(
                      "Pick GSTR-2B CSV",
                      maxLines = 1,
                      softWrap = false,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                  OutlinedButton(
                    onClick = {
                      val mismatched = gstr2bRows.filter { it.status != "MATCHED" }
                      val exportList = mismatched.ifEmpty { gstr2bRows }
                      if (exportList.isEmpty()) {
                        onShowMessage("Paste or pick GSTR-2B CSV rows first")
                      } else {
                        val csv = buildString {
                          appendLine("InvoiceNumber,SupplierName,Status,BooksRupees,Portal2BRupees,DiffRupees")
                          exportList.forEach { r ->
                            val diff = r.booksTotalPaise - r.portalTotalPaise
                            appendLine(
                              "\"${r.invoiceNumber}\",\"${r.supplierName.replace("\"", "\"\"")}\",${r.status},${GstCalculator.paiseToPlainRupees(r.booksTotalPaise)},${GstCalculator.paiseToPlainRupees(r.portalTotalPaise)},${GstCalculator.paiseToPlainRupees(diff)}"
                            )
                          }
                        }
                        InvoicePdfGenerator.shareExportFile(
                          context = context,
                          fileName = "gstr2b_discrepancies_${System.currentTimeMillis() % 100000}.csv",
                          mimeType = "text/csv",
                          content = csv,
                          chooserTitle = "Export GSTR-2B Discrepancies CSV",
                        )
                      }
                    },
                    modifier = Modifier.weight(1f).testTag("gstr2b_export_discrepancies_btn"),
                  ) {
                    Text(
                      "Export Mismatches",
                      maxLines = 1,
                      softWrap = false,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }
              }
            }
          }
          items(gstr2bRows) { row ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
              Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                  Text("${row.invoiceNumber} • ${row.supplierName}", style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                  Text("Books: ${GstCalculator.formatInr(row.booksTotalPaise)} • 2B: ${GstCalculator.formatInr(row.portalTotalPaise)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(
                  row.status.replace('_', ' '),
                  style = MaterialTheme.typography.labelMedium,
                  color = if (row.status == "MATCHED") ledgerColors.collect else ledgerColors.pay,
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

  if (showCustomDateDialog) {
    val pickerState =
      rememberDateRangePickerState(
        initialSelectedStartDateMillis = customStartMs,
        initialSelectedEndDateMillis = customEndMs,
      )
    DatePickerDialog(
      onDismissRequest = { showCustomDateDialog = false },
      confirmButton = {
        TextButton(
          onClick = {
            val s = pickerState.selectedStartDateMillis
            val e = pickerState.selectedEndDateMillis ?: s
            if (s != null) {
              customStartMs = s
              customEndMs = e
              datePreset = ReportDateRangePreset.CUSTOM
            }
            showCustomDateDialog = false
          }
        ) { Text(strings.saveLabel) }
      },
      dismissButton = {
        TextButton(onClick = { showCustomDateDialog = false }) { Text(strings.cancelLabel) }
      },
    ) {
      DateRangePicker(state = pickerState, modifier = Modifier.heightIn(max = 420.dp))
    }
  }
}

@Composable
private fun ReportRow(label: String, value: String, bold: Boolean = false) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = label,
      style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f),
    )
    LedgerAmountText(
      text = value,
      style = if (bold) TabularMoneyMedium else MaterialTheme.typography.bodyMedium,
    )
  }
}
